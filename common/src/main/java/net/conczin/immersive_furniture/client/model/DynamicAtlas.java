package net.conczin.immersive_furniture.client.model;

import com.mojang.blaze3d.systems.RenderSystem;
import net.conczin.immersive_furniture.Client;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.client.DelayedFurnitureRenderer;
import net.conczin.immersive_furniture.config.Config;
import net.conczin.immersive_furniture.utils.ScopedLock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.chunk.ChunkSource;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.atomic.AtomicInteger;

public class DynamicAtlas extends DynamicTexture {
    public static final DynamicAtlas BAKED = new DynamicAtlas(Client.getBakedAtlasSize(), "baked");
    public static DynamicAtlas ENTITY = new DynamicAtlas(Config.getInstance().getEntityAtlasSize(), "entity");
    public static DynamicAtlas SCRATCH = new DynamicAtlas(Config.getInstance().getScratchAtlasSize(), "scratch");

    // Side length of the regions synced to the block atlas; a multiple of 16 keeps all mip levels aligned
    public static final int TILE_SIZE = 64;

    public final ScopedLock bakeLock = new ScopedLock();

    int lastStateId;
    int uploadedStateId;
    boolean full;
    boolean fragmented;
    boolean tooSmall;
    int allocated;
    int size;
    ResourceLocation location;
    List<Quad> quads = new LinkedList<>();
    List<Quad> currentBake = new ArrayList<>();
    private final Map<String, Set<BlockPos>> placements = new HashMap<>();
    public final Set<Integer> dirtyTiles = ConcurrentHashMap.newKeySet();

    public Map<String, FurnitureModelBaker.CachedBakedModelSet> knownFurniture = new ConcurrentHashMap<>();
    public Set<String> asyncRequestedFurniture = new ConcurrentSkipListSet<>();
    private final AtomicInteger cacheGeneration = new AtomicInteger();

    public final TextureAtlasSpriteAccessor sprite;
    private boolean dirty = false;

    public DynamicAtlas(int size, String name) {
        super(Math.min(size, Client.getMaxAtlasSize()), Math.min(size, Client.getMaxAtlasSize()), false);

        this.size = Objects.requireNonNull(getPixels()).getWidth();

        // Register the texture with the Minecraft texture manager
        location = Common.locate("immersive_furniture_atlas/" + name);
        Minecraft.getInstance().getTextureManager().register(location, this);

        SpriteContents contents = new SpriteContents(location, new FrameSize(this.size, this.size), Objects.requireNonNull(getPixels()), AnimationMetadataSection.EMPTY);
        sprite = new TextureAtlasSpriteAccessor(location, contents, this.size, this.size, 0, 0);

        clear();
    }

    public static void boostrap() {
        // No-op
    }

    public static void resizeEntity(int size) {
        ENTITY = new DynamicAtlas(size, "entity");
    }

    public static boolean tryResizeScratch(int size) {
        DynamicAtlas atlas = SCRATCH;
        if (!atlas.bakeLock.tryLock()) return false;
        try {
            SCRATCH = new DynamicAtlas(size, "scratch");
            return true;
        } finally {
            atlas.bakeLock.unlock();
        }
    }

    public Quad allocate(int w, int h) {
        if (w == 0 || h == 0) return new Quad(0, 0, 0, 0);
        try (var ignored = bakeLock.acquire()) {
            // Find the best fitting quad
            Quad best = getBestQuad(w, h);

            // And split it
            if (best != null) {
                quads.remove(best);

                // Split
                int dw = best.w - w;
                int dh = best.h - h;

                if (dw > dh) {
                    if (dw > 0) quads.add(new Quad(best.x + w, best.y, dw, best.h));
                    if (dh > 0) quads.add(new Quad(best.x, best.y + h, w, dh));
                } else {
                    if (dw > 0) quads.add(new Quad(best.x + w, best.y, dw, h));
                    if (dh > 0) quads.add(new Quad(best.x, best.y + h, best.w, dh));
                }

                allocated += w * h;
                Quad quad = new Quad(best.x, best.y, w, h);
                currentBake.add(quad);
                return quad;
            }

            full = true;
            return new Quad(0, 0, 0, 0);
        }
    }

    private Quad getBestQuad(int w, int h) {
        Quad best = null;
        int bestLoss = Integer.MAX_VALUE;
        for (Quad quad : quads) {
            if (quad.w >= w && quad.h >= h) {
                int waste = (quad.w * quad.h) - (w * h);
                float aspect = (float) Math.max(quad.w, quad.h) / Math.min(quad.w, quad.h);
                int loss = (int) (waste * aspect);

                if (loss < bestLoss) {
                    best = quad;
                    bestLoss = loss;
                }
            }
        }
        return best;
    }

    public void invalidateKnownFurniture() {
        cacheGeneration.incrementAndGet();
        knownFurniture.clear();
    }

    public int getCacheGeneration() {
        return cacheGeneration.get();
    }

    void free(List<Quad> freed) {
        for (Quad quad : freed) {
            allocated -= quad.w * quad.h;
        }
        quads.addAll(freed);
        mergeFreeQuads();
    }

    // Merges neighbors sharing a full edge, so large faces keep fitting
    private void mergeFreeQuads() {
        int count;
        do {
            count = quads.size();
            mergeRows();
            // Columns are rows of the transposed atlas
            quads.replaceAll(Quad::transposed);
            mergeRows();
            quads.replaceAll(Quad::transposed);
        } while (quads.size() < count);
    }

    private void mergeRows() {
        quads.sort(Comparator.comparingInt(Quad::y).thenComparingInt(Quad::h).thenComparingInt(Quad::x));
        List<Quad> merged = new LinkedList<>();
        Quad last = null;
        for (Quad quad : quads) {
            if (last != null && last.y == quad.y && last.h == quad.h && last.x + last.w == quad.x) {
                last = new Quad(last.x, last.y, last.w + quad.w, last.h);
            } else {
                if (last != null) merged.add(last);
                last = quad;
            }
        }
        if (last != null) merged.add(last);
        quads = merged;
    }

    public void addPlacement(String hash, BlockPos pos) {
        try (var ignored = bakeLock.acquire()) {
            placements.computeIfAbsent(hash, k -> new HashSet<>()).add(pos.immutable());
        }
    }

    // Frees furniture no loaded chunk uses, then re-renders the furniture which did not fit before.
    // Returns false if there was nothing to free.
    public boolean freeUnused(ChunkSource chunks) {
        // Never let the render thread wait for a bake, the caller tries again later
        if (!bakeLock.tryLock()) return true;
        try {
            placements.values().removeIf(positions -> {
                positions.removeIf(pos -> !chunks.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())));
                return positions.isEmpty();
            });

            List<String> unused = knownFurniture.keySet().stream().filter(hash -> !placements.containsKey(hash)).toList();
            if (unused.isEmpty()) {
                // The furniture in view alone does not fit, repacking would only reload the chunks again and again
                if (!fragmented) tooSmall = true;
                return false;
            }
            free(unused.stream().flatMap(hash -> knownFurniture.remove(hash).quads.stream()).toList());
            full = false;
            fragmented = true;
            // Whatever did not fit before is mostly gone, repacking may help again
            if (getUsage() < 0.5f) tooSmall = false;

            placements.forEach((hash, positions) -> {
                if (!knownFurniture.containsKey(hash)) positions.forEach(DelayedFurnitureRenderer.INSTANCE::delayRendering);
            });
            return true;
        } finally {
            bakeLock.unlock();
        }
    }

    public void clear() {
        try (var ignored = bakeLock.acquire()) {
            quads.clear();
            quads.add(new Quad(0, 0, size, size));
            allocated = 0;
            full = false;
            invalidateKnownFurniture();
            placements.clear();
            fragmented = false;
            tooSmall = false;
            asyncRequestedFurniture.clear();
        }
    }

    public boolean isFull() {
        return full;
    }

    // Full despite plenty of free space, which only happens after freeing furniture and is fixed by repacking
    public boolean needsRepack() {
        return full && fragmented && !tooSmall && getUsage() < 0.75f;
    }

    public float getUsage() {
        return (float) allocated / (size * size);
    }

    public ResourceLocation getLocation() {
        return location;
    }

    public int getSize() {
        return size;
    }

    public void setDirty(Quad quad) {
        this.dirty = true;
        lastStateId++;
        for (int x = quad.x / TILE_SIZE; x <= (quad.x + quad.w - 1) / TILE_SIZE; x++) {
            for (int y = quad.y / TILE_SIZE; y <= (quad.y + quad.h - 1) / TILE_SIZE; y++) {
                dirtyTiles.add(x + y * (size / TILE_SIZE));
            }
        }
    }

    public void uploadIfDirty() {
        if (dirty && RenderSystem.isOnRenderThreadOrInit()) {
            this.upload();
            dirty = false;
            uploadedStateId = lastStateId;
        }
    }

    public int getLastStateId() {
        return lastStateId;
    }

    public boolean isUploaded(int stateId) {
        return stateId <= uploadedStateId;
    }

    public record Quad(int x, int y, int w, int h) {
        Quad transposed() {
            return new Quad(y, x, h, w);
        }
    }
}

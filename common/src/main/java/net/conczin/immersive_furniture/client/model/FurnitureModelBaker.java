package net.conczin.immersive_furniture.client.model;

import com.mojang.blaze3d.platform.Transparency;
import com.mojang.math.OctahedralGroup;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.utils.CachedSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import org.joml.Vector3fc;

import java.util.*;
import java.util.function.Supplier;

public class FurnitureModelBaker {
    private static final ModelBaker.Interner INTERNER = new ModelBaker.Interner() {
        @Override
        public Vector3fc vector(Vector3fc vector) {
            return vector;
        }

        @Override
        public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo material) {
            return material;
        }
    };

    private static final Object scratchBakeLock = new Object();
    private static ScratchBake pendingScratchBake;
    private static String runningScratchHash;

    static {
        Thread worker = new Thread(FurnitureModelBaker::runScratchBakeWorker, "Immersive Furniture scratch model baker");
        worker.setDaemon(true);
        worker.setPriority(Thread.MIN_PRIORITY);
        worker.start();
    }

    private static ModelState modelStateForYRot(int yRot) {
        return switch (Math.floorMod(yRot, 360)) {
            case 90 -> BlockModelRotation.get(OctahedralGroup.BLOCK_ROT_Y_90);
            case 180 -> BlockModelRotation.get(OctahedralGroup.BLOCK_ROT_Y_180);
            case 270 -> BlockModelRotation.get(OctahedralGroup.BLOCK_ROT_Y_270);
            default -> BlockModelRotation.IDENTITY;
        };
    }

    private static CompositeBakedModel bakeModel(DynamicAtlas atlas, CompositeBlockModel model, int yRot, int state) {
        Map<ChunkSectionLayer, QuadCollection> bakedModels = new LinkedHashMap<>();
        Map<ChunkSectionLayer, List<CuboidModelElement>> stateMap = model.models.get(state);
        if (stateMap != null) {
            for (Map.Entry<ChunkSectionLayer, List<CuboidModelElement>> entry : stateMap.entrySet()) {
                bakedModels.put(entry.getKey(), bakeLayer(atlas, model, entry.getKey(), entry.getValue(), yRot));
            }
        }
        return new CompositeBakedModel(bakedModels);
    }

    private static QuadCollection bakeLayer(DynamicAtlas atlas, CompositeBlockModel model, ChunkSectionLayer layer, List<CuboidModelElement> elements, int yRot) {
        QuadCollection.Builder builder = new QuadCollection.Builder();
        ModelState modelState = modelStateForYRot(yRot);
        TextureAtlas blockAtlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        RenderType itemRenderType = layer == ChunkSectionLayer.TRANSLUCENT
                ? Sheets.translucentBlockItemSheet()
                : Sheets.cutoutBlockItemSheet();

        for (CuboidModelElement element : elements) {
            for (Map.Entry<Direction, CuboidFace> faceEntry : element.faces().entrySet()) {
                Direction direction = faceEntry.getKey();
                CuboidFace face = faceEntry.getValue();
                Material mat = model.textures.get(face.texture());
                TextureAtlasSprite sprite;
                if (atlas != DynamicAtlas.BAKED && mat != null && mat.sprite().getNamespace().equals("immersive_furniture")) {
                    sprite = atlas.sprite;
                } else {
                    sprite = blockAtlas.getSprite(mat != null ? mat.sprite() : Common.locate("block/furniture"));
                }

                CuboidFace.UVs uvs = face.uvs();
                if (uvs == null) {
                    uvs = new CuboidFace.UVs(0, 0, 16, 16);
                }

                Transparency transparency = switch (layer) {
                    case TRANSLUCENT -> Transparency.TRANSLUCENT;
                    case CUTOUT -> Transparency.TRANSPARENT;
                    case SOLID -> Transparency.NONE;
                };
                BakedQuad.MaterialInfo materialInfo = BakedQuad.MaterialInfo.of(
                        new Material.Baked(sprite, false),
                        transparency,
                        CuboidFace.NO_TINT,
                        element.shadeDirectionOverride(),
                        element.lightEmission()
                );

                BakedQuad quad = FaceBakery.bakeQuad(
                        INTERNER,
                        element.from(),
                        element.to(),
                        uvs,
                        face.rotation(),
                        materialInfo,
                        direction,
                        modelState,
                        element.rotation()
                );

                if (face.cullForDirection() == null) {
                    builder.addUnculledFace(quad);
                } else {
                    Direction cullDir = Direction.rotate(modelState.transformation().getMatrix(), face.cullForDirection());
                    builder.addCulledFace(cullDir, quad);
                }
            }
        }
        return builder.build();
    }

    public static class CachedBakedModelSet {
        private static final Supplier<CompositeBakedModel> EMPTY = () -> new CompositeBakedModel(Map.of());

        public final Map<Integer, Supplier<CompositeBakedModel>> variations = new HashMap<>();
        public final int stateId;

        public CachedBakedModelSet(DynamicAtlas atlas, CompositeBlockModel model) {
            this.stateId = atlas.getLastStateId();
            for (int rot = 0; rot < 360; rot += 90) {
                for (Integer state : model.models.keySet()) {
                    int finalRot = rot;
                    variations.put(rot + state, new CachedSupplier<>(() -> bakeModel(atlas, model, finalRot, state)));
                }
            }
        }

        public CompositeBakedModel get(int yRot, int state) {
            return variations.getOrDefault(yRot + state, variations.getOrDefault(yRot, EMPTY)).get();
        }
    }

    public static CompositeBakedModel getAsyncModel(FurnitureData data, DynamicAtlas atlas, int state) {
        String hash = data.getHash();
        if (atlas.knownFurniture.containsKey(hash)) {
            if (!atlas.bakeLock.tryLock()) {
                CachedBakedModelSet cached = atlas.knownFurniture.get(hash);
                return cached != null && atlas.isUploaded(cached.stateId) ? cached.get(0, state) : null;
            }
            try {
                CachedBakedModelSet cached = atlas.knownFurniture.get(hash);
                if (cached != null) {
                    atlas.uploadIfDirty();
                    return cached.get(0, state);
                }
            } finally {
                atlas.bakeLock.unlock();
            }
        }

        if (atlas == DynamicAtlas.SCRATCH) {
            requestScratchBake(data, hash, state);
        } else if (atlas.asyncRequestedFurniture.add(hash)) {
            Common.EXECUTOR.execute(() -> {
                try {
                    getModel(data, hash, atlas, 0, state, false);
                } finally {
                    atlas.asyncRequestedFurniture.remove(hash);
                }
            });
        }
        return null;
    }

    private static void requestScratchBake(FurnitureData data, String hash, int state) {
        synchronized (scratchBakeLock) {
            if (hash.equals(runningScratchHash) || (pendingScratchBake != null && hash.equals(pendingScratchBake.hash())))
                return;
            pendingScratchBake = new ScratchBake(data, hash, state);
            scratchBakeLock.notify();
        }
    }

    private static void runScratchBakeWorker() {
        while (true) {
            ScratchBake bake;
            synchronized (scratchBakeLock) {
                while (pendingScratchBake == null) {
                    try {
                        scratchBakeLock.wait();
                    } catch (InterruptedException ignored) {
                    }
                }
                bake = pendingScratchBake;
                pendingScratchBake = null;
                runningScratchHash = bake.hash();
            }
            try {
                getModel(bake.data(), bake.hash(), DynamicAtlas.SCRATCH, 0, bake.state(), false);
            } catch (RuntimeException exception) {
                Common.logger.error("Failed to bake scratch model", exception);
            } finally {
                synchronized (scratchBakeLock) {
                    if (bake.hash().equals(runningScratchHash)) runningScratchHash = null;
                }
            }
        }
    }

    private record ScratchBake(FurnitureData data, String hash, int state) {
    }

    public static CompositeBakedModel getModel(FurnitureData data, DynamicAtlas atlas) {
        return getModel(data, data.getHash(), atlas, 0, 0, true);
    }

    public static CompositeBakedModel getModel(FurnitureData data, String hash, DynamicAtlas atlas, int yRot, int state, boolean force) {
        try (var ignored = atlas.bakeLock.acquire()) {
            CachedBakedModelSet cachedBakedModelSet = atlas.knownFurniture.get(hash);
            boolean exist = cachedBakedModelSet != null;

            if (!force && !exist && atlas.isFull()) {
                return null;
            }

            if (exist) {
                atlas.uploadIfDirty();
                return cachedBakedModelSet.get(yRot, state);
            } else {
                float previousUsage = atlas.getUsage();
                int generation = atlas.getCacheGeneration();
                CompositeBlockModel model = FurnitureModelFactory.getModel(data, atlas);
                atlas.uploadIfDirty();

                CachedBakedModelSet modelSet = new CachedBakedModelSet(atlas, model);
                if (generation == atlas.getCacheGeneration() && hash.equals(data.computeHash())) {
                    atlas.knownFurniture.put(hash, modelSet);
                }

                if (force || !atlas.isFull() && atlas.getUsage() >= previousUsage) {
                    return modelSet.get(yRot, state);
                } else {
                    atlas.knownFurniture.remove(hash);
                }
            }
            return null;
        }
    }
}

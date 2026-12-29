package net.conczin.immersive_furniture.client.model;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Transparency;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.data.TransparencyType;
import net.conczin.immersive_furniture.mixin.client.SpriteContentsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class TransparencyManager {
    public static final TransparencyManager INSTANCE = new TransparencyManager();

    private final Map<Identifier, TransparencyType> transparencyCache = new ConcurrentHashMap<>();

    public TransparencyType getTransparencyType(SpriteContents s) {
        return transparencyCache.computeIfAbsent(s.name(), location -> compute(s));
    }

    public void clear() {
        transparencyCache.clear();
    }

    public boolean isCornerTransparent(SpriteContents s) {
        try {
            NativeImage image = ((SpriteContentsAccessor) s).getMipLevelData()[0];
            return (ARGB.alpha(image.getPixel(0, 0)) < 128)
                    && (ARGB.alpha(image.getPixel(image.getWidth() - 1, 0)) < 128)
                    && (ARGB.alpha(image.getPixel(image.getWidth() - 1, image.getHeight() - 1)) < 128)
                    && (ARGB.alpha(image.getPixel(0, image.getHeight() - 1)) < 128);
        } catch (IllegalStateException e) {
            warnUnavailableImage(s.name(), e);
            return false;
        }
    }

    private TransparencyType compute(SpriteContents s) {
        try {
            NativeImage image = ((SpriteContentsAccessor) s).getMipLevelData()[0];
            boolean hasTransparency = false;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int alpha = ARGB.alpha(image.getPixel(x, y));
                    if (alpha == 0) {
                        hasTransparency = true;
                    } else if (alpha < 255) {
                        return TransparencyType.TRANSLUCENT;
                    }
                }
            }
            return hasTransparency ? TransparencyType.CUTOUT_MIPPED : TransparencyType.SOLID;
        } catch (IllegalStateException e) {
            warnUnavailableImage(s.name(), e);
            return TransparencyType.TRANSLUCENT;
        }
    }

    private void warnUnavailableImage(Identifier sprite, IllegalStateException e) {
        Common.logger.warn("Sprite image '{}' is unavailable while checking transparency; using a safe fallback.", sprite, e);
    }

    public static void prepare(FurnitureData data) {
        for (FurnitureData.Element element : data.elements) {
            if (element.type == FurnitureData.ElementType.ELEMENT) {
                if (FurnitureModelFactory.shouldReuseBakedTextures(element)) continue;
                BlockState state = (element.material.source == null ? Blocks.AIR : BuiltInRegistries.BLOCK.getValue(element.material.source)).defaultBlockState();
                // Inspect the block's primary sprite transparency as 26.1.2 removed ItemBlockRenderTypes
                MaterialSource source = MaterialRegistry.INSTANCE.getMaterial(element.material.source);
                if (source != null) {
                    element.material.transparency = fromTransparency(source.up().sprite().contents().transparency());
                } else {
                    element.material.transparency = TransparencyType.SOLID;
                }
            }
        }
    }

    public static TransparencyType fromTransparency(Transparency transparency) {
        if (transparency.hasTranslucent()) {
            return TransparencyType.TRANSLUCENT;
        } else if (transparency.hasTransparent()) {
            return TransparencyType.CUTOUT_MIPPED;
        } else {
            return TransparencyType.SOLID;
        }
    }

    public static TransparencyType fromChunkLayer(ChunkSectionLayer layer) {
        return switch (layer) {
            case TRANSLUCENT -> TransparencyType.TRANSLUCENT;
            case CUTOUT -> TransparencyType.CUTOUT;
            case SOLID -> TransparencyType.SOLID;
        };
    }

    public static ChunkSectionLayer toChunkLayer(TransparencyType type) {
        return switch (type) {
            case TRANSLUCENT -> ChunkSectionLayer.TRANSLUCENT;
            case CUTOUT, CUTOUT_MIPPED -> ChunkSectionLayer.CUTOUT;
            case SOLID -> ChunkSectionLayer.SOLID;
        };
    }

    public static TransparencyType fromSprite(FurnitureData.Element element) {
        TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        TextureAtlasSprite sprite = atlas.getSprite(element.sprite.sprite);
        return TransparencyManager.INSTANCE.getTransparencyType(sprite.contents());
    }

    public static void heySodiumImInUse(FurnitureData data) {
        TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        for (FurnitureData.Element element : data.elements) {
            if (element.type == FurnitureData.ElementType.SPRITE) {
                atlas.getSprite(element.sprite.sprite);
            }
        }
    }
}

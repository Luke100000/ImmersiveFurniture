package net.conczin.immersive_furniture.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.client.model.DynamicAtlas;
import net.conczin.immersive_furniture.mixin.client.SpriteContentsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

public class AtlasSprite {
    private static int lastBakedAtlasId = -1;
    private static SpriteContents lastBakedSpriteContents;

    public static void syncBakedAtlas() {
        if (!RenderSystem.isOnRenderThread()) {
            Minecraft.getInstance().execute(AtlasSprite::syncBakedAtlas);
            return;
        }
        if (DynamicAtlas.BAKED.getUsage() == 0) {
            return;
        }

        // Fetch sprite
        Identifier location = Common.locate("block/furniture");
        TextureAtlas atlas = Minecraft.getInstance()
                .getAtlasManager()
                .getAtlasOrThrow(AtlasIds.BLOCKS);
        TextureAtlasSprite sprite = atlas.getSprite(location);
        if (!sprite.contents().name().equals(location)) {
            return;
        }

        // Check if sync is required
        int atlasId = DynamicAtlas.BAKED.getLastStateId();
        if (atlasId == lastBakedAtlasId && sprite.contents() == lastBakedSpriteContents) {
            return;
        }

        NativeImage source = DynamicAtlas.BAKED.getPixels();
        if (source == null) return;

        SpriteContents contents = sprite.contents();
        NativeImage[] content = ((SpriteContentsAccessor) contents).getMipLevelData();

        // Copy the main image
        copyRect(source, content[0], 0, 0, contents.width(), contents.height());

        // Create mipmaps
        for (int i = 1; i < content.length; ++i) {
            mipTheMap(content[i - 1], content[i], 0, 0, contents.width() >> i, contents.height() >> i);
        }

        // Upload via Blaze3D CommandEncoder (works on both OpenGL and Vulkan backends)
        GpuTexture destination = atlas.getTexture();
        int destX = Math.round(sprite.getU0() * destination.getWidth(0));
        int destY = Math.round(sprite.getV0() * destination.getHeight(0));
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        for (int i = 0; i < content.length; ++i) {
            encoder.writeToTexture(
                    destination,
                    content[i],
                    i,
                    0,
                    destX >> i,
                    destY >> i,
                    contents.width() >> i,
                    contents.height() >> i,
                    0,
                    0
            );
        }

        lastBakedAtlasId = atlasId;
        lastBakedSpriteContents = sprite.contents();
    }

    private static void copyRect(NativeImage source, NativeImage destination, int xTo, int yTo, int width, int height) {
        for (int i = 0; i < height; ++i) {
            for (int j = 0; j < width; ++j) {
                destination.setPixel(xTo + j, yTo + i, source.getPixel(j, i));
            }
        }
    }

    private static int blend(int... colors) {
        int r = 0, g = 0, b = 0, a = 0;
        for (int c : colors) {
            r += (c >> 16) & 0xFF;
            g += (c >> 8) & 0xFF;
            b += c & 0xFF;
            a = Math.max(a, (c >>> 24) & 0xFF);
        }
        r /= colors.length;
        g /= colors.length;
        b /= colors.length;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static void mipTheMap(NativeImage source, NativeImage destination, int xTo, int yTo, int width, int height) {
        for (int i = 0; i < height; ++i) {
            for (int j = 0; j < width; ++j) {
                int m = blend(
                        source.getPixel(j * 2, i * 2),
                        source.getPixel(j * 2 + 1, i * 2),
                        source.getPixel(j * 2, i * 2 + 1),
                        source.getPixel(j * 2 + 1, i * 2 + 1)
                );
                destination.setPixel(xTo + j, yTo + i, m);
            }
        }
    }
}

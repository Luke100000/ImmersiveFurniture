package net.conczin.immersive_furniture.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.client.model.DynamicAtlas;
import net.conczin.immersive_furniture.mixin.client.SpriteContentsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.Set;

public class AtlasSprite {
    private static SpriteContents lastBakedSpriteContents;

    public static void syncBakedAtlas() {
        if (!RenderSystem.isOnRenderThreadOrInit()) {
            RenderSystem.recordRenderCall(AtlasSprite::syncBakedAtlas);
            return;
        }
        if (DynamicAtlas.BAKED.getUsage() == 0) {
            return;
        }

        // Fetch sprite
        ResourceLocation location = Common.locate("block/furniture");
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(location);
        if (!sprite.contents().name().equals(location)) {
            return;
        }

        NativeImage source = DynamicAtlas.BAKED.getPixels();
        if (source == null) return;

        // The block atlas got rebuilt, sync everything
        Set<Integer> dirtyTiles = DynamicAtlas.BAKED.dirtyTiles;
        int tilesPerRow = DynamicAtlas.BAKED.getSize() / DynamicAtlas.TILE_SIZE;
        if (sprite.contents() != lastBakedSpriteContents) {
            for (int tile = 0; tile < tilesPerRow * tilesPerRow; tile++) dirtyTiles.add(tile);
            lastBakedSpriteContents = sprite.contents();
        }
        if (dirtyTiles.isEmpty()) return;

        Minecraft.getInstance().getTextureManager().getTexture(InventoryMenu.BLOCK_ATLAS).bind();
        for (int tile : dirtyTiles) {
            // Remove first, so a bake finishing during the copy marks it again
            dirtyTiles.remove(tile);
            syncTile(source, sprite, tile % tilesPerRow * DynamicAtlas.TILE_SIZE, tile / tilesPerRow * DynamicAtlas.TILE_SIZE);
        }
    }

    private static void syncTile(NativeImage source, TextureAtlasSprite sprite, int x, int y) {
        NativeImage[] content = ((SpriteContentsAccessor) sprite.contents()).getMipLevelData();
        for (int i = 0; i < content.length; ++i) {
            int size = DynamicAtlas.TILE_SIZE >> i;
            if (i == 0) {
                copyRect(source, content[0], x, y, size, size);
            } else {
                mipTheMap(content[i - 1], content[i], x >> i, y >> i, size, size);
            }
            content[i].upload(i, (sprite.getX() + x) >> i, (sprite.getY() + y) >> i, x >> i, y >> i, size, size, content.length > 1, false);
        }
    }

    private static void copyRect(NativeImage source, NativeImage destination, int x, int y, int width, int height) {
        for (int i = y; i < y + height; ++i) {
            for (int j = x; j < x + width; ++j) {
                destination.setPixelRGBA(j, i, source.getPixelRGBA(j, i));
            }
        }
    }

    private static int blend(int... colors) {
        int r = 0, g = 0, b = 0, a = 0;
        for (int c : colors) {
            r += (c >> 16) & 0xFF;
            g += (c >> 8) & 0xFF;
            b += c & 0xFF;
            a = Math.max(a, (c >> 24) & 0xFF);
        }
        r /= colors.length;
        g /= colors.length;
        b /= colors.length;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static void mipTheMap(NativeImage source, NativeImage destination, int x, int y, int width, int height) {
        for (int i = y; i < y + height; ++i) {
            for (int j = x; j < x + width; ++j) {
                int m = blend(
                        source.getPixelRGBA(j * 2, i * 2),
                        source.getPixelRGBA(j * 2 + 1, i * 2),
                        source.getPixelRGBA(j * 2, i * 2 + 1),
                        source.getPixelRGBA(j * 2 + 1, i * 2 + 1)
                );
                destination.setPixelRGBA(j, i, m);
            }
        }
    }
}
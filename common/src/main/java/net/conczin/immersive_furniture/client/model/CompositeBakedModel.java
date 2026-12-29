package net.conczin.immersive_furniture.client.model;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.data.AtlasIds;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

public class CompositeBakedModel implements BlockStateModelPart {
    private final Map<ChunkSectionLayer, QuadCollection> models;
    private final List<BakedQuad> allQuads;
    private final int materialFlags;
    private final Material.Baked particleMaterial;

    public CompositeBakedModel(Map<ChunkSectionLayer, QuadCollection> models) {
        this.models = models;
        this.allQuads = models.values().stream()
                .flatMap(q -> q.getAll().stream())
                .toList();
        int flags = 0;
        for (QuadCollection q : models.values()) {
            flags |= q.materialFlags();
        }
        this.materialFlags = flags;
        TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        TextureAtlasSprite sprite = allQuads.isEmpty()
                ? atlas.getSprite(MissingTextureAtlasSprite.getLocation())
                : allQuads.getFirst().materialInfo().sprite();
        this.particleMaterial = new Material.Baked(sprite, false);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable Direction direction) {
        if (direction == null) {
            return allQuads;
        }
        return List.of();
    }

    @Override
    public boolean useAmbientOcclusion() {
        return false;
    }

    @Override
    public Material.Baked particleMaterial() {
        return particleMaterial;
    }

    @Override
    public int materialFlags() {
        return materialFlags;
    }

    public Map<ChunkSectionLayer, QuadCollection> getModels() {
        return models;
    }
}

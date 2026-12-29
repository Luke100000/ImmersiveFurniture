package net.conczin.immersive_furniture.client.model;

import net.conczin.immersive_furniture.block.BaseFurnitureBlock;
import net.conczin.immersive_furniture.client.DelayedFurnitureRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.data.AtlasIds;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import java.util.List;

public class FurnitureBakedModelWrapper implements BlockStateModel {
    public static BlockStateModel model = new FurnitureBakedModelWrapper();

    protected static CompositeBakedModel getBakedModel(BlockPos pos, BlockState state) {
        DelayedFurnitureRenderer.Status status = DelayedFurnitureRenderer.INSTANCE.getLoadedStatus(pos);

        // Render it
        if (status.data() != null) {
            int yRot = (int) state.getValue(BaseFurnitureBlock.FACING).getOpposite().toYRot();
            boolean active = state.getValue(BaseFurnitureBlock.ACTIVE);
            return FurnitureModelBaker.getModel(status.data(), status.data().getHash(), DynamicAtlas.BAKED, yRot, active ? 1 : 0, false);
        } else if (!status.done()) {
            // Schedule a re-render
            DelayedFurnitureRenderer.INSTANCE.delayRendering(pos);
        }
        return null;
    }

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
    }

    @Override
    public Material.Baked particleMaterial() {
        return new Material.Baked(
                Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS)
                        .getSprite(Identifier.withDefaultNamespace("block/oak_planks")),
                false
        );
    }

    @Override
    public int materialFlags() {
        return BakedQuad.FLAG_TRANSLUCENT | BakedQuad.FLAG_ANIMATED;
    }

    public static BakedQuad translateQuad(BakedQuad quad, float dx, float dy, float dz) {
        return new BakedQuad(
                new Vector3f(quad.position0()).add(dx, dy, dz),
                new Vector3f(quad.position1()).add(dx, dy, dz),
                new Vector3f(quad.position2()).add(dx, dy, dz),
                new Vector3f(quad.position3()).add(dx, dy, dz),
                quad.packedUV0(),
                quad.packedUV1(),
                quad.packedUV2(),
                quad.packedUV3(),
                quad.direction(),
                quad.materialInfo()
        );
    }
}

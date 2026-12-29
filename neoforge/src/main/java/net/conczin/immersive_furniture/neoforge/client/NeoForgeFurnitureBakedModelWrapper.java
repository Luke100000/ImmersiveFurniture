package net.conczin.immersive_furniture.neoforge.client;

import net.conczin.immersive_furniture.block.BaseFurnitureBlock;
import net.conczin.immersive_furniture.block.entity.FurnitureOffsetHolder;
import net.conczin.immersive_furniture.client.DelayedFurnitureRenderer;
import net.conczin.immersive_furniture.client.model.CompositeBakedModel;
import net.conczin.immersive_furniture.client.model.FurnitureBakedModelWrapper;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import org.jspecify.annotations.Nullable;

import java.util.List;

public class NeoForgeFurnitureBakedModelWrapper extends FurnitureBakedModelWrapper implements DynamicBlockStateModel {
    private record GeometryKey(String hash, int yRot, boolean active, int ox, int oy, int oz) {
    }

    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        DelayedFurnitureRenderer.Status status = DelayedFurnitureRenderer.INSTANCE.getLoadedStatus(pos);
        if (status.data() == null) return null;
        int ox = 8, oy = 8, oz = 8;
        if (level != null) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof FurnitureOffsetHolder holder) {
                ox = holder.getSubOffsetX();
                oy = holder.getSubOffsetY();
                oz = holder.getSubOffsetZ();
            }
        }
        int yRot = (int) state.getValue(BaseFurnitureBlock.FACING).getOpposite().toYRot();
        boolean active = state.getValue(BaseFurnitureBlock.ACTIVE);
        return new GeometryKey(status.data().getHash(), yRot, active, ox, oy, oz);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        CompositeBakedModel model = getBakedModel(pos, state);
        if (model == null) return;

        float dx = 0.0f;
        float dy = 0.0f;
        float dz = 0.0f;
        if (level != null) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof FurnitureOffsetHolder holder) {
                dx = holder.getSubOffsetX() / 16.0f - 0.5f;
                dy = holder.getSubOffsetY() / 16.0f - 0.5f;
                dz = holder.getSubOffsetZ() / 16.0f - 0.5f;
            }
        }

        if (dx == 0.0f && dy == 0.0f && dz == 0.0f) {
            parts.add(model);
        } else {
            float fdx = dx, fdy = dy, fdz = dz;
            List<BakedQuad> translated = model.getModels().values().stream()
                    .flatMap(q -> q.getAll().stream())
                    .map(q -> translateQuad(q, fdx, fdy, fdz))
                    .toList();
            parts.add(new OffsetModelPart(translated, model.particleMaterial(), model.materialFlags()));
        }
    }

    private record OffsetModelPart(List<BakedQuad> quads, Material.Baked particleMaterial, int materialFlags) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? quads : List.of();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }
    }
}

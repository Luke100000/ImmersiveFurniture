package net.conczin.immersive_furniture.fabric.client;

import net.conczin.immersive_furniture.block.BaseFurnitureBlock;
import net.conczin.immersive_furniture.block.entity.FurnitureOffsetHolder;
import net.conczin.immersive_furniture.client.DelayedFurnitureRenderer;
import net.conczin.immersive_furniture.client.model.CompositeBakedModel;
import net.conczin.immersive_furniture.client.model.FurnitureBakedModelWrapper;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.model.ModelHelper;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

public class FabricFurnitureBakedModelWrapper extends FurnitureBakedModelWrapper implements FabricBlockStateModel {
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
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest) {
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
        boolean offset = dx != 0.0f || dy != 0.0f || dz != 0.0f;

        for (QuadCollection collection : model.getModels().values()) {
            for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
                Direction cullFace = ModelHelper.faceFromIndex(i);
                if (cullTest.test(cullFace)) continue;

                List<BakedQuad> quads = collection.getQuads(cullFace);
                for (BakedQuad quad : quads) {
                    BakedQuad q = offset ? translateQuad(quad, dx, dy, dz) : quad;
                    emitter.fromBakedQuad(q);
                    emitter.cullFace(cullFace);
                    emitter.emit();
                }
            }
        }
    }
}

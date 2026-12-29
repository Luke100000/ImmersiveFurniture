package net.conczin.immersive_furniture.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import net.conczin.immersive_furniture.client.model.DynamicAtlas;
import net.conczin.immersive_furniture.client.model.FurnitureModelBaker;
import net.conczin.immersive_furniture.client.model.TransparencyManager;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.item.FurnitureItem;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

public class FurnitureSpecialModelRenderer implements SpecialModelRenderer<FurnitureData> {
    public static final FurnitureSpecialModelRenderer INSTANCE = new FurnitureSpecialModelRenderer();

    @Override
    public void submit(@Nullable FurnitureData data, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, int overlayCoords, boolean hasFoil, int outlineColor) {
        if (data == null) return;
        TransparencyManager.heySodiumImInUse(data);

        float scale = (float) (1.0 / (Math.max(16.0, data.getSize()) / 16.0));
        poseStack.pushPose();
        poseStack.translate(0.5f, 0.5f, 0.5f);
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-data.size.x / 2.0f, -data.size.y / 2.0f, -data.size.z / 2.0f);
        FurnitureBlockEntityRenderer.submitFurniture(data, poseStack, submitNodeCollector, lightCoords, overlayCoords, FurnitureModelBaker.getModel(data, DynamicAtlas.ENTITY), DynamicAtlas.ENTITY);
        poseStack.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(0.0f, 0.0f, 0.0f));
        output.accept(new Vector3f(1.0f, 1.0f, 1.0f));
    }

    @Override
    public FurnitureData extractArgument(ItemStack stack) {
        return FurnitureItem.getData(stack);
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked<FurnitureData> {
        public static final Unbaked INSTANCE = new Unbaked();
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(INSTANCE);

        @Override
        public SpecialModelRenderer<FurnitureData> bake(BakingContext context) {
            return FurnitureSpecialModelRenderer.INSTANCE;
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}

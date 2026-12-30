package net.conczin.immersive_furniture.client.gui;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

public record GuiQuadRenderState(
        RenderPipeline pipeline,
        TextureSetup textureSetup,
        Matrix3x2f pose,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds,
        Consumer<VertexConsumer> builder
) implements GuiElementRenderState {
    public static void submit(
            GuiGraphicsExtractor graphics,
            RenderPipeline pipeline,
            TextureSetup textureSetup,
            float minX, float minY, float maxX, float maxY,
            Consumer<VertexConsumer> builder
    ) {
        GuiGraphicsExtractorAccess accessor = (GuiGraphicsExtractorAccess) graphics;
        ScreenRectangle scissor = accessor.immersiveFurniture$peekScissorStack();
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle rect = new ScreenRectangle(
                (int) Math.floor(minX),
                (int) Math.floor(minY),
                (int) Math.ceil(maxX - minX) + 1,
                (int) Math.ceil(maxY - minY) + 1
        ).transformMaxBounds(pose);
        ScreenRectangle bounds = scissor != null ? scissor.intersection(rect) : rect;
        GuiRenderState renderState = accessor.immersiveFurniture$getGuiRenderState();
        renderState.addGuiElement(new GuiQuadRenderState(pipeline, textureSetup, pose, scissor, bounds, builder));
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
        builder.accept(vertexConsumer);
    }
}

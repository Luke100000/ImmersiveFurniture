package net.conczin.immersive_furniture.client.gui.widgets;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

public class TexturedColorSliderWidget extends ColorSliderWidget {
    private final Identifier texture;

    public TexturedColorSliderWidget(int x, int y, int width, int height, double value, Identifier texture, Consumer<Double> consumer) {
        super(x, y, width, height, value, consumer);

        this.texture = texture;
    }

    @Override
    protected void drawInnerWidget(GuiGraphicsExtractor graphics) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, getX(), getY(), 0, 0, width, height, width, height);
    }
}

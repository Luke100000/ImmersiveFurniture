package net.conczin.immersive_furniture.client.gui.widgets;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.Consumer;

public class ColorSliderWidget extends AbstractWidget {
    private final Consumer<Double> consumer;

    double value;

    int color0;
    int color1;

    public ColorSliderWidget(int x, int y, int width, int height, double value, Consumer<Double> consumer) {
        super(x, y, width, height, Component.literal(""));

        this.consumer = consumer;
        this.value = value;
    }

    protected void drawInnerWidget(GuiGraphicsExtractor graphics) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(getX(), getY() + getHeight());
        graphics.pose().rotate((float) (-Math.PI / 2.0));
        graphics.fillGradient(
                0, 0,
                getHeight(), getWidth(),
                color0, color1
        );
        graphics.pose().popMatrix();
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawInnerWidget(graphics);
        graphics.outline(getX(), getY(), getWidth(), getHeight(), 0xFF000000);

        // Selector
        int x = (int) (getX() + value * getWidth());
        graphics.fill(x - 1, getY(), x + 1, getY() + getHeight(), 0xFF000000);
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
        update(event.x());
        super.onDrag(event, dragX, dragY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (isInArea(event.x(), event.y())) {
            update(event.x());
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean isInArea(double mouseX, double mouseY) {
        return mouseX >= getX() && mouseX <= getX() + width && mouseY >= getY() && mouseY <= getY() + height;
    }

    void update(double mouseX) {
        value = Mth.clamp((mouseX - getX()) / width, 0.0, 1.0);
        consumer.accept(value);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {

    }

    public double getValue() {
        return value;
    }

    public void setValue(double value) {
        this.value = value;
    }

    public void setColor(int color0, int color1) {
        this.color0 = color0;
        this.color1 = color1;
    }
}

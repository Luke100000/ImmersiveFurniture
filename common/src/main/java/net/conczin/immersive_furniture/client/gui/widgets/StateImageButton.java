package net.conczin.immersive_furniture.client.gui.widgets;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class StateImageButton extends LegacyImageButton {
    private boolean enabled = true;

    public StateImageButton(int x, int y, int width, int height, int xTexStart, int yTexStart, Identifier resourceLocation, int textureWidth, int textureHeight, OnPress onPress, Component message) {
        super(x, y, width, height, xTexStart, yTexStart, height, resourceLocation, textureWidth, textureHeight, onPress, message);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int row = !isActive() ? 2 : isEnabled() ? 1 : 0;
        graphics.blit(RenderPipelines.GUI_TEXTURED, resourceLocation, getX(), getY(), xTexStart, yTexStart + row * yDiffTex, width, height, textureWidth, textureHeight);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}

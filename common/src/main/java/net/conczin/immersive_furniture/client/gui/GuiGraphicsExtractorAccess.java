package net.conczin.immersive_furniture.client.gui;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.jspecify.annotations.Nullable;

public interface GuiGraphicsExtractorAccess {
    GuiRenderState immersiveFurniture$getGuiRenderState();

    @Nullable ScreenRectangle immersiveFurniture$peekScissorStack();
}

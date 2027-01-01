package net.conczin.immersive_furniture.mixin.client;

import net.conczin.immersive_furniture.client.gui.GuiGraphicsExtractorAccess;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin implements GuiGraphicsExtractorAccess {
    @Shadow
    @Final
    private GuiRenderState guiRenderState;

    @Shadow
    @Final
    private GuiGraphicsExtractor.ScissorStack scissorStack;

    @Override
    public GuiRenderState immersiveFurniture$getGuiRenderState() {
        return this.guiRenderState;
    }

    @Override
    public @Nullable ScreenRectangle immersiveFurniture$peekScissorStack() {
        return this.scissorStack.peek();
    }
}

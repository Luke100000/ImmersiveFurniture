package net.conczin.immersive_furniture.mixin.client;

import net.conczin.immersive_furniture.client.gui.GuiGraphicsExtractorAccess;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin implements GuiGraphicsExtractorAccess {
    @Shadow
    @Final
    private GuiRenderState guiRenderState;

    @Shadow
    @Final
    private Matrix3x2fStack pose;

    @Unique
    private final Deque<ScreenRectangle> immersiveFurniture$scissors = new ArrayDeque<>();

    @Inject(method = "enableScissor", at = @At("TAIL"))
    private void immersiveFurniture$onEnableScissor(int x0, int y0, int x1, int y1, CallbackInfo ci) {
        ScreenRectangle rect = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformAxisAligned(this.pose);
        ScreenRectangle prev = this.immersiveFurniture$scissors.peekLast();
        this.immersiveFurniture$scissors.addLast(
                prev != null ? Objects.requireNonNullElse(rect.intersection(prev), ScreenRectangle.empty()) : rect
        );
    }

    @Inject(method = "disableScissor", at = @At("TAIL"))
    private void immersiveFurniture$onDisableScissor(CallbackInfo ci) {
        if (!this.immersiveFurniture$scissors.isEmpty()) {
            this.immersiveFurniture$scissors.removeLast();
        }
    }

    @Override
    public GuiRenderState immersiveFurniture$getGuiRenderState() {
        return this.guiRenderState;
    }

    @Override
    public @Nullable ScreenRectangle immersiveFurniture$peekScissorStack() {
        return this.immersiveFurniture$scissors.peekLast();
    }
}

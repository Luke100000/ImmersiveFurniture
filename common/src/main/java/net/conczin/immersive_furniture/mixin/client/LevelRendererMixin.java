package net.conczin.immersive_furniture.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.conczin.immersive_furniture.client.renderer.FurnitureOutlineRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "renderHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;DDDLnet/minecraft/client/renderer/state/level/BlockOutlineRenderState;IF)V", at = @At("HEAD"), cancellable = true)
    private void immersiveFurniture$onRenderLevel(PoseStack poseStack, VertexConsumer consumer, double camX, double camY, double camZ, BlockOutlineRenderState state, int color, float width, CallbackInfo ci) {
        if (minecraft.player == null || minecraft.level == null) return;

        // Placement preview
        if (minecraft.hitResult instanceof BlockHitResult blockHitResult
                && FurnitureOutlineRenderer.renderPlacementPreview(poseStack, consumer, minecraft.player, blockHitResult, camX, camY, camZ, width)) {
            ci.cancel();
            return;
        }

        // Regular outline for placed furniture
        if (FurnitureOutlineRenderer.renderPlacedOutline(poseStack, consumer, minecraft.level, minecraft.player, state.pos(), minecraft.level.getBlockState(state.pos()), camX, camY, camZ, width)) {
            ci.cancel();
        }
    }
}

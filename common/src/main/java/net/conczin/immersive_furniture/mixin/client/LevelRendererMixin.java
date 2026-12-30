package net.conczin.immersive_furniture.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.conczin.immersive_furniture.client.renderer.FurnitureOutlineRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
    private void immersiveFurniture$onSubmitBlockOutline(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, LevelRenderState levelRenderState, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockOutlineRenderState state = levelRenderState.blockOutlineRenderState;
        if (minecraft.player == null || minecraft.level == null || state == null) return;

        Vec3 cam = levelRenderState.cameraRenderState.pos;
        float width = minecraft.gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
        boolean placement = minecraft.hitResult instanceof BlockHitResult blockHitResult
                && minecraft.player.getMainHandItem().getItem() instanceof net.conczin.immersive_furniture.item.FurnitureItem;
        boolean placed = !placement && (
                minecraft.level.getBlockState(state.pos()).getBlock() instanceof net.conczin.immersive_furniture.block.BaseFurnitureBlock
                        || minecraft.level.getBlockState(state.pos()).getBlock() instanceof net.conczin.immersive_furniture.block.FurnitureProxyBlock
        );

        if (!placement && !placed) return;

        submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, consumer) -> {
            PoseStack localPose = new PoseStack();
            localPose.last().pose().set(pose.pose());
            localPose.last().normal().set(pose.normal());
            if (placement) {
                FurnitureOutlineRenderer.renderPlacementPreview(localPose, consumer, minecraft.player, (BlockHitResult) minecraft.hitResult, cam.x, cam.y, cam.z, width);
            } else {
                FurnitureOutlineRenderer.renderPlacedOutline(localPose, consumer, minecraft.level, minecraft.player, state.pos(), minecraft.level.getBlockState(state.pos()), cam.x, cam.y, cam.z, width);
            }
        });
        ci.cancel();
    }
}

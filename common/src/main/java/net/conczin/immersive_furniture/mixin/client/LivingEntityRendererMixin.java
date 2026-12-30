package net.conczin.immersive_furniture.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.conczin.immersive_furniture.InteractionManager;
import net.conczin.immersive_furniture.client.SleepingOffsetAccess;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState> {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void immersiveFurniture$extractRenderState(T entity, S state, float partialTicks, CallbackInfo ci) {
        if (state instanceof SleepingOffsetAccess access) {
            InteractionManager.Interaction interaction = InteractionManager.INSTANCE.getInteraction(entity);
            if (entity.isSleeping() && interaction != null) {
                float yaw = interaction.offset().rotation();
                double stepX = Math.cos(yaw * Math.PI / 180.0 + Math.PI / 2.0);
                double stepZ = Math.sin(yaw * Math.PI / 180.0 + Math.PI / 2.0);
                float eyeHeight = entity.getEyeHeight(Pose.STANDING) - 0.1F;
                access.immersiveFurniture$setSleepingOffset((float) stepX * eyeHeight, (float) stepZ * eyeHeight);
            } else {
                access.immersiveFurniture$setSleepingOffset(0.0F, 0.0F);
            }
        }
    }

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V")
    )
    private void immersiveFurniture$submit(S state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera, CallbackInfo ci) {
        if (state.hasPose(Pose.SLEEPING) && state instanceof SleepingOffsetAccess access) {
            float ox = access.immersiveFurniture$getSleepingOffsetX();
            float oz = access.immersiveFurniture$getSleepingOffsetZ();
            if (ox != 0.0F || oz != 0.0F) {
                poseStack.translate(ox, 0.0F, oz);
            }
        }
    }
}

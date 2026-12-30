package net.conczin.immersive_furniture.mixin;

import net.conczin.immersive_furniture.InteractionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity {
    public LivingEntityMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Shadow
    public abstract Optional<BlockPos> getSleepingPos();

    @Shadow
    public abstract boolean isSleeping();

    @Shadow
    public abstract void setSleepingPos(BlockPos pos);

    @Inject(method = "checkBedExists()Z", at = @At("HEAD"), cancellable = true)
    private void immersiveFurniture$checkBedExists(CallbackInfoReturnable<Boolean> cir) {
        Optional<BlockPos> sleepingPos = this.getSleepingPos();
        if (sleepingPos.isPresent() && InteractionManager.isFurnitureBed(this.level(), sleepingPos.get())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getBedOrientation()Lnet/minecraft/core/Direction;", at = @At("HEAD"), cancellable = true)
    private void immersiveFurniture$getBedOrientation(CallbackInfoReturnable<Direction> cir) {
        Optional<BlockPos> sleepingPos = this.getSleepingPos();
        if (sleepingPos.isPresent() && InteractionManager.isFurnitureBed(this.level(), sleepingPos.get())) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "startSleeping(Lnet/minecraft/core/BlockPos;)Z", at = @At("HEAD"), cancellable = true)
    private void immersiveFurniture$startSleeping(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (InteractionManager.isFurnitureBed(this.level(), pos)) {
            if (this.isPassenger()) {
                this.stopRiding();
            }
            immersiveFurniture$MoveToBed();
            this.setPose(Pose.SLEEPING);
            this.setSleepingPos(pos);
            this.setDeltaMovement(Vec3.ZERO);
            this.needsSync = true;
            if ((Object) this instanceof Player player) {
                ((PlayerAccessor) player).immersiveFurniture$setSleepCounter(0);
            }
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "setPosToBed(Lnet/minecraft/core/BlockPos;)Z", at = @At("HEAD"), cancellable = true)
    private void immersiveFurniture$setPosToBed(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (InteractionManager.isFurnitureBed(this.level(), pos)) {
            immersiveFurniture$MoveToBed();
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void immersiveFurniture$tick(CallbackInfo ci) {
        if (isSleeping()) {
            immersiveFurniture$MoveToBed();
        }
    }

    @Unique
    private void immersiveFurniture$MoveToBed() {
        InteractionManager.Interaction interaction = InteractionManager.INSTANCE.getInteraction((LivingEntity) (Object) this);
        if (interaction != null) {
            float rotation = interaction.offset().rotation();
            setYRot(-rotation - 90f);
            setYBodyRot(-rotation - 90f);
            setYHeadRot(-rotation - 90f);

            Vector3d position = new Vector3d(
                    interaction.pos().getX() + (double) interaction.offset().offset().x(),
                    interaction.pos().getY() + (double) interaction.offset().offset().y(),
                    interaction.pos().getZ() + (double) interaction.offset().offset().z()
            );
            setPos(position.x, position.y, position.z);
        }
    }

}

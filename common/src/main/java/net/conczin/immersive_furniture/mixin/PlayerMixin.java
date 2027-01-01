package net.conczin.immersive_furniture.mixin;

import net.conczin.immersive_furniture.InteractionManager;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin {
    // Vanilla only wakes players up when they sleep in a bed block
    @Inject(method = "tick", at = @At("TAIL"))
    private void immersiveFurniture$wakeUp(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (!player.level().isClientSide()
            && player.getSleepingPos().filter(pos -> InteractionManager.isFurnitureBed(player.level(), pos)).isPresent()
            && !player.level().environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, player.position()).canSleep(player.level())) {
            player.stopSleepInBed(false, true);
        }
    }
}

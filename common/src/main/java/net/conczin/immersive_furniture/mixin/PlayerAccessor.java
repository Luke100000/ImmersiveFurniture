package net.conczin.immersive_furniture.mixin;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Player.class)
public interface PlayerAccessor {
    @Accessor("sleepCounter")
    void immersiveFurniture$setSleepCounter(int sleepCounter);
}

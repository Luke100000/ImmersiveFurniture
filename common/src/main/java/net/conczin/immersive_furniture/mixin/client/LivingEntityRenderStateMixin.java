package net.conczin.immersive_furniture.mixin.client;

import net.conczin.immersive_furniture.client.SleepingOffsetAccess;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public class LivingEntityRenderStateMixin implements SleepingOffsetAccess {
    @Unique
    private float immersiveFurniture$sleepingOffsetX;

    @Unique
    private float immersiveFurniture$sleepingOffsetZ;

    @Override
    public void immersiveFurniture$setSleepingOffset(float x, float z) {
        this.immersiveFurniture$sleepingOffsetX = x;
        this.immersiveFurniture$sleepingOffsetZ = z;
    }

    @Override
    public float immersiveFurniture$getSleepingOffsetX() {
        return this.immersiveFurniture$sleepingOffsetX;
    }

    @Override
    public float immersiveFurniture$getSleepingOffsetZ() {
        return this.immersiveFurniture$sleepingOffsetZ;
    }
}

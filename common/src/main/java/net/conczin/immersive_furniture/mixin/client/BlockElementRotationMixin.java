package net.conczin.immersive_furniture.mixin.client;

import net.conczin.immersive_furniture.client.model.MultiAxisRotation;
import net.minecraft.client.renderer.block.model.BlockElementRotation;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockElementRotation.class)
public class BlockElementRotationMixin implements MultiAxisRotation {
    @Unique
    private Quaternionf immersiveFurniture$rotation;

    @Override
    public void immersiveFurniture$setRotation(Quaternionf rotation) {
        immersiveFurniture$rotation = rotation;
    }

    @Override
    public Quaternionf immersiveFurniture$getRotation() {
        return immersiveFurniture$rotation;
    }
}

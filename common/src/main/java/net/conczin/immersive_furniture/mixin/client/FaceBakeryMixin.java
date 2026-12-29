package net.conczin.immersive_furniture.mixin.client;

import net.conczin.immersive_furniture.client.model.MultiAxisRotation;
import net.minecraft.client.renderer.block.model.BlockElementRotation;
import net.minecraft.client.renderer.block.model.FaceBakery;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FaceBakery.class)
public class FaceBakeryMixin {
    @Inject(method = "applyElementRotation", at = @At("HEAD"), cancellable = true)
    private void immersiveFurniture$applyElementRotation(Vector3f pos, BlockElementRotation element, CallbackInfo ci) {
        if (element == null) return;
        Quaternionf rotation = ((MultiAxisRotation) (Object) element).immersiveFurniture$getRotation();
        if (rotation != null) {
            rotation.transform(pos.sub(element.origin())).add(element.origin());
            ci.cancel();
        }
    }
}

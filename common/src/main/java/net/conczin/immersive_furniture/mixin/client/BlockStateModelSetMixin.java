package net.conczin.immersive_furniture.mixin.client;

import net.conczin.immersive_furniture.block.BaseFurnitureBlock;
import net.conczin.immersive_furniture.client.model.FurnitureBakedModelWrapper;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockStateModelSet.class)
public class BlockStateModelSetMixin {
    @Inject(method = "get(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;", at = @At("HEAD"), cancellable = true)
    private void onGetBlockModel(BlockState state, CallbackInfoReturnable<BlockStateModel> cir) {
        if (state != null && state.getBlock() instanceof BaseFurnitureBlock) {
            cir.setReturnValue(FurnitureBakedModelWrapper.model);
        }
    }
}

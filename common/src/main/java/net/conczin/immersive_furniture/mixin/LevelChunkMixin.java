package net.conczin.immersive_furniture.mixin;

import net.conczin.immersive_furniture.block.entity.FurnitureBlockEntity;
import net.conczin.immersive_furniture.config.Config;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LevelChunk.class)
public class LevelChunkMixin {
    // Optional, as another mod taking over this call only costs disk space
    @Redirect(method = "getBlockEntityNbtForSaving", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/BlockEntity;saveWithFullMetadata(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;"), require = 0)
    private CompoundTag immersiveFurniture$saveAsHash(BlockEntity blockEntity, HolderLookup.Provider registries) {
        if (blockEntity instanceof FurnitureBlockEntity furniture && Config.getInstance().saveAsHash) {
            return furniture.saveCompact(() -> furniture.saveWithFullMetadata(registries));
        }
        return blockEntity.saveWithFullMetadata(registries);
    }
}

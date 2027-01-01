package net.conczin.immersive_furniture.block.entity;

import net.conczin.immersive_furniture.block.BaseFurnitureBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public abstract class AbstractFurnitureBlockEntity extends BlockEntity implements FurnitureOffsetHolder {
    private int subOffsetX = DEFAULT_OFFSET;
    private int subOffsetY = DEFAULT_OFFSET;
    private int subOffsetZ = DEFAULT_OFFSET;

    protected AbstractFurnitureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public int getSubOffsetX() {
        return subOffsetX;
    }

    @Override
    public int getSubOffsetY() {
        return subOffsetY;
    }

    @Override
    public int getSubOffsetZ() {
        return subOffsetZ;
    }

    @Override
    public void setSubOffset(int subOffsetX, int subOffsetY, int subOffsetZ, boolean sync) {
        int clampedX = clamp(subOffsetX);
        int clampedY = clamp(subOffsetY);
        int clampedZ = clamp(subOffsetZ);
        if (clampedX == this.subOffsetX && clampedY == this.subOffsetY && clampedZ == this.subOffsetZ) {
            return;
        }
        this.subOffsetX = clampedX;
        this.subOffsetY = clampedY;
        this.subOffsetZ = clampedZ;
        if (sync) {
            setChanged();
            if (level != null) {
                BlockState state = getBlockState();
                level.sendBlockUpdated(worldPosition, state, state, 3);
            }
        }
    }

    private static int clamp(int value) {
        return Mth.clamp(value, 0, 16);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("SubOffsetX", subOffsetX);
        output.putInt("SubOffsetY", subOffsetY);
        output.putInt("SubOffsetZ", subOffsetZ);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);

        int oldX = subOffsetX;
        int oldY = subOffsetY;
        int oldZ = subOffsetZ;
        subOffsetX = clamp(input.getIntOr("SubOffsetX", DEFAULT_OFFSET));
        subOffsetY = clamp(input.getIntOr("SubOffsetY", DEFAULT_OFFSET));
        subOffsetZ = clamp(input.getIntOr("SubOffsetZ", DEFAULT_OFFSET));

        if (level != null && level.isClientSide() && (oldX != subOffsetX || oldY != subOffsetY || oldZ != subOffsetZ)) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && state.getBlock() instanceof BaseFurnitureBlock block) {
            block.removeParts(state, level, pos);
        }
    }
}

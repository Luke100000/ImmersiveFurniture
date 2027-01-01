package net.conczin.immersive_furniture.block;

import net.conczin.immersive_furniture.block.entity.FurnitureOffsetHolder;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A proxy block used for multi-block furniture structures.
 * It forwards interactions to the base furniture block and
 * gets destroyed when the base block is destroyed.
 */
public class FurnitureProxyBlock extends Block implements SimpleWaterloggedBlock {
    public static final IntegerProperty OFFSET_X = IntegerProperty.create("offset_x", 0, 3);
    public static final IntegerProperty OFFSET_Y = IntegerProperty.create("offset_y", 0, 3);
    public static final IntegerProperty OFFSET_Z = IntegerProperty.create("offset_z", 0, 3);
    public static final DirectionProperty FACING = BaseFurnitureBlock.FACING;
    public static final BooleanProperty WATERLOGGED = BaseFurnitureBlock.WATERLOGGED;

    public FurnitureProxyBlock(Properties properties) {
        super(properties);

        registerDefaultState(
                this.stateDefinition.any()
                        .setValue(OFFSET_X, 0)
                        .setValue(OFFSET_Y, 0)
                        .setValue(OFFSET_Z, 0)
                        .setValue(FACING, Direction.NORTH)
                        .setValue(WATERLOGGED, false)
        );
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OFFSET_X, OFFSET_Y, OFFSET_Z, FACING, WATERLOGGED);
    }

    /**
     * Get the base block position from this proxy block
     */
    public BlockPos getBasePos(BlockState state, BlockPos pos) {
        Direction direction = state.getValue(FACING);
        int offsetX = state.getValue(OFFSET_X);
        int offsetY = state.getValue(OFFSET_Y);
        int offsetZ = state.getValue(OFFSET_Z);
        return BaseFurnitureBlock.getProxyPosition(pos, direction, -offsetX, -offsetY, -offsetZ);
    }

    /**
     * Get the block state without loading a chunk or waiting for one
     */
    @Nullable
    protected BlockState getLoadedBlockState(LevelReader level, BlockPos pos) {
        int chunkX = SectionPos.blockToSectionCoord(pos.getX());
        int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());
        // getChunk blocks off-thread and waits for pending chunks, getChunkNow returns null instead
        ChunkAccess chunk = level instanceof ServerLevel serverLevel
                ? serverLevel.getChunkSource().getChunkNow(chunkX, chunkZ)
                : level.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
        if (chunk == null) return null;
        return chunk.getBlockState(pos);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter blockGetter, BlockPos pos, CollisionContext context) {
        VoxelShape shape = resolveShape(state, blockGetter, pos);
        return shape != null && !shape.isEmpty() ? shape : Block.box(4, 4, 4, 12, 12, 12);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter blockGetter, BlockPos pos, CollisionContext context) {
        VoxelShape shape = resolveShape(state, blockGetter, pos);
        return shape != null ? shape : super.getCollisionShape(state, blockGetter, pos, context);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Override
    public VoxelShape getVisualShape(BlockState state, BlockGetter blockGetter, BlockPos pos, CollisionContext context) {
        return BaseFurnitureBlock.isSleptInBy(context, getBasePos(state, pos))
                ? Shapes.empty()
                : super.getVisualShape(state, blockGetter, pos, context);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        // Let the mallet handle the click instead of sitting or toggling
        if (stack.is(Items.MALLET)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // Forward the interaction to the base block
        BlockPos basePos = getBasePos(state, pos);
        BlockState baseState = getLoadedBlockState(level, basePos);

        if (baseState != null) {
            // Adjust the hit position
            BlockHitResult adjustedHit = new BlockHitResult(
                    hit.getLocation(),
                    hit.getDirection(),
                    basePos,
                    hit.isInside()
            );

            if (canRedispatch(player, pos, basePos, baseState)) {
                ServerPlayer serverPlayer = (ServerPlayer) player;
                return serverPlayer.gameMode.useItemOn(
                        serverPlayer, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, adjustedHit
                );
            }
            return baseState.useWithoutItem(level, player, adjustedHit);
        }

        return InteractionResult.PASS;
    }

    private boolean canRedispatch(Player player, BlockPos pos, BlockPos basePos, BlockState baseState) {
        return player instanceof ServerPlayer
                && !basePos.equals(pos)
                && !(baseState.getBlock() instanceof FurnitureProxyBlock);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // When proxy is destroyed, destroy the base block too if it exists
        if (!level.isClientSide) {
            BlockPos basePos = getBasePos(state, pos);
            BlockState baseState = getLoadedBlockState(level, basePos);
            if (baseState != null && baseState.getBlock() instanceof BaseFurnitureBlock furnitureBlock) {
                furnitureBlock.playerWillDestroy(level, basePos, baseState, player);
                level.destroyBlock(basePos, !player.isCreative());
            }
        }

        super.playerWillDestroy(level, pos, state, player);
        return state;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        // Explosions and the like take single parts, the base breaks a tick later unless it got taken too
        if (!state.is(newState.getBlock())) {
            BlockPos basePos = getBasePos(state, pos);
            BlockState baseState = getLoadedBlockState(level, basePos);
            if (baseState != null && baseState.getBlock() instanceof BaseFurnitureBlock) {
                level.scheduleTick(basePos, baseState.getBlock(), 1);
            }
        }

        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor level, BlockPos currentPos, BlockPos facingPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(currentPos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }

        // Structure templates place the base after its parts, so only check a tick later
        if (isOrphan(state, level, currentPos)) {
            level.scheduleTick(currentPos, this, 1);
        }

        return super.updateShape(state, facing, facingState, level, currentPos, facingPos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (isOrphan(state, level, pos)) {
            level.removeBlock(pos, false);
        }
    }

    private boolean isOrphan(BlockState state, LevelReader level, BlockPos pos) {
        BlockState baseState = getLoadedBlockState(level, getBasePos(state, pos));
        return baseState != null && !(baseState.getBlock() instanceof BaseFurnitureBlock);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        BlockPos basePos = getBasePos(state, pos);
        BlockState baseState = getLoadedBlockState(level, basePos);
        if (baseState != null && baseState.getBlock() instanceof BaseFurnitureBlock baseBlock) {
            return baseBlock.getCloneItemStack(level, basePos, baseState);
        }
        return ItemStack.EMPTY;
    }

    private VoxelShape resolveShape(BlockState state, BlockGetter blockGetter, BlockPos pos) {
        if (!(blockGetter instanceof LevelReader level)) {
            return null;
        }
        BlockPos basePos = getBasePos(state, pos);
        BlockState baseState = getLoadedBlockState(level, basePos);
        if (baseState == null || !(baseState.getBlock() instanceof BaseFurnitureBlock baseBlock)) {
            return null;
        }
        FurnitureData data = baseBlock.getData(baseState, level, basePos);
        if (data == null) {
            return null;
        }
        VoxelShape shape = data.getShapeLazy(
                state.getValue(FACING),
                baseState.getValue(BaseFurnitureBlock.ACTIVE) ? 1 : 0,
                state.getValue(OFFSET_X),
                state.getValue(OFFSET_Y),
                state.getValue(OFFSET_Z)
        );
        if (shape == null) {
            return null;
        }
        if (level.getBlockEntity(basePos) instanceof FurnitureOffsetHolder holder) {
            double offsetX = holder.getSubOffsetX() / 16.0D - 0.5D;
            double offsetY = holder.getSubOffsetY() / 16.0D - 0.5D;
            double offsetZ = holder.getSubOffsetZ() / 16.0D - 0.5D;
            if (offsetX != 0.0D || offsetY != 0.0D || offsetZ != 0.0D) {
                shape = shape.move(offsetX, offsetY, offsetZ);
            }
        }
        return shape;
    }
}

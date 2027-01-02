package net.conczin.immersive_furniture.block;

import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.InteractionManager;
import net.conczin.immersive_furniture.block.entity.FurnitureBlockEntity;
import net.conczin.immersive_furniture.block.entity.FurnitureOffsetHolder;
import net.conczin.immersive_furniture.config.Config;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.entity.SittingEntity;
import net.conczin.immersive_furniture.item.FurnitureItem;
import net.conczin.immersive_furniture.item.Items;
import net.conczin.immersive_furniture.network.Network;
import net.conczin.immersive_furniture.network.s2c.FurnitureInteractMessage;
import net.conczin.immersive_furniture.network.s2c.PoseOffsetMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public abstract class BaseFurnitureBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public BaseFurnitureBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        // Let the mallet handle the click instead of sitting or toggling
        if (stack.is(Items.MALLET)) {
            return InteractionResult.PASS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        FurnitureData data = getData(state, level, pos);
        if (data != null) {
            // Find closest pose element
            Vec3 subOffset = getSubOffset(level, pos);
            Vec3 click = new Vec3(
                    hit.getLocation().x - pos.getX() - subOffset.x,
                    hit.getLocation().y - pos.getY() - subOffset.y,
                    hit.getLocation().z - pos.getZ() - subOffset.z
            );
            FurnitureData.PoseOffset offset = data.getClosestPose(click, state.getValue(FACING));
            if (offset != null && offset.pose() == Pose.SLEEPING) {
                offset = shift(offset, subOffset);
            }

            // Interact with the pose
            boolean consume = false;
            if (offset != null) {
                // Remember interaction for the player for some injection purposes
                InteractionManager.INSTANCE.addInteraction(player, pos, offset);
                if (offset.pose() == Pose.SLEEPING) {
                    startSleeping(pos, player, offset);
                } else if (offset.pose() == Pose.SITTING) {
                    startSitting(data, level, pos, state.getValue(FACING), player, offset);
                }
                consume = true;
            }

            consume = trigger(data, state, level, pos, data.toggleWithRightClick) || consume;

            return consume ? (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER) : InteractionResult.PASS;
        } else {
            return InteractionResult.PASS;
        }
    }

    public boolean trigger(FurnitureData data, BlockState state, Level level, BlockPos pos, boolean toggle) {
        boolean consume = false;

        // This furniture can be toggled with a right-click
        if (toggle) {
            state = state.cycle(ACTIVE);
            state = toggleLight(data, state, level, pos);
            level.setBlock(pos, state, data.getUniqueSolidStates().size() > 1 ? 3 : 7);
            consume = true;
        }

        // This furniture has sound or particle effects
        boolean active = state.getValue(ACTIVE);
        boolean hasInteractEffects = data.hasInteractEffects(active ? 1 : 0);
        if (level instanceof ServerLevel serverLevel && hasInteractEffects) {
            FurnitureInteractMessage message = new FurnitureInteractMessage(pos, active);
            int maxDist = Config.getInstance().maximumInteractDistance;
            serverLevel.getServer().getPlayerList().getPlayers().forEach(p -> {
                double dist = pos.distToCenterSqr(p.getX(), p.getY(), p.getZ());
                if (maxDist <= 0 || dist < maxDist * maxDist) Network.sendToPlayer(message, p);
            });
            consume = true;
        } else if (level.isClientSide() && hasInteractEffects) {
            consume = true;
        }

        return consume;
    }

    public BlockState toggleLight(FurnitureData data, BlockState state, Level level, BlockPos pos) {
        return state;
    }

    public void onInteract(Level level, BlockState blockState, BlockPos pos, boolean active, Player player) {
        FurnitureData data = getData(blockState, level, pos);
        if (data != null) {
            Direction facing = blockState.getValue(FACING);
            int state = active ? 1 : 0;
            data.playInteractSound(level, pos, state, player);
            data.emitInteractParticles(pos, facing, state, player, level::addParticle, false);
        }
    }

    private static FurnitureData.PoseOffset shift(FurnitureData.PoseOffset offset, Vec3 by) {
        Vector3f shifted = new Vector3f(offset.offset()).add((float) by.x, (float) by.y, (float) by.z);
        return new FurnitureData.PoseOffset(shifted, offset.pose(), offset.rotation());
    }

    private static void startSleeping(BlockPos pos, Player player, FurnitureData.PoseOffset offset) {
        if (player.level().isClientSide()) return;

        if (player instanceof ServerPlayer serverPlayer) {
            PoseOffsetMessage message = new PoseOffsetMessage(pos, offset, serverPlayer);
            Network.sendToAllPlayers(serverPlayer.level().getServer(), message);
        }

        // Vanilla's checks only take a bed block, which provides the bed rule and the statistic
        AbstractBedBlock bed = (AbstractBedBlock) net.minecraft.world.level.block.Blocks.BED.red();
        player.startSleepInBed(bed, player.level().getBlockState(pos), bed.getBedRule(player.level(), pos), pos).ifLeft(problem -> {
            if (problem.message() != null) {
                player.sendOverlayMessage(problem.message());
            }
        });

        // Vanilla only sets a spawn where the bed is usable, but ignores it on anything but beds unless forced
        if (player instanceof ServerPlayer serverPlayer
            && serverPlayer.getRespawnConfig() != null
            && pos.equals(serverPlayer.getRespawnConfig().respawnData().pos())
            && player.level().dimension() == serverPlayer.getRespawnConfig().respawnData().dimension()) {
            serverPlayer.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(player.level().dimension(), pos, player.getYRot(), player.getXRot()), true), true);
        }
    }

    private static void startSitting(FurnitureData data, Level level, BlockPos pos, Direction direction, Player player, FurnitureData.PoseOffset offset) {
        // Create an entity to fake sitting
        if (!level.isClientSide()) {
            // Get sub-offset from block entity
            Vec3 subOffset = getSubOffset(level, pos);

            Vec3 position = new Vec3(
                    pos.getX() + (double) offset.offset().x + subOffset.x,
                    pos.getY() + (double) offset.offset().y + subOffset.y,
                    pos.getZ() + (double) offset.offset().z + subOffset.z
            );
            SittingEntity sittingEntity = new SittingEntity(level, position, pos, data.size, direction, new Vec3(player.getX(), player.getY(), player.getZ()));
            sittingEntity.setYRot(offset.rotation());
            level.addFreshEntity(sittingEntity);
            player.startRiding(sittingEntity);
            sittingEntity.clampRotation(player);
        }
        player.needsSync = true;
    }

    abstract public FurnitureData getData(BlockState state, BlockGetter level, BlockPos pos);

    @Override
    public void animateTick(BlockState blockState, Level level, BlockPos pos, RandomSource random) {
        FurnitureData data = getData(blockState, level, pos);
        if (data != null) {
            Direction facing = blockState.getValue(FACING);
            int state = blockState.getValue(ACTIVE) ? 1 : 0;
            data.tick(level, pos, state, facing, random, level::addParticle, false, false);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = getOffsetShape(state, level, pos);
        return shape != null && !shape.isEmpty() ? shape : Block.box(2, 2, 2, 14, 14, 14);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = getOffsetShape(state, level, pos);
        return shape != null ? shape : super.getCollisionShape(state, level, pos, context);
    }

    // Only the camera asks for this, and should ignore the beds shape.
    @Override
    public VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isSleptInBy(context, pos) ? Shapes.empty() : super.getVisualShape(state, level, pos, context);
    }

    static boolean isSleptInBy(CollisionContext context, BlockPos pos) {
        return context instanceof EntityCollisionContext entityContext
               && entityContext.getEntity() instanceof LivingEntity sleeper
               && sleeper.getSleepingPos().filter(pos::equals).isPresent();
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
        if (!state.getValue(BlockStateProperties.WATERLOGGED) && fluidState.getType() == Fluids.WATER) {
            level.setBlock(pos, state.setValue(WATERLOGGED, true), 3);
            level.scheduleTick(pos, fluidState.getType(), fluidState.getType().getTickDelay(level));
            return true;
        }
        return false;
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        if (state.getValue(WATERLOGGED)) {
            return Fluids.WATER.getSource(false);
        }
        return super.getFluidState(state);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public Item asItem() {
        return Items.FURNITURE;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return createStack(getData(state, level, pos));
    }

    private ItemStack createStack(FurnitureData data) {
        ItemStack itemStack = new ItemStack(asItem());
        if (data != null) {
            FurnitureItem.setData(itemStack, data);
        }
        return itemStack;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType pathComputationType) {
        return false;
    }

    @Override
    public boolean isPossibleToRespawnInThis(BlockState state) {
        // Furniture is forced solid, which vanilla would otherwise reject as a respawn point
        return true;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        // The block is usually gone by now, so its block entity has to come from the loot context
        FurnitureData data = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof FurnitureBlockEntity blockEntity
                ? blockEntity.getData()
                : getData(state, params.getLevel(), BlockPos.containing(params.getParameter(LootContextParams.ORIGIN)));
        return List.of(createStack(data));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level.isClientSide()) {
            Common.clientHandler.stopFurnitureSounds(pos);
        }

        super.playerWillDestroy(level, pos, state, player);
        return state;
    }

    // Called by the block entity however the base block gets destroyed
    public void removeParts(BlockState state, Level level, BlockPos pos) {
        FurnitureData data = getData(state, level, pos);
        if (data != null) {
            Direction facing = state.getValue(FACING);
            for (BlockPos proxyPos : getProxyPositions(data, pos, facing)) {
                if (level.getBlockState(proxyPos).getBlock() instanceof FurnitureProxyBlock) {
                    level.removeBlock(proxyPos, false);
                }
            }

            // Unmount all entities sitting on the furniture
            BlockPos corner = getProxyPosition(pos, facing, data.size.x - 1, data.size.y - 1, data.size.z - 1);
            level.getEntitiesOfClass(SittingEntity.class, AABB.encapsulatingFullBlocks(pos, corner).inflate(1.0f)).forEach(Entity::ejectPassengers);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Scheduled by removed proxies, though /clone also copies it over to intact furniture
        FurnitureData data = getData(state, level, pos);
        if (data != null && getProxyPositions(data, pos, state.getValue(FACING)).stream()
                .anyMatch(proxyPos -> !(level.getBlockState(proxyPos).getBlock() instanceof FurnitureProxyBlock))) {
            level.destroyBlock(pos, true);
        }
    }

    // Redstone behavior section

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState blockState, Level level, BlockPos pos, Direction direction) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean isMoving) {
        if (!level.isClientSide()) {
            boolean powered = level.hasNeighborSignal(pos);
            if (powered != state.getValue(POWERED)) {
                FurnitureData data = getData(state, level, pos);
                if (data != null) {
                    state = state.setValue(POWERED, powered).setValue(ACTIVE, powered);
                    state = toggleLight(data, state, level, pos);
                    level.setBlock(pos, state, data.getUniqueSolidStates().size() > 1 ? 3 : 7);
                    trigger(data, state, level, pos, false);
                }
            }
        }
    }

    /**
     * Get the position of a proxy block based on facing and offset
     */
    public static BlockPos getProxyPosition(BlockPos basePos, Direction facing, int offsetX, int offsetY, int offsetZ) {
        int dx = 0, dz = 0;

        switch (facing) {
            case NORTH:
                dz = offsetZ;
                dx = offsetX;
                break;
            case SOUTH:
                dz = -offsetZ;
                dx = -offsetX;
                break;
            case EAST:
                dx = -offsetZ;
                dz = offsetX;
                break;
            case WEST:
                dx = offsetZ;
                dz = -offsetX;
                break;
            default:
                break;
        }

        return basePos.offset(dx, offsetY, dz);
    }

    private static List<BlockPos> getProxyPositions(FurnitureData data, BlockPos basePos, Direction facing) {
        List<BlockPos> positions = new ArrayList<>();
        for (int x = 0; x < data.size.x; x++) {
            for (int y = 0; y < data.size.y; y++) {
                for (int z = 0; z < data.size.z; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    positions.add(getProxyPosition(basePos, facing, x, y, z));
                }
            }
        }
        return positions;
    }

    private static Vec3 getSubOffset(BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof FurnitureOffsetHolder holder) {
            return new Vec3(
                    holder.getSubOffsetX() / 16.0D - 0.5D,
                    holder.getSubOffsetY() / 16.0D - 0.5D,
                    holder.getSubOffsetZ() / 16.0D - 0.5D
            );
        }
        return Vec3.ZERO;
    }

    private VoxelShape getOffsetShape(BlockState state, BlockGetter level, BlockPos pos) {
        // Sable asks at the ZERO placeholder, reading the world there loads that chunk and can crash the server
        if (pos == BlockPos.ZERO) level = EmptyBlockGetter.INSTANCE;

        FurnitureData data = getData(state, level, pos);
        if (data == null) {
            return null;
        }
        VoxelShape shape = data.getShapeLazy(state.getValue(FACING), state.getValue(ACTIVE) ? 1 : 0, 0, 0, 0);
        if (shape == null) {
            return null;
        }
        Vec3 subOffset = getSubOffset(level, pos);
        if (subOffset != Vec3.ZERO) {
            shape = shape.move(subOffset.x, subOffset.y, subOffset.z);
        }
        return shape;
    }
}

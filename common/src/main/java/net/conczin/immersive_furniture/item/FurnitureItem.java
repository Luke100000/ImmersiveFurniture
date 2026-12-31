package net.conczin.immersive_furniture.item;

import net.conczin.immersive_furniture.block.*;
import net.conczin.immersive_furniture.block.entity.FurnitureOffsetHolder;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.data.FurnitureDataManager;
import net.conczin.immersive_furniture.data.ServerFurnitureRegistry;
import net.conczin.immersive_furniture.utils.SubBlockGrid;
import net.conczin.immersive_furniture.utils.TimedLruCache;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class FurnitureItem extends BlockItem {
    public static final String FURNITURE = "Furniture";
    public static final String FURNITURE_HASH = "FurnitureHash";

    public FurnitureItem(Properties settings) {
        super(Blocks.FURNITURE, settings);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal(getData(stack).name);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level world, List<Component> tooltip, TooltipFlag context) {
        FurnitureData data = getData(stack);
        tooltip.addAll(data.getTooltip(Screen.hasShiftDown()));
        super.appendHoverText(stack, world, tooltip, context);
    }

    private static final int CACHE_SIZE = 256;
    private static final long CACHE_ENTRY_MIN_AGE_NANOS = TimeUnit.SECONDS.toNanos(5);

    private static final TimedLruCache<Integer, FurnitureData> cache = new TimedLruCache<>(CACHE_SIZE, CACHE_ENTRY_MIN_AGE_NANOS);

    public static FurnitureData getData(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(BLOCK_ENTITY_TAG);
        if (tag == null) return FurnitureData.EMPTY;
        CompoundTag furnitureTag = tag.getCompound(FURNITURE);
        int hash = System.identityHashCode(furnitureTag); // Use identity hash since it's way faster
        return cache.computeIfAbsent(hash, () -> new FurnitureData(furnitureTag));
    }

    public static boolean isEqual(ItemStack first, ItemStack second) {
        if (first == second) return true;
        if (!getData(first).getHash().equals(getData(second).getHash())) return false;
        return isSameTagExceptFurniture(first.getTag(), second.getTag());
    }

    private static boolean isSameTagExceptFurniture(CompoundTag first, CompoundTag second) {
        if (first == second) return true;
        if (first == null || second == null || !first.getAllKeys().equals(second.getAllKeys())) return false;

        for (String key : first.getAllKeys()) {
            Tag firstValue = first.get(key);
            Tag secondValue = second.get(key);
            if (BLOCK_ENTITY_TAG.equals(key) && firstValue instanceof CompoundTag firstBlockEntityTag && secondValue instanceof CompoundTag secondBlockEntityTag) {
                if (!isSameBlockEntityTagExceptFurniture(firstBlockEntityTag, secondBlockEntityTag)) return false;
            } else if (!Objects.equals(firstValue, secondValue)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isSameBlockEntityTagExceptFurniture(CompoundTag first, CompoundTag second) {
        if (!first.getAllKeys().equals(second.getAllKeys())) return false;

        for (String key : first.getAllKeys()) {
            if (!FURNITURE.equals(key) && !Objects.equals(first.get(key), second.get(key))) return false;
        }
        return true;
    }

    public static void setData(ItemStack stack, FurnitureData data) {
        CompoundTag tag = stack.getOrCreateTagElement(BLOCK_ENTITY_TAG);
        tag.put(FURNITURE, data.toTag());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        // Because the client cannot predict what exact furniture type will be used, we skip here.
        if (context.getLevel().isClientSide) {
            return InteractionResult.SUCCESS;
        }

        return super.useOn(context);
    }

    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        if (!super.canPlace(context, state)) {
            return false;
        }

        // Check if there's enough space for the furniture
        FurnitureData data = getData(context.getItemInHand());
        Level level = context.getLevel();
        BlockPos basePos = context.getClickedPos();
        var facing = state.getValue(FurnitureBlock.FACING);
        for (int x = 0; x < data.size.x; x++) {
            for (int y = 0; y < data.size.y; y++) {
                for (int z = 0; z < data.size.z; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    BlockPos proxyPos = BaseFurnitureBlock.getProxyPosition(basePos, facing, x, y, z);
                    if (!level.getBlockState(proxyPos).canBeReplaced(context)) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        // First place the main block
        if (!super.placeBlock(context, state)) {
            return false;
        }

        // Place proxy blocks for multi-block furniture
        FurnitureData data = getData(context.getItemInHand());
        Level level = context.getLevel();
        BlockPos basePos = context.getClickedPos();
        var facing = state.getValue(FurnitureBlock.FACING);

        // Compute sub-block offset from click location and snap it to grid (only when sneaking for precision)
        int subOffsetX = 8;
        int subOffsetY = 8;
        int subOffsetZ = 8;
        var player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            Vec3 click = context.getClickLocation();
            Direction.Axis fixedAxis = context.getClickedFace().getAxis();
            if (fixedAxis != Direction.Axis.X) {
                subOffsetX = getSubOffset(click.x - basePos.getX());
            }
            if (fixedAxis != Direction.Axis.Y) {
                subOffsetY = getSubOffset(click.y - basePos.getY());
            }
            if (fixedAxis != Direction.Axis.Z) {
                subOffsetZ = getSubOffset(click.z - basePos.getZ());
            }
        }

        // Apply offset to block entity for rendering
        var blockEntity = level.getBlockEntity(basePos);
        if (blockEntity instanceof FurnitureOffsetHolder holder) {
            holder.setSubOffset(subOffsetX, subOffsetY, subOffsetZ);
        }

        // Create proxy blocks for each additional position
        for (int x = 0; x < data.size.x; x++) {
            for (int y = 0; y < data.size.y; y++) {
                for (int z = 0; z < data.size.z; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;

                    BlockPos proxyPos = BaseFurnitureBlock.getProxyPosition(basePos, facing, x, y, z);
                    FluidState fluidstate = context.getLevel().getFluidState(proxyPos);
                    boolean waterlogged = fluidstate.getType() == Fluids.WATER;
                    BlockState proxyState = Blocks.FURNITURE_PROXY.defaultBlockState()
                            .setValue(FurnitureProxyBlock.OFFSET_X, x)
                            .setValue(FurnitureProxyBlock.OFFSET_Y, y)
                            .setValue(FurnitureProxyBlock.OFFSET_Z, z)
                            .setValue(FurnitureProxyBlock.FACING, facing)
                            .setValue(FurnitureProxyBlock.WATERLOGGED, waterlogged);
                    level.setBlock(proxyPos, proxyState, 3);
                }
            }
        }

        // Keep track of placed furniture to estimate usage
        if (level instanceof ServerLevel serverLevel) {
            ServerFurnitureRegistry.increase(serverLevel, getData(context.getItemInHand()));
        }

        // Also explicitly save the data to fix possible save issues
        FurnitureDataManager.saveHashData(data);

        return true;
    }

    private static int getSubOffset(double coordinate) {
        return SubBlockGrid.getGridIndex(SubBlockGrid.snapCoordinateToGrid(coordinate));
    }

    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        // If the block has been placed often enough, it will have an identifier.
        int identifier = -1;
        ItemStack stack = context.getItemInHand();
        FurnitureData data = FurnitureItem.getData(stack);
        if (!data.isWithinLimits()) return null;

        if (!data.requiresBlockEntity() && context.getLevel() instanceof ServerLevel level) {
            int from = data.lightLevel > 0 ? LightFurnitureBlock.IDENTIFIER_OFFSET : 0;
            int size = data.lightLevel > 0 ? LightFurnitureBlock.IDENTIFIER_COUNT : FurnitureBlock.IDENTIFIER_COUNT;
            identifier = ServerFurnitureRegistry.registerIdentifier(level, data, from, from + size - 1);
        }

        BlockState state;
        if (identifier < 0) {
            state = Objects.requireNonNull(Blocks.FURNITURE_ENTITY.getStateForPlacement(context))
                    .setValue(EntityFurnitureBlock.LIGHT, data.lightLevel);
        } else if (data.lightLevel > 0) {
            state = Objects.requireNonNull(Blocks.FURNITURE_LIGHT.getStateForPlacement(context))
                    .setValue(LightFurnitureBlock.IDENTIFIER, identifier - LightFurnitureBlock.IDENTIFIER_OFFSET)
                    .setValue(LightFurnitureBlock.LIGHT, (int) Math.ceil(data.lightLevel / 3.0f));
        } else {
            state = Objects.requireNonNull(Blocks.FURNITURE.getStateForPlacement(context))
                    .setValue(FurnitureBlock.IDENTIFIER, identifier);
        }

        return this.canPlace(context, state) ? state : null;
    }
}

package net.conczin.immersive_furniture.block.entity;

import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.data.FurnitureDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.function.Supplier;

public class FurnitureBlockEntity extends AbstractFurnitureBlockEntity implements Container, MenuProvider {
    public static final String FURNITURE = "Furniture";
    public static final String FURNITURE_HASH = "FurnitureHash";

    private String hash;
    private FurnitureData data;
    private boolean compact;

    private final NonNullList<ItemStack> items = NonNullList.withSize(81, ItemStack.EMPTY);

    public FurnitureBlockEntity(BlockPos pos, BlockState blockState) {
        super(BlockEntityTypes.FURNITURE, pos, blockState);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);

        this.items.clear();
        ContainerHelper.loadAllItems(input, this.items);

        input.read(FURNITURE, CompoundTag.CODEC).ifPresentOrElse(
                tag -> this.data = new FurnitureData(tag),
                () -> input.getString(FURNITURE_HASH).ifPresent(h -> this.hash = h)
        );
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);

        ContainerHelper.saveAllItems(output, this.items);

        // A full save needs the data behind a not yet resolved hash
        FurnitureData data = compact ? this.data : getData();
        if (data != null) {
            if (compact) {
                FurnitureDataManager.saveHashData(data);
                output.putString(FURNITURE_HASH, data.getHash());
            } else {
                output.store(FURNITURE, CompoundTag.CODEC, data.toTag());
            }
        } else if (hash != null) {
            output.putString(FURNITURE_HASH, hash);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) {
            Containers.dropContents(level, pos, this.items);
        }
    }

    /**
     * Saves only the furniture hash, for readers which can resolve it: this world's chunks and connected clients.
     */
    public CompoundTag saveCompact(Supplier<CompoundTag> save) {
        compact = true;
        try {
            return save.get();
        } finally {
            compact = false;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCompact(() -> saveWithoutMetadata(registries));
    }

    public FurnitureData getData() {
        if (hash != null) {
            if (level != null && level.isClientSide()) {
                data = FurnitureDataManager.getCachedData(hash);
            } else {
                data = FurnitureDataManager.getData(hash);
            }
            if (data != null) {
                hash = null;
            }
        }
        return data;
    }

    @Override
    public int getContainerSize() {
        FurnitureData furnitureData = getData();
        if (furnitureData == null) return 0;
        return furnitureData.inventorySize * 9;
    }

    @Override
    public void clearContent() {
        getItems().clear();
    }

    public NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack itemStack : getItems()) {
            if (itemStack.isEmpty()) continue;
            return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return getItems().get(slot);
    }

    @Override
    public void setChanged() {
        super.setChanged();

        // Sync inventory changes to the client in case it has display slots
        if (level != null) {
            FurnitureData data = getData();
            if (data != null && data.hasDisplayItems()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
            }
        }
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return ContainerHelper.removeItem(getItems(), slot, amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(getItems(), slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        getItems().set(slot, stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public Component getDisplayName() {
        FurnitureData d = getData();
        return d == null ? Component.translatable("gui.immersive_furniture.furniture") : Component.literal(d.name);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        FurnitureData data = getData();
        if (data == null) return null;
        int rows = data.inventorySize;
        if (rows == 0) return null;

        MenuType<?> menuType = switch (rows) {
            case 6 -> MenuType.GENERIC_9x6;
            case 5 -> MenuType.GENERIC_9x5;
            case 4 -> MenuType.GENERIC_9x4;
            case 3 -> MenuType.GENERIC_9x3;
            case 2 -> MenuType.GENERIC_9x2;
            default -> MenuType.GENERIC_9x1;
        };

        return new ChestMenu(menuType, containerId, inventory, this, rows);
    }

    @Override
    public void startOpen(ContainerUser user) {
        if (!this.remove && !(user instanceof Player player && player.isSpectator())) {
            FurnitureBlockEntity.this.playSound(SoundEvents.BARREL_OPEN);
        }
    }

    @Override
    public void stopOpen(ContainerUser user) {
        if (!this.remove && !(user instanceof Player player && player.isSpectator())) {
            FurnitureBlockEntity.this.playSound(SoundEvents.BARREL_CLOSE);
        }
    }

    void playSound(SoundEvent sound) {
        if (level == null) return;
        double d = (double) this.worldPosition.getX() + 0.5;
        double e = (double) this.worldPosition.getY() + 0.5;
        double f = (double) this.worldPosition.getZ() + 0.5;
        this.level.playSound(null, d, e, f, sound, SoundSource.BLOCKS, 0.5f, this.level.getRandom().nextFloat() * 0.1f + 0.9f);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
    }

    public void setData(FurnitureData data) {
        this.data = data;
    }
}

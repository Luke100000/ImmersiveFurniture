package net.conczin.immersive_furniture.recipe;

import net.conczin.immersive_furniture.item.FurnitureItem;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import static net.conczin.immersive_furniture.item.Items.CRAFTING_MATERIAL;
import static net.conczin.immersive_furniture.item.Items.FURNITURE;

public class RecyclingRecipe extends CustomRecipe {
    public RecyclingRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    public boolean matches(CraftingContainer inv, Level level) {
        int furniture = 0;
        for (int j = 0; j < inv.getContainerSize(); j++) {
            ItemStack itemstack = inv.getItem(j);
            if (itemstack.isEmpty()) {
                continue;
            }
            if (!itemstack.is(FURNITURE)) {
                return false;
            }
            furniture++;
        }
        return furniture > 0 && countMaterials(inv) <= (furniture + 1) * CRAFTING_MATERIAL.getMaxStackSize();
    }

    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        return new ItemStack(CRAFTING_MATERIAL, Math.min(countMaterials(container), CRAFTING_MATERIAL.getMaxStackSize()));
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer container) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(container.getContainerSize(), ItemStack.EMPTY);
        int stackSize = CRAFTING_MATERIAL.getMaxStackSize();
        int overflow = countMaterials(container) - stackSize;
        for (int j = 0; j < container.getContainerSize() && overflow > 0; j++) {
            if (container.getItem(j).is(FURNITURE)) {
                remaining.set(j, new ItemStack(CRAFTING_MATERIAL, Math.min(overflow, stackSize)));
                overflow -= stackSize;
            }
        }
        return remaining;
    }

    private static int countMaterials(CraftingContainer container) {
        int amount = 0;
        for (int j = 0; j < container.getContainerSize(); j++) {
            ItemStack itemstack = container.getItem(j);
            if (itemstack.is(FURNITURE)) {
                amount += FurnitureItem.getData(itemstack).getCost();
            }
        }
        return amount;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Recipes.RECYCLING;
    }
}

package net.conczin.immersive_furniture.recipe;

import com.mojang.serialization.MapCodec;
import net.conczin.immersive_furniture.item.FurnitureItem;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import static net.conczin.immersive_furniture.item.Items.CRAFTING_MATERIAL;
import static net.conczin.immersive_furniture.item.Items.FURNITURE;

public class RecyclingRecipe extends CustomRecipe {
    public static final RecyclingRecipe INSTANCE = new RecyclingRecipe();
    public static final MapCodec<RecyclingRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, RecyclingRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<RecyclingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    @Override
    public boolean matches(CraftingInput input, Level level) {
        int furniture = 0;
        for (int j = 0; j < input.size(); j++) {
            ItemStack itemstack = input.getItem(j);
            if (itemstack.isEmpty()) {
                continue;
            }
            if (!itemstack.is(FURNITURE)) {
                return false;
            }
            furniture++;
        }
        return furniture > 0 && countMaterials(input) <= (furniture + 1) * CRAFTING_MATERIAL.getDefaultMaxStackSize();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return new ItemStack(CRAFTING_MATERIAL, Math.min(countMaterials(input), CRAFTING_MATERIAL.getDefaultMaxStackSize()));
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        int stackSize = CRAFTING_MATERIAL.getDefaultMaxStackSize();
        int overflow = countMaterials(input) - stackSize;
        for (int j = 0; j < input.size() && overflow > 0; j++) {
            if (input.getItem(j).is(FURNITURE)) {
                remaining.set(j, new ItemStack(CRAFTING_MATERIAL, Math.min(overflow, stackSize)));
                overflow -= stackSize;
            }
        }
        return remaining;
    }

    private static int countMaterials(CraftingInput input) {
        int amount = 0;
        for (int j = 0; j < input.size(); j++) {
            ItemStack itemstack = input.getItem(j);
            if (itemstack.is(FURNITURE)) {
                amount += FurnitureItem.getData(itemstack).getCost();
            }
        }
        return amount;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return Recipes.RECYCLING;
    }
}

package net.conczin.immersive_furniture.recipe;

import com.mojang.serialization.MapCodec;
import net.conczin.immersive_furniture.data.FurnitureData;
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

public class FurnitureDuplicationRecipe extends CustomRecipe {
    public static final FurnitureDuplicationRecipe INSTANCE = new FurnitureDuplicationRecipe();
    public static final MapCodec<FurnitureDuplicationRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, FurnitureDuplicationRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<FurnitureDuplicationRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack template = ItemStack.EMPTY;
        int materials = 0;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }

            if (stack.is(FURNITURE)) {
                if (!template.isEmpty()) {
                    return false;
                }
                template = stack;
            } else if (stack.is(CRAFTING_MATERIAL)) {
                materials += stack.getCount();
            } else {
                return false;
            }
        }

        if (template.isEmpty()) {
            return false;
        }

        FurnitureData data = FurnitureItem.getData(template);
        return data != FurnitureData.EMPTY && materials >= data.getCost();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack template = findTemplate(input);
        if (template.isEmpty()) {
            return ItemStack.EMPTY;
        }

        ItemStack result = template.copy();
        result.setCount(1);
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        int materialsToConsume = getCost(input);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.is(FURNITURE)) {
                ItemStack template = stack.copy();
                template.setCount(1);
                remaining.set(i, template);
            } else if (stack.is(CRAFTING_MATERIAL)) {
                int consumed = Math.min(stack.getCount(), materialsToConsume);
                materialsToConsume -= consumed;
                if (consumed > 0) {
                    // Vanilla removes one item from each non-empty crafting slot after this returns.
                    stack.setCount(stack.getCount() - consumed + 1);
                } else {
                    ItemStack material = stack.copy();
                    material.setCount(1);
                    remaining.set(i, material);
                }
            }
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return Recipes.FURNITURE_DUPLICATION;
    }

    private static ItemStack findTemplate(CraftingInput input) {
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.is(FURNITURE)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static int getCost(CraftingInput input) {
        ItemStack template = findTemplate(input);
        if (template.isEmpty()) {
            return 0;
        }
        return FurnitureItem.getData(template).getCost();
    }
}

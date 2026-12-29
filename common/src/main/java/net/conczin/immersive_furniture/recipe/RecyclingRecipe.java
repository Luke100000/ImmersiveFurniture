package net.conczin.immersive_furniture.recipe;

import com.mojang.serialization.MapCodec;
import net.conczin.immersive_furniture.item.FurnitureItem;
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
        boolean hasFurniture = false;
        for (int j = 0; j < input.size(); j++) {
            ItemStack itemstack = input.getItem(j);
            if (itemstack.isEmpty()) {
                continue;
            }
            if (!itemstack.is(FURNITURE)) {
                return false;
            }
            hasFurniture = true;
        }
        return hasFurniture;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        int amount = 0;
        for (int j = 0; j < input.size(); j++) {
            ItemStack itemstack = input.getItem(j);
            if (itemstack.is(FURNITURE)) {
                amount += FurnitureItem.getData(itemstack).getCost();
            }
        }
        return new ItemStack(CRAFTING_MATERIAL, amount);
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return Recipes.RECYCLING;
    }
}

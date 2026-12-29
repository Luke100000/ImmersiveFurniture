package net.conczin.immersive_furniture.item;

import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.block.Blocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

public interface Items {
    Item ARTISANS_WORKSTATION = new BlockItem(Blocks.ARTISANS_WORKSTATION, baseProps("artisans_workstation").useBlockDescriptionPrefix());
    Item FURNITURE = new FurnitureItem(baseProps("furniture").useBlockDescriptionPrefix());
    Item CRAFTING_MATERIAL = new Item(baseProps("crafting_material"));
    Item MALLET = new MalletItem(baseProps("mallet").stacksTo(1));

    static Item.Properties baseProps(String name) {
        return new Item.Properties()
                .setId(ResourceKey.create(Registries.ITEM, Common.locate(name)));
    }

    static void registerItems(Common.RegisterHelper<Item> helper) {
        helper.register(Common.locate("artisans_workstation"), ARTISANS_WORKSTATION);
        helper.register(Common.locate("furniture"), FURNITURE);
        helper.register(Common.locate("crafting_material"), CRAFTING_MATERIAL);
        helper.register(Common.locate("mallet"), MALLET);
    }
}

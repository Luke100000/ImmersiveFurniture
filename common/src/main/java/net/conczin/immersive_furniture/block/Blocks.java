package net.conczin.immersive_furniture.block;

import net.conczin.immersive_furniture.Common;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public interface Blocks {
    Block ARTISANS_WORKSTATION = new ArtisansWorkstationBlock(baseProps("artisans_workstation")
            .mapColor(MapColor.WOOD)
            .strength(2.5f)
            .sound(SoundType.WOOD)
    );

    Block FURNITURE = new FurnitureBlock(baseFurnitureProps("furniture"));

    Block FURNITURE_ENTITY = new EntityFurnitureBlock(baseFurnitureProps("furniture_entity")
            .lightLevel((blockState) -> blockState.getValue(EntityFurnitureBlock.LIGHT))
    );

    Block FURNITURE_LIGHT = new LightFurnitureBlock(baseFurnitureProps("furniture_light")
            .lightLevel((blockState) -> blockState.getValue(LightFurnitureBlock.LIGHT) * 3)
    );

    Block FURNITURE_PROXY = new FurnitureProxyBlock(baseFurnitureProps("furniture_proxy"));

    static BlockBehaviour.Properties baseProps(String name) {
        return BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, Common.locate(name)));
    }

    static BlockBehaviour.Properties baseFurnitureProps(String name) {
        return baseProps(name)
                .mapColor(MapColor.WOOD)
                .strength(2.5f)
                .noLootTable()
                .sound(SoundType.WOOD)
                .pushReaction(PushReaction.IMMOVEABLE)
                .noOcclusion()
                .dynamicShape()
                .forceSolidOn();
    }

    static void registerBlocks(Common.RegisterHelper<Block> helper) {
        helper.register(Common.locate("artisans_workstation"), ARTISANS_WORKSTATION);
        helper.register(Common.locate("furniture"), FURNITURE);
        helper.register(Common.locate("furniture_entity"), FURNITURE_ENTITY);
        helper.register(Common.locate("furniture_light"), FURNITURE_LIGHT);
        helper.register(Common.locate("furniture_proxy"), FURNITURE_PROXY);
    }
}

package net.swirly.dtessentialsnf.block;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.swirly.dtessentialsnf.DTEssentials;

public final class ModBlocks {
    private ModBlocks() {}

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, DTEssentials.MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, DTEssentials.MODID);

    // ----- Normal Shop -----
    public static final DeferredHolder<Block, Block> SHOP =
            BLOCKS.register("shop", () ->
                    new ShopBlock(Block.Properties.of()
                            .strength(2.0F)
                            .sound(SoundType.WOOD)
                            .noOcclusion()));

    public static final DeferredHolder<Item, BlockItem> SHOP_ITEM =
            ITEMS.register("shop", () -> new BlockItem(SHOP.get(), new Item.Properties()));

    // ----- Creative Shop (infinite stock) -----
    public static final DeferredHolder<Block, Block> SHOP_CREATIVE =
            BLOCKS.register("shop_creative", () ->
                    new ShopBlockCreative(Block.Properties.of()
                            .strength(2.0F)
                            .sound(SoundType.WOOD)
                            .noOcclusion()));

    public static final DeferredHolder<Item, BlockItem> SHOP_CREATIVE_ITEM =
            ITEMS.register("shop_creative", () -> new BlockItem(SHOP_CREATIVE.get(), new Item.Properties()));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }
}

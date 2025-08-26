package net.swirly.dtessentialsnf.block;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.swirly.dtessentialsnf.DTEssentials;

public final class ModBlocks {
    private ModBlocks() {}

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, DTEssentials.MODID);
    public static final DeferredRegister<Item>  ITEMS  =
            DeferredRegister.create(Registries.ITEM,  DTEssentials.MODID);

    // ←— THIS is the code block you asked about (the properties go here)
    public static final DeferredHolder<Block, ShopBlock> SHOP = BLOCKS.register("shop", () ->
            new ShopBlock(
                    BlockBehaviour.Properties.of()
                            .strength(1.5F)
                            .noOcclusion()
                            .isRedstoneConductor((s,l,p) -> false)
                            .isSuffocating((s,l,p) -> false)
                            .isViewBlocking((s,l,p) -> false)
            )
    );

    // BlockItem so you can hold/place it
    public static final DeferredHolder<Item, BlockItem> SHOP_ITEM = ITEMS.register("shop", () ->
            new BlockItem(SHOP.get(), new Item.Properties())
    );

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }
}

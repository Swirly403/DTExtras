package net.swirly.dtessentialsnf.blockentity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.block.ModBlocks;

public final class ModBlockEntities {
    private ModBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DTEssentials.MODID);

    /** Normal Shop */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShopBlockEntity>> SHOP =
            BLOCK_ENTITIES.register("shop",
                    () -> BlockEntityType.Builder.of(ShopBlockEntity::new, ModBlocks.SHOP.get()).build(null));

    /** Creative Shop (infinite stock) */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShopBlockEntityCreative>> SHOP_CREATIVE =
            BLOCK_ENTITIES.register("shop_creative",
                    () -> BlockEntityType.Builder.of(ShopBlockEntityCreative::new, ModBlocks.SHOP_CREATIVE.get()).build(null));

    public static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
    }
}

package net.swirly.dtessentialsnf.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.block.ModBlocks;

import java.util.function.Supplier;

public class ModCreativeModeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TAB =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DTEssentials.MODID);

    public static final Supplier<CreativeModeTab> DTESSENTIALSNF_TAB =
            CREATIVE_MODE_TAB.register("dtessentialsnf_tab",
                    () -> CreativeModeTab.builder()
                            .icon(() -> new ItemStack(ModItems.GOLDCOIN.get()))
                            .title(Component.translatable("creativetab.dtessentialsnf.dtessentialsnf"))
                            .displayItems((params, out) -> {
                                // coins & items you already had:
                                out.accept(ModItems.COPPERCOIN);
                                out.accept(ModItems.SILVERCOIN);
                                out.accept(ModItems.GOLDCOIN);
                                out.accept(ModItems.PLATINUMCOIN);
                                out.accept(ModItems.TOTEMOFRESURRECTION);
                                out.accept(ModItems.TOTEMOFEXCHANGE);
                                out.accept(ModItems.TOTEM_OF_VITALITY);
                                out.accept(ModItems.POSSUM);
                                out.accept(ModItems.DINO);
                                out.accept(ModItems.EMERALD_APPLE);
                                out.accept(ModItems.COIN_PURSE);

                                // blocks
                                out.accept(ModBlocks.SHOP.get().asItem());
                                out.accept(ModBlocks.SHOP_CREATIVE.get().asItem()); // NEW
                            })
                            .build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TAB.register(eventBus);
    }
}

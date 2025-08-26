package net.swirly.dtessentialsnf.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.block.ModBlocks; // <-- added

import java.util.function.Supplier;

public class ModCreativeModeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TAB =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DTEssentials.MODID);

    public static final Supplier<CreativeModeTab> DTESSENTIALSNF_TAB = CREATIVE_MODE_TAB.register("dtessentialsnf_tab",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ModItems.GOLDCOIN.get()))
                    .title(Component.translatable("creativetab.dtessentialsnf.dtessentialsnf"))
                    .displayItems((params, output) -> {
                        // your items
                        output.accept(ModItems.COPPERCOIN);
                        output.accept(ModItems.SILVERCOIN);
                        output.accept(ModItems.GOLDCOIN);
                        output.accept(ModItems.PLATINUMCOIN);
                        output.accept(ModItems.TOTEMOFRESURRECTION);
                        output.accept(ModItems.TOTEMOFEXCHANGE);
                        output.accept(ModItems.TOTEM_OF_VITALITY);
                        output.accept(ModItems.POSSUM);
                        output.accept(ModItems.DINO);
                        output.accept(ModItems.COIN_PURSE);

                        // add the Shop block item to your tab
                        output.accept(ModBlocks.SHOP_ITEM.get());
                    })
                    .build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TAB.register(eventBus);
    }
}

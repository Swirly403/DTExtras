package net.swirly.dtessentialsnf.menu;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.swirly.dtessentialsnf.DTEssentials;

/**
 * Registers container menus for the mod.
 */
public final class ModMenus {
    private ModMenus() {}

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, DTEssentials.MODID);

    // Uses the constructor (int windowId, Inventory inv, FriendlyByteBuf buf)
    public static final DeferredHolder<MenuType<?>, MenuType<ShopMenu>> SHOP_MENU =
            MENUS.register("shop", () ->
                    IMenuTypeExtension.create((windowId, inv, buf) -> new ShopMenu(windowId, inv, buf))
            );

    public static void register(IEventBus bus) {
        MENUS.register(bus);
    }
}

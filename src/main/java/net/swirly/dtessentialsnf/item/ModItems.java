package net.swirly.dtessentialsnf.item;

import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.swirly.dtessentialsnf.DTEssentials;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DTEssentials.MODID);

    public static final DeferredItem<Item> COPPERCOIN = ITEMS.register("copper_coin",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SILVERCOIN = ITEMS.register("silver_coin",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> GOLDCOIN = ITEMS.register("gold_coin",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> PLATINUMCOIN = ITEMS.register("platinum_coin",
            () -> new Item(new Item.Properties()));

    // Your custom totems (already implemented)
    public static final DeferredItem<Item> TOTEMOFRESURRECTION = ITEMS.register("totem_of_resurrection",
            () -> new ResurrectionTotemItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> TOTEMOFEXCHANGE = ITEMS.register("totem_of_exchange",
            () -> new ExchangeTotemItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> TOTEM_OF_VITALITY = ITEMS.register("totem_of_vitality",
            () -> new TotemOfVitalityItem(new Item.Properties().stacksTo(1)));

    // NEW: Possum & Dino
    public static final DeferredItem<Item> POSSUM = ITEMS.register("possum",
            () -> new PossumItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> DINO = ITEMS.register("dino",
            () -> new DinoItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> COIN_PURSE = ITEMS.register("coin_purse",
            () -> new CoinPurseItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> EMERALD_APPLE = ITEMS.register("emerald_apple",
            () -> new EmeraldAppleItem(new Item.Properties()));

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}

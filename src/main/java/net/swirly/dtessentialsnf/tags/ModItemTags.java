package net.swirly.dtessentialsnf.tags;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.Registries;
import net.swirly.dtessentialsnf.DTEssentials;

public final class ModItemTags {
    private ModItemTags() {}
    private static ResourceLocation rl(String path) { return ResourceLocation.fromNamespaceAndPath(DTEssentials.MODID, path); }

    public static final TagKey<Item> COINS          = TagKey.create(Registries.ITEM, rl("coins"));
    public static final TagKey<Item> COPPER_COINS   = TagKey.create(Registries.ITEM, rl("coins/copper"));
    public static final TagKey<Item> SILVER_COINS   = TagKey.create(Registries.ITEM, rl("coins/silver"));
    public static final TagKey<Item> GOLD_COINS     = TagKey.create(Registries.ITEM, rl("coins/gold"));
    public static final TagKey<Item> PLATINUM_COINS = TagKey.create(Registries.ITEM, rl("coins/platinum"));
}

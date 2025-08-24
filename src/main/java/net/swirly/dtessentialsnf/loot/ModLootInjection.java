package net.swirly.dtessentialsnf.loot;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.swirly.dtessentialsnf.item.ModItems;

public final class ModLootInjection {

    // Vanilla table IDs we care about (use factories in 1.21+)
    private static final ResourceLocation
            STRONGHOLD_CORRIDOR = ResourceLocation.parse("minecraft:chests/stronghold_corridor"),
            STRONGHOLD_CROSSING = ResourceLocation.parse("minecraft:chests/stronghold_crossing"),
            STRONGHOLD_LIBRARY  = ResourceLocation.parse("minecraft:chests/stronghold_library"),

    MINESHAFT           = ResourceLocation.parse("minecraft:chests/abandoned_mineshaft"),
            DESERT_PYRAMID      = ResourceLocation.parse("minecraft:chests/desert_pyramid"),
            JUNGLE_TEMPLE       = ResourceLocation.parse("minecraft:chests/jungle_temple"),
            SHIP_SUPPLY         = ResourceLocation.parse("minecraft:chests/shipwreck_supply"),
            SHIP_MAP            = ResourceLocation.parse("minecraft:chests/shipwreck_map"),
            SHIP_TREASURE       = ResourceLocation.parse("minecraft:chests/shipwreck_treasure"),
            PILLAGER_OUTPOST    = ResourceLocation.parse("minecraft:chests/pillager_outpost"),
            WOODLAND_MANSION    = ResourceLocation.parse("minecraft:chests/woodland_mansion"),

    ENDER_DRAGON        = ResourceLocation.parse("minecraft:entities/ender_dragon"),
            WITHER              = ResourceLocation.parse("minecraft:entities/wither");

    /** Called from your mod class (DTEssentials.commonSetup -> enqueueWork). */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(ModLootInjection::onLootTableLoad);
    }

    private static void onLootTableLoad(final LootTableLoadEvent event) {
        ResourceLocation id = event.getName();
        LootTable table = event.getTable();

        // Strongholds → 1–3 Silver
        if (id.equals(STRONGHOLD_CORRIDOR) || id.equals(STRONGHOLD_CROSSING) || id.equals(STRONGHOLD_LIBRARY)) {
            addCountedItem(table, ModItems.SILVERCOIN.get(), 1, 3);
        }

        // Mineshaft / temples / shipwrecks / outpost / mansion → 1–3 Copper (+ 5% Possum, 5% Dino)
        if (id.equals(MINESHAFT) || id.equals(DESERT_PYRAMID) || id.equals(JUNGLE_TEMPLE) ||
                id.equals(SHIP_SUPPLY) || id.equals(SHIP_MAP) || id.equals(SHIP_TREASURE) ||
                id.equals(PILLAGER_OUTPOST) || id.equals(WOODLAND_MANSION)) {

            addCountedItem(table, ModItems.COPPERCOIN.get(), 1, 3);
            addChanceItem(table, ModItems.POSSUM.get(), 0.05f);
            addChanceItem(table, ModItems.DINO.get(),   0.05f);
        }

        // Dragon/Wither → 1 Gold
        if (id.equals(ENDER_DRAGON) || id.equals(WITHER)) {
            addFixedItem(table, ModItems.GOLDCOIN.get());
        }
    }

    /** Adds 1..max of an item to a chest table. */
    private static void addCountedItem(LootTable table, Item item, int min, int max) {
        LootPool.Builder pool = LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(item)
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between((float) min, (float) max))));
        table.addPool(pool.build());
    }

    /** Adds exactly 1 item to a table (entity or chest). */
    private static void addFixedItem(LootTable table, Item item) {
        LootPool.Builder pool = LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(item));
        table.addPool(pool.build());
    }

    /** Adds 1 item with a chance to a chest table. */
    private static void addChanceItem(LootTable table, Item item, float chance) {
        LootPool.Builder pool = LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .when(LootItemRandomChanceCondition.randomChance(chance))
                .add(LootItem.lootTableItem(item));
        table.addPool(pool.build());
    }
}

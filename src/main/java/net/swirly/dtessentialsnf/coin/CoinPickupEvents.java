package net.swirly.dtessentialsnf.coin;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

public final class CoinPickupEvents {
    private CoinPickupEvents() {}
    public static void register() {
        NeoForge.EVENT_BUS.addListener(CoinPickupEvents::onPickupPre);
    }

    private static void onPickupPre(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        ItemEntity ent  = event.getItemEntity();
        ItemStack stack = ent.getItem();

        if (player.level().isClientSide) return;

        long units = CoinPurseItem.unitsFor(stack);
        if (units <= 0) return; // not a recognized coin -> let vanilla handle

        ItemStack purse = CoinPurseItem.findFirstPurse(player.getInventory());
        if (purse.isEmpty()) return;

        CoinPurseItem.addUnits(purse, units);
        ent.discard(); // eat the entity
        // no need to cancel; entity is gone
    }
}

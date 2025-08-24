package net.swirly.dtessentialsnf.coin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

public final class CoinEvents {

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CoinEvents::onPlayerTickPost);
    }

    private static void onPlayerTickPost(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide) return;

        Inventory inv = p.getInventory();
        ItemStack purse = CoinPurseItem.findFirstPurse(inv);
        if (purse.isEmpty()) return;

        long now = p.level().getGameTime();

        // Purse-wide cooldown prevents immediate re-absorption after a withdrawal
        long until = CoinPurseItem.getPurseNoCollectUntil(purse);
        if (now < until) return;

        long addedUnits = 0;

        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            if (s == purse) continue;
            if (!CoinPurseItem.isCoin(s)) continue;

            // Ignore stacks we just spawned from the purse (have their own ignore window)
            boolean skip = false;
            CustomData data = s.get(DataComponents.CUSTOM_DATA);
            if (data != null) {
                CompoundTag tag = data.copyTag();
                if (tag.contains(CoinPurseItem.NBT_IGNORE_UNTIL)) {
                    long ignoreUntil = tag.getLong(CoinPurseItem.NBT_IGNORE_UNTIL);
                    if (now < ignoreUntil) skip = true;
                    else {
                        // expire marker
                        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.remove(CoinPurseItem.NBT_IGNORE_UNTIL));
                    }
                }
            }
            if (skip) continue;

            long u = CoinPurseItem.unitsFor(s);
            if (u > 0) {
                addedUnits += u;
                inv.setItem(i, ItemStack.EMPTY);
            }
        }

        if (addedUnits > 0) {
            CoinPurseItem.addUnits(purse, addedUnits);
        }
    }
}

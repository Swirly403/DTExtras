package net.swirly.dtessentialsnf.network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side helpers used by various handlers to mutate the purse.
 */
public final class ModNetworking {
    private ModNetworking() {}

    public static void handlePurseDepositAllOnServer(ServerPlayer sp, int slotId) {
        if (sp == null || sp.level().isClientSide) return;
        ItemStack purse = getPlayerInventoryPurseFromMenuSlot(sp, slotId);
        if (purse.isEmpty()) return;
        net.swirly.dtessentialsnf.item.CoinPurseItem.depositAllFromInventory(purse, sp);
    }

    public static void handlePurseWithdrawOnServer(ServerPlayer sp, int slotId, boolean all) {
        if (sp == null || sp.level().isClientSide) return;
        ItemStack purse = getPlayerInventoryPurseFromMenuSlot(sp, slotId);
        if (purse.isEmpty()) return;

        if (all) {
            net.swirly.dtessentialsnf.item.CoinPurseItem.withdrawAll(purse, sp);
        } else {
            net.swirly.dtessentialsnf.item.CoinPurseItem.withdrawOneStack(purse, sp);
        }
    }

    private static ItemStack getPlayerInventoryPurseFromMenuSlot(ServerPlayer sp, int slotId) {
        AbstractContainerMenu menu = sp.containerMenu;
        if (menu == null || slotId < 0 || slotId >= menu.slots.size()) return ItemStack.EMPTY;

        Slot slot = menu.slots.get(slotId);
        if (slot.container != sp.getInventory()) return ItemStack.EMPTY;

        ItemStack st = slot.getItem();
        if (st.isEmpty() || !(st.getItem() instanceof net.swirly.dtessentialsnf.item.CoinPurseItem)) return ItemStack.EMPTY;
        return st;
    }
}

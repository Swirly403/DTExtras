package net.swirly.dtessentialsnf.net;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import net.swirly.dtessentialsnf.DTEssentials;

/**
 * Registers and handles C->S purse payloads.
 */
@EventBusSubscriber(modid = DTEssentials.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class NetBootstrap {
    private NetBootstrap() {}

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        // Bump this version if you change wire format.
        PayloadRegistrar registrar = event.registrar(DTEssentials.MODID).versioned("1");

        // ---- Client -> Server: Purse deposit/withdraw ----
        registrar.playToServer(PurseWithdrawPayload.TYPE,     PurseWithdrawPayload.STREAM_CODEC,     NetBootstrap::handlePurseWithdrawOnServer);
        registrar.playToServer(PurseDepositAllPayload.TYPE,   PurseDepositAllPayload.STREAM_CODEC,   NetBootstrap::handlePurseDepositAllOnServer);
    }

    private static void handlePurseDepositAllOnServer(final PurseDepositAllPayload msg, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;

            ItemStack purse = getPlayerInventoryPurseFromMenuSlot(sp, msg.slotId());
            if (purse.isEmpty()) return;

            net.swirly.dtessentialsnf.item.CoinPurseItem.depositAllFromInventory(purse, sp);
        });
    }

    private static void handlePurseWithdrawOnServer(final PurseWithdrawPayload msg, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;

            ItemStack purse = getPlayerInventoryPurseFromMenuSlot(sp, msg.slotId());
            if (purse.isEmpty()) return;

            if (msg.all()) {
                net.swirly.dtessentialsnf.item.CoinPurseItem.withdrawAll(purse, sp);
            } else {
                net.swirly.dtessentialsnf.item.CoinPurseItem.withdrawOneStack(purse, sp);
            }
        });
    }

    /**
     * Translate a client-sent menu slot index (index in AbstractContainerMenu.slots)
     * to the corresponding ItemStack in the player's inventory, but only if that slot
     * actually belongs to the player's own inventory and is a Coin Purse.
     */
    private static ItemStack getPlayerInventoryPurseFromMenuSlot(ServerPlayer sp, int slotId) {
        if (sp == null || sp.level().isClientSide) return ItemStack.EMPTY;
        AbstractContainerMenu menu = sp.containerMenu;
        if (menu == null) return ItemStack.EMPTY;
        if (slotId < 0 || slotId >= menu.slots.size()) return ItemStack.EMPTY;

        Slot slot = menu.slots.get(slotId);
        // Only allow player-inventory slots (ignore chest/container slots)
        if (slot.container != sp.getInventory()) return ItemStack.EMPTY;

        ItemStack st = slot.getItem();
        if (st.isEmpty() || !(st.getItem() instanceof net.swirly.dtessentialsnf.item.CoinPurseItem)) return ItemStack.EMPTY;
        return st;
    }
}

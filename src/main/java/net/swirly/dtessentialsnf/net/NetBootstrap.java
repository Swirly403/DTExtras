package net.swirly.dtessentialsnf.net;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import net.neoforged.fml.loading.FMLEnvironment;

import net.swirly.dtessentialsnf.DTEssentials;

/**
 * Common networking bootstrap. Registers all C->S payloads here (both sides know the codec),
 * and, critically, also registers the *clientbound* payload types on the server so the
 * login/play handshake doesn’t explode about “channel missing on server”.
 */
@EventBusSubscriber(modid = DTEssentials.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class NetBootstrap {
    private NetBootstrap() {}

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        // Bump this if you change wire formats.
        final PayloadRegistrar registrar = event.registrar(DTEssentials.MODID).versioned("1");

        // -------------------------
        // Client -> Server payloads
        // -------------------------
        registrar.playToServer(
                PurseWithdrawPayload.TYPE,
                PurseWithdrawPayload.STREAM_CODEC,
                NetBootstrap::handlePurseWithdrawOnServer
        );

        registrar.playToServer(
                PurseDepositAllPayload.TYPE,
                PurseDepositAllPayload.STREAM_CODEC,
                NetBootstrap::handlePurseDepositAllOnServer
        );

        // ------------------------------------------------------------
        // Server -> Client payloads (ensure server *knows* these IDs)
        // ------------------------------------------------------------
        // We only register these on a dedicated server to avoid colliding with the
        // real client handlers you set up in ClientNetworking on the client side.
        if (FMLEnvironment.dist == Dist.DEDICATED_SERVER) {
            registrar.playToClient(
                    ResurrectionOfferPayload.TYPE,
                    ResurrectionOfferPayload.STREAM_CODEC,
                    NetBootstrap::noopClientbound // no-op on server; client handles in ClientNetworking
            );

            registrar.playToClient(
                    TotemAnimPayload.TYPE,
                    TotemAnimPayload.STREAM_CODEC,
                    NetBootstrap::noopClientbound // no-op on server; client handles in ClientNetworking
            );
        }
    }

    // ===== Server handlers for purse actions =====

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

    // no-op “handler” used only so the server can register clientbound channels without doing anything.
    private static void noopClientbound(final Object ignored, final IPayloadContext ctx) { }

    /**
     * Helper: from the player’s current menu, return the ItemStack in the given player-inventory slot
     * if and only if it’s a CoinPurse; otherwise ItemStack.EMPTY.
     */
    private static ItemStack getPlayerInventoryPurseFromMenuSlot(ServerPlayer sp, int slotId) {
        if (sp == null || sp.level().isClientSide) return ItemStack.EMPTY;
        AbstractContainerMenu menu = sp.containerMenu;
        if (menu == null) return ItemStack.EMPTY;
        if (slotId < 0 || slotId >= menu.slots.size()) return ItemStack.EMPTY;

        Slot slot = menu.slots.get(slotId);
        // Only allow player-inventory slots (ignore container slots)
        if (slot.container != sp.getInventory()) return ItemStack.EMPTY;

        ItemStack st = slot.getItem();
        if (st.isEmpty() || !(st.getItem() instanceof net.swirly.dtessentialsnf.item.CoinPurseItem)) return ItemStack.EMPTY;
        return st;
    }
}

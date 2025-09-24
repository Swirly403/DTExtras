package net.swirly.dtessentialsnf.net;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import net.swirly.dtessentialsnf.DTEssentials;

/**
 * Common registration for networking.
 * - Always registers C->S handlers.
 * - Conditionally (dedicated server only) registers S->C channels as no-ops so the handshake matches clients.
 */
@EventBusSubscriber(modid = DTEssentials.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModNetworking {
    private ModNetworking() {}

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar reg = event.registrar(DTEssentials.MODID).versioned("1");

        // ==== CLIENT -> SERVER (real handlers) ====
        reg.playToServer(PurseDepositAllPayload.TYPE,    PurseDepositAllPayload.STREAM_CODEC,    ModNetworking::handlePurseDepositAllOnServer);
        reg.playToServer(PurseWithdrawPayload.TYPE,      PurseWithdrawPayload.STREAM_CODEC,      ModNetworking::handlePurseWithdrawOnServer);
        reg.playToServer(ResurrectionChoicePayload.TYPE, ResurrectionChoicePayload.STREAM_CODEC, ModNetworking::handleResurrectionChoiceOnServer);

        // ==== SERVER -> CLIENT (register on dedicated server only; client registers its own in ClientNetworking) ====
        if (FMLEnvironment.dist == Dist.DEDICATED_SERVER) {
            reg.playToClient(ResurrectionOfferPayload.TYPE, ResurrectionOfferPayload.STREAM_CODEC, (payload, ctx) -> {});
            reg.playToClient(TotemAnimPayload.TYPE,         TotemAnimPayload.STREAM_CODEC,         (payload, ctx) -> {});
        }
    }

    // ---------- C->S handlers ----------

    private static void handlePurseDepositAllOnServer(final PurseDepositAllPayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            final ServerPlayer sp = (ServerPlayer) ctx.player();
            if (sp == null || sp.containerMenu == null) return;
            final int slotId = payload.slotId();
            if (slotId < 0 || slotId >= sp.containerMenu.slots.size()) return;
            var slot = sp.containerMenu.getSlot(slotId);
            if (slot == null) return;
            var st = slot.getItem();
            if (!(st.getItem() instanceof net.swirly.dtessentialsnf.item.CoinPurseItem)) return;

            net.swirly.dtessentialsnf.item.CoinPurseItem.depositAllFromInventory(st, sp);
            sp.containerMenu.broadcastChanges();
        });
    }

    private static void handlePurseWithdrawOnServer(final PurseWithdrawPayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            final ServerPlayer sp = (ServerPlayer) ctx.player();
            if (sp == null || sp.containerMenu == null) return;
            final int slotId = payload.slotId();
            if (slotId < 0 || slotId >= sp.containerMenu.slots.size()) return;
            var slot = sp.containerMenu.getSlot(slotId);
            if (slot == null) return;
            var st = slot.getItem();
            if (!(st.getItem() instanceof net.swirly.dtessentialsnf.item.CoinPurseItem)) return;

            if (payload.all()) {
                net.swirly.dtessentialsnf.item.CoinPurseItem.withdrawAll(st, sp);
            } else {
                net.swirly.dtessentialsnf.item.CoinPurseItem.withdrawOneStack(st, sp);
            }
            sp.containerMenu.broadcastChanges();
        });
    }

    private static void handleResurrectionChoiceOnServer(final ResurrectionChoicePayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {});
    }

    // ---------- helpers (retained) ----------
    @SuppressWarnings("unused")
    private static void respawnAtWorldSpawn(ServerPlayer sp) {
        ServerLevel over = sp.server.getLevel(Level.OVERWORLD);
        if (over == null) over = sp.server.overworld();
        var spawn = over.getSharedSpawnPos();
        Vec3 pos = new Vec3(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5);
        teleport(sp, over, pos);
    }

    @SuppressWarnings("unused")
    private static void teleport(ServerPlayer sp, ServerLevel toLevel, Vec3 pos) {
        sp.teleportTo(toLevel, pos.x, pos.y, pos.z, sp.getYRot(), sp.getXRot());
    }
}

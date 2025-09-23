package net.swirly.dtessentialsnf.net;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.lives.LivesApi;

import java.util.UUID;

/**
 * Server-side networking:
 * - Registers C->S handlers (real)
 * - Registers S->C payload types as no-ops so channels exist during handshake
 * Choice meanings:
 *   0 -> Respawn at Reviver (teleport to reviver's position/level)
 *   1 -> Respawn at World Spawn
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
    }


    // ---------- C->S handlers ----------

    private static void handlePurseDepositAllOnServer(final PurseDepositAllPayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            final ServerPlayer sp = (ServerPlayer) ctx.player();
            if (sp == null || sp.containerMenu == null) return;
            int slotId = payload.slotId();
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
            int slotId = payload.slotId();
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
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;

            // ----- Where to spawn -----
            if (payload.choiceIndex() == 0) {
                // Spawn at reviver
                final UUID reviverId = payload.reviverId();
                final ServerPlayer rev = sp.server.getPlayerList().getPlayer(reviverId);
                if (rev != null) {
                    teleport(sp, rev.serverLevel(), rev.position());
                } else {
                    // Reviver offline? Fallback to world spawn.
                    respawnAtWorldSpawn(sp);
                }
            } else {
                // World spawn
                respawnAtWorldSpawn(sp);
            }

            // ----- Force SURVIVAL -----
            if (sp.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) {
                sp.setGameMode(GameType.SURVIVAL);
            }

            // ----- Ensure at least 1 life (clamped to MAX) -----
            int current = LivesApi.get(sp);
            int next = Math.max(1, Math.min(LivesApi.MAX_LIVES, current));
            if (next != current) {
                LivesApi.set(sp, next);
            }

            // ----- Restore & short safety buffs -----
            sp.setHealth(sp.getMaxHealth());
            sp.getFoodData().setFoodLevel(20);
            sp.getFoodData().setSaturation(20.0F);
            sp.removeAllEffects();
            sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1, false, true));
            sp.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1, false, true));
        });
    }

    // ---------- S->C no-op (server side only) ----------
    private static void noopClientbound(final Object ignored, final IPayloadContext ctx) {
        // Intentionally empty: server never handles clientbound payloads.
    }

    // ---------- helpers ----------
    private static void respawnAtWorldSpawn(ServerPlayer sp) {
        ServerLevel over = sp.server.getLevel(Level.OVERWORLD);
        if (over == null) over = sp.server.overworld();
        BlockPos spawn = over.getSharedSpawnPos();
        Vec3 pos = new Vec3(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5);
        teleport(sp, over, pos);
    }

    private static void teleport(ServerPlayer sp, ServerLevel toLevel, Vec3 pos) {
        sp.teleportTo(toLevel, pos.x, pos.y, pos.z, sp.getYRot(), sp.getXRot());
    }
}

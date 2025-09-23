package net.swirly.dtessentialsnf.net;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.lives.LivesApi;

import java.util.Optional;

@EventBusSubscriber(modid = DTEssentials.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModNetworking {
    private ModNetworking() {}

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar(DTEssentials.MODID).versioned("1");

        // CLIENT -> SERVER
        reg.playToServer(PurseDepositAllPayload.TYPE,    PurseDepositAllPayload.STREAM_CODEC,    ModNetworking::handlePurseDepositAllOnServer);
        reg.playToServer(PurseWithdrawPayload.TYPE,      PurseWithdrawPayload.STREAM_CODEC,      ModNetworking::handlePurseWithdrawOnServer);
        reg.playToServer(ResurrectionChoicePayload.TYPE, ResurrectionChoicePayload.STREAM_CODEC, ModNetworking::handleResurrectionChoiceOnServer);
        // SERVER -> CLIENT are in ClientNetworking (Dist.CLIENT)
    }

    private static void handlePurseDepositAllOnServer(final PurseDepositAllPayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            // TODO: server-side purse deposit logic
        });
    }

    private static void handlePurseWithdrawOnServer(final PurseWithdrawPayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            // TODO: server-side withdraw logic
        });
    }

    private static void handleResurrectionChoiceOnServer(final ResurrectionChoicePayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;

            // Only resurrect zero-life players
            if (LivesApi.get(sp) > 0) return;

            // 0 = Bed (fallback if invalid); 1 = World spawn; default -> fallback
            if (payload.choiceIndex() == 0) {
                respawnAtBedOrFallback(sp);
            } else {
                respawnAtWorldSpawn(sp);
            }

            // Force SURVIVAL
            if (sp.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) {
                sp.setGameMode(GameType.SURVIVAL);
            }

            // +1 life (clamped)
            int current = LivesApi.get(sp);
            int next = Math.min(LivesApi.MAX_LIVES, current + 1);
            if (next != current) LivesApi.set(sp, next);

            // Heal/buffs
            sp.setHealth(sp.getMaxHealth());
            sp.getFoodData().setFoodLevel(20);
            sp.getFoodData().setSaturation(20.0F);
            sp.removeAllEffects();
            sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1, false, true));
            sp.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1, false, true));
        });
    }

    // ===== helpers =====

    private static void respawnAtBedOrFallback(ServerPlayer sp) {
        BlockPos bedPos = sp.getRespawnPosition();
        ResourceKey<Level> bedDim = sp.getRespawnDimension();
        if (bedPos != null && bedDim != null) {
            ServerLevel bedLevel = sp.server.getLevel(bedDim);
            if (bedLevel != null) {
                // (EntityType, CollisionGetter, BlockPos, Direction, float)
                Direction dir = Direction.fromYRot(sp.getRespawnAngle());
                Optional<Vec3> stand = BedBlock.findStandUpPosition(
                        EntityType.PLAYER, bedLevel, bedPos, dir, sp.getRespawnAngle()
                );
                if (stand.isPresent()) {
                    teleport(sp, bedLevel, stand.get());
                    return;
                }
            }
        }
        respawnAtWorldSpawn(sp);
    }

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

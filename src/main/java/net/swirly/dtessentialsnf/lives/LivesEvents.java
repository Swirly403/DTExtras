package net.swirly.dtessentialsnf.lives;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.swirly.dtessentialsnf.DTEssentials;

@EventBusSubscriber(modid = DTEssentials.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class LivesEvents {

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        LivesApi.ensureDefault(sp);
        LivesApi.enforceSpectatorIfDead(sp);
        LivesScoreboard.update(sp);
        sp.displayClientMessage(Component.literal("Lives: " + LivesApi.get(sp)), true);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        int lives = LivesApi.get(sp);
        if (lives > 0) {
            LivesApi.set(sp, lives - 1);
        }
        sp.displayClientMessage(Component.literal("You died. Lives remaining: " + LivesApi.get(sp)), true);
        // Spectator enforcement will happen cleanly on respawn/login
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        LivesApi.enforceSpectatorIfDead(sp);
        LivesScoreboard.update(sp);
        if (LivesApi.get(sp) <= 0) {
            sp.displayClientMessage(Component.literal("Out of lives. Spectator mode."), true);
        }
    }
}

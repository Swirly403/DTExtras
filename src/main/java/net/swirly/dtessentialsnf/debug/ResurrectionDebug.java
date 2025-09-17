package net.swirly.dtessentialsnf.debug;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.swirly.dtessentialsnf.net.ResurrectionOfferPayload;

public final class ResurrectionDebug {
    private ResurrectionDebug() {}

    /** Call this once in your mod init to hook the command. */
    public static void init() {
        // Register our listener on the FORGE/NeoForge event bus
        NeoForge.EVENT_BUS.addListener(ResurrectionDebug::onRegisterCommands);
    }

    // No @SubscribeEvent needed when you addListener the method directly
    private static void onRegisterCommands(final RegisterCommandsEvent e) {
        e.getDispatcher().register(
                Commands.literal("revive_offer_here")
                        .requires(src -> src.hasPermission(2)) // op-only
                        .executes(ctx -> {
                            ServerPlayer self = ctx.getSource().getPlayerOrException();
                            PacketDistributor.sendToPlayer(self,
                                    new ResurrectionOfferPayload(self.getUUID(), self.getGameProfile().getName()));
                            ctx.getSource().sendSuccess(() -> Component.literal("Sent yourself a revive offer (debug)."), true);
                            return 1;
                        })
        );
    }
}

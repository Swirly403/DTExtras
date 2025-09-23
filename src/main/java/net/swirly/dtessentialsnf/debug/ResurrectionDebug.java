package net.swirly.dtessentialsnf.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.swirly.dtessentialsnf.lives.LivesApi;
import net.swirly.dtessentialsnf.net.ResurrectionOfferPayload;
import net.swirly.dtessentialsnf.resurrection.ResurrectionOffers;

public final class ResurrectionDebug {
    private ResurrectionDebug() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ResurrectionDebug::onRegisterCommands);
    }

    private static void onRegisterCommands(final RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = Commands.literal("revive_offer_here")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    ServerPlayer self = ctx.getSource().getPlayerOrException();

                    // ✅ Gate: only show if you have 0 lives
                    if (LivesApi.get(self) > 0) {
                        ctx.getSource().sendSystemMessage(Component.literal("You already have lives; no resurrection needed."));
                        return 0;
                    }

                    PacketDistributor.sendToPlayer(
                            self,
                            new ResurrectionOfferPayload(ResurrectionOffers.standardChoices(self))
                    );

                    ctx.getSource().sendSystemMessage(Component.literal("Resurrection offer sent (2 options)."));
                    return 1;
                });

        event.getDispatcher().register(cmd);
    }

    public static void sendOfferTo(ServerPlayer target) {
        if (LivesApi.get(target) > 0) {
            // silently ignore; or message the admin/sender where you call this
            return;
        }
        PacketDistributor.sendToPlayer(
                target,
                new ResurrectionOfferPayload(ResurrectionOffers.standardChoices(target))
        );
    }
}

package net.swirly.dtessentialsnf.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.lives.LivesApi;

import java.util.Collection;

@EventBusSubscriber(modid = DTEssentials.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class LivesCommands {

    private static final int MAX_LIVES = 3; // keep in sync with your cap

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(root());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> root() {
        return Commands.literal("lives")
                .requires(src -> src.hasPermission(2))

                // /lives get <targets>
                .then(Commands.literal("get")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> {
                                    Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
                                    for (ServerPlayer p : targets) {
                                        int v = LivesApi.get(p);
                                        ctx.getSource().sendSuccess(() ->
                                                Component.literal(p.getGameProfile().getName() + ": " + v + "/" + MAX_LIVES), false);
                                    }
                                    return targets.size();
                                }))
                )

                // /lives set <targets> <amount>
                .then(Commands.literal("set")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(0, MAX_LIVES))
                                        .executes(ctx -> {
                                            Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
                                            int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                            int changed = 0;
                                            for (ServerPlayer p : targets) {
                                                int clamped = clamp(amount);
                                                LivesApi.set(p, clamped);
                                                changed++;
                                                ctx.getSource().sendSuccess(() ->
                                                        Component.literal("Set " + p.getGameProfile().getName() + " to " + clamped + " lives."), true);
                                            }
                                            return changed;
                                        })
                                )
                        )
                )

                // /lives add <targets> <amount>
                .then(Commands.literal("add")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                        .executes(ctx -> {
                                            Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
                                            int amt = IntegerArgumentType.getInteger(ctx, "amount");
                                            int changed = 0;
                                            for (ServerPlayer p : targets) {
                                                int newVal = clamp(LivesApi.get(p) + amt);
                                                LivesApi.set(p, newVal);
                                                changed++;
                                                ctx.getSource().sendSuccess(() ->
                                                        Component.literal("Gave " + amt + " lives to " + p.getGameProfile().getName()
                                                                + " (" + newVal + "/" + MAX_LIVES + ")."), true);
                                            }
                                            return changed;
                                        })
                                )
                        )
                )

                // /lives remove <targets> <amount>
                .then(Commands.literal("remove")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                        .executes(ctx -> {
                                            Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
                                            int amt = IntegerArgumentType.getInteger(ctx, "amount");
                                            int changed = 0;
                                            for (ServerPlayer p : targets) {
                                                int newVal = clamp(LivesApi.get(p) - amt);
                                                LivesApi.set(p, newVal);
                                                changed++;
                                                ctx.getSource().sendSuccess(() ->
                                                        Component.literal("Removed " + amt + " lives from " + p.getGameProfile().getName()
                                                                + " (" + newVal + "/" + MAX_LIVES + ")."), true);
                                            }
                                            return changed;
                                        })
                                )
                        )
                );
    }

    private static int clamp(int v) {
        if (v < 0) return 0;
        if (v > MAX_LIVES) return MAX_LIVES;
        return v;
    }
}

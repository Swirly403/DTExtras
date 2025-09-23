package net.swirly.dtessentialsnf.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.minecraft.world.item.ItemStack;

/**
 * /coins [player]
 * Reports how many coin "units" a player has in inventory (loose coins + all purses).
 * Base-9 units as defined by CoinPurseItem (C=1, S=9, G=81, P=729).
 *
 * Minimal integration: just drop this class in. No other files need edits.
 */
@EventBusSubscriber(modid = DTEssentials.MODID)
public final class CoinsCommand {
    private CoinsCommand() {}

    @SubscribeEvent
    public static void register(final RegisterCommandsEvent e) {
        final CommandDispatcher<CommandSourceStack> d = e.getDispatcher();

        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("coins")
            // Self
            .executes(ctx -> {
                ServerPlayer self = ctx.getSource().getPlayerOrException();
                return report(ctx.getSource(), self);
            })
            // Target (requires permission level 2 like vanilla /effect et al.)
            .then(Commands.argument("player", EntityArgument.player())
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                    return report(ctx.getSource(), target);
                }));

        d.register(root);
    }

    private static int report(CommandSourceStack src, ServerPlayer p) {
        long purseUnits = sumPurseUnits(p);
        long looseUnits = sumLooseCoinUnits(p);
        long total = purseUnits + looseUnits;

        Component msg = Component.literal(p.getGameProfile().getName() + " has " + total + "u")
                .append(Component.literal("  (purse: " + purseUnits + "u, loose: " + looseUnits + "u)").withStyle(style -> style.withItalic(true)));

        src.sendSuccess(() -> msg, false);
        return (int)Math.min(Integer.MAX_VALUE, total);
    }

    private static long sumPurseUnits(ServerPlayer p) {
        long sum = 0;
        for (ItemStack s : p.getInventory().items)   if (s.getItem() instanceof CoinPurseItem) sum += CoinPurseItem.getUnits(s);
        for (ItemStack s : p.getInventory().offhand) if (s.getItem() instanceof CoinPurseItem) sum += CoinPurseItem.getUnits(s);
        for (ItemStack s : p.getInventory().armor)   if (s.getItem() instanceof CoinPurseItem) sum += CoinPurseItem.getUnits(s);
        return sum;
    }

    private static long sumLooseCoinUnits(ServerPlayer p) {
        long sum = 0;
        for (ItemStack s : p.getInventory().items)   sum += CoinPurseItem.unitsFor(s);
        for (ItemStack s : p.getInventory().offhand) sum += CoinPurseItem.unitsFor(s);
        for (ItemStack s : p.getInventory().armor)   sum += CoinPurseItem.unitsFor(s);
        return sum;
    }
}

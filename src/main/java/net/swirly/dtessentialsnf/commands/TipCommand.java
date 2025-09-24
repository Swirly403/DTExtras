package net.swirly.dtessentialsnf.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * /tip <player> <amount>
 * - Requires both sender and recipient to have a coin purse.
 * - Pulls strictly from sender's purse units (not loose coins).
 * - Fails if insufficient units.
 * - On success: deducts from sender purse, adds to recipient purse,
 *   and sends a random flavor message to the recipient.
 */
@EventBusSubscriber(modid = DTEssentials.MODID)
public final class TipCommand {
    private TipCommand() {}

    @SubscribeEvent
    public static void register(final RegisterCommandsEvent e) {
        final CommandDispatcher<CommandSourceStack> d = e.getDispatcher();

        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("tip")
            .then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("amount", LongArgumentType.longArg(1))
                    .executes(ctx -> {
                        ServerPlayer from = ctx.getSource().getPlayerOrException();
                        ServerPlayer to   = EntityArgument.getPlayer(ctx, "player");
                        long amount       = LongArgumentType.getLong(ctx, "amount");
                        return doTip(ctx.getSource(), from, to, amount);
                    }))
            );

        d.register(root);
    }

    private static int doTip(CommandSourceStack src, ServerPlayer from, ServerPlayer to, long amount) {
        if (from.getUUID().equals(to.getUUID())) {
            src.sendFailure(Component.literal("You can't tip yourself."));
            return 0;
        }

        ItemStack fromPurse = findFirstPurse(from.getInventory());
        ItemStack toPurse   = findFirstPurse(to.getInventory());

        if (fromPurse.isEmpty()) {
            src.sendFailure(Component.literal("You don't have a coin purse."));
            return 0;
        }
        if (toPurse.isEmpty()) {
            src.sendFailure(Component.literal(to.getGameProfile().getName() + " doesn't have a coin purse."));
            return 0;
        }

        long bal = CoinPurseItem.getUnits(fromPurse);
        if (bal < amount) {
            src.sendFailure(Component.literal("Not enough in your purse. You have " + bal + "u."));
            return 0;
        }

        // Perform transfer
        CoinPurseItem.setUnits(fromPurse, bal - amount);
        CoinPurseItem.addUnits(toPurse, amount);

        // Notify both players
        src.sendSuccess(() -> Component.literal("Tipped " + amount + "u to " + to.getGameProfile().getName() + "."), false);
        to.sendSystemMessage(randomFlavor(src.getTextName(), amount));

        return (int)Math.min(Integer.MAX_VALUE, amount);
    }

    private static ItemStack findFirstPurse(Inventory inv) {
        ItemStack s = CoinPurseItem.findFirstPurse(inv);
        return s == null ? ItemStack.EMPTY : s;
    }

    private static Component randomFlavor(String sender, long amount) {
        List<Component> lines = List.of(
            Component.literal("✨ You received " + amount + "u from " + sender + "!"),
            Component.literal("💸 " + sender + " just tipped you " + amount + "u."),
            Component.literal("🪙 A clink in your purse! +" + amount + "u from " + sender + "."),
            Component.literal("🎁 A little something from " + sender + ": +" + amount + "u."),
            Component.literal("🙌 " + sender + " tossed you " + amount + "u. Nice!")
        );
        int i = ThreadLocalRandom.current().nextInt(lines.size());
        return lines.get(i);
    }
}

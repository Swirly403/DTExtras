package net.swirly.dtessentialsnf.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class DinoItem extends Item {
    public DinoItem(Properties props) { super(props.stacksTo(1)); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.pass(stack);

        ServerPlayer sp = (ServerPlayer) player;

        // 1) Consume the item and record usage
        //stack.shrink(1);
        player.awardStat(Stats.ITEM_USED.get(this));

        // 2) Broadcast "<player> lost the game." to everyone online
        Component broadcast = Component.literal(sp.getGameProfile().getName() + " lost the game.");
        // Iterate to avoid mapping differences across NeoForge versions
        sp.server.getPlayerList().getPlayers().forEach(p -> p.sendSystemMessage(broadcast));

        // 3) Kick the user with a Chrome-style "no internet" message (paraphrased)
        String msg = String.join("\n",
                "No internet.",
                "",
                "Try:",
                "• Check network cables, modem, and router",
                "• Reconnect to Wi-Fi",
                "• Run Network Diagnostics",
                "",
                "ERR_INTERNET_DISCONNECTED"
        );
        sp.connection.disconnect(Component.literal(msg));

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}

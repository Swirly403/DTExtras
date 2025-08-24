package net.swirly.dtessentialsnf.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class PossumItem extends Item {
    public PossumItem(Properties props) {
        super(props.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.pass(stack);

        ServerPlayer user = (ServerPlayer) player;
        ServerPlayer target = user.server.getPlayerList().getPlayerByName("Assassinfree458");
        if (target == null) {
            user.displayClientMessage(
                    Component.literal("The possum is not online.").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }

        ServerLevel dest = user.serverLevel();
        target.teleportTo(dest, user.getX(), user.getY(), user.getZ(), user.getYRot(), user.getXRot());
        user.displayClientMessage(Component.literal("The possum has arrived."), true);
        target.displayClientMessage(Component.literal("You were teleported to " + user.getGameProfile().getName() + "."), true);

        // If you want the item to be consumed, uncomment:
         stack.shrink(1);

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}

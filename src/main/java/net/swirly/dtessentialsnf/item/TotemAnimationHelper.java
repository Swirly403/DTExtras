package net.swirly.dtessentialsnf.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.swirly.dtessentialsnf.net.TotemAnimPayload;

public class TotemAnimationHelper {
    /** Shows the activation animation using the exact stack's model/texture on the client. */
    public static void playTotemAnimation(ServerPlayer player, ItemStack stack) {
        PacketDistributor.sendToPlayer(player, new TotemAnimPayload(stack.copy()));
    }
}

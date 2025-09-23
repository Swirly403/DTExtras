package net.swirly.dtessentialsnf.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.swirly.dtessentialsnf.net.TotemAnimPayload;

public final class TotemAnimationHelper {
    private TotemAnimationHelper() {}

    public static void playFor(ServerPlayer player, ItemStack stack) {
        // send a copy so client has its own render stack
        PacketDistributor.sendToPlayer(player, new TotemAnimPayload(stack.copy()));
    }

    // Back-compat alias if other code still calls this name
    public static void playTotemAnimation(ServerPlayer player, ItemStack stack) {
        playFor(player, stack);
    }
}

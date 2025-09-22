package net.swirly.dtessentialsnf.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class PossumItem extends Item {

    private static final String TARGET_NAME = "Assassinfree458";

    public PossumItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide && player instanceof ServerPlayer self) {
            ServerPlayer target = self.server.getPlayerList().getPlayerByName(TARGET_NAME);

            if (target == null) {
                // Offline notice
                self.sendSystemMessage(Component.literal("The Possum is offline.").withStyle(ChatFormatting.YELLOW));
                return InteractionResultHolder.pass(stack);
            }

            // Online → do the teleport per crouch rule
            boolean crouchInvert = player.isCrouching();

            if (crouchInvert) {
                // You -> target
                self.stopRiding();
                ServerLevel dst = target.serverLevel();
                self.teleportTo(dst, target.getX(), target.getY(), target.getZ(), target.getYRot(), target.getXRot());
                pingTeleportSound(dst, self.getX(), self.getY(), self.getZ());
            } else {
                // Target -> you
                target.stopRiding();
                ServerLevel dst = self.serverLevel();
                target.teleportTo(dst, self.getX(), self.getY(), self.getZ(), self.getYRot(), self.getXRot());
                pingTeleportSound(dst, target.getX(), target.getY(), target.getZ());
            }

            // Arrival message to both players
            self.sendSystemMessage(Component.literal("The Possum has arrived.").withStyle(ChatFormatting.AQUA));
            if (target != self) {
                target.sendSystemMessage(Component.literal("The Possum has arrived.").withStyle(ChatFormatting.AQUA));
            }

            // Optional: cooldown/durability
            // self.getCooldowns().addCooldown(this, 20);
            // stack.hurtAndBreak(1, self, p -> p.broadcastBreakEvent(hand));
        }

        // Show use animation client-side
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /* ---------------- helpers ---------------- */

    private static void pingTeleportSound(ServerLevel level, double x, double y, double z) {
        level.playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 1.0f);
    }
}

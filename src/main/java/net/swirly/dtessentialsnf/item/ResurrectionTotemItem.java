package net.swirly.dtessentialsnf.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.swirly.dtessentialsnf.lives.LivesApi;
import net.swirly.dtessentialsnf.net.ResurrectionOfferPayload;
import net.swirly.dtessentialsnf.resurrection.ResurrectionOffers;

public class ResurrectionTotemItem extends Item {
    public ResurrectionTotemItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.pass(stack);
        ServerPlayer sp = (ServerPlayer) player;

        // Example target selection (by item name). Replace with your targeting logic.
        String targetName = stack.getHoverName().getString().trim();
        ServerPlayer target = sp.server.getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            sp.displayClientMessage(Component.literal("Target is not online.").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }

        // Only offer to zero-life players
        if (LivesApi.get(target) > 0) {
            sp.displayClientMessage(Component.literal(target.getGameProfile().getName() + " already has lives; cannot resurrect.")
                    .withStyle(ChatFormatting.YELLOW), true);
            return InteractionResultHolder.fail(stack);
        }

        // Send offer (includes REVIVER UUID)
        PacketDistributor.sendToPlayer(
                target,
                new ResurrectionOfferPayload(sp.getUUID(), ResurrectionOffers.standardChoices(target))
        );

        // Consume the totem (don’t in creative)
        if (!sp.getAbilities().instabuild) {
            stack.shrink(1);
        }

        sp.displayClientMessage(Component.literal("Sent a resurrection offer to " + target.getGameProfile().getName() + ".")
                .withStyle(ChatFormatting.GREEN), true);

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) { return true; } // glint
}

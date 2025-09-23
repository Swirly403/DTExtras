package net.swirly.dtessentialsnf.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.swirly.dtessentialsnf.lives.LivesApi;

public class ExchangeTotemItem extends Item {
    public ExchangeTotemItem(Properties props) {
        super(props.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.pass(stack);
        ServerPlayer sp = (ServerPlayer) player;

        // Target name is the item's display name (rename in anvil)
        String targetName = stack.getHoverName().getString().trim();
        ServerPlayer target = sp.server.getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            sp.displayClientMessage(Component.literal("Target is not online. Cannot transfer now.")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }

        int giverLives = LivesApi.get(sp);
        if (giverLives <= 0) {
            sp.displayClientMessage(Component.literal("You have no lives to give.")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }

        int targetLives = LivesApi.get(target);
        if (targetLives >= LivesApi.MAX_LIVES) {
            sp.displayClientMessage(Component.literal(
                            target.getGameProfile().getName() + " already has the maximum of "
                                    + LivesApi.MAX_LIVES + " lives.")
                    .withStyle(ChatFormatting.YELLOW), true);
            return InteractionResultHolder.fail(stack);
        }

        // Play activation using THIS item's model/texture (send the actual stack)
        TotemAnimationHelper.playFor(sp, stack);
        TotemAnimationHelper.playFor(target, stack);

        // Consume & SFX
        stack.shrink(1);
        player.awardStat(Stats.ITEM_USED.get(this));
        level.playSound(null, sp.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0f, 1.0f);

        // Transfer (values will be clamped by LivesApi.set)
        LivesApi.set(target, targetLives + 1);
        LivesApi.set(sp, giverLives - 1);

        sp.displayClientMessage(Component.literal("Gave 1 life to " + target.getGameProfile().getName() + ".")
                .withStyle(ChatFormatting.GREEN), true);
        target.displayClientMessage(Component.literal("You received 1 life from " + sp.getGameProfile().getName() + ".")
                .withStyle(ChatFormatting.GREEN), true);

        // If giver hit 0, flip to spectator
        if (LivesApi.get(sp) <= 0 && sp.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
            sp.setGameMode(GameType.SPECTATOR);
            sp.displayClientMessage(Component.literal("You gave your last life. You are now in spectator.")
                    .withStyle(ChatFormatting.DARK_RED), true);
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    // Always render enchantment glint
    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}

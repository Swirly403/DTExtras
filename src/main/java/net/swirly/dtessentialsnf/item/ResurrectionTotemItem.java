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

public class ResurrectionTotemItem extends Item {
    public ResurrectionTotemItem(Properties props) {
        super(props.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.pass(stack);
        ServerPlayer sp = (ServerPlayer) player;

        // target name comes from the display name (anvil-rename)
        String targetName = stack.getHoverName().getString().trim();
        ServerPlayer target = sp.server.getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            sp.displayClientMessage(Component.literal("Target is not online. Cannot revive now.")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }

        if (LivesApi.get(target) > 0) {
            sp.displayClientMessage(Component.literal(target.getGameProfile().getName() + " already has lives.")
                    .withStyle(ChatFormatting.YELLOW), true);
            return InteractionResultHolder.fail(stack);
        }

        // Play custom item-activation animation using THIS item's texture/model
        TotemAnimationHelper.playTotemAnimation(sp, stack);

        // Consume & sfx
        stack.shrink(1);
        player.awardStat(Stats.ITEM_USED.get(this));
        level.playSound(null, sp.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0f, 1.0f);

        // Apply revive
        LivesApi.set(target, 1);
        if (target.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
            target.setGameMode(GameType.SURVIVAL);
        }

        target.displayClientMessage(Component.literal("You have been revived and now have 1 life.")
                .withStyle(ChatFormatting.GREEN), true);
        sp.displayClientMessage(Component.literal("Revived " + target.getGameProfile().getName() + " to 1 life.")
                .withStyle(ChatFormatting.GREEN), true);

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    // Always render enchantment glint
    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}

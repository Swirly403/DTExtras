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
import net.swirly.dtessentialsnf.net.ResurrectionOfferPayload;

public class ResurrectionTotemItem extends Item {
    public ResurrectionTotemItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.pass(stack);
        ServerPlayer sp = (ServerPlayer) player;

        // Find ANY dead/spectator player in the server (not just nearby)
        ServerPlayer target = findAnyDeadOrSpectator(sp);
        if (target == null) {
            sp.displayClientMessage(Component.literal("No dead players are online.").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }

        // Totem pop + sound on the user
        sp.awardStat(Stats.ITEM_USED.get(this));
        TotemAnimationHelper.playTotemAnimation(sp, stack);
        level.playSound(null, sp.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);

        // Consume (unless creative)
        if (!sp.getAbilities().instabuild) stack.shrink(1);

        // Send offer to target — target chooses spawn vs reviver TP; we do NOT revive yet
        target.displayClientMessage(
                Component.literal(sp.getGameProfile().getName() + " is offering to revive you.").withStyle(ChatFormatting.GOLD),
                true
        );
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                target, new ResurrectionOfferPayload(sp.getUUID(), sp.getGameProfile().getName())
        );
        sp.displayClientMessage(
                Component.literal("Waiting for " + target.getGameProfile().getName() + " to choose where to revive.")
                        .withStyle(ChatFormatting.GRAY),
                true
        );

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private ServerPlayer findAnyDeadOrSpectator(ServerPlayer invoker) {
        // Prefer: anyone in spectator or with <=0 lives, excluding invoker
        for (ServerPlayer p : invoker.server.getPlayerList().getPlayers()) {
            if (p == invoker) continue;
            GameType gt = p.gameMode.getGameModeForPlayer();
            if (gt == GameType.SPECTATOR || LivesApi.get(p) <= 0) return p;
        }
        return null;
    }

    @Override
    public boolean isFoil(ItemStack stack) { return true; }
}

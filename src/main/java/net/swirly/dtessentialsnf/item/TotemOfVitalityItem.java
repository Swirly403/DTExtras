package net.swirly.dtessentialsnf.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.swirly.dtessentialsnf.lives.LivesApi;
import net.swirly.dtessentialsnf.net.TotemAnimPayload;

public class TotemOfVitalityItem extends Item {
    private static final int MAX_LIVES = 3; // keep in sync with your cap

    public TotemOfVitalityItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.pass(stack);
        }

        ServerPlayer sp = (ServerPlayer) player;
        int current = LivesApi.get(sp);
        if (current >= MAX_LIVES) {
            sp.displayClientMessage(Component.literal("You’re already at the maximum lives."), true);
            return InteractionResultHolder.fail(stack);
        }

        // Grant +1 life, clamped to max
        int after = Math.min(MAX_LIVES, current + 1);
        LivesApi.set(sp, after);

        // Play the totem animation using THIS item's texture (send the stack!)
        sp.connection.send(new TotemAnimPayload(stack.copy()));

        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);

        // Consume (don’t consume in creative)
        if (!sp.getAbilities().instabuild) {
            stack.shrink(1);
        }

        sp.displayClientMessage(Component.literal("Gained +1 life (" + after + "/" + MAX_LIVES + ")."), true);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        // Show the glint like other totems (change to false if you want no glint)
        return true;
    }
}

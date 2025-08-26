package net.swirly.dtessentialsnf.shop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.block.ModBlocks;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

@EventBusSubscriber(modid = DTEssentials.MODID)
public final class ShopUseEvents {
    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        Level level = e.getLevel();
        BlockPos pos = e.getPos();
        if (!level.getBlockState(pos).is(ModBlocks.SHOP.get())) return;

        if (level.isClientSide) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }

        Player player = e.getEntity();
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof ShopBlockEntity shop)) return;

        ItemStack held = e.getItemStack();
        boolean purse = held.getItem() instanceof CoinPurseItem;
        boolean coin  = CoinPurseItem.isCoin(held);

        if (purse || coin) {
            boolean ok = shop.tryBuy((ServerPlayer) player, held, purse);
            e.setCancellationResult(ok ? InteractionResult.CONSUME : InteractionResult.FAIL);
            e.setCanceled(true);
            return;
        }

        if (!player.getUUID().equals(shop.getOwner())) {
            player.displayClientMessage(Component.literal("Only the owner can configure this shop."), true);
            e.setCancellationResult(InteractionResult.FAIL);
            e.setCanceled(true);
            return;
        }

        ((ServerPlayer) player).openMenu(shop, buf -> buf.writeBlockPos(pos));
        e.setCancellationResult(InteractionResult.CONSUME);
        e.setCanceled(true);
    }
}

package net.swirly.dtessentialsnf.shop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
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

/**
 * Keep this listener minimal: only owner-config open parity with Creative.
 * Do NOT block normal buy/sell; let ShopBlock.use(...) handle that.
 */
@EventBusSubscriber(modid = DTEssentials.MODID)
public class ShopUseEvents {

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        Level level = e.getLevel();
        Player player = e.getEntity();
        BlockPos pos = e.getPos();

        // Only care about the regular shop block
        if (level.getBlockState(pos).getBlock() != ModBlocks.SHOP.get()) return;

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof ShopBlockEntity shop)) return;

        // First-time claim still handled by ShopBlock.use(); don't pre-empt.
        if (shop.getOwner() == null) return;

        // Mirror Creative UX for owner-only config open:
        // - if owner AND (sneaking OR (not paying & both hands empty)) => open config here
        // - else: do nothing; let the block handle buy/sell
        boolean isOwner = shop.isOwner(player);
        if (!isOwner) return;

        // Detect "paying" intent like Creative: purse/coin in either hand counts as paying.
        ItemStack main = player.getItemInHand(InteractionHand.MAIN_HAND);
        ItemStack off  = player.getItemInHand(InteractionHand.OFF_HAND);

        boolean mainPurse = main.getItem() instanceof CoinPurseItem;
        boolean offPurse  = off.getItem()  instanceof CoinPurseItem;
        boolean mainCoin  = CoinPurseItem.isCoin(main);
        boolean offCoin   = CoinPurseItem.isCoin(off);

        boolean isPay = (mainPurse || mainCoin || offPurse || offCoin);
        boolean emptyBothHands = main.isEmpty() && off.isEmpty();

        boolean wantsCfg = player.isShiftKeyDown() || (!isPay && emptyBothHands);
        if (!wantsCfg) return; // owner is acting like a customer—do not intercept

        if (player instanceof ServerPlayer sp) {
            sp.openMenu(shop, buf -> buf.writeBlockPos(pos));
            e.setCancellationResult(InteractionResult.CONSUME);
            e.setCanceled(true);
        }
    }
}

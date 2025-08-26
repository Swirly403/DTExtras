package net.swirly.dtessentialsnf.shop;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.block.ModBlocks;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;

@EventBusSubscriber(modid = DTEssentials.MODID)
public final class ShopPlacementEvents {

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        if (!(event.getLevel() instanceof Level level)) return;
        if (level.isClientSide) return;

        BlockPos pos = event.getPos();
        if (!event.getPlacedBlock().is(ModBlocks.SHOP.get())) return;

        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ShopBlockEntity shop) {
            shop.setOwner(p.getUUID());
        }
    }
}

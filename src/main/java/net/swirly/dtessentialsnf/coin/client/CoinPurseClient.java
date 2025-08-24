package net.swirly.dtessentialsnf.coin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.swirly.dtessentialsnf.net.PurseWithdrawPayload;

@EventBusSubscriber(modid = DTEssentials.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public class CoinPurseClient {

    @SubscribeEvent
    public static void onMouseClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (!(e.getScreen() instanceof AbstractContainerScreen<?> cs)) return;
        if (e.getButton() != 1) return; // right click only

        Slot hovered = cs.getSlotUnderMouse();
        if (hovered == null) return;
        ItemStack stack = hovered.getItem();
        if (!(stack.getItem() instanceof CoinPurseItem)) return;

        boolean all = Screen.hasShiftDown();
        var con = Minecraft.getInstance().getConnection();
        if (con != null) {
            con.send(new PurseWithdrawPayload(hovered.index, all));
            e.setCanceled(true); // stop vanilla from picking the stack up with the mouse
        }
    }
}

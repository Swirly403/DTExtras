package net.swirly.dtessentialsnf.coin.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.swirly.dtessentialsnf.net.PurseDepositAllPayload;
import net.swirly.dtessentialsnf.net.PurseWithdrawPayload;
import org.lwjgl.glfw.GLFW;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * Client-only hotkeys for the Coin Purse while hovering it in an inventory/container screen.
 * Three editable bindings:
 *  - withdraw_one (default C)
 *  - withdraw_all (default A)
 *  - deposit_all  (default unbound)
 *
 * Raw GUI fallback keeps legacy behavior: C, A, and Shift+A.
 */
@EventBusSubscriber(modid = DTEssentials.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CoinPurseKeys {
    private CoinPurseKeys() {}

    private static final String CAT = "key.categories.inventory";

    /** C = withdraw one (from hovered coin purse) */
    public static final KeyMapping WITHDRAW_ONE = new KeyMapping(
            "key.dtessentialsnf.purse.withdraw_one",
            KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_C,
            CAT
    );

    /** A = withdraw all */
    public static final KeyMapping WITHDRAW_ALL = new KeyMapping(
            "key.dtessentialsnf.purse.withdraw_all",
            KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_A,
            CAT
    );

    /** (Unbound by default) deposit all coins from inventory into the purse */
    public static final KeyMapping DEPOSIT_ALL = new KeyMapping(
            "key.dtessentialsnf.purse.deposit_all",
            KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CAT
    );

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent e) {
        e.register(WITHDRAW_ONE);
        e.register(WITHDRAW_ALL);
        e.register(DEPOSIT_ALL);
    }

    /** Compute the slotId (index into menu.slots) for the currently hovered slot. */
    private static int currentSlotId(AbstractContainerScreen<?> cs, Slot hovered) {
        return cs.getMenu().slots.indexOf(hovered); // this is what the server expects
    }

    // ---- GUI fallback (works even if key mappings are weird) ----
    @EventBusSubscriber(modid = DTEssentials.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static class GuiKeys {
        @SubscribeEvent
        public static void onGuiKey(ScreenEvent.KeyPressed.Pre e) {
            if (!(e.getScreen() instanceof AbstractContainerScreen<?> cs)) return;
            Slot hovered = cs.getSlotUnderMouse();
            if (hovered == null) return;
            ItemStack st = hovered.getItem();
            if (!(st.getItem() instanceof CoinPurseItem)) return;

            int slotId = currentSlotId(cs, hovered);
            if (slotId < 0) return;

            var con = Minecraft.getInstance().getConnection();
            if (con == null) return;

            int key = e.getKeyCode();
            boolean shift = Screen.hasShiftDown();

            if (key == GLFW.GLFW_KEY_C && !shift) {
                con.send(new PurseWithdrawPayload(slotId, false));
                e.setCanceled(true);
            } else if (key == GLFW.GLFW_KEY_A) {
                if (shift) con.send(new PurseDepositAllPayload(slotId));
                else       con.send(new PurseWithdrawPayload(slotId, true));
                e.setCanceled(true);
            }
        }

        // Also poll the KeyMappings each client tick so users can rebind them.
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post e) {
            Minecraft mc = Minecraft.getInstance();
            if (!(mc.screen instanceof AbstractContainerScreen<?> cs)) return;

            Slot hovered = cs.getSlotUnderMouse();
            if (hovered == null) return;
            ItemStack st = hovered.getItem();
            if (!(st.getItem() instanceof CoinPurseItem)) return;

            int slotId = currentSlotId(cs, hovered);
            if (slotId < 0) return;

            var con = mc.getConnection();
            if (con == null) return;

            if (WITHDRAW_ONE.consumeClick() && !Screen.hasShiftDown()) {
                con.send(new PurseWithdrawPayload(slotId, false));
            }
            if (WITHDRAW_ALL.consumeClick()) {
                con.send(new PurseWithdrawPayload(slotId, true));
            }
            if (DEPOSIT_ALL.consumeClick()) {
                con.send(new PurseDepositAllPayload(slotId));
            }
        }
    }
}

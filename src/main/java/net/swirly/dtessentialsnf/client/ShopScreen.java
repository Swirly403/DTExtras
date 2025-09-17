package net.swirly.dtessentialsnf.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.swirly.dtessentialsnf.menu.ShopMenu;

public class ShopScreen extends AbstractContainerScreen<ShopMenu> {

    private static final ResourceLocation SLOT_SPRITE =
            ResourceLocation.withDefaultNamespace("container/slot");

    private static final int LABEL_BUMP_COST = 26;
    private static final int LABEL_BUMP_EARN = 26;

    private static final Component TITLE_TEMPLATE = Component.literal("Template");
    private static final Component TITLE_STOCK    = Component.literal("Stock");
    private static final Component TITLE_COST     = Component.literal("Cost");
    private static final Component TITLE_EARN     = Component.literal("Earnings");
    private static final Component TITLE_INV      = Component.literal("Inventory");

    private static final int IMAGE_WIDTH   = 248;
    private static final int GRID_W        = 9 * 18;
    private static final int CENTER_BASE_X = (IMAGE_WIDTH - GRID_W) / 2;

    // Lower ONLY the Inventory header (title + divider) relative to the first player slot
    private static final int INV_HEADER_SHIFT_DOWN = 6; // <- adjust to taste

    public ShopScreen(ShopMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth  = IMAGE_WIDTH;
        this.imageHeight = 222;

        // hide vanilla labels; we draw our own
        this.titleLabelX     = 10_000;
        this.titleLabelY     = 10_000;
        this.inventoryLabelX = 10_000;
        this.inventoryLabelY = 10_000;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        final int L = this.leftPos;
        final int T = this.topPos;

        // anchors from actual slot positions
        int tX = L + safeX(0),  tY = T + safeY(0);
        int sX = L + safeX(1),  sY = T + safeY(1);
        int cX = L + safeX(6),  cY = T + safeY(6);
        int eX = L + safeX(10), eY = T + safeY(10);

        int centerOffset = (18 - this.font.lineHeight) / 2;
        int textYOffset  = centerOffset - 1;
        int labelLeft    = Math.min(Math.min(tX, sX), Math.min(cX, eX)) - 80;

        g.drawString(this.font, TITLE_TEMPLATE, labelLeft, tY + textYOffset, 0xFFFFFF, false);
        g.drawString(this.font, TITLE_STOCK,    labelLeft, sY + textYOffset, 0xFFFFFF, false);
        g.drawString(this.font, TITLE_COST,     labelLeft, cY + textYOffset + LABEL_BUMP_COST, 0xFFFFFF, false);
        g.drawString(this.font, TITLE_EARN,     labelLeft, eY + textYOffset + LABEL_BUMP_EARN, 0xFFFFFF, false);

        // Player inventory header: base from the FIRST player slot Y
        int playerStartIdx = Math.max(0, this.menu.slots.size() - 36);
        int invBaseYTiles = (this.menu.slots.size() > playerStartIdx) ? T + safeY(playerStartIdx) : T + 96;

        // Lower ONLY the header a bit (tiles stay where ShopMenu put them)
        int dividerY = invBaseYTiles - 12 + INV_HEADER_SHIFT_DOWN;
        g.fill(L, dividerY, L + this.imageWidth, dividerY + 2, 0xFF000000);

        int titleY = invBaseYTiles - 22 + centerOffset + INV_HEADER_SHIFT_DOWN;
        g.drawString(this.font, TITLE_INV, L + CENTER_BASE_X, titleY, 0xFFFFFF, false);

        // draw slot frames behind every slot (vanilla look)
        for (Slot s : this.menu.slots) {
            int x = this.leftPos + s.x - 1;
            int y = this.topPos  + s.y - 1;
            g.blitSprite(SLOT_SPRITE, x, y, 18, 18);
        }
    }

    private int safeX(int idx) { return (idx >= 0 && idx < this.menu.slots.size()) ? this.menu.slots.get(idx).x : 140; }
    private int safeY(int idx) { return (idx >= 0 && idx < this.menu.slots.size()) ? this.menu.slots.get(idx).y : 26;  }
}

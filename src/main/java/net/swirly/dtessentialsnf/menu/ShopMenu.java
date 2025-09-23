package net.swirly.dtessentialsnf.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntityCreative;

public class ShopMenu extends AbstractContainerMenu {

    public final ShopBlockEntity shop;

    // expose computed Y positions for labels
    public final int uiCostY;
    public final int uiEarnY;

    // ----- Layout anchors (inventory stays put) -----
    private static final int TEMPLATE_X = 8;
    private static final int TEMPLATE_Y_BASE = 18;

    private static final int STOCK_X = 8;
    private static final int STOCK_Y_BASE = 40;
    private static final int STOCK_COLS = 4;        // 4 stock slots -> 4 columns

    // Cost row: exactly 2 slots, left-aligned with STOCK_X
    private static final int COST_COLS = 2;

    // Earnings grid (left-aligned)
    private static final int EARN_X = 8;
    private static final int EARN_COLS = 4;         // 4 earnings slots -> 4 columns

    // Player inventory stays where it was
    private static final int INV_X = 8;
    private static final int INV_Y_BASE = 148;
    private static final int HOTBAR_Y_OFFSET = 58;

    // ----- Spacing tweaks -----
    private static final int SHIFT_UP = 12;         // raise everything except player inventory
    private static final int GAP_BELOW_STOCK = 6;   // base gap between stock and cost
    private static final int COST_EXTRA_DOWN = 1;   // ↓ was 4; move COST up a little
    private static final int GAP_BELOW_COST = 8;   // ↓ was 16; move EARNINGS up more

    /* ---------------- Constructors ---------------- */

    public ShopMenu(MenuType<?> type, int id, Inventory inv, ShopBlockEntity be) {
        super(type, id);
        this.shop = be;

        Container template = listContainer(be.templateSlots());
        Container stock    = listContainer(be.stockSlots());     // size == 4
        Container cost     = listContainer(be.costSlots());      // size == 2
        Container earn     = listContainer(be.earningsSlots());  // size == 4

        // Template (1) — raised
        this.addSlot(new Slot(template, 0, TEMPLATE_X, TEMPLATE_Y_BASE - SHIFT_UP));

        // Stock (grid) — raised, 4 cols
        for (int i = 0; i < stock.getContainerSize(); i++) {
            int x = STOCK_X + (i % STOCK_COLS) * 18;
            int y = (STOCK_Y_BASE - SHIFT_UP) + (i / STOCK_COLS) * 18;
            this.addSlot(new Slot(stock, i, x, y));
        }

        // Dynamic Y for cost row — left-aligned, slightly lower than stock, still overall raised
        int stockRows = Math.max(1, Mth.ceil(stock.getContainerSize() / (float) STOCK_COLS));
        int costY = (STOCK_Y_BASE - SHIFT_UP) + stockRows * 18 + GAP_BELOW_STOCK + COST_EXTRA_DOWN;
        int costStartX = STOCK_X; // left-align with STOCK_X

        for (int i = 0; i < cost.getContainerSize(); i++) {
            int x = costStartX + (i % COST_COLS) * 18;
            int y = costY + (i / COST_COLS) * 18;
            this.addSlot(new Slot(cost, i, x, y));
        }

        // Dynamic Y for earnings — sits below cost, raised along with the rest
        int costRows = Math.max(1, Mth.ceil(cost.getContainerSize() / (float) COST_COLS)); // 1 for two slots
        int earnY = costY + costRows * 18 + GAP_BELOW_COST;

        for (int i = 0; i < earn.getContainerSize(); i++) {
            int x = EARN_X + (i % EARN_COLS) * 18;
            int y = earnY + (i / EARN_COLS) * 18;
            this.addSlot(new Slot(earn, i, x, y));
        }

        // publish Y's for the screen labels (they'll follow automatically)
        this.uiCostY = costY;
        this.uiEarnY = earnY;

        // Player inventory — unchanged (not raised)
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(inv, col + row * 9 + 9, INV_X + col * 18, INV_Y_BASE + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(inv, col, INV_X + col * 18, INV_Y_BASE + HOTBAR_Y_OFFSET));
        }
    }

    // Client buf ctors
    public ShopMenu(int id, Inventory inv, net.minecraft.network.RegistryFriendlyByteBuf buf) {
        this(net.swirly.dtessentialsnf.menu.ModMenus.SHOP_MENU.get(), id, inv, resolveFromBuf(inv, buf.readBlockPos()));
    }
    public ShopMenu(int id, Inventory inv, net.minecraft.network.FriendlyByteBuf buf) {
        this(net.swirly.dtessentialsnf.menu.ModMenus.SHOP_MENU.get(), id, inv, resolveFromBuf(inv, buf.readBlockPos()));
    }

    private static ShopBlockEntity resolveFromBuf(Inventory inv, BlockPos pos) {
        Level level = inv.player.level();
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ShopBlockEntity s) {
            return s;
        }
        if (be instanceof ShopBlockEntityCreative c) {
            return new CreativeAdapter(c);
        }
        return null;
    }

    /* ---------------- helpers ---------------- */

    private Container listContainer(NonNullList<ItemStack> list) {
        return new SimpleContainer(list.size()) {
            @Override public int getContainerSize() { return list.size(); }
            @Override public boolean isEmpty() { for (ItemStack s : list) if (!s.isEmpty()) return false; return true; }
            @Override public ItemStack getItem(int i) { return list.get(i); }
            @Override public ItemStack removeItem(int i, int count) {
                ItemStack s = list.get(i);
                ItemStack out = s.split(count);
                if (!out.isEmpty()) changed();
                return out;
            }
            @Override public ItemStack removeItemNoUpdate(int i) {
                ItemStack s = list.get(i);
                list.set(i, ItemStack.EMPTY);
                if (!s.isEmpty()) changed();
                return s;
            }
            @Override public void setItem(int i, ItemStack stack) {
                list.set(i, stack);
                changed();
            }
            @Override public void setChanged() { changed(); }
            private void changed() {
                if (shop != null && shop.getLevel() != null && !shop.getLevel().isClientSide) {
                    shop.setChangedAndSync();
                }
            }
            @Override public boolean stillValid(Player player) { return true; }
        };
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (shop != null && shop.getLevel() != null && !shop.getLevel().isClientSide) shop.setChangedAndSync();
    }

    @Override
    public boolean stillValid(Player player) {
        if (shop == null) return false;
        return player.distanceToSqr(shop.getBlockPos().getCenter()) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack ret = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            ret = stack.copy();

            int templateCount = 1;
            int stockCount    = shop != null ? shop.stockSlots().size()    : 0; // 4
            int costCount     = shop != null ? shop.costSlots().size()     : 0; // 2
            int earnCount     = shop != null ? shop.earningsSlots().size() : 0; // 4

            int beSlots   = templateCount + stockCount + costCount + earnCount;
            int tStart    = 0, tEnd = tStart + templateCount;
            int stockStart= tEnd, stockEnd = stockStart + stockCount;
            int costStart = stockEnd, costEnd = costStart + costCount;
            int earnStart = costEnd, earnEnd = earnStart + earnCount;

            int invStart  = beSlots, invEnd = invStart + 27;
            int hotStart  = invEnd, hotEnd  = hotStart + 9;

            if (index < beSlots) {
                if (!this.moveItemStackTo(stack, invStart, hotEnd, true)) return ItemStack.EMPTY;
            } else {
                if (!this.moveItemStackTo(stack, tStart, tEnd, false) &&
                        !this.moveItemStackTo(stack, stockStart, stockEnd, false) &&
                        !this.moveItemStackTo(stack, costStart, costEnd, false) &&
                        !this.moveItemStackTo(stack, earnStart, earnEnd, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
            if (stack.getCount() == ret.getCount()) return ItemStack.EMPTY;
            slot.onTake(player, stack);
        }
        return ret;
    }


    // Client-side adapter so the menu can operate with a creative shop BE over the network path
    private static final class CreativeAdapter extends ShopBlockEntity {
        private final ShopBlockEntityCreative base;
        private final NonNullList<ItemStack> emptyStock    = NonNullList.withSize(8, ItemStack.EMPTY);
        private final NonNullList<ItemStack> emptyEarnings = NonNullList.withSize(8, ItemStack.EMPTY);

        CreativeAdapter(ShopBlockEntityCreative base) {
            super(base.getBlockPos(), base.getBlockState());
            this.base = base;
        }

        @Override public boolean isOwner(Player p)               { return base.isOwner(p); }
        @Override public void setOwner(java.util.UUID id)        { base.setOwner(id); }
        @Override public NonNullList<ItemStack> templateSlots()  { return base.templateSlots(); }
        @Override public NonNullList<ItemStack> costSlots()      { return base.costSlots(); }
        @Override public NonNullList<ItemStack> stockSlots()     { return emptyStock; }
        @Override public NonNullList<ItemStack> earningsSlots()  { return emptyEarnings; }
        @Override public ItemStack getRenderTemplate()           { return base.getRenderTemplate(); }
        @Override public void setChangedAndSync()                { base.setChangedAndSync(); }
    }
}

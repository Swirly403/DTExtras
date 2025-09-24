package net.swirly.dtessentialsnf.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
import net.swirly.dtessentialsnf.menu.ModMenus;

/**
 * Shop menu that works for both normal and creative shops.
 * - Server: construct with a ShopBlockEntity directly.
 * - Client: construct from a buf, resolve BE (with safe adapters).
 */
public class ShopMenu extends AbstractContainerMenu {

    /* ---------------- layout constants ---------------- */

    private static final int TEMPLATE_X = 8;
    private static final int TEMPLATE_Y_BASE = 17;

    private static final int STOCK_X = 8;
    private static final int STOCK_Y_BASE = 35;
    private static final int STOCK_COLS = 4;

    private static final int COST_X = 8;
    private static final int COST_Y_BASE = 89;

    private static final int EARNINGS_X = 8;
    private static final int EARNINGS_Y_BASE = 125;

    private static final int INV_X = 8;
    private static final int INV_Y_BASE = 157;
    private static final int HOTBAR_Y_OFFSET = 58;

    // spacing
    private static final int SHIFT_UP = 12;
    private static final int GAP_BELOW_STOCK = 6;
    private static final int COST_EXTRA_DOWN = 1;
    private static final int GAP_BELOW_COST = 16; // earnings row back down

    /* ---------------- state ---------------- */

    private final ShopBlockEntity shop;

    /* ---------------- constructors ---------------- */

    /** Server-side constructor: pass the BE directly. */
    public ShopMenu(int id, Inventory inv, ShopBlockEntity be) {
        this(ModMenus.SHOP_MENU.get(), id, inv, be);
    }

    /** Internal root constructor. */
    public ShopMenu(MenuType<?> type, int id, Inventory inv, ShopBlockEntity be) {
        super(type, id);
        this.shop = be;

        Container template = listContainer(be.templateSlots());
        Container stock    = listContainer(be.stockSlots());
        Container cost     = listContainer(be.costSlots());
        Container earn     = listContainer(be.earningsSlots());

        // Template (1) — raised
        this.addSlot(new Slot(template, 0, TEMPLATE_X, TEMPLATE_Y_BASE - SHIFT_UP));

        // Stock (grid) — raised, 4 cols
        for (int i = 0; i < stock.getContainerSize(); i++) {
            int x = STOCK_X + (i % STOCK_COLS) * 18;
            int y = (STOCK_Y_BASE - SHIFT_UP) + (i / STOCK_COLS) * 18;
            this.addSlot(new Slot(stock, i, x, y));
        }

        // Dynamic Y for cost row
        int stockRows = Math.max(1, Mth.ceil(stock.getContainerSize() / (float) STOCK_COLS));
        int costY = (STOCK_Y_BASE - SHIFT_UP) + stockRows * 18 + GAP_BELOW_STOCK + COST_EXTRA_DOWN;

        // Cost (2) — left-aligned
        for (int i = 0; i < cost.getContainerSize(); i++) {
            int x = COST_X + i * 18;
            this.addSlot(new Slot(cost, i, x, costY));
        }

        // Earnings (4) — raised, 4 cols
        int earnY = costY + GAP_BELOW_COST;
        for (int i = 0; i < earn.getContainerSize(); i++) {
            int x = EARNINGS_X + (i % STOCK_COLS) * 18;
            int y = earnY + (i / STOCK_COLS) * 18;
            this.addSlot(new Slot(earn, i, x, y));
        }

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

    /** Client buf ctor (RegistryFriendlyByteBuf) */
    public ShopMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(ModMenus.SHOP_MENU.get(), id, inv, resolveFromBuf(inv, buf.readBlockPos()));
    }
    /** Client buf ctor (FriendlyByteBuf) */
    public ShopMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(ModMenus.SHOP_MENU.get(), id, inv, resolveFromBuf(inv, buf.readBlockPos()));
    }

    /** Client-side resolver that tolerates creative shops and missing BEs on dedicated servers. */
    private static ShopBlockEntity resolveFromBuf(Inventory inv, BlockPos pos) {
        Level level = inv.player.level();
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ShopBlockEntity s) {
            return s;
        }
        if (be instanceof ShopBlockEntityCreative c) {
            return new CreativeAdapter(c);
        }
        // Dedicated-server race: client may not have the BE yet; open with a harmless placeholder.
        return new NullAdapter(level, pos);
    }

    /* ---------------- container wrappers ---------------- */

    /**
     * Wrap a NonNullList as a Container that edits the actual backing list
     * (vanilla removes use removeItem/removeItemNoUpdate).
     */
    private Container listContainer(NonNullList<ItemStack> list) {
        return new Container() {
            @Override public int getContainerSize() { return list.size(); }

            @Override public boolean isEmpty() {
                for (ItemStack s : list) if (!s.isEmpty()) return false;
                return true;
            }

            @Override public ItemStack getItem(int i) {
                return (i >= 0 && i < list.size()) ? list.get(i) : ItemStack.EMPTY;
            }

            @Override public ItemStack removeItem(int i, int count) {
                if (i < 0 || i >= list.size() || count <= 0) return ItemStack.EMPTY;
                ItemStack cur = list.get(i);
                ItemStack split = cur.split(count);
                if (!split.isEmpty()) setChanged();
                return split;
            }

            @Override public ItemStack removeItemNoUpdate(int i) {
                if (i < 0 || i >= list.size()) return ItemStack.EMPTY;
                ItemStack cur = list.get(i);
                list.set(i, ItemStack.EMPTY);
                return cur;
            }

            @Override public void setItem(int i, ItemStack stack) {
                if (i >= 0 && i < list.size()) list.set(i, stack);
                setChanged();
            }

            @Override public void setChanged() {
                if (shop != null && shop.getLevel() != null && !shop.getLevel().isClientSide) {
                    shop.setChangedAndSync();
                }
            }

            @Override public boolean stillValid(Player p) { return true; }

            @Override public void clearContent() {
                for (int i = 0; i < list.size(); i++) list.set(i, ItemStack.EMPTY);
                setChanged();
            }

            @Override public boolean canPlaceItem(int i, ItemStack stack) { return true; }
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
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    /* =======================================================================
       Client-side adapters to make menu robust for creative shops and MP races
       ======================================================================= */

    /** Client-side adapter allowing ShopMenu to operate against a creative shop BE. */
    private static final class CreativeAdapter extends ShopBlockEntity {
        private final ShopBlockEntityCreative base;
        private final NonNullList<ItemStack> emptyStock    = NonNullList.withSize(8, ItemStack.EMPTY);
        private final NonNullList<ItemStack> emptyEarnings = NonNullList.withSize(8, ItemStack.EMPTY);

        CreativeAdapter(ShopBlockEntityCreative base) {
            super(base.getBlockPos(), base.getBlockState()); // client adapter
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

    /** Placeholder when the client hasn't received the BE yet (prevents NPE in MP). */
    private static final class NullAdapter extends ShopBlockEntity {
        private final NonNullList<ItemStack> empty1 = NonNullList.withSize(1, ItemStack.EMPTY);
        private final NonNullList<ItemStack> empty2 = NonNullList.withSize(2, ItemStack.EMPTY);
        private final NonNullList<ItemStack> empty4 = NonNullList.withSize(4, ItemStack.EMPTY);

        NullAdapter(Level level, BlockPos pos) {
            super(pos, level.getBlockState(pos));
        }

        @Override public boolean isOwner(Player p)              { return true; }
        @Override public void setOwner(java.util.UUID id)       { }
        @Override public NonNullList<ItemStack> templateSlots() { return empty1; }
        @Override public NonNullList<ItemStack> costSlots()     { return empty2; }
        @Override public NonNullList<ItemStack> stockSlots()    { return empty4; }
        @Override public NonNullList<ItemStack> earningsSlots() { return empty4; }
        @Override public ItemStack getRenderTemplate()          { return ItemStack.EMPTY; }
        @Override public void setChangedAndSync()               { }
    }
}

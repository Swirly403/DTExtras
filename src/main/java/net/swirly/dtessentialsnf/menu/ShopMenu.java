package net.swirly.dtessentialsnf.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;

public class ShopMenu extends AbstractContainerMenu {

    public final ShopBlockEntity shop;

    // layout (adjust to your GUI texture as needed)
    private static final int TEMPLATE_X = 8;
    private static final int TEMPLATE_Y = 18;

    private static final int STOCK_X = 8;
    private static final int STOCK_Y = 40;
    private static final int STOCK_COLS = 5;

    private static final int COST_X = 8;
    private static final int COST_Y = 76;
    private static final int COST_COLS = 4;

    private static final int EARN_X = 8;
    private static final int EARN_Y = 112;
    private static final int EARN_COLS = 4;

    private static final int INV_X = 8;
    private static final int INV_Y = 148;
    private static final int HOTBAR_Y = INV_Y + 58;

    /** SERVER/SHARED constructor (call this on server with the actual BE). */
    public ShopMenu(MenuType<?> type, int id, Inventory inv, ShopBlockEntity be) {
        super(type, id);
        this.shop = be;

        // Wrap each NonNullList with a SimpleContainer that syncs the BE on any change.
        Container template = listContainer(be.templateSlots());
        Container stock    = listContainer(be.stockSlots());
        Container cost     = listContainer(be.costSlots());
        Container earn     = listContainer(be.earningsSlots());

        // Template (1)
        this.addSlot(new Slot(template, 0, TEMPLATE_X, TEMPLATE_Y));

        // Stock (5)
        for (int i = 0; i < stock.getContainerSize(); i++) {
            int x = STOCK_X + (i % STOCK_COLS) * 18;
            int y = STOCK_Y;
            this.addSlot(new Slot(stock, i, x, y));
        }

        // Cost (4)
        for (int i = 0; i < cost.getContainerSize(); i++) {
            int x = COST_X + (i % COST_COLS) * 18;
            int y = COST_Y;
            this.addSlot(new Slot(cost, i, x, y));
        }

        // Earnings (4)
        for (int i = 0; i < earn.getContainerSize(); i++) {
            int x = EARN_X + (i % EARN_COLS) * 18;
            int y = EARN_Y;
            this.addSlot(new Slot(earn, i, x, y));
        }

        // Player inventory (3 rows)
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(inv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        // Hotbar
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(inv, col, INV_X + col * 18, HOTBAR_Y));
        }

        // Initial sync so client BE renderer gets data ASAP
        if (shop != null && shop.getLevel() != null && !shop.getLevel().isClientSide) {
            shop.setChangedAndSync();
        }
    }

    /**
     * CLIENT constructor (used by IMenuTypeExtension factory).
     * Forge/NeoForge auto-writes the BlockPos of the BE into the buf for BE menus.
     */
    public ShopMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(net.swirly.dtessentialsnf.menu.ModMenus.SHOP_MENU.get(), id, inv, resolveClientBE(inv, buf.readBlockPos()));
    }

    private static ShopBlockEntity resolveClientBE(Inventory inv, BlockPos pos) {
        var lvl = inv.player.level();
        var be = lvl.getBlockEntity(pos);
        return (be instanceof ShopBlockEntity s) ? s : null;
    }

    /** Wrap a NonNullList so any change triggers BE sync to clients. */
    private Container listContainer(NonNullList<ItemStack> list) {
        return new SimpleContainer(list.size()) {
            @Override public int getContainerSize() { return list.size(); }
            @Override public ItemStack getItem(int index) { return list.get(index); }
            @Override public void setItem(int index, ItemStack stack) { list.set(index, stack); setChanged(); }
            @Override public ItemStack removeItem(int index, int count) {
                ItemStack cur = list.get(index);
                if (cur.isEmpty()) return ItemStack.EMPTY;
                ItemStack split = cur.split(count);
                setChanged();
                return split;
            }
            @Override public ItemStack removeItemNoUpdate(int index) {
                ItemStack cur = list.get(index);
                list.set(index, ItemStack.EMPTY);
                return cur;
            }
            @Override public void setChanged() {
                super.setChanged();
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
        if (shop != null && shop.getLevel() != null && !shop.getLevel().isClientSide) {
            shop.setChangedAndSync();
        }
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

            int beSlots = 1 + 5 + 4 + 4; // template + stock + cost + earnings = 14
            int invStart = beSlots;
            int invEnd = invStart + 27;
            int hotStart = invEnd;
            int hotEnd = hotStart + 9;

            if (index < beSlots) {
                if (!this.moveItemStackTo(stack, invStart, hotEnd, true)) return ItemStack.EMPTY;
            } else {
                if (!this.moveItemStackTo(stack, 1, 1 + 5, false) &&
                        !this.moveItemStackTo(stack, 1 + 5, 1 + 5 + 4, false) &&
                        !this.moveItemStackTo(stack, 1 + 5 + 4, beSlots, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();

            if (stack.getCount() == ret.getCount()) return ItemStack.EMPTY;
            slot.onTake(player, stack);
        }
        return ret;
    }
}

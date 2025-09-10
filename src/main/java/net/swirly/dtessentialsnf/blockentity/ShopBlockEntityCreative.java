package net.swirly.dtessentialsnf.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.swirly.dtessentialsnf.item.ModItems;
import net.swirly.dtessentialsnf.menu.ModMenus;
import net.swirly.dtessentialsnf.menu.ShopMenu;

public class ShopBlockEntityCreative extends ShopBlockEntity implements MenuProvider {

    public ShopBlockEntityCreative(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.dtessentialsnf.shop_creative");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ShopMenu(ModMenus.SHOP_MENU.get(), id, inv, this);
    }

    /** No-stock purchase: pays cost, deposits earnings, gives template copy. */
    public boolean tryBuyCreative(ServerPlayer buyer, ItemStack paying, boolean fromPurse) {
        ItemStack template = first(templateSlots());
        if (template == null || template.isEmpty()) {
            buyer.displayClientMessage(Component.literal("This shop has no template set."), true);
            return false;
        }

        long price = computeCostUnits(costSlots());
        if (price <= 0) {
            buyer.displayClientMessage(Component.literal("This shop has no cost set."), true);
            return false;
        }

        // 1) Deduct payment
        if (fromPurse) {
            long have = CoinPurseItem.getUnits(paying);            // assumes your purse exposes these
            if (have < price) {
                buyer.displayClientMessage(Component.literal("Not enough coins in your purse."), true);
                return false;
            }
            CoinPurseItem.setUnits(paying, have - price);
            depositEarnings(price);
        } else {
            long payUnits = unitsOf(paying);
            if (payUnits < price) {
                buyer.displayClientMessage(Component.literal("Not enough coins in hand."), true);
                return false;
            }
            long change = payUnits - price;

            // consume from the paying stack
            int needCount = (int)Math.min(paying.getCount(), Long.MAX_VALUE);
            // paying stack is a single denom; reduce count to match price or consume all then give change
            // Simplify: consume entire hand, then give (payUnits - price) back as change
            paying.shrink(paying.getCount());

            depositEarnings(price);
            if (change > 0) giveCoins(buyer, change);
        }

        // 2) Give template item (count from template defines amount per sale)
        ItemStack out = template.copy();
        if (out.getCount() <= 0) out.setCount(1);
        if (!buyer.addItem(out)) {
            buyer.drop(out, false);
        }

        setChangedAndSync();
        return true;
    }

    /* ---------------- helpers ---------------- */

    private static ItemStack first(NonNullList<ItemStack> list) {
        return (list != null && !list.isEmpty()) ? list.get(0) : ItemStack.EMPTY;
    }

    // Copper=1, Silver=9, Gold=81, Platinum=729
    private static long unitsOf(ItemStack s) {
        if (s == null || s.isEmpty()) return 0;
        var it = s.getItem();
        if (it == ModItems.COPPERCOIN.get())   return 1L   * s.getCount();
        if (it == ModItems.SILVERCOIN.get())   return 9L   * s.getCount();
        if (it == ModItems.GOLDCOIN.get())     return 81L  * s.getCount();
        if (it == ModItems.PLATINUMCOIN.get()) return 729L * s.getCount();
        return 0;
    }

    private static long computeCostUnits(NonNullList<ItemStack> cost) {
        long total = 0;
        if (cost == null) return 0;
        for (ItemStack s : cost) total += unitsOf(s);
        return total;
    }

    /** Deposit paid units to earnings slots, merging stacks; overflow drops. */
    private void depositEarnings(long units) {
        // split into denoms (P,G,S,C) and insert into 4 earnings slots
        long p = units / 729; units %= 729;
        long g = units / 81;  units %= 81;
        long s = units / 9;   long c = units % 9;

        tryInsert(ModItems.PLATINUMCOIN.get().getDefaultInstance(), p);
        tryInsert(ModItems.GOLDCOIN.get().getDefaultInstance(), g);
        tryInsert(ModItems.SILVERCOIN.get().getDefaultInstance(), s);
        tryInsert(ModItems.COPPERCOIN.get().getDefaultInstance(), c);
    }

    /** Try to insert N of `proto` into earnings; merge, then drop overflow. */
    private void tryInsert(ItemStack proto, long count) {
        if (count <= 0) return;
        var earn = earningsSlots();
        int toPlace = (int)Math.min(count, Integer.MAX_VALUE);
        for (int i = 0; i < earn.size() && toPlace > 0; i++) {
            ItemStack cur = earn.get(i);
            if (cur.isEmpty()) {
                int put = Math.min(toPlace, proto.getMaxStackSize());
                ItemStack nw = proto.copy(); nw.setCount(put);
                earn.set(i, nw);
                toPlace -= put;
            } else if (ItemStack.isSameItemSameComponents(cur, proto) && cur.getCount() < cur.getMaxStackSize()) {
                int room = cur.getMaxStackSize() - cur.getCount();
                int put = Math.min(room, toPlace);
                cur.grow(put);
                toPlace -= put;
            }
        }
        if (toPlace > 0 && this.level != null) {
            // drop overflow at block position
            ItemStack drop = proto.copy(); drop.setCount(toPlace);
            this.level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(this.level,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.7, worldPosition.getZ() + 0.5, drop));
        }
    }

    /** Give exact coin change to player. */
    private void giveCoins(ServerPlayer player, long units) {
        long p = units / 729; units %= 729;
        long g = units / 81;  units %= 81;
        long s = units / 9;   long c = units % 9;
        give(player, ModItems.PLATINUMCOIN.get().getDefaultInstance(), p);
        give(player, ModItems.GOLDCOIN.get().getDefaultInstance(), g);
        give(player, ModItems.SILVERCOIN.get().getDefaultInstance(), s);
        give(player, ModItems.COPPERCOIN.get().getDefaultInstance(), c);
    }

    private void give(ServerPlayer p, ItemStack proto, long count) {
        int left = (int)Math.min(count, Integer.MAX_VALUE);
        while (left > 0) {
            int put = Math.min(left, proto.getMaxStackSize());
            ItemStack st = proto.copy(); st.setCount(put);
            if (!p.addItem(st)) p.drop(st, false);
            left -= put;
        }
    }
}


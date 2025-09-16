package net.swirly.dtessentialsnf.blockentity;

import java.util.Map;
import java.util.HashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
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
    public BlockEntityType<?> getType() {
        return ModBlockEntities.SHOP_CREATIVE.get();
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

        long remaining = price;

        if (fromPurse && paying != null && paying.getItem() instanceof CoinPurseItem) {
            long have = CoinPurseItem.getUnits(paying);
            long use  = Math.min(have, remaining);
            if (use > 0) CoinPurseItem.setUnits(paying, have - use);
            remaining -= use;
        } else if (paying != null && !paying.isEmpty()) {
            long units = CoinPurseItem.unitsFor(paying);
            if (units > 0) {
                long use = Math.min(units, remaining);
                long per = CoinPurseItem.unitsFor(paying.getItem().getDefaultInstance());
                if (per <= 0) per = 1;
                int toConsume = (int)Math.ceil((double)use / (double)per);
                paying.shrink(toConsume);
                remaining -= use;
            }
        }

        if (remaining > 0) {
            buyer.displayClientMessage(Component.literal("You don't have enough coins."), true);
            return false;
        }

        // deposit earnings and give copy of template
        depositEarnings(price);
        ItemStack out = template.copy();
        if (!buyer.addItem(out)) buyer.drop(out, false);
        return true;
    }

    /* ---------------- helpers ---------------- */

    private static ItemStack first(NonNullList<ItemStack> list) {
        return (list != null && !list.isEmpty()) ? list.get(0) : ItemStack.EMPTY;
    }

    private void depositEarnings(long units) {
        long left = units;
        var earn = earningsSlots();
        for (int i = 0; i < earn.size() && left > 0; i++) {
            ItemStack s = earn.get(i);
            if (s.isEmpty()) {
                ItemStack put = CoinPurseItem.largestStackFor(left, 64);
                if (!put.isEmpty()) {
                    earn.set(i, put);
                    left -= CoinPurseItem.unitsFor(put);
                }
            } else if (CoinPurseItem.isCoin(s) && s.getCount() < s.getMaxStackSize()) {
                int want = s.getMaxStackSize() - s.getCount();
                ItemStack add = CoinPurseItem.largestStackFor(left, want);
                if (!add.isEmpty() && add.getItem() == s.getItem()) {
                    s.grow(add.getCount());
                    left -= CoinPurseItem.unitsFor(add);
                }
            }
        }
    }

    private static long unitsOf(ItemStack s) {
        if (s == null || s.isEmpty()) return 0;
        var it = s.getItem();
        if (it == ModItems.COPPERCOIN.get())   return 1L   * s.getCount();
        if (it == ModItems.SILVERCOIN.get())   return 9L   * s.getCount();
        if (it == ModItems.GOLDCOIN.get())     return 81L  * s.getCount();
        if (it == ModItems.PLATINUMCOIN.get()) return 729L * s.getCount();
        return 0L;
    }

    private long computeCostUnits(NonNullList<ItemStack> cost) {
        if (cost == null) return 0L;
        long total = 0L;
        for (ItemStack s : cost) total += unitsOf(s);
        return total;
    }

    /** true if template is a coin stack and cost has any non-coin item */
    public boolean isSellingMode() {
        ItemStack tmpl = first(templateSlots());
        if (tmpl == null || tmpl.isEmpty() || !CoinPurseItem.isCoin(tmpl)) return false;
        for (ItemStack s : costSlots()) {
            if (s != null && !s.isEmpty() && !CoinPurseItem.isCoin(s)) return true;
        }
        return false;
    }

    private static Map<net.minecraft.world.item.Item, Integer> aggregateNonCoin(java.util.List<ItemStack> list) {
        Map<net.minecraft.world.item.Item, Integer> need = new HashMap<>();
        if (list == null) return need;
        for (ItemStack s : list) {
            if (s == null || s.isEmpty() || CoinPurseItem.isCoin(s)) continue;
            need.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        return need;
    }

    /** Try sell: remove required items from player and pay coins to purse/inventory. */
    public boolean trySellCreative(ServerPlayer seller) {
        if (!isSellingMode()) return false;
        Map<net.minecraft.world.item.Item, Integer> need = aggregateNonCoin(costSlots());
        if (need.isEmpty()) {
            seller.displayClientMessage(Component.literal("This shop has no item costs set."), true);
            return false;
        }

        // check & remove items
        var inv = seller.getInventory();
        Map<net.minecraft.world.item.Item, Integer> left = new HashMap<>(need);
        // main inventory
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack st = inv.items.get(i);
            if (st == null || st.isEmpty()) continue;
            var it = st.getItem();
            Integer want = left.get(it);
            if (want == null || want <= 0) continue;
            int take = Math.min(st.getCount(), want);
            if (take > 0) { st.shrink(take); left.put(it, want - take); }
        }
        // offhand
        for (int i = 0; i < inv.offhand.size(); i++) {
            ItemStack st = inv.offhand.get(i);
            if (st == null || st.isEmpty()) continue;
            var it = st.getItem();
            Integer want = left.get(it);
            if (want == null || want <= 0) continue;
            int take = Math.min(st.getCount(), want);
            if (take > 0) { st.shrink(take); left.put(it, want - take); }
        }

        // verify satisfied
        for (var e : need.entrySet()) {
            int remain = left.getOrDefault(e.getKey(), 0);
            if (remain > 0) {
                seller.displayClientMessage(Component.literal("You don't have the required items."), true);
                return false;
            }
        }

        // payout
        long pay = unitsOf(first(templateSlots()));
        if (pay <= 0) {
            seller.displayClientMessage(Component.literal("This shop's payout is not set."), true);
            return false;
        }
        // deposit to purse if any in inventory; otherwise give stacks
        ItemStack purse = ItemStack.EMPTY;
        for (ItemStack s : inv.items) if (!s.isEmpty() && s.getItem() instanceof CoinPurseItem) { purse = s; break; }
        if (purse.isEmpty()) for (ItemStack s : inv.offhand) if (!s.isEmpty() && s.getItem() instanceof CoinPurseItem) { purse = s; break; }
        if (!purse.isEmpty()) {
            CoinPurseItem.addUnits(purse, pay);
        } else {
            long remaining = pay;
            while (remaining > 0) {
                ItemStack stack = CoinPurseItem.largestStackFor(remaining, 64);
                if (stack.isEmpty()) break;
                seller.getInventory().placeItemBackInInventory(stack);
                remaining -= CoinPurseItem.unitsFor(stack);
            }
        }
        return true;
    }
}

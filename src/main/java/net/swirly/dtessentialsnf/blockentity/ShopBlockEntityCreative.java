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

        // Purse-only if the price is coin-denominated
        if (!fromPurse && priceIsCoinsOnly()) {
            buyer.displayClientMessage(Component.literal("This shop only accepts coin purses."), true);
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
        setChangedAndSync();
        return true;
    }

    /** Creative selling: template is coin, costs contain non-coin items; pays from earnings or free mint. */
    public boolean trySellCreative(ServerPlayer seller) {
        if (!isSellingMode()) return false;

        Map<net.minecraft.world.item.Item, Integer> need = aggregateNonCoin(stockSlots());
        if (need.isEmpty()) return false;

        // remove one needed item from the player's inventory
        var inv = seller.getInventory();
        int slot = -1;
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (!s.isEmpty() && need.getOrDefault(s.getItem(), 0) > 0) {
                slot = i;
                break;
            }
        }
        if (slot < 0) return false;

        ItemStack taken = inv.items.get(slot);
        if (taken.isEmpty()) return false;
        taken.shrink(1);
        if (taken.getCount() <= 0) inv.items.set(slot, ItemStack.EMPTY);

        // pay out coins equal to template units (or 1 if weird)
        ItemStack tmpl = first(templateSlots());
        long pay = Math.max(1L, unitsOf(tmpl));
        if (pay <= 0) pay = 1;

        // put coins into purse if present else into inventory as stacks
        ItemStack purse = findPurse(seller);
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

    /* ---------------- pricing & mode ---------------- */

    private static long unitsOf(ItemStack s) {
        if (s == null || s.isEmpty()) return 0;
        var it = s.getItem();
        if (it == ModItems.COPPERCOIN.get())   return 1L   * s.getCount();
        if (it == ModItems.SILVERCOIN.get())   return 9L   * s.getCount();
        if (it == ModItems.GOLDCOIN.get())     return 81L  * s.getCount();
        if (it == ModItems.PLATINUMCOIN.get()) return 729L * s.getCount();
        return 0L;
    }

    private static long computeCostUnits(NonNullList<ItemStack> list) {
        long total = 0L;
        if (list == null) return 0L;
        for (ItemStack s : list) total += unitsOf(s);
        return total;
    }

    /** True if all cost slots are coins and total > 0 (i.e., price is coin-denominated). */
    private boolean priceIsCoinsOnly() {
        boolean any = false;
        long units = 0L;
        for (ItemStack s : costSlots()) {
            if (s != null && !s.isEmpty()) {
                any = true;
                if (!CoinPurseItem.isCoin(s)) return false;
                units += CoinPurseItem.unitsFor(s);
            }
        }
        return any && units > 0;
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
            } else if (s.getCount() < s.getMaxStackSize()) {
                int room = s.getMaxStackSize() - s.getCount();
                ItemStack add = CoinPurseItem.largestStackFor(left, room);
                if (!add.isEmpty() && add.getItem() == s.getItem()) {
                    s.grow(add.getCount());
                    left -= CoinPurseItem.unitsFor(add);
                }
            }
        }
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

    private static ItemStack findPurse(Player p) {
        if (p == null) return ItemStack.EMPTY;
        var inv = p.getInventory();
        if (inv == null) return ItemStack.EMPTY;
        for (ItemStack s : inv.items) if (s != null && !s.isEmpty() && s.getItem() instanceof CoinPurseItem) return s;
        for (ItemStack s : inv.offhand) if (s != null && !s.isEmpty() && s.getItem() instanceof CoinPurseItem) return s;
        ItemStack main = p.getMainHandItem();
        if (main != null && !main.isEmpty() && main.getItem() instanceof CoinPurseItem) return main;
        ItemStack off  = p.getOffhandItem();
        if (off != null && !off.isEmpty() && off.getItem() instanceof CoinPurseItem) return off;
        return ItemStack.EMPTY;
    }
}

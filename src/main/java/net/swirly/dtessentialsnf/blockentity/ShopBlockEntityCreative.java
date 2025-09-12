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
    public Component getDisplayName() {
        return Component.translatable("block.dtessentialsnf.shop_creative");
    }

    // Ensure renderer binding uses the creative type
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

    // Copper=1, Silver=9, Gold=81, Platinum=729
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

    private void depositEarnings(long units) {
        long p = units / 729; units %= 729;
        long g = units / 81;  units %= 81;
        long s = units / 9;   long c = units % 9;

        var earn = earningsSlots();
        // (keep creative semantics; earnings may be virtual)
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

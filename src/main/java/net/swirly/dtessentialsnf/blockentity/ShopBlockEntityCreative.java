package net.swirly.dtessentialsnf.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Collections;

public class ShopBlockEntityCreative extends ShopBlockEntity {
    /** World creative BE must use the CREATIVE type. */
    public ShopBlockEntityCreative(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHOP_CREATIVE.get(), pos, state);
    }

    @Override
    public boolean isOwner(Player p) {
        return super.isOwner(p);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player player) {
        // Server path: ShopMenu has a BE-based constructor.
        return new net.swirly.dtessentialsnf.menu.ShopMenu(id, inv, this);
    }

    // Creative shops ignore stock/earnings visually (client layout convenience)
    @Override public NonNullList<ItemStack> stockSlots()    { return NonNullList.withSize(8, ItemStack.EMPTY); }
    @Override public NonNullList<ItemStack> earningsSlots() { return NonNullList.withSize(8, ItemStack.EMPTY); }

    /** Infinite stock: always synthesize the sale item from the template. */
    @Override
    protected ItemStack takeFromStockForSale() {
        ItemStack tmpl = getRenderTemplate();
        if (tmpl == null || tmpl.isEmpty()) return ItemStack.EMPTY;
        int perSale = Math.max(1, tmpl.getCount());
        ItemStack out = tmpl.copy();
        out.setCount(perSale);
        return out;
    }

    /** Infinite coins available for payouts (selling-to-shop flows). */
    @Override
    protected long totalCoinUnitsInBank() {
        // Any sufficiently large number; avoids "no coins to pay out" for creative shops.
        return Long.MAX_VALUE / 4;
    }

    /** Creative shop does not actually deduct coins from anywhere when paying out. */
    @Override
    protected List<ItemStack> removeCoinUnitsFromBank(long units) {
        return Collections.emptyList();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.dtessentialsnf.shop.creative");
    }
}

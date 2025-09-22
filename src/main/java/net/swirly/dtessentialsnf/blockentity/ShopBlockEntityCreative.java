package net.swirly.dtessentialsnf.blockentity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.swirly.dtessentialsnf.item.ModItems;
import net.swirly.dtessentialsnf.menu.ModMenus;
import net.swirly.dtessentialsnf.menu.ShopMenu;
import net.swirly.dtessentialsnf.blockentity.ModBlockEntities;

public class ShopBlockEntityCreative extends BlockEntity implements MenuProvider {
    private static final String NBT_OWNER    = "Owner";
    private static final String NBT_TEMPLATE = "Template";
    private static final String NBT_COST     = "Cost";

    private final NonNullList<ItemStack> template = NonNullList.withSize(1, ItemStack.EMPTY);
    private final NonNullList<ItemStack> cost     = NonNullList.withSize(2, ItemStack.EMPTY);

    private UUID owner;

    public ShopBlockEntityCreative(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHOP_CREATIVE.get(), pos, state);
    }

    // ---------- UI ----------
    @Override
    public Component getDisplayName() {
        return Component.translatable("block." + DTEssentials.MODID + ".shop_creative");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        // ADAPTER: wrap this creative BE so ShopMenu (which expects ShopBlockEntity) is happy
        return new ShopMenu(ModMenus.SHOP_MENU.get(), id, inv, new ShopProxy(this));
    }

    // ---------- ownership ----------
    public void setOwner(UUID id) { this.owner = id; setChangedAndSync(); }
    public boolean isOwner(Player p) { return owner != null && p != null && owner.equals(p.getUUID()); }
    public UUID getOwner() { return owner; }

    // ---------- slots ----------
    public NonNullList<ItemStack> templateSlots() { return template; }
    public NonNullList<ItemStack> costSlots()     { return cost; }

    /** Renderer helper. */
    public ItemStack getRenderTemplate() {
        return (!template.isEmpty() && template.get(0) != null) ? template.get(0) : ItemStack.EMPTY;
    }

    public void setChangedAndSync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
    }

    // ---------- networking ----------
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider provider) { return saveWithoutMetadata(provider); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider provider) {
        if (pkt.getTag() != null) loadAdditional(pkt.getTag(), provider);
    }

    // ---------- pricing helpers ----------
    private static long unitsOf(ItemStack s) {
        if (s == null || s.isEmpty()) return 0;
        Item it = s.getItem();
        if (it == ModItems.COPPERCOIN.get())   return 1L   * s.getCount();
        if (it == ModItems.SILVERCOIN.get())   return 9L   * s.getCount();
        if (it == ModItems.GOLDCOIN.get())     return 81L  * s.getCount();
        if (it == ModItems.PLATINUMCOIN.get()) return 729L * s.getCount();
        return 0L;
    }
    private long computePriceUnits() { long t=0; for (ItemStack s: cost) t+=unitsOf(s); return t; }

    private boolean priceIsCoinsOnly() {
        boolean any=false;
        for (ItemStack c : cost) {
            if (c != null && !c.isEmpty()) {
                any = true;
                if (!CoinPurseItem.isCoin(c)) return false;
            }
        }
        return any && computePriceUnits() > 0;
    }

    /** Selling mode: template is a coin AND at least one cost slot is a non-coin item. */
    public boolean isSellingMode() {
        ItemStack tmpl = template.get(0);
        if (tmpl == null || tmpl.isEmpty() || !CoinPurseItem.isCoin(tmpl)) return false;
        for (ItemStack c : cost) {
            if (c != null && !c.isEmpty() && !CoinPurseItem.isCoin(c)) return true;
        }
        return false;
    }

    private boolean hasAnyNonCoinCost() {
        for (ItemStack c : cost) if (c != null && !c.isEmpty() && !CoinPurseItem.isCoin(c)) return true;
        return false;
    }

    // ---------- BUY (infinite stock) ----------
    /** Pay with purse/coins or items based on cost, then give a copy of template. */
    public boolean tryBuyCreative(ServerPlayer buyer, ItemStack held, boolean isPurse) {
        ItemStack tmpl = template.isEmpty() ? ItemStack.EMPTY : template.get(0);
        if (tmpl.isEmpty()) {
            buyer.displayClientMessage(Component.literal("No sale item set."), true);
            return false;
        }

        long coinPrice = computePriceUnits();
        boolean nonCoinCost = hasAnyNonCoinCost();

        // COINS-ONLY price
        if (coinPrice > 0 && !nonCoinCost) {
            if (!isPurse && priceIsCoinsOnly()) {
                buyer.displayClientMessage(Component.literal("This shop only accepts coin purses."), true);
                return false;
            }
            long available = 0L;
            if (isPurse) {
                available = CoinPurseItem.getUnits(held);
            } else if (CoinPurseItem.isCoin(held)) {
                available = CoinPurseItem.unitsFor(held);
            } else {
                return false;
            }
            if (available < coinPrice) {
                buyer.displayClientMessage(Component.literal("You don't have enough coins."), true);
                return false;
            }

            // deduct
            if (isPurse) {
                long have = CoinPurseItem.getUnits(held);
                long use  = Math.min(have, coinPrice);
                if (use > 0) CoinPurseItem.setUnits(held, have - use);
            } else {
                long per = CoinPurseItem.unitsFor(held.getItem().getDefaultInstance());
                if (per <= 0) per = 1;
                int toConsume = (int)Math.ceil((double)coinPrice / (double)per);
                held.shrink(toConsume);
            }

            // give item (copy of template, respecting its count)
            buyer.getInventory().placeItemBackInInventory(tmpl.copy());
            setChangedAndSync();
            return true;
        }

        // ITEM-BARTER price
        if (!nonCoinCost) {
            buyer.displayClientMessage(Component.literal("No price set."), true);
            return false;
        }

        Map<Item,Integer> needed = new HashMap<>();
        for (ItemStack c : cost) {
            if (c != null && !c.isEmpty() && !CoinPurseItem.isCoin(c)) {
                needed.merge(c.getItem(), c.getCount(), Integer::sum);
            }
        }

        Inventory inv = buyer.getInventory();
        // availability check
        for (Map.Entry<Item,Integer> e : needed.entrySet()) {
            if (inv.countItem(e.getKey()) < e.getValue()) {
                buyer.displayClientMessage(Component.literal("You don't have the required items."), true);
                return false;
            }
        }

        // remove required items
        for (Map.Entry<Item,Integer> e : needed.entrySet()) {
            int toRemove = e.getValue();
            int removed = removeItemType(inv, e.getKey(), toRemove);
            if (removed < toRemove) {
                buyer.displayClientMessage(Component.literal("Payment failed."), true);
                return false;
            }
        }

        // give item (copy of template)
        inv.placeItemBackInInventory(tmpl.copy());
        setChangedAndSync();
        return true;
    }

    // ---------- SELL (creative pays; purse-first payout) ----------
    /** Player gives the configured item(s); shop pays coin value of template. */
    public boolean trySellCreative(ServerPlayer seller) {
        if (!isSellingMode()) return false;

        ItemStack tmpl = template.isEmpty() ? ItemStack.EMPTY : template.get(0);
        long payUnits = Math.max(1L, unitsOf(tmpl)); // how much to pay per sale

        // build required items from cost (non-coins only)
        Map<Item,Integer> needed = new HashMap<>();
        for (ItemStack c : cost) {
            if (c != null && !c.isEmpty() && !CoinPurseItem.isCoin(c)) {
                needed.merge(c.getItem(), c.getCount(), Integer::sum);
            }
        }
        if (needed.isEmpty()) {
            seller.displayClientMessage(Component.literal("This shop isn't configured to buy any items."), true);
            return false;
        }

        Inventory inv = seller.getInventory();
        for (Map.Entry<Item,Integer> e : needed.entrySet()) {
            if (inv.countItem(e.getKey()) < e.getValue()) {
                seller.displayClientMessage(Component.literal("You don't have the required items."), true);
                return false;
            }
        }

        // remove items from player
        for (Map.Entry<Item,Integer> e : needed.entrySet()) {
            int toRemove = e.getValue();
            int removed = removeItemType(inv, e.getKey(), toRemove);
            if (removed < toRemove) {
                seller.displayClientMessage(Component.literal("Payment failed."), true);
                return false;
            }
        }

        // payout (purse first, else minted stacks)
        ItemStack purse = findPurse(seller);
        if (!purse.isEmpty()) {
            CoinPurseItem.addUnits(purse, payUnits);
        } else {
            long remaining = payUnits;
            while (remaining > 0) {
                ItemStack put = CoinPurseItem.largestStackFor(remaining, 64);
                if (put.isEmpty()) break;
                remaining -= CoinPurseItem.unitsFor(put);
                if (!seller.getInventory().add(put)) {
                    seller.getInventory().placeItemBackInInventory(put);
                }
            }
        }

        setChangedAndSync();
        return true;
    }

    // ---------- helpers ----------
    private static int removeItemType(Inventory inv, Item item, int count) {
        int remaining = count;

        // main inventory
        for (int i = 0; i < inv.items.size() && remaining > 0; i++) {
            ItemStack s = inv.items.get(i);
            if (!s.isEmpty() && s.getItem() == item) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                if (s.getCount() <= 0) inv.items.set(i, ItemStack.EMPTY);
                remaining -= take;
            }
        }
        // offhand
        for (int i = 0; i < inv.offhand.size() && remaining > 0; i++) {
            ItemStack s = inv.offhand.get(i);
            if (!s.isEmpty() && s.getItem() == item) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                if (s.getCount() <= 0) inv.offhand.set(i, ItemStack.EMPTY);
                remaining -= take;
            }
        }
        return count - remaining;
    }

    private static ItemStack findPurse(Player p) {
        if (p == null) return ItemStack.EMPTY;
        Inventory inv = p.getInventory();
        if (inv == null) return ItemStack.EMPTY;
        for (ItemStack s : inv.items)   if (!s.isEmpty() && s.getItem() instanceof CoinPurseItem) return s;
        for (ItemStack s : inv.offhand) if (!s.isEmpty() && s.getItem() instanceof CoinPurseItem) return s;
        ItemStack main = p.getMainHandItem();
        if (!main.isEmpty() && main.getItem() instanceof CoinPurseItem) return main;
        ItemStack off  = p.getOffhandItem();
        if (!off.isEmpty()  && off.getItem()  instanceof CoinPurseItem) return off;
        return ItemStack.EMPTY;
    }

    // ---------- NBT ----------
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (owner != null) tag.putUUID(NBT_OWNER, owner);
        tag.put(NBT_TEMPLATE, ContainerHelper.saveAllItems(new CompoundTag(), template, provider));
        tag.put(NBT_COST,     ContainerHelper.saveAllItems(new CompoundTag(), cost, provider));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        owner = tag.hasUUID(NBT_OWNER) ? tag.getUUID(NBT_OWNER) : null;
        if (tag.contains(NBT_TEMPLATE)) ContainerHelper.loadAllItems(tag.getCompound(NBT_TEMPLATE), template, provider);
        if (tag.contains(NBT_COST))     ContainerHelper.loadAllItems(tag.getCompound(NBT_COST),     cost, provider);
    }

    // ===== ADAPTER =====
    /** Minimal adapter so ShopMenu (typed to ShopBlockEntity) can drive the creative shop UI. */
    private static final class ShopProxy extends ShopBlockEntity {
        private final ShopBlockEntityCreative base;
        // empty views for areas Creative doesn’t use
        private final NonNullList<ItemStack> emptyStock    = NonNullList.withSize(8, ItemStack.EMPTY);
        private final NonNullList<ItemStack> emptyEarnings = NonNullList.withSize(8, ItemStack.EMPTY);

        ShopProxy(ShopBlockEntityCreative base) {
            // Type here uses the normal SHOP BE type; this proxy never goes into the world.
            super(base.getBlockPos(), base.getBlockState());
            this.base = base;
        }

        // ---- wire up what the menu needs ----
        @Override public Component getDisplayName() {
            return Component.translatable("block." + DTEssentials.MODID + ".shop_creative");
        }

        // Delegate ownership checks so the menu buttons behave the same
        @Override public boolean isOwner(Player p) { return base.isOwner(p); }
        @Override public void setOwner(UUID id)    { base.setOwner(id); }

        // Slots: creative only exposes template + cost
        @Override public NonNullList<ItemStack> templateSlots() { return base.templateSlots(); }
        @Override public NonNullList<ItemStack> costSlots()     { return base.costSlots(); }
        @Override public NonNullList<ItemStack> stockSlots()    { return emptyStock; }
        @Override public NonNullList<ItemStack> earningsSlots() { return emptyEarnings; }

        // Keep renderer-integration and sync behavior consistent
        @Override public ItemStack getRenderTemplate() { return base.getRenderTemplate(); }
        @Override public void setChangedAndSync()      { base.setChangedAndSync(); }

        // NOPs for buy/sell — menu should not trigger server logic directly here
        // (Server actions are still handled by the block/use flow & BE methods.)
    }
}

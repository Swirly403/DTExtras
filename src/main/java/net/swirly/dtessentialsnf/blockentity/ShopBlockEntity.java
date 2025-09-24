package net.swirly.dtessentialsnf.blockentity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.swirly.dtessentialsnf.item.ModItems;
import net.swirly.dtessentialsnf.menu.ModMenus;
import net.swirly.dtessentialsnf.menu.ShopMenu;
import net.swirly.dtessentialsnf.blockentity.ModBlockEntities;

public class ShopBlockEntity extends BlockEntity implements MenuProvider {
    private static final String NBT_OWNER     = "Owner";
    private static final String NBT_TEMPLATE  = "Template";
    private static final String NBT_STOCK     = "Stock";
    private static final String NBT_COST      = "Cost";
    private static final String NBT_EARNINGS  = "Earnings";

    private final NonNullList<ItemStack> template  = NonNullList.withSize(1, ItemStack.EMPTY);
    private final NonNullList<ItemStack> stock     = NonNullList.withSize(8, ItemStack.EMPTY);
    private final NonNullList<ItemStack> cost      = NonNullList.withSize(2, ItemStack.EMPTY);
    private final NonNullList<ItemStack> earnings  = NonNullList.withSize(8, ItemStack.EMPTY);

    private UUID owner;

    public ShopBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.SHOP.get(), pos, state);
    }

    protected ShopBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }


    @Override
    public Component getDisplayName() { return Component.translatable("block." + DTEssentials.MODID + ".shop"); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ShopMenu(ModMenus.SHOP_MENU.get(), id, inv, this);
    }

    // ---- ownership ----
    public void setOwner(UUID id) { this.owner = id; setChangedAndSync(); }
    public boolean isOwner(Player p) { return owner != null && p != null && owner.equals(p.getUUID()); }
    public UUID getOwner() { return owner; }

    // ---- slot accessors ----
    public NonNullList<ItemStack> templateSlots() { return template; }
    public NonNullList<ItemStack> stockSlots()    { return stock; }
    public NonNullList<ItemStack> costSlots()     { return cost; }
    public NonNullList<ItemStack> earningsSlots() { return earnings; }

    public ItemStack getRenderTemplate() {
        return (template != null && !template.isEmpty() && template.get(0) != null) ? template.get(0) : ItemStack.EMPTY;
    }

    public void setChangedAndSync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
    }

    // ----- Sync -----
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider provider) { return saveWithoutMetadata(provider); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider provider) {
        if (pkt.getTag() != null) loadAdditional(pkt.getTag(), provider);
    }

    // ----- Pricing (coins) -----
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
        boolean any = false;
        for (ItemStack s : cost) {
            if (s != null && !s.isEmpty()) {
                any = true;
                if (!CoinPurseItem.isCoin(s)) return false;
            }
        }
        return any && computePriceUnits() > 0;
    }

    public boolean isSellingMode() {
        ItemStack tmpl = (template.isEmpty() ? ItemStack.EMPTY : template.get(0));
        if (!CoinPurseItem.isCoin(tmpl)) return false;
        for (ItemStack c : cost) {
            if (c != null && !c.isEmpty() && !CoinPurseItem.isCoin(c)) return true;
        }
        return false;
    }

    // ----- Buying -----
    public boolean tryBuy(ServerPlayer buyer, ItemStack held, boolean isPurse) {
        final long coinPrice = computePriceUnits();
        final boolean hasAnyNonCoinCost = hasAnyNonCoinCost();

        if (coinPrice > 0 && !hasAnyNonCoinCost) {
            if (!isPurse && priceIsCoinsOnly()) {
                buyer.displayClientMessage(Component.literal("This shop only accepts coin purses."), true);
                return false;
            }
            long available = 0L;
            if (isPurse)      available = CoinPurseItem.getUnits(held);
            else if (CoinPurseItem.isCoin(held)) available = CoinPurseItem.unitsFor(held);
            else return false;

            if (available < coinPrice) {
                buyer.displayClientMessage(Component.literal("You don't have enough coins."), true);
                return false;
            }

            ItemStack toGive = takeFromStockForSale();
            if (toGive.isEmpty()) {
                buyer.displayClientMessage(Component.literal("This shop is out of stock."), true);
                return false;
            }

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

            buyer.getInventory().placeItemBackInInventory(toGive);

            long pay = coinPrice;
            for (int i = 0; i < earnings.size() && pay > 0; i++) {
                ItemStack e = earnings.get(i);
                if (e.isEmpty()) {
                    ItemStack put = CoinPurseItem.largestStackFor(pay, 64);
                    if (!put.isEmpty()) {
                        earnings.set(i, put);
                        pay -= CoinPurseItem.unitsFor(put);
                    }
                } else if (e.getCount() < e.getMaxStackSize()) {
                    int room = e.getMaxStackSize() - e.getCount();
                    ItemStack add = CoinPurseItem.largestStackFor(pay, room);
                    if (!add.isEmpty() && add.getItem() == e.getItem()) {
                        e.grow(add.getCount());
                        pay -= CoinPurseItem.unitsFor(add);
                    }
                }
            }

            setChangedAndSync();
            return true;
        }

        if (!hasAnyNonCoinCost) {
            buyer.displayClientMessage(Component.literal("No price set."), true);
            return false;
        }

        Map<Item, Integer> needed = new HashMap<>();
        for (ItemStack c : cost) {
            if (c != null && !c.isEmpty() && !CoinPurseItem.isCoin(c)) {
                needed.merge(c.getItem(), c.getCount(), Integer::sum);
            }
        }

        Inventory inv = buyer.getInventory();

        for (Map.Entry<Item,Integer> e : needed.entrySet()) {
            int have = inv.countItem(e.getKey());
            if (have < e.getValue()) {
                buyer.displayClientMessage(Component.literal("You don't have the required items."), true);
                return false;
            }
        }

        ItemStack toGive = takeFromStockForSale();
        if (toGive.isEmpty()) {
            buyer.displayClientMessage(Component.literal("This shop is out of stock."), true);
            return false;
        }

        for (Map.Entry<Item,Integer> e : needed.entrySet()) {
            int needCount = e.getValue();
            int removed = removeItemType(inv, e.getKey(), needCount);
            if (removed < needCount) {
                returnItemToStock(toGive);
                buyer.displayClientMessage(Component.literal("Payment failed."), true);
                setChangedAndSync();
                return false;
            }
            int deposit = needCount;
            while (deposit > 0) {
                int move = Math.min(64, deposit);
                ItemStack put = new ItemStack(e.getKey(), move);
                depositIntoEarnings(put);
                deposit -= move;
            }
        }

        inv.placeItemBackInInventory(toGive);
        setChangedAndSync();
        return true;
    }

    private boolean hasAnyNonCoinCost() {
        for (ItemStack c : cost) {
            if (c != null && !c.isEmpty() && !CoinPurseItem.isCoin(c)) return true;
        }
        return false;
    }

    protected ItemStack takeFromStockForSale() {
        ItemStack tmpl = ItemStack.EMPTY;
        if (!template.isEmpty()) tmpl = template.get(0);
        int perSale = Math.max(1, tmpl.isEmpty() ? 1 : tmpl.getCount());

        for (int i = 0; i < stock.size(); i++) {
            ItemStack s = stock.get(i);
            if (!s.isEmpty()) {
                if (s.getCount() > perSale) {
                    return s.split(perSale);
                } else {
                    ItemStack out = s.copy();
                    stock.set(i, ItemStack.EMPTY);
                    return out;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private void depositIntoEarnings(ItemStack stack) {
        if (stack.isEmpty()) return;
        for (int i = 0; i < earnings.size() && !stack.isEmpty(); i++) {
            ItemStack e = earnings.get(i);
            if (!e.isEmpty() && ItemStack.isSameItem(e, stack)) {
                int space = e.getMaxStackSize() - e.getCount();
                if (space > 0) {
                    int move = Math.min(space, stack.getCount());
                    e.grow(move);
                    stack.shrink(move);
                }
            }
        }
        for (int i = 0; i < earnings.size() && !stack.isEmpty(); i++) {
            if (earnings.get(i).isEmpty()) {
                int move = Math.min(stack.getCount(), stack.getMaxStackSize());
                ItemStack put = stack.copy();
                put.setCount(move);
                earnings.set(i, put);
                stack.shrink(move);
            }
        }
    }

    private void returnItemToStock(ItemStack stack) {
        if (stack.isEmpty()) return;
        for (int i = 0; i < stock.size(); i++) {
            ItemStack s = stock.get(i);
            if (s.isEmpty()) {
                stock.set(i, stack);
                return;
            } else if (ItemStack.isSameItem(s, stack) && s.getCount() + stack.getCount() <= s.getMaxStackSize()) {
                s.grow(stack.getCount());
                return;
            }
        }
    }

    private static int removeItemType(Inventory inv, Item item, int count) {
        int remaining = count;
        for (int i = 0; i < inv.items.size() && remaining > 0; i++) {
            ItemStack s = inv.items.get(i);
            if (!s.isEmpty() && s.getItem() == item) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                if (s.getCount() <= 0) inv.items.set(i, ItemStack.EMPTY);
                remaining -= take;
            }
        }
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

    // ----- Selling (pay from earnings+stock; purse preferred; guaranteed payout) -----
    public boolean trySell(ServerPlayer seller) {
        if (!isSellingMode()) return false;

        ItemStack tmpl = template.isEmpty() ? ItemStack.EMPTY : template.get(0);
        long payUnits = Math.max(1L, unitsOf(tmpl)); // per-sale payout

        // Build needed items
        Map<Item, Integer> needed = new HashMap<>();
        for (ItemStack c : cost) {
            if (c != null && !c.isEmpty() && !CoinPurseItem.isCoin(c)) {
                needed.merge(c.getItem(), c.getCount(), Integer::sum);
            }
        }
        if (needed.isEmpty()) {
            seller.displayClientMessage(Component.literal("This shop isn't configured to buy any items."), true);
            return false;
        }

        // Check player inventory
        Inventory inv = seller.getInventory();
        for (Map.Entry<Item,Integer> e : needed.entrySet()) {
            if (inv.countItem(e.getKey()) < e.getValue()) {
                seller.displayClientMessage(Component.literal("You don't have the required items."), true);
                return false;
            }
        }

        // Check coin bank
        if (totalCoinUnitsInBank() < payUnits) {
            seller.displayClientMessage(Component.literal("Shop has no coins to pay out."), true);
            return false;
        }

        // Take required items first (deposit them)
        for (Map.Entry<Item,Integer> e : needed.entrySet()) {
            int needCount = e.getValue();
            int removed = removeItemType(inv, e.getKey(), needCount);
            if (removed < needCount) {
                seller.displayClientMessage(Component.literal("Payment failed."), true);
                setChangedAndSync();
                return false;
            }
            int deposit = needCount;
            while (deposit > 0) {
                int move = Math.min(64, deposit);
                ItemStack put = new ItemStack(e.getKey(), move);
                depositIntoEarnings(put);
                deposit -= move;
            }
        }

        // Payout
        ItemStack purse = findPurse(seller);
        if (!purse.isEmpty()) {
            // Route to purse + burn from bank
            CoinPurseItem.addUnits(purse, payUnits);
            removeCoinUnitsFromBank(payUnits);
        } else {
            // Burn from bank…
            removeCoinUnitsFromBank(payUnits);
            // …and synthesize clean stacks for the player (guaranteed visible payout)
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

    /** scan inventory (items + offhand + hands) for a purse */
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

    private long totalCoinUnitsInEarnings() {
        long total = 0;
        for (ItemStack e : earnings) total += unitsOf(e);
        return total;
    }

    protected long totalCoinUnitsInBank() {
        long total = 0L;
        for (ItemStack e : earnings) total += unitsOf(e);
        for (ItemStack s : stock)    total += unitsOf(s);
        return total;
    }

    protected List<ItemStack> removeCoinUnitsFromBank(long units) {
        List<ItemStack> paid = new ArrayList<>();
        long remaining = units;

        List<ItemStack> fromE = removeCoinUnitsFromList(earnings, remaining);
        paid.addAll(fromE);
        for (ItemStack st : fromE) remaining -= unitsPerSingle(st.getItem()) * st.getCount();

        if (remaining > 0) {
            List<ItemStack> fromS = removeCoinUnitsFromList(stock, remaining);
            paid.addAll(fromS);
        }
        return paid;
    }

    private List<ItemStack> removeCoinUnitsFromList(NonNullList<ItemStack> slots, long units) {
        long remaining = units;
        List<ItemStack> paid = new ArrayList<>();
        for (int i = 0; i < slots.size() && remaining > 0; i++) {
            ItemStack e = slots.get(i);
            long perUnit = unitsPerSingle(e.getItem());
            if (perUnit <= 0 || e.isEmpty()) continue;

            long stackUnits = perUnit * e.getCount();
            long takeUnits  = Math.min(remaining, stackUnits);
            int takeCount   = (int)Math.ceil((double)takeUnits / (double)perUnit);
            takeCount       = Math.min(takeCount, e.getCount());

            ItemStack out = e.split(takeCount);
            if (e.getCount() <= 0) slots.set(i, ItemStack.EMPTY);

            paid.add(out);
            remaining -= perUnit * out.getCount();
        }
        return paid;
    }

    private static long unitsPerSingle(Item item) {
        if (item == ModItems.COPPERCOIN.get())   return 1L;
        if (item == ModItems.SILVERCOIN.get())   return 9L;
        if (item == ModItems.GOLDCOIN.get())     return 81L;
        if (item == ModItems.PLATINUMCOIN.get()) return 729L;
        return 0L;
    }

    private static Map<Item, Integer> aggregateNonCoin(List<ItemStack> list) {
        Map<Item, Integer> need = new HashMap<>();
        if (list == null) return need;
        for (ItemStack s : list) {
            if (s == null || s.isEmpty() || CoinPurseItem.isCoin(s)) continue;
            need.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        return need;
    }

    // ----- NBT -----
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (owner != null) tag.putUUID(NBT_OWNER, owner);
        tag.put(NBT_TEMPLATE, ContainerHelper.saveAllItems(new CompoundTag(), template, provider));
        tag.put(NBT_STOCK,    ContainerHelper.saveAllItems(new CompoundTag(), stock, provider));
        tag.put(NBT_COST,     ContainerHelper.saveAllItems(new CompoundTag(), cost, provider));
        tag.put(NBT_EARNINGS, ContainerHelper.saveAllItems(new CompoundTag(), earnings, provider));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        owner = tag.hasUUID(NBT_OWNER) ? tag.getUUID(NBT_OWNER) : null;
        if (tag.contains(NBT_TEMPLATE)) ContainerHelper.loadAllItems(tag.getCompound(NBT_TEMPLATE), template, provider);
        if (tag.contains(NBT_STOCK))    ContainerHelper.loadAllItems(tag.getCompound(NBT_STOCK),    stock, provider);
        if (tag.contains(NBT_COST))     ContainerHelper.loadAllItems(tag.getCompound(NBT_COST),     cost, provider);
        if (tag.contains(NBT_EARNINGS)) ContainerHelper.loadAllItems(tag.getCompound(NBT_EARNINGS), earnings, provider);
    }
}

package net.swirly.dtessentialsnf.blockentity;

import java.util.UUID;
import java.util.Map;
import java.util.HashMap;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.swirly.dtessentialsnf.item.ModItems;
import net.swirly.dtessentialsnf.menu.ModMenus;
import net.swirly.dtessentialsnf.menu.ShopMenu;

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
        super(ModBlockEntities.SHOP.get(), pos, state);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block." + DTEssentials.MODID + ".shop");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ShopMenu(ModMenus.SHOP_MENU.get(), id, inv, this);
    }

    public void setOwner(UUID id) { this.owner = id; setChangedAndSync(); }
    public boolean isOwner(Player p) { return owner != null && p != null && owner.equals(p.getUUID()); }
    public UUID getOwner() { return owner; }

    public NonNullList<ItemStack> templateSlots() { return template; }
    public NonNullList<ItemStack> stockSlots()    { return stock; }
    public NonNullList<ItemStack> costSlots()     { return cost; }
    public NonNullList<ItemStack> earningsSlots() { return earnings; }

    public ItemStack getRenderTemplate() {
        return (template.isEmpty() || template.get(0) == null) ? ItemStack.EMPTY : template.get(0);
    }

    // public so blocks can call it
    public void setChangedAndSync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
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

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return saveWithoutMetadata(provider);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider provider) {
        if (pkt.getTag() != null) loadAdditional(pkt.getTag(), provider);
    }

    // ----- Pricing -----
    private static long unitsOf(ItemStack s) {
        if (s == null || s.isEmpty()) return 0;
        var it = s.getItem();
        if (it == ModItems.COPPERCOIN.get())   return 1L   * s.getCount();
        if (it == ModItems.SILVERCOIN.get())   return 9L   * s.getCount();
        if (it == ModItems.GOLDCOIN.get())     return 81L  * s.getCount();
        if (it == ModItems.PLATINUMCOIN.get()) return 729L * s.getCount();
        return 0L;
    }

    private long computePriceUnits() {
        long total = 0L;
        for (ItemStack s : cost) total += unitsOf(s);
        return total;
    }

    // ----- Buying (existing behavior) -----
    /**
     * Attempt to buy one sale unit (template stack size).
     */
    public boolean tryBuy(ServerPlayer buyer, ItemStack held, boolean isPurse) {
        long price = computePriceUnits();
        if (price <= 0) return false;

        long available = 0L;
        if (isPurse) {
            available = CoinPurseItem.getUnits(held);
        } else if (CoinPurseItem.isCoin(held)) {
            available = CoinPurseItem.unitsFor(held);
        } else {
            return false;
        }

        // Not enough money -> message + bail
        if (available < price) {
            buyer.displayClientMessage(Component.literal("You don't have enough coins."), true);
            return false;
        }

        // Take coins
        long remaining = price;
        if (isPurse) {
            long have = CoinPurseItem.getUnits(held);
            long use  = Math.min(have, remaining);
            if (use > 0) CoinPurseItem.setUnits(held, have - use);
            remaining -= use;
        } else {
            long per = CoinPurseItem.unitsFor(held.getItem().getDefaultInstance());
            if (per <= 0) per = 1;
            int toConsume = (int)Math.ceil((double)remaining / (double)per);
            held.shrink(toConsume);
            remaining = 0;
        }

        // Out of stock / pick from stock, give template-sized item
        ItemStack tmpl = ItemStack.EMPTY;
        NonNullList<ItemStack> tmplList = templateSlots();
        if (tmplList != null && !tmplList.isEmpty()) tmpl = tmplList.get(0);
        int perSale = Math.max(1, tmpl.isEmpty() ? 1 : tmpl.getCount());

        ItemStack toGive = ItemStack.EMPTY;
        for (int i = 0; i < stock.size(); i++) {
            ItemStack s = stock.get(i);
            if (!s.isEmpty()) {
                if (s.getCount() > perSale) {
                    toGive = s.split(perSale);
                } else {
                    toGive = s.copy();
                    stock.set(i, ItemStack.EMPTY);
                }
                break;
            }
        }

        // Out of stock -> message + refund + bail
        if (toGive.isEmpty()) {
            buyer.displayClientMessage(Component.literal("This shop is out of stock."), true);

            if (isPurse) {
                CoinPurseItem.addUnits(held, price);
            } else {
                long refund = price;
                while (refund > 0) {
                    ItemStack back = CoinPurseItem.largestStackFor(refund, 64);
                    if (back.isEmpty()) break;
                    buyer.getInventory().placeItemBackInInventory(back);
                    refund -= CoinPurseItem.unitsFor(back);
                }
            }
            setChangedAndSync();
            return false;
        }

        // Give item and record earnings as coins
        buyer.getInventory().placeItemBackInInventory(toGive);

        long pay = price;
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

    /** true if template is a coin stack and cost has any non-coin item */
    public boolean isSellingMode() {
        try {
            ItemStack tmpl = (templateSlots() != null && !templateSlots().isEmpty()) ? templateSlots().get(0) : ItemStack.EMPTY;
            if (tmpl == null || tmpl.isEmpty() || !CoinPurseItem.isCoin(tmpl)) return false;
            for (ItemStack s : costSlots()) {
                if (s != null && !s.isEmpty() && !CoinPurseItem.isCoin(s)) return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    /** find a purse anywhere in player's inventory */
    private static ItemStack findAnyPurse(Player p) {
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

    /** aggregate non-coin costs by Item (ignores NBT) */
    private static Map<net.minecraft.world.item.Item, Integer> aggregateNonCoin(java.util.List<ItemStack> list) {
        Map<net.minecraft.world.item.Item, Integer> need = new HashMap<>();
        if (list == null) return need;
        for (ItemStack s : list) {
            if (s == null || s.isEmpty() || CoinPurseItem.isCoin(s)) continue;
            need.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        return need;
    }

    /** remove required items from player's inventory, returns actually removed (per item) */
    private static Map<net.minecraft.world.item.Item, Integer> takeFromPlayer(Player p, Map<net.minecraft.world.item.Item, Integer> need) {
        Map<net.minecraft.world.item.Item, Integer> removed = new HashMap<>();
        if (p == null || need.isEmpty()) return removed;
        var inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack st = inv.items.get(i);
            if (st == null || st.isEmpty()) continue;
            var it = st.getItem();
            Integer want = need.get(it);
            if (want == null || want <= 0) continue;
            int take = Math.min(st.getCount(), want);
            if (take > 0) {
                st.shrink(take);
                removed.merge(it, take, Integer::sum);
                need.put(it, want - take);
            }
        }
        // also offhand
        for (int i = 0; i < inv.offhand.size(); i++) {
            ItemStack st = inv.offhand.get(i);
            if (st == null || st.isEmpty()) continue;
            var it = st.getItem();
            Integer want = need.get(it);
            if (want == null || want <= 0) continue;
            int take = Math.min(st.getCount(), want);
            if (take > 0) {
                st.shrink(take);
                removed.merge(it, take, Integer::sum);
                need.put(it, want - take);
            }
        }
        return removed;
    }

    /** add removed items into earnings slots (merge then fill) */
    private void pushIntoEarnings(Map<net.minecraft.world.item.Item, Integer> removed) {
        if (removed == null || removed.isEmpty()) return;
        for (var e : removed.entrySet()) {
            var item = e.getKey();
            int left = e.getValue();
            // merge
            for (int i = 0; i < earnings.size() && left > 0; i++) {
                ItemStack s = earnings.get(i);
                if (!s.isEmpty() && s.getItem() == item && s.getCount() < s.getMaxStackSize()) {
                    int room = s.getMaxStackSize() - s.getCount();
                    int put = Math.min(room, left);
                    s.grow(put);
                    left -= put;
                }
            }
            // fill
            for (int i = 0; i < earnings.size() && left > 0; i++) {
                ItemStack s = earnings.get(i);
                if (s.isEmpty()) {
                    int put = Math.min(64, left);
                    earnings.set(i, new ItemStack(item, put));
                    left -= put;
                }
            }
            // if still left, drop in world
            if (left > 0 && level != null && !level.isClientSide) {
                ItemStack drop = new ItemStack(item, Math.min(64, left));
                net.minecraft.world.entity.item.ItemEntity ent = new net.minecraft.world.entity.item.ItemEntity(level, getBlockPos().getX()+0.5, getBlockPos().getY()+1.0, getBlockPos().getZ()+0.5, drop);
                level.addFreshEntity(ent);
            }
        }
    }

    /** Player sells cost items to shop; payout is coins defined by template. */
    public boolean trySell(ServerPlayer seller) {
        if (!isSellingMode()) return false;

        // determine required items (non-coin cost slots)
        Map<net.minecraft.world.item.Item, Integer> need = aggregateNonCoin(costSlots());
        if (need.isEmpty()) {
            seller.displayClientMessage(Component.literal("This shop has no item costs set."), true);
            return false;
        }

        // check & remove from player inventory
        Map<net.minecraft.world.item.Item, Integer> copyNeed = new HashMap<>(need);
        Map<net.minecraft.world.item.Item, Integer> removed = takeFromPlayer(seller, copyNeed);

        // verify all met
        boolean allSatisfied = true;
        for (var e : need.entrySet()) {
            int got = removed.getOrDefault(e.getKey(), 0);
            if (got < e.getValue()) { allSatisfied = false; break; }
        }
        if (!allSatisfied) {
            // rollback by re-adding removed items
            for (var e : removed.entrySet()) {
                if (e.getValue() > 0) seller.getInventory().placeItemBackInInventory(new ItemStack(e.getKey(), e.getValue()));
            }
            seller.displayClientMessage(Component.literal("You don't have the required items."), true);
            return false;
        }

        // compute payout units from template
        ItemStack tmpl = (templateSlots() != null && !templateSlots().isEmpty()) ? templateSlots().get(0) : ItemStack.EMPTY;
        long payUnits = unitsOf(tmpl);
        if (payUnits <= 0) {
            seller.displayClientMessage(Component.literal("This shop's payout is not set."), true);
            return false;
        }

        // deposit into purse if present, otherwise give stacks
        ItemStack purse = findAnyPurse(seller);
        if (purse != ItemStack.EMPTY && purse.getItem() instanceof CoinPurseItem) {
            CoinPurseItem.addUnits(purse, payUnits);
        } else {
            long remaining = payUnits;
            while (remaining > 0) {
                ItemStack stack = CoinPurseItem.largestStackFor(remaining, 64);
                if (stack.isEmpty()) break;
                seller.getInventory().placeItemBackInInventory(stack);
                remaining -= CoinPurseItem.unitsFor(stack);
            }
        }

        // store the items shop received into earnings
        pushIntoEarnings(removed);

        setChangedAndSync();
        return true;
    }
}

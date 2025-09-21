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
        return (template.isEmpty() || template.get(0) == null) ? ItemStack.EMPTY : template.get(0);
    }

    // public so blocks can call it
    public void setChangedAndSync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
    }

    // ----- Sync -----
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

    /** Returns true if the shop price is denominated purely in coins (no item costs). */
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

    /** Selling mode = template is a coin AND at least one cost slot is a non-coin item. */
    public boolean isSellingMode() {
        ItemStack tmpl = (template.isEmpty() ? ItemStack.EMPTY : template.get(0));
        if (!CoinPurseItem.isCoin(tmpl)) return false;
        for (ItemStack c : cost) {
            if (c != null && !c.isEmpty() && !CoinPurseItem.isCoin(c)) return true;
        }
        return false;
    }

    // ----- Buying -----
    /** Attempt to buy one sale unit (template stack size). */
    public boolean tryBuy(ServerPlayer buyer, ItemStack held, boolean isPurse) {
        long price = computePriceUnits();
        if (price <= 0) return false;

        // Purse-only if the price is coin-denominated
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

        // Not enough money -> message + bail
        if (available < price) {
            buyer.displayClientMessage(Component.literal("You don't have enough coins."), true);
            return false;
        }

        // Determine template and per-sale amount
        ItemStack tmpl = ItemStack.EMPTY;
        if (!template.isEmpty()) tmpl = template.get(0);
        int perSale = Math.max(1, tmpl.isEmpty() ? 1 : tmpl.getCount());

        // Pull from stock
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

        // Out of stock -> message + bail (do NOT add to purse; nothing was deducted yet)
        if (toGive.isEmpty()) {
            buyer.displayClientMessage(Component.literal("This shop is out of stock."), true);
            if (!isPurse) {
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

        // Refund change ONLY for loose-coin payments.
        long change = available - price;
        if (!isPurse && change > 0) {
            long refund = change;
            while (refund > 0) {
                ItemStack back = CoinPurseItem.largestStackFor(refund, 64);
                if (back.isEmpty()) break;
                if (!buyer.getInventory().add(back)) {
                    buyer.getInventory().placeItemBackInInventory(back);
                }
                refund -= CoinPurseItem.unitsFor(back);
            }
        }

        setChangedAndSync();
        return true;
    }

    // ----- Selling -----
    public boolean trySell(ServerPlayer seller) {
        ItemStack tmpl = ItemStack.EMPTY;
        if (!template.isEmpty()) tmpl = template.get(0);
        if (tmpl.isEmpty()) return false;

        java.util.List<ItemStack> costs = new java.util.ArrayList<>();
        for (ItemStack c : cost) if (c != null && !c.isEmpty()) costs.add(c);

        // Only allow selling if template is a coin (pays coins for items)
        if (!costs.isEmpty()) return false;
        if (!CoinPurseItem.isCoin(tmpl)) return false;

        Map<net.minecraft.world.item.Item, Integer> need = aggregateNonCoin(stock);
        if (need.isEmpty()) return false;

        // remove one needed item from earnings and pay coins into purse or inventory
        Player p = seller;
        var inv = p.getInventory();
        int removedIdx = -1;
        for (int i = 0; i < earnings.size(); i++) {
            ItemStack e = earnings.get(i);
            if (!e.isEmpty()) {
                removedIdx = i;
                break;
            }
        }
        if (removedIdx < 0) return false;

        // pay out coins from earnings
        ItemStack e = earnings.get(removedIdx);
        long payUnits = CoinPurseItem.unitsFor(e);
        if (payUnits <= 0) return false;

        ItemStack purse = findPurse(p);
        if (!purse.isEmpty()) {
            long have = CoinPurseItem.getUnits(purse);
            CoinPurseItem.setUnits(purse, have + payUnits);
            earnings.set(removedIdx, ItemStack.EMPTY);
            setChangedAndSync();
            return true;
        } else {
            // try to place coins directly
            if (!inv.add(e.copy())) {
                inv.placeItemBackInInventory(e.copy());
            }
            earnings.set(removedIdx, ItemStack.EMPTY);
            setChangedAndSync();
            return true;
        }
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

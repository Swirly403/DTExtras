package net.swirly.dtessentialsnf.blockentity;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.swirly.dtessentialsnf.menu.ModMenus;
import net.swirly.dtessentialsnf.menu.ShopMenu;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

public class ShopBlockEntity extends BlockEntity implements MenuProvider {

    // ----- NBT keys -----
    private static final String NBT_OWNER    = "Owner";
    private static final String NBT_TEMPLATE = "Template";
    private static final String NBT_STOCK    = "Stock";
    private static final String NBT_COST     = "Cost";
    private static final String NBT_EARN     = "Earnings";

    // ----- State -----
    private UUID owner; // null until claimed

    // Fixed lists so menus/screens keep stable references
    private final NonNullList<ItemStack> template = NonNullList.withSize(1, ItemStack.EMPTY);
    private final NonNullList<ItemStack> stock    = NonNullList.withSize(5, ItemStack.EMPTY);
    private final NonNullList<ItemStack> cost     = NonNullList.withSize(4, ItemStack.EMPTY);
    private final NonNullList<ItemStack> earnings = NonNullList.withSize(4, ItemStack.EMPTY);

    public ShopBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHOP.get(), pos, state);
    }

    // ===== MenuProvider =====
    @Override
    public Component getDisplayName() {
        return Component.translatable("container.dtessentialsnf.shop");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ShopMenu(ModMenus.SHOP_MENU.get(), id, inv, this);
    }

    // ===== API used by block/menu/renderer =====
    public UUID getOwner() { return owner; }
    public void setOwner(UUID id) { owner = id; setChangedAndSync(); }
    public boolean isOwner(Player p) { return owner != null && p != null && owner.equals(p.getUUID()); }

    public NonNullList<ItemStack> templateSlots() { return template; }
    public NonNullList<ItemStack> stockSlots()    { return stock; }
    public NonNullList<ItemStack> costSlots()     { return cost; }
    public NonNullList<ItemStack> earningsSlots() { return earnings; }

    /** Convenience for renderer (safe if empty). */
    public ItemStack getRenderTemplate() { return template.get(0); }

    /** Call after any mutation to persist + notify clients. */
    public void setChangedAndSync() {
        setChanged(); // mark chunk dirty (save)
        Level lvl = getLevel();
        if (lvl != null && !lvl.isClientSide) {
            BlockState st = getBlockState();
            lvl.sendBlockUpdated(getBlockPos(), st, st, 3);
        }
    }

    // ===== Persistence: 1.21 Provider signatures =====
    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);

        if (owner != null) tag.putUUID(NBT_OWNER, owner);

        CompoundTag tBag = new CompoundTag();
        ContainerHelper.saveAllItems(tBag, template, /*saveEmpty*/ false, provider);
        tag.put(NBT_TEMPLATE, tBag);

        CompoundTag sBag = new CompoundTag();
        ContainerHelper.saveAllItems(sBag, stock, false, provider);
        tag.put(NBT_STOCK, sBag);

        CompoundTag cBag = new CompoundTag();
        ContainerHelper.saveAllItems(cBag, cost, false, provider);
        tag.put(NBT_COST, cBag);

        CompoundTag eBag = new CompoundTag();
        ContainerHelper.saveAllItems(eBag, earnings, false, provider);
        tag.put(NBT_EARN, eBag);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);

        owner = tag.contains(NBT_OWNER) ? tag.getUUID(NBT_OWNER) : null;

        clear(template); clear(stock); clear(cost); clear(earnings);

        if (tag.contains(NBT_TEMPLATE)) {
            ContainerHelper.loadAllItems(tag.getCompound(NBT_TEMPLATE), template, provider);
        }
        if (tag.contains(NBT_STOCK)) {
            ContainerHelper.loadAllItems(tag.getCompound(NBT_STOCK), stock, provider);
        }
        if (tag.contains(NBT_COST)) {
            ContainerHelper.loadAllItems(tag.getCompound(NBT_COST), cost, provider);
        }
        if (tag.contains(NBT_EARN)) {
            ContainerHelper.loadAllItems(tag.getCompound(NBT_EARN), earnings, provider);
        }
    }

    private static void clear(NonNullList<ItemStack> list) {
        for (int i = 0; i < list.size(); i++) list.set(i, ItemStack.EMPTY);
    }

    // ===== Networking (chunk load & block update sync) =====
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider provider) {
        super.handleUpdateTag(tag, provider); // loads via loadAdditional
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider provider) {
        super.onDataPacket(net, pkt, provider);
    }

    // ===== Purchase logic (used by ShopBlock.use) =====
    /** Convert cost slots to total base units (C=1, S=9, G=81, P=729). */
    private long computePriceUnits() {
        long total = 0L;
        for (ItemStack s : cost) {
            total += CoinPurseItem.unitsFor(s);
        }
        return total;
    }

    /**
     * Attempt to buy one stock stack.
     * @param buyer   server player buying
     * @param held    item in hand (either a purse or coin stack)
     * @param isPurse true if held item is the purse
     * @return true if purchase succeeded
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

        if (available < price) return false;

        // Deduct payment
        if (isPurse) {
            CoinPurseItem.setUnits(held, available - price);
        } else {
            long remain = available - price;
            // consume the coin stack(s) in hand
            held.shrink(held.getCount());
            // return change as largest coin stacks
            while (remain > 0) {
                ItemStack change = CoinPurseItem.largestStackFor(remain, 64);
                if (change.isEmpty()) break;
                buyer.getInventory().placeItemBackInInventory(change);
                remain -= CoinPurseItem.unitsFor(change);
            }
        }

        // Dispense one stock stack (first non-empty slot)
        ItemStack toGive = ItemStack.EMPTY;
        for (int i = 0; i < stock.size(); i++) {
            ItemStack s = stock.get(i);
            if (!s.isEmpty()) {
                toGive = s.copy();
                stock.set(i, ItemStack.EMPTY);
                break;
            }
        }

        // If out of stock, refund immediately
        if (toGive.isEmpty()) {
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

        // Give the item
        buyer.getInventory().placeItemBackInInventory(toGive);

        // Move payment into earnings slots as coins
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
}

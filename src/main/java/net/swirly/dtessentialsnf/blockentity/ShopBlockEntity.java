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
    private final NonNullList<ItemStack> stock     = NonNullList.withSize(9, ItemStack.EMPTY);
    private final NonNullList<ItemStack> cost      = NonNullList.withSize(9, ItemStack.EMPTY);
    private final NonNullList<ItemStack> earnings  = NonNullList.withSize(9, ItemStack.EMPTY);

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

        // Deduct payment
        if (isPurse) {
            CoinPurseItem.setUnits(held, available - price);
        } else {
            long remain = available - price;
            held.shrink(held.getCount()); // consume
            while (remain > 0) {
                ItemStack change = CoinPurseItem.largestStackFor(remain, 64);
                if (change.isEmpty()) break;
                buyer.getInventory().placeItemBackInInventory(change);
                remain -= CoinPurseItem.unitsFor(change);
            }
        }

        // Dispense exactly the template amount per sale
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
                    stock.set(i, s);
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
}

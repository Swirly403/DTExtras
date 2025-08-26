package net.swirly.dtessentialsnf.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.swirly.dtessentialsnf.menu.ModMenus;
import net.swirly.dtessentialsnf.menu.ShopMenu;

import java.util.UUID;

public class ShopBlockEntity extends BlockEntity implements MenuProvider {

    private static final int TEMPLATE_SIZE = 1;
    private static final int STOCK_SIZE    = 5;
    private static final int COST_SIZE     = 4;
    private static final int EARN_SIZE     = 4;

    private final NonNullList<ItemStack> template = NonNullList.withSize(TEMPLATE_SIZE, ItemStack.EMPTY);
    private final NonNullList<ItemStack> stock    = NonNullList.withSize(STOCK_SIZE, ItemStack.EMPTY);
    private final NonNullList<ItemStack> cost     = NonNullList.withSize(COST_SIZE, ItemStack.EMPTY);
    private final NonNullList<ItemStack> earnings = NonNullList.withSize(EARN_SIZE, ItemStack.EMPTY);

    private static final String NBT_OWNER = "Owner";
    private UUID owner;

    private static final String NBT_TPL_ID    = "TplId";
    private static final String NBT_TPL_COUNT = "TplCount";
    private static final String NBT_PRICE_U   = "PriceUnits";

    private ItemStack cachedTemplateClient   = ItemStack.EMPTY;
    private long      cachedPriceUnitsClient = 0L;

    private static final String NBT_TEMPLATE = "Template";
    private static final String NBT_STOCK    = "Stock";
    private static final String NBT_COST     = "Cost";
    private static final String NBT_EARNINGS = "Earnings";

    public ShopBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHOP.get(), pos, state);
    }

    // --- lists
    public NonNullList<ItemStack> templateSlots() { return template; }
    public NonNullList<ItemStack> stockSlots()    { return stock; }
    public NonNullList<ItemStack> costSlots()     { return cost; }
    public NonNullList<ItemStack> earningsSlots() { return earnings; }

    // --- owner
    public void setOwner(UUID id) { this.owner = id; setChangedAndSync(); }
    public UUID getOwner() { return owner; }
    public boolean isOwner(Player p) { return p != null && owner != null && owner.equals(p.getUUID()); }

    // --- BUY LOGIC (unchanged) ---
    public boolean tryBuy(ServerPlayer player, ItemStack held, boolean isPurse) {
        ItemStack bundleDef = template.get(0);
        if (bundleDef.isEmpty()) {
            player.displayClientMessage(Component.literal("Shop not configured (no template)."), true);
            return false;
        }
        ItemStack toGive = bundleDef.copy();
        int bundleCount = Math.max(1, toGive.getCount());
        toGive.setCount(bundleCount);

        long priceUnits = computePriceUnits();
        if (priceUnits <= 0) {
            player.displayClientMessage(Component.literal("Shop not configured (no cost)."), true);
            return false;
        }
        if (countInStockLike(toGive) < bundleCount) {
            player.displayClientMessage(Component.literal("Out of stock."), true);
            return false;
        }

        long funds;
        if (isPurse && held.getItem() instanceof CoinPurseItem)      funds = CoinPurseItem.getUnits(held);
        else if (CoinPurseItem.isCoin(held))                         funds = CoinPurseItem.unitsFor(held);
        else { player.displayClientMessage(Component.literal("Use a coin purse or a coin stack to buy."), true); return false; }

        if (funds < priceUnits) { player.displayClientMessage(Component.literal("Not enough coins."), true); return false; }

        removeFromStock(toGive, bundleCount);
        depositUnitsToEarnings(priceUnits);

        long change = funds - priceUnits;
        if (isPurse && held.getItem() instanceof CoinPurseItem) {
            CoinPurseItem.setUnits(held, change);
        } else {
            held.shrink(held.getCount());
            while (change > 0) {
                ItemStack mint = CoinPurseItem.largestStackFor(change, 64);
                if (mint.isEmpty()) break;
                change -= CoinPurseItem.unitsFor(mint);
                if (!player.getInventory().add(mint)) player.drop(mint, false);
            }
        }

        ItemStack giveCopy = toGive.copy();
        if (!player.getInventory().add(giveCopy)) player.drop(giveCopy, false);

        player.displayClientMessage(Component.literal("Purchase complete."), true);
        setChangedAndSync();
        return true;
    }

    private long computePriceUnits() { long u = 0; for (ItemStack s : cost) u += CoinPurseItem.unitsFor(s); return u; }
    private int countInStockLike(ItemStack target) {
        int total = 0;
        for (ItemStack s : stock) if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, target)) total += s.getCount();
        return total;
    }
    private void removeFromStock(ItemStack target, int count) {
        int remaining = count;
        for (int i = 0; i < stock.size() && remaining > 0; i++) {
            ItemStack s = stock.get(i);
            if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, target)) continue;
            int take = Math.min(remaining, s.getCount());
            s.shrink(take);
            if (s.isEmpty()) stock.set(i, ItemStack.EMPTY);
            remaining -= take;
        }
    }
    private void depositUnitsToEarnings(long units) {
        while (units > 0) {
            ItemStack mint = CoinPurseItem.largestStackFor(units, 64);
            if (mint.isEmpty()) break;
            long val = CoinPurseItem.unitsFor(mint);
            units -= val;

            boolean merged = false;
            for (int i = 0; i < earnings.size() && !merged; i++) {
                ItemStack s = earnings.get(i);
                if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, mint) && s.getCount() < s.getMaxStackSize()) {
                    int can = Math.min(mint.getCount(), s.getMaxStackSize() - s.getCount());
                    s.grow(can);
                    mint.shrink(can);
                    if (mint.isEmpty()) merged = true;
                }
            }
            for (int i = 0; i < earnings.size() && !mint.isEmpty(); i++) {
                if (earnings.get(i).isEmpty()) { earnings.set(i, mint.copy()); mint = ItemStack.EMPTY; break; }
            }
            if (!mint.isEmpty() && this.level instanceof ServerLevel sl) {
                sl.addFreshEntity(new ItemEntity(sl, this.worldPosition.getX()+0.5, this.worldPosition.getY()+1.0, this.worldPosition.getZ()+0.5, mint));
            }
        }
    }

    // ---------- renderer helpers ----------
    // FALLBACK: on client, if cache is empty but the client-side BE list has data, use it.
    public ItemStack getRenderTemplate() {
        if (level != null && level.isClientSide) {
            ItemStack fromList = template.get(0);
            if (!fromList.isEmpty()) return fromList;
            return cachedTemplateClient;
        }
        return template.get(0);
    }
    public long getRenderPriceUnits() {
        if (level != null && level.isClientSide) {
            long fromLists = 0;
            for (ItemStack s : cost) fromLists += CoinPurseItem.unitsFor(s);
            return (fromLists > 0) ? fromLists : cachedPriceUnitsClient;
        }
        return computePriceUnits();
    }

    // ---------- sync ----------
    public void setChangedAndSync() {
        setChanged();
        if (level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }
    private void rebuildClientCacheFromLists() {
        ItemStack t = template.get(0);
        cachedTemplateClient = t.isEmpty() ? ItemStack.EMPTY : t.copy();
        cachedPriceUnitsClient = computePriceUnits();
    }

    // CRITICAL: when the BE loads client-side from chunk NBT, rebuild cache from the lists
    public void onLoad() {
        if (level != null && level.isClientSide) {
            rebuildClientCacheFromLists();
        }
    }

    private CompoundTag buildRenderUpdateTag() {
        CompoundTag tag = new CompoundTag();
        ItemStack t = template.get(0);
        if (!t.isEmpty()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(t.getItem());
            if (id != null) tag.putString(NBT_TPL_ID, id.toString());
            tag.putInt(NBT_TPL_COUNT, t.getCount());
        }
        tag.putLong(NBT_PRICE_U, computePriceUnits());
        return tag;
    }

    // support both signatures, no fragile @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) { return buildRenderUpdateTag(); }
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider provider) { readClientCache(tag); }
    public CompoundTag getUpdateTag() { return buildRenderUpdateTag(); }
    public void handleUpdateTag(CompoundTag tag) { readClientCache(tag); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    private void readClientCache(CompoundTag tag) {
        if (tag.contains(NBT_TPL_ID)) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(tag.getString(NBT_TPL_ID)));
            int cnt = Math.max(1, tag.getInt(NBT_TPL_COUNT));
            cachedTemplateClient = (item == null) ? ItemStack.EMPTY : new ItemStack(item, cnt);
        } else {
            cachedTemplateClient = ItemStack.EMPTY;
        }
        cachedPriceUnitsClient = tag.getLong(NBT_PRICE_U);
    }

    // ---------- full persistence ----------
    public void load(CompoundTag tag, HolderLookup.Provider provider) {
        owner = tag.hasUUID(NBT_OWNER) ? tag.getUUID(NBT_OWNER) : null;
        ContainerHelper.loadAllItems(tag.getCompound(NBT_TEMPLATE), template, provider);
        ContainerHelper.loadAllItems(tag.getCompound(NBT_STOCK),    stock,    provider);
        ContainerHelper.loadAllItems(tag.getCompound(NBT_COST),     cost,     provider);
        ContainerHelper.loadAllItems(tag.getCompound(NBT_EARNINGS), earnings, provider);
        // keep render cache consistent after NBT arrives
        rebuildClientCacheFromLists();
    }
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        if (owner != null) tag.putUUID(NBT_OWNER, owner);
        CompoundTag t = new CompoundTag(), s = new CompoundTag(), c = new CompoundTag(), e = new CompoundTag();
        ContainerHelper.saveAllItems(t, template, provider);
        ContainerHelper.saveAllItems(s, stock,    provider);
        ContainerHelper.saveAllItems(c, cost,     provider);
        ContainerHelper.saveAllItems(e, earnings, provider);
        tag.put(NBT_TEMPLATE, t); tag.put(NBT_STOCK, s); tag.put(NBT_COST, c); tag.put(NBT_EARNINGS, e);
    }
    public void load(CompoundTag tag) {
        HolderLookup.Provider prov = (level != null) ? level.registryAccess() : RegistryAccess.EMPTY;
        load(tag, prov);
    }
    protected void saveAdditional(CompoundTag tag) {
        HolderLookup.Provider prov = (level != null) ? level.registryAccess() : RegistryAccess.EMPTY;
        saveAdditional(tag, prov);
    }

    // menu
    @Override public Component getDisplayName() { return Component.translatable("container." + DTEssentials.MODID + ".shop"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ShopMenu(ModMenus.SHOP_MENU.get(), id, inv, this);
    }
}

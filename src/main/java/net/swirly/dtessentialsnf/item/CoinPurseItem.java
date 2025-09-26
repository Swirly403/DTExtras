package net.swirly.dtessentialsnf.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

// If your registry lives elsewhere, change this import:
import net.swirly.dtessentialsnf.item.ModItems;

/**
 * Coin purse + coin helpers (base-9: C=1, S=9, G=81, P=729).
 * Balance stored via Data Components (CUSTOM_DATA) key "Balance".
 * Public API kept for compatibility with the rest of the mod.
 */
public class CoinPurseItem extends Item {

    private static final String NBT_BALANCE = "Balance";

    public CoinPurseItem(Properties props) {
        super(props.stacksTo(1)); // purse must not stack
    }

    /* ======================= Core balance (components) ======================= */

    /** Purse-only raw balance. */
    public static long getBalance(ItemStack purse) {
        if (purse == null || purse.isEmpty() || !(purse.getItem() instanceof CoinPurseItem)) return 0L;
        CustomData cd = purse.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (cd.isEmpty()) return 0L;
        long v = cd.getUnsafe().getLong(NBT_BALANCE);
        return Math.max(0L, v);
    }

    /** Purse-only raw setter. */
    public static void setBalance(ItemStack purse, long units) {
        if (purse == null || purse.isEmpty() || !(purse.getItem() instanceof CoinPurseItem)) return;
        long clamped = Math.max(0L, units);
        CustomData cd = purse.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = cd.copyTag();
        tag.putLong(NBT_BALANCE, clamped);
        purse.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static long safeAdd(long a, long b) {
        long r = a + b;
        if (((a ^ r) & (b ^ r)) < 0) return (b >= 0 ? Long.MAX_VALUE : Long.MIN_VALUE);
        return Math.max(0L, r);
    }

    /* ======================= Back-compat public API ======================= */

    /** Canonical units for any stack: purse->balance, coin->denom*count, other->0. */
    public static long getUnits(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0L;
        if (stack.getItem() instanceof CoinPurseItem) return getBalance(stack);
        return unitsOfCoins(stack);
    }

    /** Alias used elsewhere. */
    public static long unitsFor(ItemStack stack) { return getUnits(stack); }

    /** Back-compat: set purse units; no-op for coins/others. */
    public static void setUnits(ItemStack stack, long units) {
        if (stack != null && !stack.isEmpty() && stack.getItem() instanceof CoinPurseItem) {
            setBalance(stack, units);
        }
    }

    /** Back-compat: add to purse balance; no-op for coins/others. */
    public static void addUnits(ItemStack stack, long delta) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof CoinPurseItem)) return;
        setBalance(stack, safeAdd(getBalance(stack), delta));
    }

    /* ======================= Coins ======================= */

    public static boolean isCoin(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getItem() instanceof CoinPurseItem) return false;
        Item item = stack.getItem();
        return item == ModItems.COPPERCOIN.get()
                || item == ModItems.SILVERCOIN.get()
                || item == ModItems.GOLDCOIN.get()
                || item == ModItems.PLATINUMCOIN.get();
    }

    private static long unitValue(Item item) {
        if (item == ModItems.COPPERCOIN.get())   return 1L;
        if (item == ModItems.SILVERCOIN.get())   return 9L;
        if (item == ModItems.GOLDCOIN.get())     return 81L;
        if (item == ModItems.PLATINUMCOIN.get()) return 729L;
        return 0L;
    }

    /** Coin stack -> units (0 if not a coin). */
    private static long unitsOfCoins(ItemStack coinStack) {
        long per = unitValue(coinStack.getItem());
        return per <= 0 ? 0L : per * (long) coinStack.getCount();
    }

    /** Make the largest-denomination stack representing up to {@code units}. */
    public static ItemStack largestStackFor(long units, int maxCount) {
        if (units <= 0) return ItemStack.EMPTY;
        Item denom; long denomUnits;
        if (units >= 729) { denom = ModItems.PLATINUMCOIN.get(); denomUnits = 729L; }
        else if (units >= 81) { denom = ModItems.GOLDCOIN.get(); denomUnits = 81L; }
        else if (units >= 9) { denom = ModItems.SILVERCOIN.get(); denomUnits = 9L; }
        else { denom = ModItems.COPPERCOIN.get(); denomUnits = 1L; }

        int hardMax = new ItemStack(denom).getMaxStackSize();
        int cap = Math.min(maxCount <= 0 ? hardMax : maxCount, hardMax);
        int count = (int)Math.min(units / denomUnits, (long)cap);
        return count <= 0 ? ItemStack.EMPTY : new ItemStack(denom, count);
    }

    /* ======================= Inventory helpers ======================= */

    public static ItemStack findFirstPurse(Inventory inv) {
        if (inv == null) return ItemStack.EMPTY;
        for (ItemStack s : inv.items)   if (!s.isEmpty() && s.getItem() instanceof CoinPurseItem) return s;
        for (ItemStack s : inv.offhand) if (!s.isEmpty() && s.getItem() instanceof CoinPurseItem) return s;
        for (ItemStack s : inv.armor)   if (!s.isEmpty() && s.getItem() instanceof CoinPurseItem) return s;
        return ItemStack.EMPTY;
    }

    /* ======================= Server-side transfers ======================= */

    public static void depositAllFromInventory(ItemStack purse, ServerPlayer sp) {
        if (sp == null || sp.level().isClientSide) return;
        long bal = getBalance(purse);

        var items = sp.getInventory().items;
        for (int i = 0; i < items.size(); i++) {
            ItemStack st = items.get(i);
            if (isCoin(st)) {
                bal = safeAdd(bal, unitsOfCoins(st));
                items.set(i, ItemStack.EMPTY);
            }
        }
        var offhands = sp.getInventory().offhand;
        for (int i = 0; i < offhands.size(); i++) {
            ItemStack st = offhands.get(i);
            if (isCoin(st)) {
                bal = safeAdd(bal, unitsOfCoins(st));
                offhands.set(i, ItemStack.EMPTY);
            }
        }

        setBalance(purse, bal);
        broadcast(sp);
    }

    public static void withdrawExactUnits(ItemStack purse, ServerPlayer sp, long wantUnits) {
        if (sp == null || sp.level().isClientSide || !(purse.getItem() instanceof CoinPurseItem)) return;
        long have = getBalance(purse);
        if (wantUnits <= 0 || have <= 0) return;
        long pay = Math.min(wantUnits, have);

        while (pay > 0) {
            ItemStack stack = largestStackFor(pay, 64);
            if (stack.isEmpty()) break;
            long used = getUnits(stack);
            boolean inserted = sp.getInventory().add(stack.copy());
            if (!inserted) sp.drop(stack, false);
            pay -= used;
            have -= used;
        }

        setBalance(purse, Math.max(0L, have));
        broadcast(sp);
    }

    public static void withdrawAll(ItemStack purse, ServerPlayer sp) {
        if (sp == null || sp.level().isClientSide || !(purse.getItem() instanceof CoinPurseItem)) return;
        long have = getBalance(purse);
        if (have <= 0) return;

        while (have > 0) {
            ItemStack stack = largestStackFor(have, 64);
            if (stack.isEmpty()) break;
            long used = getUnits(stack);
            boolean inserted = sp.getInventory().add(stack.copy());
            if (!inserted) sp.drop(stack, false);
            have -= used;
        }

        setBalance(purse, Math.max(0L, have));
        broadcast(sp);
    }

    public static void withdrawOneStack(ItemStack purse, ServerPlayer sp) {
        if (sp == null || sp.level().isClientSide || !(purse.getItem() instanceof CoinPurseItem)) return;
        long have = getBalance(purse);
        if (have <= 0) return;

        ItemStack stack = largestStackFor(have, 64);
        if (stack.isEmpty()) return;

        long used = getUnits(stack);
        boolean inserted = sp.getInventory().add(stack.copy());
        if (!inserted) sp.drop(stack, false);

        setBalance(purse, Math.max(0L, have - used));
        broadcast(sp);
    }

    /* ======================= Tooltip ======================= */

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        if (!(stack.getItem() instanceof CoinPurseItem)) return;
        long u = getBalance(stack);
        long p = u / 729; u -= p * 729;
        long g = u / 81;  u -= g * 81;
        long s = u / 9;   u -= s * 9;
        long c = u;

        if (p == 0 && g == 0 && s == 0 && c == 0) {
            lines.add(Component.literal("Balance: 0C"));
        } else {
            StringBuilder sb = new StringBuilder("Balance: ");
            if (p > 0) sb.append(p).append("P ");
            if (g > 0) sb.append(g).append("G ");
            if (s > 0) sb.append(s).append("S ");
            if (c > 0) sb.append(c).append("C");
            lines.add(Component.literal(sb.toString().trim()));
        }
    }

    /* ======================= Sync helpers ======================= */

    private static void broadcast(ServerPlayer sp) {
        if (sp == null) return;
        sp.getInventory().setChanged();
        AbstractContainerMenu menu = sp.containerMenu;
        if (menu != null) menu.broadcastChanges();
        if (sp.inventoryMenu != null) sp.inventoryMenu.broadcastChanges();
    }
}

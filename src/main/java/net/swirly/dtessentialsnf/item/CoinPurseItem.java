package net.swirly.dtessentialsnf.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

public class CoinPurseItem extends Item {
    // Purse keys
    private static final String NBT_UNITS = "Units";                       // purse balance (copper units)
    private static final String NBT_NO_COLLECT_UNTIL = "PurseNoCollectUntil"; // purse-wide cooldown
    // Per-coin-stack key for ignore window (optional but we keep it)
    public static final String NBT_IGNORE_UNTIL = "PurseIgnoreUntil";

    // Timings (ticks)
    public static final int IGNORE_TICKS_AFTER_WITHDRAW = 200; // 10s
    public static final int PURSE_COOLDOWN_AFTER_WITHDRAW = 40; // 2s

    // Denominations (edit ratios to taste)
    public static final long COPPER = 1;
    public static final long SILVER = 100 * COPPER;
    public static final long GOLD = 100 * SILVER;
    public static final long PLATINUM = 100 * GOLD;

    public CoinPurseItem(Properties props) { super(props); }

    // ----- coin helpers -----
    public static boolean isCoin(ItemStack s) {
        return s.is(ModItems.COPPERCOIN.get())
                || s.is(ModItems.SILVERCOIN.get())
                || s.is(ModItems.GOLDCOIN.get())
                || s.is(ModItems.PLATINUMCOIN.get());
    }

    public static long unitsFor(ItemStack s) {
        if (s.isEmpty()) return 0;
        if (s.is(ModItems.COPPERCOIN.get()))   return COPPER   * s.getCount();
        if (s.is(ModItems.SILVERCOIN.get()))   return SILVER   * s.getCount();
        if (s.is(ModItems.GOLDCOIN.get()))     return GOLD     * s.getCount();
        if (s.is(ModItems.PLATINUMCOIN.get())) return PLATINUM * s.getCount();
        return 0;
    }

    public static ItemStack makeStackFromUnitsHighest(long remainingUnits, int maxCount) {
        if (remainingUnits >= PLATINUM) return new ItemStack(ModItems.PLATINUMCOIN.get(), (int)Math.min(remainingUnits / PLATINUM, maxCount));
        if (remainingUnits >= GOLD)     return new ItemStack(ModItems.GOLDCOIN.get(),     (int)Math.min(remainingUnits / GOLD,     maxCount));
        if (remainingUnits >= SILVER)   return new ItemStack(ModItems.SILVERCOIN.get(),   (int)Math.min(remainingUnits / SILVER,   maxCount));
        if (remainingUnits >= COPPER)   return new ItemStack(ModItems.COPPERCOIN.get(),   (int)Math.min(remainingUnits / COPPER,   maxCount));
        return ItemStack.EMPTY;
    }

    public static ItemStack findFirstPurse(Inventory inv) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (it.getItem() instanceof CoinPurseItem) return it;
        }
        return ItemStack.EMPTY;
    }

    // ----- purse data (components) -----
    public static long getUnits(ItemStack purse) {
        CustomData data = purse.get(DataComponents.CUSTOM_DATA);
        if (data == null) return 0L;
        CompoundTag tag = data.copyTag();
        return tag.getLong(NBT_UNITS);
    }

    public static void setUnits(ItemStack purse, long units) {
        // Never remove the whole component; preserve other fields like cooldown.
        CustomData.update(DataComponents.CUSTOM_DATA, purse, (CompoundTag tag) -> {
            tag.putLong(NBT_UNITS, Math.max(0L, units));
        });
    }

    public static void addUnits(ItemStack purse, long add) {
        if (add <= 0) return;
        setUnits(purse, getUnits(purse) + add);
    }

    private static void setPurseCooldown(ItemStack purse, long now, int ticks) {
        CustomData.update(DataComponents.CUSTOM_DATA, purse, (CompoundTag tag) -> {
            tag.putLong(NBT_NO_COLLECT_UNTIL, now + ticks);
        });
    }

    public static long getPurseNoCollectUntil(ItemStack purse) {
        CustomData data = purse.get(DataComponents.CUSTOM_DATA);
        if (data == null) return 0L;
        CompoundTag tag = data.copyTag();
        return tag.getLong(NBT_NO_COLLECT_UNTIL);
    }

    private static void markStackIgnore(ItemStack stack, long now) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, (CompoundTag tag) ->
                tag.putLong(NBT_IGNORE_UNTIL, now + IGNORE_TICKS_AFTER_WITHDRAW));
    }

    // ----- withdraw helpers (SERVER-SIDE) -----
    public static boolean withdrawOneStack(ItemStack purse, Player player) {
        long units = getUnits(purse);
        if (units <= 0) return false;

        ItemStack out = makeStackFromUnitsHighest(units, 64);
        if (out.isEmpty()) return false;

        long spent = unitsFor(out);
        long now = player.level().getGameTime();

        // protect withdrawn stacks + pause collector briefly
        markStackIgnore(out, now);
        setPurseCooldown(purse, now, PURSE_COOLDOWN_AFTER_WITHDRAW);

        if (!player.getInventory().add(out.copy())) player.drop(out.copy(), false);
        setUnits(purse, units - spent);

        if (player instanceof ServerPlayer sp) {
            sp.awardStat(Stats.ITEM_USED.get(purse.getItem()));
            sp.displayClientMessage(Component.literal("Withdrew " + out.getCount() + " " + out.getHoverName().getString() + "."), true);
        }
        return true;
    }

    public static boolean withdrawAll(ItemStack purse, Player player) {
        long units = getUnits(purse);
        if (units <= 0) return false;

        long remaining = units;
        long now = player.level().getGameTime();
        boolean any = false;
        while (remaining > 0) {
            ItemStack out = makeStackFromUnitsHighest(remaining, 64);
            if (out.isEmpty()) break;
            long spent = unitsFor(out);
            markStackIgnore(out, now);
            if (!player.getInventory().add(out.copy())) player.drop(out.copy(), false);
            remaining -= spent;
            any = true;
        }
        if (any) {
            setPurseCooldown(purse, now, PURSE_COOLDOWN_AFTER_WITHDRAW);
            setUnits(purse, 0);
            if (player instanceof ServerPlayer sp) {
                sp.awardStat(Stats.ITEM_USED.get(purse.getItem()));
                sp.displayClientMessage(Component.literal("Withdrew all coins from the purse."), true);
            }
        }
        return any;
    }

    // In-hand use (still supported)
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack purse = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.pass(purse);
        boolean ok = player.isShiftKeyDown() ? withdrawAll(purse, player) : withdrawOneStack(purse, player);
        return ok ? InteractionResultHolder.sidedSuccess(purse, level.isClientSide) : InteractionResultHolder.fail(purse);
    }


    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        long u = getUnits(stack);
        long platinum = u / PLATINUM; u %= PLATINUM;
        long gold     = u / GOLD;     u %= GOLD;
        long silver   = u / SILVER;   u %= SILVER;
        long copper   = u / COPPER;

        tooltip.add(Component.literal("Balance:").withStyle(ChatFormatting.GRAY));
        if (platinum > 0) tooltip.add(Component.literal("  " + platinum + " Platinum").withStyle(ChatFormatting.AQUA));
        if (gold > 0)     tooltip.add(Component.literal("  " + gold + " Gold").withStyle(ChatFormatting.GOLD));
        if (silver > 0)   tooltip.add(Component.literal("  " + silver + " Silver").withStyle(ChatFormatting.WHITE));
        if (copper > 0 || (platinum==0 && gold==0 && silver==0))
            tooltip.add(Component.literal("  " + copper + " Copper").withStyle(ChatFormatting.DARK_RED));
        tooltip.add(Component.literal("Right-click: withdraw one stack").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal("Shift+Right-click: withdraw ALL").withStyle(ChatFormatting.DARK_GRAY));
    }
}

package net.swirly.dtessentialsnf.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.swirly.dtessentialsnf.tags.ModItemTags;

import java.util.List;

/** Purse balance in CUSTOM_DATA (MC 1.21).
 *  Denoms (base-9): C=1, S=9, G=81, P=729.
 */
public class CoinPurseItem extends Item {
    private static final String NBT_UNITS = "PurseUnits";
    // base-9 values
    private static final long COPPER_VAL   = 1L;
    private static final long SILVER_VAL   = 9L;          // 9 copper
    private static final long GOLD_VAL     = 81L;         // 9 silver
    private static final long PLATINUM_VAL = 729L;        // 9 gold

    public CoinPurseItem(Properties props) { super(props); }

    @Override public boolean isFoil(ItemStack stack) { return false; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        // No RMB behavior; keys/packets drive actions.
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    // 1.21 tooltip signature
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        long u = getUnits(stack);
        tip.add(Component.literal("Balance: " + u + "u").withStyle(ChatFormatting.GRAY));

        // breakdown in base-9: P(729), G(81), S(9), C(1)
        long p = u / PLATINUM_VAL; u %= PLATINUM_VAL;
        long g = u / GOLD_VAL;     u %= GOLD_VAL;
        long s = u / SILVER_VAL;   u %= SILVER_VAL;
        long c = u;

        tip.add(Component.literal(
                        "  Platinum: " + p + "  Gold: " + g + "  Silver: " + s + "  Copper: " + c)
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    /* ---------- coin recognition ---------- */
    public static boolean isCoin(ItemStack s) {
        if (s.isEmpty()) return false;
        if (s.is(ModItemTags.COINS)) return true;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
        return id != null && id.getPath().contains("coin");
    }

    public static long unitsFor(ItemStack coin) {
        if (coin.isEmpty()) return 0;
        if (coin.is(ModItemTags.PLATINUM_COINS)) return PLATINUM_VAL * coin.getCount();
        if (coin.is(ModItemTags.GOLD_COINS))     return GOLD_VAL     * coin.getCount();
        if (coin.is(ModItemTags.SILVER_COINS))   return SILVER_VAL   * coin.getCount();
        if (coin.is(ModItemTags.COPPER_COINS))   return COPPER_VAL   * coin.getCount();

        // fallback by registry id (still base-9)
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(coin.getItem());
        if (id != null) {
            String p = id.getPath().toLowerCase();
            if (p.contains("platinum")) return PLATINUM_VAL * coin.getCount();
            if (p.contains("gold"))     return GOLD_VAL     * coin.getCount();
            if (p.contains("silver"))   return SILVER_VAL   * coin.getCount();
            if (p.contains("copper"))   return COPPER_VAL   * coin.getCount();
        }
        return 0;
    }

    /* ---------- storage (CUSTOM_DATA) ---------- */
    public static long getUnits(ItemStack purse) {
        CustomData cd = purse.get(DataComponents.CUSTOM_DATA);
        return (cd == null) ? 0L : cd.copyTag().getLong(NBT_UNITS);
    }
    public static void setUnits(ItemStack purse, long units) {
        units = Math.max(0L, units);
        CompoundTag tag = purse.get(DataComponents.CUSTOM_DATA) == null
                ? new CompoundTag()
                : purse.get(DataComponents.CUSTOM_DATA).copyTag();
        tag.putLong(NBT_UNITS, units);
        purse.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
    public static void addUnits(ItemStack purse, long add) {
        if (add > 0) setUnits(purse, getUnits(purse) + add);
    }

    /* ---------- minting helpers (tags first, registry fallback) ---------- */
    private static Item firstFromTagOrRegistry(net.minecraft.tags.TagKey<Item> tag, String idContains) {
        var opt = BuiltInRegistries.ITEM.getTag(tag);
        if (opt.isPresent()) for (Holder<Item> h : opt.get()) return h.value();
        for (Item it : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(it);
            if (id != null && id.getPath().toLowerCase().contains(idContains)) return it;
        }
        return Items.AIR;
    }

    /** Largest stack (<= maxStack) that fits in 'units' using base-9 values. */
    public static ItemStack largestStackFor(long units, int maxStack) {
        if (units <= 0) return ItemStack.EMPTY;

        Item coin; long denom;
        if (units >= PLATINUM_VAL) { coin = firstFromTagOrRegistry(ModItemTags.PLATINUM_COINS, "platinum_coin"); denom = PLATINUM_VAL; }
        else if (units >= GOLD_VAL){ coin = firstFromTagOrRegistry(ModItemTags.GOLD_COINS,     "gold_coin");     denom = GOLD_VAL; }
        else if (units >= SILVER_VAL){ coin = firstFromTagOrRegistry(ModItemTags.SILVER_COINS,"silver_coin");   denom = SILVER_VAL; }
        else { coin = firstFromTagOrRegistry(ModItemTags.COPPER_COINS, "copper_coin"); denom = COPPER_VAL; }

        if (coin == Items.AIR) return ItemStack.EMPTY;
        long count = Math.min((long) maxStack, units / denom);
        return count <= 0 ? ItemStack.EMPTY : new ItemStack(coin, (int) count);
    }

    /* ---------- inventory helpers ---------- */
    public static ItemStack findFirstPurse(Inventory inv) {
        for (int i = 0; i < inv.items.size(); i++)  if (inv.items.get(i).getItem()  instanceof CoinPurseItem) return inv.items.get(i);
        for (int i = 0; i < inv.offhand.size(); i++)if (inv.offhand.get(i).getItem() instanceof CoinPurseItem) return inv.offhand.get(i);
        return ItemStack.EMPTY;
    }

    public static long depositAllFromInventory(ItemStack purse, Player p) {
        long added = 0; var inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++)  { ItemStack s = inv.items.get(i);  long u = unitsFor(s); if (u > 0) { added += u; inv.items.set(i, ItemStack.EMPTY); } }
        for (int i = 0; i < inv.offhand.size(); i++){ ItemStack s = inv.offhand.get(i);long u = unitsFor(s); if (u > 0) { added += u; inv.offhand.set(i, ItemStack.EMPTY); } }
        if (added > 0) addUnits(purse, added);
        return added;
    }

    public static void withdrawOneStack(ItemStack purse, Player p) {
        long u = getUnits(purse); if (u <= 0) return;
        ItemStack out = largestStackFor(u, 64); if (out.isEmpty()) return;
        setUnits(purse, u - unitsFor(out));
        if (!p.getInventory().add(out)) p.drop(out, false);
    }

    public static void withdrawAll(ItemStack purse, Player p) {
        long u = getUnits(purse); if (u <= 0) return;
        while (u > 0) {
            ItemStack out = largestStackFor(u, 64); if (out.isEmpty()) break;
            long spent = unitsFor(out); u -= spent;
            if (!p.getInventory().add(out)) p.drop(out, false);
        }
        setUnits(purse, 0);
    }
}

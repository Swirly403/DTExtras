package net.swirly.dtessentialsnf.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.swirly.dtessentialsnf.block.ShopBlock;
import net.swirly.dtessentialsnf.block.ShopBlockCreative;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;
import net.swirly.dtessentialsnf.item.ModItems;

public class ShopRenderer implements BlockEntityRenderer<ShopBlockEntity> {

    // Hovering template item
    private static final float ITEM_Y      = 0.52f;
    private static final float ITEM_SCALE  = 0.90f;

    // Overlay (icons + numbers)
    private static final float TEXT_SCALE      = 0.0105f;
    private static final float TEXT_Y_OFF      = -0.25f;
    private static final float TEXT_X_OFF      = -0.05f;  // <--- shift whole overlay a bit LEFT
    private static final float Z_BIAS          = 0.501f;
    private static final float SIGN_ROLL_DEG   = -22.5f;
    private static final float YAW_OFFSET_DEG  = 0f;
    private static final float ICON_SCALE      = 0.2f;    // your chosen size
    private static final float ICON_SPACING    = 0.40f;   // default spacing for groups
    private static final float ICON_TEXT_GAP   = 0.12f;

    @Override
    public void render(ShopBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        // --- Hovering template item ---
        ItemStack tmpl = getTemplate(be);
        if (!tmpl.isEmpty()) {
            pose.pushPose();
            float t = ((Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0) + pt);
            pose.translate(0.5, ITEM_Y, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees((t % 360f) * 2.0f));
            pose.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            ItemRenderer ir = Minecraft.getInstance().getItemRenderer();
            ir.renderStatic(tmpl, ItemDisplayContext.GROUND, light, overlay, pose, buf, be.getLevel(), 0);
            pose.popPose();
        }

        Direction facing = resolveFacing(be.getBlockState());
        float yaw = switch (facing) {
            case NORTH -> 180f;
            case SOUTH ->   0f;
            case WEST  ->  90f;
            case EAST  -> -90f;
            default    ->   0f;
        } + YAW_OFFSET_DEG;
        // keep the E/W correction if that matched your original regular-shop orientation
        if (facing == Direction.EAST || facing == Direction.WEST) { yaw += 180f; }

        pose.pushPose();
        pose.translate(0.5, 0.5 + TEXT_Y_OFF, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(SIGN_ROLL_DEG));
        pose.translate(0.0, 0.0, Z_BIAS);
        pose.translate(TEXT_X_OFF, 0.0, 0.0); // <--- nudge left in local sign space

        ItemRenderer ir2 = Minecraft.getInstance().getItemRenderer();
        Font font = Minecraft.getInstance().font;

        // If cost has non-coin items: render those icons + numbers
        var nonCoins = aggregateNonCoinCosts(be);
        if (!nonCoins.isEmpty()) {
            int count = nonCoins.size();
            float totalWidth = (count - 1) * ICON_SPACING;
            int idx = 0;
            var it = nonCoins.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                ItemStack icon = new ItemStack(e.getKey());
                int amt = e.getValue();
                float xoff = -totalWidth / 2f + (idx * ICON_SPACING);

                // icon in FIXED (item-frame style)
                pose.pushPose();
                pose.translate(xoff, 0, 0);
                pose.scale(ICON_SCALE, ICON_SCALE, ICON_SCALE);
                ir2.renderStatic(icon, ItemDisplayContext.FIXED, light, overlay, pose, buf, be.getLevel(), 0);
                pose.popPose();

                // number to the RIGHT
                pose.pushPose();
                pose.translate(xoff + ICON_TEXT_GAP, 0, 0);
                pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
                String label = Integer.toString(amt);
                int w = font.width(label);
                font.drawInBatch(label, -w/2f, 2f, 0xFFFFFF, false, pose.last().pose(), buf, Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
                pose.popPose();

                idx++;
            }
            pose.popPose();
            return;
        }

        // Coin cost: show coin ICONS + numbers (tight spacing when exactly two groups)
        long units = computePriceUnits(be);
        if (units > 0) {
            long P = units / 729; units %= 729;
            long G = units / 81;  units %= 81;
            long S = units / 9;   long C = units % 9;

            java.util.ArrayList<java.util.AbstractMap.SimpleEntry<ItemStack, Long>> coins = new java.util.ArrayList<>();
            if (P > 0) coins.add(new java.util.AbstractMap.SimpleEntry<>(new ItemStack(ModItems.PLATINUMCOIN.get()), P));
            if (G > 0) coins.add(new java.util.AbstractMap.SimpleEntry<>(new ItemStack(ModItems.GOLDCOIN.get()), G));
            if (S > 0) coins.add(new java.util.AbstractMap.SimpleEntry<>(new ItemStack(ModItems.SILVERCOIN.get()), S));
            if (C > 0) coins.add(new java.util.AbstractMap.SimpleEntry<>(new ItemStack(ModItems.COPPERCOIN.get()), C));

            int count = coins.size();
            float spacing = (count == 2) ? 0.28f : (count <= 1 ? 0.0f : 0.40f);
            float totalWidth = (count - 1) * spacing;

            for (int i = 0; i < count; i++) {
                var entry = coins.get(i);
                ItemStack coinIcon = entry.getKey();
                String numStr = Long.toString(entry.getValue());
                float xoff = -totalWidth / 2f + (i * spacing);

                // icon in FIXED
                pose.pushPose();
                pose.translate(xoff, 0, 0);
                pose.scale(ICON_SCALE, ICON_SCALE, ICON_SCALE);
                ir2.renderStatic(coinIcon, ItemDisplayContext.FIXED, light, overlay, pose, buf, be.getLevel(), 0);
                pose.popPose();

                // number to the RIGHT
                pose.pushPose();
                pose.translate(xoff + ICON_TEXT_GAP, 0, 0);
                pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
                int w = font.width(numStr);
                font.drawInBatch(numStr, -w/2f, 2f, 0xFFFFFF, false, pose.last().pose(), buf, Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
                pose.popPose();
            }
        }

        pose.popPose();
    }

    // -------- helpers --------

    private static ItemStack getTemplate(ShopBlockEntity be) {
        try { ItemStack s = be.getRenderTemplate(); if (s != null) return s; } catch (Throwable ignored) {}
        try { var t = be.templateSlots(); if (t != null && !t.isEmpty()) return t.get(0); } catch (Throwable ignored) {}
        return ItemStack.EMPTY;
    }

    private static java.util.LinkedHashMap<net.minecraft.world.item.Item, Integer> aggregateNonCoinCosts(ShopBlockEntity be) {
        java.util.LinkedHashMap<net.minecraft.world.item.Item, Integer> map = new java.util.LinkedHashMap<>();
        java.util.List<ItemStack> cost;
        try { cost = be.costSlots(); } catch (Throwable t) { return map; }
        if (cost == null) return map;
        for (ItemStack s : cost) {
            if (s == null || s.isEmpty()) continue;
            if (net.swirly.dtessentialsnf.item.CoinPurseItem.isCoin(s)) continue;
            map.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        return map;
    }

    private static long computePriceUnits(ShopBlockEntity be) {
        java.util.List<ItemStack> cost;
        try { cost = be.costSlots(); } catch (Throwable t) { return 0L; }
        if (cost == null) return 0L;
        long total = 0L;
        for (ItemStack s : cost) {
            if (s == null || s.isEmpty()) continue;
            var it = s.getItem();
            if (it == ModItems.COPPERCOIN.get())        total += 1L   * s.getCount();
            else if (it == ModItems.SILVERCOIN.get())   total += 9L   * s.getCount();
            else if (it == ModItems.GOLDCOIN.get())     total += 81L  * s.getCount();
            else if (it == ModItems.PLATINUMCOIN.get()) total += 729L * s.getCount();
        }
        return total;
    }

    private static Property<Direction> facingProp(BlockState state) {
        if (state.hasProperty(ShopBlock.FACING)) return ShopBlock.FACING;
        if (state.hasProperty(ShopBlockCreative.FACING)) return ShopBlockCreative.FACING;
        return null;
    }

    private static Direction resolveFacing(BlockState state) {
        var prop = facingProp(state);
        return (prop != null) ? state.getValue((Property<Direction>)prop) : Direction.NORTH;
    }
}

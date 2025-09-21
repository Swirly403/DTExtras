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

public final class ShopRenderer implements BlockEntityRenderer<ShopBlockEntity> {

    // ----- layout -----
    private static final float FLOAT_Y          = 0.52f;
    private static final float FLOAT_SCALE      = 0.90f;

    private static final float FACE_ROLL_DEG    = -22.5f;
    private static final float FACE_Z_BIAS      = 0.501f;   // slightly in front of face
    private static final float FACE_Y_OFF       = -0.25f;
    private static final float FACE_X_OFF       = -0.05f;
    private static final float YAW_OFFSET_DEG   = 0f;

    // non-coin (item-frame style) row
    private static final float NC_ICON_SCALE    = 0.20f;    // FIXED uses real model; keep near 1
    private static final float NC_ICON_SPACING  = 0.32f;    // distance between adjacent items
    private static final float NC_COUNT_GAP     = 0.08f;    // text gap from icon
    private static final int   NC_MAX           = 3;

    // coin row (flat GUI icons + counts)
    private static final float CO_ICON_SCALE    = 0.20f;
    private static final float CO_ICON_SPACING  = 0.40f;
    private static final float CO_COUNT_GAP     = 0.12f;

    // text scale
    private static final float TEXT_SCALE       = 0.0105f;

    @Override
    public void render(ShopBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        // --- floating template item ---
        ItemStack tmpl = getTemplate(be);
        if (!tmpl.isEmpty()) {
            pose.pushPose();
            float t = ((Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0) + pt);
            pose.translate(0.5, FLOAT_Y, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees((t % 360f) * 2.0f));
            pose.scale(FLOAT_SCALE, FLOAT_SCALE, FLOAT_SCALE);
            Minecraft.getInstance().getItemRenderer()
                    .renderStatic(tmpl, ItemDisplayContext.GROUND, light, overlay, pose, buf, be.getLevel(), 0);
            pose.popPose();
        }

        // --- overlay root anchored to the block face front ---
        Direction facing = resolveFacing(be.getBlockState());
        float yaw = switch (facing) {
            case NORTH -> 180f;
            case SOUTH ->   0f;
            case WEST  ->  90f;
            case EAST  -> -90f;
            default    ->   0f;
        } + YAW_OFFSET_DEG;
        // regular shop in your zip used this E/W correction
        if (facing == Direction.EAST || facing == Direction.WEST) { yaw += 180f; }

        pose.pushPose();
        pose.translate(0.5, 0.5 + FACE_Y_OFF, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(FACE_ROLL_DEG));
        pose.translate(0.0, 0.0, FACE_Z_BIAS);
        pose.translate(FACE_X_OFF, 0.0, 0.0);

        ItemRenderer ir = Minecraft.getInstance().getItemRenderer();
        Font font = Minecraft.getInstance().font;

        // ---- NON-COIN COSTS (render like items in an item frame) ----
        var nonCoins = aggregateNonCoinCosts(be); // Item -> total count
        if (!nonCoins.isEmpty()) {
            int shown = Math.min(NC_MAX, nonCoins.size());
            float totalWidth = (shown - 1) * NC_ICON_SPACING;

            int idx = 0;
            for (var e : nonCoins.entrySet()) {
                if (idx >= shown) break;
                ItemStack icon = new ItemStack(e.getKey(), 1);
                int amt = e.getValue();

                float x = -totalWidth / 2f + (idx * NC_ICON_SPACING);

                // item rendered with FIXED transform (item-frame style, flat on face)
                pose.pushPose();
                pose.translate(x, 0.0, 0.0);
                pose.scale(NC_ICON_SCALE, NC_ICON_SCALE, NC_ICON_SCALE);
                ir.renderStatic(icon, ItemDisplayContext.FIXED, light, overlay, pose, buf, be.getLevel(), 0);
                pose.popPose();

                // amount text to the right of the icon
                pose.pushPose();
                pose.translate(x + NC_COUNT_GAP, 0.0, 0.0);
                pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
                font.drawInBatch("x" + amt, 0, 0, 0xFFFFFFFF, false, pose.last().pose(), buf, Font.DisplayMode.NORMAL, 0, light);
                pose.popPose();

                idx++;
            }
        }

        // ---- COIN COSTS (flat icons + counts) ----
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
            float totalWidth = (count - 1) * CO_ICON_SPACING;

            for (int i = 0; i < count; i++) {
                var pair = coins.get(i);
                float x = -totalWidth / 2f + (i * CO_ICON_SPACING);

                pose.pushPose();
                pose.translate(x, 0.0, 0.0);
                pose.scale(CO_ICON_SCALE, CO_ICON_SCALE, CO_ICON_SCALE);
                ir.renderStatic(pair.getKey(), ItemDisplayContext.GUI, light, overlay, pose, buf, be.getLevel(), 0);
                pose.popPose();

                pose.pushPose();
                pose.translate(x + CO_COUNT_GAP, 0.0, 0.0);
                pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
                font.drawInBatch("x" + pair.getValue(), 0, 0, 0xFFFFFFFF, false, pose.last().pose(), buf, Font.DisplayMode.NORMAL, 0, light);
                pose.popPose();
            }
        }

        pose.popPose(); // overlay root
    }

    // ---------- helpers ----------

    ItemStack getTemplate(ShopBlockEntity be) {
        try { ItemStack s = be.getRenderTemplate(); if (s != null) return s; } catch (Throwable ignored) {}
        try { var t = be.templateSlots(); if (t != null && !t.isEmpty()) return t.get(0); } catch (Throwable ignored) {}
        return ItemStack.EMPTY;
    }

    private static java.util.LinkedHashMap<net.minecraft.world.item.Item, Integer>
    aggregateNonCoinCosts(ShopBlockEntity be) {
        var map = new java.util.LinkedHashMap<net.minecraft.world.item.Item, Integer>();
        try {
            var list = be.costSlots();
            if (list != null) {
                for (ItemStack s : list) {
                    if (s == null || s.isEmpty()) continue;
                    if (isCoin(s)) continue;
                    map.merge(s.getItem(), s.getCount(), Integer::sum);
                }
            }
        } catch (Throwable ignored) {}
        return map;
    }

    private static boolean isCoin(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        var it = s.getItem();
        return it == ModItems.COPPERCOIN.get() || it == ModItems.SILVERCOIN.get()
                || it == ModItems.GOLDCOIN.get()   || it == ModItems.PLATINUMCOIN.get();
    }

    private static long computePriceUnits(ShopBlockEntity be) {
        long total = 0L;
        try {
            var list = be.costSlots();
            if (list != null) {
                for (ItemStack s : list) {
                    if (s == null || s.isEmpty()) continue;
                    var it = s.getItem();
                    if (it == ModItems.COPPERCOIN.get())        total += 1L   * s.getCount();
                    else if (it == ModItems.SILVERCOIN.get())   total += 9L   * s.getCount();
                    else if (it == ModItems.GOLDCOIN.get())     total += 81L  * s.getCount();
                    else if (it == ModItems.PLATINUMCOIN.get()) total += 729L * s.getCount();
                }
            }
        } catch (Throwable ignored) {}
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

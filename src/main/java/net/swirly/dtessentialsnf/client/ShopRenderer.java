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

    // Hovering item
    private static final float ITEM_Y      = 0.47f;
    private static final float ITEM_SCALE  = 0.90f;

    // Cost text (capitalized units P/G/S/C)
    private static final float TEXT_SCALE    = 0.0105f;
    private static final float TEXT_Y_OFF    = -0.25f;  // adjust up/down to taste
    private static final float Z_BIAS        = 0.501f;  // nudge out from face
    private static final float SIGN_ROLL_DEG = -22.5f;
    private static final float YAW_OFFSET_DEG = 0f;     // regular shop offset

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

        // --- Price overlay ---
        long units = computePrice(be);
        if (units <= 0) return;

        Direction facing = resolveFacing(be.getBlockState());
        float yaw = switch (facing) {
            case NORTH -> 180f;
            case SOUTH ->   0f;
            case WEST  ->  90f;
            case EAST  -> -90f;
            default    ->   0f;
        } + YAW_OFFSET_DEG;

        // Fix: E/W faces were reversed relative to model rotation
        if (facing == Direction.EAST || facing == Direction.WEST) {
            yaw += 180f;
        }

        String price = formatUnits(units);
        Font font = Minecraft.getInstance().font;

        pose.pushPose();
        pose.translate(0.5, 0.5 + TEXT_Y_OFF, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));            // face front
        pose.mulPose(Axis.XP.rotationDegrees(SIGN_ROLL_DEG));  // match sign tilt
        pose.translate(0.0, 0.0, Z_BIAS);                      // sit on face
        pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);

        int w = font.width(price);
        font.drawInBatch(price, -w / 2f, 0f, 0xFFFFFF, false,
                pose.last().pose(), buf, Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
        pose.popPose();
    }

    // -------- helpers --------

    private static ItemStack getTemplate(ShopBlockEntity be) {
        try { ItemStack s = be.getRenderTemplate(); if (s != null) return s; } catch (Throwable ignored) {}
        try { var t = be.templateSlots(); if (t != null && !t.isEmpty()) return t.get(0); } catch (Throwable ignored) {}
        return ItemStack.EMPTY;
    }

    // Copper=1, Silver=9, Gold=81, Platinum=729
    private static long computePrice(ShopBlockEntity be) {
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

    private static String formatUnits(long u) {
        if (u <= 0) return "0C";
        long P = u / 729; u %= 729;
        long G = u / 81;  u %= 81;
        long S = u / 9;   long C = u % 9;
        StringBuilder sb = new StringBuilder();
        if (P > 0) sb.append(P).append("P ");
        if (G > 0) sb.append(G).append("G ");
        if (S > 0) sb.append(S).append("S ");
        if (C > 0 || sb.length() == 0) sb.append(C).append("C");
        return sb.toString().trim();
    }

    /** Pulls FACING from either regular or creative shop block */
    private static Direction resolveFacing(BlockState state) {
        Property<Direction> prop = null;
        if (state.hasProperty(ShopBlock.FACING)) prop = ShopBlock.FACING;
        else if (state.hasProperty(ShopBlockCreative.FACING)) prop = ShopBlockCreative.FACING;
        return (prop != null) ? state.getValue(prop) : Direction.NORTH;
    }
}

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
import net.swirly.dtessentialsnf.block.ShopBlock;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;
import net.swirly.dtessentialsnf.item.ModItems;

public class ShopRenderer implements BlockEntityRenderer<ShopBlockEntity> {

    private static final float ITEM_Y      = 0.47f;
    private static final float ITEM_SCALE  = 0.90f;

    private static final float TEXT_SCALE  = 0.0105f;
    private static final float TEXT_Y_OFF  = -0.25f;
    private static final float Z_BIAS      = 0.501f;   // push outward from face

    // Match your model’s sign tilt (Blockbench JSON had rotation: {"angle": -22.5, "axis": "z"})
    private static final float SIGN_ROLL_DEG = -22.5f;

    @Override
    public void render(ShopBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        // --- hovering template item (unchanged) ---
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

        // --- price overlay (angled like the sign) ---
        long units = computePriceUnitsFromCost(be);
        if (units <= 0) return;

        Direction facing = be.getBlockState().getValue(ShopBlock.FACING);
        float yaw = switch (facing) {
            case NORTH -> 180f;
            case SOUTH ->   0f;
            case WEST  ->  90f;
            case EAST  -> -90f;
            default    ->   0f;
        } + 180f; // face outward

        String price = formatUnitsBase9(units);
        Font font = Minecraft.getInstance().font;

        pose.pushPose();
        pose.translate(0.5, 0.5 + TEXT_Y_OFF, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));             // face the front
        pose.mulPose(Axis.XP.rotationDegrees(SIGN_ROLL_DEG));   // roll to match sign’s tilt
        pose.translate(0.0, 0.0, Z_BIAS);                       // sit on top of the face
        pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);

        int w = font.width(price);
        font.drawInBatch(
                price,
                -w / 2f, 0f,
                0xFFFFFF,
                false,
                pose.last().pose(),
                buf,
                Font.DisplayMode.SEE_THROUGH,
                0,
                0xF000F0
        );
        pose.popPose();
    }

    private static ItemStack getTemplate(ShopBlockEntity be) {
        try { ItemStack s = be.getRenderTemplate(); if (s != null) return s; } catch (Throwable ignored) {}
        try { var t = be.templateSlots(); if (t != null && !t.isEmpty()) return t.get(0); } catch (Throwable ignored) {}
        return ItemStack.EMPTY;
    }

    // Copper=1, Silver=9, Gold=81, Platinum=729
    private static long computePriceUnitsFromCost(ShopBlockEntity be) {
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

    private static String formatUnitsBase9(long u) {
        if (u <= 0) return "0c";
        long p = u / 729; u %= 729;
        long g = u / 81;  u %= 81;
        long s = u / 9;   long c = u % 9;
        StringBuilder sb = new StringBuilder();
        if (p > 0) sb.append(p).append("P ");
        if (g > 0) sb.append(g).append("G ");
        if (s > 0) sb.append(s).append("S ");
        if (c > 0 || sb.length() == 0) sb.append(c).append("C");
        return sb.toString().trim();
    }
}

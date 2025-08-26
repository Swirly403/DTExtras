package net.swirly.dtessentialsnf.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;

public class ShopRenderer implements BlockEntityRenderer<ShopBlockEntity> {

    public ShopRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(ShopBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (be.getLevel() == null) return;

        // top of collider so the item truly hovers above the block
        double topY = 0.375;
        try {
            VoxelShape shape = be.getBlockState().getShape(be.getLevel(), be.getBlockPos());
            if (!shape.isEmpty()) {
                AABB bb = shape.bounds();
                topY = bb.maxY;
            }
        } catch (Throwable ignored) {}

        // 1) floating template item
        ItemStack template = be.getRenderTemplate();
        if (!template.isEmpty()) {
            long t = be.getLevel().getGameTime();
            float bob = (float) (Math.sin((t + partialTick) / 10.0) * 0.03f);

            pose.pushPose();
            pose.translate(0.5, topY + 0.12 + bob, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees((t + partialTick) * 2.0f));
            pose.scale(0.70f, 0.70f, 0.70f);
            Minecraft.getInstance().getItemRenderer().renderStatic(
                    template, ItemDisplayContext.GROUND,
                    packedLight, packedOverlay, pose, buffers, be.getLevel(), 0
            );
            pose.popPose();

            int count = Math.max(1, template.getCount());
            if (count > 1) {
                drawBillboardText(pose, buffers, packedLight,
                        "×" + count, 0.5f, (float)(topY + 0.30), 0.5f, 0.02f, 0xFFFFFF);
            }
        }

        // 2) price text on front face
        long units = be.getRenderPriceUnits();
        if (units > 0) {
            long p = units / 729; units %= 729;
            long g = units / 81;  units %= 81;
            long s = units / 9;   units %= 9;
            long c = units;

            StringBuilder price = new StringBuilder();
            if (p > 0) price.append(p).append("P ");
            if (g > 0) price.append(g).append("G ");
            if (s > 0) price.append(s).append("S ");
            if (c > 0) price.append(c).append("C ");
            String str = price.length() == 0 ? "0" : price.toString().trim();

            var state = be.getBlockState();
            var facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                    ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                    : Direction.SOUTH;

            pose.pushPose();
            pose.translate(0.5, 0.60, 0.5);
            switch (facing) {
                case SOUTH -> {}
                case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
                case WEST  -> pose.mulPose(Axis.YP.rotationDegrees(90));
                case EAST  -> pose.mulPose(Axis.YP.rotationDegrees(-90));
                default    -> {}
            }
            pose.translate(0.0, 0.0, 0.501);
            pose.scale(0.02f, -0.02f, 0.02f);

            Font font = Minecraft.getInstance().font;
            int width = font.width(str);
            font.drawInBatch(str, -width / 2f, 0.0f, 0xFFFFFF, false,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, packedLight);
            pose.popPose();
        }
    }

    private static void drawBillboardText(PoseStack pose, MultiBufferSource buffers, int packedLight,
                                          String text, float x, float y, float z,
                                          float scale, int color) {
        var mc = Minecraft.getInstance();
        var font = mc.font;

        pose.pushPose();
        pose.translate(x, y, z);
        var cam = mc.gameRenderer.getMainCamera();
        pose.mulPose(Axis.YP.rotationDegrees(-cam.getYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(cam.getXRot()));
        pose.scale(scale, -scale, scale);
        int w = font.width(text);
        font.drawInBatch(text, -w / 2f, 0f, color, false,
                pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, packedLight);
        pose.popPose();
    }
}

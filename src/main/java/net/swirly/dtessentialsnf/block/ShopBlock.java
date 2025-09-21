package net.swirly.dtessentialsnf.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

public class ShopBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final MapCodec<ShopBlock> CODEC = simpleCodec(ShopBlock::new);
    @Override public MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    private static final VoxelShape SHAPE = Shapes.box(1/16.0, 0.0, 1/16.0, 15/16.0, 6/16.0, 15/16.0);

    public ShopBlock(BlockBehaviour.Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }

    // keep but no @Override due to mappings variance
    public VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }

    // ---------- block entity ----------
    // keep signature; some mappings don’t mark as @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShopBlockEntity(pos, state);
    }

    // same deal here; keep signature without @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return null; // no ticking
    }

    // ---------- interaction ----------
    // drop @Override to match your mappings
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof ShopBlockEntity shop)) return InteractionResult.PASS;

        if (shop.getOwner() == null) {
            shop.setOwner(player.getUUID());
            player.displayClientMessage(Component.literal("You claimed this shop."), true);
            return InteractionResult.CONSUME;
        }

        if (shop.isOwner(player)) {
            player.openMenu(shop);
            shop.setChangedAndSync();
            return InteractionResult.CONSUME;
        }

        // Compute selling mode inline so we don't depend on a BE helper:
        boolean sellingMode = false;
        {
            ItemStack tmpl = ItemStack.EMPTY;
            var tmplList = shop.templateSlots();
            if (tmplList != null && !tmplList.isEmpty()) tmpl = tmplList.get(0);
            if (CoinPurseItem.isCoin(tmpl)) {
                var costs = shop.costSlots();
                if (costs != null) {
                    for (ItemStack cst : costs) {
                        if (cst != null && !cst.isEmpty() && !CoinPurseItem.isCoin(cst)) {
                            sellingMode = true;
                            break;
                        }
                    }
                }
            }
        }

        if (player instanceof ServerPlayer sp && sellingMode) {
            boolean ok = shop.trySell(sp);
            return ok ? InteractionResult.CONSUME : InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);
        boolean isPurse = held.getItem() instanceof CoinPurseItem;
        boolean isCoin  = CoinPurseItem.isCoin(held);

        if ((isPurse || isCoin) && player instanceof ServerPlayer sp) {
            boolean ok = shop.tryBuy(sp, held, isPurse);
            return ok ? InteractionResult.CONSUME : InteractionResult.PASS;
        }

        player.displayClientMessage(Component.literal("Only the owner can configure this shop. Use coins/purse to buy, or follow item costs to sell."), true);
        return InteractionResult.CONSUME;
    }
}

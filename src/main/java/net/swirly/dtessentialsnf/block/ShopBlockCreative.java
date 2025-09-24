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
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import net.swirly.dtessentialsnf.blockentity.ShopBlockEntityCreative;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

public class ShopBlockCreative extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public static final MapCodec<ShopBlockCreative> CODEC = simpleCodec(ShopBlockCreative::new);
    public MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    private static final VoxelShape SHAPE =
            Shapes.box(1/16.0, 0.0, 1/16.0, 15/16.0, 6/16.0, 15/16.0);

    public ShopBlockCreative(BlockBehaviour.Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    // ----- state & shape -----
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c)         { return SHAPE; }
    public VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c){ return SHAPE; }
    public VoxelShape getOcclusionShape(BlockState s, BlockGetter g, BlockPos p) { return Shapes.empty(); }

    // ----- block entity -----
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
        return new ShopBlockEntityCreative(pos, s);
    }

    // ----- interaction -----
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof ShopBlockEntityCreative creative)) return InteractionResult.PASS;

        // first-time claim
        if (creative.getOwner() == null) {
            creative.setOwner(player.getUUID());
            creative.setChangedAndSync();
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("Creative Shop Claimed"));
            }
            return InteractionResult.CONSUME;
        }

        // detect pay intent (purse/coin in used hand, else other hand)
        ItemStack main  = player.getItemInHand(InteractionHand.MAIN_HAND);
        ItemStack off   = player.getItemInHand(InteractionHand.OFF_HAND);
        boolean mainPurse = main.getItem() instanceof CoinPurseItem;
        boolean offPurse  = off.getItem()  instanceof CoinPurseItem;
        boolean mainCoin  = CoinPurseItem.isCoin(main);
        boolean offCoin   = CoinPurseItem.isCoin(off);

        ItemStack payStack = (hand != null) ? player.getItemInHand(hand) : ItemStack.EMPTY;
        boolean isPurse = payStack.getItem() instanceof CoinPurseItem;
        if (payStack.isEmpty()) {
            if (mainPurse || mainCoin) { payStack = main; isPurse = mainPurse; }
            else if (offPurse || offCoin) { payStack = off; isPurse = offPurse; }
        }

        boolean isOwner = creative.isOwner(player);
        boolean isPay   = isPurse || mainCoin || offCoin || CoinPurseItem.isCoin(payStack);
        boolean emptyBothHands = main.isEmpty() && off.isEmpty();

        // Owner config: sneaking OR (not paying & both hands empty)
        if (isOwner) {
            boolean wantsCfg = player.isShiftKeyDown() || (!isPay && emptyBothHands);
            if (wantsCfg && player instanceof ServerPlayer sp) {
                // Use the BE's own MenuProvider to avoid type mismatch with ShopMenu ctor
                sp.openMenu(creative, buf -> buf.writeBlockPos(pos));
                creative.setChangedAndSync();
                return InteractionResult.CONSUME;
            }
            // else: owner acts like a customer below
        }

        // Selling mode: player sells items, shop pays coins (purse-first inside BE)
        if (player instanceof ServerPlayer sp && creative.isSellingMode()) {
            boolean ok = creative.trySell(sp);

            if (ok) { creative.setChangedAndSync(); return InteractionResult.CONSUME; }
        } else if (player instanceof ServerPlayer sp) {
            // Buy: purse/coins or item-barter; EMPTY payStack still allows item-barter (BE scans inventory)
            boolean ok = creative.tryBuy(sp, payStack, isPurse);
            if (ok) { creative.setChangedAndSync(); return InteractionResult.CONSUME; }
        }

        return InteractionResult.PASS;
    }

    // Some mappings call this; forward to main logic
    public InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return use(s, level, pos, player, InteractionHand.MAIN_HAND, hit);
    }

    // ----- breaking rules -----
    /** Only breakable in Creative mode. */
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!player.isCreative()) return 0.0F;
        return super.getDestroyProgress(state, player, level, pos);
    }
}

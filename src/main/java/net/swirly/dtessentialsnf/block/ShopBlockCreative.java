package net.swirly.dtessentialsnf.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;
import net.swirly.dtessentialsnf.blockentity.ShopBlockEntityCreative;
import net.swirly.dtessentialsnf.menu.ModMenus;
import net.swirly.dtessentialsnf.menu.ShopMenu;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

public class ShopBlockCreative extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public static final MapCodec<ShopBlockCreative> CODEC = simpleCodec(ShopBlockCreative::new);
    @Override public MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    // EXACTLY like the original: inset slab 6px tall.
    private static final VoxelShape SHAPE = Shapes.box(1/16.0, 0.0, 1/16.0, 15/16.0, 6/16.0, 15/16.0);

    public ShopBlockCreative(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    public BlockState mirror(BlockState s, Mirror m) {
        return s.rotate(m.getRotation(s.getValue(FACING)));
    }

    // keep these WITHOUT @Override to match your original mappings
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c)         { return SHAPE; }
    public VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }
    public VoxelShape getOcclusionShape(BlockState s, BlockGetter g, BlockPos p) { return Shapes.empty(); }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
        return new ShopBlockEntityCreative(pos, s);
    }

    // ---------------- interaction ----------------

    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof ShopBlockEntity shop)) return InteractionResult.PASS;

            // first-time claim
            if (shop.getOwner() == null) {
                shop.setOwner(player.getUUID());
                shop.setChangedAndSync();
                player.displayClientMessage(Component.literal("You claimed this Creative Shop."), true);
                return InteractionResult.CONSUME;
            }

            ItemStack main  = player.getItemInHand(InteractionHand.MAIN_HAND);
            ItemStack off   = player.getItemInHand(InteractionHand.OFF_HAND);
            boolean mainPurse = main.getItem() instanceof CoinPurseItem;
            boolean offPurse  = off.getItem()  instanceof CoinPurseItem;
            boolean mainCoin  = CoinPurseItem.isCoin(main);
            boolean offCoin   = CoinPurseItem.isCoin(off);

            ItemStack payStack = hand != null ? player.getItemInHand(hand) : ItemStack.EMPTY;
            boolean isPurse = payStack.getItem() instanceof CoinPurseItem;
            if (payStack.isEmpty()) {
                if (mainPurse || mainCoin) { payStack = main; isPurse = mainPurse; }
                else if (offPurse || offCoin) { payStack = off; isPurse = offPurse; }
            }

            boolean isOwner = shop.isOwner(player);
            boolean isPay   = !payStack.isEmpty();
            boolean emptyBothHands = main.isEmpty() && off.isEmpty();

            // Owner config open: shift OR empty hands and not paying
            if (isOwner) {
                boolean wantsCfg = player.isShiftKeyDown() || (!isPay && emptyBothHands);
                if (wantsCfg && player instanceof ServerPlayer sp) {
                    var provider = new SimpleMenuProvider(
                            (id, inv, p) -> new ShopMenu(ModMenus.SHOP_MENU.get(), id, inv, shop),
                            Component.translatable("block.dtessentialsnf.shop_creative")
                    );
                    sp.openMenu(provider, buf -> buf.writeBlockPos(pos));
                    shop.setChangedAndSync();
                    return InteractionResult.CONSUME;
                }
            }

            // Selling mode (template coins + item costs)
            if (player instanceof ServerPlayer sp && shop instanceof ShopBlockEntityCreative creative && creative.isSellingMode()) {
                boolean ok = creative.trySellCreative(sp);
                if (ok) { creative.setChangedAndSync(); return InteractionResult.CONSUME; }
            }

            // Creative purchase (infinite stock)
            if (isPay && player instanceof ServerPlayer sp && shop instanceof ShopBlockEntityCreative creative) {
                boolean ok = creative.tryBuyCreative(sp, payStack, isPurse);
                if (ok) { creative.setChangedAndSync(); return InteractionResult.CONSUME; }
            }

            if (!isOwner) {
                player.displayClientMessage(Component.literal("Use coins or a purse to buy from this Creative Shop."), true);
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // some mappings call this path for empty-hand interaction; forward to use()
    public InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return use(s, level, pos, player, InteractionHand.MAIN_HAND, hit);
    }
}

package net.swirly.dtessentialsnf.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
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

import net.swirly.dtessentialsnf.blockentity.ShopBlockEntity;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.swirly.dtessentialsnf.menu.ModMenus;
import net.swirly.dtessentialsnf.menu.ShopMenu;

public class ShopBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public static final MapCodec<ShopBlock> CODEC = simpleCodec(ShopBlock::new);
    @Override public MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    private static final VoxelShape SHAPE =
            Shapes.box(1/16.0, 0.0, 1/16.0, 15/16.0, 6/16.0, 15/16.0);

    public ShopBlock(BlockBehaviour.Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    // ------ state & shape ------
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
    // (leave these without @Override if your mappings require)
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }
    public VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }

    // ------ block entity ------
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShopBlockEntity(pos, state);
    }

    // ------ interaction (mirrors Creative shop’s UX) ------

    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof ShopBlockEntity shop)) return InteractionResult.PASS;

        // first-time claim
        if (shop.getOwner() == null) {
            shop.setOwner(player.getUUID());
            // no toast
            return InteractionResult.CONSUME;
        }

        // Determine pay intent (like Creative)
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

        // Owner config open: (sneak) OR (not paying & both hands empty)
        if (isOwner) {
            boolean wantsCfg = player.isShiftKeyDown() || (!isPay && emptyBothHands);
            if (wantsCfg && player instanceof ServerPlayer sp) {
                var provider = new SimpleMenuProvider(
                        (id, inv, p) -> new ShopMenu(ModMenus.SHOP_MENU.get(), id, inv, shop),
                        Component.translatable("block.dtessentialsnf.shop")
                );
                sp.openMenu(provider, buf -> buf.writeBlockPos(pos));
                shop.setChangedAndSync();
                return InteractionResult.CONSUME;
            }
            // else: owner acts like a normal customer below
        }

        // Selling mode
        if (player instanceof ServerPlayer sp && shop.isSellingMode()) {
            boolean ok = shop.trySell(sp);
            if (ok) { shop.setChangedAndSync(); return InteractionResult.CONSUME; }
            return InteractionResult.PASS;
        }

        // Buy
        if (player instanceof ServerPlayer sp) {
            boolean ok = shop.tryBuy(sp, payStack, isPurse);
            if (ok) { shop.setChangedAndSync(); return InteractionResult.CONSUME; }
            return InteractionResult.PASS;
        }

        return InteractionResult.PASS;
    }

    // mappings sometimes call this path; route to main logic
    public InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return use(s, level, pos, player, InteractionHand.MAIN_HAND, hit);
    }

    // ------ break control & drops ------
    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ShopBlockEntity shop && !shop.isOwner(player)) return 0.0F;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public void onRemove(BlockState oldState, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide && oldState.getBlock() != newState.getBlock()) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ShopBlockEntity shop) {
                dropAllContents(level, pos, shop);
                Block.popResource(level, pos, new ItemStack(this.asItem()));
            }
        }
        super.onRemove(oldState, level, pos, newState, isMoving);
    }

    private static void dropAllContents(Level level, BlockPos pos, ShopBlockEntity shop) {
        int size = 1 + 8 + 2 + 8; // template + stock + cost + earnings
        SimpleContainer cont = new SimpleContainer(size);
        int idx = 0;

        if (shop.templateSlots() != null)  for (ItemStack s : shop.templateSlots())  if (s != null && !s.isEmpty()) cont.setItem(idx++, s.copy());
        if (shop.stockSlots() != null)     for (ItemStack s : shop.stockSlots())     if (s != null && !s.isEmpty()) cont.setItem(idx++, s.copy());
        if (shop.costSlots() != null)      for (ItemStack s : shop.costSlots())      if (s != null && !s.isEmpty()) cont.setItem(idx++, s.copy());
        if (shop.earningsSlots() != null)  for (ItemStack s : shop.earningsSlots())  if (s != null && !s.isEmpty()) cont.setItem(idx++, s.copy());

        Containers.dropContents(level, pos, cont);
    }
}

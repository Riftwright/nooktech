package dev.nooktech.bulkhead;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Bulkhead Node (the user, 2026-12-10): a hardened steel frame round fine glass, a diamond electrode's core inside -
 * dark while it fills, dim once full, bright while it is on ({@link #CHARGED}, {@link #ACTIVE}) - six pixels a side in
 * the middle of its block, and a prong along each of the six ways, a light at its tip (the user, 2026-12-11, of the
 * shapes on trial: 「コレはbがカッコいいかな」) - the ways a face's edges leave it ({@link #BODY}). The
 * faces it is a corner of run from its middle, so their membrane's quarter inside its block is its own: read from the
 * plasma beside it ({@link #fins}), part of its shape - nothing slips past a corner - and drawn by its model
 * (client.BulkheadNodeModel). A click switches it,
 * and redstone when its signal changes ({@link BulkheadNodeBlockEntity}). Nothing breaks it - no hand or tool, no blast,
 * no Wither or dragon - and nothing pushes it: only the Nookworks Wrench's Recover mode takes it up (「レンチの回収モード
 * じゃないと回収できないようにして」), its charge kept in its item. A comparator reads how full it is.
 */
public class BulkheadNodeBlock extends BaseEntityBlock {
    public static final BooleanProperty CHARGED = BooleanProperty.create("charged");
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    /** Its body: the frame, and a collar and a prong along each of the six ways, to half a pixel short of its block's side. */
    public static final VoxelShape BODY = Shapes.or(Block.box(5, 5, 5, 11, 11, 11),
            Block.box(0.5, 7, 7, 15.5, 9, 9), Block.box(7, 0.5, 7, 9, 15.5, 9), Block.box(7, 7, 0.5, 9, 9, 15.5),
            Block.box(3.5, 6.5, 6.5, 12.5, 9.5, 9.5), Block.box(6.5, 3.5, 6.5, 9.5, 12.5, 9.5), Block.box(6.5, 6.5, 3.5, 9.5, 9.5, 12.5)).optimize();
    /** Its shapes by the membrane's quarters it holds ({@link #fins}), made as first asked. */
    private static final VoxelShape[] SHAPES = new VoxelShape[1 << 12];

    public BulkheadNodeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(CHARGED, false).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGED, ACTIVE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * The quarters of membrane inside the block at {@code pos} that the faces it is a corner of hold, numbered as the
     * plasma's ({@link PlasmaBulkheadBlock#bit}): a quarter is a face's when the cell beside it along either of the
     * plane's axes holds that face's quarter next to it - a cell beside a node holds a quarter reaching it only for a face
     * the node is a corner of (a node inside a face would keep it down).
     */
    public static int fins(BlockGetter level, BlockPos pos) {
        int[] beside = new int[6];
        for (Direction side : Direction.values()) {
            beside[side.ordinal()] = PlasmaBulkheadBlock.mask(level.getBlockState(pos.relative(side)));
        }
        int mask = 0;
        for (Direction.Axis normal : Direction.Axis.values()) {
            Direction.Axis[] plane = PlasmaBulkheadBlock.planeAxes(normal);
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    Direction alongU = Direction.fromAxisAndDirection(plane[0], su == 1 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
                    Direction alongV = Direction.fromAxisAndDirection(plane[1], sv == 1 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
                    if ((beside[alongU.ordinal()] & 1 << PlasmaBulkheadBlock.bit(normal, 1 - su, sv)) != 0
                            || (beside[alongV.ordinal()] & 1 << PlasmaBulkheadBlock.bit(normal, su, 1 - sv)) != 0) {
                        mask |= 1 << PlasmaBulkheadBlock.bit(normal, su, sv);
                    }
                }
            }
        }
        return mask;
    }

    /** Its body with the quarters of membrane {@code fins}. */
    static VoxelShape shapeOf(int fins) {
        VoxelShape made = SHAPES[fins];
        if (made == null) {
            made = Shapes.or(BODY, PlasmaBulkheadBlock.shapeOf(fins)).optimize();
            SHAPES[fins] = made;
        }
        return made;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeOf(fins(level, pos));
    }

    /** No flow washes it away, nor fills it: it is no conduit to hold water. */
    @Override
    protected boolean canBeReplaced(BlockState state, net.minecraft.world.level.material.Fluid fluid) {
        return false;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeOf(fins(level, pos));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BulkheadNodeBlockEntity node) {
            node.placed(placer, level.hasNeighborSignal(pos));
        }
    }

    /** A click with anything in hand switches it, as a lever is switched; sneaking with an item uses the item. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof BulkheadNodeBlockEntity node) {
            node.click(server, player);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * A click on its body with anything in hand switches it, as a lever; one on its fins - the plasma's quarter in its
     * block - is one on the plasma: with anything in either hand a wall to build against (a torch set by a corner, not the
     * corner switched off and a Wither let out: the 1.3.0 review), with both empty it switches this corner off.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          net.minecraft.world.InteractionHand hand, BlockHitResult hitResult) {
        if (onFin(pos, hitResult) && !(stack.isEmpty() && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) {
            return InteractionResult.PASS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** Whether {@code hit} struck its fins (the membrane's quarters in its block), not its body. */
    public static boolean onFin(BlockPos pos, BlockHitResult hit) {
        net.minecraft.world.phys.Vec3 at = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        for (net.minecraft.world.phys.AABB box : BODY.toAabbs()) {
            if (box.inflate(1.0E-4).contains(at)) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BulkheadNodeBlockEntity node) {
            node.redstone(level.hasNeighborSignal(pos));
        }
    }

    /** Taken away: the faces it was a corner of come down (those it raised itself are lowered as its block entity goes). */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        BulkheadNetwork.changed(level, pos);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** How full it is: nothing empty, 15 full, at least 1 with any charge. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (!(level.getBlockEntity(pos) instanceof BulkheadNodeBlockEntity node)) {
            return 0;
        }
        long stored = node.energy().getAmountAsLong();
        return stored <= 0 ? 0 : stored >= BulkheadNodeBlockEntity.CAPACITY ? 15 : 1 + (int) (13L * stored / BulkheadNodeBlockEntity.CAPACITY);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BulkheadNodeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.BULKHEAD_NODE.get(), BulkheadNodeBlockEntity::serverTick);
    }
}

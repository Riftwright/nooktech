package dev.nooktech.bulkhead;

import dev.nooktech.registry.TecBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Plasma Bulkhead (the user, 2026-12-10): a wall of light between four Bulkhead Nodes - a real plasma window, a sheet of
 * plasma parting vacuum from air, made far stronger. Nothing passes it (「もちろん誰も通れない。」): it is solid to every
 * creature, thrown thing and blast; no hand, tool, blast, Wither or dragon breaks it, nothing pushes it. Seen through,
 * plainly - a clear blue sheet of light, a fine grain to it, bright pixel streaks slanting across it and its edges drawn
 * in light (the user's picture, 2026-12-11) - and lit of itself; a strike sends a ripple across it ({@link BulkheadHits}).
 * Only its nodes raise and lower it.
 * <p>
 * A membrane a pixel thin (the user, 2026-12-11: 「バリアは薄く（1ピクセルとか）」) through the middle of its block, in
 * quarters: a face runs from its nodes' middles to theirs, so a cell at its edge holds the half toward its inside, and a
 * cell where two faces meet at a box's edge an L of the two planes. Its state says which quarters of which planes it
 * holds ({@link #QUARTERS}), set by the faces that stand over it ({@link BulkheadFace#quarters}); its shape is that
 * membrane, to stand on, bump into and click. A face's quarters inside a node's block are the node's
 * ({@link BulkheadNodeBlock}).
 * <p>
 * A click on it with both hands empty switches off the nearest corner's node of its face, so whoever is shut in a sealed
 * box gets out ({@link BulkheadNetwork#switchOffNearest}); with anything in either hand it is a wall to build against - a
 * torch in the off hand set on it, not a Wither let out by a click meant for that. A cell no face stands
 * over (its node taken by a command) goes, the next time it is ticked, once every chunk near is loaded.
 */
public class PlasmaBulkheadBlock extends Block {
    /** The membrane's thickness, through the block's middle: a pixel. */
    public static final double FROM = 7.5 / 16;
    public static final double TO = 8.5 / 16;
    /**
     * Its quarters: by the plane's normal (x, y, z), then the low (n) or high (p) half along the plane's first axis and
     * its second - for x the plane's axes are y and z, for y x and z, for z x and y (as a face's a and b).
     */
    public static final BooleanProperty[][][] QUARTERS = new BooleanProperty[3][2][2];

    static {
        for (Direction.Axis normal : Direction.Axis.values()) {
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    QUARTERS[normal.ordinal()][su][sv] = BooleanProperty.create(normal.getName() + "_" + (su == 0 ? "n" : "p") + (sv == 0 ? "n" : "p"));
                }
            }
        }
    }

    /** Shapes by the quarters held (as {@link #mask} gives them), made as first asked. */
    private static final VoxelShape[] SHAPES = new VoxelShape[1 << 12];

    public PlasmaBulkheadBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (BooleanProperty[][] plane : QUARTERS) {
            for (BooleanProperty[] row : plane) {
                builder.add(row);
            }
        }
    }

    /** The bit of the quarter of the plane facing along {@code normal}, low (0) or high (1) along its first axis and its second. */
    public static int bit(Direction.Axis normal, int su, int sv) {
        return normal.ordinal() * 4 + su * 2 + sv;
    }

    /** The plane's two axes, in {@link #QUARTERS}' order. */
    public static Direction.Axis[] planeAxes(Direction.Axis normal) {
        return switch (normal) {
            case X -> new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.Z};
            case Y -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z};
            case Z -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Y};
        };
    }

    /** The quarters {@code state} holds, a bit each ({@link #bit}); 0 for anything else. */
    public static int mask(BlockState state) {
        if (!(state.getBlock() instanceof PlasmaBulkheadBlock)) {
            return 0;
        }
        int mask = 0;
        for (Direction.Axis normal : Direction.Axis.values()) {
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    if (state.getValue(QUARTERS[normal.ordinal()][su][sv])) {
                        mask |= 1 << bit(normal, su, sv);
                    }
                }
            }
        }
        return mask;
    }

    /**
     * The quarters of membrane the block at {@code pos} holds, of any block: Plasma Bulkhead's own, a node's fins
     * ({@link BulkheadNodeBlock#fins}), none of anything else.
     */
    public static int held(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof PlasmaBulkheadBlock) {
            return mask(state);
        }
        return state.getBlock() instanceof BulkheadNodeBlock ? BulkheadNodeBlock.fins(level, pos) : 0;
    }

    /** A quarter's four edges in {@link #rims}: low and high along its plane's first axis, low and high along its second. */
    public static final int EDGES = 4;

    /**
     * The edges of the membrane among the quarters {@code held} at {@code pos} (the user's picture, 2026-12-11: the
     * wall's edge drawn in light): of each quarter held, those across which the quarter beside it in its plane - in this
     * block or the next - is not held. A bit each, {@link #bit} times {@link #EDGES} plus the edge.
     */
    public static long rims(BlockGetter level, BlockPos pos, int held) {
        long rims = 0;
        int[] beside = new int[6];
        java.util.Arrays.fill(beside, -1);
        for (Direction.Axis normal : Direction.Axis.values()) {
            Direction.Axis[] plane = planeAxes(normal);
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    if ((held & 1 << bit(normal, su, sv)) == 0) {
                        continue;
                    }
                    for (int edge = 0; edge < EDGES; edge++) {
                        boolean alongU = edge < 2;
                        boolean high = edge % 2 == 1;
                        int side = alongU ? su : sv;
                        // the quarter across this edge: this block's other half, or the next block's near half
                        int otherU = alongU ? 1 - su : su;
                        int otherV = alongU ? sv : 1 - sv;
                        int there;
                        if (high == (side == 0)) {
                            there = held;
                        } else {
                            Direction way = Direction.fromAxisAndDirection(alongU ? plane[0] : plane[1],
                                    high ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
                            if (beside[way.ordinal()] < 0) {
                                beside[way.ordinal()] = held(level, pos.relative(way));
                            }
                            there = beside[way.ordinal()];
                        }
                        if ((there & 1 << bit(normal, otherU, otherV)) == 0) {
                            rims |= 1L << bit(normal, su, sv) * EDGES + edge;
                        }
                    }
                }
            }
        }
        return rims;
    }

    /**
     * Now and then a glint on the membrane (the user's picture, 2026-12-11): at a place on one of the quarters it holds,
     * on one face of it or the other.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int mask = mask(state);
        if (mask == 0 || random.nextInt(3) != 0) {
            return;
        }
        int pick = random.nextInt(Integer.bitCount(mask));
        int quarter = Integer.numberOfTrailingZeros(mask);
        for (int i = 0; i < pick; i++) {
            quarter = Integer.numberOfTrailingZeros(mask & -1 << quarter + 1);
        }
        Direction.Axis normal = Direction.Axis.values()[quarter / 4];
        Direction.Axis[] plane = planeAxes(normal);
        double[] at = new double[3];
        at[normal.ordinal()] = pos.get(normal) + (random.nextBoolean() ? TO + 0.02 : FROM - 0.02);
        at[plane[0].ordinal()] = pos.get(plane[0]) + (quarter / 2 % 2) * 0.5 + random.nextDouble() * 0.5;
        at[plane[1].ordinal()] = pos.get(plane[1]) + (quarter % 2) * 0.5 + random.nextDouble() * 0.5;
        level.addParticle(dev.nooktech.registry.TecParticles.BULKHEAD_GLINT.get(), at[0], at[1], at[2], 0.0, 0.0, 0.0);
    }

    /** This block holding the quarters {@code mask}. */
    public BlockState holding(int mask) {
        BlockState state = this.defaultBlockState();
        for (Direction.Axis normal : Direction.Axis.values()) {
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    state = state.setValue(QUARTERS[normal.ordinal()][su][sv], (mask & 1 << bit(normal, su, sv)) != 0);
                }
            }
        }
        return state;
    }

    /** The quarters of {@code cell} the faces {@code faces} cover together. */
    public static int coverage(BlockPos cell, Iterable<BulkheadFace> faces) {
        int mask = 0;
        for (BulkheadFace face : faces) {
            mask |= face.quarters(cell);
        }
        return mask;
    }

    /** The membrane's shape holding the quarters {@code mask}: each a slab a pixel thin, half a block square. */
    public static VoxelShape shapeOf(int mask) {
        VoxelShape made = SHAPES[mask];
        if (made != null) {
            return made;
        }
        VoxelShape shape = Shapes.empty();
        for (Direction.Axis normal : Direction.Axis.values()) {
            Direction.Axis[] plane = planeAxes(normal);
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    if ((mask & 1 << bit(normal, su, sv)) == 0) {
                        continue;
                    }
                    double[] lo = new double[3];
                    double[] hi = new double[3];
                    lo[normal.ordinal()] = FROM;
                    hi[normal.ordinal()] = TO;
                    lo[plane[0].ordinal()] = su * 0.5;
                    hi[plane[0].ordinal()] = su * 0.5 + 0.5;
                    lo[plane[1].ordinal()] = sv * 0.5;
                    hi[plane[1].ordinal()] = sv * 0.5 + 0.5;
                    shape = Shapes.or(shape, Shapes.box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]));
                }
            }
        }
        SHAPES[mask] = shape.optimize();
        return SHAPES[mask];
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeOf(mask(state));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeOf(mask(state));
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction direction) {
        return neighbor.is(this) || neighbor.is(TecBlocks.BULKHEAD_NODE.get()) || super.skipRendering(state, neighbor, direction);
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hitResult) {
        return stack.isEmpty() && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty() ? InteractionResult.TRY_WITH_EMPTY_HAND
                : InteractionResult.PASS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level instanceof ServerLevel server) {
            BulkheadNetwork.switchOffNearest(server, pos, hitResult.getDirection(), player);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * A cell made right by the faces that stand over it, if every chunk an owner of it could stand in is loaded: gone if
     * none does (its node taken by a command), its quarters theirs.
     */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        settle(level, pos);
    }

    /** {@code cell} made right by the faces standing over it (see {@link #randomTick}); whether it changed. */
    static boolean settle(ServerLevel level, BlockPos cell) {
        int s = BulkheadFace.MAX_SPAN;
        BlockState state = level.getBlockState(cell);
        if (!(state.getBlock() instanceof PlasmaBulkheadBlock plasma) || !BulkheadNetwork.allLoaded(level, cell.offset(-s, -s, -s), cell)) {
            return false;
        }
        int mask = coverage(cell, BulkheadNetwork.facesAt(level, cell));
        if (mask == mask(state)) {
            return false;
        }
        level.setBlock(cell, mask == 0 ? Blocks.AIR.defaultBlockState() : plasma.holding(mask), Block.UPDATE_ALL);
        return true;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return false;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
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
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return ItemStack.EMPTY;
    }
}

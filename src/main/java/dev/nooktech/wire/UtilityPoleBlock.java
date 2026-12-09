package dev.nooktech.wire;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import dev.nookworks.block.EnergyCableBlock;
import dev.nookworks.block.PipeSides;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Utility Pole: a timber pole on a steel shoe, its crossarm near the top with a porcelain insulator at each end. Set down
 * on the ground it stands {@link #HEIGHT} blocks high, one pole (the user, 2026-10-31: 「置いたら3ブロックの高さになって、
 * 積んだら1ブロックずつ増えていく」) - as high as fits under what is over it - and broken anywhere it comes down whole,
 * giving back one pole, as a Zipline Anchor does ({@link #PART}); set on a pole it adds one block. Poles stack for height
 * - the crossarm on the top one, the shoe on the bottom one, plain timber between - and a pole set on a wired one takes
 * its wires up with it, turned as the one under it is. A pole tied for the first time turns its
 * crossarm across its wire. It stands in water as a fence post does. Broken, it gives back the Wire Coils its wires took;
 * a pole stacked on another stands on that one, and comes down with it, given back as broken ({@link #tick}).
 * <p>
 * The bottom pole of a stack feeds what stands beside its foot as well as what it stands under it (the user,
 * 2026-10-31: on a machine's top, among its fittings and openings, a pole looked out of place - set beside it now):
 * a short length of Nookworks' energy cable from the pole, above its shoe, into each side where a block takes or gives
 * power ({@link #FEEDS}), plugged in at both ends with Nookworks' copper flange. Toward a Nookworks Energy Cable joined
 * to it - whose own arm stops at the block's edge, at the cable's height - that cable is drawn on into the pole, as it is
 * drawn on into the next cable (the user, 2026-11-03: with a gap between the cable and the post it did not read as
 * joined), and the pole gives into that cable's network too (UtilityPoleBlockEntity#beside). Not into another pole.
 */
public class UtilityPoleBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The top of a pole: the crossarm is on it (a pole stacked higher is plain timber below). */
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    /** The foot of a pole: its steel shoe is on it (a pole stacked on another stands on that, not on a shoe of its own). */
    public static final BooleanProperty BASE = BooleanProperty.create("base");
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** How tall a pole set down on the ground stands, its foot and the blocks over it. */
    public static final int HEIGHT = 3;
    /** How readily it catches from a fire beside it, and burns away once it has: a wooden fence's (vanilla's FireBlock). */
    public static final int IGNITE_ODDS = 5;
    public static final int BURN_ODDS = 20;
    /**
     * A block's place in a pole set down on the ground: 0 its foot, which gives the pole back (also a pole set on another,
     * one block, and every pole of a world from before); 1 and 2 the blocks over the foot, standing on it.
     */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, HEIGHT - 1);
    /**
     * A feed drawn into each side, by side (north, east, south, west): only on the bottom pole of a stack - into a block
     * that takes or gives power, or, at a cable's height, on into a Nookworks Energy Cable ({@link Feed}).
     */
    public static final EnumProperty<Feed> NORTH = EnumProperty.create("north", Feed.class);
    public static final EnumProperty<Feed> EAST = EnumProperty.create("east", Feed.class);
    public static final EnumProperty<Feed> SOUTH = EnumProperty.create("south", Feed.class);
    public static final EnumProperty<Feed> WEST = EnumProperty.create("west", Feed.class);
    /**
     * An insulator's layers, foot to top: half its width, from and to (its shed, neck, upper shed and crown) - narrower than
     * the pole (as wide as it, a lone pole read as a little figure with white hands); the wire is tied in the crown
     * (WireSpans.TIE_Y).
     */
    private static final double[][] INSULATOR = {{1.5, 12, 13}, {1, 13, 13.5}, {1.25, 13.5, 14.5}, {0.75, 14.5, 15.5}};

    /** Its shapes as drawn (tools/gen_models.py): the pole, its shoe at the foot, at the top the crossarm and insulators. */
    private static final VoxelShape SHAFT = Block.box(6, 0, 6, 10, 16, 10);
    /** The top pole's timber, ending a pixel over its crossarm (run up past it, a lone pole read as a little figure). */
    private static final VoxelShape SHAFT_TOP = Block.box(6, 0, 6, 10, 13, 10);
    private static final VoxelShape SHOE = Block.box(5, 0, 5, 11, 2, 11);
    private static final VoxelShape ARM_X = arm(Direction.Axis.X);
    private static final VoxelShape ARM_Z = arm(Direction.Axis.Z);
    /** The feeds, by side (north, east, south, west): the cable and its flanges, as drawn (gen_models.utility_pole_feed). */
    private static final VoxelShape[] FEED_SHAPES = {Block.box(6.5, 2.5, 0, 9.5, 5.5, 6), Block.box(10, 2.5, 6.5, 16, 5.5, 9.5),
            Block.box(6.5, 2.5, 10, 9.5, 5.5, 16), Block.box(0, 2.5, 6.5, 6, 5.5, 9.5)};
    /** A cable drawn on into the pole, by side: as Nookworks' cable's own arm is, four across at the block's middle. */
    private static final VoxelShape[] CABLE_SHAPES = {Block.box(6, 6, 0, 10, 10, 6), Block.box(10, 6, 6, 16, 10, 10),
            Block.box(6, 6, 10, 10, 10, 16), Block.box(0, 6, 6, 6, 10, 10)};
    /** How many ways a side may be drawn ({@link Feed}): a pole's feeds are a number of four such digits. */
    private static final int WAYS = Feed.values().length;
    /**
     * Every pole's shape, worked out once: by whether it has its shoe, its crossarm, and the crossarm's lie (along x, z),
     * and its feeds.
     */
    private static final VoxelShape[] SHAPES = new VoxelShape[8 * WAYS * WAYS * WAYS * WAYS];

    static {
        for (int i = 0; i < SHAPES.length; i++) {
            VoxelShape shaft = (i & 2) != 0 ? SHAFT_TOP : SHAFT;
            VoxelShape shape = (i & 1) != 0 ? Shapes.or(shaft, SHOE) : shaft;
            if ((i & 2) != 0) {
                shape = Shapes.or(shape, (i & 4) != 0 ? ARM_Z : ARM_X);
            }
            int feeds = i >> 3;
            for (int side = 0; side < 4; side++, feeds /= WAYS) {
                Feed feed = Feed.values()[feeds % WAYS];
                if (feed != Feed.NONE) {
                    shape = Shapes.or(shape, (feed == Feed.CABLE ? CABLE_SHAPES : FEED_SHAPES)[side]);
                }
            }
            SHAPES[i] = shape.optimize();
        }
    }

    /** The feed property of each side, north, east, south, west. */
    private static final List<EnumProperty<Feed>> FEEDS = List.of(NORTH, EAST, SOUTH, WEST);

    /** The feed property of horizontal side {@code side}. */
    public static EnumProperty<Feed> feed(Direction side) {
        return FEEDS.get(side.get2DDataValue() + 2 & 3);
    }

    /**
     * How a side of the bottom pole of a stack is drawn: nothing; a feed into a block that takes or gives power; or the
     * Nookworks Energy Cable beside it drawn on into the pole. The first two saved as "false" and "true", as a side was
     * saved when it was drawn or not: a pole of a world from before keeps its feeds.
     */
    public enum Feed implements StringRepresentable {
        NONE("false"),
        MACHINE("true"),
        CABLE("cable");

        private final String name;

        Feed(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    /** The crossarm along {@code axis}, an insulator standing on each end of it, two pixels in from its tip. */
    private static VoxelShape arm(Direction.Axis axis) {
        boolean x = axis == Direction.Axis.X;
        VoxelShape shape = x ? Block.box(0, 10, 7, 16, 12, 9) : Block.box(7, 10, 0, 9, 12, 16);
        for (double c : new double[] {2, 14}) {
            for (double[] layer : INSULATOR) {
                double h = layer[0];
                shape = Shapes.or(shape, x ? Block.box(c - h, layer[1], 8 - h, c + h, layer[2], 8 + h)
                        : Block.box(8 - h, layer[1], c - h, 8 + h, layer[2], c + h));
            }
        }
        return shape;
    }

    public UtilityPoleBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TOP, true).setValue(BASE, true)
                .setValue(WATERLOGGED, false).setValue(NORTH, Feed.NONE).setValue(EAST, Feed.NONE).setValue(SOUTH, Feed.NONE).setValue(WEST, Feed.NONE)
                .setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TOP, BASE, WATERLOGGED, NORTH, EAST, SOUTH, WEST, PART);
    }

    /**
     * How the bottom pole of a stack is drawn toward {@code neighbour}, on its side {@code toward}: on into Nookworks'
     * Energy Cable where that cable is joined toward the pole (its arm drawn to the pole: read from the cable's own state,
     * alike on client and server); a feed into a block that takes or gives power on its face toward the pole; nothing
     * toward another pole, or anything else.
     */
    public static Feed feedTo(LevelReader level, BlockPos neighbour, Direction toward, BlockState state) {
        if (state.isAir() || state.getBlock() instanceof UtilityPoleBlock) {
            return Feed.NONE;
        }
        if (state.getBlock() instanceof EnergyCableBlock) {
            return PipeSides.joined(state, toward.getOpposite()) ? Feed.CABLE : Feed.NONE;
        }
        return level instanceof Level world && world.getCapability(Capabilities.Energy.BLOCK, neighbour, toward.getOpposite()) != null
                ? Feed.MACHINE : Feed.NONE;
    }

    /**
     * {@code state} with its feeds as its sides are now: none but on the bottom pole of a stack. On the server a side in
     * a chunk that is not loaded keeps its feed as drawn - saved with the pole, as it was when both were last loaded -
     * and is not read: a pole at a chunk's edge fitting its feeds as it loaded (UtilityPoleBlockEntity#fitFeeds) read its
     * sides through block lookups, which load the chunk beside it, and so on along a line of poles.
     */
    public static BlockState withFeeds(LevelReader level, BlockPos pos, BlockState state) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(side);
            BlockState there;
            if (level instanceof ServerLevel server) {
                LevelChunk chunk = MachineIO.loadedChunk(server, next);
                if (chunk == null) {
                    continue;
                }
                there = chunk.getBlockState(next);
            } else {
                there = level.getBlockState(next);
            }
            state = state.setValue(feed(side), state.getValue(BASE) ? feedTo(level, next, side, there) : Feed.NONE);
        }
        return state;
    }

    /**
     * Set down: its crossarm across the way the player looks (along the line they are walking), or, set on another pole,
     * turned as that one is, so a pole stacked on a wired one keeps its wires' lie.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState under = level.getBlockState(pos.below());
        Direction facing = under.is(this) ? under.getValue(FACING) : context.getHorizontalDirection();
        return withFeeds(level, pos, this.defaultBlockState().setValue(FACING, facing).setValue(TOP, !level.getBlockState(pos.above()).is(this))
                .setValue(BASE, !under.is(this)).setValue(WATERLOGGED, level.getFluidState(pos).isSourceOfType(Fluids.WATER)));
    }

    /**
     * Set down on the ground (not on a pole), the blocks over it raised with it, up to {@link #HEIGHT} in all, as many as
     * are free - each its part, its owner the placer's, as Nookworks fills in the foot's. The crossarm goes on the last,
     * unless it stops under a pole there, which then stands on it (its crossarm stays on the one above).
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!state.getValue(BASE) || state.getValue(PART) != 0) {
            return;
        }
        int high = 1;
        while (high < HEIGHT && pos.getY() + high <= level.getMaxY() && level.getBlockState(pos.above(high)).canBeReplaced()) {
            high++;
        }
        for (int part = 1; part < high; part++) {
            BlockPos at = pos.above(part);
            boolean top = part == high - 1 && !level.getBlockState(at.above()).is(this);
            level.setBlock(at, withFeeds(level, at, state.setValue(PART, part).setValue(BASE, false).setValue(TOP, top)
                    .setValue(WATERLOGGED, level.getFluidState(at).isSourceOfType(Fluids.WATER))), Block.UPDATE_ALL);
            if (!level.isClientSide() && level.getBlockEntity(at) instanceof UtilityPoleBlockEntity raised) {
                raised.setOwner(DrawRights.ownerOf(placer));
            }
        }
    }

    /**
     * Broken above its foot in survival, the foot (which gives the pole back) goes with it - to a hand that could harvest
     * the foot itself - and the rest after it, as a Zipline Anchor comes down whole whichever block of it is struck.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(PART) > 0) {
            BlockPos foot = pos.below(state.getValue(PART));
            BlockState there = level.getBlockState(foot);
            if (there.is(this) && there.getValue(PART) == 0) {
                if (player.preventsBlockDrops() || !player.hasCorrectToolForDrops(there, level, foot)) {
                    level.setBlock(foot, there.getFluidState().createLegacyBlock(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                } else {
                    level.destroyBlock(foot, true, player);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * A block over a pole's foot stands on the one under it: that one gone, it goes too (leaving its water), giving
     * nothing. A pole stacked on another ({@link #BASE} false, set on a pole) stands on that one: that one gone, it comes
     * down next tick, given back as broken ({@link #tick}; here no item can be dropped) - it stood floating over the
     * place, given a shoe (the user, 2026-11-03) - and so, a tick after it, any stacked on it. A pole set on the ground
     * keeps its shoe, whatever it stands on.
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        int part = state.getValue(PART);
        if (dir == Direction.DOWN && part > 0 && !(neighbourState.is(this) && neighbourState.getValue(PART) == part - 1)) {
            return state.getFluidState().createLegacyBlock();
        }
        if (dir == Direction.UP) {
            return state.setValue(TOP, !neighbourState.is(this));
        }
        if (dir == Direction.DOWN) {
            if (!state.getValue(BASE) && !neighbourState.is(this)) {
                ticks.scheduleTick(pos, this, 1);
                return state; // stacked, its support gone: it comes down as it stands
            }
            return withFeeds(level, pos, state.setValue(BASE, !neighbourState.is(this)));
        }
        return state.setValue(feed(dir), state.getValue(BASE) ? feedTo(level, neighbourPos, dir, neighbourState) : Feed.NONE);
    }

    /**
     * A pole stacked on another whose support is gone comes down, given back as a pole broken is - its item (a pole set on
     * another is a foot, part 0, which gives the pole back) where the pole under it gave its own back as it went
     * ({@link #gaveBack}), and its wires' Wire Coils (UtilityPoleBlockEntity's preRemoveSideEffects) - unless a pole stands
     * under it again by now. One under it that went giving nothing - broken in creative, blown up past saving, taken by a
     * command - takes the stack with it giving nothing either: every pole stacked on it came back free.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(BASE) && !level.getBlockState(pos.below()).is(this)) {
            level.destroyBlock(pos, gaveBack(level, pos));
        }
    }

    /**
     * Columns (x, z) of a level in which a pole just gave itself back as it went, and the game time it did: a pole
     * stacked over it then comes down given back too, a tick after it - and so up the stack. Weak by level; server
     * thread only; a column's word kept {@link #GAVE_BACK_TICKS} ticks.
     */
    private static final Map<Level, Map<Long, Long>> GAVE_BACK = new WeakHashMap<>();
    private static final long GAVE_BACK_TICKS = 2;

    /** Whether a pole in the column at {@code pos} gave itself back as it went, a moment ago. */
    private static boolean gaveBack(ServerLevel level, BlockPos pos) {
        Map<Long, Long> columns = GAVE_BACK.get(level);
        Long at = columns == null ? null : columns.get(BlockPos.asLong(pos.getX(), 0, pos.getZ()));
        return at != null && level.getGameTime() - at <= GAVE_BACK_TICKS;
    }

    /**
     * What it gives back as it goes (its loot: a foot gives the pole, a block over a foot nothing). Giving the pole, its
     * column is marked as having given itself back ({@link #gaveBack}), so the poles stacked over it come down given back
     * too - asked whichever way it went that gives anything: broken by a hand that harvests it, by
     * {@code destroyBlock}, an explosion, the Block Breaker or the Quarry. A foot broken in creative is never asked.
     */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        Vec3 origin = params.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin != null && drops.stream().anyMatch(stack -> stack.is(this.asItem()))) {
            ServerLevel level = params.getLevel();
            long now = level.getGameTime();
            Map<Long, Long> columns = GAVE_BACK.computeIfAbsent(level, k -> new HashMap<>());
            columns.values().removeIf(at -> now - at > GAVE_BACK_TICKS);
            BlockPos pos = BlockPos.containing(origin);
            columns.put(BlockPos.asLong(pos.getX(), 0, pos.getZ()), now);
        }
        return drops;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /** Its crossarm lies across its facing: along x facing north or south, along z facing east or west. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int feeds = 0;
        for (int side = 3; side >= 0; side--) {
            feeds = feeds * WAYS + state.getValue(FEEDS.get(side)).ordinal();
        }
        return SHAPES[(state.getValue(BASE) ? 1 : 0) | (state.getValue(TOP) ? 2 : 0) | (state.getValue(FACING).getAxis() == Direction.Axis.X ? 4 : 0)
                | feeds * 8];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(feed(rotation.rotate(side)), state.getValue(feed(side)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state.rotate(mirror.getRotation(state.getValue(FACING)));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(feed(mirror.mirror(side)), state.getValue(feed(side)));
        }
        return turned;
    }

    /** A post: no way through for a mob, as vanilla's lightning rod is none. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /**
     * A log of a pole, on its steel shoe: it burns as a wooden fence does - in water not at all, as no wet block does
     * (the r25 check of 2026-11-28: it never caught). A block of it burnt goes as fire takes any block, giving nothing, and
     * the blocks over it, standing on it, come down with it ({@link #updateShape}); its wires come down at both ends and
     * its line is walked again as when it is broken (its block entity's preRemoveSideEffects,
     * {@link #affectNeighborsAfterRemoval}), their Wire Coils let fall where its top stood.
     */
    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(WATERLOGGED) ? 0 : BURN_ODDS;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(WATERLOGGED) ? 0 : IGNITE_ODDS;
    }

    /**
     * Set down: Nookworks' cables beside it walk their networks again (its sides and foot take power), and the lines of
     * the poles over and under it take it in.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            MachineIO.networkChanged(level, pos);
            PoleNetwork.changed(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        MachineIO.networkChanged(level, pos);
        PoleNetwork.changed(level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new UtilityPoleBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.UTILITY_POLE.get(), UtilityPoleBlockEntity::serverTick);
    }

    /** Broken: its wires come down at both ends, as many Wire Coils as they took, each wire's once (UtilityPoleBlockEntity.cut). */
    public static void dropWires(ServerLevel level, BlockPos pos, UtilityPoleBlockEntity pole) {
        int coils = pole.disconnectAll(level);
        if (coils > 0) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(TecItems.WIRE_COIL.get(), coils));
        }
    }
}

package dev.nooktech.monitor;

import java.util.EnumMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * The Monitor Controller (モニターコントローラー): the small, wide machine at a Monitor's lower right, as the user drew it
 * (2026-10-28: 右下に横長の小さい機械みたいなのが付く感じ) - a dark box against the wall that stands over the screen's
 * lower edge, set in the block under the screen's bottom-right panel. Its screen sets what the Monitor shows; a photo
 * clicked on it goes into its first empty photo place. Its power lamp is lit while the screen is on.
 * <p>
 * Set down under a panel it faces the way the panel does; against a wall, out of it.
 * <p>
 * A cable joined to it on a side ({@link #CABLED}: a Storage Cable, or Nookworks' Energy Cable) is drawn on into the
 * block in its own look, from the face to a junction box of the controller's dark steel on the cables' line (the block's
 * middle), led back under the box and up into it (tools/gen_models_monitor.py: the hub and spine, the drop under the box
 * against the wall). Each cable meets its own face of the hub - a Storage Cable's braided run into a brass collar, an
 * Energy Cable's copper flanges and run as Nookworks draws its cable on into the next - so both kinds at once, on any
 * two sides, never meet; a cable behind meets the drop's back. The box itself, against the wall above the middle, is on
 * no cable's line.
 */
public class MonitorControllerBlock extends BaseEntityBlock implements dev.nooktech.storage.StorageReader {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /**
     * The box, facing north, the wall to the south: twelve pixels wide from a pixel in from the screen's right edge (west,
     * for one looking at it), its upper part over the panel above (drawn there by its model; a click there lands on the
     * panel, which hands it on).
     */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(1.0, 11.0, 12.0, 13.0, 16.0, 16.0));
    /**
     * What cable on that side is joined to it, drawn on into its hub: none, a Storage Cable, Nookworks' Energy Cable or
     * an Audio Cable.
     * The first two saved as "false" and "true", as a side was when only a Storage Cable was drawn: a controller of a
     * world from before keeps its sockets.
     */
    public enum Plug implements net.minecraft.util.StringRepresentable {
        NONE("false"),
        STORAGE("true"),
        ENERGY("energy"),
        AUDIO("audio");

        private final String name;

        Plug(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    /** What cable on each side is joined to it ({@link Plug}): its run and socket drawn toward it. */
    public static final Map<Direction, EnumProperty<Plug>> CABLED = new EnumMap<>(Direction.class);
    /** The socket's drop under the box and its spine from the block's middle, by facing; an arm toward each side. */
    private static final Map<Direction, VoxelShape> DROPS = Shapes.rotateHorizontal(Block.box(5.0, 5.0, 12.0, 11.0, 11.0, 16.0));
    private static final Map<Direction, VoxelShape> SPINES = Shapes.rotateHorizontal(Block.box(5.0, 5.0, 5.0, 11.0, 11.0, 12.0));
    private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Direction.class);
    /**
     * Every shape it takes, built once: by facing (its 2D index) and the sides a cable is on (a bit for each side's 3D
     * index), 4 x 64. The game asks each state's shape some twenty times as it builds the states' caches - once at start
     * on 26.3, and on 1.21.1 again each time a player joins a server - and 32,768 states (a plug of four kinds on each of
     * six sides) built theirs anew each time took 12.7 seconds (the 1.21.1 port, 2026-12-01: past the server's 15-second
     * wait there).
     */
    private static final VoxelShape[] BY_SIDES = new VoxelShape[4 * 64];

    static {
        for (Direction dir : Direction.values()) {
            CABLED.put(dir, EnumProperty.create(dir.getSerializedName(), Plug.class));
        }
        ARMS.put(Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5));
        ARMS.put(Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16));
        ARMS.put(Direction.WEST, Block.box(0, 5, 5, 5, 11, 11));
        ARMS.put(Direction.EAST, Block.box(11, 5, 5, 16, 11, 11));
        ARMS.put(Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11));
        ARMS.put(Direction.UP, Block.box(5, 11, 5, 11, 16, 11));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int sides = 0; sides < 64; sides++) {
                BY_SIDES[facing.get2DDataValue() * 64 + sides] = built(facing, sides);
            }
        }
    }

    public MonitorControllerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MachineBlockEntity.RUNNING, false);
        for (EnumProperty<Plug> cabled : CABLED.values()) {
            state = state.setValue(cabled, Plug.NONE);
        }
        this.registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MachineBlockEntity.RUNNING);
        builder.add(CABLED.values().toArray(new EnumProperty[0]));
    }

    /** Its box, and its cable socket as far as it is drawn (the model's own pieces: drop, spine, arms). */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeOf(state);
    }

    /**
     * The shape {@code state} is drawn as: its box, and toward each side a cable is joined on, its run to the hub (as wide
     * as the widest socket ring on it), the hub and spine, and the drop under the box. Public for tests.
     */
    public static VoxelShape shapeOf(BlockState state) {
        int sides = 0;
        for (Direction dir : Direction.values()) {
            if (state.getValue(CABLED.get(dir)) != Plug.NONE) {
                sides |= 1 << dir.get3DDataValue();
            }
        }
        return BY_SIDES[state.getValue(FACING).get2DDataValue() * 64 + sides];
    }

    /** The shape of one facing {@code facing} with a cable on each side whose bit is set in {@code sides} ({@link #BY_SIDES}). */
    private static VoxelShape built(Direction facing, int sides) {
        Direction behind = facing.getOpposite();
        VoxelShape shape = SHAPES.get(facing);
        boolean spine = false;
        for (Direction dir : Direction.values()) {
            if ((sides & 1 << dir.get3DDataValue()) != 0 && dir != behind) {
                spine = true;
                shape = Shapes.or(shape, ARMS.get(dir));
            }
        }
        if (sides != 0) {
            shape = Shapes.or(shape, DROPS.get(facing));
        }
        if (spine) {
            shape = Shapes.or(shape, SPINES.get(facing));
        }
        return shape;
    }

    /**
     * What cable the block {@code there}, on its {@code dir} side, is joined to it as: a Storage Cable whose side toward it
     * is joined (a run - or, saved before it ran on into the controller, a plug), Nookworks' Energy Cable whose side toward
     * it is joined (PipeSides.joined: its own state, which it works out by the controller's energy, so client and server
     * read the one answer), or none. Public for tests.
     */
    public static Plug plugOf(BlockState there, Direction dir) {
        if (there.getBlock() instanceof dev.nooktech.storage.StorageCableBlock
                && there.getValue(dev.nooktech.storage.StorageCableBlock.SIDES.get(dir.getOpposite())).joined()) {
            return Plug.STORAGE;
        }
        if (there.getBlock() instanceof dev.nookworks.block.EnergyCableBlock && dev.nookworks.block.PipeSides.joined(there, dir.getOpposite())) {
            return Plug.ENERGY;
        }
        // an Audio Cable beside it always runs on into it
        if (there.getBlock() instanceof AudioCableBlock) {
            return Plug.AUDIO;
        }
        return Plug.NONE;
    }

    /** Its socket drawn toward a cable plugged into it, and taken away as the cable goes or is cut. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return state.setValue(CABLED.get(dir), plugOf(neighbourState, dir));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState above = context.getLevel().getBlockState(context.getClickedPos().above());
        Direction face = context.getClickedFace();
        Direction facing = above.getBlock() instanceof MonitorScreenBlock ? above.getValue(MonitorScreenBlock.FACING)
                : face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        BlockState state = this.defaultBlockState().setValue(FACING, facing);
        for (Direction dir : Direction.values()) {
            state = state.setValue(CABLED.get(dir), plugOf(context.getLevel().getBlockState(context.getClickedPos().relative(dir)), dir));
        }
        return state;
    }

    /** It reads the storage network for its stock page through a Storage Cable on any side (MonitorControllerBlockEntity). */
    @Override
    public boolean readsFrom(BlockState state, Direction side) {
        return true;
    }

    /** A Storage Cable beside it runs on into it, to its hub, rather than ending in a plug at its face. */
    @Override
    public boolean socketed(BlockState state) {
        return true;
    }

    /** A cable laid or cut beside it: it walks its network again at its next count. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
            net.minecraft.world.level.redstone.@Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MonitorControllerBlockEntity controller) {
            controller.lookAgain();
            controller.sourcesSoon();
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MonitorControllerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.MONITOR_CONTROLLER.get(), MonitorControllerBlockEntity::serverTick);
    }

    /** Set down, the energy networks round it are looked at again at once, as the add-on's machines do. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock())) {
            MachineIO.networkChanged(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        Containers.updateNeighboursAfterDestroy(state, level, pos);
        MachineIO.networkChanged(level, pos);
    }

    /** A wrench is let by to Nookworks' Wrench; anything else opens its screen, a photo too (put in there, the click rules). */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (stack.is(Tags.Items.TOOLS_WRENCH)) {
            return InteractionResult.PASS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MonitorControllerBlockEntity controller) {
            controller.openScreen(player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            out = out.setValue(CABLED.get(rotation.rotate(dir)), state.getValue(CABLED.get(dir)));
        }
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            out = out.setValue(CABLED.get(mirror.mirror(dir)), state.getValue(CABLED.get(dir)));
        }
        return out;
    }
}

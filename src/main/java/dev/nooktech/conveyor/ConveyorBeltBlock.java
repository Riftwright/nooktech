package dev.nooktech.conveyor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.kinetic.StatusClick;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.shaft.ShaftLine;
import dev.nookworks.machine.Drive;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Conveyor Belt: a low frame with a rubber belt over drums, carrying along its facing - set down, away from the player
 * who sets it, as they look. It runs while a Nookworks Motor turns it (ConveyorBeltBlockEntity); {@link #RUNNING} draws
 * its belt moving.
 * <p>
 * How it looks follows what is round it, as a pipe's joins do: where no belt carries straight on ahead of it
 * ({@link #HEAD}) or straight into it from behind ({@link #TAIL}) the belt wraps round a drum, its axle in a bearing on
 * each rail - so a run reads as one belt, its two ends drummed, a corner as one belt handing over the side of the next;
 * and where a Motor's shaft (or a Drive Wheel's axle, or a line of Shafts) meets its side ({@link #LEFT_DRIVE}, {@link #RIGHT_DRIVE}, as seen
 * looking the way it carries), a gearbox stands on that rail for the shaft to go into, as a Nookworks machine shows an
 * axle where its drive meets it. A flat belt fed only round a corner - by one belt carrying into its side, none from
 * behind ({@link #CORNER}) - is drawn as the corner itself: open on the side it is fed from, closed by an L of rail
 * round the outside, its belt mitred across, so the feeding belt runs on into it rather than drumming over its rail.
 * All of these are the belt's own sides, so they turn and mirror with it.
 * <p>
 * A belt climbs or descends a block a block ({@link #SLOPE}): a climbing belt's top rises from its back, at a flat belt's
 * height, to its front a block higher, where it hands on to the belt ahead and above; a descending one falls from its
 * back, a block up, to a flat belt's height at its front. Its slope is chosen as it is set down - set facing a belt one
 * higher, or facing a step (a block with a solid top, room over it, that takes no items: facing a chest it stays flat,
 * to hand in), it climbs; set below and ahead of a belt that carries onto it, it descends; set sneaking it lies flat -
 * and kept after (what is round it changes only its drums). Belts join where one's top meets the next's at the same
 * height ({@link #next}): a climbing or descending belt only straight on in line, a flat one also round a corner. A
 * sloped belt takes no drive (its frame is a ramp on legs, no gearbox on it); a flat one of its run drives it.
 * <p>
 * A comparator reads how full it is ({@link ConveyorBeltBlockEntity#readSignal}), so one at a run's last belt tells when the
 * run backs up.
 */
public class ConveyorBeltBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    /** No belt carries straight on ahead of it: its belt goes round its head drum there. */
    public static final BooleanProperty HEAD = BooleanProperty.create("head");
    /** No belt carries straight into it from behind: its belt comes up round its tail drum there. */
    public static final BooleanProperty TAIL = BooleanProperty.create("tail");
    /** A drive at its left (looking the way it carries): a gearbox on that rail. */
    public static final BooleanProperty LEFT_DRIVE = BooleanProperty.create("left_drive");
    /** A drive at its right. */
    public static final BooleanProperty RIGHT_DRIVE = BooleanProperty.create("right_drive");
    /** A machine stands on it ({@link #BELT_MACHINES}): a post at each corner, from its rails up to the machine's foot (a flat belt's). */
    public static final BooleanProperty STAND = BooleanProperty.create("stand");
    /**
     * The machines that stand on a flat belt, on its corner posts, and take a Loading Arm on top
     * ({@code nooktech:belt_machines}): Nookworks' machines that take things in and hand them down, its generators, and the
     * add-on's single-block machines of the same kind - not sorters, planters, batteries and the like (DECISIONS). A data
     * pack or another mod adds its own.
     */
    public static final TagKey<Block> BELT_MACHINES = TagKey.create(Registries.BLOCK, dev.nooktech.NookTech.id("belt_machines"));

    /** Whether {@code above} is a machine that stands on a belt. */
    public static boolean standsOnBelt(BlockState above) {
        return above.is(BELT_MACHINES);
    }
    /** Fed only from one side, round a corner (see the class's note): which side, looking the way it carries. */
    public static final EnumProperty<Corner> CORNER = EnumProperty.create("corner", Corner.class);
    /** Whether it climbs or descends the way it carries, a block a block (see the class's note). */
    public static final EnumProperty<Slope> SLOPE = EnumProperty.create("slope", Slope.class);
    /** Its height in pixels: a flat belt's top, and a sloped one's at its low end (its rails stand two higher). */
    public static final int HEIGHT = 10;
    /** Its drums' axles' height in pixels: a Motor's shaft height, so a shaft meets its drive square on. */
    public static final int AXLE = 8;
    /**
     * How far a slope's high end's hubs stand out past a flat end's, in pixels: on pillow blocks stood out of the ramp's
     * proud rail (tools/gen_models.py's SLOPE_BEARING_PROUD) - at a flat end's place they turned unseen inside it.
     */
    public static final double HIGH_END_OUT = 1;
    private static final VoxelShape SLAB = Block.box(0, 0, 0, 16, HEIGHT, 16);
    /**
     * A sloped belt's shape, by its slope, drawn facing north: a stair of eight treads under the line of its top, from a
     * flat belt's height at its low end to a block higher at its high one - never above the line, so what rides it is
     * set on the line and stands clear of every tread, and a mob or a player climbs it a tread at a time.
     */
    private static final Map<Slope, Map<Direction, VoxelShape>> RAMPS = new EnumMap<>(Slope.class);

    static {
        VoxelShape up = Shapes.empty();
        for (int i = 0; i < 8; i++) {
            up = Shapes.or(up, Block.box(0, 0, 14 - 2 * i, 16, HEIGHT + 2 * i, 16 - 2 * i));
        }
        Map<Direction, VoxelShape> climbing = Shapes.rotateHorizontal(up);
        RAMPS.put(Slope.UP, climbing);
        Map<Direction, VoxelShape> descending = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            descending.put(facing, climbing.get(facing.getOpposite())); // the same ramp, carried the other way
        }
        RAMPS.put(Slope.DOWN, descending);
    }
    /** The bearing housing a drive meets, on the rail at each side, drawn facing north: the right one east, the left west. */
    private static final Map<Direction, VoxelShape> RIGHT_GEARBOX = Shapes.rotateHorizontal(Block.box(13.5, 3.5, 4.5, 16, 12.5, 11.5));
    private static final Map<Direction, VoxelShape> LEFT_GEARBOX = Shapes.rotateHorizontal(Block.box(0, 3.5, 4.5, 2.5, 12.5, 11.5));

    public ConveyorBeltBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false)
                .setValue(HEAD, true).setValue(TAIL, true).setValue(LEFT_DRIVE, false).setValue(RIGHT_DRIVE, false)
                .setValue(SLOPE, Slope.FLAT).setValue(CORNER, Corner.NONE).setValue(STAND, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RUNNING, HEAD, TAIL, LEFT_DRIVE, RIGHT_DRIVE, SLOPE, CORNER, STAND);
    }

    /** Laid as its item's run says ({@link ConveyorBeltItem}), or the way its player looks, its slope worked out. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (context instanceof ConveyorBeltItem.Continued run) {
            return shaped(this.defaultBlockState().setValue(FACING, run.next.facing()).setValue(SLOPE, run.next.slope()), level, pos);
        }
        Direction facing = context.getHorizontalDirection();
        Player player = context.getPlayer();
        Slope slope = player != null && player.isSecondaryUseActive() ? Slope.FLAT : slopeFor(level, pos, facing);
        return shaped(this.defaultBlockState().setValue(FACING, facing).setValue(SLOPE, slope), level, pos);
    }

    /**
     * Nookworks' Wrench, sneaking, steps its slope round - flat, climbing, descending - so a belt laid wrong is put right
     * where it stands (the user, 2026-11-05); without sneaking the Wrench turns it, as Nookworks' Wrench turns any block.
     * A slope wants the room over it, as when laid.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(net.neoforged.neoforge.common.Tags.Items.TOOLS_WRENCH) || !player.isSecondaryUseActive() || !this.slopes()) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), stack)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            Slope next = nextSlope(level, pos, state.getValue(SLOPE));
            level.setBlockAndUpdate(pos, shaped(state.setValue(SLOPE, next), level, pos));
            player.sendOverlayMessage(Component.translatable("message.nooktech.conveyor_belt.slope." + next.getSerializedName()));
            level.playSound(null, pos, dev.nooktech.registry.TecSounds.MACHINE_WRENCH_SET.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Whether it can be laid climbing or descending: a belt can; a Sorting Tunnel lies flat ({@link SortingTunnelBlock}). */
    protected boolean slopes() {
        return true;
    }

    /** The slope after {@code slope} on the Wrench's round: flat, climbing, descending; a slope skipped with no room over it. */
    public static Slope nextSlope(BlockGetter level, BlockPos pos, Slope slope) {
        boolean room = level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
        return switch (slope) {
            case FLAT -> room ? Slope.UP : Slope.FLAT;
            case UP -> Slope.DOWN;
            case DOWN -> Slope.FLAT;
        };
    }

    /**
     * The slope a belt set down at {@code pos} carrying {@code facing} takes (see the class's note): climbing to a belt
     * one higher ahead that would take from it, or descending from one a block up behind that carries onto it; with
     * neither, climbing a step it faces - a solid top with room over it, taking no items (a chest or a machine it faces
     * is handed into, flat) - else flat. A slope wants the room over it, which its high end reaches into.
     */
    public static Slope slopeFor(Level level, BlockPos pos, Direction facing) {
        if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
            return Slope.FLAT;
        }
        BlockPos aheadUp = pos.relative(facing).above();
        BlockState higher = level.getBlockState(aheadUp);
        boolean climbs = higher.getBlock() instanceof ConveyorBeltBlock && higher.getValue(SLOPE) != Slope.DOWN
                && joins(facing, Slope.UP, higher);
        BlockState feeding = level.getBlockState(pos.relative(facing.getOpposite()).above());
        boolean descends = feeding.getBlock() instanceof ConveyorBeltBlock && feeding.getValue(FACING) == facing
                && feeding.getValue(SLOPE) != Slope.UP;
        if (climbs != descends) {
            return climbs ? Slope.UP : Slope.DOWN;
        }
        if (climbs) {
            return Slope.FLAT; // a belt a block up on both sides: between them, it is a slope of neither
        }
        BlockPos ahead = pos.relative(facing);
        BlockState step = level.getBlockState(ahead);
        boolean steps = !(step.getBlock() instanceof ConveyorBeltBlock) && step.isFaceSturdy(level, ahead, Direction.UP)
                && level.getBlockState(aheadUp).getCollisionShape(level, aheadUp).isEmpty()
                && level.getCapability(Capabilities.Item.BLOCK, ahead, facing.getOpposite()) == null;
        return steps ? Slope.UP : Slope.FLAT;
    }

    /**
     * Its drums, gearboxes and corner as what is round it has them (see the class's note); a sloped belt has no gearbox.
     * Its head is not drummed where it carries into the open side of a corner: its belt runs on into the corner's. Read
     * from {@code state}, not from what stands at {@code pos}: a belt is shaped before it is set down (a player's placing
     * it, /setblock), with nothing there yet - and the belt behind it a level apart, joined by no shape update, never
     * shapes it again.
     */
    static BlockState shaped(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos next = next(level, state, pos);
        boolean head = next == null || state(level, next).getValue(FACING) != facing && !fedRoundCorner(level, next, pos);
        boolean tail = true;
        BlockPos behind = pos.relative(facing.getOpposite());
        int entry = entryLevel(state, pos);
        for (int y = entry; y >= entry - 1; y--) {
            BlockPos from = behind.atY(y);
            BlockState there = state(level, from);
            if (there.getBlock() instanceof ConveyorBeltBlock && there.getValue(FACING) == facing && feeds(level, there, from, state, pos)) {
                tail = false;
            }
        }
        boolean flat = state.getValue(SLOPE) == Slope.FLAT;
        // a Sorting Tunnel's top is its hood: no machine stands on it. A drive meets its sides as a belt's (the user,
        // 2026-11-29), the housing drawn across its outlet there, which it closes (SortingTunnelBlockEntity#takes)
        boolean stand = flat && !(state.getBlock() instanceof SortingTunnelBlock);
        Direction left = facing.getCounterClockWise();
        Direction right = facing.getClockWise();
        Corner corner = tail ? corner(level, state, pos) : Corner.NONE;
        return state.setValue(HEAD, head).setValue(TAIL, tail && corner == Corner.NONE).setValue(CORNER, corner)
                .setValue(LEFT_DRIVE, flat && drives(state(level, pos.relative(left)), left))
                .setValue(RIGHT_DRIVE, flat && drives(state(level, pos.relative(right)), right))
                .setValue(STAND, stand && standsOnBelt(state(level, pos.above())));
    }

    /**
     * Whether {@code next}, at a belt's {@code side}, drives it: a Motor's shaft or a Drive Wheel's axle, as Nookworks'
     * machines read one, or the end of a line of Shafts (a Shaft, a Clutch, a Bevel Gearbox's collar) - each meeting the
     * gearbox drawn on that rail.
     */
    static boolean drives(BlockState next, Direction side) {
        return Drive.drives(next, side) || ShaftLine.drives(next, side);
    }

    /**
     * The corner a flat belt is: the side its one feeder carries into it from, or none if no belt, one from behind, one a
     * level apart or one from each side does (fed from both sides it is a T, drawn as a belt with the feeders drummed on
     * it).
     */
    static Corner corner(BlockGetter level, BlockState state, BlockPos pos) {
        if (state.getValue(SLOPE) != Slope.FLAT) {
            return Corner.NONE;
        }
        Direction facing = state.getValue(FACING);
        Corner corner = Corner.NONE;
        for (BlockPos from : feeders(level, state, pos)) {
            if (from.getY() != pos.getY()) {
                return Corner.NONE;
            }
            Direction side = Direction.getApproximateNearest(from.getX() - pos.getX(), 0, from.getZ() - pos.getZ());
            Corner found = side == facing.getCounterClockWise() ? Corner.LEFT : side == facing.getClockWise() ? Corner.RIGHT : null;
            if (found == null || corner != Corner.NONE) {
                return Corner.NONE;
            }
            corner = found;
        }
        return corner;
    }

    /** Whether the belt at {@code at} is a corner fed by the one at {@code from}, into its open side. */
    private static boolean fedRoundCorner(BlockGetter level, BlockPos at, BlockPos from) {
        BlockState there = state(level, at);
        if (!(there.getBlock() instanceof ConveyorBeltBlock) || from.getY() != at.getY()) {
            return false;
        }
        Direction facing = there.getValue(FACING);
        Corner corner = corner(level, there, at);
        return corner == Corner.LEFT && from.equals(at.relative(facing.getCounterClockWise()))
                || corner == Corner.RIGHT && from.equals(at.relative(facing.getClockWise()));
    }

    /** The level (a block's y) its top starts at, at its back: a block up for a descending belt. */
    static int entryLevel(BlockState state, BlockPos pos) {
        return pos.getY() + (state.getValue(SLOPE) == Slope.DOWN ? 1 : 0);
    }

    /** The level its top ends at, at its front: a block up for a climbing belt. */
    static int exitLevel(BlockState state, BlockPos pos) {
        return pos.getY() + (state.getValue(SLOPE) == Slope.UP ? 1 : 0);
    }

    /**
     * The block what it carries goes on into at its front, at its top's height there: the block ahead, or for a
     * climbing belt the one ahead and above. What it hands into at the end of its run stands there.
     */
    public static BlockPos exit(BlockState state, BlockPos pos) {
        return pos.relative(state.getValue(FACING)).atY(exitLevel(state, pos));
    }

    /**
     * The belt in the way of what it carries off its front, joined or not: the one its {@link #exit} holds, or a
     * descending one under that, whose high back stands there; null with neither.
     */
    static @Nullable BlockPos ahead(BlockGetter level, BlockState state, BlockPos pos) {
        BlockPos exit = exit(state, pos);
        if (state(level, exit).getBlock() instanceof ConveyorBeltBlock) {
            return exit;
        }
        BlockState under = state(level, exit.below());
        return under.getBlock() instanceof ConveyorBeltBlock && under.getValue(SLOPE) == Slope.DOWN ? exit.below() : null;
    }

    /**
     * The belt it carries onto: the one {@link #ahead}, if its top starts where this one's ends, it does not face this
     * one head-on, and - either of them climbing or descending - it carries the same way (a sloped belt is joined only in
     * line); null if none.
     */
    public static @Nullable BlockPos next(BlockGetter level, BlockState state, BlockPos pos) {
        BlockPos ahead = ahead(level, state, pos);
        if (ahead == null) {
            return null;
        }
        BlockState there = state(level, ahead);
        return entryLevel(there, ahead) == exitLevel(state, pos) && joins(state.getValue(FACING), state.getValue(SLOPE), there) ? ahead : null;
    }

    /**
     * Whether a belt {@code state} set at {@code pos} would sit wrong with the belts round it, asked as if it stood there
     * (the world otherwise as it is): a belt in the way ahead it does not carry onto (head-on, a slope across it, a level
     * apart), or a belt carrying into it that would not hand on to it. It may be set so all the same; the preview says so
     * (client BeltPreview; the user, 2026-11-05: 「置けるけど、色で教えてくれる」).
     */
    public static boolean misfits(BlockGetter level, BlockState state, BlockPos pos) {
        BlockGetter as = new BlockGetter() {
            @Override
            public net.minecraft.world.level.block.entity.@Nullable BlockEntity getBlockEntity(BlockPos at) {
                return at.equals(pos) ? null : level.getBlockEntity(at);
            }

            @Override
            public BlockState getBlockState(BlockPos at) {
                return at.equals(pos) ? state : ConveyorBeltBlock.state(level, at);
            }

            @Override
            public net.minecraft.world.level.material.FluidState getFluidState(BlockPos at) {
                return this.getBlockState(at).getFluidState();
            }

            @Override
            public int getHeight() {
                return level.getHeight();
            }

            @Override
            public int getMinY() {
                return level.getMinY();
            }
        };
        if (ahead(as, state, pos) != null && next(as, state, pos) == null) {
            return true;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos from = pos.relative(side).above(dy);
                BlockState there = as.getBlockState(from);
                if (there.getBlock() instanceof ConveyorBeltBlock && pos.equals(ahead(as, there, from)) && !pos.equals(next(as, there, from))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The side things come in at, carried forward: its back, or round a corner the side its one feeder carries in from -
     * so where they go out at, carried backward (a run driven the other way, kinetic.Kinetics).
     */
    public static Direction entrySide(BlockState state) {
        Direction facing = state.getValue(FACING);
        return switch (state.getValue(CORNER)) {
            case LEFT -> facing.getCounterClockWise();
            case RIGHT -> facing.getClockWise();
            case NONE -> facing.getOpposite();
        };
    }

    /**
     * The block what it carries goes into off its back, carried backward, at its top's height there ({@link #exit}'s
     * mirror): what it hands into at the end of a run driven the other way stands there.
     */
    public static BlockPos rear(BlockState state, BlockPos pos) {
        return pos.relative(entrySide(state)).atY(entryLevel(state, pos));
    }

    /**
     * The belt it carries back onto, carried backward: the one that carries into it at its {@link #entrySide} (the one
     * behind it, or its corner's feeder); null if none. Of a T, fed from the sides only, none: carried backward, things
     * go off its back.
     */
    public static @Nullable BlockPos previous(BlockGetter level, BlockState state, BlockPos pos) {
        Direction side = entrySide(state);
        for (BlockPos from : feeders(level, state, pos)) {
            if (from.getX() == pos.getX() + side.getStepX() && from.getZ() == pos.getZ() + side.getStepZ()) {
                return from;
            }
        }
        return null;
    }

    /**
     * The belt in the way of what it carries off its back, carried backward, joined or not ({@link #ahead}'s mirror):
     * the one {@link #rear} holds, or a climbing one under that, whose high front stands there; null with neither.
     */
    static @Nullable BlockPos behind(BlockGetter level, BlockState state, BlockPos pos) {
        BlockPos rear = rear(state, pos);
        if (state(level, rear).getBlock() instanceof ConveyorBeltBlock) {
            return rear;
        }
        BlockState under = state(level, rear.below());
        return under.getBlock() instanceof ConveyorBeltBlock && under.getValue(SLOPE) == Slope.UP ? rear.below() : null;
    }

    /**
     * Whether a belt carrying {@code facing} on a {@code slope} hands on to {@code next}, their levels apart. Into a Sorting
     * Tunnel only straight in line, at its entrance: its sides are where it puts things out, never where they come in.
     */
    private static boolean joins(Direction facing, Slope slope, BlockState next) {
        Direction theirs = next.getValue(FACING);
        if (next.getBlock() instanceof SortingTunnelBlock) {
            return theirs == facing;
        }
        return theirs != facing.getOpposite() && (next.getValue(SLOPE) == Slope.FLAT && slope == Slope.FLAT || theirs == facing);
    }

    /**
     * Whether the belt {@code feeder} at {@code from} carries onto {@code state} at {@code pos} - whether {@code pos} is
     * its {@link #next} with {@code state} standing there - read from {@code state}, not the level at {@code pos}, which
     * may be empty yet (see {@link #shaped}). As {@link #ahead} has it, a belt at its exit is in its way before a
     * descending one under that.
     */
    private static boolean feeds(BlockGetter level, BlockState feeder, BlockPos from, BlockState state, BlockPos pos) {
        BlockPos exit = exit(feeder, from);
        boolean into = exit.equals(pos) || state.getValue(SLOPE) == Slope.DOWN && exit.below().equals(pos)
                && !(state(level, exit).getBlock() instanceof ConveyorBeltBlock);
        return into && entryLevel(state, pos) == exitLevel(feeder, from) && joins(feeder.getValue(FACING), feeder.getValue(SLOPE), state);
    }

    /**
     * The belts carrying onto the one at {@code pos} (whose {@link #next} it is): from behind, or - onto a flat belt -
     * from either side, round a corner.
     */
    static List<BlockPos> feeders(BlockGetter level, BlockState state, BlockPos pos) {
        List<BlockPos> found = new ArrayList<>(2);
        int entry = entryLevel(state, pos);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos column = pos.relative(side);
            for (int y = entry; y >= entry - 1; y--) {
                BlockPos from = column.atY(y);
                BlockState there = state(level, from);
                if (there.getBlock() instanceof ConveyorBeltBlock && there.getValue(FACING) == side.getOpposite()
                        && feeds(level, there, from, state, pos)) {
                    found.add(from);
                }
            }
        }
        return found;
    }

    /**
     * The block at {@code pos}, as air where its chunk is not loaded: what is round a belt is read through loaded chunks
     * only (a run's walk loaded none).
     */
    private static BlockState state(BlockGetter level, BlockPos pos) {
        return level instanceof LevelReader reader && !reader.hasChunkAt(pos) ? Blocks.AIR.defaultBlockState() : level.getBlockState(pos);
    }

    /**
     * A drum's brass hub, turning with it: drawn facing north, on the right (east) rail or the left, its axle's height
     * and its place along the block (0 north, 16 south), and how far out it stands past a flat end's, in pixels.
     */
    public record Hub(boolean right, double axle, double along, double out) {}

    /**
     * The hubs of its drums as it stands (tools/gen_models.py draws the drums): at each drummed end one on each rail - a
     * corner's head on its outer rail only - and a slope's high end's a block up, at its end, standing out past the ramp's
     * rail ({@link #HIGH_END_OUT}).
     */
    public static List<Hub> hubs(BlockState state) {
        List<Hub> hubs = new ArrayList<>();
        Corner corner = state.getValue(CORNER);
        if (corner != Corner.NONE) {
            if (state.getValue(HEAD)) {
                hubs.add(new Hub(corner == Corner.LEFT, AXLE, 2, 0));
            }
            return hubs;
        }
        Slope slope = state.getValue(SLOPE);
        if (state.getValue(HEAD)) {
            boolean high = slope == Slope.UP;
            bothRails(hubs, high ? AXLE + 16 : AXLE, high ? -0.5 : 2, high ? HIGH_END_OUT : 0);
        }
        if (state.getValue(TAIL)) {
            boolean high = slope == Slope.DOWN;
            bothRails(hubs, high ? AXLE + 16 : AXLE, high ? 16.5 : 14, high ? HIGH_END_OUT : 0);
        }
        return hubs;
    }

    private static void bothRails(List<Hub> hubs, double axle, double along, double out) {
        hubs.add(new Hub(true, axle, along, out));
        hubs.add(new Hub(false, axle, along, out));
    }

    /** How high its top is over its foot {@code along} it (0 at its back, 1 at its front), in blocks. */
    public static double topAt(BlockState state, double along) {
        double u = Math.clamp(along, 0.0, 1.0);
        return switch (state.getValue(SLOPE)) {
            case FLAT -> HEIGHT / 16.0;
            case UP -> HEIGHT / 16.0 + u;
            case DOWN -> HEIGHT / 16.0 + 1 - u;
        };
    }

    /**
     * A neighbour changed: its drums and gearboxes looked at again; and if it was the block ahead or behind, what the
     * belt hands into at that end is looked up anew (a chest beside the one it fills made it a double chest).
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (dir == Direction.DOWN) {
            return state;
        }
        if (dir == Direction.UP) {
            return state.setValue(STAND, state.getValue(SLOPE) == Slope.FLAT && !(state.getBlock() instanceof SortingTunnelBlock)
                    && standsOnBelt(neighbourState));
        }
        // (a Sorting Tunnel puts things out at its sides too: what stands there looked up anew)
        if ((dir == state.getValue(FACING) || dir == entrySide(state) || state.getBlock() instanceof SortingTunnelBlock)
                && level.getBlockEntity(pos) instanceof ConveyorBeltBlockEntity belt) {
            belt.frontChanged();
        }
        return shaped(state, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        if (state.getValue(SLOPE) != Slope.FLAT) {
            return RAMPS.get(state.getValue(SLOPE)).get(facing);
        }
        VoxelShape shape = SLAB;
        if (state.getValue(LEFT_DRIVE)) {
            shape = Shapes.or(shape, LEFT_GEARBOX.get(facing));
        }
        if (state.getValue(RIGHT_DRIVE)) {
            shape = Shapes.or(shape, RIGHT_GEARBOX.get(facing));
        }
        return shape;
    }

    /**
     * No way through for a mob, as a slab is none: the game's default took it for open air and mobs walked into its edge,
     * {@link #HEIGHT} pixels high, over the step they take (the r25 check of 2026-11-28, as Nookworks' r25 did for its
     * standing blocks). They still walk over a flat belt as over a slab, a jump up onto its top, and ride it as before -
     * what carries them is the belt's, not their path. The Sorting and Splitter Tunnels are belts in this too, and their
     * roof stands too high to jump onto: mobs go round them.
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /**
     * Mirrored (a structure block's or a schematic's), it carries the mirrored way; what was at its left is at its
     * right.
     */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state.rotate(mirror.getRotation(state.getValue(FACING)));
        if (mirror == Mirror.NONE) {
            return turned;
        }
        Corner corner = state.getValue(CORNER);
        return turned.setValue(LEFT_DRIVE, state.getValue(RIGHT_DRIVE)).setValue(RIGHT_DRIVE, state.getValue(LEFT_DRIVE))
                .setValue(CORNER, corner == Corner.LEFT ? Corner.RIGHT : corner == Corner.RIGHT ? Corner.LEFT : corner);
    }

    /**
     * Set down or turned, a belt can join runs or part them: the drives walk their runs again, and the belts a block up
     * or down beside it - joined to it a level apart, so told of it by no shape update - look at their drums again.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock()) || oldState.getValue(FACING) != state.getValue(FACING)
                || oldState.getValue(SLOPE) != state.getValue(SLOPE)) {
            ConveyorBeltBlockEntity.runsChanged(level);
            reshapeAround(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        // the comparators reading it through a block told it is gone (r24 review, CX-06 / GM-05)
        net.minecraft.world.Containers.updateNeighboursAfterDestroy(state, level, pos);
        ConveyorBeltBlockEntity.runsChanged(level);
        reshapeAround(level, pos);
    }

    /** The belts beside {@code pos} a block up or down: their drums as what is round them now has them. */
    private static void reshapeAround(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int dy = -1; dy <= 1; dy += 2) {
                BlockPos at = pos.relative(side).above(dy);
                BlockState there = level.getBlockState(at);
                if (there.getBlock() instanceof ConveyorBeltBlock) {
                    BlockState shaped = shaped(there, level, at);
                    if (shaped != there) {
                        level.setBlock(at, shaped, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /**
     * An empty hand says over the hotbar what Jade shows of it: running and how fast, or why it stands
     * (kinetic.StatusClick). With anything in hand the click is that thing's.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return StatusClick.use(level, pos, player);
    }

    /**
     * A comparator reads how full it is: 0 with nothing on it, else 1 to 15 as what lies on it comes to a Long Hopper
     * outlet's pile ({@link ConveyorBeltBlockEntity#readSignal}) - so "stop the Crusher when the line backs up" and "something
     * arrived" are built at the belt, as at a chest.
     */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return ConveyorBeltBlockEntity.readSignal(level, pos, state);
    }

    /** Its rollers heard now and then while it runs, softly: a long run is many belts. */
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(RUNNING) ? TecSounds.CONVEYOR_BELT_RUN.get() : null;
    }

    /**
     * Its rollers, now and then - at most once every {@link #RUMBLE_EVERY} ticks for all the belts a player hears, not each
     * belt on its own: a floor of belts became a drone, dozens of rumbles at once (r21 review, D13-2). As loud and as
     * often as the player's machine-sound settings ask, none at 0, and counted among the few work sounds a second that
     * may start (Nookworks' WorkSounds, as its machines' own; the sound check of 2026-11-14, A8, and the self-review of
     * 2026-11-15: the frequency setting and the cap were left out).
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        SoundEvent sound = this.workSound(state);
        long now = level.getGameTime();
        float volume = dev.nookworks.machine.WorkSounds.volume();
        if (sound != null && volume > 0.0F && (now - lastRumble >= RUMBLE_EVERY || now < lastRumble)
                && random.nextFloat() < dev.nookworks.machine.WorkSounds.chance(0.1F) && dev.nookworks.machine.WorkSounds.mayStart(now)) {
            lastRumble = now;
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, net.minecraft.sounds.SoundSource.BLOCKS, volume,
                    0.9F + random.nextFloat() * 0.2F, false);
        }
    }

    /** The game time a belt was last heard here (the client's own: animateTick is). */
    private static long lastRumble;
    private static final int RUMBLE_EVERY = 16;

    /** A corner's open side, looking the way it carries: none, or the side its one feeder comes in from. */
    public enum Corner implements StringRepresentable {
        NONE("none"),
        LEFT("left"),
        RIGHT("right");

        private final String name;

        Corner(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    /** Whether it climbs or descends the way it carries, or lies flat. */
    public enum Slope implements StringRepresentable {
        FLAT("flat"),
        UP("up"),
        DOWN("down");

        private final String name;

        Slope(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConveyorBeltBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, TecBlockEntities.CONVEYOR_BELT.get(),
                level.isClientSide() ? ConveyorBeltBlockEntity::clientTick : ConveyorBeltBlockEntity::serverTick);
    }
}

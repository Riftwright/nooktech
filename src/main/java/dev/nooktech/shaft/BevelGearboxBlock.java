package dev.nooktech.shaft;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.kinetic.Spin;
import dev.nooktech.kinetic.StatusClick;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.Crankable;
import dev.nookworks.machine.Drive;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * Bevel Gearbox: a small cabinet in Nookworks' frame - the gearbox drawn on a Conveyor Belt's rail where a drive meets
 * it - with a brass collar on its {@link #INPUT} face and its {@link #OUTPUT} face, its bevel gears inside turning a line
 * of shafts round a corner (or straight on). It finds its own way into what is round it (the user, 2026-11-03: it was hard
 * to set - the Wrench turning the whole box reached a few of its pairs of faces only, and a box set down on the ground
 * looked down): set down, its faces go to the two things beside it that meet it ({@link #meets}: a piece's end, a Motor
 * pointing in, a Drive Wheel on the line, a machine driven from that side); one only, its input there and its output the
 * way the player looks most, off that line; none, its input against what it was set on, as ever. Something that meets it
 * set beside it later takes a face of it not yet joined to anything, turned to it ({@link #placedBeside}) - never one
 * that is. Nookworks' Wrench, crouching or not, makes the face clicked one of its two: the face not joined to anything
 * goes there (both joined, its output; neither, its output, its input taking the output's old face, so two clicks set
 * both); clicked on its input or output, its output goes on round.
 * <p>
 * Which face is which is how it was set: a line runs through it either way.
 */
public class BevelGearboxBlock extends Block implements EntityBlock, ShaftLine.Piece {
    public static final EnumProperty<Direction> INPUT = EnumProperty.create("input", Direction.class);
    public static final EnumProperty<Direction> OUTPUT = EnumProperty.create("output", Direction.class);
    /** The way round its output goes, clicked on one of its faces: the Wrench's own (the sides clockwise, then down, up). */
    private static final List<Direction> ROUND = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN,
            Direction.UP);
    private static final VoxelShape CABINET = Block.box(4, 4, 4, 12, 12, 12);

    public BevelGearboxBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(INPUT, Direction.NORTH).setValue(OUTPUT, Direction.EAST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(INPUT, OUTPUT);
    }

    @Override
    public List<Direction> ports(BlockState state) {
        return List.of(state.getValue(INPUT), state.getValue(OUTPUT));
    }

    /** Its bevel pair (kinetic.Spin#bevel): an output on one side of the input turns the other way to one on the opposite side. */
    @Override
    public int transfer(BlockState state, Direction in, Direction out) {
        return in == out ? 1 : Spin.bevel(in, out, 1);
    }

    /**
     * Whether its input may be on {@code input} and its output on {@code output}: any two faces for a gearbox (straight on
     * too); Hobson's Joint bends only at a right angle.
     */
    protected boolean allows(Direction input, Direction output) {
        return input != output;
    }

    /**
     * Whether what is at its face {@code side}, at {@code pos}, meets that face: a piece of a line with an end there, a
     * Motor pointing in or a Drive Wheel on the line (as Nookworks' Drive reads one), or a machine with a handle driven
     * from that side - a flat Conveyor Belt from below too, which a gearbox under it is what drives it from there.
     */
    public static boolean meets(LevelReader level, BlockPos pos, Direction side) {
        BlockPos at = pos.relative(side);
        if (!level.hasChunkAt(at)) {
            return false;
        }
        BlockState there = level.getBlockState(at);
        if (ShaftLine.isPiece(there)) {
            return ShaftLine.hasPort(there, side.getOpposite());
        }
        if (Drive.drives(there, side)) {
            return true;
        }
        BlockEntity machine = level.getBlockEntity(at);
        if (machine instanceof ConveyorBeltBlockEntity && side == Direction.UP) {
            return there.getValue(ConveyorBeltBlock.SLOPE) == ConveyorBeltBlock.Slope.FLAT;
        }
        return machine instanceof Crankable crankable && !(machine instanceof ShaftBlockEntity) && crankable.drivenFrom(side.getOpposite());
    }

    /**
     * Set down: its faces to the two things round it that meet it ({@link #meets}) - the one it is set against first, then
     * the way the player looks - its input a Motor's or a Drive Wheel's face, else a line's, before a machine's; one only,
     * its input there and its output the way the player looks most, off that line; none, its input against what it was set
     * on.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction against = context.getClickedFace().getOpposite();
        // the way the player looks, nearest first (the context's own list puts the face clicked first)
        Direction[] looks = context.getPlayer() != null ? Direction.orderedByNearest(context.getPlayer()) : context.getNearestLookingDirections();
        List<Direction> order = new ArrayList<>();
        order.add(against);
        for (Direction look : looks) {
            if (!order.contains(look)) {
                order.add(look);
            }
        }
        List<Direction> found = order.stream().filter(side -> meets(level, pos, side)).toList();
        for (int i = 0; i < found.size(); i++) {
            for (int j = i + 1; j < found.size(); j++) {
                Direction one = found.get(i);
                Direction other = found.get(j);
                boolean swap = rank(level, pos, other) < rank(level, pos, one);
                Direction input = swap ? other : one;
                Direction output = swap ? one : other;
                if (this.allows(input, output)) {
                    return this.defaultBlockState().setValue(INPUT, input).setValue(OUTPUT, output);
                }
            }
        }
        Direction input = found.isEmpty() ? against : found.getFirst();
        Direction output = input.getClockWise(Direction.Axis.Y);
        for (Direction look : looks) {
            if (look.getAxis() != input.getAxis()) {
                output = look;
                break;
            }
        }
        if (output.getAxis() == input.getAxis()) {
            output = Direction.UP;
        }
        return this.defaultBlockState().setValue(INPUT, input).setValue(OUTPUT, output);
    }

    /** Which of two faces that meet it is its input set down: a drive's (0) before a piece's (1) before a machine's (2). */
    private static int rank(LevelReader level, BlockPos pos, Direction side) {
        BlockState there = level.getBlockState(pos.relative(side));
        return Drive.drives(there, side) ? 0 : ShaftLine.isPiece(there) ? 1 : 2;
    }

    /**
     * Something set down at its face {@code side} (GearboxPlacing): where it meets that face and that face is neither of its
     * two, a face of it joined to nothing turns to it - its output, both free - never one joined to something. Where the
     * one that may go cannot (Hobson's Joint, straight on), it stays.
     */
    public static void placedBeside(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BevelGearboxBlock box) || ShaftLine.hasPort(state, side) || !meets(level, pos, side)) {
            return;
        }
        Direction input = state.getValue(INPUT);
        Direction output = state.getValue(OUTPUT);
        if (!meets(level, pos, output) && box.allows(input, side)) {
            level.setBlockAndUpdate(pos, state.setValue(OUTPUT, side));
        } else if (!meets(level, pos, input) && box.allows(side, output)) {
            level.setBlockAndUpdate(pos, state.setValue(INPUT, side));
        }
    }

    /**
     * Nookworks' Wrench, crouching or not: the face clicked made one of its two ({@link #clicked}). Each wears the Wrench a
     * point, as Nookworks' turns do, and is said over the hotbar ({@link #said}), as the Wrench says a pipe's side. A click
     * that changes nothing (Hobson's Joint asked for a face straight on from its joined output) wears nothing, sounds
     * nothing and says nothing - and is still taken, not passed on: passed, the Wrench would go on to turn the whole box
     * as it turns another mod's block (its rotate), the turn the Wrench no longer gives it.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), stack)) {
            return InteractionResult.FAIL;
        }
        BlockState next = this.clicked(level, pos, state, hit.getDirection());
        if (next == state) {
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, next);
            player.sendOverlayMessage(said(state, next));
            level.playSound(null, pos, TecSounds.MACHINE_WRENCH_SET.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * An empty hand says over the hotbar what Jade shows of it: what its line turns and how fast, or why it turns nothing
     * (kinetic.StatusClick); the Wrench, above, turns it.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return StatusClick.use(level, pos, player);
    }

    /**
     * What a Wrench use that took it from {@code before} to {@code next} says: the face its input went to, where only that
     * moved; else the face its output is on (the face clicked). Faces in Nookworks' words for them.
     */
    public static Component said(BlockState before, BlockState next) {
        boolean input = before.getValue(INPUT) != next.getValue(INPUT) && before.getValue(OUTPUT) == next.getValue(OUTPUT);
        Direction face = next.getValue(input ? INPUT : OUTPUT);
        return Component.translatable(input ? "message.nooktech.gearbox.input" : "message.nooktech.gearbox.output",
                Component.translatable("direction.nookworks." + face.getSerializedName()));
    }

    /**
     * The Wrench clicked on its face {@code clicked}: that face made one of its two - its input going there where its
     * output is joined to something ({@link #meets}) and its input is not, else its output - with neither joined, its
     * input going where its output was, so the last two faces clicked are its two.
     * Clicked on its input or output, its output on round ({@link #outputOn}). Where the face may not take the one that
     * goes (Hobson's Joint, straight on): its input stays; its output goes as the Wrench put it there before - Hobson's on
     * past it.
     */
    protected BlockState clicked(LevelReader level, BlockPos pos, BlockState state, Direction clicked) {
        Direction input = state.getValue(INPUT);
        Direction output = state.getValue(OUTPUT);
        if (clicked == input || clicked == output) {
            return this.outputOn(state, clicked);
        }
        boolean outputJoined = meets(level, pos, output);
        if (outputJoined && !meets(level, pos, input)) {
            return this.allows(clicked, output) ? state.setValue(INPUT, clicked) : state;
        }
        // neither joined: the face clicked before (its output) and the one clicked now become its two, so two clicks set
        // both its faces wherever they are wanted
        if (!outputJoined && !meets(level, pos, input) && this.allows(output, clicked)) {
            return state.setValue(INPUT, output).setValue(OUTPUT, clicked);
        }
        return this.allows(input, clicked) ? state.setValue(OUTPUT, clicked) : this.outputOn(state, clicked);
    }

    /** Its output where the Wrench puts it clicked on {@code clicked} (a face of its own, or straight on): {@link #outputTo}. */
    protected BlockState outputOn(BlockState state, Direction clicked) {
        return outputTo(state, clicked);
    }

    /** Its output on the face {@code clicked}; or on round (skipping its input), clicked on its input or output. */
    public static BlockState outputTo(BlockState state, Direction clicked) {
        Direction input = state.getValue(INPUT);
        Direction output = state.getValue(OUTPUT);
        if (clicked != input && clicked != output) {
            return state.setValue(OUTPUT, clicked);
        }
        int at = ROUND.indexOf(output);
        for (int i = 1; i <= ROUND.size(); i++) {
            Direction next = ROUND.get((at + i) % ROUND.size());
            if (next != input) {
                return state.setValue(OUTPUT, next);
            }
        }
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(INPUT, rotation.rotate(state.getValue(INPUT))).setValue(OUTPUT, rotation.rotate(state.getValue(OUTPUT)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(INPUT, mirror.mirror(state.getValue(INPUT))).setValue(OUTPUT, mirror.mirror(state.getValue(OUTPUT)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.or(CABINET, stub(state.getValue(INPUT)), stub(state.getValue(OUTPUT)));
    }

    /** A collar and the shaft out of it to the face {@code side}. */
    private static VoxelShape stub(Direction side) {
        double lo = 5.5;
        double hi = 10.5;
        return switch (side) {
            case NORTH -> Block.box(lo, lo, 0, hi, hi, 4);
            case SOUTH -> Block.box(lo, lo, 12, hi, hi, 16);
            case WEST -> Block.box(0, lo, lo, 4, hi, hi);
            case EAST -> Block.box(12, lo, lo, 16, hi, hi);
            case DOWN -> Block.box(lo, 0, lo, hi, 4, hi);
            case UP -> Block.box(lo, 12, lo, hi, 16, hi);
        };
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShaftBlockEntity(pos, state);
    }
}

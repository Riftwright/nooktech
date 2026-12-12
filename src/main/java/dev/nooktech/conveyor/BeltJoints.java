package dev.nooktech.conveyor;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.conveyor.ConveyorBeltBlock.Corner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The gearbox where a belt carries onto another belt's side: the two are one run and turn together, and nothing showed it
 * (the user, 2026-12-12, of a belt with no shaft to it: 「なぜか動くんだ。どこにもつながってないのに」; of two prototypes,
 * 「B案で進めてください」). At each rail of the carrying belt's drummed end, over it and over the other belt's rail: the
 * housing a Motor's shaft goes into, with the drum's hub turning in its ring. A belt whose own belt runs on into the next -
 * in line, or round a corner - has none, nor one that ends at a wall, a chest or a belt facing it.
 * <p>
 * Read from what is round it, as its supports are ({@link ConveyorSupports}), and drawn with them
 * (client.ConveyorSupportModel; the hubs, client.ConveyorBeltRenderer): nothing of it is in the block state. The models
 * are tools/gen_models.py's, {@code block/conveyor_support/joint_left} and {@code joint_right}.
 */
public final class BeltJoints {
    /** Its models' names under {@code block/conveyor_support/}, drawn facing north: on its left (west) rail and its right. */
    public static final String LEFT = "joint_left", RIGHT = "joint_right";
    /** How far out a drum's hub stands in a gearbox's ring past a plain end's, in pixels: a quarter proud of the ring. */
    public static final double HUB_OUT = 0.8;

    private BeltJoints() {}

    /** The gearboxes of the belt {@code state} at {@code pos}, as the names of their models. */
    public static List<String> of(BlockGetter level, BlockPos pos, BlockState state) {
        List<String> out = new ArrayList<>(2);
        if (at(level, pos, state, false)) {
            out.add(LEFT);
        }
        if (at(level, pos, state, true)) {
            out.add(RIGHT);
        }
        return out;
    }

    /**
     * Whether a gearbox stands at the belt's right (or left) rail: where it carries onto another's side, on the outer rail
     * only of a corner (a post stands at its inner one). Where two belts side by side carry onto one, the gearbox between
     * them is the left belt's alone: each its own, the two stood in one another.
     */
    public static boolean at(BlockGetter level, BlockPos pos, BlockState state, boolean right) {
        if (!joined(level, pos, state) || state.getValue(ConveyorBeltBlock.CORNER) == (right ? Corner.RIGHT : Corner.LEFT)) {
            return false;
        }
        if (right) {
            return true;
        }
        Direction facing = state.getValue(ConveyorBeltBlock.FACING);
        BlockPos beside = pos.relative(facing.getCounterClockWise());
        BlockState there = level.getBlockState(beside);
        return !(there.getBlock() instanceof ConveyorBeltBlock && there.getValue(ConveyorBeltBlock.FACING) == facing
                && at(level, beside, there, true));
    }

    /** Whether the belt's drummed end carries onto another belt: its side, as only there is an end that carries on drummed. */
    private static boolean joined(BlockGetter level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof ConveyorBeltBlock && state.getValue(ConveyorBeltBlock.HEAD)
                && ConveyorBeltBlock.next(level, state, pos) != null;
    }
}

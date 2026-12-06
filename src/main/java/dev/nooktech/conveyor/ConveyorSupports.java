package dev.nooktech.conveyor;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.conveyor.ConveyorBeltBlock.Corner;
import dev.nooktech.conveyor.ConveyorBeltBlock.Slope;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What holds a Conveyor Belt up, from what is round it rather than from its block state (a property for it would have
 * multiplied the belt's states many times over): the belt's client model adds these parts as it is drawn
 * (dev.nooktech.client.ConveyorSupportModel), so they follow the ground, the walls and the ceiling as they change.
 * <p>
 * At each of its spots ({@link #SPOTS}, by its shape), each side on its own: a leg down to the ground under that spot,
 * the ground's top found as much as half a block down (a slab, a belt under it) and the leg drawn to it, rounded to the
 * next {@link #DROP_STEP} pixels down so it stands a pixel into the ground rather than over it; where nothing is there,
 * a bracket to a wall on that side, where the spot takes one; with no wall either, a hanger rod to a ceiling over a flat
 * belt with no machine on it; else nothing - the frame alone. A pair of legs is braced across at their feet. The models
 * are tools/gen_models.py's conveyor_supports, under {@code block/conveyor_support/}.
 */
public final class ConveyorSupports {
    /** How far down a leg looks for ground under the block it stands in, in pixels. */
    public static final int MAX_DROP = 8;
    /** A leg's length goes in steps of this many pixels (each step a model of its own). */
    public static final int DROP_STEP = 2;

    /**
     * A spot a belt is held up at, drawn facing north (its left the west rail): the z its legs stand along, posts two
     * across at the rail's outer edge or legs one and a half in from it, and whether it takes a brace, a bracket and a
     * hanger. The same table as tools/gen_models.py's SUPPORT_SPOTS.
     */
    public record Spot(String name, double z0, double z1, boolean post, boolean brace, boolean bracket, boolean hanger) {
        double x0(boolean left) {
            return post ? (left ? 0 : 14) : (left ? 0.25 : 14.25);
        }

        double x1(boolean left) {
            return x0(left) + (post ? 2 : 1.5);
        }

        /** Whether its bracket reaches up into the block above (a slope's high end's). */
        boolean high() {
            return name.startsWith("high");
        }
    }

    public static final Spot BODY = new Spot("body", 7, 9, false, true, true, true);
    public static final Spot HEAD = new Spot("head", 1, 3, false, false, false, false);
    public static final Spot TAIL = new Spot("tail", 13, 15, false, false, false, false);
    public static final Spot POST_HEAD = new Spot("post_head", 0, 2, true, false, false, false);
    public static final Spot POST_TAIL = new Spot("post_tail", 14, 16, true, false, false, false);
    public static final Spot HIGH_UP = new Spot("high_up", 0.25, 2.25, false, true, true, false);
    public static final Spot HIGH_DOWN = new Spot("high_down", 13.75, 15.75, false, true, true, false);
    public static final Spot MID = new Spot("mid", 7, 9, false, true, true, false);
    public static final List<Spot> SPOTS = List.of(BODY, HEAD, TAIL, POST_HEAD, POST_TAIL, HIGH_UP, HIGH_DOWN, MID);

    private ConveyorSupports() {}

    /** Every support model's name under {@code block/conveyor_support/}, for the client to load them all. */
    public static List<String> allModels() {
        List<String> out = new ArrayList<>();
        for (Spot spot : SPOTS) {
            for (String side : new String[] {"left", "right"}) {
                for (int drop = 0; drop <= MAX_DROP; drop += DROP_STEP) {
                    out.add(spot.name() + "_" + side + "_leg" + drop);
                }
                if (spot.bracket()) {
                    out.add(spot.name() + "_" + side + "_bracket");
                }
                if (spot.hanger()) {
                    out.add(spot.name() + "_" + side + "_hanger");
                }
            }
            if (spot.brace()) {
                for (int drop = 0; drop <= MAX_DROP; drop += DROP_STEP) {
                    out.add(spot.name() + "_brace" + drop);
                }
            }
        }
        return out;
    }

    /**
     * The supports of the belt {@code state} at {@code pos}, as the names of their models (drawn facing north, turned to
     * its facing by the caller).
     */
    public static List<String> of(BlockGetter level, BlockPos pos, BlockState state) {
        List<String> out = new ArrayList<>();
        if (!(state.getBlock() instanceof ConveyorBeltBlock)) {
            return out;
        }
        Direction facing = state.getValue(ConveyorBeltBlock.FACING);
        Slope slope = state.getValue(ConveyorBeltBlock.SLOPE);
        Corner corner = state.getValue(ConveyorBeltBlock.CORNER);
        boolean head = state.getValue(ConveyorBeltBlock.HEAD);
        boolean tail = state.getValue(ConveyorBeltBlock.TAIL);
        boolean ceiling = slope == Slope.FLAT && !state.getValue(ConveyorBeltBlock.STAND) && level.getBlockState(pos.above())
                .isFaceSturdy(level, pos.above(), Direction.DOWN, SupportType.CENTER);
        if (slope != Slope.FLAT) {
            boolean climbs = slope == Slope.UP;
            add(out, level, pos, facing, climbs ? HIGH_UP : HIGH_DOWN, true, true, false);
            add(out, level, pos, facing, MID, true, true, false);
            // its low end's pillow blocks where it is drummed: the tail climbing, the head descending
            if (climbs ? tail : head) {
                add(out, level, pos, facing, climbs ? TAIL : HEAD, true, true, false);
            }
            return out;
        }
        if (corner == Corner.NONE) {
            add(out, level, pos, facing, BODY, true, true, ceiling);
            if (head) {
                add(out, level, pos, facing, HEAD, true, true, false);
            }
            if (tail) {
                add(out, level, pos, facing, TAIL, true, true, false);
            }
            return out;
        }
        // a corner: fed from its right, its outside the left rail - a leg there, its head's pillow block on that rail
        // where drummed, its posts at the outer tail corner and the inner head corner; from its left, the mirror
        boolean outerLeft = corner == Corner.RIGHT;
        add(out, level, pos, facing, BODY, outerLeft, !outerLeft, ceiling);
        add(out, level, pos, facing, POST_TAIL, outerLeft, !outerLeft, false);
        add(out, level, pos, facing, POST_HEAD, !outerLeft, outerLeft, false);
        if (head) {
            add(out, level, pos, facing, HEAD, outerLeft, !outerLeft, false);
        }
        return out;
    }

    /** The supports at one spot, on the sides asked for: legs where there is ground, else a bracket, else a hanger. */
    private static void add(List<String> out, BlockGetter level, BlockPos pos, Direction facing, Spot spot, boolean left,
            boolean right, boolean ceiling) {
        int leftDrop = left ? drop(level, pos, facing, spot, true) : -1;
        int rightDrop = right ? drop(level, pos, facing, spot, false) : -1;
        for (int i = 0; i < 2; i++) {
            boolean isLeft = i == 0;
            if (isLeft ? !left : !right) {
                continue;
            }
            int drop = isLeft ? leftDrop : rightDrop;
            String side = isLeft ? "left" : "right";
            if (drop >= 0) {
                out.add(spot.name() + "_" + side + "_leg" + drop);
            } else if (spot.bracket() && wall(level, pos, facing, spot, isLeft)) {
                out.add(spot.name() + "_" + side + "_bracket");
            } else if (spot.hanger() && ceiling) {
                out.add(spot.name() + "_" + side + "_hanger");
            }
        }
        if (spot.brace() && leftDrop >= 0 && rightDrop >= 0) {
            out.add(spot.name() + "_brace" + Math.min(leftDrop, rightDrop)); // at the feet of the shorter leg
        }
    }

    /**
     * How far under the block the ground is beneath a leg at {@code spot} on that side, in pixels rounded up to
     * {@link #DROP_STEP}; -1 where nothing is there within {@link #MAX_DROP}.
     */
    static int drop(BlockGetter level, BlockPos pos, Direction facing, Spot spot, boolean left) {
        BlockPos below = pos.below();
        VoxelShape ground = level.getBlockState(below).getCollisionShape(level, below, CollisionContext.empty());
        if (ground.isEmpty()) {
            return -1;
        }
        double[] box = turned(spot.x0(left), spot.z0(), spot.x1(left), spot.z1(), facing);
        for (int d = 0; d <= MAX_DROP; d++) {
            VoxelShape row = Shapes.box(box[0] / 16, (15 - d) / 16.0, box[1] / 16, box[2] / 16, (16 - d) / 16.0, box[3] / 16);
            if (Shapes.joinIsNotEmpty(ground, row, BooleanOp.AND)) {
                return (d + DROP_STEP - 1) / DROP_STEP * DROP_STEP;
            }
        }
        return -1;
    }

    /** Whether a wall stands at that side for a bracket: a sturdy face toward the belt, beside it (a slope's high end's: beside the block above). */
    private static boolean wall(BlockGetter level, BlockPos pos, Direction facing, Spot spot, boolean left) {
        Direction side = left ? facing.getCounterClockWise() : facing.getClockWise();
        BlockPos at = (spot.high() ? pos.above() : pos).relative(side);
        return level.getBlockState(at).isFaceSturdy(level, at, side.getOpposite(), SupportType.CENTER);
    }

    /** A footprint x0..x1, z0..z1 drawn facing north, turned to {@code facing} as the models are: {x0, z0, x1, z1}. */
    static double[] turned(double x0, double z0, double x1, double z1, Direction facing) {
        int turns = switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
        for (int i = 0; i < turns; i++) {
            // a quarter turn clockwise seen from above: (x, z) to (16 - z, x)
            double nx0 = 16 - z1, nx1 = 16 - z0, nz0 = x0, nz1 = x1;
            x0 = nx0;
            x1 = nx1;
            z0 = nz0;
            z1 = nz1;
        }
        return new double[] {x0, z0, x1, z1};
    }
}

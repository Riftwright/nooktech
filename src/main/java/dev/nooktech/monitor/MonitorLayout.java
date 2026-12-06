package dev.nooktech.monitor;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which screen a Monitor Controller drives (the user's drawing, 2026-10-28: the controller at the screen's lower right).
 * <p>
 * The rule: the panel directly above the controller, facing the way it faces, is the screen's bottom-right corner (right
 * as one looking at the screen sees it). From there the screen is the largest rectangle of panels, all facing that way,
 * that grows to the left and up from that corner - at most {@link #MAX_WIDTH} wide and {@link #MAX_HEIGHT} tall; of two
 * the same size, the wider. Along its bottom row it stops short of a panel that has another controller under it: that
 * panel is the corner of a screen of its own, so a wall of panels is split between controllers by where they stand.
 * A gap, a panel turned another way, or a corner it cannot reach makes it the largest whole rectangle short of it.
 */
public final class MonitorLayout {
    public static final int MAX_WIDTH = 16;
    public static final int MAX_HEIGHT = 9;

    /** A screen's size in panels; none is 0 x 0. */
    public record Rect(int width, int height) {
        public static final Rect NONE = new Rect(0, 0);

        public int panels() {
            return this.width * this.height;
        }

        public boolean isNone() {
            return this.width <= 0 || this.height <= 0;
        }
    }

    /** Whether there is a panel of the screen {@code left} panels to the left of its corner and {@code up} panels above it. */
    @FunctionalInterface
    public interface Panels {
        boolean at(int left, int up);
    }

    /** The largest rectangle with its bottom-right corner at (0, 0) of {@code panels}. */
    public static Rect largest(Panels panels) {
        Rect best = Rect.NONE;
        int width = MAX_WIDTH;
        for (int up = 0; up < MAX_HEIGHT; up++) {
            int run = 0;
            while (run < width && panels.at(run, up)) {
                run++;
            }
            width = run;
            if (width == 0) {
                break;
            }
            // growing taller only narrows it: the first of a size found is the wider
            if (width * (up + 1) > best.panels()) {
                best = new Rect(width, up + 1);
            }
        }
        return best;
    }

    /** Which way is left on a screen facing {@code facing}, for one looking at it. */
    public static Direction left(Direction facing) {
        return facing.getClockWise();
    }

    /** The bottom-right panel's place for a controller at {@code controller}. */
    public static BlockPos corner(BlockPos controller) {
        return controller.above();
    }

    /** The screen the controller at {@code controller}, facing {@code facing}, drives in {@code level}. */
    public static Rect find(Level level, BlockPos controller, Direction facing) {
        BlockPos corner = corner(controller);
        Direction left = left(facing);
        return largest((across, up) -> {
            BlockPos pos = corner.relative(left, across).above(up);
            if (!level.isLoaded(pos) || !isPanel(level.getBlockState(pos), facing)) {
                return false;
            }
            // another controller's corner, along the bottom row: its own screen begins there
            return up > 0 || across == 0 || !isController(level.getBlockState(pos.below()), facing);
        });
    }

    /** The panel {@code across} to the left and {@code up} above the corner of a controller's screen. */
    public static BlockPos panel(BlockPos controller, Direction facing, int across, int up) {
        return corner(controller).relative(left(facing), across).above(up);
    }

    public static boolean isPanel(@Nullable BlockState state, Direction facing) {
        return state != null && state.getBlock() instanceof MonitorScreenBlock && state.getValue(MonitorScreenBlock.FACING) == facing;
    }

    public static boolean isController(@Nullable BlockState state, Direction facing) {
        return state != null && state.getBlock() instanceof MonitorControllerBlock && state.getValue(MonitorControllerBlock.FACING) == facing;
    }

    private MonitorLayout() {}
}

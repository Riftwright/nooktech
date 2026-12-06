package dev.nooktech.power;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The faces a battery's screen shows beside its gauge (TecMachineScreen): its box unfolded as one standing before the
 * gauge sees it - the top over the front, the left and the right either side of it and the back beyond the right, the
 * bottom under it - each face a cell with its terminal as the block wears it (taking in, giving out, off) and the front
 * its gauge. Only shown: Nookworks' Wrench sets the faces, as it sets a pipe's sides. Here, in common code, so the tests
 * can see the cells keep clear of the screen's bar and figures. A Large Battery's box is two blocks high: a row of sides
 * for each half, its terminals set apart ({@link #TALL_CELLS}).
 */
public final class BatteryFaceMap {
    /** The cells' top left corner on the screen, and each cell's size: a 6-pixel terminal in a frame. */
    public static final int X = 124;
    public static final int Y = 30;
    public static final int CELL = 10;
    public static final int STEP = CELL + 1;
    public static final int WIDTH = 4 * STEP - 1;
    public static final int HEIGHT = 3 * STEP - 1;
    /** How far the bar and the figures beside the cells keep from them. */
    public static final int GAP = 6;

    /**
     * One face's cell: its side ({@code null} for the front, its gauge), its top left corner on the screen, and for a Large
     * Battery the half it is on ({@code null} for a one-block battery).
     */
    public record Cell(BatteryBlock.@Nullable Side side, int x, int y, @Nullable DoubleBlockHalf half) {
        public Cell(BatteryBlock.@Nullable Side side, int x, int y) {
            this(side, x, y, null);
        }

        /** The way this face looks in the world when the battery's front looks {@code facing}. */
        public Direction toward(Direction facing) {
            return this.side == null ? facing : this.side.toward(facing);
        }
    }

    public static final List<Cell> CELLS = List.of(
            new Cell(BatteryBlock.Side.TOP, X + STEP, Y),
            new Cell(BatteryBlock.Side.LEFT, X, Y + STEP),
            new Cell(null, X + STEP, Y + STEP),
            new Cell(BatteryBlock.Side.RIGHT, X + 2 * STEP, Y + STEP),
            new Cell(BatteryBlock.Side.BACK, X + 3 * STEP, Y + STEP),
            new Cell(BatteryBlock.Side.BOTTOM, X + STEP, Y + 2 * STEP));

    /** A Large Battery's net's top, a row higher than a one-block battery's so its four rows sit in the bay. */
    public static final int TALL_Y = Y - 6;

    /**
     * A Large Battery's: the top over the upper front, a row of the upper half's sides and front (its gauge), the lower
     * half's under it, the bottom under the lower front - each side a cell for each half, as each half has its terminal.
     */
    public static final List<Cell> TALL_CELLS = List.of(
            new Cell(BatteryBlock.Side.TOP, X + STEP, TALL_Y, DoubleBlockHalf.UPPER),
            new Cell(BatteryBlock.Side.LEFT, X, TALL_Y + STEP, DoubleBlockHalf.UPPER),
            new Cell(null, X + STEP, TALL_Y + STEP, DoubleBlockHalf.UPPER),
            new Cell(BatteryBlock.Side.RIGHT, X + 2 * STEP, TALL_Y + STEP, DoubleBlockHalf.UPPER),
            new Cell(BatteryBlock.Side.BACK, X + 3 * STEP, TALL_Y + STEP, DoubleBlockHalf.UPPER),
            new Cell(BatteryBlock.Side.LEFT, X, TALL_Y + 2 * STEP, DoubleBlockHalf.LOWER),
            new Cell(null, X + STEP, TALL_Y + 2 * STEP, DoubleBlockHalf.LOWER),
            new Cell(BatteryBlock.Side.RIGHT, X + 2 * STEP, TALL_Y + 2 * STEP, DoubleBlockHalf.LOWER),
            new Cell(BatteryBlock.Side.BACK, X + 3 * STEP, TALL_Y + 2 * STEP, DoubleBlockHalf.LOWER),
            new Cell(BatteryBlock.Side.BOTTOM, X + STEP, TALL_Y + 3 * STEP, DoubleBlockHalf.LOWER));

    /** The cells of a battery, a Large one's ({@code tall}) or a one-block one's. */
    public static List<Cell> cells(boolean tall) {
        return tall ? TALL_CELLS : CELLS;
    }

    /** Where the bar and the figures beside the cells end, from {@code x}: their room. */
    public static int room(int x) {
        return X - GAP - x;
    }

    private BatteryFaceMap() {}
}

package dev.nooktech.databank;

/**
 * The scrolling of the Data Bank page's mob grid (client/databank/DataBankPage), its sums apart so a GameTest can check
 * them: rows scrolled by the wheel a row a notch, kept between the top and the last full page; the scroll mark's knob, as
 * tall as the share of the rows shown, at its place down the track; and the row a knob dragged to a height stands for.
 */
public final class GridScroll {
    /** The shortest the knob is drawn, in pixels, so a long book still has one to take hold of. */
    public static final int MIN_KNOB = 6;

    private GridScroll() {}

    /** The rows {@code count} entries take, {@code columns} a row. */
    public static int rows(int count, int columns) {
        return count <= 0 ? 0 : (count + columns - 1) / columns;
    }

    /** The furthest the grid scrolls, in rows: its last page full, {@code shown} rows shown at once (0 if all fit). */
    public static int max(int count, int columns, int shown) {
        return Math.max(0, rows(count, columns) - shown);
    }

    /** {@code scroll} kept between 0 and {@code max}. */
    public static int clamp(int scroll, int max) {
        return Math.clamp(scroll, 0, Math.max(0, max));
    }

    /** The scroll after a turn of the wheel by {@code delta} (up positive): a row a notch, up towards the top. */
    public static int wheel(int scroll, double delta, int max) {
        return clamp(scroll - (int) Math.signum(delta), max);
    }

    /** The knob's height in a track {@code track} pixels tall, {@code shown} of {@code total} rows in view. */
    public static int knob(int track, int shown, int total) {
        if (total <= shown || total <= 0) {
            return track;
        }
        return Math.min(track, Math.max(MIN_KNOB, track * shown / total));
    }

    /** The knob's top, from the track's top, at scroll {@code scroll} of {@code max}. */
    public static int knobTop(int track, int knob, int scroll, int max) {
        return max <= 0 ? 0 : (track - knob) * clamp(scroll, max) / max;
    }

    /**
     * The scroll the knob stands for when dragged with its middle to {@code y} pixels below the track's top: the nearest
     * row, kept within the grid.
     */
    public static int fromKnob(double y, int track, int knob, int max) {
        int travel = track - knob;
        if (max <= 0 || travel <= 0) {
            return 0;
        }
        double at = (y - knob / 2.0) / travel;
        return clamp((int) Math.round(at * max), max);
    }
}

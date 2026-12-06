package dev.nooktech.client.monitor;

import java.util.Arrays;

import dev.nooktech.monitor.MonitorVisualizer;
import dev.nooktech.monitor.VisualizerBands;

/**
 * The shapes a Monitor's visualizer page is made of, laid out for a screen {@code w} by {@code h} blocks from its
 * bottom-left corner: its ground, and over it one of the types (MonitorVisualizer) - bars cut into segments, bars about a
 * middle line with their reflection, thin lines about a middle line, a disc with bars round it, or what just sounded
 * falling from the top. All of plain coloured quads in three planes (ground, shapes, the cuts across the bars), so the
 * world's screen (MonitorRenderer) and the controller's preview (MonitorScreen) draw the one layout.
 * <p>
 * Quiet, each type rests as a row of dim dots or stubs where its bars would stand: the screen is seen to be on.
 */
public final class VisualizerDraw {
    public static final int GROUND = 0;
    public static final int SHAPES = 1;
    public static final int CUTS = 2;
    private static final int WHITE = 0xFFFFFFFF;
    /** How long ago each row of the falling type sounded, a row to the next, in seconds. */
    public static final double FALL_STEP = 0.09;

    /** The bands' levels as they were {@code ago} seconds before now, into {@code out}. */
    @FunctionalInterface
    public interface Levels {
        void at(double ago, float[] out);

        /**
         * The falling type's row {@code row}: the levels at the middle of step {@code row} of its clock (FALL_STEP long),
         * {@code ago} seconds before now. Worked out as {@link #at} unless kept: a row once a few steps past (the sound
         * of that moment all heard) stands as it was, and need not be worked out again at each frame as it falls.
         */
        default void row(long row, double ago, float[] out) {
            this.at(ago, out);
        }
    }

    /** Quads gathered to be drawn: four corners each, counter-clockwise from the front, a colour at each, and a plane. */
    public static final class Quads {
        private float[] corners = new float[8 * 256];
        private int[] colours = new int[4 * 256];
        private byte[] planes = new byte[256];
        private int count;

        public void clear() {
            this.count = 0;
        }

        public int count() {
            return this.count;
        }

        /** Corner {@code corner} (0 to 3) of quad {@code quad}: its x, its y. */
        public float x(int quad, int corner) {
            return this.corners[quad * 8 + corner * 2];
        }

        public float y(int quad, int corner) {
            return this.corners[quad * 8 + corner * 2 + 1];
        }

        public int colour(int quad, int corner) {
            return this.colours[quad * 4 + corner];
        }

        public int plane(int quad) {
            return this.planes[quad];
        }

        void quad(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy, int ab, int cd, int plane) {
            if (this.count == this.planes.length) {
                this.corners = Arrays.copyOf(this.corners, this.corners.length * 2);
                this.colours = Arrays.copyOf(this.colours, this.colours.length * 2);
                this.planes = Arrays.copyOf(this.planes, this.planes.length * 2);
            }
            int at = this.count * 8;
            this.corners[at] = ax;
            this.corners[at + 1] = ay;
            this.corners[at + 2] = bx;
            this.corners[at + 3] = by;
            this.corners[at + 4] = cx;
            this.corners[at + 5] = cy;
            this.corners[at + 6] = dx;
            this.corners[at + 7] = dy;
            int c = this.count * 4;
            this.colours[c] = ab;
            this.colours[c + 1] = ab;
            this.colours[c + 2] = cd;
            this.colours[c + 3] = cd;
            this.planes[this.count++] = (byte) plane;
        }

        /** An upright box, {@code low} its colour along its foot and {@code high} along its top. */
        void box(float x0, float y0, float x1, float y1, int low, int high, int plane) {
            if (x1 > x0 && y1 > y0) {
                this.quad(x0, y0, x1, y0, x1, y1, x0, y1, low, high, plane);
            }
        }
    }

    /**
     * Lays the page out into {@code out}: {@code type} in colour {@code colour} on ground {@code back} (MonitorVisualizer's
     * numbers), across {@code w} by {@code h} blocks, of the sound {@code levels} gives; {@code seconds} a clock that runs
     * on evenly, which the falling type moves by.
     */
    public static void layout(Quads out, MonitorVisualizer look, float w, float h, Levels levels, double seconds) {
        int colour = MonitorVisualizer.colourArgb(look.colour());
        int back = MonitorVisualizer.backArgb(look.back());
        out.box(0, 0, w, h, back, back, GROUND);
        float margin = Math.min(w, h) * 0.07F;
        float x0 = margin;
        float y0 = margin;
        float aw = w - 2 * margin;
        float ah = h - 2 * margin;
        if (aw <= 0 || ah <= 0) {
            return;
        }
        float[] bands = new float[VisualizerBands.BANDS];
        if (look.type() != MonitorVisualizer.FALL) {
            levels.at(0, bands);
        }
        switch (look.type()) {
            case MonitorVisualizer.MIRROR -> mirror(out, bands, colour, back, x0, y0, aw, ah);
            case MonitorVisualizer.LINES -> lines(out, bands, colour, x0, y0, aw, ah);
            case MonitorVisualizer.DISC -> disc(out, bands, colour, back, w / 2, h / 2, Math.min(aw, ah) / 2);
            case MonitorVisualizer.FALL -> fall(out, bands, levels, colour, back, x0, y0, aw, ah, seconds);
            default -> bars(out, bands, colour, back, x0, y0, aw, ah);
        }
    }

    /** How many bars a width of {@code blocks} takes: eight to a block, from eight to the bands' thirty-two. */
    private static int barsAcross(float blocks) {
        return Math.clamp(Math.round(blocks * 8), 8, VisualizerBands.BANDS);
    }

    /** Bar {@code i} of {@code n}'s level: the highest of the bands it stands for. */
    private static float bar(float[] bands, int i, int n) {
        int from = i * bands.length / n;
        int to = Math.max(from + 1, (i + 1) * bands.length / n);
        float level = 0;
        for (int band = from; band < to && band < bands.length; band++) {
            level = Math.max(level, bands[band]);
        }
        return level;
    }

    /** The level at {@code at} among the bands (fractions between two of them). */
    private static float between(float[] bands, float at) {
        float clamped = Math.clamp(at, 0.0F, bands.length - 1.0F);
        int low = (int) clamped;
        int high = Math.min(low + 1, bands.length - 1);
        return bands[low] + (bands[high] - bands[low]) * (clamped - low);
    }

    private static void bars(Quads out, float[] bands, int colour, int back, float x0, float y0, float aw, float ah) {
        int n = barsAcross(aw);
        float pitch = aw / n;
        float width = pitch * 0.7F;
        int rows = Math.clamp(Math.round(ah * 12), 6, 48);
        float row = ah / rows;
        float cut = row * 0.28F;
        int foot = MonitorVisualizer.dimmed(colour, 0.5F);
        for (int i = 0; i < n; i++) {
            float level = bar(bands, i, n);
            int lit = Math.clamp(Math.round(level * rows), 1, rows);
            float x = x0 + i * pitch + (pitch - width) / 2;
            float top = y0 + lit * row - cut;
            if (lit == 1) {
                // at rest: one dim segment
                int rest = MonitorVisualizer.dimmed(colour, level > 0.02F ? 0.75F : 0.4F);
                out.box(x, y0, x + width, top, rest, rest, SHAPES);
                continue;
            }
            int head = MonitorVisualizer.blended(foot, colour, 0.35F + 0.65F * lit / rows);
            out.box(x, y0, x + width, top - row, foot, head, SHAPES);
            // its top segment a step lighter, as a lit bar's head
            int cap = MonitorVisualizer.blended(colour, WHITE, 0.3F);
            out.box(x, top - row, x + width, top, cap, cap, SHAPES);
        }
        for (int r = 1; r < rows; r++) {
            out.box(x0, y0 + r * row - cut, x0 + aw, y0 + r * row, back, back, CUTS);
        }
    }

    private static void mirror(Quads out, float[] bands, int colour, int back, float x0, float y0, float aw, float ah) {
        int n = barsAcross(aw);
        float pitch = aw / n;
        float width = pitch * 0.7F;
        // the middle line two fifths up: the bars above it, their reflection - shorter and dimmer - below
        float middle = y0 + ah * 0.4F;
        float up = y0 + ah - middle;
        float down = middle - y0;
        int rows = Math.clamp(Math.round(up * 12), 4, 40);
        float row = up / rows;
        float cut = row * 0.28F;
        int rowsDown = Math.max(1, (int) (down / row));
        int foot = MonitorVisualizer.dimmed(colour, 0.6F);
        for (int i = 0; i < n; i++) {
            float level = bar(bands, i, n);
            int lit = Math.clamp(Math.round(level * rows), 1, rows);
            float x = x0 + i * pitch + (pitch - width) / 2;
            boolean rest = lit == 1 && level <= 0.02F;
            int low = rest ? MonitorVisualizer.dimmed(colour, 0.4F) : foot;
            int high = rest ? low : MonitorVisualizer.blended(foot, MonitorVisualizer.blended(colour, WHITE, 0.2F), 0.4F + 0.6F * lit / rows);
            out.box(x, middle + cut / 2, x + width, middle + lit * row - cut / 2, low, high, SHAPES);
            int mirrored = Math.min(rowsDown, Math.max(1, Math.round(lit * 0.6F)));
            int near = MonitorVisualizer.blended(back, colour, rest ? 0.2F : 0.38F);
            int far = MonitorVisualizer.blended(back, colour, 0.06F);
            out.box(x, middle - mirrored * row + cut / 2, x + width, middle - cut / 2, far, near, SHAPES);
        }
        for (int r = 1; r < rows; r++) {
            out.box(x0, middle + r * row - cut / 2, x0 + aw, middle + r * row + cut / 2, back, back, CUTS);
        }
        for (int r = 1; r < rowsDown; r++) {
            out.box(x0, middle - r * row - cut / 2, x0 + aw, middle - r * row + cut / 2, back, back, CUTS);
        }
    }

    private static void lines(Quads out, float[] bands, int colour, float x0, float y0, float aw, float ah) {
        int n = Math.clamp(Math.round(aw * 20), 16, 96);
        float pitch = aw / n;
        float width = Math.max(pitch * 0.34F, 0.012F);
        float middle = y0 + ah / 2;
        int bright = MonitorVisualizer.blended(colour, WHITE, 0.25F);
        int end = MonitorVisualizer.dimmed(colour, 0.7F);
        int rest = MonitorVisualizer.dimmed(colour, 0.45F);
        float centre = (n - 1) / 2.0F;
        for (int i = 0; i < n; i++) {
            // the low bands in the middle, the high ones toward each edge: the picture stands even about its centre
            float at = Math.abs(i - centre) / centre * (bands.length - 1);
            float level = between(bands, at);
            float half = level * ah / 2 * 0.96F;
            float x = x0 + i * pitch + (pitch - width) / 2;
            if (half <= width / 2) {
                out.box(x, middle - width / 2, x + width, middle + width / 2, rest, rest, SHAPES);
                continue;
            }
            out.box(x, middle, x + width, middle + half, bright, end, SHAPES);
            out.box(x, middle - half, x + width, middle, end, bright, SHAPES);
        }
    }

    private static void disc(Quads out, float[] bands, int colour, int back, float cx, float cy, float radius) {
        float bass = 0;
        for (int band = 0; band < 6; band++) {
            bass += bands[band] / 6;
        }
        // the disc swells a little with the low bands; the bars stand from just outside it to the screen's short side
        float disc = radius * 0.4F * (1 + 0.1F * bass);
        int segments = 40;
        int face = MonitorVisualizer.blended(back, colour, 0.3F);
        int rim = MonitorVisualizer.blended(back, colour, 0.75F);
        int label = MonitorVisualizer.blended(back, colour, 0.55F);
        for (int i = 0; i < segments; i++) {
            double a = 2 * Math.PI * i / segments;
            double b = 2 * Math.PI * (i + 1) / segments;
            float ax = (float) Math.cos(a);
            float ay = (float) Math.sin(a);
            float bx = (float) Math.cos(b);
            float by = (float) Math.sin(b);
            // a record: its face from the label out to the rim, the rim a lighter ring, the label, and the spindle's hole
            ring(out, cx, cy, ax, ay, bx, by, disc * 0.38F, disc * 0.92F, face, face);
            ring(out, cx, cy, ax, ay, bx, by, disc * 0.92F, disc, rim, rim);
            ring(out, cx, cy, ax, ay, bx, by, disc * 0.1F, disc * 0.38F, label, label);
        }
        int n = radius >= 1.4F ? 64 : radius >= 0.7F ? 48 : 32;
        float from = disc + radius * 0.06F;
        float reach = radius - from;
        float half = (float) (from * Math.sin(Math.PI / n * 0.62));
        int inner = MonitorVisualizer.dimmed(colour, 0.65F);
        int rest = MonitorVisualizer.dimmed(colour, 0.45F);
        for (int i = 0; i < n; i++) {
            // from the top, clockwise: the low bands at the top on both sides, the high ones meeting at the foot
            int k = i < n / 2 ? i : n - 1 - i;
            float level = between(bands, k / (n / 2 - 1.0F) * (bands.length - 1));
            double angle = Math.PI / 2 - 2 * Math.PI * (i + 0.5) / n;
            float dx = (float) Math.cos(angle);
            float dy = (float) Math.sin(angle);
            float px = -dy * half;
            float py = dx * half;
            boolean quiet = level <= 0.03F;
            float to = from + Math.max(level, 0.04F) * reach;
            int tip = quiet ? rest : MonitorVisualizer.blended(colour, WHITE, 0.15F * level);
            int root = quiet ? rest : inner;
            out.quad(cx + dx * from - px, cy + dy * from - py, cx + dx * to - px, cy + dy * to - py,
                    cx + dx * to + px, cy + dy * to + py, cx + dx * from + px, cy + dy * from + py, root, tip, SHAPES);
            // corners above run root, tip, tip, root: the colours are given in pairs, so the pairs are turned to match
            turn(out);
        }
    }

    /** The last quad's colours turned a corner on: for one whose first and last corners share a colour, not its first two. */
    private static void turn(Quads out) {
        int at = (out.count - 1) * 4;
        int first = out.colours[at];
        int third = out.colours[at + 2];
        out.colours[at] = first;
        out.colours[at + 1] = third;
        out.colours[at + 2] = third;
        out.colours[at + 3] = first;
    }

    /** A piece of a ring about ({@code cx}, {@code cy}) between two directions, from radius {@code r0} to {@code r1}. */
    private static void ring(Quads out, float cx, float cy, float ax, float ay, float bx, float by, float r0, float r1, int in, int outer) {
        out.quad(cx + ax * r0, cy + ay * r0, cx + ax * r1, cy + ay * r1, cx + bx * r1, cy + by * r1, cx + bx * r0, cy + by * r0, in, outer, SHAPES);
        turn(out);
    }

    private static void fall(Quads out, float[] bands, Levels levels, int colour, int back, float x0, float y0, float aw, float ah, double seconds) {
        int cols = barsAcross(aw);
        int rows = Math.clamp(Math.round(ah * 8), 6, 32);
        float cellW = aw / cols;
        float cellH = ah / rows;
        float padX = cellW * 0.14F;
        float padY = cellH * 0.14F;
        float top = y0 + ah;
        // the rows slide down evenly: each stands for one step of time, and the newest comes in at the top edge - row k
        // the middle of step (newest - k), the same moment as long as it falls: the two newest worked out at each frame
        // (a note just heard may still come into the second), those below them kept (Levels#row; 33 rows of up to 256
        // notes each at every frame took a 16 x 9 screen half a millisecond, 2026-12-05)
        double step = seconds / FALL_STEP;
        long newest = (long) Math.floor(step);
        float phase = (float) (step - Math.floor(step));
        boolean any = false;
        for (int k = 0; k <= rows; k++) {
            float yTop = Math.min(top, top - (k - 1 + phase) * cellH - padY);
            float yFoot = Math.max(y0, top - (k + phase) * cellH + padY);
            if (yTop - yFoot < cellH * 0.08F) {
                continue;
            }
            double ago = Math.max(0, (k - 0.5 + phase) * FALL_STEP);
            if (k < 2) {
                levels.at(ago, bands);
            } else {
                levels.row(newest - k, ago, bands);
            }
            float fade = (float) Math.pow(Math.max(0, 1 - (k + phase) / (rows + 1.0F)), 1.25);
            for (int c = 0; c < cols; c++) {
                float light = bar(bands, c, cols) * fade;
                if (light < 0.05F) {
                    continue;
                }
                any = true;
                int cell = MonitorVisualizer.blended(back, k == 0 ? MonitorVisualizer.blended(colour, WHITE, 0.2F) : colour, Math.min(1, light * 1.1F));
                out.box(x0 + c * cellW + padX, yFoot, x0 + (c + 1) * cellW - padX, yTop, cell, cell, SHAPES);
            }
        }
        if (!any) {
            // at rest: a row of dim dots along the top, where the sound comes in
            int rest = MonitorVisualizer.dimmed(colour, 0.4F);
            float dot = Math.min(cellW - 2 * padX, cellH - 2 * padY);
            for (int c = 0; c < cols; c++) {
                float x = x0 + c * cellW + (cellW - dot) / 2;
                out.box(x, top - padY - dot, x + dot, top - padY, rest, rest, SHAPES);
            }
        }
    }

    private VisualizerDraw() {}
}

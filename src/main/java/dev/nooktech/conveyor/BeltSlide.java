package dev.nooktech.conveyor;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.kinetic.Spin;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A running belt's moving textures, and where each stands between two ticks.
 * <p>
 * The belt, its corner and its drums' lagging are textures slid along (tools/textures/gen_tec.py's conveyor motions): a
 * frame a tick, each the first slid a tick's way on, at each speed a run goes and either way. The game steps such a
 * texture with the client's ticks, twenty times a second, while what the belt carries is drawn every frame - so the cargo
 * glided and the belt under it went in jumps. The client (client.BeltSurface) draws the texture again each frame, slid as far as the
 * part of the tick gone by: the frames are kept {@link #FINE} times finer than the art, so the slide between two ticks has
 * places to stand, and a frame at a whole tick is the texture's own frame - checked by a test, frame by frame.
 * <p>
 * Nothing here touches the client: the sums are tested on the server.
 */
public final class BeltSlide {
    /** Fine pixels a pixel of the art: a moving texture's frames are drawn this many times finer than its art. */
    public static final int FINE = 4;
    /** A frame's side, in fine pixels. */
    public static final int SIZE = 16 * FINE;

    /** The three moving textures, each at a bare Motor's pace the way it was laid (what the running models have). */
    public enum Kind {
        BELT("conveyor_belt_moving"),
        CORNER("conveyor_belt_corner_moving"),
        DRUM("conveyor_drum_moving");

        /** The texture's name at a bare Motor's pace, forward. */
        public final String texture;

        Kind(String texture) {
            this.texture = texture;
        }
    }

    /**
     * The speeds a moving texture is drawn at, each forward and backward, in half turns as a run's number (kinetic.Spin):
     * x1, x1.5, x2, x3, x4 - a Motor's gears - and x8, x16.
     */
    private static final int[] SPEEDS = {2, 3, 4, 6, 8, 16, 32};
    /** How many motions a moving texture has: each speed, forward and backward. */
    public static final int MOTIONS = SPEEDS.length * 2;

    private BeltSlide() {}

    /** A moving texture's motions' names, in the order {@link #motionIndex} counts them: forward x1 is the texture itself. */
    public static List<String> motionNames(String moving) {
        List<String> names = new ArrayList<>();
        for (int speed : SPEEDS) {
            names.add(speed == Spin.BARE ? moving : moving + "_f" + tag(speed));
            names.add(moving + "_r" + tag(speed));
        }
        return names;
    }

    /** A speed (half turns) as the textures name it: "2" for x2, "1_5" for x1.5. */
    private static String tag(int speed) {
        return speed % Spin.BARE == 0 ? String.valueOf(speed / Spin.BARE) : (speed / Spin.BARE) + "_5";
    }

    /** Which of the motions a run's is drawn with: its speed (rounded down to one drawn) and way. */
    public static int motionIndex(int motion) {
        int speed = Math.abs(motion);
        int at = 0;
        for (int i = 0; i < SPEEDS.length; i++) {
            if (speed >= SPEEDS[i]) {
                at = i;
            }
        }
        return at * 2 + (motion < 0 ? 1 : 0);
    }

    /** Whether the motion {@code index} is one run backward. */
    public static boolean back(int index) {
        return index % 2 == 1;
    }

    /**
     * Pixels of the art a tick the kind slides at the motion {@code index}: the belt and its corner two at a bare Motor's
     * pace, a block in eight ticks as it carries; the drum's grooves one, and at x1.5 as at x2 (gen_tec.py's drum_frames).
     */
    public static int step(Kind kind, int index) {
        int speed = SPEEDS[index / 2];
        return kind == Kind.DRUM ? Math.max(1, (speed + 1) / 2) : speed;
    }

    /** Pixels of the art after which the kind's texture is itself again: the belt's sixteen rows, the drum's four grooves. */
    public static int period(Kind kind) {
        return kind == Kind.DRUM ? 4 : 16;
    }

    /** How many places the kind's slide has: its period in fine pixels. */
    public static int places(Kind kind) {
        return period(kind) * FINE;
    }

    /**
     * How far the kind has slid, in fine pixels (under {@link #places}), at a tick of a clock and the part of a tick
     * since: at a whole tick as far as the texture's frame of that tick.
     */
    public static int slid(Kind kind, int index, long tick, float partial) {
        int step = step(kind, index);
        int period = period(kind);
        long whole = Math.floorMod(tick, (long) period) * step % period;
        float part = Math.min(1.0F, Math.max(0.0F, partial));
        return (int) ((whole * FINE + (long) Math.floor(part * step * FINE)) % (period * FINE));
    }

    /**
     * The kind's frame slid {@code slid} fine pixels its way, into {@code out}: each a {@link #SIZE}-square picture, row
     * after row.
     *
     * @param back  whether the run goes backward: the same texture slid the other way
     * @param base  the first frame of the texture slid: the belt's for a belt and for a corner, the drum's for a drum
     * @param joint for a corner, its own first frame: its mitre's steel strip and the strip's shadow stand still, and
     *              are taken from it; null otherwise
     */
    public static void draw(Kind kind, boolean back, int slid, int[] base, int[] joint, int[] out) {
        int s = Math.floorMod(back ? -slid : slid, SIZE);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int at = y * SIZE + x;
                switch (kind) {
                    // slid north: what was s rows on is here
                    case BELT -> out[at] = base[(y + s) % SIZE * SIZE + x];
                    // rolled on: the grooves s columns on are here
                    case DRUM -> out[at] = base[y * SIZE + (x + s) % SIZE];
                    case CORNER -> {
                        // gen_tec.py's belt_corner, in the art's pixels: the belt going on north this side of the mitre,
                        // the one coming in beyond it the same tile turned, the joint between them
                        int ax = x / FINE;
                        int ay = y / FINE;
                        int sum = ax + ay;
                        if (sum == 15 || sum == 14 && ax >= 2 && ax <= 13) {
                            out[at] = joint[at];
                        } else if (sum < 15) {
                            out[at] = base[(y + s) % SIZE * SIZE + x];
                        } else {
                            out[at] = base[(x + s) % SIZE * SIZE + (SIZE - 1 - y)];
                        }
                    }
                }
            }
        }
    }

    /** A square picture {@code size} a side at half the size, each pixel the mean of four as the game makes its mipmaps. */
    public static int[] halved(int[] image, int size) {
        int half = size / 2;
        int[] out = new int[half * half];
        for (int y = 0; y < half; y++) {
            for (int x = 0; x < half; x++) {
                int at = 2 * y * size + 2 * x;
                out[y * half + x] = ARGB.meanLinear(image[at], image[at + 1], image[at + size], image[at + size + 1]);
            }
        }
        return out;
    }

    // which motions a running belt was last seen at, by the client's belts as they tick: the client thread's alone
    private static final long NEVER = Long.MIN_VALUE;
    private static final long[][] SEEN = new long[Kind.values().length][MOTIONS];

    static {
        for (long[] kind : SEEN) {
            java.util.Arrays.fill(kind, NEVER);
        }
    }

    /** A running belt of this state, going {@code motion}, ticked on the client at {@code gameTime}. */
    static void seen(BlockState state, int motion, long gameTime) {
        int index = motionIndex(motion);
        // a corner's models have the plain belt's faces too, beside its mitred top
        SEEN[Kind.BELT.ordinal()][index] = gameTime;
        if (state.getValue(ConveyorBeltBlock.CORNER) != ConveyorBeltBlock.Corner.NONE) {
            SEEN[Kind.CORNER.ordinal()][index] = gameTime;
        }
        if (state.getValue(ConveyorBeltBlock.HEAD) || state.getValue(ConveyorBeltBlock.TAIL)) {
            SEEN[Kind.DRUM.ordinal()][index] = gameTime;
        }
    }

    /** Whether a belt showing the kind at the motion {@code index} ran on the client within the last second. */
    public static boolean running(Kind kind, int index, long gameTime) {
        long at = SEEN[kind.ordinal()][index];
        return at != NEVER && Math.abs(gameTime - at) <= 20;
    }
}

package dev.nooktech.kinetic;

import net.minecraft.core.Direction;

/**
 * Which way and how fast a thing turns, as a signed whole number: its speed in half Motor turns ({@link #BARE}, 2, a
 * bare Motor's; 3 one with a gold speed gear, x1.5; 8 one with a velarium one, x4), signed by the right-hand rule about the positive end of its axis - plus turns
 * anticlockwise seen from that end, as Nookworks draws every drive ({@code DriveSource}: about the positive end). So
 * two things on one axis, coupled end to end, carry the same number whichever way they face, and a gear between two
 * axes says what it makes of the number ({@link #bevel}).
 * <p>
 * A belt's run carries a number of its own: its speed, plus the way it was laid, minus back against it
 * ({@link #forward}).
 */
public final class Spin {
    private Spin() {}

    /**
     * A bare Motor's number: the number counts half turns, so a Motor's gentle gears (x1.5, x2, x3, x4 - the user,
     * 2026-11-03: a geared Motor sped belts and lines up sixteen times over) are each a whole number. What goes at a
     * number's pace takes it over this: a belt's {@code SPEED}, a turn's {@link #DEGREES_PER_TICK}, {@link #rpm}.
     */
    public static final int BARE = 2;

    /** +1 for a direction toward the positive end of its axis, -1 toward the negative. */
    public static int sign(Direction direction) {
        return direction.getAxisDirection().getStep();
    }

    /**
     * A Motor's shaft, pointing {@code facing}: run forward ({@code sense} +1) it turns clockwise seen from its shaft's
     * end, as an electric motor's rating plate has it - every Motor alike, whichever way it is set - and reversed the
     * other way; {@code speed} turns.
     */
    public static int motor(Direction facing, int sense, int speed) {
        return -sign(facing) * sense * speed;
    }

    /** The sense ({@code +1} forward) of a Motor pointing {@code facing} turning {@code spin} ({@link #motor}'s inverse). */
    public static int motorSense(Direction facing, int spin) {
        return spin == 0 ? 1 : Integer.signum(-sign(facing) * spin);
    }

    /**
     * Through a right-angle gear pair, from the shaft at face {@code in} to the one at face {@code out} (each the way its
     * shaft points out of the box): two bevel wheels meshing turn opposite ways about their own shafts' outer ends, so a
     * shaft out of either side of the box turns its own way. The same either way through, and straight through (faces
     * opposite) the number comes out as it went in, as along a shaft.
     */
    public static int bevel(Direction in, Direction out, int spin) {
        return -sign(in) * sign(out) * spin;
    }

    /**
     * How a belt carrying {@code facing} has its drums turn to carry the way it was laid, about the positive end of
     * their axle (across it): its top, over the drum, going {@code facing}. The run's number is a drum's times this.
     */
    public static int forward(Direction facing) {
        return facing.getAxis() == Direction.Axis.Z ? sign(facing) : -sign(facing);
    }

    /**
     * How a belt carrying {@code facing} has a shaft meeting it at its {@code side} turn, for its run's number (each about
     * its own axis's positive end): at a rail, on its drums' axle, so {@link #forward}; from below, through the bevel pair
     * in its pan, turning that up to an axle out to its left. The same either way: a shaft turning the belt, or the belt
     * turning a shaft.
     */
    public static int belt(Direction facing, Direction side) {
        if (side == Direction.DOWN) {
            return forward(facing) * bevel(Direction.DOWN, facing.getCounterClockWise(), 1);
        }
        return forward(facing);
    }

    /** A Motor turn's degrees a tick at speed 1, as Nookworks draws its shaft (MotorBlockEntity.DEGREES_PER_TICK). */
    public static final float DEGREES_PER_TICK = 9.0F;

    /**
     * The fastest a shaft is drawn going round, in half Motor turns: four turns, 36 degrees a tick. A Motor's shaft, a line of Shafts
     * and a Drive Wheel's axle are square, alike every quarter turn; at x8 (72 degrees a tick) one steps more than an
     * eighth of a turn between frames at twenty or thirty frames a second and is seen turning backward. So what turns
     * faster is drawn at this, its work and what it carries kept at its speed - and every piece draws from its drive's
     * angle, so they stay in step.
     */
    public static final int DRAWN_MOST = 4 * BARE;

    /** {@code spin} as drawn: its way, at most {@link #DRAWN_MOST} (half turns, as the number). */
    public static int drawn(int spin) {
        return Integer.signum(spin) * Math.min(Math.abs(spin), DRAWN_MOST);
    }

    /** A Motor's speed in revolutions a minute, as its screen and Jade say it: thirty a turn of speed (45 at x1.5). */
    public static int rpm(int speed) {
        return Math.abs(speed) * 30 / BARE;
    }

    /** Degrees a tick a thing turning {@code spin} (half turns, as the number) goes round: {@link #DEGREES_PER_TICK} a turn. */
    public static double degrees(int spin) {
        return spin * (double) DEGREES_PER_TICK / BARE;
    }
}

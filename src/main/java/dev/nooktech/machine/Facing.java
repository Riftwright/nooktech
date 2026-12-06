package dev.nooktech.machine;

import net.minecraft.core.Direction;

/** How a block facing one way is drawn turned: its models are drawn facing south. */
public final class Facing {
    /** The turn about the vertical a block facing {@code facing} is drawn with, in degrees clockwise from above. */
    public static float yaw(Direction facing) {
        return switch (facing) {
            case WEST -> 90;
            case NORTH -> 180;
            case EAST -> 270;
            default -> 0;
        };
    }

    private Facing() {}
}

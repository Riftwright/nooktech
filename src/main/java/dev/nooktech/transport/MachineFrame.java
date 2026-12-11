package dev.nooktech.transport;

import java.util.Locale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/**
 * Ways told from a machine rather than by the compass (the user, 2026-12-10: 「東西南北とか言われてもぱっとわかりにくいかな。
 * …機械から見て前とか右とか書いてあげたほうが親切かも」): its front, its own right and left - looking out of its front, as the
 * Sorting Tunnels' left and right are the belt's (「当然機械から見て右でしょ。機械の設定なんだから。」) - its back, up and down.
 * A machine standing on the floor faces one of the four ways round.
 */
public final class MachineFrame {
    private MachineFrame() {}

    /** A way from the machine, in the order a click turns an exit through them. */
    public enum Way {
        FRONT, RIGHT, BACK, LEFT, UP, DOWN;

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public Way next() {
            Way[] all = values();
            return all[(this.ordinal() + 1) % all.length];
        }
    }

    /** {@code front} as a machine on the floor faces: one of the four ways round (north for any other). */
    public static Direction level(Direction front) {
        return front.getAxis().isHorizontal() ? front : Direction.NORTH;
    }

    /** The machine's own right, facing {@code front}: a step clockwise, seen from above. */
    public static Direction right(Direction front) {
        return level(front).getClockWise();
    }

    /** The offset {@code forward} to its front, {@code right} to its right and {@code up}; negative the other way. */
    public static BlockPos toWorld(Direction front, int forward, int right, int up) {
        Direction f = level(front);
        Direction r = right(front);
        return new BlockPos(f.getStepX() * forward + r.getStepX() * right, up, f.getStepZ() * forward + r.getStepZ() * right);
    }

    /** {@code offset} told from the machine: how far to its front, to its right and up (negative: back, left, down). */
    public static int[] toFrame(Direction front, BlockPos offset) {
        Direction f = level(front);
        Direction r = right(front);
        return new int[] {offset.getX() * f.getStepX() + offset.getZ() * f.getStepZ(), offset.getX() * r.getStepX() + offset.getZ() * r.getStepZ(),
                offset.getY()};
    }

    /** Which way from the machine {@code direction} is. */
    public static Way way(Direction front, Direction direction) {
        Direction f = level(front);
        if (direction == Direction.UP) {
            return Way.UP;
        }
        if (direction == Direction.DOWN) {
            return Way.DOWN;
        }
        return direction == f ? Way.FRONT : direction == f.getOpposite() ? Way.BACK : direction == right(f) ? Way.RIGHT : Way.LEFT;
    }

    /** The direction {@code way} from a machine facing {@code front} is. */
    public static Direction direction(Direction front, Way way) {
        Direction f = level(front);
        return switch (way) {
            case FRONT -> f;
            case BACK -> f.getOpposite();
            case RIGHT -> right(f);
            case LEFT -> right(f).getOpposite();
            case UP -> Direction.UP;
            case DOWN -> Direction.DOWN;
        };
    }

    /** The next way round from {@code direction} (a click on an exit's turn): front, right, back, left, up, down. */
    public static Direction turned(Direction front, Direction direction) {
        return direction(front, way(front, direction).next());
    }

    /** {@code offset} in words from the machine: 「前12・左5・上2」. */
    public static Component describeOffset(Direction front, BlockPos offset) {
        int[] at = toFrame(front, offset);
        Way[][] ways = {{Way.FRONT, Way.BACK}, {Way.RIGHT, Way.LEFT}, {Way.UP, Way.DOWN}};
        Component[] parts = new Component[3];
        for (int axis = 0; axis < 3; axis++) {
            Way way = at[axis] >= 0 ? ways[axis][0] : ways[axis][1];
            parts[axis] = Component.translatable("gui.nooktech.transporter.offset.part",
                    Component.translatable("gui.nooktech.transporter.way." + way.key()), Math.abs(at[axis]));
        }
        return Component.translatable("gui.nooktech.transporter.offset", (Object[]) parts);
    }

    /** {@code direction} in words from the machine, the compass beside a way round: 「前（西）」, 「上」. */
    public static Component describe(Direction front, Direction direction) {
        Way way = way(front, direction);
        Component name = Component.translatable("gui.nooktech.transporter.way." + way.key());
        return direction.getAxis().isHorizontal()
                ? Component.translatable("gui.nooktech.transporter.way.compass", name,
                        Component.translatable("gui.nooktech.transporter.facing." + direction.getSerializedName()))
                : name;
    }
}

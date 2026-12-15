package dev.nooktech.shaft;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.kinetic.Kinetics;
import dev.nooktech.kinetic.WheelReach;
import dev.nookworks.drive.DriveWheelBlock;
import dev.nookworks.drive.DriveWheelBlockEntity;
import dev.nookworks.machine.Crankable;
import dev.nookworks.machine.Drive;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A line of Shafts, Clutches and Bevel Gearboxes: pieces joined end to end, each with two ends ({@link #ports}) - a
 * shaft's and a clutch's the two ends of its axis, a gearbox's its input and output faces - one piece's end meeting the
 * next one's. Strictly one in and one out (the user, 2026-10-27: belts share, shafts carry): a line never branches, so
 * at one end a drive - a Nookworks Motor pointing in, or a Drive Wheel on the line's axis, as Nookworks' {@link Drive}
 * reads one - and at the other the one machine with a handle ({@link Crankable}) it turns, from a side that machine is
 * driven from. The Motor pays for the line as for that one machine. A line between a drive and a Drive Wheel on its
 * axis, or between two wheels, is an axle instead ({@link Status#WHEELS}; the user, 2026-10-31: a Motor's line into a
 * wheel turns its wheels and what they turn, as the Motor's own shaft does): the Motor reaches the wheels through it
 * (kinetic.WheelReach) and turns their machines itself, each paid for as Nookworks' Motor pays for its wheels'.
 * <p>
 * A Conveyor Belt whose run something turns drives a line at its gearbox (its side, or a Bevel Gearbox under it) that
 * no Motor or turned wheel drives (the user, 2026-10-31: 「すでに動いているコンベアに、シャフトをつけたら、シャフトが回るべき」):
 * at the run's speed and way, turning the handled machine at the line's far end, another belt, or a wheel it is the axle
 * of - paid for by the run's Motor as one of its own machines (kinetic.WheelReach). Between two belts the line is driven
 * from the one whose run something else turns; turned from both, it turns them together, as two drives do.
 * <p>
 * Walked afresh when asked, as Nookworks' DriveNetwork is (a Motor asks every tick; each piece keeps the answer for its
 * tick), through loaded blocks only, at most {@link #MOST} pieces long: a longer line turns nothing. A disengaged Clutch
 * ({@link ClutchBlock#POWERED}) ends the line where it stands, so what is beyond it stands still.
 * <p>
 * The client walks the same way to find what turns each piece (its {@link dev.nookworks.machine.DriveSource}), so the
 * pieces go round with the Motor's shaft, as one.
 */
public final class ShaftLine {
    private ShaftLine() {}

    /** Pieces in one line at most (the user's design: a line up to 16 blocks). */
    public static final int MOST = 16;

    /**
     * Which machine each line turns, and when it was last asked for it: a machine at the end of two lines is turned by
     * the one that had it first, the other standing by (as Nookworks' Motor keeps a machine two motors are set against).
     * Weak, so nothing is held for it; server thread only.
     */
    private static final Map<BlockEntity, Claim> CLAIMS = new WeakHashMap<>();

    private record Claim(BlockPos drive, long tick) {}

    /** Whether {@code state} is a piece of a line. */
    public static boolean isPiece(BlockState state) {
        return state.getBlock() instanceof Piece;
    }

    /** The piece's two ends, or none if it is no piece. */
    public static List<Direction> ports(BlockState state) {
        return state.getBlock() instanceof Piece piece ? piece.ports(state) : List.of();
    }

    /** Whether the line goes on through {@code state}: not a disengaged Clutch. */
    public static boolean passes(BlockState state) {
        return !(state.getBlock() instanceof ClutchBlock) || !state.getValue(ClutchBlock.POWERED);
    }

    /** Whether {@code state}, a piece, has an end at {@code side}. */
    public static boolean hasPort(BlockState state, Direction side) {
        return ports(state).contains(side);
    }

    /**
     * The side of a hand-worked machine at {@code pos} a line ends against - a piece's end pointing into it - among its
     * sides (vertical: the quern's above and below), or {@link Drive#NONE}: Nookworks then draws its axle to the line, as
     * to a Motor's shaft (mixin.DriveMixin).
     */
    public static Drive driveAt(LevelReader level, BlockPos pos, boolean vertical) {
        for (Drive drive : Drive.values()) {
            Direction side = drive.side();
            if (side != null && side.getAxis().isVertical() == vertical && hasPort(level.getBlockState(pos.relative(side)), side.getOpposite())) {
                return drive;
            }
        }
        return Drive.NONE;
    }

    /** A piece's other end: the one that is not {@code in}. */
    static Direction other(BlockState state, Direction in) {
        List<Direction> ports = ports(state);
        return ports.get(0) == in ? ports.get(1) : ports.get(0);
    }

    /**
     * Whether a piece at {@code next}, on a machine's (a belt's) {@code side}, meets it with an end: drawn as a Motor's
     * shaft is, where it meets one (the Conveyor Belt's gearbox).
     */
    public static boolean drives(BlockState next, Direction side) {
        return hasPort(next, side.getOpposite());
    }

    /**
     * One end of a line, walked out from a piece: the last piece and the way out of it - the block {@link #at} beyond is
     * what the line meets there - how many pieces were passed on the way, whether a disengaged Clutch cut it off, and
     * what the pieces on the way made of the turning: the rod going out there turns {@code turn} times (+1 or -1) as the
     * rod at the end it was walked out of (kinetic.Spin's numbers, each about its own axis's positive end). And, drawn on
     * the client, {@code offset}: how far round, in degrees, the Reversing Gears passed set the rod going out from where
     * {@code turn} alone puts it - the rod there stands at {@code turn} x the rod walked out of + {@code offset} (each
     * gear's {@link ShaftBlockEntity#flipOffset}, set as its lever is thrown so nothing beyond it jumps; 0 on the server).
     */
    public record End(BlockPos last, Direction out, int pieces, boolean cut, int turn, float offset) {
        public End(BlockPos last, Direction out, int pieces, boolean cut, int turn) {
            this(last, out, pieces, cut, turn, 0F);
        }

        public BlockPos at() {
            return this.last.relative(this.out);
        }
    }

    /**
     * The pieces of the line through the piece at {@code pos}, itself among them: walked out both ways as {@link #walkOut}
     * walks (to a piece that does not pass the turn on, which is the line's last), for the quest book's long line and line
     * round a corner with a Clutch.
     */
    public static List<BlockState> pieces(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        List<BlockState> found = new java.util.ArrayList<>();
        found.add(state);
        for (Direction port : ports(state)) {
            BlockPos last = pos;
            Direction out = port;
            while (found.size() <= MOST) {
                BlockPos next = last.relative(out);
                if (!level.isLoaded(next)) {
                    break;
                }
                BlockState there = level.getBlockState(next);
                if (!hasPort(there, out.getOpposite())) {
                    break;
                }
                found.add(there);
                if (!passes(there)) {
                    break;
                }
                last = next;
                out = other(there, out.getOpposite());
            }
        }
        return found;
    }

    /** The end reached from the piece at {@code pos} going out through its end {@code port}. */
    public static End walkOut(Level level, BlockPos pos, Direction port) {
        BlockPos last = pos;
        Direction out = port;
        int pieces = 0;
        int turn = 1;
        float offset = 0F;
        while (pieces <= MOST) {
            BlockPos next = last.relative(out);
            if (!level.isLoaded(next)) {
                return new End(last, out, pieces, true, turn, offset);
            }
            BlockState there = level.getBlockState(next);
            if (!hasPort(there, out.getOpposite())) {
                return new End(last, out, pieces, false, turn, offset);
            }
            pieces++;
            if (!passes(there)) {
                return new End(next, out, pieces, true, turn, offset); // its near half turns with this line; nothing beyond it does
            }
            Direction in = out.getOpposite();
            last = next;
            out = other(there, in);
            int through = transfer(there, in, out);
            turn *= through;
            offset = through * offset + offsetThrough(level, next, there, in);
        }
        return new End(last, out, pieces, true, turn, offset);
    }

    /**
     * How far round a piece entered at {@code in} sets the rod going out of it from where its turning alone puts it
     * (End#offset): a Reversing Gear's {@link ShaftBlockEntity#flipOffset}, kept for the way from its first end to its
     * second (the rod there at {@code transfer} x the first + offset), the other way round undone; nothing for any other
     * piece.
     */
    static float offsetThrough(Level level, BlockPos pos, BlockState state, Direction in) {
        if (!(state.getBlock() instanceof ReversingGearBlock) || !(level.getBlockEntity(pos) instanceof ShaftBlockEntity gear)) {
            return 0F;
        }
        float offset = gear.flipOffset();
        if (offset == 0F) {
            return 0F;
        }
        List<Direction> ports = ports(state);
        return in == ports.get(0) ? offset : -transfer(state, ports.get(0), ports.get(1)) * offset;
    }

    /**
     * A line seen from one of its ends: walked in at the piece {@code pos} through its end {@code port} (where a drive, a
     * belt or a wheel meets it), out to its other end. {@code far} is that end, its {@code turn} what the whole line
     * makes of the turning brought in at {@code port}; {@code pieces} counts them all. Null where {@code pos} has no end
     * there.
     */
    public record Span(BlockPos pos, Direction port, End far, int pieces) {
        /** How the rod going out at the far end turns, against the one coming in at {@code port}. */
        public int turn() {
            return this.far.turn();
        }

        /** Too long to turn anything. */
        public boolean tooLong() {
            return this.pieces > MOST;
        }

        /**
         * Its two ends, the way in and the way out, as a key the same from either end (lowest first): the pair, not the
         * lower alone - a line cut at a disengaged Clutch ends at that Clutch's far face, which is also where the line on
         * its other side begins.
         */
        public List<Long> key() {
            if (this.far.cut() && this.far.pieces() == 0 && this.far.last().equals(this.pos)) {
                long near = this.pos.asLong() * 8 + this.port.ordinal();
                return List.of(near, near); // a disengaged Clutch's near half alone: its other half is another line
            }
            return ShaftLine.key(this.pos, this.port, this.far.last(), this.far.out());
        }
    }

    /** A line's key (see {@link Span#key}) from its two end pieces and the ways out of them. */
    static List<Long> key(BlockPos a, Direction outA, BlockPos b, Direction outB) {
        long one = a.asLong() * 8 + outA.ordinal();
        long other = b.asLong() * 8 + outB.ordinal();
        return List.of(Math.min(one, other), Math.max(one, other));
    }

    public static @Nullable Span span(Level level, BlockPos pos, Direction port) {
        BlockState state = level.getBlockState(pos);
        if (!hasPort(state, port)) {
            return null;
        }
        Direction out = other(state, port);
        int through = transfer(state, port, out);
        if (!passes(state)) {
            return new Span(pos, port, new End(pos, out, 0, true, through), 1); // a disengaged Clutch's near half alone
        }
        End far = walkOut(level, pos, out);
        End turned = new End(far.last(), far.out(), far.pieces(), far.cut(), far.turn() * through);
        return new Span(pos, port, turned, 1 + far.pieces());
    }

    /** What a line is doing, as the piece asked sees it. */
    public enum Status {
        /** A drive at one end, a machine it may turn at the other. */
        DRIVES,
        /** It is a Clutch a redstone signal holds apart. */
        DISENGAGED,
        /** More than {@link #MOST} pieces. */
        TOO_LONG,
        /** No drive at either end. */
        NO_DRIVE,
        /**
         * A drive at both ends: they turn it together where they turn it the same way at the same speed, and stall each
         * other where not (kinetic.Kinetics); nothing for it to turn either way.
         */
        TWO_DRIVES,
        /** A drive, and nothing at the other end it turns. */
        NO_MACHINE,
        /** The machine at its end is turned from another side already. */
        TAKEN,
        /**
         * A drive at one end and a Drive Wheel on its axis at the other, or a wheel at both: an axle, through which the
         * Motor turns the wheels and their machines (kinetic.WheelReach); nothing of its own to turn.
         */
        WHEELS
    }

    /**
     * The line through a piece: its drive (null if none), the machine at its other end (null if none; a wheel for
     * {@link Status#WHEELS}), the side of the machine it meets, and what it is doing.
     */
    public record Line(Status status, @Nullable BlockPos drivePos, @Nullable BlockEntity drive, @Nullable BlockEntity machine,
            @Nullable Direction machineSide) {
        static final Line NONE = new Line(Status.NO_DRIVE, null, null, null, null);
    }

    /** The line through the piece at {@code pos}, as it stands now (see the class's note). */
    public static Line of(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        List<Direction> ports = ports(state);
        if (ports.isEmpty()) {
            return Line.NONE;
        }
        if (!passes(state)) {
            return new Line(Status.DISENGAGED, null, null, null, null);
        }
        End a = walkOut(level, pos, ports.get(0));
        End b = walkOut(level, pos, ports.get(1));
        if (1 + a.pieces() + b.pieces() > MOST) {
            return new Line(Status.TOO_LONG, null, null, null, null);
        }
        boolean driveA = drivenAt(level, a);
        boolean driveB = drivenAt(level, b);
        if (level instanceof ServerLevel server) {
            Line byBelt = byBelt(server, a, b, driveA, driveB);
            if (byBelt != null) {
                return byBelt;
            }
        }
        if (driveA && driveB) {
            DriveWheelBlockEntity wheelA = wheelAt(level, a);
            DriveWheelBlockEntity wheelB = wheelAt(level, b);
            if (wheelA != null || wheelB != null) {
                // an axle: named by its drive's end (a Motor's, where it has one) and the wheel it turns
                End drive = wheelA != null && wheelB == null ? b : a;
                BlockEntity wheel = wheelB != null ? wheelB : wheelA;
                return new Line(Status.WHEELS, drive.at(), level.getBlockEntity(drive.at()), wheel, null);
            }
            return new Line(Status.TWO_DRIVES, a.at(), level.getBlockEntity(a.at()), null, null);
        }
        if (!driveA && !driveB) {
            return Line.NONE;
        }
        End drive = driveA ? a : b;
        return toMachine(level, drive, driveA ? b : a, level.getBlockEntity(drive.at()));
    }

    /** The line driven from its end {@code drive} by {@code source}, turning what is at its end {@code far}. */
    private static Line toMachine(Level level, End drive, End far, @Nullable BlockEntity source) {
        BlockEntity machine = far.cut() ? null : level.getBlockEntity(far.at());
        Direction side = far.out().getOpposite();
        if (!(machine instanceof Crankable crankable) || machine instanceof ShaftBlockEntity || !crankable.drivenFrom(side)) {
            return new Line(Status.NO_MACHINE, drive.at(), source, null, null);
        }
        // driven straight by a Motor or a Drive Wheel at another of its sides (its Drive names it): that one turns it. Only
        // a real one there: its Drive names a line's piece too, for the look (DriveMixin), and a lone Shaft, a line
        // declutched or with no drive, pointing into an earlier side took the machine from a working line (U3-1) - two
        // lines are left to the claim (ShaftLine#claim), whose asking passes over a drive that cannot turn
        Drive direct = machine.getBlockState().getOptionalValue(Drive.PROPERTY).orElse(Drive.NONE);
        if (direct != Drive.NONE && direct.side() != side && level.isLoaded(machine.getBlockPos().relative(direct.side()))
                && Drive.drives(level.getBlockState(machine.getBlockPos().relative(direct.side())), direct.side())) {
            return new Line(Status.TAKEN, drive.at(), source, machine, side);
        }
        return new Line(Status.DRIVES, drive.at(), source, machine, side);
    }

    /**
     * The line as a belt's gearbox at one of its ends makes it, where there is one (see the class's note); null where
     * none is, or a Motor or a turned wheel at the other end drives the belt as ever.
     */
    private static @Nullable Line byBelt(ServerLevel level, End a, End b, boolean driveA, boolean driveB) {
        ConveyorBeltBlockEntity beltA = beltAt(level, a);
        ConveyorBeltBlockEntity beltB = beltAt(level, b);
        if (beltA == null && beltB == null) {
            return null;
        }
        List<Long> key = key(a.last(), a.out(), b.last(), b.out());
        if (beltA != null && beltB != null) {
            boolean byA = Kinetics.drivenBesides(level, beltA, key);
            boolean byB = Kinetics.drivenBesides(level, beltB, key);
            if (byA && byB) {
                return new Line(Status.TWO_DRIVES, a.at(), beltA, null, null);
            }
            if (!byA && !byB) {
                return Line.NONE;
            }
            return byA ? new Line(Status.DRIVES, a.at(), beltA, beltB, b.out().getOpposite())
                    : new Line(Status.DRIVES, b.at(), beltB, beltA, a.out().getOpposite());
        }
        End at = beltA != null ? a : b;
        End far = beltA != null ? b : a;
        ConveyorBeltBlockEntity belt = beltA != null ? beltA : beltB;
        if (beltA != null ? driveB : driveA) {
            // a Motor at the other end drives the belt, and a wheel a Motor turns; one nothing else turns, the belt turns
            DriveWheelBlockEntity wheel = wheelAt(level, far);
            if (wheel == null || WheelReach.turned(level, wheel, false) || !Kinetics.drivenBesides(level, belt, key)) {
                return null;
            }
            return new Line(Status.WHEELS, at.at(), belt, wheel, null);
        }
        return Kinetics.drivenBesides(level, belt, key) ? toMachine(level, at, far, belt) : Line.NONE;
    }

    /** The belt at {@code end} whose gearbox the line meets, or null. */
    private static @Nullable ConveyorBeltBlockEntity beltAt(Level level, End end) {
        return !end.cut() && level.isLoaded(end.at()) && level.getBlockEntity(end.at()) instanceof ConveyorBeltBlockEntity belt
                && belt.drivenFrom(end.out().getOpposite()) ? belt : null;
    }

    /** Whether a drive stands at {@code end}, turning the line: a Motor pointing in, or a Drive Wheel on its axis. */
    private static boolean drivenAt(Level level, End end) {
        return !end.cut() && Drive.drives(level.getBlockState(end.at()), end.out());
    }

    /** The Drive Wheel on the line's axis at {@code end}, or null. */
    private static @Nullable DriveWheelBlockEntity wheelAt(Level level, End end) {
        if (end.cut() || !level.isLoaded(end.at()) || !(level.getBlockState(end.at()).getBlock() instanceof DriveWheelBlock)) {
            return null;
        }
        return level.getBlockEntity(end.at()) instanceof DriveWheelBlockEntity wheel && wheel.axis() == end.out().getAxis() ? wheel : null;
    }

    /**
     * The Drive Wheel on its axis that the line entered at the piece {@code pos} through its end {@code port} reaches at
     * its other end, or null: none there, the line too long, or cut by a disengaged Clutch.
     */
    public static @Nullable DriveWheelBlockEntity wheelAtEnd(Level level, BlockPos pos, Direction port) {
        Span span = span(level, pos, port);
        return span == null || span.tooLong() ? null : wheelAt(level, span.far());
    }

    /**
     * Whether the line driven from {@code drive} may have {@code machine} now: no other line has asked for it this tick or
     * the last. Asking claims it, so the line that had it keeps it while it goes on asking.
     */
    static boolean claim(BlockEntity machine, BlockPos drive, long now) {
        Claim claim = CLAIMS.get(machine);
        if (claim != null && !claim.drive().equals(drive) && claim.tick() >= now - 1 && claim.tick() <= now) {
            return false;
        }
        CLAIMS.put(machine, new Claim(drive.immutable(), now));
        return true;
    }

    /** A block that is a piece of a line. */
    public interface Piece {
        /** Its two ends, in the world's directions. */
        List<Direction> ports(BlockState state);

        /**
         * What it makes of the turning coming in at its end {@code in} as it goes out at {@code out} (kinetic.Spin's
         * numbers, each about the positive end of its own end's axis): +1 as it came, -1 the other way. A shaft passes
         * it on; gears say their own. The same either way through.
         */
        default int transfer(BlockState state, Direction in, Direction out) {
            return 1;
        }
    }

    /** What the piece {@code state} makes of turning from its end {@code in} to its end {@code out}; 1 for no piece. */
    public static int transfer(BlockState state, Direction in, Direction out) {
        return state.getBlock() instanceof Piece piece ? piece.transfer(state, in, out) : 1;
    }
}

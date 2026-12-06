package dev.nooktech.kinetic;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.shaft.ShaftBlockEntity;
import dev.nooktech.shaft.ShaftLine;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.drive.DriveNetwork;
import dev.nookworks.drive.DriveWheelBlockEntity;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.Crankable;
import dev.nookworks.machine.MotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * What a Motor turns beyond what Nookworks finds for it, through lines of Shafts. The Drive Wheels (the user, 2026-10-31:
 * a Motor's line into a wheel turned nothing, so a belt on that wheel, or on a wheel belted to it, stood): a line from a
 * Motor's shaft to a wheel on its axis, or from one wheel to another, is an axle ({@link ShaftLine.Status#WHEELS}),
 * joining the wheels as Nookworks' belts and shared axles join them. And the lines a running belt's gearbox turns (the
 * user, 2026-10-31: 「すでに動いているコンベアに、シャフトをつけたら、シャフトが回るべき」): the machine at such a line's
 * end - a handled one, another belt - or the wheels it is the axle of, with their machines. Nookworks' Motor then turns
 * them as its own (mixin.MotorBlockEntityMixin): it drives every wheel reached, and turns the machines - at most
 * {@link DriveNetwork#MOST_MACHINES}, each paid for - the axles' pieces not among them. A belt's line is the work of every
 * Motor turning its run: Nookworks' Motor lets one turn a machine in a tick, so it is turned and paid for once. And the
 * wheels set on a running belt's drum axle that nothing else turns (the user, 2026-11-08: 「モーター→コンベア→歯車　とつないだ
 * 時に歯車が回ったほうがよい」; Kinetics.Net#wheelsTurnedByRuns): driven so too, with the machines on them - not the belts
 * on them, which are of the Motor's own coupled set already (its run, or a run riding beside it: Kinetics.Net#riding), so
 * no run is paid for twice.
 */
public final class WheelReach {
    private WheelReach() {}

    /** What a Motor turns: the wheels it drives and the machines on them. */
    public record Reach(List<BlockEntity> machines, List<DriveWheelBlockEntity> wheels) {}

    /**
     * {@code root} and every wheel joined to it by belts, shared axles and lines of Shafts, nearest first, at most
     * {@link DriveNetwork#MOST_WHEELS}.
     */
    public static List<DriveWheelBlockEntity> wheels(Level level, DriveWheelBlockEntity root) {
        List<DriveWheelBlockEntity> found = new ArrayList<>();
        add(found, DriveNetwork.wheels(level, root));
        for (int i = 0; i < found.size(); i++) {
            DriveWheelBlockEntity wheel = found.get(i);
            for (Direction.AxisDirection way : Direction.AxisDirection.values()) {
                Direction side = Direction.fromAxisAndDirection(wheel.axis(), way);
                BlockPos outer = wheel.getBlockPos().relative(side);
                if (!level.isLoaded(outer) || !ShaftLine.hasPort(level.getBlockState(outer), side.getOpposite())) {
                    continue;
                }
                DriveWheelBlockEntity far = ShaftLine.wheelAtEnd(level, outer, side.getOpposite());
                if (far != null && !found.contains(far)) {
                    add(found, DriveNetwork.wheels(level, far));
                }
            }
        }
        return found;
    }

    private static void add(List<DriveWheelBlockEntity> found, List<DriveWheelBlockEntity> more) {
        for (DriveWheelBlockEntity wheel : more) {
            if (!found.contains(wheel) && found.size() < DriveNetwork.MOST_WHEELS) {
                found.add(wheel);
            }
        }
    }

    /**
     * Whether something turns the wheels joined to {@code wheel}: a Motor trying to turn, pointing into one of them or
     * at the far end of a line into one - and, with {@code belts}, a belt's gearbox at the far end of a line into one
     * (it turns them while its run runs).
     */
    public static boolean turned(Level level, DriveWheelBlockEntity wheel, boolean belts) {
        for (DriveWheelBlockEntity one : wheels(level, wheel)) {
            for (Direction.AxisDirection end : Direction.AxisDirection.values()) {
                Direction side = Direction.fromAxisAndDirection(one.axis(), end);
                BlockPos outer = one.getBlockPos().relative(side);
                if (motorInto(level, outer, side)) {
                    return true;
                }
                if (level.isLoaded(outer) && ShaftLine.hasPort(level.getBlockState(outer), side.getOpposite())) {
                    ShaftLine.Span span = ShaftLine.span(level, outer, side.getOpposite());
                    if (span != null && !span.tooLong() && !span.far().cut() && (motorInto(level, span.far().at(), span.far().out())
                            || belts && beltInto(level, span.far().at(), span.far().out()))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * The Motors that turn {@code machine} through lines of Shafts, stopped or not: at the far end of a line into it, or
     * turning - pointing into one, or at the far end of a line into one - the wheels of a line into it or of a wheel
     * beside it. Nookworks' MotorBlockEntity#holdsHandOut asks it (registered as its MotorFinder) when no Motor has
     * reached the machine yet: its chunk just in, the machine ticking before them (r24 review, GM-01).
     */
    public static List<MotorBlockEntity> motorsFor(ServerLevel level, BlockEntity machine) {
        if (!(machine instanceof Crankable crankable)) {
            return List.of();
        }
        List<MotorBlockEntity> motors = new ArrayList<>();
        BlockPos at = machine.getBlockPos();
        for (Direction side : Direction.values()) {
            BlockPos next = at.relative(side);
            if (!crankable.drivenFrom(side) || !level.isLoaded(next)) {
                continue;
            }
            BlockEntity there = level.getBlockEntity(next);
            if (there instanceof ShaftBlockEntity shaft) {
                ShaftLine.Line line = shaft.line();
                if (line.status() == ShaftLine.Status.DRIVES && line.machine() == machine) {
                    if (line.drive() instanceof MotorBlockEntity motor) {
                        if (!motors.contains(motor)) {
                            motors.add(motor);
                        }
                    } else if (line.drive() instanceof DriveWheelBlockEntity wheel) {
                        motorsTurning(level, wheel, motors);
                    }
                }
                // from a belt's gearbox: the run's Motors, stopped or not - a stopped one leaves the line no drive
                ConveyorBeltBlockEntity belt = beltAtEnd(level, next, side.getOpposite());
                if (belt != null) {
                    motorsOfRun(level, belt, motors);
                }
            } else if (there instanceof DriveWheelBlockEntity wheel && wheel.axis() == side.getAxis()) {
                motorsTurning(level, wheel, motors);
            }
        }
        return motors;
    }

    /**
     * Every Motor pointing into a wheel joined to {@code wheel}, or at the far end of a line into one, stopped or not; and
     * those set against the run of a belt whose drum axle one is set on, or whose gearbox is at the far end of a line into
     * one - the run turning the wheels.
     */
    private static void motorsTurning(ServerLevel level, DriveWheelBlockEntity wheel, List<MotorBlockEntity> motors) {
        for (DriveWheelBlockEntity one : wheels(level, wheel)) {
            for (Direction.AxisDirection end : Direction.AxisDirection.values()) {
                Direction side = Direction.fromAxisAndDirection(one.axis(), end);
                BlockPos outer = one.getBlockPos().relative(side);
                MotorBlockEntity motor = motorAt(level, outer, side);
                if (motor == null && side.getAxis().isHorizontal() && level.isLoaded(outer)
                        && level.getBlockEntity(outer) instanceof ConveyorBeltBlockEntity belt && belt.drivenFrom(side.getOpposite())) {
                    motorsOfRun(level, belt, motors); // on a belt's drum axle
                } else if (motor == null && level.isLoaded(outer) && ShaftLine.hasPort(level.getBlockState(outer), side.getOpposite())) {
                    ShaftLine.Span span = ShaftLine.span(level, outer, side.getOpposite());
                    if (span != null && !span.tooLong() && !span.far().cut()) {
                        motor = motorAt(level, span.far().at(), span.far().out());
                        ConveyorBeltBlockEntity belt = motor == null ? beltAtEnd(level, outer, side.getOpposite()) : null;
                        if (belt != null) {
                            motorsOfRun(level, belt, motors); // a belt's gearbox at the far end: the line its axle
                        }
                    }
                }
                if (motor != null && !motors.contains(motor)) {
                    motors.add(motor);
                }
            }
        }
    }

    /**
     * The Motors set straight against a belt of {@code belt}'s run, at its side, stopped or not: those that turn what its
     * gearboxes' lines and its drums' wheels turn (the self-check of 2026-11-28: none were found through a belt, so a
     * press beyond one dropped its cakes before its stopped Motor had ticked).
     */
    private static void motorsOfRun(ServerLevel level, ConveyorBeltBlockEntity belt, List<MotorBlockEntity> motors) {
        List<ConveyorBeltBlockEntity> run = belt.run(level);
        if (run.size() > ConveyorBeltBlockEntity.longestRun()) {
            return;
        }
        for (ConveyorBeltBlockEntity one : run) {
            for (Direction side : new Direction[] {one.facing().getCounterClockWise(), one.facing().getClockWise()}) {
                MotorBlockEntity motor = one.drivenFrom(side) ? motorAt(level, one.getBlockPos().relative(side), side) : null;
                if (motor != null && !motors.contains(motor)) {
                    motors.add(motor);
                }
            }
        }
    }

    /**
     * The belt whose gearbox the line through the piece at {@code pos} meets at its far end, walked in through its end
     * {@code port}; null where a belt's gearbox is not there (or the line is cut, or too long).
     */
    private static @Nullable ConveyorBeltBlockEntity beltAtEnd(Level level, BlockPos pos, Direction port) {
        ShaftLine.Span span = ShaftLine.span(level, pos, port);
        if (span == null || span.tooLong() || span.far().cut()) {
            return null;
        }
        BlockPos far = span.far().at();
        return level.isLoaded(far) && level.getBlockEntity(far) instanceof ConveyorBeltBlockEntity belt
                && belt.drivenFrom(span.far().out().getOpposite()) ? belt : null;
    }

    /**
     * What a turn of {@code belt}'s run passes on, as Nookworks' Crankable#passesTo has it - whether the run turns now or
     * not, so that a Motor stopped by redstone holds what those make (Nookworks' b4b27590; the self-check of 2026-11-28:
     * a stopped Motor left a belt's lines with no drive, and a press beyond them dropped its cakes): at each of its belts,
     * the machine at the far end of a line of Shafts from its gearbox - a handled machine, or another belt, whose own run
     * passes its turn on - or the machines on the Drive Wheels such a line is the axle of; the machines on a wheel set on
     * its drums' axle; and a belt laid side by side with it, its drums turning with this run's. Nothing for a run too
     * long to turn.
     */
    public static List<BlockEntity> passedOnByRun(ServerLevel level, ConveyorBeltBlockEntity belt) {
        List<ConveyorBeltBlockEntity> run = belt.run(level);
        if (run.size() > ConveyorBeltBlockEntity.longestRun()) {
            return List.of();
        }
        List<BlockEntity> passed = new ArrayList<>();
        for (ConveyorBeltBlockEntity one : run) {
            Direction facing = one.facing();
            for (Direction side : new Direction[] {facing.getCounterClockWise(), facing.getClockWise(), Direction.DOWN}) {
                BlockPos outer = one.getBlockPos().relative(side);
                if (!one.drivenFrom(side) || !level.isLoaded(outer)) {
                    continue;
                }
                BlockEntity there = level.getBlockEntity(outer);
                if (there instanceof DriveWheelBlockEntity wheel && side.getAxis().isHorizontal() && wheel.axis() == side.getAxis()) {
                    addNew(passed, DriveNetwork.machines(level, wheels(level, wheel), machine -> !run.contains(machine)));
                } else if (there instanceof ConveyorBeltBlockEntity beside && side.getAxis().isHorizontal() && beside.drivenFrom(side.getOpposite())
                        && !run.contains(beside)) {
                    addNew(passed, List.of(beside));
                } else if (ShaftLine.hasPort(level.getBlockState(outer), side.getOpposite())) {
                    ShaftLine.Span span = ShaftLine.span(level, outer, side.getOpposite());
                    if (span == null || span.tooLong() || span.far().cut() || !level.isLoaded(span.far().at())) {
                        continue;
                    }
                    BlockEntity end = level.getBlockEntity(span.far().at());
                    if (end instanceof DriveWheelBlockEntity wheel && wheel.axis() == span.far().out().getAxis()) {
                        addNew(passed, DriveNetwork.machines(level, wheels(level, wheel), machine -> !run.contains(machine)));
                    } else if (end instanceof Crankable crankable && !(end instanceof ShaftBlockEntity) && !run.contains(end)
                            && crankable.drivenFrom(span.far().out().getOpposite())) {
                        addNew(passed, List.of(end));
                    }
                }
            }
        }
        return passed;
    }

    private static void addNew(List<BlockEntity> into, List<BlockEntity> more) {
        for (BlockEntity one : more) {
            if (!into.contains(one) && into.size() < 4 * DriveNetwork.MOST_MACHINES) {
                into.add(one);
            }
        }
    }

    /** The Motor at {@code at}, its shaft pointing back across {@code side}, running or not; null with none. */
    private static @Nullable MotorBlockEntity motorAt(Level level, BlockPos at, Direction side) {
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof MotorBlockEntity motor
                && motor.getBlockState().getValue(MotorBlock.FACING) == side.getOpposite() ? motor : null;
    }

    /** Whether a Motor trying to turn stands at {@code at}, its shaft pointing back across {@code side}. */
    private static boolean motorInto(Level level, BlockPos at, Direction side) {
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof MotorBlockEntity motor
                && motor.getBlockState().getValue(MotorBlock.FACING) == side.getOpposite() && Motors.active(motor);
    }

    /** Whether a belt stands at {@code at}, its gearbox at its side facing back across {@code side}. */
    private static boolean beltInto(Level level, BlockPos at, Direction side) {
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof ConveyorBeltBlockEntity belt && belt.drivenFrom(side.getOpposite());
    }

    /** Whether {@code machine} is a piece of an axle between wheels, or a drive and a wheel: no machine to turn. */
    public static boolean axle(BlockEntity machine) {
        return machine instanceof ShaftBlockEntity shaft && shaft.line().status() == ShaftLine.Status.WHEELS;
    }

    /**
     * What {@code motor} turns, where lines of Shafts take it further than Nookworks found ({@code machines} and
     * {@code wheels}, as its tick gathered them): through a line from its shaft into a wheel, or from a wheel of its into
     * another; through the lines the belts of runs it turns drive. Null where they take it nowhere further: what Nookworks
     * found stands as it is.
     */
    public static @Nullable Reach of(ServerLevel level, MotorBlockEntity motor, List<BlockEntity> machines, List<DriveWheelBlockEntity> wheels) {
        BlockPos pos = motor.getBlockPos();
        // counted as Nookworks 1.3 counts them: only those with work, and only those it may turn
        Predicate<BlockEntity> works = machine -> !axle(machine) && ((Crankable) machine).wantsTurn()
                && DrawRights.mayMove(level, pos, motor, machine.getBlockPos(), machine);
        List<BlockEntity> turned = null;
        List<DriveWheelBlockEntity> reached = null;
        DriveWheelBlockEntity root = null;
        if (!wheels.isEmpty()) {
            root = wheels.getFirst();
        } else if (machines.size() == 1 && machines.getFirst() instanceof ShaftBlockEntity) {
            Direction facing = motor.getBlockState().getValue(MotorBlock.FACING);
            root = ShaftLine.wheelAtEnd(level, pos.relative(facing), facing.getOpposite());
        }
        if (root != null) {
            List<DriveWheelBlockEntity> found = wheels(level, root);
            boolean further = found.size() != wheels.size() || !wheels.containsAll(found);
            if (further || machines.stream().anyMatch(WheelReach::axle)) {
                reached = new ArrayList<>(found);
                turned = new ArrayList<>(DriveNetwork.machines(level, found, works));
            }
        }
        Kinetics.Net net = Kinetics.netFor(level, motor);
        if (net == null || net.jammed() || !net.drivesRun()) {
            return turned == null ? null : new Reach(turned, reached);
        }
        List<DriveWheelBlockEntity> onDrums = net.wheelsTurnedByRuns();
        if (!onDrums.isEmpty()) {
            if (turned == null) {
                turned = new ArrayList<>(machines);
                reached = new ArrayList<>(wheels);
            }
            List<DriveWheelBlockEntity> more = new ArrayList<>();
            for (DriveWheelBlockEntity one : onDrums) {
                if (!reached.contains(one) && reached.size() < DriveNetwork.MOST_WHEELS) {
                    reached.add(one);
                    more.add(one);
                }
            }
            for (BlockEntity machine : DriveNetwork.machines(level, more, works.and(machine -> !(machine instanceof ConveyorBeltBlockEntity)))) {
                if (!turned.contains(machine) && turned.size() < DriveNetwork.MOST_MACHINES) {
                    turned.add(machine);
                }
            }
        }
        for (Kinetics.Node node : net.nodes) {
            ShaftBlockEntity piece = node instanceof Kinetics.LineNode line ? beltDriven(level, line.span) : null;
            if (piece == null) {
                continue;
            }
            if (turned == null) {
                turned = new ArrayList<>(machines);
                reached = new ArrayList<>(wheels);
            }
            ShaftLine.Line line = piece.line();
            if (line.status() == ShaftLine.Status.DRIVES) {
                if (!turned.contains(piece) && turned.size() < DriveNetwork.MOST_MACHINES && works.test(piece)) {
                    turned.add(piece);
                }
            } else if (line.machine() instanceof DriveWheelBlockEntity wheel && !reached.contains(wheel)) {
                List<DriveWheelBlockEntity> more = new ArrayList<>();
                for (DriveWheelBlockEntity one : wheels(level, wheel)) {
                    if (!reached.contains(one) && reached.size() < DriveNetwork.MOST_WHEELS) {
                        reached.add(one);
                        more.add(one);
                    }
                }
                for (BlockEntity machine : DriveNetwork.machines(level, more, works)) {
                    if (!turned.contains(machine) && turned.size() < DriveNetwork.MOST_MACHINES) {
                        turned.add(machine);
                    }
                }
            }
        }
        return turned == null ? null : new Reach(turned, reached);
    }

    /**
     * The piece of the line {@code span} next to the belt that drives it, where a belt does (as ShaftLine has it: a line
     * no Motor nor turned wheel drives, at a belt whose run something else turns): the one piece every Motor turning the
     * run turns it by, so Nookworks lets only one of them turn it a tick. Null for a line a belt does not drive.
     */
    private static @Nullable ShaftBlockEntity beltDriven(ServerLevel level, ShaftLine.Span span) {
        ShaftBlockEntity piece = beltDrivenAt(level, span.pos(), span.port());
        return piece != null || span.far().cut() ? piece : beltDrivenAt(level, span.far().last(), span.far().out());
    }

    private static @Nullable ShaftBlockEntity beltDrivenAt(ServerLevel level, BlockPos pos, Direction port) {
        if (!(level.getBlockEntity(pos) instanceof ShaftBlockEntity piece)) {
            return null;
        }
        ShaftLine.Line line = piece.line();
        boolean byBelt = line.drive() instanceof ConveyorBeltBlockEntity && pos.relative(port).equals(line.drivePos());
        return byBelt && (line.status() == ShaftLine.Status.DRIVES || line.status() == ShaftLine.Status.WHEELS) ? piece : null;
    }
}

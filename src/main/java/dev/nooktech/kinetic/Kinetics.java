package dev.nooktech.kinetic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.shaft.ShaftLine;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.drive.DriveNetwork;
import dev.nookworks.drive.DriveWheelBlock;
import dev.nookworks.drive.DriveWheelBlockEntity;
import dev.nookworks.machine.Drive;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.machine.MotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import dev.nooktech.NookTech;
import dev.nookworks.feature.DrawRights;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * What turns which way, and how fast, across everything coupled together: Motors, lines of Shafts, Nookworks' Drive
 * Wheels with their belts, and Conveyor Belt runs. Each is a part of the reckoning ({@link Node}) with one number for
 * how it turns ({@link Spin}: a run's the speed it carries, signed by the way it was laid); each coupling says how one part's
 * number follows from the other's, +1 or -1 (a shaft's end into a belt's drum, a bevel pair, a reversing gear). Every
 * Motor that is trying to turn ({@link Motors#active}) gives its own part a number - its speed, its way - and the
 * numbers are carried along the couplings. Where two Motors would give one part two numbers - turning it opposite ways,
 * or at two speeds - they cannot both turn it: the whole coupled set stands, its Motors stalled, as geared motors set
 * against each other jam. A Motor set to turn as what it drives wants ({@link MotorDrive.Turn#AUTO}) takes the way the
 * others give it, or with none, the way that has the belt run it drives carry the way it was laid - then keeps it, while
 * it faces as it did and the belt it drives the run at stands where and as it was laid ({@link Motors#recheck}).
 * <p>
 * A line at a belt's gearbox is coupled to its run whichever drives which: a drive at the line's far end turns the run;
 * with none, the run turns the line, and what is at its far end - another run, a wheel network - turns with it
 * (ShaftLine, WheelReach). A Drive Wheel set on a belt's drum axle is coupled so too (the user, 2026-11-08: 「モーター→
 * コンベア→歯車　とつないだ時に歯車が回ったほうがよい。シャフトは回るわけですし」): a wheel network something else turns
 * - a Motor, or a line from one - turns the run; one nothing else turns is turned by it, as a Shaft there would be, and
 * with it the belts and machines on its wheels ({@link Net#wheelsTurnedByRuns}).
 * <p>
 * Worked out afresh once a tick for each coupled set, when its first Motor or belt asks (server thread only), and
 * handed out then: each run's speed, which of its driven belts pays its Motor's work this tick (they take turns, so
 * Motors turning one run share its load), each Motor's way and speed for its shaft's look, each wheel's.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class Kinetics {
    private Kinetics() {}

    /** A part of the reckoning: its couplings, and its number once worked out. */
    abstract static sealed class Node permits MotorNode, LineNode, WheelNode, RunNode {
        final List<Edge> edges = new ArrayList<>();
        int value;
        boolean valued;
    }

    /**
     * A coupling: the other part's number is {@code sign} times this one's. One with a belt run meets it at a belt ({@code
     * belt}: where a shaft, an axle or a gearbox turns it); null between other parts.
     */
    record Edge(Node to, int sign, @Nullable ConveyorBeltBlockEntity belt) {}

    /** A belt something drives a run at, and its run. */
    record Driven(ConveyorBeltBlockEntity belt, RunNode run) {}

    static final class MotorNode extends Node {
        final MotorBlockEntity motor;
        final int speed;
        /** Set to Auto: the belt it drives a run at, that it settles on or settled on ({@link Builder#aim}); null for none. */
        @Nullable Driven aim;

        MotorNode(MotorBlockEntity motor) {
            this.motor = motor;
            this.speed = Motors.speed(motor);
        }
    }

    /** A line of Shafts; its number is the turning at the end it was first come to ({@code span}'s way in). */
    static final class LineNode extends Node {
        final ShaftLine.Span span;

        LineNode(ShaftLine.Span span) {
            this.span = span;
        }

        /** The sign from its number to the turning at its end {@code pos}, {@code port}. */
        int end(BlockPos pos, Direction port) {
            return pos.equals(this.span.pos()) && port == this.span.port() ? 1 : this.span.turn();
        }
    }

    /** A Drive Wheel network: every wheel on it turns as one (open belts, parallel axles), its number theirs. */
    static final class WheelNode extends Node {
        final List<DriveWheelBlockEntity> wheels;
        /**
         * Whether something turns it besides a belt it is set on: a Motor trying to turn, into it or at the far end of a line
         * into it, or a belt's gearbox at a line's far end (WheelReach#turned) - so it drives the runs at its wheels. One
         * only a run's drum turns follows that run, driving none.
         */
        final boolean turned;

        WheelNode(List<DriveWheelBlockEntity> wheels, boolean turned) {
            this.wheels = wheels;
            this.turned = turned;
        }

        /** Whether a run of its set that something turns, and that is not too long to turn, turns it at its drum. */
        boolean byRunningRun() {
            for (Edge edge : this.edges) {
                if (edge.to() instanceof RunNode run && run.valued && run.value != 0 && !run.tooLong()) {
                    return true;
                }
            }
            return false;
        }
    }

    /** A belt run; its number is the speed it carries, plus the way it was laid. */
    static final class RunNode extends Node {
        final List<ConveyorBeltBlockEntity> belts;
        /** Where something drives it: the belt, and what drives it there. */
        final List<Attach> driven = new ArrayList<>();
        /** Whether a Motor is set against one of its belts that is not trying to turn: out of power, or held by redstone. */
        boolean stoppedMotor;

        RunNode(List<ConveyorBeltBlockEntity> belts) {
            this.belts = belts;
        }

        /**
         * Whether its walk found more than {@link ConveyorBeltBlockEntity#longestRun} belts (the server's setting): too long
         * to turn (each belt's walk would be another run).
         */
        boolean tooLong() {
            return this.belts.size() > ConveyorBeltBlockEntity.longestRun();
        }
    }

    record Attach(ConveyorBeltBlockEntity belt, Node by) {}

    /** One coupled set, as worked out this tick. */
    public static final class Net {
        final List<Node> nodes = new ArrayList<>();
        /** Each belt's run, by the belt's place. */
        final Map<BlockPos, RunNode> runs = new HashMap<>();
        boolean conflict;

        /**
         * The belts of its runs that no drive of their own turns - turned only beside another run, side by side, or by
         * a Drive Wheel another run's drum turns (WheelNode#turned not) - but
         * {@code own}'s: what they carry asks the drive of a run beside them for its turns, as that run's own belts do.
         * Lanes coupled beside a Motor's run rode on its idle power, never asking it for work (r21 review, T02-2).
         */
        public List<ConveyorBeltBlockEntity> riding(ConveyorBeltBlockEntity own) {
            RunNode mine = this.runs.get(own.getBlockPos());
            List<ConveyorBeltBlockEntity> out = new ArrayList<>();
            for (Node node : this.nodes) {
                if (node instanceof RunNode run && run != mine && run.driven.isEmpty()) {
                    out.addAll(run.belts);
                }
            }
            return out;
        }

        /** Whether its Motors are set against each other, so none of it turns. */
        public boolean jammed() {
            return this.conflict;
        }

        /** How many times a belt's run was walked out and keyed in reckoning it (a test's count: Builder#run). */
        int keyed;

        /** How many times a belt's run was walked out and keyed in reckoning it, each over the whole walk: a test's count. */
        public int keyed() {
            return this.keyed;
        }

        /** Whether it holds a belt run. */
        public boolean drivesRun() {
            for (Node node : this.nodes) {
                if (node instanceof RunNode) {
                    return true;
                }
            }
            return false;
        }

        /**
         * The wheels only a running belt's drum turns ({@link WheelNode#turned} not), turning now: the Motors turning that
         * belt's run drive them, and turn the machines on them, as they turn the wheels a belt's line reaches (WheelReach).
         * None while its Motors are set against each other.
         */
        List<DriveWheelBlockEntity> wheelsTurnedByRuns() {
            List<DriveWheelBlockEntity> out = new ArrayList<>();
            if (this.conflict) {
                return out;
            }
            for (Node node : this.nodes) {
                if (node instanceof WheelNode wheels && !wheels.turned && wheels.valued && wheels.value != 0 && wheels.byRunningRun()) {
                    out.addAll(wheels.wheels);
                }
            }
            return out;
        }

        /** How many Motors are trying to turn it. */
        public int motors() {
            int count = 0;
            for (Node node : this.nodes) {
                if (node instanceof MotorNode) {
                    count++;
                }
            }
            return count;
        }
    }

    /** What has been worked out in a level this tick. */
    private static final class Tick {
        @Nullable ServerLevel level;
        long time = Long.MIN_VALUE;
        final Map<Object, Net> nets = new HashMap<>();
    }

    /** By dimension; let go when the server stops (keyed weakly by the level, its values held it for good). */
    private static final Map<ResourceKey<Level>, Tick> TICKS = new HashMap<>();

    private record MotorKey(BlockPos pos) {}

    private record BeltKey(BlockPos pos) {}

    private record WheelKey(BlockPos pos) {}

    private record LineKey(List<Long> key) {}

    private static Tick tick(ServerLevel level) {
        Tick tick = TICKS.computeIfAbsent(level.dimension(), l -> new Tick());
        long now = level.getGameTime();
        if (tick.time != now || tick.level != level) {
            tick.level = level;
            tick.time = now;
            tick.nets.clear();
        }
        return tick;
    }

    /**
     * The coupled set {@code motor} turns, worked out this tick; null for a Motor that is not trying to turn (it is no
     * part of any: it freewheels).
     */
    public static @Nullable Net netFor(ServerLevel level, MotorBlockEntity motor) {
        if (!Motors.active(motor)) {
            return null;
        }
        Tick tick = tick(level);
        Net net = tick.nets.get(new MotorKey(motor.getBlockPos()));
        if (net == null) {
            net = new Builder(level, tick).from(new MotorNode(motor));
        }
        return net;
    }

    /** The coupled set the belt {@code belt}'s run is in, worked out this tick. */
    public static Net netFor(ServerLevel level, ConveyorBeltBlockEntity belt) {
        Tick tick = tick(level);
        Net net = tick.nets.get(new BeltKey(belt.getBlockPos()));
        if (net == null) {
            Builder builder = new Builder(level, tick);
            net = builder.from(builder.run(belt));
        }
        return net;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        TICKS.clear();
    }

    /** Whether {@code motor} is set against another Motor through what they both turn, so it stands. */
    public static boolean stalled(ServerLevel level, MotorBlockEntity motor) {
        Net net = netFor(level, motor);
        return net != null && net.conflict;
    }

    /**
     * Whether the drive {@code drive} at a line's end turns now or is trying to: a Motor trying to turn and not
     * stalled, a Drive Wheel going round, or a belt whose run a Motor is turning (ShaftLine: a belt's gearbox drives a
     * line nothing else does).
     */
    public static boolean driving(ServerLevel level, @Nullable BlockEntity drive) {
        if (drive instanceof MotorBlockEntity motor) {
            return !stalled(level, motor) && Motors.active(motor);
        }
        if (drive instanceof ConveyorBeltBlockEntity belt) {
            Net net = netFor(level, belt);
            RunNode run = net.runs.get(belt.getBlockPos());
            return !net.conflict && run != null && run.valued && run.value != 0 && !run.tooLong();
        }
        return drive != null && drive.getBlockState().getBlock() instanceof DriveWheelBlock
                && drive.getBlockState().getValue(DriveWheelBlock.TURNING);
    }

    /**
     * Whether a Motor trying to turn turns the run of {@code belt} by some way other than the line of Shafts whose
     * {@link ShaftLine.Span#key} is {@code line}: straight, through a wheel, another line, or another run coupled to it -
     * so that a line between two belts is driven from the one something else drives (ShaftLine).
     */
    public static boolean drivenBesides(ServerLevel level, ConveyorBeltBlockEntity belt, List<Long> line) {
        Net net = netFor(level, belt);
        RunNode run = net.runs.get(belt.getBlockPos());
        if (run == null) {
            return false;
        }
        Set<Node> seen = new HashSet<>();
        ArrayDeque<Node> queue = new ArrayDeque<>();
        seen.add(run);
        queue.add(run);
        while (!queue.isEmpty()) {
            Node node = queue.poll();
            if (node instanceof MotorNode) {
                return true;
            }
            for (Edge edge : node.edges) {
                if (!(edge.to() instanceof LineNode other && other.span.key().equals(line)) && seen.add(edge.to())) {
                    queue.add(edge.to());
                }
            }
        }
        return false;
    }

    /** Finds a coupled set from one part, works it out and hands out what it found. */
    private static final class Builder {
        private final ServerLevel level;
        private final Tick tick;
        private final Net net = new Net();
        private final Map<Object, Node> byKey = new LinkedHashMap<>();
        private final ArrayDeque<Node> open = new ArrayDeque<>();

        Builder(ServerLevel level, Tick tick) {
            this.level = level;
            this.tick = tick;
        }

        Net from(Node start) {
            this.add(keyOf(start), start);
            while (!this.open.isEmpty()) {
                Node node = this.open.poll();
                switch (node) {
                    case MotorNode motor -> this.expand(motor);
                    case LineNode line -> this.expand(line);
                    case WheelNode wheels -> this.expand(wheels);
                    case RunNode run -> this.expand(run);
                }
            }
            this.solve();
            this.handOut();
            return this.net;
        }

        private static Object keyOf(Node node) {
            return switch (node) {
                case MotorNode motor -> new MotorKey(motor.motor.getBlockPos());
                case LineNode line -> new LineKey(line.span.key());
                case WheelNode wheels -> new WheelKey(lowest(wheels.wheels.stream().map(BlockEntity::getBlockPos).toList()));
                case RunNode run -> new BeltKey(lowest(run.belts.stream().map(BlockEntity::getBlockPos).toList()));
            };
        }

        private static BlockPos lowest(List<BlockPos> positions) {
            return positions.stream().min(Comparator.comparingLong(BlockPos::asLong)).orElse(BlockPos.ZERO);
        }

        private Node add(Object key, Node node) {
            Node had = this.byKey.get(key);
            if (had != null) {
                return had;
            }
            this.byKey.put(key, node);
            this.net.nodes.add(node);
            this.open.add(node);
            return node;
        }

        private static void link(Node a, Node b, int sign) {
            link(a, b, sign, null);
        }

        /** Couples {@code a} and {@code b}, one of them a belt run met at {@code belt}. */
        private static void link(Node a, Node b, int sign, @Nullable ConveyorBeltBlockEntity belt) {
            a.edges.add(new Edge(b, sign, belt));
            b.edges.add(new Edge(a, sign, belt));
        }

        private @Nullable BlockEntity at(BlockPos pos) {
            LevelChunk chunk = MachineIO.loadedChunk(this.level, pos);
            return chunk == null ? null : chunk.getBlockEntity(pos);
        }

        /**
         * The block at {@code pos} if its chunk is loaded, else air: read through the level, a run or wheel at the loaded
         * world's edge loaded the chunk beside it, on the server thread, to see if a shaft met it (r21 review, T07-1).
         */
        private BlockState stateAt(BlockPos pos) {
            LevelChunk chunk = MachineIO.loadedChunk(this.level, pos);
            return chunk == null ? Blocks.AIR.defaultBlockState() : chunk.getBlockState(pos);
        }

        // ---- the parts, as come to ----

        /**
         * The Motor {@code entity} as a part, where it is trying to turn and may move {@code target} at {@code at} - asked
         * as Nookworks asks it of a machine on its shaft, across a claim's edge as power goes along a cable (DrawRights):
         * a stranger's Motor set against a claimed belt neither turns it nor jams it.
         */
        private @Nullable Node motor(BlockEntity entity, BlockPos at, @Nullable BlockEntity target) {
            return entity instanceof MotorBlockEntity motor && Motors.active(motor) && !motor.isRemoved()
                    && DrawRights.mayMove(this.level, motor.getBlockPos(), motor, at, target)
                    ? this.add(new MotorKey(motor.getBlockPos()), new MotorNode(motor)) : null;
        }

        /**
         * The run {@code belt} is in. One in this reckoning already is not walked, keyed and mapped again: belts side by
         * side ask it of the run beside them for every belt of it, and each asking went over the whole run - two lanes of
         * a few hundred (longestRun raised) took milliseconds a tick (the review of 2026-12-14). A run found too long is
         * kept as found too: its belts all belong to one too long a run, which turns for none of them, and walked again
         * from each belt beside it, each walk keyed as a run of its own, a long run lying beside itself was reckoned again
         * and again - millions of belts looked at a tick, a run of 1,025 laid in rows (the CLI team's review of 2026-12-19).
         */
        RunNode run(ConveyorBeltBlockEntity belt) {
            RunNode had = this.net.runs.get(belt.getBlockPos());
            if (had != null) {
                return had;
            }
            this.net.keyed++;
            List<ConveyorBeltBlockEntity> belts = belt.run(this.level);
            RunNode node = (RunNode) this.add(keyOf(new RunNode(belts)), new RunNode(belts));
            for (ConveyorBeltBlockEntity one : node.belts) {
                this.net.runs.putIfAbsent(one.getBlockPos(), node);
            }
            return node;
        }

        private WheelNode wheels(DriveWheelBlockEntity wheel) {
            List<DriveWheelBlockEntity> found = DriveNetwork.wheels(this.level, wheel);
            Object key = new WheelKey(lowest(found.stream().map(BlockEntity::getBlockPos).toList()));
            Node had = this.byKey.get(key);
            if (had != null) {
                return (WheelNode) had;
            }
            return (WheelNode) this.add(key, new WheelNode(found, WheelReach.turned(this.level, wheel, true)));
        }

        /**
         * The wheel network of {@code wheel}, come to from a line's end, where a Motor is trying to turn it - one of its
         * own, or one beyond a line of Shafts into it or into a wheel joined to it - or a belt's gearbox at a line into it
         * (WheelReach#turned); null where none is: a line meeting a wheel network nothing turns couples to nothing. (A
         * belt's drum couples to the wheel on it whatever turns it: {@link #wheels}, in the run's expansion.)
         */
        private @Nullable Node drivenWheels(DriveWheelBlockEntity wheel) {
            return WheelReach.turned(this.level, wheel, true) ? this.wheels(wheel) : null;
        }

        private @Nullable LineNode line(BlockPos pos, Direction port) {
            ShaftLine.Span span = ShaftLine.span(this.level, pos, port);
            if (span == null || span.tooLong()) {
                return null;
            }
            return (LineNode) this.add(new LineKey(span.key()), new LineNode(span));
        }

        /** Whether a line's span has a drive - a Motor pointing in, or a Drive Wheel on its axis - at its end other than {@code pos}. */
        private boolean drivenElsewhere(ShaftLine.Span span, BlockPos pos, Direction port) {
            boolean near = pos.equals(span.pos()) && port == span.port();
            if (near) {
                return !span.far().cut() && Drive.drives(this.stateAt(span.far().at()), span.far().out());
            }
            BlockPos outer = span.pos().relative(span.port());
            return Drive.drives(this.stateAt(outer), span.port());
        }

        // ---- what each part meets ----

        private void expand(MotorNode node) {
            MotorBlockEntity motor = node.motor;
            Direction facing = motor.getBlockState().getValue(MotorBlock.FACING);
            BlockPos target = motor.getBlockPos().relative(facing);
            BlockEntity there = this.at(target);
            if (!DrawRights.mayMove(this.level, motor.getBlockPos(), motor, target, there)) {
                return;
            }
            if (there instanceof ConveyorBeltBlockEntity belt && facing.getAxis().isHorizontal() && belt.drivenFrom(facing.getOpposite())) {
                RunNode run = this.run(belt);
                link(node, run, Spin.forward(belt.facing()), belt);
                run.driven.add(new Attach(belt, node));
            } else if (ShaftLine.hasPort(this.stateAt(target), facing.getOpposite())) {
                LineNode line = this.line(target, facing.getOpposite());
                if (line != null) {
                    link(node, line, line.end(target, facing.getOpposite()));
                }
            } else if (there instanceof DriveWheelBlockEntity wheel && wheel.axis() == facing.getAxis()) {
                link(node, this.wheels(wheel), 1);
            }
        }

        private void expand(LineNode node) {
            ShaftLine.Span span = node.span;
            this.lineEnd(node, span.pos(), span.port());
            if (!span.far().cut()) {
                this.lineEnd(node, span.far().last(), span.far().out());
            }
        }

        /** What meets the line {@code node} at its end: the piece at {@code pos}, its end {@code port}. */
        private void lineEnd(LineNode node, BlockPos pos, Direction port) {
            int end = node.end(pos, port);
            BlockPos outer = pos.relative(port);
            BlockEntity there = this.at(outer);
            if (there instanceof MotorBlockEntity motor && motor.getBlockState().getValue(MotorBlock.FACING) == port.getOpposite()) {
                Node motorNode = this.motor(motor, pos, this.at(pos));
                if (motorNode != null) {
                    link(node, motorNode, end);
                }
            } else if (there instanceof DriveWheelBlockEntity wheel && wheel.axis() == port.getAxis()) {
                Node wheels = this.drivenWheels(wheel);
                if (wheels != null) {
                    link(node, wheels, end);
                }
            } else if (there instanceof ConveyorBeltBlockEntity belt && belt.drivenFrom(port.getOpposite())) {
                // coupled whichever drives which: a drive at the line's other end drives the run here; with none, the
                // run here drives the line, or is driven through it from a run at its other end (ShaftLine)
                RunNode run = this.run(belt);
                link(node, run, end * Spin.belt(belt.facing(), port.getOpposite()), belt);
                if (this.drivenElsewhere(node.span, pos, port)) {
                    run.driven.add(new Attach(belt, node));
                }
            }
        }

        private void expand(WheelNode node) {
            for (DriveWheelBlockEntity wheel : node.wheels) {
                Direction.Axis axis = wheel.axis();
                for (Direction side : new Direction[] {Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE),
                        Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE)}) {
                    BlockPos outer = wheel.getBlockPos().relative(side);
                    BlockEntity there = this.at(outer);
                    if (there instanceof MotorBlockEntity motor && motor.getBlockState().getValue(MotorBlock.FACING) == side.getOpposite()) {
                        Node motorNode = this.motor(motor, wheel.getBlockPos(), wheel);
                        if (motorNode != null) {
                            link(node, motorNode, 1);
                        }
                    } else if (ShaftLine.hasPort(this.stateAt(outer), side.getOpposite())) {
                        LineNode line = this.line(outer, side.getOpposite());
                        if (line != null) {
                            link(node, line, line.end(outer, side.getOpposite()));
                        }
                    } else if (there instanceof ConveyorBeltBlockEntity belt && side.getAxis().isHorizontal() && belt.drivenFrom(side.getOpposite())) {
                        // on the belt's drum axle: driving its run where something else turns the wheels; else turned by it
                        RunNode run = this.run(belt);
                        link(node, run, Spin.forward(belt.facing()), belt);
                        if (node.turned) {
                            run.driven.add(new Attach(belt, node));
                        }
                    }
                }
            }
        }

        private void expand(RunNode node) {
            for (ConveyorBeltBlockEntity belt : node.belts) {
                Direction facing = belt.facing();
                for (Direction side : new Direction[] {facing.getCounterClockWise(), facing.getClockWise(), Direction.DOWN}) {
                    if (!belt.drivenFrom(side)) {
                        continue;
                    }
                    BlockPos outer = belt.getBlockPos().relative(side);
                    BlockEntity there = this.at(outer);
                    if (there instanceof MotorBlockEntity motor && motor.getBlockState().getValue(MotorBlock.FACING) == side.getOpposite()) {
                        Node motorNode = this.motor(motor, belt.getBlockPos(), belt);
                        if (motorNode != null) {
                            link(node, motorNode, Spin.forward(facing), belt);
                            node.driven.add(new Attach(belt, motorNode));
                        } else if (!Motors.active(motor) && DrawRights.mayMove(this.level, motor.getBlockPos(), motor, belt.getBlockPos(), belt)) {
                            node.stoppedMotor = true; // there, but not trying to turn: the run's belts say so
                        }
                    } else if (there instanceof DriveWheelBlockEntity wheel && side.getAxis().isHorizontal() && wheel.axis() == side.getAxis()) {
                        // a wheel on its drums' axle turns with them, either way: a network something else turns drives the
                        // run; one nothing else turns is turned by it, as a Shaft there is (WheelNode#turned)
                        WheelNode wheels = this.wheels(wheel);
                        link(node, wheels, Spin.forward(facing), belt);
                        if (wheels.turned) {
                            node.driven.add(new Attach(belt, wheels));
                        }
                    } else if (there instanceof ConveyorBeltBlockEntity beside && side.getAxis().isHorizontal()
                            && beside.drivenFrom(side.getOpposite())) {
                        // a flat belt beside it, side by side: their drums lie on one axle line, so they turn together, as
                        // a line of Shafts between them turns them (the user, 2026-11-05: belts laid side by side ran only
                        // where the Motor met them) - each drum's turning its run's number times its own forward
                        RunNode other = this.run(beside);
                        if (other != node) {
                            link(node, other, Spin.forward(facing) * Spin.forward(beside.facing()), belt);
                        }
                    } else if (ShaftLine.hasPort(this.stateAt(outer), side.getOpposite())) {
                        // a line at its gearbox: driving it from a drive at its far end, else turned by it (ShaftLine)
                        LineNode line = this.line(outer, side.getOpposite());
                        if (line != null) {
                            link(node, line, line.end(outer, side.getOpposite()) * Spin.belt(facing, side), belt);
                            if (this.drivenElsewhere(line.span, outer, side.getOpposite())) {
                                node.driven.add(new Attach(belt, line));
                            }
                        }
                    }
                }
            }
        }

        // ---- the numbers ----

        private void solve() {
            List<MotorNode> fixed = new ArrayList<>();
            List<MotorNode> auto = new ArrayList<>();
            for (Node node : this.net.nodes) {
                if (node instanceof MotorNode motor) {
                    if (Motors.turn(motor.motor) == MotorDrive.Turn.AUTO) {
                        // settled, it settles anew where what it settled on changed (it unsettles itself here)
                        motor.aim = aim(motor);
                        Motors.recheck(motor.motor, motor.aim == null ? null : motor.aim.belt());
                    }
                    (Motors.fixedSense(motor.motor) == 0 ? auto : fixed).add(motor);
                }
            }
            Comparator<MotorNode> order = Comparator.comparingLong(m -> m.motor.getBlockPos().asLong());
            fixed.sort(order);
            auto.sort(order);
            for (MotorNode motor : fixed) {
                int value = Spin.motor(Motors.facing(motor.motor), Motors.fixedSense(motor.motor), motor.speed);
                if (motor.valued) {
                    this.net.conflict |= motor.value != value;
                } else {
                    this.spread(motor, value);
                }
            }
            for (MotorNode motor : auto) {
                ConveyorBeltBlockEntity belt = motor.aim == null ? null : motor.aim.belt();
                if (motor.valued) {
                    // the way the others give it: settled on (with others, it turns with them)
                    this.net.conflict |= Math.abs(motor.value) != motor.speed;
                    Motors.settle(motor.motor, Spin.motorSense(Motors.facing(motor.motor), motor.value), belt);
                    continue;
                }
                List<Node> reached = this.spread(motor, Spin.motor(Motors.facing(motor.motor), 1, motor.speed));
                if (motor.aim != null && motor.aim.run().value < 0) {
                    for (Node turned : reached) {
                        turned.value = -turned.value; // the way that has the run it drives carry the way it was laid
                    }
                }
                boolean settles = motor.aim != null;
                for (Node node : reached) {
                    settles |= node != motor && node instanceof MotorNode;
                }
                if (settles) {
                    Motors.settle(motor.motor, Spin.motorSense(Motors.facing(motor.motor), motor.value), belt);
                }
            }
        }

        /**
         * The belt the Auto Motor {@code motor} drives a run at, to settle on or kept settled on: the one it settled on,
         * where it still drives the run at it; else the nearest it drives a run at - through its shaft, lines of Shafts and
         * wheel networks, the fewest couplings away, never on through a run - and of those as near, the lowest place, so
         * the same whichever part this tick's reckoning began from (a wheel network's wheels come in the order its walk
         * found them). Null where it drives no run.
         */
        private static @Nullable Driven aim(MotorNode motor) {
            BlockPos settled = Motors.settledBelt(motor.motor);
            Driven nearest = null;
            Set<Node> seen = new HashSet<>();
            seen.add(motor);
            List<Node> ring = List.of(motor);
            while (!ring.isEmpty()) {
                boolean nearer = nearest == null; // a ring further out has none nearer
                List<Node> next = new ArrayList<>();
                for (Node node : ring) {
                    for (Edge edge : node.edges) {
                        if (edge.to() instanceof RunNode run) {
                            ConveyorBeltBlockEntity belt = edge.belt();
                            if (belt == null) {
                                continue;
                            }
                            if (belt.getBlockPos().equals(settled)) {
                                return new Driven(belt, run);
                            }
                            if (nearer && (nearest == null || belt.getBlockPos().asLong() < nearest.belt().getBlockPos().asLong())) {
                                nearest = new Driven(belt, run);
                            }
                        } else if (!(edge.to() instanceof MotorNode) && seen.add(edge.to())) {
                            next.add(edge.to());
                        }
                    }
                }
                if (nearest != null && settled == null) {
                    return nearest; // no settled belt to look further out for
                }
                ring = next;
            }
            return nearest;
        }

        /** Gives {@code start} its number and carries it along every coupling; returns the parts it reached, nearest first. */
        private List<Node> spread(Node start, int value) {
            List<Node> reached = new ArrayList<>();
            ArrayDeque<Node> queue = new ArrayDeque<>();
            start.value = value;
            start.valued = true;
            reached.add(start);
            queue.add(start);
            while (!queue.isEmpty()) {
                Node node = queue.poll();
                for (Edge edge : node.edges) {
                    int wants = edge.sign() * node.value;
                    if (edge.to().valued) {
                        this.net.conflict |= edge.to().value != wants;
                    } else {
                        edge.to().value = wants;
                        edge.to().valued = true;
                        reached.add(edge.to());
                        queue.add(edge.to());
                    }
                }
            }
            return reached;
        }

        // ---- handing out ----

        private void handOut() {
            long now = this.level.getGameTime();
            boolean anyLit = false;
            for (Node node : this.net.nodes) {
                if (node instanceof MotorNode motor && motor.motor.getBlockState().getValue(MotorBlock.POWERED)) {
                    anyLit = true;
                }
            }
            for (Node node : this.net.nodes) {
                switch (node) {
                    case MotorNode motor -> {
                        Direction facing = Motors.facing(motor.motor);
                        int fixed = Motors.fixedSense(motor.motor);
                        int sense = fixed != 0 ? fixed : motor.valued ? Spin.motorSense(facing, motor.value) : 1;
                        Motors.turning(motor.motor, sense, motor.speed);
                        this.tick.nets.put(new MotorKey(motor.motor.getBlockPos()), this.net);
                    }
                    case WheelNode wheels -> {
                        // one only a belt's drum turns stands while that run does not turn (too long, say)
                        int spin = this.net.conflict || !wheels.valued || !wheels.turned && !wheels.byRunningRun() ? 0 : wheels.value;
                        for (DriveWheelBlockEntity wheel : wheels.wheels) {
                            Integer had = wheel.getExistingDataOrNull(TecAttachments.WHEEL_SPIN.get());
                            if ((had == null ? 0 : had) != spin) {
                                wheel.setData(TecAttachments.WHEEL_SPIN.get(), spin);
                                wheel.syncData(TecAttachments.WHEEL_SPIN.get());
                            }
                        }
                    }
                    case RunNode run -> {
                        int speed = this.net.conflict || !run.valued || run.tooLong() ? 0 : run.value;
                        // standing for a Motor of its own that does not try to turn, nothing else turning it
                        boolean motorStopped = run.stoppedMotor && !(anyLit && speed != 0);
                        List<ConveyorBeltBlockEntity> paying = new ArrayList<>();
                        for (Attach attach : run.driven) {
                            if (this.byMotor(attach.by()) && !paying.contains(attach.belt())) {
                                paying.add(attach.belt());
                            }
                        }
                        paying.sort(Comparator.comparingLong(belt -> belt.getBlockPos().asLong()));
                        ConveyorBeltBlockEntity payer = paying.isEmpty() ? null : paying.get((int) Math.floorMod(now, (long) paying.size()));
                        for (ConveyorBeltBlockEntity belt : run.belts) {
                            belt.kinetic(speed, anyLit && speed != 0, paying.contains(belt), belt == payer, this.net.conflict, run.tooLong(),
                                    motorStopped, now);
                            this.tick.nets.put(new BeltKey(belt.getBlockPos()), this.net);
                        }
                    }
                    case LineNode line -> {}
                }
            }
        }

        /**
         * Whether {@code by}, driving a run, has a Motor behind it that can pay a working tick now - its own, or one
         * beyond the wheels and lines turning it (never through another run: a run turns no wheel): one short of power
         * left out, its share falling back on those that can.
         */
        private boolean byMotor(Node by) {
            Set<Node> seen = new HashSet<>();
            ArrayDeque<Node> queue = new ArrayDeque<>();
            seen.add(by);
            queue.add(by);
            while (!queue.isEmpty()) {
                Node node = queue.poll();
                if (node instanceof MotorNode motor) {
                    if (Motors.canPay(motor.motor)) {
                        return true;
                    }
                    continue;
                }
                for (Edge edge : node.edges) {
                    if (!(edge.to() instanceof RunNode) && seen.add(edge.to())) {
                        queue.add(edge.to());
                    }
                }
            }
            return false;
        }

    }
}

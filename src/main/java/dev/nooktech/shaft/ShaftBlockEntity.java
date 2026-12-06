package dev.nooktech.shaft;

import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.kinetic.KineticHooks;
import dev.nooktech.kinetic.Kinetics;
import dev.nooktech.kinetic.Motors;
import dev.nooktech.kinetic.Spin;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.drive.DriveWheelBlockEntity;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.CrankMotion;
import dev.nookworks.machine.Crankable;
import dev.nookworks.machine.Drive;
import dev.nookworks.machine.DriveSource;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.machine.Readout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Shaft's, a Clutch's or a Bevel Gearbox's part in its line ({@link ShaftLine}). To the Motor (or the Drive Wheel) at
 * one end of the line it is the machine with a handle it turns ({@link Crankable}): it wants a turn while the machine at
 * the other end does, and a turn of it is a turn of that machine - so the Motor pays for the whole line as for that one
 * machine. It is turned only along its line ({@link #drivenFrom}: its own ends). A piece of an axle into Drive Wheels
 * ({@link ShaftLine.Status#WHEELS}) wants no turn of its own: the Motor turns the wheels' machines through it.
 * <p>
 * Guarded against turning a machine twice: one driven straight by a Motor or a Drive Wheel at another of its sides is
 * that drive's ({@link ShaftLine.Status#TAKEN}); one at the end of two lines is the first line's while it goes on asking.
 * Across a claim's edge it turns a machine only as the Motor itself would - asked as the drive at its end, as power
 * goes along a cable ({@link DrawRights#mayMove}).
 * <p>
 * On the client it is a {@link DriveSource} as far round as the drive at its line's end, so the rods and gears go round
 * with the Motor's shaft as one (ShaftRenderer) - or with a running belt at its end, as its gearbox turns them. A
 * Nookworks hand-worked machine at the line's end draws its axle to it and goes round with it, as with a Motor's shaft
 * (mixin.DriveMixin; the user, 2026-10-31).
 */
public class ShaftBlockEntity extends BlockEntity implements Crankable, DriveSource, Readout {
    private final CrankMotion motion = new CrankMotion();
    /** The line as last walked on the server, and in which tick: a Motor asks twice a tick. */
    private ShaftLine.@Nullable Line line;
    private long lineAt = Long.MIN_VALUE;
    /**
     * On the client: what turns each end's half, and which way against it (+1 or -1: what the pieces between make of it),
     * found once a tick; and where the rod stood when it last turned.
     */
    private @Nullable DriveSource[] sources = new DriveSource[2];
    private final int[] signs = {1, 1};
    /** On the client: each half's angle offset, from the Reversing Gears between it and its drive (and its own). */
    private final float[] offsets = new float[2];
    private long sourcesAt = Long.MIN_VALUE;
    private int sourcesThrows = Integer.MIN_VALUE;
    private final float[] still = new float[2];
    /**
     * A Reversing Gear's: how far round, in degrees, its second end's rod stands from where its turning alone puts it
     * against its first end's (ShaftLine.End#offset) - set each time its lever is thrown, so the rod beyond it, now
     * turning the other way, goes on from where it stood rather than jumping to the angle mirrored (the self-review's
     * K17: a thrown gear snapped every piece beyond it). On the client; never saved (a look only); 0 on the server.
     */
    private float flipOffset;
    /** On the client: Reversing Gears thrown so far, so every piece walks to its drive again (their offsets changed). */
    private static int throwsSeen;
    /** On the client: the partial tick last drawn at, for the angle a gear stood at as it is thrown. */
    private static float lastPartial;

    public ShaftBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.SHAFT.get(), pos, state);
    }

    /**
     * Loaded, it has the hand-worked machine at an end of its own look again - after the server's tick, its chunk in: one
     * a world saved before lines of Shafts drew a machine's axle (mixin.DriveMixin) still shows its handle.
     */
    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel server) {
            server.getServer().schedule(new TickTask(server.getServer().getTickCount(), this::fitMachines));
        }
    }

    /** The machine at each of its ends looks again for its drive, as a change beside it would have it do. */
    private void fitMachines() {
        if (this.isRemoved() || !(this.level instanceof ServerLevel server)) {
            return;
        }
        for (Direction port : ShaftLine.ports(this.getBlockState())) {
            BlockPos next = this.worldPosition.relative(port);
            if (!server.isLoaded(next)) {
                continue;
            }
            BlockState machine = server.getBlockState(next);
            if (machine.hasProperty(Drive.PROPERTY)) {
                BlockState looked = machine.updateShape(server, server, next, port.getOpposite(), this.worldPosition, this.getBlockState(), server.getRandom());
                if (looked != machine && looked.is(machine.getBlock())) {
                    server.setBlock(next, looked, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Its line as it stands this tick (see {@link ShaftLine#of}). */
    public ShaftLine.Line line() {
        Level level = this.getLevel();
        if (level == null) {
            return ShaftLine.Line.NONE;
        }
        long now = level.getGameTime();
        if (this.line == null || this.lineAt != now) {
            this.line = ShaftLine.of(level, this.worldPosition);
            this.lineAt = now;
        }
        return this.line;
    }

    /**
     * The machine its line turns, if it may now: one there, wanting a turn, the drive's to turn as the Motor would turn it
     * set against it (claims), and no other line's this tick.
     */
    private @Nullable Crankable machine(ServerLevel level) {
        ShaftLine.Line line = this.line();
        if (line.status() != ShaftLine.Status.DRIVES || line.machine() == null || line.drivePos() == null) {
            return null;
        }
        BlockEntity machine = line.machine();
        if (machine.isRemoved() || !DrawRights.mayMove(level, line.drivePos(), line.drive(), machine.getBlockPos(), machine)) {
            return null;
        }
        return (Crankable) machine;
    }

    @Override
    public boolean wantsTurn() {
        if (!(this.level instanceof ServerLevel level)) {
            return false;
        }
        Crankable machine = this.machine(level);
        // a drive that cannot turn now claims nothing: a dead Motor's line held the machine from a live one's for good
        return machine != null && Kinetics.driving(level, this.line().drive()) && machine.wantsTurn()
                && ShaftLine.claim((BlockEntity) machine, this.line().drivePos(), level.getGameTime());
    }

    /**
     * What a turn of it turns: the machine at its line's end, while the line drives one and its drive may turn it - with
     * work or none. A Motor stopped by redstone then holds what that machine makes, as it holds one on its own shaft
     * (Nookworks' Crankable#passesTo, its b4b27590; r24 review, GM-01: a press beyond a Shaft dropped its cakes).
     */
    @Override
    public List<BlockEntity> passesTo() {
        if (!(this.level instanceof ServerLevel level)) {
            return List.of();
        }
        Crankable machine = this.machine(level);
        return machine == null ? List.of() : List.of((BlockEntity) machine);
    }

    /** The pieces of the quest book's long line, and how often (ticks) a turning line is looked at for it. */
    private static final int LONG_LINE = 8;
    private static final int LOOK_EVERY = 20;
    /** When its turning line was last looked at for them. Not saved: a line just loaded is looked at once more. */
    private long lookedAt = Long.MIN_VALUE / 2;

    @Override
    public void turn(ServerLevel level) {
        Crankable machine = this.machine(level);
        if (machine != null && ShaftLine.claim((BlockEntity) machine, this.line().drivePos(), level.getGameTime())) {
            machine.turn(level);
            TecTriggers.didNear(level, this.worldPosition, TecTriggers.LINE_TURNED);
            // the quest book's long line and line round a corner with a Clutch, looked at a second apart, with someone near
            if (level.getGameTime() - this.lookedAt >= LOOK_EVERY && TecTriggers.anyNear(level, this.worldPosition)) {
                this.lookedAt = level.getGameTime();
                List<BlockState> pieces = ShaftLine.pieces(level, this.worldPosition);
                if (pieces.size() >= LONG_LINE) {
                    TecTriggers.didNear(level, this.worldPosition, TecTriggers.LINE_LONG);
                }
                boolean corner = pieces.stream().anyMatch(piece -> piece.getBlock() instanceof BevelGearboxBlock || piece.getBlock() instanceof HobsonJointBlock);
                if (corner && pieces.stream().anyMatch(piece -> piece.getBlock() instanceof ClutchBlock)) {
                    TecTriggers.didNear(level, this.worldPosition, TecTriggers.LINE_ROUNDED);
                }
            }
        }
    }

    @Override
    public CrankMotion motion() {
        return this.motion;
    }

    /** Turned only along its line: at one of its own ends. */
    @Override
    public boolean drivenFrom(Direction side) {
        return ShaftLine.hasPort(this.getBlockState(), side);
    }

    // ---- on the client: going round with the drive at its line's end ----

    /**
     * What turns the half of it at its end {@code index} (0 or 1 of its ports), found by walking out of each end to a
     * drive, once a tick, with the way it turns that half: a whole piece turns with a drive at either end (with one at
     * both, the one turning it - a Motor or a wheel before a belt it turns - else the first's: they turn it alike, or
     * stall), its far half as the piece passes the turning on (a gear the other way); a disengaged Clutch's halves each
     * with the drive on their own side only.
     */
    private @Nullable DriveSource source(int index) {
        Level level = this.getLevel();
        if (level == null) {
            return null;
        }
        long now = level.getGameTime();
        if (now != this.sourcesAt || this.sourcesThrows != throwsSeen) {
            this.sourcesAt = now;
            this.sourcesThrows = throwsSeen;
            BlockState state = this.getBlockState();
            List<Direction> ports = ShaftLine.ports(state);
            this.sources = new DriveSource[2];
            this.signs[0] = 1;
            this.signs[1] = 1;
            this.offsets[0] = 0F;
            this.offsets[1] = 0F;
            if (ports.size() == 2) {
                ShaftLine.End a = this.endToward(level, ports.get(0));
                ShaftLine.End b = this.endToward(level, ports.get(1));
                DriveSource fromA = a == null ? null : drive(level, a);
                DriveSource fromB = b == null ? null : drive(level, b);
                if (ShaftLine.passes(state)) {
                    int through = ShaftLine.transfer(state, ports.get(0), ports.get(1));
                    if (fromA != null && fromB != null && (!fromA.turning() && fromB.turning()
                            || fromA instanceof BeltDrive && !(fromB instanceof BeltDrive) && fromB.turning())) {
                        fromA = null; // a drive at each end: drawn by the one turning it (the other freewheels, a belt is turned)
                    }
                    // the drive's rod stands at turn x this half + offset, so this half at turn x (the drive's - offset); the
                    // far half as this piece passes it on, its own offset (a Reversing Gear's) with it
                    if (fromA != null) {
                        this.sources[0] = this.sources[1] = fromA;
                        this.signs[0] = a.turn();
                        this.signs[1] = a.turn() * through;
                        this.offsets[0] = -a.turn() * a.offset();
                        this.offsets[1] = through * this.offsets[0] + ShaftLine.offsetThrough(level, this.worldPosition, state, ports.get(0));
                    } else if (fromB != null) {
                        this.sources[0] = this.sources[1] = fromB;
                        this.signs[1] = b.turn();
                        this.signs[0] = b.turn() * through;
                        this.offsets[1] = -b.turn() * b.offset();
                        this.offsets[0] = through * this.offsets[1] + ShaftLine.offsetThrough(level, this.worldPosition, state, ports.get(1));
                    }
                } else {
                    this.sources[0] = fromA;
                    this.sources[1] = fromB;
                    this.signs[0] = a == null ? 1 : a.turn();
                    this.signs[1] = b == null ? 1 : b.turn();
                    this.offsets[0] = a == null ? 0F : -a.turn() * a.offset();
                    this.offsets[1] = b == null ? 0F : -b.turn() * b.offset();
                }
            }
        }
        return this.sources[index];
    }

    /** The line's end out of its end {@code port}, where a drive, or a belt's gearbox, turns it; null where none does. */
    private ShaftLine.@Nullable End endToward(Level level, Direction port) {
        ShaftLine.End end = ShaftLine.walkOut(level, this.worldPosition, port);
        if (end.cut() || end.pieces() >= ShaftLine.MOST) {
            return null;
        }
        if (Drive.drives(level.getBlockState(end.at()), end.out())) {
            return level.getBlockEntity(end.at()) instanceof DriveSource ? end : null;
        }
        return level.getBlockEntity(end.at()) instanceof ConveyorBeltBlockEntity belt && belt.drivenFrom(end.out().getOpposite()) ? end : null;
    }

    /** What turns the line at {@code end} ({@link #endToward}'s): its drive, or the belt there. */
    private static DriveSource drive(Level level, ShaftLine.End end) {
        BlockEntity there = level.getBlockEntity(end.at());
        return there instanceof ConveyorBeltBlockEntity belt ? new BeltDrive(belt, end.out().getOpposite()) : (DriveSource) there;
    }

    /** A running belt as the drive of a line at its {@code side}: its gearbox turns the line with its run. */
    private record BeltDrive(ConveyorBeltBlockEntity belt, Direction side) implements DriveSource {
        @Override
        public float shaftDegrees(float partialTick) {
            return this.belt.shaftDegrees(this.side, partialTick);
        }

        @Override
        public boolean turning() {
            return this.belt.getBlockState().getValue(ConveyorBeltBlock.RUNNING);
        }

        @Override
        public Direction spinAxis() {
            return DriveSource.positive(this.side.getAxis());
        }
    }

    /**
     * How far round the half at its end {@code index} is, about the positive end of its own line there: the drive's angle
     * about its own line's positive end, the other way where the pieces between turn it so.
     */
    public float degrees(int index, float partialTick) {
        lastPartial = partialTick;
        DriveSource source = this.source(index);
        if (source != null && source.turning()) {
            float degrees = source.shaftDegrees(partialTick) * this.signs[index] + this.offsets[index];
            this.still[index] = degrees;
            return degrees;
        }
        return this.still[index];
    }

    /** A Reversing Gear's angle offset (see the field): 0 for any other piece, and on the server. */
    public float flipOffset() {
        return this.flipOffset;
    }

    /** Sets a Reversing Gear's angle offset: as its lever is thrown on the client ({@link #setBlockState}); and by tests. */
    public void setFlipOffset(float degrees) {
        this.flipOffset = degrees;
    }

    /**
     * A Reversing Gear's offset after its lever is thrown, its second end's rod standing at {@code far} degrees and its
     * offset {@code offset} before: whichever end its drive is at, the rod at the other end stands where it stood, now
     * turning the other way (its second end at -t x its first + the new offset, where it was t x its first + the old).
     */
    public static float thrown(float far, float offset) {
        return Mth.wrapDegrees(2F * far - offset);
    }

    /**
     * On the client, a Reversing Gear's lever thrown (its state changed, {@link LeveredShaftBlock#POWERED}): its offset set
     * so the pieces beyond it go on from where they stood ({@link #thrown}, at the angle its second end stood at as last
     * drawn, before the change is walked), and every piece walks to its drive again.
     */
    @Override
    public void setBlockState(BlockState state) {
        BlockState before = this.getBlockState();
        if (this.level != null && this.level.isClientSide() && before.getBlock() instanceof ReversingGearBlock && state.is(before.getBlock())
                && before.getValue(LeveredShaftBlock.POWERED) != state.getValue(LeveredShaftBlock.POWERED)) {
            this.flipOffset = thrown(this.drawn(1), this.flipOffset);
            throwsSeen++;
        }
        super.setBlockState(state);
    }

    /** The angle its half {@code index} stands at as last worked out, without walking again (the line may have changed). */
    private float drawn(int index) {
        DriveSource source = this.sources[index];
        return source != null && source.turning() ? source.shaftDegrees(lastPartial) * this.signs[index] + this.offsets[index] : this.still[index];
    }

    @Override
    public float shaftDegrees(float partialTick) {
        return this.degrees(0, partialTick);
    }

    @Override
    public boolean turning() {
        DriveSource source = this.source(0);
        return source != null && source.turning();
    }

    @Override
    public Direction spinAxis() {
        List<Direction> ports = ShaftLine.ports(this.getBlockState());
        return DriveSource.positive(ports.isEmpty() ? Direction.Axis.Z : ports.get(0).getAxis());
    }

    // ---- what Jade shows ----

    @Override
    public void readout(Consumer<Component> lines) {
        BlockState state = this.getBlockState();
        if (state.getBlock() instanceof LeveredShaftBlock levered) {
            lines.accept(levered.leverLine(state));
            if (levered instanceof ClutchBlock && state.getValue(ClutchBlock.POWERED)) {
                return; // apart: its line, ending here, would only say so again
            }
        }
        ShaftLine.Line line = this.line();
        switch (line.status()) {
            case DRIVES, WHEELS -> this.drivesLine(line, lines);
            case TOO_LONG -> lines.accept(Component.translatable("gui.nooktech.shaft.too_long", ShaftLine.MOST).withColor(TecText.WARN));
            case NO_DRIVE -> lines.accept(Component.translatable("gui.nooktech.shaft.no_drive").withColor(TecText.QUIET));
            case TWO_DRIVES -> this.twoDrivesLine(lines);
            case NO_MACHINE -> lines.accept(Component.translatable("gui.nooktech.shaft.no_machine").withColor(TecText.QUIET));
            case TAKEN -> lines.accept(Component.translatable("gui.nooktech.shaft.taken").withColor(TecText.WARN));
            case DISENGAGED -> lines.accept(Component.translatable("gui.nooktech.clutch.disengaged").withColor(TecText.WARN));
        }
    }

    /**
     * What its line turns, and how fast while its drive turns it; while its drive stands (a Motor out of power or held by
     * redstone, a belt's run still), only what it is joined to - it said it turned it, in green, on a dead line.
     */
    private void drivesLine(ShaftLine.Line line, Consumer<Component> lines) {
        Component machine = line.machine().getBlockState().getBlock().getName();
        if (this.level instanceof ServerLevel server && Kinetics.driving(server, line.drive())) {
            lines.accept(Component.translatable("gui.nooktech.shaft.drives_rpm", machine, rpm(line.drive())).withColor(TecText.GOOD));
        } else {
            lines.accept(Component.translatable("gui.nooktech.shaft.drives_still", machine).withColor(TecText.QUIET));
        }
    }

    /**
     * A line with a drive at both ends: stalled where they turn it against each other (the other way, or at two speeds),
     * else turned from both ends, or from the one end that turns at its pace - a Motor at each end only means both are
     * there (ShaftLine), and one out of power or held by redstone freewheels: it said both turned it, in green, while the
     * player looked for the dead one - else still.
     */
    private void twoDrivesLine(Consumer<Component> lines) {
        if (!(this.level instanceof ServerLevel server)) {
            return;
        }
        BlockEntity turning = null;
        int ends = 0;
        for (Direction port : ShaftLine.ports(this.getBlockState())) {
            ShaftLine.End end = ShaftLine.walkOut(server, this.worldPosition, port);
            BlockEntity drive = end.cut() ? null : server.getBlockEntity(end.at());
            if (stalled(server, drive)) {
                lines.accept(Component.translatable("gui.nooktech.shaft.two_drives_stalled").withColor(TecText.WARN));
                return;
            }
            if (Kinetics.driving(server, drive)) {
                ends++;
                if (turning == null) {
                    turning = drive;
                }
            }
        }
        if (ends == 2) {
            lines.accept(Component.translatable("gui.nooktech.shaft.two_drives_turning", rpm(turning)).withColor(TecText.GOOD));
        } else if (ends == 1) {
            lines.accept(Component.translatable("gui.nooktech.shaft.two_drives_one_turning", rpm(turning)).withColor(TecText.GOOD));
        } else {
            lines.accept(Component.translatable("gui.nooktech.shaft.two_drives_still").withColor(TecText.QUIET));
        }
    }

    /** Whether the set {@code drive} is coupled into stands, its drives set against each other (kinetic.Kinetics). */
    private static boolean stalled(ServerLevel level, @Nullable BlockEntity drive) {
        if (drive instanceof MotorBlockEntity motor) {
            return Kinetics.stalled(level, motor);
        }
        return drive instanceof ConveyorBeltBlockEntity belt && Kinetics.netFor(level, belt).jammed();
    }

    /** How fast {@code drive} turns a line, in revolutions a minute: a Motor at its gear's speed, a belt's run or a wheel at theirs. */
    private static int rpm(@Nullable BlockEntity drive) {
        return switch (drive) {
            case MotorBlockEntity motor -> Spin.rpm(Motors.speed(motor));
            case ConveyorBeltBlockEntity belt -> Spin.rpm(belt.speed());
            case DriveWheelBlockEntity wheel -> Spin.rpm(KineticHooks.wheelSpin(wheel));
            case null, default -> 0;
        };
    }
}

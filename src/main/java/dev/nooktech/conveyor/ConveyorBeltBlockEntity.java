package dev.nooktech.conveyor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.conveyor.ConveyorBeltBlock.Corner;
import dev.nooktech.conveyor.ConveyorBeltBlock.Slope;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.kinetic.Kinetics;
import dev.nooktech.kinetic.Spin;
import dev.nooktech.kinetic.WheelReach;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.shaft.BevelGearboxBlock;
import dev.nooktech.shaft.ShaftLine;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.CrankMotion;
import dev.nookworks.machine.Crankable;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.machine.Readout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;

/**
 * A Conveyor Belt's drive and what it carries. A Nookworks Motor's shaft set against a belt's side (or a Drive Wheel's
 * axle, or a line of Shafts brought to it) turns it, as it turns any machine with a handle (Crankable): each turn keeps
 * the belt's whole run running until a little after the Motor's next turn, however long the server's workTime setting
 * makes the Motor's turns (a fixed time ran out before a slowed Motor turned again, and the run stopped and started
 * every turn). A running belt carries what stands or lies on it - items, animals, players - at its run's speed and the
 * way its drive turns it ({@link #motion}, kinetic.Kinetics): the way it was laid, or back against it driven the other way;
 * a block in eight ticks for a bare Motor, four times that for one with a velarium speed gear.
 * <p>
 * A run is the belts the things on it pass through, not a straight line: from a belt on to the one it carries into,
 * whichever way that one carries (round a corner), and back to every belt that carries into it - but never into a belt
 * that faces it head-on - {@link #longestRun} belts at most (the server's setting, {@link #RUN} by default), walked from
 * the driven belt and kept until a belt is set down, taken away or turned, or the setting changes, or a second or two at
 * most (Nookworks' networks' KEEP; a belt in a chunk loaded meanwhile joins then), read only through loaded chunks. Driven backward, it is the same run walked the other way: things go back onto
 * the belt behind each (a corner's feeder round its corner), and off the run's tails.
 * <p>
 * Things that do not live (items) go along the middle of the belt's top - round a corner's quarter circle - as far as
 * the speed takes them in a tick, from belt to belt, so none overshoots a corner or misses a belt at any speed; what
 * lives is pushed, walking it, and never faster than {@link #LIVING_MOST} (its feet slip on a faster belt). Over a block
 * that takes from above ({@link BeltIntake}: a hopper, a Long Hopper Intake, a Nookworks sorter), an item passing the
 * belt's middle is handed down into it, as much as it takes; the rest rides on.
 * <p>
 * At the end of its run, a belt hands what reaches its last quarter into the block there - a chest, a Nookworks machine,
 * a Long Hopper Intake, a hopper - as a hopper takes what lies on it, whole stacks at once; what that will not take waits
 * at the belt's very end, and what comes after backs up behind it. It is not pushed on past the end (into a hopper's
 * funnel, it went off the belt into the gap beside the funnel, out of reach of both). Where nothing takes items, they go
 * off its end. A belt there that does not carry on from it - one facing it head-on - is a wall to all it carries: what
 * reaches the seam lies still there (the two pushed it back and forth across the seam, and both their Motors ran for
 * it).
 * <p>
 * Its Motor spends only its idle power on an idle run: a run wants turning while something on it moves or has come onto
 * it in the last two seconds - or the Motor's turn and a little, where the server's workTime makes that longer ({@link
 * #window}) - and while things lie on it that its stopping left there (its Motor run dry or held by redstone mid-carry:
 * they want turning again once it can). A belt with things lying still on it while it runs - pressed against a full
 * chest, or a wall - has nothing to do, and the run stops wanting until what lies on it changes. Where several Motors
 * drive one run, the belts they meet take turns asking for its work ({@link #kinetic}), so each pays its share.
 * <p>
 * Things lying on a belt do not stop one another, so what a run's end does not take piles there, not back along the run:
 * a Long Hopper outlet setting things down onto a belt counts that pile ({@link #endPile}) as it counts what lies before
 * it.
 * <p>
 * A comparator reads how full it is ({@link #signal(List, BlockPos)}), told as soon as that changes - on a belt that
 * runs or that a drive asks after, from what it looks at anyway; on one no drive asks after, by a look now and then while
 * a comparator stands where it could read it.
 * <p>
 * It keeps who set it down ({@link BeltOwners}), and hands nothing into a block in a claim they may not break in
 * ({@link #mayHandInto}).
 */
public class ConveyorBeltBlockEntity extends BlockEntity implements Crankable, Readout {
    /** Belts one drive runs at most by default: the server's setting's default ({@link #longestRun}), the most it may be. */
    public static final int RUN = dev.nooktech.TecServerConfig.LONGEST_RUN_MOST;
    /** Blocks a tick it carries things at a bare Motor's speed (kinetic.Spin#BARE): a block in eight ticks, as its texture moves. */
    public static final double SPEED = 0.125;
    /** Blocks a tick at most it pushes what lives: its feet slip on a faster belt (x4 a bare Motor's pace). */
    public static final double LIVING_MOST = 0.5;
    /** Ticks a run runs on past the Motor's next turn, so that one turn meets the next. */
    static final int MARGIN = 4;
    /** Ticks a run goes on wanting turns after anything on it last moved or came onto it, at the least ({@link #window}). */
    public static final int GRACE = 40;
    /** Ticks between looks at a still belt's top while a drive waits on it. */
    static final int LOOK_EVERY = 4;
    /** The least a walk of the run is trusted with nothing said to change it (Nookworks' networks' KEEP). */
    private static final int KEEP = 20;
    /** How far into the block it faces an item has come when it is at the belt's end: its last quarter. */
    static final double END = 0.25;
    /** Degrees a tick its drums turn at a bare Motor's speed: the belt's speed round a drum two pixels across its middle. */
    public static final float DRUM_DEGREES = (float) Math.toDegrees(SPEED / (2.0 / 16.0));
    /**
     * Degrees a tick at most its drums are drawn turning: their pace at a bare Motor's speed, 57 degrees. A drum's hub is a
     * square, alike every quarter turn; at twice that it steps more than an eighth of a turn between frames at thirty frames
     * a second, and is seen turning backward (at x4, x8 and x16 it strobed). A faster run's drums are drawn at this, what
     * it carries going at its speed all the same - as a line of Shafts is drawn at most {@link Spin#DRAWN_MOST}.
     */
    public static final float DRUMS_DRAWN_MOST = DRUM_DEGREES;
    /** How far a thing must have gone in a tick to have moved, squared (a hundredth of a block). */
    private static final double MOVED = 1.0E-4;
    /** How far off its way a thing may lie, either side: to its rails, two pixels in from each side. */
    private static final double RAILS = 6.0 / 16.0;
    /** Belts at most one thing goes on through in a tick (half a block at x4, round corners in quarters: room to spare). */
    private static final int MOST_STEPS = 12;
    /** Its run's speed and way, as the model picks its moving belt's texture by them (ConveyorBeltModel). */
    public static final ModelProperty<Integer> MOTION = new ModelProperty<>();
    /** Who set it down; null for one set down before belts kept owners, or by no player. */
    private @Nullable UUID owner;
    private final DrawRights drawRights = new DrawRights();

    /**
     * Bumped whenever a belt is set down, taken away or turned anywhere: every drive walks its run again before it next
     * asks. Belts change by hand, seldom, and a walk is a few dozen blocks. Server thread only.
     */
    private static long changes;
    /**
     * What a belt moved this tick, and when (the game tick), on the server and on the client: what lies over two belts is
     * carried by the first that comes to it in a tick, not twice. Each side's own thread only; weak, so nothing is held
     * for it.
     */
    private static final Map<Entity, Long> LIFTED = new WeakHashMap<>();
    private static final Map<Entity, Long> LIFTED_CLIENT = new WeakHashMap<>();

    private final CrankMotion motion = new CrankMotion();
    private long runUntil = Long.MIN_VALUE;
    /** Until when its run's drive goes round with nothing for it to carry: it runs on with it, empty (a Motor idling). */
    private long idleUntil = Long.MIN_VALUE;
    /**
     * Its run's speed and way (kinetic.Spin's number for a run: plus the way it was laid), as last worked out - kept while
     * it stands, so it starts again as it went; told to the client, which carries and draws by it.
     */
    private int speed = Spin.BARE;
    /** The tick it last asked its Motor for its run's work (the run's driven belts take turns, kinetic.Kinetics). */
    private long payerAt = Long.MIN_VALUE;
    /** Until when a Motor drives its run at this belt (one of the belts taking turns asking for the run's work). */
    private long drivenAtUntil = Long.MIN_VALUE;
    /** Whether its run's Motors are set against each other, as last worked out. */
    private boolean driveJammed;
    /** Whether its run is longer than {@link #longestRun} belts, as last worked out: too long to turn. */
    private boolean tooLong;
    /**
     * Whether its run stands with a Motor set against one of its belts that is not trying to turn - out of power, or held
     * by its redstone mode - and nothing else turning it, as last worked out: the Motor's own line said why, the belt only
     * that it waited, or that it was idle.
     */
    private boolean motorStopped;
    /** How far round its drums stood when they last stopped or changed speed, since when, and at what speed. */
    private float drumsStill;
    private long drumsFrom;
    private int drumsSpeed;
    /** The same for a line of Shafts its gearbox turns (at a Motor's pace, not its drums'). */
    private float shaftStill;
    private long shaftFrom;
    private int shaftSpeed;
    /** Until when a drive is asking after it: while one is, it looks at what lies on it. */
    private long askedUntil = Long.MIN_VALUE;
    /** When something on it last moved, or came onto it. */
    private long loadedAt = Long.MIN_VALUE;
    /** What lay on it when it was last looked at (0 nothing), so something coming onto a still belt is seen. */
    private int lying;
    /**
     * Things lie on it, and none moved while it ran: they are pressed against what does not take them. Only a running
     * belt finds it so; things a stopped run left lying where they were going are not, and want it running again.
     */
    private boolean jammed;
    /**
     * What the comparators beside it read from it as last read or told ({@link #signal(List, BlockPos)}), so they are
     * told again only when it changes; -1 until first worked out, so those beside a belt just loaded are told what it
     * reads.
     */
    private int signal = -1;
    /** As a drive: its run as last walked, when, and as of which change of belts. */
    private List<ConveyorBeltBlockEntity> run = List.of();
    private long walkedAt = Long.MIN_VALUE;
    private long walkedChanges = -1;
    /** The longest run the server allowed when it was last walked: walked again when the setting changes. */
    private int walkedLongest = -1;
    private @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> into;
    private @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> intoBack;
    /** What stands at its sides, as a Sorting Tunnel puts things out into it. */
    private final Map<Direction, BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction>> intoAside = new java.util.EnumMap<>(Direction.class);
    /** What a turn of its run passes on ({@link #passesTo}), and in which tick it was worked out. Not saved. */
    private List<BlockEntity> passed = List.of();
    private long passedAt = Long.MIN_VALUE;

    public ConveyorBeltBlockEntity(BlockPos pos, BlockState state) {
        this(TecBlockEntities.CONVEYOR_BELT.get(), pos, state);
    }

    /** A belt of another kind: a Sorting Tunnel ({@link SortingTunnelBlockEntity}), a belt with its housing over it. */
    protected ConveyorBeltBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** A belt was set down, taken away or turned: the runs are walked again. */
    static void runsChanged(Level level) {
        if (!level.isClientSide()) {
            changes++;
        }
    }

    /** The way it was laid: the way it carries, driven forward. */
    public Direction facing() {
        return this.getBlockState().getValue(ConveyorBeltBlock.FACING);
    }

    /** Its run's speed and way: plus the way it was laid, minus back against it, in half turns ({@link Spin#BARE} for a bare Motor's pace). */
    public int speed() {
        return this.speed;
    }

    /**
     * The belts one run holds at most, its Motors turning it whole: the server's setting (TecServerConfig#LONGEST_RUN,
     * {@link #RUN}, 1,024, by default and at most - why that much and no more, there).
     */
    public static int longestRun() {
        return dev.nooktech.TecServerConfig.longestRun();
    }

    /** Blocks a tick a run going {@code speed} (half turns, either way) carries things: {@link #SPEED} a bare Motor's turn. */
    public static double pace(int speed) {
        return Math.abs(speed) * SPEED / Spin.BARE;
    }

    /**
     * What the reckoning of its coupled set found this tick (kinetic.Kinetics): its run's speed and way ({@code speed} 0
     * for none: no Motor, or Motors set against each other, {@code jammed}), whether a drive turns it now, whether a Motor
     * drives the run at this belt, whether it is the belt of those asking for the run's work this tick, whether the run
     * is too long to turn ({@code speed} 0 then too), and whether it stands for a Motor of its own that is not trying to
     * turn ({@code motorStopped}).
     */
    public void kinetic(int speed, boolean spinning, boolean driven, boolean payer, boolean jammed, boolean tooLong, boolean motorStopped,
            long now) {
        this.askedUntil = now + 1;
        this.tooLong = tooLong;
        this.motorStopped = motorStopped;
        if (driven) {
            this.drivenAtUntil = now + 1;
        }
        this.driveJammed = jammed;
        if (spinning) {
            this.idleUntil = now + 1;
        }
        if (speed == 0) {
            this.runUntil = Math.min(this.runUntil, now - 1); // set against each other, its Motors stand at once
            this.idleUntil = Math.min(this.idleUntil, now - 1);
        }
        if (payer) {
            this.payerAt = now;
        }
        if (speed != 0 && speed != this.speed) {
            this.speed = speed;
            // saved with it: a run turned round while it runs sets no block state, and a belt in a chunk nothing else
            // changed was not written - it came back the old way, its first tick the wrong way
            this.setChanged();
            if (this.level != null) {
                this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Ticks a run goes on wanting turns after anything on it last moved or came onto it: {@link #GRACE}, or a Motor's
     * turn and a little where the server's workTime makes its turns longer than that. Its Motor counts toward its next
     * turn only while something wants one, so a fixed two seconds ran out before a slowed Motor's turn came round: what
     * was handed in at a backed-up run's end, the rest still to move up, never got the run going again.
     */
    static int window() {
        return Math.max(GRACE, MachineTuning.time(MotorBlockEntity.TICKS_PER_TURN) + MARGIN);
    }

    /**
     * Whether a turn would do anything: a belt of its run, or of a run riding beside it (Kinetics.Net#riding), has work
     * ({@link #hasWork}) - asked of a belt a Motor drives, only on the ticks it is the one of them asking. Asked by its
     * Motor every tick - whether or not it can turn now, for power or redstone - which also has its run's turning worked
     * out and handed round. A run too long to turn has none: its Motor paid for turns that only crept its load along
     * (r21 review, T02-1).
     */
    @Override
    public boolean wantsTurn() {
        if (!(this.level instanceof ServerLevel level)) {
            return false;
        }
        Kinetics.Net net = Kinetics.netFor(level, this);
        long now = level.getGameTime();
        if (now <= this.drivenAtUntil && this.payerAt != now) {
            return false; // another of the belts its Motors drive asks this tick
        }
        int window = window();
        for (ConveyorBeltBlockEntity belt : this.run(level)) {
            if (!belt.tooLong && belt.hasWork(now, window)) {
                return true;
            }
        }
        for (ConveyorBeltBlockEntity belt : net.riding(this)) {
            if (!belt.tooLong && belt.hasWork(now, window)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether it has work for a drive: something on it moved or came onto it within {@code window} ticks, or it stands
     * with things lying on it that are not backed up ({@link #jammed}) - left where they were going when its run stopped
     * for want of a turn (its Motor run dry, held by redstone, a Drive Wheel's Motor short of power for it, or a slowed
     * Motor's first turn still to come). Those change nothing it looks at, so they woke nothing: the run stood loaded,
     * its Motor idle, until something new came onto it.
     */
    private boolean hasWork(long now, int window) {
        return this.loadedAt >= now - window || this.lying != 0 && !this.jammed && now > this.runUntil;
    }

    /** One turn: every belt of its run, and of the runs riding beside it, runs on until a little after the next. */
    @Override
    public void turn(ServerLevel level) {
        long until = level.getGameTime() + MachineTuning.time(MotorBlockEntity.TICKS_PER_TURN) + MARGIN;
        List<ConveyorBeltBlockEntity> turned = new ArrayList<>(this.run(level));
        turned.addAll(Kinetics.netFor(level, this).riding(this));
        for (ConveyorBeltBlockEntity belt : turned) {
            if (!belt.driveJammed && !belt.tooLong) {
                belt.runUntil = Math.max(belt.runUntil, until);
            }
        }
    }

    @Override
    public CrankMotion motion() {
        return this.motion;
    }

    /**
     * What a turn of its run turns in its turn, running now or not (Nookworks' Crankable#passesTo; kinetic.WheelReach
     * #passedOnByRun): the machines at its gearboxes' lines' far ends and on the wheels on its drums, and the belts beside
     * it - so a Motor stopped by redstone set against it holds what those make, as one on a line of Shafts holds the
     * machine at its end (the self-check of 2026-11-28: a press beyond a belt's line, or on a wheel on its drum, dropped its
     * cakes). Worked out once a tick: every Motor set against it asks each tick.
     */
    @Override
    public List<BlockEntity> passesTo() {
        if (!(this.level instanceof ServerLevel level)) {
            return List.of();
        }
        long now = level.getGameTime();
        if (this.passedAt != now) {
            this.passed = WheelReach.passedOnByRun(level, this);
            this.passedAt = now;
        }
        return this.passed;
    }

    /**
     * Its sides take a shaft, the belt's drums turning across its length - a flat belt's: a slope takes no drive. And from
     * below, a Bevel Gearbox's output pointing up into it (a line of Shafts brought under the belt, turned up through its
     * pan to its drums); not a Motor set under it, whose shaft would meet only the pan. A line there that nothing else
     * drives its gearbox turns while its run runs (shaft.ShaftLine).
     */
    @Override
    public boolean drivenFrom(Direction side) {
        if (this.getBlockState().getValue(ConveyorBeltBlock.SLOPE) != Slope.FLAT) {
            return false;
        }
        if (side == Direction.DOWN) {
            return this.level != null && this.level.getBlockState(this.worldPosition.below()).getBlock() instanceof BevelGearboxBlock
                    && ShaftLine.drives(this.level.getBlockState(this.worldPosition.below()), Direction.DOWN);
        }
        return side.getAxis().isHorizontal() && side.getAxis() != this.facing().getAxis();
    }

    /** Its run, walked again when a belt changed anywhere, when one of it is gone, or when the walk is old. */
    public List<ConveyorBeltBlockEntity> run(ServerLevel level) {
        long now = level.getGameTime();
        boolean gone = false;
        for (ConveyorBeltBlockEntity belt : this.run) {
            gone |= belt.isRemoved();
        }
        int longest = longestRun();
        if (gone || this.walkedChanges != changes || this.walkedLongest != longest
                || now >= this.walkedAt + KEEP + Math.floorMod(this.worldPosition.hashCode(), KEEP) || now < this.walkedAt) {
            this.run = this.walk(level, longest);
            this.walkedChanges = changes;
            this.walkedLongest = longest;
            this.walkedAt = now;
        }
        return this.run;
    }

    /** The belts of its run, walked now (the quest book's line of machines along one belt). */
    public Set<BlockPos> runPositions(ServerLevel level) {
        Set<BlockPos> positions = new HashSet<>();
        for (ConveyorBeltBlockEntity belt : this.walk(level, longestRun())) {
            positions.add(belt.getBlockPos());
        }
        return positions;
    }

    /**
     * The run walked from this belt, nearest first, itself the first (see the class's note): {@code longest} belts at most,
     * or one more where there are more - so a run of exactly that many turns, and one past it is seen to be too long.
     */
    private List<ConveyorBeltBlockEntity> walk(ServerLevel level, int longest) {
        List<ConveyorBeltBlockEntity> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<ConveyorBeltBlockEntity> next = new ArrayDeque<>();
        found.add(this);
        seen.add(this.worldPosition);
        next.add(this);
        while (!next.isEmpty()) {
            ConveyorBeltBlockEntity belt = next.poll();
            BlockState state = belt.getBlockState();
            // ahead, the belt it carries onto (not one facing it head-on); beside, behind, above or below, one carrying onto it
            List<BlockPos> joined = new ArrayList<>(ConveyorBeltBlock.feeders(level, state, belt.getBlockPos()));
            BlockPos ahead = ConveyorBeltBlock.next(level, state, belt.getBlockPos());
            if (ahead != null) {
                joined.addFirst(ahead);
            }
            for (BlockPos at : joined) {
                if (seen.contains(at)) {
                    continue;
                }
                ConveyorBeltBlockEntity other = loaded(level, at);
                if (other == null) {
                    continue;
                }
                if (found.size() > longest) {
                    return List.copyOf(found); // one past the longest found: too long, whatever more there is
                }
                seen.add(at);
                found.add(other);
                next.add(other);
            }
        }
        return List.copyOf(found);
    }

    private static @Nullable ConveyorBeltBlockEntity loaded(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            LevelChunk chunk = MachineIO.loadedChunk(server, pos);
            return chunk != null && chunk.getBlockEntity(pos) instanceof ConveyorBeltBlockEntity belt && !belt.isRemoved() ? belt : null;
        }
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ConveyorBeltBlockEntity belt && !belt.isRemoved() ? belt : null;
    }

    /**
     * What Jade shows of it (Nookworks' plugin reads it): running, in Nookworks' word for it - or running with nothing on
     * it, its Motor idling - and how fast which way; still with a drive waiting on it - its Motors set against each other,
     * its Motor out of power or held by redstone, backed up, loaded and waiting for its Motor's turn, or idle; or still
     * and what would turn it (a slope: a flat belt of its run, not a Motor at its side).
     */
    @Override
    public void readout(Consumer<Component> lines) {
        long now = this.level == null ? 0 : this.level.getGameTime();
        boolean asked = now <= this.askedUntil;
        if (asked && this.driveJammed) {
            lines.accept(Component.translatable("gui.nooktech.conveyor_belt.jammed").withColor(TecText.WARN));
        } else if (asked && this.tooLong) {
            lines.accept(Component.translatable("gui.nooktech.conveyor_belt.too_long", longestRun()).withColor(TecText.WARN));
        } else if (now <= this.runUntil) {
            lines.accept(Component.translatable(MachineStatus.RUNNING.translationKey()).withColor(TecText.GOOD));
            this.speedLine(lines);
        } else if (!asked && this.getBlockState().getValue(ConveyorBeltBlock.SLOPE) != Slope.FLAT) {
            // loud where a Motor stands at its side, turning nothing there; else only what would turn it
            lines.accept(Component.translatable("gui.nooktech.conveyor_belt.still_slope").withColor(this.motorAtSide() ? TecText.WARN : TecText.QUIET));
        } else if (!asked) {
            lines.accept(Component.translatable("gui.nooktech.conveyor_belt.still").withColor(TecText.QUIET));
        } else if (this.motorStopped) {
            lines.accept(Component.translatable("gui.nooktech.conveyor_belt.motor_stopped").withColor(TecText.WARN));
        } else if (this.jammed) {
            lines.accept(Component.translatable("gui.nooktech.conveyor_belt.blocked").withColor(TecText.WARN));
        } else if (now <= this.idleUntil) {
            // going round with its idling Motor: carrying what is on it till the Motor's turn comes, or empty
            lines.accept(Component.translatable(this.hasWork(now, window()) ? MachineStatus.RUNNING.translationKey()
                    : "gui.nooktech.conveyor_belt.running_empty").withColor(TecText.GOOD));
            this.speedLine(lines);
        } else if (this.hasWork(now, window())) {
            lines.accept(Component.translatable("gui.nooktech.conveyor_belt.waiting").withColor(TecText.WARN));
        } else {
            lines.accept(Component.translatable("gui.nooktech.conveyor_belt.idle").withColor(TecText.QUIET));
        }
    }

    /** How fast it carries, which way: blocks a second, the way it was laid or back against it. */
    private void speedLine(Consumer<Component> lines) {
        lines.accept(Component.translatable(this.speed < 0 ? "gui.nooktech.conveyor_belt.speed_back" : "gui.nooktech.conveyor_belt.speed",
                dev.nooktech.upgrade.Upgrades.times(pace(this.speed) * 20)).withColor(TecText.QUIET));
    }

    /** Whether a Motor stands at one of its sides with its shaft into it. */
    private boolean motorAtSide() {
        if (this.level == null) {
            return false;
        }
        for (Direction side : new Direction[] {this.facing().getClockWise(), this.facing().getCounterClockWise()}) {
            BlockState there = this.level.getBlockState(this.worldPosition.relative(side));
            if (there.getBlock() instanceof MotorBlock && there.getValue(MotorBlock.FACING) == side.getOpposite()) {
                return true;
            }
        }
        return false;
    }

    /**
     * How far round its drums are, in degrees about their axle as drawn facing north: turning at {@link #DRUM_DEGREES}
     * a tick times its speed - at most {@link #DRUMS_DRAWN_MOST} - while it runs (its RUNNING state, as the client has
     * it), the way it carries, standing where they stopped while it does not.
     */
    public float drumDegrees(float partialTick) {
        if (this.level == null) {
            return this.drumsStill;
        }
        long now = this.level.getGameTime();
        int turning = this.getBlockState().getValue(ConveyorBeltBlock.RUNNING) ? this.speed : 0;
        if (turning != this.drumsSpeed) {
            this.drumsStill = (float) ((this.drumsStill + (now - this.drumsFrom) * drumRate(this.drumsSpeed)) % 360.0);
            this.drumsFrom = now;
            this.drumsSpeed = turning;
        }
        return (float) ((this.drumsStill + (now - this.drumsFrom + partialTick) * drumRate(turning)) % 360.0);
    }

    /** Degrees a tick its drums are drawn turning at its run's {@code speed}: the belt's pace round them, at most {@link #DRUMS_DRAWN_MOST}. */
    private static double drumRate(int speed) {
        return Math.signum(speed) * Math.min(Math.abs(speed) * (double) DRUM_DEGREES / Spin.BARE, DRUMS_DRAWN_MOST);
    }

    /**
     * How far round a line of Shafts at its {@code side} is turned by its gearbox there, about the positive end of the
     * line's axis: at a Motor's pace a turn of its run's speed - drawn at most {@link Spin#DRAWN_MOST} - the way its run's
     * number has it ({@link Spin#belt}), while it runs; standing where it stopped while it does not.
     */
    public float shaftDegrees(Direction side, float partialTick) {
        if (this.level == null) {
            return this.shaftStill * Spin.belt(this.facing(), side);
        }
        long now = this.level.getGameTime();
        int turning = this.getBlockState().getValue(ConveyorBeltBlock.RUNNING) ? Spin.drawn(this.speed) : 0;
        if (turning != this.shaftSpeed) {
            this.shaftStill = (float) ((this.shaftStill + (now - this.shaftFrom) * Spin.degrees(this.shaftSpeed)) % 360.0);
            this.shaftFrom = now;
            this.shaftSpeed = turning;
        }
        double degrees = (this.shaftStill + (now - this.shaftFrom + partialTick) * Spin.degrees(turning)) % 360.0;
        return (float) degrees * Spin.belt(this.facing(), side);
    }

    /** Whether a drive is asking after it now. */
    public boolean driven() {
        return this.level != null && this.level.getGameTime() <= this.askedUntil;
    }

    /** Whether it is running now (on the server: a turn keeps it so). */
    public boolean running() {
        return this.level != null && this.level.getGameTime() <= Math.max(this.runUntil, this.idleUntil);
    }

    /** Whether things lie still on it, pressed against what does not take them, so its run stopped for them. */
    public boolean jammed() {
        return this.jammed;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ConveyorBeltBlockEntity belt) {
        long now = level.getGameTime();
        boolean running = now <= belt.runUntil || now <= belt.idleUntil;
        if (state.getValue(ConveyorBeltBlock.RUNNING) != running) {
            level.setBlock(pos, state.setValue(ConveyorBeltBlock.RUNNING, running), Block.UPDATE_CLIENTS);
        }
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean looks = Math.floorMod(now + pos.hashCode(), LOOK_EVERY) == 0;
        if (running) {
            List<Entity> on = riding(level, pos, state);
            carry(level, pos, state, belt, on);
            // what lies still at its end, the container past it full, is offered again only as it looks (every fourth tick, as
            // a still belt's is): eight stacks tried against a full chest every tick cost a hundred belts' running (05-2)
            boolean handed = (!belt.jammed || looks) && belt.handIn(server, on);
            belt.look(on, true, handed, now);
            belt.tell(level, pos, signal(on, pos));
            for (Entity entity : on) {
                if (entity instanceof Player player) {
                    TecTriggers.did(player, TecTriggers.BELT_RIDDEN); // a player carried along: their advancement
                }
            }
        } else if (now <= belt.askedUntil) {
            if (looks) {
                List<Entity> on = riding(level, pos, state);
                boolean handed = belt.handIn(server, on);
                belt.look(on, false, handed, now);
                belt.tell(level, pos, signal(on, pos));
            }
        } else {
            if (belt.lying != 0) {
                belt.lying = 0; // no drive asks after it: what lies on it is looked at afresh when one does
                belt.jammed = false;
            }
            // what is thrown onto it or picked up off it, or despawns, while nothing turns it: looked for only where a
            // comparator could read it, so a still belt nobody reads asks after nothing
            if (looks && readByComparator(level, pos)) {
                belt.tell(level, pos, signal(riding(level, pos, state), pos));
            }
        }
    }

    // ---- read by a comparator ----

    /**
     * How full the belt at {@code pos} is, from what is on it ({@code on}): 0 with nothing, else 1 to 15 as the items whose
     * middle lies over it come to a Long Hopper outlet's pile, {@link LongHopperOutletBlockEntity#MOST_LYING} stacks' worth -
     * each counted as the part of its full stack it is, as the outlet and a block handing down onto a belt (BeltDrop) count
     * a pile - and 15 at that or more, as a container reads (Mth.lerpDiscrete). An item over the seam with the next belt is
     * read by the belt under its middle, which carries it: never by both.
     */
    static int signal(List<Entity> on, BlockPos pos) {
        double stacks = 0;
        for (Entity entity : on) {
            if (entity instanceof ItemEntity item && item.isAlive()
                    && Mth.floor(item.getX()) == pos.getX() && Mth.floor(item.getZ()) == pos.getZ()) {
                stacks += (double) item.getItem().getCount() / item.getItem().getMaxStackSize();
            }
        }
        return Mth.lerpDiscrete((float) Math.min(1.0, stacks / LongHopperOutletBlockEntity.MOST_LYING), 0, 15);
    }

    /**
     * What a comparator reads from the belt at {@code pos} now (its block asks, ConveyorBeltBlock#getAnalogOutputSignal):
     * {@link #signal(List, BlockPos)} of what is on it, kept as what the comparators beside it know.
     */
    public static int readSignal(Level level, BlockPos pos, BlockState state) {
        int signal = signal(riding(level, pos, state), pos);
        if (level.getBlockEntity(pos) instanceof ConveyorBeltBlockEntity belt) {
            belt.signal = signal;
        }
        return signal;
    }

    /** Tells the comparators beside it, where what they read from it changed. */
    private void tell(Level level, BlockPos pos, int signal) {
        if (signal != this.signal) {
            this.signal = signal;
            level.updateNeighbourForOutputSignal(pos, this.getBlockState().getBlock());
        }
    }

    /**
     * Whether a comparator could read it: one at a side, or one past a block at a side that a signal passes through - the
     * comparators Level#updateNeighbourForOutputSignal tells - in loaded chunks.
     */
    private static boolean readByComparator(Level level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos at = pos.relative(side);
            if (!level.isLoaded(at)) {
                continue;
            }
            BlockState there = level.getBlockState(at);
            if (there.getBlock() instanceof ComparatorBlock) {
                return true;
            }
            BlockPos past = at.relative(side);
            if (there.isRedstoneConductor(level, at) && level.isLoaded(past) && level.getBlockState(past).getBlock() instanceof ComparatorBlock) {
                return true;
            }
        }
        return false;
    }

    /**
     * On the client too, so a player standing on it is carried as smoothly as what the server moves, and what it carries
     * stops at its end where the server's stops (not edging on, to be put back). And it tells which motion runs here, for
     * the moving textures to be slid between ticks ({@link BeltSlide}).
     */
    public static void clientTick(Level level, BlockPos pos, BlockState state, ConveyorBeltBlockEntity belt) {
        if (state.getValue(ConveyorBeltBlock.RUNNING)) {
            BeltSlide.seen(state, belt.speed, level.getGameTime());
            carry(level, pos, state, belt, riding(level, pos, state));
        }
    }

    /**
     * What it makes of what lies on it ({@code on}): while it runs, anything that moved - or a player on it, whose own
     * game carries them - is work, and things lying still are jammed; while it stands, something come onto it or gone
     * from it since it last looked is work. Anything handed in at its end is work too.
     */
    private void look(List<Entity> on, boolean running, boolean handed, long now) {
        int lying = 0;
        boolean moved = false;
        for (Entity entity : on) {
            if (!entity.isAlive()) {
                continue;
            }
            lying = 31 * lying + entity.getId() + 1;
            if (entity instanceof ItemEntity item) {
                lying = 31 * lying + item.getItem().getCount();
            }
            moved |= entity instanceof Player || entity.position().distanceToSqr(entity.xo, entity.yo, entity.zo) > MOVED;
        }
        if (running) {
            this.jammed = lying != 0 && !moved && !handed;
            if (moved || handed) {
                this.loadedAt = now;
            }
        } else {
            if (lying != this.lying && lying != 0 || handed) {
                this.loadedAt = now;
                this.jammed = false;
            }
        }
        this.lying = lying;
    }

    /**
     * What stands or lies on its top ({@link #top}): items, experience orbs and what lives, not sneaking. Not what flies
     * over it or rides on its own - an arrow, a thrown pearl, a boat or a minecart was taken along the belt's middle as an
     * item is, and an arrow loosed along a running belt dropped onto it.
     */
    static List<Entity> riding(Level level, BlockPos pos, BlockState state) {
        return level.getEntities((Entity) null, top(pos, state), e -> !e.isSpectator() && !e.isShiftKeyDown() && !e.noPhysics
                && (e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof LivingEntity));
    }

    /**
     * Whether {@code item} rides a running belt: the block at its feet, or the one under it (a slope's top reaches into
     * the block over it), is a Conveyor Belt whose run turns now, and the item is on that belt's top. What draws items in
     * from round about - a magnet chest, a geared Long Hopper intake - leaves a running belt's cargo to the belt. Either
     * side: the client draws a running belt as the server runs it.
     */
    public static boolean riding(ItemEntity item) {
        Level level = item.level();
        BlockPos feet = item.blockPosition();
        for (BlockPos pos : new BlockPos[] {feet, feet.below()}) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof ConveyorBeltBlock && state.getValue(ConveyorBeltBlock.RUNNING)
                    && top(pos, state).intersects(item.getBoundingBox())) {
                return true;
            }
        }
        return false;
    }

    /** Its top, where what it carries stands or lies: over a sloped belt, anywhere from its low end's height to its high end's. */
    private static AABB top(BlockPos pos, BlockState state) {
        double low = ConveyorBeltBlock.HEIGHT / 16.0;
        double high = state.getValue(ConveyorBeltBlock.SLOPE) == Slope.FLAT ? low : low + 1;
        // in a Sorting Tunnel, only what is under its roof: what stands on the roof is not on the belt
        double over = state.getBlock() instanceof SortingTunnelBlock ? SortingTunnelBlock.ROOF / 16.0 - low : 0.4;
        return new AABB(pos.getX(), pos.getY() + low - 0.05, pos.getZ(), pos.getX() + 1, pos.getY() + high + over, pos.getZ() + 1);
    }

    // ---- carrying ----

    /**
     * Moves what is on the belt along its run, the way and as fast as its run goes: what lives pushed ({@link #push}),
     * everything else taken along the belts' middle ({@link #advance}). What another belt moved this tick is not moved
     * again; a player is carried by their own game.
     */
    private static void carry(Level level, BlockPos pos, BlockState state, ConveyorBeltBlockEntity belt, List<Entity> on) {
        int sign = belt.speed < 0 ? -1 : 1;
        double along = pace(belt.speed == 0 ? Spin.BARE : belt.speed);
        Map<Entity, Long> lifted = level.isClientSide() ? LIFTED_CLIENT : LIFTED;
        long now = level.getGameTime();
        for (Entity entity : on) {
            if (entity instanceof Player && !level.isClientSide()) {
                continue; // a player's own client carries them
            }
            Long at = lifted.get(entity);
            if (at != null && at == now) {
                continue;
            }
            if (!(entity instanceof LivingEntity) && (Mth.floor(entity.getX()) != pos.getX() || Mth.floor(entity.getZ()) != pos.getZ())) {
                continue; // over the belt beside, which carries it (one set head-on took it back over the seam)
            }
            lifted.put(entity, now);
            if (entity instanceof LivingEntity) {
                push(level, pos, state, belt, entity, on, sign, Math.min(along, LIVING_MOST));
            } else {
                advance(level, belt, entity, sign, along);
            }
        }
    }

    /**
     * Pushes {@code entity}, which lives, along the belt: its own motion along the belt's way kept if faster, drawn in
     * toward the belt's middle across it, and at a wall no further than its leading edge at the belt's end. The belt's way
     * is the way it was laid or, driven backward, back the way things come in (round a corner, toward its feeder).
     */
    private static void push(Level level, BlockPos pos, BlockState state, ConveyorBeltBlockEntity belt, Entity entity, List<Entity> on,
            int sign, double along) {
        Direction way = sign > 0 ? state.getValue(ConveyorBeltBlock.FACING) : ConveyorBeltBlock.entrySide(state);
        Vec3 v = entity.getDeltaMovement();
        double ax = way.getStepX() * along;
        double az = way.getStepZ() * along;
        double cx = way.getAxis() == Direction.Axis.Z ? (pos.getX() + 0.5 - entity.getX()) * 0.1 : 0;
        double cz = way.getAxis() == Direction.Axis.X ? (pos.getZ() + 0.5 - entity.getZ()) * 0.1 : 0;
        double nx = way.getStepX() != 0 ? (Math.abs(v.x) < along ? ax : v.x) : v.x * 0.6 + cx;
        double nz = way.getStepZ() != 0 ? (Math.abs(v.z) < along ? az : v.z) : v.z * 0.6 + cz;
        if (!belt.carriesOn(level, sign) && belt.end(level, sign, entity) == End.WALL) {
            double off = (entity.getX() - pos.getX() - 0.5) * way.getStepX() + (entity.getZ() - pos.getZ() - 0.5) * way.getStepZ();
            double room = Math.max(0, 0.5 - entity.getBbWidth() / 2 - off);
            if (nx * way.getStepX() + nz * way.getStepZ() > room) {
                nx = way.getStepX() != 0 ? room * way.getStepX() : nx;
                nz = way.getStepZ() != 0 ? room * way.getStepZ() : nz;
            }
        }
        entity.setDeltaMovement(nx, v.y, nz);
    }

    /**
     * Takes {@code entity}, which does not live, {@code along} blocks the way its run goes ({@code sign}): along the
     * middle of each belt's top - straight, or round a corner's quarter circle - on to the next belt of the run (or the
     * one behind, driven backward), as far as that goes in a tick, drawn in toward the middle as it goes. It is handed
     * down where it passes the middle of a belt over a block that takes from above (on the server), held at the end of a
     * belt a Loading Arm picks from, stopped with its leading edge at a run's end that takes items or is a wall, and goes
     * off one that is neither. Set on the line of the belt's top - up and down slopes too - unless still falling onto it.
     */
    private static void advance(Level level, ConveyorBeltBlockEntity start, Entity entity, int sign, double along) {
        ConveyorBeltBlockEntity belt = start;
        BlockPos pos = belt.worldPosition;
        BlockState state = belt.getBlockState();
        ServerLevel server = level instanceof ServerLevel s ? s : null;
        if (server != null && entity instanceof ItemEntity item) {
            belt.ridesOn(server, item, sign); // come onto it some way but along the run: a Splitter Tunnel deals it now
        }
        // the side it goes out at, instead of along (a Sorting Tunnel's outlet), and its way there
        Direction aside = belt.aside(entity, sign);
        Path path = belt.path(aside);
        double half = entity.getBbWidth() / 2;
        double t = path.param(entity.getX(), entity.getZ());
        double across = path.across(entity.getX(), entity.getZ()) * 0.6;
        double left = along;
        // on its way already past this belt's edge (its middle over the next): from the edge, as far again; short of
        // where it comes in (over the belt behind): from there
        if (sign > 0 ? t > path.length() : t < 0) {
            left += sign > 0 ? t - path.length() : -t;
            t = sign > 0 ? path.length() : 0;
        }
        t = Math.clamp(t, 0, path.length());
        for (int step = 0; step < MOST_STEPS; step++) {
            double before = t;
            double to = t + sign * left;
            // a stop on this belt, its leading edge at the belt's end: held for an arm, or the run's end a wall or taking items
            if ((sign > 0 ? to + half > path.length() : to - half < 0) && belt.stops(level, sign, entity, path.flat(), aside)) {
                t = sign > 0 ? Math.min(to, path.length() - half) : Math.max(to, half);
                if (server != null && entity instanceof ItemEntity item && path.flat() && belt.handsDown() && passed(before, t, path.length() / 2, sign)
                        && BeltIntake.handDown(server, pos, item)) {
                    return;
                }
                break;
            }
            if (to >= 0 && to <= path.length()) {
                t = to;
                left = 0;
            } else {
                double edge = sign > 0 ? path.length() : 0;
                left -= Math.abs(edge - t);
                t = edge;
            }
            if (server != null && entity instanceof ItemEntity item && path.flat() && belt.handsDown() && passed(before, t, path.length() / 2, sign)
                    && BeltIntake.handDown(server, pos, item)) {
                return;
            }
            boolean atEdge = sign > 0 ? t >= path.length() : t <= 0;
            if (!atEdge) {
                break;
            }
            // at the belt's edge, the way it goes: on to the next belt, or off the run's end
            BlockPos onward = belt.onward(level, sign, aside);
            ConveyorBeltBlockEntity next = onward == null ? null : loaded(level, onward);
            if (next != null && left <= 1.0E-9) {
                break; // at the seam: the next belt carries it on
            }
            if (next != null) {
                double[] at = path.point(t, across);
                belt = next;
                pos = onward;
                state = next.getBlockState();
                aside = next.aside(entity, sign);
                path = next.path(aside);
                t = path.param(at[0], at[1]);
                across = path.across(at[0], at[1]);
                continue;
            }
            if (!belt.stops(level, sign, entity, path.flat(), aside)) {
                // off the run's end: set at its edge, flying on at the belt's pace by its own motion - so it meets
                // what stands past the end as anything thrown does, never set through a wall (out of a Sorting
                // Tunnel's side, thrown out there and dropping, as Nookworks' sorters throw onto open ground)
                double[] at = path.point(t, inside(across));
                Direction way = aside != null ? aside : sign > 0 ? state.getValue(ConveyorBeltBlock.FACING) : ConveyorBeltBlock.entrySide(state);
                entity.setPos(at[0], entity.getY(), at[1]);
                entity.setDeltaMovement(way.getStepX() * along, entity.getDeltaMovement().y, way.getStepZ() * along);
                return;
            }
            t = sign > 0 ? Math.min(t, path.length() - half) : Math.max(t, half);
            break;
        }
        double[] at = path.point(t, inside(across));
        double feet = pos.getY() + top(level, pos, state, path, t, half);
        Vec3 v = entity.getDeltaMovement();
        if (entity.getY() > feet + 0.05 && state.getValue(ConveyorBeltBlock.SLOPE) == Slope.FLAT) {
            entity.setPos(at[0], entity.getY(), at[1]); // still falling onto it: on along, coming down
            entity.setDeltaMovement(0, v.y, 0);
        } else {
            entity.setPos(at[0], feet, at[1]);
            entity.setDeltaMovement(Vec3.ZERO);
        }
    }

    /**
     * How far off the belt's way a thing may lie: between its rails (12 pixels apart), so its middle never stands on the
     * seam with the block beside - where the belt beside, or none, would be the one under it (one handed on from a side
     * feeder, its middle at the seam, lay there for good).
     */
    private static double inside(double across) {
        return Math.clamp(across, -RAILS, RAILS);
    }

    /**
     * Whether going from {@code before} to {@code after}, the way {@code sign}, passed {@code middle} or set out from it
     * (what a side feeder hands onto a T comes onto it at its middle).
     */
    private static boolean passed(double before, double after, double middle, int sign) {
        return sign > 0 ? before <= middle && after >= middle : before >= middle && after <= middle;
    }

    /**
     * The height of a belt's top over {@code pos} under a thing {@code half} wide at {@code t} along it: a flat belt's;
     * on a slope, the line of its top where it is highest under the thing - past its ends going on up or down the belts
     * before and after it - so it stands clear of every tread, never sliding back or falling through.
     */
    private static double top(Level level, BlockPos pos, BlockState state, Path path, double t, double half) {
        if (state.getValue(ConveyorBeltBlock.SLOPE) == Slope.FLAT) {
            return ConveyorBeltBlock.HEIGHT / 16.0;
        }
        return Math.max(slopeTop(level, pos, state, t - half), slopeTop(level, pos, state, t + half));
    }

    private static double slopeTop(Level level, BlockPos pos, BlockState state, double along) {
        if (along > 1) {
            BlockPos next = ConveyorBeltBlock.next(level, state, pos);
            BlockState there = next == null ? null : level.getBlockState(next);
            if (there != null && there.getBlock() instanceof ConveyorBeltBlock && there.getValue(ConveyorBeltBlock.SLOPE) == state.getValue(ConveyorBeltBlock.SLOPE)) {
                return ConveyorBeltBlock.topAt(state, 1) + (state.getValue(ConveyorBeltBlock.SLOPE) == Slope.UP ? along - 1 : 1 - along);
            }
        } else if (along < 0) {
            BlockPos back = ConveyorBeltBlock.previous(level, state, pos);
            BlockState there = back == null ? null : level.getBlockState(back);
            if (there != null && there.getBlock() instanceof ConveyorBeltBlock && there.getValue(ConveyorBeltBlock.SLOPE) == state.getValue(ConveyorBeltBlock.SLOPE)) {
                return ConveyorBeltBlock.topAt(state, 0) + (state.getValue(ConveyorBeltBlock.SLOPE) == Slope.UP ? along : -along);
            }
        }
        return ConveyorBeltBlock.topAt(state, along);
    }

    /**
     * The way along a belt's top that what it carries keeps to, drawn from above: straight from its back to its front
     * through its middle ({@code feed} null; a slope's too, along the level), or round a corner a quarter circle from the
     * middle of the side its feeder comes in at to the middle of its front, about their meeting corner. {@code t} runs
     * from 0 where things come in to {@link #length} where they go out, carried forward; across is how far off the way.
     */
    private record Path(double cx, double cz, Direction facing, @Nullable Direction feed, boolean flat) {
        static Path of(BlockState state, BlockPos pos) {
            Corner corner = state.getValue(ConveyorBeltBlock.CORNER);
            Direction facing = state.getValue(ConveyorBeltBlock.FACING);
            return new Path(pos.getX() + 0.5, pos.getZ() + 0.5, facing, corner == Corner.NONE ? null : ConveyorBeltBlock.entrySide(state),
                    state.getValue(ConveyorBeltBlock.SLOPE) == Slope.FLAT);
        }

        /**
         * A Sorting Tunnel's way out of its side {@code aside}: a quarter circle as a corner's, from the middle of its back
         * where things come in to the middle of that side, about their meeting corner - turned aside as they come in.
         */
        static Path aside(BlockState state, BlockPos pos, Direction aside) {
            return new Path(pos.getX() + 0.5, pos.getZ() + 0.5, aside, ConveyorBeltBlock.entrySide(state), true);
        }

        double length() {
            return this.feed == null ? 1 : Math.PI / 4;
        }

        /** The corner's meeting corner, the middle of the quarter circle. */
        private double kx() {
            return this.cx + 0.5 * (this.facing.getStepX() + this.feed.getStepX());
        }

        private double kz() {
            return this.cz + 0.5 * (this.facing.getStepZ() + this.feed.getStepZ());
        }

        double param(double x, double z) {
            if (this.feed == null) {
                return (x - this.cx) * this.facing.getStepX() + (z - this.cz) * this.facing.getStepZ() + 0.5;
            }
            double wx = this.kx() - x;
            double wz = this.kz() - z;
            double angle = Math.atan2(wx * this.feed.getStepX() + wz * this.feed.getStepZ(), wx * this.facing.getStepX() + wz * this.facing.getStepZ());
            return 0.5 * Math.clamp(angle, 0, Math.PI / 2);
        }

        double across(double x, double z) {
            if (this.feed == null) {
                Direction right = this.facing.getClockWise();
                return (x - this.cx) * right.getStepX() + (z - this.cz) * right.getStepZ();
            }
            return Math.hypot(this.kx() - x, this.kz() - z) - 0.5;
        }

        double[] point(double t, double across) {
            if (this.feed == null) {
                Direction right = this.facing.getClockWise();
                double along = t - 0.5;
                return new double[] {this.cx + along * this.facing.getStepX() + across * right.getStepX(),
                        this.cz + along * this.facing.getStepZ() + across * right.getStepZ()};
            }
            double angle = t / 0.5;
            double r = 0.5 + across;
            return new double[] {this.kx() - r * (Math.cos(angle) * this.facing.getStepX() + Math.sin(angle) * this.feed.getStepX()),
                    this.kz() - r * (Math.cos(angle) * this.facing.getStepZ() + Math.sin(angle) * this.feed.getStepZ())};
        }
    }

    // ---- its run's ends ----

    /** What a belt's end is to what it carries ({@link #end}). */
    private enum End {
        /** Things go on: off its end where nothing takes items (or is not loaded). */
        OPEN,
        /** Items wait at its very end to be handed in: what is there takes items. */
        ITEMS,
        /** Everything stops at its end: a belt there does not carry on from it (one facing it head-on), or a block stands there. */
        WALL
    }

    /** The belt things go on to the way {@code sign} goes: the one it carries onto, or driven backward the one behind. */
    private @Nullable BlockPos onward(Level level, int sign) {
        BlockState state = this.getBlockState();
        return sign > 0 ? ConveyorBeltBlock.next(level, state, this.worldPosition) : ConveyorBeltBlock.previous(level, state, this.worldPosition);
    }

    /** {@link #onward}, or for what goes out at its side {@code aside} (a Sorting Tunnel's) the belt there it is set onto. */
    private @Nullable BlockPos onward(Level level, int sign, @Nullable Direction aside) {
        return aside == null ? this.onward(level, sign) : sideBelt(level, this.worldPosition, aside);
    }

    /**
     * The belt beside {@code pos} at {@code side} that what is put out there is set onto (a Sorting Tunnel's outlet): a
     * flat one at its level, running any way but into {@code pos} - set on one running into it, it would come straight
     * back against the tunnel's side; null with none.
     */
    static @Nullable BlockPos sideBelt(Level level, BlockPos pos, Direction side) {
        BlockPos at = pos.relative(side);
        if (!level.isLoaded(at)) {
            return null;
        }
        BlockState there = level.getBlockState(at);
        if (!(there.getBlock() instanceof ConveyorBeltBlock) || there.getValue(ConveyorBeltBlock.SLOPE) != Slope.FLAT) {
            return null;
        }
        return pos.equals(ConveyorBeltBlock.ahead(level, there, at)) ? null : at;
    }

    /**
     * The side {@code entity}, carried the way {@code sign} goes, goes out of it at instead of on along it, or null: a belt
     * carries everything along; a Sorting Tunnel puts what its lists name out at its sides.
     */
    protected @Nullable Direction aside(Entity entity, int sign) {
        return null;
    }

    /** Its way for what goes out at {@code aside}, or along it for null. */
    private Path path(@Nullable Direction aside) {
        return aside == null ? Path.of(this.getBlockState(), this.worldPosition) : Path.aside(this.getBlockState(), this.worldPosition, aside);
    }

    /**
     * Whether it lets {@code entity}, carried the way {@code sign} goes, on from the belt before it: a belt lets anything
     * on; a Sorting Tunnel holds at its entrance what it could not put out where it goes, and everything while redstone
     * stops it - so it never lets through what it was set to put aside.
     */
    protected boolean admits(Level level, Entity entity, int sign) {
        return true;
    }

    /**
     * Whether it lets {@code entity}, put out at the side of a Sorting Tunnel beside it the way {@code sign} goes, onto
     * it: a belt, and a Sorting Tunnel routing by its lists as things ride it, let anything on; a Splitter Tunnel deals
     * it as it comes, as it deals what comes along the run ({@link #admits}), and holds it at the side it comes from
     * what its way cannot take.
     */
    protected boolean admitsFromSide(Level level, Entity entity, int sign) {
        return true;
    }

    /**
     * {@code item} rides it now, the way {@code sign} goes (on the server, each tick it carries it): what came onto it
     * some way but from the belt before it - off a side outlet, set down from above, dropped or thrown - is seen. A belt
     * makes nothing of it; a Splitter Tunnel deals one it never dealt (the self-check of 2026-11-28: it dealt only what
     * came in along its run, and all else went straight on whatever its shares).
     */
    protected void ridesOn(ServerLevel level, ItemEntity item, int sign) {}

    /**
     * Whether what passes its middle is handed down into the hopper, intake or sorter under it (BeltIntake): a belt's is;
     * a Sorting Tunnel's floor is closed, so what it lets ride through rides on.
     */
    protected boolean handsDown() {
        return true;
    }

    /**
     * Whether a belt stands at {@code pos} whose floor is closed ({@link #handsDown} not: a Sorting or Splitter Tunnel):
     * what it carries is out of reach of what picks up from under it, as of what it hands down into (a Long Hopper
     * Intake's pick-up reached up through a tunnel's floor and took all that rode through: the self-check of 2026-11-28).
     */
    public static boolean closedFloor(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ConveyorBeltBlockEntity belt && !belt.handsDown();
    }

    /** The block things go out into the way {@code sign} goes: ahead ({@link ConveyorBeltBlock#exit}), or its rear. */
    private BlockPos out(int sign) {
        BlockState state = this.getBlockState();
        return sign > 0 ? ConveyorBeltBlock.exit(state, this.worldPosition) : ConveyorBeltBlock.rear(state, this.worldPosition);
    }

    /** {@link #out}, or the block beside it at {@code aside}. */
    private BlockPos out(int sign, @Nullable Direction aside) {
        return aside == null ? this.out(sign) : this.worldPosition.relative(aside);
    }

    /** The side of the block {@link #out} that faces it. */
    private Direction outFace(int sign) {
        BlockState state = this.getBlockState();
        return sign > 0 ? state.getValue(ConveyorBeltBlock.FACING).getOpposite() : ConveyorBeltBlock.entrySide(state).getOpposite();
    }

    private Direction outFace(int sign, @Nullable Direction aside) {
        return aside == null ? this.outFace(sign) : aside.getOpposite();
    }

    /** Whether things go on to another belt the way {@code sign} goes (the run goes on there), or what is there is not loaded. */
    private boolean carriesOn(Level level, int sign) {
        return this.carriesOn(level, sign, null);
    }

    private boolean carriesOn(Level level, int sign, @Nullable Direction aside) {
        return !level.isLoaded(this.out(sign, aside)) || this.onward(level, sign, aside) != null;
    }

    /**
     * What this belt's end is to {@code entity}, the way {@code sign} goes, where no belt carries on from it: a wall where
     * a belt is in the way there; a stop for items where something there takes them - a chest, a machine, a hopper - so
     * what is not taken waits on the belt to be handed in, not pushed off its end; else open. On the client asked of the
     * block there as it stands, on the server of what it hands into, kept as found.
     */
    private End end(Level level, int sign, Entity entity) {
        return this.end(level, sign, entity, null);
    }

    /**
     * {@link #end}, or at its side {@code aside} (a Sorting Tunnel's outlet), where a belt there that what it puts out is
     * not set onto - a slope, or one running into it - is a wall.
     */
    private End end(Level level, int sign, Entity entity, @Nullable Direction aside) {
        BlockState state = this.getBlockState();
        BlockPos out = this.out(sign, aside);
        if (!level.isLoaded(out)) {
            return End.OPEN;
        }
        BlockPos inTheWay = aside != null ? (level.getBlockState(out).getBlock() instanceof ConveyorBeltBlock ? out : null)
                : sign > 0 ? ConveyorBeltBlock.ahead(level, state, this.worldPosition) : ConveyorBeltBlock.behind(level, state, this.worldPosition);
        if (inTheWay != null) {
            return End.WALL;
        }
        if (entity instanceof ItemEntity && railUnder(level, out) != null) {
            // what would go off the end onto a rail, there or below: nothing does (Nookworks' rule since its f1227370 and
            // 1b18f07a); things wait at the very end for a cart, handed into it as a hopper fills one (the user, 2026-11-26:
            // 「NWに確認して、揃えて対応して」)
            return End.ITEMS;
        }
        if (entity instanceof ItemEntity) {
            boolean takes = level instanceof ServerLevel server ? this.target(server, sign, aside) != null
                    : level.getCapability(Capabilities.Item.BLOCK, out, this.outFace(sign, aside)) != null
                            || dev.nooktech.machine.CartContainers.holderAt(level, out, this.outFace(sign, aside)) != null;
            if (takes) {
                return End.ITEMS;
            }
        }
        // a block standing above the belt's top there: things stop against it, on the belt (set past its face, they
        // were pushed back out of it every tick and never lay still to gather into stacks)
        return blocks(level, out) ? End.WALL : End.OPEN;
    }

    /** Whether what stands at {@code out} stands above a belt's top, where what it carries would meet it. */
    static boolean blocks(Level level, BlockPos out) {
        VoxelShape there = level.getBlockState(out).getCollisionShape(level, out);
        return !there.isEmpty() && there.max(Direction.Axis.Y) > ConveyorBeltBlock.HEIGHT / 16.0 + 0.01;
    }

    /**
     * Whether {@code entity} stops at this belt's end the way {@code sign} goes, its leading edge there: held for a Loading
     * Arm picking from it (carried forward, a flat belt's), or at the run's end where that is a wall or takes items.
     */
    private boolean stops(Level level, int sign, Entity entity, boolean flat, @Nullable Direction aside) {
        if (aside == null && sign > 0 && flat && entity instanceof ItemEntity && this.armHolds(level, entity)) {
            return true;
        }
        if (aside == null) {
            // held at a Sorting Tunnel's entrance: what it could not put out where it goes, or anything while it is stopped
            BlockPos onward = this.onward(level, sign);
            if (onward != null && loaded(level, onward) instanceof ConveyorBeltBlockEntity next && !next.admits(level, entity, sign)) {
                return true;
            }
        } else {
            // put out at its side onto a Splitter Tunnel there, which deals it as it comes and may hold it here
            BlockPos onward = this.onward(level, sign, aside);
            if (onward != null && loaded(level, onward) instanceof ConveyorBeltBlockEntity next && !next.admitsFromSide(level, entity, sign)) {
                return true;
            }
        }
        return !this.carriesOn(level, sign, aside) && this.end(level, sign, entity, aside) != End.OPEN;
    }

    /** Whether a Loading Arm on the machine standing on the next belt picks {@code entity} from this one, holding it at its end. */
    private boolean armHolds(Level level, Entity entity) {
        BlockState state = this.getBlockState();
        if (state.getValue(ConveyorBeltBlock.SLOPE) != Slope.FLAT) {
            return false;
        }
        LoadingArmBlockEntity arm = armAhead(level, this.worldPosition, state.getValue(ConveyorBeltBlock.FACING));
        return arm != null && arm.holds(level, entity);
    }

    /**
     * At its run's end, hands the items in its last quarter - the way the run goes - into what is there, each stack as much
     * as that takes; returns whether any went in.
     */
    private boolean handIn(ServerLevel level, List<Entity> on) {
        int sign = this.speed < 0 ? -1 : 1;
        if (on.isEmpty()) {
            return false;
        }
        // along it, worked out once: whether its run's end takes items
        Boolean endTakes = null;
        double mx = this.worldPosition.getX() + 0.5;
        double mz = this.worldPosition.getZ() + 0.5;
        boolean went = false;
        boolean endWent = false;
        for (Entity entity : on) {
            if (!(entity instanceof ItemEntity item) || !item.isAlive()) {
                continue;
            }
            // what a Sorting Tunnel puts out at a side goes into what stands there
            Direction aside = this.aside(entity, sign);
            if (aside == null) {
                if (endTakes == null) {
                    endTakes = !this.carriesOn(level, sign) && this.target(level, sign) != null;
                }
                if (!endTakes) {
                    continue;
                }
            } else if (this.carriesOn(level, sign, aside)) {
                continue;
            }
            ResourceHandler<ItemResource> target = this.target(level, sign, aside);
            Direction way = this.outFace(sign, aside).getOpposite();
            if (target == null || (item.getX() - mx) * way.getStepX() + (item.getZ() - mz) * way.getStepZ() < 0.5 - END
                    || !this.mayHandInto(level, sign, aside)) {
                continue; // refused by a claim, it waits at the end as before a full chest
            }
            ItemStack stack = item.getItem();
            ItemStack left = ItemUtil.insertItemReturnRemaining(target, stack.copy(), false, null);
            if (left.getCount() == stack.getCount()) {
                continue;
            }
            went = true;
            endWent |= aside == null;
            if (left.isEmpty()) {
                item.discard();
            } else {
                item.setItem(left);
            }
        }
        if (endWent) { // into what stands at its run's end: the quest book's, for those near
            dev.nooktech.advancement.TecTriggers.didNear(level, this.worldPosition, dev.nooktech.advancement.TecTriggers.BELT_DELIVERED);
        }
        return went;
    }

    /** Its top as a block over it sees it ({@link BeltDrop}), from above only; nothing from any other side (Nookworks' sorters draw from below through it: none). */
    public static @Nullable ResourceHandler<ItemResource> topHandler(ConveyorBeltBlockEntity belt, @Nullable Direction side) {
        return side == Direction.UP ? new BeltDrop(belt) : null;
    }

    /**
     * The Loading Arm picking from it: on the machine standing on the next belt, reaching back to it - on top of it, or
     * on a machine two blocks high (Nookworks' Recycler) on its upper half's intake, a block higher, as the arm finds its
     * belt (LoadingArmBlockEntity#body). Looked for only over the lower block, the belt held nothing for an arm on a
     * Recycler, and the second of two things sent in a row rode under it while the arm swung (the self-check of
     * 2026-11-28).
     */
    static @Nullable LoadingArmBlockEntity armAhead(Level level, BlockPos pos, Direction facing) {
        BlockPos at = pos.relative(facing).above(2);
        if (level.getBlockState(at).getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(null) == DoubleBlockHalf.UPPER) {
            at = at.above();
        }
        return level.getBlockEntity(at) instanceof LoadingArmBlockEntity arm && LoadingArmBlockEntity.beltFacing(level, at) == facing ? arm : null;
    }

    /** Something was set on it from above ({@link BeltDrop}): its run wants turning to carry it on. */
    void droppedOn(long now) {
        this.loadedAt = now;
        this.jammed = false;
    }

    /**
     * The items lying where what is set on the belt at {@code pos} piles up: on the last belt of the way it is carried -
     * from belt to belt as what rides them goes, the way its run goes now, {@link #longestRun} at most, through loaded chunks
     * only - and, where nothing at that belt's end takes items, in the room past it that they go off into (the block there
     * and the one under it); on every belt of the way if it comes round in a ring. Things lying on a belt do not stop one
     * another, so what a run's end does not take piles up there, not back along the run to the belt it was set on: a Long
     * Hopper outlet setting things down onto a belt counts this, or it set down all its line carried, to lie at the run's
     * end until it was gone. Empty where {@code pos} holds no belt.
     */
    public static List<ItemEntity> endPile(ServerLevel level, BlockPos pos) {
        return pile(level, pos, false);
    }

    /**
     * What lies on the way what is set on the belt at {@code pos} goes, and where it piles up ({@link #endPile}): what lies
     * on that belt itself, and on the way only what lies still - backed up, or held for a Loading Arm. What is set on a belt
     * from above counts it ({@link BeltDrop}): what waits under a furnace over the run lies before its end, so counting the
     * end only let a hopper over the run empty itself onto it; and counting all that rode the way, moving or not, let a
     * geared Crusher over a long run hand down sixteen at a time and say its output was blocked while its gravel streamed
     * away into a chest at the run's end (the user, 2026-10-31).
     */
    static List<ItemEntity> wayPile(ServerLevel level, BlockPos pos) {
        return pile(level, pos, true);
    }

    private static List<ItemEntity> pile(ServerLevel level, BlockPos pos, boolean whole) {
        ConveyorBeltBlockEntity belt = loaded(level, pos);
        if (belt == null) {
            return List.of();
        }
        int sign = belt.speed < 0 ? -1 : 1;
        Set<BlockPos> seen = new HashSet<>();
        List<ConveyorBeltBlockEntity> way = new ArrayList<>();
        int longest = longestRun();
        while (true) {
            seen.add(belt.worldPosition);
            way.add(belt);
            BlockPos next = level.isLoaded(belt.out(sign)) ? belt.onward(level, sign) : null;
            ConveyorBeltBlockEntity on = way.size() < longest && next != null ? loaded(level, next) : null;
            if (on == null) {
                break;
            }
            if (seen.contains(next)) {
                List<ItemEntity> round = new ArrayList<>(); // a ring: what is set on it goes round it, piling nowhere
                for (ConveyorBeltBlockEntity ringed : way) {
                    round.addAll(level.getEntitiesOfClass(ItemEntity.class, new AABB(ringed.worldPosition), ItemEntity::isAlive));
                }
                return round;
            }
            belt = on;
        }
        List<ItemEntity> pile = new ArrayList<>();
        for (ConveyorBeltBlockEntity on : whole ? way : List.of(belt)) {
            if (whole && on != way.getFirst() && !on.jammed) {
                continue; // carried along, piling nowhere
            }
            pile.addAll(level.getEntitiesOfClass(ItemEntity.class, new AABB(on.worldPosition), ItemEntity::isAlive));
        }
        BlockPos past = belt.out(sign);
        BlockPos inTheWay = sign > 0 ? ConveyorBeltBlock.ahead(level, belt.getBlockState(), belt.worldPosition)
                : ConveyorBeltBlock.behind(level, belt.getBlockState(), belt.worldPosition);
        if (level.isLoaded(past) && inTheWay == null && belt.target(level, sign) == null) {
            pile.addAll(level.getEntitiesOfClass(ItemEntity.class, new AABB(past.getX(), past.getY() - 1, past.getZ(), past.getX() + 1,
                    past.getY() + 1, past.getZ() + 1), ItemEntity::isAlive));
        }
        return pile;
    }

    /** What it hands into at its end ahead ({@link ConveyorBeltBlock#exit}); null with nothing there that takes items. */
    public @Nullable ResourceHandler<ItemResource> target(ServerLevel level) {
        return this.target(level, 1);
    }

    /**
     * What it hands into at its end the way {@code sign} goes - ahead, or at its rear driven backward - as that block sees
     * it from this side; null with nothing there that takes items. Kept as found, until NeoForge says it changed or the
     * block there changes ({@link #frontChanged}).
     */
    @Nullable ResourceHandler<ItemResource> target(ServerLevel level, int sign) {
        return this.target(level, sign, null);
    }

    /** {@link #target}, or what stands at its side {@code aside} (a Sorting Tunnel's outlet), as it sees it from there. */
    @Nullable ResourceHandler<ItemResource> target(ServerLevel level, int sign, @Nullable Direction aside) {
        if (this.isRemoved()) {
            return null; // its cache may be let go already: asking one let go throws
        }
        BlockPos out = this.out(sign, aside);
        Direction face = this.outFace(sign, aside);
        BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> cache = aside != null ? this.intoAside.get(aside)
                : sign > 0 ? this.into : this.intoBack;
        if (cache == null || !cache.pos().equals(out) || cache.context() != face) {
            cache = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, out, face, () -> !this.isRemoved(), () -> {});
            if (aside != null) {
                this.intoAside.put(aside, cache);
            } else if (sign > 0) {
                this.into = cache;
            } else {
                this.intoBack = cache;
            }
        }
        ResourceHandler<ItemResource> found = cache.getCapability();
        if (found != null) {
            return found;
        }
        // a chest boat or a cart off a rail in that space, as a hopper fills one (r24 review, GM-07: only one on a rail was
        // filled, a boat's load falling onto it); or on the rail what goes off its end would land on, a chest minecart
        ResourceHandler<ItemResource> entity = dev.nooktech.machine.CartContainers.at(level, out, face);
        return entity != null ? entity : dev.nooktech.machine.CartContainers.onRailBelow(level, out);
    }

    /**
     * The rail what goes off a belt's end into {@code out} would land on, or null: Nookworks' MachineIO#railBelow on a
     * server, and the same reckoning on a client, which works out where things stop as the server does - falling straight
     * down through open cells, not through a liquid, four at most.
     */
    public static @Nullable BlockPos railUnder(Level level, BlockPos out) {
        if (level instanceof ServerLevel server) {
            return MachineIO.railBelow(server, out);
        }
        BlockPos at = out;
        for (int fall = 0; fall <= 4 && level.isLoaded(at); fall++) {
            if (MachineIO.railAt(level, at)) {
                return at;
            }
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getFluidState(at).isEmpty()) {
                return null;
            }
            at = at.below();
        }
        return null;
    }

    /**
     * Whether claims let it hand into what stands at its end the way {@code sign} goes, or at its side {@code aside}
     * (the user, 2026-11-11, on r1 T1-COD-002: as the Long Hopper keeps to them): a belt set down by a player hands
     * nothing into a block in a claim they may not break in - asked as them breaking that block (Nookworks'
     * DrawRights#couldBreak, the answer kept a while), whoever that block's owner is; into its own owner's block it hands
     * all the same. A belt set down before belts kept owners, or by no player, is asked nothing, as before. Asked only once
     * something is at the end to go in.
     * <p>
     * The belt is no DrawRights.Owned of Nookworks': were it one, Nookworks' rule would ask a Motor at its side as the
     * belt's owner taking from it (r1 subagent review: a stranger's Motor outside a claim could then turn or jam a
     * claimed line), where Kinetics asks it as the Motor's owner moving the belt.
     */
    boolean mayHandInto(ServerLevel level, int sign, @Nullable Direction aside) {
        if (this.owner == null) {
            return true;
        }
        BlockPos out = this.out(sign, aside);
        if (level.getBlockEntity(out) instanceof DrawRights.Owned owned && this.owner.equals(owned.owner())) {
            return true;
        }
        return this.drawRights.couldBreak(level, this.worldPosition, out, this.owner);
    }

    /** Who set it down (BeltOwners); null for one set down before belts kept owners, or by no player. */
    public @Nullable UUID owner() {
        return this.owner;
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    /**
     * Left where a tunnel laid over it came off ({@code tunnel}, SortingTunnelBlock#onDestroyedByPlayer): the tunnel's
     * owner kept - a belt of no owner hands into anything, a claimed chest too, and no place event gives it one (the
     * self-review of 2026-11-14) - and its run's speed and way, so it does not run forward until its run is reckoned again.
     */
    void takeOver(ConveyorBeltBlockEntity tunnel) {
        this.owner = tunnel.owner;
        if (tunnel.speed != 0 && tunnel.speed != this.speed) {
            this.speed = tunnel.speed;
            if (this.level != null) {
                if (this.level.isClientSide()) {
                    this.requestModelDataUpdate();
                }
                this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        this.setChanged();
    }

    /** A block next to it changed: what it hands into is looked up anew, as NeoForge tells only of block entities coming and going. */
    void frontChanged() {
        this.into = null;
        this.intoBack = null;
        this.intoAside.clear();
    }

    // ---- told to the client ----

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        output.putInt(SPEED_KEY, this.speed);
        return output.buildResult();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Its run's speed and way as saved: in half turns (kinetic.Spin), since a Motor's gear turns it x1.5. */
    private static final String SPEED_KEY = "speed_half_turns";
    /** As a belt of 0.2 saved it: in whole Motor turns. */
    private static final String OLD_SPEED_KEY = "speed";
    /** The fastest a Motor turns a run now (a velarium gear's x4), in half turns: an older, faster save is read as it. */
    private static final int FASTEST_SAVED = 4 * Spin.BARE;

    /**
     * Its run's speed and way saved with it, so a run driven back starts again back - its belts' drums, its moving
     * texture and what it carries the right way from its first tick, before its drive is reckoned again. Saved in half
     * turns under a key of its own: a belt of 0.2 saved whole turns as "speed", read as such (twice as many half turns),
     * so it is not taken for half as fast - nor, a gear's x16 of then, for a speed no Motor turns now.
     */
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt(SPEED_KEY, this.speed);
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.read("owner", UUIDUtil.CODEC).ifPresent(owner -> this.owner = owner); // not in what clients are told
        int speed = input.getInt(SPEED_KEY).orElseGet(() -> input.getInt(OLD_SPEED_KEY)
                .map(turns -> Integer.signum(turns) * Math.min(Math.abs(turns) * Spin.BARE, FASTEST_SAVED)).orElse(this.speed));
        if (speed != this.speed && speed != 0) {
            this.speed = speed;
            if (this.level != null && this.level.isClientSide()) {
                this.requestModelDataUpdate(); // its moving belt drawn at the new speed and way
                this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(MOTION, this.speed);
    }
}

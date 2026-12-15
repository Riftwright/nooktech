package dev.nooktech.ropeway;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.zipline.ZiplineTrolley;
import dev.nookworks.feature.Permission;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A Gondola on a ropeway: an open steel bucket hanging from a grip on the rope, carrying nine stacks of cargo, a player
 * standing in it, or both. The server alone moves it, so every player sees the same run and a rider is a passenger (no
 * fall counted while aboard).
 * <p>
 * It waits at its home station's wheel ({@link State#DOCKED}), loaded from the station's cargo slots; it goes when full,
 * {@link #LOAD_WAIT} ticks after its first load came in, {@link #RIDER_WAIT} ticks after a rider stepped in, or at once on
 * a redstone pulse at the station. It runs at {@link #SPEED} blocks a tick ({@link State#MOVING}), easing off and on at
 * the stations, swaying a little (drawn), to the far station, where it lets its rider off beside it and turns round the
 * wheel onto the other rope ({@link State#SHUNTING}); there it hands its cargo into the station, takes on what that station
 * has to send, waits {@link #DWELL} ticks (a rider may step in) and comes home on the other rope. While it runs, waits
 * away from home or hands cargo in, its line's chunks are kept loaded (Ropeways), and it never moves into one not ticking
 * yet (it would stop there, untended); it waits for power (from either station) and at a block put in its way (drawing
 * nothing), and keeps its distance from the gondola ahead. Unable to go on for {@link #STUCK} ticks - no power, a block,
 * the gondola ahead stopped, a full station to hand its cargo to - it asks for no chunks, as one held by a broken line. Run up to a far wheel another gondola waits at, it waits for
 * that one, which leaves at once (empty if need be) when it is at home.
 * <p>
 * The line broken under it (a cable or a node gone): with the break ahead and the way back whole it runs back to the
 * station it left; with its own span cut, or breaks either side, it stops where it is ({@link State#HELD}), keeping its
 * cargo and rider, until the line is whole again. A rider may step out of a gondola stopped mid-air (their fall then
 * forgiven, as the zipline's); never of a running one (sneaking does nothing). Its cargo is never lost: shift-use opens it
 * at a station or stopped; struck by a player who may break blocks there, a gondola at a station or stopped gives itself
 * and its cargo back. A gondola at a station that is broken falls with its cargo, given back where it hung.
 */
public class Gondola extends Entity {
    public static final double SPEED = 0.2;
    public static final double ACCEL = 0.01;
    /** The least gap kept to the gondola ahead on the same rope, along it. */
    public static final double SPACING = 2.5;
    public static final int CARGO = 9;
    public static final int LOAD_WAIT = 600;
    public static final int RIDER_WAIT = 60;
    public static final int DWELL = 100;
    public static final int SHUNT = 20;
    /** How often a running gondola looks along its line for a break. */
    private static final int LOOK_EVERY = 10;
    /** Ticks without power after which a running gondola counts as stopped ({@link #unpaid}). */
    static final int STALL = 40;
    /** How high a rider's feet stand over its floor point (the floor plate). */
    public static final double FLOOR = 1.0 / 16;

    public enum State {
        DOCKED, MOVING, SHUNTING, HELD
    }

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Gondola.class, EntityDataSerializers.INT);
    /**
     * Stalled for want of power ({@link #unpaid} at {@link #STALL}), so the client knows it stopped as the server does: it
     * thought one running, and a shift-use opening its cargo there went on to use the held item too (U7-3).
     */
    private static final EntityDataAccessor<Boolean> STALLED = SynchedEntityData.defineId(Gondola.class, EntityDataSerializers.BOOLEAN);

    /** The line it runs on, from the station it last left (or waits at) to the one it runs to. */
    private List<BlockPos> line = List.of();
    private @Nullable RopewayPath path;
    private @Nullable LongSet chunks;
    private double along;
    private double speed;
    /** Running back to the station it left: the line broken ahead of it. */
    private boolean returning;
    /** Handing its cargo into the station it waits at (brought from the other end); none is loaded meanwhile. */
    private boolean delivering;
    private boolean blocked;
    /**
     * The game time before which it does not try to set off again, having found no power at either end: its line's tickets
     * lapse meanwhile (the review of 2026-12-05: trying every tick, it asked for them every tick, and a gondola waiting at
     * home on two empty stations kept its whole line loaded for good). Not saved: after a load it tries once at once.
     */
    private long noPowerUntil;
    /** How long it waits, having found no power at either end, before it tries to set off again: past the tickets' GRACE. */
    private static final int NO_POWER_RETRY = 100;
    /**
     * Ticks it has run without drawing any power, neither station able to pay: from {@link #STALL} on it counts as stopped,
     * stepped out of, opened and taken down as one stopped by a broken line is (r21 review, T03-1: it hung there running,
     * its rider kept aboard and told to wait for a station). Not saved: a world loaded finds it again.
     */
    private int unpaid;
    /**
     * Ticks it has been unable to go on - no power at either end, a block in its way, the gondola ahead not moving, the
     * station it hands its cargo to full, or no setting off home from the far station: from {@link #STUCK} on it asks for
     * no chunks, as one held by a broken line does, so a line that cannot run does not keep itself loaded for good (the
     * review of 2026-12-05). Its tickets lapse, and with no player by it stops with them; while something else keeps it
     * ticking it asks again every {@link #STUCK_RETRY} ticks after, and goes on if it can. Not saved: a world loaded (a
     * player come by) has it ask and try again at once.
     */
    private int stuck;
    /** How long it is unable to go on before it asks for no chunks ({@link #stuck}): 30 seconds. */
    public static final int STUCK = 600;
    /** How long, having stopped asking, it waits before it asks and tries again, if it is ticking still: past the tickets' GRACE. */
    public static final int STUCK_RETRY = 600;
    private int timer;
    private int loadTimer = -1;
    private int riderTimer;
    private @Nullable BlockPos home;
    private @Nullable BlockPos boardedAt;
    /** Letting its rider off itself, where they may get off whatever it is doing. Not saved. */
    private boolean letting;
    private @Nullable Vec3 landing;
    /** Its rider is leaving the game: let off ({@link #loggedOut}). Not saved. */
    private boolean leaving;
    /** Its cargo: open to a player only while it waits at a station or is stopped, and they stand near it. */
    private final SimpleContainer cargo = new SimpleContainer(CARGO) {
        @Override
        public boolean stillValid(Player player) {
            return Gondola.this.mayOpen(player);
        }
    };
    /** Its cargo's save, each stack with its slot; {@link #OLD_CARGO} the bare list saved before 1.0. */
    private static final String CARGO_SLOTS = "cargo_slots";
    private static final String OLD_CARGO = "cargo";
    /** How near a player stands to keep its cargo open, squared. */
    private static final double OPEN_REACH_SQR = 8.0 * 8.0;

    public Gondola(EntityType<? extends Gondola> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** A gondola hung at the wheel of the station {@code line} starts from (its home). */
    public static Gondola docked(ServerLevel level, List<BlockPos> line) {
        Gondola gondola = new Gondola(TecEntities.GONDOLA.get(), level);
        gondola.line = List.copyOf(line);
        gondola.home = line.getFirst();
        gondola.setState(State.DOCKED);
        gondola.along = gondola.path().dockStart();
        gondola.placeOnRope();
        gondola.yRotO = gondola.getYRot();
        return gondola;
    }

    // ---------------------------------------------------------------- what it is

    public State state() {
        int id = this.entityData.get(STATE);
        return id >= 0 && id < State.values().length ? State.values()[id] : State.DOCKED;
    }

    private void setState(State state) {
        this.entityData.set(STATE, state.ordinal());
        if ((state == State.MOVING || state == State.SHUNTING) && this.level() instanceof ServerLevel level) {
            this.closeCargo(level);
        }
    }

    /** Whether {@code player} may have its cargo open: it whole, waiting at a station or stopped, and they within reach. */
    public boolean mayOpen(Player player) {
        return this.isAlive() && !this.isRemoved() && this.stopped() && player.distanceToSqr(this) <= OPEN_REACH_SQR;
    }

    /** Waiting at a station, held by a broken line, or stalled on its line for want of power ({@link #unpaid}). Either side. */
    public boolean stopped() {
        State state = this.state();
        return state == State.DOCKED || state == State.HELD || state == State.MOVING && this.entityData.get(STALLED);
    }

    /** Whether it asks for its line's chunks: not once it has been unable to go on for {@link #STUCK} ticks. */
    private boolean asking() {
        return this.stuck < STUCK;
    }

    /** A tick it could not go on ({@link #stuck}); past the rest after {@link #STUCK}, it asks and tries again. */
    private void stuckTick() {
        if (++this.stuck >= STUCK + STUCK_RETRY) {
            this.stuck = 0;
        }
    }

    /** Ticks it has been unable to go on ({@link #stuck}). For tests. */
    public int stuckForTest() {
        return this.stuck;
    }

    private void setUnpaid(int unpaid) {
        this.unpaid = unpaid;
        if (this.entityData.get(STALLED) != (unpaid >= STALL)) {
            this.entityData.set(STALLED, unpaid >= STALL);
        }
    }

    /** Closes every screen open on its cargo: it is leaving, or gone. */
    private void closeCargo(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.containerMenu instanceof ChestMenu chest && chest.getContainer() == this.cargo) {
                player.closeContainer();
            }
        }
    }

    public List<BlockPos> line() {
        return this.line;
    }

    /** How far along its way it is, and how fast it runs: for the tests. */
    public double along() {
        return this.along;
    }

    public double speed() {
        return this.speed;
    }

    public boolean returning() {
        return this.returning;
    }

    public boolean blocked() {
        return this.blocked;
    }

    public SimpleContainer cargo() {
        return this.cargo;
    }

    public @Nullable BlockPos home() {
        return this.home;
    }

    /** The station it waits at, or last left. */
    public BlockPos from() {
        return this.line.isEmpty() ? this.blockPosition() : this.line.getFirst();
    }

    /** The station it runs to. */
    public BlockPos to() {
        return this.line.isEmpty() ? this.blockPosition() : this.line.getLast();
    }

    public RopewayPath path() {
        if (this.path == null || !this.path.line().equals(this.line)) {
            this.path = new RopewayPath(this.line.size() >= 2 ? this.line : List.of(this.blockPosition(), this.blockPosition().east(4)));
            this.chunks = null;
        }
        return this.path;
    }

    private LongSet chunks() {
        if (this.chunks == null || this.path == null || !this.path.line().equals(this.line)) {
            this.path();
            this.chunks = RopewayLine.chunks(this.line);
        }
        return this.chunks;
    }

    private BlockPos owner() {
        return Ropeways.owner(this.from(), this.to());
    }

    private void placeOnRope() {
        Vec3 rope = this.path().at(this.along);
        this.setPos(rope.x, rope.y - RopewayLine.HANG, rope.z);
        this.setYRot(this.path().yaw(this.along));
    }

    /** Whether a gondola waits at (or is turning onto) the wheel of the station at {@code station}, but {@code except}. */
    public static boolean dockTaken(ServerLevel level, BlockPos station, @Nullable Gondola except) {
        AABB round = new AABB(station).inflate(4, RopewayLine.HANG + 2, 4);
        return !level.getEntitiesOfClass(Gondola.class, round, g -> g != except && g.isAlive()
                && (g.state() == State.DOCKED && g.from().equals(station) || g.state() == State.SHUNTING && g.to().equals(station))).isEmpty();
    }

    // ---------------------------------------------------------------- ticking

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        this.keepAboard();
        if (this.line.size() < 2) {
            this.fallOff(level);
            return;
        }
        Entity rider = this.getFirstPassenger();
        if (rider != null) {
            this.riderTimer++;
        } else {
            this.riderTimer = 0;
            this.boardedAt = null;
        }
        switch (this.state()) {
            case DOCKED -> this.tickDocked(level, rider);
            case MOVING -> this.tickMoving(level, rider);
            case SHUNTING -> this.tickShunting(level);
            case HELD -> this.tickHeld(level);
        }
    }

    /** Whether its rider's wish to step off was put by while it ran ({@link #keepAboard}). Not saved. */
    private boolean keptAboard;

    /**
     * A rider holding sneak while it runs is kept aboard: the wish itself is taken from them, before the game acts on it -
     * it ticks its rider next. Refused as they stepped off instead, the game neither ticked nor moved them for as long as
     * the key was down: the gondola went on and left them behind on the server, to be set down where they had pressed it,
     * and a teleport could not take them off (the review of 2026-12-14). Once it stands where they may leave, the key still
     * down, they step off there.
     */
    private void keepAboard() {
        if (!(this.getFirstPassenger() instanceof ServerPlayer player)) {
            this.keptAboard = false;
            return;
        }
        if (!this.mayLeave()) {
            if (player.isShiftKeyDown()) {
                player.setShiftKeyDown(false);
                this.keptAboard = true;
                player.sendOverlayMessage(Component.translatable("message.nooktech.gondola.wait"));
            }
        } else if (this.keptAboard) {
            this.keptAboard = false;
            if (player.getLastClientInput().shift()) {
                player.setShiftKeyDown(true);
            }
        }
    }

    private @Nullable RopewayStationBlockEntity stationAt(ServerLevel level, BlockPos pos) {
        return RopewayLine.node(level, pos, false) instanceof RopewayStationBlockEntity station ? station : null;
    }

    /** At a station's wheel: delivering, loading, and going when it is time. */
    private void tickDocked(ServerLevel level, @Nullable Entity rider) {
        this.speed = 0;
        double dock = this.path().dockStart();
        if (Math.abs(this.along - dock) > 1.0E-6) {
            // one saved waiting where an older version docked it: moved to its place clear of the station
            this.along = dock;
            this.placeOnRope();
        }
        BlockPos at = this.from();
        if (!RopewayLine.isLoaded(level, at)) {
            return;
        }
        RopewayStationBlockEntity station = this.stationAt(level, at);
        if (station == null) {
            this.fallOff(level);
            return;
        }
        boolean atHome = at.equals(this.home);
        if ((this.delivering || !atHome && station.line() != null) && this.asking()) {
            // away from home (it goes back by itself) or handing its cargo in: its line kept loaded meanwhile, or it would
            // stop with the chunks round an unattended far station - unless it has been unable to go on a while (stuck)
            Ropeways.keep(level, this.owner(), this.chunks());
        }
        this.timer++;
        if (this.delivering) {
            if (this.deliver(station)) {
                this.stuck = 0;
            } else {
                this.stuckTick(); // the station full: nothing handed in
            }
        } else if (!this.full() && station.sends() && station.loadInto(this.cargo) && this.loadTimer < 0) {
            this.loadTimer = 0; // only while its station sends: its redstone setting holds cargo back (r21 review, T03-3)
        }
        if (this.loadTimer >= 0) {
            this.loadTimer++;
        }
        station.sawDocked(level.getGameTime(), !this.cargo.isEmpty() || this.delivering);
        boolean go;
        boolean makingRoom = false;
        boolean pulsed = false;
        if (this.delivering) {
            station.dropPulse(); // what it brought is handed in first: a pulse meanwhile does not send it back with it
            go = false;
        } else if (station.pulsed()) {
            go = true;
            pulsed = true;
        } else if (rider != null) {
            go = this.riderTimer >= RIDER_WAIT;
        } else if (atHome && waitedFor(level, at, this)) {
            go = true; // another gondola waits for this wheel: this one makes room, empty or not
            makingRoom = true;
        } else if (!atHome) {
            go = this.timer >= DWELL && (!station.hasCargo() || this.full() || this.timer >= DWELL + LOAD_WAIT);
        } else {
            go = station.sends() && !this.cargo.isEmpty() && (this.full() || this.loadTimer >= LOAD_WAIT);
        }
        if (go) {
            if (!pulsed && !station.sends()) {
                // its station holds cargo back - a rider going, a gondola making room or going home from here: what it
                // loaded goes back in, as far as it fits. A pulse sends what is in it whatever the setting: in the
                // default setting the pulse's own rising edge holds it, and "send it with a pulse" would never work
                station.takeBack(this.cargo);
            }
            if (this.depart(level, station)) {
                station.dropPulse(); // a pulse is spent by a departure, and only by one
                if (makingRoom) {
                    this.home = this.to(); // and it rests at the other end, so the two do not swap places for ever
                }
            } else if (!atHome) {
                this.stuckTick(); // away from home, and it cannot set off back
            }
        }
    }

    /** Whether a gondola other than {@code except} has run up to the wheel of the station at {@code station} and waits for it. */
    static boolean waitedFor(ServerLevel level, BlockPos station, @Nullable Gondola except) {
        AABB round = new AABB(station).inflate(6, RopewayLine.HANG + 3, 6);
        return !level.getEntitiesOfClass(Gondola.class, round, g -> g != except && g.isAlive() && g.queued() && g.waitingFor().equals(station)).isEmpty();
    }

    /**
     * Whether it has run up to a station's wheel, where it waits until that is free: the far one's, or - run back from a
     * break - its own (the review of 2026-12-05: one run back docked on top of a gondola hung there since it left).
     */
    public boolean queued() {
        return this.state() == State.MOVING && this.line.size() >= 2
                && Math.abs((this.returning ? this.path().dockStart() : this.path().dockEnd()) - this.along) < 1.0E-6;
    }

    /** The station whose wheel it runs up to: the far one, or its own when it runs back. */
    private BlockPos waitingFor() {
        return this.returning ? this.from() : this.to();
    }

    /**
     * Hands what it brought into the station, a stack a tick: done when it is empty - the load set down, the quest book's
     * for the owner of the station that sent it (and a Cargo Bale's, with one among it). Whether it got on: handed some
     * in, or done; not with the station full.
     */
    private boolean deliver(RopewayStationBlockEntity station) {
        for (int slot = 0; slot < CARGO; slot++) {
            ItemStack held = this.cargo.getItem(slot);
            if (!held.isEmpty()) {
                this.baleAboard |= held.getItem() instanceof dev.nooktech.packing.BaleItem;
                ItemStack left = station.receive(held);
                this.cargo.setItem(slot, left);
                return left.getCount() != held.getCount() || !ItemStack.isSameItemSameComponents(left, held);
            }
        }
        this.delivering = false;
        this.loadTimer = -1;
        if (this.level() instanceof ServerLevel level && this.stationAt(level, this.to()) instanceof RopewayStationBlockEntity sender) {
            dev.nooktech.advancement.TecTriggers.didOwner(level, sender.owner(), dev.nooktech.advancement.TecTriggers.ROPEWAY_CARGO);
            if (this.baleAboard) {
                dev.nooktech.advancement.TecTriggers.didOwner(level, sender.owner(), dev.nooktech.advancement.TecTriggers.BALE_DELIVERED);
            }
        }
        this.baleAboard = false;
        return true;
    }

    /** Whether what it hands in now has had a Cargo Bale among it. Not saved: a reload part way through forgets it. */
    private boolean baleAboard;

    private boolean full() {
        for (int slot = 0; slot < CARGO; slot++) {
            ItemStack held = this.cargo.getItem(slot);
            if (held.isEmpty() || held.getCount() < held.getMaxStackSize() || dev.nooktech.packing.Bales.room(held) > 0) {
                return false; // a Cargo Bale is full at its eight stacks
            }
        }
        return true;
    }

    /**
     * Sets off from the station: its line read again (the station's, which may have changed), the line's chunks asked for
     * and waited on, the whole line looked along (a break found there tells the station its line is gone, and it stays),
     * and the gondola ahead given its distance. Whether it set off.
     */
    private boolean depart(ServerLevel level, RopewayStationBlockEntity station) {
        List<BlockPos> stationLine = station.line();
        if (stationLine == null) {
            return false;
        }
        if (!stationLine.equals(this.line)) {
            this.line = List.copyOf(stationLine);
        }
        if (level.getGameTime() < this.noPowerUntil) {
            station.sawNoPower(level.getGameTime()); // none at either end when last looked: its readout says so meanwhile
            return false;
        }
        Ropeways.keep(level, this.owner(), this.chunks());
        if (!RopewayLine.allLoaded(level, this.line, this.chunks())) {
            return false; // its chunks a tick or two after their tickets
        }
        if (RopewayLine.broken(level, this.line, true) >= 0) {
            station.setLine(null);
            return false;
        }
        if (this.ahead(level, this.path().dockStart()) != null) {
            return false;
        }
        RopewayStationBlockEntity far = this.stationAt(level, station.getBlockPos().equals(this.from()) ? this.to() : this.from());
        if (!station.canDraw(RopewayStationBlockEntity.FE_PER_TICK) && (far == null || !far.canDraw(RopewayStationBlockEntity.FE_PER_TICK))) {
            station.sawNoPower(level.getGameTime()); // no power at either end: it does not set off to hang at the dock running
            this.noPowerUntil = level.getGameTime() + NO_POWER_RETRY;
            return false;
        }
        this.setState(State.MOVING);
        this.setUnpaid(0);
        this.stuck = 0;
        this.along = this.path().dockStart();
        this.speed = 0;
        this.returning = false;
        this.timer = 0;
        this.loadTimer = -1;
        if (this.getFirstPassenger() != null) {
            this.boardedAt = this.from();
        }
        level.playSound(null, this.getX(), this.getY() + 1, this.getZ(), TecSounds.GONDOLA_RATTLE.get(), SoundSource.NEUTRAL, 0.8F, 0.8F);
        return true;
    }

    /** The gondola running ahead of one {@code along} this one's way, on the same rope, within {@link #SPACING}; null if none. */
    private @Nullable Gondola ahead(ServerLevel level, double along) {
        Vec3 here = this.path().at(along);
        AABB round = new AABB(here, here).inflate(SPACING + 1, RopewayLine.HANG + 3, SPACING + 1);
        for (Gondola other : level.getEntitiesOfClass(Gondola.class, round, g -> g != this && g.isAlive() && g.state() == State.MOVING)) {
            if (other.from().equals(this.from()) && other.to().equals(this.to()) && !other.returning && other.along > along - 1.0E-6
                    && other.along - along < SPACING) {
                return other;
            }
        }
        return null;
    }

    private void tickMoving(ServerLevel level, @Nullable Entity rider) {
        RopewayPath path = this.path();
        if ((!this.queued() || !dockTaken(level, this.waitingFor(), this)) && this.asking()) {
            // waiting for the far wheel it asks for nothing: the gondola there keeps the line, or leaves it at once; nor
            // once it has been unable to go on a while (stuck)
            Ropeways.keep(level, this.owner(), this.chunks());
        }
        long now = level.getGameTime();
        if ((now + this.getId()) % LOOK_EVERY == 0 && this.lookForBreak(level)) {
            return;
        }
        double target = this.returning ? path.dockStart() : path.dockEnd();
        double left = Math.abs(target - this.along);
        if (left < 1.0E-6) {
            this.arrive(level, rider);
            return;
        }
        if (!this.returning && this.ahead(level, this.along) != null) {
            this.speed = 0;
            this.stuckTick(); // the gondola ahead not moving: this one no more than it
            return;
        }
        RopewayStationBlockEntity first = this.stationAt(level, this.from());
        RopewayStationBlockEntity last = this.stationAt(level, this.to());
        // its way looked at before it draws: a gondola that cannot move takes no power
        double step = Math.min(Math.min(this.speed + ACCEL, SPEED), Math.sqrt(2 * ACCEL * left) + 0.02);
        double next = this.returning ? Math.max(target, this.along - step) : Math.min(target, this.along + step);
        Vec3 rope = path.at(next);
        if (!level.isPositionEntityTicking(BlockPos.containing(rope.x, rope.y - RopewayLine.HANG, rope.z))) {
            // the next chunk loaded but not ticking yet (its tickets only just asked for): it waits on this side, asking on.
            // Stepped in, it would stop there with nothing ticking it, ask no more, and its tickets lapse - stranded for good
            this.speed = 0;
            this.stuckTick();
            return;
        }
        BlockPos inTheWay = RopewayLine.blocking(level, RopewayLine.gondolaBox(rope), this.line);
        if (inTheWay != null) {
            if (!this.blocked) {
                this.blocked = true;
                level.playSound(null, this.getX(), this.getY() + 1, this.getZ(), TecSounds.GONDOLA_RATTLE.get(), SoundSource.NEUTRAL, 1.0F, 0.6F);
            }
            this.speed = 0;
            this.stuckTick();
            return;
        }
        this.blocked = false;
        boolean paid = first != null && first.draw(RopewayStationBlockEntity.FE_PER_TICK)
                || last != null && last.draw(RopewayStationBlockEntity.FE_PER_TICK);
        if (!paid) {
            this.speed = 0;
            this.setUnpaid(Math.min(this.unpaid + 1, STALL));
            if (first != null) {
                first.sawNoPower(now);
            }
            if (last != null) {
                last.sawNoPower(now);
            }
            this.stuckTick();
            return;
        }
        this.speed = step;
        this.setUnpaid(0);
        this.stuck = 0;
        int spanBefore = path.spanAt(this.along);
        this.along = next;
        int spanAfter = path.spanAt(this.along);
        if (spanAfter != spanBefore) {
            BlockPos tower = this.line.get(Math.max(spanBefore, spanAfter));
            level.playSound(null, tower, TecSounds.ROPEWAY_TOWER_CLATTER.get(), SoundSource.BLOCKS, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
        this.placeOnRope();
        if (this.returning) {
            this.setYRot(this.getYRot() + 180.0F);
        }
        if (first != null) {
            first.sawRunning(now);
        }
        if (last != null) {
            last.sawRunning(now);
        }
        // running, its hanger's pin and shackle rattle now and then - it creaked so, and the creak is for one boarding (the
        // user, 2026-11-06, D13-10; a wooden creak, they had said, many find unpleasant); the rattle the user chose by ear
        // (2026-11-10), as it plays here
        if (level.getRandom().nextInt(160) == 0) {
            level.playSound(null, this.getX(), this.getY() + 1, this.getZ(), TecSounds.GONDOLA_RATTLE.get(), SoundSource.NEUTRAL, 0.6F,
                    0.9F + level.getRandom().nextFloat() * 0.2F);
        }
    }

    /**
     * Looks along the loaded part of its line for a break: on its own span, it stops ({@link State#HELD}); ahead of it with
     * the way back whole, it runs back; behind it, it goes on. Whether it stopped.
     */
    private boolean lookForBreak(ServerLevel level) {
        if (RopewayLine.broken(level, this.line, false) < 0) {
            return false;
        }
        // each span looked at by itself (the review of 2026-12-05: only the first break was, and a tower struck down behind
        // a gondola on the span after it broke the span behind first - it ran on, through the air, to the far station)
        int span = this.path().spanAt(this.along);
        if (RopewayLine.spanBroken(level, this.line, span)) {
            this.hold(level);
            return true;
        }
        boolean ahead = false;
        boolean behind = false;
        for (int other = 0; other + 1 < this.line.size(); other++) {
            if (other != span && RopewayLine.spanBroken(level, this.line, other)) {
                if (this.returning ? other < span : other > span) {
                    ahead = true;
                } else {
                    behind = true;
                }
            }
        }
        if (ahead && (behind || this.returning)) {
            this.hold(level); // no whole way to either end, or broken on its way back
            return true;
        }
        if (ahead) {
            this.returning = true;
        }
        return false;
    }

    private void hold(ServerLevel level) {
        this.setState(State.HELD);
        this.speed = 0;
        Entity rider = this.getFirstPassenger();
        if (rider instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("message.nooktech.gondola.held"));
        }
    }

    /**
     * Stopped by a broken line: going again once the line it is on reads whole (looked at now and then). It asks for no
     * chunks meanwhile - a line left cut would otherwise stay loaded for good - so it notices the mending while it is in
     * loaded chunks: a player mending the span it hangs on stands within a span (64 blocks) of it, and a break mended
     * elsewhere sets it going when a player next comes by. Going again, it asks for its whole line at once.
     */
    private void tickHeld(ServerLevel level) {
        this.speed = 0;
        if ((level.getGameTime() + this.getId()) % 20 == 0 && RopewayLine.broken(level, this.line, false) < 0) {
            boolean anyLoaded = false;
            for (BlockPos node : this.line) {
                anyLoaded |= RopewayLine.isLoaded(level, node);
            }
            if (anyLoaded) {
                this.setState(State.MOVING);
            }
        }
    }

    /**
     * At the end of its way: back at the station it left (it ran back from a break), waiting there with its cargo; or at
     * the far station, its rider let off beside it and the gondola turning onto the other rope - once the wheel there is
     * free.
     */
    private void arrive(ServerLevel level, @Nullable Entity rider) {
        this.speed = 0;
        if (this.returning) {
            if (dockTaken(level, this.from(), this)) {
                this.letRiderOff(level, this.from());
                return; // another hung at its wheel since it left: it waits for that one to go
            }
            this.returning = false;
            this.setState(State.DOCKED);
            this.timer = 0;
            this.placeOnRope();
            this.letRiderOff(level, this.from());
            return;
        }
        if (rider != null) {
            this.letRiderOff(level, this.to());
        }
        if (dockTaken(level, this.to(), this)) {
            return;
        }
        this.setState(State.SHUNTING);
        this.timer = 0;
    }

    /** Lets its rider off beside the station at {@code station}; a player brought there from the other one has ridden it. */
    private void letRiderOff(ServerLevel level, BlockPos station) {
        Entity rider = this.getFirstPassenger();
        if (!(rider instanceof LivingEntity living)) {
            return;
        }
        Vec3 spot = landing(level, living, station, this.position());
        if (spot == null) {
            return; // nowhere to stand: they stay aboard, and may step out themselves (it waits at a station)
        }
        if (rider instanceof Player player && this.boardedAt != null && !this.boardedAt.equals(station)) {
            TecTriggers.did(player, TecTriggers.ROPEWAY_RIDDEN);
        }
        this.landing = spot;
        this.letting = true;
        this.ejectPassengers();
        this.letting = false;
        this.boardedAt = null;
    }

    /**
     * Where a rider let off at {@code station} may stand: on the ground round its foot, the side toward {@code near} first;
     * at a station raised on piers with nowhere to stand beside it (no deck built there), round the piers' foot. Public
     * for tests.
     */
    public static @Nullable Vec3 landing(ServerLevel level, LivingEntity rider, BlockPos station, Vec3 near) {
        Vec3 spot = landingRound(level, rider, station, near);
        BlockPos ground = RopewayPierBlock.footOfStack(level, station);
        return spot != null || ground.equals(station) ? spot : landingRound(level, rider, ground, near);
    }

    private static @Nullable Vec3 landingRound(ServerLevel level, LivingEntity rider, BlockPos station, Vec3 near) {
        List<BlockPos> beside = new ArrayList<>();
        for (int dy : new int[] {0, -1, 1}) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) {
                        beside.add(station.offset(dx, dy, dz));
                    }
                }
            }
        }
        beside.sort(Comparator.comparingDouble(cell -> Math.abs(cell.getY() - station.getY()) * 4
                + near.distanceToSqr(cell.getX() + 0.5, near.y, cell.getZ() + 0.5)));
        for (BlockPos cell : beside) {
            Vec3 spot = level.isLoaded(cell) ? DismountHelper.findSafeDismountLocation(rider.getType(), level, cell, true) : null;
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    /** Turning round the far station's wheel onto the other rope; then waiting there, delivering what it brought. */
    private void tickShunting(ServerLevel level) {
        Ropeways.keep(level, this.owner(), this.chunks());
        RopewayPath in = this.path();
        List<BlockPos> back = new ArrayList<>(this.line);
        java.util.Collections.reverse(back);
        RopewayPath out = new RopewayPath(back);
        Vec3 from = in.at(in.dockEnd());
        Vec3 to = out.at(out.dockStart());
        double t = Math.min(1.0, (this.timer + 1) / (double) SHUNT);
        double eased = t * t * (3 - 2 * t);
        Vec3 rope = from.lerp(to, eased);
        if (!level.isPositionEntityTicking(BlockPos.containing(rope.x, rope.y - RopewayLine.HANG, rope.z))) {
            return; // the wheel's other side in a chunk not ticking yet: it waits, as it does running (tickMoving)
        }
        this.timer++;
        this.setPos(rope.x, rope.y - RopewayLine.HANG, rope.z);
        if (this.timer >= SHUNT) {
            this.line = List.copyOf(back);
            this.along = this.path().dockStart();
            this.setState(State.DOCKED);
            this.placeOnRope();
            this.delivering = !this.cargo.isEmpty();
            this.timer = 0;
            this.loadTimer = -1;
            if (this.home == null || !this.line.contains(this.home)) {
                this.home = this.line.getLast();
            }
        }
    }

    /**
     * Taken down or fallen: heard and seen go, a metal lid's knock and a puff of iron where it hung - it vanished in silence,
     * the biggest moving thing of the add-on (r21 review, D13-9).
     */
    private void takenDown(ServerLevel level) {
        level.playSound(null, this.getX(), this.getY() + 1, this.getZ(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.NEUTRAL, 0.8F, 0.8F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), this.getX(), this.getY() + 1,
                this.getZ(), 16, 0.4, 0.4, 0.4, 0.05);
    }

    /** Its station gone from under it: it falls, given back with its cargo where it hung; its rider let off where they stand. */
    private void fallOff(ServerLevel level) {
        this.letting = true;
        this.ejectPassengers();
        this.letting = false;
        this.spawnAtLocation(level, new ItemStack(TecItems.GONDOLA.get()));
        Containers.dropContents(level, this, this.cargo);
        this.takenDown(level);
        this.discard();
    }

    // ---------------------------------------------------------------- riders and players

    /**
     * Whether its rider may step out now: at a station, stopped by a broken line, a block in its way or a want of power -
     * or let off by the gondola itself, or leaving the game ({@link #loggedOut}).
     */
    public boolean mayLeave() {
        return this.letting || this.leaving || this.stopped() || this.blocked;
    }

    /**
     * Its rider leaving the game: let off where they are - beside the station at a dock, else where it hangs, the fall
     * from there forgiven when they come back - before they are saved, so the gondola stays on its line with its cargo.
     * Saved with them, the game took it along, a shared line's cargo with it (the user, 2026-11-06, D12-5).
     */
    public void loggedOut(ServerPlayer rider) {
        if (this.state() != State.DOCKED) {
            rider.setOnGround(false);
            rider.resetFallDistance();
        }
        this.leaving = true;
        try {
            rider.stopRiding();
        } finally {
            this.leaving = false;
        }
    }

    /** A rider stepping out where it hangs, mid-air: the fall from there forgiven (the zipline's guard). */
    void steppedOut(Entity rider) {
        if (!this.letting && this.state() != State.DOCKED) {
            ZiplineTrolley.guard(rider);
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty() && passenger instanceof Player && this.state() == State.DOCKED;
    }

    /** A rider stands in it, on its floor plate. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0, passenger.getVehicleAttachmentPoint(this).y + FLOOR, 0);
    }

    /** Its rider stands, as in a lift: not sat. */
    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 spot = this.landing;
        this.landing = null;
        if (spot != null) {
            return spot;
        }
        if (this.state() == State.DOCKED && this.level() instanceof ServerLevel level) {
            Vec3 beside = landing(level, passenger, this.from(), this.position());
            if (beside != null) {
                return beside;
            }
        }
        return passenger.position();
    }

    /**
     * Used: at a station, stepped into (a player, none aboard yet); shift-used, at a station or stopped, its cargo opened
     * (by whoever may take from containers there).
     */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        State state = this.state();
        if (player.isSecondaryUseActive()) {
            if (!this.stopped()) {
                return InteractionResult.PASS;
            }
            if (this.level() instanceof ServerLevel level) {
                // docked, asked at its station, as taking it down is: it hangs out along the line, maybe over a claim's
                // edge in land anyone may take from, and its cargo is what the station loaded (U4-3)
                if (!Permission.mayTake(level, state == State.DOCKED ? this.from() : this.blockPosition(), player)) {
                    return InteractionResult.FAIL;
                }
                player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChestMenu(MenuType.GENERIC_9x1, id, inventory, this.cargo, 1),
                        this.getDisplayName()));
            }
            return InteractionResult.SUCCESS;
        }
        if (state != State.DOCKED || this.isVehicle() || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide()) {
            if (!player.startRiding(this, false, true)) {
                return InteractionResult.PASS;
            }
            this.riderTimer = 0;
            this.boardedAt = this.from();
            this.level().playSound(null, this.getX(), this.getY() + 0.5, this.getZ(), TecSounds.GONDOLA_CREAK.get(), SoundSource.NEUTRAL, 0.7F, 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Struck by a player who may break blocks where it is, a gondola at a station or stopped is taken down: itself (unless
     * they build freely) and its cargo given back. A running one is out of reach. Its rider, set down where it hung, has
     * the fall from there forgiven, as one stepping out does: let off with the gondola's own leave, the guard was skipped,
     * and another player's hit dropped them from the rope's height (r21 review, X04-2, T03-4).
     */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!(source.getEntity() instanceof Player player) || !this.stopped() || this.isRemoved()) {
            return false;
        }
        boolean docked = this.state() == State.DOCKED;
        BlockPos at = docked ? this.from() : this.blockPosition();
        if (!Permission.mayBreak(level, at, player)) {
            return false;
        }
        if (!docked) {
            for (Entity rider : this.getPassengers()) {
                ZiplineTrolley.guard(rider);
            }
        }
        this.letting = true;
        this.ejectPassengers();
        this.letting = false;
        if (!player.hasInfiniteMaterials()) {
            this.spawnAtLocation(level, new ItemStack(TecItems.GONDOLA.get()));
        }
        Containers.dropContents(level, this, this.cargo);
        this.takenDown(level);
        this.discard();
        return true;
    }

    /**
     * Destroyed any way - /kill, another mod clearing entities - its cargo drops, as a chest boat's does (r21 review,
     * X04-1: only a player's hit and its station going dropped it); what a hit dropped already is not dropped again.
     */
    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel level && reason.shouldDestroy()) {
            Containers.dropContents(level, this, this.cargo);
            this.closeCargo(level);
        }
        super.remove(reason);
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return new ItemStack(TecItems.GONDOLA.get());
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double far = 128.0 * getViewScale();
        return distance < far * far;
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    // ---------------------------------------------------------------- data

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, State.DOCKED.ordinal());
        builder.define(STALLED, false);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.line = input.read("line", BlockPos.CODEC.listOf()).map(List::copyOf).orElse(List.of());
        this.setState(State.values()[Math.clamp(input.getIntOr("state", 0), 0, State.values().length - 1)]);
        // damaged data read as a dock and a standstill: a NaN put it nowhere, its chunks with it (the review of 2026-12-05)
        double along = input.getDoubleOr("along", RopewayLine.DOCK);
        double speed = input.getDoubleOr("speed", 0);
        this.along = Double.isFinite(along) ? along : RopewayLine.DOCK;
        this.speed = Double.isFinite(speed) ? speed : 0;
        this.returning = input.getBooleanOr("returning", false);
        this.delivering = input.getBooleanOr("delivering", false);
        this.timer = input.getIntOr("timer", 0);
        this.loadTimer = input.getIntOr("load_timer", -1);
        this.riderTimer = input.getIntOr("rider_timer", 0);
        this.home = input.read("home", BlockPos.CODEC).orElse(null);
        this.boardedAt = input.read("boarded_at", BlockPos.CODEC).orElse(null);
        this.readCargo(input);
        this.path = null;
        this.chunks = null;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("line", BlockPos.CODEC.listOf(), this.line);
        output.putInt("state", this.state().ordinal());
        output.putDouble("along", this.along);
        output.putDouble("speed", this.speed);
        output.putBoolean("returning", this.returning);
        output.putBoolean("delivering", this.delivering);
        output.putInt("timer", this.timer);
        output.putInt("load_timer", this.loadTimer);
        output.putInt("rider_timer", this.riderTimer);
        if (this.home != null) {
            output.store("home", BlockPos.CODEC, this.home);
        }
        if (this.boardedAt != null) {
            output.store("boarded_at", BlockPos.CODEC, this.boardedAt);
        }
        ValueOutput.TypedOutputList<ItemStackWithSlot> slots = output.list(CARGO_SLOTS, ItemStackWithSlot.CODEC);
        for (int slot = 0; slot < this.cargo.getContainerSize(); slot++) {
            ItemStack stack = this.cargo.getItem(slot);
            if (!stack.isEmpty()) {
                slots.add(new ItemStackWithSlot(slot, stack));
            }
        }
    }

    /**
     * Its cargo as saved, each stack back in its slot. Saved before 1.0 as a bare list ({@link #OLD_CARGO}), it came back
     * with its gaps closed (found by the save fixtures, 2026-12-05); such a save is still read, in that order.
     */
    private void readCargo(ValueInput input) {
        Optional<ValueInput.TypedInputList<ItemStackWithSlot>> slots = input.list(CARGO_SLOTS, ItemStackWithSlot.CODEC);
        if (slots.isPresent()) {
            this.cargo.clearContent();
            for (ItemStackWithSlot saved : slots.get()) {
                if (saved.isValidInContainer(this.cargo.getContainerSize())) {
                    this.cargo.setItem(saved.slot(), saved.stack());
                }
            }
        } else {
            input.list(OLD_CARGO, ItemStack.CODEC).ifPresent(this.cargo::fromItemList);
        }
    }
}

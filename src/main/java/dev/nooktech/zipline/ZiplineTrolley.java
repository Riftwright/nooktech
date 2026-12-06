package dev.nooktech.zipline;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A Zipline Handle on its cable, its rider hanging from its grip: the thing a rider actually rides. It exists only for a
 * ride - hooked on by the handle (ZiplineHandleItem), gone when its rider is off - and the server alone moves it, so
 * every player sees the same ride and a rider is a passenger (not a player floating in the air, whom a server takes
 * for flying), and a rider takes no fall damage while they hang on (a passenger's fall is not counted).
 * <p>
 * It runs from {@link #from()} to {@link #to()} - downhill, or as its rider faced on a level cable - pulled along by
 * gravity, held back by the air as it goes faster, never faster than {@link #TOP_SPEED}; where the cable is level or
 * rises, its rider pulls themselves along hand over hand ({@link #HAND_OVER_HAND}). Over the last few blocks it brakes to
 * walking pace and lets its rider off beside the far anchor. Its rider lets go with the dismount key (sneak), and falls
 * from where they are, as from anything they let go of. It stops at a block in the way of its rider or of the handle
 * over them; the rider is let off there if there is ground under their feet, or hangs on until they let go. A rider who
 * leaves the game is let off where they can stand. When the cable is cut, or either anchor taken down, its rider falls.
 */
public class ZiplineTrolley extends Entity {
    /** Blocks a tick: gravity's pull along a cable for each block it drops a block along (a player's own gravity). */
    static final double GRAVITY = 0.08;
    /** The air's drag, a tick, for the speed squared; and the pulley's own, always. */
    static final double DRAG = 0.06;
    static final double ROLLING = 0.0005;
    /** Blocks a tick: the fastest a trolley runs, and the slowest - a rider pulling themselves along, hand over hand. */
    public static final double TOP_SPEED = 0.8;
    public static final double HAND_OVER_HAND = 0.08;
    /** The trolley brakes over the last {@link #BRAKE_LENGTH} blocks before it lets its rider off, to walking pace. */
    static final double WALKING = 0.216;
    static final double BRAKE_LENGTH = 3.0;
    static final double BRAKING = (TOP_SPEED * TOP_SPEED - WALKING * WALKING) / (2 * BRAKE_LENGTH);
    /** How far short of an anchor, across the ground, a ride ends: a rider clear of its post. */
    public static final double END = 1.0;
    /**
     * How high over a rider's feet the grip is: their fists, both arms straight up (a player's model, as the game scales
     * it, has its fists 1.80 blocks over its feet with its arms raised); and from the cable down to the grip, through the
     * pulley, its cheeks and the strap (the trolley's model, tools/gen_models.py). A rider's feet hang {@link #HANG}
     * under the cable: 0.54 clear of the ground the anchors stand on.
     */
    public static final double GRIP = 1.80;
    public static final double DROP = 0.6;
    public static final double HANG = DROP + GRIP;
    /**
     * Half the width of the handle between the cable and a rider's fists, which their body does not cover: the pulley's
     * cheeks, the yoke and the strap (tools/gen_models.py's zipline_trolley), a hair less, as a body is let brush a block's
     * edge ({@link #roomFor}).
     */
    static final double STRAP = 0.1;
    /** Under a rider let off where they are, the ground may be this far below their feet. */
    private static final double STEP_DOWN = 1.0;
    /**
     * A rider who left the game mid-ride, set down where nothing stood under them, takes no damage from that fall: kept
     * with the player as the ticks of falling the guard has left (ZiplineEvents#guardTick).
     */
    public static final String FALL_GUARD = "nooktech_zipline_fall_guard";
    /** How long the guard lasts once the fall is under way: ten seconds, longer than any fall from a cable. */
    public static final int FALL_GUARD_TICKS = 200;

    private static final EntityDataAccessor<BlockPos> FROM = SynchedEntityData.defineId(ZiplineTrolley.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockPos> TO = SynchedEntityData.defineId(ZiplineTrolley.class, EntityDataSerializers.BLOCK_POS);

    /** How far along the cable (from 0 at {@link #from()} to 1 at {@link #to()}), and how fast, in blocks a tick. */
    private double t;
    private double speed;
    /** Stopped by a block in the way, or at the end with nowhere to stand: told once, waiting for the rider to let go. */
    private boolean held;
    /** Where the rider about to be let off is set down; their own place when null (letting go). */
    private @Nullable Vec3 landing;

    public ZiplineTrolley(EntityType<? extends ZiplineTrolley> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    private ZiplineTrolley(Level level, ZiplineSpans.Catch ride) {
        this(TecEntities.ZIPLINE_TROLLEY.get(), level);
        this.entityData.set(FROM, ride.from());
        this.entityData.set(TO, ride.to());
        this.t = ride.t();
        Vec3 a = ZiplineAnchorBlockEntity.tie(ride.from());
        Vec3 b = ZiplineAnchorBlockEntity.tie(ride.to());
        this.setPos(ZiplineAnchorBlockEntity.at(a, b, this.t));
        float yaw = yaw(a, b);
        this.setYRot(yaw);
        this.yRotO = yaw;
    }

    /** Hooks {@code player} on the cable where it was caught: a trolley put there, the player hanging from it. */
    public static boolean hookOn(ServerLevel level, Player player, ZiplineSpans.Catch ride) {
        ZiplineTrolley trolley = new ZiplineTrolley(level, ride);
        if (!level.addFreshEntity(trolley)) {
            return false;
        }
        // forced past the game's wait after getting off something (3 seconds), so a rider may hook on again at once
        if (!player.startRiding(trolley, true, true)) {
            trolley.discard();
            return false;
        }
        level.playSound(null, trolley.getX(), trolley.getY(), trolley.getZ(), TecSounds.ZIPLINE_HOOK.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /**
     * The length, in blocks, of the quest book's long zipline: three quarters of the farthest two anchors tie (64.5 apart,
     * their feet), so a long line, not only one at the very edge of reach.
     */
    private static final double LONG_LINE = 48.0;

    /** The anchor it runs from, and the one it runs to (their feet). */
    public BlockPos from() {
        return this.entityData.get(FROM);
    }

    public BlockPos to() {
        return this.entityData.get(TO);
    }

    /** The way along the cable from {@code a} to {@code b}, as an entity's yaw. */
    public static float yaw(Vec3 a, Vec3 b) {
        return (float) (Mth.atan2(-(b.x - a.x), b.z - a.z) * Mth.RAD_TO_DEG);
    }

    /** From the cable down to a rider's feet: the grip, then their fists over their feet as tall as they are. */
    public static double hangOf(Entity rider) {
        return DROP + GRIP * (rider instanceof LivingEntity living ? living.getScale() : 1.0F);
    }

    /** Blocks a tick, a tick later: gravity along the cable where it drops {@code slope} a block, less the drag. */
    public static double nextSpeed(double speed, double slope) {
        return Math.clamp(speed + GRAVITY * slope - DRAG * speed * speed - ROLLING, HAND_OVER_HAND, TOP_SPEED);
    }

    /** The fastest a trolley may go {@code toStop} blocks short of where it lets its rider off: braking to walking pace. */
    public static double brakeCap(double toStop) {
        return Math.sqrt(WALKING * WALKING + 2 * BRAKING * Math.max(0, toStop));
    }

    /**
     * Whether a rider's body has room in {@code box}: no block in it, nor out of the world. Its feet may brush the ground
     * and its sides a block's edge (a cable over a field, by a wall); a body any further in is in the way.
     */
    public static boolean roomFor(Level level, Entity rider, AABB box) {
        AABB body = new AABB(box.minX + 0.05, box.minY + 0.1, box.minZ + 0.05, box.maxX - 0.05, box.maxY - 0.05, box.maxZ - 0.05);
        return level.noBlockCollision(rider, body) && level.getWorldBorder().isWithinBounds(body);
    }

    /**
     * Whether the handle has room under the point {@code cable} on its cable: its strap, yoke and cheeks, from a rider's
     * fists (where their body's box ends) up to just under the cable. Not over it: a cable may be strung close under a
     * block (ZiplineSpans.inTheWay looks along the cable alone), and a ride on it goes. A block set on a cable once it is
     * strung, the cable through its lower part, stops a ride here, as one at the rider's body does: the body hangs clear
     * under it, and the pulley and strap ran through it.
     */
    public static boolean handleRoom(Level level, Entity rider, Vec3 cable) {
        return level.noBlockCollision(rider, new AABB(cable.x - STRAP, cable.y - DROP - 0.05, cable.z - STRAP,
                cable.x + STRAP, cable.y - 0.02, cable.z + STRAP));
    }

    /**
     * Whether a rider's body in {@code box} passes {@code move} with no block in its way ({@link #roomFor}), looked at every
     * quarter block of it; and, given the point {@code cable} it hangs from, its handle with it ({@link #handleRoom}).
     */
    static boolean passes(Level level, Entity rider, AABB box, Vec3 move, @Nullable Vec3 cable) {
        int steps = Math.max(1, Mth.ceil(move.length() * 4));
        for (int i = 1; i <= steps; i++) {
            Vec3 step = move.scale(i / (double) steps);
            if (!roomFor(level, rider, box.move(step)) || cable != null && !handleRoom(level, rider, cable.add(step))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether the cable from {@code from} to {@code to} is still strung, read at whichever anchor is loaded (never loading
     * one): a ride far out along a long cable goes on with its start out of the loaded world.
     */
    static boolean cableHolds(Level level, BlockPos from, BlockPos to) {
        if (level.isLoaded(from)) {
            return level.getBlockEntity(from) instanceof ZiplineAnchorBlockEntity anchor && anchor.cables().contains(to);
        }
        if (level.isLoaded(to)) {
            return level.getBlockEntity(to) instanceof ZiplineAnchorBlockEntity anchor && anchor.cables().contains(from);
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Entity rider = this.getFirstPassenger();
        if (rider == null || !rider.isAlive()) {
            this.ejectPassengers();
            this.discard();
            return;
        }
        BlockPos from = this.from();
        BlockPos to = this.to();
        Vec3 a = ZiplineAnchorBlockEntity.tie(from);
        Vec3 b = ZiplineAnchorBlockEntity.tie(to);
        double length = a.distanceTo(b);
        double across = Math.hypot(b.x - a.x, b.z - a.z);
        if (from.equals(to) || across <= 2 * END || !cableHolds(level, from, to)) {
            this.letOff(null);
            return;
        }
        double stop = 1 - END / across;
        if (this.held && this.t >= stop) {
            return; // at the end with nowhere to stand: hanging on until the rider lets go
        }
        this.speed = nextSpeed(this.speed, ZiplineAnchorBlockEntity.slopeAt(a, b, this.t));
        double toStop = (stop - this.t) * length;
        this.speed = Math.min(this.speed, brakeCap(toStop));
        double next = toStop <= this.speed ? stop : Math.min(stop, this.t + this.speed / length);
        Vec3 here = ZiplineAnchorBlockEntity.at(a, b, this.t);
        Vec3 there = ZiplineAnchorBlockEntity.at(a, b, next);
        // the rider's body and the handle over it, all the way to there
        if (!passes(level, rider, rider.getBoundingBox(), there.subtract(here), here)) {
            this.blocked(level, rider);
            return;
        }
        this.held = false;
        this.t = next;
        this.setPos(there);
        if (next >= stop) {
            this.positionRider(rider);
            this.arrive(level, rider);
        }
    }

    /** Something in the rider's way: let off onto the ground there, or held up until they let go, told once. */
    private void blocked(ServerLevel level, Entity rider) {
        this.speed = 0;
        Vec3 ground = rider instanceof LivingEntity living ? standing(level, living, living.getX(), living.getZ()) : null;
        if (ground != null) {
            this.letOff(ground);
            return;
        }
        if (!this.held) {
            this.held = true;
            // the handle's pulley brought up short against what is in the way: a dull knock, once
            level.playSound(null, this.getX(), this.getY(), this.getZ(), TecSounds.ZIPLINE_BLOCKED.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            tell(rider, "message.nooktech.zipline_handle.blocked");
        }
    }

    /**
     * At the end: the rider let off where they can stand, beside the far anchor - or, with nowhere to, hanging on. A
     * player let off there has ridden the zipline to its end (their advancement).
     */
    private void arrive(ServerLevel level, Entity rider) {
        this.speed = 0;
        Vec3 spot = rider instanceof LivingEntity living ? landing(level, living, List.of(this.to())) : null;
        if (spot != null) {
            if (rider instanceof Player player) {
                TecTriggers.did(player, TecTriggers.ZIPLINE_RIDDEN);
                // a cable LONG_LINE blocks or more between its anchors' ties: the quest book's long ride
                if (ZiplineAnchorBlockEntity.tie(this.from()).distanceTo(ZiplineAnchorBlockEntity.tie(this.to())) >= LONG_LINE) {
                    TecTriggers.did(player, TecTriggers.ZIPLINE_LONG);
                }
            }
            this.letOff(spot);
        } else if (!this.held) {
            this.held = true;
            tell(rider, "message.nooktech.zipline_handle.nowhere");
        }
    }

    /**
     * A rider leaving the game in the middle of a ride: let off where they can stand - under them, or beside the nearer
     * anchor, or the other - or, with nowhere to, where they hang, the fall from there forgiven them when they come back.
     * Hanging, they are saved off the ground (a rider keeps whatever they stood on when they hooked on) with no fall yet
     * counted, so they come back about to fall: the guard is not taken for a landing, nor its time begun, before the fall.
     */
    public void loggedOut(ServerPlayer rider) {
        Vec3 a = ZiplineAnchorBlockEntity.tie(this.from());
        Vec3 b = ZiplineAnchorBlockEntity.tie(this.to());
        List<BlockPos> anchors = a.distanceToSqr(rider.position()) <= b.distanceToSqr(rider.position())
                ? List.of(this.from(), this.to()) : List.of(this.to(), this.from());
        Vec3 spot = landing((ServerLevel) this.level(), rider, anchors);
        if (spot == null) {
            guard(rider);
            rider.setOnGround(false);
            rider.resetFallDistance();
        }
        this.landing = spot;
        rider.stopRiding();
    }

    /** Lets the rider off, set down at {@code spot} (where they are when null), and goes. */
    private void letOff(@Nullable Vec3 spot) {
        this.landing = spot;
        this.ejectPassengers();
        this.discard();
    }

    /** Where a rider let off at the end may stand: right under them, else on the ground beside one of {@code anchors}. */
    private static @Nullable Vec3 landing(ServerLevel level, LivingEntity rider, List<BlockPos> anchors) {
        Vec3 under = standing(level, rider, rider.getX(), rider.getZ());
        if (under != null) {
            return under;
        }
        for (BlockPos anchor : anchors) {
            List<BlockPos> beside = new ArrayList<>();
            for (int dy : new int[] {0, -1, 1}) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx != 0 || dz != 0) {
                            beside.add(anchor.offset(dx, dy, dz));
                        }
                    }
                }
            }
            beside.sort(Comparator.comparingDouble(cell -> Math.abs(cell.getY() - anchor.getY()) * 4
                    + rider.distanceToSqr(cell.getX() + 0.5, rider.getY(), cell.getZ() + 0.5)));
            for (BlockPos cell : beside) {
                // the far anchor may be just out of the loaded world: never loaded for this
                Vec3 spot = level.isLoaded(cell) ? DismountHelper.findSafeDismountLocation(rider.getType(), level, cell, true) : null;
                if (spot != null) {
                    return spot;
                }
            }
        }
        return null;
    }

    /** Ground right under a rider's feet at {@code x, z}, no more than a block down, with room to stand there; null if none. */
    private static @Nullable Vec3 standing(Level level, LivingEntity rider, double x, double z) {
        BlockPos feet = BlockPos.containing(x, rider.getY() + 0.1, z);
        for (BlockPos cell : new BlockPos[] {feet, feet.below()}) {
            double floor = level.getBlockFloorHeight(cell);
            if (!DismountHelper.isBlockFloorValid(floor)) {
                continue;
            }
            Vec3 spot = new Vec3(x, cell.getY() + floor, z);
            if (spot.y < rider.getY() - STEP_DOWN || spot.y > rider.getY() + 0.6) {
                continue;
            }
            boolean danger = rider.getType().isBlockDangerous(level.getBlockState(cell))
                    || floor <= 0 && rider.getType().isBlockDangerous(level.getBlockState(cell.below()));
            if (!danger && DismountHelper.canDismountTo(level, rider, rider.getDimensions(Pose.STANDING).makeBoundingBox(spot))) {
                return spot;
            }
        }
        return null;
    }

    private static void tell(Entity rider, String key) {
        if (rider instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable(key));
        }
    }

    // ---- riding

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty() && passenger instanceof Player;
    }

    /** Its rider hangs under it, their fists on its grip, its pulley on the cable. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0, passenger.getVehicleAttachmentPoint(this).y - hangOf(passenger), 0);
    }

    /**
     * Its rider off the handle, however they came off - let off at the end or on the way, letting go, the cable cut, the
     * game left: its hook slips off the cable, as it went on with a sound (ZIPLINE_HOOK).
     */
    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (this.level() instanceof ServerLevel level) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), TecSounds.ZIPLINE_UNHOOK.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    /**
     * Taken away for good (a /kill), its rider is let go first, where they hang: a vehicle already gone sets its
     * passenger down at its own height, which for a trolley is up on the cable.
     */
    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide() && reason.shouldDestroy() && this.isVehicle()) {
            this.ejectPassengers();
        }
        super.remove(reason);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 spot = this.landing;
        this.landing = null;
        return spot != null ? spot : passenger.position();
    }

    // ---- nothing else to it: no hitting, pushing, burning or blowing it up; it stays on its cable

    @Override
    public boolean isPickable() {
        return false;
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
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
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

    /** Seen from as far as its rider is, not as far as a box its size would be. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double far = 96.0 * getViewScale();
        return distance < far * far;
    }

    /** On a client, eased from each place the server sends to the next, as a minecart is. */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    // ---- data

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FROM, BlockPos.ZERO);
        builder.define(TO, BlockPos.ZERO);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(FROM, input.read("from", BlockPos.CODEC).orElse(BlockPos.ZERO));
        this.entityData.set(TO, input.read("to", BlockPos.CODEC).orElse(BlockPos.ZERO));
        this.t = input.getDoubleOr("t", 0);
        this.speed = input.getDoubleOr("speed", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("from", BlockPos.CODEC, this.from());
        output.store("to", BlockPos.CODEC, this.to());
        output.putDouble("t", this.t);
        output.putDouble("speed", this.speed);
    }

    /** How far along its cable it is (0 to 1), and how fast it runs: for the tests. */
    public double along() {
        return this.t;
    }

    public double speed() {
        return this.speed;
    }

    /** Whether a fall guard is set on {@code player} (see {@link #loggedOut}). */
    public static boolean guarded(Entity player) {
        return guardLeft(player) > 0;
    }

    /** Sets a whole fall guard on {@code player}: their next fall is forgiven, if it comes within its time. */
    public static void guard(Entity player) {
        player.getPersistentData().putInt(FALL_GUARD, FALL_GUARD_TICKS);
    }

    /**
     * The ticks the fall guard on {@code player} has left; 0 for none. A guard saved by 0.1, a flag with no time to it,
     * is a whole one (made one on its first tick back, ZiplineEvents#guardTick).
     */
    public static int guardLeft(Entity player) {
        CompoundTag data = player.getPersistentData();
        return data.get(FALL_GUARD) instanceof ByteTag flag ? (flag.byteValue() != 0 ? FALL_GUARD_TICKS : 0) : data.getIntOr(FALL_GUARD, 0);
    }
}

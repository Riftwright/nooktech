package dev.nooktech.cart;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.NookTech;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecItems;
import dev.nookworks.Clamp;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.carry.CarriedLook;
import dev.nookworks.carry.Carrying;
import dev.nookworks.rope.ChestVehicles;
import dev.nookworks.rope.TiedLoads;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Hand Truck (台車; the user, 2026-11-10): a two-wheeled hand truck, pushed ahead of a player, a block on its toe
 * plate tilted back against its frame as a real hand truck carries its load. What it carries is what Nookworks' carried
 * blocks let go (dev.nookworks.carry: full blocks and #nookworks:carriable - chests, barrels, machines - with everything
 * in them; the same rule as its rope's), taken out of the world whole and put back whole.
 * <ul>
 * <li>Set down by its item where used, facing away from the player, as a boat is; struck a few times (once in creative)
 * it comes apart, its item given back (none in creative, as a boat's), and a load on it is set down on its spot or
 * beside it - or, with no room for it anywhere near, left tied up with rope as Nookworks' Tied Load - never lost.</li>
 * <li>Pushed: used, it is taken hold of; it rolls ahead of its pusher's feet the way they face, its wheels a block
 * ahead, tilted back on its wheels, up a step as high as its pusher walks up (a slab, a stair's step; not a whole
 * block) and down as anything falls; its pusher cannot jump while pushing. Used again, or sneaking, it is let go of and
 * stands up where it is; stuck behind something it is let go of too, as are its pusher's dying, leaving or going to
 * another dimension. One pusher at a time. The pusher's own client moves it as they walk, so it keeps step with
 * them.</li>
 * <li>Loaded, the user's own way: parked beside a block, the block is chosen by sneaking and using it with an empty hand
 * (a plain click still opens a barrel), a frame round it as the Building Wand's shows it chosen, and the truck used
 * takes it on. A block that may not go says why, and no frame. Set down the same way: the spot beside the truck chosen,
 * its frame where the load will stand, the truck used. A choice lasts until used, until its player chooses elsewhere,
 * goes more than 8 blocks off, or half a minute passes.</li>
 * <li>A chest boat's or chest minecart's chest, the same way (the user, 2026-12-18: 「チェスト付きボートからチェストだけを
 * 直接台車へ」): the truck parked beside it, the vehicle chosen by sneaking and using it with an empty hand, its chest framed
 * instead of opened, and the truck used takes the chest on whole, the vehicle left a plain one. Back the same way, a
 * truck's one plain chest into a plain boat or minecart. Nookworks' rules, as its rope's (ChestVehicles: not a tied
 * chest, not into a boat with both seats taken nor a cart someone rides), told by it when it says no.</li>
 * </ul>
 * Its load keeps its turn on it: a chest facing north loaded on a truck facing north, and set down from it turned to
 * face east, faces east.
 */
public class HandTruck extends VehicleEntity {
    /** Its box: the load's footprint, a hair under a block, and up to its handle. */
    public static final float WIDTH = 0.98F;
    public static final float HEIGHT = 1.3F;
    /**
     * How far ahead of its pusher's feet its middle rolls, in blocks: its wheels a block ahead, its handle tilted back to
     * their hands, three quarters of a block before them and under their eyes (at a block and a half it filled the view).
     */
    public static final double REACH = 1.8;
    /** How far it may fall behind where it should be before its pusher lets go. */
    public static final double LET_GO = 2.5;
    /** How far the most it rolls in a tick toward where it should be (a sprint is under half a block). */
    private static final double MOST_A_TICK = 1.2;
    /** How many ticks running it may stand stuck, too far behind, before its pusher lets go. */
    private static final int STUCK_TICKS = 4;
    /** How near a block must be to be beside it: its middle within this, flat, of the truck's, and a block up or down. */
    public static final double BESIDE = 2.0;
    /** How much farther than {@link #BESIDE} it is still near enough to be told to come closer ({@link #nearly}). */
    public static final double NEARLY = 1.0;
    /** What its sides are drawn in by where it asks what it stands on: touching a block's side is not standing on it. */
    private static final double EDGE = 1.0E-3;
    /** How long a choice lasts, and how far its player may go from it. */
    public static final int CHOICE_TICKS = 600;
    public static final double CHOICE_REACH = 8.0;
    /** The wheels' radius, in blocks: they turn by the way it rolls. */
    public static final float WHEEL_RADIUS = 4.0F / 16.0F;

    private static final EntityDataAccessor<CarriedLook> DATA_LOOK = SynchedEntityData.defineId(HandTruck.class, CarriedLook.ENTITY_SERIALIZER);
    private static final EntityDataAccessor<Integer> DATA_HOLDER = SynchedEntityData.defineId(HandTruck.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHOOSER = SynchedEntityData.defineId(HandTruck.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> DATA_FRAME_FROM = SynchedEntityData.defineId(HandTruck.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockPos> DATA_FRAME_TO = SynchedEntityData.defineId(HandTruck.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Direction> DATA_LOADED_FACING = SynchedEntityData.defineId(HandTruck.class, EntityDataSerializers.DIRECTION);
    /** The vehicle whose chest is chosen - to take out, or to put its load into - by its entity id, or -1 (the frame drawn round its chest). */
    private static final EntityDataAccessor<Integer> DATA_CHOSEN_VEHICLE = SynchedEntityData.defineId(HandTruck.class, EntityDataSerializers.INT);

    /** What it carries (server side; a client has only its look). */
    private @Nullable CarriedBlock carried;
    /** Where its load was taken on, and in which dimension: set down elsewhere with things in it, its player moved house. */
    private net.minecraft.core.@Nullable GlobalPos loadedFrom;
    /** The block or spot chosen, its chooser and when (server side). */
    private @Nullable BlockPos chosen;
    /** A vehicle chosen instead of a block (its chest's cell then in {@link #chosen}); a new entity once its chest goes in or out. */
    private @Nullable UUID chosenVehicle;
    private @Nullable UUID chooser;
    private long chosenAt;
    /** How far it rolled flat in its last tick pushed, and the ticks running it has stood stuck behind (server side). */
    private double rolled;
    private int stuck;

    /** A client's: the wheels' turn and the tilt back (0 upright, 1 tilted), this tick and the last, drawn between. */
    public float wheelSpin;
    public float wheelSpinO;
    public float tilt;
    public float tiltO;

    public HandTruck(EntityType<? extends HandTruck> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    /** A new truck standing at {@code at}, facing {@code yaw}. */
    public static HandTruck standing(Level level, Vec3 at, float yaw) {
        HandTruck truck = new HandTruck(TecEntities.HAND_TRUCK.get(), level);
        truck.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        truck.setYRot(yaw);
        truck.yRotO = yaw;
        return truck;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, CarriedLook.EMPTY);
        builder.define(DATA_HOLDER, -1);
        builder.define(DATA_CHOOSER, -1);
        builder.define(DATA_FRAME_FROM, BlockPos.ZERO);
        builder.define(DATA_FRAME_TO, BlockPos.ZERO);
        builder.define(DATA_LOADED_FACING, Direction.NORTH);
        builder.define(DATA_CHOSEN_VEHICLE, -1);
    }

    // ---------------------------------------------------------------- what it carries

    /** What it carries, or null (server side). */
    public @Nullable CarriedBlock carried() {
        return this.carried;
    }

    /** What it carries as a client draws it. */
    public CarriedLook look() {
        return this.entityData.get(DATA_LOOK);
    }

    /** Whether it carries anything (either side). */
    public boolean loaded() {
        return !this.look().isEmpty();
    }

    /** Whether its load is one plain chest, the one thing a boat or minecart takes in (either side: by its look). */
    public boolean carriesOneChest() {
        CarriedLook look = this.look();
        return look.parts().size() == 1 && look.state().is(net.minecraft.world.level.block.Blocks.CHEST)
                && look.state().getValue(net.minecraft.world.level.block.ChestBlock.TYPE) == net.minecraft.world.level.block.state.properties.ChestType.SINGLE;
    }

    /** The way it faced when its load went on: the load keeps its turn against it. */
    public Direction loadedFacing() {
        return this.entityData.get(DATA_LOADED_FACING);
    }

    /** The way it faces, to the nearest quarter. */
    public Direction facing() {
        return Direction.fromYRot(this.getYRot());
    }

    /** The turn its load is put down with: from the way it faced when loaded to the way it faces now. */
    public Rotation turn() {
        return turn(this.loadedFacing(), this.facing());
    }

    static Rotation turn(Direction from, Direction to) {
        int quarters = Math.floorMod(to.get2DDataValue() - from.get2DDataValue(), 4);
        return Rotation.values()[quarters];
    }

    private void setCarried(@Nullable CarriedBlock carried, Direction facing) {
        this.carried = carried;
        this.entityData.set(DATA_LOOK, carried == null ? CarriedLook.EMPTY : carried.look(this.level().registryAccess()));
        this.entityData.set(DATA_LOADED_FACING, facing);
    }

    /**
     * Where its load's first part goes for its lowest to stand at {@code spot}, turned by {@code turn} (a Large Battery
     * chosen by its upper half has that half first). Public for tests.
     */
    public static BlockPos anchor(CarriedBlock carried, Rotation turn, BlockPos spot) {
        int lowest = 0;
        for (CarriedBlock.Part part : carried.parts()) {
            lowest = Math.min(lowest, part.offset().rotate(turn).getY());
        }
        return spot.above(-lowest);
    }

    // ---------------------------------------------------------------- its pusher

    /**
     * On its pusher while they push: their jump strength to nothing, so they cannot jump with it (the user, 2026-11-12:
     * 「台車押しながらジャンプできない方がいいんじゃない？」). Transient, never saved; taken off when they let go, and by
     * {@link HandTrucks} from anyone who has it and pushes no truck (a truck gone while pushed, its pusher gone elsewhere).
     */
    public static final AttributeModifier NO_JUMP = new AttributeModifier(NookTech.id("hand_truck_pushing"), -1.0,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    /** Whether {@code player} has {@link #NO_JUMP} on: pushing a truck (either side - the attribute is synced). */
    public static boolean pushing(Player player) {
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        return jump != null && jump.hasModifier(NO_JUMP.id());
    }

    /** {@code player}'s jump given back. */
    static void letJump(Player player) {
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(NO_JUMP.id());
        }
    }

    /** Who pushes it, or null (either side). */
    public @Nullable Player holder() {
        int id = this.entityData.get(DATA_HOLDER);
        return id < 0 ? null : this.level().getEntity(id) instanceof Player player ? player : null;
    }

    public boolean held() {
        return this.entityData.get(DATA_HOLDER) >= 0;
    }

    /** {@code player} takes hold of it (server side): any other truck they push let go, and any choice made on it dropped. */
    public void takeHold(ServerPlayer player) {
        for (HandTruck other : this.level().getEntitiesOfClass(HandTruck.class, player.getBoundingBox().inflate(16.0), t -> t != this && t.holder() == player)) {
            other.letGo();
        }
        this.clearChoice();
        this.entityData.set(DATA_HOLDER, player.getId());
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null && !jump.hasModifier(NO_JUMP.id())) {
            jump.addTransientModifier(NO_JUMP);
        }
        this.playSound(BlockSounds.event(SoundEvents.CHAIN.hitSound()), 0.6F, 1.1F);
    }

    /** Let go of: it stands up where it is. */
    public void letGo() {
        if (this.held()) {
            if (!this.level().isClientSide() && this.holder() instanceof Player holder) {
                letJump(holder);
            }
            this.entityData.set(DATA_HOLDER, -1);
            this.setDeltaMovement(Vec3.ZERO);
            if (!this.level().isClientSide()) {
                this.playSound(BlockSounds.event(SoundEvents.CHAIN.placeSound()), 0.6F, 0.9F);
            }
        }
    }

    /**
     * Its pusher's own client moves it as they walk (the server moving it too, for everyone else), so it keeps step with
     * them; anyone else's sees it roll by the server's word.
     */
    @Override
    protected boolean isLocalClientAuthoritative() {
        return this.level().isClientSide() && this.holder() instanceof Player player && player.isLocalPlayer();
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    // ---------------------------------------------------------------- ticking

    @Override
    public void tick() {
        if (this.getHurtTime() > 0) {
            this.setHurtTime(this.getHurtTime() - 1);
        }
        if (this.getDamage() > 0.0F) {
            this.setDamage(this.getDamage() - 1.0F);
        }
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            this.keepHold(level);
            this.keepChoice(level);
        }
        if (this.canSimulateMovement()) {
            if (this.getInterpolation().hasActiveInterpolation()) {
                this.getInterpolation().cancel();
            }
            Player holder = this.holder();
            if (holder != null) {
                this.roll(holder);
            } else {
                this.stand();
            }
        }
        if (this.level() instanceof ServerLevel && this.holder() instanceof Player holder) {
            this.leftBehind(holder);
        }
        if (this.level().isClientSide()) {
            this.animate();
        }
    }

    /** Where it should be, pushed by {@code holder}: {@link #REACH} ahead of their feet the way they face, at its own height. */
    public Vec3 wanted(Player holder) {
        float yaw = holder.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(holder.getX() - Mth.sin(yaw) * REACH, this.getY(), holder.getZ() + Mth.cos(yaw) * REACH);
    }

    /** Rolled toward where its pusher wants it, turned their way, stepping up a block and falling as it must. */
    private void roll(Player holder) {
        Vec3 wanted = this.wanted(holder);
        double dx = wanted.x - this.getX();
        double dz = wanted.z - this.getZ();
        double far = Math.hypot(dx, dz);
        if (far > MOST_A_TICK) {
            dx *= MOST_A_TICK / far;
            dz *= MOST_A_TICK / far;
        }
        this.setYRot(holder.getYRot());
        double x = this.getX();
        double z = this.getZ();
        this.move(MoverType.SELF, new Vec3(dx, this.fall(), dz));
        this.rolled = Math.hypot(this.getX() - x, this.getZ() - z);
        this.setDeltaMovement(0.0, this.onGround() ? 0.0 : this.getDeltaMovement().y, 0.0);
    }

    /** Parked: it stands, only falling. */
    private void stand() {
        Vec3 motion = this.getDeltaMovement();
        this.move(MoverType.SELF, new Vec3(motion.x * 0.5, this.fall(), motion.z * 0.5));
        this.setDeltaMovement(motion.x * 0.5, this.onGround() ? 0.0 : this.getDeltaMovement().y, motion.z * 0.5);
    }

    /** This tick's way down: pressed to the ground on it, else falling as things fall. */
    private double fall() {
        double down = this.onGround() ? -0.04 : (this.getDeltaMovement().y - 0.08) * 0.98;
        this.setDeltaMovement(this.getDeltaMovement().x, down, this.getDeltaMovement().z);
        return Math.max(down, -3.0);
    }

    /**
     * It steps up as high as its pusher walks up - a slab, a stair's step - and no higher, as its pusher, who cannot jump
     * with it, goes no higher (the user, 2026-11-12: up a whole block's step it rose into the air of a sudden; 「乗り越え
     * られるのは半ブロックまで」). Higher, it stops against the step and is let go of as anything stuck.
     */
    public static final float STEP = 0.6F;

    @Override
    public float maxUpStep() {
        return this.held() ? STEP : 0.0F;
    }

    /** Its pusher still there and with it - not dead, gone, elsewhere, nor sneaking. */
    private void keepHold(ServerLevel level) {
        if (!this.held()) {
            this.stuck = 0;
            return;
        }
        Player holder = this.holder();
        if (holder == null || !holder.isAlive() || holder.isRemoved() || holder.level() != level || holder.isSpectator() || holder.isShiftKeyDown()) {
            this.letGo();
        }
    }

    /**
     * Left behind: more than {@link #LET_GO} from where its pusher wants it and not getting there - caught on something,
     * rolling next to nothing - for {@link #STUCK_TICKS} ticks running, its pusher lets go. Taken hold of from a few
     * blocks off, it rolls up to them first.
     */
    private void leftBehind(Player holder) {
        Vec3 wanted = this.wanted(holder);
        boolean behind = Math.hypot(wanted.x - this.getX(), wanted.z - this.getZ()) > LET_GO && this.rolled < 0.05;
        this.stuck = behind ? this.stuck + 1 : 0;
        if (this.stuck >= STUCK_TICKS) {
            this.stuck = 0;
            this.letGo();
            tell(holder, Component.translatable("message.nooktech.hand_truck.stuck"));
        }
    }

    /** Speeds a tick its rolling is heard by (a pusher's, on the ground): still below, sneaking, walking, sprinting. */
    public static final double ROLL_STILL = 0.01;
    public static final double ROLL_SLOW = 0.065;
    public static final double ROLL_WALK = 0.216;
    public static final double ROLL_SPRINT = 0.281;

    /**
     * Its rolling loop's pitch at {@code speed} blocks a tick (client.HandTruckSounds): 0.85 slow, 1.0 walking, 1.2
     * sprinting, between them in proportion - as the user heard it chosen (2026-11-15), and no higher (it is bright).
     */
    public static float rollPitch(double speed) {
        return paced(speed, 0.85F, 1.0F, 1.2F);
    }

    /** Its rolling loop's volume at {@code speed}: none standing, half slow, three quarters walking, full sprinting. */
    public static float rollVolume(double speed) {
        return speed < ROLL_STILL ? 0.0F : paced(speed, 0.5F, 0.75F, 1.0F);
    }

    private static float paced(double speed, float slow, float walk, float sprint) {
        if (speed <= ROLL_SLOW) {
            return slow;
        }
        if (speed <= ROLL_WALK) {
            return Mth.lerp((float) ((speed - ROLL_SLOW) / (ROLL_WALK - ROLL_SLOW)), slow, walk);
        }
        return Mth.lerp((float) Math.min(1.0, (speed - ROLL_WALK) / (ROLL_SPRINT - ROLL_WALK)), walk, sprint);
    }

    /** A client's wheels turn by the way it rolled, and it tilts back while pushed, upright parked. */
    private void animate() {
        this.wheelSpinO = this.wheelSpin;
        this.tiltO = this.tilt;
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        double ahead = (this.getX() - this.xo) * -Mth.sin(yaw) + (this.getZ() - this.zo) * Mth.cos(yaw);
        this.wheelSpin += (float) (ahead / WHEEL_RADIUS);
        float want = this.held() ? 1.0F : 0.0F;
        this.tilt += Clamp.clamp(want - this.tilt, -0.2F, 0.2F);
    }

    // ---------------------------------------------------------------- choosing and loading

    /** Whether the cell at {@code cell} is beside it: its middle within {@link #BESIDE} flat and a block up or down. */
    public boolean beside(BlockPos cell) {
        return this.within(cell, BESIDE);
    }

    /** Whether the cell at {@code cell} is a little too far to be beside it: within {@link #NEARLY} more. */
    public boolean nearly(BlockPos cell) {
        return !this.within(cell, BESIDE) && this.within(cell, BESIDE + NEARLY);
    }

    private boolean within(BlockPos cell, double flat) {
        double dx = cell.getX() + 0.5 - this.getX();
        double dz = cell.getZ() + 0.5 - this.getZ();
        return dx * dx + dz * dz <= flat * flat && Math.abs(cell.getY() - Mth.floor(this.getY() + 0.01)) <= 1;
    }

    /** The player choosing on it, or -1 (either side: a client draws the frame for its own player). */
    public int chooserId() {
        return this.entityData.get(DATA_CHOOSER);
    }

    /** The frame's corners, cells, while a choice stands. */
    public BlockPos frameFrom() {
        return this.entityData.get(DATA_FRAME_FROM);
    }

    public BlockPos frameTo() {
        return this.entityData.get(DATA_FRAME_TO);
    }

    /** The entity id of the vehicle whose chest is chosen, or -1 (either side: a client frames that chest). */
    public int chosenVehicleId() {
        return this.entityData.get(DATA_CHOSEN_VEHICLE);
    }

    /** What is chosen on it, or null (server side; for tests). */
    public @Nullable BlockPos chosen() {
        return this.chosen;
    }

    /**
     * {@code player} chooses {@code cell} beside it (server side): empty, the block there to load - asked of Nookworks as
     * the rope asks, whatever its size (load), and told why not; loaded, the spot to set its load down at - asked whether
     * it would stand there.
     * Whether it was chosen, the frame shown.
     */
    public boolean choose(ServerPlayer player, BlockPos cell) {
        ServerLevel level = (ServerLevel) this.level();
        BlockPos from;
        BlockPos to;
        if (this.carried == null) {
            Carrying.Check check = Carrying.checkAnySize(level, cell, player);
            if (!check.isOk()) {
                this.clearChoice();
                tell(player, reason(check));
                return false;
            }
            from = cell;
            to = cell;
            for (BlockPos part : check.set()) {
                from = BlockPos.min(from, part);
                to = BlockPos.max(to, part);
            }
            if (this.under(from, to)) {
                this.clearChoice();
                tell(player, Component.translatable("message.nooktech.hand_truck.under"));
                return false;
            }
        } else {
            Rotation turn = this.turn();
            BlockPos anchor = anchor(this.carried, turn, cell);
            if (!Carrying.canPut(level, anchor, turn, this.carried, player, this)) {
                this.clearChoice();
                tell(player, Carrying.Why.BLOCKED.text());
                return false;
            }
            from = anchor;
            to = anchor;
            for (CarriedBlock.Part part : this.carried.parts()) {
                BlockPos at = anchor.offset(part.offset().rotate(turn));
                from = BlockPos.min(from, at);
                to = BlockPos.max(to, at);
            }
            if (this.intoItself(level, anchor, turn)) {
                this.clearChoice();
                tell(player, Carrying.Why.BLOCKED.text());
                return false;
            }
        }
        this.chosen = cell.immutable();
        this.chosenVehicle = null;
        this.chooser = player.getUUID();
        this.chosenAt = level.getGameTime();
        this.entityData.set(DATA_FRAME_FROM, from);
        this.entityData.set(DATA_FRAME_TO, to);
        this.entityData.set(DATA_CHOSEN_VEHICLE, -1);
        this.entityData.set(DATA_CHOOSER, player.getId());
        player.sendOverlayMessage(Component.translatable(this.carried == null ? "message.nooktech.hand_truck.chosen" : "message.nooktech.hand_truck.spot_chosen"));
        level.playSound(null, cell, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.25F, 1.6F);
        return true;
    }

    /**
     * {@code player} chooses {@code vehicle}, its chest beside it (server side): empty, the chest boat's or chest minecart's
     * chest to take on; loaded, the plain boat or minecart to put its chest into - asked of Nookworks, which tells why not.
     * Whether it was chosen, the frame shown round the chest, or where it will ride.
     */
    public boolean chooseVehicle(ServerPlayer player, Entity vehicle) {
        ServerLevel level = (ServerLevel) this.level();
        boolean may = this.carried == null ? ChestVehicles.mayTakeOut(level, vehicle, player)
                : ChestVehicles.mayPutIn(level, vehicle, this.carried, player);
        if (!may) {
            this.clearChoice();
            return false;
        }
        BlockPos cell = ChestVehicles.chestCell(vehicle);
        this.chosen = cell;
        this.chosenVehicle = vehicle.getUUID();
        this.chooser = player.getUUID();
        this.chosenAt = level.getGameTime();
        this.entityData.set(DATA_FRAME_FROM, cell);
        this.entityData.set(DATA_FRAME_TO, cell);
        this.entityData.set(DATA_CHOSEN_VEHICLE, vehicle.getId());
        this.entityData.set(DATA_CHOOSER, player.getId());
        player.sendOverlayMessage(Component.translatable(this.carried == null ? "message.nooktech.hand_truck.chosen" : "message.nooktech.hand_truck.vehicle_chosen"));
        level.playSound(null, cell, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.25F, 1.6F);
        return true;
    }

    /**
     * Whether a block of the cells from {@code from} to {@code to} holds it up or stands in it: what it may not take on.
     * By the blocks' shapes, not their cells: pushed up against a chest, whose sides stand a little inside its cell, a
     * truck's edge is in that cell while it stands on nothing of it (until 2026-12-22 that was refused as standing on the
     * chest) - and a truck that hangs over the edge of the chest it stands on, its middle past it, stands on it still.
     */
    private boolean under(BlockPos from, BlockPos to) {
        AABB reach = this.getBoundingBox().deflate(EDGE, 0.0, EDGE).expandTowards(0.0, -0.5, 0.0);
        Level level = this.level();
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            for (AABB part : level.getBlockState(pos).getCollisionShape(level, pos).toAabbs()) {
                if (part.move(pos).intersects(reach)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Whether its load, set down with its corner at {@code anchor}, would stand in the truck itself. By the blocks' shapes,
     * as {@link #under}: a chest taken while pushed up against it goes back into its cell, the truck's edge in that cell
     * and not in the chest (until 2026-12-22 the whole cells were asked, and the truck had to be drawn back a sixteenth
     * first). A block with no shape to stand against counts as its whole cell, as before.
     */
    private boolean intoItself(Level level, BlockPos anchor, Rotation turn) {
        AABB box = this.getBoundingBox().deflate(EDGE, 0.0, EDGE);
        for (CarriedBlock.Part part : this.carried.parts()) {
            BlockPos at = anchor.offset(part.offset().rotate(turn));
            List<AABB> shapes = part.state().rotate(turn).getCollisionShape(level, at).toAabbs();
            if (shapes.isEmpty()) {
                shapes = List.of(new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0));
            }
            for (AABB shape : shapes) {
                if (shape.move(at).intersects(box)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** No choice on it any more. */
    public void clearChoice() {
        this.chosen = null;
        this.chosenVehicle = null;
        this.chooser = null;
        if (this.entityData.get(DATA_CHOOSER) >= 0) {
            this.entityData.set(DATA_CHOOSER, -1);
        }
        if (this.entityData.get(DATA_CHOSEN_VEHICLE) >= 0) {
            this.entityData.set(DATA_CHOSEN_VEHICLE, -1);
        }
    }

    /** Whether {@code player}'s choice waits on it. */
    public boolean choiceOf(Player player) {
        return this.chosen != null && player.getUUID().equals(this.chooser);
    }

    /**
     * A choice lasts until used, its player gone off (8 blocks), half a minute, or the truck pushed or moved off it; a
     * vehicle's, while the vehicle is there and its chest beside the truck (a boat drifts).
     */
    private void keepChoice(ServerLevel level) {
        if (this.chosen == null) {
            return;
        }
        if (this.chosenVehicle != null) {
            Entity vehicle = level.getEntity(this.chosenVehicle);
            if (vehicle == null || vehicle.isRemoved()) {
                this.clearChoice();
                return;
            }
            this.chosen = ChestVehicles.chestCell(vehicle);
        }
        Player player = this.chooser == null ? null : level.getPlayerByUUID(this.chooser);
        if (player == null || player.level() != level || this.held() || !this.beside(this.chosen)
                || level.getGameTime() - this.chosenAt > CHOICE_TICKS
                || player.distanceToSqr(Vec3.atCenterOf(this.chosen)) > CHOICE_REACH * CHOICE_REACH) {
            this.clearChoice();
        }
    }

    /**
     * Loads the block chosen, or sets its load down at the spot chosen (server side), as {@code player}: whether it did.
     * What may no longer go, or no longer stand there, is told.
     */
    public boolean useChoice(ServerPlayer player) {
        ServerLevel level = (ServerLevel) this.level();
        BlockPos at = this.chosen;
        UUID vehicleId = this.chosenVehicle;
        this.clearChoice();
        if (at == null || !player.mayBuild()) {
            return false; // chosen, then gone over to adventure mode: nothing taken or set down (HandTrucks#clickBlock)
        }
        if (vehicleId != null) {
            Entity vehicle = level.getEntity(vehicleId);
            if (vehicle == null || vehicle.isRemoved()) {
                return false;
            }
            return this.carried == null ? this.loadFrom(level, vehicle, player) : this.unloadInto(level, vehicle, player);
        }
        if (this.carried == null) {
            return this.load(level, at, player);
        }
        return this.unload(level, at, player);
    }

    /**
     * Takes the block at {@code pos} on (server side): whether it went. Whatever its size (Nookworks' any-size check and
     * take, its main 6c73d153; the user, 2026-12-19: 「いいよ」): the 64 KB Nookworks keeps for a carried block is for one
     * made an item, whose data goes whole to every player who sees it, and a truck makes none of its load - it shows only
     * its look, and broken it sets its load down. Public for tests.
     */
    public boolean load(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player) {
        if (this.carried != null) {
            return false;
        }
        Carrying.Check check = Carrying.checkAnySize(level, pos, player);
        if (!check.isOk()) {
            tell(player, reason(check));
            return false;
        }
        Optional<CarriedBlock> taken = Carrying.takeAnySize(level, pos, player);
        if (taken.isEmpty()) {
            tell(player, Carrying.Why.NOT_CARRIABLE.text());
            return false;
        }
        this.setCarried(taken.get(), this.facing());
        this.loadedFrom = net.minecraft.core.GlobalPos.of(level.dimension(), pos.immutable());
        level.playSound(null, pos, BlockSounds.event(SoundEvents.CHAIN.placeSound()), SoundSource.BLOCKS, 0.8F, 0.8F);
        BlockSounds.play(level, null, this.getX(), this.getY(), this.getZ(), taken.get().state().getSounds(level).placeSound(), SoundSource.BLOCKS, 0.7F, 0.9F);
        return true;
    }

    /** Sets its load down with its lowest at {@code spot} (server side), turned as the truck has turned: whether it did. Public for tests. */
    public boolean unload(ServerLevel level, BlockPos spot, @Nullable ServerPlayer player) {
        CarriedBlock load = this.carried;
        if (load == null) {
            return false;
        }
        Rotation turn = this.turn();
        BlockPos at = anchor(load, turn, spot);
        Carrying.Put put = Carrying.put(level, at, turn, load, player, this);
        if (!put.placed()) {
            tell(player, put.reason() != null ? put.reason() : Carrying.Why.BLOCKED.text());
            return false;
        }
        // a block with things in it set down somewhere else than it was taken from: "Moving Day"
        if (this.loadedFrom != null && !this.loadedFrom.equals(net.minecraft.core.GlobalPos.of(level.dimension(), at)) && holdsThings(level, load)) {
            TecTriggers.did(player, TecTriggers.MOVED_HOUSE);
        }
        this.setCarried(null, this.facing());
        BlockSounds.play(level, null, spot, load.state().getSounds(level).placeSound(), SoundSource.BLOCKS, 1.0F, 0.9F);
        return true;
    }

    /**
     * Takes {@code vehicle}'s chest on (server side), the vehicle left a plain one: whether it went. Not where it came from
     * a house: set down full elsewhere it is no move. Public for tests.
     */
    public boolean loadFrom(ServerLevel level, Entity vehicle, @Nullable ServerPlayer player) {
        if (this.carried != null || !ChestVehicles.mayTakeOut(level, vehicle, player)) {
            return false;
        }
        Vec3 at = ChestVehicles.chestMiddle(vehicle);
        Optional<CarriedBlock> taken = ChestVehicles.takeOut(level, vehicle, player);
        if (taken.isEmpty()) {
            tell(player, Carrying.Why.NOT_CARRIABLE.text());
            return false;
        }
        this.setCarried(taken.get(), this.facing());
        this.loadedFrom = null;
        level.playSound(null, at.x, at.y, at.z, BlockSounds.event(SoundEvents.CHAIN.placeSound()), SoundSource.BLOCKS, 0.8F, 0.8F);
        BlockSounds.play(level, null, this.getX(), this.getY(), this.getZ(), taken.get().state().getSounds(level).placeSound(), SoundSource.BLOCKS, 0.7F, 0.9F);
        return true;
    }

    /** Puts its load, one plain chest, into {@code vehicle}, a plain boat or minecart (server side): whether it went. Public for tests. */
    public boolean unloadInto(ServerLevel level, Entity vehicle, @Nullable ServerPlayer player) {
        CarriedBlock load = this.carried;
        if (load == null || !ChestVehicles.mayPutIn(level, vehicle, load, player)) {
            return false;
        }
        Vec3 at = ChestVehicles.chestMiddle(vehicle);
        if (!ChestVehicles.putIn(level, vehicle, load, player)) {
            tell(player, Carrying.Why.BLOCKED.text());
            return false;
        }
        this.setCarried(null, this.facing());
        BlockSounds.play(level, null, at.x, at.y, at.z, load.state().getSounds(level).placeSound(), SoundSource.BLOCKS, 1.0F, 0.9F);
        return true;
    }

    /** Whether {@code load} holds something: its tooltip says how full it is (Nookworks' CarriedBlock#summary). */
    static boolean holdsThings(ServerLevel level, CarriedBlock load) {
        int[] lines = {0};
        load.summary(level.registryAccess(), line -> lines[0]++);
        return lines[0] > 1;
    }

    /**
     * Its load set down when it comes apart (server side): on its own spot if it may stand there, else on a cell beside it,
     * a block up or down; with none, tied up with rope where it stands as Nookworks' Tied Load - never lost.
     */
    private void setDown(ServerLevel level, @Nullable Player actor) {
        CarriedBlock load = this.carried;
        if (load == null) {
            return;
        }
        this.carried = null;
        Rotation turn = this.turn();
        BlockPos home = this.blockPosition();
        for (int dy : new int[] {0, 1, -1}) {
            for (int ring = 0; ring <= 2; ring++) {
                for (int dx = -ring; dx <= ring; dx++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                            continue;
                        }
                        BlockPos spot = home.offset(dx, dy, dz);
                        if (Carrying.put(level, anchor(load, turn, spot), turn, load, actor, this).placed()) {
                            this.entityData.set(DATA_LOOK, CarriedLook.EMPTY);
                            // heard as a load set down by hand is (#unload; the sound check of 2026-11-14: it came down silent)
                            BlockSounds.play(level, null, spot, load.state().getSounds(level).placeSound(), SoundSource.BLOCKS, 1.0F, 0.9F);
                            return;
                        }
                    }
                }
            }
        }
        TiedLoads.spawn(level, Vec3.atBottomCenterOf(home), load);
        this.entityData.set(DATA_LOOK, CarriedLook.EMPTY);
    }

    // ---------------------------------------------------------------- clicks and hits

    /**
     * Used: a choice of its user's waiting on it is carried out - a block loaded, its load set down; else it is taken hold
     * of, or let go of by whoever pushes it. Sneaking, only its pusher's letting go.
     */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer server)) {
            return player.isSecondaryUseActive() && this.holder() != player ? InteractionResult.PASS : InteractionResult.SUCCESS;
        }
        Player holder = this.holder();
        if (player.isSecondaryUseActive()) {
            if (holder == player) {
                this.letGo();
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        if (holder == player) {
            this.letGo();
            return InteractionResult.SUCCESS;
        }
        if (this.choiceOf(player)) {
            this.useChoice(server);
            return InteractionResult.SUCCESS;
        }
        if (holder != null) {
            tell(player, Component.translatable("message.nooktech.hand_truck.pushed", holder.getDisplayName()));
            return InteractionResult.FAIL;
        }
        this.takeHold(server);
        return InteractionResult.SUCCESS;
    }

    /** Struck in creative it comes apart at once, as a boat does - its load set down, not lost with it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!this.isRemoved() && source.getEntity() instanceof Player player && player.getAbilities().instabuild && !this.isInvulnerableToBase(source)) {
            this.setDown(level, player);
            this.discard();
            return true;
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected void destroy(ServerLevel level, DamageSource source) {
        this.setDown(level, source.getEntity() instanceof Player player ? player : null);
        super.destroy(level, source);
    }

    /**
     * Gone any other way that destroys it (/kill, another mod clearing entities): its load set down all the same. Gone
     * any way at all while pushed, its pusher may jump again.
     */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && this.level() instanceof ServerLevel level && this.carried != null) {
            this.setDown(level, null);
        }
        if (!this.level().isClientSide() && this.holder() instanceof Player holder) {
            letJump(holder);
        }
        super.remove(reason);
    }

    @Override
    protected Item getDropItem() {
        return TecItems.HAND_TRUCK.get();
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return new ItemStack(TecItems.HAND_TRUCK.get());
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
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    /** "Chest on a Hand Truck" while loaded, as Nookworks' Tied Load names its block. */
    @Override
    protected Component getTypeName() {
        CarriedLook look = this.look();
        return look.isEmpty() ? super.getTypeName()
                : Component.translatable("entity.nooktech.hand_truck.with", look.state().getBlock().getName());
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        Direction facing = Direction.from2DDataValue(input.getIntOr("loaded_facing", Direction.NORTH.get2DDataValue()));
        this.setCarried(input.read("carried", CarriedBlock.CODEC).orElse(null), facing);
        this.loadedFrom = this.carried == null ? null : input.read("loaded_from", net.minecraft.core.GlobalPos.CODEC).orElse(null);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        if (this.carried != null) {
            output.store("carried", CarriedBlock.CODEC, this.carried);
            output.putInt("loaded_facing", this.loadedFacing().get2DDataValue());
            output.storeNullable("loaded_from", net.minecraft.core.GlobalPos.CODEC, this.loadedFrom);
        }
    }

    // ---------------------------------------------------------------- telling

    /**
     * Why it may not go, as Nookworks gives it: its own words for any carrier ({@code Carrying.Why}, "This can't be
     * carried", "Only whole blocks can be carried" - they read right for a truck, so it has none of its own), or an
     * add-on's refusal in that add-on's words (a built furnace, a still under its tower: dev.nooktech.carry.TecCarry).
     */
    static Component reason(Carrying.Check check) {
        Component reason = check.reason();
        return reason != null ? reason : Carrying.Why.NOT_CARRIABLE.text();
    }

    static void tell(@Nullable Player player, Component message) {
        if (player != null) {
            player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.RED));
        }
    }
}

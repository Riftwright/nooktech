package dev.nooktech.bulkhead;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.feature.Permission;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.Readout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/**
 * A Bulkhead Node (the user, 2026-12-10): a corner of Plasma Bulkhead. It takes power until it holds
 * {@link #CAPACITY} - 10,000,000 FE, at most {@link #RATE} a tick, a turbine's worth - and then never needs any again:
 * 「電気は食わない。ただし、作るまでに大量の電気が必要になる。」 Only a full one switches on; it keeps its charge in its item.
 * <p>
 * A click switches it, and so does redstone, when its signal changes: a click always wins, so redstone never shuts anyone
 * in (the user: 「閉じ込められても…1個クリックしてオフにすれば出られる」) - one switched off by a hand (on it, or on its wall)
 * stays off whatever redstone does until a hand switches it on, and redstone switches it at most every
 * {@link #REDSTONE_GAP} ticks, so a clock neither raises a face again under a player walking out nor sets and clears its
 * cells every tick. While it is on and full it is active, and a face stands wherever four active nodes stand at a
 * rectangle's corners, nothing else in it.
 * <p>
 * Each face is raised and lowered by its corner with the least coordinates ({@link BulkheadFace#min}): this node looks,
 * along each of the three planes through it, for the nearest node in the plus direction of each of the plane's axes, and
 * for the fourth across from it - every second, and at once when a node near changes ({@link BulkheadNetwork#changed}).
 * The faces it raised are saved with it, so a cell another face still stands over is left when one of them goes.
 */
public class BulkheadNodeBlockEntity extends BlockEntity implements Readout {
    public static final int CAPACITY = 10_000_000;
    public static final int RATE = 2_000;
    /** Ticks between its looks at its faces, besides those a change near asks for. */
    static final int LOOK_EVERY = 20;
    /** The fewest ticks between two switches by redstone. */
    public static final int REDSTONE_GAP = 10;
    /** Ticks a face its owner may not build over is not asked about again (claims asked for each cell; a click asks again). */
    static final int CLAIM_ASK_EVERY = 1200;

    /** How a face it would own stands, as it last looked. */
    public enum Why {
        /** No four nodes at a rectangle's corners from here (or no room for a cell between them). */
        NONE,
        STANDING,
        /** One of its corners is off, or not yet full. */
        OFF,
        /** A block stands in it. */
        BLOCKED,
        /** Its owner may not build in one of its cells (a claim). */
        CLAIMED,
        /** Part of it is in a chunk not loaded: left as it is. */
        UNLOADED
    }

    /** One look at a face: the face (null for none), how it stands, and the block in its way. */
    public record Look(@Nullable BulkheadFace face, Why why, @Nullable BlockPos blockedAt, @Nullable BlockState blockedBy) {
        static final Look NONE = new Look(null, Why.NONE, null, null);
        static final Look UNLOADED = new Look(null, Why.UNLOADED, null, null);
    }

    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(CAPACITY, RATE, 0) {
        /**
         * RATE a tick from all that feed it, not a call: a cable network gives once for each source pushing into it, and
         * a battery and a cable on two sides give apart (the 1.3.0 review). Its charge within the transaction counts, so
         * what a rolled-back one gave is free again.
         */
        @Override
        public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            int room = RATE - (this.energy - BulkheadNodeBlockEntity.this.chargeAtTick);
            return super.insert(Math.max(0, Math.min(amount, room)), transaction);
        }

        @Override
        protected void onEnergyChanged(int previousAmount) {
            BulkheadNodeBlockEntity.this.setChanged();
        }
    };
    /** Its switch: set by a click, and by redstone when its signal changes. */
    private boolean switched;
    /** The redstone signal it last had, so only a change of it switches it. */
    private boolean signal;
    /** Its charge at its last tick: what it takes before its next is RATE at most (not saved). */
    private int chargeAtTick;
    /**
     * Its signal changed, and redstone has not yet switched it to it (it waits out {@link #REDSTONE_GAP}). Saved: the new
     * signal is, and a change lost with a chunk unloading left it as it was, the lever on and the wall down (the 1.3.0
     * review).
     */
    private boolean signalChanged;
    /** When redstone last switched it (not saved). */
    private long redstoneSwitched = Long.MIN_VALUE / 2;
    /** Switched off by a hand: redstone does not switch it on until a hand has. */
    private boolean heldOff;
    private @Nullable UUID owner;
    /** The faces it owns and has raised, by plane ({@link BulkheadFace#PAIRS}). */
    private final BulkheadFace[] raised = new BulkheadFace[3];
    /** How each face it would own stood when it last looked (not saved). */
    private final Look[] looks = {Look.NONE, Look.NONE, Look.NONE};
    /** Asked to look at its faces on its next tick (not saved). */
    boolean lookSoon = true;
    /** A face its owner was found not to be let build over, by plane, and until when that answer is kept (not saved). */
    private final BulkheadFace[] claimed = new BulkheadFace[3];
    private final long[] claimedUntil = new long[3];

    public BulkheadNodeBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.BULKHEAD_NODE.get(), pos, state);
    }

    public SimpleEnergyHandler energy() {
        return this.energy;
    }

    public boolean charged() {
        return this.energy.getAmountAsLong() >= CAPACITY;
    }

    public boolean switched() {
        return this.switched;
    }

    /** Switched off by a hand, so redstone waits for a hand to switch it on. */
    public boolean heldOff() {
        return this.heldOff;
    }

    public @Nullable UUID owner() {
        return this.owner;
    }

    /** The faces it has raised (for tests and its neighbours). */
    public List<BulkheadFace> raised() {
        List<BulkheadFace> faces = new ArrayList<>(3);
        for (BulkheadFace face : this.raised) {
            if (face != null) {
                faces.add(face);
            }
        }
        return faces;
    }

    /** How the face it would own in plane {@code pair} stood when it last looked. */
    public Look look(int pair) {
        return this.looks[pair];
    }

    /**
     * Set down by {@code placer}, beside {@code powered} redstone: its switch as that signal, so it waits for no change. Its
     * owner, whose claims its faces ask, is the player, or the player a machine placing as them carries (Nookworks'
     * DrawRights#ownerOf: the add-on's Block Placer places as its own owner); nobody's for anything else.
     */
    void placed(@Nullable Entity placer, boolean powered) {
        this.owner = dev.nookworks.feature.DrawRights.ownerOf(placer);
        this.signal = powered;
        this.switched = powered;
        this.heldOff = false;
        this.setChanged();
    }

    /** Its redstone signal now: a change switches it to that on its next tick ({@link #applyRedstone}). */
    void redstone(boolean powered) {
        if (powered != this.signal) {
            this.signal = powered;
            this.signalChanged = true;
            this.setChanged();
        }
    }

    /**
     * Its signal's last change, once {@link #REDSTONE_GAP} ticks have passed since redstone last switched it: switched to
     * it - not on while a hand holds it off.
     */
    private void applyRedstone(ServerLevel level) {
        long now = level.getGameTime();
        if (!this.signalChanged || now - this.redstoneSwitched < REDSTONE_GAP) {
            return;
        }
        this.signalChanged = false;
        this.redstoneSwitched = now;
        if (!(this.signal && this.heldOff)) {
            this.setSwitched(level, this.signal, null);
        }
    }

    /**
     * A player's click: switched, once it is full - not before (they are told how full it is). Server side.
     */
    void click(ServerLevel level, Player player) {
        if (!this.charged()) {
            player.sendOverlayMessage(Component.translatable("message.nooktech.bulkhead_node.charging", percent(this.energy.getAmountAsLong())));
            return;
        }
        this.switchByHand(level, !this.switched, player);
    }

    /**
     * Switched by a hand - a click on it, or on its wall: off, it stays off whatever redstone does until a hand switches it
     * on again; a change of its signal still waiting is passed over; and a face whose claims refused it is asked about
     * again.
     */
    public void switchByHand(ServerLevel level, boolean on, @Nullable Player player) {
        this.heldOff = !on;
        this.signalChanged = false; // a change of its signal before the hand is passed over
        java.util.Arrays.fill(this.claimed, null);
        this.setChanged();
        this.setSwitched(level, on, player);
    }

    /** Switches it, said to {@code player} if one did it, with a click of its relay. */
    public void setSwitched(ServerLevel level, boolean on, @Nullable Player player) {
        if (on == this.switched) {
            return;
        }
        this.switched = on;
        this.setChanged();
        level.playSound(null, this.worldPosition, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.6F, 1.6F);
        if (player != null) {
            player.sendOverlayMessage(Component.translatable(on ? "message.nooktech.bulkhead_node.on" : "message.nooktech.bulkhead_node.off"));
        }
    }

    static int percent(long amount) {
        return (int) Math.min(100, amount * 100 / CAPACITY);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BulkheadNodeBlockEntity node) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        node.chargeAtTick = node.energy.getAmountAsInt();
        node.applyRedstone(server);
        boolean charged = node.charged();
        boolean active = node.switched && charged;
        if (state.getValue(BulkheadNodeBlock.CHARGED) != charged || state.getValue(BulkheadNodeBlock.ACTIVE) != active) {
            boolean was = state.getValue(BulkheadNodeBlock.ACTIVE);
            server.setBlock(pos, state.setValue(BulkheadNodeBlock.CHARGED, charged).setValue(BulkheadNodeBlock.ACTIVE, active), Block.UPDATE_ALL);
            if (was != active) {
                BulkheadNetwork.changed(server, pos);
                return;
            }
        }
        if (node.lookSoon || Math.floorMod(server.getGameTime() + pos.hashCode(), LOOK_EVERY) == 0) {
            node.lookSoon = false;
            node.lookAtFaces(server);
        }
    }

    static boolean isNode(BlockState state) {
        return state.is(TecBlocks.BULKHEAD_NODE.get());
    }

    static boolean isActive(BlockState state) {
        return isNode(state) && state.getValue(BulkheadNodeBlock.ACTIVE);
    }

    /** Looks at each face it would own, raising, lowering or mending it as it now stands. */
    public void lookAtFaces(ServerLevel level) {
        if (this.isRemoved() || !isNode(level.getBlockState(this.worldPosition))) {
            return;
        }
        for (int pair = 0; pair < 3; pair++) {
            BulkheadFace was = this.raised[pair];
            if (was != null && this.cornerGone(level, was)) {
                // a corner of the face it raised is off or gone, its four all loaded: down now, whatever lies further on
                // (the search for nodes past it may reach a chunk not loaded)
                this.raised[pair] = null;
                this.setChanged();
                lower(level, was);
                was = null;
            }
            Look look = this.find(level, pair);
            this.looks[pair] = look;
            if (look.why() == Why.UNLOADED) {
                continue; // a part of it out of reach: as it was
            }
            boolean stands = look.why() == Why.STANDING;
            if (was != null && (!stands || !was.equals(look.face()))) {
                this.raised[pair] = null;
                this.setChanged();
                lower(level, was);
            }
            if (!stands) {
                continue;
            }
            if (this.raised[pair] == null) {
                long now = level.getGameTime();
                boolean refused = look.face().equals(this.claimed[pair]) && now < this.claimedUntil[pair];
                if (refused || !this.mayRaise(level, look.face())) {
                    if (!refused) {
                        this.claimed[pair] = look.face();
                        this.claimedUntil[pair] = now + CLAIM_ASK_EVERY;
                    }
                    this.looks[pair] = new Look(look.face(), Why.CLAIMED, null, null);
                    continue;
                }
                this.raised[pair] = look.face();
                this.setChanged();
                raise(level, look.face());
            } else {
                mend(level, look.face());
            }
        }
    }

    /** Whether every corner of {@code face} is loaded and one of them is not an active node. */
    private boolean cornerGone(ServerLevel level, BulkheadFace face) {
        boolean gone = false;
        for (BlockPos corner : face.corners()) {
            if (!level.isLoaded(corner)) {
                return false;
            }
            gone |= !isActive(level.getBlockState(corner));
        }
        return gone;
    }

    /** The face it would own in plane {@code pair}, and how it stands now. */
    private Look find(ServerLevel level, int pair) {
        BulkheadFace face;
        {
            Direction.Axis a = BulkheadFace.PAIRS[pair][0];
            Direction.Axis b = BulkheadFace.PAIRS[pair][1];
            int da = this.nearest(level, a);
            int db = this.nearest(level, b);
            if (da < 0 || db < 0) {
                return Look.UNLOADED;
            }
            if (da == 0 || db == 0 || da == 1 && db == 1) {
                return Look.NONE;
            }
            face = new BulkheadFace(this.worldPosition, pair, da, db);
        }
        BlockPos across = face.corners().get(3);
        if (!level.isLoaded(across)) {
            return Look.UNLOADED;
        }
        if (!isNode(level.getBlockState(across))) {
            return Look.NONE;
        }
        for (BlockPos corner : face.corners()) {
            if (!isActive(level.getBlockState(corner))) {
                return new Look(face, Why.OFF, null, null);
            }
        }
        for (BlockPos cell : face.cellList()) {
            if (!level.isLoaded(cell)) {
                return Look.UNLOADED;
            }
            BlockState there = level.getBlockState(cell);
            if (!there.isAir() && !there.is(TecBlocks.PLASMA_BULKHEAD.get())) {
                return new Look(face, Why.BLOCKED, cell, there);
            }
        }
        return new Look(face, Why.STANDING, null, null);
    }

    /**
     * How far the nearest node along {@code axis}'s plus direction stands: 0 for none within reach (the top of the world
     * among it), -1 if not loaded.
     */
    private int nearest(ServerLevel level, Direction.Axis axis) {
        for (int k = 1; k <= BulkheadFace.MAX_SPAN; k++) {
            BlockPos at = BulkheadFace.step(this.worldPosition, axis, k);
            if (level.isOutsideBuildHeight(at)) {
                return 0;
            }
            if (!level.isLoaded(at)) {
                return -1;
            }
            if (isNode(level.getBlockState(at))) {
                return k;
            }
        }
        return 0;
    }

    /** Whether its owner may set the face's new cells (claims asked as for a block of theirs set there). */
    private boolean mayRaise(ServerLevel level, BulkheadFace face) {
        FakePlayer actor = Permission.actor(level, this.owner);
        Direction against = Direction.fromAxisAndDirection(face.normal(), Direction.AxisDirection.POSITIVE);
        BlockState plasma = TecBlocks.PLASMA_BULKHEAD.get().defaultBlockState();
        for (BlockPos cell : face.cellList()) {
            if (level.getBlockState(cell).isAir() && !Permission.mayPlace(level, cell, against, actor, plasma)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Raises {@code face} - itself among the faces its owner has raised already: what stands in its membrane pushed out
     * to the side its middle is on (the user's recommended 「生き物は面の外へ押し出す」), then each of its cells holding the
     * quarters it and the faces beside it cover there.
     */
    static void raise(ServerLevel level, BulkheadFace face) {
        push(level, face, face.membrane());
        set(level, face, BulkheadNetwork.raisedNear(level, face.box()), false);
        Vec3 centre = face.centre();
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8F, 1.4F);
    }

    /**
     * Each cell of {@code face} set to hold what {@code faces} cover of it - air where none does - if it is air or plasma;
     * with {@code known}, only where every owner that could hold it is loaded, so the faces are all known (a cell left so
     * is made right when it is next ticked, once they are: {@link PlasmaBulkheadBlock#randomTick}). Before a cell turns
     * from air, what stands in it is pushed out.
     */
    private static void set(ServerLevel level, BulkheadFace face, List<BulkheadFace> faces, boolean known) {
        PlasmaBulkheadBlock plasma = (PlasmaBulkheadBlock) TecBlocks.PLASMA_BULKHEAD.get();
        int s = BulkheadFace.MAX_SPAN;
        face.cells(cell -> {
            BlockState there = level.getBlockState(cell);
            boolean was = there.is(plasma);
            if (!was && !there.isAir() || known && !BulkheadNetwork.allLoaded(level, cell.offset(-s, -s, -s), cell)) {
                return;
            }
            int mask = PlasmaBulkheadBlock.coverage(cell, faces);
            if (mask == PlasmaBulkheadBlock.mask(there)) {
                return;
            }
            if (mask != 0 && !was) {
                push(level, face, face.membrane().intersect(new AABB(cell)));
            }
            level.setBlock(cell, mask == 0 ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : plasma.holding(mask), Block.UPDATE_ALL);
        });
    }

    /**
     * What stands in {@code area} of {@code face}'s membrane moved out of it, to the side its middle is on: a creature, a
     * thrown or dropped thing, a cart or boat - a ridden one with its riders, and a rider by its mount. Not what hangs on a
     * block (a frame, a painting, a leash's knot), nor a display, marker or interaction box, which a builder set there.
     */
    static void push(ServerLevel level, BulkheadFace face, AABB area) {
        Direction.Axis n = face.normal();
        double lo = face.min().get(n) + PlasmaBulkheadBlock.FROM;
        double hi = face.min().get(n) + PlasmaBulkheadBlock.TO;
        double middle = face.min().get(n) + 0.5;
        java.util.Set<Entity> roots = new java.util.LinkedHashSet<>();
        for (Entity entity : level.getEntities((Entity) null, area, e -> e.isAlive() && !e.isSpectator()
                && !(e instanceof net.minecraft.world.entity.decoration.BlockAttachedEntity) && !(e instanceof net.minecraft.world.entity.Display)
                && !(e instanceof net.minecraft.world.entity.Marker) && !(e instanceof net.minecraft.world.entity.Interaction))) {
            roots.add(entity.getRootVehicle());
        }
        for (Entity root : roots) {
            AABB body = root.getBoundingBox();
            for (Entity rider : root.getIndirectPassengers()) {
                body = body.minmax(rider.getBoundingBox());
            }
            if (body.max(n) <= lo || body.min(n) >= hi) {
                continue; // clear of the membrane already
            }
            boolean plus = (body.min(n) + body.max(n)) / 2 >= middle;
            double over = hi - body.min(n) + 0.01;
            double under = lo - body.max(n) - 0.01;
            double shift = plus ? over : under;
            // to the other side where its own has no room: a floor rising at a chicken's middle sank it into the ground,
            // to suffocate (vanilla's collision passes a block a body is already in), and a roof at head height a player
            // (the 1.3.0 review)
            if (!room(level, root, body, n, shift) && room(level, root, body, n, plus ? under : over)) {
                shift = plus ? under : over;
            }
            Vec3 to = root.position().add(n == Direction.Axis.X ? shift : 0, n == Direction.Axis.Y ? shift : 0, n == Direction.Axis.Z ? shift : 0);
            root.teleportTo(to.x, to.y, to.z);
        }
    }

    /** Whether {@code body} moved {@code shift} along {@code n} has room: no block nor hard body in its way. */
    private static boolean room(ServerLevel level, Entity root, AABB body, Direction.Axis n, double shift) {
        AABB moved = body.move(n == Direction.Axis.X ? shift : 0, n == Direction.Axis.Y ? shift : 0, n == Direction.Axis.Z ? shift : 0);
        return level.noCollision(root, moved.deflate(1.0E-5));
    }

    /** A standing face's cells made whole again (a command took one, or one was left while a chunk near was not loaded). */
    static void mend(ServerLevel level, BulkheadFace face) {
        // looked over first, cheaply: only a cell missing a quarter of this face's has the faces near gathered
        boolean[] torn = {false};
        face.cells(cell -> {
            int own = face.quarters(cell);
            torn[0] |= (PlasmaBulkheadBlock.mask(level.getBlockState(cell)) & own) != own;
        });
        if (torn[0]) {
            set(level, face, BulkheadNetwork.raisedNear(level, face.box()), true);
        }
    }

    /**
     * Lowers {@code face}, already struck from its owner's: each of its cells keeps what the faces still standing cover
     * of it, air where none does - only where every owner that could hold it is loaded (see {@link #set}).
     */
    static void lower(ServerLevel level, BulkheadFace face) {
        set(level, face, BulkheadNetwork.raisedNear(level, face.box()), true);
        Vec3 centre = face.centre();
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.6F, 1.5F);
    }

    /** Taken away: the faces it raised come down (save where another face still holds a cell). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) {
            List<BulkheadFace> mine = this.raised();
            java.util.Arrays.fill(this.raised, null);
            for (BulkheadFace face : mine) {
                lower(server, face);
            }
        }
    }

    /**
     * What Jade shows: on or off (or that it is still filling: Jade shows its store itself), how many faces stand at this
     * corner, and what keeps a face of its down.
     */
    @Override
    public void jade(Consumer<Component> lines) {
        this.lines(lines, false);
    }

    @Override
    public void readout(Consumer<Component> lines) {
        this.lines(lines, true);
    }

    private void lines(Consumer<Component> lines, boolean amounts) {
        if (!this.charged()) {
            lines.accept(amounts ? Component.translatable("gui.nooktech.bulkhead_node.charging", percent(this.energy.getAmountAsLong()))
                    : Component.translatable("gui.nooktech.bulkhead_node.filling"));
            return;
        }
        lines.accept(Component.translatable(this.switched ? "gui.nooktech.bulkhead_node.on" : "gui.nooktech.bulkhead_node.off"));
        if (this.heldOff && this.signal) {
            lines.accept(Component.translatable("gui.nooktech.bulkhead_node.held").withColor(TecText.QUIET));
        }
        if (!(this.level instanceof ServerLevel server)) {
            return;
        }
        int standing = 0;
        java.util.Set<String> said = new java.util.HashSet<>();
        for (BulkheadNodeBlockEntity node : BulkheadNetwork.nodesIn(server, this.worldPosition.offset(-BulkheadFace.MAX_SPAN, -BulkheadFace.MAX_SPAN,
                -BulkheadFace.MAX_SPAN), this.worldPosition)) {
            for (int pair = 0; pair < 3; pair++) {
                BulkheadFace face = node.raised[pair];
                if (face != null && face.isCorner(this.worldPosition)) {
                    standing++;
                }
                Look look = node.looks[pair];
                if (look.face() == null || !look.face().isCorner(this.worldPosition)) {
                    continue;
                }
                if (look.why() == Why.BLOCKED && look.blockedAt() != null && look.blockedBy() != null) {
                    BlockPos at = look.blockedAt();
                    if (said.add("b" + at)) {
                        lines.accept(Component.translatable("gui.nooktech.bulkhead_node.blocked", look.blockedBy().getBlock().getName(), at.getX(),
                                at.getY(), at.getZ()).withColor(TecText.WARN));
                    }
                } else if (look.why() == Why.CLAIMED && said.add("c")) {
                    lines.accept(Component.translatable("gui.nooktech.bulkhead_node.claimed").withColor(TecText.WARN));
                }
            }
        }
        lines.accept(Component.translatable("gui.nooktech.bulkhead_node.faces", standing).withColor(TecText.QUIET));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.energy.serialize(output.child("energy"));
        output.putBoolean("switched", this.switched);
        output.putBoolean("signal", this.signal);
        output.putBoolean("signal_changed", this.signalChanged);
        output.putBoolean("held_off", this.heldOff);
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
        int[] faces = new int[9];
        for (int pair = 0; pair < 3; pair++) {
            BulkheadFace face = this.raised[pair];
            faces[pair * 3] = face == null ? 0 : 1;
            faces[pair * 3 + 1] = face == null ? 0 : face.da();
            faces[pair * 3 + 2] = face == null ? 0 : face.db();
        }
        output.putIntArray("raised_faces", faces);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("energy").ifPresent(this.energy::deserialize);
        this.switched = input.getBooleanOr("switched", false);
        this.signal = input.getBooleanOr("signal", false);
        this.signalChanged = input.getBooleanOr("signal_changed", false);
        this.heldOff = input.getBooleanOr("held_off", false);
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        int[] faces = input.getIntArray("raised_faces").orElse(new int[0]);
        for (int pair = 0; pair < 3; pair++) {
            // only a face it could have raised: its sides within reach, a cell between its corners
            boolean kept = faces.length >= pair * 3 + 3 && faces[pair * 3] == 1;
            int da = kept ? faces[pair * 3 + 1] : 0;
            int db = kept ? faces[pair * 3 + 2] : 0;
            boolean fits = da >= 1 && da <= BulkheadFace.MAX_SPAN && db >= 1 && db <= BulkheadFace.MAX_SPAN && !(da == 1 && db == 1);
            this.raised[pair] = kept && fits ? new BulkheadFace(this.worldPosition, pair, da, db) : null;
        }
        this.lookSoon = true;
    }

    /** Its charge into its item when it is taken up, and back when it is set down, as Nookworks' machines keep theirs. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        MachineBlockEntity.keepEnergy(this.energy, components);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        MachineBlockEntity.restoreEnergy(this.energy, components);
    }
}

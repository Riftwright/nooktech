package dev.nooktech.transport;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.shaft.GearboxPlacing;
import dev.nookworks.anchor.WarpAnchors;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.feature.Permission;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.core.dispenser.EquipmentDispenseItemBehavior;
import net.minecraft.core.dispenser.SpawnEggItemBehavior;
import net.minecraft.core.dispenser.SulfurCubeBlockDispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The Coordinate Transporter (座標転送機, the user's name, 2026-12-09): sends what it takes in to up to {@link #TARGETS}
 * coordinates within {@link #RANGE} blocks of it each way, through walls - by warp, as the Item Warps it is made of. At each
 * coordinate an exit opens ({@link TransporterExitBlock}), only where its owner could set a block (claims asked there as a
 * hand's placing asks them), never where a Warp Anchor that is on holds the place (Nookworks' WarpAnchors; an anchor
 * switched on closes an exit already open in its reach). What it sends is its mode's ({@link TransporterMode}):
 * <ul>
 * <li>Energy and liquid: what comes in at its own sides (cables, pipes) goes out of every exit into the cables, pipes and
 * machines against it, shared among them, none lost.</li>
 * <li>Block: a block from its slots set in the exit's own cell, as its owner's hand would set it there, looking toward the
 * exit's facing. Once that block is gone (a Wither's summoning takes the T it was), the exit opens again. Set to work with a
 * signal, each pulse fills every open exit once.</li>
 * <li>Dispenser: each redstone pulse, every open exit does with one item from its slots what a dispenser facing the exit's
 * way would do there - a splash potion let go to break, an arrow shot, water poured.</li>
 * <li>Dropper: what is put into it goes at once into the container each exit faces - no beat, no wait - or, with none
 * there, out of the exit along its facing.</li>
 * </ul>
 * Each coordinate may name what goes to it (its filter, set in the screen): a block coordinate sets only that block, a
 * dispenser or dropper one sends only that item. Only the transporter closes an exit: its coordinate deleted in its
 * screen, or the transporter taken away - and the exit shrinks away. Nothing closes one by hand.
 */
public class CoordinateTransporterBlockEntity extends dev.nooktech.machine.TecMachineBlockEntity {
    public static final int SLOTS = 9;
    public static final int TARGETS = 8;
    /** How far its coordinates may be, each way (x, y and z alike). */
    public static final int RANGE = 64;
    public static final int CAPACITY = 32_000;
    public static final int MAX_INSERT = 4_000;
    /** FE a tick it sends out through its exits at most, all together. */
    public static final int ENERGY_OUT = 4_000;
    public static final int TANK = 8_000;
    /** mB a tick it sends out through its exits at most, all together. */
    public static final int LIQUID_OUT = 1_000;
    /** A block set or an item dispensed: this much power, and {@link #FE_PER_BLOCK_AWAY} more for each block away. */
    public static final int FE_PER_ACTION = 20;
    public static final int FE_PER_BLOCK_AWAY = 4;
    /** Ticks between blocks set in block mode, worked on and on: a Block Placer's beat. */
    public static final int INTERVAL = 4;
    /** Ticks between its looks at its exits: opening those that may open, closing those a Warp Anchor holds. */
    public static final int RECHECK = 10;
    /** Ticks a coordinate its owner may not build at is taken as still not theirs, as the Block Placer keeps it. */
    public static final int PROTECTED_RECHECK = 40;
    /**
     * Ticks between the askings whether an open exit's owner may still build where it stands (land claimed since it opened):
     * each asking sets the cell empty and back for the claim mod to read and posts a place event a logging mod records,
     * so not every two seconds (the 1.3.0 review).
     */
    public static final int OPEN_RECHECK = 200;
    /** Ticks a dropper whose round moved nothing waits before trying again, as a hopper waits: its exits' containers full. */
    public static final int DROP_RETRY = 8;
    /** How deep one dropper's sending may reach through others' before it stops: one that leads back to itself ends here. */
    private static final int MAX_DEPTH = 2;
    private static int depth;
    private static final int[] ALL = {0, 1, 2, 3, 4, 5, 6, 7, 8};

    /** How a coordinate stands now. Not saved: looked at again within {@link #RECHECK} ticks of loading. */
    public enum Status {
        WAITING, OPEN, FILLED, BLOCKED, PROTECTED, ANCHORED, UNLOADED;

        public String key() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** One coordinate: where, from the transporter, and which way its exit faces. */
    public static final class Target {
        private final BlockPos offset;
        private Direction facing;
        private Status status = Status.WAITING;
        private long protectedUntil = Long.MIN_VALUE;
        /**
         * When its open exit's claim was last asked (re-asked every OPEN_RECHECK ticks); not saved, so the first look after
         * loading asks. (Long.MIN_VALUE it was: the game time less it overflowed, and an exit loaded from a save was never
         * asked again - the 1.3.0 review.)
         */
        private long askedAt = -OPEN_RECHECK;

        Target(BlockPos offset, Direction facing) {
            this.offset = offset.immutable();
            this.facing = facing;
        }

        public BlockPos offset() {
            return this.offset;
        }

        public Direction facing() {
            return this.facing;
        }

        public Status status() {
            return this.status;
        }
    }

    /** Why a coordinate could not be added. */
    public enum Refusal {
        NONE, FULL, TOO_FAR, SELF, TWICE
    }

    private TransporterMode mode = TransporterMode.ENERGY;
    private final List<Target> targets = new ArrayList<>();
    private final SimpleContainer filters = new SimpleContainer(TARGETS) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            CoordinateTransporterBlockEntity.this.setChanged();
        }
    };
    private final FluidStacksResourceHandler tank = Tanks.tank(TANK, fluid -> true, true, true, this::setChanged);
    private final ResourceHandler<FluidResource> intakeTank = Tanks.fillOnly(this.tank);
    private final ResourceHandler<FluidResource> exitTank = Tanks.drainOnly(this.tank);
    private boolean powered;
    private boolean pulse;
    private int cooldown;
    /** Its filters match exactly ({@link #exactFilters}), not the item alone. */
    private boolean exactFilters;
    /** Ticks its dropper waits before its next round, after one that moved nothing (DROP_RETRY); not saved. */
    private int dropWait;
    private int cursor;
    /**
     * Its place in the round as it was, put back when a sending through it is called off ({@link #forward}): a sender that
     * tries before it sends - another mod's pipe, asking how much would go - moved the round on with each try, so of two
     * exits one got everything (the review of 2026-12-26).
     */
    private final SnapshotJournal<Integer> cursorJournal = new SnapshotJournal<>() {
        @Override
        protected Integer createSnapshot() {
            return CoordinateTransporterBlockEntity.this.cursor;
        }

        @Override
        protected void revertToSnapshot(Integer snapshot) {
            CoordinateTransporterBlockEntity.this.cursor = snapshot;
        }
    };
    /** For the GameTests and its screen: what it sent last tick, and blocks set and items dispensed since loading. */
    private int sentLast;
    private int actions;

    public CoordinateTransporterBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.COORDINATE_TRANSPORTER.get(), pos, state, SLOTS, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.BLOCK_PLACER; // its own screen (TransporterMenu); the layout only names its slot count to the base
    }

    @Override
    public void openScreen(net.minecraft.world.entity.player.Player player) {
        TransporterMenu.open(player, this);
    }

    // ---- its coordinates

    public TransporterMode mode() {
        return this.mode;
    }

    public List<Target> targets() {
        return List.copyOf(this.targets);
    }

    public SimpleContainer filters() {
        return this.filters;
    }

    public FluidStacksResourceHandler tank() {
        return this.tank;
    }

    public int sentLast() {
        return this.sentLast;
    }

    public int actions() {
        return this.actions;
    }

    /** The cell of coordinate {@code target}. */
    public BlockPos cell(Target target) {
        return this.worldPosition.offset(target.offset);
    }

    /** Whether one of its coordinates is {@code cell}: its exit there is its own. */
    public boolean lists(BlockPos cell) {
        for (Target target : this.targets) {
            if (this.cell(target).equals(cell)) {
                return true;
            }
        }
        return false;
    }

    /** Adds the coordinate {@code offset} from it, its exit facing {@code facing}; why not, or {@link Refusal#NONE}. */
    public Refusal add(BlockPos offset, Direction facing) {
        if (this.targets.size() >= TARGETS) {
            return Refusal.FULL;
        }
        if (Math.abs(offset.getX()) > RANGE || Math.abs(offset.getY()) > RANGE || Math.abs(offset.getZ()) > RANGE) {
            return Refusal.TOO_FAR;
        }
        if (offset.equals(BlockPos.ZERO)) {
            return Refusal.SELF;
        }
        for (Target target : this.targets) {
            if (target.offset.equals(offset)) {
                return Refusal.TWICE;
            }
        }
        this.targets.add(new Target(offset, facing));
        this.setChanged();
        if (this.level instanceof ServerLevel level) {
            this.look(level, this.targets.getLast());
        }
        return Refusal.NONE;
    }

    /**
     * Moves coordinate {@code index} to {@code offset}, its exit facing {@code facing}: the exit closes where it was and opens
     * there, its filter kept (the user, 2026-12-11: 「一度設定した座標の位置を変更できないのもおかしい」). Refused as an added one
     * is: too far, the transporter itself, or where another of its coordinates is.
     */
    public Refusal move(int index, BlockPos offset, Direction facing) {
        if (index < 0 || index >= this.targets.size()) {
            return Refusal.NONE;
        }
        if (Math.abs(offset.getX()) > RANGE || Math.abs(offset.getY()) > RANGE || Math.abs(offset.getZ()) > RANGE) {
            return Refusal.TOO_FAR;
        }
        if (offset.equals(BlockPos.ZERO)) {
            return Refusal.SELF;
        }
        for (int i = 0; i < this.targets.size(); i++) {
            if (i != index && this.targets.get(i).offset.equals(offset)) {
                return Refusal.TWICE;
            }
        }
        Target was = this.targets.get(index);
        Target moved;
        if (was.offset.equals(offset)) {
            was.facing = facing; // only turned
            moved = was;
        } else {
            if (this.level != null) {
                this.closeOwn(this.level, this.cell(was));
            }
            moved = new Target(offset, facing);
            this.targets.set(index, moved);
        }
        this.setChanged();
        if (this.level instanceof ServerLevel level) {
            this.look(level, moved);
        }
        return Refusal.NONE;
    }

    /**
     * A new one's first coordinate, set as it is placed: the cell just before its front, its exit facing on the same way, so
     * its exit is there to see at once (the user, 2026-12-11: 「置いた段階で、デフォルトで機械の直前（+1、0、0）に設定されていて
     * …初めての人も使いやすい」). Not looked at here - its owner is told after its placing - but at its next look, within
     * {@link #RECHECK} ticks.
     */
    public void setFirstCoordinate() {
        if (this.targets.isEmpty()) {
            Direction front = this.front();
            this.targets.add(new Target(BlockPos.ZERO.relative(front), front));
            this.setChanged();
        }
    }

    /** Deletes coordinate {@code index}: its exit closes, and the filters after it move up with their coordinates. */
    public void remove(int index) {
        if (index < 0 || index >= this.targets.size()) {
            return;
        }
        Target target = this.targets.remove(index);
        for (int i = index; i < TARGETS - 1; i++) {
            this.filters.setItem(i, this.filters.getItem(i + 1));
        }
        this.filters.setItem(TARGETS - 1, ItemStack.EMPTY);
        if (this.level != null) {
            this.closeOwn(this.level, this.cell(target));
        }
        this.setChanged();
    }

    /** Which way its front faces: its coordinates and their exits' facings are told from it ({@link MachineFrame}). */
    public Direction front() {
        return MachineFrame.level(dev.nooktech.machine.TecMachineBlock.front(this.getBlockState()));
    }

    /**
     * Turns coordinate {@code index}'s exit to face the next way round from the machine: front, right, back, left, up, down.
     * (Its coordinates are kept as they lie in the world: the machine turned by a Wrench leaves its exits where they stand,
     * told from its new front - the user, 2026-12-10.)
     */
    public void turn(int index) {
        if (index >= 0 && index < this.targets.size()) {
            Target target = this.targets.get(index);
            target.facing = MachineFrame.turned(this.front(), target.facing);
            this.setChanged();
            if (this.level instanceof ServerLevel level) {
                this.look(level, target);
            }
        }
    }

    /** Turns the exit at {@code cell} (a Wrench's click on it), if it is one of its own. */
    public boolean turnAt(BlockPos cell) {
        for (int i = 0; i < this.targets.size(); i++) {
            if (this.cell(this.targets.get(i)).equals(cell)) {
                this.turn(i);
                return true;
            }
        }
        return false;
    }

    public void setMode(TransporterMode mode) {
        if (mode == this.mode) {
            return;
        }
        this.mode = mode;
        this.pulse = false;
        for (Target target : this.targets) {
            if (target.status == Status.FILLED) {
                target.status = Status.WAITING;
            }
        }
        this.setChanged();
        if (this.level instanceof ServerLevel level) {
            level.invalidateCapabilities(this.worldPosition);
            for (Target target : this.targets) {
                this.look(level, target);
            }
        }
    }

    @Override
    public void setRedstoneMode(RedstoneMode mode) {
        super.setRedstoneMode(mode);
        this.pulse = false;
    }

    // ---- its work

    public static void serverTick(Level level, BlockPos pos, BlockState state, CoordinateTransporterBlockEntity transporter) {
        transporter.tick((ServerLevel) level);
    }

    private void tick(ServerLevel level) {
        this.giveBackRetired(level, this.worldPosition);
        boolean now = level.hasNeighborSignal(this.worldPosition);
        if (now && !this.powered && this.byPulse()) {
            this.pulse = true;
        }
        if (now != this.powered) {
            this.powered = now;
            this.setChanged();
        }
        if (Math.floorMod(level.getGameTime() + this.worldPosition.hashCode(), RECHECK) == 0) {
            for (Target target : this.targets) {
                this.look(level, target);
            }
        }
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        this.sentLast = 0;
        TecStatus status = switch (this.mode) {
            case ENERGY -> this.redstoneAllows() ? this.sendEnergy(level) : TecStatus.REDSTONE;
            case LIQUID -> this.redstoneAllows() ? this.sendLiquid(level) : TecStatus.REDSTONE;
            case BLOCK -> this.placeRound(level);
            case DISPENSER -> this.dispenseRound(level);
            case DROPPER -> this.redstoneAllows() ? this.dropRound(level) : TecStatus.REDSTONE;
        };
        this.setStatus(status);
        this.showLamp(level, this.worldPosition);
    }

    /** Whether it works once a redstone pulse: always as a dispenser; as a block setter, when set to work with a signal. */
    public boolean byPulse() {
        return this.mode == TransporterMode.DISPENSER || this.mode == TransporterMode.BLOCK && this.redstone == RedstoneMode.WITH_SIGNAL;
    }

    /** Its open exits' cells, in its coordinates' order. */
    private List<Target> open() {
        List<Target> open = new ArrayList<>();
        for (Target target : this.targets) {
            // an exit whose chunk unloaded since its last look waits: nothing is sent where a chunk would be loaded for it;
            // nor through one gone, closing or held by a Warp Anchor since (looked at only every RECHECK ticks)
            if (target.status == Status.OPEN && this.level != null && this.level.shouldTickBlocksAt(this.cell(target))
                    && this.standsOpen(this.level, this.cell(target))) {
                open.add(target);
            }
        }
        return open;
    }

    /** Whether {@code cell} holds this one's exit, open, and no Warp Anchor that is on holds it. */
    private boolean standsOpen(Level level, BlockPos cell) {
        BlockState there = level.getBlockState(cell);
        return there.getBlock() instanceof TransporterExitBlock && !there.getValue(TransporterExitBlock.CLOSING)
                && level.getBlockEntity(cell) instanceof TransporterExitBlockEntity exit && this.worldPosition.equals(exit.transporter())
                && !WarpAnchors.holds(level, Vec3.atCenterOf(cell));
    }

    /**
     * Looks at coordinate {@code target}: its exit opened where it may open, set to its mode and facing where it is open,
     * closed where a Warp Anchor holds it.
     */
    private void look(ServerLevel level, Target target) {
        BlockPos cell = this.cell(target);
        // a cell whose chunk is loaded but not worked (past the simulation distance) is taken as not loaded: nothing opens
        // or is sent there, as nothing else works there either
        if (!level.isLoaded(cell) || !level.shouldTickBlocksAt(cell)) {
            target.status = Status.UNLOADED;
            return;
        }
        BlockState there = level.getBlockState(cell);
        boolean ours = there.getBlock() instanceof TransporterExitBlock && level.getBlockEntity(cell) instanceof TransporterExitBlockEntity exit
                && this.worldPosition.equals(exit.transporter());
        if (WarpAnchors.holds(level, Vec3.atCenterOf(cell))) {
            if (ours) {
                TransporterExitBlockEntity.close(level, cell);
            }
            target.status = Status.ANCHORED;
            return;
        }
        if (ours) {
            if (there.getValue(TransporterExitBlock.CLOSING)) {
                target.status = Status.WAITING; // shrinking away (a Warp Anchor's, a moment ago): opened again once gone
                return;
            }
            // land claimed since it opened: asked again now and then, closed once its owner may no longer build there
            if (level.getGameTime() - target.askedAt >= OPEN_RECHECK) {
                target.askedAt = level.getGameTime();
                if (!Permission.mayPlace(level, cell, target.facing, Permission.actor(level, this.owner), there)) {
                    TransporterExitBlockEntity.close(level, cell);
                    target.protectedUntil = level.getGameTime() + PROTECTED_RECHECK;
                    target.status = Status.PROTECTED;
                    return;
                }
            }
            if (level.getBlockEntity(cell) instanceof TransporterExitBlockEntity exit && !java.util.Objects.equals(exit.owner(), this.owner)) {
                exit.bind(this.worldPosition, this.owner); // its transporter's owner changed (a Wrench's recovery, say)
            }
            BlockState wanted = there.setValue(TransporterExitBlock.MODE, this.mode).setValue(TransporterExitBlock.FACING, target.facing);
            if (wanted != there) {
                level.invalidateCapabilities(cell);
                level.setBlock(cell, wanted, Block.UPDATE_ALL);
            }
            target.status = Status.OPEN;
            return;
        }
        if (!there.isAir()) {
            target.status = this.mode == TransporterMode.BLOCK && target.status == Status.FILLED ? Status.FILLED : Status.BLOCKED;
            return;
        }
        if (level.getGameTime() < target.protectedUntil) {
            target.status = Status.PROTECTED;
            return;
        }
        BlockState exit = TransporterExitBlock.opening(this.mode, target.facing);
        FakePlayer actor = Permission.actor(level, this.owner);
        if (!Permission.mayPlace(level, cell, target.facing, actor, exit)) {
            target.protectedUntil = level.getGameTime() + PROTECTED_RECHECK;
            target.status = Status.PROTECTED;
            return;
        }
        target.askedAt = level.getGameTime();
        level.setBlock(cell, exit, Block.UPDATE_ALL);
        if (level.getBlockEntity(cell) instanceof TransporterExitBlockEntity opened) {
            opened.bind(this.worldPosition, this.owner);
        }
        target.status = Status.OPEN;
    }

    /** Closes its own exit at {@code cell}, if one of its own stands there. */
    private void closeOwn(Level level, BlockPos cell) {
        // one in a chunk not loaded closes once that chunk loads: it finds itself no longer listed (TransporterExitBlockEntity)
        if (level.isLoaded(cell) && level.getBlockEntity(cell) instanceof TransporterExitBlockEntity exit && this.worldPosition.equals(exit.transporter())) {
            TransporterExitBlockEntity.close(level, cell);
        }
    }

    /** Taken away: every exit it opened closes. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide()) {
            for (Target target : this.targets) {
                this.closeOwn(this.level, this.cell(target));
            }
        }
    }

    /** Power: shared among its open exits, each pushing its share into what is against it (Nookworks' MachineIO). */
    private TecStatus sendEnergy(ServerLevel level) {
        List<Target> open = this.open();
        if (open.isEmpty()) {
            return TecStatus.IDLE;
        }
        int budget = Math.min(ENERGY_OUT, this.energyStored());
        if (budget <= 0) {
            return TecStatus.NO_POWER;
        }
        int sent = 0;
        int start = this.cursor++;
        for (int i = 0; i < open.size() && sent < budget; i++) {
            Target target = open.get(Math.floorMod(start + i, open.size()));
            int share = Math.ceilDiv(budget - sent, open.size() - i);
            SimpleEnergyHandler source = new SimpleEnergyHandler(share, 0, share, share);
            sent += MachineIO.pushEnergy(level, this.cell(target), source, share);
        }
        this.addEnergy(-sent);
        this.sentLast = sent;
        return sent > 0 ? TecStatus.RUNNING : TecStatus.NO_RECEIVER;
    }

    /** Liquid: shared among its open exits, each pouring its share into the pipes, tanks and machines against it. */
    private TecStatus sendLiquid(ServerLevel level) {
        List<Target> open = this.open();
        if (open.isEmpty()) {
            return TecStatus.IDLE;
        }
        FluidResource fluid = this.tank.getResource(0);
        int budget = Math.min(LIQUID_OUT, this.tank.getAmountAsInt(0));
        if (fluid.isEmpty() || budget <= 0) {
            return TecStatus.EMPTY;
        }
        int sent = 0;
        int start = this.cursor++;
        for (int i = 0; i < open.size() && sent < budget; i++) {
            Target target = open.get(Math.floorMod(start + i, open.size()));
            BlockPos cell = this.cell(target);
            int share = Math.ceilDiv(budget - sent, open.size() - i);
            for (Direction side : Direction.values()) {
                if (share <= 0) {
                    break;
                }
                BlockPos next = cell.relative(side);
                if (next.equals(this.worldPosition) || !level.isLoaded(next) || level.getBlockState(next).getBlock() instanceof TransporterExitBlock) {
                    continue;
                }
                ResourceHandler<FluidResource> into = level.getCapability(Capabilities.Fluid.BLOCK, next, side.getOpposite());
                if (into == null || !DrawRights.mayMove(level, cell, level.getBlockEntity(cell), next, level.getBlockEntity(next))) {
                    continue;
                }
                try (Transaction tx = Transaction.openRoot()) {
                    int moved = ResourceHandlerUtil.move(this.tank, into, r -> true, share, tx);
                    tx.commit();
                    sent += moved;
                    share -= moved;
                }
            }
        }
        this.sentLast = sent;
        return sent > 0 ? TecStatus.RUNNING : TecStatus.NO_RECEIVER;
    }

    /** What a block or an item sent to {@code target} costs. */
    public int cost(Target target) {
        BlockPos o = target.offset;
        return FE_PER_ACTION + FE_PER_BLOCK_AWAY * Math.max(Math.abs(o.getX()), Math.max(Math.abs(o.getY()), Math.abs(o.getZ())));
    }

    /**
     * Whether {@code stack} may go to coordinate {@code index}: what its filter names, or anything for none - the item
     * alone, or with {@link #exactFilters} its contents too (a splash potion of Healing, not every splash potion), as a
     * Nookworks sorter's Exact.
     */
    private boolean fits(int index, ItemStack stack) {
        ItemStack filter = this.filters.getItem(index);
        return filter.isEmpty() || (this.exactFilters ? ItemStack.isSameItemSameComponents(filter, stack) : ItemStack.isSameItem(filter, stack));
    }

    /**
     * Whether its filters match exactly - the potion, the enchantments, the wear and the name too - rather than the item
     * alone (the user, 2026-12-11, on the self-review's potions: 「選択できるのがいいと思うよ。種類まで選ぶか、無視するか」).
     */
    public boolean exactFilters() {
        return this.exactFilters;
    }

    public void setExactFilters(boolean exact) {
        this.exactFilters = exact;
        this.setChanged();
    }

    /** Block mode: one block set in each open exit's cell, on a beat or a pulse. */
    private TecStatus placeRound(ServerLevel level) {
        boolean pulsed = this.byPulse();
        if (pulsed ? !this.pulse : !this.redstoneAllows()) {
            return pulsed ? TecStatus.WAITING_PULSE : TecStatus.REDSTONE;
        }
        if (!pulsed && this.cooldown > 0) {
            return this.tecStatus;
        }
        List<Target> open = this.open();
        this.pulse = false;
        if (open.isEmpty()) {
            return TecStatus.IDLE;
        }
        TecStatus status = TecStatus.NOTHING_TO_PLACE;
        for (Target target : open) {
            int index = this.targets.indexOf(target);
            if (this.energyStored() < this.cost(target)) {
                status = TecStatus.NO_POWER;
                break;
            }
            TecStatus placed = this.place(level, index, target);
            if (placed == TecStatus.RUNNING || status == TecStatus.NOTHING_TO_PLACE) {
                status = placed;
            }
        }
        this.cooldown = INTERVAL;
        return status;
    }

    /**
     * Sets a block from its slots in coordinate {@code target}'s cell (its exit giving way), as its owner's hand would set it
     * there looking along the exit's facing, from the first slot whose block can stand there and that its filter lets: so
     * the Block Placer sets one (BlockPlacerBlockEntity), its claims asked the same way.
     */
    private TecStatus place(ServerLevel level, int index, Target target) {
        BlockPos at = this.cell(target);
        Direction facing = target.facing;
        FakePlayer actor = Permission.actor(level, this.owner);
        Vec3 eye = Vec3.atCenterOf(at).relative(facing.getOpposite(), 0.5);
        actor.setPos(eye.x, eye.y - actor.getEyeHeight(), eye.z);
        actor.setYRot(facing.getAxis().isHorizontal() ? facing.toYRot() : 0.0F);
        actor.setXRot(facing == Direction.UP ? -90.0F : facing == Direction.DOWN ? 90.0F : 0.0F);
        actor.setYHeadRot(actor.getYRot());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).relative(facing, 0.5), facing.getOpposite(), at, false);
        if (!(level.getBlockEntity(at) instanceof TransporterExitBlockEntity exit) || !this.worldPosition.equals(exit.transporter())) {
            return TecStatus.CANNOT_PLACE; // its own exit is not there now: nothing set
        }
        TecStatus result = TecStatus.NOTHING_TO_PLACE;
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack held = this.items.get(slot);
            if (!(held.getItem() instanceof BlockItem item) || held.getItem() instanceof SolidBucketItem || !this.fits(index, held)) {
                continue;
            }
            // the exit gives way only while the context is made (it keeps that its cell is replaced), so a bed's head or a
            // door's top set by it never takes another exit's cell
            BlockPlaceContext[] made = new BlockPlaceContext[1];
            TransporterExitBlock.giving(() -> made[0] = new BlockPlaceContext(level, actor, InteractionHand.MAIN_HAND, held.copyWithCount(1), hit));
            BlockPlaceContext context = made[0];
            BlockState stands = item.getBlock().getStateForPlacement(context);
            if (stands == null || !context.getClickedPos().equals(at) || !context.canPlace() || !stands.canSurvive(level, at)
                    || !level.isUnobstructed(stands, at, CollisionContext.placementContext(actor))) {
                result = TecStatus.CANNOT_PLACE;
                continue;
            }
            if (!Permission.mayPlace(level, at, facing, actor, stands)) {
                return TecStatus.FRONT_PROTECTED;
            }
            result = this.set(level, at, facing, actor, held, item, context) ? TecStatus.RUNNING : TecStatus.CANNOT_PLACE;
            if (result == TecStatus.RUNNING) {
                target.status = Status.FILLED;
            }
            return result;
        }
        return result;
    }

    /** Places it, as the Block Placer does: every block it sets kept back, the place event posted, undone if refused. */
    private boolean set(ServerLevel level, BlockPos at, Direction facing, FakePlayer actor, ItemStack stack, BlockItem item, BlockPlaceContext context) {
        actor.setItemInHand(InteractionHand.MAIN_HAND, stack.copyWithCount(1));
        InteractionResult result;
        boolean refused;
        try {
            List<BlockSnapshot> snapshots;
            level.captureBlockSnapshots = true;
            try {
                result = item.place(context);
            } finally {
                level.captureBlockSnapshots = false;
            }
            snapshots = new ArrayList<>(level.capturedBlockSnapshots);
            level.capturedBlockSnapshots.clear();
            actor.setItemInHand(InteractionHand.MAIN_HAND, stack.copyWithCount(1));
            refused = result.consumesAction() && (snapshots.size() > 1 ? EventHooks.onMultiBlockPlace(actor, snapshots, facing)
                    : snapshots.size() == 1 && EventHooks.onBlockPlace(actor, snapshots.getFirst(), facing));
            if (refused) {
                for (BlockSnapshot snapshot : snapshots.reversed()) {
                    level.restoringBlockSnapshots = true;
                    snapshot.restore(dev.nooktech.automation.BlockPlacerBlockEntity.UNDO); // as quietly as it was made
                    level.restoringBlockSnapshots = false;
                }
            } else {
                for (BlockSnapshot snapshot : snapshots) {
                    BlockState was = snapshot.getState();
                    BlockState now = level.getBlockState(snapshot.getPos());
                    now.onPlace(level, snapshot.getPos(), was, false);
                    level.markAndNotifyBlock(snapshot.getPos(), level.getChunkAt(snapshot.getPos()), was, now, snapshot.getFlags(), 512);
                }
            }
        } finally {
            actor.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        if (refused || !result.consumesAction()) {
            return false;
        }
        GearboxPlacing.placed(level, at);
        stack.shrink(1);
        this.addEnergy(-this.costAt(at));
        this.actions++;
        this.setChanged();
        return true;
    }

    private int costAt(BlockPos cell) {
        for (Target target : this.targets) {
            if (this.cell(target).equals(cell)) {
                return this.cost(target);
            }
        }
        return FE_PER_ACTION;
    }

    /** Dispenser mode: each pulse, every open exit does what a dispenser facing its way would do with one item. */
    private TecStatus dispenseRound(ServerLevel level) {
        if (!this.pulse) {
            return TecStatus.WAITING_PULSE;
        }
        this.pulse = false;
        List<Target> open = this.open();
        if (open.isEmpty()) {
            return TecStatus.IDLE;
        }
        TecStatus status = TecStatus.NOTHING_TO_PLACE;
        for (Target target : open) {
            int index = this.targets.indexOf(target);
            if (this.energyStored() < this.cost(target)) {
                return TecStatus.NO_POWER;
            }
            for (int slot = 0; slot < SLOTS; slot++) {
                ItemStack stack = this.items.get(slot);
                if (stack.isEmpty() || !this.fits(index, stack)) {
                    continue;
                }
                Boolean did = this.dispense(level, this.cell(target), target.facing, slot);
                if (did == null) {
                    if (status == TecStatus.NOTHING_TO_PLACE) {
                        status = TecStatus.FRONT_PROTECTED;
                    }
                } else if (did) {
                    this.addEnergy(-this.cost(target));
                    this.actions++;
                    status = TecStatus.RUNNING;
                }
                break;
            }
        }
        this.setChanged();
        return status;
    }

    /**
     * Does with the item in {@code slot} what a dispenser at {@code cell} facing {@code facing} would: the behaviour vanilla
     * (and any mod) gave a dispenser for it, run as a dispenser there - one standing in for it, whose slots take back what
     * the behaviour hands it (a filled bucket), which then goes into this one's slots or out of the exit. Whether it did
     * anything; null where its owner may not reach the cell it faces, and nothing was tried.
     */
    private @Nullable Boolean dispense(ServerLevel level, BlockPos cell, Direction facing, int slot) {
        ItemStack stack = this.items.get(slot);
        ItemStack before = stack.copy();
        BlockState state = Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, facing);
        DispenserBlockEntity stand = new DispenserBlockEntity(cell, state);
        stand.setLevel(level);
        if (this.owner != null) {
            // asked about as its owner, as a dispenser they set down is (Nookworks' DrawRights: a cauldron across a claim's edge)
            stand.setData(DrawRights.PLACED_BY, this.owner);
        }
        // whatever it lets go there is its owner's doing: nothing into a cell they could not reach - another's claim past
        // their own's edge - as Nookworks asks it of a dispenser of theirs for a liquid, here for everything (the placing
        // audit, 2026-12-10: a shulker box was set, a fire lit, an armor stand stood up in the claim; an exit stands only
        // where its owner may build, but faces the cell beside it)
        BlockPos front = cell.relative(facing);
        if (!level.isLoaded(front) || !DrawRights.mayReach(level, cell, stand, front, level.getBlockEntity(front))) {
            return null;
        }
        BlockSource source = new BlockSource(level, cell, state, stand);
        ItemStack rest = method(level, stack).dispense(source, stack);
        this.items.set(slot, rest);
        boolean did = rest != stack || !ItemStack.matches(rest, before) || !stand.isEmpty();
        for (int i = 0; i < stand.getContainerSize(); i++) {
            ItemStack back = stand.getItem(i);
            if (!back.isEmpty()) {
                ItemStack left = this.keep(back);
                if (!left.isEmpty()) {
                    Containers.dropItemStack(level, cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5, left);
                }
            }
        }
        return did;
    }

    /** As DispenserBlock#getDispenseMethod chooses one (it is the dispenser's own, not to be had from here). */
    private static DispenseItemBehavior method(Level level, ItemStack stack) {
        if (!stack.isItemEnabled(level.enabledFeatures())) {
            return new DefaultDispenseItemBehavior();
        }
        DispenseItemBehavior behavior = DispenserBlock.DISPENSER_REGISTRY.get(stack.getItem());
        if (behavior != null) {
            return behavior;
        }
        if (stack.has(DataComponents.EQUIPPABLE)) {
            return EquipmentDispenseItemBehavior.INSTANCE;
        }
        if (stack.is(ItemTags.SULFUR_CUBE_SWALLOWABLE)) {
            return SulfurCubeBlockDispenseItemBehavior.INSTANCE;
        }
        return stack.getItem() instanceof SpawnEggItem && stack.has(DataComponents.ENTITY_DATA) ? SpawnEggItemBehavior.INSTANCE
                : new DefaultDispenseItemBehavior();
    }

    /** Puts {@code stack} in its slots where it fits; what does not fit. */
    private ItemStack keep(ItemStack stack) {
        ItemStack left = stack.copy();
        for (int i = 0; i < SLOTS && !left.isEmpty(); i++) {
            ItemStack in = this.items.get(i);
            if (in.isEmpty()) {
                this.items.set(i, left);
                return ItemStack.EMPTY;
            }
            if (ItemStack.isSameItemSameComponents(in, left)) {
                int room = Math.min(left.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(room);
                left.shrink(room);
            }
        }
        return left;
    }

    /**
     * Dropper mode, each tick: what waits in its slots - what came in while nothing could take it - sent on into the
     * containers its exits face, and out of any exit that faces none, a whole stack a slot at a time.
     */
    private TecStatus dropRound(ServerLevel level) {
        if (this.dropWait > 0) { // its last round moved nothing: each round asks every exit's container for every slot
            this.dropWait--;
            return this.anyItems() ? TecStatus.OUTPUT_BLOCKED : TecStatus.IDLE;
        }
        List<Target> open = this.open();
        if (open.isEmpty()) {
            return TecStatus.IDLE;
        }
        boolean moved = false;
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = this.items.get(slot);
            if (stack.isEmpty()) {
                continue;
            }
            int sent;
            try (Transaction tx = Transaction.openRoot()) {
                sent = this.forward(level, ItemResource.of(stack), stack.getCount(), tx);
                tx.commit();
            }
            if (sent > 0) {
                stack.shrink(sent);
                moved = true;
            }
            if (!stack.isEmpty()) {
                for (int i = 0; i < open.size(); i++) {
                    Target target = open.get(i);
                    int index = this.targets.indexOf(target);
                    BlockPos cell = this.cell(target);
                    if (!this.fits(index, stack) || level.getCapability(Capabilities.Item.BLOCK, cell.relative(target.facing), target.facing.getOpposite()) != null) {
                        continue;
                    }
                    Vec3 out = Vec3.atCenterOf(cell).relative(target.facing, 0.7);
                    Position from = new Vec3(out.x, out.y - (target.facing.getAxis().isHorizontal() ? 0.15625 : 0), out.z);
                    DefaultDispenseItemBehavior.spawnItem(level, stack.copy(), 6, target.facing, from);
                    level.levelEvent(1000, cell, 0);
                    stack.setCount(0);
                    moved = true;
                    break;
                }
            }
        }
        if (moved) {
            this.setChanged();
        } else if (this.anyItems()) {
            this.dropWait = DROP_RETRY;
        }
        return moved ? TecStatus.RUNNING : this.anyItems() ? TecStatus.OUTPUT_BLOCKED : TecStatus.IDLE;
    }

    private boolean anyItems() {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Sends {@code amount} of {@code resource} on into the containers its open exits face (each in turn, from where the last
     * sending that stood left off; only what an exit's filter lets), inside {@code tx}: how much went. Nothing goes into a block its
     * owner's claims keep it from (DrawRights, as Nookworks' pipes ask), and a sending that comes back round to it through
     * other transporters stops after {@link #MAX_DEPTH} of them.
     */
    int forward(Level level, ItemResource resource, int amount, TransactionContext tx) {
        if (this.mode != TransporterMode.DROPPER || !(level instanceof ServerLevel server) || depth >= MAX_DEPTH || !this.redstoneAllows()) {
            return 0;
        }
        List<Target> open = this.open();
        if (open.isEmpty()) {
            return 0;
        }
        ItemStack probe = resource.toStack(1);
        int sent = 0;
        int start = this.cursor;
        depth++;
        try {
            for (int i = 0; i < open.size() && sent < amount; i++) {
                Target target = open.get(Math.floorMod(start + i, open.size()));
                if (!this.fits(this.targets.indexOf(target), probe)) {
                    continue;
                }
                BlockPos cell = this.cell(target);
                BlockPos into = cell.relative(target.facing);
                if (!level.isLoaded(into)) {
                    continue;
                }
                ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, into, target.facing.getOpposite());
                if (handler == null || !DrawRights.mayMove(server, cell, level.getBlockEntity(cell), into, level.getBlockEntity(into))) {
                    continue;
                }
                sent += ResourceHandlerUtil.insertStacking(handler, resource, amount - sent, tx);
            }
        } finally {
            depth--;
        }
        if (sent > 0) {
            this.cursorJournal.updateSnapshots(tx);
            this.cursor++;
        }
        return sent;
    }

    // ---- what it shows to automation

    /** Its intake at every side: power. */
    public SimpleEnergyHandler intakeEnergy() {
        return this.energy();
    }

    /** Its intake at every side: liquid, poured in only. */
    public ResourceHandler<FluidResource> intakeTank() {
        return this.intakeTank;
    }

    /** What its exits give out of its tank to a pipe that pulls. */
    public ResourceHandler<FluidResource> exitTank() {
        return this.exitTank;
    }

    /**
     * Its slots to automation on every side: in dropper mode what comes in goes straight on ({@link #forward}) and only what
     * cannot is kept; in any mode nothing comes out.
     */
    public ResourceHandler<ItemResource> intake(ResourceHandler<ItemResource> slots) {
        return new net.neoforged.neoforge.transfer.DelegatingResourceHandler<>(slots) {
            @Override
            public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
                int sent = CoordinateTransporterBlockEntity.this.level == null ? 0
                        : CoordinateTransporterBlockEntity.this.forward(CoordinateTransporterBlockEntity.this.level, resource, amount, transaction);
                return sent >= amount ? sent : sent + super.insert(index, resource, amount - sent, transaction);
            }

            /** The index-free insert, a vanilla hopper's (VanillaInventoryCodeHooks): forwarded first too, then the slots. */
            @Override
            public int insert(ItemResource resource, int amount, TransactionContext transaction) {
                int sent = CoordinateTransporterBlockEntity.this.level == null ? 0
                        : CoordinateTransporterBlockEntity.this.forward(CoordinateTransporterBlockEntity.this.level, resource, amount, transaction);
                return sent >= amount ? sent : sent + super.insert(resource, amount - sent, transaction);
            }

            @Override
            public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }

            @Override
            public int extract(ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }
        };
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return true;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return ALL;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public int guiEnergyRate() {
        return this.sentLast;
    }

    /** Its liquid goes into its item when it is broken, as a Nookworks machine's does, and is its own again when set down. */
    @Override
    protected void heldFluids(java.util.function.Consumer<net.neoforged.neoforge.fluids.FluidStack> out) {
        super.heldFluids(out);
        out.accept(Tanks.held(this.tank));
    }

    @Override
    protected void restoreFluid(net.neoforged.neoforge.fluids.FluidStack fluid) {
        if (!Tanks.restore(this.tank, fluid)) {
            super.restoreFluid(fluid);
        }
    }

    /** Broken, what its slots hold falls out (its coordinates' exits closing as it goes, preRemoveSideEffects above). */

    // ---- saving

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("mode", TransporterMode.CODEC, this.mode);
        ValueOutput.ValueOutputList list = output.childrenList("coordinates");
        for (Target target : this.targets) {
            ValueOutput entry = list.addChild();
            entry.store("offset", BlockPos.CODEC, target.offset);
            entry.store("facing", Direction.CODEC, target.facing);
            if (target.status == Status.FILLED) {
                entry.putBoolean("filled", true);
            }
        }
        ValueOutput.TypedOutputList<ItemStack> bare = output.list("filters", ItemStack.OPTIONAL_CODEC); // read by 1.3 and before
        for (int i = 0; i < TARGETS; i++) {
            bare.add(this.filters.getItem(i));
        }
        // each with its place: in the bare list, one whose item had left the game was passed over as it was read, and every
        // filter after it moved up a coordinate (the review of 2026-12-14)
        ValueOutput.TypedOutputList<ItemStackWithSlot> filterList = output.list("filters_by_place", ItemStackWithSlot.CODEC);
        for (int i = 0; i < TARGETS; i++) {
            if (!this.filters.getItem(i).isEmpty()) {
                filterList.add(new ItemStackWithSlot(i, this.filters.getItem(i)));
            }
        }
        this.tank.serialize(output.child("tank"));
        output.putBoolean("was_powered", this.powered);
        output.putBoolean("pulse_owed", this.pulse);
        output.putInt("cooldown", this.cooldown);
        output.putBoolean("exact_filters", this.exactFilters);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.mode = input.read("mode", TransporterMode.CODEC).orElse(TransporterMode.ENERGY);
        this.targets.clear();
        for (ValueInput entry : input.childrenListOrEmpty("coordinates")) {
            BlockPos offset = entry.read("offset", BlockPos.CODEC).orElse(null);
            Direction facing = entry.read("facing", Direction.CODEC).orElse(Direction.DOWN);
            if (offset != null && this.targets.size() < TARGETS) {
                Target target = new Target(offset, facing);
                if (entry.getBooleanOr("filled", false)) {
                    target.status = Status.FILLED;
                }
                this.targets.add(target);
            }
        }
        var placed = input.list("filters_by_place", ItemStackWithSlot.CODEC);
        if (placed.isPresent()) {
            for (int i = 0; i < TARGETS; i++) {
                this.filters.setItem(i, ItemStack.EMPTY);
            }
            for (ItemStackWithSlot filter : placed.get()) {
                if (filter.isValidInContainer(TARGETS)) {
                    this.filters.setItem(filter.slot(), filter.stack());
                }
            }
        } else { // a save of 1.3 or before: one after another
            int i = 0;
            for (ItemStack filter : input.listOrEmpty("filters", ItemStack.OPTIONAL_CODEC)) {
                if (i < TARGETS) {
                    this.filters.setItem(i++, filter);
                }
            }
        }
        input.child("tank").ifPresent(this.tank::deserialize);
        this.powered = input.getBooleanOr("was_powered", false);
        this.pulse = input.getBooleanOr("pulse_owed", false);
        this.cooldown = input.getIntOr("cooldown", 0);
        this.exactFilters = input.getBooleanOr("exact_filters", false);
    }

    /** For the GameTests: the coordinate whose cell is {@code cell}, or null. */
    public @Nullable Target at(BlockPos cell) {
        for (Target target : this.targets) {
            if (Objects.equals(this.cell(target), cell)) {
                return target;
            }
        }
        return null;
    }
}

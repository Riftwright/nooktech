package dev.nooktech.power;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.block.EnergyCableBlock;
import dev.nookworks.block.PipeSides;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The Power Meter (電力計): set in a line of Energy Cable, or between a generator and a machine, it passes the power that
 * comes in at its in side (its back, the blue collar) out of its out side (its front, the amber one) and measures it -
 * FE a tick now, and on average over the last second and the last ten - shown lit on its faces, on its screen and in
 * Jade, and read by a comparator on a scale chosen on its screen.
 * <p>
 * It makes and loses nothing: power is taken in only at its in side, into a store of one tick's worth (at most
 * {@link #RATE}), and every tick what it holds goes out of its out side - to the machine there, or shared among the
 * receivers of the cable network there as a generator shares (Nookworks' MachineIO: an even share, then the rest, in a
 * turning order; claims asked as it gives, DrawRights). It is never its own receiver - a network that runs back to its
 * in side takes nothing from it there, as a giver is no receiver of its own power - and a network refused, the power
 * waits in it for the next tick, the line behind it backing up as behind a full machine. A battery's push is not kept
 * but passed straight on as it comes, as a Utility Pole passes one, so the batteries' rule round a network holds beyond
 * it ({@link #in}). Its store goes with it in its item when it is broken, as a machine's does. Its redstone mode can
 * switch the line off.
 */
public class PowerMeterBlockEntity extends TecMachineBlockEntity {
    /** The most FE it passes a tick: what it holds at once. */
    public static final int RATE = 100_000;
    /** A comparator's full signal (15) at these FE a tick, the scale chosen on its screen. */
    public static final int[] SCALES = {100, 1_000, 10_000, 100_000};
    public static final int DEFAULT_SCALE = 1;
    /** The last second's reading, in FE a tick, that earns "High Voltage" to the players near it. */
    public static final int HIGH_VOLTAGE = 10_000;
    /** Ticks it remembers: ten seconds. */
    private static final int HISTORY = 200;
    private static final int SECOND = 20;
    /** How often, at most, clients near it are told its reading for its faces. */
    private static final int SHOW_EVERY = 10;

    private final int[] history = new int[HISTORY];
    private int at;
    private long sumSecond;
    private long sumTen;
    /** FE it passed on last tick. */
    private int now;
    private int scale = DEFAULT_SCALE;
    private int lastSignal;
    /** On the server, the reading it last told clients and when; on a client, the reading it was told (its faces show it). */
    private int shown;
    private long shownAt;

    public PowerMeterBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.POWER_METER.get(), pos, state, 0, RATE, RATE, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.POWER_METER;
    }

    /** Its out side: its front. */
    public Direction outSide() {
        return TecMachineBlock.front(this.getBlockState());
    }

    public Direction inSide() {
        return this.outSide().getOpposite();
    }

    /**
     * Its store as seen from {@code side}: taken into at its in side only; at its out side a handler that takes and gives
     * nothing, there only to be joined to; from any other side, nothing.
     */
    public @Nullable EnergyHandler energy(@Nullable Direction side) {
        return side == null ? null : side == this.inSide() ? this.in : side == this.outSide() ? this.out : null;
    }

    /** What batteries' pushes it passed straight on since its last tick ({@link #passThrough}), counted into its reading then. */
    private int passedThrough;
    /** Whether a battery's push is being passed on through it now: one that comes round back into it takes nothing. */
    private boolean passing;
    /** What it passed through, put back as it was when a transaction that moved power is called off. */
    private final SnapshotJournal<Integer> passedJournal = new SnapshotJournal<>() {
        @Override
        protected Integer createSnapshot() {
            return PowerMeterBlockEntity.this.passedThrough;
        }

        @Override
        protected void revertToSnapshot(Integer snapshot) {
            PowerMeterBlockEntity.this.passedThrough = snapshot;
        }
    };

    /**
     * Its in side: into its store - or a battery's push (BatteryBlockEntity#relaying), passed straight on out of its out
     * side within the battery's own transfer, as a Utility Pole passes one on (PoleNetwork#passOn), so the battery's rule
     * round a network holds where it lands: none of it back into that battery, into another only as far as evens the two
     * out. Kept for its next tick, a push came back into the battery's own input on the line beyond, every tick (the
     * self-check of 2026-11-28).
     */
    private final EnergyHandler in = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return PowerMeterBlockEntity.this.energy().getAmountAsLong();
        }

        @Override
        public long getCapacityAsLong() {
            return PowerMeterBlockEntity.this.energy().getCapacityAsLong();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            PowerMeterBlockEntity meter = PowerMeterBlockEntity.this;
            return BatteryBlockEntity.relaying() != null ? meter.passThrough(amount, transaction) : meter.energy().insert(amount, transaction);
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }
    };

    /**
     * Its out side, as what stands there sees it: it gives out there by its own tick (and by passing a battery's push on),
     * so nothing is put in there and nothing drawn - but a handler is there all the same, as at a generator's or a battery's
     * output, so that a Nookworks Energy Cable laid against it is drawn joined (the cable joins a side with an energy
     * handler: with none there, a cable carrying its power away was drawn short of it, unjoined - the user's find in the
     * guide video's power line, 2026-12-07: 「ちゃんとつながってないケーブル」) and a Utility Pole's foot beside it draws its feed.
     * It never takes power from its own tick: its targets skip its own place.
     */
    private final EnergyHandler out = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return PowerMeterBlockEntity.this.energy().getAmountAsLong();
        }

        @Override
        public long getCapacityAsLong() {
            return PowerMeterBlockEntity.this.energy().getCapacityAsLong();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }
    };

    /**
     * Passes on up to {@code amount} of a battery's push out of its out side, within {@code transaction}, shared as its
     * own tick shares what it holds; what it holds and has passed through since its last tick together no more than
     * {@link #RATE}. Nothing while its redstone mode stops it, or while it is passing one on already. Returns what was taken.
     */
    private int passThrough(int amount, TransactionContext transaction) {
        if (this.passing || !(this.level instanceof ServerLevel server) || !surrounded(server, this.worldPosition) || !this.redstoneAllows()) {
            return 0;
        }
        int room = Math.min(amount, Math.max(0, RATE - this.energyStored() - this.passedThrough));
        if (room <= 0) {
            return 0;
        }
        List<EnergyHandler> targets = this.targets(server);
        if (targets.isEmpty()) {
            return 0;
        }
        this.passing = true;
        try {
            int sent = share(targets, room, server.getGameTime(), (target, each) -> Math.max(0, target.insert(each, transaction)));
            if (sent > 0) {
                this.passedJournal.updateSnapshots(transaction);
                this.passedThrough += sent;
            }
            return sent;
        } finally {
            this.passing = false;
        }
    }

    /**
     * Whether the chunks of all the neighbours of {@code pos} are loaded. Its own tick never asks (a chunk that ticks has its neighbours
     * loaded); a battery's push reaches it in a chunk at the loaded world's rim, where asking the neighbour across the
     * edge for its block or its signal loaded that chunk, every tick (2026-12-14).
     */
    public static boolean surrounded(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (!level.isOutsideBuildHeight(at) && MachineIO.loadedChunk(level, at) == null) {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- readings

    /** FE it passed on last tick. */
    public int now() {
        return this.now;
    }

    /** FE a tick it passed on, on average over the last second. */
    public int lastSecond() {
        return (int) Math.round(this.sumSecond / (double) SECOND);
    }

    /** FE a tick it passed on, on average over the last ten seconds. */
    public int lastTen() {
        return (int) Math.round(this.sumTen / (double) HISTORY);
    }

    /** On a client, its last second's reading as it was told it, for its faces. */
    public int shown() {
        return this.shown;
    }

    public int scale() {
        return this.scale;
    }

    /** A comparator's full signal, in FE a tick, on its scale. */
    public int fullScale() {
        return SCALES[this.scale];
    }

    /** The comparator's signal: its last second's flow on its scale, 1 for any flow at all, 15 at the scale's top or over. */
    public int signal() {
        return signalFor(this.lastSecond(), this.fullScale());
    }

    public static int signalFor(int flow, int full) {
        return flow <= 0 ? 0 : (int) Math.min(15, (15L * flow + full - 1) / full);
    }

    public void setScale(int scale) {
        this.scale = Math.floorMod(scale, SCALES.length);
        this.setChanged();
        if (this.level != null) {
            this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
        }
    }

    /** Its screen's scale button: the next scale. */
    public static final int BUTTON_SCALE = 40;

    @Override
    public boolean pressed(int id) {
        if (id == BUTTON_SCALE) {
            this.setScale(this.scale + 1);
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- passing power on

    public static void serverTick(Level level, BlockPos pos, BlockState state, PowerMeterBlockEntity meter) {
        meter.tick((ServerLevel) level, pos);
    }

    /** What went through since it last counted it to its owner (TecStats#FE_METERED). Not saved: under a second's worth. */
    private long uncounted;

    private void tick(ServerLevel level, BlockPos pos) {
        // what batteries' pushes it passed straight on since its last tick, measured with what it gives of its own
        int moved = this.passedThrough;
        this.passedThrough = 0;
        TecStatus status;
        if (!this.redstoneAllows()) {
            status = TecStatus.REDSTONE;
        } else if (this.energyStored() <= 0) {
            status = moved > 0 ? TecStatus.PASSING : TecStatus.NO_FLOW;
        } else {
            moved += this.passOn(level);
            status = moved > 0 ? TecStatus.PASSING : TecStatus.NO_RECEIVER;
        }
        this.record(moved);
        // what went through counted to its owner, a second's worth at a time: in whole MFE, what is under one kept for them
        this.uncounted += moved;
        if (this.uncounted > 0 && level.getGameTime() % SECOND == 0) {
            dev.nooktech.advancement.TecStats.metered(level, this.owner(), this.uncounted);
            this.uncounted = 0;
        }
        this.setStatus(status);
        int signal = this.signal();
        if (signal != this.lastSignal) {
            this.lastSignal = signal;
            level.updateNeighbourForOutputSignal(pos, this.getBlockState().getBlock());
        }
        int reading = this.lastSecond();
        if (reading >= HIGH_VOLTAGE && level.getGameTime() % SECOND == 0) {
            TecTriggers.didNear(level, pos, TecTriggers.HIGH_VOLTAGE);
        }
        if (reading != this.shown && level.getGameTime() - this.shownAt >= SHOW_EVERY) {
            this.shown = reading;
            this.shownAt = level.getGameTime();
            level.sendBlockUpdated(pos, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Remembers {@code moved} as this tick's flow, the oldest tick let go. */
    private void record(int moved) {
        int old = this.history[this.at];
        int secondOld = this.history[Math.floorMod(this.at - SECOND, HISTORY)];
        this.history[this.at] = moved;
        this.sumTen += moved - old;
        this.sumSecond += moved - secondOld;
        this.at = (this.at + 1) % HISTORY;
        this.now = moved;
    }

    /** Gives what it holds out of its out side; what was taken. */
    private int passOn(ServerLevel level) {
        List<EnergyHandler> targets = this.targets(level);
        if (targets.isEmpty()) {
            return 0;
        }
        int sent = share(targets, this.energyStored(), level.getGameTime(), PowerMeterBlockEntity::give);
        this.addEnergy(-sent);
        return sent;
    }

    /** What gives {@code amount} to a target, returning what it took. */
    @FunctionalInterface
    private interface Giving {
        int give(EnergyHandler target, int amount);
    }

    /**
     * Shares {@code budget} among {@code targets} by {@code giving}: an even share to each, starting further along each
     * tick, then the rest to whoever still takes it. Returns what was taken.
     */
    private static int share(List<EnergyHandler> targets, int budget, long now, Giving giving) {
        int sent = 0;
        int start = (int) Math.floorMod(now, (long) targets.size());
        int share = Math.max(1, budget / targets.size());
        for (int i = 0; i < targets.size() && sent < budget; i++) {
            sent += giving.give(targets.get((start + i) % targets.size()), Math.min(share, budget - sent));
        }
        for (int i = 0; i < targets.size() && sent < budget; i++) {
            sent += giving.give(targets.get((start + i) % targets.size()), budget - sent);
        }
        return sent;
    }

    /**
     * What takes power at its out side: the machine there, or the receivers of the Energy Cable network there (not
     * itself, should the network run back to its in side), each as claims let it give to them.
     */
    private List<EnergyHandler> targets(ServerLevel level) {
        Direction out = this.outSide();
        BlockPos next = this.worldPosition.relative(out);
        BlockState there = level.getBlockState(next);
        List<EnergyHandler> targets = new ArrayList<>();
        if (there.getBlock() instanceof EnergyCableBlock) {
            if (PipeSides.isOff(there, out.getOpposite())) {
                return targets;
            }
            Set<EnergyHandler> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            for (MachineIO.Receiver receiver : MachineIO.receivers(level, next)) {
                if (receiver.pos().equals(this.worldPosition)) {
                    continue;
                }
                EnergyHandler handler = MachineIO.handlerOf(level, receiver, this.worldPosition, this);
                if (handler != null && seen.add(handler)) {
                    targets.add(handler);
                }
            }
            return targets;
        }
        EnergyHandler handler = level.getCapability(Capabilities.Energy.BLOCK, next, out.getOpposite());
        if (handler != null && DrawRights.mayMove(level, this.worldPosition, this, next, level.getBlockEntity(next))) {
            targets.add(handler);
        }
        return targets;
    }

    private static int give(EnergyHandler target, int amount) {
        if (amount <= 0) {
            return 0;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int taken = target.insert(amount, tx);
            tx.commit();
            return Math.max(0, taken);
        }
    }

    // ---------------------------------------------------------------- its screen, Jade and clients

    /** No store shown on its screen: what it holds is only ever a tick's worth on its way. */
    @Override
    public int guiEnergyCapacity() {
        return 0;
    }

    @Override
    public int guiEnergyRate() {
        return this.now;
    }

    /** Its readings as its screen is sent them: the last second's, the last ten seconds', and its scale. */
    @Override
    public int guiExtra() {
        return this.lastSecond();
    }

    @Override
    public int guiProgress() {
        return this.lastTen();
    }

    @Override
    public int guiLevel() {
        return this.scale;
    }

    /** Its status, then its readings, as Jade shows them. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        lines.accept(Component.translatable("gui.nooktech.power_meter.jade", TecText.number(this.now), TecText.number(this.lastSecond()),
                TecText.number(this.lastTen())).withColor(TecText.QUIET));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("comparator_scale", this.scale);
        output.putInt("flow_second", this.lastSecond());
        output.putInt("flow_ten", this.lastTen());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.scale = Math.floorMod(input.getIntOr("comparator_scale", DEFAULT_SCALE), SCALES.length);
        // a client's packet is read here too (getUpdateTag): its reading, for its faces
        this.shown = input.getIntOr("reading", 0);
        // its reading goes on from where it was saved: begun at nothing, its comparator fell to 1 and climbed back over a
        // second each time its chunk was loaded, and tripped what was set to a low flow (the review of 2026-12-14)
        input.getInt("flow_second").map(flow -> Math.clamp(flow, 0, RATE)).ifPresent(flow -> {
            // its ten seconds' reading goes on too: the nine seconds before the last are given what makes it, with the
            // last second's. All ten given the last second's, a line that had run one second of the ten read ten times
            // its ten seconds' flow on its screen until ten more had passed (the review of 2026-12-26). A save from
            // before that was kept: the last second's all through, as it was read then.
            int ten = Math.clamp(input.getIntOr("flow_ten", flow), 0, RATE);
            int before = Math.clamp(Math.round(((long) ten * HISTORY - (long) flow * SECOND) / (double) (HISTORY - SECOND)), 0, RATE);
            java.util.Arrays.fill(this.history, 0, HISTORY - SECOND, before);
            java.util.Arrays.fill(this.history, HISTORY - SECOND, HISTORY, flow);
            // each reading is a rounded one: where the last second's, rounded up, alone comes to a FE more than the ten
            // seconds', rounded down, has room for (5 FE/t for 19 ticks reads 5 and 0), its oldest tick is given that
            // much less - both read as they were saved, and the meter saves again what it was loaded from
            long over = (long) flow * SECOND - ((long) ten * HISTORY + HISTORY / 2 - 1);
            if (before == 0 && over > 0 && over <= SECOND / 2) {
                this.history[HISTORY - SECOND] -= (int) Math.min(over, this.history[HISTORY - SECOND]);
            }
            this.at = 0;
            this.sumSecond = 0;
            this.sumTen = 0;
            for (int tick = 0; tick < HISTORY; tick++) {
                this.sumTen += this.history[tick];
                if (tick >= HISTORY - SECOND) {
                    this.sumSecond += this.history[tick];
                }
            }
            this.lastSignal = signalFor(flow, this.fullScale());
        });
    }

    /** A client is told only its last second's reading, for its faces. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("reading", this.lastSecond());
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        this.shown = input.getIntOr("reading", 0);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

package dev.nooktech.power;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.block.EnergyCableBlock;
import dev.nookworks.block.PipeSides;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A battery: zinc-air cells in a steel cabinet, a billion FE in one block, two billion in the two-high one (DECISIONS:
 * at the edge of what is real). Each face takes power in, gives it out, or neither (BatteryBlock's face properties,
 * set with the Wrench); what it gives it pushes each tick into what its output faces touch, as Nookworks' Generator
 * pushes: an even share to each, then the rest, to the machines a cable there reaches and to a machine set against the
 * face - none to its own faces, and none where a claim keeps its power from going (Nookworks' DrawRights, as the
 * Generator asks). In and out are each held to its rate a tick. Broken, it keeps its charge in its item (Nookworks'
 * machine base); it is a keeper, so a bare hand takes it up and no explosion breaks it.
 * <p>
 * Batteries on one cable line do not hand power back and forth: one battery's push reaches another's input only to even
 * them out - a fuller battery tops up an emptier one until both are as full, and no further - while a generator's
 * charges each as it has room, and a battery set face to face against another charges it outright, as built. On a
 * Utility Pole line the same: a pole passes a battery's push straight on along its line, under this rule, rather than
 * keep it for the line's next turn (PoleNetwork#passOn).
 */
public class BatteryBlockEntity extends TecMachineBlockEntity {
    public static final int CAPACITY = 1_000_000_000;
    public static final int RATE = 4_000;
    public static final int LARGE_CAPACITY = 2_000_000_000;
    public static final int LARGE_RATE = 8_000;
    /** The least a receiver is sent at once, as Nookworks' Generator sends (MachineIO's MIN_SHARE). */
    private static final int MIN_SHARE = 50;

    /**
     * The battery whose push is being given round a cable network right now, so a battery's input reached that way takes
     * from it only to even the two out, and a battery's own input takes nothing (a Large Battery's other half on the same
     * line). Server thread only, set and put back round each insert, as Nookworks' cable's own "inserting" flag is.
     */
    private static @Nullable BatteryBlockEntity relaying;

    /**
     * The battery whose push round a network is being put in right now, or null when what is put in is no battery's
     * push (a generator's, a line's): a Utility Pole asks it, to pass a battery's push straight on along its line while
     * this rule still holds, as a cable passes it on - kept in the pole for the line's next turn, it came back into the
     * battery that pushed it.
     */
    public static @Nullable BatteryBlockEntity relaying() {
        return relaying;
    }

    private final int rate;
    private int takenIn;
    private int givenOut;
    private int lastIn;
    private int lastOut;
    private long lastTick = -1;
    /** What a comparator was last told, so it is told again only when that changes (Nookworks' Copper Tank's way). */
    private int lastSignal = -1;
    /**
     * Where its push comes from: its store, through no face's rule but its rate a tick; and what every output face shows,
     * as {@link #in} every input face, one each - so a network reaching a battery by two faces finds the one battery (made
     * anew at every asking until the 2026-12-04 review, it was offered twice its share).
     */
    private final BatteryFace out = new BatteryFace(this, FaceMode.OUTPUT);
    private final BatteryFace in = new BatteryFace(this, FaceMode.INPUT);
    /** This tick's flow in and out, put back as it was when a transaction that moved power is called off. */
    private final SnapshotJournal<int[]> flow = new SnapshotJournal<>() {
        @Override
        protected int[] createSnapshot() {
            return new int[] {BatteryBlockEntity.this.takenIn, BatteryBlockEntity.this.givenOut};
        }

        @Override
        protected void revertToSnapshot(int[] snapshot) {
            BatteryBlockEntity.this.takenIn = snapshot[0];
            BatteryBlockEntity.this.givenOut = snapshot[1];
        }
    };

    public BatteryBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, state.getBlock() instanceof LargeBatteryBlock);
    }

    private BatteryBlockEntity(BlockPos pos, BlockState state, boolean large) {
        super(TecBlockEntities.BATTERY.get(), pos, state, 0, large ? LARGE_CAPACITY : CAPACITY, large ? LARGE_RATE : RATE,
                large ? LARGE_RATE : RATE);
        this.rate = large ? LARGE_RATE : RATE;
    }

    @Override
    public TecLayout layout() {
        return TecLayout.BATTERY;
    }

    public int rate() {
        return this.rate;
    }

    /** What it took in last tick, and gave out (for the screen, Jade and tests). */
    public int lastIn() {
        return this.lastIn;
    }

    public int lastOut() {
        return this.lastOut;
    }

    /** A new tick: last tick's flow kept for the screen, the allowances renewed. */
    private void roll(Level level) {
        long now = level.getGameTime();
        if (now != this.lastTick) {
            this.lastTick = now;
            this.lastIn = this.takenIn;
            this.lastOut = this.givenOut;
            this.takenIn = 0;
            this.givenOut = 0;
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BatteryBlockEntity battery) {
        battery.roll(level);
        if (!(state.getBlock() instanceof BatteryBlock block)) {
            return;
        }
        if (battery.redstoneAllows()) {
            battery.pushOut((ServerLevel) level, block, state, pos);
        }
        long stored = battery.energy.getAmountAsLong();
        long capacity = battery.energy.getCapacityAsLong();
        block.showCharge(level, pos, BatteryBlock.segments(stored, capacity));
        int signal = battery.comparatorSignal();
        if (signal != battery.lastSignal) {
            battery.lastSignal = signal;
            for (BlockPos part : block.blocks(state, pos)) {
                level.updateNeighbourForOutputSignal(part, block);
            }
        }
        battery.setStatus(battery.lastIn > battery.lastOut ? TecStatus.CHARGING : battery.lastOut > battery.lastIn ? TecStatus.DISCHARGING
                : battery.lastIn > 0 ? TecStatus.PASSING : stored >= capacity ? TecStatus.FULL
                : !battery.redstoneAllows() ? TecStatus.REDSTONE : stored <= 0 ? TecStatus.EMPTY : TecStatus.HOLDING);
    }

    /**
     * What Jade shows of it: its status line, and while its charge rises or falls, how long until it is full or empty at
     * the rate it moved last tick, a quiet line under it - its screen's own line on hover (TecText#chargeTime), so the
     * two cannot come to differ.
     */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        Component until = TecText.chargeTime(this.energy.getAmountAsLong(), this.energy.getCapacityAsLong(), this.lastIn - this.lastOut);
        if (until != null) {
            lines.accept(until.copy().withColor(TecText.QUIET));
        }
    }

    /**
     * What a comparator reads from it, as from Nookworks' tanks: nothing when empty, at least one with any charge in it,
     * fifteen full.
     */
    public int comparatorSignal() {
        long stored = this.energy.getAmountAsLong();
        return stored <= 0 ? 0 : 1 + (int) (14L * stored / Math.max(1L, this.energy.getCapacityAsLong()));
    }

    /**
     * Whether its redstone mode lets it give out now: a Large Battery is one machine two blocks high, so a signal beside
     * either half counts, as at Nookworks' two-block Repair Box.
     */
    @Override
    protected boolean redstoneAllows() {
        if (this.level == null) {
            return false;
        }
        boolean powered = this.level.hasNeighborSignal(this.worldPosition)
                || this.getBlockState().getBlock() instanceof LargeBatteryBlock && this.level.hasNeighborSignal(this.worldPosition.above());
        return this.redstoneMode().allows(powered);
    }

    /** A receiver of its push, and whether it was reached round a network (another battery's input only evens them out). */
    private record Target(EnergyHandler handler, boolean round) {}

    /**
     * Pushes what it may this tick out of its output faces, as Nookworks' Generator pushes (MachineIO#pushEnergy), but
     * face by face: through a Nookworks cable against an output face, to every machine its network reaches; to a machine
     * set against one, straight in. Each receiver is asked of claims with this battery as the giver - a cable a stranger
     * laid against it carries none of it to them - and the battery's own faces are left out.
     */
    private void pushOut(ServerLevel level, BatteryBlock block, BlockState state, BlockPos pos) {
        int budget = Math.min(this.rate - this.givenOut, (int) Math.min(Integer.MAX_VALUE, this.energy.getAmountAsLong()));
        if (budget <= 0) {
            return;
        }
        List<BlockPos> own = block.blocks(state, pos);
        List<Target> targets = new ArrayList<>();
        Set<EnergyHandler> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Direction face : Direction.values()) {
            for (BlockPos from : block.faceBlocks(state, pos, face)) {
                // each block's own terminal: a Large Battery's halves set a side apart
                BlockState half = from.equals(pos) ? state : level.getBlockState(from);
                if (BatteryBlock.mode(half, face) != FaceMode.OUTPUT) {
                    continue;
                }
                BlockPos at = from.relative(face);
                LevelChunk chunk = MachineIO.loadedChunk(level, at);
                if (chunk == null) {
                    continue;
                }
                BlockState there = chunk.getBlockState(at);
                if (there.getBlock() instanceof EnergyCableBlock) {
                    if (PipeSides.isOff(there, face.getOpposite())) {
                        continue;
                    }
                    for (MachineIO.Receiver receiver : MachineIO.receivers(level, at)) {
                        if (!own.contains(receiver.pos())) {
                            add(targets, seen, MachineIO.handlerOf(level, receiver, from, this), true);
                        }
                    }
                } else if (!there.isAir() && !own.contains(at)) {
                    // a machine against the face, as the Generator's reach finds one; another mod's conduit is a network
                    // of its own, and a battery against it is charged outright (set so on purpose)
                    add(targets, seen, MachineIO.handlerOf(level, new MachineIO.Receiver(at.immutable(), List.of(face.getOpposite())), from, this),
                            !(there.getBlock() instanceof BatteryBlock));
                }
            }
        }
        this.share(level, targets, budget);
    }

    private static void add(List<Target> targets, Set<EnergyHandler> seen, @Nullable EnergyHandler handler, boolean round) {
        // one store reached through two blocks or sides (a Recycler cabled at its body and its intake) takes one share
        if (handler != null && seen.add(handler)) {
            targets.add(new Target(handler, round));
        }
    }

    /**
     * Sends {@code budget} among {@code targets} as Nookworks' Generator shares its own (MachineIO#share): an even share
     * to as many as get {@link #MIN_SHARE} or more, starting further along each tick, then the rest to whoever still
     * takes it; never to one that is full.
     */
    private void share(ServerLevel level, List<Target> targets, int budget) {
        List<Target> hungry = new ArrayList<>(targets.size());
        for (Target target : targets) {
            EnergyHandler handler = target.handler();
            // one that tells of no room at all (another mod's cable keeping nothing) may take power all the same
            if (handler.getCapacityAsLong() <= 0 || handler.getAmountAsLong() < handler.getCapacityAsLong()) {
                hungry.add(target);
            }
        }
        if (hungry.isEmpty()) {
            return;
        }
        Collections.rotate(hungry, -Math.floorMod(level.getGameTime() + this.worldPosition.hashCode(), hungry.size()));
        int sent = 0;
        int reach = Math.max(1, Math.min(hungry.size(), budget / MIN_SHARE));
        int each = budget / reach;
        for (int i = 0; i < reach && sent < budget; i++) {
            sent += this.give(hungry.get(i), Math.min(each, budget - sent));
        }
        for (Target target : hungry) {
            if (sent >= budget) {
                break;
            }
            sent += this.give(target, budget - sent);
        }
    }

    private int give(Target target, int amount) {
        BatteryBlockEntity before = relaying;
        relaying = target.round() ? this : null;
        try {
            return MachineIO.transfer(this.out, target.handler(), amount);
        } finally {
            relaying = before;
        }
    }

    /**
     * What this battery may take from {@code from}, a battery whose push reached it round a network: as much as evens the
     * two out (each as full as the other, by its own capacity), and nothing from one no fuller than itself.
     */
    private long evenWith(BatteryBlockEntity from) {
        long theirs = from.energy.getAmountAsLong();
        long theirCapacity = from.energy.getCapacityAsLong();
        long mine = this.energy.getAmountAsLong();
        long myCapacity = this.energy.getCapacityAsLong();
        // (theirs - x) / theirCapacity = (mine + x) / myCapacity; at most 2e9 x 2e9, within a long
        return Math.max(0, (theirs * myCapacity - mine * theirCapacity) / (theirCapacity + myCapacity));
    }

    /** The battery as the face {@code face} shows it to others: in only, out only, or nothing. */
    public @Nullable EnergyHandler face(@Nullable Direction face) {
        return this.face(this.getBlockState(), face);
    }

    /**
     * The battery as the face {@code face} of its block {@code asked} shows it: a Large Battery's upper half by its own
     * terminals, its sides set apart from the lower's.
     */
    public @Nullable EnergyHandler face(BlockState asked, @Nullable Direction face) {
        if (asked.getBlock() instanceof LargeBatteryBlock) {
            // a Large Battery's two halves are one store: asked of no face, its lower half answers, so a meter going round
            // both counts it once; the faces where its halves meet are no terminals
            boolean upper = asked.getValue(LargeBatteryBlock.HALF) == DoubleBlockHalf.UPPER;
            if (face == null ? upper : face == (upper ? Direction.DOWN : Direction.UP)) {
                return null;
            }
        }
        FaceMode mode = face == null ? FaceMode.INPUT : BatteryBlock.mode(asked, face);
        return mode == FaceMode.OFF ? null : mode == FaceMode.INPUT ? this.in : this.out;
    }

    @Override
    public int guiEnergyRate() {
        return this.lastIn - this.lastOut;
    }

    /** What it gave out last tick: with {@link #guiEnergyRate} its screen shows both ways when power passes through. */
    @Override
    public int guiExtra() {
        return this.lastOut;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return false;
    }

    /** One face's view of the store: its own direction only, at the battery's rate a tick. */
    static final class BatteryFace implements EnergyHandler {
        final BatteryBlockEntity battery;
        private final FaceMode mode;

        BatteryFace(BatteryBlockEntity battery, FaceMode mode) {
            this.battery = battery;
            this.mode = mode;
        }

        @Override
        public long getAmountAsLong() {
            return this.battery.energy.getAmountAsLong();
        }

        @Override
        public long getCapacityAsLong() {
            return this.battery.energy.getCapacityAsLong();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            BatteryBlockEntity from = relaying;
            // a battery taken away gives and takes nothing, to whatever kept hold of its face (another mod's cable)
            if (this.mode != FaceMode.INPUT || this.battery.level == null || this.battery.isRemoved() || from == this.battery) {
                return 0;
            }
            this.battery.roll(this.battery.level);
            long room = Math.min(amount, this.battery.rate - this.battery.takenIn);
            if (from != null) {
                room = Math.min(room, this.battery.evenWith(from));
            }
            if (room <= 0) {
                return 0;
            }
            int put = this.battery.energy.insert((int) room, transaction);
            if (put > 0) {
                this.battery.flow.updateSnapshots(transaction);
                this.battery.takenIn += put;
            }
            return put;
        }

        /**
         * Drawn at an output face, up to its rate a tick - none while its redstone mode stops it, as it pushes none then:
         * a machine pulling from it (another mod's, a cable that pulls) still drew it dry (the self-check of 2026-11-28).
         */
        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (this.mode != FaceMode.OUTPUT || this.battery.level == null || this.battery.isRemoved() || !this.battery.redstoneAllows()) {
                return 0;
            }
            this.battery.roll(this.battery.level);
            int room = Math.min(amount, this.battery.rate - this.battery.givenOut);
            if (room <= 0) {
                return 0;
            }
            int taken = this.battery.energy.extract(room, transaction);
            if (taken > 0) {
                this.battery.flow.updateSnapshots(transaction);
                this.battery.givenOut += taken;
            }
            return taken;
        }
    }
}

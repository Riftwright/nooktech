package dev.nooktech.wire;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A line of Utility Poles: the poles joined by wires, and stacked on one another, as one network, as Nookworks' Energy
 * Cables are one (its MachineIO). What any pole of it takes in - at its sides, from a generator or a cable beside it, or
 * at its foot, from what it stands on - goes out that tick to what the line's poles stand on (a machine, a cable, a
 * battery) and to what stands beside the foot of a stack (a machine, a battery, a Nookworks cable's network:
 * UtilityPoleBlockEntity#beside), an even share to each and then the rest, as a Generator shares, up to
 * {@link UtilityPoleBlockEntity#RATE} at each pole. A pole keeps no more than a tick's worth, so a line carries its whole
 * rate however long it is: poles that passed on half their difference to the next each tick gave a far pole a third of
 * it ten poles along.
 * <p>
 * What came in at a face of a pole does not go back out of that face - it came from there, as Nookworks' cable leaves
 * out the block that sends into it: what came up its foot not back down it, what a cable beside it brought in not back
 * into that cable (each face's own store: UtilityPoleBlockEntity#store) - so a pole standing on, or beside, a powered
 * cable feeds the rest of the line, the machines beside its own foot among them, and is not handed back its own; a
 * generator's cable beside one pole feeds, along the wires, the cable beside another. And while a line gives out, none of
 * its own poles takes any of it in again (a cable under, or beside, two of its poles would hand it round), as Nookworks'
 * cable's own {@code inserting} keeps another mod's conduit from sending it back.
 * <p>
 * A battery's push is not kept for the line's turn but passed straight on, within the battery's own transfer, as a cable
 * passes it ({@link #passOn}): a battery's rule round a network - none of its push back into itself, into another battery
 * only as far as evens the two out - holds only while its push is being put in, and kept in a pole it came back down the
 * pole on that battery's own input, or two batteries' pushes went into each other, which filled their intakes and kept a
 * generator's power out of the line.
 * <p>
 * Walked from a pole and kept, every pole of it holding the walk, until a wire is tied or cut there, a pole is set down
 * or taken away, a pole's chunk loads or unloads, or a second or two at most (MachineIO's KEEP: what changed without a
 * word is found then); read only through chunks that are loaded already, never loading or holding one. Poles of two
 * owners are one line only where claims let power go both ways between them (Nookworks' DrawRights), and what a pole
 * gives out below is asked of claims as a Generator's power is (MachineIO.handlerOf, the pole giving it).
 */
public final class PoleNetwork {
    /**
     * Poles a line is followed through at most, as far as Nookworks' cables are by default: poles as they stand, a column
     * of them stacked tall one (each pole set down is three blocks of it).
     */
    public static final int REACH = 512;
    /** The least a walk is trusted with nothing said to change it (MachineIO's KEEP). */
    private static final int KEEP = 20;
    /** The least a pole is sent at once, as a Generator sends (MachineIO's MIN_SHARE). */
    private static final int MIN_SHARE = 50;

    /**
     * The lines whose power is being given out right now: their own poles take none of it in. More than one when a
     * battery's push passed on along one line reaches a pole of another through a cable, and that one passes it on too.
     * Server thread only.
     */
    private static final Set<PoleNetwork> DELIVERING = Collections.newSetFromMap(new IdentityHashMap<>());

    private final List<BlockPos> poles;
    private final int columns;
    private final boolean cut;
    private final long until;
    private boolean stale;
    private long servedAt = Long.MIN_VALUE;
    private int carried;
    /** Its poles loaded and still its own, as found this tick ({@link #members}). */
    private List<UtilityPoleBlockEntity> members = List.of();
    private long membersAt = Long.MIN_VALUE;
    /** What a battery's push passed on along it may reach at each of its poles, as found this tick ({@link #reachable}). */
    private List<Reach> reachable = List.of();
    private long reachableAt = Long.MIN_VALUE;

    private PoleNetwork(List<BlockPos> poles, int columns, boolean cut, long until) {
        this.poles = poles;
        this.columns = columns;
        this.cut = cut;
        this.until = until;
    }

    /** The poles walked, block by block, the first the one it was walked from. */
    public List<BlockPos> poles() {
        return this.poles;
    }

    /** How many pole blocks it is, each block of a column counted. */
    public int size() {
        return this.poles.size();
    }

    /** How many poles it is as they stand: a column stacked tall is one pole, as a player sees it. */
    public int columns() {
        return this.columns;
    }

    /** Whether the walk stopped at the edge of the loaded world (or the reach), so there may be more of the line. */
    public boolean cut() {
        return this.cut;
    }

    /** What it gave out, all its poles together, when it last gave. */
    public int carried() {
        return this.carried;
    }

    boolean fresh(long now) {
        return !this.stale && now < this.until;
    }

    /** Something on it changed: walked again by the next of its poles that ticks. */
    void forget() {
        this.stale = true;
    }

    /** Whether {@code network} is giving out right now, so its own poles take nothing in. */
    static boolean delivering(PoleNetwork network) {
        return DELIVERING.contains(network);
    }

    /**
     * Its poles that are loaded and still its own, found once a tick: the line gives out once a tick, and a battery's
     * push is passed on along it every tick it pushes.
     */
    private List<UtilityPoleBlockEntity> members(ServerLevel level) {
        long now = level.getGameTime();
        if (this.membersAt != now) {
            this.membersAt = now;
            List<UtilityPoleBlockEntity> found = new ArrayList<>(this.poles.size());
            for (BlockPos pos : this.poles) {
                UtilityPoleBlockEntity pole = loaded(level, pos);
                if (pole != null && pole.network == this) {
                    found.add(pole);
                }
            }
            this.members = found;
        }
        return this.members;
    }

    /**
     * Something changed at {@code pos} - a pole set down or taken away there, a wire tied to it or cut: the lines of the
     * poles there and over and under it are walked again (a pole set on another joins its line).
     */
    public static void changed(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        for (BlockPos at : List.of(pos, pos.above(), pos.below())) {
            LevelChunk chunk = MachineIO.loadedChunk(server, at);
            if (chunk != null && chunk.getBlockEntity(at) instanceof UtilityPoleBlockEntity pole && pole.network != null) {
                pole.network.forget();
            }
        }
    }

    /**
     * The line of the pole at {@code start}, walked now: along each wire that both its poles list, and up and down a pole
     * stacked tall, through loaded chunks only. Every pole walked is told it is this line's.
     */
    static PoleNetwork walk(ServerLevel level, BlockPos start) {
        List<BlockPos> found = new ArrayList<>();
        List<UtilityPoleBlockEntity> members = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Set<Long> columns = new HashSet<>();
        ArrayDeque<UtilityPoleBlockEntity> next = new ArrayDeque<>();
        boolean cut = false;
        UtilityPoleBlockEntity first = loaded(level, start);
        if (first != null) {
            seen.add(start.immutable());
            next.add(first);
        }
        while (!next.isEmpty()) {
            UtilityPoleBlockEntity pole = next.poll();
            BlockPos pos = pole.getBlockPos();
            // the reach counts poles as they stand: the rest of a column reached goes in, a new column past the reach does not
            long column = BlockPos.asLong(pos.getX(), 0, pos.getZ());
            if (columns.size() >= REACH && !columns.contains(column)) {
                cut = true;
                continue;
            }
            columns.add(column);
            found.add(pos);
            members.add(pole);
            List<BlockPos> ties = new ArrayList<>(pole.wires());
            ties.add(pos.above());
            ties.add(pos.below());
            for (BlockPos at : ties) {
                if (seen.contains(at)) {
                    continue;
                }
                boolean stacked = at.getX() == pos.getX() && at.getZ() == pos.getZ() && Math.abs(at.getY() - pos.getY()) == 1;
                LevelChunk chunk = MachineIO.loadedChunk(level, at);
                if (chunk == null) {
                    cut |= !stacked; // a wire runs off into the world not loaded: the line may go on there
                    continue;
                }
                if (!(chunk.getBlockEntity(at) instanceof UtilityPoleBlockEntity other)) {
                    continue;
                }
                // a wire both ends list (one left dangling by a command is untied by its pole), a stack as it stands;
                // and between two owners' poles only where power may go both ways
                if (!stacked && !other.wires().contains(pos) || !joins(level, pole, other)) {
                    continue;
                }
                seen.add(at.immutable());
                next.add(other);
            }
        }
        long now = level.getGameTime();
        PoleNetwork network = new PoleNetwork(List.copyOf(found), columns.size(), cut, now + KEEP + Math.floorMod(start.hashCode(), KEEP));
        for (UtilityPoleBlockEntity member : members) {
            member.network = network;
        }
        return network;
    }

    private static @Nullable UtilityPoleBlockEntity loaded(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = MachineIO.loadedChunk(level, pos);
        return chunk != null && chunk.getBlockEntity(pos) instanceof UtilityPoleBlockEntity pole ? pole : null;
    }

    /** Whether two poles may be one line: one owner's (or nobody's), or claims let power go either way between them. */
    private static boolean joins(ServerLevel level, UtilityPoleBlockEntity a, UtilityPoleBlockEntity b) {
        if (a.owner() == null ? b.owner() == null : a.owner().equals(b.owner())) {
            return true;
        }
        return DrawRights.mayMove(level, a.getBlockPos(), a, b.getBlockPos(), b) && DrawRights.mayMove(level, b.getBlockPos(), b, a.getBlockPos(), a);
    }

    /** A pole that gives out this tick, what takes it there, and the face of the pole it goes out at (down, or a side). */
    private record Outlet(UtilityPoleBlockEntity pole, EnergyHandler below, Direction face) {}

    /** Whether {@code handler} may take some power now: one that tells of no room at all (another mod's cable) may yet. */
    private static boolean room(EnergyHandler handler) {
        return handler.getCapacityAsLong() <= 0 || handler.getAmountAsLong() < handler.getCapacityAsLong();
    }

    /**
     * Gives out what the line's poles hold, once a tick whichever of them ticks first: to what each pole stands on, an
     * even share to as many as get {@link #MIN_SHARE} or more (starting further along each tick), then the rest to
     * whoever still takes it, never more than its rate at a pole and never one that is full.
     */
    void serve(ServerLevel level) {
        long now = level.getGameTime();
        if (this.servedAt == now) {
            return;
        }
        this.servedAt = now;
        List<UtilityPoleBlockEntity> members = new ArrayList<>(this.members(level));
        members.removeIf(UtilityPoleBlockEntity::isRemoved); // taken away since its line was found this tick
        long held = 0;
        for (UtilityPoleBlockEntity pole : members) {
            held += pole.held();
        }
        if (held <= 0) {
            this.carried = 0;
            return;
        }
        List<Outlet> outlets = new ArrayList<>();
        for (UtilityPoleBlockEntity pole : members) {
            if (pole.roomToGive() <= 0) {
                continue;
            }
            EnergyHandler below = pole.below(level);
            if (below != null && room(below)) {
                outlets.add(new Outlet(pole, below, Direction.DOWN));
            }
            for (UtilityPoleBlockEntity.Beside beside : pole.beside(level)) {
                if (room(beside.handler())) {
                    outlets.add(new Outlet(pole, beside.handler(), beside.side()));
                }
            }
        }
        if (outlets.isEmpty()) {
            this.carried = 0;
            return;
        }
        Collections.rotate(outlets, -Math.floorMod(now + this.poles.get(0).hashCode(), outlets.size()));
        Set<EnergyHandler> kept = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Outlet outlet : outlets) {
            kept.add(outlet.pole().store(outlet.face()));
        }
        List<Source> sources = sources(members, kept);
        int budget = (int) Math.min(held, (long) outlets.size() * UtilityPoleBlockEntity.RATE);
        int sent = 0;
        int reach = Math.max(1, Math.min(outlets.size(), budget / MIN_SHARE));
        int each = budget / reach;
        List<Outlet> fed = new ArrayList<>();
        for (int i = 0; i < reach && sent < budget; i++) {
            int moved = this.give(sources, outlets.get(i), Math.min(each, budget - sent));
            sent += moved;
            if (moved > 0) {
                fed.add(outlets.get(i));
            }
        }
        for (Outlet outlet : outlets) {
            if (sent >= budget) {
                break;
            }
            int moved = this.give(sources, outlet, budget - sent);
            sent += moved;
            if (moved > 0) {
                fed.add(outlet);
            }
        }
        this.carried = sent;
        if (!fed.isEmpty() && now % JUDGE_EVERY == 0) {
            this.judge(level, members, sources, fed);
        }
    }

    /** How often (ticks) a line giving power is looked at for the quest book's judges. */
    private static final int JUDGE_EVERY = 20;
    /** The poles of the quest book's line "power for the town", and the distance of its "far workshop". */
    private static final int BIG_LINE = 16;
    private static final double FAR_LINE = 64.0;

    /**
     * The quest book's, for those near: a pole feeding the machine beside its foot; power brought FAR_LINE blocks or more
     * along the line, from the pole it came in at to the one it went out at; power through a line of BIG_LINE poles.
     */
    private void judge(ServerLevel level, List<UtilityPoleBlockEntity> members, List<Source> sources, List<Outlet> fed) {
        for (Outlet outlet : fed) {
            BlockPos at = outlet.pole().getBlockPos();
            if (!dev.nooktech.advancement.TecTriggers.anyNear(level, at)) {
                continue;
            }
            if (outlet.face().getAxis().isHorizontal()) {
                dev.nooktech.advancement.TecTriggers.didNear(level, at, dev.nooktech.advancement.TecTriggers.POLE_FEEDING);
            }
            for (Source source : sources) {
                if (source.pole().getBlockPos().distSqr(at) >= FAR_LINE * FAR_LINE) {
                    dev.nooktech.advancement.TecTriggers.didNear(level, at, dev.nooktech.advancement.TecTriggers.POLE_LINE_FAR);
                    break;
                }
            }
        }
        if (this.columns >= BIG_LINE) { // poles as they stand, a tall column one
            for (UtilityPoleBlockEntity pole : members) {
                if (dev.nooktech.advancement.TecTriggers.anyNear(level, pole.getBlockPos())) {
                    dev.nooktech.advancement.TecTriggers.didNear(level, pole.getBlockPos(), dev.nooktech.advancement.TecTriggers.POLE_NETWORK_BIG);
                }
            }
        }
    }

    /**
     * The line's stores that hold anything, in the order the line gives from them ({@link Pool}): those some outlet may
     * not take from first ({@code kept}), then the rest; within each, the top and sides, then the foot, pole by pole. Found
     * once as the line gives out: none of its stores takes anything in while it does (its own poles take none of its
     * power), so one empty now stays empty.
     */
    private static List<Source> sources(List<UtilityPoleBlockEntity> members, Set<EnergyHandler> kept) {
        List<Source> sources = new ArrayList<>();
        for (boolean first : new boolean[] {true, false}) {
            for (Direction from : Pool.ORDER) {
                for (UtilityPoleBlockEntity pole : members) {
                    EnergyHandler store = pole.store(from);
                    if (store.getAmountAsLong() > 0 && kept.contains(store) == first) {
                        sources.add(new Source(pole, from, store));
                    }
                }
            }
        }
        return sources;
    }

    /** Gives up to {@code amount} at one pole, out of what the line holds but what came in at that pole's face it goes out at. */
    private int give(List<Source> sources, Outlet outlet, int amount) {
        amount = Math.min(amount, outlet.pole().roomToGive());
        if (amount <= 0) {
            return 0;
        }
        boolean first = DELIVERING.add(this);
        try {
            int moved = MachineIO.transfer(new Pool(sources, outlet.pole(), outlet.face()), outlet.below(), amount);
            outlet.pole().gave(moved);
            return moved;
        } finally {
            if (first) {
                DELIVERING.remove(this);
            }
        }
    }

    /** A receiver of a battery's push passed on along the line, and the pole that gives to it. */
    private record Reached(UtilityPoleBlockEntity pole, EnergyHandler handler) {}

    /** What a battery's push may reach at a pole of the line, and the face of the pole it would go out at (down, or a side). */
    private record Reach(UtilityPoleBlockEntity pole, EnergyHandler handler, Direction face) {}

    /**
     * What a battery's push passed on along the line may reach, pole by pole - below each pole, then beside its foot -
     * found once a tick, as its poles are ({@link #members}): a battery pushes every tick, and every battery round the
     * line asks; each asking leaves out only what it may not go back into ({@link #passOn}).
     */
    private List<Reach> reachable(ServerLevel level) {
        long now = level.getGameTime();
        if (this.reachableAt != now) {
            this.reachableAt = now;
            List<Reach> found = new ArrayList<>();
            for (UtilityPoleBlockEntity pole : this.members(level)) {
                if (pole.isRemoved()) {
                    continue;
                }
                for (EnergyHandler handler : pole.reachBelow(level)) {
                    found.add(new Reach(pole, handler, Direction.DOWN));
                }
                for (UtilityPoleBlockEntity.Beside beside : pole.reachBeside(level)) {
                    found.add(new Reach(pole, beside.handler(), beside.side()));
                }
            }
            this.reachable = found;
        }
        return this.reachable;
    }

    /**
     * Passes on up to {@code amount} of a battery's push, put in at one of its poles, to what its poles stand on, within
     * {@code transaction} - the battery's own transfer - as a cable passes power on, rather than keep it for the line's
     * next turn: so the battery's rule round a network (BatteryBlockEntity#relaying) holds where it lands - none of it
     * back into that battery, into another only as far as evens the two out. Shared as {@link #serve} shares, up to each
     * pole's rate a tick (what the line gave out there this tick counted), and never back out of the face it came in at
     * ({@code cameIn}'s {@code face}): not down the foot it came up, not into the cable beside it came from - out of the
     * pole's other faces it may go. Through a cable under or beside a pole, to every machine that cable's network reaches
     * (UtilityPoleBlockEntity#reachBelow, #reachBeside). Returns what was taken.
     */
    int passOn(ServerLevel level, @Nullable UtilityPoleBlockEntity cameIn, Direction face, int amount, TransactionContext transaction) {
        if (amount <= 0 || DELIVERING.contains(this)) {
            return 0;
        }
        List<Reached> reached = new ArrayList<>();
        Set<EnergyHandler> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Reach reach : this.reachable(level)) {
            UtilityPoleBlockEntity pole = reach.pole();
            if (pole.isRemoved() || pole.roomToGive() <= 0 || pole == cameIn && reach.face() == face) {
                continue;
            }
            // one store reached by two poles takes one share; one that tells of no room at all (another mod's cable
            // keeping nothing) may take power all the same
            if (seen.add(reach.handler()) && room(reach.handler())) {
                reached.add(new Reached(pole, reach.handler()));
            }
        }
        if (reached.isEmpty()) {
            return 0;
        }
        Collections.rotate(reached, -Math.floorMod(level.getGameTime() + this.poles.get(0).hashCode(), reached.size()));
        DELIVERING.add(this);
        try {
            int sent = 0;
            int reach = Math.max(1, Math.min(reached.size(), amount / MIN_SHARE));
            int each = amount / reach;
            for (int i = 0; i < reach && sent < amount; i++) {
                sent += give(reached.get(i), Math.min(each, amount - sent), transaction);
            }
            for (Reached to : reached) {
                if (sent >= amount) {
                    break;
                }
                sent += give(to, amount - sent, transaction);
            }
            return sent;
        } finally {
            DELIVERING.remove(this);
        }
    }

    private static int give(Reached to, int amount, TransactionContext transaction) {
        int most = Math.min(amount, to.pole().roomToGive());
        if (most <= 0) {
            return 0;
        }
        int put = to.handler().insert(most, transaction);
        if (put > 0) {
            to.pole().gave(put, transaction);
        }
        return put;
    }

    /** A store of the line that holds something to give: what came in at {@code pole}'s face {@code face}. */
    private record Source(UtilityPoleBlockEntity pole, Direction face, EnergyHandler store) {}

    /**
     * What the line holds, as one store to give from: each pole's top and side stores, then each foot's - but the giving
     * pole's store of the face it gives out at ({@code face}): what came up its foot is not sent back down it, what a cable
     * beside it brought in not back into that cable; out of its other faces it may go. Taken first from the stores some
     * other outlet of the line may not take from (what came in at a face a pole gives out at), so what may go anywhere is
     * left for that one: taken in the line's order, a cable's power brought into pole A went to the machine beside pole B,
     * and the generator's beside B, which could have gone into A's cable, after it - leaving A's cable only what it may
     * not be given. The stores are those that held anything as the line began to give, in that order ({@link #sources}).
     */
    private record Pool(List<Source> sources, UtilityPoleBlockEntity outlet, Direction face) implements EnergyHandler {
        /** The faces taken from, in turn: the top and sides, then the foot. */
        private static final List<Direction> ORDER = List.of(Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST,
                Direction.DOWN);

        private boolean keeps(Source source) {
            return source.pole() == this.outlet && source.face() == this.face;
        }

        @Override
        public long getAmountAsLong() {
            long amount = 0;
            for (Source source : this.sources) {
                amount += this.keeps(source) ? 0 : source.store().getAmountAsLong();
            }
            return amount;
        }

        @Override
        public long getCapacityAsLong() {
            return this.getAmountAsLong();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            int taken = 0;
            for (Source source : this.sources) {
                if (taken >= amount) {
                    return taken;
                }
                if (!this.keeps(source)) {
                    taken += source.store().extract(amount - taken, transaction);
                }
            }
            return taken;
        }
    }
}

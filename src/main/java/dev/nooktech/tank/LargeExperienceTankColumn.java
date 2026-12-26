package dev.nooktech.tank;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Large Experience Tanks set one on another are one tank, as Nookworks joins its Copper Tanks (its CopperTankColumn,
 * the same rules): a pipe, a bucket or a bottle at any of them fills the column from the bottom up and draws it from the
 * top down, and Jade and a comparator read the whole. Each tank keeps its own contents and its own windows, so the column
 * shows filling from its foot. A run is the tanks through one holding one experience liquid, or none - a tank of another
 * mod's ends it; a run taller than {@link #MOST} is cut into columns of that many from its bottom up.
 *
 * <p>A column is a live view from one tank, its anchor, and works its tanks out again whenever it is used (at most once a
 * game tick, and at once after one of them has been broken): a pipe keeps the handler it was given, and a column that kept
 * the tanks it was made with would go on filling only those as the stack grew, or draw from a tank broken off it - liquid
 * that tank's dropped item already holds. Its anchor broken, it holds and takes nothing.
 */
public final class LargeExperienceTankColumn implements ResourceHandler<FluidResource> {
    /** Tanks in one column at most: sixteen, 4,096 buckets. */
    public static final int MOST = 16;

    private final LargeExperienceTankBlockEntity anchor;
    /** Its tanks as last worked out, the lowest first, and the game time they were. */
    private List<LargeExperienceTankBlockEntity> seen = List.of();
    private long seenAt = Long.MIN_VALUE;

    private LargeExperienceTankColumn(LargeExperienceTankBlockEntity anchor) {
        this.anchor = anchor;
    }

    /** The column through {@code anchor} as one tank, whatever it grows or shrinks to: what a pipe is handed. */
    public static LargeExperienceTankColumn following(LargeExperienceTankBlockEntity anchor) {
        return new LargeExperienceTankColumn(anchor);
    }

    /**
     * The column through {@code tank}: its tanks, the lowest first; the tank alone where it stands alone. The run through
     * it is walked down to its lowest tank and cut into columns of {@link #MOST} from there up, so each tank of a column,
     * asked, gives the same column.
     */
    public static List<LargeExperienceTankBlockEntity> tanks(LargeExperienceTankBlockEntity tank) {
        Level level = tank.getLevel();
        if (level == null) {
            return List.of(tank);
        }
        Fluid fluid = tank.amount() > 0 ? tank.resource().getFluid() : null;
        List<LargeExperienceTankBlockEntity> run = new ArrayList<>();
        for (BlockPos at = tank.getBlockPos().below(); joining(level, at, fluid, run.isEmpty() ? tank : run.getLast()) instanceof LargeExperienceTankBlockEntity under;
                at = at.below()) {
            if (fluid == null && under.amount() > 0) {
                fluid = under.resource().getFluid();
            }
            run.add(under);
        }
        Collections.reverse(run);
        int from = run.size() / MOST * MOST; // where the asking tank's column starts in the run
        run.add(tank);
        for (BlockPos at = tank.getBlockPos().above(); run.size() < from + MOST
                && joining(level, at, fluid, run.getLast()) instanceof LargeExperienceTankBlockEntity over; at = at.above()) {
            if (fluid == null && over.amount() > 0) {
                fluid = over.resource().getFluid();
            }
            run.add(over);
        }
        return List.copyOf(run.subList(from, run.size()));
    }

    /**
     * Tells whatever keeps a handler for the tanks directly over and under {@code pos} - pipes, other mods' machines - to
     * ask for it again: a tank set down or broken at {@code pos}. Their columns follow the stack by themselves; this is for
     * a pipe whose cache would still hold a broken tank's.
     */
    public static void neighboursAskAgain(Level level, BlockPos pos) {
        for (BlockPos at : List.of(pos.above(), pos.below())) {
            if (level.isLoaded(at) && level.getBlockEntity(at) instanceof LargeExperienceTankBlockEntity) {
                level.invalidateCapabilities(at);
            }
        }
    }

    /**
     * Tells the comparators at every tank stacked over and under {@code pos} to read again: a tank set down or broken
     * there changes what their columns hold in all (one at any tank reads its column's whole), and the game itself tells
     * only those around {@code pos}. The whole run is followed, as one tank more or less moves where a run taller than
     * {@link #MOST} is cut. As Nookworks' Copper Tank does it. Not when a chunk is read: nothing changed then.
     */
    public static void comparatorsAlong(Level level, BlockPos pos) {
        for (Direction way : List.of(Direction.UP, Direction.DOWN)) {
            BlockPos at = pos.relative(way);
            for (int i = 0; i < MOST * MOST && level.isLoaded(at) && level.getBlockEntity(at) instanceof LargeExperienceTankBlockEntity tank
                    && !tank.isRemoved(); i++, at = at.relative(way)) {
                level.updateNeighbourForOutputSignal(at, tank.getBlockState().getBlock());
            }
        }
    }

    /**
     * The tank at {@code at} if it joins a run of {@code fluid} (null: of none yet) beside {@code next} - empty, or
     * holding that fluid, and of an owner who may move with {@code next}'s; else null.
     */
    private static @Nullable LargeExperienceTankBlockEntity joining(Level level, BlockPos at, @Nullable Fluid fluid, LargeExperienceTankBlockEntity next) {
        if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof LargeExperienceTankBlockEntity tank) || tank.isRemoved()) {
            return null;
        }
        return (fluid == null || tank.amount() <= 0 || tank.resource().getFluid().isSame(fluid)) && together(level, tank, next) ? tank : null;
    }

    /**
     * Whether stacked tanks {@code a} and {@code b} are one column: of one owner (or none), or of owners each of whom
     * may move what the other's holds (Nookworks' DrawRights, as its tank asks before pouring into the one under it) - a
     * stranger's tank set under a claim's floor or over its ceiling drew the claimed column dry through it (U4-1). The
     * owners are the server's: a client joins them as they stand.
     */
    private static boolean together(Level level, LargeExperienceTankBlockEntity a, LargeExperienceTankBlockEntity b) {
        if (Objects.equals(a.owner(), b.owner()) || !(level instanceof ServerLevel server)) {
            return true;
        }
        return DrawRights.mayMove(server, a.getBlockPos(), a, b.getBlockPos(), b) && DrawRights.mayMove(server, b.getBlockPos(), b, a.getBlockPos(), a);
    }

    /** Its tanks now, the lowest first: its anchor alone where that stands alone; none once its anchor is broken. */
    public List<LargeExperienceTankBlockEntity> tanks() {
        Level level = this.anchor.getLevel();
        if (level == null || this.anchor.isRemoved()) {
            return List.of();
        }
        long now = level.getGameTime();
        if (now != this.seenAt || this.broken()) {
            this.seen = tanks(this.anchor);
            this.seenAt = now;
        }
        return this.seen;
    }

    private boolean broken() {
        for (LargeExperienceTankBlockEntity tank : this.seen) {
            if (tank.isRemoved()) {
                return true;
            }
        }
        return false;
    }

    /** What it holds: all its tanks' together. */
    public int amount() {
        int amount = 0;
        for (LargeExperienceTankBlockEntity tank : this.tanks()) {
            amount += tank.amount();
        }
        return amount;
    }

    public int capacity() {
        return this.tanks().size() * LargeExperienceTankBlockEntity.CAPACITY;
    }

    @Override
    public int size() {
        return this.tanks().isEmpty() ? 0 : 1;
    }

    @Override
    public FluidResource getResource(int index) {
        for (LargeExperienceTankBlockEntity tank : this.tanks()) {
            if (tank.amount() > 0) {
                return tank.resource();
            }
        }
        return FluidResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int index) {
        return this.amount();
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        long capacity = 0;
        for (LargeExperienceTankBlockEntity tank : this.tanks()) {
            capacity += tank.fluidHandler().getCapacityAsLong(0, resource);
        }
        return capacity;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        List<LargeExperienceTankBlockEntity> tanks = this.tanks();
        return !tanks.isEmpty() && tanks.getFirst().fluidHandler().isValid(0, resource);
    }

    /** Filled from the bottom up; nothing of an experience liquid other than the one it holds. */
    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        FluidResource held = this.getResource(0);
        if (!held.isEmpty() && !held.equals(resource)) {
            return 0;
        }
        int taken = 0;
        for (LargeExperienceTankBlockEntity tank : this.tanks()) {
            if (taken >= amount) {
                break;
            }
            taken += tank.fluidHandler().insert(0, resource, amount - taken, transaction);
        }
        return taken;
    }

    /** Drawn from the top down. */
    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        List<LargeExperienceTankBlockEntity> tanks = this.tanks();
        int given = 0;
        for (int i = tanks.size() - 1; i >= 0 && given < amount; i--) {
            given += tanks.get(i).fluidHandler().extract(0, resource, amount - given, transaction);
        }
        return given;
    }
}

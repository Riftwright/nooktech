package dev.nooktech.hopper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import dev.nookworks.block.PipeSides;
import dev.nookworks.machine.MachineIO;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * The Long Hopper's lines: from an intake along its pipes to every outlet they reach. Walked by each intake and kept,
 * as Nookworks keeps its energy networks (MachineIO), until something on the line or beside it changes - a pipe, intake
 * or outlet set down, turned, a side switched or taken away ({@link #changed}): only the intakes whose last walk went
 * through that place or past it walk again, not every intake in the level. A line is read only where its chunks are
 * loaded already, never loading or holding one; where a walk stopped at the edge of the loaded world, or found no outlet,
 * the intake walks again a second or two later ({@link #lookAgain}), so a line whose far end loads after it, or one set
 * down where no block told of it, is found.
 */
public final class HopperNetworks {
    /** Pipes one intake's line follows at most. */
    public static final int REACH = 512;
    /** The least a walk that stopped short is trusted before it is walked again, as Nookworks' networks' KEEP. */
    private static final int KEEP = 20;

    /** What is kept for one level: each intake's last walk's places, and the intakes something changed for. Server thread only. */
    private static final class Lines {
        /** For each intake that walked its line, the places its walk went through: itself, its pipes, its outlets. */
        final Map<BlockPos, LongSet> walked = new HashMap<>();
        /** Intakes whose line something changed on since they walked it. */
        final Set<BlockPos> stale = new HashSet<>();
    }

    private static final Map<Level, Lines> LINES = new WeakHashMap<>();

    /** An outlet on a line: where it stands, how many pipes away, and the pipes between, from the intake out. */
    public record Route(BlockPos outlet, int pipes, long[] path) {}

    /**
     * A line as walked: its outlets, nearest first; how many outlets beside it point their nozzles into it instead - set
     * the wrong way round, so the intake can say why it has no outlet when that is why; whether the walk stopped where
     * the world was not loaded (so there may be more of it); and the places it went through, for {@link #changed}.
     */
    public record Walk(List<Route> routes, int facingBack, boolean cut, LongSet places) {}

    /**
     * Something at {@code pos} changed a line - a pipe, intake or outlet set down, turned, a pipe's side switched, or
     * taken away: the intakes whose last walk went through it or beside it walk again before they next send. Nothing
     * elsewhere is touched (MachineIO.networkChanged's way).
     */
    public static void changed(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        Lines lines = LINES.get(level);
        if (lines == null) {
            return;
        }
        long[] near = new long[7];
        near[0] = pos.asLong();
        for (Direction dir : Direction.values()) {
            near[dir.ordinal() + 1] = pos.relative(dir).asLong();
        }
        lines.walked.forEach((intake, places) -> {
            for (long at : near) {
                if (places.contains(at)) {
                    lines.stale.add(intake);
                    return;
                }
            }
        });
    }

    /** Whether something changed on the line of the intake at {@code intake} since it walked it; asking clears it. */
    static boolean stale(Level level, BlockPos intake) {
        Lines lines = LINES.get(level);
        return lines != null && !lines.stale.isEmpty() && lines.stale.remove(intake);
    }

    /** The intake at {@code intake} has walked its line through {@code places}: a change there or beside it is its to hear of. */
    static void walked(Level level, BlockPos intake, LongSet places) {
        Lines lines = LINES.computeIfAbsent(level, l -> new Lines());
        lines.walked.put(intake.immutable(), places);
        lines.stale.remove(intake);
    }

    /** The intake at {@code intake} is gone (taken away, or its chunk unloaded): its walk is let go. */
    static void forget(Level level, BlockPos intake) {
        Lines lines = LINES.get(level);
        if (lines != null) {
            lines.walked.remove(intake);
            lines.stale.remove(intake);
        }
    }

    /**
     * When an intake whose walk stopped short walks again with nothing changed: {@link #KEEP} ticks and up to as many
     * again, by place, so that the intakes of a big base are not all walked in the same tick (MachineIO.until's way).
     */
    static long lookAgain(long now, BlockPos intake) {
        return now + KEEP + Math.floorMod(intake.hashCode(), KEEP);
    }

    /** What stands at {@code pos} if its chunk is loaded, read without loading it or holding it loaded; null if not. */
    private static @Nullable BlockState loaded(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = MachineIO.loadedChunk(level, pos);
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    /**
     * Every outlet reached from the intake at {@code intake}, nearest first: along pipes joined to its sides and bottom
     * (never its funnel's top), and straight from it to an outlet fed from it (its back, or a side, set against it). Outlets beside its pipes
     * with their nozzles pointing into them are counted, not reached. Another intake a pipe meets at a side or its bottom
     * is a piece of the line, passed through as a pipe is (out of its sides and bottom, never its funnel): a line laid on
     * through a second intake stopped there, the first saying it had no outlet. Two intakes side by side with no pipe
     * between are not joined.
     */
    public static Walk walk(ServerLevel level, BlockPos intake) {
        List<Route> routes = new ArrayList<>();
        Set<BlockPos> facingBack = new HashSet<>();
        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        Map<BlockPos, BlockState> pipes = new HashMap<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        LongSet places = new LongOpenHashSet();
        boolean cut = false;
        places.add(intake.asLong());
        cameFrom.put(intake, intake);
        for (Direction side : Direction.values()) {
            if (side == Direction.UP) {
                continue;
            }
            BlockPos at = intake.relative(side);
            BlockState state = loaded(level, at);
            if (state == null) {
                cut = true;
                continue;
            }
            if (LongHopperOutletBlock.fedFrom(state, side.getOpposite())) {
                routes.add(new Route(at.immutable(), 0, new long[0]));
            } else if (state.getBlock() instanceof LongHopperPipeBlock && !PipeSides.isOff(state, side.getOpposite())) {
                cameFrom.put(at.immutable(), intake);
                pipes.put(at.immutable(), state);
                next.add(at.immutable());
            }
        }
        int walked = 0;
        while (!next.isEmpty() && walked < REACH) {
            BlockPos pipe = next.poll();
            walked++;
            places.add(pipe.asLong());
            BlockState state = pipes.get(pipe);
            boolean throughIntake = state.getBlock() instanceof LongHopperIntakeBlock;
            for (Direction side : Direction.values()) {
                BlockPos at = pipe.relative(side);
                // asked of the blocks themselves, not of the drawn joins: a line set down by a template or a command,
                // its joins never worked out, still carries
                if (PipeSides.isOff(state, side) || cameFrom.containsKey(at) || throughIntake && side == Direction.UP) {
                    continue;
                }
                BlockState there = loaded(level, at);
                if (there == null) {
                    cut = true; // the edge of the loaded world: the line may go on past it
                    continue;
                }
                if (there.getBlock() instanceof LongHopperOutletBlock && there.getValue(LongHopperOutletBlock.FACING) == side.getOpposite()) {
                    facingBack.add(at.immutable()); // its nozzle into this pipe: set the wrong way round
                }
                if (!LongHopperPipeBlock.joins(there, side)) {
                    continue;
                }
                if (there.getBlock() instanceof LongHopperPipeBlock || there.getBlock() instanceof LongHopperIntakeBlock && !throughIntake) {
                    // a pipe; or an intake met at a side or its bottom (joins: never its funnel), passed through as a pipe
                    if (PipeSides.isOff(there, side.getOpposite())) {
                        continue;
                    }
                    cameFrom.put(at.immutable(), pipe);
                    pipes.put(at.immutable(), there);
                    next.add(at.immutable());
                } else if (LongHopperOutletBlock.fedFrom(there, side.getOpposite())) {
                    cameFrom.put(at.immutable(), pipe);
                    routes.add(new Route(at.immutable(), 0, pathTo(cameFrom, pipe, intake)));
                }
            }
        }
        // the path's length is its pipe count: re-made with it, now that each is known
        List<Route> counted = new ArrayList<>(routes.size());
        for (Route route : routes) {
            counted.add(new Route(route.outlet(), route.path().length, route.path()));
            places.add(route.outlet().asLong());
        }
        counted.sort((a, b) -> Integer.compare(a.pipes(), b.pipes()));
        routes.forEach(route -> facingBack.remove(route.outlet()));
        return new Walk(List.copyOf(counted), facingBack.size(), cut, places);
    }

    /** The pipes from the intake to {@code last}, in order. */
    private static long[] pathTo(Map<BlockPos, BlockPos> cameFrom, BlockPos last, BlockPos intake) {
        List<Long> back = new ArrayList<>();
        BlockPos at = last;
        while (!at.equals(intake)) {
            back.add(at.asLong());
            at = cameFrom.get(at);
        }
        long[] path = new long[back.size()];
        for (int i = 0; i < path.length; i++) {
            path[i] = back.get(path.length - 1 - i);
        }
        return path;
    }

    private HopperNetworks() {}
}

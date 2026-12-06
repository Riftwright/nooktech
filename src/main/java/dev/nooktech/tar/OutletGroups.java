package dev.nooktech.tar;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import dev.nookworks.block.PipeSides;
import dev.nookworks.fluid.CopperPipeBlockEntity;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Where a liquid handed into one block can end up - its storage group - and whether that reaches given sides of a Tar
 * Still: so the still never sends one of its cuts into storage it fills or is fed from at another side, where the two
 * liquids would meet and the one that got in first would shut the other out (a creosote column four high beside the
 * still reached its Condenser; with it empty, the benzene would have taken it and stopped the still - and the user,
 * 2026-11-07: 「他の工業modでもよく起きる問題で、普通に気になるやつ」).
 * <p>
 * Nookworks keeps no network of its pipes (its FluidPipeBlockEntity hands fluid on a step at a time by each pipe's
 * reach), so the group is walked here, as its pipes would carry the liquid:
 * <ul>
 * <li>a Copper Pipe, Valve or Sight Glass: on through every side it is joined at, to the next pipe of the line or into
 * what it pours into - but not out of a side set to pull, where nothing ever goes. A Valve counts as open: shut, it is
 * still one line, a turn of its wheel from passing the liquid on.</li>
 * <li>a Copper Tank: the whole stack of Copper Tanks it stands in, not only its column - a column fills only through the
 * tanks of its own liquid, but each tank pours down into the empty one under it, so a liquid put in at the top of a
 * stack can reach its foot - and every pipe set to pull from one of them, with the line that pipe feeds.</li>
 * <li>anything else that takes it (a machine, another mod's tank): itself, where the liquid stops.</li>
 * </ul>
 * The group reaches a side of the still when one of its blocks stands there joined to the still: a pipe with its arm
 * toward it, or anything else that takes liquids at its face. The walk stops at {@link #MOST} blocks and judges by what it
 * found - longer than any line that flows (Nookworks' pipes carry nothing farther than 256).
 */
public final class OutletGroups {
    /** Blocks walked at most for one group. */
    public static final int MOST = 512;

    private OutletGroups() {}

    /**
     * Whether a liquid handed into the block at {@code start} can end up in a block joined to the still at {@code still}
     * at one of its horizontal {@code sides} (bits by {@link Direction#get2DDataValue}). Never loads a chunk.
     */
    public static boolean reaches(Level level, BlockPos start, BlockPos still, int sides) {
        if (sides == 0) {
            return false;
        }
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        add(level, start, queue, seen);
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            BlockEntity there = level.getBlockEntity(at);
            if (joinedAt(level, at, there, still, sides)) {
                return true;
            }
            if (seen.size() >= MOST) {
                continue; // judged by the blocks already found
            }
            if (there instanceof CopperPipeBlockEntity pipe) {
                for (Direction side : Direction.values()) {
                    if (PipeSides.joined(pipe.getBlockState(), side) && !pipe.pullsFrom(side)) {
                        add(level, at.relative(side), queue, seen);
                    }
                }
            } else if (there instanceof CopperTankBlockEntity) {
                for (Direction way : new Direction[] {Direction.DOWN, Direction.UP}) {
                    for (BlockPos next = at.relative(way); level.isLoaded(next) && level.getBlockEntity(next) instanceof CopperTankBlockEntity;
                            next = next.relative(way)) {
                        if (!add(level, next, queue, seen)) {
                            break; // walked from here already, or too many
                        }
                    }
                }
                for (Direction side : Direction.values()) {
                    BlockPos next = at.relative(side);
                    if (level.isLoaded(next) && level.getBlockEntity(next) instanceof CopperPipeBlockEntity puller
                            && puller.pullsFrom(side.getOpposite()) && PipeSides.joined(puller.getBlockState(), side.getOpposite())) {
                        add(level, next, queue, seen);
                    }
                }
            }
        }
        return false;
    }

    /** Queues {@code at} unless seen, unloaded or past {@link #MOST}; false if it was not queued. */
    private static boolean add(Level level, BlockPos at, ArrayDeque<BlockPos> queue, Set<BlockPos> seen) {
        if (seen.size() >= MOST || !level.isLoaded(at) || !seen.add(at.immutable())) {
            return false;
        }
        queue.add(at.immutable());
        return true;
    }

    /** Whether the block at {@code at} stands at one of the still's {@code sides}, joined to it. */
    private static boolean joinedAt(Level level, BlockPos at, BlockEntity there, BlockPos still, int sides) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if ((sides & 1 << side.get2DDataValue()) == 0 || !at.equals(still.relative(side))) {
                continue;
            }
            Direction toStill = side.getOpposite();
            if (there instanceof FluidPipeBlockEntity pipe) {
                return PipeSides.joined(pipe.getBlockState(), toStill);
            }
            return level.getCapability(Capabilities.Fluid.BLOCK, at, toStill) != null;
        }
        return false;
    }
}

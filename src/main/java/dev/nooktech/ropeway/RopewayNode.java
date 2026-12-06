package dev.nooktech.ropeway;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A place on a ropeway a cable is made fast to: a Ropeway Station (its bull wheel, one cable) or a Ropeway Tower's top (its
 * saddle, two cables - one in, one on). Kept by the block entity there; the line is the chain of them, station to station
 * (RopewayLine).
 */
public interface RopewayNode {
    /** The nodes this one's cables run to, each up to {@link RopewayLine#REACH} blocks off. */
    List<BlockPos> links();

    /** How many cables it takes: a station one, a tower two. */
    int maxLinks();

    /** Whether it is a station (a line's end), not a tower. */
    boolean station();

    BlockPos nodePos();

    /** Ties a cable to {@code far} here (the far end ties its own). */
    void addLink(BlockPos far);

    /** Unties the cable to {@code far} here; whether one was tied. */
    boolean removeLink(BlockPos far);

    /** Where the cables meet over it: the bull wheel's middle, the saddle's. */
    default Vec3 centre() {
        return RopewayLine.centre(this.nodePos(), this.station());
    }
}

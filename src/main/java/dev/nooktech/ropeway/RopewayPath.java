package dev.nooktech.ropeway;

import java.util.List;

import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A gondola's way along a line, from its first node to its last: the rope on its right ({@link RopewayLine#ropeAt}) from
 * node to node, each span sagging as it hangs, measured along it. The way back runs on the other rope: the same line the
 * other way round.
 */
public final class RopewayPath {
    private final List<BlockPos> line;
    private final Vec3[] points;
    private final double[] start;
    private final double length;

    public RopewayPath(List<BlockPos> line) {
        this.line = List.copyOf(line);
        List<Vec3> centres = RopewayLine.centres(line);
        int n = centres.size();
        this.points = new Vec3[n];
        for (int i = 0; i < n; i++) {
            this.points[i] = RopewayLine.ropeAt(centres.get(i), i > 0 ? centres.get(i - 1) : null, i + 1 < n ? centres.get(i + 1) : null);
        }
        this.start = new double[n];
        double along = 0;
        for (int i = 0; i < n; i++) {
            this.start[i] = along;
            if (i + 1 < n) {
                along += this.points[i].distanceTo(this.points[i + 1]);
            }
        }
        this.length = along;
    }

    public List<BlockPos> line() {
        return this.line;
    }

    public double length() {
        return this.length;
    }

    /** How far along the way node {@code i}'s rope point is. */
    public double startOf(int i) {
        return this.start[Math.clamp(i, 0, this.start.length - 1)];
    }

    /** The span (from node {@code i} to node {@code i + 1}) the point {@code along} the way is on. */
    public int spanAt(double along) {
        for (int i = this.start.length - 2; i > 0; i--) {
            if (along >= this.start[i]) {
                return i;
            }
        }
        return 0;
    }

    /**
     * Where a gondola waits at the first station: {@link RopewayLine#DOCK} out from its wheel across the ground, however
     * steeply the first span climbs - measured along the slope it came in under a block on a steep span, its bucket into
     * the station's cabinet (0.3.0's check).
     */
    public double dockStart() {
        return this.points.length < 2 ? RopewayLine.DOCK : RopewayLine.DOCK * slant(this.points[0], this.points[1]);
    }

    /** Where a gondola stops arriving at the last station: as {@link #dockStart} from the far end. */
    public double dockEnd() {
        int n = this.points.length;
        return n < 2 ? this.length - RopewayLine.DOCK : this.length - RopewayLine.DOCK * slant(this.points[n - 1], this.points[n - 2]);
    }

    /** How much longer the span from {@code a} to {@code b} is than its run across the ground (1 when level). */
    private static double slant(Vec3 a, Vec3 b) {
        double run = Math.hypot(b.x - a.x, b.z - a.z);
        return run < 1.0E-6 ? 1.0 : a.distanceTo(b) / run;
    }

    /** The rope's point {@code along} the way. */
    public Vec3 at(double along) {
        double s = Math.clamp(along, 0, this.length);
        int i = this.spanAt(s);
        double span = this.start[i + 1] - this.start[i];
        double t = span < 1.0E-9 ? 0 : (s - this.start[i]) / span;
        return ZiplineAnchorBlockEntity.at(this.points[i], this.points[i + 1], t);
    }

    /** The way the rope runs {@code along} the way, as an entity's yaw. */
    public float yaw(double along) {
        int i = this.spanAt(Math.clamp(along, 0, this.length));
        Vec3 a = this.points[i];
        Vec3 b = this.points[i + 1];
        return (float) Math.toDegrees(Math.atan2(-(b.x - a.x), b.z - a.z));
    }
}

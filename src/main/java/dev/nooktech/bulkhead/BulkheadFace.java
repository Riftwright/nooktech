package dev.nooktech.bulkhead;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/**
 * One face of Plasma Bulkhead: the rectangle between four Bulkhead Nodes at its corners, in one plane, its sides along two
 * of the world's axes (the user, 2026-12-10: 「コンジットみたいなブロック4つを正方形に並べると1面貼れる」; rectangles too, as
 * recommended). {@code min} is its corner with the least coordinates - the node that owns it and raises it - and
 * {@code da}, {@code db} how far its other corners stand along {@code a} and {@code b}. Its cells are every cell of the
 * rectangle but the four corners: the sides between the corners too, so faces meeting at an edge seal it.
 */
public record BulkheadFace(BlockPos min, int pair, int da, int db) {
    /** The farthest two corners of a face stand apart along a side (the user's recommended 16). */
    public static final int MAX_SPAN = 16;
    /** The planes a face can lie in, by its two axes: XY (facing along Z), XZ (a floor or a roof), YZ (facing along X). */
    static final Direction.Axis[][] PAIRS = {{Direction.Axis.X, Direction.Axis.Y}, {Direction.Axis.X, Direction.Axis.Z},
            {Direction.Axis.Y, Direction.Axis.Z}};

    public Direction.Axis a() {
        return PAIRS[this.pair][0];
    }

    public Direction.Axis b() {
        return PAIRS[this.pair][1];
    }

    /** The axis it faces along: the one of the three it does not lie along. */
    public Direction.Axis normal() {
        return normalOf(this.pair);
    }

    static Direction.Axis normalOf(int pair) {
        return switch (pair) {
            case 0 -> Direction.Axis.Z;
            case 1 -> Direction.Axis.Y;
            default -> Direction.Axis.X;
        };
    }

    static BlockPos step(BlockPos from, Direction.Axis axis, int by) {
        return from.relative(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE), by);
    }

    /** Its four corners: the owner's, along a, along b, and across. */
    public List<BlockPos> corners() {
        BlockPos alongA = step(this.min, this.a(), this.da);
        return List.of(this.min, alongA, step(this.min, this.b(), this.db), step(alongA, this.b(), this.db));
    }

    public boolean isCorner(BlockPos pos) {
        return this.corners().contains(pos);
    }

    /** Each of its cells, the corners left out. */
    public void cells(Consumer<BlockPos> each) {
        for (int i = 0; i <= this.da; i++) {
            for (int j = 0; j <= this.db; j++) {
                if ((i == 0 || i == this.da) && (j == 0 || j == this.db)) {
                    continue;
                }
                each.accept(step(step(this.min, this.a(), i), this.b(), j));
            }
        }
    }

    public List<BlockPos> cellList() {
        List<BlockPos> cells = new ArrayList<>();
        this.cells(cells::add);
        return cells;
    }

    /** Whether {@code pos} is one of its cells (a corner is not). */
    public boolean contains(BlockPos pos) {
        Direction.Axis n = normalOf(this.pair);
        if (pos.get(n) != this.min.get(n)) {
            return false;
        }
        int i = pos.get(this.a()) - this.min.get(this.a());
        int j = pos.get(this.b()) - this.min.get(this.b());
        return i >= 0 && i <= this.da && j >= 0 && j <= this.db && !((i == 0 || i == this.da) && (j == 0 || j == this.db));
    }

    /**
     * The quarters of {@code cell}'s membrane it covers, as {@link PlasmaBulkheadBlock#bit} numbers them (0 if it is not
     * one of its cells). It runs from its corners' middles, so a cell at its edge holds the half toward its inside.
     */
    public int quarters(BlockPos cell) {
        if (!this.contains(cell)) {
            return 0;
        }
        int i = cell.get(this.a()) - this.min.get(this.a());
        int j = cell.get(this.b()) - this.min.get(this.b());
        int mask = 0;
        for (int su = 0; su < 2; su++) {
            for (int sv = 0; sv < 2; sv++) {
                // the low half along an axis is covered past the first row, the high half before the last
                if ((su == 0 ? i > 0 : i < this.da) && (sv == 0 ? j > 0 : j < this.db)) {
                    mask |= 1 << PlasmaBulkheadBlock.bit(this.normal(), su, sv);
                }
            }
        }
        return mask;
    }

    /** The membrane itself: a pixel thin through its cells' middles, from its corners' middles to theirs. */
    public AABB membrane() {
        double[] lo = new double[3];
        double[] hi = new double[3];
        for (Direction.Axis axis : Direction.Axis.values()) {
            int at = this.min.get(axis);
            int i = axis.ordinal();
            if (axis == this.normal()) {
                lo[i] = at + PlasmaBulkheadBlock.FROM;
                hi[i] = at + PlasmaBulkheadBlock.TO;
            } else {
                lo[i] = at + 0.5;
                hi[i] = at + 0.5 + (axis == this.a() ? this.da : this.db);
            }
        }
        return new AABB(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
    }

    /** The box its cells fill, corners and all. */
    public AABB box() {
        BlockPos far = step(step(this.min, this.a(), this.da), this.b(), this.db);
        return new AABB(this.min.getX(), this.min.getY(), this.min.getZ(), far.getX() + 1, far.getY() + 1, far.getZ() + 1);
    }

    /** Its middle, for a sound. */
    public net.minecraft.world.phys.Vec3 centre() {
        return this.box().getCenter();
    }
}

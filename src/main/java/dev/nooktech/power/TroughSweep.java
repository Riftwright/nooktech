package dev.nooktech.power;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The space a Solar Trough's trough swings through about its axle (client.SolarTroughRenderer turns it from one stop to
 * the other, SolarTroughBlockEntity#turn), and what of the world is in it.
 * <p>
 * The trough is wider than its block - about two and a quarter blocks - so it reaches over the blocks east and west of
 * its own and over its top; tilted far, its edge dips down beside its pedestal. Whatever stands there would be cut through
 * as it turns, so it is in the way, as a roof is (the user, 2026-12-02, on the recommendation). The test is by the
 * trough's own shape against each block's: a cable along the foot of a row is not in the way, a wall beside it is. The
 * shape is tools/gen_models_solar.py's (its FOOT, STRIPS, FOOT_Y and THICK, the receiver on its focal line, the struts,
 * the torque tube under it); a change there is a change here. Worked out once, on a grid of half pixels. The same
 * cross-section, turned as it stands now, is its block's collision too (solid).
 * <p>
 * Another trough two blocks east or west, at the same height, is in the way too: the two turn as one, and their edges
 * meet over the block between (the troughs are wider than two blocks). Three apart, they never do.
 */
public final class TroughSweep {
    /** Its axle in the block, in pixels: the middle of it, at the top of its bearing (the renderer's AXLE_Y). */
    static final float AXLE_X = 8, AXLE_Y = 15;
    /** The grid's cell, in pixels, and its corner and size: wide enough for the trough at either stop. */
    private static final float CELL = 0.5F;
    private static final float GX0 = -28, GY0 = -20;
    private static final int W = 112, H = 120;
    private static final boolean[] SWEPT = new boolean[W * H];
    /** The blocks beside and over a trough's own that its sweep reaches, as {dx, dy}: the only ones looked at. */
    private static final List<int[]> CELLS = new ArrayList<>();
    /** The trough's cross-section, upright (profile). */
    private static final List<float[]> PROFILE = profile();
    /**
     * Its solid shape's grid (solid): cells this many pixels across, over its own block and the ones beside and over it -
     * x from -16 to 32 pixels, y from 0 to 32 - as a block's collision reaches no further than one block past its own.
     */
    private static final int SOLID_CELL = 2;
    private static final int SX0 = -16, SNX = 48 / SOLID_CELL, SNY = 32 / SOLID_CELL;

    static {
        float reach = SolarTroughBlockEntity.REACH;
        for (float turn = -reach; turn <= reach + 0.001F; turn += 0.5F) {
            double a = Math.toRadians(turn), cos = Math.cos(a), sin = Math.sin(a);
            for (float[] p : PROFILE) {
                // as the renderer turns it: about the axle, counter-clockwise looking north (negative: its east side down)
                double x = p[0] * cos - p[1] * sin, y = p[0] * sin + p[1] * cos;
                int i = (int) Math.floor((x - GX0) / CELL), j = (int) Math.floor((y - GY0) / CELL);
                if (i >= 0 && i < W && j >= 0 && j < H) {
                    SWEPT[j * W + i] = true;
                }
            }
        }
        for (int dy = -2; dy <= 3; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                if ((dx != 0 || dy != 0) && touches(dx, dy, 0, 0, 1, 1)) {
                    CELLS.add(new int[] {dx, dy});
                }
            }
        }
    }

    private TroughSweep() {}

    /**
     * Points over the trough's cross-section, a quarter pixel apart, in pixels about the axle (x east, y up), the trough
     * upright: as tools/gen_models_solar.py builds it.
     */
    private static List<float[]> profile() {
        final float foot = 10, footY = 1, thick = 0.6F;
        final float[][] strips = {{8, 22.5F}, {7, 45}};
        List<float[]> points = new ArrayList<>();
        // its flat foot
        segment(points, -foot / 2, footY, foot / 2, footY, thick);
        // the strips out from it, each side
        float edgeX = 0, edgeY = 0;
        for (int side : new int[] {1, -1}) {
            float x = side * foot / 2, y = footY;
            for (float[] strip : strips) {
                double a = Math.toRadians(strip[1]);
                float x1 = (float) (x + side * strip[0] * Math.cos(a)), y1 = (float) (y + strip[0] * Math.sin(a));
                segment(points, x, y, x1, y1, thick);
                x = x1;
                y = y1;
            }
            edgeX = Math.abs(x);
            edgeY = y;
        }
        // the receiver on its focal line, its two struts, and the torque tube under the foot
        float focal = edgeX * edgeX / (4 * (edgeY - footY)) + footY;
        box(points, -1, focal - 1, 1, focal + 1);
        box(points, -0.3F, footY + thick / 2, 0.3F, focal - 1);
        box(points, -1, -1, 1, footY - thick / 2);
        return points;
    }

    private static void segment(List<float[]> points, float x0, float y0, float x1, float y1, float thick) {
        float length = (float) Math.hypot(x1 - x0, y1 - y0);
        float nx = -(y1 - y0) / length, ny = (x1 - x0) / length;
        for (float s = 0; s <= length + 0.001F; s += 0.25F) {
            for (float t = -thick / 2; t <= thick / 2 + 0.001F; t += 0.25F) {
                float f = Math.min(s, length) / length;
                points.add(new float[] {x0 + (x1 - x0) * f + nx * t, y0 + (y1 - y0) * f + ny * t});
            }
        }
    }

    private static void box(List<float[]> points, float x0, float y0, float x1, float y1) {
        for (float x = x0; x <= x1 + 0.001F; x += 0.25F) {
            for (float y = y0; y <= y1 + 0.001F; y += 0.25F) {
                points.add(new float[] {Math.min(x, x1), Math.min(y, y1)});
            }
        }
    }

    /**
     * Whether the sweep reaches into the box from ({@code x0}, {@code y0}) to ({@code x1}, {@code y1}) of the block
     * {@code dx} east and {@code dy} up of the trough's, in block units within that block (its whole length north-south:
     * the trough runs the length of its own block).
     */
    static boolean touches(int dx, int dy, double x0, double y0, double x1, double y1) {
        double px0 = (dx + x0) * 16 - AXLE_X, px1 = (dx + x1) * 16 - AXLE_X;
        double py0 = (dy + y0) * 16 - AXLE_Y, py1 = (dy + y1) * 16 - AXLE_Y;
        // a box only touching the sweep's edge is not in it
        int i0 = Math.max(0, (int) Math.floor((px0 - GX0) / CELL + 0.02)), i1 = Math.min(W - 1, (int) Math.ceil((px1 - GX0) / CELL - 0.02) - 1);
        int j0 = Math.max(0, (int) Math.floor((py0 - GY0) / CELL + 0.02)), j1 = Math.min(H - 1, (int) Math.ceil((py1 - GY0) / CELL - 0.02) - 1);
        for (int j = j0; j <= j1; j++) {
            for (int i = i0; i <= i1; i++) {
                if (SWEPT[j * W + i]) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The trough turned {@code turn} degrees off the zenith (negative: its east side down), as a solid shape in its block's
     * space, roughly: every cell of a two-pixel grid any of it is in, a row's cells side by side joined - a staircase where
     * a strip slants, its dish open. For SolarTroughBlock's collision (the user, 2026-12-02: players walked through it).
     */
    public static VoxelShape solid(float turn) {
        double a = Math.toRadians(turn), cos = Math.cos(a), sin = Math.sin(a);
        boolean[] filled = new boolean[SNX * SNY];
        for (float[] p : PROFILE) {
            double x = p[0] * cos - p[1] * sin + AXLE_X, y = p[0] * sin + p[1] * cos + AXLE_Y;
            int i = (int) Math.floor((x - SX0) / SOLID_CELL), j = (int) Math.floor(y / SOLID_CELL);
            if (i >= 0 && i < SNX && j >= 0 && j < SNY) {
                filled[j * SNX + i] = true;
            }
        }
        VoxelShape shape = Shapes.empty();
        for (int j = 0; j < SNY; j++) {
            for (int i = 0; i < SNX; i++) {
                if (!filled[j * SNX + i]) {
                    continue;
                }
                int end = i;
                while (end + 1 < SNX && filled[j * SNX + end + 1]) {
                    end++;
                }
                shape = Shapes.joinUnoptimized(shape, Shapes.box((SX0 + i * SOLID_CELL) / 16.0, j * SOLID_CELL / 16.0, 0,
                        (SX0 + (end + 1) * SOLID_CELL) / 16.0, (j + 1) * SOLID_CELL / 16.0, 1), BooleanOp.OR);
                i = end;
            }
        }
        return shape.optimize();
    }

    /**
     * Whether anything is in the way of the trough of a Solar Trough at {@code pos}: a block whose shape its sweep reaches
     * (air and what a block set down replaces - grass, a thin snow layer - are not), or another trough two blocks east or
     * west at its height.
     */
    public static boolean inTheWay(BlockGetter level, BlockPos pos) {
        for (int[] cell : CELLS) {
            BlockPos at = pos.offset(cell[0], cell[1], 0);
            if (level instanceof net.minecraft.world.level.Level world && !world.isLoaded(at)) {
                continue; // nothing loaded for a look (the trough's own chunk is ticking, so those beside it are in)
            }
            BlockState state = level.getBlockState(at);
            if (state.isAir() || state.canBeReplaced()) {
                continue;
            }
            for (AABB box : state.getShape(level, at).toAabbs()) {
                if (touches(cell[0], cell[1], box.minX, box.minY, box.maxX, box.maxY)) {
                    return true;
                }
            }
        }
        return troughAt(level, pos.east(2)) || troughAt(level, pos.west(2));
    }

    private static boolean troughAt(BlockGetter level, BlockPos at) {
        return !(level instanceof net.minecraft.world.level.Level world && !world.isLoaded(at)) && level.getBlockState(at).getBlock() instanceof SolarTroughBlock;
    }

    /** The blocks, as {dx, dy} from a trough's, its sweep reaches: for tests. */
    public static List<int[]> cells() {
        return List.copyOf(CELLS);
    }
}

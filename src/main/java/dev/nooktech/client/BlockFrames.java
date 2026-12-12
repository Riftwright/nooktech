package dev.nooktech.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.nookworks.client.render.WorkOutline;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Blocks boxed in the world, side by side one box: a faint skin over the faces no other of them covers, and thin bars
 * along the edges where their outline bends - the blocks in a cable's way (ObstacleMarks), and the bricks a furnace still
 * wants (FurnaceGuideFrames). Nookworks' WorkOutline rims one side of a spread of blocks, the face a tool clicked; these
 * are seen from every side.
 */
final class BlockFrames {
    /** How far the skin stands out of the blocks' faces, how thick an edge's bar is, and a seam's. */
    private static final double OUT = 0.01;
    private static final double BAR = 0.05;
    private static final double SEAM = 0.02;

    /** One bar, along {@code axis} from the corner of a block {@code from}: an edge of the outline, or a seam between two blocks. */
    private record Bar(BlockPos from, Direction.Axis axis, boolean seam) {}

    private record Face(BlockPos block, Direction side) {}

    /**
     * Boxes {@code blocks}: their skin {@code fill}, their outline's edges {@code edge}, and the seams between two of them
     * side by side, thinner, {@code seam} (0 for none). Through Nookworks' WorkOutline: drawn into debugQuads here, it
     * would not be seen under an Iris shader pack; there it is drawn over the pack's picture.
     */
    static void submit(SubmitCustomGeometryEvent event, Set<BlockPos> blocks, int fill, int edge, int seam) {
        if (blocks.isEmpty()) {
            return;
        }
        // from one of the blocks, not the world's origin: far from it a bar's width is lost in a float
        BlockPos origin = blocks.iterator().next();
        Set<BlockPos> cells = new HashSet<>();
        blocks.forEach(pos -> cells.add(pos.subtract(origin)));
        Vec3 eye = event.getLevelRenderState().cameraRenderState.pos.subtract(Vec3.atLowerCornerOf(origin));
        List<Face> faces = new ArrayList<>();
        Set<Bar> bars = new HashSet<>();
        for (BlockPos cell : cells) {
            for (Direction side : Direction.values()) {
                if (!cells.contains(cell.relative(side))) {
                    faces.add(new Face(cell, side));
                }
            }
            for (Direction.Axis axis : Direction.Axis.values()) {
                for (int u = 0; u < 2; u++) {
                    for (int v = 0; v < 2; v++) {
                        Bar bar = bar(cells, cell, axis, u, v);
                        if (bar != null && (!bar.seam() || seam != 0)) {
                            bars.add(bar);
                        }
                    }
                }
            }
        }
        // the furthest first, so a face seen through a nearer one shows through it from every side
        faces.sort(Comparator.comparingDouble((Face face) -> eye.distanceToSqr(Vec3.atCenterOf(face.block()).relative(face.side(), 0.5))).reversed());
        WorkOutline.submit(event, origin, (at, out) -> {
            for (Face face : faces) {
                quad(at, out, box(face.block(), cells), face.side(), fill);
            }
            for (Bar bar : bars) {
                draw(at, out, bar, bar.seam() ? SEAM : BAR, bar.seam() ? seam : edge);
            }
        });
    }

    /**
     * What is drawn along a block's edge on {@code axis}, at the low (0) or high (1) side of the other two axes: a bar only
     * where the boxed blocks' outline bends there - of the four cells round the edge, one or three boxed, or two across from
     * each other; a seam where two lie side by side (the user, 2026-11-04: lines stood out past an inside corner when each
     * block's own edges were drawn); nothing inside them.
     */
    private static @org.jspecify.annotations.Nullable Bar bar(Set<BlockPos> blocks, BlockPos pos, Direction.Axis axis, int u, int v) {
        Direction[] across = across(axis, u, v);
        boolean one = blocks.contains(pos.relative(across[0]));
        boolean two = blocks.contains(pos.relative(across[1]));
        boolean diagonal = blocks.contains(pos.relative(across[0]).relative(across[1]));
        int boxed = 1 + (one ? 1 : 0) + (two ? 1 : 0) + (diagonal ? 1 : 0);
        if (boxed == 4) {
            return null;
        }
        BlockPos from = switch (axis) {
            case X -> pos.offset(0, u, v);
            case Y -> pos.offset(u, 0, v);
            case Z -> pos.offset(u, v, 0);
        };
        return new Bar(from, axis, boxed == 2 && !diagonal);
    }

    /** The two faces meeting at a block's edge along {@code axis}, at the low (0) or high (1) side of the other two axes. */
    private static Direction[] across(Direction.Axis axis, int u, int v) {
        return switch (axis) {
            case X -> new Direction[] {u == 0 ? Direction.DOWN : Direction.UP, v == 0 ? Direction.NORTH : Direction.SOUTH};
            case Y -> new Direction[] {u == 0 ? Direction.WEST : Direction.EAST, v == 0 ? Direction.NORTH : Direction.SOUTH};
            case Z -> new Direction[] {u == 0 ? Direction.WEST : Direction.EAST, v == 0 ? Direction.DOWN : Direction.UP};
        };
    }

    /** A bar {@code thick}, every face of it, centred on the block's edge (half of it out past the skin). */
    private static void draw(PoseStack.Pose at, VertexConsumer out, Bar bar, double thick, int colour) {
        float half = (float) (thick / 2);
        float x = bar.from().getX();
        float y = bar.from().getY();
        float z = bar.from().getZ();
        float[] box = {x - half, y - half, z - half, x + half, y + half, z + half};
        box[3 + bar.axis().ordinal()] += 1;
        for (Direction side : Direction.values()) {
            quad(at, out, box, side, colour);
        }
    }

    /**
     * A block's box pushed out a hair, so it shows over the block's own faces: x0, y0, z0, x1, y1, z1 - but not toward a
     * neighbour boxed too, whose faces would overlap it there in a darker seam.
     */
    private static float[] box(BlockPos pos, Set<BlockPos> blocks) {
        return new float[] {pos.getX() - out(blocks, pos, Direction.WEST), pos.getY() - out(blocks, pos, Direction.DOWN),
            pos.getZ() - out(blocks, pos, Direction.NORTH), pos.getX() + 1 + out(blocks, pos, Direction.EAST),
            pos.getY() + 1 + out(blocks, pos, Direction.UP), pos.getZ() + 1 + out(blocks, pos, Direction.SOUTH)};
    }

    private static float out(Set<BlockPos> blocks, BlockPos pos, Direction side) {
        return blocks.contains(pos.relative(side)) ? 0 : (float) OUT;
    }

    /** The face {@code side} of the box {@code b} (x0, y0, z0, x1, y1, z1). */
    private static void quad(PoseStack.Pose at, VertexConsumer out, float[] b, Direction side, int colour) {
        float x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
        float[][] corners = switch (side) {
            case DOWN -> new float[][] {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}};
            case UP -> new float[][] {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}};
            case NORTH -> new float[][] {{x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}};
            case SOUTH -> new float[][] {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
            case WEST -> new float[][] {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}};
            case EAST -> new float[][] {{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}};
        };
        for (float[] c : corners) {
            out.addVertex(at, c[0], c[1], c[2]).setColor(colour);
        }
    }

    private BlockFrames() {}
}

package dev.nooktech.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.nooktech.NookTech;
import dev.nooktech.TecNetwork;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import dev.nookworks.client.render.WorkOutline;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * The blocks in the way of a cable its player was refused (TecNetwork.Obstacles), shown for four seconds: a cool light
 * swept along where the cable would hang, end to end, twice; and the blocks in the way boxed in red - a glass-like box
 * round them, its faces faintly filled and pulsing, its edges bright, blocks side by side one box (their shared faces
 * and edges left out) - as the user sketched it, 2026-11-04 (「四角く囲う感じがいいな」, a picture of a pale box round
 * a block; red or blue rather than its green). Particles first (「視認性もよくておしゃれに」): specks, then a fiery
 * fuzz; a box reads at once, by day or night.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ObstacleMarks {
    /** How long a showing lasts, in ticks. */
    static final int LIFE = 80;
    /** How long one sweep along the cable takes, and how often a block's edges are traced again. */
    private static final int SWEEP = 30;
    private static final int WAY = 0xA8E4FF;
    /** The box: its faces' red, its edges' brighter. */
    private static final int FILL = 0xFF3A2E;
    private static final int EDGE = 0xFF6A55;
    private static final double OUT = 0.01;
    /** How thick a box's edges are drawn. */
    private static final double BAR = 0.05;
    private static final List<Mark> MARKS = new ArrayList<>();

    private static final class Mark {
        final TecNetwork.Obstacles shown;
        int age;

        Mark(TecNetwork.Obstacles shown) {
            this.shown = shown;
        }
    }

    public static void show(TecNetwork.Obstacles obstacles) {
        MARKS.clear(); // the latest try is the one that matters
        MARKS.add(new Mark(obstacles));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            MARKS.clear();
            return;
        }
        if (minecraft.isPaused() || MARKS.isEmpty()) {
            return;
        }
        MARKS.removeIf(mark -> {
            draw(level, mark.shown, mark.age);
            return ++mark.age >= LIFE;
        });
    }

    private static void draw(ClientLevel level, TecNetwork.Obstacles shown, int age) {
        // the way: a short trail racing along the cable's curve, twice
        int sweep = age % (SWEEP + 10);
        if (sweep < SWEEP && age < 2 * (SWEEP + 10)) {
            double t0 = sweep / (double) SWEEP;
            double t1 = (sweep + 1) / (double) SWEEP;
            Vec3 a = ZiplineAnchorBlockEntity.at(shown.from(), shown.to(), t0);
            Vec3 b = ZiplineAnchorBlockEntity.at(shown.from(), shown.to(), t1);
            for (int i = 0; i < 3; i++) {
                Vec3 p = a.lerp(b, i / 3.0);
                level.addAlwaysVisibleParticle(new TrailParticleOption(b, WAY, 6), true, p.x, p.y, p.z, 0, 0, 0);
            }
            level.addAlwaysVisibleParticle(new DustParticleOptions(WAY, 0.8F), true, a.x, a.y, a.z, 0, 0, 0);
        }
    }

    /** Each frame: the boxes, camera-relative, fading in over a few ticks and out over the last ten. */
    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        if (MARKS.isEmpty()) {
            return;
        }
        Mark mark = MARKS.getFirst();
        float fade = Math.min(1.0F, Math.min((mark.age + 1) / 4.0F, (LIFE - mark.age) / 10.0F));
        if (fade <= 0) {
            return;
        }
        Set<BlockPos> blocks = new HashSet<>(mark.shown.blocks());
        float pulse = 0.5F + 0.5F * Mth.sin((mark.age + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)) * 0.35F);
        int fill = ARGB.color(Math.round((0x30 + 0x28 * pulse) * fade), FILL);
        int edge = ARGB.color(Math.round(0xFF * fade), EDGE); // opaque: an edge drawn from two blocks shows no darker
        // through Nookworks' WorkOutline (since its 1.5), from the world's origin as the blocks are given: drawn into
        // debugQuads here, the marks were not seen under an Iris shader pack; there they are drawn over the pack's picture
        WorkOutline.submit(event, BlockPos.ZERO, (at, out) -> {
            for (BlockPos pos : blocks) {
                for (Direction side : Direction.values()) {
                    if (!blocks.contains(pos.relative(side))) {
                        quad(at, out, box(pos, blocks), side, fill);
                    }
                }
                // its edges as thin bars, only where the boxed blocks' outline bends there: of the four cells round the
                // edge, one or three boxed, or two across from each other - not a seam between two side by side (the
                // user, 2026-11-04: lines stood out past an inside corner when each block's own edges were drawn)
                for (Direction.Axis axis : Direction.Axis.values()) {
                    for (int u = 0; u < 2; u++) {
                        for (int v = 0; v < 2; v++) {
                            Direction[] across = across(axis, u, v);
                            boolean one = blocks.contains(pos.relative(across[0]));
                            boolean two = blocks.contains(pos.relative(across[1]));
                            boolean diagonal = blocks.contains(pos.relative(across[0]).relative(across[1]));
                            int boxed = 1 + (one ? 1 : 0) + (two ? 1 : 0) + (diagonal ? 1 : 0);
                            if (boxed == 1 || boxed == 3 || boxed == 2 && diagonal) {
                                bar(at, out, pos, axis, u, v, edge);
                            }
                        }
                    }
                }
            }
        });
    }

    /** The two faces meeting at a block's edge along {@code axis}, at the low (0) or high (1) side of the other two axes. */
    private static Direction[] across(Direction.Axis axis, int u, int v) {
        return switch (axis) {
            case X -> new Direction[] {u == 0 ? Direction.DOWN : Direction.UP, v == 0 ? Direction.NORTH : Direction.SOUTH};
            case Y -> new Direction[] {u == 0 ? Direction.WEST : Direction.EAST, v == 0 ? Direction.NORTH : Direction.SOUTH};
            case Z -> new Direction[] {u == 0 ? Direction.WEST : Direction.EAST, v == 0 ? Direction.DOWN : Direction.UP};
        };
    }

    /** An edge drawn as a bar {@link #BAR} thick, every face of it, centred on the block's edge (half of it out past the fill). */
    private static void bar(PoseStack.Pose at, VertexConsumer out, BlockPos pos, Direction.Axis axis, int u, int v, int colour) {
        double lo = -BAR / 2, hi = 1 + BAR / 2;
        double[] min = new double[3];
        double[] max = new double[3];
        int a = axis.ordinal();
        int b = a == 0 ? 1 : 0;
        int c = a == 2 ? 1 : 2;
        min[a] = lo;
        max[a] = hi;
        double pu = u;
        double pv = v;
        min[b] = pu - BAR / 2;
        max[b] = pu + BAR / 2;
        min[c] = pv - BAR / 2;
        max[c] = pv + BAR / 2;
        float[] box = {(float) (pos.getX() + min[0]), (float) (pos.getY() + min[1]), (float) (pos.getZ() + min[2]),
            (float) (pos.getX() + max[0]), (float) (pos.getY() + max[1]), (float) (pos.getZ() + max[2])};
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

    private ObstacleMarks() {}
}

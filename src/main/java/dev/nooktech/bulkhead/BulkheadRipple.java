package dev.nooktech.bulkhead;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * The ripple a strike sends across a Plasma Bulkhead (the user, 2026-12-11: 「叩いたらその部分だけ一時的に波紋状に色が薄く
 * なったり」, 「波紋状に、ブロックのテクスチャが変わっていくイメージ」, then a picture: 「試しにこんな感じで作ってみて」): the
 * membrane's own pixels changing - square rings a pixel thin spreading out from the pixel struck, three, each fainter
 * than the one before; a bright point where it struck, a few pixels glinting round it; and behind the rings a haze, a
 * hue apart from the wall, fading. All on the pixel grid of the membrane's texture, and only where the membrane is.
 * Which panels it crosses and how each pixel stands at each moment, here (the client draws them:
 * client.BulkheadRippleParticle).
 */
public final class BulkheadRipple {
    /** Pixels a block, and a panel's side in pixels (a panel: a quarter of a block's face). */
    public static final int PX = 16;
    public static final int PANEL = 8;
    /** How fast the rings spread, in pixels a tick. */
    public static final double SPEED = 2.4;
    /** How many rings, and the ticks between them. */
    public static final int RINGS = 3;
    public static final double APART = 3.0;
    /** Ticks the bright point lasts, and the glints round it. */
    public static final double POINT = 6.0;
    public static final double SPARKS = 8.0;
    /** Ticks the haze holds, then fades over. */
    public static final double HAZE_HOLD = 6.0;
    public static final double HAZE_FADE = 12.0;

    /** A panel of membrane: its middle (in the membrane's middle plane), and its first pixel along the plane's two axes. */
    public record Panel(Vec3 centre, int u0, int v0) {}

    /** Panels the client shows at once at most, of all the ripples still running (one may be larger, shown alone). */
    public static final int PANEL_BUDGET = 400;

    /**
     * The ripples a client is showing, so a wall struck again and again - a Wither's skulls on its cage, two ripples each -
     * shows no more than {@link #PANEL_BUDGET} panels at once: a ripple past it is not shown (the 1.3.0 review). Each is
     * kept until it has run out, so nothing is left counted when a world closes with ripples running.
     */
    public static final class Showing {
        /** Each ripple's start, end (game ticks) and panels. */
        private final java.util.ArrayDeque<long[]> live = new java.util.ArrayDeque<>();
        private int panels;

        /** Whether a ripple of {@code count} panels lasting {@code lasts} ticks may be shown at {@code now}; counted if so. */
        public boolean take(long now, int count, int lasts) {
            this.live.removeIf(r -> {
                boolean gone = r[1] <= now || r[0] > now; // run out, or the clock ran back (another world)
                if (gone) {
                    this.panels -= (int) r[2];
                }
                return gone;
            });
            if (this.panels > 0 && this.panels + count > PANEL_BUDGET) {
                return false;
            }
            this.live.add(new long[] {now, now + lasts, count});
            this.panels += count;
            return true;
        }
    }

    private BulkheadRipple() {}

    /** The pixel a coordinate falls in, counted from the world's origin. */
    public static int pixel(double coordinate) {
        return Mth.floor(coordinate * PX);
    }

    /**
     * The panels a ripple from {@code at} crosses, out to {@code reach} pixels (square: along either axis): those of the
     * membrane facing along {@code normal} in the plane through {@code cell}, as the blocks there hold them (Plasma
     * Bulkhead's quarters, a node's fins) - so it runs on across faces side by side in one plane, and stops at the
     * membrane's edge.
     */
    public static List<Panel> panels(BlockGetter level, BlockPos cell, Direction.Axis normal, Vec3 at, int reach) {
        Direction.Axis[] plane = PlasmaBulkheadBlock.planeAxes(normal);
        int su = pixel(at.get(plane[0]));
        int sv = pixel(at.get(plane[1]));
        double middle = cell.get(normal) + 0.5;
        List<Panel> panels = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int[] xyz = {cell.getX(), cell.getY(), cell.getZ()};
        for (int a = Math.floorDiv(su - reach, PX); a <= Math.floorDiv(su + reach, PX); a++) {
            for (int b = Math.floorDiv(sv - reach, PX); b <= Math.floorDiv(sv + reach, PX); b++) {
                xyz[plane[0].ordinal()] = a;
                xyz[plane[1].ordinal()] = b;
                int mask = PlasmaBulkheadBlock.held(level, pos.set(xyz[0], xyz[1], xyz[2]));
                for (int hu = 0; hu < 2; hu++) {
                    for (int hv = 0; hv < 2; hv++) {
                        if ((mask & 1 << PlasmaBulkheadBlock.bit(normal, hu, hv)) == 0) {
                            continue;
                        }
                        int u0 = a * PX + hu * PANEL;
                        int v0 = b * PX + hv * PANEL;
                        if (Math.max(gap(u0, su), gap(v0, sv)) <= reach) {
                            double[] c = new double[3];
                            c[normal.ordinal()] = middle;
                            c[plane[0].ordinal()] = (u0 + PANEL / 2.0) / PX;
                            c[plane[1].ordinal()] = (v0 + PANEL / 2.0) / PX;
                            panels.add(new Panel(new Vec3(c[0], c[1], c[2]), u0, v0));
                        }
                    }
                }
            }
        }
        return panels;
    }

    /** How many pixels from {@code from} to the nearest of the panel's starting at {@code first}. */
    private static int gap(int first, int from) {
        return from < first ? first - from : Math.max(0, from - (first + PANEL - 1));
    }

    /** The radius in pixels (square, along either axis) of ring {@code k}, {@code ticks} after the strike; -1 while it is not yet out or once it has gone past {@code reach}. */
    public static int ring(int k, double ticks, int reach) {
        double t = ticks - k * APART;
        if (t < 0.0) {
            return -1;
        }
        int r = 1 + (int) (t * SPEED);
        return r > reach ? -1 : r;
    }

    /** How strong ring {@code k} is at radius {@code r}: the first the brightest, each fainter as it spreads. */
    public static double ringStrength(int k, int r, int reach) {
        double out = (double) r / reach;
        return (1.0 - 0.3 * k) * (1.0 - out * out);
    }

    /** How strong the haze is {@code c} pixels (square) from the pixel struck, {@code ticks} after: behind the first ring, deeper toward the middle, fading. */
    public static double haze(int c, double ticks, int reach) {
        double front = 1.0 + ticks * SPEED;
        if (c > front || c > reach) {
            return 0.0;
        }
        double fade = ticks < HAZE_HOLD ? 1.0 : Math.max(0.0, 1.0 - (ticks - HAZE_HOLD) / HAZE_FADE);
        double out = (double) c / reach;
        return fade * (1.0 - out) * (0.55 + 0.45 * (1.0 - c / front));
    }

    /** How bright the point struck is {@code c} pixels from it, {@code ticks} after: the pixel and those round it, briefly. */
    public static double point(int c, double ticks) {
        if (c > 1 || ticks >= POINT) {
            return 0.0;
        }
        return (c == 0 ? 1.0 : 0.7) * (1.0 - ticks / POINT);
    }

    /** Whether pixel {@code u, v}, {@code c} pixels from the point struck, glints {@code ticks} after: a few near it, flickering, at first. */
    public static boolean spark(int u, int v, int c, double ticks) {
        return ticks < SPARKS && c >= 3 && c <= 12 && Math.floorMod(scatter(u, v, (int) (ticks / 2)), 29) == 0;
    }

    /** Whether pixel {@code u, v} of ring {@code k} is one of its few breaks. */
    public static boolean broken(int u, int v, int k) {
        return Math.floorMod(scatter(u, v, k + 7), 11) == 0;
    }

    /** How strong the haze's two-pixel square starting at pixel {@code u, v} is beside the next: 0.7 to 1, steady. */
    public static double grain(int u, int v) {
        return 0.7 + 0.3 * Math.floorMod(scatter(u, v, 3), 1000) / 999.0;
    }

    /** Ticks a ripple out to {@code reach} pixels lasts. */
    public static int lasts(int reach) {
        return Mth.ceil(Math.max((RINGS - 1) * APART + reach / SPEED, HAZE_HOLD + HAZE_FADE)) + 1;
    }

    private static int scatter(int u, int v, int salt) {
        int h = u * 73856093 ^ v * 19349663 ^ salt * 83492791;
        h ^= h >>> 13;
        return h * 1274126177;
    }
}

package dev.nooktech.zipline;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Finding the zipline cable a player reaches up to with a handle, and where on it they hang. A cable is caught over the
 * player's head - the one they look at, or else the nearest over them - at the point right above them: never one off
 * to the side or below, which would pull them across to it, nor one a jump and a grab would not reach for what stands
 * between (a pane, a fence, a wall, an anchor's post). Also the cable a pair of shears is held to
 * ({@link #pickToCut}), and what stands in the way of one about to be strung ({@link #inTheWay}): the same curve as the
 * one drawn and ridden, so the three always agree.
 */
public final class ZiplineSpans {
    /** How far from the eye a cable looked at can be, and how close to the line of sight (a server, judging a catch its
     * player's game already made, a little looser). */
    static final double REACH = 4.5;
    public static final double NEAR = 0.6;
    public static final double NEAR_SERVER = 1.0;
    /** How far off to the side, across the ground, the point of a cable over a player may be. */
    static final double UNDER = 1.5;
    /** How far a catch may lift a player: a jump's height (jump and catch it, if it hangs higher). */
    static final double LIFT = 1.3;
    /** A cable whose ends are no further apart in height than this is level: ridden the way the rider faces. */
    static final double LEVEL = 0.25;
    /**
     * On a sloping cable, the least of a ride there must be left, in blocks, for a catch to be one: with less the rider
     * is by its lower anchor, and is told so (half the whole ride on a cable too short for this).
     */
    static final double LOWER_END = 2.0;
    /** How near a look has to pass a cable for shears to cut it: a little more than its thickness, as a wire's. */
    static final double CUT_NEAR = 0.25;
    private static final int SAMPLES = 96;

    /** A cable: its two anchors (their feet). */
    public record Cable(BlockPos from, BlockPos to) {}

    /**
     * A cable looked at: its anchors, how far along from {@code from} to {@code to} the point looked at is, and how far
     * from the eye.
     */
    public record Pick(BlockPos from, BlockPos to, double t, double distance) {}

    /** A ride to begin: from the anchor it runs from to the one it runs to, from {@code t} of the way along. */
    public record Catch(BlockPos from, BlockPos to, double t) {}

    /**
     * What reaching up with a handle comes to: a ride, or why not (the key of the message to tell, under
     * message.nooktech.zipline_handle) when the player plainly reached for a cable.
     */
    public record Reach(@Nullable Catch ride, @Nullable String refusal) {
        static Reach refused(String why) {
            return new Reach(null, why);
        }
    }

    /** The cables strung from the anchors in loaded chunks round {@code at}, each once - never loading a chunk. */
    public static Set<Cable> near(Level level, BlockPos at) {
        int radius = ZiplineAnchorBlockEntity.REACH / 16 + 1;
        ChunkPos centre = ChunkPos.containing(at);
        Set<Cable> cables = new LinkedHashSet<>();
        for (int cx = centre.x() - radius; cx <= centre.x() + radius; cx++) {
            for (int cz = centre.z() - radius; cz <= centre.z() + radius; cz++) {
                if (!(level.getChunk(cx, cz, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof ZiplineAnchorBlockEntity anchor) {
                        BlockPos pos = anchor.getBlockPos();
                        for (BlockPos far : anchor.cables()) {
                            // each cable once, whichever of its anchors is found (the other may be out of the loaded world)
                            cables.add(pos.asLong() < far.asLong() ? new Cable(pos, far) : new Cable(far.immutable(), pos));
                        }
                    }
                }
            }
        }
        return cables;
    }

    /** The cable nearest along the player's line of sight, within reach and {@code near} of it; null when none. */
    public static @Nullable Pick pick(Level level, Player player, double near) {
        return pick(near(level, player.blockPosition()), player, near, REACH);
    }

    /**
     * The cable a player holding shears looks at: within their reach and nearer than any block, their line of sight
     * passing close by it ({@link #CUT_NEAR}); null when none. Read from the anchors already loaded round them.
     */
    public static @Nullable Pick pickToCut(Level level, Player player) {
        Vec3 eye = player.getEyePosition();
        double reach = player.blockInteractionRange();
        HitResult block = level.clip(new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(reach)), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        double limit = block.getType() == HitResult.Type.MISS ? reach : block.getLocation().distanceTo(eye);
        return pick(near(level, player.blockPosition()), player, CUT_NEAR, limit);
    }

    /**
     * The cable nearest along the player's line of sight among {@code cables}, no further than {@code limit} from the eye
     * and within {@code near} of the line; null when none. Looked along at least eight times a block.
     */
    private static @Nullable Pick pick(Set<Cable> cables, Player player, double near, double limit) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Pick best = null;
        for (Cable cable : cables) {
            Vec3 a = ZiplineAnchorBlockEntity.tie(cable.from());
            Vec3 b = ZiplineAnchorBlockEntity.tie(cable.to());
            int samples = Math.max(SAMPLES, Mth.ceil(a.distanceTo(b) * 8));
            for (int i = 0; i <= samples; i++) {
                double t = i / (double) samples;
                Vec3 to = ZiplineAnchorBlockEntity.at(a, b, t).subtract(eye);
                double along = to.dot(look);
                if (along < 0 || along > limit || best != null && along >= best.distance()) {
                    continue;
                }
                if (to.subtract(look.scale(along)).length() <= near) {
                    best = new Pick(cable.from(), cable.to(), t, along);
                }
            }
        }
        return best;
    }

    /**
     * What stands in the way of a cable from the anchor at {@code a} to the one at {@code b} (their feet): a block it
     * would be drawn through (whatever a player bumps into), not counting the anchors' own blocks; its place, or null.
     * Looked at sixteen times a block along the cable as it hangs, as Nookworks' rope is looked along. What is set down
     * in a cable's way once it is strung is let be (a rider stops at it).
     */
    public static @Nullable BlockPos inTheWay(BlockGetter level, BlockPos a, BlockPos b) {
        List<BlockPos> found = allInTheWay(level, a, b, 1);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Every block in a cable's way, as {@link #inTheWay} finds the first, nearest {@code a} first, up to {@code most}: the blocks shown to the player refused. */
    public static List<BlockPos> allInTheWay(BlockGetter level, BlockPos a, BlockPos b, int most) {
        Set<BlockPos> found = new LinkedHashSet<>();
        Vec3 from = ZiplineAnchorBlockEntity.tie(a);
        Vec3 to = ZiplineAnchorBlockEntity.tie(b);
        int steps = Math.max(2, Mth.ceil(from.distanceTo(to) * 16));
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        for (int i = 1; i < steps && found.size() < most; i++) {
            Vec3 point = ZiplineAnchorBlockEntity.at(from, to, i / (double) steps);
            cell.set(Mth.floor(point.x), Mth.floor(point.y), Mth.floor(point.z));
            if (ownBlock(cell, a) || ownBlock(cell, b)) {
                continue;
            }
            VoxelShape shape = level.getBlockState(cell).getCollisionShape(level, cell);
            if (!shape.isEmpty() && inside(shape, point.subtract(cell.getX(), cell.getY(), cell.getZ()))) {
                found.add(cell.immutable());
            }
        }
        return List.copyOf(found);
    }

    /** Whether {@code cell} is a block of the anchor standing on {@code foot}. */
    private static boolean ownBlock(BlockPos cell, BlockPos foot) {
        return cell.getX() == foot.getX() && cell.getZ() == foot.getZ() && cell.getY() >= foot.getY()
                && cell.getY() < foot.getY() + ZiplineAnchorBlock.HEIGHT;
    }

    /** Whether {@code point}, in a block's own space, lies inside {@code shape} (not just on its face). */
    private static boolean inside(VoxelShape shape, Vec3 point) {
        double e = 1.0E-4;
        for (AABB box : shape.toAabbs()) {
            if (point.x > box.minX + e && point.x < box.maxX - e && point.y > box.minY + e && point.y < box.maxY - e
                    && point.z > box.minZ + e && point.z < box.maxZ - e) {
                return true;
            }
        }
        return false;
    }

    /** How far along the cable from {@code a} to {@code b} the point right over {@code at} is (0 to 1). */
    static double over(Vec3 a, Vec3 b, Vec3 at) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double across = dx * dx + dz * dz;
        return across < 1.0E-9 ? 0 : Math.clamp(((at.x - a.x) * dx + (at.z - a.z) * dz) / across, 0, 1);
    }

    /**
     * What a player using a handle reaches: the cable over them they look at, or else the nearest over them, caught right
     * over their head and ridden downhill (on a level cable, the way they face) - or why not, when they reached for one
     * that will not do; null when there is no cable about at all. {@code near} is how close to the line of sight a cable
     * counts as looked at.
     */
    public static @Nullable Reach reach(Level level, Player player, double near) {
        Set<Cable> cables = near(level, player.blockPosition());
        if (cables.isEmpty()) {
            return null;
        }
        Pick looked = pick(cables, player, near, REACH);
        Vec3 feet = player.position();
        double eye = player.getEyeY();
        Cable chosen = null;
        double closest = Double.MAX_VALUE;
        for (Cable cable : cables) {
            Vec3 a = ZiplineAnchorBlockEntity.tie(cable.from());
            Vec3 b = ZiplineAnchorBlockEntity.tie(cable.to());
            Vec3 point = ZiplineAnchorBlockEntity.at(a, b, over(a, b, feet));
            double aside = Math.hypot(point.x - feet.x, point.z - feet.z);
            if (aside > UNDER || point.y <= eye || point.y - eye > REACH) {
                continue;
            }
            if (looked != null && looked.from().equals(cable.from()) && looked.to().equals(cable.to())) {
                chosen = cable;
                break;
            }
            if (aside < closest) {
                closest = aside;
                chosen = cable;
            }
        }
        if (chosen == null) {
            return looked != null ? Reach.refused("under") : null;
        }
        BlockPos from = chosen.from();
        BlockPos to = chosen.to();
        Vec3 a = ZiplineAnchorBlockEntity.tie(from);
        Vec3 b = ZiplineAnchorBlockEntity.tie(to);
        // downhill; on a level cable the way the player faces (not looks: they may be looking straight up at it)
        Vec3 facing = Vec3.directionFromRotation(0, player.getYRot());
        boolean forward = Math.abs(a.y - b.y) > LEVEL ? b.y < a.y : b.subtract(a).dot(facing) >= 0;
        if (!forward) {
            BlockPos swap = from;
            from = to;
            to = swap;
            Vec3 tie = a;
            a = b;
            b = tie;
        }
        double across = Math.hypot(b.x - a.x, b.z - a.z);
        if (across < 2 * ZiplineTrolley.END + 0.5) {
            return Reach.refused("at_end"); // anchors (nearly) one over the other: no way along it to ride
        }
        double start = Math.max(over(a, b, feet), ZiplineTrolley.END / across);
        double stop = 1 - ZiplineTrolley.END / across;
        double left = (stop - start) * across;
        // a sloping cable is ridden down only: by its lower anchor a catch was a ride of a moment, its rider set down again
        // with nothing said (the user, 2026-12-22) - they are told it is the lower end. Reckoned along the cable, not
        // across the ground: a steep one's last two blocks across are a long way down yet
        double slope = a.distanceTo(b) / across;
        if (Math.abs(a.y - b.y) > LEVEL
                && (left < 0.5 || left * slope < Math.max(0.5, Math.min(LOWER_END, (across - 2 * ZiplineTrolley.END) / 2 * slope)))) {
            return Reach.refused("lower_end");
        }
        if (left < 0.5) {
            return Reach.refused("at_end");
        }
        Vec3 point = ZiplineAnchorBlockEntity.at(a, b, start);
        if (Math.hypot(point.x - feet.x, point.z - feet.z) > UNDER) {
            // beside or behind the anchor it runs from: the nearest a ride starts to it is no catch over their head
            return Reach.refused("at_end");
        }
        double hang = point.y - ZiplineTrolley.hangOf(player);
        if (hang - feet.y > LIFT) {
            return Reach.refused("out_of_reach");
        }
        AABB box = player.getBoundingBox();
        Vec3 move = new Vec3(point.x - feet.x, hang - feet.y, point.z - feet.z);
        if (!ZiplineTrolley.roomFor(level, player, box.move(move)) || !ZiplineTrolley.handleRoom(level, player, point)
                || !reachable(level, player, box, move)) {
            return Reach.refused("no_room");
        }
        return new Reach(new Catch(from, to, start), null);
    }

    /**
     * Whether a player's body gets from where it stands to where it would hang, {@code move} away, as a jump and a grab
     * take it: up, across, then down onto the grip - straight up to the height it hangs at, or a jump's height
     * ({@link #LIFT}) over something low between, a step or a chest - with no block in its way. Hooking on sets the player
     * there at once (a passenger is put in its place), so this is what keeps it from being a way through a pane, bars, a
     * fence, a wall, a door or an anchor's post to a cable strung on their other side.
     */
    private static boolean reachable(Level level, Player player, AABB box, Vec3 move) {
        double rise = Math.max(0, move.y);
        return way(level, player, box, rise, move) || rise < LIFT && way(level, player, box, LIFT, move);
    }

    /** Whether the body in {@code box} passes up {@code rise}, then across, then up or down the rest of {@code move}. */
    private static boolean way(Level level, Player player, AABB box, double rise, Vec3 move) {
        Vec3 up = new Vec3(0, rise, 0);
        Vec3 across = new Vec3(move.x, 0, move.z);
        return leg(level, player, box, up) && leg(level, player, box.move(up), across)
                && leg(level, player, box.move(up).move(across), new Vec3(0, move.y - rise, 0));
    }

    private static boolean leg(Level level, Player player, AABB box, Vec3 move) {
        return move.lengthSqr() < 1.0E-12 || ZiplineTrolley.passes(level, player, box, move, null);
    }

    private ZiplineSpans() {}
}

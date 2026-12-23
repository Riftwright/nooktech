package dev.nooktech.wire;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The shape of a wire between two Utility Poles, on the server and the client alike: where it is tied - a conductor on
 * each of the crossarm's two insulators, the pair of a span joined insulator to insulator so they do not cross - and how
 * it hangs (a little slack, tauter than Nookworks' rope: a power line). The same shape is drawn, checked for what is in
 * its way when it is strung, and picked out of the air by a player's look when shears cut it, so the three always agree.
 */
public final class WireSpans {
    /**
     * How high on the top pole a conductor is tied: round its insulator's crown, the wire as thick as the crown is high
     * (UtilityPoleBlock's, 14.5 to 15.5 pixels).
     */
    public static final double TIE_Y = 15.0 / 16;
    /** How far out along the crossarm, each way from the pole's middle, the insulators stand. */
    public static final double INSULATOR = 6.0 / 16;
    /** How far a wire droops at its middle, per block of its length, and at the least: a third of a rope's. */
    private static final double SAG_PER_BLOCK = 0.022;
    private static final double MIN_SAG = 0.03;
    /** How near a look has to pass a conductor to be on it. */
    private static final double PICK_RADIUS = 0.25;
    /** A wire takes a Wire Coil for every this many blocks it runs across (and one at the least). */
    public static final int BLOCKS_PER_COIL = 8;

    private WireSpans() {}

    /**
     * The two insulators' tie points of a pole at {@code pos} standing as {@code state}: its crossarm lies across its
     * facing. A pole whose state is not known here (its chunk not loaded on a client) is taken as facing north.
     */
    public static Vec3[] insulators(BlockPos pos, @Nullable BlockState state) {
        Direction facing = state != null && state.getBlock() instanceof UtilityPoleBlock ? state.getValue(UtilityPoleBlock.FACING) : Direction.NORTH;
        Direction arm = facing.getClockWise();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + TIE_Y;
        double z = pos.getZ() + 0.5;
        double dx = Math.abs(arm.getStepX()) * INSULATOR;
        double dz = Math.abs(arm.getStepZ()) * INSULATOR;
        return new Vec3[] {new Vec3(x + dx, y, z + dz), new Vec3(x - dx, y, z - dz)};
    }

    /** The middle of a pole's top, between its insulators: where a span is reckoned from as one line. */
    public static Vec3 middle(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + TIE_Y, pos.getZ() + 0.5);
    }

    /**
     * The two conductors of the span from the pole at {@code a} to the one at {@code b}, each as its {@code a} end and its
     * {@code b} end: the insulators paired so the two are as short as they can be (side by side, not crossed), and the
     * same pair whichever end asks - each pole draws its own half of the span, and the halves meet.
     */
    public static Vec3[][] conductors(BlockPos a, @Nullable BlockState stateA, BlockPos b, @Nullable BlockState stateB) {
        Vec3[] at = insulators(a, stateA);
        Vec3[] bt = insulators(b, stateB);
        double straight = flat(at[0], bt[0]) + flat(at[1], bt[1]);
        double crossed = flat(at[0], bt[1]) + flat(at[1], bt[0]);
        // the insulators' order is the world's (east or south first) at both ends, so a tie is broken the same both ways
        return crossed < straight - 1.0E-6
                ? new Vec3[][] {{at[0], bt[1]}, {at[1], bt[0]}}
                : new Vec3[][] {{at[0], bt[0]}, {at[1], bt[1]}};
    }

    private static double flat(Vec3 p, Vec3 q) {
        return Math.hypot(p.x - q.x, p.z - q.z);
    }

    /** How far a wire from {@code a} to {@code b} hangs below the straight line at its middle. */
    public static double sag(Vec3 a, Vec3 b) {
        return MIN_SAG + SAG_PER_BLOCK * a.distanceTo(b);
    }

    /** The point {@code t} of the way along a wire from {@code a} to {@code b}; the same point from either end. */
    public static Vec3 at(Vec3 a, Vec3 b, double t) {
        return a.lerp(b, t).subtract(0, 4 * sag(a, b) * t * (1 - t), 0);
    }

    /** Wire Coils a span between the poles at {@code a} and {@code b} takes: one for every few blocks it runs across. */
    public static int coilsFor(BlockPos a, BlockPos b) {
        return Math.max(1, Mth.ceil(Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ()) / BLOCKS_PER_COIL));
    }

    /** What a span's two conductors and their droop take up, for culling. */
    public static AABB bounds(BlockPos a, BlockPos b) {
        Vec3 p = middle(a);
        Vec3 q = middle(b);
        return new AABB(p, q).expandTowards(0, -sag(p, q), 0).inflate(INSULATOR + 0.1);
    }

    /**
     * What stands in the way of a span from the pole at {@code a} to the one at {@code b}: a block either conductor would
     * be drawn through (whatever a player bumps into), not counting the two poles' own blocks; its place, or null. What
     * is set down in a wire's way once it is strung is let be, as Nookworks' rope lets it be.
     */
    public static @Nullable BlockPos inTheWay(BlockGetter level, BlockPos a, BlockPos b) {
        List<BlockPos> found = allInTheWay(level, a, b, 1);
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * Every block in a span's way, as {@link #inTheWay} finds the first, up to {@code most}: the blocks shown to the
     * player refused (the user, 2026-12-22: the wire said something was in its way and not what, where the wire rope
     * lights it).
     */
    public static List<BlockPos> allInTheWay(BlockGetter level, BlockPos a, BlockPos b, int most) {
        java.util.Set<BlockPos> found = new java.util.LinkedHashSet<>();
        Vec3[][] wires = conductors(a, level.getBlockState(a), b, level.getBlockState(b));
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        for (Vec3[] wire : wires) {
            int steps = Math.max(2, Mth.ceil(wire[0].distanceTo(wire[1]) * 16));
            for (int i = 1; i < steps && found.size() < most; i++) {
                Vec3 point = at(wire[0], wire[1], i / (double) steps);
                cell.set(Mth.floor(point.x), Mth.floor(point.y), Mth.floor(point.z));
                if (cell.equals(a) || cell.equals(b)) {
                    continue;
                }
                VoxelShape shape = level.getBlockState(cell).getCollisionShape(level, cell);
                if (!shape.isEmpty() && inside(shape, point.subtract(cell.getX(), cell.getY(), cell.getZ()))) {
                    found.add(cell.immutable());
                }
            }
        }
        return List.copyOf(found);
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

    /** The poles a span joins, and where on it a look met it (and how far from the eye). */
    public record Pick(BlockPos a, BlockPos b, Vec3 point, double distance) {}

    /**
     * The wire the player is looking at, within their reach and nearer than any block, or null: read from the poles in
     * the chunks round them that are loaded already (never loading one), on the server or the client alike.
     */
    public static @Nullable Pick pick(Level level, Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        double reach = player.blockInteractionRange();
        HitResult block = level.clip(new ClipContext(eye, eye.add(look.scale(reach)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        double limit = block.getType() == HitResult.Type.MISS ? reach : block.getLocation().distanceTo(eye);
        int radius = Mth.ceil((reach + UtilityPoleBlockEntity.REACH) / 16) + 1;
        ChunkPos centre = ChunkPos.containing(player.blockPosition());
        Pick best = null;
        for (int cx = centre.x() - radius; cx <= centre.x() + radius; cx++) {
            for (int cz = centre.z() - radius; cz <= centre.z() + radius; cz++) {
                if (!(level.getChunk(cx, cz, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) {
                    continue;
                }
                for (BlockEntity entity : List.copyOf(chunk.getBlockEntities().values())) {
                    if (!(entity instanceof UtilityPoleBlockEntity pole)) {
                        continue;
                    }
                    BlockPos a = pole.getBlockPos();
                    for (BlockPos b : new ArrayList<>(pole.wires())) {
                        if (a.asLong() > b.asLong() && level.isLoaded(b)) {
                            continue; // each span once, from its lower end, unless that end is not here to ask
                        }
                        for (Vec3[] wire : conductors(a, level.getBlockState(a), b, level.isLoaded(b) ? level.getBlockState(b) : null)) {
                            int steps = Math.max(8, Mth.ceil(wire[0].distanceTo(wire[1]) * 8));
                            for (int i = 1; i < steps; i++) {
                                Vec3 point = at(wire[0], wire[1], i / (double) steps);
                                Vec3 rel = point.subtract(eye);
                                double along = rel.dot(look);
                                if (along <= 0 || along > limit || best != null && along >= best.distance()) {
                                    continue;
                                }
                                if (rel.subtract(look.scale(along)).length() < PICK_RADIUS) {
                                    best = new Pick(a, b, point, along);
                                }
                            }
                        }
                    }
                }
            }
        }
        return best;
    }
}

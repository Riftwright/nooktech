package dev.nooktech.ropeway;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import dev.nookworks.Clamp;
import dev.nookworks.machine.MachineIO;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The ropeway's lay of the land: a line is a station, the towers its cable rests on, and another station, each cable
 * up to {@link #REACH} blocks long - any number of them, so a line is as long as its towers make it. The cable is a loop,
 * as a real material ropeway's haul rope is: two ropes side by side {@link #GAUGE} blocks either side of the line, round
 * the bull wheel at each station and over a sheave at each end of a tower's crossarm, so a gondola going out runs on the
 * rope at its right and one coming back on the other - they pass, never meet. Each rope sags as the zipline's cable does
 * (ZiplineAnchorBlockEntity#at), and a gondola hangs {@link #HANG} under it.
 * <p>
 * Where a line turns at a tower (up to {@link #MOST_TURN} degrees), the ropes are set out along the bisector, a little
 * wider, so each meets itself over the saddle. The points are worked out at each node from its own cables alone, so the
 * server (a gondola's way) and a client (the ropes drawn) always agree.
 */
public final class RopewayLine {
    public static final int REACH = 64;
    /** How far either rope runs from the line's middle: the bull wheel's radius, half a crossarm. */
    public static final double GAUGE = 0.75;
    /** Where the ropes meet a station's bull wheel over its foot, and a tower's saddle over its top block. */
    public static final double STATION_TIE = 2 + 15.0 / 16;
    public static final double TOWER_TIE = 14.0 / 16;
    /**
     * From the rope down to a gondola's floor: its grip, the bail over a rider's head, a rider standing as tall as a player
     * (1.8) - so at a station the floor is under half a block over the ground the station stands on.
     */
    public static final double HANG = 2.5;
    /**
     * How far out from a station's wheel, across the ground, a gondola waits to be loaded, or stops arriving
     * (RopewayPath#dockStart): its bucket, rim and bail arms well clear of the station's cabinet and frame, however the
     * first span climbs (0.3.0's check found its rim in the cabinet's front corner).
     */
    public static final double DOCK = 1.5;
    /** The least a cable runs across the ground, and the steepest it climbs (as much up as along). */
    public static final double SHORTEST = 3.0;
    public static final double STEEPEST = 1.0;
    /** How far a line may turn at a tower, in degrees. */
    public static final double MOST_TURN = 45.0;
    /** A gondola's half width (its bucket, twelve pixels across), and its top with a rider standing in it, over its floor. */
    public static final double HALF_WIDTH = 0.375;
    public static final double RIDER_TOP = 1.9;
    /** A line longer than this, whole, is a long one (its advancement). */
    public static final double LONG_LINE = 256.0;
    /** The most nodes a line is followed through, as a guard against a loop made by a world editor. */
    public static final int MOST_NODES = 4096;

    private RopewayLine() {}

    /** Where the ropes meet over the node at {@code pos}. */
    public static Vec3 centre(BlockPos pos, boolean station) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + (station ? STATION_TIE : TOWER_TIE), pos.getZ() + 0.5);
    }

    /** The way from {@code a} to {@code b} across the ground, one block long (east when they are one over the other). */
    static Vec3 across(Vec3 a, Vec3 b) {
        Vec3 d = new Vec3(b.x - a.x, 0, b.z - a.z);
        return d.lengthSqr() < 1.0E-9 ? new Vec3(1, 0, 0) : d.normalize();
    }

    /** The right hand of one going {@code way} (across the ground). */
    static Vec3 right(Vec3 way) {
        return new Vec3(-way.z, 0, way.x);
    }

    /**
     * Where the rope on the right of one passing over the node at {@code here} runs, coming from {@code before} (null at a
     * line's start) and going on to {@code after} (null at its end): set out along the bisector where the line turns.
     */
    public static Vec3 ropeAt(Vec3 here, @Nullable Vec3 before, @Nullable Vec3 after) {
        Vec3 way;
        double scale = 1.0;
        if (before != null && after != null) {
            Vec3 in = across(before, here);
            Vec3 out = across(here, after);
            Vec3 sum = in.add(out);
            way = sum.lengthSqr() < 1.0E-9 ? out : sum.normalize();
            scale = 1.0 / Math.max(0.5, way.dot(out));
        } else if (after != null) {
            way = across(here, after);
        } else if (before != null) {
            way = across(before, here);
        } else {
            way = new Vec3(1, 0, 0);
        }
        return here.add(right(way).scale(GAUGE * scale));
    }

    /**
     * The two ropes over a node at {@code here} with cables to {@code links}' centres (one or two): the point on either side
     * of the line. For drawing: which is which is found against each cable ({@link #side}).
     */
    public static Vec3[] ropesAt(Vec3 here, List<Vec3> links) {
        Vec3 before = links.size() > 1 ? links.get(1) : null;
        Vec3 after = links.isEmpty() ? null : links.get(0);
        Vec3 one = ropeAt(here, before, after);
        return new Vec3[] {one, here.add(here.subtract(one).multiply(1, 0, 1))};
    }

    /** Which side of the line from {@code from} to {@code to} (across the ground) {@code point} lies on: 1 right, -1 left. */
    public static int side(Vec3 from, Vec3 to, Vec3 point) {
        Vec3 way = across(from, to);
        Vec3 off = point.subtract(from);
        return off.x * -way.z + off.z * way.x >= 0 ? 1 : -1;
    }

    /** How far a line turns at {@code here} between cables from {@code before} and to {@code after}, in degrees. */
    public static double turn(Vec3 before, Vec3 here, Vec3 after) {
        return Math.toDegrees(Math.acos(Clamp.clamp(across(before, here).dot(across(here, after)), -1.0, 1.0)));
    }

    /** The centre of each of {@code line}'s nodes: its ends stations, the rest towers. */
    public static List<Vec3> centres(List<BlockPos> line) {
        List<Vec3> centres = new ArrayList<>(line.size());
        for (int i = 0; i < line.size(); i++) {
            centres.add(centre(line.get(i), i == 0 || i == line.size() - 1));
        }
        return centres;
    }

    /**
     * The chunks a line's gondolas pass through, and a block round them (a gondola's bucket, its ropes either side), and
     * its nodes' own: what is kept loaded while one runs (Ropeways).
     */
    public static LongSet chunks(List<BlockPos> line) {
        LongSet chunks = new LongOpenHashSet();
        List<Vec3> centres = centres(line);
        for (int i = 0; i < centres.size(); i++) {
            BlockPos node = line.get(i);
            chunks.add(ChunkPos.pack(node.getX() >> 4, node.getZ() >> 4));
            if (i + 1 < centres.size()) {
                Vec3 a = centres.get(i);
                Vec3 b = centres.get(i + 1);
                int steps = Math.max(1, Mth.ceil(a.distanceTo(b) / 2));
                for (int s = 0; s <= steps; s++) {
                    Vec3 p = a.lerp(b, s / (double) steps);
                    for (int dx = -2; dx <= 2; dx += 4) {
                        for (int dz = -2; dz <= 2; dz += 4) {
                            chunks.add(ChunkPos.pack(Mth.floor(p.x + dx) >> 4, Mth.floor(p.z + dz) >> 4));
                        }
                    }
                }
            }
        }
        return chunks;
    }

    // ---------------------------------------------------------------- reading the line

    /** The node at {@code pos}, read from its block entity; null if none (or the chunk is not loaded, when {@code load} is false). */
    static @Nullable RopewayNode node(Level level, BlockPos pos, boolean load) {
        if (!load) {
            if (!(level instanceof ServerLevel server)) {
                return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof RopewayNode node ? node : null;
            }
            LevelChunk chunk = MachineIO.loadedChunk(server, pos);
            return chunk != null && chunk.getBlockEntity(pos) instanceof RopewayNode node ? node : null;
        }
        level.getChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        return level.getBlockEntity(pos) instanceof RopewayNode node ? node : null;
    }

    /**
     * The line from the station at {@code from}, along its cable from tower to tower to the station at its far end; null
     * when it does not reach one (it stops at a tower, comes back on itself, or a node's chunk is not loaded and {@code
     * load} is false). With {@code load}, the chunks along it are loaded to read it: a player's own act, now and then
     * (stringing a cable), as the zipline reads a cable's far end to cut it.
     */
    public static @Nullable List<BlockPos> survey(Level level, BlockPos from, boolean load) {
        RopewayNode start = node(level, from, load);
        if (start == null || !start.station() || start.links().size() != 1) {
            return null;
        }
        List<BlockPos> line = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        line.add(from.immutable());
        seen.add(from);
        BlockPos before = null;
        RopewayNode here = start;
        while (line.size() < MOST_NODES) {
            BlockPos at = here.nodePos();
            BlockPos next = null;
            for (BlockPos far : here.links()) {
                if (!far.equals(before)) {
                    next = far;
                    break;
                }
            }
            if (next == null || !seen.add(next)) {
                return null;
            }
            RopewayNode there = node(level, next, load);
            if (there == null || !there.links().contains(at)) {
                return null;
            }
            line.add(next.immutable());
            if (there.station()) {
                return line;
            }
            if (there.links().size() < 2) {
                return null;
            }
            before = at;
            here = there;
        }
        return null;
    }

    /** All of a chain's nodes reached from {@code from} along its cables (loaded ones only): to find a loop before it is made. */
    static boolean joined(Level level, BlockPos from, BlockPos to) {
        Set<BlockPos> seen = new HashSet<>();
        List<BlockPos> next = new ArrayList<>(List.of(from));
        while (!next.isEmpty() && seen.size() < MOST_NODES) {
            BlockPos at = next.removeLast();
            if (at.equals(to)) {
                return true;
            }
            if (!seen.add(at)) {
                continue;
            }
            RopewayNode node = node(level, at, false);
            if (node != null) {
                next.addAll(node.links());
            }
        }
        return false;
    }

    /**
     * The first span of {@code line} found broken - a node gone, no longer a node of its kind, or its cable to the next
     * untied - as the index of the node it starts at; -1 when every span read is whole. Only nodes in loaded chunks are
     * read unless {@code all}: one not loaded is taken as whole.
     */
    public static int broken(Level level, List<BlockPos> line, boolean all) {
        for (int i = 0; i < line.size(); i++) {
            RopewayNode node = node(level, line.get(i), false);
            if (node == null) {
                if (all || isLoaded(level, line.get(i))) {
                    return Math.max(0, i - 1);
                }
                continue;
            }
            boolean end = i == 0 || i == line.size() - 1;
            if (node.station() != end) {
                return Math.max(0, i - 1);
            }
            if (i > 0 && !node.links().contains(line.get(i - 1))) {
                return i - 1;
            }
            if (i + 1 < line.size() && !node.links().contains(line.get(i + 1))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Whether span {@code span} of {@code line} - from its node {@code span} to the next - reads broken: either end gone or
     * no longer a node of its kind, or the cable between them untied. Only nodes in loaded chunks are read; one not loaded
     * is taken as whole, as {@link #broken} takes it.
     */
    public static boolean spanBroken(Level level, List<BlockPos> line, int span) {
        if (span < 0 || span + 1 >= line.size()) {
            return false;
        }
        for (int i = span; i <= span + 1; i++) {
            BlockPos other = line.get(i == span ? span + 1 : span);
            RopewayNode node = node(level, line.get(i), false);
            if (node == null) {
                if (isLoaded(level, line.get(i))) {
                    return true;
                }
                continue;
            }
            if (node.station() != (i == 0 || i == line.size() - 1) || !node.links().contains(other)) {
                return true;
            }
        }
        return false;
    }

    static boolean isLoaded(Level level, BlockPos pos) {
        return level instanceof ServerLevel server ? MachineIO.loadedChunk(server, pos) != null : level.isLoaded(pos);
    }

    /** Whether every node of {@code line} is in a loaded chunk, and every chunk a gondola passes through. */
    public static boolean allLoaded(ServerLevel level, List<BlockPos> line, LongSet chunks) {
        for (long chunk : chunks) {
            if (!level.hasChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk))) {
                return false;
            }
        }
        return true;
    }

    /** The length of {@code line}, node to node. */
    public static double length(List<BlockPos> line) {
        List<Vec3> centres = centres(line);
        double length = 0;
        for (int i = 0; i + 1 < centres.size(); i++) {
            length += centres.get(i).distanceTo(centres.get(i + 1));
        }
        return length;
    }

    // ---------------------------------------------------------------- stringing a cable

    /** Why a cable was not strung. */
    public enum Tie {
        TIED, SAME, ALREADY, FULL_HERE, FULL_THERE, TOO_FAR, TOO_SHORT, TOO_STEEP, TOO_SHARP, LOOP
    }

    /** Whether a cable may run between {@code a} and {@code b}'s centres for its length alone: {@link Tie#TIED} if so. */
    public static Tie reach(Vec3 a, Vec3 b) {
        double along = Math.hypot(b.x - a.x, b.z - a.z);
        if (a.distanceTo(b) > REACH + 0.5) {
            return Tie.TOO_FAR;
        }
        if (along < SHORTEST) {
            return Tie.TOO_SHORT;
        }
        if (Math.abs(b.y - a.y) > along * STEEPEST + 1.0E-6) {
            return Tie.TOO_STEEP;
        }
        return Tie.TIED;
    }

    /** Whether a cable may be strung between nodes {@code a} and {@code b}: {@link Tie#TIED}, or why not. */
    public static Tie canConnect(Level level, RopewayNode a, RopewayNode b) {
        if (a == b || a.nodePos().equals(b.nodePos())) {
            return Tie.SAME;
        }
        if (a.links().contains(b.nodePos()) || b.links().contains(a.nodePos())) {
            return Tie.ALREADY;
        }
        if (a.links().size() >= a.maxLinks()) {
            return Tie.FULL_HERE;
        }
        if (b.links().size() >= b.maxLinks()) {
            return Tie.FULL_THERE;
        }
        Vec3 ca = a.centre();
        Vec3 cb = b.centre();
        Tie length = reach(ca, cb);
        if (length != Tie.TIED) {
            return length;
        }
        if (sharp(level, a, cb) || sharp(level, b, ca)) {
            return Tie.TOO_SHARP;
        }
        if (joined(level, a.nodePos(), b.nodePos())) {
            return Tie.LOOP;
        }
        return Tie.TIED;
    }

    /** Whether a cable from tower {@code node} on to {@code to} would turn its line there more than a saddle takes. */
    private static boolean sharp(Level level, RopewayNode node, Vec3 to) {
        if (node.links().isEmpty()) {
            return false;
        }
        BlockPos other = node.links().getFirst();
        RopewayNode before = node(level, other, false);
        Vec3 from = before != null ? before.centre() : centre(other, false);
        return turn(from, node.centre(), to) > MOST_TURN + 1.0E-6;
    }

    /**
     * What stands in the way of a cable about to be strung between {@code a} and {@code b}: a block either rope would be
     * drawn through (not the nodes' own), or one a gondola hanging from either would run into, rider and all; its place,
     * or null. Looked along each rope every half block, from where a gondola leaves a station's wheel to where it reaches
     * the far one. What is set in the way once it is strung is let be: a gondola waits at it.
     */
    public static @Nullable BlockPos inTheWay(Level level, RopewayNode a, RopewayNode b) {
        List<BlockPos> found = allInTheWay(level, a, b, 1);
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * Every block in the way of a cable about to be strung between {@code a} and {@code b}, as {@link #inTheWay} finds
     * the first, nearest {@code a} first, up to {@code most} of them: the blocks shown to the player refused
     * (RopewayStringing), so all of them can be cleared at once.
     */
    public static List<BlockPos> allInTheWay(Level level, RopewayNode a, RopewayNode b, int most) {
        Vec3 ca = a.centre();
        Vec3 cb = b.centre();
        Vec3 beforeA = otherLink(level, a, null);
        Vec3 afterB = otherLink(level, b, null);
        Vec3 right0 = ropeAt(ca, beforeA, cb);
        Vec3 right1 = ropeAt(cb, ca, afterB);
        // the left rope is the right of one going the other way
        Vec3 left0 = ropeAt(ca, cb, beforeA);
        Vec3 left1 = ropeAt(cb, afterB, ca);
        Set<BlockPos> found = new LinkedHashSet<>();
        alongRope(level, right0, right1, a, b, found, most);
        alongRope(level, left0, left1, a, b, found, most);
        return List.copyOf(found);
    }

    /** The centre of the node at the far end of {@code node}'s other cable (null where it has none). */
    private static @Nullable Vec3 otherLink(Level level, RopewayNode node, @Nullable BlockPos not) {
        for (BlockPos far : node.links()) {
            if (!far.equals(not)) {
                RopewayNode there = node(level, far, false);
                return there != null ? there.centre() : centre(far, false);
            }
        }
        return null;
    }

    /** The blocks in the way along one rope from {@code from} to {@code to}, added to {@code found} till it holds {@code most}. */
    private static void alongRope(Level level, Vec3 from, Vec3 to, RopewayNode a, RopewayNode b, Set<BlockPos> found, int most) {
        double length = from.distanceTo(to);
        int steps = Math.max(2, Mth.ceil(length * 2));
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        for (int i = 1; i < steps && found.size() < most; i++) {
            double t = i / (double) steps;
            Vec3 rope = ZiplineAnchorBlockEntity.at(from, to, t);
            cell.set(Mth.floor(rope.x), Mth.floor(rope.y), Mth.floor(rope.z));
            if (!own(cell, a) && !own(cell, b)) {
                VoxelShape shape = level.getBlockState(cell).getCollisionShape(level, cell);
                if (!shape.isEmpty() && shape.bounds().move(cell).contains(rope)) {
                    found.add(cell.immutable());
                }
            }
            double along = t * length;
            if ((!a.station() || along >= DOCK - 0.35) && (!b.station() || length - along >= DOCK - 0.35)) {
                blocking(level, gondolaBox(rope), List.of(a.nodePos(), b.nodePos()), found, most);
            }
        }
    }

    /** Whether {@code cell} is a block of the node {@code node}: a station's three, a tower's column under its top. */
    private static boolean own(BlockPos cell, RopewayNode node) {
        BlockPos pos = node.nodePos();
        return cell.getX() == pos.getX() && cell.getZ() == pos.getZ()
                && (node.station() ? cell.getY() >= pos.getY() && cell.getY() < pos.getY() + RopewayStationBlock.HEIGHT : cell.getY() <= pos.getY());
    }

    /** Whether {@code cell}, holding {@code state}, is a section of a tower or a station at one of {@code nodes}. */
    private static boolean nodeOf(BlockPos cell, BlockState state, List<BlockPos> nodes) {
        if (!(state.getBlock() instanceof RopewayTowerBlock) && !(state.getBlock() instanceof RopewayStationBlock)) {
            return false;
        }
        for (BlockPos node : nodes) {
            // a station's three blocks over its foot, a tower's sections under its top
            if (node.getX() == cell.getX() && node.getZ() == cell.getZ() && cell.getY() < node.getY() + RopewayStationBlock.HEIGHT) {
                return true;
            }
        }
        return false;
    }

    /** The room a gondola hanging from the rope at {@code rope} takes: its bucket, and a rider standing in it. */
    public static AABB gondolaBox(Vec3 rope) {
        double floor = rope.y - HANG;
        return new AABB(rope.x - HALF_WIDTH, floor + 0.05, rope.z - HALF_WIDTH, rope.x + HALF_WIDTH, floor + RIDER_TOP, rope.z + HALF_WIDTH);
    }

    /**
     * The first block whose collision box reaches into {@code box}; null if none. The towers and stations of
     * {@code nodes} (the line's own) are passed by: a gondola on a line running off the compass hangs clear of a tower it
     * goes by, but the square box round it reached the lattice's corner, and it stopped there (the user, 2026-11-04).
     */
    public static @Nullable BlockPos blocking(BlockGetter level, AABB box, List<BlockPos> nodes) {
        Set<BlockPos> found = new LinkedHashSet<>();
        blocking(level, box, nodes, found, 1);
        return found.isEmpty() ? null : found.iterator().next();
    }

    /** {@link #blocking}'s blocks, every one of them, added to {@code found} till it holds {@code most}. */
    private static void blocking(BlockGetter level, AABB box, List<BlockPos> nodes, Set<BlockPos> found, int most) {
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
            for (int y = Mth.floor(box.minY); y <= Mth.floor(box.maxY); y++) {
                for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                    cell.set(x, y, z);
                    BlockState state = level.getBlockState(cell);
                    VoxelShape shape = state.getCollisionShape(level, cell);
                    if (shape.isEmpty() || nodeOf(cell, state, nodes)) {
                        continue;
                    }
                    for (AABB part : shape.toAabbs()) {
                        if (part.move(cell).intersects(box)) {
                            found.add(cell.immutable());
                            if (found.size() >= most) {
                                return;
                            }
                            break;
                        }
                    }
                }
            }
        }
    }
}

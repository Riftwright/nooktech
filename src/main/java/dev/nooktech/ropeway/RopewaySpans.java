package dev.nooktech.ropeway;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The ropeway span a player holding shears looks at (wire/WireCutting cuts it, as it cuts a zipline cable): either of its
 * two ropes, where they are drawn (client/RopewayRenderer: from each node's rope points, the zipline's curve between), within
 * the player's reach and nearer than any block, their line of sight passing close by. Read from the nodes already loaded
 * round them - never loading a chunk.
 */
public final class RopewaySpans {
    /** How near a look has to pass a rope for shears to cut it: a little more than its thickness, as a zipline cable's. */
    static final double CUT_NEAR = 0.25;
    private static final int SAMPLES = 96;

    private RopewaySpans() {}

    /** A span: the nodes at its two ends, the lower first (each span once). */
    public record Span(BlockPos a, BlockPos b) {
        static Span of(BlockPos one, BlockPos two) {
            return one.asLong() < two.asLong() ? new Span(one.immutable(), two.immutable()) : new Span(two.immutable(), one.immutable());
        }
    }

    /** A span looked at: its nodes, the point on its rope looked at, and how far from the eye. */
    public record Pick(BlockPos a, BlockPos b, Vec3 point, double distance) {}

    /** The spans strung from the nodes in loaded chunks round {@code at}, each once. */
    public static Set<Span> near(Level level, BlockPos at) {
        int radius = RopewayLine.REACH / 16 + 1;
        ChunkPos centre = ChunkPos.containing(at);
        Set<Span> spans = new LinkedHashSet<>();
        for (int cx = centre.x() - radius; cx <= centre.x() + radius; cx++) {
            for (int cz = centre.z() - radius; cz <= centre.z() + radius; cz++) {
                if (!(level.getChunk(cx, cz, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof RopewayNode node) {
                        for (BlockPos far : node.links()) {
                            spans.add(Span.of(node.nodePos(), far));
                        }
                    }
                }
            }
        }
        return spans;
    }

    /** The span whose rope {@code player} looks at, within reach and nearer than any block; null when none. */
    public static @Nullable Pick pickToCut(Level level, Player player) {
        Vec3 eye = player.getEyePosition();
        double reach = player.blockInteractionRange();
        HitResult block = level.clip(new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(reach)), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        double limit = block.getType() == HitResult.Type.MISS ? reach : block.getLocation().distanceTo(eye);
        Vec3 look = player.getLookAngle();
        Pick best = null;
        for (Span span : near(level, player.blockPosition())) {
            Vec3 a = centreOf(level, span.a());
            Vec3 b = centreOf(level, span.b());
            Vec3[] mine = ropes(level, span.a(), a, b);
            Vec3[] theirs = ropes(level, span.b(), b, a);
            for (Vec3 from : mine) {
                int side = RopewayLine.side(a, b, from);
                Vec3 to = RopewayLine.side(a, b, theirs[0]) == side ? theirs[0] : theirs[1];
                int samples = Math.max(SAMPLES, Mth.ceil(from.distanceTo(to) * 8));
                for (int i = 0; i <= samples; i++) {
                    Vec3 point = ZiplineAnchorBlockEntity.at(from, to, i / (double) samples);
                    Vec3 off = point.subtract(eye);
                    double along = off.dot(look);
                    if (along < 0 || along > limit || best != null && along >= best.distance()) {
                        continue;
                    }
                    if (off.subtract(look.scale(along)).length() <= CUT_NEAR) {
                        best = new Pick(span.a(), span.b(), point, along);
                    }
                }
            }
        }
        return best;
    }

    /** Where the ropes meet over the node at {@code pos}: read from it where loaded, else as a tower's. */
    private static Vec3 centreOf(Level level, BlockPos pos) {
        RopewayNode node = RopewayLine.node(level, pos, false);
        return node != null ? node.centre() : RopewayLine.centre(pos, false);
    }

    /** The two ropes over the node at {@code pos} (centre {@code here}), from its own cables where loaded, as they are drawn. */
    private static Vec3[] ropes(Level level, BlockPos pos, Vec3 here, Vec3 other) {
        RopewayNode node = RopewayLine.node(level, pos, false);
        if (node != null && !node.links().isEmpty()) {
            List<Vec3> links = new ArrayList<>();
            for (BlockPos link : node.links()) {
                links.add(centreOf(level, link));
            }
            return RopewayLine.ropesAt(here, links);
        }
        return RopewayLine.ropesAt(here, List.of(other));
    }
}

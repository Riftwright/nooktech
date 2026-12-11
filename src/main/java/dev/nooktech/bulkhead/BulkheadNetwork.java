package dev.nooktech.bulkhead;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Bulkhead Nodes near a place, found among the block entities of the loaded chunks there: the owners of the faces a
 * node is a corner of (each a face's corner with the least coordinates, so within {@link BulkheadFace#MAX_SPAN} below it
 * on every axis), told to look again when it changes; and the faces standing over a cell.
 */
public final class BulkheadNetwork {
    private BulkheadNetwork() {}

    /** The nodes whose block entities stand in the box from {@code lo} to {@code hi}, in loaded chunks. */
    public static List<BulkheadNodeBlockEntity> nodesIn(ServerLevel level, BlockPos lo, BlockPos hi) {
        List<BulkheadNodeBlockEntity> nodes = new ArrayList<>();
        for (int cx = SectionPos.blockToSectionCoord(lo.getX()); cx <= SectionPos.blockToSectionCoord(hi.getX()); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(lo.getZ()); cz <= SectionPos.blockToSectionCoord(hi.getZ()); cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    BlockPos at = entity.getBlockPos();
                    if (entity instanceof BulkheadNodeBlockEntity node && !node.isRemoved() && at.getX() >= lo.getX() && at.getX() <= hi.getX()
                            && at.getY() >= lo.getY() && at.getY() <= hi.getY() && at.getZ() >= lo.getZ() && at.getZ() <= hi.getZ()) {
                        nodes.add(node);
                    }
                }
            }
        }
        return nodes;
    }

    /** Whether every chunk the box from {@code lo} to {@code hi} touches is loaded. */
    static boolean allLoaded(ServerLevel level, BlockPos lo, BlockPos hi) {
        for (int cx = SectionPos.blockToSectionCoord(lo.getX()); cx <= SectionPos.blockToSectionCoord(hi.getX()); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(lo.getZ()); cz <= SectionPos.blockToSectionCoord(hi.getZ()); cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The owners that could hold a face at a cell or corner {@code pos}: the box {@link BulkheadFace#MAX_SPAN} below it. */
    static List<BulkheadNodeBlockEntity> ownersOf(ServerLevel level, BlockPos pos) {
        int s = BulkheadFace.MAX_SPAN;
        return nodesIn(level, pos.offset(-s, -s, -s), pos);
    }

    /**
     * A node at {@code pos} switched on or off, was set down or taken away: each owner of a face it could be a corner of
     * looks again on its next tick, so a face comes down with its corner at once (itself among them, while it stands) -
     * once a tick however many nodes near changed.
     */
    public static void changed(ServerLevel level, BlockPos pos) {
        for (BulkheadNodeBlockEntity owner : ownersOf(level, pos)) {
            owner.lookSoon = true;
        }
    }

    /** Every face standing over any cell of {@code box}. */
    static List<BulkheadFace> raisedNear(ServerLevel level, AABB box) {
        int s = BulkheadFace.MAX_SPAN;
        BlockPos lo = BlockPos.containing(box.minX - s, box.minY - s, box.minZ - s);
        BlockPos hi = BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1);
        List<BulkheadFace> faces = new ArrayList<>();
        for (BulkheadNodeBlockEntity node : nodesIn(level, lo, hi)) {
            faces.addAll(node.raised());
        }
        return faces;
    }

    /** The faces standing over {@code cell}. */
    public static List<BulkheadFace> facesAt(ServerLevel level, BlockPos cell) {
        List<BulkheadFace> faces = new ArrayList<>();
        for (BulkheadNodeBlockEntity owner : ownersOf(level, cell)) {
            for (BulkheadFace face : owner.raised()) {
                if (face.contains(cell)) {
                    faces.add(face);
                }
            }
        }
        return faces;
    }

    /**
     * A player's empty hands on a wall of plasma at {@code cell}: the switched-on node at the corner of its face nearest
     * them switches off, held off from redstone as a click on it is, so the face comes down - from inside a sealed box no
     * node can be reached, each touching it only at a corner (the user, 2026-12-10: 「閉じ込められても、プレイヤーであれば
     * …1個クリックしてオフにすれば出られる」). The face looked at is the one facing the side clicked. A cell no face stands
     * over (left behind) goes at once, once every owner it could have is loaded. False when nothing changed.
     */
    public static boolean switchOffNearest(ServerLevel level, BlockPos cell, Direction side, Player player) {
        List<BulkheadFace> faces = facesAt(level, cell);
        if (faces.isEmpty()) {
            return PlasmaBulkheadBlock.settle(level, cell);
        }
        Vec3 eye = player.getEyePosition();
        List<BulkheadFace> facing = new ArrayList<>(faces.stream().filter(f -> f.normal() == side.getAxis()).toList());
        faces.stream().filter(f -> f.normal() != side.getAxis()).forEach(facing::add);
        for (BulkheadFace face : facing) {
            BulkheadNodeBlockEntity nearest = null;
            for (BlockPos corner : face.corners()) {
                if (nodeAt(level, corner) instanceof BulkheadNodeBlockEntity node && node.switched()
                        && (nearest == null || Vec3.atCenterOf(corner).distanceToSqr(eye) < Vec3.atCenterOf(nearest.getBlockPos()).distanceToSqr(eye))) {
                    nearest = node;
                }
            }
            if (nearest != null) {
                nearest.switchByHand(level, false, null);
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.nooktech.plasma_bulkhead.off"));
                return true;
            }
        }
        return false;
    }

    /** The node block entity at {@code pos}, if one stands there. */
    static @Nullable BulkheadNodeBlockEntity nodeAt(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BulkheadNodeBlockEntity node ? node : null;
    }
}

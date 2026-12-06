package dev.nooktech.conveyor;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A tunnel's hood aimed at above its own block. Its roof stands at 21 to 22 pixels (SortingTunnelBlock#ROOF, over what
 * rides under it), so the hood's top six pixels are in the block above - and the game asks only the blocks a look
 * passes through: one along the hood's top, never entering the tunnel's own block, asked the air above it, went
 * through, and found what stood behind (the user, 2026-11-25: 「上4ピクセル分くらいの範囲で、さわり判定が出てない」). So
 * along a look each block's one below is asked as well, if it is a tunnel, and its shape hit where it is drawn.
 */
public final class TunnelAim {
    private TunnelAim() {}

    /** The nearest tunnel's hood a look from {@code from} to {@code to} hits above the tunnel's own block, or null. */
    public static @Nullable BlockHitResult over(BlockGetter level, Vec3 from, Vec3 to) {
        return BlockGetter.traverseBlocks(from, to, level, (getter, pos) -> {
            BlockPos below = pos.below();
            BlockState state = getter.getBlockState(below);
            return state.getBlock() instanceof SortingTunnelBlock ? state.getShape(getter, below).clip(from, to, below) : null;
        }, getter -> null);
    }

    /**
     * {@code found}, or the tunnel's hood over its block if a look from {@code from} to {@code to} hits that first: what
     * the crosshair (Entity#pick, mixin.EntityPickMixin) and Jade's look (compat.jade) take.
     */
    public static HitResult nearer(BlockGetter level, Vec3 from, Vec3 to, HitResult found) {
        BlockHitResult hood = over(level, from, to);
        if (hood == null) {
            return found;
        }
        return found.getType() == HitResult.Type.MISS || from.distanceToSqr(hood.getLocation()) < from.distanceToSqr(found.getLocation()) ? hood : found;
    }
}

package dev.nooktech.compat.jade;

import org.jspecify.annotations.Nullable;

import dev.nooktech.conveyor.SortingTunnelBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaClientRegistration;

/**
 * Jade's look at a tunnel's hood above the tunnel's own block (conveyor.TunnelAim). Jade traces its own look through
 * the level, which goes through the air there to what stands behind; the crosshair finds the hood (mixin.EntityPickMixin),
 * so where it has, Jade is shown the tunnel. Client only: the plugin class, which a server loads too, only calls it.
 */
final class TunnelLook {
    private TunnelLook() {}

    /** The tunnel the crosshair finds by its hood above its block, unless Jade has it already; null to leave Jade's own. */
    static @Nullable Accessor<?> hood(IWailaClientRegistration registration, @Nullable Accessor<?> accessor) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (!(mc.hitResult instanceof BlockHitResult aimed) || level == null || mc.player == null) {
            return null;
        }
        BlockPos pos = aimed.getBlockPos();
        if (!(level.getBlockState(pos).getBlock() instanceof SortingTunnelBlock) || aimed.getLocation().y < pos.getY() + 1
                || accessor instanceof BlockAccessor same && same.getPosition().equals(pos)) {
            return null;
        }
        return registration.blockAccessor().level(level).player(mc.player).blockState(level.getBlockState(pos))
                .blockEntity(() -> level.getBlockEntity(pos)).hit(aimed).serverConnected(registration.isServerConnected())
                .showDetails(registration.isShowDetailsPressed()).build();
    }
}

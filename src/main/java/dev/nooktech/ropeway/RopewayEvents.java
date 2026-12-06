package dev.nooktech.ropeway;

import dev.nooktech.NookTech;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * A gondola's rider: kept aboard while it runs (sneaking does nothing; they step out at a station, or where it has
 * stopped - their fall from there forgiven), and let off as they leave the game, the gondola left on its line
 * (Gondola#loggedOut). And a Ropeway Station broken by a player only where they may break every block of it.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class RopewayEvents {
    private RopewayEvents() {}

    @SubscribeEvent
    static void mount(EntityMountEvent event) {
        if (!event.isDismounting() || !(event.getEntityBeingMounted() instanceof Gondola gondola) || event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntityMounting() instanceof Player player) || !player.isAlive() || player.isRemoved()) {
            return;
        }
        if (!gondola.mayLeave() && player.isShiftKeyDown()) {
            event.setCanceled(true);
            if (player instanceof ServerPlayer server && server.tickCount % 20 == 0) {
                server.sendOverlayMessage(Component.translatable("message.nooktech.gondola.wait"));
            }
            return;
        }
        gondola.steppedOut(player);
    }

    /**
     * A player breaking any block of a Ropeway Station brings the whole station down: refused unless they may break every
     * block of it (the review of 2026-12-05: a claim divided by height kept the top, and breaking the bottom took it too).
     * Asked after the claims' own say on the block struck; not for Nookworks' questions (Permission#asking), which a
     * machine asks block by block itself.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOW)
    static void breaking(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (dev.nookworks.feature.Permission.asking() || !(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || !(event.getState().getBlock() instanceof RopewayStationBlock) || event.getPlayer() == null) {
            return;
        }
        if (!RopewayStationBlock.mayBreakWhole(level, event.getPos(), event.getState(), event.getPlayer(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getVehicle() instanceof Gondola gondola) {
            gondola.loggedOut(player);
        }
    }
}

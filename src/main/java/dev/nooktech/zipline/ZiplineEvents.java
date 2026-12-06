package dev.nooktech.zipline;

import dev.nooktech.NookTech;
import net.minecraft.nbt.ByteTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A zipline rider, both hands on the grip: what they cannot do while they hang on (use or place anything, open,
 * break or hit anything - on both sides, so their own game does not show it begun), and what becomes of them when they
 * leave the game in the middle of a ride (ZiplineTrolley#loggedOut) and come back.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class ZiplineEvents {
    private ZiplineEvents() {}

    static boolean hanging(Entity entity) {
        return entity.getVehicle() instanceof ZiplineTrolley;
    }

    /** Leaving the game: let off before the player is saved, so they come back standing, not on a cable. */
    @SubscribeEvent
    static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getVehicle() instanceof ZiplineTrolley trolley) {
            trolley.loggedOut(player);
        }
    }

    /** The fall from where a rider was set down on leaving, with nothing under them: forgiven, once. */
    @SubscribeEvent
    static void fell(LivingFallEvent event) {
        if (ZiplineTrolley.guarded(event.getEntity())) {
            event.getEntity().getPersistentData().remove(ZiplineTrolley.FALL_GUARD);
            event.setDamageMultiplier(0);
        }
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            guardTick(player);
        }
    }

    /**
     * A fall guard lasts for the one fall it is for, and no longer, so it never lingers to forgive a later one: it is gone
     * once that fall is over - the player stands, swims, flies or rides (a fall that hurt was forgiven as it landed,
     * before this) - or when its time is up without a landing. Its time counts only once the fall is under way: hanging
     * where they were set down, their game still loading the world round them, they have not begun to fall, and a slow
     * start does not use it up. A guard saved by 0.1, a flag, is made a whole one first, as ZiplineTrolley#loggedOut sets
     * one now: 0.1 saved its rider still on the ground they hooked on from, which would take it for a landing on the first
     * tick back, before the fall (their game's first move tells the truth, if they do stand).
     */
    public static void guardTick(ServerPlayer player) {
        int left = ZiplineTrolley.guardLeft(player);
        if (left <= 0) {
            return;
        }
        if (player.getPersistentData().get(ZiplineTrolley.FALL_GUARD) instanceof ByteTag) {
            ZiplineTrolley.guard(player);
            player.setOnGround(false);
            player.resetFallDistance();
            return;
        }
        if (player.onGround() || player.isInWater() || player.getAbilities().flying || player.isPassenger()) {
            player.getPersistentData().remove(ZiplineTrolley.FALL_GUARD);
        } else if (player.fallDistance > 0) {
            if (left == 1) {
                player.getPersistentData().remove(ZiplineTrolley.FALL_GUARD);
            } else {
                player.getPersistentData().putInt(ZiplineTrolley.FALL_GUARD, left - 1);
            }
        }
    }

    @SubscribeEvent
    static void useItem(PlayerInteractEvent.RightClickItem event) {
        if (hanging(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void useBlock(PlayerInteractEvent.RightClickBlock event) {
        if (hanging(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void useEntity(PlayerInteractEvent.EntityInteract event) {
        if (hanging(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void hitBlock(PlayerInteractEvent.LeftClickBlock event) {
        cancelFor(event.getEntity(), event);
    }

    @SubscribeEvent
    static void hitEntity(AttackEntityEvent event) {
        cancelFor(event.getEntity(), event);
    }

    private static void cancelFor(Entity player, ICancellableEvent event) {
        if (hanging(player)) {
            event.setCanceled(true);
        }
    }
}

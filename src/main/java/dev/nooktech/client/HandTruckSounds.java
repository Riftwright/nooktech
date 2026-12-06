package dev.nooktech.client;

import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import dev.nooktech.NookTech;
import dev.nooktech.cart.HandTruck;
import dev.nooktech.registry.TecSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * A Hand Truck heard rolling while it is pushed (the sound check of 2026-11-14: it rolled in silence; the user took its
 * loop by ear, 2026-11-15, then its low rumble alone): its small wheels on the ground, round and round, following the
 * truck - higher and louder the faster it goes (HandTruck#rollPitch, #rollVolume), faded in over a quarter of a second
 * and out over 0.4 (a loop started or stopped hard clicks). Started only as a truck begins to move and stopped two
 * seconds after it stands (the self-review of 2026-11-15: one held for every truck in sight, parked ones too, took sound
 * channels and showed its subtitle as they came into view; and a sound engine reloaded left trucks silent - one no
 * longer ticked by the engine is started again).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class HandTruckSounds {
    /** How far its volume moves a tick, up and down: in over 5 ticks, out over 8. */
    static final float FADE_IN = 1.0F / 5.0F;
    static final float FADE_OUT = 1.0F / 8.0F;
    /** Ticks a loop goes on silent, its truck standing, before it is stopped. */
    static final int IDLE_STOP = 40;
    /** Ticks without its engine ticking it after which a loop is taken for gone (a sound engine reloaded). */
    private static final int LOST = 10;

    /** The trucks this game knows of, and the loops playing for them (the client thread only). */
    private static final Set<HandTruck> TRUCKS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<HandTruck, Rolling> PLAYING = new WeakHashMap<>();

    private HandTruckSounds() {}

    /** A truck this game is told of, known from now; last, so a join another listener cancels adds none. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && !event.isCanceled() && event.getEntity() instanceof HandTruck truck) {
            TRUCKS.add(truck);
        }
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            TRUCKS.clear();
            PLAYING.clear();
            return;
        }
        if (minecraft.isPaused() || TRUCKS.isEmpty()) {
            return;
        }
        long now = minecraft.level.getGameTime();
        for (Iterator<HandTruck> it = TRUCKS.iterator(); it.hasNext(); ) {
            HandTruck truck = it.next();
            if (truck.isRemoved() || truck.level() != minecraft.level) {
                it.remove();
                PLAYING.remove(truck);
                continue;
            }
            Rolling rolling = PLAYING.get(truck);
            if (rolling != null && (rolling.isStopped() || now - rolling.ticked > LOST)) {
                PLAYING.remove(truck);
                rolling = null;
            }
            if (rolling == null && speed(truck) >= HandTruck.ROLL_STILL && minecraft.level.tickRateManager().runsNormally()) {
                rolling = new Rolling(truck, now);
                PLAYING.put(truck, rolling);
                minecraft.getSoundManager().play(rolling);
            }
        }
    }

    /** Blocks a tick across the ground, as the client sees it roll (a fall is no rolling). */
    private static double speed(HandTruck truck) {
        return Math.hypot(truck.getX() - truck.xo, truck.getZ() - truck.zo);
    }

    private static final class Rolling extends AbstractTickableSoundInstance {
        private final HandTruck truck;
        /** The game time its engine last ticked it. */
        long ticked;
        private int idle;

        Rolling(HandTruck truck, long now) {
            super(TecSounds.HAND_TRUCK_ROLL.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.truck = truck;
            this.ticked = now;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.pitch = HandTruck.rollPitch(speed(truck));
            this.x = truck.getX();
            this.y = truck.getY();
            this.z = truck.getZ();
        }

        @Override
        public boolean canPlaySound() {
            return !this.truck.isSilent();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (this.truck.isRemoved()) {
                this.stop();
                return;
            }
            this.ticked = this.truck.level().getGameTime();
            this.x = this.truck.getX();
            this.y = this.truck.getY();
            this.z = this.truck.getZ();
            double speed = speed(this.truck);
            boolean running = this.truck.level().tickRateManager().runsNormally();
            float want = running ? HandTruck.rollVolume(speed) : 0.0F;
            this.volume += Mth.clamp(want - this.volume, -FADE_OUT, FADE_IN);
            if (want > 0.0F) {
                this.pitch += (HandTruck.rollPitch(speed) - this.pitch) * 0.5F;
                this.idle = 0;
            } else if (this.volume <= 0.0F && ++this.idle > IDLE_STOP) {
                this.stop();
            }
        }
    }
}

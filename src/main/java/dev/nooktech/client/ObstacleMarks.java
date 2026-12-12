package dev.nooktech.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.nooktech.NookTech;
import dev.nooktech.TecNetwork;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * The blocks in the way of a cable its player was refused (TecNetwork.Obstacles), shown for four seconds: a cool light
 * swept along where the cable would hang, end to end, twice; and the blocks in the way boxed in red - a glass-like box
 * round them, its faces faintly filled and pulsing, its edges bright, blocks side by side one box (their shared faces
 * and edges left out) - as the user sketched it, 2026-11-04 (「四角く囲う感じがいいな」, a picture of a pale box round
 * a block; red or blue rather than its green). Particles first (「視認性もよくておしゃれに」): specks, then a fiery
 * fuzz; a box reads at once, by day or night.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ObstacleMarks {
    /** How long a showing lasts, in ticks. */
    static final int LIFE = 80;
    /** How long one sweep along the cable takes, and how often a block's edges are traced again. */
    private static final int SWEEP = 30;
    private static final int WAY = 0xA8E4FF;
    /** The box: its faces' red, its edges' brighter. */
    private static final int FILL = 0xFF3A2E;
    private static final int EDGE = 0xFF6A55;
    private static final List<Mark> MARKS = new ArrayList<>();

    private static final class Mark {
        final TecNetwork.Obstacles shown;
        int age;

        Mark(TecNetwork.Obstacles shown) {
            this.shown = shown;
        }
    }

    public static void show(TecNetwork.Obstacles obstacles) {
        MARKS.clear(); // the latest try is the one that matters
        MARKS.add(new Mark(obstacles));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            MARKS.clear();
            return;
        }
        if (minecraft.isPaused() || MARKS.isEmpty()) {
            return;
        }
        MARKS.removeIf(mark -> {
            draw(level, mark.shown, mark.age);
            return ++mark.age >= LIFE;
        });
    }

    private static void draw(ClientLevel level, TecNetwork.Obstacles shown, int age) {
        // the way: a short trail racing along the cable's curve, twice
        int sweep = age % (SWEEP + 10);
        if (sweep < SWEEP && age < 2 * (SWEEP + 10)) {
            double t0 = sweep / (double) SWEEP;
            double t1 = (sweep + 1) / (double) SWEEP;
            Vec3 a = ZiplineAnchorBlockEntity.at(shown.from(), shown.to(), t0);
            Vec3 b = ZiplineAnchorBlockEntity.at(shown.from(), shown.to(), t1);
            for (int i = 0; i < 3; i++) {
                Vec3 p = a.lerp(b, i / 3.0);
                level.addAlwaysVisibleParticle(new TrailParticleOption(b, WAY, 6), true, p.x, p.y, p.z, 0, 0, 0);
            }
            level.addAlwaysVisibleParticle(new DustParticleOptions(WAY, 0.8F), true, a.x, a.y, a.z, 0, 0, 0);
        }
    }

    /** Each frame: the boxes, camera-relative, fading in over a few ticks and out over the last ten. */
    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        if (MARKS.isEmpty()) {
            return;
        }
        Mark mark = MARKS.getFirst();
        float fade = Math.min(1.0F, Math.min((mark.age + 1) / 4.0F, (LIFE - mark.age) / 10.0F));
        if (fade <= 0) {
            return;
        }
        Set<BlockPos> blocks = new HashSet<>(mark.shown.blocks());
        float pulse = 0.5F + 0.5F * Mth.sin((mark.age + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)) * 0.35F);
        int fill = ARGB.color(Math.round((0x30 + 0x28 * pulse) * fade), FILL);
        int edge = ARGB.color(Math.round(0xFF * fade), EDGE); // opaque: an edge drawn from two blocks shows no darker
        BlockFrames.submit(event, blocks, fill, edge, 0);
    }

    private ObstacleMarks() {}
}

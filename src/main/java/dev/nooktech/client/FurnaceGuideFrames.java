package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.steel.FurnaceGuide;
import dev.nookworks.client.render.WorkOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ARGB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Draws the unbuilt brick furnace being shown ({@link FurnaceGuide}) in the colours a Building Wand frames its work in:
 * the bricks still to be laid as one shape in faint dark steel with brass edges, each brick's own seams fainter, and what
 * is in the way in the muted brick red of a place the wand refuses.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class FurnaceGuideFrames {
    /** How long it takes to come up and to go at the end of its time, in ticks. */
    private static final float FADE_IN = 4.0F;
    private static final float FADE_OUT = 20.0F;
    /** How much of the edges' colour the seams between the bricks have. */
    private static final float SEAM = 0.4F;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            FurnaceGuide.clear();
        } else if (!minecraft.isPaused()) {
            FurnaceGuide.tickShown(minecraft.level, minecraft.player.getEyePosition(), minecraft.gui.screen() != null);
        }
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        FurnaceGuide guide = FurnaceGuide.shown();
        if (guide == null) {
            return;
        }
        float fade = Math.min(1.0F, Math.min((guide.age() + 1) / FADE_IN, guide.life() / FADE_OUT));
        WorkOutline.Style work = WorkOutline.Style.WORK;
        WorkOutline.Style refused = WorkOutline.Style.REFUSED;
        BlockFrames.submit(event, guide.left().missing(), faded(work.fill(), fade), faded(work.edge(), fade), faded(work.edge(), fade * SEAM));
        BlockFrames.submit(event, guide.left().blocked(), faded(refused.fill(), fade), faded(refused.edge(), fade), 0);
    }

    private static int faded(int colour, float fade) {
        return ARGB.color(Math.round(ARGB.alpha(colour) * fade), colour);
    }

    private FurnaceGuideFrames() {}
}

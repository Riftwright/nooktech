package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.cart.HandTruck;
import dev.nookworks.client.render.WorkOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * What its player has chosen for a Hand Truck, framed for them alone: the block to load, or where its load will stand -
 * in Nookworks' own outline, the Building Wand's (dev.nookworks.client.render.WorkOutline, its work style: a faint
 * dark-steel skin and brass brackets at the box's corners), so the two read as one. Drawn while the server keeps the
 * choice (the truck's synced chooser and frame); gone when it is used or lapses. A refused block is never chosen, so it
 * has no frame (the user's flow: a frame only on a block chosen).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class HandTruckFrames {
    private HandTruckFrames() {}

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        for (HandTruck truck : mc.level.getEntitiesOfClass(HandTruck.class, player.getBoundingBox().inflate(HandTruck.CHOICE_REACH + 8.0),
                t -> t.chooserId() == player.getId())) {
            WorkOutline.box(event, truck.frameFrom(), truck.frameTo(), WorkOutline.Style.WORK);
        }
    }
}

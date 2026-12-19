package dev.nooktech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.cart.HandTruck;
import dev.nookworks.client.render.WorkOutline;
import dev.nookworks.rope.ChestVehicles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.Vec3;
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
 * <p>
 * A boat's or minecart's chest chosen is framed where the vehicle draws it, or will draw the load put in: a box a pixel
 * clear of the chest all round (BoatModel's chest is 12 pixels a side, a cart's a chest block at three quarters, 10.5),
 * at its middle (ChestVehicles#chestMiddle), turned as the vehicle is and following it as it is drawn.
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
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (HandTruck truck : mc.level.getEntitiesOfClass(HandTruck.class, player.getBoundingBox().inflate(HandTruck.CHOICE_REACH + 8.0),
                t -> t.chooserId() == player.getId())) {
            int vehicleId = truck.chosenVehicleId();
            if (vehicleId < 0) {
                WorkOutline.box(event, truck.frameFrom(), truck.frameTo(), WorkOutline.Style.WORK);
            } else if (mc.level.getEntity(vehicleId) instanceof Entity vehicle) {
                chest(event, vehicle, partial);
            }
        }
    }

    /** The frame round a vehicle's chest, a side: a pixel clear of a boat's (or raft's) chest all round, and of a cart's. */
    private static final float BOAT_CHEST = 14.0F / 16.0F;
    private static final float CART_CHEST = 12.5F / 16.0F;

    private static void chest(SubmitCustomGeometryEvent event, Entity vehicle, float partial) {
        // the chest's offset from the vehicle as it stands, turned on to the way it is drawn this frame (a boat turning)
        float yaw = vehicle.getYRot(partial);
        Vec3 off = ChestVehicles.chestMiddle(vehicle).subtract(vehicle.position());
        float turn = (yaw - vehicle.getYRot()) * net.minecraft.util.Mth.DEG_TO_RAD;
        float cos = net.minecraft.util.Mth.cos(turn);
        float sin = net.minecraft.util.Mth.sin(turn);
        Vec3 middle = vehicle.getPosition(partial).add(off.x * cos - off.z * sin, off.y, off.z * cos + off.x * sin);
        BlockPos origin = BlockPos.containing(middle);
        float x = (float) (middle.x - origin.getX());
        float y = (float) (middle.y - origin.getY());
        float z = (float) (middle.z - origin.getZ());
        float side = vehicle instanceof AbstractMinecart ? CART_CHEST : BOAT_CHEST;
        WorkOutline.submit(event, origin, (at, out) -> {
            PoseStack.Pose pose = at.copy();
            pose.translate(x, y, z);
            pose.rotate(Axis.YP.rotationDegrees(-yaw));
            pose.translate(-side / 2, -side / 2, -side / 2);
            WorkOutline.drawBox(pose, out, side, side, side, WorkOutline.Style.WORK);
        });
    }
}

package dev.nooktech.client;

import java.util.List;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.cart.HandTruck;
import dev.nooktech.registry.TecEntities;
import dev.nookworks.carry.CarriedLook;
import dev.nookworks.client.carry.CarriedBlockRendering;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * A Hand Truck: its frame and toe plate (tools/gen_models_cart.py's hand_truck_frame), its two wheels turned by the way
 * it rolled (hand_truck_wheel), and its load on the toe plate as the world draws the block (Nookworks'
 * CarriedBlockRendering, without the rope Nookworks' Tied Load wraps round it), all tilted back together about the axle
 * while it is pushed - the wheels on the ground, the plate lifted, the load leaning on the frame - and upright parked.
 * Its load keeps its turn against the truck: drawn as it stood when it went on, turned with the truck since. Struck, it
 * rocks as a boat does.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class HandTruckRenderer extends EntityRenderer<HandTruck, HandTruckRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> FRAME = new StandaloneModelKey<>(() -> NookTech.MODID + ":hand_truck_frame");
    static final StandaloneModelKey<BlockStateModelPart> WHEEL = new StandaloneModelKey<>(() -> NookTech.MODID + ":hand_truck_wheel");
    /** The axle, in blocks from the truck's middle at the ground (the frame model's y 4, z -4, about its (8, 0, 8)). */
    private static final float AXLE_Y = 4.0F / 16.0F;
    private static final float AXLE_Z = -12.0F / 16.0F;
    /** Each wheel's middle out from the truck's middle (outside the rails, clear of the load). */
    private static final float WHEEL_X = 7.75F / 16.0F;
    /** How far back it tilts while pushed, in degrees. */
    public static final float TILT = 20.0F;
    /** The toe plate's top: where a load stands. */
    private static final float PLATE_TOP = 1.0F / 16.0F;
    private static final int[] NO_TINTS = new int[0];

    public static final class State extends EntityRenderState {
        float yaw;
        float tilt;
        float spin;
        float hurt;
        float damage;
        int hurtDir;
        float loadTurn;
        CarriedLook look = CarriedLook.EMPTY;
        float partialTick;
    }

    HandTruckRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.45F;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(FRAME, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/hand_truck_frame")));
        event.register(WHEEL, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/hand_truck_wheel")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.ENTITY_RENDERER,
                renderers -> TecRenderers.entity(renderers, TecEntities.HAND_TRUCK.get(), HandTruckRenderer::new));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(HandTruck truck, State state, float partialTicks) {
        super.extractRenderState(truck, state, partialTicks);
        state.yaw = Mth.rotLerp(partialTicks, truck.yRotO, truck.getYRot());
        state.tilt = tilt(truck, partialTicks);
        state.spin = Mth.lerp(partialTicks, truck.wheelSpinO, truck.wheelSpin);
        state.hurt = truck.getHurtTime() - partialTicks;
        state.damage = Math.max(0.0F, truck.getDamage() - partialTicks);
        state.hurtDir = truck.getHurtDir();
        state.look = truck.look();
        state.loadTurn = truck.loadedFacing().toYRot();
        state.partialTick = partialTicks;
    }

    /** How far back it is tilted, in degrees, eased in and out. */
    private static float tilt(HandTruck truck, float partialTicks) {
        float tilt = Mth.lerp(partialTicks, truck.tiltO, truck.tilt);
        return tilt * tilt * (3.0F - 2.0F * tilt) * TILT;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        var models = Minecraft.getInstance().getModelManager();
        BlockStateModelPart frame = models.getStandaloneModel(FRAME);
        BlockStateModelPart wheel = models.getStandaloneModel(WHEEL);
        if (frame == null || wheel == null) {
            return;
        }
        pose.pushPose();
        posed(pose, state.yaw, rock(state.hurt, state.damage, state.hurtDir), state.tilt);

        pose.pushPose();
        pose.translate(-0.5F, 0.0F, -0.5F);
        part(pose, collector, frame, state.lightCoords);
        pose.popPose();
        for (float side : new float[] {-WHEEL_X, WHEEL_X}) {
            pose.pushPose();
            pose.translate(side, AXLE_Y, AXLE_Z);
            pose.rotate(Axis.XP.rotation(state.spin));
            pose.translate(-0.5F, -0.5F, -0.5F);
            part(pose, collector, wheel, state.lightCoords);
            pose.popPose();
        }
        if (!state.look.isEmpty()) {
            this.load(state, pose, collector, camera);
        }
        pose.popPose();
    }

    /**
     * The load on the toe plate: turned back from the truck's way to the way the truck faced when it went on (so it keeps
     * its turn against the truck), its lowest part on the plate and its footprint centred on it.
     */
    private void load(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        onPlate(pose, state.loadTurn, extent(state.look));
        CarriedBlockRendering.submit(state.look, pose, collector, state.lightCoords, state.partialTick, camera);
        pose.popPose();
    }

    /**
     * From the truck's middle at the ground to its frame as drawn: turned its way ({@code yaw}), rocked {@code rock}
     * degrees about the way it faces if struck, and tilted back {@code tilt} degrees. Public for tests.
     */
    public static void posed(PoseStack pose, float yaw, float rock, float tilt) {
        pose.rotate(Axis.YP.rotationDegrees(-yaw));
        if (rock != 0.0F) {
            pose.rotate(Axis.ZP.rotationDegrees(rock));
        }
        tiltBack(pose, tilt);
    }

    /**
     * How far it rocks, struck, in degrees: as a boat does, {@code hurt} ticks (and part of one) still to go, its damage
     * so far, the side it was struck from; at most about 16 degrees, struck hard. Public for tests.
     */
    public static float rock(float hurt, float damage, int hurtDir) {
        return hurt > 0.0F ? Mth.sin(hurt) * hurt * damage / 10.0F * hurtDir * 0.5F : 0.0F;
    }

    /** Tilted back {@code tilt} degrees about the axle, the wheels' foot staying on the ground. */
    static void tiltBack(PoseStack pose, float tilt) {
        pose.translate(0.0F, AXLE_Y, AXLE_Z);
        pose.rotate(Axis.XP.rotationDegrees(-tilt));
        pose.translate(0.0F, -AXLE_Y, -AXLE_Z);
    }

    /**
     * From the truck's middle at the ground (tilted with it) to its load's first part's corner: the load turned back from
     * the truck's way to the way it faced when it went on, its lowest part on the plate, its footprint centred on it.
     * Public for tests.
     */
    public static void onPlate(PoseStack pose, float loadTurn, int[] extent) {
        pose.translate(0.0F, PLATE_TOP, 0.0F);
        pose.rotate(Axis.YP.rotationDegrees(loadTurn));
        // from the footprint's middle to the first part's corner
        pose.translate(-(extent[0] + extent[1] + 1) / 2.0F, -extent[2], -(extent[4] + extent[5] + 1) / 2.0F);
    }

    /** The blocks a load's parts take, from its first: min x, max x, min y, max y, min z, max z. */
    static int[] extent(CarriedLook look) {
        int[] extent = new int[6];
        for (CarriedLook.LookPart part : look.parts()) {
            BlockPos at = part.offset();
            extent[0] = Math.min(extent[0], at.getX());
            extent[1] = Math.max(extent[1], at.getX());
            extent[2] = Math.min(extent[2], at.getY());
            extent[3] = Math.max(extent[3], at.getY());
            extent[4] = Math.min(extent[4], at.getZ());
            extent[5] = Math.max(extent[5], at.getZ());
        }
        return extent;
    }

    /**
     * The box a load of {@code extent} fills on a truck turned {@code yaw}, rocked {@code rock} and tilted back
     * {@code tilt} degrees, from the truck's middle at the ground: its blocks' every corner where the truck draws it, and
     * a quarter of a block round them for what is drawn over a block (a chest's lid). Public for tests.
     */
    public static AABB loadBox(float yaw, float rock, float tilt, float loadTurn, int[] extent) {
        PoseStack pose = new PoseStack();
        posed(pose, yaw, rock, tilt);
        onPlate(pose, loadTurn, extent);
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        Vector3f corner = new Vector3f();
        for (int i = 0; i < 8; i++) {
            pose.last().pose().transformPosition((i & 1) == 0 ? extent[0] : extent[1] + 1, (i & 2) == 0 ? extent[2] : extent[3] + 1,
                    (i & 4) == 0 ? extent[4] : extent[5] + 1, corner);
            minX = Math.min(minX, corner.x);
            minY = Math.min(minY, corner.y);
            minZ = Math.min(minZ, corner.z);
            maxX = Math.max(maxX, corner.x);
            maxY = Math.max(maxY, corner.y);
            maxZ = Math.max(maxZ, corner.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ).inflate(0.25);
    }

    private static void part(PoseStack pose, SubmitNodeCollector collector, BlockStateModelPart part, int light) {
        collector.submitMultiLayerBlockModel(pose, List.of(part), false, NO_TINTS, light, OverlayTexture.NO_OVERLAY, 0);
    }

    /**
     * Its tilted handle and its load stand out over its box: seen while any of it is. The load is reckoned as it is drawn:
     * a box half a block over the truck's held a load a block high, but one two blocks high stood out of it and went from
     * the view while its top was still in it.
     */
    @Override
    protected AABB getBoundingBoxForCulling(HandTruck truck, float partialTicks) {
        return cullingBox(truck, partialTicks);
    }

    /**
     * The box {@code truck} is culled by, {@code partialTicks} into a tick: its own box a block round and half a block
     * up, and its load's, where it is drawn - from where it was drawn last tick (as the game draws it, so a truck
     * catching up a block a tick is boxed where it is seen), turned, rocked and tilted as it is drawn. Public for tests.
     */
    public static AABB cullingBox(HandTruck truck, float partialTicks) {
        AABB box = truck.getInterpolatedBoundingBox(partialTicks).inflate(1.0, 0.5, 1.0);
        CarriedLook look = truck.look();
        if (look.isEmpty()) {
            return box;
        }
        Vec3 at = new Vec3(Mth.lerp(partialTicks, truck.xOld, truck.getX()), Mth.lerp(partialTicks, truck.yOld, truck.getY()),
                Mth.lerp(partialTicks, truck.zOld, truck.getZ()));
        float rock = rock(truck.getHurtTime() - partialTicks, Math.max(0.0F, truck.getDamage() - partialTicks), truck.getHurtDir());
        AABB load = loadBox(Mth.rotLerp(partialTicks, truck.yRotO, truck.getYRot()), rock, tilt(truck, partialTicks),
                truck.loadedFacing().toYRot(), extent(look));
        return box.minmax(load.move(at));
    }
}

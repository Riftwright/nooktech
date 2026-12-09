package dev.nooktech.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import dev.nooktech.zipline.ZiplineTrolley;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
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
 * A Zipline Handle on its cable (ZiplineTrolley): its pulley on the cable, the groove's floor resting on it and turning
 * as it rolls, its cheeks and strap down to the grip in the rider's fists - lined up with the cable, whichever way the
 * rider looks. Its models are tools/gen_models.py's zipline_trolley, the cable through them at (8, 11, 8) running north
 * to south. In a rider's own first-person view the grip is left out: their view draws it, in their hands (ZiplineRiding).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ZiplineTrolleyRenderer extends EntityRenderer<ZiplineTrolley, ZiplineTrolleyRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> FRAME = new StandaloneModelKey<>(() -> NookTech.MODID + ":zipline_trolley_frame");
    static final StandaloneModelKey<BlockStateModelPart> WHEEL = new StandaloneModelKey<>(() -> NookTech.MODID + ":zipline_trolley_wheel");
    static final StandaloneModelKey<BlockStateModelPart> GRIP = new StandaloneModelKey<>(() -> NookTech.MODID + ":zipline_trolley_grip");
    /** Where the cable runs through the models, and the pulley's axle, in pixels; the pulley's radius where it rolls. */
    static final float CABLE_Y = 11.0F;
    static final float AXLE_Y = 13.5F;
    private static final double ROLLING_RADIUS = 2.0 / 16;
    private static final int[] NO_TINTS = new int[0];

    public static final class State extends EntityRenderState {
        /** Which way the cable runs (radians round the vertical, from the south), how far the pulley has turned. */
        float heading;
        float turned;
        boolean grip = true;
    }

    ZiplineTrolleyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(FRAME, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/zipline_trolley_frame")));
        event.register(WHEEL, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/zipline_trolley_wheel")));
        event.register(GRIP, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/zipline_trolley_grip")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.ENTITY_RENDERER,
                renderers -> TecRenderers.entity(renderers, TecEntities.ZIPLINE_TROLLEY.get(), ZiplineTrolleyRenderer::new));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ZiplineTrolley trolley, State state, float partialTicks) {
        super.extractRenderState(trolley, state, partialTicks);
        Vec3 a = ZiplineAnchorBlockEntity.tie(trolley.from());
        Vec3 b = ZiplineAnchorBlockEntity.tie(trolley.to());
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double across = Math.hypot(dx, dz);
        state.heading = (float) Math.atan2(dx, dz);
        // turned by how far along it has rolled, read from where it is drawn: the same on every client, from any start
        double rolled = across < 1.0E-6 ? 0 : ((state.x - a.x) * dx + (state.z - a.z) * dz) / across;
        state.turned = (float) (rolled / ROLLING_RADIUS);
        Minecraft mc = Minecraft.getInstance();
        state.grip = !(mc.options.getCameraType().isFirstPerson() && mc.player != null && mc.getCameraEntity() == mc.player
                && trolley.hasPassenger(mc.player));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        var models = Minecraft.getInstance().getModelManager();
        BlockStateModelPart frame = models.getStandaloneModel(FRAME);
        BlockStateModelPart wheel = models.getStandaloneModel(WHEEL);
        BlockStateModelPart grip = models.getStandaloneModel(GRIP);
        if (frame == null || wheel == null || grip == null) {
            return;
        }
        pose.pushPose();
        pose.rotate(Axis.YP.rotation(state.heading));
        pose.translate(-0.5F, -CABLE_Y / 16, -0.5F);
        part(pose, collector, frame, state.lightCoords);
        if (state.grip) {
            part(pose, collector, grip, state.lightCoords);
        }
        pose.translate(0.5F, AXLE_Y / 16, 0.5F);
        pose.rotate(Axis.XP.rotation(state.turned));
        pose.translate(-0.5F, -AXLE_Y / 16, -0.5F);
        part(pose, collector, wheel, state.lightCoords);
        pose.popPose();
    }

    static void part(PoseStack pose, SubmitNodeCollector collector, BlockStateModelPart part, int light) {
        collector.submitMultiLayerBlockModel(pose, List.of(part), false, NO_TINTS, light, OverlayTexture.NO_OVERLAY, 0);
    }

    /** The handle hangs below it, down to the grip: seen while any of it is. */
    @Override
    protected AABB getBoundingBoxForCulling(ZiplineTrolley trolley, float partialTicks) {
        return trolley.getBoundingBox().inflate(0.5, 0.0, 0.5).expandTowards(0.0, -(ZiplineTrolley.DROP + 0.2), 0.0);
    }
}

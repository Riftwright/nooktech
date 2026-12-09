package dev.nooktech.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.ropeway.Gondola;
import dev.nooktech.ropeway.RopewayLine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * A Gondola on its rope: the open steel bucket at its foot, the C-shaped hanger down its back corner on the outer side -
 * outside a rider facing any way, up beside them and over their head in to the middle - and the grip, its two small wheels
 * riding the rope ({@link RopewayLine#HANG} over the bucket's floor); lined up with the rope, and swaying a little about
 * the grip as it runs, more the faster it goes, settling as it stands. Its rider, looking out in first person, sees only
 * the grip overhead: the hanger's leg and arm are left out (0.3.0's checks: a bail's arms stood as dark posts either side
 * of the eye, then a U-bail's near arm crossed the face of a rider facing across the line). Its models are
 * tools/gen_models_ropeway.py's gondola_bucket, gondola_bail, gondola_bail_arms, gondola_hanger and gondola_grip, drawn
 * running north to south.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class GondolaRenderer extends EntityRenderer<Gondola, GondolaRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> BUCKET = new StandaloneModelKey<>(() -> NookTech.MODID + ":gondola_bucket");
    static final StandaloneModelKey<BlockStateModelPart> BAIL = new StandaloneModelKey<>(() -> NookTech.MODID + ":gondola_bail");
    static final StandaloneModelKey<BlockStateModelPart> ARMS = new StandaloneModelKey<>(() -> NookTech.MODID + ":gondola_bail_arms");
    static final StandaloneModelKey<BlockStateModelPart> HANGER = new StandaloneModelKey<>(() -> NookTech.MODID + ":gondola_hanger");
    static final StandaloneModelKey<BlockStateModelPart> GRIP = new StandaloneModelKey<>(() -> NookTech.MODID + ":gondola_grip");
    /** Where the hanger's top and the grip are set over the floor (their own foot), in blocks: the rope runs eight pixels higher. */
    private static final float GRIP_AT = 2.0F;
    private static final int[] NO_TINTS = new int[0];

    public static final class State extends EntityRenderState {
        float heading;
        float pitch;
        float roll;
        /** Whether the camera rides in it, in first person: the hanger's leg and arm are left out. */
        boolean riderView;
    }

    GondolaRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(BUCKET, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/gondola_bucket")));
        event.register(BAIL, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/gondola_bail")));
        event.register(ARMS, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/gondola_bail_arms")));
        event.register(HANGER, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/gondola_hanger")));
        event.register(GRIP, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/gondola_grip")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.ENTITY_RENDERER,
                renderers -> TecRenderers.entity(renderers, TecEntities.GONDOLA.get(), GondolaRenderer::new));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Gondola gondola, State state, float partialTicks) {
        super.extractRenderState(gondola, state, partialTicks);
        state.heading = -Mth.rotLerp(partialTicks, gondola.yRotO, gondola.getYRot()) * Mth.DEG_TO_RAD;
        double moved = Math.hypot(gondola.getX() - gondola.xo, gondola.getZ() - gondola.zo);
        float pace = (float) Math.min(1.0, moved / Gondola.SPEED);
        float time = gondola.tickCount + partialTicks;
        float swing = 1.0F + 3.0F * pace;
        int seed = gondola.getId();
        state.pitch = swing * Mth.sin(time * 0.11F + seed) * Mth.DEG_TO_RAD;
        state.roll = 0.6F * swing * Mth.sin(time * 0.083F + seed * 1.7F) * Mth.DEG_TO_RAD;
        Minecraft mc = Minecraft.getInstance();
        state.riderView = mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() != null
                && mc.getCameraEntity().getVehicle() == gondola;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        var models = Minecraft.getInstance().getModelManager();
        BlockStateModelPart bucket = models.getStandaloneModel(BUCKET);
        BlockStateModelPart bail = models.getStandaloneModel(BAIL);
        BlockStateModelPart grip = models.getStandaloneModel(GRIP);
        BlockStateModelPart arms = models.getStandaloneModel(ARMS);
        BlockStateModelPart hanger = models.getStandaloneModel(HANGER);
        if (bucket == null || bail == null || grip == null || arms == null || hanger == null) {
            return;
        }
        float hang = (float) RopewayLine.HANG;
        pose.pushPose();
        pose.rotate(Axis.YP.rotation(state.heading));
        // swayed about the grip on the rope
        pose.translate(0.0F, hang, 0.0F);
        pose.rotate(Axis.XP.rotation(state.pitch));
        pose.rotate(Axis.ZP.rotation(state.roll));
        pose.translate(-0.5F, -hang, -0.5F);
        part(pose, collector, bucket, state.lightCoords);
        part(pose, collector, bail, state.lightCoords);
        if (!state.riderView) {
            part(pose, collector, arms, state.lightCoords);
        }
        pose.translate(0.0F, GRIP_AT, 0.0F);
        if (!state.riderView) {
            part(pose, collector, hanger, state.lightCoords);
        }
        part(pose, collector, grip, state.lightCoords);
        pose.popPose();
    }

    private static void part(PoseStack pose, SubmitNodeCollector collector, BlockStateModelPart part, int light) {
        collector.submitMultiLayerBlockModel(pose, List.of(part), false, NO_TINTS, light, OverlayTexture.NO_OVERLAY, 0);
    }

    /** The hanger and grip stand up over its box to the rope: seen while any of it is. */
    @Override
    protected AABB getBoundingBoxForCulling(Gondola gondola, float partialTicks) {
        return gondola.getBoundingBox().inflate(0.5, 0.0, 0.5).expandTowards(0.0, RopewayLine.HANG + 0.3, 0.0);
    }
}

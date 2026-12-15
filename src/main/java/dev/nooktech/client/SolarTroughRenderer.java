package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.power.SolarTroughBlockEntity;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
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
 * The Solar Trough's trough (block/solar_trough_mirror), turned on its north-south axle to face the sun: through the day
 * at the sun's own angle (held to SolarTroughBlockEntity#REACH off the zenith, as a trough's stops are), and through the night back
 * east at an even pace, so it meets the sunrise ready. The sun's angle is the world's own (its sun_angle attribute), so
 * every trough in sight turns as one and as the sun is drawn. While anything is in its way (power.TroughSweep) it stands
 * upright, and it swings there and back at {@link #SWING} rather than jumping. Its mirror is tinted with the sky it shows
 * (SolarTroughBlockEntity#mirrorTint: blue on a clear day, grey in rain, the glow at dawn and dusk, dark at night).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class SolarTroughRenderer implements BlockEntityRenderer<SolarTroughBlockEntity, SolarTroughRenderer.State> {
    /** The axle, in block units: over the middle of the block, at the top of its bearing. */
    private static final float AXLE_Y = 15 / 16F;
    /** How fast it swings to upright, or back to the sun, in degrees a tick: as a trough's drive turns it. */
    private static final float SWING = 1.5F;
    static final StandaloneModelKey<BlockStateModelPart> MIRROR = new StandaloneModelKey<>(() -> NookTech.MODID + ":block/solar_trough_mirror");

    public static final class State extends BlockEntityRenderState {
        float turn;
        int tint;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(MIRROR, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/solar_trough_mirror")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.SOLAR_TROUGH.get(), SolarTroughRenderer::new));
    }

    SolarTroughRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SolarTroughBlockEntity trough, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(trough, state, partialTicks, camera, breakProgress);
        Level level = trough.getLevel();
        if (level == null) {
            state.turn = 0;
            state.tint = SolarTroughBlockEntity.CLEAR_NOON_TINT;
            return;
        }
        state.tint = trough.mirrorTintSeen();
        float target = trough.inTheWaySeen() ? 0 : SolarTroughBlockEntity.turn(SolarTroughBlockEntity.sunAngle(level, trough.getBlockPos()));
        double now = level.getGameTime() + partialTicks;
        // first seen (or after long out of sight, or a world joined since): where it is; else swung toward it
        if (trough.shownAt < 0 || now < trough.shownAt || now - trough.shownAt > 200) {
            trough.shownTurn = target;
        } else {
            float step = (float) ((now - trough.shownAt) * SWING);
            trough.shownTurn += Math.max(-step, Math.min(step, target - trough.shownTurn));
        }
        trough.shownAt = now;
        state.turn = trough.shownTurn;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart part = Minecraft.getInstance().getModelManager().getStandaloneModel(MIRROR);
        if (part == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, AXLE_Y, 0.5F);
        // the sun's angle runs from the east through the zenith to the west: a turn about the north-south axle
        pose.rotate(Axis.ZP.rotationDegrees(state.turn));
        pose.translate(-0.5F, 0, -0.5F);
        collector.submitMultiLayerBlockModel(pose, List.of(part), false, new int[] {state.tint}, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** The trough reaches past its block: drawn while any of it is in view. */
    @Override
    public AABB getRenderBoundingBox(SolarTroughBlockEntity trough) {
        BlockPos pos = trough.getBlockPos();
        return new AABB(pos.getX() - 1, pos.getY(), pos.getZ() - 0.5, pos.getX() + 2, pos.getY() + 2.2, pos.getZ() + 1.5);
    }

    /** The trough itself is drawn here alone: from as far as a block is seen, as the other machines' parts (at the default 64 it went out; the review of 2026-12-14). */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

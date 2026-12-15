package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.shaft.BevelGearboxBlock;
import dev.nooktech.shaft.ClutchBlock;
import dev.nooktech.shaft.HobsonJointBlock;
import dev.nooktech.shaft.ReversingGearBlock;
import dev.nooktech.shaft.ShaftBlockEntity;
import dev.nooktech.shaft.ShaftLine;
import dev.nookworks.client.render.MotorRenderer;
import dev.nookworks.machine.DriveSource;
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
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The turning parts of a line of shafts, going round with the Motor (or Drive Wheel) at the line's end, as far round as
 * its shaft (ShaftBlockEntity, a {@link DriveSource}) - turned about the positive end of their own line, as Nookworks
 * turns everything on one line one way (its MotorRenderer.spin), the way the gears between turn each: a Shaft's rod; a
 * Clutch's two halves, rod and drum, each with the drive on its own side, pulled a pixel apart while a redstone signal
 * holds it disengaged; a Bevel Gearbox's or a Reversing Gear's two shaft ends out of its collars; a Hobson's Joint's two
 * hubs on their shaft ends, and its six rods carried round between them. What stands still - the collars, the gearbox's
 * cabinet, the Clutch's shift collar and lever, the joint's bearing plates - is in the blocks' own models
 * (tools/gen_models.py). The parts are drawn pointing north and turned to their end.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ShaftRenderer implements BlockEntityRenderer<ShaftBlockEntity, ShaftRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> ROD = key("shaft_rod");
    static final StandaloneModelKey<BlockStateModelPart> CLUTCH_HALF = key("clutch_half");
    static final StandaloneModelKey<BlockStateModelPart> STUB = key("bevel_gearbox_stub");
    static final StandaloneModelKey<BlockStateModelPart> HUB = key("hobson_joint_hub");
    static final StandaloneModelKey<BlockStateModelPart> JOINT_ROD = key("hobson_joint_rod");
    /** How far a Hobson's Joint's rods stand out from each hub's axis, in pixels (tools/gen_models.py's HOBSON_R). */
    private static final float ROD_RADIUS = 2.0F;
    /** Its rods, round each hub: a sixth of a turn apart, the first a twelfth round from the hub's top. */
    private static final int RODS = 6;
    /** How far each of a disengaged Clutch's halves stands back from its middle, in blocks. */
    private static final float APART = 1.0F / 16.0F;
    private static final int[] NO_TINTS = new int[0];

    private static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return new StandaloneModelKey<>(() -> NookTech.MODID + ":" + name);
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        for (var key : List.of(ROD, CLUTCH_HALF, STUB, HUB, JOINT_ROD)) {
            String name = key.getName().substring(NookTech.MODID.length() + 1);
            event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/" + name)));
        }
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.SHAFT.get(), ShaftRenderer::new));
    }

    enum Kind { SHAFT, CLUTCH, GEARBOX, JOINT }

    public static final class State extends BlockEntityRenderState {
        Kind kind = Kind.SHAFT;
        List<Direction> ports = List.of();
        final float[] degrees = new float[2];
        boolean apart;
    }

    ShaftRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ShaftBlockEntity shaft, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(shaft, state, partialTicks, camera, breakProgress);
        BlockState block = shaft.getBlockState();
        state.kind = block.getBlock() instanceof ClutchBlock ? Kind.CLUTCH
                : block.getBlock() instanceof HobsonJointBlock ? Kind.JOINT
                : block.getBlock() instanceof BevelGearboxBlock || block.getBlock() instanceof ReversingGearBlock ? Kind.GEARBOX : Kind.SHAFT;
        state.ports = ShaftLine.ports(block);
        state.apart = state.kind == Kind.CLUTCH && block.getValue(ClutchBlock.POWERED);
        state.degrees[0] = shaft.degrees(0, partialTicks);
        state.degrees[1] = shaft.degrees(1, partialTicks);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.ports.size() != 2) {
            return;
        }
        var models = Minecraft.getInstance().getModelManager();
        switch (state.kind) {
            case SHAFT -> draw(models.getStandaloneModel(ROD), state.ports.get(0), state.degrees[0], 0, state, pose, collector);
            case CLUTCH -> {
                for (int i = 0; i < 2; i++) {
                    draw(models.getStandaloneModel(CLUTCH_HALF), state.ports.get(i), state.degrees[i], state.apart ? APART : 0, state, pose,
                            collector);
                }
            }
            case GEARBOX -> {
                for (int i = 0; i < 2; i++) {
                    draw(models.getStandaloneModel(STUB), state.ports.get(i), state.degrees[i], 0, state, pose, collector);
                }
            }
            case JOINT -> {
                for (int i = 0; i < 2; i++) {
                    draw(models.getStandaloneModel(HUB), state.ports.get(i), state.degrees[i], 0, state, pose, collector);
                }
                rods(models.getStandaloneModel(JOINT_ROD), state, pose, collector);
            }
        }
    }

    /**
     * A Hobson's Joint's rods, where its input hub has carried them. Worked in the joint's own frame - x out of its input
     * face backward (the input face at -x), z out of its output face backward (the output face at -z) - each rod an L,
     * an arm along x through the input hub and an arm along z through the output hub, its bend on the plane between the
     * two shafts: at the input hub's angle a about +x, the rod there has its x-arm at (y, z) = r (cos a, sin a), so its
     * z-arm at (x, y) = r (sin a, cos a) - the output hub's angle 90 - a about +z, the way the line turns it there
     * (kinetic.Spin#bevel). A rod never turns, only goes round: its arms slide in their holes as the hubs turn.
     */
    private static void rods(@Nullable BlockStateModelPart part, State state, PoseStack pose, SubmitNodeCollector collector) {
        if (part == null) {
            return;
        }
        Direction in = state.ports.get(0);
        Direction out = state.ports.get(1);
        if (in.getAxis() == out.getAxis()) {
            return; // set so only by a command: no bend for the rods to go round
        }
        Vector3f x = in.getOpposite().step();
        Vector3f z = out.getOpposite().step();
        Vector3f y = new Vector3f(z).cross(x);
        Quaternionf frame = new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
        // the input hub's angle about the joint's +x: the drawn angle is about its line's positive end
        float a = state.degrees[0] * -in.getAxisDirection().getStep();
        float r = ROD_RADIUS / 16.0F;
        for (int i = 0; i < RODS; i++) {
            double at = Math.toRadians(a + 30.0 + i * (360.0 / RODS));
            float sin = (float) Math.sin(at);
            float cos = (float) Math.cos(at);
            pose.pushPose();
            pose.translate(0.5F, 0.5F, 0.5F);
            pose.rotate(frame);
            pose.translate(r * sin, r * cos, r * sin);
            pose.translate(-0.5F, -0.5F, -0.5F);
            collector.submitMultiLayerBlockModel(pose, List.of(part), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    /** A part drawn pointing north, turned to point {@code to}, {@code out} blocks further out that way, gone round. */
    private static void draw(@Nullable BlockStateModelPart part, Direction to, float degrees, float out, State state, PoseStack pose,
            SubmitNodeCollector collector) {
        if (part == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(MotorRenderer.spin(DriveSource.positive(to.getAxis()), degrees));
        switch (to) {
            case UP -> pose.rotate(Axis.XP.rotationDegrees(90));
            case DOWN -> pose.rotate(Axis.XP.rotationDegrees(-90));
            default -> pose.rotate(Axis.YP.rotationDegrees(-((to.toYRot() + 180) % 360)));
        }
        pose.translate(0.0F, 0.0F, -out);
        pose.translate(-0.5F, -0.5F, -0.5F);
        collector.submitMultiLayerBlockModel(pose, List.of(part), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** The rods and the turning parts are drawn here alone: from as far as a block is seen, as the other machines' parts (at the default 64 it went out; the review of 2026-12-14). */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

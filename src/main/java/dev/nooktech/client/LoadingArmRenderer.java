package dev.nooktech.client;

import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.conveyor.LoadingArmBlock;
import dev.nooktech.conveyor.LoadingArmBlockEntity;
import dev.nooktech.conveyor.LoadingArmBlockEntity.Swing;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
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
 * The Loading Arm's arm, reaching to where its wrist is in its swing ({@link LoadingArmBlockEntity#swing}): a
 * telescoping boom from its shoulder over the turret, tilted toward the wrist and drawn out or in to reach it, the claw
 * hanging level from its end, and what it holds in the claw. The wrist is brought along a path - hovering over the belt
 * before the machine, down to pick up, up and over to the funnel, back. Worked out in pixels of the arm drawn facing
 * north (reaching south), as tools/gen_models.py's loading_arm draws its parts; turned to the arm's facing.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class LoadingArmRenderer implements BlockEntityRenderer<LoadingArmBlockEntity, LoadingArmRenderer.State> {
    /** The boom's tubes, thickest first (tools/gen_models.py's ARM_SECTIONS). */
    static final List<StandaloneModelKey<BlockStateModelPart>> BOOM = List.of(key("loading_arm_boom_0"),
            key("loading_arm_boom_1"), key("loading_arm_boom_2"), key("loading_arm_boom_3"));
    static final StandaloneModelKey<BlockStateModelPart> CLAW = key("loading_arm_claw");
    static final StandaloneModelKey<BlockStateModelPart> CLAW_SHUT = key("loading_arm_claw_shut");
    /** The wire the claw is let down on past the boom's reach, a block long (scaled to its length). */
    static final StandaloneModelKey<BlockStateModelPart> CABLE = key("loading_arm_cable");
    /**
     * The boom's reach drawn all in, and how far each tube can slide out of the one before (all slide alike, so the
     * reach is SHORTEST plus the tubes after the first times their slide; tools/gen_models.py's ARM_SECTION, ARM_STEP).
     */
    private static final float SHORTEST = 9.5F;
    private static final float SLIDE = 7.25F;
    /**
     * Its shoulder, between the yoke's cheeks over the turret: high, and at the back of the machine's top, so the boom
     * reaching down to the belt clears the machine's edge.
     */
    private static final float SHOULDER_Y = 11;
    private static final float SHOULDER_Z = 12.25F;
    /**
     * Where the wrist goes, {y, z}: hovering over the belt before the machine (two blocks down, a block back), down at
     * what lies on it, over the funnel with the boom drawn in (where it waits while the machine has no room), and the
     * top of the way over.
     */
    private static final float[] HOVER = {-9, 24};
    private static final float[] PICK = {-16.5F, 24};
    private static final float[] FUNNEL = {13.5F, 3.75F};
    private static final float[] OVER = {22, 12};
    /**
     * How far under the wrist what it holds hangs, and its size: its top under the slide its fingers hang from, a flat
     * item's too (the user, 2026-11-15: the fingers hung from nothing; the slide put under the wrist, what it holds a
     * little lower).
     */
    private static final float HELD_BELOW = 5.35F;
    private static final float HELD_SIZE = 0.35F;
    private static final int[] NO_TINTS = new int[0];

    private final ItemModelResolver items;

    private static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return new StandaloneModelKey<>(() -> NookTech.MODID + ":" + name);
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        for (var key : Stream.concat(BOOM.stream(), Stream.of(CLAW, CLAW_SHUT, CABLE)).toList()) {
            String name = key.getName().substring(NookTech.MODID.length() + 1);
            event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/" + name)));
        }
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.LOADING_ARM.get(), LoadingArmRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        /** How many blocks further down its belt lies than a single block's foot (LoadingArmBlockEntity#depth). */
        int depth;
        /** The wrist, {y, z} in pixels. */
        final float[] wrist = new float[2];
        boolean shut;
        final ItemStackRenderState item = new ItemStackRenderState();
    }

    LoadingArmRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LoadingArmBlockEntity arm, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(arm, state, partialTicks, camera, breakProgress);
        state.facing = arm.getBlockState().getValue(LoadingArmBlock.FACING);
        state.depth = arm.getLevel() == null ? 0 : LoadingArmBlockEntity.depth(arm.getLevel(), arm.getBlockPos());
        float t = smooth(arm.through(partialTicks));
        Swing swing = arm.swing();
        // over a belt a block further down (on a two-high machine), hovering and picking as much lower
        float[] hover = {HOVER[0] - 16 * state.depth, HOVER[1]};
        float[] pick = {PICK[0] - 16 * state.depth, PICK[1]};
        float[] at = switch (swing) {
            case HOVER -> hover;
            case PICK -> lerp(hover, pick, t);
            // up off the belt first, then over the top to the funnel
            case CARRY -> t < 0.3F ? lerp(pick, hover, t / 0.3F) : bezier(hover, OVER, FUNNEL, (t - 0.3F) / 0.7F);
            case RETURN -> bezier(FUNNEL, OVER, hover, t);
        };
        state.wrist[0] = at[0];
        state.wrist[1] = at[1];
        state.shut = swing == Swing.CARRY || swing == Swing.PICK && t > 0.8F;
        this.items.updateForTopItem(state.item, state.shut ? arm.held() : net.minecraft.world.item.ItemStack.EMPTY,
                ItemDisplayContext.FIXED, arm.getLevel(), null, (int) arm.getBlockPos().asLong());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var models = Minecraft.getInstance().getModelManager();
        // the boom: tilted toward the wrist, drawn out to reach it, every tube sliding out of the one before alike
        float dz = state.wrist[1] - SHOULDER_Z;
        float dy = state.wrist[0] - SHOULDER_Y;
        float tubes = BOOM.size() - 1;
        float longest = SHORTEST + tubes * SLIDE;
        // past the boom's reach (a belt three blocks down), the boom drawn all out to over the wrist and the claw let down
        // the rest of the way on its wire
        float cable = 0;
        if (dz * dz + dy * dy > longest * longest && Math.abs(dz) < longest) {
            float over = -(float) Math.sqrt(longest * longest - dz * dz);
            cable = over - dy;
            dy = over;
        }
        float reach = Math.clamp((float) Math.sqrt(dz * dz + dy * dy), SHORTEST, longest);
        float slide = (reach - SHORTEST) / tubes;
        float tilt = (float) Math.atan2(dy, dz);

        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-((state.facing.toYRot() + 180) % 360)));
        pose.translate(0.0F, (SHOULDER_Y - 8) / 16.0F, (SHOULDER_Z - 8) / 16.0F);
        // a part is drawn pointing south (+z) from its pivot: turned up by an angle from +z toward +y, about x backwards
        pose.rotate(Axis.XP.rotation(-tilt));
        for (int i = 0; i < BOOM.size(); i++) {
            pose.pushPose();
            pose.translate(0.0F, 0.0F, i * slide / 16.0F);
            part(models.getStandaloneModel(BOOM.get(i)), state, pose, collector);
            pose.popPose();
        }
        pose.translate(0.0F, 0.0F, reach / 16.0F);
        pose.rotate(Axis.XP.rotation(tilt)); // level again: the claw hangs straight down
        if (cable > 0) {
            pose.pushPose();
            pose.scale(1.0F, cable / 16.0F, 1.0F);
            part(models.getStandaloneModel(CABLE), state, pose, collector);
            pose.popPose();
            pose.translate(0.0F, -cable / 16.0F, 0.0F);
        }
        part(models.getStandaloneModel(state.shut ? CLAW_SHUT : CLAW), state, pose, collector);
        if (!state.item.isEmpty()) {
            pose.translate(0.0F, -HELD_BELOW / 16.0F, 0.0F);
            pose.scale(HELD_SIZE, HELD_SIZE, HELD_SIZE);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        }
        pose.popPose();
    }

    /** A part drawn about its pivot at the block's middle, where the pose now stands. */
    private static void part(@Nullable BlockStateModelPart part, State state, PoseStack pose, SubmitNodeCollector collector) {
        if (part == null) {
            return;
        }
        pose.pushPose();
        pose.translate(-0.5F, -0.5F, -0.5F);
        collector.submitMultiLayerBlockModel(pose, List.of(part), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    private static float[] lerp(float[] a, float[] b, float t) {
        return new float[] {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
    }

    private static float[] bezier(float[] a, float[] c, float[] b, float t) {
        float u = 1 - t;
        return new float[] {u * u * a[0] + 2 * u * t * c[0] + t * t * b[0], u * u * a[1] + 2 * u * t * c[1] + t * t * b[1]};
    }

    /** It reaches a block back and two down - three on a two-high machine. */
    @Override
    public AABB getRenderBoundingBox(LoadingArmBlockEntity arm) {
        return new AABB(arm.getBlockPos()).inflate(1.5, 3.5, 1.5);
    }

    /** The arm is drawn here alone: from as far as a block is seen, as the other machines' parts (at the default 64 it went out; the review of 2026-12-14). */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

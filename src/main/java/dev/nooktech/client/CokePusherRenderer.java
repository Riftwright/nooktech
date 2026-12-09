package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.machine.Facing;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nooktech.steel.CokePusherBlock;
import dev.nooktech.steel.CokePusherBlockEntity;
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
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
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
 * The Coke Pusher's ram (models/block/coke_pusher_ram, tools/gen_models_ports.py): its head - the oven's door on that
 * side - and its beam, run in once the far door is open and back before it shuts (a push's ticks from its block event,
 * CokePusherBlockEntity#pushedAt, as BrickFurnaceRenderer opens the doors from the oven's). Drawn facing south and turned
 * with the block, its light the air out from its cylinder's back.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class CokePusherRenderer implements BlockEntityRenderer<CokePusherBlockEntity, CokePusherRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> RAM = new StandaloneModelKey<>(() -> NookTech.MODID + ":coke_pusher_ram");
    private static final int[] NO_TINTS = new int[0];
    /** How far the ram goes in, in pixels: its head through the door and into the chamber. */
    static final float TRAVEL = 12;
    /** The ram's stroke within a push: in from when the doors are open, at the end of its stroke as the coke falls out, back. */
    private static final float IN_FROM = BrickFurnaceRenderer.DOOR_MOVES;
    private static final float IN_AT = CokeOvenBlockEntity.PUSH_DROPS;
    private static final float BACK_AT = IN_AT + (IN_AT - IN_FROM);

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(RAM, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/coke_pusher_ram")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.COKE_PUSHER.get(), CokePusherRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        /** How far in the ram is, 0 at rest to 1 at the end of its stroke. */
        float in;
    }

    CokePusherRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CokePusherBlockEntity pusher, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(pusher, state, partialTicks, camera, breakProgress);
        state.facing = pusher.getBlockState().getOptionalValue(CokePusherBlock.FACING).orElse(Direction.SOUTH);
        Level level = pusher.getLevel();
        state.in = level == null ? 0 : stroke(level.getGameTime() - pusher.pushedAt() + partialTicks);
    }

    /** How far in the ram is {@code t} ticks into a push: at rest while the doors open, in eased, back eased, at rest after. */
    static float stroke(float t) {
        if (t < IN_FROM || t >= BACK_AT) {
            return 0;
        }
        float f = t < IN_AT ? (t - IN_FROM) / (IN_AT - IN_FROM) : 1 - (t - IN_AT) / (BACK_AT - IN_AT);
        return Mth.smoothstep(Math.clamp(f, 0, 1));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart ram = Minecraft.getInstance().getModelManager().getStandaloneModel(RAM);
        if (ram == null) {
            return;
        }
        pose.pushPose();
        ram(pose, state.facing, state.in);
        collector.submitMultiLayerBlockModel(pose, List.of(ram), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /**
     * From the block's corner to the ram's model, {@code in} of the way in: turned with the block, run in toward its front.
     * Public for tests.
     */
    public static void ram(PoseStack pose, Direction facing, float in) {
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-Facing.yaw(facing)));
        pose.translate(-0.5F, -0.5F, -0.5F);
        pose.translate(0.0F, 0.0F, in * TRAVEL / 16.0F); // its ram toward the south, into the oven
    }

    /**
     * Its block, and the ram out of it: its crosshead most of a block out behind, its head three quarters of a block into
     * the oven at the end of its stroke (the ram's model is a block and a half long). With the block's own cube alone, the
     * ram went from the edge of the view while it was still in it.
     */
    @Override
    public AABB getRenderBoundingBox(CokePusherBlockEntity pusher) {
        return box(pusher.getBlockPos(), pusher.getBlockState().getOptionalValue(CokePusherBlock.FACING).orElse(Direction.SOUTH));
    }

    /** Public for tests. */
    public static AABB box(BlockPos pos, Direction facing) {
        Vec3 ahead = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        return new AABB(pos).expandTowards(ahead.scale(TRAVEL / 16.0F)).expandTowards(ahead.scale(-1.0));
    }

    /** Seen as far as the oven it works is. */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

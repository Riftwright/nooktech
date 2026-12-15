package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.conveyor.BeltJoints;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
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
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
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
 * A Conveyor Belt's drum hubs, turning with its drums as it runs ({@link ConveyorBeltBlockEntity#drumDegrees}) - the
 * belt's top going the way it carries - and standing where they stopped while it does not. The hub is one model on the
 * right rail about its axle (tools/gen_models.py's conveyor_hub), set at each of {@link ConveyorBeltBlock#hubs} and
 * turned half round for the left rail, out in the ring of a gearbox where one stands there ({@link BeltJoints}); the rest
 * of the belt is in its block model.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ConveyorBeltRenderer implements BlockEntityRenderer<ConveyorBeltBlockEntity, ConveyorBeltRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> HUB = new StandaloneModelKey<>(() -> NookTech.MODID + ":conveyor_hub");
    private static final int[] NO_TINTS = new int[0];

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(HUB, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/conveyor_hub")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, renderers -> {
            TecRenderers.blockEntity(renderers, TecBlockEntities.CONVEYOR_BELT.get(), ConveyorBeltRenderer::new);
            // a Sorting Tunnel is a belt: its drums' hubs where its run ends
            TecRenderers.blockEntity(renderers, TecBlockEntities.SORTING_TUNNEL.get(), ConveyorBeltRenderer::new);
            TecRenderers.blockEntity(renderers, TecBlockEntities.SPLITTER_TUNNEL.get(), ConveyorBeltRenderer::new);
        });
    }

    public static final class State extends BlockEntityRenderState {
        List<ConveyorBeltBlock.Hub> hubs = List.of();
        Direction facing = Direction.NORTH;
        float degrees;
        /** Whether a gearbox stands at its front end, on its left rail and its right. */
        boolean jointLeft, jointRight;
    }

    ConveyorBeltRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ConveyorBeltBlockEntity belt, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(belt, state, partialTicks, camera, breakProgress);
        BlockState block = belt.getBlockState();
        state.hubs = ConveyorBeltBlock.hubs(block);
        state.facing = block.getValue(ConveyorBeltBlock.FACING);
        state.degrees = state.hubs.isEmpty() ? 0 : belt.drumDegrees(partialTicks);
        Level level = belt.getLevel();
        boolean ends = level != null && block.getValue(ConveyorBeltBlock.HEAD);
        state.jointLeft = ends && BeltJoints.at(level, belt.getBlockPos(), block, false);
        state.jointRight = ends && BeltJoints.at(level, belt.getBlockPos(), block, true);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart hub = state.hubs.isEmpty() ? null : Minecraft.getInstance().getModelManager().getStandaloneModel(HUB);
        if (hub == null) {
            return;
        }
        for (ConveyorBeltBlock.Hub at : state.hubs) {
            pose.pushPose();
            pose.translate(0.5F, 0.5F, 0.5F);
            // drawn facing north, turned to the belt's facing, as its blockstate turns its model
            pose.rotate(Axis.YP.rotationDegrees(-((state.facing.toYRot() + 180) % 360)));
            pose.translate(0.0F, (float) (at.axle() - 8) / 16.0F, (float) (at.along() - 8) / 16.0F);
            if (!at.right()) {
                pose.rotate(Axis.YP.rotationDegrees(180));
            }
            // out past a flat end's place where it stands so (a slope's high end): turned half round for the left, +x is
            // outward either side
            boolean joint = at.along() < 8 && (at.right() ? state.jointRight : state.jointLeft);
            pose.translate((float) (at.out() + (joint ? BeltJoints.HUB_OUT : 0)) / 16.0F, 0.0F, 0.0F);
            // carrying north, the drum's top goes north: round the east-pointing axle backwards (on the left, turned half
            // round, the axle points west and the same way round is forwards)
            pose.rotate(Axis.XP.rotationDegrees(at.right() ? -state.degrees : state.degrees));
            pose.translate(-0.5F, -0.5F, -0.5F);
            collector.submitMultiLayerBlockModel(pose, List.of(hub), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    /** Only a belt with a drummed end has hubs to draw ({@link ConveyorBeltBlock#hubs}): most of a run has none. Public for tests. */
    public static boolean drums(BlockState state) {
        return state.getValue(ConveyorBeltBlock.HEAD)
                || state.getValue(ConveyorBeltBlock.TAIL) && state.getValue(ConveyorBeltBlock.CORNER) == ConveyorBeltBlock.Corner.NONE;
    }

    @Override
    public boolean shouldRender(ConveyorBeltBlockEntity belt, Vec3 camera) {
        return drums(belt.getBlockState()) && BlockEntityRenderer.super.shouldRender(belt, camera);
    }

    /** A slope's high end's drum stands a block up. */
    @Override
    public AABB getRenderBoundingBox(ConveyorBeltBlockEntity belt) {
        BlockPos pos = belt.getBlockPos();
        return new AABB(pos.getX() - 0.25, pos.getY() - 0.25, pos.getZ() - 0.25, pos.getX() + 1.25, pos.getY() + 2.25, pos.getZ() + 1.25);
    }
}

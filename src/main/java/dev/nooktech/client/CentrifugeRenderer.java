package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.centrifuge.CentrifugeBlockEntity;
import dev.nooktech.machine.Facing;
import dev.nooktech.machine.TecMachineBlock;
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
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The Centrifuge's rotor, in the bowl on its lid: a hub and four buckets on their arms (models/block/centrifuge_rotor, from
 * tools/gen_models_centrifuge.py), turned about the bowl's middle as far as its block entity has spun it - gathering speed
 * while it works and running down after (CentrifugeBlockEntity#clientTick). Standing still in the block's model, a
 * centrifuge at work looked switched off. Drawn facing south and turned with the machine, as its block's models are.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class CentrifugeRenderer implements BlockEntityRenderer<CentrifugeBlockEntity, CentrifugeRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> ROTOR = new StandaloneModelKey<>(() -> NookTech.MODID + ":centrifuge_rotor");
    private static final int[] NO_TINTS = new int[0];

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(ROTOR, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/centrifuge_rotor")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.CENTRIFUGE.get(), CentrifugeRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        /** How far round the rotor has turned, in degrees. */
        float angle;
    }

    CentrifugeRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CentrifugeBlockEntity centrifuge, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(centrifuge, state, partialTicks, camera, breakProgress);
        state.facing = centrifuge.getBlockState().getOptionalValue(TecMachineBlock.FACING).orElse(Direction.SOUTH);
        state.angle = centrifuge.rotorAngle(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart rotor = Minecraft.getInstance().getModelManager().getStandaloneModel(ROTOR);
        if (rotor == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-Facing.yaw(state.facing)));
        // turned the way a clock's hands go, seen from above
        pose.rotate(Axis.YP.rotationDegrees(-state.angle));
        pose.translate(-0.5F, -0.5F, -0.5F);
        collector.submitMultiLayerBlockModel(pose, List.of(rotor), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** Seen as far as the rest of the block is: the rotor is part of its shape. */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

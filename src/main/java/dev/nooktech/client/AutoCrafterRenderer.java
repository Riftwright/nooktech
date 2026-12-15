package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.Facing;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The Auto Crafter's ram, drawn moving: down onto the fixture plate and back up for each thing it makes (the server tells
 * a client near it as a block event: AutoCrafterBlockEntity#triggerEvent), a stroke at most every {@link
 * AutoCrafterBlockEntity#STROKE_TICKS} ticks, so a fast gear has it go without a rest; at rest it stands up under the
 * arm. Its model (models/block/auto_crafter_ram, from tools/gen_models.py) is drawn as the block's are, facing south,
 * turned with the machine, as Nookworks' moving parts are (its CrankRenderer).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class AutoCrafterRenderer implements BlockEntityRenderer<AutoCrafterBlockEntity, AutoCrafterRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> RAM = new StandaloneModelKey<>(() -> NookTech.MODID + ":auto_crafter_ram");
    /**
     * How far the ram goes down, in pixels: its head from under the arm (its foot at y 13) onto the plate (its top at
     * y 11), and its rod's top no further than the arm's underside. 2.5 sank the head half a pixel into the plate.
     */
    private static final float TRAVEL = 2.0F;
    /** A stroke's parts, in ticks: down, held on the plate, back up (the rest of STROKE_TICKS). */
    private static final float DOWN = 2.5F;
    private static final float HOLD = 1.5F;
    private static final int[] NO_TINTS = new int[0];

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(RAM, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/auto_crafter_ram")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.AUTO_CRAFTER.get(), AutoCrafterRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        /** How far down the ram is, 0 up to 1 on the plate. */
        float down;
    }

    AutoCrafterRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(AutoCrafterBlockEntity crafter, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(crafter, state, partialTicks, camera, breakProgress);
        state.facing = crafter.getBlockState().getOptionalValue(TecMachineBlock.FACING).orElse(Direction.SOUTH);
        state.down = crafter.getLevel() == null ? 0 : stroke(crafter.getLevel().getGameTime() - crafter.strokeAt() + partialTicks);
    }

    /** How far down the ram is {@code t} ticks into a stroke: eased down, held, eased back up; up outside one. */
    static float stroke(float t) {
        if (t < 0 || t >= AutoCrafterBlockEntity.STROKE_TICKS) {
            return 0;
        }
        if (t < DOWN) {
            float f = t / DOWN;
            return f * f;
        }
        if (t < DOWN + HOLD) {
            return 1;
        }
        float f = (t - DOWN - HOLD) / (AutoCrafterBlockEntity.STROKE_TICKS - DOWN - HOLD);
        return 1 - Mth.sin(f * Mth.HALF_PI);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart ram = Minecraft.getInstance().getModelManager().getStandaloneModel(RAM);
        if (ram == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-Facing.yaw(state.facing)));
        pose.translate(-0.5F, -0.5F, -0.5F);
        pose.translate(0.0F, -state.down * TRAVEL / 16.0F, 0.0F);
        collector.submitMultiLayerBlockModel(pose, List.of(ram), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** The ram is drawn here alone: from as far as a block is seen, as the other machines' parts (at the default 64 it went out; the review of 2026-12-14). */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

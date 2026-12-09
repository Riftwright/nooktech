package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nooktech.NookTech;
import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.automation.FrontMachineBlock;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The Block Placer's ram, stroking out of its bezel and back for each block it sets (the server tells the players near it
 * as a block event: BlockPlacerBlockEntity#RAM_EVENT, kept as its rammedAt): out quickly, as if it pushed the block into
 * place, and drawn back eased, all within the beat it sets blocks at ({@link BlockPlacerBlockEntity#INTERVAL}), so on
 * and on it strokes without a rest. It goes past the block's face into the space the block is set in, where a block
 * filling that space hides the stroke's far end, as it would a real ram's; at rest the plate stands in its bezel. Its
 * model (models/block/block_placer_ram, from tools/gen_models.py's block_placer) is drawn as the block's are, facing
 * south, turned to whichever of the six ways it points, and lit by the space before it, the one its face looks into, as
 * the front's own face is ({@link ElectricSifterRenderer#faceLight}): the placer is a whole block, its own cell dark
 * inside, and lit by its own cell the plate drew near black.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class BlockPlacerRenderer implements BlockEntityRenderer<BlockPlacerBlockEntity, BlockPlacerRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> RAM = new StandaloneModelKey<>(() -> NookTech.MODID + ":block_placer_ram");
    /** How far the ram goes out, in pixels: its face from half a pixel inside the front to a pixel and a half past it. */
    private static final float TRAVEL = 2.0F;
    /** A stroke's parts, in ticks: out, then back for the rest of the beat. */
    private static final float OUT = 1.25F;
    private static final float STROKE = BlockPlacerBlockEntity.INTERVAL;
    private static final int[] NO_TINTS = new int[0];

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(RAM, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/block_placer_ram")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.BLOCK_PLACER.get(), BlockPlacerRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        /** How far out the ram is, 0 at rest up to 1 at the end of its stroke. */
        float out;
    }

    BlockPlacerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BlockPlacerBlockEntity placer, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(placer, state, partialTicks, camera, breakProgress);
        state.facing = placer.getBlockState().getOptionalValue(FrontMachineBlock.FACING).orElse(Direction.SOUTH);
        Level level = placer.getLevel();
        if (level == null) {
            state.out = 0;
            return;
        }
        state.lightCoords = ElectricSifterRenderer.faceLight(level, placer.getBlockState(), placer.getBlockPos().relative(state.facing));
        state.out = stroke(level.getGameTime() - placer.rammedAt() + partialTicks);
    }

    /** How far out the ram is {@code t} ticks into a stroke: thrown out, slowing to its end, then drawn back eased; home outside one. */
    static float stroke(float t) {
        if (t < 0 || t >= STROKE) {
            return 0;
        }
        if (t < OUT) {
            float f = 1 - t / OUT;
            return 1 - f * f;
        }
        float f = (t - OUT) / (STROKE - OUT);
        return 1 - Mth.smoothstep(f);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart ram = Minecraft.getInstance().getModelManager().getStandaloneModel(RAM);
        if (ram == null) {
            return;
        }
        pose.pushPose();
        BlockBreakerRenderer.pointTo(pose, state.facing);
        pose.translate(0.0F, 0.0F, state.out * TRAVEL / 16.0F); // the front is south
        collector.submitMultiLayerBlockModel(pose, List.of(ram), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /**
     * Seen as far as the rest of the block is worth seeing: the plate is the front's one bright thing, and gone at the
     * 64 blocks a block entity is drawn to by default, it left an empty recess.
     */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

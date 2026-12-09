package dev.nooktech.client;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.automation.BlockBreakerBlockEntity;
import dev.nooktech.automation.FrontMachineBlock;
import dev.nooktech.machine.Facing;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.machine.MachineBlockEntity;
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
 * The Block Breaker's cutter, turning while it breaks: a turn a second, the way a drill turns seen from behind it; when it
 * stops, it runs down to a stand over half a second (a quarter turn) rather than stopping dead, and starts again from
 * where it stood. Its model (models/block/block_breaker_cutter: the boss and its four teeth, from tools/gen_models.py's
 * block_breaker) is drawn as the block's are, facing south, turned to whichever of the six ways it points, and turned
 * about its own axis there; the brass collar it turns in is the block's.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class BlockBreakerRenderer implements BlockEntityRenderer<BlockBreakerBlockEntity, BlockBreakerRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> CUTTER = new StandaloneModelKey<>(() -> NookTech.MODID + ":block_breaker_cutter");
    /** How fast the cutter turns while it breaks, in degrees a tick: a turn a second. */
    static final float SPEED = 18.0F;
    /** How long it takes to run down to a stand once it stops, in ticks, slowing evenly. */
    static final float COAST = 10.0F;
    private static final int[] NO_TINTS = new int[0];

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(CUTTER, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/block_breaker_cutter")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.BLOCK_BREAKER.get(), BlockBreakerRenderer::new));
    }

    /**
     * Turns {@code pose}, about the block's middle, from a front machine's models' south to {@code facing}, as
     * tools/gen_models.py's front_machine turns them: about the vertical the four ways round, and pointing up or down
     * tipped over its east-west axis, its lid to the north pointing up and to the south pointing down (their VERTICAL
     * models, which no blockstate turns further).
     */
    static void pointTo(PoseStack pose, Direction facing) {
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(switch (facing) {
            case UP -> Axis.XP.rotationDegrees(-90);
            case DOWN -> Axis.XP.rotationDegrees(90);
            default -> Axis.YP.rotationDegrees(-Facing.yaw(facing));
        });
        pose.translate(-0.5F, -0.5F, -0.5F);
    }

    /** How each cutter drawn has turned: where it stood when it stopped, so it runs down and starts again from there. */
    private final Map<BlockBreakerBlockEntity, Spin> spins = new WeakHashMap<>();

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        /** How far round the cutter is, in degrees, about its axis out of the front. */
        float angle;
    }

    BlockBreakerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BlockBreakerBlockEntity breaker, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(breaker, state, partialTicks, camera, breakProgress);
        BlockState block = breaker.getBlockState();
        state.facing = block.getOptionalValue(FrontMachineBlock.FACING).orElse(Direction.SOUTH);
        boolean running = block.getOptionalValue(MachineBlockEntity.RUNNING).orElse(false);
        double now = breaker.getLevel() == null ? 0 : breaker.getLevel().getGameTime() + (double) partialTicks;
        state.angle = this.spins.computeIfAbsent(breaker, b -> new Spin()).angle(running, now);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart cutter = Minecraft.getInstance().getModelManager().getStandaloneModel(CUTTER);
        if (cutter == null) {
            return;
        }
        pose.pushPose();
        pointTo(pose, state.facing);
        // about the cutter's axis, the front's middle (its boss's, x and y 8): counter-clockwise seen from before it
        pose.translate(0.5F, 0.5F, 0.0F);
        pose.rotate(Axis.ZP.rotationDegrees(state.angle));
        pose.translate(-0.5F, -0.5F, 0.0F);
        collector.submitMultiLayerBlockModel(pose, List.of(cutter), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /**
     * Seen as far as the rest of the block is worth seeing: the cutter is part of its shape, and gone at the 64 blocks a
     * block entity is drawn to by default, it left an empty collar in the front.
     */
    @Override
    public int getViewDistance() {
        return 128;
    }

    /**
     * One cutter's turning, kept on the client from frame to frame (the server tells it only whether it runs). Times are
     * game ticks with the partial tick, as doubles: a float of a long-lived world's clock loses the partial tick.
     */
    static final class Spin {
        private boolean running;
        /** While it runs: its angle less the clock's share, so it turns on from where it started. */
        private double from;
        /** Once it stops: where it comes to a stand, and when it began to run down. */
        private double rest;
        private double stoppedAt = Double.NEGATIVE_INFINITY;

        /** Its angle at {@code now}, in degrees, {@code running} or not then; a cutter never seen running stands at 0. */
        float angle(boolean running, double now) {
            if (running != this.running) {
                if (running) {
                    this.from = this.runningDown(now) - now * SPEED;
                } else {
                    this.rest = this.from + now * SPEED + SPEED * COAST / 2;
                    this.stoppedAt = now;
                }
                this.running = running;
            }
            return (float) ((running ? this.from + now * SPEED : this.runningDown(now)) % 360.0);
        }

        /** Where it stands at {@code now} once stopped: slowing evenly from its full speed to a stand at {@link #rest}. */
        private double runningDown(double now) {
            double left = Math.max(0, COAST - (now - this.stoppedAt));
            return this.rest - SPEED * left * left / (2 * COAST);
        }
    }
}

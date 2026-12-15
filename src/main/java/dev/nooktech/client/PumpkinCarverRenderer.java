package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.carving.PumpkinCarverBlock;
import dev.nooktech.carving.PumpkinCarverBlockEntity;
import dev.nooktech.machine.Facing;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.Clamp;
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
import net.minecraft.util.Mth;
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
 * The Pumpkin Carver's lid at work: its turntable, the pumpkin on it, and its knife, drawn as the block's are - facing
 * south, turned with the machine - from the block event each pumpkin begun sends (PumpkinCarverBlockEntity#triggerEvent:
 * when, and how many ticks it takes). A pumpkin given time to be seen carved is played through: the knife at the back
 * cuts three times into the pumpkin's back, the face it leaves is there, and the table turns it round to show the face
 * at the front, where it waits till it is done. Faster than that (a gear's), the table spins the pumpkins through and
 * the knife stays back. Standing, the pumpkin waits with its back to the knife. Models from tools/gen_models.py's
 * pumpkin_carver: the table, the pumpkin whole and carved (its face to the knife), the knife's head.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class PumpkinCarverRenderer implements BlockEntityRenderer<PumpkinCarverBlockEntity, PumpkinCarverRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> TABLE = key("pumpkin_carver_table");
    static final StandaloneModelKey<BlockStateModelPart> PUMPKIN = key("pumpkin_carver_pumpkin");
    static final StandaloneModelKey<BlockStateModelPart> CARVED = key("pumpkin_carver_pumpkin_carved");
    static final StandaloneModelKey<BlockStateModelPart> KNIFE = key("pumpkin_carver_knife");
    /**
     * The fewest ticks a pumpkin is played through in, a quicker one spun through; where the cutting ends (both the block
     * entity's, which times the cuts' sound by them), the face is there, and the turn round to the front ends, in parts
     * of a pumpkin's time.
     */
    static final int SHOWN = PumpkinCarverBlockEntity.SHOWN;
    static final float CUT = PumpkinCarverBlockEntity.CUT;
    static final float FACE = 0.43F;
    static final float TURNED = 0.72F;
    /** How far a cut takes the knife, in pixels: in (from the back toward the front) and down. */
    private static final float REACH = 1.4F;
    private static final float DIP = 0.3F;
    /** How fast the table spins a quick gear's pumpkins through, in degrees a tick. */
    private static final float SPIN = 24.0F;
    private static final int[] NO_TINTS = new int[0];

    private static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return new StandaloneModelKey<>(() -> NookTech.MODID + ":" + name);
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        for (var key : List.of(TABLE, PUMPKIN, CARVED, KNIFE)) {
            String name = key.getName().substring(NookTech.MODID.length() + 1);
            event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/" + name)));
        }
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.PUMPKIN_CARVER.get(), PumpkinCarverRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        boolean pumpkin;
        boolean carved;
        /** How far round the table has turned the pumpkin from its back to the knife, in degrees. */
        float turn;
        /** How far in the knife is, 0 back up to 1 in the pumpkin. */
        float knife;
    }

    PumpkinCarverRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PumpkinCarverBlockEntity carver, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(carver, state, partialTicks, camera, breakProgress);
        BlockState block = carver.getBlockState();
        state.facing = block.getOptionalValue(TecMachineBlock.FACING).orElse(Direction.SOUTH);
        boolean loaded = block.getOptionalValue(PumpkinCarverBlock.LOADED).orElse(false);
        boolean running = block.getOptionalValue(MachineBlockEntity.RUNNING).orElse(false);
        state.pumpkin = loaded;
        state.carved = false;
        state.turn = 0;
        state.knife = 0;
        if (!loaded || !running || carver.getLevel() == null) {
            return;
        }
        // the clock taken apart in whole ticks first: a float of the whole game time loses the partial tick in a long-lived
        // world, and the carving stepped once a tick, the table jumping round (r21 review, T11-5), as the Enchanter's knew
        long time = carver.getLevel().getGameTime();
        int ticks = carver.carveTicks();
        if (ticks < SHOWN) {
            state.turn = (Math.floorMod(time, (long) (360 / SPIN)) + partialTicks) * SPIN % 360.0F;
            return;
        }
        float p = (time - carver.carveAt() + partialTicks) / ticks;
        if (p < 0 || p >= 1) {
            return;
        }
        state.carved = p >= FACE;
        state.knife = p < CUT ? cut(p / CUT * 3.0F % 1.0F) : 0;
        state.turn = p < CUT ? 0 : p < TURNED ? 180.0F * ease((p - CUT) / (TURNED - CUT)) : 180.0F;
    }

    /** How far in the knife is {@code t} of the way through one of its cuts: eased in, held, drawn back. */
    static float cut(float t) {
        if (t < 0.35F) {
            float f = t / 0.35F;
            return f * f;
        }
        if (t < 0.55F) {
            return 1;
        }
        return 1 - Mth.sin((t - 0.55F) / 0.45F * Mth.HALF_PI);
    }

    /** Smoothly from 0 to 1, slow at both ends, as a table brought round and stopped. */
    static float ease(float t) {
        t = Clamp.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var models = Minecraft.getInstance().getModelManager();
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-Facing.yaw(state.facing)));
        pose.translate(-0.5F, -0.5F, -0.5F);
        // the table, and the pumpkin on it, turned about the table's middle
        pose.pushPose();
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(state.turn));
        pose.translate(-0.5F, 0.0F, -0.5F);
        draw(models.getStandaloneModel(TABLE), state, pose, collector);
        if (state.pumpkin) {
            draw(models.getStandaloneModel(state.carved ? CARVED : PUMPKIN), state, pose, collector);
        }
        pose.popPose();
        // the knife, in and down into the pumpkin's back
        pose.pushPose();
        pose.translate(0.0F, -state.knife * DIP / 16.0F, state.knife * REACH / 16.0F); // the back is north: forward is south
        draw(models.getStandaloneModel(KNIFE), state, pose, collector);
        pose.popPose();
        pose.popPose();
    }

    private static void draw(@Nullable BlockStateModelPart part, State state, PoseStack pose, SubmitNodeCollector collector) {
        if (part != null) {
            collector.submitMultiLayerBlockModel(pose, List.of(part), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        }
    }

    /** Its table, pumpkin and knife are drawn here alone: from as far as a block is seen, as the other machines' parts (at the default 64 it went out; the review of 2026-12-14). */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

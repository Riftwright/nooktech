package dev.nooktech.client;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.machine.Facing;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.sifter.ElectricSifterBlock;
import dev.nooktech.sifter.ElectricSifterBlock.Heap;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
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
 * The Electric Sifter's tray, shaken on its springs while it sifts: thrown side to side across its front, a shake every
 * {@link #SHAKE_TICKS} ticks, lifting a little at each end of the throw as a screen on springs does; at rest on them
 * otherwise. Standing still in the block's model, the tray of a sifter at work looked switched off. Sifters side by
 * side shake out of step, each from its own place: in step, a row of them moved as one. The tray is drawn for what is
 * heaped on it ({@link ElectricSifterBlock#HEAP}: models/block/electric_sifter_tray_&lt;heap&gt;, electric_sifter_tray
 * bare, from tools/gen_models.py's electric_sifter, whose cabinet keeps the springs), facing south and turned with the
 * machine, as the block's models are. The sifter is a whole block, its own cell dark inside, so the tray is lit by the
 * air over it and round it, as its faces were in the block's model ({@link #trayLight}): lit by its own cell, it drew
 * near black.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ElectricSifterRenderer implements BlockEntityRenderer<ElectricSifterBlockEntity, ElectricSifterRenderer.State> {
    /** The tray's model for each thing it can show heaped, and bare. */
    static final Map<Heap, StandaloneModelKey<BlockStateModelPart>> TRAYS = new EnumMap<>(Heap.class);
    /** A shake's length, in ticks: once each way and back. */
    static final int SHAKE_TICKS = 3;
    /** How far the tray is thrown either way across the front, and how far it lifts at each end of the throw, in pixels. */
    private static final float THROW = 0.4F;
    private static final float LIFT = 0.15F;
    /** The spaces the tray takes its light from: over it, and beside it (a block set over it leaves the sides'). */
    private static final Direction[] LIT_FROM = {Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final int[] NO_TINTS = new int[0];

    static {
        for (Heap heap : Heap.values()) {
            String name = heap == Heap.NONE ? "electric_sifter_tray" : "electric_sifter_tray_" + heap.getSerializedName();
            TRAYS.put(heap, new StandaloneModelKey<>(() -> NookTech.MODID + ":" + name));
        }
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        for (var key : TRAYS.values()) {
            String name = key.getName().substring(NookTech.MODID.length() + 1);
            event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/" + name)));
        }
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.ELECTRIC_SIFTER.get(), ElectricSifterRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        Heap heap = Heap.NONE;
        /** How far the tray is out of its place, in pixels: across the front (to the right, seen from before it), and up. */
        float across;
        float up;
    }

    ElectricSifterRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ElectricSifterBlockEntity sifter, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(sifter, state, partialTicks, camera, breakProgress);
        BlockState block = sifter.getBlockState();
        state.facing = block.getOptionalValue(TecMachineBlock.FACING).orElse(Direction.SOUTH);
        state.heap = block.getOptionalValue(ElectricSifterBlock.HEAP).orElse(Heap.NONE);
        state.across = 0;
        state.up = 0;
        Level level = sifter.getLevel();
        if (level == null) {
            return;
        }
        state.lightCoords = trayLight(level, block, sifter.getBlockPos());
        if (!block.getOptionalValue(MachineBlockEntity.RUNNING).orElse(false)) {
            return;
        }
        // its place's own start within a shake, a fraction of it (the clock taken within a shake first: a float of the
        // whole game time loses the partial tick in a long-lived world)
        float start = (Mth.getSeed(sifter.getBlockPos()) >>> 16 & 0xFF) / 256.0F * SHAKE_TICKS;
        float t = Math.floorMod(level.getGameTime(), SHAKE_TICKS) + partialTicks + start;
        float swing = Mth.sin(t / SHAKE_TICKS * Mth.TWO_PI);
        state.across = THROW * swing;
        state.up = LIFT * Math.abs(swing);
    }

    /**
     * The light the tray of the sifter {@code block} at {@code pos} is drawn in: the lightest of the spaces over it and
     * beside it, as its own faces there are lit ({@link #faceLight}).
     */
    public static int trayLight(Level level, BlockState block, BlockPos pos) {
        int light = 0;
        for (Direction side : LIT_FROM) {
            light = LightCoordsUtil.max(light, faceLight(level, block, pos.relative(side)));
        }
        return light;
    }

    /**
     * The light a face of {@code block} looking into the space at {@code pos} is drawn in, as the game lights a block
     * model's face at the block's edge: that space's light, with {@code block}'s own glow - not the glow of whatever stands
     * there (a magma block, itself drawn full bright, had a tray beside it drawn full bright too). None if that space is
     * not loaded, its light not known there: an unloaded column reads as open sky, bright as day in a cave.
     */
    public static int faceLight(Level level, BlockState block, BlockPos pos) {
        return level.isLoaded(pos) ? LightCoordsUtil.getLightCoords(LightCoordsUtil.BrightnessGetter.DEFAULT, level, block, pos) : 0;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart tray = Minecraft.getInstance().getModelManager().getStandaloneModel(TRAYS.get(state.heap));
        if (tray == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-Facing.yaw(state.facing)));
        pose.translate(-0.5F, -0.5F, -0.5F);
        pose.translate(state.across / 16.0F, state.up / 16.0F, 0.0F);
        collector.submitMultiLayerBlockModel(pose, List.of(tray), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /**
     * Seen as far as the rest of the block is worth seeing: the tray is part of its shape, and gone at the 64 blocks a
     * block entity is drawn to by default, it left the springs standing open over the lid.
     */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.machine.Facing;
import dev.nooktech.machine.TecMachineBlock;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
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
 * The Enchanter's book, its pages turned while it works: every {@link #EVERY} ticks a leaf lifts off the right page and
 * is laid over onto the left in {@link #TURN} ticks, slow to lift and slow to settle, as the Pumpkin Carver's table is
 * brought round (PumpkinCarverRenderer#ease); enchanters side by side turn theirs out of step, each from its own place.
 * Nothing turned in it, and an enchanter at work looked like one standing idle. The leaf (models/block/enchanter_leaf,
 * from tools/gen_models.py's enchanter: the right page's face on top, the left page's under it) is drawn only while it
 * turns - the pages under it are the block's - about the book's gutter, tilted with the book, facing south and turned
 * with the machine as the block's models are.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class EnchanterRenderer implements BlockEntityRenderer<EnchanterBlockEntity, EnchanterRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> LEAF = new StandaloneModelKey<>(() -> NookTech.MODID + ":enchanter_leaf");
    /** Ticks from one page turned to the next, and the ticks a page takes to turn. */
    static final int EVERY = 40;
    static final int TURN = 12;
    /**
     * The book's tilt to whoever stands at its front, and the point it is tilted about, in pixels (gen_models.py's
     * enchanter: its tilt); the gutter the leaf turns about, before that tilt: x 8, at the leaf's middle - over the pages'
     * top (y 14.8) by half its 0.05 - so laid over, it lies as far over the left page as it lay over the right.
     */
    private static final float TILT = 22.5F;
    private static final float TILT_X = 8.0F;
    private static final float TILT_Y = 13.8F;
    private static final float TILT_Z = 8.0F;
    private static final float GUTTER_Y = 14.825F;
    private static final int[] NO_TINTS = new int[0];

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(LEAF, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/enchanter_leaf")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.ENCHANTER.get(), EnchanterRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        /** How far over the leaf is, in degrees: 0 on the right page (not drawn) up to 180 on the left. */
        float turn;
    }

    EnchanterRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(EnchanterBlockEntity enchanter, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(enchanter, state, partialTicks, camera, breakProgress);
        BlockState block = enchanter.getBlockState();
        state.facing = block.getOptionalValue(TecMachineBlock.FACING).orElse(Direction.SOUTH);
        state.turn = 0;
        if (!block.getOptionalValue(MachineBlockEntity.RUNNING).orElse(false) || enchanter.getLevel() == null) {
            return;
        }
        // its place's own start within the round (the clock taken within it first: a float of the whole game time loses
        // the partial tick in a long-lived world)
        long start = Math.floorMod(Mth.getSeed(enchanter.getBlockPos()) >>> 16, (long) EVERY);
        float t = Math.floorMod(enchanter.getLevel().getGameTime() + start, (long) EVERY) + partialTicks;
        if (t < TURN) {
            state.turn = 180.0F * PumpkinCarverRenderer.ease(t / TURN);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart leaf = state.turn > 0 ? Minecraft.getInstance().getModelManager().getStandaloneModel(LEAF) : null;
        if (leaf == null) {
            return;
        }
        pose.pushPose();
        leaf(pose, state.facing, state.turn);
        collector.submitMultiLayerBlockModel(pose, List.of(leaf), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /**
     * From the block's corner to the leaf's model, turned {@code turn} degrees over, the machine facing {@code facing}.
     * Public for tests.
     */
    public static void leaf(PoseStack pose, Direction facing, float turn) {
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-Facing.yaw(facing)));
        pose.translate(-0.5F, -0.5F, -0.5F);
        // into the book's tilted plane, over the gutter there (the leaf's own model is tilted with the book, so the turn
        // is made in that plane and the tilt undone after it), and round the gutter: its outer edge up and over to the left
        pose.translate(TILT_X / 16.0F, TILT_Y / 16.0F, TILT_Z / 16.0F);
        pose.rotate(Axis.XP.rotationDegrees(TILT));
        pose.translate(0.0F, (GUTTER_Y - TILT_Y) / 16.0F, 0.0F);
        pose.rotate(Axis.ZP.rotationDegrees(turn));
        pose.translate(0.0F, -(GUTTER_Y - TILT_Y) / 16.0F, 0.0F);
        pose.rotate(Axis.XP.rotationDegrees(-TILT));
        pose.translate(-TILT_X / 16.0F, -TILT_Y / 16.0F, -TILT_Z / 16.0F);
    }

    /**
     * Its block, and a quarter of one over it: a leaf stands up over the book's top as it turns. With the block's cube
     * alone, the leaf went from the edge of the view while its tip was still in it.
     */
    @Override
    public AABB getRenderBoundingBox(EnchanterBlockEntity enchanter) {
        return box(enchanter.getBlockPos());
    }

    /** Public for tests. */
    public static AABB box(BlockPos pos) {
        return new AABB(pos).expandTowards(0.0, 0.25, 0.0);
    }
}

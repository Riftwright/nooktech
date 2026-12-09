package dev.nooktech.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.machine.Facing;
import dev.nooktech.packing.BalerBlockEntity;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.recycling.BalerBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Nookworks' Baler as the add-on's machine, drawn moving (packing.BalerBlockEntity): its ram, the rod over it and the bale
 * under it are drawn here - Nookworks' own, cut out of its model by their names (tools/gen_models_baler.py) - and left out
 * of its block model ({@link Frame}: Nookworks' model with the quads inside them dropped, where the block entity's model
 * data says it draws them). A Baler with no block entity (Nookworks alone, the packing part off, or one set down before
 * the add-on that nothing has asked of yet) keeps Nookworks' whole still model.
 * <p>
 * A bale pressed: the ram lifts a pixel (its rod drawn up into the cylinder), drives down onto the bale and squeezes it
 * two pixels lower, holds, and goes back up as the bale stands again ({@link #press}); a bale opened: the ram lifts off
 * it while its strap is cut, and is set back ({@link #open}). While it has wire a coil of it lies on the crosshead's
 * end, thinner as it runs low, turning a quarter as a bale is tied. Drawn facing south and turned with the block, as
 * Nookworks' blockstate turns its model.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class BalerRenderer implements BlockEntityRenderer<BalerBlockEntity, BalerRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> RAM = key("baler_ram");
    static final StandaloneModelKey<BlockStateModelPart> ROD = key("baler_rod");
    static final StandaloneModelKey<BlockStateModelPart> BALE = key("baler_bale");
    static final StandaloneModelKey<BlockStateModelPart> SPOOL = key("baler_spool");
    static final StandaloneModelKey<BlockStateModelPart> COIL = key("baler_coil");
    private static final int[] NO_TINTS = new int[0];
    /** The parts drawn moving, as Nookworks' model has them (its element boxes, in pixels, facing south). */
    private static final float[][] MOVING = {{6, 8, 6, 10, 11, 10}, {2, 7, 2, 14, 8, 14}, {3, 2, 3, 13, 7, 13}};
    /** The rod's top under the crosshead, the bale's foot on the plinth and its height, in pixels. */
    private static final float ROD_TOP = 11;
    private static final float ROD_LENGTH = 3;
    private static final float BALE_FOOT = 2;
    private static final float BALE_HEIGHT = 5;
    /** The coil's axis, along the crosshead's end (x and y, in pixels); its thickness at each step, of its full. */
    private static final float COIL_X = 1.5F;
    private static final float COIL_Y = 14.5F;
    private static final float[] COIL_SIZE = {0, 0.5F, 0.75F, 1.0F};

    private static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return new StandaloneModelKey<>(() -> NookTech.MODID + ":" + name);
    }

    /** Its parts' models, each under the key it is drawn by: a key is the model's by identity, not by its name. */
    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(RAM, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/baler_ram")));
        event.register(ROD, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/baler_rod")));
        event.register(BALE, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/baler_bale")));
        event.register(SPOOL, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/baler_spool")));
        event.register(COIL, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/baler_coil")));
    }

    /** Every Baler state's model wrapped, to leave its moving parts out where they are drawn here. */
    @SubscribeEvent
    static void wrap(ModelEvent.ModifyBakingResult event) {
        event.getBakingResult().blockStateModels().replaceAll((state, model) -> state.getBlock() instanceof BalerBlock ? new Frame(model) : model);
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.BALER.get(), BalerRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        /** Where its ram is, in pixels from where it rests on the bale: up a pixel, down two. */
        float ram;
        /** Its coil's step, 0 none to 3 full, and how far it has turned, in degrees. */
        int coil;
        float turn;
    }

    BalerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BalerBlockEntity baler, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(baler, state, partialTicks, camera, breakProgress);
        state.facing = baler.getBlockState().getOptionalValue(HorizontalDirectionalBlock.FACING).orElse(Direction.SOUTH);
        float t = baler.getLevel() == null ? -1 : baler.getLevel().getGameTime() - baler.strokeAt() + partialTicks;
        state.ram = baler.strokeKind() == BalerBlockEntity.OPEN_EVENT ? open(t) : press(t);
        state.coil = baler.coilShown();
        state.turn = baler.strokeKind() == BalerBlockEntity.PRESS_EVENT ? tie(t) : 0;
    }

    /** The ram {@code t} ticks into a pressing: lifted, driven down onto the bale, held, eased back; at rest outside one. */
    static float press(float t) {
        if (t < 0 || t >= BalerBlockEntity.STROKE_TICKS) {
            return 0;
        }
        if (t < 3) {
            return Mth.sin(t / 3 * Mth.HALF_PI);
        }
        if (t < BalerBlockEntity.Stroke.PRESS_LANDS) {
            float f = (t - 3) / (BalerBlockEntity.Stroke.PRESS_LANDS - 3);
            return 1 - 3 * f * f;
        }
        if (t < BalerBlockEntity.Stroke.PRESS_RELEASES) {
            return -2;
        }
        float f = (t - BalerBlockEntity.Stroke.PRESS_RELEASES) / (BalerBlockEntity.STROKE_TICKS - BalerBlockEntity.Stroke.PRESS_RELEASES);
        return -2 * (1 - Mth.sin(f * Mth.HALF_PI));
    }

    /** The ram {@code t} ticks into an opening: lifted a pixel off the bale while its strap is cut, set back. */
    static float open(float t) {
        if (t < 0 || t >= BalerBlockEntity.OPEN_TICKS) {
            return 0;
        }
        if (t < 4) {
            return Mth.sin(t / 4 * Mth.HALF_PI);
        }
        if (t < 8) {
            return 1;
        }
        return Mth.cos((t - 8) / (BalerBlockEntity.OPEN_TICKS - 8) * Mth.HALF_PI);
    }

    /** The coil's turn {@code t} ticks into a pressing: a quarter while the bale is held and tied. */
    static float tie(float t) {
        float from = BalerBlockEntity.Stroke.PRESS_LANDS;
        float to = BalerBlockEntity.Stroke.PRESS_RELEASES;
        return t <= from || t >= BalerBlockEntity.STROKE_TICKS ? 0 : t >= to ? 90 : 90 * (t - from) / (to - from);
    }

    /**
     * Seen as far as the rest of the block is worth seeing: its ram, rod and bale are cut out of its block model at any
     * distance, and gone at the 64 blocks a block entity is drawn to by default, it stood hollow (as BlockBreakerRenderer's
     * cutter; the self-review of 2026-11-14).
     */
    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var models = Minecraft.getInstance().getModelManager();
        BlockStateModelPart ram = models.getStandaloneModel(RAM);
        BlockStateModelPart rod = models.getStandaloneModel(ROD);
        BlockStateModelPart bale = models.getStandaloneModel(BALE);
        if (ram == null || rod == null || bale == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-Facing.yaw(state.facing)));
        pose.translate(-0.5F, -0.5F, -0.5F);

        pose.pushPose();
        pose.translate(0.0F, state.ram / 16.0F, 0.0F);
        this.draw(pose, collector, ram, state);
        pose.popPose();

        pose.pushPose();
        stretch(pose, ROD_TOP, (ROD_LENGTH - state.ram) / ROD_LENGTH);
        this.draw(pose, collector, rod, state);
        pose.popPose();

        pose.pushPose();
        stretch(pose, BALE_FOOT, (BALE_HEIGHT + Math.min(0, state.ram)) / BALE_HEIGHT);
        this.draw(pose, collector, bale, state);
        pose.popPose();

        BlockStateModelPart spool = models.getStandaloneModel(SPOOL);
        BlockStateModelPart coil = models.getStandaloneModel(COIL);
        if (state.coil > 0 && spool != null && coil != null) {
            this.draw(pose, collector, spool, state);
            float size = COIL_SIZE[Math.min(state.coil, COIL_SIZE.length - 1)];
            pose.pushPose();
            pose.translate(COIL_X / 16.0F, COIL_Y / 16.0F, 0.0F);
            pose.rotate(Axis.ZP.rotationDegrees(state.turn));
            pose.scale(size, size, 1.0F);
            pose.translate(-COIL_X / 16.0F, -COIL_Y / 16.0F, 0.0F);
            this.draw(pose, collector, coil, state);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Scales what is drawn next up and down about the height {@code at} (pixels) by {@code by}. */
    private static void stretch(PoseStack pose, float at, float by) {
        pose.translate(0.0F, at / 16.0F, 0.0F);
        pose.scale(1.0F, Math.max(0.01F, by), 1.0F);
        pose.translate(0.0F, -at / 16.0F, 0.0F);
    }

    private void draw(PoseStack pose, SubmitNodeCollector collector, BlockStateModelPart part, State state) {
        collector.submitMultiLayerBlockModel(pose, List.of(part), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
    }

    /**
     * A Baler's block model: Nookworks' own, but where its block entity draws its moving parts (its model data, {@link
     * BalerBlockEntity#DRAWN}) with the quads that lie inside them left out - its ram, its rod and its bale, each box turned
     * as the block is.
     */
    static final class Frame extends DelegateBlockStateModel {
        /** Each part of Nookworks' model with its moving parts' quads dropped: made as first asked, from any meshing thread. */
        private final Map<BlockStateModelPart, BlockStateModelPart> cut = new ConcurrentHashMap<>();

        Frame(BlockStateModel delegate) {
            super(delegate);
        }

        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> out) {
            if (!Boolean.TRUE.equals(level.getModelData(pos).get(BalerBlockEntity.DRAWN))) {
                super.collectParts(level, pos, state, random, out);
                return;
            }
            List<BlockStateModelPart> own = new ArrayList<>();
            super.collectParts(level, pos, state, random, own);
            Direction facing = state.getOptionalValue(HorizontalDirectionalBlock.FACING).orElse(Direction.SOUTH);
            for (BlockStateModelPart part : own) {
                out.add(this.cut.computeIfAbsent(part, p -> cut(p, facing)));
            }
        }

        /** {@code part} without the quads inside the moving parts' boxes, turned to {@code facing}. */
        static BlockStateModelPart cut(BlockStateModelPart part, Direction facing) {
            float[][] boxes = turned(facing);
            Map<Direction, List<BakedQuad>> quads = new HashMap<>();
            for (Direction side : Direction.values()) {
                quads.put(side, keep(part.getQuads(side), boxes));
            }
            return new Cut(part, quads, keep(part.getQuads(null), boxes));
        }

        private static List<BakedQuad> keep(List<BakedQuad> quads, float[][] boxes) {
            List<BakedQuad> kept = new ArrayList<>(quads.size());
            for (BakedQuad quad : quads) {
                if (!inside(quad, boxes)) {
                    kept.add(quad);
                }
            }
            return kept;
        }

        /** Whether every corner of {@code quad} lies in one of {@code boxes}. */
        static boolean inside(BakedQuad quad, float[][] boxes) {
            for (float[] box : boxes) {
                if (in(quad.position0(), box) && in(quad.position1(), box) && in(quad.position2(), box) && in(quad.position3(), box)) {
                    return true;
                }
            }
            return false;
        }

        private static boolean in(Vector3fc corner, float[] box) {
            float e = 1.0E-3F;
            float x = corner.x() * 16;
            float y = corner.y() * 16;
            float z = corner.z() * 16;
            return x >= box[0] - e && x <= box[3] + e && y >= box[1] - e && y <= box[4] + e && z >= box[2] - e && z <= box[5] + e;
        }

        /** The moving parts' boxes turned as a Baler facing {@code facing} is drawn: clockwise from above, as its blockstate turns it. */
        static float[][] turned(Direction facing) {
            int quarters = Math.round(Facing.yaw(facing) / 90.0F) & 3;
            float[][] boxes = new float[MOVING.length][];
            for (int i = 0; i < MOVING.length; i++) {
                float[] b = MOVING[i].clone();
                for (int q = 0; q < quarters; q++) {
                    // a quarter clockwise from above: (x, z) to (16 - z, x)
                    b = new float[] {16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]};
                }
                boxes[i] = b;
            }
            return boxes;
        }
    }

    /** A part with some of its quads left out, as the part it was made from in all else. */
    private record Cut(BlockStateModelPart part, Map<Direction, List<BakedQuad>> quads, List<BakedQuad> loose) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? this.loose : this.quads.get(direction);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return this.part.useAmbientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return this.part.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return this.part.materialFlags();
        }

        @Override
        public TriState ambientOcclusion() {
            return this.part.ambientOcclusion();
        }
    }
}

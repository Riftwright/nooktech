package dev.nooktech.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.math.Quadrant;

import dev.nooktech.NookTech;
import dev.nooktech.conveyor.BeltJoints;
import dev.nooktech.conveyor.BeltSlide;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorSupports;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.util.TriState;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * A Conveyor Belt's model with its supports ({@link ConveyorSupports}) and its gearboxes onto a belt it carries onto
 * from the side ({@link BeltJoints}): its block state's own model, and the legs, braces, brackets, hangers and gearboxes
 * what is round it calls for, each a model of its own turned to the belt's facing - drawn as the chunk is meshed, so they
 * change as the ground, a wall, a ceiling or a belt beside it does.
 * <p>
 * And its moving belt as fast as its run goes, and the way ({@link ConveyorBeltBlockEntity#MOTION}, its model data): a
 * running belt's model has the belt, its corner and its drums' lagging slid a bare Motor's pace the way it was laid; at
 * another speed or driven backward, those quads are drawn with the texture slid at that speed, that way (each quad at
 * the same place in it) - tools/textures/gen_tec.py's conveyor motions, fourteen of each. The belt is plain but for its
 * splice, the same either way, as a belt run backward is. Between two ticks the textures are slid on by {@link BeltSurface}.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ConveyorSupportModel extends DelegateBlockStateModel {
    /** Each support and gearbox model, by its name, for each facing (north, east, south, west: the models' turns). */
    private static final Map<Direction, Map<String, StandaloneModelKey<BlockStateModelPart>>> KEYS = new HashMap<>();

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Map<String, StandaloneModelKey<BlockStateModelPart>> keys = new HashMap<>();
            List<String> names = new ArrayList<>(ConveyorSupports.allModels());
            names.add(BeltJoints.LEFT);
            names.add(BeltJoints.RIGHT);
            for (String name : names) {
                keys.put(name, new StandaloneModelKey<>(() -> NookTech.MODID + ":conveyor_support/" + name + "/" + facing.getName()));
            }
            KEYS.put(facing, keys);
        }
    }

    /**
     * Each moving texture's motions (conveyor.BeltSlide: which they are, and how they are named) as particle-only models,
     * to have their sprites (tools/gen_models.py's conveyor_motions).
     */
    private static final Map<String, StandaloneModelKey<BlockStateModelPart>> MOTIONS = new HashMap<>();

    static {
        for (BeltSlide.Kind moving : BeltSlide.Kind.values()) {
            for (String name : BeltSlide.motionNames(moving.texture)) {
                MOTIONS.put(name, new StandaloneModelKey<>(() -> NookTech.MODID + ":conveyor_motion/" + name));
            }
        }
    }

    private final Map<Direction, Map<String, BlockStateModelPart>> parts;
    /** Each moving texture's sprite at a bare Motor's pace, to its motions' sprites. */
    private final Map<TextureAtlasSprite, TextureAtlasSprite[]> motions;
    /** Parts drawn at a motion, by the part and the motion: made as first asked, from any meshing thread. */
    private final Map<BlockStateModelPart, BlockStateModelPart[]> moved = new ConcurrentHashMap<>();

    private ConveyorSupportModel(BlockStateModel delegate, Map<Direction, Map<String, BlockStateModelPart>> parts,
            Map<TextureAtlasSprite, TextureAtlasSprite[]> motions) {
        super(delegate);
        this.parts = parts;
        this.motions = motions;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        for (Map.Entry<Direction, Map<String, StandaloneModelKey<BlockStateModelPart>>> byFacing : KEYS.entrySet()) {
            // the blockstate's turns from north (gen_models' TURN_NORTH): north 0, east 90, south 180, west 270
            Quadrant turn = Quadrant.parseJson(((int) byFacing.getKey().toYRot() + 180) % 360);
            BlockModelRotation rotation = BlockModelRotation.get(Quadrant.fromXYAngles(Quadrant.R0, turn));
            for (Map.Entry<String, StandaloneModelKey<BlockStateModelPart>> model : byFacing.getValue().entrySet()) {
                event.register(model.getValue(), SimpleUnbakedStandaloneModel.simpleModelWrapper(
                        NookTech.id("block/conveyor_support/" + model.getKey()), rotation));
            }
        }
        MOTIONS.forEach((name, key) -> event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/conveyor_motion/" + name))));
    }

    /** Every belt state's model wrapped, its supports baked beside it. */
    @SubscribeEvent
    static void wrap(ModelEvent.ModifyBakingResult event) {
        Map<Direction, Map<String, BlockStateModelPart>> parts = new HashMap<>();
        for (Map.Entry<Direction, Map<String, StandaloneModelKey<BlockStateModelPart>>> byFacing : KEYS.entrySet()) {
            Map<String, BlockStateModelPart> baked = new HashMap<>();
            byFacing.getValue().forEach((name, key) -> {
                BlockStateModelPart part = event.getBakingResult().standaloneModels().get(key);
                if (part != null) {
                    baked.put(name, part);
                }
            });
            parts.put(byFacing.getKey(), baked);
        }
        Map<TextureAtlasSprite, TextureAtlasSprite[]> motions = new HashMap<>();
        for (BeltSlide.Kind moving : BeltSlide.Kind.values()) {
            List<String> names = BeltSlide.motionNames(moving.texture);
            TextureAtlasSprite[] sprites = new TextureAtlasSprite[names.size()];
            boolean all = true;
            for (int i = 0; i < names.size(); i++) {
                BlockStateModelPart part = event.getBakingResult().standaloneModels().get(MOTIONS.get(names.get(i)));
                sprites[i] = part == null ? null : part.particleMaterial().sprite();
                all &= sprites[i] != null;
            }
            if (all) {
                motions.put(sprites[0], sprites);
            }
        }
        // a Sorting Tunnel's too: its belt moves and it stands on the same legs
        event.getBakingResult().blockStateModels().replaceAll((state, model) ->
                state.getBlock() instanceof ConveyorBeltBlock ? new ConveyorSupportModel(model, parts, motions) : model);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> out) {
        if (!(state.getBlock() instanceof ConveyorBeltBlock)) {
            super.collectParts(level, pos, state, random, out);
            return;
        }
        Integer motion = state.getValue(ConveyorBeltBlock.RUNNING) ? level.getModelData(pos).get(ConveyorBeltBlockEntity.MOTION) : null;
        int index = motion == null ? 0 : BeltSlide.motionIndex(motion);
        if (index == 0 || this.motions.isEmpty()) {
            super.collectParts(level, pos, state, random, out);
        } else {
            List<BlockStateModelPart> own = new ArrayList<>();
            super.collectParts(level, pos, state, random, own);
            for (BlockStateModelPart part : own) {
                BlockStateModelPart[] made = this.moved.computeIfAbsent(part, p -> new BlockStateModelPart[BeltSlide.MOTIONS]);
                BlockStateModelPart drawn = made[index];
                out.add(drawn != null ? drawn : this.move(part, made, index));
            }
        }
        Map<String, BlockStateModelPart> facing = parts.get(state.getValue(ConveyorBeltBlock.FACING));
        List<String> round = ConveyorSupports.of(level, pos, state);
        round.addAll(BeltJoints.of(level, pos, state));
        for (String name : round) {
            BlockStateModelPart part = facing.get(name);
            if (part != null) {
                out.add(part);
            }
        }
    }

    /** {@code part} with its moving quads drawn at the motion {@code index}, kept in {@code made}; the part itself where it has none. */
    private BlockStateModelPart move(BlockStateModelPart part, BlockStateModelPart[] made, int index) {
        Map<Direction, List<BakedQuad>> quads = new HashMap<>();
        List<BakedQuad> loose = new ArrayList<>();
        boolean any = false;
        for (Direction side : Direction.values()) {
            List<BakedQuad> moved = new ArrayList<>();
            any |= this.moveAll(part.getQuads(side), moved, index);
            quads.put(side, moved);
        }
        any |= this.moveAll(part.getQuads(null), loose, index);
        BlockStateModelPart result = any ? new Moved(part, quads, loose) : part;
        made[index] = result;
        return result;
    }

    /** Adds {@code quads} to {@code out}, a moving texture's slid to the motion {@code index}; returns whether any was. */
    private boolean moveAll(List<BakedQuad> quads, List<BakedQuad> out, int index) {
        boolean any = false;
        for (BakedQuad quad : quads) {
            TextureAtlasSprite from = quad.materialInfo().sprite();
            TextureAtlasSprite[] to = this.motions.get(from);
            if (to == null) {
                out.add(quad);
                continue;
            }
            any = true;
            TextureAtlasSprite sprite = to[index];
            BakedQuad.MaterialInfo info = quad.materialInfo();
            BakedQuad.MaterialInfo material = new BakedQuad.MaterialInfo(sprite, info.layer(), info.itemRenderType(), info.itemGlintRenderType(),
                    info.itemGlintSpecialRenderType(), info.tintIndex(), info.shadeDirectionOverride(), info.lightEmission(), info.ambientOcclusion());
            out.add(new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(), uv(quad.packedUV0(), from, sprite),
                    uv(quad.packedUV1(), from, sprite), uv(quad.packedUV2(), from, sprite), uv(quad.packedUV3(), from, sprite), quad.direction(),
                    material, quad.bakedNormals(), quad.bakedColors()));
        }
        return any;
    }

    /** A point in the sprite {@code from} at the same place in {@code to}. */
    private static long uv(long packed, TextureAtlasSprite from, TextureAtlasSprite to) {
        float u = (UVPair.unpackU(packed) - from.getU0()) / (from.getU1() - from.getU0());
        float v = (UVPair.unpackV(packed) - from.getV0()) / (from.getV1() - from.getV0());
        return UVPair.pack(to.getU0() + u * (to.getU1() - to.getU0()), to.getV0() + v * (to.getV1() - to.getV0()));
    }

    /** A part with its quads redrawn, as the part it was made from in all else. */
    private record Moved(BlockStateModelPart part, Map<Direction, List<BakedQuad>> quads, List<BakedQuad> loose) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@org.jspecify.annotations.Nullable Direction direction) {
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

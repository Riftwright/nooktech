package dev.nooktech.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.math.Quadrant;

import dev.nooktech.NookTech;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * Nookworks' Energy Cable drawn meeting the add-on's framed machines. Their sides stand a pixel back from the block
 * between the corner posts, so the cable's flange, drawn at its own face, hung a pixel off the side it fed (the user,
 * 2026-11-25, of the Powered Smithing Table: 「ケーブルをつなぐと、微妙に隙間ができるのが気になる」). Against such a side the
 * cable's side is drawn sunk a pixel into the machine's block (tools/gen_models_storage.py's energy_cable_side_sunk),
 * as the Storage Cable's plug is against a chest (client.storage.StorageCablePlugModel). Whether a side stands back is
 * read from the machine's own baked model - a face of it a pixel in, over the middle of that side, and none at the
 * block's face there - so no list of machines is kept. Nookworks' cable is not changed: only how this client draws it.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class EnergyCablePlugModel extends DelegateBlockStateModel {
    private static final Map<Direction, StandaloneModelKey<BlockStateModelPart>> SUNK = new EnumMap<>(Direction.class);

    static {
        for (Direction side : Direction.values()) {
            SUNK.put(side, new StandaloneModelKey<>(() -> NookTech.MODID + ":energy_cable_side_sunk/" + side.getSerializedName()));
        }
    }

    /** How far a side stands back from its block, in pixels, past which the cable is drawn sunk: one. */
    private static final float PIXEL = 1.0F / 16.0F;

    /** The cable's side model as Nookworks' blockstate turns it toward each side (north as drawn). */
    private static BlockModelRotation turn(Direction side) {
        return BlockModelRotation.get(switch (side) {
            case NORTH -> Quadrant.fromXYAngles(Quadrant.R0, Quadrant.R0);
            case EAST -> Quadrant.fromXYAngles(Quadrant.R0, Quadrant.R90);
            case SOUTH -> Quadrant.fromXYAngles(Quadrant.R0, Quadrant.R180);
            case WEST -> Quadrant.fromXYAngles(Quadrant.R0, Quadrant.R270);
            case UP -> Quadrant.fromXYAngles(Quadrant.R270, Quadrant.R0);
            case DOWN -> Quadrant.fromXYAngles(Quadrant.R90, Quadrant.R0);
        });
    }

    /** Every cable state's own model: a state with its sunk sides unjoined is drawn from it, the sunk sides added. */
    private final Map<BlockState, BlockStateModel> plain;
    private final Map<Direction, BlockStateModelPart> sunk;
    /** Every block's model, to read a neighbour's sides from. */
    private final Map<BlockState, BlockStateModel> all;
    /**
     * Whether a block's side stands back a pixel: per state, a bit for each side; read once, from many meshing threads -
     * one table for every cable state's model, made again with each baking.
     */
    private final Map<BlockState, Integer> standsBack;

    private EnergyCablePlugModel(BlockStateModel delegate, Map<BlockState, BlockStateModel> plain, Map<Direction, BlockStateModelPart> sunk,
            Map<BlockState, BlockStateModel> all, Map<BlockState, Integer> standsBack) {
        super(delegate);
        this.plain = plain;
        this.sunk = sunk;
        this.all = all;
        this.standsBack = standsBack;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        SUNK.forEach((side, key) -> event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/energy_cable_side_sunk"), turn(side))));
    }

    @SubscribeEvent
    static void wrap(ModelEvent.ModifyBakingResult event) {
        Map<Direction, BlockStateModelPart> sunk = new EnumMap<>(Direction.class);
        for (Map.Entry<Direction, StandaloneModelKey<BlockStateModelPart>> side : SUNK.entrySet()) {
            BlockStateModelPart part = event.getBakingResult().standaloneModels().get(side.getValue());
            if (part == null) {
                return; // our model missing: the cable stays as Nookworks draws it
            }
            sunk.put(side.getKey(), part);
        }
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        Map<BlockState, BlockStateModel> plain = new HashMap<>();
        for (BlockState state : ModBlocks.ENERGY_CABLE.get().getStateDefinition().getPossibleStates()) {
            BlockStateModel model = models.get(state);
            if (model == null) {
                return;
            }
            plain.put(state, model);
        }
        Map<BlockState, Integer> standsBack = new ConcurrentHashMap<>();
        models.replaceAll((state, model) -> state.is(ModBlocks.ENERGY_CABLE.get()) ? new EnergyCablePlugModel(model, plain, sunk, models, standsBack) : model);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> out) {
        BlockState drawn = state;
        List<BlockStateModelPart> sides = List.of();
        for (Direction dir : Direction.values()) {
            var joined = PipeBlock.PROPERTY_BY_DIRECTION.get(dir);
            if (!state.hasProperty(joined) || !state.getValue(joined)) {
                continue;
            }
            BlockState there = level.getBlockState(pos.relative(dir));
            if (!this.standsBack(there, dir.getOpposite())) {
                continue;
            }
            drawn = drawn.setValue(joined, false);
            if (sides.isEmpty()) {
                sides = new ArrayList<>(2);
            }
            sides.add(this.sunk.get(dir));
        }
        if (sides.isEmpty()) {
            super.collectParts(level, pos, state, random, out);
            return;
        }
        this.plain.get(drawn).collectParts(level, pos, drawn, random, out);
        out.addAll(sides);
    }

    /** Whether {@code state}'s {@code face} stands a pixel back from its block where a cable meets it: the add-on's own blocks only. */
    private boolean standsBack(BlockState state, Direction face) {
        if (!NookTech.MODID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace())) {
            return false;
        }
        return (this.standsBack.computeIfAbsent(state, this::readSides) & 1 << face.ordinal()) != 0;
    }

    /** Each side of {@code state}'s model that is drawn a pixel in over its middle and not at the face: a bit for each. */
    private int readSides(BlockState state) {
        BlockStateModel model = this.all.get(state);
        if (model == null) {
            return 0;
        }
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(42L), parts);
        float[] nearest = new float[Direction.values().length];
        java.util.Arrays.fill(nearest, Float.MAX_VALUE);
        for (BlockStateModelPart part : parts) {
            for (Direction culled : Direction.values()) {
                part.getQuads(culled).forEach(quad -> depth(quad, nearest));
            }
            part.getQuads(null).forEach(quad -> depth(quad, nearest));
        }
        int bits = 0;
        for (Direction face : Direction.values()) {
            if (Math.abs(nearest[face.ordinal()] - PIXEL) < 0.01F) {
                bits |= 1 << face.ordinal();
            }
        }
        return bits;
    }

    /** A quad facing out of a side and over its middle: how far in from that side it is, the nearest kept. */
    private static void depth(BakedQuad quad, float[] nearest) {
        Direction face = quad.direction();
        Direction.Axis axis = face.getAxis();
        float lowA = Float.MAX_VALUE, highA = -Float.MAX_VALUE, lowB = Float.MAX_VALUE, highB = -Float.MAX_VALUE;
        float plane = 0;
        for (int i = 0; i < 4; i++) {
            var at = quad.position(i);
            float[] xyz = {at.x(), at.y(), at.z()};
            plane = xyz[axis.ordinal()];
            float a = xyz[(axis.ordinal() + 1) % 3];
            float b = xyz[(axis.ordinal() + 2) % 3];
            lowA = Math.min(lowA, a);
            highA = Math.max(highA, a);
            lowB = Math.min(lowB, b);
            highB = Math.max(highB, b);
        }
        if (lowA > 0.5F || highA < 0.5F || lowB > 0.5F || highB < 0.5F) {
            return; // not over the middle of the side, where the cable meets it
        }
        float in = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0F - plane : plane;
        if (in >= -0.001F) {
            nearest[face.ordinal()] = Math.min(nearest[face.ordinal()], in);
        }
    }
}

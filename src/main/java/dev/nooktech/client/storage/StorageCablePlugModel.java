package dev.nooktech.client.storage;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.math.Quadrant;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.storage.StorageCableBlock;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * The Storage Cable drawn with its plug flush against a chest. A chest's sides stand a pixel back from its block and its
 * lid two, so the plug drawn at the cable's face hung off it on a stalk of run; against a chest the plug is drawn sunk as
 * far as the chest stands back there ({@link StorageCableBlock#plugSink}) - tools/gen_models_storage.py's
 * storage_cable_plug_deep (one pixel) and storage_cable_plug_deeper (two), their collars lengthened to meet the run. The
 * rest of the cable is its block state's own model for that side being a cable, which draws all a plug side does but the
 * plug. Anywhere else, the cable's model is left as it is.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class StorageCablePlugModel extends DelegateBlockStateModel {
    /**
     * The sunk plugs, one pixel and two, each baked turned to every side as the block state turns its plug (gen_models'
     * TURN_NORTH). Made by key(...), as the add-on's other standalone models are, which tools/check_assets.py finds them by.
     */
    private static final List<Sunk> SUNK = List.of(key("storage_cable_plug_deep"), key("storage_cable_plug_deeper"));

    /** A sunk plug's model and its key for each side. */
    private record Sunk(Identifier model, Map<Direction, StandaloneModelKey<BlockStateModelPart>> sides) {}

    private static Sunk key(String name) {
        Map<Direction, StandaloneModelKey<BlockStateModelPart>> sides = new EnumMap<>(Direction.class);
        for (Direction side : Direction.values()) {
            sides.put(side, new StandaloneModelKey<>(() -> NookTech.MODID + ":" + name + "/" + side.getSerializedName()));
        }
        return new Sunk(NookTech.id("block/" + name), sides);
    }

    /** The turn of a plug drawn toward the north to face {@code side}: gen_models' TURN_NORTH. */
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

    /** Every cable state's own model, as baked: a state with its sunk sides set to cable is drawn from it. */
    private final Map<BlockState, BlockStateModel> plain;
    /** The sunk plugs, baked: by how deep, less one, then by side. */
    private final List<Map<Direction, BlockStateModelPart>> sunk;

    private StorageCablePlugModel(BlockStateModel delegate, Map<BlockState, BlockStateModel> plain, List<Map<Direction, BlockStateModelPart>> sunk) {
        super(delegate);
        this.plain = plain;
        this.sunk = sunk;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        for (Sunk plug : SUNK) {
            plug.sides().forEach((side, key) -> event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(plug.model(), turn(side))));
        }
    }

    @SubscribeEvent
    static void wrap(ModelEvent.ModifyBakingResult event) {
        List<Map<Direction, BlockStateModelPart>> sunk = new ArrayList<>();
        for (Sunk plug : SUNK) {
            Map<Direction, BlockStateModelPart> sides = new EnumMap<>(Direction.class);
            for (Map.Entry<Direction, StandaloneModelKey<BlockStateModelPart>> side : plug.sides().entrySet()) {
                BlockStateModelPart part = event.getBakingResult().standaloneModels().get(side.getValue());
                if (part == null) {
                    return; // our models missing: the cable stays as its block state draws it
                }
                sides.put(side.getKey(), part);
            }
            sunk.add(sides);
        }
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        Map<BlockState, BlockStateModel> plain = new HashMap<>();
        for (BlockState state : TecBlocks.STORAGE_CABLE.get().getStateDefinition().getPossibleStates()) {
            BlockStateModel model = models.get(state);
            if (model == null) {
                return;
            }
            plain.put(state, model);
        }
        models.replaceAll((state, model) -> state.is(TecBlocks.STORAGE_CABLE.get()) ? new StorageCablePlugModel(model, plain, sunk) : model);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> out) {
        BlockState drawn = state;
        List<BlockStateModelPart> plugs = List.of();
        if (state.getBlock() instanceof StorageCableBlock) {
            for (Direction side : Direction.values()) {
                if (state.getValue(StorageCableBlock.SIDES.get(side)) != StorageCableBlock.Side.PLUG) {
                    continue;
                }
                int sink = Math.min(StorageCableBlock.plugSink(level, pos, side), this.sunk.size());
                if (sink > 0) {
                    drawn = drawn.setValue(StorageCableBlock.SIDES.get(side), StorageCableBlock.Side.CABLE);
                    if (plugs.isEmpty()) {
                        plugs = new ArrayList<>(2);
                    }
                    plugs.add(this.sunk.get(sink - 1).get(side));
                }
            }
        }
        if (plugs.isEmpty()) {
            super.collectParts(level, pos, state, random, out);
            return;
        }
        this.plain.get(drawn).collectParts(level, pos, drawn, random, out);
        out.addAll(plugs);
    }
}

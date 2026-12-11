package dev.nooktech.client;

import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.bulkhead.PlasmaBulkheadBlock;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * A Plasma Bulkhead's model with the membrane's bright edge (the user's picture, 2026-12-11: the wall's edge drawn in
 * light): its block state's own model, and a bar of light along each edge of its quarters across which the membrane
 * does not run on ({@link PlasmaBulkheadBlock#rims}, read from the blocks beside it as the chunk is meshed) - round a
 * face, along its nodes' middles, down a box's edges. A node's fins take theirs too ({@link BulkheadNodeModel}).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class PlasmaBulkheadModel extends DelegateBlockStateModel {
    private static final String[] EDGES = {"un", "up", "vn", "vp"};
    /** The rim bar models, by {@link PlasmaBulkheadBlock#bit} times {@link PlasmaBulkheadBlock#EDGES} plus the edge. */
    @SuppressWarnings("unchecked")
    private static final StandaloneModelKey<BlockStateModelPart>[] KEYS = new StandaloneModelKey[12 * PlasmaBulkheadBlock.EDGES];
    /** The same, baked; set as the models are. */
    private static BlockStateModelPart[] rims = new BlockStateModelPart[KEYS.length];

    static {
        for (Direction.Axis normal : Direction.Axis.values()) {
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    for (int edge = 0; edge < PlasmaBulkheadBlock.EDGES; edge++) {
                        String name = name(normal, su, sv, edge);
                        KEYS[PlasmaBulkheadBlock.bit(normal, su, sv) * PlasmaBulkheadBlock.EDGES + edge] =
                                new StandaloneModelKey<>(() -> NookTech.MODID + ":bulkhead_rim/" + name);
                    }
                }
            }
        }
    }

    /** A rim model's name, as tools/gen_models.py's bulkhead() writes it. */
    private static String name(Direction.Axis normal, int su, int sv, int edge) {
        return "plasma_bulkhead_rim_" + normal.getName() + "_" + (su == 0 ? "n" : "p") + (sv == 0 ? "n" : "p") + "_" + EDGES[edge];
    }

    private PlasmaBulkheadModel(BlockStateModel delegate) {
        super(delegate);
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        for (Direction.Axis normal : Direction.Axis.values()) {
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    for (int edge = 0; edge < PlasmaBulkheadBlock.EDGES; edge++) {
                        event.register(KEYS[PlasmaBulkheadBlock.bit(normal, su, sv) * PlasmaBulkheadBlock.EDGES + edge],
                                SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/" + name(normal, su, sv, edge))));
                    }
                }
            }
        }
    }

    /** Every Plasma Bulkhead state's model wrapped, the rims baked beside it. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void wrap(ModelEvent.ModifyBakingResult event) {
        BlockStateModelPart[] baked = new BlockStateModelPart[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) {
            baked[i] = event.getBakingResult().standaloneModels().get(KEYS[i]);
        }
        rims = baked;
        event.getBakingResult().blockStateModels().replaceAll((state, model) ->
                state.getBlock() instanceof PlasmaBulkheadBlock ? new PlasmaBulkheadModel(model) : model);
    }

    /** The rims of the quarters {@code held} at {@code pos}, added to {@code out}. */
    static void addRims(BlockAndTintGetter level, BlockPos pos, int held, List<BlockStateModelPart> out) {
        long edges = held == 0 ? 0 : PlasmaBulkheadBlock.rims(level, pos, held);
        BlockStateModelPart[] parts = rims;
        for (int i = 0; edges != 0 && i < parts.length; i++) {
            if ((edges & 1L << i) != 0 && parts[i] != null) {
                out.add(parts[i]);
            }
        }
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> out) {
        super.collectParts(level, pos, state, random, out);
        addRims(level, pos, PlasmaBulkheadBlock.mask(state), out);
    }
}

package dev.nooktech.client;

import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.bulkhead.BulkheadNodeBlock;
import dev.nooktech.bulkhead.PlasmaBulkheadBlock;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * A Bulkhead Node's model with the membrane of the faces it is a corner of: its block state's own model, and each
 * quarter of membrane inside its block those faces hold ({@link BulkheadNodeBlock#fins}, read from the plasma beside it)
 * drawn with the Plasma Bulkhead's own quarter models - so a face runs on through its corners' middles, unbroken, as the
 * chunk is meshed - each in one of the membrane's panel tints, chosen by its place as the plasma's are - with their
 * bright edges ({@link PlasmaBulkheadModel#addRims}).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class BulkheadNodeModel extends DelegateBlockStateModel {
    /** The membrane's panel tints (tools/gen_models.py's PLASMA_TINTS). */
    static final int TINTS = 6;
    /** The Plasma Bulkhead's quarter models, by {@link PlasmaBulkheadBlock#bit} and tint. */
    @SuppressWarnings("unchecked")
    private static final StandaloneModelKey<BlockStateModelPart>[][] KEYS = new StandaloneModelKey[12][TINTS];

    static {
        for (Direction.Axis normal : Direction.Axis.values()) {
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    for (int tint = 0; tint < TINTS; tint++) {
                        String name = name(normal, su, sv, tint);
                        KEYS[PlasmaBulkheadBlock.bit(normal, su, sv)][tint] = new StandaloneModelKey<>(() -> NookTech.MODID + ":bulkhead_fin/" + name);
                    }
                }
            }
        }
    }

    /** A quarter model's name, as tools/gen_models.py's bulkhead() writes it. */
    private static String name(Direction.Axis normal, int su, int sv, int tint) {
        return "plasma_bulkhead_" + normal.getName() + "_" + (su == 0 ? "n" : "p") + (sv == 0 ? "n" : "p") + "_" + tint;
    }

    private final BlockStateModelPart[][] fins;

    private BulkheadNodeModel(BlockStateModel delegate, BlockStateModelPart[][] fins) {
        super(delegate);
        this.fins = fins;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        for (Direction.Axis normal : Direction.Axis.values()) {
            for (int su = 0; su < 2; su++) {
                for (int sv = 0; sv < 2; sv++) {
                    for (int tint = 0; tint < TINTS; tint++) {
                        event.register(KEYS[PlasmaBulkheadBlock.bit(normal, su, sv)][tint],
                                SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("block/" + name(normal, su, sv, tint))));
                    }
                }
            }
        }
    }

    /** Every node state's model wrapped, the quarters baked beside it. */
    @SubscribeEvent
    static void wrap(ModelEvent.ModifyBakingResult event) {
        BlockStateModelPart[][] fins = new BlockStateModelPart[KEYS.length][TINTS];
        for (int i = 0; i < KEYS.length; i++) {
            for (int tint = 0; tint < TINTS; tint++) {
                fins[i][tint] = event.getBakingResult().standaloneModels().get(KEYS[i][tint]);
            }
        }
        event.getBakingResult().blockStateModels().replaceAll((state, model) ->
                state.getBlock() instanceof BulkheadNodeBlock ? new BulkheadNodeModel(model, fins) : model);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> out) {
        super.collectParts(level, pos, state, random, out);
        int fins = BulkheadNodeBlock.fins(level, pos);
        long seed = net.minecraft.util.Mth.getSeed(pos);
        for (int i = 0; fins != 0 && i < this.fins.length; i++) {
            BlockStateModelPart fin = this.fins[i][(int) Math.floorMod(seed + i * 7L, TINTS)];
            if ((fins & 1 << i) != 0 && fin != null) {
                out.add(fin);
            }
        }
        PlasmaBulkheadModel.addRims(level, pos, fins, out);
    }
}

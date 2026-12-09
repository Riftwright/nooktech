package dev.nooktech.gametest;

import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Liquids of "another mod", for the test runs only (build.gradle's gameTestServer sets nooktech.probeLiquids; the
 * gametest package is left out of the jar): what another mod's liquid with a bucket and no cauldron of its own is to the
 * add-on's Liquid Cauldron (cauldron.LiquidCauldrons). Both are in a namespace of their own, neither vanilla's,
 * Nookworks' nor the add-on's, and neither has a cauldron NeoForge knows of:
 * <ul>
 * <li>{@link #PLAIN}: nothing more - its bucket fills a Liquid Cauldron. Finding it made 1.0.0 stop at load with such a
 * mod installed (a stack of its bucket made before items had their components; the drink add-on's session, 2026-12-08).</li>
 * <li>{@link #HANDLED}: its bucket given a use on an empty cauldron by hand, as a mod may do for its own liquid - the add-on
 * leaves it to that.</li>
 * <li>{@link #EXPERIENCE}: a liquid experience of #c:experience that is not Nookworks' own, with no bucket - what the
 * enchanting machines keep (gametest.SelfCheckMachineTests). Up to 26.3 Nookworks' own flowing form was one; since 26.4
 * a liquid is one fluid, so this one stands in, put in the tag by data/c/tags/fluid/experience.json (tools/gen_data.py;
 * left out of the jar).</li>
 * </ul>
 */
public final class ProbeLiquids {
    public static final String NAMESPACE = "nooktech_probe";

    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, NAMESPACE);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NAMESPACE);

    public static final Supplier<FlowingFluid> PLAIN = FLUIDS.register("plain",
            () -> new BaseFlowingFluid(properties("plain", ProbeLiquids.PLAIN_BUCKET), null));
    public static final DeferredItem<BucketItem> PLAIN_BUCKET = ITEMS.registerItem("plain_bucket", p -> new BucketItem(PLAIN.get(), p),
            p -> p.craftRemainder(Items.BUCKET).stacksTo(1));

    public static final Supplier<FlowingFluid> HANDLED = FLUIDS.register("handled",
            () -> new BaseFlowingFluid(properties("handled", ProbeLiquids.HANDLED_BUCKET), null));
    public static final DeferredItem<BucketItem> HANDLED_BUCKET = ITEMS.registerItem("handled_bucket", p -> new BucketItem(HANDLED.get(), p),
            p -> p.craftRemainder(Items.BUCKET).stacksTo(1));

    public static final Supplier<FlowingFluid> EXPERIENCE = FLUIDS.register("experience",
            () -> new BaseFlowingFluid(Fluid.Properties.of().descriptionId("block.nooktech_probe.experience"), null));

    private ProbeLiquids() {}

    private static Fluid.Properties properties(String name, DeferredItem<BucketItem> bucket) {
        return Fluid.Properties.of().bucketItem(bucket.key()).descriptionId("block.nooktech_probe." + name);
    }

    /** Whether this run has them (the test server's runs). */
    public static boolean on() {
        return Boolean.getBoolean("nooktech.probeLiquids");
    }

    static void register(IEventBus modEventBus) {
        if (!on()) {
            return;
        }
        FLUIDS.register(modEventBus);
        ITEMS.register(modEventBus);
        // the handled bucket's own use on an empty cauldron - a full water cauldron, to tell it by - set before the
        // add-on looks for buckets with none
        modEventBus.addListener(EventPriority.HIGH, (RegisterCauldronInteractionEvent.Interaction event) ->
                event.register(Identifier.withDefaultNamespace("empty"), HANDLED_BUCKET.get(), (state, level, pos, player, hand, held) -> {
                    if (!level.isClientSide()) {
                        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
                    }
                    return InteractionResult.SUCCESS;
                }));
    }
}

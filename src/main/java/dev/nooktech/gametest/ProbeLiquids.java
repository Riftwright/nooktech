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
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Two liquids of "another mod", for the test runs only (build.gradle's gameTestServer sets nooktech.probeLiquids; the
 * gametest package is left out of the jar): what another mod's liquid with a bucket and no cauldron of its own is to the
 * add-on's Liquid Cauldron (cauldron.LiquidCauldrons). Both are in a namespace of their own, neither vanilla's,
 * Nookworks' nor the add-on's, and neither has a cauldron NeoForge knows of:
 * <ul>
 * <li>{@link #PLAIN}: nothing more - its bucket fills a Liquid Cauldron. Finding it made 1.0.0 stop at load with such a
 * mod installed (a stack of its bucket made before items had their components; the drink add-on's session, 2026-12-08).</li>
 * <li>{@link #HANDLED}: its bucket given a use on an empty cauldron by hand, as a mod may do for its own liquid - the add-on
 * leaves it to that.</li>
 * </ul>
 */
public final class ProbeLiquids {
    public static final String NAMESPACE = "nooktech_probe";

    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, NAMESPACE);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, NAMESPACE);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NAMESPACE);

    private static final Supplier<FluidType> PLAIN_TYPE = TYPES.register("plain",
            () -> new FluidType(FluidType.Properties.create().descriptionId("block.nooktech_probe.plain")));
    public static final Supplier<FlowingFluid> PLAIN = FLUIDS.register("plain", () -> new BaseFlowingFluid.Source(plain()));
    private static final Supplier<FlowingFluid> FLOWING_PLAIN = FLUIDS.register("flowing_plain", () -> new BaseFlowingFluid.Flowing(plain()));
    public static final DeferredItem<BucketItem> PLAIN_BUCKET = ITEMS.registerItem("plain_bucket", p -> new BucketItem(PLAIN.get(), p),
            p -> p.craftRemainder(Items.BUCKET).stacksTo(1));

    private static final Supplier<FluidType> HANDLED_TYPE = TYPES.register("handled",
            () -> new FluidType(FluidType.Properties.create().descriptionId("block.nooktech_probe.handled")));
    public static final Supplier<FlowingFluid> HANDLED = FLUIDS.register("handled", () -> new BaseFlowingFluid.Source(handled()));
    private static final Supplier<FlowingFluid> FLOWING_HANDLED = FLUIDS.register("flowing_handled", () -> new BaseFlowingFluid.Flowing(handled()));
    public static final DeferredItem<BucketItem> HANDLED_BUCKET = ITEMS.registerItem("handled_bucket", p -> new BucketItem(HANDLED.get(), p),
            p -> p.craftRemainder(Items.BUCKET).stacksTo(1));

    private ProbeLiquids() {}

    private static BaseFlowingFluid.Properties plain() {
        return new BaseFlowingFluid.Properties(PLAIN_TYPE, PLAIN, FLOWING_PLAIN).bucket(PLAIN_BUCKET);
    }

    private static BaseFlowingFluid.Properties handled() {
        return new BaseFlowingFluid.Properties(HANDLED_TYPE, HANDLED, FLOWING_HANDLED).bucket(HANDLED_BUCKET);
    }

    /** Whether this run has them (the test server's runs). */
    public static boolean on() {
        return Boolean.getBoolean("nooktech.probeLiquids");
    }

    static void register(IEventBus modEventBus) {
        if (!on()) {
            return;
        }
        TYPES.register(modEventBus);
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

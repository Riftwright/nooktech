package dev.nooktech.registry;

import java.util.List;
import java.util.function.Supplier;

import dev.nooktech.NookTech;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.fluid.KeptFluid;
import dev.nookworks.fluid.LiquidDispensing;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The add-on's liquids, as Nookworks has its oils (its OilFluids and ModOil): each one fluid that keeps its sources as
 * Nookworks' do (its KeptFluid) - since 26.4 a liquid's flowing states are the fluid's own (vanilla's {@code level} and
 * {@code source}), and what NeoForge kept on a fluid type up to 26.3 (name, sounds, the push of its current, how a body
 * moves in it) is the fluid's too - the placed liquid, a bucket and a bottle (a quarter of a bucket, {@link #BOTTLE} mB,
 * registered in Nookworks' bottle table: {@link Setup}), held in Nookworks' Copper Tank (mixin.CopperTankMixin) and set
 * in a cauldron of their own (dev.nooktech.cauldron). Each is swum in and floats a mob up (vanilla's tags
 * {@code #minecraft:swimmable} and {@code #minecraft:entity_floatable}, tools/gen_data.py), as NeoForge's canSwim had it.
 * <ul>
 * <li><b>Coal tar</b>: what the Coke Oven drives out of coal, thick and black; distilled in the Tar Still into pitch and
 * creosote oil.</li>
 * <li><b>Creosote oil</b>: the tar's middle cut, a dark olive-brown oil; baked in Nookworks' Sealed Retort, sealed from the air,
 * it leaves carbon black - the black dye's pigment (the thermal black process).</li>
 * <li><b>Benzene</b>: the tar's lightest cut, off the top of the still's tower - crude benzol, nearly colourless with a
 * faint pale straw tint, clear and thin. Nothing is made of it yet (a prototype: the user, 2026-11-07, 「ベンゼンは試作してみて」).</li>
 * </ul>
 */
public final class TecFluids {
    /** A bottle's worth, a quarter of a bucket, as every bottle of Nookworks' (its Bottles table). */
    public static final int BOTTLE = Bottles.AMOUNT;

    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, NookTech.MODID);

    static {
        // each liquid's flowing half up to 26.3, folded into the liquid since: a chunk saved while one of ours was
        // spreading names it among its pending fluid ticks, and one id the game does not know there drops every fluid
        // tick of that chunk, water's too (as Nookworks aliases its own, its RenamedIds)
        for (String name : List.of("coal_tar", "creosote_oil", "benzene")) {
            FLUIDS.addAlias(NookTech.id("flowing_" + name), NookTech.id(name));
        }
    }

    // coal tar: about 1.2 times as heavy as water and far thicker, slow to spread (two blocks out, losing two levels a
    // block, a step every 30 ticks); a body wades through it nearly as through lava (a drag of 0.55, KeptFluid.move)
    public static final Supplier<FlowingFluid> COAL_TAR = FLUIDS.register("coal_tar",
            () -> new KeptFluid(properties("coal_tar", TecFluids.COAL_TAR_BUCKET, 0.55F), TecFluids.COAL_TAR_BLOCK, 2, 2, 30, 0.002, false));

    // creosote oil: a little heavier than water, an oil's thickness (Nookworks' Vegetable Oil wades at 0.7 too)
    public static final Supplier<FlowingFluid> CREOSOTE_OIL = FLUIDS.register("creosote_oil",
            () -> new KeptFluid(properties("creosote_oil", TecFluids.CREOSOTE_OIL_BUCKET, 0.7F), TecFluids.CREOSOTE_OIL_BLOCK, 4, 1, 10, 0.004,
                    false));

    // benzene: lighter than water and thinner (0.876 g/cm3, about 0.65 mPa s), quick to spread - it runs as far and as
    // quickly as water; a body moves in it as in water
    public static final Supplier<FlowingFluid> BENZENE = FLUIDS.register("benzene",
            () -> new KeptFluid(properties("benzene", TecFluids.BENZENE_BUCKET, 0.8F), TecFluids.BENZENE_BLOCK, 4, 1, 5, 0.01, false));

    public static final DeferredBlock<LiquidBlock> COAL_TAR_BLOCK = TecBlocks.BLOCKS.registerBlock("coal_tar",
            p -> new LiquidBlock(COAL_TAR.get(), p), TecFluids::liquid);
    public static final DeferredBlock<LiquidBlock> CREOSOTE_OIL_BLOCK = TecBlocks.BLOCKS.registerBlock("creosote_oil",
            p -> new LiquidBlock(CREOSOTE_OIL.get(), p), TecFluids::liquid);
    public static final DeferredBlock<LiquidBlock> BENZENE_BLOCK = TecBlocks.BLOCKS.registerBlock("benzene",
            p -> new LiquidBlock(BENZENE.get(), p), TecFluids::liquid);
    public static final DeferredItem<BucketItem> COAL_TAR_BUCKET = TecItems.ITEMS.registerItem("coal_tar_bucket",
            p -> new BucketItem(COAL_TAR.get(), p), p -> p.craftRemainder(Items.BUCKET).stacksTo(1));
    public static final DeferredItem<BucketItem> CREOSOTE_OIL_BUCKET = TecItems.ITEMS.registerItem("creosote_oil_bucket",
            p -> new BucketItem(CREOSOTE_OIL.get(), p), p -> p.craftRemainder(Items.BUCKET).stacksTo(1));
    public static final DeferredItem<BucketItem> BENZENE_BUCKET = TecItems.ITEMS.registerItem("benzene_bucket",
            p -> new BucketItem(BENZENE.get(), p), p -> p.craftRemainder(Items.BUCKET).stacksTo(1));
    public static final DeferredItem<Item> COAL_TAR_BOTTLE = TecItems.ITEMS.registerSimpleItem("coal_tar_bottle",
            p -> p.craftRemainder(Items.GLASS_BOTTLE).stacksTo(16));
    public static final DeferredItem<Item> CREOSOTE_OIL_BOTTLE = TecItems.ITEMS.registerSimpleItem("creosote_oil_bottle",
            p -> p.craftRemainder(Items.GLASS_BOTTLE).stacksTo(16));
    public static final DeferredItem<Item> BENZENE_BOTTLE = TecItems.ITEMS.registerSimpleItem("benzene_bottle",
            p -> p.craftRemainder(Items.GLASS_BOTTLE).stacksTo(16));

    /**
     * What the add-on's liquids share, as Nookworks' (its KeptFluid.properties): its bucket filled and emptied with
     * water's sounds, drowned in, pushing bodies, carrying no boat, {@code drag} what is left of a body's speed each tick
     * in it - named as their block here, {@code block.nooktech.<name>}.
     */
    private static Fluid.Properties properties(String name, DeferredItem<BucketItem> bucket, float drag) {
        return KeptFluid.properties(name, bucket, drag).descriptionId("block.nooktech." + name);
    }

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties liquid(net.minecraft.world.level.block.state.BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.COLOR_BLACK).replaceable().noCollision().strength(100.0F).pushReaction(PushReaction.POPPED).noLootTable()
                .liquid().noSound();
    }

    /** Loads this class, so its blocks and items are registered with the rest. */
    public static void init() {}

    /** Each liquid of the add-on with its bucket and its bottle. */
    private record Liquid(Supplier<FlowingFluid> fluid, DeferredItem<BucketItem> bucket, DeferredItem<Item> bottle) {}

    private static List<Liquid> liquids() {
        return List.of(new Liquid(COAL_TAR, COAL_TAR_BUCKET, COAL_TAR_BOTTLE), new Liquid(CREOSOTE_OIL, CREOSOTE_OIL_BUCKET, CREOSOTE_OIL_BOTTLE),
                new Liquid(BENZENE, BENZENE_BUCKET, BENZENE_BOTTLE));
    }

    /** The add-on's buckets: coal tar, creosote oil, benzene. */
    public static List<Item> buckets() {
        return liquids().stream().map(liquid -> (Item) liquid.bucket().get()).toList();
    }

    /**
     * The add-on's liquids in Nookworks' own tables (NEEDS_FROM_NOOKWORKS section 20), at setup on the main thread as it
     * asks: each bottle in its bottle table (dev.nookworks.fluid.Bottles, 250 mB a bottle) - the one table every Copper
     * Tank, machine gauge and dispenser of either mod reads which bottle holds which liquid from - and each bucket given
     * its dispenser behaviour (LiquidDispensing.bucket): poured out as a water bucket in the open, into a tank, machine or
     * any fluid handler in front, and an empty bucket filled from one and kept (the user, 2026-11-08: 「ディスペンサーに
     * 液体入りバケツ入れたら、レッドストーンで水みたいに出したり戻したりできたら楽しい」). A registered bottle is given
     * Nookworks' dispenser behaviour with it.
     */
    @EventBusSubscriber(modid = NookTech.MODID)
    static final class Setup {
        @SubscribeEvent
        static void setup(FMLCommonSetupEvent event) {
            event.enqueueWork(() -> {
                for (Liquid liquid : liquids()) {
                    Bottles.register(liquid.fluid().get(), liquid.bottle().get());
                    LiquidDispensing.bucket(liquid.bucket().get());
                }
            });
        }

        private Setup() {}
    }

    private TecFluids() {}
}

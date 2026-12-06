package dev.nooktech.registry;

import java.util.List;
import java.util.function.Supplier;

import dev.nooktech.NookTech;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.fluid.KeptFluid;
import dev.nookworks.fluid.LiquidDispensing;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The add-on's liquids, as Nookworks has its oils (its OilFluids and ModOil): each a fluid type, a source and a flowing
 * fluid that keep their sources as Nookworks' do (its KeptFluid), the placed liquid, a bucket and a bottle (a quarter of a
 * bucket, {@link #BOTTLE} mB, registered in Nookworks' bottle table: {@link Setup}), held in Nookworks' Copper Tank
 * (mixin.CopperTankMixin) and set in a cauldron of their own (dev.nooktech.cauldron).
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

    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, NookTech.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, NookTech.MODID);

    // coal tar: about 1.2 times as heavy as water and far thicker, slow to spread; a body wades through it nearly as
    // through lava (WadeFluidType)
    public static final Supplier<FluidType> COAL_TAR_TYPE = FLUID_TYPES.register("coal_tar", () -> new WadeFluidType(FluidType.Properties.create()
            .descriptionId("block.nooktech.coal_tar").density(1_200).viscosity(6_000).temperature(293)
            .canSwim(true).canDrown(true).canPushEntity(true).supportsBoating(false).motionScale(0.002)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY), 0.55F));
    public static final Supplier<FlowingFluid> COAL_TAR = FLUIDS.register("coal_tar", () -> new KeptFluid.Source(coalTar()));
    public static final Supplier<FlowingFluid> FLOWING_COAL_TAR = FLUIDS.register("flowing_coal_tar", () -> new KeptFluid.Flowing(coalTar(), false));

    // creosote oil: a little heavier than water, an oil's thickness (Nookworks' Vegetable Oil wades at 0.7 too)
    public static final Supplier<FluidType> CREOSOTE_OIL_TYPE = FLUID_TYPES.register("creosote_oil", () -> new WadeFluidType(FluidType.Properties.create()
            .descriptionId("block.nooktech.creosote_oil").density(1_080).viscosity(1_800).temperature(293)
            .canSwim(true).canDrown(true).canPushEntity(true).supportsBoating(false).motionScale(0.004)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY), 0.7F));
    public static final Supplier<FlowingFluid> CREOSOTE_OIL = FLUIDS.register("creosote_oil", () -> new KeptFluid.Source(creosote()));
    public static final Supplier<FlowingFluid> FLOWING_CREOSOTE_OIL = FLUIDS.register("flowing_creosote_oil",
            () -> new KeptFluid.Flowing(creosote(), false));

    // benzene: lighter than water and thinner (0.876 g/cm3, about 0.65 mPa s), quick to spread; a body moves in it as in
    // water
    public static final Supplier<FluidType> BENZENE_TYPE = FLUID_TYPES.register("benzene", () -> new WadeFluidType(FluidType.Properties.create()
            .descriptionId("block.nooktech.benzene").density(876).viscosity(650).temperature(293)
            .canSwim(true).canDrown(true).canPushEntity(true).supportsBoating(false).motionScale(0.01)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY), 0.8F));
    public static final Supplier<FlowingFluid> BENZENE = FLUIDS.register("benzene", () -> new KeptFluid.Source(benzene()));
    public static final Supplier<FlowingFluid> FLOWING_BENZENE = FLUIDS.register("flowing_benzene", () -> new KeptFluid.Flowing(benzene(), false));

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

    private static BaseFlowingFluid.Properties coalTar() {
        return new BaseFlowingFluid.Properties(COAL_TAR_TYPE, COAL_TAR, FLOWING_COAL_TAR).bucket(COAL_TAR_BUCKET).block(COAL_TAR_BLOCK)
                .slopeFindDistance(2).levelDecreasePerBlock(2).tickRate(30);
    }

    private static BaseFlowingFluid.Properties creosote() {
        return new BaseFlowingFluid.Properties(CREOSOTE_OIL_TYPE, CREOSOTE_OIL, FLOWING_CREOSOTE_OIL).bucket(CREOSOTE_OIL_BUCKET)
                .block(CREOSOTE_OIL_BLOCK).slopeFindDistance(4).levelDecreasePerBlock(1).tickRate(10);
    }

    // thin as water: it runs as far and as quickly
    private static BaseFlowingFluid.Properties benzene() {
        return new BaseFlowingFluid.Properties(BENZENE_TYPE, BENZENE, FLOWING_BENZENE).bucket(BENZENE_BUCKET).block(BENZENE_BLOCK)
                .slopeFindDistance(4).levelDecreasePerBlock(1).tickRate(5);
    }

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties liquid(net.minecraft.world.level.block.state.BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.COLOR_BLACK).replaceable().noCollision().strength(100.0F).pushReaction(PushReaction.POPPED).noLootTable()
                .liquid().sound(SoundType.EMPTY);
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

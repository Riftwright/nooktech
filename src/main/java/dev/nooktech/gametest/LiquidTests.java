package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.cauldron.LiquidCauldronBlockEntity;
import dev.nooktech.cauldron.LiquidCauldrons;
import dev.nooktech.centrifuge.CentrifugeBlockEntity;
import dev.nooktech.dye.DyeWorksBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.fluid.CopperTankBlock;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.LiquidDispensing;
import dev.nookworks.oil.OilFluids;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The add-on's liquids on Nookworks' next version's tables (NEEDS_FROM_NOOKWORKS section 20) and their cauldrons (the
 * user, 2026-11-10): the bottles in Nookworks' one bottle table, which a Copper Tank reads too; a Dispenser pouring a
 * bucket and a bottle of benzene into a Copper Tank and drawing them back by Nookworks' dispenser behaviour; the coal tar,
 * creosote oil and benzene cauldrons (dev.nooktech.cauldron.TecCauldrons) filled and emptied by hand, by a Dispenser and
 * by a pipe, refusing every bottle; a Liquid Cauldron of one of the three from an earlier build becoming that liquid's
 * cauldron, as it loads or is used, nothing lost; the Liquid Cauldron kept for other mods' liquids (Nookworks' mercury
 * standing in for one: a fluid with no cauldron registered for it), refusing what has a cauldron of its own; and no
 * machine of the add-on's drawing a liquid out by a click with an empty bucket or bottle (the rule of 2026-11-08).
 */
final class LiquidTests {
    static void register() {
        test("liquids_the_add_on_bottles_are_in_nookworks_bottle_table", LiquidTests::bottleTable);
        test("liquids_coal_tar_and_creosote_pour_thick_from_a_kitchen_tap", LiquidTests::thick);
        test("liquids_a_dispenser_pours_benzene_into_a_copper_tank_and_draws_it_back", 200, LiquidTests::dispenserTank);
        test("liquid_cauldrons_of_the_add_on_filled_and_emptied_with_each_bucket", LiquidTests::byHand);
        test("liquid_cauldrons_of_the_add_on_a_pipe_fills_each", 200, LiquidTests::pipeFills);
        test("liquid_cauldrons_of_the_add_on_a_pipe_draws_each_back", 200, LiquidTests::pipeDraws);
        test("liquid_cauldrons_of_the_add_on_a_pipe_pulling_from_a_tank_fills_each", 200, LiquidTests::pulledFills);
        test("liquid_cauldrons_fill_beside_the_tar_still_and_the_centrifuge", 100, LiquidTests::machinesFill);
        test("liquid_cauldrons_of_the_add_on_a_dispenser_fills_one_and_draws_it_back", 200, LiquidTests::dispenser);
        test("liquid_cauldron_of_an_add_on_liquid_becomes_its_own_cauldron", 60, LiquidTests::becomesOwn);
        test("liquid_cauldron_takes_no_liquid_with_a_cauldron_of_its_own", LiquidTests::notTheOthers);
        test("liquid_cauldron_keeps_another_mods_liquid_through_a_save", 40, LiquidTests::saved);
        test("liquid_cauldron_a_pipe_draws_another_mods_liquid_a_bucket_at_a_time", LiquidTests::piped);
        test("liquids_no_machine_draws_a_liquid_by_a_click", LiquidTests::noDrawingByClick);
        if (ProbeLiquids.on()) {
            test("liquid_cauldron_takes_another_mods_bucket_found_at_load", 200, LiquidTests::anotherModsBucket);
        }
    }

    private static List<Item> buckets() {
        return List.of(TecFluids.COAL_TAR_BUCKET.get(), TecFluids.CREOSOTE_OIL_BUCKET.get(), TecFluids.BENZENE_BUCKET.get());
    }

    private static List<Item> bottles() {
        return List.of(TecFluids.COAL_TAR_BOTTLE.get(), TecFluids.CREOSOTE_OIL_BOTTLE.get(), TecFluids.BENZENE_BOTTLE.get());
    }

    private static List<Fluid> liquids() {
        return List.of(TecFluids.COAL_TAR.get(), TecFluids.CREOSOTE_OIL.get(), TecFluids.BENZENE.get());
    }

    /** Each liquid's own cauldron, as {@link #liquids} lists them. */
    private static List<Block> cauldrons() {
        return List.of(TecBlocks.COAL_TAR_CAULDRON.get(), TecBlocks.CREOSOTE_OIL_CAULDRON.get(), TecBlocks.BENZENE_CAULDRON.get());
    }

    /**
     * The stand-in for another mod's liquid with no cauldron of its own: Nookworks' mercury, a fluid NeoForge knows no
     * cauldron of (its Mercury Cauldron is filled by its bucket alone, no fluid content) - in play the Liquid Cauldron holds
     * such a liquid by its bucket; here it is set in one as the bucket's pouring would.
     */
    private static Fluid standIn() {
        return dev.nookworks.mercury.MercuryFluids.SOURCE.get();
    }

    /** {@code stack} used by {@code player} on the block at {@code pos}, from above: what the click answered. */
    private static InteractionResult use(GameTestHelper helper, Player player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(pos);
        return helper.getBlockState(pos).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    /**
     * Each bottle of the add-on's is one of Nookworks' bottle table (dev.nookworks.fluid.Bottles, registered by
     * TecFluids.Setup), both ways; the Copper Tank's bottleOf and filledBottle read the same table (no hook of the add-on's
     * left on it); and each bottle and bucket has Nookworks' dispenser behaviour (its list given by the table and by
     * LiquidDispensing.bucket).
     */
    /**
     * Coal tar and creosote oil are in Nookworks' #nookworks:thick, poured from its Kitchen Tap at the lower pitch of its
     * thick liquids (lava, mercury), as 26.3's viscosity over 1500 had them; benzene is not (the 26.4 review, 2026-12-09:
     * 26.4 has no viscosity, Nookworks reads the tag).
     */
    static void thick(GameTestHelper helper) {
        net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> thick = net.minecraft.tags.TagKey.create(
                net.minecraft.core.registries.Registries.FLUID, net.minecraft.resources.Identifier.fromNamespaceAndPath("nookworks", "thick"));
        check(helper, TecFluids.COAL_TAR.get().defaultFluidState().is(thick) && TecFluids.CREOSOTE_OIL.get().defaultFluidState().is(thick),
                "coal tar and creosote oil pour thick");
        check(helper, !TecFluids.BENZENE.get().defaultFluidState().is(thick), "benzene pours as water does");
        helper.succeed();
    }

    static void bottleTable(GameTestHelper helper) {
        for (int i = 0; i < 3; i++) {
            Item bottle = bottles().get(i);
            Fluid fluid = liquids().get(i);
            check(helper, Bottles.fluidOf(new ItemStack(bottle)) == fluid, bottle + " pours " + Bottles.fluidOf(new ItemStack(bottle)));
            check(helper, Bottles.filled(fluid).is(bottle), "a glass bottle drawn of " + fluid + " is " + Bottles.filled(fluid));
            check(helper, CopperTankBlock.bottleOf(new ItemStack(bottle)) == fluid && CopperTankBlock.filledBottle(fluid).is(bottle),
                    "the Copper Tank reads the same table for " + bottle);
            check(helper, dispensedBy(bottle, LiquidDispensing.LIQUID_BOTTLE), bottle + " has Nookworks' dispenser behaviour");
            check(helper, dispensedBy(buckets().get(i), LiquidDispensing.LIQUID_BUCKET), buckets().get(i) + " has Nookworks' dispenser behaviour");
        }
        check(helper, TecFluids.BOTTLE == Bottles.AMOUNT, "a bottle of ours holds what Nookworks' do: " + TecFluids.BOTTLE);
        helper.succeed();
    }

    /** Whether {@code item}'s dispenser behaviour is the list {@code list} (since 26.4 data, set on items as a world loads). */
    private static boolean dispensedBy(Item item, ResourceKey<List<DispenseBehavior>> list) {
        Holder<List<DispenseBehavior>> behaviour = item.components().get(DataComponents.DISPENSE_BEHAVIOR);
        return behaviour != null && behaviour.is(list);
    }

    /** Powers the dispenser under {@code above} (a redstone block over it), or takes the power away. */
    private static void power(GameTestHelper helper, BlockPos above, boolean on) {
        helper.setBlock(above, on ? Blocks.REDSTONE_BLOCK : Blocks.AIR);
    }

    /**
     * A Dispenser facing a Copper Tank (Nookworks' LiquidDispensing, given the add-on's buckets): a Bucket of Benzene
     * pours in at a pulse, the empty bucket kept; at the next the empty bucket draws it back. Then a Bottle of Benzene the
     * same way, a quarter of a bucket.
     */
    static void dispenserTank(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 3);
        helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        helper.setBlock(at.east(), ModBlocks.COPPER_TANK.get());
        DispenserBlockEntity dispenser = helper.getBlockEntity(at, DispenserBlockEntity.class);
        CopperTankBlockEntity tank = helper.getBlockEntity(at.east(), CopperTankBlockEntity.class);
        dispenser.setItem(0, new ItemStack(TecFluids.BENZENE_BUCKET.get()));
        helper.startSequence()
                .thenExecute(() -> power(helper, at.above(), true))
                .thenWaitUntil(() -> check(helper, tank.amount() == 1_000 && tank.resource().getFluid() == TecFluids.BENZENE.get()
                        && dispenser.getItem(0).is(Items.BUCKET), "a bucket of benzene poured in: " + tank.amount() + ", " + dispenser.getItem(0)))
                .thenExecute(() -> power(helper, at.above(), false))
                .thenIdle(4)
                .thenExecute(() -> power(helper, at.above(), true))
                .thenWaitUntil(() -> check(helper, tank.amount() == 0 && dispenser.getItem(0).is(TecFluids.BENZENE_BUCKET.get()),
                        "drawn back into the bucket: " + tank.amount() + ", " + dispenser.getItem(0)))
                .thenExecute(() -> {
                    power(helper, at.above(), false);
                    dispenser.setItem(0, new ItemStack(TecFluids.BENZENE_BOTTLE.get()));
                })
                .thenIdle(4)
                .thenExecute(() -> power(helper, at.above(), true))
                .thenWaitUntil(() -> check(helper, tank.amount() == TecFluids.BOTTLE && dispenser.getItem(0).is(Items.GLASS_BOTTLE),
                        "a bottle of benzene poured in: " + tank.amount() + ", " + dispenser.getItem(0)))
                .thenExecute(() -> power(helper, at.above(), false))
                .thenIdle(4)
                .thenExecute(() -> power(helper, at.above(), true))
                .thenWaitUntil(() -> check(helper, tank.amount() == 0 && dispenser.getItem(0).is(TecFluids.BENZENE_BOTTLE.get()),
                        "drawn back into the bottle: " + tank.amount() + ", " + dispenser.getItem(0)))
                .thenSucceed();
    }

    /**
     * Each of the add-on's buckets over an empty cauldron makes a full cauldron of its own liquid (no block entity: the
     * block is the liquid), the empty bucket handed back, a comparator reading 3, one of the cauldrons; a glass bottle takes
     * nothing out of it; an empty bucket takes it back whole, leaving an empty cauldron; a bottle of the liquid pours nothing
     * into an empty cauldron; broken, it gives back a cauldron.
     */
    static void byHand(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 3; i++) {
            BlockPos pos = new BlockPos(1 + 2 * i, 1, 1);
            Item bucket = buckets().get(i);
            Block own = cauldrons().get(i);
            helper.setBlock(pos, Blocks.CAULDRON);
            use(helper, player, pos, new ItemStack(bucket));
            BlockState state = helper.getBlockState(pos);
            check(helper, state.is(own) && state.getValue(LayeredCauldronBlock.LEVEL) == 3, bucket + " makes a full cauldron of its own: " + state);
            check(helper, state.is(net.minecraft.tags.BlockTags.CAULDRONS) && helper.getLevel().getBlockEntity(helper.absolutePos(pos)) == null,
                    "one of the cauldrons, the liquid its block's");
            check(helper, player.getMainHandItem().is(Items.BUCKET), "the empty bucket handed back: " + player.getMainHandItem());
            int signal = state.getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
            check(helper, signal == 3, "a comparator reads a full one as 3: " + signal);
            InteractionResult bottled = use(helper, player, pos, new ItemStack(Items.GLASS_BOTTLE));
            check(helper, player.getMainHandItem().is(Items.GLASS_BOTTLE) && helper.getBlockState(pos).is(own)
                    && helper.getBlockState(pos).getValue(LayeredCauldronBlock.LEVEL) == 3, "a glass bottle takes nothing out: " + bottled);
            check(helper, Block.getDrops(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), null, null, ItemStack.EMPTY).stream().anyMatch(s -> s.is(Items.CAULDRON)),
                    "broken, it gives back a cauldron");
            use(helper, player, pos, new ItemStack(Items.BUCKET));
            check(helper, player.getMainHandItem().is(bucket) && helper.getBlockState(pos).is(Blocks.CAULDRON),
                    "an empty bucket takes it back: " + player.getMainHandItem() + ", " + helper.getBlockState(pos));
            use(helper, player, pos, new ItemStack(bottles().get(i)));
            check(helper, player.getMainHandItem().is(bottles().get(i)) && helper.getBlockState(pos).is(Blocks.CAULDRON),
                    "a bottle of it pours nothing into a cauldron: " + helper.getBlockState(pos));
        }
        helper.succeed();
    }

    /** A Copper Tank holding {@code fluid}, a bucket of it, at {@code pos}. */
    private static void tankOf(GameTestHelper helper, BlockPos pos, Fluid fluid, int amount) {
        helper.setBlock(pos, ModBlocks.COPPER_TANK.get());
        if (amount > 0) {
            ResourceHandler<FluidResource> tank = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), null);
            check(helper, tank != null && Move.insert(tank, FluidResource.of(fluid), amount) == amount, "a tank of " + fluid);
        }
    }

    /** A Copper Pipe at {@code pos} set to pull at what stands at its {@code side}. */
    private static void pulling(GameTestHelper helper, BlockPos pos, Direction side) {
        helper.setBlock(pos, ModBlocks.COPPER_PIPE.get());
        dev.nookworks.fluid.FluidPipeBlockEntity line = helper.getBlockEntity(pos, dev.nookworks.fluid.FluidPipeBlockEntity.class);
        for (int i = 0; i < 3 && !line.pullsFrom(side); i++) {
            line.cycle(helper.getLevel(), side);
        }
        check(helper, line.pullsFrom(side), "the pipe pulls at its " + side);
    }

    /**
     * For each of the three: a Copper Tank holding a bucket of it over a Copper Pipe, pouring into it as a tank pours
     * down, and an empty cauldron at the pipe's side - the pipe fills the cauldron, a full cauldron of that liquid's own
     * (NeoForge's cauldron of it, registered as Nookworks' are), the tank left empty.
     */
    static void pipeFills(GameTestHelper helper) {
        for (int i = 0; i < 3; i++) {
            int z = 1 + 2 * i;
            helper.setBlock(new BlockPos(2, 1, z), ModBlocks.COPPER_PIPE.get());
            helper.setBlock(new BlockPos(3, 1, z), Blocks.CAULDRON);
            tankOf(helper, new BlockPos(2, 2, z), liquids().get(i), 1_000);
        }
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) {
                BlockState state = helper.getBlockState(new BlockPos(3, 1, 1 + 2 * i));
                check(helper, state.is(cauldrons().get(i)) && state.getValue(LayeredCauldronBlock.LEVEL) == 3,
                        liquids().get(i) + " piped into an empty cauldron fills its own: " + state);
                check(helper, helper.getBlockEntity(new BlockPos(2, 2, 1 + 2 * i), CopperTankBlockEntity.class).amount() == 0, "the tank emptied");
            }
        });
    }

    /**
     * For each of the three: a Copper Tank holding a bucket of it, a Copper Pipe pulling at it, an empty cauldron beyond -
     * the pipe fills the cauldron, that liquid's own, the tank left empty. Nookworks' pipes asked a neighbour to take a
     * millibucket before they counted it a way on, and a cauldron takes a bucket or nothing: since its tools-trial
     * f86c4f65 they ask again with what the pipe holds (Tanks.wouldTake).
     */
    static void pulledFills(GameTestHelper helper) {
        for (int i = 0; i < 3; i++) {
            int z = 1 + 2 * i;
            tankOf(helper, new BlockPos(1, 1, z), liquids().get(i), 1_000);
            pulling(helper, new BlockPos(2, 1, z), Direction.WEST);
            helper.setBlock(new BlockPos(3, 1, z), Blocks.CAULDRON);
        }
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) {
                int z = 1 + 2 * i;
                BlockState state = helper.getBlockState(new BlockPos(3, 1, z));
                check(helper, state.is(cauldrons().get(i)) && state.getValue(LayeredCauldronBlock.LEVEL) == 3,
                        liquids().get(i) + " pulled from a tank fills an empty cauldron: " + state);
                check(helper, helper.getBlockEntity(new BlockPos(1, 1, z), CopperTankBlockEntity.class).amount() == 0, "the tank emptied");
            }
        });
    }

    /**
     * An empty cauldron beside an add-on machine that pushes its liquid out fills as beside a Nookworks one (its
     * LiquidOutlet, asking by Tanks.wouldTake): the Tar Still's creosote oil into a creosote cauldron, the Centrifuge's
     * vegetable oil into Nookworks' oil cauldron - a bucket each, from machines holding just that.
     */
    static void machinesFill(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), TecBlocks.TAR_STILL.get());
        helper.getBlockEntity(new BlockPos(1, 1, 1), TarStillBlockEntity.class).primeCreosote(1_000);
        helper.setBlock(new BlockPos(2, 1, 1), Blocks.CAULDRON);
        helper.setBlock(new BlockPos(1, 1, 5), TecBlocks.CENTRIFUGE.get());
        helper.getBlockEntity(new BlockPos(1, 1, 5), CentrifugeBlockEntity.class).primeOil(1_000);
        helper.setBlock(new BlockPos(2, 1, 5), Blocks.CAULDRON);
        helper.succeedWhen(() -> {
            BlockState creosote = helper.getBlockState(new BlockPos(2, 1, 1));
            check(helper, creosote.is(TecBlocks.CREOSOTE_OIL_CAULDRON.get()) && creosote.getValue(LayeredCauldronBlock.LEVEL) == 3,
                    "the Tar Still fills a creosote cauldron beside it: " + creosote);
            check(helper, helper.getBlockEntity(new BlockPos(1, 1, 1), TarStillBlockEntity.class).creosoteStored() == 0, "the still's creosote went");
            BlockState oil = helper.getBlockState(new BlockPos(2, 1, 5));
            check(helper, oil.is(ModBlocks.VEGETABLE_OIL_CAULDRON.get()), "the Centrifuge fills an oil cauldron beside it: " + oil);
            check(helper, helper.getBlockEntity(new BlockPos(1, 1, 5), CentrifugeBlockEntity.class).oilStored() == 0, "the centrifuge's oil went");
        });
    }

    /** For each of the three: a full cauldron of it, a Copper Pipe pulling at it, an empty Copper Tank beyond: drawn into the tank, the cauldron left empty. */
    static void pipeDraws(GameTestHelper helper) {
        for (int i = 0; i < 3; i++) {
            int z = 1 + 2 * i;
            helper.setBlock(new BlockPos(1, 1, z), dev.nooktech.cauldron.TecCauldrons.at(cauldrons().get(i), 3));
            pulling(helper, new BlockPos(2, 1, z), Direction.WEST);
            tankOf(helper, new BlockPos(3, 1, z), liquids().get(i), 0);
        }
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) {
                int z = 1 + 2 * i;
                CopperTankBlockEntity tank = helper.getBlockEntity(new BlockPos(3, 1, z), CopperTankBlockEntity.class);
                check(helper, tank.amount() == 1_000 && tank.resource().getFluid() == liquids().get(i), "a bucket of " + liquids().get(i)
                        + " drawn into the tank: " + tank.amount());
                check(helper, helper.getBlockState(new BlockPos(1, 1, z)).is(Blocks.CAULDRON), "the cauldron left empty");
            }
        });
    }

    /**
     * A Liquid Cauldron of one of the add-on's three, as an earlier build made: saved and loaded, it becomes that liquid's
     * own cauldron at the same level (two of three) on its next tick; one used with an empty bucket becomes its own first,
     * and the bucket takes it - nothing lost either way; a pipe asking after one has it become its own too.
     */
    static void becomesOwn(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos loaded = new BlockPos(1, 1, 1);
        helper.setBlock(loaded, TecBlocks.LIQUID_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        helper.getBlockEntity(loaded, LiquidCauldronBlockEntity.class).setFluid(TecFluids.CREOSOTE_OIL.get());
        SaveTests.reload(helper, loaded, LiquidCauldronBlockEntity.class);
        BlockPos used = new BlockPos(3, 1, 1);
        helper.setBlock(used, TecBlocks.LIQUID_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        helper.getBlockEntity(used, LiquidCauldronBlockEntity.class).setFluid(TecFluids.BENZENE.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        use(helper, player, used, new ItemStack(Items.BUCKET));
        check(helper, player.getMainHandItem().is(TecFluids.BENZENE_BUCKET.get()) && helper.getBlockState(used).is(Blocks.CAULDRON),
                "used with an empty bucket, the benzene is drawn: " + player.getMainHandItem() + ", " + helper.getBlockState(used));
        BlockPos piped = new BlockPos(5, 1, 1);
        helper.setBlock(piped, TecBlocks.LIQUID_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        helper.getBlockEntity(piped, LiquidCauldronBlockEntity.class).setFluid(TecFluids.COAL_TAR.get());
        check(helper, level.getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(piped), Direction.UP) != null, "a pipe asks after it");
        helper.succeedWhen(() -> {
            BlockState state = helper.getBlockState(loaded);
            check(helper, state.is(TecBlocks.CREOSOTE_OIL_CAULDRON.get()) && state.getValue(LayeredCauldronBlock.LEVEL) == 2,
                    "loaded, a creosote oil cauldron at the same level: " + state);
            BlockState tar = helper.getBlockState(piped);
            check(helper, tar.is(TecBlocks.COAL_TAR_CAULDRON.get()) && tar.getValue(LayeredCauldronBlock.LEVEL) == 3, "asked after, a coal tar cauldron: " + tar);
        });
    }

    /**
     * It never holds vanilla's water or lava or any of Nookworks' liquids (each has a cauldron of its own); no bucket of
     * theirs is among those it takes. Nookworks' Methanol Bucket over an empty cauldron still makes Nookworks' own
     * cauldron; a water bucket over a full liquid cauldron makes it water, as vanilla's buckets replace each other.
     */
    static void notTheOthers(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Fluid fluid : List.of(Fluids.WATER, Fluids.LAVA, OilFluids.SOURCE.get(), OilFluids.BIODIESEL.get(), OilFluids.METHANOL.get(),
                OilFluids.WOOD_VINEGAR.get(), ExperienceFluids.SOURCE.get())) {
            if (LiquidCauldrons.takes(fluid)) {
                wrong.add(BuiltInRegistries.FLUID.getKey(fluid).toString());
            }
        }
        for (Item bucket : LiquidCauldrons.buckets()) {
            String namespace = BuiltInRegistries.ITEM.getKey(bucket).getNamespace();
            if (namespace.equals("minecraft") || namespace.equals("nookworks")) {
                wrong.add(bucket.toString());
            }
        }
        check(helper, wrong.isEmpty(), "a liquid cauldron should take none of these: " + wrong);
        for (Fluid fluid : liquids()) {
            check(helper, !LiquidCauldrons.takes(fluid)
                    && dev.nooktech.cauldron.TecCauldrons.cauldronOf(fluid) != null, "it takes not " + fluid + ", which has its own cauldron");
        }
        for (Item bucket : buckets()) {
            check(helper, !LiquidCauldrons.buckets().contains(bucket), bucket + " fills its own cauldron, not a Liquid Cauldron");
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos methanol = new BlockPos(1, 1, 1);
        helper.setBlock(methanol, Blocks.CAULDRON);
        use(helper, player, methanol, new ItemStack(ModOil.METHANOL_BUCKET.get()));
        check(helper, helper.getBlockState(methanol).is(ModBlocks.METHANOL_CAULDRON.get()), "methanol into Nookworks' own cauldron: "
                + helper.getBlockState(methanol));
        BlockPos water = new BlockPos(3, 1, 1);
        helper.setBlock(water, Blocks.CAULDRON);
        use(helper, player, water, new ItemStack(TecFluids.BENZENE_BUCKET.get()));
        check(helper, helper.getBlockState(water).is(TecBlocks.BENZENE_CAULDRON.get()), "benzene into its own cauldron: " + helper.getBlockState(water));
        use(helper, player, water, new ItemStack(Items.WATER_BUCKET));
        check(helper, helper.getBlockState(water).is(Blocks.WATER_CAULDRON), "a water bucket makes it a cauldron of water: " + helper.getBlockState(water));
        // a Liquid Cauldron of another mod's liquid (the stand-in): a benzene bucket over it makes it benzene's, as buckets replace each other
        BlockPos other = new BlockPos(5, 1, 1);
        helper.setBlock(other, Blocks.CAULDRON);
        LiquidCauldrons.fill(helper.getLevel(), helper.absolutePos(other), standIn());
        use(helper, player, other, new ItemStack(TecFluids.BENZENE_BUCKET.get()));
        check(helper, helper.getBlockState(other).is(TecBlocks.BENZENE_CAULDRON.get())
                && helper.getLevel().getBlockEntity(helper.absolutePos(other)) == null, "over another mod's liquid, benzene's own: " + helper.getBlockState(other));
        helper.succeed();
    }

    /**
     * Another mod's liquid with a bucket and no cauldron (ProbeLiquids.PLAIN), found among every item as the game loads -
     * which stopped 1.0.0 at load (a stack of the bucket made before items had their components): its bucket over an
     * empty cauldron makes a Liquid Cauldron of it, the empty bucket handed back; an empty bucket takes it back; a
     * Dispenser holding the bucket fills an empty cauldron with it, keeping the empty bucket. A liquid whose bucket its
     * mod gave a use on an empty cauldron (ProbeLiquids.HANDLED) is left to that use.
     */
    static void anotherModsBucket(GameTestHelper helper) {
        Item plain = ProbeLiquids.PLAIN_BUCKET.get();
        check(helper, LiquidCauldrons.buckets().contains(plain) && LiquidCauldrons.takes(ProbeLiquids.PLAIN.get()),
                "the plain bucket fills a Liquid Cauldron: " + LiquidCauldrons.buckets());
        check(helper, !LiquidCauldrons.buckets().contains(ProbeLiquids.HANDLED_BUCKET.get()), "the handled bucket is left to its mod's use");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos poured = new BlockPos(1, 1, 1);
        helper.setBlock(poured, Blocks.CAULDRON);
        use(helper, player, poured, new ItemStack(plain));
        check(helper, helper.getBlockState(poured).is(TecBlocks.LIQUID_CAULDRON.get())
                && helper.getBlockEntity(poured, LiquidCauldronBlockEntity.class).fluid() == ProbeLiquids.PLAIN.get()
                && player.getMainHandItem().is(Items.BUCKET), "poured, a Liquid Cauldron of it and the empty bucket: " + helper.getBlockState(poured)
                + ", " + player.getMainHandItem());
        use(helper, player, poured, new ItemStack(Items.BUCKET));
        check(helper, helper.getBlockState(poured).is(Blocks.CAULDRON) && player.getMainHandItem().is(plain),
                "taken back: " + helper.getBlockState(poured) + ", " + player.getMainHandItem());
        // the bucket counted as used, not the empty hand it was spent from (2026-12-14: it counted Air)
        net.minecraft.server.level.ServerPlayer counted = TecGameTests.serverPlayer(helper);
        counted.setGameMode(GameType.SURVIVAL);
        helper.setBlock(poured, Blocks.CAULDRON);
        use(helper, counted, poured, new ItemStack(plain));
        check(helper, counted.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(plain)) == 1
                && counted.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(Items.AIR)) == 0, "poured once, its bucket counted as used");
        BlockPos handled = new BlockPos(3, 1, 1);
        helper.setBlock(handled, Blocks.CAULDRON);
        use(helper, player, handled, new ItemStack(ProbeLiquids.HANDLED_BUCKET.get()));
        check(helper, helper.getBlockState(handled).is(Blocks.WATER_CAULDRON), "the handled bucket's own use: " + helper.getBlockState(handled));
        BlockPos at = new BlockPos(1, 1, 3);
        BlockPos cauldron = at.east();
        helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        helper.setBlock(cauldron, Blocks.CAULDRON);
        DispenserBlockEntity dispenser = helper.getBlockEntity(at, DispenserBlockEntity.class);
        dispenser.setItem(0, new ItemStack(plain));
        helper.startSequence()
                .thenExecute(() -> power(helper, at.above(), true))
                .thenWaitUntil(() -> {
                    check(helper, helper.getBlockState(cauldron).is(TecBlocks.LIQUID_CAULDRON.get())
                            && helper.getBlockEntity(cauldron, LiquidCauldronBlockEntity.class).fluid() == ProbeLiquids.PLAIN.get(),
                            "a Dispenser fills an empty cauldron with it: " + helper.getBlockState(cauldron));
                    check(helper, dispenser.getItem(0).is(Items.BUCKET), "the empty bucket kept: " + dispenser.getItem(0));
                })
                .thenSucceed();
    }

    /**
     * A Liquid Cauldron of another mod's liquid (the stand-in) saved and loaded holds it, saves the same again, and stays a
     * Liquid Cauldron: only the add-on's own three become cauldrons of their own.
     */
    static void saved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, Blocks.CAULDRON);
        LiquidCauldrons.fill(helper.getLevel(), helper.absolutePos(pos), standIn());
        LiquidCauldronBlockEntity loaded = SaveTests.reload(helper, pos, LiquidCauldronBlockEntity.class);
        check(helper, loaded.fluid() == standIn() && loaded.amount() == 1_000, "loaded with its liquid: " + loaded.fluid());
        helper.runAfterDelay(10, () -> {
            check(helper, helper.getBlockState(pos).is(TecBlocks.LIQUID_CAULDRON.get())
                    && helper.getBlockEntity(pos, LiquidCauldronBlockEntity.class).fluid() == standIn(), "still a Liquid Cauldron of it: " + helper.getBlockState(pos));
            helper.succeed();
        });
    }

    /**
     * A Dispenser with a Bucket of Benzene facing an empty cauldron fills it at a pulse - benzene's own cauldron, through
     * NeoForge's cauldron of it (Nookworks' dispenser behaviour) - the empty bucket kept; at the next, the empty bucket
     * draws it back.
     */
    static void dispenser(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 3);
        BlockPos cauldron = at.east();
        helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        helper.setBlock(cauldron, Blocks.CAULDRON);
        DispenserBlockEntity dispenser = helper.getBlockEntity(at, DispenserBlockEntity.class);
        dispenser.setItem(0, new ItemStack(TecFluids.BENZENE_BUCKET.get()));
        helper.startSequence()
                .thenExecute(() -> power(helper, at.above(), true))
                .thenWaitUntil(() -> {
                    BlockState state = helper.getBlockState(cauldron);
                    check(helper, state.is(TecBlocks.BENZENE_CAULDRON.get()) && state.getValue(LayeredCauldronBlock.LEVEL) == 3, "filled with benzene: " + state);
                    check(helper, dispenser.getItem(0).is(Items.BUCKET), "the empty bucket kept: " + dispenser.getItem(0));
                })
                .thenExecute(() -> power(helper, at.above(), false))
                .thenIdle(4)
                .thenExecute(() -> power(helper, at.above(), true))
                .thenWaitUntil(() -> check(helper, helper.getBlockState(cauldron).is(Blocks.CAULDRON)
                        && dispenser.getItem(0).is(TecFluids.BENZENE_BUCKET.get()), "drawn back: " + dispenser.getItem(0)))
                .thenSucceed();
    }

    /**
     * To a pipe a full Liquid Cauldron of another mod's liquid (the stand-in) is a bucket of it: nothing poured into it,
     * nothing drawn short of a whole bucket, a bucket drawn leaving an empty cauldron - and a draw rolled back leaving it
     * full.
     */
    static void piped(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, Blocks.CAULDRON);
        BlockPos at = helper.absolutePos(pos);
        LiquidCauldrons.fill(helper.getLevel(), at, standIn());
        ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, at, Direction.UP);
        check(helper, handler != null && handler.getAmountAsLong(0) == 1_000 && handler.getResource(0).getFluid() == standIn(),
                "a bucket of it to a pipe: " + (handler == null ? "none" : handler.getAmountAsLong(0)));
        FluidResource benzene = FluidResource.of(standIn());
        try (Transaction tx = Transaction.openRoot()) {
            check(helper, handler.insert(benzene, 1_000, tx) == 0, "nothing poured into a full one");
            check(helper, handler.extract(benzene, 500, tx) == 0, "nothing drawn short of a bucket");
            check(helper, handler.extract(benzene, 1_000, tx) == 1_000 && handler.getAmountAsLong(0) == 0, "a bucket drawn in the transaction");
        }
        check(helper, helper.getBlockState(pos).is(TecBlocks.LIQUID_CAULDRON.get()) && handler.getAmountAsLong(0) == 1_000, "rolled back, still full");
        check(helper, Move.extractExactly(handler, benzene, 1_000), "a bucket drawn");
        check(helper, helper.getBlockState(pos).is(Blocks.CAULDRON), "leaving an empty cauldron: " + helper.getBlockState(pos));
        // kept past the draw, as another mod may keep it: of nothing now (r1 T1-COD-001: it read the bucket again, and gave it)
        try (Transaction tx = Transaction.openRoot()) {
            check(helper, handler.getAmountAsLong(0) == 0 && handler.getResource(0).isEmpty() && handler.extract(benzene, 1_000, tx) == 0,
                    "the handler kept past the draw holds nothing: " + handler.getAmountAsLong(0));
            tx.commit();
        }
        helper.succeed();
    }

    /**
     * An empty bucket or glass bottle used on any of the add-on's machines holding a liquid - the Centrifuge's oil, the
     * Tar Still's tar, creosote and benzene, the Dye Works' benzene and methanol, the Coke Oven - draws nothing: the
     * click goes on to its screen (as a bare hand's), the container and the tanks as they were. A full bucket of what it
     * takes still pours in.
     */
    static void noDrawingByClick(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos centrifuge = new BlockPos(1, 1, 1);
        helper.setBlock(centrifuge, TecBlocks.CENTRIFUGE.get());
        helper.getBlockEntity(centrifuge, CentrifugeBlockEntity.class).primeOil(1_000);
        BlockPos still = new BlockPos(3, 1, 1);
        helper.setBlock(still, TecBlocks.TAR_STILL.get());
        TarStillBlockEntity tarStill = helper.getBlockEntity(still, TarStillBlockEntity.class);
        tarStill.primeCreosote(1_000);
        tarStill.primeBenzene(1_000);
        BlockPos works = new BlockPos(5, 1, 1);
        helper.setBlock(works, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity dyeWorks = helper.getBlockEntity(works, DyeWorksBlockEntity.class);
        dyeWorks.primeBenzene(1_000);
        dyeWorks.primeMethanol(1_000);
        BlockPos oven = new BlockPos(1, 1, 4);
        helper.setBlock(oven, TecBlocks.COKE_OVEN.get());
        List<String> wrong = new ArrayList<>();
        for (BlockPos pos : List.of(centrifuge, still, works, oven)) {
            Block block = helper.getBlockState(pos).getBlock();
            String before = amounts(helper, pos);
            for (Item empty : List.of(Items.BUCKET, Items.GLASS_BOTTLE)) {
                InteractionResult result = use(helper, player, pos, new ItemStack(empty));
                if (result != InteractionResult.TRY_WITH_EMPTY_HAND || !player.getMainHandItem().is(empty) || player.getMainHandItem().getCount() != 1) {
                    wrong.add(block + " with " + empty + ": " + result + ", " + player.getMainHandItem());
                }
            }
            if (!amounts(helper, pos).equals(before)) {
                wrong.add(block + " drawn from: " + before + " -> " + amounts(helper, pos));
            }
        }
        check(helper, wrong.isEmpty(), "no machine draws by a click: " + wrong);
        int tar = tarStill.tarStored();
        use(helper, player, still, new ItemStack(TecFluids.COAL_TAR_BUCKET.get()));
        check(helper, tarStill.tarStored() == tar + 1_000 && player.getMainHandItem().is(Items.BUCKET), "a bucket of tar still pours in: "
                + tarStill.tarStored());
        use(helper, player, works, new ItemStack(TecFluids.BENZENE_BOTTLE.get()));
        check(helper, dyeWorks.benzeneStored() == 1_000 + TecFluids.BOTTLE && player.getMainHandItem().is(Items.GLASS_BOTTLE),
                "a bottle of benzene still pours in: " + dyeWorks.benzeneStored());
        helper.succeed();
    }

    /** What the machine at {@code pos} holds, tank by tank, as a pipe from no side sees it. */
    private static String amounts(GameTestHelper helper, BlockPos pos) {
        ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), null);
        if (handler == null) {
            return "none";
        }
        StringBuilder held = new StringBuilder();
        for (int i = 0; i < handler.size(); i++) {
            held.append(handler.getResource(i)).append('=').append(handler.getAmountAsLong(i)).append(' ');
        }
        return held.toString();
    }

    private LiquidTests() {}
}

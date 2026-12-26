package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecFluids;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.CopperTankColumn;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.fluid.LineContent;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.SightGlass;
import dev.nookworks.oil.OilFluids;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Nookworks' Copper Tanks stacked (its CopperTankColumn, the add-on's own until its 1.10.1), with the add-on's liquids and
 * machines beside them: one tank to a pipe at any of them -
 * filled from the bottom up, drawn from the top down; a tank of another liquid ends a column; a bucket on one fills the
 * column; Jade and a comparator read it whole; a full tank set on empty ones settles down into them; a run taller than
 * sixteen is cut into columns of sixteen from its bottom. A pipe that keeps the handler it was given follows the stack
 * as it grows and shrinks, and a tank broken off a column is out of it at once: no fluid made or lost; a pipe at a tank
 * left alone is handed that tank's own handler again.
 */
final class TankTests {
    static void register() {
        test("copper_tanks_stacked_fill_from_the_bottom_and_draw_from_the_top", TankTests::column);
        test("copper_tanks_of_two_liquids_are_two_columns", TankTests::twoLiquids);
        test("copper_tanks_of_coal_tar_and_creosote_oil_are_two_columns_and_drawn_apart", TankTests::tarUnderCreosote);
        test("a_bucket_on_a_stacked_copper_tank_fills_the_column", TankTests::bucket);
        test("stacked_copper_tanks_filled_by_bucket_show_their_fill", TankTests::sightGlasses);
        test("stacked_copper_tanks_read_whole_to_jade_and_a_comparator", TankTests::readout);
        test("a_full_copper_tank_on_empty_ones_settles_into_them", 200, TankTests::settles);
        test("copper_tanks_cached_by_a_pipe_follow_the_stack", TankTests::cachedFollows);
        test("copper_tanks_broken_under_a_pulling_pipe_make_no_fluid", 120, TankTests::brokenWhilePulled);
        test("copper_tanks_poured_after_a_break_lose_nothing", TankTests::pouredAfterABreak);
        test("copper_tanks_refuse_a_second_fluid", TankTests::secondFluid);
        test("copper_tanks_taller_than_sixteen_are_cut_from_the_bottom", TankTests::tallRun);
        test("copper_tanks_left_alone_hand_a_cached_pipe_their_own_handler", TankTests::leftAlone);
        test("stacked_copper_tanks_filled_to_the_brim_by_a_pipe_are_nookworks_quest", 200, TankTests::filledByPipe);
    }

    private static List<CopperTankBlockEntity> stack(GameTestHelper helper, int x, int z, int count) {
        List<CopperTankBlockEntity> tanks = new ArrayList<>();
        for (int y = 1; y <= count; y++) {
            helper.setBlock(new BlockPos(x, y, z), ModBlocks.COPPER_TANK.get());
            tanks.add(helper.getBlockEntity(new BlockPos(x, y, z), CopperTankBlockEntity.class));
        }
        return tanks;
    }

    /** The fluid side a pipe on the north of the tank at {@code pos} sees. */
    private static ResourceHandler<FluidResource> pipeAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.NORTH);
    }

    private static int insert(ResourceHandler<FluidResource> handler, FluidResource fluid, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            int taken = handler.insert(0, fluid, amount, transaction);
            transaction.commit();
            return taken;
        }
    }

    private static int extract(ResourceHandler<FluidResource> handler, FluidResource fluid, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            int given = handler.extract(0, fluid, amount, transaction);
            transaction.commit();
            return given;
        }
    }

    private static String amounts(List<CopperTankBlockEntity> tanks) {
        return tanks.stream().map(tank -> String.valueOf(tank.amount())).toList().toString();
    }

    /**
     * Three tanks: 40,000 mB poured in at the top fill the bottom and the middle and half the top; 20,000 drawn at the
     * bottom empty the top first; 10,000 more poured in at the full bottom go up into the middle.
     */
    static void column(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 3);
        FluidResource water = FluidResource.of(Fluids.WATER);
        check(helper, insert(pipeAt(helper, new BlockPos(3, 3, 3)), water, 40_000) == 40_000, "the column takes 40,000 mB at its top");
        check(helper, tanks.get(0).amount() == 16_000 && tanks.get(1).amount() == 16_000 && tanks.get(2).amount() == 8_000,
                "filled from the bottom up: " + amounts(tanks));
        check(helper, extract(pipeAt(helper, new BlockPos(3, 1, 3)), water, 20_000) == 20_000, "and gives 20,000 at its bottom");
        check(helper, tanks.get(0).amount() == 16_000 && tanks.get(1).amount() == 4_000 && tanks.get(2).amount() == 0,
                "drawn from the top down: " + amounts(tanks));
        check(helper, insert(pipeAt(helper, new BlockPos(3, 1, 3)), water, 10_000) == 10_000 && tanks.get(1).amount() == 14_000,
                "poured in at the full bottom, it goes up into the middle: " + amounts(tanks));
        helper.succeed();
    }

    /** Water at the bottom, vegetable oil over it: oil poured in at the top fills the oil's tanks and leaves the water be. */
    static void twoLiquids(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 3);
        Tanks.set(tanks.get(0).fluidHandler(), Fluids.WATER, 2_000);
        Tanks.set(tanks.get(1).fluidHandler(), OilFluids.SOURCE.get(), 2_000);
        FluidResource oil = FluidResource.of(OilFluids.SOURCE.get());
        check(helper, insert(pipeAt(helper, new BlockPos(3, 3, 3)), oil, 40_000) == 30_000, "the oil's two tanks take 30,000 more");
        check(helper, tanks.get(0).amount() == 2_000 && tanks.get(0).resource().getFluid().isSame(Fluids.WATER)
                && tanks.get(1).amount() == 16_000 && tanks.get(2).amount() == 16_000, "the water is left be: " + amounts(tanks));
        helper.succeed();
    }

    /**
     * Creosote oil stacked on coal tar - both Nookworks' "other" liquid by its LineContent - are two columns (and Nookworks
     * draws them apart, by the liquids as its client is told them).
     */
    static void tarUnderCreosote(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 2);
        Tanks.set(tanks.get(0).fluidHandler(), TecFluids.COAL_TAR.get(), 2_000);
        Tanks.set(tanks.get(1).fluidHandler(), TecFluids.CREOSOTE_OIL.get(), 2_000);
        check(helper, CopperTankColumn.tanks(tanks.get(0)).size() == 1 && CopperTankColumn.tanks(tanks.get(1)).size() == 1,
                "coal tar and creosote oil are a column each");
        check(helper, tanks.get(0).getBlockState().getValue(LineContent.PROPERTY) == tanks.get(1).getBlockState().getValue(LineContent.PROPERTY),
                "both one LineContent, as Nookworks names them (else this asks nothing)");
        helper.succeed();
    }

    /** A full bottom tank with an empty one on it: a water bucket used on the bottom one pours into the column. */
    static void bucket(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 2);
        Tanks.set(tanks.get(0).fluidHandler(), Fluids.WATER, CopperTankBlockEntity.CAPACITY);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
        helper.getBlockState(new BlockPos(3, 1, 3)).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
        check(helper, player.getMainHandItem().is(Items.BUCKET) && tanks.get(1).amount() == 1_000,
                "the bucket is emptied into the tank over the full one: " + amounts(tanks));
        helper.succeed();
    }

    /**
     * Each tank of a column shows its own fill (the user, 2026-11-01: four tanks filled with coal tar by bucket read
     * 64,000 mB to Jade): 64 buckets of coal tar used on the top tank of four fill each, and each one's sight glass -
     * its block state, which the client draws and a reloaded chunk keeps - says what it holds; 24,000 drawn at the bottom
     * empty the top and half the third, and their glasses follow. (Nookworks draws a liquid other than water, oil and
     * biodiesel in its pale "other" colour; that drawing is not testable headless.)
     */
    static void sightGlasses(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 4);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos top = new BlockPos(3, 4, 3);
        BlockPos at = helper.absolutePos(top);
        for (int i = 0; i < 64; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TecFluids.COAL_TAR_BUCKET.get()));
            helper.getBlockState(top).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
        }
        check(helper, tanks.stream().allMatch(tank -> tank.amount() == CopperTankBlockEntity.CAPACITY), "64 buckets fill the four: " + amounts(tanks));
        shown(helper, tanks, "filled by bucket");
        check(helper, extract(pipeAt(helper, new BlockPos(3, 1, 3)), FluidResource.of(TecFluids.COAL_TAR.get()), 24_000) == 24_000,
                "24,000 drawn at the bottom");
        shown(helper, tanks, "drawn from the top down");
        helper.succeed();
    }

    /** Each tank's sight glass (its block state) says what it holds. */
    private static void shown(GameTestHelper helper, List<CopperTankBlockEntity> tanks, String when) {
        for (CopperTankBlockEntity tank : tanks) {
            var state = helper.getLevel().getBlockState(tank.getBlockPos());
            LineContent content = LineContent.of(tank.resource(), tank.amount());
            int level = SightGlass.level(tank.amount(), CopperTankBlockEntity.CAPACITY);
            check(helper, state.getValue(LineContent.PROPERTY) == content && state.getValue(SightGlass.LEVEL) == level,
                    when + ": the tank holding " + tank.amount() + " shows " + state.getValue(LineContent.PROPERTY) + " "
                            + state.getValue(SightGlass.LEVEL) + ", not " + content + " " + level + " (" + amounts(tanks) + ")");
        }
    }

    /**
     * The number a line of Nookworks' gives as an argument: bare to its 1.16.0, a text grouped in threes after it
     * (its Decimals.grouped, with the language's own mark between the groups).
     */
    private static long number(Object arg) {
        String text = arg instanceof Component component ? component.getString() : String.valueOf(arg);
        return Long.parseLong(text.replaceAll("[^0-9]", ""));
    }

    /** Four tanks, 32,000 mB in the lowest two: Jade says the four's whole, and the top tank's comparator reads half. */
    static void readout(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 4);
        Tanks.set(tanks.get(0).fluidHandler(), Fluids.WATER, CopperTankBlockEntity.CAPACITY);
        Tanks.set(tanks.get(1).fluidHandler(), Fluids.WATER, CopperTankBlockEntity.CAPACITY);
        List<Object> args = new ArrayList<>();
        String[] key = new String[1];
        tanks.get(3).readout(line -> {
            if (line.getContents() instanceof TranslatableContents translatable) {
                key[0] = translatable.getKey();
                args.addAll(List.of(translatable.getArgs()));
            }
        });
        check(helper, "nookworks.copper_tank.column".equals(key[0]) && args.get(0).equals(4) && number(args.get(2)) == 32_000 && number(args.get(3)) == 64_000,
                "Jade reads the column: " + key[0] + " " + args);
        int signal = tanks.get(3).comparatorSignal();
        check(helper, signal == 1 + 32_000 * 14 / 64_000, "the empty top tank's comparator reads the column half full: " + signal);
        helper.succeed();
    }

    /** A full tank set on two empty ones pours down into them, as Nookworks' tank pours into what is under it. */
    static void settles(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 3);
        Tanks.set(tanks.get(2).fluidHandler(), Fluids.WATER, CopperTankBlockEntity.CAPACITY);
        helper.succeedWhen(() -> check(helper, tanks.get(0).amount() == CopperTankBlockEntity.CAPACITY && tanks.get(2).amount() == 0,
                "it settles to the bottom: " + amounts(tanks)));
    }

    /** Breaks the block at {@code pos} as a player's hand would, its drops let fall (the helper's own breaking drops nothing). */
    private static void breakBlock(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
    }

    /** What the Copper Tanks dropped in the arena hold, all together. */
    private static int dropped(GameTestHelper helper) {
        int amount = 0;
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2),
                item -> item.getItem().is(ModBlocks.COPPER_TANK.get().asItem()))) {
            amount += item.getItem().getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY).getAmount();
        }
        return amount;
    }

    /**
     * A pipe's cache of a lone tank, two more tanks then set on it: 40,000 mB poured in through the cache it kept fill all
     * three from the bottom; the top one broken, its item holds its 8,000, and 48,000 asked through the same cache give
     * exactly the 32,000 the two left hold.
     */
    static void cachedFollows(GameTestHelper helper) {
        BlockPos lone = new BlockPos(3, 1, 3);
        helper.setBlock(lone, ModBlocks.COPPER_TANK.get());
        BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> cache = BlockCapabilityCache.create(Capabilities.Fluid.BLOCK,
                helper.getLevel(), helper.absolutePos(lone), Direction.NORTH);
        check(helper, cache.getCapability() != null, "a pipe's cache finds the lone tank");
        helper.setBlock(lone.above(), ModBlocks.COPPER_TANK.get());
        helper.setBlock(lone.above(2), ModBlocks.COPPER_TANK.get());
        helper.runAfterDelay(1, () -> {
            List<CopperTankBlockEntity> tanks = List.of(helper.getBlockEntity(lone, CopperTankBlockEntity.class),
                    helper.getBlockEntity(lone.above(), CopperTankBlockEntity.class), helper.getBlockEntity(lone.above(2), CopperTankBlockEntity.class));
            FluidResource water = FluidResource.of(Fluids.WATER);
            check(helper, insert(cache.getCapability(), water, 40_000) == 40_000, "the kept cache takes 40,000 mB: the stack set on it, not the lone tank");
            check(helper, tanks.get(0).amount() == 16_000 && tanks.get(1).amount() == 16_000 && tanks.get(2).amount() == 8_000,
                    "filled from the bottom up: " + amounts(tanks));
            breakBlock(helper, lone.above(2));
            check(helper, dropped(helper) == 8_000, "the top tank broken, its item holds its 8,000 mB: " + dropped(helper));
            int given = extract(cache.getCapability(), water, 48_000);
            check(helper, given == 32_000, "48,000 asked through the same cache give the 32,000 left, not the broken tank's too: " + given);
            helper.succeed();
        });
    }

    /**
     * Two full tanks, a pipe pulling from the lower one into a far tank: the upper one broken while the pipe draws it
     * down, the water in the lower tank, the far one, the pipes and the dropped tank is still the 32,000 mB there was.
     */
    static void brokenWhilePulled(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 1, 3, 2);
        tanks.forEach(tank -> Tanks.set(tank.fluidHandler(), Fluids.WATER, CopperTankBlockEntity.CAPACITY));
        helper.setBlock(new BlockPos(4, 1, 3), ModBlocks.COPPER_TANK.get());
        CopperTankBlockEntity far = helper.getBlockEntity(new BlockPos(4, 1, 3), CopperTankBlockEntity.class);
        List<FluidPipeBlockEntity> pipes = new ArrayList<>();
        for (int x = 2; x <= 3; x++) {
            TecGameTests.place(helper, new BlockPos(x, 1, 3), ModBlocks.COPPER_PIPE.get().defaultBlockState());
            pipes.add(helper.getBlockEntity(new BlockPos(x, 1, 3), FluidPipeBlockEntity.class));
        }
        check(helper, pipes.getFirst().cycle(helper.getLevel(), Direction.WEST) == FluidPipeBlockEntity.SideSetting.PULLING,
                "the pipe beside the lower tank is set to pull from it");
        helper.runAfterDelay(5, () -> {
            check(helper, tanks.get(1).amount() < CopperTankBlockEntity.CAPACITY, "the pipe draws the column from the top: " + amounts(tanks));
            breakBlock(helper, new BlockPos(1, 2, 3));
        });
        helper.runAfterDelay(80, () -> {
            int inPipes = pipes.stream().mapToInt(FluidPipeBlockEntity::stored).sum();
            int total = tanks.getFirst().amount() + far.amount() + inPipes + dropped(helper);
            check(helper, far.amount() > 0, "the far tank fills");
            check(helper, total == 2 * CopperTankBlockEntity.CAPACITY, "no water made or lost: lower tank " + tanks.getFirst().amount() + ", far tank "
                    + far.amount() + ", pipes " + inPipes + ", dropped " + dropped(helper) + " = " + total);
            helper.succeed();
        });
    }

    /**
     * A pipe's handlers of both tanks of a column kept, the top tank broken: poured in through the top one's, nothing is
     * taken (it would go nowhere); through the bottom one's, the tank left takes it.
     */
    static void pouredAfterABreak(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 2);
        ResourceHandler<FluidResource> top = pipeAt(helper, new BlockPos(3, 2, 3));
        ResourceHandler<FluidResource> bottom = pipeAt(helper, new BlockPos(3, 1, 3));
        breakBlock(helper, new BlockPos(3, 2, 3));
        FluidResource water = FluidResource.of(Fluids.WATER);
        check(helper, insert(top, water, 4_000) == 0, "the broken tank's handler takes nothing");
        check(helper, insert(bottom, water, 4_000) == 4_000 && tanks.getFirst().amount() == 4_000, "the tank left takes it: " + amounts(tanks));
        helper.succeed();
    }

    /** Water in the bottom tank: vegetable oil poured in at the empty top tank is refused, not laid over the water. */
    static void secondFluid(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 2);
        Tanks.set(tanks.getFirst().fluidHandler(), Fluids.WATER, 2_000);
        check(helper, insert(pipeAt(helper, new BlockPos(3, 2, 3)), FluidResource.of(OilFluids.SOURCE.get()), 1_000) == 0,
                "oil is refused by a column of water");
        check(helper, tanks.get(1).amount() == 0, "the top tank stays empty: " + amounts(tanks));
        helper.succeed();
    }

    /**
     * Seventeen tanks in a run (the top eight above the arena, which a fresh test world leaves free): the lowest and the
     * sixteenth tank both give the same column of the lowest sixteen, the seventeenth stands as a column of its own, and
     * 20,000 mB poured in at it fill it alone, 16,000, the sixteen under it left empty.
     */
    static void tallRun(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, CopperTankColumn.MOST + 1);
        List<CopperTankBlockEntity> lowest = tanks.subList(0, CopperTankColumn.MOST);
        check(helper, CopperTankColumn.tanks(tanks.getFirst()).equals(lowest), "the lowest tank gives the lowest sixteen");
        check(helper, CopperTankColumn.tanks(tanks.get(CopperTankColumn.MOST - 1)).equals(lowest), "and so does the sixteenth, the same column");
        check(helper, CopperTankColumn.tanks(tanks.getLast()).equals(List.of(tanks.getLast())), "the seventeenth is a column of its own");
        FluidResource water = FluidResource.of(Fluids.WATER);
        int taken = insert(pipeAt(helper, new BlockPos(3, CopperTankColumn.MOST + 1, 3)), water, 20_000);
        check(helper, taken == CopperTankBlockEntity.CAPACITY && tanks.getLast().amount() == CopperTankBlockEntity.CAPACITY,
                "poured in at the seventeenth, it alone takes 16,000 mB: " + taken);
        check(helper, lowest.stream().allMatch(tank -> tank.amount() == 0), "the sixteen under it left empty: " + amounts(lowest));
        for (int y = CopperTankColumn.MOST + 1; y >= 10; y--) { // what stands above the arena, which nothing else clears
            helper.setBlock(new BlockPos(3, y, 3), Blocks.AIR);
        }
        helper.succeed();
    }

    /**
     * Two tanks, a pipe's cache of the lower one handed their column: the upper one broken, the cache it kept is handed
     * the lower tank's own handler again, as Nookworks hands a tank alone (its block tells it to ask again).
     */
    static void leftAlone(GameTestHelper helper) {
        List<CopperTankBlockEntity> tanks = stack(helper, 3, 3, 2);
        CopperTankBlockEntity lower = tanks.getFirst();
        helper.runAfterDelay(1, () -> {
            BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> cache = BlockCapabilityCache.create(Capabilities.Fluid.BLOCK,
                    helper.getLevel(), helper.absolutePos(new BlockPos(3, 1, 3)), Direction.NORTH);
            check(helper, cache.getCapability() instanceof CopperTankColumn, "stacked, the cache is handed the column: " + cache.getCapability());
            breakBlock(helper, new BlockPos(3, 2, 3));
            // the tank's own: since Nookworks 1.10 a side's is its tank wrapped to note what pipes bring in (its quest of a
            // tank filled by pipe), no longer the tank's handler itself - but no column
            var alone = cache.getCapability();
            check(helper, alone != null && !(alone instanceof CopperTankColumn) && alone.getAmountAsLong(0) == lower.fluidHandler().getAmountAsLong(0),
                    "left alone, the cache is handed the tank's own handler: " + alone);
            helper.succeed();
        });
    }

    /**
     * Two tanks stacked, seen by a Copper Pipe as one column: a tank above the pipe pours into it, the pipe gives into the
     * column's lower tank from its side, a bucket short of full - filled to the brim through the pipe, it is Nookworks'
     * quest "fill a tank" for those near (the column tells each of its tanks the liquid came by pipe:
     * CopperTankBlockEntity#pipedIn), as one tank alone is.
     */
    static void filledByPipe(GameTestHelper helper) {
        BlockPos source = new BlockPos(2, 2, 2);
        BlockPos pipe = source.below();
        List<CopperTankBlockEntity> column = stack(helper, 3, 2, 2);
        CopperTankBlockEntity lower = column.getFirst();
        var near = ProgressTests.near(helper, new BlockPos(3, 1, 2));
        var quest = helper.getLevel().getServer().getAdvancements().get(dev.nookworks.Nookworks.id("quest/tank_filled"));
        check(helper, quest != null, "Nookworks' quest/tank_filled is loaded");
        try (var transaction = Transaction.openRoot()) {
            lower.fluidHandler().insert(0, FluidResource.of(Fluids.WATER), CopperTankBlockEntity.CAPACITY - 1_000, transaction);
            transaction.commit();
        }
        helper.setBlock(pipe, ModBlocks.COPPER_PIPE.get());
        helper.setBlock(source, ModBlocks.COPPER_TANK.get());
        try (var transaction = Transaction.openRoot()) {
            helper.getBlockEntity(source, CopperTankBlockEntity.class).fluidHandler().insert(0, FluidResource.of(Fluids.WATER), 2_000, transaction);
            transaction.commit();
        }
        check(helper, !near.getAdvancements().getOrStartProgress(quest).isDone(), "not yet full: nothing");
        helper.succeedWhen(() -> {
            check(helper, lower.amount() == CopperTankBlockEntity.CAPACITY, "the lower tank filled through the pipe: " + lower.amount());
            check(helper, near.getAdvancements().getOrStartProgress(quest).isDone(), "to the brim through a pipe: Nookworks' quest");
        });
    }

    private TankTests() {}
}

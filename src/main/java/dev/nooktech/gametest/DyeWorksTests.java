package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.dye.Dye;
import dev.nooktech.dye.DyeWorksBlock;
import dev.nooktech.dye.DyeWorksBlockEntity;
import dev.nooktech.dye.MethanolStore;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.mercury.DistillerBlockEntity;
import dev.nookworks.oil.OilFluids;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The Dye Works (dye.DyeWorksBlockEntity): a chosen colour made of 25 mB of benzene and of methanol a dye, a gunpowder
 * every four, a nugget a dye and an Iron Dust nine, exactly; several colours one each in turn; a colour whose slot is
 * full passed over while the rest go on; cyan and light blue only with the Block of Copper, never used up, and kept
 * chosen but passed over while it is out; a methanol bottle poured in, its empty bottle handed down; benzene and methanol
 * by pipe, and methanol from a Vacuum Distiller set against it; a bucket or bottle at its methanol gauge in and out; a
 * save from when its methanol was a count; nothing chosen, idle; its screen's switches through its menu; and what it
 * keeps in its item.
 */
final class DyeWorksTests {
    private DyeWorksTests() {}

    static void register() {
        test("dye_works_makes_a_chosen_colour_of_exactly_its_share", 300, DyeWorksTests::share);
        test("dye_works_an_iron_dust_serves_nine_dyes", 400, DyeWorksTests::ironDust);
        test("dye_works_makes_one_of_each_chosen_colour_in_turn", 400, DyeWorksTests::inTurn);
        test("dye_works_passes_over_a_colour_whose_slot_is_full", 300, DyeWorksTests::passesOver);
        test("dye_works_makes_cyan_and_light_blue_only_with_its_copper", 400, DyeWorksTests::copper);
        test("dye_works_pours_a_methanol_bottle_and_hands_its_empty_bottle_down", 100, DyeWorksTests::bottle);
        test("dye_works_takes_benzene_by_pipe", 200, DyeWorksTests::piped);
        test("dye_works_takes_methanol_by_pipe", 200, DyeWorksTests::methanolPiped);
        test("dye_works_is_filled_by_pipe_from_a_vacuum_distillers_condenser_and_makes_dyes", 600, DyeWorksTests::distiller);
        test("dye_works_saved_with_a_methanol_count_loads_it_into_its_tank", DyeWorksTests::oldSave);
        test("dye_works_stands_idle_with_no_colour_chosen", 100, DyeWorksTests::idle);
        test("dye_works_switches_turn_colours_on_and_off_from_its_screen", DyeWorksTests::switches);
        test("dye_works_keeps_its_methanol_and_reserves_in_its_item", DyeWorksTests::kept);
        if (TecGameTests.jei()) {
            test("dye_works_jei_shows_its_twelve_colours", DyeWorksTests::pages);
        }
        test("dye_works_power_step_changed_mid_dye_keeps_its_share_of_the_work", 200, DyeWorksTests::powerStepMidDye);
    }

    /**
     * A dye under way at x1, the power step changed to x16 and back: its work kept at the same share, rounded down - not
     * the ticks counted at x1 laid against x16's short job, which made the dye on the next tick for a fifth of x16's
     * power (r1 T1-COD-003, T1-PLY-002) - and no dye made by the change.
     */
    static void powerStepMidDye(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        DyeWorksBlockEntity works = works(helper, pos);
        works.setPowerStep(0);
        works.primeBenzene(100);
        works.primeMethanol(100);
        works.setItem(DyeWorksBlockEntity.GUNPOWDER, new ItemStack(Items.GUNPOWDER, 2));
        works.setItem(DyeWorksBlockEntity.IRON, new ItemStack(Items.IRON_NUGGET, 4));
        works.choose(Dye.RED);
        helper.runAfterDelay(30, () -> {
            int slow = works.job();
            int done = works.guiProgress();
            check(helper, done >= 10 && done < slow, "a dye under way at x1: " + done + " of " + slow);
            works.setPowerStep(4);
            int fast = works.job();
            check(helper, fast < slow && works.guiProgress() == (int) ((long) done * fast / slow),
                    "at x16 the same share of its work: " + works.guiProgress() + " of " + fast + " (was " + done + " of " + slow + ")");
            works.setPowerStep(0);
            int back = works.guiProgress();
            check(helper, back <= done && back >= done - slow / fast - 1, "and back at x1 about where it was: " + back + " (was " + done + ")");
            check(helper, dyes(helper.getBlockEntity(pos.below(), ChestBlockEntity.class)) == 0, "no dye made by the change");
            helper.succeed();
        });
    }

    /**
     * Its JEI pages: a page a colour, each one dye of it; every page with the gunpowder, the iron (an Iron Dust or a
     * nugget), and 25 mB each of benzene and of Nookworks' methanol, the liquid (no bottle); cyan's and light blue's with
     * the Block of Copper besides, and no other page with it. Never black, white or a grey.
     */
    static void pages(GameTestHelper helper) {
        List<dev.nooktech.compat.recipes.ProcessPages.Recipe> pages = dev.nooktech.compat.recipes.ProcessPages.dyeWorks();
        check(helper, pages.size() == 12, "twelve pages: " + pages.size());
        // found from what a player holds, a bucket or a bottle of either liquid, given to the page unseen (the user, 2026-12-22)
        List<net.minecraft.world.item.ItemStack> held = dev.nooktech.compat.recipes.ProcessPages.heldBy(pages.getFirst().liquidsIn());
        check(helper, held.size() == 4 && held.stream().anyMatch(stack -> stack.is(TecFluids.BENZENE_BUCKET.get()))
                && held.stream().anyMatch(stack -> stack.is(TecFluids.BENZENE_BOTTLE.get()))
                && held.stream().anyMatch(stack -> stack.is(ModOil.METHANOL_BUCKET.get()))
                && held.stream().anyMatch(stack -> stack.is(ModOil.METHANOL.get())), "a page is looked up from benzene's and methanol's bucket and bottle: " + held);
        for (int i = 0; i < pages.size(); i++) {
            var page = pages.get(i);
            Dye dye = Dye.ALL[i];
            check(helper, page.outputs().size() == 1 && page.outputs().getFirst().is(dye.item()), "page " + i + " makes " + dye);
            boolean copper = page.inputs().stream().anyMatch(choices -> choices.stream().anyMatch(stack -> stack.is(Items.COPPER_BLOCK.weathering().unaffected())));
            check(helper, copper == dye.needsCopper, dye + (dye.needsCopper ? " shows" : " does not show") + " the copper");
            check(helper, page.inputs().stream().anyMatch(choices -> choices.stream().anyMatch(stack -> stack.is(Items.GUNPOWDER)))
                    && page.inputs().stream().anyMatch(choices -> choices.stream().anyMatch(stack -> stack.is(TecItems.IRON_DUST.get()))
                            && choices.stream().anyMatch(stack -> stack.is(Items.IRON_NUGGET)))
                    && page.inputs().stream().noneMatch(choices -> choices.stream().anyMatch(stack -> stack.is(ModOil.METHANOL.get()))),
                    dye + ": its gunpowder and its iron either way, no methanol bottle");
            check(helper, page.liquidsIn().size() == 2 && page.liquidsIn().get(0).fluid() == TecFluids.BENZENE.get()
                    && page.liquidsIn().get(0).amount() == DyeWorksBlockEntity.BENZENE_PER_DYE
                    && page.liquidsIn().get(1).fluid() == OilFluids.METHANOL.get()
                    && page.liquidsIn().get(1).amount() == DyeWorksBlockEntity.METHANOL_PER_DYE, dye + ": 25 mB of benzene and of methanol");
        }
        check(helper, pages.stream().noneMatch(page -> page.outputs().getFirst().is(Items.DYE.pick(net.minecraft.world.item.DyeColor.BLACK))
                || page.outputs().getFirst().is(Items.DYE.pick(net.minecraft.world.item.DyeColor.WHITE))
                || page.outputs().getFirst().is(Items.DYE.pick(net.minecraft.world.item.DyeColor.GRAY))
                || page.outputs().getFirst().is(Items.DYE.pick(net.minecraft.world.item.DyeColor.LIGHT_GRAY))), "never black, white or grey");
        helper.succeed();
    }

    /** A Dye Works at {@code pos}, powered every tick, at the fastest power step so a dye is made in a few ticks. */
    private static DyeWorksBlockEntity works(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity works = helper.getBlockEntity(pos, DyeWorksBlockEntity.class);
        works.setPowerStep(4);
        helper.onEachTick(() -> works.energy().set(DyeWorksBlockEntity.CAPACITY));
        return works;
    }

    private static int dyes(ChestBlockEntity chest) {
        int count = 0;
        for (Dye dye : Dye.ALL) {
            count += countIn(chest, dye.item());
        }
        return count;
    }

    /**
     * Red alone, 100 mB of benzene and of methanol (four dyes' worth), two gunpowder and four iron nuggets: four Red Dye
     * into the chest below; all the benzene and methanol used, one gunpowder (four dyes) and the four nuggets, nothing
     * of either left in reserve; then it waits for benzene. The four count to its owner.
     */
    static void share(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        DyeWorksBlockEntity works = works(helper, pos);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        works.setOwner(owner.getUUID());
        works.primeBenzene(100);
        works.primeMethanol(100);
        works.setItem(DyeWorksBlockEntity.GUNPOWDER, new ItemStack(Items.GUNPOWDER, 2));
        works.setItem(DyeWorksBlockEntity.IRON, new ItemStack(Items.IRON_NUGGET, 4));
        works.choose(Dye.RED);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Dye.RED.item()) == 4 && dyes(chest) == 4, "four red dyes: " + dyes(chest));
            check(helper, works.benzeneStored() == 0 && works.methanolStored() == 0,
                    "25 mB of each a dye: " + works.benzeneStored() + " benzene, " + works.methanolStored() + " methanol left");
            check(helper, works.getItem(DyeWorksBlockEntity.GUNPOWDER).getCount() == 1 && works.gunpowderLeft() == 0,
                    "one gunpowder for four dyes: " + works.getItem(DyeWorksBlockEntity.GUNPOWDER) + ", " + works.gunpowderLeft() + " left");
            check(helper, works.getItem(DyeWorksBlockEntity.IRON).isEmpty() && works.ironLeft() == 0,
                    "a nugget a dye: " + works.getItem(DyeWorksBlockEntity.IRON) + ", " + works.ironLeft() + " left");
            check(helper, works.machineStatus() == TecStatus.NO_BENZENE, "then it waits for benzene: " + works.machineStatus());
            check(helper, TecStats.value(owner, TecStats.DYES_MADE) == 4, "four dyes counted: " + TecStats.value(owner, TecStats.DYES_MADE));
        });
    }

    /**
     * Red alone, 250 mB of each liquid (ten dyes), three gunpowder and one Iron Dust: nine dyes and it stops for want of
     * iron, the dust spent; its three gunpowder spent too, three dyes' worth of the last left; 25 mB of each liquid left.
     */
    static void ironDust(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        DyeWorksBlockEntity works = works(helper, pos);
        works.primeBenzene(250);
        works.primeMethanol(250);
        works.setItem(DyeWorksBlockEntity.GUNPOWDER, new ItemStack(Items.GUNPOWDER, 3));
        works.setItem(DyeWorksBlockEntity.IRON, new ItemStack(TecItems.IRON_DUST.get()));
        works.choose(Dye.RED);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, dyes(chest) == 9, "nine dyes of one Iron Dust: " + dyes(chest));
            check(helper, works.machineStatus() == TecStatus.NO_IRON, "then it waits for iron: " + works.machineStatus());
            check(helper, works.getItem(DyeWorksBlockEntity.IRON).isEmpty() && works.ironLeft() == 0, "the dust spent");
            check(helper, works.getItem(DyeWorksBlockEntity.GUNPOWDER).isEmpty() && works.gunpowderLeft() == 3,
                    "three gunpowder for nine dyes, three dyes' worth left: " + works.gunpowderLeft());
            check(helper, works.benzeneStored() == 25 && works.methanolStored() == 25,
                    "a dye's benzene and methanol left: " + works.benzeneStored() + ", " + works.methanolStored());
        });
    }

    /** Red, yellow and blue chosen, plenty of everything: one of each in turn, red, yellow, blue, red, yellow, blue. */
    static void inTurn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        DyeWorksBlockEntity works = works(helper, pos);
        works.primeBenzene(1_000);
        works.primeMethanol(1_000);
        works.setItem(DyeWorksBlockEntity.GUNPOWDER, new ItemStack(Items.GUNPOWDER, 8));
        works.setItem(DyeWorksBlockEntity.IRON, new ItemStack(Items.IRON_NUGGET, 32));
        works.choose(Dye.BLUE, Dye.RED, Dye.YELLOW);
        List<Dye> made = new ArrayList<>();
        int[] before = new int[Dye.ALL.length];
        helper.onEachTick(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            for (Dye dye : Dye.ALL) {
                int now = countIn(chest, dye.item());
                for (int i = before[dye.ordinal()]; i < now; i++) {
                    made.add(dye);
                }
                before[dye.ordinal()] = now;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, made.size() >= 6, "six dyes made: " + made);
            check(helper, made.subList(0, 6).equals(List.of(Dye.RED, Dye.YELLOW, Dye.BLUE, Dye.RED, Dye.YELLOW, Dye.BLUE)),
                    "one of each in turn, in its order: " + made);
        });
    }

    /**
     * Over a full chest, its red slot full and red and green chosen: red is passed over and green goes on - two, three
     * dyes of it; then with green's slot full too, nothing it may make has room and it says its output is blocked.
     */
    static void passesOver(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        TecGameTests.fullChest(helper, pos.below());
        DyeWorksBlockEntity works = works(helper, pos);
        works.primeBenzene(1_000);
        works.primeMethanol(1_000);
        works.setItem(DyeWorksBlockEntity.GUNPOWDER, new ItemStack(Items.GUNPOWDER, 8));
        works.setItem(DyeWorksBlockEntity.IRON, new ItemStack(Items.IRON_NUGGET, 32));
        int red = DyeWorksBlockEntity.FIRST_DYE + Dye.RED.ordinal();
        int green = DyeWorksBlockEntity.FIRST_DYE + Dye.GREEN.ordinal();
        works.setItem(red, new ItemStack(Dye.RED.item(), 64));
        works.choose(Dye.RED, Dye.GREEN);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, works.getItem(green).getCount() >= 3, "green goes on past the full red: " + works.getItem(green)))
                .thenExecute(() -> {
                    check(helper, works.getItem(red).getCount() == 64, "red's slot as it was: " + works.getItem(red));
                    check(helper, works.machineStatus() == TecStatus.RUNNING, "it runs on: " + works.machineStatus());
                    works.setItem(green, new ItemStack(Dye.GREEN.item(), 64));
                })
                .thenExecuteAfter(5, () -> check(helper, works.machineStatus() == TecStatus.OUTPUT_BLOCKED,
                        "both full, its output is blocked: " + works.machineStatus()))
                .thenSucceed();
    }

    /**
     * No Block of Copper in it: cyan cannot be switched on, and chosen all the same it waits (no catalyst), nothing made.
     * The copper put in: cyan is made, the copper still there after. Taken out again with cyan and red chosen: cyan stays
     * chosen, red alone is made. Blue needs no copper.
     */
    static void copper(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        DyeWorksBlockEntity works = works(helper, pos);
        works.primeBenzene(2_000);
        works.primeMethanol(2_000);
        works.setItem(DyeWorksBlockEntity.GUNPOWDER, new ItemStack(Items.GUNPOWDER, 16));
        works.setItem(DyeWorksBlockEntity.IRON, new ItemStack(Items.IRON_NUGGET, 64));
        check(helper, !works.toggle(Dye.CYAN) && !works.chosen(Dye.CYAN), "cyan cannot be chosen with no copper in");
        check(helper, !works.toggle(Dye.LIGHT_BLUE) && !works.chosen(Dye.LIGHT_BLUE), "nor light blue");
        check(helper, works.toggle(Dye.BLUE) && works.chosen(Dye.BLUE) && works.toggle(Dye.BLUE), "blue needs no copper");
        works.choose(Dye.CYAN);
        ItemStack copper = new ItemStack(Items.COPPER_BLOCK.weathering().unaffected());
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
                    check(helper, dyes(chest) == 0 && works.machineStatus() == TecStatus.NO_CATALYST,
                            "cyan alone with no copper: nothing made, no catalyst: " + works.machineStatus());
                    works.setItem(DyeWorksBlockEntity.CATALYST, copper.copy());
                })
                .thenWaitUntil(() -> check(helper, countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Dye.CYAN.item()) >= 3,
                        "with the copper, cyan is made"))
                .thenExecute(() -> {
                    check(helper, works.getItem(DyeWorksBlockEntity.CATALYST).is(copper.getItem())
                            && works.getItem(DyeWorksBlockEntity.CATALYST).getCount() == 1, "the copper never used up");
                    works.setItem(DyeWorksBlockEntity.CATALYST, ItemStack.EMPTY);
                    works.choose(Dye.CYAN, Dye.RED);
                })
                .thenExecuteAfter(1, () -> {
                    ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
                    int cyan = countIn(chest, Dye.CYAN.item());
                    works.setChanged();
                    helper.runAfterDelay(40, () -> {
                        check(helper, works.chosen(Dye.CYAN), "cyan kept chosen with the copper out");
                        check(helper, countIn(chest, Dye.CYAN.item()) == cyan, "but passed over: no more cyan");
                        check(helper, countIn(chest, Dye.RED.item()) >= 3, "red made meanwhile: " + countIn(chest, Dye.RED.item()));
                        helper.succeed();
                    });
                });
    }

    /**
     * Two methanol bottles in its bottle slot over a chest: each pours 250 mB in, its empty bottle handed into the chest;
     * with too little room for another bottle, none is poured. A run of them is heard once, at its start.
     */
    static void bottle(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        DyeWorksBlockEntity works = works(helper, pos);
        works.setItem(DyeWorksBlockEntity.METHANOL, new ItemStack(ModOil.METHANOL.get(), 2));
        BlockPos full = new BlockPos(5, 2, 2);
        helper.setBlock(full.below(), Blocks.CHEST);
        DyeWorksBlockEntity nearly = works(helper, full);
        nearly.primeMethanol(DyeWorksBlockEntity.METHANOL_CAPACITY - MethanolStore.BOTTLE + 1);
        nearly.setItem(DyeWorksBlockEntity.METHANOL, new ItemStack(ModOil.METHANOL.get()));
        var heard = TecGameTests.heard(helper);
        helper.runAfterDelay(10, () -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, works.methanolStored() == 2 * MethanolStore.BOTTLE && MethanolStore.BOTTLE == 250,
                    "two bottles, 500 mB: " + works.methanolStored());
            check(helper, works.getItem(DyeWorksBlockEntity.METHANOL).isEmpty() && countIn(chest, Items.GLASS_BOTTLE) == 2,
                    "both empty bottles in the chest below: " + countIn(chest, Items.GLASS_BOTTLE));
            check(helper, nearly.getItem(DyeWorksBlockEntity.METHANOL).getCount() == 1
                    && countIn(helper.getBlockEntity(full.below(), ChestBlockEntity.class), Items.GLASS_BOTTLE) == 0,
                    "no room for a bottle's worth: it waits in its slot");
            // heard once for a run (the sound check, A7): its first bottle starts one, the next a tick after does not,
            // one after a second's gap does
            check(helper, heard.stream().filter(sound -> sound == net.minecraft.sounds.SoundEvents.BOTTLE_EMPTY).count() == 1,
                    "its two bottles, a tick apart, heard once: " + heard);
            long poured = works.lastPoured();
            check(helper, poured > Long.MIN_VALUE / 2 && poured <= helper.getLevel().getGameTime(), "when it last poured kept: " + poured);
            check(helper, DyeWorksBlockEntity.pouringStarts(Long.MIN_VALUE / 2, 100) && !DyeWorksBlockEntity.pouringStarts(100, 101)
                    && !DyeWorksBlockEntity.pouringStarts(100, 100 + DyeWorksBlockEntity.POUR_GAP)
                    && DyeWorksBlockEntity.pouringStarts(100, 101 + DyeWorksBlockEntity.POUR_GAP), "a run of bottles heard at its start");
            helper.succeed();
        });
    }

    /**
     * Benzene drawn out of a Copper Tank by a Copper Pipe set to pull at it reaches the Dye Works at the pipe's other end;
     * a pipe or tank offering it water, creosote or another liquid puts none in, and nothing is drawn back out.
     */
    static void piped(GameTestHelper helper) {
        BlockPos tank = new BlockPos(1, 1, 2);
        BlockPos pipe = new BlockPos(2, 1, 2);
        BlockPos pos = new BlockPos(3, 1, 2);
        helper.setBlock(tank, ModBlocks.COPPER_TANK.get());
        DyeWorksBlockEntity works = works(helper, pos);
        ResourceHandler<FluidResource> tankFluids = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(tank), null);
        check(helper, tankFluids != null && Move.insert(tankFluids, FluidResource.of(TecFluids.BENZENE.get()), 1_000) == 1_000,
                "a tank of benzene");
        helper.setBlock(pipe, ModBlocks.COPPER_PIPE.get());
        FluidPipeBlockEntity line = helper.getBlockEntity(pipe, FluidPipeBlockEntity.class);
        for (int i = 0; i < 3 && !line.pullsFrom(Direction.WEST); i++) {
            line.cycle(helper.getLevel(), Direction.WEST);
        }
        check(helper, line.pullsFrom(Direction.WEST), "the pipe pulls at the tank");
        ResourceHandler<FluidResource> side = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.EAST);
        check(helper, side != null && Move.insert(side, FluidResource.of(Fluids.WATER), 100) == 0
                && Move.insert(side, FluidResource.of(TecFluids.CREOSOTE_OIL.get()), 100) == 0, "it takes no water or creosote");
        check(helper, Move.extract(side, FluidResource.of(TecFluids.BENZENE.get()), 100) == 0, "nothing drawn out of it");
        helper.succeedWhen(() -> check(helper, works.benzeneStored() == 1_000, "the tank's benzene piped in: " + works.benzeneStored()));
    }

    /**
     * Methanol drawn out of a Copper Tank by a Copper Pipe set to pull at it reaches the Dye Works' methanol tank at the
     * pipe's other end, Nookworks' liquid in it; nothing is drawn back out by a pipe.
     */
    static void methanolPiped(GameTestHelper helper) {
        BlockPos tank = new BlockPos(1, 1, 2);
        BlockPos pipe = new BlockPos(2, 1, 2);
        BlockPos pos = new BlockPos(3, 1, 2);
        helper.setBlock(tank, ModBlocks.COPPER_TANK.get());
        DyeWorksBlockEntity works = works(helper, pos);
        ResourceHandler<FluidResource> tankFluids = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(tank), null);
        check(helper, tankFluids != null && Move.insert(tankFluids, FluidResource.of(OilFluids.METHANOL.get()), 1_000) == 1_000,
                "a tank of methanol");
        helper.setBlock(pipe, ModBlocks.COPPER_PIPE.get());
        FluidPipeBlockEntity line = helper.getBlockEntity(pipe, FluidPipeBlockEntity.class);
        for (int i = 0; i < 3 && !line.pullsFrom(Direction.WEST); i++) {
            line.cycle(helper.getLevel(), Direction.WEST);
        }
        check(helper, line.pullsFrom(Direction.WEST), "the pipe pulls at the tank");
        ResourceHandler<FluidResource> side = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.EAST);
        helper.succeedWhen(() -> {
            check(helper, works.methanolStored() == 1_000 && works.methanol().getResource(0).getFluid() == OilFluids.METHANOL.get(),
                    "the tank's methanol piped in: " + works.methanolStored());
            check(helper, side != null && Move.extract(side, FluidResource.of(OilFluids.METHANOL.get()), 100) == 0
                    && works.methanolStored() == 1_000, "nothing drawn out of it by a pipe");
        });
    }

    /**
     * A Vacuum Distiller's tower with a run of wood vinegar through it (a thousand mB, four bottles poured into its tank),
     * powered: its methanol - a quarter of the vinegar, the rest water, since Nookworks' next (64acc00c) - is pushed out of
     * the Condenser into a Copper Pipe and down it into a Dye Works; another Dye Works set against the Distiller's base
     * gets none (the user, 2026-11-12: 「蒸留器もメタノールは上からパイプで引く形にして」 - before, the Distiller poured its
     * methanol straight into what stood beside it). Chosen red, the piped Dye Works makes a dye of that methanol.
     */
    static void distiller(GameTestHelper helper) {
        BlockPos base = new BlockPos(1, 2, 2);
        helper.setBlock(base.below(), Blocks.CHEST);
        helper.setBlock(base, ModBlocks.DISTILLER.get());
        helper.setBlock(base.above(1), ModBlocks.DISTILLATION_COLUMN.get());
        helper.setBlock(base.above(2), ModBlocks.DISTILLATION_COLUMN.get());
        BlockPos condenser = base.above(3);
        helper.setBlock(condenser, ModBlocks.CONDENSER.get());
        helper.setBlock(base.west(), ModBlocks.CREATIVE_GENERATOR.get());
        // the pipe out of the Condenser's east side, along and down onto the Dye Works' top
        BlockPos pos = new BlockPos(3, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        DyeWorksBlockEntity works = works(helper, pos);
        for (BlockPos pipe : new BlockPos[] {condenser.east(), condenser.east(2), pos.above(2), pos.above()}) {
            TecGameTests.place(helper, pipe, ModBlocks.COPPER_PIPE.get().defaultBlockState());
        }
        // and one against the Distiller's base, north of it
        BlockPos against = base.north();
        helper.setBlock(against.below(), Blocks.CHEST);
        DyeWorksBlockEntity beside = works(helper, against);
        DistillerBlockEntity distiller = helper.getBlockEntity(base, DistillerBlockEntity.class);
        int vinegar = DistillerBlockEntity.WOOD_VINEGAR_RUN / OilFluids.BOTTLE;
        distiller.setItem(DistillerBlockEntity.INPUT, new ItemStack(ModOil.WOOD_VINEGAR.get(), vinegar));
        int methanol = DistillerBlockEntity.WOOD_VINEGAR_RUN / 4;
        works.primeBenzene(1_000);
        works.setItem(DyeWorksBlockEntity.GUNPOWDER, new ItemStack(Items.GUNPOWDER, 4));
        works.setItem(DyeWorksBlockEntity.IRON, new ItemStack(Items.IRON_NUGGET, 16));
        works.choose(Dye.RED);
        boolean[] arrived = {false};
        helper.succeedWhen(() -> {
            arrived[0] |= works.methanolStored() + countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Dye.RED.item())
                    * DyeWorksBlockEntity.METHANOL_PER_DYE >= methanol;
            check(helper, arrived[0], "the run's methanol piped from the Condenser into the Dye Works: " + works.methanolStored()
                    + " (" + distiller.methanolStored() + " in the Distiller)");
            check(helper, beside.methanolStored() == 0, "none straight into the Dye Works against the Distiller: " + beside.methanolStored());
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Dye.RED.item()) >= 1, "a red dye made of the Distiller's methanol: " + countIn(chest, Dye.RED.item()));
            check(helper, countIn(helper.getBlockEntity(base.below(), ChestBlockEntity.class), Items.GLASS_BOTTLE) == vinegar,
                    "its bottles out empty");
        });
    }

    /**
     * A Dye Works saved while its methanol was a count ("methanol_held", before Nookworks had the liquid) loads with that
     * much of Nookworks' methanol in its tank, and saves it as a tank from then on; its item kept from then, with the
     * count as a component, sets it down with the methanol too.
     */
    static void oldSave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity works = helper.getBlockEntity(pos, DyeWorksBlockEntity.class);
        works.primeMethanol(1_000);
        var registries = helper.getLevel().registryAccess();
        net.minecraft.nbt.CompoundTag tag = works.saveWithoutMetadata(registries);
        check(helper, tag.contains("methanol") && !tag.contains("methanol_held"), "it saves a tank: " + tag.keySet());
        tag.remove("methanol");
        tag.putInt("methanol_held", 475);
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity old = helper.getBlockEntity(pos, DyeWorksBlockEntity.class);
        old.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, tag));
        check(helper, old.methanolStored() == 475 && old.methanol().getResource(0).getFluid() == OilFluids.METHANOL.get(),
                "the old count in its tank, as Nookworks' methanol: " + old.methanolStored());
        net.minecraft.nbt.CompoundTag again = old.saveWithoutMetadata(registries);
        check(helper, again.contains("methanol") && !again.contains("methanol_held"), "saved again as a tank: " + again.keySet());
        ItemStack kept = new ItemStack(TecItems.DYE_WORKS.get());
        kept.set(dev.nooktech.registry.TecComponents.METHANOL_HELD.get(), 300);
        BlockPos other = new BlockPos(4, 1, 2);
        helper.setBlock(other, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity set = helper.getBlockEntity(other, DyeWorksBlockEntity.class);
        set.applyComponentsFromItemStack(kept);
        check(helper, set.methanolStored() == 300, "an item kept with the count sets down with it: " + set.methanolStored());
        helper.succeed();
    }

    /** Everything in it but no colour chosen: it stands idle, says so, makes nothing and uses no power. */
    static void idle(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity works = helper.getBlockEntity(pos, DyeWorksBlockEntity.class);
        works.energy().set(10_000);
        works.primeBenzene(500);
        works.primeMethanol(500);
        works.setItem(DyeWorksBlockEntity.GUNPOWDER, new ItemStack(Items.GUNPOWDER, 4));
        works.setItem(DyeWorksBlockEntity.IRON, new ItemStack(Items.IRON_NUGGET, 4));
        works.setItem(DyeWorksBlockEntity.CATALYST, new ItemStack(Items.COPPER_BLOCK.weathering().unaffected()));
        helper.runAfterDelay(40, () -> {
            check(helper, works.machineStatus() == TecStatus.NO_COLOUR, "no colour chosen: " + works.machineStatus());
            check(helper, dyes(helper.getBlockEntity(pos.below(), ChestBlockEntity.class)) == 0 && works.benzeneStored() == 500,
                    "nothing made");
            check(helper, works.energyStored() == 10_000 && works.guiProgress() == 0, "no power used, no job begun");
            check(helper, !helper.getBlockState(pos).getValue(dev.nookworks.machine.MachineBlockEntity.RUNNING)
                    && helper.getBlockState(pos).getValue(DyeWorksBlock.LIQUOR) == DyeWorksBlock.Liquor.NONE, "its lamp dark, its glass empty");
            helper.succeed();
        });
    }

    /**
     * Its screen's switches are its menu's buttons: one pressed turns its colour on, again off; cyan's does nothing with no
     * copper in. Its screen is sent the colours chosen, as its figure says them.
     */
    static void switches(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity works = helper.getBlockEntity(pos, DyeWorksBlockEntity.class);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TecMachineMenu menu = new TecMachineMenu(0, player.getInventory(), TecLayout.DYE_WORKS, works, TecMachineMenu.data(works), works);
        check(helper, menu.clickMenuButton(player, DyeWorksBlockEntity.BUTTON + Dye.PINK.ordinal()) && works.chosen(Dye.PINK),
                "pink's switch turns it on");
        check(helper, DyeWorksBlockEntity.chosenOf(menu.extra()) == Dye.PINK.bit(), "and its screen is told: " + menu.extra());
        check(helper, menu.clickMenuButton(player, DyeWorksBlockEntity.BUTTON + Dye.PINK.ordinal()) && !works.chosen(Dye.PINK),
                "pressed again, off");
        menu.clickMenuButton(player, DyeWorksBlockEntity.BUTTON + Dye.LIGHT_BLUE.ordinal());
        check(helper, !works.chosen(Dye.LIGHT_BLUE), "light blue's does nothing with no copper in");
        works.setItem(DyeWorksBlockEntity.CATALYST, new ItemStack(Items.COPPER_BLOCK.weathering().unaffected()));
        menu.clickMenuButton(player, DyeWorksBlockEntity.BUTTON + Dye.LIGHT_BLUE.ordinal());
        check(helper, works.chosen(Dye.LIGHT_BLUE), "with the copper in, it turns on");
        check(helper, !menu.clickMenuButton(player, DyeWorksBlockEntity.BUTTON + Dye.ALL.length), "no thirteenth colour");
        check(helper, TecLayout.DYE_WORKS.slotCount() == DyeWorksBlockEntity.SLOTS && TecLayout.DYE_WORKS.powerSetting(),
                "its screen lays out its sixteen slots, with the power slider");
        helper.succeed();
    }

    /**
     * Broken, it keeps its methanol and what its gunpowder and iron still serve in its item, as its benzene; set down again
     * from that item, it has them back.
     */
    static void kept(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity works = helper.getBlockEntity(pos, DyeWorksBlockEntity.class);
        works.primeBenzene(300);
        works.primeMethanol(475);
        works.primeReserves(3, 7);
        net.minecraft.server.level.ServerPlayer player = (net.minecraft.server.level.ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, player.hasCorrectToolForDrops(helper.getBlockState(pos)), "a bare hand gets it, a keeper");
        player.gameMode.destroyBlock(helper.absolutePos(pos));
        ItemStack dropped = helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, pos, 2.0).stream().map(item -> item.getItem())
                .filter(stack -> stack.is(TecItems.DYE_WORKS.get())).findFirst().orElse(ItemStack.EMPTY);
        check(helper, !dropped.isEmpty(), "it dropped");
        check(helper, !dropped.has(dev.nooktech.registry.TecComponents.METHANOL_HELD.get())
                && Integer.valueOf(3).equals(dropped.get(dev.nooktech.registry.TecComponents.GUNPOWDER_LEFT.get()))
                && Integer.valueOf(7).equals(dropped.get(dev.nooktech.registry.TecComponents.IRON_LEFT.get())),
                "its item keeps its reserves (its methanol no count any more)");
        var held = dropped.getOrDefault(dev.nookworks.registry.ModDataComponents.HELD_FLUIDS.get(), List.<net.neoforged.neoforge.fluids.SimpleFluidContent>of());
        check(helper, held.stream().anyMatch(fluid -> fluid.is(TecFluids.BENZENE.get()) && fluid.getAmount() == 300)
                && held.stream().anyMatch(fluid -> fluid.is(OilFluids.METHANOL.get()) && fluid.getAmount() == 475) && dropped.getMaxStackSize() == 1,
                "and its benzene and methanol as liquids, one to a stack: " + held);
        helper.setBlock(pos, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity again = helper.getBlockEntity(pos, DyeWorksBlockEntity.class);
        again.applyComponentsFromItemStack(dropped);
        check(helper, again.methanolStored() == 475 && again.benzeneStored() == 300,
                "set down, its liquids back: " + again.methanolStored() + " methanol, " + again.benzeneStored() + " benzene");
        check(helper, again.gunpowderLeft() == 3 && again.ironLeft() == 7, "and its reserves: " + again.gunpowderLeft() + ", " + again.ironLeft());
        helper.succeed();
    }
}

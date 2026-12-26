package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;

import dev.nooktech.compat.recipes.ProcessPages;
import dev.nooktech.lava.LavaPipeBlock;
import dev.nooktech.lava.LavaPipeBlockEntity;
import dev.nooktech.lava.LavaTankBlock;
import dev.nooktech.lava.LavaTankBlockEntity;
import dev.nooktech.machine.GeneratorLava;
import dev.nooktech.machine.TankReadout;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.ArcFurnaceBlockEntity;
import dev.nooktech.steel.ArcMelting;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.block.GeneratorBlock;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.fluid.PipePorts;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.GeneratorBlockEntity;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineLiquids;
import dev.nookworks.machine.MachineMenu;
import dev.nookworks.menu.tab.TabSlot;
import dev.nookworks.oil.OilFluids;
import dev.nookworks.recycling.RecyclingRecipe;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The lava line (the user, 2026-12-25 and 26): the Arc Furnace melts what its table lists into lava in a tank of its own,
 * for more power than Nookworks' Generator gets back out of it; a Lava Pipe carries lava and nothing else, a line of its
 * own kind, glowing while lava runs through it; a Lava Tank holds sixteen buckets, a stack of them one tank, keeping what
 * it holds when broken; and Nookworks' Generator takes lava as a liquid, in a tank the add-on gives it.
 * <p>
 * The Generator's tank is there only where Nookworks has room on its screen for the tank's bar (its release after
 * 1.16.2): on an older one its tests check that the Generator is as Nookworks has it, and what the tank does is run on a
 * newer build ({@code -PnookworksNext}).
 */
final class LavaTests {
    /** Lava as a pipe carries it (not a constant: a liquid's components are not bound while the mods are built). */
    private static FluidResource lava() {
        return FluidResource.of(Fluids.LAVA);
    }

    static void register() {
        test("the_arc_furnace_melts_stone_into_lava_and_wears_no_electrode", 320, LavaTests::melts);
        test("the_arc_furnace_waits_with_no_room_for_a_melts_lava", 120, LavaTests::tankFull);
        test("what_the_arc_furnace_melts_is_a_table_of_stone_and_slag", LavaTests::table);
        test("melting_costs_more_power_than_a_generator_gets_back_at_any_gear", LavaTests::balance);
        test("the_arc_furnaces_page_shows_what_it_melts", LavaTests::page);
        test("the_arc_furnace_broken_keeps_its_lava_in_its_item", LavaTests::furnaceKeeps);
        test("a_lava_pipe_set_to_pull_draws_the_arc_furnaces_lava_into_a_lava_tank_and_glows", 200, LavaTests::piped);
        test("a_lava_pipe_carries_lava_only_and_joins_its_own_kind", LavaTests::pipeOfItsOwn);
        test("a_lava_pipe_draws_a_cauldron_of_lava", 100, LavaTests::cauldron);
        test("a_lava_tank_holds_sixteen_buckets_of_lava_only_and_glows_with_it", LavaTests::capacity);
        test("lava_tanks_stacked_are_one_tank_read_whole", LavaTests::column);
        test("a_comparator_at_stacked_lava_tanks_hears_a_tank_set_on_or_taken_off", 40, LavaTests::comparatorHears);
        test("a_lava_tank_set_between_two_makes_one_column_and_taken_out_two_again", LavaTests::between);
        test("lava_passing_through_a_lava_tank_does_not_blink_its_light", 120, LavaTests::passing);
        test("a_bucket_fills_and_draws_a_lava_tank", LavaTests::buckets);
        test("a_lava_tank_broken_keeps_what_it_holds", 60, LavaTests::tankKeeps);
        test("the_lava_pipe_and_tank_are_made_of_steel_and_nether_brick", LavaTests::recipes);
        test("the_lava_lines_texts_are_written_in_every_language", LavaTests::texts);
        test("lava_in_a_generator_has_its_tank_where_nookworks_has_room_for_its_bar", LavaTests::generatorRoom);
        test("lava_in_a_generator_burns_when_nothing_else_does_a_bucket_as_long_as_a_lava_bucket", 360, LavaTests::generatorBurns);
        test("lava_in_a_generator_burns_faster_under_a_gear_as_its_other_fuel", LavaTests::generatorGeared);
        test("lava_in_a_generator_keeps_one_fire_from_its_other_fuel_and_from_gulp_to_gulp", 440, LavaTests::generatorFireHolds);
        test("lava_in_a_generator_shows_on_its_screen_and_its_liquids_tab_works_it", LavaTests::generatorScreen);
        test("lava_in_a_generator_is_saved_and_kept_in_its_item", LavaTests::generatorKeeps);
        test("lava_in_a_generator_comes_by_lava_pipe_from_a_lava_tank", 200, LavaTests::generatorPiped);
    }

    private static ArcFurnaceBlockEntity furnace(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.ARC_FURNACE.get());
        ArcFurnaceBlockEntity machine = helper.getBlockEntity(pos, ArcFurnaceBlockEntity.class);
        machine.setItem(ArcFurnaceBlockEntity.ELECTRODE, new ItemStack(TecItems.GRAPHITE_ELECTRODE.get()));
        helper.onEachTick(() -> machine.energy().set(ArcFurnaceBlockEntity.CAPACITY));
        return machine;
    }

    private static LavaTankBlockEntity tank(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.LAVA_TANK.get());
        return helper.getBlockEntity(pos, LavaTankBlockEntity.class);
    }

    private static List<LavaTankBlockEntity> stack(GameTestHelper helper, int x, int z, int count) {
        List<LavaTankBlockEntity> tanks = new ArrayList<>();
        for (int y = 1; y <= count; y++) {
            helper.setBlock(new BlockPos(x, y, z), TecBlocks.LAVA_TANK.get());
        }
        for (int y = 1; y <= count; y++) {
            tanks.add(helper.getBlockEntity(new BlockPos(x, y, z), LavaTankBlockEntity.class));
        }
        return tanks;
    }

    private static GeneratorBlockEntity generator(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.GENERATOR.get());
        return helper.getBlockEntity(pos, GeneratorBlockEntity.class);
    }

    private static int lavaIn(GeneratorBlockEntity generator) {
        return ((GeneratorLava.Held) generator).nooktech$lavaStored();
    }

    /**
     * On a Nookworks from before it made room for the tank's bar (1.16.2 and older) the Generator is as Nookworks has it:
     * no lava by pipe, nothing of ours on its screen. True, and the test done, where that is so.
     */
    private static boolean plain(GameTestHelper helper, GeneratorBlockEntity generator) {
        if (GeneratorLava.offered()) {
            return false;
        }
        check(helper, Move.insert(generator.fluidHandler(), lava(), 100) == 0, "with no room for its bar, a Generator takes no lava by pipe");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(0, player.getInventory(), MachineLayout.GENERATOR, generator, MachineMenu.data(generator), generator);
        check(helper, !((GeneratorLava.Shown) menu).nooktech$lavaShown() && MachineLayout.GENERATOR.addOnTanks().isEmpty(),
                "and its screen has no tank of ours");
        check(helper, menu.slots.stream().noneMatch(slot -> slot instanceof TabSlot && slot.mayPlace(new ItemStack(Items.LAVA_BUCKET))),
                "nor does its Liquids tab take a Lava Bucket");
        check(helper, TankReadout.of(generator) == null, "and Jade reads it as it did");
        check(helper, !dev.nooktech.compat.recipes.TecInfoPages.keys().contains("generator_lava"), "nor does its page speak of one");
        helper.succeed();
        return true;
    }

    /** What a pipe on the north of the block at {@code pos} sees. */
    private static ResourceHandler<FluidResource> pipeAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.NORTH);
    }

    private static String amounts(List<LavaTankBlockEntity> tanks) {
        return tanks.stream().map(tank -> String.valueOf(tank.amount())).toList().toString();
    }

    /** The side of the pipe at {@code pos} toward {@code side} set to pull, as the Wrench sets it. */
    private static FluidPipeBlockEntity pulling(GameTestHelper helper, BlockPos pos, Direction side) {
        FluidPipeBlockEntity pipe = helper.getBlockEntity(pos, FluidPipeBlockEntity.class);
        for (int i = 0; i < 3 && !pipe.pullsFrom(side); i++) {
            pipe.cycle(helper.getLevel(), side);
        }
        check(helper, pipe.pullsFrom(side), "the pipe pulls toward " + side);
        return pipe;
    }

    /**
     * A Cobblestone and an electrode: nothing for 240 ticks, then 40 mB of lava in its tank by tick 262 - 250 ticks at
     * 160 FE/t, a thousand FE a mB - the stone gone, the electrode unworn, nothing for the chest below, and it idle.
     * What it drew is counted as it goes: 40,000 FE for the melt, and nothing once it is done.
     */
    static void melts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.ARC_FURNACE.get());
        ArcFurnaceBlockEntity machine = helper.getBlockEntity(pos, ArcFurnaceBlockEntity.class);
        machine.setItem(ArcFurnaceBlockEntity.ELECTRODE, new ItemStack(TecItems.GRAPHITE_ELECTRODE.get()));
        machine.energy().set(ArcFurnaceBlockEntity.CAPACITY);
        // kept full as furnace() keeps one, what it drew since the tick before counted first
        int[] drawn = {0};
        helper.onEachTick(() -> {
            drawn[0] += ArcFurnaceBlockEntity.CAPACITY - machine.energyStored();
            machine.energy().set(ArcFurnaceBlockEntity.CAPACITY);
        });
        machine.setItem(ArcFurnaceBlockEntity.INPUT, new ItemStack(Items.COBBLESTONE));
        ArcMelting melting = ArcMelting.of(new ItemStack(Items.COBBLESTONE));
        check(helper, melting != null && melting.lava() == 40 && melting.ticks() == 250, "a Cobblestone is 40 mB in 250 ticks: " + melting);
        check(helper, melting.ticks() * ArcFurnaceBlockEntity.FE_PER_TICK == melting.lava() * ArcMelting.FE_PER_MB, "a thousand FE a mB");
        helper.runAfterDelay(240, () -> {
            check(helper, machine.lavaStored() == 0 && machine.machineStatus() == TecStatus.RUNNING,
                    "still melting at 240 ticks: " + machine.lavaStored() + " mB, " + machine.machineStatus());
        });
        helper.runAfterDelay(262, () -> {
            check(helper, machine.lavaStored() == 40, "40 mB of lava in its tank: " + machine.lavaStored());
            int spent = drawn[0] + ArcFurnaceBlockEntity.CAPACITY - machine.energyStored();
            check(helper, spent == melting.ticks() * ArcFurnaceBlockEntity.FE_PER_TICK, "for 40,000 FE, and none since it was done: " + spent);
            check(helper, machine.getItem(ArcFurnaceBlockEntity.INPUT).isEmpty(), "the stone gone");
            check(helper, machine.getItem(ArcFurnaceBlockEntity.ELECTRODE).getDamageValue() == 0, "the electrode unworn");
            check(helper, machine.getItem(ArcFurnaceBlockEntity.STEEL).isEmpty() && machine.getItem(ArcFurnaceBlockEntity.SLAG).isEmpty()
                    && helper.getBlockEntity(pos.below(), ChestBlockEntity.class).isEmpty(), "no item made of it");
            check(helper, machine.machineStatus() == TecStatus.IDLE, "done, it is idle: " + machine.machineStatus());
            helper.succeed();
        });
    }

    /**
     * Its tank 30 mB short of full and a Stone in it: it waits, saying its tank is full, and melts nothing; some drawn
     * off, it melts. No electrode: it says so, as with scrap. A pipe's side takes no lava into it.
     */
    static void tankFull(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        ArcFurnaceBlockEntity machine = furnace(helper, pos);
        machine.setPowerStep(4); // its fastest: a stone in sixteen ticks
        machine.primeLava(ArcFurnaceBlockEntity.LAVA_TANK - 30);
        machine.setItem(ArcFurnaceBlockEntity.INPUT, new ItemStack(Items.STONE, 2));
        check(helper, Move.insert(pipeAt(helper, pos), lava(), 10) == 0 && machine.lavaStored() == ArcFurnaceBlockEntity.LAVA_TANK - 30,
                "a pipe pours nothing into it");
        helper.runAfterDelay(40, () -> {
            check(helper, machine.machineStatus() == TecStatus.TANK_FULL, "no room for 40 mB: it says its tank is full: " + machine.machineStatus());
            check(helper, machine.getItem(ArcFurnaceBlockEntity.INPUT).getCount() == 2 && machine.lavaStored() == ArcFurnaceBlockEntity.LAVA_TANK - 30,
                    "and melts nothing: " + machine.getItem(ArcFurnaceBlockEntity.INPUT) + ", " + machine.lavaStored());
            check(helper, Move.extract(pipeAt(helper, pos), lava(), 1_000) == 1_000, "a pipe draws a bucket off");
            machine.setItem(ArcFurnaceBlockEntity.ELECTRODE, ItemStack.EMPTY);
        });
        helper.runAfterDelay(45, () -> {
            check(helper, machine.machineStatus() == TecStatus.NO_ELECTRODE, "no electrode: it says so: " + machine.machineStatus());
            machine.setItem(ArcFurnaceBlockEntity.ELECTRODE, new ItemStack(TecItems.GRAPHITE_ELECTRODE.get()));
        });
        helper.succeedWhen(() -> {
            check(helper, machine.getItem(ArcFurnaceBlockEntity.INPUT).isEmpty()
                    && machine.lavaStored() == ArcFurnaceBlockEntity.LAVA_TANK - 30 - 1_000 + 80, "with room, both melted: " + machine.lavaStored());
        });
    }

    /**
     * The table as shipped: cobblestones, stones and Slag, 40 mB each, by tag where the game has one - so another mod's
     * stone melts too; earth and planks not; Scrap is steel's whatever a table says. Its slot takes what melts.
     */
    static void table(GameTestHelper helper) {
        for (Item stone : List.of(Items.COBBLESTONE, Items.MOSSY_COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.STONE, Items.DEEPSLATE,
                Items.ANDESITE, Items.DIORITE, Items.GRANITE, Items.TUFF, TecItems.SLAG.get())) {
            ArcMelting melting = ArcMelting.of(new ItemStack(stone));
            check(helper, ArcFurnaceBlockEntity.melts(new ItemStack(stone)) && melting != null && melting.lava() == 40, stone + " melts into 40 mB: " + melting);
            check(helper, ArcFurnaceBlockEntity.takes(ArcFurnaceBlockEntity.INPUT, new ItemStack(stone)), "its slot takes " + stone);
        }
        for (Item other : List.of(Items.DIRT, Items.OAK_PLANKS, Items.IRON_INGOT, Items.NETHERRACK, Items.SAND)) {
            check(helper, !ArcFurnaceBlockEntity.melts(new ItemStack(other)) && !ArcFurnaceBlockEntity.takes(ArcFurnaceBlockEntity.INPUT, new ItemStack(other)),
                    other + " is not melted");
        }
        check(helper, !ArcFurnaceBlockEntity.melts(new ItemStack(ModRecycling.SCRAP.get()))
                && ArcFurnaceBlockEntity.takes(ArcFurnaceBlockEntity.INPUT, new ItemStack(ModRecycling.SCRAP.get())), "Scrap is steel's");
        JsonObject values = DataTests.read("/data/nooktech/data_maps/item/arc_melting.json").getAsJsonObject("values");
        check(helper, values.keySet().equals(java.util.Set.of("#c:cobblestones", "#c:stones", "nooktech:slag")), "the table as written: " + values.keySet());
        check(helper, ArcMelting.standardTicks(40) == 250 && ArcMelting.standardTicks(1) == 7 && new ArcMelting(1_000).ticks() == 6_250,
                "an entry's time by its lava where it names none");
        helper.succeed();
    }

    /**
     * The balance the user set (2026-12-26: 「ちょっとマイナス収支になるくらい」): a mB of lava costs the Arc Furnace more
     * power than Nookworks' Generator makes of it, for every entry of the table as shipped, whatever power the furnace is
     * set to and whatever gear the Generator has - a faster arc costs more a mB, a geared Generator makes less of one. The
     * Generator gets of piped lava what it gets of a Lava Bucket in its slot.
     */
    static void balance(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.GENERATOR.get());
        int bucket = helper.getBlockEntity(pos, GeneratorBlockEntity.class).burnTime(helper.getLevel(), new ItemStack(Items.LAVA_BUCKET));
        check(helper, bucket * GeneratorBlockEntity.FE_PER_TICK == 1_000 * GeneratorLava.FE_PER_MB && GeneratorLava.FE_PER_MB == 800,
                "piped, a bucket of lava gives a Lava Bucket's power: " + bucket + " ticks, " + GeneratorLava.FE_PER_MB + " FE/mB");
        check(helper, ArcMelting.FE_PER_MB > GeneratorLava.FE_PER_MB && ArcMelting.FE_PER_MB <= GeneratorLava.FE_PER_MB * 3 / 2,
                "melting costs a little more than the lava gives back: " + ArcMelting.FE_PER_MB + " against " + GeneratorLava.FE_PER_MB);
        Map<ArcMelting, List<ItemStack>> recipes = ArcMelting.recipes();
        check(helper, !recipes.isEmpty(), "something melts");
        for (ArcMelting melting : recipes.keySet()) {
            for (int step = 0; step < Upgrades.POWER_SPEED.length; step++) {
                double cost = melting.ticks() / Upgrades.POWER_SPEED[step] * ArcFurnaceBlockEntity.FE_PER_TICK * Upgrades.POWER_ENERGY[step] / melting.lava();
                for (int gear = 0; gear < Upgrades.POWER_SPEED.length; gear++) {
                    double back = GeneratorLava.FE_PER_MB * Upgrades.POWER_SPEED[gear] / Upgrades.GENERATOR_FUEL[gear];
                    check(helper, cost > back, melting + " at power step " + step + " costs " + cost + " FE/mB; a Generator at gear " + gear + " gives back " + back);
                }
            }
        }
        helper.succeed();
    }

    /**
     * Its recipe page: the steel first, then what it melts - every stone of an entry in one recipe, an electrode beside
     * it, 40 mB of lava out, its time - and the page has room for the liquid.
     */
    static void page(GameTestHelper helper) {
        List<ProcessPages.Recipe> page = ProcessPages.arcFurnace();
        check(helper, page.size() == 2, "the steel, and one recipe for the stones that melt alike: " + page.size());
        ProcessPages.Recipe melt = page.get(1);
        List<ItemStack> stones = melt.inputs().get(0);
        check(helper, stones.stream().anyMatch(s -> s.is(Items.COBBLESTONE)) && stones.stream().anyMatch(s -> s.is(Items.DEEPSLATE))
                && stones.stream().anyMatch(s -> s.is(TecItems.SLAG.get())) && stones.stream().allMatch(s -> s.getCount() == 1
                        && ArcFurnaceBlockEntity.melts(s)), "its stones, one each: " + stones);
        check(helper, melt.inputs().get(1).stream().allMatch(s -> s.is(TecItems.GRAPHITE_ELECTRODE.get())), "an electrode beside them");
        check(helper, melt.outputs().isEmpty() && melt.liquidsOut().size() == 1 && melt.liquidsOut().get(0).fluid() == Fluids.LAVA
                && melt.liquidsOut().get(0).amount() == 40 && melt.ticks() == 250, "40 mB of lava in 250 ticks: " + melt);
        check(helper, melt.note().getContents() instanceof TranslatableContents note && note.getKey().equals("jei.nooktech.note.melting"),
                "its note says the power and that the electrode is not worn");
        check(helper, ProcessPages.ARC_FURNACE.liquids(), "the page has room for its liquid");
        helper.succeed();
    }

    /**
     * An Arc Furnace holding three buckets: Jade is told of its lava by name; it is a keeper - no explosion breaks it, a
     * bare hand gets it - and broken, its item keeps the lava, one to a stack; set down again, it holds it. The Recycler
     * takes no Arc Furnace, as it takes nothing that keeps a liquid.
     */
    static void furnaceKeeps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        ArcFurnaceBlockEntity machine = furnace(helper, pos);
        machine.primeLava(3_000);
        List<TankReadout.Tank> told = TankReadout.of(machine);
        check(helper, told != null && told.equals(List.of(new TankReadout.Tank(Fluids.LAVA, 3_000, ArcFurnaceBlockEntity.LAVA_TANK))), "Jade's bar: " + told);
        BlockState state = helper.getBlockState(pos);
        check(helper, state.getBlock().getExplosionResistance() >= ModBlocks.KEEPER_BLAST_RESISTANCE && !state.requiresCorrectToolForDrops(),
                "a keeper: " + state.getBlock().getExplosionResistance());
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2),
                item -> item.getItem().is(TecItems.ARC_FURNACE.get()));
        check(helper, drops.size() == 1, "it drops itself: " + drops.size());
        ItemStack dropped = drops.getFirst().getItem();
        int kept = dropped.getOrDefault(ModDataComponents.HELD_FLUIDS.get(), List.<SimpleFluidContent>of()).stream()
                .filter(held -> held.getFluid() == Fluids.LAVA).mapToInt(SimpleFluidContent::getAmount).sum();
        check(helper, kept == 3_000 && dropped.getMaxStackSize() == 1, "its item keeps its lava, one to a stack: " + kept);
        drops.getFirst().discard();
        helper.setBlock(pos, TecBlocks.ARC_FURNACE.get());
        ArcFurnaceBlockEntity again = helper.getBlockEntity(pos, ArcFurnaceBlockEntity.class);
        again.applyComponentsFromItemStack(dropped);
        check(helper, again.lavaStored() == 3_000, "set down again, it holds it: " + again.lavaStored());
        check(helper, RecyclingRecipe.of(new ItemStack(TecItems.ARC_FURNACE.get())) == null, "no Recycler's entry");
        helper.succeed();
    }

    /**
     * An Arc Furnace holding two buckets, a Lava Pipe set to pull at it, a Lava Tank at the pipe's other end: the lava
     * reaches the tank; the pipe glows and gives light while it runs, and is dark again a little after.
     */
    static void piped(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 2);
        BlockPos pipe = new BlockPos(2, 1, 2);
        ArcFurnaceBlockEntity machine = furnace(helper, source);
        machine.primeLava(2_000);
        LavaTankBlockEntity tank = tank(helper, new BlockPos(3, 1, 2));
        helper.setBlock(pipe, TecBlocks.LAVA_PIPE.get());
        check(helper, !helper.getBlockState(pipe).getValue(LavaPipeBlock.LIT) && helper.getBlockState(pipe).getLightEmission() == 0, "set down, it is dark");
        pulling(helper, pipe, Direction.WEST);
        boolean[] glowed = new boolean[1];
        helper.onEachTick(() -> {
            BlockState state = helper.getBlockState(pipe);
            glowed[0] |= state.getValue(LavaPipeBlock.LIT) && state.getLightEmission() == LavaPipeBlock.GLOW;
        });
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, tank.amount() == 2_000 && machine.lavaStored() == 0,
                        "the furnace's lava in the tank: " + tank.amount() + ", " + machine.lavaStored()))
                .thenExecute(() -> check(helper, glowed[0], "it glowed while the lava ran"))
                .thenIdle(LavaPipeBlockEntity.SHOW_FOR + 5)
                .thenExecute(() -> check(helper, !helper.getBlockState(pipe).getValue(LavaPipeBlock.LIT), "and is dark again a little after"))
                .thenSucceed();
    }

    /**
     * A Lava Pipe takes lava and no water; set beside another, the two join; beside Nookworks' Copper Pipe, neither joins
     * the other - a line of its own kind.
     */
    static void pipeOfItsOwn(GameTestHelper helper) {
        BlockPos first = new BlockPos(1, 1, 1);
        TecGameTests.place(helper, first, TecBlocks.LAVA_PIPE.get().defaultBlockState());
        TecGameTests.place(helper, first.east(), TecBlocks.LAVA_PIPE.get().defaultBlockState());
        TecGameTests.place(helper, first, helper.getBlockState(first));
        check(helper, helper.getBlockState(first).getValue(PipeBlock.EAST) && helper.getBlockState(first.east()).getValue(PipeBlock.WEST), "two Lava Pipes join");
        ResourceHandler<FluidResource> side = pipeAt(helper, first);
        check(helper, side != null && Move.insert(side, FluidResource.of(Fluids.WATER), 100) == 0, "it takes no water");
        check(helper, Move.insert(side, lava(), 100) == 100, "it takes lava");
        BlockPos alone = new BlockPos(1, 1, 4);
        TecGameTests.place(helper, alone, TecBlocks.LAVA_PIPE.get().defaultBlockState());
        TecGameTests.place(helper, alone.east(), ModBlocks.COPPER_PIPE.get().defaultBlockState());
        TecGameTests.place(helper, alone, helper.getBlockState(alone));
        check(helper, !helper.getBlockState(alone).getValue(PipeBlock.EAST) && !helper.getBlockState(alone.east()).getValue(PipeBlock.WEST),
                "a Lava Pipe and a Copper Pipe do not join");
        helper.succeed();
    }

    /** A cauldron of lava, a Lava Pipe set to pull at it, a Lava Tank beyond: the bucket in the cauldron reaches the tank. */
    static void cauldron(GameTestHelper helper) {
        BlockPos pot = new BlockPos(1, 1, 2);
        BlockPos pipe = new BlockPos(2, 1, 2);
        helper.setBlock(pot, Blocks.LAVA_CAULDRON);
        LavaTankBlockEntity tank = tank(helper, new BlockPos(3, 1, 2));
        helper.setBlock(pipe, TecBlocks.LAVA_PIPE.get());
        pulling(helper, pipe, Direction.WEST);
        helper.succeedWhen(() -> check(helper, tank.amount() == 1_000 && helper.getBlockState(pot).is(Blocks.CAULDRON),
                "the cauldron's bucket in the tank: " + tank.amount() + ", " + helper.getBlockState(pot)));
    }

    /**
     * One tank: 20,000 mB poured in, 16,000 taken; no water at all. Empty it is dark and Jade is told of nothing beside
     * its own line; holding lava its windows show it and it gives light.
     */
    static void capacity(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        LavaTankBlockEntity tank = tank(helper, pos);
        check(helper, helper.getBlockState(pos).getLightEmission() == 0 && List.of().equals(TankReadout.of(tank)), "empty, it is dark");
        check(helper, Move.insert(pipeAt(helper, pos), FluidResource.of(Fluids.WATER), 1_000) == 0, "it takes no water");
        int taken = Move.insert(pipeAt(helper, pos), lava(), 20_000);
        check(helper, taken == LavaTankBlockEntity.CAPACITY && tank.amount() == 16_000, "it takes 16,000 mB and no more: " + taken);
        BlockState state = helper.getBlockState(pos);
        check(helper, state.getValue(LavaTankBlock.LEVEL) == LavaTankBlock.STEPS && state.getLightEmission() == LavaTankBlock.GLOW,
                "full, its windows show it full and it gives light: " + state);
        check(helper, TankReadout.of(tank) == null, "holding lava, Jade reads it itself");
        check(helper, Move.extract(pipeAt(helper, pos), lava(), 15_990) == 15_990 && helper.getBlockState(pos).getValue(LavaTankBlock.LEVEL) == 1,
                "a drop left still shows");
        helper.succeed();
    }

    /**
     * Three tanks: 40,000 mB poured in at the top fill the bottom two and half the top; 20,000 drawn at the bottom empty
     * the top first. Jade says the three's whole, the top tank's comparator reads the column, and they drop their courses
     * where they meet; the top taken off, the one under it shows its own again.
     */
    static void column(GameTestHelper helper) {
        List<LavaTankBlockEntity> tanks = stack(helper, 3, 3, 3);
        check(helper, Move.insert(pipeAt(helper, new BlockPos(3, 3, 3)), lava(), 40_000) == 40_000, "the column takes 40,000 mB at its top");
        check(helper, tanks.get(0).amount() == 16_000 && tanks.get(1).amount() == 16_000 && tanks.get(2).amount() == 8_000,
                "filled from the bottom up: " + amounts(tanks));
        check(helper, Move.extract(pipeAt(helper, new BlockPos(3, 1, 3)), lava(), 20_000) == 20_000, "and gives 20,000 at its bottom");
        check(helper, tanks.get(0).amount() == 16_000 && tanks.get(1).amount() == 4_000 && tanks.get(2).amount() == 0,
                "drawn from the top down: " + amounts(tanks));
        int middle = helper.getBlockState(new BlockPos(3, 2, 3)).getValue(LavaTankBlock.LEVEL);
        int top = helper.getBlockState(new BlockPos(3, 3, 3)).getValue(LavaTankBlock.LEVEL);
        check(helper, middle == 3 && top == 1, "the windows show each tank's own, the top one just emptied the last of it: " + middle + ", " + top);
        List<Object> args = new ArrayList<>();
        String[] key = new String[1];
        tanks.get(2).readout(line -> {
            if (line.getContents() instanceof TranslatableContents translatable) {
                key[0] = translatable.getKey();
                args.addAll(List.of(translatable.getArgs()));
            }
        });
        check(helper, "gui.nooktech.lava_tank.column".equals(key[0]) && args.equals(List.of(3, TecText.number(20_000), TecText.number(48_000))),
                "Jade reads the column: " + key[0] + " " + args);
        int signal = tanks.get(2).comparatorSignal();
        check(helper, signal == 1 + 20_000 * 14 / 48_000, "the empty top tank's comparator reads the column: " + signal);
        BlockState bottom = helper.getBlockState(new BlockPos(3, 1, 3));
        BlockState between = helper.getBlockState(new BlockPos(3, 2, 3));
        BlockState highest = helper.getBlockState(new BlockPos(3, 3, 3));
        check(helper, bottom.getValue(LavaTankBlock.UP) && !bottom.getValue(LavaTankBlock.DOWN) && between.getValue(LavaTankBlock.UP)
                && between.getValue(LavaTankBlock.DOWN) && !highest.getValue(LavaTankBlock.UP) && highest.getValue(LavaTankBlock.DOWN), "joined where they meet");
        helper.setBlock(new BlockPos(3, 3, 3), Blocks.AIR);
        check(helper, !helper.getBlockState(new BlockPos(3, 2, 3)).getValue(LavaTankBlock.UP), "the top taken off, its course shows again");
        helper.succeed();
    }

    /**
     * Two full tanks, a comparator at the lower: an empty tank set on top makes the column a third emptier, and taken off
     * again full, though no lava moved - the comparator hears both. It kept its old reading until lava next moved: one
     * holding off the Arc Furnace that fills a full column never let it start again with a tank more to fill (the
     * self-review of 2026-12-27; Nookworks' own tank was mended the same way).
     */
    static void comparatorHears(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 1, 3);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, Blocks.COMPARATOR.defaultBlockState().setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, Direction.WEST));
        stack(helper, 3, 3, 2);
        check(helper, Move.insert(pipeAt(helper, new BlockPos(3, 1, 3)), lava(), 2 * LavaTankBlockEntity.CAPACITY) == 2 * LavaTankBlockEntity.CAPACITY,
                "the two tanks filled by a pipe");
        BlockPos top = new BlockPos(3, 3, 3);
        int third = 1 + 2 * LavaTankBlockEntity.CAPACITY * 14 / (3 * LavaTankBlockEntity.CAPACITY);
        helper.startSequence()
                .thenExecuteAfter(4, () -> check(helper, signal(helper, at) == 15, "two full tanks read 15: " + signal(helper, at)))
                .thenExecute(() -> helper.setBlock(top, TecBlocks.LAVA_TANK.get()))
                .thenExecuteAfter(4, () -> check(helper, signal(helper, at) == third,
                        "an empty tank set on top: the comparator reads " + third + ", not " + signal(helper, at)))
                .thenExecute(() -> helper.setBlock(top, Blocks.AIR))
                .thenExecuteAfter(4, () -> check(helper, signal(helper, at) == 15,
                        "the empty tank taken off: 15 again, not " + signal(helper, at)))
                .thenSucceed();
    }

    private static int signal(GameTestHelper helper, BlockPos comparator) {
        return helper.getBlockEntity(comparator, net.minecraft.world.level.block.entity.ComparatorBlockEntity.class).getOutputSignal();
    }

    /**
     * A tank set between two makes them one column, each keeping its own lava, and taken out again leaves two, what
     * was in it gone with it and nothing else moved. (A tick apart: a column works its tanks out once a game tick.)
     */
    static void between(GameTestHelper helper) {
        BlockPos low = new BlockPos(3, 1, 3);
        BlockPos mid = new BlockPos(3, 2, 3);
        BlockPos high = new BlockPos(3, 3, 3);
        LavaTankBlockEntity bottom = tank(helper, low);
        LavaTankBlockEntity top = tank(helper, high);
        check(helper, bottom.fill(6_000) == 6_000 && top.fill(9_000) == 9_000, "two tanks apart, each with its own lava");
        check(helper, pipeAt(helper, low).getAmountAsLong(0) == 6_000 && pipeAt(helper, high).getAmountAsLong(0) == 9_000
                && pipeAt(helper, low).getCapacityAsLong(0, lava()) == 16_000, "apart, a pipe at each sees its own");
        helper.runAfterDelay(1, () -> tank(helper, mid));
        helper.runAfterDelay(2, () -> {
            LavaTankBlockEntity middle = helper.getBlockEntity(mid, LavaTankBlockEntity.class);
            List<LavaTankBlockEntity> tanks = List.of(bottom, middle, top);
            check(helper, pipeAt(helper, low).getAmountAsLong(0) == 15_000 && pipeAt(helper, high).getCapacityAsLong(0, lava()) == 48_000,
                    "one set between them, a pipe at either sees one column of three: " + pipeAt(helper, low).getAmountAsLong(0));
            check(helper, bottom.amount() == 6_000 && middle.amount() == 0 && top.amount() == 9_000, "each keeps its own: " + amounts(tanks));
            check(helper, Move.insert(pipeAt(helper, high), lava(), 14_000) == 14_000 && bottom.amount() == 16_000 && middle.amount() == 4_000
                    && top.amount() == 9_000, "more lava fills it from the bottom up, under what the top one holds: " + amounts(tanks));
            check(helper, Move.extract(pipeAt(helper, low), lava(), 10_000) == 10_000 && top.amount() == 0 && middle.amount() == 3_000
                    && bottom.amount() == 16_000, "and it is drawn from the top down: " + amounts(tanks));
            helper.setBlock(mid, Blocks.AIR);
            check(helper, pipeAt(helper, low).getAmountAsLong(0) == 16_000 && pipeAt(helper, low).getCapacityAsLong(0, lava()) == 16_000
                    && pipeAt(helper, high).getAmountAsLong(0) == 0 && bottom.amount() == 16_000 && top.amount() == 0,
                    "the middle one taken out, they are two again and hold what they held: " + amounts(List.of(bottom, top)));
            helper.succeed();
        });
    }

    /**
     * Lava that only passes through a tank - in by one pipe and drawn at once by another - does not light it and darken
     * it each time: emptied, its windows keep the last of the lava, and it its light, for a pipe's SHOW_FOR ticks,
     * counted from the last time it was emptied.
     */
    static void passing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        LavaTankBlockEntity tank = tank(helper, pos);
        int start = 2; // set down, a tank looks once more at what it holds a moment later (its onLoad): after that
        helper.runAfterDelay(start, () -> {
            check(helper, Move.insert(pipeAt(helper, pos), lava(), 8_000) == 8_000 && helper.getBlockState(pos).getValue(LavaTankBlock.LEVEL) == 5,
                    "half full, its windows show it half full: " + helper.getBlockState(pos));
            check(helper, Move.extract(pipeAt(helper, pos), lava(), 8_000) == 8_000 && tank.amount() == 0 && lastOfIt(helper, pos),
                    "drawn dry at once, its windows drop to the last of it and it still gives light: " + helper.getBlockState(pos));
        });
        helper.runAfterDelay(start + 30, () -> {
            check(helper, lastOfIt(helper, pos), "30 ticks on it is lit yet: " + helper.getBlockState(pos));
            check(helper, Move.insert(pipeAt(helper, pos), lava(), 40) == 40 && Move.extract(pipeAt(helper, pos), lava(), 40) == 40
                    && lastOfIt(helper, pos), "a melt's 40 mB through it changes nothing to see: " + helper.getBlockState(pos));
        });
        helper.runAfterDelay(start + 30 + LavaPipeBlockEntity.SHOW_FOR - 5, () -> check(helper, lastOfIt(helper, pos),
                "it stays lit until a pipe's while after lava last passed, not after it first did: " + helper.getBlockState(pos)));
        helper.runAfterDelay(start + 30 + LavaPipeBlockEntity.SHOW_FOR + 5, () -> {
            BlockState state = helper.getBlockState(pos);
            check(helper, state.getValue(LavaTankBlock.LEVEL) == 0 && state.getLightEmission() == 0, "then it is dark: " + state);
            helper.succeed();
        });
    }

    /** Whether the tank at {@code pos}, empty, still shows the last of its lava and gives its light. */
    private static boolean lastOfIt(GameTestHelper helper, BlockPos pos) {
        BlockState state = helper.getBlockState(pos);
        return state.getValue(LavaTankBlock.LEVEL) == 1 && state.getLightEmission() == LavaTankBlock.GLOW;
    }

    /**
     * Two tanks, the lower full: a Lava Bucket used on the lower pours into the upper; an empty bucket draws it back from
     * the top; an empty column refuses an empty bucket, which stays as it was, and a full one a Lava Bucket.
     */
    static void buckets(GameTestHelper helper) {
        List<LavaTankBlockEntity> tanks = stack(helper, 3, 3, 2);
        tanks.get(0).fill(LavaTankBlockEntity.CAPACITY);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        use(helper, player, new ItemStack(Items.LAVA_BUCKET), new BlockPos(3, 1, 3));
        check(helper, player.getMainHandItem().is(Items.BUCKET) && tanks.get(1).amount() == 1_000, "poured into the upper: " + amounts(tanks));
        use(helper, player, player.getMainHandItem(), new BlockPos(3, 1, 3));
        check(helper, player.getMainHandItem().is(Items.LAVA_BUCKET) && tanks.get(1).amount() == 0
                && tanks.get(0).amount() == LavaTankBlockEntity.CAPACITY, "drawn back from the top: " + amounts(tanks));
        tanks.get(1).fill(LavaTankBlockEntity.CAPACITY - 500);
        use(helper, player, new ItemStack(Items.LAVA_BUCKET), new BlockPos(3, 2, 3));
        check(helper, player.getMainHandItem().is(Items.LAVA_BUCKET) && tanks.get(1).amount() == LavaTankBlockEntity.CAPACITY - 500,
                "no room for a whole bucket: the Lava Bucket stays as it was: " + amounts(tanks));
        LavaTankBlockEntity empty = tank(helper, new BlockPos(5, 1, 3));
        use(helper, player, new ItemStack(Items.BUCKET), new BlockPos(5, 1, 3));
        check(helper, player.getMainHandItem().is(Items.BUCKET) && empty.amount() == 0, "an empty tank leaves an empty bucket as it was");
        helper.succeed();
    }

    private static void use(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(pos);
        helper.getBlockState(pos).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    /**
     * Two tanks, 20,000 mB in them: the lower broken drops its item holding its own 16,000 mB, one to a stack, saying so;
     * set down again, it holds them; an empty one broken drops a plain item that stacks. No explosion breaks it, and the
     * Recycler takes none.
     */
    static void tankKeeps(GameTestHelper helper) {
        List<LavaTankBlockEntity> tanks = stack(helper, 3, 3, 2);
        Move.insert(pipeAt(helper, new BlockPos(3, 2, 3)), lava(), 20_000);
        BlockState state = helper.getBlockState(new BlockPos(3, 1, 3));
        check(helper, state.getBlock().getExplosionResistance() >= ModBlocks.KEEPER_BLAST_RESISTANCE && !state.requiresCorrectToolForDrops(), "a keeper");
        helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(3, 1, 3)), true);
        helper.runAfterDelay(2, () -> {
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2),
                    item -> item.getItem().is(TecItems.LAVA_TANK.get()));
            check(helper, drops.size() == 1, "it drops itself: " + drops.size());
            ItemStack dropped = drops.getFirst().getItem();
            SimpleFluidContent held = dropped.getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY);
            check(helper, held.getFluid() == Fluids.LAVA && held.getAmount() == 16_000 && dropped.getMaxStackSize() == 1,
                    "its item holds its 16,000 mB, one to a stack: " + held.getAmount());
            check(helper, tanks.get(1).amount() == 4_000, "the tank over it keeps its own: " + tanks.get(1).amount());
            List<String> lines = new ArrayList<>();
            dropped.getItem().appendHoverText(dropped, Item.TooltipContext.EMPTY, net.minecraft.world.item.component.TooltipDisplay.DEFAULT,
                    line -> lines.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : ""), net.minecraft.world.item.TooltipFlag.NORMAL);
            check(helper, lines.contains("tooltip.nooktech.lava_tank.holds") && lines.contains("tooltip.nooktech.lava_tank.keeps"),
                    "its tooltip says what it holds and that it keeps it: " + lines);
            drops.getFirst().discard();
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(new BlockPos(5, 1, 3));
            level.setBlockAndUpdate(at, TecBlocks.LAVA_TANK.get().defaultBlockState());
            LavaTankBlockEntity placed = (LavaTankBlockEntity) level.getBlockEntity(at);
            placed.applyComponentsFromItemStack(dropped);
            check(helper, placed.amount() == 16_000 && level.getBlockState(at).getValue(LavaTankBlock.LEVEL) == LavaTankBlock.STEPS,
                    "set down again, it holds them: " + placed.amount());
            helper.setBlock(new BlockPos(1, 1, 1), TecBlocks.LAVA_TANK.get());
            helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(1, 1, 1)), true);
            helper.runAfterDelay(2, () -> {
                List<ItemEntity> plain = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2),
                        item -> item.getItem().is(TecItems.LAVA_TANK.get()) && !item.getItem().has(ModDataComponents.FLUID_CONTENTS.get()));
                check(helper, plain.size() == 1 && plain.getFirst().getItem().getMaxStackSize() > 1, "an empty one drops a plain item: " + plain.size());
                check(helper, RecyclingRecipe.of(new ItemStack(TecItems.LAVA_TANK.get())) == null, "no Recycler's entry");
                helper.succeed();
            });
        });
    }

    /** A Nether Brick between two steel ingots: six Lava Pipes. Steel at the corners, Nether Bricks at the sides, glass in the middle: a Lava Tank. */
    static void recipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Item s = TecItems.STEEL_INGOT.get();
        CraftingInput row = CraftingInput.of(3, 1, List.of(new ItemStack(s), new ItemStack(Items.NETHER_BRICK), new ItemStack(s)));
        ItemStack pipes = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, row, level)
                .map(holder -> holder.value().assemble(row)).orElse(ItemStack.EMPTY);
        check(helper, pipes.is(TecItems.LAVA_PIPE.get()) && pipes.getCount() == 6, "two steel and a Nether Brick make six Lava Pipes: " + pipes);
        List<ItemStack> grid = new ArrayList<>();
        for (Item item : List.of(s, Items.NETHER_BRICKS, s, Items.NETHER_BRICKS, Items.GLASS, Items.NETHER_BRICKS, s, Items.NETHER_BRICKS, s)) {
            grid.add(new ItemStack(item));
        }
        CraftingInput square = CraftingInput.of(3, 3, grid);
        ItemStack made = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, square, level)
                .map(holder -> holder.value().assemble(square)).orElse(ItemStack.EMPTY);
        check(helper, made.is(TecItems.LAVA_TANK.get()) && made.getCount() == 1, "steel, Nether Bricks and glass make a Lava Tank: " + made);
        helper.succeed();
    }

    /** Every text of the lava line, in each of the eight languages; the Arc Furnace's page says in each that it melts stone. */
    static void texts(GameTestHelper helper) {
        List<String> keys = List.of("block.nooktech.lava_pipe", "block.nooktech.lava_tank", "gui.nooktech.tank.lava", "gui.nooktech.lava_tank",
                "gui.nooktech.lava_tank.empty", "gui.nooktech.lava_tank.column", "gui.nooktech.lava_tank.column.empty",
                "message.nooktech.lava_tank.too_little", "message.nooktech.lava_tank.no_room", "tooltip.nooktech.lava_tank.empty",
                "tooltip.nooktech.lava_tank.holds", "tooltip.nooktech.lava_tank.keeps", "gui.nooktech.hint.arc_furnace.0",
                "gui.nooktech.status.arc_furnace.tank_full.detail", "jei.nooktech.note.melting", "jei.nooktech.info.lava_pipe",
                "jei.nooktech.info.lava_tank", "gui.nooktech.generator.lava.hint", "jei.nooktech.info.generator_lava");
        for (String code : DataTests.LANGUAGES) {
            JsonObject lang = DataTests.read("/assets/nooktech/lang/" + code + ".json");
            for (String key : keys) {
                check(helper, lang.has(key) && !lang.get(key).getAsString().isBlank(), key + " in " + code);
            }
            String lava = lang.get("gui.nooktech.tank.lava").getAsString().toLowerCase(java.util.Locale.ROOT);
            check(helper, lang.get("jei.nooktech.info.arc_furnace").getAsString().toLowerCase(java.util.Locale.ROOT).contains(lava),
                    "the Arc Furnace's page in " + code + " says its lava (" + lava + ")");
        }
        helper.succeed();
    }

    /**
     * The Generator has its lava tank exactly where Nookworks has room on its screen for the bar - its
     * MachineLayout#generatorWithTank, there since the release after 1.16.2 - so on such a Nookworks the tests below run
     * what the tank does, and not the Generator left plain.
     */
    static void generatorRoom(GameTestHelper helper) {
        boolean room = java.util.Arrays.stream(MachineLayout.class.getMethods()).anyMatch(method -> method.getName().equals("generatorWithTank"));
        check(helper, GeneratorLava.offered() == room, "Nookworks has room for the bar: " + room + "; the Generator has its lava tank: " + GeneratorLava.offered());
        helper.succeed();
    }

    /**
     * A Generator takes four buckets of lava by pipe, no water, and gives none back. What is in its fuel slot is lit
     * first, then its own liquid fuel; with neither, a gulp of its lava - fifteen mB, twenty ticks a mB, as long as a Lava
     * Bucket in the slot burns for its thousand - and the gulp makes 800 FE a mB.
     */
    static void generatorBurns(GameTestHelper helper) {
        GeneratorBlockEntity lone = generator(helper, new BlockPos(1, 1, 1));
        if (plain(helper, lone)) {
            return;
        }
        ResourceHandler<FluidResource> side = pipeAt(helper, new BlockPos(1, 1, 1));
        check(helper, Move.insert(side, FluidResource.of(Fluids.WATER), 100) == 0, "it takes no water");
        check(helper, Move.insert(side, lava(), 5_000) == GeneratorLava.TANK && lavaIn(lone) == GeneratorLava.TANK,
                "it takes four buckets of lava by pipe and no more: " + lavaIn(lone));
        check(helper, Move.extract(side, lava(), 100) == 0 && lavaIn(lone) == GeneratorLava.TANK, "and gives none back to a pipe");
        Tanks.set(((GeneratorLava.Held) lone).nooktech$lavaTank(), Fluids.LAVA, GeneratorLava.GULP); // one gulp, to count what it makes
        GeneratorBlockEntity coal = generator(helper, new BlockPos(3, 1, 1));
        coal.setItem(0, new ItemStack(Items.COAL));
        Move.insert(coal.fluidHandler(), lava(), 1_000);
        GeneratorBlockEntity oil = generator(helper, new BlockPos(5, 1, 1));
        Move.insert(oil.fluidHandler(), FluidResource.of(OilFluids.SOURCE.get()), 1_000);
        Move.insert(oil.fluidHandler(), lava(), 1_000);
        helper.runAfterDelay(5, () -> {
            check(helper, coal.getItem(0).isEmpty() && lavaIn(coal) == 1_000, "a coal in its slot is lit first, its lava untouched: " + lavaIn(coal));
            check(helper, oil.fuelStored() == 1_000 - GeneratorBlockEntity.GULP && lavaIn(oil) == 1_000,
                    "its liquid fuel before its lava: " + oil.fuelStored() + ", " + lavaIn(oil));
            check(helper, lavaIn(lone) == 0 && lone.guiProgressMax() == GeneratorLava.GULP * GeneratorLava.TICKS_PER_MB,
                    "with neither, a gulp of lava, twenty ticks a mB: " + lavaIn(lone) + ", " + lone.guiProgressMax());
        });
        helper.runAfterDelay(GeneratorLava.GULP * GeneratorLava.TICKS_PER_MB + 20, () -> {
            check(helper, lone.energyStored() == GeneratorLava.GULP * GeneratorLava.FE_PER_MB, "the gulp made 800 FE a mB: " + lone.energyStored());
            helper.succeed();
        });
    }

    /** Under a velarium gear a gulp of lava lasts a twentieth as long and makes sixteen times the power a tick, as a coal does. */
    static void generatorGeared(GameTestHelper helper) {
        GeneratorBlockEntity generator = generator(helper, new BlockPos(1, 1, 1));
        if (plain(helper, generator)) {
            return;
        }
        generator.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        Move.insert(generator.fluidHandler(), lava(), 1_000);
        helper.runAfterDelay(4, () -> {
            int ticks = (int) Math.round(GeneratorLava.GULP * GeneratorLava.TICKS_PER_MB / Upgrades.generatorFuel(16));
            check(helper, ticks == 15 && generator.guiProgressMax() == ticks, "a gulp lasts a twentieth as long: " + generator.guiProgressMax());
            check(helper, generator.energyStored() >= 2 * 16 * GeneratorBlockEntity.FE_PER_TICK
                    && generator.energyStored() % (16 * GeneratorBlockEntity.FE_PER_TICK) == 0, "and makes sixteen times the power a tick: " + generator.energyStored());
            helper.succeed();
        });
    }

    /**
     * One fire from what burns in its slot to its lava, and from one gulp of lava to the next: Nookworks' Generator holds
     * its fire while something waits to be lit (its published 1.17.0), asking its tanks as a pipe sees them, so ours is
     * among them (GeneratorMixin's fluidHandler). On the jar 1.7.0 was built on, its light went out for a tick at each.
     * With nothing left it goes out.
     */
    static void generatorFireHolds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        GeneratorBlockEntity generator = generator(helper, pos);
        if (plain(helper, generator)) {
            return;
        }
        generator.setItem(0, new ItemStack(Items.BAMBOO)); // fifty ticks
        int lava = GeneratorLava.GULP + 1; // a whole gulp, then a last mB
        Tanks.set(((GeneratorLava.Held) generator).nooktech$lavaTank(), Fluids.LAVA, lava);
        List<String> seen = new ArrayList<>();
        helper.onEachTick(() -> {
            generator.energy().set(0); // all it makes is drawn off
            boolean lit = helper.getBlockState(pos).getValue(GeneratorBlock.LIT);
            String now = (lit ? "lit " : "dark ") + generator.guiStatus();
            if (seen.isEmpty() ? lit : !seen.getLast().equals(now)) {
                seen.add(now); // from the first tick it burns
            }
        });
        helper.runAfterDelay(50 + lava * GeneratorLava.TICKS_PER_MB + 30, () -> {
            check(helper, generator.getItem(0).isEmpty() && lavaIn(generator) == 0, "all of it is burned: " + lavaIn(generator));
            check(helper, seen.equals(List.of("lit RUNNING", "dark NO_FUEL")),
                    "one fire from the bamboo to the last of the lava, then out: " + seen);
            helper.succeed();
        });
    }

    /**
     * The Generator's screen has the tank's number, its row one tank of ours on the right of its own; its Liquids tab pours
     * a Lava Bucket into it and draws it back, Nookworks' own liquid fuel as before; a client's menu has the same numbers,
     * another machine's none; and Jade is told of the lava tank by name, of its own tank while that holds something.
     */
    static void generatorScreen(GameTestHelper helper) {
        GeneratorBlockEntity generator = generator(helper, new BlockPos(1, 1, 1));
        if (plain(helper, generator)) {
            return;
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(0, player.getInventory(), MachineLayout.GENERATOR, generator, MachineMenu.data(generator), generator);
        GeneratorLava.Shown shown = (GeneratorLava.Shown) menu;
        check(helper, shown.nooktech$lavaShown() && MachineLayout.GENERATOR.addOnTanks().size() == 1
                && MachineLayout.GENERATOR.addOnTanks().get(0).flow() == MachineLayout.Flow.IN, "one tank of ours in its row, pouring in");
        check(helper, menu.slots.stream().anyMatch(slot -> slot instanceof TabSlot && slot.mayPlace(new ItemStack(Items.LAVA_BUCKET))),
                "the menu's own Liquids tab is one that takes a Lava Bucket");
        GeneratorLava.Liquids liquids = new GeneratorLava.Liquids(new MachineLiquids(menu), menu);
        int own = MachineLayout.GENERATOR.tanks().size();
        check(helper, own == 1 && liquids.count() == 2 && liquids.lava(own) && !liquids.lava(0) && !liquids.makes(own), "two tanks in its Liquids tab, ours last");
        check(helper, liquids.takes(new ItemStack(Items.LAVA_BUCKET)) && liquids.takes(new ItemStack(ModOil.VEGETABLE_OIL_BUCKET.get()))
                && !liquids.takes(new ItemStack(Items.WATER_BUCKET)), "its bottom slot takes a Lava Bucket, and oil as before");
        check(helper, List.of(new TankReadout.Tank(Fluids.LAVA, 0, GeneratorLava.TANK)).equals(TankReadout.of(generator)),
                "Jade is told of its lava tank by name, empty too: " + TankReadout.of(generator));
        ItemStack emptied = liquids.pour(new ItemStack(Items.LAVA_BUCKET), false);
        check(helper, emptied.is(Items.BUCKET) && lavaIn(generator) == 1_000, "a Lava Bucket poured in: " + emptied);
        check(helper, shown.nooktech$lavaAmount() == 1_000 && liquids.drawable(own) && !liquids.drawable(0), "the screen is told what it holds");
        ItemStack filled = liquids.draw(own, new ItemStack(Items.BUCKET), false);
        check(helper, filled.is(Items.LAVA_BUCKET) && lavaIn(generator) == 0, "and drawn back: " + filled);
        ItemStack oil = liquids.pour(new ItemStack(ModOil.VEGETABLE_OIL_BUCKET.get()), false);
        check(helper, oil.is(Items.BUCKET) && generator.fuelStored() == 1_000 && lavaIn(generator) == 0, "Nookworks' own tank is worked as before");
        check(helper, List.of(new TankReadout.Tank(OilFluids.SOURCE.get(), 1_000, GeneratorBlockEntity.FUEL_TANK),
                new TankReadout.Tank(Fluids.LAVA, 0, GeneratorLava.TANK)).equals(TankReadout.of(generator)), "Jade: its oil, then its lava: " + TankReadout.of(generator));
        MachineMenu client = new MachineMenu(0, player.getInventory(), MachineLayout.GENERATOR, new SimpleContainer(MachineLayout.GENERATOR.slotCount()),
                new SimpleContainerData(MachineMenu.DATA_COUNT), null);
        check(helper, ((GeneratorLava.Shown) client).nooktech$lavaShown() && ((GeneratorLava.Shown) client).nooktech$lavaAmount() == 0
                && client.slots.size() == menu.slots.size(), "a client's menu has it too: " + client.slots.size() + " and " + menu.slots.size() + " slots");
        MachineMenu crusher = new MachineMenu(0, player.getInventory(), MachineLayout.CRUSHER, new SimpleContainer(MachineLayout.CRUSHER.slotCount()),
                new SimpleContainerData(MachineMenu.DATA_COUNT), null);
        check(helper, !((GeneratorLava.Shown) crusher).nooktech$lavaShown(), "another machine's has none");
        check(helper, dev.nooktech.compat.recipes.TecInfoPages.keys().contains("generator_lava"), "and its page in the recipe book says so");
        helper.succeed();
    }

    /**
     * A Generator holding two and a half buckets of lava: saved under our name and loaded again, it holds them; broken, its
     * item keeps them, one to a stack, and set down again it holds them; a save with none in it leaves none.
     */
    static void generatorKeeps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        GeneratorBlockEntity generator = generator(helper, pos);
        if (plain(helper, generator)) {
            return;
        }
        var registries = helper.getLevel().registryAccess();
        CompoundTag none = generator.saveWithoutMetadata(registries);
        check(helper, !none.contains("nooktech_lava"), "an empty tank saves nothing");
        Move.insert(generator.fluidHandler(), lava(), 2_500);
        CompoundTag saved = generator.saveWithoutMetadata(registries);
        check(helper, saved.contains("nooktech_lava"), "its lava is saved under our name");
        GeneratorBlockEntity loaded = generator(helper, new BlockPos(3, 1, 1));
        loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        check(helper, lavaIn(loaded) == 2_500, "loaded again, it holds it: " + lavaIn(loaded));
        loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, none));
        check(helper, lavaIn(loaded) == 0, "a save with none in it leaves none: " + lavaIn(loaded));
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2),
                item -> item.getItem().is(ModBlocks.GENERATOR.get().asItem()));
        check(helper, drops.size() == 1, "it drops itself: " + drops.size());
        ItemStack dropped = drops.getFirst().getItem();
        int kept = dropped.getOrDefault(ModDataComponents.HELD_FLUIDS.get(), List.<SimpleFluidContent>of()).stream()
                .filter(held -> held.getFluid() == Fluids.LAVA).mapToInt(SimpleFluidContent::getAmount).sum();
        check(helper, kept == 2_500 && dropped.getMaxStackSize() == 1, "its item keeps its lava, one to a stack: " + kept);
        drops.getFirst().discard();
        GeneratorBlockEntity again = generator(helper, pos);
        check(helper, lavaIn(again) == 0, "a new one holds none");
        again.applyComponentsFromItemStack(dropped);
        check(helper, lavaIn(again) == 2_500, "set down again, it holds it: " + lavaIn(again));
        helper.succeed();
    }

    /**
     * A Lava Tank holding two buckets, a Lava Pipe set to pull at it, a Generator at the pipe's other end: the pipe joins
     * the Generator, which shows its port there; the tank's lava reaches the Generator, which burns it.
     */
    static void generatorPiped(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 2);
        BlockPos pipe = new BlockPos(2, 1, 2);
        GeneratorBlockEntity generator = generator(helper, at);
        if (plain(helper, generator)) {
            return;
        }
        LavaTankBlockEntity tank = tank(helper, new BlockPos(3, 1, 2));
        tank.fill(2_000);
        TecGameTests.place(helper, pipe, TecBlocks.LAVA_PIPE.get().defaultBlockState());
        check(helper, helper.getBlockState(pipe).getValue(PipeBlock.WEST) && helper.getBlockState(pipe).getValue(PipeBlock.EAST),
                "the pipe joins the Generator and the tank");
        pulling(helper, pipe, Direction.EAST);
        helper.succeedWhen(() -> {
            check(helper, tank.amount() == 0 && lavaIn(generator) > 1_500 && generator.energyStored() > 0,
                    "the tank's lava in the Generator, burning: " + tank.amount() + ", " + lavaIn(generator) + ", " + generator.energyStored());
            check(helper, helper.getBlockState(at).getValue(PipePorts.PORTS.get(Direction.EAST)), "the Generator shows its port where the pipe joins");
        });
    }
}

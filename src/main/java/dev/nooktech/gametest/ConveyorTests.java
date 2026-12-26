package dev.nooktech.gametest;

import dev.nookworks.registry.ModBlocks;
import dev.nookworks.machine.ElectricFurnaceBlockEntity;
import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;
import static dev.nooktech.gametest.TecGameTests.testAlone;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.conveyor.BeltJoints;
import dev.nooktech.conveyor.BeltSlide;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.conveyor.LoadingArmBlockEntity;
import dev.nooktech.conveyor.LoadingArmBlock;
import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nooktech.kinetic.KineticHooks;
import dev.nooktech.kinetic.MotorDrive;
import dev.nooktech.kinetic.Motors;
import dev.nooktech.machine.TecText;
import dev.nooktech.hopper.LongHopperOutletBlock;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.hopper.OutletStatus;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.shaft.ShaftBlock;
import dev.nookworks.NookworksConfig;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Conveyor Belt on a Nookworks Motor: it hands what it carries into the chest at its end, one Motor runs a run round
 * its corners, a full chest backs it up and stops it, an idle run costs its Motor nothing, a slowed Motor keeps it
 * running without a stop between turns, its drums and gearboxes follow what is round it, a player it carries earns
 * its advancement, and an animal on it is carried while its Motor runs and no further once it stops. A run stopped
 * mid-carry - its Motor run dry, or held by redstone - goes on when its Motor can turn again, and a very slow Motor
 * starts one; what a full hopper at its end does not take waits on the belt; two runs set head-on stop what meets at
 * their seam; and a Long Hopper outlet setting things down onto a run counts what lies at the run's end. An empty hand's
 * click on a belt or a Loading Arm says over the hotbar what Jade shows of it. A comparator reads how full a belt is.
 */
final class ConveyorTests {
    static void register() {
        test("conveyor_belt_hands_into_the_chest_it_faces", 120, ConveyorTests::intoChest);
        test("conveyor_belt_jei_page_is_three_pages_in_their_order", ConveyorTests::jeiPages);
        test("conveyor_belt_waits_at_a_rail_and_fills_the_cart_that_comes", 240, ConveyorTests::railEnd);
        test("conveyor_belt_fills_a_chest_boat_at_its_end", 200, ConveyorTests::boatEnd);
        test("conveyor_belt_run_turns_its_corners_on_one_motor", 160, ConveyorTests::roundCorners);
        test("conveyor_belt_backs_up_and_stops_before_a_full_chest", 240, ConveyorTests::backsUp);
        test("conveyor_belt_idle_costs_its_motor_nothing", 120, ConveyorTests::idleCostsNothing);
        test("conveyor_belt_shows_its_drums_and_gearboxes", ConveyorTests::drumsAndGearboxes);
        test("conveyor_belt_stands_on_legs_to_the_ground_else_a_wall_or_a_ceiling", ConveyorTests::supports);
        test("conveyor_belt_has_a_gearbox_where_it_carries_onto_anothers_side", ConveyorTests::joints);
        test("conveyor_belt_drums_turn_while_it_runs_and_stand_where_they_stopped", 300, ConveyorTests::drumsTurn);
        test("conveyor_belt_runs_empty_while_its_motor_turns", 200, ConveyorTests::runsEmpty);
        test("conveyor_belt_carries_from_a_long_hopper_outlet_into_a_chest", 160, ConveyorTests::fromOutlet);
        testAlone("conveyor_belt_keeps_running_on_a_slowed_motor", 160, ConveyorTests::slowedMotor);
        test("conveyor_belt_ridden_running_earns_moving_walkway", 120, ConveyorTests::ridden);
        test("conveyor_belt_carries_an_animal_and_stops_with_its_motor", 200, ConveyorTests::animal);
        test("conveyor_belt_stopped_mid_carry_by_its_motor_run_dry_goes_on_when_powered", 300, ConveyorTests::ranDry);
        test("conveyor_belt_held_mid_carry_by_its_motors_redstone_goes_on_when_let_go", 300, ConveyorTests::heldByRedstone);
        testAlone("conveyor_belt_starts_backs_up_and_goes_on_on_a_very_slow_motor", 600, ConveyorTests::verySlowMotor);
        test("conveyor_belt_keeps_what_a_full_hopper_at_its_end_does_not_take", 240, ConveyorTests::fullHopper);
        test("conveyor_belt_runs_set_head_on_stop_what_meets_at_their_seam", 300, ConveyorTests::headOn);
        test("conveyor_belt_backed_up_keeps_a_long_hopper_outlet_from_setting_more_on_it", 500, ConveyorTests::outletBackedUp);
        test("conveyor_belt_lets_what_lies_on_it_despawn_as_anything_dropped", 100, ConveyorTests::despawns);
        test("conveyor_belt_textures_slid_between_ticks_are_their_own_frames_at_each_tick", ConveyorTests::slidFrames);
        test("conveyor_belt_slopes_are_chosen_as_set_down_and_join_their_run", ConveyorTests::slopesChosen);
        test("conveyor_belt_clicked_on_its_end_lays_the_next_of_its_run", ConveyorTests::layNext);
        test("conveyor_belts_side_by_side_turn_together", 120, ConveyorTests::sideBySide);
        test("conveyor_belt_carries_up_a_slope_into_a_chest", 240, ConveyorTests::upSlope);
        test("conveyor_belt_carries_down_a_slope_into_a_chest", 200, ConveyorTests::downSlope);
        test("conveyor_belt_set_down_by_hand_joins_the_belt_a_level_behind_it", ConveyorTests::byHandALevelApart);
        test("conveyor_belt_passes_under_a_machine_on_it_and_stands_it_on_posts", 200, ConveyorTests::machineOn);
        test("loading_arm_feeds_a_furnace_on_a_belt_what_it_smelts_and_lets_the_rest_by", 900, ConveyorTests::armFeeds);
        test("loading_arm_waits_on_a_machine_short_of_power_or_off_a_belt", 100, ConveyorTests::armWaits);
        test("loading_arm_picks_a_handful_as_big_as_its_machine_is_made_faster", 200, ConveyorTests::armHandful);
        test("conveyor_belt_gathers_what_backs_up_into_stacks", 300, ConveyorTests::gathers);
        test("conveyor_belt_takes_what_a_hopper_over_it_pushes_down", 200, ConveyorTests::hopperOver);
        test("conveyor_belt_takes_no_more_from_a_hopper_while_its_way_is_piled", 400, ConveyorTests::hopperHeldBack);
        test("conveyor_belt_stands_the_machines_that_go_on_it_and_not_sorters_or_planters", 60, ConveyorTests::whichStand);
        test("loading_arm_feeds_a_nookworks_crusher_on_a_belt", 600, ConveyorTests::armCrusher);
        test("loading_arm_on_a_recyclers_intake_reaches_down_to_its_belt", 1200, ConveyorTests::armRecycler);
        test("loading_arm_on_a_recycler_has_the_belt_hold_what_comes_while_it_swings", 2400, ConveyorTests::armRecyclerInARow);
        test("conveyor_belt_climbing_fills_a_chest_made_double_at_its_top", 400, ConveyorTests::climbIntoDoubleChest);
        test("loading_arm_feeds_a_planter_its_seeds_out_of_its_power", 600, ConveyorTests::armPlanter);
        test("loading_arm_on_a_machine_at_a_corner_picks_from_the_belt_feeding_it", 600, ConveyorTests::armAtCorner);
        test("conveyor_belt_takes_all_a_geared_crusher_over_a_long_run_hands_down", 400, ConveyorTests::gearedCrusherOver);
        test("loading_arm_feeds_a_wire_drawer_on_a_belt", 600, ConveyorTests::armWireDrawer);
        test("loading_arms_feeding_three_machines_of_one_run_earn_a_line_of_three", 400, ConveyorTests::armLineOfThree);
        test("loading_arm_feeds_an_auto_brewer_its_ingredient_and_its_potions_ride_on", 600, ConveyorTests::armBrewer);
        test("loading_arm_picks_as_many_as_an_electric_sifters_gear_speeds_it", 200, ConveyorTests::armSifterHandful);
        test("loading_arm_gives_back_what_its_machine_stops_taking", 400, ConveyorTests::armGivesBack);
        test("loading_arm_stands_only_on_a_belt_machine_bringing_its_stand", ConveyorTests::armStands);
        test("loading_arm_brass_is_nookworks_turned_brass_face_for_face", ConveyorTests::armBrass);
        test("conveyor_belt_slope_knees_are_spliced_where_they_join", ConveyorTests::kneesSpliced);
        test("loading_arm_item_stands_its_turret_and_funnel_on_one_plate", ConveyorTests::armItemPlate);
        testAlone("conveyor_belt_run_of_64_turns_and_65_stands", 200, ConveyorTests::runOf64);
        testAlone("conveyor_belt_run_too_long_in_rows_is_reckoned_once_a_part", 100, ConveyorTests::tooLongInRows);
        test("conveyor_belt_runs_up_to_1024_by_default_under_its_new_key", ConveyorTests::runDefault);
        test("conveyor_belt_leaves_an_arrow_flying", 60, ConveyorTests::arrowFlies);
        test("loading_arm_never_refeeds_on_a_run_driven_back", 900, ConveyorTests::armRunBack);
        test("conveyor_belt_clicked_says_its_status", 200, ConveyorTests::clickedSays);
        test("conveyor_belt_comparator_reads_what_lies_on_it", 300, ConveyorTests::comparatorReads);
    }

    /**
     * A comparator reads how full a belt is, as a Long Hopper outlet counts a pile: nothing on it, 0; a stack of
     * cobblestone, 4 (a quarter of the outlet's four stacks' worth: 1 + 14 x 1/4); a sword, a full stack of its kind, as
     * much again, 8; four stacks' worth 15, and more no more; taken off, 0 again - the comparator beside a belt nothing
     * turns told as what lies on it changes. Beside a running run's last belt, it lights while what is carried past lies
     * on that belt and goes dark once it is handed into the chest at the end.
     */
    static void comparatorReads(GameTestHelper helper) {
        BlockPos still = new BlockPos(2, 1, 1);
        place(helper, still, belt(Direction.EAST));
        BlockPos stillReader = new BlockPos(1, 1, 1);
        helper.setBlock(stillReader, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.EAST));
        run(helper, 2, 4, 4);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(5, 1, 4), ChestBlockEntity.class);
        BlockPos endReader = new BlockPos(4, 1, 5);
        helper.setBlock(endReader, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.NORTH));
        Vec3 on = new Vec3(2.5, ON_BELT, 1.5);
        List<ItemEntity> lying = new ArrayList<>();
        check(helper, readsOff(helper, still) == 0, "nothing on it reads 0: " + readsOff(helper, still));
        lying.add(lying(helper, new ItemStack(Items.COBBLESTONE, 64), on));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, output(helper, stillReader) == 4, "a stack of cobblestone reads 4: " + output(helper, stillReader)))
                .thenExecute(() -> {
                    check(helper, readsOff(helper, still) == 4, "as the belt says when asked: " + readsOff(helper, still));
                    lying.add(lying(helper, new ItemStack(Items.IRON_SWORD), on));
                })
                .thenWaitUntil(() -> check(helper, output(helper, stillReader) == 8, "a sword, a full stack of its kind, as much again: "
                        + output(helper, stillReader)))
                .thenExecute(() -> {
                    lying.add(lying(helper, new ItemStack(Items.COBBLESTONE, 64), on));
                    lying.add(lying(helper, new ItemStack(Items.COBBLESTONE, 64), on));
                })
                .thenWaitUntil(() -> check(helper, output(helper, stillReader) == 15, "four stacks' worth reads 15: " + output(helper, stillReader)))
                .thenExecute(() -> lying.add(lying(helper, new ItemStack(Items.DIRT, 64), on)))
                .thenExecuteAfter(10, () -> {
                    check(helper, output(helper, stillReader) == 15 && readsOff(helper, still) == 15, "more reads no more: " + readsOff(helper, still));
                    lying.forEach(ItemEntity::discard);
                })
                .thenWaitUntil(() -> check(helper, output(helper, stillReader) == 0, "taken off, it reads 0 again: " + output(helper, stillReader)))
                .thenExecute(() -> {
                    motor(helper, new BlockPos(2, 1, 3), Direction.SOUTH);
                    helper.spawnItem(Items.APPLE, new Vec3(2.5, ON_BELT, 4.5));
                })
                .thenWaitUntil(() -> check(helper, output(helper, endReader) == 1, "the apple carried onto the last belt lights the comparator beside it"))
                .thenWaitUntil(() -> check(helper, countIn(chest, Items.APPLE) == 1 && output(helper, endReader) == 0,
                        "handed into the chest, the comparator goes dark: " + output(helper, endReader)))
                .thenSucceed();
    }

    /** Belts carrying east along z = {@code z} from x = {@code from} to {@code to}, a chest past their end. */
    private static void run(GameTestHelper helper, int from, int to, int z) {
        for (int x = from; x <= to; x++) {
            place(helper, new BlockPos(x, 1, z), belt(Direction.EAST));
        }
        helper.setBlock(new BlockPos(to + 1, 1, z), Blocks.CHEST);
    }

    /** {@code stack} set lying at {@code at} (in the test's frame), still. */
    private static ItemEntity lying(GameTestHelper helper, ItemStack stack, Vec3 at) {
        Vec3 there = helper.absoluteVec(at);
        ItemEntity item = new ItemEntity(helper.getLevel(), there.x, there.y, there.z, stack, 0.0, 0.0, 0.0);
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    /** What a comparator reads off the block at {@code pos} when it asks. */
    private static int readsOff(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos), Direction.WEST);
    }

    /** What the comparator at {@code pos} puts out. */
    private static int output(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, ComparatorBlockEntity.class).getOutputSignal();
    }

    /**
     * The longest run the run tests set while they run: 64, the default until 2026-12-17, so that a run as long as it and
     * one a belt longer fit the arena. Set server-wide, so those tests run alone.
     */
    static final int TEST_RUN = 64;

    /**
     * A run too long laid in rows, its lanes side by side, is reckoned no more than once a part: a belt asking for the run
     * beside it is given the one already found, not walked again from itself and keyed as a run of its own - a run of
     * 1,025 laid in rows was looked at millions of times a tick (the CLI team's review of 2026-12-19). With the longest run
     * set to eight, one belt of 42 laid back and forth in seven lanes, each walk of it nine belts along the line, is
     * walked out at most once for every two of its belts (17 times; 65 before, more than once a belt); and it stands,
     * saying it is too long.
     */
    static void tooLongInRows(GameTestHelper helper) {
        int was = dev.nooktech.TecServerConfig.longestRun();
        TecGameTests.afterTest(helper, () -> dev.nooktech.TecServerConfig.LONGEST_RUN.set(was));
        dev.nooktech.TecServerConfig.LONGEST_RUN.set(8);
        for (int z = 0; z <= 6; z++) {
            boolean east = z % 2 == 0;
            for (int x = 1; x <= 6; x++) {
                boolean turn = z < 6 && x == (east ? 6 : 1);
                place(helper, new BlockPos(x, 1, z), belt(turn ? Direction.SOUTH : east ? Direction.EAST : Direction.WEST));
            }
        }
        ConveyorBeltBlockEntity middle = beltAt(helper, new BlockPos(3, 1, 3));
        check(helper, middle.run(helper.getLevel()).size() == 9, "the run is too long: its walk stops one past eight");
        dev.nooktech.kinetic.Kinetics.Net net = dev.nooktech.kinetic.Kinetics.netFor(helper.getLevel(), middle);
        check(helper, net.keyed() <= 21, "42 belts walked out once for every two of them at most, not again for each belt beside another: " + net.keyed());
        motor(helper, new BlockPos(0, 1, 3), Direction.EAST);
        ConveyorBeltBlockEntity driven = beltAt(helper, new BlockPos(1, 1, 3));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, readout(driven).equals("gui.nooktech.conveyor_belt.too_long")
                        && readout(middle).equals("gui.nooktech.conveyor_belt.too_long"),
                        "it stands, saying it is too long at its Motor and amid it: " + readout(driven) + ", " + readout(middle)))
                .thenExecute(() -> check(helper, !helper.getBlockState(new BlockPos(3, 1, 3)).getValue(ConveyorBeltBlock.RUNNING), "not running"))
                .thenSucceed();
    }

    /**
     * With the longest run set to {@link #TEST_RUN}, a run of exactly that many belts turns: an apple set on it goes into
     * the chest at its end, and it says nothing of being too long. One belt more and it stands, saying it is too long - a
     * run of 64 stood, its walk stopping at 64 and taking that for too many. The arena is seven blocks square, so the run
     * is a comb on two floors: a row west into the chest, columns north into it, and over them a floor of rows into a
     * column that comes down a slope onto it; the Motor at the lower column's side.
     */
    static void runOf64(GameTestHelper helper) {
        int was = dev.nooktech.TecServerConfig.longestRun();
        TecGameTests.afterTest(helper, () -> dev.nooktech.TecServerConfig.LONGEST_RUN.set(was));
        dev.nooktech.TecServerConfig.LONGEST_RUN.set(TEST_RUN);
        helper.setBlock(new BlockPos(0, 1, 0), Blocks.CHEST);
        for (int x = 1; x <= 6; x++) {
            place(helper, new BlockPos(x, 1, 0), belt(Direction.WEST));
        }
        for (int x = 2; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                place(helper, new BlockPos(x, 1, z), belt(Direction.NORTH));
            }
        }
        place(helper, new BlockPos(1, 1, 1), belt(Direction.NORTH));
        place(helper, new BlockPos(1, 1, 2), belt(Direction.NORTH).setValue(ConveyorBeltBlock.SLOPE, ConveyorBeltBlock.Slope.DOWN));
        for (int z = 3; z <= 6; z++) {
            place(helper, new BlockPos(1, 2, z), belt(Direction.NORTH));
            for (int x = 2; x <= 6; x++) {
                place(helper, new BlockPos(x, 2, z), belt(Direction.WEST));
            }
        }
        place(helper, new BlockPos(0, 2, 3), belt(Direction.EAST));
        place(helper, new BlockPos(0, 2, 4), belt(Direction.EAST));
        ConveyorBeltBlockEntity end = beltAt(helper, new BlockPos(1, 1, 0));
        int size = end.run(helper.getLevel()).size();
        check(helper, size == TEST_RUN, "the run is " + TEST_RUN + " belts: " + size);
        motor(helper, new BlockPos(0, 1, 1), Direction.EAST);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(0, 1, 0), ChestBlockEntity.class);
        helper.spawnItem(Items.APPLE, new Vec3(2.5, ON_BELT, 0.5));
        ItemEntity[] carrot = new ItemEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, countIn(chest, Items.APPLE) == 1, "a run of exactly 64 turns: the apple carried into the chest"))
                .thenExecute(() -> {
                    check(helper, !readout(end).contains("too_long"), "and it says nothing of being too long: " + readout(end));
                    place(helper, new BlockPos(0, 2, 5), belt(Direction.EAST));
                    int longer = end.run(helper.getLevel()).size();
                    check(helper, longer == TEST_RUN + 1, "one belt more, its walk finds one past " + TEST_RUN + ": " + longer);
                    carrot[0] = helper.spawnItem(Items.CARROT, new Vec3(2.5, ON_BELT, 0.5));
                })
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(new BlockPos(1, 1, 0)).getValue(ConveyorBeltBlock.RUNNING),
                        "a run of 65 stands"))
                .thenExecute(() -> check(helper, readout(end).equals("gui.nooktech.conveyor_belt.too_long"), "and says it is too long: " + readout(end)))
                .thenExecuteAfter(20, () -> check(helper, carrot[0].isAlive() && countIn(chest, Items.CARROT) == 0,
                        "what is set on it goes nowhere"))
                .thenSucceed();
    }

    /**
     * A run may be 1,024 belts by default, the most it may be (the user, 2026-12-17: 「初期値1024でいいよ。64とか意味わかんない」),
     * under the key beltsPerRun: longestRun, under which every server's file had 64 written, is gone from the setting, so
     * NeoForge drops it from those files and writes the new key's default.
     */
    static void runDefault(GameTestHelper helper) {
        var setting = dev.nooktech.TecServerConfig.LONGEST_RUN;
        check(helper, setting.getDefault() == 1024 && ConveyorBeltBlockEntity.RUN == 1024 && dev.nooktech.TecServerConfig.LONGEST_RUN_MOST == 1024,
                "1,024 by default and at most: " + setting.getDefault() + ", " + ConveyorBeltBlockEntity.RUN);
        check(helper, setting.getPath().equals(List.of("conveyorBelt", "beltsPerRun")), "under beltsPerRun: " + setting.getPath());
        check(helper, !dev.nooktech.TecServerConfig.SPEC.getValues().contains("conveyorBelt.longestRun"), "the old key gone from the setting");
        helper.succeed();
    }

    /**
     * An arrow loosed along a running belt, just over its top, flies on as it was loosed: a belt carries items, orbs and
     * what lives, not what flies over it (it was taken along the belt's middle as an item is, and dropped onto it).
     */
    static void arrowFlies(GameTestHelper helper) {
        for (int x = 0; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(0, 1, 2), Direction.SOUTH);
        Entity[] arrow = new Entity[1];
        double[] from = new double[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(1, 1, 3)).getValue(ConveyorBeltBlock.RUNNING), "the run turns"))
                .thenExecute(() -> {
                    arrow[0] = helper.spawn(EntityTypes.ARROW, new Vec3(0.5, ON_BELT + 0.1, 3.5));
                    arrow[0].setNoGravity(true);
                    arrow[0].setDeltaMovement(0.6, 0, 0);
                    from[0] = arrow[0].getX();
                })
                .thenExecuteAfter(3, () -> {
                    double went = arrow[0].getX() - from[0];
                    check(helper, went > 1.5 && arrow[0].getDeltaMovement().x > 0.5, "the arrow flies on as loosed: it went " + went
                            + " in 3 ticks, going " + arrow[0].getDeltaMovement());
                })
                .thenSucceed();
    }

    /**
     * An empty hand's click says over the hotbar what Jade shows (kinetic.StatusClick): a belt nothing turns, that it
     * stands and what would turn it; a Loading Arm set on no machine, where to set it; an empty belt its Motor runs, that
     * it runs with nothing on it and how fast, its two lines joined on one. A hand holding something is told nothing: the
     * click is the thing's - the off hand's too, the main hand empty: a Shaft held there is set on against a shaft clicked.
     * A totem there, which has no use on a block, leaves the click the belt's (StatusClick#handed): it did nothing at all.
     */
    static void clickedSays(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        Player player = listening(helper, said);
        BlockPos lone = new BlockPos(1, 1, 1);
        place(helper, lone, belt(Direction.EAST));
        BlockPos arm = new BlockPos(5, 1, 1);
        helper.setBlock(arm, TecBlocks.LOADING_ARM.get());
        BlockPos running = new BlockPos(2, 1, 4);
        place(helper, running, belt(Direction.EAST));
        place(helper, running.east(), belt(Direction.EAST));
        motor(helper, running.north(), Direction.SOUTH);

        helper.useBlock(lone, player);
        check(helper, said.size() == 1 && key(said.getLast()).equals("gui.nooktech.conveyor_belt.still"),
                "a belt nothing turns says so, and what would: " + said.stream().map(ConveyorTests::key).toList());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.useBlock(lone, player);
        helper.useBlock(arm, player);
        check(helper, said.size() == 1, "a hand holding something is told nothing: " + said.size());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockPos shaft = new BlockPos(5, 1, 5);
        helper.setBlock(shaft, TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(TecItems.SHAFT.get(), 2));
        useWithBothHands(helper, shaft, player, Direction.UP);
        check(helper, helper.getBlockState(shaft.above()).is(TecBlocks.SHAFT.get()) && player.getOffhandItem().getCount() == 1,
                "the main hand empty, a Shaft in the off hand is set on against the shaft clicked: " + helper.getBlockState(shaft.above()));
        check(helper, said.size() == 1, "and nothing is said: " + said.stream().map(ConveyorTests::key).toList());
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        useWithBothHands(helper, lone, player, Direction.UP);
        check(helper, said.size() == 2 && key(said.getLast()).equals("gui.nooktech.conveyor_belt.still"),
                "a totem in the off hand, the main hand empty, leaves the click the belt's: " + said.stream().map(ConveyorTests::key).toList());
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.useBlock(arm, player);
                    check(helper, said.size() == 3 && key(said.getLast()).equals("gui.nooktech.loading_arm.no_machine"),
                            "an arm on no machine says where it goes: " + key(said.getLast()));
                })
                .thenWaitUntil(() -> check(helper, readout(beltAt(helper, running)).equals("gui.nooktech.conveyor_belt.running_empty,"
                        + "gui.nooktech.conveyor_belt.speed"), "the empty belt runs with its Motor: " + readout(beltAt(helper, running))))
                .thenExecute(() -> {
                    helper.useBlock(running, player);
                    check(helper, said.size() == 4 && key(said.getLast()).equals("message.nooktech.status_lines")
                            && said.getLast().getContents() instanceof TranslatableContents both && both.getArgs().length == 2
                            && key((Component) both.getArgs()[0]).equals("gui.nooktech.conveyor_belt.running_empty")
                            && key((Component) both.getArgs()[1]).equals("gui.nooktech.conveyor_belt.speed"),
                            "a running belt says it runs and how fast, on one line: " + said.getLast().getString());
                })
                .thenSucceed();
    }

    /**
     * A click on the face {@code face} of the block at {@code pos} as the game makes it with both hands: the main hand's -
     * the block's use of what it holds, or of an empty hand, then what it holds used on the block - and, where that took
     * nothing, the off hand's (a block's empty-hand use is asked of the main hand only). The helper's useBlock tries the
     * main hand alone.
     */
    static void useWithBothHands(GameTestHelper helper, BlockPos pos, Player player, Direction face) {
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false);
        for (InteractionHand hand : InteractionHand.values()) {
            BlockState state = helper.getLevel().getBlockState(at);
            ItemStack stack = player.getItemInHand(hand);
            InteractionResult result = state.useItemOn(stack, helper.getLevel(), player, hand, hit);
            if (result instanceof InteractionResult.TryEmptyHandInteraction && hand == InteractionHand.MAIN_HAND) {
                result = state.useWithoutItem(helper.getLevel(), player, hit);
            }
            if (!result.consumesAction() && !stack.isEmpty()) {
                result = stack.useOn(new UseOnContext(player, hand, hit));
            }
            if (result.consumesAction()) {
                return;
            }
        }
    }

    /**
     * A player who keeps what it is told over the hotbar, in order - otherwise the helper's mock player, which is told
     * nothing: for what an empty hand's click says (kinetic.StatusClick) and a shift lever's throw tells.
     */
    static Player listening(GameTestHelper helper, List<Component> said) {
        return new Player(helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-mock-player")) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }

            @Override
            public boolean isClientAuthoritative() {
                return false;
            }

            @Override
            public void sendOverlayMessage(Component message) {
                said.add(message);
            }
        };
    }

    /**
     * A Loading Arm on an Electric Furnace over a run its Motor drives back: the stone the furnace makes of the cobblestone
     * in it drops onto the belt under it and rides back under the arm - which picks none of it up to feed in again, saying
     * its belt runs away from the machine - into the chest at the run's tail. It fed it back in, and smooth stone came
     * out. The Motor taken away, the run stands with nothing asking after it, and the arm waits again - the belt keeps its
     * way while it stands, and the arm read that as a run still going away from it.
     */
    static void armRunBack(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 3), Blocks.CHEST);
        for (int x = 1; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        Motors.setTurn(motor, MotorDrive.Turn.REVERSE);
        helper.setBlock(new BlockPos(4, 2, 3), ModBlocks.ELECTRIC_FURNACE.get());
        ElectricFurnaceBlockEntity furnace = helper.getBlockEntity(new BlockPos(4, 2, 3), ElectricFurnaceBlockEntity.class);
        furnace.energy().set(ElectricFurnaceBlockEntity.CAPACITY);
        furnace.setItem(ElectricFurnaceBlockEntity.INPUT, new ItemStack(Items.COBBLESTONE, 2));
        helper.setBlock(new BlockPos(4, 3, 3), TecBlocks.LOADING_ARM.get().defaultBlockState());
        LoadingArmBlockEntity arm = helper.getBlockEntity(new BlockPos(4, 3, 3), LoadingArmBlockEntity.class);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(0, 1, 3), ChestBlockEntity.class);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, beltAt(helper, new BlockPos(4, 1, 3)).speed() < 0, "reversed, its Motor drives the run back"))
                .thenWaitUntil(() -> check(helper, countIn(chest, Items.STONE) == 2, "the furnace's stone rides back into the chest at the run's tail: "
                        + countIn(chest, Items.STONE)))
                .thenExecute(() -> {
                    check(helper, countIn(chest, Items.SMOOTH_STONE) == 0 && furnace.getItem(ElectricFurnaceBlockEntity.INPUT).isEmpty(),
                            "none of it fed back in");
                    check(helper, readout(arm).equals("gui.nooktech.loading_arm.run_backward"), "the arm says its belt runs away from it: " + readout(arm));
                    check(helper, arm.held().isEmpty() && arm.swing() == LoadingArmBlockEntity.Swing.HOVER, "and holds nothing");
                    helper.setBlock(new BlockPos(1, 1, 2), Blocks.AIR);
                })
                .thenExecuteAfter(5, () -> {
                    check(helper, beltAt(helper, new BlockPos(4, 1, 3)).speed() < 0, "the run stands keeping its way");
                    check(helper, readout(arm).equals("gui.nooktech.loading_arm.waiting"), "its Motor gone, the arm waits again: " + readout(arm));
                })
                .thenSucceed();
    }

    /**
     * An Auto Brewer on a belt with an arm, its places open: the arm picks up the nether wart; while it carries it, every
     * place is closed, so the brewer takes it no more. The arm sets it back on the belt and goes back to hovering, and the
     * wart rides under the brewer into the chest - the belt never held up, the wart neither lost nor doubled.
     */
    /**
     * An arm stands on a machine a belt carries and on nothing else (a Spawn Egg Brewer, an Oil Press, a stone), drops as
     * its machine is taken from under it, and brings down to each Nookworks machine whose top is under the block's that
     * machine's own stand - none on one whose top is the block's.
     */
    static void armStands(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        BlockState arm = TecBlocks.LOADING_ARM.get().defaultBlockState();
        for (String name : List.of("spawn_egg_brewer", "oil_press", "noodle_maker", "rice_polisher")) {
            helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("nookworks", name)));
            check(helper, !arm.canSurvive(helper.getLevel(), helper.absolutePos(pos.above())), "no arm stands on the " + name);
        }
        helper.setBlock(pos, Blocks.STONE);
        check(helper, !arm.canSurvive(helper.getLevel(), helper.absolutePos(pos.above())), "none on a stone");
        Map<String, LoadingArmBlock.Stand> stands = Map.of("compressor", LoadingArmBlock.Stand.COMPRESSOR,
                "diesel_generator", LoadingArmBlock.Stand.DIESEL_GENERATOR, "printing_press", LoadingArmBlock.Stand.PRINTING_PRESS,
                "stirring_tank", LoadingArmBlock.Stand.STIRRING_TANK, "crusher", LoadingArmBlock.Stand.NONE,
                "electric_furnace", LoadingArmBlock.Stand.NONE);
        for (Map.Entry<String, LoadingArmBlock.Stand> entry : stands.entrySet()) {
            helper.setBlock(pos.above(), Blocks.AIR);
            helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("nookworks", entry.getKey())));
            check(helper, arm.canSurvive(helper.getLevel(), helper.absolutePos(pos.above())), "an arm stands on the " + entry.getKey());
            helper.setBlock(pos.above(), arm);
            check(helper, helper.getBlockState(pos.above()).getValue(LoadingArmBlock.STAND) == entry.getValue(),
                    "on the " + entry.getKey() + " it brings " + entry.getValue());
        }
        helper.setBlock(pos, Blocks.AIR);
        check(helper, helper.getBlockState(pos.above()).isAir(), "its machine taken from under it, it drops");
        helper.succeed();
    }

    static void armGivesBack(GameTestHelper helper) {
        dev.nooktech.brewing.AutoBrewerBlockEntity brewer = armOn(helper, TecBlocks.AUTO_BREWER.get().defaultBlockState(),
                dev.nooktech.brewing.AutoBrewerBlockEntity.class);
        LoadingArmBlockEntity arm = helper.getBlockEntity(new BlockPos(4, 3, 3), LoadingArmBlockEntity.class);
        helper.spawnItem(Items.NETHER_WART, new Vec3(1.5, ON_BELT, 3.5));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, !arm.held().isEmpty(), "the arm picks the wart up"))
                .thenExecute(() -> BrewerTests.closeFrom(brewer, 0))
                .thenWaitUntil(() -> {
                    ChestBlockEntity chest = endChest(helper);
                    check(helper, countIn(chest, Items.NETHER_WART) == 1, "the wart given back rides into the chest: " + countIn(chest, Items.NETHER_WART));
                    check(helper, arm.held().isEmpty() && arm.swing() == LoadingArmBlockEntity.Swing.HOVER, "the arm hovers, empty");
                    check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty()
                            && brewer.getItem(dev.nooktech.brewing.AutoBrewerBlockEntity.INGREDIENT).isEmpty(), "nothing left lying, nothing in the brewer");
                })
                .thenSucceed();
    }

    /**
     * A run of five belts east into a chest, its Motor at the first, {@code machine} on the fourth (full of power, if it
     * keeps any), a Loading Arm on it: the machine's block entity.
     */
    private static <T extends net.minecraft.world.level.block.entity.BlockEntity> T armOn(GameTestHelper helper, BlockState machine, Class<T> type) {
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.CHEST);
        for (int x = 1; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        helper.setBlock(new BlockPos(4, 2, 3), machine);
        T entity = helper.getBlockEntity(new BlockPos(4, 2, 3), type);
        if (entity instanceof dev.nookworks.machine.MachineBlockEntity powered) {
            powered.energy().set((int) powered.energy().getCapacityAsLong());
        }
        helper.setBlock(new BlockPos(4, 3, 3), TecBlocks.LOADING_ARM.get().defaultBlockState());
        return entity;
    }

    /** The chest at the run's end, and that nothing is left lying anywhere. */
    private static ChestBlockEntity endChest(GameTestHelper helper) {
        return helper.getBlockEntity(new BlockPos(6, 1, 3), ChestBlockEntity.class);
    }

    /**
     * What stands on a belt (ConveyorBeltBlock.BELT_MACHINES, the tag nooktech:belt_machines): Nookworks' Crusher and
     * Generator, the add-on's Wire Drawer, Electric Sifter and Auto Brewer stand on posts, and Nookworks' Planter since it
     * takes a speed gear (2026-11-14), an arm on it finding its machine; a sorter, the Chunk Loader and a battery do not,
     * and an arm set on the sorter wants a machine.
     */
    static void whichStand(GameTestHelper helper) {
        List<net.minecraft.world.level.block.Block> standing = List.of(ModBlocks.CRUSHER.get(), ModBlocks.GENERATOR.get(), TecBlocks.WIRE_DRAWER.get(),
                TecBlocks.ELECTRIC_SIFTER.get(), TecBlocks.AUTO_BREWER.get(), TecBlocks.PUMPKIN_CARVER.get());
        List<net.minecraft.world.level.block.Block> not = List.of(ModBlocks.ITEM_SORTER.get(), TecBlocks.CHUNK_LOADER.get(), TecBlocks.BATTERY.get());
        place(helper, new BlockPos(1, 1, 6), belt(Direction.SOUTH));
        helper.setBlock(new BlockPos(1, 2, 6), ModBlocks.PLANTER.get());
        helper.setBlock(new BlockPos(1, 3, 6), TecBlocks.LOADING_ARM.get().defaultBlockState());
        LoadingArmBlockEntity onPlanter = helper.getBlockEntity(new BlockPos(1, 3, 6), LoadingArmBlockEntity.class);
        for (int i = 0; i < standing.size(); i++) {
            place(helper, new BlockPos(1 + i, 1, 1), belt(Direction.SOUTH));
            helper.setBlock(new BlockPos(1 + i, 2, 1), standing.get(i));
        }
        for (int i = 0; i < not.size(); i++) {
            place(helper, new BlockPos(1 + i, 1, 4), belt(Direction.SOUTH));
            helper.setBlock(new BlockPos(1 + i, 2, 4), not.get(i));
        }
        helper.setBlock(new BlockPos(1, 3, 4), TecBlocks.LOADING_ARM.get().defaultBlockState());
        LoadingArmBlockEntity onSorter = helper.getBlockEntity(new BlockPos(1, 3, 4), LoadingArmBlockEntity.class);
        helper.runAfterDelay(3, () -> {
            for (int i = 0; i < standing.size(); i++) {
                check(helper, helper.getBlockState(new BlockPos(1 + i, 1, 1)).getValue(ConveyorBeltBlock.STAND),
                        standing.get(i).getName().getString() + " stands on the belt's posts");
            }
            for (int i = 0; i < not.size(); i++) {
                check(helper, !helper.getBlockState(new BlockPos(1 + i, 1, 4)).getValue(ConveyorBeltBlock.STAND),
                        not.get(i).getName().getString() + " does not stand on a belt");
            }
            check(helper, helper.getBlockState(new BlockPos(1, 1, 6)).getValue(ConveyorBeltBlock.STAND), "the Planter stands on the belt's posts");
            check(helper, !readout(onPlanter).equals("gui.nooktech.loading_arm.no_machine"), "an arm on the Planter has its machine: " + readout(onPlanter));
            check(helper, readout(onSorter).equals("gui.nooktech.loading_arm.no_machine"), "an arm on a sorter wants a machine: " + readout(onSorter));
            helper.succeed();
        });
    }

    /**
     * Nookworks' Crusher on a belt with an arm: the cobblestone is picked up and crushed, its gravel dropping onto the belt
     * and carried into the chest (not fed back for sand); the stick it has no use for rides under it. Nothing raw slips by,
     * nothing is made twice, nothing is left lying.
     */
    static void armCrusher(GameTestHelper helper) {
        armOn(helper, ModBlocks.CRUSHER.get().defaultBlockState(), dev.nookworks.machine.CrusherBlockEntity.class);
        helper.spawnItem(Items.COBBLESTONE, new Vec3(1.2, ON_BELT, 3.5)).setItem(new ItemStack(Items.COBBLESTONE, 3));
        helper.spawnItem(Items.STICK, new Vec3(1.8, ON_BELT, 3.5));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = endChest(helper);
            check(helper, countIn(chest, Items.GRAVEL) == 3 && countIn(chest, Items.STICK) == 1,
                    "three gravel and the stick: " + countIn(chest, Items.GRAVEL) + " gravel, " + countIn(chest, Items.STICK) + " stick");
            check(helper, countIn(chest, Items.COBBLESTONE) == 0 && countIn(chest, Items.SAND) == 0, "nothing raw by, nothing crushed twice");
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "and nothing left lying");
        });
    }

    /**
     * Nookworks' Recycler, two blocks high, on a belt with an arm on its intake (the user, 2026-11-23: 「自動化したくなるよね」):
     * the arm finds the body under the intake and the belt under the body, picks the iron chestplate off the belt a block
     * further down than over a single block, and drops it into the intake; its four scrap come out of the body's foot onto
     * the belt and ride into the chest with the stick it let by.
     */
    static void armRecycler(GameTestHelper helper) {
        recyclerWithArm(helper);
        helper.spawnItem(Items.IRON_CHESTPLATE, new Vec3(1.2, ON_BELT, 3.5));
        helper.spawnItem(Items.STICK, new Vec3(1.8, ON_BELT, 3.5));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = endChest(helper);
            int scrap = countIn(chest, dev.nookworks.registry.ModRecycling.SCRAP.get());
            check(helper, scrap == 4 && countIn(chest, Items.STICK) == 1, "four scrap and the stick: " + scrap + " scrap, "
                    + countIn(chest, Items.STICK) + " stick");
            check(helper, countIn(chest, Items.IRON_CHESTPLATE) == 0, "the chestplate taken in, not let by");
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "and nothing left lying");
        });
    }

    /**
     * A run of five belts east into a chest, its Motor at the first, Nookworks' Recycler on the fourth (full of power), a
     * Loading Arm on its intake: the arm reaching a block further down than over a single block.
     */
    private static void recyclerWithArm(GameTestHelper helper) {
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.CHEST);
        for (int x = 1; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        BlockState recycler = dev.nookworks.registry.ModRecycling.RECYCLER.get().defaultBlockState();
        helper.setBlock(new BlockPos(4, 2, 3), recycler);
        helper.setBlock(new BlockPos(4, 3, 3), recycler.setValue(dev.nookworks.recycling.RecyclerBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        dev.nookworks.recycling.RecyclerBlockEntity body = helper.getBlockEntity(new BlockPos(4, 2, 3), dev.nookworks.recycling.RecyclerBlockEntity.class);
        body.energy().set((int) body.energy().getCapacityAsLong());
        helper.setBlock(new BlockPos(4, 4, 3), TecBlocks.LOADING_ARM.get().defaultBlockState());
        check(helper, LoadingArmBlockEntity.depth(helper.getLevel(), helper.absolutePos(new BlockPos(4, 4, 3))) == 1,
                "on the intake, its belt a block further down");
    }

    /**
     * Two iron chestplates sent in a row toward the Recycler with an arm on its intake (the self-check of 2026-11-28: the
     * belt looked for an arm only over the Recycler's lower half, held nothing while the arm swung, and the second rode by
     * under it): the belt holds the second at its end while the arm swings, and both are taken in - eight scrap ride into
     * the chest, no chestplate.
     */
    static void armRecyclerInARow(GameTestHelper helper) {
        recyclerWithArm(helper);
        helper.spawnItem(Items.IRON_CHESTPLATE, new Vec3(1.2, ON_BELT, 3.5));
        helper.spawnItem(Items.IRON_CHESTPLATE, new Vec3(1.6, ON_BELT, 3.5));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = endChest(helper);
            int scrap = countIn(chest, dev.nookworks.registry.ModRecycling.SCRAP.get());
            check(helper, countIn(chest, Items.IRON_CHESTPLATE) == 0, "neither chestplate let by: " + countIn(chest, Items.IRON_CHESTPLATE));
            check(helper, scrap == 8, "both recycled, eight scrap: " + scrap);
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "and nothing left lying");
        });
    }

    /**
     * A flat belt and a climbing one east, its Motor at the first, a chest on the ledge at the climb's top (its exit, ahead
     * and a block up) with one place free: sixteen cobblestone go into it. A chest is set beside it, making it a double
     * chest - a change the climb's own neighbours never see - and sixty-four more come: all go into the double chest,
     * none left waiting at the climb's top for the half that was full (the self-check of 2026-11-28 asked whether what
     * the belt hands into there is looked up anew: it is, NeoForge letting go of a chest's handler as its kind changes,
     * and of any block entity's as it comes or goes).
     */
    static void climbIntoDoubleChest(GameTestHelper helper) {
        place(helper, new BlockPos(1, 1, 3), belt(Direction.EAST));
        place(helper, new BlockPos(2, 1, 3), belt(Direction.EAST).setValue(ConveyorBeltBlock.SLOPE, ConveyorBeltBlock.Slope.UP));
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
        BlockPos first = new BlockPos(3, 2, 3);
        BlockPos second = new BlockPos(3, 2, 4);
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.WEST);
        helper.setBlock(first, chest);
        ChestBlockEntity half = helper.getBlockEntity(first, ChestBlockEntity.class);
        for (int i = 1; i < half.getContainerSize(); i++) {
            half.setItem(i, new ItemStack(Items.DIRT, 64));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        lying(helper, new ItemStack(Items.COBBLESTONE, 16), new Vec3(1.5, ON_BELT, 3.5));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, countIn(half, Items.COBBLESTONE) == 16, "the first sixteen into the chest at the top: "
                        + countIn(half, Items.COBBLESTONE)))
                .thenExecute(() -> {
                    // set beside it as a player sets one: its own shape joins it, and the first chest's turns to it
                    helper.getLevel().setBlock(helper.absolutePos(second), chest.setValue(net.minecraft.world.level.block.ChestBlock.TYPE,
                            net.minecraft.world.level.block.state.properties.ChestType.LEFT), Block.UPDATE_ALL);
                    check(helper, helper.getBlockState(first).getValue(net.minecraft.world.level.block.ChestBlock.TYPE)
                            == net.minecraft.world.level.block.state.properties.ChestType.RIGHT, "a double chest now: " + helper.getBlockState(first));
                    lying(helper, new ItemStack(Items.COBBLESTONE, 64), new Vec3(1.5, ON_BELT, 3.5));
                })
                .thenWaitUntil(() -> {
                    int in = countIn(half, Items.COBBLESTONE) + countIn(helper.getBlockEntity(second, ChestBlockEntity.class), Items.COBBLESTONE);
                    check(helper, in == 80, "all eighty in the double chest: " + in);
                    check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "none left waiting at the top");
                })
                .thenSucceed();
    }

    /**
     * Nookworks' Planter on a belt with an arm (a machine of the belt's since its speed gear, 2026-11-14): the seeds are
     * picked up into it, each swing paid out of its own power; the stick rides on into the chest.
     */
    static void armPlanter(GameTestHelper helper) {
        dev.nookworks.machine.PlanterBlockEntity planter = armOn(helper, ModBlocks.PLANTER.get().defaultBlockState(),
                dev.nookworks.machine.PlanterBlockEntity.class);
        planter.energy().set(dev.nookworks.machine.PlanterBlockEntity.CAPACITY);
        helper.spawnItem(Items.WHEAT_SEEDS, new Vec3(1.2, ON_BELT, 3.5)).setItem(new ItemStack(Items.WHEAT_SEEDS, 3));
        helper.spawnItem(Items.STICK, new Vec3(1.8, ON_BELT, 3.5));
        helper.succeedWhen(() -> {
            int seeds = 0;
            for (int slot = 0; slot < planter.getContainerSize(); slot++) {
                seeds += planter.getItem(slot).is(Items.WHEAT_SEEDS) ? planter.getItem(slot).getCount() : 0;
            }
            check(helper, seeds == 3, "the three seeds in the Planter: " + seeds);
            check(helper, planter.energy().getAmountAsLong() == dev.nookworks.machine.PlanterBlockEntity.CAPACITY - 3L * LoadingArmBlockEntity.SWING_FE,
                    "each swing paid out of its power: " + planter.energy().getAmountAsLong());
            check(helper, countIn(endChest(helper), Items.STICK) == 1 && countIn(endChest(helper), Items.WHEAT_SEEDS) == 0, "the stick on into the chest");
        });
    }

    /**
     * Nookworks' Crusher with an arm on a corner of a run (the user, 2026-10-31: an arm there did nothing): the arm turns to
     * the belt feeding the corner from the side and picks the cobblestone off its end; the gravel and the stick go on round
     * the corner into the chest.
     */
    static void armAtCorner(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        for (int z = 3; z <= 5; z++) {
            place(helper, new BlockPos(4, 1, z), belt(Direction.SOUTH));
        }
        helper.setBlock(new BlockPos(4, 1, 6), Blocks.CHEST);
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        check(helper, helper.getBlockState(new BlockPos(4, 1, 3)).getValue(ConveyorBeltBlock.CORNER) != ConveyorBeltBlock.Corner.NONE,
                "the belt under the machine is a corner");
        helper.setBlock(new BlockPos(4, 2, 3), ModBlocks.CRUSHER.get());
        helper.getBlockEntity(new BlockPos(4, 2, 3), dev.nookworks.machine.CrusherBlockEntity.class).energy().set(10_000);
        helper.setBlock(new BlockPos(4, 3, 3), TecBlocks.LOADING_ARM.get().defaultBlockState());
        helper.spawnItem(Items.COBBLESTONE, new Vec3(1.2, ON_BELT, 3.5)).setItem(new ItemStack(Items.COBBLESTONE, 3));
        helper.spawnItem(Items.STICK, new Vec3(1.8, ON_BELT, 3.5));
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(new BlockPos(4, 3, 3)).getValue(LoadingArmBlock.FACING) == Direction.EAST,
                    "the arm turns to the belt feeding the corner");
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(4, 1, 6), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.GRAVEL) == 3 && countIn(chest, Items.STICK) == 1 && countIn(chest, Items.COBBLESTONE) == 0,
                    "three gravel and the stick round the corner, nothing raw by: " + countIn(chest, Items.GRAVEL) + " gravel");
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "and nothing left lying");
        });
    }

    /**
     * A Crusher geared with velarium over the first of thirteen belts winding round two corners into a chest (the user,
     * 2026-10-31: it said its output was blocked while its gravel streamed away): the belt takes all it hands down, the
     * run carrying it off - only what lies still on a run's way counts as piled there - so it never says so.
     */
    static void gearedCrusherOver(GameTestHelper helper) {
        for (int x = 1; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 1), belt(Direction.EAST));
        }
        for (int z = 1; z <= 4; z++) {
            place(helper, new BlockPos(5, 1, z), belt(Direction.SOUTH));
        }
        for (int x = 5; x >= 1; x--) {
            place(helper, new BlockPos(x, 1, 5), belt(Direction.WEST));
        }
        helper.setBlock(new BlockPos(0, 1, 5), Blocks.CHEST);
        motor(helper, new BlockPos(1, 1, 0), Direction.SOUTH);
        helper.setBlock(new BlockPos(1, 2, 1), ModBlocks.CRUSHER.get());
        var crusher = helper.getBlockEntity(new BlockPos(1, 2, 1), dev.nookworks.machine.CrusherBlockEntity.class);
        crusher.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        crusher.setItem(dev.nookworks.machine.CrusherBlockEntity.INPUT, new ItemStack(Items.COBBLESTONE, 64));
        int[] blocked = new int[1];
        helper.onEachTick(() -> {
            crusher.energy().set((int) crusher.energy().getCapacityAsLong());
            if (((dev.nooktech.mixin.MachineBlockEntityAccess) crusher).nooktech$status() == dev.nookworks.machine.MachineStatus.OUTPUT_BLOCKED) {
                blocked[0]++;
            }
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(0, 1, 5), ChestBlockEntity.class);
            check(helper, blocked[0] == 0, "the Crusher never says its output is blocked: " + blocked[0] + " ticks");
            check(helper, countIn(chest, Items.GRAVEL) >= 24, "its gravel streams into the chest: " + countIn(chest, Items.GRAVEL));
        });
    }

    /**
     * The add-on's Wire Drawer on a belt with an arm: two copper ingots in, eight copper wire into the chest; the two it
     * fed counted to the arm's owner (TecStats#ARM_FED).
     */
    static void armWireDrawer(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(4, 2, 3));
        armOn(helper, TecBlocks.WIRE_DRAWER.get().defaultBlockState(), dev.nooktech.drawing.WireDrawerBlockEntity.class);
        helper.getBlockEntity(new BlockPos(4, 3, 3), LoadingArmBlockEntity.class).setOwner(near.getUUID());
        helper.spawnItem(Items.COPPER_INGOT, new Vec3(1.5, ON_BELT, 3.5)).setItem(new ItemStack(Items.COPPER_INGOT, 2));
        helper.onEachTick(() -> {
            var drawer = helper.getBlockEntity(new BlockPos(4, 2, 3), dev.nooktech.drawing.WireDrawerBlockEntity.class);
            drawer.energy().set((int) drawer.energy().getCapacityAsLong());
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = endChest(helper);
            check(helper, countIn(chest, TecItems.COPPER_WIRE.get()) == 8 && countIn(chest, Items.COPPER_INGOT) == 0,
                    "eight copper wire, no ingot by: " + countIn(chest, TecItems.COPPER_WIRE.get()));
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "and nothing left lying");
            check(helper, TecGameTests.earned(helper, near, TecTriggers.ARM_FED), "the arm feeding its machine earns Pick and Place near it");
            check(helper, TecStats.value(near, TecStats.ARM_FED) == 2, "the two ingots fed, counted to the arm's owner: "
                    + TecStats.value(near, TecStats.ARM_FED));
        });
    }

    /**
     * Three Electric Furnaces along one run of belts, a Loading Arm on each picking raw iron off the belt before its own:
     * three machines of one run fed within a minute earn the line of three for the player near (TecTriggers#LINE_THREE).
     */
    static void armLineOfThree(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(3, 2, 3));
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.CHEST);
        for (int x = 0; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(0, 1, 2), Direction.SOUTH);
        for (int x = 1; x <= 5; x += 2) {
            helper.setBlock(new BlockPos(x, 2, 3), ModBlocks.ELECTRIC_FURNACE.get());
            helper.getBlockEntity(new BlockPos(x, 2, 3), ElectricFurnaceBlockEntity.class).energy().set(ElectricFurnaceBlockEntity.CAPACITY);
            helper.setBlock(new BlockPos(x, 3, 3), TecBlocks.LOADING_ARM.get().defaultBlockState());
            helper.spawnItem(Items.RAW_IRON, new Vec3(x - 0.5, ON_BELT, 3.5));
        }
        helper.succeedWhen(() -> check(helper, TecGameTests.earned(helper, near, TecTriggers.LINE_THREE),
                "three furnaces of one run fed by their arms: a line of three"));
    }

    /**
     * An Auto Brewer on a belt with an arm, three water bottles in it and its places over the first closed: the arm drops
     * the nether wart off the belt into its place 1 (the stick rides under), and the three awkward potions it brews drop
     * out of its foot onto the belt and ride into the chest - the brewer hands them down only once done.
     */
    static void armBrewer(GameTestHelper helper) {
        dev.nooktech.brewing.AutoBrewerBlockEntity brewer = armOn(helper, TecBlocks.AUTO_BREWER.get().defaultBlockState(),
                dev.nooktech.brewing.AutoBrewerBlockEntity.class);
        brewer.setPowerStep(4);
        BrewerTests.closeFrom(brewer, 1);
        for (int i = 0; i < dev.nooktech.brewing.AutoBrewerBlockEntity.BOTTLES; i++) {
            brewer.setItem(i, net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER));
        }
        helper.spawnItem(Items.NETHER_WART, new Vec3(1.5, ON_BELT, 3.5));
        helper.spawnItem(Items.STICK, new Vec3(1.2, ON_BELT, 3.5));
        helper.onEachTick(() -> brewer.energy().set((int) brewer.energy().getCapacityAsLong()));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = endChest(helper);
            check(helper, countIn(chest, Items.POTION) == 3 && countIn(chest, Items.STICK) == 1 && countIn(chest, Items.NETHER_WART) == 0,
                    "three potions and the stick: " + countIn(chest, Items.POTION));
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                var contents = chest.getItem(slot).get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                check(helper, !chest.getItem(slot).is(Items.POTION) || contents != null && contents.is(net.minecraft.world.item.alchemy.Potions.AWKWARD),
                        "awkward potions: " + chest.getItem(slot));
            }
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty() && brewer.getItem(dev.nooktech.brewing.AutoBrewerBlockEntity.INGREDIENT).isEmpty(),
                    "the wart used, nothing left lying");
        });
    }

    /** An Electric Sifter with a diamond gear (x4) on a belt: the arm picks four gravel at a time off a stack of ten. */
    static void armSifterHandful(GameTestHelper helper) {
        dev.nooktech.sifter.ElectricSifterBlockEntity sifter = armOn(helper, TecBlocks.ELECTRIC_SIFTER.get().defaultBlockState(),
                dev.nooktech.sifter.ElectricSifterBlockEntity.class);
        sifter.setItem(dev.nooktech.sifter.ElectricSifterBlockEntity.GEAR, new ItemStack(dev.nookworks.registry.ModItems.DIAMOND_SORTER_GEAR.get()));
        LoadingArmBlockEntity arm = helper.getBlockEntity(new BlockPos(4, 3, 3), LoadingArmBlockEntity.class);
        ItemEntity lying = helper.spawnItem(Items.GRAVEL, new Vec3(3.5, ON_BELT, 3.5));
        lying.setItem(new ItemStack(Items.GRAVEL, 10));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, !arm.held().isEmpty(), "it picks up"))
                .thenExecute(() -> check(helper, arm.held().getCount() == 4 && lying.getItem().getCount() == 6,
                        "four at a time with a diamond gear: " + arm.held().getCount() + ", left " + lying.getItem().getCount()))
                .thenSucceed();
    }

    /** Just over a belt's top a block up, where what is set on a belt is spawned. */
    private static final double ON_BELT = 1 + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05;

    /** A belt at {@code pos} carrying {@code facing}, its slope chosen as one set down there would be (not sneaking). */
    private static void setDown(GameTestHelper helper, BlockPos pos, Direction facing) {
        ConveyorBeltBlock.Slope slope = ConveyorBeltBlock.slopeFor(helper.getLevel(), helper.absolutePos(pos), facing);
        place(helper, pos, belt(facing).setValue(ConveyorBeltBlock.SLOPE, slope));
    }

    private static ConveyorBeltBlock.Slope slopeAt(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(ConveyorBeltBlock.SLOPE);
    }

    /**
     * A belt set down takes its slope from what is round it: facing a step it climbs, facing a chest it stays flat (to
     * hand in), facing a belt one higher it climbs, under and ahead of a belt carrying onto it it descends, with no room
     * over it it stays flat. A climb and a descent join their run - a flat belt, the climb, a flat belt a block up, the
     * descent, a flat belt - drummed only at the run's two ends; a turned or mirrored slope keeps its slope; its shape
     * reaches a block up at its high end. Standing still it says a flat belt of its run turns it, not a Motor at its side.
     */
    /**
     * A belt clicked with a belt on its top or front end lays its run's next (ConveyorBeltItem): flat ahead; after a climb
     * ahead and up, climbing on; after a descent ahead and down, descending on, or flat ahead with no room below; levelled
     * off when sneaking. Its side is not its end. The Wrench, sneaking, steps a belt's slope round, skipping a climb with no
     * room over it.
     */
    static void layNext(GameTestHelper helper) {
        var level = helper.getLevel();
        place(helper, new BlockPos(1, 1, 1), belt(Direction.EAST));
        BlockPos flat = helper.absolutePos(new BlockPos(1, 1, 1));
        check(helper, dev.nooktech.conveyor.ConveyorBeltItem.continued(level, flat, Direction.UP) != null
                && dev.nooktech.conveyor.ConveyorBeltItem.continued(level, flat, Direction.EAST) != null
                && dev.nooktech.conveyor.ConveyorBeltItem.continued(level, flat, Direction.NORTH) == null, "its top and front end, not its side");
        var next = dev.nooktech.conveyor.ConveyorBeltItem.next(level, flat, false);
        check(helper, next != null && next.pos().equals(flat.east()) && next.facing() == Direction.EAST
                && next.slope() == ConveyorBeltBlock.Slope.FLAT, "flat ahead: " + next);

        place(helper, new BlockPos(1, 1, 3), belt(Direction.EAST).setValue(ConveyorBeltBlock.SLOPE, ConveyorBeltBlock.Slope.UP));
        BlockPos climb = helper.absolutePos(new BlockPos(1, 1, 3));
        next = dev.nooktech.conveyor.ConveyorBeltItem.next(level, climb, false);
        check(helper, next != null && next.pos().equals(climb.east().above()) && next.slope() == ConveyorBeltBlock.Slope.UP, "climbing on: " + next);
        next = dev.nooktech.conveyor.ConveyorBeltItem.next(level, climb, true);
        check(helper, next != null && next.pos().equals(climb.east().above()) && next.slope() == ConveyorBeltBlock.Slope.FLAT, "levelled off: " + next);

        place(helper, new BlockPos(1, 2, 5), belt(Direction.EAST).setValue(ConveyorBeltBlock.SLOPE, ConveyorBeltBlock.Slope.DOWN));
        BlockPos descent = helper.absolutePos(new BlockPos(1, 2, 5));
        next = dev.nooktech.conveyor.ConveyorBeltItem.next(level, descent, false);
        check(helper, next != null && next.pos().equals(descent.east().below()) && next.slope() == ConveyorBeltBlock.Slope.DOWN, "descending on: " + next);
        helper.setBlock(new BlockPos(2, 1, 5), Blocks.STONE);
        next = dev.nooktech.conveyor.ConveyorBeltItem.next(level, descent, false);
        check(helper, next != null && next.pos().equals(descent.east()) && next.slope() == ConveyorBeltBlock.Slope.FLAT, "no room below, flat ahead: " + next);

        check(helper, ConveyorBeltBlock.nextSlope(level, flat, ConveyorBeltBlock.Slope.FLAT) == ConveyorBeltBlock.Slope.UP
                && ConveyorBeltBlock.nextSlope(level, flat, ConveyorBeltBlock.Slope.UP) == ConveyorBeltBlock.Slope.DOWN
                && ConveyorBeltBlock.nextSlope(level, flat, ConveyorBeltBlock.Slope.DOWN) == ConveyorBeltBlock.Slope.FLAT, "the Wrench's round");
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.STONE);
        check(helper, ConveyorBeltBlock.nextSlope(level, flat, ConveyorBeltBlock.Slope.FLAT) == ConveyorBeltBlock.Slope.FLAT, "no room, no climb");
        helper.succeed();
    }

    /**
     * Belts laid side by side turn together, their drums on one axle line (the user, 2026-11-05): a Motor at the first
     * runs the one beside it the same way, and one beside that laid the other way back against its laying. The preview's
     * warning: a belt that would face another head-on misfits; one in line with it does not.
     */
    static void sideBySide(GameTestHelper helper) {
        for (int x = 1; x <= 2; x++) {
            place(helper, new BlockPos(x, 1, 2), belt(Direction.EAST));
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
            place(helper, new BlockPos(x, 1, 4), belt(Direction.WEST));
        }
        motor(helper, new BlockPos(1, 1, 1), Direction.SOUTH);
        var level = helper.getLevel();
        place(helper, new BlockPos(1, 1, 6), belt(Direction.EAST));
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 6));
        check(helper, ConveyorBeltBlock.misfits(level, belt(Direction.WEST), at), "facing it head-on misfits");
        check(helper, !ConveyorBeltBlock.misfits(level, belt(Direction.EAST), at), "in line with it fits");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, beltAt(helper, new BlockPos(1, 1, 2)).speed() > 0, "the Motor's belt runs"))
                .thenWaitUntil(() -> check(helper, beltAt(helper, new BlockPos(2, 1, 3)).speed() > 0, "the one beside it runs the same way"))
                .thenWaitUntil(() -> check(helper, beltAt(helper, new BlockPos(2, 1, 4)).speed() < 0, "one laid the other way runs back"))
                .thenSucceed();
    }

    static void slopesChosen(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.STONE);
        setDown(helper, new BlockPos(2, 1, 1), Direction.EAST);
        check(helper, slopeAt(helper, new BlockPos(2, 1, 1)) == ConveyorBeltBlock.Slope.UP, "facing a step, it climbs");
        helper.setBlock(new BlockPos(5, 1, 1), Blocks.CHEST);
        setDown(helper, new BlockPos(4, 1, 1), Direction.EAST);
        check(helper, slopeAt(helper, new BlockPos(4, 1, 1)) == ConveyorBeltBlock.Slope.FLAT, "facing a chest, it stays flat");
        helper.setBlock(new BlockPos(2, 1, 5), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 2, 5), Blocks.STONE);
        setDown(helper, new BlockPos(1, 1, 5), Direction.EAST);
        check(helper, slopeAt(helper, new BlockPos(1, 1, 5)) == ConveyorBeltBlock.Slope.FLAT, "with no room over it, flat");

        setDown(helper, new BlockPos(1, 1, 3), Direction.EAST);
        place(helper, new BlockPos(3, 2, 3), belt(Direction.EAST));
        setDown(helper, new BlockPos(2, 1, 3), Direction.EAST);
        check(helper, slopeAt(helper, new BlockPos(2, 1, 3)) == ConveyorBeltBlock.Slope.UP, "facing a belt one higher, it climbs");
        setDown(helper, new BlockPos(4, 1, 3), Direction.EAST);
        check(helper, slopeAt(helper, new BlockPos(4, 1, 3)) == ConveyorBeltBlock.Slope.DOWN, "under and ahead of a belt, it descends");
        setDown(helper, new BlockPos(5, 1, 3), Direction.EAST);
        BlockState low = helper.getBlockState(new BlockPos(1, 1, 3));
        BlockState up = helper.getBlockState(new BlockPos(2, 1, 3));
        BlockState top = helper.getBlockState(new BlockPos(3, 2, 3));
        BlockState down = helper.getBlockState(new BlockPos(4, 1, 3));
        BlockState end = helper.getBlockState(new BlockPos(5, 1, 3));
        check(helper, low.getValue(ConveyorBeltBlock.TAIL) && !low.getValue(ConveyorBeltBlock.HEAD), "the first belt is drummed behind only");
        check(helper, !up.getValue(ConveyorBeltBlock.TAIL) && !up.getValue(ConveyorBeltBlock.HEAD), "the climb not at all");
        check(helper, !top.getValue(ConveyorBeltBlock.TAIL) && !top.getValue(ConveyorBeltBlock.HEAD), "the belt a block up not at all");
        check(helper, !down.getValue(ConveyorBeltBlock.TAIL) && !down.getValue(ConveyorBeltBlock.HEAD), "the descent not at all");
        check(helper, end.getValue(ConveyorBeltBlock.HEAD) && !end.getValue(ConveyorBeltBlock.TAIL), "the last one ahead only");
        int run = beltAt(helper, new BlockPos(1, 1, 3)).run(helper.getLevel()).size();
        check(helper, run == 5, "one run over the climb and the descent: " + run);
        check(helper, up.rotate(Rotation.CLOCKWISE_90).getValue(ConveyorBeltBlock.SLOPE) == ConveyorBeltBlock.Slope.UP
                && up.mirror(Mirror.FRONT_BACK).getValue(ConveyorBeltBlock.SLOPE) == ConveyorBeltBlock.Slope.UP, "turned or mirrored, it still climbs");
        double high = up.getShape(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 3))).max(Direction.Axis.Y);
        check(helper, high > 1 && high < 1 + ConveyorBeltBlock.HEIGHT / 16.0, "its shape reaches a block up, under the line of its top: " + high);
        // standing still, a slope says a flat belt of its run turns it - quietly, and as a warning with a Motor at its side
        List<Component> said = new ArrayList<>();
        beltAt(helper, new BlockPos(2, 1, 3)).readout(said::add);
        check(helper, said.size() == 1 && key(said.getFirst()).equals("gui.nooktech.conveyor_belt.still_slope")
                && said.getFirst().getStyle().getColor().getValue() == TecText.QUIET, "a slope standing still says what turns it: " + said);
        motor(helper, new BlockPos(2, 1, 2), Direction.SOUTH);
        said.clear();
        beltAt(helper, new BlockPos(2, 1, 3)).readout(said::add);
        check(helper, said.size() == 1 && key(said.getFirst()).equals("gui.nooktech.conveyor_belt.still_slope")
                && said.getFirst().getStyle().getColor().getValue() == TecText.WARN, "with a Motor at its side, as a warning: " + said);
        helper.succeed();
    }

    /**
     * Up two slopes into a chest: a flat belt, two climbs each set against a step, a flat belt two blocks up facing a
     * chest, one Motor at the start - the stack is carried up from one climb onto the next and into the chest. Stopped
     * on a slope (its Motor taken away: run dry, it goes on idling a moment with its coil lit, and the run with it), it
     * stays where it is, not sliding back down.
     */
    static void upSlope(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 2, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.CHEST);
        setDown(helper, new BlockPos(1, 1, 3), Direction.EAST);
        setDown(helper, new BlockPos(2, 1, 3), Direction.EAST);
        setDown(helper, new BlockPos(3, 2, 3), Direction.EAST);
        setDown(helper, new BlockPos(4, 3, 3), Direction.EAST);
        check(helper, slopeAt(helper, new BlockPos(2, 1, 3)) == ConveyorBeltBlock.Slope.UP
                && slopeAt(helper, new BlockPos(3, 2, 3)) == ConveyorBeltBlock.Slope.UP, "the belts against the steps climb");
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        ItemEntity item = helper.spawnItem(Items.COBBLESTONE, new Vec3(1.5, ON_BELT, 3.5));
        item.setItem(new ItemStack(Items.COBBLESTONE, 16));
        double[] held = new double[2];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, item.getX() > helper.absoluteVec(new Vec3(2.4, 0, 0)).x(), "carried onto the slope"))
                .thenExecute(() -> helper.setBlock(new BlockPos(1, 1, 2), Blocks.AIR))
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(new BlockPos(2, 1, 3)).getValue(ConveyorBeltBlock.RUNNING),
                        "its Motor taken away, the slope stops"))
                .thenExecute(() -> {
                    held[0] = item.getX();
                    held[1] = item.getY();
                })
                .thenExecuteAfter(20, () -> {
                    check(helper, item.isAlive() && item.getX() >= held[0] - 0.01 && item.getY() >= held[1] - 0.15,
                            "stopped on the slope, it does not slide back: " + (item.getX() - held[0]) + ", " + (item.getY() - held[1]));
                    motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
                })
                .thenWaitUntil(() -> {
                    ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(5, 3, 3), ChestBlockEntity.class);
                    check(helper, countIn(chest, Items.COBBLESTONE) == 16, "carried up into the chest: " + countIn(chest, Items.COBBLESTONE));
                    check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "and nothing left lying");
                })
                .thenSucceed();
    }

    /**
     * Down a slope into a chest: a flat belt on a block, a descent set below and ahead of it, a flat belt facing a chest,
     * one Motor at the top - the stack is carried down the slope, never falling through it, into the chest.
     */
    static void downSlope(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.CHEST);
        setDown(helper, new BlockPos(1, 2, 3), Direction.EAST);
        setDown(helper, new BlockPos(2, 1, 3), Direction.EAST);
        setDown(helper, new BlockPos(3, 1, 3), Direction.EAST);
        check(helper, slopeAt(helper, new BlockPos(2, 1, 3)) == ConveyorBeltBlock.Slope.DOWN, "the belt under the first descends");
        motor(helper, new BlockPos(1, 2, 2), Direction.SOUTH);
        ItemEntity item = helper.spawnItem(Items.COBBLESTONE, new Vec3(1.5, 2.4, 3.5));
        item.setItem(new ItemStack(Items.COBBLESTONE, 16));
        double floor = helper.absolutePos(new BlockPos(2, 1, 3)).getY() + ConveyorBeltBlock.HEIGHT / 16.0 - 0.01;
        boolean[] fell = {false};
        helper.onEachTick(() -> fell[0] |= item.isAlive() && item.getY() < floor);
        helper.succeedWhen(() -> {
            check(helper, !fell[0], "it never fell through the slope");
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(4, 1, 3), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.COBBLESTONE) == 16, "carried down into the chest: " + countIn(chest, Items.COBBLESTONE));
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "and nothing left lying");
        });
    }

    /**
     * A belt set down at {@code pos} as a player's hand or /setblock sets one: its slope chosen and its drums worked out
     * from what is round it while {@code pos} is still empty, then set - not shaped again once it stands, as
     * {@link TecGameTests#place} shapes it.
     */
    private static void setDownByHand(GameTestHelper helper, BlockPos pos, Direction facing) {
        BlockPos at = helper.absolutePos(pos);
        check(helper, helper.getLevel().getBlockState(at).isAir(), "nothing at " + pos + " before it is set down");
        ConveyorBeltBlock.Slope slope = ConveyorBeltBlock.slopeFor(helper.getLevel(), at, facing);
        BlockState shaped = Block.updateFromNeighbourShapes(belt(facing).setValue(ConveyorBeltBlock.SLOPE, slope), helper.getLevel(), at);
        helper.getLevel().setBlock(at, shaped, Block.UPDATE_ALL);
    }

    /**
     * Belts set down by hand, each joined to the belt behind it a level apart - which no shape update tells it of: up a
     * staircase of two climbs, each against its step, nothing after them, the joint between the climbs is not drummed
     * (the upper climb's tail stood drummed under it, a pillow block and hub poking out below the rails) and the stair
     * only at its foot and its top; a flat belt set at the top of a climb takes from it undrummed; and a descent set below
     * and ahead of a flat belt on a ledge, nothing after it, takes from the belt above undrummed.
     */
    static void byHandALevelApart(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 2, 1), Blocks.STONE);
        setDownByHand(helper, new BlockPos(1, 1, 1), Direction.EAST);
        setDownByHand(helper, new BlockPos(2, 1, 1), Direction.EAST);
        setDownByHand(helper, new BlockPos(3, 2, 1), Direction.EAST);
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.STONE);
        setDownByHand(helper, new BlockPos(1, 1, 3), Direction.EAST);
        setDownByHand(helper, new BlockPos(2, 2, 3), Direction.EAST);
        helper.setBlock(new BlockPos(1, 1, 5), Blocks.STONE);
        setDownByHand(helper, new BlockPos(1, 2, 5), Direction.EAST);
        setDownByHand(helper, new BlockPos(2, 1, 5), Direction.EAST);
        List<String> wrong = new ArrayList<>();
        Object[][] expected = {
                // where, its slope, drummed at its head, drummed at its tail, what it is
                {new BlockPos(1, 1, 1), ConveyorBeltBlock.Slope.FLAT, false, true, "the staircase's foot"},
                {new BlockPos(2, 1, 1), ConveyorBeltBlock.Slope.UP, false, false, "the lower climb"},
                {new BlockPos(3, 2, 1), ConveyorBeltBlock.Slope.UP, true, false, "the upper climb"},
                {new BlockPos(1, 1, 3), ConveyorBeltBlock.Slope.UP, false, true, "the climb under a flat belt"},
                {new BlockPos(2, 2, 3), ConveyorBeltBlock.Slope.FLAT, true, false, "the flat belt at the top of the climb"},
                {new BlockPos(1, 2, 5), ConveyorBeltBlock.Slope.FLAT, false, true, "the flat belt on the ledge"},
                {new BlockPos(2, 1, 5), ConveyorBeltBlock.Slope.DOWN, true, false, "the descent below and ahead of it"}};
        for (Object[] belt : expected) {
            BlockState state = helper.getBlockState((BlockPos) belt[0]);
            if (state.getValue(ConveyorBeltBlock.SLOPE) != belt[1] || state.getValue(ConveyorBeltBlock.HEAD) != (boolean) belt[2]
                    || state.getValue(ConveyorBeltBlock.TAIL) != (boolean) belt[3]) {
                wrong.add(belt[4] + " is " + state.getValue(ConveyorBeltBlock.SLOPE) + " head " + state.getValue(ConveyorBeltBlock.HEAD)
                        + " tail " + state.getValue(ConveyorBeltBlock.TAIL) + ", not " + belt[1] + " head " + belt[2] + " tail " + belt[3]);
            }
        }
        check(helper, wrong.isEmpty(), String.join("; ", wrong));
        int run = beltAt(helper, new BlockPos(1, 1, 1)).run(helper.getLevel()).size();
        check(helper, run == 3, "the staircase is one run: " + run);
        helper.succeed();
    }

    /**
     * What lies on a belt despawns as anything dropped does, its time up (the user, 2026-12-20: a line out of balance or
     * backed up loses what it cannot handle sooner or later, so five minutes will do): given no more time, it is gone
     * with the item lying beside the belt. Each is given two seconds to live in place of five minutes; a belt that gave
     * its cargo more time at the end of it, as belts did until then, would keep its one.
     */
    static void despawns(GameTestHelper helper) {
        place(helper, new BlockPos(1, 1, 3), belt(Direction.EAST));
        ItemEntity on = helper.spawnItem(Items.COBBLESTONE, new Vec3(1.5, ON_BELT, 3.5));
        ItemEntity off = helper.spawnItem(Items.COBBLESTONE, new Vec3(4.5, 1.1, 1.5));
        on.lifespan = 40;
        off.lifespan = 40;
        helper.runAfterDelay(20, () -> check(helper, on.isAlive() && off.isAlive(), "both lie there while their time runs"));
        helper.runAfterDelay(60, () -> {
            check(helper, !off.isAlive(), "the item beside the belt is gone, its time up");
            check(helper, !on.isAlive(), "and the item on the belt with it");
            helper.succeed();
        });
    }

    /**
     * The moving textures the client slides on between two ticks (BeltSlide, client.BeltSurface): each motion's belt,
     * corner and drum, drawn from its first frame alone, is at every whole tick the frame the texture has there - so the
     * slide shows nothing the frames do not - and comes to the next tick's frame as the tick ends. The frames are the art
     * four times finer, each of its pixels a whole block of them; a motion drawn as a still smear is left as it was.
     */
    static void slidFrames(GameTestHelper helper) {
        int size = BeltSlide.SIZE;
        List<String> belts = BeltSlide.motionNames(BeltSlide.Kind.BELT.texture);
        int slidOnes = 0;
        for (BeltSlide.Kind kind : BeltSlide.Kind.values()) {
            List<String> names = BeltSlide.motionNames(kind.texture);
            check(helper, names.size() == BeltSlide.MOTIONS, kind + " has a texture for every motion");
            for (int index = 0; index < names.size(); index++) {
                String name = names.get(index);
                java.awt.image.BufferedImage strip = beltTexture(name);
                check(helper, strip != null, name + " is there");
                boolean animated = ConveyorTests.class.getResource("/assets/nooktech/textures/block/" + name + ".png.mcmeta") != null;
                if (!animated) {
                    check(helper, strip.getWidth() == 16 && strip.getHeight() == 16, name + " stands still, one frame of sixteen pixels");
                    continue;
                }
                slidOnes++;
                check(helper, strip.getWidth() == size && strip.getHeight() % size == 0 && strip.getHeight() > size,
                        name + " has frames " + size + " pixels a side, one under another: " + strip.getWidth() + "x" + strip.getHeight());
                int frames = strip.getHeight() / size;
                int[] own = frame(strip, 0);
                for (int at = 0; at < own.length; at++) {
                    int block = at / size / BeltSlide.FINE * BeltSlide.FINE * size + at % size / BeltSlide.FINE * BeltSlide.FINE;
                    check(helper, own[at] == own[block], name + " is its art drawn finer, each pixel a whole block");
                }
                int[] base = own;
                if (kind == BeltSlide.Kind.CORNER) {
                    java.awt.image.BufferedImage belt = beltTexture(belts.get(index));
                    check(helper, belt != null && belt.getWidth() == size, name + " has its belt's texture at the same motion");
                    base = frame(belt, 0);
                }
                int places = BeltSlide.places(kind);
                int step = BeltSlide.step(kind, index) * BeltSlide.FINE;
                check(helper, (long) frames * step % places == 0, name + " comes round to its first frame after its last");
                int[] drawn = new int[size * size];
                for (int tick = 0; tick < frames; tick++) {
                    int slid = BeltSlide.slid(kind, index, tick, 0.0F);
                    check(helper, slid == tick * step % places, name + " has slid a tick's way each tick");
                    BeltSlide.draw(kind, BeltSlide.back(index), slid, base, kind == BeltSlide.Kind.CORNER ? own : null, drawn);
                    check(helper, java.util.Arrays.equals(drawn, frame(strip, tick)), name + " slid to tick " + tick + " is its frame there");
                    check(helper, BeltSlide.slid(kind, index, tick, 1.0F) == BeltSlide.slid(kind, index, tick + 1, 0.0F),
                            name + " comes to the next tick's place as the tick ends");
                    int half = BeltSlide.slid(kind, index, tick, 0.5F);
                    check(helper, Math.floorMod(half - slid, places) == step / 2, name + " is half a tick's way on, half a tick in");
                }
                // a tick far on, or before the clock's start, is no further round than its place in the period
                for (long far : new long[] {1_000_000_007L, 5_000_000_011L, -3L, -1_000_000_007L}) {
                    check(helper, BeltSlide.slid(kind, index, far, 0.0F) == Math.floorMod(Math.floorMod(far, (long) frames) * step, (long) places),
                            name + " keeps its place at tick " + far);
                }
            }
        }
        check(helper, slidOnes == 28, "the belt and its corner slide at five speeds each way, the drum at four: " + slidOnes);
        // a picture of four flat quarters, halved: each quarter's colour, where it was
        int[] quarters = new int[16];
        int[] colours = {0xFF385638, 0xFF101010, 0xFFC0A080, 0xFF2040FF};
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                quarters[y * 4 + x] = colours[y / 2 * 2 + x / 2];
            }
        }
        int[] means = new int[4];
        for (int i = 0; i < 4; i++) {
            means[i] = net.minecraft.util.ARGB.meanLinear(colours[i], colours[i], colours[i], colours[i]);
        }
        check(helper, java.util.Arrays.equals(BeltSlide.halved(quarters, 4), means), "a picture's quarters halved are its four colours, each in its place");
        helper.succeed();
    }

    private static java.awt.image.BufferedImage beltTexture(String name) {
        try (java.io.InputStream in = ConveyorTests.class.getResourceAsStream("/assets/nooktech/textures/block/" + name + ".png")) {
            return in == null ? null : javax.imageio.ImageIO.read(in);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /** The frame {@code index} of a strip of frames one under another, row after row. */
    private static int[] frame(java.awt.image.BufferedImage strip, int index) {
        int size = BeltSlide.SIZE;
        return strip.getRGB(0, index * size, size, size, null, 0, size);
    }

    /**
     * What holds a belt up follows what is round it (ConveyorSupports): legs to the floor, braced; over nothing, a bracket
     * to a wall beside it, else hanger rods to a ceiling, else nothing; legs reaching down to a slab or a belt below,
     * each side to what is under it (turned with the belt).
     */
    static void supports(GameTestHelper helper) {
        java.util.function.Function<BlockPos, List<String>> of = pos ->
                dev.nooktech.conveyor.ConveyorSupports.of(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos));
        BlockPos floor = new BlockPos(1, 1, 1);
        place(helper, floor, belt(Direction.NORTH));
        List<String> onFloor = of.apply(floor);
        check(helper, onFloor.containsAll(List.of("body_left_leg0", "body_right_leg0", "body_brace0", "head_left_leg0",
                "head_right_leg0", "tail_left_leg0", "tail_right_leg0")) && onFloor.size() == 7,
                "a lone belt on the floor stands on its legs, braced, its drummed ends on theirs: " + onFloor);
        BlockPos byWall = new BlockPos(3, 4, 1);
        helper.setBlock(byWall.west(), Blocks.STONE);
        place(helper, byWall, belt(Direction.NORTH));
        check(helper, of.apply(byWall).equals(List.of("body_left_bracket")),
                "over nothing, a wall at its left: a bracket there, nothing at its right: " + of.apply(byWall));
        BlockPos underCeiling = new BlockPos(5, 4, 4);
        helper.setBlock(underCeiling.above(), Blocks.STONE);
        place(helper, underCeiling, belt(Direction.NORTH));
        check(helper, of.apply(underCeiling).equals(List.of("body_left_hanger", "body_right_hanger")),
                "over nothing with no wall, under a ceiling: hanger rods: " + of.apply(underCeiling));
        helper.setBlock(underCeiling.above(), Blocks.AIR);
        check(helper, of.apply(underCeiling).isEmpty(), "with nothing round it: the frame alone");
        BlockPos onSlab = new BlockPos(1, 4, 5);
        helper.setBlock(onSlab.below(), Blocks.STONE_SLAB);
        place(helper, onSlab, belt(Direction.NORTH));
        check(helper, of.apply(onSlab).contains("body_left_leg8") && of.apply(onSlab).contains("body_brace8"),
                "over a slab: legs down half a block to it: " + of.apply(onSlab));
        BlockPos onBelt = new BlockPos(3, 2, 5);
        place(helper, onBelt.below(), belt(Direction.EAST));
        place(helper, onBelt, belt(Direction.NORTH));
        check(helper, of.apply(onBelt).contains("body_left_leg6") && of.apply(onBelt).contains("body_right_leg6"),
                "over another belt: legs down to its top: " + of.apply(onBelt));
        // a stair under a belt carrying east, its tall half north: the belt's left (north) legs stand on it, its right
        // ones go on down to its low half
        BlockPos onStair = new BlockPos(5, 2, 1);
        helper.setBlock(onStair.below(), Blocks.STONE_STAIRS.defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.NORTH));
        place(helper, onStair, belt(Direction.EAST));
        List<String> stair = of.apply(onStair);
        check(helper, stair.contains("body_left_leg0") && stair.contains("body_right_leg8") && stair.contains("body_brace0"),
                "over a stair, each side to what is under it, turned with the belt: " + stair);
        helper.succeed();
    }

    /**
     * A belt that carries onto another's side turns with it, and a gearbox on each of its rails there shows it (the user,
     * 2026-12-12: 「なぜか動くんだ。どこにもつながってないのに」): where it is of the other's run, by a drummed end - a
     * Sorting Tunnel's too, a corner's on its outer rail only, one gearbox between two belts side by side. None where its
     * belt runs on into the next, in line or round a corner, nor where nothing carries on.
     */
    static void joints(GameTestHelper helper) {
        java.util.function.Function<BlockPos, List<String>> of = pos ->
                BeltJoints.of(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos));
        List<String> both = List.of(BeltJoints.LEFT, BeltJoints.RIGHT);
        // a line north along x 4, and a belt carrying east onto its side
        BlockPos line = new BlockPos(4, 2, 3);
        for (int z = 1; z <= 5; z++) {
            place(helper, line.atY(2).north(line.getZ() - z), belt(Direction.NORTH));
        }
        BlockPos onto = line.west();
        place(helper, onto, belt(Direction.EAST));
        check(helper, of.apply(onto).equals(both), "onto a belt's side: a gearbox on each rail: " + of.apply(onto));
        check(helper, helper.getBlockEntity(line, ConveyorBeltBlockEntity.class).runPositions(helper.getLevel()).contains(helper.absolutePos(onto)),
                "the belt with the gearboxes is of the run it carries onto");
        for (int z = 1; z <= 5; z++) {
            check(helper, of.apply(new BlockPos(4, 2, z)).isEmpty(), "the line itself, in line and at its end, has none");
        }
        // a second beside it, at its left (north): between them the left one's alone
        place(helper, onto.north(), belt(Direction.EAST));
        check(helper, of.apply(onto.north()).equals(both) && of.apply(onto).equals(List.of(BeltJoints.RIGHT)),
                "two side by side: one gearbox between them: " + of.apply(onto.north()) + ", " + of.apply(onto));
        helper.setBlock(onto.north(), Blocks.AIR);
        // carrying the other way, away from the line: none, nor is it of its run
        place(helper, onto, belt(Direction.WEST));
        check(helper, of.apply(onto).isEmpty(), "carrying away from it: none");
        // a Sorting Tunnel at the end of a line carrying onto it
        place(helper, onto, TecBlocks.SORTING_TUNNEL.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        check(helper, of.apply(onto).equals(both), "a tunnel carrying onto it: " + of.apply(onto));
        // a corner carrying onto it, fed from its right (south): its outer rail, the left, only
        place(helper, onto, belt(Direction.EAST));
        place(helper, onto.south(), belt(Direction.NORTH));
        check(helper, helper.getBlockState(onto).getValue(ConveyorBeltBlock.CORNER) == ConveyorBeltBlock.Corner.RIGHT
                && of.apply(onto).equals(List.of(BeltJoints.LEFT)), "a corner: its outer rail: " + of.apply(onto));
        check(helper, of.apply(onto.south()).isEmpty(), "a belt running on round a corner has none: " + of.apply(onto.south()));
        // head-on, and into a chest
        BlockPos alone = new BlockPos(1, 2, 1);
        place(helper, alone, belt(Direction.NORTH));
        check(helper, of.apply(alone).isEmpty(), "a lone belt has none");
        place(helper, alone.north(), belt(Direction.SOUTH));
        check(helper, of.apply(alone).isEmpty(), "two head-on have none");
        helper.setBlock(alone.north(), Blocks.CHEST);
        check(helper, of.apply(alone).isEmpty(), "into a chest has none");
        helper.succeed();
    }

    private static BlockState belt(Direction facing) {
        return TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, facing);
    }

    /** A Motor at {@code pos} with its shaft into {@code facing}, charged full. */
    private static MotorBlockEntity motor(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, facing));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        return motor;
    }

    /**
     * A player standing on a belt its Motor runs - the player on it is what the run is turned for - is carried along, and
     * earns Moving Walkway (TecTriggers.did); standing on a belt that stands still earns nothing.
     */
    static void ridden(GameTestHelper helper) {
        for (int x = 1; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.snapTo(helper.absoluteVec(new Vec3(1.5, 1 + ConveyorBeltBlock.HEIGHT / 16.0, 3.5)));
        helper.runAfterDelay(20, () -> {
            check(helper, !TecGameTests.earned(helper, player, TecTriggers.BELT_RIDDEN), "a belt with no Motor carries nobody");
            motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        });
        helper.succeedWhen(() -> check(helper, TecGameTests.earned(helper, player, TecTriggers.BELT_RIDDEN),
                "carried along a running belt: Moving Walkway is earned"));
    }

    /**
     * An animal stood on a belt its Motor runs is carried along it, as an item is (it is what the run is turned for); the
     * Motor run dry, the belt stops a turn later and carries it no further.
     */
    static void animal(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        MotorBlockEntity motor = motor(helper, new BlockPos(0, 1, 2), Direction.SOUTH);
        var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(0.5, ON_BELT, 3.5));
        double start = pig.getX();
        BlockPos watched = new BlockPos(2, 1, 3);
        double[] stood = new double[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, pig.getX() > start + 1.5, "the pig should be carried along the running belt: "
                        + (pig.getX() - start)))
                .thenExecute(() -> motor.energy().set(0))
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(watched).getValue(ConveyorBeltBlock.RUNNING),
                        "its Motor run dry, the belt should stop"))
                .thenIdle(5)
                .thenExecute(() -> stood[0] = pig.getX())
                .thenExecuteAfter(20, () -> check(helper, Math.abs(pig.getX() - stood[0]) < 0.02,
                        "stopped, it carries the pig no further: " + (pig.getX() - stood[0])))
                .thenSucceed();
    }

    private static ConveyorBeltBlockEntity beltAt(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, ConveyorBeltBlockEntity.class);
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents t ? t.getKey() : text.getString();
    }

    private static String readout(dev.nookworks.machine.Readout belt) {
        List<String> keys = new ArrayList<>();
        belt.readout(line -> keys.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString()));
        return String.join(",", keys);
    }

    /** Three belts east into a chest, a Motor at the first one's side: a stack set on the first goes into the chest. */
    /**
     * A rail past the belt's end with no cart on it: what it carries waits at its end, none set off onto the rail (as
     * Nookworks' machines since its f1227370, MachineIO#railAt); a chest minecart come onto it is filled as a hopper fills one.
     */
    static void railEnd(GameTestHelper helper) {
        BlockPos rail = new BlockPos(4, 1, 3);
        helper.setBlock(rail.below(), Blocks.STONE);
        helper.setBlock(rail, Blocks.RAIL);
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        var item = helper.spawnItem(Items.COBBLESTONE, new Vec3(1.5, ON_BELT, 3.5));
        item.setItem(new ItemStack(Items.COBBLESTONE, 16));
        net.minecraft.world.entity.vehicle.minecart.MinecartChest[] cart = new net.minecraft.world.entity.vehicle.minecart.MinecartChest[1];
        helper.startSequence().thenExecuteAfter(100, () -> {
            check(helper, item.isAlive() && helper.absoluteVec(new Vec3(4, 0, 0)).x > item.getX(),
                    "it waits on the belt, short of the rail: " + item.position());
            cart[0] = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(rail));
            TecGameTests.afterTest(helper, cart[0]::discard);
        }).thenWaitUntil(() -> check(helper, countIn(cart[0], Items.COBBLESTONE) == 16 && !item.isAlive(),
                "handed into the cart: " + countIn(cart[0], Items.COBBLESTONE))).thenSucceed();
    }

    /**
     * A chest boat on the ground past the belt's end, no block there: what it carries goes into the boat, as a hopper
     * fills one, none set off onto it (r24 review, GM-07: only a cart on a rail was filled).
     */
    static void boatEnd(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        net.minecraft.world.entity.vehicle.boat.ChestBoat boat = helper.spawn(EntityTypes.OAK_CHEST_BOAT, Vec3.atBottomCenterOf(new BlockPos(4, 1, 3)));
        TecGameTests.afterTest(helper, boat::discard);
        var item = helper.spawnItem(Items.COBBLESTONE, new Vec3(1.5, ON_BELT, 3.5));
        item.setItem(new ItemStack(Items.COBBLESTONE, 16));
        helper.succeedWhen(() -> check(helper, countIn(boat, Items.COBBLESTONE) == 16 && !item.isAlive(),
                "handed into the boat: " + countIn(boat, Items.COBBLESTONE)));
    }

    /**
     * The belt's JEI page, which ran to a scroll, is three (the user, 2026-12-22): how it runs, then sorting and
     * branching, then slopes, several motors and the comparator - in that order, each with its text in every language
     * (ProgressTests#texts asks that of every page).
     */
    static void jeiPages(GameTestHelper helper) {
        List<String> pages = new ArrayList<>();
        dev.nooktech.compat.recipes.TecInfoPages.each((item, key) -> {
            if (item == TecItems.CONVEYOR_BELT.get()) {
                pages.add(key);
            }
        });
        check(helper, pages.equals(List.of("conveyor_belt", "conveyor_belt_sorting", "conveyor_belt_slopes")), "the belt's pages: " + pages);
        helper.succeed();
    }

    /**
     * Three belts east on a Motor hand the stack on them into the chest at their end, nothing left lying; the player near
     * the run earns the quest book's delivery (TecTriggers#BELT_DELIVERED).
     */
    static void intoChest(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(3, 1, 3));
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.CHEST);
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        check(helper, helper.getBlockState(new BlockPos(1, 1, 3)).getValue(ConveyorBeltBlock.LEFT_DRIVE),
                "the first belt shows the Motor's gearbox on its left, looking the way it carries");
        var item = helper.spawnItem(Items.COBBLESTONE, new Vec3(1.5, ON_BELT, 3.5));
        item.setItem(new ItemStack(Items.COBBLESTONE, 16));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(4, 1, 3), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.COBBLESTONE) == 16, "the belt should hand the stack into the chest it faces: "
                    + countIn(chest, Items.COBBLESTONE));
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "and nothing left lying on it");
            check(helper, TecGameTests.earned(helper, near, TecTriggers.BELT_DELIVERED),
                    "handed in at the run's end: delivered, for the player near");
        });
    }

    /**
     * An L of belts - three east, then round a corner four south into a chest - on one Motor at the start: the run is the
     * whole L and every belt carrying into it, from behind or into a side, and an item goes all the way round into the
     * chest. Two belts set head-on are no run of each other's.
     */
    static void roundCorners(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 1), belt(Direction.EAST));
        }
        for (int z = 1; z <= 4; z++) {
            place(helper, new BlockPos(4, 1, z), belt(Direction.SOUTH));
        }
        helper.setBlock(new BlockPos(4, 1, 5), Blocks.CHEST);
        // two more carrying into the L's start from behind it, round a corner of their own
        place(helper, new BlockPos(0, 1, 1), belt(Direction.EAST));
        place(helper, new BlockPos(0, 1, 2), belt(Direction.NORTH));
        motor(helper, new BlockPos(1, 1, 0), Direction.SOUTH);
        var level = helper.getLevel();
        int run = beltAt(helper, new BlockPos(1, 1, 1)).run(level).size();
        check(helper, run == 9, "the run is the L's seven belts and the two carrying into its start: " + run);
        place(helper, new BlockPos(5, 1, 3), belt(Direction.WEST));
        check(helper, beltAt(helper, new BlockPos(1, 1, 1)).run(level).size() == 10, "a belt carrying into its side joins it");
        place(helper, new BlockPos(1, 1, 5), belt(Direction.EAST));
        place(helper, new BlockPos(2, 1, 5), belt(Direction.WEST));
        check(helper, beltAt(helper, new BlockPos(1, 1, 5)).run(level).size() == 1 && beltAt(helper, new BlockPos(2, 1, 5)).run(level).size() == 1,
                "two belts facing each other head-on are no run of each other's");
        BlockState corner = helper.getBlockState(new BlockPos(4, 1, 1));
        check(helper, !helper.getBlockState(new BlockPos(3, 1, 1)).getValue(ConveyorBeltBlock.HEAD)
                && corner.getValue(ConveyorBeltBlock.CORNER) == ConveyorBeltBlock.Corner.RIGHT && !corner.getValue(ConveyorBeltBlock.TAIL)
                && !helper.getBlockState(new BlockPos(4, 1, 2)).getValue(ConveyorBeltBlock.TAIL),
                "the first leg runs on into the corner, drawn as one (open on its right, where it is fed), no drum in a straight run");
        check(helper, helper.getBlockState(new BlockPos(0, 1, 1)).getValue(ConveyorBeltBlock.CORNER) == ConveyorBeltBlock.Corner.RIGHT
                && helper.getBlockState(new BlockPos(1, 1, 1)).getValue(ConveyorBeltBlock.CORNER) == ConveyorBeltBlock.Corner.NONE
                && helper.getBlockState(new BlockPos(4, 1, 3)).getValue(ConveyorBeltBlock.CORNER) == ConveyorBeltBlock.Corner.NONE,
                "a belt fed from behind, or from behind and a side, is no corner");
        helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 1.5));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(4, 1, 5), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.APPLE) == 1, "the apple should go round the corner into the chest");
        });
    }

    /**
     * A full chest at the end: what reaches the end waits there, the rest backs up behind it, and the run wants no turn -
     * its Motor spending nothing but its idling, the belt saying it is backed up - until the chest has room again, when
     * it all goes in.
     */
    static void backsUp(GameTestHelper helper) {
        BlockPos chestPos = new BlockPos(4, 1, 3);
        helper.setBlock(chestPos, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(chestPos, ChestBlockEntity.class);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, new ItemStack(Items.STONE, 64));
        }
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        helper.spawnItem(Items.COBBLESTONE, new Vec3(1.5, ON_BELT, 3.5));
        helper.spawnItem(Items.DIRT, new Vec3(2.5, ON_BELT, 3.5));
        BlockPos end = new BlockPos(3, 1, 3);
        long[] spent = new long[1];
        boolean[] emptied = new boolean[1];
        helper.runAfterDelay(150, () -> {
            check(helper, !beltAt(helper, end).wantsTurn(), "the run should want no turn, backed up (running on, empty-handed, with its idling Motor)");
            check(helper, readout(beltAt(helper, end)).equals("gui.nooktech.conveyor_belt.blocked"),
                    "its end says it is backed up: " + readout(beltAt(helper, end)));
            check(helper, helper.getEntities(EntityTypes.ITEM).size() == 2, "both wait on the belt");
            spent[0] = motor.energyStored();
        });
        helper.runAfterDelay(180, () -> {
            check(helper, idleOnly(spent[0], motor.energyStored(), 30), "its Motor spends no work on a backed-up run, only its idling: "
                    + spent[0] + " then " + motor.energyStored());
            chest.setItem(0, ItemStack.EMPTY);
            chest.setItem(1, ItemStack.EMPTY);
            emptied[0] = true;
        });
        helper.succeedWhen(() -> {
            check(helper, emptied[0], "the chest emptied");
            check(helper, countIn(chest, Items.COBBLESTONE) == 1 && countIn(chest, Items.DIRT) == 1,
                    "with room in the chest again, what waited goes in");
        });
    }

    /**
     * Nothing on it: the belt runs with its idling Motor, which spends nothing but its idling, and says it runs with
     * nothing on it (it said "Idle", which read as standing); an item set on it is carried.
     */
    static void idleCostsNothing(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 3);
        place(helper, at, belt(Direction.EAST));
        place(helper, at.east(), belt(Direction.EAST));
        MotorBlockEntity motor = motor(helper, new BlockPos(2, 1, 2), Direction.SOUTH);
        int full = motor.energyStored();
        boolean[] set = new boolean[1];
        helper.runAfterDelay(30, () -> {
            check(helper, idleOnly(full, motor.energyStored(), 30), "an empty belt's Motor spends no work, only its idling: " + motor.energyStored());
            check(helper, helper.getBlockState(at).getValue(ConveyorBeltBlock.RUNNING), "and the belt runs with it, empty");
            check(helper, readout(beltAt(helper, at)).equals("gui.nooktech.conveyor_belt.running_empty,gui.nooktech.conveyor_belt.speed"),
                    "it says it runs with nothing on it, and how fast: " + readout(beltAt(helper, at)));
            helper.spawnItem(Items.APPLE, new Vec3(2.5, ON_BELT, 3.5));
            set[0] = true;
        });
        helper.succeedWhen(() -> {
            check(helper, set[0], "an item set on it");
            check(helper, helper.getEntities(EntityTypes.ITEM).stream().allMatch(e -> helper.relativeVec(e.position()).x > 3.3),
                    "an item set on it is carried");
        });
    }

    /**
     * The add-on's two carriers together: a Long Hopper's outlet sets apples down on a belt its Motor drives (the
     * gearbox on its rail no bar to that: the belt is still low to lie on), and the belt carries them into a chest.
     */
    static void fromOutlet(GameTestHelper helper) {
        place(helper, new BlockPos(0, 1, 3), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(1, 1, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(2, 1, 3), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        place(helper, new BlockPos(3, 1, 3), belt(Direction.EAST));
        place(helper, new BlockPos(4, 1, 3), belt(Direction.EAST));
        helper.setBlock(new BlockPos(5, 1, 3), Blocks.CHEST);
        motor(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        helper.getBlockEntity(new BlockPos(0, 1, 3), LongHopperIntakeBlockEntity.class).setItem(0, new ItemStack(Items.APPLE, 3));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(5, 1, 3), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.APPLE) == 3, "the apples should go from the outlet along the belt into the chest: "
                    + countIn(chest, Items.APPLE));
        });
    }

    /**
     * Its drums where the belt ends, none where it goes straight on; a gearbox on the side a Motor meets, standing in the
     * way; turned, its sides go with it, and mirrored its left is its right.
     */
    /**
     * A run of three belts, a chest at its end: hubs at its first belt's tail and its last one's head, one on each rail,
     * none on the middle one, each at a flat end's place (a slope's high end's stand out: highEndHubs). While its Motor
     * runs it, the drums go round the belt's speed round them a tick; its Motor run dry and the belt stopped, they stand
     * where they stopped.
     */
    static void drumsTurn(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.CHEST);
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        List<ConveyorBeltBlock.Hub> first = ConveyorBeltBlock.hubs(helper.getBlockState(new BlockPos(1, 1, 3)));
        List<ConveyorBeltBlock.Hub> last = ConveyorBeltBlock.hubs(helper.getBlockState(new BlockPos(3, 1, 3)));
        check(helper, first.size() == 2 && first.stream().allMatch(h -> h.along() == 14 && h.axle() == ConveyorBeltBlock.AXLE)
                && first.get(0).right() != first.get(1).right(), "the first belt's drum has a hub on each rail at its tail: " + first);
        check(helper, last.size() == 2 && last.stream().allMatch(h -> h.along() == 2), "the last one's, at its head: " + last);
        check(helper, ConveyorBeltBlock.hubs(helper.getBlockState(new BlockPos(2, 1, 3))).isEmpty(), "the middle one has none");
        check(helper, first.stream().allMatch(h -> h.out() == 0) && last.stream().allMatch(h -> h.out() == 0), "a flat end's hubs stand at their place");
        highEndHubs(helper);
        ConveyorBeltBlockEntity belt = helper.getBlockEntity(new BlockPos(1, 1, 3), ConveyorBeltBlockEntity.class);
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        float[] at = new float[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(1, 1, 3)).getValue(ConveyorBeltBlock.RUNNING), "it runs"))
                .thenExecute(() -> at[0] = belt.drumDegrees(0))
                .thenExecuteAfter(4, () -> {
                    float turned = ((belt.drumDegrees(0) - at[0]) % 360 + 360) % 360;
                    float expected = 4 * ConveyorBeltBlockEntity.DRUM_DEGREES % 360;
                    check(helper, Math.abs(turned - expected) < 0.5F, "running, its drums turned " + turned + " in 4 ticks, not " + expected);
                })
                .thenExecute(() -> motor.energy().set(0))
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(new BlockPos(1, 1, 3)).getValue(ConveyorBeltBlock.RUNNING),
                        "its Motor run dry, it stops"))
                .thenExecute(() -> at[0] = belt.drumDegrees(0))
                .thenExecuteAfter(10, () -> check(helper, belt.drumDegrees(0.5F) == at[0], "stopped, its drums stand where they stopped"))
                .thenSucceed();
    }

    /**
     * A slope drummed at its high end - a climbing one's head, a descending one's tail - has its hubs a block up at its
     * end, standing a pixel further out than a flat end's, on pillow blocks whose studded faces stand proud of the ramp's
     * rail, the hubs on those faces (at a flat end's place, they and the pillow blocks' faces were inside the rail); drummed
     * at its low end, a flat end's hubs.
     */
    private static void highEndHubs(GameTestHelper helper) {
        BlockState slope = TecBlocks.CONVEYOR_BELT.get().defaultBlockState();
        Object[][] ends = {{ConveyorBeltBlock.Slope.UP, ConveyorBeltBlock.HEAD, -0.5, "up_head"},
                {ConveyorBeltBlock.Slope.DOWN, ConveyorBeltBlock.TAIL, 16.5, "down_tail"}};
        com.google.gson.JsonObject hub = DataTests.read("/assets/nooktech/models/block/conveyor_hub.json").getAsJsonArray("elements").get(0).getAsJsonObject();
        double hubInner = hub.getAsJsonArray("from").get(0).getAsDouble();
        for (Object[] end : ends) {
            BlockState state = slope.setValue(ConveyorBeltBlock.SLOPE, (ConveyorBeltBlock.Slope) end[0])
                    .setValue(ConveyorBeltBlock.HEAD, false).setValue(ConveyorBeltBlock.TAIL, false)
                    .setValue((net.minecraft.world.level.block.state.properties.BooleanProperty) end[1], true);
            List<ConveyorBeltBlock.Hub> hubs = ConveyorBeltBlock.hubs(state);
            check(helper, hubs.size() == 2 && hubs.stream().allMatch(h -> h.axle() == ConveyorBeltBlock.AXLE + 16 && h.along() == (double) end[2]
                    && h.out() == ConveyorBeltBlock.HIGH_END_OUT), "a " + end[3] + " slope's high end hubs, a block up and standing out: " + hubs);
            com.google.gson.JsonObject drum = DataTests.read("/assets/nooktech/models/block/conveyor_belt_slope_" + end[3] + ".json");
            com.google.gson.JsonObject ramp = DataTests.read("/assets/nooktech/models/block/conveyor_belt_slope_" + ((ConveyorBeltBlock.Slope) end[0]).getSerializedName() + ".json");
            double rail = 0;
            for (com.google.gson.JsonObject r : named(ramp, "rail")) {
                rail = Math.max(rail, r.getAsJsonArray("to").get(0).getAsDouble());
            }
            List<com.google.gson.JsonObject> blocks = named(drum, "pillow block");
            check(helper, blocks.size() == 2, end[3] + " has a pillow block on each rail");
            for (com.google.gson.JsonObject block : blocks) {
                boolean east = block.getAsJsonArray("from").get(0).getAsDouble() > 8;
                double face = east ? block.getAsJsonArray("to").get(0).getAsDouble() : 16 - block.getAsJsonArray("from").get(0).getAsDouble();
                check(helper, face > rail, end[3] + "'s pillow block's face stands proud of the ramp's rail (" + rail + "): " + face);
                check(helper, Math.abs(hubInner + ConveyorBeltBlock.HIGH_END_OUT - face) < 1e-6, end[3] + "'s hub stands on its pillow block's face: "
                        + (hubInner + ConveyorBeltBlock.HIGH_END_OUT) + " on " + face);
            }
        }
        BlockState lowDrum = slope.setValue(ConveyorBeltBlock.SLOPE, ConveyorBeltBlock.Slope.UP).setValue(ConveyorBeltBlock.HEAD, false)
                .setValue(ConveyorBeltBlock.TAIL, true);
        check(helper, ConveyorBeltBlock.hubs(lowDrum).stream().allMatch(h -> h.axle() == ConveyorBeltBlock.AXLE && h.out() == 0),
                "drummed at its low end, a flat end's hubs: " + ConveyorBeltBlock.hubs(lowDrum));
    }

    /**
     * A powered Motor goes round with nothing to turn, idling: its run of three empty belts runs with it, every belt of
     * it, on the Motor's idle power alone (it wants no turn); held by redstone, the Motor stops, and the run with it.
     */
    static void runsEmpty(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        ConveyorBeltBlockEntity belt = helper.getBlockEntity(new BlockPos(1, 1, 3), ConveyorBeltBlockEntity.class);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (int x = 1; x <= 3; x++) {
                        check(helper, helper.getBlockState(new BlockPos(x, 1, 3)).getValue(ConveyorBeltBlock.RUNNING), "every belt of the run runs, empty");
                    }
                })
                .thenExecute(() -> check(helper, !belt.wantsTurn(), "and wants no turn: the Motor idles"))
                .thenExecute(() -> helper.setBlock(new BlockPos(1, 1, 1), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(new BlockPos(3, 1, 3)).getValue(ConveyorBeltBlock.RUNNING)
                        && !motor.getBlockState().getValue(MotorBlock.POWERED), "held by redstone, the Motor stops and the run with it"))
                .thenSucceed();
    }

    static void drumsAndGearboxes(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        BlockState first = helper.getBlockState(new BlockPos(1, 1, 3));
        BlockState middle = helper.getBlockState(new BlockPos(2, 1, 3));
        BlockState last = helper.getBlockState(new BlockPos(3, 1, 3));
        check(helper, first.getValue(ConveyorBeltBlock.TAIL) && !first.getValue(ConveyorBeltBlock.HEAD), "the first belt is drummed behind only");
        check(helper, !middle.getValue(ConveyorBeltBlock.TAIL) && !middle.getValue(ConveyorBeltBlock.HEAD), "the middle one not at all");
        check(helper, last.getValue(ConveyorBeltBlock.HEAD) && !last.getValue(ConveyorBeltBlock.TAIL), "the last one ahead only");
        double flat = middle.getShape(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 3))).max(Direction.Axis.Y);
        helper.setBlock(new BlockPos(2, 1, 4), ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.NORTH));
        middle = helper.getBlockState(new BlockPos(2, 1, 3));
        check(helper, middle.getValue(ConveyorBeltBlock.RIGHT_DRIVE) && !middle.getValue(ConveyorBeltBlock.LEFT_DRIVE),
                "a Motor at its right (south, carrying east) puts a gearbox on that rail");
        check(helper, flat == ConveyorBeltBlock.HEIGHT / 16.0 && middle.getShape(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 3))).max(Direction.Axis.Y) > flat,
                "the gearbox stands up out of the belt, in the way as drawn");
        helper.setBlock(new BlockPos(2, 1, 4), ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.SOUTH));
        check(helper, !helper.getBlockState(new BlockPos(2, 1, 3)).getValue(ConveyorBeltBlock.RIGHT_DRIVE),
                "a Motor turned away from it drives nothing there: no gearbox");
        BlockState mirrored = middle.mirror(Mirror.LEFT_RIGHT);
        check(helper, mirrored.getValue(ConveyorBeltBlock.LEFT_DRIVE) && !mirrored.getValue(ConveyorBeltBlock.RIGHT_DRIVE),
                "mirrored, its gearbox is on its left");
        helper.succeed();
    }

    /**
     * Nookworks' workTime at 1.6, so its Motor turns every 16 ticks: a ring of belts with an apple going round it on one
     * Motor never stops between turns (a run kept going a fixed 14 ticks a turn stopped and started every turn). In a
     * batch of its own: the setting is the server's, put back however the test ends.
     */
    static void slowedMotor(GameTestHelper helper) {
        double was = MachineTuning.factor(NookworksConfig.MACHINE_TIME);
        NookworksConfig.MACHINE_TIME.set(1.6);
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {}

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                NookworksConfig.MACHINE_TIME.set(was);
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                NookworksConfig.MACHINE_TIME.set(was);
            }

            @Override
            public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {}
        });
        // a ring three by three, carrying round clockwise seen from above
        Object[][] ring = {{1, 1, Direction.EAST}, {2, 1, Direction.EAST}, {3, 1, Direction.SOUTH}, {3, 2, Direction.SOUTH},
                {3, 3, Direction.WEST}, {2, 3, Direction.WEST}, {1, 3, Direction.NORTH}, {1, 2, Direction.NORTH}};
        for (Object[] b : ring) {
            place(helper, new BlockPos((int) b[0], 1, (int) b[1]), belt((Direction) b[2]));
        }
        motor(helper, new BlockPos(2, 1, 0), Direction.SOUTH);
        helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 1.5));
        check(helper, MachineTuning.time(MotorBlockEntity.TICKS_PER_TURN) == 16, "the Motor turns every 16 ticks at workTime 1.6");
        BlockPos watched = new BlockPos(2, 1, 1);
        int[] stops = new int[1];
        helper.onEachTick(() -> {
            if (helper.getTick() >= 40 && !helper.getBlockState(watched).getValue(ConveyorBeltBlock.RUNNING)) {
                stops[0]++;
            }
        });
        helper.runAfterDelay(140, () -> {
            check(helper, stops[0] == 0, "the ring should run without a stop between the Motor's turns: stood " + stops[0] + " ticks");
            check(helper, helper.getEntities(EntityTypes.ITEM).size() == 1, "and the apple still going round it");
            helper.succeed();
        });
    }

    /** Six belts east at z 3 into a chest at their end, a Motor at the first one's side; an apple set on the first. */
    private static ItemEntity sixIntoAChest(GameTestHelper helper) {
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.CHEST);
        for (int x = 0; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        return helper.spawnItem(Items.APPLE, new Vec3(0.5, ON_BELT, 3.5));
    }

    /** {@link #stoppedMidCarry} with its Motor's power gone and given back. */
    static void ranDry(GameTestHelper helper) {
        ItemEntity apple = sixIntoAChest(helper);
        MotorBlockEntity motor = motor(helper, new BlockPos(0, 1, 2), Direction.SOUTH);
        int full = motor.energyStored();
        stoppedMidCarry(helper, motor, apple, m -> m.energy().set(0), m -> m.energy().set(full), "its Motor run dry");
    }

    /** {@link #stoppedMidCarry} with its Motor set to run never by its redstone mode, then back to its default. */
    static void heldByRedstone(GameTestHelper helper) {
        ItemEntity apple = sixIntoAChest(helper);
        MotorBlockEntity motor = motor(helper, new BlockPos(0, 1, 2), Direction.SOUTH);
        stoppedMidCarry(helper, motor, apple, m -> m.setRedstoneMode(RedstoneMode.NEVER), m -> m.setRedstoneMode(RedstoneMode.DEFAULT),
                "its Motor held by redstone");
    }

    /**
     * A run whose Motor stops turning it mid-carry ({@code stop}), for longer than a run goes on wanting turns after
     * anything on it last moved: what it left lying on its belts still wants turning, so once the Motor can turn again
     * ({@code resume}) the apple goes on into the chest. It lay there for good, the Motor idle and the belts saying nothing
     * was on them, until something new came onto the run. Meanwhile the belt says why it stands - its Motor out of power
     * or held by redstone - and the Motor's turning line says it is stopped, not its gear's rpm.
     */
    private static void stoppedMidCarry(GameTestHelper helper, MotorBlockEntity motor, ItemEntity apple, Consumer<MotorBlockEntity> stop,
            Consumer<MotorBlockEntity> resume, String why) {
        BlockPos watched = new BlockPos(3, 1, 3);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.relativeVec(apple.position()).x > 2.2, "the apple should be carried along the run: "
                        + helper.relativeVec(apple.position()).x))
                .thenExecute(() -> {
                    check(helper, KineticHooks.turning(motor), "its Motor turning, as its screen is told");
                    check(helper, key(KineticHooks.turnLine(motor)).equals("gui.nooktech.motor.turn"), "its turning line gives its rpm");
                    check(helper, ConveyorBeltBlockEntity.riding(apple), "the apple riding a running belt, left to it by what draws items in");
                    stop.accept(motor);
                })
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(watched).getValue(ConveyorBeltBlock.RUNNING), "the run should stop, " + why))
                .thenIdle(ConveyorBeltBlockEntity.GRACE + 20)
                .thenExecute(() -> {
                    ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 3), ChestBlockEntity.class);
                    check(helper, apple.isAlive() && countIn(chest, Items.APPLE) == 0, "the apple lies where the run stopped");
                    check(helper, !helper.getBlockState(watched).getValue(ConveyorBeltBlock.RUNNING), "the run still stands, " + why);
                    check(helper, !KineticHooks.turning(motor), "its Motor not turning, " + why);
                    check(helper, key(KineticHooks.turnLine(motor)).equals("gui.nooktech.motor.turn_stopped"),
                            "its turning line says it is stopped, " + why + ": " + key(KineticHooks.turnLine(motor)));
                    check(helper, !ConveyorBeltBlockEntity.riding(apple), "the apple on a still belt rides nothing: what draws items in may take it");
                    ConveyorBeltBlockEntity under = beltAt(helper, helper.relativePos(apple.blockPosition()));
                    check(helper, readout(under).equals("gui.nooktech.conveyor_belt.motor_stopped"),
                            "the belt the apple lies on says its Motor does not turn it, not idle: " + readout(under));
                    resume.accept(motor);
                })
                .thenWaitUntil(() -> check(helper, countIn(helper.getBlockEntity(new BlockPos(6, 1, 3), ChestBlockEntity.class), Items.APPLE) == 1,
                        "its Motor able to turn again, the run goes on and the apple into the chest"))
                .thenSucceed();
    }

    /**
     * Nookworks' workTime at 10, its Motor turning every 100 ticks - longer than the two seconds a run goes on wanting
     * turns after anything on it last moved. An apple set on the run is carried (the run going with the idling Motor, and
     * wanting turning till the slowed turn comes round), reaches the full chest at the end and backs up, the run wanting
     * no turn and its Motor spending nothing but its idling; with room in the chest it goes in. In a batch of its own, the setting put back however the
     * test ends.
     */
    static void verySlowMotor(GameTestHelper helper) {
        double was = MachineTuning.factor(NookworksConfig.MACHINE_TIME);
        NookworksConfig.MACHINE_TIME.set(10.0);
        TecGameTests.afterTest(helper, () -> NookworksConfig.MACHINE_TIME.set(was));
        BlockPos chestPos = new BlockPos(4, 1, 3);
        helper.setBlock(chestPos, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(chestPos, ChestBlockEntity.class);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, new ItemStack(Items.STONE, 64));
        }
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        check(helper, MachineTuning.time(MotorBlockEntity.TICKS_PER_TURN) == 100, "the Motor turns every 100 ticks at workTime 10");
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 3.5));
        BlockPos end = new BlockPos(3, 1, 3);
        int[] spent = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.relativeVec(apple.position()).x > 3.3,
                        "the slowed Motor should start the run and carry the apple to its end: " + helper.relativeVec(apple.position()).x))
                .thenWaitUntil(() -> check(helper, !beltAt(helper, end).wantsTurn()
                        && readout(beltAt(helper, end)).equals("gui.nooktech.conveyor_belt.blocked"),
                        "backed up, the run should want no turn and say so: " + readout(beltAt(helper, end))))
                .thenExecute(() -> {
                    spent[0] = motor.energyStored();
                })
                // at ten times the time a tick of one machine's turn costs what idling does, 2 FE: the Motor's status, read
                // on each of the twenty ticks, tells them apart
                .thenExecuteFor(20, () -> check(helper, motor.guiStatus() != dev.nookworks.machine.MachineStatus.RUNNING,
                        "its Motor turns nothing while the run is backed up: " + motor.guiStatus()))
                .thenExecute(() -> {
                    check(helper, idleOnly(spent[0], motor.energyStored(), 20), "nor spends more on it than its idling: " + spent[0] + " then "
                            + motor.energyStored());
                    chest.setItem(0, ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> check(helper, countIn(chest, Items.APPLE) == 1, "with room in the chest again, the apple goes in"))
                .thenSucceed();
    }

    /**
     * A run ending in a vanilla hopper with no room (it hands into a full chest): the cobblestone waits at the belt's very
     * end, on the belt - not pushed on off it into the gap beside the hopper's funnel, under the hopper's bowl, where
     * neither hopper nor belt reaches it - and goes in once the hopper has room.
     */
    static void fullHopper(GameTestHelper helper) {
        BlockPos hopperPos = new BlockPos(4, 1, 3);
        helper.setBlock(hopperPos, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(5, 1, 3), Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(5, 1, 3), ChestBlockEntity.class);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, new ItemStack(Items.STONE, 64));
        }
        HopperBlockEntity hopper = helper.getBlockEntity(hopperPos, HopperBlockEntity.class);
        for (int i = 0; i < hopper.getContainerSize(); i++) {
            hopper.setItem(i, new ItemStack(Items.STONE, 64));
        }
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        ItemEntity cobble = helper.spawnItem(Items.COBBLESTONE, new Vec3(1.5, ON_BELT, 3.5));
        double top = 1 + ConveyorBeltBlock.HEIGHT / 16.0;
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.relativeVec(cobble.position()).x > 3.3, "the cobblestone should reach the run's end: "
                        + helper.relativeVec(cobble.position()).x))
                .thenExecuteAfter(60, () -> {
                    Vec3 at = helper.relativeVec(cobble.position());
                    check(helper, cobble.isAlive() && at.x > 3 && at.x + cobble.getBbWidth() / 2 <= 4 + 1.0E-4 && at.y > top - 0.02,
                            "what the full hopper does not take waits on the belt's end: " + at);
                    check(helper, helper.getEntities(EntityTypes.ITEM).stream().allMatch(item -> helper.relativeVec(item.position()).y > top - 0.02),
                            "nothing gone off the belt under the hopper's bowl");
                    for (int i = 0; i < hopper.getContainerSize(); i++) {
                        hopper.setItem(i, ItemStack.EMPTY);
                    }
                })
                .thenWaitUntil(() -> check(helper, countIn(hopper, Items.COBBLESTONE) == 1, "with room in the hopper, it goes in"))
                .thenSucceed();
    }

    /**
     * Two runs set head-on, each on a Motor of its own: an apple carried to their seam lies still there, each run's end a
     * wall to the other's - and neither run wants a turn, neither Motor spending anything but its idling. The two pushed it back and forth
     * across the seam, both running for it until it despawned.
     */
    static void headOn(GameTestHelper helper) {
        place(helper, new BlockPos(1, 1, 3), belt(Direction.EAST));
        place(helper, new BlockPos(2, 1, 3), belt(Direction.EAST));
        place(helper, new BlockPos(3, 1, 3), belt(Direction.WEST));
        place(helper, new BlockPos(4, 1, 3), belt(Direction.WEST));
        MotorBlockEntity a = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        MotorBlockEntity b = motor(helper, new BlockPos(4, 1, 2), Direction.SOUTH);
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 3.5));
        int[] spent = new int[2];
        double[] stood = new double[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.relativeVec(apple.position()).x > 2.7, "the apple should reach the seam: "
                        + helper.relativeVec(apple.position()).x))
                .thenWaitUntil(() -> check(helper, !beltAt(helper, new BlockPos(2, 1, 3)).wantsTurn()
                        && !beltAt(helper, new BlockPos(3, 1, 3)).wantsTurn(), "both runs should want no turn at the seam"))
                .thenExecute(() -> {
                    spent[0] = a.energyStored();
                    spent[1] = b.energyStored();
                    stood[0] = apple.getX();
                })
                .thenExecuteAfter(30, () -> {
                    double x = helper.relativeVec(apple.position()).x;
                    check(helper, Math.abs(apple.getX() - stood[0]) < 0.01 && x > 2.75 && x < 3.25, "the apple lies still at the seam: " + x);
                    check(helper, !beltAt(helper, new BlockPos(2, 1, 3)).wantsTurn() && !beltAt(helper, new BlockPos(3, 1, 3)).wantsTurn(),
                            "neither run wants a turn");
                    check(helper, idleOnly(spent[0], a.energyStored(), 30) && idleOnly(spent[1], b.energyStored(), 30), "neither Motor spends work on it, only its idling");
                })
                .thenSucceed();
    }

    /**
     * A Long Hopper outlet setting apples down onto a run of three belts into a full chest: four full stacks waiting at
     * the run's end are pile enough that it sets nothing more down - its intake keeps the apples, and the outlet says
     * the belt is backed up - though the belt before its nozzle is empty (it counted only that, and set down all its line
     * carried, to lie at the run's end until it despawned). With room in the chest, the pile goes in and the apples follow.
     */
    static void outletBackedUp(GameTestHelper helper) {
        BlockPos chestPos = new BlockPos(5, 1, 3);
        helper.setBlock(chestPos, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(chestPos, ChestBlockEntity.class);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, new ItemStack(Items.STONE, 64));
        }
        place(helper, new BlockPos(0, 1, 3), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        BlockPos outletPos = new BlockPos(1, 1, 3);
        place(helper, outletPos, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        for (int x = 2; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(2, 1, 2), Direction.SOUTH);
        for (int i = 0; i < LongHopperOutletBlockEntity.MOST_LYING; i++) {
            ItemEntity pile = helper.spawnItem(Items.COBBLESTONE, new Vec3(4.6, ON_BELT, 3.5));
            pile.setItem(new ItemStack(Items.COBBLESTONE, 64));
        }
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(0, 1, 3), LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.APPLE, 4));
        LongHopperOutletBlockEntity outlet = helper.getBlockEntity(outletPos, LongHopperOutletBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(100, () -> {
                    check(helper, countIn(intake, Items.APPLE) == 4, "the intake keeps its apples: " + countIn(intake, Items.APPLE) + " left");
                    check(helper, helper.getEntities(EntityTypes.ITEM).stream().noneMatch(item -> item.getItem().is(Items.APPLE)),
                            "none set down on the belt");
                    check(helper, outlet.status(helper.getLevel()) == OutletStatus.BELT_BACKED_UP,
                            "the outlet says the belt is backed up: " + outlet.status(helper.getLevel()));
                    for (int i = 0; i < chest.getContainerSize(); i++) {
                        chest.setItem(i, ItemStack.EMPTY);
                    }
                })
                .thenWaitUntil(() -> check(helper, countIn(chest, Items.COBBLESTONE) == 64 * LongHopperOutletBlockEntity.MOST_LYING
                        && countIn(chest, Items.APPLE) == 4, "with room in the chest, the pile goes in and the apples follow: "
                        + countIn(chest, Items.COBBLESTONE) + " cobblestone, " + countIn(chest, Items.APPLE) + " apples"))
                .thenSucceed();
    }

    private ConveyorTests() {}

    /**
     * Nookworks' Electric Furnace standing on a running belt, with no Loading Arm on it: what the belt carries passes under
     * it raw into the chest at its end. The belt stands it on posts while it is there (STAND), and not once it is gone.
     */
    static void machineOn(GameTestHelper helper) {
        helper.setBlock(new BlockPos(5, 1, 3), Blocks.CHEST);
        for (int x = 1; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        helper.setBlock(new BlockPos(3, 2, 3), ModBlocks.ELECTRIC_FURNACE.get());
        helper.getBlockEntity(new BlockPos(3, 2, 3), ElectricFurnaceBlockEntity.class).energy().set(ElectricFurnaceBlockEntity.CAPACITY);
        check(helper, helper.getBlockState(new BlockPos(3, 1, 3)).getValue(ConveyorBeltBlock.STAND), "the belt under the furnace stands it on posts");
        check(helper, !helper.getBlockState(new BlockPos(2, 1, 3)).getValue(ConveyorBeltBlock.STAND), "the one before it has none");
        helper.spawnItem(Items.RAW_IRON, new Vec3(1.5, ON_BELT, 3.5)).setItem(new ItemStack(Items.RAW_IRON, 2));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(5, 1, 3), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.RAW_IRON) == 2, "with no arm on it, what passes goes under the furnace raw: " + countIn(chest, Items.RAW_IRON));
            helper.setBlock(new BlockPos(3, 2, 3), Blocks.AIR);
            check(helper, !helper.getBlockState(new BlockPos(3, 1, 3)).getValue(ConveyorBeltBlock.STAND), "the furnace gone, its posts go");
        });
    }

    /**
     * A run of five belts into a chest, its Motor at the first if {@code running}, an Electric Furnace full of power on the
     * fourth, a Loading Arm on the furnace.
     */
    private static LoadingArmBlockEntity armOnFurnace(GameTestHelper helper, boolean running) {
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.CHEST);
        for (int x = 1; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        if (running) {
            motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        }
        helper.setBlock(new BlockPos(4, 2, 3), ModBlocks.ELECTRIC_FURNACE.get());
        helper.getBlockEntity(new BlockPos(4, 2, 3), ElectricFurnaceBlockEntity.class).energy().set(ElectricFurnaceBlockEntity.CAPACITY);
        helper.setBlock(new BlockPos(4, 3, 3), TecBlocks.LOADING_ARM.get().defaultBlockState());
        return helper.getBlockEntity(new BlockPos(4, 3, 3), LoadingArmBlockEntity.class);
    }

    /**
     * A Loading Arm on the furnace (set down facing anywhere: it turns to the belt) picks the raw iron and cobblestone off
     * the belt before the furnace and drops them in; the stick it lets by, under the furnace. What the furnace smelts drops
     * out of its foot onto the belt and goes on into the chest, not fed back in: cobblestone comes out stone.
     */
    static void armFeeds(GameTestHelper helper) {
        armOnFurnace(helper, true);
        helper.spawnItem(Items.RAW_IRON, new Vec3(1.5, ON_BELT, 3.5)).setItem(new ItemStack(Items.RAW_IRON, 2));
        helper.spawnItem(Items.COBBLESTONE, new Vec3(1.2, ON_BELT, 3.5)).setItem(new ItemStack(Items.COBBLESTONE, 2));
        helper.spawnItem(Items.STICK, new Vec3(1.8, ON_BELT, 3.5));
        helper.runAfterDelay(5, () -> check(helper, helper.getBlockState(new BlockPos(4, 3, 3)).getValue(LoadingArmBlock.FACING) == Direction.EAST,
                "the arm turns to the belt's way"));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 3), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.IRON_INGOT) == 2 && countIn(chest, Items.STONE) == 2 && countIn(chest, Items.STICK) == 1,
                    "the arm feeds the furnace and the belt carries on what it smelts: " + countIn(chest, Items.IRON_INGOT)
                            + " ingots, " + countIn(chest, Items.STONE) + " stone, " + countIn(chest, Items.STICK) + " stick");
            check(helper, countIn(chest, Items.RAW_IRON) == 0 && countIn(chest, Items.COBBLESTONE) == 0 && countIn(chest, Items.SMOOTH_STONE) == 0,
                    "nothing raw slips by, and nothing smelted is fed back in");
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "and nothing left lying");
        });
    }

    /**
     * Its machine with less power than a swing costs, the arm picks nothing up off the (still) belt before it and says why;
     * given power, it picks up, the swing paid for out of the machine's power. Set on a chest on the ground, it says it
     * wants a machine on a belt.
     */
    static void armWaits(GameTestHelper helper) {
        LoadingArmBlockEntity arm = armOnFurnace(helper, false);
        ElectricFurnaceBlockEntity furnace = helper.getBlockEntity(new BlockPos(4, 2, 3), ElectricFurnaceBlockEntity.class);
        furnace.energy().set(LoadingArmBlockEntity.SWING_FE - 1);
        helper.spawnItem(Items.RAW_IRON, new Vec3(3.5, ON_BELT, 3.5));
        helper.setBlock(new BlockPos(1, 2, 6), Blocks.CHEST);
        helper.setBlock(new BlockPos(1, 3, 6), TecBlocks.LOADING_ARM.get().defaultBlockState());
        LoadingArmBlockEntity loose = helper.getBlockEntity(new BlockPos(1, 3, 6), LoadingArmBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    check(helper, readout(arm).equals("gui.nooktech.loading_arm.no_power"), "short of power: " + readout(arm));
                    check(helper, arm.held().isEmpty() && arm.swing() == LoadingArmBlockEntity.Swing.HOVER, "and it picks nothing up");
                    check(helper, readout(loose).equals("gui.nooktech.loading_arm.no_machine"), "on a chest: " + readout(loose));
                    furnace.energy().set(ElectricFurnaceBlockEntity.CAPACITY);
                })
                .thenWaitUntil(() -> check(helper, arm.swing() != LoadingArmBlockEntity.Swing.HOVER, "given power, it picks up"))
                .thenExecute(() -> check(helper, furnace.energy().getAmountAsLong() <= ElectricFurnaceBlockEntity.CAPACITY - LoadingArmBlockEntity.SWING_FE,
                        "paid for out of the furnace's power"))
                .thenSucceed();
    }

    /**
     * Its furnace set to x8, the arm picks eight raw iron at a time off a stack of twenty and drops them in; set back to
     * x1 (the furnace's own pace), one.
     */
    static void armHandful(GameTestHelper helper) {
        LoadingArmBlockEntity arm = armOnFurnace(helper, false);
        ElectricFurnaceBlockEntity furnace = helper.getBlockEntity(new BlockPos(4, 2, 3), ElectricFurnaceBlockEntity.class);
        furnace.getData(TecAttachments.UPGRADES.get()).setPower(3);
        ItemEntity lying = helper.spawnItem(Items.RAW_IRON, new Vec3(3.5, ON_BELT, 3.5));
        lying.setItem(new ItemStack(Items.RAW_IRON, 20));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, !arm.held().isEmpty(), "it picks up"))
                .thenExecute(() -> {
                    check(helper, arm.held().getCount() == 8, "eight at a time at x8: " + arm.held().getCount());
                    check(helper, lying.getItem().getCount() == 12, "the rest left lying: " + lying.getItem().getCount());
                })
                .thenWaitUntil(() -> check(helper, arm.swing() == LoadingArmBlockEntity.Swing.HOVER, "it drops them in and comes back"))
                .thenExecute(() -> furnace.getData(TecAttachments.UPGRADES.get()).setPower(0))
                .thenWaitUntil(() -> check(helper, !arm.held().isEmpty(), "it picks up again"))
                .thenExecute(() -> check(helper, arm.held().getCount() == 1, "one at a time at x1: " + arm.held().getCount()))
                .thenSucceed();
    }

    /**
     * Items set on a belt one by one, backing up at its end against a full chest, gather into stacks as items lying
     * together do: a belt carries stacks, so how many it carries is not held to its pace.
     */
    static void gathers(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.STONE);
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        for (int i = 0; i < 12; i++) {
            helper.spawnItem(Items.COBBLESTONE, new Vec3(1.1 + i * 0.2, ON_BELT, 3.5));
        }
        helper.succeedWhen(() -> {
            var items = helper.getEntities(EntityTypes.ITEM);
            int count = items.stream().mapToInt(e -> e.getItem().getCount()).sum();
            check(helper, count == 12, "none lost: " + count);
            check(helper, items.size() <= 2, "gathered into stacks: " + items.size() + " entities");
        });
    }

    /** A hopper over a belt pushes what it holds down onto it, carried on into the chest at its end. */
    static void hopperOver(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.CHEST);
        for (int x = 1; x <= 3; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        helper.setBlock(new BlockPos(2, 2, 3), Blocks.HOPPER);
        helper.getBlockEntity(new BlockPos(2, 2, 3), HopperBlockEntity.class).setItem(0, new ItemStack(Items.APPLE, 5));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(4, 1, 3), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.APPLE) == 5, "the hopper's apples go down onto the belt and into the chest: "
                    + countIn(chest, Items.APPLE));
        });
    }

    /**
     * What waits under an unpowered furnace over the run (its input full) counts as piled on the belt's way: a hopper over the run before
     * it sets down no more than a Long Hopper outlet would (four stacks' worth), not all it holds.
     */
    static void hopperHeldBack(GameTestHelper helper) {
        for (int x = 1; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        helper.setBlock(new BlockPos(3, 2, 3), ModBlocks.ELECTRIC_FURNACE.get());
        helper.setBlock(new BlockPos(2, 2, 3), Blocks.HOPPER);
        HopperBlockEntity hopper = helper.getBlockEntity(new BlockPos(2, 2, 3), HopperBlockEntity.class);
        for (int slot = 0; slot < 5; slot++) {
            hopper.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        helper.runAfterDelay(300, () -> {
            int left = 0;
            for (int slot = 0; slot < 5; slot++) {
                left += hopper.getItem(slot).getCount();
            }
            int lying = 0;
            for (ItemEntity item : helper.getEntities(EntityTypes.ITEM)) {
                lying += item.getItem().getCount();
            }
            check(helper, lying <= 4 * 64 && left >= 64, "the hopper stops once the way is piled: " + lying + " lying, " + left + " left in it");
            int fed = helper.getBlockEntity(new BlockPos(3, 2, 3), ElectricFurnaceBlockEntity.class).getItem(ElectricFurnaceBlockEntity.INPUT).getCount();
            check(helper, left + lying + fed == 5 * 64, "and nothing is lost: " + left + " + " + lying + " + " + fed + " in the furnace");
            helper.succeed();
        });
    }

    /** Whether two boxes share some volume, not only a face. */
    private static boolean overlaps(double[][] a, double[][] b) {
        for (int i = 0; i < 3; i++) {
            if (a[1][i] <= b[0][i] || b[1][i] <= a[0][i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * The Loading Arm's brass - its turntable, the boom's collars and the joint it turns on, the claw's wrist - in
     * Nookworks' turned brass, each face a window of it as large as the face, so its lit and shaded rows show (one texel
     * of brass stretched over each face made them flat yellow blocks): on the block, its item and every part the
     * renderer draws. The turntable's top keeps the belt gearbox's collar ring. Every face's window lies in the texture.
     * The claw's fingers hang from its slide, open or shut, and the slide from its wrist (the user, 2026-11-15: open
     * wider than the wrist, the fingers hung from nothing).
     */
    static void armBrass(GameTestHelper helper) {
        for (String claw : List.of("loading_arm_claw", "loading_arm_claw_shut")) {
            com.google.gson.JsonObject model = DataTests.read("/assets/nooktech/models/block/" + claw + ".json");
            List<double[][]> fingers = new ArrayList<>();
            double[][] slide = null;
            double[][] wrist = null;
            for (var e : model.getAsJsonArray("elements")) {
                com.google.gson.JsonObject element = e.getAsJsonObject();
                double[][] box = new double[2][3];
                for (int i = 0; i < 3; i++) {
                    box[0][i] = element.getAsJsonArray("from").get(i).getAsDouble();
                    box[1][i] = element.getAsJsonArray("to").get(i).getAsDouble();
                }
                switch (element.get("name").getAsString()) {
                    case "finger" -> fingers.add(box);
                    case "slide" -> slide = box;
                    case "wrist" -> wrist = box;
                    default -> { }
                }
            }
            check(helper, slide != null && wrist != null && fingers.size() == 2, claw + ": a wrist, a slide and two fingers");
            check(helper, overlaps(slide, wrist), claw + ": its slide held in the wrist");
            for (double[][] finger : fingers) {
                check(helper, overlaps(finger, slide), claw + ": a finger hangs from its slide: " + java.util.Arrays.deepToString(finger));
            }
        }
        List<String> uvOut = new ArrayList<>();
        List<String> brassParts = List.of("turntable", "collar", "joint", "wrist", "slide");
        int faces = 0;
        for (String name : List.of("loading_arm", "loading_arm_item", "loading_arm_boom_0", "loading_arm_boom_1", "loading_arm_boom_2",
                "loading_arm_boom_3", "loading_arm_claw", "loading_arm_claw_shut")) {
            com.google.gson.JsonObject model = DataTests.read("/assets/nooktech/models/block/" + name + ".json");
            check(helper, model != null && model.getAsJsonObject("textures").get("brass").getAsString().equals("nookworks:block/brass_fitting"),
                    name + " should take Nookworks' turned brass");
            for (var e : model.getAsJsonArray("elements")) {
                com.google.gson.JsonObject element = e.getAsJsonObject();
                if (!element.has("name") || !brassParts.contains(element.get("name").getAsString())) {
                    continue;
                }
                double[] size = new double[3];
                for (int i = 0; i < 3; i++) {
                    size[i] = element.getAsJsonArray("to").get(i).getAsDouble() - element.getAsJsonArray("from").get(i).getAsDouble();
                }
                for (var f : element.getAsJsonObject("faces").entrySet()) {
                    if (element.get("name").getAsString().equals("turntable") && f.getKey().equals("up")) {
                        continue;
                    }
                    com.google.gson.JsonObject face = f.getValue().getAsJsonObject();
                    var uv = face.getAsJsonArray("uv");
                    double w = Math.abs(uv.get(2).getAsDouble() - uv.get(0).getAsDouble());
                    double h = Math.abs(uv.get(3).getAsDouble() - uv.get(1).getAsDouble());
                    double across = switch (f.getKey()) {
                        case "east", "west" -> size[2];
                        default -> size[0];
                    };
                    double tall = switch (f.getKey()) {
                        case "up", "down" -> size[2];
                        default -> size[1];
                    };
                    check(helper, face.get("texture").getAsString().equals("#brass") && Math.abs(w - across) < 1e-6 && Math.abs(h - tall) < 1e-6,
                            name + "'s " + element.get("name").getAsString() + " " + f.getKey() + " face should be brass as large as itself: " + face);
                    for (int i = 0; i < 4; i++) {
                        if (uv.get(i).getAsDouble() < 0 || uv.get(i).getAsDouble() > 16) {
                            uvOut.add(name + "'s " + element.get("name").getAsString() + " " + f.getKey());
                        }
                    }
                    faces++;
                }
            }
        }
        check(helper, faces > 60, "every brass part counted: " + faces);
        check(helper, uvOut.isEmpty(), "a brass face's window outside the texture: " + uvOut);
        helper.succeed();
    }

    /**
     * A slope going on into a belt at either end has a splice plate bolted across each rail's bend there, outside its
     * ramp's rail, along the line the rail is mitred on (22.5 degrees off upright); its low end's flat rails are cut short
     * where the ramp's bend up out of them, each cut closed (run on under the ramp, as a flat belt's joined end runs, they
     * hung below it as a stub); a drummed end has no plate (it would hide the hub). The high knee's plates are the low
     * knee's a block up and a block along - where a slope climbs on from another the two knees are one place - the low
     * knee's standing a little further out, so the two are never faces in one plane. The plates' corners keep inside the
     * rail's top and foot; at the high knee a mitre block closes the notch between the rails' square ends in its top.
     */
    static void kneesSpliced(GameTestHelper helper) {
        String ns = dev.nooktech.NookTech.MODID + ":block/";
        com.google.gson.JsonArray parts = DataTests.read("/assets/nooktech/blockstates/conveyor_belt.json").getAsJsonArray("multipart");
        for (String slope : List.of("up", "down")) {
            boolean climbs = slope.equals("up");
            String low = climbs ? "tail" : "head";
            String high = climbs ? "head" : "tail";
            boolean lowJoined = false;
            boolean highJoined = false;
            for (var e : parts) {
                com.google.gson.JsonObject when = e.getAsJsonObject().getAsJsonObject("when");
                String model = e.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString();
                if (when == null || !when.has("slope") || !when.get("slope").getAsString().equals(slope)) {
                    continue;
                }
                check(helper, !model.startsWith(ns + "conveyor_belt_" + low + "_joined"), "a " + slope + " slope's low end is not a flat belt's joined end");
                lowJoined |= when.has(low) && when.get(low).getAsString().equals("false") && model.startsWith(ns + "conveyor_belt_slope_" + slope + "_low_joined");
                highJoined |= when.has(high) && when.get(high).getAsString().equals("false") && model.equals(ns + "conveyor_belt_slope_" + slope + "_high_joined");
            }
            check(helper, lowJoined && highJoined, "a " + slope + " slope joined at its low and high ends takes its knees' pieces");
            com.google.gson.JsonObject lowModel = DataTests.read("/assets/nooktech/models/block/conveyor_belt_slope_" + slope + "_low_joined.json");
            com.google.gson.JsonObject highModel = DataTests.read("/assets/nooktech/models/block/conveyor_belt_slope_" + slope + "_high_joined.json");
            List<com.google.gson.JsonObject> lowPlates = named(lowModel, "splice plate");
            List<com.google.gson.JsonObject> highPlates = named(highModel, "splice plate");
            check(helper, lowPlates.size() == 2 && highPlates.size() == 2, "a plate on each rail at each knee");
            for (com.google.gson.JsonObject rail : named(lowModel, "rail")) {
                double from = rail.getAsJsonArray("from").get(2).getAsDouble();
                double to = rail.getAsJsonArray("to").get(2).getAsDouble();
                check(helper, climbs ? from == 14 && to == 16 : from == 0 && to == 2, "the low end's flat rails cut short, two pixels long: " + from + ".." + to);
                check(helper, rail.getAsJsonObject("faces").has(climbs ? "north" : "south"), "and each cut closed");
            }
            for (int i = 0; i < 2; i++) {
                com.google.gson.JsonObject lo = lowPlates.get(i);
                com.google.gson.JsonObject hi = highPlates.get(i);
                boolean west = lo.getAsJsonArray("from").get(0).getAsDouble() < 8;
                double loOut = west ? -lo.getAsJsonArray("from").get(0).getAsDouble() : lo.getAsJsonArray("to").get(0).getAsDouble() - 16;
                double hiOut = west ? -hi.getAsJsonArray("from").get(0).getAsDouble() : hi.getAsJsonArray("to").get(0).getAsDouble() - 16;
                check(helper, hiOut > 0.25 && loOut > hiOut, "the plates stand out past the ramp's rail, the low knee's furthest: " + loOut + ", " + hiOut);
                check(helper, Math.abs(lo.getAsJsonObject("rotation").get("angle").getAsDouble()) == 22.5
                        && lo.getAsJsonObject("rotation").get("axis").getAsString().equals("x"), "laid along the bend's mitre");
                for (String corner : List.of("from", "to")) {
                    double dy = hi.getAsJsonArray(corner).get(1).getAsDouble() - lo.getAsJsonArray(corner).get(1).getAsDouble();
                    double dz = hi.getAsJsonArray(corner).get(2).getAsDouble() - lo.getAsJsonArray(corner).get(2).getAsDouble();
                    check(helper, Math.abs(dy - 16) < 1e-6 && Math.abs(dz - (climbs ? -16 : 16)) < 1e-6,
                            "the high knee's plate is the low knee's a block up and along: " + dy + ", " + dz);
                }
            }
            // the plates' corners, laid along the mitre, keep inside the rail's top and foot either side of the bend: under
            // the convex high knee's top line, over the low knee's foot (seven long, their corners stood a pixel over the
            // high knee's top as horns against the sky); and the high knee's mitre blocks close the notch the rails' square
            // ends leave in its top, up to their top corners and no higher, inside the flat rail's faces
            com.google.gson.JsonObject flatRail = named(lowModel, "rail").get(0);
            double foot = flatRail.getAsJsonArray("from").get(1).getAsDouble();
            double top = flatRail.getAsJsonArray("to").get(1).getAsDouble();
            double belt = ConveyorBeltBlock.HEIGHT;
            for (com.google.gson.JsonObject plate : highPlates) {
                for (double[] c : turnedCorners(plate)) {
                    double z = climbs ? c[1] : 16 - c[1];  // as a climbing slope has it
                    double line = Math.min(top + 16, belt + 16 + (top - belt) * Math.sqrt(2) - z);
                    check(helper, c[0] <= line + 1e-6, "a " + slope + " slope's high knee plate's corner stands over the rail's top: " + c[0] + " over " + line);
                }
            }
            for (com.google.gson.JsonObject plate : lowPlates) {
                for (double[] c : turnedCorners(plate)) {
                    double z = climbs ? c[1] : 16 - c[1];
                    double line = Math.max(foot, belt + 16 - z - (belt - foot) * Math.sqrt(2));
                    check(helper, c[0] >= line - 1e-6, "a " + slope + " slope's low knee plate's corner hangs under the rail's foot: " + c[0] + " under " + line);
                }
            }
            List<com.google.gson.JsonObject> mitres = named(highModel, "mitre");
            check(helper, mitres.size() == 2 && named(lowModel, "mitre").isEmpty(), "a mitre block on each rail at the high knee, none at the low");
            for (com.google.gson.JsonObject mitre : mitres) {
                boolean west = mitre.getAsJsonArray("from").get(0).getAsDouble() < 8;
                double in = west ? mitre.getAsJsonArray("from").get(0).getAsDouble() : 16 - mitre.getAsJsonArray("to").get(0).getAsDouble();
                double width = mitre.getAsJsonArray("to").get(0).getAsDouble() - mitre.getAsJsonArray("from").get(0).getAsDouble();
                check(helper, in > 0 && in + width < 2, "the mitre block is a hair in from the flat rail's faces: " + in + ", " + width);
                double highest = -1;
                for (double[] c : turnedCorners(mitre)) {
                    double z = climbs ? c[1] : 16 - c[1];
                    double line = Math.min(top + 16, belt + 16 + (top - belt) * Math.sqrt(2) - z);
                    check(helper, c[0] <= line + 1e-3, "the mitre block's corner stands over the rail's top: " + c[0] + " over " + line);
                    highest = Math.max(highest, c[0]);
                }
                check(helper, highest >= top + 16 - 1e-3, "the mitre block closes the notch up to the flat rail's top: " + highest);
            }
            String drum = "conveyor_belt_slope_" + slope + "_" + high;
            check(helper, named(DataTests.read("/assets/nooktech/models/block/" + drum + ".json"), "splice plate").isEmpty(), drum + " has no plate");
        }
        helper.succeed();
    }

    /**
     * The Loading Arm's item stands its turret and funnel on one dark mounting plate under both, so the funnel is no
     * loose box beside the turret; the placed arm has none (both stand on the machine's top).
     */
    static void armItemPlate(GameTestHelper helper) {
        com.google.gson.JsonObject item = DataTests.read("/assets/nooktech/models/block/loading_arm_item.json");
        List<com.google.gson.JsonObject> plates = named(item, "mounting plate");
        check(helper, plates.size() == 1, "the item has its mounting plate");
        com.google.gson.JsonObject plate = plates.get(0);
        check(helper, plate.getAsJsonArray("to").get(1).getAsDouble() == 0, "right under the turret's and the funnel's feet");
        for (String name : List.of("turret", "funnel")) {
            for (com.google.gson.JsonObject part : named(item, name)) {
                for (int axis : new int[] {0, 2}) {
                    check(helper, plate.getAsJsonArray("from").get(axis).getAsDouble() <= part.getAsJsonArray("from").get(axis).getAsDouble()
                            && plate.getAsJsonArray("to").get(axis).getAsDouble() >= part.getAsJsonArray("to").get(axis).getAsDouble(),
                            "the plate reaches under the whole " + name);
                }
            }
        }
        check(helper, named(DataTests.read("/assets/nooktech/models/block/loading_arm.json"), "mounting plate").isEmpty(), "the placed arm has none");
        helper.succeed();
    }

    /** The (y, z) of an element's corners, turned about x as its rotation turns them (as the game does: y toward z). */
    private static List<double[]> turnedCorners(com.google.gson.JsonObject element) {
        com.google.gson.JsonObject rotation = element.getAsJsonObject("rotation");
        double angle = Math.toRadians(rotation.get("angle").getAsDouble());
        double oy = rotation.getAsJsonArray("origin").get(1).getAsDouble();
        double oz = rotation.getAsJsonArray("origin").get(2).getAsDouble();
        List<double[]> out = new ArrayList<>();
        for (String yc : List.of("from", "to")) {
            for (String zc : List.of("from", "to")) {
                double dy = element.getAsJsonArray(yc).get(1).getAsDouble() - oy;
                double dz = element.getAsJsonArray(zc).get(2).getAsDouble() - oz;
                out.add(new double[] {oy + Math.cos(angle) * dy - Math.sin(angle) * dz, oz + Math.sin(angle) * dy + Math.cos(angle) * dz});
            }
        }
        return out;
    }

    /** A model's elements named {@code name}, in order. */
    private static List<com.google.gson.JsonObject> named(com.google.gson.JsonObject model, String name) {
        List<com.google.gson.JsonObject> out = new ArrayList<>();
        for (var e : model.getAsJsonArray("elements")) {
            com.google.gson.JsonObject element = e.getAsJsonObject();
            if (element.has("name") && element.get("name").getAsString().equals(name)) {
                out.add(element);
            }
        }
        return out;
    }

    /**
     * Whether a Motor that held {@code before} and holds {@code after} paid no more over {@code ticks} than its idling:
     * since Nookworks 1.2.2 a powered Motor runs on with no work, so a belt with nothing to carry costs it that, never a
     * machine's 20 FE/t. It is Nookworks' price for a tick with no job, by its energyUse alone whatever the workTime (its
     * idleEnergyExact).
     */
    private static boolean idleOnly(long before, long after, int ticks) {
        return before - after <= (long) Math.ceil(ticks * dev.nookworks.machine.MachineTuning.idleEnergyExact(MotorBlockEntity.IDLE_FE_PER_TICK)) + 1;
    }

}

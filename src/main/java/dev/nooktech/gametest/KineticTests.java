package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.kinetic.KineticHooks;
import dev.nooktech.kinetic.Kinetics;
import dev.nooktech.kinetic.MotorDrive;
import dev.nooktech.kinetic.Motors;
import dev.nooktech.kinetic.Spin;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.shaft.BevelGearboxBlock;
import dev.nooktech.shaft.ClutchBlock;
import dev.nooktech.shaft.ReversingGearBlock;
import dev.nooktech.shaft.ShaftBlock;
import dev.nooktech.shaft.ShaftBlockEntity;
import dev.nooktech.shaft.ShaftLine;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.drive.BeltKind;
import dev.nookworks.drive.Belts;
import dev.nookworks.drive.DriveWheelBlock;
import dev.nookworks.drive.DriveWheelBlockEntity;
import dev.nookworks.item.WrenchItem;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.oil.OilPressBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import dev.nookworks.sorter.SorterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Turning with a way and a speed (kinetic.Kinetics): the hooks into Nookworks' Motor and Drive Wheel are reached; the
 * gears say the way (a bevel pair, a reversing gear, a line's span); a speed gear in a Motor speeds the belt it drives
 * and draws more; an Auto Motor runs a belt the way it was laid from either side, settling on it, and a Forward one at its
 * right runs it back into the chest behind it; a settled Auto Motor settles anew where its belt is turned round or laid
 * again or it is turned itself, keeps its way where a Reversing Gear is set in its line, and from a save before it kept
 * what it settled on keeps its way too; a Reversing Gear sends a run back and redstone sets it straight; Motors
 * alike share a run, set against each other or at two speeds they stall (on a run and on a line of shafts); a fast belt
 * hands everything down into a hopper under it and takes its corners; a sorter under a belt takes only what it sorts;
 * a Motor's setting saves.
 */
final class KineticTests {
    private static final double ON_BELT = 1 + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05;

    static void register() {
        test("kinetic_hooks_reach_nookworks_motor_and_drive_wheel", 60, KineticTests::hooks);
        test("kinetic_a_motors_jade_lines_say_what_nookworks_says_of_it", 40, KineticTests::saysWhatNookworksSays);
        test("kinetic_spin_follows_the_gears", KineticTests::gears);
        test("kinetic_motor_speed_gear_speeds_its_belt_and_draws_more", 120, KineticTests::geared);
        test("kinetic_a_motors_speed_gears_are_gentle", 120, KineticTests::gentleGears);
        test("kinetic_a_gold_geared_motor_turns_its_machines_one_and_a_half_times", 400, KineticTests::goldTurns);
        test("kinetic_a_belt_of_0_2_keeps_its_saved_speed", KineticTests::oldBeltSpeed);
        test("kinetic_auto_motor_runs_a_belt_the_way_it_was_laid_from_its_right", 120, KineticTests::autoRight);
        test("kinetic_forward_motor_at_a_belts_right_runs_it_back_into_the_chest_behind", 120, KineticTests::forwardRight);
        test("kinetic_reversing_gear_sends_a_run_back_and_redstone_sets_it_straight", 240, KineticTests::reversing);
        test("kinetic_motors_alike_share_a_run", 120, KineticTests::sharing);
        test("kinetic_motors_set_against_each_other_stall", 100, KineticTests::opposed);
        test("kinetic_motors_at_two_speeds_stall", 100, KineticTests::twoSpeeds);
        test("kinetic_fast_belt_hands_everything_down_into_a_hopper", 160, KineticTests::handDown);
        test("kinetic_sorter_under_a_belt_takes_only_what_it_sorts", 240, KineticTests::sorter);
        test("kinetic_fast_belt_takes_its_corner_into_the_chest", 80, KineticTests::fastCorner);
        test("kinetic_shaft_line_with_motors_at_both_ends_turns_or_stalls", 120, KineticTests::twoEnded);
        test("kinetic_motor_setting_saves", 100, KineticTests::saves);
        test("kinetic_item_fed_onto_a_t_from_its_east_goes_on_along_it", 120, KineticTests::sideFed);
        test("kinetic_item_goes_off_an_open_run_end_facing_east", 80, KineticTests::offEnd);
        test("kinetic_a_motors_line_into_a_drive_wheel_runs_the_belts_on_its_wheels", 120, KineticTests::lineIntoWheel);
        test("kinetic_a_line_between_drive_wheels_runs_the_far_belt_till_its_clutch_is_thrown", 160, KineticTests::wheelToWheel);
        test("kinetic_a_motor_short_of_power_leaves_its_share_to_the_other", 120, KineticTests::starved);
        test("kinetic_a_disengaged_clutch_lets_its_belt_stand", 80, KineticTests::clutched);
        test("kinetic_fast_turning_is_drawn_at_most_four_times", 100, KineticTests::drawnAtMost);
        test("kinetic_auto_motor_follows_its_belt_turned_round_or_laid_again", 300, KineticTests::followsItsBelt);
        test("kinetic_auto_motor_turned_with_the_wrench_settles_anew", 200, KineticTests::motorTurned);
        test("kinetic_auto_motor_keeps_its_way_when_a_reversing_gear_is_set_in_its_line", 300, KineticTests::gearSetIn);
        test("kinetic_auto_motor_from_a_save_before_keeps_its_way", 160, KineticTests::savedBefore);
    }

    /** A Motor at {@code pos} with its shaft into {@code facing}, charged full. */
    private static MotorBlockEntity motor(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, facing));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        return motor;
    }

    private static void gear(MotorBlockEntity motor, Item gear) {
        motor.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(gear));
    }

    private static BlockState belt(Direction facing) {
        return TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, facing);
    }

    /** Belts carrying east along z = {@code z} at height {@code y}, from x = {@code from} to {@code to}. */
    private static void run(GameTestHelper helper, int from, int to, int y, int z) {
        for (int x = from; x <= to; x++) {
            place(helper, new BlockPos(x, y, z), belt(Direction.EAST));
        }
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        return helper.getBlockEntity(pos, ChestBlockEntity.class);
    }

    private static String readout(dev.nookworks.machine.Readout readout) {
        List<String> keys = new ArrayList<>();
        readout.readout(line -> keys.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString()));
        return String.join(",", keys);
    }

    private static boolean lit(MotorBlockEntity motor) {
        return motor.getBlockState().getValue(MotorBlock.POWERED);
    }

    /**
     * A Motor's Jade lines: what Nookworks has it say - with a Hand Quern before its level shaft, why that stands still -
     * and under that its way and speed; its screen is told of the quern too.
     */
    static void saysWhatNookworksSays(GameTestHelper helper) {
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 1), Direction.EAST);
        helper.setBlock(new BlockPos(2, 1, 1), dev.nookworks.registry.ModKitchen.HAND_QUERN.get());
        MotorBlockEntity bare = motor(helper, new BlockPos(1, 1, 4), Direction.EAST);
        helper.runAfterDelay(5, () -> {
            List<String> quern = new ArrayList<>();
            motor.jade(line -> quern.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString()));
            List<String> nothing = new ArrayList<>();
            bare.jade(line -> nothing.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString()));
            check(helper, quern.size() == 2 && quern.get(0).equals("nookworks.motor.quern_from_side") && quern.get(1).startsWith("gui.nooktech.motor.turn"),
                    "Nookworks' word of the quern, then its way and speed: " + quern);
            check(helper, nothing.size() == 2 && nothing.get(0).equals(dev.nookworks.machine.MachineStatus.NOTHING_ON_SHAFT.translationKey()),
                    "with nothing on its shaft, so: " + nothing);
            check(helper, KineticHooks.quernFromSide(motor) && !KineticHooks.quernFromSide(bare), "its screen is told of the quern");
            helper.succeed();
        });
    }

    /**
     * A Motor turning a Drive Wheel: its tick reaches the stall and the geared-turns hooks (the wheel's belt is a machine
     * to it only with one; the turn hook is reached by a belt run), its client tick, shaft angle and Jade lines theirs, and
     * the wheel's client tick, angle and belt travel theirs - each hook a mixin into Nookworks that a Nookworks update
     * could move out from under (they are written to be skipped where they miss, so this is how a miss is seen).
     */
    static void hooks(GameTestHelper helper) {
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 3), Direction.EAST);
        helper.setBlock(new BlockPos(2, 1, 3), ModOil.DRIVE_WHEEL.get().defaultBlockState().setValue(DriveWheelBlock.FACING, Direction.EAST));
        DriveWheelBlockEntity wheel = helper.getBlockEntity(new BlockPos(2, 1, 3), DriveWheelBlockEntity.class);
        run(helper, 1, 3, 1, 5);
        motor(helper, new BlockPos(2, 1, 4), Direction.SOUTH);
        helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 5.5));
        helper.runAfterDelay(40, () -> {
            MotorBlockEntity.clientTick(helper.getLevel(), motor.getBlockPos(), motor.getBlockState(), motor);
            motor.shaftDegrees(0.5F);
            motor.jade(line -> {});
            DriveWheelBlockEntity.clientTick(helper.getLevel(), wheel.getBlockPos(), wheel.getBlockState(), wheel);
            wheel.shaftDegrees(0.5F);
            wheel.beltTravel(0.5F);
            List<String> missed = new ArrayList<>();
            for (KineticHooks.Hook hook : KineticHooks.Hook.values()) {
                if (!KineticHooks.reached(hook)) {
                    missed.add(hook.name());
                }
            }
            check(helper, missed.isEmpty(), "every hook into Nookworks reached; missed: " + missed);
            helper.succeed();
        });
    }

    /**
     * The way through each gear: a bevel pair turns an output on one side of its input the other way to one on the
     * opposite side, and straight through as it came; a Motor turns clockwise seen from its shaft's end whichever way it
     * points; a belt's drums turn to carry the way it was laid; and a line's span says what its gears make of the turning -
     * a Reversing Gear the other way, or straight through while powered.
     */
    static void gears(GameTestHelper helper) {
        check(helper, Spin.bevel(Direction.WEST, Direction.SOUTH, 1) == -Spin.bevel(Direction.WEST, Direction.NORTH, 1),
                "outputs either side of a bevel's input turn opposite ways");
        check(helper, Spin.bevel(Direction.WEST, Direction.EAST, 1) == 1, "straight through a bevel box, as it came");
        check(helper, Spin.motor(Direction.EAST, 1, 1) == -Spin.motor(Direction.WEST, 1, 1),
                "Motors facing each other turn opposite ways about their axis, each clockwise from its own shaft");
        check(helper, Spin.motor(Direction.NORTH, 1, 4) == 4 && Spin.motor(Direction.NORTH, -1, 4) == -4, "speed and sense");
        check(helper, Spin.forward(Direction.NORTH) == -1 && Spin.forward(Direction.SOUTH) == 1, "a belt's drums turn so its top goes its way");
        // a line: shaft, reversing gear, shaft along x
        helper.setBlock(new BlockPos(1, 1, 3), TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        helper.setBlock(new BlockPos(2, 1, 3), TecBlocks.REVERSING_GEAR.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        helper.setBlock(new BlockPos(3, 1, 3), TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        ShaftLine.Span span = ShaftLine.span(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 3)), Direction.WEST);
        check(helper, span != null && span.turn() == -1 && span.pieces() == 3, "through a Reversing Gear, the other way: " + span);
        helper.setBlock(new BlockPos(2, 1, 3), TecBlocks.REVERSING_GEAR.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X)
                .setValue(ReversingGearBlock.POWERED, true));
        span = ShaftLine.span(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 3)), Direction.WEST);
        check(helper, span != null && span.turn() == 1, "powered, straight through: " + span);
        // a bevel box round a corner: west in, north out
        helper.setBlock(new BlockPos(2, 1, 3), TecBlocks.BEVEL_GEARBOX.get().defaultBlockState()
                .setValue(BevelGearboxBlock.INPUT, Direction.WEST).setValue(BevelGearboxBlock.OUTPUT, Direction.NORTH));
        span = ShaftLine.span(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 3)), Direction.WEST);
        check(helper, span != null && span.turn() == Spin.bevel(Direction.WEST, Direction.NORTH, 1), "round a bevel box as its pair turns: " + span);
        // and a Hobson's Joint round the same corner: its rods carry the turning on round the bend, as the bevel pair does
        helper.setBlock(new BlockPos(2, 1, 3), TecBlocks.HOBSON_JOINT.get().defaultBlockState()
                .setValue(BevelGearboxBlock.INPUT, Direction.WEST).setValue(BevelGearboxBlock.OUTPUT, Direction.NORTH));
        span = ShaftLine.span(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 3)), Direction.WEST);
        check(helper, span != null && span.turn() == Spin.bevel(Direction.WEST, Direction.NORTH, 1), "round a Hobson's Joint as round a bevel pair: " + span);
        helper.succeed();
    }

    /**
     * A diamond speed gear in a Motor: the belt it drives carries twice a bare Motor's pace (a quarter block a tick) - a
     * Motor's gears are gentler than a machine's (Upgrades.MOTOR_SPEED) - and an idle Motor so geared draws its idling
     * 2.4 times over.
     */
    static void geared(GameTestHelper helper) {
        run(helper, 1, 6, 1, 3);
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        gear(motor, ModItems.DIAMOND_SORTER_GEAR.get());
        MotorBlockEntity idle = motor(helper, new BlockPos(6, 1, 6), Direction.SOUTH);
        gear(idle, ModItems.DIAMOND_SORTER_GEAR.get());
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 3.5));
        double[] at = new double[1];
        int[] spent = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.relativeVec(apple.position()).x > 2.0, "the run starts"))
                .thenExecute(() -> {
                    at[0] = apple.getX();
                    spent[0] = idle.energyStored();
                })
                .thenExecuteAfter(2, () -> {
                    double went = apple.getX() - at[0];
                    check(helper, Math.abs(went - 2 * 2 * ConveyorBeltBlockEntity.SPEED) < 0.04, "twice a bare Motor's pace: " + went + " in 2 ticks");
                    check(helper, beltAtRunsAt(helper, new BlockPos(3, 1, 3)) == 2 * Spin.BARE, "the run's speed is the gear's in a Motor, x2");
                })
                .thenExecuteAfter(20, () -> {
                    int drew = spent[0] - idle.energyStored();
                    double expected = 22 * MotorBlockEntity.IDLE_FE_PER_TICK * 2.4;
                    check(helper, Math.abs(drew - expected) <= expected * 0.12, "an idle geared Motor draws 2.4 times its idling: " + drew + " for " + expected);
                })
                .thenSucceed();
    }

    /**
     * A Motor's four speed gears are gentler than a machine's (the user, 2026-11-03): x1.5, x2, x3, x4 for gold, diamond,
     * netherite, velarium, drawing x1.7, x2.4, x3.9, x5.6 - its number in half turns 3, 4, 6, 8, its rpm 45 to 120, x1.5
     * turning its machines once and twice by turns - while the same gears in a machine keep their x2 to x16. And live, a
     * gold gear runs its belt at x1.5: an apple carried a bare Motor's pace and a half.
     */
    static void gentleGears(GameTestHelper helper) {
        Item[] gears = {ModItems.GOLD_SORTER_GEAR.get(), ModItems.DIAMOND_SORTER_GEAR.get(), ModItems.NETHERITE_SORTER_GEAR.get(),
                ModItems.VELARIUM_SORTER_GEAR.get()};
        double[] speeds = {1.5, 2, 3, 4};
        double[] energies = {1.7, 2.4, 3.9, 5.6};
        double[] machine = {2, 4, 8, 16};
        for (int i = 0; i < gears.length; i++) {
            dev.nooktech.upgrade.SpeedGear gear = dev.nooktech.upgrade.SpeedGear.of(new ItemStack(gears[i]));
            dev.nooktech.upgrade.Upgrades.Factor motor = dev.nooktech.upgrade.Upgrades.motorGear(gear);
            check(helper, gear != null && motor.speed() == speeds[i] && motor.energy() == energies[i],
                    gears[i] + " in a Motor: x" + speeds[i] + " for x" + energies[i] + ", not " + motor);
            check(helper, gear.speed() == machine[i], gears[i] + " in a machine keeps x" + machine[i] + ": " + gear.speed());
        }
        check(helper, Spin.rpm(Spin.BARE) == 30 && Spin.rpm(3) == 45 && Spin.rpm(8) == 120, "30 rpm bare, 45 at x1.5, 120 at x4");
        run(helper, 1, 6, 1, 3);
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        // its turns ten ticks apart, all even: x1.5 turns its machines once, then twice, carrying the half between
        MotorBlockEntity counted = motor(helper, new BlockPos(6, 1, 1), Direction.SOUTH);
        check(helper, Motors.turns(counted, 3, 10) + Motors.turns(counted, 3, 20) == 3 && Motors.turns(counted, 3, 20) == 2
                        && Motors.turns(counted, 3, 30) + Motors.turns(counted, 3, 40) == 3,
                "x1.5 turns its machines three times in two of its turns, counted once a tick however many machines ask");
        check(helper, Motors.turns(counted, 8, 50) == 4 && Motors.turns(counted, Spin.BARE, 60) == 1, "x4 four times a turn, bare once");
        gear(motor, ModItems.GOLD_SORTER_GEAR.get());
        check(helper, Motors.speed(motor) == 3, "a gold-geared Motor's number is three half turns: " + Motors.speed(motor));
        MotorBlockEntity velarium = motor(helper, new BlockPos(6, 1, 6), Direction.SOUTH);
        gear(velarium, ModItems.VELARIUM_SORTER_GEAR.get());
        check(helper, Motors.speed(velarium) == 4 * Spin.BARE && dev.nooktech.upgrade.Upgrades.factor(velarium).energy() == 5.6,
                "a velarium-geared Motor turns x4 for x5.6 the power: " + Motors.speed(velarium) + ", " + dev.nooktech.upgrade.Upgrades.factor(velarium));
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 3.5));
        double[] at = new double[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.relativeVec(apple.position()).x > 2.0, "the run starts"))
                .thenExecute(() -> at[0] = apple.getX())
                .thenExecuteAfter(4, () -> {
                    double went = apple.getX() - at[0];
                    check(helper, Math.abs(went - 4 * 1.5 * ConveyorBeltBlockEntity.SPEED) < 0.05, "a bare Motor's pace and a half: " + went + " in 4 ticks");
                    check(helper, beltAtRunsAt(helper, new BlockPos(3, 1, 3)) == 3, "the run's number is three half turns");
                })
                .thenSucceed();
    }

    /**
     * A gold-geared Motor turns a hand-worked machine x1.5 on average, straight against it and through a line of Shafts
     * alike (Nookworks' Motor turns every ten ticks, so the half turn is carried from turn to turn: read off the game
     * time's parity, which never changed between its turns, it turned them x1 or x2): three Oil Presses pressing pumpkin
     * seeds, one under a bare Motor to count against, each pressed turn counted (two turns a seed, 50 mB of oil each).
     */
    static void goldTurns(GameTestHelper helper) {
        MotorBlockEntity bare = motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        OilPressBlockEntity bared = seededPress(helper, new BlockPos(2, 2, 1));
        MotorBlockEntity direct = motor(helper, new BlockPos(1, 2, 3), Direction.EAST);
        gear(direct, ModItems.GOLD_SORTER_GEAR.get());
        OilPressBlockEntity straight = seededPress(helper, new BlockPos(2, 2, 3));
        MotorBlockEntity lined = motor(helper, new BlockPos(1, 2, 5), Direction.EAST);
        gear(lined, ModItems.GOLD_SORTER_GEAR.get());
        helper.setBlock(new BlockPos(2, 2, 5), TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        helper.setBlock(new BlockPos(3, 2, 5), TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        OilPressBlockEntity throughLine = seededPress(helper, new BlockPos(4, 2, 5));
        OilPressBlockEntity[] presses = {bared, straight, throughLine};
        MotorBlockEntity[] motors = {bare, direct, lined};
        int[] from = new int[3];
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    for (int i = 0; i < 3; i++) {
                        from[i] = pressedTurns(presses[i]);
                    }
                })
                .thenExecuteAfter(120, () -> {
                    for (MotorBlockEntity motor : motors) {
                        motor.energy().set((int) motor.energy().getCapacityAsLong());
                    }
                })
                .thenExecuteAfter(120, () -> {
                    int base = pressedTurns(bared) - from[0];
                    check(helper, base >= 12, "the bare Motor's press turned once a turn: " + base);
                    String[] names = {"", "straight against it", "through a line of Shafts"};
                    for (int i = 1; i < 3; i++) {
                        int turned = pressedTurns(presses[i]) - from[i];
                        double ratio = turned / (double) base;
                        check(helper, ratio > 1.35 && ratio < 1.65,
                                "a gold-geared Motor turns its press x1.5 " + names[i] + ": " + turned + " turns to the bare one's " + base);
                    }
                })
                .thenSucceed();
    }

    /**
     * A belt saved by 0.2 kept its run's speed in whole Motor turns ("speed"); the number counts half turns now: read as
     * the turns they were - x1.5 nowhere then, so 1 and 3 whole turns are 2 and 6 half turns, back ones too, and a gear's
     * x16 of then the fastest a Motor turns a run now (x4) - and saved again in half turns under a key of their own, which
     * loads as it was saved.
     */
    static void oldBeltSpeed(GameTestHelper helper) {
        net.minecraft.core.HolderLookup.Provider registries = helper.getLevel().registryAccess();
        int[][] cases = {{3, 6}, {1, 2}, {-1, -2}, {16, 8}};
        for (int i = 0; i < cases.length; i++) {
            BlockPos pos = new BlockPos(1 + i, 1, 1);
            place(helper, pos, belt(Direction.EAST));
            ConveyorBeltBlockEntity belt = helper.getBlockEntity(pos, ConveyorBeltBlockEntity.class);
            net.minecraft.nbt.CompoundTag old = belt.saveWithoutMetadata(registries);
            old.remove("speed_half_turns");
            old.putInt("speed", cases[i][0]);
            belt.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, old));
            check(helper, belt.speed() == cases[i][1], "0.2's " + cases[i][0] + " whole turns load as " + cases[i][1] + " half turns: " + belt.speed());
            net.minecraft.nbt.CompoundTag saved = belt.saveWithoutMetadata(registries);
            check(helper, saved.getIntOr("speed_half_turns", 0) == cases[i][1] && !saved.contains("speed"),
                    "saved again in half turns under its own key: " + saved);
            BlockPos again = new BlockPos(1 + i, 1, 3);
            place(helper, again, belt(Direction.EAST));
            ConveyorBeltBlockEntity reloaded = helper.getBlockEntity(again, ConveyorBeltBlockEntity.class);
            reloaded.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, saved));
            check(helper, reloaded.speed() == cases[i][1], "and loads as saved: " + reloaded.speed());
        }
        helper.succeed();
    }

    private static OilPressBlockEntity seededPress(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModOil.OIL_PRESS.get());
        OilPressBlockEntity press = helper.getBlockEntity(pos, OilPressBlockEntity.class);
        press.setItem(OilPressBlockEntity.INPUT, new ItemStack(Items.PUMPKIN_SEEDS, 64));
        return press;
    }

    /** The turns a press pressing pumpkin seeds has been given: two a seed (50 mB of oil each), and those on the seed on it. */
    private static int pressedTurns(OilPressBlockEntity press) {
        dev.nookworks.oil.PressingRecipe recipe = dev.nookworks.oil.PressingRecipe.of(new ItemStack(Items.PUMPKIN_SEEDS));
        return press.stored() / recipe.oil() * recipe.turns() + press.turns();
    }

    private static int beltAtRunsAt(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, ConveyorBeltBlockEntity.class).speed();
    }

    /**
     * An Auto Motor at a belt's right, whose forward turning would carry it back: it settles reversed, and the run carries
     * the way it was laid into the chest ahead.
     */
    static void autoRight(GameTestHelper helper) {
        run(helper, 1, 4, 1, 3);
        ChestBlockEntity chest = chest(helper, new BlockPos(5, 1, 3));
        MotorBlockEntity motor = motor(helper, new BlockPos(2, 1, 4), Direction.NORTH);
        helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 3.5));
        helper.succeedWhen(() -> {
            check(helper, countIn(chest, Items.APPLE) == 1, "carried the way it was laid into the chest ahead");
            check(helper, Motors.fixedSense(motor) == -1, "settled reversed: " + Motors.fixedSense(motor));
        });
    }

    /** A Forward Motor at a belt's right turns its drums back against the way it was laid: the run carries back into the chest behind it. */
    static void forwardRight(GameTestHelper helper) {
        run(helper, 2, 4, 1, 3);
        ChestBlockEntity behind = chest(helper, new BlockPos(1, 1, 3));
        ChestBlockEntity ahead = chest(helper, new BlockPos(5, 1, 3));
        MotorBlockEntity motor = motor(helper, new BlockPos(3, 1, 4), Direction.NORTH);
        Motors.setTurn(motor, MotorDrive.Turn.FORWARD);
        helper.spawnItem(Items.APPLE, new Vec3(3.5, ON_BELT, 3.5));
        helper.succeedWhen(() -> {
            check(helper, countIn(behind, Items.APPLE) == 1 && countIn(ahead, Items.APPLE) == 0, "carried back into the chest behind");
            check(helper, beltAtRunsAt(helper, new BlockPos(3, 1, 3)) == -Spin.BARE, "the run goes back against the way it was laid");
        });
    }

    /**
     * A Motor's line into a belt's side through a Reversing Gear: Auto, it settles so the run carries ahead; a redstone
     * signal sets the gear straight through, and the run carries back into the chest behind.
     */
    static void reversing(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(3, 1, 4));
        run(helper, 2, 4, 1, 3);
        ChestBlockEntity behind = chest(helper, new BlockPos(1, 1, 3));
        ChestBlockEntity ahead = chest(helper, new BlockPos(5, 1, 3));
        helper.setBlock(new BlockPos(3, 1, 4), TecBlocks.REVERSING_GEAR.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.Z));
        helper.setBlock(new BlockPos(3, 1, 5), TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.Z));
        place(helper, new BlockPos(3, 1, 3), belt(Direction.EAST));
        motor(helper, new BlockPos(3, 1, 6), Direction.NORTH);
        helper.spawnItem(Items.APPLE, new Vec3(3.5, ON_BELT, 3.5));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, countIn(ahead, Items.APPLE) == 1, "first into the chest ahead"))
                .thenExecute(() -> {
                    check(helper, !TecGameTests.earned(helper, near, TecTriggers.REVERSED), "nothing thrown yet, About Turn not earned");
                    helper.setBlock(new BlockPos(2, 1, 4), Blocks.REDSTONE_BLOCK);
                    check(helper, TecGameTests.earned(helper, near, TecTriggers.REVERSED),
                            "a signal throwing it while its line turns earns About Turn near it");
                    helper.spawnItem(Items.APPLE, new Vec3(3.5, ON_BELT, 3.5));
                })
                .thenWaitUntil(() -> check(helper, countIn(behind, Items.APPLE) == 1, "set straight, the run carries back into the chest behind"))
                .thenSucceed();
    }

    /**
     * Two Motors at one run's left, both turning it forward: they share its load, taking turns - each draws about half of
     * what one alone would, and the run carries as one.
     */
    static void sharing(GameTestHelper helper) {
        run(helper, 1, 6, 1, 3);
        MotorBlockEntity a = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        MotorBlockEntity b = motor(helper, new BlockPos(5, 1, 2), Direction.SOUTH);
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 3.5));
        int[] spent = new int[2];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.relativeVec(apple.position()).x > 1.8, "the run starts"))
                .thenExecute(() -> {
                    spent[0] = a.energyStored();
                    spent[1] = b.energyStored();
                })
                .thenExecuteAfter(20, () -> {
                    int drewA = spent[0] - a.energyStored();
                    int drewB = spent[1] - b.energyStored();
                    int alone = 20 * MotorBlockEntity.FE_PER_TICK;
                    check(helper, drewA > alone * 0.35 && drewA < alone * 0.75 && drewB > alone * 0.35 && drewB < alone * 0.75,
                            "each draws about half the run's work: " + drewA + " and " + drewB + " of " + alone);
                    check(helper, !Kinetics.stalled(helper.getLevel(), a) && !Kinetics.stalled(helper.getLevel(), b), "neither stalled");
                    check(helper, KineticHooks.turning(a) && KineticHooks.turning(b), "both turning, as their screens are told");
                })
                .thenSucceed();
    }

    /**
     * Two Motors set Forward at the left and right of one run turn its drums opposite ways: they stall each other - neither
     * turns, the run stands with the apple where it was, and the belt says why.
     */
    static void opposed(GameTestHelper helper) {
        run(helper, 1, 4, 1, 3);
        MotorBlockEntity a = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        MotorBlockEntity b = motor(helper, new BlockPos(4, 1, 4), Direction.NORTH);
        Motors.setTurn(a, MotorDrive.Turn.FORWARD);
        Motors.setTurn(b, MotorDrive.Turn.FORWARD);
        stalls(helper, a, b);
    }

    /** Two Auto Motors on one run, one with a gold speed gear: at two speeds they stall each other. */
    static void twoSpeeds(GameTestHelper helper) {
        run(helper, 1, 4, 1, 3);
        MotorBlockEntity a = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        MotorBlockEntity b = motor(helper, new BlockPos(4, 1, 2), Direction.SOUTH);
        gear(b, ModItems.GOLD_SORTER_GEAR.get());
        stalls(helper, a, b);
    }

    private static void stalls(GameTestHelper helper, MotorBlockEntity a, MotorBlockEntity b) {
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(2.5, ON_BELT, 3.5));
        double x = apple.getX();
        helper.runAfterDelay(30, () -> {
            check(helper, Kinetics.stalled(helper.getLevel(), a) && Kinetics.stalled(helper.getLevel(), b), "both stalled");
            check(helper, !lit(a) && !lit(b), "neither turns");
            check(helper, !KineticHooks.turning(a) && !KineticHooks.turning(b), "neither turning, as their screens are told");
            check(helper, Math.abs(apple.getX() - x) < 0.05, "the run stands: the apple went " + (apple.getX() - x));
            check(helper, readout(helper.getBlockEntity(new BlockPos(2, 1, 3), ConveyorBeltBlockEntity.class)).contains("conveyor_belt.jammed"),
                    "the belt says its Motors are set against each other");
            helper.succeed();
        });
    }

    /**
     * A belt run at four times a bare Motor's pace (a velarium gear in its Motor) over a hopper: every apple set on it is handed down into the hopper
     * as it passes the belt's middle - none carried past to the chest at the run's end.
     */
    static void handDown(GameTestHelper helper) {
        run(helper, 1, 5, 2, 3);
        HopperBlockEntity hopper = hopper(helper, new BlockPos(3, 1, 3));
        ChestBlockEntity chest = chest(helper, new BlockPos(6, 2, 3));
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 2, 2), Direction.SOUTH);
        gear(motor, ModItems.VELARIUM_SORTER_GEAR.get());
        for (int i = 0; i < 8; i++) {
            helper.spawnItem(Items.APPLE, new Vec3(1.15 + i * 0.1, 2 + ON_BELT - 1, 3.5));
        }
        helper.succeedWhen(() -> {
            check(helper, countIn(hopper, Items.APPLE) == 8, "every apple handed down into the hopper: " + countIn(hopper, Items.APPLE));
            check(helper, countIn(chest, Items.APPLE) == 0, "none carried past it");
        });
    }

    private static HopperBlockEntity hopper(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.HOPPER);
        return helper.getBlockEntity(pos, HopperBlockEntity.class);
    }

    /**
     * An Item Sorter under a belt, set to sort apples: it takes the apples off the belt and lets the cobblestone ride on
     * into the chest at the run's end - a sorting line, where under a chest it takes everything.
     */
    static void sorter(GameTestHelper helper) {
        run(helper, 1, 5, 2, 3);
        helper.setBlock(new BlockPos(3, 1, 3), ModBlocks.ITEM_SORTER.get());
        SorterBlockEntity sorter = helper.getBlockEntity(new BlockPos(3, 1, 3), SorterBlockEntity.class);
        sorter.filter().setItem(0, new ItemStack(Items.APPLE));
        ChestBlockEntity chest = chest(helper, new BlockPos(6, 2, 3));
        motor(helper, new BlockPos(1, 2, 2), Direction.SOUTH);
        for (int i = 0; i < 3; i++) {
            helper.spawnItem(Items.APPLE, new Vec3(1.2 + i * 0.25, 2 + ON_BELT - 1, 3.5));
        }
        helper.runAfterDelay(30, () -> {
            for (int i = 0; i < 3; i++) {
                helper.spawnItem(Items.COBBLESTONE, new Vec3(1.2 + i * 0.25, 2 + ON_BELT - 1, 3.5));
            }
        });
        helper.succeedWhen(() -> {
            check(helper, countIn(chest, Items.COBBLESTONE) == 3, "the cobblestone rides on into the chest: " + countIn(chest, Items.COBBLESTONE));
            check(helper, countIn(chest, Items.APPLE) == 0, "the apples taken off by the sorter");
        });
    }

    /** A run at four times a bare Motor's pace (a velarium gear in its Motor) round a corner: the apple keeps to the belt round it into the chest. */
    static void fastCorner(GameTestHelper helper) {
        run(helper, 1, 3, 1, 2);
        place(helper, new BlockPos(4, 1, 2), belt(Direction.SOUTH));
        place(helper, new BlockPos(4, 1, 3), belt(Direction.SOUTH));
        place(helper, new BlockPos(4, 1, 4), belt(Direction.SOUTH));
        ChestBlockEntity chest = chest(helper, new BlockPos(4, 1, 5));
        MotorBlockEntity motor = motor(helper, new BlockPos(2, 1, 1), Direction.SOUTH);
        gear(motor, ModItems.VELARIUM_SORTER_GEAR.get());
        helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 2.5));
        helper.succeedWhen(() -> {
            check(helper, countIn(chest, Items.APPLE) == 1, "round the corner into the chest");
            check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "nothing gone off the belt");
        });
    }

    /**
     * A line of shafts with a Motor at each end: both Auto, they settle to turn it alike and both run, the line saying it
     * is turned from both ends and how fast - one run dry, from the one end only; set both Forward, they turn it opposite
     * ways (each clockwise from its own shaft) and stall, the line saying so in a warning; both run dry, it says neither
     * turns it.
     */
    static void twoEnded(GameTestHelper helper) {
        MotorBlockEntity a = motor(helper, new BlockPos(1, 1, 3), Direction.EAST);
        for (int x = 2; x <= 4; x++) {
            helper.setBlock(new BlockPos(x, 1, 3), TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        }
        MotorBlockEntity b = motor(helper, new BlockPos(5, 1, 3), Direction.WEST);
        ShaftBlockEntity middle = helper.getBlockEntity(new BlockPos(3, 1, 3), ShaftBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    check(helper, lit(a) && lit(b) && !Kinetics.stalled(helper.getLevel(), a), "both Auto: they turn it together");
                    check(helper, ShaftLine.of(helper.getLevel(), helper.absolutePos(new BlockPos(3, 1, 3))).status() == ShaftLine.Status.TWO_DRIVES,
                            "the line says it has a drive at both ends");
                    check(helper, readout(middle).equals("gui.nooktech.shaft.two_drives_turning"), "and that both turn it: " + readout(middle));
                    b.energy().set(0);
                    check(helper, readout(middle).equals("gui.nooktech.shaft.two_drives_one_turning"),
                            "one run dry, that the other turns it alone: " + readout(middle));
                    b.energy().set((int) b.energy().getCapacityAsLong());
                    Motors.setTurn(a, MotorDrive.Turn.FORWARD);
                    Motors.setTurn(b, MotorDrive.Turn.FORWARD);
                })
                .thenExecuteAfter(30, () -> {
                    check(helper, Kinetics.stalled(helper.getLevel(), a) && !lit(a) && !lit(b), "both Forward, they stall each other");
                    check(helper, readout(middle).equals("gui.nooktech.shaft.two_drives_stalled"), "the line says they stall it: " + readout(middle));
                    a.energy().set(0);
                    b.energy().set(0);
                    check(helper, readout(middle).equals("gui.nooktech.shaft.two_drives_still"), "both run dry, that neither turns it: " + readout(middle));
                })
                .thenSucceed();
    }

    /**
     * A run on a Motor with a velarium speed gear - four times a bare Motor's pace (Upgrades.MOTOR_SPEED) - is drawn
     * turning no faster than the eye can follow: the Motor's shaft at four times a bare Motor's (Spin.DRAWN_MOST, all a
     * Motor turns now), the belt's drums at their bare-Motor pace (ConveyorBeltBlockEntity.DRUMS_DRAWN_MOST) - faster, their square ends strobed backward - while
     * what the run carries goes at its speed.
     */
    static void drawnAtMost(GameTestHelper helper) {
        check(helper, Spin.drawn(16) == Spin.DRAWN_MOST && Spin.drawn(-8) == -Spin.DRAWN_MOST && Spin.drawn(2) == 2 && Spin.drawn(0) == 0,
                "a spin is drawn at its way, four turns (eight halves) at most");
        run(helper, 1, 3, 1, 3);
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        gear(motor, ModItems.VELARIUM_SORTER_GEAR.get());
        ConveyorBeltBlockEntity belt = helper.getBlockEntity(new BlockPos(1, 1, 3), ConveyorBeltBlockEntity.class);
        float[] drums = new float[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(1, 1, 3)).getValue(ConveyorBeltBlock.RUNNING) && lit(motor),
                        "the run turns"))
                .thenExecute(() -> {
                    check(helper, belt.speed() == 4 * Spin.BARE, "the run goes at the gear's speed in a Motor, x4: " + belt.speed());
                    drums[0] = belt.drumDegrees(0);
                    for (int i = 0; i < 40; i++) {
                        MotorBlockEntity.clientTick(helper.getLevel(), motor.getBlockPos(), motor.getBlockState(), motor);
                    }
                    float step = Math.abs(motor.shaftDegrees(1) - motor.shaftDegrees(0));
                    check(helper, Math.abs(step - Spin.degrees(Spin.DRAWN_MOST)) < 0.5F,
                            "its Motor's shaft is drawn going round four times a bare Motor's pace: " + step + " degrees a tick");
                })
                .thenExecuteAfter(4, () -> {
                    float turned = ((belt.drumDegrees(0) - drums[0]) % 360 + 360) % 360;
                    float expected = 4 * ConveyorBeltBlockEntity.DRUMS_DRAWN_MOST % 360;
                    check(helper, Math.abs(turned - expected) < 0.5F, "its drums are drawn at their bare-Motor pace: " + turned + " in 4 ticks, not " + expected);
                })
                .thenSucceed();
    }

    /**
     * A Motor's setting and the way it settled on save with it, and stepping its setting back to Auto settles it anew; a
     * belt its Motor drives back saves its run's way, and has its chunk saved again where its run turns round.
     */
    static void saves(GameTestHelper helper) {
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 1), Direction.EAST);
        Motors.setTurn(motor, MotorDrive.Turn.REVERSE);
        JsonElement json = MotorDrive.CODEC.codec().encodeStart(JsonOps.INSTANCE, Motors.drive(motor)).getOrThrow();
        MotorDrive back = MotorDrive.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
        check(helper, back.turn() == MotorDrive.Turn.REVERSE, "the setting saves: " + json);
        check(helper, Motors.turn(motor).next() == MotorDrive.Turn.AUTO, "the button steps on round to Auto");
        Motors.setTurn(motor, MotorDrive.Turn.AUTO);
        check(helper, Motors.fixedSense(motor) == 0 && Motors.drive(motor).isDefault(), "set to Auto again, it settles anew");
        // a run its Motor drives back keeps its way through a save, so it starts again back
        run(helper, 1, 3, 1, 5);
        MotorBlockEntity driver = motor(helper, new BlockPos(1, 1, 4), Direction.SOUTH);
        Motors.setTurn(driver, MotorDrive.Turn.REVERSE);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, beltAtRunsAt(helper, new BlockPos(3, 1, 5)) < 0, "reversed, its Motor drives the run back"))
                .thenExecute(() -> {
                    ConveyorBeltBlockEntity loaded = SaveTests.reload(helper, new BlockPos(3, 1, 5), ConveyorBeltBlockEntity.class);
                    check(helper, loaded.speed() < 0, "a belt driven back keeps its way through a save: " + loaded.speed());
                    // turned round while it runs, it changes no block state: the belt itself has its chunk written again
                    ConveyorBeltBlockEntity belt = helper.getBlockEntity(new BlockPos(3, 1, 5), ConveyorBeltBlockEntity.class);
                    var chunk = helper.getLevel().getChunkAt(belt.getBlockPos());
                    chunk.tryMarkSaved();
                    belt.kinetic(-belt.speed(), true, false, false, false, false, false, helper.getLevel().getGameTime());
                    check(helper, chunk.isUnsaved(), "a belt whose run turns round is saved again");
                })
                .thenSucceed();
    }

    /**
     * A run north into a chest, fed from its east side round a T: the apple set on the feeder goes on along the run into
     * the chest (handed on at the seam, its middle on the seam, it lay there for good).
     */
    static void sideFed(GameTestHelper helper) {
        for (int z = 1; z <= 3; z++) {
            place(helper, new BlockPos(2, 1, z), belt(Direction.NORTH));
        }
        place(helper, new BlockPos(3, 1, 2), belt(Direction.WEST));
        place(helper, new BlockPos(2, 1, 1), belt(Direction.NORTH));
        ChestBlockEntity chest = chest(helper, new BlockPos(2, 1, 0));
        motor(helper, new BlockPos(1, 1, 3), Direction.EAST);
        helper.spawnItem(Items.APPLE, new Vec3(3.5, ON_BELT, 2.5));
        helper.succeedWhen(() -> check(helper, countIn(chest, Items.APPLE) == 1, "fed from the east, on along the run into the chest"));
    }

    /** A run east with nothing past its end: the apple goes off it (it stood on the edge, its middle on the seam). */
    static void offEnd(GameTestHelper helper) {
        run(helper, 1, 3, 1, 3);
        motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 3.5));
        helper.succeedWhen(() -> check(helper, helper.relativeVec(apple.position()).x > 4.05 && helper.relativeVec(apple.position()).y < 1.4,
                "off the end and down: " + helper.relativeVec(apple.position())));
    }

    private static DriveWheelBlockEntity wheel(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModOil.DRIVE_WHEEL.get().defaultBlockState().setValue(DriveWheelBlock.FACING, Direction.EAST));
        return helper.getBlockEntity(pos, DriveWheelBlockEntity.class);
    }

    private static boolean turning(DriveWheelBlockEntity wheel) {
        return wheel.getBlockState().getValue(DriveWheelBlock.TURNING);
    }

    /**
     * The user's layout (2026-10-31): a Motor's line of Shafts into a Drive Wheel at a belt's side, that wheel belted up to
     * another at a second belt's side. The line is an axle: both wheels go round and both belts carry, the Motor paying
     * for them as for its own wheels' (a line into a wheel turned nothing before).
     */
    static void lineIntoWheel(GameTestHelper helper) {
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 3), Direction.EAST);
        helper.setBlock(new BlockPos(2, 1, 3), TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        DriveWheelBlockEntity low = wheel(helper, new BlockPos(3, 1, 3));
        DriveWheelBlockEntity high = wheel(helper, new BlockPos(3, 4, 3));
        check(helper, Belts.tie(helper.getLevel(), low, high, BeltKind.ROPE, null, new ItemStack(ModItems.ROPE.get())) == null,
                "the wheels are belted together");
        place(helper, new BlockPos(4, 1, 3), belt(Direction.NORTH));
        place(helper, new BlockPos(4, 4, 3), belt(Direction.NORTH));
        ItemEntity lower = helper.spawnItem(Items.APPLE, new Vec3(4.5, ON_BELT, 3.5));
        ItemEntity upper = helper.spawnItem(Items.APPLE, new Vec3(4.5, 3 + ON_BELT, 3.5));
        int at = motor.energyStored();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, Math.abs(helper.relativeVec(lower.position()).z - 3.5) > 0.3
                        && Math.abs(helper.relativeVec(upper.position()).z - 3.5) > 0.3,
                        "both belts carry: the lower's apple at " + helper.relativeVec(lower.position()) + ", the upper's at "
                                + helper.relativeVec(upper.position())))
                .thenExecute(() -> {
                    check(helper, turning(low) && turning(high), "both wheels go round");
                    int way = (int) KineticHooks.drawnSign(motor);
                    check(helper, Integer.signum(KineticHooks.wheelSpin(low)) == way && Integer.signum(KineticHooks.wheelSpin(high)) == way,
                            "the wheels are drawn turning as the Motor's shaft and the line on it: Motor " + way + ", wheels "
                                    + KineticHooks.wheelSpin(low) + " / " + KineticHooks.wheelSpin(high));
                    check(helper, motor.energyStored() < at, "the Motor pays for them");
                    var shaft = helper.getBlockEntity(new BlockPos(2, 1, 3), dev.nooktech.shaft.ShaftBlockEntity.class);
                    check(helper, shaft.line().status() == ShaftLine.Status.WHEELS && readout(shaft).equals("gui.nooktech.shaft.drives_rpm"),
                            "the line is the wheels' axle, and Jade says it turns them: " + shaft.line().status() + " / " + readout(shaft));
                })
                .thenSucceed();
    }

    /**
     * A Motor's own Drive Wheel, a Clutch on its axle out to a second wheel at a belt's side: the line between the wheels
     * turns the second as the first, so the belt carries; the Clutch thrown by a signal lets it stand.
     */
    static void wheelToWheel(GameTestHelper helper) {
        motor(helper, new BlockPos(1, 1, 3), Direction.EAST);
        DriveWheelBlockEntity near = wheel(helper, new BlockPos(2, 1, 3));
        helper.setBlock(new BlockPos(3, 1, 3), TecBlocks.CLUTCH.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        DriveWheelBlockEntity far = wheel(helper, new BlockPos(4, 1, 3));
        place(helper, new BlockPos(5, 1, 3), belt(Direction.NORTH));
        ConveyorBeltBlockEntity belt = helper.getBlockEntity(new BlockPos(5, 1, 3), ConveyorBeltBlockEntity.class);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, belt.running() && turning(near) && turning(far), "the far wheel goes round and its belt runs"))
                .thenExecute(() -> helper.setBlock(new BlockPos(3, 2, 3), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(3, 1, 3)).getValue(ClutchBlock.POWERED),
                        "the signal throws the Clutch's lever"))
                .thenWaitUntil(() -> check(helper, !belt.running() && !turning(far), "held apart, the far wheel and its belt stand"))
                .thenExecute(() -> check(helper, turning(near), "the Motor's own wheel goes on round"))
                .thenSucceed();
    }

    /**
     * Two Motors on one run, one of them all but dry: it takes no turn paying the run's work it cannot pay, so the other
     * pays it all and the run carries as one (the dry one's turns went unpaid, the run carried at a fraction of its cost).
     */
    static void starved(GameTestHelper helper) {
        run(helper, 1, 6, 1, 3);
        MotorBlockEntity a = motor(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        MotorBlockEntity b = motor(helper, new BlockPos(5, 1, 2), Direction.SOUTH);
        b.energy().set(1);
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(1.5, ON_BELT, 3.5));
        int[] spent = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.relativeVec(apple.position()).x > 1.8, "the run starts"))
                .thenExecute(() -> spent[0] = a.energyStored())
                .thenExecuteAfter(20, () -> {
                    int drew = spent[0] - a.energyStored();
                    check(helper, drew >= 20 * MotorBlockEntity.FE_PER_TICK * 0.9, "the powered Motor pays the run's work every tick: " + drew);
                })
                .thenSucceed();
    }

    /** A Motor's line into a belt's side through a Clutch held apart: the belt stands; let go, it runs. */
    static void clutched(GameTestHelper helper) {
        place(helper, new BlockPos(2, 1, 1), belt(Direction.EAST));
        helper.setBlock(new BlockPos(2, 1, 2), TecBlocks.CLUTCH.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.Z)
                .setValue(dev.nooktech.shaft.ClutchBlock.POWERED, true));
        helper.setBlock(new BlockPos(1, 1, 2), Blocks.REDSTONE_BLOCK);
        helper.setBlock(new BlockPos(2, 1, 3), TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.Z));
        motor(helper, new BlockPos(2, 1, 4), Direction.NORTH);
        place(helper, new BlockPos(2, 1, 1), belt(Direction.EAST));
        ConveyorBeltBlockEntity belt = helper.getBlockEntity(new BlockPos(2, 1, 1), ConveyorBeltBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(20, () -> check(helper, !belt.running(), "held apart, the belt stands"))
                .thenExecute(() -> helper.setBlock(new BlockPos(1, 1, 2), Blocks.AIR))
                .thenWaitUntil(() -> check(helper, belt.running(), "let go, it runs"))
                .thenSucceed();
    }

    /** A player holding Nookworks' Wrench. */
    private static Player withWrench(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        return player;
    }

    /**
     * {@code player}'s click with the Wrench on the block at {@code pos}, as the game makes one: the Wrench asked first,
     * which turns Nookworks' blocks (a Motor) itself, then its use on the block, which turns another mod's that lets a
     * held tool by (a belt): a quarter turn clockwise.
     */
    private static void wrench(GameTestHelper helper, Player player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        ItemStack wrench = player.getMainHandItem();
        UseOnContext click = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        if (wrench.getItem() instanceof WrenchItem item && item.onItemUseFirst(wrench, click) == InteractionResult.PASS) {
            item.useOn(click);
        }
    }

    /**
     * An Auto Motor at a belt's north side, the belt laid east between two chests: it settles so the belt carries east.
     * Turned round with the Wrench, the belt carries west into the other chest - the Motor settles anew, as its tooltip
     * promises a belt the way it was laid (it kept its way, carrying back against the belt's new arrows); taken up, the
     * belt leaves the Motor its way while it is gone; laid again east, it carries east again.
     */
    static void followsItsBelt(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        place(helper, at, belt(Direction.EAST));
        ChestBlockEntity west = chest(helper, new BlockPos(2, 1, 3));
        ChestBlockEntity east = chest(helper, new BlockPos(4, 1, 3));
        MotorBlockEntity motor = motor(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        Player player = withWrench(helper);
        helper.spawnItem(Items.APPLE, new Vec3(3.5, ON_BELT, 3.5));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, countIn(east, Items.APPLE) == 1, "laid east, it carries east"))
                .thenExecute(() -> {
                    check(helper, Motors.fixedSense(motor) == 1, "settled forward: " + Motors.fixedSense(motor));
                    wrench(helper, player, at);
                    wrench(helper, player, at);
                    check(helper, helper.getBlockState(at).getValue(ConveyorBeltBlock.FACING) == Direction.WEST,
                            "the Wrench turns it round: " + helper.getBlockState(at));
                    helper.spawnItem(Items.CARROT, new Vec3(3.5, ON_BELT, 3.5));
                })
                .thenWaitUntil(() -> check(helper, countIn(west, Items.CARROT) == 1, "turned round, it carries the way it now faces, west"))
                .thenExecute(() -> {
                    check(helper, countIn(east, Items.CARROT) == 0, "none of it back east");
                    check(helper, Motors.fixedSense(motor) == -1, "the Motor settled anew, reversed: " + Motors.fixedSense(motor));
                    helper.setBlock(at, Blocks.AIR);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, Motors.fixedSense(motor) == -1, "its belt taken up, the Motor keeps its way: " + Motors.fixedSense(motor));
                    place(helper, at, belt(Direction.EAST));
                    helper.spawnItem(Items.POTATO, new Vec3(3.5, ON_BELT, 3.5));
                })
                .thenWaitUntil(() -> check(helper, countIn(east, Items.POTATO) == 1, "laid again east, it carries east"))
                .thenExecute(() -> check(helper, countIn(west, Items.POTATO) == 0 && Motors.fixedSense(motor) == 1,
                        "settled anew, forward: " + Motors.fixedSense(motor)))
                .thenSucceed();
    }

    /**
     * An Auto Motor between two runs laid east, its shaft into the north one: it settles reversed, so that run carries
     * east into its chest. Turned with the Wrench to the south one, it settles anew and runs that one east too - kept, its
     * reversed way would have carried it back west into the chest behind.
     */
    static void motorTurned(GameTestHelper helper) {
        run(helper, 2, 4, 1, 2);
        run(helper, 2, 4, 1, 4);
        ChestBlockEntity northEnd = chest(helper, new BlockPos(5, 1, 2));
        ChestBlockEntity behind = chest(helper, new BlockPos(1, 1, 4));
        ChestBlockEntity ahead = chest(helper, new BlockPos(5, 1, 4));
        BlockPos at = new BlockPos(3, 1, 3);
        MotorBlockEntity motor = motor(helper, at, Direction.NORTH);
        Player player = withWrench(helper);
        helper.spawnItem(Items.APPLE, new Vec3(2.5, ON_BELT, 2.5));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, countIn(northEnd, Items.APPLE) == 1, "the north run carries east into its chest"))
                .thenExecute(() -> {
                    check(helper, Motors.fixedSense(motor) == -1, "settled reversed: " + Motors.fixedSense(motor));
                    wrench(helper, player, at);
                    wrench(helper, player, at);
                    check(helper, Motors.facing(motor) == Direction.SOUTH, "the Wrench turns it to the south run: " + Motors.facing(motor));
                    helper.spawnItem(Items.CARROT, new Vec3(2.5, ON_BELT, 4.5));
                })
                .thenWaitUntil(() -> check(helper, countIn(ahead, Items.CARROT) == 1, "turned, it runs the south run the way it was laid, east"))
                .thenExecute(() -> check(helper, countIn(behind, Items.CARROT) == 0 && Motors.fixedSense(motor) == 1,
                        "settled anew, forward: " + Motors.fixedSense(motor)))
                .thenSucceed();
    }

    /**
     * An Auto Motor's line of Shafts into a belt's side: it settles so the run carries ahead. A Reversing Gear set in its
     * line afterwards - a Shaft taken out, the gear put in its place - sends the run back into the chest behind: the
     * Motor keeps its way, the belt it drives the same, laid the same way (the user's decision: settled, it keeps its way,
     * so a Reversing Gear set in its line afterwards sends the run back).
     */
    static void gearSetIn(GameTestHelper helper) {
        run(helper, 2, 4, 1, 3);
        ChestBlockEntity behind = chest(helper, new BlockPos(1, 1, 3));
        ChestBlockEntity ahead = chest(helper, new BlockPos(5, 1, 3));
        BlockState shaft = TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.Z);
        helper.setBlock(new BlockPos(3, 1, 4), shaft);
        helper.setBlock(new BlockPos(3, 1, 5), shaft);
        place(helper, new BlockPos(3, 1, 3), belt(Direction.EAST));
        MotorBlockEntity motor = motor(helper, new BlockPos(3, 1, 6), Direction.NORTH);
        helper.spawnItem(Items.APPLE, new Vec3(3.5, ON_BELT, 3.5));
        int[] settled = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, countIn(ahead, Items.APPLE) == 1, "settled, the run carries ahead"))
                .thenExecute(() -> {
                    settled[0] = Motors.fixedSense(motor);
                    check(helper, settled[0] != 0, "the Motor settled");
                    helper.setBlock(new BlockPos(3, 1, 5), Blocks.AIR);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.setBlock(new BlockPos(3, 1, 5), TecBlocks.REVERSING_GEAR.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.Z));
                    helper.spawnItem(Items.CARROT, new Vec3(3.5, ON_BELT, 3.5));
                })
                .thenWaitUntil(() -> check(helper, countIn(behind, Items.CARROT) == 1, "the gear set in sends the run back"))
                .thenExecute(() -> check(helper, countIn(ahead, Items.CARROT) == 0 && Motors.fixedSense(motor) == settled[0],
                        "the Motor kept its way: " + Motors.fixedSense(motor) + " for " + settled[0]))
                .thenSucceed();
    }

    /**
     * A Motor settled before it kept what on (a save from before, its way and no more): it takes the belt it drives now as
     * what it settled on and keeps its way - here back against the way the belt was laid, as a Reversing Gear once set in
     * its line would have left it - so its run carries on as it did; and what it settled on saves with it now, and loads
     * back as it was.
     */
    static void savedBefore(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        place(helper, at, belt(Direction.EAST));
        ChestBlockEntity west = chest(helper, new BlockPos(2, 1, 3));
        ChestBlockEntity east = chest(helper, new BlockPos(4, 1, 3));
        MotorBlockEntity motor = motor(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        JsonObject before = new JsonObject();
        before.addProperty("turn", "auto");
        before.addProperty("resolved", -1);
        motor.setData(TecAttachments.MOTOR_DRIVE.get(), MotorDrive.CODEC.codec().parse(JsonOps.INSTANCE, before).getOrThrow());
        helper.spawnItem(Items.APPLE, new Vec3(3.5, ON_BELT, 3.5));
        helper.succeedWhen(() -> {
            check(helper, countIn(west, Items.APPLE) == 1 && countIn(east, Items.APPLE) == 0, "it carries back, as it did");
            check(helper, Motors.fixedSense(motor) == -1, "it keeps its way: " + Motors.fixedSense(motor));
            JsonObject saved = MotorDrive.CODEC.codec().encodeStart(JsonOps.INSTANCE, Motors.drive(motor)).getOrThrow().getAsJsonObject();
            JsonElement belt = BlockPos.CODEC.encodeStart(JsonOps.INSTANCE, helper.absolutePos(at)).getOrThrow();
            check(helper, saved.has("settled_facing") && saved.get("settled_facing").getAsString().equals("south")
                    && belt.equals(saved.get("settled_belt")) && saved.has("settled_belt_facing")
                    && saved.get("settled_belt_facing").getAsString().equals("east"), "what it settled on saves with it: " + saved);
            JsonElement again = MotorDrive.CODEC.codec().encodeStart(JsonOps.INSTANCE,
                    MotorDrive.CODEC.codec().parse(JsonOps.INSTANCE, saved).getOrThrow()).getOrThrow();
            check(helper, again.equals(saved), "and loads back as it was: " + again);
        });
    }

    private KineticTests() {}
}

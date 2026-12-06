package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.kinetic.MotorDrive;
import dev.nooktech.kinetic.Motors;
import dev.nooktech.kinetic.Spin;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.shaft.BevelGearboxBlock;
import dev.nooktech.shaft.ClutchBlock;
import dev.nooktech.shaft.LeveredShaftBlock;
import dev.nooktech.shaft.ShaftBlock;
import dev.nooktech.shaft.ShaftBlockEntity;
import dev.nooktech.shaft.ShaftLine;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.machine.Drive;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.drive.DriveWheelBlock;
import dev.nookworks.oil.OilPressBlockEntity;
import dev.nookworks.registry.ModKitchen;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A line of shafts (dev.nooktech.shaft): a Motor turns the Oil Press at the far end of a line of Shafts and pays for it as
 * for that one machine; a Bevel Gearbox turns the line round a corner, joins what is round it as it is set down and as
 * things are set beside it, and Nookworks' Wrench makes a face clicked one of its two; a Clutch a redstone signal disengages stops what is beyond it while the Motor runs on; a line never branches, never
 * takes a machine a Motor turns straight, and two lines never turn one machine at once; a Conveyor Belt is driven by a
 * shaft at its side, and through a Bevel Gearbox from below. A Clutch's and a Reversing Gear's lever is thrown by an
 * empty hand, told over the hotbar what the piece does now, and by a redstone signal; a Hobson's Joint turns a line round
 * a corner as a gearbox does. A running belt turns a line at its side nothing else drives: the press at its end, another
 * belt, a Drive Wheel and the belt on it - the belt's Motor paying - backing with it; a still belt turns none. An empty
 * hand's click on a piece of a line too long says so over the hotbar. The Reversing Gear's idler boss is drawn as a hub,
 * not as an empty socket.
 */
final class ShaftTests {
    private ShaftTests() {}

    static void register() {
        test("shaft_line_turns_the_machine_at_its_end_on_one_machines_power", 200, ShaftTests::line);
        test("shaft_line_motor_stopped_by_redstone_holds_what_the_press_at_its_end_makes", 200, ShaftTests::heldThrough);
        test("shaft_from_a_belt_motor_stopped_by_redstone_holds_the_press_beyond_its_belt", 300, ShaftTests::heldThroughBelt);
        test("shaft_lone_piece_at_an_earlier_side_takes_no_machine_from_a_working_line", 200, ShaftTests::stubAside);
        test("shaft_bevel_gearbox_turns_the_line_round_a_corner", 200, ShaftTests::corner);
        test("shaft_line_of_eight_pieces_turning_a_machine_earns_the_long_line", 200, ShaftTests::longLine);
        test("shaft_line_round_a_corner_with_a_clutch_earns_its_judge", 200, ShaftTests::roundedLine);
        test("shaft_bevel_gearbox_wrench_makes_the_face_clicked_one_of_its_two", 200, ShaftTests::wrench);
        test("shaft_bevel_gearbox_set_down_joins_what_is_beside_it", ShaftTests::setDown);
        test("shaft_bevel_gearbox_turns_a_free_face_to_a_shaft_or_machine_set_beside_it", ShaftTests::setBeside);
        test("shaft_hobson_joint_set_down_joins_what_is_beside_it_at_a_right_angle", ShaftTests::jointSetDown);
        test("shaft_wrench_click_that_changes_nothing_does_nothing", ShaftTests::wrenchNoChange);
        test("shaft_bevel_gearbox_turns_a_free_face_to_a_shaft_a_block_placer_sets_beside_it", 100, ShaftTests::placerBeside);
        test("shaft_reversing_gear_thrown_leaves_the_rod_beyond_where_it_stood", ShaftTests::thrownOffset);
        test("shaft_clutch_disengaged_by_redstone_stops_what_is_beyond", 300, ShaftTests::clutch);
        test("shaft_line_never_branches_nor_turns_a_machine_twice", 200, ShaftTests::guards);
        test("shaft_drives_a_conveyor_belt_at_its_side_and_through_a_gearbox_from_below", 200, ShaftTests::belt);
        test("shaft_runs_an_empty_conveyor_belt_while_its_motor_idles", 200, ShaftTests::idleBelt);
        // alone: it checks a Reversing Gear thrown on a still line earns its players near nothing, which a running line's
        // throw in a test beside it would
        TecGameTests.testAlone("shaft_clutch_and_reversing_gear_levers_thrown_by_any_click_and_by_redstone", 100, ShaftTests::levers);
        test("shaft_hobson_joint_turns_a_line_round_a_corner_and_a_belt_from_below", 200, ShaftTests::joint);
        test("shaft_line_into_a_drive_wheel_turns_the_press_beyond_it", 200, ShaftTests::wheel);
        test("shaft_at_a_running_belts_side_turns_the_press_beyond_it", 300, ShaftTests::beltToPress);
        test("shaft_from_a_running_belt_runs_the_belt_at_its_far_end_and_backs_with_it", 300, ShaftTests::beltToBelt);
        test("shaft_from_a_running_belt_turns_a_drive_wheel_and_the_belt_on_it", 200, ShaftTests::beltToWheel);
        test("shaft_clicked_says_too_long", ShaftTests::clickedTooLong);
        test("shaft_reversing_gears_idler_boss_is_a_hub_not_a_socket", ShaftTests::idlerBoss);
    }

    /** Above a belt's top, where a thing set down lies on it. */
    private static final double ON_BELT = 1 + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05;

    private static ConveyorBeltBlockEntity belt(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, facing));
        return helper.getBlockEntity(pos, ConveyorBeltBlockEntity.class);
    }

    private static MotorBlockEntity motor(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, facing));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        return motor;
    }

    private static void shaft(GameTestHelper helper, BlockPos pos, Direction.Axis axis) {
        helper.setBlock(pos, TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, axis));
    }

    private static OilPressBlockEntity press(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModOil.OIL_PRESS.get());
        OilPressBlockEntity press = helper.getBlockEntity(pos, OilPressBlockEntity.class);
        press.setItem(OilPressBlockEntity.INPUT, new ItemStack(Items.PUMPKIN_SEEDS, 4));
        return press;
    }

    /**
     * A Motor stopped by a block of redstone, a Shaft, and an Oil Press with cakes in it and nothing to press (r24 review,
     * GM-01): held from the first, before the Motor has ticked (its MotorFinder), the cakes kept; the block of redstone
     * taken away, they go out of the press's front.
     */
    static void heldThrough(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 2, 2), Direction.EAST);
        BlockPos signal = new BlockPos(1, 2, 3);
        helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
        shaft(helper, new BlockPos(2, 2, 2), Direction.Axis.X);
        BlockPos pressAt = new BlockPos(3, 2, 2);
        helper.setBlock(pressAt, ModOil.OIL_PRESS.get());
        OilPressBlockEntity press = helper.getBlockEntity(pressAt, OilPressBlockEntity.class);
        press.setItem(OilPressBlockEntity.CAKE, new ItemStack(ModOil.OIL_CAKE.get(), 2));
        check(helper, dev.nooktech.kinetic.WheelReach.motorsFor(helper.getLevel(), press).contains(motor), "the Motor found through the Shaft");
        check(helper, MotorBlockEntity.holdsHandOut(press), "held before the Motor has reached it");
        net.minecraft.world.phys.AABB round = new net.minecraft.world.phys.AABB(helper.absolutePos(pressAt)).inflate(2);
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, press.getItem(OilPressBlockEntity.CAKE).getCount() == 2, "the cakes kept: " + press.getItem(OilPressBlockEntity.CAKE));
                    check(helper, helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, round).isEmpty(),
                            "none out of the press");
                    helper.setBlock(signal, Blocks.AIR);
                })
                .thenWaitUntil(() -> check(helper, press.getItem(OilPressBlockEntity.CAKE).isEmpty(), "the signal gone, the cakes go out"))
                .thenSucceed();
    }

    /**
     * Two Motors, each stopped by a block of redstone at a Conveyor Belt's side (the self-check of 2026-11-28: a Motor
     * held what a press on its own line made, not one beyond a belt it turns): beyond the first belt two Shafts from its
     * gearbox to an Oil Press; on the second belt's far drum axle a Drive Wheel, an Oil Press on the wheel's other side.
     * Each press, with cakes in it and nothing to press, is held from the first, before its Motor has ticked (its
     * MotorFinder), and keeps its cakes; the signals taken away, both hand them out.
     */
    static void heldThroughBelt(GameTestHelper helper) {
        motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        belt(helper, new BlockPos(2, 2, 1), Direction.NORTH);
        shaft(helper, new BlockPos(3, 2, 1), Direction.Axis.X);
        shaft(helper, new BlockPos(4, 2, 1), Direction.Axis.X);
        BlockPos lineAt = new BlockPos(5, 2, 1);
        motor(helper, new BlockPos(1, 2, 4), Direction.EAST);
        belt(helper, new BlockPos(2, 2, 4), Direction.NORTH);
        helper.setBlock(new BlockPos(3, 2, 4), ModOil.DRIVE_WHEEL.get().defaultBlockState().setValue(DriveWheelBlock.FACING, Direction.EAST));
        BlockPos wheelAt = new BlockPos(4, 2, 4);
        List<BlockPos> signals = List.of(new BlockPos(1, 3, 1), new BlockPos(1, 3, 4));
        signals.forEach(at -> helper.setBlock(at, Blocks.REDSTONE_BLOCK));
        List<OilPressBlockEntity> presses = new ArrayList<>();
        for (BlockPos at : List.of(lineAt, wheelAt)) {
            helper.setBlock(at, ModOil.OIL_PRESS.get());
            OilPressBlockEntity press = helper.getBlockEntity(at, OilPressBlockEntity.class);
            press.setItem(OilPressBlockEntity.CAKE, new ItemStack(ModOil.OIL_CAKE.get(), 2));
            presses.add(press);
        }
        check(helper, MotorBlockEntity.holdsHandOut(presses.get(0)), "the press beyond the belt's line held before its Motor has reached it");
        check(helper, MotorBlockEntity.holdsHandOut(presses.get(1)), "the press on the belt's wheel held before its Motor has reached it");
        net.minecraft.world.phys.AABB round = new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(3, 2, 2))).inflate(3);
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, presses.get(0).getItem(OilPressBlockEntity.CAKE).getCount() == 2, "the cakes kept beyond the line: "
                            + presses.get(0).getItem(OilPressBlockEntity.CAKE));
                    check(helper, presses.get(1).getItem(OilPressBlockEntity.CAKE).getCount() == 2, "the cakes kept on the wheel: "
                            + presses.get(1).getItem(OilPressBlockEntity.CAKE));
                    check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, round).isEmpty(), "none out of either press");
                    signals.forEach(at -> helper.setBlock(at, Blocks.AIR));
                })
                .thenWaitUntil(() -> check(helper, presses.get(0).getItem(OilPressBlockEntity.CAKE).isEmpty()
                        && presses.get(1).getItem(OilPressBlockEntity.CAKE).isEmpty(), "the signals gone, the cakes go out"))
                .thenSucceed();
    }

    private static List<String> readout(ShaftBlockEntity shaft) {
        List<String> keys = new ArrayList<>();
        shaft.readout(line -> keys.add(key(line)));
        return keys;
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : text.getString();
    }

    /**
     * A Motor, three Shafts, an Oil Press: the press is pressed out as if the Motor stood against it, the Motor drawing
     * one machine's power for the whole line (not the line's pieces each), and the press draws its axle to the line as
     * to a Motor's shaft (mixin.DriveMixin). A Hand Quern under a line coming down draws its coupling on top.
     */
    static void line(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(3, 2, 1));
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        for (int x = 2; x <= 4; x++) {
            shaft(helper, new BlockPos(x, 2, 1), Direction.Axis.X);
        }
        OilPressBlockEntity press = press(helper, new BlockPos(5, 2, 1));
        ShaftBlockEntity first = helper.getBlockEntity(new BlockPos(2, 2, 1), ShaftBlockEntity.class);
        helper.setBlock(new BlockPos(1, 2, 4), ModKitchen.HAND_QUERN.get());
        shaft(helper, new BlockPos(1, 3, 4), Direction.Axis.Y);
        int[] at = new int[1];
        helper.startSequence().thenExecuteAfter(5, () -> at[0] = motor.energyStored()).thenExecuteAfter(20, () -> {
            int spent = at[0] - motor.energyStored();
            check(helper, spent > MachineTuning.energy(MotorBlockEntity.IDLE_FE_PER_TICK) * 20
                    && spent <= MachineTuning.energy(MotorBlockEntity.FE_PER_TICK) * 20,
                    "the Motor pays one machine's power for the line: " + spent + " FE in twenty ticks");
            check(helper, readout(first).equals(List.of("gui.nooktech.shaft.drives_rpm")), "Jade says what it turns, and how fast: " + readout(first));
        }).thenWaitUntil(() -> check(helper, press.stored() == 200 && press.getItem(OilPressBlockEntity.INPUT).isEmpty(),
                "four pumpkin seeds pressed through the line: " + press.stored() + " mB"))
                .thenExecute(() -> {
                    check(helper, TecGameTests.earned(helper, near, TecTriggers.LINE_TURNED), "the line turning the press earns Line Shaft near it");
                    int had = motor.energyStored();
                    motor.energy().set(0);
                    check(helper, readout(first).equals(List.of("gui.nooktech.shaft.drives_still")),
                            "its Motor run dry, Jade says only what the line is joined to: " + readout(first));
                    motor.energy().set(had);
                    check(helper, helper.getBlockState(new BlockPos(5, 2, 1)).getValue(Drive.PROPERTY) == Drive.WEST,
                            "the press draws its axle to the line: " + helper.getBlockState(new BlockPos(5, 2, 1)).getValue(Drive.PROPERTY));
                    check(helper, helper.getBlockState(new BlockPos(1, 2, 4)).getValue(Drive.PROPERTY) == Drive.UP,
                            "the quern under a line draws its coupling on top: " + helper.getBlockState(new BlockPos(1, 2, 4)).getValue(Drive.PROPERTY));
                    helper.setBlock(new BlockPos(1, 3, 4), Blocks.AIR);
                })
                .thenExecuteAfter(1, () -> check(helper, helper.getBlockState(new BlockPos(1, 2, 4)).getValue(Drive.PROPERTY) == Drive.NONE,
                        "the line taken away, its handle again"))
                .thenSucceed();
    }

    /**
     * A Motor, two Shafts, a Drive Wheel, an Oil Press on the wheel's far side: the line is the wheel's axle, so the wheel
     * goes round and the press on it is pressed out, the Motor paying for it as for a machine on its own wheel.
     */
    static void wheel(GameTestHelper helper) {
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        shaft(helper, new BlockPos(2, 2, 1), Direction.Axis.X);
        shaft(helper, new BlockPos(3, 2, 1), Direction.Axis.X);
        helper.setBlock(new BlockPos(4, 2, 1), ModOil.DRIVE_WHEEL.get().defaultBlockState().setValue(DriveWheelBlock.FACING, Direction.EAST));
        OilPressBlockEntity press = press(helper, new BlockPos(5, 2, 1));
        int at = motor.energyStored();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(4, 2, 1)).getValue(DriveWheelBlock.TURNING), "the wheel goes round"))
                .thenWaitUntil(() -> check(helper, press.stored() == 200 && press.getItem(OilPressBlockEntity.INPUT).isEmpty(),
                        "four pumpkin seeds pressed beyond the wheel: " + press.stored() + " mB"))
                .thenExecute(() -> check(helper, motor.energyStored() < at, "the Motor paid for it"))
                .thenSucceed();
    }

    /**
     * A Motor east into five Shafts, a Bevel Gearbox turning the line south, two Shafts on to a press: a line of eight
     * pieces turning the machine at its end earns the player near it the long line (TecTriggers#LINE_LONG).
     */
    static void longLine(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(3, 2, 1));
        motor(helper, new BlockPos(0, 2, 1), Direction.EAST);
        for (int x = 1; x <= 5; x++) {
            shaft(helper, new BlockPos(x, 2, 1), Direction.Axis.X);
        }
        helper.setBlock(new BlockPos(6, 2, 1), box(Direction.WEST, Direction.SOUTH));
        shaft(helper, new BlockPos(6, 2, 2), Direction.Axis.Z);
        shaft(helper, new BlockPos(6, 2, 3), Direction.Axis.Z);
        OilPressBlockEntity press = press(helper, new BlockPos(6, 2, 4));
        helper.succeedWhen(() -> {
            check(helper, press.turns() > 0, "the line of eight turns the press: " + press.turns());
            check(helper, TecGameTests.earned(helper, near, TecTriggers.LINE_LONG), "eight pieces turning it: the long line, near it");
        });
    }

    /**
     * A Motor east into a Shaft, a Bevel Gearbox turning the line south, an engaged Clutch and a Shaft on to a press: a
     * line round a corner with a Clutch in it, turning the machine at its end, earns the player near it its judge
     * (TecTriggers#LINE_ROUNDED) - four pieces, no long line needed.
     */
    static void roundedLine(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(3, 2, 2));
        motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        shaft(helper, new BlockPos(2, 2, 1), Direction.Axis.X);
        helper.setBlock(new BlockPos(3, 2, 1), box(Direction.WEST, Direction.SOUTH));
        helper.setBlock(new BlockPos(3, 2, 2), TecBlocks.CLUTCH.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.Z));
        shaft(helper, new BlockPos(3, 2, 3), Direction.Axis.Z);
        OilPressBlockEntity press = press(helper, new BlockPos(3, 2, 4));
        helper.succeedWhen(() -> {
            check(helper, press.turns() > 0, "the line through the Clutch turns the press: " + press.turns());
            check(helper, TecGameTests.earned(helper, near, TecTriggers.LINE_ROUNDED), "round a corner with a Clutch: earned near it");
        });
    }

    /** Motor east into a Shaft, a Bevel Gearbox turning the line south, two Shafts on to a press. */
    static void corner(GameTestHelper helper) {
        motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        shaft(helper, new BlockPos(2, 2, 1), Direction.Axis.X);
        helper.setBlock(new BlockPos(3, 2, 1), TecBlocks.BEVEL_GEARBOX.get().defaultBlockState()
                .setValue(BevelGearboxBlock.INPUT, Direction.WEST).setValue(BevelGearboxBlock.OUTPUT, Direction.SOUTH));
        shaft(helper, new BlockPos(3, 2, 2), Direction.Axis.Z);
        shaft(helper, new BlockPos(3, 2, 3), Direction.Axis.Z);
        OilPressBlockEntity press = press(helper, new BlockPos(3, 2, 4));
        helper.startSequence().thenWaitUntil(() -> check(helper, press.stored() == 200, "pressed round the corner: " + press.stored()))
                .thenSucceed();
    }

    /**
     * Nookworks' Wrench on a gearbox makes the face clicked one of its two (the user, 2026-11-03: turning the whole box
     * reached a few pairs only). A gearbox whose faces meet nothing, under a Motor's line coming down and beside a line
     * going south to a press: clicked on its top, its output goes up (neither joined: its output); crouching, clicked on
     * its south face, its input goes there (its output joined, its input not) - a pair the old plain click, turning the
     * box whole, never reached from where it stood - and the press is pressed through it, each said over the hotbar. Joined
     * at both faces, a free face clicked takes its output. Clicked on its output or input, its output goes on round past
     * its input (straight on is an output too).
     */
    static void wrench(GameTestHelper helper) {
        motor(helper, new BlockPos(2, 4, 2), Direction.DOWN);
        shaft(helper, new BlockPos(2, 3, 2), Direction.Axis.Y);
        BlockPos boxPos = new BlockPos(2, 2, 2);
        helper.setBlock(boxPos, box(Direction.NORTH, Direction.EAST));
        shaft(helper, new BlockPos(2, 2, 3), Direction.Axis.Z);
        OilPressBlockEntity press = press(helper, new BlockPos(2, 2, 4));

        List<Component> said = new ArrayList<>();
        Player player = ConveyorTests.listening(helper, said);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        wrench(helper, player, wrench, boxPos, Direction.UP);
        check(helper, faces(helper, boxPos, Direction.EAST, Direction.UP), "neither face joined, its output goes up, its input where its output was: " + helper.getBlockState(boxPos));
        check(helper, said(said, "message.nooktech.gearbox.output", "up"), "it says its output's face: " + said);
        player.setShiftKeyDown(true);
        wrench(helper, player, wrench, boxPos, Direction.SOUTH);
        check(helper, faces(helper, boxPos, Direction.SOUTH, Direction.UP), "crouching too, its free input goes south: " + helper.getBlockState(boxPos));
        check(helper, said(said, "message.nooktech.gearbox.input", "south"), "it says its input's face: " + said);
        player.setShiftKeyDown(false);

        // joined at both faces: a free face clicked takes its output
        BlockPos both = new BlockPos(5, 2, 2);
        shaft(helper, both.west(), Direction.Axis.X);
        shaft(helper, both.east(), Direction.Axis.X);
        helper.setBlock(both, box(Direction.WEST, Direction.EAST));
        wrench(helper, player, wrench, both, Direction.NORTH);
        check(helper, faces(helper, both, Direction.WEST, Direction.NORTH), "both joined, its output goes where clicked: " + helper.getBlockState(both));
        // its output clicked: on round past its input
        BlockPos round = new BlockPos(5, 2, 5);
        helper.setBlock(round, box(Direction.WEST, Direction.SOUTH));
        wrench(helper, player, wrench, round, Direction.SOUTH);
        check(helper, faces(helper, round, Direction.WEST, Direction.DOWN), "its output clicked goes on round past its input (west): "
                + helper.getBlockState(round));
        check(helper, said.size() == 4, "every use is said: " + said.size());

        BlockState box = box(Direction.WEST, Direction.SOUTH);
        check(helper, BevelGearboxBlock.outputTo(box, Direction.UP).getValue(BevelGearboxBlock.OUTPUT) == Direction.UP, "output to the face clicked");
        check(helper, BevelGearboxBlock.outputTo(box, Direction.EAST).getValue(BevelGearboxBlock.OUTPUT) == Direction.EAST,
                "straight on is an output too");
        helper.startSequence().thenWaitUntil(() -> check(helper, press.stored() == 200, "pressed down and round the corner: " + press.stored()))
                .thenSucceed();
    }

    /**
     * A Bevel Gearbox set down by a player clicking the ground (where it once looked down, at the ground): between a Shaft
     * at its west and an Oil Press at its south, its faces go to both; beside a Shaft only, its input to it and its output
     * the way the player looks (south); between a Shaft and a Motor pointing in, the Motor's face its input; with nothing
     * round it, its input against the ground it was set on, as ever.
     */
    static void setDown(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setYRot(0); // looking south
        player.setXRot(0);
        BlockPos two = new BlockPos(2, 2, 2);
        shaft(helper, two.west(), Direction.Axis.X);
        press(helper, two.south());
        place(helper, player, two.below(), Direction.UP);
        check(helper, faces(helper, two, Direction.WEST, Direction.SOUTH), "joined to the shaft and the press: " + helper.getBlockState(two));

        BlockPos one = new BlockPos(5, 2, 2);
        shaft(helper, one.west(), Direction.Axis.X);
        place(helper, player, one.below(), Direction.UP);
        check(helper, faces(helper, one, Direction.WEST, Direction.SOUTH), "its input to the shaft, its output the way looked: " + helper.getBlockState(one));

        BlockPos motor = new BlockPos(2, 2, 5);
        shaft(helper, motor.south(), Direction.Axis.Z);
        motor(helper, motor.west(), Direction.EAST);
        place(helper, player, motor.below(), Direction.UP);
        check(helper, faces(helper, motor, Direction.WEST, Direction.SOUTH), "the Motor's face its input: " + helper.getBlockState(motor));

        BlockPos none = new BlockPos(5, 2, 5);
        place(helper, player, none.below(), Direction.UP);
        check(helper, helper.getBlockState(none).getValue(BevelGearboxBlock.INPUT) == Direction.DOWN, "with nothing round it, as ever: "
                + helper.getBlockState(none));
        helper.succeed();
    }

    /**
     * Set down by a player beside a gearbox, a Shaft meeting it takes a face of it joined to nothing: its free output, its
     * input joined to a line; then, both joined, a third shaft leaves it be. A gearbox joined to nothing: a shaft set on
     * its top takes its output, then one set at its west its input - a pair the Wrench's old turning never gave it from
     * where it stood. An Oil Press set down beside a gearbox's free output takes it too. A block put there that no one set
     * down leaves it as it is.
     */
    static void setBeside(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        BlockPos joined = new BlockPos(2, 2, 2);
        shaft(helper, joined.west(), Direction.Axis.X);
        helper.setBlock(joined, box(Direction.WEST, Direction.NORTH));
        place(helper, player, joined, Direction.EAST, new ItemStack(TecItems.SHAFT.get()));
        check(helper, faces(helper, joined, Direction.WEST, Direction.EAST), "its free output turned to the shaft: " + helper.getBlockState(joined));
        place(helper, player, joined, Direction.SOUTH, new ItemStack(TecItems.SHAFT.get()));
        check(helper, faces(helper, joined, Direction.WEST, Direction.EAST), "both joined, it stays: " + helper.getBlockState(joined));

        BlockPos free = new BlockPos(5, 2, 1);
        helper.setBlock(free, box(Direction.NORTH, Direction.EAST));
        place(helper, player, free, Direction.UP, new ItemStack(TecItems.SHAFT.get()));
        check(helper, faces(helper, free, Direction.NORTH, Direction.UP), "neither joined, its output turned up: " + helper.getBlockState(free));
        place(helper, player, free, Direction.WEST, new ItemStack(TecItems.SHAFT.get()));
        check(helper, faces(helper, free, Direction.WEST, Direction.UP), "then its free input to the west: " + helper.getBlockState(free));

        BlockPos machine = new BlockPos(2, 2, 5);
        shaft(helper, machine.west(), Direction.Axis.X);
        helper.setBlock(machine, box(Direction.WEST, Direction.NORTH));
        helper.setBlock(machine.south().below(), Blocks.STONE);
        place(helper, player, machine.south().below(), Direction.UP, new ItemStack(ModOil.OIL_PRESS.get()));
        check(helper, faces(helper, machine, Direction.WEST, Direction.SOUTH), "its free output turned to the press: " + helper.getBlockState(machine));

        BlockPos changed = new BlockPos(5, 2, 5);
        helper.setBlock(changed, box(Direction.NORTH, Direction.EAST));
        shaft(helper, changed.west(), Direction.Axis.X);
        check(helper, faces(helper, changed, Direction.NORTH, Direction.EAST), "a block no one set down leaves it be: " + helper.getBlockState(changed));
        helper.succeed();
    }

    /**
     * Hobson's Joint set down as the Bevel Gearbox is, at a right angle only: between a shaft and a press, joined to
     * both; between two shafts end to end across it (west and east), joined to one of them, its output the way the
     * player looks - never straight on to the other; one shaft, its input there and its output the way looked; nothing
     * round it, its input against what it was set on and its output the way looked.
     */
    static void jointSetDown(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setYRot(0); // looking south
        player.setXRot(0);
        BlockPos two = new BlockPos(2, 2, 2);
        shaft(helper, two.west(), Direction.Axis.X);
        press(helper, two.south());
        placeJoint(helper, player, two.below());
        check(helper, faces(helper, two, Direction.WEST, Direction.SOUTH), "joined to the shaft and the press: " + helper.getBlockState(two));

        BlockPos across = new BlockPos(5, 2, 2);
        shaft(helper, across.west(), Direction.Axis.X);
        shaft(helper, across.east(), Direction.Axis.X);
        placeJoint(helper, player, across.below());
        BlockState between = helper.getBlockState(across);
        Direction input = between.getValue(BevelGearboxBlock.INPUT);
        check(helper, between.is(TecBlocks.HOBSON_JOINT.get()) && (input == Direction.WEST || input == Direction.EAST)
                && between.getValue(BevelGearboxBlock.OUTPUT) == Direction.SOUTH,
                "between two shafts across it: joined to one, its output the way looked, at a right angle: " + between);

        BlockPos one = new BlockPos(2, 2, 5);
        shaft(helper, one.west(), Direction.Axis.X);
        placeJoint(helper, player, one.below());
        check(helper, faces(helper, one, Direction.WEST, Direction.SOUTH), "its input to the shaft, its output the way looked: " + helper.getBlockState(one));

        BlockPos none = new BlockPos(5, 2, 5);
        placeJoint(helper, player, none.below());
        check(helper, faces(helper, none, Direction.DOWN, Direction.SOUTH), "with nothing round it, against what it was set on: "
                + helper.getBlockState(none));
        helper.succeed();
    }

    private static void placeJoint(GameTestHelper helper, ServerPlayer player, BlockPos against) {
        if (helper.getBlockState(against).isAir()) {
            helper.setBlock(against, Blocks.STONE);
        }
        place(helper, player, against, Direction.UP, new ItemStack(TecItems.HOBSON_JOINT.get()));
    }

    /**
     * Nookworks' Wrench on Hobson's Joint asked for nothing it can do - its output joined to a shaft, its input free, the
     * face clicked straight on from that output - changes nothing, wears the Wrench nothing, says nothing, and the click
     * is not passed on to the Wrench (which would turn the whole joint as it turns another mod's block); crouching too.
     * Worked through the game's own handling of a click, as a player's comes.
     */
    static void wrenchNoChange(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, joint(Direction.NORTH, Direction.EAST));
        shaft(helper, pos.east(), Direction.Axis.X);
        BlockState before = helper.getBlockState(pos);
        for (boolean crouching : new boolean[] {false, true}) {
            ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
            player.setShiftKeyDown(crouching);
            BlockPos at = helper.absolutePos(pos);
            player.gameMode.useItemOn(player, helper.getLevel(), wrench, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.WEST, at, false));
            check(helper, helper.getBlockState(pos) == before, "nothing changes" + (crouching ? " crouching: " : ": ") + helper.getBlockState(pos));
            check(helper, wrench.getDamageValue() == 0, "the Wrench is not worn" + (crouching ? " crouching" : ""));
        }
        helper.succeed();
    }

    /**
     * A Block Placer setting a Shaft beside a Bevel Gearbox joined to nothing turns the gearbox's output to it, as a player
     * setting it down does (its placing posts no place event: it tells the gearbox itself).
     */
    static void placerBeside(GameTestHelper helper) {
        BlockPos box = new BlockPos(3, 2, 3);
        helper.setBlock(box, box(Direction.NORTH, Direction.SOUTH));
        helper.setBlock(new BlockPos(1, 2, 3), TecBlocks.BLOCK_PLACER.get().defaultBlockState()
                .setValue(dev.nooktech.automation.FrontMachineBlock.FACING, Direction.EAST));
        dev.nooktech.automation.BlockPlacerBlockEntity placer = helper.getBlockEntity(new BlockPos(1, 2, 3),
                dev.nooktech.automation.BlockPlacerBlockEntity.class);
        placer.energy().set((int) placer.energy().getCapacityAsLong());
        placer.setRedstoneMode(dev.nookworks.machine.RedstoneMode.ALWAYS);
        placer.setItem(0, new ItemStack(TecItems.SHAFT.get()));
        helper.succeedWhen(() -> {
            BlockState shaft = helper.getBlockState(new BlockPos(2, 2, 3));
            check(helper, shaft.is(TecBlocks.SHAFT.get()) && shaft.getValue(ShaftBlock.AXIS) == Direction.Axis.X, "the placer sets the Shaft: " + shaft);
            check(helper, faces(helper, box, Direction.NORTH, Direction.WEST), "the gearbox's free output turned to it: " + helper.getBlockState(box));
        });
    }

    /**
     * A Reversing Gear thrown leaves the rods beyond it where they stood, now turning the other way (the self-review's
     * K17: they snapped to the mirrored angle): its offset as thrown keeps the far rod's angle whichever end its drive is
     * at, reversing or straight through; and a line's walk folds each gear's offset in, the same read from either end.
     */
    static void thrownOffset(GameTestHelper helper) {
        for (float near : new float[] {0F, 37F, 200F, -95F}) {
            for (float offset : new float[] {0F, 50F, -170F}) {
                for (int before : new int[] {-1, 1}) {
                    int after = -before;
                    // its drive at its first end: the first rod stands, the second goes on from where it stood
                    float far = before * near + offset;
                    float thrown = ShaftBlockEntity.thrown(far, offset);
                    check(helper, Math.abs(Mth.wrapDegrees(after * near + thrown - far)) < 1e-3F,
                            "the far rod stays at " + far + " (first end " + near + ", offset " + offset + " to " + thrown + ")");
                    // its drive at its second end, its rod there at near: the first rod, now the far one, stays
                    float first = before * (near - offset);
                    float back = ShaftBlockEntity.thrown(near, offset);
                    check(helper, Math.abs(Mth.wrapDegrees(after * (near - back) - first)) < 1e-3F,
                            "driven from its second end, its first rod stays at " + first);
                }
            }
        }
        BlockPos a = new BlockPos(1, 2, 1);
        BlockPos gear = new BlockPos(2, 2, 1);
        BlockPos b = new BlockPos(3, 2, 1);
        shaft(helper, a, Direction.Axis.X);
        helper.setBlock(gear, TecBlocks.REVERSING_GEAR.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        shaft(helper, b, Direction.Axis.X);
        ShaftLine.End plain = ShaftLine.walkOut(helper.getLevel(), helper.absolutePos(a), Direction.EAST);
        check(helper, plain.offset() == 0F && plain.turn() == -1, "on the server no gear has an offset: " + plain);
        helper.getBlockEntity(gear, ShaftBlockEntity.class).setFlipOffset(40F);
        ShaftLine.End east = ShaftLine.walkOut(helper.getLevel(), helper.absolutePos(a), Direction.EAST);
        ShaftLine.End west = ShaftLine.walkOut(helper.getLevel(), helper.absolutePos(b), Direction.WEST);
        check(helper, east.turn() == -1 && east.offset() == 40F, "walked through it from its first end, its offset: " + east);
        // the far rod at -first + 40; walked back from it, the first at -far + 40: the same pair of angles
        check(helper, west.turn() == -1 && west.offset() == 40F, "walked through it from its second end, its offset undone: " + west);
        helper.setBlock(gear, TecBlocks.REVERSING_GEAR.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X)
                .setValue(LeveredShaftBlock.POWERED, true));
        helper.getBlockEntity(gear, ShaftBlockEntity.class).setFlipOffset(40F);
        east = ShaftLine.walkOut(helper.getLevel(), helper.absolutePos(a), Direction.EAST);
        west = ShaftLine.walkOut(helper.getLevel(), helper.absolutePos(b), Direction.WEST);
        check(helper, east.turn() == 1 && east.offset() == 40F && west.turn() == 1 && west.offset() == -40F,
                "straight through: the far rod at first + 40, the first at far - 40: " + east + ", " + west);
        helper.succeed();
    }

    private static BlockState box(Direction input, Direction output) {
        return TecBlocks.BEVEL_GEARBOX.get().defaultBlockState().setValue(BevelGearboxBlock.INPUT, input).setValue(BevelGearboxBlock.OUTPUT, output);
    }

    /** Whether the gearbox at {@code pos} has its input at {@code input} and its output at {@code output}. */
    private static boolean faces(GameTestHelper helper, BlockPos pos, Direction input, Direction output) {
        BlockState state = helper.getBlockState(pos);
        return state.getBlock() instanceof BevelGearboxBlock && state.getValue(BevelGearboxBlock.INPUT) == input
                && state.getValue(BevelGearboxBlock.OUTPUT) == output;
    }

    /** Whether the last thing said is {@code key} naming the face {@code face}. */
    private static boolean said(List<Component> said, String key, String face) {
        return !said.isEmpty() && key(said.getLast()).equals(key) && said.getLast().getContents() instanceof TranslatableContents t
                && t.getArgs().length == 1 && key((Component) t.getArgs()[0]).equals("direction.nookworks." + face);
    }

    /** A Bevel Gearbox set down as {@code player} does, clicking the face {@code face} of the block at {@code against}. */
    private static void place(GameTestHelper helper, ServerPlayer player, BlockPos against, Direction face) {
        if (helper.getBlockState(against).isAir()) {
            helper.setBlock(against, Blocks.STONE);
        }
        place(helper, player, against, face, new ItemStack(TecItems.BEVEL_GEARBOX.get()));
    }

    private static void place(GameTestHelper helper, ServerPlayer player, BlockPos against, Direction face, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(against);
        Vec3 hit = Vec3.atCenterOf(at).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        check(helper, stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, at, false))).consumesAction(),
                stack + " should be set down");
    }

    /**
     * A Clutch in the line: a redstone block beside it pulls it apart, the press beyond stands still while the Motor runs
     * on; taken away, the press turns again.
     */
    static void clutch(GameTestHelper helper) {
        motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        shaft(helper, new BlockPos(2, 2, 1), Direction.Axis.X);
        helper.setBlock(new BlockPos(3, 2, 1), TecBlocks.CLUTCH.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        shaft(helper, new BlockPos(4, 2, 1), Direction.Axis.X);
        helper.setBlock(new BlockPos(3, 3, 1), Blocks.REDSTONE_BLOCK);
        OilPressBlockEntity press = press(helper, new BlockPos(5, 2, 1));
        ShaftBlockEntity clutch = helper.getBlockEntity(new BlockPos(3, 2, 1), ShaftBlockEntity.class);
        helper.startSequence().thenExecuteAfter(40, () -> {
            check(helper, helper.getBlockState(new BlockPos(3, 2, 1)).getValue(ClutchBlock.POWERED), "the signal disengages it");
            check(helper, press.turns() == 0 && press.stored() == 0, "the press beyond it stands still: " + press.turns());
            check(helper, readout(clutch).contains("gui.nooktech.clutch.disengaged"), "Jade says it is disengaged: " + readout(clutch));
            helper.setBlock(new BlockPos(3, 3, 1), Blocks.AIR);
        }).thenWaitUntil(() -> check(helper, press.stored() == 200, "engaged again, it turns the press: " + press.stored())).thenSucceed();
    }

    /**
     * A press turned by a line into its east side, a lone Shaft with nothing behind it pointing into its north side -
     * earlier in the sides' order, which its look follows: the line still turns it (U3-1: it was taken from the line, as
     * if a Motor stood there).
     */
    static void stubAside(GameTestHelper helper) {
        OilPressBlockEntity press = press(helper, new BlockPos(3, 2, 3));
        shaft(helper, new BlockPos(4, 2, 3), Direction.Axis.X);
        shaft(helper, new BlockPos(5, 2, 3), Direction.Axis.X);
        motor(helper, new BlockPos(6, 2, 3), Direction.WEST);
        shaft(helper, new BlockPos(3, 2, 2), Direction.Axis.Z);
        ShaftBlockEntity line = helper.getBlockEntity(new BlockPos(4, 2, 3), ShaftBlockEntity.class);
        helper.startSequence().thenExecuteAfter(10, () -> check(helper, line.line().status() == ShaftLine.Status.DRIVES,
                "the line drives the press, not taken by the stub: " + line.line().status()))
                .thenWaitUntil(() -> check(helper, press.stored() == 200, "and turns it: " + press.stored())).thenSucceed();
    }

    /**
     * A side line set against a line's middle is no branch of it (a shaft beside another is not joined to it); a press a
     * Motor turns straight is left to that Motor; and of two lines at one press, one turns it.
     */
    static void guards(GameTestHelper helper) {
        motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        shaft(helper, new BlockPos(2, 2, 1), Direction.Axis.X);
        shaft(helper, new BlockPos(3, 2, 1), Direction.Axis.X);
        OilPressBlockEntity main = press(helper, new BlockPos(4, 2, 1));
        shaft(helper, new BlockPos(3, 2, 2), Direction.Axis.Z);
        OilPressBlockEntity side = press(helper, new BlockPos(3, 2, 3));

        // a press with a Motor straight against its west side, and a line into its east side
        BlockPos taken = new BlockPos(2, 2, 5);
        OilPressBlockEntity direct = press(helper, taken);
        motor(helper, new BlockPos(1, 2, 5), Direction.EAST); // set after the press, which then shows its axle to it
        shaft(helper, new BlockPos(3, 2, 5), Direction.Axis.X);
        shaft(helper, new BlockPos(4, 2, 5), Direction.Axis.X);
        motor(helper, new BlockPos(5, 2, 5), Direction.WEST);
        ShaftBlockEntity late = helper.getBlockEntity(new BlockPos(3, 2, 5), ShaftBlockEntity.class);

        // two lines into one press, from its north and south
        motor(helper, new BlockPos(5, 2, 0), Direction.SOUTH);
        shaft(helper, new BlockPos(5, 2, 1), Direction.Axis.Z);
        OilPressBlockEntity shared = press(helper, new BlockPos(5, 2, 2));
        shaft(helper, new BlockPos(5, 2, 3), Direction.Axis.Z);
        motor(helper, new BlockPos(5, 2, 4), Direction.NORTH);
        ShaftBlockEntity north = helper.getBlockEntity(new BlockPos(5, 2, 1), ShaftBlockEntity.class);
        ShaftBlockEntity south = helper.getBlockEntity(new BlockPos(5, 2, 3), ShaftBlockEntity.class);

        helper.startSequence().thenExecuteAfter(10, () -> {
            boolean a = north.wantsTurn();
            boolean b = south.wantsTurn();
            check(helper, a != b, "one of two lines has the press: " + a + ", " + b);
            check(helper, late.line().status() == ShaftLine.Status.TAKEN && !late.wantsTurn(),
                    "a press its own Motor turns is left to it: " + late.line().status());
            check(helper, helper.getBlockState(taken).getValue(Drive.PROPERTY) == Drive.WEST, "its Motor drives it from the west");
        }).thenWaitUntil(() -> check(helper, main.stored() == 200, "the line turns its own press: " + main.stored()))
                .thenExecute(() -> check(helper, side.turns() == 0 && side.stored() == 0, "and nothing beside it: no branch"))
                .thenExecute(() -> check(helper, direct.stored() > 0, "the Motor-driven press is pressed: " + direct.stored()))
                .thenExecute(() -> check(helper, shared.stored() > 0, "the shared press is pressed: " + shared.stored()))
                .thenSucceed();
    }

    /**
     * A shaft against a belt's side shows the belt's gearbox there; a Bevel Gearbox under a belt, its output up, drives it
     * from below: a line from a Motor runs the belt, which carries what lies on it.
     */
    static void belt(GameTestHelper helper) {
        BlockPos beltPos = new BlockPos(3, 2, 3);
        helper.setBlock(beltPos, TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.NORTH));
        helper.setBlock(new BlockPos(3, 1, 3), TecBlocks.BEVEL_GEARBOX.get().defaultBlockState()
                .setValue(BevelGearboxBlock.INPUT, Direction.WEST).setValue(BevelGearboxBlock.OUTPUT, Direction.UP));
        shaft(helper, new BlockPos(2, 1, 3), Direction.Axis.X);
        motor(helper, new BlockPos(1, 1, 3), Direction.EAST);
        helper.spawnItem(Items.COBBLESTONE, new Vec3(3.5, 2.4, 3.5));
        ConveyorBeltBlockEntity belt = helper.getBlockEntity(beltPos, ConveyorBeltBlockEntity.class);

        BlockPos sidePos = new BlockPos(5, 2, 1);
        helper.setBlock(sidePos, TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.NORTH));
        shaft(helper, new BlockPos(6, 2, 1), Direction.Axis.X);
        check(helper, helper.getBlockState(sidePos).getValue(ConveyorBeltBlock.RIGHT_DRIVE), "a shaft at its right shows its gearbox there");
        helper.startSequence().thenWaitUntil(() -> check(helper, belt.running(), "the belt runs, driven from below")).thenSucceed();
    }

    /** An empty belt at the end of a line of Shafts runs while the Motor at the line's other end idles, and stops with it. */
    static void idleBelt(GameTestHelper helper) {
        BlockPos beltPos = new BlockPos(3, 1, 3);
        helper.setBlock(beltPos, TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.NORTH));
        shaft(helper, new BlockPos(2, 1, 3), Direction.Axis.X);
        var motor = motor(helper, new BlockPos(1, 1, 3), Direction.EAST);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(beltPos).getValue(ConveyorBeltBlock.RUNNING), "the empty belt runs with the idling Motor"))
                .thenExecute(() -> motor.energy().set(0))
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(beltPos).getValue(ConveyorBeltBlock.RUNNING), "its Motor run dry, it stops"))
                .thenSucceed();
    }

    /**
     * A Clutch's and a Reversing Gear's lever: a click throws it over and back, told over the hotbar what the piece does
     * now - whatever is held, a stick or a block too, as vanilla's lever (the click rules, 2026-11-05); a redstone signal
     * throws it over as it comes and back as it goes - undoing what a hand did meanwhile, as a door follows a hand and a
     * signal alike - and tells no one. A Shaft is set on against it without sneaking, its lever left: in the main hand, or
     * in the off hand with the main hand empty; a shield there leaves the click the lever's. Thrown, the gear passes the
     * turning straight through.
     */
    static void levers(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        Player player = ConveyorTests.listening(helper, said);
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(4, 1, 1));
        for (int i = 0; i < 2; i++) {
            BlockPos pos = new BlockPos(1 + 3 * i, 1, 1);
            BlockPos power = pos.above();
            Block block = i == 0 ? TecBlocks.CLUTCH.get() : TecBlocks.REVERSING_GEAR.get();
            String overKey = i == 0 ? "gui.nooktech.clutch.disengaged" : "gui.nooktech.reversing_gear.straight";
            String backKey = i == 0 ? "gui.nooktech.clutch.engaged" : "gui.nooktech.reversing_gear.reversing";
            int before = said.size();
            helper.setBlock(pos, block.defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.useBlock(pos, player);
            check(helper, over(helper, pos), block + ": an empty hand throws its lever over");
            check(helper, said.size() == before + 1 && key(said.getLast()).equals(overKey),
                    block + ": and is told what it does now: " + said.stream().map(ShaftTests::key).toList());
            helper.useBlock(pos, player);
            check(helper, !over(helper, pos), block + ": and back");
            check(helper, said.size() == before + 2 && key(said.getLast()).equals(backKey),
                    block + ": told so again: " + said.stream().map(ShaftTests::key).toList());
            for (ItemStack held : List.of(new ItemStack(Items.STICK), new ItemStack(Items.STONE))) {
                player.setItemInHand(InteractionHand.MAIN_HAND, held);
                helper.useBlock(pos, player);
                check(helper, over(helper, pos) && held.getCount() == 1, block + ": a hand holding " + held + " throws it over too, setting nothing");
                helper.useBlock(pos, player);
                check(helper, !over(helper, pos), block + ": and back");
            }
            check(helper, said.size() == before + 6, block + ": each throw told: " + (said.size() - before));
            before += 4;
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.setBlock(power, Blocks.REDSTONE_BLOCK);
            check(helper, over(helper, pos), block + ": a signal coming throws it over");
            check(helper, said.size() == before + 2, block + ": a signal's throw tells nothing: " + (said.size() - before));
            helper.useBlock(pos, player);
            check(helper, !over(helper, pos), block + ": a hand throws it back under the signal");
            helper.setBlock(power, Blocks.AIR);
            check(helper, !over(helper, pos) && !helper.getBlockState(pos).getValue(LeveredShaftBlock.TRIGGERED),
                    block + ": the signal going leaves it back");
            helper.useBlock(pos, player);
            check(helper, over(helper, pos), block + ": thrown by hand again");
            helper.setBlock(power, Blocks.REDSTONE_BLOCK);
            check(helper, over(helper, pos), block + ": a signal coming finds it over and leaves it so");
            helper.setBlock(power, Blocks.AIR);
            check(helper, !over(helper, pos), block + ": the signal going throws it back");
            check(helper, said.size() == before + 4 && key(said.getLast()).equals(overKey),
                    block + ": told of the hand's four throws, of the signal's none: " + (said.size() - before));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(TecItems.SHAFT.get(), 2));
            ConveyorTests.useWithBothHands(helper, pos, player, Direction.UP);
            check(helper, !over(helper, pos) && helper.getBlockState(power).is(TecBlocks.SHAFT.get()) && player.getOffhandItem().getCount() == 1
                    && said.size() == before + 4, block + ": a Shaft in the off hand, the main hand empty, is set on against it, its lever left");
            helper.setBlock(power, Blocks.AIR);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TecItems.SHAFT.get(), 2));
            ConveyorTests.useWithBothHands(helper, pos, player, Direction.UP);
            check(helper, !over(helper, pos) && helper.getBlockState(power).is(TecBlocks.SHAFT.get()) && player.getMainHandItem().getCount() == 1
                    && said.size() == before + 4, block + ": so is a Shaft in the main hand, without sneaking");
            helper.setBlock(power, Blocks.AIR);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            ConveyorTests.useWithBothHands(helper, pos, player, Direction.UP);
            check(helper, over(helper, pos) && said.size() == before + 5 && key(said.getLast()).equals(overKey),
                    block + ": a shield there leaves the click the lever's: " + (said.size() - before));
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }
        BlockState gear = TecBlocks.REVERSING_GEAR.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X);
        check(helper, ShaftLine.transfer(gear, Direction.WEST, Direction.EAST) == -1
                && ShaftLine.transfer(gear.setValue(LeveredShaftBlock.POWERED, true), Direction.WEST, Direction.EAST) == 1,
                "the gear reverses, or thrown over passes straight through");
        check(helper, ShaftLine.passes(TecBlocks.CLUTCH.get().defaultBlockState()) && !ShaftLine.passes(TecBlocks.CLUTCH.get().defaultBlockState()
                .setValue(LeveredShaftBlock.POWERED, true)), "the clutch thrown over ends the line");
        check(helper, !TecGameTests.earned(helper, near, TecTriggers.REVERSED), "a Reversing Gear thrown with nothing turning its line earns nothing");
        helper.succeed();
    }

    private static boolean over(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(LeveredShaftBlock.POWERED);
    }

    /**
     * A Hobson's Joint turns a line round a corner as a Bevel Gearbox does: a Motor's line through it presses at a press
     * beyond it; pointing up under a belt, it drives the belt from below; the Wrench, crouching, takes its output round
     * all four sides off its line and never straight on - clicked on the face straight on, it goes on past it - saying
     * over the hotbar the face its output is on; a plain click on its output does the same.
     */
    static void joint(GameTestHelper helper) {
        motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        shaft(helper, new BlockPos(2, 2, 1), Direction.Axis.X);
        helper.setBlock(new BlockPos(3, 2, 1), joint(Direction.WEST, Direction.SOUTH));
        shaft(helper, new BlockPos(3, 2, 2), Direction.Axis.Z);
        OilPressBlockEntity press = press(helper, new BlockPos(3, 2, 3));

        BlockPos beltPos = new BlockPos(6, 2, 3);
        helper.setBlock(beltPos, TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.NORTH));
        helper.setBlock(new BlockPos(6, 1, 3), joint(Direction.WEST, Direction.UP));
        shaft(helper, new BlockPos(5, 1, 3), Direction.Axis.X);
        motor(helper, new BlockPos(4, 1, 3), Direction.EAST);
        ConveyorBeltBlockEntity belt = helper.getBlockEntity(beltPos, ConveyorBeltBlockEntity.class);

        List<Component> said = new ArrayList<>();
        Player player = ConveyorTests.listening(helper, said);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        player.setShiftKeyDown(true);
        BlockPos wrenched = new BlockPos(1, 1, 5);
        helper.setBlock(wrenched, joint(Direction.WEST, Direction.NORTH));
        Set<Direction> outputs = EnumSet.noneOf(Direction.class);
        for (int i = 0; i < 6; i++) {
            wrench(helper, player, wrench, wrenched, helper.getBlockState(wrenched).getValue(BevelGearboxBlock.OUTPUT));
            Direction out = helper.getBlockState(wrenched).getValue(BevelGearboxBlock.OUTPUT);
            check(helper, out.getAxis() != Direction.Axis.X, "the Wrench never puts its output on its line: " + out);
            outputs.add(out);
        }
        check(helper, outputs.size() == 4, "on round all four sides off its line: " + outputs);
        // clicked straight on from its input, neither face joined: the face clicked and its output's old one become its
        // two, still a right angle
        Direction before = helper.getBlockState(wrenched).getValue(BevelGearboxBlock.OUTPUT);
        wrench(helper, player, wrench, wrenched, Direction.EAST);
        BlockState turned = helper.getBlockState(wrenched);
        check(helper, turned.getValue(BevelGearboxBlock.OUTPUT) == Direction.EAST && turned.getValue(BevelGearboxBlock.INPUT) == before,
                "clicked straight on, that face and its old output are its two: " + turned);
        // and a side clicked next: there, its input taking the east face clicked before
        wrench(helper, player, wrench, wrenched, Direction.UP);
        check(helper, helper.getBlockState(wrenched).getValue(BevelGearboxBlock.OUTPUT) == Direction.UP
                && helper.getBlockState(wrenched).getValue(BevelGearboxBlock.INPUT) == Direction.EAST, "clicked on a side, there");
        // each use said over the hotbar: crouching, its output's face; a plain click, both its faces
        check(helper, said.size() == 8, "every turn is said: " + said.size());
        Component output = said.getLast();
        check(helper, key(output).equals("message.nooktech.gearbox.output") && output.getContents() instanceof TranslatableContents t
                && t.getArgs().length == 1 && key((Component) t.getArgs()[0]).equals("direction.nookworks.up"), "crouching, it says its output's face: " + output);
        player.setShiftKeyDown(false);
        wrench(helper, player, wrench, wrenched, Direction.UP);
        BlockState next = helper.getBlockState(wrenched);
        Component plain = said.getLast();
        check(helper, said.size() == 9 && next.getValue(BevelGearboxBlock.OUTPUT) != Direction.UP
                && next.getValue(BevelGearboxBlock.OUTPUT).getAxis() != Direction.Axis.X && next.getValue(BevelGearboxBlock.INPUT) == Direction.EAST
                && key(plain).equals("message.nooktech.gearbox.output") && plain.getContents() instanceof TranslatableContents one
                && key((Component) one.getArgs()[0]).equals("direction.nookworks." + next.getValue(BevelGearboxBlock.OUTPUT).getSerializedName()),
                "a plain click on its output does as crouching does, on round: " + next + ", " + plain);

        helper.startSequence()
                .thenWaitUntil(() -> check(helper, press.stored() == 200, "pressed round the joint's corner: " + press.stored()))
                .thenWaitUntil(() -> check(helper, belt.running(), "the belt runs, driven up through the joint"))
                .thenSucceed();
    }

    /**
     * A Motor at an empty belt's west side, two Shafts at its east, an Oil Press: the belt's gearbox turns the line, and
     * the press is pressed out, the Motor paying; the shaft goes round at a Motor's pace the belt's way. The same beside
     * a belt nothing turns: its press stands, and Jade says the line has no drive.
     */
    static void beltToPress(GameTestHelper helper) {
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 2, 1), Direction.EAST);
        ConveyorBeltBlockEntity belt = belt(helper, new BlockPos(2, 2, 1), Direction.NORTH);
        shaft(helper, new BlockPos(3, 2, 1), Direction.Axis.X);
        shaft(helper, new BlockPos(4, 2, 1), Direction.Axis.X);
        OilPressBlockEntity press = press(helper, new BlockPos(5, 2, 1));
        ShaftBlockEntity first = helper.getBlockEntity(new BlockPos(3, 2, 1), ShaftBlockEntity.class);

        belt(helper, new BlockPos(2, 2, 4), Direction.NORTH);
        shaft(helper, new BlockPos(3, 2, 4), Direction.Axis.X);
        shaft(helper, new BlockPos(4, 2, 4), Direction.Axis.X);
        OilPressBlockEntity still = press(helper, new BlockPos(5, 2, 4));
        ShaftBlockEntity idle = helper.getBlockEntity(new BlockPos(3, 2, 4), ShaftBlockEntity.class);

        int at = motor.energyStored();
        float[] degrees = new float[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(2, 2, 1)).getValue(ConveyorBeltBlock.RUNNING),
                        "the belt runs with its Motor turning the line"))
                .thenExecute(() -> degrees[0] = belt.shaftDegrees(Direction.EAST, 0))
                .thenExecuteAfter(4, () -> {
                    int way = Spin.belt(Direction.NORTH, Direction.EAST) * Integer.signum(belt.speed());
                    float turned = ((belt.shaftDegrees(Direction.EAST, 0) - degrees[0]) * way % 360 + 360) % 360;
                    check(helper, Math.abs(turned - 4 * Spin.DEGREES_PER_TICK) < 0.5F, "its gearbox turns the line at a Motor's pace: " + turned);
                    check(helper, first.line().status() == ShaftLine.Status.DRIVES && first.line().drive() == belt,
                            "the belt drives the line: " + first.line().status());
                    check(helper, readout(first).equals(List.of("gui.nooktech.shaft.drives_rpm")), "Jade says what it turns, and how fast: " + readout(first));
                })
                .thenWaitUntil(() -> check(helper, press.stored() == 200 && press.getItem(OilPressBlockEntity.INPUT).isEmpty(),
                        "four pumpkin seeds pressed through the line: " + press.stored() + " mB"))
                .thenExecute(() -> {
                    check(helper, motor.energyStored() < at, "the belt's Motor paid for it");
                    check(helper, still.turns() == 0 && still.stored() == 0, "the press at a still belt's line stands: " + still.turns());
                    check(helper, idle.line().status() == ShaftLine.Status.NO_DRIVE && readout(idle).contains("gui.nooktech.shaft.no_drive"),
                            "Jade says that line has no drive: " + idle.line().status());
                })
                .thenSucceed();
    }

    /**
     * A Motor at a belt's side, two Shafts from its other side to a second belt's: an apple on the second rides north as
     * the first runs north; the Motor reversed, both run back.
     */
    static void beltToBelt(GameTestHelper helper) {
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 2, 2), Direction.EAST);
        ConveyorBeltBlockEntity near = belt(helper, new BlockPos(2, 2, 2), Direction.NORTH);
        shaft(helper, new BlockPos(3, 2, 2), Direction.Axis.X);
        shaft(helper, new BlockPos(4, 2, 2), Direction.Axis.X);
        ConveyorBeltBlockEntity far = belt(helper, new BlockPos(5, 2, 2), Direction.NORTH);
        belt(helper, new BlockPos(5, 2, 1), Direction.NORTH);
        ShaftBlockEntity first = helper.getBlockEntity(new BlockPos(3, 2, 2), ShaftBlockEntity.class);
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(5.5, 1 + ON_BELT, 2.5));
        double from = apple.getZ();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, far.running() && apple.getZ() < from - 0.3,
                        "the far belt runs, carrying the apple north: " + (apple.getZ() - from)))
                .thenExecute(() -> {
                    check(helper, first.line().status() == ShaftLine.Status.DRIVES && first.line().machine() == far,
                            "the near belt drives the line, the far belt at its end: " + first.line().status());
                    check(helper, near.speed() > 0 && far.speed() > 0, "both run the way they were laid: " + near.speed() + ", " + far.speed());
                    Motors.setTurn(motor, MotorDrive.Turn.REVERSE);
                })
                .thenWaitUntil(() -> check(helper, near.speed() < 0 && far.speed() < 0,
                        "the Motor reversed, the line turns back and both run back: " + near.speed() + ", " + far.speed()))
                .thenSucceed();
    }

    /**
     * A Motor at a belt's side, two Shafts from its other side to a Drive Wheel, a belt on the wheel's far axle: the line
     * is the wheel's axle, the wheel goes round, and the belt on it carries an apple.
     */
    static void beltToWheel(GameTestHelper helper) {
        motor(helper, new BlockPos(1, 2, 2), Direction.EAST);
        belt(helper, new BlockPos(2, 2, 2), Direction.NORTH);
        shaft(helper, new BlockPos(3, 2, 2), Direction.Axis.X);
        shaft(helper, new BlockPos(4, 2, 2), Direction.Axis.X);
        helper.setBlock(new BlockPos(5, 2, 2), ModOil.DRIVE_WHEEL.get().defaultBlockState().setValue(DriveWheelBlock.FACING, Direction.EAST));
        ConveyorBeltBlockEntity onWheel = belt(helper, new BlockPos(6, 2, 2), Direction.NORTH);
        belt(helper, new BlockPos(6, 2, 1), Direction.NORTH);
        ShaftBlockEntity first = helper.getBlockEntity(new BlockPos(3, 2, 2), ShaftBlockEntity.class);
        ItemEntity apple = helper.spawnItem(Items.APPLE, new Vec3(6.5, 1 + ON_BELT, 2.5));
        double from = apple.getZ();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(5, 2, 2)).getValue(DriveWheelBlock.TURNING), "the wheel goes round"))
                .thenWaitUntil(() -> check(helper, onWheel.running() && apple.getZ() < from - 0.3,
                        "the belt on the wheel carries the apple: " + (apple.getZ() - from)))
                .thenExecute(() -> check(helper, first.line().status() == ShaftLine.Status.WHEELS, "the line is the wheel's axle: " + first.line().status()))
                .thenSucceed();
    }

    /**
     * An empty hand's click on a line of seventeen - a Shaft, the Bevel Gearbox at its first corner, the Hobson's Joint
     * at its second - says over the hotbar that it is too long, and how long a line may be (kinetic.StatusClick); a piece
     * taken off its end, the sixteen left say only that nothing drives them.
     */
    static void clickedTooLong(GameTestHelper helper) {
        for (int x = 0; x <= 5; x++) {
            shaft(helper, new BlockPos(x, 1, 1), Direction.Axis.X);
        }
        BlockPos box = new BlockPos(6, 1, 1);
        helper.setBlock(box, TecBlocks.BEVEL_GEARBOX.get().defaultBlockState()
                .setValue(BevelGearboxBlock.INPUT, Direction.WEST).setValue(BevelGearboxBlock.OUTPUT, Direction.SOUTH));
        for (int z = 2; z <= 5; z++) {
            shaft(helper, new BlockPos(6, 1, z), Direction.Axis.Z);
        }
        BlockPos joint = new BlockPos(6, 1, 6);
        helper.setBlock(joint, joint(Direction.NORTH, Direction.WEST));
        for (int x = 1; x <= 5; x++) {
            shaft(helper, new BlockPos(x, 1, 6), Direction.Axis.X);
        }
        List<Component> said = new ArrayList<>();
        Player player = ConveyorTests.listening(helper, said);
        BlockPos shaft = new BlockPos(3, 1, 1);
        for (BlockPos piece : List.of(shaft, box, joint)) {
            helper.useBlock(piece, player);
            Component line = said.isEmpty() ? Component.empty() : said.getLast();
            check(helper, key(line).equals("gui.nooktech.shaft.too_long") && line.getContents() instanceof TranslatableContents t
                    && t.getArgs().length == 1 && Integer.valueOf(ShaftLine.MOST).equals(t.getArgs()[0]),
                    helper.getBlockState(piece).getBlock() + " says its line of seventeen is too long, at most sixteen: " + line.getString());
        }
        check(helper, said.size() == 3, "each click said once: " + said.size());
        helper.setBlock(new BlockPos(0, 1, 1), Blocks.AIR);
        helper.startSequence().thenExecuteAfter(1, () -> {
            helper.useBlock(shaft, player);
            check(helper, said.size() == 4 && key(said.getLast()).equals("gui.nooktech.shaft.no_drive"),
                    "sixteen are not too long, only driven by nothing: " + key(said.getLast()));
        }).thenSucceed();
    }

    /**
     * The Reversing Gear's idler boss reads as a hub, not an empty socket (it was the shaft collar's face, a black bore in
     * a brass square - with the band rising over it, a padlock): on the gear set down either way and on its item, a box six
     * across on whole pixels in the middle of the case's side, its face its own sheet - a black iron disc in a brass rim,
     * pixel-round, the case's dark at its corners - and on it the steel cap of the idler's pin, two across in its middle,
     * standing proud; the cap the lightest of the face, lighter than any of the disc round it, so nothing there reads as
     * a bore.
     */
    private static void idlerBoss(GameTestHelper helper) {
        for (String name : List.of("reversing_gear", "reversing_gear_straight", "reversing_gear_item")) {
            JsonObject model = SteelTests.model("block/" + name);
            JsonObject boss = null;
            JsonObject cap = null;
            for (JsonElement e : model.getAsJsonArray("elements")) {
                JsonObject el = e.getAsJsonObject();
                if (el.has("name") && el.get("name").getAsString().equals("idler boss")) {
                    boss = el;
                } else if (el.has("name") && el.get("name").getAsString().equals("idler cap")) {
                    cap = el;
                }
            }
            check(helper, boss != null && cap != null, name + " has its idler boss and the cap on it");
            double[] f = SteelTests.xyz(boss, "from");
            double[] t = SteelTests.xyz(boss, "to");
            check(helper, f[0] == 12 && t[0] == 13 && f[1] == 5 && t[1] == 11 && f[2] == 5 && t[2] == 11,
                    name + ": the boss six across on whole pixels, a pixel out from the case's side");
            JsonObject face = boss.getAsJsonObject("faces").getAsJsonObject("east");
            check(helper, SteelTests.texture(model, face).equals("nooktech:block/reversing_gear_boss"),
                    name + ": the boss's face its own sheet, not the gearbox's collar: " + SteelTests.texture(model, face));
            double[] cf = SteelTests.xyz(cap, "from");
            double[] ct = SteelTests.xyz(cap, "to");
            check(helper, cf[0] == 13 && ct[0] > 13 && cf[1] == 7 && ct[1] == 9 && cf[2] == 7 && ct[2] == 9,
                    name + ": the cap two across in the boss's middle, proud of its face");
        }
        BufferedImage sheet = SteelTests.image("/assets/nooktech/textures/block/reversing_gear_boss.png");
        check(helper, sheet != null, "the boss's sheet is there");
        int capDarkest = Integer.MAX_VALUE;
        int discLightest = 0;
        for (int y = 6; y <= 9; y++) {
            for (int x = 6; x <= 9; x++) {
                int luma = SteelTests.luma(sheet.getRGB(x, y));
                if (x >= 7 && x <= 8 && y >= 7 && y <= 8) {
                    capDarkest = Math.min(capDarkest, luma);
                } else {
                    discLightest = Math.max(discLightest, luma);
                    int c = sheet.getRGB(x, y);
                    check(helper, (c >> 16 & 0xFF) - (c & 0xFF) < 16, "the disc black iron, not brass, at " + x + "," + y);
                }
            }
        }
        check(helper, capDarkest > discLightest, "the cap lighter than all the disc round it: " + capDarkest + " / " + discLightest);
        for (int i = 6; i <= 9; i++) {
            for (int[] rim : new int[][] {{i, 5}, {i, 10}, {5, i}, {10, i}}) {
                int c = sheet.getRGB(rim[0], rim[1]);
                check(helper, (c >> 16 & 0xFF) - (c & 0xFF) > 60, "the rim brass at " + rim[0] + "," + rim[1]);
            }
        }
        for (int[] corner : new int[][] {{5, 5}, {10, 5}, {5, 10}, {10, 10}}) {
            int c = sheet.getRGB(corner[0], corner[1]);
            check(helper, (c >>> 24) == 0xFF && SteelTests.luma(c) < SteelTests.luma(sheet.getRGB(7, 5)),
                    "the rim pixel-round: its corner " + corner[0] + "," + corner[1] + " the case's dark, opaque");
        }
        helper.succeed();
    }

    private static BlockState joint(Direction input, Direction output) {
        return TecBlocks.HOBSON_JOINT.get().defaultBlockState().setValue(BevelGearboxBlock.INPUT, input).setValue(BevelGearboxBlock.OUTPUT, output);
    }

    private static void wrench(GameTestHelper helper, Player player, ItemStack wrench, BlockPos pos, Direction face) {
        BlockPos at = helper.absolutePos(pos);
        helper.getBlockState(pos).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), face, at, false));
    }
}

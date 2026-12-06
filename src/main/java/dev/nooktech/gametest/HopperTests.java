package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.hopper.HopperStatus;
import dev.nooktech.hopper.LongHopperIntakeBlock;
import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nooktech.hopper.LongHopperOutletBlock;
import dev.nooktech.hopper.LongHopperRoles;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.hopper.OutletStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.block.PipeSides;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Long Hopper: drawing in, carrying along its pipes, handing over by priority, a gear's pace; an outlet set down the
 * way a player sets it, saying what keeps items from it, setting items down where nothing takes them; claims; what a
 * hand does to its ends; the intake's redstone mode; a pipe's side switched off by the
 * Wrench; what was on its way to an outlet turned away or broken; an outlet at the edge of the loaded world.
 */
final class HopperTests {
    static void register() {
        test("long_hopper_carries_a_chests_items_to_an_outlet", 300, HopperTests::carries);
        test("long_hopper_fills_the_higher_priority_first", 300, HopperTests::priority);
        test("long_hopper_takes_what_a_machine_hands_down", 300, HopperTests::machineAbove);
        test("long_hopper_with_a_velarium_gear_moves_a_stack_at_once", 40, HopperTests::velarium);
        test("long_hopper_picks_up_items_lying_on_it", 200, HopperTests::picksUp);
        test("long_hopper_drops_what_a_broken_pipe_carried", 200, HopperTests::brokenPipe);
        test("long_hopper_ends_open_to_anything_but_the_long_hopper_or_the_wrench", HopperTests::handRules);
        test("long_hopper_made_an_outlet_against_its_line_points_away_from_it", 300, HopperTests::placedOutward);
        test("long_hopper_outlet_says_what_keeps_items_from_it", HopperTests::outletStatus);
        test("long_hopper_outlet_sets_items_down_where_nothing_takes_them", 100, HopperTests::setsDown);
        test("long_hopper_sends_nothing_to_a_strangers_outlet_across_a_claim", HopperTests::claims);
        test("long_hopper_picks_up_only_over_its_funnel_gear_or_none", 60, HopperTests::onlyOverFunnel);
        test("long_hopper_shares_in_turn_and_passes_over_full_and_stopped_outlets", 200, HopperTests::sharing);
        test("long_hopper_gives_back_what_was_bound_for_an_outlet_taken_away", 300, HopperTests::outletGone);
        test("long_hopper_keeps_its_pace_along_a_line_of_156_pipes", 420, HopperTests::longLine);
        test("long_hopper_delivering_through_32_pipes_earns_its_owner_the_far_box", 200, HopperTests::farBox);
        test("long_hopper_sends_an_outlet_no_more_than_it_has_room_for", 100, HopperTests::noMoreThanRoom);
        test("long_hopper_items_on_their_way_come_through_a_reload", 200, HopperTests::reload);
        test("long_hopper_finds_a_line_no_block_told_it_of", 160, HopperTests::unannounced);
        test("long_hopper_walks_again_only_for_a_change_on_its_own_line", 60, HopperTests::localChange);
        test("long_hopper_outlet_fills_what_is_set_before_it_later", 160, HopperTests::targetLater);
        test("long_hopper_joined_at_a_side_bends_as_an_l_into_a_chest_below", 200, HopperTests::bends);
        test("long_hopper_is_one_item_whose_model_shows_its_funnel_and_pipe", HopperTests::itemDisplay);
        test("long_hopper_intake_waits_on_its_redstone_mode", 200, HopperTests::intakeRedstone);
        test("long_hopper_pipe_side_switched_off_by_the_wrench_cuts_the_line", 200, HopperTests::pipeSide);
        test("long_hopper_intake_takes_in_from_every_side", HopperTests::everySide);
        test("long_hopper_outlet_counts_what_lies_on_a_low_floor", 100, HopperTests::lowFloor);
        test("long_hopper_intake_shift_click_fits_one_gear_and_leaves_the_rest", HopperTests::shiftClickGear);
        test("long_hopper_outlet_at_the_edge_of_the_loaded_world_loads_nothing_past_it", HopperTests::edgeOfTheLoadedWorld);
        test("long_hopper_outlet_turned_round_by_the_wrench_still_gets_what_was_on_its_way", 200, HopperTests::turnedRound);
        test("long_hopper_holds_what_comes_back_with_no_room_and_takes_it_in_before_anything_above", 320, HopperTests::givenBackHeld);
        test("long_hopper_intake_says_it_sends_while_its_last_item_is_on_its_way", 200, HopperTests::sendingWhileOnItsWay);
        test("long_hopper_wrench_takes_it_round_pipe_intake_outlet_giving_back_what_it_held", HopperTests::wrenchRoles);
        test("long_hopper_pipe_made_an_intake_mid_line_spills_nothing_on_its_way", 200, HopperTests::switchedMidLine);
        test("long_hopper_breaks_into_one_long_hopper_whatever_it_was", HopperTests::drops);
        test("long_hopper_pipe_is_plain_along_a_run_with_collars_at_its_fittings_and_ends", HopperTests::pipeLook);
        test("long_hopper_line_passes_through_another_intake", 200, HopperTests::throughIntake);
        test("long_hopper_intake_takes_nothing_through_a_tunnels_closed_floor", 300, HopperTests::underTunnel);
    }

    /**
     * Intakes at x 1 and x 3, a pipe after each, an outlet into a chest: the line passes through the second intake, met at
     * its side, as through a pipe - a brick in each reaches the chest. The line stopped at the second intake, and the
     * first said it had no outlet.
     */
    static void throughIntake(GameTestHelper helper) {
        place(helper, new BlockPos(1, 2, 1), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 1), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 1), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(4, 2, 1), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(5, 2, 1), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(6, 2, 1), Blocks.CHEST);
        LongHopperIntakeBlockEntity first = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        LongHopperIntakeBlockEntity second = helper.getBlockEntity(new BlockPos(3, 2, 1), LongHopperIntakeBlockEntity.class);
        first.setItem(0, new ItemStack(Items.BRICK, 1));
        second.setItem(0, new ItemStack(Items.BRICK, 1));
        helper.succeedWhen(() -> {
            check(helper, first.outlets() == 1, "the first intake's line reaches the outlet through the second: " + first.outlets() + " outlets");
            check(helper, countIn(helper.getBlockEntity(new BlockPos(6, 2, 1), ChestBlockEntity.class), Items.BRICK) == 2,
                    "a brick from each intake reaches the chest");
        });
    }

    /**
     * Two lanes of belts east along y 2, each its own Motor, a chest at its end, a Long Hopper Intake under its third
     * belt: one lane's third is a Sorting Tunnel naming nothing (the self-check of 2026-11-28: the intake's pick-up reached
     * up through the tunnel's closed floor and took all that rode through it), the other's a plain belt. The eight
     * cobblestone riding through the tunnel go on into their chest, none into the intake under it; over the plain belt
     * the intake takes them all, as a belt hands down into what takes from above.
     */
    static void underTunnel(GameTestHelper helper) {
        BlockState east = TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(dev.nooktech.conveyor.ConveyorBeltBlock.FACING, Direction.EAST);
        for (int z : new int[] {2, 4}) {
            for (int x = 0; x <= 5; x++) {
                place(helper, new BlockPos(x, 2, z), x == 2 && z == 2
                        ? TecBlocks.SORTING_TUNNEL.get().defaultBlockState().setValue(dev.nooktech.conveyor.ConveyorBeltBlock.FACING, Direction.EAST)
                        : east);
            }
            helper.setBlock(new BlockPos(6, 2, z), Blocks.CHEST);
            place(helper, new BlockPos(2, 1, z), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        }
        for (BlockPos at : List.of(new BlockPos(0, 2, 1), new BlockPos(0, 2, 5))) {
            helper.setBlock(at, dev.nookworks.registry.ModOil.MOTOR.get().defaultBlockState()
                    .setValue(dev.nookworks.block.MotorBlock.FACING, at.getZ() == 1 ? Direction.SOUTH : Direction.NORTH));
            dev.nookworks.machine.MotorBlockEntity motor = helper.getBlockEntity(at, dev.nookworks.machine.MotorBlockEntity.class);
            motor.energy().set((int) motor.energy().getCapacityAsLong());
        }
        double onBelt = 2 + dev.nooktech.conveyor.ConveyorBeltBlock.HEIGHT / 16.0 + 0.05;
        helper.spawnItem(Items.COBBLESTONE, new Vec3(0.5, onBelt, 2.5)).setItem(new ItemStack(Items.COBBLESTONE, 8));
        helper.spawnItem(Items.COBBLESTONE, new Vec3(0.5, onBelt, 4.5)).setItem(new ItemStack(Items.COBBLESTONE, 8));
        LongHopperIntakeBlockEntity underTunnel = helper.getBlockEntity(new BlockPos(2, 1, 2), LongHopperIntakeBlockEntity.class);
        LongHopperIntakeBlockEntity underBelt = helper.getBlockEntity(new BlockPos(2, 1, 4), LongHopperIntakeBlockEntity.class);
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(new BlockPos(6, 2, 2), ChestBlockEntity.class), Items.COBBLESTONE) == 8,
                    "the eight through the tunnel into their chest: " + countIn(helper.getBlockEntity(new BlockPos(6, 2, 2), ChestBlockEntity.class),
                            Items.COBBLESTONE) + ", " + countIn(underTunnel, Items.COBBLESTONE) + " in the intake under it");
            check(helper, countIn(underTunnel, Items.COBBLESTONE) == 0, "none into the intake under the tunnel");
            check(helper, countIn(underBelt, Items.COBBLESTONE) == 8, "the intake under the plain belt takes all eight: "
                    + countIn(underBelt, Items.COBBLESTONE));
        });
    }

    /**
     * A line: an intake at (1,2,1) with whatever is set above it, pipes east along y 2 to x {@code end}-1, an outlet
     * at x {@code end} facing east into a chest beyond it. Returns the chest's place.
     */
    static BlockPos line(GameTestHelper helper, int z, int end) {
        place(helper, new BlockPos(1, 2, z), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        for (int x = 2; x < end; x++) {
            place(helper, new BlockPos(x, 2, z), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        }
        place(helper, new BlockPos(end, 2, z), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        BlockPos chest = new BlockPos(end + 1, 2, z);
        helper.setBlock(chest, Blocks.CHEST);
        return chest;
    }

    /**
     * Four cobblestone from the chest over the intake go along two pipes into the chest past the outlet, counted to the
     * line's owner as the outlet puts them in (TecStats#LONG_HOPPER_DELIVERED); two pipes are no far box.
     */
    static void carries(GameTestHelper helper) {
        BlockPos target = line(helper, 1, 4);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class).setOwner(owner.getUUID());
        helper.getBlockEntity(new BlockPos(4, 2, 1), LongHopperOutletBlockEntity.class).setOwner(owner.getUUID());
        helper.setBlock(new BlockPos(1, 3, 1), Blocks.CHEST);
        helper.getBlockEntity(new BlockPos(1, 3, 1), ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(target, ChestBlockEntity.class), Items.COBBLESTONE.asItem()) == 4,
                    "four cobblestone should go from the chest over the intake to the chest past the outlet");
            check(helper, TecStats.value(owner, TecStats.LONG_HOPPER_DELIVERED) == 4, "the four put in, counted to the outlet's owner: "
                    + TecStats.value(owner, TecStats.LONG_HOPPER_DELIVERED));
            check(helper, !TecGameTests.earned(helper, owner, TecTriggers.HOPPER_FAR), "two pipes are no far box");
        });
    }

    /**
     * An intake over the first of 32 pipes coiled on the floor (rows two apart, so each pipe joins only the next) and one
     * up at its end, an outlet over the last into a chest, the line its owner's: what comes through all 32 earns them the
     * far box (TecTriggers#HOPPER_FAR), and is counted to them as put in.
     */
    static void farBox(GameTestHelper helper) {
        List<BlockPos> pipes = new java.util.ArrayList<>();
        int[] rows = {0, 2, 4, 6};
        for (int row = 0; row < rows.length; row++) {
            for (int i = 0; i < 7; i++) {
                pipes.add(new BlockPos(row % 2 == 0 ? i : 6 - i, 1, rows[row]));
            }
            if (row < rows.length - 1) {
                pipes.add(new BlockPos(row % 2 == 0 ? 6 : 0, 1, rows[row] + 1));
            }
        }
        pipes.add(pipes.getLast().above());
        check(helper, pipes.size() == 32, "32 pipes: " + pipes.size());
        BlockPos intakePos = pipes.getFirst().above();
        BlockPos outletPos = pipes.getLast().above();
        place(helper, intakePos, TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        for (BlockPos pipe : pipes) {
            place(helper, pipe, TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        }
        place(helper, outletPos, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.UP));
        helper.setBlock(outletPos.above(), Blocks.CHEST);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(intakePos, LongHopperIntakeBlockEntity.class);
        intake.setOwner(owner.getUUID());
        helper.getBlockEntity(outletPos, LongHopperOutletBlockEntity.class).setOwner(owner.getUUID());
        intake.gearSlot().setItem(0, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        intake.setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        helper.succeedWhen(() -> {
            check(helper, intake.outlets() == 1, "the coil reaches its outlet: " + intake.outlets() + " outlets");
            check(helper, countIn(helper.getBlockEntity(outletPos.above(), ChestBlockEntity.class), Items.COBBLESTONE) == 4,
                    "the four come out at the coil's far end");
            check(helper, TecStats.value(owner, TecStats.LONG_HOPPER_DELIVERED) == 4, "counted to the outlet's owner: "
                    + TecStats.value(owner, TecStats.LONG_HOPPER_DELIVERED));
            check(helper, TecGameTests.earned(helper, owner, TecTriggers.HOPPER_FAR), "brought 32 pipes: the far box, its owner's");
        });
    }

    static void priority(GameTestHelper helper) {
        // one intake, a pipe east to a junction; outlets north (priority +1) and south (0) of it, each into a chest
        place(helper, new BlockPos(1, 2, 3), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 2), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.NORTH));
        place(helper, new BlockPos(3, 2, 4), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.SOUTH));
        helper.setBlock(new BlockPos(3, 2, 1), Blocks.CHEST);
        helper.setBlock(new BlockPos(3, 2, 5), Blocks.CHEST);
        helper.getBlockEntity(new BlockPos(3, 2, 2), LongHopperOutletBlockEntity.class).setPriority(1);
        helper.getBlockEntity(new BlockPos(1, 2, 3), LongHopperIntakeBlockEntity.class).setItem(0, new ItemStack(Items.DIRT, 6));
        helper.succeedWhen(() -> {
            int first = countIn(helper.getBlockEntity(new BlockPos(3, 2, 1), ChestBlockEntity.class), Items.DIRT.asItem());
            int second = countIn(helper.getBlockEntity(new BlockPos(3, 2, 5), ChestBlockEntity.class), Items.DIRT.asItem());
            check(helper, second == 0, "the priority 0 outlet should get nothing while the +1 one has room");
            check(helper, first == 6, "the priority +1 outlet should get all six");
        });
    }

    static void machineAbove(GameTestHelper helper) {
        BlockPos target = line(helper, 1, 3);
        helper.setBlock(new BlockPos(1, 3, 1), ModBlocks.CRUSHER.get());
        CrusherBlockEntity crusher = helper.getBlockEntity(new BlockPos(1, 3, 1), CrusherBlockEntity.class);
        crusher.energy().set((int) crusher.energy().getCapacityAsLong());
        crusher.setItem(CrusherBlockEntity.INPUT, new ItemStack(Items.SULFUR, 1));
        helper.succeedWhen(() -> check(helper, countIn(helper.getBlockEntity(target, ChestBlockEntity.class), ModItems.SULFUR_DUST.get()) == 4,
                "the crusher's dust should go down into the intake and along to the chest"));
    }

    static void velarium(GameTestHelper helper) {
        BlockPos target = line(helper, 1, 5);
        helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class).gearSlot().setItem(0,
                new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class).setItem(0, new ItemStack(Items.STONE, 64));
        helper.runAfterDelay(4, () -> {
            check(helper, countIn(helper.getBlockEntity(target, ChestBlockEntity.class), Items.STONE.asItem()) == 64,
                    "a velarium gear should send the whole stack along at once");
            helper.succeed();
        });
    }

    static void picksUp(GameTestHelper helper) {
        BlockPos target = line(helper, 1, 3);
        helper.spawnItem(Items.APPLE, new BlockPos(1, 3, 1));
        helper.succeedWhen(() -> check(helper, countIn(helper.getBlockEntity(target, ChestBlockEntity.class), Items.APPLE) == 1,
                "an apple dropped on the intake should be picked up and carried"));
    }

    static void brokenPipe(GameTestHelper helper) {
        line(helper, 1, 6);
        helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class).setItem(0, new ItemStack(Items.EMERALD, 1));
        // sent at a hopper's pace, eight ticks a pipe: well on its way along four pipes after a dozen ticks
        helper.runAfterDelay(14, () -> helper.destroyBlock(new BlockPos(4, 2, 1)));
        helper.succeedWhen(() -> check(helper, !helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(),
                e -> e.getItem().is(Items.EMERALD)).isEmpty(), "the emerald passing through the broken pipe should drop there"));
    }

    /**
     * The Long Hopper in hand is set down against either end; Nookworks' Wrench takes the click (it changes the role:
     * LongHopperRoles); anything else - an empty hand, an ingot, another block (the user, 2026-11-29: every block was set
     * down until then), a speed gear, which goes in through the screen only (the click rules, 2026-11-05) - opens it, as a
     * hopper opens whatever is in hand.
     */
    static void handRules(GameTestHelper helper) {
        BlockPos intakePos = new BlockPos(2, 2, 2);
        BlockPos outletPos = new BlockPos(4, 2, 2);
        helper.setBlock(intakePos, TecBlocks.LONG_HOPPER_INTAKE.get());
        helper.setBlock(outletPos, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.NORTH));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(intakePos)), Direction.UP, helper.absolutePos(intakePos), false);
        BlockHitResult outletHit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(outletPos)), Direction.UP,
                helper.absolutePos(outletPos), false);
        ItemStack pipe = new ItemStack(TecItems.LONG_HOPPER.get());
        ItemStack ingot = new ItemStack(Items.IRON_INGOT);
        check(helper, helper.getBlockState(intakePos).useItemOn(pipe, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit)
                == InteractionResult.PASS, "a pipe in hand should be placed against the intake, not open it");
        check(helper, helper.getBlockState(outletPos).useItemOn(pipe, helper.getLevel(), player, InteractionHand.MAIN_HAND, outletHit)
                == InteractionResult.PASS, "nor the outlet");
        check(helper, helper.getBlockState(intakePos).useItemOn(ItemStack.EMPTY, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit)
                == InteractionResult.TRY_WITH_EMPTY_HAND, "an empty hand should open it");
        check(helper, helper.getBlockState(intakePos).useItemOn(ingot, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit)
                == InteractionResult.TRY_WITH_EMPTY_HAND, "an ingot in hand should open the intake, as a hopper opens");
        check(helper, helper.getBlockState(outletPos).useItemOn(ingot, helper.getLevel(), player, InteractionHand.MAIN_HAND, outletHit)
                == InteractionResult.TRY_WITH_EMPTY_HAND, "and the outlet");
        ItemStack chest = new ItemStack(Items.CHEST);
        check(helper, helper.getBlockState(intakePos).useItemOn(chest, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit)
                == InteractionResult.TRY_WITH_EMPTY_HAND, "another block in hand should open the intake, not be set against it");
        check(helper, helper.getBlockState(outletPos).useItemOn(chest, helper.getLevel(), player, InteractionHand.MAIN_HAND, outletHit)
                == InteractionResult.TRY_WITH_EMPTY_HAND, "and the outlet");

        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        check(helper, helper.getBlockState(outletPos).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND, outletHit)
                .consumesAction(), "the Wrench's click should be taken by the outlet, not open it");
        check(helper, helper.getBlockState(outletPos).is(TecBlocks.LONG_HOPPER_PIPE.get()), "and make it a pipe");

        ItemStack gears = new ItemStack(ModItems.GOLD_SORTER_GEAR.get(), 2);
        check(helper, helper.getBlockState(intakePos).useItemOn(gears, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit)
                == InteractionResult.TRY_WITH_EMPTY_HAND, "a gear in hand should open the intake too");
        check(helper, helper.getBlockEntity(intakePos, LongHopperIntakeBlockEntity.class).gearSlot().getItem(0).isEmpty() && gears.getCount() == 2,
                "and not be fitted by the click");
        helper.succeed();
    }

    /**
     * {@code player} makes an outlet beside {@code against}, on its {@code face}, as a player does: the Long Hopper set
     * down there (a pipe), then Nookworks' Wrench used on it twice, on that face - an intake, then an outlet.
     */
    private static void setOutlet(GameTestHelper helper, Player player, BlockPos against, Direction face) {
        ItemStack stack = new ItemStack(TecItems.LONG_HOPPER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(against);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false)));
        BlockPos made = against.relative(face);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        wrench(helper, player, wrench, made, face, false);
        wrench(helper, player, wrench, made, face, false);
    }

    /**
     * {@code player} uses {@code wrench} on {@code pos}'s {@code face} as the game does: the item's first say
     * (Nookworks' Wrench switches a pipe's side there, sneaking), then - unless sneaking, when the game skips it - the
     * block's own use, then the item's.
     */
    static InteractionResult wrench(GameTestHelper helper, Player player, ItemStack wrench, BlockPos pos, Direction face, boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false);
        UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        InteractionResult first = wrench.getItem().onItemUseFirst(wrench, context);
        if (first.consumesAction()) {
            return first;
        }
        if (!sneaking) {
            InteractionResult own = helper.getBlockState(pos).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
            if (own.consumesAction()) {
                return own;
            }
        }
        return wrench.getItem().useOn(context);
    }

    /**
     * An outlet made as a player makes one, the Long Hopper set down and the Wrench used on it: at the end of a line laid
     * outward from its intake it faces away from the pipe, its back on the line; set against a chest at the end of a line
     * it faces into it; set on the floor before a pipe's end it faces away from the pipe; set against an intake's side
     * it faces away from it too, the intake drawn joined to it. Each line carries; each outlet keeps who made it.
     */
    static void placedOutward(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        // z 1: intake, two pipes, the outlet set on the last pipe's end, then the chest
        place(helper, new BlockPos(1, 2, 1), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 1), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 1), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        setOutlet(helper, player, new BlockPos(3, 2, 1), Direction.EAST);
        helper.setBlock(new BlockPos(5, 2, 1), Blocks.CHEST);
        // z 3: the chest first, the outlet set against its side
        place(helper, new BlockPos(1, 2, 3), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        helper.setBlock(new BlockPos(5, 2, 3), Blocks.CHEST);
        setOutlet(helper, player, new BlockPos(5, 2, 3), Direction.WEST);
        // z 5: the outlet set on the floor before a pipe's end
        place(helper, new BlockPos(1, 2, 5), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 5), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        helper.setBlock(new BlockPos(3, 1, 5), Blocks.STONE);
        setOutlet(helper, player, new BlockPos(3, 1, 5), Direction.UP);
        helper.setBlock(new BlockPos(4, 2, 5), Blocks.CHEST);
        // up at y 5: an outlet set against an intake's side, no pipe at all
        place(helper, new BlockPos(1, 5, 3), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        setOutlet(helper, player, new BlockPos(1, 5, 3), Direction.EAST);
        helper.setBlock(new BlockPos(3, 5, 3), Blocks.CHEST);

        List<BlockPos> outlets = List.of(new BlockPos(4, 2, 1), new BlockPos(4, 2, 3), new BlockPos(3, 2, 5), new BlockPos(2, 5, 3));
        List<String> how = List.of("set on the end of a pipe", "set against a chest", "set on the floor before a pipe's end", "set against an intake's side");
        for (int i = 0; i < outlets.size(); i++) {
            check(helper, helper.getBlockState(outlets.get(i)).is(TecBlocks.LONG_HOPPER_OUTLET.get()), "an outlet " + how.get(i) + " should be set down");
            Direction facing = helper.getBlockState(outlets.get(i)).getValue(LongHopperOutletBlock.FACING);
            check(helper, facing == Direction.EAST, "an outlet " + how.get(i) + " should face east, its back on its line: " + facing);
            check(helper, player.getUUID().equals(helper.getBlockEntity(outlets.get(i), LongHopperOutletBlockEntity.class).owner()),
                    "and keep who set it down");
        }
        check(helper, helper.getBlockState(new BlockPos(1, 5, 3)).getValue(LongHopperIntakeBlock.EAST), "the intake should be drawn joined to the outlet at its side");

        List<BlockPos> intakes = List.of(new BlockPos(1, 2, 1), new BlockPos(1, 2, 3), new BlockPos(1, 2, 5), new BlockPos(1, 5, 3));
        List<BlockPos> chests = List.of(new BlockPos(5, 2, 1), new BlockPos(5, 2, 3), new BlockPos(4, 2, 5), new BlockPos(3, 5, 3));
        intakes.forEach(intake -> helper.getBlockEntity(intake, LongHopperIntakeBlockEntity.class).setItem(0, new ItemStack(Items.BRICK, 1)));
        helper.succeedWhen(() -> {
            for (int i = 0; i < chests.size(); i++) {
                check(helper, countIn(helper.getBlockEntity(chests.get(i), ChestBlockEntity.class), Items.BRICK) == 1,
                        "the line with the outlet " + how.get(i) + " should carry its brick into the chest");
            }
        });
    }

    /**
     * An outlet says the first thing that keeps items from it, as its screen and Jade show: one set facing back into its
     * pipe (and its intake says one of its outlets faces back), one on no line, one before a stone, one held by redstone,
     * one before a full chest; one that fills a chest names it, one before open floor sets things down.
     */
    static void outletStatus(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // facing back into its pipe: the intake has no outlet, and says why
        place(helper, new BlockPos(1, 2, 1), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 1), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 1), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.WEST));
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        LongHopperIntakeBlockEntity.serverTick(level, helper.absolutePos(new BlockPos(1, 2, 1)), helper.getBlockState(new BlockPos(1, 2, 1)), intake);
        check(helper, intake.status() == HopperStatus.OUTLET_FACES_BACK, "its intake should say an outlet faces back: " + intake.status());
        check(helper, status(helper, new BlockPos(3, 2, 1)) == OutletStatus.FACES_BACK, "the outlet should say it faces back");

        // on no line at all
        helper.setBlock(new BlockPos(5, 2, 1), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.NORTH));
        check(helper, status(helper, new BlockPos(5, 2, 1)) == OutletStatus.NOT_JOINED, "an outlet on its own is on no line");

        // on a line (a pipe at its back, x 2 to 3 at z 3 and 5), before stone, a chest, open floor
        BlockPos outlet = new BlockPos(3, 2, 3);
        place(helper, new BlockPos(2, 2, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, outlet, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(4, 2, 3), Blocks.STONE);
        check(helper, status(helper, outlet) == OutletStatus.NO_TARGET, "before stone nothing takes items: " + status(helper, outlet));
        helper.setBlock(new BlockPos(4, 2, 3), Blocks.CHEST);
        check(helper, status(helper, outlet) == OutletStatus.FILLS, "before a chest it fills it: " + status(helper, outlet));
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(4, 2, 3), ChestBlockEntity.class);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, new ItemStack(Items.DIRT, 64));
        }
        check(helper, status(helper, outlet) == OutletStatus.FULL, "before a full chest it says so: " + status(helper, outlet));
        helper.getBlockEntity(outlet, LongHopperOutletBlockEntity.class).setRedstoneMode(RedstoneMode.NEVER);
        check(helper, status(helper, outlet) == OutletStatus.STOPPED, "held by redstone it says so first: " + status(helper, outlet));

        BlockPos open = new BlockPos(3, 2, 5);
        place(helper, new BlockPos(2, 2, 5), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, open, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        check(helper, status(helper, open) == OutletStatus.NO_TARGET, "before mid-air, nothing under it, it sets nothing down: " + status(helper, open));
        helper.setBlock(new BlockPos(4, 1, 5), Blocks.STONE);
        check(helper, status(helper, open) == OutletStatus.SETS_DOWN, "before open floor it sets things down: " + status(helper, open));
        helper.succeed();
    }

    private static OutletStatus status(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, LongHopperOutletBlockEntity.class).status(helper.getLevel());
    }

    /** Item entities lying in the block at {@code pos} and on the floor under it, as an outlet before it counts them. */
    private static List<ItemEntity> lying(GameTestHelper helper, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(at.getX(), at.getY() - 1, at.getZ(), at.getX() + 1, at.getY() + 1, at.getZ() + 1), ItemEntity::isAlive);
    }

    /**
     * With nothing before it that takes items, an outlet sets what reaches it down there: swords on open floor until four
     * lie there (four stacks' worth), the fifth kept back in the intake and the outlet saying things lie piled; an apple
     * onto a Conveyor Belt before it.
     */
    static void setsDown(GameTestHelper helper) {
        // z 1: intake, pipe, outlet facing east over open floor at x 4
        place(helper, new BlockPos(1, 2, 1), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 1), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 1), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(4, 1, 1), Blocks.STONE);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        intake.gearSlot().setItem(0, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        for (int i = 0; i < LongHopperIntakeBlockEntity.BUFFER; i++) {
            intake.setItem(i, new ItemStack(Items.IRON_SWORD));
        }
        // z 4: an outlet facing east onto a Conveyor Belt
        place(helper, new BlockPos(1, 2, 4), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 4), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 4), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(4, 2, 4), TecBlocks.CONVEYOR_BELT.get());
        helper.getBlockEntity(new BlockPos(1, 2, 4), LongHopperIntakeBlockEntity.class).setItem(0, new ItemStack(Items.APPLE));
        helper.runAfterDelay(60, () -> {
            List<ItemEntity> swords = lying(helper, new BlockPos(4, 2, 1));
            check(helper, swords.size() == LongHopperOutletBlockEntity.MOST_LYING, "four swords should lie on the floor before the outlet: " + swords.size());
            check(helper, swords.stream().allMatch(sword -> sword.getDeltaMovement().horizontalDistance() < 0.01),
                    "set down, not thrown");
            check(helper, countIn(intake, Items.IRON_SWORD) == 1, "the fifth kept back in the intake: " + countIn(intake, Items.IRON_SWORD));
            check(helper, status(helper, new BlockPos(3, 2, 1)) == OutletStatus.CROWDED, "the outlet should say things lie piled before it");
            check(helper, lying(helper, new BlockPos(4, 2, 4)).stream().anyMatch(item -> item.getItem().is(Items.APPLE)),
                    "the apple should be set on the belt");
            helper.succeed();
        });
    }

    /**
     * Claims, as Nookworks' pipes ask them: a stranger's outlet (priority +5) joined to a line whose intake stands where
     * only its owner may break gets nothing from it, the owner's own outlet everything; once the stranger's is the
     * owner's too, it is filled first. (A stand-in claim mod for the asking: it refuses the intake's cell to all but its
     * owner; the intake is ticked by hand while it listens.)
     */
    static void claims(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        BlockPos intakePos = new BlockPos(1, 2, 3);
        place(helper, intakePos, TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 2), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.NORTH));
        place(helper, new BlockPos(3, 2, 4), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.SOUTH));
        helper.setBlock(new BlockPos(3, 2, 1), Blocks.CHEST);
        helper.setBlock(new BlockPos(3, 2, 5), Blocks.CHEST);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(intakePos, LongHopperIntakeBlockEntity.class);
        intake.setOwner(owner);
        intake.gearSlot().setItem(0, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        intake.setItem(0, new ItemStack(Items.DIRT, 64));
        intake.setItem(1, new ItemStack(Items.DIRT, 64));
        LongHopperOutletBlockEntity strangers = helper.getBlockEntity(new BlockPos(3, 2, 2), LongHopperOutletBlockEntity.class);
        strangers.setOwner(UUID.randomUUID());
        strangers.setPriority(LongHopperOutletBlockEntity.MOST_PRIORITY);
        helper.getBlockEntity(new BlockPos(3, 2, 4), LongHopperOutletBlockEntity.class).setOwner(owner);
        BlockPos claimed = helper.absolutePos(intakePos);
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(claimed) && (event.getPlayer() == null || !owner.equals(event.getPlayer().getUUID()))) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            LongHopperIntakeBlockEntity.serverTick(level, claimed, helper.getBlockState(intakePos), intake);
            check(helper, countIn(helper.getBlockEntity(new BlockPos(3, 2, 1), ChestBlockEntity.class), Items.DIRT) == 0,
                    "a stranger's outlet should get nothing from a claimed line, whatever its priority");
            check(helper, countIn(helper.getBlockEntity(new BlockPos(3, 2, 5), ChestBlockEntity.class), Items.DIRT) == 64,
                    "the owner's own outlet gets it");
            strangers.setOwner(owner);
            LongHopperIntakeBlockEntity.serverTick(level, claimed, helper.getBlockState(intakePos), intake);
            check(helper, countIn(helper.getBlockEntity(new BlockPos(3, 2, 1), ChestBlockEntity.class), Items.DIRT) == 64,
                    "the owner's +5 outlet is filled first");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.succeed();
    }

    /**
     * An intake picks up what lies over its own funnel, as a hopper does, and nothing round it - a gear only sets its pace
     * (the user, 2026-11-25: 「ホッパーと同じで、真上だけでいいよ」): with a netherite gear, a carrot a block out stays where
     * it lies, a potato over its funnel, just dropped, is taken.
     */
    static void onlyOverFunnel(GameTestHelper helper) {
        line(helper, 1, 3);
        helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class).gearSlot().setItem(0,
                new ItemStack(ModItems.NETHERITE_SORTER_GEAR.get()));
        ItemEntity beside = floating(helper, Items.CARROT, new Vec3(0.5, 3.5, 0.5), 0);
        ItemEntity over = floating(helper, Items.POTATO, new Vec3(1.5, 3.2, 1.5), 40);
        helper.runAfterDelay(30, () -> {
            check(helper, !over.isAlive(), "the potato over its funnel should be taken, fresh as it is");
            check(helper, beside.isAlive(), "the carrot a block out should be left lying");
            helper.succeed();
        });
    }

    /**
     * How an intake chooses among its outlets, which the claims' asking and the hand-over have to leave as it was: two of
     * one priority take turns (six dirt, three each); a full one is passed over for the other of its priority; one held
     * by redstone is passed over though its priority is higher. Three lines, each an intake and two pipes to a junction
     * with an outlet east of it (into a chest beyond) and one on top (into a chest above).
     */
    static void sharing(GameTestHelper helper) {
        List<BlockPos[]> chests = new java.util.ArrayList<>();
        for (int z = 1; z <= 5; z += 2) {
            place(helper, new BlockPos(1, 2, z), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
            place(helper, new BlockPos(2, 2, z), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
            place(helper, new BlockPos(3, 2, z), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
            place(helper, new BlockPos(4, 2, z), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
            place(helper, new BlockPos(3, 3, z), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.UP));
            helper.setBlock(new BlockPos(5, 2, z), Blocks.CHEST);
            helper.setBlock(new BlockPos(3, 4, z), Blocks.CHEST);
            chests.add(new BlockPos[] {new BlockPos(5, 2, z), new BlockPos(3, 4, z)});
            LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, z), LongHopperIntakeBlockEntity.class);
            intake.gearSlot().setItem(0, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
            intake.setItem(0, new ItemStack(Items.DIRT, 6));
        }
        ChestBlockEntity full = helper.getBlockEntity(new BlockPos(5, 2, 3), ChestBlockEntity.class);
        for (int i = 0; i < full.getContainerSize(); i++) {
            full.setItem(i, new ItemStack(Items.STONE, 64));
        }
        LongHopperOutletBlockEntity stopped = helper.getBlockEntity(new BlockPos(4, 2, 5), LongHopperOutletBlockEntity.class);
        stopped.setPriority(1);
        stopped.setRedstoneMode(RedstoneMode.NEVER);
        helper.succeedWhen(() -> {
            int[][] dirt = new int[3][2];
            for (int line = 0; line < 3; line++) {
                for (int end = 0; end < 2; end++) {
                    dirt[line][end] = countIn(helper.getBlockEntity(chests.get(line)[end], ChestBlockEntity.class), Items.DIRT);
                }
            }
            check(helper, dirt[0][0] == 3 && dirt[0][1] == 3, "two outlets of one priority should take three each: " + dirt[0][0] + ", " + dirt[0][1]);
            check(helper, dirt[1][0] == 0 && dirt[1][1] == 6, "the full one passed over for the other: " + dirt[1][0] + ", " + dirt[1][1]);
            check(helper, dirt[2][0] == 0 && dirt[2][1] == 6, "the stopped one passed over, its priority higher: " + dirt[2][0] + ", " + dirt[2][1]);
        });
    }

    /**
     * An outlet taken away while something is on its way to it, and no other on the line: what was bound for it comes
     * back into the intake's buffer once it has waited its while for the outlet, where a comparator reads it, and the
     * intake says it has no outlet.
     */
    static void outletGone(GameTestHelper helper) {
        line(helper, 1, 5);
        BlockPos intakePos = new BlockPos(1, 2, 1);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(intakePos, LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.EMERALD, 1));
        // sent at a hopper's pace, eight ticks a pipe along three: still on its way a dozen ticks in
        helper.runAfterDelay(12, () -> {
            check(helper, intake.inTransit() == 1 && intake.isEmpty(), "the emerald should be on its way");
            check(helper, comparator(helper, intakePos) == 0, "a comparator reads nothing with the buffer empty");
            helper.destroyBlock(new BlockPos(5, 2, 1));
        });
        helper.succeedWhen(() -> {
            check(helper, countIn(intake, Items.EMERALD) == 1 && intake.inTransit() == 0, "the emerald should be back in the buffer");
            check(helper, comparator(helper, intakePos) > 0, "where a comparator reads it");
            check(helper, intake.status() == HopperStatus.NO_OUTLET, "and the intake says it has no outlet: " + intake.status());
        });
    }

    /**
     * A line longer than the old cap of 128 items on their way: 156 pipes coiled through the arena (rows two apart, layers
     * two apart, so each pipe joins only the next), a diamond gear (an item every two ticks, two ticks a pipe). It keeps
     * its pace - more than 128 on their way at once, never saying the line is full - and they come out at the far end.
     */
    static void longLine(GameTestHelper helper) {
        List<BlockPos> cells = new java.util.ArrayList<>();
        int[] layers = {1, 3, 5, 7, 9};
        for (int layer = 0; layer < layers.length; layer++) {
            int y = layers[layer];
            int[] rows = layer % 2 == 0 ? new int[] {0, 2, 4, 6} : new int[] {6, 4, 2, 0};
            for (int row = 0; row < rows.length; row++) {
                for (int i = 0; i < 7; i++) {
                    cells.add(new BlockPos(row % 2 == 0 ? i : 6 - i, y, rows[row]));
                }
                if (row < rows.length - 1) {
                    cells.add(new BlockPos(row % 2 == 0 ? 6 : 0, y, (rows[row] + rows[row + 1]) / 2));
                }
            }
            if (layer < layers.length - 1) {
                BlockPos last = cells.getLast();
                cells.add(last.above());
            }
        }
        BlockPos intakePos = cells.getFirst();
        BlockPos outletPos = cells.get(cells.size() - 2);
        BlockPos chestPos = cells.getLast();
        place(helper, intakePos, TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        for (BlockPos pipe : cells.subList(1, cells.size() - 2)) {
            place(helper, pipe, TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        }
        Direction toChest = Direction.getApproximateNearest(chestPos.getX() - outletPos.getX(), chestPos.getY() - outletPos.getY(),
                chestPos.getZ() - outletPos.getZ());
        place(helper, outletPos, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, toChest));
        helper.setBlock(chestPos, Blocks.CHEST);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(intakePos, LongHopperIntakeBlockEntity.class);
        intake.gearSlot().setItem(0, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        for (int i = 0; i < LongHopperIntakeBlockEntity.BUFFER; i++) {
            intake.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        int pipes = cells.size() - 3;
        boolean[] jammed = {false};
        helper.onEachTick(() -> jammed[0] |= intake.status() == HopperStatus.JAMMED);
        helper.runAfterDelay(300, () -> {
            check(helper, intake.outlets() == 1, "the line should reach its outlet " + pipes + " pipes away: " + intake.outlets());
            check(helper, intake.inTransit() > 128, "more than 128 should be on their way at a diamond gear's pace: " + intake.inTransit());
        });
        helper.succeedWhen(() -> {
            check(helper, !jammed[0], "the intake should never say its line is full");
            check(helper, countIn(helper.getBlockEntity(chestPos, ChestBlockEntity.class), Items.COBBLESTONE) >= 20,
                    "cobblestone should come out at the far end, one every two ticks");
        });
    }

    /**
     * A fast intake (a netherite gear: four at a time, every tick) into a chest with room for three: it sends three and
     * no more - the rest wait in its buffer, where a comparator reads them, not on their way to be tried again and again
     * where they arrive - and says its outlets are full.
     */
    static void noMoreThanRoom(GameTestHelper helper) {
        BlockPos chestPos = line(helper, 1, 5);
        ChestBlockEntity chest = helper.getBlockEntity(chestPos, ChestBlockEntity.class);
        for (int i = 0; i < chest.getContainerSize() - 1; i++) {
            chest.setItem(i, new ItemStack(Items.STONE, 64));
        }
        chest.setItem(chest.getContainerSize() - 1, new ItemStack(Items.DIRT, 61));
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        intake.gearSlot().setItem(0, new ItemStack(ModItems.NETHERITE_SORTER_GEAR.get()));
        intake.setItem(0, new ItemStack(Items.DIRT, 64));
        helper.onEachTick(() -> check(helper, intake.inTransit() <= 1,
                "no more should be on their way than the chest has room for: " + intake.inTransit() + " lots"));
        helper.succeedWhen(() -> {
            check(helper, countIn(chest, Items.DIRT) == 64, "the chest should be filled: " + countIn(chest, Items.DIRT));
            check(helper, countIn(intake, Items.DIRT) == 61 && intake.inTransit() == 0, "the rest should wait in the buffer: " + countIn(intake, Items.DIRT));
            check(helper, intake.status() == HopperStatus.FULL, "and the intake say its outlets are full: " + intake.status());
        });
    }

    /**
     * Items on their way are saved with the intake without their pipes (a busy long line wrote its every pipe again for
     * every item on it), and after loading take their route's pipes again and come through.
     */
    static void reload(GameTestHelper helper) {
        BlockPos chestPos = line(helper, 1, 5);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.EMERALD, 3));
        // a hopper's pace: one sent every eight ticks, eight ticks a pipe along three
        helper.runAfterDelay(12, () -> {
            check(helper, intake.inTransit() == 2, "two emeralds should be on their way: " + intake.inTransit());
            var registries = helper.getLevel().registryAccess();
            CompoundTag saved = intake.saveWithoutMetadata(registries);
            ListTag transits = saved.getListOrEmpty("transits");
            check(helper, transits.size() == 2, "both should be saved: " + transits.size());
            for (int i = 0; i < transits.size(); i++) {
                CompoundTag transit = transits.getCompoundOrEmpty(i);
                check(helper, transit.contains("stack") && transit.contains("outlet") && transit.contains("ticks") && !transit.contains("path"),
                        "each saved as what it is, where it goes and when it gets there, not its pipes: " + transit);
            }
            intake.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
            check(helper, intake.inTransit() == 2, "and loaded again: " + intake.inTransit());
        });
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(chestPos, ChestBlockEntity.class), Items.EMERALD) == 3, "all three should reach the chest");
            check(helper, intake.isEmpty() && intake.inTransit() == 0, "none left behind");
        });
    }

    /**
     * A line no block told of - set down without its blocks' placing run, as a structure, another mod or a chunk loading
     * after the intake's sets one - is found by an intake that has no outlet within a second or two: it looks again,
     * as Nookworks' networks are walked again, rather than waiting for a change that never comes.
     */
    static void unannounced(GameTestHelper helper) {
        BlockPos intakePos = new BlockPos(1, 2, 1);
        place(helper, intakePos, TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(intakePos, LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.EMERALD));
        helper.runAfterDelay(5, () -> {
            check(helper, intake.status() == HopperStatus.NO_OUTLET, "alone, it has no outlet: " + intake.status());
            int quietly = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ON_PLACE;
            ServerLevel level = helper.getLevel();
            level.setBlock(helper.absolutePos(new BlockPos(2, 2, 1)), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState(), quietly);
            level.setBlock(helper.absolutePos(new BlockPos(3, 2, 1)), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState(), quietly);
            level.setBlock(helper.absolutePos(new BlockPos(4, 2, 1)),
                    TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST), quietly);
            helper.setBlock(new BlockPos(5, 2, 1), Blocks.CHEST);
        });
        helper.succeedWhen(() -> check(helper, countIn(helper.getBlockEntity(new BlockPos(5, 2, 1), ChestBlockEntity.class), Items.EMERALD) == 1,
                "the emerald should find its way along the line set down unannounced"));
    }

    /**
     * Two lines side by side: a pipe set down against one makes its intake walk its line again, and only it; a pipe set
     * down away from both makes neither walk (every intake in the level walked again at any pipe set down anywhere).
     */
    static void localChange(GameTestHelper helper) {
        line(helper, 1, 4);
        line(helper, 5, 4);
        LongHopperIntakeBlockEntity a = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        LongHopperIntakeBlockEntity b = helper.getBlockEntity(new BlockPos(1, 2, 5), LongHopperIntakeBlockEntity.class);
        int[] walks = new int[2];
        helper.runAfterDelay(5, () -> {
            check(helper, a.walks() == 1 && b.walks() == 1, "each should have walked its line once: " + a.walks() + ", " + b.walks());
            place(helper, new BlockPos(5, 6, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
            walks[0] = a.walks();
            walks[1] = b.walks();
        });
        helper.runAfterDelay(8, () -> {
            check(helper, a.walks() == walks[0] && b.walks() == walks[1], "a pipe away from both lines should make neither walk again: "
                    + a.walks() + ", " + b.walks());
            place(helper, new BlockPos(2, 3, 5), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        });
        helper.runAfterDelay(11, () -> {
            check(helper, b.walks() == walks[1] + 1, "a pipe set on the second line should make its intake walk again: " + b.walks());
            check(helper, a.walks() == walks[0], "and not the first's: " + a.walks());
            helper.succeed();
        });
    }

    /**
     * An outlet before stone has nothing to fill; the stone swapped for a chest - with no word to its neighbours, so only
     * the chest's block entity coming tells of it - and it fills the chest: what it hands into is kept, and looked up anew
     * when that changes.
     */
    static void targetLater(GameTestHelper helper) {
        BlockPos chestPos = line(helper, 1, 4);
        helper.setBlock(chestPos, Blocks.STONE);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.DIRT, 2));
        helper.runAfterDelay(20, () -> {
            check(helper, intake.status() == HopperStatus.FULL && countIn(intake, Items.DIRT) == 2, "before stone it should send nothing: " + intake.status());
            helper.getLevel().setBlock(helper.absolutePos(chestPos), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        helper.succeedWhen(() -> check(helper, helper.getBlockEntity(chestPos, ChestBlockEntity.class) != null
                && countIn(helper.getBlockEntity(chestPos, ChestBlockEntity.class), Items.DIRT) == 2, "the chest set there later should be filled"));
    }

    /**
     * Joined at a side, a line bends (the user, 2026-10-26: an L, not a T): an intake with a pipe at its side and none
     * below ends its neck in the bend, nothing under it; one with a pipe below runs its neck on down. An outlet made at
     * the line's end over a chest points down into it, fed from the side, and fills it.
     */
    static void bends(GameTestHelper helper) {
        place(helper, new BlockPos(1, 2, 1), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 1), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.CHEST);
        BlockPos outletAt = helper.absolutePos(new BlockPos(3, 2, 1));
        helper.getLevel().setBlock(outletAt, LongHopperRoles.stateFor(LongHopperRoles.Role.OUTLET, helper.getLevel(), outletAt, Direction.UP),
                Block.UPDATE_ALL);
        BlockState outlet = helper.getBlockState(new BlockPos(3, 2, 1));
        check(helper, outlet.getValue(LongHopperOutletBlock.FACING) == Direction.DOWN, "the outlet should point down into the chest: "
                + outlet.getValue(LongHopperOutletBlock.FACING));
        check(helper, LongHopperOutletBlock.feedSide(outlet) == Direction.WEST && LongHopperOutletBlock.sideFed(outlet),
                "fed from its side, the line's: " + outlet.getValue(LongHopperOutletBlock.FEED));
        check(helper, outlet.getShape(helper.getLevel(), outletAt).max(Direction.Axis.Y) <= 12 / 16.0 + 1e-6,
                "no stub of pipe should stand over a side-fed outlet's bend");
        check(helper, helper.getBlockState(new BlockPos(2, 2, 1)).getValue(PipeBlock.EAST),
                "the pipe should join the side-fed outlet");
        BlockState intake = helper.getBlockState(new BlockPos(1, 2, 1));
        check(helper, intake.getShape(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))).min(Direction.Axis.Y) >= 4 / 16.0 - 1e-6,
                "an intake joined at its side only should end its neck in the bend, nothing under it");
        place(helper, new BlockPos(1, 2, 4), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(1, 1, 4), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 4), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        check(helper, helper.getBlockState(new BlockPos(1, 2, 4)).getShape(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 4)))
                .min(Direction.Axis.Y) == 0, "an intake joined below should run its neck on down");
        helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class).setItem(0, new ItemStack(Items.DIRT, 3));
        helper.succeedWhen(() -> check(helper, countIn(helper.getBlockEntity(new BlockPos(3, 1, 1), ChestBlockEntity.class), Items.DIRT) == 3,
                "the side-fed outlet should fill the chest under it"));
    }

    /**
     * One item, the Long Hopper, is all three blocks' item - each gives it back, the pick key and Jade name it - and its
     * model shows its funnel with a length of its pipe run out of its side past the block, drawn smaller to fit; the three
     * old items are gone.
     */
    static void itemDisplay(GameTestHelper helper) {
        for (Block block : List.of(TecBlocks.LONG_HOPPER_PIPE.get(), TecBlocks.LONG_HOPPER_INTAKE.get(), TecBlocks.LONG_HOPPER_OUTLET.get())) {
            check(helper, block.asItem() == TecItems.LONG_HOPPER.get(), block + "'s item should be the Long Hopper: " + block.asItem());
        }
        for (String gone : List.of("long_hopper_pipe", "long_hopper_intake", "long_hopper_outlet")) {
            check(helper, !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(dev.nooktech.NookTech.id(gone)), gone + " is no item now");
        }
        com.google.gson.JsonObject definition = DataTests.read("/assets/nooktech/items/long_hopper.json");
        com.google.gson.JsonObject model = DataTests.read("/assets/nooktech/models/item/long_hopper.json");
        check(helper, definition != null && model != null, "the Long Hopper's item model should be there");
        check(helper, definition.getAsJsonObject("model").get("model").getAsString().equals("nooktech:item/long_hopper"), "and used");
        boolean pipeOut = false;
        for (var element : model.getAsJsonArray("elements")) {
            pipeOut |= element.getAsJsonObject().getAsJsonArray("from").get(2).getAsDouble() < 0;
        }
        check(helper, pipeOut, "its pipe should run out past the block");
        check(helper, model.getAsJsonObject("display").getAsJsonObject("gui").getAsJsonArray("scale").get(0).getAsDouble() < 0.625,
                "drawn smaller than a block in the inventory, so the whole fits");
        helper.succeed();
    }

    /**
     * The intake's redstone mode, as a Nookworks machine's: set to work only on a signal, with none it neither draws from
     * the chest over it nor sends what it holds, and says so; a signal beside it, and both go along the line.
     */
    static void intakeRedstone(GameTestHelper helper) {
        BlockPos target = line(helper, 1, 4);
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.above(), Blocks.CHEST);
        ChestBlockEntity above = helper.getBlockEntity(at.above(), ChestBlockEntity.class);
        above.setItem(0, new ItemStack(Items.COBBLESTONE, 2));
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(at, LongHopperIntakeBlockEntity.class);
        intake.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        intake.setItem(0, new ItemStack(Items.DIRT, 2));
        helper.runAfterDelay(40, () -> {
            check(helper, intake.status() == HopperStatus.REDSTONE, "with no signal it should say redstone holds it: " + intake.status());
            check(helper, countIn(above, Items.COBBLESTONE) == 2, "it draws nothing from the chest over it");
            check(helper, countIn(intake, Items.DIRT) == 2 && intake.inTransit() == 0, "and sends nothing along");
            helper.setBlock(new BlockPos(0, 2, 1), Blocks.REDSTONE_BLOCK);
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(target, ChestBlockEntity.class);
            check(helper, countIn(chest, Items.DIRT) == 2 && countIn(chest, Items.COBBLESTONE) == 2,
                    "with a signal, what it held and what it drew should reach the chest");
        });
    }

    /**
     * A side of a pipe switched off with Nookworks' Wrench, sneaking, as Nookworks' own pipes are (PipeSides): the pipe
     * it joined is switched with it, the line is cut there and the intake says it has no outlet; switched on again, the
     * line carries.
     */
    static void pipeSide(GameTestHelper helper) {
        BlockPos target = line(helper, 1, 5);
        BlockPos pipe = new BlockPos(2, 2, 1);
        BlockPos next = new BlockPos(3, 2, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos at = helper.absolutePos(pipe);
        UseOnContext eastSide = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(0.45, 0, 0), Direction.EAST, at, false));
        check(helper, wrench.getItem().onItemUseFirst(wrench, eastSide).consumesAction(), "the Wrench should switch the side");
        check(helper, PipeSides.isOff(helper.getBlockState(pipe), Direction.EAST) && PipeSides.isOff(helper.getBlockState(next), Direction.WEST),
                "the side is off, and the pipe it joined with it");
        check(helper, !helper.getBlockState(pipe).getValue(PipeBlock.EAST), "drawn apart there");
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.EMERALD, 2));
        helper.runAfterDelay(40, () -> {
            check(helper, intake.status() == HopperStatus.NO_OUTLET, "cut, the line has no outlet: " + intake.status());
            check(helper, countIn(intake, Items.EMERALD) == 2 && intake.inTransit() == 0, "and nothing goes along it");
            check(helper, wrench.getItem().onItemUseFirst(wrench, eastSide).consumesAction()
                    && !PipeSides.isOff(helper.getBlockState(pipe), Direction.EAST), "switched on again");
        });
        helper.succeedWhen(() -> check(helper, countIn(helper.getBlockEntity(target, ChestBlockEntity.class), Items.EMERALD) == 2,
                "joined again, the line carries both emeralds to the chest"));
    }

    /**
     * The intake takes in from any side - a Sorter's outlet or a machine beside it, a hopper over it - as well as from what
     * lies in its funnel; nothing takes out of it.
     */
    static void everySide(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        place(helper, at, TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(at, LongHopperIntakeBlockEntity.class);
        for (Direction side : Direction.values()) {
            var items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(at), side);
            check(helper, items != null, "it should offer its buffer " + side);
            try (Transaction transaction = Transaction.openRoot()) {
                check(helper, items.insert(ItemResource.of(Items.COBBLESTONE), 1, transaction) == 1, "it should take in from " + side);
                transaction.commit();
            }
            try (Transaction transaction = Transaction.openRoot()) {
                check(helper, items.extract(ItemResource.of(Items.COBBLESTONE), 1, transaction) == 0, "and give nothing out " + side);
            }
        }
        check(helper, countIn(intake, Items.COBBLESTONE) == 6, "one from each of its six sides: " + countIn(intake, Items.COBBLESTONE));
        helper.succeed();
    }

    /**
     * An outlet over a low floor sets down no more there than over a full one: swords set down before it on a carpet (its
     * top a sixteenth of a block high, under what was counted), and under one pointing down two blocks over a carpet -
     * four lie there, the fifth waits in its intake and the outlet says things lie piled (it set down all its line
     * carried). Over a lone fence post, beside which what it sets down would fall past, it sets nothing down.
     */
    static void lowFloor(GameTestHelper helper) {
        // z 1: intake, pipe, outlet facing east over a carpet
        place(helper, new BlockPos(1, 2, 1), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 2, 1), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 1), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(4, 0, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 1, 1), Blocks.MOSS_CARPET);
        // z 4: intake, pipe, outlet under the pipe pointing down, a carpet two blocks below it
        place(helper, new BlockPos(1, 4, 4), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(2, 4, 4), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(2, 3, 4), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.DOWN));
        helper.setBlock(new BlockPos(2, 0, 4), Blocks.STONE);
        helper.setBlock(new BlockPos(2, 1, 4), Blocks.MOSS_CARPET);
        List<LongHopperIntakeBlockEntity> intakes = List.of(helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class),
                helper.getBlockEntity(new BlockPos(1, 4, 4), LongHopperIntakeBlockEntity.class));
        for (LongHopperIntakeBlockEntity intake : intakes) {
            intake.gearSlot().setItem(0, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
            for (int i = 0; i < LongHopperIntakeBlockEntity.BUFFER; i++) {
                intake.setItem(i, new ItemStack(Items.IRON_SWORD));
            }
        }
        // z 6: an outlet on a pipe facing east over a lone fence post
        place(helper, new BlockPos(2, 2, 6), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 6), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(4, 0, 6), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 1, 6), Blocks.OAK_FENCE);
        check(helper, status(helper, new BlockPos(3, 2, 6)) == OutletStatus.NO_TARGET,
                "over a fence post, where it would fall past, it sets nothing down: " + status(helper, new BlockPos(3, 2, 6)));
        List<BlockPos> outlets = List.of(new BlockPos(3, 2, 1), new BlockPos(2, 3, 4));
        List<BlockPos> fronts = List.of(new BlockPos(4, 2, 1), new BlockPos(2, 2, 4));
        List<String> how = List.of("facing east over a carpet", "pointing down at a carpet");
        helper.runAfterDelay(60, () -> {
            for (int i = 0; i < outlets.size(); i++) {
                List<ItemEntity> swords = lying(helper, fronts.get(i));
                check(helper, swords.size() == LongHopperOutletBlockEntity.MOST_LYING,
                        "four swords should lie before the outlet " + how.get(i) + ": " + swords.size());
                check(helper, countIn(intakes.get(i), Items.IRON_SWORD) == 1,
                        "the fifth kept back in its intake: " + countIn(intakes.get(i), Items.IRON_SWORD));
                check(helper, status(helper, outlets.get(i)) == OutletStatus.CROWDED, "the outlet " + how.get(i) + " should say things lie piled");
            }
            helper.succeed();
        });
    }

    /**
     * Five speed gears shift-clicked from the inventory into an intake with an empty fitting: one is fitted and four stay
     * in the inventory (vanilla's shift-click loop pushed the four into the buffer, to be sent down the line).
     */
    static void shiftClickGear(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        place(helper, at, TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(at, LongHopperIntakeBlockEntity.class);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        AbstractContainerMenu menu = intake.createMenu(0, player.getInventory(), player);
        player.getInventory().setItem(9, new ItemStack(ModItems.GOLD_SORTER_GEAR.get(), 5));
        // the buffer, then the fitting, then the inventory from its first row (slot 9)
        menu.clicked(LongHopperIntakeBlockEntity.BUFFER + 1, 0, ContainerInput.QUICK_MOVE, player);
        ItemStack fitted = intake.gearSlot().getItem(0);
        check(helper, fitted.is(ModItems.GOLD_SORTER_GEAR.get()) && fitted.getCount() == 1, "one gear should be fitted: " + fitted);
        check(helper, player.getInventory().getItem(9).getCount() == 4, "four left in the inventory: " + player.getInventory().getItem(9));
        check(helper, intake.isEmpty(), "none in the buffer, to be sent down the line");
        helper.succeed();
    }

    /**
     * An outlet on the outer edge of the last loaded chunk - as a long line's far end is, past the players - asked by its
     * intake whether it is open: it is not, for now, and asking it loads nothing past it (reading its redstone signal
     * read the block beside it, out in a chunk not loaded, and loaded that chunk for a tick at every beat). One well
     * inside the loaded world is asked as ever. (Outlets made here and not set down: asked as an intake asks.)
     */
    static void edgeOfTheLoadedWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(3, 2, 3));
        int z = SectionPos.blockToSectionCoord(origin.getZ());
        int edge = SectionPos.blockToSectionCoord(origin.getX());
        while (level.getChunkSource().getChunkNow(edge + 1, z) != null) {
            edge++;
            check(helper, edge - SectionPos.blockToSectionCoord(origin.getX()) < 1024, "no end found to the loaded world eastward");
        }
        BlockPos last = new BlockPos(SectionPos.sectionToBlockCoord(edge) + 15, origin.getY(), SectionPos.sectionToBlockCoord(z) + 8);
        BlockState facingBack = TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.WEST);
        LongHopperOutletBlockEntity outer = new LongHopperOutletBlockEntity(last, facingBack);
        outer.setLevel(level);
        check(helper, !outer.open(), "an outlet on the edge of the loaded world should be stopped for now");
        check(helper, level.getChunkSource().getChunkNow(edge + 1, z) == null, "and asking it should load nothing past it");
        LongHopperOutletBlockEntity inner = new LongHopperOutletBlockEntity(origin, facingBack);
        inner.setLevel(level);
        check(helper, inner.open(), "one inside the loaded world, no signal at it, is open");
        helper.succeed();
    }

    /**
     * Nookworks' Wrench, sneaking, taken once round an outlet's six ways while items are on their way to it, as a player finding
     * which way it should face: what was on its way waits for it (at the first click everything on its way came back)
     * and goes into the chest once it faces it again; nothing is dropped.
     */
    static void turnedRound(GameTestHelper helper) {
        BlockPos chestPos = line(helper, 1, 5);
        BlockPos outletPos = new BlockPos(5, 2, 1);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.EMERALD, 3));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos at = helper.absolutePos(outletPos);
        Runnable click = () -> check(helper, wrench(helper, player, wrench, outletPos, Direction.UP, true).consumesAction()
                && helper.getBlockState(outletPos).is(TecBlocks.LONG_HOPPER_OUTLET.get()), "a sneak-use should turn the outlet, not change it");
        // a hopper's pace: one sent every eight ticks, eight ticks a pipe along three
        helper.runAfterDelay(12, () -> {
            check(helper, intake.inTransit() == 2, "two emeralds should be on their way: " + intake.inTransit());
            click.run();
            check(helper, helper.getBlockState(outletPos).getValue(LongHopperOutletBlock.FACING) != Direction.EAST, "the Wrench turns the outlet away");
        });
        helper.runAfterDelay(14, () -> check(helper, intake.inTransit() == 2 && countIn(intake, Items.EMERALD) == 1,
                "what was on its way should wait for the outlet turned away, not come back: " + intake.inTransit() + " on their way"));
        helper.runAfterDelay(16, () -> {
            for (int i = 0; i < 5; i++) {
                click.run();
            }
            check(helper, helper.getBlockState(outletPos).getValue(LongHopperOutletBlock.FACING) == Direction.EAST,
                    "round its six ways, it faces the chest again: " + helper.getBlockState(outletPos).getValue(LongHopperOutletBlock.FACING));
        });
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(chestPos, ChestBlockEntity.class), Items.EMERALD) == 3, "all three should reach the chest");
            check(helper, intake.isEmpty() && intake.inTransit() == 0, "none left behind");
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2), e -> e.getItem().is(Items.EMERALD)).isEmpty(),
                    "and none dropped");
        });
    }

    /**
     * An outlet broken while items are on their way to it, the intake's buffer full and a chest of cobblestone over its
     * funnel: what was on its way waits its while for the outlet, then comes back and - with no room in the buffer - is
     * held by the intake, not set down anywhere; a place freed in the buffer takes it in before the chest above can fill
     * it (U2-1: set down in its bowl, each place freed was drawn full from above first, and the items lay there till they
     * were gone). Held, it is saved and dropped with the block.
     */
    static void givenBackHeld(GameTestHelper helper) {
        line(helper, 1, 5);
        BlockPos intakePos = new BlockPos(1, 2, 1);
        helper.setBlock(intakePos.above(), Blocks.CHEST);
        net.minecraft.world.level.block.entity.ChestBlockEntity chest = helper.getBlockEntity(intakePos.above(),
                net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(intakePos, LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.EMERALD, 3));
        helper.runAfterDelay(12, () -> {
            check(helper, intake.inTransit() == 2, "two emeralds should be on their way: " + intake.inTransit());
            for (int i = 0; i < LongHopperIntakeBlockEntity.BUFFER; i++) {
                intake.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            }
            for (int i = 0; i < 27; i++) {
                chest.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            }
            helper.destroyBlock(new BlockPos(5, 2, 1));
        });
        helper.runAfterDelay(12 + LongHopperIntakeBlockEntity.LOST_WAIT + 30, () -> {
            check(helper, intake.inTransit() == 0, "after their wait they should come back: " + intake.inTransit());
            check(helper, intake.givenBackCount() == 2, "with no room in the buffer the intake holds them: " + intake.givenBackCount());
            BlockPos abs = helper.absolutePos(intakePos);
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(1),
                    e -> e.getItem().is(Items.EMERALD)).isEmpty(), "none set down in the world");
            intake.setItem(0, ItemStack.EMPTY);
            helper.runAfterDelay(2, () -> {
                check(helper, countIn(intake, Items.EMERALD) == 2 && intake.givenBackCount() == 0,
                        "the place freed takes them in before the chest above fills it: " + countIn(intake, Items.EMERALD));
                helper.succeed();
            });
        });
    }

    /**
     * One item down a line of three pipes, no gear (24 ticks on its way, three of its beats): from the moment it leaves
     * the buffer until it is in the chest, the intake says it sends - not "nothing to send", which its line and Jade
     * flickered to at every beat under a machine handing down one thing at a time - and once it is in, that it has
     * nothing to send.
     */
    static void sendingWhileOnItsWay(GameTestHelper helper) {
        BlockPos chestPos = line(helper, 1, 5);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.COBBLESTONE));
        boolean[] seenOnItsWay = {false};
        helper.onEachTick(() -> {
            if (intake.inTransit() > 0 && countIn(intake, Items.COBBLESTONE) == 0) {
                seenOnItsWay[0] = true;
                check(helper, intake.status() == HopperStatus.RUNNING, "with its item on its way it should say it sends: " + intake.status());
            }
        });
        helper.succeedWhen(() -> {
            check(helper, seenOnItsWay[0], "the item should have been seen on its way");
            check(helper, countIn(helper.getBlockEntity(chestPos, ChestBlockEntity.class), Items.COBBLESTONE) == 1, "the item should arrive");
            check(helper, intake.status() == HopperStatus.IDLE, "with nothing left, it should have nothing to send: " + intake.status());
        });
    }

    private static int comparator(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
    }

    /** An item of {@code item} held still in the air at {@code at} (in the test's frame), its pickup delay {@code delay}. */
    private static ItemEntity floating(GameTestHelper helper, net.minecraft.world.item.Item item, Vec3 at, int delay) {
        ItemEntity entity = helper.spawnItem(item, at);
        entity.setNoGravity(true);
        entity.setPickUpDelay(delay);
        return entity;
    }

    /**
     * Nookworks' Wrench takes a Long Hopper round its roles where it stands: set down it is a pipe; a plain use makes it an
     * intake (who made it keeps it), then an outlet facing away from the pipe it ends - its buffer, gear and what it had
     * on its way given to the player, nothing dropped - then a pipe again. A sneak-use on the pipe switches the side used
     * (Nookworks' own), on the outlet turns it to its next way; neither changes its role. An intake the Wrench makes waits
     * a second before it takes anything in, so a click on round to an outlet hands the player nothing from the chest over it.
     */
    static void wrenchRoles(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        place(helper, new BlockPos(1, 2, 2), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        helper.setBlock(new BlockPos(1, 1, 3), Blocks.STONE);
        ItemStack item = new ItemStack(TecItems.LONG_HOPPER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 3));
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP,
                floor, false)));
        BlockPos at = new BlockPos(1, 2, 3);
        check(helper, helper.getBlockState(at).is(TecBlocks.LONG_HOPPER_PIPE.get()), "set down, the Long Hopper is a pipe");
        check(helper, helper.getBlockState(at).getValue(PipeBlock.NORTH), "joined to the pipe beside it");

        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        check(helper, wrench(helper, player, wrench, at, Direction.UP, false).consumesAction()
                && helper.getBlockState(at).is(TecBlocks.LONG_HOPPER_INTAKE.get()), "a plain use makes it an intake");
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(at, LongHopperIntakeBlockEntity.class);
        check(helper, player.getUUID().equals(intake.owner()), "kept by who made it");
        check(helper, helper.getBlockState(at).getValue(LongHopperIntakeBlock.NORTH), "drawn joined to the pipe at its side");
        intake.setItem(0, new ItemStack(Items.EMERALD, 5));
        intake.gearSlot().setItem(0, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));

        check(helper, wrench(helper, player, wrench, at, Direction.UP, false).consumesAction()
                && helper.getBlockState(at).is(TecBlocks.LONG_HOPPER_OUTLET.get()), "again, an outlet");
        check(helper, helper.getBlockState(at).getValue(LongHopperOutletBlock.FACING) == Direction.SOUTH,
                "facing away from the pipe it ends: " + helper.getBlockState(at).getValue(LongHopperOutletBlock.FACING));
        check(helper, countIn(player.getInventory(), Items.EMERALD) == 5 && countIn(player.getInventory(), ModItems.GOLD_SORTER_GEAR.get()) == 1,
                "what the intake held is given back to the player");
        check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).isEmpty(), "nothing dropped");
        check(helper, player.getUUID().equals(helper.getBlockEntity(at, LongHopperOutletBlockEntity.class).owner()), "kept by who made it");

        check(helper, wrench(helper, player, wrench, at, Direction.UP, true).consumesAction()
                && helper.getBlockState(at).getValue(LongHopperOutletBlock.FACING) == Direction.WEST
                && helper.getBlockState(at).is(TecBlocks.LONG_HOPPER_OUTLET.get()), "sneaking, the Wrench turns the outlet on round");

        check(helper, wrench(helper, player, wrench, at, Direction.UP, false).consumesAction()
                && helper.getBlockState(at).is(TecBlocks.LONG_HOPPER_PIPE.get()), "a plain use makes it a pipe again");
        check(helper, helper.getBlockState(at).getValue(PipeBlock.NORTH), "joined again to the pipe beside it");

        BlockPos abs = helper.absolutePos(at);
        UseOnContext northSide = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0, -0.45), Direction.NORTH, abs, false));
        player.setShiftKeyDown(true);
        check(helper, wrench.getItem().onItemUseFirst(wrench, northSide).consumesAction() && PipeSides.isOff(helper.getBlockState(at), Direction.NORTH)
                && helper.getBlockState(at).is(TecBlocks.LONG_HOPPER_PIPE.get()), "sneaking, the Wrench switches the pipe's side off, as Nookworks' own");

        // a pipe under a chest of cobblestone taken round to an outlet, two clicks a quarter second apart: the intake it
        // is between them takes nothing from the chest, so the second click hands the player nothing of it
        player.setShiftKeyDown(false);
        BlockPos under = new BlockPos(4, 2, 3);
        place(helper, under, TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        helper.setBlock(under.above(), Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(under.above(), ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        check(helper, wrench(helper, player, wrench, under, Direction.UP, false).consumesAction()
                && helper.getBlockState(under).is(TecBlocks.LONG_HOPPER_INTAKE.get()), "the pipe under the chest made an intake");
        helper.startSequence()
                .thenExecuteAfter(5, () -> check(helper, wrench(helper, player, wrench, under, Direction.UP, false).consumesAction()
                        && helper.getBlockState(under).is(TecBlocks.LONG_HOPPER_OUTLET.get()), "a quarter second later, an outlet"))
                .thenExecute(() -> check(helper, countIn(chest, Items.COBBLESTONE) == 64 && countIn(player.getInventory(), Items.COBBLESTONE) == 0,
                        "the chest keeps all its cobblestone and the player got none: " + countIn(chest, Items.COBBLESTONE) + " in the chest, "
                                + countIn(player.getInventory(), Items.COBBLESTONE) + " given"))
                .thenSucceed();
    }

    /**
     * A pipe in the middle of a line made an intake while something is on its way through it: nothing is spilled - what
     * was on its way goes on through the new intake, met at its side as a pipe is, into the chest - and the new intake
     * sends on along the rest of the line.
     */
    static void switchedMidLine(GameTestHelper helper) {
        BlockPos chest = line(helper, 1, 6);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.EMERALD, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos mid = new BlockPos(4, 2, 1);
        helper.runAfterDelay(14, () -> {
            check(helper, intake.inTransit() == 1, "the emerald should be on its way: " + intake.inTransit());
            check(helper, wrench(helper, player, wrench, mid, Direction.UP, false).consumesAction()
                    && helper.getBlockState(mid).is(TecBlocks.LONG_HOPPER_INTAKE.get()), "the pipe made an intake");
            helper.getBlockEntity(mid, LongHopperIntakeBlockEntity.class).setItem(0, new ItemStack(Items.BRICK, 1));
        });
        helper.succeedWhen(() -> {
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2), e -> e.getItem().is(Items.EMERALD)).isEmpty(),
                    "nothing spilled");
            ChestBlockEntity into = helper.getBlockEntity(chest, ChestBlockEntity.class);
            check(helper, countIn(into, Items.EMERALD) == 1 && intake.inTransit() == 0, "the emerald goes on through the new intake into the chest");
            check(helper, countIn(into, Items.BRICK) == 1, "and the new intake sends on");
        });
    }

    /** Whatever it was made, a Long Hopper broken gives back one Long Hopper - and an intake its buffer and gear besides. */
    static void drops(GameTestHelper helper) {
        place(helper, new BlockPos(1, 2, 1), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 1), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(5, 2, 1), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState());
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(3, 2, 1), LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.EMERALD, 2));
        intake.gearSlot().setItem(0, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        for (int x : new int[] {1, 3, 5}) {
            helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(x, 2, 1)), true);
        }
        helper.runAfterDelay(2, () -> {
            List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2));
            int hoppers = dropped.stream().filter(e -> e.getItem().is(TecItems.LONG_HOPPER.get())).mapToInt(e -> e.getItem().getCount()).sum();
            int emeralds = dropped.stream().filter(e -> e.getItem().is(Items.EMERALD)).mapToInt(e -> e.getItem().getCount()).sum();
            int gears = dropped.stream().filter(e -> e.getItem().is(ModItems.GOLD_SORTER_GEAR.get())).mapToInt(e -> e.getItem().getCount()).sum();
            check(helper, hoppers == 3, "one Long Hopper from each: " + hoppers);
            check(helper, emeralds == 2 && gears == 1, "and the intake's buffer and gear: " + emeralds + ", " + gears);
            helper.succeed();
        });
    }

    /**
     * The pipe's look, as its blockstate draws it: a straight run plain - two arms meeting, no fitting, no collar - a bend
     * or a branch a fitting with a collar on each branch, an end a capped bore, a pipe on its own a fitting with an open
     * port each way: a plate on each face, inside its edges, so the fitting's black edges show (a collar each way, wider
     * than the fitting, met along its edges in a cage).
     */
    static void pipeLook(GameTestHelper helper) {
        com.google.gson.JsonObject states = DataTests.read("/assets/nooktech/blockstates/long_hopper_pipe.json");
        check(helper, states != null, "the pipe's blockstate should be there");
        List<String> straight = drawn(states, "north", "south");
        check(helper, straight.stream().allMatch(model -> model.endsWith("long_hopper_pipe_arm")) && straight.size() == 2,
                "a straight run is two arms, nothing more: " + straight);
        List<String> bend = drawn(states, "north", "east");
        check(helper, bend.stream().filter(model -> model.endsWith("_fitting")).count() == 1
                && bend.stream().filter(model -> model.endsWith("_collar")).count() == 2, "a bend is a fitting with two collars: " + bend);
        List<String> tee = drawn(states, "north", "south", "up");
        check(helper, tee.stream().filter(model -> model.endsWith("_collar")).count() == 3, "a branch, a collar on each: " + tee);
        check(helper, drawn(states, "west").stream().filter(model -> model.endsWith("_end")).count() == 1, "an end is capped");
        List<String> alone = drawn(states);
        check(helper, alone.stream().filter(model -> model.endsWith("_fitting")).count() == 1
                && alone.stream().filter(model -> model.endsWith("_port")).count() == 6 && alone.size() == 7,
                "alone, a fitting with a port each way: " + alone);
        com.google.gson.JsonArray fitting = DataTests.read("/assets/nooktech/models/block/long_hopper_pipe_fitting.json")
                .getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonArray("from");
        com.google.gson.JsonObject port = DataTests.read("/assets/nooktech/models/block/long_hopper_pipe_port.json")
                .getAsJsonArray("elements").get(0).getAsJsonObject();
        double edge = fitting.get(0).getAsDouble();   // the fitting's faces, this far in from the block's (it is drawn square)
        boolean inside = true;
        for (int i = 0; i < 2; i++) {
            inside &= port.getAsJsonArray("from").get(i).getAsDouble() > edge && port.getAsJsonArray("to").get(i).getAsDouble() < 16 - edge;
        }
        check(helper, inside && port.getAsJsonArray("to").get(2).getAsDouble() == edge && port.getAsJsonArray("from").get(2).getAsDouble() >= edge - 0.5,
                "each port a plate flush on the fitting's face, inside its edges: " + port);
        helper.succeed();
    }

    /** The models the pipe's blockstate draws with only {@code joined} sides joined. */
    private static List<String> drawn(com.google.gson.JsonObject states, String... joined) {
        List<String> sides = List.of(joined);
        List<String> models = new java.util.ArrayList<>();
        for (var part : states.getAsJsonArray("multipart")) {
            com.google.gson.JsonObject entry = part.getAsJsonObject();
            boolean applies = true;
            if (entry.has("when")) {
                for (var term : entry.getAsJsonObject("when").entrySet()) {
                    applies &= term.getValue().getAsString().equals(sides.contains(term.getKey()) ? "true" : "false");
                }
            }
            if (applies) {
                models.add(entry.getAsJsonObject("apply").get("model").getAsString());
            }
        }
        return models;
    }

    private HopperTests() {}
}

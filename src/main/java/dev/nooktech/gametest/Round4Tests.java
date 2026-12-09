package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.automation.FrontMachineBlock;
import dev.nooktech.hopper.LongHopperOutletBlock;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.hopper.OutletStatus;
import dev.nooktech.kinetic.Motors;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.steel.BrickFurnaceBlock;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nooktech.steel.FurnaceWorksBlock;
import dev.nooktech.tank.LargeExperienceTankBlockEntity;
import dev.nooktech.tank.LargeExperienceTankColumn;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.drive.BeltKind;
import dev.nookworks.drive.Belts;
import dev.nookworks.drive.DriveWheelBlock;
import dev.nookworks.drive.DriveWheelBlockEntity;
import dev.nookworks.feature.Permission;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.CopperTankColumn;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** The r21 review's fourth round of points for the add-on (Nookworks' AI_review/r21/for_tec_round4.md), each kept fixed. */
final class Round4Tests {
    static void register() {
        test("stacked_tanks_of_owners_who_may_not_move_together_are_no_one_column", Round4Tests::tankOwners);
        test("block_placer_posts_its_place_event_with_the_block_in_hand", Round4Tests::placerHand);
        test("block_placer_before_a_drive_belt_says_so_not_that_its_front_is_protected", Round4Tests::placerBelt);
        test("block_placer_sets_a_block_where_a_belts_leave_has_lapsed", Round4Tests::placerLapsedBelt);
        test("block_placer_asks_the_belt_of_a_doors_top_too", Round4Tests::placerDoorTop);
        test("a_built_furnaces_works_open_nothing_give_way_behind_it_and_go_when_it_turns", 200, Round4Tests::furnaceWorks);
        test("a_motor_run_dry_with_a_few_fe_left_counts_as_turning_nothing", Round4Tests::dryMotor);
        test("an_outlet_over_a_backed_up_belt_says_so_not_that_it_fills_it", Round4Tests::outletOverBelt);
        test("line_pieces_drop_to_a_bare_hand_machines_and_structural_steel_want_a_pickaxe", Round4Tests::bareHand);
        test("the_motors_screen_moves_what_it_does_not_take_between_inventory_and_hotbar", Round4Tests::motorShiftClick);
        test("block_placer_passes_over_a_block_that_cannot_stand_for_the_next", Round4Tests::placerSkips);
        test("a_gondola_rider_leaving_the_game_is_let_off_and_the_gondola_stays", Round4Tests::gondolaLogout);
        test("a_kill_only_mob_joins_the_book_of_every_player_who_fought_it", Round4Tests::bossCredit);
        test("a_catwalk_opens_its_rail_before_anything_climbed_and_a_piers_front", Round4Tests::catwalkClimbables);
        test("the_storage_terminal_writes_counts_as_nookworks_barrel_does", Round4Tests::storageCounts);
    }

    /**
     * Copper Tanks and Large Experience Tanks stacked, the upper one in a claim (a floor under it) and the lower a
     * stranger's: each stands alone, so the stranger's pipe or bucket draws nothing of the claimed one through theirs
     * (U4-1). One owner's stacked tanks are one column.
     */
    static void tankOwners(GameTestHelper helper) {
        BlockPos copperLow = new BlockPos(1, 1, 1);
        BlockPos xpLow = new BlockPos(4, 1, 1);
        helper.setBlock(copperLow, ModBlocks.COPPER_TANK.get());
        helper.setBlock(copperLow.above(), ModBlocks.COPPER_TANK.get());
        helper.setBlock(xpLow, TecBlocks.LARGE_EXPERIENCE_TANK.get());
        helper.setBlock(xpLow.above(), TecBlocks.LARGE_EXPERIENCE_TANK.get());
        CopperTankBlockEntity copperUnder = helper.getBlockEntity(copperLow, CopperTankBlockEntity.class);
        CopperTankBlockEntity copperOver = helper.getBlockEntity(copperLow.above(), CopperTankBlockEntity.class);
        LargeExperienceTankBlockEntity xpUnder = helper.getBlockEntity(xpLow, LargeExperienceTankBlockEntity.class);
        LargeExperienceTankBlockEntity xpOver = helper.getBlockEntity(xpLow.above(), LargeExperienceTankBlockEntity.class);
        UUID claimant = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        copperOver.setOwner(claimant);
        copperUnder.setOwner(stranger);
        xpOver.setOwner(claimant);
        xpUnder.setOwner(stranger);
        List<BlockPos> claimed = List.of(helper.absolutePos(copperLow.above()), helper.absolutePos(xpLow.above()));
        Consumer<BreakBlockEvent> claim = event -> {
            if (claimed.contains(event.getPos())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            check(helper, CopperTankColumn.tanks(copperUnder).size() == 1 && CopperTankColumn.tanks(copperOver).size() == 1,
                    "a stranger's Copper Tank under a claimed one is no column with it: " + CopperTankColumn.tanks(copperUnder).size());
            check(helper, LargeExperienceTankColumn.tanks(xpUnder).size() == 1 && LargeExperienceTankColumn.tanks(xpOver).size() == 1,
                    "nor a Large Experience Tank: " + LargeExperienceTankColumn.tanks(xpUnder).size());
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        copperUnder.setOwner(claimant);
        xpUnder.setOwner(claimant);
        check(helper, CopperTankColumn.tanks(copperUnder).size() == 2 && LargeExperienceTankColumn.tanks(xpUnder).size() == 2,
                "one owner's stacked tanks are one column");
        helper.succeed();
    }

    /**
     * The Block Placer's place event is posted with the block still in its hand, as a player's is: Nookworks' listeners
     * read it there - a named Lodestone's anvil name, a campfire set down lit - and found an empty hand (U10-1).
     */
    static void placerHand(GameTestHelper helper) {
        List<ItemStack> held = new ArrayList<>();
        BlockPos pos = new BlockPos(2, 1, 2);
        BlockPos front = helper.absolutePos(pos.east());
        Consumer<BlockEvent.EntityPlaceEvent> listen = event -> {
            // not Nookworks' own asking (Permission.mayPlace), which its listeners pass over
            if (event.getPos().equals(front) && !Permission.asking() && event.getEntity() instanceof Player player) {
                held.add(player.getMainHandItem().copy());
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, listen);
        TecGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(listen));
        BlockPlacerBlockEntity placer = placer(helper, pos, new ItemStack(Items.STONE, 4));
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(pos.east()).is(Blocks.STONE), "it places the stone");
            check(helper, !held.isEmpty() && held.getFirst().is(Items.STONE) && held.getFirst().getCount() == 1,
                    "with the stone in hand as the event is posted: " + held);
            check(helper, placer.getItem(0).getCount() == 3, "one used: " + placer.getItem(0));
        });
    }

    /**
     * A Block Placer whose front a Nookworks drive belt runs through sets nothing there, and says it is the belt - not a
     * claim, on land with none (U10-2). It does not try: Nookworks' Belts#keepsOut asked first, no placing is ever posted
     * there, so no place sound is heard at each try (the sound check of 2026-11-14, B7).
     */
    static void placerBelt(GameTestHelper helper) {
        DriveWheelBlockEntity a = wheel(helper, new BlockPos(1, 2, 1));
        DriveWheelBlockEntity b = wheel(helper, new BlockPos(5, 2, 1));
        check(helper, Belts.tie(helper.getLevel(), a, b, BeltKind.ROPE, null, new ItemStack(ModItems.ROPE.get())) == null, "a belt tied");
        BlockPos pos = new BlockPos(3, 2, 2);
        helper.setBlock(pos, TecBlocks.BLOCK_PLACER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, Direction.NORTH));
        BlockPlacerBlockEntity placer = helper.getBlockEntity(pos, BlockPlacerBlockEntity.class);
        placer.energy().set((int) placer.energy().getCapacityAsLong());
        placer.setRedstoneMode(RedstoneMode.ALWAYS);
        placer.setItem(0, new ItemStack(Items.STONE, 4));
        BlockPos cell = helper.absolutePos(new BlockPos(3, 2, 1));
        int[] tried = {0};
        java.util.function.Consumer<BlockEvent.EntityPlaceEvent> count = event -> {
            if (event.getPos().equals(cell)) {
                tried[0]++;
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, count);
        TecGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(count));
        check(helper, Belts.inABeltsWay(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 1)), Blocks.STONE.defaultBlockState()),
                "the cell in front of it, on the belt's line, is in the belt's way");
        helper.runAfterDelay(30, () -> {
            check(helper, placer.machineStatus() == TecStatus.BELT_IN_WAY, "it says a belt runs there: " + placer.machineStatus());
            check(helper, helper.getBlockState(new BlockPos(3, 2, 1)).isAir() && placer.getItem(0).getCount() == 4, "and sets nothing");
            check(helper, tried[0] == 0, "nor tries, heard: " + tried[0] + " placings posted there");
            helper.succeed();
        });
    }

    /**
     * A belt whose tier lost its leave to build where it runs (a claim made over its line since) gives way to a block set
     * there by whoever may build there, a hand's or a Block Placer's alike (Nookworks' Belts#onPlace): the Placer of the
     * claim's owner sets it (the self-review of 2026-11-15: asked before placing, it was kept out for good). A stand-in
     * claim refuses breaking the cell to all but the owner.
     */
    static void placerLapsedBelt(GameTestHelper helper) {
        DriveWheelBlockEntity a = wheel(helper, new BlockPos(1, 2, 1));
        DriveWheelBlockEntity b = wheel(helper, new BlockPos(5, 2, 1));
        check(helper, Belts.tie(helper.getLevel(), a, b, BeltKind.ROPE, null, new ItemStack(ModItems.ROPE.get())) == null, "a belt tied, by no one known");
        BlockPos pos = new BlockPos(3, 2, 2);
        helper.setBlock(pos, TecBlocks.BLOCK_PLACER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, Direction.NORTH));
        BlockPlacerBlockEntity placer = helper.getBlockEntity(pos, BlockPlacerBlockEntity.class);
        UUID owner = UUID.randomUUID();
        placer.setOwner(owner);
        placer.energy().set((int) placer.energy().getCapacityAsLong());
        placer.setRedstoneMode(RedstoneMode.ALWAYS);
        placer.setItem(0, new ItemStack(Items.STONE, 4));
        BlockPos cell = helper.absolutePos(new BlockPos(3, 2, 1));
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(cell) && (event.getPlayer() == null || !owner.equals(event.getPlayer().getUUID()))) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        TecGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(claim));
        check(helper, Belts.inABeltsWay(helper.getLevel(), cell, Blocks.STONE.defaultBlockState()), "the cell is on the belt's line");
        helper.succeedWhen(() -> check(helper, helper.getBlockState(new BlockPos(3, 2, 1)).is(Blocks.STONE) && placer.getItem(0).getCount() == 3,
                "the claim's owner's Placer sets its stone there: " + placer.machineStatus()));
    }

    /**
     * A door whose top would stand in a belt's way is kept out by the belt, and the Placer says so - not that its front is
     * protected (the self-review of 2026-11-15: only the block in front was asked, the door placed and taken back every
     * two seconds, the refusal named a claim's); its answer held, it is not tried every four ticks.
     */
    static void placerDoorTop(GameTestHelper helper) {
        // a belt along the door's way, a block up: through its top's panel, wherever on the block that stands
        DriveWheelBlockEntity a = wheel(helper, new BlockPos(3, 3, 0), Direction.EAST);
        DriveWheelBlockEntity b = wheel(helper, new BlockPos(3, 3, 4), Direction.EAST);
        check(helper, Belts.tie(helper.getLevel(), a, b, BeltKind.ROPE, null, new ItemStack(ModItems.ROPE.get())) == null, "a belt tied a block up");
        BlockPos pos = new BlockPos(3, 2, 2);
        helper.setBlock(pos, TecBlocks.BLOCK_PLACER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, Direction.NORTH));
        BlockPlacerBlockEntity placer = helper.getBlockEntity(pos, BlockPlacerBlockEntity.class);
        placer.energy().set((int) placer.energy().getCapacityAsLong());
        placer.setRedstoneMode(RedstoneMode.ALWAYS);
        placer.setItem(0, new ItemStack(Items.OAK_DOOR, 4));
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.STONE); // a floor for the door to stand on
        BlockPos cell = helper.absolutePos(new BlockPos(3, 2, 1));
        check(helper, !Belts.inABeltsWay(helper.getLevel(), cell, Blocks.STONE.defaultBlockState())
                && Belts.inABeltsWay(helper.getLevel(), cell.above(), Blocks.STONE.defaultBlockState()), "the belt runs over the cell, through the one above");
        int[] tried = {0};
        Consumer<BlockEvent.EntityPlaceEvent> count = event -> {
            if (event.getPos().equals(cell)) {
                tried[0]++;
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, count);
        TecGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(count));
        helper.runAfterDelay(30, () -> {
            check(helper, placer.machineStatus() == TecStatus.BELT_IN_WAY, "it says a belt is in the way: " + placer.machineStatus());
            check(helper, helper.getBlockState(new BlockPos(3, 2, 1)).isAir() && placer.getItem(0).getCount() == 4, "and sets no door");
            // one try's placing posts two events there: its owner's leave asked, then the placing itself
            check(helper, tried[0] <= 2, "one try in thirty ticks at most: " + tried[0]);
            helper.succeed();
        });
    }

    /**
     * A built Coke Oven's works: one standing behind its back wall gives way to a block set there, one in its own column
     * does not (U6-3); a click on one opens nothing, its screen opened at its door only (the user, 2026-11-26); its door
     * turned, the works it stood by its old front go (U6-2).
     */
    static void furnaceWorks(GameTestHelper helper) {
        // their doors sound as the nether bricks they are set in (the sound check of 2026-11-14: as metal)
        check(helper, TecBlocks.COKE_OVEN.get().defaultBlockState().getSounds().equals(java.util.Optional.of(BlockSoundSets.NETHER_BRICKS))
                && TecBlocks.BLAST_FURNACE.get().defaultBlockState().getSounds().equals(java.util.Optional.of(BlockSoundSets.NETHER_BRICKS)),
                "the Coke Oven and Blast Furnace sound as nether bricks");
        SteelTests.build(helper, BrickStructure.COKE_OVEN, SteelTests.FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(SteelTests.FRONT, CokeOvenBlockEntity.class);
        helper.startSequence().thenWaitUntil(() -> check(helper, oven.formed() && !works(helper, null).isEmpty(), "built, its works standing"))
                .thenExecute(() -> {
                    ServerPlayer stranger = TecGameTests.serverPlayer(helper);
                    BlockPos behind = works(helper, 3).getFirst();
                    BlockPos own = works(helper, 2).getFirst();
                    check(helper, replaceable(helper, stranger, behind) && !replaceable(helper, stranger, own),
                            "one behind its back wall gives way to a block, one in its own column not");
                    BlockPos door = helper.absolutePos(SteelTests.FRONT);
                    // a click on its pipe does nothing of its own, as on its bricks: the screen opens at the door only
                    // (the user, 2026-11-26)
                    BlockPos at = helper.absolutePos(own);
                    InteractionResult result = helper.getBlockState(own).useWithoutItem(helper.getLevel(), stranger,
                            new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
                    check(helper, result == InteractionResult.PASS && stranger.containerMenu == stranger.inventoryMenu,
                            "a click on its pipe opens nothing: " + result);
                    helper.getLevel().setBlockAndUpdate(door, helper.getBlockState(SteelTests.FRONT).setValue(TecMachineBlock.FACING, Direction.EAST));
                })
                .thenWaitUntil(() -> check(helper, !oven.formed() && works(helper, null).isEmpty(),
                        "turned, it stands no longer built and its old works are gone: " + works(helper, null).size()))
                .thenExecute(() -> check(helper, !helper.getBlockState(SteelTests.FRONT).getValue(BrickFurnaceBlock.FORMED), "shown so"))
                .thenSucceed();
    }

    /**
     * A Motor left with a few FE, short of a working tick, which it never spends: not trying to turn, so its line claims
     * nothing and says it turns nothing (U3-2). With a tick's power it is again.
     */
    static void dryMotor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.EAST));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        motor.energy().set(5);
        check(helper, !Motors.active(motor), "with 5 FE it is not trying to turn");
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        check(helper, Motors.active(motor), "full, it is");
        helper.succeed();
    }

    /**
     * An outlet over a flat belt, pointing down onto it, whose run is backed up into a full chest at its end: it says the
     * belt is backed up, as one pointing at the belt's side does - not that it fills the belt, delivering nothing (U2-2).
     */
    static void outletOverBelt(GameTestHelper helper) {
        BlockPos chestPos = new BlockPos(4, 1, 3);
        helper.setBlock(chestPos, Blocks.CHEST);
        net.minecraft.world.level.block.entity.ChestBlockEntity chest = helper.getBlockEntity(chestPos,
                net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, new ItemStack(Items.STONE, 64));
        }
        for (int x = 1; x <= 3; x++) {
            helper.setBlock(new BlockPos(x, 1, 3), TecBlocks.CONVEYOR_BELT.get().defaultBlockState()
                    .setValue(dev.nooktech.conveyor.ConveyorBeltBlock.FACING, Direction.EAST));
        }
        helper.setBlock(new BlockPos(2, 1, 2), ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.SOUTH));
        MotorBlockEntity motor = helper.getBlockEntity(new BlockPos(2, 1, 2), MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        double onBelt = 1 + dev.nooktech.conveyor.ConveyorBeltBlock.HEIGHT / 16.0 + 0.05;
        for (int i = 0; i < LongHopperOutletBlockEntity.MOST_LYING; i++) {
            helper.spawnItem(Items.COBBLESTONE, new Vec3(3.6, onBelt, 3.5)).setItem(new ItemStack(Items.COBBLESTONE, 64));
        }
        helper.setBlock(new BlockPos(1, 3, 3), TecBlocks.LONG_HOPPER_INTAKE.get());
        helper.setBlock(new BlockPos(1, 2, 3), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.DOWN));
        LongHopperOutletBlockEntity outlet = helper.getBlockEntity(new BlockPos(1, 2, 3), LongHopperOutletBlockEntity.class);
        helper.succeedWhen(() -> check(helper, outlet.status(helper.getLevel()) == OutletStatus.BELT_BACKED_UP,
                "it says the belt is backed up: " + outlet.status(helper.getLevel())));
    }

    /**
     * The pieces of a line - the Long Hopper's, the Storage Cable and its Stock Sensor, the shaft family - drop to a bare
     * hand, as Nookworks' pipes and Energy Cable do, a pickaxe only quicker (the user, 2026-11-06: 「ケーブルは素手でも落ちる」);
     * a machine, the belt and the structural steel still want a pickaxe.
     */
    static void bareHand(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (var block : List.of(TecBlocks.LONG_HOPPER_PIPE, TecBlocks.LONG_HOPPER_INTAKE, TecBlocks.LONG_HOPPER_OUTLET, TecBlocks.STORAGE_CABLE,
                TecBlocks.STOCK_SENSOR, TecBlocks.SHAFT, TecBlocks.BEVEL_GEARBOX, TecBlocks.CLUTCH, TecBlocks.REVERSING_GEAR, TecBlocks.HOBSON_JOINT)) {
            BlockState state = block.get().defaultBlockState();
            if (state.requiresCorrectToolForDrops() || !state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)) {
                wrong.add(block.getId() + " should drop to a hand, quicker with a pickaxe");
            }
        }
        for (var block : List.of(TecBlocks.QUARRY, TecBlocks.CONVEYOR_BELT, TecBlocks.CATWALK, TecBlocks.ZIPLINE_ANCHOR)) {
            if (!block.get().defaultBlockState().requiresCorrectToolForDrops()) {
                wrong.add(block.getId() + " should want a pickaxe");
            }
        }
        check(helper, wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /**
     * On the Motor's screen, what it does not take - stone - goes from the inventory to the hotbar and back, as at
     * vanilla's furnace (the user, 2026-11-06: 「ぜひバニラと合わせて」); a speed gear goes into its fitting while its Add-on tab is
     * open (TabTests).
     */
    static void motorShiftClick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.EAST));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        dev.nooktech.kinetic.MotorMenu menu = new dev.nooktech.kinetic.MotorMenu(0, player.getInventory(), motor);
        int start = menu.slots.size() - 36;
        player.getInventory().setItem(9, new ItemStack(Items.STONE, 10));
        menu.quickMoveStack(player, start);
        check(helper, player.getInventory().getItem(9).isEmpty() && player.getInventory().countItem(Items.STONE) == 10
                && player.getInventory().getItem(0).is(Items.STONE), "stone goes from the inventory to the hotbar");
        menu.quickMoveStack(player, start + 27);
        check(helper, player.getInventory().getItem(0).isEmpty() && player.getInventory().getItem(9).is(Items.STONE), "and back");
        helper.succeed();
    }

    /**
     * A Block Placer with a sapling first and cobblestone after, facing a space over stone: the sapling cannot stand
     * there, so it is passed over and the cobblestone set (the user, 2026-11-06, D11-5: it stopped the whole Placer).
     */
    static void placerSkips(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.east().below(), Blocks.STONE);
        BlockPlacerBlockEntity placer = placer(helper, pos, new ItemStack(Items.OAK_SAPLING));
        placer.setItem(1, new ItemStack(Items.COBBLESTONE, 2));
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(pos.east()).is(Blocks.COBBLESTONE), "the cobblestone is set");
            check(helper, placer.getItem(0).is(Items.OAK_SAPLING) && placer.getItem(1).getCount() == 1, "the sapling passed over, kept");
        });
    }

    /**
     * A gondola's rider leaving the game is let off before they are saved, and the gondola stays with its cargo: the game
     * took it along with them, a shared line's cargo too (the user, 2026-11-06, D12-5).
     */
    static void gondolaLogout(GameTestHelper helper) {
        var level = helper.getLevel();
        dev.nooktech.ropeway.Gondola gondola = dev.nooktech.registry.TecEntities.GONDOLA.get().create(level,
                net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        gondola.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3))));
        level.addFreshEntity(gondola);
        gondola.cargo().setItem(0, new ItemStack(Items.DIAMOND, 3));
        ServerPlayer rider = TecGameTests.serverPlayer(helper);
        check(helper, rider.startRiding(gondola, true, true) && rider.getVehicle() == gondola, "aboard");
        gondola.loggedOut(rider);
        check(helper, !rider.isPassenger() && gondola.isAlive() && !gondola.isRemoved() && gondola.cargo().getItem(0).getCount() == 3,
                "let off, the gondola and its cargo left");
        gondola.discard();
        helper.succeed();
    }

    /**
     * A Vex (no egg in survival: it joins the Data Bank's book by a kill) hurt by one player and killed by another: both
     * are credited, not only the one who struck last (the user, 2026-11-06, D12-9).
     */
    static void bossCredit(GameTestHelper helper) {
        var level = helper.getLevel();
        ServerPlayer first = TecGameTests.serverPlayer(helper);
        ServerPlayer last = TecGameTests.serverPlayer(helper);
        check(helper, !first.getUUID().equals(last.getUUID()), "two players");
        var vex = helper.spawn(net.minecraft.world.entity.EntityTypes.VEX, new BlockPos(3, 2, 3));
        long from = level.getGameTime();
        vex.hurtServer(level, level.damageSources().playerAttack(first), 1.0F);
        vex.hurtServer(level, level.damageSources().playerAttack(last), 1000.0F);
        check(helper, !vex.isAlive(), "the Vex is killed");
        var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(net.minecraft.world.entity.EntityTypes.VEX);
        check(helper, dev.nooktech.databank.DataBankKills.since(level.getServer(), first.getUUID(), from).containsKey(id)
                && dev.nooktech.databank.DataBankKills.since(level.getServer(), last.getUUID(), from).containsKey(id),
                "both who fought it have it in their book");
        helper.succeed();
    }

    /**
     * A catwalk's rail opens before anything climbed - weeping vines here, as a rope let down - and before a Ropeway
     * Station Pier's open front, where it is climbed from inside; not before a pier's closed side (the user, 2026-11-06, D03-8).
     */
    static void catwalkClimbables(GameTestHelper helper) {
        BlockPos vines = new BlockPos(1, 2, 1);
        TecGameTests.place(helper, vines.west(), TecBlocks.CATWALK.get().defaultBlockState());
        helper.setBlock(vines.above(), Blocks.STONE);
        helper.setBlock(vines, Blocks.WEEPING_VINES);
        BlockPos open = new BlockPos(3, 1, 3);
        TecGameTests.place(helper, open.west(), TecBlocks.CATWALK.get().defaultBlockState());
        helper.setBlock(open, TecBlocks.ROPEWAY_PIER.get().defaultBlockState().setValue(dev.nooktech.ropeway.RopewayPierBlock.FACING, Direction.WEST));
        BlockPos closed = new BlockPos(3, 1, 5);
        TecGameTests.place(helper, closed.west(), TecBlocks.CATWALK.get().defaultBlockState());
        helper.setBlock(closed, TecBlocks.ROPEWAY_PIER.get().defaultBlockState().setValue(dev.nooktech.ropeway.RopewayPierBlock.FACING, Direction.NORTH));
        helper.succeedWhen(() -> {
            check(helper, !helper.getBlockState(vines.west()).getValue(dev.nooktech.deco.CatwalkBlock.EAST), "open before the vines");
            check(helper, !helper.getBlockState(open.west()).getValue(dev.nooktech.deco.CatwalkBlock.EAST), "open before a pier's front");
            check(helper, helper.getBlockState(closed.west()).getValue(dev.nooktech.deco.CatwalkBlock.EAST), "railed before a pier's side");
        });
    }

    /**
     * The Storage Terminal writes a count as Nookworks' Storage Barrel does (its StorageMenu#shortCount) wherever both can
     * - 999, 6.4K, 12K, 1.2M, 34M, 1.0B - and goes on past the barrel's int: 12B, 1.0T (the user, 2026-11-06, D02-6).
     */
    static void storageCounts(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int n : new int[] {5, 999, 1_000, 6_499, 12_345, 999_999, 1_234_567, 34_999_999, 1_000_000_000, 2_147_483_647}) {
            String ours = dev.nooktech.client.storage.StorageList.shortCount(n);
            String theirs = dev.nookworks.storage.StorageMenu.shortCount(n);
            if (!ours.equals(theirs)) {
                wrong.add(n + ": " + ours + " / " + theirs);
            }
        }
        check(helper, wrong.isEmpty(), "as the barrel writes them: " + wrong);
        check(helper, dev.nooktech.client.storage.StorageList.shortCount(12_000_000_000L).equals("12B")
                && dev.nooktech.client.storage.StorageList.shortCount(1_000_000_000_000L).equals("1.0T"), "and past it");
        helper.succeed();
    }

    /** The works blocks standing in the test, those {@code back} from their door only (3: behind its back wall) or all. */
    private static List<BlockPos> works(GameTestHelper helper, Integer back) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(6, 9, 6))) {
            BlockState state = helper.getBlockState(pos);
            if (state.is(TecBlocks.FURNACE_WORKS.get()) && (back == null || state.getValue(FurnaceWorksBlock.BACK) == back.intValue())) {
                found.add(pos.immutable());
            }
        }
        return found;
    }

    /** Whether a block of stone set at {@code pos} by {@code player} would take its place. */
    private static boolean replaceable(GameTestHelper helper, Player player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        BlockPlaceContext context = new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, new ItemStack(Items.STONE),
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        return helper.getBlockState(pos).canBeReplaced(context);
    }

    private static BlockPlacerBlockEntity placer(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        helper.setBlock(pos, TecBlocks.BLOCK_PLACER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, Direction.EAST));
        BlockPlacerBlockEntity placer = helper.getBlockEntity(pos, BlockPlacerBlockEntity.class);
        placer.energy().set((int) placer.energy().getCapacityAsLong());
        placer.setRedstoneMode(RedstoneMode.ALWAYS);
        placer.setItem(0, stack);
        return placer;
    }

    private static DriveWheelBlockEntity wheel(GameTestHelper helper, BlockPos pos) {
        return wheel(helper, pos, Direction.NORTH);
    }

    private static DriveWheelBlockEntity wheel(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModOil.DRIVE_WHEEL.get().defaultBlockState().setValue(DriveWheelBlock.FACING, facing));
        return helper.getBlockEntity(pos, DriveWheelBlockEntity.class);
    }

    private Round4Tests() {}
}

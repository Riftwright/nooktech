package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.automation.BlockBreakerBlockEntity;
import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.automation.FrontMachineBlock;
import dev.nooktech.client.ElectricSifterRenderer;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.power.PowerMeterBlock;
import dev.nooktech.power.PowerMeterBlockEntity;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Block Breaker, the Block Placer and the Power Meter: breaking as a netherite pickaxe would into the container below
 * (or above, pointing down), a container's contents taken in, bedrock and a Storage Barrel too full to break left, once
 * a pulse; placing as its owner would
 * (a log along its line, a furnace facing back, a torch and signs on its face over a drop), a taken space left, a
 * sapling that cannot stand kept; power passed
 * through the meter with none made or lost, measured and read by a comparator, and never fed back into its own in side.
 */
final class AutomationTests {
    static void register() {
        test("a_block_breaker_breaks_stone_into_the_chest_below", 60, AutomationTests::breaksStone);
        test("a_block_breaker_leaves_bedrock_and_works_once_a_pulse", 120, AutomationTests::pulse);
        test("a_block_breaker_pointing_down_takes_a_chest_and_its_contents_up", 140, AutomationTests::breaksChest);
        test("a_block_breaker_leaves_a_storage_barrel_too_full_to_break", 400, AutomationTests::fullBarrel);
        test("a_block_placer_sets_blocks_as_its_owner_would", 60, AutomationTests::places);
        test("a_block_placer_is_heard_as_the_block_it_sets_with_no_sound_of_its_own", 60, AutomationTests::heardAsItsBlock);
        test("a_block_placer_leaves_a_taken_space_and_keeps_what_cannot_stand", 40, AutomationTests::cannotPlace);
        test("a_block_placer_puts_torches_and_signs_up_on_its_face", 40, AutomationTests::wallForms);
        test("a_block_breakers_cutter_and_a_block_placers_ram_are_parts_of_their_own", AutomationTests::movingParts);
        test("a_sifters_tray_and_a_placers_ram_are_lit_from_outside_their_block", 40, AutomationTests::outsideLight);
        test("a_power_meter_passes_power_on_and_measures_it", 80, AutomationTests::meter);
        test("a_power_meter_never_feeds_its_own_in_side", 30, AutomationTests::meterLoop);
        test("a_power_meter_reading_ten_thousand_earns_high_voltage", 120, AutomationTests::highVoltage);
    }

    private static BlockBreakerBlockEntity breaker(GameTestHelper helper, BlockPos pos, Direction facing, RedstoneMode mode) {
        helper.setBlock(pos, TecBlocks.BLOCK_BREAKER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, facing));
        BlockBreakerBlockEntity breaker = helper.getBlockEntity(pos, BlockBreakerBlockEntity.class);
        breaker.energy().set((int) breaker.energy().getCapacityAsLong());
        breaker.setRedstoneMode(mode);
        breaker.setOwner(java.util.UUID.randomUUID()); // a player's, as one set down by hand is: with none it breaks nothing
        return breaker;
    }

    /**
     * A Block Placer has no work sound: what the players near it hear is the block it sets, as one set by hand is heard
     * (the user, 2026-12-26). Nor has the Storage Terminal one; and the events that stood for those two and for the
     * Solar Trough's engine are no sound events of ours any more.
     */
    static void heardAsItsBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        BlockPlacerBlockEntity placer = placer(helper, pos, Direction.EAST, new ItemStack(Items.COBBLESTONE));
        placer.setOwner(TecGameTests.serverPlayer(helper).getUUID());
        java.util.List<net.minecraft.sounds.SoundEvent> heard = TecGameTests.heard(helper);
        for (var block : java.util.List.of(TecBlocks.BLOCK_PLACER.get(), TecBlocks.STORAGE_TERMINAL.get())) {
            check(helper, block instanceof dev.nooktech.machine.TecMachineBlock machine
                    && machine.workSound(block.defaultBlockState().setValue(dev.nookworks.machine.MachineBlockEntity.RUNNING, true)) == null,
                    block + " has no work sound");
        }
        for (String gone : java.util.List.of("block.block_placer.run", "block.storage_terminal.run", "block.solar_trough.run")) {
            check(helper, !net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(dev.nooktech.NookTech.id(gone)),
                    gone + " is no sound event of ours");
        }
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(pos.east()).is(Blocks.COBBLESTONE), "cobblestone set in front");
            check(helper, heard.contains(dev.nookworks.block.BlockSounds.event(Blocks.COBBLESTONE.defaultBlockState().getSounds(helper.getLevel()).placeSound())),
                    "the cobblestone's own place sound is played to the players near, heard: " + heard);
        });
    }

    private static BlockPlacerBlockEntity placer(GameTestHelper helper, BlockPos pos, Direction facing, ItemStack stack) {
        helper.setBlock(pos, TecBlocks.BLOCK_PLACER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, facing));
        BlockPlacerBlockEntity placer = helper.getBlockEntity(pos, BlockPlacerBlockEntity.class);
        placer.energy().set((int) placer.energy().getCapacityAsLong());
        placer.setRedstoneMode(RedstoneMode.ALWAYS);
        placer.setItem(0, stack);
        return placer;
    }

    /**
     * Stone in front of a breaker over a chest: broken in a netherite pickaxe's time (five ticks), into cobblestone in the
     * chest below, at the Quarry's price for its hardness. The stone broken counts to its owner, as stone (not as what it
     * gave).
     */
    static void breaksStone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos.east(), Blocks.STONE);
        BlockBreakerBlockEntity breaker = breaker(helper, pos, Direction.EAST, RedstoneMode.ALWAYS);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        breaker.setOwner(owner.getUUID());
        int energy = breaker.energyStored();
        int cost = QuarryBlockEntity.costOf(1.5F);
        check(helper, BlockBreakerBlockEntity.ticksFor(helper.getLevel(), helper.absolutePos(pos.east()), Blocks.STONE.defaultBlockState()) == 5,
                "stone takes a netherite pickaxe five ticks");
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(pos.east()).isAir(), "the stone is broken");
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.COBBLESTONE) == 1, "its cobblestone in the chest below");
            check(helper, breaker.energyStored() == energy - cost, "the Quarry's price paid: " + (energy - breaker.energyStored()) + " of " + cost);
            check(helper, owner.getStats().getValue(TecStats.BROKEN_BY_MACHINE.get(), Blocks.STONE) == 1
                    && owner.getStats().getValue(TecStats.BROKEN_BY_MACHINE.get(), Blocks.COBBLESTONE) == 0,
                    "one stone broken counted, by the block: " + owner.getStats().getValue(TecStats.BROKEN_BY_MACHINE.get(), Blocks.STONE));
        });
    }

    /**
     * Bedrock it leaves, saying so; set to run with a signal it waits, breaks one block when a signal comes on and no
     * second while the signal stays on, then one more when the signal comes on again.
     */
    static void pulse(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        BlockPos front = pos.east();
        BlockPos lever = pos.west();
        helper.setBlock(front, Blocks.BEDROCK);
        BlockBreakerBlockEntity breaker = breaker(helper, pos, Direction.EAST, RedstoneMode.WITH_SIGNAL);
        helper.runAfterDelay(10, () -> {
            check(helper, helper.getBlockState(front).is(Blocks.BEDROCK) && breaker.machineStatus() == TecStatus.CANNOT_BREAK,
                    "bedrock left, and said so: " + breaker.machineStatus());
            helper.setBlock(front, Blocks.DIRT);
        });
        helper.runAfterDelay(25, () -> {
            check(helper, helper.getBlockState(front).is(Blocks.DIRT) && breaker.machineStatus() == TecStatus.WAITING_PULSE,
                    "no signal, no break: " + breaker.machineStatus());
            helper.setBlock(lever, Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(40, () -> {
            check(helper, helper.getBlockState(front).isAir(), "a pulse breaks one");
            helper.setBlock(front, Blocks.DIRT);
        });
        helper.runAfterDelay(60, () -> {
            check(helper, helper.getBlockState(front).is(Blocks.DIRT), "a signal held on breaks no second");
            helper.setBlock(lever, Blocks.AIR);
        });
        helper.runAfterDelay(65, () -> helper.setBlock(lever, Blocks.REDSTONE_BLOCK));
        helper.runAfterDelay(85, () -> {
            check(helper, helper.getBlockState(front).isAir(), "the next pulse breaks the next");
            helper.succeed();
        });
    }

    /**
     * Pointing down at a chest of apples, with a chest on top of it: the chest and its apples go up into the one on top -
     * slowly, as a pickaxe is slow on wood (75 ticks).
     */
    static void breaksChest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 3, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.getBlockEntity(pos.below(), ChestBlockEntity.class).setItem(0, new ItemStack(Items.APPLE, 5));
        helper.setBlock(pos.above(), Blocks.CHEST);
        breaker(helper, pos, Direction.DOWN, RedstoneMode.ALWAYS);
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(pos.below()).isAir(), "the chest below is broken");
            ChestBlockEntity top = helper.getBlockEntity(pos.above(), ChestBlockEntity.class);
            check(helper, countIn(top, Items.CHEST) == 1 && countIn(top, Items.APPLE) == 5, "the chest and its apples went up");
        });
    }

    /**
     * An owned breaker facing a Netherite Storage Barrel of 300 stacks, more than Nookworks lets a hand break: left standing
     * with all it holds, said so, however long breaking it would take. Nookworks 1.3's DrawRights asks as taking from it,
     * which such a barrel lets by, so the breaker asks itself.
     */
    static void fullBarrel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        BlockPos front = pos.east();
        helper.setBlock(front, ModBlocks.NETHERITE_STORAGE.get());
        dev.nookworks.storage.StorageBlockEntity barrel = helper.getBlockEntity(front, dev.nookworks.storage.StorageBlockEntity.class);
        try (Transaction transaction = Transaction.openRoot()) {
            barrel.inventory().insert(net.neoforged.neoforge.transfer.item.ItemResource.of(Items.COBBLESTONE), 64 * 300, transaction);
            transaction.commit();
        }
        check(helper, barrel.tooFullToBreak(), "the barrel is too full to break by hand: " + barrel.stacksToSpill() + " stacks");
        BlockBreakerBlockEntity breaker = breaker(helper, pos, Direction.EAST, RedstoneMode.ALWAYS);
        breaker.setOwner(java.util.UUID.randomUUID());
        int ticks = BlockBreakerBlockEntity.ticksFor(helper.getLevel(), helper.absolutePos(front), helper.getBlockState(front));
        check(helper, ticks + 20 < 400, "breaking it would take " + ticks + " ticks, inside the test's time");
        helper.runAfterDelay(ticks + 20, () -> {
            check(helper, helper.getBlockState(front).is(ModBlocks.NETHERITE_STORAGE.get()), "the barrel stands");
            check(helper, helper.getBlockEntity(front, dev.nookworks.storage.StorageBlockEntity.class).stacksToSpill() >= 300,
                    "with all it holds");
            check(helper, breaker.machineStatus() == TecStatus.TOO_FULL_TO_BREAK,
                    "and the breaker says it is too full, not that nothing breaks it: " + breaker.machineStatus());
            helper.succeed();
        });
    }

    /**
     * Facing east with cobblestone: set in front, 20 FE paid; facing up with a log: the log stands along its line; facing
     * east with a furnace: the furnace faces back at it, as from its owner's hand. What they set counts to their owner,
     * by the block.
     */
    static void places(GameTestHelper helper) {
        BlockPos stonePos = new BlockPos(1, 2, 1);
        BlockPlacerBlockEntity stone = placer(helper, stonePos, Direction.EAST, new ItemStack(Items.COBBLESTONE, 2));
        int energy = stone.energyStored();
        check(helper, stone.guiExtra() == 0, "its screen is told it sets from slot 0 next");
        check(helper, helper.getBlockState(stonePos).triggerEvent(helper.getLevel(), helper.absolutePos(stonePos), BlockPlacerBlockEntity.RAM_EVENT, 0),
                "its ram's block event is taken, so it goes out to the players near");
        BlockPos logPos = new BlockPos(1, 2, 4);
        BlockPlacerBlockEntity logs = placer(helper, logPos, Direction.UP, new ItemStack(Items.OAK_LOG));
        BlockPos furnacePos = new BlockPos(4, 2, 4);
        BlockPlacerBlockEntity furnaces = placer(helper, furnacePos, Direction.EAST, new ItemStack(Items.FURNACE));
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        for (BlockPlacerBlockEntity each : java.util.List.of(stone, logs, furnaces)) {
            each.setOwner(owner.getUUID());
        }
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(stonePos.east()).is(Blocks.COBBLESTONE), "cobblestone set in front");
            check(helper, stone.getItem(0).getCount() == 1 && stone.energyStored() == energy - BlockPlacerBlockEntity.cost(),
                    "one used, its power paid");
            check(helper, furnaces.guiExtra() == -1, "its only furnace set, its screen is told no slot is next");
            BlockState log = helper.getBlockState(logPos.above());
            check(helper, log.is(Blocks.OAK_LOG) && log.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y, "the log along its line: " + log);
            BlockState furnace = helper.getBlockState(furnacePos.east());
            check(helper, furnace.is(Blocks.FURNACE) && furnace.getValue(FurnaceBlock.FACING) == Direction.WEST,
                    "the furnace facing back at it: " + furnace);
            var stats = owner.getStats();
            check(helper, stats.getValue(TecStats.PLACED_BY_MACHINE.get(), Blocks.COBBLESTONE) == 1
                    && stats.getValue(TecStats.PLACED_BY_MACHINE.get(), Blocks.OAK_LOG) == 1
                    && stats.getValue(TecStats.PLACED_BY_MACHINE.get(), Blocks.FURNACE) == 1, "each block set counted, by the block: "
                    + stats.getValue(TecStats.PLACED_BY_MACHINE.get(), Blocks.COBBLESTONE) + ", "
                    + stats.getValue(TecStats.PLACED_BY_MACHINE.get(), Blocks.OAK_LOG) + ", "
                    + stats.getValue(TecStats.PLACED_BY_MACHINE.get(), Blocks.FURNACE));
        });
    }

    /**
     * Facing east over a drop (no floor under the space in front, where a torch or a sign could not stand): a torch, a
     * sign and a hanging sign each go up on the placer's own face, as from its owner's hand on a block's side.
     */
    static void wallForms(GameTestHelper helper) {
        BlockPos torchPos = new BlockPos(1, 2, 1);
        BlockPos signPos = new BlockPos(1, 2, 4);
        BlockPos hangingPos = new BlockPos(4, 2, 1);
        placer(helper, torchPos, Direction.EAST, new ItemStack(Items.TORCH));
        placer(helper, signPos, Direction.EAST, new ItemStack(Items.OAK_SIGN));
        placer(helper, hangingPos, Direction.EAST, new ItemStack(Items.OAK_HANGING_SIGN));
        check(helper, helper.getBlockState(torchPos.east().below()).isAir() && helper.getBlockState(signPos.east().below()).isAir(),
                "nothing under the spaces in front to stand on");
        helper.succeedWhen(() -> {
            BlockState torch = helper.getBlockState(torchPos.east());
            check(helper, torch.is(Blocks.WALL_TORCH) && torch.getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                    "a wall torch on its face: " + torch);
            BlockState sign = helper.getBlockState(signPos.east());
            check(helper, sign.is(Blocks.OAK_WALL_SIGN) && sign.getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                    "a wall sign on its face: " + sign);
            BlockState hanging = helper.getBlockState(hangingPos.east());
            check(helper, hanging.is(Blocks.OAK_WALL_HANGING_SIGN), "a hanging sign hung from its face: " + hanging);
        });
    }

    /**
     * Stone in front: left, and said so; a sapling before a cell over stone: kept, and said so - and tried again only a
     * beat ({@link BlockPlacerBlockEntity#INTERVAL}) later, not every tick.
     */
    static void cannotPlace(GameTestHelper helper) {
        BlockPos taken = new BlockPos(1, 1, 1);
        helper.setBlock(taken.east(), Blocks.STONE);
        BlockPlacerBlockEntity blocked = placer(helper, taken, Direction.EAST, new ItemStack(Items.COBBLESTONE));
        BlockPos sapling = new BlockPos(1, 1, 4);
        BlockPlacerBlockEntity planter = placer(helper, sapling, Direction.EAST, new ItemStack(Items.OAK_SAPLING));
        helper.runAfterDelay(10, () -> {
            check(helper, helper.getBlockState(taken.east()).is(Blocks.STONE) && blocked.getItem(0).getCount() == 1
                    && blocked.machineStatus() == TecStatus.FRONT_TAKEN, "a taken space left: " + blocked.machineStatus());
            check(helper, helper.getBlockState(sapling.east()).isAir() && planter.getItem(0).is(Items.OAK_SAPLING)
                    && planter.machineStatus() == TecStatus.CANNOT_PLACE, "no sapling on stone: " + planter.machineStatus());
        });
        int[] before = new int[1];
        helper.runAfterDelay(10, () -> before[0] = planter.attempts());
        helper.runAfterDelay(30, () -> {
            int tried = planter.attempts() - before[0];
            check(helper, tried > 0 && tried <= 20 / BlockPlacerBlockEntity.INTERVAL + 1, "over 20 ticks the sapling is tried once a beat, not every tick: " + tried);
            check(helper, planter.machineStatus() == TecStatus.CANNOT_PLACE, "and says so between the tries: " + planter.machineStatus());
            helper.succeed();
        });
    }

    private static PowerMeterBlockEntity meter(GameTestHelper helper, BlockPos pos, Direction out) {
        helper.setBlock(pos, TecBlocks.POWER_METER.get().defaultBlockState().setValue(PowerMeterBlock.FACING, out));
        PowerMeterBlockEntity meter = helper.getBlockEntity(pos, PowerMeterBlockEntity.class);
        meter.setRedstoneMode(RedstoneMode.ALWAYS);
        return meter;
    }

    /**
     * 200 FE a tick put into its in side (west) passes out of its out side (east) along a cable into a breaker: none made
     * or lost on the way, its readings 200, a comparator's 3 on the 1,000 FE/t scale; its other sides take nothing. Its out
     * side shows a handler that takes and gives nothing, so the cable there is drawn joined to it (it was drawn short of
     * it, unjoined: the user's find, 2026-12-07); a cable laid against its in side joins too, one against a side does not.
     */
    static void meter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PowerMeterBlockEntity meter = meter(helper, pos, Direction.EAST);
        place(helper, pos.east(), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        BlockBreakerBlockEntity sink = breaker(helper, pos.east(2), Direction.UP, RedstoneMode.NEVER);
        sink.energy().set(0);
        BlockPos at = helper.absolutePos(pos);
        EnergyHandler in = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, at, Direction.WEST);
        check(helper, in != null, "it takes power at its in side");
        for (Direction side : new Direction[] {Direction.UP, Direction.NORTH}) {
            check(helper, helper.getLevel().getCapability(Capabilities.Energy.BLOCK, at, side) == null, "nothing in at its " + side + " side");
        }
        EnergyHandler outSide = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, at, Direction.EAST);
        check(helper, outSide != null, "a handler at its out side, to be joined to");
        try (Transaction tx = Transaction.openRoot()) {
            check(helper, outSide.insert(500, tx) == 0 && outSide.extract(500, tx) == 0, "which takes nothing and gives nothing");
        }
        check(helper, helper.getBlockState(pos.east()).getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(Direction.WEST)),
                "the cable at its out side drawn joined to it");
        place(helper, pos.west(), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        place(helper, pos.north(), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        check(helper, helper.getBlockState(pos.west()).getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(Direction.EAST)),
                "a cable at its in side joined");
        check(helper, !helper.getBlockState(pos.north()).getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(Direction.SOUTH)),
                "a cable at a side of it not joined");
        int[] put = {0};
        for (int tick = 1; tick <= 50; tick++) {
            helper.runAfterDelay(tick, () -> {
                try (Transaction tx = Transaction.openRoot()) {
                    put[0] += in.insert(200, tx);
                    tx.commit();
                }
            });
        }
        helper.runAfterDelay(55, () -> {
            check(helper, put[0] == 50 * 200, "it took all that was put in: " + put[0]);
            check(helper, sink.energyStored() + meter.energyStored() == put[0],
                    "none made or lost: " + sink.energyStored() + " + " + meter.energyStored() + " of " + put[0]);
        });
        helper.runAfterDelay(45, () -> {
            check(helper, meter.now() == 200 && meter.lastSecond() == 200, "it reads 200 FE/t: " + meter.now() + ", " + meter.lastSecond());
            check(helper, meter.machineStatus() == TecStatus.PASSING, "passing: " + meter.machineStatus());
            BlockState state = helper.getBlockState(pos);
            check(helper, state.getAnalogOutputSignal(helper.getLevel(), at, Direction.WEST) == 3, "a comparator reads 3 of 15 on 1,000 FE/t");
            check(helper, PowerMeterBlockEntity.signalFor(1, 1_000) == 1 && PowerMeterBlockEntity.signalFor(2_000, 1_000) == 15
                    && PowerMeterBlockEntity.signalFor(0, 1_000) == 0, "1 for any flow, 15 at the scale or over, 0 for none");
        });
        helper.runAfterDelay(60, helper::succeed);
    }

    /**
     * 9,000 FE a tick through a meter into a second one, emptied each tick: its second's reading is short of High Voltage,
     * and the player beside it has not earned it; 12,000 a tick, and its reading over 10,000 earns it them.
     */
    static void highVoltage(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PowerMeterBlockEntity meter = meter(helper, pos, Direction.EAST);
        PowerMeterBlockEntity next = meter(helper, pos.east(), Direction.EAST);
        ServerPlayer near = ProgressTests.near(helper, pos);
        EnergyHandler in = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), Direction.WEST);
        check(helper, in != null, "it takes power at its in side");
        int[] rate = {9_000};
        helper.onEachTick(() -> {
            try (Transaction tx = Transaction.openRoot()) {
                in.insert(rate[0], tx);
                tx.commit();
            }
            next.energy().set(0);
        });
        helper.startSequence()
                .thenExecuteAfter(45, () -> {
                    check(helper, meter.lastSecond() == 9_000, "it reads 9,000 FE/t: " + meter.lastSecond());
                    check(helper, !TecGameTests.earned(helper, near, TecTriggers.HIGH_VOLTAGE), "short of 10,000, High Voltage not earned");
                    rate[0] = 12_000;
                })
                .thenWaitUntil(() -> check(helper, meter.lastSecond() >= PowerMeterBlockEntity.HIGH_VOLTAGE
                        && TecGameTests.earned(helper, near, TecTriggers.HIGH_VOLTAGE), "over 10,000 FE/t it earns High Voltage: " + meter.lastSecond()))
                .thenSucceed();
    }

    /**
     * Its out side's cable runs round back to its in side, and nothing else is on it: what it holds stays in it (it is no
     * receiver of its own), and it says nothing takes it.
     */
    static void meterLoop(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PowerMeterBlockEntity meter = meter(helper, pos, Direction.EAST);
        for (BlockPos cable : new BlockPos[] {pos.east(), pos.east().south(), pos.south(), pos.west().south(), pos.west()}) {
            place(helper, cable, ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        }
        meter.energy().set(1_000);
        helper.runAfterDelay(20, () -> {
            check(helper, meter.energyStored() == 1_000 && meter.lastSecond() == 0, "nothing went round into itself: " + meter.energyStored());
            check(helper, meter.machineStatus() == TecStatus.NO_RECEIVER, "nothing takes it: " + meter.machineStatus());
            helper.succeed();
        });
    }

    /**
     * The Block Breaker's cutter turns while it breaks (client/BlockBreakerRenderer) and the Block Placer's ram strokes
     * for each block it sets (client/BlockPlacerRenderer): each is a model of its own, drawn by its renderer whichever way
     * the machine points, so none of the block's models - facing round, up or down - draws a second one standing still,
     * while each keeps what stays put (the cutter's collar, the ram's bezel). The cutter is round its axis, the front's
     * middle (x and y 8), every corner of it within its collar's half-width, so it turns within the collar; the ram's
     * plate clears its bezel, so it strokes out through it. The plate's face is a texture of its own, and the front's
     * recess behind it is dark where the plate stands: painted on the front as well, a still plate showed in the recess
     * while the ram was out. Their items show them in place.
     */
    static void movingParts(GameTestHelper helper) {
        String models = "/assets/" + dev.nooktech.NookTech.MODID + "/models/block/";
        String[][] machines = {{"block_breaker", "block_breaker_cutter", "cutter boss", "collar"}, {"block_placer", "block_placer_ram", "ram plate", "bezel"}};
        for (String[] machine : machines) {
            for (String suffix : new String[] {"", "_vertical", "_vertical_down"}) {
                java.util.List<String> names = elementNames(DataTests.read(models + machine[0] + suffix + ".json"));
                check(helper, !names.contains(machine[2]) && !names.contains("tooth") && names.contains(machine[3]),
                        machine[0] + suffix + " keeps its " + machine[3] + " and draws no " + machine[2] + ": " + names);
            }
            com.google.gson.JsonObject part = DataTests.read(models + machine[1] + ".json");
            check(helper, part != null && elementNames(part).contains(machine[2]), machine[1] + " draws the " + machine[2]);
            String parent = DataTests.read("/assets/" + dev.nooktech.NookTech.MODID + "/models/item/" + machine[0] + ".json").get("parent").getAsString();
            java.util.List<String> item = elementNames(DataTests.read(models + machine[0] + "_item.json"));
            check(helper, parent.equals(dev.nooktech.NookTech.MODID + ":block/" + machine[0] + "_item") && item.contains(machine[2]) && item.contains(machine[3]),
                    "the " + machine[0] + "'s item shows its " + machine[2] + " in its " + machine[3] + ": " + parent + " " + item);
        }
        float[] collar = null;
        for (com.google.gson.JsonElement e : DataTests.read(models + "block_breaker.json").getAsJsonArray("elements")) {
            if (e.getAsJsonObject().has("name") && e.getAsJsonObject().get("name").getAsString().equals("collar")) {
                collar = xy(e.getAsJsonObject());
            }
        }
        check(helper, collar != null && collar[0] + collar[2] == 16 && collar[1] + collar[3] == 16, "the collar is round the front's middle");
        float reach = 0;
        float[] bounds = {16, 16, 0, 0};
        for (com.google.gson.JsonElement e : DataTests.read(models + "block_breaker_cutter.json").getAsJsonArray("elements")) {
            float[] box = xy(e.getAsJsonObject());
            for (float x : new float[] {box[0], box[2]}) {
                for (float y : new float[] {box[1], box[3]}) {
                    reach = Math.max(reach, (float) Math.hypot(x - 8, y - 8));
                }
            }
            bounds = new float[] {Math.min(bounds[0], box[0]), Math.min(bounds[1], box[1]), Math.max(bounds[2], box[2]), Math.max(bounds[3], box[3])};
        }
        check(helper, bounds[0] + bounds[2] == 16 && bounds[1] + bounds[3] == 16, "the cutter is round the front's middle, its axis");
        check(helper, reach <= (collar[2] - collar[0]) / 2, "turned any way, the cutter stays within its collar: " + reach);
        com.google.gson.JsonObject ramModel = DataTests.read(models + "block_placer_ram.json");
        float[] ram = xy(ramModel.getAsJsonArray("elements").get(0).getAsJsonObject());
        for (com.google.gson.JsonElement e : DataTests.read(models + "block_placer.json").getAsJsonArray("elements")) {
            com.google.gson.JsonObject element = e.getAsJsonObject();
            if (element.has("name") && element.get("name").getAsString().equals("bezel")) {
                float[] bar = xy(element);
                check(helper, ram[2] <= bar[0] || ram[0] >= bar[2] || ram[3] <= bar[1] || ram[1] >= bar[3], "the ram's plate clears its bezel");
            }
        }
        String plate = ramModel.getAsJsonObject("textures").get("ram").getAsString();
        String front = DataTests.read(models + "block_placer.json").getAsJsonObject("textures").get("south").getAsString();
        check(helper, !plate.equals(front), "the ram's plate has a face of its own, not the front's: " + plate);
        java.awt.image.BufferedImage face = texture(plate);
        java.awt.image.BufferedImage recess = texture(front);
        check(helper, face != null && recess != null, "the plate's face and the front are there: " + plate + ", " + front);
        // the plate's face as its model maps it, the same square of the front the plate stands before
        com.google.gson.JsonArray uv = ramModel.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces")
                .getAsJsonObject("south").getAsJsonArray("uv");
        int hollow = 0;
        int painted = 0;
        for (int y = uv.get(1).getAsInt(); y < uv.get(3).getAsInt(); y++) {
            for (int x = uv.get(0).getAsInt(); x < uv.get(2).getAsInt(); x++) {
                hollow += (face.getRGB(x, y) >>> 24) < 255 ? 1 : 0;
                painted += luma(recess.getRGB(x, y)) > 100 ? 1 : 0;
            }
        }
        check(helper, hollow == 0, "the plate's face is whole: " + hollow + " clear pixels in it");
        check(helper, painted == 0, "the front's recess is dark behind the ram, with no plate painted on it: " + painted + " pale pixels");
        helper.succeed();
    }

    /**
     * The Electric Sifter's tray and the Block Placer's ram, drawn by their renderers in blocks whose own cells may be dark
     * (the placer's always, a whole block; the sifter's under ground - since 2026-11-08 it hides only its foot, as its
     * lower cabinet closes no more, so light beside it comes in; lit by their cells, both drew near black), take the
     * light outside: the tray the lightest of the spaces over it and
     * beside it, a block set over it leaving the sides' (client/ElectricSifterRenderer#trayLight), the ram the space
     * before the placer's front (client/BlockPlacerRenderer, by ElectricSifterRenderer#faceLight). Each space is read as
     * the game lights a block's face against it - by its light, not by the glow of what stands there (a magma block,
     * itself drawn full bright, lit a tray beside it full bright) - and a space not loaded, whose light is not known, gives
     * none (an unloaded column reads as open sky).
     */
    static void outsideLight(GameTestHelper helper) {
        BlockPos sifter = new BlockPos(2, 1, 2);
        BlockPos placer = sifter.east(2);
        helper.setBlock(sifter, TecBlocks.ELECTRIC_SIFTER.get());
        helper.setBlock(sifter.above(), Blocks.STONE);
        helper.setBlock(sifter.west(), Blocks.MAGMA_BLOCK);
        helper.setBlock(sifter.east(), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 10));
        helper.setBlock(placer, TecBlocks.BLOCK_PLACER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, Direction.WEST));
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(sifter);
        helper.succeedWhen(() -> {
            // the light worked out as a server between ticks has it worked out: the GameTest server runs its next tick
            // without that pause, so a lone light change waited unworked - its light engine holding work, every space
            // here still 0 - unless a thousand others of the batch, or a chunk let go, set the engine going (one run in
            // six of the whole set, three in five alone; 2026-11-07)
            level.getChunkSource().getLightEngine().tryScheduleUpdate();
            BlockState sifterState = helper.getBlockState(sifter);
            check(helper, LightCoordsUtil.block(LightCoordsUtil.getLightCoords(level, helper.absolutePos(placer))) == 0, "the placer's own cell is dark");
            int tray = LightCoordsUtil.block(ElectricSifterRenderer.trayLight(level, sifterState, at));
            check(helper, tray >= 10 && tray < 15, "the tray takes the light beside it, under the stone over it, not the magma's glow: " + tray);
            int magma = ElectricSifterRenderer.faceLight(level, sifterState, at.west());
            check(helper, magma != LightCoordsUtil.FULL_BRIGHT && LightCoordsUtil.block(magma) <= 3, "a magma block lights no face full bright: " + magma);
            BlockPos front = helper.absolutePos(placer).relative(Direction.WEST);
            int ram = LightCoordsUtil.block(ElectricSifterRenderer.faceLight(level, helper.getBlockState(placer), front));
            check(helper, ram >= 10, "the ram takes the light before the placer's front: " + ram);
            BlockPos far = at.east(1_000_000);
            check(helper, !level.isLoaded(far) && ElectricSifterRenderer.faceLight(level, sifterState, far) == 0
                    && ElectricSifterRenderer.trayLight(level, sifterState, far) == 0, "nothing is read from a space not loaded");
        });
    }

    /** One of our textures by its reference (nooktech:block/...), or null. */
    private static java.awt.image.BufferedImage texture(String ref) {
        String path = "/assets/" + dev.nooktech.NookTech.MODID + "/textures/" + ref.substring(ref.indexOf(':') + 1) + ".png";
        try (java.io.InputStream in = AutomationTests.class.getResourceAsStream(path)) {
            return in == null ? null : javax.imageio.ImageIO.read(in);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /** A pixel's lightness, 0..255, as the eye weighs red, green and blue. */
    private static double luma(int argb) {
        return 0.3 * ((argb >> 16) & 0xFF) + 0.59 * ((argb >> 8) & 0xFF) + 0.11 * (argb & 0xFF);
    }

    /** The names of a model's elements, in order. */
    private static java.util.List<String> elementNames(com.google.gson.JsonObject model) {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (com.google.gson.JsonElement e : model.getAsJsonArray("elements")) {
            com.google.gson.JsonObject element = e.getAsJsonObject();
            names.add(element.has("name") ? element.get("name").getAsString() : "");
        }
        return names;
    }

    /** An element's box seen from before the front: from x, from y, to x, to y. */
    private static float[] xy(com.google.gson.JsonObject element) {
        return new float[] {element.getAsJsonArray("from").get(0).getAsFloat(), element.getAsJsonArray("from").get(1).getAsFloat(),
                element.getAsJsonArray("to").get(0).getAsFloat(), element.getAsJsonArray("to").get(1).getAsFloat()};
    }
}

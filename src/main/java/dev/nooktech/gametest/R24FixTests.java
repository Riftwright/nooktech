package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.signal.SignalDisplayBlock;
import dev.nooktech.storage.StockSensorBlock;
import dev.nooktech.storage.StockSensorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

/**
 * The fixes of the r24 review (Codex and Gemini, 2026-11-26) not tested where their feature's tests are: comparators told
 * when a block they read through another is taken away (CX-06 / GM-05), the Signal Display passing no signal on (CX-07),
 * and both it and the Stock Sensor reading anew when the Wrench turns them (GM-06, Gemini's suggestion 3).
 */
final class R24FixTests {
    private static final BlockPos READ = new BlockPos(1, 1, 1);
    private static final BlockPos THROUGH = new BlockPos(2, 1, 1);
    private static final BlockPos COMPARATOR = new BlockPos(3, 1, 1);

    private R24FixTests() {}

    static void register() {
        test("r24_comparator_told_when_a_data_bank_is_taken_away", 40, R24FixTests::bankTaken);
        test("r24_comparator_told_when_a_belt_is_taken_away", 60, R24FixTests::beltTaken);
        test("r24_comparator_told_when_a_stock_sensor_is_taken_away", 60, R24FixTests::sensorTaken);
        test("r24_signal_display_passes_no_signal_on", 20, R24FixTests::displayNoConductor);
        test("r24_signal_display_reads_anew_turned_by_the_wrench", 20, R24FixTests::displayTurned);
        test("r24_stock_sensor_reads_anew_turned_by_the_wrench", 40, R24FixTests::sensorTurned);
    }

    /**
     * A comparator reading what is at {@link #READ} through a stone block: lit once that has something to read ({@code
     * tell} tells it, if anything must), and unlit within a few ticks of it being taken away, nothing else changed by it.
     */
    private static void readThroughAndTake(GameTestHelper helper, Runnable tell) {
        for (int x = 1; x <= 3; x++) {
            helper.setBlock(new BlockPos(x, 0, 1), Blocks.STONE);
        }
        helper.setBlock(THROUGH, Blocks.STONE);
        helper.setBlock(COMPARATOR, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));
        tell.run();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(COMPARATOR).getValue(ComparatorBlock.POWERED), "the comparator reads it through the stone"))
                .thenExecute(() -> helper.setBlock(READ, Blocks.AIR))
                .thenIdle(6)
                .thenExecute(() -> check(helper, !helper.getBlockState(COMPARATOR).getValue(ComparatorBlock.POWERED), "taken away: the comparator told, unlit"))
                .thenSucceed();
    }

    static void bankTaken(GameTestHelper helper) {
        helper.setBlock(READ, TecBlocks.MOB_DATA_BANK.get());
        MobDataBankBlockEntity bank = helper.getBlockEntity(READ, MobDataBankBlockEntity.class);
        bank.setLastPoweredForTest(helper.getLevel().getGameTime());
        bank.registerForTest(EntityTypes.ZOMBIE);
        readThroughAndTake(helper, () -> helper.getLevel().updateNeighbourForOutputSignal(helper.absolutePos(READ), TecBlocks.MOB_DATA_BANK.get()));
    }

    static void beltTaken(GameTestHelper helper) {
        place(helper, READ, TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.NORTH));
        helper.spawnItem(Items.COBBLESTONE, new Vec3(1.5, 1 + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05, 1.5)).setItem(new ItemStack(Items.COBBLESTONE, 32));
        readThroughAndTake(helper, () -> {});
    }

    static void sensorTaken(GameTestHelper helper) {
        StockTests.chest(helper, new BlockPos(1, 1, 3), new ItemStack(Items.IRON_INGOT, 3));
        StockTests.cable(helper, new BlockPos(1, 1, 2));
        // its face north, its back against the cable south of it; read from the east through the stone
        StockSensorBlockEntity sensor = StockTests.sensorAt(helper, READ, Direction.NORTH);
        sensor.setFilter(new ItemStack(Items.IRON_INGOT));
        sensor.setCount(64);
        readThroughAndTake(helper, () -> {});
    }

    /**
     * A lever on its screen's face and a lamp at its back: the lever thrown, it shows nothing (its face is not read) and
     * the lamp stays dark - it is no redstone conductor; a lever on its top shows, and still lights no lamp at its back.
     */
    static void displayNoConductor(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, TecBlocks.SIGNAL_DISPLAY.get().defaultBlockState().setValue(SignalDisplayBlock.FACING, Direction.NORTH));
        BlockPos lamp = at.south();
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        BlockPos face = at.north();
        helper.setBlock(face, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.NORTH));
        helper.pullLever(face);
        helper.runAfterDelay(3, () -> {
            check(helper, helper.getBlockState(at).getValue(SignalDisplayBlock.POWER) == 0, "a lever on its face: not read");
            check(helper, !helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the lamp at its back stays dark");
            BlockPos top = at.above();
            helper.setBlock(top, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.NORTH));
            helper.pullLever(top);
            helper.runAfterDelay(3, () -> {
                check(helper, helper.getBlockState(at).getValue(SignalDisplayBlock.POWER) == 15, "a lever on its top: 15");
                check(helper, !helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "and the lamp still dark");
                helper.succeed();
            });
        });
    }

    /** A block of redstone before its screen reads 0; turned (the same block, as the Wrench sets it) to have it behind, 15 at once. */
    static void displayTurned(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, TecBlocks.SIGNAL_DISPLAY.get().defaultBlockState().setValue(SignalDisplayBlock.FACING, Direction.NORTH));
        helper.setBlock(at.north(), Blocks.REDSTONE_BLOCK);
        check(helper, helper.getBlockState(at).getValue(SignalDisplayBlock.POWER) == 0, "before its screen: 0");
        BlockState turned = helper.getBlockState(at).setValue(SignalDisplayBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(at), turned);
        check(helper, helper.getBlockState(at).getValue(SignalDisplayBlock.POWER) == 15, "turned, the block behind it: 15, "
                + helper.getBlockState(at).getValue(SignalDisplayBlock.POWER));
        helper.succeed();
    }

    /** On a cable with iron to count, then turned (as the Wrench sets it) its back to nothing: off its network within two ticks. */
    static void sensorTurned(GameTestHelper helper) {
        StockTests.chest(helper, new BlockPos(1, 1, 3), new ItemStack(Items.IRON_INGOT, 3));
        StockTests.cable(helper, new BlockPos(1, 1, 2));
        StockSensorBlockEntity sensor = StockTests.sensorAt(helper, READ, Direction.NORTH);
        sensor.setFilter(new ItemStack(Items.IRON_INGOT));
        sensor.setCount(64);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, sensor.state() == StockSensorBlockEntity.State.BELOW, "joined, below its count: " + sensor.state()))
                .thenExecute(() -> helper.getLevel().setBlockAndUpdate(helper.absolutePos(READ),
                        helper.getBlockState(READ).setValue(StockSensorBlock.FACING, Direction.SOUTH)))
                .thenIdle(2)
                .thenExecute(() -> check(helper, sensor.state() == StockSensorBlockEntity.State.NOT_JOINED && sensor.signal() == 0,
                        "turned off its cable: read anew at once, " + sensor.state()))
                .thenSucceed();
    }
}

package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.automation.BlockBreakerBlockEntity;
import dev.nooktech.automation.FrontMachineBlock;
import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/**
 * A machine stopped by redstone holds what it has made, as Nookworks' machines do since its next db2bc0ab (a locked
 * hopper's rule): nothing into the container below, nothing dropped; it says it is stopped, not that its output is full;
 * a hopper drawing from it still draws; running again, it hands out at once. Worked by pulses (the Block Breaker set to
 * work with a signal), it is waiting between them, not stopped, and hands out as ever.
 */
final class StoppedOutputTests {
    private StoppedOutputTests() {}

    static void register() {
        test("a_machine_stopped_by_redstone_holds_what_it_has_made", 60, StoppedOutputTests::holds);
        test("a_hopper_still_draws_from_a_machine_stopped_by_redstone", 60, StoppedOutputTests::hopperDraws);
        test("a_block_breaker_on_pulses_hands_out_between_them", 40, StoppedOutputTests::pulses);
    }

    private static ElectricSifterBlockEntity sifter(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.ELECTRIC_SIFTER.get());
        ElectricSifterBlockEntity sifter = helper.getBlockEntity(pos, ElectricSifterBlockEntity.class);
        sifter.energy().set((int) sifter.energy().getCapacityAsLong());
        sifter.setItem(ElectricSifterBlockEntity.FIRST_RESULT, new ItemStack(Items.FLINT, 5));
        return sifter;
    }

    /** A sifter with flint waiting, a chest below and a block of redstone beside it: nothing goes down till it is taken away. */
    static void holds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos.west(), Blocks.REDSTONE_BLOCK);
        ElectricSifterBlockEntity sifter = sifter(helper, pos);
        ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
        helper.runAfterDelay(20, () -> {
            check(helper, chest.isEmpty(), "stopped, it puts nothing into the chest below");
            check(helper, sifter.getItem(ElectricSifterBlockEntity.FIRST_RESULT).getCount() == 5, "the flint waits in it");
            check(helper, sifter.machineStatus() == TecStatus.REDSTONE, "it says it is stopped by redstone: " + sifter.machineStatus());
            helper.setBlock(pos.west(), Blocks.AIR);
            helper.runAfterDelay(AFTER_BEAT, () -> {
                check(helper, countIn(chest, Items.FLINT) == 5, "running again, the flint goes down: " + countIn(chest, Items.FLINT));
                check(helper, sifter.machineStatus() == TecStatus.IDLE, "and it is idle: " + sifter.machineStatus());
                helper.succeed();
            });
        });
    }

    /** A beat and a little: the buffer's retry, so a try made while it stood is not what is read. */
    private static final int AFTER_BEAT = OutputBuffer.BEAT + 4;

    /** A hopper under a stopped sifter draws the flint out of it, as a pipe would: only the machine's own handing out stops. */
    static void hopperDraws(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.HOPPER);
        helper.setBlock(pos.west(), Blocks.REDSTONE_BLOCK);
        ElectricSifterBlockEntity sifter = sifter(helper, pos);
        HopperBlockEntity hopper = helper.getBlockEntity(pos.below(), HopperBlockEntity.class);
        helper.succeedWhen(() -> {
            check(helper, countIn(hopper, Items.FLINT) > 0, "the hopper draws flint from the stopped sifter");
            check(helper, sifter.machineStatus() == TecStatus.REDSTONE || sifter.getItem(ElectricSifterBlockEntity.FIRST_RESULT).isEmpty(),
                    "stopped, while it holds some: " + sifter.machineStatus());
        });
    }

    /** A Block Breaker set to work with a signal, no signal, cobblestone waiting in it: it goes into the chest below all the same. */
    static void pulses(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.BLOCK_BREAKER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, Direction.EAST));
        BlockBreakerBlockEntity breaker = helper.getBlockEntity(pos, BlockBreakerBlockEntity.class);
        breaker.energy().set((int) breaker.energy().getCapacityAsLong());
        breaker.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        breaker.setItem(0, new ItemStack(Items.COBBLESTONE, 3));
        ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
        helper.succeedWhen(() -> check(helper, countIn(chest, Items.COBBLESTONE) == 3,
                "between pulses what it broke goes down: " + countIn(chest, Items.COBBLESTONE)));
    }
}

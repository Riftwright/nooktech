package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.registry.TecBlocks;
import dev.nooktech.signal.SignalDisplayBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

/**
 * The Signal Display (the user, 2026-11-25): it shows the strongest signal coming in on any side but its screen, follows
 * it as it changes, and a wire's signal fallen off along its length reads as that.
 */
final class SignalDisplayTests {
    private SignalDisplayTests() {}

    static void register() {
        test("signal_display_shows_the_signal_it_is_given", 20, SignalDisplayTests::shows);
        test("signal_display_reads_a_wire_as_its_strength_there", 20, SignalDisplayTests::wire);
    }

    private static int power(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(SignalDisplayBlock.POWER);
    }

    private static BlockPos display(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, TecBlocks.SIGNAL_DISPLAY.get().defaultBlockState().setValue(SignalDisplayBlock.FACING, Direction.NORTH));
        return at;
    }

    /** A block of redstone behind it reads 15, gone 0; in front of its screen it is not read. */
    static void shows(GameTestHelper helper) {
        BlockPos at = display(helper, new BlockPos(1, 2, 1));
        check(helper, power(helper, at) == 0, "nothing given: 0");
        helper.setBlock(at.south(), Blocks.REDSTONE_BLOCK);
        check(helper, power(helper, at) == 15, "a block of redstone behind it: 15, " + power(helper, at));
        helper.setBlock(at.south(), Blocks.AIR);
        check(helper, power(helper, at) == 0, "taken away: 0, " + power(helper, at));
        helper.setBlock(at.north(), Blocks.REDSTONE_BLOCK);
        check(helper, power(helper, at) == 0, "before its screen: not read, " + power(helper, at));
        helper.setBlock(at.above(), Blocks.REDSTONE_BLOCK);
        check(helper, power(helper, at) == 15, "on top: 15, " + power(helper, at));
        helper.succeed();
    }

    /** A block of redstone, two pieces of wire and the display: the wire beside it carries 14, and it shows 14. */
    static void wire(GameTestHelper helper) {
        for (int x = 0; x < 4; x++) {
            helper.setBlock(new BlockPos(x, 1, 1), Blocks.STONE);
        }
        helper.setBlock(new BlockPos(0, 2, 1), Blocks.REDSTONE_BLOCK);
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.REDSTONE_WIRE);
        helper.setBlock(new BlockPos(2, 2, 1), Blocks.REDSTONE_WIRE);
        BlockPos at = display(helper, new BlockPos(3, 2, 1));
        helper.runAfterDelay(2, () -> {
            check(helper, power(helper, at) == 14, "the wire beside it at 14: shows " + power(helper, at));
            helper.succeed();
        });
    }
}

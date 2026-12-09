package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.function.Supplier;

import dev.nooktech.registry.TecFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Bodies move through the add-on's fluids (Nookworks' KeptFluid.move, each its own drag): NeoForge 26.3 left anyone in a
 * modded fluid frozen, not even falling, unless the fluid moved them itself (Nookworks found it in its own four,
 * 2026-11-04).
 */
final class WadeTests {
    private WadeTests() {}

    static void register() {
        test("a_body_sinks_and_moves_in_coal_tar", 60, helper -> wades(helper, TecFluids.COAL_TAR_BLOCK::get));
        test("a_body_sinks_and_moves_in_creosote_oil", 60, helper -> wades(helper, TecFluids.CREOSOTE_OIL_BLOCK::get));
        test("a_body_sinks_and_moves_in_benzene", 60, helper -> wades(helper, TecFluids.BENZENE_BLOCK::get));
    }

    /** A pool three deep in a glass box; an armour stand let go near its top sinks, and pushed sideways it goes. */
    private static void wades(GameTestHelper helper, Supplier<? extends Block> fluid) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                for (int y = 1; y <= 4; y++) {
                    boolean wall = x == 0 || x == 4 || z == 0 || z == 4;
                    helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.GLASS.defaultBlockState()
                            : y <= 3 ? fluid.get().defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
        ArmorStand stand = helper.spawn(EntityTypes.ARMOR_STAND, new Vec3(1.5, 3.3, 2.5));
        double startY = stand.getY();
        helper.runAfterDelay(25, () -> {
            double sunk = startY - stand.getY();
            check(helper, sunk > 0.5, "an armour stand sinks in it (went down " + sunk + ")");
            double startX = stand.getX();
            stand.setDeltaMovement(0.3, 0.0, 0.0);
            helper.runAfterDelay(5, () -> {
                double moved = stand.getX() - startX;
                check(helper, moved > 0.2, "pushed sideways it moves (went " + moved + ")");
                helper.succeed();
            });
        });
    }
}

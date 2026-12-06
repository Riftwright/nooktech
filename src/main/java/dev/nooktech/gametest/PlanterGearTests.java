package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.UpgradeContainer;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.block.PlanterBlock;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.PlanterBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * Nookworks' Planter with a speed gear (the user, 2026-11-14: 「加速ギアを入れると植え付け範囲と速度が拡張される」;
 * dev.nooktech.upgrade.PlanterGears): it takes one in its Add-on tab; its field grows a column each side and two rows
 * ahead a step (5 by 7 to 11 by 13), told at once as the gear goes in or out; it plants x2 to x16 as often, at its gear's
 * power over its speed a plant.
 */
final class PlanterGearTests {
    private PlanterGearTests() {}

    static void register() {
        test("planter_geared_plants_a_wider_field_faster", 60, PlanterGearTests::geared);
    }

    static void geared(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 0);
        helper.setBlock(pos, ModBlocks.PLANTER.get().defaultBlockState().setValue(PlanterBlock.FACING, Direction.SOUTH));
        PlanterBlockEntity planter = helper.getBlockEntity(pos, PlanterBlockEntity.class);
        check(helper, Upgrades.kindOf(planter) == Upgrades.Kind.GEAR && Upgrades.kindOf(MachineLayout.PLANTER) == Upgrades.Kind.GEAR,
                "the Planter takes a speed gear, its screen a gear slot");
        UpgradeContainer fitting = new UpgradeContainer(planter);
        Item[] gears = {ModItems.GOLD_SORTER_GEAR.get(), ModItems.DIAMOND_SORTER_GEAR.get(), ModItems.NETHERITE_SORTER_GEAR.get(),
                ModItems.VELARIUM_SORTER_GEAR.get()};
        for (int step = 1; step <= 4; step++) {
            fitting.setItem(0, new ItemStack(gears[step - 1]));
            int across = 3 + 2 * step;
            int ahead = 5 + 2 * step;
            check(helper, planter.reach().equals(new PlanterBlockEntity.Reach(step, 2 * step)) && planter.spots().size() == across * ahead,
                    "geared, its field " + across + " by " + ahead + ", told at once: " + planter.reach() + ", " + planter.spots().size());
        }
        fitting.setItem(0, ItemStack.EMPTY);
        check(helper, planter.reach().equals(PlanterBlockEntity.Reach.NONE) && planter.spots().size() == 15, "the gear out, three by five again");
        fitting.setItem(0, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        int[] gold = new int[2];
        MachineContext.run(planter, () -> {
            gold[0] = MachineTuning.time(PlanterBlockEntity.INTERVAL);
            gold[1] = MachineTuning.energy(PlanterBlockEntity.FE_PER_PLANT);
        });
        check(helper, gold[0] == 5 && gold[1] == 24, "gold: twice as often, x1.2 the power a plant: " + gold[0] + " ticks, " + gold[1] + " FE");
        fitting.setItem(0, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        // planting in its tick: every tick, at twice the power a plant
        for (int x = 0; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.FARMLAND);
            }
        }
        planter.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 64));
        planter.energy().set(PlanterBlockEntity.CAPACITY);
        helper.runAfterDelay(20, () -> {
            int planted = 0;
            for (int x = 0; x <= 6; x++) {
                for (int z = 1; z <= 6; z++) {
                    planted += helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.WHEAT) ? 1 : 0;
                }
            }
            long spent = PlanterBlockEntity.CAPACITY - planter.energy().getAmountAsLong();
            check(helper, planted >= 15, "velarium: a plant every tick, not every ten: " + planted + " in 20 ticks");
            check(helper, spent == planted * 40L, "at twice the power a plant: " + spent + " FE for " + planted);
            helper.succeed();
        });
    }
}

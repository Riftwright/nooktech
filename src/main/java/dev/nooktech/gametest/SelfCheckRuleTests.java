package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.compat.jei.ProcessCategory;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nooktech.upgrade.GearPace;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.registry.TecAttachments;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

/**
 * The rules the self-check of 2026-11-28's fixes go by, checked as rules: a geared beat's share of each tick adds up to
 * exactly its pace (GearPace#beats, Nookworks' Planter); a geared job's length carried from job to job, its screen told
 * the length its tick chose; the Coke Oven's one rule for keeping its tar (CokeOvenBlockEntity#keepsTar), which its work,
 * its flame, its tar gauge and its JEI page all ask.
 */
final class SelfCheckRuleTests {
    private SelfCheckRuleTests() {}

    static void register() {
        test("selfcheck_a_geared_beat_adds_up_to_its_pace", SelfCheckRuleTests::beats);
        test("selfcheck_a_geared_job_carries_its_fraction_to_the_next", SelfCheckRuleTests::carried);
        test("selfcheck_the_coke_oven_keeps_its_tar_by_one_rule", SelfCheckRuleTests::tarRule);
    }

    /**
     * Over any hundred ticks, from any phase, a ten-tick beat at x16 has 160 beats, one or two a tick; at x8, 80, never two;
     * at x2, 20. At x1, one every ten ticks, as Nookworks' own beat.
     */
    static void beats(GameTestHelper helper) {
        for (long start : new long[] {0, 7, -13, 1_234_567_891L, Integer.MIN_VALUE}) {
            for (double speed : new double[] {16, 8, 4, 2, 1}) {
                int sum = 0;
                int most = 0;
                int least = Integer.MAX_VALUE;
                for (long tick = start; tick < start + 100; tick++) {
                    int beats = GearPace.beats(tick, 10, speed);
                    sum += beats;
                    most = Math.max(most, beats);
                    least = Math.min(least, beats);
                }
                check(helper, sum == (int) (speed * 10), "x" + speed + " from " + start + ": " + (int) (speed * 10) + " beats in 100 ticks, not " + sum);
                check(helper, most - least <= 1 && most == (int) Math.ceil(speed / 10), "x" + speed + ": as even as whole beats go, "
                        + least + " to " + most + " a tick");
            }
        }
        helper.succeed();
    }

    /**
     * A velarium-geared Crusher (60 ticks, x16: 3.75 a job) is told 3, then 4, 4, 4 as its jobs come - 15 ticks a four,
     * exactly x16 - each length held through its job, its screen told the length its tick chose; asked from its screen
     * between jobs, the one its next job takes. Each rounded on its own, every job took 4 (x15).
     */
    static void carried(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, ModBlocks.CRUSHER.get());
        CrusherBlockEntity crusher = helper.getBlockEntity(pos, CrusherBlockEntity.class);
        crusher.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        int[] seen = new int[1];
        MachineContext.run(crusher, () -> seen[0] = MachineTuning.time(CrusherBlockEntity.TICKS_PER_ITEM));
        check(helper, seen[0] == 3, "its screen, before any job: its first takes 3 (3.75 rounded down): " + seen[0]);
        int total = 0;
        StringBuilder lengths = new StringBuilder();
        for (int job = 0; job < 8; job++) {
            int[] length = new int[2];
            // its tick asks at its job's first working tick, its screen after; then the job's last tick, done
            MachineContext.tick(crusher, () -> length[0] = MachineTuning.time(CrusherBlockEntity.TICKS_PER_ITEM));
            MachineContext.run(crusher, () -> length[1] = MachineTuning.time(CrusherBlockEntity.TICKS_PER_ITEM));
            MachineContext.tick(crusher, () -> check(helper, MachineTuning.time(CrusherBlockEntity.TICKS_PER_ITEM) == length[0],
                    "the length held through the job"));
            check(helper, length[1] == length[0], "its screen told the length its tick chose: " + length[1] + " for " + length[0]);
            GearPace.ticked(crusher); // its progress back at 0: the job done
            total += length[0];
            lengths.append(length[0]).append(' ');
        }
        check(helper, total == 30 && lengths.toString().startsWith("3 4 4 4 3 4 4 4"), "eight jobs in 30 ticks, 3.75 each: " + lengths);
        check(helper, MachineTuning.time(CrusherBlockEntity.TICKS_PER_ITEM) == CrusherBlockEntity.TICKS_PER_ITEM, "outside it, Nookworks' own");
        helper.succeed();
    }

    /**
     * Here, with the coal tar part on and a Tar Still to be had, the Coke Oven keeps its tar: its tar gauge shown, its JEI
     * pages giving 100 mB a coal. With Nookworks' parts off - no Tar Still to be built - it flares it, by the same rule its
     * work and its flame go by.
     */
    static void tarRule(GameTestHelper helper) {
        check(helper, CokeOvenBlockEntity.keepsTar(), "with the coal tar part on and a Tar Still to be had, it keeps its tar");
        check(helper, TecLayout.COKE_OVEN.shownTanks().equals(TecLayout.COKE_OVEN.tanks()) && !TecLayout.COKE_OVEN.shownTanks().isEmpty(),
                "its tar gauge shown");
        if (TecGameTests.jei()) {
            var pages = ProcessCategory.cokeOven();
            check(helper, pages.size() == 2 && pages.stream().allMatch(page -> page.liquidsOut().size() == 1
                    && page.liquidsOut().get(0).fluid() == TecFluids.COAL_TAR.get()), "its JEI pages give coal tar: " + pages);
            check(helper, pages.get(1).liquidsOut().get(0).amount() == 9 * CokeOvenBlockEntity.TAR_PER_COAL, "a block of coal nine coals' tar");
        }
        check(helper, !CokeOvenBlockEntity.keepsTar(part -> false, thing -> false), "no Tar Still to be had: it flares its tar");
        check(helper, CokeOvenBlockEntity.keepsTar(part -> true, thing -> true), "with all of Nookworks': it keeps it");
        helper.succeed();
    }
}

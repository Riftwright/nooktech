package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.Renewables;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.KilnGas;
import dev.nooktech.steel.LimeKilnBlockEntity;
import dev.nookworks.experience.Move;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.mercury.StirringTankBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModVentilation;
import dev.nookworks.ventilation.DuctBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The calcite line (the user, 2026-12-05): the Lime Kiln burns a Limestone Lump into quicklime, and its carbon dioxide,
 * carried along Nookworks' Ducts, carbonates quicklime slaked in water into calcite in the Stirring Tanks at their ends -
 * only while the kiln burns (steel.LimeKilnBlockEntity, steel.KilnGas, mixin.StirringTankMixin; the ducts join both by
 * Nookworks' own #nookworks:duct_joins, its DuctBlock.JOINS since 1.11.1).
 */
final class LimeKilnTests {
    private static final TagKey<Block> DUCT_JOINS = DuctBlock.JOINS;
    private static final double EPSILON = 1e-9;

    static void register() {
        test("the_lime_kiln_burns_a_limestone_lump_into_two_quicklime", 600, LimeKilnTests::burns);
        test("a_duct_joins_the_lime_kiln_and_the_stirring_tank", LimeKilnTests::joins);
        test("a_stirring_tank_makes_calcite_only_while_a_lime_kilns_gas_comes", 900, LimeKilnTests::calcite);
        test("two_stirring_tanks_on_one_lime_kiln_each_work_at_half_pace", 900, LimeKilnTests::halfPace);
        test("the_lime_kiln_lets_out_what_no_tank_takes", 200, LimeKilnTests::letsOut);
        test("the_lime_kilns_gas_comes_out_of_open_ducts_and_chimneys", LimeKilnTests::outlets);
        test("the_lime_kiln_looks_where_its_smoke_goes_from_its_first_tick", LimeKilnTests::smokeLook);
    }

    /** A Lime Kiln at {@code pos}, kept powered. */
    private static LimeKilnBlockEntity kiln(GameTestHelper helper, BlockPos pos) {
        return kiln(helper, pos, () -> true);
    }

    /**
     * A Lime Kiln at {@code pos}, its store filled each tick while {@code powered} says so and emptied while not - by the
     * one each-tick task: the game runs a test's each-tick tasks in no set order (a hash map's), so a second task emptying
     * it raced the filling one, and the kiln ran on through a cut now and then (2026-12-06).
     */
    private static LimeKilnBlockEntity kiln(GameTestHelper helper, BlockPos pos, java.util.function.BooleanSupplier powered) {
        helper.setBlock(pos, TecBlocks.LIME_KILN.get());
        LimeKilnBlockEntity kiln = helper.getBlockEntity(pos, LimeKilnBlockEntity.class);
        helper.onEachTick(() -> kiln.energy().set(powered.getAsBoolean() ? LimeKilnBlockEntity.CAPACITY : 0));
        return kiln;
    }

    /** A powered Stirring Tank over a chest, with {@code water} mB piped in and {@code quicklime} in its input. */
    private static StirringTankBlockEntity tank(GameTestHelper helper, BlockPos pos, int water, int quicklime) {
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModBlocks.STIRRING_TANK.get());
        StirringTankBlockEntity tank = helper.getBlockEntity(pos, StirringTankBlockEntity.class);
        if (water > 0) {
            check(helper, Move.insert(tank.fluidHandler(), FluidResource.of(Fluids.WATER), water) == water, "water piped in");
        }
        check(helper, tank.canPlaceItem(StirringTankBlockEntity.INPUT, new ItemStack(TecItems.QUICKLIME.get())), "its input takes quicklime");
        tank.setItem(StirringTankBlockEntity.INPUT, new ItemStack(TecItems.QUICKLIME.get(), quicklime));
        helper.onEachTick(() -> tank.energy().set(10_000));
        return tank;
    }

    /** A geared Stirring Tank at calcite joined by a duct to a burning kiln west of it: a velarium gear, water and lumps enough. */
    static void stirring(GameTestHelper helper, BlockPos kilnAt, BlockPos tankAt) {
        helper.setBlock(kilnAt.east(), ModVentilation.DUCT.get());
        StirringTankBlockEntity tank = tank(helper, tankAt, 4_000, 8);
        tank.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(dev.nookworks.registry.ModItems.VELARIUM_SORTER_GEAR.get()));
        kiln(helper, kilnAt).setItem(LimeKilnBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_LUMP.get(), 16));
    }

    static int calcite(GameTestHelper helper, BlockPos tank) {
        return countIn(helper.getBlockEntity(tank.below(), ChestBlockEntity.class), Items.CALCITE);
    }

    /** What a kiln burning at its pace gives off in a tick (quicklimes' worth). */
    private static double perTick(LimeKilnBlockEntity kiln) {
        return kiln.factor().speed() * LimeKilnBlockEntity.QUICKLIME / kiln.job();
    }

    /**
     * Two lumps come out four quicklime into the chest under it; it takes lumps alone. With no duct, all it gives off is
     * let out (out of its top), a tick's burning's worth each tick.
     */
    static void burns(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        LimeKilnBlockEntity kiln = kiln(helper, pos);
        check(helper, kiln.canPlaceItem(LimeKilnBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_LUMP.get())), "it takes a lump");
        check(helper, !kiln.canPlaceItem(LimeKilnBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_POWDER.get())), "not the powder");
        check(helper, !kiln.canPlaceItem(LimeKilnBlockEntity.RESULT, new ItemStack(TecItems.LIMESTONE_LUMP.get())), "nor anything in its result");
        kiln.setItem(LimeKilnBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_LUMP.get(), 2));
        double[] letOut = {0.0};
        helper.onEachTick(() -> {
            if (kiln.machineStatus() == TecStatus.RUNNING) {
                letOut[0] = Math.max(letOut[0], kiln.letOut());
            }
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.QUICKLIME.get()) == 4, "four quicklime: " + countIn(chest, TecItems.QUICKLIME.get()));
            check(helper, kiln.getItem(LimeKilnBlockEntity.LIMESTONE).isEmpty(), "both lumps burnt");
            check(helper, Math.abs(letOut[0] - perTick(kiln)) < EPSILON, "with no tank on it, its gas let out, all of it: " + letOut[0]);
        });
    }

    /**
     * A duct laid between a kiln and a tank joins both (#nookworks:duct_joins), and not the stone beside it; the kiln finds
     * the tank at its far end.
     */
    static void joins(GameTestHelper helper) {
        BlockPos duct = new BlockPos(2, 2, 1);
        helper.setBlock(duct, ModVentilation.DUCT.get());
        helper.setBlock(new BlockPos(1, 2, 1), TecBlocks.LIME_KILN.get());
        helper.setBlock(new BlockPos(3, 2, 1), ModBlocks.STIRRING_TANK.get());
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.STONE);
        check(helper, helper.getBlockState(new BlockPos(1, 2, 1)).is(DUCT_JOINS) && helper.getBlockState(new BlockPos(3, 2, 1)).is(DUCT_JOINS),
                "the kiln and the tank are in #nookworks:duct_joins");
        Set<Direction> sides = EnumSet.noneOf(Direction.class);
        sides.addAll(DuctBlock.connections(helper.getBlockState(duct)));
        check(helper, sides.equals(EnumSet.of(Direction.WEST, Direction.EAST)), "the duct joins the kiln and the tank, not the stone: " + sides);
        List<BlockPos> tanks = KilnGas.tanks(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)));
        check(helper, tanks.equals(List.of(helper.absolutePos(new BlockPos(3, 2, 1)))), "the kiln finds the tank along it: " + tanks);
        helper.succeed();
    }

    /**
     * Three quicklime in a tank joined by a duct to a kiln with no lump: nothing made, the tank saying what it waits for.
     * A lump in the kiln: it burns two quicklimes' worth of gas, and the tank makes two calcite of it - its second job
     * stopped halfway while the kiln is out of power, and taken up where it stood - and waits again at the third. The
     * calcite earns the quest book's for the tank's owner, far off, and the player near it.
     */
    static void calcite(GameTestHelper helper) {
        BlockPos kilnAt = new BlockPos(1, 2, 1);
        BlockPos tankAt = new BlockPos(3, 2, 1);
        helper.setBlock(new BlockPos(2, 2, 1), ModVentilation.DUCT.get());
        helper.setBlock(kilnAt.below(), Blocks.CHEST);
        long[] lit = {-1};
        // halfway through its second job, the kiln's power cut for sixty ticks
        LimeKilnBlockEntity kiln = kiln(helper, kilnAt, () -> lit[0] < 0 || helper.getTick() < lit[0] + 120 || helper.getTick() >= lit[0] + 180);
        StirringTankBlockEntity tank = tank(helper, tankAt, 1000, 3);
        ServerPlayer near = ProgressTests.near(helper, tankAt);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        owner.getAbilities().flying = true;
        owner.snapTo(Vec3.atCenterOf(helper.absolutePos(tankAt)).add(0, 3, 200));
        tank.setOwner(owner.getUUID());
        check(helper, !TecGameTests.earned(helper, near, TecTriggers.CALCITE_STIRRED)
                && !TecGameTests.earned(helper, owner, TecTriggers.CALCITE_STIRRED), "nothing stirred yet, nothing earned");
        boolean[] cut = {false};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (now == 40) {
                check(helper, tank.guiStatus() == MachineStatus.NO_REAGENT, "no gas, it waits: " + tank.guiStatus());
                check(helper, calcite(helper, tankAt) == 0 && tank.getItem(StirringTankBlockEntity.INPUT).getCount() == 3, "and makes nothing");
                kiln.setItem(LimeKilnBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_LUMP.get()));
            }
            if (lit[0] < 0 && kiln.machineStatus() == TecStatus.RUNNING) {
                lit[0] = now;
            }
            if (lit[0] >= 0 && now >= lit[0] + 120 && now < lit[0] + 180) {
                cut[0] = true;
                if (now == lit[0] + 170) {
                    check(helper, tank.guiStatus() == MachineStatus.NO_REAGENT && calcite(helper, tankAt) == 1,
                            "the kiln stopped, the tank waits at its second: " + tank.guiStatus() + ", " + calcite(helper, tankAt));
                }
            }
        });
        helper.succeedWhen(() -> {
            check(helper, cut[0], "the power was cut");
            check(helper, calcite(helper, tankAt) == 2, "two calcite of the lump's gas: " + calcite(helper, tankAt));
            check(helper, tank.getItem(StirringTankBlockEntity.INPUT).getCount() == 1, "the third quicklime left");
            check(helper, tank.waterStored() == 1000 - 2 * Renewables.WATER_PER_CALCITE, "250 mB of water a calcite: " + tank.waterStored());
            check(helper, tank.guiStatus() == MachineStatus.NO_REAGENT, "waiting again: " + tank.guiStatus());
            check(helper, kiln.getItem(LimeKilnBlockEntity.LIMESTONE).isEmpty()
                    && countIn(helper.getBlockEntity(kilnAt.below(), ChestBlockEntity.class), TecItems.QUICKLIME.get()) == LimeKilnBlockEntity.QUICKLIME,
                    "the lump burnt to two quicklime");
            check(helper, TecGameTests.earned(helper, owner, TecTriggers.CALCITE_STIRRED)
                    && TecGameTests.earned(helper, near, TecTriggers.CALCITE_STIRRED), "the calcite earns the owner and the player near it the quest book's");
        });
    }

    /**
     * Two tanks on one kiln share its gas: each makes its calcite at half a tank's pace (one in a lump's time, where one
     * tank alone makes two), and the two lumps' gas makes four, two each.
     */
    static void halfPace(GameTestHelper helper) {
        BlockPos kilnAt = new BlockPos(3, 2, 3);
        BlockPos west = new BlockPos(1, 2, 3);
        BlockPos east = new BlockPos(5, 2, 3);
        helper.setBlock(new BlockPos(2, 2, 3), ModVentilation.DUCT.get());
        helper.setBlock(new BlockPos(4, 2, 3), ModVentilation.DUCT.get());
        LimeKilnBlockEntity kiln = kiln(helper, kilnAt);
        StirringTankBlockEntity one = tank(helper, west, 1000, 2);
        StirringTankBlockEntity two = tank(helper, east, 1000, 2);
        kiln.setItem(LimeKilnBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_LUMP.get(), 2));
        long[] lit = {-1};
        long[] first = {-1, -1};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (lit[0] < 0 && kiln.machineStatus() == TecStatus.RUNNING) {
                lit[0] = now;
            }
            if (first[0] < 0 && calcite(helper, west) > 0) {
                first[0] = now;
            }
            if (first[1] < 0 && calcite(helper, east) > 0) {
                first[1] = now;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, calcite(helper, west) == 2 && calcite(helper, east) == 2,
                    "two calcite each: " + calcite(helper, west) + ", " + calcite(helper, east));
            check(helper, one.getItem(StirringTankBlockEntity.INPUT).isEmpty() && two.getItem(StirringTankBlockEntity.INPUT).isEmpty(),
                    "their quicklime used");
            int job = LimeKilnBlockEntity.TICKS; // a tank's job at half pace: a lump's burning
            check(helper, first[0] - lit[0] >= job - 4 && first[1] - lit[0] >= job - 4,
                    "each first calcite no sooner than a lump's burning after the kiln lit: " + (first[0] - lit[0]) + ", " + (first[1] - lit[0]));
        });
    }

    /**
     * What no tank takes is let out: all of it from a kiln whose duct ends in the open, and from one whose tank is not at
     * calcite (gravel in it); a tank at calcite with no water takes it only till it holds its fill, then the rest goes.
     */
    static void letsOut(GameTestHelper helper) {
        // a duct ending in the open
        BlockPos open = new BlockPos(1, 2, 1);
        helper.setBlock(new BlockPos(2, 2, 1), ModVentilation.DUCT.get());
        LimeKilnBlockEntity openKiln = kiln(helper, open);
        // a duct to a tank stirring gravel
        BlockPos gravelKilnAt = new BlockPos(1, 2, 3);
        BlockPos gravelTankAt = new BlockPos(3, 2, 3);
        helper.setBlock(new BlockPos(2, 2, 3), ModVentilation.DUCT.get());
        LimeKilnBlockEntity gravelKiln = kiln(helper, gravelKilnAt);
        helper.setBlock(gravelTankAt.below(), Blocks.CHEST);
        helper.setBlock(gravelTankAt, ModBlocks.STIRRING_TANK.get());
        helper.getBlockEntity(gravelTankAt, StirringTankBlockEntity.class).setItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 4));
        // a duct to a tank at calcite with no water
        BlockPos dryKilnAt = new BlockPos(1, 2, 5);
        BlockPos dryTankAt = new BlockPos(3, 2, 5);
        helper.setBlock(new BlockPos(2, 2, 5), ModVentilation.DUCT.get());
        LimeKilnBlockEntity dryKiln = kiln(helper, dryKilnAt);
        StirringTankBlockEntity dry = tank(helper, dryTankAt, 0, 4);
        for (LimeKilnBlockEntity kiln : List.of(openKiln, gravelKiln, dryKiln)) {
            kiln.setItem(LimeKilnBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_LUMP.get(), 4));
        }
        helper.runAtTickTime(100, () -> {
            for (LimeKilnBlockEntity kiln : List.of(openKiln, gravelKiln, dryKiln)) {
                check(helper, kiln.machineStatus() == TecStatus.RUNNING, "burning: " + kiln.machineStatus());
                check(helper, Math.abs(kiln.letOut() - perTick(kiln)) < EPSILON, "all its gas let out: " + kiln.letOut());
            }
            double held = dry.getData(TecAttachments.KILN_GAS.get());
            check(helper, Math.abs(held - KilnGas.HELD) < EPSILON, "the dry tank holds its fill and no more: " + held);
            check(helper, dry.guiStatus() == MachineStatus.LOW_WATER && calcite(helper, dryTankAt) == 0, "and makes nothing without water");
            helper.succeed();
        });
    }

    /**
     * The client looks where the gas it lets out comes out as soon as the kiln lights, then every twenty ticks, and again
     * when time is set back (the agent check of 2026-12-05: not looked was taken from the time, the sum ran over, and no
     * kiln ever smoked).
     */
    static void smokeLook(GameTestHelper helper) {
        long never = LimeKilnBlockEntity.notLooked();
        check(helper, LimeKilnBlockEntity.lookDue(0, never) && LimeKilnBlockEntity.lookDue(123_456_789L, never), "lit, it looks at once");
        check(helper, !LimeKilnBlockEntity.lookDue(105, 100) && LimeKilnBlockEntity.lookDue(120, 100), "then every twenty ticks");
        check(helper, LimeKilnBlockEntity.lookDue(50, 100), "and at once with time set back");
        helper.succeed();
    }

    /**
     * Where the gas let out comes out (the client's smoke): nowhere joined, its own top (null); an open duct end; a
     * chimney's top, standing on the kiln; and nowhere at all from a duct that ends only in a tank.
     */
    static void outlets(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos alone = new BlockPos(1, 2, 1);
        helper.setBlock(alone, TecBlocks.LIME_KILN.get());
        check(helper, KilnGas.outlets(level, helper.absolutePos(alone)) == null, "nothing joined: out of its own top");
        BlockPos ducted = new BlockPos(1, 2, 3);
        helper.setBlock(new BlockPos(2, 2, 3), ModVentilation.DUCT.get());
        helper.setBlock(ducted, TecBlocks.LIME_KILN.get());
        List<?> open = KilnGas.outlets(level, helper.absolutePos(ducted));
        check(helper, open != null && open.size() == 1, "one open duct end: " + open);
        BlockPos chimneyed = new BlockPos(5, 2, 1);
        helper.setBlock(chimneyed, TecBlocks.LIME_KILN.get());
        helper.setBlock(chimneyed.above(), ModVentilation.CHIMNEY.get());
        List<?> top = KilnGas.outlets(level, helper.absolutePos(chimneyed));
        check(helper, top != null && top.size() == 1, "a chimney on it: its top: " + top);
        BlockPos closed = new BlockPos(1, 2, 5);
        helper.setBlock(new BlockPos(2, 2, 5), ModVentilation.DUCT.get());
        helper.setBlock(closed, TecBlocks.LIME_KILN.get());
        helper.setBlock(new BlockPos(3, 2, 5), ModBlocks.STIRRING_TANK.get());
        List<?> none = KilnGas.outlets(level, helper.absolutePos(closed));
        check(helper, none != null && none.isEmpty(), "a duct into a tank alone: nowhere: " + none);
        helper.succeed();
    }
}

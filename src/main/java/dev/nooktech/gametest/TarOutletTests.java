package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;

import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Tar Still sends no cut into storage it would share (TarStillBlockEntity's class comment, tar.OutletGroups): no
 * benzene into a stack of Copper Tanks or a line of pipes that also reaches the still's sides - pushed or drawn at its
 * Condenser - and no creosote into one that reaches a side its tar comes in at; storage of their own still takes them.
 */
final class TarOutletTests {
    private TarOutletTests() {}

    static void register() {
        test("tar_outlets_a_column_beside_the_still_and_its_condenser_takes_creosote_only", 400, TarOutletTests::sharedColumn);
        test("tar_outlets_an_empty_tar_column_reaching_the_condenser_takes_no_benzene", 100, TarOutletTests::tarColumn);
        test("tar_outlets_a_pipe_line_on_its_tar_inlet_and_another_side_takes_no_creosote", 100, TarOutletTests::sharedLine);
        test("tar_outlets_a_stack_of_its_own_by_the_condenser_takes_benzene_till_it_reaches_the_still", 200, TarOutletTests::ownStack);
        test("tar_outlets_a_pipe_pulling_at_the_condenser_gets_nothing_when_its_line_reaches_the_still", 100, TarOutletTests::pulledLine);
    }

    /** A Tar Still at {@code pos} under its whole tower, powered every tick at the fastest power step. */
    private static TarStillBlockEntity still(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        for (int i = 1; i <= TarStillBlockEntity.COLUMNS; i++) {
            helper.setBlock(pos.above(i), ModBlocks.DISTILLATION_COLUMN.get());
        }
        helper.setBlock(pos.above(TarStillBlockEntity.COLUMNS + 1), ModBlocks.CONDENSER.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        still.setPowerStep(4);
        helper.onEachTick(() -> still.energy().set(20_000));
        return still;
    }

    /** Copper Tanks stacked from {@code foot}, {@code high} of them. */
    private static List<CopperTankBlockEntity> stack(GameTestHelper helper, BlockPos foot, int high) {
        List<CopperTankBlockEntity> tanks = new java.util.ArrayList<>();
        for (int i = 0; i < high; i++) {
            helper.setBlock(foot.above(i), ModBlocks.COPPER_TANK.get());
        }
        for (int i = 0; i < high; i++) {
            tanks.add(helper.getBlockEntity(foot.above(i), CopperTankBlockEntity.class));
        }
        return tanks;
    }

    private static int amount(List<CopperTankBlockEntity> tanks, Fluid fluid) {
        int amount = 0;
        for (CopperTankBlockEntity tank : tanks) {
            amount += tank.amount() > 0 && tank.resource().getFluid() == fluid ? tank.amount() : 0;
        }
        return amount;
    }

    /** Tar poured in at {@code side} as a pipe or tank there would pour it, marking that side a tar inlet. */
    private static void tarIn(GameTestHelper helper, BlockPos still, Direction side, int amount) {
        var at = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(still), side);
        try (Transaction pour = Transaction.openRoot()) {
            check(helper, at != null && at.insert(FluidResource.of(TecFluids.COAL_TAR.get()), amount, pour) == amount, "tar in at " + side);
            pour.commit();
        }
    }

    /**
     * A column of four Copper Tanks beside the still, its top beside the Condenser - the case the rule is for: ten
     * batches run, its creosote all goes into the column and never a drop of benzene, the still never stops with a full
     * tank, and its screen is told the benzene is held back.
     */
    static void sharedColumn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        TarStillBlockEntity still = still(helper, pos);
        List<CopperTankBlockEntity> column = stack(helper, pos.east(), 4);
        still.primeBenzene(1_000);
        Move.insert(still.fluids(), FluidResource.of(TecFluids.COAL_TAR.get()), 10 * TarStillBlockEntity.TAR_PER_BATCH);
        helper.onEachTick(() -> {
            check(helper, amount(column, TecFluids.BENZENE.get()) == 0, "no benzene in the column beside the still");
            check(helper, still.machineStatus() != TecStatus.TANK_FULL, "the still never stops with a full tank");
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.PITCH.get()) == 10, "ten batches ran: " + countIn(chest, TecItems.PITCH.get()));
            check(helper, amount(column, TecFluids.CREOSOTE_OIL.get()) == 10 * TarStillBlockEntity.CREOSOTE_PER_BATCH,
                    "their creosote all in the column: " + amount(column, TecFluids.CREOSOTE_OIL.get()));
            check(helper, still.benzeneStored() == 1_000 + 10 * TarStillBlockEntity.BENZENE_PER_BATCH,
                    "its benzene kept back: " + still.benzeneStored());
            check(helper, still.benzeneHeldAt(Direction.EAST) && (still.guiExtra() & TarStillBlockEntity.BENZENE_HELD) != 0,
                    "and its screen told why");
        });
    }

    /**
     * An empty column of four Copper Tanks beside the still at the side its tar comes in at, its top beside the
     * Condenser: no benzene goes into it (it would shut the tar out), nor creosote (its tar inlet).
     */
    static void tarColumn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        TarStillBlockEntity still = still(helper, pos);
        List<CopperTankBlockEntity> column = stack(helper, pos.west(), 4);
        tarIn(helper, pos, Direction.WEST, 100);
        still.primeBenzene(1_000);
        still.primeCreosote(500);
        helper.runAfterDelay(40, () -> {
            check(helper, still.tarInlet(Direction.WEST), "its tar inlet the west side");
            for (CopperTankBlockEntity tank : column) {
                check(helper, tank.amount() == 0, "the tar column takes nothing: " + tank.amount() + " " + tank.resource().getFluid());
            }
            check(helper, still.benzeneStored() == 1_000 && still.benzeneHeldAt(Direction.WEST), "its benzene held back: " + still.benzeneStored());
            helper.succeed();
        });
    }

    /**
     * One line of Copper Pipes joined to the still at its north and its west, its tar coming in at the west: no creosote
     * goes into the line at the north (it would run into the tar line), and a Copper Tank of its own at the east takes it.
     */
    static void sharedLine(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        List<BlockPos> line = List.of(pos.north(), pos.north().west(), pos.west());
        for (BlockPos pipe : line) {
            place(helper, pipe, ModBlocks.COPPER_PIPE.get().defaultBlockState());
        }
        for (BlockPos pipe : line) {
            place(helper, pipe, helper.getBlockState(pipe));
        }
        helper.setBlock(pos.east(), ModBlocks.COPPER_TANK.get());
        tarIn(helper, pos, Direction.WEST, 100);
        still.primeCreosote(500);
        helper.onEachTick(() -> {
            for (BlockPos pipe : line) {
                FluidResource held = helper.getBlockEntity(pipe, FluidPipeBlockEntity.class).resource();
                check(helper, held.isEmpty() || held.getFluid() != TecFluids.CREOSOTE_OIL.get(), "creosote in the tar line at " + pipe);
            }
        });
        helper.succeedWhen(() -> {
            CopperTankBlockEntity tank = helper.getBlockEntity(pos.east(), CopperTankBlockEntity.class);
            check(helper, tank.amount() == 500 && tank.resource().getFluid() == TecFluids.CREOSOTE_OIL.get(),
                    "the tank at the east takes the creosote: " + tank.amount());
            check(helper, still.tarInlet(Direction.WEST) && !still.tarInlet(Direction.NORTH), "its tar inlet the west only");
            check(helper, still.creosoteHeldAt(Direction.NORTH) && !still.creosoteHeldAt(Direction.EAST)
                    && (still.guiExtra() & TarStillBlockEntity.CREOSOTE_HELD) != 0, "the north held back, and its screen told");
        });
    }

    /**
     * Three Copper Tanks stacked by the tower, the top one beside the Condenser and the lowest beside the first column,
     * take its benzene - storage of their own; a fourth set under them, beside the still, joins them to its side, and no
     * more goes in from the next tick on.
     */
    static void ownStack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        TarStillBlockEntity still = still(helper, pos);
        List<CopperTankBlockEntity> tanks = stack(helper, pos.north().above(), 3);
        still.primeBenzene(1_000);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, amount(tanks, TecFluids.BENZENE.get()) == 1_000 && !still.benzeneHeldAt(Direction.NORTH),
                        "the stack by the Condenser takes its benzene: " + amount(tanks, TecFluids.BENZENE.get())))
                .thenExecute(() -> {
                    still.primeBenzene(1_000);
                    helper.setBlock(pos.north(), ModBlocks.COPPER_TANK.get());
                })
                .thenExecuteAfter(30, () -> {
                    List<CopperTankBlockEntity> all = new java.util.ArrayList<>(tanks);
                    all.add(helper.getBlockEntity(pos.north(), CopperTankBlockEntity.class));
                    check(helper, amount(all, TecFluids.BENZENE.get()) == 1_000 && still.benzeneStored() == 1_000 && still.benzeneHeldAt(Direction.NORTH),
                            "stacked down to the still's side, it takes no more: " + amount(all, TecFluids.BENZENE.get()) + ", " + still.benzeneStored());
                })
                .thenSucceed();
    }

    /**
     * A line of Copper Pipes from the Condenser down to the still's side: nothing is pushed into it, and a pipe set to
     * pull at the Condenser draws nothing either; at an outlet with nothing shared the Condenser still gives.
     */
    static void pulledLine(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        TarStillBlockEntity still = still(helper, pos);
        BlockPos condenser = pos.above(TarStillBlockEntity.COLUMNS + 1);
        List<BlockPos> line = List.of(condenser.east(), condenser.east().below(), condenser.east().below(2), pos.east());
        for (BlockPos pipe : line) {
            place(helper, pipe, ModBlocks.COPPER_PIPE.get().defaultBlockState());
        }
        for (BlockPos pipe : line) {
            place(helper, pipe, helper.getBlockState(pipe));
        }
        still.primeBenzene(1_000);
        FluidPipeBlockEntity top = helper.getBlockEntity(condenser.east(), FluidPipeBlockEntity.class);
        for (int i = 0; i < 3 && !top.pullsFrom(Direction.WEST); i++) {
            top.cycle(helper.getLevel(), Direction.WEST);
        }
        check(helper, top.pullsFrom(Direction.WEST), "the top pipe set to pull at the Condenser");
        var east = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(condenser), Direction.EAST);
        check(helper, east != null && Move.extract(east, FluidResource.of(TecFluids.BENZENE.get()), 100) == 0,
                "nothing drawn at the Condenser's east, its line reaching the still");
        var west = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(condenser), Direction.WEST);
        check(helper, west != null && Move.extract(west, FluidResource.of(TecFluids.BENZENE.get()), 100) == 100,
                "drawn at its west, nothing there shared");
        helper.runAfterDelay(30, () -> {
            for (BlockPos pipe : line) {
                FluidResource held = helper.getBlockEntity(pipe, FluidPipeBlockEntity.class).resource();
                check(helper, held.isEmpty() || held.getFluid() != TecFluids.BENZENE.get(), "benzene in the line at " + pipe);
            }
            check(helper, still.benzeneStored() == 900 && still.benzeneHeldAt(Direction.EAST), "its benzene kept: " + still.benzeneStored());
            helper.succeed();
        });
    }
}

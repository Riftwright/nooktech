package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.mercury.DistillerBlockEntity;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Benzene, the coal tar's lightest cut (TarStillBlockEntity): each batch of the Tar Still takes it off with its pitch and
 * creosote; it goes out over the top of the tower, from Nookworks' Condenser - pushed into what is beside or on it, or
 * drawn there - and never out of the still's own sides; a full tank of it never stops the still; only the Condenser of a
 * Tar Still's whole tower gives it; and its bucket and bottle go into and out of a Copper Tank as creosote's do.
 */
final class BenzeneTests {
    private BenzeneTests() {}

    /** Benzene as a resource (asked for when a test runs: the class is loaded to register them, before the fluids are). */
    private static FluidResource benzene() {
        return FluidResource.of(TecFluids.BENZENE.get());
    }

    static void register() {
        test("benzene_each_tar_still_batch_gives_pitch_creosote_and_benzene", 300, BenzeneTests::batch);
        test("benzene_the_tar_still_pushes_it_out_of_its_condenser_into_a_copper_tank", 100, BenzeneTests::pushed);
        test("benzene_a_pipe_or_tank_draws_it_from_the_condenser", BenzeneTests::drawn);
        test("benzene_a_full_tank_of_it_never_stops_the_tar_still", 300, BenzeneTests::fullTank);
        test("benzene_only_a_tar_stills_whole_tower_condenser_gives_it", 100, BenzeneTests::onlyTheStills);
        test("benzene_its_bucket_and_bottle_fill_and_empty_a_copper_tank", BenzeneTests::copperTank);
        test("benzene_its_bottle_is_set_down_pale_straw", BenzeneTests::setDown);
        test("tar_still_power_step_changed_mid_batch_keeps_its_share_of_the_work", 200, BenzeneTests::powerStepMidBatch);
    }

    /**
     * A batch under way at x1, the power step changed to x16: its work kept at the same share, rounded down, not the
     * ticks counted at x1 laid against x16's short job (r1 T1-COD-003).
     */
    static void powerStepMidBatch(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        TarStillBlockEntity still = still(helper, pos);
        still.setPowerStep(0);
        Move.insert(still.fluids(), FluidResource.of(TecFluids.COAL_TAR.get()), TarStillBlockEntity.TAR_PER_BATCH);
        helper.runAfterDelay(30, () -> {
            int slow = still.job();
            int done = still.guiProgress();
            check(helper, done >= 10 && done < slow, "a batch under way at x1: " + done + " of " + slow);
            still.setPowerStep(4);
            int fast = still.job();
            check(helper, fast < slow && still.guiProgress() == (int) ((long) done * fast / slow),
                    "at x16 the same share of its work: " + still.guiProgress() + " of " + fast + " (was " + done + " of " + slow + ")");
            check(helper, countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), TecItems.PITCH.get()) == 0, "no pitch made by the change");
            helper.succeed();
        });
    }

    /** A Tar Still at {@code pos} under its whole tower, powered every tick at the fastest power step. */
    private static TarStillBlockEntity still(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        tower(helper, pos);
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        still.setPowerStep(4);
        helper.onEachTick(() -> still.energy().set(20_000));
        return still;
    }

    /** Two Distillation Columns and a Condenser on {@code base}. */
    private static void tower(GameTestHelper helper, BlockPos base) {
        for (int i = 1; i <= TarStillBlockEntity.COLUMNS; i++) {
            helper.setBlock(base.above(i), ModBlocks.DISTILLATION_COLUMN.get());
        }
        helper.setBlock(condenser(base), ModBlocks.CONDENSER.get());
    }

    private static BlockPos condenser(BlockPos base) {
        return base.above(TarStillBlockEntity.COLUMNS + 1);
    }

    private static @Nullable ResourceHandler<FluidResource> at(GameTestHelper helper, BlockPos pos, @Nullable Direction side) {
        return helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), side);
    }

    /** One batch (250 mB of tar) under a whole tower: a Pitch into the chest below, 100 mB of creosote and 25 mB of benzene. */
    static void batch(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        TarStillBlockEntity still = still(helper, pos);
        check(helper, Move.insert(still.fluids(), FluidResource.of(TecFluids.COAL_TAR.get()), TarStillBlockEntity.TAR_PER_BATCH)
                == TarStillBlockEntity.TAR_PER_BATCH, "a batch of tar poured in");
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.PITCH.get()) == 1, "a pitch");
            check(helper, still.creosoteStored() == TarStillBlockEntity.CREOSOTE_PER_BATCH, "100 mB of creosote: " + still.creosoteStored());
            check(helper, still.benzeneStored() == TarStillBlockEntity.BENZENE_PER_BATCH && TarStillBlockEntity.BENZENE_PER_BATCH == 25,
                    "25 mB of benzene: " + still.benzeneStored());
            check(helper, still.tarStored() == 0, "its tar used: " + still.tarStored());
        });
    }

    /**
     * Benzene in the still, a Copper Tank beside its Condenser and another beside the still itself: the Condenser's tank
     * fills with benzene, the still's own side gives it none (its creosote alone goes out there), and its gauge on the
     * screen and Jade (its tanks asked from no side) show what is left.
     */
    static void pushed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        TarStillBlockEntity still = still(helper, pos);
        still.primeBenzene(500);
        BlockPos high = condenser(pos).east();
        BlockPos low = pos.west();
        helper.setBlock(high, ModBlocks.COPPER_TANK.get());
        helper.setBlock(low, ModBlocks.COPPER_TANK.get());
        check(helper, still.guiTanks().size() == 3 && still.guiTanks().get(2).kind() == dev.nooktech.machine.TankKind.BENZENE,
                "its screen shows a third gauge, of benzene");
        helper.succeedWhen(() -> {
            CopperTankBlockEntity tank = helper.getBlockEntity(high, CopperTankBlockEntity.class);
            check(helper, tank.amount() == 500 && tank.resource().getFluid() == TecFluids.BENZENE.get(),
                    "the tank by its Condenser takes its benzene: " + tank.amount());
            check(helper, still.benzeneStored() == 0, "the still's benzene all pushed: " + still.benzeneStored());
            check(helper, helper.getBlockEntity(low, CopperTankBlockEntity.class).amount() == 0, "the tank by the still gets none");
            ResourceHandler<FluidResource> sideless = at(helper, pos, null);
            check(helper, sideless != null && sideless.size() == 3, "asked from no side, as Jade asks, it shows its three tanks");
        });
    }

    /**
     * Its Condenser gives the still's benzene at every side, drawn only: a pipe or tank there takes it out, nothing pours
     * back in; the still's own sides give none. A Copper Pipe beside the Condenser can be set to pull at it, as a pipe is
     * only at what gives liquids.
     */
    static void drawn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        TarStillBlockEntity still = still(helper, pos);
        still.primeBenzene(1_000);
        for (Direction side : Direction.values()) {
            ResourceHandler<FluidResource> there = at(helper, condenser(pos), side);
            check(helper, there != null, "its Condenser gives liquids at " + side);
            check(helper, Move.insert(there, benzene(), 100) == 0, "nothing pours into its Condenser at " + side);
        }
        check(helper, Move.extract(at(helper, condenser(pos), Direction.EAST), benzene(), 300) == 300 && still.benzeneStored() == 700,
                "300 mB drawn at its Condenser: " + still.benzeneStored());
        for (Direction side : Direction.values()) {
            check(helper, Move.extract(at(helper, pos, side), benzene(), 100) == 0, "none drawn at the still's " + side);
        }
        BlockPos pipePos = condenser(pos).north();
        helper.setBlock(pipePos, ModBlocks.COPPER_PIPE.get());
        FluidPipeBlockEntity pipe = helper.getBlockEntity(pipePos, FluidPipeBlockEntity.class);
        for (int i = 0; i < 3 && !pipe.pullsFrom(Direction.SOUTH); i++) {
            pipe.cycle(helper.getLevel(), Direction.SOUTH);
        }
        check(helper, pipe.pullsFrom(Direction.SOUTH), "a pipe beside the Condenser is set to pull at it");
        helper.succeed();
    }

    /** Its benzene tank full and nothing to take it: a batch still runs, its pitch and creosote come, the benzene stays full. */
    static void fullTank(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        TarStillBlockEntity still = still(helper, pos);
        still.primeBenzene(TarStillBlockEntity.BENZENE_CAPACITY);
        Move.insert(still.fluids(), FluidResource.of(TecFluids.COAL_TAR.get()), TarStillBlockEntity.TAR_PER_BATCH);
        helper.onEachTick(() -> check(helper, still.machineStatus() != TecStatus.TANK_FULL, "never stopped by its full benzene tank"));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.PITCH.get()) == 1, "the batch ran: a pitch");
            check(helper, still.creosoteStored() == TarStillBlockEntity.CREOSOTE_PER_BATCH, "and its creosote: " + still.creosoteStored());
            check(helper, still.benzeneStored() == TarStillBlockEntity.BENZENE_CAPACITY, "the benzene with no room gone off: " + still.benzeneStored());
        });
    }

    /**
     * A Condenser alone and on a still with no columns gives nothing; one topping Nookworks' Vacuum Distiller's tower gives
     * Nookworks' own (the Distiller's methanol, from its sides and top, since Nookworks' next 64acc00c), never the
     * add-on's; one on a Tar Still's whole tower gives the benzene, and a pipe's cache of it follows the tower: broken, it
     * gives nothing; whole again, the benzene; the still taken away, nothing.
     */
    static void onlyTheStills(GameTestHelper helper) {
        BlockPos lone = new BlockPos(0, 1, 0);
        helper.setBlock(lone, ModBlocks.CONDENSER.get());
        BlockPos bare = new BlockPos(0, 1, 4);
        helper.setBlock(bare, TecBlocks.TAR_STILL.get());
        helper.setBlock(bare.above(), ModBlocks.CONDENSER.get());
        BlockPos distiller = new BlockPos(4, 1, 0);
        helper.setBlock(distiller, ModBlocks.DISTILLER.get());
        tower(helper, distiller);
        for (Direction side : Direction.values()) {
            check(helper, at(helper, lone, side) == null, "a Condenser alone gives nothing at " + side);
            check(helper, at(helper, bare.above(), side) == null, "nor one on a still with no columns at " + side);
            DistillerBlockEntity vacuum = helper.getBlockEntity(distiller, DistillerBlockEntity.class);
            check(helper, at(helper, condenser(distiller), side) == (side == Direction.DOWN ? null : vacuum.methanolTank()),
                    "one on the Vacuum Distiller's tower gives Nookworks' methanol (none below), no benzene, at " + side);
        }
        BlockPos pos = new BlockPos(4, 1, 4);
        TarStillBlockEntity still = still(helper, pos);
        still.primeBenzene(1_000);
        BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> cache = BlockCapabilityCache.create(Capabilities.Fluid.BLOCK,
                helper.getLevel(), helper.absolutePos(condenser(pos)), Direction.WEST);
        check(helper, cache.getCapability() != null, "a cache finds the still's Condenser");
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    // asked again once the still has ticked, so what the cache holds then is what its breaking must clear
                    check(helper, cache.getCapability() != null, "the still at work, its Condenser still gives benzene");
                    helper.setBlock(pos.above(), Blocks.AIR);
                })
                .thenExecuteAfter(2, () -> {
                    check(helper, cache.getCapability() == null, "its tower broken, its Condenser gives nothing");
                    helper.setBlock(pos.above(), ModBlocks.DISTILLATION_COLUMN.get());
                })
                .thenExecuteAfter(2, () -> {
                    check(helper, cache.getCapability() != null, "whole again, it gives benzene");
                    helper.setBlock(pos, Blocks.AIR);
                })
                .thenExecuteAfter(2, () -> check(helper, cache.getCapability() == null, "the still taken away, nothing"))
                .thenSucceed();
    }

    /**
     * A Bucket and a Bottle of Benzene into a Copper Tank and back out, as creosote's go: the bucket poured in, a glass
     * bottle drawn, the bottle poured back, the bucket filled again - each handing back what it should.
     */
    static void copperTank(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.COPPER_TANK.get());
        CopperTankBlockEntity tank = helper.getBlockEntity(pos, CopperTankBlockEntity.class);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(pos);
        java.util.function.Function<ItemStack, ItemStack> use = stack -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            helper.getBlockState(pos).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
            return player.getMainHandItem();
        };
        ItemStack back = use.apply(new ItemStack(TecFluids.BENZENE_BUCKET.get()));
        check(helper, back.is(Items.BUCKET) && tank.amount() == 1_000 && tank.resource().getFluid() == TecFluids.BENZENE.get(),
                "a bucket of benzene poured in: " + tank.amount() + ", " + back);
        back = use.apply(new ItemStack(Items.GLASS_BOTTLE));
        check(helper, back.is(TecFluids.BENZENE_BOTTLE.get()) && tank.amount() == 1_000 - TecFluids.BOTTLE,
                "a glass bottle drawn full of benzene: " + tank.amount() + ", " + back);
        back = use.apply(new ItemStack(TecFluids.BENZENE_BOTTLE.get()));
        check(helper, back.is(Items.GLASS_BOTTLE) && tank.amount() == 1_000, "the bottle poured back: " + tank.amount() + ", " + back);
        back = use.apply(new ItemStack(Items.BUCKET));
        check(helper, back.is(TecFluids.BENZENE_BUCKET.get()) && tank.amount() == 0, "a bucket drawn full of it: " + tank.amount() + ", " + back);
        helper.succeed();
    }

    /** A Bottle of Benzene set down as Nookworks' own are (its nookworks:placed_bottle map), in its pale straw. */
    static void setDown(GameTestHelper helper) {
        int colour = dev.nookworks.decor.BottleLook.liquid(new ItemStack(TecFluids.BENZENE_BOTTLE.get()));
        check(helper, colour == 0xFFC6C19C, "a bottle of benzene is set down pale straw: " + Integer.toHexString(colour));
        helper.succeed();
    }
}

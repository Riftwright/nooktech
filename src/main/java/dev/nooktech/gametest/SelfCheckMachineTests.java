package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.fullChest;
import static dev.nooktech.gametest.TecGameTests.lying;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.Arrays;
import java.util.List;

import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.carving.PumpkinCarverBlockEntity;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.power.PowerMeterBlock;
import dev.nooktech.power.PowerMeterBlockEntity;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.DesulfurizerBlockEntity;
import dev.nooktech.steel.FurnaceOutletBlock;
import dev.nooktech.steel.FurnacePorts;
import dev.nooktech.upgrade.UpgradeContainer;
import dev.nookworks.block.PlanterBlock;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.PlanterBlockEntity;
import dev.nookworks.machine.StoneMakerBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * What the read-only self-check of 2026-11-28 found, each fixed (the user: 「すべておすすめで直していいです」): speed gears
 * at exactly their pace on Nookworks' short jobs - the Planter's beat, the Stone Maker's job; the Desulfurizer stopped by
 * redstone; comparators told when held results go down; the Auto Brewer's water in its item; a stopped battery drawn
 * from; a battery feeding itself through a Power Meter; a geared machine paying what it shows; the Blast Furnace's
 * outlets counted as laid bricks; another mod's experience liquid kept through a job.
 */
final class SelfCheckMachineTests {
    private SelfCheckMachineTests() {}

    static void register() {
        test("selfcheck_a_velarium_planter_plants_sixteen_times_as_often", 60, helper -> planterPace(helper, ModItems.VELARIUM_SORTER_GEAR.get(), 16, 40));
        test("selfcheck_a_netherite_planter_plants_eight_times_as_often", 60, helper -> planterPace(helper, ModItems.NETHERITE_SORTER_GEAR.get(), 8, 32));
        test("selfcheck_a_geared_stone_maker_keeps_its_gears_pace", 140, SelfCheckMachineTests::stoneMakerPace);
        test("selfcheck_a_desulfurizer_stopped_by_redstone_scrubs_and_puffs_nothing", 120, SelfCheckMachineTests::desulfurizerStopped);
        test("selfcheck_a_comparator_is_told_when_held_results_go_down", 80, SelfCheckMachineTests::comparatorTold);
        test("selfcheck_an_auto_brewer_keeps_its_water_in_its_item", SelfCheckMachineTests::brewerWater);
        test("selfcheck_a_battery_stopped_by_redstone_gives_a_pull_nothing", SelfCheckMachineTests::batteryPulled);
        test("selfcheck_a_battery_feeds_itself_nothing_through_a_power_meter", 100, SelfCheckMachineTests::meterRelay);
        test("selfcheck_a_geared_carver_pays_the_power_it_shows", SelfCheckMachineTests::carverPays);
        test("selfcheck_a_blast_furnaces_outlets_count_as_laid_bricks", SelfCheckMachineTests::outletsLaid);
        if (ProbeLiquids.on()) {
            test("selfcheck_the_enchanting_machines_keep_another_experience_liquid", SelfCheckMachineTests::experienceKept);
        }
    }

    /**
     * A Planter geared {@code gear} plants {@code speed} times as often as its own beat (a spot every ten ticks), at
     * {@code cost} FE a plant: over fifteen ticks, 24 at velarium's x16 and 12 at netherite's x8. Each beat a whole number
     * of ticks long, both planted every tick - 15 - velarium for more power a plant (the self-check of 2026-11-28).
     */
    static void planterPace(GameTestHelper helper, Item gear, int speed, int cost) {
        BlockPos pos = new BlockPos(3, 1, 0);
        helper.setBlock(pos, ModBlocks.PLANTER.get().defaultBlockState().setValue(PlanterBlock.FACING, Direction.SOUTH));
        PlanterBlockEntity planter = helper.getBlockEntity(pos, PlanterBlockEntity.class);
        new UpgradeContainer(planter).setItem(0, new ItemStack(gear));
        for (int x = 0; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.FARMLAND);
            }
        }
        planter.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 64));
        planter.energy().set(PlanterBlockEntity.CAPACITY);
        int[] at = new int[2];
        helper.runAfterDelay(3, () -> at[0] = planted(helper));
        helper.runAfterDelay(18, () -> {
            at[1] = planted(helper);
            int over = at[1] - at[0];
            int expected = 15 * speed / PlanterBlockEntity.INTERVAL;
            check(helper, Math.abs(over - expected) <= 1, "x" + speed + ": " + expected + " plants in fifteen ticks, not " + over);
            long spent = PlanterBlockEntity.CAPACITY - planter.energy().getAmountAsLong();
            check(helper, spent == (long) at[1] * cost, "at " + cost + " FE a plant: " + spent + " FE for " + at[1]);
            helper.succeed();
        });
    }

    private static int planted(GameTestHelper helper) {
        int planted = 0;
        for (int x = 0; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                planted += helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.WHEAT) ? 1 : 0;
            }
        }
        return planted;
    }

    /**
     * Nookworks' Stone Maker makes a cobblestone in twenty ticks: geared velarium (x16), one in 1.25 ticks on average -
     * 64 in eighty ticks - and netherite (x8) one in 2.5, 32. Each job rounded on its own, they made 80 and 26 or 27: x20
     * and x6.7 (the self-check of 2026-11-28).
     */
    static void stoneMakerPace(GameTestHelper helper) {
        StoneMakerBlockEntity fast = stoneMaker(helper, new BlockPos(1, 2, 2), ModItems.VELARIUM_SORTER_GEAR.get());
        StoneMakerBlockEntity slower = stoneMaker(helper, new BlockPos(5, 2, 2), ModItems.NETHERITE_SORTER_GEAR.get());
        helper.onEachTick(() -> {
            fast.energy().set(StoneMakerBlockEntity.CAPACITY);
            slower.energy().set(StoneMakerBlockEntity.CAPACITY);
        });
        int[] at = new int[2];
        helper.runAfterDelay(10, () -> {
            at[0] = made(helper, new BlockPos(1, 2, 2), fast);
            at[1] = made(helper, new BlockPos(5, 2, 2), slower);
        });
        helper.runAfterDelay(90, () -> {
            int velarium = made(helper, new BlockPos(1, 2, 2), fast) - at[0];
            int netherite = made(helper, new BlockPos(5, 2, 2), slower) - at[1];
            check(helper, Math.abs(velarium - 64) <= 1, "velarium, x16: 64 cobblestone in eighty ticks, not " + velarium);
            check(helper, Math.abs(netherite - 32) <= 1, "netherite, x8: 32 cobblestone in eighty ticks, not " + netherite);
            helper.succeed();
        });
    }

    private static StoneMakerBlockEntity stoneMaker(GameTestHelper helper, BlockPos pos, Item gear) {
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModBlocks.STONE_MAKER.get());
        StoneMakerBlockEntity maker = helper.getBlockEntity(pos, StoneMakerBlockEntity.class);
        maker.setItem(StoneMakerBlockEntity.LAVA, new ItemStack(Items.LAVA_BUCKET));
        maker.setItem(StoneMakerBlockEntity.COOLER, new ItemStack(Items.WATER_BUCKET));
        maker.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(gear));
        return maker;
    }

    private static int made(GameTestHelper helper, BlockPos pos, StoneMakerBlockEntity maker) {
        return countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Items.COBBLESTONE) + maker.getItem(StoneMakerBlockEntity.OUTPUT).getCount();
    }

    /**
     * A Desulfurizer on a Generator, its redstone mode stopping it on a signal and a redstone block beside it: two hundred
     * coal scrub no dust, the dust it held stays inside - none puffed into its flue - and it says it is stopped by
     * redstone. The block taken away, it puffs out what it held and scrubs again. It never asked its redstone mode, which
     * its screen offered (the self-check of 2026-11-28).
     */
    static void desulfurizerStopped(GameTestHelper helper) {
        BlockPos gen = new BlockPos(1, 1, 1);
        BlockPos at = gen.above();
        helper.setBlock(gen, ModBlocks.GENERATOR.get());
        helper.setBlock(at, TecBlocks.DESULFURIZER.get());
        BlockPos signal = at.east(); // beside the stack, not the Generator
        helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
        DesulfurizerBlockEntity stack = helper.getBlockEntity(at, DesulfurizerBlockEntity.class);
        stack.setItem(DesulfurizerBlockEntity.RESULT, new ItemStack(ModItems.SULFUR_DUST.get(), 10));
        for (int i = 0; i < 200; i++) {
            DesulfurizerBlockEntity.scrub(helper.getLevel(), helper.absolutePos(gen), new ItemStack(Items.COAL));
        }
        check(helper, stack.getItem(DesulfurizerBlockEntity.RESULT).getCount() == 10, "stopped, it scrubs no dust: "
                + stack.getItem(DesulfurizerBlockEntity.RESULT));
        helper.runAfterDelay(20, () -> {
            check(helper, stack.machineStatus() == TecStatus.REDSTONE, "it says redstone stops it: " + stack.machineStatus());
            check(helper, stack.getItem(DesulfurizerBlockEntity.RESULT).getCount() == 10 && lying(helper, at, ModItems.SULFUR_DUST.get(), true) == 0,
                    "and puffs none of its dust out: " + lying(helper, at, ModItems.SULFUR_DUST.get(), true) + " lying");
            helper.setBlock(signal, Blocks.AIR);
        });
        helper.runAfterDelay(40, () -> {
            check(helper, stack.machineStatus() != TecStatus.REDSTONE, "the signal gone, it runs again: " + stack.machineStatus());
            check(helper, stack.getItem(DesulfurizerBlockEntity.RESULT).isEmpty() && lying(helper, at, ModItems.SULFUR_DUST.get(), true) == 10,
                    "and puffs out what it held: " + lying(helper, at, ModItems.SULFUR_DUST.get(), true));
            for (int i = 0; i < 200; i++) {
                DesulfurizerBlockEntity.scrub(helper.getLevel(), helper.absolutePos(gen), new ItemStack(Items.COAL));
            }
            check(helper, stack.getItem(DesulfurizerBlockEntity.RESULT).getCount() > 0, "and scrubs again");
            helper.succeed();
        });
    }

    /**
     * A Wire Drawer with nothing to draw, its result slot full behind a full chest under it: a comparator beside it reads
     * that. The chest emptied, the drawer hands its results down at its next try, and the comparator is told - it read
     * the old stock for good, as the buffer told the chunk alone (the self-check of 2026-11-28).
     */
    static void comparatorTold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 3);
        BlockPos reader = pos.east();
        ChestBlockEntity chest = fullChest(helper, pos.below());
        helper.setBlock(pos, TecBlocks.WIRE_DRAWER.get());
        helper.setBlock(reader, Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        WireDrawerBlockEntity drawer = helper.getBlockEntity(pos, WireDrawerBlockEntity.class);
        drawer.setItem(WireDrawerBlockEntity.OUTPUT, new ItemStack(Items.IRON_NUGGET, 64));
        helper.runAfterDelay(12, () -> {
            check(helper, helper.getBlockEntity(reader, ComparatorBlockEntity.class).getOutputSignal() > 0,
                    "the comparator reads its full result slot");
            check(helper, drawer.getItem(WireDrawerBlockEntity.OUTPUT).getCount() == 64, "held behind the full chest");
            chest.clearContent();
        });
        helper.runAfterDelay(40, () -> {
            check(helper, drawer.getItem(WireDrawerBlockEntity.OUTPUT).isEmpty() && countIn(chest, Items.IRON_NUGGET) == 64,
                    "the chest emptied, its results went down: " + drawer.getItem(WireDrawerBlockEntity.OUTPUT));
            check(helper, helper.getBlockEntity(reader, ComparatorBlockEntity.class).getOutputSignal() == 0,
                    "and the comparator was told: " + helper.getBlockEntity(reader, ComparatorBlockEntity.class).getOutputSignal());
            helper.succeed();
        });
    }

    /**
     * An Auto Brewer holding 3,000 mB of water, broken with a pickaxe: its item keeps the water, one to a stack; set down
     * again, it has it back. It poured it away (the self-check of 2026-11-28).
     */
    static void brewerWater(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TecBlocks.AUTO_BREWER.get());
        AutoBrewerBlockEntity brewer = helper.getBlockEntity(pos, AutoBrewerBlockEntity.class);
        Tanks.set((FluidStacksResourceHandler) brewer.fluids(), Fluids.WATER, 3_000);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        player.gameMode.destroyBlock(helper.absolutePos(pos));
        ItemStack dropped = helper.getEntities(EntityTypes.ITEM, pos, 2.0).stream().map(item -> item.getItem())
                .filter(stack -> stack.is(TecItems.AUTO_BREWER.get())).findFirst().orElse(ItemStack.EMPTY);
        check(helper, !dropped.isEmpty(), "broken with a pickaxe, it drops itself");
        int kept = dropped.getOrDefault(ModDataComponents.HELD_FLUIDS.get(), List.<SimpleFluidContent>of()).stream()
                .filter(fluid -> fluid.getFluid() == Fluids.WATER).mapToInt(SimpleFluidContent::getAmount).sum();
        check(helper, kept == 3_000, "its item keeps its 3,000 mB of water: " + kept);
        check(helper, dropped.getMaxStackSize() == 1, "and goes one to a stack, as a filled tank: " + dropped.getMaxStackSize());
        helper.setBlock(pos, TecBlocks.AUTO_BREWER.get());
        AutoBrewerBlockEntity again = helper.getBlockEntity(pos, AutoBrewerBlockEntity.class);
        again.applyComponentsFromItemStack(dropped);
        check(helper, again.water() == 3_000, "set down again, it has it back: " + again.water());
        helper.succeed();
    }

    /**
     * A Battery stopped by its redstone mode (a redstone block beside it) gives a pull at its output face nothing, as it
     * pushes nothing then; running, a pull takes what it asks, up to its rate. A pull still drew it (the self-check of
     * 2026-11-28).
     */
    static void batteryPulled(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TecBlocks.BATTERY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        BatteryBlockEntity battery = helper.getBlockEntity(pos, BatteryBlockEntity.class);
        battery.energy().set(1_000_000);
        helper.setBlock(pos.west(), Blocks.REDSTONE_BLOCK);
        EnergyHandler back = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), Direction.SOUTH);
        check(helper, back != null, "its back gives out");
        check(helper, pull(back, 1_000) == 0 && battery.energy().getAmountAsLong() == 1_000_000, "stopped, a pull at its back takes nothing");
        helper.setBlock(pos.west(), Blocks.AIR);
        check(helper, pull(back, 1_000) == 1_000 && battery.energy().getAmountAsLong() == 999_000, "running, a pull takes what it asks");
        check(helper, pull(back, 10_000) == BatteryBlockEntity.RATE - 1_000, "up to its rate a tick");
        helper.succeed();
    }

    private static int pull(EnergyHandler handler, int amount) {
        try (Transaction tx = Transaction.openRoot()) {
            int taken = handler.extract(amount, tx);
            tx.commit();
            return taken;
        }
    }

    /**
     * A Battery's output (its back) cabled into a Power Meter's in side, the meter's out side cabled round to the
     * battery's top, an input: nothing goes round - the meter passes a battery's push straight on, as a Utility Pole does,
     * and a battery takes none of its own. A Crusher put on the meter's line beyond is fed through it, measured, the
     * battery still taking nothing back. The meter kept the push for its next tick and handed it back into the battery's
     * input, every tick (the self-check of 2026-11-28).
     */
    static void meterRelay(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 1);
        helper.setBlock(at, TecBlocks.BATTERY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        BatteryBlockEntity battery = helper.getBlockEntity(at, BatteryBlockEntity.class);
        battery.energy().set(500_000_000);
        place(helper, at.south(), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        BlockPos meterAt = at.south(2);
        helper.setBlock(meterAt, TecBlocks.POWER_METER.get().defaultBlockState().setValue(PowerMeterBlock.FACING, Direction.SOUTH));
        PowerMeterBlockEntity meter = helper.getBlockEntity(meterAt, PowerMeterBlockEntity.class);
        // from its out side (south) up and back over to the battery's top
        for (BlockPos cable : List.of(new BlockPos(3, 1, 4), new BlockPos(3, 2, 4), new BlockPos(3, 3, 4), new BlockPos(3, 3, 3),
                new BlockPos(3, 3, 2), new BlockPos(3, 3, 1), new BlockPos(3, 2, 1))) {
            place(helper, cable, ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        }
        int[] tookBack = {0};
        helper.onEachTick(() -> tookBack[0] = Math.max(tookBack[0], battery.lastIn()));
        BlockPos crusherAt = new BlockPos(4, 3, 3);
        helper.runAfterDelay(30, () -> {
            check(helper, tookBack[0] == 0 && battery.lastOut() == 0, "nothing goes round: in " + tookBack[0] + ", out " + battery.lastOut());
            check(helper, battery.energy().getAmountAsLong() == 500_000_000 && meter.energyStored() == 0 && meter.lastTen() == 0,
                    "none moved: " + battery.energy().getAmountAsLong() + ", the meter holding " + meter.energyStored());
            helper.setBlock(crusherAt, ModBlocks.CRUSHER.get());
            helper.getBlockEntity(crusherAt, CrusherBlockEntity.class).energy().set(0);
        });
        helper.runAfterDelay(45, () -> {
            CrusherBlockEntity crusher = helper.getBlockEntity(crusherAt, CrusherBlockEntity.class);
            int fed = crusher.energyStored();
            check(helper, fed > 0, "the crusher beyond the meter is fed: " + fed);
            check(helper, tookBack[0] == 0, "and the battery still takes none of its own: " + tookBack[0]);
            check(helper, battery.energy().getAmountAsLong() == 500_000_000L - fed, "none made or lost: "
                    + (500_000_000L - battery.energy().getAmountAsLong()) + " out for " + fed);
            check(helper, meter.lastTen() > 0, "the meter measured it");
            helper.succeed();
        });
    }

    /**
     * A Pumpkin Carver with a gold gear shows 19 FE/t - 8 at x2.4, 19.2 - and over fifty working ticks pays 960, its
     * exact figure, a fraction carried from tick to tick: it paid 20 a tick, 1,000 (the self-check of 2026-11-28).
     */
    static void carverPays(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.PUMPKIN_CARVER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        PumpkinCarverBlockEntity carver = helper.getBlockEntity(pos, PumpkinCarverBlockEntity.class);
        carver.setItem(PumpkinCarverBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        carver.setItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN, 64));
        double exact = carver.energyPerTick();
        check(helper, Math.abs(exact - 19.2) < 1e-6 && carver.guiEnergyRate() == 19, "a gold gear's carver shows 19 FE/t, 19.2 exact: "
                + exact + ", " + carver.guiEnergyRate());
        helper.runAfterDelay(1, () -> {
            carver.energy().set(PumpkinCarverBlockEntity.CAPACITY);
            ServerLevel level = helper.getLevel();
            BlockState state = helper.getBlockState(pos);
            for (int t = 0; t < 50; t++) {
                PumpkinCarverBlockEntity.serverTick(level, helper.absolutePos(pos), state, carver);
                check(helper, carver.machineStatus() == TecStatus.RUNNING, "it works every tick: " + carver.machineStatus());
            }
            long paid = PumpkinCarverBlockEntity.CAPACITY - carver.energy().getAmountAsLong();
            check(helper, Math.abs(paid - 50 * exact) <= 1.0, "fifty working ticks pay " + 50 * exact + " FE, not " + paid);
            helper.succeed();
        });
    }

    /**
     * A Blast Furnace with its Iron Tap and Slag Notch set in their places and one brick taken out: its unbuilt status
     * says 31 of its 32 bricks laid, the outlets counted as the bricks they stand for. It counted firebricks alone, "29 of
     * 32" (the self-check of 2026-11-28).
     */
    static void outletsLaid(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        BlockPos front = new BlockPos(3, 1, 1);
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, front, TecBlocks.BLAST_FURNACE.get());
        BlockPos at = helper.absolutePos(front);
        Direction north = Direction.NORTH;
        BlockPos tap = BrickStructure.at(at, north, 1, FurnacePorts.OUTLET_LOW, 1);
        BlockPos notch = BrickStructure.at(at, north, -1, FurnacePorts.OUTLET_HIGH, 1);
        helper.getLevel().setBlockAndUpdate(tap, TecBlocks.IRON_TAP.get().defaultBlockState().setValue(FurnaceOutletBlock.FACING, Direction.EAST));
        helper.getLevel().setBlockAndUpdate(notch, TecBlocks.SLAG_NOTCH.get().defaultBlockState().setValue(FurnaceOutletBlock.FACING, Direction.WEST));
        List<BlockPos> bricks = BrickStructure.BLAST_FURNACE.bricks(at, north);
        BlockPos gap = bricks.stream().filter(brick -> !FurnacePorts.outletPlace(BrickStructure.BLAST_FURNACE, at, north, brick)).toList().getLast();
        helper.getLevel().setBlockAndUpdate(gap, Blocks.AIR.defaultBlockState());
        Component line = TecStatus.unbuilt(helper.getLevel(), at, TecLayout.BLAST_FURNACE);
        List<String> args = line != null && line.getContents() instanceof TranslatableContents t
                && t.getKey().equals("gui.nooktech.status.not_formed.detail.brick") ? Arrays.stream(t.getArgs()).map(String::valueOf).toList() : List.of();
        check(helper, args.equals(List.of(String.valueOf(gap.getX()), String.valueOf(gap.getY()), String.valueOf(gap.getZ()),
                String.valueOf(bricks.size() - 1), String.valueOf(bricks.size()))),
                "the brick taken out, " + (bricks.size() - 1) + " of " + bricks.size() + " laid, the outlets with them: " + args);
        helper.succeed();
    }

    /**
     * An Enchanter and an Enchantment Extractor each holding a liquid of #c:experience other than Nookworks' own (up to
     * 26.3 its flowing form; since 26.4, when a liquid is one fluid, ProbeLiquids' of "another mod"): a job paid, what is
     * left is still that liquid. A job turned it into Nookworks' (the self-check of 2026-11-28).
     */
    static void experienceKept(GameTestHelper helper) {
        Fluid other = ProbeLiquids.EXPERIENCE.get();
        check(helper, other != ExperienceFluids.SOURCE.get() && other.defaultFluidState().is(ExperienceFluids.EXPERIENCE),
                "a liquid of #c:experience that is not Nookworks' own");
        ServerLevel level = helper.getLevel();
        BlockPos enchanterAt = new BlockPos(1, 1, 3);
        helper.setBlock(enchanterAt, TecBlocks.ENCHANTER.get());
        EnchanterBlockEntity enchanter = helper.getBlockEntity(enchanterAt, EnchanterBlockEntity.class);
        enchanter.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.BOOK));
        enchanter.setItem(EnchanterBlockEntity.LAPIS, new ItemStack(Items.LAPIS_LAZULI, 3));
        Tanks.set((FluidStacksResourceHandler) enchanter.fluids(), other, EnchanterBlockEntity.TOP_COST + 1_000);
        BlockPos extractorAt = new BlockPos(5, 2, 3);
        helper.setBlock(extractorAt.below(), Blocks.CHEST);
        helper.setBlock(extractorAt, TecBlocks.ENCHANTMENT_EXTRACTOR.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        EnchantmentExtractorBlockEntity extractor = helper.getBlockEntity(extractorAt, EnchantmentExtractorBlockEntity.class);
        extractor.setItem(EnchantmentExtractorBlockEntity.BOOKS, new ItemStack(Items.BOOK));
        Tanks.set((FluidStacksResourceHandler) extractor.fluids(), other, 20_000);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 3);
        extractor.setItem(EnchantmentExtractorBlockEntity.INPUT, pick);
        extractor.choose(Enchantments.UNBREAKING);
        helper.runAfterDelay(1, () -> {
            BlockState enchanterState = helper.getBlockState(enchanterAt);
            BlockState extractorState = helper.getBlockState(extractorAt);
            for (int t = 0; t < 2 * EnchanterBlockEntity.WORK_TICKS + 20 && (enchanter.experience() > 1_000 || extractor.experience() == 20_000); t++) {
                enchanter.energy().set((int) enchanter.energy().getCapacityAsLong());
                extractor.energy().set((int) extractor.energy().getCapacityAsLong());
                EnchanterBlockEntity.serverTick(level, helper.absolutePos(enchanterAt), enchanterState, enchanter);
                EnchantmentExtractorBlockEntity.serverTick(level, helper.absolutePos(extractorAt), extractorState, extractor);
            }
            check(helper, enchanter.experience() == 1_000, "the Enchanter's job paid: " + enchanter.experience() + " mB left");
            check(helper, ((FluidStacksResourceHandler) enchanter.fluids()).getResource(0).getFluid() == other,
                    "what it has left is the liquid it held: " + ((FluidStacksResourceHandler) enchanter.fluids()).getResource(0));
            check(helper, extractor.experience() == 20_000 - EnchantmentExtractorBlockEntity.experience(6), "the Extractor's job paid: "
                    + extractor.experience() + " mB left");
            check(helper, ((FluidStacksResourceHandler) extractor.fluids()).getResource(0).getFluid() == other,
                    "the Extractor's, the liquid it held: " + ((FluidStacksResourceHandler) extractor.fluids()).getResource(0));
            helper.succeed();
        });
    }
}

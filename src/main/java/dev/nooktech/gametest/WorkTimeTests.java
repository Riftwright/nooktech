package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.testAlone;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.carving.PumpkinCarverBlockEntity;
import dev.nooktech.centrifuge.CentrifugeBlockEntity;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.deck.TapeDeckBlockEntity;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.dye.DyeWorksBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.fishing.FishingMachineBlockEntity;
import dev.nooktech.kinetic.Motors;
import dev.nooktech.loom.BannerDesign;
import dev.nooktech.loom.PoweredLoomBlockEntity;
import dev.nooktech.machine.SoulStirring;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.pump.PumpInfo;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nooktech.smithing.PoweredSmithingTableBlockEntity;
import dev.nooktech.steel.ArcFurnaceBlockEntity;
import dev.nooktech.steel.ConverterBlockEntity;
import dev.nooktech.steel.LimeKilnBlockEntity;
import dev.nooktech.steel.SinterMachineBlockEntity;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nooktech.woodcutting.WoodcutterBlockEntity;
import dev.nookworks.NookworksConfig;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.WaterPumpBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.mercury.StirringTankBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Nookworks' workTime setting where it leaves a job a fraction of a tick: the job takes whole ticks, and its power is
 * shared among them, so that it costs what it does at 1.0 (Nookworks' MachineTuning#workEnergyExact(int, int), its
 * evening; Codex's review of 2026-12-26, NW-11, which names the add-on's machines as working time and power out apart).
 * Each test in a batch of its own, the setting put back however it ends. What is no job follows the setting not at
 * all: a Tape Deck's song.
 */
final class WorkTimeTests {
    /**
     * Work times that leave a job a fraction of a tick, rounded down or up, and that leave it whole. 0.137 leaves every
     * job here one - those of a hundred, two hundred and four hundred ticks too, which the others make whole ticks of.
     */
    private static final double[] TIMES = {0.11, 0.12, 0.13, 0.137, 0.33, 0.7, 1.0, 1.6, 2.45, 7.3};

    static void register() {
        testAlone("work_time_a_job_of_each_machine_costs_the_same_however_its_ticks_round", 40, WorkTimeTests::figures);
        testAlone("work_time_a_pumpkin_carver_pays_a_pumpkins_power_geared_or_not", 40, WorkTimeTests::carverPays);
        testAlone("work_time_a_stirring_tanks_soul_sand_costs_its_power", 200, WorkTimeTests::soulSandCosts);
        testAlone("work_time_a_motors_and_a_water_pumps_tick_is_reckoned_as_they_pay_it", 40, WorkTimeTests::nookworksOwn);
        testAlone("work_time_a_tape_decks_song_costs_the_same_at_any_work_time", 60, WorkTimeTests::tapeDeck);
    }

    /** The setting at {@code time} until the test ends. */
    private static void workTime(GameTestHelper helper, double time) {
        double was = NookworksConfig.MACHINE_TIME.get();
        TecGameTests.afterTest(helper, () -> NookworksConfig.MACHINE_TIME.set(was));
        NookworksConfig.MACHINE_TIME.set(time);
    }

    private static <T extends BlockEntity> T set(GameTestHelper helper, BlockPos pos, Block block, Class<T> type) {
        helper.setBlock(pos, block);
        return helper.getBlockEntity(pos, type);
    }

    /**
     * {@code name}'s job - what a working tick draws, times the ticks the job takes at no gear - costs at every work time
     * what it costs at 1.0; and at one of them at least its tick is not the setting's share alone, its ticks having
     * rounded - or this held nothing of it. The setting is left at 1.0.
     */
    private static void same(GameTestHelper helper, String name, DoubleSupplier perTick, IntSupplier ticks) {
        NookworksConfig.MACHINE_TIME.set(1.0);
        double tick = perTick.getAsDouble();
        double due = tick * ticks.getAsInt();
        check(helper, due > 0, name + " has a job's power to hold the others against: " + due);
        boolean rounded = false;
        for (double time : TIMES) {
            NookworksConfig.MACHINE_TIME.set(time);
            double cost = perTick.getAsDouble() * ticks.getAsInt();
            check(helper, Math.abs(cost - due) <= 1e-6 * due, name + "'s job at a work time of " + time + " costs " + cost + " FE over its "
                    + ticks.getAsInt() + " ticks, not the " + due + " it costs at 1.0");
            rounded |= Math.abs(perTick.getAsDouble() * time - tick) > 1e-6 * tick;
        }
        NookworksConfig.MACHINE_TIME.set(1.0);
        check(helper, rounded, "a work time here leaves " + name + "'s job a fraction of a tick");
    }

    /**
     * Every machine of the add-on's that works a job out in ticks: its job costs the same at work times that leave it a
     * fraction of a tick - each has one here, {@link #same} sees to it - and at those that leave it whole. The jobs whose
     * length is not the machine's one figure are among them (a Centrifuge's velarium run, a rod with Lure in the Fishing
     * Machine, a Powered Loom's design of two layers, an Arc Furnace melting stone), and so are a geared machine and the
     * machines at a power setting: those that carry the fraction (the Arc Furnace) and those of whole ticks (the Auto
     * Brewer, Dye Works, Tar Still - a Dye Works' thirteen at x8).
     */
    static void figures(GameTestHelper helper) {
        workTime(helper, 1.0);
        BlockPos pos = new BlockPos(3, 2, 3);
        AutoBrewerBlockEntity brewer = set(helper, pos, TecBlocks.AUTO_BREWER.get(), AutoBrewerBlockEntity.class);
        same(helper, "the Auto Brewer", brewer::energyPerTick, brewer::ticksPerBrew);
        brewer.setPowerStep(4);
        check(helper, brewer.ticksPerBrew() == AutoBrewerBlockEntity.BREW_TICKS / 16, "at x16 a brew is a sixteenth: " + brewer.ticksPerBrew());
        same(helper, "an Auto Brewer at x16", brewer::energyPerTick, brewer::ticksPerBrew);
        PumpkinCarverBlockEntity carver = set(helper, pos, TecBlocks.PUMPKIN_CARVER.get(), PumpkinCarverBlockEntity.class);
        same(helper, "the Pumpkin Carver", carver::energyPerTick, PumpkinCarverBlockEntity::job);
        carver.setItem(PumpkinCarverBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        same(helper, "a Pumpkin Carver with a gold gear", carver::energyPerTick, PumpkinCarverBlockEntity::job);
        CentrifugeBlockEntity centrifuge = set(helper, pos, TecBlocks.CENTRIFUGE.get(), CentrifugeBlockEntity.class);
        same(helper, "the Centrifuge", centrifuge::energyPerTick, () -> CentrifugeBlockEntity.job(centrifuge.spinning()));
        centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(TecItems.SLAG.get()));
        check(helper, centrifuge.spinning() != null && centrifuge.spinning().velariumRun(), "Slag in it is a velarium run");
        same(helper, "the Centrifuge's velarium run", centrifuge::energyPerTick, () -> CentrifugeBlockEntity.job(centrifuge.spinning()));
        AutoCrafterBlockEntity crafter = set(helper, pos, TecBlocks.AUTO_CRAFTER.get(), AutoCrafterBlockEntity.class);
        same(helper, "the Auto Crafter", crafter::energyPerTick, AutoCrafterBlockEntity::job);
        WireDrawerBlockEntity drawer = set(helper, pos, TecBlocks.WIRE_DRAWER.get(), WireDrawerBlockEntity.class);
        same(helper, "the Wire Drawer", drawer::energyPerTick, WireDrawerBlockEntity::job);
        DyeWorksBlockEntity dye = set(helper, pos, TecBlocks.DYE_WORKS.get(), DyeWorksBlockEntity.class);
        same(helper, "the Dye Works", dye::energyPerTick, dye::job);
        for (int step = 1; step < 5; step++) {
            dye.setPowerStep(step);
            same(helper, "a Dye Works at power step " + step, dye::energyPerTick, dye::job);
        }
        check(helper, dye.job() == 6, "at x16 its hundred ticks are six: " + dye.job());
        dye.setPowerStep(3);
        check(helper, dye.job() == 13, "and at x8 thirteen: " + dye.job());
        NookworksConfig.MACHINE_TIME.set(0.5);
        check(helper, dye.job() == 7 && Math.abs(dye.energyPerTick() * 7 - 13 * DyeWorksBlockEntity.FE_PER_TICK * 12.8) < 1e-6,
                "at half the time those are seven, for the thirteen's power: " + dye.job() + " at " + dye.energyPerTick() + " FE");
        NookworksConfig.MACHINE_TIME.set(1.0);
        EnchanterBlockEntity enchanter = set(helper, pos, TecBlocks.ENCHANTER.get(), EnchanterBlockEntity.class);
        same(helper, "the Enchanter", enchanter::energyPerTick, enchanter::ticksPerJob);
        EnchantmentExtractorBlockEntity extractor = set(helper, pos, TecBlocks.ENCHANTMENT_EXTRACTOR.get(), EnchantmentExtractorBlockEntity.class);
        same(helper, "the Enchantment Extractor", extractor::energyPerTick, extractor::ticksPerJob);
        FishingMachineBlockEntity fishing = set(helper, pos, TecBlocks.FISHING_MACHINE.get(), FishingMachineBlockEntity.class);
        same(helper, "the Fishing Machine", fishing::energyPerTick, fishing::ticksPerCatch);
        int bare = fishing.ticksPerCatch();
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        rod.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LURE), 3);
        fishing.setItem(FishingMachineBlockEntity.ROD, rod);
        check(helper, fishing.ticksPerCatch() < bare, "a rod with Lure in it bites sooner: " + fishing.ticksPerCatch() + " ticks for " + bare);
        same(helper, "a Fishing Machine with Lure on its rod", fishing::energyPerTick, fishing::ticksPerCatch);
        PoweredLoomBlockEntity loom = set(helper, pos, TecBlocks.POWERED_LOOM.get(), PoweredLoomBlockEntity.class);
        same(helper, "the Powered Loom", loom::energyPerTick, loom::job);
        int layer = loom.job();
        loom.setDesign(BannerDesign.EMPTY.added(new BannerDesign.Layer(Identifier.withDefaultNamespace("stripe_bottom"), DyeColor.RED))
                .added(new BannerDesign.Layer(Identifier.withDefaultNamespace("border"), DyeColor.BLUE)));
        check(helper, loom.job() == 2 * layer, "a design of two layers is two layers' weaving: " + loom.job() + " ticks for " + layer);
        same(helper, "a Powered Loom weaving two layers", loom::energyPerTick, loom::job);
        ElectricSifterBlockEntity sifter = set(helper, pos, TecBlocks.ELECTRIC_SIFTER.get(), ElectricSifterBlockEntity.class);
        same(helper, "the Electric Sifter", sifter::energyPerTick, ElectricSifterBlockEntity::job);
        PoweredSmithingTableBlockEntity smithing = set(helper, pos, TecBlocks.POWERED_SMITHING_TABLE.get(), PoweredSmithingTableBlockEntity.class);
        same(helper, "the Powered Smithing Table", smithing::energyPerTick, PoweredSmithingTableBlockEntity::job);
        ArcFurnaceBlockEntity arc = set(helper, pos, TecBlocks.ARC_FURNACE.get(), ArcFurnaceBlockEntity.class);
        same(helper, "the Arc Furnace", arc::energyPerTick, arc::job);
        int steel = arc.job();
        arc.setItem(ArcFurnaceBlockEntity.INPUT, new ItemStack(Items.COBBLESTONE));
        check(helper, arc.job() > steel, "Cobblestone in it is a melting, longer than a steel: " + arc.job() + " ticks for " + steel);
        same(helper, "an Arc Furnace melting stone", arc::energyPerTick, arc::job);
        arc.setItem(ArcFurnaceBlockEntity.INPUT, ItemStack.EMPTY);
        arc.setPowerStep(2);
        check(helper, arc.factor().energy() > 1, "its power setting up, it draws more: " + arc.factor().energy());
        same(helper, "an Arc Furnace at a higher power setting", arc::energyPerTick, arc::job);
        ConverterBlockEntity converter = set(helper, pos, TecBlocks.CONVERTER.get(), ConverterBlockEntity.class);
        same(helper, "the Converter", converter::energyPerTick, converter::job);
        LimeKilnBlockEntity kiln = set(helper, pos, TecBlocks.LIME_KILN.get(), LimeKilnBlockEntity.class);
        same(helper, "the Lime Kiln", kiln::energyPerTick, kiln::job);
        SinterMachineBlockEntity sinter = set(helper, pos, TecBlocks.SINTER_MACHINE.get(), SinterMachineBlockEntity.class);
        same(helper, "the Sinter Machine", sinter::energyPerTick, sinter::job);
        TarStillBlockEntity still = set(helper, pos, TecBlocks.TAR_STILL.get(), TarStillBlockEntity.class);
        same(helper, "the Tar Still", still::energyPerTick, still::job);
        still.setPowerStep(3);
        check(helper, still.job() == 13, "at x8 its hundred ticks are thirteen: " + still.job());
        same(helper, "a Tar Still at x8", still::energyPerTick, still::job);
        WoodcutterBlockEntity cutter = set(helper, pos, TecBlocks.WOODCUTTER.get(), WoodcutterBlockEntity.class);
        same(helper, "the Woodcutter", cutter::energyPerTick, WoodcutterBlockEntity::job);
        helper.setBlock(pos, Blocks.AIR);
        helper.succeed();
    }

    /**
     * A pumpkin's forty ticks are five at 0.13 of the time, not 5.2. Over fifty working ticks a Pumpkin Carver carves ten
     * and pays ten pumpkins' power, 3,200 FE, as at 1.0 - it paid 3,077, each tick a fraction of the setting alone; with a
     * gold gear, twice as fast at 2.4 times the power, twenty for 7,680.
     */
    static void carverPays(GameTestHelper helper) {
        workTime(helper, 0.13);
        check(helper, PumpkinCarverBlockEntity.job() == 5, "a pumpkin's forty ticks are five at 0.13 of the time: " + PumpkinCarverBlockEntity.job());
        BlockPos plain = new BlockPos(1, 2, 2);
        BlockPos geared = new BlockPos(4, 2, 2);
        PumpkinCarverBlockEntity[] carvers = {carver(helper, plain, null), carver(helper, geared, ModItems.GOLD_SORTER_GEAR.get())};
        helper.runAfterDelay(1, () -> {
            long[] paid = new long[2];
            int[] carved = new int[2];
            for (int i = 0; i < 2; i++) {
                PumpkinCarverBlockEntity carver = carvers[i];
                BlockPos pos = i == 0 ? plain : geared;
                carver.energy().set(PumpkinCarverBlockEntity.CAPACITY);
                ServerLevel level = helper.getLevel();
                BlockState state = helper.getBlockState(pos);
                for (int t = 0; t < 50; t++) {
                    PumpkinCarverBlockEntity.serverTick(level, helper.absolutePos(pos), state, carver);
                    check(helper, carver.machineStatus() == TecStatus.RUNNING, "it works every tick: " + carver.machineStatus());
                }
                paid[i] = PumpkinCarverBlockEntity.CAPACITY - carver.energy().getAmountAsLong();
                carved[i] = 64 - carver.getItem(PumpkinCarverBlockEntity.INPUT).getCount();
            }
            int pumpkin = PumpkinCarverBlockEntity.FE_PER_TICK * PumpkinCarverBlockEntity.TICKS_PER_PUMPKIN;
            check(helper, carved[0] == 10 && Math.abs(paid[0] - 10L * pumpkin) <= 1, "fifty ticks carve ten pumpkins for ten pumpkins' power, "
                    + 10 * pumpkin + " FE: " + carved[0] + " for " + paid[0]);
            check(helper, carved[1] == 20 && Math.abs(paid[1] - 20 * pumpkin * 2.4 / 2) <= 1, "a gold gear's fifty carve twenty for "
                    + 20 * pumpkin * 2.4 / 2 + " FE: " + carved[1] + " for " + paid[1]);
            helper.succeed();
        });
    }

    /** A Pumpkin Carver over a chest with a stack of pumpkins in, {@code gear} fitted (or none), no power in it yet. */
    private static PumpkinCarverBlockEntity carver(GameTestHelper helper, BlockPos pos, Item gear) {
        helper.setBlock(pos.below(), Blocks.CHEST);
        PumpkinCarverBlockEntity carver = set(helper, pos, TecBlocks.PUMPKIN_CARVER.get(), PumpkinCarverBlockEntity.class);
        if (gear != null) {
            carver.setItem(PumpkinCarverBlockEntity.GEAR, new ItemStack(gear));
        }
        carver.setItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN, 64));
        return carver;
    }

    /**
     * The add-on's own job in Nookworks' Stirring Tank - sand into soul sand - at 0.13 of the time: its eighty ticks are
     * ten, not 10.4, and two blocks stirred cost two jobs' power, 3,200 FE, as Nookworks' own jobs in it do; they cost
     * 3,077.
     */
    static void soulSandCosts(GameTestHelper helper) {
        workTime(helper, 0.13);
        check(helper, MachineTuning.time(StirringTankBlockEntity.TICKS) == 10, "a job's eighty ticks are ten at 0.13 of the time");
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        StirringTankBlockEntity tank = set(helper, pos, ModBlocks.STIRRING_TANK.get(), StirringTankBlockEntity.class);
        int full = 10_000;
        tank.energy().set(full);
        tank.setItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.SAND, 2));
        ResourceHandler<FluidResource> side = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.NORTH);
        Move.insert(side, FluidResource.of(TecFluids.CREOSOTE_OIL.get()), 2 * SoulStirring.CREOSOTE_PER_BLOCK);
        Move.insert(side, FluidResource.of(ExperienceFluids.SOURCE.get()), 2 * SoulStirring.EXPERIENCE_PER_BLOCK);
        long[] paid = new long[1];
        helper.onEachTick(() -> {
            paid[0] += full - tank.energyStored(); // what it paid since it was last filled
            tank.energy().set(full);
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.SOUL_SAND) == 2 && tank.getItem(StirringTankBlockEntity.INPUT).isEmpty(),
                    "both blocks of sand stirred into soul sand: " + countIn(chest, Items.SOUL_SAND));
            long spent = paid[0] + full - tank.energyStored();
            long due = 2L * StirringTankBlockEntity.FE_PER_TICK * StirringTankBlockEntity.TICKS;
            check(helper, Math.abs(spent - due) <= 1, "two jobs cost two jobs' power, " + due + " FE: " + spent);
        });
    }

    /**
     * Nookworks' own, as the add-on reckons them. At a third of the time a Motor's turn of ten ticks is three, not 3.3,
     * and a tick of it 67 FE: a Motor holding 64 cannot pay it and is not trying to turn - reckoned at 61, it was. At
     * 0.12 a Water Pump's bucket of twenty ticks is two, not 2.4, each 100 FE: its screen here says so, not 83.
     */
    static void nookworksOwn(GameTestHelper helper) {
        workTime(helper, 0.33);
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.EAST));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        double tick = MachineTuning.workEnergyExact(MotorBlockEntity.FE_PER_TICK, MotorBlockEntity.TICKS_PER_TURN);
        check(helper, MachineTuning.time(MotorBlockEntity.TICKS_PER_TURN) == 3 && Math.ceil(tick) == 67
                && Math.ceil(MachineTuning.workEnergyExact(MotorBlockEntity.FE_PER_TICK)) == 61,
                "a turn's ten ticks are three at a third of the time, each 67 FE where the setting alone gives 61: " + tick);
        motor.energy().set(64);
        check(helper, !Motors.active(motor), "with 64 FE, short of a tick of its turn, it is not trying to turn");
        motor.energy().set(67);
        check(helper, Motors.active(motor), "with 67 it is");
        // its screen's two figures: what it pays, by both settings and through its gear's energy
        check(helper, Math.abs(Motors.workDraw(1.0) - tick) < 1e-9 && Motors.idleDraw(1.0) == MotorBlockEntity.IDLE_FE_PER_TICK,
                "its screen says the tick of its turn it pays, and its idle by energyUse alone: " + Motors.workDraw(1.0) + ", " + Motors.idleDraw(1.0));
        double use = NookworksConfig.MACHINE_ENERGY.get();
        TecGameTests.afterTest(helper, () -> NookworksConfig.MACHINE_ENERGY.set(use));
        NookworksConfig.MACHINE_ENERGY.set(2.0);
        check(helper, Math.abs(Motors.workDraw(1.5) - 3.0 * tick) < 1e-9 && Math.abs(Motors.idleDraw(1.5) - 3.0 * MotorBlockEntity.IDLE_FE_PER_TICK) < 1e-9,
                "at twice the energyUse, through a gear of one and a half, three times each: " + Motors.workDraw(1.5) + ", " + Motors.idleDraw(1.5));
        NookworksConfig.MACHINE_ENERGY.set(use);
        NookworksConfig.MACHINE_TIME.set(1.0);
        check(helper, Motors.workDraw(1.0) == MotorBlockEntity.FE_PER_TICK && Motors.idleDraw(1.0) == MotorBlockEntity.IDLE_FE_PER_TICK,
                "and at the settings as made, Nookworks' own 20 and 2: " + Motors.workDraw(1.0) + ", " + Motors.idleDraw(1.0));
        helper.setBlock(pos, Blocks.AIR);

        NookworksConfig.MACHINE_TIME.set(0.12);
        WaterPumpBlockEntity pump = set(helper, pos, ModBlocks.WATER_PUMP.get(), WaterPumpBlockEntity.class);
        int shown = new PumpInfo(pump).guiEnergyRate();
        check(helper, MachineTuning.time(WaterPumpBlockEntity.TICKS) == 2 && shown == 100
                && shown * MachineTuning.time(WaterPumpBlockEntity.TICKS) == WaterPumpBlockEntity.FE_PER_TICK * WaterPumpBlockEntity.TICKS,
                "a bucket's twenty ticks are two at 0.12 of the time, and its screen shows the 100 FE each costs: " + shown);
        helper.succeed();
    }

    /**
     * A song is as long at any work time, and so is its power: a playing Tape Deck draws its 5 FE a tick at a quarter of
     * the time and at four times it. It drew 20 and 2, its tick a job's share of the setting.
     */
    static void tapeDeck(GameTestHelper helper) {
        workTime(helper, 4.0);
        check(helper, TapeDeckBlockEntity.cost() == TapeDeckBlockEntity.FE_PER_TICK, "at four times the time a playing tick is its 5 FE: " + TapeDeckBlockEntity.cost());
        NookworksConfig.MACHINE_TIME.set(0.25);
        check(helper, TapeDeckBlockEntity.cost() == TapeDeckBlockEntity.FE_PER_TICK, "and at a quarter of it: " + TapeDeckBlockEntity.cost());
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, TecBlocks.TAPE_DECK.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        TapeDeckBlockEntity deck = helper.getBlockEntity(pos, TapeDeckBlockEntity.class);
        deck.energy().set(TapeDeckBlockEntity.CAPACITY);
        deck.setItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_CAT));
        check(helper, deck.play(helper.getLevel(), Items.MUSIC_DISC_CAT), "its disc plays");
        long before = deck.energyStored();
        helper.runAfterDelay(20, () -> {
            long used = before - deck.energyStored();
            check(helper, deck.playing() && used >= 18 * TapeDeckBlockEntity.FE_PER_TICK && used <= 21 * TapeDeckBlockEntity.FE_PER_TICK,
                    "twenty ticks of the song for twenty ticks' power, " + 20 * TapeDeckBlockEntity.FE_PER_TICK + " FE: " + used);
            helper.succeed();
        });
    }
}

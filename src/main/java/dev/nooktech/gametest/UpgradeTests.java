package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.client.UpgradeTooltips;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.machine.SlotRules;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.Electrode;
import dev.nooktech.upgrade.GeneratorFuel;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nooktech.upgrade.UpgradeSlot;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.experience.RepairBoxBlockEntity;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.DieselGeneratorBlockEntity;
import dev.nookworks.machine.ElectricFurnaceBlockEntity;
import dev.nookworks.machine.ElectrolyticCellBlockEntity;
import dev.nookworks.machine.GeneratorBlockEntity;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineMenu;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.mercury.DistillerBlockEntity;
import dev.nookworks.mercury.RetortBlockEntity;
import dev.nookworks.poster.PrintingPressBlockEntity;
import dev.nookworks.recycling.RecyclerBlock;
import dev.nookworks.recycling.RecyclerBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Nookworks' machines with the add-on: a gear, the power setting, an electrode; the slot in their screens, shift-clicks
 * into and out of it, where it stands; the part coming back however the machine goes (and not when a blast leaves it
 * standing); electrodes kept from being mended. The add-on's own: gears only where gears make sense - the Auto Brewer's
 * power setting, a gear left in a machine that takes none given back.
 */
final class UpgradeTests {
    static void register() {
        test("a_velarium_gear_has_a_crusher_work_sixteen_times_as_fast", 40, UpgradeTests::gearedCrusher);
        test("a_gear_has_a_generator_make_more_and_burn_its_fuel_faster", 500, UpgradeTests::gearedGenerator);
        test("a_gear_has_a_diesel_generator_make_more_and_burn_its_fuel_faster", 200, UpgradeTests::gearedDiesel);
        test("a_gear_changed_under_a_burning_diesel_keeps_its_fuels_worth", 200, UpgradeTests::dieselRegeared);
        test("a_gear_taken_from_a_burning_diesel_loses_no_fuel", 200, UpgradeTests::dieselUngeared);
        test("a_geared_generator_reloaded_keeps_its_fire", 200, UpgradeTests::gearedGeneratorReloaded);
        test("a_velarium_geared_generator_sends_past_its_plain_limit_to_one_receiver", 20, UpgradeTests::gearedGeneratorSends);
        test("a_velarium_geared_diesel_sends_past_its_plain_limit_to_one_receiver", 20, UpgradeTests::gearedDieselSends);
        test("a_geared_diesel_reloaded_keeps_its_gulp", 20, UpgradeTests::dieselReloaded);
        test("upgrades_scale_a_jobs_length_and_power", UpgradeTests::scaledFigures);
        test("the_power_setting_speeds_the_electric_furnace", 60, UpgradeTests::furnaceSetting);
        test("the_power_setting_changed_mid_job_keeps_its_share_of_the_work", 120, UpgradeTests::powerMidJob);
        test("a_gear_changed_mid_job_keeps_its_share_of_the_work", 120, UpgradeTests::gearMidJob);
        test("the_power_setting_speeds_the_sealed_retort_and_the_vacuum_distiller", 60, UpgradeTests::mercurySetting);
        test("an_electrode_wears_a_point_each_electrolysis", 200, UpgradeTests::electrodeWears);
        test("a_machine_screen_gets_the_upgrade_slot", UpgradeTests::menuSlot);
        test("a_broken_machine_gives_its_gear_back_once", UpgradeTests::gearBack);
        test("a_machine_broken_with_no_drops_gives_its_gear_back", UpgradeTests::gearBackWithoutDrops);
        test("a_recycler_broken_at_its_intake_gives_its_gear_back", UpgradeTests::recyclerIntake);
        test("a_blast_that_breaks_nothing_leaves_the_gear_fitted", UpgradeTests::blastKeeps);
        test("a_blast_that_takes_the_machine_gives_its_gear_back_once", UpgradeTests::blastTakes);
        test("shift_clicking_gears_fits_one_and_leaves_the_rest", UpgradeTests::shiftClickIn);
        test("a_gear_shift_clicked_out_of_a_machine_goes_to_the_inventory", UpgradeTests::shiftClickOut);
        test("the_fittings_stand_clear_of_their_screens_slots_and_gauges", UpgradeTests::fittingsClear);
        test("with_upgrades_off_a_fitted_gear_is_handed_back", UpgradeTests::handedBack);
        test("electrodes_are_not_mended", UpgradeTests::notMended);
        test("sorter_gears_are_named_speed_gears", UpgradeTests::gearNames);
        test("the_auto_brewer_has_a_power_setting_and_no_machine_of_the_add_on_but_the_sifter_a_gear", UpgradeTests::brewerSetting);
        test("a_gear_left_in_a_machine_that_takes_none_is_given_back", 40, UpgradeTests::retiredGears);
        test("a_part_in_hand_clicked_on_a_machine_opens_its_screen_and_is_not_fitted", UpgradeTests::partInHand);
        test("the_upgrade_tooltips_say_a_jobs_cost_and_the_hoppers_reach", UpgradeTests::tooltipFigures);
    }

    private static CrusherBlockEntity crusher(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CRUSHER.get());
        CrusherBlockEntity crusher = helper.getBlockEntity(pos, CrusherBlockEntity.class);
        crusher.energy().set((int) crusher.energy().getCapacityAsLong());
        return crusher;
    }

    private static ItemStack fit(BlockEntity machine, Item part) {
        machine.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(part));
        return machine.getData(TecAttachments.UPGRADES.get()).part();
    }

    private static ItemStack fitted(BlockEntity machine) {
        var upgrades = machine.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        return upgrades == null ? ItemStack.EMPTY : upgrades.part();
    }

    /**
     * A diamond gear (x4) in a Generator: a coal makes four times the power a tick and burns 4.4 times as fast, the
     * generators' own fuel table (Upgrades.GENERATOR_FUEL) - 1,600 ticks / 4.4 = 364 ticks of 160 FE, 91 % of the 64,000 FE
     * ungeared it makes at 40 FE a tick for 1,600.
     */
    static void gearedGenerator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.GENERATOR.get());
        GeneratorBlockEntity gen = helper.getBlockEntity(pos, GeneratorBlockEntity.class);
        gen.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, Upgrades.kindOf(gen) == Upgrades.Kind.GEAR, "a Generator takes a gear");
        gen.setItem(0, new ItemStack(Items.COAL));
        helper.runAfterDelay(100, () -> {
            check(helper, gen.energyStored() == 99 * 160 || gen.energyStored() == 100 * 160, "160 FE a tick: " + gen.energyStored());
            int total;
            try {
                java.lang.reflect.Field field = GeneratorBlockEntity.class.getDeclaredField("burnTotal");
                field.setAccessible(true);
                total = field.getInt(gen);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            check(helper, total == 364, "a coal burns 1,600 / 4.4 ticks: " + total);
            helper.succeed();
        });
    }

    /**
     * A geared Generator's fire, saved and loaded again (a chunk unloaded, the game quit), burns on as long as it would
     * have: the gear it was lit under is saved with it (GeneratorMixin), so its first tick back does not rescale it as a
     * fire lit plain (that kept a twentieth of a velarium-geared fire).
     */
    static void gearedGeneratorReloaded(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.GENERATOR.get());
        GeneratorBlockEntity gen = helper.getBlockEntity(pos, GeneratorBlockEntity.class);
        gen.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        gen.setItem(0, new ItemStack(Items.COAL_BLOCK));
        helper.runAfterDelay(20, () -> {
            var registries = helper.getLevel().registryAccess();
            int before = burnTime(gen);
            net.minecraft.nbt.CompoundTag saved = gen.saveWithoutMetadata(registries);
            helper.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
            helper.setBlock(pos, ModBlocks.GENERATOR.get());
            GeneratorBlockEntity again = helper.getBlockEntity(pos, GeneratorBlockEntity.class);
            again.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                    net.minecraft.util.ProblemReporter.DISCARDING, registries, saved));
            helper.runAfterDelay(2, () -> {
                int after = burnTime(again);
                check(helper, before > 100 && after >= before - 4, "its fire burns on: " + before + " ticks, then " + after);
                helper.succeed();
            });
        });
    }

    /**
     * A velarium-geared Generator beside one Battery sends it what the gear lets it (up to sixteen times its plain 200 FE
     * a tick; the Battery takes 4,000): its bare store gave 200 a call and Nookworks' share asks a lone receiver twice,
     * so its 640 FE a tick stopped at 400 (found filming the 2026-11-01 video). Its store filled first, no fuel needed.
     */
    static void gearedGeneratorSends(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.GENERATOR.get());
        GeneratorBlockEntity gen = helper.getBlockEntity(pos, GeneratorBlockEntity.class);
        gen.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        gen.energy().set((int) gen.energy().getCapacityAsLong());
        helper.setBlock(pos.east(), TecBlocks.BATTERY.get());
        BatteryBlockEntity battery = helper.getBlockEntity(pos.east(), BatteryBlockEntity.class);
        helper.runAfterDelay(5, () -> {
            check(helper, battery.lastIn() == 3200, "16 x 200 FE a tick into the battery: " + battery.lastIn());
            helper.succeed();
        });
    }

    /** The same for a Diesel Generator: past its plain 2 x 1,200 FE a tick, up to the Battery's 4,000. */
    static void gearedDieselSends(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.DIESEL_GENERATOR.get());
        DieselGeneratorBlockEntity gen = helper.getBlockEntity(pos, DieselGeneratorBlockEntity.class);
        gen.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        gen.energy().set((int) gen.energy().getCapacityAsLong());
        helper.setBlock(pos.east(), TecBlocks.BATTERY.get());
        BatteryBlockEntity battery = helper.getBlockEntity(pos.east(), BatteryBlockEntity.class);
        helper.runAfterDelay(5, () -> {
            check(helper, battery.lastIn() == 4000, "the battery's 4,000 FE a tick: " + battery.lastIn());
            helper.succeed();
        });
    }

    private static int burnTime(GeneratorBlockEntity gen) {
        try {
            java.lang.reflect.Field field = GeneratorBlockEntity.class.getDeclaredField("burnTime");
            field.setAccessible(true);
            return field.getInt(gen);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * A diamond gear in a Diesel Generator: 960 FE a tick (four times 240), its fuel going 4.4 times as fast - about 0.83
     * mB a tick where ungeared it burns 0.19 - and the time its fuel lasts told so, on its screen and in Jade, as the
     * machine it is read as (it said the plain time, 4.4 times too long).
     */
    static void gearedDiesel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.DIESEL_GENERATOR.get());
        DieselGeneratorBlockEntity gen = helper.getBlockEntity(pos, DieselGeneratorBlockEntity.class);
        gen.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        gen.setItem(0, new ItemStack(ModOil.BIODIESEL_BUCKET.get()));
        helper.runAfterDelay(100, () -> {
            int made = gen.energyStored();
            int ticks = made / 960;
            int used = 1000 - gen.fuelStored();
            check(helper, made > 0 && made % 960 == 0, "960 FE a tick: " + made);
            check(helper, used >= ticks * 0.7 && used <= ticks * 0.83 + 15, "about 0.83 mB a tick: " + used + " mB in " + ticks + " ticks");
            int plain = gen.ticksLeft();
            int[] geared = new int[1];
            Object[] status = new Object[1];
            MachineContext.run(gen, () -> {
                geared[0] = gen.ticksLeft();
                status[0] = gen.status().getContents() instanceof TranslatableContents t ? t.getArgs()[1] : null;
            });
            double ratio = plain / (double) geared[0];
            check(helper, ratio >= 3.9 && ratio <= 4.5, "its fuel lasts 4.4 times shorter geared: " + plain + " ticks plain, " + geared[0] + " geared");
            check(helper, Integer.valueOf(geared[0] / 20).equals(status[0]), "and its status says the geared seconds: " + status[0]);
            helper.succeed();
        });
    }

    /**
     * A velarium gear fitted under a burning Diesel Generator: what it took in plain burns at the gear's rate, its worth
     * kept - it burned as long as it would have plain, at sixteen times the power (some 300,000 FE of fifteen mB). Made
     * by the end, then, is never more than the fuel gone is worth plain, a tick's 3,840 of slack.
     */
    static void dieselRegeared(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.DIESEL_GENERATOR.get());
        DieselGeneratorBlockEntity gen = helper.getBlockEntity(pos, DieselGeneratorBlockEntity.class);
        gen.setItem(0, new ItemStack(ModOil.BIODIESEL_BUCKET.get()));
        helper.runAfterDelay(2, () -> fit(gen, ModItems.VELARIUM_SORTER_GEAR.get()));
        helper.runAfterDelay(100, () -> {
            int made = gen.energyStored();
            long worth = (long) (1000 - gen.fuelStored()) * DieselGeneratorBlockEntity.FE_PER_MB;
            check(helper, made > 0 && made <= worth + 3_840, "no more made than the fuel gone is worth: " + made + " FE of " + worth);
            helper.succeed();
        });
    }

    /**
     * A velarium gear taken out of a burning Diesel Generator: what it took in under the gear burns on plain, worth
     * what it was - the fuel in its tank and burning, and what it has made since, together worth the same as when the
     * gear came out (burned plain, a gulp taken in geared gave a twentieth of its fuel's worth).
     */
    static void dieselUngeared(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.DIESEL_GENERATOR.get());
        DieselGeneratorBlockEntity gen = helper.getBlockEntity(pos, DieselGeneratorBlockEntity.class);
        fit(gen, ModItems.VELARIUM_SORTER_GEAR.get());
        gen.setItem(0, new ItemStack(ModOil.BIODIESEL_BUCKET.get()));
        double fuel = Upgrades.generatorFuel(16);
        long[] before = new long[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, burning(gen) >= 480, "a gulp burning geared: " + burning(gen)))
                .thenExecute(() -> {
                    // its worth at the plain rate a mB: what burns, taken in at a twentieth of that, twenty times over
                    before[0] = (long) gen.fuelStored() * DieselGeneratorBlockEntity.FE_PER_MB + Math.round(burning(gen) * fuel) + gen.energyStored();
                    gen.getData(TecAttachments.UPGRADES.get()).setPart(ItemStack.EMPTY);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    long after = (long) gen.fuelStored() * DieselGeneratorBlockEntity.FE_PER_MB + burning(gen) + gen.energyStored();
                    check(helper, Math.abs(after - before[0]) <= 20, "its fuel's worth is kept: " + before[0] + " FE when the gear came out, " + after + " now");
                })
                .thenSucceed();
    }

    /**
     * A geared Diesel Generator saved mid-gulp and loaded again (a chunk unloaded, the game quit): the gear its gulp was
     * taken in under comes back with it (DieselGeneratorMixin), so its first tick back does not rescale the gulp as one
     * taken plain (that kept a twentieth of a velarium-geared one). A gulp taken in geared and left burning plain by the
     * gear just taken out is more than Nookworks lets be burning (19,440) and comes back whole, not cut to that. A save
     * from before 0.2, with no gear saved, burns on under the gear it is in, as 0.1 burned it.
     */
    static void dieselReloaded(GameTestHelper helper) {
        double fuel = Upgrades.generatorFuel(16);
        int plain = (int) Math.round(1_199 * fuel);
        var registries = helper.getLevel().registryAccess();

        BlockPos pos = new BlockPos(1, 1, 1);
        CompoundTag saved = burningDiesel(helper, pos, fuel, 1_199).saveWithoutMetadata(registries);
        check(helper, saved.contains("nooktech_lit_fuel"), "the gear its gulp was taken in under is saved");
        DieselGeneratorBlockEntity again = reloaded(helper, pos, saved);
        check(helper, burning(again) == 1_199, "its gulp comes back as it was: " + burning(again));
        ((GeneratorFuel) again).nooktech$regear(1.0);
        check(helper, burning(again) == plain, "with the gear it was taken in under, burned plain after: " + burning(again));

        pos = new BlockPos(3, 1, 1);
        DieselGeneratorBlockEntity ungeared = burningDiesel(helper, pos, fuel, 1_199);
        ungeared.getData(TecAttachments.UPGRADES.get()).setPart(ItemStack.EMPTY);
        ((GeneratorFuel) ungeared).nooktech$regear(1.0);
        saved = ungeared.saveWithoutMetadata(registries);
        check(helper, saved.contains("nooktech_lit_fuel"), "saved plain too, so a save without it is one from before 0.2");
        again = reloaded(helper, pos, saved);
        int nookworks = DieselGeneratorBlockEntity.GULP * DieselGeneratorBlockEntity.FE_PER_MB + DieselGeneratorBlockEntity.FE_PER_TICK;
        check(helper, plain > nookworks && burning(again) == plain,
                "a geared gulp left burning plain comes back whole: " + burning(again) + " of " + plain + " (Nookworks' bound " + nookworks + ")");

        pos = new BlockPos(5, 1, 1);
        saved = burningDiesel(helper, pos, fuel, 1_199).saveWithoutMetadata(registries);
        saved.remove("nooktech_lit_fuel");
        again = reloaded(helper, pos, saved);
        ((GeneratorFuel) again).nooktech$regear(fuel);
        check(helper, burning(again) == 1_199, "a save from before 0.2 burns on under the gear it is in: " + burning(again));
        helper.succeed();
    }

    /** A Diesel Generator at {@code pos}, a velarium gear in it, with {@code burning} burning taken in under {@code fuel}. */
    private static DieselGeneratorBlockEntity burningDiesel(GameTestHelper helper, BlockPos pos, double fuel, int burning) {
        helper.setBlock(pos, ModBlocks.DIESEL_GENERATOR.get());
        DieselGeneratorBlockEntity gen = helper.getBlockEntity(pos, DieselGeneratorBlockEntity.class);
        fit(gen, ModItems.VELARIUM_SORTER_GEAR.get());
        ((GeneratorFuel) gen).nooktech$regear(fuel);
        try {
            burningField().setInt(gen, burning);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return gen;
    }

    /** The Diesel Generator at {@code pos} set again, as a chunk loaded, its new block entity loaded from {@code saved}. */
    private static DieselGeneratorBlockEntity reloaded(GameTestHelper helper, BlockPos pos, CompoundTag saved) {
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, ModBlocks.DIESEL_GENERATOR.get());
        DieselGeneratorBlockEntity again = helper.getBlockEntity(pos, DieselGeneratorBlockEntity.class);
        again.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved));
        return again;
    }

    private static int burning(DieselGeneratorBlockEntity gen) {
        try {
            return burningField().getInt(gen);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static java.lang.reflect.Field burningField() throws ReflectiveOperationException {
        java.lang.reflect.Field field = DieselGeneratorBlockEntity.class.getDeclaredField("burning");
        field.setAccessible(true);
        return field;
    }

    /** How many of {@code item} lie as items in and around the test's arena. */
    private static int lying(GameTestHelper helper, Item item) {
        AABB around = helper.getBounds().inflate(4);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(item)).stream()
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    static void gearedCrusher(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos.below(), Blocks.CHEST);
        CrusherBlockEntity crusher = crusher(helper, pos);
        fit(crusher, ModItems.VELARIUM_SORTER_GEAR.get());
        crusher.setItem(CrusherBlockEntity.INPUT, new ItemStack(Items.SULFUR, 3));
        // ungeared, three take 180 ticks; at x16, under a dozen
        helper.runAfterDelay(20, () -> {
            check(helper, countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), ModItems.SULFUR_DUST.get()) == 12,
                    "a velarium-geared crusher should have crushed all three sulfur in 20 ticks");
            helper.succeed();
        });
    }

    static void scaledFigures(GameTestHelper helper) {
        CrusherBlockEntity crusher = crusher(helper, new BlockPos(3, 2, 3));
        fit(crusher, ModItems.GOLD_SORTER_GEAR.get());
        int[] seen = new int[2];
        MachineContext.run(crusher, () -> {
            seen[0] = MachineTuning.time(CrusherBlockEntity.TICKS_PER_ITEM);
            seen[1] = MachineTuning.workEnergy(CrusherBlockEntity.FE_PER_TICK);
        });
        check(helper, seen[0] == 30, "a gold gear should halve the crusher's 60 ticks: " + seen[0]);
        check(helper, seen[1] == 48, "and have it draw 2.4 times its 20 FE a tick: " + seen[1]);
        check(helper, Upgrades.scaledEnergy(20, 32.0) == 640 && Upgrades.scaledEnergy(20, 1.0) == 20,
                "the screens' own scaling (the press's) should say what the tick draws: 20 at x32 is 640");
        check(helper, MachineTuning.time(CrusherBlockEntity.TICKS_PER_ITEM) == 60, "outside its tick the figures are Nookworks' own");
        try (Transaction transaction = Transaction.openRoot()) {
            crusher.energy().set(0);
            int taken = crusher.energy().insert(1_000, transaction);
            check(helper, taken == 480, "a gold-geared crusher takes 2.4 times its 200 FE a tick: " + taken);
        }
        helper.succeed();
    }

    /**
     * Nookworks' Electric Furnace smelting at x1, its power setting moved to x16 part way (as its screen's slider moves
     * it, upgrade.MachinePower): the job keeps its share of its work, rounded down - not the ticks counted at x1 laid
     * against x16's short job, which smelted the iron on the next tick for a sixteenth of the power (r1 subagent review) -
     * and no ingot comes of the change itself.
     */
    static void powerMidJob(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModBlocks.ELECTRIC_FURNACE.get());
        ElectricFurnaceBlockEntity furnace = helper.getBlockEntity(pos, ElectricFurnaceBlockEntity.class);
        helper.onEachTick(() -> furnace.energy().set((int) furnace.energy().getCapacityAsLong()));
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 1));
        helper.runAfterDelay(40, () -> {
            var work = (dev.nooktech.mixin.JobProgressAccess) furnace;
            int done = work.nooktech$progress();
            check(helper, done >= 20, "a raw iron under way at x1: " + done + " ticks");
            dev.nooktech.upgrade.MachinePower.set(furnace, 4);
            check(helper, work.nooktech$progress() == done / 16, "at x16 the same share of its work: " + work.nooktech$progress() + " (was " + done + ")");
            helper.runAfterDelay(1, () -> {
                check(helper, countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Items.IRON_INGOT) == 0, "no ingot made by the change");
                helper.succeed();
            });
        });
    }

    /**
     * A gear fitted into a Crusher part way through a job, through its screen's slot, keeps the job's share of its work:
     * its ticks worked scaled by its job's length after over before, as its screen's bar shows them (the review of
     * 2026-12-05: counted on as they were, it finished at once at x16); taken out again, the job is back where it was,
     * the fraction of a tick kept between. A Printing Press's job is kept so too.
     */
    static void gearMidJob(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos.below(), Blocks.CHEST);
        CrusherBlockEntity crusher = crusher(helper, pos);
        helper.onEachTick(() -> crusher.energy().set((int) crusher.energy().getCapacityAsLong()));
        crusher.setItem(CrusherBlockEntity.INPUT, new ItemStack(Items.SULFUR, 1));
        helper.runAfterDelay(40, () -> {
            var work = (dev.nooktech.mixin.JobProgressAccess) crusher;
            int done = work.nooktech$progress();
            check(helper, done >= 20 && done < CrusherBlockEntity.TICKS_PER_ITEM, "a sulfur under way, ungeared: " + done + " ticks");
            dev.nooktech.upgrade.UpgradeContainer slot = new dev.nooktech.upgrade.UpgradeContainer(crusher);
            slot.setItem(0, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
            int[] length = new int[1];
            MachineContext.run(crusher, () -> length[0] = crusher.guiProgressMax());
            int expected = (int) Math.floor((double) done * length[0] / CrusherBlockEntity.TICKS_PER_ITEM + 1e-9);
            check(helper, length[0] < 10 && work.nooktech$progress() == expected,
                    "at x16 the same share of its " + length[0] + " ticks: " + work.nooktech$progress() + ", not " + expected + " (was " + done + ")");
            check(helper, countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), ModItems.SULFUR_DUST.get()) == 0,
                    "nothing crushed by the change");
            check(helper, slot.removeItem(0, 1).is(ModItems.VELARIUM_SORTER_GEAR.get()) && work.nooktech$progress() == done,
                    "taken out again, back where it was: " + work.nooktech$progress() + " (was " + done + ")");
            helper.succeed();
        });
    }

    static void furnaceSetting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModBlocks.ELECTRIC_FURNACE.get());
        ElectricFurnaceBlockEntity furnace = helper.getBlockEntity(pos, ElectricFurnaceBlockEntity.class);
        furnace.energy().set((int) furnace.energy().getCapacityAsLong());
        furnace.getData(TecAttachments.UPGRADES.get()).setPower(4);
        check(helper, Upgrades.factor(furnace).speed() == 16.0, "step 4 of the power setting is x16");
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        // at x1 one raw iron takes 100 ticks; at x16, about 6
        helper.runAfterDelay(30, () -> {
            int ingots = countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Items.IRON_INGOT);
            check(helper, ingots == 2, "the furnace at x16 should have smelted both raw iron in 30 ticks: " + ingots);
            helper.succeed();
        });
    }

    /**
     * The power setting speeds Nookworks' Sealed Retort and Vacuum Distiller as it speeds the Electric Furnace: a Retort
     * at x16 bakes two blocks of coal into graphite (the add-on's entry in its map) in under a third of the time one takes
     * at x1; the Distiller's job and power go by the same table.
     */
    static void mercurySetting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModBlocks.RETORT.get());
        RetortBlockEntity retort = helper.getBlockEntity(pos, RetortBlockEntity.class);
        retort.getData(TecAttachments.UPGRADES.get()).setPower(4);
        check(helper, Upgrades.kindOf(retort) == Upgrades.Kind.POWER, "the Sealed Retort takes the power setting");
        // what x16 draws over a job is more than its store holds: kept full, as a line of generators would
        helper.onEachTick(() -> retort.energy().set((int) retort.energy().getCapacityAsLong()));
        retort.setItem(0, new ItemStack(Items.COAL_BLOCK, 2));
        BlockPos distillerPos = new BlockPos(1, 2, 1);
        helper.setBlock(distillerPos, ModBlocks.DISTILLER.get());
        DistillerBlockEntity distiller = helper.getBlockEntity(distillerPos, DistillerBlockEntity.class);
        distiller.getData(TecAttachments.UPGRADES.get()).setPower(4);
        int[] seen = new int[2];
        MachineContext.run(distiller, () -> {
            seen[0] = MachineTuning.time(DistillerBlockEntity.TICKS);
            seen[1] = MachineTuning.workEnergy(DistillerBlockEntity.FE_PER_TICK);
        });
        // a sixteenth of 120 ticks is 7.5: its first job 7, the half tick carried on to the next (GearPace)
        check(helper, seen[0] == DistillerBlockEntity.TICKS / 16 && seen[1] == DistillerBlockEntity.FE_PER_TICK * 32,
                "the Vacuum Distiller at x16: a sixteenth of its job at 32 times its power: " + seen[0] + " ticks, " + seen[1] + " FE");
        helper.runAfterDelay(30, () -> {
            int graphite = countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), TecItems.GRAPHITE.get());
            check(helper, graphite == 4, "the Retort at x16 should have baked both blocks of coal in 30 ticks (one takes 100 at x1): "
                    + graphite + " graphite");
            helper.succeed();
        });
    }

    static void electrodeWears(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, ModBlocks.ELECTROLYTIC_CELL.get());
        ElectrolyticCellBlockEntity cell = helper.getBlockEntity(pos, ElectrolyticCellBlockEntity.class);
        cell.energy().set((int) cell.energy().getCapacityAsLong());
        var water = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), null);
        check(helper, water != null, "the cell takes water");
        try (Transaction transaction = Transaction.openRoot()) {
            water.insert(FluidResource.of(Fluids.WATER), 1_000, transaction);
            transaction.commit();
        }
        fit(cell, TecItems.IRON_ELECTRODE.get());
        cell.setItem(0, new ItemStack(ModItems.RAW_ZINC.get(), 1));
        helper.succeedWhen(() -> {
            ItemStack electrode = fitted(cell);
            check(helper, electrode.getDamageValue() == 1, "the iron electrode should have worn a point: " + electrode.getDamageValue());
        });
    }

    static void menuSlot(GameTestHelper helper) {
        CrusherBlockEntity crusher = crusher(helper, new BlockPos(3, 2, 3));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(0, player.getInventory(), MachineLayout.CRUSHER, crusher, MachineMenu.data(crusher), crusher);
        int index = ((UpgradeMenu) menu).nooktech$upgradeSlot();
        check(helper, index == MachineLayout.CRUSHER.slotCount() + 36, "the gear slot should come after the player's inventory: " + index);
        check(helper, menu.slots.get(index) instanceof UpgradeSlot slot && slot.mayPlace(new ItemStack(ModItems.GOLD_SORTER_GEAR.get()))
                && !slot.mayPlace(new ItemStack(Items.SULFUR)), "it should take a gear and nothing else");
        // in the screen's Add-on tab (Nookworks' machine tabs): shown only while the tab is open
        check(helper, menu.tabs().has(MachineTab.ADDON) && menu.tabs().slots(MachineTab.ADDON).contains(menu.slots.get(index))
                && !menu.slots.get(index).isActive(), "it is the Add-on tab's, hidden while the tab is shut");
        menu.clickMenuButton(player, MenuTabs.button(MachineTab.ADDON));
        check(helper, menu.slots.get(index).isActive(), "and shown with the tab open");
        menu.slots.get(index).set(new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, Upgrades.factor(crusher).speed() == 4.0, "a diamond gear put in by the screen should make it x4");
        helper.succeed();
    }

    /** Broken with its drops (a pickaxe's break, a command's destroy): the gear comes back once, with the crusher's slots. */
    static void gearBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        CrusherBlockEntity crusher = crusher(helper, pos);
        fit(crusher, ModItems.NETHERITE_SORTER_GEAR.get());
        crusher.setItem(CrusherBlockEntity.INPUT, new ItemStack(Items.SULFUR, 2));
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        check(helper, lying(helper, ModItems.NETHERITE_SORTER_GEAR.get()) == 1, "the netherite gear should drop with the crusher, once");
        check(helper, lying(helper, Items.SULFUR) == 2, "as its slots do");
        helper.succeed();
    }

    /**
     * Broken with no drops of the block's own - by hand (Nookworks' machines want a pickaxe), in creative, or removed
     * outright - the gear still comes back, as the machine's slots do: it used to come back only with the block's drops.
     */
    static void gearBackWithoutDrops(GameTestHelper helper) {
        BlockPos byHand = new BlockPos(1, 2, 1);
        BlockPos removed = new BlockPos(5, 2, 1);
        BlockPos byPlayer = new BlockPos(3, 2, 5);
        fit(crusher(helper, byHand), ModItems.GOLD_SORTER_GEAR.get());
        fit(crusher(helper, removed), ModItems.DIAMOND_SORTER_GEAR.get());
        fit(crusher(helper, byPlayer), ModItems.NETHERITE_SORTER_GEAR.get());
        helper.getLevel().destroyBlock(helper.absolutePos(byHand), false);
        helper.getLevel().removeBlock(helper.absolutePos(removed), false);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.destroyBlock(helper.absolutePos(byPlayer));
        check(helper, helper.getBlockState(byPlayer).isAir(), "the player should have broken the third crusher");
        check(helper, lying(helper, ModItems.GOLD_SORTER_GEAR.get()) == 1, "the gold gear should come back from a crusher broken with no drops");
        check(helper, lying(helper, ModItems.DIAMOND_SORTER_GEAR.get()) == 1, "the diamond gear from one removed outright");
        check(helper, lying(helper, ModItems.NETHERITE_SORTER_GEAR.get()) == 1, "the netherite gear from one a player broke empty-handed");
        helper.succeed();
    }

    /** A Recycler broken at its intake takes its body with it, dropping nothing of the block: its gear comes back once. */
    static void recyclerIntake(GameTestHelper helper) {
        BlockPos body = new BlockPos(3, 2, 3);
        BlockState lower = ModRecycling.RECYCLER.get().defaultBlockState();
        helper.setBlock(body, lower);
        helper.setBlock(body.above(), lower.setValue(RecyclerBlock.HALF, DoubleBlockHalf.UPPER));
        fit(helper.getBlockEntity(body, RecyclerBlockEntity.class), ModItems.GOLD_SORTER_GEAR.get());
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.gameMode.destroyBlock(helper.absolutePos(body.above()));
        check(helper, helper.getBlockState(body).isAir(), "the body should go with its intake");
        check(helper, lying(helper, ModItems.GOLD_SORTER_GEAR.get()) == 1, "and its gold gear come back, once");
        helper.succeed();
    }

    /**
     * A blast that breaks no block - a creeper's with mob griefing off, a wind charge's - leaves a machine's gear in it:
     * the explosion's list names every block it reached, standing or not, and the gear used to be taken from that list.
     */
    static void blastKeeps(GameTestHelper helper) {
        BlockPos kept = new BlockPos(1, 2, 3);
        BlockPos triggered = new BlockPos(5, 2, 3);
        CrusherBlockEntity a = crusher(helper, kept);
        CrusherBlockEntity b = crusher(helper, triggered);
        fit(a, ModItems.GOLD_SORTER_GEAR.get());
        fit(b, ModItems.GOLD_SORTER_GEAR.get());
        var at = Vec3.atCenterOf(helper.absolutePos(kept));
        helper.getLevel().explode(null, at.x + 0.6, at.y, at.z, 3.0F, Level.ExplosionInteraction.NONE);
        var near = Vec3.atCenterOf(helper.absolutePos(triggered));
        helper.getLevel().explode(null, near.x + 0.6, near.y, near.z, 1.2F, Level.ExplosionInteraction.TRIGGER);
        check(helper, helper.getBlockState(kept).is(ModBlocks.CRUSHER.get()) && helper.getBlockState(triggered).is(ModBlocks.CRUSHER.get()),
                "both crushers should stand");
        check(helper, fitted(a).is(ModItems.GOLD_SORTER_GEAR.get()), "a blast that keeps the blocks should leave the gear fitted");
        check(helper, fitted(b).is(ModItems.GOLD_SORTER_GEAR.get()), "so should a wind charge's");
        check(helper, lying(helper, ModItems.GOLD_SORTER_GEAR.get()) == 0, "and no gear lie on the floor");
        helper.succeed();
    }

    /** A blast that does take the machine gives its gear back, once. Only the crusher is let go by this blast. */
    static void blastTakes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        fit(crusher(helper, pos), ModItems.DIAMOND_SORTER_GEAR.get());
        BlockPos target = helper.absolutePos(pos);
        ExplosionDamageCalculator onlyIt = new ExplosionDamageCalculator() {
            @Override
            public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter level, BlockPos at, BlockState state, FluidState fluid) {
                return at.equals(target) ? Optional.of(0.0F) : Optional.of(3_600_000.0F);
            }

            @Override
            public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos at, BlockState state, float power) {
                return at.equals(target);
            }
        };
        var at = Vec3.atCenterOf(target);
        helper.getLevel().explode(null, null, onlyIt, at.x, at.y, at.z, 2.0F, false, Level.ExplosionInteraction.BLOCK);
        check(helper, helper.getBlockState(pos).isAir(), "the blast should have taken the crusher");
        check(helper, lying(helper, ModItems.DIAMOND_SORTER_GEAR.get()) == 1, "and its diamond gear come back, once");
        helper.succeed();
    }

    /** A Recycler's screen, a player's inventory: menu slot {@code inventorySlot} (9 to 35) is its menu index. */
    private static int menuIndex(MachineLayout layout, int inventorySlot) {
        return layout.slotCount() + inventorySlot - 9;
    }

    private static RecyclerBlockEntity recycler(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModRecycling.RECYCLER.get().defaultBlockState());
        return helper.getBlockEntity(pos, RecyclerBlockEntity.class);
    }

    /**
     * Five gold gears shift-clicked into a Recycler's screen: never pushed into its input to be scrapped (the user's old
     * complaint). With the Add-on tab shut the click opens it and one is fitted, four left where they were (the user,
     * 2026-11-14: Nookworks' tabs, NEEDS section 32 - a part never goes into a machine's own slots); clicked again with
     * the fitting full, they stay there.
     */
    static void shiftClickIn(GameTestHelper helper) {
        RecyclerBlockEntity recycler = recycler(helper, new BlockPos(3, 2, 3));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(0, player.getInventory(), MachineLayout.RECYCLER, recycler, MachineMenu.data(recycler), recycler);
        player.getInventory().setItem(9, new ItemStack(ModItems.GOLD_SORTER_GEAR.get(), 5));
        menu.clicked(menuIndex(MachineLayout.RECYCLER, 9), 0, ContainerInput.QUICK_MOVE, player);
        check(helper, menu.tabs().isOpen(MachineTab.ADDON), "with the Add-on tab shut, the click opens it");
        check(helper, fitted(recycler).is(ModItems.GOLD_SORTER_GEAR.get()) && fitted(recycler).getCount() == 1, "one gear should be fitted");
        check(helper, player.getInventory().getItem(9).getCount() == 4, "four left in the inventory: " + player.getInventory().getItem(9));
        check(helper, recycler.getItem(RecyclerBlockEntity.INPUT).isEmpty(), "none in the input: " + recycler.getItem(RecyclerBlockEntity.INPUT));
        menu.clicked(menuIndex(MachineLayout.RECYCLER, 9), 0, ContainerInput.QUICK_MOVE, player);
        check(helper, fitted(recycler).getCount() == 1 && player.getInventory().getItem(9).getCount() == 4
                && recycler.getItem(RecyclerBlockEntity.INPUT).isEmpty(), "its fitting full, the four stay where they were");
        helper.succeed();
    }

    /** A gold gear shift-clicked out of a Recycler's input lands in the inventory, never in the empty fitting after it. */
    static void shiftClickOut(GameTestHelper helper) {
        RecyclerBlockEntity recycler = recycler(helper, new BlockPos(3, 2, 3));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(0, player.getInventory(), MachineLayout.RECYCLER, recycler, MachineMenu.data(recycler), recycler);
        recycler.setItem(RecyclerBlockEntity.INPUT, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        menu.clicked(RecyclerBlockEntity.INPUT, 0, ContainerInput.QUICK_MOVE, player);
        check(helper, fitted(recycler).isEmpty(), "the fitting should stay empty: " + fitted(recycler));
        check(helper, countIn(player.getInventory(), ModItems.GOLD_SORTER_GEAR.get()) == 1, "the gear should be in the inventory");
        helper.succeed();
    }

    /**
     * Each part's slot stands in its screen's Add-on tab (Nookworks' machine tabs, its next version), out of the panel: on
     * every machine that takes a gear or an electrode, at the tab's first spot after the machine's own extra slots (the Stone
     * Maker's soul soil; the tab shown as Extra Slots since Nookworks main daf3e0bf), the tab given to the screen by it; a heat
     * machine gets no slot (its power is a slider in Settings), nor the Add-on tab from the add-on. The Printing Press's
     * gear likewise in its own screen's Add-on tab.
     */
    static void fittingsClear(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (MachineLayout layout : MachineLayout.values()) {
            Upgrades.Kind kind = Upgrades.kindOf(layout);
            MachineMenu menu = MachineMenu.client(0, player.getInventory(), layoutBuf(helper, layout));
            int index = ((UpgradeMenu) menu).nooktech$upgradeSlot();
            if (kind == null || kind == Upgrades.Kind.POWER) {
                if (index >= 0 || menu.tabs().has(MachineTab.ADDON)) {
                    wrong.add(layout + ": a part's slot or an Add-on tab where it takes none");
                }
                continue;
            }
            MenuTabs spots = new MenuTabs(MachineLayout.WIDTH);
            for (MachineTab tab : MachineTab.values()) {
                if (tab != MachineTab.ADDON && menu.tabs().has(tab)) {
                    spots.enable(tab);
                }
            }
            // the machine's own extra slots first (the Stone Maker's soul soil, Nookworks main daf3e0bf), then the add-on's
            for (int own = 0; own < layout.extraSlots(); own++) {
                spots.nextAddonSpot();
            }
            int[] at = spots.nextAddonSpot();
            var slot = index < 0 ? null : menu.slots.get(index);
            if (!(slot instanceof UpgradeSlot fitting) || fitting.tab() != MachineTab.ADDON || slot.x != at[0] || slot.y != at[1]
                    || slot.x < MachineLayout.WIDTH) {
                wrong.add(layout + ": its part not at the Add-on tab's spot after the machine's own " + at[0] + ", " + at[1] + ": " + slot);
            }
        }
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, ModBlocks.PRINTING_PRESS.get());
        AbstractContainerMenu press = helper.getBlockEntity(pos, PrintingPressBlockEntity.class).createMenu(0, player.getInventory(), player);
        int index = ((UpgradeMenu) press).nooktech$upgradeSlot();
        var gear = index < 0 ? null : press.slots.get(index);
        if (!(gear instanceof UpgradeSlot fitting) || fitting.tab() != MachineTab.ADDON || gear.x < 176
                || !((dev.nookworks.menu.tab.TabbedMenu) press).tabs().has(MachineTab.ADDON)) {
            wrong.add("printing press: its gear not in its Add-on tab: " + gear);
        }
        check(helper, wrong.isEmpty(), "a part not in its Add-on tab: " + wrong);
        helper.succeed();
    }

    /** What the server sends a client to open a machine screen of {@code layout}: its id. */
    private static net.minecraft.network.FriendlyByteBuf layoutBuf(GameTestHelper helper, MachineLayout layout) {
        net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeVarInt(layout.ordinal());
        return buf;
    }

    /**
     * With upgrades switched off a machine's screen has no slot for its part: one fitted while they were on is handed to
     * the player opening it, not left in it unseen. (The switch is the server's word, set and put back within this tick.)
     */
    static void handedBack(GameTestHelper helper) {
        CrusherBlockEntity crusher = crusher(helper, new BlockPos(3, 2, 3));
        fit(crusher, ModItems.DIAMOND_SORTER_GEAR.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TecStartupConfig.followServer(Map.of(TecParts.MACHINE_UPGRADES, false));
        MachineMenu menu;
        try {
            menu = new MachineMenu(0, player.getInventory(), MachineLayout.CRUSHER, crusher, MachineMenu.data(crusher), crusher);
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, ((UpgradeMenu) menu).nooktech$upgradeSlot() < 0, "with upgrades off the screen has no gear slot");
        check(helper, fitted(crusher).isEmpty(), "the gear should be out of the crusher");
        check(helper, countIn(player.getInventory(), ModItems.DIAMOND_SORTER_GEAR.get()) == 1, "and in the player's inventory");
        helper.succeed();
    }

    /**
     * An electrode's durability counts its electrolyses and wears out by design: Nookworks' Repair Box leaves it be, two
     * are not combined at a grindstone or in the grid, nor welded at an anvil - where two worn pickaxes still are.
     */
    static void notMended(GameTestHelper helper) {
        for (var electrode : List.of(TecItems.IRON_ELECTRODE, TecItems.GRAPHITE_ELECTRODE, TecItems.DIAMOND_ELECTRODE)) {
            ItemStack worn = new ItemStack(electrode.get());
            worn.setDamageValue(10);
            check(helper, !RepairBoxBlockEntity.repairable(worn), "the Repair Box should not mend a " + worn.getHoverName().getString());
            check(helper, !worn.isCombineRepairable(), "nor should two " + worn.getHoverName().getString() + "s combine");
        }
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        pickaxe.setDamageValue(100);
        check(helper, RepairBoxBlockEntity.repairable(pickaxe), "a worn pickaxe is the Repair Box's");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
        AnvilMenu anvil = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), at));
        anvil.getSlot(0).set(pickaxe.copy());
        anvil.getSlot(1).set(pickaxe.copy());
        check(helper, !anvil.getSlot(2).getItem().isEmpty(), "two worn pickaxes weld at an anvil");
        ItemStack electrode = new ItemStack(TecItems.DIAMOND_ELECTRODE.get());
        electrode.setDamageValue(1_000);
        anvil.getSlot(0).set(electrode.copy());
        anvil.getSlot(1).set(electrode.copy());
        check(helper, anvil.getSlot(2).getItem().isEmpty(), "two worn electrodes should not: " + anvil.getSlot(2).getItem());
        helper.succeed();
    }

    static void gearNames(GameTestHelper helper) {
        var name = new ItemStack(ModItems.GOLD_SORTER_GEAR.get()).getHoverName();
        check(helper, name.getContents() instanceof TranslatableContents key && key.getKey().equals("item.nooktech.gold_speed_gear"),
                "the gold sorter gear should be named the golden speed gear: " + name);
        helper.succeed();
    }

    /**
     * Gears only where gears make sense (DECISIONS): the Auto Brewer heats, so it has the heat machines' power setting,
     * set by the slider's buttons as theirs (ids 100 + step) and saved; the Fishing Machine, the Enchanter and the Auto
     * Brewer take no gear anywhere; the Electric Sifter still does.
     */
    static void brewerSetting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, TecBlocks.AUTO_BREWER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        AutoBrewerBlockEntity brewer = helper.getBlockEntity(pos, AutoBrewerBlockEntity.class);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TecMachineMenu menu = new TecMachineMenu(0, player.getInventory(), TecLayout.AUTO_BREWER, brewer, TecMachineMenu.data(brewer), brewer);
        check(helper, TecLayout.AUTO_BREWER.powerSetting(), "the brewer's screen should have the power slider");
        check(helper, brewer.ticksPerBrew() == AutoBrewerBlockEntity.BREW_TICKS, "at x1 a brew takes the stand's 400 ticks");
        check(helper, menu.clickMenuButton(player, UpgradeMenu.POWER_BUTTON + 4), "the slider's top step should be taken");
        check(helper, brewer.powerStep() == 4 && menu.powerStep() == 4, "and set the brewer to it: " + brewer.powerStep());
        check(helper, brewer.ticksPerBrew() == 25, "x16: a brew in 25 ticks: " + brewer.ticksPerBrew());
        check(helper, brewer.guiEnergyRate() == 640, "at x32 power, 640 FE a tick: " + brewer.guiEnergyRate());
        check(helper, !menu.clickMenuButton(player, UpgradeMenu.POWER_BUTTON + 5), "there is no sixth step");
        CompoundTag saved = brewer.saveWithoutMetadata(helper.getLevel().registryAccess());
        check(helper, saved.getIntOr("power", -1) == 4, "the step should be saved: " + saved);
        List<String> read = new ArrayList<>();
        brewer.jade(line -> read.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString()));
        check(helper, read.contains("gui.nooktech.jade.power"), "Jade should read its power setting under its status: " + read);

        helper.setBlock(pos.east(2), TecBlocks.ENCHANTER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        EnchanterBlockEntity enchanter = helper.getBlockEntity(pos.east(2), EnchanterBlockEntity.class);
        TecMachineMenu other = new TecMachineMenu(0, player.getInventory(), TecLayout.ENCHANTER, enchanter, TecMachineMenu.data(enchanter), enchanter);
        check(helper, !other.clickMenuButton(player, UpgradeMenu.POWER_BUTTON + 2), "a machine without the slider takes no step");

        ItemStack gear = new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get());
        for (TecLayout layout : List.of(TecLayout.FISHING_MACHINE, TecLayout.ENCHANTER, TecLayout.AUTO_BREWER)) {
            for (int slot = 0; slot < layout.slotCount(); slot++) {
                check(helper, !SlotRules.takes(layout, slot, gear, ItemStack.EMPTY, helper.getLevel().recipeAccess()),
                        layout.name() + " slot " + slot + " should take no gear");
            }
        }
        TecLayout sifter = TecLayout.ELECTRIC_SIFTER;
        check(helper, java.util.stream.IntStream.range(0, sifter.slotCount())
                .anyMatch(slot -> SlotRules.takes(sifter, slot, gear, ItemStack.EMPTY, helper.getLevel().recipeAccess())),
                "the Electric Sifter should still take a gear");
        helper.succeed();
    }

    /**
     * A speed gear in the old fitting of the Auto Brewer, the Enchanter or the Fishing Machine (a save from before they took
     * none) is given back on top of the machine by its next tick, not lost with the slot; the machine saves no trace of it.
     */
    static void retiredGears(GameTestHelper helper) {
        Map<Block, Integer> oldFittings = Map.of(TecBlocks.AUTO_BREWER.get(), 4, TecBlocks.ENCHANTER.get(), 3, TecBlocks.FISHING_MACHINE.get(), 10);
        Item[] gears = {ModItems.GOLD_SORTER_GEAR.get(), ModItems.DIAMOND_SORTER_GEAR.get(), ModItems.NETHERITE_SORTER_GEAR.get()};
        List<BlockEntity> machines = new ArrayList<>();
        int i = 0;
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (Map.Entry<Block, Integer> entry : oldFittings.entrySet()) {
            BlockPos pos = new BlockPos(1 + i * 2, 2, 3);
            helper.setBlock(pos, entry.getKey().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
            BlockEntity machine = helper.getBlockEntity(pos, BlockEntity.class);
            CompoundTag tag = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
            ListTag items = new ListTag();
            items.add(ItemStackWithSlot.CODEC.encodeStart(ops, new ItemStackWithSlot(entry.getValue(), new ItemStack(gears[i]))).getOrThrow());
            tag.put("Items", items);
            machine.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
            // the Auto Brewer's old fitting is its column's second ingredient place now: the gear is not left in it
            check(helper, machine instanceof net.minecraft.world.Container container && (container.getContainerSize() == entry.getValue()
                    || container.getItem(entry.getValue()).isEmpty()), entry.getKey() + " should have no gear where its fitting was");
            CompoundTag held = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
            check(helper, held.contains("retired_parts") != held.contains("leftovers"),
                    "until it is given back the gear should be kept in its save, once: " + entry.getKey());
            machines.add(machine);
            i++;
        }
        helper.runAfterDelay(5, () -> {
            for (Item gear : gears) {
                check(helper, lying(helper, gear) == 1, "the " + gear + " should have been given back once");
            }
            for (BlockEntity machine : machines) {
                CompoundTag saved = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
                check(helper, !saved.contains("retired_parts") && !saved.contains("leftovers"),
                        "and nothing of it kept in " + machine.getBlockState().getBlock());
                helper.getLevel().removeBlock(machine.getBlockPos(), false);
            }
            for (Item gear : gears) {
                check(helper, lying(helper, gear) == 1, "nor a second " + gear + " with the machine broken (the review of 2026-12-14): "
                        + lying(helper, gear));
            }
            helper.succeed();
        });
    }

    /** A machine to click a part on, and how to read what its fitting holds. */
    private record Fitting(String name, BlockPos pos, Item first, Item second, java.util.function.Supplier<ItemStack> fitted) {}

    /**
     * A part in hand used on a machine that takes one opens its screen and stays in hand, its fitting left as it was - on
     * Nookworks' Crusher, Printing Press and Motor, the Electrolytic Cell (an electrode), the add-on's Wire Drawer and
     * Long Hopper Intake alike: a part goes in through the screen only (the click rules, 2026-11-05; before, a click
     * fitted it). Clicked as a player clicks, through the game's own use of an item on a block.
     */
    static void partInHand(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Item gold = ModItems.GOLD_SORTER_GEAR.get();
        Item diamond = ModItems.DIAMOND_SORTER_GEAR.get();
        List<Fitting> machines = new ArrayList<>();
        machines.add(attached(helper, "crusher", new BlockPos(1, 2, 1), ModBlocks.CRUSHER.get().defaultBlockState(), gold, diamond));
        machines.add(attached(helper, "printing press", new BlockPos(3, 2, 1), ModBlocks.PRINTING_PRESS.get().defaultBlockState(), gold, diamond));
        machines.add(attached(helper, "motor", new BlockPos(5, 2, 1), ModOil.MOTOR.get().defaultBlockState(), gold, diamond));
        machines.add(attached(helper, "electrolytic cell", new BlockPos(7, 2, 1), ModBlocks.ELECTROLYTIC_CELL.get().defaultBlockState(),
                TecItems.IRON_ELECTRODE.get(), TecItems.GRAPHITE_ELECTRODE.get()));
        BlockPos drawerAt = new BlockPos(3, 2, 4);
        helper.setBlock(drawerAt, TecBlocks.WIRE_DRAWER.get());
        var drawer = helper.getBlockEntity(drawerAt, dev.nooktech.machine.TecMachineBlockEntity.class);
        int fitting = 0;
        while (!drawer.layout().spots().get(fitting).fitting()) {
            fitting++;
        }
        int drawerSlot = fitting;
        machines.add(new Fitting("wire drawer", drawerAt, gold, diamond, () -> drawer.getItem(drawerSlot)));
        BlockPos intakeAt = new BlockPos(5, 2, 4);
        helper.setBlock(intakeAt, TecBlocks.LONG_HOPPER_INTAKE.get());
        var intake = helper.getBlockEntity(intakeAt, dev.nooktech.hopper.LongHopperIntakeBlockEntity.class);
        machines.add(new Fitting("long hopper intake", intakeAt, gold, diamond, () -> intake.gearSlot().getItem(0)));

        for (Fitting machine : machines) {
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(machine.first(), 2));
            check(helper, opensScreen(helper, player, machine.pos()) && machine.fitted().get().isEmpty() && player.getMainHandItem().getCount() == 2,
                    machine.name() + ": the part opens the screen and stays in hand: " + machine.fitted().get());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(machine.second()));
            check(helper, opensScreen(helper, player, machine.pos()) && machine.fitted().get().isEmpty() && player.getMainHandItem().getCount() == 1,
                    machine.name() + ": so does another: " + machine.fitted().get());
        }
        helper.succeed();
    }

    /** One of Nookworks' machines at {@code pos}, its fitting the add-on's attachment. */
    private static Fitting attached(GameTestHelper helper, String name, BlockPos pos, BlockState state, Item first, Item second) {
        helper.setBlock(pos, state);
        BlockEntity machine = helper.getBlockEntity(pos, BlockEntity.class);
        return new Fitting(name, pos, first, second, () -> machine.getData(TecAttachments.UPGRADES.get()).part());
    }

    /**
     * Whether a click on the block at {@code pos} opens its screen: a menu opened, or the attempt to tell the client -
     * which a test's player, with no client behind it, cannot be sent (NeoForge refuses the payload).
     */
    private static boolean opensScreen(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        boolean opened;
        try {
            click(helper, player, pos);
            opened = player.containerMenu != player.inventoryMenu;
        } catch (RuntimeException refused) {
            opened = String.valueOf(refused.getMessage()).contains("open_screen");
        }
        player.closeContainer();
        return opened;
    }

    /** {@code player} uses what is in their hand on the block at {@code pos}, as the game handles a player's click. */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    /**
     * What a speed gear's and an electrode's tooltips work out of their data maps (UpgradeTooltips), as the machines use
     * them: what a job then costs, the power over the pace - every part in the maps makes a job dearer than none (gold's
     * x2.4 power at x2 pace: " (x1.2 a job)") - and nothing where a job costs what it did.
     */
    static void tooltipFigures(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var gears = BuiltInRegistries.ITEM.getDataMap(SpeedGear.MAP);
        var electrodes = BuiltInRegistries.ITEM.getDataMap(Electrode.MAP);
        check(helper, gears.size() == 4 && electrodes.size() == 4, "four speed gears and four electrodes: " + gears.keySet() + ", " + electrodes.keySet());
        gears.forEach((item, gear) -> {
            perJob(wrong, item + "", gear.speed(), gear.energy());
        });
        electrodes.forEach((item, electrode) -> perJob(wrong, item + "", electrode.speed(), electrode.energy()));
        check(helper, wrong.isEmpty(), "tooltip figures that do not follow the data maps: " + wrong);
        SpeedGear gold = SpeedGear.of(new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        check(helper, gold != null && UpgradeTooltips.perJob(gold.speed(), gold.energy()).equals(Component.translatable("tooltip.nooktech.per_job", dev.nooktech.machine.TecText.decimal(1.2, 1))),
                "a gold gear: x1.2 a job: " + gold);
        check(helper, UpgradeTooltips.perJob(2.0, 2.0).equals(Component.empty()) && UpgradeTooltips.perJob(2.0, 2.06).equals(Component.empty()),
                "a part whose job costs what it did says nothing of it: " + UpgradeTooltips.perJob(2.0, 2.06));
        helper.succeed();
    }

    /** A part's cost a job as its tooltip says it: dearer than none, by its power over its pace. */
    private static void perJob(List<String> wrong, String item, double speed, double energy) {
        Component said = UpgradeTooltips.perJob(speed, energy);
        if (energy / speed < 1.05 || !said.equals(Component.translatable("tooltip.nooktech.per_job", Upgrades.times(energy / speed)))) {
            wrong.add(item + ": x" + speed + " pace at x" + energy + " power says " + said);
        }
    }

    private UpgradeTests() {}
}

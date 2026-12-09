package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;
import static dev.nooktech.gametest.TecGameTests.testAlone;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.centrifuge.CentrifugeBlockEntity;
import dev.nooktech.centrifuge.Spin;
import dev.nooktech.compat.jei.ProcessCategory;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nookworks.experience.Move;
import dev.nookworks.feature.Features;
import dev.nookworks.feature.WorldFeatures;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.mercury.MercuryRecipes;
import dev.nookworks.oil.OilFluids;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Centrifuge: Velarium Dust built up at exactly a Slag's sixth and a crushed gravel's third, a whole one given when
 * the count reaches it and none at all with Nookworks' velarium off, no gravel with its Crusher off, no amalgam at all;
 * a velarium run thirty seconds and a gear speeding it at most twice, while Scrap and the rest take a gear's full speed;
 * nine dust a Velarium Nugget; Scrap, Crude Salt and Oil Cake; its oil out by pipe, bucket and bottle; its rotor spinning
 * up while it works and down after; and the count kept through a save, an old save's eighteenths taken as sixths.
 */
final class CentrifugeTests {
    static void register() {
        test("centrifuge_builds_up_velarium_dust_at_an_exact_rate", 20, CentrifugeTests::rate);
        test("centrifuge_velarium_runs_take_thirty_seconds_and_every_gear_its_full_speed", 100, CentrifugeTests::velariumPace);
        testAlone("centrifuge_gives_no_velarium_with_nookworks_velarium_off", 40, CentrifugeTests::velariumOff);
        testAlone("centrifuge_takes_no_gravel_with_nookworks_crusher_off", 40, CentrifugeTests::crusherOff);
        test("nine_velarium_dust_craft_into_a_velarium_nugget", CentrifugeTests::nugget);
        test("centrifuge_takes_no_amalgam", CentrifugeTests::noAmalgam);
        test("centrifuge_recipe_takes_the_end_game_parts_and_no_diamonds", CentrifugeTests::recipe);
        test("centrifuge_spins_scrap_crude_salt_and_oil_cake", 200, CentrifugeTests::others);
        test("centrifuge_oil_goes_out_by_pipe_and_no_click_draws_it", 60, CentrifugeTests::oilOut);
        test("centrifuge_waits_with_its_oil_tank_full", 40, CentrifugeTests::tankFull);
        test("centrifuge_rotor_spins_while_it_works", 140, CentrifugeTests::rotor);
        test("a_gear_has_the_centrifuge_spin_faster", CentrifugeTests::faster);
        test("centrifuge_takes_only_what_it_spins", CentrifugeTests::takes);
        test("save_a_centrifuge_keeps_the_velarium_built_up", 40, CentrifugeTests::saved);
        test("an_old_centrifuge_save_takes_its_eighteenths_as_sixths", CentrifugeTests::oldSave);
        test("centrifuge_broken_keeps_its_power_oil_and_the_dust_and_powder_built_up", CentrifugeTests::keeps);
    }

    private static CentrifugeBlockEntity centrifuge(GameTestHelper helper, BlockPos pos, boolean chest, boolean powered) {
        if (chest) {
            helper.setBlock(pos.below(), Blocks.CHEST);
        }
        helper.setBlock(pos, TecBlocks.CENTRIFUGE.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        CentrifugeBlockEntity centrifuge = helper.getBlockEntity(pos, CentrifugeBlockEntity.class);
        if (powered) {
            // its store refilled each tick: a velarium gear draws far more than it holds over a run
            helper.onEachTick(() -> centrifuge.energy().set((int) centrifuge.energy().getCapacityAsLong()));
        }
        return centrifuge;
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
    }

    /** The gravels the Centrifuge spins for velarium: Nookworks' Deepslate Gravel, Nether Grit and End Gravel. */
    private static final List<Spin> GRAVELS = List.of(Spin.DEEPSLATE_GRAVEL, Spin.NETHER_GRIT, Spin.END_GRAVEL);

    /** Every run of what is in it, one after another, each its whole ungeared time (no thirty seconds waited out). */
    private static void runAll(GameTestHelper helper, BlockPos pos, CentrifugeBlockEntity centrifuge) {
        int runs = centrifuge.getItem(CentrifugeBlockEntity.INPUT).getCount();
        for (int run = 0; run < runs; run++) {
            Spin spin = centrifuge.spinning();
            centrifuge.advance(helper.getLevel(), helper.absolutePos(pos), CentrifugeBlockEntity.job(spin));
        }
    }

    /**
     * Six Slag give one Velarium Dust and nothing over; five none, the count standing at five sixths; three of each crushed
     * gravel one dust, two of Deepslate Gravel none and four sixths built up - exact, every run counted. An ingot is 243
     * gravel runs, 486 of Slag. A dust made counts to its owner when the count reaches a whole one, and not before; a
     * velarium run is no other spinning.
     */
    static void rate(GameTestHelper helper) {
        BlockPos six = new BlockPos(1, 2, 1);
        BlockPos five = new BlockPos(3, 2, 1);
        BlockPos two = new BlockPos(5, 2, 1);
        CentrifugeBlockEntity a = centrifuge(helper, six, true, false);
        CentrifugeBlockEntity b = centrifuge(helper, five, true, false);
        CentrifugeBlockEntity c = centrifuge(helper, two, true, false);
        ServerPlayer ownerOfSix = TecGameTests.serverPlayer(helper);
        ServerPlayer ownerOfFive = TecGameTests.serverPlayer(helper);
        a.setOwner(ownerOfSix.getUUID());
        b.setOwner(ownerOfFive.getUUID());
        a.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(TecItems.SLAG.get(), 6));
        b.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(TecItems.SLAG.get(), 5));
        c.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(ModItems.DEEPSLATE_GRAVEL.get(), 2));
        runAll(helper, six, a);
        runAll(helper, five, b);
        runAll(helper, two, c);
        check(helper, countIn(chest(helper, six), TecItems.VELARIUM_DUST.get()) == 1 && a.velariumShare() == 0,
                "six Slag give exactly one dust: " + countIn(chest(helper, six), TecItems.VELARIUM_DUST.get()) + ", left " + a.velariumShare());
        check(helper, countIn(chest(helper, five), TecItems.VELARIUM_DUST.get()) == 0 && b.velariumShare() == 5,
                "five none, five sixths built up: " + b.velariumShare());
        check(helper, countIn(chest(helper, two), TecItems.VELARIUM_DUST.get()) == 0 && c.velariumShare() == 4,
                "two gravel none, four sixths built up: " + c.velariumShare());
        check(helper, TecStats.value(ownerOfSix, TecStats.VELARIUM_DUST_MADE) == 1 && TecStats.value(ownerOfSix, TecStats.CENTRIFUGED) == 0,
                "six Slag's dust counted, and no other spinning: " + TecStats.value(ownerOfSix, TecStats.VELARIUM_DUST_MADE) + ", "
                        + TecStats.value(ownerOfSix, TecStats.CENTRIFUGED));
        check(helper, TecStats.value(ownerOfFive, TecStats.VELARIUM_DUST_MADE) == 0, "five sixths are no dust counted: "
                + TecStats.value(ownerOfFive, TecStats.VELARIUM_DUST_MADE));
        int x = 1;
        for (Spin gravel : GRAVELS) {
            BlockPos pos = new BlockPos(x, 2, 4);
            x += 2;
            CentrifugeBlockEntity each = centrifuge(helper, pos, true, false);
            each.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(gravel.input(), 3));
            runAll(helper, pos, each);
            check(helper, each.getItem(CentrifugeBlockEntity.INPUT).isEmpty()
                    && countIn(chest(helper, pos), TecItems.VELARIUM_DUST.get()) == 1 && each.velariumShare() == 0,
                    "three " + gravel + " give exactly one dust: " + countIn(chest(helper, pos), TecItems.VELARIUM_DUST.get()) + ", left " + each.velariumShare());
        }
        check(helper, Spin.VELARIUM_WHOLE / Spin.DEEPSLATE_GRAVEL.velarium() * 81 == 243 && Spin.VELARIUM_WHOLE / Spin.SLAG.velarium() * 81 == 486,
                "an ingot (81 dust) is 243 gravel runs and 486 of Slag");
        helper.succeed();
    }

    /**
     * A velarium run is thirty seconds at no gear and 80 FE/t (48,000 FE a run); a speed gear speeds it fully, as any run
     * (the user, 2026-11-03: no cap): the gold twice at 2.4 times the power, the velarium sixteen times at its 32 - a gravel
     * run in under two seconds, so an ingot's 243 gravel runs in about 7.6 minutes. Scrap under the velarium gear the same
     * sixteen times.
     */
    static void velariumPace(GameTestHelper helper) {
        CentrifugeBlockEntity plain = centrifuge(helper, new BlockPos(1, 2, 1), true, true);
        CentrifugeBlockEntity fast = centrifuge(helper, new BlockPos(3, 2, 1), true, true);
        CentrifugeBlockEntity gold = centrifuge(helper, new BlockPos(5, 2, 1), true, true);
        CentrifugeBlockEntity scrap = centrifuge(helper, new BlockPos(1, 2, 4), true, true);
        plain.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(TecItems.SLAG.get(), 4));
        fast.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(ModItems.NETHER_GRIT.get(), 4));
        gold.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(TecItems.SLAG.get(), 4));
        scrap.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(dev.nookworks.registry.ModRecycling.SCRAP.get(), 64));
        fast.setItem(CentrifugeBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        scrap.setItem(CentrifugeBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        gold.setItem(CentrifugeBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        for (Spin spin : List.of(Spin.SLAG, Spin.DEEPSLATE_GRAVEL, Spin.NETHER_GRIT, Spin.END_GRAVEL)) {
            check(helper, CentrifugeBlockEntity.job(spin) == 600, spin + " runs thirty seconds: " + CentrifugeBlockEntity.job(spin));
        }
        check(helper, CentrifugeBlockEntity.job(Spin.SCRAP) == 80 && CentrifugeBlockEntity.job(Spin.CRUDE_SALT) == 80
                && CentrifugeBlockEntity.job(Spin.OIL_CAKE) == 80, "the rest four seconds");
        check(helper, Math.abs(plain.itemsPerTick() - 1.0 / 600) < 1e-12 && plain.guiEnergyRate() == 80
                && Math.round(plain.energyPerTick() * CentrifugeBlockEntity.job(Spin.SLAG)) == 48_000,
                "a Slag in six hundred ticks at 80 FE/t, 48,000 FE: " + plain.itemsPerTick() + ", " + plain.guiEnergyRate());
        check(helper, Math.abs(fast.itemsPerTick() - 16.0 / 600) < 1e-12 && Math.abs(gold.itemsPerTick() - 2.0 / 600) < 1e-12,
                "the velarium gear sixteen times as fast on velarium, the gold twice: " + fast.itemsPerTick() + ", " + gold.itemsPerTick());
        check(helper, Math.abs(fast.energyPerTick() - 80 * 32) < 0.01 && Math.abs(gold.energyPerTick() - 80 * 2.4) < 0.01,
                "each gear at its own power, 2,560 and 192 FE/t: " + fast.energyPerTick() + ", " + gold.energyPerTick());
        check(helper, Math.abs(scrap.itemsPerTick() - 16.0 / 80) < 1e-12 && Math.abs(scrap.energyPerTick() - 80 * 32) < 0.01,
                "Scrap takes the velarium gear's full speed and power: " + scrap.itemsPerTick() + ", " + scrap.energyPerTick());
        double fastestIngot = 243.0 * CentrifugeBlockEntity.job(Spin.DEEPSLATE_GRAVEL) / 16 / 20 / 60;
        check(helper, Math.abs(fastestIngot - 7.59) < 0.01, "an ingot from gravel in about 7.6 minutes at x16: " + fastestIngot + " min");
        helper.runAfterDelay(60, () -> {
            int slow = plain.guiProgress();
            check(helper, slow > 40 && gold.guiProgress() == 2 * slow && plain.guiProgressMax() == 600,
                    "after three seconds the gold-geared run is twice the plain one along: " + slow + ", " + gold.guiProgress());
            check(helper, plain.getItem(CentrifugeBlockEntity.INPUT).getCount() == 4 && gold.getItem(CentrifugeBlockEntity.INPUT).getCount() == 4,
                    "no plain or gold velarium run done in three seconds");
            check(helper, fast.getItem(CentrifugeBlockEntity.INPUT).getCount() < 4, "the velarium gear's done one already: "
                    + fast.getItem(CentrifugeBlockEntity.INPUT).getCount());
            check(helper, scrap.getItem(CentrifugeBlockEntity.INPUT).getCount() <= 64 - 6, "while Scrap goes five a second: "
                    + scrap.getItem(CentrifugeBlockEntity.INPUT).getCount());
            helper.succeed();
        });
    }

    /**
     * With Nookworks' velarium part off (a world's choice), no dust at all: neither Slag nor a gravel is taken in or spun,
     * a share adds nothing, JEI shows neither; the nugget recipe stands behind Nookworks' velarium condition. On again,
     * both are back.
     */
    static void velariumOff(GameTestHelper helper) {
        WorldFeatures.Choice was = WorldFeatures.current();
        try {
            WorldFeatures.restore(new WorldFeatures.Choice(null, Map.of("velarium", false)));
            check(helper, !Features.enabled(ModItems.VELARIUM_NUGGET.get()), "the world's choice takes Nookworks' velarium (its world menu is on)");
            check(helper, !Spin.velariumHad() && Spin.of(new ItemStack(TecItems.SLAG.get())) == null
                    && GRAVELS.stream().allMatch(gravel -> Spin.of(new ItemStack(gravel.input())) == null), "Slag and the gravels are spun into nothing");
            check(helper, Spin.SLAG.velarium() == 0 && GRAVELS.stream().allMatch(gravel -> gravel.velarium() == 0),
                    "and add nothing to the dust built up");
            check(helper, !CentrifugeBlockEntity.takes(CentrifugeBlockEntity.INPUT, new ItemStack(TecItems.SLAG.get()))
                    && !CentrifugeBlockEntity.takes(CentrifugeBlockEntity.INPUT, new ItemStack(ModItems.END_GRAVEL.get())), "its input does not take them");
            check(helper, Spin.of(new ItemStack(dev.nookworks.registry.ModRecycling.SCRAP.get())) != null, "what else it spins it still spins");
            check(helper, !TecGameTests.jei() || ProcessCategory.centrifuge().stream().noneMatch(recipe -> recipe.outputs().stream()
                    .anyMatch(stack -> stack.is(TecItems.VELARIUM_DUST.get()))), "JEI shows no dust");
        } finally {
            WorldFeatures.restore(was);
        }
        check(helper, Spin.velariumHad() && Spin.of(new ItemStack(TecItems.SLAG.get())) == Spin.SLAG
                && Spin.of(new ItemStack(ModItems.END_GRAVEL.get())) == Spin.END_GRAVEL, "with it on again, all of it is back");
        boolean gated = false;
        for (JsonElement term : DataTests.read("/data/nooktech/recipe/velarium_nugget_from_dust.json").getAsJsonArray("neoforge:conditions")) {
            JsonObject t = term.getAsJsonObject();
            gated |= t.get("type").getAsString().equals("nookworks:feature") && t.get("feature").getAsString().equals("velarium");
        }
        check(helper, gated, "the nugget recipe stands behind Nookworks' velarium condition");
        helper.succeed();
    }

    /**
     * With Nookworks' Crusher off (a world's choice), the gravels are not taken - they are the Crusher's, near endless only
     * with it (Nookworks' session's condition) - nor shown in JEI; Slag still builds up dust. On again, they are back.
     */
    static void crusherOff(GameTestHelper helper) {
        WorldFeatures.Choice was = WorldFeatures.current();
        try {
            WorldFeatures.restore(new WorldFeatures.Choice(null, Map.of("crusher", false)));
            check(helper, !Features.enabled(ModItems.CRUSHER.get()), "the world's choice takes Nookworks' Crusher");
            for (Spin gravel : GRAVELS) {
                check(helper, Spin.of(new ItemStack(gravel.input())) == null
                        && !CentrifugeBlockEntity.takes(CentrifugeBlockEntity.INPUT, new ItemStack(gravel.input())), gravel + " is not taken");
            }
            check(helper, !TecGameTests.jei() || ProcessCategory.centrifuge().stream().noneMatch(recipe -> recipe.inputs().stream().flatMap(List::stream)
                    .anyMatch(stack -> GRAVELS.stream().anyMatch(gravel -> stack.is(gravel.input())))), "JEI shows no gravel");
            check(helper, Spin.of(new ItemStack(TecItems.SLAG.get())) == Spin.SLAG || !Spin.velariumHad(), "Slag still is, while velarium can be had");
        } finally {
            WorldFeatures.restore(was);
        }
        for (Spin gravel : GRAVELS) {
            check(helper, Spin.of(new ItemStack(gravel.input())) == gravel, "with it on again, " + gravel + " is spun");
        }
        helper.succeed();
    }

    /** Nine Velarium Dust make one of Nookworks' plain Velarium Nuggets, and nothing else of velarium's. */
    static void nugget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack dust = new ItemStack(TecItems.VELARIUM_DUST.get());
        CraftingInput nine = CraftingInput.of(3, 3, List.of(dust, dust, dust, dust, dust, dust, dust, dust, dust));
        var made = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, nine, level);
        check(helper, made.isPresent() && made.get().value().assemble(nine).is(ModItems.VELARIUM_NUGGET.get())
                && made.get().value().assemble(nine).getCount() == 1, "nine dust make one Velarium Nugget");
        CraftingInput eight = CraftingInput.of(3, 3, List.of(dust, dust, dust, dust, ItemStack.EMPTY, dust, dust, dust, dust));
        check(helper, level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, eight, level).isEmpty(), "eight make nothing");
        helper.succeed();
    }

    /**
     * No amalgam: Nookworks' Mixed Amalgam is not spun (the user: an amalgam is not what a centrifuge separates), not
     * taken in, not shown in JEI; Nookworks' own distillation of it is untouched.
     */
    static void noAmalgam(GameTestHelper helper) {
        ItemStack amalgam = new ItemStack(ModItems.TRACE_AMALGAM.get());
        check(helper, Spin.of(amalgam) == null && !CentrifugeBlockEntity.takes(CentrifugeBlockEntity.INPUT, amalgam), "a Mixed Amalgam is not spun");
        check(helper, !TecGameTests.jei() || ProcessCategory.centrifuge().stream().noneMatch(recipe -> recipe.inputs().stream().flatMap(List::stream)
                .anyMatch(stack -> stack.is(ModItems.TRACE_AMALGAM.get()))), "nor shown in JEI");
        check(helper, net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet().stream()
                .noneMatch(id -> id.getNamespace().equals(dev.nooktech.NookTech.MODID) && id.getPath().contains("amalgam")), "the add-on has no amalgam of its own");
        MercuryRecipes.Distillation mixed = MercuryRecipes.distillation(amalgam);
        check(helper, mixed != null && mixed.velariumChance() > 0, "Nookworks' own distillation of it stands: " + mixed);
        helper.succeed();
    }

    /**
     * Dear to build, of the end-game parts (DECISIONS, "End-game parts, 0.3.0"): a Forged Rotor, an Armature, two
     * Precision Bearings, three blocks of steel for its casing, the cauldron bowl and the Reinforced Machine Chassis - no
     * diamond.
     */
    static void recipe(GameTestHelper helper) {
        JsonObject recipe = DataTests.read("/data/nooktech/recipe/centrifuge.json");
        Map<Character, String> key = new java.util.HashMap<>();
        recipe.getAsJsonObject("key").entrySet().forEach(entry -> key.put(entry.getKey().charAt(0), entry.getValue().getAsString()));
        Map<String, Integer> counts = new java.util.HashMap<>();
        for (JsonElement row : recipe.getAsJsonArray("pattern")) {
            for (char c : row.getAsString().toCharArray()) {
                if (c != ' ') {
                    counts.merge(key.get(c), 1, Integer::sum);
                }
            }
        }
        check(helper, counts.getOrDefault("nooktech:forged_rotor", 0) == 1 && counts.getOrDefault("nooktech:armature", 0) == 1
                && counts.getOrDefault("nooktech:precision_bearing", 0) == 2 && counts.getOrDefault("#c:storage_blocks/steel", 0) == 3
                && counts.getOrDefault("minecraft:cauldron", 0) == 1 && counts.getOrDefault("nooktech:reinforced_machine_chassis", 0) == 1
                && !counts.containsKey("minecraft:diamond"), "rotor, motor, two bearings, three steel blocks, a cauldron, the chassis: " + counts);
        check(helper, recipe.has("neoforge:conditions"), "kept behind its parts");
        helper.succeed();
    }

    /**
     * Two Scrap give an Iron Dust and two copper nuggets, a third left waiting for its second; four Crude Salt eight Salt and a Limestone Powder (a quarter each,
     * built up); an Oil Cake fifty mB of vegetable oil into its tank and nothing into the chest. What they took counts to
     * their owner as spun, two Scrap, four Crude Salt and the Oil Cake; no Velarium Dust.
     */
    static void others(GameTestHelper helper) {
        BlockPos scrapAt = new BlockPos(1, 2, 1);
        BlockPos saltAt = new BlockPos(3, 2, 1);
        BlockPos cakeAt = new BlockPos(5, 2, 1);
        CentrifugeBlockEntity scrap = centrifuge(helper, scrapAt, true, true);
        CentrifugeBlockEntity salt = centrifuge(helper, saltAt, true, true);
        CentrifugeBlockEntity cake = centrifuge(helper, cakeAt, true, true);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        for (CentrifugeBlockEntity each : List.of(scrap, salt, cake)) {
            each.setItem(CentrifugeBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
            each.setOwner(owner.getUUID());
        }
        scrap.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(dev.nookworks.registry.ModRecycling.SCRAP.get(), 3));
        salt.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(ModItems.CRUDE_SALT.get(), 4));
        cake.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(ModOil.OIL_CAKE.get()));
        helper.succeedWhen(() -> {
            ChestBlockEntity scrapChest = chest(helper, scrapAt);
            ChestBlockEntity saltChest = chest(helper, saltAt);
            check(helper, countIn(scrapChest, TecItems.IRON_DUST.get()) == Spin.SCRAP_IRON_DUST
                    && countIn(scrapChest, Items.COPPER_NUGGET) == Spin.SCRAP_COPPER_NUGGETS, "two Scrap: an Iron Dust and two copper nuggets");
            check(helper, scrap.getItem(CentrifugeBlockEntity.INPUT).getCount() == 1 && scrap.machineStatus() == TecStatus.MISSING_INGREDIENTS,
                    "the third waits for its second: " + scrap.machineStatus());
            check(helper, countIn(saltChest, ModItems.SALT.get()) == 8 && countIn(saltChest, TecItems.LIMESTONE_POWDER.get()) == 1
                    && salt.limestoneShare() == 0, "four Crude Salt: eight Salt and a Limestone Powder");
            check(helper, cake.oilStored() == 50 && cake.getItem(CentrifugeBlockEntity.INPUT).isEmpty()
                    && chest(helper, cakeAt).isEmpty(), "an Oil Cake: 50 mB of oil in its tank: " + cake.oilStored());
            check(helper, TecStats.value(owner, TecStats.CENTRIFUGED) == 2 + 4 + 1 && TecStats.value(owner, TecStats.VELARIUM_DUST_MADE) == 0,
                    "seven spun counted, no dust: " + TecStats.value(owner, TecStats.CENTRIFUGED) + ", " + TecStats.value(owner, TecStats.VELARIUM_DUST_MADE));
        });
    }

    /**
     * Its oil goes out of a side into one of Nookworks' Copper Tanks; a pipe's push puts none in (the tank is drawn from
     * only); an empty bucket or glass bottle used on it draws none (the rule of 2026-11-08: nothing drawn by a click on a
     * machine) - the click goes on to its screen, whose gauge draws it.
     */
    static void oilOut(GameTestHelper helper) {
        BlockPos piped = new BlockPos(1, 1, 1);
        CentrifugeBlockEntity out = centrifuge(helper, piped, false, false);
        out.primeOil(300);
        helper.setBlock(piped.east(), ModBlocks.COPPER_TANK.get());
        BlockPos clicked = new BlockPos(4, 1, 4);
        CentrifugeBlockEntity drawn = centrifuge(helper, clicked, false, false);
        drawn.primeOil(1_500);
        var side = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(clicked), Direction.WEST);
        try (Transaction pour = Transaction.openRoot()) {
            check(helper, side != null && side.insert(FluidResource.of(OilFluids.SOURCE.get()), 100, pour) == 0, "a pipe pours no oil in");
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(clicked);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        Function<ItemStack, ItemStack> click = stack -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            helper.getBlockState(clicked).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
            return player.getItemInHand(InteractionHand.MAIN_HAND);
        };
        ItemStack bucket = click.apply(new ItemStack(Items.BUCKET));
        check(helper, bucket.is(Items.BUCKET) && drawn.oilStored() == 1_500, "no bucket drawn: " + bucket + ", " + drawn.oilStored());
        ItemStack bottle = click.apply(new ItemStack(Items.GLASS_BOTTLE));
        check(helper, bottle.is(Items.GLASS_BOTTLE) && drawn.oilStored() == 1_500, "no bottle drawn: " + bottle + ", " + drawn.oilStored());
        helper.runAfterDelay(20, () -> {
            var tank = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(piped.east()), Direction.WEST);
            int inTank = tank == null ? 0 : tank.getAmountAsInt(0);
            check(helper, out.oilStored() == 0 && inTank == 300, "its oil went out into the tank beside it: " + out.oilStored() + " left, " + inTank + " there");
            helper.succeed();
        });
    }

    /** With its tank too full for an Oil Cake's oil, it waits, the cake kept, and says so. */
    static void tankFull(GameTestHelper helper) {
        CentrifugeBlockEntity centrifuge = centrifuge(helper, new BlockPos(2, 2, 2), true, true);
        centrifuge.primeOil(CentrifugeBlockEntity.TANK - 10);
        centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(ModOil.OIL_CAKE.get()));
        helper.runAfterDelay(10, () -> {
            check(helper, centrifuge.machineStatus() == TecStatus.TANK_FULL, "its tank full: " + centrifuge.machineStatus());
            check(helper, centrifuge.getItem(CentrifugeBlockEntity.INPUT).getCount() == 1, "the cake kept");
            helper.succeed();
        });
    }

    /**
     * Its lamp - which the rotor spins by - lit while it works and dark a while after it runs dry; the rotor gathering
     * speed to its top in a second and running down more slowly after, as a heavy rotor does.
     */
    static void rotor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        CentrifugeBlockEntity centrifuge = centrifuge(helper, pos, true, true);
        centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(dev.nookworks.registry.ModRecycling.SCRAP.get(), 2));
        float speed = 0;
        int up = 0;
        while (speed < CentrifugeBlockEntity.ROTOR_TOP) {
            speed = CentrifugeBlockEntity.nextSpeed(speed, true);
            up++;
        }
        int down = 0;
        while (speed > 0) {
            speed = CentrifugeBlockEntity.nextSpeed(speed, false);
            down++;
        }
        check(helper, up == 20 && down > up, "up to speed in a second, down more slowly: " + up + ", " + down);
        helper.runAfterDelay(20, () -> check(helper, helper.getBlockState(pos).getValue(MachineBlockEntity.RUNNING),
                "spinning while it works"));
        helper.runAfterDelay(130, () -> {
            check(helper, centrifuge.getItem(CentrifugeBlockEntity.INPUT).isEmpty(), "its scrap spun");
            check(helper, !helper.getBlockState(pos).getValue(MachineBlockEntity.RUNNING), "at rest once it has stood idle a while");
            helper.succeed();
        });
    }

    /** A Scrap in eighty ticks at 80 FE/t; a diamond gear four times as fast at 5.6 times the power. */
    static void faster(GameTestHelper helper) {
        CentrifugeBlockEntity centrifuge = centrifuge(helper, new BlockPos(2, 2, 2), false, false);
        centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(dev.nookworks.registry.ModRecycling.SCRAP.get()));
        double plain = centrifuge.itemsPerTick();
        check(helper, Math.abs(plain - 1.0 / CentrifugeBlockEntity.job(Spin.SCRAP)) < 1e-9 && centrifuge.guiEnergyRate() == 80,
                "an item in eighty ticks at 80 FE/t: " + plain + ", " + centrifuge.guiEnergyRate());
        centrifuge.setItem(CentrifugeBlockEntity.GEAR, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, Math.abs(centrifuge.itemsPerTick() - plain * 4) < 1e-9, "a diamond gear spins four times as fast: " + centrifuge.itemsPerTick());
        check(helper, Math.abs(centrifuge.energyPerTick() - 80 * 5.6) < 0.01, "at 5.6 times the power: " + centrifuge.energyPerTick());
        helper.succeed();
    }

    /** Its input takes what it spins and nothing else, its fitting a speed gear; below, only its results come out. */
    static void takes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        CentrifugeBlockEntity centrifuge = centrifuge(helper, pos, false, false);
        for (Spin spin : Spin.values()) {
            check(helper, centrifuge.canPlaceItem(CentrifugeBlockEntity.INPUT, new ItemStack(spin.input())), spin + " goes in");
        }
        check(helper, !centrifuge.canPlaceItem(CentrifugeBlockEntity.INPUT, new ItemStack(Items.COBBLESTONE))
                && !centrifuge.canPlaceItem(CentrifugeBlockEntity.INPUT, new ItemStack(Items.GRAVEL))
                && !centrifuge.canPlaceItem(CentrifugeBlockEntity.INPUT, new ItemStack(ModItems.TRACE_AMALGAM.get())),
                "nothing it does not spin: no plain gravel, no amalgam");
        check(helper, centrifuge.canPlaceItem(CentrifugeBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get())), "its fitting takes a gear");
        centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(TecItems.SLAG.get()));
        centrifuge.setItem(CentrifugeBlockEntity.FIRST_RESULT, new ItemStack(TecItems.VELARIUM_DUST.get()));
        check(helper, !centrifuge.canTakeItemThroughFace(CentrifugeBlockEntity.INPUT, new ItemStack(TecItems.SLAG.get()), Direction.DOWN)
                && centrifuge.canTakeItemThroughFace(CentrifugeBlockEntity.FIRST_RESULT, new ItemStack(TecItems.VELARIUM_DUST.get()), Direction.DOWN)
                && !centrifuge.canTakeItemThroughFace(CentrifugeBlockEntity.FIRST_RESULT, new ItemStack(TecItems.VELARIUM_DUST.get()), Direction.UP),
                "only its results, only from below");
        helper.succeed();
    }

    /** The dust built up and the oil in its tank are kept through a save. */
    static void saved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        CentrifugeBlockEntity centrifuge = centrifuge(helper, pos, false, false);
        centrifuge.primeVelarium(5);
        centrifuge.primeOil(750);
        CentrifugeBlockEntity loaded = SaveTests.reload(helper, pos, CentrifugeBlockEntity.class);
        check(helper, loaded.velariumShare() == 5 && loaded.oilStored() == 750, "kept: " + loaded.velariumShare() + ", " + loaded.oilStored());
        check(helper, Move.extractExactly(loaded.fluids(), FluidResource.of(OilFluids.SOURCE.get()), 250), "and its oil still drawn");
        helper.succeed();
    }

    /**
     * Broken by a bare hand (a keeper), its item keeps its power and its vegetable oil, as Nookworks' machines keep theirs,
     * and the Velarium Dust and Limestone Powder built up toward the next whole one (lost before: up to five sixths of a
     * dust a move); set down again, it has all four back.
     */
    static void keeps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        CentrifugeBlockEntity centrifuge = centrifuge(helper, pos, false, false);
        centrifuge.primeVelarium(5);
        centrifuge.primeLimestone(3);
        centrifuge.primeOil(750);
        centrifuge.energy().set(12_345);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, player.hasCorrectToolForDrops(helper.getBlockState(pos)), "a bare hand gets it");
        player.gameMode.destroyBlock(helper.absolutePos(pos));
        ItemStack dropped = helper.getEntities(EntityTypes.ITEM, pos, 2.0).stream().map(item -> item.getItem())
                .filter(stack -> stack.is(TecItems.CENTRIFUGE.get())).findFirst().orElse(ItemStack.EMPTY);
        check(helper, !dropped.isEmpty(), "it dropped");
        check(helper, Integer.valueOf(5).equals(dropped.get(TecComponents.VELARIUM_DUST_SIXTHS.get()))
                && Integer.valueOf(3).equals(dropped.get(TecComponents.LIMESTONE_PROGRESS.get())), "its item keeps the dust and powder built up");
        check(helper, Integer.valueOf(12_345).equals(dropped.get(ModDataComponents.HELD_ENERGY.get())), "and its power: " + dropped.get(ModDataComponents.HELD_ENERGY.get()));
        check(helper, dropped.has(ModDataComponents.HELD_FLUIDS.get()) && dropped.getMaxStackSize() == 1, "and its oil, one to a stack");
        CentrifugeBlockEntity again = centrifuge(helper, pos, false, false);
        again.applyComponentsFromItemStack(dropped);
        check(helper, again.velariumShare() == 5 && again.limestoneShare() == 3, "set down, the dust and powder back: " + again.velariumShare() + ", "
                + again.limestoneShare());
        check(helper, again.oilStored() == 750 && again.energy().getAmountAsLong() == 12_345, "and the oil and power: " + again.oilStored() + ", "
                + again.energy().getAmountAsLong());
        helper.succeed();
    }

    /**
     * A save from before the gravels counted the dust in eighteenths (velarium_dust_progress): loaded, it stands at the
     * sixths it had whole (fourteen eighteenths, four sixths), and saves in sixths from then on.
     */
    static void oldSave(GameTestHelper helper) {
        CentrifugeBlockEntity centrifuge = centrifuge(helper, new BlockPos(2, 2, 2), false, false);
        var registries = helper.getLevel().registryAccess();
        net.minecraft.nbt.CompoundTag tag = centrifuge.saveWithoutMetadata(registries);
        check(helper, tag.contains("velarium_dust_sixths") && !tag.contains("velarium_dust_progress"), "it saves sixths: " + tag.keySet());
        tag.remove("velarium_dust_sixths");
        tag.putInt("velarium_dust_progress", 14);
        centrifuge.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, tag));
        check(helper, centrifuge.velariumShare() == 4, "fourteen eighteenths are four sixths: " + centrifuge.velariumShare());
        helper.succeed();
    }
}

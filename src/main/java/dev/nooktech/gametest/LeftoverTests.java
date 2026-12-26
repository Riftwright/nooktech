package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.google.gson.JsonObject;

import dev.nooktech.TecParts;
import dev.nooktech.compat.recipes.ProcessPages;
import dev.nooktech.compat.recipes.TecPages;
import dev.nooktech.machine.Renewables;
import dev.nooktech.registry.TecItems;
import dev.nookworks.feature.Features;
import dev.nookworks.feature.WorldFeatures;
import dev.nookworks.registry.ModItems;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What the review before the 1.15.0 round left for later (PLAN, "Not mended"), mended on 2026-12-25: with a part of
 * Nookworks' left out by a pack or a world, a thing stood shown or loaded where nothing came of it.
 */
final class LeftoverTests {
    private LeftoverTests() {}

    static void register() {
        test("leftover_a_pressing_is_shown_only_while_its_gear_can_be_had", LeftoverTests::gearlessPages);
        test("leftover_the_reinforced_mob_bottles_recipe_goes_with_fine_glass", LeftoverTests::bottle);
    }

    /**
     * The Compressor's pressings that ask for a speed gear - Graphite's Diamond under a velarium one, Hardened Steel's
     * Forged Rotor under a netherite one or better - are shown (JEI, REI) while such a gear can be had: with Nookworks'
     * velarium left out the Diamond's goes and the rotor's stays, with its sorting left out both go; what asks for no
     * gear stays. The Compressor itself presses as before for one who holds a gear from before.
     */
    static void gearlessPages(GameTestHelper helper) {
        Predicate<Item> shown = result -> ProcessPages.pressing().stream().anyMatch(page -> page.outputs().stream().anyMatch(stack -> stack.is(result)));
        Item rotor = TecItems.FORGED_ROTOR.get();
        ItemStack graphite = new ItemStack(TecItems.GRAPHITE.get());
        check(helper, shown.test(Items.DIAMOND) && shown.test(rotor), "with every part on, both gated pressings are shown");
        WorldFeatures.Choice was = WorldFeatures.current();
        try {
            WorldFeatures.restore(new WorldFeatures.Choice(null, Map.of("velarium", false)));
            check(helper, !Features.enabled(ModItems.VELARIUM_SORTER_GEAR.get()) && Features.enabled(ModItems.NETHERITE_SORTER_GEAR.get()),
                    "Nookworks' velarium left out takes the velarium gear, not the netherite one");
            check(helper, !shown.test(Items.DIAMOND), "the Diamond's pressing, under a gear none can make, is not shown");
            check(helper, shown.test(rotor), "the rotor's, under a netherite gear, still is");
            WorldFeatures.restore(new WorldFeatures.Choice(null, Map.of("sorting", false)));
            check(helper, !Features.enabled(ModItems.VELARIUM_SORTER_GEAR.get()) && !Features.enabled(ModItems.NETHERITE_SORTER_GEAR.get()),
                    "Nookworks' sorting left out takes every gear");
            check(helper, !shown.test(Items.DIAMOND) && !shown.test(rotor), "neither gated pressing is shown");
            check(helper, shown.test(TecItems.IRON_PELLETS.get()) && shown.test(TecItems.LIMESTONE_LUMP.get()), "what asks for no gear stays shown");
            check(helper, Renewables.pressed().containsKey(TecItems.GRAPHITE.get()) && Renewables.gate(graphite) == Renewables.Gate.VELARIUM,
                    "the Compressor still presses Graphite under a gear held from before");
            for (String part : List.of("redstone", "sorting", "velarium", "recycling")) {
                WorldFeatures.restore(new WorldFeatures.Choice(null, Map.of(part, false)));
                boolean velarium = Features.enabled(ModItems.VELARIUM_SORTER_GEAR.get());
                boolean netherite = velarium || Features.enabled(ModItems.NETHERITE_SORTER_GEAR.get());
                boolean compressor = Features.enabled(TecParts.NOOKWORKS_RECYCLING);
                check(helper, shown.test(Items.DIAMOND) == (velarium && compressor) && shown.test(rotor) == (netherite && compressor),
                        "without Nookworks' " + part + ", each is shown as its gear is had: velarium " + velarium + ", netherite " + netherite);
            }
        } finally {
            WorldFeatures.restore(was);
        }
        check(helper, shown.test(Items.DIAMOND) && shown.test(rotor), "and with the parts on again, both are shown again");
        helper.succeed();
    }

    /**
     * The Reinforced Mob Bottle - Nookworks' bottle with the add-on's mark, shown in the tab and the recipe viewers while
     * Fine Glass can be had - has its recipe and its unlock loaded exactly then: with Nookworks' Sealed Retort left out
     * (no Fine Glass melted) both go with it, as a recipe making a thing of the add-on's own does. Each names what it
     * cannot be made without.
     */
    static void bottle(GameTestHelper helper) {
        JsonObject recipe = DataTests.read("/data/nooktech/recipe/reinforced_mob_bottle.json");
        JsonObject unlock = DataTests.read(ProgressTests.unlockOf("reinforced_mob_bottle"));
        check(helper, recipe != null && unlock != null, "the recipe and its unlock are there");
        check(helper, String.valueOf(recipe.get("neoforge:conditions")).equals(String.valueOf(unlock.get("neoforge:conditions"))),
                "the unlock stands behind the recipe's conditions");
        List<String> under = TecParts.madeOf(TecItems.FINE_GLASS.get());
        check(helper, !under.isEmpty() && under.stream().allMatch(String.valueOf(recipe.get("neoforge:conditions"))::contains)
                && String.valueOf(recipe.get("neoforge:conditions")).contains("nookworks:mob_bottle"),
                "its conditions name the bottle and what Fine Glass is made of: " + under);
        check(helper, ProgressTests.holdsNow(recipe) && !TecPages.extraEntries().isEmpty(), "with every part on it is loaded, and the bottle shown");
        WorldFeatures.Choice was = WorldFeatures.current();
        try {
            for (String part : List.of(TecParts.NOOKWORKS_RETORT, TecParts.NOOKWORKS_ELECTROLYTIC_CELL, "mob_bottle")) {
                WorldFeatures.restore(new WorldFeatures.Choice(null, Map.of(part, false)));
                check(helper, !ProgressTests.holdsNow(recipe) && !ProgressTests.holdsNow(unlock), "without Nookworks' " + part + " neither is loaded");
            }
            WorldFeatures.restore(new WorldFeatures.Choice(null, Map.of(TecParts.NOOKWORKS_RETORT, false)));
            check(helper, !TecParts.enabled(TecItems.FINE_GLASS.get()) && TecPages.extraEntries().isEmpty(),
                    "without the Sealed Retort no Fine Glass is had, and the bottle is not shown");
        } finally {
            WorldFeatures.restore(was);
        }
        check(helper, ProgressTests.holdsNow(recipe) && !TecPages.extraEntries().isEmpty(), "and with the parts on again, loaded and shown again");
        helper.succeed();
    }
}

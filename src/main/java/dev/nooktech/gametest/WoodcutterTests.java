package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.woodcutting.WoodcutterBlockEntity;
import dev.nooktech.woodcutting.WoodcutterMenu;
import dev.nooktech.woodcutting.Woodcutting;
import dev.nooktech.woodcutting.Woodcutting.Shape;
import dev.nooktech.woodcutting.Woodcutting.Side;
import dev.nookworks.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * The Woodcutter: its table read off the game's own recipes - every vanilla wood and Nookworks' furniture, at rates worth
 * the wood; logs and planks set apart, as it comes a log stripped and planks into slabs; set to a shape, each wood cut
 * in its own kind; to one wood, that thing alone and nothing else taken in; a cut of several planks waiting for them;
 * wood a new setting does not cut handed down; waiting for room and for power; its settings kept through a save, and
 * one saved before they were set apart read; its screen told what can be made, and setting it by its buttons; its hood
 * closed by a Loading Arm on it; its draw, and a gear's speed.
 */
final class WoodcutterTests {
    static void register() {
        test("woodcutter_table_cuts_every_wood_at_rates_worth_the_wood", WoodcutterTests::table);
        test("woodcutter_counts_a_logs_planks_by_a_recipe_of_one_log", WoodcutterTests::oneLog);
        test("woodcutter_counts_each_logs_planks_by_its_own_recipe", WoodcutterTests::eachLog);
        test("woodcutter_cuts_each_log_into_its_own_trees_wood_where_two_trees_make_the_same_planks", WoodcutterTests::twoTrees);
        test("woodcutter_tells_furniture_by_nookworks_tags", WoodcutterTests::furnitureByTag);
        test("woodcutter_as_it_comes_strips_logs_and_slabs_planks", 160, WoodcutterTests::standard);
        test("woodcutter_set_by_shape_cuts_each_wood_in_its_own_kind", 200, WoodcutterTests::byShape);
        test("woodcutter_set_to_one_wood_takes_only_what_makes_that", WoodcutterTests::byName);
        test("woodcutter_hands_down_wood_its_new_setting_does_not_cut", 60, WoodcutterTests::handsDown);
        test("woodcutter_waits_for_room_and_for_power", 120, WoodcutterTests::waits);
        test("woodcutter_keeps_its_settings_through_a_save", WoodcutterTests::saved);
        test("woodcutter_screen_is_told_what_can_be_made_and_sets_by_its_buttons", WoodcutterTests::screen);
        test("woodcutter_closes_its_hood_under_a_loading_arm", WoodcutterTests::hood);
        test("low_machines_carry_their_frame_up_under_a_loading_arm", WoodcutterTests::armFrames);
        test("woodcutter_draws_as_the_auto_crafter_and_a_gear_speeds_it", WoodcutterTests::rates);
    }

    private static WoodcutterBlockEntity cutter(GameTestHelper helper, BlockPos pos, boolean chest, boolean powered) {
        if (chest) {
            helper.setBlock(pos.below(), Blocks.CHEST);
        }
        helper.setBlock(pos, TecBlocks.WOODCUTTER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        WoodcutterBlockEntity cutter = helper.getBlockEntity(pos, WoodcutterBlockEntity.class);
        if (powered) {
            cutter.energy().set((int) cutter.energy().getCapacityAsLong());
        }
        return cutter;
    }

    private static int countIn(Container container, Item item) {
        int count = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).is(item)) {
                count += container.getItem(i).getCount();
            }
        }
        return count;
    }

    private static Item nookworks(String name) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("nookworks", name));
    }

    /**
     * A recipe another mod might bring, read as the game reads a data pack's. The table reads recipes in their ids'
     * order, a path before its namespace: {@code path} says where among the game's own it comes.
     */
    private static net.minecraft.world.item.crafting.RecipeHolder<?> recipe(GameTestHelper helper, String path, String json) {
        net.minecraft.world.item.crafting.Recipe<?> recipe = net.minecraft.world.item.crafting.Recipe.CODEC.parse(
                helper.getLevel().registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                com.google.gson.JsonParser.parseString(json)).getOrThrow().value();
        return new net.minecraft.world.item.crafting.RecipeHolder<>(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.RECIPE, net.minecraft.resources.Identifier.fromNamespaceAndPath("aaa", path)), recipe);
    }

    /**
     * Another mod's planks recipe of four oak logs for sixteen planks, its id before vanilla's: a log still cuts to four
     * planks, as vanilla's recipe of one log says (the review of 2026-12-05: it read sixteen to a log).
     */
    static void oneLog(GameTestHelper helper) {
        List<net.minecraft.world.item.crafting.RecipeHolder<?>> recipes = new java.util.ArrayList<>(helper.getLevel().getServer().getRecipeManager().getRecipes());
        recipes.add(recipe(helper, "oak_logs_by_four_into_planks", "{\"type\": \"minecraft:crafting_shapeless\", "
                + "\"ingredients\": [\"minecraft:oak_log\", \"minecraft:oak_log\", \"minecraft:oak_log\", \"minecraft:oak_log\"], "
                + "\"result\": {\"id\": \"minecraft:oak_planks\", \"count\": 16}}"));
        Woodcutting.Table table = Woodcutting.read(recipes);
        expect(helper, table, Items.OAK_LOG, Shape.PLANKS, Items.OAK_PLANKS, 1, 4);
        expect(helper, table, Items.OAK_LOG, Shape.STAIRS, Items.OAK_STAIRS, 1, 4);
        helper.succeed();
    }

    /**
     * Another mod's log that makes two oak planks - as a block of bamboo makes two of bamboo's - by a recipe whose id
     * comes before vanilla's: that log is cut into two, and into what two planks make; an oak log still into four. One
     * figure kept for the planks, the first recipe's, an oak log made two (2026-12-26; the user: 「直していい」). Nookworks'
     * dawnwood stands in for the other mod's log.
     */
    static void eachLog(GameTestHelper helper) {
        Item dawnLog = nookworks("dawnwood_log");
        List<net.minecraft.world.item.crafting.RecipeHolder<?>> recipes = new java.util.ArrayList<>(helper.getLevel().getServer().getRecipeManager().getRecipes());
        recipes.add(recipe(helper, "dawnwood_logs_into_oak_planks", "{\"type\": \"minecraft:crafting_shapeless\", "
                + "\"ingredients\": [\"#nookworks:dawnwood_logs\"], \"result\": {\"id\": \"minecraft:oak_planks\", \"count\": 2}}"));
        Woodcutting.Table table = Woodcutting.read(recipes);
        expect(helper, table, dawnLog, Shape.PLANKS, Items.OAK_PLANKS, 1, 2);
        expect(helper, table, dawnLog, Shape.STAIRS, Items.OAK_STAIRS, 1, 2);
        expect(helper, table, Items.OAK_LOG, Shape.PLANKS, Items.OAK_PLANKS, 1, 4);
        expect(helper, table, Items.OAK_LOG, Shape.STAIRS, Items.OAK_STAIRS, 1, 4);
        expect(helper, table, Items.OAK_WOOD, Shape.PLANKS, Items.OAK_PLANKS, 1, 4);
        expect(helper, table, Items.BAMBOO_BLOCK, Shape.PLANKS, Items.BAMBOO_PLANKS, 1, 2);
        // a log with no wood of its own, worth two oak planks: none of the oak's own shapes, each worth a log of four
        List<net.minecraft.world.item.crafting.RecipeHolder<?>> small = new java.util.ArrayList<>(helper.getLevel().getServer().getRecipeManager().getRecipes());
        small.add(recipe(helper, "bamboo_block_into_oak_planks", "{\"type\": \"minecraft:crafting_shapeless\", "
                + "\"ingredients\": [\"minecraft:bamboo_block\"], \"result\": {\"id\": \"minecraft:oak_planks\", \"count\": 2}}"));
        Woodcutting.Table lesser = Woodcutting.read(small);
        expect(helper, lesser, Items.BAMBOO_BLOCK, Shape.PLANKS, Items.OAK_PLANKS, 1, 2);
        for (Shape shape : List.of(Shape.WOOD, Shape.STRIPPED_WOOD, Shape.SHELF, Shape.SUPPORT)) {
            check(helper, lesser.cut(Items.BAMBOO_BLOCK, shape, null) == null,
                    "a block of bamboo worth two oak planks is not cut to the oak's " + shape + ", worth four: " + lesser.cut(Items.BAMBOO_BLOCK, shape, null));
        }
        expect(helper, lesser, Items.OAK_LOG, Shape.WOOD, Items.OAK_WOOD, 1, 1);
        helper.succeed();
    }

    /**
     * Two trees whose logs make the same planks, as another mod's cork oak makes oak planks beside the oak (Nook Cask &
     * Cup's; found by Nookworks' session, 2026-12-26: an oak log cut to wood came out cork oak wood, whose recipe's
     * name comes first, and with it the cork an axe strips from that). Nookworks' dawnwood stands in for the other
     * mod's tree, by a recipe that makes oak planks of its logs, its id before the one for dawnwood planks; a block of
     * bamboo, made oak planks the same way, for a third tree with no wood of its own.
     * <p>
     * Each log is cut into its own tree's wood, stripped wood, shelf and support; what the planks are cut into is the
     * planks'. The tree with nothing of its own takes the planks' own mod's - the oak's, though there are two woods to
     * choose between. As the cork oak is - a wood and a stripped wood of its own, no shelf and no support - the other
     * mod's log is cut to its own wood and to the oak's shelf and support. Where the planks' own trees have none of a
     * thing, the one the others have.
     */
    static void twoTrees(GameTestHelper helper) {
        Item dawnLog = nookworks("dawnwood_log");
        Item dawnWood = nookworks("dawnwood_wood");
        Item dawnStrippedLog = nookworks("stripped_dawnwood_log");
        Item dawnStrippedWood = nookworks("stripped_dawnwood_wood");
        List<net.minecraft.world.item.crafting.RecipeHolder<?>> recipes = new java.util.ArrayList<>(helper.getLevel().getServer().getRecipeManager().getRecipes());
        recipes.add(recipe(helper, "dawnwood_logs_into_oak_planks", "{\"type\": \"minecraft:crafting_shapeless\", "
                + "\"ingredients\": [\"#nookworks:dawnwood_logs\"], \"result\": {\"id\": \"minecraft:oak_planks\", \"count\": 4}}"));
        recipes.add(recipe(helper, "bamboo_block_into_oak_planks", "{\"type\": \"minecraft:crafting_shapeless\", "
                + "\"ingredients\": [\"minecraft:bamboo_block\"], \"result\": {\"id\": \"minecraft:oak_planks\", \"count\": 4}}"));
        Woodcutting.Table table = Woodcutting.read(recipes);
        expect(helper, table, Items.OAK_LOG, Shape.WOOD, Items.OAK_WOOD, 1, 1);
        expect(helper, table, Items.OAK_LOG, Shape.STRIPPED_WOOD, Items.STRIPPED_OAK_WOOD, 1, 1);
        expect(helper, table, Items.OAK_WOOD, Shape.WOOD, Items.OAK_WOOD, 1, 1);
        expect(helper, table, Items.OAK_WOOD, Shape.STRIPPED_WOOD, Items.STRIPPED_OAK_WOOD, 1, 1);
        expect(helper, table, Items.STRIPPED_OAK_LOG, Shape.WOOD, Items.STRIPPED_OAK_WOOD, 1, 1);
        expect(helper, table, Items.OAK_LOG, Shape.SHELF, Items.OAK_SHELF, 1, 1);
        expect(helper, table, Items.OAK_LOG, Shape.SUPPORT, nookworks("oak_support"), 1, 2);
        expect(helper, table, dawnLog, Shape.STRIP, dawnStrippedLog, 1, 1);
        expect(helper, table, dawnLog, Shape.WOOD, dawnWood, 1, 1);
        expect(helper, table, dawnLog, Shape.STRIPPED_WOOD, dawnStrippedWood, 1, 1);
        expect(helper, table, dawnWood, Shape.WOOD, dawnWood, 1, 1);
        expect(helper, table, dawnStrippedLog, Shape.WOOD, dawnStrippedWood, 1, 1);
        expect(helper, table, dawnLog, Shape.SHELF, nookworks("dawnwood_shelf"), 1, 1);
        expect(helper, table, dawnLog, Shape.SUPPORT, nookworks("dawnwood_support"), 1, 2);
        expect(helper, table, dawnLog, Shape.PLANKS, Items.OAK_PLANKS, 1, 4);
        expect(helper, table, dawnLog, Shape.STAIRS, Items.OAK_STAIRS, 1, 4);
        check(helper, table.cut(Items.OAK_LOG, Shape.WOOD, dawnWood) == null && table.cut(dawnLog, Shape.WOOD, Items.OAK_WOOD) == null,
                "set to one tree's wood, the other tree's log is not cut to it");
        // the third tree has nothing of its own: the planks' own mod's, of the two there are
        expect(helper, table, Items.BAMBOO_BLOCK, Shape.PLANKS, Items.OAK_PLANKS, 1, 4);
        expect(helper, table, Items.BAMBOO_BLOCK, Shape.WOOD, Items.OAK_WOOD, 1, 1);
        expect(helper, table, Items.BAMBOO_BLOCK, Shape.STRIPPED_WOOD, Items.STRIPPED_OAK_WOOD, 1, 1);
        expect(helper, table, Items.BAMBOO_BLOCK, Shape.SHELF, Items.OAK_SHELF, 1, 1);
        expect(helper, table, Items.BAMBOO_BLOCK, Shape.SUPPORT, nookworks("oak_support"), 1, 2);
        // the rows the screen and the recipe pages list: a wood is made of its own tree's logs
        for (Woodcutting.Made made : table.made()) {
            if (made.shape() == Shape.WOOD && made.result() == Items.OAK_WOOD) {
                check(helper, Set.copyOf(made.inputs()).equals(Set.of(Items.OAK_LOG, Items.OAK_WOOD, Items.BAMBOO_BLOCK)), "oak wood's row: " + made.inputs());
            } else if (made.shape() == Shape.WOOD && made.result() == dawnWood) {
                check(helper, Set.copyOf(made.inputs()).equals(Set.of(dawnLog, dawnWood)), "the other tree's wood's row: " + made.inputs());
            }
        }
        // as the cork oak is: a wood and a stripped wood of its own, no shelf, no support
        recipes.removeIf(holder -> holder.id().identifier().equals(Identifier.fromNamespaceAndPath("nookworks", "dawnwood_shelf"))
                || holder.id().identifier().equals(Identifier.fromNamespaceAndPath("nookworks", "dawnwood_support")));
        Woodcutting.Table bare = Woodcutting.read(recipes);
        expect(helper, bare, dawnLog, Shape.WOOD, dawnWood, 1, 1);
        expect(helper, bare, dawnLog, Shape.STRIPPED_WOOD, dawnStrippedWood, 1, 1);
        expect(helper, bare, dawnLog, Shape.SHELF, Items.OAK_SHELF, 1, 1);
        expect(helper, bare, dawnLog, Shape.SUPPORT, nookworks("oak_support"), 1, 2);
        expect(helper, bare, Items.OAK_LOG, Shape.WOOD, Items.OAK_WOOD, 1, 1);
        expect(helper, bare, Items.OAK_LOG, Shape.SHELF, Items.OAK_SHELF, 1, 1);
        // where the planks' own trees have none of a thing, the one the others have
        List<net.minecraft.world.item.crafting.RecipeHolder<?>> cherry = new java.util.ArrayList<>(helper.getLevel().getServer().getRecipeManager().getRecipes());
        cherry.removeIf(holder -> holder.id().identifier().equals(Identifier.withDefaultNamespace("cherry_shelf")));
        cherry.add(recipe(helper, "dawnwood_logs_into_cherry_planks", "{\"type\": \"minecraft:crafting_shapeless\", "
                + "\"ingredients\": [\"#nookworks:dawnwood_logs\"], \"result\": {\"id\": \"minecraft:cherry_planks\", \"count\": 4}}"));
        Woodcutting.Table others = Woodcutting.read(cherry);
        expect(helper, others, Items.CHERRY_LOG, Shape.WOOD, Items.CHERRY_WOOD, 1, 1);
        expect(helper, others, Items.CHERRY_LOG, Shape.SHELF, nookworks("dawnwood_shelf"), 1, 1);
        helper.succeed();
    }

    /**
     * Furniture is told by Nookworks' tags of it, not by Nookworks' name (the user, 2026-12-24: Nook Endear makes
     * Nookworks' furniture of its own woods under its own name, and none of it could be cut): each of the five shapes
     * has its tag, what is cut to a shape is what its tag holds - every wood's, nothing else - and a wood the first
     * test does not ask is cut at the shapes' rates. No other mod's furniture is on a test server: that an add-on's in
     * the tags is cut is seen in a game beside Nook Endear.
     */
    static void furnitureByTag(GameTestHelper helper) {
        Woodcutting.Table table = Woodcutting.of(helper.getLevel().getServer());
        String[] names = {"chairs", "stools", "benches", "desks", "supports"};
        Shape[] shapes = {Shape.CHAIR, Shape.STOOL, Shape.BENCH, Shape.DESK, Shape.SUPPORT};
        for (int i = 0; i < shapes.length; i++) {
            Shape shape = shapes[i];
            TagKey<Item> tag = shape.tag();
            check(helper, tag != null && tag.location().equals(Identifier.fromNamespaceAndPath("nookworks", names[i])),
                    shape + " is told by the tag nookworks:" + names[i] + ": " + tag);
            Set<Item> tagged = new HashSet<>();
            BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(holder -> tagged.add(holder.value()));
            check(helper, tagged.size() >= 14, "every wood's is in nookworks:" + names[i] + ": " + tagged.size());
            Set<Item> cut = new HashSet<>();
            for (Woodcutting.Made made : table.made()) {
                if (made.shape() == shape) {
                    cut.add(made.result());
                }
            }
            Set<Item> onlyCut = new HashSet<>(cut);
            onlyCut.removeAll(tagged);
            Set<Item> onlyTagged = new HashSet<>(tagged);
            onlyTagged.removeAll(cut);
            check(helper, onlyCut.isEmpty() && onlyTagged.isEmpty(), "what is cut to " + shape + " is what nookworks:" + names[i]
                    + " holds: cut and not in it " + onlyCut + ", in it and not cut " + onlyTagged);
        }
        expect(helper, table, Items.CRIMSON_PLANKS, Shape.CHAIR, nookworks("crimson_chair"), 4, 1);
        expect(helper, table, Items.CRIMSON_PLANKS, Shape.STOOL, nookworks("crimson_stool"), 3, 1);
        expect(helper, table, Items.CRIMSON_PLANKS, Shape.BENCH, nookworks("crimson_bench"), 2, 1);
        expect(helper, table, Items.CRIMSON_PLANKS, Shape.DESK, nookworks("crimson_desk"), 4, 1);
        expect(helper, table, Items.CRIMSON_STEM, Shape.SUPPORT, nookworks("crimson_support"), 1, 2);
        expect(helper, table, Items.CRIMSON_STEM, Shape.CHAIR, nookworks("crimson_chair"), 1, 1);
        expect(helper, table, Items.BAMBOO_PLANKS, Shape.BENCH, nookworks("bamboo_bench"), 2, 1);
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, Woodcutting.Table table, Item input, Shape shape, Item result, int takes, int count) {
        Woodcutting.Cut cut = table.cut(input, shape, null);
        check(helper, cut != null && cut.result() == result && cut.takes() == takes && cut.count() == count,
                takes + " " + input + " cut to " + shape + " gives " + count + " of " + result + ": " + cut);
    }

    /**
     * The table, as the server's recipes give it (the user, 2026-11-23: rates worth the wood, a little gain allowed): oak
     * planks into each piece at its rate - stairs one for one, a slab two, three planks for two doors, two for a
     * trapdoor, one for three sticks, Nookworks' chair of four; a log into what its four planks make, and into its own
     * shapes a log at a time - stripped, its wood, stripped wood, planks, a shelf, two of Nookworks' supports; a
     * stripped log as stripped; bamboo's two planks; nothing that is no wood among what goes in.
     */
    static void table(GameTestHelper helper) {
        Woodcutting.Table table = Woodcutting.of(helper.getLevel().getServer());
        expect(helper, table, Items.OAK_PLANKS, Shape.STAIRS, Items.OAK_STAIRS, 1, 1);
        expect(helper, table, Items.OAK_PLANKS, Shape.SLAB, Items.OAK_SLAB, 1, 2);
        expect(helper, table, Items.OAK_PLANKS, Shape.FENCE, Items.OAK_FENCE, 4, 3);
        expect(helper, table, Items.OAK_PLANKS, Shape.FENCE_GATE, Items.OAK_FENCE_GATE, 3, 1);
        expect(helper, table, Items.OAK_PLANKS, Shape.DOOR, Items.OAK_DOOR, 3, 2);
        expect(helper, table, Items.OAK_PLANKS, Shape.TRAPDOOR, Items.OAK_TRAPDOOR, 2, 1);
        expect(helper, table, Items.OAK_PLANKS, Shape.PRESSURE_PLATE, Items.OAK_PRESSURE_PLATE, 3, 2);
        expect(helper, table, Items.OAK_PLANKS, Shape.BUTTON, Items.OAK_BUTTON, 1, 1);
        expect(helper, table, Items.OAK_PLANKS, Shape.SIGN, Items.OAK_SIGN, 3, 2);
        expect(helper, table, Items.OAK_PLANKS, Shape.STICK, Items.STICK, 1, 3);
        expect(helper, table, Items.BIRCH_PLANKS, Shape.STAIRS, Items.BIRCH_STAIRS, 1, 1);
        expect(helper, table, Items.OAK_PLANKS, Shape.CHAIR, nookworks("oak_chair"), 4, 1);
        expect(helper, table, Items.OAK_PLANKS, Shape.BENCH, nookworks("oak_bench"), 2, 1);
        expect(helper, table, Items.OAK_LOG, Shape.STRIP, Items.STRIPPED_OAK_LOG, 1, 1);
        expect(helper, table, Items.OAK_LOG, Shape.WOOD, Items.OAK_WOOD, 1, 1);
        expect(helper, table, Items.OAK_LOG, Shape.STRIPPED_WOOD, Items.STRIPPED_OAK_WOOD, 1, 1);
        expect(helper, table, Items.OAK_LOG, Shape.PLANKS, Items.OAK_PLANKS, 1, 4);
        expect(helper, table, Items.OAK_LOG, Shape.STAIRS, Items.OAK_STAIRS, 1, 4);
        expect(helper, table, Items.OAK_LOG, Shape.SLAB, Items.OAK_SLAB, 1, 8);
        expect(helper, table, Items.OAK_LOG, Shape.DOOR, Items.OAK_DOOR, 1, 2);
        expect(helper, table, Items.OAK_LOG, Shape.STICK, Items.STICK, 1, 12);
        expect(helper, table, Items.OAK_LOG, Shape.SHELF, Items.OAK_SHELF, 1, 1);
        expect(helper, table, Items.OAK_LOG, Shape.SUPPORT, nookworks("oak_support"), 1, 2);
        expect(helper, table, Items.OAK_WOOD, Shape.PLANKS, Items.OAK_PLANKS, 1, 4);
        expect(helper, table, Items.OAK_WOOD, Shape.STRIP, Items.STRIPPED_OAK_WOOD, 1, 1);
        expect(helper, table, Items.STRIPPED_OAK_LOG, Shape.STRIP, Items.STRIPPED_OAK_LOG, 1, 1);
        expect(helper, table, Items.STRIPPED_OAK_LOG, Shape.WOOD, Items.STRIPPED_OAK_WOOD, 1, 1);
        expect(helper, table, Items.CRIMSON_STEM, Shape.STRIP, Items.STRIPPED_CRIMSON_STEM, 1, 1);
        expect(helper, table, Items.CRIMSON_STEM, Shape.PLANKS, Items.CRIMSON_PLANKS, 1, 4);
        expect(helper, table, Items.BAMBOO_BLOCK, Shape.STRIP, Items.STRIPPED_BAMBOO_BLOCK, 1, 1);
        expect(helper, table, Items.BAMBOO_BLOCK, Shape.PLANKS, Items.BAMBOO_PLANKS, 1, 2);
        expect(helper, table, Items.BAMBOO_BLOCK, Shape.SLAB, Items.BAMBOO_SLAB, 1, 4);
        check(helper, table.cut(Items.BAMBOO_BLOCK, Shape.FENCE_GATE, null) == null, "a block of bamboo's two planks make no gate (three)");
        check(helper, table.cut(Items.OAK_PLANKS, Shape.PLANKS, null) == null && table.cut(Items.OAK_PLANKS, Shape.STRIP, null) == null
                && table.cut(Items.OAK_PLANKS, Shape.SUPPORT, null) == null, "planks make none of a log's own shapes");
        for (Item none : List.of(Items.COBBLESTONE, Items.STICK, Items.IRON_INGOT, Items.OAK_STAIRS, Items.OAK_SLAB, Items.OAK_LEAVES,
                Items.BAMBOO_MOSAIC)) {
            check(helper, table.cuts(none).isEmpty(), none + " is cut to nothing");
        }
        Set<Shape> shapes = new HashSet<>();
        for (Woodcutting.Made one : table.made()) {
            check(helper, !one.inputs().isEmpty() && one.count() >= 1 && one.takes() >= 1, one.result() + " is made of something");
            check(helper, one.side() == Side.LOG || !one.shape().logOnly(), one.result() + " of planks is no log's own shape");
            shapes.add(one.shape());
        }
        check(helper, shapes.size() == Shape.values().length, "something of every shape: " + shapes);
        check(helper, table.cut(Items.OAK_PLANKS, Shape.STAIRS, Items.OAK_STAIRS).result() == Items.OAK_STAIRS
                && table.cut(Items.BIRCH_PLANKS, Shape.STAIRS, Items.OAK_STAIRS) == null, "set to one thing, only that thing's wood");
        helper.succeed();
    }

    /**
     * Never set: a log in comes out stripped, planks come out slabs (the user, 2026-11-23). What it cut counts to its
     * owner, by the things it gave.
     */
    static void standard(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        WoodcutterBlockEntity cutter = cutter(helper, pos, true, true);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        cutter.setOwner(owner.getUUID());
        check(helper, cutter.shape(Side.LOG) == Shape.STRIP && cutter.shape(Side.PLANKS) == Shape.SLAB
                && cutter.target(Side.LOG) == null && cutter.target(Side.PLANKS) == null, "as it comes: logs stripped, planks into slabs");
        cutter.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.SPRUCE_LOG, 2));
        boolean[] second = {false};
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.STRIPPED_SPRUCE_LOG) == 2, "two stripped logs: " + countIn(chest, Items.STRIPPED_SPRUCE_LOG));
            if (!second[0]) {
                second[0] = true;
                cutter.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.SPRUCE_PLANKS, 2));
            }
            check(helper, countIn(chest, Items.SPRUCE_SLAB) == 4, "and four slabs of two planks: " + countIn(chest, Items.SPRUCE_SLAB));
            check(helper, TecStats.value(owner, TecStats.WOOD_CUT) == 6, "six things cut counted: " + TecStats.value(owner, TecStats.WOOD_CUT));
        });
    }

    /**
     * Set to stairs for planks and fences for logs: oak planks become oak stairs, birch birch ones, one for one; a fence
     * takes four planks for three and waits with three in; a log becomes three fences.
     */
    static void byShape(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        WoodcutterBlockEntity cutter = cutter(helper, pos, true, true);
        cutter.choose(Side.PLANKS, Shape.STAIRS, null);
        cutter.choose(Side.LOG, Shape.FENCE, null);
        cutter.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_PLANKS, 2));
        int[] step = {0};
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.OAK_STAIRS) == 2, "two oak stairs of two oak planks: " + countIn(chest, Items.OAK_STAIRS));
            if (step[0] == 0) {
                step[0] = 1;
                check(helper, cutter.canPlaceItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.BIRCH_PLANKS)), "birch planks go in too");
                cutter.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.BIRCH_PLANKS, 3));
            }
            check(helper, countIn(chest, Items.BIRCH_STAIRS) == 3, "three birch stairs of three birch planks: " + countIn(chest, Items.BIRCH_STAIRS));
            if (step[0] == 1) {
                step[0] = 2;
                cutter.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_LOG, 2));
            }
            check(helper, countIn(chest, Items.OAK_FENCE) == 6, "a log into three fences: " + countIn(chest, Items.OAK_FENCE));
            check(helper, cutter.getItem(WoodcutterBlockEntity.INPUT).isEmpty() && cutter.getItem(WoodcutterBlockEntity.OUTPUT).isEmpty(),
                    "nothing left in the machine");
        });
    }

    /**
     * Set to one wood, what it takes in is what becomes that thing: set to oak stairs, oak planks alone - logs still by
     * their own setting; set to any wood again, any planks. Its fitting takes a speed gear; a hopper above feeds its
     * wood, one below takes what it cut.
     */
    static void byName(GameTestHelper helper) {
        WoodcutterBlockEntity cutter = cutter(helper, new BlockPos(2, 2, 2), false, false);
        ItemStack gear = new ItemStack(ModItems.GOLD_SORTER_GEAR.get());
        cutter.choose(Side.PLANKS, Shape.STAIRS, Items.OAK_STAIRS);
        check(helper, cutter.canPlaceItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_PLANKS)), "oak planks go in for oak stairs");
        for (ItemStack not : List.of(new ItemStack(Items.BIRCH_PLANKS), new ItemStack(Items.OAK_STAIRS), gear)) {
            check(helper, !cutter.canPlaceItem(WoodcutterBlockEntity.INPUT, not), "set to oak stairs, " + not + " does not go in");
        }
        for (ItemStack log : List.of(new ItemStack(Items.OAK_LOG), new ItemStack(Items.STRIPPED_BIRCH_WOOD), new ItemStack(Items.WARPED_STEM),
                new ItemStack(Items.BAMBOO_BLOCK))) {
            check(helper, cutter.canPlaceItem(WoodcutterBlockEntity.INPUT, log), "logs by their own setting: " + log + " goes in");
        }
        cutter.choose(Side.PLANKS, Shape.STAIRS, null);
        check(helper, cutter.canPlaceItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.BIRCH_PLANKS)), "any wood again: birch planks go in");
        check(helper, cutter.canPlaceItem(WoodcutterBlockEntity.GEAR, gear) && !cutter.canPlaceItem(WoodcutterBlockEntity.GEAR, new ItemStack(Items.OAK_LOG)),
                "its fitting takes a speed gear");
        check(helper, !cutter.canPlaceItem(WoodcutterBlockEntity.OUTPUT, new ItemStack(Items.OAK_PLANKS)), "its result takes nothing");
        check(helper, cutter.getSlotsForFace(Direction.DOWN)[0] == WoodcutterBlockEntity.OUTPUT
                && cutter.getSlotsForFace(Direction.UP)[0] == WoodcutterBlockEntity.INPUT
                && cutter.getSlotsForFace(Direction.EAST)[0] == WoodcutterBlockEntity.INPUT, "a hopper above or beside feeds its wood, one below takes what it cut");
        helper.succeed();
    }

    /** Its setting changed over wood the new one does not cut: that wood goes down into the chest as it is, uncut. */
    static void handsDown(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        WoodcutterBlockEntity cutter = cutter(helper, pos, true, false);
        cutter.choose(Side.PLANKS, Shape.STAIRS, null);
        cutter.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.BIRCH_PLANKS, 12));
        cutter.choose(Side.PLANKS, Shape.STAIRS, Items.OAK_STAIRS);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.BIRCH_PLANKS) == 12 && cutter.getItem(WoodcutterBlockEntity.INPUT).isEmpty(),
                    "the planks it no longer cuts are in the chest below: " + countIn(chest, Items.BIRCH_PLANKS));
            check(helper, countIn(chest, Items.BIRCH_STAIRS) == 0, "none of them cut");
        });
    }

    /**
     * Over a full chest with its result full it waits, its wood kept; with no power it says so; set to doors (three planks)
     * with two in, it waits for the third, nothing spent.
     */
    static void waits(GameTestHelper helper) {
        BlockPos full = new BlockPos(4, 2, 1);
        WoodcutterBlockEntity blocked = cutter(helper, full, true, true);
        ChestBlockEntity chest = helper.getBlockEntity(full.below(), ChestBlockEntity.class);
        for (int s = 0; s < chest.getContainerSize(); s++) {
            chest.setItem(s, new ItemStack(Items.DIRT, 64));
        }
        blocked.setItem(WoodcutterBlockEntity.OUTPUT, new ItemStack(Items.OAK_SLAB, 63));
        blocked.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_PLANKS));
        WoodcutterBlockEntity dark = cutter(helper, new BlockPos(1, 2, 4), true, false);
        dark.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_PLANKS));
        WoodcutterBlockEntity idle = cutter(helper, new BlockPos(4, 2, 4), true, true);
        WoodcutterBlockEntity short_ = cutter(helper, new BlockPos(1, 2, 1), true, true);
        short_.choose(Side.PLANKS, Shape.DOOR, null);
        short_.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_PLANKS, 2));
        helper.runAfterDelay(40, () -> {
            check(helper, blocked.machineStatus() == TecStatus.OUTPUT_BLOCKED && blocked.getItem(WoodcutterBlockEntity.INPUT).getCount() == 1
                    && blocked.getItem(WoodcutterBlockEntity.OUTPUT).getCount() == 63,
                    "room for one slab, not the two a plank gives: it waits, nothing cut: " + blocked.machineStatus());
            check(helper, dark.machineStatus() == TecStatus.NO_POWER && dark.getItem(WoodcutterBlockEntity.INPUT).getCount() == 1,
                    "no power, no cutting: " + dark.machineStatus());
            check(helper, idle.machineStatus() == TecStatus.IDLE, "with no wood in: " + idle.machineStatus());
            check(helper, short_.getItem(WoodcutterBlockEntity.INPUT).getCount() == 2 && countIn(helper.getBlockEntity(new BlockPos(1, 1, 1),
                    ChestBlockEntity.class), Items.OAK_DOOR) == 0, "two planks for doors of three: it waits, nothing spent");
            short_.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_PLANKS, 3));
            helper.runAfterDelay(30, () -> {
                check(helper, countIn(helper.getBlockEntity(new BlockPos(1, 1, 1), ChestBlockEntity.class), Items.OAK_DOOR) == 2
                        && short_.getItem(WoodcutterBlockEntity.INPUT).isEmpty(), "with three, two doors");
                helper.succeed();
            });
        });
    }

    /**
     * Its settings are kept through a save, each kind's, and nothing of one as it came; a thing that is no longer an item
     * reads as any wood; one saved before logs and planks were set apart (cut_shape) is read to the kind its shape is cut
     * from.
     */
    static void saved(GameTestHelper helper) {
        WoodcutterBlockEntity cutter = cutter(helper, new BlockPos(2, 2, 2), false, false);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag plain = cutter.saveWithoutMetadata(registries);
        check(helper, !plain.contains("log_shape") && !plain.contains("planks_shape"), "as it came, nothing of its settings saved: " + plain);
        cutter.choose(Side.PLANKS, Shape.FENCE, null);
        cutter.choose(Side.LOG, Shape.DOOR, Items.BIRCH_DOOR);
        CompoundTag tag = cutter.saveWithoutMetadata(registries);
        check(helper, tag.getStringOr("planks_shape", "").equals("fence") && tag.getStringOr("log_item", "").equals("minecraft:birch_door"),
                "each kind saved by its shape's name and its thing's id: " + tag);
        cutter.choose(Side.PLANKS, Shape.SLAB, null);
        cutter.choose(Side.LOG, Shape.STRIP, null);
        cutter.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        check(helper, cutter.shape(Side.PLANKS) == Shape.FENCE && cutter.shape(Side.LOG) == Shape.DOOR && cutter.target(Side.LOG) == Items.BIRCH_DOOR,
                "read back: " + cutter.shape(Side.PLANKS) + ", " + cutter.target(Side.LOG));
        tag.putString("log_item", "nooktech:no_such_door");
        cutter.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        check(helper, cutter.shape(Side.LOG) == Shape.DOOR && cutter.target(Side.LOG) == null, "a thing that is gone leaves its shape, any wood");
        CompoundTag old = new CompoundTag();
        old.putString("cut_shape", "stairs");
        old.putString("cut_item", "minecraft:oak_stairs");
        cutter.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, old));
        check(helper, cutter.shape(Side.PLANKS) == Shape.STAIRS && cutter.target(Side.PLANKS) == Items.OAK_STAIRS && cutter.shape(Side.LOG) == Shape.STRIP,
                "one saved before: its stairs the planks' setting, logs as they come");
        old.putString("cut_shape", "planks");
        old.remove("cut_item");
        cutter.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, old));
        check(helper, cutter.shape(Side.LOG) == Shape.PLANKS && cutter.shape(Side.PLANKS) == Shape.SLAB, "its planks the logs' setting");
        helper.succeed();
    }

    /**
     * Its screen: what can be made crosses to a client whole; each kind's shape button sets that shape for any wood of
     * that kind, a thing's button that thing alone, the any-wood button back; the menu then says what its wood slot takes
     * as the machine does; a log's own shape for planks, or a button past the list, sets nothing.
     */
    static void screen(GameTestHelper helper) {
        WoodcutterBlockEntity cutter = cutter(helper, new BlockPos(2, 2, 2), false, false);
        List<Woodcutting.Made> made = Woodcutting.of(helper.getLevel().getServer()).made();
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        Woodcutting.Made.write(buf, made);
        check(helper, Woodcutting.Made.read(buf).equals(made) && made.size() > 100, "the list crosses whole: " + made.size());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        WoodcutterMenu menu = new WoodcutterMenu(1, player.getInventory(), cutter.slots(), TecMachineMenu.data(cutter), cutter, cutter.getBlockPos(), made);
        check(helper, menu.shape(Side.LOG) == Shape.STRIP && menu.shape(Side.PLANKS) == Shape.SLAB && menu.target(Side.PLANKS) == null
                && menu.takes(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_PLANKS)) && menu.takes(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_LOG)),
                "as it comes, logs and planks both taken");
        int planksStairs = WoodcutterMenu.SHAPE_BUTTON + Side.PLANKS.ordinal() * WoodcutterMenu.PER_SIDE + Shape.STAIRS.ordinal();
        check(helper, menu.clickMenuButton(player, planksStairs) && cutter.shape(Side.PLANKS) == Shape.STAIRS && menu.shape(Side.PLANKS) == Shape.STAIRS,
                "a kind's shape button sets it: " + cutter.shape(Side.PLANKS));
        int planksStrip = WoodcutterMenu.SHAPE_BUTTON + Side.PLANKS.ordinal() * WoodcutterMenu.PER_SIDE + Shape.STRIP.ordinal();
        check(helper, menu.clickMenuButton(player, planksStrip) && cutter.shape(Side.PLANKS) == Shape.STAIRS, "a log's own shape is no planks' setting");
        int place = -1;
        for (int i = 0; i < made.size(); i++) {
            if (made.get(i).result() == Items.SPRUCE_TRAPDOOR && made.get(i).side() == Side.PLANKS) {
                place = i;
            }
        }
        check(helper, place >= 0 && menu.clickMenuButton(player, WoodcutterMenu.ITEM_BUTTON + place), "a thing's button is the menu's");
        check(helper, cutter.shape(Side.PLANKS) == Shape.TRAPDOOR && cutter.target(Side.PLANKS) == Items.SPRUCE_TRAPDOOR
                && menu.target(Side.PLANKS) == made.get(place), "it sets that thing alone: " + cutter.target(Side.PLANKS));
        check(helper, menu.takes(WoodcutterBlockEntity.INPUT, new ItemStack(Items.SPRUCE_PLANKS))
                && !menu.takes(WoodcutterBlockEntity.INPUT, new ItemStack(Items.OAK_PLANKS)), "the menu takes what the machine does");
        check(helper, menu.clickMenuButton(player, WoodcutterMenu.ITEM_BUTTON + made.size() + 5) && cutter.target(Side.PLANKS) == Items.SPRUCE_TRAPDOOR,
                "a button past the list sets nothing");
        check(helper, menu.clickMenuButton(player, WoodcutterMenu.ANY_BUTTON + Side.PLANKS.ordinal()) && cutter.target(Side.PLANKS) == null
                && cutter.shape(Side.PLANKS) == Shape.TRAPDOOR, "the any-wood button: its shape kept, any wood");
        check(helper, menu.takes(WoodcutterBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get())), "its fitting takes a speed gear");
        // sticks of a bamboo block set alone: the menu takes the bamboo block, as the machine does (the review of
        // 2026-12-05: it read the first row of sticks, the logs', and kept bamboo out)
        int bamboo = -1;
        for (int i = 0; i < made.size(); i++) {
            if (made.get(i).result() == Items.STICK && made.get(i).inputs().contains(Items.BAMBOO_BLOCK)) {
                bamboo = i;
            }
        }
        check(helper, bamboo >= 0 && menu.clickMenuButton(player, WoodcutterMenu.ITEM_BUTTON + bamboo) && cutter.target(made.get(bamboo).side()) == Items.STICK,
                "bamboo's sticks set: " + bamboo);
        check(helper, menu.takes(WoodcutterBlockEntity.INPUT, new ItemStack(Items.BAMBOO_BLOCK)), "the menu takes a bamboo block for them");
        helper.succeed();
    }

    /** A Loading Arm set on it closes its hood; taken off, it opens; one set down under an arm comes closed. */
    static void hood(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        cutter(helper, pos, false, false);
        check(helper, !helper.getBlockState(pos).getValue(TecMachineBlock.ARMED), "open as it comes");
        helper.setBlock(pos.above(), TecBlocks.LOADING_ARM.get());
        check(helper, helper.getBlockState(pos).getValue(TecMachineBlock.ARMED), "an arm on it closes its hood");
        helper.setBlock(pos.above(), Blocks.AIR);
        check(helper, !helper.getBlockState(pos).getValue(TecMachineBlock.ARMED), "taken off, it opens");
        helper.setBlock(pos.above(), Blocks.STONE);
        check(helper, !helper.getBlockState(pos).getValue(TecMachineBlock.ARMED), "nothing else closes it");
        helper.succeed();
    }

    /**
     * Every machine on a lower cabinet carries its frame up to the top under a Loading Arm, and takes it down as the arm
     * goes. The eleven a belt carries, and no others: a full cabinet has none,
     * and an arm stands on nothing a belt does not carry.
     */
    static void armFrames(GameTestHelper helper) {
        Set<String> low = Set.of("electric_sifter", "auto_brewer", "enchanter", "enchantment_extractor", "pumpkin_carver", "wire_drawer",
                "auto_crafter", "centrifuge", "powered_loom", "powered_smithing_table", "woodcutter");
        Set<String> carrying = new HashSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (id.getNamespace().equals("nooktech") && block.defaultBlockState().hasProperty(TecMachineBlock.ARMED)) {
                carrying.add(id.getPath());
            }
        }
        check(helper, carrying.equals(low), "the low machines carry a frame, and only they: " + carrying);
        BlockPos pos = new BlockPos(2, 2, 2);
        for (String name : low) {
            Block block = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("nooktech", name));
            helper.setBlock(pos.above(), Blocks.AIR);
            helper.setBlock(pos, block);
            check(helper, !helper.getBlockState(pos).getValue(TecMachineBlock.ARMED), name + ": no frame as it comes");
            helper.setBlock(pos.above(), TecBlocks.LOADING_ARM.get());
            check(helper, helper.getBlockState(pos).getValue(TecMachineBlock.ARMED), name + ": an arm on it carries its frame up");
            helper.setBlock(pos.above(), Blocks.AIR);
            check(helper, !helper.getBlockState(pos).getValue(TecMachineBlock.ARMED), name + ": the arm off, the frame goes");
        }
        helper.succeed();
    }

    /** A piece in twenty ticks at 10 FE/t, as the Auto Crafter; a diamond gear cuts four times as fast at 5.6 times the power. */
    static void rates(GameTestHelper helper) {
        WoodcutterBlockEntity cutter = cutter(helper, new BlockPos(2, 2, 2), true, true);
        check(helper, WoodcutterBlockEntity.job() == 20 && cutter.guiEnergyRate() == 10, "a piece in twenty ticks at 10 FE/t: " + cutter.guiEnergyRate());
        cutter.setItem(WoodcutterBlockEntity.GEAR, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, Math.abs(cutter.gear().speed() - 4) < 1e-9 && Math.abs(cutter.energyPerTick() - 10 * 5.6) < 0.01,
                "a diamond gear: four times as fast at 5.6 times the power: " + cutter.energyPerTick());
        helper.succeed();
    }
}

package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import dev.nooktech.NookTech;
import dev.nooktech.drawing.WireDrawing;
import dev.nooktech.machine.Renewables;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecItems;
import dev.nookworks.recycling.CompressorBlockEntity;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * The end-game parts (DECISIONS, "End-game parts, 0.3.0"): each made as its recipe says, in the crafting grid; the Wire
 * Drawer drawing a Steel Ingot into four Steel Wire; the Forged Rotor pressed in Nookworks' Compressor only under a
 * netherite or velarium gear; the machines built of them (the Centrifuge, the Mob Data Bank, the Quarry, the Ropeway
 * Station); what the Recycler takes of them; and the other mods' bosses added to #c:bosses as optional entries.
 */
final class PartsTests {
    static void register() {
        test("end_game_parts_are_crafted_as_their_recipes_say", PartsTests::parts);
        test("end_game_machines_are_built_of_the_end_game_parts", PartsTests::machines);
        test("the_wire_drawer_draws_a_steel_ingot_into_four_steel_wire", PartsTests::wire);
        test("the_compressor_forges_a_rotor_under_a_netherite_gear", 300, PartsTests::rotor);
        test("the_compressor_forges_a_rotor_under_a_velarium_gear_too", 300, PartsTests::rotorVelarium);
        test("the_compressor_forges_no_rotor_without_a_netherite_gear", 100, PartsTests::noRotor);
        test("end_game_parts_recycle_as_parts_not_as_materials", PartsTests::recycling);
        test("other_mods_bosses_join_c_bosses_as_optional_entries", PartsTests::bosses);
        test("a_high_speed_motor_from_a_beta_world_loads_as_an_armature", PartsTests::armatureAlias);
    }

    private static ItemStack one(ItemLike item) {
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** What a 3x3 grid of {@code grid} (null for an empty cell) crafts into, or empty. */
    private static ItemStack craft(ServerLevel level, ItemLike... grid) {
        List<ItemStack> cells = new ArrayList<>(Arrays.stream(grid).map(PartsTests::one).toList());
        CraftingInput input = grid.length == 1 ? CraftingInput.of(1, 1, cells) : CraftingInput.of(3, 3, cells);
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    private static boolean makes(ItemStack made, ItemLike item, int count) {
        return made.is(item.asItem()) && made.getCount() == count;
    }

    /**
     * A Steel Wire cuts into four Steel Balls; eight Hardened Steel in a ring make eight Bearing Races; two races, two
     * Steel Balls and a Graphite a Precision Bearing; a Hardened Steel core wound in six Copper Wire on two bearings an
     * Armature (no whole Motor in it, as no wound rotor has one: the user, 2026-11-03); four Fine Paper, four Iron Dust and
     * a Pitch four Magnetic Tape (vanilla paper does not, while Fine Paper can be had).
     */
    static void parts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var h = TecItems.HARDENED_STEEL.get();
        var r = TecItems.BEARING_RACES.get();
        var b = TecItems.STEEL_BALLS.get();
        var g = TecItems.GRAPHITE.get();
        var w = TecItems.COPPER_WIRE.get();
        var p = TecItems.PRECISION_BEARING.get();
        var m = ModOil.MOTOR_ITEM.get();
        var f = ModItems.FINE_PAPER.get();
        var d = TecItems.IRON_DUST.get();
        var t = TecItems.PITCH.get();
        check(helper, makes(craft(level, TecItems.STEEL_WIRE.get()), b, 4), "a Steel Wire cuts into four Steel Balls");
        check(helper, makes(craft(level, h, h, h, h, null, h, h, h, h), r, 8), "eight Hardened Steel in a ring: eight races");
        check(helper, makes(craft(level, null, r, null, b, g, b, null, r, null), p, 1), "two races, balls either side, graphite: a bearing");
        check(helper, craft(level, null, r, null, b, null, b, null, r, null).isEmpty(), "no bearing without its graphite");
        check(helper, makes(craft(level, w, p, w, w, h, w, w, p, w), TecItems.ARMATURE.get(), 1),
                "a Hardened Steel core wound in copper wire on two bearings: an Armature");
        check(helper, craft(level, w, p, w, w, m, w, w, p, w).isEmpty(), "a whole Motor wound again makes no Armature");
        check(helper, makes(craft(level, f, d, f, d, t, d, f, d, f), TecItems.MAGNETIC_TAPE.get(), 4), "fine paper, iron dust, pitch: four tapes");
        var paper = Items.PAPER;
        check(helper, craft(level, paper, d, paper, d, t, d, paper, d, paper).isEmpty(), "vanilla paper makes none while Fine Paper is had");
        helper.succeed();
    }

    /**
     * The Centrifuge of its Forged Rotor, Armature, two Precision Bearings, three blocks of steel, a cauldron and
     * the Reinforced Machine Chassis - no diamond in it; the Mob Data Bank of four tapes, a Monitor Screen, two bearings,
     * the chassis and an Armature; the Quarry of two Armatures and two bearings round its pickaxe; the
     * Ropeway Station's bull wheel on two bearings.
     */
    static void machines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var s = TecItems.STEEL_BLOCK.get();
        var c = Items.CAULDRON;
        var b = TecItems.PRECISION_BEARING.get();
        var r = TecItems.FORGED_ROTOR.get();
        var x = TecItems.REINFORCED_MACHINE_CHASSIS.get();
        var h = TecItems.ARMATURE.get();
        var t = TecItems.MAGNETIC_TAPE.get();
        check(helper, makes(craft(level, s, c, s, b, r, b, x, h, s), TecItems.CENTRIFUGE.get(), 1), "the Centrifuge of the end-game parts");
        check(helper, makes(craft(level, t, TecItems.MONITOR_SCREEN.get(), t, b, x, b, t, h, t), TecItems.MOB_DATA_BANK.get(), 1),
                "the Mob Data Bank of tapes, a screen, bearings and an Armature");
        check(helper, makes(craft(level, b, Items.DIAMOND_PICKAXE, b, h, x, h, TecItems.HARDENED_STEEL.get(), Items.REDSTONE,
                TecItems.HARDENED_STEEL.get()), TecItems.QUARRY.get(), 1), "the Quarry on Armatures and bearings");
        var steel = TecItems.STEEL_INGOT.get();
        check(helper, makes(craft(level, b, ModOil.DRIVE_WHEEL_ITEM.get(), b, steel, x, steel, steel, Items.REDSTONE, steel),
                TecItems.ROPEWAY_STATION.get(), 1), "the Ropeway Station's bull wheel on Precision Bearings");
        JsonObject centrifuge = DataTests.read("/data/nooktech/recipe/centrifuge.json");
        check(helper, !centrifuge.getAsJsonObject("key").toString().contains("minecraft:diamond"), "no diamond in the Centrifuge");
        JsonObject bank = DataTests.read("/data/nooktech/recipe/mob_data_bank.json");
        check(helper, !bank.getAsJsonObject("key").toString().contains("chiseled_bookshelf"), "no chiseled bookshelf in the Mob Data Bank");
        helper.succeed();
    }

    /** Steel draws as iron does: four Steel Wire an ingot, from the Wire Drawer's own map. */
    static void wire(GameTestHelper helper) {
        WireDrawing drawing = WireDrawing.of(new ItemStack(TecItems.STEEL_INGOT.get()));
        check(helper, drawing != null && drawing.output().is(TecItems.STEEL_WIRE.get()) && drawing.output().getCount() == 4,
                "a Steel Ingot draws into four Steel Wire: " + (drawing == null ? null : drawing.output()));
        WireDrawing iron = WireDrawing.of(new ItemStack(Items.IRON_INGOT));
        check(helper, iron != null && iron.output().getCount() == drawing.output().getCount(), "as many as an iron ingot gives");
        helper.succeed();
    }

    /** A powered Compressor over a chest, {@code gear} fitted (empty for none). */
    private static CompressorBlockEntity compressor(GameTestHelper helper, BlockPos pos, ItemStack gear) {
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModRecycling.COMPRESSOR.get());
        CompressorBlockEntity press = helper.getBlockEntity(pos, CompressorBlockEntity.class);
        helper.onEachTick(() -> press.energy().set(10_000));
        if (!gear.isEmpty()) {
            press.getData(TecAttachments.UPGRADES.get()).setPart(gear);
        }
        return press;
    }

    /** Twelve Hardened Steel under a netherite gear: a Forged Rotor for nine, three left waiting. */
    static void rotor(GameTestHelper helper) {
        forges(helper, new ItemStack(ModItems.NETHERITE_SORTER_GEAR.get()));
    }

    static void rotorVelarium(GameTestHelper helper) {
        forges(helper, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
    }

    private static void forges(GameTestHelper helper, ItemStack gear) {
        BlockPos pos = new BlockPos(1, 2, 1);
        CompressorBlockEntity press = compressor(helper, pos, gear);
        check(helper, press.canPlaceItem(0, new ItemStack(TecItems.HARDENED_STEEL.get())), "with the gear, it takes Hardened Steel");
        press.setItem(0, new ItemStack(TecItems.HARDENED_STEEL.get(), 12));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.FORGED_ROTOR.get()) == 1, "a Forged Rotor: " + countIn(chest, TecItems.FORGED_ROTOR.get()));
            check(helper, press.getItem(0).getCount() == 12 - Renewables.HARDENED_STEEL_PER_ROTOR, "nine taken: " + press.getItem(0));
        });
    }

    /**
     * No gear, or a diamond one: no Hardened Steel goes in through its faces (a hopper's), and what is put in by hand
     * presses nothing. A hand may put it in at its screen (its client is not told what is fitted, and judges alike).
     */
    static void noRotor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        CompressorBlockEntity press = compressor(helper, pos, ItemStack.EMPTY);
        ItemStack steel = new ItemStack(TecItems.HARDENED_STEEL.get());
        check(helper, !press.canPlaceItemThroughFace(0, steel, Direction.UP), "with no gear, no Hardened Steel through its faces");
        check(helper, press.canPlaceItem(0, steel), "though a hand may put it in at its screen");
        press.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, !press.canPlaceItemThroughFace(0, steel, Direction.UP), "nor with a diamond gear");
        press.setItem(0, new ItemStack(TecItems.HARDENED_STEEL.get(), 18));
        helper.runAfterDelay(80, () -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.FORGED_ROTOR.get()) == 0 && press.getItem(0).getCount() == 18, "nothing pressed");
            helper.succeed();
        });
    }

    /**
     * The Armature was the High-Speed Motor until 1.0, under that id (the user, 2026-11-04): the old id is an alias, so a
     * stack saved under it in a beta world reads back as an Armature.
     */
    static void armatureAlias(GameTestHelper helper) {
        check(helper, BuiltInRegistries.ITEM.getValue(NookTech.id("high_speed_motor")) == TecItems.ARMATURE.get(), "the old id names the Armature");
        JsonObject saved = new JsonObject();
        saved.addProperty("id", "nooktech:high_speed_motor");
        saved.addProperty("count", 3);
        ItemStack read = ItemStack.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        check(helper, read.is(TecItems.ARMATURE.get()) && read.getCount() == 3, "a saved stack reads back as Armatures: " + read);
        helper.succeed();
    }

    /**
     * The Recycler takes the parts made of metal - a Precision Bearing, an Armature - and leaves the materials out
     * (the balls, the races, the tape), as Nookworks leaves its own; the machines built of them still recycle.
     */
    static void recycling(GameTestHelper helper) {
        JsonObject values = DataTests.read("/data/nookworks/data_maps/item/recycling.json").getAsJsonObject("values");
        check(helper, values.has("nooktech:precision_bearing") && values.has("nooktech:armature"), "the parts recycle");
        check(helper, !values.has("nooktech:steel_balls") && !values.has("nooktech:bearing_races") && !values.has("nooktech:magnetic_tape")
                && !values.has("nooktech:steel_wire"), "the materials do not");
        double bearing = values.getAsJsonObject("nooktech:precision_bearing").get("metal").getAsDouble();
        check(helper, bearing > 2 && bearing < 2.2, "a bearing two races' metal and its balls': " + bearing);
        check(helper, values.has("nooktech:mob_data_bank"), "the Mob Data Bank still recycles");
        helper.succeed();
    }

    /**
     * Twilight Forest's bosses are in #c:bosses as optional entries (it may be absent), the tag added to, not replaced:
     * it loads, the Wither and the Ender Dragon (NeoForge's own entries) still in it.
     */
    static void bosses(GameTestHelper helper) {
        JsonObject tag = DataTests.read("/data/c/tags/entity_type/bosses.json");
        check(helper, tag != null && !tag.get("replace").getAsBoolean(), "added to, not replaced");
        List<String> ids = new ArrayList<>();
        for (JsonElement entry : tag.getAsJsonArray("values")) {
            JsonObject value = entry.getAsJsonObject();
            check(helper, !value.get("required").getAsBoolean(), "optional: " + value);
            ids.add(value.get("id").getAsString());
        }
        for (String boss : List.of("naga", "lich", "minoshroom", "hydra", "knight_phantom", "ur_ghast", "alpha_yeti", "snow_queen")) {
            check(helper, ids.contains("twilightforest:" + boss), "Twilight Forest's " + boss + " listed");
        }
        TagKey<EntityType<?>> bosses = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("c", "bosses"));
        check(helper, EntityTypes.WITHER.builtInRegistryHolder().is(bosses) && EntityTypes.ENDER_DRAGON.builtInRegistryHolder().is(bosses), "the tag loads, the Wither and the Ender Dragon in it");
        helper.succeed();
    }

    private PartsTests() {}
}

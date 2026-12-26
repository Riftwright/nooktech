package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.UpgradeEvents;
import dev.nookworks.recycling.RecyclingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.Tags;

/** The add-on's names in all eight languages, and its data loading as it should. */
final class DataTests {
    static final String[] LANGUAGES = {"en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br"};

    static void register() {
        test("every_item_is_named_in_eight_languages", DataTests::names);
        test("every_tag_the_add_on_is_to_name_has_a_name", DataTests::tagNames);
        test("the_add_ons_things_are_in_the_tags_of_their_kind", DataTests::kindTags);
        test("every_text_is_one_the_game_can_place_its_words_in", DataTests::formats);
        test("the_upgrade_maps_load", DataTests::maps);
        test("the_recycler_takes_the_add_ons_metal_things", DataTests::recycling);
        test("nookworks_texts_naming_its_sorter_gears_say_speed_gear", DataTests::gearNames);
        test("creosote_oil_and_pitch_are_cracked_and_coked_in_the_sealed_retort", DataTests::tarCuts);
        test("a_pitch_over_a_stick_makes_six_torches", DataTests::pitchTorches);
        test("the_data_keeps_names_tags_tabs_and_unlocks_as_vanilla_does", DataTests::polish);
        test("nookworks_reads_the_add_ons_machine_bell_mounts", DataTests::bellMounts);
    }

    /** Every language file in the jar: the eight written by hand and the regional ones made from them (tools/gen_lang.py). */
    static final String[] EVERY_LANGUAGE = {"en_us", "ja_jp", "zh_cn", "zh_tw", "zh_hk", "ko_kr", "es_es", "es_ar", "es_cl", "es_ec",
            "es_mx", "es_uy", "es_ve", "ru_ru", "pt_br", "pt_pt"};

    /**
     * No text carries a percent sign the game cannot place. The game takes a text apart at its {@code %s}, {@code %1$s}
     * and {@code %%}; at any other percent sign - a bare one, a {@code %d} - it gives up and shows the text as it is
     * written, its {@code %s} unfilled and its {@code %%} doubled (TranslatableContents). One text had a bare one,
     * "100 %", and read right only because it had nothing else to place (found 2026-12-25).
     */
    static void formats(GameTestHelper helper) {
        check(helper, placed("100 %%, %s of %2$s").equals("100 %, a of b"), "a text is placed as the game places it: " + placed("100 %%, %s of %2$s"));
        check(helper, shownRaw("100 %. %s") && shownRaw("%d of them") && !shownRaw("100 %%") && !shownRaw("no sign at all"),
                "a text the game cannot place is told from one it can");
        List<String> raw = new ArrayList<>();
        for (String folder : new String[] {"/assets/nooktech/lang/", "/resourcepacks/speed_gear_names/assets/nookworks/lang/"}) {
            for (String code : EVERY_LANGUAGE) {
                JsonObject table = read(folder + code + ".json");
                check(helper, table != null, "no " + folder + code + ".json");
                for (var entry : table.entrySet()) {
                    if (shownRaw(entry.getValue().getAsString())) {
                        raw.add(code + ": " + entry.getKey());
                    }
                }
            }
        }
        check(helper, raw.isEmpty(), "texts the game cannot place its words in, and shows as they are written: " + raw);
        helper.succeed();
    }

    /** What the game makes of a text, given sixteen things to put in: "a", "b" and on. */
    private static String placed(String text) {
        Object[] things = new Object[16];
        for (int i = 0; i < things.length; i++) {
            things[i] = String.valueOf((char) ('a' + i));
        }
        return Component.translatableWithFallback("nooktech.gametest.no_such_text", text, things).getString();
    }

    /** Whether the game shows a text as it is written, having failed to take it apart. */
    private static boolean shownRaw(String text) {
        return text.indexOf('%') >= 0 && placed(text).equals(text);
    }

    static void names(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        for (String code : LANGUAGES) {
            JsonObject table = read("/assets/nooktech/lang/" + code + ".json");
            check(helper, table != null, "no " + code + " language file");
            for (var entry : TecItems.ITEMS.getEntries()) {
                Item item = entry.get();
                String key = item instanceof BlockItem block ? block.getBlock().getDescriptionId() : item.getDescriptionId();
                if (!table.has(key)) {
                    missing.add(code + ": " + key);
                }
            }
            for (String gear : new String[] {"gold", "diamond", "netherite", "velarium"}) {
                if (!table.has("item.nooktech." + gear + "_speed_gear")) {
                    missing.add(code + ": " + gear + " speed gear");
                }
            }
        }
        check(helper, missing.isEmpty(), "missing names: " + missing);
        helper.succeed();
    }

    /**
     * Every tag the add-on's own pack carries that is the add-on's to name has a name in each of the eight languages,
     * under the key NeoForge names a tag by ({@code tag.item.c.ingots.steel}): an item tag under the common namespace
     * or its own - the add-on's name (tools/lang_tags.py), or the one Nookworks' files give NeoForge's common tags -
     * and a block or fluid tag under the common namespace - the add-on's name, or NeoForge's own, which is English
     * alone. JEI heads the page of an item's, a block's or a liquid's tag with it and Nookworks' Precision Sorter
     * lists a sample's tags by it, so none of these is shown by its id. And the add-on names no tag its pack does
     * not carry. Not held: the add-on's own block, entity type and enchantment tags, which say how a machine behaves,
     * and a tag of the game's or of Nookworks' own that the pack adds to, theirs to name (the user, 2026-12-25).
     */
    static void tagNames(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        PackResources pack = server.getResourceManager().listPacks().filter(one -> one.packId().equals("mod/" + NookTech.MODID)).findFirst().orElse(null);
        check(helper, pack != null, "the add-on's own pack is among the server's");
        Set<String> items = tagKeys(pack, Registries.ITEM, "tags/item", "c", NookTech.MODID);
        Set<String> others = tagKeys(pack, Registries.BLOCK, "tags/block", "c");
        others.addAll(tagKeys(pack, Registries.FLUID, "tags/fluid", "c"));
        check(helper, items.contains("tag.item.c.ingots.steel") && items.contains("tag.item.c.ingots") && items.contains("tag.item.nooktech.feeder_food"),
                "the pack's item tags are found, by NeoForge's keys: " + items);
        check(helper, others.contains("tag.block.c.storage_blocks.steel") && others.contains("tag.block.c.storage_blocks") && others.contains("tag.fluid.c.benzene"),
                "the pack's common block and fluid tags are found, by NeoForge's keys: " + others);
        ResourceManager packs = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, server.getServerResources().resourceManager().listPacks().toList());
        JsonObject neoforge = lang(packs, "c", "en_us");
        check(helper, neoforge != null && neoforge.has("tag.block.c.storage_blocks") && neoforge.has("tag.fluid.c.water"),
                "NeoForge's own names of the common tags are read");
        List<String> problems = new ArrayList<>();
        for (String code : LANGUAGES) {
            JsonObject ours = read("/assets/nooktech/lang/" + code + ".json");
            JsonObject nookworks = nookworksLang(packs, code);
            check(helper, ours != null && nookworks != null, code + ": a language file is missing");
            for (String key : items) {
                if (!ours.has(key) && !nookworks.has(key)) {
                    problems.add(code + ": " + key + " has no name");
                }
            }
            for (String key : others) {
                if (!ours.has(key) && !neoforge.has(key)) {
                    problems.add(code + ": " + key + " has no name");
                }
            }
            for (String key : ours.keySet()) {
                if (key.startsWith("tag.") && !items.contains(key) && !others.contains(key)) {
                    problems.add(code + ": " + key + " names no tag of the pack's");
                }
            }
        }
        check(helper, problems.isEmpty(), "the tags' names: " + problems);
        helper.succeed();
    }

    /** NeoForge's keys of the tags of one registry that a pack carries under these namespaces. */
    private static <T> Set<String> tagKeys(PackResources pack, ResourceKey<? extends net.minecraft.core.Registry<T>> registry, String folder, String... namespaces) {
        Set<String> keys = new TreeSet<>();
        for (String namespace : namespaces) {
            pack.listResources(PackType.SERVER_DATA, namespace, folder, (id, supplier) -> {
                String path = id.getPath();
                if (path.endsWith(".json")) {
                    String name = path.substring(folder.length() + 1, path.length() - ".json".length());
                    keys.add(Tags.getTagTranslationKey(TagKey.create(registry, Identifier.fromNamespaceAndPath(namespace, name))));
                }
            });
        }
        return keys;
    }

    static void maps(GameTestHelper helper) {
        var gold = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("nookworks", "gold_sorter_gear"));
        check(helper, dev.nooktech.upgrade.SpeedGear.of(new net.minecraft.world.item.ItemStack(gold)) != null, "the gold gear is a speed gear");
        check(helper, dev.nooktech.upgrade.Electrode.of(new net.minecraft.world.item.ItemStack(TecItems.GRAPHITE_ELECTRODE.get())) != null,
                "the graphite electrode is an electrode");
        // graphite: a block of coal in Nookworks' Sealed Retort, the add-on's entry merged into its map
        var retorting = dev.nookworks.mercury.MercuryRecipes.retorting(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL_BLOCK));
        check(helper, retorting != null && retorting.byproduct().value() == TecItems.GRAPHITE.get() && retorting.count() == 2,
                "a block of coal should give two graphite in the Sealed Retort: " + retorting);
        helper.succeed();
    }

    /**
     * Nookworks' Recycler takes the add-on's plain metal things, by Nookworks' rule - the iron, copper and gold they
     * took - and leaves what it leaves of its own: brass or a diamond in it, liquid or experience kept in it, mostly
     * wood; and #nookworks:recyclable lists exactly what its map has (Nookworks' own test checks every item so).
     */
    static void recycling(GameTestHelper helper) {
        TagKey<Item> recyclable = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("nookworks", "recyclable"));
        List<String> wrong = new ArrayList<>();
        for (var entry : TecItems.ITEMS.getEntries()) {
            ItemStack stack = new ItemStack(entry.get());
            if (stack.is(recyclable) != (RecyclingRecipe.of(stack) != null)) {
                wrong.add(entry.getId().toString());
            }
        }
        check(helper, wrong.isEmpty(), "#nookworks:recyclable and the Recycler's map should agree; they do not for " + wrong);
        Map<Item, Float> metal = Map.of(TecItems.LONG_HOPPER.get(), 1.62F,
                TecItems.ELECTRIC_SIFTER.get(), 31.38F, TecItems.BATTERY.get(), 17F, TecItems.LARGE_BATTERY.get(), 34F,
                TecItems.ZIPLINE_ANCHOR.get(), 4.11F, TecItems.WIRE_COIL.get(), 0.75F);
        metal.forEach((item, ingots) -> {
            RecyclingRecipe recipe = RecyclingRecipe.of(new ItemStack(item));
            check(helper, recipe != null && Math.abs(recipe.metal() - ingots) < 0.005F, item + " should be " + ingots + " ingots' metal: " + recipe);
        });
        // a diamond pickaxe is a diamond: the Quarry and the Block Breaker are left out as the electrodes are
        for (Item kept : List.of(TecItems.IRON_ELECTRODE.get(), TecItems.WIRE_DRAWER.get(), TecItems.QUARRY.get(), TecItems.BLOCK_BREAKER.get(),
                TecItems.ENCHANTER.get(), TecItems.ENCHANTMENT_EXTRACTOR.get(), TecItems.TAR_STILL.get(), TecItems.FEEDER.get(), TecItems.UTILITY_POLE.get(), TecItems.GRAPHITE.get(),
                TecItems.COPPER_WIRE.get())) {
            check(helper, RecyclingRecipe.of(new ItemStack(kept)) == null, kept + " is left out, as Nookworks leaves its like out");
        }
        helper.succeed();
    }

    /**
     * Each language's words for the gears as Nookworks' texts have them: a key whose text has one names them. Russian's
     * "шестерни сортировщика предметов" is the item sorter's gear slot, not a gear.
     */
    private static final Map<String, Pattern> NOOKWORKS_GEAR_WORDS = Map.of(
            "en_us", Pattern.compile("sorter gear", Pattern.CASE_INSENSITIVE),
            "ja_jp", Pattern.compile("ソーターギア"),
            "zh_cn", Pattern.compile("分拣齿轮"),
            "zh_tw", Pattern.compile("分類齒輪"),
            "ko_kr", Pattern.compile("분류기 기어"),
            "es_es", Pattern.compile("engranajes? de clasificador", Pattern.CASE_INSENSITIVE),
            "ru_ru", Pattern.compile("шестерн\\p{L}* сортировщика(?! предметов)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
            "pt_br", Pattern.compile("engrenagens? de classificador", Pattern.CASE_INSENSITIVE));

    /**
     * Nookworks' texts say speed gear (加速ギア) while the add-on is installed (the user, round 2): its built-in pack
     * (UpgradeEvents#SPEED_GEAR_NAMES) overrides every one of Nookworks' keys whose text names the Sorter Gears in a
     * language - read from Nookworks' own language files as the game has them - in all eight, with none of Nookworks'
     * words for them left, and the gears' names in it are the add-on's own.
     */
    static void gearNames(GameTestHelper helper) {
        ResourceManager packs = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                helper.getLevel().getServer().getServerResources().resourceManager().listPacks().toList());
        String root = "/" + UpgradeEvents.SPEED_GEAR_NAMES.getPath() + "/";
        check(helper, read(root + "pack.mcmeta") != null, "the pack has its pack.mcmeta");
        List<String> problems = new ArrayList<>();
        int named = 0;
        for (String code : LANGUAGES) {
            JsonObject nookworks = nookworksLang(packs, code);
            JsonObject pack = read(root + "assets/nookworks/lang/" + code + ".json");
            JsonObject ours = read("/assets/nooktech/lang/" + code + ".json");
            check(helper, nookworks != null && pack != null && ours != null, code + ": a language file is missing");
            Pattern words = NOOKWORKS_GEAR_WORDS.get(code);
            for (String key : nookworks.keySet()) {
                if (words.matcher(nookworks.get(key).getAsString()).find()) {
                    named++;
                    if (!pack.has(key)) {
                        problems.add(code + ": " + key + " not overridden");
                    }
                }
            }
            for (String key : pack.keySet()) {
                if (words.matcher(pack.get(key).getAsString()).find()) {
                    problems.add(code + ": " + key + " still says " + pack.get(key).getAsString());
                }
            }
            for (String gear : new String[] {"gold", "diamond", "netherite", "velarium"}) {
                String key = "item.nookworks." + gear + "_sorter_gear";
                if (!pack.has(key) || !pack.get(key).getAsString().equals(ours.get("item.nooktech." + gear + "_speed_gear").getAsString())) {
                    problems.add(code + ": " + key + " is not the add-on's name");
                }
            }
        }
        check(helper, named >= 8 * 8, "Nookworks' texts name the gears in many keys: " + named);
        check(helper, problems.isEmpty(), "the speed gear names' pack: " + problems);
        helper.succeed();
    }

    /** Nookworks' language file as the game has it, or null. */
    private static JsonObject nookworksLang(ResourceManager packs, String code) {
        return lang(packs, "nookworks", code);
    }

    /** A namespace's language file as the game has it, or null ({@code c}: NeoForge's names of the common tags). */
    private static JsonObject lang(ResourceManager packs, String namespace, String code) {
        Optional<Resource> resource = packs.getResource(Identifier.fromNamespaceAndPath(namespace, "lang/" + code + ".json"));
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream in = resource.get().open()) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /**
     * The coal tar's cuts in Nookworks' Sealed Retort, the add-on's entries merged into its map: a pitch coked into one
     * graphite, a bucket of creosote oil cracked into eight black dye and a bottle into two, the container given back.
     */
    static void tarCuts(GameTestHelper helper) {
        var pitch = dev.nookworks.mercury.MercuryRecipes.retorting(new ItemStack(TecItems.PITCH.get()));
        check(helper, pitch != null && pitch.byproduct().value() == TecItems.GRAPHITE.get() && pitch.count() == 1 && pitch.remainder().isEmpty(),
                "a pitch should give one graphite: " + pitch);
        var bucket = dev.nookworks.mercury.MercuryRecipes.retorting(new ItemStack(TecFluids.CREOSOTE_OIL_BUCKET.get()));
        check(helper, bucket != null && blackDye(bucket.byproduct().value()) && bucket.count() == 8
                && bucket.remainder().map(left -> left.value() == Items.BUCKET).orElse(false),
                "a bucket of creosote oil should give eight black dye and the bucket: " + bucket);
        var bottle = dev.nookworks.mercury.MercuryRecipes.retorting(new ItemStack(TecFluids.CREOSOTE_OIL_BOTTLE.get()));
        check(helper, bottle != null && blackDye(bottle.byproduct().value()) && bottle.count() == 2
                && bottle.remainder().map(left -> left.value() == Items.GLASS_BOTTLE).orElse(false),
                "a bottle of creosote oil should give two black dye and the bottle: " + bottle);
        helper.succeed();
    }

    /** What a Pitch over a Stick, or anything over one, crafts into in a 1x2 grid; empty for nothing. */
    private static ItemStack overStick(net.minecraft.server.level.ServerLevel level, Item top) {
        CraftingInput grid = CraftingInput.of(1, 2, List.of(new ItemStack(top), new ItemStack(Items.STICK)));
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(recipe -> recipe.value().assemble(grid)).orElse(ItemStack.EMPTY);
    }

    /**
     * A Pitch over a Stick makes six of vanilla's torches, half again coal's four (the user, 2026-11-07); coal and
     * charcoal still make their four; the recipe stands behind the coal tar part, as Pitch's other uses do.
     */
    static void pitchTorches(GameTestHelper helper) {
        var level = helper.getLevel();
        check(helper, level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                Identifier.fromNamespaceAndPath("nooktech", "torch_from_pitch"))).isPresent(), "the pitch torch recipe is loaded");
        ItemStack made = overStick(level, TecItems.PITCH.get());
        check(helper, made.is(Items.TORCH) && made.getCount() == 6, "a pitch over a stick should make six torches: " + made);
        for (Item fuel : new Item[] {Items.COAL, Items.CHARCOAL}) {
            ItemStack vanilla = overStick(level, fuel);
            check(helper, vanilla.is(Items.TORCH) && vanilla.getCount() == 4, fuel + " over a stick still makes four torches: " + vanilla);
        }
        boolean gated = false;
        for (JsonElement term : read("/data/nooktech/recipe/torch_from_pitch.json").getAsJsonArray("neoforge:conditions")) {
            JsonObject t = term.getAsJsonObject();
            gated |= t.get("type").getAsString().equals("nooktech:part") && t.get("part").getAsString().equals("coal_tar");
        }
        check(helper, gated, "the pitch torch recipe stands behind the coal tar part");
        helper.succeed();
    }

    /**
     * The add-on's things in the tags of their kind (the user, 2026-12-25, through Nookworks' session: every mod's tags
     * in order, at one with other mods and easy to sort by): each powder a dust under the name the big mods use, and so
     * among the dusts over it; the steel nugget one of the game's metal nuggets, so paper and one make a name tag (the
     * tag's one use in the game); the Steel Stairs stairs, the item and the block. And the Velarium Dust in no common
     * tag: a dust of a metal is an ingot's worth to every mod that has one - one smelts into an ingot, Nookworks'
     * Crusher gives one for an ingot - and ours is a ninth of a nugget, 81 to the ingot.
     */
    static void kindTags(GameTestHelper helper) {
        Map<Item, String> dusts = Map.of(TecItems.COAL_DUST.get(), "coal", TecItems.COKE_BREEZE.get(), "coal_coke",
                TecItems.SLAG_POWDER.get(), "slag", TecItems.IRON_DUST.get(), "iron", TecItems.LIMESTONE_POWDER.get(), "limestone");
        dusts.forEach((item, name) -> {
            ItemStack dust = new ItemStack(item);
            check(helper, dust.is(TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "dusts/" + name))) && dust.is(Tags.Items.DUSTS),
                    dust + " is in c:dusts/" + name + " and among the dusts");
        });
        ItemStack velarium = new ItemStack(TecItems.VELARIUM_DUST.get());
        List<String> common = velarium.typeHolder().tags().map(tag -> tag.location().toString()).filter(id -> id.startsWith("c:")).toList();
        check(helper, common.isEmpty(), "the Velarium Dust, a ninth of a nugget, is in no common tag: " + common);
        var level = helper.getLevel();
        check(helper, level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                Identifier.fromNamespaceAndPath("nooktech", "velarium_nugget_from_dust"))).isPresent(), "nine Velarium Dust still make a nugget");
        ItemStack nugget = new ItemStack(TecItems.STEEL_NUGGET.get());
        check(helper, nugget.is(net.minecraft.tags.ItemTags.METAL_NUGGETS) && nugget.is(Tags.Items.NUGGETS), "a steel nugget is a metal nugget");
        CraftingInput grid = CraftingInput.of(2, 2, List.of(ItemStack.EMPTY, nugget, new ItemStack(Items.PAPER), ItemStack.EMPTY));
        ItemStack made = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(recipe -> recipe.value().assemble(grid)).orElse(ItemStack.EMPTY);
        check(helper, made.is(Items.NAME_TAG) && made.getCount() == 1, "paper and a steel nugget make a name tag: " + made);
        // the game has the item tag in its data and no constant for it
        check(helper, new ItemStack(TecItems.STEEL_STAIRS.get()).is(TagKey.create(Registries.ITEM, Identifier.withDefaultNamespace("stairs")))
                && TecBlocks.STEEL_STAIRS.get().defaultBlockState().is(BlockTags.STAIRS), "the Steel Stairs are stairs, the item and the block");
        helper.succeed();
    }

    private static boolean blackDye(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).equals(Identifier.withDefaultNamespace("black_dye"));
    }

    /**
     * What vanilla's own blocks and items do, the add-on's do: the steel block wants a stone pickaxe, as a block of iron
     * does; the wires carry the common c:wires tags; a Short-Range Magnet Chest named on an anvil keeps its name when
     * broken, as a chest does; steel's blocks sit in the recipe book's building tab; and the Storage Cable and the
     * Monitor's pieces are shown in the recipe book to whoever has the way to them, not to everyone with a chest, wool or
     * glass.
     */
    static void polish(GameTestHelper helper) {
        check(helper, TecBlocks.STEEL_BLOCK.get().defaultBlockState().is(BlockTags.NEEDS_STONE_TOOL), "the steel block needs a stone pickaxe");
        TagKey<Item> copper = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "wires/copper"));
        TagKey<Item> iron = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "wires/iron"));
        TagKey<Item> wires = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "wires"));
        ItemStack copperWire = new ItemStack(TecItems.COPPER_WIRE.get());
        ItemStack ironWire = new ItemStack(TecItems.IRON_WIRE.get());
        check(helper, copperWire.is(copper) && ironWire.is(iron) && copperWire.is(wires) && ironWire.is(wires), "the wires carry c:wires");
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.SHORT_RANGE_MAGNET_CHEST.get());
        BlockPos at = helper.absolutePos(pos);
        ItemStack named = new ItemStack(TecItems.SHORT_RANGE_MAGNET_CHEST.get());
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Ores"));
        BlockEntity chest = helper.getLevel().getBlockEntity(at);
        check(helper, chest != null, "the chest has its block entity");
        chest.applyComponentsFromItemStack(named);
        List<ItemStack> drops = Block.getDrops(helper.getLevel().getBlockState(at), helper.getLevel(), at, chest, null, ItemStack.EMPTY);
        check(helper, drops.size() == 1 && "Ores".equals(drops.get(0).getHoverName().getString()), "a named magnet chest keeps its name: " + drops);
        for (String steel : new String[] {"steel_block", "h_beam", "catwalk"}) {
            JsonObject recipe = read("/data/nooktech/recipe/" + steel + ".json");
            check(helper, recipe != null && recipe.get("category").getAsString().equals("building"), steel + " is in the building tab");
        }
        Map<String, String> notShownBy = Map.of("storage_cable", "minecraft:chest", "monitor_screen", "minecraft:white_wool",
                "monitor_controller", "minecraft:glass_pane");
        notShownBy.forEach((name, common) -> {
            JsonObject unlock = read(ProgressTests.unlockOf(name));
            check(helper, unlock != null && !unlock.get("criteria").toString().contains("\"" + common + "\""), name + " is not shown by " + common);
        });
        JsonObject controller = read(ProgressTests.unlockOf("monitor_controller"));
        check(helper, controller != null && controller.get("criteria").toString().contains("\"nookworks:poster\""),
                "the Monitor Controller is shown to whoever has a photo to show");
        // the screen and the controller show only each other: the cable that powers it is the way in without a photo
        check(helper, controller.get("criteria").toString().contains("\"nookworks:energy_cable\""),
                "the Monitor Controller is shown to whoever has the cable that powers it");
        helper.succeed();
    }

    /**
     * The add-on's Machine Bell mounts (data/nooktech/bell_mounts/nooktech.json, written by Nookworks' own survey of the
     * add-on's models - its gen_machine_bell.py --mod, 2026-11-13) as Nookworks reads them: for every block, facing and
     * face listed, its BellMounts gives that pad depth and shift, so a bell meets a Tec machine's set-in or lower face as
     * it meets Nookworks' own; a block not listed (a Steel Block) is flat.
     */
    static void bellMounts(GameTestHelper helper) {
        JsonObject table = read("/data/nooktech/bell_mounts/nooktech.json");
        check(helper, table != null && table.size() > 20, "the add-on's bell mounts listed");
        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, JsonElement> block : table.entrySet()) {
            Optional<Block> found = BuiltInRegistries.BLOCK.getOptional(Identifier.parse(block.getKey()));
            if (found.isEmpty()) {
                wrong.add(block.getKey() + ": no such block");
                continue;
            }
            for (Map.Entry<String, JsonElement> byFacing : block.getValue().getAsJsonObject().entrySet()) {
                net.minecraft.world.level.block.state.BlockState state = found.get().defaultBlockState();
                for (net.minecraft.world.level.block.state.properties.Property<?> property : state.getProperties()) {
                    if (property.getName().equals("facing")) {
                        state = with(state, property, byFacing.getKey());
                    }
                }
                for (Map.Entry<String, JsonElement> face : byFacing.getValue().getAsJsonObject().entrySet()) {
                    com.google.gson.JsonArray numbers = face.getValue().getAsJsonArray();
                    dev.nookworks.machine.BellMounts.Mount mount = dev.nookworks.machine.BellMounts.of(state,
                            net.minecraft.core.Direction.byName(face.getKey()));
                    if (mount.inset() != numbers.get(0).getAsInt() || mount.up() != numbers.get(1).getAsInt()) {
                        wrong.add(block.getKey() + " facing " + byFacing.getKey() + ", on its " + face.getKey() + ": " + mount
                                + " for " + numbers);
                    }
                }
            }
        }
        check(helper, wrong.isEmpty(), "bell mounts not as listed: " + wrong);
        check(helper, dev.nookworks.machine.BellMounts.of(TecBlocks.STEEL_BLOCK.get().defaultBlockState(), net.minecraft.core.Direction.NORTH)
                .equals(dev.nookworks.machine.BellMounts.Mount.FLAT), "a Steel Block flat");
        helper.succeed();
    }

    /** {@code state} with {@code property} at the value named {@code value}, or as it was if it has no such value. */
    private static <T extends Comparable<T>> net.minecraft.world.level.block.state.BlockState with(
            net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.block.state.properties.Property<T> property,
            String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    /** A JSON file of the mod's resources, or null if there is none. */
    static JsonObject read(String path) {
        try (InputStream in = DataTests.class.getResourceAsStream(path)) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private DataTests() {}
}

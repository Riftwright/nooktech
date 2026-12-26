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
import java.util.TreeMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;

import dev.nooktech.NookTech;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.tags.TagFile;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.RegistryManager;
import net.neoforged.neoforge.registries.datamaps.DataMapFile;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * No data file of the add-on carries a word the game does not read. The game's readers pass over a word they do not
 * know without a warning, so a misspelt or outdated one goes on looking as if it did something - as "shade": false did
 * in 182 models until 2026-12-25 (tools/check_assets.py holds the files a client reads, by lists of their words).
 *
 * Here it is told by the game's own readers, with no list to keep: each value in a file is put wrong in turn - a number
 * where a word stood, a word where anything else did - and the file read again. A word the game reads then fails to
 * read or reads as something else; one it does not read gives the same as before. (A word read leniently - passed
 * over when it is wrong, as a few of the game's are - and written at the value it has anyway would be named too;
 * none of ours is.)
 *
 * A file whose conditions do not hold now is not loaded, and may not be readable now: the unlock of a way round a part
 * that is on names a recipe that is not there (a recipe is looked up as the unlock is read). Such a file is passed over
 * - a dozen and a few, each written by the code that writes the hundred and thirty read here. A data map's entries
 * carry conditions each: an entry whose own do not hold now (a block of a later Minecraft) is left out the same way.
 */
final class DataWordTests {
    private DataWordTests() {}

    static void register() {
        test("data_files_carry_no_word_the_game_does_not_read", DataWordTests::everyWordIsRead);
        test("data_files_word_check_finds_a_word_not_read", DataWordTests::findsOne);
    }

    /** NeoForge's conditions on a file: taken off before the file's own reader sees it, and read by theirs. */
    private static final String CONDITIONS = "neoforge:conditions";
    /** The kinds of data file read here, by the folder each lies in. */
    private static final List<String> FOLDERS = List.of("recipe", "advancement", "loot_table", "tags", "loot_modifiers", "data_maps");

    /**
     * Every recipe, advancement, loot table, tag, loot modifier and data map the add-on ships - in its own namespace and
     * in the others it writes into - with its conditions: read by the game, and no word in it left unread.
     */
    static void everyWordIsRead(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DynamicOps<JsonElement> ops = server.reloadableRegistries().lookup().createSerializationContext(JsonOps.INSTANCE);
        Map<String, JsonObject> files = dataFiles(server);
        List<String> faults = new ArrayList<>();
        Map<String, Integer> read = new TreeMap<>();
        List<String> leftOut = new ArrayList<>();
        for (Map.Entry<String, JsonObject> file : files.entrySet()) {
            String folder = file.getKey().substring(file.getKey().indexOf(':') + 1, file.getKey().indexOf('/'));
            Codec<?> reader = reader(file.getKey());
            if (reader == null) {
                faults.add(file.getKey() + ": no reader for it here");
                continue;
            }
            JsonObject body = file.getValue().deepCopy();
            JsonElement conditions = body.remove(CONDITIONS);
            if (conditions != null) {
                name(faults, file.getKey() + "'s conditions", unread(ICondition.LIST_CODEC, ops, conditions));
            }
            if (folder.equals("data_maps")) {
                entries(body, ops, file.getKey(), faults);
            }
            List<String> words = unread(reader, ops, body);
            if (words == null && conditions != null && !hold(ops, conditions)) {
                leftOut.add(file.getKey());
                continue;
            }
            name(faults, file.getKey(), words);
            read.merge(folder, 1, Integer::sum);
        }
        check(helper, faults.isEmpty(), faults.size() + " of the add-on's data files carry a word the game does not read, or are not "
                + "read at all: " + String.join("; ", faults.subList(0, Math.min(12, faults.size()))));
        // the listing itself is held: a pack found under another name, or a folder renamed, would pass with nothing read
        for (String folder : FOLDERS) {
            check(helper, read.getOrDefault(folder, 0) > 0, "no " + folder + " file of the add-on's was read: " + read);
        }
        check(helper, read.getOrDefault("recipe", 0) >= 140 && read.getOrDefault("advancement", 0) >= 190 && read.getOrDefault("loot_table", 0) >= 80,
                "fewer data files were read than the add-on has: " + read);
        check(helper, leftOut.size() <= 24 && leftOut.stream().allMatch(name -> name.contains(":advancement/recipes/")),
                "only the unlocks of the ways round a part that is on are passed over as not loaded now: " + leftOut);
        helper.succeed();
    }

    /**
     * The check finds what it is for, and nothing else: in a recipe written out in full, a misspelt word at the top and
     * one inside its result are named - and not "category", which stands at the value it has anyway, nor a word the
     * recipe needs; in a tag, a misspelt "replace".
     */
    static void findsOne(GameTestHelper helper) {
        DynamicOps<JsonElement> ops = helper.getLevel().getServer().reloadableRegistries().lookup().createSerializationContext(JsonOps.INSTANCE);
        JsonElement recipe = JsonParser.parseString("""
                {"type": "minecraft:crafting_shapeless", "category": "misc", "grup": "sticks", "ingredients": ["minecraft:stick"],
                 "result": {"id": "minecraft:stick", "count": 1, "cont": 2}}""");
        List<String> found = unread(Recipe.DIRECT_CODEC, ops, recipe);
        check(helper, List.of("grup", "result.cont").equals(found), "a recipe's misspelt words are found, and only they: " + found);
        JsonElement tag = JsonParser.parseString("""
                {"replaec": true, "values": ["minecraft:stone", {"id": "minecraft:dirt", "required": false, "requierd": true}]}""");
        found = unread(TagFile.CODEC, ops, tag);
        check(helper, List.of("replaec", "values.requierd").equals(found), "a tag's misspelt words are found, and only they: " + found);
        JsonElement broken = JsonParser.parseString("""
                {"type": "minecraft:crafting_shapeless", "ingredients": ["minecraft:no_such_item"], "result": {"id": "minecraft:stick"}}""");
        check(helper, unread(Recipe.DIRECT_CODEC, ops, broken) == null, "a file the game cannot read is told apart");
        helper.succeed();
    }

    /**
     * A data map's entries each carry conditions of their own: taken off {@code map} as a file's are and read by their
     * own reader, the entry left out where they do not hold now - the game reads nothing of it then, and NeoForge's
     * reader cannot write such an entry out again.
     */
    private static void entries(JsonObject map, DynamicOps<JsonElement> ops, String file, List<String> faults) {
        if (!(map.get("values") instanceof JsonObject values)) {
            return;
        }
        for (String key : List.copyOf(values.keySet())) {
            if (values.get(key) instanceof JsonObject entry && entry.has(CONDITIONS)) {
                JsonElement conditions = entry.remove(CONDITIONS);
                name(faults, file + "'s conditions at " + key, unread(ICondition.LIST_CODEC, ops, conditions));
                if (!hold(ops, conditions)) {
                    values.remove(key);
                }
            }
        }
    }

    /** Whether {@code conditions}, a file's neoforge:conditions, hold now: whether the game loads the file. */
    private static boolean hold(DynamicOps<JsonElement> ops, JsonElement conditions) {
        return ICondition.LIST_CODEC.parse(ops, conditions).result()
                .map(all -> all.stream().allMatch(each -> each.test(ICondition.IContext.EMPTY))).orElse(true);
    }

    /** Adds what a file's reading found to the faults: its unread words, or that it was not read at all. */
    private static void name(List<String> faults, String file, List<String> unread) {
        if (unread == null) {
            faults.add(file + ": the game does not read it");
        } else if (!unread.isEmpty()) {
            faults.add(file + ": " + unread);
        }
    }

    /** The game's reader of the data file named {@code file} (namespace:folder/...), or null if this test knows none. */
    private static Codec<?> reader(String file) {
        String namespace = file.substring(0, file.indexOf(':'));
        String path = file.substring(file.indexOf(':') + 1);
        if (path.startsWith("recipe/")) {
            return Recipe.DIRECT_CODEC;
        }
        if (path.startsWith("advancement/")) {
            return Advancement.CODEC;
        }
        if (path.startsWith("loot_table/")) {
            return LootTable.DIRECT_CODEC;
        }
        if (path.startsWith("tags/")) {
            return TagFile.CODEC;
        }
        if (path.startsWith("loot_modifiers/")) {
            return IGlobalLootModifier.DIRECT_CODEC;
        }
        if (path.startsWith("data_maps/")) {
            // data_maps/<the registry>/<the map>.json, the map in the file's own namespace
            String[] parts = path.substring(0, path.length() - ".json".length()).split("/");
            if (parts.length != 3) {
                return null;
            }
            return dataMap(ResourceKey.createRegistryKey(Identifier.withDefaultNamespace(parts[1])), Identifier.fromNamespaceAndPath(namespace, parts[2]));
        }
        return null;
    }

    private static <R> Codec<?> dataMap(ResourceKey<Registry<R>> registry, Identifier id) {
        DataMapType<R, ?> type = RegistryManager.getDataMap(registry, id);
        return type == null ? null : fileOf(registry, type);
    }

    private static <R, T> Codec<DataMapFile<T, R>> fileOf(ResourceKey<Registry<R>> registry, DataMapType<R, T> type) {
        return DataMapFile.codec(registry, type);
    }

    /** The add-on's own data files of the kinds read here, by name (namespace:folder/path.json). */
    private static Map<String, JsonObject> dataFiles(MinecraftServer server) {
        Map<String, JsonObject> files = new TreeMap<>();
        PackResources pack = server.getResourceManager().listPacks().filter(one -> one.packId().equals("mod/" + NookTech.MODID)).findFirst().orElse(null);
        if (pack == null) {
            return files;
        }
        for (String namespace : pack.getNamespaces(PackType.SERVER_DATA)) {
            for (String folder : FOLDERS) {
                pack.listResources(PackType.SERVER_DATA, namespace, folder, (id, supplier) -> {
                    if (!id.getPath().endsWith(".json")) {
                        return;
                    }
                    try (InputStream in = supplier.get()) {
                        files.put(id.toString(), JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
                    } catch (java.io.IOException | RuntimeException unreadable) {
                        files.put(id.toString(), new JsonObject());  // read as nothing: named as a file the game does not read
                    }
                });
            }
        }
        return files;
    }

    /**
     * The words in {@code file} that {@code reader} does not read, each by its path from the top (a list's members under
     * the list's word); null if it does not read the file at all.
     */
    static <T> List<String> unread(Codec<T> reader, DynamicOps<JsonElement> ops, JsonElement file) {
        JsonElement copy = file.deepCopy();
        String before = reading(reader, ops, copy);
        if (before == null) {
            return null;
        }
        List<String> found = new ArrayList<>();
        walk(reader, ops, copy, copy, "", before, found);
        return found;
    }

    private static <T> void walk(Codec<T> reader, DynamicOps<JsonElement> ops, JsonElement file, JsonElement node, String path, String before,
            List<String> found) {
        if (node instanceof JsonObject object) {
            for (String word : List.copyOf(object.keySet())) {
                JsonElement value = object.get(word);
                if (value.isJsonNull()) {
                    continue;
                }
                object.add(word, wrong(value));
                String after = reading(reader, ops, file);
                object.add(word, value);
                if (before.equals(after)) {
                    found.add(path + word);
                } else {
                    walk(reader, ops, file, value, path + word + ".", before, found);
                }
            }
        } else if (node instanceof JsonArray array) {
            for (JsonElement member : array) {
                walk(reader, ops, file, member, path, before, found);
            }
        }
    }

    /** A value of another kind than {@code value}: a number for a word, a word for anything else. */
    private static JsonElement wrong(JsonElement value) {
        return value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? new JsonPrimitive(918273) : new JsonPrimitive("~");
    }

    /** What the game reads {@code file} as, written out again; null if it does not read it. */
    private static <T> String reading(Codec<T> reader, DynamicOps<JsonElement> ops, JsonElement file) {
        try {
            Optional<T> read = reader.parse(ops, file).result();
            return read.isEmpty() ? null : reader.encodeStart(ops, read.get()).result().map(JsonElement::toString).orElse(null);
        } catch (RuntimeException failed) {
            return null;
        }
    }
}

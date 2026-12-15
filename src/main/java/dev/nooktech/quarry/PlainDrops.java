package dev.nooktech.quarry;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifierManager;
import net.neoforged.neoforge.resource.NeoForgeReloadListeners;

/**
 * Which blocks' drops come out the same every time for a given tool, so the Large Quarry may work them out once a kind
 * and count them after (its drops were a quarter of its time and most of its garbage - the garbage that, collected, held
 * the server still for two or three seconds now and then while it dug as fast as it could).
 * <p>
 * A block is plain only when nothing could make its drops differ from one block to the next: it rolls its loot table as
 * every block does (it does not work its drops out in code of its own), no global loot modifier may reach its table, and
 * its table, read as data, has only what gives one answer for a block state and a
 * tool: pools of a fixed number of rolls with one entry each - an item, nothing, or alternatives of those (the first that
 * holds is taken, so still one) - under conditions on the tool, the block's state, an explosion (there is none) or those
 * joined, and functions that set a fixed count, copy the state or set components. A global loot modifier counts against
 * it unless its condition limits it to tables other than the block's (Tec's own soul soil find names two sifting
 * tables). A chance, a bonus by Fortune, a choice
 * by weight among several entries, a tag's random member, anything this does not know: not plain, rolled every time as
 * before. Stone, deepslate, dirt, sand, granite and the like are plain; gravel (its flint), ores (Fortune), leaves are not.
 */
public final class PlainDrops {
    private static final Set<String> ENTRIES = Set.of("item", "empty", "alternatives");
    private static final Set<String> CONDITIONS = Set.of("match_tool", "block_state_property", "survives_explosion", "inverted", "any_of", "all_of");
    private static final Set<String> FUNCTIONS = Set.of("explosion_decay", "set_count", "limit_count", "copy_state", "set_components", "furnace_smelt");

    /** The server's reloadable registries the answers below were found for: a reload asks again. */
    private static Object registries;
    /** The loot tables each loot modifier loaded may change (null: any), as read for {@link #registries}. */
    private static List<Set<String>> modifierTables = List.of();
    private static final Reference2BooleanOpenHashMap<Block> PLAIN = new Reference2BooleanOpenHashMap<>();

    private PlainDrops() {}

    /** Whether {@code state}'s drops come out the same every time for one tool, in {@code level}'s server as it is now. */
    public static boolean plain(ServerLevel level, BlockState state) {
        MinecraftServer server = level.getServer();
        if (registries != server.reloadableRegistries()) {
            registries = server.reloadableRegistries();
            PLAIN.clear();
            modifierTables = modifierTables(level);
        }
        Block block = state.getBlock();
        if (PLAIN.containsKey(block)) {
            return PLAIN.getBoolean(block);
        }
        boolean plain = understood(() -> rollsItsTable(block.getClass()) && untouched(block) && table(level, block));
        PLAIN.put(block, plain);
        return plain;
    }

    /**
     * What {@code question} answers, or no where another mod's block or table cannot be read at all: its class names one
     * this side has not got (a client's, on a dedicated server), which reading its methods asks for, or its codec throws.
     * Thrown on, it stopped the server from the quarry's tick (2026-12-14); such a block is rolled every time instead. Public for tests.
     */
    public static boolean understood(java.util.function.BooleanSupplier question) {
        try {
            return question.getAsBoolean();
        } catch (RuntimeException | LinkageError unreadable) {
            return false;
        }
    }

    /** For a GameTest's message: the loot modifiers' reach, whether the block rolls its table, its table as data. */
    public static String explain(ServerLevel level, BlockState state) {
        plain(level, state);
        Block block = state.getBlock();
        String json = block.getLootTable().map(key -> LootTable.DIRECT_CODEC.encodeStart(level.registryAccess().createSerializationContext(JsonOps.INSTANCE),
                level.getServer().reloadableRegistries().getLootTable(key)).result().map(Object::toString).orElse("?")).orElse("none");
        return "modifiers " + modifierTables + ", rolls its table " + rollsItsTable(block.getClass()) + ", table " + json;
    }

    /** The token the answers are kept under: they hold until the server's registries are reloaded. */
    static Object generation(ServerLevel level) {
        return level.getServer().reloadableRegistries();
    }

    /**
     * The loot tables each global loot modifier loaded may change, read from its condition (NeoForge's loot_table_id,
     * alone or joined): null in the list for one that may change any (no such condition, or one this cannot read). Tec's
     * own (a soul soil sifting's find) names two sifting tables, and leaves every block's alone.
     */
    private static List<Set<String>> modifierTables(ServerLevel level) {
        List<Set<String>> reach = new ArrayList<>();
        LootModifierManager manager = level.getServer().getServerResources().managers().getListener(NeoForgeReloadListeners.LOOT_MODIFIERS_KEY);
        if (manager == null) {
            return reach;
        }
        var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (IGlobalLootModifier modifier : manager.getSortedModifiers()) {
            Set<String> limit = null;
            try {
                Optional<JsonElement> json = IGlobalLootModifier.DIRECT_CODEC.encodeStart(ops, modifier).result();
                limit = json.isPresent() && json.get().isJsonObject() ? tables(conditionsOf(json.get().getAsJsonObject())) : null;
            } catch (RuntimeException | LinkageError unreadable) {
                // a modifier that cannot be written back: it may change any table
            }
            reach.add(limit);
        }
        return reach;
    }

    /** The tables a list of conditions (all of which must hold) limits a modifier to; null for no limit read. */
    private static Set<String> tables(List<JsonObject> conditions) {
        for (JsonObject condition : conditions) {
            Set<String> limit = tables(condition);
            if (limit != null) {
                return limit;
            }
        }
        return null;
    }

    private static Set<String> tables(JsonObject condition) {
        String type = typeOf(condition);
        if ("neoforge:loot_table_id".equals(type) && condition.has("loot_table_id")) {
            return Set.of(condition.get("loot_table_id").getAsString());
        }
        if ("all_of".equals(type)) {
            return tables(listOf(condition.get("terms")));
        }
        if ("any_of".equals(type)) {
            Set<String> all = new HashSet<>();
            for (JsonObject term : listOf(condition.get("terms"))) {
                Set<String> limit = tables(term);
                if (limit == null) {
                    return null;
                }
                all.addAll(limit);
            }
            return all;
        }
        return null;
    }

    /** Whether no loot modifier loaded may change {@code block}'s drops. */
    private static boolean untouched(Block block) {
        String table = block.getLootTable().map(key -> key.identifier().toString()).orElse("");
        for (Set<String> limit : modifierTables) {
            if (limit == null || limit.contains(table)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether BlockBehaviour still has the getDrops looked for by name below: a game version that renames it would leave no
     * block to override it, every one would read as plain, and one that works its drops out itself would be counted wrong.
     */
    private static final boolean KNOWN = known();

    private static boolean known() {
        try {
            BlockBehaviour.class.getDeclaredMethod("getDrops", BlockState.class, LootParams.Builder.class);
            return true;
        } catch (NoSuchMethodException renamed) {
            return false;
        }
    }

    /** Whether {@code type} keeps BlockBehaviour's getDrops, which rolls the block's loot table and nothing else. Public for tests. */
    public static boolean rollsItsTable(Class<?> type) {
        if (!KNOWN) {
            return false; // rolled every time: slower, never wrong
        }
        for (Class<?> at = type; at != null && at != BlockBehaviour.class; at = at.getSuperclass()) {
            try {
                at.getDeclaredMethod("getDrops", BlockState.class, LootParams.Builder.class);
                return false;
            } catch (NoSuchMethodException none) {
                // not here: on up
            }
        }
        return true;
    }

    private static boolean table(ServerLevel level, Block block) {
        Optional<ResourceKey<LootTable>> key = block.getLootTable();
        if (key.isEmpty()) {
            return true; // drops nothing, every time
        }
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key.get());
        Optional<JsonElement> json = LootTable.DIRECT_CODEC.encodeStart(level.registryAccess().createSerializationContext(JsonOps.INSTANCE), table)
                .result();
        if (json.isEmpty() || !json.get().isJsonObject()) {
            return false;
        }
        return plainTable(json.get().getAsJsonObject());
    }

    /** Whether the loot table {@code root}, as JSON, gives one answer for a tool. Public for tests. */
    public static boolean plainTable(JsonObject root) {
        if (!functionsOk(root)) {
            return false;
        }
        JsonElement pools = root.get("pools");
        if (pools == null) {
            return true;
        }
        if (!pools.isJsonArray()) {
            return false;
        }
        for (JsonElement pool : pools.getAsJsonArray()) {
            if (!pool.isJsonObject() || !pool(pool.getAsJsonObject())) {
                return false;
            }
        }
        return true;
    }

    private static boolean pool(JsonObject pool) {
        if (!constant(pool.get("rolls")) || pool.has("bonus_rolls") && !zero(pool.get("bonus_rolls"))) {
            return false;
        }
        if (!conditionsOk(pool) || !functionsOk(pool)) {
            return false;
        }
        List<JsonObject> entries = listOf(pool.get("entries"));
        return pool.has("entries") && entries.size() <= 1 && (entries.isEmpty() || entry(entries.getFirst()));
    }

    private static boolean entry(JsonObject entry) {
        String type = typeOf(entry);
        if (type == null || !ENTRIES.contains(type) || !conditionsOk(entry) || !functionsOk(entry)) {
            return false;
        }
        if (type.equals("alternatives")) {
            if (!entry.has("children")) {
                return false;
            }
            for (JsonObject child : listOf(entry.get("children"))) {
                if (!entry(child)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether every condition on {@code owner} (its "conditions" list or its one "condition") is one that gives one answer. */
    private static boolean conditionsOk(JsonObject owner) {
        for (JsonObject condition : conditionsOf(owner)) {
            if (!conditionOk(condition)) {
                return false;
            }
        }
        return true;
    }

    private static boolean conditionOk(JsonObject condition) {
        String type = typeOf(condition);
        if (type == null || !CONDITIONS.contains(type)) {
            return false;
        }
        if (type.equals("inverted")) {
            JsonElement term = condition.get("term");
            return term != null && term.isJsonObject() && conditionOk(term.getAsJsonObject());
        }
        if (type.equals("any_of") || type.equals("all_of")) {
            for (JsonObject term : listOf(condition.get("terms"))) {
                if (!conditionOk(term)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Whether every function on {@code owner} gives one answer: a fixed count, the state copied, components set... (26.3
     * writes them under "modifier"; older tables under "functions".)
     */
    private static boolean functionsOk(JsonObject owner) {
        List<JsonObject> functions = new ArrayList<>();
        for (String key : new String[] {"modifier", "modifiers", "functions", "function"}) {
            functions.addAll(listOf(owner.get(key)));
        }
        for (JsonObject function : functions) {
            String type = typeOf(function);
            if (type == null || !FUNCTIONS.contains(type) || !conditionsOk(function)) {
                return false;
            }
            if (type.equals("set_count") && (!constant(function.get("count")) || function.has("add") && function.get("add").getAsBoolean())) {
                return false;
            }
            // a limit between bounds rolled each time would be fixed at its first roll (the 2026-12-04 review)
            if (type.equals("limit_count") && !constantLimit(function.get("limit"))) {
                return false;
            }
        }
        return true;
    }

    /** Its conditions: a "conditions" list, or one "condition" (an object, or a list). */
    private static List<JsonObject> conditionsOf(JsonObject owner) {
        List<JsonObject> all = new ArrayList<>(listOf(owner.get("conditions")));
        all.addAll(listOf(owner.get("condition")));
        return all;
    }

    /** {@code element} as objects: a list's objects, an object alone; a list holding anything else gives a non-object marker. */
    private static List<JsonObject> listOf(JsonElement element) {
        List<JsonObject> list = new ArrayList<>();
        if (element == null) {
            return list;
        }
        if (element.isJsonObject()) {
            list.add(element.getAsJsonObject());
        } else if (element.isJsonArray()) {
            for (JsonElement one : element.getAsJsonArray()) {
                list.add(one.isJsonObject() ? one.getAsJsonObject() : new JsonObject()); // an empty object: no type, so not allowed
            }
        } else {
            list.add(new JsonObject());
        }
        return list;
    }

    /** A condition's, function's or entry's type: its "type" (26.3), or the older "condition" / "function" key. */
    private static String typeOf(JsonObject object) {
        for (String key : new String[] {"type", "condition", "function"}) {
            String id = id(object.get(key));
            if (id != null) {
                return id;
            }
        }
        return null;
    }

    /** Whether a number provider is a fixed number: a plain number, or one of type constant. */
    private static boolean constant(JsonElement value) {
        if (value == null) {
            return false;
        }
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            return true;
        }
        return value.isJsonObject() && "constant".equals(id(value.getAsJsonObject().get("type")));
    }

    /** A limit_count's range: a fixed number, or its min and max each fixed or left out. */
    private static boolean constantLimit(JsonElement limit) {
        if (limit == null || limit.isJsonPrimitive()) {
            return constant(limit);
        }
        if (!limit.isJsonObject()) {
            return false;
        }
        JsonObject range = limit.getAsJsonObject();
        return (!range.has("min") || constant(range.get("min"))) && (!range.has("max") || constant(range.get("max")));
    }

    private static boolean zero(JsonElement value) {
        return value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() && value.getAsDouble() == 0.0
                || value.isJsonObject() && "constant".equals(id(value.getAsJsonObject().get("type")))
                && value.getAsJsonObject().has("value") && value.getAsJsonObject().get("value").getAsDouble() == 0.0;
    }

    /** A type id without the minecraft namespace; null when it is not a string. */
    private static String id(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            return null;
        }
        String id = value.getAsString();
        return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
    }
}

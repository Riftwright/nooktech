package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.afterTest;
import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nooktech.NookTech;
import dev.nooktech.cart.HandTruck;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.ropeway.Gondola;
import dev.nooktech.ropeway.GondolaItem;
import dev.nooktech.ropeway.RopewayLinks;
import dev.nooktech.ropeway.RopewayStationBlock;
import dev.nooktech.ropeway.RopewayStationBlockEntity;
import dev.nooktech.ropeway.RopewayTowerBlock;
import dev.nooktech.ropeway.RopewayTowerBlockEntity;
import dev.nooktech.upgrade.MachineUpgrades;
import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nooktech.zipline.ZiplineAnchorBlock;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Worlds from earlier versions of the add-on keep what is in them, as Nookworks checks its own (its gametest/SaveCompat
 * is the model): a fixture is what one release saved - every block of ours set down in a grid (double blocks whole),
 * with items, fluids and energy put in what takes them; Nookworks' blocks that hold a block entity of ours (the Baler);
 * four of Nookworks' machines with something of ours fitted (a gear, a speed setting, an electrode worn a little); and
 * beside the grid a scene of what a world keeps of ours beyond single blocks: a ropeway line (two stations, a tower, the
 * cable) with a gondola docked at a station with cargo in it, a hand truck carrying a filled barrel, two utility poles
 * wired with charge in them, and two zipline anchors with a cable between them. Beside the structure, what each place
 * held (the block, its state, its block entity, the items, fluids and energy it shows, what is fitted) and what each
 * entity of ours was (its kind, where it is, what it holds).
 * <p>
 * The test sets each fixture down - the game's data fixers and our readers at work as on a world opened from disk, no
 * neighbour updated - and finds the same, place by place; and every block entity and entity of ours saves again at
 * least what it was kept with, value for value (a key renamed or no longer read is a key lost; a new one is free).
 * Then the grid is taken away and, two seconds on, the scene is looked at again: the gondola still docked with its
 * cargo, the truck still loaded, nothing broken, nothing dropped. The scene's entities are read from their save as a
 * chunk read from disk brings them in. (A zipline trolley is not in it: one with no rider goes at once, and with a rider
 * it is kept in the player's save, not the world's.)
 * <p>
 * Every run also makes this build's own fixture and checks it the same way - read back through the structure's save,
 * as a file is - so the machinery works before a release keeps one, and a reader that misses what its own writer wrote
 * shows at once. A release keeps its fixture with {@code .\tools\gradle.ps1 runGameTestServer -PcaptureCompat
 * '-PonlyTests=save_compat'}, which writes {@code data/nooktech/structure/compat/<version>.nbt} and {@code .json}; it
 * is added to {@link #FIXTURES} and kept for good (1.0's first, DECISIONS.md 2026-12-05: for catching a break in
 * development, not a promise to anyone). A change that does not keep an old world's things fails it; one that changes
 * them on purpose, with a fix for old worlds, says so in {@link #intended}. Neither file goes in the jar.
 */
final class SaveCompat {
    /** The fixtures kept, oldest first: each one release's. 1.0's is the first, kept as 1.0 is released (2026-12-06). */
    static final List<String> FIXTURES = List.of("1_0_0", "1_0_1", "1_1_0_mc26_3", "1_1_0", "1_2_0_mc26_3", "1_2_0", "1_3_0_mc26_3", "1_3_0",
            "1_3_1_mc26_3", "1_3_1", "1_3_2_mc26_3", "1_3_2", "1_3_2_1", "1_4_0_mc26_3", "1_4_0",
            "1_5_0_mc26_3", "1_5_0", "1_6_0_mc26_3", "1_6_0", "1_7_0_mc26_3", "1_7_0",
            "1_8_0_mc26_3", "1_8_0");
    /** Where a fixture is set down: far from the tests' own plots and from Nookworks' fixtures (48000, 140, 48000). */
    private static final BlockPos AT = new BlockPos(52000, 150, -52000);
    private static final int PER_ROW = 16;
    /** The scene of entities and linked blocks: its size, and the gap between it and the grid of blocks. */
    private static final Vec3i SCENE = new Vec3i(16, 6, 8);
    private static final int SCENE_GAP = 3;
    /** How long the scene is left to tick before it is kept (a gondola docks, a pole's network forms). */
    private static final int SETTLE = 5;
    /** How long a scene is left to tick before it is looked at again. */
    private static final int LATER = 40;
    /** How long the plot is waited for to load, in real time, and the most ticks that can take (a tick waited sleeps 2 ms). */
    private static final long WAIT_NANOS = 60_000_000_000L;
    private static final int WAIT_TICKS = 31_000;
    /** Keys an entity's save holds that are not its own to keep: where it is (told apart) and who it is (new each load). */
    private static final Set<String> ENTITY_KEYS_NOT_KEPT = Set.of("Pos", "UUID");

    private SaveCompat() {}

    static void register() {
        String dir = System.getProperty("nooktech.captureCompat");
        String name = System.getProperty("nooktech.captureCompatName");
        if (dir != null && name != null) {
            // a release keeping its fixture (the check of the fixtures waits for the next run, the new one in)
            test("save_compat_capture", WAIT_TICKS + 100, helper -> capture(helper, Path.of(dir), name));
        } else {
            test("save_compat_old_worlds_keep_every_block_and_entity", WAIT_TICKS + 200 + (LATER + 10) * (FIXTURES.size() + 1),
                    SaveCompat::oldWorlds);
        }
    }

    // ---- the test ----

    private record Fixture(String name, @Nullable StructureTemplate template, @Nullable JsonObject expected) {}

    private static void oldWorlds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // the plot of the largest fixture, this build's among them, kept loaded and ticking throughout
        Vec3i most = size(blocks().size());
        for (String name : FIXTURES) {
            Vec3i size = level.getStructureTemplateManager().get(NookTech.id("compat/" + name)).map(StructureTemplate::getSize).orElse(most);
            most = new Vec3i(Math.max(most.getX(), size.getX()), Math.max(most.getY(), size.getY()), Math.max(most.getZ(), size.getZ()));
        }
        Vec3i plot = most;
        load(level, plot);
        force(level, plot, true);
        afterTest(helper, () -> force(level, plot, false));
        whenReady(helper, plot, System.nanoTime() + WAIT_NANOS, () -> make(helper, (made, json) -> {
            // this build's fixture read back through the structure's save, as a file is
            StructureTemplate template = StructureTemplate.load(level.holderLookup(Registries.BLOCK), made.save(new CompoundTag()));
            List<Fixture> fixtures = new ArrayList<>();
            fixtures.add(new Fixture("this build", template, json));
            for (String name : FIXTURES) {
                fixtures.add(new Fixture(name, level.getStructureTemplateManager().get(NookTech.id("compat/" + name)).orElse(null),
                        expectations(name)));
            }
            step(helper, fixtures, 0, new ArrayList<>(), new int[1]);
        }));
    }

    /** Fixture {@code index} set down and looked at, then the next; at the end, what was found. */
    private static void step(GameTestHelper helper, List<Fixture> fixtures, int index, List<String> problems, int[] checked) {
        ServerLevel level = helper.getLevel();
        if (index == fixtures.size()) {
            check(helper, problems.isEmpty(), problems.size() + " thing(s) changed: "
                    + String.join("; ", problems.subList(0, Math.min(30, problems.size()))));
            check(helper, checked[0] > 50 * fixtures.size(), "the fixtures hold too little: " + checked[0] + " places");
            helper.succeed();
            return;
        }
        Fixture fixture = fixtures.get(index);
        String name = fixture.name();
        StructureTemplate template = fixture.template();
        JsonObject expected = fixture.expected();
        if (template == null || expected == null) {
            problems.add(name + ": fixture missing");
            step(helper, fixtures, index + 1, problems, checked);
            return;
        }
        Vec3i size = template.getSize();
        clearAll(level, size);
        // as a chunk read from disk is set: no neighbour updates, no shapes worked out, no drops; its entities after
        template.placeInWorld(level, AT, AT, new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true),
                RandomSource.create(0), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        CompoundTag saved = template.save(new CompoundTag());
        loadEntities(level, saved, name, problems);
        JsonObject places = expected.getAsJsonObject("places");
        for (Map.Entry<String, JsonElement> entry : places.entrySet()) {
            JsonObject now = place(level, at(entry.getKey()));
            JsonObject was = intended(name, entry.getValue().getAsJsonObject());
            if (!now.equals(was)) {
                problems.add(name + " at " + entry.getKey() + ": was " + was + ", now " + now);
            }
            checked[0]++;
        }
        blocksKeepTheirSaves(level, saved, name, problems);
        List<JsonObject> entities = new ArrayList<>();
        expected.getAsJsonArray("entities").forEach(e -> entities.add(e.getAsJsonObject()));
        compareEntities(level, name + " as it loads", size, entities, problems);
        // the grid goes, so its machines do nothing while the scene is watched
        JsonObject scene = expected.getAsJsonObject("scene");
        AABB sceneBox = AABB.encapsulatingFullBlocks(at(scene.get("from").getAsString()), at(scene.get("to").getAsString()));
        for (BlockPos pos : BlockPos.betweenClosed(AT, AT.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
            if (!sceneBox.contains(Vec3.atCenterOf(pos))) {
                clear(level, pos);
            }
        }
        helper.runAfterDelay(LATER, () -> {
            compareEntities(level, name + " two seconds on", size, entities, problems);
            for (Map.Entry<String, JsonElement> entry : places.entrySet()) {
                BlockPos pos = at(entry.getKey());
                if (sceneBox.contains(Vec3.atCenterOf(pos))) {
                    String was = intended(name, entry.getValue().getAsJsonObject()).get("state").getAsString();
                    String now = BlockStateParser.serialize(level.getBlockState(pos));
                    if (!was.equals(now)) {
                        problems.add(name + " two seconds on, at " + entry.getKey() + ": was " + was + ", now " + now);
                    }
                }
            }
            List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, box(size));
            if (!dropped.isEmpty()) {
                problems.add(name + " two seconds on: dropped " + dropped.stream().map(ItemEntity::getItem).toList());
            }
            clearAll(level, size);
            step(helper, fixtures, index + 1, problems, checked);
        });
    }

    /**
     * What a place from fixture {@code name} is meant to be now, where a version changed it on purpose - each change named
     * here, with its reason and the fix for old worlds that makes it so.
     */
    static JsonObject intended(String name, JsonObject was) {
        String state = was.get("state").getAsString();
        if (!was.has("entity") && (state.matches(NookTech.MODID + ":(zipline_anchor|ropeway_station)\\[.*part=[12].*")
                || state.matches(NookTech.MODID + ":large_battery\\[.*half=upper.*"))) {
            // after 1.2.0 (2026-12-10): the upper parts of these have an empty block entity (UpperPartBlockEntity), so world
            // generation's placeholder there finds one; one from before had none, and is given it as it loads - holding
            // nothing, it changes nothing else
            JsonObject now = was.deepCopy();
            now.addProperty("entity", NookTech.MODID + ":upper_part");
            return now;
        }
        if (state.startsWith(NookTech.MODID + ":brine_cauldron[level=")) {
            // after 1.7.0 (the user, 2026-12-27): what it quenched lies in the cauldron until it is drawn out (quench/
            // BrineCauldronBlock, ingot); one from before put it out at once, and loads with none
            JsonObject now = was.deepCopy();
            now.addProperty("state", state.replace("[level=", "[ingot=none,level="));
            return now;
        }
        return was;
    }

    /**
     * Every block entity the fixture kept saves again at least what it was kept with: of one of ours, all of it; of
     * Nookworks', what the add-on attached to it.
     */
    private static void blocksKeepTheirSaves(ServerLevel level, CompoundTag saved, String name, List<String> problems) {
        for (CompoundTag info : saved.getListOrEmpty("blocks").compoundStream().toList()) {
            CompoundTag kept = info.getCompound("nbt").orElse(null);
            if (kept == null) {
                continue;
            }
            ListTag step = info.getListOrEmpty("pos");
            BlockPos pos = AT.offset(step.getIntOr(0, 0), step.getIntOr(1, 0), step.getIntOr(2, 0));
            CompoundTag was = ourPart(kept);
            if (was.isEmpty()) {
                continue;
            }
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity == null) {
                problems.add(name + " at " + rel(pos) + ": its block entity is gone, it kept " + kept.getStringOr("id", "?"));
                continue;
            }
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            entity.saveWithId(output);
            within(name + " at " + rel(pos) + " (" + kept.getStringOr("id", "?") + ")", was, ourPart(output.buildResult()), Set.of("x", "y", "z"), problems);
        }
    }

    /** Of a block entity's save, what is the add-on's: all of it if the block entity is ours, else what is attached of ours. */
    private static CompoundTag ourPart(CompoundTag nbt) {
        if (Identifier.parse(nbt.getStringOr("id", "minecraft:air")).getNamespace().equals(NookTech.MODID)) {
            return nbt;
        }
        CompoundTag ours = new CompoundTag();
        CompoundTag attachments = nbt.getCompoundOrEmpty("neoforge:attachments");
        for (String key : attachments.keySet()) {
            if (key.startsWith(NookTech.MODID + ":")) {
                ours.put(key, attachments.get(key).copy());
            }
        }
        return ours;
    }

    /** Every key of {@code was} in {@code now} with the same value (compounds within compounds alike), but {@code skip}. */
    private static void within(String where, Tag was, @Nullable Tag now, Set<String> skip, List<String> problems) {
        if (was instanceof CompoundTag compound && now instanceof CompoundTag nowCompound) {
            for (String key : compound.keySet()) {
                if (!skip.contains(key)) {
                    within(where + "." + key, compound.get(key), nowCompound.get(key), Set.of(), problems);
                }
            }
        } else if (!was.equals(now)) {
            problems.add(where + ": kept " + cut(was) + ", saves " + (now == null ? "nothing" : cut(now)));
        }
    }

    private static String cut(Tag tag) {
        String text = tag.toString();
        return text.length() > 160 ? text.substring(0, 160) + "..." : text;
    }

    /**
     * The fixture's entities as a chunk read from disk brings them in, each read from its save where it was (not set down
     * as a structure sets down a copy), and each saving again at least what it was kept with.
     */
    private static void loadEntities(ServerLevel level, CompoundTag saved, String name, List<String> problems) {
        for (CompoundTag info : saved.getListOrEmpty("entities").compoundStream().toList()) {
            CompoundTag nbt = info.getCompoundOrEmpty("nbt").copy();
            ListTag step = info.getListOrEmpty("pos");
            ListTag pos = new ListTag();
            pos.add(DoubleTag.valueOf(AT.getX() + step.getDoubleOr(0, 0.0)));
            pos.add(DoubleTag.valueOf(AT.getY() + step.getDoubleOr(1, 0.0)));
            pos.add(DoubleTag.valueOf(AT.getZ() + step.getDoubleOr(2, 0.0)));
            nbt.put("Pos", pos);
            nbt.remove("UUID"); // a new one: this build's own scene was here a moment ago
            List<Entity> loaded = new ArrayList<>();
            EntityType.loadEntityRecursive(nbt, level, new EntitySpawnRequest(EntitySpawnReason.LOAD, false), entity -> {
                loaded.add(entity);
                return entity;
            });
            if (loaded.isEmpty()) {
                problems.add(name + ": an entity does not load: " + nbt.getStringOr("id", "?"));
                continue;
            }
            Entity entity = loaded.getFirst();
            if (ours(entity.getType())) {
                TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                entity.save(output);
                within(name + " " + nbt.getStringOr("id", "?"), nbt, output.buildResult(), ENTITY_KEYS_NOT_KEPT, problems);
            }
            level.addLegacyChunkEntities(loaded.stream());
        }
    }

    /** The entities of ours in the fixture's place against {@code expected}, as two lists of descriptions. */
    private static void compareEntities(ServerLevel level, String when, Vec3i size, List<JsonObject> expected, List<String> problems) {
        List<String> was = expected.stream().map(JsonObject::toString).sorted().toList();
        List<String> now = entities(level, size).stream().map(JsonObject::toString).sorted().toList();
        if (!was.equals(now)) {
            List<String> gone = new ArrayList<>(was);
            now.forEach(gone::remove);
            List<String> come = new ArrayList<>(now);
            was.forEach(come::remove);
            problems.add(when + ": entities were " + was.size() + ", now " + now.size() + "; not found " + gone + "; found instead " + come);
        }
    }

    private static @Nullable JsonObject expectations(String name) {
        String path = "/data/" + NookTech.MODID + "/structure/compat/" + name + ".json";
        try (var in = SaveCompat.class.getResourceAsStream(path)) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            return null;
        }
    }

    // ---- what a place holds ----

    /**
     * The block, its state and its block entity; of a block entity of ours, the items, fluids and energy in it as a
     * player's hopper or pipe would find them; of one of Nookworks', what the add-on fitted in it.
     */
    static JsonObject place(ServerLevel level, BlockPos pos) {
        JsonObject out = new JsonObject();
        out.addProperty("state", BlockStateParser.serialize(level.getBlockState(pos)));
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null) {
            return out;
        }
        Identifier type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType());
        out.addProperty("entity", String.valueOf(type));
        if (entity instanceof dev.nooktech.machine.UpperPartBlockEntity) {
            return out; // it holds nothing: what its block's handlers show is its foot's, described there
        }
        if (type == null || !type.getNamespace().equals(NookTech.MODID)) {
            MachineUpgrades fitted = entity.getExistingDataOrNull(TecAttachments.UPGRADES.get());
            if (fitted != null) {
                out.addProperty("fitted", stack(fitted.part()) + ", power " + fitted.power());
            }
            return out;
        }
        TreeMap<String, Long> items = new TreeMap<>();
        if (entity instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty()) {
                    items.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), (long) stack.getCount(), Long::sum);
                }
            }
        } else {
            ResourceHandler<ItemResource> handler = firstOf(level, pos, Capabilities.Item.BLOCK);
            if (handler != null) {
                for (int i = 0; i < handler.size(); i++) {
                    ItemResource resource = handler.getResource(i);
                    if (!resource.isEmpty()) {
                        items.merge(BuiltInRegistries.ITEM.getKey(resource.getItem()).toString(), handler.getAmountAsLong(i), Long::sum);
                    }
                }
            }
        }
        if (!items.isEmpty()) {
            out.add("items", counts(items));
        }
        ResourceHandler<FluidResource> fluids = firstOf(level, pos, Capabilities.Fluid.BLOCK);
        if (fluids != null) {
            TreeMap<String, Long> amounts = new TreeMap<>();
            for (int i = 0; i < fluids.size(); i++) {
                FluidResource resource = fluids.getResource(i);
                if (!resource.isEmpty()) {
                    amounts.merge(BuiltInRegistries.FLUID.getKey(resource.getFluid()).toString(), fluids.getAmountAsLong(i), Long::sum);
                }
            }
            if (!amounts.isEmpty()) {
                out.add("fluids", counts(amounts));
            }
        }
        EnergyHandler energy = firstOf(level, pos, Capabilities.Energy.BLOCK);
        if (energy != null && energy.getAmountAsLong() > 0) {
            out.addProperty("energy", energy.getAmountAsLong());
        }
        return out;
    }

    private static JsonArray counts(TreeMap<String, Long> counts) {
        JsonArray array = new JsonArray();
        counts.forEach((id, n) -> array.add(id + " " + n));
        return array;
    }

    /** An item as kept: its count and id, and how worn it is. */
    private static String stack(ItemStack stack) {
        if (stack.isEmpty()) {
            return "nothing";
        }
        return stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()) + (stack.isDamaged() ? " worn " + stack.getDamageValue() : "");
    }

    /** A capability of the block at {@code pos}: its own (no side) if it has one, else the first side's that does. */
    private static <T> @Nullable T firstOf(ServerLevel level, BlockPos pos, BlockCapability<T, @Nullable Direction> capability) {
        T found = level.getCapability(capability, pos, null);
        for (Direction side : Direction.values()) {
            if (found != null) {
                break;
            }
            found = level.getCapability(capability, pos, side);
        }
        return found;
    }

    // ---- what an entity is ----

    private static List<JsonObject> entities(ServerLevel level, Vec3i size) {
        return level.getEntitiesOfClass(Entity.class, box(size), e -> !e.isRemoved() && ours(e.getType())).stream()
                .map(SaveCompat::entity).toList();
    }

    private static boolean ours(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(NookTech.MODID);
    }

    /**
     * An entity of ours as it is now: its kind, where it is and which way it faces (from the fixture's corner, to a
     * hundredth of a block and a tenth of a degree), and what it holds - a gondola's state, home and cargo, a truck's load.
     */
    static JsonObject entity(Entity entity) {
        JsonObject out = new JsonObject();
        out.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        Vec3 at = entity.position().subtract(Vec3.atLowerCornerOf(AT));
        out.addProperty("at", round(at.x, 100) + "," + round(at.y, 100) + "," + round(at.z, 100));
        out.addProperty("yaw", round(Mth.wrapDegrees(entity.getYRot()), 10));
        if (entity instanceof Gondola gondola) {
            out.addProperty("state", gondola.state().name());
            out.addProperty("from", rel(gondola.from()));
            if (gondola.home() != null) {
                out.addProperty("home", rel(gondola.home()));
            }
            // what it carries, slot by slot (saved so since 1.0: as a bare list before, a reload closed its gaps)
            JsonArray cargo = new JsonArray();
            for (int slot = 0; slot < gondola.cargo().getContainerSize(); slot++) {
                ItemStack stack = gondola.cargo().getItem(slot);
                if (!stack.isEmpty()) {
                    cargo.add(slot + ": " + stack(stack));
                }
            }
            out.add("cargo", cargo);
        }
        if (entity instanceof HandTruck truck && truck.carried() != null) {
            // each block's state where it stands in the load, and the items its block entity keeps
            JsonArray parts = new JsonArray();
            for (CarriedBlock.Part part : truck.carried().parts()) {
                StringBuilder line = new StringBuilder(part.offset().toShortString() + " " + part.state());
                if (part.data() != null) {
                    ListTag items = part.data().getListOrEmpty("Items");
                    for (int i = 0; i < items.size(); i++) {
                        CompoundTag item = items.getCompoundOrEmpty(i);
                        line.append(" | ").append(item.getByteOr("Slot", (byte) 0)).append(": ").append(item.getIntOr("count", 1))
                                .append(" ").append(item.getStringOr("id", "?"));
                    }
                }
                parts.add(line.toString());
            }
            out.add("carries", parts);
            out.addProperty("facing", truck.loadedFacing().getSerializedName());
        }
        return out;
    }

    private static String rel(BlockPos pos) {
        BlockPos step = pos.subtract(AT);
        return step.getX() + "," + step.getY() + "," + step.getZ();
    }

    /** {@code value} to the nearest 1/{@code per}, as a number with no -0. */
    private static double round(double value, int per) {
        return Math.round(value * per) / (double) per + 0.0;
    }

    /** The place {@code "x,y,z"} from the fixture's corner. */
    private static BlockPos at(String key) {
        String[] xyz = key.split(",");
        return AT.offset(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
    }

    // ---- making a fixture ----

    /** Every block of ours a world can hold but our liquids themselves, then Nookworks' blocks that hold a block entity of ours. */
    private static List<Block> blocks() {
        List<Block> blocks = new ArrayList<>(BuiltInRegistries.BLOCK.stream()
                .filter(block -> BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(NookTech.MODID))
                .filter(block -> !(block instanceof LiquidBlock))
                .toList());
        List<BlockEntityType<?>> ours = BuiltInRegistries.BLOCK_ENTITY_TYPE.stream()
                .filter(type -> BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).getNamespace().equals(NookTech.MODID)).toList();
        BuiltInRegistries.BLOCK.stream()
                .filter(block -> !BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(NookTech.MODID))
                .filter(block -> ours.stream().anyMatch(type -> type.isValid(block.defaultBlockState())))
                .sorted(Comparator.comparing(block -> BuiltInRegistries.BLOCK.getKey(block).toString()))
                .forEach(blocks::add);
        blocks.addAll(fitted());
        return blocks;
    }

    /** Nookworks' machines with something of ours fitted, in order (see {@link #fit}). */
    private static List<Block> fitted() {
        return List.of(ModBlocks.CRUSHER.get(), ModBlocks.ELECTRIC_FURNACE.get(), ModBlocks.ELECTROLYTIC_CELL.get(), ModBlocks.RETORT.get());
    }

    private static int sceneZ(int blocks) {
        return (blocks + PER_ROW - 1) / PER_ROW * 3 + SCENE_GAP;
    }

    private static Vec3i size(int blocks) {
        return new Vec3i(Math.max(PER_ROW * 2, SCENE.getX()), Math.max(4, SCENE.getY()), sceneZ(blocks) + SCENE.getZ());
    }

    /** The fixture made: the release's own, kept on disk. */
    private static void capture(GameTestHelper helper, Path dir, String name) {
        ServerLevel level = helper.getLevel();
        Vec3i size = size(blocks().size());
        load(level, size);
        force(level, size, true);
        afterTest(helper, () -> force(level, size, false));
        whenReady(helper, size, System.nanoTime() + WAIT_NANOS, () -> make(helper, (template, json) -> {
            json.addProperty("version", name.replace('_', '.'));
            try {
                Files.createDirectories(dir);
                StructureTemplateManager.save(dir.resolve(name + ".nbt"), template, false);
                Files.writeString(dir.resolve(name + ".json"), new GsonBuilder().setPrettyPrinting().create().toJson(json) + "\n",
                        StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new IllegalStateException("cannot write the fixture to " + dir, e);
            }
            clearAll(level, size);
            NookTech.LOGGER.info("save compat fixture {}: {} places, {} entities, written to {}", name,
                    json.getAsJsonObject("places").size(), json.getAsJsonArray("entities").size(), dir);
            helper.succeed();
        }));
    }

    /**
     * Every block of ours set down, filled and kept, and the scene beside them: the fixture of the build that runs it,
     * handed to {@code then} with what each place and entity held. The scene is set first and given a few ticks; the
     * grid after, so no machine in it works on what it was given before it is kept.
     */
    private static void make(GameTestHelper helper, BiConsumer<StructureTemplate, JsonObject> then) {
        ServerLevel level = helper.getLevel();
        List<Block> blocks = blocks();
        Vec3i size = size(blocks.size());
        BlockPos scene = AT.offset(0, 0, sceneZ(blocks.size()));
        clearAll(level, size);
        setScene(helper, level, scene);
        helper.runAfterDelay(SETTLE, () -> {
            List<BlockPos> placed = new ArrayList<>();
            int fittedFrom = blocks.size() - fitted().size();
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos pos = AT.offset((i % PER_ROW) * 2, 1, (i / PER_ROW) * 3);
                level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                BlockState state = blocks.get(i).defaultBlockState();
                level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                    level.setBlock(pos.above(), state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    placed.add(pos.above());
                }
                if (i >= fittedFrom) {
                    fit(helper, level, pos, i - fittedFrom);
                } else {
                    placed.add(pos);
                }
            }
            for (BlockPos pos : placed) {
                fill(level, pos);
            }
            TreeMap<String, JsonObject> places = new TreeMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(AT, AT.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
                BlockState state = level.getBlockState(pos);
                BlockEntity entity = level.getBlockEntity(pos);
                boolean ours = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(NookTech.MODID)
                        || entity != null && (BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals(NookTech.MODID)
                                || entity.getExistingDataOrNull(TecAttachments.UPGRADES.get()) != null);
                if (!state.isAir() && ours) {
                    places.put(rel(pos.immutable()), place(level, pos.immutable()));
                }
            }
            List<JsonObject> entities = new ArrayList<>(entities(level, size));
            entities.sort(Comparator.comparing(JsonObject::toString));
            check(helper, entities.size() == 2, "the scene holds a gondola and a hand truck: " + entities);
            StructureTemplate template = StructureTemplate.createFromWorld(level, AT, size, "?", true, List.of());
            JsonObject json = new JsonObject();
            json.addProperty("blocks", blocks.size());
            JsonObject placesJson = new JsonObject();
            places.forEach(placesJson::add);
            json.add("places", placesJson);
            JsonObject sceneJson = new JsonObject();
            sceneJson.addProperty("from", rel(scene));
            sceneJson.addProperty("to", rel(scene.offset(SCENE.getX() - 1, SCENE.getY() - 1, SCENE.getZ() - 1)));
            json.add("scene", sceneJson);
            JsonArray entitiesJson = new JsonArray();
            entities.forEach(entitiesJson::add);
            json.add("entities", entitiesJson);
            then.accept(template, json);
        });
    }

    /** Something of ours fitted in Nookworks' machine {@code which} of {@link #fitted}, as SaveTests' fitted test fits it. */
    private static void fit(GameTestHelper helper, ServerLevel level, BlockPos pos, int which) {
        BlockEntity machine = level.getBlockEntity(pos);
        check(helper, machine != null, "Nookworks' machine " + fitted().get(which) + " has its block entity");
        MachineUpgrades upgrades = machine.getData(TecAttachments.UPGRADES.get());
        switch (which) {
            case 0 -> upgrades.setPart(new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
            case 1 -> upgrades.setPower(4);
            case 2 -> {
                ItemStack electrode = new ItemStack(TecItems.IRON_ELECTRODE.get());
                electrode.setDamageValue(5);
                upgrades.setPart(electrode);
            }
            default -> upgrades.setPower(2);
        }
        machine.setChanged();
    }

    /**
     * What a world keeps of ours beyond single blocks, set up from {@code s} (the scene's corner) on a stone floor as a
     * player would leave it - see the class's notes. Each piece is checked as it is made, so a fixture is never kept
     * missing part of it.
     */
    private static void setScene(GameTestHelper helper, ServerLevel level, BlockPos s) {
        for (int x = 0; x < SCENE.getX(); x++) {
            for (int z = 0; z < SCENE.getZ(); z++) {
                level.setBlock(s.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // a ropeway line: two stations and a tower between, the cable strung, a gondola docked at the first with cargo
        BlockPos a = s.offset(1, 1, 2);
        BlockPos tower = s.offset(4, 1, 2);
        BlockPos b = s.offset(7, 1, 2);
        station(level, a);
        station(level, b);
        for (int i = 0; i < 3; i++) {
            level.setBlock(tower.above(i), TecBlocks.ROPEWAY_TOWER.get().defaultBlockState().setValue(RopewayTowerBlock.TOP, i == 2),
                    Block.UPDATE_ALL);
        }
        RopewayStationBlockEntity first = (RopewayStationBlockEntity) level.getBlockEntity(a);
        RopewayTowerBlockEntity top = (RopewayTowerBlockEntity) level.getBlockEntity(tower.above(2));
        RopewayLinks.connect(level, first, top);
        double length = RopewayLinks.connect(level, top, (RopewayStationBlockEntity) level.getBlockEntity(b));
        check(helper, length > 5.9 && length < 6.1, "the scene's ropeway is finished, six blocks long: " + length);
        first.energy().set(RopewayStationBlockEntity.CAPACITY);
        check(helper, GondolaItem.hang(level, null, new ItemStack(TecItems.GONDOLA.get()), a).isEmpty(), "a gondola hangs at the scene's station");
        List<Gondola> gondolas = level.getEntitiesOfClass(Gondola.class, AABB.encapsulatingFullBlocks(s, s.offset(SCENE.getX(), SCENE.getY(), SCENE.getZ())));
        check(helper, gondolas.size() == 1, "one gondola in the scene: " + gondolas.size());
        gondolas.getFirst().cargo().setItem(0, new ItemStack(Items.IRON_INGOT, 24));
        gondolas.getFirst().cargo().setItem(3, new ItemStack(Items.OAK_LOG, 7));
        // a hand truck carrying a barrel with three stacks in it
        BlockPos barrel = s.offset(11, 1, 3);
        level.setBlock(barrel, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Block.UPDATE_ALL);
        BarrelBlockEntity filled = (BarrelBlockEntity) level.getBlockEntity(barrel);
        filled.setItem(0, new ItemStack(Items.DIAMOND, 64));
        filled.setItem(5, new ItemStack(Items.IRON_INGOT, 32));
        filled.setItem(26, new ItemStack(Items.OAK_LOG, 16));
        HandTruck truck = HandTruck.standing(level, Vec3.atBottomCenterOf(s.offset(11, 1, 2)), Direction.SOUTH.toYRot());
        level.addFreshEntity(truck);
        check(helper, truck.load(level, barrel, null), "the scene's hand truck takes the barrel on");
        // two utility poles wired, charge in them
        BlockPos poleA = s.offset(1, 1, 6);
        BlockPos poleB = s.offset(5, 1, 6);
        level.setBlock(poleA, TecBlocks.UTILITY_POLE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(poleB, TecBlocks.UTILITY_POLE.get().defaultBlockState(), Block.UPDATE_ALL);
        UtilityPoleBlockEntity pole = (UtilityPoleBlockEntity) level.getBlockEntity(poleA);
        check(helper, pole.connect((UtilityPoleBlockEntity) level.getBlockEntity(poleB)) == UtilityPoleBlockEntity.Tie.TIED,
                "the scene's poles are wired");
        try (Transaction transaction = Transaction.openRoot()) {
            pole.energy(Direction.EAST).insert(1_500, transaction);
            transaction.commit();
        }
        // two zipline anchors, a cable between them
        BlockPos anchorA = s.offset(9, 1, 6);
        BlockPos anchorB = s.offset(14, 1, 6);
        anchor(level, anchorA);
        anchor(level, anchorB);
        check(helper, ((ZiplineAnchorBlockEntity) level.getBlockEntity(anchorA)).connect((ZiplineAnchorBlockEntity) level.getBlockEntity(anchorB))
                == ZiplineAnchorBlockEntity.Tie.TIED, "the scene's anchors take a cable");
    }

    private static void station(ServerLevel level, BlockPos foot) {
        BlockState state = TecBlocks.ROPEWAY_STATION.get().defaultBlockState().setValue(RopewayStationBlock.FACING, Direction.NORTH);
        for (int part = 0; part < RopewayStationBlock.HEIGHT; part++) {
            level.setBlock(foot.above(part), state.setValue(RopewayStationBlock.PART, part), Block.UPDATE_ALL);
        }
    }

    private static void anchor(ServerLevel level, BlockPos foot) {
        BlockState state = TecBlocks.ZIPLINE_ANCHOR.get().defaultBlockState();
        for (int part = 0; part < ZiplineAnchorBlock.HEIGHT; part++) {
            level.setBlock(foot.above(part), state.setValue(ZiplineAnchorBlock.PART, part), Block.UPDATE_ALL);
        }
    }

    /** Things put in what takes them: a few kinds of item, a fluid, energy - each by the block's own rules. */
    private static void fill(ServerLevel level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null || entity instanceof dev.nooktech.machine.UpperPartBlockEntity) {
            return; // an upper part's handlers are its foot's, filled there
        }
        List<Item> samples = samples();
        if (entity instanceof Container container) {
            int filled = 0;
            for (int slot = 0; slot < container.getContainerSize() && filled < 3; slot++) {
                for (int k = 0; k < samples.size(); k++) {
                    ItemStack stack = new ItemStack(samples.get((k + slot) % samples.size()), 3 + slot % 9);
                    stack.setCount(Math.min(stack.getCount(), stack.getMaxStackSize()));
                    if (container.getItem(slot).isEmpty() && container.canPlaceItem(slot, stack)) {
                        container.setItem(slot, stack);
                        filled++;
                        break;
                    }
                }
            }
        } else {
            ResourceHandler<ItemResource> handler = firstOf(level, pos, Capabilities.Item.BLOCK);
            if (handler != null) {
                int kinds = 0;
                for (Item item : samples) {
                    if (kinds >= 3) {
                        break;
                    }
                    ItemStack stack = new ItemStack(item, Math.min(13, item.getDefaultMaxStackSize()));
                    if (ItemUtil.insertItemReturnRemaining(handler, stack, false, null).getCount() < stack.getCount()) {
                        kinds++;
                    }
                }
            }
        }
        ResourceHandler<FluidResource> fluids = firstOf(level, pos, Capabilities.Fluid.BLOCK);
        if (fluids != null) {
            for (Fluid fluid : sampleFluids()) {
                try (Transaction tx = Transaction.openRoot()) {
                    if (fluids.insert(FluidResource.of(fluid), 750, tx) > 0) {
                        tx.commit();
                        break;
                    }
                }
            }
        }
        fillEnergy(level, pos);
        entity.setChanged();
    }

    /**
     * 5,000 FE put in at the block's own handler (no side) or else the first side's that takes any: a side may show a
     * handler that takes nothing (the Power Meter's out side, since 1.0.1 - the first side's alone left 1.0.1's meter
     * empty in its fixture, where 1.0.0's held 5,000).
     */
    private static void fillEnergy(ServerLevel level, BlockPos pos) {
        if (fillEnergy(level.getCapability(Capabilities.Energy.BLOCK, pos, null))) {
            return;
        }
        for (Direction side : Direction.values()) {
            if (fillEnergy(level.getCapability(Capabilities.Energy.BLOCK, pos, side))) {
                return;
            }
        }
    }

    private static boolean fillEnergy(@Nullable EnergyHandler energy) {
        if (energy == null) {
            return false;
        }
        try (Transaction tx = Transaction.openRoot()) {
            if (energy.insert(5_000, tx) > 0) {
                tx.commit();
                return true;
            }
        }
        return false;
    }

    /** What is offered: vanilla's common things and some of Nookworks' and ours, so most machines take one. */
    private static List<Item> samples() {
        List<Item> items = new ArrayList<>(List.of(Items.COBBLESTONE, Items.IRON_INGOT, Items.COAL, Items.WHEAT, Items.PAPER,
                Items.GOLD_INGOT, Items.REDSTONE, Items.GLASS_BOTTLE, Items.DIRT, Items.GRAVEL, Items.SAND, Items.OAK_LOG,
                Items.EMERALD, Items.BOOK, Items.BONE_MEAL, Items.POTATO, Items.EGG, Items.SUGAR, Items.COPPER_INGOT,
                Items.RAW_IRON, Items.KELP, Items.STICK, Items.PUMPKIN, Items.LAPIS_LAZULI, Items.NETHER_WART, Items.STRING,
                Items.IRON_ORE, Items.FISHING_ROD, Items.CRAFTING_TABLE));
        for (String id : List.of("nookworks:brass_ingot", "nookworks:zinc_ingot", "nookworks:sulfur_dust", "nookworks:crude_salt",
                "nookworks:thin_rope", "nooktech:steel_ingot", "nooktech:coke", "nooktech:iron_wire", "nooktech:copper_wire")) {
            BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).ifPresent(items::add);
        }
        return items;
    }

    private static List<Fluid> sampleFluids() {
        List<Fluid> fluids = new ArrayList<>(List.of(Fluids.WATER, Fluids.LAVA));
        BuiltInRegistries.FLUID.stream()
                .filter(f -> {
                    String namespace = BuiltInRegistries.FLUID.getKey(f).getNamespace();
                    return (namespace.equals(NookTech.MODID) || namespace.equals("nookworks")) && f.isSource(f.defaultFluidState());
                })
                .forEach(fluids::add);
        return fluids;
    }

    // ---- the plot ----

    private static AABB box(Vec3i size) {
        return AABB.encapsulatingFullBlocks(AT, AT.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1)).inflate(1);
    }

    private static void load(ServerLevel level, Vec3i size) {
        for (int cx = AT.getX() >> 4; cx <= (AT.getX() + size.getX()) >> 4; cx++) {
            for (int cz = AT.getZ() >> 4; cz <= (AT.getZ() + size.getZ()) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
    }

    /**
     * {@code then} once the plot is {@link #ready}, looked at each tick. The wait is in real time, up to a minute: alone,
     * the test server runs its ticks as fast as it can, far ahead of the chunk work that gets the plot ticking. Each tick
     * waited sleeps a little, so the ticks it takes stay under {@link #WAIT_TICKS}.
     */
    private static void whenReady(GameTestHelper helper, Vec3i size, long deadline, Runnable then) {
        if (ready(helper.getLevel(), size)) {
            then.run();
            return;
        }
        check(helper, System.nanoTime() < deadline, "the fixtures' plot did not load and start ticking in a minute");
        try {
            Thread.sleep(2);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        helper.runAfterDelay(1, () -> whenReady(helper, size, deadline, then));
    }

    /** Whether the plot's chunks are ticking and their entities loaded: an entity set down before is not found. */
    private static boolean ready(ServerLevel level, Vec3i size) {
        for (int cx = AT.getX() >> 4; cx <= (AT.getX() + size.getX()) >> 4; cx++) {
            for (int cz = AT.getZ() >> 4; cz <= (AT.getZ() + size.getZ()) >> 4; cz++) {
                if (!level.areEntitiesLoaded(ChunkPos.pack(cx, cz)) || !level.isPositionEntityTicking(new BlockPos(cx << 4, AT.getY(), cz << 4))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The plot's chunks kept loaded and ticking, or let go. */
    private static void force(ServerLevel level, Vec3i size, boolean on) {
        for (int cx = AT.getX() >> 4; cx <= (AT.getX() + size.getX()) >> 4; cx++) {
            for (int cz = AT.getZ() >> 4; cz <= (AT.getZ() + size.getZ()) >> 4; cz++) {
                level.setChunkForced(cx, cz, on);
            }
        }
    }

    /** Everything in the plot gone: entities (but players), then blocks, then anything they dropped. */
    private static void clearAll(ServerLevel level, Vec3i size) {
        AABB box = box(size);
        level.getEntitiesOfClass(Entity.class, box, e -> !(e instanceof Player)).forEach(Entity::discard);
        for (BlockPos pos : BlockPos.betweenClosed(AT, AT.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
            clear(level, pos);
        }
        level.getEntitiesOfClass(Entity.class, box, e -> !(e instanceof Player)).forEach(Entity::discard);
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).isAir()) {
            level.removeBlockEntity(pos); // nothing spilt
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
    }
}

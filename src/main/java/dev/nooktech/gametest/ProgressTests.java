package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;
import static dev.nooktech.gametest.TecGameTests.testAlone;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nooktech.NookTech;
import dev.nooktech.TecNetwork;
import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.advancement.PartCondition;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.compat.recipes.TecInfoPages;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecTabs;
import dev.nooktech.upgrade.UpgradeContainer;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nooktech.upgrade.UpgradeSlot;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.feature.Features;
import dev.nookworks.feature.PartGraph;
import dev.nookworks.feature.WorldFeatures;
import dev.nookworks.poster.PrintingPressBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModCreativeTabs;
import dev.nookworks.registry.ModItems;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementTree;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.BlockPos;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * A built structure drawn as one machine, the Printing Press's gear slot, the advancement tab - its themed branches, its
 * triggers and what is earned by doing - the parts' switches in the data, the creative tab, and every new text in every
 * language.
 */
final class ProgressTests {
    private static final String[] LANGUAGES = {"en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br"};
    private static final Map<String, String> COPIES = Map.of("zh_hk", "zh_tw", "es_mx", "es_es", "es_ar", "es_es", "es_cl", "es_es",
            "es_ec", "es_es", "es_uy", "es_es", "es_ve", "es_es", "pt_pt", "pt_br");

    static void register() {
        test("the_printing_press_screen_gets_a_gear_slot", ProgressTests::pressSlot);
        test("fitting_building_and_powering_earn_their_advancements", ProgressTests::advancements);
        test("every_part_recipe_and_unlock_carries_its_condition", ProgressTests::conditions);
        test("a_nookworks_part_left_out_takes_what_needs_it", ProgressTests::nookworksParts);
        test("a_bulkhead_node_goes_with_nookworks_wrench_and_the_precision_tunnel_with_its_redstone", ProgressTests::wrenchAndRedstone);
        test("a_client_shows_the_parts_its_server_has", ProgressTests::partsFollowTheServer);
        test("every_page_and_advancement_is_written_in_every_language", ProgressTests::texts);
        test("the_advancement_tab_is_twenty_one_points_under_its_root", ProgressTests::tab);
        test("a_pattern_set_and_a_potion_taken_out_earn_their_advancements", ProgressTests::doing);
        test("the_creative_tab_follows_nookworks_and_holds_everything", ProgressTests::creativeTab);
        test("every_advancement_stands_with_its_own_part_alone", ProgressTests::ownParts);
        test("every_advancement_awarded_by_doing_is_loaded", ProgressTests::doneLoaded);
        test("the_tabs_frames_rewards_and_hidden_one_are_the_series", ProgressTests::newOnes);
        test("the_quest_books_advancements_have_no_display", ProgressTests::questOnes);
        test("the_quest_books_advancements_go_with_what_they_are_earned_at", ProgressTests::questJudges);
        test("magnetic_tape_is_bound_with_slime_without_pitch", ProgressTests::tapeBinder);
        testAlone("every_part_switched_off_shows_only_what_can_still_be_made", 20, ProgressTests::partsSwept);
    }

    /**
     * Magnetic Tape's stand-ins (tools/gen_data.py): with the coal tar part switched off there is no Pitch, and a slime ball
     * binds the Iron Dust instead, on Fine Paper and on vanilla paper alike; the Pitch recipes stand only while the part is
     * on, the slime ones only while it is off - so here, with every part on, only the Pitch ones are loaded.
     */
    static void tapeBinder(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Map<Identifier, JsonObject> recipes = files(server, "recipe");
        var manager = server.getRecipeManager();
        for (String paper : List.of("magnetic_tape", "magnetic_tape_from_paper")) {
            JsonObject pitch = recipes.get(NookTech.id(paper));
            JsonObject slime = recipes.get(NookTech.id(paper + "_with_slime"));
            check(helper, pitch != null && slime != null, paper + ": both recipes written");
            check(helper, slime.getAsJsonObject("key").get("P").getAsString().equals("minecraft:slime_ball")
                    && slime.getAsJsonObject("result").get("id").getAsString().equals("nooktech:magnetic_tape"), paper + ": a slime ball binds the tape");
            boolean fine = paper.equals("magnetic_tape"); // the paper one stands where Fine Paper cannot be had
            check(helper, holdsWithCoalTar(pitch, true, fine) && !holdsWithCoalTar(pitch, false, fine), paper + ": Pitch only with the coal tar part on");
            check(helper, holdsWithCoalTar(slime, false, fine) && !holdsWithCoalTar(slime, true, fine), paper + ": slime only with it off");
            check(helper, manager.byKey(ResourceKey.create(Registries.RECIPE, NookTech.id(paper + "_with_slime"))).isEmpty(),
                    paper + ": no slime recipe loaded while Pitch can be had");
        }
        check(helper, manager.byKey(ResourceKey.create(Registries.RECIPE, NookTech.id("magnetic_tape"))).isPresent(), "the Pitch recipe is loaded");
        helper.succeed();
    }

    /**
     * Whether {@code file}'s conditions hold with the coal tar part on or off and Nookworks' Fine Paper to be had or not,
     * every other part and thing to be had.
     */
    private static boolean holdsWithCoalTar(JsonObject file, boolean on, boolean fine) {
        return !file.has("neoforge:conditions")
                || file.getAsJsonArray("neoforge:conditions").asList().stream().allMatch(term -> coalTarTerm(term.getAsJsonObject(), on, fine));
    }

    private static boolean coalTarTerm(JsonObject term, boolean on, boolean fine) {
        return switch (term.get("type").getAsString()) {
            case "nooktech:part" -> on || !term.get("part").getAsString().equals("coal_tar");
            case "nookworks:available" -> fine || term.getAsJsonArray("items").asList().stream()
                    .noneMatch(item -> item.getAsString().equals("nookworks:fine_paper"));
            case "neoforge:not" -> !coalTarTerm(term.getAsJsonObject("value"), on, fine);
            case "neoforge:and" -> term.getAsJsonArray("values").asList().stream().allMatch(value -> coalTarTerm(value.getAsJsonObject(), on, fine));
            case "neoforge:or" -> term.getAsJsonArray("values").asList().stream().anyMatch(value -> coalTarTerm(value.getAsJsonObject(), on, fine));
            default -> true;
        };
    }

    static void pressSlot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, ModBlocks.PRINTING_PRESS.get());
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        AbstractContainerMenu menu = helper.getBlockEntity(pos, PrintingPressBlockEntity.class).createMenu(0, player.getInventory(), player);
        check(helper, menu instanceof UpgradeMenu, "the press's menu should be one of the add-on's upgrade menus");
        int index = ((UpgradeMenu) menu).nooktech$upgradeSlot();
        check(helper, index >= 0 && menu.slots.get(index) instanceof UpgradeSlot, "it should have a gear slot");
        check(helper, menu.slots.get(index).mayPlace(new ItemStack(ModItems.GOLD_SORTER_GEAR.get())), "a speed gear should fit it");
        check(helper, !menu.slots.get(index).mayPlace(new ItemStack(ModItems.BRASS_INGOT.get())), "nothing else should");
        check(helper, Upgrades.kindOf(helper.getBlockEntity(pos, PrintingPressBlockEntity.class)) == Upgrades.Kind.GEAR,
                "the press should work faster with it");
        helper.succeed();
    }

    static void advancements(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        check(helper, !done(helper, player, "upgrades"), "nothing fitted yet");
        new UpgradeSlot(new dev.nookworks.menu.tab.MenuTabs(176), new SimpleContainer(1), Upgrades.Kind.GEAR, 0, 0, player).setByPlayer(new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        check(helper, done(helper, player, "upgrades"), "fitting a gear should earn Tuned Up");
        // Full Throttle: a Velarium Speed Gear in a generator - not in a Crusher, nor in a fitting whose machine is not known
        ItemStack velarium = new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get());
        new UpgradeSlot(new dev.nookworks.menu.tab.MenuTabs(176), new SimpleContainer(1), Upgrades.Kind.GEAR, 0, 0, player).setByPlayer(velarium.copy());
        check(helper, !done(helper, player, "full_throttle"), "Full Throttle only in a generator");
        helper.setBlock(new BlockPos(1, 2, 1), ModBlocks.CRUSHER.get());
        new UpgradeSlot(new dev.nookworks.menu.tab.MenuTabs(176), new UpgradeContainer(helper.getBlockEntity(new BlockPos(1, 2, 1), BlockEntity.class)), Upgrades.Kind.GEAR, 0, 0, player)
                .setByPlayer(velarium.copy());
        check(helper, !done(helper, player, "full_throttle"), "a Crusher is no generator");
        helper.setBlock(new BlockPos(3, 2, 1), ModBlocks.GENERATOR.get());
        new UpgradeSlot(new dev.nookworks.menu.tab.MenuTabs(176), new UpgradeContainer(helper.getBlockEntity(new BlockPos(3, 2, 1), BlockEntity.class)), Upgrades.Kind.GEAR, 0, 0, player)
                .setByPlayer(velarium.copy());
        check(helper, done(helper, player, "full_throttle"), "a velarium gear in a Generator earns Full Throttle");
        // the power setting raised is Tuned Up too, for one who has fitted nothing
        ServerPlayer other = TecGameTests.serverPlayer(helper);
        TecTriggers.powerSet(other, 0);
        check(helper, !done(helper, other, "upgrades"), "the stand's pace is no power raised");
        TecTriggers.powerSet(other, 1);
        check(helper, done(helper, other, "upgrades"), "a heat machine's power raised earns Tuned Up");
        // the red-hot ingot grabbed bare-handed: Nookworks' burn, its damage type in Nookworks' tag - not any burn (the
        // trigger a player's hurt fires, fired here: a test's player, its client never loaded, takes no damage)
        var sources = helper.getLevel().damageSources();
        net.minecraft.advancements.triggers.CriteriaTriggers.ENTITY_HURT_PLAYER.trigger(player, sources.onFire(), 1.0F, 1.0F, false);
        check(helper, !done(helper, player, "too_hot"), "a fire's burn is no red-hot ingot");
        net.minecraft.advancements.triggers.CriteriaTriggers.ENTITY_HURT_PLAYER.trigger(player, sources.source(dev.nookworks.quench.Quenching.BURN), 2.0F, 2.0F, false);
        check(helper, done(helper, player, "too_hot"), "a red-hot ingot's burn earns Too Hot to Handle");
        helper.succeed();
    }

    /**
     * A player of the server hovering over {@code pos} (relative), as near as TecTriggers counts one there for what a machine
     * does: what it earns by a machine's doing is checked on them. Flying, three blocks up, it stands on nothing and picks
     * up nothing the test moves about.
     */
    static ServerPlayer near(GameTestHelper helper, BlockPos pos) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.getAbilities().flying = true;
        player.snapTo(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(pos.above(3))));
        return player;
    }

    private static boolean done(GameTestHelper helper, ServerPlayer player, String name) {
        AdvancementHolder advancement = helper.getLevel().getServer().getAdvancements().get(NookTech.id(name));
        check(helper, advancement != null, "no advancement " + name);
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    /** Things made in a Nookworks machine by its data map rather than by a recipe of ours: the map's file. */
    private static final Map<String, String> MADE_BY_MAPS = Map.of("graphite", "/data/nookworks/data_maps/item/retorting.json",
            "fine_glass", "/data/nookworks/data_maps/item/retorting.json",
            "diamond_wire", "/data/nookworks/data_maps/item/electrolysis.json");
    /**
     * Things made by a machine of the add-on's own part, by its map (the Wire Drawer's wires): made by nothing while the
     * part is off, since the machine is not had then and its map draws nothing of a part switched off (WireDrawing.of).
     */
    private static final Map<String, String> MADE_BY_OWN_MAPS = Map.of("copper_wire", "/data/nooktech/data_maps/item/wire_drawing.json",
            "iron_wire", "/data/nooktech/data_maps/item/wire_drawing.json", "steel_wire", "/data/nooktech/data_maps/item/wire_drawing.json");

    /**
     * Things made only in a machine of their own part (the steelworks' furnaces, the Tar Still) or in Nookworks' by an entry
     * of that part (the Crusher's limestone, iron dust and the rest, the Compressor's lump, pellets and briquettes), or
     * quenched in a cauldron (Hardened Steel), or drawn off a tank as a liquid: no
     * recipe to carry the condition - the machine making them is not had while the part is off.
     */
    private static final java.util.Set<String> MADE_BY_MACHINES = java.util.Set.of("coke", "pig_iron", "slag", "steel_ingot", "iron_dust",
            "limestone_powder", "limestone_lump", "quicklime", "sinter", "pitch", "coal_tar_bucket", "coal_tar_bottle", "creosote_oil_bucket",
            "creosote_oil_bottle", "benzene_bucket", "benzene_bottle", "slag_powder", "coke_breeze", "coal_dust", "iron_pellets", "briquette",
            "hardened_steel",
            // built up in the Centrifuge
            "velarium_dust",
            // pressed in Nookworks' Compressor under a netherite or velarium gear (machine.Renewables)
            "forged_rotor",
            // packed by the Packing Wrap, of their own part; baled by a Ropeway Station only while that part is on (Bales.on)
            "packed_storage_barrel", "bale");

    static void conditions(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (String part : TecParts.names()) {
            check(helper, new PartCondition(part).test(null), "every part is on by default: " + part);
            for (Item item : TecParts.items(part)) {
                String name = BuiltInRegistries.ITEM.getKey(item).getPath();
                if (MADE_BY_MACHINES.contains(name)) {
                    continue;
                }
                String own = MADE_BY_OWN_MAPS.get(name);
                if (own != null) {
                    JsonObject file = read(own);
                    boolean entry = file != null && file.getAsJsonObject("values").entrySet().stream()
                            .anyMatch(e -> e.getValue().getAsJsonObject().get("result").getAsString().equals(NookTech.MODID + ":" + name));
                    if (!entry) {
                        wrong.add(own + " (" + name + ", " + part + ")");
                    }
                    continue;
                }
                String map = MADE_BY_MAPS.get(name);
                if (map != null) {
                    // its entry in the map behind the part's condition, as a recipe would be
                    JsonObject file = read(map);
                    boolean entry = file != null && file.getAsJsonObject("values").entrySet().stream().anyMatch(e -> {
                        JsonObject value = e.getValue().getAsJsonObject();
                        return value.get(value.has("byproduct") ? "byproduct" : "result").getAsString().equals(NookTech.MODID + ":" + name)
                                && value.get("neoforge:conditions").toString().contains("\"" + part + "\"");
                    });
                    if (!entry) {
                        wrong.add(map + " (" + name + ", " + part + ")");
                    }
                    continue;
                }
                for (String path : new String[] {"/data/nooktech/recipe/" + name + ".json", unlockOf(name)}) {
                    JsonObject file = read(path);
                    if (file == null || !file.has("neoforge:conditions") || !file.get("neoforge:conditions").toString().contains("\"" + part + "\"")) {
                        wrong.add(path + " (" + part + ")");
                    }
                }
            }
        }
        check(helper, wrong.isEmpty(), "without their part's condition: " + wrong);
        check(helper, new PartCondition("no_such_part").test(null), "a name no part has is on");
        helper.succeed();
    }

    /**
     * Each part of the add-on switched off in turn (as a server tells its players): a thing of ours that recipes make is
     * shown in the creative tab and JEI (TecParts.enabled) exactly while a recipe for it still loads whose every
     * ingredient of ours is shown too - the Centrifuge goes with the steelworks and with the machine upgrades (no gear in
     * the Compressor, no Forged Rotor), the Mob Data Bank with the Monitor, the Ropeway with the steelworks; the Quarry
     * stays with no steelworks, on its iron stand-in, and the Armature with no Wire Drawer, wound of copper ingots. A thing
     * also made in a machine (MADE_BY_MACHINES) may stay shown with no recipe left.
     */
    static void partsSwept(GameTestHelper helper) {
        Map<Identifier, JsonObject> recipes = files(helper.getLevel().getServer(), "recipe");
        List<String> wrong = new ArrayList<>();
        for (String part : TecParts.names()) {
            TecStartupConfig.followServer(Map.of(part, false));
            try {
                check(helper, !TecParts.enabled(part), part + " is off");
                Map<Item, Boolean> made = new HashMap<>();
                for (JsonObject recipe : recipes.values()) {
                    Item result = item(recipe.getAsJsonObject("result").get("id").getAsString());
                    if (BuiltInRegistries.ITEM.getKey(result).getNamespace().equals(NookTech.MODID)) {
                        made.merge(result, holdsNow(recipe) && ingredientsShown(recipe), Boolean::logicalOr);
                    }
                }
                made.forEach((item, loaded) -> {
                    boolean shown = TecParts.enabled(item);
                    if (shown != loaded && (loaded || !MADE_BY_MACHINES.contains(BuiltInRegistries.ITEM.getKey(item).getPath()))) {
                        wrong.add(item + " is " + (shown ? "shown" : "hidden") + " with " + part + " off, a recipe " + (loaded ? "left" : "none"));
                    }
                });
            } finally {
                TecStartupConfig.followServer(null);
            }
        }
        check(helper, wrong.isEmpty(), "shown and made disagree: " + wrong);
        // the cases the review found, by name
        TecStartupConfig.followServer(Map.of(TecParts.STEELWORKS, false));
        try {
            for (Item gone : List.of(TecItems.CENTRIFUGE.get(), TecItems.MOB_DATA_BANK.get(), TecItems.ROPEWAY_STATION.get(), TecItems.GONDOLA.get())) {
                check(helper, !TecParts.enabled(gone), gone + " should be hidden with the steelworks off");
            }
            check(helper, TecParts.enabled(TecItems.QUARRY.get()) && holdsNow(recipes.get(NookTech.id("quarry_without_steel"))),
                    "the Quarry stays with the steelworks off, on its iron stand-in");
        } finally {
            TecStartupConfig.followServer(null);
        }
        TecStartupConfig.followServer(Map.of(TecParts.MACHINE_UPGRADES, false));
        try {
            check(helper, !TecParts.enabled(TecItems.CENTRIFUGE.get()) && !TecParts.enabled(TecItems.FORGED_ROTOR.get()),
                    "no machine upgrades, no gear in the Compressor, no Forged Rotor and no Centrifuge");
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, TecParts.nookworksNeeds(TecItems.CENTRIFUGE.get()).contains(TecParts.NOOKWORKS_SORTING), "the Centrifuge needs the rotor's sorting part");
        check(helper, TecParts.nookworksNeeds(TecItems.QUARRY.get()).isEmpty(), "the Quarry needs no Motor: the Armature holds none");
        check(helper, !holdsNow(recipes.get(NookTech.id("quarry_without_steel"))), "and its stand-in is not loaded while the steelworks are on");
        helper.succeed();
    }

    /** Whether {@code file}'s conditions hold now, as NeoForge reads them: the add-on's parts as set, Nookworks' as the world has them. */
    static boolean holdsNow(JsonObject file) {
        return !file.has("neoforge:conditions")
                || file.getAsJsonArray("neoforge:conditions").asList().stream().allMatch(term -> termHolds(term.getAsJsonObject()));
    }

    private static boolean termHolds(JsonObject term) {
        return switch (term.get("type").getAsString()) {
            case "nooktech:part" -> TecParts.enabled(term.get("part").getAsString());
            case "nookworks:feature" -> Features.enabled(term.get("feature").getAsString());
            case "nookworks:available" -> {
                List<String> items = term.getAsJsonArray("items").asList().stream().map(JsonElement::getAsString).toList();
                yield term.has("any") && term.get("any").getAsBoolean() ? items.stream().anyMatch(Features::available)
                        : items.stream().allMatch(Features::available);
            }
            case "neoforge:not" -> !termHolds(term.getAsJsonObject("value"));
            case "neoforge:and" -> term.getAsJsonArray("values").asList().stream().allMatch(value -> termHolds(value.getAsJsonObject()));
            case "neoforge:or" -> term.getAsJsonArray("values").asList().stream().anyMatch(value -> termHolds(value.getAsJsonObject()));
            default -> true;
        };
    }

    /** Whether every ingredient of {@code recipe} can be had: each a thing not of ours, or one of ours shown (any of a list or a tag). */
    private static boolean ingredientsShown(JsonObject recipe) {
        List<JsonElement> slots = new ArrayList<>();
        if (recipe.has("key")) {
            recipe.getAsJsonObject("key").entrySet().forEach(entry -> slots.add(entry.getValue()));
        } else if (recipe.has("ingredients")) {
            recipe.getAsJsonArray("ingredients").forEach(slots::add);
        } else if (recipe.has("ingredient")) {
            slots.add(recipe.get("ingredient"));
        }
        return slots.stream().allMatch(ProgressTests::slotShown);
    }

    private static boolean slotShown(JsonElement slot) {
        if (slot.isJsonArray()) {
            return slot.getAsJsonArray().asList().stream().anyMatch(ProgressTests::slotShown);
        }
        String id = slot.getAsString();
        List<Item> members = new ArrayList<>();
        if (id.startsWith("#")) {
            BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.create(Identifier.parse(id.substring(1)))).forEach(holder -> members.add(holder.value()));
        } else {
            members.add(item(id));
        }
        return members.stream().anyMatch(member -> !BuiltInRegistries.ITEM.getKey(member).getNamespace().equals(NookTech.MODID) || TecParts.enabled(member));
    }

    /**
     * The file of recipe {@code name}'s unlock: under advancement/recipes, in the folder of its recipe-book tab, as
     * vanilla's and Nookworks' are (equipment's in tools).
     */
    static String unlockOf(String name) {
        JsonObject recipe = read("/data/nooktech/recipe/" + name + ".json");
        String book = recipe == null || !recipe.has("category") ? "misc" : recipe.get("category").getAsString();
        String folder = switch (book) {
            case "equipment" -> "tools";
            case "building" -> "building_blocks";
            default -> book;
        };
        return "/data/nooktech/advancement/recipes/" + folder + "/" + name + ".json";
    }

    /**
     * Two things of ours that need a part of Nookworks' no recipe of theirs names (the CLI team's review of 2026-12-19): a
     * Bulkhead Node, which nothing breaks, is taken up only by the Nookworks Wrench's Recover mode - with Nookworks'
     * wrench part off one set down stayed for good - so it goes with that part; and a Precision Sorting Tunnel goes with
     * Nookworks' redstone part, whose Hub Stones one way to it takes and without which its part graph finds the other's
     * Precision Sorter out of reach. Each needs the part, and its recipes carry it.
     */
    static void wrenchAndRedstone(GameTestHelper helper) {
        check(helper, TecParts.nookworksNeeds(TecItems.BULKHEAD_NODE.get()).contains(TecParts.NOOKWORKS_WRENCH),
                "the Bulkhead Node needs Nookworks' wrench: " + TecParts.nookworksNeeds(TecItems.BULKHEAD_NODE.get()));
        check(helper, TecParts.nookworksNeeds(TecItems.PRECISION_SORTING_TUNNEL.get()).contains(TecParts.NOOKWORKS_REDSTONE),
                "the Precision Sorting Tunnel needs Nookworks' redstone: " + TecParts.nookworksNeeds(TecItems.PRECISION_SORTING_TUNNEL.get()));
        for (String name : new String[] {"bulkhead_node", "precision_sorting_tunnel", "precision_sorting_tunnel_from_sorter"}) {
            JsonObject recipe = read("/data/nooktech/recipe/" + name + ".json");
            check(helper, recipe != null, "the recipe " + name + " is there");
            Set<String> carried = featuresOf(recipe);
            check(helper, carried.contains(name.startsWith("bulkhead") ? TecParts.NOOKWORKS_WRENCH : TecParts.NOOKWORKS_REDSTONE),
                    "the recipe " + name + " carries the part: " + carried);
        }
        helper.succeed();
    }

    /**
     * A part of Nookworks a pack or a world leaves out takes with it what the add-on makes of it or what works only by
     * it, as it takes Nookworks' own: every recipe of ours carries a nookworks:feature condition for each Nookworks part
     * what it makes needs (TecParts.nookworksNeeds), and a nookworks:available condition naming exactly the things of
     * Nookworks' it cannot be made without - those it takes (a common tag only Nookworks fills, its brass, among them)
     * and those under the add-on's things it takes (TecParts.madeOf: the Machine Chassis under the Reinforced Machine
     * Chassis) - which since 1.3 go with any part their every way needs (its part graph) - and a part's condition
     * besides only where something it takes goes with that part; its unlock carries the same. An advancement carries the
     * parts whatever earns it needs, one asking only for things of Nookworks' an available condition with "any" naming
     * them, and its parent's conditions besides (a child whose parent is not loaded is dropped with an error); graphite's
     * Sealed Retort entry as graphite needs. Then, against 1.3's own reckoning, one part of Nookworks' left out at a
     * time: a thing of ours the creative tab and JEI hide (TecParts.enabled) has no recipe left, and one made by recipes
     * alone is hidden once none is left - the machines on the Reinforced Machine Chassis go with the Machine Chassis,
     * wire is drawn by hand then, graphite goes with the Retort, the Battery's recipe with each part caustic soda needs.
     * And every recipe loads: the conditions are read. Nookworks' part graph is walked once a part left out (hadWithout).
     */
    static void nookworksParts(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<String> wrong = new ArrayList<>();
        Map<String, Predicate<String>> walked = new HashMap<>();
        Function<String, Predicate<String>> without = part -> walked.computeIfAbsent(part, ProgressTests::hadWithout);
        Map<Identifier, JsonObject> recipes = files(server, "recipe");
        check(helper, recipes.size() > 25, "the add-on's recipes should be found: " + recipes.size());
        for (Map.Entry<Identifier, JsonObject> file : recipes.entrySet()) {
            String name = file.getKey().getPath();
            JsonObject recipe = file.getValue();
            Item result = item(recipe.getAsJsonObject("result").get("id").getAsString());
            Set<String> needed = new TreeSet<>(TecParts.nookworksNeeds(result));
            Set<String> taken = new TreeSet<>();
            // a crafting recipe's key or ingredients; a furnace's one ingredient (a Steel Ingot heated red-hot)
            JsonElement ingredients = recipe.has("key") ? recipe.get("key") : recipe.has("ingredients") ? recipe.get("ingredients") : recipe.get("ingredient");
            for (String id : named(ingredients)) {
                needed.addAll(TecParts.nookworksNeeds(item(id)));
                if (id.startsWith("nookworks:")) {
                    taken.add(id);
                }
            }
            // one making a thing of vanilla's (rails of steel) only uses up what a world holds, and stays, as Nookworks' own do;
            // a thing of Nookworks' made the add-on's by its mark - the Reinforced Mob Bottle - goes as the add-on's own
            Set<String> under = new TreeSet<>();
            if (BuiltInRegistries.ITEM.getKey(result).getNamespace().equals(NookTech.MODID) || marked(recipe.getAsJsonObject("result"))) {
                ingredientIds(ingredients).forEach(id -> under.addAll(madeOf(id)));
            }
            Set<String> carried = featuresOf(recipe);
            Set<String> offered = availableOf(recipe, false);
            if (!offered.equals(under)) {
                wrong.add("recipe " + name + " gates on " + offered + ", is made of " + under);
            }
            if (!carried.containsAll(needed)) {
                wrong.add("recipe " + name + " carries " + carried + ", needs " + needed);
            }
            for (String part : carried) {
                if (!needed.contains(part) && taken.stream().allMatch(without.apply(part))) {
                    wrong.add("recipe " + name + " carries " + part + ", which nothing it takes goes with");
                }
            }
            JsonObject unlock = read(unlockOf(name));
            if (unlock == null || !String.valueOf(unlock.get("neoforge:conditions")).equals(String.valueOf(recipe.get("neoforge:conditions")))) {
                wrong.add("the unlock of " + name + " is not behind the recipe's conditions");
            }
            boolean switchedOn = !String.valueOf(recipe.get("neoforge:conditions")).contains("neoforge:not");
            if (switchedOn && server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, NookTech.id(name))).isEmpty()) {
                wrong.add("recipe " + name + " did not load");
            }
        }
        Map<Identifier, JsonObject> advancements = files(server, "advancement");
        for (Map.Entry<Identifier, JsonObject> file : advancements.entrySet()) {
            if (file.getKey().getPath().startsWith("recipes/")) {
                continue;
            }
            JsonObject advancement = file.getValue();
            // each group of its requirements is earned by any one of its criteria, so needs what all of them need (a
            // criterion that names no item - a thing done, a block placed, a structure built - needs nothing); the whole
            // needs what each group does
            Set<String> needed = new TreeSet<>();
            JsonObject criteria = advancement.getAsJsonObject("criteria");
            for (JsonElement group : advancement.getAsJsonArray("requirements")) {
                Set<String> any = null;
                for (JsonElement name : group.getAsJsonArray()) {
                    Set<String> each = criterionNeeds(criteria.getAsJsonObject(name.getAsString()));
                    if (any == null) {
                        any = each;
                    } else {
                        any.retainAll(each);
                    }
                }
                if (any != null) {
                    needed.addAll(any);
                }
            }
            if (!featuresOf(advancement).containsAll(needed)) {
                wrong.add("advancement " + file.getKey().getPath() + " carries " + featuresOf(advancement) + ", needs " + needed);
            }
            // earned only by things of Nookworks': kept while any of them can be had
            List<String> asked = asked(criteria);
            if (asked != null && asked.stream().allMatch(id -> id.startsWith("nookworks:"))
                    && !availableTerms(advancement, true).contains(new TreeSet<>(asked))) {
                wrong.add("advancement " + file.getKey().getPath() + " is not kept by any of " + asked);
            }
            if (advancement.has("parent") && advancement.get("parent").getAsString().startsWith(NookTech.MODID + ":")) {
                JsonObject parent = advancements.get(Identifier.parse(advancement.get("parent").getAsString()));
                if (parent != null && parent.has("neoforge:conditions")) {
                    JsonArray mine = advancement.has("neoforge:conditions") ? advancement.getAsJsonArray("neoforge:conditions") : new JsonArray();
                    for (JsonElement term : parent.getAsJsonArray("neoforge:conditions")) {
                        if (!mine.contains(term)) {
                            wrong.add("advancement " + file.getKey().getPath() + " lacks its parent's " + term);
                        }
                    }
                }
            }
        }
        JsonObject retorting = read("/data/nookworks/data_maps/item/retorting.json").getAsJsonObject("values").getAsJsonObject("minecraft:coal_block");
        Set<String> graphite = featuresOf(retorting);
        if (!graphite.equals(new TreeSet<>(TecParts.nookworksNeeds(TecItems.GRAPHITE.get())))) {
            wrong.add("graphite's Sealed Retort entry carries " + graphite);
        }
        check(helper, wrong.isEmpty(), "Nookworks' parts not followed: " + wrong);

        // against Nookworks 1.3's part graph: caustic soda is the Electrolytic Cell's, which stands on the Machine
        // Chassis, its brine on the Sifter and the Retort - the Battery's recipe goes with each; the kitchen it keeps
        JsonObject battery = recipes.get(NookTech.id("battery"));
        for (String part : List.of("electrolytic_cell", "machine_chassis", "retort", "sifter")) {
            check(helper, !loadedWithout(battery, part, without.apply(part)), "the Battery's recipe should go with " + part);
        }
        check(helper, loadedWithout(battery, "kitchen", without.apply("kitchen")), "the Battery's recipe stays with no kitchen");
        check(helper, !loadedWithout(advancements.get(NookTech.id("full_throttle")), "retort", without.apply("retort")),
                "Full Throttle, of the Velarium Speed Gear, should go with the Retort");
        // the Machine Chassis left out takes the Reinforced Machine Chassis (steel is made on the plain one, as its stand-in
        // is), every machine built on either, and their advancements; wire is then drawn by hand, as with no Wire Drawer
        Predicate<String> noChassis = without.apply("machine_chassis");
        Predicate<String> chassisOff = part -> !part.equals("machine_chassis");
        for (String name : List.of("reinforced_machine_chassis", "electric_sifter", "quarry", "wire_drawer", "h_beam")) {
            check(helper, !loadedWithout(recipes.get(NookTech.id(name)), "machine_chassis", noChassis), "the " + name + " recipe should go with the Machine Chassis");
        }
        check(helper, !loadedWithout(advancements.get(NookTech.id("quarry")), "machine_chassis", noChassis),
                "the Quarry's advancement should go with the Machine Chassis");
        for (Item gone : List.of(TecItems.REINFORCED_MACHINE_CHASSIS.get(), TecItems.AUTO_CRAFTER.get(), TecItems.WIRE_DRAWER.get(),
                TecItems.COPPER_WIRE.get(), TecItems.STEEL_INGOT.get())) {
            check(helper, !TecParts.enabled(gone, chassisOff, noChassis), gone + " should be hidden with the Machine Chassis left out");
        }
        check(helper, loadedWithout(recipes.get(NookTech.id("wire_coil_from_ingots")), "machine_chassis", noChassis)
                && TecParts.enabled(TecItems.WIRE_COIL.get(), chassisOff, noChassis), "with no Wire Drawer to build, wire coils by hand");
        check(helper, !loadedWithout(recipes.get(NookTech.id("wire_coil_from_ingots")), "kitchen", without.apply("kitchen")),
                "and not while one can be built");
        // the Wire Drawer switched off: the Audio Cable sheathed from copper ingots by hand, so the Monitor's sound page
        // stays (cli-team review 2026-12-05); the cable from wire goes with the machine, and the by-hand one with the Monitor
        JsonArray cableByHand = recipes.get(NookTech.id("audio_cable_from_ingots")).getAsJsonArray("neoforge:conditions");
        check(helper, allHold(cableByHand, "wire_drawer") && !allHold(cableByHand, "kitchen") && !allHold(cableByHand, "monitor")
                && !allHold(recipes.get(NookTech.id("audio_cable")).getAsJsonArray("neoforge:conditions"), "wire_drawer"),
                "the Audio Cable by hand only with the Wire Drawer off, and from wire only with it on");
        check(helper, loadedWithout(recipes.get(NookTech.id("audio_cable_from_ingots")), "machine_chassis", noChassis),
                "and by hand with no Wire Drawer to build");
        check(helper, TecParts.partsUnder(TecItems.AUDIO_CABLE.get()).isEmpty(), "so no part of ours but its own hides it");
        check(helper, !TecParts.enabled(TecItems.GRAPHITE.get(), part -> !part.equals("retort"), without.apply("retort")), "no Sealed Retort, no graphite");
        // Nookworks' distiller part left out: no tower for the Tar Still, so no still and no pitch; the Magnetic Tape is
        // made with slime instead, and the Data Bank built of it stays (U1-1)
        Predicate<String> noDistiller = without.apply("distiller");
        Predicate<String> distillerOff = part -> !part.equals("distiller");
        check(helper, !TecParts.enabled(TecItems.TAR_STILL.get(), distillerOff, noDistiller) && !TecParts.enabled(TecItems.PITCH.get(), distillerOff, noDistiller),
                "no distiller part, no Tar Still and no pitch");
        check(helper, !loadedWithout(recipes.get(NookTech.id("tar_still")), "distiller", noDistiller)
                && loadedWithout(recipes.get(NookTech.id("magnetic_tape_with_slime")), "distiller", noDistiller)
                && !loadedWithout(recipes.get(NookTech.id("magnetic_tape")), "distiller", noDistiller),
                "the still's recipe gone, the tape made with slime instead");
        check(helper, TecParts.enabled(TecItems.MAGNETIC_TAPE.get(), distillerOff, noDistiller), "and the Magnetic Tape still had");
        // Nookworks' spawner control left out: the Data Bank is still made, serving an Enchanter alone (D10-8)
        check(helper, TecParts.enabled(TecItems.MOB_DATA_BANK.get(), part -> !part.equals("spawner_control"), without.apply("spawner_control"))
                && loadedWithout(recipes.get(NookTech.id("mob_data_bank")), "spawner_control", without.apply("spawner_control")),
                "with spawner control off, the Data Bank is still made");

        // every part of Nookworks' left out in turn: a thing of ours hidden has no recipe left, and one made by recipes
        // alone (not also in a machine) is hidden once none is left
        for (String part : Features.PARTS.keySet()) {
            Predicate<String> had = without.apply(part);
            Map<Item, Boolean> made = new HashMap<>();
            for (JsonObject recipe : recipes.values()) {
                Item result = item(recipe.getAsJsonObject("result").get("id").getAsString());
                if (BuiltInRegistries.ITEM.getKey(result).getNamespace().equals(NookTech.MODID)) {
                    made.merge(result, loadedWithout(recipe, part, had), Boolean::logicalOr);
                }
            }
            made.forEach((item, loaded) -> {
                boolean shown = TecParts.enabled(item, on -> !on.equals(part), had);
                if (shown != loaded && (loaded || !MADE_BY_MACHINES.contains(BuiltInRegistries.ITEM.getKey(item).getPath()))) {
                    wrong.add(item + " is " + (shown ? "shown" : "hidden") + " with " + part + " left out, a recipe " + (loaded ? "left" : "none"));
                }
            });
        }
        // (until the 2026-12-05 self-review this sweep's findings were noted after the check above, and never read)
        check(helper, wrong.isEmpty(), "shown and made out of step, a part of Nookworks' left out: " + wrong);

        // the creative tab and JEI: what needs a part left out is hidden; what needs none of Nookworks' stays
        check(helper, !TecParts.enabled(TecItems.CONVEYOR_BELT.get(), part -> !part.equals("motor"), without.apply("motor")), "no Motor, no Conveyor Belt");
        check(helper, TecParts.enabled(TecItems.CONVEYOR_BELT.get(), part -> true, Features::available), "with every part, the Conveyor Belt");
        check(helper, !TecParts.enabled(TecItems.BATTERY.get(), part -> !part.equals("electrolytic_cell"), without.apply("electrolytic_cell")),
                "no Electrolytic Cell, no Battery");
        // graphite is the Arc Furnace's electrode too: it stays with no Electrolytic Cell
        check(helper, TecParts.enabled(TecItems.GRAPHITE.get(), part -> !part.equals("electrolytic_cell"), without.apply("electrolytic_cell")),
                "graphite stays, for the Arc Furnace");
        check(helper, !TecParts.enabled(TecItems.VELARIUM_ELECTRODE.get(), part -> !part.equals("velarium"), without.apply("velarium")),
                "no velarium, no velarium electrode");
        check(helper, TecParts.enabled(TecItems.IRON_ELECTRODE.get(), part -> !part.equals("velarium"), without.apply("velarium")), "but an iron one");
        check(helper, !TecParts.enabled(TecItems.ENCHANTER.get(), part -> !part.equals("liquid_experience"), without.apply("liquid_experience")),
                "no liquid experience, no Enchanter");
        // by what they need outright (TecParts' NOOKWORKS_NEEDS), what they are made of aside
        for (Item ours : List.of(TecItems.ELECTRIC_SIFTER.get(), TecItems.AUTO_CRAFTER.get(), TecItems.FISHING_MACHINE.get(),
                TecItems.LONG_HOPPER.get(), TecItems.ZIPLINE_CABLE.get())) {
            check(helper, TecParts.enabled(ours, part -> false, id -> true), ours + " needs no part of Nookworks'");
        }
        helper.succeed();
    }

    /**
     * What can be had, by id, with Nookworks' {@code part} left out and every other part on: its part graph walked once
     * (Features.enabled(Item, Predicate) walks it again on every call).
     */
    private static Predicate<String> hadWithout(String part) {
        Predicate<String> on = each -> !each.equals(part);
        Set<String> lost = PartGraph.lost(on, WorldFeatures.kept());
        return id -> Features.enabledByPart(id, on) && !lost.contains(id);
    }

    /** Whether {@code file} loads with Nookworks' {@code part} left out ({@code had}: what can be had then), every part of ours on. */
    private static boolean loadedWithout(JsonObject file, String part, Predicate<String> had) {
        return !file.has("neoforge:conditions")
                || file.getAsJsonArray("neoforge:conditions").asList().stream().allMatch(term -> holdsWithout(term.getAsJsonObject(), part, had));
    }

    /** One condition as NeoForge reads it, with Nookworks' {@code part} left out and every part of ours on. */
    private static boolean holdsWithout(JsonObject term, String part, Predicate<String> had) {
        return switch (term.get("type").getAsString()) {
            case "nookworks:feature" -> Features.enabled(term.get("feature").getAsString(), on -> !on.equals(part));
            case "nookworks:available" -> {
                List<String> items = term.getAsJsonArray("items").asList().stream().map(JsonElement::getAsString).toList();
                yield term.has("any") && term.get("any").getAsBoolean() ? items.stream().anyMatch(had) : items.stream().allMatch(had);
            }
            case "neoforge:not" -> !holdsWithout(term.getAsJsonObject("value"), part, had);
            case "neoforge:and" -> term.getAsJsonArray("values").asList().stream().allMatch(value -> holdsWithout(value.getAsJsonObject(), part, had));
            case "neoforge:or" -> term.getAsJsonArray("values").asList().stream().anyMatch(value -> holdsWithout(value.getAsJsonObject(), part, had));
            default -> true;
        };
    }

    /** Whether a recipe's {@code result} carries a component of the add-on's: another mod's item made a thing of ours. */
    private static boolean marked(JsonObject result) {
        return result.has("components") && result.getAsJsonObject("components").keySet().stream().anyMatch(key -> key.startsWith(NookTech.MODID + ":"));
    }

    /** The item ids and #tags named anywhere in {@code json}. */
    private static List<String> ingredientIds(JsonElement json) {
        List<String> ids = new ArrayList<>();
        if (json != null && json.isJsonPrimitive() && json.getAsString().contains(":")) {
            ids.add(json.getAsString());
        } else if (json != null && json.isJsonArray()) {
            json.getAsJsonArray().forEach(each -> ids.addAll(ingredientIds(each)));
        } else if (json != null && json.isJsonObject()) {
            json.getAsJsonObject().entrySet().forEach(each -> ids.addAll(ingredientIds(each.getValue())));
        }
        return ids;
    }

    /**
     * The things of Nookworks' ingredient {@code id} (an item or a #tag) cannot be had without, as the game has them:
     * itself, for one of Nookworks'; TecParts.madeOf for one of ours; for a tag only Nookworks' things and ours fill, what
     * all its members are made of; none for anything else.
     */
    private static Set<String> madeOf(String id) {
        Set<String> found = new TreeSet<>();
        if (id.startsWith("#")) {
            List<Item> members = new ArrayList<>();
            BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.create(Identifier.parse(id.substring(1)))).forEach(holder -> members.add(holder.value()));
            if (!members.isEmpty() && members.stream().allMatch(member -> List.of("nookworks", NookTech.MODID)
                    .contains(BuiltInRegistries.ITEM.getKey(member).getNamespace()))) {
                found = madeOf(BuiltInRegistries.ITEM.getKey(members.get(0)).toString());
                for (Item member : members) {
                    found.retainAll(madeOf(BuiltInRegistries.ITEM.getKey(member).toString()));
                }
            }
        } else if (id.startsWith("nookworks:")) {
            found.add(id);
        } else if (id.startsWith(NookTech.MODID + ":")) {
            found.addAll(TecParts.madeOf(item(id)));
        }
        return found;
    }

    /**
     * Which parts of the add-on a client shows on another's server: the server's (sent as it joins and on /reload),
     * whatever its own file says, machine upgrades among them; on its own server (single player) its own. A setting it
     * cannot follow - the gears' names, set as the game starts - it is told of once, on joining.
     */
    static void partsFollowTheServer(GameTestHelper helper) {
        Map<String, Boolean> theirs = new LinkedHashMap<>(TecStartupConfig.localParts());
        check(helper, theirs.keySet().containsAll(TecParts.names()), "every part is told: " + theirs.keySet());
        theirs.put(TecParts.ZIPLINE, false);
        theirs.put(TecParts.MACHINE_UPGRADES, false);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        TecNetwork.Parts.STREAM_CODEC.encode(buffer, new TecNetwork.Parts(theirs, true));
        TecNetwork.Parts sent = TecNetwork.Parts.STREAM_CODEC.decode(buffer);
        check(helper, sent.parts().equals(theirs) && sent.joining(), "sent whole");
        List<Component> told = new ArrayList<>();
        try {
            TecNetwork.heard(sent, true, told::add);
            check(helper, TecParts.enabled(TecParts.ZIPLINE) && told.isEmpty(), "single player: its own file, nothing told");
            TecNetwork.heard(sent, false, told::add);
            check(helper, !TecParts.enabled(TecParts.ZIPLINE) && !TecParts.enabled(TecItems.ZIPLINE_HANDLE.get()), "the server's zipline is off");
            check(helper, !TecStartupConfig.machineUpgrades() && !TecParts.enabled(TecItems.IRON_ELECTRODE.get()),
                    "and its upgrades, the electrodes with them");
            check(helper, TecParts.enabled(TecItems.GRAPHITE.get()), "graphite stays, for the batteries");
            check(helper, TecParts.enabled(TecParts.LONG_HOPPER), "the rest as the server has them");
            check(helper, told.size() == 1 && told.get(0).getContents() instanceof TranslatableContents t
                    && t.getKey().equals("nooktech.startup_mismatch"), "told once that the gears' names differ: " + told);
            TecNetwork.heard(new TecNetwork.Parts(theirs, false), false, told::add);
            check(helper, told.size() == 1, "not again on a /reload");
            theirs.put(TecParts.MACHINE_UPGRADES, true);
            check(helper, TecStartupConfig.mismatch(theirs).isEmpty(), "nothing to tell when they match");
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, TecParts.enabled(TecParts.ZIPLINE) && TecStartupConfig.machineUpgrades(), "left, its own file again");
        helper.succeed();
    }

    /** What the add-on's files under data/nooktech/{@code folder} hold, by id (the folder and .json left off). */
    private static Map<Identifier, JsonObject> files(MinecraftServer server, String folder) {
        Map<Identifier, JsonObject> files = new TreeMap<>();
        server.getResourceManager().listResources(folder, id -> id.getNamespace().equals(NookTech.MODID) && id.getPath().endsWith(".json"))
                .forEach((id, resource) -> {
                    try (var reader = resource.openAsReader()) {
                        String path = id.getPath().substring(folder.length() + 1, id.getPath().length() - ".json".length());
                        files.put(NookTech.id(path), JsonParser.parseReader(reader).getAsJsonObject());
                    } catch (IOException e) {
                        throw new IllegalStateException(id.toString(), e);
                    }
                });
        return files;
    }

    /** The item ids (not #tags) named anywhere in {@code json}. */
    private static List<String> named(JsonElement json) {
        List<String> ids = new ArrayList<>();
        if (json == null) {
            return ids;
        }
        if (json.isJsonPrimitive()) {
            String id = json.getAsString();
            if (id.contains(":") && !id.startsWith("#")) {
                ids.add(id);
            }
        } else if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(each -> ids.addAll(named(each)));
        } else if (json.isJsonObject()) {
            json.getAsJsonObject().entrySet().forEach(each -> ids.addAll(named(each.getValue())));
        }
        return ids;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }

    /** The items a criterion asks for, or null when it names none. */
    private static JsonElement itemsOf(JsonObject criterion) {
        JsonObject conditions = criterion.getAsJsonObject("conditions");
        return conditions == null ? null
                : conditions.has("items") ? conditions.getAsJsonArray("items").get(0).getAsJsonObject().get("items")
                : conditions.has("item") ? conditions.getAsJsonObject("item").get("items") : null;
    }

    /** What {@code criteria} ask for, any one earning it; null when one asks for nothing or for a #tag. */
    private static List<String> asked(JsonObject criteria) {
        List<String> ids = new ArrayList<>();
        for (Map.Entry<String, JsonElement> criterion : criteria.entrySet()) {
            JsonElement items = itemsOf(criterion.getValue().getAsJsonObject());
            List<String> names = named(items);
            if (names.isEmpty() || String.valueOf(items).contains("#")) {
                return null;
            }
            ids.addAll(names);
        }
        return ids;
    }

    /** What a criterion needs of Nookworks by the add-on's reckoning: what every item it can be earned by needs. */
    private static Set<String> criterionNeeds(JsonObject criterion) {
        JsonElement items = itemsOf(criterion);
        Set<String> all = null;
        if (items != null) {
            for (String id : named(items)) {
                Set<String> each = new TreeSet<>(TecParts.nookworksNeeds(item(id)));
                if (all == null) {
                    all = new TreeSet<>(each);
                } else {
                    all.retainAll(each);
                }
            }
        }
        return all == null ? new TreeSet<>() : all;
    }

    /** The item sets of a file's nookworks:available conditions, those with "any" or those without. */
    private static List<Set<String>> availableTerms(JsonObject file, boolean any) {
        List<Set<String>> sets = new ArrayList<>();
        if (file.has("neoforge:conditions")) {
            for (JsonElement term : file.getAsJsonArray("neoforge:conditions")) {
                JsonObject condition = term.getAsJsonObject();
                if (condition.get("type").getAsString().equals("nookworks:available")
                        && (condition.has("any") && condition.get("any").getAsBoolean()) == any) {
                    Set<String> items = new TreeSet<>();
                    condition.getAsJsonArray("items").forEach(id -> items.add(id.getAsString()));
                    sets.add(items);
                }
            }
        }
        return sets;
    }

    /** Every item a file's nookworks:available conditions (with "any" or without) name. */
    private static Set<String> availableOf(JsonObject file, boolean any) {
        Set<String> all = new TreeSet<>();
        availableTerms(file, any).forEach(all::addAll);
        return all;
    }

    /** The nookworks:feature conditions of a file. */
    private static Set<String> featuresOf(JsonObject file) {
        Set<String> parts = new TreeSet<>();
        if (file.has("neoforge:conditions")) {
            for (JsonElement term : file.getAsJsonArray("neoforge:conditions")) {
                JsonObject condition = term.getAsJsonObject();
                if (condition.get("type").getAsString().equals("nookworks:feature")) {
                    parts.add(condition.get("feature").getAsString());
                }
            }
        }
        return parts;
    }

    static void texts(GameTestHelper helper) {
        List<String> keys = new ArrayList<>();
        TecInfoPages.keys().forEach(key -> keys.add("jei.nooktech.info." + key));
        for (AdvancementHolder holder : helper.getLevel().getServer().getAdvancements().getAllAdvancements()) {
            if (holder.id().getNamespace().equals(NookTech.MODID) && holder.value().display().isPresent()) {
                keys.add(key(holder.value().display().get().title()));
                keys.add(key(holder.value().display().get().description()));
            }
        }
        check(helper, keys.size() > TecInfoPages.keys().size() + 20, "the advancement tab should be loaded: " + keys.size() + " texts");
        check(helper, TecStartupConfig.settingKeys().keySet().containsAll(TecParts.names()), "every part has its setting: "
                + TecStartupConfig.settingKeys());
        check(helper, TecStartupConfig.readOnceAtStart(), "every switch is read once, as the game starts: a change on the screen waits for a restart");
        List<String> settings = new ArrayList<>(TecStartupConfig.settingKeys().values());
        settings.add("parts");
        for (String key : settings) {
            keys.add("nooktech.configuration." + key);
            keys.add("nooktech.configuration." + key + ".tooltip");
        }
        // the Mods list's Config screen (NeoForge's ConfigurationScreen): its title and the file's section
        keys.addAll(List.of("nooktech.configuration.title", "nooktech.configuration.section.nooktech.startup.toml",
                "nooktech.configuration.section.nooktech.startup.toml.title"));
        keys.addAll(List.of("nooktech.startup_mismatch", "nooktech.startup_mismatch.setting"));
        List<String> missing = new ArrayList<>();
        for (String code : LANGUAGES) {
            JsonObject table = read("/assets/nooktech/lang/" + code + ".json");
            check(helper, table != null, "no " + code + " language file");
            for (String key : keys) {
                if (!table.has(key) || table.get(key).getAsString().isBlank()) {
                    missing.add(code + ": " + key);
                }
            }
        }
        check(helper, missing.isEmpty(), "missing texts: " + missing);
        // a setting's tooltip, shown under its name in the screen, says what it holds: never only its name again
        List<String> bare = new ArrayList<>();
        for (String code : LANGUAGES) {
            JsonObject table = read("/assets/nooktech/lang/" + code + ".json");
            for (String key : settings) {
                String name = "nooktech.configuration." + key;
                if (table.get(name).getAsString().equals(table.get(name + ".tooltip").getAsString())) {
                    bare.add(code + ": " + key);
                }
            }
        }
        check(helper, bare.isEmpty(), "tooltips that only say their setting's name: " + bare);
        COPIES.forEach((copy, source) -> check(helper, read("/assets/nooktech/lang/" + source + ".json")
                .equals(read("/assets/nooktech/lang/" + copy + ".json")), copy + " should be a copy of " + source));
        helper.succeed();
    }

    /**
     * The tab (ADVANCEMENTS_DRAFT.md, second edition): each of its 21 under the advancement it hangs from - the root for a
     * pillar's first touch, its own part's for what follows it - no heading, and no "craft X".
     */
    private static final Map<String, String> TAB = Map.ofEntries(
            Map.entry("conveyor_belt", "root"), Map.entry("zipline_handle", "root"), Map.entry("ropeway", "root"),
            Map.entry("long_ropeway", "ropeway"), Map.entry("storage_terminal", "root"), Map.entry("utility_pole", "root"),
            Map.entry("high_voltage", "root"), Map.entry("blast_furnace", "root"), Map.entry("steel", "blast_furnace"),
            Map.entry("hardened_steel", "steel"), Map.entry("hand_truck", "steel"), Map.entry("steel_town", "steel"),
            Map.entry("too_hot", "root"), Map.entry("upgrades", "root"), Map.entry("full_throttle", "upgrades"),
            Map.entry("quarry", "root"), Map.entry("rock_bottom", "quarry"), Map.entry("velarium_dust", "root"),
            Map.entry("mob_data_bank", "root"), Map.entry("full_bestiary", "mob_data_bank"), Map.entry("full_archive", "mob_data_bank"));

    /**
     * The advancement tab: its root shows the Long Hopper on Nookworks' own background, granted quietly, and under it the
     * 21 advancements of the tab where TAB puts them, each with its toast and its chat line, and no others.
     */
    static void tab(GameTestHelper helper) {
        AdvancementTree tree = helper.getLevel().getServer().getAdvancements().tree();
        AdvancementNode root = tree.get(NookTech.id("root"));
        check(helper, root != null && root.parent() == null, "the tab has its root");
        DisplayInfo shown = root.holder().value().display().orElseThrow();
        check(helper, shown.icon().item().value() == TecItems.LONG_HOPPER.get(), "the root shows the Long Hopper: " + shown.icon());
        check(helper, shown.background().map(texture -> texture.id().equals(Identifier.withDefaultNamespace("gui/advancements/backgrounds/stone")))
                .orElse(false), "on Nookworks' background: " + shown.background());
        check(helper, !shown.showToast() && !shown.announceToChat(), "the root is granted quietly");
        Map<String, String> found = new TreeMap<>();
        List<String> loud = new ArrayList<>();
        java.util.ArrayDeque<AdvancementNode> walk = new java.util.ArrayDeque<>();
        root.children().forEach(walk::add);
        while (!walk.isEmpty()) {
            AdvancementNode node = walk.poll();
            found.put(node.holder().id().getPath(), node.parent().holder().id().getPath());
            DisplayInfo display = node.holder().value().display().orElseThrow();
            if (!display.showToast() || !display.announceToChat()) {
                loud.add(node.holder().id().getPath());
            }
            node.children().forEach(walk::add);
        }
        check(helper, found.equals(new TreeMap<>(TAB)), "the tab's 21 where they hang: " + found);
        check(helper, loud.isEmpty(), "each with its toast and chat line: " + loud);
        helper.succeed();
    }

    /**
     * What is earned by doing it, not by having something: the Auto Crafter's by setting a pattern that makes something
     * (not one that makes nothing), the Auto Brewer's by taking a potion out of it (not a glass bottle); never a fake
     * player's (a machine's hand). The wire, the zipline, the belt, the Loading Arm, a line of Shafts and its Reversing
     * Gear, the Storage Terminal, the Monitor, the Power Meter and the Quarry have theirs in their own tests.
     */
    static void doing(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        BlockPos pos = new BlockPos(3, 1, 3);
        helper.setBlock(pos, TecBlocks.AUTO_CRAFTER.get());
        AutoCrafterBlockEntity crafter = helper.getBlockEntity(pos, AutoCrafterBlockEntity.class);
        AutoCrafterMenu menu = new AutoCrafterMenu(0, player.getInventory(), crafter, crafter.pattern(), crafter.made(),
                TecMachineMenu.data(crafter), crafter, crafter.getBlockPos());
        menu.setCarried(new ItemStack(Items.STICK));
        menu.clicked(AutoCrafterMenu.PATTERN_SLOT, 0, ContainerInput.PICKUP, player);
        check(helper, crafter.result().isEmpty() && !TecGameTests.earned(helper, player, TecTriggers.PATTERN_SET),
                "a pattern that makes nothing earns nothing");
        menu.setCarried(new ItemStack(Items.OAK_LOG));
        menu.clicked(AutoCrafterMenu.PATTERN_SLOT, 0, ContainerInput.PICKUP, player);
        check(helper, crafter.result().is(Items.OAK_PLANKS), "a log makes planks: " + crafter.result());
        check(helper, TecGameTests.earned(helper, player, TecTriggers.PATTERN_SET), "a pattern set to a recipe earns Look, No Hands");
        menu.setCarried(ItemStack.EMPTY);

        AutoBrewerBlockEntity.taken(player, new ItemStack(Items.GLASS_BOTTLE));
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.POTION_BREWED), "a glass bottle taken out is no potion");
        AutoBrewerBlockEntity.taken(player, PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
        check(helper, TecGameTests.earned(helper, player, TecTriggers.POTION_BREWED), "a potion taken out of an Auto Brewer earns Brewing Up");

        FakePlayer hand = FakePlayerFactory.getMinecraft(helper.getLevel());
        TecTriggers.did(hand, TecTriggers.WIRE_STRUNG); // a machine's hand: nothing, and no error
        helper.succeed();
    }

    /**
     * The creative tab: after Nookworks' four (its Posters the last), the Long Hopper's intake for its icon, every item of
     * the add-on in it once with every part on (the Bulkhead Node twice, empty and full), in Nookworks' groups - machines, what makes them faster (Nookworks' Sorter
     * Gears among it), power, carrying, materials.
     */
    static void creativeTab(GameTestHelper helper) {
        CreativeModeTab tab = TecTabs.MAIN.get();
        check(helper, tab.tabsBefore.contains(ModCreativeTabs.POSTERS.getId()), "after Nookworks' tabs: " + tab.tabsBefore);
        check(helper, tab.getIconItem().is(TecItems.LONG_HOPPER.get()), "its icon is the Long Hopper: " + tab.getIconItem());
        var level = helper.getLevel();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, level.registryAccess()));
        List<Item> shown = tab.getDisplayItems().stream().map(ItemStack::getItem).toList();
        // nothing twice - but a Bulkhead Node full beside the empty one a recipe makes (for a creative world's builder)
        List<ItemStack> stacks = List.copyOf(tab.getDisplayItems());
        List<Item> twice = new ArrayList<>();
        for (int i = 0; i < stacks.size(); i++) {
            for (int j = i + 1; j < stacks.size(); j++) {
                if (ItemStack.isSameItemSameComponents(stacks.get(i), stacks.get(j))) {
                    twice.add(stacks.get(i).getItem());
                }
            }
        }
        check(helper, twice.isEmpty(), "nothing in it twice: " + twice);
        long nodes = shown.stream().filter(item -> item == TecItems.BULKHEAD_NODE.get()).count();
        long others = shown.size() - nodes;
        check(helper, nodes == 2 && new HashSet<>(shown).size() == others + 1, "every item once, the Bulkhead Node empty and full: " + shown);
        check(helper, stacks.stream().anyMatch(stack -> stack.is(TecItems.BULKHEAD_NODE.get())
                && stack.getOrDefault(dev.nookworks.registry.ModDataComponents.HELD_ENERGY.get(), 0) == dev.nooktech.bulkhead.BulkheadNodeBlockEntity.CAPACITY),
                "one of them full");
        List<String> missing = new ArrayList<>();
        for (var entry : TecItems.ITEMS.getEntries()) {
            if (!shown.contains(entry.get())) {
                missing.add(entry.getId().toString());
            }
        }
        check(helper, missing.isEmpty(), "in no group of the tab: " + missing);
        List<Item> groups = List.of(TecItems.ELECTRIC_SIFTER.get(), ModItems.GOLD_SORTER_GEAR.get(), TecItems.IRON_ELECTRODE.get(),
                TecItems.BATTERY.get(), TecItems.UTILITY_POLE.get(), TecItems.LONG_HOPPER.get(),
                TecItems.ZIPLINE_ANCHOR.get(), TecItems.GRAPHITE.get());
        for (int i = 1; i < groups.size(); i++) {
            check(helper, shown.indexOf(groups.get(i - 1)) < shown.indexOf(groups.get(i)), "in Nookworks' groups' order: " + groups.get(i - 1)
                    + " before " + groups.get(i));
        }
        helper.succeed();
    }

    /**
     * The parts an advancement goes with besides its own, where it rightly does: pitch is the Tar Still's, but its tar
     * comes only from the Coke Oven, so it hangs from the Coke Oven's advancement and goes with the steelworks. And the
     * Data Bank's collections are learnt at the workstations' screens (their own part) into the bank: they hang from the
     * bank's advancement and go with the bank too - named as "the bank or the workstations" they stood, unearnable, with
     * the workstations off (r2, Gemini I-08).
     */
    private static final Map<String, String> RIDES_ON = Map.of("full_archive", TecParts.MOB_DATA_BANK);

    /**
     * An advancement is kept by its own part and its heading's, no other's - every advancement of the tab, walked from its
     * root: the Enchantment Extractor's hangs from the machines' heading, so it loads with the Enchanter switched off (it
     * hung from the Enchanter's and went with it), and not with its own part off. The machines' heading, "Craft one of
     * Nook Technology's machines", is earned by every machine, those whose own advancement is earned otherwise among them;
     * the steelworks' by its pig iron too, shown by its coke; the carrying heading, shown by the Drive Wheel, by everything
     * of its branch (a line of Shafts, the Short-Range Magnet Chest, the Storage Terminal's network among it), the power
     * heading by the Power Meter too.
     */
    static void ownParts(GameTestHelper helper) {
        AdvancementTree tree = helper.getLevel().getServer().getAdvancements().tree();
        List<String> wrong = new ArrayList<>();
        int walked = standAlone(tree.get(NookTech.id("root")), new JsonArray(), Set.of(), wrong);
        check(helper, walked == 1 + TAB.size(), "the walk reached the whole tab: " + walked);
        check(helper, wrong.isEmpty(), "advancements that go with another part's switch: " + wrong);
        // Too Hot to Handle stands with the steelworks off: Nookworks' red-hot velarium earns it too
        JsonArray hot = read("/data/nooktech/advancement/too_hot.json").getAsJsonArray("neoforge:conditions");
        check(helper, allHold(hot, TecParts.STEELWORKS), "Too Hot to Handle stands with the steelworks off: " + hot);
        // the archive asks for the discs, which only the Tape Deck's slot takes, and its magnetic tape is the steelworks'
        JsonArray archive = read("/data/nooktech/advancement/full_archive.json").getAsJsonArray("neoforge:conditions");
        check(helper, !allHold(archive, TecParts.STEELWORKS) && !allHold(archive, TecParts.WORKSTATIONS),
                "the archive goes with the steelworks and the workstations: " + archive);
        helper.succeed();
    }

    /**
     * Walks the tab from {@code node} down, each advancement with the conditions of those {@code above} it (a child whose
     * parent is not loaded is dropped with it), and notes in {@code wrong} each that would go with a part not its own. Its
     * own are the parts its file names beyond those above it, or, naming none, its parent's own (a steelworks advancement
     * under the steelworks' heading); a heading's any-of condition names none and stands while any of its branch is on.
     * Returns how many advancements it walked.
     */
    private static int standAlone(AdvancementNode node, JsonArray above, Set<String> parentOwn, List<String> wrong) {
        String name = node.holder().id().getPath();
        JsonObject file = read("/data/nooktech/advancement/" + name + ".json");
        JsonArray terms = file != null && file.has("neoforge:conditions") ? file.getAsJsonArray("neoforge:conditions") : new JsonArray();
        JsonArray all = above.deepCopy();
        all.addAll(terms);
        Set<String> own = partsNamed(terms, new TreeSet<>());
        own.removeAll(partsNamed(above, new TreeSet<>()));
        if (own.isEmpty()) {
            own = parentOwn;
        }
        for (String part : TecParts.names()) {
            if (!own.contains(part) && !part.equals(RIDES_ON.get(name)) && !allHold(all, part)) {
                wrong.add(name + " (own " + own + ") goes with " + part);
            }
        }
        int walked = 1;
        for (AdvancementNode child : node.children()) {
            walked += standAlone(child, all, own, wrong);
        }
        return walked;
    }

    /** The parts {@code terms} need on, each alone: those named outright or in an all-of, not in an any-of or a not. */
    private static Set<String> partsNamed(JsonArray terms, Set<String> into) {
        for (JsonElement element : terms) {
            JsonObject term = element.getAsJsonObject();
            switch (term.get("type").getAsString()) {
                case "nooktech:part" -> into.add(term.get("part").getAsString());
                case "neoforge:and" -> partsNamed(term.getAsJsonArray("values"), into);
                default -> { }
            }
        }
        return into;
    }

    /** Whether every one of a file's {@code terms} holds with part {@code off} switched off and every other part on. */
    private static boolean allHold(JsonArray terms, String off) {
        for (JsonElement term : terms) {
            if (!holds(term.getAsJsonObject(), off)) {
                return false;
            }
        }
        return true;
    }

    /** One condition as NeoForge reads it, with part {@code off} switched off and Nookworks' parts all on. */
    private static boolean holds(JsonObject term, String off) {
        return switch (term.get("type").getAsString()) {
            case "nooktech:part" -> !term.get("part").getAsString().equals(off);
            case "neoforge:not" -> !holds(term.getAsJsonObject("value"), off);
            case "neoforge:and" -> allHold(term.getAsJsonArray("values"), off);
            case "neoforge:or" -> {
                boolean any = false;
                for (JsonElement value : term.getAsJsonArray("values")) {
                    any |= holds(value.getAsJsonObject(), off);
                }
                yield any;
            }
            default -> true;
        };
    }

    /**
     * Every advancement awarded from the code ({@link TecTriggers#did}, each by a name among TecTriggers' constants) is
     * loaded, with the criterion it grants: a name with no file, or a file renamed, would award nothing and say nothing.
     */
    static void doneLoaded(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<String> wrong = new ArrayList<>();
        int names = 0;
        for (java.lang.reflect.Field field : TecTriggers.class.getFields()) {
            if (field.getType() != String.class || !java.lang.reflect.Modifier.isStatic(field.getModifiers()) || field.getName().equals("DONE")) {
                continue;
            }
            String name;
            try {
                name = (String) field.get(null);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(field.getName(), e);
            }
            names++;
            AdvancementHolder advancement = server.getAdvancements().get(NookTech.id(name));
            Set<String> granted = switch (name) {
                case TecTriggers.FULL_ARCHIVE -> Set.of("templates", "patterns", "discs");
                case TecTriggers.BARRELS_MOVED -> Set.of("1", "2", "3");
                default -> Set.of(TecTriggers.DONE);
            };
            if (advancement == null || !advancement.value().criteria().keySet().containsAll(granted)) {
                wrong.add(field.getName() + " (" + name + ")");
            }
        }
        check(helper, names >= 60, "the things done are found: " + names);
        check(helper, wrong.isEmpty(), "awarded by doing, but not loaded with criterion " + TecTriggers.DONE + ": " + wrong);
        helper.succeed();
    }

    /** The tab's goals, its challenges with the experience each gives, and its one hidden advancement (the series' rules). */
    private static final Set<String> GOALS = Set.of("long_ropeway", "steel", "velarium_dust");
    private static final Map<String, Integer> CHALLENGES = Map.of("high_voltage", 100, "steel_town", 100, "full_throttle", 100,
            "rock_bottom", 100, "full_bestiary", 500, "full_archive", 250);

    /**
     * The tab's frames as vanilla uses them: three goals for the stages reached, six challenges for the feats, each giving
     * the series' experience (100; 250 for a mid-sized collection, 500 for a long one), the rest tasks; one hidden, the
     * red-hot ingot's joke. No advancement shows the icon of the one it hangs under. The archive asks for all three of its
     * collections, so its progress shows; the furnace's first pig iron is earned at the furnace or by having pig iron.
     */
    static void newOnes(GameTestHelper helper) {
        AdvancementTree tree = helper.getLevel().getServer().getAdvancements().tree();
        Set<String> goals = new TreeSet<>();
        Map<String, Integer> challenges = new TreeMap<>();
        List<String> hidden = new ArrayList<>();
        List<String> twins = new ArrayList<>();
        for (String name : TAB.keySet()) {
            AdvancementNode node = tree.get(NookTech.id(name));
            check(helper, node != null, name + " is loaded");
            DisplayInfo shown = node.holder().value().display().orElseThrow();
            if (shown.type() == AdvancementType.GOAL) {
                goals.add(name);
            } else if (shown.type() == AdvancementType.CHALLENGE) {
                challenges.put(name, node.holder().value().rewards().experience());
            }
            if (shown.hidden()) {
                hidden.add(name);
            }
            DisplayInfo above = node.parent().holder().value().display().orElseThrow();
            if (shown.icon().item().value() == above.icon().item().value()) {
                twins.add(node.parent().holder().id().getPath() + " > " + name);
            }
        }
        check(helper, goals.equals(new TreeSet<>(GOALS)), "the three goals: " + goals);
        check(helper, challenges.equals(new TreeMap<>(CHALLENGES)), "the six challenges and their experience: " + challenges);
        check(helper, hidden.equals(List.of("too_hot")), "only the red-hot ingot's is hidden: " + hidden);
        check(helper, twins.isEmpty(), "an advancement showing the icon of the one it hangs under: " + twins);
        var archive = tree.get(NookTech.id("full_archive")).holder().value();
        check(helper, archive.requirements().size() == 3, "the archive asks for each of its three: " + archive.requirements());
        var furnace = tree.get(NookTech.id("blast_furnace")).holder().value();
        check(helper, furnace.requirements().size() == 1 && furnace.criteria().keySet().equals(Set.of(TecTriggers.DONE, "pig_iron")),
                "the furnace's first pig iron, at it or had: " + furnace.criteria().keySet());
        helper.succeed();
    }

    /**
     * The quest book's advancements (nooktech:quest/...): loaded with every part on, none with a display - no tab, toast or
     * chat line - and none in the tab's tree under its root.
     */
    static void questOnes(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<String> quests = new ArrayList<>();
        List<String> shown = new ArrayList<>();
        for (AdvancementHolder holder : server.getAdvancements().getAllAdvancements()) {
            if (holder.id().getNamespace().equals(NookTech.MODID) && holder.id().getPath().startsWith("quest/")) {
                quests.add(holder.id().getPath());
                if (holder.value().display().isPresent() || holder.value().parent().isPresent()) {
                    shown.add(holder.id().getPath());
                }
            }
        }
        check(helper, quests.size() >= 50, "the quest book's are loaded: " + quests.size());
        check(helper, shown.isEmpty(), "a quest book's with a display or a parent: " + shown);
        helper.succeed();
    }

    /**
     * What each of the quest book's judges cannot be earned without, read off the code that tells of it: the things of
     * ours - the machine that tells, what it works on - then {@code +} a part of ours and {@code ~} a part of Nookworks'
     * it needs besides, and by its whole id a thing of Nookworks' own it is earned with: the Motor that turns a belt or
     * a line, the Planter a hoe is fitted to, the Camera every photo is taken with, the Stirring Tank and the Ducts a
     * kiln's gas comes along, the Velarium Nugget the Centrifuge's dust is for. (A part's switch says only that it is on,
     * not that its thing can be had: Nookworks' Motor is lost with its machine_chassis part left out, its motor part
     * still on - the second look of 2026-12-25.) Either Splitter Tunnel deals three ways (the precision one takes all the
     * plain one does), either unit starts a Quarry (neither named); a photo on a screen is Nookworks' poster or its
     * Camera's, of its printing (the If's own part is not asked: an If made before it was switched off is still there); a
     * stock page counts only joined to a storage network; the Centrifuge's day's work is what goes to Velarium Dust.
     */
    private static final Map<String, String> EARNED_WITH = Map.ofEntries(
            Map.entry("long_hopper_outlet", "long_hopper"), Map.entry("long_hopper_far", "long_hopper"),
            Map.entry("belt_delivered", "conveyor_belt nookworks:motor"), Map.entry("loading_arm_fed", "conveyor_belt loading_arm nookworks:motor"),
            Map.entry("belt_line_three", "conveyor_belt loading_arm nookworks:motor"),
            Map.entry("splitter_three_ways", "conveyor_belt splitter_tunnel nookworks:motor"),
            Map.entry("line_turned", "shaft nookworks:motor"), Map.entry("line_turned_long", "shaft nookworks:motor"),
            Map.entry("line_rounded", "shaft clutch nookworks:motor"), Map.entry("reversed", "reversing_gear nookworks:motor"),
            Map.entry("zipline_long", "+zipline"),
            Map.entry("sinter_smelted", "blast_furnace sinter"), Map.entry("xp_tank_stacked", "large_experience_tank"),
            Map.entry("pole_line_far", "utility_pole wire_coil"), Map.entry("pole_hub", "utility_pole wire_coil"),
            Map.entry("pole_feeding", "utility_pole wire_coil"), Map.entry("pole_network_big", "utility_pole wire_coil"),
            Map.entry("pole_from_battery", "utility_pole wire_coil battery"), Map.entry("battery_full_carried", "battery"),
            Map.entry("pattern_set", "auto_crafter"), Map.entry("woodcutter_set", "woodcutter"), Map.entry("design_set", "powered_loom"),
            Map.entry("track_played", "tape_deck"), Map.entry("potion_brewed", "auto_brewer"), Map.entry("brewed_three_steps", "auto_brewer"),
            Map.entry("fishing_treasure", "fishing_machine"), Map.entry("planter_tilled", "+machine_upgrades nookworks:planter"),
            Map.entry("chunk_chosen", "chunk_loader"), Map.entry("quarry_enchanted", "quarry"), Map.entry("heavy_hammer_swing", "heavy_hammer"),
            Map.entry("terminal_ten", "storage_terminal"), Map.entry("terminal_crafted", "storage_terminal"),
            Map.entry("sensor_restocked", "stock_sensor"),
            Map.entry("monitor_text", "monitor_controller monitor_screen"), Map.entry("monitor_sound", "monitor_controller monitor_screen"),
            Map.entry("monitor_big", "monitor_controller monitor_screen"),
            Map.entry("monitor_photo", "monitor_controller monitor_screen ~printing nookworks:camera"),
            Map.entry("monitor_stock", "monitor_controller monitor_screen +storage"),
            Map.entry("control_room", "monitor_controller monitor_screen storage_terminal stock_sensor"),
            Map.entry("if_slideshow", "monitor_controller monitor_screen ~printing nookworks:camera"),
            Map.entry("barrels_moved", "packing_wrap"),
            Map.entry("soul_stirred", "creosote_oil_bucket nookworks:stirring_tank ~liquid_experience"),
            Map.entry("calcite_stirred", "lime_kiln nookworks:stirring_tank nookworks:duct"),
            Map.entry("reinforced_catch", "fine_glass ~mob_bottle"),
            Map.entry("spawner_switched", "mob_data_bank ~spawner_control"), Map.entry("bank_redstone_switched", "mob_data_bank ~spawner_control"),
            Map.entry("smithing_from_bank", "mob_data_bank powered_smithing_table"), Map.entry("loom_from_bank", "mob_data_bank powered_loom"),
            Map.entry("tape_from_bank", "mob_data_bank tape_deck"), Map.entry("bank_enchanted", "mob_data_bank enchanter"),
            Map.entry("ropeway_cargo", "ropeway_station gondola"), Map.entry("bale_delivered", "ropeway_station gondola bale"),
            Map.entry("works_running", "mob_data_bank centrifuge quarry velarium_dust nookworks:velarium_nugget"));

    /**
     * A quest book's judge is loaded exactly while it can be earned - every thing it is earned with can be had
     * ({@link #EARNED_WITH}, as the creative tab and JEI have it: TecParts.enabled) and the parts it needs besides are on
     * - each part of the add-on switched off in turn, then each part of Nookworks' left out. One nobody can earn must not
     * load: the quest book leaves a quest out, and goes on past it, only where its advancement is not loaded. They stood
     * behind any of their parts where they needed each (the bank's collections with the workstations off), without the
     * storage network a stock page reads, and without what their machines are made of (the Data Bank's Monitor Screen,
     * the bale's iron wire, the steelworks under half of them).
     */
    static void questJudges(GameTestHelper helper) {
        Map<Identifier, JsonObject> judges = new TreeMap<>();
        files(helper.getLevel().getServer(), "advancement").forEach((id, file) -> {
            if (id.getPath().startsWith("quest/")) {
                judges.put(id, file);
            }
        });
        Set<String> names = new TreeSet<>();
        judges.keySet().forEach(id -> names.add(id.getPath().substring("quest/".length())));
        check(helper, names.equals(new TreeSet<>(EARNED_WITH.keySet())), "every judge is told what it is earned with, and no other: "
                + names + " against " + new TreeSet<>(EARNED_WITH.keySet()));
        for (String with : EARNED_WITH.values()) {
            for (String word : with.split(" ")) {
                check(helper, word.startsWith("+") ? TecParts.names().contains(word.substring(1))
                        : word.startsWith("~") ? Features.PARTS.containsKey(word.substring(1))
                        : item(word.contains(":") ? word : NookTech.MODID + ":" + word) != net.minecraft.world.item.Items.AIR,
                        "no such thing or part: " + word);
            }
        }
        List<String> wrong = new ArrayList<>();
        judges.forEach((id, file) -> {
            if (!holdsNow(file) || !earned(EARNED_WITH.get(id.getPath().substring("quest/".length())), TecParts::enabled, Features::enabled,
                    Features::available)) {
                wrong.add(id.getPath() + " is not loaded, or cannot be earned, with every part on");
            }
        });
        for (String part : TecParts.names()) {
            TecStartupConfig.followServer(Map.of(part, false));
            try {
                judges.forEach((id, file) -> {
                    boolean loaded = holdsNow(file);
                    if (loaded != earned(EARNED_WITH.get(id.getPath().substring("quest/".length())), TecParts::enabled, Features::enabled,
                            Features::available)) {
                        wrong.add(id.getPath() + " is " + (loaded ? "loaded though it cannot be earned" : "not loaded though it can be earned") + " with "
                                + part + " off");
                    }
                });
            } finally {
                TecStartupConfig.followServer(null);
            }
        }
        for (String part : Features.PARTS.keySet()) {
            Predicate<String> had = hadWithout(part);
            Predicate<String> on = each -> !each.equals(part);
            judges.forEach((id, file) -> {
                boolean loaded = loadedWithout(file, part, had);
                if (loaded != earned(EARNED_WITH.get(id.getPath().substring("quest/".length())), thing -> TecParts.enabled(thing, on, had),
                        needed -> Features.enabled(needed, on), had)) {
                    wrong.add(id.getPath() + " is " + (loaded ? "loaded though it cannot be earned" : "not loaded though it can be earned")
                            + " with Nookworks' " + part + " left out");
                }
            });
        }
        check(helper, wrong.isEmpty(), "the quest book's judges out of step with what they are earned with: " + wrong);
        helper.succeed();
    }

    /**
     * Whether what {@code with} names ({@link #EARNED_WITH}) can all be had: its things by {@code had}, Nookworks' parts by
     * {@code on}, Nookworks' own things (by id) by {@code theirs}.
     */
    private static boolean earned(String with, Predicate<Item> had, Predicate<String> on, Predicate<String> theirs) {
        for (String word : with.split(" ")) {
            if (word.startsWith("+") ? !TecParts.enabled(word.substring(1)) : word.startsWith("~") ? !on.test(word.substring(1))
                    : word.contains(":") ? !theirs.test(word) : !had.test(item(NookTech.MODID + ":" + word))) {
                return false;
            }
        }
        return true;
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : "(not translated: " + text.getString() + ")";
    }

    private static JsonObject read(String path) {
        try (InputStream in = ProgressTests.class.getResourceAsStream(path)) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            return null;
        }
    }

    private ProgressTests() {}
}

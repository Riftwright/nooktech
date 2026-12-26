package dev.nooktech;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nookworks.feature.Features;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * The parts of the add-on a modpack can switch off, each by a start-up setting ({@code nooktech-startup.toml}), and the
 * items that are each part's.
 * <p>
 * Switched off, a part's items are made by no recipe and earn no advancement (a {@code nooktech:part} condition in their
 * files, which tools/gen_data.py writes from the same lists), sit in no creative tab and are hidden in JEI. What is
 * already in a world stays and works: switching a part off stops it being had, not used.
 * <p>
 * The same goes for a thing of the add-on that needs a part of Nookworks a pack or a world has left out
 * ({@link #nookworksNeeds}, Nookworks' {@code Features}): the Conveyor Belt with no Motor to run it, the batteries with no
 * Electrolytic Cell to make their caustic soda - as Nookworks' own things that need another of its parts go with it. And,
 * since Nookworks 1.3, to a thing of the add-on made of a thing of Nookworks' that its part graph finds out of reach
 * ({@link #madeOf}): every machine built on the Reinforced Machine Chassis with Nookworks' Machine Chassis left out. And
 * to a thing of the add-on made of things of another of its own parts ({@link #partsUnder}): the Centrifuge, built of
 * Hardened Steel and a Forged Rotor, with the steelworks or the machine upgrades switched off.
 */
public final class TecParts {
    public static final String LONG_HOPPER = "long_hopper";
    public static final String SHORT_RANGE_MAGNET_CHEST = "short_range_magnet_chest";
    public static final String ELECTRIC_SIFTER = "electric_sifter";
    public static final String FISHING_MACHINE = "fishing_machine";
    public static final String AUTO_BREWER = "auto_brewer";
    public static final String ENCHANTER = "enchanter";
    public static final String ENCHANTMENT_EXTRACTOR = "enchantment_extractor";
    public static final String FEEDER = "feeder";
    public static final String WIRE_DRAWER = "wire_drawer";
    public static final String PUMPKIN_CARVER = "pumpkin_carver";
    public static final String WOODCUTTER = "woodcutter";
    /** The machines that use a Data Bank's collections: the Powered Smithing Table, the Powered Loom, the Tape Deck. */
    public static final String WORKSTATIONS = "workstations";
    public static final String CENTRIFUGE = "centrifuge";
    public static final String AUTO_CRAFTER = "auto_crafter";
    public static final String CHUNK_LOADER = "chunk_loader";
    public static final String MOB_DATA_BANK = "mob_data_bank";
    public static final String FINE_GLASS = "fine_glass";
    public static final String HEAVY_HAMMER = "heavy_hammer";
    public static final String QUARRY = "quarry";
    /** The Large Quarry: a part of its own, so a server keeps the Quarry without it (the user, 2026-12-04). */
    public static final String LARGE_QUARRY = "large_quarry";
    public static final String BLOCK_BREAKER = "block_breaker";
    public static final String BLOCK_PLACER = "block_placer";
    /** The Coordinate Transporter (the user, 2026-12-09, a prototype). */
    public static final String COORDINATE_TRANSPORTER = "coordinate_transporter";
    /** The Bulkhead Node and its Plasma Bulkhead (the user, 2026-12-10). */
    public static final String BULKHEAD = "bulkhead";
    public static final String POWER_METER = "power_meter";
    public static final String MONITOR = "monitor";
    public static final String CONVEYOR = "conveyor";
    public static final String SHAFTS = "shafts";
    public static final String WIRING = "wiring";
    public static final String ZIPLINE = "zipline";
    public static final String ROPEWAY = "ropeway";
    public static final String BATTERIES = "batteries";
    public static final String SOLAR_TROUGH = "solar_trough";
    public static final String STEELWORKS = "steelworks";
    public static final String COAL_TAR = "coal_tar";
    public static final String MACHINE_UPGRADES = "machine_upgrades";
    public static final String STORAGE = "storage";
    public static final String PACKING = "packing";

    /** Each part with its items, in the order the creative tab lists them. */
    private static final Map<String, List<Supplier<? extends ItemLike>>> ITEMS = items();

    /** Nookworks' parts the add-on's things need, by their names in its features.json. */
    public static final String NOOKWORKS_MOTOR = "motor";
    public static final String NOOKWORKS_LIQUID_EXPERIENCE = "liquid_experience";
    public static final String NOOKWORKS_ELECTROLYTIC_CELL = "electrolytic_cell";
    public static final String NOOKWORKS_VELARIUM = "velarium";
    public static final String NOOKWORKS_RECYCLING = "recycling";
    public static final String NOOKWORKS_GENERATORS = "generators";
    public static final String NOOKWORKS_MAGNETS = "magnets";
    public static final String NOOKWORKS_SORTING = "sorting";
    public static final String NOOKWORKS_DISTILLER = "distiller";
    public static final String NOOKWORKS_RETORT = "retort";
    public static final String NOOKWORKS_STORAGE = "storage";
    public static final String NOOKWORKS_STIRRING_TANK = "stirring_tank";
    public static final String NOOKWORKS_REDSTONE = "redstone";
    public static final String NOOKWORKS_WRENCH = "wrench";

    /**
     * What a thing of the add-on needs of Nookworks' parts to be had: with one of them switched off - by a pack's
     * nookworks-startup.toml or a world's choice on the Create World screen - it is made by nothing (a
     * {@code nookworks:feature} condition on its recipe, its unlock and its advancement, which tools/gen_data.py writes
     * from its NEEDS, the same as this; ProgressTests checks the two agree) and hidden here.
     */
    private static final Map<Supplier<? extends ItemLike>, List<String>> NOOKWORKS_NEEDS = nookworksNeeds();

    /**
     * The things of Nookworks' each thing of the add-on cannot be had without, by id: those every way to it takes, followed
     * down through the add-on's own things it is made of - the Machine Chassis under the Reinforced Machine Chassis, and so
     * under every machine built on it. tools/gen_data.py works them out and writes them ({@code /nooktech/made_of.json}),
     * and gates each recipe on them by a {@code nookworks:available} condition from the same reckoning.
     */
    private static final Map<String, List<String>> MADE_OF = readMadeOf();

    /**
     * The add-on's own parts each thing of the add-on cannot be had without besides its own, by id, as clauses - a clause
     * kept while any part in it is on: those every way to it takes, followed down through what it is made of (the
     * Centrifuge's Hardened Steel the steelworks', its Forged Rotor the machine upgrades' too, the Compressor taking no
     * gear without them). tools/gen_data.py works them out ({@code /nooktech/part_under.json}) and gates each recipe on
     * them by nooktech:part conditions from the same reckoning.
     */
    private static final Map<String, List<List<String>>> PARTS_UNDER = readPartsUnder();

    /**
     * What each item is of and needs, as the lists and files above have it: its parts, the clauses of the parts under it,
     * the parts of Nookworks it needs and the things of Nookworks' it is made of.
     */
    private record Of(List<String> parts, List<List<String>> under, List<String> nookworksNeeds, List<String> madeOf) {
        static final Of NONE = new Of(List.of(), List.of(), List.of(), List.of());
    }

    /**
     * Each item's {@link Of}, worked out the first time any is asked, after the items are registered: the lists and files
     * are fixed as the game starts. Before (2026-12-06, a big factory measured), each asking went down every part's
     * items and named the item by its id - and Nookworks asks {@link #ownPartsOn} of the items its machines hand out,
     * many a tick. Whether a part is on is still asked each time: a client follows its server's switches.
     */
    private static volatile @Nullable Map<Item, Of> byItem;

    private static Of of(Item item) {
        Map<Item, Of> known = byItem;
        if (known == null) {
            known = byItem();
            byItem = known;
        }
        return known.getOrDefault(item, Of.NONE);
    }

    private static Map<Item, Of> byItem() {
        Map<Item, List<String>> parts = new HashMap<>();
        ITEMS.forEach((part, items) -> items.forEach(entry -> {
            List<String> of = parts.computeIfAbsent(entry.get().asItem(), item -> new ArrayList<>());
            if (!of.contains(part)) {
                of.add(part);
            }
        }));
        Map<Item, List<String>> needs = new HashMap<>();
        NOOKWORKS_NEEDS.forEach((entry, names) -> needs.putIfAbsent(entry.get().asItem(), names));
        Map<Item, List<List<String>>> under = byId(PARTS_UNDER);
        Map<Item, List<String>> madeOf = byId(MADE_OF);
        Map<Item, Of> of = new HashMap<>();
        for (Map<Item, ?> each : List.of(parts, needs, under, madeOf)) {
            for (Item item : each.keySet()) {
                of.computeIfAbsent(item, it -> new Of(List.copyOf(parts.getOrDefault(it, List.of())), under.getOrDefault(it, List.of()),
                        needs.getOrDefault(it, List.of()), madeOf.getOrDefault(it, List.of())));
            }
        }
        return Map.copyOf(of);
    }

    /** {@code byId}'s entries by the items their ids name; an id naming none left out. */
    private static <T> Map<Item, T> byId(Map<String, T> byId) {
        Map<Item, T> byItem = new HashMap<>();
        byId.forEach((id, value) -> {
            Identifier name = Identifier.tryParse(id);
            Item item = name == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(name).orElse(Items.AIR);
            if (item != Items.AIR) {
                byItem.put(item, value);
            }
        });
        return byItem;
    }

    private static Map<String, List<List<String>>> readPartsUnder() {
        try (var in = TecParts.class.getResourceAsStream("/nooktech/part_under.json")) {
            if (in == null) {
                throw new IllegalStateException("no /nooktech/part_under.json in the mod jar");
            }
            Map<String, List<List<String>>> under = new HashMap<>();
            JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet().forEach(entry ->
                    under.put(entry.getKey(), entry.getValue().getAsJsonArray().asList().stream()
                            .map(clause -> clause.getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList()).toList()));
            return Map.copyOf(under);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read /nooktech/part_under.json", e);
        }
    }

    private static Map<String, List<String>> readMadeOf() {
        try (var in = TecParts.class.getResourceAsStream("/nooktech/made_of.json")) {
            if (in == null) {
                throw new IllegalStateException("no /nooktech/made_of.json in the mod jar");
            }
            Map<String, List<String>> madeOf = new HashMap<>();
            JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet().forEach(entry ->
                    madeOf.put(entry.getKey(), entry.getValue().getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList()));
            return Map.copyOf(madeOf);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read /nooktech/made_of.json", e);
        }
    }

    private static Map<Supplier<? extends ItemLike>, List<String>> nookworksNeeds() {
        Map<Supplier<? extends ItemLike>, List<String>> needs = new LinkedHashMap<>();
        // it runs only while a Motor turns it (a Drive Wheel's belt is turned by one too)
        needs.put(TecItems.CONVEYOR_BELT, List.of(NOOKWORKS_MOTOR));
        needs.put(TecItems.LOADING_ARM, List.of(NOOKWORKS_MOTOR));
        // a length of belt: it sorts only what its run carries
        needs.put(TecItems.SORTING_TUNNEL, List.of(NOOKWORKS_MOTOR));
        // either way to it takes a thing of Nookworks' sorting part (Hub Stones and its Item Sorter, or its Precision Sorter),
        // and since Nookworks 1.15 of its redstone part: the Hub Stones are of it, and its part graph finds the Precision
        // Sorter out of reach without it (the CLI team's review of 2026-12-19)
        needs.put(TecItems.PRECISION_SORTING_TUNNEL, List.of(NOOKWORKS_MOTOR, NOOKWORKS_SORTING, NOOKWORKS_REDSTONE));
        needs.put(TecItems.SPLITTER_TUNNEL, List.of(NOOKWORKS_MOTOR));
        needs.put(TecItems.PRECISION_SPLITTER_TUNNEL, List.of(NOOKWORKS_MOTOR));
        // a line of shafts carries a Motor's turning, and nothing else turns it
        needs.put(TecItems.SHAFT, List.of(NOOKWORKS_MOTOR));
        needs.put(TecItems.BEVEL_GEARBOX, List.of(NOOKWORKS_MOTOR));
        needs.put(TecItems.CLUTCH, List.of(NOOKWORKS_MOTOR));
        needs.put(TecItems.REVERSING_GEAR, List.of(NOOKWORKS_MOTOR));
        needs.put(TecItems.HOBSON_JOINT, List.of(NOOKWORKS_MOTOR));
        // it works on liquid experience alone, which only that part's things give
        needs.put(TecItems.ENCHANTER, List.of(NOOKWORKS_LIQUID_EXPERIENCE));
        needs.put(TecItems.ENCHANTMENT_EXTRACTOR, List.of(NOOKWORKS_LIQUID_EXPERIENCE));
        needs.put(TecItems.LARGE_EXPERIENCE_TANK, List.of(NOOKWORKS_LIQUID_EXPERIENCE));
        // caustic soda comes only from the Electrolytic Cell; the large one is two of them
        needs.put(TecItems.BATTERY, List.of(NOOKWORKS_ELECTROLYTIC_CELL));
        needs.put(TecItems.LARGE_BATTERY, List.of(NOOKWORKS_ELECTROLYTIC_CELL));
        // its dynamo is Nookworks' Motor
        needs.put(TecItems.SOLAR_TROUGH, List.of(NOOKWORKS_MOTOR));
        // graphite is for the electrodes and the batteries' cells; electrodes fit nothing but the Electrolytic Cell
        needs.put(TecItems.IRON_ELECTRODE, List.of(NOOKWORKS_ELECTROLYTIC_CELL));
        needs.put(TecItems.DIAMOND_ELECTRODE, List.of(NOOKWORKS_ELECTROLYTIC_CELL));
        // made of velarium (#c:ingots/velarium, which only Nookworks' velarium fills)
        needs.put(TecItems.VELARIUM_ELECTRODE, List.of(NOOKWORKS_ELECTROLYTIC_CELL, NOOKWORKS_VELARIUM));
        // it melts Nookworks' Scrap, which only its Recycler makes
        needs.put(TecItems.ARC_FURNACE, List.of(NOOKWORKS_RECYCLING));
        // pressed out of limestone powder in Nookworks' Compressor, its only maker
        needs.put(TecItems.LIMESTONE_LUMP, List.of(NOOKWORKS_RECYCLING));
        // pressed out of iron dust and coal dust in the Compressor, as the lump is
        needs.put(TecItems.IRON_PELLETS, List.of(NOOKWORKS_RECYCLING));
        needs.put(TecItems.BRIQUETTE, List.of(NOOKWORKS_RECYCLING));
        // it burns the lump, pressed in the Compressor, into quicklime, which only the Stirring Tank turns into calcite
        needs.put(TecItems.LIME_KILN, List.of(NOOKWORKS_RECYCLING, NOOKWORKS_STIRRING_TANK));
        needs.put(TecItems.QUICKLIME, List.of(NOOKWORKS_RECYCLING, NOOKWORKS_STIRRING_TANK));
        // pressed out of Hardened Steel in the Compressor, only under a netherite or velarium Sorter Gear (its sorting part)
        needs.put(TecItems.FORGED_ROTOR, List.of(NOOKWORKS_RECYCLING, NOOKWORKS_SORTING));
        // a Forged Rotor in it, pressed only under a netherite or velarium Sorter Gear (the rotor's own needs)
        needs.put(TecItems.ORE_DRESSING_UNIT, List.of(NOOKWORKS_RECYCLING, NOOKWORKS_SORTING));
        // a Cutting Unit and an Ore Dressing Unit in it: the second's needs
        needs.put(TecItems.LARGE_QUARRY, List.of(NOOKWORKS_RECYCLING, NOOKWORKS_SORTING));
        // it sits on Nookworks' Generator and scrubs only its smoke
        needs.put(TecItems.DESULFURIZER, List.of(NOOKWORKS_GENERATORS));
        // it works only under Nookworks' Distillation Columns and Condenser, of its distiller part
        needs.put(TecItems.TAR_STILL, List.of(NOOKWORKS_DISTILLER));
        // it works on the Tar Still's benzene and Nookworks' methanol - its Sealed Retort's wood vinegar distilled in its
        // Vacuum Distiller - and on nothing else
        needs.put(TecItems.DYE_WORKS, List.of(NOOKWORKS_DISTILLER, NOOKWORKS_RETORT));
        // its Forged Rotor is pressed only under a netherite or velarium Sorter Gear (the rotor's own needs)
        needs.put(TecItems.CENTRIFUGE, List.of(NOOKWORKS_RECYCLING, NOOKWORKS_SORTING));
        // Nookworks' Magnet Chest made short-sighted: with its magnets left out, so is this
        needs.put(TecItems.SHORT_RANGE_MAGNET_CHEST, List.of(NOOKWORKS_MAGNETS));
        // it makes only Nookworks' Velarium Nugget, and none at all with its velarium off (Nookworks' session, 2026-11-03)
        needs.put(TecItems.VELARIUM_DUST, List.of(NOOKWORKS_VELARIUM));
        // (the Data Bank needs none: with Nookworks' spawner control off it serves an Enchanter alone - the user, 2026-11-06)
        // melted with Nookworks' caustic soda, which only its Electrolytic Cell makes
        needs.put(TecItems.FINE_GLASS, List.of(NOOKWORKS_ELECTROLYTIC_CELL));
        needs.put(TecItems.FINE_GLASS_PANE, List.of(NOOKWORKS_ELECTROLYTIC_CELL));
        // of Nookworks' tempered velarium and its Reinforced Rod
        needs.put(TecItems.HEAVY_HAMMER, List.of(NOOKWORKS_VELARIUM));
        needs.put(TecItems.WEIGHTED_CORE, List.of(NOOKWORKS_VELARIUM));
        needs.put(TecItems.TEMPERED_VELARIUM_BLOCK, List.of(NOOKWORKS_VELARIUM));
        // it packs Nookworks' Storage Barrels and nothing else
        needs.put(TecItems.PACKING_WRAP, List.of(NOOKWORKS_STORAGE));
        needs.put(TecItems.PACKED_STORAGE_BARREL, List.of(NOOKWORKS_STORAGE));
        // baled only by a Ropeway Station with Nookworks' Baler (its recycling part) beside it
        needs.put(TecItems.BALE, List.of(NOOKWORKS_RECYCLING));
        // nothing breaks it: only the Nookworks Wrench's Recover mode takes it up (the CLI team's review of 2026-12-19)
        needs.put(TecItems.BULKHEAD_NODE, List.of(NOOKWORKS_WRENCH));
        return needs;
    }

    private static Map<String, List<Supplier<? extends ItemLike>>> items() {
        Map<String, List<Supplier<? extends ItemLike>>> parts = new LinkedHashMap<>();
        parts.put(LONG_HOPPER, List.of(TecItems.LONG_HOPPER));
        // made of Nookworks' Magnet Chest (its magnets part, from the recipe by itself in gen_data)
        parts.put(SHORT_RANGE_MAGNET_CHEST, List.of(TecItems.SHORT_RANGE_MAGNET_CHEST));
        parts.put(ELECTRIC_SIFTER, List.of(TecItems.ELECTRIC_SIFTER));
        parts.put(FISHING_MACHINE, List.of(TecItems.FISHING_MACHINE));
        parts.put(AUTO_BREWER, List.of(TecItems.AUTO_BREWER));
        parts.put(ENCHANTER, List.of(TecItems.ENCHANTER));
        parts.put(ENCHANTMENT_EXTRACTOR, List.of(TecItems.ENCHANTMENT_EXTRACTOR));
        parts.put(FEEDER, List.of(TecItems.FEEDER));
        parts.put(WIRE_DRAWER, List.of(TecItems.WIRE_DRAWER, TecItems.COPPER_WIRE, TecItems.IRON_WIRE, TecItems.STEEL_WIRE));
        parts.put(PUMPKIN_CARVER, List.of(TecItems.PUMPKIN_CARVER));
        parts.put(WOODCUTTER, List.of(TecItems.WOODCUTTER));
        parts.put(WORKSTATIONS, List.of(TecItems.POWERED_SMITHING_TABLE, TecItems.POWERED_LOOM, TecItems.TAPE_DECK));
        parts.put(CENTRIFUGE, List.of(TecItems.CENTRIFUGE, TecItems.VELARIUM_DUST));
        parts.put(AUTO_CRAFTER, List.of(TecItems.AUTO_CRAFTER));
        parts.put(MOB_DATA_BANK, List.of(TecItems.MOB_DATA_BANK));
        parts.put(FINE_GLASS, List.of(TecItems.FINE_GLASS, TecItems.FINE_GLASS_PANE));
        parts.put(HEAVY_HAMMER, List.of(TecItems.HEAVY_HAMMER, TecItems.WEIGHTED_CORE, TecItems.TEMPERED_VELARIUM_BLOCK));
        parts.put(CHUNK_LOADER, List.of(TecItems.CHUNK_LOADER));
        parts.put(STORAGE, List.of(TecItems.STORAGE_TERMINAL, TecItems.STORAGE_CABLE, TecItems.STOCK_SENSOR));
        // with the units its drops are set with, and the wire one of them is made of (of steel: gone with the steelworks too)
        parts.put(QUARRY, List.of(TecItems.QUARRY, TecItems.UNPLATED_DIAMOND_WIRE, TecItems.DIAMOND_WIRE, TecItems.CUTTING_UNIT,
                TecItems.ORE_DRESSING_UNIT));
        // the Quarry grown, a part of its own (the user, 2026-12-04: 「スイッチは作ってください」): a server may keep the
        // Quarry and leave out the machine that clears a thousand blocks square; made of a Quarry, so gone with it too
        parts.put(LARGE_QUARRY, List.of(TecItems.LARGE_QUARRY));
        parts.put(BLOCK_BREAKER, List.of(TecItems.BLOCK_BREAKER));
        parts.put(BLOCK_PLACER, List.of(TecItems.BLOCK_PLACER));
        parts.put(COORDINATE_TRANSPORTER, List.of(TecItems.COORDINATE_TRANSPORTER));
        parts.put(BULKHEAD, List.of(TecItems.BULKHEAD_NODE));
        parts.put(POWER_METER, List.of(TecItems.POWER_METER));
        // its photos are Nookworks' prints (its printing part), but its text and signs need nothing of Nookworks': no NEEDS
        parts.put(MONITOR, List.of(TecItems.MONITOR_SCREEN, TecItems.MONITOR_CONTROLLER, TecItems.AUDIO_CABLE));
        parts.put(CONVEYOR, List.of(TecItems.CONVEYOR_BELT, TecItems.LOADING_ARM, TecItems.CONVEYOR_TRESTLE, TecItems.SORTING_TUNNEL,
                TecItems.PRECISION_SORTING_TUNNEL, TecItems.SPLITTER_TUNNEL, TecItems.PRECISION_SPLITTER_TUNNEL));
        parts.put(SHAFTS, List.of(TecItems.SHAFT, TecItems.BEVEL_GEARBOX, TecItems.CLUTCH, TecItems.REVERSING_GEAR, TecItems.HOBSON_JOINT));
        parts.put(WIRING, List.of(TecItems.UTILITY_POLE, TecItems.WIRE_COIL));
        parts.put(ZIPLINE, List.of(TecItems.ZIPLINE_ANCHOR, TecItems.ZIPLINE_CABLE, TecItems.ZIPLINE_HANDLE));
        // the Wire Rope (zipline_cable) is the ropeway's cable too: had while either part is on
        parts.put(ROPEWAY, List.of(TecItems.ROPEWAY_STATION, TecItems.ROPEWAY_PIER, TecItems.ROPEWAY_TOWER, TecItems.ZIPLINE_CABLE,
                TecItems.GONDOLA));
        // graphite is the batteries' too (their cells' carbon): it is had while either part is on
        parts.put(BATTERIES, List.of(TecItems.BATTERY, TecItems.LARGE_BATTERY, TecItems.GRAPHITE));
        // a part of its own (the user, 2026-12-02); of steel, so gone with the steelworks too (part_under.json)
        parts.put(SOLAR_TROUGH, List.of(TecItems.SOLAR_TROUGH));
        // graphite and its electrode are the Arc Furnace's too: had with the steelworks, not only with the Electrolytic Cell
        parts.put(STEELWORKS, List.of(TecItems.GRAPHITE, TecItems.GRAPHITE_ELECTRODE, TecItems.COKE_OVEN, TecItems.COKE_PUSHER, TecItems.BLAST_FURNACE,
                TecItems.IRON_TAP, TecItems.SLAG_NOTCH, TecItems.SINTER_MACHINE, TecItems.LIME_KILN, TecItems.CONVERTER,
                TecItems.ARC_FURNACE, TecItems.DESULFURIZER, TecItems.STEEL_BLOCK, TecItems.H_BEAM, TecItems.PRIMED_H_BEAM, TecItems.STEEL_BRACE, TecItems.CATWALK, TecItems.STEEL_STAIRS, TecItems.STEEL_LADDER, TecItems.COKE,
                TecItems.PIG_IRON, TecItems.STEEL_INGOT, TecItems.STEEL_NUGGET, TecItems.SLAG, TecItems.IRON_DUST, TecItems.LIMESTONE_POWDER,
                TecItems.LIMESTONE_LUMP, TecItems.QUICKLIME, TecItems.SINTER, TecItems.SLAG_POWDER, TecItems.COKE_BREEZE, TecItems.COAL_DUST, TecItems.IRON_PELLETS,
                TecItems.BRIQUETTE, TecItems.RED_HOT_STEEL_INGOT, TecItems.HARDENED_STEEL,
                // the end-game parts, of steel and Hardened Steel (the Steel Wire is the Wire Drawer's)
                TecItems.STEEL_BALLS, TecItems.BEARING_RACES, TecItems.PRECISION_BEARING, TecItems.FORGED_ROTOR, TecItems.ARMATURE,
                TecItems.MAGNETIC_TAPE,
                // a steel vessel for liquid experience, made in the steelworks' era
                TecItems.LARGE_EXPERIENCE_TANK,
                // the lava line: what carries and keeps the lava the Arc Furnace melts
                TecItems.LAVA_PIPE, TecItems.LAVA_TANK,
                // a hand truck of steel, for blocks with all they hold
                TecItems.HAND_TRUCK));
        // the still's tar comes from the Coke Oven: it is had with the steelworks too (gen_data's NEEDS); the Dye Works
        // works on the still's benzene
        parts.put(COAL_TAR, List.of(TecItems.TAR_STILL, TecItems.DYE_WORKS, TecFluids.COAL_TAR_BUCKET, TecFluids.COAL_TAR_BOTTLE, TecFluids.CREOSOTE_OIL_BUCKET,
                TecFluids.CREOSOTE_OIL_BOTTLE, TecFluids.BENZENE_BUCKET, TecFluids.BENZENE_BOTTLE, TecItems.PITCH));
        parts.put(MACHINE_UPGRADES, List.of(TecItems.GRAPHITE, TecItems.IRON_ELECTRODE, TecItems.GRAPHITE_ELECTRODE,
                TecItems.DIAMOND_ELECTRODE, TecItems.VELARIUM_ELECTRODE));
        // a Storage Barrel packed whole, and cargo baled at a Ropeway Station (the Packing Wrap of paper and steel: under
        // the steelworks by its recipe; under the coal tar too while it took pitch, until 2026-11-12)
        parts.put(PACKING, List.of(TecItems.PACKING_WRAP, TecItems.PACKED_STORAGE_BARREL, TecItems.BALE));
        return parts;
    }

    /** Every part's name, in order. */
    public static List<String> names() {
        return List.copyOf(ITEMS.keySet());
    }

    /** Whether {@code part} (by name) is on; an unknown name is on. */
    public static boolean enabled(String part) {
        return TecStartupConfig.part(part);
    }

    /**
     * Whether {@code item} can be had: it is of no part, or of one that is on, the parts of the add-on under it are on
     * ({@link #partsUnder}), the parts of Nookworks it needs are on and the things of Nookworks' it is made of can be had
     * (as the world has them; on a client, the server's world - Nookworks' Features follows it).
     */
    public static boolean enabled(ItemLike item) {
        return enabled(item, Features::enabled, Features::available);
    }

    /**
     * Whether {@code item} can be had, given which of Nookworks' parts are on and which of its things can be had (by id).
     * Public for tests.
     */
    public static boolean enabled(ItemLike item, Predicate<String> nookworksOn, Predicate<String> nookworksHad) {
        Item it = item.asItem();
        return nookworksNeeds(it).stream().allMatch(nookworksOn) && madeOf(it).stream().allMatch(nookworksHad) && ownPartsOn(it);
    }

    /**
     * Whether the add-on's own parts let {@code item} be had: it is of no part, or of one that is on, and the parts under
     * it are on - Nookworks' parts left out. What Nookworks is told of the add-on's items (Features#addOnParts), so what
     * it hands out by its own tables follows the add-on's switches; asked of Nookworks' parts too, it would ask itself.
     */
    public static boolean ownPartsOn(ItemLike item) {
        Of of = of(item.asItem());
        for (List<String> clause : of.under()) {
            if (!anyOn(clause)) {
                return false;
            }
        }
        return of.parts().isEmpty() || anyOn(of.parts());
    }

    private static boolean anyOn(List<String> parts) {
        for (String part : parts) {
            if (enabled(part)) {
                return true;
            }
        }
        return false;
    }

    /** The add-on's parts {@code item} is of, by name, in order; none for most things. */
    public static List<String> partsOf(ItemLike item) {
        return of(item.asItem()).parts();
    }

    /** The parts of Nookworks {@code item} needs on to be had, by their features.json names; none for most things. */
    public static List<String> nookworksNeeds(ItemLike item) {
        return of(item.asItem()).nookworksNeeds();
    }

    /** The things of Nookworks' {@code item} cannot be had without, by id ({@link #MADE_OF}); none for most. */
    public static List<String> madeOf(ItemLike item) {
        return of(item.asItem()).madeOf();
    }

    /**
     * The add-on's parts {@code item} cannot be had without besides its own ({@link #PARTS_UNDER}), as clauses each kept
     * while any of its parts is on; none for most.
     */
    public static List<List<String>> partsUnder(ItemLike item) {
        return of(item.asItem()).under();
    }

    /** The items of {@code part}. */
    public static List<Item> items(String part) {
        return ITEMS.getOrDefault(part, List.of()).stream().map(entry -> entry.get().asItem()).toList();
    }

    private TecParts() {}
}

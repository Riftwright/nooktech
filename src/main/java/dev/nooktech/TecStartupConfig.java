package dev.nooktech;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Settings read once, as the game starts ({@code nooktech-startup.toml}): which parts of the add-on are on
 * ({@link TecParts}), and what it does to Nookworks' own machines. A player on a server goes by the server's
 * ({@link #followServer}, sent as it joins); what only the client's own file can say (the gears' names) it is told of.
 */
public final class TecStartupConfig {
    public static final ModConfigSpec SPEC;
    /** Speed gears, the power setting and electrodes in Nookworks' machines, and its Planter's tilling (dev.nooktech.upgrade). */
    public static final ModConfigSpec.BooleanValue MACHINE_UPGRADES;
    /** Each part's switch, by the part's name. */
    private static final Map<String, ModConfigSpec.BooleanValue> PARTS = new LinkedHashMap<>();
    /** Each part's setting's key in the file, by the part's name. */
    private static final Map<String, String> KEYS = new LinkedHashMap<>();

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("The parts of Nook Technology. A part switched off is made by no recipe, earns no advancement, sits in no",
                "creative tab and is hidden in JEI; what is already in a world stays and works.").push("parts");
        // each comment says what the switch holds, as the setting's tooltip does in the game's screen (lang
        // nooktech.configuration.<key>.tooltip): never only its name again
        part(builder, TecParts.LONG_HOPPER, "longHopper", "The Long Hopper: intakes, pipes and outlets that carry items far.");
        part(builder, TecParts.SHORT_RANGE_MAGNET_CHEST, "shortRangeMagnetChest", "The Short-Range Magnet Chest: Nookworks' Magnet Chest pulling in",
                "only what lies within a block of it.");
        part(builder, TecParts.ELECTRIC_SIFTER, "electricSifter", "The Electric Sifter: a sifter on power, four times as fast as Nookworks' Sifter,",
                "that takes a speed gear.");
        part(builder, TecParts.FISHING_MACHINE, "fishingMachine", "The Fishing Machine: fishes with a rod on power, in the water behind it.");
        part(builder, TecParts.AUTO_BREWER, "autoBrewer", "The Auto Brewer: a brewing stand on power instead of blaze powder, with the heat",
                "machines' power setting.");
        part(builder, TecParts.ENCHANTER, "enchanter", "The Enchanter: an enchanting table's third choice on power, paid in lapis lazuli and",
                "Nookworks' Liquid Experience, always at the table's top level (no bookshelves needed).");
        part(builder, TecParts.ENCHANTMENT_EXTRACTOR, "enchantmentExtractor", "The Enchantment Extractor: takes one enchantment at a time off an",
                "item onto a plain book, paid in Nookworks' Liquid Experience at the anvil's price and power. Curses stay.");
        part(builder, TecParts.FEEDER, "feeder", "The Animal Feeder: a trough that feeds the grown animals round it in pairs so they breed,",
                "as a player would. It needs no power.");
        part(builder, TecParts.WIRE_DRAWER, "wireDrawer", "The Wire Drawer, and the Copper Wire and Iron Wire it draws. Off, Wire Coils and",
                "Wire Ropes are made from ingots by hand.");
        part(builder, TecParts.PUMPKIN_CARVER, "pumpkinCarver", "The Pumpkin Carver: carves pumpkins on a little power, a Carved Pumpkin",
                "and five seeds out of the bottom of each.");
        part(builder, TecParts.WOODCUTTER, "woodcutter", "The Woodcutter: cuts wood on power to what its screen is set to - stripped logs,",
                "planks, stairs, slabs and the rest - at a stonecutter's rates.");
        part(builder, TecParts.WORKSTATIONS, "workstations", "The Powered Smithing Table, the Powered Loom and the Tape Deck: the smithing table, the",
                "loom and the jukebox on power, each using what a Data Bank beside it has collected.");
        part(builder, TecParts.CENTRIFUGE, "centrifuge", "The Centrifuge: spins Slag and crushed gravel into Velarium Dust, nine to a Velarium",
                "Nugget, Scrap into Iron Dust and copper, Crude Salt into Salt and Oil Cake into vegetable oil.");
        part(builder, TecParts.AUTO_CRAFTER, "autoCrafter", "The Auto Crafter: a crafting table on power, crafting the pattern set in its screen",
                "from its stock by the game's own crafting recipes.");
        part(builder, TecParts.MOB_DATA_BANK, "mobDataBank", "The Data Bank: beside a Spawner Link Receiver, a book of the mobs registered by their spawn",
                "eggs (bosses by killing them), worked from the Spawner Controller's screen to switch its spawners' mob; beside an",
                "Enchanter, the enchantments it is taught, which that machine then puts on.");
        part(builder, TecParts.CHUNK_LOADER, "chunkLoader", "The Chunk Loader: keeps the chunks chosen on its screen loaded while it has power.",
                "What one player may keep, and whether only while they are on, is the server's (nooktech-server.toml).");
        part(builder, TecParts.STORAGE, "storage", "The Storage Terminal and Storage Cable: every chest, barrel and other container joined by",
                "the cable shown, taken from and filled on one screen, with a crafting grid that crafts from them. Light power.");
        part(builder, TecParts.QUARRY, "quarry", "The Quarry: clears the chunks chosen on its map down to bedrock, for power alone. Its two units and",
                "the Diamond Wire go with it.");
        part(builder, TecParts.LARGE_QUARRY, "largeQuarry", "The Large Quarry: the Quarry grown, clearing up to 65 by 65 chunks to bedrock as fast as",
                "the power fed in allows. Off, the Quarry stays (it is made of one: with the Quarry off, it goes too).");
        part(builder, TecParts.BLOCK_BREAKER, "blockBreaker", "The Block Breaker: breaks the block in front of it as a netherite pickaxe would,",
                "for power alone, on a redstone pulse or on and on.");
        part(builder, TecParts.BLOCK_PLACER, "blockPlacer", "The Block Placer: sets the blocks in it down in front of it as its owner would,",
                "on a redstone pulse or on and on.");
        part(builder, TecParts.COORDINATE_TRANSPORTER, "coordinateTransporter", "The Coordinate Transporter: sends power, liquid, blocks and items",
                "by warp to up to eight coordinates near it, through walls.");
        part(builder, TecParts.BULKHEAD, "bulkhead", "The Bulkhead Node: four at a rectangle's corners raise a wall of plasma between them that",
                "nothing passes or breaks, once each is filled with power.");
        part(builder, TecParts.FINE_GLASS, "fineGlass", "Fine Glass and the Reinforced Mob Bottle: glass melted clean from quartz in the Sealed",
                "Retort, made into a Mob Bottle that takes a mob at any health.");
        part(builder, TecParts.HEAVY_HAMMER, "heavyHammer", "The Heavy Hammer: a Tempered Velarium Block's head that digs 7 by 7 and three deep at a",
                "blow, with the Weighted Core and the Block of Tempered Velarium it is made of.");
        part(builder, TecParts.POWER_METER, "powerMeter", "The Power Meter: passes power through and shows how much, now and over 1 and 10",
                "seconds, with a comparator reading it.");
        part(builder, TecParts.MONITOR, "monitor", "The Monitor: Monitor Screen panels joined into a screen up to 16 by 9, and the Monitor",
                "Controller under its corner that shows Nookworks' photos as a slideshow, or text and signs, on light power.");
        part(builder, TecParts.CONVEYOR, "conveyor", "The Conveyor Belt and the Loading Arm: belts a Nookworks Motor runs, carrying items,",
                "animals and players, and the arm that feeds a machine standing on one.");
        part(builder, TecParts.SHAFTS, "shafts", "Shafts, the Bevel Gearbox, Hobson's Joint, the Clutch and the Reversing Gear: the turning",
                "of a Nookworks Motor or a running belt carried in a line to a machine, a belt or a Drive Wheel.");
        part(builder, TecParts.WIRING, "wiring", "Utility Poles and Wire Coils: power carried along wires from pole to pole.");
        part(builder, TecParts.ZIPLINE, "zipline", "The Zipline Anchor, the Wire Rope strung between two of them and the Zipline Handle",
                "to ride it down.");
        part(builder, TecParts.ROPEWAY, "ropeway", "The Ropeway: two Ropeway Stations, Ropeway Towers between them and the Wire Rope strung",
                "station to tower to station, and the Gondolas that carry cargo and players along it, the chunks on the way kept",
                "loaded while one runs.");
        part(builder, TecParts.BATTERIES, "batteries", "The Battery and the Large Battery: a billion and two billion FE, kept when broken.");
        part(builder, TecParts.SOLAR_TROUGH, "solarTrough", "The Solar Trough: a mirror trough that follows the sun, making power by day under",
                "open sky with no fuel.");
        part(builder, TecParts.STEELWORKS, "steelworks", "The steelworks: the Coke Oven and Industrial Blast Furnace built of Nether Bricks,",
                "the Sinter Machine, the Converter, the Arc Furnace and the Desulfurizer; steel, and the H-beams and catwalks",
                "built of it.");
        part(builder, TecParts.COAL_TAR, "coalTar", "The Tar Still under Nookworks' Distillation Columns: the Coke Oven's coal tar into pitch",
                "and creosote oil.");
        part(builder, TecParts.PACKING, "packing", "Packing: the Packing Wrap that packs a Nookworks Storage Barrel whole, everything in it,",
                "into one item, and Cargo Bales a Ropeway Station makes of its cargo with a Nookworks Baler beside it.");
        MACHINE_UPGRADES = builder.comment("Nookworks' machines work faster at more power: a speed gear in the Crusher, Compressor,",
                "Recycler, Printing Press, Stirring Tank and Stone Maker; a power setting on the Electric Furnace, Sealed Retort and",
                "Vacuum Distiller; an electrode in the Electrolytic Cell; a speed gear in the Generator, Diesel Generator and Motor;",
                "a speed gear in the Planter, and its tilling (a setting of its screen: it tills the ground of its field).",
                "Off, they are as Nookworks has them.")
                .translation("nooktech.configuration.machineUpgrades").gameRestart().define("machineUpgrades", true);
        PARTS.put(TecParts.MACHINE_UPGRADES, MACHINE_UPGRADES);
        KEYS.put(TecParts.MACHINE_UPGRADES, "machineUpgrades");
        builder.pop();
        SPEC = builder.build();
    }

    /**
     * A switch, read once as the game starts: changed on the settings screen, the file has it at once and the game from
     * its next start (gameRestart), as the screen says. Until the 2026-12-04 review a change there took hold in the game
     * at once, in part (a world's recipes, the creative tab, but not the gears' names), as Nookworks' 1.11.0 review found
     * of its own.
     */
    private static void part(ModConfigSpec.Builder builder, String part, String key, String... comment) {
        PARTS.put(part, builder.comment(comment).translation("nooktech.configuration." + key).gameRestart().define(key, true));
        KEYS.put(part, key);
    }

    /**
     * Each part's setting in the file, by the part's name ({@code auto_brewer}: {@code autoBrewer}); its name and tooltip
     * in the game's screen are {@code nooktech.configuration.<key>} and {@code .tooltip}.
     */
    public static Map<String, String> settingKeys() {
        return Collections.unmodifiableMap(KEYS);
    }

    /** {@code part}'s switch, for the settings screen. */
    public static ModConfigSpec.BooleanValue setting(String part) {
        return PARTS.get(part);
    }

    /** Whether a switch in the file differs from what the game started with: it waits for the next start. */
    public static boolean restartNeeded() {
        return SPEC.isLoaded() && PARTS.values().stream().anyMatch(value -> value.getRaw() != value.getAsBoolean());
    }

    /**
     * The server's parts, by name, while this client plays on another's server (TecNetwork); null otherwise. Nothing of a
     * part's is made on the client - recipes and advancements are the server's - so the client shows what the server
     * has, whatever its own file says: its creative tab, JEI, and a machine's menu (the upgrade slot is on both sides or
     * on neither).
     */
    private static volatile @Nullable Map<String, Boolean> server;

    /** Whether Nookworks' machines take upgrades: the {@link TecParts#MACHINE_UPGRADES} part. */
    public static boolean machineUpgrades() {
        return part(TecParts.MACHINE_UPGRADES);
    }

    /** This side's own setting, as its file has it. */
    public static boolean localMachineUpgrades() {
        return localPart(TecParts.MACHINE_UPGRADES);
    }

    /** The server has said which parts it has ({@code null}: the client has left it, and goes back to its own file). */
    public static void followServer(@Nullable Map<String, Boolean> parts) {
        server = parts == null ? null : Map.copyOf(parts);
    }

    /** Every part, machine_upgrades among them, as this side's file has it: what a server tells its players. */
    public static Map<String, Boolean> localParts() {
        Map<String, Boolean> parts = new LinkedHashMap<>();
        PARTS.keySet().forEach(part -> parts.put(part, localPart(part)));
        return parts;
    }

    /**
     * What to tell a player whose own start-up settings differ from the server's where the client cannot follow it, or
     * nothing: the Sorter Gears' names, set as the game starts (UpgradeEvents.gearNames), follow the client's own
     * machine upgrades setting, so with the server's other they say what the gears do not do there. Nookworks tells of
     * its own the same way (its NookworksStartupConfig.mismatch).
     */
    public static Optional<Component> mismatch(Map<String, Boolean> server) {
        Boolean theirs = server.get(TecParts.MACHINE_UPGRADES);
        if (theirs == null || theirs == localMachineUpgrades()) {
            return Optional.empty();
        }
        Component setting = Component.translatable("nooktech.startup_mismatch.setting",
                Component.translatable("nooktech.configuration.machineUpgrades"), Component.translatable(theirs ? "options.on" : "options.off"));
        return Optional.of(Component.translatable("nooktech.startup_mismatch", setting).withStyle(ChatFormatting.GOLD));
    }

    /**
     * Whether {@code part} is on: on a client playing on another's server, as the server has it; otherwise as this side's
     * file has it.
     */
    public static boolean part(String part) {
        Map<String, Boolean> heard = server;
        Boolean theirs = heard == null ? null : heard.get(part);
        return theirs != null ? theirs : localPart(part);
    }

    /** Whether every switch is read once, as the game starts, and kept till the next (a test's). */
    public static boolean readOnceAtStart() {
        return PARTS.values().stream().allMatch(value -> value.getSpec().restartType() == ModConfigSpec.RestartType.GAME);
    }

    /**
     * Whether {@code part} is on in this side's file as the game started; on before the file is read, and for a name no
     * part has.
     */
    public static boolean localPart(String part) {
        ModConfigSpec.BooleanValue value = PARTS.get(part);
        if (value == null) {
            return true;
        }
        try {
            return value.getAsBoolean();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    private TecStartupConfig() {}
}

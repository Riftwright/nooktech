package dev.nooktech.registry;

import dev.nooktech.hopper.LongHopperItem;
import dev.nooktech.zipline.ZiplineCableItem;
import dev.nooktech.zipline.ZiplineHandleItem;
import dev.nooktech.wire.WireCoilItem;
import dev.nooktech.NookTech;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.power.BatteryItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The add-on's items, by kind; the creative tab has its own order, as Nookworks' groups (TecTabs.ORDER). */
public final class TecItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NookTech.MODID);

    static {
        // renamed before 1.0 (the user, 2026-11-04: the High-Speed Motor became the Armature, a part): beta worlds load
        // what they hold under the new id
        ITEMS.addAlias(NookTech.id("high_speed_motor"), NookTech.id("armature"));
    }

    // ---- the Long Hopper ----
    /** One item for the whole line: set down a pipe, made an intake or an outlet by Nookworks' Wrench (LongHopperRoles). */
    public static final DeferredItem<LongHopperItem> LONG_HOPPER = ITEMS.registerItem("long_hopper",
            p -> new LongHopperItem(TecBlocks.LONG_HOPPER_PIPE.get(), p));

    // ---- machines ----
    public static final DeferredItem<BlockItem> ELECTRIC_SIFTER = ITEMS.registerSimpleBlockItem(TecBlocks.ELECTRIC_SIFTER);
    public static final DeferredItem<BlockItem> FISHING_MACHINE = ITEMS.registerSimpleBlockItem(TecBlocks.FISHING_MACHINE);
    public static final DeferredItem<BlockItem> AUTO_BREWER = ITEMS.registerSimpleBlockItem(TecBlocks.AUTO_BREWER);
    public static final DeferredItem<BlockItem> ENCHANTER = ITEMS.registerSimpleBlockItem(TecBlocks.ENCHANTER);
    public static final DeferredItem<BlockItem> ENCHANTMENT_EXTRACTOR = ITEMS.registerSimpleBlockItem(TecBlocks.ENCHANTMENT_EXTRACTOR);
    public static final DeferredItem<BlockItem> FEEDER = ITEMS.registerSimpleBlockItem(TecBlocks.FEEDER);
    public static final DeferredItem<BlockItem> WIRE_DRAWER = ITEMS.registerSimpleBlockItem(TecBlocks.WIRE_DRAWER);
    public static final DeferredItem<BlockItem> PUMPKIN_CARVER = ITEMS.registerSimpleBlockItem(TecBlocks.PUMPKIN_CARVER);
    public static final DeferredItem<BlockItem> WOODCUTTER = ITEMS.registerSimpleBlockItem(TecBlocks.WOODCUTTER);
    public static final DeferredItem<BlockItem> POWERED_SMITHING_TABLE = ITEMS.registerSimpleBlockItem(TecBlocks.POWERED_SMITHING_TABLE);
    public static final DeferredItem<BlockItem> POWERED_LOOM = ITEMS.registerSimpleBlockItem(TecBlocks.POWERED_LOOM);
    public static final DeferredItem<BlockItem> TAPE_DECK = ITEMS.registerSimpleBlockItem(TecBlocks.TAPE_DECK);
    public static final DeferredItem<BlockItem> CENTRIFUGE = ITEMS.registerSimpleBlockItem(TecBlocks.CENTRIFUGE);
    public static final DeferredItem<BlockItem> SHORT_RANGE_MAGNET_CHEST = ITEMS.registerSimpleBlockItem(TecBlocks.SHORT_RANGE_MAGNET_CHEST);
    public static final DeferredItem<BlockItem> AUTO_CRAFTER = ITEMS.registerSimpleBlockItem(TecBlocks.AUTO_CRAFTER);
    public static final DeferredItem<BlockItem> CHUNK_LOADER = ITEMS.registerSimpleBlockItem(TecBlocks.CHUNK_LOADER);
    public static final DeferredItem<BlockItem> MOB_DATA_BANK = ITEMS.registerSimpleBlockItem(TecBlocks.MOB_DATA_BANK);
    public static final DeferredItem<BlockItem> STORAGE_TERMINAL = ITEMS.registerSimpleBlockItem(TecBlocks.STORAGE_TERMINAL);
    public static final DeferredItem<BlockItem> STORAGE_CABLE = ITEMS.registerSimpleBlockItem(TecBlocks.STORAGE_CABLE);
    public static final DeferredItem<BlockItem> STOCK_SENSOR = ITEMS.registerSimpleBlockItem(TecBlocks.STOCK_SENSOR);
    public static final DeferredItem<BlockItem> SIGNAL_DISPLAY = ITEMS.registerSimpleBlockItem(TecBlocks.SIGNAL_DISPLAY);
    public static final DeferredItem<BlockItem> QUARRY = ITEMS.registerSimpleBlockItem(TecBlocks.QUARRY);
    public static final DeferredItem<BlockItem> LARGE_QUARRY = ITEMS.registerSimpleBlockItem(TecBlocks.LARGE_QUARRY);
    public static final DeferredItem<BlockItem> BLOCK_BREAKER = ITEMS.registerSimpleBlockItem(TecBlocks.BLOCK_BREAKER);
    public static final DeferredItem<BlockItem> BLOCK_PLACER = ITEMS.registerSimpleBlockItem(TecBlocks.BLOCK_PLACER);
    public static final DeferredItem<BlockItem> COORDINATE_TRANSPORTER = ITEMS.registerSimpleBlockItem(TecBlocks.COORDINATE_TRANSPORTER);
    public static final DeferredItem<BlockItem> BULKHEAD_NODE = ITEMS.registerSimpleBlockItem(TecBlocks.BULKHEAD_NODE);
    public static final DeferredItem<BlockItem> POWER_METER = ITEMS.registerSimpleBlockItem(TecBlocks.POWER_METER);
    public static final DeferredItem<BlockItem> MONITOR_SCREEN = ITEMS.registerSimpleBlockItem(TecBlocks.MONITOR_SCREEN);
    public static final DeferredItem<BlockItem> MONITOR_CONTROLLER = ITEMS.registerSimpleBlockItem(TecBlocks.MONITOR_CONTROLLER);
    public static final DeferredItem<BlockItem> AUDIO_CABLE = ITEMS.registerSimpleBlockItem(TecBlocks.AUDIO_CABLE);
    public static final DeferredItem<dev.nooktech.conveyor.ConveyorBeltItem> CONVEYOR_BELT = ITEMS.registerItem("conveyor_belt",
            p -> new dev.nooktech.conveyor.ConveyorBeltItem(TecBlocks.CONVEYOR_BELT.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> LOADING_ARM = ITEMS.registerSimpleBlockItem(TecBlocks.LOADING_ARM);
    public static final DeferredItem<dev.nooktech.conveyor.SortingTunnelItem> SORTING_TUNNEL = ITEMS.registerItem("sorting_tunnel",
            p -> new dev.nooktech.conveyor.SortingTunnelItem(TecBlocks.SORTING_TUNNEL.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<dev.nooktech.conveyor.SortingTunnelItem> PRECISION_SORTING_TUNNEL = ITEMS.registerItem("precision_sorting_tunnel",
            p -> new dev.nooktech.conveyor.SortingTunnelItem(TecBlocks.PRECISION_SORTING_TUNNEL.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<dev.nooktech.conveyor.SortingTunnelItem> SPLITTER_TUNNEL = ITEMS.registerItem("splitter_tunnel",
            p -> new dev.nooktech.conveyor.SortingTunnelItem(TecBlocks.SPLITTER_TUNNEL.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<dev.nooktech.conveyor.SortingTunnelItem> PRECISION_SPLITTER_TUNNEL = ITEMS.registerItem("precision_splitter_tunnel",
            p -> new dev.nooktech.conveyor.SortingTunnelItem(TecBlocks.PRECISION_SPLITTER_TUNNEL.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> CONVEYOR_TRESTLE = ITEMS.registerSimpleBlockItem(TecBlocks.CONVEYOR_TRESTLE);
    public static final DeferredItem<BlockItem> SHAFT = ITEMS.registerSimpleBlockItem(TecBlocks.SHAFT);
    public static final DeferredItem<BlockItem> BEVEL_GEARBOX = ITEMS.registerSimpleBlockItem(TecBlocks.BEVEL_GEARBOX);
    public static final DeferredItem<BlockItem> CLUTCH = ITEMS.registerSimpleBlockItem(TecBlocks.CLUTCH);
    public static final DeferredItem<BlockItem> REVERSING_GEAR = ITEMS.registerSimpleBlockItem(TecBlocks.REVERSING_GEAR);
    public static final DeferredItem<BlockItem> HOBSON_JOINT = ITEMS.registerSimpleBlockItem(TecBlocks.HOBSON_JOINT);
    public static final DeferredItem<dev.nooktech.wire.UtilityPoleItem> UTILITY_POLE = ITEMS.registerItem("utility_pole",
            p -> new dev.nooktech.wire.UtilityPoleItem(TecBlocks.UTILITY_POLE.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<WireCoilItem> WIRE_COIL = ITEMS.registerItem("wire_coil", WireCoilItem::new);
    public static final DeferredItem<BlockItem> ZIPLINE_ANCHOR = ITEMS.registerItem("zipline_anchor",
            p -> new BlockItem(TecBlocks.ZIPLINE_ANCHOR.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<ZiplineCableItem> ZIPLINE_CABLE = ITEMS.registerItem("zipline_cable", ZiplineCableItem::new);
    public static final DeferredItem<ZiplineHandleItem> ZIPLINE_HANDLE = ITEMS.registerItem("zipline_handle", ZiplineHandleItem::new,
            p -> p.stacksTo(1));
    public static final DeferredItem<BlockItem> ROPEWAY_STATION = ITEMS.registerItem("ropeway_station",
            p -> new BlockItem(TecBlocks.ROPEWAY_STATION.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> ROPEWAY_TOWER = ITEMS.registerSimpleBlockItem(TecBlocks.ROPEWAY_TOWER);
    public static final DeferredItem<BlockItem> ROPEWAY_PIER = ITEMS.registerSimpleBlockItem(TecBlocks.ROPEWAY_PIER);
    public static final DeferredItem<dev.nooktech.ropeway.GondolaItem> GONDOLA = ITEMS.registerItem("gondola", dev.nooktech.ropeway.GondolaItem::new,
            p -> p.stacksTo(16));
    /** The Hand Truck (台車): set down where used, pushed ahead, a block loaded on it with all it holds (dev.nooktech.cart). */
    public static final DeferredItem<dev.nooktech.cart.HandTruckItem> HAND_TRUCK = ITEMS.registerItem("hand_truck", dev.nooktech.cart.HandTruckItem::new,
            p -> p.stacksTo(1));

    // ---- packing (dev.nooktech.packing) ----
    /** The Packing Wrap (梱包材): kraft paper and steel strapping that packs a Nookworks Storage Barrel whole, used up. */
    public static final DeferredItem<dev.nooktech.packing.PackingWrapItem> PACKING_WRAP = ITEMS.registerItem("packing_wrap",
            dev.nooktech.packing.PackingWrapItem::new);
    /** A Storage Barrel packed whole, everything in it: set down, the barrel again. */
    public static final DeferredItem<dev.nooktech.packing.PackedBarrelItem> PACKED_STORAGE_BARREL = ITEMS.registerItem("packed_storage_barrel",
            p -> new dev.nooktech.packing.PackedBarrelItem(TecBlocks.PACKED_STORAGE_BARREL.get(), p), p -> p.stacksTo(1));
    /** A Cargo Bale (貨物ベール): one kind of item, up to eight stacks, baled by a Ropeway Station with a Baler beside it. */
    public static final DeferredItem<dev.nooktech.packing.BaleItem> BALE = ITEMS.registerItem("bale", dev.nooktech.packing.BaleItem::new,
            p -> p.stacksTo(1));

    // ---- power ----
    public static final DeferredItem<net.minecraft.world.item.BlockItem> SOLAR_TROUGH = ITEMS.registerSimpleBlockItem(TecBlocks.SOLAR_TROUGH);
    public static final DeferredItem<BatteryItem> BATTERY = ITEMS.registerItem("battery",
            p -> new BatteryItem(TecBlocks.BATTERY.get(), p, BatteryBlockEntity.CAPACITY), p -> p.useBlockDescriptionPrefix().stacksTo(1));
    public static final DeferredItem<BatteryItem> LARGE_BATTERY = ITEMS.registerItem("large_battery",
            p -> new BatteryItem(TecBlocks.LARGE_BATTERY.get(), p, BatteryBlockEntity.LARGE_CAPACITY), p -> p.useBlockDescriptionPrefix().stacksTo(1));

    // ---- materials ----
    /** Graphite: a block of coal baked sealed from the air in Nookworks' Sealed Retort; the graphite electrode is made of it. */
    public static final DeferredItem<Item> GRAPHITE = ITEMS.registerSimpleItem("graphite");
    /** Wire drawn from an ingot in the Wire Drawer: copper's is made into Wire Coils, iron's twisted with string into Zipline Cables. */
    public static final DeferredItem<Item> COPPER_WIRE = ITEMS.registerSimpleItem("copper_wire");
    public static final DeferredItem<Item> IRON_WIRE = ITEMS.registerSimpleItem("iron_wire");

    // ---- the steelworks' machines and the steel decoration ----
    public static final DeferredItem<BlockItem> COKE_OVEN = ITEMS.registerSimpleBlockItem(TecBlocks.COKE_OVEN);
    public static final DeferredItem<BlockItem> BLAST_FURNACE = ITEMS.registerSimpleBlockItem(TecBlocks.BLAST_FURNACE);
    public static final DeferredItem<BlockItem> COKE_PUSHER = ITEMS.registerSimpleBlockItem(TecBlocks.COKE_PUSHER);
    public static final DeferredItem<BlockItem> IRON_TAP = ITEMS.registerSimpleBlockItem(TecBlocks.IRON_TAP);
    public static final DeferredItem<BlockItem> SLAG_NOTCH = ITEMS.registerSimpleBlockItem(TecBlocks.SLAG_NOTCH);
    public static final DeferredItem<BlockItem> SINTER_MACHINE = ITEMS.registerSimpleBlockItem(TecBlocks.SINTER_MACHINE);
    public static final DeferredItem<BlockItem> LIME_KILN = ITEMS.registerSimpleBlockItem(TecBlocks.LIME_KILN);
    public static final DeferredItem<BlockItem> CONVERTER = ITEMS.registerSimpleBlockItem(TecBlocks.CONVERTER);
    public static final DeferredItem<BlockItem> ARC_FURNACE = ITEMS.registerSimpleBlockItem(TecBlocks.ARC_FURNACE);
    public static final DeferredItem<BlockItem> DESULFURIZER = ITEMS.registerSimpleBlockItem(TecBlocks.DESULFURIZER);
    public static final DeferredItem<BlockItem> TAR_STILL = ITEMS.registerSimpleBlockItem(TecBlocks.TAR_STILL);
    public static final DeferredItem<BlockItem> DYE_WORKS = ITEMS.registerSimpleBlockItem(TecBlocks.DYE_WORKS);
    public static final DeferredItem<BlockItem> STEEL_BLOCK = ITEMS.registerSimpleBlockItem(TecBlocks.STEEL_BLOCK);
    public static final DeferredItem<BlockItem> H_BEAM = ITEMS.registerSimpleBlockItem(TecBlocks.H_BEAM);
    public static final DeferredItem<BlockItem> PRIMED_H_BEAM = ITEMS.registerSimpleBlockItem(TecBlocks.PRIMED_H_BEAM);
    /** The Steel Brace: used on a brace it carries its line on, and crosses it once it is met at both ends. */
    public static final DeferredItem<dev.nooktech.deco.SteelBraceItem> STEEL_BRACE = ITEMS.registerItem("steel_brace",
            p -> new dev.nooktech.deco.SteelBraceItem(TecBlocks.STEEL_BRACE.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> CATWALK = ITEMS.registerSimpleBlockItem(TecBlocks.CATWALK);
    /** Steel Stairs: used on a stair they carry its flight on, up, down or beside it. */
    public static final DeferredItem<dev.nooktech.deco.SteelStairsItem> STEEL_STAIRS = ITEMS.registerItem("steel_stairs",
            p -> new dev.nooktech.deco.SteelStairsItem(TecBlocks.STEEL_STAIRS.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> STEEL_LADDER = ITEMS.registerSimpleBlockItem(TecBlocks.STEEL_LADDER);
    /** The Large Experience Tank: its item says what it still holds (a tank broken keeps it). */
    public static final DeferredItem<dev.nooktech.tank.LargeExperienceTankItem> LARGE_EXPERIENCE_TANK = ITEMS.registerItem("large_experience_tank",
            p -> new dev.nooktech.tank.LargeExperienceTankItem(TecBlocks.LARGE_EXPERIENCE_TANK.get(), p), p -> p.useBlockDescriptionPrefix());
    // ---- the lava line (dev.nooktech.lava)
    public static final DeferredItem<BlockItem> LAVA_PIPE = ITEMS.registerSimpleBlockItem(TecBlocks.LAVA_PIPE);
    public static final DeferredItem<dev.nooktech.lava.LavaTankItem> LAVA_TANK = ITEMS.registerItem("lava_tank",
            p -> new dev.nooktech.lava.LavaTankItem(TecBlocks.LAVA_TANK.get(), p), p -> p.useBlockDescriptionPrefix());

    // ---- steelmaking (dev.nooktech.steel): what the Coke Oven, the Blast Furnace, the Sinter Machine, the Converter and
    // the Arc Furnace make and take ----
    /** Coal baked in the Coke Oven, its tar and its sulfur driven off: the Blast Furnace's fuel and carbon, and a fuel. */
    public static final DeferredItem<Item> COKE = ITEMS.registerSimpleItem("coke");
    /** What the Blast Furnace runs out: iron with a few hundredths of carbon in it, too brittle to work until the Converter. */
    public static final DeferredItem<Item> PIG_IRON = ITEMS.registerSimpleItem("pig_iron");
    /** The rock and lime the Blast Furnace and the steel furnaces skim off the metal; ground into cement, as it is. */
    public static final DeferredItem<Item> SLAG = ITEMS.registerSimpleItem("slag");
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.registerSimpleItem("steel_ingot");
    public static final DeferredItem<Item> STEEL_NUGGET = ITEMS.registerSimpleItem("steel_nugget");
    /** An iron ingot, raw iron or iron ore ground fine in Nookworks' Crusher (#c:dusts/iron fills its map's entries). */
    public static final DeferredItem<Item> IRON_DUST = ITEMS.registerSimpleItem("iron_dust");
    /** Calcium carbonate: calcite or dripstone ground in the Crusher, or what the Sifter leaves of crude salt besides salt. */
    public static final DeferredItem<Item> LIMESTONE_POWDER = ITEMS.registerSimpleItem("limestone_powder");
    /** Limestone powder pressed in the Compressor into a lump the Blast Furnace's gas goes round, its flux. */
    public static final DeferredItem<Item> LIMESTONE_LUMP = ITEMS.registerSimpleItem("limestone_lump");
    /**
     * A lump burnt in the Lime Kiln, its carbon dioxide driven off: quicklime, slaked in water in Nookworks' Stirring
     * Tank and carbonated there by the kiln's gas into calcite again (steel.KilnGas).
     */
    public static final DeferredItem<Item> QUICKLIME = ITEMS.registerSimpleItem("quicklime");
    /** Iron dust and limestone powder baked into a porous cake in the Sinter Machine: the Blast Furnace's better charge. */
    public static final DeferredItem<Item> SINTER = ITEMS.registerSimpleItem("sinter");
    // what Nookworks' Crusher and Compressor make of the steelworks' things (DECISIONS, "0.3.0's content"), each with a use
    /** Slag ground in the Crusher: a fertilizer used as bone meal is, by hand or from a dispenser. */
    public static final DeferredItem<dev.nooktech.steel.SlagPowderItem> SLAG_POWDER = ITEMS.registerItem("slag_powder",
            dev.nooktech.steel.SlagPowderItem::new, p -> p.dispensed(net.minecraft.core.dispenser.DispenseBehaviorIds.BONE_MEAL));
    /** Coke ground in the Crusher: the Sinter Machine's fuel, a third Sinter a batch with one. */
    public static final DeferredItem<Item> COKE_BREEZE = ITEMS.registerSimpleItem("coke_breeze");
    /** Coal ground in the Crusher, pressed into Briquettes in the Compressor. */
    public static final DeferredItem<Item> COAL_DUST = ITEMS.registerSimpleItem("coal_dust");
    /** Iron Dust pressed in the Compressor: a Blast Furnace charge as fast as Sinter, still taking its flux as ore does. */
    public static final DeferredItem<Item> IRON_PELLETS = ITEMS.registerSimpleItem("iron_pellets");
    /** Coal Dust pressed in the Compressor: a fuel burning half as long again as coal. */
    public static final DeferredItem<Item> BRIQUETTE = ITEMS.registerSimpleItem("briquette");
    // ---- steel quenched (dev.nooktech.quench) ----
    /** A Steel Ingot out of the fire, one at a time: too hot to hold, quenched in brine within half a minute. */
    public static final DeferredItem<dev.nooktech.quench.RedHotSteelItem> RED_HOT_STEEL_INGOT = ITEMS.registerItem("red_hot_steel_ingot",
            dev.nooktech.quench.RedHotSteelItem::new, p -> p.stacksTo(1).dispensed(TecDispensing.RED_HOT_STEEL_INGOT));
    /** Quenched in brine: what the later machines' hardest parts are made of. */
    public static final DeferredItem<Item> HARDENED_STEEL = ITEMS.registerSimpleItem("hardened_steel");
    // ---- the end-game parts (DECISIONS, "End-game parts, 0.3.0"): made with the add-on's own machines, no new machine ----
    /** A Steel Ingot drawn in the Wire Drawer, as copper and iron are: four to an ingot. */
    public static final DeferredItem<Item> STEEL_WIRE = ITEMS.registerSimpleItem("steel_wire");
    /** Steel Wire cut by hand into the balls a bearing rolls on. */
    public static final DeferredItem<Item> STEEL_BALLS = ITEMS.registerSimpleItem("steel_balls");
    /** Hardened Steel turned into a bearing's rings, its inner and outer race. */
    public static final DeferredItem<Item> BEARING_RACES = ITEMS.registerSimpleItem("bearing_races");
    /** Two races, steel balls between them, Graphite for the lubricant: what a fast shaft turns in. */
    public static final DeferredItem<Item> PRECISION_BEARING = ITEMS.registerSimpleItem("precision_bearing");
    /** Nine Hardened Steel pressed in Nookworks' Compressor under a netherite or velarium speed gear (machine.Renewables). */
    public static final DeferredItem<Item> FORGED_ROTOR = ITEMS.registerSimpleItem("forged_rotor");
    /** The Armature: a Hardened Steel core wound in copper wire, its shaft on two Precision Bearings - a motor's wound rotor. */
    public static final DeferredItem<Item> ARMATURE = ITEMS.registerSimpleItem("armature");
    /** Iron Dust bound with Pitch on Nookworks' Fine Paper: what the Mob Data Bank records on. */
    public static final DeferredItem<Item> MAGNETIC_TAPE = ITEMS.registerSimpleItem("magnetic_tape");
    // ---- what the Quarry's drops are set with (dev.nooktech.quarry): a unit in its Add-on tab, in place of enchanted books ----
    /** Steel Wire set with a diamond's grit by hand, the grit loose on it until it is plated. */
    public static final DeferredItem<Item> UNPLATED_DIAMOND_WIRE = ITEMS.registerSimpleItem("unplated_diamond_wire");
    /** The grit plated fast in Nookworks' Electrolytic Cell (electrolysis.json): a wire that saws stone. */
    public static final DeferredItem<Item> DIAMOND_WIRE = ITEMS.registerSimpleItem("diamond_wire");
    /** Fitted in a Quarry, it cuts blocks out whole: their drops with Silk Touch. */
    public static final DeferredItem<Item> CUTTING_UNIT = ITEMS.registerSimpleItem("cutting_unit", p -> p.stacksTo(1));
    /** Fitted in a Quarry, it dresses the ore it digs: drops with Fortune V. */
    public static final DeferredItem<Item> ORE_DRESSING_UNIT = ITEMS.registerSimpleItem("ore_dressing_unit", p -> p.stacksTo(1));
    // what the Centrifuge spins out (dev.nooktech.centrifuge): velarium built up from slag and Nookworks' crushed gravels,
    // nine to Nookworks' Velarium Nugget
    public static final DeferredItem<Item> VELARIUM_DUST = ITEMS.registerSimpleItem("velarium_dust");
    /** Glass melted clean from quartz in Nookworks' Sealed Retort, the Reinforced Mob Bottle's (dev.nooktech.glass). */
    public static final DeferredItem<BlockItem> FINE_GLASS = ITEMS.registerSimpleBlockItem(TecBlocks.FINE_GLASS);
    public static final DeferredItem<BlockItem> FINE_GLASS_PANE = ITEMS.registerSimpleBlockItem(TecBlocks.FINE_GLASS_PANE);
    /** The Heavy Hammer's weight, under its head (dev.nooktech.tool.HeavyHammer). */
    public static final DeferredItem<Item> WEIGHTED_CORE = ITEMS.registerSimpleItem("weighted_core", p -> p.fireResistant());
    public static final DeferredItem<BlockItem> TEMPERED_VELARIUM_BLOCK = ITEMS.registerSimpleBlockItem(TecBlocks.TEMPERED_VELARIUM_BLOCK,
            p -> p.fireResistant());
    public static final DeferredItem<Item> HEAVY_HAMMER = ITEMS.registerItem("heavy_hammer", Item::new,
            dev.nooktech.tool.HeavyHammer::properties);
    /**
     * Nookworks' Machine Chassis built again of steel: the add-on's machines' frame. Set down as a block, as Nookworks'
     * is (TecBlocks#REINFORCED_MACHINE_CHASSIS; the item was a plain one before 2026-11-08, its id kept, so what a world
     * held of it is the block's item now, and every recipe taking it takes it still).
     */
    public static final DeferredItem<BlockItem> REINFORCED_MACHINE_CHASSIS = ITEMS.registerSimpleBlockItem(TecBlocks.REINFORCED_MACHINE_CHASSIS);

    // ---- coal tar (dev.nooktech.tar) ----
    /** What is left of coal tar distilled, black and hard when cold: baked in the Sealed Retort it gives graphite. */
    public static final DeferredItem<Item> PITCH = ITEMS.registerSimpleItem("pitch");

    // ---- electrodes, for Nookworks' Electrolytic Cell (upgrade.Electrode): their durability is their life, worn out by
    // design - two are not combined into one at a grindstone or in the grid (nor at an anvil: UpgradeEvents), and
    // Nookworks' Repair Box leaves them be (#nookworks:not_repairable) ----
    public static final DeferredItem<Item> IRON_ELECTRODE = ITEMS.registerItem("iron_electrode", Item::new,
            p -> p.durability(64).setNoCombineRepair());
    public static final DeferredItem<Item> GRAPHITE_ELECTRODE = ITEMS.registerItem("graphite_electrode", Item::new,
            p -> p.durability(512).setNoCombineRepair());
    public static final DeferredItem<Item> DIAMOND_ELECTRODE = ITEMS.registerItem("diamond_electrode", Item::new,
            p -> p.durability(4096).setNoCombineRepair());
    public static final DeferredItem<Item> VELARIUM_ELECTRODE = ITEMS.registerItem("velarium_electrode", Item::new,
            p -> p.stacksTo(1).fireResistant());

    private TecItems() {}
}

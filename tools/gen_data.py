"""Nook Technology's data: loot tables, recipes and their recipe-book unlocks, the advancement tab, block tags (what
mines them, and #minecraft:blocks_motion), and what it adds to Nookworks' own maps and tags (graphite in the Sealed
Retort's map; the electrodes in #nookworks:not_repairable; its metal things in the Recycler's map and
#nookworks:recyclable), merged with Nookworks' as datapacks merge them; and its own machines' maps (the speed gears, the
electrodes, the Wire Drawer's nooktech:wire_drawing).

Recipes ask for Nookworks' parts (its Machine Chassis, Copper Pipe, Sifter, caustic soda) and for common tags where a
material has one, as Nookworks' own recipes do, so another mod's brass or zinc works; its machines are written in
Nookworks' grammar (the station on top, the chassis in the middle flanked by iron - copper for electric heat - and
redstone below). A recipe, its unlock and an advancement of a part's things carry that part's condition (nooktech:part,
PARTS as TecParts has them), so a part switched off in nooktech-startup.toml is made by nothing and earns nothing; and,
as Nookworks' own do, a nookworks:feature condition for each of Nookworks' parts it needs (NEEDS, and every item of a
Nookworks part it names, by Nookworks' features.json), so a part a pack or a world leaves out of Nookworks takes with it
what is made of it or works only by it. Since Nookworks 1.3 a part takes with it, too, what nothing reaches any more
without it (its part graph): so a recipe carries a nookworks:available condition naming the things of Nookworks' it cannot
be made without - those it takes, and those under the add-on's own things it takes, followed down through what makes each
(UNDER: the Machine Chassis under the Reinforced Machine Chassis, and so under every machine built on it) - an
advancement asking only for things of Nookworks' one with "any" naming them, as Nookworks' own do, and one of the add-on's
things one naming what is under it. UNDER is written for the game too (src/main/resources/nooktech/made_of.json), so the
creative tab and JEI hide what can no longer be made (dev.nooktech.TecParts).

Run from the mod folder:  python tools/gen_data.py
"""
import json
import zipfile
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
DATA = MOD / "src/main/resources/data"
NS = "nooktech"
# the Nookworks release the add-on is built against (build.gradle): its features.json says which of its things each of
# its parts holds, and what a part or a thing needs on besides (its "_needs")
# 0.4.0 needs Nookworks 1.5 (liquid methanol, NEEDS 19, and the rest): its published jar (build.gradle)
NOOKWORKS_JAR = MOD / "libs/nookworks-1.17.0.jar"  # the published jar the add-on is built against (build.gradle)

# blocks that drop themselves, keeping what Nookworks' machines keep (their power, their liquids)
KEEPS_ENERGY = ("solar_trough", "electric_sifter", "fishing_machine", "auto_brewer", "enchanter", "enchantment_extractor", "wire_drawer", "pumpkin_carver", "woodcutter", "powered_smithing_table", "powered_loom", "tape_deck", "centrifuge", "auto_crafter", "chunk_loader", "quarry", "large_quarry",
                "block_breaker", "block_placer", "power_meter", "battery", "sinter_machine", "lime_kiln", "converter", "arc_furnace",
                "tar_still", "dye_works", "monitor_controller", "storage_terminal", "coordinate_transporter", "bulkhead_node")
# what keeps a liquid: the Coke Oven its tar (it drops itself, keeping it, though it holds no power); the Centrifuge its
# vegetable oil; the Large Experience Tank its experience (so, as Nookworks' own tanks, it is no Recycler's: recycled
# full, what it held was lost); the Dye Works its benzene; the Arc Furnace the lava it melted out of stone (2026-12-26)
KEEPS_FLUIDS = ("enchanter", "enchantment_extractor", "tar_still", "dye_works", "coke_oven", "centrifuge", "large_experience_tank",
                "coordinate_transporter", "arc_furnace", "lava_tank")
# what keeps its water in its item as those keep theirs, one to a stack while it holds some, but is no keeper and stays a
# Recycler's: the Auto Brewer, whose water is to be had anywhere (the self-check of 2026-11-28: broken, it poured it away)
KEEPS_WATER = ("auto_brewer",)
# keepers, as Nookworks' (its ModBlocks.keeperProperties): what they hold is never lost - they drop to a bare hand and no
# explosion breaks them, so their loot has no explosion's chance in it either (Nookworks' retort.json, generator.json):
# the machines keeping a liquid (Nookworks' rule), and the batteries, whose worth is the charge their item keeps; the
# Large Quarry, whose item keeps what it dug and held for want of room (TecComponents.LARGE_QUARRY_HELD)
KEEPERS = KEEPS_FLUIDS + ("battery", "large_battery", "mob_data_bank", "large_quarry", "bulkhead_node")
# what no tool mines: the Bulkhead Node, taken up by the Nookworks Wrench's Recover mode alone (the user, 2026-12-10:
# 「レンチの回収モードじゃないと回収できないようにして」)
UNMINED = ("bulkhead_node",)
# what else a block's item keeps of it (its own components, written in its block entity's collectImplicitComponents): the
# Enchanter's seed, so the level it shows is not drawn again by breaking it and setting it down
KEEPS_OWN = {"enchanter": ("nooktech:enchantment_seed",), "blast_furnace": ("nooktech:flux_left",),
             # the name an anvil gave it, as a vanilla chest keeps its own
             "short_range_magnet_chest": ("minecraft:custom_name",),
             # its book, redstone map and the time it last had power (TecComponents.MOB_DATA): a keeper, as a hard disk
             "mob_data_bank": ("nooktech:mob_data",),
             # the Velarium Dust and Limestone Powder it has built up toward the next whole one, as its power and oil are kept
             "centrifuge": ("nooktech:velarium_dust_sixths", "nooktech:limestone_progress"),
             # what its gunpowder and iron still serve, as its benzene and methanol are kept (Nookworks' held fluids)
             "dye_works": ("nooktech:gunpowder_left", "nooktech:iron_left"),
             # what it dug and held for want of room: dropped, a full store was two thousand stacks on the ground at once
             "large_quarry": ("nooktech:large_quarry_held",)}
# what goes by the name its item was given at an anvil, over its screen, and has it on its item again when broken (Nookworks'
# block.entity.Named, after its 1.13; the user, 2026-12-14): every machine, and the belts' tunnels and the Stock Sensor, which
# have a screen. Not the Long Hopper, whose line is a plain pipe until the Wrench makes an intake or an outlet of it. The Baler's
# name is kept with its power (BalerBlockEntity#keepOnItem), the Magnet Chest's above
NAMED = ("feeder", "electric_sifter", "fishing_machine", "auto_brewer", "enchanter", "enchantment_extractor", "wire_drawer", "pumpkin_carver",
         "woodcutter", "powered_smithing_table", "powered_loom", "tape_deck", "centrifuge", "auto_crafter", "chunk_loader", "quarry", "large_quarry",
         "block_breaker", "block_placer", "power_meter", "battery", "large_battery", "sinter_machine", "lime_kiln", "converter", "arc_furnace",
         "tar_still", "dye_works", "monitor_controller", "storage_terminal", "coordinate_transporter", "coke_oven", "blast_furnace", "desulfurizer",
         "ropeway_station", "sorting_tunnel", "precision_sorting_tunnel", "splitter_tunnel", "precision_splitter_tunnel", "stock_sensor")
# the add-on's things of no part, had whatever is switched off: the tab's root counts them as it does every part's (the
# self-check of 2026-11-28: with only a Reinforced Machine Chassis or a Signal Display, the tab never came)
NO_PART = ("reinforced_machine_chassis", "signal_display")
# each part's things, as dev.nooktech.TecParts lists them; graphite is the electrodes' and the batteries' (their cells'
# carbon), so it is had while either part is on
PARTS = {
    "long_hopper": ("long_hopper",),
    "short_range_magnet_chest": ("short_range_magnet_chest",),
    "electric_sifter": ("electric_sifter",),
    "fishing_machine": ("fishing_machine",),
    "auto_brewer": ("auto_brewer",),
    "enchanter": ("enchanter",),
    "enchantment_extractor": ("enchantment_extractor",),
    "feeder": ("feeder",),
    "wire_drawer": ("wire_drawer", "copper_wire", "iron_wire", "steel_wire"),
    "pumpkin_carver": ("pumpkin_carver",),
    "woodcutter": ("woodcutter",),
    "workstations": ("powered_smithing_table", "powered_loom", "tape_deck"),
    "centrifuge": ("centrifuge", "velarium_dust"),
    "auto_crafter": ("auto_crafter",),
    "chunk_loader": ("chunk_loader",),
    "mob_data_bank": ("mob_data_bank",),
    "fine_glass": ("fine_glass", "fine_glass_pane"),
    "heavy_hammer": ("heavy_hammer", "weighted_core", "tempered_velarium_block"),
    # with the units its drops are set with, and the Diamond Wire one of them is made of (2026-12-20)
    "quarry": ("quarry", "unplated_diamond_wire", "diamond_wire", "cutting_unit", "ore_dressing_unit"),
    # a part of its own (the user, 2026-12-04); made of a Quarry, so its recipe needs the quarry part too
    "large_quarry": ("large_quarry",),
    "block_breaker": ("block_breaker",),
    "block_placer": ("block_placer",),
    "coordinate_transporter": ("coordinate_transporter",),
    "bulkhead": ("bulkhead_node",),
    "power_meter": ("power_meter",),
    "conveyor": ("conveyor_belt", "loading_arm", "conveyor_trestle", "sorting_tunnel", "precision_sorting_tunnel", "splitter_tunnel",
                 "precision_splitter_tunnel"),
    "shafts": ("shaft", "bevel_gearbox", "clutch", "reversing_gear", "hobson_joint"),
    "wiring": ("utility_pole", "wire_coil"),
    "zipline": ("zipline_anchor", "zipline_cable", "zipline_handle"),
    # the Wire Rope (zipline_cable) is the ropeway's cable too: had while either part is on
    "ropeway": ("ropeway_station", "ropeway_pier", "ropeway_tower", "zipline_cable", "gondola"),
    "batteries": ("battery", "large_battery", "graphite"),
    "solar_trough": ("solar_trough",),
    "steelworks": ("graphite", "graphite_electrode", "coke_oven", "coke_pusher", "blast_furnace", "iron_tap", "slag_notch", "sinter_machine", "lime_kiln", "converter", "arc_furnace", "desulfurizer", "steel_block", "h_beam", "primed_h_beam",
                   "steel_brace", "catwalk", "steel_stairs", "steel_ladder", "coke", "pig_iron", "steel_ingot", "steel_nugget", "slag", "iron_dust", "limestone_powder", "limestone_lump", "quicklime",
                   "sinter", "slag_powder", "coke_breeze", "coal_dust", "iron_pellets", "briquette", "red_hot_steel_ingot", "hardened_steel",
                   # the end-game parts (DECISIONS, "End-game parts, 0.3.0"), of steel and Hardened Steel; the Steel Wire is the
                   # Wire Drawer's, as its other wires are
                   "steel_balls", "bearing_races", "precision_bearing", "forged_rotor", "armature", "magnetic_tape",
                   # a steel vessel for liquid experience
                   "large_experience_tank",
                   # the lava line: what carries and keeps the lava the Arc Furnace melts (dev.nooktech.lava)
                   "lava_pipe", "lava_tank",
                   # a hand truck of steel, for a block with all it holds (dev.nooktech.cart)
                   "hand_truck"),
    "monitor": ("monitor_screen", "monitor_controller", "audio_cable"),
    "storage": ("storage_terminal", "storage_cable", "stock_sensor"),
    # a Storage Barrel packed whole, and cargo baled at a Ropeway Station (dev.nooktech.packing)
    "packing": ("packing_wrap", "packed_storage_barrel", "bale"),
    "coal_tar": ("tar_still", "dye_works", "coal_tar_bucket", "coal_tar_bottle", "creosote_oil_bucket", "creosote_oil_bottle", "benzene_bucket",
                 "benzene_bottle", "pitch"),
    "machine_upgrades": ("graphite", "iron_electrode", "graphite_electrode", "diamond_electrode", "velarium_electrode"),
}
# What a thing of the add-on needs of Nookworks' parts besides what its recipe names (those come by themselves, below):
# with one of them switched off - by a pack (nookworks-startup.toml) or a world (the Create World screen) - it is made by
# nothing, earns nothing and is hidden, as Nookworks' own things that need another part are (its features.json _needs).
# dev.nooktech.TecParts.NOOKWORKS_NEEDS is the same; ProgressTests checks the two agree.
NEEDS = {
    # it runs only while a Motor turns it (a Drive Wheel's belt is turned by one too)
    "conveyor_belt": ("motor",),
    # it works only over a belt
    "loading_arm": ("motor",),
    # a length of belt: it sorts only what its run carries
    "sorting_tunnel": ("motor",),
    # either way to it takes a thing of Nookworks' sorting part (Hub Stones and its Item Sorter, or its Precision Sorter),
    # and since Nookworks 1.15 of its redstone part: the Hub Stones are of it, and its part graph finds the Precision Sorter
    # out of reach without it (the CLI team's review of 2026-12-19: each recipe takes one, so neither part was found)
    "precision_sorting_tunnel": ("motor", "sorting", "redstone"),
    "splitter_tunnel": ("motor",),
    "precision_splitter_tunnel": ("motor",),
    # a line of shafts carries a Motor's turning, and nothing else turns it
    "shaft": ("motor",),
    "bevel_gearbox": ("motor",),
    "clutch": ("motor",),
    "reversing_gear": ("motor",),
    "hobson_joint": ("motor",),
    # it works on liquid experience alone, which only that part's things give
    "enchanter": ("liquid_experience",),
    "enchantment_extractor": ("liquid_experience",),
    # caustic soda comes only from the Electrolytic Cell (Nookworks' electrolysis map); the large one is two of them
    "battery": ("electrolytic_cell",),
    "large_battery": ("electrolytic_cell",),
    # graphite is for the electrodes and the batteries' cells, and electrodes fit nothing but the Electrolytic Cell
    "iron_electrode": ("electrolytic_cell",),
    "diamond_electrode": ("electrolytic_cell",),
    # #c:ingots/velarium: only Nookworks' velarium fills it
    "velarium_electrode": ("electrolytic_cell", "velarium"),
    # it melts Nookworks' Scrap, which only its Recycler makes; the lump is pressed in its Compressor, of the same part
    "arc_furnace": ("recycling",),
    "limestone_lump": ("recycling",),
    # pressed out of iron dust and coal dust in the Compressor, as the lump is
    "iron_pellets": ("recycling",),
    "briquette": ("recycling",),
    # it burns the lump, pressed in the Compressor, into quicklime, which only the Stirring Tank turns into calcite
    "lime_kiln": ("recycling", "stirring_tank"),
    "quicklime": ("recycling", "stirring_tank"),
    # pressed out of Hardened Steel in the Compressor, and only under a netherite or velarium Sorter Gear - either, so
    # MACHINE_WAYS leaves neither under it: their part is named here
    "forged_rotor": ("recycling", "sorting"),
    # it holds liquid experience alone, which only that part's things give
    "large_experience_tank": ("liquid_experience",),
    # its dynamo is Nookworks' Motor
    "solar_trough": ("motor",),
    # it sits on Nookworks' Generator, scrubbing its smoke
    "desulfurizer": ("generators",),
    # it works only under Nookworks' Distillation Columns and Condenser, of its distiller part (U1-1: with that off it was
    # still made, and never ran)
    "tar_still": ("distiller",),
    # it works on the Tar Still's benzene and Nookworks' methanol, its Sealed Retort's wood vinegar distilled in its Vacuum
    # Distiller (the user's methanol, NEEDS_FROM_NOOKWORKS.md 19), and on nothing else
    "dye_works": ("distiller", "retort"),
    # its Forged Rotor is pressed only under a netherite or velarium Sorter Gear (Nookworks' sorting part)
    "centrifuge": ("recycling", "sorting"),
    # its Forged Rotor is pressed only under a netherite or velarium Sorter Gear (Nookworks' sorting part); the Large
    # Quarry has the unit in it
    "ore_dressing_unit": ("recycling", "sorting"),
    "large_quarry": ("recycling", "sorting"),
    # Nookworks' Magnet Chest made short-sighted: with its magnets left out, so is this
    "short_range_magnet_chest": ("magnets",),
    # it makes only Nookworks' Velarium Nugget, and none at all with its velarium off (Nookworks' session, 2026-11-03)
    "velarium_dust": ("velarium",),
    # (the Data Bank needs no part of Nookworks': with its spawner control off it serves an Enchanter alone, no Spawner
    # Controller page to show - the user, 2026-11-06, D10-8: it went with that part, and the Enchanter's choice with it)
    # melted with Nookworks' caustic soda, which only its Electrolytic Cell makes
    "fine_glass": ("electrolytic_cell",),
    "fine_glass_pane": ("electrolytic_cell",),
    # of Nookworks' tempered velarium and its Reinforced Rod
    "heavy_hammer": ("velarium",),
    "weighted_core": ("velarium",),
    "tempered_velarium_block": ("velarium",),
    # it packs Nookworks' Storage Barrels and nothing else
    "packing_wrap": ("storage",),
    "packed_storage_barrel": ("storage",),
    # baled only by a Ropeway Station with Nookworks' Baler (its recycling part) beside it
    "bale": ("recycling",),
    # nothing breaks it: only the Nookworks Wrench's Recover mode takes it up, and with Nookworks' wrench part off a node set
    # down stayed for good (the CLI team's review of 2026-12-19)
    "bulkhead_node": ("wrench",),
}
# the recipe book's tab for a recipe, by what it makes (vanilla's category names); misc for the rest. Nookworks' Energy
# Cable and its sorters are redstone, its Wrench equipment, its machines, pipes and drives misc
BOOK = {"long_hopper": "redstone", "sorting_tunnel": "redstone", "precision_sorting_tunnel": "redstone", "splitter_tunnel": "redstone",
        "precision_splitter_tunnel": "redstone", "power_meter": "redstone", "stock_sensor": "redstone", "signal_display": "redstone",
        "utility_pole": "redstone", "wire_coil": "redstone", "zipline_handle": "equipment",
        "steel_block": "building", "h_beam": "building", "primed_h_beam": "building", "steel_brace": "building", "catwalk": "building",
        "steel_stairs": "building", "steel_ladder": "building", "conveyor_trestle": "building", "bulkhead_node": "building", "tempered_velarium_block": "building", "heavy_hammer": "equipment"}
# the folder of a recipe's unlock under advancement/recipes, by its tab, as vanilla's and Nookworks' are
FOLDER = {"building": "building_blocks", "equipment": "tools", "redstone": "redstone", "food": "food", "misc": "misc"}
# the Long Hopper's three blocks - pipe, intake, outlet, one made of another by Nookworks' Wrench - each drop its one item
LONG_HOPPER_BLOCKS = ("long_hopper_intake", "long_hopper_pipe", "long_hopper_outlet")
PLAIN = ("short_range_magnet_chest", "feeder", "conveyor_belt", "loading_arm", "conveyor_trestle", "sorting_tunnel", "precision_sorting_tunnel", "splitter_tunnel",
         "precision_splitter_tunnel", "shaft", "bevel_gearbox", "clutch", "reversing_gear", "hobson_joint", "utility_pole", "steel_block", "h_beam", "primed_h_beam", "catwalk", "steel_stairs", "steel_ladder",
         "tempered_velarium_block", "fine_glass", "fine_glass_pane", "blast_furnace", "coke_pusher", "iron_tap", "slag_notch", "desulfurizer", "monitor_screen", "audio_cable", "storage_cable", "stock_sensor", "signal_display", "mob_data_bank",
         # set down as a block since 2026-11-08, as Nookworks' Machine Chassis is
         "reinforced_machine_chassis",
         # the Lava Pipe: broken, what it held is lost, as a Copper Pipe's
         "lava_pipe")


def nookworks_features():
    with zipfile.ZipFile(NOOKWORKS_JAR) as jar:
        return json.loads(jar.read("nookworks/features.json"))


FEATURES = nookworks_features()
# Nookworks' parts in its own order, the part each of its things is of, and what a part or a thing needs besides
NW_ORDER = [part for part in FEATURES if not part.startswith("_")]
NW_PART_OF = {item: part for part in NW_ORDER for item in FEATURES[part]}
NW_NEEDS = {key: tuple(parts) for key, parts in FEATURES.get("_needs", {}).items() if not key.startswith("_")}


def nookworks_needs(item):
    """The parts of Nookworks {@code item} (an id, or a #tag) needs on to be had: for a thing of Nookworks', its own part
    and what it and its part need (Nookworks' Features.enabled); for one of ours, its NEEDS; for anything else none."""
    found = []

    def need(key):
        for part in NW_NEEDS.get(key, ()):
            if part not in found:
                found.append(part)
                need(part)

    if item in NW_PART_OF:
        found.append(NW_PART_OF[item])
        need(NW_PART_OF[item])
        need(item)
    elif item.startswith(f"{NS}:"):
        found.extend(NEEDS.get(item.split(":")[1], ()))
    return found


def feature(part):
    return {"type": "nookworks:feature", "feature": part}


def features(*items):
    """The nookworks:feature conditions for what {@code items} need of Nookworks, in Nookworks' order."""
    parts = {part for item in items for part in nookworks_needs(item)}
    return [feature(part) for part in NW_ORDER if part in parts]


def available(items, any_=False):
    """Kept while each of Nookworks' {@code items} can be had in the world (or any, with {@code any_}): by its part graph
    since 1.3, so an item whose every way needs a part left out goes too."""
    term = {"type": "nookworks:available", "items": list(dict.fromkeys(items))}
    return term | {"any": True} if any_ else term


def named(data):
    """Every id or #tag string named anywhere in {@code data} (an ingredient, a list of them, an item predicate)."""
    if isinstance(data, str):
        return [data]
    if isinstance(data, dict):
        return [each for value in data.values() for each in named(value)]
    if isinstance(data, (list, tuple)):
        return [each for value in data for each in named(value)]
    return []


# The ways to the add-on's things that no recipe of ours makes: what makes each in play - a machine, and what it takes in
# - as Nookworks' tools/part_graph.py keeps its JAVA list. Any one way gives the thing; a name without a namespace is
# ours. With the recipes, they lead from each thing of ours down to the things of Nookworks' under it (UNDER)
MACHINE_WAYS = {
    "coke": [["coke_oven"]],
    "coal_tar_bucket": [["coke_oven"]],
    "coal_tar_bottle": [["coke_oven"]],
    # raw iron with a Limestone Lump for flux, or sinter, its flux baked in; coke either way
    "pig_iron": [["blast_furnace", "coke", "limestone_lump"], ["blast_furnace", "coke", "sinter"]],
    "sinter": [["sinter_machine", "iron_dust", "limestone_powder"]],
    # the Converter blows pig iron; the Arc Furnace melts Nookworks' Scrap with a Graphite Electrode's arc
    "steel_ingot": [["converter", "pig_iron"], ["arc_furnace", "nookworks:scrap", "graphite_electrode"]],
    "slag": [["blast_furnace", "coke", "limestone_lump"], ["blast_furnace", "coke", "sinter"], ["converter", "pig_iron"],
             ["arc_furnace", "nookworks:scrap", "graphite_electrode"]],
    # ground in Nookworks' Crusher (crushing.json, #nookworks:crushable), or sifted out of its crude salt
    "iron_dust": [["nookworks:crusher"]],
    "limestone_powder": [["nookworks:crusher"], ["nookworks:sifter", "nookworks:crude_salt"], ["electric_sifter", "nookworks:crude_salt"]],
    # pressed in Nookworks' Compressor (Renewables)
    "limestone_lump": [["nookworks:compressor", "limestone_powder"]],
    # a lump burnt in the Lime Kiln (steel.LimeKilnBlockEntity)
    "quicklime": [["lime_kiln", "limestone_lump"]],
    # what Nookworks' Crusher and Compressor make of the steelworks' things (CRUSHING, machine.Renewables)
    "slag_powder": [["nookworks:crusher", "slag"]],
    "coke_breeze": [["nookworks:crusher", "coke"]],
    "coal_dust": [["nookworks:crusher"]],
    "iron_pellets": [["nookworks:compressor", "iron_dust"]],
    "briquette": [["nookworks:compressor", "coal_dust"]],
    # a Steel Ingot heated in a furnace (heating(): Nookworks' recipe types), quenched in brine salted with its Salt
    "red_hot_steel_ingot": [["steel_ingot"]],
    "hardened_steel": [["red_hot_steel_ingot", "nookworks:salt"]],
    # a block of coal, or pitch, in Nookworks' Sealed Retort (retorting.json)
    "graphite": [["nookworks:retort"]],
    # quartz melted with caustic soda and limestone powder in the Sealed Retort (GLASS_RETORTING)
    "fine_glass": [["nookworks:retort", "minecraft:quartz", "nookworks:caustic_soda", "limestone_powder"]],
    "copper_wire": [["wire_drawer"]],
    "iron_wire": [["wire_drawer"]],
    "steel_wire": [["wire_drawer", "#c:ingots/steel"]],
    # its grit plated fast in Nookworks' Electrolytic Cell (electrolysis.json)
    "diamond_wire": [["nookworks:electrolytic_cell", "unplated_diamond_wire"]],
    # nine Hardened Steel pressed in Nookworks' Compressor, only with a netherite or velarium speed gear fitted
    # (machine.Renewables): either gear is a way, so what both share is under it
    "forged_rotor": [["nookworks:compressor", "hardened_steel", "nookworks:netherite_sorter_gear"],
                     ["nookworks:compressor", "hardened_steel", "nookworks:velarium_sorter_gear"]],
    # the still works under Nookworks' tower, two Distillation Columns and a Condenser (TarStillBlockEntity#towerComplete)
    "pitch": [["tar_still", "coal_tar_bucket", "nookworks:distillation_column", "nookworks:condenser"]],
    "creosote_oil_bucket": [["tar_still", "coal_tar_bucket", "nookworks:distillation_column", "nookworks:condenser"]],
    "creosote_oil_bottle": [["tar_still", "coal_tar_bucket", "nookworks:distillation_column", "nookworks:condenser"]],
    "benzene_bucket": [["tar_still", "coal_tar_bucket", "nookworks:distillation_column", "nookworks:condenser"]],
    "benzene_bottle": [["tar_still", "coal_tar_bucket", "nookworks:distillation_column", "nookworks:condenser"]],
    # a Storage Barrel (Nookworks' iron one the first of them, the others its upgrades) packed whole with a Packing Wrap
    "packed_storage_barrel": [["packing_wrap", "nookworks:iron_storage_barrel"]],
    # baled by a Ropeway Station with Nookworks' Baler beside it, tied with Iron Wire, as a gondola takes its cargo
    "bale": [["ropeway_station", "gondola", "nookworks:baler", "iron_wire"]],
    # built up in the Centrifuge from slag or Nookworks' crushed gravels (each the Crusher's)
    "velarium_dust": [["centrifuge", "slag"], ["centrifuge", "nookworks:deepslate_gravel"], ["centrifuge", "nookworks:nether_grit"],
                      ["centrifuge", "nookworks:end_gravel"]],
}
UNDER = {}  # each thing of ours -> the things of Nookworks' it cannot be had without (under())
# each thing of ours -> the parts of the add-on it cannot be had without (part_under()), as clauses: a clause is kept while
# any one of its parts is on (graphite is had with the batteries, the steelworks or the machine upgrades)
PART_UNDER = {}
# what a machine's way to a thing of ours takes of the add-on's parts besides the things it names: the Compressor takes
# a speed gear only with the machine upgrades on (Upgrades), so with them off no Forged Rotor is pressed
WAY_PARTS = {"forged_rotor": ("machine_upgrades",)}


# common tags NeoForge fills with vanilla's own (its tags are not in our jars to read): Fine Glass joins the glass tags,
# but any glass makes what takes them
FILLED_BY_NEOFORGE = {"#c:glass_blocks", "#c:glass_panes"}


def tag_members(tag):
    """The things of Nookworks' or ours in common tag {@code tag} (Nookworks' brass, our steel), or None for a tag vanilla
    or NeoForge fills - always had. As Nookworks' part graph counts them: another mod's brass is not counted on (a pack
    names such an item in Nookworks' keepItems, and it is kept)."""
    if not tag.startswith("#c:") or tag in FILLED_BY_NEOFORGE:
        return None
    path = f"data/c/tags/item/{tag[3:]}.json"
    with zipfile.ZipFile(NOOKWORKS_JAR) as jar:
        members = json.loads(jar.read(path))["values"] if path in jar.namelist() else []
    own = MOD / "src/main/resources" / path
    if own.exists():
        members = members + json.loads(own.read_text(encoding="utf-8"))["values"]
    members = [member["id"] if isinstance(member, dict) else member for member in members]
    if not members or not all(member.startswith(("nookworks:", f"{NS}:")) for member in members):
        return None
    return members


def made_of(item, known=None):
    """The things of Nookworks' {@code item} (an id or a #tag) cannot be had without: itself, for one of Nookworks'; for one
    of ours what every way to it takes (UNDER, or {@code known} while it is worked out - None while it is not yet); for a
    common tag only Nookworks or we fill, what every member is made of; nothing for what vanilla or another mod gives."""
    known = UNDER if known is None else known
    if item.startswith("#"):
        members = tag_members(item)
        if members is None:
            return set()
        each = [made_of(member, known) for member in members]
        return None if None in each else set.intersection(*each)
    if item.startswith("nookworks:"):
        return {item}
    if item.startswith(f"{NS}:"):
        return known.get(item)
    return set()


def under():
    """UNDER: for each thing of ours, the things of Nookworks' under every way to it - the recipes (MADE) and the machines
    (MACHINE_WAYS) - followed down through the things of ours each way takes, until nothing changes. A thing is had only
    while all of them are; one made several ways needs only what all the ways need (a way round a machine of ours that
    cannot be built, way_round, so leaves none)."""
    ways = {}
    for result, _, takes in MADE.values():
        ways.setdefault(f"{NS}:{result}", []).append(takes)
    for name, each in MACHINE_WAYS.items():
        ways.setdefault(f"{NS}:{name}", []).extend([[item if ":" in item else f"{NS}:{item}" for item in way] for way in each])
    missing = sorted(f"{NS}:{item}" for items in PARTS.values() for item in items if f"{NS}:{item}" not in ways)
    assert not missing, f"no way to {missing}: a recipe, or an entry in MACHINE_WAYS"
    known = {}
    changed = True
    while changed:
        changed = False
        for item, its in ways.items():
            found = None
            for way in its:
                each = [made_of(taken, known) for taken in way]
                if None not in each:
                    needed = set().union(*each)
                    found = needed if found is None else found & needed
            if found is not None and found != known.get(item):
                known[item] = found
                changed = True
    unmade = sorted(set(ways) - set(known))
    assert not unmade, f"no way to {unmade} starts from what is had"
    return known


def nookworks_under(*items):
    """The things of Nookworks' a recipe taking {@code items} cannot be made without: those it names first, in order,
    then those under the rest, sorted."""
    named_ = [item for item in named(list(items)) if item.startswith("nookworks:")]
    rest = set().union(*(made_of(item) for item in named(list(items)))) if items else set()
    return list(dict.fromkeys(named_ + sorted(rest)))


def way_round(machine):
    """The condition of a way round a machine of ours (wire by hand): kept while its part is switched off, or while the
    machine cannot be built, a thing of Nookworks' under it left out (a pack without Nookworks' Machine Chassis has no
    Wire Drawer, and still strings its power lines)."""
    under_it = sorted(UNDER[f"{NS}:{machine}"])
    if not under_it:
        return part_off(machine)
    return {"type": "neoforge:or", "values": [part_off(machine), {"type": "neoforge:not", "value": available(under_it)}]}


def instead_of(recipe_name, part="steelworks"):
    """The condition of a stand-in for recipe {@code recipe_name} (iron for steel): kept while {@code part} is switched
    off, or while that recipe cannot load, a thing of Nookworks' under what it takes left out (a pack without Nookworks'
    Machine Chassis makes no steel, and still builds its Conveyor Trestles of iron). Given once UNDER is known."""
    def term():
        under_it = nookworks_under(*MADE[recipe_name][2])
        if not under_it:
            return part_off(part)
        return {"type": "neoforge:or", "values": [part_off(part), {"type": "neoforge:not", "value": available(under_it)}]}
    return term


def simplest(clauses):
    """{@code clauses} without any that another of them already implies (one naming a part another names alone)."""
    return {clause for clause in clauses if not any(other < clause for other in clauses)}


def part_clauses(item, known):
    """The add-on's parts {@code item} (an id or a #tag) cannot be had without, as clauses: for one of ours what every way
    to it takes ({@code known}, None while it is not worked out yet); for a common tag only Nookworks or we fill, what
    every member needs; nothing for anything else."""
    if item.startswith("#"):
        members = tag_members(item)
        if members is None:
            return set()
        each = [part_clauses(member, known) for member in members]
        return None if None in each else set.intersection(*each)
    if item.startswith(f"{NS}:"):
        return known.get(item)
    return set()


def need_clauses(need):
    """The parts a recipe's own conditions ({@code need}) ask to be on: each nooktech:part named outright."""
    return {frozenset([term["part"]]) for term in need if isinstance(term, dict) and term.get("type") == f"{NS}:part"}


def own_clauses(item):
    """The clause of the part (any of the parts) thing of ours {@code item} is of; none for one of no part."""
    parts = parts_of(item.split(":")[1])
    return {frozenset(parts)} if parts else set()


def part_under():
    """PART_UNDER: for each thing of ours its own part (any of them, where it is of several), and what every way to it
    needs of the add-on's parts - the things each way takes, followed down, and the parts its recipe asks for outright
    (a way round a machine asks for it off: none) - until nothing changes. So the Centrifuge, of Hardened Steel and a
    Forged Rotor, goes with the steelworks and the machine upgrades; the Wire Coil, made either way, with neither."""
    ways = {}
    for _, data, takes, _, need in PENDING:
        result = f"{NS}:{data['result']['id'].split(':')[1]}"
        ways.setdefault(result, []).append((takes, need_clauses(need)))
    for name, each in MACHINE_WAYS.items():
        extra = {frozenset([part]) for part in WAY_PARTS.get(name, ())}
        ways.setdefault(f"{NS}:{name}", []).extend(([item if ":" in item else f"{NS}:{item}" for item in way], extra) for way in each)
    known = {}
    changed = True
    while changed:
        changed = False
        for item, its in ways.items():
            found = None
            for takes, extra in its:
                each = [part_clauses(taken, known) for taken in named(takes)]
                if None not in each:
                    needed = set().union(extra, *each)
                    found = needed if found is None else found & needed
            if found is not None:
                found = simplest(found | own_clauses(item))
                if found != known.get(item):
                    known[item] = found
                    changed = True
    return known


def part_terms(takes, have):
    """The nooktech:part conditions a recipe taking {@code takes} needs beyond the clauses it already carries
    ({@code have}): what is under the things of ours it takes, and what they are of."""
    needed = set().union(*(part_clauses(taken, PART_UNDER) or set() for taken in named(takes))) if takes else set()
    return [conditions(*sorted(clause))[0] for clause in sorted(simplest(needed), key=sorted) if not any(other <= clause for other in have)]


def write_part_under():
    """PART_UNDER for the game (dev.nooktech.TecParts.partsUnder): each thing of ours with a part of the add-on under it
    besides its own - the creative tab and JEI hide it while every part of such a clause is off."""
    table = {}
    for item in sorted(PART_UNDER):
        clauses = sorted((sorted(clause) for clause in PART_UNDER[item] - own_clauses(item)), key=lambda c: (len(c), c))
        if clauses:
            table[item] = clauses
    write(MOD / "src/main/resources/nooktech/part_under.json", table)


def write_made_of():
    """UNDER for the game (dev.nooktech.TecParts.madeOf): each thing of ours with anything of Nookworks' under it."""
    write(MOD / "src/main/resources/nooktech/made_of.json", {item: sorted(UNDER[item]) for item in sorted(UNDER) if UNDER[item]})


def part_on(part):
    return {"type": f"{NS}:part", "part": part}


def part_off(part):
    """A condition kept while {@code part} is switched off: a way round a machine a pack has left out."""
    return {"type": "neoforge:not", "value": part_on(part)}


def conditions(*parts):
    """The neoforge:conditions that keep a file while any of {@code parts} is on."""
    terms = [part_on(part) for part in parts]
    return [terms[0]] if len(terms) == 1 else [{"type": "neoforge:or", "values": terms}]


def parts_of(name):
    return tuple(part for part, items in PARTS.items() if name in items)


WRITTEN = set()


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")
    WRITTEN.add(path.resolve())


def loot(name, keep=(), only_lower=False, state=None, item=None, again=None):
    """Block {@code name}'s drops: its item, or {@code item}; {@code again} in the state that holds two (a Steel Brace's X)."""
    entry = {"type": "minecraft:item", "name": f"{NS}:{item or name}"}
    keep = tuple(keep) + (("minecraft:custom_name",) if name in NAMED else ())
    if keep:
        entry["modifier"] = {"type": "minecraft:copy_components", "source": "block_entity", "include": list(keep)}
    terms = [] if name in KEEPERS else [{"type": "minecraft:survives_explosion"}]
    if only_lower or state:
        terms.append({"type": "minecraft:match_block", "blocks": f"{NS}:{name}", "state": state or {"half": "lower"}})
    pool = {"bonus_rolls": 0.0}
    if terms:
        pool["condition"] = terms[0] if len(terms) == 1 else {"type": "minecraft:all_of", "terms": terms}
    pool |= {"entries": [entry], "rolls": 1}
    pools = [pool]
    if again:
        second = {"type": "minecraft:match_block", "blocks": f"{NS}:{name}", "state": again}
        pools.append({**pool, "condition": {"type": "minecraft:all_of", "terms": terms + [second]} if terms else second})
    write(DATA / NS / "loot_table/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": pools,
                                                              "random_sequence": f"{NS}:blocks/{name}"})


RECIPES = {}  # name -> (the recipe-book tab, its conditions, what unlocks it), for the unlocks
MADE = {}  # name -> (what it makes, how many, what it takes), for the Recycler's map


PENDING = []  # each recipe of ours, written once every one is known (write_recipes)


def recipe(name, data, takes, unlock=None, need=()):
    """Notes recipe {@code name}, to be written (write_recipes) behind what it {@code need}s besides - a condition, or a
    function giving one once UNDER is known (way_round) - and to be unlocked on picking up any of {@code unlock}, or of
    what it {@code takes}."""
    MADE[name] = (data["result"]["id"].split(":")[1], data["result"].get("count", 1), list(takes))
    PENDING.append((name, data, list(takes), unlock, need))


def write_recipes():
    """Writes each recipe noted, behind its part's condition, what it needs besides, a nookworks:feature condition for each
    part of Nookworks it needs (what it makes needs, and what it takes is of) and a nookworks:available condition naming
    the things of Nookworks' it cannot be made without (nookworks_under) - all of them - and notes it for its unlock."""
    for name, data, takes, unlock, need in PENDING:
        result = MADE[name][0]
        parts = parts_of(result)
        terms = (conditions(*parts) if parts else []) + [term() if callable(term) else term for term in need]
        # the add-on's parts under what it takes (PART_UNDER): the Centrifuge's Hardened Steel the steelworks'
        terms += part_terms(takes, need_clauses(need) | ({frozenset(parts)} if parts else set()))
        terms += features(f"{NS}:{result}", *takes)
        if nookworks_under(*takes):
            terms.append(available(nookworks_under(*takes)))
        body = ({"neoforge:conditions": terms} if terms else {}) | data
        write(DATA / NS / "recipe" / f"{name}.json", body)
        RECIPES[name] = (data["category"], terms, list(dict.fromkeys(unlock or takes)))


def shaped(name, pattern, key, count=1, result=None, unlock=None, kind="minecraft:crafting_shaped", need=()):
    """A shaped recipe. {@code kind} nooktech:keep_charge for one whose result keeps its batteries' charge."""
    takes = [key[symbol] for row in pattern for symbol in row if symbol != " "]
    recipe(name, {"type": kind, "category": BOOK.get(result or name, "misc"), "pattern": pattern, "key": key,
                  "result": {"id": f"{NS}:{result or name}", "count": count}}, takes, unlock, need)


def shapeless(name, ingredients, count=1, result=None, unlock=None, need=()):
    recipe(name, {"type": "minecraft:crafting_shapeless", "category": BOOK.get(result or name, "misc"), "ingredients": ingredients,
                  "result": {"id": f"{NS}:{result or name}", "count": count}}, ingredients, unlock, need)


def tempered_ingots():
    """The Block of Tempered Velarium back to its nine ingots, as every metal block of both mods goes back (r21 review,
    D03-4: nine quenched ingots were spent for good): written here, its result Nookworks' ingot, which recipe() would take
    for an item of the add-on's. Kept while the block is: its part and Nookworks' velarium."""
    name, block = "tempered_velarium_ingot_from_block", f"{NS}:tempered_velarium_block"
    terms = conditions(*parts_of("tempered_velarium_block")) + features(block)
    write(DATA / NS / "recipe" / f"{name}.json", {"neoforge:conditions": terms, "type": "minecraft:crafting_shapeless", "category": "misc",
          "ingredients": [block], "result": {"id": "nookworks:tempered_velarium_ingot", "count": 9}})
    RECIPES[name] = ("misc", terms, [block])


def reinforced_bottle():
    """The Reinforced Mob Bottle's recipe, written here: its result is Nookworks' Mob Bottle with the add-on's mark, look and
    name, which recipe() would take for an item of the add-on's. Gated as Fine Glass is, on the steelworks too (its
    Limestone Powder's part: part_under.json), and - a thing of the add-on's in all but its id, hidden with Fine Glass in
    the tab and JEI - kept as the add-on's own recipes are, while what it cannot be made without can be had (written once
    UNDER is known: with Nookworks' Sealed Retort left out it stayed loaded, asking for a glass none could make). Its
    bottle only an empty, unmarked one - an item ingredient takes any Mob Bottle whatever it carries, and a filled one
    went into the grid with its mob and came out empty (r21 review, T05-1)."""
    name = "reinforced_mob_bottle"
    glass, bottle = f"{NS}:fine_glass", "nookworks:mob_bottle"
    terms = conditions("fine_glass") + [part_on("steelworks")] + features(f"{NS}:fine_glass", bottle)
    terms.append(available(nookworks_under(glass, bottle)))
    empty = {"neoforge:ingredient_type": "neoforge:components", "items": bottle,
             "components": {"!nookworks:captured_entity": {}, "!nookworks:captured_data": {}, f"!{NS}:reinforced": {}}}
    write(DATA / NS / "recipe" / f"{name}.json", {"neoforge:conditions": terms, "type": "minecraft:crafting_shaped", "category": "misc",
          "pattern": [" G ", "GBG", " G "], "key": {"G": glass, "B": empty},
          "result": {"id": bottle, "components": {f"{NS}:reinforced": {}, "minecraft:item_model": f"{NS}:reinforced_mob_bottle",
                                                    "minecraft:item_name": {"translate": "item.nooktech.reinforced_mob_bottle"}}}})
    RECIPES[name] = ("misc", terms, [glass])


def unlocks():
    """Each recipe's recipe-book unlock, as vanilla's: granted on picking up what marks the way to it - for a machine its
    Machine Chassis and the station it is built round, for a part of a line the part before it (vanilla unlocks most of
    its recipes on one such item, not on every iron ingot a recipe takes) - or on having it."""
    for name, (book, terms, unlock) in RECIPES.items():
        criteria = {"has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipes": f"{NS}:{name}"}}}
        for i, item in enumerate(unlock):
            criteria[f"has_{i}"] = {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": item}]}}
        body = {"neoforge:conditions": terms} if terms else {}
        body |= {"parent": "minecraft:recipes/root", "criteria": criteria, "requirements": [list(criteria)],
                 "rewards": {"recipes": [f"{NS}:{name}"]}}
        write(DATA / NS / "advancement/recipes" / FOLDER[book] / f"{name}.json", body)


def has(*items):
    return {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": list(items)}]}}


TERMS = {}  # each advancement's conditions, which its children carry too


def asked(criteria):
    """The items {@code criteria} ask for (any one earns it), or None when one asks for none - a thing done, a block
    placed, a structure built - or for a #tag, which another mod may fill."""
    ids = []
    for criterion in criteria.values():
        terms = criterion.get("conditions", {})
        items = terms["items"][0]["items"] if "items" in terms else terms["item"]["items"] if "item" in terms else None
        names = named(items)
        if not names or any(name.startswith("#") for name in names):
            return None
        ids += names
    return ids


def advancement(name, parent, icon, criteria, part=None, frame=None, root=False, need=(), terms=None, quiet=False, also=(), xp=None,
                hidden=False, all_of=False):
    """One advancement of the tab: its title and line in the lang files (advancements.nooktech.<name>.title/.description),
    earned by any of its {@code criteria}. Behind its {@code part}'s condition and a nookworks:feature condition for each
    part of Nookworks it {@code need}s - those of whatever earns it - or behind {@code terms} of its own (a heading's: any
    of its branch's parts), and behind its parent's besides, so it is never left where it cannot be earned, nor orphaned
    (a child whose parent is not loaded is dropped with an error). A {@code quiet} one - a branch's heading - is granted
    with no toast or chat line, as the root is: the first thing of its branch has its own."""
    display = {"icon": {"id": icon}, "title": {"translate": f"advancements.{NS}.{name}.title"},
               "description": {"translate": f"advancements.{NS}.{name}.description"}}
    if frame:
        display["frame"] = frame
    if root:
        # Nookworks' own tab's background, so the two tabs read as one series
        display["background"] = "minecraft:gui/advancements/backgrounds/stone"
    if root or quiet:
        display |= {"show_toast": False, "announce_to_chat": False}
    if hidden:
        display["hidden"] = True
    own = list(terms) if terms is not None else (conditions(*part) if part else []) + [feature(p) for p in NW_ORDER if p in need]
    # parts it cannot be earned without besides its own (each of them, not any): the Tape Deck's magnetic tape is the
    # steelworks' (r2, Gemini I-08)
    for other in also:
        own += conditions(other)
    # earned only by things of Nookworks': kept while any of them can be had (its part graph, since 1.3)
    wanted = asked(criteria) if terms is None else None
    if wanted and all(item.startswith("nookworks:") for item in wanted):
        own.append(available(wanted, any_=True))
    elif terms is None:
        # earned by having things of ours, or (asking for none) by working the one it shows: kept while what is under
        # every one of them can be had (UNDER), so it goes with a machine that can no longer be built
        about = wanted or ([icon] if icon.startswith(f"{NS}:") else [])
        under_all = set.intersection(*(made_of(item) for item in about)) if about else set()
        if under_all:
            own.append(available(sorted(under_all)))
    inherited = TERMS[parent] if parent else []
    TERMS[name] = inherited + [term for term in own if term not in inherited]
    body = {"neoforge:conditions": TERMS[name]} if TERMS[name] else {}
    # any one of its criteria earns it; with all_of, every one (a collection's parts, its progress shown as so many of so many)
    requirements = [[key] for key in criteria] if all_of else [list(criteria)]
    body |= {"criteria": criteria, "display": display, "requirements": requirements, "sends_telemetry_event": False}
    if xp:
        body["rewards"] = {"experience": xp}
    if parent:
        body["parent"] = f"{NS}:{parent}"
    write(DATA / NS / "advancement" / f"{name}.json", body)


def quest(name, part=(), nw=(), items=(), criteria=None, all_of=False, nookworks=()):
    """A quest book's advancement, {@code nooktech:quest/<name>}: no display - no tab, toast or chat line - what only the
    add-on's code can tell (TecTriggers' quest/ names), for the pack's quests to point at. Behind each of its
    {@code part}s (every one of them, not any: it stood as "the bank or the workstations", unearnable with either off),
    the Nookworks parts {@code nw}, and what {@code items} - the things of ours it cannot be earned without: the machine
    that tells of it, what that works on - need: Nookworks' parts (NEEDS), the add-on's parts under them (PART_UNDER) and
    the things of Nookworks' under them (UNDER), as their recipes carry. And behind Nookworks' own things {@code nookworks}
    that it is earned with besides - the Motor that turns a belt, the Camera a photo is taken with: their parts, and that
    they can be had. A part's switch says only that it is on (Nookworks' Features.enabled), not that its thing is
    reached: with Nookworks' machine_chassis part left out its Motor is lost, and its motor part is on all the same (the
    second look of 2026-12-25: nine judges stood loaded so, nobody able to earn them). So a judge nobody can earn is not
    loaded, and the quest book leaves its quest out and goes on past it (Nook Quests' ServerBook: a task whose
    advancement is not loaded)."""
    criteria = criteria or DONE
    wanted = set(nw) | {need for item in tuple(items) + tuple(nookworks) for need in nookworks_needs(item)}
    terms = [part_on(each) for each in part] + part_terms(items, {frozenset([each]) for each in part})
    terms += [feature(p) for p in NW_ORDER if p in wanted]
    under_them = nookworks_under(*items) + list(nookworks)
    if under_them:
        terms.append(available(under_them))
    requirements = [[key] for key in criteria] if all_of else [list(criteria)]
    body = {"neoforge:conditions": terms} if terms else {}
    body |= {"criteria": criteria, "requirements": requirements, "sends_telemetry_event": False}
    write(DATA / NS / "advancement" / "quest" / f"{name}.json", body)


def needs(*items):
    """What every one of {@code items} needs of Nookworks: an advancement earned by any of them needs those."""
    each = [set(nookworks_needs(item)) for item in items]
    return set.intersection(*each) if each else set()


def any_part(*members):
    """A branch heading's condition: kept while any of its branch's parts is on, each with what its things need of
    Nookworks (the Conveyor Belt the Motor), so a heading stands wherever one of its branch can be earned. Members are
    (part, its things)."""
    values = []
    for part, items in members:
        need = needs(*(f"{NS}:{item}" for item in items))
        term = part_on(part)
        if need:
            term = {"type": "neoforge:and", "values": [term] + [feature(p) for p in NW_ORDER if p in need]}
        values.append(term)
    return [{"type": "neoforge:or", "values": values}]


def fitted(items, machines=None):
    """A speed gear or an electrode of {@code items} fitted into a machine - into one of {@code machines} (block ids) only,
    where given (TecTriggers.Fitted's "machine")."""
    conditions = {"item": {"items": items}}
    if machines:
        conditions["machine"] = list(machines)
    return {"trigger": f"{NS}:fitted", "conditions": conditions}


def built(kind):
    return {"trigger": f"{NS}:built", "conditions": {"structure": kind}}


# a thing done that only the add-on can tell - a wire strung, a zipline ridden to its end - awarded from the code
# (dev.nooktech.advancement.TecTriggers.did, its criterion DONE), as Nookworks awards its Mob Bottle's
DONE = {"done": {"trigger": "minecraft:impossible"}}


def advancements():
    """The Nook Technology tab (the series' rules of 2026-11-28; ADVANCEMENTS_DRAFT.md, second edition): its root and 21
    points worth remembering - a stage reached, a thing done or felt, a discovery, a feat - never "craft X", which is the
    quest book's to guide. Its four pillars each have their first touch and their best moment: carrying far (a belt ridden,
    a zipline, the ropeway, the storehouse's terminal), power (a wire strung, 10,000 FE/t), the steelworks (pig iron
    tapped, steel, quenched, a house moved on the Hand Truck, a thousand steel, and the hidden red-hot ingot grabbed) and
    the machines (tuned up, a generator at full throttle, the Quarry and its bedrock, Velarium Dust, the Data Bank and its
    two collections). A child hangs only under one of its own part, or the root: a pack that switches a part off loses
    that part's advancements and no others. Challenges give experience, as the series sets it: 100, 250 for a mid-sized
    collection, 500 for a long one. Then the quest book's own, display-less (quests())."""
    ours = sorted({f"{NS}:{item}" for items in PARTS.values() for item in items} | {f"{NS}:{item}" for item in NO_PART})
    gears = [f"nookworks:{metal}_sorter_gear" for metal in ("gold", "diamond", "netherite", "velarium")]
    electrodes = [f"{NS}:{metal}_electrode" for metal in ("iron", "graphite", "diamond", "velarium")]
    generators = ("nookworks:generator", "nookworks:diesel_generator")
    upgrades = ("machine_upgrades",)
    steel = ("steelworks",)

    advancement("root", None, f"{NS}:long_hopper", {"any": has(*ours)}, root=True)

    # carrying: a running belt ridden, a zipline ridden to its end, a gondola from station to station and a line 256
    # blocks long, a Storage Terminal reaching a container (TecTriggers.BELT_RIDDEN, ZIPLINE_RIDDEN, ROPEWAY_RIDDEN,
    # LONG_ROPEWAY, TERMINAL_JOINED)
    advancement("conveyor_belt", "root", f"{NS}:conveyor_belt", DONE, part=("conveyor",), need=needs(f"{NS}:conveyor_belt"))
    advancement("zipline_handle", "root", f"{NS}:zipline_handle", DONE, part=("zipline",))
    advancement("ropeway", "root", f"{NS}:gondola", DONE, part=("ropeway",), need=needs(f"{NS}:gondola"))
    advancement("long_ropeway", "ropeway", f"{NS}:ropeway_station", DONE, part=("ropeway",), frame="goal", need=needs(f"{NS}:ropeway_station"))
    advancement("storage_terminal", "root", f"{NS}:storage_terminal", DONE, part=("storage",))

    # power: a wire strung between two poles (TecTriggers.WIRE_STRUNG); 10,000 FE/t read on a Power Meter (HIGH_VOLTAGE)
    advancement("utility_pole", "root", f"{NS}:wire_coil", DONE, part=("wiring",))
    advancement("high_voltage", "root", "minecraft:lightning_rod", DONE, part=("power_meter",), frame="challenge", xp=100)

    # the steelworks, the add-on's longest road, a stage each as vanilla's Nether: the furnace's first pig iron for those at
    # it, or pig iron had (TecTriggers.PIG_IRON_TAPPED); steel; quenched; a block with things in it moved on the Hand
    # Truck (MOVED_HOUSE); a thousand steel of the player's own Converters and Arc Furnaces (TecStats.STEEL_TOWN)
    advancement("blast_furnace", "root", f"{NS}:blast_furnace", {"done": DONE["done"], "pig_iron": has(f"{NS}:pig_iron")}, part=steel)
    advancement("steel", "blast_furnace", f"{NS}:steel_ingot", {"steel": has(f"{NS}:steel_ingot")}, part=steel, frame="goal")
    advancement("hardened_steel", "steel", f"{NS}:hardened_steel", {"hardened": has(f"{NS}:hardened_steel")}, part=steel)
    advancement("hand_truck", "steel", f"{NS}:hand_truck", DONE, part=steel)
    advancement("steel_town", "steel", f"{NS}:steel_block", DONE, part=steel, frame="challenge", xp=100)
    # the series' one joke of the red-hot ingot (the user, 2026-11-29): grabbed bare-handed, steel or Nookworks' velarium,
    # judged by Nookworks' damage type tag. Under the root, kept while either can be had
    advancement("too_hot", "root", f"{NS}:red_hot_steel_ingot",
                {"burnt": {"trigger": "minecraft:entity_hurt_player",
                           "conditions": {"damage": {"type": {"tags": [{"id": "#nookworks:red_hot_ingot", "expected": True}]}}}}},
                terms=[{"type": "neoforge:or", "values": [part_on("steelworks"), feature("velarium")]}], hidden=True)

    # the machines: tuned up - a gear or an electrode fitted, a heat machine's power raised - and a generator at x16
    advancement("upgrades", "root", "nookworks:diamond_sorter_gear",
                {"gear": fitted(gears), "electrode": fitted(electrodes),
                 "power": {"trigger": f"{NS}:power_set", "conditions": {"step": {"min": 1}}}}, part=upgrades)
    advancement("full_throttle", "upgrades", "nookworks:diesel_generator",
                {"gear": fitted("nookworks:velarium_sorter_gear", generators)}, part=upgrades, frame="challenge", xp=100,
                need=needs("nookworks:velarium_sorter_gear") | needs(*generators))
    # a Quarry started (TecTriggers.QUARRY_STARTED), and its chunks dug to the floor (ROCK_BOTTOM, its owner's)
    advancement("quarry", "root", f"{NS}:quarry", DONE, part=("quarry",), need=needs(f"{NS}:quarry"))
    advancement("rock_bottom", "quarry", "minecraft:bedrock", DONE, part=("quarry",), frame="challenge", xp=100, need=needs(f"{NS}:quarry"))
    advancement("velarium_dust", "root", f"{NS}:velarium_dust", {"dust": has(f"{NS}:velarium_dust")}, part=("centrifuge",),
                frame="goal", need=needs(f"{NS}:velarium_dust"))
    # a mob registered in a Data Bank its player owns (TecTriggers.MOB_REGISTERED); every one of vanilla's in one bank,
    # the Wither and the Ender Dragon among them (BOOK_WHOLE) - its spawnable pages come only from spawn eggs, which only
    # Nookworks' Mob Bottle gives, so kept only with that part on (r21 round 3, T2-3)
    advancement("mob_data_bank", "root", f"{NS}:mob_data_bank", DONE, part=("mob_data_bank",), need=needs(f"{NS}:mob_data_bank"))
    advancement("full_bestiary", "mob_data_bank", "minecraft:dragon_egg", DONE, part=("mob_data_bank",), frame="challenge", xp=500,
                need=tuple(needs(f"{NS}:mob_data_bank")) + ("mob_bottle",))
    # the bank's three collections whole, in the player's banks (MobDataBankBlockEntity#archivePart): a criterion each,
    # all asked. With the workstations, whose screens alone hold a collecting slot, and the steelworks, whose magnetic tape
    # the Tape Deck (the discs' slot) is made of (r2, Gemini I-08)
    advancement("full_archive", "mob_data_bank", "minecraft:chiseled_bookshelf",
                {"templates": DONE["done"], "patterns": DONE["done"], "discs": DONE["done"]}, part=("workstations",), also=steel,
                frame="challenge", xp=250, need=needs(f"{NS}:mob_data_bank"), all_of=True)
    quests()


def quests():
    """The quest book's advancements (QUESTS_DRAFT.md's list of what the add-on must tell, section 3): what only its code
    tells, by TecTriggers' quest/ names - the judges of the advancements of before that the book uses, some narrowed, and
    the new ones of its chapters. Each behind the parts it is of."""
    hopper, belt, shafts, wiring = ("long_hopper",), ("conveyor",), ("shafts",), ("wiring",)
    # only a Motor turns a belt or a line of shafts (kinetic.Kinetics#driving: a Drive Wheel's belt is turned by one too)
    motor = ("nookworks:motor",)

    def of(*names):
        return tuple(f"{NS}:{name}" for name in names)

    pole, screen, bank = of("utility_pole", "wire_coil"), of("monitor_controller", "monitor_screen"), of("mob_data_bank")
    # carrying
    quest("long_hopper_outlet", hopper, items=of("long_hopper"))
    quest("long_hopper_far", hopper, items=of("long_hopper"))
    quest("belt_delivered", belt, items=of("conveyor_belt"), nookworks=motor)
    quest("loading_arm_fed", belt, items=of("conveyor_belt", "loading_arm"), nookworks=motor)
    quest("belt_line_three", belt, items=of("conveyor_belt", "loading_arm"), nookworks=motor)
    # either Splitter Tunnel: the precision one takes all the plain one does
    quest("splitter_three_ways", belt, items=of("conveyor_belt", "splitter_tunnel"), nookworks=motor)
    quest("line_turned", shafts, items=of("shaft"), nookworks=motor)
    quest("line_turned_long", shafts, items=of("shaft"), nookworks=motor)
    # a corner (a Bevel Gearbox or a Hobson's Joint) and a Clutch on the line
    quest("line_rounded", shafts, items=of("shaft", "clutch"), nookworks=motor)
    quest("reversed", shafts, items=of("reversing_gear"), nookworks=motor)
    quest("zipline_long", ("zipline",))
    # the steelworks
    quest("sinter_smelted", ("steelworks",), items=of("blast_furnace", "sinter"))
    quest("xp_tank_stacked", ("steelworks",), items=of("large_experience_tank"))
    # power
    quest("pole_line_far", wiring, items=pole)
    quest("pole_hub", wiring, items=pole)
    quest("pole_feeding", wiring, items=pole)
    quest("pole_network_big", wiring, items=pole)
    quest("pole_from_battery", wiring + ("batteries",), items=pole + of("battery"))
    quest("battery_full_carried", ("batteries",), items=of("battery"))
    # the machines
    quest("pattern_set", ("auto_crafter",), items=of("auto_crafter"))
    quest("woodcutter_set", ("woodcutter",), items=of("woodcutter"))
    quest("design_set", ("workstations",), items=of("powered_loom"))
    # (the Tape Deck's magnetic tape is the steelworks': under the deck, so it comes by itself)
    quest("track_played", ("workstations",), items=of("tape_deck"))
    quest("potion_brewed", ("auto_brewer",), items=of("auto_brewer"))
    quest("brewed_three_steps", ("auto_brewer",), items=of("auto_brewer"))
    quest("fishing_treasure", ("fishing_machine",), items=of("fishing_machine"))
    # a hoe fitted to Nookworks' Planter (upgrade.PlanterTilling)
    quest("planter_tilled", ("machine_upgrades",), nookworks=("nookworks:planter",))
    quest("chunk_chosen", ("chunk_loader",), items=of("chunk_loader"))
    # (either unit starts it: neither is named)
    quest("quarry_enchanted", ("quarry",), items=of("quarry"))
    quest("heavy_hammer_swing", ("heavy_hammer",), items=of("heavy_hammer"))
    # the storehouse and the screens
    quest("terminal_ten", ("storage",), items=of("storage_terminal"))
    quest("terminal_crafted", ("storage",), items=of("storage_terminal"))
    quest("sensor_restocked", ("storage",), items=of("stock_sensor"))
    for page in ("text", "sound", "big"):
        quest(f"monitor_{page}", ("monitor",), items=screen)
    # a photo on a screen is Nookworks' poster of one, or a copy from its Camera: either is of its printing part, and
    # either way its Camera took the photo (Nookworks' Photos#take: nothing else makes one)
    camera = ("nookworks:camera",)
    quest("monitor_photo", ("monitor",), nw=("printing",), items=screen, nookworks=camera)
    # a stock page counts only joined to a storage network: a Storage Cable or Terminal beside its controller
    quest("monitor_stock", ("monitor", "storage"), items=screen)
    quest("control_room", ("storage", "monitor"), items=screen + of("storage_terminal", "stock_sensor"))
    # a photo taken in Nookworks' If shown on a Monitor at home: the pack's challenge (Nookworks' photos, its If - not
    # behind its if_world part: an If made before the part was switched off is still there, and still entered)
    quest("if_slideshow", ("monitor",), nw=("printing",), items=screen, nookworks=camera)
    # three barrels unpacked away from where they were packed: a criterion each, met in turn (TecTriggers#didNext)
    quest("barrels_moved", ("packing",), items=of("packing_wrap"), criteria={str(n): DONE["done"] for n in (1, 2, 3)}, all_of=True)
    # the tar and the glass: soul sand and soul soil take creosote oil, the Tar Still's of the Coke Oven's tar
    tank = ("nookworks:stirring_tank",)
    quest("soul_stirred", ("coal_tar",), nw=("liquid_experience",), items=of("creosote_oil_bucket"), nookworks=tank)
    # the calcite line: the Stirring Tank's calcite, of a Lime Kiln's gas - which reaches a tank only along Nookworks'
    # Ducts (steel.KilnGas)
    quest("calcite_stirred", ("steelworks",), items=of("lime_kiln"), nookworks=tank + ("nookworks:duct",))
    quest("reinforced_catch", ("fine_glass",), nw=("mob_bottle",), items=of("fine_glass"))
    # the leading edge: the Data Bank's work, the ropeway's cargo, and the works that never stop
    quest("spawner_switched", ("mob_data_bank",), nw=("spawner_control",), items=bank)
    quest("bank_redstone_switched", ("mob_data_bank",), nw=("spawner_control",), items=bank)
    quest("smithing_from_bank", ("mob_data_bank", "workstations"), items=bank + of("powered_smithing_table"))
    quest("loom_from_bank", ("mob_data_bank", "workstations"), items=bank + of("powered_loom"))
    quest("tape_from_bank", ("mob_data_bank", "workstations"), items=bank + of("tape_deck"))
    quest("bank_enchanted", ("mob_data_bank", "enchanter"), items=bank + of("enchanter"))
    quest("ropeway_cargo", ("ropeway",), items=of("ropeway_station", "gondola"))
    # a bale is tied with the Wire Drawer's iron wire: under it, so it comes by itself
    quest("bale_delivered", ("ropeway", "packing"), items=of("ropeway_station", "gondola", "bale"))
    # the Centrifuge's day's work is what goes to Velarium Dust (TecWorks), no other spinning
    # (Spin#velariumHad: no run counts as one of velarium while Nookworks' Velarium Nugget, which the dust is for, is lost)
    quest("works_running", ("centrifuge", "mob_data_bank", "quarry"), items=bank + of("centrifuge", "quarry", "velarium_dust"),
          nookworks=("nookworks:velarium_nugget",))


def recipes():
    iron, copper, brass, zinc = "minecraft:iron_ingot", "#c:ingots/copper", "#c:ingots/brass", "#c:ingots/zinc"
    string, redstone = "#c:strings", "minecraft:redstone"
    # the add-on's machines are built on the Reinforced Machine Chassis (steel); the steelworks', which make the steel, on
    # Nookworks' own Machine Chassis, so nothing waits on what it makes (the user, 2026-10-28) - and so are the two small
    # machines that need no steel: the Pumpkin Carver and the Wire Drawer
    chassis, pipe, cable = f"{NS}:reinforced_machine_chassis", "nookworks:copper_pipe", "nookworks:energy_cable"
    plain_chassis = "nookworks:machine_chassis"
    # the Long Hopper: one item for pipe, intake and outlet, eight from a hopper ringed with iron and two copper (its
    # collars) - 13 ingots' metal, about 1.6 each: dearer than the old pipe (0.75) and far cheaper than the old intake
    # (7.75), since most of a line is pipe; a line of an intake, ten pipes and two outlets costs about what it did, a short
    # one less. A hopper shows the way to it
    hopper = "minecraft:hopper"
    shaped("long_hopper", ["ICI", "IHI", "ICI"], {"I": iron, "C": copper, "H": hopper}, count=8, unlock=[hopper])
    # Nookworks' Magnet Chest with a comparator: its pull reined in to the blocks round it
    shapeless("short_range_magnet_chest", ["nookworks:magnet_chest", "minecraft:comparator"], unlock=["nookworks:magnet_chest"])
    # The machines, in Nookworks' grammar: the station on top, the chassis in the middle flanked by iron (copper for
    # electric heat), redstone below - each shown in the recipe book to whoever has a chassis or the station it is built
    # round. None takes a Motor: they run on power, not on a turning shaft (a Motor would be a second chassis in them)
    shaped("electric_sifter", ["ISI", "IXI", "IRI"], {"I": iron, "S": "nookworks:sifter", "X": chassis, "R": redstone},
           unlock=[chassis, "nookworks:sifter"])
    # the Fishing Machine: its reel's drum (a Drive Wheel) on top, string for its line beside the chassis. No rod: the rod
    # it fishes with is put in it (and shows standing in it), not built into it
    shaped("fishing_machine", ["IWI", "SXS", "IRI"], {"I": iron, "W": "nookworks:drive_wheel", "S": string, "X": chassis, "R": redstone},
           unlock=[chassis, "minecraft:fishing_rod"])
    # the Auto Brewer heats its stand by power, so copper, as Nookworks' Electric Furnace
    shaped("auto_brewer", ["CBC", "CXC", "CRC"], {"C": copper, "B": "minecraft:brewing_stand", "X": chassis, "R": redstone},
           unlock=[chassis, "minecraft:brewing_stand"])
    # the Enchanter: Experience Pipes beside its chassis, for the liquid experience it works on, and bookshelves at its
    # corners in the iron's place - it needs none set round it (it always works at the table's top level), so its
    # library is built in: four shelves, twelve books, besides the table's own (DECISIONS, round 2)
    shaped("enchanter", ["BTB", "PXP", "BRB"], {"B": "minecraft:bookshelf", "T": "minecraft:enchanting_table", "P": "nookworks:experience_pipe",
                                                 "X": chassis, "R": redstone}, unlock=[chassis, "minecraft:enchanting_table"])
    # the Enchantment Extractor: a grindstone on top - what takes enchantments off by hand - Experience Pipes beside its
    # chassis, for the liquid experience it pays in, redstone below, iron at the corners (Nookworks' machine grammar)
    shaped("enchantment_extractor", ["IGI", "PXP", "IRI"], {"I": iron, "G": "minecraft:grindstone", "P": "nookworks:experience_pipe",
                                                            "X": chassis, "R": redstone}, unlock=[chassis, "minecraft:grindstone"])
    # the Animal Feeder: a trough of slabs under a hopper
    shaped("feeder", [" H ", "S S", "SSS"], {"H": hopper, "S": "#minecraft:wooden_slabs"}, unlock=[hopper])
    # the Conveyor Belt: dried kelp's rubbery belt over iron rails and rollers; shown with the Motor that runs it
    shaped("conveyor_belt", ["KKK", "I I"], {"K": "minecraft:dried_kelp", "I": iron}, count=4, unlock=["nookworks:motor"])
    # the Sorting Tunnels, in the sorters' tiers: a Conveyor Belt under Nookworks' Item Sorter roofed in iron - the belt-run
    # Item Sorter; the Precision one from it as the Precision Sorter is made of the Item Sorter (gold and Hub Stones), or a
    # Precision Sorter over a belt. Shown with the belt and the sorter they are made of
    belt = f"{NS}:conveyor_belt"
    shaped("sorting_tunnel", [" I ", "ISI", " B "], {"I": iron, "S": "nookworks:item_sorter", "B": belt},
           unlock=[belt, "nookworks:item_sorter"])
    shaped("precision_sorting_tunnel", [" G ", "HTH", " G "], {"G": "minecraft:gold_ingot", "H": "nookworks:hub_stone",
                                                               "T": f"{NS}:sorting_tunnel"}, unlock=[f"{NS}:sorting_tunnel"])
    shaped("precision_sorting_tunnel_from_sorter", [" I ", "ISI", " B "], {"I": iron, "S": "nookworks:precision_sorter", "B": belt},
           result="precision_sorting_tunnel", unlock=[belt, "nookworks:precision_sorter"])
    # the Splitter Tunnels (2026-11-25): a Sorting Tunnel with a comparator to weigh its shares, its plate copper; the
    # Precision one from it as the Precision Sorting Tunnel is from the Sorting Tunnel (gold and Hub Stones)
    shaped("splitter_tunnel", ["CQC", " T "], {"C": copper, "Q": "minecraft:comparator", "T": f"{NS}:sorting_tunnel"},
           unlock=[f"{NS}:sorting_tunnel"])
    shaped("precision_splitter_tunnel", [" G ", "HTH", " G "], {"G": "minecraft:gold_ingot", "H": "nookworks:hub_stone",
                                                                "T": f"{NS}:splitter_tunnel"}, unlock=[f"{NS}:splitter_tunnel"])
    # the Loading Arm: iron arms and a brass turret on a piston's push, a hopper's funnel
    shaped("loading_arm", [" II", " P ", "BHB"], {"I": iron, "P": "minecraft:piston", "B": brass, "H": "minecraft:hopper"},
           unlock=[f"{NS}:conveyor_belt"])
    # the Conveyor Trestle: an H of steel - its two posts and the bar between - with iron bars for its cross brace, eight
    # a craft; of iron with the steelworks switched off (no steel to be had), as the Stock Sensor is. Shown with the belt
    trestle, bars = ["S S", "SBS", "S S"], "minecraft:iron_bars"
    shaped("conveyor_trestle", trestle, {"S": "#c:ingots/steel", "B": bars}, count=8, unlock=[f"{NS}:conveyor_belt"],
           need=(part_on("steelworks"),))
    shaped("conveyor_trestle_from_iron", trestle, {"S": iron, "B": bars}, count=8, result="conveyor_trestle",
           unlock=[f"{NS}:conveyor_belt"], need=(instead_of("conveyor_trestle"),))
    # a line of shafts: three iron rods in a column, six shafts (as the Motor's own shaft, iron); the Bevel Gearbox two
    # shafts through iron round brass gears, the Clutch two shafts either side of brass drums under redstone - each shown
    # with the Motor, or the shaft, that it carries on
    shaped("shaft", ["I", "I", "I"], {"I": iron}, count=6, unlock=["nookworks:motor"])
    shaped("bevel_gearbox", [" S ", "IBI", " S "], {"S": f"{NS}:shaft", "I": iron, "B": brass}, unlock=[f"{NS}:shaft"])
    shaped("clutch", [" R ", "SBS"], {"R": redstone, "S": f"{NS}:shaft", "B": brass}, unlock=[f"{NS}:shaft"])
    # the Reversing Gear: a Bevel Gearbox's gears with an idler between, its shift lever on top, a shaft either side
    shaped("reversing_gear", [" L ", "SGS"], {"L": "minecraft:lever", "S": f"{NS}:shaft", "G": f"{NS}:bevel_gearbox"},
           unlock=[f"{NS}:bevel_gearbox"])
    # Hobson's Joint laid out as it stands: a shaft down into a brass hub, the iron its rods are bent from at the corner,
    # a brass hub and a shaft going off to the side
    shaped("hobson_joint", ["S  ", "B  ", "IBS"], {"S": f"{NS}:shaft", "B": brass, "I": iron}, unlock=[f"{NS}:shaft"])
    # the Wire Drawer: its diamond die on top, two Drive Wheels for its capstans, on Nookworks' own Machine Chassis - no
    # steel in it (the user, 2026-11-01), so power lines and ziplines come in Nookworks' middle game, as soon as their poles
    # and anchors can be made, not after the whole steelworks; shown also to whoever puts up a pole or an anchor that
    # wants its wire
    shaped("wire_drawer", ["IDI", "WXW", "IRI"], {"I": iron, "D": "minecraft:diamond", "W": "nookworks:drive_wheel", "X": plain_chassis,
                                                   "R": redstone},
           unlock=[plain_chassis, f"{NS}:utility_pole", f"{NS}:zipline_anchor", f"{NS}:copper_wire", f"{NS}:iron_wire", f"{NS}:steel_wire"])
    # the Pumpkin Carver (2026-10-31, for Halloween): shears on top, Nookworks' own Machine Chassis - no steel in it, a
    # small machine anyone with a chassis can build - shown also to whoever picks a pumpkin
    shaped("pumpkin_carver", ["ISI", "IXI", "IRI"], {"I": iron, "S": "minecraft:shears", "X": plain_chassis, "R": redstone},
           unlock=[plain_chassis, "minecraft:pumpkin"])
    # the Woodcutter (2026-11-22): vanilla's Stonecutter on top, its blade, on Nookworks' own Machine Chassis - no steel
    # in it, a small machine anyone with a chassis can build - shown also to whoever makes a stonecutter
    shaped("woodcutter", ["ISI", "IXI", "IRI"], {"I": iron, "S": "minecraft:stonecutter", "X": plain_chassis, "R": redstone},
           unlock=[plain_chassis, "minecraft:stonecutter"])
    # the Powered Smithing Table (2026-11-22): vanilla's Smithing Table on top, as the Auto Crafter has the Crafter
    shaped("powered_smithing_table", ["IKI", "IXI", "IRI"], {"I": iron, "K": "minecraft:smithing_table", "X": chassis, "R": redstone},
           unlock=[chassis, "minecraft:smithing_table"])
    # the Powered Loom (2026-11-22): vanilla's Loom on top
    shaped("powered_loom", ["IKI", "IXI", "IRI"], {"I": iron, "K": "minecraft:loom", "X": chassis, "R": redstone},
           unlock=[chassis, "minecraft:loom"])
    # the Tape Deck (2026-11-22): vanilla's Jukebox on top, two reels of Magnetic Tape beside the chassis
    shaped("tape_deck", ["IKI", "TXT", "IRI"], {"I": iron, "K": "minecraft:jukebox", "T": f"{NS}:magnetic_tape", "X": chassis, "R": redstone},
           unlock=[chassis, "minecraft:jukebox"])
    # the Auto Crafter: vanilla's Crafter on top
    shaped("auto_crafter", ["IKI", "IXI", "IRI"], {"I": iron, "K": "minecraft:crafter", "X": chassis, "R": redstone},
           unlock=[chassis, "minecraft:crafter"])
    # the end-game machines, built of the end-game parts (DECISIONS, "End-game parts, 0.3.0": diamonds are no weight by
    # then; as such machines are really made). The Centrifuge (the user, 2026-11-03: the machine heavier, its velarium
    # cheaper): its bowl (a cauldron) on top in a steel casing (blocks of steel), the Forged Rotor under it between two
    # Precision Bearings, the Armature that spins it under that, on the Reinforced Machine Chassis; shown to
    # whoever has the chassis or the rotor it waits on
    rotor, fast_motor, bearing = f"{NS}:forged_rotor", f"{NS}:armature", f"{NS}:precision_bearing"
    shaped("centrifuge", ["SCS", "BRB", "XHS"], {"S": "#c:storage_blocks/steel", "C": "minecraft:cauldron", "B": bearing, "R": rotor,
                                                "X": chassis, "H": fast_motor}, unlock=[chassis, rotor])
    # the Data Bank, a tape library: reels of Magnetic Tape round a Monitor Screen (what it reads out), its tape drive's
    # Precision Bearings beside the Reinforced Machine Chassis and the Armature that winds the reels under it - an
    # end-game block that takes real progress through the add-on (the user, 2026-11-03); shown to whoever has the chassis,
    # a Spawner Controller or the tape
    tape = f"{NS}:magnetic_tape"
    shaped("mob_data_bank", ["TST", "BXB", "THT"], {"T": tape, "S": f"{NS}:monitor_screen", "B": bearing, "X": chassis, "H": fast_motor},
           unlock=[chassis, "nookworks:spawner_controller", tape])
    # the Chunk Loader: a map on top (its screen is a map of the chunks round it), ender pearls beside its chassis - a
    # thrown pearl keeps the chunks it passes through loaded, as the game has it; shown to whoever has either
    shaped("chunk_loader", ["IMI", "EXE", "IRI"], {"I": iron, "M": "minecraft:map", "E": "minecraft:ender_pearl", "X": chassis,
                                                    "R": redstone}, unlock=[chassis, "minecraft:ender_pearl"])
    # the Quarry, the strongest machine of the add-on (the user: its digging is far past the rest): a big drilling machine,
    # as one is really built - a diamond pickaxe for its drill's bit, its drill head turning in two Precision Bearings, two
    # Armatures beside the Reinforced Machine Chassis to drive it, Hardened Steel round the redstone below for the
    # frame that takes the drilling's thrust; shown to whoever has a chassis or an Armature
    shaped("quarry", ["BPB", "MXM", "HRH"], {"B": bearing, "P": "minecraft:diamond_pickaxe", "M": fast_motor, "X": chassis,
                                             "H": f"{NS}:hardened_steel", "R": redstone}, unlock=[chassis, fast_motor])
    # with the steelworks switched off (no steel, so no bearings, Armatures or Hardened Steel) the Quarry as it was built
    # before them, in 0.2.0: iron round the redstone and two of Nookworks' Motors to drive the drill - as the Reinforced
    # Machine Chassis and the Stock Sensor have their iron stand-ins, so a pack without the steelworks keeps its Quarry
    shaped("quarry_without_steel", ["IPI", "MXM", "IRI"], {"I": iron, "P": "minecraft:diamond_pickaxe", "M": "nookworks:motor", "X": chassis,
                                                          "R": redstone}, result="quarry", unlock=[chassis, "nookworks:motor"],
           need=(instead_of("quarry"),))
    # the Block Breaker: a diamond pickaxe on top for its cutter, as the Quarry's bit; the Block Placer: a dispenser on
    # top, the vanilla block that sets things before it - each in Nookworks' machine grammar, shown with its station
    shaped("block_breaker", ["IPI", "IXI", "IRI"], {"I": iron, "P": "minecraft:diamond_pickaxe", "X": chassis, "R": redstone},
           unlock=[chassis, "minecraft:diamond_pickaxe"])
    shaped("block_placer", ["IDI", "IXI", "IRI"], {"I": iron, "D": "minecraft:dispenser", "X": chassis, "R": redstone},
           unlock=[chassis, "minecraft:dispenser"])
    # the Coordinate Transporter (the user, 2026-12-09: 「アイテムワープ機とかを素材にすればいいかな」): a Block Placer between an
    # Item Warp Sender over it and a Horizontal Item Warp Sender under it - what sets things down, sending up and across -
    # in steel; shown with the Block Placer
    shaped("coordinate_transporter", ["SWS", "SPS", "SHS"], {"S": "#c:ingots/steel", "W": "nookworks:item_warp_sender",
                                                            "P": f"{NS}:block_placer", "H": "nookworks:horizontal_item_warp_sender"},
           unlock=[f"{NS}:block_placer"])
    # the Bulkhead Node (the user, 2026-12-10, as recommended): Hardened Steel at the corners - its frame, which nothing
    # breaks - Fine Glass at the sides, its windows, and a Diamond Electrode in the middle, its core; made empty, filled
    # with 10,000,000 FE before it switches on; shown once a Diamond Electrode is had
    shaped("bulkhead_node", ["HGH", "GEG", "HGH"], {"H": f"{NS}:hardened_steel", "G": f"{NS}:fine_glass", "E": f"{NS}:diamond_electrode"},
           unlock=[f"{NS}:diamond_electrode"])
    # the Power Meter: a comparator over brass between two lengths of Energy Cable - what it reads, set in what it reads -
    # shown with the cable
    shaped("power_meter", ["IQI", "EBE"], {"I": iron, "Q": "minecraft:comparator", "E": cable, "B": brass}, unlock=[cable])
    # the Utility Pole: a log, an iron crossarm, copper on it, shown with what carries power (Nookworks' Energy Cable, a
    # Wire Coil, its wire); the Wire Coil: the Wire Drawer's copper wire, dried kelp to cover it - three wires a coil,
    # the copper a coil took when it was made from ingots, so a line costs what it did (WireCoilItem: a coil every eight
    # blocks)
    shaped("utility_pole", ["ICI", " L ", " L "], {"I": iron, "C": copper, "L": "#minecraft:logs"}, count=2,
           unlock=[cable, f"{NS}:wire_coil", f"{NS}:copper_wire"])
    wire_drawer = (part_on("wire_drawer"),)
    shapeless("wire_coil", [f"{NS}:copper_wire"] * 3 + ["minecraft:dried_kelp"], unlock=[f"{NS}:copper_wire", f"{NS}:utility_pole"],
              need=wire_drawer)
    # the Zipline Handle, shown with the anchor or the cable it rides: a pulley wheel on a hook, a grip under it
    shaped("zipline_handle", [" I ", "ISI", " S "], {"I": iron, "S": "minecraft:stick"},
           unlock=[f"{NS}:zipline_anchor", f"{NS}:zipline_cable"])
    # the Zipline Anchor: an iron post on a foot plate, an eye on top, shown with the cable's wire or the cable; the
    # Wire Rope (zipline_cable), the zipline's and the ropeway's: the Wire Drawer's iron wire twisted round a core of
    # string, shown too with a ropeway's station or tower
    shaped("zipline_anchor", [" N ", " I ", "III"], {"N": "minecraft:iron_nugget", "I": iron},
           unlock=[f"{NS}:iron_wire", f"{NS}:zipline_cable"])
    shaped("zipline_cable", ["WWW", "SSS", "WWW"], {"W": f"{NS}:iron_wire", "S": string}, count=2,
           unlock=[f"{NS}:iron_wire", f"{NS}:zipline_anchor", f"{NS}:ropeway_station", f"{NS}:ropeway_tower"], need=wire_drawer)
    # with the Wire Drawer switched off (TecParts), or not to be built (a thing of Nookworks' under it left out:
    # way_round), the coil and the cable from ingots by hand, as they were before it, so a pack that leaves the machine out
    # keeps its poles and ziplines (the cable shown on iron then: it starts a zipline)
    by_hand = (lambda: way_round("wire_drawer"),)
    shapeless("wire_coil_from_ingots", [copper, copper, copper, "minecraft:dried_kelp"], count=4, result="wire_coil",
              unlock=[cable, f"{NS}:utility_pole"], need=by_hand)
    shaped("zipline_cable_from_ingots", ["III", "SSS"], {"I": iron, "S": string}, count=2, result="zipline_cable",
           unlock=[iron], need=by_hand)
    # the ropeway, in the steel era: the station a bull wheel (a Drive Wheel) on Precision Bearings - what takes the haul
    # rope's pull as it turns (DECISIONS, "End-game parts, 0.3.0": not heavy, what it naturally uses) - over steel round
    # the Reinforced Machine Chassis and its redstone; the
    # tower a lattice of steel and iron bars, six sections; its cable the Wire Rope, a coil a span (until 0.3.0 a Ropeway
    # Cable of its own: the user, 2026-11-04, 「ワイヤーロープで一本化」); the gondola a steel bucket
    # under a grip of Hardened Steel, the part that holds it to the moving rope. Each shown with the line's other things,
    # or the Hardened Steel it waits on
    rope_unlock = [f"{NS}:hardened_steel", f"{NS}:ropeway_station", f"{NS}:ropeway_tower", f"{NS}:zipline_cable", f"{NS}:gondola"]
    shaped("ropeway_station", ["BWB", "SXS", "SRS"], {"B": bearing, "W": "nookworks:drive_wheel", "S": "#c:ingots/steel",
                                                      "X": chassis, "R": redstone}, unlock=[chassis] + rope_unlock)
    shaped("ropeway_tower", ["SBS", "SBS", "SBS"], {"S": "#c:ingots/steel", "B": "minecraft:iron_bars"}, count=6, unlock=rope_unlock)
    # the station's pier: a steel trestle, a Steel Ladder up it and a hopper's chute down it (what passes the station's
    # cargo up and down), two a craft; shown with the station
    shaped("ropeway_pier", ["SLS", "BHB", "SLS"], {"S": "#c:ingots/steel", "L": f"{NS}:steel_ladder", "B": "minecraft:iron_bars",
                                                   "H": "minecraft:hopper"}, count=2, unlock=[f"{NS}:ropeway_station"])
    shaped("gondola", [" H ", "S S", "SSS"], {"H": f"{NS}:hardened_steel", "S": "#c:ingots/steel"}, unlock=rope_unlock)
    # the Hand Truck (台車; the user, 2026-11-10: its recipe the author's call): its two steel rails up the sides joined by
    # iron bars, the toe plate of steel at their foot between two iron wheels - steel and iron the steelworks' and
    # vanilla's own, nothing made for it; shown with steel, as the steelworks' other steel things are
    shaped("hand_truck", ["S S", "SBS", "ISI"], {"S": "#c:ingots/steel", "B": "minecraft:iron_bars", "I": "#c:ingots/iron"},
           unlock=[f"{NS}:steel_ingot"])
    # the Packing Wrap (梱包材; the user, 2026-11-10: kraft paper closed with steel bands, a fair cost for a Storage
    # Barrel packed whole): paper round the edges and down the middle for the kraft, a steel ingot over and under for the
    # strapping, as its icon shows them. Pitch laminated the kraft until 2026-11-12, when the user had it out (its look
    # plain kraft, 「レシピの方を変えたい」 - pitch needs no use made up for it); shown with steel
    shaped("packing_wrap", ["KSK", "KKK", "KSK"], {"S": "#c:ingots/steel", "K": "minecraft:paper"},
           unlock=[f"{NS}:steel_ingot"])
    # batteries: zinc-air cells - zinc, caustic soda for their lye, graphite for their air cathodes' carbon - in a steel
    # cabinet; shown to whoever has a chassis or the lye or the carbon
    shaped("battery", ["IKI", "ZXZ", "IGI"], {"I": iron, "K": "nookworks:caustic_soda", "Z": zinc, "X": chassis, "G": f"{NS}:graphite"},
           unlock=[chassis, "nookworks:caustic_soda", f"{NS}:graphite"])
    # two Batteries into a Large Battery, their charge added up into it (dev.nooktech.power.KeepChargeRecipe)
    shaped("large_battery", ["B", "R", "B"], {"B": f"{NS}:battery", "R": "minecraft:redstone_block"}, kind=f"{NS}:keep_charge",
           unlock=[f"{NS}:battery"])
    # electrodes: a rod with a brass terminal, shown with the Electrolytic Cell they fit, and the graphite and velarium
    # ones with their rod (graphite itself comes from Nookworks' Sealed Retort: nookworks_maps)
    cell = "nookworks:electrolytic_cell"
    for name, rod, unlock in (("iron_electrode", iron, [cell]), ("graphite_electrode", f"{NS}:graphite", [cell, f"{NS}:graphite"]),
                              ("diamond_electrode", "minecraft:diamond", [cell]),
                              ("velarium_electrode", "#c:ingots/velarium", [cell, "#c:ingots/velarium"])):
        shaped(name, ["  B", " R ", "R  "], {"B": brass, "R": rod}, unlock=unlock)
    steelworks(iron, copper, brass, redstone, plain_chassis, pipe)
    # the Storage Terminal: a glass screen over the Reinforced Machine Chassis, chests beside it for what it reaches, redstone
    # below (the machine grammar); the Storage Cable: copper cores in iron, sixteen to a craft - shown with the terminal, or
    # with the chassis it is built on (not with any chest: every new world has one)
    shaped("storage_terminal", ["IGI", "KXK", "IRI"], {"I": iron, "G": "minecraft:glass_pane", "K": "#c:chests/wooden", "X": chassis,
                                                      "R": redstone}, unlock=[chassis, f"{NS}:storage_cable"])
    shaped("storage_cable", ["NNN", "CCC", "NNN"], {"N": "minecraft:iron_nugget", "C": copper}, count=16,
           unlock=[f"{NS}:storage_terminal", chassis])
    # the Stock Sensor: a comparator - what reads a count off a container - over a length of Storage Cable, in a case of
    # steel nuggets, as the terminal is of the steel age; with the steelworks switched off (no steel to be had), of iron
    # nuggets. Shown with the cable or the terminal it is set on
    sensor = {"Q": "minecraft:comparator", "E": f"{NS}:storage_cable"}
    shaped("stock_sensor", ["NQN", "NEN"], {"N": "#c:nuggets/steel", **sensor}, unlock=[f"{NS}:storage_cable", f"{NS}:storage_terminal"],
           need=(part_on("steelworks"),))
    shaped("stock_sensor_from_iron", ["NQN", "NEN"], {"N": "minecraft:iron_nugget", **sensor}, result="stock_sensor",
           unlock=[f"{NS}:storage_cable", f"{NS}:storage_terminal"], need=(instead_of("stock_sensor"),))
    # the Signal Display: a glowing screen - a pane over glowstone - in a case of steel nuggets, redstone at each side
    # to read by; of iron nuggets with the steelworks switched off. Shown with redstone
    display = {"G": "minecraft:glass_pane", "L": "minecraft:glowstone_dust", "R": "minecraft:redstone"}
    shaped("signal_display", ["NGN", "RLR", "NNN"], {"N": "#c:nuggets/steel", **display}, unlock=["minecraft:redstone"],
           need=(part_on("steelworks"),))
    shaped("signal_display_from_iron", ["NGN", "RLR", "NNN"], {"N": "minecraft:iron_nugget", **display}, result="signal_display",
           unlock=["minecraft:redstone"], need=(instead_of("signal_display"),))
    # the Monitor: a screen of white cloth behind glass on a slim iron frame, four at a time; its controller a small box
    # of iron round glass, copper and redstone - the screen shown to whoever has the controller, the controller to whoever
    # has a screen, a photo to show (Nookworks' Poster) or the cable that powers it (it shows text and signs too, so the
    # cable is the way in for a player with no photos), not to everyone with wool or glass
    shaped("monitor_screen", ["WGW", "WGW", "NRN"], {"W": "minecraft:white_wool", "G": "minecraft:glass_pane", "N": "minecraft:iron_nugget",
                                                     "R": redstone}, count=4, unlock=[f"{NS}:monitor_controller"])
    shaped("monitor_controller", ["IGI", "CRC", "III"], {"I": iron, "G": "minecraft:glass_pane", "C": copper, "R": redstone},
           unlock=[f"{NS}:monitor_screen", "nookworks:poster", cable])
    # the Audio Cable: the Wire Drawer's copper wire sheathed in dried kelp (as the Wire Coil is bound), sixteen to a craft
    # as the Storage Cable is - shown with the controller it leads to, or with the wire
    shaped("audio_cable", ["KKK", "WWW", "KKK"], {"K": "minecraft:dried_kelp", "W": f"{NS}:copper_wire"}, count=16,
           unlock=[f"{NS}:monitor_controller", f"{NS}:copper_wire"], need=(part_on("wire_drawer"),))
    # with the Wire Drawer switched off, or not to be built (way_round), copper ingots sheathed by hand, half as many to a
    # craft, so a pack that leaves the machine out keeps the Monitor's sound page (cli-team review 2026-12-05)
    shaped("audio_cable_from_ingots", ["KKK", "CCC", "KKK"], {"K": "minecraft:dried_kelp", "C": copper}, count=8,
           result="audio_cable", unlock=[f"{NS}:monitor_controller"], need=by_hand)
    end_game_parts(copper, by_hand)
    quarry_units()


def not_had(part, item):
    """The condition of a stand-in for {@code item} of ours, of {@code part}: kept while the part is switched off, or while
    the item cannot be had, a thing of Nookworks' under it left out (the item itself, not its machine's recipe: the Tar
    Still runs only under Nookworks' tower, which its recipe does not name, U1-1)."""
    under = sorted(UNDER[f"{NS}:{item}"])
    off = part_off(part)
    return off if not under else {"type": "neoforge:or", "values": [off, {"type": "neoforge:not", "value": available(under)}]}


def quarry_units():
    """What a Quarry's drops are set with, in place of enchanted books (the user, 2026-12-20: 「他の機械との整合性もあるし、
    何よりパクリだから」; the recipes as put to them, 「いいよ、そのレシピで作って」): the Cutting Unit, its saw the Diamond Wire -
    Steel Wire set with a diamond's grit by hand, then plated fast in Nookworks' Electrolytic Cell (ELECTROLYSIS) - on four
    sides, its Armature between two Precision Bearings, held in Hardened Steel; and the Ore Dressing Unit, as an ore is
    dressed - velarium to crush it, creosote oil to float it (its bucket given back), a Forged Rotor between two Precision
    Bearings to stir it, Nookworks' Brass Mesh to screen it, an Armature to drive it. With no creosote oil to be had (the
    coal tar part off, or no tower for its still) a slime ball stands in for it, as it does for the Magnetic Tape's pitch."""
    wire, loose, bearing, motor = f"{NS}:diamond_wire", f"{NS}:unplated_diamond_wire", f"{NS}:precision_bearing", f"{NS}:armature"
    shapeless("unplated_diamond_wire", [f"{NS}:steel_wire", "minecraft:diamond"], unlock=[f"{NS}:steel_wire", f"{NS}:quarry"])
    shaped("cutting_unit", ["WBW", "HMH", "WBW"], {"W": wire, "B": bearing, "H": f"{NS}:hardened_steel", "M": motor},
           unlock=[wire, f"{NS}:quarry"])
    dressing = {"V": "#c:ingots/velarium", "B": bearing, "R": f"{NS}:forged_rotor", "S": "nookworks:brass_mesh", "M": motor}
    shaped("ore_dressing_unit", ["VOV", "BRB", "SMS"], {"O": f"{NS}:creosote_oil_bucket", **dressing},
           unlock=[f"{NS}:creosote_oil_bucket", f"{NS}:quarry"],
           need=(lambda: {"type": "neoforge:not", "value": not_had("coal_tar", "creosote_oil_bucket")},))
    shaped("ore_dressing_unit_with_slime", ["VOV", "BRB", "SMS"], {"O": "minecraft:slime_ball", **dressing}, result="ore_dressing_unit",
           unlock=[f"{NS}:quarry"], need=(lambda: not_had("coal_tar", "creosote_oil_bucket"),))


def end_game_parts(copper, by_hand):
    """The end-game parts (DECISIONS, "End-game parts, 0.3.0"): made with the add-on's own machines - the Wire Drawer's
    Steel Wire (WIRE_DRAWING), the quench's Hardened Steel, Nookworks' Compressor's Forged Rotor (machine.Renewables, under
    a netherite or velarium gear) - and by hand. Each shown with what it is made of, or what it goes into."""
    hard, wire, balls, races = f"{NS}:hardened_steel", f"{NS}:steel_wire", f"{NS}:steel_balls", f"{NS}:bearing_races"
    bearing = f"{NS}:precision_bearing"
    # Steel Balls: a Steel Wire cut by hand into four, a sixteenth of an ingot each; with the Wire Drawer switched off, or
    # not to be built (way_round), a steel nugget rolled into one by hand
    shapeless("steel_balls", [wire], count=4, unlock=[wire, bearing], need=(part_on("wire_drawer"),))
    shapeless("steel_balls_from_nuggets", ["#c:nuggets/steel"], result="steel_balls", unlock=["#c:nuggets/steel", bearing], need=by_hand)
    # Bearing Races: Hardened Steel turned into rings, in a ring - eight, a race a quenched ingot
    shaped("bearing_races", ["HHH", "H H", "HHH"], {"H": hard}, count=8, unlock=[hard, bearing])
    # the Precision Bearing: two races, outer and inner, steel balls between them either side, Graphite for its lubricant
    # - two Hardened Steel and an eighth of an ingot's balls a bearing
    shaped("precision_bearing", [" R ", "BGB", " R "], {"R": races, "B": balls, "G": f"{NS}:graphite"}, unlock=[races, balls])
    # the Armature (renamed from the High-Speed Motor, its old id an alias - TecItems): a Hardened Steel core
    # wound in copper wire (six, an ingot and a half), its shaft on two Precision Bearings at either end - a motor's
    # wound rotor, no whole Motor in it (the user, 2026-11-03); with the Wire Drawer switched off or not to be built,
    # copper ingots in the wire's place (as the Wire Coil by hand)
    shaped("armature", ["WBW", "WHW", "WBW"], {"W": f"{NS}:copper_wire", "B": bearing, "H": hard},
           unlock=[bearing, hard], need=(part_on("wire_drawer"),))
    shaped("armature_from_ingots", ["CBC", "CHC", "CBC"], {"C": copper, "B": bearing, "H": hard},
           result="armature", unlock=[bearing, hard], need=by_hand)
    # Magnetic Tape: Iron Dust - its oxide is what a tape records on - bound with Pitch onto Nookworks' Fine Paper, four
    # reels a craft; where Fine Paper cannot be had (Nookworks' printing left out), vanilla paper in its place; and where
    # no Pitch can be had (the coal tar part switched off, or its Tar Still not to be built) a slime ball binds it instead,
    # as the other stand-ins stand in for what a part left out takes away
    fine = "nookworks:fine_paper"
    no_fine = {"type": "neoforge:not", "value": available([fine])}

    def no_pitch():
        return not_had("coal_tar", "pitch")

    pitch_had = (lambda: {"type": "neoforge:not", "value": no_pitch()},)
    slime_instead = (no_pitch,)
    for name, paper, need in (("magnetic_tape", fine, ()), ("magnetic_tape_from_paper", "minecraft:paper", (no_fine,))):
        shaped(name, ["FDF", "DPD", "FDF"], {"F": paper, "D": "#c:dusts/iron", "P": f"{NS}:pitch"}, count=4, result="magnetic_tape",
               unlock=[f"{NS}:iron_dust", f"{NS}:pitch"] + ([fine] if paper == fine else []), need=need + pitch_had)
        shaped(name + "_with_slime", ["FDF", "DPD", "FDF"], {"F": paper, "D": "#c:dusts/iron", "P": "minecraft:slime_ball"}, count=4,
               result="magnetic_tape", unlock=[f"{NS}:iron_dust"] + ([fine] if paper == fine else []), need=need + slime_instead)


def steelworks(iron, copper, brass, redstone, plain_chassis, pipe):
    """The steelworks' recipes: its machines on Nookworks' own chassis, steel's forms, what steel makes more of, the
    Reinforced Machine Chassis (and its stand-in with the steelworks switched off), the tar still and the decoration."""
    # what is built of steel takes any mod's steel (the common tags); what steel makes more of than iron does takes the
    # add-on's own only, so another mod's cheap steel does not drive the doubling
    steel, nugget, block = "#c:ingots/steel", "#c:nuggets/steel", "#c:storage_blocks/steel"
    own_steel, own_nugget = f"{NS}:steel_ingot", f"{NS}:steel_nugget"
    bricks = "minecraft:nether_bricks"
    # the brick furnaces' doors: a steel door with a sight glass (glass) in an iron frame, a blast furnace (vanilla's) or a
    # furnace for the heat - the bricks themselves are built round them, not crafted in
    shaped("coke_oven", ["IGI", "BFB", "IBI"], {"I": iron, "G": "minecraft:glass", "B": bricks, "F": "minecraft:furnace"},
           unlock=["minecraft:coal", bricks])
    shaped("blast_furnace", ["IGI", "BFB", "IBI"], {"I": iron, "G": "minecraft:glass", "B": bricks, "F": "minecraft:blast_furnace"},
           unlock=[f"{NS}:coke", bricks])
    # where they give out at a side (steel.FurnacePorts), all had before steel: the Coke Pusher's ram a piston in iron,
    # bolted on with nether brick; the Iron Tap a firebrick in its iron plate and runner, the Slag Notch one in its copper
    # cooling ring
    shaped("coke_pusher", ["NIN", "IPI", "NIN"], {"N": "minecraft:nether_brick", "I": iron, "P": "minecraft:piston"},
           unlock=[f"{NS}:coke_oven"])
    shaped("iron_tap", ["IBI"], {"I": iron, "B": bricks}, unlock=[f"{NS}:blast_furnace"])
    shaped("slag_notch", ["CBC"], {"C": copper, "B": bricks}, unlock=[f"{NS}:blast_furnace"])
    # the Sinter Machine: its grate (iron bars) over burners (a blast furnace), copper for its electric heat
    shaped("sinter_machine", ["CRC", "CXC", "CFC"], {"C": copper, "R": "minecraft:iron_bars", "X": plain_chassis, "F": "minecraft:blast_furnace"},
           unlock=[plain_chassis, f"{NS}:iron_dust", f"{NS}:limestone_powder"])
    # the Lime Kiln: a shaft of firebrick charged from the top (a hopper), fired electrically over a furnace's hearth, in
    # copper, on Nookworks' chassis
    shaped("lime_kiln", ["BHB", "BXB", "CFC"], {"B": bricks, "H": "minecraft:hopper", "X": plain_chassis, "C": copper, "F": "minecraft:furnace"},
           unlock=[plain_chassis, f"{NS}:limestone_lump"])
    # the Converter: a vessel (a cauldron) on trunnions over a blower (a Drive Wheel), in iron
    shaped("converter", ["ICI", "WXW", "IRI"], {"I": iron, "C": "minecraft:cauldron", "W": "nookworks:drive_wheel", "X": plain_chassis,
                                                 "R": redstone}, unlock=[plain_chassis, f"{NS}:pig_iron"])
    # the Arc Furnace: a cauldron for its hearth, its electrodes' copper busbars and their clamp in brass
    shaped("arc_furnace", ["BCB", "KXK", "KRK"], {"B": brass, "C": "minecraft:cauldron", "K": copper, "X": plain_chassis, "R": redstone},
           unlock=[plain_chassis, "nookworks:scrap"])
    # the Desulfurizer: a scrubber stack - a chimney of iron round a cauldron of its wash, a pipe for the water
    shaped("desulfurizer", ["I I", "ICI", "IPI"], {"I": iron, "C": "minecraft:cauldron", "P": pipe}, unlock=["nookworks:generator"])
    # the Tar Still: a still's pot (a cauldron) on Nookworks' chassis, piped, heated electrically in copper
    shaped("tar_still", ["CKC", "PXP", "CRC"], {"C": copper, "K": "minecraft:cauldron", "P": pipe, "X": plain_chassis, "R": redstone},
           unlock=[plain_chassis, f"{NS}:coal_tar_bucket", "nookworks:distillation_column"])
    # the Dye Works, of the still's era and kind: its vat (a cauldron) between the glass of its sight window, on Nookworks'
    # own chassis between the copper pipes its benzene and methanol come in by, heated electrically in copper as the still
    # is; shown to whoever has the chassis, the still or its benzene
    shaped("dye_works", ["GKG", "PXP", "CRC"], {"G": "#c:glass_blocks", "K": "minecraft:cauldron", "P": pipe, "X": plain_chassis,
                                                 "C": copper, "R": redstone},
           unlock=[plain_chassis, f"{NS}:tar_still", f"{NS}:benzene_bucket", f"{NS}:benzene_bottle"])
    # steel's forms, as iron's
    shaped("steel_block", ["SSS", "SSS", "SSS"], {"S": own_steel}, unlock=[own_steel])
    shapeless("steel_ingot_from_block", [f"{NS}:steel_block"], count=9, result="steel_ingot", unlock=[f"{NS}:steel_block"])
    shaped("steel_ingot_from_nuggets", ["NNN", "NNN", "NNN"], {"N": own_nugget}, result="steel_ingot", unlock=[own_nugget])
    shapeless("steel_nugget", [own_steel], count=9, unlock=[own_steel])
    # the Reinforced Machine Chassis: Nookworks' chassis pattern in steel - steel at its corners, coal between, a steel
    # block at its heart; with the steelworks switched off (no steel to be had) Nookworks' chassis and iron make it
    shaped("reinforced_machine_chassis", ["SCS", "CBC", "SCS"], {"S": steel, "C": "#minecraft:coals", "B": block},
           unlock=[steel, plain_chassis], need=(part_on("steelworks"),))
    shaped("reinforced_machine_chassis_from_iron", ["ICI", "CXC", "ICI"], {"I": iron, "C": "#minecraft:coals", "X": plain_chassis},
           result="reinforced_machine_chassis", unlock=[plain_chassis], need=(instead_of("reinforced_machine_chassis"),))
    # the decoration: rolled steel, six H-beams of three ingots' web and flanges; catwalks of steel grating and rails
    shaped("h_beam", ["SSS", " S ", "SSS"], {"S": steel}, count=6, unlock=[steel])
    # the brace between beams: three ingots corner to corner, as it runs, six of them - half an ingot's angle each
    shaped("steel_brace", ["  S", " S ", "S  "], {"S": steel}, count=6, unlock=[steel])
    # primed red-brown: eight beams round a red dye, as vanilla stains eight blocks of glass with one dye
    shaped("primed_h_beam", ["BBB", "BDB", "BBB"], {"B": f"{NS}:h_beam", "D": "#c:dyes/red"}, count=8, unlock=[f"{NS}:h_beam"])
    # the Heavy Hammer (the user, 2026-11-05): a Block of Tempered Velarium for its head, a Weighted Core under it, on
    # Nookworks' Reinforced Rod; the block nine tempered ingots; the core a block of steel bound in Hardened
    # Steel round a tempered ingot's weight
    tempered = "nookworks:tempered_velarium_ingot"
    shaped("tempered_velarium_block", ["III", "III", "III"], {"I": tempered}, unlock=[tempered])
    tempered_ingots()
    shaped("weighted_core", ["HBH", "BIB", "HBH"], {"H": f"{NS}:hardened_steel", "B": f"{NS}:steel_block", "I": tempered},
           unlock=[tempered])
    shaped("heavy_hammer", ["V", "C", "R"], {"V": f"{NS}:tempered_velarium_block", "C": f"{NS}:weighted_core", "R": "nookworks:reinforced_rod"},
           unlock=[f"{NS}:weighted_core"])
    # the Large Quarry, the Quarry grown (the user, 2026-12-04: 「そのレシピで作っていいよ」, of the draft put to them): the
    # Quarry it grows from in the middle, Nookworks' Velarium Pickaxe on top for its bit, the Quarry's two units beside it
    # - it digs plain, with Silk Touch or with Fortune, whichever it is set to - the Chunk Loader under it for its map and
    # the chunks it keeps, four Tempered Velarium Ingots at the corners - an end-game machine; its pace is the power fed in
    # (the pickaxe and the units since 2026-12-20, the user's: 「大型クァーリーのレシピにユニットを入れたい」「ヴェラリウムのツルハシを要求
    # していいんじゃない？」; a netherite pickaxe and two Weighted Cores before). Shown to whoever has a Quarry
    shaped("large_quarry", ["VNV", "CQO", "VLV"], {"V": tempered, "N": "nookworks:velarium_pickaxe", "C": f"{NS}:cutting_unit",
                                                  "O": f"{NS}:ore_dressing_unit", "Q": f"{NS}:quarry", "L": f"{NS}:chunk_loader"},
           unlock=[f"{NS}:quarry"])
    # the Reinforced Mob Bottle: Nookworks' Mob Bottle cased in four Fine Glass, as a bottle is blown of glass - still a
    # Mob Bottle, marked so (dev.nooktech.glass.ReinforcedMobBottle), so not a recipe of the add-on's own items: written
    # by reinforced_bottle(), after the recipes here (main)
    # its pane, sixteen of six, as vanilla's
    shaped("fine_glass_pane", ["GGG", "GGG"], {"G": f"{NS}:fine_glass"}, count=16, unlock=[f"{NS}:fine_glass"])
    shaped("catwalk", ["N N", "SSS"], {"N": nugget, "S": steel}, count=6, unlock=[steel])
    # its stairs of six catwalks as vanilla's stairs of six blocks, four of them; its ladder in vanilla's ladder's shape of
    # steel nuggets - thin bar, as the catwalk's rail takes nuggets - three, as vanilla's of sticks
    shaped("steel_stairs", ["C  ", "CC ", "CCC"], {"C": f"{NS}:catwalk"}, count=4, unlock=[f"{NS}:catwalk"])
    shaped("steel_ladder", ["N N", "NNN", "N N"], {"N": nugget}, count=3, unlock=[steel, nugget])
    # the Large Experience Tank: Nookworks' Experience Tank in a steel vessel, glass for its windows - sixteen times the
    # tank in one block (the user, 2026-11-03)
    shaped("large_experience_tank", ["SGS", "STS", "SGS"], {"S": steel, "G": "#c:glass_blocks", "T": "nookworks:experience_tank"},
           unlock=[steel, "nookworks:experience_tank"])
    # the lava line (the user, 2026-12-26): a pipe of steel lined with firebrick - a Nether Brick between two ingots, six
    # of it, as Nookworks' Copper Pipe is six of three ingots - and a tank, a steel vessel lined with Nether Bricks round
    # the glass of its windows
    shaped("lava_pipe", ["SNS"], {"S": steel, "N": "minecraft:nether_brick"}, count=6, unlock=[steel, f"{NS}:arc_furnace"])
    shaped("lava_tank", ["SNS", "NGN", "SNS"], {"S": steel, "N": "minecraft:nether_bricks", "G": "#c:glass_blocks"},
           unlock=[steel, f"{NS}:lava_pipe"])
    # the Solar Trough: panes for its mirrors, copper for its receiver tube, steel for its pedestal and frame, Nookworks'
    # Motor for its dynamo (the user, 2026-12-02)
    shaped("solar_trough", ["GGG", "SCS", "SMS"], {"G": "#c:glass_panes", "S": steel, "C": copper, "M": "nookworks:motor"},
           unlock=[steel, "nookworks:motor"])
    # what steel makes more of than iron (the user, 2026-10-28: 「鋼鉄を作るモチベーションになり得ます」): rails, chains, bars,
    # doors and trapdoors at twice iron's count. Their results are vanilla's, so they are written here, not by shaped()
    for name, pattern, key, result, count in (
            ("rail_from_steel", ["S S", "SXS", "S S"], {"S": own_steel, "X": "minecraft:stick"}, "minecraft:rail", 32),
            ("chain_from_steel", ["N", "S", "N"], {"N": own_nugget, "S": own_steel}, "minecraft:iron_chain", 2),
            ("iron_bars_from_steel", ["SSS", "SSS"], {"S": own_steel}, "minecraft:iron_bars", 32),
            ("iron_door_from_steel", ["SS", "SS", "SS"], {"S": own_steel}, "minecraft:iron_door", 6),
            ("iron_trapdoor_from_steel", ["SS", "SS"], {"S": own_steel}, "minecraft:iron_trapdoor", 2)):
        terms = conditions("steelworks")
        write(DATA / NS / "recipe" / f"{name}.json", {"neoforge:conditions": terms, "type": "minecraft:crafting_shaped",
                                                       "category": "misc", "pattern": pattern, "key": key,
                                                       "result": {"id": result, "count": count}})
        RECIPES[name] = ("misc", terms, [own_steel])
    # slag with sand and gravel makes concrete powder twice over (slag cement)
    for colour in ("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue",
                   "brown", "green", "red", "black"):
        name = f"{colour}_concrete_powder_from_slag"
        terms = conditions("steelworks")
        write(DATA / NS / "recipe" / f"{name}.json", {"neoforge:conditions": terms, "type": "minecraft:crafting_shapeless",
                                                       "category": "building",
                                                       "ingredients": [f"minecraft:{colour}_dye", f"{NS}:slag", f"{NS}:slag", "#c:sands",
                                                                       "#c:sands", "#c:sands", "#c:sands", "minecraft:gravel",
                                                                       "minecraft:gravel"],
                                                       "result": {"id": f"minecraft:{colour}_concrete_powder", "count": 16}})
        RECIPES[name] = ("building", terms, [f"{NS}:slag"])
    # coal dust as a black dye: the add-on's Crusher grinds coal to dust in place of Nookworks' coal-to-dye (the user:
    # crushed coal should be coal dust), so the dye is still had from coal, one for one (DECISIONS, "0.3.0's content")
    terms = conditions("steelworks")
    write(DATA / NS / "recipe" / "black_dye_from_coal_dust.json", {"neoforge:conditions": terms, "type": "minecraft:crafting_shapeless",
                                                                   "category": "misc", "ingredients": [f"{NS}:coal_dust"],
                                                                   "result": {"id": "minecraft:black_dye", "count": 1}})
    RECIPES["black_dye_from_coal_dust"] = ("misc", terms, [f"{NS}:coal_dust"])
    iron_from_dust()


def iron_from_dust():
    """Iron Dust smelted into an Iron Ingot, one for one, in a furnace (200 ticks) and a blast furnace (100), as raw iron
    is (the user, 2026-11-03, reversing the round's review of 2026-10-29, which kept the dust the Sinter Machine's only:
    Nookworks' Crusher grinding a raw iron into two dust now doubles it this way too). Ours only by name - another mod's
    iron dust smelts by its own recipe. Written here, not by recipe(): its result is vanilla's."""
    for name, kind, ticks in (("iron_ingot_from_smelting_iron_dust", "minecraft:smelting", 200),
                              ("iron_ingot_from_blasting_iron_dust", "minecraft:blasting", 100)):
        terms = conditions("steelworks")
        write(DATA / NS / "recipe" / f"{name}.json", {"neoforge:conditions": terms, "type": kind, "category": "misc",
                                                       "ingredient": f"{NS}:iron_dust", "result": {"id": "minecraft:iron_ingot"},
                                                       "experience": 0.35, "cookingtime": ticks})
        RECIPES[name] = ("misc", terms, [f"{NS}:iron_dust"])


def heating():
    """A Steel Ingot heated red-hot (dev.nooktech.quench) in Nookworks' own recipe types, as it heats its Velarium Ingot:
    nookworks:heating in a furnace or its Electric Furnace, nookworks:blast_heating in a blast furnace - 200 ticks either,
    the result stamped as it comes out (Nookworks' heated_at). A red-hot one that has cooled where nothing looked at it
    heats again. Written here, not by recipe(): a red-hot ingot is no thing for the Recycler's map. Behind what steel stands
    on of Nookworks' (UNDER, so written once it is known): with that left out the ingot is hidden, and no recipe makes it."""
    for name, kind in (("red_hot_steel_ingot", "nookworks:heating"), ("red_hot_steel_ingot_from_blasting", "nookworks:blast_heating")):
        under_steel = sorted(UNDER[f"{NS}:steel_ingot"])
        terms = conditions("steelworks") + ([available(under_steel)] if under_steel else [])
        write(DATA / NS / "recipe" / f"{name}.json", {"neoforge:conditions": terms, "type": kind, "category": "misc",
                                                       "ingredient": [f"{NS}:steel_ingot", f"{NS}:red_hot_steel_ingot"],
                                                       "result": {"id": f"{NS}:red_hot_steel_ingot"}, "experience": 0.0,
                                                       "cookingtime": 200})
        RECIPES[name] = ("misc", terms, [f"{NS}:steel_ingot"])


# what the add-on makes in Nookworks' machines, by their data maps (merged into Nookworks' own), each entry behind its
# part's condition: graphite is a block of coal baked sealed from the air in the Sealed Retort, which makes brass too
# (the electrodes' terminals). Not in a blast furnace: a blasting recipe for coal blocks sent the blast furnace's usual
# fuel into its top slot on a shift-click.
RETORTING = {"minecraft:coal_block": {"byproduct": f"{NS}:graphite", "count": 2, "experience": 0.2}}
# Fine Glass (the user, 2026-11-05: 「単に砂を焼くのではなく、今ある機械で、それらしい上質なガラスの工程を」): quartz - silica
# with none of sand's iron, which tints glass green - melted with caustic soda for its flux (Nookworks' Electrolytic Cell)
# and limestone powder to make it hard (the add-on's Crusher work), a soda-lime glass, in the Sealed Retort, whose closed
# vessel keeps the fire's ash and soot out of the melt
GLASS_RETORTING = {"minecraft:quartz": {"byproduct": f"{NS}:fine_glass", "count": 2,
                                        "reagents": ["nookworks:caustic_soda", f"{NS}:limestone_powder"], "experience": 0.3}}
# the coal tar's cuts in the Sealed Retort: pitch baked sealed from the air is coked, as needle coke is, then graphitized
# at a white heat - the better way to graphite, a pitch a graphite; creosote oil cracked in it leaves carbon black, the
# black dye's pigment, as carbon-black oil does, its container given back
TAR_RETORTING = {f"{NS}:pitch": {"byproduct": f"{NS}:graphite", "count": 1, "experience": 0.2},
                 f"{NS}:creosote_oil_bucket": {"byproduct": "minecraft:black_dye", "count": 8, "remainder": "minecraft:bucket",
                                               "experience": 0.2},
                 f"{NS}:creosote_oil_bottle": {"byproduct": "minecraft:black_dye", "count": 2, "remainder": "minecraft:glass_bottle",
                                               "experience": 0.05}}
# what the add-on has Nookworks' Crusher grind (merged into its map, the same keys taking ours): calcite and dripstone to
# limestone powder, no longer to bone meal (the user, 2026-10-28: 「方解石から骨粉、というルートは正直いらない」), as many as the
# bone meal they gave
CRUSHING = {"minecraft:calcite": {"result": f"{NS}:limestone_powder", "count": 4},
            "minecraft:dripstone_block": {"result": f"{NS}:limestone_powder", "count": 4},
            "minecraft:pointed_dripstone": {"result": f"{NS}:limestone_powder"},
            # and the steelworks' own, each product with a use (DECISIONS, "0.3.0's content"): slag to two Slag Powder - a
            # glassy lump ground fine goes a long way as fertilizer, as a bone gives three bone meal, and a slag comes only
            # every second pig iron; coke to one Coke Breeze, the fines it is, since a breeze is a third Sinter in the
            # Sinter Machine (two would make that sinter cheaper than the coke it took); coal to one Coal Dust, pressed nine into nine
            # Briquettes - taking the black dye Nookworks gave for coal, which charcoal still gives
            f"{NS}:slag": {"result": f"{NS}:slag_powder", "count": 2},
            f"{NS}:coke": {"result": f"{NS}:coke_breeze"},
            # no Scrap: a scrap is half the metal it came of (Nookworks' Recycler), and this map gives at least one of a
            # thing for one - an iron door's steel came back half as much again each time round the Recycler and the
            # Sinter Machine (r21 review, X09-1). Two Scrap an Iron Dust, in the Centrifuge (the user, 2026-11-06)
            "minecraft:coal": {"result": f"{NS}:coal_dust"}}
# 26.4's calcite blocks, which Nookworks' 26.4 Crusher grinds to bone meal as it did calcite: limestone powder as their
# calcite is (the user, 2026-12-09: 「なんで磨いた石が砕けないんだっけか？砕けてもよさそうな気がするけど…」; Nookworks grinds a
# polished stone to what its stone gives). Each kept only where the game has it (26.3 has none), so the one file serves
# both editions; the guide, one for both, leaves them out
CRUSHING_26_4 = {item: {"result": f"{NS}:limestone_powder", "count": 4}
                 for item in ("minecraft:calcite_pillar", "minecraft:polished_calcite", "minecraft:polished_calcite_bricks")}
# the electrodes' durability counts electrolyses (they wear out by design): Nookworks' Repair Box leaves them be
NOT_REPAIRABLE = (f"{NS}:iron_electrode", f"{NS}:graphite_electrode", f"{NS}:diamond_electrode")

# What Nookworks' Recycler takes of the add-on's, by Nookworks' own rule (its DECISIONS, "Recycling"; tools/
# gen_recycling.py): the iron, copper and gold a thing took, worked out below from its recipe - Nookworks' and vanilla's
# parts at their entries in Nookworks' map (a Machine Chassis 13, a Sifter 12.38, a Drive Wheel 0.72, a hopper 5), the
# add-on's at theirs, a wire at the quarter ingot it was drawn from; zinc is not counted. Left out, as Nookworks leaves its
# own out: anything with brass, velarium or a diamond in it (the outlet, the electrodes, the Wire Drawer's die, the
# Arc Furnace), what holds a liquid or experience in its item (the Enchanter, the Tar Still), what is mostly wood or brick (the
# Feeder, as Nookworks' Rice Polisher; the Utility Pole), and materials (graphite, the wires, steel's block and nugget).
METAL = {"minecraft:iron_ingot": 1, "minecraft:iron_nugget": 1 / 9, "#c:ingots/iron": 1, "#c:ingots/copper": 1,
         "minecraft:copper_ingot": 1, "minecraft:gold_ingot": 1, "#c:ingots/gold": 1,
         # steel is iron, a little carbon in it: an ingot's worth (the steelworks' machines' recipes name it)
         f"{NS}:steel_ingot": 1, f"{NS}:steel_nugget": 1 / 9, f"{NS}:steel_block": 9, "#c:ingots/steel": 1, "#c:nuggets/steel": 1 / 9,
         "#c:storage_blocks/steel": 9,
         # Hardened Steel is a steel ingot quenched: an ingot's worth
         f"{NS}:hardened_steel": 1,
         # the end-game parts' materials, at what they took (none of them recycled themselves: MOSTLY_NOT_METAL): a Steel
         # Ball a sixteenth of an ingot (a wire's quarter in four), a race a Hardened Steel, the Forged Rotor its nine (made
         # in the Compressor, so no recipe tells it), the tape none worth taking
         f"{NS}:steel_balls": 1 / 16, f"{NS}:bearing_races": 1, f"{NS}:forged_rotor": 9, f"{NS}:magnetic_tape": 0}
# (Nookworks' tempered velarium as its plain: the Weighted Core, a velarium thing, gave twenty scrap for its ingot - r21 review, X09-4)
NOT_RECYCLED = ("#c:ingots/brass", "#c:ingots/velarium", "nookworks:tempered_velarium_ingot", "minecraft:diamond", "minecraft:diamond_pickaxe",
                f"{NS}:diamond_wire")
# and materials, which Nookworks keeps out (no iron block or nugget in its map): the steel block and nugget
MOSTLY_NOT_METAL = ("feeder", "utility_pole", "steel_block", "steel_nugget", "steel_balls", "bearing_races", "magnetic_tape")


def nookworks_recycling():
    with zipfile.ZipFile(NOOKWORKS_JAR) as jar:
        return {item: entry["metal"] for item, entry in json.loads(jar.read("data/nookworks/data_maps/item/recycling.json"))["values"].items()}


def recycling():
    """The Recycler's entries for the add-on's things: its name -> the metal it took, rounded as Nookworks rounds."""
    known = nookworks_recycling()
    drawn = {entry["result"]: 1 / entry["count"] for entry in WIRE_DRAWING.values()}  # a wire: its share of one ingot
    crafted = {result for result, _, _ in MADE.values()}
    ours = {}

    def metal(item):
        """The metal in {@code item}, or None for a thing of ours with a recipe that is left out (or not worked out yet)."""
        if item in METAL:
            return METAL[item]
        if item in known:
            return known[item]
        if item in drawn:
            return drawn[item]
        if item.startswith(f"{NS}:"):
            name = item.split(":")[1]
            return ours.get(name) if name in crafted else 0  # graphite, made in a Nookworks machine of coal: none
        return 0

    for _ in range(len(MADE)):  # until every thing made of things of ours is worked out after them
        for name, (result, count, takes) in MADE.items():
            if name != result or result in KEEPS_FLUIDS or result in MOSTLY_NOT_METAL or any(item in NOT_RECYCLED for item in takes):
                continue  # its own recipe only, not a way round a machine switched off
            each = [metal(item) for item in takes]
            if all(value is not None for value in each) and sum(each) > 0:
                value = round(sum(each) / count, 2)
                ours[result] = int(value) if value == int(value) else value
    return dict(sorted(ours.items()))


# what the Wire Drawer draws (its own map, nooktech:wire_drawing, which a datapack can change): any ingot of the common
# copper and iron tags, so another mod's copper draws too, into four wires
WIRE_DRAWING = {"#c:ingots/copper": {"result": f"{NS}:copper_wire", "count": 4},
                "#c:ingots/iron": {"result": f"{NS}:iron_wire", "count": 4},
                # steel as iron: four wires an ingot, any mod's steel (the end-game parts' Steel Balls are cut of it)
                "#c:ingots/steel": {"result": f"{NS}:steel_wire", "count": 4}}
# the speed gears (nooktech:speed_gears, DECISIONS: the factors as proposed, adjustable later): a machine's pace and a
# working tick's power; a Long Hopper intake's sending interval, batch and ticks along a pipe (no pick-up reach: it picks
# up over its own funnel only, the user, 2026-11-25)
SPEED_GEARS = {"gold": (2, 2.4, 4, 1, 4), "diamond": (4, 5.6, 2, 1, 2), "netherite": (8, 12.8, 1, 4, 1),
               "velarium": (16, 32, 1, 64, 0)}
# the electrodes (nooktech:electrodes): the Electrolytic Cell's pace and a working tick's power, as the gears'
ELECTRODES = {"iron": (2, 2.4), "graphite": (4, 5.6), "diamond": (8, 12.8), "velarium": (16, 32)}


# what Nookworks' Electrolytic Cell makes of the add-on's things: a diamond's grit plated fast to its Steel Wire, in as much
# water as a raw zinc's run
ELECTROLYSIS = {f"{NS}:unplated_diamond_wire": {"result": f"{NS}:diamond_wire", "water": 250}}


# what the Arc Furnace melts into lava (its own map, nooktech:arc_melting, which a datapack or another mod can add to
# or change - the user, 2026-12-26): any cobblestone and any stone of the common tags, another mod's too, and the add-on's
# Slag, 40 mB each - 25 a bucket. An entry may give "ticks" of its own; without, the time is the lava's at
# dev.nooktech.steel.ArcMelting.FE_PER_MB, which is more than Nookworks' Generator gets back out of it
ARC_MELTING = {"#c:cobblestones": {"lava": 40}, "#c:stones": {"lava": 40}, f"{NS}:slag": {"lava": 40}}


def own_maps():
    # what sifting soul soil turns up once in a long while (dev.nooktech.sifter.SoulSoilFinds: the game's own things to
    # collect, the lot together under 0.05 % a block - the user, 2026-11-23): on Nookworks' two tables for soul soil
    write(DATA / NS / "loot_modifiers/soul_soil_finds.json", {
        "type": "nooktech:soul_soil_finds",
        "condition": {"type": "minecraft:any_of", "terms": [
            {"type": "neoforge:loot_table_id", "loot_table_id": "nookworks:sifting/minecraft/soul_soil"},
            {"type": "neoforge:loot_table_id", "loot_table_id": "nookworks:sifting_fine/minecraft/soul_soil"}]},
        "chance": 0.00045})
    write(DATA / NS / "data_maps/item/wire_drawing.json", {"values": WIRE_DRAWING})
    write(DATA / NS / "data_maps/item/arc_melting.json", {"values": ARC_MELTING})
    write(DATA / NS / "data_maps/item/speed_gears.json", {"values": {
        f"nookworks:{metal}_sorter_gear": dict(zip(("speed", "energy", "interval", "batch", "pipe_ticks"), values))
        for metal, values in SPEED_GEARS.items()}})
    write(DATA / NS / "data_maps/item/electrodes.json", {"values": {
        f"{NS}:{metal}_electrode": dict(zip(("speed", "energy"), values)) for metal, values in ELECTRODES.items()}})


# what machine.Renewables has Nookworks' Compressor press (its pressings' keys, in its order - GameTest
# the_compressible_tag_holds_every_pressing checks the two agree) and what it presses by our nine-into-one crafting
# recipes (the steel nugget, the steel ingot, and Nookworks' Tempered Velarium Ingot by the Block of Tempered Velarium's:
# unlisted, Nookworks' own test of the tag failed with the add-on installed - r21 review)
PRESSED = ("minecraft:cobblestone", "nookworks:nether_grit", "nookworks:end_gravel", f"{NS}:limestone_powder", f"{NS}:iron_dust",
           f"{NS}:coal_dust", f"{NS}:graphite", f"{NS}:hardened_steel")
PRESSED_BY_CRAFTING = (f"{NS}:steel_nugget", f"{NS}:steel_ingot", "nookworks:tempered_velarium_ingot")


def nookworks_maps():
    graphite = conditions(*parts_of("graphite")) + features(f"{NS}:graphite")
    write(DATA / "nookworks/tags/item/not_repairable.json", {"replace": False, "values": list(NOT_REPAIRABLE)})
    # the Recycler's map and #nookworks:recyclable list the same things (Nookworks' test checks every item); what is
    # already in a world is taken whatever part it is of, as Nookworks' own entries are
    recycled = recycling()
    write(DATA / "nookworks/data_maps/item/recycling.json",
          {"replace": False, "values": {f"{NS}:{name}": {"metal": metal} for name, metal in recycled.items()}})
    write(DATA / "nookworks/tags/item/recyclable.json", {"replace": False, "values": [f"{NS}:{name}" for name in recycled]})
    # what the add-on has Nookworks' Compressor press beyond nine-into-one crafting (machine.Renewables.PRESSED): its tag
    # lists what the Compressor takes, a Nookworks test keeping the two one
    write(DATA / "nookworks/tags/item/compressible.json", {"replace": False, "values": list(PRESSED) + list(PRESSED_BY_CRAFTING)})
    # the Tar Still's bottles set down as Nookworks' own are (sneak-use on a block's top), in their liquids' colours; a
    # Cut Flower stood in one is a Dead Twig at once ("vase": "spoils"), as in Nookworks' oils and wood vinegar (the user,
    # 2026-12-01, through Nookworks' session: 「tec側にもクレオソート瓶とかあるはずだから、矛盾なく機能するように仕様を合わせて」).
    # Nookworks 1.10.0 reads past the key; 1.10.1 reads it, and gives the same without it.
    write(DATA / "nookworks/data_maps/item/placed_bottle.json", {"replace": False, "values": {
        f"{NS}:coal_tar_bottle": {"neoforge:conditions": conditions("coal_tar"), "color": "#1c1814", "vase": "spoils"},
        f"{NS}:creosote_oil_bottle": {"neoforge:conditions": conditions("coal_tar"), "color": "#3a3414", "vase": "spoils"},
        f"{NS}:benzene_bottle": {"neoforge:conditions": conditions("coal_tar"), "color": "#c6c19c", "vase": "spoils"}}})
    tar = conditions("coal_tar")
    retorting = {item: {"neoforge:conditions": graphite} | entry for item, entry in RETORTING.items()}
    retorting |= {item: {"neoforge:conditions": tar} | entry for item, entry in TAR_RETORTING.items()}
    # Fine Glass melted with the steelworks' Limestone Powder: gated on that part too, as the glass is (part_under.json)
    retorting |= {item: {"neoforge:conditions": conditions("fine_glass") + [part_on("steelworks")] + features(f"{NS}:fine_glass")} | entry
                  for item, entry in GLASS_RETORTING.items()}
    write(DATA / "nookworks/data_maps/item/retorting.json", {"replace": False, "values": retorting})
    write(DATA / "nookworks/data_maps/item/electrolysis.json", {"replace": False, "values": {
        item: {"neoforge:conditions": conditions("quarry") + part_terms([item], need_clauses(conditions("quarry"))) + features(item, "nookworks:electrolytic_cell")}
        | entry for item, entry in ELECTROLYSIS.items()}})
    steelworks = conditions("steelworks")
    write(DATA / "nookworks/data_maps/item/crushing.json",
          {"replace": False, "values": {item: {"neoforge:conditions": steelworks} | entry for item, entry in CRUSHING.items()}
                                        | {item: {"neoforge:conditions": steelworks + [{"type": "neoforge:registered", "value": item}]} | entry
                                           for item, entry in CRUSHING_26_4.items()}})
    # crude salt sifted: its salt as Nookworks has it, and a time in four the calcium the sea left in it, as limestone
    # powder (a sifting loot table is Nookworks' own: ours is its copy with the powder's pool added)
    write(DATA / "nookworks/loot_table/sifting/nookworks/crude_salt.json", {"type": "minecraft:chest", "pools": [
        {"rolls": 1, "bonus_rolls": 0.0, "entries": [
            {"type": "minecraft:item", "weight": 3, "name": "nookworks:salt"},
            {"type": "minecraft:item", "weight": 1, "name": "nookworks:salt", "modifier": {"type": "minecraft:set_count", "count": 2}}]},
        {"rolls": 1, "bonus_rolls": 0.0, "entries": [
            {"type": "minecraft:item", "weight": 1, "name": f"{NS}:limestone_powder"},
            {"type": "minecraft:empty", "weight": 3}]}]})
    # with Iron Dust filling #c:dusts/iron, Nookworks' Crusher grinds iron (its map's entries for any mod's dust): its
    # sorting tag of what it takes says so too, as its own test of the tags against the machines asks
    iron = ["minecraft:iron_ore", "minecraft:deepslate_iron_ore", "minecraft:iron_block", "minecraft:raw_iron", "minecraft:iron_ingot"]
    iron += [f"minecraft:iron_{kind}" for kind in ("sword", "shovel", "pickaxe", "axe", "hoe", "helmet", "chestplate", "leggings", "boots", "spear")]
    # and the steelworks' own it grinds (CRUSHING): slag and coke (coal is in its tag already)
    iron += [f"{NS}:slag", f"{NS}:coke"]
    write(DATA / "nookworks/tags/item/crushable.json", {"replace": False, "values": [{"id": item, "required": False} for item in iron]})
    # Nookworks' Stirring Tank broken keeps what its magma cream and sulfur dust still serve, as it keeps its caustic
    # soda's (TecComponents.MAGMA_LEFT, SULFUR_LEFT; mixin.StirringTankMixin): its own loot table, read from the
    # Nookworks jar built against, with the two added to what it copies
    with zipfile.ZipFile(NOOKWORKS_JAR) as jar:
        tank = json.loads(jar.read("data/nookworks/loot_table/blocks/stirring_tank.json"))
    copied = tank["pools"][0]["entries"][0]["modifier"]["include"]
    copied += [f"{NS}:magma_left", f"{NS}:sulfur_left"]
    write(DATA / "nookworks/loot_table/blocks/stirring_tank.json", tank)
    # what burns, and how long - coke and the Briquette - is the items' own cooking_fuel component since 26.3
    # (registry.TecFuels): NeoForge's furnace_fuels data map, written here for coke before, is read by nothing now


def velarium_nugget():
    """Nine Velarium Dust into one of Nookworks' Velarium Nuggets - the plain nugget only: its tools and armour still go
    through its quenching (Nookworks' session, 2026-11-03). Written here, not by recipe(): what it makes is Nookworks'.
    Behind the Centrifuge's part and Nookworks' velarium part; no availability condition, as for every recipe of ours
    making a thing of Nookworks' or vanilla's (it only uses up what a world holds, and stays, as Nookworks' own do)."""
    name = "velarium_nugget_from_dust"
    dust = f"{NS}:velarium_dust"
    terms = conditions("centrifuge") + features(dust)
    write(DATA / NS / "recipe" / f"{name}.json", {"neoforge:conditions": terms, "type": "minecraft:crafting_shaped", "category": "misc",
                                                   "pattern": ["DDD", "DDD", "DDD"], "key": {"D": dust},
                                                   "result": {"id": "nookworks:velarium_nugget", "count": 1}})
    RECIPES[name] = ("misc", terms, [dust])


def pitch_torches():
    """A Pitch over a Stick makes six of vanilla's torches, half again coal's or charcoal's four (the user, 2026-11-07:
    「石炭の1.5倍くらいでいいんじゃない？」; 「普通のたいまつ」 - vanilla's torch, none of the add-on's own): pitch is the
    tar's heavy residue, the stuff torches were dipped in. Written here, not by recipe(): what it makes is vanilla's.
    Behind the coal tar part, as Pitch's other uses are (its Sealed Retort entry); no availability condition, as for every
    recipe of ours making a thing of vanilla's. Shown in the recipe book on picking up a Pitch."""
    name = "torch_from_pitch"
    pitch = f"{NS}:pitch"
    terms = conditions("coal_tar") + features(pitch)
    write(DATA / NS / "recipe" / f"{name}.json", {"neoforge:conditions": terms, "type": "minecraft:crafting_shaped", "category": "misc",
                                                   "pattern": ["P", "S"], "key": {"P": pitch, "S": "minecraft:stick"},
                                                   "result": {"id": "minecraft:torch", "count": 6}})
    RECIPES[name] = ("misc", terms, [pitch])


def stale():
    """Recipes, recipe unlocks and advancements an earlier version wrote that nothing writes now (graphite's blasting
    recipe, an unlock whose tab changed, the biogas plant's advancements)."""
    for folder in (DATA / NS / "recipe", DATA / NS / "advancement"):
        for path in folder.rglob("*.json"):
            if path.resolve() not in WRITTEN:
                path.unlink()
        for path in sorted(folder.rglob("*"), reverse=True):
            if path.is_dir() and not any(path.iterdir()):
                path.rmdir()


# what the Animal Feeder takes (#nooktech:feeder_food): vanilla's foods of the animals that breed - not the parrot's (it
# breeds on nothing), the happy ghast's, the camel husk's or the zombie horse's (they do not breed), nor the piglin's (no
# animal). Each animal's own tag, so a data pack that feeds one more food to an animal feeds it here too.
FEEDER_FOOD = ("cow", "sheep", "pig", "chicken", "rabbit", "horse", "llama", "camel", "goat", "wolf", "cat", "ocelot", "fox", "panda",
               "bee", "turtle", "frog", "axolotl", "armadillo", "sniffer", "strider", "hoglin", "nautilus")


# What stands on a belt (DECISIONS, "Every machine stands on a belt", mine): Nookworks' machines that take things in and
# hand them down, its generators, and the add-on's single-block machines of the same kind. Not the sorters, the Planter,
# the Motor, the pump, the hand-cranked machines, the batteries, the Chunk Loader, the Quarry, the Block Breaker and
# Placer, the Power Meter, the Animal Feeder, the storage and the built furnaces.
BELT_MACHINES = tuple(f"nookworks:{name}" for name in (
    "crusher", "compressor", "recycler", "electric_furnace", "generator", "diesel_generator", "printing_press", "stone_maker",
    "stirring_tank", "retort", "distiller", "electrolytic_cell", "sifter", "planter")) + tuple(f"{NS}:{name}" for name in (
    "electric_sifter", "wire_drawer", "pumpkin_carver", "woodcutter", "powered_smithing_table", "powered_loom", "auto_crafter", "auto_brewer", "enchanter", "enchantment_extractor",
    "fishing_machine", "sinter_machine", "lime_kiln", "converter", "arc_furnace", "centrifuge", "dye_works"))


# What Nookworks' Wrench takes up (#nookworks:wrench_pickup, below): the add-on's machines and fittings - the Desulfurizer,
# the Large Experience Tank and the Reinforced Machine Chassis too, as their kin are (the Converter, Nookworks' Experience
# and Copper Tanks, its Machine Chassis; the self-check of 2026-11-28); the Catwalk, as the trestles under the belts it
# runs beside (the user, 2026-11-28: 「レンチの回収モードにしても、キャットウォークが回収できないかも」); and then every block of
# the add-on's that has an item of its own - the steel and its building blocks, the poles and the ropeway, the furnaces'
# doors and outlets, the glass, the packed barrel (the user, the same day: 「もちろん回収モードならそれらのアイテムは全部回収
# できるようにしてください。そのための回収モードです」). Left out: what has no item (the liquids, the cauldrons, which give a
# Cauldron as vanilla's do, a built furnace's works), as Nookworks leaves its own (BlockFixTests checks none is missed)
WRENCH_PICKUP = (
    "electric_sifter", "fishing_machine", "auto_brewer", "enchanter", "enchantment_extractor", "feeder", "wire_drawer",
    "pumpkin_carver", "woodcutter", "powered_smithing_table", "powered_loom", "tape_deck", "centrifuge", "auto_crafter", "mob_data_bank", "chunk_loader", "quarry", "large_quarry", "block_breaker", "block_placer",
    "coordinate_transporter", "bulkhead_node", "power_meter", "battery", "large_battery", "coke_pusher", "sinter_machine", "lime_kiln", "converter", "arc_furnace", "tar_still", "dye_works",
    "desulfurizer", "large_experience_tank", "lava_pipe", "lava_tank", "solar_trough", "reinforced_machine_chassis",
    "monitor_screen", "monitor_controller", "audio_cable", "storage_terminal", "stock_sensor", "signal_display", "storage_cable", "loading_arm",
    "long_hopper_intake", "long_hopper_pipe", "long_hopper_outlet", "conveyor_belt", "sorting_tunnel", "precision_sorting_tunnel", "splitter_tunnel",
    "precision_splitter_tunnel",
    "conveyor_trestle", "catwalk", "shaft", "bevel_gearbox", "clutch", "reversing_gear", "hobson_joint",
    "h_beam", "primed_h_beam", "steel_brace", "steel_block", "steel_stairs", "steel_ladder", "tempered_velarium_block", "fine_glass", "fine_glass_pane",
    "utility_pole", "zipline_anchor", "ropeway_station", "ropeway_tower", "ropeway_pier",
    "coke_oven", "blast_furnace", "iron_tap", "slag_notch", "packed_storage_barrel", "short_range_magnet_chest")


BOSSES = tuple(f"twilightforest:{name}" for name in ("naga", "lich", "minoshroom", "hydra", "knight_phantom", "ur_ghast", "alpha_yeti",
                                                    "snow_queen"))


# the cauldrons of the add-on's own liquids (dev.nooktech.cauldron.TecCauldrons): cauldrons, as the brine one is
OWN_CAULDRONS = ("coal_tar_cauldron", "creosote_oil_cauldron", "benzene_cauldron")


def vanilla_items():
    """The game's own item ids, as its jar lists their item definitions (assets/minecraft/items): the dev runs' patched jar,
    there after any Gradle run."""
    jars = sorted((MOD / "build/moddev/artifacts").glob("minecraft-patched-*.jar"))
    if not jars:
        raise SystemExit("no game jar under build/moddev/artifacts: run a Gradle task first")
    with zipfile.ZipFile(jars[-1]) as jar:
        return sorted(name[len("assets/minecraft/items/"):-len(".json")] for name in jar.namelist()
                      if name.startswith("assets/minecraft/items/") and name.endswith(".json"))


def soul_soil_finds():
    """What sifting soul soil can find (dev.nooktech.sifter.SoulSoilFinds#all, which the GameTests hold this to): the game's
    own smithing templates, banner patterns, music discs and pottery sherds, and a goat horn - as an item tag, for the
    pack's quest of a find (Nookworks' nookworks:machine_job trigger's "made" from its Sifter)."""
    found = [f"minecraft:{item}" for item in vanilla_items()
             if item.endswith("_smithing_template") or item.endswith("_banner_pattern") or item.startswith("music_disc_") or item == "goat_horn"]
    write(DATA / NS / "tags/item/soul_soil_finds.json", {"values": found + ["#minecraft:decorated_pot_sherds"]})


def tags():
    soul_soil_finds()
    wooden = ("feeder", "utility_pole", "packed_storage_barrel")
    every = ("packed_storage_barrel", "steel_brace") + PLAIN + LONG_HOPPER_BLOCKS + KEEPS_ENERGY + ("large_battery", "zipline_anchor", "ropeway_station", "ropeway_pier", "ropeway_tower", "coke_oven",
                                                          "furnace_works", "brine_cauldron", "liquid_cauldron", "large_experience_tank", "lava_tank") + OWN_CAULDRONS
    blocks = [f"{NS}:{name}" for name in every if name not in wooden and name not in UNMINED]
    write(DATA / "minecraft/tags/block/mineable/pickaxe.json", {"values": sorted(blocks)})
    write(DATA / "minecraft/tags/block/mineable/axe.json", {"values": sorted(f"{NS}:{name}" for name in wooden)})
    # a Coordinate Transporter's exit stands as an End portal does: no Wither and no dragon breaks one (it lives in a
    # Wither's sealed cage), and no mod's carrying takes one away
    # and so do the Bulkhead Node and its Plasma Bulkhead (the user, 2026-12-10: the wall a Wither cannot break)
    for immune in ("wither_immune", "dragon_immune"):
        write(DATA / f"minecraft/tags/block/{immune}.json", {"replace": False, "values": [f"{NS}:{name}" for name in (
            "transporter_exit", "bulkhead_node", "plasma_bulkhead")]})
    # Fine Glass is glass and its pane a pane, to other mods; neither lets rain or snow through, as vanilla's glass
    write(DATA / "c/tags/item/glass_blocks.json", {"replace": False, "values": [f"{NS}:fine_glass"]})
    write(DATA / "c/tags/block/glass_blocks.json", {"replace": False, "values": [f"{NS}:fine_glass"]})
    write(DATA / "c/tags/item/glass_panes.json", {"replace": False, "values": [f"{NS}:fine_glass_pane"]})
    write(DATA / "c/tags/block/glass_panes.json", {"replace": False, "values": [f"{NS}:fine_glass_pane"]})
    write(DATA / "minecraft/tags/block/impermeable.json", {"replace": False, "values": [f"{NS}:fine_glass"]})
    # and Nookworks' Earthmover, which goes on #nookworks:earthmover_tools since Nookworks 1.4 (NEEDS section 14)
    # what a Nookworks Motor set down points its shaft at (its MotorBlock.shaftFor, d78a9ea2; the user asked it there):
    # the shaft parts it turns: those along an axis by their AXIS, the Bevel Gearbox and Hobson's Joint by the faces they
    # take a shaft on, their "input" and "output" properties (Nookworks' MotorBlock.drives, b4332065)
    write(DATA / "nookworks/tags/block/motor_drives.json", {"replace": False, "values": [
        {"id": f"{NS}:{name}", "required": False} for name in ("shaft", "clutch", "reversing_gear", "bevel_gearbox", "hobson_joint")]})
    # what a Nookworks Duct joins on any side besides its own kin (its DuctBlock.JOINS, 1.11.1): the Lime Kiln and the
    # Stirring Tank, so the kiln's gas goes along ducts to the tanks (steel.KilnGas; NEEDS_FROM_NOOKWORKS.md 44)
    write(DATA / "nookworks/tags/block/duct_joins.json", {"replace": False, "values": [f"{NS}:lime_kiln", "nookworks:stirring_tank"]})
    write(DATA / "nookworks/tags/item/earthmover_tools.json", {"replace": False, "values": [f"{NS}:heavy_hammer"]})
    # and a spawner mined with Silk Touch picked up, as by every hammer of Nookworks' (r21 review, D03-3: it broke it)
    write(DATA / "nookworks/tags/item/spawner_pickup_tools.json", {"replace": False, "values": [f"{NS}:heavy_hammer"]})
    # the Heavy Hammer takes a pickaxe's enchantments, as Nookworks' hammers do
    for kind in ("mining", "mining_loot", "durability"):
        write(DATA / f"minecraft/tags/item/enchantable/{kind}.json", {"replace": False, "values": [f"{NS}:heavy_hammer"]})
    # and it is a pickaxe to vanilla and other mods as Nookworks' hammers are (the r25 check of 2026-11-28, from Nookworks    # r25): an amethyst cluster gave two shards and took no Fortune, a decorated pot was not shattered
    for tag in ("minecraft/tags/item/cluster_max_harvestables", "minecraft/tags/item/breaks_decorated_pots", "c/tags/item/tools/mining_tool"):
        write(DATA / f"{tag}.json", {"replace": False, "values": [f"{NS}:heavy_hammer"]})
    # 26.3 reads what blocks motion - stands in the rain's and the snow's way, suffocates, blocks the view from inside, is a
    # floor to teleport to, turns a flow - from this tag, where 26.2 worked it out from the shape: every block of ours is
    # solid (the pipe, the outlet and the built structures' pieces forced so, as Nookworks' pipes are), so every one is in
    # it, as Nookworks lists its own (BlockTests checks none is left out)
    # what the Enchantment Extractor never takes off: the curses (a data pack may add to it)
    write(DATA / NS / "tags/enchantment/not_extractable.json", {"values": ["#minecraft:curse"]})
    write(DATA / NS / "tags/item/feeder_food.json", {"values": [f"#minecraft:{animal}_food" for animal in FEEDER_FOOD]})
    # the brick furnaces are built of these (dev.nooktech.steel.BrickStructure.FIREBRICKS): any of the Nether Bricks
    # (what the Storage Terminal never joins, not_storage, is gen_data_storage.py's: written here empty first, a run
    # broken off between the two left it so, and trash cans would have been joined as stores - 2026-12-14)
    # what the Quarry, the Large Quarry and the Block Breaker leave where it stands (dev.nooktech.quarry.NotDug): empty,
    # for a pack to fill
    write(DATA / NS / "tags/block/not_dug.json", {"values": []})
    # what a Large Quarry takes for the ground over a cave's mouth just outside its area (dev.nooktech.quarry.
    # LargeQuarryBlockEntity#mouth): the natural terrain caves are cut through, and nothing else, so the air under a tree,
    # a huge mushroom or anything built over its rim - a roof, a row of barrels - is no cave (the user, 2026-12-09:
    # 「上に樽とかあるとガラスできちゃうね」, then 「その案で直していいよ」); the common tags for another mod's terrain, each
    # optional; a data pack adds its own. The ice by name, not #minecraft:ice: 26.4 puts packed ice bricks and chiseled
    # packed ice in it, built blocks (its brittle ice, an ice cave's, is natural: optional, 26.3 has none)
    write(DATA / NS / "tags/block/quarry_ground.json", {"values": [
        "#minecraft:base_stone_overworld", "#minecraft:base_stone_nether", "#minecraft:dirt", "#minecraft:grass_blocks",
        "#minecraft:moss_blocks", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:ores", "minecraft:ice",
        "minecraft:packed_ice", "minecraft:blue_ice", "minecraft:frosted_ice", {"id": "minecraft:brittle_ice", "required": False},
        "#minecraft:nylium", "minecraft:gravel", "minecraft:suspicious_gravel", "minecraft:clay", "minecraft:mud",
        "minecraft:muddy_mangrove_roots", "minecraft:sandstone", "minecraft:red_sandstone", "minecraft:calcite",
        "minecraft:dripstone_block", "minecraft:smooth_basalt", "minecraft:amethyst_block", "minecraft:budding_amethyst",
        "minecraft:snow_block", "minecraft:powder_snow", "minecraft:obsidian", "minecraft:crying_obsidian",
        "minecraft:magma_block", "minecraft:bedrock", "minecraft:sculk", "minecraft:raw_iron_block",
        "minecraft:raw_copper_block", "minecraft:sulfur", "minecraft:potent_sulfur", "minecraft:cinnabar",
        "minecraft:soul_sand", "minecraft:soul_soil", "minecraft:glowstone", "minecraft:ancient_debris", "minecraft:end_stone"]
        + [{"id": f"#c:{tag}", "required": False} for tag in ("stones", "sands", "gravels", "sandstone/blocks", "ores",
                                                              "netherracks", "end_stones", "obsidians")]})
    write(DATA / NS / "tags/block/firebricks.json", {"values": ["minecraft:nether_bricks", "minecraft:red_nether_bricks",
                                                                 "minecraft:cracked_nether_bricks", "minecraft:chiseled_nether_bricks"]})
    # the machines that stand on a Conveyor Belt (its corner posts) and take a Loading Arm on top (dev.nooktech.conveyor.
    # ConveyorBeltBlock.BELT_MACHINES; DECISIONS: every machine stands on a belt, save sorters and the like - Nookworks'
    # Planter too since it is a machine with a speed gear, 2026-11-14, its arm feeding it seeds): a
    # data pack or another mod adds its own; each listed optional, so a Nookworks without one loads the tag
    # what a Conveyor Belt hands down into, an item passing its middle over one (dev.nooktech.conveyor.BeltIntake): a
    # hopper, a Long Hopper Intake, Nookworks' sorters; a data pack or another mod adds its own
    write(DATA / NS / "tags/block/takes_from_belts.json", {"values": ["minecraft:hopper", f"{NS}:long_hopper_intake",
                                                                       {"id": "nookworks:item_sorter", "required": False},
                                                                       {"id": "nookworks:precision_sorter", "required": False}]})
    write(DATA / NS / "tags/block/belt_machines.json", {"values": [{"id": block, "required": False} for block in BELT_MACHINES]})
    # the common tags other industrial mods use, so their steel, coke, slag and dusts are ours and ours theirs. The
    # powders a dust each, by the name the big mods use (the user, 2026-12-25, through Nookworks' session: every mod's
    # tags in order, at one with other mods and easy to sort by): Coal Dust, a coal's worth as theirs is; Coke Breeze
    # Immersive Engineering's coke dust, a coke's worth as there; Slag Powder. Not the Velarium Dust: a dust of a metal
    # is an ingot's worth to every mod that has one (one smelts into an ingot; Nookworks' Crusher gives one for an
    # ingot), and ours is a ninth of a nugget - under c:dusts/velarium a pack's furnace would make 81 times the metal
    common = {"ingots/steel": ["steel_ingot"], "nuggets/steel": ["steel_nugget"], "dusts/iron": ["iron_dust"], "coal_coke": ["coke"],
              "slag": ["slag"], "dusts/limestone": ["limestone_powder"], "ingots/pig_iron": ["pig_iron"], "wires/copper": ["copper_wire"],
              "wires/iron": ["iron_wire"], "wires/steel": ["steel_wire"], "dusts/coal": ["coal_dust"], "dusts/coal_coke": ["coke_breeze"],
              "dusts/slag": ["slag_powder"]}
    for tag, items in common.items():
        write(DATA / "c/tags/item" / f"{tag}.json", {"replace": False, "values": [f"{NS}:{item}" for item in items]})
    write(DATA / "c/tags/item/ingots.json", {"replace": False, "values": ["#c:ingots/steel", "#c:ingots/pig_iron"]})
    write(DATA / "c/tags/item/nuggets.json", {"replace": False, "values": ["#c:nuggets/steel"]})
    write(DATA / "c/tags/item/wires.json", {"replace": False, "values": ["#c:wires/copper", "#c:wires/iron", "#c:wires/steel"]})
    write(DATA / "c/tags/item/dusts.json", {"replace": False, "values": ["#c:dusts/iron", "#c:dusts/limestone", "#c:dusts/coal",
                                                                         "#c:dusts/coal_coke", "#c:dusts/slag"]})
    # and the game's own tags of their kind: a steel nugget is a metal nugget (a name tag is crafted of paper and one,
    # the tag's one use in the game), the Steel Stairs are stairs, the item and the block
    write(DATA / "minecraft/tags/item/metal_nuggets.json", {"replace": False, "values": [f"{NS}:steel_nugget"]})
    write(DATA / "minecraft/tags/item/stairs.json", {"replace": False, "values": [f"{NS}:steel_stairs"]})
    write(DATA / "minecraft/tags/block/stairs.json", {"replace": False, "values": [f"{NS}:steel_stairs"]})
    # the metal blocks, as vanilla's and Nookworks': the Block of Tempered Velarium as Nookworks' Block of Velarium beside
    # it is - a storage block, a beacon's base, mined with a diamond pickaxe (it had none of these: r21 review, D07-3)
    for metal, block in (("steel", "steel_block"), ("tempered_velarium", "tempered_velarium_block")):
        write(DATA / f"c/tags/item/storage_blocks/{metal}.json", {"replace": False, "values": [f"{NS}:{block}"]})
        write(DATA / f"c/tags/block/storage_blocks/{metal}.json", {"replace": False, "values": [f"{NS}:{block}"]})
    write(DATA / "c/tags/item/storage_blocks.json", {"replace": False, "values": ["#c:storage_blocks/steel", "#c:storage_blocks/tempered_velarium"]})
    write(DATA / "c/tags/block/storage_blocks.json", {"replace": False, "values": ["#c:storage_blocks/steel", "#c:storage_blocks/tempered_velarium"]})
    write(DATA / "minecraft/tags/block/beacon_base_blocks.json", {"replace": False, "values": [f"{NS}:steel_block", f"{NS}:tempered_velarium_block"]})
    write(DATA / "minecraft/tags/block/needs_diamond_tool.json", {"replace": False, "values": [f"{NS}:tempered_velarium_block"]})
    # what keeps other blocks' places - a pole's wires, an anchor's cables, a ropeway's stations and towers, the Long Hopper's
    # pair - or tickets on chunks by its own, and what keeps a store it would lose: left where it stands by Create's
    # contraptions, as Nookworks' linked blocks are (r21 review, X02-1: moved, the wires and cables were cut with nothing
    # given back and a Chunk Loader's chunks stayed loaded)
    write(DATA / "c/tags/block/relocation_not_supported.json", {"replace": False, "values": [f"{NS}:{name}" for name in (
        "utility_pole", "zipline_anchor", "ropeway_station", "ropeway_pier", "ropeway_tower", "chunk_loader", "long_hopper_intake",
        "long_hopper_outlet", "large_battery", "mob_data_bank", "coordinate_transporter", "transporter_exit", "bulkhead_node",
        "plasma_bulkhead")]})
    # Nookworks' carried blocks (its rope's Tied Load, the add-on's Hand Truck): the linked blocks stay where they stand,
    # named here as well as by Create's tag above, which keeps a block off unless #nookworks:carriable names it too; and in,
    # besides the full blocks Nookworks takes by their shape, the Feeder (a trough with its feed, as Nookworks' Iron Pot is
    # in) and the three of Create's tag a carry moves whole (Nookworks lets #nookworks:carriable stand over it since its
    # tools-trial e11ea6f0, Carrying.tagsLet): the Large Battery, both halves gathered (dev.nooktech.carry.TecCarry), the
    # Chunk Loader, its chunks let go first, and the Mob Data Bank, its book going with it as when it is broken (it joins
    # whichever receiver it is set beside); and Nookworks' Baler, a machine of the add-on's with it (its block entity the
    # add-on's: mixin.BalerBlockMixin), carried with its wire and power as the add-on's machines are
    write(DATA / "nookworks/tags/block/not_carriable.json", {"replace": False, "values": [f"{NS}:{name}" for name in (
        "utility_pole", "zipline_anchor", "ropeway_station", "ropeway_pier", "ropeway_tower", "long_hopper_intake", "long_hopper_outlet")]})
    write(DATA / "nookworks/tags/block/carriable.json", {"replace": False, "values": [f"{NS}:{name}" for name in (
        "feeder", "large_battery", "chunk_loader", "mob_data_bank", "packed_storage_barrel")] + ["nookworks:baler"]})
    # blocks that count as a player's machine on the chunk maps' choices by machines though nothing else tells it
    # (dev.nooktech.chunk.NaturalBlocks.COUNTS_AS_MACHINE; the user, 2026-11-14: 「作業台や金床も、自分で置いたものであれば
    # 機械に入れていい」): the workbenches and workstations; and (the self-review of 2026-11-15, found missed) the ender
    # chest, the Packed Storage Barrel, Nookworks' Destination Panel; a data pack or another mod adds its own
    write(DATA / NS / "tags/block/counts_as_machine.json", {"values": [
        "minecraft:crafting_table", "#minecraft:anvil", "minecraft:stonecutter", "minecraft:loom", "minecraft:grindstone",
        "minecraft:smithing_table", "minecraft:cartography_table", "minecraft:enchanting_table", "minecraft:ender_chest",
        f"{NS}:packed_storage_barrel", f"{NS}:mob_data_bank",
        {"id": "nookworks:iron_workbench", "required": False}, {"id": "nookworks:brass_workbench", "required": False},
        {"id": "nookworks:destination_panel", "required": False}]})
    # Nookworks' Wrench takes the add-on's machines and fittings up, as it does its own (the user, 2026-11-14: 「トンネルは
    # レンチで回収できるようにしてほしいな」, then of the rest 「回収できるようにしてくだされ」): a Sorting Tunnel laid over a
    # belt comes off it, the belt left (SortingTunnelBlock#onDestroyedByPlayer). Not what is built of several blocks tied
    # together (the poles, ziplines and ropeways, the brick furnaces and their works), nor storage (the Magnet Chest, the
    # packed barrel), cauldrons or building blocks - as Nookworks keeps its own list to machines and fittings
    write(DATA / "nookworks/tags/block/wrench_pickup.json", {"replace": False, "values": [f"{NS}:{name}" for name in WRENCH_PICKUP]})
    # a built furnace's works are its own, set and taken by it: never turned by Nookworks' Wrench, which stepped one's
    # facing by hand and left it standing there cut off from its furnace (U6-2)
    write(DATA / "nookworks/tags/block/wrench_ignores.json", {"replace": False, "values": [f"{NS}:furnace_works"]})
    # the brine cauldron and the liquid cauldron are cauldrons: what vanilla does for any (a dripstone drips into it, a
    # pickaxe's)
    write(DATA / "minecraft/tags/block/cauldrons.json", {"replace": False, "values": [f"{NS}:brine_cauldron", f"{NS}:liquid_cauldron"]
                                                                       + [f"{NS}:{name}" for name in OWN_CAULDRONS]})
    # mined as a block of iron is: with a stone pickaxe or better, else it drops nothing
    write(DATA / "minecraft/tags/block/needs_stone_tool.json", {"replace": False, "values": [f"{NS}:steel_block"]})
    # one fluid a liquid since 26.4, its flowing states included (TecFluids): its old flowing_* id is an alias, named in no data
    write(DATA / "c/tags/fluid/creosote.json", {"replace": False, "values": [f"{NS}:creosote_oil"]})
    write(DATA / "c/tags/fluid/coal_tar.json", {"replace": False, "values": [f"{NS}:coal_tar"]})
    write(DATA / "c/tags/item/buckets/creosote.json", {"replace": False, "values": [f"{NS}:creosote_oil_bucket"]})
    write(DATA / "c/tags/fluid/benzene.json", {"replace": False, "values": [f"{NS}:benzene"]})
    # poured from Nookworks' Kitchen Tap at its thick liquids' lower pitch, as lava and mercury: coal tar and creosote oil,
    # thicker than 1500 as 26.3's viscosity had them (6000, 1800; benzene 650 not) - 26.4 has no viscosity, and Nookworks'
    # TapStream reads this tag instead (the 26.4 review, 2026-12-09)
    write(DATA / "nookworks/tags/fluid/thick.json", {"replace": False, "values": [f"{NS}:coal_tar", f"{NS}:creosote_oil"]})
    # for the test runs only, left out of the jar (build.gradle): another mod's liquid experience (gametest/ProbeLiquids),
    # what the enchanting machines' test holds since 26.4 made Nookworks' flowing form one fluid with its source
    write(DATA / "c/tags/fluid/experience.json", {"replace": False, "values": [{"id": "nooktech_probe:experience", "required": False}]})
    # swum in, and floating a mob up, as NeoForge's canSwim had them up to 26.3 (all three), as Nookworks' liquids are
    for tag in ("swimmable", "entity_floatable"):
        write(DATA / f"minecraft/tags/fluid/{tag}.json", {"replace": False, "values": [f"{NS}:{name}" for name in LIQUIDS]})
    write(DATA / "c/tags/item/buckets/benzene.json", {"replace": False, "values": [f"{NS}:benzene_bucket"]})
    write(DATA / "c/tags/item/buckets/coal_tar.json", {"replace": False, "values": [f"{NS}:coal_tar_bucket"]})
    # NeoForge's #c:buckets names only its own sub-tags (water, lava, milk...), never every #c:buckets/*: ours go in it
    # themselves, as Nookworks' do (the r25 check of 2026-11-28, from Nookworks' r25)
    write(DATA / "c/tags/item/buckets.json", {"replace": False, "values": [f"{NS}:{name}_bucket" for name in ("coal_tar", "creosote_oil", "benzene")]})
    # the bosses of mods that do not tag their own #c:bosses, so the Data Bank takes them in when killed (the user,
    # 2026-11-03: Twilight Forest named): each optional, so the tag loads without the mod. Twilight Forest's ids as its
    # TFEntities registers them (its plateau_boss is the unfinished castle's stand-in, no boss to fight); its 1.21 builds
    # tag #c:bosses themselves through #twilightforest:bosses, so these cover its builds that do not
    # vanilla's mobs whose egg survival never gives (and no Mob Bottle holds): the Data Bank takes them in when killed,
    # as it takes the bosses, so its book can be had whole (the user, 2026-11-04)
    write(DATA / NS / "tags/entity_type/data_bank_kill_only.json",
          {"values": ["minecraft:elder_guardian", "minecraft:warden", "minecraft:vex"]})
    # and no page at all: the Creaking, of which survival gives no egg, no Mob Bottle holds one (Nookworks 1.4), and that is
    # undone with its heart rather than killed - the book could never be whole with it (r21 round 3, T2-4)
    write(DATA / NS / "tags/entity_type/data_bank_unlisted.json", {"values": ["minecraft:creaking"]})
    write(DATA / "c/tags/entity_type/bosses.json", {"replace": False, "values": [{"id": boss, "required": False} for boss in BOSSES]})
    write(DATA / "minecraft/tags/block/blocks_motion_no_leaves.json", {"replace": False, "values": sorted(f"{NS}:{name}" for name in every
                                                                                                    + ("plasma_bulkhead",))})



# the add-on's liquids (dev.nooktech.registry.TecFluids)
LIQUIDS = ("coal_tar", "creosote_oil", "benzene")


def sound_sets():
    """The add-on's own block sounds, data since 26.4 (block_sound_set): the Conveyor Belt's - set down, broken and struck
    as steel, walked on and fallen on soft, as a mat (TecBlocks.BELT)."""
    write(DATA / NS / "block_sound_set/belt.json", {
        "break_sound": "minecraft:block.metal.break", "step_sound": "minecraft:block.wool.step",
        "place_sound": "minecraft:block.metal.place", "hit_sound": "minecraft:block.metal.hit",
        "fall_sound": "minecraft:block.wool.fall"})


def dispensing():
    """What the add-on's things do from a dispenser, data since 26.4 (dispense_behavior; dev.nooktech.registry.TecDispensing):
    each a list tried in order until one acts - the add-on's behaviour first, then vanilla's for what the item did before
    (its default list's own: equip_sulfur_cube, drop_item; its filled bucket's: empty_bucket, drop_item)."""
    default = [{"type": "minecraft:equip_sulfur_cube"}, {"type": "minecraft:drop_item"}]
    filled_bucket = [{"type": "minecraft:empty_bucket"}, {"type": "minecraft:drop_item"}]
    lists = {
        # a Red-Hot Steel Ingot dipped into a cauldron of brine in front, else thrown out
        "red_hot_steel_ingot": [{"type": f"{NS}:dip_in_brine"}, {"type": "minecraft:drop_item"}],
        # Nookworks' Salt into a cauldron of water in front, else what vanilla does with any item
        "salt": [{"type": f"{NS}:salt_into_brine"}] + default,
        # another mod's bucket that fills a Liquid Cauldron: an empty cauldron in front filled, else the list it had -
        # vanilla's default, vanilla's filled bucket's, Nookworks' liquid bucket's (its liquid_bucket.json)
        "liquid_cauldron_bucket": [{"type": f"{NS}:fill_liquid_cauldron"}] + default,
        "liquid_cauldron_filled_bucket": [{"type": f"{NS}:fill_liquid_cauldron"}] + filled_bucket,
        "liquid_cauldron_liquid_bucket": [{"type": f"{NS}:fill_liquid_cauldron"},
                                          {"type": "nookworks:liquid_dispensing", "pour_out_within_claims": True}] + filled_bucket,
    }
    for name, behaviours in lists.items():
        write(DATA / NS / f"dispense_behavior/{name}.json", behaviours)


def extras(prefix, folder):
    """Runs every {@code <prefix>*.py} beside this script (a feature's own part of it), handing each this module, so it
    uses this script's helpers and what it writes counts as written here."""
    import importlib.util
    import sys
    me = sys.modules[__name__]
    for path in sorted(Path(folder).glob(prefix + "*.py")):
        spec = importlib.util.spec_from_file_location(path.stem, path)
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        module.main(me)

def main():
    for name in PLAIN:
        # a Utility Pole set down on the ground is three blocks, given back by its foot alone (UtilityPoleBlock.PART)
        loot(name, KEEPS_OWN.get(name, ()), state={"part": "0"} if name == "utility_pole" else None)
    for name in LONG_HOPPER_BLOCKS:
        loot(name, item="long_hopper")
    loot("steel_brace", again={"slope": "cross"})
    for name in KEEPS_ENERGY:
        # a machine keeping a liquid goes one to a stack while it holds some, as Nookworks' do (its Tanks.oneToAStack)
        keep = ["nookworks:held_energy"] + (["nookworks:held_fluids", "minecraft:max_stack_size"]
                                            if name in KEEPS_FLUIDS or name in KEEPS_WATER else [])
        loot(name, keep + list(KEEPS_OWN.get(name, ())))
    loot("large_battery", ["nookworks:held_energy"], only_lower=True)
    loot("coke_oven", ["nookworks:held_fluids", "minecraft:max_stack_size"])
    # the Large Experience Tank keeps what it holds as Nookworks' Copper Tank keeps its own, one to a stack while it does
    loot("large_experience_tank", ["nookworks:fluid_contents", "minecraft:max_stack_size"])
    loot("lava_tank", ["nookworks:fluid_contents", "minecraft:max_stack_size"])  # and the Lava Tank its lava
    loot("zipline_anchor", state={"part": "0"})
    # the station three blocks high, given back by its foot alone, keeping its power as the add-on's machines do; a tower
    # section by itself
    loot("ropeway_station", ["nookworks:held_energy"], state={"part": "0"})
    loot("ropeway_tower")
    loot("ropeway_pier")
    # a packed barrel gives back its packed item with all it holds however it goes - blown up too, so no
    # survives_explosion - spared as Nookworks' whole barrel item is (dev.nooktech.packing.PackedBarrelBlockEntity)
    write(DATA / NS / "loot_table/blocks/packed_storage_barrel.json", {"type": "minecraft:block", "pools": [
        {"bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": f"{NS}:packed_storage_barrel",
                                          "modifier": {"type": "minecraft:copy_components", "source": "block_entity",
                                                       "include": ["nookworks:carried_block", "minecraft:damage_resistant", f"{NS}:packed_at"]}}],
         "rolls": 1}], "random_sequence": f"{NS}:blocks/packed_storage_barrel"})
    # the brine cauldron and the liquid cauldron give back their cauldron, as a water cauldron does
    for cauldron in ("brine_cauldron", "liquid_cauldron") + OWN_CAULDRONS:
        write(DATA / NS / f"loot_table/blocks/{cauldron}.json", {"type": "minecraft:block", "pools": [
            {"bonus_rolls": 0.0, "condition": {"type": "minecraft:survives_explosion"},
             "entries": [{"type": "minecraft:item", "name": "minecraft:cauldron"}], "rolls": 1}],
            "random_sequence": f"{NS}:blocks/{cauldron}"})
    recipes()
    tags()  # before UNDER: it reads our common tags (steel)
    sound_sets()
    dispensing()
    UNDER.update(under())
    write_made_of()
    PART_UNDER.update(part_under())
    write_part_under()
    write_recipes()
    reinforced_bottle()
    heating()
    velarium_nugget()
    pitch_torches()
    unlocks()
    advancements()
    own_maps()
    nookworks_maps()
    extras("gen_data_", Path(__file__).parent)
    stale()
    print("data written to", DATA)


if __name__ == "__main__":
    main()

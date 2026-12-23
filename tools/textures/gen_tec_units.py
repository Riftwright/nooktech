"""The Quarry's units' item textures (DECISIONS, "No enchanted books in the Quarry", 2026-12-20), run by gen_tec.py's main()
with that module: the Cutting Unit and the Ore Dressing Unit, and the Diamond Wire the first is made of, before its plating
and after it.

- The two wires on the Wire Drawer's reel (gen_tec's wire_spool), as every drawn wire is: unplated, the Steel Wire's
  winding with loose grit on it, a speck here and there; plated, the winding itself a diamond's green-blue.
- The units a pair: one cassette of dark steel, its face open on what it does, a brass catch at each side to fit it by. In
  the Cutting Unit a wire saw - its wire round two brass wheels, its lower run through a block of stone; in the Ore
  Dressing Unit a flotation cell - an impeller in dark oil, the froth over it carrying flecks of ore.

Run alone from the mod folder (with Nookworks' tools/textures on PYTHONPATH):
  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_units as u; u.main(g)"
"""
import gen_tec_parts as parts
from gen_tec_icons import from_map, ring2

# a diamond's green-blue, light to dark
DIAMOND = ((196, 248, 240), (104, 218, 208), (58, 160, 162), (32, 98, 110))
# loose grit on the unplated wire: where it catches the light on the winding (x, y, DIAMOND's step)
GRIT = ((5, 8, 0), (7, 6, 1), (8, 9, 1), (10, 7, 0), (6, 11, 1), (9, 5, 0), (7, 10, 0))

RING = ((44, 50, 62), (16, 17, 24))
CASE = {"f": (168, 176, 194), "g": (112, 122, 142), "h": (76, 84, 102), "k": (50, 56, 70), "n": (24, 25, 32),
        "B": (250, 214, 112), "b": (214, 160, 62), "d": (142, 94, 34)}
SAW = CASE | {"w": DIAMOND[0], "c": DIAMOND[1], "x": DIAMOND[2], "s": (172, 172, 172), "t": (136, 136, 138), "u": (102, 102, 106)}
CELL = CASE | {"o": (70, 62, 34), "p": (48, 42, 24), "q": (94, 84, 48), "F": (232, 226, 200), "e": (190, 180, 144),
               "i": (196, 204, 220), "j": (120, 130, 150),
               "D": DIAMOND[1], "R": (226, 66, 52), "G": (252, 208, 70), "V": (150, 112, 226)}

CUTTING = (
    "................",
    "................",
    "..ffffffffffff..",
    "..fggggggggggh..",
    "..gnnnnnnnnnnh..",
    ".BgnwccccccwnhB.",
    ".bgcBbnnnnBbchb.",
    ".bgcbdnssnbdchb.",
    ".dgnxcwwwwcxnhd.",
    "..gnnsttttunnh..",
    "..gnnsttttunnh..",
    "..gnnsttuuunnh..",
    "..gkkkkkkkkkkh..",
    "..hhhhhhhhhhhk..",
    "................",
    "................")
DRESSING = (
    "................",
    "................",
    "..ffffffffffff..",
    "..fggggggggggh..",
    "..gnnnnijnnnnh..",
    ".BgnFFnijnFFnhB.",
    ".bgFGFFijFFRFhb.",
    ".bgFFeDijeFFFhb.",
    ".dgeeeeijeeeehd.",
    "..gqqqqijqqqqh..",
    "..goiiiijjjjoh..",
    "..gppppjjpppph..",
    "..gkkkkkkkkkkh..",
    "..hhhhhhhhhhhk..",
    "................",
    "................")


def unplated(g):
    """The Steel Wire's reel, loose diamond grit on its winding."""
    img = g.wire_spool(parts.WIRE_REEL)
    for x, y, i in GRIT:
        g.put(img, x, y, DIAMOND[i])
    return img


def unit(rows, palette):
    return ring2(from_map(rows, palette), *RING)


def main(g):
    g.save_exact(unplated(g), g.ITEM, "unplated_diamond_wire")
    g.save_exact(g.wire_spool(DIAMOND), g.ITEM, "diamond_wire")
    g.save_exact(unit(CUTTING, SAW), g.ITEM, "cutting_unit")
    g.save_exact(unit(DRESSING, CELL), g.ITEM, "ore_dressing_unit")
    print("the Quarry's units' textures written")

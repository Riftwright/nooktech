"""Every texture of Nook Technology, drawn in Nookworks' machine family.

Nookworks' faces (its tools/textures/gen_machine_faces.py) set the pattern: a near-black steel frame two pixels wide
with pale studs at its corners round a panel - dark steel for machines of heat and force, pale steel for those that hold
liquids - with brass and copper where there is a fitting. Its helpers and colours are borrowed from that script, read
from the Nookworks checkout beside this one; nothing is written there. Drawn flat, then finished with Nookworks'
texkit's shade, which shades each drawn region as its material is (metal unless named in MATERIALS) and leaves the
frame colours exact. Original work, deterministic.

Run from the mod folder:  python tools/textures/gen_tec.py
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[2]
NOOKWORKS_TEXTURES = MOD.parents[1] / "mine_mod" / "tools" / "textures"
sys.path.insert(0, str(NOOKWORKS_TEXTURES))

import itemkit  # noqa: E402  (Nookworks')
import texkit  # noqa: E402  (Nookworks')
from gen_machine_faces import (  # noqa: E402  (Nookworks' helpers and colours, read only)
    BAR, BAR_IN, BAR_SH, BOLT, BRASS, BRASS_DK, BRASS_HI, BRASS_LO, COPPER, COPPER_DK, COPPER_HI, COPPER_LO, DARK,
    DARK_DK, DARK_HI, DARK_LO, FIRE, FRAME_KEEP, GLASS, GLASS_DK, GLASS_HI, HAZARD, LAMP_OFF, LAMP_ON, PALE, PALE_DK,
    PALE_HI, PALE_LO, STUD, STUD_DK, STUD_HI, STUD_LO, STUD_SH, WATER, band_row, blank, cabinet_elev, cylinder_shade,
    hline, plan_cabinet, put, rect, vline)

ASSETS = MOD / "src/main/resources/assets/nooktech/textures"
BLOCK = ASSETS / "block"
PARTICLE = ASSETS / "particle"
ITEM = ASSETS / "item"
GUI = ASSETS / "gui"

# the Long Hopper's black iron, and Nookworks' verdigris (its Copper Pipe's collar) taken a step quieter: on black iron
# the copper pipe's own green read as bright mint (the lead's look, 2026-10-25)
IRON = ((64, 67, 74), (42, 44, 49), (30, 31, 35), (19, 20, 23))
VERDIGRIS = ((100, 162, 140), (72, 134, 116), (52, 104, 90), (34, 72, 62))
BOLT_DK = (164, 140, 116)
GOLD4 = ((246, 220, 132), (222, 180, 74), (170, 124, 40), (112, 76, 24))
DIAMOND4 = ((196, 248, 242), (106, 222, 212), (52, 160, 152), (28, 98, 96))
NETHERITE4 = ((104, 96, 100), (76, 68, 72), (54, 48, 52), (34, 30, 34))
# netherite's band lifted a step: its own near-black was lost on the funnel's black iron
NETHERITE_BAND = ((168, 150, 146), (124, 108, 106), (88, 76, 76), (56, 48, 50))
VELARIUM4 = ((176, 150, 232), (124, 94, 196), (88, 60, 150), (56, 34, 104))
VELARIUM_SHEEN = (92, 210, 172)
# a battery's gauge: its segments lit (their top row catching the light) and dark, and the glass between them
SEG_ON, SEG_OFF, SEG_HI, SEG_GLASS = (124, 236, 120), (36, 58, 38), (190, 250, 180), (16, 22, 18)
# a battery terminal's insulating collar, painted for the way the power goes - blue in, amber out - no brighter than
# Nookworks' brass, as its fittings are painted (lit, mid, shaded, dark): a step under the first paint, whose sky blue
# outshone the brass beside it (the same collars on the Power Meter; client/BatteryFaceCells.java draws them too)
IN_COLLAR = ((86, 118, 170), (62, 90, 140), (44, 66, 104), (30, 46, 74))
OUT_COLLAR = ((204, 140, 70), (176, 114, 48), (130, 80, 30), (92, 56, 22))
BRICK = ((176, 86, 62), (146, 64, 46), (110, 46, 34), (78, 34, 26))
MORTAR = (92, 84, 78)


# drawn colour to texkit material: metal for any colour not named (texkit's None key), the rest named below main's
# palettes. The user, 2026-11-05: every texture texkit finished is shaded anew by its material (texkit.shade), as
# Nookworks' are - the old finish's specks read as dirt on plate
MATERIALS = {None: "metal"}


def finish(img, seed, keep=(), tile=False, **tuning):
    """texkit.shade with this mod's materials: the finish every saved texture is given."""
    return texkit.shade(img, seed, keep=keep, tile=tile, material=MATERIALS, **tuning)


# The item icons no script here writes: the files in textures/item are their master copies (HAND_FINISHED.md, beside
# this file, says where each came from). The functions that drew them before are as they were, should one be wanted
# again: save() and save_exact() leave these files alone. A new icon to keep goes in this list as well as there.
HAND_FINISHED = frozenset((
    # an AI tool's redraw of the liquids in a bottle and a bucket and of the Reinforced Mob Bottle's bands (the user,
    # 2026-11-21)
    "benzene_bottle_fill", "benzene_bucket_fill", "coal_tar_bottle_fill", "coal_tar_bucket_fill",
    "creosote_oil_bottle_fill", "creosote_oil_bucket_fill", "reinforced_mob_bottle_bands",
    # another AI tool's redraw of the Heavy Hammer, as Nookworks' hammers (the user, 2026-11-21)
    "heavy_hammer",
    # the author's own drawings (2026-11-21)
    "coke", "coke_breeze",
    # the author's own Hand Truck, their fourth drawing (2026-11-24)
    "hand_truck",
))


def kept(folder, name):
    """True for one of the hand-finished icons: it is not written."""
    return Path(folder) == ITEM and name in HAND_FINISHED


def save(img, folder, name, seed, keep=(), tuning=texkit.SMOOTH, tile=False):
    img = finish(img, seed, keep=FRAME_KEEP + tuple(keep), tile=tile, **tuning)
    if not kept(folder, name):
        folder.mkdir(parents=True, exist_ok=True)
        img.save(folder / f"{name}.png")
    return img


def save_exact(img, folder, name):
    """Saved as drawn, unfinished: an overlay or icon whose every pixel is meant."""
    if kept(folder, name):
        return
    folder.mkdir(parents=True, exist_ok=True)
    img.save(folder / f"{name}.png")


def lamp(img, x, y):
    """Nookworks' status lamp, dark: two pixels and a bezel on their left (lit by the models' glowing overlay)."""
    put(img, x - 1, y, DARK_DK)
    rect(img, x, y, x + 1, y, LAMP_OFF)


def ramp_rows(img, x0, x1, y0, y1, ramp):
    """Rows lit from above: the top row brightest, the bottom in shadow."""
    hi, mid, lo, dk = ramp
    for y in range(y0, y1 + 1):
        c = hi if y == y0 else dk if y == y1 else mid if y < (y0 + y1) / 2 + 1 else lo
        hline(img, x0, x1, y, c)


# ---------------------------------------------------------------- the Long Hopper
# Drawn as Nookworks draws its pipes (its tools/textures/gen_mercury_pipe.py): a barrel shaded round across the width
# its models take (here columns 5..10, the pipe six across), a bolted collar band (rows 6..7, the ring's two pixels), a
# bore where a run ends; the funnel in Nookworks' machine steel, a near-black rim with pale studs over dark steel steps.

# the barrel's faint mottle: each of its shades a step lighter or darker here and there, as Nookworks mottles its
# Mercury Pipe (texkit's grain on black iron read as holes); saved as drawn


def fleck(c, step):
    return tuple(max(0, min(255, v + step)) for v in c)


def pipe():
    """
    Black iron, shaded round across columns 5..10 as a tube - lit along its middle, dark at both edges, the same either
    way across, since an arm turned half round shows it mirrored - and faintly mottled, so a straight run shows no seam.
    """
    rng = random.Random(4011)
    img = blank()
    for x in range(16):
        c = (IRON[3], IRON[1], IRON[0], IRON[0], IRON[1], IRON[3])[x - 5] if 5 <= x <= 10 else IRON[2]
        for y in range(16):
            roll = rng.random()
            shade = fleck(c, 5) if roll < 0.12 else fleck(c, -4) if roll < 0.22 else c
            put(img, x, y, shade)
    return img


def fitting():
    """
    A cast fitting's face (columns and rows 4..10, the seven pixels of tools/gen_models.py's fitting, taken whole):
    dark steel, its bevel lit along its top and left edge in DARK_HI - the lit line of Nookworks' cabinet frames, of the
    intake's rim and the anchor plate - and shaded along its foot and right. A lit edge only a step over the face (DARK
    on DARK_LO) came out ten levels apart on the game's face shading, so a bend read as a black box with one grey dot
    at its corner. Saved as drawn: drawn round columns 4..11 and taken from 4.5, its bevel showed as half-pixel slivers
    and a lone lit pixel floated in the face as a speck of dirt, with texkit's grain round it.
    """
    img = blank()
    rect(img, 0, 0, 15, 15, DARK_LO)
    hline(img, 4, 10, 4, DARK_HI)
    vline(img, 4, 4, 10, DARK_HI)
    hline(img, 5, 10, 10, DARK_DK)
    vline(img, 10, 5, 10, DARK_DK)
    return img


def collar():
    """
    The verdigris collar where the line meets a fitting, an intake or an outlet: its band (rows 6..7, the two pixels of
    its sides) lit along its top edge with a bolt head at each end, its face (columns and rows 4..11, a pixel showing
    round the pipe) lit and shaded round.
    """
    img = blank()
    rect(img, 0, 0, 15, 15, VERDIGRIS[1])
    hline(img, 0, 15, 6, VERDIGRIS[0])
    hline(img, 0, 15, 7, VERDIGRIS[2])
    for x in (5, 10):
        put(img, x, 6, BOLT)
        put(img, x, 7, BOLT_DK)
    hline(img, 4, 11, 4, VERDIGRIS[0])
    vline(img, 4, 4, 11, VERDIGRIS[0])
    hline(img, 4, 11, 11, VERDIGRIS[3])
    vline(img, 11, 5, 11, VERDIGRIS[3])
    return img


# texkit's smooth finish, quieter: on a step two pixels high its patches read as a stack of loose plates
QUIET = {"clusters": 0.3, "grain": 0.04, "size": 5, "reach": 1}
BORE = (12, 13, 15)
BORE_RIM = (54, 57, 63)


def bore():
    """Where a run ends: the collar's face round a dark bore (columns and rows 4..11)."""
    img = blank()
    rect(img, 0, 0, 15, 15, VERDIGRIS[1])
    hline(img, 4, 11, 4, VERDIGRIS[0])
    vline(img, 4, 4, 11, VERDIGRIS[0])
    hline(img, 4, 11, 11, VERDIGRIS[3])
    vline(img, 11, 5, 11, VERDIGRIS[3])
    rect(img, 5, 5, 10, 10, IRON[2])
    rect(img, 6, 6, 9, 9, BORE)
    hline(img, 6, 9, 6, BORE_RIM)
    vline(img, 6, 6, 9, BORE_RIM)
    return img


def band(ramp, sheen=None):
    """
    The band round an intake's waist, in its gear's metal: its sides (rows 0..2) a lit edge over a knurled middle - the
    gear's teeth - and a shaded foot; its underside (rows 3..12) plain, lit and shaded at its rim.
    """
    img = blank()
    hi, mid, lo, dk = ramp
    rect(img, 0, 0, 15, 15, mid)
    hline(img, 0, 15, 0, hi)
    for x in range(16):
        put(img, x, 1, hi if x % 2 == 0 else lo)
    hline(img, 0, 15, 2, dk)
    if sheen:
        for x in (4, 11):
            put(img, x, 0, sheen)
    for i in range(3, 13):
        put(img, 3, i, hi)
        put(img, 12, i, lo)
    return img


def intake_rim():
    """
    The funnel's rim from outside (rows 0..2): Nookworks' near-black frame lit along its top edge, a pale stud at each
    corner, rivets between - a step over the bowl's dark steel, not under it (all near-black, from above the funnel read
    as a black tray with four studs).
    """
    img = blank()
    rect(img, 0, 0, 15, 15, BAR)
    hline(img, 0, 15, 0, DARK_HI)
    hline(img, 0, 15, 2, BAR_SH)
    for x in (4, 11):                                 # its rivets as far in from either end (one at 8 stood off the middle)
        put(img, x, 1, STUD_LO)
    for sx, lit in ((0, True), (14, False)):
        put(img, sx, 0, STUD if lit else STUD_LO)
        put(img, sx + 1, 0, STUD_LO if lit else STUD)
        put(img, sx, 1, STUD_LO if lit else STUD_HI)
        put(img, sx + 1, 1, STUD_HI if lit else STUD_DK)
    return img


def intake_top():
    """The rim from above: the frame two pixels wide round the bowl, studs at its corners."""
    img = blank()
    plan_cabinet(img, DARK_DK)
    return img


# the bowl's taper a step under its lit edge
INTAKE_SHADE = (44, 46, 51)


def intake_body():
    """A step of the funnel's taper from the side (rows 0..2, the bowl's three pixels): its lit edge, a step of shade and
    dark steel under it, as the spout's steps are shaded (one flat shade read as a grey slab); below, plain."""
    img = blank()
    rect(img, 0, 0, 15, 15, DARK_LO)
    hline(img, 0, 15, 0, DARK)
    hline(img, 0, 15, 1, INTAKE_SHADE)
    return img


def intake_inside():
    """The bowl's inner walls (rows 0..4, the rim's and the bowl's in one plane): under the rim's shadow, dark steel - the
    funnel's steps' own - going into shadow toward the floor."""
    img = blank()
    for y in range(16):
        hline(img, 0, 15, y, BAR_SH if y == 0 else DARK if y < 5 else DARK_LO if y < 10 else DARK_DK)
    return img


# the grate's bars where they cross, a step over the bars' own lit steel
GRATE_CROSS = (96, 100, 108)


def intake_floor():
    """The bowl's floor (columns and rows 2..13): a grate of lit steel bars over the dark throat, in a dark frame - the
    grate reads from above (iron bars on the near-black throat were lost)."""
    img = blank()
    rect(img, 0, 0, 15, 15, DARK_DK)
    rect(img, 3, 3, 12, 12, BORE)
    for i in (4, 7, 10):
        hline(img, 3, 12, i, DARK_HI)
        vline(img, i, 3, 12, DARK_HI)
    for x in (4, 7, 10):
        for y in (4, 7, 10):
            put(img, x, y, GRATE_CROSS)
    return img


# the spout's sides, row by row from the lit edge where a step turns in to the one behind it
SPOUT_ROWS = (DARK_HI, (58, 62, 67), DARK, DARK, DARK_LO)


def spout():
    """
    The outlet spout's two steps (tools/gen_models.py's outlet_models), laid out for them: their sides - the flare's
    five rows (columns 0..9), the neck's the first three of them (columns 0..7) - each lit along row 0, the edge where
    the step turns in to the one behind it, dark steel going into shadow toward the step before it; their backs, a ring
    a pixel wide round each, lit along its top and left - the flare's ten across (columns and rows 6..15) and the neck's
    eight inside it (7..14), round the pipe's way in. A side's rows go from its lit edge through two steps of shade into
    the step before it (the neck's three rows the flare's first three), its last column in shadow where it turns the
    corner to the next side. Drawn exact and unmottled: texkit's specks on so dark a step read as holes, and flecks over
    one flat shade read as a grey slab.
    """
    img = blank()
    rect(img, 0, 0, 15, 15, DARK)
    for y, c in enumerate(SPOUT_ROWS):
        hline(img, 0, 9, y, c)
    vline(img, 9, 0, len(SPOUT_ROWS) - 1, BAR_SH)
    for lo, hi in ((6, 15), (7, 14)):
        hline(img, lo, hi, lo, DARK_HI)
        vline(img, lo, lo, hi, DARK_HI)
        hline(img, lo + 1, hi, hi, DARK_DK)
        vline(img, hi, lo + 1, hi, DARK_DK)
    return img


def outlet_lip():
    """The brass lip round the spout's mouth from the side (rows 0..1: lit at the mouth, shaded behind); its back plain.
    Saved as drawn, as Nookworks' brass_fitting is: texkit's specks on a lip two pixels deep read as a nick and a spark."""
    img = blank()
    rect(img, 0, 0, 15, 15, BRASS)
    hline(img, 0, 15, 0, BRASS_HI)
    hline(img, 0, 15, 1, BRASS_LO)
    return img


def outlet_flap():
    """
    The spout's mouth (columns and rows 2..13): the brass lip two pixels round it, and inside its flap shut - a steel
    plate hinged along its top, two brass knuckles. Drawn still (the user, 2026-10-26: swung open and shut while items
    came through, it flickered). Saved as drawn, as outlet_lip is: texkit's sparks and nicks on a two-pixel lip, and its
    specks on the small flap, read as dirt.
    """
    img = blank()
    rect(img, 0, 0, 15, 15, BRASS)
    hline(img, 2, 13, 2, BRASS_HI)
    vline(img, 2, 2, 13, BRASS_HI)
    hline(img, 2, 13, 13, BRASS_DK)
    vline(img, 13, 3, 13, BRASS_DK)
    hline(img, 3, 12, 12, BRASS_LO)
    vline(img, 12, 3, 12, BRASS_LO)
    rect(img, 4, 4, 11, 11, PALE_LO)
    hline(img, 4, 11, 5, PALE)
    hline(img, 4, 11, 11, PALE_DK)
    vline(img, 11, 5, 11, PALE_DK)
    for x in (5, 6, 9, 10):
        put(img, x, 4, BRASS_HI if x in (5, 9) else BRASS_LO)
    for x in (4, 7, 8, 11):
        put(img, x, 4, PALE_DK)
    return img


# ---------------------------------------------------------------- machines

# gravel's greys, as Nookworks' Sifter shows what it sifts
GRAVEL = ((160, 150, 136), (140, 132, 120), (122, 114, 104), (104, 98, 90))
MESH_GAP = (52, 46, 34)
MESH_HOLE = (26, 23, 18)


# ---------------------------------------------------------------- the lower cabinets
# The Electric Sifter, the Auto Brewer and the Enchanter stand as Nookworks' Crusher, Printing Press and Compressor do:
# a lower cabinet (its elevation from row LOW: the Sifter's and the Enchanter's twelve pixels high, rows 4..15; the
# Brewer's eleven, rows 5..15), and on its lid the part of the machine that says what it does (the rows over it) - the
# sifter's tray on its springs, the brewer's stand and bottles, the enchanter's book on its lectern. Each side its own:
# the sifter's shaker motor, the brewer's sight tube, the enchanter's shelf of books.
#
# Each front has one feature of its own across its panel (columns 3..12), as Nookworks' Crusher has its toothed slot and
# its Printing Press its paper slot - not one small window and a vent on every front, which read as one machine in a
# row of them, its window's picture swapped. The status lamp sits at the top right of the panel, just under the lid, as
# on Nookworks' Printing Press, Compressor and Crusher, so a row of running machines, theirs and ours, light at one
# height (its glowing overlay: tools/gen_models.py's low_machine, from the same row); the feature under it.
LOW = 4
BREWER_LOW = 5
LAMP_X = 11
# what a front's finishing leaves as drawn: the lamp and the brass (texkit's patches on a window's frame read as wear on
# polished brass)
FRONT_KEEP = (LAMP_OFF, BRASS_HI, BRASS, BRASS_LO, BRASS_DK)


def low_cabinet(img, top=LOW):
    """A lower cabinet's frame round its panel, rows {@code top}..15."""
    cabinet_elev(img, top, 15)


def lamp_row(low):
    """The lamp's row on a lower cabinet whose elevation starts at row {@code low}: its panel's top row."""
    return low + 2


def low_front(low):
    """A lower cabinet's front, its lamp at the panel's top right; its feature is drawn from the row under the lamp."""
    img = blank()
    low_cabinet(img, low)
    lamp(img, LAMP_X, lamp_row(low))
    return img


def window(img, x0, y0, x1, y1):
    """A window's brass frame round x0..x1, y0..y1, as Nookworks' Electric Furnace's: lit along its top and down its left,
    in shadow along its foot and right; its inside (x0+1..x1-1, y0+1..y1-1) is left for what it shows."""
    rect(img, x0, y0, x1, y1, BRASS_LO)
    hline(img, x0, x1, y0, BRASS_HI)
    vline(img, x0, y0, y1, BRASS)
    hline(img, x0 + 1, x1, y1, BRASS_DK)
    vline(img, x1, y0 + 1, y1, BRASS_DK)


def recess(img, x0, y0, x1, y1, inside=BAR_SH):
    """An opening in the panel with no glass, x0..x1, y0..y1, as Nookworks' Crusher's slot: its top edge in shadow, its
    sill lit; its inside {@code inside}."""
    rect(img, x0, y0 + 1, x1, y1 - 1, inside)
    hline(img, x0, x1, y0, DARK_DK)
    hline(img, x0, x1, y1, DARK_HI)


def louvres(img, x0, x1, rows):
    """Louvres across columns x0..x1, one at each of {@code rows}: the slit in shadow, its lip lit under it."""
    for y in rows:
        hline(img, x0, x1, y, BAR_SH)
        hline(img, x0, x1, y + 1, DARK_HI)


def sifter_tray_band(img):
    """
    The tray on the sifter's lid, edge on (12 across, y 14..16, rows 0..1): its brass rim, two bolts in it, its foot.
    Under it (y 12..14, rows 2..3) the coil springs at its corners it shakes on, the dark gap between them.
    """
    band_row(img, 0, 2, 13, (BRASS_HI, BRASS, BRASS_LO, BRASS_DK))
    put(img, 4, 0, BOLT)
    put(img, 11, 0, PALE)
    band_row(img, 1, 2, 13, (BRASS_LO, BRASS_LO, BRASS_DK, BRASS_DK))
    rect(img, 3, 2, 12, 3, BAR_SH)
    for x in (3, 12):
        put(img, x, 2, PALE_LO)
        put(img, x, 3, PALE_DK)
    put(img, 4, 2, PALE_DK)
    put(img, 4, 3, PALE_LO)
    put(img, 11, 2, PALE_DK)
    put(img, 11, 3, PALE_LO)


# the fines on the Electric Sifter's front, falling and heaped, in greys tinted by what is heaped on its tray
# (client/SifterTint: ElectricSifterBlock.Heap's colour, its HEAPS lit tone, gravel's with none): each grey a heap's
# tone over its lit one, near enough for all of them (lit, mid, shaded, dark)
FINES_GREY = ((255, 255, 255), (218, 218, 218), (179, 179, 179), (140, 140, 140))
# the bay the fines are heaped in: mid-dark steel, a step over the panel's shadow (black, it read as a mouth's cavity)
CHUTE_BACK = DARK_LO
# the discharge chute's spout over it (x0, x1): Nookworks' pale steel, three across, over the bay's right end under the
# lamp's left - its lip in PALE, not lit, so a heap's crest is the brightest thing on the front, and its throat only
# under its right two (a lit lip four across over a grain and a mound, all on one upright, read as an hourglass)
SIFTER_SPOUT = (8, 10)
# what falls from it and where it heaps (x, row, its grey: FINES_GREY's index): one grain on its way down under the
# spout, a row clear of the heap; the heap piled against the bay's right wall under the spout, its crest lit where the
# grain lands, its slope trailing off to the left - nothing symmetric about the spout, nothing paired either side of
# the middle (a bar the width of the bay read as a mouth, specks paired over it as eyes). Its greys mostly the lit two,
# so a dark heap (mud, soul sand, deepslate gravel) still stands off the bay's dark steel
FINES_FALLING = ((9, 9, 1),)
FINES_HEAP = ((4, 12, 2), (5, 12, 1), (6, 12, 1), (7, 12, 1), (8, 12, 1), (9, 12, 1), (10, 12, 1),
              (6, 11, 2), (7, 11, 1), (8, 11, 1), (9, 11, 0), (10, 11, 1))
# the pan the heap lies in, on the bay's sill (x0, x1): pale steel a step down (PALE_DK), so a dark heap stands on a lit
# edge and a pale one over a darker one, and an idle, empty sifter shows an empty pan under its spout
SIFTER_PAN = (4, 10)
# the panel round a front's one feature, finished in soft patches with no single-pixel grain: texkit's specks on the
# plain panel beside it read as dirt, or as a pair of eyes beside a mound
FRONT_SOFT = {"clusters": 0.45, "grain": 0.0, "size": 5, "reach": 1}


def sifter_front():
    """
    The Electric Sifter's front: under its tray, the discharge chute the fines come down from the screen, in Nookworks'
    Compressor's idiom - its spout in pale steel (SIFTER_SPOUT) over the bay's right end, its lip over a throat stepped
    in under its right two, in shadow - into a dark bay under it, its top edge in shadow and its sill lit, and on the
    sill a pan of pale steel (SIFTER_PAN) the fines heap in. What falls from the spout and heaps in the pan is its
    overlay (sifter_fines, there only while the tray holds something or the sifter runs), tinted by what is on the
    tray, so the front shows what the tray holds. The lamp at the panel's top right, over the bay's end. (A brass window
    across the panel was one module repeated along a row of machines; a curtain of specks over a bar in it read as a
    face; a lit lip over a grain and a mound on one upright, as an hourglass.)
    """
    img = low_front(LOW)
    sifter_tray_band(img)
    rect(img, 3, 9, 10, 12, CHUTE_BACK)               # the bay
    hline(img, 3, 10, 8, DARK_DK)
    hline(img, 3, 10, 13, DARK_HI)
    hline(img, *SIFTER_PAN, 13, PALE_DK)              # the pan on its sill
    x0, x1 = SIFTER_SPOUT                             # the spout: its lip, its throat stepped in under its right two
    hline(img, x0, x1, 7, PALE)
    put(img, x1 - 1, 8, PALE_LO)
    put(img, x1, 8, PALE_DK)
    return img


def sifter_fines():
    """
    The fines on the Electric Sifter's front, an overlay over its bay (tools/gen_models.py's electric_sifter_fines,
    tint index 0), in greys (FINES_GREY): a grain falling from the spout, a row clear of the heap, and the heap itself,
    piled against the bay's right wall, lit at its crest under the spout, its slope trailing off to the left
    (FINES_FALLING, FINES_HEAP) - nothing paired either side of the middle, nothing light side by side.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x, y, grey in FINES_FALLING + FINES_HEAP:
        put(img, x, y, FINES_GREY[grey])
    return img


def sifter_side():
    """
    Its side: the motor that shakes the tray, seen through its window as Nookworks' Motor shows its own - copper
    windings, upright turns lit and shaded in turn, their tops catching the light and their feet in shadow, a pale glint
    on the glass at its upper left - and louvres to cool it. (Copper shaded on a diagonal, a dark band through it, read
    as a patch of rust.)
    """
    img = blank()
    sifter_tray_band(img)
    low_cabinet(img)
    rect(img, 8, 7, 13, 12, BAR_SH)                   # the window
    for x in range(9, 13):                            # the windings: a turn every other column, the groove beside it
        turn = x % 2 == 1
        put(img, x, 8, COPPER_HI if turn else COPPER)
        vline(img, x, 9, 10, COPPER if turn else COPPER_LO)
        put(img, x, 11, COPPER_DK)
    put(img, 9, 8, PALE_LO)                           # the glass's glint
    hline(img, 8, 13, 13, DARK_HI)
    louvres(img, 3, 6, (7, 9, 11))
    return img


def sifter_top():
    """Its lid, under the tray: the frame round a dark plate."""
    img = blank()
    plan_cabinet(img)
    return img


# what the Electric Sifter can have heaped on its tray (ElectricSifterBlock.Heap), each in its own four tones (lit, mid,
# shaded, dark), picked by eye from the block it shows - drawn here, no pixel taken from any texture: gravel's greys,
# sand's, red sand's, dirt's (coarse and rooted dirt's too), mud's, soul sand's, and Nookworks' deepslate gravel, nether
# grit, end gravel and crude salt
HEAPS = {
    "gravel": GRAVEL,
    "sand": ((219, 207, 163), (206, 192, 142), (180, 166, 118), (150, 136, 96)),
    "red_sand": ((196, 110, 44), (172, 92, 34), (140, 72, 26), (108, 54, 20)),
    "dirt": ((150, 108, 74), (122, 86, 58), (96, 66, 44), (72, 50, 34)),
    "mud": ((92, 84, 88), (74, 68, 72), (58, 53, 57), (44, 40, 44)),
    "soul_sand": ((102, 80, 64), (84, 64, 52), (66, 50, 40), (50, 38, 30)),
    "deepslate_gravel": ((112, 112, 120), (94, 93, 100), (76, 74, 80), (56, 54, 60)),
    "nether_grit": ((166, 82, 66), (146, 66, 60), (122, 48, 50), (92, 30, 34)),
    "end_gravel": ((236, 236, 178), (220, 221, 160), (196, 198, 138), (160, 160, 106)),
    "salt": ((236, 232, 226), (214, 208, 202), (184, 176, 172), (150, 142, 140)),
}


# the heap on the tray: each row's span (x first..last), a round mound inside the mesh clear of the rim's shadow; and
# the loose grains (x, y, tone) set over its bands
HEAP_ROWS = {5: (6, 8), 6: (5, 9), 7: (4, 10), 8: (4, 10), 9: (4, 10), 10: (5, 9), 11: (6, 8)}
HEAP_GRAINS = ((8, 7, 0), (9, 8, 1), (5, 9, 2))


def sifter_tray(heap=None):
    """
    The tray seen from above (12 across, x 2..14): a brass rim round a brass mesh over the dark, a wire every third
    pixel; with a block in, it heaped on it in {@code heap}'s tones (HEAPS): one round mound (HEAP_ROWS) lit at its
    upper left and falling into shade toward the lower right, its shaded outline its own darkest tone, a few loose
    grains breaking the bands so it reads as gravel or sand rather than a ball. (Its cells shaded by modulo formulas
    fell in diagonal hatching, with spurs and lone specks off its edge: a grey star or X with holes, not a heap.)
    """
    loaded = heap is not None
    img = blank()
    rect(img, 0, 0, 15, 15, BAR)
    rect(img, 2, 2, 13, 13, BRASS)
    hline(img, 2, 13, 2, BRASS_HI)
    vline(img, 2, 2, 13, BRASS_HI)
    hline(img, 3, 13, 13, BRASS_DK)
    vline(img, 13, 3, 13, BRASS_DK)
    rect(img, 3, 3, 12, 12, MESH_HOLE)
    for i in (3, 6, 9, 12):
        hline(img, 3, 12, i, BRASS_LO)
        vline(img, i, 3, 12, BRASS_LO)
    for i in (6, 9):
        for j in (6, 9):
            put(img, i, j, BRASS)
    hline(img, 4, 12, 3, BRASS_DK)                    # the rim's shadow on the mesh
    vline(img, 3, 4, 12, BRASS_DK)
    if loaded:
        ramp = HEAPS[heap]
        for y, (x0, x1) in HEAP_ROWS.items():
            for x in range(x0, x1 + 1):
                d = (x - 7) + (y - 8)                 # toward the lower right, away from the light
                tone = 0 if d <= -3 else 1 if d <= 0 else 2 if d <= 2 else 3
                if (x == x1 or y == 11 or (y == 10 and x == x0)) and x + y >= 15:
                    tone = min(tone + 1, 3)           # its shaded outline in its own darkest tone
                put(img, x, y, ramp[tone])
        for x, y, tone in HEAP_GRAINS:
            put(img, x, y, ramp[tone])
    return img


# the line wound on the reel: lit, its body, the shadow between turns, the turns' undersides
LINE_HI, LINE, LINE_LO, LINE_DK = (204, 200, 186), (166, 162, 148), (124, 120, 110), (96, 92, 84)


# the catch in the Fishing Machine's live well: a cod, in tones of vanilla's (lit, mid, shaded) and its eye
COD = ((214, 184, 140), (178, 146, 104), (132, 104, 72))
COD_EYE = (40, 34, 30)
DEEP_WATER = (18, 32, 80)


def fishing_front():
    """
    The Fishing Machine's front: a window onto its live well, framed in brass as Nookworks' Electric Furnace's oven
    window - the air over the water dark, the water's surface lit and deepening down, a cod swimming in it (facing left,
    its tail fanned, a fin on its back) and bubbles rising off it. It reads as fishing before a rod is fitted, which its
    recipe has none of. The lamp under it. (Its reel, small and dark in this window, read as a grey blob with a cross.)
    """
    img = blank()
    cabinet_elev(img, 0, 15)
    window(img, 3, 3, 12, 12)
    rect(img, 4, 4, 11, 5, GLASS_DK)                 # the air over the water, the glass catching the light
    put(img, 4, 4, GLASS)
    # the water a step darker than Nookworks' own, so the window does not shout beside its Electrolytic Cell's bath
    for y, c in ((6, WATER[1]), (7, WATER[2]), (8, WATER[2]), (9, WATER[3]), (10, WATER[3]), (11, DEEP_WATER)):
        hline(img, 4, 11, y, c)
    put(img, 4, 7, WATER[1])
    lit, mid, shaded = COD
    for x, y, c in ((6, 8, lit), (7, 8, lit), (8, 8, mid), (6, 9, mid), (7, 9, mid), (8, 9, shaded),   # its body
                    (5, 8, COD_EYE), (5, 9, shaded),                                                   # its head
                    (9, 8, shaded), (10, 7, mid), (10, 9, shaded),                                     # its tail
                    (6, 7, shaded)):                                                                   # its fin
        put(img, x, y, c)
    put(img, 8, 6, GLASS_HI)                         # bubbles rising off it
    put(img, 9, 5, GLASS_HI)
    put(img, 10, 4, GLASS)
    lamp(img, 11, 13)
    return img


def reel(img, cx, cy):
    """A reel side on, six across round ({@code cx}, {@code cy}): its rim brass, lit at the upper left; the line wound on
    it inside; its brass hub; the crank's arm out to a knob."""
    for y in range(cy - 3, cy + 3):
        for x in range(cx - 3, cx + 3):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx, dy)
            lean = dx + dy
            if d > 3.1:
                continue
            if d > 2.0:
                c = BRASS_HI if lean < -1.5 else BRASS if lean < 1.5 else BRASS_DK
            elif d > 0.8:
                c = LINE if lean < -0.5 else LINE_LO if lean < 1.5 else LINE_DK
            else:
                c = BRASS_HI if lean < 0 else BRASS_LO
            put(img, x, y, c)
    put(img, cx + 1, cy + 1, DARK_HI)                # the crank's arm, and its knob
    put(img, cx + 2, cy + 2, DARK)
    put(img, cx + 3, cy + 3, PALE)


def fishing_side():
    """
    Its side: louvres for the reel's motor, and under them, set in the panel, the reel its line is wound on - a brass
    rim round the line (not dark steel, which ran into the frame), the crank's arm out to a pale knob. One round thing on
    the face, its louvres plain bars over it.
    """
    img = blank()
    cabinet_elev(img, 0, 15)
    louvres(img, 3, 12, (3, 5))
    rect(img, 3, 7, 12, 13, DARK_DK)                 # the reel's recess
    hline(img, 3, 12, 7, BAR_SH)
    reel(img, 7, 10)
    return img


def fishing_back():
    """
    Its back, under the rod, to the water: the side's louvres carried on down the face for the reel motor's air, nothing
    round on it. (The side's reel on the back too stood level with the reel beside it, the corner post between them -
    a pair of goggle eyes from either back corner, the view from across its pool.)
    """
    img = blank()
    cabinet_elev(img, 0, 15)
    louvres(img, 3, 12, (3, 5, 7, 9, 11))
    return img


def fishing_top():
    """Its lid: the frame round a dark plate; at the back edge the brass plate the rod's socket stands on, and beside it
    the spool of spare line (both modelled: tools/gen_models.py)."""
    img = blank()
    plan_cabinet(img)
    rect(img, 5, 2, 10, 6, BRASS_LO)
    hline(img, 5, 10, 6, BRASS_DK)
    vline(img, 10, 2, 6, BRASS_DK)
    vline(img, 5, 2, 5, BRASS)
    return img


def fishing_spool():
    """
    The spool of spare line on its lid, laid out for tools/gen_models.py (lying on its axis, east to west: a flange of
    dark steel at either end, the line wound on the drum between them, set in from their rims, so it has a reel's shape
    from any side - a box of line read as a pale cube): the drum's sides (column 0, rows 0..1), lit along its top; its top
    (column 2, rows 0..1); a flange's face (columns 4..6, rows 0..2), dark steel lit at its upper left round a brass boss;
    a flange's rim, its edge (column 7, rows 0..2) and its top (column 8, rows 0..2), lit.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    put(img, 0, 0, LINE_HI)
    put(img, 0, 1, LINE_LO)
    put(img, 2, 0, LINE)
    put(img, 2, 1, LINE_HI)
    for y in range(3):
        for x in range(3):
            put(img, 4 + x, y, DARK_HI if x + y == 0 else DARK if x + y < 3 else DARK_LO)
    put(img, 5, 1, BRASS)
    for y, c in enumerate((DARK_HI, DARK, DARK_LO)):
        put(img, 7, y, c)
    vline(img, 8, 0, 2, DARK_HI)
    return img


def fishing_bobber():
    """The bobber at the line's end: red over white as vanilla's float is, lit on top - its top half for the cap, the
    lower for the belly, so a two-pixel box shows both."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        if y < 8:  # the cap
            c = (226, 78, 64) if y < 2 else (196, 44, 40) if y < 6 else (158, 32, 30)
        else:  # the belly
            c = (236, 234, 226) if y < 10 else (206, 204, 194)
        hline(img, 0, 15, y, c)
    return img


# the brew in the Auto Brewer's sight tube is its bottle place 0's (an overlay in greys, BREW_GREY, tinted as that
# bottle's brew is: tools/gen_models.py's auto_brewer), the tube empty glass where no bottle stands there
TUBE_BREW = ((4, 10, 0), (5, 10, 1), (4, 11, 1), (5, 11, 0), (4, 12, 1), (5, 12, 2))  # (x, row, grey), a bubble at (5, 11)
# the brew in a bottle behind the front's glass (FRONT_BOTTLES), the same way: a body two by two, lit at its upper left
FRONT_BREW = ((8, 10, 0), (9, 10, 1), (8, 11, 1), (9, 11, 2))  # (x, row, grey) on the bottles' sheet
BOTTLE_GLASS = ((214, 228, 234), (168, 194, 204), (124, 150, 162))
# the shaded foot of a bottle's glass behind the front's window, a step under BOTTLE_GLASS: no black in a bottle (a
# black pixel at each one's foot, with the gaps between them, made a light-and-dark checker that read as teeth)
BOTTLE_GLASS_DK = (84, 104, 114)
CORK = ((168, 128, 84), (132, 96, 58))
# where each bottle stands on the Auto Brewer's lid (its north-west corner, in pixels; three across): bottle place 0 at
# the east, 1 and 2 at the west, as a brewing stand's; tools/gen_models.py stands them there
BREWER_BOTTLES = ((10, 7), (3, 3), (3, 10))


# the burner along the foot of the Auto Brewer's window: Nookworks' Electric Furnace's cold coil, dull copper while it
# stands, glowing while it brews (its lit front, and its glow: tools/gen_models.py) - one row of it only, under a shelf
# of bottles, so the front is not that furnace's again
COIL_COLD = ((150, 84, 52), (98, 48, 30))
# its row on the front: what glows while it brews (tools/gen_models.py's burner glow takes it)
BURNER_ROW = 12
# the bottles standing on it behind the front's glass, each its left column (two across, three high: its neck a single
# cork pixel at its left, the chamber beside it, over a body of glass two by two, lit at its upper left and shaded to
# its lower right - a narrow top over a wider body, nothing dark inside it), for the bottle places on the lid as seen
# from the front: place 2 (at
# the front of the lid's west) at the left, place 1 (the back of the west, further in) beside it, place 0 (the east) at
# the right. In the base texture empty glass; each place's brew is an overlay over its body (FRONT_BREW, in greys), drawn
# with the bottle in that place and tinted as it is (tools/gen_models.py's auto_brewer), so the front shows what the lid
# holds
FRONT_BOTTLES = {2: 4, 1: 7, 0: 10}
# the chamber behind them, the glass dark while it stands and warm with the burner's glow while it brews
CHAMBER_WARM = (46, 28, 24)


def brewer_front(lit=False):
    """
    The Auto Brewer's front: a low window across the panel, framed in brass, onto its brewing chamber - three bottles
    standing on the burner, each taller than it is wide (a corked neck over a body of glass lit at its upper left), empty glass
    here (FRONT_BOTTLES: each place's brew is drawn over its body while a bottle stands in it) - and the burner's coil
    along the window's foot under them, as a brewing stand's blaze burns under its bottles: dull copper while it stands,
    glowing while it brews ({@code lit}), the chamber behind them warming. The lamp over it. (A whole window of coils read
    as Nookworks' Electric Furnace's front; bottles a pixel high on a shelf, in fixed colours, as a strip of swatches
    saying the wrong brews; bottles with a black pixel at each one's foot, light and dark in turn across the window, as
    a row of teeth.)
    """
    img = low_front(BREWER_LOW)
    window(img, 3, 8, 12, 13)
    rect(img, 4, 9, 11, 11, CHAMBER_WARM if lit else GLASS_DK)
    for x in range(4, 12):                            # the coil, its loops brighter every third pixel
        put(img, x, BURNER_ROW, (FIRE[0] if x % 3 == 1 else FIRE[1]) if lit else (COIL_COLD[0] if x % 3 == 1 else COIL_COLD[1]))
    for x0 in FRONT_BOTTLES.values():                 # the bottles: a corked neck, its empty body lit at its upper left
        put(img, x0, 9, CORK[0])
        put(img, x0, 10, BOTTLE_GLASS[1])
        put(img, x0 + 1, 10, BOTTLE_GLASS[2])
        put(img, x0, 11, BOTTLE_GLASS[2])
        put(img, x0 + 1, 11, BOTTLE_GLASS_DK)
    return img


def brewer_side():
    """
    Its side: a sight tube of the brew, brass caps at its ends - empty glass, catching the light down its left, until a
    bottle stands in place 0, whose brew then shows in it (TUBE_BREW: tools/gen_models.py's auto_brewer tints it, as the
    bottle is tinted; drawn rose whatever stood there, it told the wrong brew); vents for the burner's heat.
    """
    img = blank()
    low_cabinet(img, BREWER_LOW)
    rect(img, 4, 7, 5, 13, BRASS)                     # the tube's caps (the glass between them)
    put(img, 4, 7, BRASS_HI)
    put(img, 5, 7, BRASS_LO)
    put(img, 4, 13, BRASS_LO)
    put(img, 5, 13, BRASS_DK)
    rect(img, 4, 8, 5, 12, GLASS_DK)
    vline(img, 4, 8, 10, GLASS)                       # the empty glass catching the light
    put(img, 4, 8, GLASS_HI)
    vline(img, 6, 8, 12, DARK_HI)
    vline(img, 3, 8, 12, DARK_DK)
    louvres(img, 8, 12, (8, 10))
    return img


def brewer_top():
    """
    Its lid: the frame round a dark plate, the stand's foot plate in its middle (modelled), and a brass collar where each
    bottle stands (bare where none is in): one at the east, two at the west, as a brewing stand holds them.
    """
    img = blank()
    plan_cabinet(img)
    for x0, z0 in BREWER_BOTTLES:
        rect(img, x0 - 1, z0 - 1, x0 + 3, z0 + 3, BRASS_LO)
        hline(img, x0 - 1, x0 + 3, z0 - 1, BRASS)
        vline(img, x0 - 1, z0 - 1, z0 + 3, BRASS)
        rect(img, x0, z0, x0 + 2, z0 + 2, DARK_DK)
        put(img, x0 + 1, z0 + 1, BAR_SH)
    return img


# the brew in a bottle, in greys to be tinted by what is in it (AutoBrewerTint: each place's potion's own colour, as a
# potion's icon is tinted): lit down its left and across its top, shaded at its lower right
BREW_GREY = ((255, 255, 255), (222, 222, 222), (176, 176, 176))


def brewer_bottles():
    """
    A bottle, laid out for tools/gen_models.py's auto_brewer (its three places stand the same bottle, each tinted by
    its own brew): row 0 the cork; row 1 the glass neck; row 2 the glass shoulder from the side, lit down its left;
    rows 3..4 the brew from the side, in greys to be tinted (columns 0..2); rows 5..7 the shoulder from above round the
    neck. The cork's top at (0, 0). Columns 4..5, rows 10..12: the brew in the cabinet's sight tube, where it shows on its
    sides, in greys too (TUBE_BREW), tinted as bottle place 0. Columns 8..9, rows 10..11: the brew in a bottle behind the
    front's glass (FRONT_BREW), tinted as its place.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    hline(img, 0, 2, 0, CORK[0])
    put(img, 2, 0, CORK[1])
    hline(img, 0, 2, 1, BOTTLE_GLASS[1])
    hline(img, 0, 2, 2, BOTTLE_GLASS[1])
    put(img, 0, 2, BOTTLE_GLASS[0])
    put(img, 2, 2, BOTTLE_GLASS[2])
    hline(img, 0, 2, 3, BREW_GREY[0])
    hline(img, 0, 2, 4, BREW_GREY[1])
    put(img, 2, 3, BREW_GREY[1])
    put(img, 2, 4, BREW_GREY[2])
    rect(img, 0, 5, 2, 7, BOTTLE_GLASS[1])
    put(img, 0, 5, BOTTLE_GLASS[0])
    put(img, 1, 5, BOTTLE_GLASS[0])
    put(img, 2, 7, BOTTLE_GLASS[2])
    for x, y, grey in TUBE_BREW:                      # the brew in the sides' sight tube, where it is on the side
        put(img, x, y, BREW_GREY[grey])
    for x, y, grey in FRONT_BREW:                     # and in a bottle behind the front's glass
        put(img, x, y, BREW_GREY[grey])
    return img


def brewer_stand():
    """
    The stand, laid out for tools/gen_models.py's auto_brewer, in clean brass: its rod's sides (columns 0..1, rows
    0..3) lit down the left and darker down the right, a dark collar at its foot where it stands in the foot plate; the
    rod's top (columns 2..3, rows 0..1); the arms (a pixel thick), their tops lit (row 6), their sides (row 7), their
    undersides in shadow (row 8); the foot plate's top (columns 4..7, rows 0..3), dark steel lit at its upper left, and
    its edge (columns 4..7, row 4), a brass rim.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    vline(img, 0, 0, 3, BRASS_HI)
    vline(img, 1, 0, 3, BRASS_LO)
    put(img, 0, 3, BRASS_LO)
    put(img, 1, 3, BRASS_DK)
    put(img, 2, 0, BRASS_HI)
    put(img, 3, 0, BRASS)
    put(img, 2, 1, BRASS)
    put(img, 3, 1, BRASS_LO)
    hline(img, 0, 15, 6, BRASS_HI)
    hline(img, 0, 15, 7, BRASS)
    hline(img, 0, 15, 8, BRASS_DK)
    rect(img, 4, 0, 7, 3, DARK)
    hline(img, 4, 7, 0, DARK_HI)
    vline(img, 4, 0, 3, DARK_HI)
    hline(img, 5, 7, 3, DARK_LO)
    vline(img, 7, 1, 3, DARK_LO)
    hline(img, 4, 7, 4, BRASS)
    put(img, 7, 4, BRASS_LO)
    return img


# the Enchanter's: Nookworks' liquid experience, as its gauges draw it; lapis; the books on its shelf
XP = ((206, 250, 124), (124, 204, 52), (104, 184, 42), (72, 142, 30))
LAPIS = ((70, 104, 196), (44, 70, 148), (28, 46, 104))
SPINES = ((120, 44, 36), (52, 70, 122), (64, 96, 58), (104, 74, 46), (96, 60, 110), (138, 112, 66))
PAGE = ((236, 228, 206), (214, 204, 178), (176, 164, 136))
LEATHER = ((150, 62, 46), (118, 44, 34), (86, 30, 24))
INK = (204, 194, 168)
GLINT = (176, 120, 236)


def enchanter_front():
    """
    The Enchanter's front: a tank of its liquid experience across the panel, framed in brass - Nookworks' green under the
    dark of the glass, its surface lit, bubbles rising through it and one breaking at the surface. The lamp over it. (The
    book it works from lies open on its lid; its lapis is set in the lid's front edge.)
    """
    img = low_front(LOW)
    window(img, 3, 7, 12, 13)
    rect(img, 4, 8, 11, 9, GLASS_DK)
    put(img, 4, 8, GLASS)
    put(img, 5, 8, GLASS)
    hline(img, 4, 11, 10, XP[1])                      # the surface
    hline(img, 4, 11, 11, XP[2])
    hline(img, 4, 11, 12, XP[3])
    put(img, 4, 10, XP[0])
    put(img, 4, 11, XP[1])
    for x, y in ((6, 12), (7, 11), (10, 12), (10, 11)):
        put(img, x, y, XP[0])                         # bubbles rising
    put(img, 9, 10, XP[0])                            # and one breaking at the surface (a dim one in the air over it
                                                      # read as a smudge on the glass)
    return img


def enchanter_side():
    """
    Its side: a shelf of books set into the panel, as the bookshelves round it it counts - spines of muted leathers,
    of a few heights, a gilt band on some; the shelf's brass edge under them.
    """
    img = blank()
    low_cabinet(img)
    rect(img, 3, 6, 12, 12, DARK_DK)                  # the recess
    hline(img, 3, 12, 6, BAR_SH)
    for i, x in enumerate(range(4, 12)):
        colour = SPINES[(i * 4) % len(SPINES)]
        top = (8, 7, 9, 8, 7, 8, 10, 8)[i]
        shade = tuple(max(0, c - 22) for c in colour)
        for y in range(top, 12):
            put(img, x, y, colour if (i % 2 == 0 or y > top) else shade)
        put(img, x, top, tuple(min(255, c + 30) for c in colour))
        if i in (0, 3, 5):
            put(img, x, 10, BRASS)                    # gilt
    hline(img, 3, 12, 12, BRASS_LO)                   # the shelf's edge
    put(img, 3, 12, BRASS)
    return img


def enchanter_top():
    """
    Its lid, round the lectern: the frame round a dark plate; the brass ring the Experience Pipe joins at (Nookworks'
    green in it) at the back, and a strip of lapis set in along the front - no lapis-blue sheet over all of it.
    """
    img = blank()
    plan_cabinet(img)
    rect(img, 10, 2, 12, 4, BRASS)                    # the experience inlet
    put(img, 10, 2, BRASS_HI)
    put(img, 12, 4, BRASS_DK)
    put(img, 11, 3, XP[1])
    rect(img, 4, 12, 11, 13, BRASS_LO)                # the lapis strip, in brass
    hline(img, 5, 10, 12, LAPIS[1])
    hline(img, 5, 10, 13, LAPIS[2])
    put(img, 6, 12, LAPIS[0])
    put(img, 9, 12, LAPIS[0])
    return img


def enchanter_book():
    """
    The book on the Enchanter's lectern: rows 0..5 its open pages from above (8 across) - two leaves either side of the
    gutter, faint lines of writing (two a leaf, on alternate rows, ragged at their ends: lines on touching rows, offset,
    joined into a zigzag that read as a maze), each held a pixel off the gutter (joined to it, the gutter spined them
    into letters - an E, a 己), a violet glint where the light catches a glyph; rows 6..7 the page edges; rows 8..15
    the leather cover (10 across), its gilt corners. Laid out for tools/gen_models.py's book.
    """
    img = blank()
    for y in range(0, 6):
        for x in range(0, 8):
            put(img, x, y, PAGE[0])
        put(img, 3, y, PAGE[1])
        put(img, 4, y, PAGE[2])
    for x0, x1, y in ((0, 1, 1), (0, 0, 3), (6, 7, 1), (6, 6, 3)):
        hline(img, x0, x1, y, INK)                    # lines of writing, a page column clear of the gutter
    put(img, 7, 4, GLINT)                             # a glyph's glint, off the short line's end
    hline(img, 0, 7, 6, PAGE[1])                      # the page edges, layered
    hline(img, 0, 7, 7, PAGE[2])
    rect(img, 0, 8, 9, 15, LEATHER[1])                # the cover
    hline(img, 0, 9, 8, LEATHER[0])
    hline(img, 0, 9, 15, LEATHER[2])
    vline(img, 9, 8, 15, LEATHER[2])
    for x, y in ((0, 9), (9, 9), (0, 14), (9, 14)):
        put(img, x, y, BRASS)                         # its gilt corners
    return img


# ---------------------------------------------------------------- the Enchantment Extractor
# A lower cabinet as the Enchanter's (rows LOW..15), and on its lid a dark steel bed whose brass clamp holds the item
# being worked, facing a small lectern with an open book (the Enchanter's book, smaller: tools/gen_models.py). Its front
# a brass-framed window onto an open book beside a sight strip of the liquid experience it draws out; its sides a
# grinding wheel, as the grindstone its recipe is built round; its lid the experience inlet behind the lectern.
STONE = ((152, 150, 146), (124, 122, 119), (98, 96, 94), (70, 69, 67))
GLYPH = (84, 70, 112)  # faint: cut into dark steel, not painted on


# the book on the Extractor's front, open, lying low in its niche, seen from a little above (x, row, colour): its two
# leaves side by side, the left lit and the right a step in shadow, so the gutter is where they meet (a dark notch there
# read as a tooth's cusps), their edges under them one even line (a row of light and dark pixels read as teeth), the
# leather cover's edge a pixel wider than the pages either side and under them - no clasps (a closed book with brass
# corners read as a treasure chest)
EXTRACTOR_BOOK = ((5, 10, PAGE[0]), (6, 10, PAGE[0]), (7, 10, PAGE[1]), (8, 10, PAGE[1]),
                  (5, 11, PAGE[1]), (6, 11, PAGE[1]), (7, 11, PAGE[2]), (8, 11, PAGE[2]),
                  (4, 11, LEATHER[0]), (9, 11, LEATHER[1]), (4, 12, LEATHER[1]), (5, 12, LEATHER[1]), (6, 12, LEATHER[1]),
                  (7, 12, LEATHER[2]), (8, 12, LEATHER[2]), (9, 12, LEATHER[2]))
# the niche behind it a mid steel, so the pages do not stand out of it as a silhouette (on near-black they read as a
# tooth), and what is drawn out of the book glinting in it on its way to the sight strip
EXTRACTOR_NICHE = DARK_HI
EXTRACTOR_GLINTS = ((9, 9),)


def extractor_front():
    """
    The Extractor's front: a window across the panel, framed in brass as the Enchanter's: in it, at the left, the book
    it works from lying open in its niche (EXTRACTOR_BOOK: six across, so its two leaves are two pixels each), and at the
    right, beyond a brass mullion, a narrow sight strip of the liquid experience it draws out of it, in Nookworks' green,
    a glint of it between the two - book in, experience out. Finished quietly, so no fleck breaks the book's edge. The
    lamp over it.
    """
    img = low_front(LOW)
    window(img, 3, 7, 12, 13)
    rect(img, 4, 8, 9, 12, EXTRACTOR_NICHE)           # the niche
    for x, y, c in EXTRACTOR_BOOK:
        put(img, x, y, c)
    for x, y in EXTRACTOR_GLINTS:                     # what it draws out, on its way to the strip
        put(img, x, y, XP[0])
    vline(img, 10, 8, 12, BRASS_LO)                   # the mullion
    put(img, 11, 8, GLASS)                            # the sight strip: glass over the experience
    put(img, 11, 9, GLASS_DK)
    for y, c in ((10, XP[0]), (11, XP[1]), (12, XP[2])):
        put(img, 11, y, c)                            # its surface lit, deeper down
    return img


def extractor_side():
    """
    Its side: a grinding wheel set into the panel - a disc of stone, round (an eight-pixel circle, its foot dipping
    into its trough), its rim a pixel wide a step darker than its face all the way round and darker still at its lower
    right, its face lit at its upper left about the brass hub - in a dark recess. (Shaded in diagonal bands it read as a
    faceted rock; with its rim lit as brightly as its face at the upper left, the wheel had no edge there and read as a
    lumpy grey stone.)
    """
    img = blank()
    low_cabinet(img)
    rect(img, 3, 6, 12, 13, DARK_DK)                  # the recess
    hline(img, 3, 12, 6, BAR_SH)
    cx, cy = 7.5, 9.5
    for y in range(6, 14):
        for x in range(3, 13):
            d = math.hypot(x - cx, y - cy)
            if d > 4.1:
                continue
            lean = (x - cx) + (y - cy)
            if d > 3.0:                               # its rim, darker than the face even where the light falls
                c = STONE[2] if lean <= 2 else STONE[3]
            else:                                     # its face, lit at its upper left
                c = STONE[0] if lean < -1 else STONE[1] if lean <= 1 else STONE[2]
            put(img, x, y, c)
    rect(img, 7, 9, 8, 10, BRASS)                     # the hub
    put(img, 7, 9, BRASS_HI)
    put(img, 8, 10, BRASS_DK)
    hline(img, 3, 12, 13, BRASS_LO)                   # the trough's edge under it
    put(img, 3, 13, BRASS)
    return img


def extractor_back():
    """Its back: a plain panel, louvres for the wheel's motor off to its left - no wheel (the side's beside it, two grey
    discs either side of the corner post, read as a pair of eyes from a back corner)."""
    img = blank()
    low_cabinet(img)
    louvres(img, 3, 7, (7, 9, 11))
    return img


def extractor_top():
    """Its lid: the frame round a dark plate; the brass ring the Experience Pipe joins at, behind the lectern, inside the
    frame's rim."""
    img = blank()
    plan_cabinet(img)
    rect(img, 11, 2, 13, 4, BRASS)
    put(img, 11, 2, BRASS_HI)
    put(img, 13, 4, BRASS_DK)
    put(img, 12, 3, XP[1])
    return img


def extractor_parts():
    """
    The parts on its lid, laid out for tools/gen_models.py's enchantment_extractor, each at a pixel a texel, as the
    rest of the machine:
    - the bed's face (columns 0..6, rows 0..9): dark steel, its edge lit at the back and shaded at the front, a ring of
      faint violet glyphs cut in its middle where the item lies; its ends' edges (columns 0..6, row 10) and its sides'
      (columns 6..15, row 13: on row 10 the sides' last texels were the book's pages, cream on the dark bed);
    - a jaw of the clamp (columns 8..15): drawn steel, its top lit (row 0), its outer face (rows 1..2), its foot in
      shadow (row 3); brass only on the face that grips the item (rows 4..5), so the empty clamp reads as a vise, not two
      gold ingots on the bed;
    - the small book on its lectern: its cover's face (columns 12..15, rows 6..12), leather lit at its upper left, its
      corners gilt; its pages from above (columns 8..10, rows 6..11), two leaves either side of the gutter (rows 8..9) with
      lines of writing and a glyph's glint; their edges (columns 0..5, rows 13..14) and the cover's (row 15);
    - the clamp's iron screw (columns 0..1, row 12) and its pale steel handle (columns 3..6, row 12).
    (The Enchanter's book drawn at its own size here was twice as fine as everything round it.)
    """
    img = blank()
    rect(img, 0, 0, 6, 9, DARK)
    hline(img, 0, 6, 0, DARK_HI)
    vline(img, 0, 0, 9, DARK_HI)
    hline(img, 0, 6, 9, DARK_DK)
    vline(img, 6, 1, 9, DARK_LO)
    for x, y in ((3, 2), (5, 4), (4, 7), (1, 6), (2, 3)):
        put(img, x, y, GLYPH)                         # the glyph ring
    put(img, 3, 4, DARK_LO)
    put(img, 3, 5, DARK_LO)
    hline(img, 0, 6, 10, DARK_HI)                     # its edges: its ends, seven across
    hline(img, 6, 15, 13, DARK_HI)                    # and its sides, ten (on cols 0..9 they ran into the pages)
    for y, c in enumerate(DRAWN_STEEL):
        hline(img, 8, 15, y, c)                       # a jaw's steel
    put(img, 11, 1, STUD_HI)                          # a bolt in its face
    hline(img, 8, 15, 4, BRASS_HI)                    # and its brass grip
    hline(img, 8, 15, 5, BRASS_LO)
    rect(img, 12, 6, 15, 12, LEATHER[1])              # the book's cover
    hline(img, 12, 15, 6, LEATHER[0])
    vline(img, 12, 6, 12, LEATHER[0])
    hline(img, 13, 15, 12, LEATHER[2])
    vline(img, 15, 7, 12, LEATHER[2])
    for x, y in ((12, 7), (15, 7), (12, 11), (15, 11)):
        put(img, x, y, BRASS)                         # its gilt corners
    rect(img, 8, 6, 10, 11, PAGE[0])                  # its pages: a leaf, the gutter, a leaf
    hline(img, 8, 10, 8, PAGE[1])
    hline(img, 8, 10, 9, PAGE[2])
    put(img, 9, 7, INK)                               # lines of writing
    put(img, 8, 10, INK)
    put(img, 10, 11, GLINT)                           # a glyph's glint
    hline(img, 0, 5, 13, PAGE[1])                     # the pages' edges, layered
    hline(img, 0, 5, 14, PAGE[2])
    hline(img, 0, 7, 15, LEATHER[2])                  # the cover's edge
    put(img, 0, 12, IRON[0])                          # the screw
    put(img, 1, 12, IRON[1])
    hline(img, 3, 6, 12, PALE)                        # the handle
    put(img, 3, 12, PALE_HI)
    return img


# ---------------------------------------------------------------- the Wire Drawer
# A lower cabinet (eleven pixels high, its elevations' rows 5..15: WIRE_DRAWER_LOW) as Nookworks' Crusher and the
# add-on's sifter stand, and on its lid what draws the wire: two capstans - drums the wire is wound on and hauled by -
# behind a low guard of steel bars under a brass rail, and before them at the front the die block, its diamond die in a
# brass ring. The capstans, the die block and the guard have their own textures (tools/gen_models.py's wire_drawer lays
# them out); the cabinet's elevations show its gearbox: on the front a window onto the take-up spool of drawn wire and
# the lamp, on the sides louvres and the sight glass of its drawing soap.
WIRE_DRAWER_LOW = 5
# the steel of the die block, the guard and the capstans' flanges, a step paler than the cabinet's panel, so they stand
# off it
DRAWN_STEEL = ((118, 123, 132), (88, 92, 100), (64, 67, 74), (44, 46, 52))
# the far wall of the die block's bore: the brass ring's own shadow, a step under BRASS_DK, so the bore reads as a
# slot going into the brass, not a pupil
DIE_BORE_WALL = (40, 30, 18)
# the drawing soap in its sight glass: amber, as a lubricant is
SOAP = ((232, 196, 112), (196, 150, 64), (140, 100, 40))
# what is wound on the capstans, by WireDrawerBlock.Wound: copper wire, iron wire (Nookworks' pale steel), or bare
# polished steel
WOUND = {"copper": (COPPER_HI, COPPER, COPPER_LO, COPPER_DK), "iron": (PALE_HI, PALE, PALE_LO, PALE_DK),
         "bare": ((150, 156, 166), (112, 117, 126), (84, 88, 96), (58, 61, 68))}
# the capstans' frames while they turn: the step where the wire climbs to its next turn goes a pixel round the drum a
# frame, round its six-pixel face twice in the twelve; a mark on the head flange's rim goes once round in them, so the
# capstans are seen to turn from above too (the most common view of a lid)
CAPSTAN_FRAMES = 12
CAPSTAN_FACE = 6
# the mark's places on the head flange's rim (the capstan texture's top, columns 6..11), one a frame, round the way the
# wire climbs round the drum's sides (anticlockwise seen from above, as its side faces' texture runs)
CAPSTAN_MARKS = ((6, 1), (6, 2), (6, 4), (7, 5), (8, 5), (10, 5), (11, 4), (11, 3), (11, 1), (10, 0), (9, 0), (7, 0))


def drawer_front():
    """
    The Wire Drawer's front: open across the panel under a brass top rail, onto the take-up spool its wire is coiled on,
    lying on its axis - its flanges at either end in pale steel, a row taller than the copper turns between them (each
    turn's crest one unbroken light line, lit at the drum's crown, the groove beside it one unbroken dark line,
    darkest at its foot, so the turns read as upright wire wound on a lit drum); the strand from the die on the lid
    coming in through the rail, down onto the turns. The lamp over it. (Dark flanges were lost on the dark of the
    opening; the copper read as a loaf with a lone pixel of strand on it for a stem, and three rows shaded round with
    every other column darker as a grid of bricks; crests and grooves both darkening a step a row, the groove a step
    under the crest, put the same tone on every diagonal and read as a copper checker.)
    """
    img = low_front(WIRE_DRAWER_LOW)
    recess(img, 3, 8, 12, 13)
    hline(img, 3, 12, 8, BRASS_HI)                    # the rail
    crest = (COPPER_HI, COPPER, COPPER)               # its turns of wire, the crest of each (lit at the crown)
    groove = (COPPER_LO, COPPER_LO, COPPER_DK)        # and the groove beside it - no tone shared along a diagonal
    for x in range(5, 11):
        for y in range(10, 13):
            put(img, x, y, (groove if x % 2 == 0 else crest)[y - 10])
    for x in (4, 11):                                 # its flanges, edge on, lit along their tops, dark at their feet
        vline(img, x, 9, 12, PALE_DK)
        put(img, x, 9, PALE)
        put(img, x, 12, STUD_DK)
    put(img, 9, 9, COPPER)                            # the strand from the die, in through the rail
    put(img, 10, 8, COPPER_LO)
    return img


def drawer_side():
    """Its sides: louvres for the gearbox under the capstans, and the round sight glass of its drawing soap, amber, in a
    brass ring."""
    img = blank()
    low_cabinet(img, WIRE_DRAWER_LOW)
    louvres(img, 3, 7, (8, 10, 12))
    for x, y in ((10, 8), (11, 8), (12, 8), (9, 9), (13, 9), (9, 10), (13, 10), (9, 11), (13, 11), (10, 12), (11, 12), (12, 12)):
        put(img, x, y, BRASS if x + y < 21 else BRASS_DK)
    rect(img, 10, 9, 12, 11, GLASS_DK)                # the glass, the soap in its lower part
    hline(img, 10, 12, 10, SOAP[1])
    hline(img, 10, 12, 11, SOAP[2])
    put(img, 10, 10, SOAP[0])
    put(img, 10, 9, GLASS)
    return img


def drawer_top():
    """Its lid: the frame round a dark plate; a drip channel across it before the die block, the soap that runs off the
    die caught in it."""
    img = blank()
    plan_cabinet(img)
    hline(img, 2, 13, 11, BAR_SH)
    hline(img, 2, 13, 12, DARK_HI)
    put(img, 6, 11, SOAP[2])
    return img


def drawer_die():
    """
    The die block and the guard, laid out for tools/gen_models.py. The die block, six across, four deep, three high:
    its front (columns 0..5, rows 0..2) - the diamond die's bore in a brass ring, a slot two across: black where it goes
    in, its far wall in the brass's shadow, no light in it (a pale glint beside a black pixel in a round brass ring read
    as a cartoon eye at eye level on the lid); its back (rows 4..6) - the wire coming out of its bore; its top (columns 6..11, rows 0..3) - the lid of the soap box the wire runs
    through, a brass filler cap on it; its sides (columns 12..15, rows 0..2). Steel a step paler than the cabinet, its
    edges lit from the upper left. The guard: a bar's side (columns 0..1, rows 8..10), lit down its left; its rail of
    brass (rows 12..13), lit along its top.
    """
    img = blank()
    hi, mid, lo, dk = DRAWN_STEEL
    # the front: steel, the brass ring round the bore
    rect(img, 0, 0, 5, 2, mid)
    hline(img, 0, 5, 0, hi)
    vline(img, 0, 0, 2, hi)
    hline(img, 1, 5, 2, dk)
    vline(img, 5, 1, 2, lo)
    for x, y, c in ((1, 0, BRASS_HI), (2, 0, BRASS_HI), (3, 0, BRASS), (4, 0, BRASS), (1, 1, BRASS), (4, 1, BRASS_LO),
                    (1, 2, BRASS_LO), (2, 2, BRASS_DK), (3, 2, BRASS_DK), (4, 2, BRASS_DK)):
        put(img, x, y, c)
    put(img, 2, 1, BAR_SH)                            # the bore: black where it goes in, its far wall in brass shadow
    put(img, 3, 1, DIE_BORE_WALL)
    # the back: steel, the wire out of its bore
    rect(img, 0, 4, 5, 6, mid)
    hline(img, 0, 5, 4, hi)
    hline(img, 0, 5, 6, dk)
    rect(img, 2, 5, 3, 5, BAR_SH)
    # the top: the soap box's lid, a raised rim, its filler cap
    rect(img, 6, 0, 11, 3, lo)
    hline(img, 6, 11, 0, hi)
    vline(img, 6, 0, 3, hi)
    hline(img, 7, 11, 3, dk)
    vline(img, 11, 1, 3, dk)
    rect(img, 9, 1, 10, 2, BRASS)                     # the filler cap
    put(img, 9, 1, BRASS_HI)
    put(img, 10, 2, BRASS_DK)
    # the sides: steel, lit along the top, a stud where the block is bolted down
    rect(img, 12, 0, 15, 2, lo)
    hline(img, 12, 15, 0, mid)
    hline(img, 12, 15, 2, dk)
    put(img, 13, 1, STUD_LO)
    # the guard's bars and its brass rail
    for y in range(8, 11):
        put(img, 0, y, hi if y == 8 else mid)
        put(img, 1, y, lo if y < 10 else dk)
    hline(img, 0, 15, 12, BRASS_HI)
    hline(img, 0, 15, 13, BRASS_LO)
    return img


def drawer_capstan(wound, frame=0):
    """
    A capstan's faces, by what is wound on it ({@code wound}, a key of WOUND), laid out for tools/gen_models.py. Its
    drum's side (columns 0..5, rows 0..4): a steel flange at its head and one at its foot, and between them turns of
    wire, each lit along its crest with a groove under it, shaded round the drum (lit a third of the way in, dark at its
    edges, as Nookworks' round parts are); where the wire climbs to its next turn, a darker pixel - going round the drum
    a pixel a frame while it turns. Bare, the drum is polished steel, grooved. Its top (columns 6..11, rows 0..5): the
    head flange, its rim lit from the upper left, round the hub and the nut in its middle. (With the wire wound up to
    the top and over it, the drums read as two blocks of copper, not drums the wire is wound on.) The wire's own colour
    (columns 0..1, rows 6..7), for the strand from the die.
    """
    img = blank()
    ramp = WOUND[wound]
    hi, mid, lo, dk = ramp
    steel = DRAWN_STEEL
    for x in range(6):
        put(img, x, 0, cylinder_shade(x, 0, 5, steel[0], steel[1], steel[2], steel[3]))   # the head flange, catching the light
        put(img, x, 4, cylinder_shade(x, 0, 5, steel[1], steel[2], steel[3], steel[3]))   # the foot flange
        shade = cylinder_shade(x, 0, 5, hi, mid, lo, dk)
        for row in (1, 2, 3):
            c = shade
            if wound == "bare":
                c = darker(ramp, shade) if row == 2 else shade
            elif row == 2:
                c = darker(ramp, c)                   # the groove between two turns
            elif (x - row - frame) % CAPSTAN_FACE == 0:
                c = darker(ramp, darker(ramp, c))     # the climb to the next turn
            put(img, x, row, c)
    # the top: the head flange, its rim lit from the upper left, a step down to its face; the hub, a nut in its middle
    for y in range(6):
        for x in range(6):
            d = (x - 2.5) + (y - 2.5)
            if x in (0, 5) or y in (0, 5):
                c = steel[0] if d < -1.5 else steel[1] if d < 1.5 else steel[2]
            else:
                c = steel[1] if d < -0.5 else steel[2] if d < 1.5 else steel[3]
            put(img, 6 + x, y, c)
    put(img, 8, 2, STUD_HI)
    put(img, 9, 3, STUD_DK)
    put(img, 8, 3, STUD_LO)
    put(img, 9, 2, STUD)
    put(img, *CAPSTAN_MARKS[frame % len(CAPSTAN_MARKS)], STUD_HI)   # a bolt on its rim, going round as it turns
    rect(img, 0, 6, 1, 7, mid)                        # the strand
    put(img, 0, 6, hi)
    return img


def darker(ramp, colour):
    """The next shade of {@code ramp} under {@code colour} (its darkest stays)."""
    i = ramp.index(colour) if colour in ramp else len(ramp) - 2
    return ramp[min(len(ramp) - 1, i + 1)]


def drawer_capstan_turning(wound):
    """The capstan while it draws: its frames one under another, the climb of its wire going round the drum."""
    frames = Image.new("RGBA", (16, 16 * CAPSTAN_FRAMES), (0, 0, 0, 0))
    for f in range(CAPSTAN_FRAMES):
        frames.paste(drawer_capstan(wound, f), (0, 16 * f))
    return frames


# The wires: a reel of bare wire as it comes off the Wire Drawer - a bobbin lying at a tilt, seen from the side, its axis
# running at 45 degrees from the lower left up to the upper right, its upper-right end tilted toward the eye. The winding
# is a lit cylinder across that axis (its upper-left side in the light, its lower-right in shade), its turns of wire
# diagonal crests and grooves square to the axis that notch its shaded edge, one crest catching a gleam - the wire, not
# the spool, the brightest thing on it; its flanges thin ellipses of Nookworks' brass: the near one's face round its dark
# bore with one glint on its rim, the far one's inner face beside the winding and its rim at the lower left. The wire's
# cut end stands off the shaded side near the near flange, short, straight and stiff as drawn wire is, its tip in the
# light. Copper's turns, iron's and steel's on the one reel, so they read as one thing in three metals - and none as the
# Power Wire's wooden drum or the Wire Rope's steel reel, each big, square to the slot and stood on its flanges.
# Laid out on the 45-degree lattice: S = x - y along the axis (up and right), T = x + y across it (down and right); a
# cell is a pixel where S and T have the same parity, so each flange and the turns run as clean diagonals.
# It was a dark steel spool standing upright, and then the heaviest thing among the parts (the user, 2026-11-04:
# 「鋼線のアイコンがゴツイ」): a black top hat or dumbbell with a little wire in its waist; slimming its flanges kept it a
# heavy dark bobbin. Black flanges were the weight, so they are brass, and the reel lies along the slot's diagonal as
# vanilla's long items do. Its far rim and the near flange's outer edge are a row shorter than their faces, so the
# ellipses round off and the sprite keeps a pixel's margin; the brass stays a step under its light but for one glint (on
# the brass's full light the flanges outshone the steel winding). Each turn's groove is a step darker across the lit half
# and the shaded alike, no deeper (two steps on the shaded half shimmered at 1x); the wire's end left the winding at its
# middle and read as a mallet's handle, and hooked under the reel it read as a crank. The ring reaches one pixel, so the
# pale iron is ringed in its own grey and not in the brass's brown.
SPOOL_BRASS = (BRASS_HI, BRASS, BRASS_LO, BRASS_DK)
SPOOL_WINDING = range(-6, 6)                          # S: the winding, between the far flange (-7) and the near (6)
SPOOL_ACROSS = {12: 1, 13: 0, 14: 0, 15: 1, 16: 2, 17: 2, 18: 3}   # T -> the wire's ramp index, its lit edge to its shade
# the flanges, row by row along the axis: (S, first T, brass shades by cell, a = light .. d = dark, '#' the bore)
SPOOL_BEHIND = ((-8, 12, "cccd"),                    # the far flange's rim, at the lower left
                (-7, 11, "bbbcc"))                   # its inner face, beside the winding
SPOOL_FRONT = ((6, 10, "bcccdd"),                    # the near flange's rim, against the winding's end
               (7, 11, "bb#bc"),                     # its face, round the bore
               (8, 12, "abbc"))                      # its outer edge, the glint at its upper left
SPOOL_GLEAM = (-1, 13)                               # the crest that catches the light
SPOOL_END = ((11, 9, 2), (12, 10, 1), (13, 11, None))   # the wire's cut end: (x, y, ramp index; None the gleam)


def wire_spool(ramp):
    """A reel of drawn wire in {@code ramp} (light, mid, shade, dark) on brass flanges, ringed as vanilla rings its items."""
    img = blank()
    gleam = tuple(round(c + (255 - c) * 0.45) for c in ramp[0])
    bore = []

    def cell(s, t):
        return (s + t) // 2, (t - s) // 2

    def flanges(rows):
        for s, t0, shades in rows:
            for k, ch in enumerate(shades):
                xy = cell(s, t0 + 2 * k)
                if ch == "#":                         # the ring is worked out from the brass under it, never black
                    bore.append(xy)
                    ch = "b"
                put(img, *xy, SPOOL_BRASS["abcd".index(ch)])

    flanges(SPOOL_BEHIND)
    for s in SPOOL_WINDING:
        turn = (s - SPOOL_WINDING[0]) % 3            # a turn every three cells: its crest, its groove, between
        for t, i in SPOOL_ACROSS.items():
            if (s + t) % 2:
                continue
            lit = t < 15
            if turn == 0 and lit:
                i -= 1                                # the crest, a step lighter in the light
            elif turn == 1:
                if t == 18:
                    continue                          # the groove notches the shaded edge
                i += 1
            put(img, *cell(s, t), ramp[max(0, min(3, i))])
    put(img, *cell(*SPOOL_GLEAM), gleam)
    flanges(SPOOL_FRONT)
    for x, y, i in SPOOL_END:
        put(img, x, y, gleam if i is None else ramp[i])
    img = texkit.outline(img, reach=1)
    for xy in bore:
        put(img, *xy, BAR_SH)
    return img


# ---------------------------------------------------------------- the Auto Crafter
# A lower cabinet (ten pixels high, its elevations' rows 6..15: CRAFTER_LOW) as Nookworks' Crusher and the add-on's
# sifter stand, and on its lid what crafts: a fixture plate of nine pockets, 3x3 as a crafting grid is, and over it, on a
# column at the back, an arm whose ram comes down on the plate for each thing made (the ram drawn moving by the client:
# AutoCrafterRenderer). Its working parts are Nookworks' pale steel with brass at the joints, as its Printing Press's
# rollers and Compressor's platen stand on their black cabinets; the ram's head is brass. On the cabinet's front a
# brass plate of nine pockets, 3x3 as its grid, and the lamp; on its sides the magazine its made parts stack in, behind a
# sight glass, and louvres for the arm's motor. The plate, the arm and the ram have textures of their own, laid out for
# tools/gen_models.py's auto_crafter.
CRAFTER_LOW = 6


def crafter_front():
    """
    The Auto Crafter's front: a brass plate with nine pockets sunk in it, 3x3 as a crafting grid (and as the fixture
    plate on its lid), set in a bezel lit at its top and left, in shadow at its foot and right - at the left of the panel
    as Nookworks' Compressor's press bay is, from the lamp's row down, standing on the frame's foot rail (a whole grid
    with its bezel is seven rows: on the frame's inner rail at the top it butted into the lid's seam; with its foot
    bezel left off, its last pockets notched the rail). Its foot bezel, on the rail the cabinet's foot rim stands proud
    with, is in shadow its whole width - the rim's ledge and face show it as one even dark-brass sill under the plate
    (its lit left edge run down onto it stood out on the rim's top as a bright nub). The lamp over the panel's right,
    the panel round it plain, finished with no specks (they read as dirt). (Its window onto three stock bins read as
    the other fronts' windows with another picture.)
    """
    img = low_front(CRAFTER_LOW)
    x0, x1, y0, y1 = 3, 9, 8, 14
    rect(img, x0, y0, x1, y1, BRASS_LO)               # the plate in its bezel
    hline(img, x0, x1, y0, BRASS_HI)
    vline(img, x0, y0, y1 - 1, BRASS)
    hline(img, x0, x1, y1, BRASS_DK)
    vline(img, x1, y0 + 1, y1, BRASS_DK)
    for y in (9, 11, 13):                             # its pockets
        for x in (4, 6, 8):
            put(img, x, y, BAR_SH)
    return img


def crafter_side():
    """
    Its sides: louvres for the arm's motor, and a sight glass framed in brass onto the magazine its made parts stack in -
    two plates of steel one over another behind the dark glass, each lit at its left end, the glass's dark between them
    and over the top one, catching the light at its upper left. (Each plate's lit top edge run down the glass's left
    column made it pale on all four rows, and the glass read as a printed letter E.)
    """
    img = blank()
    low_cabinet(img, CRAFTER_LOW)
    louvres(img, 3, 6, (8, 10, 12))
    rect(img, 9, 8, 12, 13, BRASS_LO)                 # the glass's frame
    hline(img, 9, 12, 8, BRASS_HI)
    vline(img, 9, 8, 13, BRASS)
    hline(img, 10, 12, 13, BRASS_DK)
    vline(img, 12, 9, 13, BRASS_DK)
    rect(img, 10, 9, 11, 12, GLASS_DK)
    put(img, 10, 9, GLASS)                            # the glass catching the light over the top plate
    for y in (10, 12):                                # the stacked plates, the glass's dark between them
        put(img, 10, y, PALE)
        put(img, 11, y, PALE_LO)
    return img


def crafter_top():
    """Its lid: the frame round a dark plate, under the fixture plate and the column."""
    img = blank()
    plan_cabinet(img)
    return img


def crafter_plate():
    """
    The fixture plate, laid out for tools/gen_models.py: its top (columns 0..9, rows 0..9) - Nookworks' pale steel, its
    edge lit along the top and left and shaded along the bottom and right, nine pockets 3x3 sunk in it (their upper and
    left walls in shadow, their floors catching the light at the lower right), a brass bolt at each corner; its edge
    (columns 0..9, row 11) - steel, lit as it faces.
    """
    img = blank()
    hi, mid, lo, dk = PALE_HI, PALE, PALE_LO, PALE_DK
    rect(img, 0, 0, 9, 9, mid)
    hline(img, 0, 9, 0, hi)
    vline(img, 0, 0, 9, hi)
    hline(img, 1, 9, 9, dk)
    vline(img, 9, 1, 9, dk)
    for px in (1, 4, 7):
        for py in (1, 4, 7):
            put(img, px, py, DARK_DK)                 # a shallow pocket, not a hole: its floor dark steel
            put(img, px + 1, py, DARK_LO)
            put(img, px, py + 1, DARK_LO)
            put(img, px + 1, py + 1, DARK)
            put(img, px + 2, py + 2, lo)              # the web's shadow past the pocket
    for x, y in ((0, 0), (9, 0), (0, 9), (9, 9)):
        put(img, x, y, BRASS if x + y < 9 else BRASS_LO)
    hline(img, 0, 9, 11, lo)
    put(img, 0, 11, mid)
    return img


def crafter_arm():
    """
    The column and the arm, laid out for tools/gen_models.py, in Nookworks' pale steel: lit down the left, in shadow down
    the right, as its rollers are. The column's front and back (columns 0..3, rows 0..5) and its sides (columns 4..6,
    rows 0..5), a brass band round it under the arm and its foot dark where it stands in the lid; its top (columns 8..11,
    rows 0..2), a bolt in its middle. The arm's sides (columns 0..6, rows 7..8), two bolts along them; its top and
    underside (columns 8..11, rows 4..10); its end over the ram (columns 12..15, rows 0..1), a brass plate shaded round
    along its top row and a step down under it, so with the ram's head under it (crafter_ram) it reads as one brass
    head darkening downward (a dark row between two lit ones striped it as a crate).
    """
    img = blank()
    for x0, x1 in ((0, 3), (4, 6)):                   # the column, front and side
        for x in range(x0, x1 + 1):
            vline(img, x, 0, 5, cylinder_shade(x, x0, x1, PALE_HI, PALE, PALE_LO, PALE_DK))
            put(img, x, 2, cylinder_shade(x, x0, x1, BRASS_HI, BRASS, BRASS_LO, BRASS_DK))  # the band under the arm
            put(img, x, 5, DARK_LO if x < x1 else DARK_DK)                                # its foot, dark at the lid
    rect(img, 8, 0, 11, 2, PALE)                      # the column's top
    hline(img, 8, 11, 0, PALE_HI)
    hline(img, 9, 11, 2, PALE_DK)
    put(img, 9, 1, BOLT)
    put(img, 10, 1, PALE_DK)
    hline(img, 0, 6, 7, PALE_HI)                      # the arm's sides
    hline(img, 0, 6, 8, PALE_LO)
    put(img, 1, 7, BOLT)
    put(img, 5, 7, BOLT)
    for y in range(4, 11):                            # its top and underside
        put(img, 8, y, PALE_HI)
        put(img, 9, y, PALE)
        put(img, 10, y, PALE)
        put(img, 11, y, PALE_LO)
    put(img, 9, 9, BOLT)                              # a bolt over the ram's guide
    put(img, 10, 9, PALE_DK)
    for x in range(12, 16):                           # its end: a brass plate over the ram
        put(img, x, 0, cylinder_shade(x, 12, 15, BRASS_HI, BRASS, BRASS_LO, BRASS_DK))
        put(img, x, 1, (BRASS_LO, BRASS, BRASS, BRASS_DK)[x - 12])
    return img


def crafter_ram():
    """
    The ram, laid out for tools/gen_models.py: its head a brass block - the sides (columns 0..3, row 0) a step under
    the arm's end over it, dark at their right edge, so the arm's end and the head read as one brass block darkening
    downward (shaded round as the arm's end, they made a light band under its dark one); its top (columns 0..3, rows 2..5) round the rod's foot; its face (columns 4..7, rows 2..5), steel, worn bright
    where it strikes. Its rod polished steel (columns 8..9, rows 0..1 its sides, rows 2..3 its ends).
    """
    img = blank()
    hline(img, 0, 2, 0, BRASS_LO)
    put(img, 3, 0, BRASS_DK)
    rect(img, 0, 2, 3, 5, BRASS)
    hline(img, 0, 3, 2, BRASS_HI)
    vline(img, 0, 2, 5, BRASS_HI)
    hline(img, 1, 3, 5, BRASS_DK)
    vline(img, 3, 3, 5, BRASS_LO)
    rect(img, 1, 3, 2, 4, BRASS_LO)                   # where the rod goes in
    hi, mid, lo, dk = DRAWN_STEEL
    rect(img, 4, 2, 7, 5, lo)
    rect(img, 5, 3, 6, 4, mid)
    put(img, 5, 3, hi)
    for y in (0, 1):
        put(img, 8, y, PALE_HI)
        put(img, 9, y, PALE_LO)
    rect(img, 8, 2, 9, 3, PALE)
    put(img, 9, 3, PALE_DK)
    return img


# the Animal Feeder's: its feed - grain kernels (lit, their sunny side, their shadow) on dark chaff, a few green-grey
# seeds and pale flecks of husk - and its hopper's dark steel
FEED = ((222, 192, 118), (196, 164, 90), (160, 128, 64))
FEED_CHAFF = (118, 92, 46)
FEED_HUSK = (232, 214, 160)
FEED_SEED = ((124, 140, 70), (92, 104, 52))


def feeder_feed():
    """
    The feed in the trough, from above: kernels of grain on the dark of the chaff between them - most two by two, lit
    at the upper left with their shadow along their foot, some lying two by one or standing one by two - set on a
    three-pixel grid shifted a pixel here and there and every other row, a green-grey seed in some places, pale flecks
    of husk in the gaps. It tiles, as a trough of it is long. The gap between a kernel's light and the chaff is what
    reads as grain (four close beiges read as sand).
    """
    rng = random.Random(3)
    img = blank()
    rect(img, 0, 0, 15, 15, FEED_CHAFF)
    for gy in range(0, 15, 3):
        for gx in range(0, 15, 3):
            x = (gx + rng.randint(0, 1) + (1 if (gy // 3) % 2 else 0)) % 16
            y = (gy + rng.randint(0, 1)) % 16
            roll = rng.random()
            if roll < 0.12:                           # a seed instead
                put(img, x, y, FEED_SEED[0])
                put(img, (x + 1) % 16, y, FEED_SEED[1])
            elif roll < 0.3:                          # a kernel lying
                put(img, x, y, FEED[0])
                put(img, (x + 1) % 16, y, FEED[2])
            elif roll < 0.45:                         # a kernel standing
                put(img, x, y, FEED[0])
                put(img, x, (y + 1) % 16, FEED[2])
            else:
                put(img, x, y, FEED[0])
                put(img, (x + 1) % 16, y, FEED[1])
                put(img, x, (y + 1) % 16, FEED[2])
                put(img, (x + 1) % 16, (y + 1) % 16, FEED[2])
    husk = [(x, y) for y in range(16) for x in range(16) if img.getpixel((x, y))[:3] == FEED_CHAFF]
    for x, y in rng.sample(husk, 7):
        put(img, x, y, FEED_HUSK)
    return img


def feeder_trough_floor():
    """
    The trough's floor under the feed, laid out for tools/gen_models.py's feeder (its top, 14 by 10, from columns 1..14,
    rows 0..9): dark steel, the walls' shadow along its back and its ends, worn a shade lighter in four places where
    muzzles reach.
    """
    img = blank()
    rect(img, 0, 0, 15, 15, DARK_LO)
    hline(img, 1, 14, 0, DARK_DK)
    vline(img, 1, 0, 9, DARK_DK)
    vline(img, 14, 0, 9, DARK_DK)
    for x, y in ((5, 5), (6, 6), (10, 5), (9, 7)):
        put(img, x, y, DARK)
    return img


def feeder_hopper_side():
    """
    The feed hopper, laid out for tools/gen_models.py's feeder: its sides (6 by 8, columns 0..5, rows 0..7) a box in
    Nookworks' frame - near-black edges, pale studs at the top corners - round a dark steel panel, a brass band across
    it (a sight slot in it read as an eye: none); its taper (columns 6..11, rows 8..9) and spout (columns 6..7, rows 10..12).
    """
    img = blank()
    rect(img, 0, 0, 5, 7, DARK)
    hline(img, 0, 5, 0, BAR)
    hline(img, 0, 5, 7, BAR_SH)
    vline(img, 0, 0, 7, BAR)
    vline(img, 5, 0, 7, BAR_IN)
    hline(img, 1, 4, 1, DARK_HI)
    for x, y, c in ((0, 0, STUD_HI), (5, 0, STUD_LO), (0, 7, STUD_DK), (5, 7, STUD_SH)):
        put(img, x, y, c)
    hline(img, 0, 5, 4, BRASS)                        # the brass band, lit along its top
    hline(img, 0, 5, 5, BRASS_LO)
    put(img, 0, 4, BRASS_HI)
    rect(img, 6, 8, 11, 9, DARK_LO)                   # the taper
    hline(img, 6, 11, 8, DARK)
    rect(img, 6, 10, 7, 12, IRON[1])                  # the spout
    vline(img, 6, 10, 12, IRON[0])
    hline(img, 6, 7, 12, IRON[2])
    return img


def feeder_hopper_top():
    """The hopper's lid from above (6 by 6, columns 0..5): the frame round a brass lid, a pale handle across it."""
    img = blank()
    rect(img, 0, 0, 5, 5, BAR)
    rect(img, 1, 1, 4, 4, BRASS)
    hline(img, 1, 4, 1, BRASS_HI)
    hline(img, 1, 4, 4, BRASS_DK)
    for x, y, c in ((0, 0, STUD_HI), (5, 0, STUD_LO), (0, 5, STUD_DK), (5, 5, STUD_SH)):
        put(img, x, y, c)
    hline(img, 2, 3, 2, PALE)                         # the handle
    hline(img, 2, 3, 3, PALE_DK)
    return img


# the bolts along the trough's walls (their heads' left columns): three a wall, between its corner posts
FEEDER_BOLTS = (2, 7, 12)


def feeder_trough():
    """
    The trough's dark steel, laid out for tools/gen_models.py's feeder: its walls' sides as an elevation (y 0..7, rows
    9..15) - lit along the top under the brass rim, a bolt head every five pixels (two across, domed: lit at its upper
    left in the studs' darkest tones, its lower right in the wall's own shadow, so it stands only a little off the wall
    and the corner studs stay the brightest points as on every cabinet: pale slots a pixel wide and two high read as
    little windows, heads in the studs' full ramp, the brightest marks on the block, as a row of lit portholes, and
    heads in their lower half still as four-pane windows), a near-black frame band at the foot; its floor and inside dark (rows 0..8); a
    corner post's side (columns 14..15) and its pale stud (columns 12..13, rows 0..1).
    """
    img = blank()
    rect(img, 0, 0, 15, 15, DARK_LO)
    hline(img, 0, 15, 9, DARK_HI)
    rect(img, 0, 10, 15, 13, DARK)
    for x in FEEDER_BOLTS:                            # its bolt heads, domed, lit at their upper left, quiet on the wall
        for dx, dy, c in ((0, 0, STUD_DK), (1, 0, STUD_SH), (0, 1, STUD_SH), (1, 1, DARK_LO)):
            put(img, x + dx, 11 + dy, c)
    hline(img, 0, 15, 14, BAR)
    hline(img, 0, 15, 15, BAR_SH)
    rect(img, 14, 0, 15, 15, BAR)
    vline(img, 14, 0, 15, BAR_IN)
    put(img, 12, 0, STUD_HI)
    put(img, 13, 0, STUD_LO)
    put(img, 12, 1, STUD_LO)
    put(img, 13, 1, STUD_DK)
    return img


# ---------------------------------------------------------------- the Conveyor Belt
# Its rubber: a mid charcoal (the near-black of before read as a hole in the floor), worn a shade paler down the middle
# where things ride, darker at its edges - a flat belt, the same whichever way it runs: chevrons cleated on it pointed
# the way it was laid, and run backward read wrong, turned over to point the way it went they were a belt no one makes
# (the user, 2026-10-31: 「コンベアって逆向きに回したら模様も逆になるの？」; of four drawn, 「Cがいいんじゃない？」). Its splice
# once a block, the steel clips lacing the belt's ends together across it, their shadow on the belt behind; and a pale
# mark every eight pixels along each edge between - what shows it going, and which way (a mark every four, slid two
# pixels a tick, read as blinking, going neither way).
RUBBER, RUBBER_WORN, RUBBER_EDGE = (56, 54, 56), (63, 61, 63), (44, 42, 44)
LACE, LACE_LO, LACE_SH = (104, 101, 98), (84, 82, 80), (36, 35, 37)
# where its splice crosses it, and its edge marks, by row
SPLICE_ROW, EDGE_MARKS = 7, (3, 11)
# a corner's mitre joint a strip of the lacing's steel: a paler one drew a bright scar across every corner
JOINT_HI, JOINT_SH = LACE, (34, 36, 40)
BELT_FRAMES = 8


def belt():
    """
    The belt from above, one tile of it, its length up and down the texture: its top in columns 2..13 between the rails,
    its splice across once a block, its edge marks between. Drawn exact, unspeckled (finished grain read as holes, as on
    the Long Hopper's pipe); a running belt is this tile slid along, never drawn again, so its splice and its wear go as
    one - backward the same tile slid the other way, as a belt run backward is.
    """
    img = blank()
    for y in range(16):
        hline(img, 0, 15, y, RUBBER)
        hline(img, 5, 10, y, RUBBER_WORN)
        put(img, 2, y, RUBBER_EDGE)
        put(img, 13, y, RUBBER_EDGE)
    for y in EDGE_MARKS:
        for x in (2, 13):
            put(img, x, y, LACE)
            put(img, x, y + 1, LACE_SH)
    for x in range(3, 13):
        put(img, x, SPLICE_ROW, LACE if x % 2 else LACE_LO)
        put(img, x, SPLICE_ROW + 1, LACE_SH)
    return img


def slid(tile, f):
    """{@code tile} slid {@code f} frames along (two pixels north a frame)."""
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        row = (y + 2 * f) % 16
        out.paste(tile.crop((0, row, 16, row + 1)), (0, y))
    return out


def strip(frames):
    """Frames one under another, as an animated texture is laid out."""
    out = Image.new("RGBA", (16, 16 * len(frames)), (0, 0, 0, 0))
    for i, frame in enumerate(frames):
        out.paste(frame, (0, 16 * i))
    return out


# A belt's moving textures are saved four times finer than they are drawn (conveyor.BeltSlide's FINE): the same pixels,
# each a block of sixteen, so the client can slide a frame on between two ticks by a quarter of a pixel at a time
# (client.BeltSurface) - the belt going under its cargo as smoothly as the cargo is drawn. A frame at a whole tick is
# still the frame drawn here, which a test holds it to; one that stands still (a smear) stays sixteen pixels.
BELT_FINE = 4


def fine(img):
    """{@code img} with each pixel a block of BELT_FINE by BELT_FINE."""
    return img.resize((img.width * BELT_FINE, img.height * BELT_FINE), Image.NEAREST)


def belt_moving(tile):
    """The running belt: {@code tile} slid two pixels north a frame, a block in eight frames (a tick each) - the pace it
    carries things, 0.125 a tick - and round to the start, its sixteen rows the period, so nothing on it flickers."""
    return strip([slid(tile, f) for f in range(BELT_FRAMES)])


def belt_corner(tile, f=0):
    """
    A corner's belt from above (tools/gen_models.py's conveyor corner, drawn carrying north, fed from the east): the belt
    coming in from the east and carrying west, mitred at 45 degrees against the belt going on north - the mitre from the
    outer corner (south-west) to the inner (north-east), a thin steel strip on the joint, its shadow on the belt going on -
    both halves the same tile turned and slid {@code f} frames, so their cleats come to the joint together.
    """
    img = blank()
    t = tile.load()
    px = img.load()
    for y in range(16):
        for x in range(16):
            if x + y < 15:
                px[x, y] = t[x, (y + 2 * f) % 16]               # going on north
            elif x + y > 15:
                px[x, y] = t[15 - y, (x + 2 * f) % 16]          # coming in, carrying west
            else:
                px[x, y] = JOINT_HI
    for x in range(2, 14):
        px[x, 14 - x] = JOINT_SH
    return img


def belt_corner_moving(tile):
    return strip([belt_corner(tile, f) for f in range(BELT_FRAMES)])


# A run carries at its Motor's speed (1, 2, 4, 8, 16 times a bare Motor's pace) and either way (kinetic.Spin): the moving
# textures again at each, slid as far a tick as it goes - the model draws a running belt's with the one for its run
# (client.ConveyorSupportModel). A tick's slide past half the cleats' spacing would read as going backward, or standing
# (the eye takes the nearer way), so a fast belt is drawn as a camera sees one: each frame the tile over the tick's
# slide, laid over itself and fading behind - streaks trailing the cleats the way it goes - and at eight and sixteen
# times a smear that only streaks along it, standing still as a wheel's spokes do at speed.
# x1.5 and x3: a Motor's gentle gears (x1.5, x2, x3, x4 - the user, 2026-11-03); x8 and x16 kept for a run that goes
# so fast some other way.
MOTION_SPEEDS = (1, 1.5, 2, 3, 4, 8, 16)


def speed_tag(speed):
    """A motion's speed in a texture's name: 2 for x2, 1_5 for x1.5 (as conveyor.BeltSlide names them)."""
    return str(int(speed)) if speed == int(speed) else str(speed).replace(".", "_")


def shifted(tile, s):
    """{@code tile} slid {@code s} pixels north (south for negative s), wrapping as its sixteen rows repeat."""
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        row = (y + s) % 16
        out.paste(tile.crop((0, row, 16, row + 1)), (0, y))
    return out


def smeared(tile, s, length, back):
    """{@code tile} at slide {@code s}, laid over itself at the {@code length} pixels slid before, each fainter behind."""
    weights = [(length - j) / length for j in range(length)]
    total = sum(weights)
    src = [shifted(tile, s - (j if not back else -j)).load() for j in range(length)]
    out = blank()
    px = out.load()
    for y in range(16):
        for x in range(16):
            acc = [0.0, 0.0, 0.0]
            for j, w in enumerate(weights):
                c = src[j][x, y]
                for k in range(3):
                    acc[k] += c[k] * w
            px[x, y] = tuple(int(round(a / total)) for a in acc) + (255,)
    return out


def motion_frames(tile, speed, back, period=16, per_tick=2):
    """
    The frames of {@code tile} (a {@code period}-pixel repeat) slid {@code per_tick} pixels a tick at speed 1 - north,
    or south {@code back} - at {@code speed}: crisp at speed 1, as the belt was approved; smeared over the tick's slide
    faster, as many frames as it takes to come round (one where a tick's slide is the whole repeat).
    """
    step = int(round(per_tick * speed))
    if speed == 1:
        return [shifted(tile, -f * step if back else f * step) for f in range(period // step)]
    frames = period // math.gcd(period, step)
    length = min(step, period) if speed >= 16 else min(step, period - 2)
    return [smeared(tile, -f * step if back else f * step, length, back) for f in range(frames)]


def motion_name(base, speed, back):
    """A moving texture's name at a motion, as the model looks it up: the texture itself forward at speed 1."""
    return base if speed == 1 and not back else f"{base}_{'r' if back else 'f'}{speed_tag(speed)}"


def belt_corner_of(frame):
    """A corner from one straight frame, as belt_corner draws it (its halves the frame, turned)."""
    return belt_corner(frame)


def drum_tile():
    """The drum's lagging as a tile the motions slide: four rows a face, its grooves one way round (drum's own frame 0)."""
    return drum(0)


def drum_shifted(s):
    """The drum's grooves rolled {@code s} pixels on (drum's frames, any way)."""
    return drum(s % 4)


def drum_frames(speed, back):
    """The drum's lagging at a motion: its grooves rolled a pixel a tick at speed 1 (a repeat of four), smeared faster."""
    step = max(1, int(round(speed + 0.01)))  # x1.5 rolls as x2: a groove a tick is all a repeat of four shows
    sign = -1 if back else 1
    if speed == 1:
        return [drum_shifted(sign * f) for f in range(8)]
    length = min(step, 4)
    frames = 4 // math.gcd(4, step)
    out = []
    for f in range(frames):
        weights = [(length - j) / length for j in range(length)]
        layers = [drum_shifted(sign * (f * step - j)).load() for j in range(length)]
        img = blank()
        px = img.load()
        for y in range(16):
            for x in range(16):
                acc = [0.0, 0.0, 0.0]
                for j, w in enumerate(weights):
                    for k in range(3):
                        acc[k] += layers[j][x, y][k] * w
                px[x, y] = tuple(int(round(a / sum(weights))) for a in acc) + (255,)
        out.append(img)
    return out


# a Hobson's Joint's rods (tools/gen_models.py's hobson_joint): bright polished steel, a shade cool - vanilla's iron block
# there read as white plastic - two tones a texel apart so a rod's face has a little grain, its faces' own shading doing
# the rest (a rod is a pixel thick: any pattern bigger than a texel only stripes it)
ROD_STEEL = ((168, 173, 181), (178, 183, 191))


def hobson_rod():
    img = blank()
    for y in range(16):
        for x in range(16):
            put(img, x, y, ROD_STEEL[(x + y) % 2])
    return img


def hobson_hub():
    """
    A Hobson's Joint hub's face, in the block's own pixels (columns and rows 5..10, where the hub stands): a brass disc
    six across, pixel-round - its corner texels clear, as the two crossed boxes that make its rim leave them - lit round
    its upper left and shaded round its lower right, and in its middle the black iron spindle's end, a boss two across.
    One face over the whole hub (each box's own faces met in one plane where they crossed, and flickered turning).
    """
    img = blank()
    rect(img, 5, 5, 10, 10, BRASS)
    for x, y in ((5, 5), (10, 5), (5, 10), (10, 10)):
        img.putpixel((x, y), (0, 0, 0, 0))
    hline(img, 6, 9, 5, BRASS_HI)
    vline(img, 5, 6, 9, BRASS_HI)
    put(img, 6, 6, BRASS_HI)                          # the rim's turn at its upper left
    hline(img, 6, 9, 10, BRASS_DK)
    vline(img, 10, 6, 9, BRASS_DK)
    put(img, 9, 9, BRASS_DK)                          # and at its lower right
    put(img, 9, 6, BRASS_LO)                          # the two corners between, half lit
    put(img, 6, 9, BRASS_LO)
    put(img, 7, 7, IRON[1])                           # the spindle's end, domed: lit at its upper left
    put(img, 8, 7, IRON[2])
    put(img, 7, 8, IRON[2])
    put(img, 8, 8, IRON[3])
    return img


def idler_boss():
    """
    The Reversing Gear's idler boss (tools/gen_models.py's shafts), in the block's own pixels: its face (columns and
    rows 5..10, where it stands on the case's side) a black iron disc six across in a brass rim a pixel wide,
    pixel-round - its corner texels the case's dark steel - the rim lit round its upper left and shaded round its lower
    right, the iron lit at its upper left, and in its middle the steel cap on the idler's pin, two across, domed (the
    cap a model box half a pixel proud, its face these same pixels); the boss's edge brass between dark corners
    (column 12, rows 5..10) and the cap's edge steel (column 13, rows 7..8). It showed the gearbox sheet's shaft
    collar, a black bore in a brass square that read as an empty socket, or with the band over it as a padlock. The rest
    of the sheet the case's dark too, so its smaller mipmaps darken the boss's edge only toward the case it stands on.
    """
    img = blank()
    rect(img, 0, 0, 15, 15, DARK_LO)                  # the corners among it
    hline(img, 6, 8, 5, BRASS_HI)
    put(img, 9, 5, BRASS)                             # the rim's turn from lit to shaded, at its upper right
    vline(img, 5, 6, 8, BRASS_HI)
    put(img, 5, 9, BRASS)                             # and at its lower left
    vline(img, 10, 6, 9, BRASS_LO)
    put(img, 6, 10, BRASS_LO)
    hline(img, 7, 9, 10, BRASS_DK)
    rect(img, 6, 6, 9, 9, IRON[1])                    # the disc, lit at its upper left, shaded round its lower right
    put(img, 6, 6, IRON[0])
    vline(img, 9, 7, 8, IRON[2])
    hline(img, 7, 8, 9, IRON[2])
    put(img, 9, 9, IRON[3])
    put(img, 7, 7, PALE_HI)                           # the cap, domed: lit at its upper left
    put(img, 8, 7, PALE)
    put(img, 7, 8, PALE)
    put(img, 8, 8, PALE_DK)
    vline(img, 12, 6, 9, BRASS)                       # the boss's edge, its ends (rows 5 and 10) the case's dark
    vline(img, 13, 7, 8, PALE_LO)                     # the cap's edge
    return img


# ---------------------------------------------------------------- the Pumpkin Carver
# A lower cabinet ten pixels high (its elevations' rows 6..15: CARVER_LOW), as the Wire Drawer's, and on its lid what
# carves: a brass turntable the pumpkin stands on, and at the back the knife on its post (tools/gen_models.py's
# pumpkin_carver; the pumpkin, whole and carved, in vanilla's own textures). The front shows where what it carves goes:
# a brass-framed window onto the chute its seeds come down, heaped at its foot - lit warm inside while it works, a work
# lamp in the chute - and under it the drawer they fall into, its brass pull; the lamp at the top right as on every
# lower cabinet. Its sides louvres and a bolted hatch; its lid a slot before the knife the scraped flesh falls through.
CARVER_LOW = 6
# a pumpkin's seeds, cream (lit, mid, shaded); its flesh, the orange inside a pumpkin
CARVER_SEED = ((238, 228, 188), (208, 194, 148), (164, 148, 106))
CARVER_FLESH = ((240, 156, 48), (210, 116, 28), (156, 78, 18))
# the chute behind the window, by row (10..12): dim, a warm grey darkening down, or lit by its work lamp while it
# carves. Not near-black: cream seeds cut black wedges out of a black chute, and its front read as a zigzag face
CARVER_CHUTE_DIM = ((46, 40, 36), (36, 32, 29), (30, 27, 25))
CHUTE_LIT = ((132, 96, 52), (98, 70, 38))
# what is in the chute (x, row, CARVER_SEED's or CARVER_FLESH's tone): a fleck of flesh coming down over the bare
# chute at the left, a column clear of the heap, so it is seen falling (on the heap's crest it read as its spire); the
# heap one mound against the chute's right wall, its crest lit, its slope trailing off along the foot to the left, a
# fleck of the pumpkin's orange in it - nothing symmetric about the middle, no dark left inside the cream (seeds
# scattered over the chute left dark islands between them, read as eyes over a mouth)
CARVER_FALLING = ((6, 10, "flesh", 2),)
CARVER_HEAP = ((8, 11, "seed", 1), (9, 11, "seed", 0), (10, 11, "seed", 1),
               (4, 12, "seed", 2), (5, 12, "seed", 2), (6, 12, "seed", 1), (7, 12, "seed", 1), (8, 12, "flesh", 1),
               (9, 12, "seed", 0), (10, 12, "seed", 1), (11, 12, "seed", 2))


def carver_front(lit=False):
    """
    The Pumpkin Carver's front (lit: while it works): under the lamp, across the panel, a window in a brass frame onto
    its seed chute - a fleck of flesh on its way down, the seeds in one heap against its right wall, cream with a fleck
    of the pumpkin's orange in it (CARVER_FALLING, CARVER_HEAP) - dim inside, or lit warm by the chute's work lamp
    while it carves, brighter at the top where the lamp hangs; the flesh coming down a step brighter in that light.
    (A drawer under a smaller window was lost in the panel's dark, and the window too cramped to read; seeds scattered
    over a near-black chute read as a zigzag face.)
    """
    img = low_front(CARVER_LOW)
    window(img, 3, 9, 12, 13)
    tones = {"seed": CARVER_SEED, "flesh": CARVER_FLESH}
    for y in range(10, 13):
        hline(img, 4, 11, y, (CHUTE_LIT[0] if y == 10 else CHUTE_LIT[1]) if lit else CARVER_CHUTE_DIM[y - 10])
    for x, y, kind, i in CARVER_FALLING:              # coming down, lit by the work lamp a step brighter
        put(img, x, y, tones[kind][i - 1 if lit else i])
    for x, y, kind, i in CARVER_HEAP:                 # the heap against the right wall
        put(img, x, y, tones[kind][i])
    return img


def carver_side():
    """Its sides: louvres over the motor that turns its table, and a hatch onto the knife's drive, bolted at two corners
    across it - all inside the panel (rows 8..13), the last louvre's lip and the hatch's foot clear of the frame's rim."""
    img = blank()
    low_cabinet(img, CARVER_LOW)
    louvres(img, 3, 7, (8, 10, 12))
    rect(img, 9, 8, 12, 13, DARK_LO)
    hline(img, 9, 12, 8, DARK_HI)
    vline(img, 9, 8, 13, DARK_HI)
    hline(img, 10, 12, 13, DARK_DK)
    vline(img, 12, 9, 13, DARK_DK)
    for x, y in ((10, 9), (11, 12)):
        put(img, x, y, STUD_LO)
    return img


def carver_top():
    """Its lid: the frame round a dark plate; a slot across it before the knife (rows 4..5, the lid's north being its
    back), the scraped flesh falling through it, a fleck of it on the slot's lip."""
    img = blank()
    plan_cabinet(img)
    hline(img, 4, 11, 4, BAR_SH)
    hline(img, 4, 11, 5, DARK_HI)
    put(img, 9, 5, CARVER_FLESH[2])
    return img


def carver_table():
    """
    Its turntable, in the block's own pixels (the table's top faces take their place in it): a plain brass plate round
    the middle, its rim lit on its upper left and dark on its lower right, four index notches a step darker at the rim's
    inner edge (where they peek past the pumpkin's foot), the hub domed, lit at its upper left and a step darker at its
    lower right; and along the foot row (15) its edge, a brass band. (Spokes two pixels wide round a bright hub cut the
    plate into light squares, and the idle table read as a brass waffle; one-pixel spokes across the plate to a dark hub
    pixel still cut it into patches, a hot-cross bun with a pupil at its middle - and the pumpkin's foot hides them
    inside the notches anyway.)
    """
    img = blank()
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - 8, y + 0.5 - 8
            r = (dx * dx + dy * dy) ** 0.5
            if r > 3.8:
                continue
            if r > 2.9:
                c = BRASS_HI if dx + dy < 0 else BRASS_DK
            elif (x == 8 or y == 8) and r > 2.2:
                c = BRASS_LO                          # the index notches
            else:
                c = BRASS
            put(img, x, y, c)
    for x, y, c in ((7, 7, BRASS_HI), (8, 7, BRASS), (7, 8, BRASS), (8, 8, BRASS_LO)):
        put(img, x, y, c)                             # the hub, domed
    hline(img, 0, 15, 15, BRASS_LO)
    hline(img, 0, 15, 14, BRASS)
    return img


def carver_steel():
    """Its knife's post and head: steel a step paler than the cabinet (the Wire Drawer's die block's), plain - a texel's
    grain on parts two pixels across read as a checkerboard - lit along its top edge and left, in shadow down its right."""
    img = blank()
    hi, mid, lo, dk = DRAWN_STEEL
    rect(img, 0, 1, 15, 15, mid)
    hline(img, 0, 15, 0, hi)
    vline(img, 0, 1, 15, hi)
    vline(img, 15, 1, 15, lo)
    return img

# the drum's rubber lagging, ribbed across, seen where the belt rounds it: lit over its crown, in shadow under it
LAGGING = ((104, 101, 102), (76, 74, 76), (56, 54, 56), (32, 31, 33))


def drum(f=0):
    """The face of a drum where the belt rounds it (each four rows a face, the crown lit, the underside dark), its
    lagging's diagonal grooves rolling on a pixel a frame while it runs."""
    img = blank()
    for y in range(16):
        hline(img, 0, 15, y, LAGGING[y % 4])
    for y in range(16):
        if y % 4 in (1, 2):
            for x in range(16):
                if (x + y + f) % 4 == 0:
                    put(img, x, y, LAGGING[3])
    return img


def drum_moving():
    return strip([drum(f) for f in range(BELT_FRAMES)])


# Its frame: dark steel channels for rails, standing two pixels proud of the belt, studded every eight pixels along so a
# run reads as one rail, not as tiles, a return roller's end at each stud; at each end of a run a pillow block on each
# rail, the drum's axle in a brass hub; where a Motor's shaft meets it, a gearbox in Nookworks' frame standing on the
# rail, the shaft going into a brass collar, and a chain guard from it toward the drum.
def conveyor_rail():
    """The frame from above (up and down faces): the rails' tops along columns 0..1 and 14..15, their outer flanges lit
    and studded where the sides' are; between them the pan under the belt, dark, seen only under a drummed end."""
    img = blank()
    for y in range(16):
        hline(img, 2, 13, y, DARK_DK)
        put(img, 0, y, DARK_HI)
        put(img, 1, y, DARK)
        put(img, 14, y, DARK)
        put(img, 15, y, DARK_HI)
    for y in (3, 11):
        for x in (0, 15):
            put(img, x, y, STUD_LO)
    return img


def conveyor_side():
    """
    The frame from its sides (tools/gen_models.py's conveyor_belt): a rail's side in rows 10..15, as the rail stands 6
    high - a channel: its lit top flange, the web set back in shadow with a return roller's pale boss every eight pixels
    (a step under the frame's corner studs: lit with STUD_HI they were the brightest marks on the belt, a row of white
    rivets along a whole run),
    its dark foot; a pillow block's outer face in columns 0..3, rows 0..6 (4 along by 7 high, as it stands) - near-black
    with pale studs at its corners; a sloped rail's raised end plain in columns 4..6, rows 0..5; the brass hub the axle
    runs in, 3 by 3, columns 7..9, rows 0..2; and the pillow block's inner face (columns 10..13) and ends (14..15) plain,
    each 7 high, so every face of it is drawn at its own size.
    """
    img = blank()
    hline(img, 0, 15, 10, DARK_HI)
    hline(img, 0, 15, 11, DARK)
    hline(img, 0, 15, 12, BAR_IN)
    hline(img, 0, 15, 13, DARK_LO)
    hline(img, 0, 15, 14, DARK)
    hline(img, 0, 15, 15, DARK_DK)
    for x in (3, 11):
        put(img, x, 12, STUD)
        put(img, x + 1, 12, STUD_LO)
        put(img, x, 13, STUD_LO)
        put(img, x + 1, 13, STUD_DK)
    # the pillow block, 4 along by 7 high
    rect(img, 0, 0, 3, 6, BAR)
    hline(img, 1, 2, 1, BAR_IN)
    for x, y, c in ((0, 0, STUD), (3, 0, STUD_LO), (0, 6, STUD_DK), (3, 6, STUD_SH)):
        put(img, x, y, c)
    hline(img, 1, 2, 6, BAR_SH)
    # plain ends and faces, lit along the top, shaded along the foot: a raised rail end 6 high, the pillow block's 7
    for x0, x1, foot in ((4, 6, 5), (10, 15, 6)):
        hline(img, x0, x1, 0, BAR)
        for y in range(1, foot):
            hline(img, x0, x1, y, BAR_IN)
        hline(img, x0, x1, foot, BAR_SH)
    # the hub: a brass boss, its axle's end dark in it
    for y, row in enumerate(((BRASS_HI, BRASS_HI, BRASS), (BRASS_HI, DARK_DK, BRASS_LO), (BRASS, BRASS_LO, BRASS_DK))):
        for x, c in enumerate(row):
            put(img, 7 + x, y, c)
    return img


def conveyor_gearbox():
    """
    The gearbox a drive meets on a belt's rail, each face where tools/gen_models.py's conveyor_belt finds it: its sides
    (8 along by 8 high, columns 0..7, rows 0..7) a cabinet in Nookworks' frame - near-black edges, pale studs at the
    corners, a dark steel panel louvred where its gears run; its top (4 by 8, columns 8..11) and ends (4 by 8, columns
    12..15) the frame's edge round dark steel; the brass collar round the shaft (5 by 5, columns 0..4, rows 9..13), and
    the Clutch's wider shift collar (7 by 7, columns 8..14, rows 9..15). (The chain guard's sheet once there is the
    Loading Arm's own now, its funnel's.) Saved with the dark steel kept as drawn: texkit's mottle broke the two louvres
    into a stepped blotch, an arrow or an E, on the six faces of a Bevel Gearbox, a Clutch's drums and the Loading
    Arm's turret - small dark steel parts are kept plain across the add-on (the carver's steel, the spout).
    """
    img = blank()

    def framed(x0, y0, x1, y1):
        rect(img, x0, y0, x1, y1, DARK)
        hline(img, x0, x1, y0, BAR)
        hline(img, x0, x1, y1, BAR_SH)
        vline(img, x0, y0, y1, BAR)
        vline(img, x1, y0, y1, BAR_IN)
        hline(img, x0 + 1, x1 - 1, y0 + 1, DARK_HI)
        for x, y, c in ((x0, y0, STUD_HI), (x1, y0, STUD_LO), (x0, y1, STUD_DK), (x1, y1, STUD_SH)):
            put(img, x, y, c)

    framed(0, 0, 7, 7)
    # two louvres, each a slot over its lit lip as a battery's are (battery_louvres) and Nookworks' cabinets' (a dark
    # slot over DARK_HI): a slot over a shaded row read as a dark stair at the size the case is seen
    for y in (3, 5):
        hline(img, 2, 5, y, DARK_DK)
        hline(img, 2, 5, y + 1, DARK_HI)
    framed(8, 0, 11, 7)
    framed(12, 0, 15, 7)
    # the collar: brass, lit from above left, its bore dark
    rect(img, 0, 9, 4, 13, BRASS)
    hline(img, 0, 4, 9, BRASS_HI)
    vline(img, 0, 9, 13, BRASS_HI)
    hline(img, 1, 4, 13, BRASS_DK)
    vline(img, 4, 10, 13, BRASS_LO)
    rect(img, 1, 10, 3, 12, BAR_SH)
    put(img, 1, 10, DARK_DK)
    # the Clutch's shift collar's face, 7 by 7 as it is (the shaft collar's 5 drawn over it stretched to an uneven grid):
    # the same brass, a pixel wider each way round the rod's bore
    rect(img, 8, 9, 14, 15, BRASS)
    hline(img, 8, 14, 9, BRASS_HI)
    vline(img, 8, 9, 15, BRASS_HI)
    hline(img, 9, 14, 15, BRASS_DK)
    vline(img, 14, 10, 15, BRASS_LO)
    rect(img, 10, 11, 12, 13, BAR_SH)
    put(img, 10, 11, DARK_DK)
    return img


def conveyor_drive_box():
    """
    The bearing housing a drive meets on a belt's side (tools/gen_models.py's conveyor_belt), bolted over the rail at
    the drive roller's axle: its outer face (7 along by 9 high, columns 0..6, rows 0..8) a cast plate in Nookworks'
    frame, studded at its corners, a raised boss round the bore the shaft goes into, lit from above left; its inner
    face (columns 7..12) the frame round plain dark steel; its ends (3 along, columns 13..15) and top and foot (7 by 3,
    columns 0..6, rows 10..12) the frame's edge round dark steel; and the thin brass ring round the bore (6 by 6,
    columns 8..13, rows 10..15), drawn at its own size - the gearbox sheet's five-pixel shaft collar stretched over it
    made an uneven grid. Saved with the dark steel kept as drawn: texkit's mottle put a dark L on the inner face and
    broke the boss's ring.
    """
    img = blank()

    def framed(x0, y0, x1, y1):
        rect(img, x0, y0, x1, y1, DARK)
        hline(img, x0, x1, y0, BAR)
        hline(img, x0, x1, y1, BAR_SH)
        vline(img, x0, y0, y1, BAR)
        vline(img, x1, y0, y1, BAR_IN)
        hline(img, x0 + 1, x1 - 1, y0 + 1, DARK_HI)
        for x, y, c in ((x0, y0, STUD_HI), (x1, y0, STUD_LO), (x0, y1, STUD_DK), (x1, y1, STUD_SH)):
            put(img, x, y, c)

    framed(0, 0, 6, 8)
    # the boss round the bore: a ring lit on its upper left, shadowed on its lower right, the bore dark in it
    for x, y, c in ((2, 2, DARK_HI), (3, 2, DARK_HI), (4, 2, DARK), (2, 3, DARK_HI), (2, 4, DARK), (4, 3, DARK_LO),
                    (2, 5, DARK_LO), (3, 6, DARK_DK), (4, 6, DARK_DK), (4, 4, DARK_LO), (4, 5, DARK_DK), (3, 5, DARK_DK),
                    (3, 3, BAR_SH), (3, 4, BAR_SH), (2, 6, DARK_LO)):
        put(img, x, y, c)
    framed(7, 0, 12, 8)
    framed(13, 0, 15, 8)
    framed(0, 10, 6, 12)
    # the ring: a pixel of brass round a bore four across, lit along its top and left, shaded along its foot and right,
    # as the gearbox sheet's shaft collar is; the bore's upper left in the rim's shadow. A shaft's rod, three across,
    # stands in the bore with the gap round it showing
    rect(img, 8, 10, 13, 15, BRASS)
    hline(img, 8, 13, 10, BRASS_HI)
    vline(img, 8, 10, 15, BRASS_HI)
    hline(img, 9, 13, 15, BRASS_DK)
    vline(img, 13, 11, 15, BRASS_LO)
    rect(img, 9, 11, 12, 14, BAR_SH)
    put(img, 9, 11, DARK_DK)
    return img


# the Loading Arm's tubes, drawn round as the Long Hopper's pipe is: lit along the middle, dark along one edge - black iron
# for the thick ones out to bright steel for the thin (DECISIONS: its arm telescopes, black iron out to bright iron)
ARM_IRON = (IRON[1], IRON[0], IRON[3])
ARM_STEEL = ((150, 155, 164), (196, 200, 208), (104, 108, 116))


def loading_arm_sheet():
    """
    The Loading Arm's own parts (tools/gen_models.py's loading_arm), laid out by what takes them: its boom's tubes as
    rods shaded across - black iron in columns 0..2, bright steel in 4..6, each tube taking as many of them as it is
    thick, along its nine pixels - and the funnel's sheet steel (8 along by 4 high, columns 8..15, rows 0..3), lit along
    its rim, in shadow at its foot. (Nookworks' mottled black iron read as camouflage on a rod three across, and vanilla's
    iron block as white plastic.) Drawn exact.
    """
    img = blank()
    for x0, ramp in ((0, ARM_IRON), (4, ARM_STEEL)):
        for i, c in enumerate(ramp):
            vline(img, x0 + i, 0, 15, c)
    for y, c in enumerate((DARK_HI, DARK, DARK, DARK_LO)):
        hline(img, 8, 15, y, c)
    return img


# ---------------------------------------------------------------- the zipline


# The Wire Rope (zipline_cable): steel wire rope on a steel reel, as wire rope is bought - the reel in the zipline's own
# steel and brass (its anchor's), a step lighter than the anchor so it does not weigh on the slot; stood on its flanges,
# seen from the left: the near flange's face lit at the upper left round a brass hub, its rim catching the light along
# its upper left edge and a glint at its top, its plate's edge a sliver at its right; the far flange's face showing
# above and below the winding, its rim at the right. The rope bright galvanized steel wound in fat turns, two across the
# reel (the Power Wire's thinner cable winds three across its drum), the lay of its strands slanting down across each
# turn a pixel a row - a lit strand, its face, its shadow - which says rope, where plain turns read as a tin can; the
# barrel lit along its top and dark at its foot. Its end leaves the winding's foot and is made up round a thimble at the
# lower right, a brass ferrule where it turns back on itself, the eye's inside in shadow (the slot's grey through a hole
# was lost in the grey steel round it). While a cable started from it is paid out to an anchor, the end runs off out of
# the slot at the upper right instead, toward the anchor.
# (A coil, however it was drawn, read at 16 px as a ring: two turns with a dark seam between them and the strands' lay in
# diagonals across them as a chain link; Nookworks' Rope's own spiral, in steel, as a metal ring or a washer - a coil
# reads as rope in rope's tan, and steel makes it metal; a hank tied with brass bands as a life buoy; loose loops as a
# ball of steel wool, or with a straight end as a magnifying glass; a length of rope with an eye at its end as a stick.
# A spool side-on with its cable a pixel checker read as a picture frame on a transparency grid: the turns are solid.)
CABLE_STEEL = ((226, 229, 235), (188, 193, 203), (150, 155, 168), (112, 117, 132), (82, 86, 100), (56, 59, 72))
ROPE_REEL_PALETTE = ({"e": (226, 230, 236), "E": (178, 183, 192), "l": (122, 126, 135), "m": (94, 98, 106), "d": (70, 73, 80),
                      "q": (50, 52, 58), "Y": BRASS_HI, "y": BRASS, "z": BRASS_LO}
                     | {str(i + 1): colour for i, colour in enumerate(CABLE_STEEL)})  # the rope: 1 its light .. 6 its dark
ROPE_REEL = itemkit.check([
    "................",
    "...Ell....mml...",
    "..Eelll..mmmml..",
    "..Ellmm234234l..",
    ".Elllmmm12312md.",
    ".ElYymdm31231md.",
    ".Elyzmdd34234md.",
    ".llzzmdd23423dq.",
    ".lmmmmdd53453dq.",
    ".mmmmmdd45345dq.",
    ".mmmmddq456456q.",
    "..mmddq665665q..",
    "..mdddq..dddmq..",
    "...ddq....ddq...",
    "................",
    "................",
])
# the end made up into an eye, hung at the lower right; or run off toward an anchor
ROPE_REEL_EYE = {(12, 11): "3", (12, 12): "Y", (13, 12): "z", (11, 13): "2", (12, 13): "2", (13, 13): "3", (14, 13): "4",
                 (11, 14): "3", (12, 14): "q", (13, 14): "q", (14, 14): "5", (12, 15): "4", (13, 15): "5"}
ROPE_REEL_LEAD = {(12, 3): "2", (12, 2): "2", (13, 2): "4", (13, 1): "2", (14, 1): "4", (14, 0): "2", (15, 0): "4"}


def overlaid(rows, over):
    """{@code rows} with each character of {@code over} ((x, y) -> character) put in its place: a reel's end."""
    grid = [list(row) for row in rows]
    for (x, y), ch in over.items():
        grid[y][x] = ch
    return itemkit.check(["".join(row) for row in grid])


def zipline_cable(started=False):
    return itemkit.sprite(overlaid(ROPE_REEL, ROPE_REEL_LEAD if started else ROPE_REEL_EYE), ROPE_REEL_PALETTE)


def zipline_cable_span():
    """The cable as client/ZiplineRenderer draws it between anchors: four faces of a wire rope a pixel thick, one to a
    column, each a step on in the lay of its three strands, a turn of the lay down the texture (Nookworks' rope span's
    pattern, in steel). Its strands only a step or two apart: the coil's own wider ramp, a pixel thick, read as candy
    stripes overhead and a dotted line across a field."""
    img = Image.new("RGBA", (4, 3), (0, 0, 0, 0))
    strands = ((172, 177, 188), CABLE_STEEL[2], (128, 133, 148))
    for y in range(3):
        for x in range(4):
            img.putpixel((x, y), strands[(x + y * 2) % 3] + (255,))
    return img


# The Zipline Anchor in Nookworks' dark steel (DECISIONS: its look): a square post of it, lit down its left edge, a brass
# band at each joint of its three blocks, standing on a plate bolted down; a cap at the top over a brass band and on the
# cap a flat steel eye the cable is made fast to, whichever way it runs. Two textures, laid out by what takes them
# (tools/gen_models.py's zipline_anchor): the post's sides in columns 6-9; the plate's top in 2-13 bevelled, a flange
# round the post's foot in 4-11 that is the cap's bevel too, studs at the plate's corners, the plate's and cap's edges in
# rows 14-15.
def zipline_anchor_post():
    img = blank()
    for x in range(16):
        vline(img, x, 0, 15, (DARK_HI, DARK, DARK, DARK_LO)[(x - 6) % 4])
    return img


def zipline_anchor_plate():
    img = blank()
    rect(img, 0, 0, 15, 15, DARK)
    for lo, hi in ((2, 13), (4, 11)):
        hline(img, lo, hi, lo, DARK_HI)
        vline(img, lo, lo, hi, DARK_HI)
        hline(img, lo + 1, hi, hi, DARK_DK)
        vline(img, hi, lo + 1, hi, DARK_DK)
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        put(img, x, y, STUD)
    put(img, 3, 3, STUD_HI)
    hline(img, 0, 15, 14, DARK_LO)
    hline(img, 0, 15, 15, DARK_DK)
    return img


# the gauge's segments: the one-block battery's a row high, the Large Battery's - one gauge up both its blocks - three
LARGE_BATTERY_ROWS = 32
SEGMENTS = 6


def tall(rows):
    """A clear sheet 16 wide and {@code rows} high: a two-high block's face drawn whole, cut into its blocks after."""
    return Image.new("RGBA", (16, rows), (0, 0, 0, 0))


def tput(img, x, y, c):
    """put, on a sheet of any height (Nookworks' helpers keep to a 16 x 16 one)."""
    if 0 <= x < img.size[0] and 0 <= y < img.size[1]:
        img.putpixel((x, y), tuple(c) + (255,) if len(c) == 3 else tuple(c))


def trect(img, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            tput(img, x, y, c)


def tall_cabinet(rows, panel=DARK):
    """A two-high cabinet's elevation: Nookworks' frame round it - the rim only at its top and foot, the posts up its
    whole height - its panel {@code panel}; the upper block's half and the lower's, each as Nookworks draws a cabinet's."""
    img = tall(rows)
    for top in range(0, rows, 16):
        half = blank()
        cabinet_elev(half, 0, 15, panel)
        if top > 0:  # the posts run on up into the half above
            rect(half, 2, 0, 13, 1, panel)
            for x, c in ((0, BAR), (1, BAR_IN), (14, BAR_IN), (15, BAR_SH)):
                vline(half, x, 0, 1, c)
        if top + 16 < rows:
            rect(half, 2, 14, 13, 15, panel)
            for x, c in ((0, BAR), (1, BAR_IN), (14, BAR_IN), (15, BAR_SH)):
                vline(half, x, 14, 15, c)
        img.paste(half, (0, top))
    return img


def gauge(img, top, bottom, seg_h, lit):
    """
    A battery's gauge down its front, rows {@code top}..{@code bottom}: brass rails either side and a brass bar over
    it, its glass resting on the cabinet's foot rim; its six segments {@code seg_h} rows high and a row apart, the
    {@code lit} lowest glowing, their top row catching the light (where there is more than one).
    """
    trect(img, 6, top + 1, 9, bottom, SEG_GLASS)
    trect(img, 5, top, 9, top, BRASS_HI)
    tput(img, 10, top, BRASS)
    trect(img, 5, top + 1, 5, bottom, BRASS)
    trect(img, 10, top + 1, 10, bottom, BRASS_DK)
    for i in range(SEGMENTS):
        low = bottom - i * (seg_h + 1)
        trect(img, 6, low - seg_h + 1, 9, low, SEG_ON if i < lit else SEG_OFF)
        if i < lit and seg_h > 1:
            trect(img, 6, low - seg_h + 1, 9, low - seg_h + 1, SEG_HI)


def battery_front(lit):
    """The Battery's front: its gauge from under the top rim down to the foot, six segments a row high."""
    img = blank()
    cabinet_elev(img, 0, 15)
    gauge(img, 2, 13, 1, lit)
    return img


def large_battery_elev(lit):
    """
    The Large Battery's front, both blocks as one elevation 32 rows high: one tall gauge (not a battery's on each
    block), its brass bar a few rows under the top rim, six segments three rows high down to the foot. The models cut it
    at its middle, the upper block's half and the lower's.
    """
    img = tall_cabinet(LARGE_BATTERY_ROWS)
    bottom = LARGE_BATTERY_ROWS - 3
    gauge(img, bottom - SEGMENTS * 4 + 1, bottom, 3, lit)
    return img


def halves(img):
    """A two-high elevation cut into its upper and lower blocks' faces."""
    return img.crop((0, 0, 16, 16)), img.crop((0, 16, 16, 32))


def glow_of(front):
    """The lit segments of a battery's gauge alone, on a clear sheet: drawn over the front, glowing in the dark."""
    glow = Image.new("RGBA", front.size, (0, 0, 0, 0))
    for y in range(front.size[1]):
        for x in range(front.size[0]):
            c = front.getpixel((x, y))
            if c[:3] in (SEG_ON, SEG_HI):
                glow.putpixel((x, y), c)
    return glow


def battery_louvres(img, rows):
    """A battery's air louvres, one at each of {@code rows}: softer than a machine's (louvres), a slot over its lip."""
    for y in rows:
        trect(img, 3, y, 12, y, DARK_DK)
        trect(img, 3, y + 1, 12, y + 1, DARK_HI)


def battery_side():
    """Its sides breathe: zinc-air cells draw air through rows of louvres, a terminal's flange bolted over them."""
    img = blank()
    cabinet_elev(img, 0, 15)
    battery_louvres(img, range(3, 12, 2))
    return img


def large_battery_side():
    """
    The Large Battery's side, both blocks as one: two banks of louvres, from under the top rim and down to over the foot,
    and plain plate between them (rows 11..20) where its terminal's flange is bolted, on the seam of its blocks (rows
    13..18) - thirteen slots run on unbroken read as a radiator, the flange sat over slots.
    """
    img = tall_cabinet(LARGE_BATTERY_ROWS)
    battery_louvres(img, (3, 5, 7, 9, 21, 23, 25, 27))
    return img


def battery_top():
    img = blank()
    plan_cabinet(img)
    for y in range(4, 12, 2):
        hline(img, 4, 11, y, DARK_DK)
    return img


def terminal(collar):
    """
    A battery face's terminal, on its own sheet, as the model stacks it (tools/gen_models.py's battery_terminal): a dark
    steel flange (columns and rows 5..10) with pale studs at its corners, as the cabinet's frame has; on it an
    insulating collar (6..9) painted for the way the power goes; through that a copper post (7..8), lit at its top left.
    With no {@code collar} (a face set off) the flange is a blanking plate: no collar, no post, nothing to take or give.
    Off to the side of the sheet, the flange's edges plain, with no studs on them (tools/gen_models.py's TERMINAL_EDGES),
    for the Power Meter's flange, which stands a whole pixel proud.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    hline(img, 6, 9, 5, DARK_HI)
    vline(img, 5, 6, 9, DARK)
    vline(img, 10, 6, 9, DARK_LO)
    hline(img, 6, 9, 10, DARK_DK)
    for x, y, c in ((5, 5, STUD_HI), (10, 5, STUD), (5, 10, STUD_LO), (10, 10, STUD_DK)):
        put(img, x, y, c)
    # the flange's edges as strips of their own (top, bottom, left, right: rows 12 and 13, columns 12 and 13), each the
    # colour of the face's edge it turns from, without the corner studs: a battery's flange, half a pixel deep, wraps its
    # face's own edge (its studs caps at the corners, as the frame's), but on the Power Meter's, a pixel deep, the lit
    # studs wrapped onto its top as two near-white nubs (tools/gen_models.py's power_meter takes these)
    hline(img, 5, 10, 12, DARK_HI)
    hline(img, 5, 10, 13, DARK_DK)
    vline(img, 12, 5, 10, DARK)
    vline(img, 13, 5, 10, DARK_LO)
    if not collar:  # the blanking plate's face, a shade under the panel round it
        rect(img, 6, 6, 9, 9, DARK_LO)
        hline(img, 6, 8, 6, DARK)
        return img
    hi, mid, lo, dk = collar
    hline(img, 6, 9, 6, hi)
    vline(img, 6, 7, 8, mid)
    vline(img, 9, 7, 8, lo)
    hline(img, 6, 9, 9, dk)
    put(img, 9, 6, mid)
    put(img, 6, 9, lo)
    put(img, 7, 7, COPPER_HI)
    put(img, 8, 7, COPPER)
    put(img, 7, 8, COPPER)
    put(img, 8, 8, COPPER_LO)
    return img


def controller_front(panel, extra):
    """A multiblock's controller: its structure's plate, a dial and a lamp, and what that structure shows (extra)."""
    img = blank()
    cabinet_elev(img, 0, 15, panel)
    extra(img)
    lamp(img, 11, 13)
    return img







# The Power Wire (wire_coil): insulated cable on a wooden cable drum, as power cable comes - two spruce flanges stood on
# edge, seen from the left: the near one's face lit at the upper left round its dark bore, its plank edge a sliver at its
# right; the far one's face showing above and below the winding, in the winding's shade, its rim at the right. The black
# cable wound between them in three turns across the drum, each lit at its left, glossy along the barrel's top, its
# darks the cable's own blue-greys; its end hangs off the winding's foot at the lower right, its copper bared. While a wire started from it is paid out to a pole, the end runs off out of the slot at the upper right
# instead, toward the pole. A big wooden drum, not the Wire Drawer's small brass bobbins (its Copper, Iron and Steel
# Wire), and wood, not the Wire Rope's steel reel.
# (A hank of the cable wound in a spiral, Nookworks' Rope's form in the cable's dark grey, read as a hose or a tyre; a
# ring of short slanted strands, parted in near-black, as a chain link; one dark groove round a plain ring as a tyre.)
CABLE_DRUM_PALETTE = {"W": (178, 138, 88), "w": (150, 112, 66), "m": (124, 92, 53), "n": (100, 73, 42), "o": (78, 56, 32),
                      "p": (56, 40, 23),  # spruce, its light to its dark
                      "G": (132, 135, 148), "g": (88, 90, 102), "c": (62, 64, 74), "k": (46, 47, 55), "K": (35, 36, 43),
                      "X": (26, 27, 32),  # the cable
                      "J": (252, 206, 162), "M": (150, 88, 52)}  # its bared copper, the cut end in the light
CABLE_DRUM = itemkit.check([
    "................",
    "...Wwn....mmn...",
    "..Wwwmn..mmmmn..",
    "..Wwwmnckckckn..",
    ".WwwwmmngGgGgno.",
    ".Wwwomnncgcgcno.",
    ".Wwopnmnkckckno.",
    ".wwppnmokckckop.",
    ".wmonmnoKkKkKop.",
    ".mmmmmnoKkKkKop.",
    ".mmmmnnoXKXKXop.",
    "..mmnnoXXXXXXp..",
    "..mnnoo..oooop..",
    "...nop....oop...",
    "................",
    "................",
])
# the end hanging off the winding's foot, its copper bared; or run off toward a pole
CABLE_DRUM_END = {(11, 12): "c", (12, 12): "g", (11, 13): "k", (12, 13): "k", (13, 13): "g", (12, 14): "k", (13, 14): "c",
                  (14, 14): "J", (14, 15): "M"}
CABLE_DRUM_LEAD = {(12, 3): "g", (12, 2): "g", (13, 2): "c", (13, 1): "g", (14, 1): "c", (14, 0): "g", (15, 0): "c"}


def wire_coil(started=False):
    return itemkit.sprite(overlaid(CABLE_DRUM, CABLE_DRUM_LEAD if started else CABLE_DRUM_END), CABLE_DRUM_PALETTE)


# A Utility Pole's insulators: glazed white porcelain, as a power line's are (the vanilla white terracotta they wore read
# as flesh pink). Faces of a few pixels each, so laid out by what takes them: the tops (rows 0-3), glazed and catching
# the light, a glint at the upper left; the sheds' edges (row 4), the crown's (row 5) and the neck's in the sheds'
# shade (row 6), each lit at its left end; the undersides (rows 12-15) in shadow. (tools/gen_models.py's utility_pole.)
PORCELAIN = ((244, 242, 234), (214, 212, 204), (172, 170, 164), (120, 118, 114))
PORCELAIN_GLINT = (255, 255, 252)


def insulator():
    hi, mid, lo, dk = PORCELAIN
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 3, hi)
    for i in range(4):
        put(img, 3, i, mid)
        put(img, i, 3, mid)
    put(img, 3, 3, lo)
    put(img, 1, 1, PORCELAIN_GLINT)
    put(img, 0, 0, PORCELAIN_GLINT)
    hline(img, 0, 15, 4, mid)
    put(img, 0, 4, hi)
    put(img, 3, 4, lo)
    hline(img, 0, 15, 5, mid)
    put(img, 0, 5, hi)
    hline(img, 0, 15, 6, lo)
    put(img, 0, 6, mid)
    rect(img, 0, 7, 15, 11, mid)
    rect(img, 0, 12, 15, 15, dk)
    hline(img, 0, 15, 12, lo)
    return img


def pole_brace():
    """
    A Utility Pole's crossarm brace, a galvanised steel strap (tools/gen_models.py's utility_pole takes its columns):
    its lit edge (column 0, pale steel), its face (column 1, a step down) and its shaded edge (column 2), the rest of the
    sheet its face so the game's smaller mipmaps of it stay its colours. Grey steel against the timber from any side:
    the darkest machine steel it was drawn in read, seen with the crossarm end on, as a black scratch on the pole.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, PALE_DK)
    vline(img, 0, 0, 15, PALE)
    vline(img, 2, 0, 15, DARK_HI)
    return img


def utility_wire():
    """The insulated wire strung between poles, as client/WireRenderer draws it: a cord a pixel thick, a face of it to
    four columns - its top catching the sky, its sides, its underside - black, glossy along its top."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x0, colour in ((0, (66, 68, 78)), (4, (46, 47, 55)), (8, (30, 30, 36)), (12, (46, 47, 55))):
        rect(img, x0, 0, x0 + 3, 15, colour)
    vline(img, 1, 0, 15, (92, 95, 108))
    return img


# ---------------------------------------------------------------- gui


# the Chunk Loader's lower cabinet (rows 6..15), its chart's dark green and etched lines, the kept chunk lit, and its
# crystal smoky at rest and glowing while it keeps chunks (lit, mid, shaded, dark)
CHUNK_LOW = 6
CHART = ((34, 52, 46), (26, 40, 36))
CHART_LINE = (70, 96, 86)
KEPT_CELL = ((150, 236, 170), (96, 200, 128))
# at rest a smoky grey-green a few steps over the steel pedestal it stands on (a shade off it, the cage read as empty
# from a few blocks away), still far under its glow
CRYSTAL = ((118, 150, 152), (82, 112, 116), (58, 82, 88), (38, 54, 60))
CRYSTAL_LIT = ((214, 255, 236), (128, 240, 196), (72, 206, 164), (40, 150, 126))


# the brass porthole on the Chunk Loader's front, six across and five high round its middle, lit at its upper left
# (x, row, colour); in it, on the dark glass, the crystal its anchor keeps chunks with, a gem lit at its upper left
CHUNK_PORTHOLE = ((6, 9, BRASS_HI), (7, 9, BRASS_HI), (8, 9, BRASS_HI), (9, 9, BRASS), (5, 10, BRASS_HI), (5, 11, BRASS),
                  (5, 12, BRASS_LO), (10, 10, BRASS_LO), (10, 11, BRASS_DK), (10, 12, BRASS_DK), (6, 13, BRASS_LO),
                  (7, 13, BRASS_DK), (8, 13, BRASS_DK), (9, 13, BRASS_DK))
CHUNK_GEM = ((7, 10, CRYSTAL_LIT[1]), (8, 10, CRYSTAL_LIT[2]), (6, 11, CRYSTAL_LIT[2]), (7, 11, CRYSTAL_LIT[2]),
             (8, 11, CRYSTAL_LIT[3]), (9, 11, CRYSTAL[2]), (7, 12, CRYSTAL_LIT[3]), (8, 12, CRYSTAL[2]))


def chunk_front():
    """
    The Chunk Loader's front: one brass porthole in the middle of the panel onto its anchor's green crystal, a gem on the
    dark glass (CHUNK_PORTHOLE, CHUNK_GEM) - one round thing, unlike the other fronts' wide windows (a strip of its chart
    in one read as the Enchanter's and Quarry's windows with another picture). The lamp over it.
    """
    img = low_front(CHUNK_LOW)
    for x, y, c in CHUNK_PORTHOLE:
        put(img, x, y, c)
    rect(img, 6, 10, 9, 12, GLASS_DK)
    for x, y, c in CHUNK_GEM:
        put(img, x, y, c)
    return img


# the sight strip on its sides onto the crystal's glow (x, row, colour), its ramp: lit down its left, deeper to its right
# and foot, as a lit rod of it behind dark glass
CHUNK_STRIP = ((10, 9, CRYSTAL_LIT[1]), (10, 10, CRYSTAL_LIT[2]), (10, 11, CRYSTAL_LIT[2]), (10, 12, CRYSTAL_LIT[3]),
               (11, 9, CRYSTAL_LIT[2]), (11, 10, CRYSTAL_LIT[3]), (11, 11, CRYSTAL_LIT[3]), (11, 12, CRYSTAL[2]))
# while the crystal glows (chunk_glow): the gem's pixels, its facets lit from the upper left down to its deepest (a
# step under the lit crystal's ramp), and the strip's lit corner, glinting
CHUNK_GEM_GLOW = {(7, 10): CRYSTAL_LIT[0], (8, 10): CRYSTAL_LIT[1], (7, 11): CRYSTAL_LIT[1], (6, 11): CRYSTAL_LIT[2],
                  (8, 11): CRYSTAL_LIT[2], (9, 11): CRYSTAL_LIT[3], (7, 12): CRYSTAL_LIT[3], (8, 12): (22, 88, 74)}
CHUNK_STRIP_GLINT = (10, 9)
# and the porthole's dark glass round the gem (its corners) lit faintly by it: lit alone, the gem's eight pixels were a
# plus sign in the dark; in its faintly lit window, a gem
CHUNK_GLASS_GLOW = (28, 76, 66)
CHUNK_GLASS = ((6, 10), (9, 10), (6, 12), (9, 12))


def chunk_side(west=False):
    """
    Its sides: louvres for its anchor's coil, and a narrow sight strip cut into the panel (its edge in shadow along its
    top and left, lit along its sill and right) onto the green of its crystal (CHUNK_STRIP) - its own, not the Quarry's
    dial beside it in a row, nor the Auto Crafter's brass-framed glass. The strip stands at the back half of both sides:
    on the west side (its texture runs front to back the other way) it is drawn six columns over, the louvres beside it,
    so no front corner sets a strip beside the porthole's gem (lit at night, the two flanked the post as eyes).
    """
    img = blank()
    low_cabinet(img, CHUNK_LOW)
    dx = -6 if west else 0
    louvres(img, *((8, 12) if west else (3, 7)), (8, 10, 12))
    hline(img, 9 + dx, 12 + dx, 8, DARK_DK)           # the strip's edge
    vline(img, 9 + dx, 9, 12, DARK_DK)
    hline(img, 9 + dx, 12 + dx, 13, DARK_HI)
    vline(img, 12 + dx, 9, 12, DARK_HI)
    for x, y, c in CHUNK_STRIP:
        put(img, x + dx, y, c)
    return img


def chunk_back():
    """Its back: the sides' louvres carried across and no strip, so neither back corner pairs two strips."""
    img = blank()
    low_cabinet(img, CHUNK_LOW)
    louvres(img, 3, 12, (8, 10, 12))
    return img


def chunk_glow():
    """
    The crystal's glow through its windows while it keeps chunks, an overlay drawn glowing over its faces (saved as
    drawn, every other pixel clear): the porthole's gem where the front has it (CHUNK_GEM_GLOW) and the side's sight
    strip where the sides have it (CHUNK_STRIP, its lit corner glinting) - the two never share a pixel - so the windows
    light with the caged crystal (they stayed dark while it glowed, the v5 look). The gem's facets fall from a glint at
    its upper left to its deepest at its lower right, the porthole's glass round it faintly lit (CHUNK_GLASS_GLOW), so it
    reads as a gem in a lit window in the dark (lit evenly and alone, its eight pixels were a plus sign).
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x, y, c in CHUNK_STRIP:
        put(img, x, y, CRYSTAL_LIT[0] if (x, y) == CHUNK_STRIP_GLINT else CRYSTAL_LIT[3] if c == CRYSTAL[2] else c)
    for (x, y), c in CHUNK_GEM_GLOW.items():
        put(img, x, y, c)
    for x, y in CHUNK_GLASS:
        put(img, x, y, CHUNK_GLASS_GLOW)
    return img


def chunk_top():
    """Its lid: the frame round a dark plate, under the survey plate."""
    img = blank()
    plan_cabinet(img)
    return img


# the chunks round it that the survey plate shows kept (columns x0..x1, rows y0..y1 of its top), lit as the screen lights
# a kept one: the cell to its north and the one to its east (its own, the middle, is under the anchor's pedestal)
KEPT_CELLS = ((4, 1, 7, 2), (9, 4, 10, 7))


def chunk_plate():
    """
    The survey plate, laid out for tools/gen_models.py: its top (columns 0..11, rows 0..11) - a brass rim round a dark
    chart etched three by three, the rim's corners bolted. The anchor's pedestal stands on the middle chunk (columns and
    rows 3..8, its own, which it always keeps), so the eight round it show whole round the pedestal: a corner two across,
    an edge four by two, the etched lines' ends between them, two of them lit as kept ones. Its edge (columns 0..11, row
    13) - the brass rim, edge on.
    """
    img = blank()
    rect(img, 0, 0, 11, 11, CHART[1])
    hline(img, 0, 11, 0, BRASS_HI)
    vline(img, 0, 0, 11, BRASS_HI)
    hline(img, 1, 11, 11, BRASS_DK)
    vline(img, 11, 1, 11, BRASS_DK)
    for i in range(1, 11):                            # etched lines between the cells: 2, 4, 2 across
        for j in (3, 8):
            put(img, i, j, CHART_LINE)
            put(img, j, i, CHART_LINE)
    for x0, y0, x1, y1 in KEPT_CELLS:
        rect(img, x0, y0, x1, y1, KEPT_CELL[1])
        put(img, x0, y0, KEPT_CELL[0])
    put(img, 1, 1, CHART[0])
    for x, y in ((0, 0), (11, 0), (0, 11), (11, 11)):
        put(img, x, y, STUD_HI if x + y < 11 else STUD_LO)
    hline(img, 0, 11, 13, BRASS_LO)
    put(img, 0, 13, BRASS)
    return img


def chunk_cage():
    """
    The anchor's cage, laid out for tools/gen_models.py: the cap's top (columns 0..5, rows 0..5), brass lit from the
    upper left with a boss in its middle; a post (column 6, rows 0..2); the pedestal's top (columns 8..13, rows 0..5),
    dark steel; the cap's and the pedestal's edges (rows 6), the cap's underside (columns 0..5, rows 8..13).
    """
    img = blank()
    ramp = (BRASS_HI, BRASS, BRASS_LO, BRASS_DK)
    rect(img, 0, 0, 5, 5, BRASS)
    hline(img, 0, 5, 0, BRASS_HI)
    vline(img, 0, 0, 5, BRASS_HI)
    hline(img, 1, 5, 5, BRASS_DK)
    vline(img, 5, 1, 5, BRASS_DK)
    # the boss over the crystal, standing up off the cap: lit along its top over its face, its shadow cast under and
    # right of it, as the cap's own bevel is lit (a dark square with a lit pixel in a lit ring read as a G; a dark pixel
    # inside the boss, darker than its shadow, read as a hole)
    for x, y, c in ((2, 2, BRASS_HI), (3, 2, BRASS_HI), (2, 3, BRASS), (3, 3, BRASS),
                    (4, 3, BRASS_LO), (4, 4, BRASS_LO), (3, 4, BRASS_LO), (2, 4, BRASS_LO)):
        put(img, x, y, c)
    for y in range(3):                                # a post, lit down its left
        put(img, 6, y, ramp[min(3, y)])
    rect(img, 8, 0, 13, 5, DARK)                      # the pedestal: dark steel, its rim lit
    hline(img, 8, 13, 0, DARK_HI)
    vline(img, 8, 0, 5, DARK_HI)
    hline(img, 9, 13, 5, DARK_DK)
    vline(img, 13, 1, 5, DARK_DK)
    rect(img, 10, 2, 11, 3, BAR_SH)                   # the socket the crystal stands in
    hline(img, 0, 5, 6, BRASS_LO)
    hline(img, 8, 13, 6, DARK_LO)
    rect(img, 0, 8, 5, 13, BRASS_DK)
    return img


def chunk_crystal(lit):
    """The crystal, laid out for tools/gen_models.py: a side (columns 0..2, rows 0..2) and its top (columns 4..6), facets lit
    from the upper left; smoky dark at rest, glowing while it keeps chunks."""
    hi, mid, lo, dk = CRYSTAL_LIT if lit else CRYSTAL
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x0 in (0, 4):
        for x in range(3):
            for y in range(3):
                put(img, x0 + x, y, hi if x + y == 0 else mid if x + y < 3 else lo if x + y < 4 else dk)
        put(img, x0 + 1, 1, hi if lit else mid)       # a glint in its heart
    return img


# ---------------------------------------------------------------- the Quarry
# A lower cabinet (rows 6..15, QUARRY_LOW) with a drilling rig on its lid: on the front a window onto the strata it bores
# through - turf, earth, stone, deepslate - its auger's bit at the bottom of its bore, and the lamp; on its sides louvres
# for the drive and a depth gauge. The rig (tools/gen_models.py's quarry lays it out): dark steel uprights, a brass crosshead,
# a brass collar round the bore on the lid; the auger steel, its flights brass, turning while it digs.
QUARRY_LOW = 6
STRATA = ((96, 140, 64), (122, 88, 58), (104, 72, 48), (128, 128, 128), (104, 104, 108), (78, 78, 86), (58, 58, 66))
AUGER_FRAMES = 4
# the auger's shaft: a dark steel, a step under the rig's drawn steel, so its brass flights read as a screw winding round
# it and the brass sheave housing over it stands apart from it
AUGER_STEEL = ((126, 131, 140), (92, 96, 104), (66, 69, 76), (44, 46, 52))
# one face of the auger's square shaft across its four columns: lit along its leading edge, flat, its far edge a step down
AUGER_FACE = (AUGER_STEEL[0], AUGER_STEEL[1], AUGER_STEEL[1], AUGER_STEEL[2])


# the strata on the Quarry's front, column by column from row 10 down (an index into STRATA, None the open air of the
# pit): turf, earth, stone and deepslate a band a row, the same band at the same row in every column, so the beds run
# level across the cut. Left of the bore the pit's wall, the strata whole up to the turf; right of the stem a column of
# open dark down to the pit's floor (the deepest band, in the shadow at the drill's foot), so the drill stands alone
# rather than running on into the stone as a pipe's elbow; then the benches climbing a row a column to the turf at
# the cut's right edge, where the ground is. (The beds stepping down away from the bore put turf on every bench - three
# green patches at three heights scattered through the dark, a slope with a drill in it rather than a pit.)
QUARRY_BEDS = (0, 1, 3, 5)
QUARRY_COLUMNS = {4: QUARRY_BEDS, 7: (None, None, None, 6), 8: (None, None, 3, 5), 9: (None, 1, 3, 5), 10: QUARRY_BEDS,
                  11: QUARRY_BEDS}
# a pixel here and there of the next band down (x, row, band): a darker stone in the top bench
QUARRY_FLECKS = ((11, 12, 4),)


def quarry_front():
    """
    The Quarry's front: a cutaway across the panel onto the open pit it digs through the strata - turf, earth, stone,
    deepslate, a band a row - the bore at the pit's foot off to the left, against its wall, its drill stem in it, shadowed
    under the cut's lip and lit toward the bit at its foot, and to the right the benches climbing from the pit's floor a row at a time to the turf at the
    cut's right edge (QUARRY_COLUMNS). Cut into the dark panel with no frame, its edge bevelled as
    Nookworks' Printing Press's slot - lit along its top and down its left, in shadow down its right - and open at the
    foot, where the strata run on down behind the cabinet's dark rim. The lamp over it. (The bore in the middle with the
    same turf either side of it read as two green eyes and a nose; a brass frame round it was the window five fronts in
    a row wore; a bit two pixels wide, turned under the bore, made the stem a bright white J between two dark columns.)
    """
    img = low_front(QUARRY_LOW)
    hline(img, 3, 12, 9, DARK_HI)                     # the cut's bevelled edge, open at its foot
    vline(img, 3, 9, 13, DARK_HI)
    vline(img, 12, 10, 13, DARK_DK)
    for x, beds in QUARRY_COLUMNS.items():
        for i, band in enumerate(beds):
            put(img, x, 10 + i, BAR_SH if band is None else STRATA[band])
    for x, y, band in QUARRY_FLECKS:
        put(img, x, y, STRATA[band])
    vline(img, 5, 10, 12, BAR_SH)                     # the bore, its shadowed wall
    for y, c in ((10, PALE_DK), (11, PALE_LO), (12, PALE_LO)):
        put(img, 6, y, c)                             # the drill stem in it, in shadow under the cut's lip
    put(img, 6, 13, PALE)                             # its bit, lit, one pixel at the stem's foot
    put(img, 5, 13, STRATA[6])                        # the pit's floor running on under the bore
    return img


def quarry_side():
    """
    Its sides: louvres for the drive, and a gauge of the depth it has reached - a brass-railed strip down the panel
    (columns 10..12, rows 8..13), the front's beds in it a pixel each from turf at the top to deepslate at the foot, lit
    along its top and left rail, in shadow along its foot and right, and a pale pointer standing out on its left at the
    stone. (A round dial there, a white face with a dark pupil and a red needle, read as an eyeball.)
    """
    img = blank()
    low_cabinet(img, QUARRY_LOW)
    louvres(img, 3, 7, (8, 10, 12))
    hline(img, 10, 12, 8, BRASS_HI)
    vline(img, 10, 9, 12, BRASS)
    vline(img, 12, 9, 12, BRASS_DK)
    hline(img, 10, 12, 13, BRASS_DK)
    for y, band in zip(range(9, 13), QUARRY_BEDS):
        put(img, 11, y, STRATA[band])
    put(img, 9, 11, PALE_HI)                          # the pointer at the depth reached
    put(img, 9, 10, PALE_LO)
    return img


def quarry_back():
    """Its back: the sides' louvres for the drive, and no gauge - the side's is read from either side, and two at a back
    corner made a pair."""
    img = blank()
    low_cabinet(img, QUARRY_LOW)
    louvres(img, 3, 7, (8, 10, 12))
    return img


def quarry_top():
    """Its lid: the frame round a dark plate, under the collar and the rig."""
    img = blank()
    plan_cabinet(img)
    return img


def quarry_rig():
    """
    The rig, laid out for tools/gen_models.py: the headframe's crossbeam side (columns 0..13, rows 0..1), dark steel lit
    along its top, pale studs at its ends; its top (rows 2..5), lit from the upper left; its underside (rows 11..14), in
    shadow. An upright's side (columns 0..3, rows 6..9) and edge (columns 4..5), dark steel lit down its left with a bolt.
    The collar: its top (columns 8..15, rows 8..15), a brass ring bolted at its corners round the dark bore; its edge
    (columns 0..7, row 10).
    """
    img = blank()
    hline(img, 0, 13, 0, DARK_HI)
    hline(img, 0, 13, 1, DARK_LO)
    for x in (0, 13):
        put(img, x, 0, STUD_HI)
        put(img, x, 1, STUD_LO)
    rect(img, 0, 2, 13, 5, DARK)
    hline(img, 0, 13, 2, DARK_HI)
    hline(img, 0, 13, 5, DARK_LO)
    for x in (1, 12):
        put(img, x, 3, STUD)
    rect(img, 0, 11, 13, 14, DARK_DK)
    rect(img, 0, 6, 3, 9, DARK)                       # an upright's side
    vline(img, 0, 6, 9, DARK_HI)
    vline(img, 3, 6, 9, DARK_DK)
    hline(img, 0, 3, 9, DARK_LO)
    put(img, 1, 7, STUD_HI)
    rect(img, 4, 6, 5, 9, DARK_LO)                    # its edge
    vline(img, 4, 6, 9, DARK)
    rect(img, 8, 8, 15, 15, BRASS)                    # the collar's top: a ring round the bore
    hline(img, 8, 15, 8, BRASS_HI)
    vline(img, 8, 8, 15, BRASS_HI)
    hline(img, 9, 15, 15, BRASS_DK)
    vline(img, 15, 9, 15, BRASS_DK)
    rect(img, 10, 10, 13, 13, BAR_SH)
    hline(img, 10, 13, 10, DARK_DK)
    for x, y in ((9, 9), (14, 9), (9, 14), (14, 14)):
        put(img, x, y, STUD_HI if x + y < 23 else STUD_LO)
    hline(img, 0, 7, 10, BRASS_LO)                    # its edge
    put(img, 0, 10, BRASS)
    return img


def quarry_sheave():
    """
    The sheave housing at the head of the rig, clamping its crossbeam's two halves, laid out for tools/gen_models.py's
    quarry, a pixel wider at each end along the beam than the auger under it, so it overhangs it as a part of its own: a
    side (columns 0..5, rows 0..1) - a solid brass box lit along its top, its foot a shaded edge over the auger, the end
    of the sheave's axle dark at its middle, in the foot (a steel cap and a dark pixel there, over the auger's steel and
    as wide as it, read as one checkered column with it); its top (columns 0..5, rows 4..7) - brass lit from the upper left round a
    steel grease cap; its underside (columns 8..13, rows 4..7) - in shadow, dark where the auger comes up into it. Its own
    sheet: it once took the collar's corner off the rig's, a stud and the bore's edge, which showed on every face as a
    notch.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    hline(img, 0, 4, 0, BRASS_HI)                     # a side: a solid brass box over its shaded foot, its axle's end
    put(img, 5, 0, BRASS)
    hline(img, 0, 5, 1, BRASS_DK)
    hline(img, 2, 3, 1, BAR_SH)
    rect(img, 0, 4, 5, 7, BRASS)                      # its top
    hline(img, 0, 5, 4, BRASS_HI)
    vline(img, 0, 4, 7, BRASS_HI)
    hline(img, 1, 5, 7, BRASS_DK)
    vline(img, 5, 5, 7, BRASS_DK)
    for x, y, c in ((2, 5, STUD_HI), (3, 5, STUD), (2, 6, STUD_LO), (3, 6, STUD_DK)):
        put(img, x, y, c)
    rect(img, 8, 4, 13, 7, BRASS_DK)                  # its underside
    rect(img, 9, 4, 12, 7, BAR_SH)
    return img


def quarry_auger(frame=0):
    """
    The auger, laid out for tools/gen_models.py: its four sides (columns 0..3, 4..7, 8..11, 12..15, rows 0..2, as tall as
    the auger stands between the collar and the sheave housing, a pixel a pixel) - a steel shaft shaded as the square
    shaft it is (AUGER_FACE: lit along its leading edge, flat, its far edge a step down; the game's face light shades its
    sides apart), one brass flight a side winding down it a row a column, a lit pixel and a shaded one trailing it,
    running on from one side into the next as one band, so turning it {@code frame} steps winds it on; and the end of
    its bit (columns 0..3, rows 4..7), a steel ring round a brass point, which the item shows under it. (A flight two rows
    thick, on three rows, read as a checker and flickered; a dark brass underside under each flight pixel still made two
    diagonals on a face three rows tall, brass and brown, and read as a checker of brass, brown and steel; and each face
    shaded round, as a cylinder, put its darkest column at both its edges, meeting as a near-black seam at every corner,
    the steel left as two thin stripes - the one-pixel flight cut into brass dashes on it read as a dark checker.)
    """
    img = blank()
    for side in range(4):
        for x in range(4):
            col = side * 4 + x
            for y in range(3):
                k = (col + frame - y) % AUGER_FRAMES
                if k == 0:                            # the flight's lit leading pixel
                    c = BRASS_HI if x < 2 else BRASS
                elif k == 1:                          # and its trailing one, in its shadow
                    c = BRASS_LO
                else:
                    c = AUGER_FACE[x]
                put(img, col, y, c)
    rect(img, 0, 4, 3, 7, STUD_LO)
    hline(img, 0, 2, 4, STUD)
    vline(img, 0, 4, 6, STUD)
    hline(img, 1, 3, 7, STUD_DK)
    vline(img, 3, 5, 7, STUD_DK)
    for x, y, c in ((1, 5, BRASS_HI), (2, 5, BRASS), (1, 6, BRASS), (2, 6, BRASS_DK)):
        put(img, x, y, c)
    return img


def quarry_auger_turning():
    """The auger while it digs: its frames one under another, the flights winding round."""
    frames = Image.new("RGBA", (16, 16 * AUGER_FRAMES), (0, 0, 0, 0))
    for f in range(AUGER_FRAMES):
        frames.paste(quarry_auger(f), (0, 16 * f))
    return frames



# ---------------------------------------------------------------- the Block Breaker, the Block Placer, the Power Meter
# Nookworks' framed cabinet, whole (they work on the block before them, as a dispenser, so they stand any way round): the
# breaker's cutter head and the placer's lip set into the front's frame (tools/gen_models.py), the meter a smaller box
# between two terminals fitted as the batteries' (blue in, amber out) with a dark glass window its reading is lit in.
# The breaker is the one heavy, dangerous machine of the three, and wears what Nookworks gives its own (its Crusher,
# Compressor, Recycler): hazard stripes, a band of them round its front (and a motor on its back). Since they stand any
# way round, what is drawn on the breaker's sides keeps to their middle, clear of the band wherever it crosses them.
CARBIDE = ((150, 156, 168), (108, 113, 124), (74, 78, 88), (48, 51, 58))
# the placer's ram plate, standing in the recess of its mouth: Nookworks' pale steel, as its Compressor's press plate
# (x0, x1 of its square, on its own texture where the front's recess is: tools/gen_models.py's block_placer_ram), a
# brass bolt at its middle
RAM_PLATE = (5, 10)
CHUTE_DARK = (20, 20, 22)
# the blocks waiting in its magazine, glimpsed through the feed slot on its sides (x, row, colour): the top edges of a
# stone block and a dirt one side by side in the dark, one run darkening away from the light, muted (far under the ram
# plate's pale steel); with a gap between them, the two read as a pair of spots
PLACER_MAGAZINE = ((5, 9, (72, 72, 74)), (6, 9, (66, 66, 68)), (7, 9, (60, 60, 62)), (8, 9, (66, 50, 36)), (9, 9, (60, 45, 32)),
                   (10, 9, (54, 40, 29)))


def ring(img, cx, cy, r_out, r_in, ramp, inside=None):
    """A ring round ({@code cx}, {@code cy}), lit from the upper left; {@code inside} filling its middle if given."""
    hi, mid, lo, dk = ramp
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = (dx * dx + dy * dy) ** 0.5
            if r_in < d <= r_out:
                lean = dx + dy
                put(img, x, y, hi if lean < -2.5 else mid if lean < 1 else lo if lean < 3.5 else dk)
            elif d <= r_in and inside is not None:
                put(img, x, y, inside)


def breaker_front():
    """Its front: the cabinet's frame round a dark plate the cutter head is set in (modelled), the lamp under it."""
    img = blank()
    cabinet_elev(img, 0, 15)
    rect(img, 3, 3, 12, 12, DARK_DK)
    lamp(img, 11, 13)
    return img


def breaker_side():
    """Its sides: a grille for the cutter's motor in the middle of the panel, clear of the hazard band round its front."""
    img = blank()
    cabinet_elev(img, 0, 15)
    louvres(img, 5, 10, (5, 7, 9))
    return img


def access_plate(img, x0, y0, x1, y1):
    """A plain lid's one feature, an access plate bolted over it (as Nookworks' tops have one each, not a bare plate): lit
    along its top and left, in shadow along its foot and right, a stud at each corner."""
    rect(img, x0, y0, x1, y1, DARK)
    hline(img, x0, x1, y0, DARK_HI)
    vline(img, x0, y0, y1, DARK_HI)
    hline(img, x0 + 1, x1, y1, DARK_DK)
    vline(img, x1, y0 + 1, y1, DARK_DK)
    for x, y in ((x0 + 1, y0 + 1), (x1 - 1, y0 + 1), (x0 + 1, y1 - 1), (x1 - 1, y1 - 1)):
        put(img, x, y, STUD if x + y < x0 + y1 else STUD_LO)


def breaker_top():
    """Its lid and foot: an access plate over the drive, in the middle, clear of the hazard band crossing them."""
    img = blank()
    plan_cabinet(img)
    access_plate(img, 4, 5, 11, 10)
    return img


def breaker_back():
    """Its back: the frame round a panel set two pixels deep, in shadow, where the cutter's motor sits (modelled)."""
    img = blank()
    cabinet_elev(img, 0, 15, DARK_LO)
    return img


# the hazard band's dashes, in pixels along it
HAZARD_DASH = 3


def hazard_band():
    """
    The hazard band round the breaker's front, laid out for tools/gen_models.py's block_breaker: Nookworks' hazard
    stripes as its Crusher and Recycler wear them (its gen_machine_faces' HAZARD), straight dashes across the band, here
    HAZARD_DASH long, running along the texture's width (the model turns it to run along each side); diagonal stripes
    read as jagged yellow teeth, an idiom not its parent mod's.
    """
    img = blank()
    for y in range(16):
        for x in range(16):
            put(img, x, y, HAZARD[(x // HAZARD_DASH) % 2])
    return img


def breaker_motor():
    """
    The cutter's motor on the breaker's back, laid out for tools/gen_models.py's block_breaker: a brass band round it
    (columns and rows 0..11, its ring the band's face two pixels wide, of which the model shows a pixel and a half - a
    ring a pixel wide, seen from over a breaker pointing down, broke into dots - its middle hidden behind the motor), the
    motor's end (columns and rows 2..9) - a fan cowl, its slots across either side of a bearing cap on a steel strap -
    the motor's sides (columns 0..7): a solid brass lip along their outer edge (row 13), the pixel of them standing clear
    of the band - what a player standing over a breaker pointing down sees of them - over their fins (row 14), in the
    band; and the band's edge (row 15, and column 12 for its upright edges).
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 11, 1, BRASS_HI)                  # the band's ring, lit along its top and down its left
    rect(img, 0, 2, 1, 11, BRASS)
    rect(img, 10, 2, 11, 9, BRASS_LO)
    rect(img, 2, 10, 11, 11, BRASS_DK)
    rect(img, 2, 2, 9, 9, DARK)                       # the cowl, lit along its top and left
    hline(img, 2, 9, 2, DARK_HI)
    vline(img, 2, 2, 9, DARK_HI)
    hline(img, 3, 9, 9, DARK_DK)
    vline(img, 9, 3, 9, DARK_DK)
    for y in (3, 5, 7):                               # its slots, a lip lit under each
        for x in (3, 4, 7, 8):
            put(img, x, y, BAR_SH)
            put(img, x, y + 1, DARK_LO if y < 7 else DARK)
    for y in range(3, 9):                             # the strap the bearing hangs on, and its cap
        put(img, 5, y, DARK_HI)
        put(img, 6, y, DARK_LO)
    for x, y, c in ((5, 5, STUD_HI), (6, 5, STUD), (5, 6, STUD_LO), (6, 6, STUD_DK)):
        put(img, x, y, c)
    hline(img, 0, 7, 13, BRASS_HI)                    # its sides: the brass lip, the fins under it
    for x in range(8):
        put(img, x, 14, DARK_HI if x % 2 == 0 else DARK_DK)
    hline(img, 0, 10, 15, BRASS)                      # the band's edges, a pixel deep, so its brass draws as a line
    vline(img, 12, 0, 10, BRASS)
    return img


def breaker_head():
    """
    The cutter head, laid out for tools/gen_models.py's block_breaker: the collar plate (columns 0..8, rows 0..8), a
    brass ring bolted four times round the dark bore, and its edge (row 9); the steel boss (columns 10..15, rows 0..5),
    lit from the upper left round a dark hub, three flutes cut round the hub, each with its cutting edge catching the
    light, and its edge (row 6); a carbide tooth (columns 10..11, row 10), bright on its lit half - the dark teeth of the
    first draw read as specks on a pale button.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 8, 8, DARK_DK)
    ring(img, 4.5, 4.5, 4.5, 3.0, (BRASS_HI, BRASS, BRASS_LO, BRASS_DK))
    for x, y in ((4, 0), (0, 4), (8, 4), (4, 8)):
        put(img, x, y, BOLT if x + y < 8 else STUD_LO)
    hline(img, 0, 8, 9, BRASS_LO)
    for y in range(6):
        for x in range(10, 16):
            dx, dy = x - 12.5, y - 2.5
            lean = dx + dy
            put(img, x, y, PALE_HI if lean < -2 else PALE if lean < 0.5 else PALE_LO if lean < 3 else PALE_DK)
    rect(img, 12, 2, 13, 3, DARK_DK)
    put(img, 12, 2, DARK_LO)
    # the flutes, a pinwheel of three round the hub, each a row lower than the last going round (upper right, left,
    # foot): a dark cut, its edge lit beside it the way it turns; the cut at the foot a step darker, in the boss's
    # shadow. Four at the hub's corners put two level over the hub, a pair of eyes over a mouth
    for (gx, gy, cut), (ex, ey) in (((14, 1, PALE_DK), (14, 2)), ((10, 3, PALE_DK), (10, 2)), ((13, 5, STUD_DK), (12, 5))):
        put(img, gx, gy, cut)
        put(img, ex, ey, PALE_HI)
    hline(img, 10, 15, 6, PALE_DK)
    put(img, 10, 10, CARBIDE[0])
    put(img, 11, 10, CARBIDE[3])
    return img


def placer_front():
    """
    Its front: the cabinet's frame round its mouth (columns 4..11, rows 4..11, inside the dark steel bezel modelled round
    it): a dark recess, a guide rod down either side of it and the sleeve its ram's rod runs in at its middle, and the
    lamp under it. The ram's plate stands in the recess, a model of its own with its own face (placer_ram), which
    client/BlockPlacerRenderer strokes out for each block set: painted here too, a still copy of it showed in the recess
    behind the moving one.
    """
    img = blank()
    cabinet_elev(img, 0, 15)
    rect(img, 3, 3, 12, 12, DARK_LO)
    rect(img, 4, 4, 11, 11, BAR_SH)                   # the recess
    for x in (4, 11):                                 # the guide rods
        vline(img, x, 4, 11, DARK)
        put(img, x, 4, DARK_HI)
    for x, y, c in ((7, 7, DARK_HI), (8, 7, DARK), (7, 8, DARK), (8, 8, DARK_DK)):
        put(img, x, y, c)                             # the rod's sleeve
    lamp(img, 11, 13)
    return img


def placer_ram():
    """
    The ram's plate (columns and rows RAM_PLATE), the face of tools/gen_models.py's block_placer_ram, where the front's
    recess is: Nookworks' pale steel, as its Compressor's press plate - bevelled, lit along its top and left, in shadow
    along its foot and right, a brass bolt at its middle. A pusher, not an empty frame: a brass rim round a dark mouth
    read as a picture frame, and as the Storage Terminal's screen.
    """
    img = blank()
    p0, p1 = RAM_PLATE
    rect(img, p0, p0, p1, p1, PALE)                   # the plate
    hline(img, p0, p1, p0, PALE_HI)
    vline(img, p0, p0, p1, PALE_HI)
    hline(img, p0 + 1, p1, p1, PALE_DK)
    vline(img, p1, p0 + 1, p1, PALE_DK)
    hline(img, p0 + 2, p1 - 1, p1 - 1, PALE_LO)
    vline(img, p1 - 1, p0 + 2, p1 - 1, PALE_LO)
    for x, y, c in ((7, 7, BRASS_HI), (8, 7, BRASS), (7, 8, BRASS), (8, 8, BRASS_DK)):
        put(img, x, y, c)                             # its bolt
    return img


def placer_side():
    """
    Its sides and back: a hatch on hinges with the feed slot it is fed through in it, in a dark steel bezel as its
    mouth's (placer_lip: lit along its top and down its left, in shadow along its foot and right), the blocks waiting in
    its magazine a muted glimpse in the dark of the slot (PLACER_MAGAZINE). No brass and no pale steel: the ram plate on
    its front stays its one bright thing (a brass rim round the slot read as an empty picture frame, on the face most
    seen of a placer pointing up or down and on its icon).
    """
    img = blank()
    cabinet_elev(img, 0, 15)
    rect(img, 3, 3, 12, 12, DARK_LO)
    hline(img, 3, 12, 3, DARK_HI)
    vline(img, 3, 3, 12, DARK_HI)
    hline(img, 4, 12, 12, DARK_DK)
    vline(img, 12, 4, 12, DARK_DK)
    for y in (4, 11):
        rect(img, 3, y, 4, y, STUD_DK)
    hline(img, 4, 11, 6, DARK_HI)                     # the slot's bezel
    vline(img, 4, 6, 10, DARK_HI)
    hline(img, 5, 11, 10, DARK_DK)
    vline(img, 11, 7, 10, DARK_DK)
    rect(img, 5, 7, 10, 9, CHUTE_DARK)                # the slot
    for x, y, c in PLACER_MAGAZINE:
        put(img, x, y, c)
    return img


def placer_top():
    """Its lid and foot: an access plate bolted over the magazine."""
    img = blank()
    plan_cabinet(img)
    access_plate(img, 4, 4, 11, 11)
    return img


def placer_lip():
    """
    The bezel round its mouth, laid out for tools/gen_models.py's block_placer, in the cabinet's dark steel, lit from the
    upper left: its top bar (row 0), its bottom (row 1), its left side (column 10) and right (column 11). The ram plate's
    edges: its top (row 3), its foot (row 4), its left side (column 12) and right (column 13), Nookworks' pale steel.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    hline(img, 0, 9, 0, DARK_HI)
    hline(img, 0, 9, 1, DARK_DK)
    vline(img, 10, 0, 7, DARK)
    vline(img, 11, 0, 7, DARK_LO)
    for x in (1, 8):
        put(img, x, 0, STUD_LO)
        put(img, x, 1, STUD_DK)
    hline(img, 0, 5, 3, PALE_HI)
    hline(img, 0, 5, 4, PALE_DK)
    vline(img, 12, 0, 5, PALE)
    vline(img, 13, 0, 5, PALE_LO)
    return img


# the reading its item shows in its window: lit bars, the last one dim, over a baseline
METER_BARS = ((126, 220, 126), (58, 106, 58), (44, 60, 70))


def meter_side(reading=False):
    """
    Its four plain faces (columns and rows 2..13, the box's twelve pixels): dark steel bolted at its corners round a
    window of dark glass in a brass bezel (columns 4..11, rows 5..10), where its reading is lit (PowerMeterRenderer).
    With a reading, its item's: no renderer lights an item's window (left empty and black, it read as a dead screen), so
    a reading is drawn in it - five bars across, the last one dim, over a baseline, and no digit (a 0 read as nothing).
    """
    img = blank()
    rect(img, 2, 2, 13, 13, DARK)
    hline(img, 2, 13, 2, DARK_HI)
    vline(img, 2, 2, 13, DARK_HI)
    hline(img, 3, 13, 13, DARK_DK)
    vline(img, 13, 3, 13, DARK_DK)
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        put(img, x, y, STUD_LO)
    rect(img, 3, 4, 12, 11, BRASS_LO)
    hline(img, 3, 12, 4, BRASS)
    vline(img, 3, 4, 11, BRASS)
    rect(img, 4, 5, 11, 10, GLASS_DK)
    hline(img, 4, 11, 5, BAR_SH)
    put(img, 10, 6, GLASS)                          # the glass catching the light at its upper right
    put(img, 11, 6, GLASS)
    put(img, 11, 7, GLASS)
    if reading:
        lit, dim, base = METER_BARS
        for x in range(5, 10):
            vline(img, x, 7, 8, dim if x == 9 else lit)
        hline(img, 5, 9, 9, base)
    return img


def meter_end():
    """
    Either end of it, where a cable meets it (columns and rows 2..13, the box's twelve pixels): dark steel bolted at its
    corners as its windowed faces are. Its terminal is the batteries' own fitting, modelled on it (tools/gen_models.py's
    power_meter), so the two read as one family - a painted disc on a square slab read as a toy with notched corners.
    """
    img = blank()
    rect(img, 2, 2, 13, 13, DARK)
    hline(img, 2, 13, 2, DARK_HI)
    vline(img, 2, 2, 13, DARK_HI)
    hline(img, 3, 13, 13, DARK_DK)
    vline(img, 13, 3, 13, DARK_DK)
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        put(img, x, y, STUD_LO)
    return img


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


# ---------------------------------------------------------------- the Coordinate Transporter (a prototype, 2026-12-09)
# Its cabinet in Nookworks' machine grammar, the Item Warps' amethyst and ender violet in it; its exits a swirl of their
# mode's colour, drawn here frame by frame (no texkit finish: light, not metal), a bright square rim so a cable or pipe
# ending at one meets an edge, the face its mouth (its facing) a vortex into a dark eye.
WARP = ((206, 172, 244), (160, 112, 222), (112, 70, 172), (66, 36, 112))
WARP_EYE = (232, 220, 255)
EXIT_FRAMES = 16
EXIT_COLOURS = {"energy": (224, 83, 63), "liquid": (63, 143, 224), "block": (92, 196, 106), "dispenser": (232, 178, 58),
                "dropper": (166, 107, 224)}


def transporter_front():
    """Its front: a round warp lens in the full-height cabinet, a brass ring round a violet that brightens into its eye;
    the lamp under it at the right."""
    img = blank()
    cabinet_elev(img, 0, 15)
    cx, cy = 7.5, 7.0
    for y in range(1, 14):
        for x in range(2, 14):
            d = math.hypot(x - cx, y - cy)
            if d > 5.0:
                continue
            if d > 4.0:
                lit = (x - cx) + (y - cy)
                put(img, x, y, BRASS_HI if lit < -2 else BRASS if lit < 2 else BRASS_DK)
            elif d < 1.2:
                put(img, x, y, WARP_EYE)
            else:
                put(img, x, y, WARP[min(3, int(d) - 1)] if d >= 2 else WARP[0])
    lamp(img, 12, 13)
    return img


def transporter_side():
    """Its side: two brass-banded copper coils either side of a violet sight glass - the warp's windings."""
    img = blank()
    cabinet_elev(img, 0, 15)
    rect(img, 3, 3, 12, 12, DARK_DK)
    hline(img, 3, 12, 3, BAR_SH)
    hline(img, 3, 12, 12, DARK_HI)
    for x0 in (4, 9):
        for y in range(4, 12):
            c = COPPER if y % 2 else COPPER_DK
            put(img, x0, y, c)
            put(img, x0 + 2, y, c)
            put(img, x0 + 1, y, COPPER_HI if y % 2 else COPPER_LO)
        hline(img, x0, x0 + 2, 4, BRASS_HI)
        hline(img, x0, x0 + 2, 11, BRASS_DK)
    for y, c in ((5, WARP[0]), (6, WARP[0]), (7, WARP[1]), (8, WARP[1]), (9, WARP[2]), (10, WARP[2])):
        put(img, 7, y, c)
        put(img, 8, y, c)
    return img


def transporter_top():
    """Its lid: an amethyst-violet diamond in a brass mount, as the Item Warps' tops have theirs."""
    img = blank()
    plan_cabinet(img)
    for y in range(3, 13):
        for x in range(3, 13):
            d = abs(x - 7.5) + abs(y - 7.5)
            if d <= 5.0:
                put(img, x, y, BRASS_LO if d > 4.0 else WARP[0] if x + y < 14 else WARP[1] if d < 2.5 else WARP[2])
    put(img, 7, 7, WARP_EYE)
    return img


def exit_frames(colour, mouth):
    """
    A transporter exit's outer veil, {@link EXIT_FRAMES} frames down one strip: a mist of {@code colour} wound into two
    slow arms, its light a little stronger at the cell's edges (only a faint rim, the user's word 2026-12-09: a crisp
    frame read as a glass box); its mouth (its facing) wound tight, bright, round a dark eye. Two arms, not three or four: a pinwheel of
    three or four at this size reads as a sign.
    """
    strip = Image.new("RGBA", (16, 16 * EXIT_FRAMES))
    r0, g0, b0 = colour
    for f in range(EXIT_FRAMES):
        turn = 2 * math.pi * f / EXIT_FRAMES
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                r = math.hypot(dx, dy) / 7.5
                angle = math.atan2(dy, dx)
                edge = min(x, 15 - x, y, 15 - y)
                glow = max(0.0, 1.0 - edge / 2.5) ** 2
                if mouth:
                    arms = 0.5 + 0.5 * math.sin(2 * angle + 9.0 * math.log(0.2 + r) - turn)
                    if r < 0.3:
                        eye = r / 0.3
                        pix = tuple(int(c * (0.05 + 0.3 * eye * eye)) for c in colour)
                        strip.putpixel((x, 16 * f + y), pix + (250,))
                        continue
                    light = 0.6 + 0.8 * arms + 0.12 * glow
                    alpha = 110 + 120 * arms * max(0.0, 1.2 - r) + 35 * glow
                else:
                    arms = 0.5 + 0.5 * math.sin(2 * angle + 4.0 * math.log(0.2 + r) + turn * 0.5)
                    wisp = 0.5 + 0.5 * math.sin(3 * angle - 5.0 * r - turn + 0.7)
                    mist = 0.65 * arms + 0.35 * wisp
                    light = 0.65 + 0.55 * mist + 0.15 * glow
                    alpha = 55 + 75 * mist + 40 * glow
                pix = tuple(max(0, min(255, int(c * light + 15 * glow))) for c in colour)
                strip.putpixel((x, 16 * f + y), pix + (max(0, min(255, int(alpha))),))
    return strip


def exit_swirl(colour):
    """The swirl inside an exit's veil, turning the other way: two bright arms round a darkening middle, fading out
    before its edges - seen through the veil from any side, the depth of the hole."""
    strip = Image.new("RGBA", (16, 16 * EXIT_FRAMES))
    for f in range(EXIT_FRAMES):
        turn = 2 * math.pi * f / EXIT_FRAMES
        for y in range(16):
            for x in range(16):
                r = math.hypot(x - 7.5, y - 7.5) / 7.5
                if r > 1.0:
                    strip.putpixel((x, 16 * f + y), (0, 0, 0, 0))
                    continue
                angle = math.atan2(y - 7.5, x - 7.5)
                arms = 0.5 + 0.5 * math.sin(2 * angle - 7.0 * math.log(0.2 + r) + turn)
                fade = 1.0 - r ** 3
                light = (0.35 + 1.0 * arms) * (0.45 + 0.55 * r)
                pix = tuple(max(0, min(255, int(c * light + 40 * arms * r))) for c in colour)
                strip.putpixel((x, 16 * f + y), pix + (int((60 + 190 * arms) * fade),))
    return strip


def exit_core(colour):
    """The dark core in an exit, seen through its swirl: a deep, mode-tinted dark disc, a hole in the air from any side."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5) / 7.5
            if r > 1.0:
                img.putpixel((x, y), (0, 0, 0, 0))
                continue
            pix = tuple(int(c * (0.04 + 0.16 * r * r)) for c in colour)
            img.putpixel((x, y), pix + (int(250 * (1.0 - r ** 4)),))
    return img


def transporter_textures():
    save(transporter_front(), BLOCK, "coordinate_transporter_front", 561, keep=FRONT_KEEP + WARP + (WARP_EYE,), tuning=FRONT_SOFT)
    save(transporter_side(), BLOCK, "coordinate_transporter_side", 562, keep=WARP + (COPPER, COPPER_DK, COPPER_HI, COPPER_LO), tuning=FRONT_SOFT)
    save(transporter_top(), BLOCK, "coordinate_transporter_top", 563, keep=WARP + (WARP_EYE,), tuning=FRONT_SOFT)
    for mode, colour in EXIT_COLOURS.items():
        for mouth in (False, True):
            name = f"transporter_exit_{mode}" + ("_mouth" if mouth else "")
            exit_frames(colour, mouth).save(BLOCK / f"{name}.png")
            (BLOCK / f"{name}.png.mcmeta").write_bytes(b'{\n  "animation": {\n    "frametime": 2\n  }\n}\n')
        exit_core(colour).save(BLOCK / f"transporter_exit_{mode}_core.png")
        exit_swirl(colour).save(BLOCK / f"transporter_exit_{mode}_swirl.png")
        (BLOCK / f"transporter_exit_{mode}_swirl.png.mcmeta").write_bytes(b'{\n  "animation": {\n    "frametime": 2\n  }\n}\n')


# ---------------------------------------------------------------- the Bulkhead Node and Plasma Bulkhead (2026-12-10)
# The node: its frame six pixels a side (the user, 2026-12-11: 「ノードはコンジットサイズにして」, then a prong along each way
# added, tools/gen_models.py's node_parts: 「コレはbがカッコいいかな」), Hardened Steel round a window of Fine Glass on every face, a Diamond Electrode's core four pixels a side seen a pixel
# behind it - dark while the node fills, dim once full, bright while it is on. Drawn in the middle of each sheet, where
# the model takes them (uv 5..11 and 6..10), a pixel of the sheet a pixel of the block. The plasma: a membrane a pixel
# thin through the nodes' middles (「バリアは薄く（1ピクセルとか）」), a wired glass of light (the user, 2026-12-10: 「光の壁
# だけどなんか堅そうに見える工夫が欲しい」): wires every half block, so a face's edge - through its nodes' middles - is
# always a wire, a faint fill between; a soft brightening sweeps across, slowly.
HARDENED_FRAME = ((18, 20, 26), (34, 38, 48), (56, 62, 74), (80, 88, 102), (110, 118, 132), (144, 152, 166))
# The membrane's colours: blue, as the user's picture (2026-12-11: 「試しにこんな感じで作ってみて」, then, shown it beside
# a warm one: 「青のほうがバリアっぽいね」 - a clear amber over the sky read grey, its gold rim a wooden frame). The
# membrane's fill, its streaks and its rim; the ripple a strike sends (its square rings, the bright point where it
# struck, the haze it leaves - violet, a hue apart from the wall, as the picture's); the glints on the wall; and the
# node's glow - a dark cell while it fills, brighter once full, brightest on.
BULKHEAD = {
    "fill": (92, 172, 255), "streak": (150, 232, 255), "rim": (112, 224, 255), "glint": (214, 250, 255),
    "ring": (200, 162, 255), "point": (246, 240, 255), "haze": (112, 70, 236),
    "cores": {"dark": ((18, 28, 38), (26, 40, 54), (34, 54, 72)),
              "dim": ((30, 86, 124), (52, 136, 186), (104, 196, 238)),
              "lit": ((64, 172, 232), (136, 226, 255), (228, 250, 255))},
}
NODE_CORES = BULKHEAD["cores"]
# the membrane's six panel textures (tools/gen_models.py's PLASMA_TINTS: each panel, a quarter of a block, one of them,
# chosen by its place): one colour, clear - the land behind it plain to see - each its own grain and its own breaks in
# the streaks, so no two blocks repeat; the streaks the same in all, so they run on unbroken block to block
PLASMA_TINTS = tuple(range(6))
PLASMA_FILL = 56
PLASMA_FRAMES = 16


def node_frame():
    """A face of the node, six pixels square in the middle of the sheet: a hardened steel rim a pixel wide - lit along
    its top and left, in shadow along its bottom and right, studs at its corners - round fine glass, nearly clear, a
    glint at its top left."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    h = HARDENED_FRAME
    for y in range(5, 11):
        for x in range(5, 11):
            if x in (5, 10) and y in (5, 10):
                c = STUD_HI if (x, y) == (5, 5) else h[4] if x == 5 or y == 5 else h[2]
            elif y == 5 or x == 5:
                c = h[4] if y == 5 else h[3]
            elif y == 10 or x == 10:
                c = h[1] if y == 10 else h[2]
            else:
                img.putpixel((x, y), (*GLASS_HI, 120) if (x, y) == (6, 6) else (*GLASS_HI, 30))
                continue
            img.putpixel((x, y), (*c, 255))
    return img


def node_core(tone):
    """The electrode's core, four pixels square in the middle of the sheet: its middle two the brightest, its rim the
    darkest, a facet's glint at the top left."""
    edge, body, heart = NODE_CORES[tone]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(6, 10):
        for x in range(6, 10):
            inner = x in (7, 8) and y in (7, 8)
            c = heart if inner else body if (x, y) == (6, 6) or (x + y) % 2 == 1 else edge
            img.putpixel((x, y), (*c, 255))
    return img


def node_steel():
    """The node's armour, for the shapes on trial (the user, 2026-12-11: 「ノードももう少し立体感的な形を足して…何通り
    か試作を作って見せて」): Hardened Steel, dark, a fine grain of its shades and a rivet here and there - even, so any
    part of it does for a face of any size the model takes it to."""
    h = HARDENED_FRAME
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            k = _hash(x, y, 31) % 9
            c = h[1] if k == 0 else h[3] if k in (1, 2) else h[2]
            if (x % 8, y % 8) == (2, 2):
                c = h[5]
            elif (x % 8, y % 8) == (3, 3):
                c = h[1]
            img.putpixel((x, y), (*c, 255))
    return img


def node_glow(tone):
    """The node's light for the shapes on trial, as its core's tone: brightest at the sheet's middle, where a seam or
    a pip through the middle takes it, its body colour toward the edges."""
    edge, body, heart = NODE_CORES[tone]
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            t = max(0.0, 1.0 - max(abs(x + 0.5 - 8), abs(y + 0.5 - 8)) / 8)
            c = tuple(int(body[i] + (heart[i] - body[i]) * t * t) for i in range(3))
            img.putpixel((x, y), (*c, 255))
    return img


def _hash(*values):
    """A small, steady hash of whole numbers: the same pixel, the same answer, every run."""
    h = 2166136261
    for v in values:
        h = ((h ^ (v & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 13
    return (h * 1274126177) & 0xFFFFFFFF


def plasma_frames(tint):
    """One of the membrane's panel textures, {@link PLASMA_FRAMES} frames down a strip (the user's picture, 2026-12-11:
    a clear wall of light, a fine grain to it, bright pixel streaks slanting across it; then 「斜めの線が流れているような
    アニメーションか付いててもいいかもね」): a clear fill with a grain of its own and faint broad bands; across it, a pixel
    stair two pixels wide every sixteen along the diagonal - here and there broken - and a fainter one between, moving
    on a pixel each frame, light running along them as they go; now and then a pixel glinting. The streaks' places alike
    in every panel texture and seamless block to block, so they run on across the whole wall."""
    fill, streak = BULKHEAD["fill"], BULKHEAD["streak"]
    flare = tuple(min(255, int(c + (255 - c) * 0.6)) for c in streak)
    strip = Image.new("RGBA", (16, 16 * PLASMA_FRAMES))
    for f in range(PLASMA_FRAMES):
        for y in range(16):
            for x in range(16):
                d = (x + y + f) % 16
                line = (x + y + f) // 16
                grain = _hash(tint, x, y) % 13 - 6
                band = 0.5 + 0.5 * math.cos(2 * math.pi * (d - 11) / 16)
                # the light running along a streak: brightest where this wave's crest is, moving two pixels a frame
                run = (0.5 + 0.5 * math.cos(2 * math.pi * (x - y - 2 * f) / 16)) ** 3
                colour, alpha = fill, PLASMA_FILL + grain + 16 * band ** 4
                if d in (0, 1) and _hash(tint, x - y + f, line, 1) % 7 != 0:
                    colour = tuple(int(s + (l - s) * run) for s, l in zip(streak, flare))
                    alpha = 132 + 80 * run + (_hash(tint, x, y, 2) % 20)
                elif d == 7 and _hash(tint, x - y + f, line, 3) % 3 != 0:
                    colour, alpha = streak, 84 + 50 * run
                elif _hash(tint, x, y, f // 4, 4) % 151 == 0:
                    colour, alpha = streak, 210
                strip.putpixel((x, 16 * f + y), colour + (max(0, min(255, int(alpha))),))
    return strip


def plasma_rim():
    """The edge of a membrane (the user's picture: the wall's edge drawn in light; then 「バリアの枠がくっきりしすぎてて
    気になる…少し薄くするか、テクスチャを複雑にしてみてはどうか」 - of the edge): a pixel wide where the model takes
    it, a faint line of the streaks' light, and along it short dashes of brighter light running on, two pixels a frame,
    a grain of brighter and fainter pixels between - an edge the light runs along, not a frame drawn round it."""
    strip = Image.new("RGBA", (16, 16 * 8))
    base = tuple(int(c * 0.5 + s * 0.5) for c, s in zip(BULKHEAD["rim"], BULKHEAD["streak"]))
    dash = tuple(min(255, int(c + (255 - c) * 0.45)) for c in BULKHEAD["rim"])
    for f in range(8):
        for y in range(16):
            for x in range(16):
                grain = _hash(x, y, 5) % 31 - 15
                k = (x + y - 2 * f) % 8
                if k in (0, 1):
                    colour, alpha = dash, 196 - 30 * k + grain
                elif k == 2:
                    colour, alpha = base, 128 + grain
                else:
                    colour, alpha = base, 84 + grain
                strip.putpixel((x, 16 * f + y), colour + (max(0, min(255, int(alpha))),))
    return strip


def ripple_textures():
    """The ripple a strike sends across the membrane (client.BulkheadRippleParticle; the user's picture, 2026-12-11:
    square rings a pixel thin spreading out from where it struck, a bright point there, a haze left behind, a hue apart
    from the wall): the rings' pixels, the point's and the haze's, each one colour (the particle sets how strong, the
    haze's grain with it)."""
    ring = Image.new("RGBA", (4, 4), BULKHEAD["ring"] + (255,))
    point = Image.new("RGBA", (4, 4), BULKHEAD["point"] + (255,))
    haze = Image.new("RGBA", (2, 2), BULKHEAD["haze"] + (255,))
    glint = Image.new("RGBA", (3, 3), (0, 0, 0, 0))
    for x, y in ((1, 0), (0, 1), (1, 1), (2, 1), (1, 2)):
        glint.putpixel((x, y), BULKHEAD["glint"] + (255 if (x, y) == (1, 1) else 150,))
    return {"bulkhead_ripple_ring": ring, "bulkhead_ripple_point": point, "bulkhead_ripple_haze": haze, "bulkhead_glint": glint}


def bulkhead_textures():
    PARTICLE.mkdir(parents=True, exist_ok=True)
    (PARTICLE / "bulkhead_ripple.png").unlink(missing_ok=True)
    for name, img in ripple_textures().items():
        img.save(PARTICLE / f"{name}.png")
    save_exact(node_frame(), BLOCK, "bulkhead_node_frame")
    for tone in NODE_CORES:
        save_exact(node_core(tone), BLOCK, f"bulkhead_node_core_{tone}")
        save_exact(node_glow(tone), BLOCK, f"bulkhead_node_glow_{tone}")
    save_exact(node_steel(), BLOCK, "bulkhead_node_steel")
    for tint in PLASMA_TINTS:
        plasma_frames(tint).save(BLOCK / f"plasma_bulkhead_{tint}.png")
        (BLOCK / f"plasma_bulkhead_{tint}.png.mcmeta").write_bytes(b'{\n  "animation": {\n    "frametime": 2\n  }\n}\n')
    plasma_rim().save(BLOCK / "plasma_bulkhead_rim.png")
    (BLOCK / "plasma_bulkhead_rim.png.mcmeta").write_bytes(b'{\n  "animation": {\n    "frametime": 2\n  }\n}\n')


def main():
    save_exact(pipe(), BLOCK, "long_hopper_pipe")
    save_exact(fitting(), BLOCK, "long_hopper_fitting")
    save(collar(), BLOCK, "long_hopper_collar", 402, keep=(BOLT, BOLT_DK))
    save(bore(), BLOCK, "long_hopper_bore", 407, keep=(BORE, BORE_RIM))
    save(intake_rim(), BLOCK, "long_hopper_intake_rim", 403, keep=(DARK_HI,))
    save(intake_top(), BLOCK, "long_hopper_intake_top", 404)
    # the funnel's steps and bowl kept as drawn: texkit's darker specks on dark steel read as holes
    save(intake_body(), BLOCK, "long_hopper_intake_body", 408, keep=(DARK, INTAKE_SHADE, DARK_LO), tuning=QUIET)
    save_exact(intake_inside(), BLOCK, "long_hopper_intake_inside")
    save_exact(intake_floor(), BLOCK, "long_hopper_intake_floor")
    save_exact(spout(), BLOCK, "long_hopper_spout")
    for name, ramp, sheen in (("none", VERDIGRIS, None), ("gold", GOLD4, None), ("diamond", DIAMOND4, None),
                              ("netherite", NETHERITE_BAND, None), ("velarium", VELARIUM4, VELARIUM_SHEEN)):
        save(band(ramp, sheen), BLOCK, f"long_hopper_band_{name}", 410 + len(name))
    save_exact(outlet_lip(), BLOCK, "long_hopper_outlet")
    save_exact(outlet_flap(), BLOCK, "long_hopper_outlet_flap")

    # the plain lids (the frame round a dark plate, under what stands on them) finished quietly: texkit's light patches on
    # a plain dark plate read as dirt, seen from above along a row of machines. The lower cabinets' lids (and the
    # Feeder's trough, its floor and its walls' insides, bare when it is empty) with no single-pixel grain at all
    # (FRONT_SOFT, flat inside the frame): even QUIET's few lone specks, just before a part standing on the lid - the
    # Extractor's lectern, the Carver's turntable - read as dirt or a hole. Their fronts, sides and backs the same:
    # texkit's specks on the plain panel beside a lamp or a window read as dirt, and its darker breaks in a louvre's lit
    # lip as a dented or missing slat
    save(sifter_front(), BLOCK, "electric_sifter_front", 430, keep=FRONT_KEEP + (CHUTE_BACK, DARK_HI, DARK_DK, PALE_HI, PALE, PALE_LO, PALE_DK),
         tuning=FRONT_SOFT)
    save_exact(sifter_fines(), BLOCK, "electric_sifter_front_fines")
    save(sifter_side(), BLOCK, "electric_sifter_side", 431, keep=(MESH_GAP, COPPER_HI, COPPER, COPPER_LO, COPPER_DK, PALE_LO, PALE_DK),
         tuning=FRONT_SOFT)
    save(sifter_top(), BLOCK, "electric_sifter_top", 432, tuning=FRONT_SOFT)
    # the tray's brass kept as drawn, as the fronts' is: texkit's grain left dark flecks on the rim and wires that read as
    # dirt, and fell differently once a heap was in it, so the rim changed the moment a block went in
    save(sifter_tray(), BLOCK, "electric_sifter_tray", 437, keep=FRONT_KEEP + (MESH_HOLE,))
    for heap, ramp in HEAPS.items():
        save(sifter_tray(heap), BLOCK, f"electric_sifter_tray_{heap}", 437, keep=FRONT_KEEP + (MESH_HOLE,) + ramp)
    save(fishing_front(), BLOCK, "fishing_machine_front", 433, keep=FRONT_KEEP + WATER + COD + (COD_EYE, DEEP_WATER, GLASS, GLASS_HI),
         tuning=FRONT_SOFT)
    save(fishing_side(), BLOCK, "fishing_machine_side", 434, keep=FRONT_KEEP + (LINE, LINE_LO, LINE_DK), tuning=FRONT_SOFT)
    save(fishing_back(), BLOCK, "fishing_machine_back", 438, keep=FRONT_KEEP + (LINE, LINE_LO, LINE_DK), tuning=FRONT_SOFT)
    save(fishing_top(), BLOCK, "fishing_machine_top", 435, tuning=FRONT_SOFT)
    save_exact(fishing_spool(), BLOCK, "fishing_machine_spool")
    for lit in (False, True):
        save(brewer_front(lit), BLOCK, "auto_brewer_front" + ("_lit" if lit else ""), 440,
             keep=FRONT_KEEP + COIL_COLD + (FIRE[0], FIRE[1], GLASS_DK, GLASS, GLASS_HI, BAR_SH, CHAMBER_WARM, CORK[0], CORK[1])
             + BOTTLE_GLASS + (BOTTLE_GLASS_DK,), tuning=FRONT_SOFT)
    save(brewer_side(), BLOCK, "auto_brewer_side", 446, keep=(GLASS_DK, GLASS, GLASS_HI), tuning=FRONT_SOFT)
    save(brewer_top(), BLOCK, "auto_brewer_top", 441, tuning=FRONT_SOFT)
    save_exact(brewer_bottles(), BLOCK, "auto_brewer_bottles")
    save_exact(brewer_stand(), BLOCK, "auto_brewer_stand")
    save(enchanter_front(), BLOCK, "enchanter_front", 442, keep=FRONT_KEEP + XP + (GLASS_DK, GLASS), tuning=FRONT_SOFT)
    save(enchanter_side(), BLOCK, "enchanter_side", 448, keep=SPINES, tuning=FRONT_SOFT)
    save(enchanter_top(), BLOCK, "enchanter_top", 506, keep=LAPIS + XP, tuning=FRONT_SOFT)
    save(enchanter_book(), BLOCK, "enchanter_book", 449, keep=PAGE + (INK, GLINT))
    save(extractor_front(), BLOCK, "enchantment_extractor_front", 452, keep=FRONT_KEEP + LEATHER + PAGE + XP + (EXTRACTOR_NICHE, DARK_DK, GLASS_DK, GLASS),
         tuning=QUIET)
    # the wheel's stone kept as drawn: texkit's patches mottled its rings into a rock (and its panel flat, as the rest)
    save(extractor_side(), BLOCK, "enchantment_extractor_side", 453, keep=STONE + (BRASS_HI, BRASS, BRASS_LO, BRASS_DK),
         tuning=FRONT_SOFT)
    # the plain backs finished in soft patches with no single-pixel grain: texkit's specks alone on a plain panel read as
    # marks on it (two in a line, an exclamation mark)
    save(extractor_back(), BLOCK, "enchantment_extractor_back", 455, keep=(DARK_HI,), tuning=FRONT_SOFT)
    save(extractor_top(), BLOCK, "enchantment_extractor_top", 454, keep=XP, tuning=FRONT_SOFT)
    save_exact(extractor_parts(), BLOCK, "enchantment_extractor_parts")
    save(feeder_feed(), BLOCK, "feeder_feed", 450, keep=FEED + FEED_SEED + (FEED_HUSK,), tile=True)
    save(feeder_trough_floor(), BLOCK, "feeder_trough_floor", 451, tuning=FRONT_SOFT)   # flat: see feeder_trough's
    save(drawer_front(), BLOCK, "wire_drawer_front", 480, keep=FRONT_KEEP + (COPPER_HI, COPPER, COPPER_LO, COPPER_DK, PALE, PALE_DK),
         tuning=FRONT_SOFT)
    save(drawer_side(), BLOCK, "wire_drawer_side", 481, keep=SOAP, tuning=FRONT_SOFT)
    save(drawer_top(), BLOCK, "wire_drawer_top", 482, tuning=FRONT_SOFT)
    save_exact(drawer_die(), BLOCK, "wire_drawer_die")
    save(carver_front(), BLOCK, "pumpkin_carver_front", 490, keep=FRONT_KEEP + CARVER_SEED + CARVER_FLESH + CARVER_CHUTE_DIM,
         tuning=FRONT_SOFT)
    save(carver_front(lit=True), BLOCK, "pumpkin_carver_front_lit", 490, keep=FRONT_KEEP + CARVER_SEED + CARVER_FLESH + CHUTE_LIT,
         tuning=FRONT_SOFT)
    save(carver_side(), BLOCK, "pumpkin_carver_side", 491, tuning=FRONT_SOFT)
    save(carver_top(), BLOCK, "pumpkin_carver_top", 492, tuning=FRONT_SOFT)
    save_exact(carver_table(), BLOCK, "pumpkin_carver_table")
    save_exact(carver_steel(), BLOCK, "pumpkin_carver_steel")
    for wound in WOUND:
        save_exact(drawer_capstan(wound), BLOCK, f"wire_drawer_capstan_{wound}")
        if wound != "bare":
            save_exact(drawer_capstan_turning(wound), BLOCK, f"wire_drawer_capstan_{wound}_turning")
            (BLOCK / f"wire_drawer_capstan_{wound}_turning.png.mcmeta").write_bytes(b'{"animation": {"frametime": 2}}\n')
    save_exact(wire_spool(WOUND["copper"]), ITEM, "copper_wire")
    save_exact(wire_spool(WOUND["iron"]), ITEM, "iron_wire")
    save(crafter_front(), BLOCK, "auto_crafter_front", 486, keep=FRONT_KEEP, tuning=FRONT_SOFT)
    save(crafter_side(), BLOCK, "auto_crafter_side", 487, keep=(PALE, PALE_LO, GLASS, GLASS_DK), tuning=FRONT_SOFT)
    save(crafter_top(), BLOCK, "auto_crafter_top", 488, tuning=FRONT_SOFT)
    save_exact(crafter_plate(), BLOCK, "auto_crafter_plate")
    save_exact(crafter_arm(), BLOCK, "auto_crafter_arm")
    save_exact(crafter_ram(), BLOCK, "auto_crafter_ram")
    # the Chunk Loader's front and sides finished with no single-pixel grain, as its back is: texkit's light patches
    # round the porthole read as a smudge over its glass, and its specks on the sides' plain plate as dirt
    save(chunk_front(), BLOCK, "chunk_loader_front", 520, keep=FRONT_KEEP + CRYSTAL_LIT + CRYSTAL + (GLASS_DK,),
         tuning=FRONT_SOFT)
    save(chunk_side(), BLOCK, "chunk_loader_side", 521, keep=(DARK_HI, DARK_DK) + CRYSTAL_LIT + CRYSTAL, tuning=FRONT_SOFT)
    save(chunk_side(west=True), BLOCK, "chunk_loader_side_west", 521, keep=(DARK_HI, DARK_DK) + CRYSTAL_LIT + CRYSTAL,
         tuning=FRONT_SOFT)
    save(chunk_back(), BLOCK, "chunk_loader_back", 522, keep=(DARK_HI,), tuning=FRONT_SOFT)
    save_exact(chunk_glow(), BLOCK, "chunk_loader_glow")
    save(chunk_top(), BLOCK, "chunk_loader_top", 522, tuning=QUIET)
    save_exact(chunk_plate(), BLOCK, "chunk_loader_plate")
    save_exact(chunk_cage(), BLOCK, "chunk_loader_cage")
    save_exact(chunk_crystal(False), BLOCK, "chunk_loader_crystal")
    save_exact(chunk_crystal(True), BLOCK, "chunk_loader_crystal_lit")
    save(quarry_front(), BLOCK, "quarry_front", 530, keep=FRONT_KEEP + (BAR_SH, DARK_HI, DARK_DK, PALE_HI, PALE, PALE_LO, PALE_DK) + STRATA,
         tuning=FRONT_SOFT)
    # its sides and lid finished as its front and back are, with no single-pixel grain: a speck on the lid beside the
    # collar, or on the side's plate by the gauge, read as dirt
    save(quarry_side(), BLOCK, "quarry_side", 531, keep=FRONT_KEEP + (PALE_HI, PALE_LO) + STRATA, tuning=FRONT_SOFT)
    save(quarry_back(), BLOCK, "quarry_back", 533, keep=(DARK_HI,), tuning=FRONT_SOFT)
    save(quarry_top(), BLOCK, "quarry_top", 532, tuning=FRONT_SOFT)
    save_exact(quarry_rig(), BLOCK, "quarry_rig")
    save_exact(quarry_sheave(), BLOCK, "quarry_sheave")
    save_exact(quarry_auger(), BLOCK, "quarry_auger")
    save_exact(quarry_auger_turning(), BLOCK, "quarry_auger_turning")
    # the plates and louvres a lid or side has as its one feature kept as drawn: texkit's patches broke their lines
    plate_keep = (DARK_HI, DARK_DK, BAR_SH)
    # its front (the ring of plate round the cutter head), side and lid finished with no single-pixel grain: two light
    # specks level over the side's grille read as eyes, and on the lid's and the front's plain plate as dirt
    save(breaker_front(), BLOCK, "block_breaker_front", 540, keep=(LAMP_OFF,), tuning=FRONT_SOFT)
    save(breaker_side(), BLOCK, "block_breaker_side", 541, keep=plate_keep, tuning=FRONT_SOFT)
    save(breaker_top(), BLOCK, "block_breaker_top", 542, keep=plate_keep, tuning=FRONT_SOFT)
    save(breaker_back(), BLOCK, "block_breaker_back", 549, tuning=QUIET)
    save_exact(hazard_band(), BLOCK, "block_breaker_hazard")
    save_exact(breaker_motor(), BLOCK, "block_breaker_motor")
    save_exact(breaker_head(), BLOCK, "block_breaker_head")
    save(placer_front(), BLOCK, "block_placer_front", 543, keep=FRONT_KEEP + (DARK_HI, DARK, DARK_DK, BAR_SH))
    save_exact(placer_ram(), BLOCK, "block_placer_ram")  # its bevels and bolt each a pixel meant, as they were on the front
    # its side and lid as the breaker's: texkit's patches notched the side's hatch at its top right and left a light
    # speck beside it, and a dark dash over two light specks on the lid's access plate
    save(placer_side(), BLOCK, "block_placer_side", 544, keep=FRONT_KEEP + plate_keep + (CHUTE_DARK,) + tuple(c for _, _, c in PLACER_MAGAZINE),
         tuning=FRONT_SOFT)
    save(placer_top(), BLOCK, "block_placer_top", 545, keep=plate_keep, tuning=FRONT_SOFT)
    save_exact(placer_lip(), BLOCK, "block_placer_lip")
    # its plates' bevels and bolts kept as drawn, its steel finished softly: texkit's specks on plates this small read as
    # dirt
    save(meter_side(), BLOCK, "power_meter_side", 546, keep=(GLASS_DK, GLASS, BRASS, BRASS_LO, DARK_HI, DARK_DK), tuning=FRONT_SOFT)
    save(meter_end(), BLOCK, "power_meter_end", 547, keep=(DARK_HI, DARK_DK, STUD_LO), tuning=FRONT_SOFT)
    save(meter_side(reading=True), BLOCK, "power_meter_side_item", 546,
         keep=(GLASS_DK, GLASS, BRASS, BRASS_LO, DARK_HI, DARK_DK) + METER_BARS, tuning=FRONT_SOFT)
    # the flights wound on a row every three ticks: at two the four frames flickered rather than turned
    (BLOCK / "quarry_auger_turning.png.mcmeta").write_bytes(b'{"animation": {"frametime": 3}}\n')
    # the hopper finished flat: on faces six pixels across texkit's grain took a single drawn pixel - the spout's lit
    # corner, the lid handle's shadow - a step or two off its line, a dent rather than a material
    save(feeder_hopper_side(), BLOCK, "feeder_hopper_side", 466, keep=FEED, tuning=FRONT_SOFT)
    save(feeder_hopper_top(), BLOCK, "feeder_hopper_top", 452, tuning=FRONT_SOFT)
    # its wall band's dark steel and bolts kept as drawn (the studs' tones are the frame's, kept; the bolts' shadow too):
    # texkit's flecks beside two-pixel bolts made them read as windows; the rest finished flat, as its floor is (QUIET's
    # near-black specks on the walls' insides and the floor of an empty trough read as holes)
    save(feeder_trough(), BLOCK, "feeder_trough", 453, keep=(DARK, DARK_LO), tuning=FRONT_SOFT)
    tile = belt()
    save_exact(tile, BLOCK, "conveyor_belt")
    save_exact(fine(belt_moving(tile)), BLOCK, "conveyor_belt_moving")
    save_exact(belt_corner(tile), BLOCK, "conveyor_belt_corner")
    save_exact(fine(belt_corner_moving(tile)), BLOCK, "conveyor_belt_corner_moving")
    save_exact(drum(), BLOCK, "conveyor_drum")
    save_exact(fine(drum_moving()), BLOCK, "conveyor_drum_moving")
    save_exact(hobson_rod(), BLOCK, "hobson_rod")
    save_exact(hobson_hub(), BLOCK, "hobson_hub")
    save_exact(idler_boss(), BLOCK, "reversing_gear_boss")
    for moving in ("conveyor_belt_moving", "conveyor_belt_corner_moving", "conveyor_drum_moving"):
        (BLOCK / f"{moving}.png.mcmeta").write_bytes(b'{"animation": {"frametime": 1}}\n')
    for speed in MOTION_SPEEDS:
        for back in (False, True):
            if speed == 1 and not back:
                continue  # the moving textures above
            frames = motion_frames(tile, speed, back)
            textures = {"conveyor_belt_moving": frames, "conveyor_belt_corner_moving": [belt_corner_of(f) for f in frames],
                        "conveyor_drum_moving": drum_frames(speed, back)}
            for base, made in textures.items():
                name = motion_name(base, speed, back)
                save_exact(fine(strip(made)) if len(made) > 1 else made[0], BLOCK, name)
                mcmeta = BLOCK / f"{name}.png.mcmeta"
                if len(made) > 1:
                    mcmeta.write_bytes(b'{"animation": {"frametime": 1}}\n')
                elif mcmeta.exists():
                    mcmeta.unlink()
    save(conveyor_rail(), BLOCK, "conveyor_rail", 470, keep=(DARK_HI, DARK, DARK_DK), tile=True)
    save(conveyor_side(), BLOCK, "conveyor_side", 471, keep=(DARK_HI, DARK, DARK_LO, DARK_DK, BRASS_HI, BRASS, BRASS_LO, BRASS_DK))
    save(conveyor_gearbox(), BLOCK, "conveyor_gearbox", 472, keep=(BRASS_HI, BRASS, BRASS_LO, BRASS_DK, DARK_HI, DARK, DARK_LO, DARK_DK))
    save(conveyor_drive_box(), BLOCK, "conveyor_drive_box", 499, keep=(BRASS_HI, BRASS, BRASS_LO, BRASS_DK, DARK_HI, DARK, DARK_LO, DARK_DK))
    save_exact(loading_arm_sheet(), BLOCK, "loading_arm")
    save_exact(wire_coil(), ITEM, "wire_coil")
    save_exact(wire_coil(started=True), ITEM, "wire_coil_started")
    save_exact(insulator(), BLOCK, "insulator")
    save(pole_brace(), BLOCK, "utility_pole_brace", 912, tuning=FRONT_SOFT)  # finished since texkit.shade (2026-11-05)
    save_exact(utility_wire(), ASSETS / "entity", "utility_wire")
    save_exact(zipline_cable(), ITEM, "zipline_cable")
    save_exact(zipline_cable(started=True), ITEM, "zipline_cable_started")
    save_exact(zipline_cable_span(), ASSETS / "entity", "zipline_cable")
    # drawn steel, shaded in soft patches with no single-pixel grain: a fleck on a post four pixels across reads as a hole
    steel = {"clusters": 0.4, "grain": 0.0, "size": 4, "reach": 1}
    save(zipline_anchor_post(), BLOCK, "zipline_anchor_post", 478, tuning=steel, tile=True)
    save(zipline_anchor_plate(), BLOCK, "zipline_anchor_plate", 479, keep=(STUD, STUD_HI), tuning=steel)
    rod = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        hline(rod, 0, 15, y, ((132, 92, 52), (110, 74, 40), (90, 60, 32), (70, 46, 24))[y % 4])
    save(rod, BLOCK, "fishing_rod_pole", 436, tile=True)
    line = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(line, 0, 0, 15, 15, (222, 218, 204))
    save_exact(line, BLOCK, "fishing_line")
    save_exact(fishing_bobber(), BLOCK, "fishing_bobber")

    # the gauge's glass and segments kept exact, so the glow drawn over them is every lit pixel of them; its brass rails
    # too (texkit's patches left rust-orange specks on the Large Battery's)
    gauge_keep = (SEG_ON, SEG_OFF, SEG_HI, SEG_GLASS, BRASS_HI, BRASS, BRASS_DK)
    # the louvres and the lid's slots kept unbroken lines, the soft patches still working the panel round them (texkit's
    # patches broke them into near-black holes and grey gaps, dithered next to Nookworks' crisp louvres)
    louvre_keep = (DARK_DK, DARK_HI)
    # the batteries' fronts and the Large Battery's elevations finished in soft patches with no single-pixel grain, as
    # the machines' fronts are: texkit's specks scattered over their plain panels read as dirt beside them
    for lit in range(SEGMENTS + 1):
        front = save(battery_front(lit), BLOCK, f"battery_front_{lit}", 440, keep=gauge_keep, tuning=FRONT_SOFT)
        if lit:
            save_exact(glow_of(front), BLOCK, f"battery_glow_{lit}")
        # the Large Battery's front finished whole, so its grain runs on over the seam, then cut into its blocks
        upper, lower = halves(finish(large_battery_elev(lit), 441, keep=FRAME_KEEP + gauge_keep, **FRONT_SOFT))
        for half, img in (("upper", upper), ("lower", lower)):
            save_exact(img, BLOCK, f"large_battery_front_{half}_{lit}")
            if lit and glow_of(img).getbbox():
                save_exact(glow_of(img), BLOCK, f"large_battery_glow_{half}_{lit}")
    # its side and lid finished as the Large Battery's side is: texkit's dark specks at the ends of the louvres and the
    # lid's slots stretched them a pixel past the others, ragged beside the terminal
    save(battery_side(), BLOCK, "battery_side", 443, keep=louvre_keep, tuning=FRONT_SOFT)
    save(battery_top(), BLOCK, "battery_top", 444, keep=louvre_keep, tuning=FRONT_SOFT)
    upper, lower = halves(finish(large_battery_side(), 445, **FRONT_SOFT, keep=FRAME_KEEP + louvre_keep))
    save_exact(upper, BLOCK, "large_battery_side_upper")
    save_exact(lower, BLOCK, "large_battery_side_lower")
    save_exact(terminal(IN_COLLAR), BLOCK, "battery_terminal_input")
    save_exact(terminal(OUT_COLLAR), BLOCK, "battery_terminal_output")
    save_exact(terminal(None), BLOCK, "battery_terminal_off")


    transporter_textures()
    bulkhead_textures()
    print("textures written to", ASSETS)
    extras("gen_tec_", Path(__file__).parent)


if __name__ == "__main__":
    main()

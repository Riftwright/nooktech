"""Packing's textures (dev.nooktech.packing): the Packed Storage Barrel set down, the Cargo Bale and the Packing Wrap,
run by gen_tec.py's main() with that module (their models: tools/gen_models_packing.py). Every pixel is placed or worked
out here and saved as drawn.

The Packing Wrap is kraft paper and steel strapping, as its recipe is paper and steel (pitch left out, 2026-11-12: the
user, 「梱包材の見た目がただのクラフト紙なので、レシピに無理があるかも」 - the packed barrel's look kept, the recipe and the
icon brought to it): the kraft a warm tan, its fibres a faint speckle, its cut edges crisp. The Packed Storage Barrel is a barrel wrapped in it for shipping (its model:
the wrapped load a whole block standing on the ground, its paper half a pixel in from each face, up to y 15.5, a steel
band each way over it and a steel angle at each upright edge out to the faces (a whole block since 2026-11-13: a pixel in
from each side, it read as smaller than the barrel it holds), a crimped seal near the top of the front band and a tag hanging from it on a wire). It was
drawn first in tar-impregnated hessian on a wooden pallet; the user chose kraft and no pallet (2026-11-10). Its steel is
the add-on's (gen_tec_steel.STEEL).

- item/packing_wrap: three sheets of the kraft, stepped two pixels up and to the right one behind another, as a hand
  fans them (the user's photo of packing paper): each sheet's cut edge lit along its top, a one-pixel shadow line along
  the step's top and down its right on the sheet behind, the front sheet's foot a breath darker, a fibre or two; and in
  front of them at the lower right a coil of the packed barrel's steel strapping, seen from above: its rim lit along the
  far side, the inner wall dark through the hole, the paper showing in it, its near face in the steel's mid tones. Drawn
  inside columns and rows 3..13, its ring a pixel or two in from the slot's edge: four sheets filling the slot were too
  crammed, a roll of the wrap read as a sleeping bag (and, beside a coil, a loaf). Ringed as vanilla rings its items.
- block/packed_storage_barrel_side: each side of the load, drawn edge to edge (its model takes from half a pixel in) - a barrel under
  the paper: its belly full across the middle, falling away into shade at the right; the barrel's two hoops pressing
  through as ridges, lit along their left half with a shadow under them, fading at their ends; a crease down from the
  top right and one low on the left (each a lit pixel over a shaded one); the rim lit where the paper turns over the
  top, tucked under at the foot; pinched beside the band (columns 7..8) and in its shadow on its right.
- block/packed_storage_barrel_top: the load's top, drawn edge to edge - the barrel's head under the paper: its rim
  a ring pressing up through it, lit on its upper left and shaded on its lower right, the head inside a little sunk;
  outside the ring the paper falling away to the corners, folded in at each (a pleat from the corner towards the rim);
  lit along the edges towards the light, darker along the others; pinched by the bands and in their shadow.
- block/packed_storage_barrel_steel: the steel, by region - columns 0..3 a band down a face, the whole height (its lit
  edge, its face, its shaded edge, under it; a glint on its top row where it bends over the top, darker on the rows over
  its foot); columns 14..15 the band along the top running north to south (lit, its face; a glint where it bends over
  each end); columns 4..7 the seal - a sleeve four across and two high, lit along its top, two crimps pressed into its
  face (rows 0..1), its top and ends (rows 3..5); columns 9..12 a corner angle, blackened a step under the bands so the
  bands stay the bright thing on the load (in the bands' own steel the four angles and two bands read, at an
  inventory's size, as a cage) - the whole height, its bend at the corner lit, its face with a rivet in it three times,
  its edge.
- block/packed_storage_barrel_steel_across: the band across the top running west to east (rows 0..2: lit, its face,
  its edge; a glint at its west end where it bends down, its east end in shade).
- block/packed_storage_barrel_tag and _tag_<tier>: the tag, four across - its wire down from the seal, its card cut at
  its top corners where the wire is tied, a mark across it, lit at its upper left: in the tier's colours as Nookworks'
  storage barrels band them (iron's pale steel, gold, diamond's cyan, netherite's grey lifted a step so it shows,
  velarium's purple), and on the item's own model (shown when it carries nothing) a white shipping label with a red
  mark - a kraft tag on the kraft wrap all but vanished, and a plain white one would pass for iron's. An eyelet drawn in
  the card's top row read, with the cut corners, as a crown.
- block/bale_side, _top: loose cargo pressed into a bale, wrapped in burlap - a light, warm, greyed tan jute in an open
  weave (a lit crossing, the threads, the hole between them, in every two by two pixels) - and tied with thin iron
  baling wire, a pixel wide, a step darker than the burlap with its shadow beside it: two wires each way over the top
  and down every side, and one round its girth, the burlap bulging between them, each cushion lit at its upper left;
  on top a wire's twisted tie, its cut end standing up. Beside Nookworks' Scrap Bale (scrap behind grey strapping) it
  reads as its kin.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_packing as s; s.main(g)"
"""
import math

from PIL import Image

import itemkit
import gen_tec_steel as steel

CLEAR = (0, 0, 0, 0)
STEEL = steel.STEEL
S_DK, S_SH, S_MID, S_LIT, S_GL = STEEL[1], STEEL[2], STEEL[3], STEEL[4], STEEL[5]
# the kraft over the load, darkest first: a step under the item's sheets and the tags, so a tag stays the lighter thing
WRAP_KRAFT = ((86, 62, 40), (112, 84, 54), (138, 106, 70), (158, 124, 84), (176, 142, 98), (196, 162, 114))
# the item's sheets: a cut edge lit, the face, a fibre a breath lighter, the foot (or a fibre) a breath darker, the shadow
# a step casts
SHEET = {"L": (236, 212, 168), "F": (206, 172, 124), "f": (214, 182, 134), "g": (198, 164, 117), "S": (150, 116, 76)}
# the tag's card by tier (its lit corner, lit, mid, shaded, its mark), and the item's own white shipping label; its wire
TAGS = {
    "iron": ((236, 238, 242), (204, 206, 212), (168, 172, 180), (128, 132, 142), (88, 92, 102)),
    "gold": ((255, 240, 150), (236, 192, 64), (204, 152, 40), (160, 112, 28), (112, 76, 20)),
    "diamond": ((200, 252, 250), (110, 212, 210), (70, 172, 172), (44, 128, 130), (28, 88, 92)),
    "netherite": ((178, 166, 182), (126, 114, 130), (98, 88, 102), (72, 64, 76), (48, 42, 52)),
    "velarium": ((226, 208, 254), (162, 126, 220), (130, 96, 198), (98, 66, 160), (68, 42, 122)),
}
LABEL = ((252, 250, 242), (238, 234, 222), (214, 208, 194), (182, 176, 162), (196, 52, 44))
TAG_WIRE = (206, 210, 216)
# burlap, darkest first
JUTE = ((96, 78, 58), (124, 102, 76), (150, 126, 94), (172, 148, 112), (192, 169, 131), (210, 190, 154))
# iron baling wire: under, body, glint
WIRE = ((64, 66, 72), (112, 116, 124), (172, 176, 184))

put = steel.put
LIGHT = (-0.55, -0.6, 0.58)  # towards the light: up and left, and out of the face


def lum(field, x, y, w=16, h=16):
    """How a height field's surface at (x, y) faces the light (flat: LIGHT's z)."""
    dx = (field(min(x + 1, w - 1), y) - field(max(x - 1, 0), y)) / 2
    dy = (field(x, min(y + 1, h - 1)) - field(x, max(y - 1, 0))) / 2
    n = (-dx, -dy, 1.0)
    k = math.sqrt(sum(c * c for c in n))
    lx, ly, lz = LIGHT
    kl = math.sqrt(lx * lx + ly * ly + lz * lz)
    return (n[0] * lx + n[1] * ly + n[2] * lz) / k / kl


def tone(ramp, index, lift=0):
    """The ramp's step {@code index} (held to the ramp), {@code lift} levels lighter."""
    i = max(0, min(len(ramp) - 1, index))
    return tuple(max(0, min(255, c + lift)) for c in ramp[i])


def shaded(field, ramp, body, gain, lo=1, hi=None):
    """Each pixel's ramp index from how the field faces the light: {@code body} where it is flat."""
    hi = len(ramp) - 2 if hi is None else hi
    flat = LIGHT[2] / math.sqrt(sum(c * c for c in LIGHT))
    return [[max(lo, min(hi, body + round((lum(field, x, y) - flat) * gain))) for x in range(16)] for y in range(16)]


# ---------------------------------------------------------------- the packed barrel

BAND = (7, 8)  # the band's columns down a side (and the bands' rows and columns over the top)
SIDE_CREASES = ((3, 9), (4, 10), (11, 3), (12, 4), (12, 5))  # a crease down from the top right, one low on the left


def pillow(x, x0, x1):
    """A bulge across x0..x1: nothing at its ends, its height in the middle."""
    u = (x - x0 + 0.5) / (x1 - x0 + 1)
    return math.sin(math.pi * min(max(u, 0.0), 1.0)) ** 0.7


def fibre(x, y):
    """The kraft's fibre: one pixel in thirty or so a breath lighter or darker, fixed."""
    h = (x * 73856093 ^ y * 19349663) % 29
    return 5 if h == 0 else -5 if h in (4, 17) else 0


def kraft(grid, creases=()):
    """A face from its grid of steps on WRAP_KRAFT, its fibres a faint speckle; each crease a lit pixel over a shaded
    one."""
    for x, y in creases:
        grid[y][x] = min(5, grid[y][x] + 1)
        if y + 1 < 16:
            grid[y + 1][x] = max(1, grid[y + 1][x] - 1)
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, tone(WRAP_KRAFT, grid[y][x], fibre(x, y)))
    return img


def wrap_side(x0=0, x1=15, y0=0, y1=15):
    g = [[3] * 16 for _ in range(16)]
    a, b = BAND
    mid = (x0 + x1) / 2
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            g[y][x] = 3 if x - mid < 4.5 else 2
    for hoop in (y0 + 2, y1 - 3):
        for x in range(x0 + 2, x1 - 1):
            end = x in (x0 + 2, x1 - 2)
            g[hoop][x] = (4 if x < mid + 1 else 3) - (1 if end else 0)
            if not end:
                g[hoop + 1][x] = 2
    for x in range(x0, x1 + 1):
        g[y0][x] = 4
        g[y1][x] = 2
    for y in range(y0 + 1, y1):
        g[y][a - 1] = max(1, g[y][a - 1] - 1)
        g[y][b + 1] = 2 if g[y][b + 1] > 2 else 1
    return kraft(g, SIDE_CREASES)


def wrap_top(lo=0, hi=15):
    g = [[3] * 16 for _ in range(16)]
    a, b = BAND
    c = (lo + hi) / 2
    for y in range(lo, hi + 1):
        for x in range(lo, hi + 1):
            dx, dy = x - c, y - c
            r = math.hypot(dx, dy)
            lit = -(dx + dy) / max(r, 0.01)
            if 4.6 <= r < 6.0:  # the rim
                g[y][x] = 5 if lit > 0.5 else 4 if lit > -0.2 else 3 if lit > -0.7 else 2
            elif r < 4.6:       # the head, sunk inside it
                g[y][x] = 2 if (lit > 0.2 and r > 3.4) else 3
            else:               # the paper falling away to the corners
                g[y][x] = 4 if lit > 0.6 else 3 if lit > -0.4 else 2
    for k in range(3):  # a pleat from each corner
        g[lo + k][lo + k], g[lo + k + 1][lo + k] = 5, 3
        g[lo + k][hi - k], g[lo + k + 1][hi - k] = 4, 2
        g[hi - k][lo + k] = 4
        if k:
            g[hi - k + 1][lo + k] = 2
        g[hi - k][hi - k] = 3
    for i in range(lo, hi + 1):
        g[lo][i] = max(g[lo][i], 4)
        g[i][lo] = max(g[i][lo], 4)
        g[hi][i] = min(g[hi][i], 2)
        g[i][hi] = min(g[i][hi], 2)
    for i in range(lo, hi + 1):
        g[i][a - 1] = max(1, g[i][a - 1] - 1)
        g[a - 1][i] = max(1, g[a - 1][i] - 1)
        g[i][b + 1] = 2 if g[i][b + 1] > 2 else 1
        g[b + 1][i] = 2 if g[b + 1][i] > 2 else 1
    return kraft(g)


def steel_parts():
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):  # a band down a face
        for x, c in enumerate((S_LIT, S_MID, S_SH, S_DK)):
            put(img, x, y, c)
    put(img, 0, 0, S_GL)
    put(img, 1, 0, S_LIT)
    for y in (14, 15):
        put(img, 0, y, S_MID)
        put(img, 1, y, S_SH)
    for y in range(16):  # the band along the top
        put(img, 14, y, S_LIT)
        put(img, 15, y, S_MID)
    for y in (0, 15):
        put(img, 14, y, S_GL)
        put(img, 15, y, S_LIT)
    for i, c in enumerate((S_GL, S_GL, S_GL, S_LIT)):  # the seal: its face
        put(img, 4 + i, 0, c)
    for i, c in enumerate((S_LIT, S_SH, S_SH, S_MID)):
        put(img, 4 + i, 1, c)
    for x in range(4, 8):  # its top, its ends
        for y, c in ((3, S_GL), (4, S_LIT), (5, S_SH)):
            put(img, x, y, c)
    for y in range(16):  # a corner angle
        for x, c in enumerate((S_MID, S_SH, S_DK, STEEL[0])):
            put(img, 9 + x, y, c)
    put(img, 9, 0, S_LIT)
    for y in (2, 7, 12):
        put(img, 10, y, S_LIT)
        put(img, 10, y + 1, S_DK)
    return img


def steel_across():
    img = Image.new("RGBA", (16, 16), CLEAR)
    for x in range(16):
        for y, c in enumerate((S_LIT, S_MID, S_SH)):
            put(img, x, y, c)
    put(img, 0, 0, S_GL)
    put(img, 0, 1, S_LIT)
    put(img, 15, 0, S_MID)
    put(img, 15, 1, S_SH)
    return img


TAG_ROWS = ("...w", "..w.", ".hl.", "hllm", "lkkm", "mmss")  # its wire down from the seal, its card


def tag(ramp):
    hi, lit, mid, sh, mark = ramp
    pal = {"w": TAG_WIRE, "h": hi, "l": lit, "m": mid, "k": mark, "s": sh}
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y, row in enumerate(TAG_ROWS):
        for x, ch in enumerate(row):
            if ch != ".":
                put(img, x, y, pal[ch])
    return img


# ---------------------------------------------------------------- the bale

WIRES = (4, 11)  # the wires' columns down a side, and their rows and columns over the top


def weave(x, y):
    """Burlap's open weave as a step on the ramp: a lit crossing, the threads, the hole between them."""
    return (1, 0, 0, -1)[(y % 2) * 2 + (x % 2)]


def jute(img, idx):
    """Burlap over {@code img} by each pixel's step on JUTE, its weave on it."""
    for y in range(16):
        for x in range(16):
            put(img, x, y, JUTE[max(0, min(5, idx[y][x] + weave(x, y)))])


GIRTH = 7  # the wire round the bale's girth, across its sides


def bale_side():
    def field(x, y):
        h = 0.0
        for x0, x1 in ((-2, 3), (5, 10), (12, 17)):
            for y0, y1 in ((-2, GIRTH - 1), (GIRTH + 1, 17)):
                if x0 <= x <= x1 and y0 <= y <= y1:
                    h += 1.0 * pillow(x, x0, x1) * pillow(y, y0, y1)
        return h

    idx = shaded(field, JUTE, 3, 8, lo=2, hi=4)
    for x in range(16):
        idx[0][x] = max(idx[0][x], 4)
        idx[15][x] = min(idx[15][x], 2)
    img = Image.new("RGBA", (16, 16), CLEAR)
    jute(img, idx)
    for x in range(16):
        put(img, x, GIRTH, WIRE[1])
        put(img, x, GIRTH + 1, JUTE[max(0, idx[GIRTH + 1][x] - 1 + weave(x, GIRTH + 1))])
    for wx in WIRES:
        for y in range(16):
            put(img, wx, y, WIRE[1])
            if y != GIRTH:
                put(img, wx + 1, y, JUTE[max(0, idx[y][wx + 1] - 1 + weave(wx + 1, y))])
        put(img, wx, 0, WIRE[2])
        put(img, wx, 15, WIRE[0])
    return img


def bale_top(ties=True):
    def field(x, y):
        h = 0.0
        for x0, x1 in ((-2, 3), (5, 10), (12, 17)):
            for y0, y1 in ((-2, 3), (5, 10), (12, 17)):
                if x0 <= x <= x1 and y0 <= y <= y1:
                    h += 1.0 * pillow(x, x0, x1) * pillow(y, y0, y1)
        return h

    idx = shaded(field, JUTE, 3, 8, lo=2, hi=4)
    for i in range(16):
        idx[0][i] = max(idx[0][i], 4)
        idx[i][0] = max(idx[i][0], 4)
        idx[15][i] = min(idx[15][i], 2)
        idx[i][15] = min(idx[i][15], 2)
    img = Image.new("RGBA", (16, 16), CLEAR)
    jute(img, idx)
    for w in WIRES:
        for i in range(16):
            put(img, i, w, WIRE[1])
            put(img, i, w + 1, JUTE[max(0, idx[w + 1][i] - 1 + weave(i, w + 1))])
    for w in WIRES:
        for i in range(16):
            put(img, w, i, WIRE[1])
            if i not in WIRES:
                put(img, w + 1, i, JUTE[max(0, idx[i][w + 1] - 1 + weave(w + 1, i))])
    if ties:
        for x, y, c in ((6, 4, WIRE[2]), (7, 4, WIRE[0]), (8, 4, WIRE[2]), (9, 4, WIRE[0]), (9, 3, WIRE[1]), (10, 2, WIRE[2]),
                        (10, 3, JUTE[1])):
            put(img, x, y, c)
    return img


# ---------------------------------------------------------------- the wrap's icon

# the three sheets, back to front up to the right: L a sheet's lit cut edge, F its face, f and g a fibre a breath
# lighter and darker (g too along the front sheet's foot), S the shadow line a step casts on the sheet behind; the coil of
# strapping: G its rim's glint, l its rim lit, M its face, H its face shaded, D the inner wall through the hole
WRAP_ROWS = itemkit.check([
    "................",
    "................",
    "................",
    ".......LLLLLL...",
    ".......SSSSSF...",
    ".....LLLLLLFg...",
    ".....SSSSSFSF...",
    "...LLLLLLFFSF...",
    "...FFFFFFSFSg...",
    "...FFfFFlGGlg...",
    "...FFFFlMDDMl...",
    "...FFFFGMggMH...",
    "...ggggMGllMH...",
    ".......HMMHH....",
    "................",
    "................",
])
WRAP_PALETTE = {**SHEET, "G": S_GL, "l": S_LIT, "M": S_MID, "H": S_SH, "D": S_DK}


def wrap_item():
    return itemkit.sprite(WRAP_ROWS, WRAP_PALETTE)


def main(g):
    b = g.BLOCK
    g.save_exact(wrap_side(), b, "packed_storage_barrel_side")
    g.save_exact(wrap_top(), b, "packed_storage_barrel_top")
    g.save_exact(steel_parts(), b, "packed_storage_barrel_steel")
    g.save_exact(steel_across(), b, "packed_storage_barrel_steel_across")
    g.save_exact(tag(LABEL), b, "packed_storage_barrel_tag")
    for tier, ramp in TAGS.items():
        g.save_exact(tag(ramp), b, f"packed_storage_barrel_tag_{tier}")
    g.save_exact(bale_side(), b, "bale_side")
    g.save_exact(bale_top(), b, "bale_top")
    g.save_exact(wrap_item(), g.ITEM, "packing_wrap")

"""Fine Glass and its pane, the Reinforced Mob Bottle's bands, the Heavy Hammer and the Block of Tempered Velarium (the
user, 2026-11-05), run by gen_tec.py's main() with that module. (The Weighted Core's icon is gen_tec_icons.py's since
2026-12-04.)

Drawn in Nookworks' own colours for what they are made of, so they sit beside its gear: tempered velarium is the deep
indigo of Nookworks' Tempered Velarium Ingot with its cyan quench glints (velarium untempered is violet), the handle
Nookworks' Reinforced Rod - steel-blue sheathed in brass bands - and the rest the add-on's steels. The first drawing (a
flat teal plate cut in four, a teal hammer on a stick, a grey tin) was turned down by the user: 「クソダサい」.

- Heavy Hammer: Nookworks' hammer as its hammers are drawn (tools/textures/gen_hammers.py there: a head lying across the
  handle's end, polished striking faces set off by a groove, lit along its upper edge), its head a size larger and in
  tempered velarium, a Hardened Steel collar round its middle where the Weighted Core sits, the Reinforced Rod for its
  handle with a brass pommel;
- Block of Tempered Velarium: velarium's crystal facets (as Nookworks' Block of Velarium) in tempered indigo, a few cyan
  glints across them, within a bevelled rim lit at its upper left;
- Fine Glass: clear glass - a breath of blue-white over all of it, a faint rim (a firm one drew a grid over a window of
  them, as vanilla's glass does), two short glints at its upper left and one at its lower right - drawn translucent;
  its pane's edge a pale strip;
- the bands: two steel hoops round Nookworks' Mob Bottle, laid over its own texture.

Run alone from the mod folder (with Nookworks' tools/textures on PYTHONPATH):
  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_tools as t; t.main(g)"
"""
import math
import random

from PIL import Image

import gen_tec_steel as steel

CLEAR = (0, 0, 0, 0)
STEEL = steel.STEEL
HARD = steel.HARDENED
# tempered velarium, darkest first, from Nookworks' Tempered Velarium Ingot; its quench glints
TEMPERED = ((5, 3, 19), (14, 9, 45), (26, 20, 66), (42, 38, 102), (60, 62, 144), (86, 96, 182), (118, 134, 214), (168, 190, 242))
GLINT = (70, 170, 226)
GLINT_HI = (170, 226, 252)
# Nookworks' Reinforced Rod: its steel core, dark to light, and its brass bands, dark to light
ROD = ((51, 64, 87), (75, 93, 126), (104, 124, 158), (150, 172, 202), (214, 228, 240))
ROD_BRASS = ((61, 31, 7), (110, 76, 24), (170, 124, 44), (238, 206, 112))


def blank():
    return Image.new("RGBA", (16, 16), CLEAR)


def put(img, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        img.putpixel((x, y), c if len(c) == 4 else c + (255,))


# ---------------------------------------------------------------- the Heavy Hammer

HEAD_CENTER = (10.0, 5.6)
HEAD_HALF_LENGTH = 6.2   # along the top-left -> bottom-right diagonal
HEAD_HALF_WIDTH = 3.7    # across it
COLLAR = 1.2             # the collar's half width along the head


def in_head(x, y):
    cx, cy = x + 0.5 - HEAD_CENTER[0], y + 0.5 - HEAD_CENTER[1]
    along = (cx + cy) / math.sqrt(2)
    across = (cx - cy) / math.sqrt(2)  # positive towards the top-right, the lit side
    return abs(along) <= HEAD_HALF_LENGTH and abs(across) <= HEAD_HALF_WIDTH, along, across


def heavy_hammer():
    img = blank()
    # the handle: the Reinforced Rod from the lower left up under the head, a pixel a row, edged lighter on its upper left
    # and darker on its lower right; brass bands every third row, a brass pommel at its foot
    for i in range(9):
        x, y = 2 + i, 13 - i
        band = i % 3 == 1
        row = ((-1, ROD_BRASS[2] if band else ROD[2]), (0, ROD_BRASS[3] if band else ROD[4 if i % 2 else 3]),
               (1, ROD_BRASS[0] if band else ROD[0]))
        for dx, colour in row:
            put(img, x + dx, y, colour)
    for x, y, c in ((0, 15, ROD_BRASS[0]), (1, 15, ROD_BRASS[1]), (0, 14, ROD_BRASS[2]), (1, 14, ROD_BRASS[3]), (2, 15, ROD_BRASS[0]),
                    (2, 14, ROD_BRASS[1])):
        put(img, x, y, c)
    head = {}
    for y in range(16):
        for x in range(16):
            inside, along, across = in_head(x, y)
            if inside:
                head[(x, y)] = (along, across)
    face = HEAD_HALF_LENGTH - 1.7
    for (x, y), (along, across) in head.items():
        open_sides = [(dx, dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (x + dx, y + dy) not in head]
        collar = abs(along) < COLLAR
        if open_sides:
            lit_edge = all(side in ((-1, 0), (0, -1)) for side in open_sides)
            c = (HARD[1] if lit_edge else HARD[0]) if collar else (TEMPERED[1] if lit_edge else TEMPERED[0])
        elif collar:
            # the Hardened Steel collar round the head's middle, lit along its top, the eye's wedge at its heart
            c = HARD[5] if across > 1.6 else HARD[4] if across > 0.4 else HARD[3] if across > -1.0 else HARD[2]
            if abs(along) > COLLAR - 0.6:
                c = HARD[1]  # its two edges, a shadowed line each side
        elif abs(along) > face:
            c = TEMPERED[7] if across > 1.0 else TEMPERED[6] if across > -0.8 else TEMPERED[5]  # the polished faces
        elif abs(along) > face - 0.9:
            c = TEMPERED[2]  # the groove that sets each face off
        elif across > 1.9:
            c = TEMPERED[6]
        elif across > 0.6:
            c = TEMPERED[5]
        elif across > -1.0:
            c = TEMPERED[4]
        else:
            c = TEMPERED[3]
        put(img, x, y, c)
    # the wedge in the eye, and the quench glints along the lit upper edge of each half
    put(img, int(HEAD_CENTER[0]), int(HEAD_CENTER[1]), ROD_BRASS[2])
    for (x, y), (along, across) in head.items():
        if 1.5 < across < 2.6 and COLLAR + 0.6 < abs(along) < face - 1.0 and (x + 2 * y) % 4 == 0:
            put(img, x, y, GLINT_HI if along > 0 else GLINT)
    return img


# ---------------------------------------------------------------- the Weighted Core


# ---------------------------------------------------------------- the Block of Tempered Velarium

def tempered_block():
    """Velarium's crystal facets in tempered indigo: many small cells of a few tones, each a step darker along its edge,
    no rim or tile mark (a bevel round each block drew a grid over a wall of them and the same glints in every block); a
    quench glint on two of the lighter facets. Finished by texkit as the add-on's metal faces are."""
    img = blank()
    rng = random.Random(9311)
    # the cells tile: each seed repeated round the block, so the facets run on over its edges
    base = [(rng.uniform(0, 16), rng.uniform(0, 16), rng.choice((3, 4, 4, 5, 5, 6))) for _ in range(14)]
    seeds = [(sx + ox, sy + oy, tone) for sx, sy, tone in base for ox in (-16, 0, 16) for oy in (-16, 0, 16)]
    for y in range(16):
        for x in range(16):
            d = sorted(((x + 0.5 - sx) ** 2 + (y + 0.5 - sy) ** 2, i) for i, (sx, sy, _) in enumerate(seeds))
            first, second = d[0], d[1]
            tone = seeds[first[1]][2]
            if math.sqrt(second[0]) - math.sqrt(first[0]) < 0.8:
                tone -= 1  # a facet's edge, a step darker
            sx, sy = seeds[first[1]][0], seeds[first[1]][1]
            if (x + 0.5 - sx) + (y + 0.5 - sy) < -1.2:
                tone += 1  # a facet's upper left catches the light
            put(img, x, y, TEMPERED[max(2, min(7, tone))])
    for gx, gy in ((4, 5), (11, 11)):
        put(img, gx, gy, GLINT_HI)
        put(img, gx + 1, gy, GLINT)
    return img


# ---------------------------------------------------------------- Fine Glass

GLASS_FILL = (226, 242, 247, 20)
GLASS_RIM_LIT = (242, 251, 253, 64)
GLASS_RIM_DARK = (196, 220, 228, 52)
GLASS_GLINT = (255, 255, 255, 140)
GLASS_GLINT_SOFT = (240, 250, 255, 72)


def fine_glass(icon=False):
    """Clear glass: a faint blue-white over all of it, a faint rim (lit at its top and left), two short glints at its upper
    left and one at its lower right. For its items' icons ({@code icon}) the same, firmer: drawn faint, an icon all but
    vanished on a slot's grey."""
    if icon:
        return _firm(fine_glass())
    img = Image.new("RGBA", (16, 16), GLASS_FILL)
    for i in range(16):
        put(img, i, 0, GLASS_RIM_LIT)
        put(img, 0, i, GLASS_RIM_LIT)
        put(img, i, 15, GLASS_RIM_DARK)
        put(img, 15, i, GLASS_RIM_DARK)
    for i in range(4):
        put(img, 3 + i, 7 - i, GLASS_GLINT)
    for i in range(2):
        put(img, 3 + i, 9 - i, GLASS_GLINT_SOFT)
        put(img, 7 + i, 5 - i, GLASS_GLINT_SOFT)
    for i in range(3):
        put(img, 10 + i, 13 - i, GLASS_GLINT_SOFT)
    return img


def _firm(img):
    """{@code img} with every pixel's alpha raised (the icon's glass), its colours kept."""
    out = img.copy()
    px = out.load()
    for y in range(16):
        for x in range(16):
            r, g_, b, a = px[x, y]
            px[x, y] = (r, g_, b, min(255, a * 2 + 40))
    return out


def fine_glass_pane_top():
    """The pane's edge, as vanilla's glass_pane_top lays it: a pale strip down columns 7..8."""
    img = blank()
    for y in range(16):
        put(img, 7, y, GLASS_RIM_LIT)
        put(img, 8, y, GLASS_RIM_DARK)
    return img


def bands():
    """Two steel hoops over Nookworks' Mob Bottle: at its neck (row 4) and round its belly near the foot (row 12), each lit
    at its left, a rivet glint on each."""
    img = blank()
    for x in range(6, 10):
        put(img, x, 4, STEEL[4] if x < 8 else STEEL[2])
    for x in range(4, 12):
        put(img, x, 12, STEEL[5] if x < 6 else STEEL[3] if x < 10 else STEEL[1])
    put(img, 6, 12, (236, 240, 248))
    return img


def main(g):
    item = g.ITEM
    g.save_exact(bands(), item, "reinforced_mob_bottle_bands")
    g.save_exact(heavy_hammer(), item, "heavy_hammer")
    g.save(tempered_block(), g.BLOCK, "tempered_velarium_block", 931, keep=(GLINT, GLINT_HI), tile=True)
    g.save_exact(fine_glass(), g.BLOCK, "fine_glass")
    g.save_exact(fine_glass(icon=True), g.BLOCK, "fine_glass_icon")
    g.save_exact(fine_glass_pane_top(), g.BLOCK, "fine_glass_pane_top")
    print("tools' textures written")

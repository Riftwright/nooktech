"""The Steel Brace's textures (below) and the Steel Ladder's item texture, run by gen_tec.py's main() with that module (its block is
built of the catwalk's own textures: tools/gen_models_deco.py). Flat, as vanilla's ladder is in the hand: two stiles lit down their
left edges and four riveted rungs between them, lit along their tops, darkest under each where it meets the right stile. Not ringed:
texkit's outline filled the gaps between the rungs, a black board; vanilla's ladder is no more ringed. Each pixel meant, so saved as drawn.

Run alone from the mod folder (with Nookworks' tools/textures on PYTHONPATH):
  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_deco as d; d.main(g)"
"""
from PIL import Image

import gen_tec_steel as steel

CLEAR = (0, 0, 0, 0)


# the ladder's steel, a step apart: from the foot's shadow to the glint on a rivet
LADDER = ((30, 32, 36), (42, 44, 49), (54, 57, 63), (74, 78, 85), (90, 94, 102), (114, 119, 127), (139, 144, 152), (165, 170, 178), (192, 197, 204))


def ladder():
    """
    As wide as the block it places, as vanilla's ladder is: the stiles at columns 1..2 and 13..14 (the block's stand at
    1.5..14.5) and the rungs across the ten pixels between them, on rows 1-2, 5-6, 9-10 and 13-14 as vanilla's and the
    placed block's stand, the stiles running a row past them at both ends (a row lower, the bottom rung closed the sprite
    off as a sill and it read as a frame: the review, 2026-11-04). Each stile lit down its left column and dark down its
    right one, its foot darkest, and a rivet at each rung that catches the light: the stiles sank into a dark ground
    before, two near-black lines at the inventory's size (chosen by the user from the night's proposals, 2026-12-14).
    Each rung is lit along its top, brightest at its left end, and shaded under it, darkest where it meets the right stile.
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    foot, right, under, joint, below, left, rung, lit, glint = LADDER

    def put(x, y, c):
        img.putpixel((x, y), c + (255,))

    for x0 in (1, 13):  # the stiles, two wide: lit left, shaded right
        for y in range(16):
            put(x0, y, left if y else lit)
            put(x0 + 1, y, right if y else joint)
        put(x0, 15, joint)
        put(x0 + 1, 15, foot)
    for y in (1, 5, 9, 13):  # the rungs: a lit top row, a shaded one under it
        for x in range(3, 13):
            put(x, y, lit if x < 6 else rung)
            put(x, y + 1, under)
        put(3, y, glint)
        put(3, y + 1, joint)
        put(12, y, left)
        put(12, y + 1, right)
        for x0, light in ((1, glint), (13, lit)):  # the rivet that holds it
            put(x0, y, light)
            put(x0, y + 1, below)
    return img


# the Steel Brace's angle, a column at a time down its length (tools/gen_models_deco.py's brace_half says which lies
# where): the flat's face 0..3 from its upper arris down, its top with the leg's 4..6 the light, the flat's under edge 8,
# the leg's underside 10..11 in its own shadow, the cut ends 12..15. The H-beam's steel (gen_tec_steel.BEAM), a step
# lighter than the gussets behind it, so the bar reads on them
BRACE = {0: (120, 124, 131), 1: (97, 101, 107), 2: (94, 98, 104), 3: (80, 84, 90), 4: (110, 114, 121), 5: (113, 117, 124),
         6: (122, 126, 133), 7: (94, 98, 104), 8: (70, 73, 79), 9: (70, 73, 79), 10: (62, 65, 70), 11: (66, 69, 74)}
BRACE_END = (143, 147, 153)
BRACE_PLATE, BRACE_PLATE_EDGE = (76, 80, 86), (104, 108, 115)


def brace():
    img = Image.new("RGBA", (16, 16), CLEAR)
    for x in range(16):
        for y in range(16):
            img.putpixel((x, y), BRACE.get(x, BRACE_END) + (255,))
    return img


def brace_plate():
    """The gussets' flat steel, a shade under the bars'; its last row and column its cut edges, lighter."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for x in range(16):
        for y in range(16):
            img.putpixel((x, y), (BRACE_PLATE_EDGE if 15 in (x, y) else BRACE_PLATE) + (255,))
    return img


def brace_item():
    """
    The brace as its block stands: the angle up from corner to corner, lit along its upper edge and shaded under its
    lower, on a gusset at each end - six pixels square, its corner cut off across the bar, lit at its top and left - and
    two bolts through each end. The bar a step lighter than the placed one's, to stand off its plates at a slot's size.
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    plate, lit, shaded = BRACE_PLATE, BRACE_PLATE_EDGE, (52, 55, 60)
    for x0, y0, cut in ((0, 10, lambda i, j: i + 5 - j), (10, 0, lambda i, j: 5 - i + j)):
        for i in range(6):
            for j in range(6):
                if cut(i, j) <= 8:
                    c = lit if 0 in (i, j) else shaded if 5 in (i, j) else plate
                    img.putpixel((x0 + i, y0 + j), c + (255,))
    bar = {13: (140, 145, 152), 14: (112, 116, 123), 15: (104, 108, 115), 16: (84, 88, 94), 17: (58, 61, 66)}
    for x in range(2, 14):
        for y in range(2, 14):
            if x + y in bar:
                img.putpixel((x, y), bar[x + y] + (255,))
    for x, y in ((3, 12), (5, 10), (10, 5), (12, 3)):
        img.putpixel((x, y), (178, 182, 188, 255))
    return img


def main(g):
    g.save_exact(ladder(), g.ITEM, "steel_ladder")
    g.save_exact(steel.rolled_grain(brace(), 676, "y", 4), g.BLOCK, "steel_brace")
    g.save_exact(steel.rolled_grain(brace_plate(), 677, "x", 3), g.BLOCK, "steel_brace_plate")
    g.save_exact(brace_item(), g.ITEM, "steel_brace")
    print("steel ladder and brace textures written")

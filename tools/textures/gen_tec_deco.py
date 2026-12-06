"""The Steel Ladder's item texture, run by gen_tec.py's main() with that module (its block is built of the catwalk's own
textures: tools/gen_models_deco.py). Flat, as vanilla's ladder is in the hand: two stiles in the catwalk rail's black iron
(gen_tec_steel.RAIL), lit down their left edges, and four rungs between them in its frame's steel (gen_tec_steel.CAT_*),
lit along their tops, darkest under each where it meets the right stile. Not ringed: texkit's outline filled the gaps between
the rungs, a black board; vanilla's ladder is no more ringed. Each pixel meant, so saved as drawn.

Run alone from the mod folder (with Nookworks' tools/textures on PYTHONPATH):
  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_deco as d; d.main(g)"
"""
from PIL import Image

import gen_tec_steel as steel

CLEAR = (0, 0, 0, 0)


RUNG_HI = (140, 145, 152)  # a rung's lit top where it leaves the left stile, the light's side: its third value


def ladder():
    """
    As wide as the block it places, as vanilla's ladder is: the stiles at columns 1..2 and 13..14 (the block's stand at
    1.5..14.5) and the rungs across the ten pixels between them. Ten pixels across, it was narrower than its block and
    than vanilla's ladder beside it in the inventory, and its stiles' near-black shaded column made each a black line
    at the inventory's size (the review, 2026-11-04). Each stile lit down its left column and shaded down its right one,
    a step lighter at its top; each rung in three values, lit along its top (brightest at its left end), shaded under
    it, darkest where it meets the right stile. No shade on a stile under each rung: a lone darker pixel in the stile
    read as a notch. The rungs on rows 1-2, 5-6, 9-10 and 13-14, as vanilla's and as the placed block's rungs stand,
    the stiles running a row past them at both ends: a row lower, the bottom rung closed the sprite off as a sill and
    it read as a frame (the review, 2026-11-04).
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    top, edge, side, under, dark = steel.RAIL
    for x0 in (1, 13):  # the stiles, two wide: lit left, shaded right
        for y in range(1, 16):
            img.putpixel((x0, y), edge + (255,))
            img.putpixel((x0 + 1, y), under + (255,))
        img.putpixel((x0, 0), top + (255,))
        img.putpixel((x0 + 1, 0), side + (255,))
    for y in (1, 5, 9, 13):  # the rungs: a lit top row, a shaded one under it
        for x in range(3, 13):
            img.putpixel((x, y), steel.CAT_LIT + (255,))
            img.putpixel((x, y + 1), steel.CAT_SH + (255,))
        img.putpixel((3, y), RUNG_HI + (255,))
        img.putpixel((12, y + 1), steel.CAT_DK + (255,))
    return img


def main(g):
    g.save_exact(ladder(), g.ITEM, "steel_ladder")
    print("steel ladder texture written")

"""The Centrifuge's textures, run by gen_tec.py's main() with that module (its Velarium Dust's icon is gen_tec_icons.py's
since 2026-12-04).

The Centrifuge is a lower cabinet (rows 6..15, as the Pumpkin Carver's) under a steel bowl, its rotor spinning in the
bowl. Its front: the lamp at the panel's top right as on every lower cabinet, and under it a tachometer - a pale dial in a
brass bezel, its needle high in the red - beside louvres for the motor's air; its sides louvres the length of the panel
over a bolted motor hatch; its lid the frame round a dark plate. The bowl and the rotor are
sheets laid out for tools/gen_models_centrifuge.py, saved as drawn (texkit's grain on parts a pixel or two across reads
as a checkerboard): the bowl's wall in the Wire Drawer's die steel, a step paler than the cabinet, a brass rim along its
top; the rotor's hub in brass, its arms polished steel, its four swing-out buckets pale steel, each with a dark mouth -
every face of both one texel to a pixel, as the cabinet's are.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_centrifuge as s; s.main(g)"
"""

CENTRIFUGE_LOW = 6
# the tachometer's face, needle and red band; the needle's tip a lighter grey than its root, so its pixels read as one
# tapering needle (two dark pixels alike read as a black checker beside the red, the Ropeway Station's as a dice's two)
DIAL = ((236, 232, 220), (204, 198, 184))
NEEDLE = (30, 30, 34)
NEEDLE_TIP = (84, 80, 76)
REDLINE = (196, 52, 40)
# polished steel for the rotor's arms (the Hobson rods' brightness), and the buckets' pale steel
POLISHED = ((206, 211, 219), (168, 173, 181), (128, 133, 142), (92, 96, 104))


def front(g):
    """The front: the lamp; under it the tachometer (columns 3..8, rows 9..13) and louvres to its right."""
    img = g.low_front(CENTRIFUGE_LOW)
    g.window(img, 3, 9, 8, 13)
    g.rect(img, 4, 10, 7, 12, DIAL[0])
    g.hline(img, 4, 7, 12, DIAL[1])
    g.put(img, 7, 10, REDLINE)                        # the red band at the top of its scale
    g.put(img, 7, 11, REDLINE)
    g.put(img, 4, 12, NEEDLE)                         # the needle from its pivot at the face's lower left corner up to
    g.put(img, 5, 11, NEEDLE)                         # the red, dark at its root and lighter at its tip, as the Station's
    g.put(img, 6, 10, NEEDLE_TIP)                     # (a dark and a grey pixel alone read as two dots by the red bar)
    g.louvres(img, 10, 12, (9, 11))
    return img


def side(g):
    """Its sides: louvres along the panel's top over the motor, and its hatch below, bolted at two corners."""
    img = g.blank()
    g.low_cabinet(img, CENTRIFUGE_LOW)
    g.louvres(img, 3, 12, (8,))
    g.rect(img, 4, 10, 11, 13, g.DARK_LO)
    g.hline(img, 4, 11, 10, g.DARK_HI)
    g.vline(img, 4, 10, 13, g.DARK_HI)
    g.hline(img, 5, 11, 13, g.DARK_DK)
    g.vline(img, 11, 11, 13, g.DARK_DK)
    for x, y in ((5, 11), (10, 12)):
        g.put(img, x, y, g.STUD_LO)
    return img


def top(g):
    """Its lid: the frame round a dark plate, as the other lower cabinets' (a drain grate drawn in front of the bowl lay
    under its south wall, hidden, and only its lit sill showed - a pale strip in front of the bowl)."""
    img = g.blank()
    g.plan_cabinet(img)
    return img


def bowl(g):
    """
    The bowl's sheet: rows 0..3 its wall seen from outside - the brass rim along the top (row 0), the steel under it, a
    bolt every few pixels along its middle row - rows 4..7 the wall from inside, in shadow, darker toward the floor; row 8
    the rim seen from above, brass; rows 9..15 the dark inside under the rotor.
    """
    img = g.blank()
    hi, mid, lo, dk = g.DRAWN_STEEL
    g.hline(img, 0, 15, 0, g.BRASS_HI)
    g.hline(img, 0, 15, 1, mid)
    g.hline(img, 0, 15, 2, mid)
    g.hline(img, 0, 15, 3, lo)
    for x in (1, 6, 11):
        g.put(img, x, 2, g.STUD)
    for y, c in ((4, lo), (5, dk), (6, dk), (7, g.BAR)):
        g.hline(img, 0, 15, y, c)
    g.hline(img, 0, 15, 8, g.BRASS)
    g.rect(img, 0, 9, 15, 15, g.BAR_SH)
    return img


def rotor(g):
    """
    The rotor's sheet, every part one texel to a pixel (tools/gen_models_centrifuge.py maps each face its own size):
    columns 0..2 rows 0..2 the hub's cap from above, three across as the hub is - brass lit at its upper left round its
    dark nut; columns 8..15 rows 0..3 the hub's side, brass lit at its top; columns 8..15 rows 4..7 the arms, polished
    steel lit along their top; columns 0..7 rows 8..11 a bucket's side, pale steel lit at its rim; columns 0..1 rows 12..14
    plain pale steel, a bucket's top, and columns 2..3 rows 12..14 its dark mouth, laid on that top half a pixel in from
    each edge - a pale rim round a dark mouth at the bucket's own size (an 8x6 picture of one squeezed onto a face under
    two pixels across left its rim a hair); columns 8..15 rows 8..15 plain steel, for undersides. The rest is plain
    brass, unused.
    """
    img = g.blank()
    g.rect(img, 0, 0, 7, 7, g.BRASS)
    cap = {(0, 0): g.BRASS_HI, (1, 0): g.BRASS_HI, (0, 1): g.BRASS_HI, (2, 0): g.BRASS, (0, 2): g.BRASS,
           (1, 1): g.DARK, (2, 1): g.BRASS_LO, (1, 2): g.BRASS_LO, (2, 2): g.BRASS_DK}
    for (x, y), c in cap.items():
        g.put(img, x, y, c)
    for y, c in enumerate((g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK)):
        g.hline(img, 8, 15, y, c)
    for y, c in enumerate(POLISHED):
        g.hline(img, 8, 15, 4 + y, c)
    g.hline(img, 0, 7, 8, g.PALE_HI)
    g.hline(img, 0, 7, 9, g.PALE)
    g.hline(img, 0, 7, 10, g.PALE_LO)
    g.hline(img, 0, 7, 11, g.PALE_DK)
    g.rect(img, 0, 12, 7, 15, g.PALE_LO)
    g.rect(img, 2, 12, 3, 14, g.BAR_SH)               # the mouth, dark
    g.rect(img, 8, 8, 15, 15, POLISHED[2])
    return img


def main(g):
    keep = g.FRONT_KEEP + DIAL + (NEEDLE, NEEDLE_TIP, REDLINE, g.PALE_HI)
    g.save(front(g), g.BLOCK, "centrifuge_front", 520, keep=keep, tuning=g.FRONT_SOFT)
    g.save(side(g), g.BLOCK, "centrifuge_side", 521, tuning=g.FRONT_SOFT)
    g.save(top(g), g.BLOCK, "centrifuge_top", 522, tuning=g.QUIET)
    g.save_exact(bowl(g), g.BLOCK, "centrifuge_bowl")
    g.save_exact(rotor(g), g.BLOCK, "centrifuge_rotor")

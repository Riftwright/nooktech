"""The brick furnaces' ports' textures, run by gen_tec.py at the end of its own (its extras): the Coke Pusher's cylinder,
the Iron Tap's and the Slag Notch's cast plates and their holes lit while they run, and the Coke Oven's chamber seen hot
through its open door (tools/gen_models_ports.py, tools/gen_models_furnace.py). Each sheet drawn where its model's UV
takes it - a plate's in the block's own pixels, as it stands on the face (u its x, v sixteen less its y) - and saved as
drawn: small cast parts are all edge, and texkit's speckle on them read as grit, as on the furnaces' steelwork.
"""
import random

# the furnaces' cast iron (gen_tec_furnace.py's CAST): lit rim, field, shade, dark
CAST = ((88, 86, 88), (72, 70, 72), (44, 42, 44), (30, 29, 30))
SOOT = (10, 9, 9)
SOOT_WALL = (26, 24, 24)
# the clay a tap hole is stopped with between casts: a fired grey-brown
CLAY = ((150, 126, 104), (122, 100, 80), (92, 74, 58))
# slag running: a dull orange, well under the iron's white heat
SLAG_HOT = ((214, 118, 48), (172, 82, 32), (128, 56, 26))
# coke in the chamber, and the fire between it (coke, lit and shaded)
COKE = ((86, 54, 40), (62, 40, 32), (42, 28, 24))


def cylinder(g):
    """
    The pusher's cylinder, black iron shaded round across its ten rows (rows 0..9: dark at either edge, lit a third of
    the way down, where the sky catches it), the same all along its length, faintly mottled as the Long Hopper's pipe is.
    """
    rng = random.Random(9101)
    hi = (92, 96, 104)
    rows = (g.IRON[3], g.IRON[1], hi, g.IRON[0], g.IRON[0], g.IRON[1], g.IRON[1], g.IRON[2], g.IRON[2], g.IRON[3])
    img = g.blank()
    for y in range(16):
        c = rows[y] if y < len(rows) else g.IRON[2]
        for x in range(16):
            roll = rng.random()
            g.put(img, x, y, g.fleck(c, 4) if roll < 0.1 else g.fleck(c, -3) if roll < 0.2 else c)
    return img


def cast_plate(g, img, x0, y0, x1, y1):
    """A cast plate's field and raised rim, lit along its top and left, shaded along its foot and right."""
    g.rect(img, x0, y0, x1, y1, CAST[2])
    g.hline(img, x0, x1, y0, CAST[1])
    g.vline(img, x0, y0, y1, CAST[1])
    g.hline(img, x0 + 1, x1, y1, CAST[3])
    g.vline(img, x1, y0 + 1, y1, CAST[3])


def bolt(g, img, x, y):
    g.put(img, x, y, g.STUD_HI)


def iron_tap_plate(g):
    """
    The Iron Tap's plate (columns 3..12, rows 2..12): cast iron, a bolt at each corner, and over its tap hole (columns
    6..9, rows 8..10) a raised arch; the hole sooted round its rim and stopped with clay.
    """
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, CAST[2])
    cast_plate(g, img, 3, 2, 12, 12)
    for x, y in ((4, 3), (11, 3), (4, 11), (11, 11)):
        bolt(g, img, x, y)
    # the arch over the hole, and its jambs down either side
    g.hline(img, 6, 9, 6, CAST[0])
    g.hline(img, 6, 9, 7, CAST[3])
    for y in range(7, 11):
        g.put(img, 5, y, CAST[1])
        g.put(img, 10, y, CAST[3])
    # the hole: sooted round its rim, the clay plug in it
    for x in range(6, 10):
        for y in range(8, 11):
            g.put(img, x, y, SOOT)
    for (x, y), c in (((7, 8), CLAY[0]), ((8, 8), CLAY[1]), ((6, 9), CLAY[1]), ((7, 9), CLAY[1]), ((8, 9), CLAY[1]),
                      ((9, 9), CLAY[2]), ((7, 10), CLAY[2]), ((8, 10), CLAY[2])):
        g.put(img, x, y, c)
    g.put(img, 6, 8, SOOT_WALL)
    return img


def iron_tap_hole_lit(g):
    """The tap hole while it runs (columns 6..9, rows 8..10): the iron's white heat in its middle, orange to its rim."""
    img = g.blank()
    for x in range(6, 10):
        for y in range(8, 11):
            edge = x in (6, 9) or y in (8, 10)
            corner = x in (6, 9) and y in (8, 10)
            g.put(img, x, y, g.FIRE[2] if corner else g.FIRE[1] if edge else g.FIRE[0])
    return img


def slag_notch_plate(g):
    """
    The Slag Notch's plate (columns 4..11, rows 2..9): a copper cooling ring - the water-cooled notch a real furnace's
    slag runs out of - lit along its top and left, its corners cut back to the iron behind it, two brass water nipples on
    its top, and its small notch (columns 7..8, rows 6..8) sooted in a recess.
    """
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, CAST[2])
    # a cast plate as the tap's, the ring set in it: copper all over the plate read as an orange sticker on the brick
    cast_plate(g, img, 4, 2, 11, 9)
    # the ring, its copper dulled by the heat, lit only along its top and left, its corners rounded off into the iron
    g.rect(img, 5, 3, 10, 8, g.COPPER_LO)
    g.hline(img, 6, 9, 3, g.COPPER)
    g.vline(img, 5, 4, 7, g.COPPER)
    g.hline(img, 6, 9, 8, g.COPPER_DK)
    g.vline(img, 10, 4, 7, g.COPPER_DK)
    for x, y in ((5, 3), (10, 3), (5, 8), (10, 8)):
        g.put(img, x, y, CAST[2])
    # the notch in its middle, sooted
    for x in (7, 8):
        for y in (5, 6, 7):
            g.put(img, x, y, SOOT)
    g.put(img, 7, 5, SOOT_WALL)
    return img


def slag_notch_hole_lit(g):
    """The notch while slag runs (columns 7..8, rows 5..7): its dull orange."""
    img = g.blank()
    for x in (7, 8):
        for y in (5, 6, 7):
            g.put(img, x, y, SLAG_HOT[0] if y == 6 else SLAG_HOT[1] if x == 7 else SLAG_HOT[2])
    return img


def coke_oven_opening(g):
    """
    The Coke Oven's chamber seen through a door open for a push, drawn at full light: the coke cake glowing, dark lumps
    lit along their upper edges, the fire between them - a red heat, under the Blast Furnace's charge's yellow.
    """
    rng = random.Random(9133)
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.FIRE[2])
    for x, y in ((2, 3), (9, 1), (13, 6), (5, 9), (11, 12), (1, 13), (7, 5)):
        g.put(img, x, y, g.FIRE[1])
    lumps = ((0, 0, 3, 2), (4, 0, 4, 3), (9, 2, 3, 2), (13, 0, 3, 3), (0, 3, 2, 3), (3, 4, 3, 2), (8, 4, 4, 3), (13, 4, 2, 2),
             (1, 7, 3, 3), (6, 7, 2, 2), (9, 8, 3, 3), (13, 8, 3, 2), (0, 11, 3, 2), (4, 10, 4, 3), (12, 11, 2, 3),
             (2, 14, 4, 2), (7, 14, 3, 2), (10, 13, 2, 3), (14, 14, 2, 2))
    for lx, ly, w, h in lumps:
        for dx in range(w):
            for dy in range(h):
                top = dy == 0
                c = COKE[0] if top else COKE[2] if dy == h - 1 else COKE[1]
                if rng.random() < 0.1:
                    c = g.fleck(c, 6)
                g.put(img, (lx + dx) % 16, (ly + dy) % 16, c)
    return img


def main(g):
    b = g.BLOCK
    g.save_exact(cylinder(g), b, "coke_pusher_cylinder")
    g.save_exact(iron_tap_plate(g), b, "iron_tap_plate")
    g.save_exact(iron_tap_hole_lit(g), b, "iron_tap_hole_lit")
    g.save_exact(slag_notch_plate(g), b, "slag_notch_plate")
    g.save_exact(slag_notch_hole_lit(g), b, "slag_notch_hole_lit")
    g.save_exact(coke_oven_opening(g), b, "coke_oven_opening")
    print("furnace port textures written")

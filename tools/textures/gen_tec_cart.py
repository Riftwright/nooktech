"""The Hand Truck's textures, run by gen_tec.py's main() with that module (its models: tools/gen_models_cart.py).

Its frame is the catwalk's steel (gen_tec_steel.CAT_*: the add-on's bare structural steel, its rails, posts and ladders),
one even tone with the rolled steel's grain along it - its bars are a pixel or two across, each face taking the patch
of the sheet at its place in the model, so the sheet is plain and the model's faces' own light gives them their form.
The toe plate's top is tread plate in the same steel: raised bars set crosswise in alternate rows, each lit on its upper
edge and shaded under it. The tyres and the handle's grip are black rubber, a little warm, the tread grooved across
every other row; the wheel's face is the tyre's ring round a pressed steel disc, lit at its upper left, four bolt
heads round the hub's hole.

The item is the truck stood upright side-on, its toe plate forward to the right as a hand truck is drawn: the near rail
lit down its left edge, the loop handle bent back at its top with its rubber grip, the wheel behind the rail's foot -
its tyre round a steel hub - and the toe plate out along the bottom, a lip at its front edge. Ringed as vanilla rings
its items.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_cart as s; s.main(g)"
"""
import math

from PIL import Image

import itemkit
import gen_tec_steel as steel

CLEAR = (0, 0, 0, 0)
LIT, MID, SH, DK = steel.CAT_LIT, steel.CAT_MID, steel.CAT_SH, steel.CAT_DK
BODY = (96, 100, 107)  # between the catwalk steel's lit and mid: the frame's one tone
# black rubber, a little warm: its lit edge, its body, a groove
RUBBER_HI, RUBBER, RUBBER_DK = (62, 60, 60), (38, 37, 38), (22, 21, 22)


def frame_steel():
    """The frame's sheet: one tone, the rolled grain along it (main)."""
    img = Image.new("RGBA", (16, 16), BODY + (255,))
    return img


def tread_plate():
    """
    The toe plate's top: tread plate - short raised bars, three pixels long, crosswise to the plate in alternate rows
    (each row's bars a half step on from the last's), lit along their upper edge, shaded on the row under them, on the
    frame's tone.
    """
    img = Image.new("RGBA", (16, 16), BODY + (255,))
    for row in range(0, 16, 4):
        shift = 0 if (row // 4) % 2 == 0 else 2
        for start in range(shift, 16 + shift, 4):
            for i in range(3):
                x = (start + i) % 16
                steel.put(img, x, row, LIT)
                steel.put(img, x, (row + 1) % 16, MID)
                steel.put(img, x, (row + 2) % 16, SH)
    return img


def tyre():
    """The tyres' tread and the grip: black rubber grooved across every other row, lit faintly on the row over each groove."""
    img = Image.new("RGBA", (16, 16), RUBBER + (255,))
    for y in range(16):
        c = RUBBER_DK if y % 2 == 1 else RUBBER_HI if y % 4 == 0 else RUBBER
        for x in range(16):
            steel.put(img, x, y, c)
    return img


def wheel_face():
    """
    The wheel's face, its middle at the sheet's (8, 8) where the model's wheel takes it: a pressed steel disc out to three
    pixels - lit at its upper left and shaded at its lower right, a ring of four lightening holes round the hub - inside
    the tyre's black rubber ring, a pixel wide, its edge lit at the upper left. Rubber outside, never seen (the model cuts
    it round). A disc mostly rubber read, side on, as a black cog.
    """
    img = Image.new("RGBA", (16, 16), RUBBER + (255,))
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - 8, y + 0.5 - 8
            r = math.hypot(dx, dy)
            light = -(dx + dy) / max(r, 0.01)  # toward the upper left
            if r <= 3.0:
                c = LIT if light > 0.55 and r > 1.6 else SH if light < -0.55 and r > 1.6 else BODY
                steel.put(img, x, y, c)
            elif r <= 4.2:
                steel.put(img, x, y, RUBBER_HI if light > 0.6 else RUBBER_DK if light < -0.7 else RUBBER)
    for x, y in ((6, 6), (9, 6), (6, 9), (9, 9)):
        steel.put(img, x, y, DK)
    return img


# the item's colours: S rail lit, d rail shaded, P plate top, p plate underside, L lip, K/k grip lit and shaded, T/t/o the
# tyre lit, plain and in shadow, H/h the hub lit and shaded, b the bracket
ITEM_PALETTE = {"S": LIT, "d": MID, "P": LIT, "p": SH, "L": MID, "K": RUBBER_HI, "k": RUBBER, "T": (88, 86, 86), "t": (46, 45, 46),
                "o": RUBBER_DK, "H": LIT, "h": SH, "b": MID}


def item_rows():
    """
    The icon's pixels: the rail up the middle, its loop handle bent back over the wheel with the grip on it, the toe plate
    out to the right along the bottom with its lip, and the wheel behind the rail's foot, seven across - its tyre lit at
    its upper left and in shadow at its lower right, a steel hub lit the same way round a dark axle - so it reads round at
    an inventory's size (drawn smaller and all in rubber black, it was a blot by the rail, and the icon an L).
    """
    grid = [["."] * 16 for _ in range(16)]

    def put(x, y, ch):
        if 0 <= x < 16 and 0 <= y < 16:
            grid[y][x] = ch

    for y in range(1, 15):
        put(8, y, "S")
        put(9, y, "d")
    for x in range(4, 8):
        put(x, 1, "K")
        put(x, 2, "k")
    put(3, 2, "K")
    for x in range(10, 15):
        put(x, 13, "P")
    for x in range(8, 15):
        put(x, 14, "p")
    put(14, 12, "L")
    put(6, 11, "b")
    put(7, 11, "b")
    cx, cy = 4.5, 11.0
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = math.hypot(dx, dy)
            lit = -(dx + dy) / max(r, 0.01)
            if r <= 1.6:
                put(x, y, "o" if r < 0.75 else "H" if lit > 0.3 else "h")
            elif r <= 3.7:
                put(x, y, "T" if lit > 0.5 and r > 2.6 else "o" if lit < -0.75 and r > 2.6 else "t")
    return itemkit.check(["".join(row) for row in grid])


def item():
    return itemkit.sprite(item_rows(), ITEM_PALETTE)


def main(g):
    b = g.BLOCK
    g.save_exact(steel.rolled_grain(frame_steel(), 731, "y", 4), b, "hand_truck_steel")
    g.save_exact(steel.rolled_grain(tread_plate(), 732, "x", 3), b, "hand_truck_plate")
    g.save_exact(tyre(), b, "hand_truck_tyre")
    g.save_exact(wheel_face(), b, "hand_truck_wheel")
    g.save_exact(item(), g.ITEM, "hand_truck")

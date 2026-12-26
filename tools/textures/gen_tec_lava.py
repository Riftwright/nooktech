"""The lava line's textures - the Lava Pipe's and the Lava Tank's - run by gen_tec.py at the end of its own (its extras).

The Lava Pipe is drawn for Nookworks' pipe models, as its Copper Pipe is (the windows those models take: the barrel's
columns 4..11, the collar's rows 6..7, the bore's and the collar's faces 3..12): steel outside, firebrick inside.
- its barrel: heat-darkened steel shaded round as a tube, and in the middle of each length a sight port - a round glass
  in a ring of firebrick, lit from its upper left as every hole in the steelworks is, never evenly (a ring lit evenly
  round a dark middle reads as an eye: the texture review, 2026-11-04) - where the lava shows while it runs
  (tools/gen_models_lava.py lights the glass with the game's own lava);
- its collar: a band of the add-on's pale steel, lit along its top, a rivet at each end - bright bands on a dark pipe,
  where Nookworks' Mercury Pipe is a pale pipe in dark bands;
- its bore, and the face of each collar: a steel flange bolted at its corners round the firebrick lining and the hole;
- the flange of an arm set to pull: a square steel plate bolted at its corners.

The Lava Tank is the Large Experience Tank's kin (gen_tec_xp.py: the add-on's steel, angle-steel posts at its corners,
a tall window in each side which its liquid's quad fills from the foot) and told from it at a glance, empty too: a course
of firebrick round its top and its foot where the other has steel rims, and its windows framed in firebrick. Four sides
by which courses show - a tank alone has both, the lowest of a stack its foot's, the highest its top's, one between
neither, a seam where they meet - and an end: a steel plate, a ring of firebrick, a bolted hatch.

The firebrick is the steelworks' own (gen_tec.py's BRICK, the ring round the Blast Furnace's tap hole). The lava itself
is the game's own texture, referenced by the models. Saved as drawn; nothing random but a seeded mottle.

Alone:  python tools/textures/gen_tec_lava.py OUT_DIR   writes the textures into OUT_DIR, and a sheet of them enlarged.
"""
import random
import sys
from pathlib import Path

from PIL import Image

CLEAR = (0, 0, 0, 0)
# the Block of Steel's tones (gen_tec_xp's)
LIT, PLATE_HI, PLATE, PLATE_LO = (174, 179, 186), (145, 150, 157), (137, 142, 149), (127, 132, 139)
SHADE, DARK = (110, 114, 120), (65, 68, 73)
SEAM_IN, SEAM_OUT = (94, 98, 104), (159, 164, 170)
RIVET, RIVET_SH = (200, 204, 209), (78, 81, 86)
# heat-darkened steel, across a tube: its edge, its lit line, the light beside that, its body, its shaded side
TUBE_EDGE, TUBE_LIT, TUBE_HI, TUBE, TUBE_LO = (52, 54, 59), (128, 131, 138), (100, 103, 110), (84, 87, 93), (68, 70, 76)
# firebrick: lit, body, shaded, and the dark of a joint (gen_tec.py's BRICK)
BRICK_HI, BRICK, BRICK_LO, BRICK_DK = (176, 86, 62), (146, 64, 46), (110, 46, 34), (78, 34, 26)
# empty glass over a hot lining: dark and warm, a glint at its upper left
GLASS, GLASS_LO, GLINT, GLINT_LO = (32, 23, 21), (21, 15, 14), (86, 66, 58), (56, 42, 38)
BORE = (12, 11, 12)


def put(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), tuple(c[:3]) + (255,))


def fleck(c, step):
    return tuple(max(0, min(255, v + step)) for v in c)


def mottled(img, seed, light=4, dark=-4):
    """Each pixel now and then a step lighter or darker, so a flat face is not dead flat (as the Long Hopper's pipe)."""
    rng = random.Random(seed)
    for y in range(img.height):
        for x in range(img.width):
            roll = rng.random()
            r, g, b, a = img.getpixel((x, y))
            if a and roll < 0.24:
                put(img, x, y, fleck((r, g, b), light if roll < 0.12 else dark))
    return img


# ---------------------------------------------------------------- the Lava Pipe

# the sight port in the middle of the core's window (rows and columns 5..10): its glass a round of twelve, its ring of
# firebrick a pixel wide round it (two at its diagonals, so it stays whole where it steps round a corner)
PORT_GLASS = tuple((x, y) for y in range(6, 10) for x in range(6, 10) if (x, y) not in ((6, 6), (9, 6), (6, 9), (9, 9)))
PORT_RING = tuple((x, y) for y in range(5, 11) for x in range(5, 11)
                  if (x, y) not in PORT_GLASS and (x, y) not in ((5, 5), (10, 5), (5, 10), (10, 10)))


def barrel():
    """The barrel: dark steel shaded round across columns 4..11, the same down its whole length, and the sight port: its
    ring lit at its upper left and falling into shade toward its lower right, its glass dark, a glint at its upper left."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    across = (TUBE_EDGE, TUBE_LIT, TUBE_HI, TUBE, TUBE, TUBE, TUBE_LO, TUBE_EDGE)
    for y in range(16):
        for x in range(16):
            put(img, x, y, across[x - 4] if 4 <= x <= 11 else TUBE)
    mottled(img, 4127, 3, -3)
    for x, y in PORT_RING:
        put(img, x, y, BRICK_HI if x + y <= 12 else BRICK_LO if x + y >= 18 else BRICK)
    for x, y in PORT_GLASS:
        put(img, x, y, GLASS if x + y <= 15 else GLASS_LO)
    put(img, 7, 6, GLINT)
    put(img, 6, 7, GLINT_LO)
    return img


def collar():
    """The band at each joint (rows 6..7, the ring's two pixels, taken at four turns): pale steel lit along its top, a
    rivet at each end, set evenly."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, PLATE)
    mottled(img, 4129)
    for x in range(16):
        put(img, x, 6, LIT)
        put(img, x, 7, SHADE)
    for bolt in (4, 11):
        put(img, bolt, 6, RIVET)
        put(img, bolt, 7, RIVET_SH)
    return img


def bore():
    """The bore where a run ends, and each collar's face (rows and columns 3..12): a steel flange lit at its top and
    left, a bolt at each corner, the firebrick lining round the hole - its upper and left walls in shadow, its lower and
    right catching the light, as a hole's are."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, PLATE)
    mottled(img, 4131)
    for i in range(3, 13):
        put(img, i, 3, LIT)
        put(img, 3, i, LIT)
    for i in range(4, 13):
        put(img, i, 12, SHADE)
        put(img, 12, i, SHADE)
    for i in range(5, 11):
        put(img, i, 5, BRICK_LO)
        put(img, 5, i, BRICK_LO)
    for i in range(6, 11):
        put(img, i, 10, BRICK_HI)
        put(img, 10, i, BRICK_HI)
    put(img, 5, 10, BRICK)
    put(img, 10, 5, BRICK)
    for y in range(6, 10):
        for x in range(6, 10):
            put(img, x, y, BORE)
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
        put(img, x, y, RIVET)
    return img


def flange():
    """A pulling arm's flange against the block it draws from (rows and columns 2..13, and the strips at 0..1 and 14..15
    for its edges): a square steel plate lit at its top and left, bolted at its corners."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, PLATE_HI if x < 2 else SHADE if x > 13 else PLATE)
    mottled(img, 4133)
    for i in range(2, 14):
        put(img, i, 2, LIT)
        put(img, 2, i, LIT)
    for i in range(3, 14):
        put(img, i, 13, SHADE)
        put(img, 13, i, SHADE)
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
        put(img, x, y, RIVET)
        put(img, x, y + 1, RIVET_SH)
    return img


# ---------------------------------------------------------------- the Lava Tank

def course(img, y, joints):
    """A course of firebrick three rows deep from row {@code y}, between the posts (columns 3..12): lit along its top,
    a joint's dark line under it, upright joints at {@code joints}."""
    for x in range(3, 13):
        put(img, x, y, BRICK_HI)
        put(img, x, y + 1, BRICK)
        put(img, x, y + 2, BRICK_DK)
    for x in joints:
        put(img, x, y, BRICK_LO)
        put(img, x, y + 1, BRICK_DK)


def side(top_course, bottom_course):
    """A side: its posts, its courses of firebrick where it shows them (a seam where another tank meets it), its plate
    and its window framed in firebrick."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        c = PLATE_HI if y < 5 else PLATE if y < 11 else PLATE_LO
        for x in range(16):
            put(img, x, y, c)
    # the angle-steel posts at its corners, running the full height (on into the next tank's)
    for y in range(16):
        put(img, 0, y, LIT)
        put(img, 1, y, PLATE_HI)
        put(img, 2, y, SEAM_IN)
        put(img, 13, y, SEAM_OUT)
        put(img, 14, y, SHADE)
        put(img, 15, y, DARK)
    if top_course:
        course(img, 0, (7,))
    else:
        for x in range(3, 13):  # a weld seam where the tank on it meets it
            put(img, x, 0, SEAM_OUT)
    if bottom_course:
        course(img, 13, (5, 10))
    else:
        for x in range(3, 13):
            put(img, x, 15, SEAM_IN)
    # the window's frame of firebrick: its upper and left walls in shadow, its sill and right wall catching the light
    for y in range(2, 14):
        put(img, 4, y, BRICK_LO)
        put(img, 11, y, BRICK_HI)
    for x in range(4, 12):
        put(img, x, 2, BRICK_DK)
        put(img, x, 13, BRICK_HI)
    put(img, 4, 13, BRICK)
    put(img, 11, 2, BRICK)
    # the glass, darker at its foot, two short streaks of light on the slant at its upper left (as the other tank's)
    for y in range(3, 13):
        for x in range(5, 11):
            put(img, x, y, GLASS if y < 10 else GLASS_LO)
    for x, y in ((7, 4), (6, 5), (5, 6)):
        put(img, x, y, GLINT)
    for x, y in ((10, 4), (9, 5)):
        put(img, x, y, GLINT_LO)
    # rivets on the posts, two a side
    for y in (5, 10):
        put(img, 1, y, RIVET)
        put(img, 1, y + 1, RIVET_SH)
        put(img, 14, y, RIVET)
        put(img, 14, y + 1, RIVET_SH)
    return img


def end():
    """An end: the steel rim, a ring of firebrick inside it two wide, its joints staggered, and in the middle a steel
    hatch lit at its top and left, bolted at its corners, a bar across it to lift it by."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, PLATE)
    for i in range(16):
        put(img, i, 0, LIT)
        put(img, 0, i, LIT)
    for i in range(1, 16):
        put(img, i, 15, DARK)
        put(img, 15, i, DARK)
    for i in range(1, 15):
        put(img, i, 1, PLATE_HI)
        put(img, 1, i, PLATE_HI)
    for i in range(2, 15):
        put(img, i, 14, SHADE)
        put(img, 14, i, SHADE)
    # the firebrick ring (rows and columns 2..13, two wide): its outer row lit, its inner one shaded toward the hatch
    for i in range(2, 14):
        for ring in (2, 3, 12, 13):
            tone = BRICK_HI if ring == 2 else BRICK if ring in (3, 12) else BRICK_LO
            put(img, i, ring, tone)
            put(img, ring, i, tone)
    for i, ring in ((5, 2), (10, 2), (7, 3), (5, 13), (10, 13), (8, 12)):
        put(img, i, ring, BRICK_DK)
        put(img, ring, i, BRICK_DK)
    # the hatch
    for y in range(4, 12):
        for x in range(4, 12):
            put(img, x, y, PLATE_HI if y < 8 else PLATE)
    for i in range(4, 12):
        put(img, i, 4, LIT)
        put(img, 4, i, LIT)
    for i in range(5, 12):
        put(img, i, 11, SHADE)
        put(img, 11, i, SHADE)
    for x, y in ((5, 5), (10, 5), (5, 10), (10, 10)):
        put(img, x, y, RIVET)
    for x in range(6, 10):
        put(img, x, 7, DARK)
        put(img, x, 8, SEAM_IN)
    return img


TEXTURES = (("lava_pipe", barrel), ("lava_pipe_collar", collar), ("lava_pipe_end", bore), ("lava_pipe_flange", flange),
            ("lava_tank_side", lambda: side(True, True)), ("lava_tank_side_lower", lambda: side(False, True)),
            ("lava_tank_side_upper", lambda: side(True, False)), ("lava_tank_side_middle", lambda: side(False, False)),
            ("lava_tank_end", end))


def main(g):
    for name, draw in TEXTURES:
        g.save_exact(draw(), g.BLOCK, name)
    print("the lava line's textures written")


if __name__ == "__main__":
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    scale = 12
    sheet = Image.new("RGBA", ((16 * scale + 8) * len(TEXTURES) + 8, 16 * scale + 16), (40, 42, 46, 255))
    for i, (name, draw) in enumerate(TEXTURES):
        img = draw()
        img.save(out / f"{name}.png")
        sheet.paste(img.resize((16 * scale, 16 * scale), Image.NEAREST), (8 + i * (16 * scale + 8), 8))
    sheet.save(out / "sheet.png")
    print("written to", out)

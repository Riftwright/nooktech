"""The Large Experience Tank's textures, run by gen_tec.py at the end of its own (its extras).

The add-on's steel (the Block of Steel's plate and rivets, lit at its top and left): a riveted vessel between angle-steel
corner posts, a rim round its top and bottom, and a tall window in each side - a dark glass in a bezel, which the
liquid's quad fills from the foot (tools/gen_models_xp.py). Four sides by which rims show: a tank alone has both, the
lowest of a stack its foot's, the highest its top's, one between neither - a seam where they meet - so a column reads as
one vessel. Its ends a plate with a bolted manhole. The liquid is drawn here too, Nookworks' liquid experience's greens
(its gauge's ramp, matched by eye, drawn anew): a bright meniscus, then the body lit along its left with a few rising
beads.
"""
from PIL import Image

CLEAR = (0, 0, 0, 0)
# the Block of Steel's tones (gen_tec_steel.steel_block)
LIT, PLATE_HI, PLATE, PLATE_LO = (174, 179, 186), (145, 150, 157), (137, 142, 149), (127, 132, 139)
SHADE, DARK = (110, 114, 120), (65, 68, 73)
SEAM_IN, SEAM_OUT = (94, 98, 104), (159, 164, 170)
RIVET, RIVET_SH = (200, 204, 209), (78, 81, 86)
# the manhole's cover where it faces the light: its own tone, a step over the plate's lit band, so the bands stop at it
COVER_HI = (150, 155, 162)
# the window's empty glass, dark with a glint, as Nookworks' gauge's glass is; and a softer glint beside it
GLASS, GLASS_LO, GLINT = (22, 30, 26), (14, 20, 17), (58, 72, 64)
GLINT_LO = (40, 52, 46)
# liquid experience: meniscus, then lit to shaded across the window, and a bead
LIQUID = ((226, 255, 150), (164, 234, 84), (124, 204, 52), (104, 184, 42), (72, 142, 30))
BEAD = (206, 250, 124)


def put(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), tuple(c[:3]) + (255,))


def side(top_rim, bottom_rim):
    """A side: its posts, its rims where it shows them (a seam where another tank meets it), its plate and its window."""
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
    if top_rim:
        for x in range(16):
            put(img, x, 0, LIT)
            put(img, x, 1, PLATE_HI)
            put(img, x, 2, SEAM_IN)
        put(img, 15, 0, SHADE)
    else:
        for x in range(2, 14):  # a weld seam where the tank on it meets it
            put(img, x, 0, SEAM_OUT)
    if bottom_rim:
        for x in range(16):
            put(img, x, 13, SEAM_OUT)
            put(img, x, 14, SHADE)
            put(img, x, 15, DARK)
        put(img, 0, 14, PLATE)
        put(img, 0, 15, SHADE)
    else:
        for x in range(2, 14):
            put(img, x, 15, SEAM_IN)
    # the window's bezel: its upper and left walls in shadow, lower and right catching the light
    for y in range(2, 14):
        put(img, 4, y, SEAM_IN)
        put(img, 11, y, SEAM_OUT)
    for x in range(4, 12):
        put(img, x, 2, SEAM_IN)
        put(img, x, 13, SEAM_OUT)
    # the glass, darker at its foot; at its upper left two short parallel streaks of light on the slant, as vanilla's
    # glass draws its glints, the second shorter and softer (an L of three pixels and a dash under it read as letters on
    # the glass). Two clear diagonals lie between them: one apart, their five pixels made a checker that read as a dotted
    # zigzag smudge in a stacked tank, not as two streaks.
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
    """An end: the plate, its edges bevelled, a raised manhole in its middle - a groove round it, dark all the way round
    and a step lighter where it faces the light, its rim lit at the upper left and shaded at the lower right - its cover
    its own tone, lit across its upper left, four bolts on it inside the rim, the one in shade dimmer. The 0.3.0 rim was a
    step off the plate and each rivet had a dark partner beside it: the lid read as a smudged compass star of specks; a
    rim only a shade off the plate where it turned from lit to shaded, with a shadow on the lower right alone and a cover
    in the plate's own band tones, showed two loose arcs with the plate's bands running through them, not a closed lid."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, PLATE_HI if y < 6 else PLATE if y < 11 else PLATE_LO)
    for i in range(16):
        put(img, i, 0, LIT)
        put(img, 0, i, LIT)
        put(img, i, 15, DARK)
        put(img, 15, i, DARK)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            d = (dx * dx + dy * dy) ** 0.5
            if 4.6 <= d < 5.4:  # the groove round the manhole, lighter where it faces the light
                put(img, x, y, SHADE if dx + dy <= -3 else SEAM_IN)
            elif 3.6 <= d < 4.6:  # its rim
                put(img, x, y, LIT if dx + dy < -1 else SHADE if dx + dy > 1 else SEAM_OUT)
            elif d < 3.6:  # its cover
                put(img, x, y, COVER_HI if dx + dy < 0 else PLATE_HI)
    for x, y in ((5, 5), (10, 5), (5, 10)):
        put(img, x, y, RIVET)
    put(img, 10, 10, SEAM_OUT)
    return img


def liquid():
    """The liquid in a window: six columns used, its meniscus on top, lit along its left, beads rising in it."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    across = (LIQUID[1], LIQUID[2], LIQUID[2], LIQUID[3], LIQUID[3], LIQUID[4])
    for y in range(16):
        for x in range(16):
            put(img, x, y, across[x % 6])
    for x in range(16):
        put(img, x, 0, LIQUID[0])
    for x, y in ((2, 3), (4, 6), (1, 8), (3, 11), (4, 14)):
        put(img, x, y, BEAD)
    return img


def main(g):
    block = g.BLOCK
    g.save_exact(side(True, True), block, "large_experience_tank_side")
    g.save_exact(side(False, True), block, "large_experience_tank_side_lower")
    g.save_exact(side(True, False), block, "large_experience_tank_side_upper")
    g.save_exact(side(False, False), block, "large_experience_tank_side_middle")
    g.save(end(), block, "large_experience_tank_end", 915, tuning=g.FRONT_SOFT)  # finished since texkit.shade (2026-11-05)
    g.save_exact(liquid(), block, "large_experience_tank_liquid")
    print("Large Experience Tank's textures written")

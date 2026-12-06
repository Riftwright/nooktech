"""The Solar Trough's textures (2026-12-01, settled 2026-12-02), run by gen_tec.py at the end of its own (its extras).

- Its mirror: silvered glass, a neutral silver with a darker band toward one edge, two long glints across it on the slant
  and a dark seam where strips of it meet (tools/gen_models_solar.py lays it along each strip of the trough). No colour of
  its own: the game tints it with the sky it shows (SolarTroughBlockEntity#mirrorTint; the user, 2026-12-02 - a clear
  day's blue painted in looked wrong in rain, at dusk and at night).
- Its back: the add-on's steel with two ribs along it, as a mirror's frame is stiffened.
- Its receiver tube: a glass tube with a blackened copper absorber down its middle, a highlight along its top.
- Its engine housing: dark steel with cooling fins across it and a brass maker's plate - the engine and dynamo the
  gathered heat drives.
"""
from PIL import Image

CLEAR = (0, 0, 0, 0)
# neutral, for the sky's tint to colour: light to darker across it, and the darker band toward its far edge
# (a little under white, so its glints still show through the tint)
MIRROR = ((236, 236, 237), (226, 226, 228), (216, 216, 218), (206, 206, 209), (196, 196, 200))
FAR = (180, 180, 184)
GLINT = (255, 255, 255)
SEAM = (98, 99, 103)
LIT, PLATE_HI, PLATE, PLATE_LO = (174, 179, 186), (145, 150, 157), (137, 142, 149), (127, 132, 139)
SHADE, DARK = (110, 114, 120), (65, 68, 73)
BRASS_HI, BRASS, BRASS_LO, BRASS_DK = (238, 204, 116), (200, 156, 68), (146, 106, 42), (96, 66, 26)
COPPER_DK = (98, 48, 30)
TUBE_GLASS, TUBE_LO, TUBE_HI, ABSORBER = (52, 64, 72), (34, 42, 48), (150, 176, 190), (40, 26, 20)
HOUSING, HOUSING_HI, HOUSING_LO, HOUSING_DK = (78, 82, 90), (104, 108, 116), (60, 63, 70), (40, 42, 47)


def put(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), tuple(c[:3]) + (255,))


def mirror():
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            # silver, lighter to darker across it, a darker band toward its far edge
            band = min(4, (x + y // 3) // 4)
            put(img, x, y, MIRROR[band])
            if x >= 13:
                put(img, x, y, FAR if (x + y) % 3 else MIRROR[4])
    for i in range(16):
        put(img, i, 0, SEAM)
        put(img, i, 15, SEAM)
    # two long glints on the slant
    for i in range(10):
        put(img, 2 + i, 12 - i, GLINT)
    for i in range(5):
        put(img, 8 + i, 13 - i, MIRROR[0])
    return img


def back():
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, PLATE_HI if y < 5 else PLATE if y < 11 else PLATE_LO)
    for x in range(16):
        for rib in (4, 11):
            put(img, x, rib, LIT)
            put(img, x, rib + 1, SHADE)
    return img


def tube():
    """Along its length left to right: the glass, darker at its foot, the absorber down its middle rows, a highlight."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, TUBE_GLASS if y < 8 else TUBE_LO)
    for x in range(16):
        put(img, x, 0, TUBE_HI)
        put(img, x, 1, TUBE_GLASS)
        for y in (6, 7, 8, 9):
            put(img, x, y, ABSORBER if y in (7, 8) else COPPER_DK)
        if x % 4 == 0:
            put(img, x, 7, COPPER_DK)
    return img


def engine():
    """The housing: dark steel, cooling fins across it, a small brass plate, its edges lit at the top and left."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, HOUSING)
    for y in range(2, 14, 2):
        for x in range(1, 15):
            put(img, x, y, HOUSING_HI)
            put(img, x, y + 1, HOUSING_DK)
    for i in range(16):
        put(img, i, 0, HOUSING_HI)
        put(img, 0, i, HOUSING_HI)
        put(img, i, 15, HOUSING_DK)
        put(img, 15, i, HOUSING_DK)
    for x in range(5, 11):
        for y in range(6, 10):
            put(img, x, y, BRASS if y < 9 else BRASS_LO)
    for x in range(5, 11):
        put(img, x, 6, BRASS_HI)
    put(img, 6, 7, BRASS_DK)
    put(img, 9, 8, BRASS_DK)
    return img


def main(g):
    block = g.BLOCK
    g.save_exact(mirror(), block, "solar_trough_mirror")
    g.save_exact(back(), block, "solar_trough_back")
    g.save_exact(tube(), block, "solar_trough_tube")
    g.save_exact(engine(), block, "solar_trough_engine")
    print("the Solar Trough's textures written")

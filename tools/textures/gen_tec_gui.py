"""The add-on's own gauge icons for its machine screens: textures/gui/tec_icons.png, 32x16 - four 8x8 icons on the top
row, the second row the same dimmed for a tank with nothing in it (as bright as Nookworks' dimmed icons: dimmed()), as
Nookworks' gauge icons are laid out (and drawn: an outline in its icons' near-black, a body, a lit side and a shaded
one, top-left light).

- coal tar: a black drop drawn out into a long neck, as tar strings off whatever it drips from - its body nearly black
  with a brown cast, one bright fleck of gloss at its top left: thick and sticky, never another oil;
- creosote oil: a plain drop in the liquid's dark olive-brown, a lit edge and one gleam - thin oil, as Nookworks' oils
  are drops;
- benzene: a clear drop in its pale greyed straw, lit at its top left and again low at its right, where the light that
  came through it gathers, as through a glass bead - a liquid seen through, beside the creosote's opaque one;
- lava (the Arc Furnace's, melted out of stone; the Generator's, with the add-on): a drop of the game's own lava, orange
  with a yellow-hot heart low in it and a dark crust cooling at its foot - lit from inside, where the oils are lit from
  the top left.

The Dye Works' methanol had a fourth, a cold blue-white drop, while Nookworks had no methanol liquid; since it has one
(its next version, NEEDS_FROM_NOOKWORKS.md 19) the gauge is drawn with Nookworks' own methanol icon and colour, as its
Vacuum Distiller's and Stirring Tank's are (client.TecIcons), and the drop is gone from the sheet.

Nookworks' liquid-fuel drop (a flame in it) stood in for both before, so the Tar Still showed two of the same, and the
Coke Oven's tar read as diesel (client.TecIcons draws these instead).

Full, each drop is glossy - its lit side and gleam bright; empty, it is matte, its lit side and gleam both taken half
way down to its body before it is dimmed, so it has no shine at all: with the gleam left in, the empty drops (lifted by
dimmed() so they do not vanish) looked as the full ones did, and a tank's state could not be read at a glance.

Run by tools/textures/gen_tec.py at the end of its main(), handed that script as {@code g}. Original work, drawn pixel
by pixel; nothing random.
"""
from PIL import Image

# Nookworks' icon outline
OUTLINE = (16, 17, 20)

# '#' outline, 'o' body, 'l' lit side, 'd' shade, 's' the gloss
TAR = [
    "...#....",
    "..#l#...",
    "..#o#...",
    ".#lod#..",
    "#lsood#.",
    "#loood#.",
    ".#ddd#..",
    "..###...",
]
# glossy black: the body a little over the outline and darker than the creosote's, so its lit side and the gloss are
# what draw it; its shade a step over the outline too, or the drop's right side and foot ran into the outline and it
# read lopsided and small
TAR_BODY = (54, 47, 40)
TAR_LIT = (138, 124, 106)
TAR_SHADE = (36, 31, 26)
TAR_GLOSS = (232, 224, 206)

CREOSOTE = [
    "...#....",
    "..#o#...",
    ".#loo#..",
    "#lsooo#.",
    "#loood#.",
    "#ooodd#.",
    ".#ddd#..",
    "..###...",
]
# the olive-brown of the liquid itself (gen_tec_steel.CREOSOTE), lifted a step so the body stands off the outline
CREOSOTE_BODY = (72, 64, 26)
CREOSOTE_LIT = (146, 130, 58)
CREOSOTE_SHADE = (44, 38, 15)
CREOSOTE_GLOSS = (232, 222, 150)

BENZENE = [
    "...#....",
    "..#l#...",
    ".#lso#..",
    "#lsooo#.",
    "#loooo#.",
    "#oooll#.",
    ".#dll#..",
    "..###...",
]
# the pale straw of the liquid itself (gen_tec_steel.BENZENE), its body a step under the gauge's lit edge; its shade only
# at the foot's left, the light through it lifting the right
BENZENE_BODY = (180, 176, 138)
BENZENE_LIT = (230, 227, 198)
BENZENE_SHADE = (124, 120, 90)
BENZENE_GLOSS = (252, 251, 236)

# 'l' its hot yellow heart, 's' the white-hot fleck in it, 'd' the crust at its edge
LAVA = [
    "...#....",
    "..#o#...",
    ".#ooo#..",
    "#oolod#.",
    "#olsld#.",
    "#oolod#.",
    ".#ddd#..",
    "..###...",
]
# the game's lava: its orange body, its bright yellow veins, the dark red where it cools
LAVA_BODY = (212, 97, 12)
LAVA_LIT = (249, 176, 48)
LAVA_SHADE = (150, 46, 8)
LAVA_GLOSS = (255, 236, 150)



def luma(colour):
    return 0.299 * colour[0] + 0.587 * colour[1] + 0.114 * colour[2]


def dimmed(colour):
    """
    A tank's icon with nothing in it: half way to grey, as Nookworks dims its own, then taken to the brightness of
    Nookworks' dimmed icons (their bodies 55-110) - not three fifths as bright, as Nookworks takes its own: these liquids
    start darker than any of its, and three fifths of them all but vanished into the bay. A darker colour stays the
    darker, so the empty tar is still the darker drop beside the empty creosote.
    """
    grey = sum(colour) / 3
    half = [(grey + c) / 2 for c in colour]
    scale = (0.75 * luma(half) + 24) / max(1.0, luma(half))
    return tuple(min(255, round(c * scale)) for c in half)


def dimmed_as_nookworks(colour):
    """
    A pale liquid's icon with nothing in it, as Nookworks dims its own: half way to grey, then three fifths as bright.
    The benzene starts paler than any of Nookworks' liquids, so its three fifths lands among Nookworks' dimmed bodies;
    taken to them by dimmed()'s lift instead, its empty drop stood all but as bright as its full one.
    """
    grey = sum(colour) / 3
    return tuple(round((grey + c) / 2 * 0.6) for c in colour)


def icon(img, ox, oy, mask, body, lit, shade, gloss, dim, dimming=dimmed):
    colours = {"#": OUTLINE, "o": body, "l": lit, "d": shade, "s": gloss}
    for y, row in enumerate(mask):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            colour = colours[ch]
            if dim and ch in "ls":
                colour = tuple((a + b) // 2 for a, b in zip(body, lit))   # matte: no gleam, a soft lit side
            if dim and ch != "#":
                colour = dimming(colour)
            img.putpixel((ox + x, oy + y), colour + (255,))


def icons():
    img = Image.new("RGBA", (32, 16), (0, 0, 0, 0))
    for row, dim in ((0, False), (8, True)):
        icon(img, 0, row, TAR, TAR_BODY, TAR_LIT, TAR_SHADE, TAR_GLOSS, dim)
        icon(img, 8, row, CREOSOTE, CREOSOTE_BODY, CREOSOTE_LIT, CREOSOTE_SHADE, CREOSOTE_GLOSS, dim)
        icon(img, 16, row, BENZENE, BENZENE_BODY, BENZENE_LIT, BENZENE_SHADE, BENZENE_GLOSS, dim, dimmed_as_nookworks)
        icon(img, 24, row, LAVA, LAVA_BODY, LAVA_LIT, LAVA_SHADE, LAVA_GLOSS, dim, dimmed_as_nookworks)
    return img


def main(g):
    g.save_exact(icons(), g.GUI, "tec_icons")
    print("gui icons written")

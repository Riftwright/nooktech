"""The Stock Sensor's textures, run by gen_tec.py's main() with that module.

The sensor is a small box of Nookworks' dark steel on the cable's brass plug plate (its plate is the plug's own texture,
gen_tec_storage): its face (columns and rows 3..12, the box's ten pixels, as wide as the plate it stands on) a window of
dark glass in a brass bezel, three green level bars rising in it from its foot as on a stock gauge, and under it the
lamp, Nookworks' status lamp; its sides dark steel lit along the face's edge. Its lamp lit is an overlay drawn glowing over the face while
it gives a signal - red, as a redstone torch is lit.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_stock as s; s.main(g)"
"""
from PIL import Image

# the window's level bars, unlit: a stock gauge's three columns, the tallest dimmest at its top
LEVELS = ((70, 132, 84), (52, 104, 64))
# the lamp lit: a redstone torch's red, its hot core paler
LAMP_LIT = ((255, 150, 120), (232, 52, 40))


def front(g):
    """The face, columns and rows 3..12: dark steel lit along its top and left, the window in its bezel - the house
    window's (gen_tec.window: lit along its top, in shadow down its right and foot, as the terminal's), centred with a
    pixel of steel each side - and on a row of its own under it the lamp under the window's right edge, a bolt under its
    left. The level bars stand on the glass's foot with dark glass above them, so the window still reads as glass with a
    level in it (filled to its top, it read as a green block). Its glass catches the light at its upper left, as the
    terminal's and Nookworks' windows do."""
    img = g.blank()
    g.rect(img, 3, 3, 12, 12, g.DARK)
    g.hline(img, 3, 12, 3, g.DARK_HI)
    g.vline(img, 3, 3, 12, g.DARK_HI)
    g.hline(img, 4, 12, 12, g.DARK_DK)
    g.vline(img, 12, 4, 12, g.DARK_DK)
    g.window(img, 5, 5, 10, 9)                            # the bezel, lit along its top and left
    g.rect(img, 6, 6, 9, 8, g.GLASS_DK)                   # the glass, its top in the bezel's shadow
    for x, top in ((6, 8), (7, 7), (8, 8)):               # the level bars, short-tall-short, from the glass's foot
        g.vline(img, x, top, 8, LEVELS[0])
    g.put(img, 7, 7, LEVELS[1])                           # the tall bar's top, dimmer
    g.put(img, 6, 6, g.GLASS)                             # catching the light at its upper left
    g.lamp(img, 9, 11)
    g.put(img, 5, 11, g.STUD_LO)
    return img


def side(g):
    """Its sides: dark steel, its front edge lit, its foot against the plate a step darker - the lit arris and shaded
    foot every box of the family and of Nookworks has (plain, each side was one flat value: from the side the sensor
    read as a black block on a brass band, a hat with its hatband, and its icon as a black cube). One patch, columns
    10..14 and rows 1..10, five wide as the box is deep and ten long as it is wide, serves all four sides, the model
    turning it so its lit column (10) always lies along the face's edge: DARK_HI there, DARK through the middle, DARK_LO
    (14) against the plate - not DARK_DK, a near-black line against the brass read as the hatband again. Its edge rows
    and columns (0, 11; 9, 15) repeat its edge colours, so a pick past a face's border finds the same colour."""
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.DARK)
    for x, colour in ((9, g.DARK_HI), (10, g.DARK_HI), (14, g.DARK_LO), (15, g.DARK_LO)):
        g.vline(img, x, 0, 11, colour)
    return img


def glow(g):
    """The lamp lit, alone on a clear sheet (drawn glowing over the face): its two pixels, the left the hotter."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    g.put(img, 9, 11, LAMP_LIT[0])
    g.put(img, 10, 11, LAMP_LIT[1])
    return img


def main(g):
    g.save(front(g), g.BLOCK, "stock_sensor_front", 476,
           keep=(g.LAMP_OFF, g.GLASS_DK, g.GLASS, g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK) + LEVELS,
           tuning=g.FRONT_SOFT)
    # finished since texkit.shade (2026-11-05): texkit's old grain specked the plain steel, a lone dark speck reading as
    # a hole; shade holds lone pixels by their region
    g.save(side(g), g.BLOCK, "stock_sensor_side", 916, tuning=g.FRONT_SOFT)
    g.save_exact(glow(g), g.BLOCK, "stock_sensor_glow")

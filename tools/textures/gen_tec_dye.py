"""The Dye Works' textures, run by gen_tec.py's main() with that module.

A cabinet of Nookworks' dark steel, a machine of the coal tar as the Tar Still is. Its front: a round sight glass in a
brass bezel onto its vat (columns 4..11, rows 3..10), the glass dark and catching the light at its upper left, the
status lamp at the panel's foot on the right, and at the foot on the left a colour card - a pale plate with three dyes
on it - so it reads as a dye works standing idle too. Its liquor is a sheet of its own (dye_works_liquor): the glass's
pixels under its surface, in greys for the model to tint the dye's colour (tools/gen_models_dye.py), the top of the
glass left clear as the vapour over the liquor; every pixel meant, saved as drawn. Its sides: an inlet - a brass flange
on a copper stub, its bore - as the Tar Still's outlet, with louvres under it; its back a bolted service hatch (a second
ring there would pair with the side's into eyes from a back corner); its lid the vat's round hatch in a brass rim, a
pale handle across it, a brass hinge at its back.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_dye as s; s.main(g)"
"""
import math

from PIL import Image

# the glass's inside: a disc six across (columns 5..10, rows 4..9), its corners off
GLASS_ROWS = {4: (6, 9), 5: (5, 10), 6: (5, 10), 7: (5, 10), 8: (5, 10), 9: (6, 9)}
# the liquor in it: its surface at row 6 (the vapour over it, rows 4..5, left clear), a lit line along the surface, the
# body under it a step darker toward the foot, a fleck of light low at the left where the light through the glass
# gathers; greys, tinted the dye's colour by the model
LIQUOR_TOP = 6
LIQUOR_SURFACE = (236, 236, 236)
LIQUOR_BODY = (202, 202, 202)
LIQUOR_DEEP = (170, 170, 170)
LIQUOR_GLEAM = (250, 250, 250)
# the colour card's dyes: vanilla's red, yellow and blue dyes' own colours, a step quieter on the panel
CARD = ((176, 46, 38), (230, 196, 64), (60, 68, 170))
BORE = (20, 18, 16)


def bezel(g, img):
    """
    The sight glass's brass bezel, a ring a pixel wide round the glass (columns 4..11, rows 3..10), lit as a raised ring
    is from the upper left: its upper left brass's lightest, round to its lower right in shade.
    """
    for y in range(3, 11):
        for x in range(4, 12):
            inside = y in GLASS_ROWS and GLASS_ROWS[y][0] <= x <= GLASS_ROWS[y][1]
            d = math.hypot(x - 7.5, y - 6.5)
            if inside or d > 4.3:
                continue
            s = (x - 7.5) + (y - 6.5)
            g.put(img, x, y, g.BRASS_HI if s < -3 else g.BRASS if s < 1 else g.BRASS_LO if s < 4 else g.BRASS_DK)


def front(g):
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    bezel(g, img)
    for y, (x0, x1) in GLASS_ROWS.items():
        g.hline(img, x0, x1, y, g.GLASS_DK)
    g.hline(img, 6, 9, 4, g.BAR_SH)                 # its top in the bezel's shadow
    g.put(img, 6, 5, g.GLASS_HI)                    # catching the light at its upper left
    g.put(img, 7, 5, g.GLASS)
    # the colour card: a pale plate, its three dyes along it, lit on its top and shaded along its foot
    g.hline(img, 3, 8, 12, g.PALE)
    for i, colour in enumerate(CARD):
        g.put(img, 3 + 2 * i, 12, colour)
        g.put(img, 4 + 2 * i, 12, colour)
    g.hline(img, 3, 8, 13, g.PALE_DK)
    g.lamp(img, 11, 13)
    return img


def liquor(g):
    """The liquor's sheet: the glass's pixels under its surface, greys for the tint, every other pixel clear."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, (x0, x1) in GLASS_ROWS.items():
        if y < LIQUOR_TOP:
            continue
        c = LIQUOR_SURFACE if y == LIQUOR_TOP else LIQUOR_DEEP if y == max(GLASS_ROWS) else LIQUOR_BODY
        for x in range(x0, x1 + 1):
            img.putpixel((x, y), c + (255,))
    img.putpixel((6, 8), LIQUOR_GLEAM + (255,))
    return img


def side(g):
    """
    Its sides: the inlet its benzene or methanol comes in at - a brass flange round a copper stub, lit round from its
    upper left to its lower right in brass's four values, its bore dark, the stub's wall catching the light at the bore's
    lower right - over louvres, their lips clear of the frame's foot (as the Tar Still's outlet, of the same works).
    """
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    for y in range(3, 9):
        for x in range(5, 11):
            d = math.hypot(x - 7.5, y - 5.5)
            if d >= 2.9:
                continue
            s = (x - 7.5) + (y - 5.5)
            if d > 1.6:
                g.put(img, x, y, g.BRASS_HI if s <= -2 else g.BRASS if s <= 0 else g.BRASS_LO if s <= 2 else g.BRASS_DK)
            else:
                g.put(img, x, y, BORE)
    g.put(img, 8, 6, g.COPPER_DK)
    g.louvres(img, 3, 12, (10, 12))
    return img


def back(g):
    """
    Its back: the sides' louvres and no inlet, but a service hatch bolted at two opposite corners (a level pair of bolts
    reads as eyes), lit along its top and left, in shade along its foot and right.
    """
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    g.rect(img, 4, 3, 11, 8, g.DARK_LO)
    g.hline(img, 4, 11, 3, g.DARK_HI)
    g.vline(img, 4, 3, 8, g.DARK_HI)
    g.hline(img, 5, 11, 8, g.DARK_DK)
    g.vline(img, 11, 4, 8, g.DARK_DK)
    g.put(img, 5, 4, g.STUD_LO)
    g.put(img, 10, 7, g.STUD_LO)
    g.louvres(img, 3, 12, (10, 12))
    return img


def top(g):
    """
    Its lid: the vat's round hatch in the frame's plate - a brass rim lit round from its upper left as a raised ring is,
    the hatch inside it the cabinet's dark steel, a step lit at its upper left and in shade at its lower right - a pale
    handle across it, lit along its top, and a brass hinge at its back. (In pale steel the hatch was a white disc on the
    dark lid, its dark handle a mouth across it.)
    """
    img = g.blank()
    g.plan_cabinet(img)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 8.0)
            if d >= 4.8:
                continue
            s = (x - 7.5) + (y - 8.0)
            if d >= 3.9:
                g.put(img, x, y, g.BRASS_HI if s < -3 else g.BRASS if s < 2 else g.BRASS_LO if s < 5 else g.BRASS_DK)
            else:
                g.put(img, x, y, g.DARK_HI if s < -3 else g.DARK if s < 3 else g.DARK_LO)
    g.hline(img, 6, 9, 7, g.PALE)                   # the handle, its top caught by the light, its shadow under it
    g.hline(img, 6, 9, 8, g.PALE_LO)
    g.hline(img, 6, 9, 9, g.DARK_DK)
    g.hline(img, 6, 9, 3, g.BRASS_LO)               # the hinge at its back, by the rim
    g.put(img, 6, 3, g.BRASS)
    return img


def main(g):
    # the bezel's brass, the glass and its glint, the card's dyes and the lamp kept as drawn, as on the machines' fronts
    # (gen_tec's FRONT_KEEP): texkit's re-tints on a ring so small read as wear on polished brass; the panel finished
    # softly, as the Storage Terminal's front
    g.save(front(g), g.BLOCK, "dye_works_front", 480,
           keep=(g.LAMP_OFF, g.GLASS_DK, g.GLASS, g.GLASS_HI, g.BAR_SH, g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK, g.PALE, g.PALE_DK)
           + CARD, tuning=g.FRONT_SOFT)
    g.save_exact(liquor(g), g.BLOCK, "dye_works_liquor")
    g.save(side(g), g.BLOCK, "dye_works_side", 481, keep=(BORE, g.COPPER_DK, g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK),
           tuning=g.FRONT_SOFT)
    g.save(back(g), g.BLOCK, "dye_works_back", 482, keep=(g.DARK_HI, g.DARK_DK, g.STUD_LO), tuning=g.FRONT_SOFT)
    # the lid's pale steel kept as drawn: texkit's specks on a hatch so small read as rivets in no order
    g.save(top(g), g.BLOCK, "dye_works_top", 483, keep=(g.PALE, g.PALE_LO, g.DARK_DK, g.DARK_HI, g.BRASS_HI, g.BRASS, g.BRASS_LO,
                                                       g.BRASS_DK), tuning=g.FRONT_SOFT)

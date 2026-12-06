"""The brick furnaces' steelwork, run by gen_tec.py at the end of its own (its extras): the steel the Coke Oven and the
Blast Furnace are dressed in while they stand built - buckstays and angles, bands, pipes, the oven's lid and the furnace's
charge - drawn by client/BrickFurnaceRenderer from tools/gen_models_furnace.py's models.

The parts are long and narrow, so each sheet is a set of patterns that tile along one way: furnace_upright's columns
run up a part standing (an angle's face, a buckstay's, a pipe's), furnace_run's rows along a part lying (a band, a pipe,
a step of the throat's funnel). The models take a part's length from where it is - a part split at every block - so a
run tiles without a seam, and its width from the pattern's own columns or rows, a pixel to a pixel. The studs are
Nookworks' frame's (pale, two by two, lit from the upper left), one every eight pixels up a standing part or along a
band, as a cabinet's corners show them; the steel is its machines' dark steel and its pale; the black iron the Long
Hopper's. Saved as drawn: a narrow part is all edge, and texkit's speckle on it read as grit.
"""
import random

# furnace_upright's columns: a part's face with studs, plain steel, pale pipe, black iron pipe (tools/gen_models_furnace.py)
STUDDED, PLAIN, PALE_PIPE, IRON_PIPE = 0, 4, 8, 12
# furnace_run's rows: a band with studs, its top and underside, pale pipe, black iron pipe, plain steel
BAND, BAND_TOP, PALE_RUN, IRON_RUN, PLAIN_RUN = 0, 2, 4, 8, 12
# a cast lid: dark iron, its rim lit where it catches the light
CAST = ((88, 86, 88), (72, 70, 72), (44, 42, 44), (30, 29, 30))
# the charge in the throat: coke, sinter and limestone (lit, mid, shaded), and between them the fire while it blows
COKE = ((70, 68, 70), (48, 46, 48), (30, 29, 30))
SINTER = ((134, 138, 148), (114, 118, 127), (96, 100, 108))  # the Sinter item's cool blue-grey, a step over the coke
LIME = ((190, 184, 170), (176, 170, 156), (148, 142, 130))
SOOT = (10, 9, 9)
SOOT_WALL = (26, 24, 24)


def mottle(g, c, rng, step=3):
    """A shade a breath lighter or darker here and there, as Nookworks mottles its pipes, so a long run is not flat."""
    roll = rng.random()
    return g.fleck(c, step) if roll < 0.12 else g.fleck(c, -step) if roll < 0.24 else c


def stud(g, img, x, y):
    """Nookworks' frame stud, two by two, lit from the upper left, its shadow under its right."""
    g.put(img, x, y, g.STUD_HI)
    g.put(img, x + 1, y, g.STUD)
    g.put(img, x, y + 1, g.STUD_LO)
    g.put(img, x + 1, y + 1, g.STUD_DK)


def upright(g):
    """
    Parts standing, each pattern four columns wide and the same all the way up: an angle's or a buckstay's face lit on
    its left and shaded on its right, a stud every eight pixels (rows 3 and 11, so studs stand at the same heights on
    every block of a run); plain steel for their sides and ends; the pale steel of a pipe of the blast (the Distillation
    Column's), and the black iron of the oven's standpipe.
    """
    rng = random.Random(681)
    img = g.blank()
    for y in range(16):
        for x, c in enumerate((g.DARK_HI, g.DARK, g.DARK, g.DARK_LO)):
            g.put(img, STUDDED + x, y, c)
        for x, c in enumerate((g.DARK_HI, g.DARK, g.DARK, g.DARK_LO)):
            g.put(img, PLAIN + x, y, c)
        for x, c in enumerate((g.PALE_HI, g.PALE, g.PALE, g.PALE_LO)):
            g.put(img, PALE_PIPE + x, y, mottle(g, c, rng) if x in (1, 2) else c)
        for x, c in enumerate((g.IRON[0], g.IRON[1], g.IRON[1], g.IRON[2])):
            g.put(img, IRON_PIPE + x, y, mottle(g, c, rng, 4) if x in (1, 2) else c)
    for y in (3, 11):
        stud(g, img, STUDDED + 1, y)
        g.put(img, STUDDED + 3, y + 2, g.DARK_DK)
    return img


def run(g):
    """
    Parts lying, each pattern the same all the way along: a band two rows deep, lit along its top, a stud every eight
    pixels (columns 3 and 11); its top and underside; the pale pipe and the black iron, lit along their tops; plain
    steel, for the throat's funnel.
    """
    rng = random.Random(682)
    img = g.blank()
    for x in range(16):
        g.put(img, x, BAND, g.DARK_HI)
        g.put(img, x, BAND + 1, g.DARK_LO)
        g.put(img, x, BAND_TOP, g.DARK)
        g.put(img, x, BAND_TOP + 1, g.DARK_LO)
        for y, c in enumerate((g.PALE_HI, g.PALE, g.PALE, g.PALE_LO)):
            g.put(img, x, PALE_RUN + y, mottle(g, c, rng) if y in (1, 2) else c)
        for y, c in enumerate((g.IRON[0], g.IRON[1], g.IRON[1], g.IRON[2])):
            g.put(img, x, IRON_RUN + y, mottle(g, c, rng, 4) if y in (1, 2) else c)
        for y, c in enumerate((g.DARK_HI, g.DARK, g.DARK, g.DARK_LO)):
            g.put(img, x, PLAIN_RUN + y, c)
    for x in (3, 11):
        stud(g, img, x, BAND)
    return img


def bore(g, img, x0, y0, size):
    """A pipe's open mouth seen end on: a rim of black iron lit on its top and left round a sooted bore."""
    x1, y1 = x0 + size - 1, y0 + size - 1
    g.rect(img, x0, y0, x1, y1, g.IRON[1])
    g.hline(img, x0, x1, y0, g.IRON[0])
    g.vline(img, x0, y0, y1, g.IRON[0])
    g.hline(img, x0 + 1, x1, y1, g.IRON[3])
    g.vline(img, x1, y0 + 1, y1, g.IRON[3])
    g.rect(img, x0 + 1, y0 + 1, x1 - 1, y1 - 1, SOOT)
    g.hline(img, x0 + 1, x1 - 1, y0 + 1, SOOT_WALL)  # the far wall of the bore, catching what light goes in
    g.vline(img, x0 + 1, y0 + 1, y1 - 1, SOOT_WALL)


# the burden as it lies in the throat: (x, y, width, height, ramp) of each lump, laid on a sixteen-pixel sheet that
# tiles (tools/gen_models_furnace.py takes the throat's twelve by twelve of it; the furnace's item a smaller piece)
BURDEN = (
    (0, 0, 3, 2, COKE), (4, 0, 2, 2, SINTER), (7, 0, 3, 3, SINTER), (11, 0, 2, 2, COKE), (14, 0, 2, 3, SINTER),
    (0, 3, 2, 3, SINTER), (3, 3, 3, 2, COKE), (11, 3, 2, 2, LIME), (7, 4, 3, 2, COKE), (13, 4, 3, 2, COKE),
    (3, 6, 2, 2, LIME), (0, 7, 2, 2, COKE), (6, 7, 3, 3, SINTER), (10, 6, 2, 3, SINTER), (13, 7, 3, 3, SINTER),
    (2, 9, 3, 3, SINTER), (0, 10, 1, 2, COKE), (9, 10, 3, 2, COKE), (6, 11, 2, 2, COKE), (13, 11, 3, 2, COKE),
    (0, 13, 3, 3, COKE), (4, 13, 3, 2, LIME), (8, 13, 3, 3, SINTER), (12, 14, 3, 2, SINTER),
)
BURDEN_GAP = (18, 17, 18)  # the dark between the lumps, under the coke's own shade so a coke lump shows
# the Blast Furnace's item's charge (tools/gen_models_steel.py's item_top), eight by eight, laid as BURDEN is: its lumps
# of different sizes, a light one (sinter or limestone) across every row and column inside it - no line of gaps and
# coke through it - so it reads as rubble at an icon's size: near every eight by eight of the throat's sheet had such a
# line, and with a dark row and column through it, it read as a cross or a four-pane window in its brass ring
ITEM_BURDEN = (
    (0, 0, 3, 3, SINTER), (4, 0, 2, 2, COKE), (6, 0, 2, 3, LIME), (3, 3, 3, 2, SINTER), (0, 4, 2, 2, LIME),
    (6, 4, 2, 3, SINTER), (1, 6, 3, 2, COKE), (4, 6, 2, 2, SINTER),
)
HOT_SPOTS = ((6, 2), (2, 8), (12, 10), (7, 6), (10, 13), (3, 12))  # where the blast comes through the burning burden


def charge(g, hot):
    """
    The charge in the Blast Furnace's throat: lumps of coke and sinter and a limestone or two, each lit on its upper left
    and shaded on its lower right, laid as a burden is (BURDEN); burning, the gaps between them glow, brightest where the
    blast comes through, and the lumps' shaded edges with them. In the Sinter item's blue-grey, a step lighter than the
    coke. Twelve across, so the throat's opening is filled to its walls and the fire shows from a roof's view: six
    across, nine pixels down under two steps of the funnel, it was hidden (the review, 2026-10-29).
    """
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.FIRE[1] if hot else BURDEN_GAP)
    if hot:
        for x, y in ((1, 2), (6, 5), (12, 2), (5, 9), (12, 9), (1, 12), (8, 12), (11, 5)):
            g.put(img, x, y, g.FIRE[2])
    lay(g, img, BURDEN, hot)
    if hot:
        for x, y in HOT_SPOTS:
            g.put(img, x, y, g.FIRE[0])
    return img


def lay(g, img, burden, hot=False):
    """Lays {@code burden}'s lumps on {@code img}, each lit on its upper left and shaded on its lower right (burning,
    its underside in the glow), wrapping at the sheet's edges."""
    for i, (lx, ly, w, h, ramp) in enumerate(burden):
        # a corner knocked off each bigger lump, a different one by turns: whole rectangles laid in rows read as panes
        chip = ((0, 0), (w - 1, 0), (w - 1, h - 1), (0, h - 1))[i % 4] if w * h >= 6 else None
        for dx in range(w):
            for dy in range(h):
                if (dx, dy) == chip:
                    continue
                lit_edge, shade_edge = dx == 0 or dy == 0, dx == w - 1 or dy == h - 1
                c = ramp[0] if lit_edge and not shade_edge else ramp[-1] if shade_edge and not lit_edge else ramp[1]
                if hot and shade_edge and not lit_edge:
                    c = g.FIRE[2]  # the lump's underside, in the glow
                g.put(img, (lx + dx) % 16, (ly + dy) % 16, c)


def charge_item(g):
    """The Blast Furnace's item's charge (ITEM_BURDEN), in columns 0..7, rows 0..7; the rest the dark between lumps."""
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, BURDEN_GAP)
    lay(g, img, ITEM_BURDEN)
    return img


def parts(g):
    """
    The few parts drawn whole, each where tools/gen_models_furnace.py's UV takes it: the standpipe's open head (0..5,
    rows 0..5), a tuyere's peep sight (12..14, rows 0..2), the oven's cast charging lid (0..9, rows 6..15) and its boss
    (10..15, rows 6..11). (The furnace's charge has its own sheets, furnace_charge and furnace_charge_lit.)
    """
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.DARK)
    bore(g, img, 0, 0, 6)
    # a tuyere's stock end on: dark steel lit along its top, the dark glass of its peep sight in the middle
    g.rect(img, 12, 0, 14, 2, g.DARK)
    g.hline(img, 12, 14, 0, g.DARK_HI)
    g.hline(img, 12, 14, 2, g.DARK_LO)
    g.put(img, 13, 1, g.GLASS_DK)
    # the charging lid, cast: a field of dark iron in a raised rim lit along its top and left, a bolt at each corner
    g.rect(img, 0, 6, 9, 15, CAST[2])
    g.hline(img, 0, 9, 6, CAST[1])
    g.vline(img, 0, 6, 15, CAST[1])
    g.hline(img, 1, 9, 15, CAST[3])
    g.vline(img, 9, 7, 15, CAST[3])
    for x, y in ((1, 7), (8, 7), (1, 14), (8, 14)):
        g.put(img, x, y, g.STUD_LO)
    # its boss, where the lifting bail is: lit rim, a raised middle
    g.rect(img, 10, 6, 15, 11, CAST[2])
    g.hline(img, 10, 15, 6, CAST[0])
    g.vline(img, 10, 6, 11, CAST[0])
    g.hline(img, 11, 15, 11, CAST[3])
    g.vline(img, 15, 7, 11, CAST[3])
    g.rect(img, 12, 8, 13, 9, CAST[1])
    return img


def pusher_door(g):
    """
    The Coke Oven's back door, where a real oven's ram goes in to push the coke out through the front: a cast plate
    (tools/gen_models_furnace.py takes columns 1..14 of rows 1..14 for its face, its edges from its rim), the lid's cast
    iron, its raised rim lit along its top and left and shaded along its foot and right, and two latch bars across it at
    rows 4 and 10, each lit along its top with its shadow under it, ending at the rim in dark steel hooks two by two, lit
    at their upper left, as the front door's latch bar ends (furnace_door in gen_tec_steel.py); between the bars a panel
    cast raised in the plate, lit along its top and left, shaded along its foot and right. Ending in brass keepers, the
    two bands read as a strongbox's, the look the front door's docstring records as rejected; with the plate flat between
    them, it was a featureless field (the texture review, 2026-11-04). Cast ribs down it as the front door's turned it
    into a grille and a copy of the front. No sight port and no glow: nothing is watched or burns at the back. The whole
    sheet the plate's iron, so its smaller mipmaps stay it.
    """
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, CAST[2])
    g.hline(img, 1, 14, 1, CAST[1])
    g.vline(img, 1, 1, 14, CAST[1])
    g.hline(img, 2, 14, 14, CAST[3])
    g.vline(img, 14, 2, 14, CAST[3])
    g.hline(img, 4, 11, 6, CAST[1])  # the raised panel, filling the field between the bars (rows 6..9)
    g.vline(img, 4, 6, 9, CAST[1])
    g.hline(img, 5, 11, 9, CAST[3])
    g.vline(img, 11, 7, 9, CAST[3])
    for y in (4, 10):
        g.hline(img, 3, 12, y, CAST[0])
        g.hline(img, 3, 12, y + 1, CAST[3])
        for x in (1, 13):
            g.put(img, x, y, g.DARK_HI)
            g.put(img, x + 1, y, g.DARK)
            g.put(img, x, y + 1, g.DARK)
            g.put(img, x + 1, y + 1, g.BAR_SH)
    return img


def glow(g):
    """
    What glows while a furnace burns, drawn by the renderer at full light, the fire's orange: the seam round the oven's
    lid, and a tuyere's sight with its brightest pixel (13, 1). (The burning charge has its own sheet.)
    """
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.FIRE[1])
    g.put(img, 13, 1, g.FIRE[0])  # a tuyere's sight: the fire seen through its glass
    return img


def main(g):
    b = g.BLOCK
    g.save_exact(upright(g), b, "furnace_upright")
    g.save_exact(run(g), b, "furnace_run")
    g.save_exact(parts(g), b, "furnace_parts")
    g.save_exact(pusher_door(g), b, "furnace_pusher_door")
    g.save_exact(glow(g), b, "furnace_glow")
    g.save_exact(charge(g, False), b, "furnace_charge")
    g.save_exact(charge(g, True), b, "furnace_charge_lit")
    g.save_exact(charge_item(g), b, "furnace_charge_item")
    print("furnace steelwork textures written")

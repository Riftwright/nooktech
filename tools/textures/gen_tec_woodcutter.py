"""The Woodcutter's textures: a saw bench on a lower cabinet (eleven pixels high, as the Wire Drawer's), a circular
blade standing up through a steel throat plate in its table, a splitter behind the blade and a brass-ruled fence
beside it.

Run by tools/textures/gen_tec.py at the end of its main(), handed that script as {@code g}: its helpers, colours and
folders are used through it, so what is written here is written as its own is. Original work, deterministic.
"""
from PIL import Image

WOODCUTTER_LOW = 5
# the blade while it turns: four frames, a tick each
BLADE_FRAMES = 4
# the blade's half above the table, as tools/gen_models_woodcutter.py lays it out: rows from its crown down, the
# columns each row spans (a column is a pixel of the block's depth, so a face's UV is where it stands)
BLADE_ROWS = ((6, 9), (5, 10), (4, 11), (3, 12), (3, 12))
# its rim, tooth by tooth, from the table at the back over the crown to the table at the front
BLADE_RIM = ((3, 4), (3, 3), (4, 2), (5, 1), (6, 0), (7, 0), (8, 0), (9, 0), (10, 1), (11, 2), (12, 3), (12, 4))
# where the light catches the turning blade's face, a frame each: a glint going round with it
BLADE_GLINTS = ((5, 2), (7, 1), (9, 1), (10, 2))


def front(g):
    """
    Its front: a brass-framed window onto the blade's lower half turning in the cabinet - steel lit down its left, its
    arbor's brass washer at the window's top - and the lamp over it.
    """
    img = g.low_front(WOODCUTTER_LOW)
    g.window(img, 3, 8, 9, 13)
    g.rect(img, 4, 9, 8, 12, g.GLASS_DK)
    for y, (x0, x1) in ((9, (4, 8)), (10, (4, 8)), (11, (5, 7)), (12, (6, 6))):
        g.hline(img, x0, x1, y, g.PALE_LO)
        g.put(img, x0, y, g.PALE)
        if x1 > x0:
            g.put(img, x1, y, g.PALE_DK)
    g.put(img, 6, 9, g.BRASS)                           # the arbor's washer
    g.put(img, 6, 12, g.PALE_DK)
    return img


def side(g):
    """Its sides: louvres for the motor, and the cover of its drive belt, a pressed steel plate bolted on."""
    img = g.blank()
    g.low_cabinet(img, WOODCUTTER_LOW)
    g.louvres(img, 3, 7, (8, 10, 12))
    g.rect(img, 10, 8, 13, 12, g.STUD_LO)
    g.hline(img, 10, 13, 8, g.STUD_HI)
    g.vline(img, 10, 9, 12, g.STUD)
    g.vline(img, 13, 9, 12, g.STUD_SH)
    g.hline(img, 11, 13, 12, g.STUD_DK)
    g.put(img, 11, 10, g.BOLT)
    return img


def top(g):
    """Its table: the frame round a dark plate, and let into it the throat plate, pale steel, two pixels of it either
    side of the slot the blade stands in (a plate one pixel wider than the slot showed as a lone bright bar beside the
    blade)."""
    img = g.blank()
    g.plan_cabinet(img)
    g.rect(img, 5, 2, 10, 13, g.STUD_LO)
    g.hline(img, 5, 10, 2, g.STUD_HI)
    g.vline(img, 5, 3, 13, g.STUD)
    g.vline(img, 10, 3, 13, g.STUD_SH)
    g.hline(img, 6, 10, 13, g.STUD_DK)
    g.rect(img, 7, 3, 8, 12, g.BAR_SH)
    return img


def fittings(g):
    """
    The fence and the splitter, laid out for tools/gen_models_woodcutter.py. The fence, fourteen long, two across, two
    high: its sides (columns 2..15, rows 0..1) pale steel lit along the top; its top (columns 0..1, rows 2..15) a brass
    rule, a tick every other pixel; its ends (columns 2..3, rows 3..4). The splitter, the fin behind the blade that
    keeps a cut from closing on it (column 5, rows 3..6, its edge column 6): dark steel, lit down its front edge.
    """
    img = g.blank()
    g.hline(img, 2, 15, 0, g.PALE)
    g.hline(img, 2, 15, 1, g.PALE_DK)
    g.put(img, 2, 0, g.PALE_HI)
    for y in range(2, 16):
        g.put(img, 0, y, g.BRASS_HI if y % 2 == 0 else g.BRASS)
        g.put(img, 1, y, g.BRASS_DK if y % 2 == 0 else g.BRASS_LO)
    g.put(img, 2, 3, g.PALE)
    g.put(img, 3, 3, g.PALE_LO)
    g.put(img, 2, 4, g.PALE_LO)
    g.put(img, 3, 4, g.PALE_DK)
    for y in range(3, 7):
        g.put(img, 5, y, g.DARK_HI if y == 3 else g.DARK)
        g.put(img, 6, y, g.STUD_LO)
    return img


def blade(g, frame=0, turning=False):
    """
    The blade's half above the table, laid out for tools/gen_models_woodcutter.py: its face (columns 3..12, rows 0..4,
    {@link BLADE_ROWS}) pale steel lit from the upper left, its teeth along the rim - a tooth light, the gullet after it
    dark - its arbor's brass washer at the table; its rim seen from above and its ends (column 15, rows 3..12; column
    14, rows 0..4), tooth and gullet in turn. Turning, the teeth go a pixel round a frame - a flicker, as a blade's are
    at speed - and a glint goes round its face.
    """
    img = g.blank()
    for y, (x0, x1) in enumerate(BLADE_ROWS):
        for x in range(x0, x1 + 1):
            g.put(img, x, y, g.PALE if x + y < 9 else g.PALE_LO)
    for i, (x, y) in enumerate(BLADE_RIM):
        g.put(img, x, y, g.PALE_HI if (i + frame) % 2 == 0 else g.STUD_DK)
    g.put(img, 7, 3, g.BRASS_HI)
    g.put(img, 8, 3, g.BRASS)
    g.put(img, 7, 4, g.BRASS_LO)
    g.put(img, 8, 4, g.BRASS_DK)
    if turning:
        g.put(img, *BLADE_GLINTS[frame % len(BLADE_GLINTS)], g.PALE_HI)
    for y in range(3, 13):
        g.put(img, 15, y, g.PALE_HI if (y + frame) % 2 == 0 else g.STUD_DK)
    for y in range(5):
        g.put(img, 14, y, g.PALE if (y + frame) % 2 == 0 else g.STUD_LO)
    return img


def blade_turning(g):
    """The turning blade's frames, one over the next."""
    sheet = Image.new("RGBA", (16, 16 * BLADE_FRAMES))
    for frame in range(BLADE_FRAMES):
        sheet.paste(blade(g, frame, True), (0, 16 * frame))
    return sheet


def main(g):
    g.save(front(g), g.BLOCK, "woodcutter_front", 7600, keep=g.FRONT_KEEP + (g.PALE, g.PALE_LO, g.PALE_DK), tuning=g.FRONT_SOFT)
    g.save(side(g), g.BLOCK, "woodcutter_side", 7601, tuning=g.FRONT_SOFT)
    g.save(top(g), g.BLOCK, "woodcutter_top", 7602, tuning=g.FRONT_SOFT)
    g.save_exact(fittings(g), g.BLOCK, "woodcutter_fittings")
    g.save_exact(blade(g), g.BLOCK, "woodcutter_blade")
    g.save_exact(blade_turning(g), g.BLOCK, "woodcutter_blade_turning")
    (g.BLOCK / "woodcutter_blade_turning.png.mcmeta").write_bytes(b'{"animation": {"frametime": 1}}\n')

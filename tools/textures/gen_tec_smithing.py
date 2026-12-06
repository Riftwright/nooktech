"""The Powered Smithing Table's textures: a lower cabinet (eleven pixels high, as the Woodcutter's) with its forge behind a
brass-framed window in the front, and on its lid a small anvil under a power hammer - a post at the back, its arm
reaching over the anvil, the hammer's head at its end - and the workpiece lying on the anvil, glowing while it works.

Run by tools/textures/gen_tec.py at the end of its main(), handed that script as {@code g}: its helpers, colours and
folders are used through it, so what is written here is written as its own is. Original work, deterministic.
"""
from PIL import Image

SMITHING_LOW = 5
# the forge behind the window, by row (9..12): its smoky crown, the flames' tips, the bed of coals, the grate under them
# - dull embers while it stands, alight while it works
FORGE_DIM = ((38, 29, 27), (44, 32, 28), ((104, 40, 22), (70, 32, 24)), (52, 30, 24))
FORGE_LIT = ((128, 52, 24), ((206, 78, 22), (150, 60, 26)), ((255, 214, 120), (250, 150, 44)), (206, 78, 22))
# the quench tank's water on the lid
QUENCH = ((78, 112, 150), (52, 80, 116), (36, 56, 84))
# the workpiece's heat, from cold to white hot: (top lit, top, side, end)
WORK_COLD = ((150, 140, 136), (116, 108, 106), (84, 78, 78), (64, 60, 60))
WORK_HEAT = (
    ((250, 150, 44), (226, 110, 32), (178, 64, 20), (140, 46, 16)),
    ((255, 190, 90), (250, 150, 44), (206, 78, 22), (160, 56, 18)),
    ((255, 228, 150), (255, 196, 96), (236, 120, 36), (186, 72, 22)),
)
# the hot workpiece's pulse, a heat level a frame: brightening under the hammer's blow, cooling a little between
WORK_PULSE = (0, 1, 2, 2, 1, 0)

# the fittings sheet, laid out for tools/gen_models_smithing.py: each part's faces a swatch of exactly their size
# (u, v, width, height)
FACE_SIDE = (0, 0, 8, 1)      # the anvil's face, its long sides
FACE_END = (8, 0, 4, 1)       # and its ends
FACE_TOP = (0, 1, 8, 4)       # its top, polished steel
WAIST_SIDE = (12, 0, 2, 1)    # the waist under the face
HORN = (14, 0, 2, 1)          # the horn's sides
HORN_TOP = (15, 1, 1, 2)      # the horn's top
FOOT_SIDE = (8, 1, 6, 1)      # the foot, its long sides
FOOT_END = (8, 2, 4, 1)       # and its ends
FOOT_TOP = (8, 3, 6, 4)       # its top, round the waist
ARM_TOP = (14, 3, 1, 4)       # the hammer's arm from above (a pixel across, four deep)
ARM_END = (15, 3, 1, 1)
POST_SIDE = (0, 6, 2, 5)      # the hammer's post
POST_TOP = (2, 6, 2, 2)
COLLAR_SIDE = (4, 6, 3, 1)    # the brass drive housing round the post
COLLAR_TOP = (4, 7, 3, 3)
HEAD_SIDE = (8, 8, 3, 1)      # the hammer's head
HEAD_TOP = (8, 9, 3, 3)
HEAD_FACE = (11, 9, 3, 3)     # its striking face, underneath
ARM_SIDE = (0, 12, 4, 1)      # the arm's sides (four along the block's depth)
FACE_DOWN = (4, 12, 8, 4)     # the face's underside, over the waist


def plate(g, img, swatch, ramp):
    """A part's face, lit from the upper left: its top row and left column in the light, its right column and foot in
    shadow; a face one pixel high lit at its left end and shaded at its right."""
    x0, y0, w, h = swatch
    hi, mid, lo, dk = ramp
    for y in range(h):
        for x in range(w):
            c = mid
            if h == 1:
                c = hi if x == 0 and w > 1 else lo if x == w - 1 and w > 1 else mid
            elif y == 0:
                c = hi
            elif y == h - 1:
                c = dk if h > 2 else lo
            elif x == 0:
                c = hi
            elif x == w - 1:
                c = lo
            g.put(img, x0 + x, y0 + y, c)


def front(g, lit=False):
    """
    Its front: a brass-framed window onto the forge in the cabinet - a smoky crown, the flames' tips, the bed of coals
    on the grate - dull embers while it stands, alight while it works; the lamp over it.
    """
    img = g.low_front(SMITHING_LOW)
    g.window(img, 3, 8, 10, 13)
    rows = FORGE_LIT if lit else FORGE_DIM
    for i, y in enumerate(range(9, 13)):
        tone = rows[i]
        for x in range(4, 10):
            if isinstance(tone[0], tuple):
                c = tone[(x + i) % 2]
            else:
                c = tone
            if y == 12 and x % 2 == 0:
                c = g.DARK_LO                          # the grate's bars
            g.put(img, x, y, c)
    return img


def side(g):
    """Its sides: louvres for the blower, and the hatch the forge's ash is raked from, a brass latch on it."""
    img = g.blank()
    g.low_cabinet(img, SMITHING_LOW)
    g.louvres(img, 3, 7, (8, 10, 12))
    g.rect(img, 9, 8, 12, 12, g.DARK_LO)
    g.hline(img, 9, 12, 8, g.DARK_HI)
    g.vline(img, 9, 8, 12, g.DARK_HI)
    g.hline(img, 10, 12, 12, g.DARK_DK)
    g.vline(img, 12, 9, 12, g.DARK_DK)
    g.put(img, 10, 10, g.BRASS_HI)
    g.put(img, 11, 10, g.BRASS_LO)
    return img


def top(g):
    """Its lid: the frame round a dark plate; at its front left the quench tank, water let into the lid."""
    img = g.blank()
    g.plan_cabinet(img)
    g.rect(img, 2, 10, 5, 13, g.BAR_SH)
    g.rect(img, 3, 11, 5, 13, QUENCH[1])
    g.hline(img, 3, 5, 13, QUENCH[2])
    g.put(img, 3, 11, QUENCH[0])
    g.hline(img, 2, 5, 9, g.DARK_HI)
    return img


def fittings(g):
    """The anvil and the power hammer, laid out for tools/gen_models_smithing.py (the swatches above)."""
    img = g.blank()
    steel = g.DRAWN_STEEL
    pale = (g.PALE, g.PALE_LO, g.PALE_DK, g.STUD_DK)
    brass = (g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK)
    low = (steel[1], steel[2], steel[3], steel[3])
    plate(g, img, FACE_SIDE, steel)
    plate(g, img, FACE_END, steel)
    plate(g, img, FACE_TOP, pale)
    plate(g, img, WAIST_SIDE, low)
    plate(g, img, HORN, steel)
    plate(g, img, HORN_TOP, pale)
    plate(g, img, FOOT_SIDE, low)
    plate(g, img, FOOT_END, low)
    plate(g, img, FOOT_TOP, steel)
    plate(g, img, FACE_DOWN, low)
    plate(g, img, ARM_SIDE, steel)
    plate(g, img, ARM_TOP, steel)
    plate(g, img, ARM_END, low)
    plate(g, img, POST_SIDE, steel)
    plate(g, img, POST_TOP, steel)
    plate(g, img, COLLAR_SIDE, brass)
    plate(g, img, COLLAR_TOP, brass)
    g.put(img, 5, 8, g.BOLT)                           # the post's nut through the housing
    plate(g, img, HEAD_SIDE, steel)
    plate(g, img, HEAD_TOP, steel)
    plate(g, img, HEAD_FACE, pale)
    return img


def work(g, heat=None):
    """
    The workpiece on the anvil, laid out for tools/gen_models_smithing.py: its top (columns 0..3, row 0), its sides
    (row 1, the half row the model takes), its ends (column 4, row 0). Cold, grey iron; hot ({@code heat}, an index of
    WORK_HEAT), glowing orange to yellow, its middle - where the hammer strikes - brightest.
    """
    img = g.blank()
    lit, mid, shade, end = WORK_COLD if heat is None else WORK_HEAT[heat]
    for x in range(4):
        g.put(img, x, 0, lit if x in (1, 2) else mid)
        g.put(img, x, 1, shade)
    g.put(img, 4, 0, end)
    return img


def work_hot(g):
    """The hot workpiece's frames, one over the next: its glow pulsing under the hammer."""
    sheet = Image.new("RGBA", (16, 16 * len(WORK_PULSE)))
    for frame, heat in enumerate(WORK_PULSE):
        sheet.paste(work(g, heat), (0, 16 * frame))
    return sheet


def main(g):
    forge = tuple(c for row in FORGE_DIM + FORGE_LIT for c in (row if isinstance(row[0], tuple) else (row,)))
    keep = g.FRONT_KEEP + forge + (g.DARK_LO,)
    g.save(front(g), g.BLOCK, "powered_smithing_table_front", 7700, keep=keep, tuning=g.FRONT_SOFT)
    g.save(front(g, lit=True), g.BLOCK, "powered_smithing_table_front_lit", 7700, keep=keep, tuning=g.FRONT_SOFT)
    g.save(side(g), g.BLOCK, "powered_smithing_table_side", 7701, keep=g.FRONT_KEEP, tuning=g.FRONT_SOFT)
    g.save(top(g), g.BLOCK, "powered_smithing_table_top", 7702, keep=QUENCH, tuning=g.FRONT_SOFT)
    g.save_exact(fittings(g), g.BLOCK, "powered_smithing_table_fittings")
    g.save_exact(work(g), g.BLOCK, "powered_smithing_table_work")
    g.save_exact(work_hot(g), g.BLOCK, "powered_smithing_table_work_hot")
    (g.BLOCK / "powered_smithing_table_work_hot.png.mcmeta").write_bytes(b'{"animation": {"frametime": 3}}\n')

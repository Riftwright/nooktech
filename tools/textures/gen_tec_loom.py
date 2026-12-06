"""The Powered Loom's textures: a lower cabinet (eleven pixels high, as the Woodcutter's) with a window in its front onto
spools of dyed thread, and on its lid a small loom - two posts at the back joined by a beam, the warp beam between them,
the warp running forward through a brass reed to the woven cloth and the cloth roll at the front - the shuttle passing to
and fro through the warp while it works.

Run by tools/textures/gen_tec.py at the end of its main(), handed that script as {@code g}: its helpers, colours and
folders are used through it, so what is written here is written as its own is. Original work, deterministic.
"""
from PIL import Image

LOOM_LOW = 5
# the warp's thread, cream (lit, mid, shaded, dark); the woven cloth, a blank banner's white
WARP = ((236, 228, 206), (214, 204, 178), (176, 164, 136), (140, 128, 104))
CLOTH = ((240, 236, 226), (222, 216, 202), (194, 186, 170), (154, 146, 132))
# the spools in the front window: their wooden flanges, and the dyed thread on them (lit, shaded) - calm colours: madder red, indigo, weld yellow, sage green
SPOOL_WOOD = ((176, 134, 84), (140, 104, 62), (104, 76, 45))
THREADS = (((168, 82, 68), (124, 58, 48)), ((82, 108, 156), (58, 78, 118)), ((196, 160, 84), (148, 116, 56)),
           ((108, 138, 84), (76, 100, 60)))
# the shuttle: brass, its tips dark
SHUTTLE = ((232, 200, 120), (176, 132, 56), (60, 44, 30))
# the shuttle's places while it weaves (the column of its left end), a frame each: across the warp and back
SHUTTLE_PATH = (4, 5, 6, 7, 8, 9, 10, 9, 8, 7, 6, 5)
SHUTTLE_ROW = 7

# the frame sheet, laid out for tools/gen_models_loom.py: each part's faces a swatch of exactly their size
# (u, v, width, height)
POST_SIDE = (0, 0, 2, 5)
POST_TOP = (2, 0, 2, 2)
BEAM_SIDE = (4, 0, 8, 1)       # the beam across the posts' tops
BEAM_TOP = (4, 1, 8, 1)
WARP_SIDE = (4, 2, 8, 2)       # the warp beam, the warp wound on it
WARP_TOP = (4, 4, 8, 2)
CLOTH_SIDE = (4, 6, 8, 2)      # the cloth roll, the cloth wound on it
CLOTH_TOP = (4, 8, 8, 2)
REED_POST = (0, 6, 1, 4)       # the reed's uprights (three and a half high)
REED_POST_TOP = (1, 6, 1, 1)
REED_BAR_SIDE = (2, 10, 10, 1)  # the reed's brass bar (half a pixel high)
REED_BAR_TOP = (2, 11, 10, 1)
COMB = (4, 12, 8, 2)           # the reed's wires (a pixel and a half high)
COMB_TOP = (4, 14, 8, 1)
BEARING_END = (12, 0, 2, 2)    # the cloth roll's bearings
BEARING_FACE = (12, 2, 1, 2)
BEARING_TOP = (13, 2, 1, 2)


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


def wound(g, img, swatch, ramp, stripes):
    """A roll with thread or cloth wound on it, seen from the side: lit along its top, shaded along its foot; the warp's
    threads (stripes) each a column, every other a step darker."""
    x0, y0, w, h = swatch
    hi, mid, lo, dk = ramp
    for x in range(w):
        for y in range(h):
            c = hi if y == 0 else lo if y == h - 1 else mid
            if stripes and x % 2 == 1:
                c = mid if y == 0 else dk if y == h - 1 else lo
            g.put(img, x0 + x, y0 + y, c)


def front(g):
    """Its front: a brass-framed window onto four spools of dyed thread lying on their sides in the cabinet, two by two,
    their wooden flanges at either end; the lamp over it. (Standing up, their coloured columns read as books' spines.)"""
    img = g.low_front(LOOM_LOW)
    g.window(img, 3, 8, 12, 13)
    for i, (lit, shade) in enumerate(THREADS):
        x, y = 4 + 4 * (i % 2), 9 + 2 * (i // 2)
        for fx, (top_c, foot_c) in ((x, (SPOOL_WOOD[0], SPOOL_WOOD[1])), (x + 3, (SPOOL_WOOD[1], SPOOL_WOOD[2]))):
            g.put(img, fx, y, top_c)
            g.put(img, fx, y + 1, foot_c)
        g.hline(img, x + 1, x + 2, y, lit)
        g.hline(img, x + 1, x + 2, y + 1, shade)
    return img


def side(g):
    """Its sides: louvres for the drive, and a bobbin of cream thread on its winder's peg."""
    img = g.blank()
    g.low_cabinet(img, LOOM_LOW)
    g.louvres(img, 3, 7, (8, 10, 12))
    g.hline(img, 9, 12, 8, SPOOL_WOOD[0])
    g.put(img, 12, 8, SPOOL_WOOD[1])
    for y in (9, 10, 11):
        g.put(img, 9, y, WARP[0])
        g.put(img, 10, y, WARP[1])
        g.put(img, 11, y, WARP[1] if y < 11 else WARP[2])
        g.put(img, 12, y, WARP[2])
    g.hline(img, 9, 12, 12, SPOOL_WOOD[1])
    g.put(img, 12, 12, SPOOL_WOOD[2])
    return img


def top(g):
    """Its lid: the frame round a dark plate (the loom stands over most of it)."""
    img = g.blank()
    g.plan_cabinet(img)
    return img


def frame(g):
    """The loom's frame, rolls and reed, laid out for tools/gen_models_loom.py (the swatches above)."""
    img = g.blank()
    steel = g.DRAWN_STEEL
    brass = (g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK)
    plate(g, img, POST_SIDE, steel)
    plate(g, img, POST_TOP, steel)
    plate(g, img, BEAM_SIDE, steel)
    plate(g, img, BEAM_TOP, steel)
    wound(g, img, WARP_SIDE, WARP, True)
    wound(g, img, WARP_TOP, WARP, True)
    wound(g, img, CLOTH_SIDE, CLOTH, False)
    wound(g, img, CLOTH_TOP, CLOTH, False)
    plate(g, img, REED_POST, steel)
    plate(g, img, REED_POST_TOP, steel)
    plate(g, img, REED_BAR_SIDE, brass)
    plate(g, img, REED_BAR_TOP, brass)
    for x in range(8):                                 # the reed's wires, the warp's threads showing between them
        for y in range(2):
            g.put(img, COMB[0] + x, COMB[1] + y, (g.PALE_LO if y == 0 else g.PALE_DK) if x % 2 == 0 else WARP[2])
        g.put(img, COMB_TOP[0] + x, COMB_TOP[1], g.PALE if x % 2 == 0 else WARP[1])
    plate(g, img, BEARING_END, steel)
    plate(g, img, BEARING_FACE, steel)
    plate(g, img, BEARING_TOP, steel)
    return img


def warp(g, frame=None):
    """
    The warp and the woven cloth between the rolls, laid out for tools/gen_models_loom.py in the block's own pixels
    (columns 4..11, rows 4..11, as the lid's): behind the reed the warp's threads, a column each, every other raised in
    the shed; before it the cloth, a plain weave. Its edges (row 14, columns 0..7). Weaving ({@code frame}, an index of
    SHUTTLE_PATH), the shuttle passes across the shed and back, the threads raised changing over with each pass; at
    rest, it is parked at the left.
    """
    img = g.blank()
    going_back = frame is not None and frame >= SHUTTLE_PATH.index(10)
    for x in range(4, 12):
        raised = (x % 2 == 0) != going_back
        for y in range(4, 9):
            g.put(img, x, y, WARP[0] if raised else WARP[2])
        for y in range(9, 12):
            g.put(img, x, y, CLOTH[1] if (x + y) % 2 == 0 else CLOTH[2])
    g.hline(img, 4, 11, 9, CLOTH[0])                  # the fell, the last weft beaten up
    left = SHUTTLE_PATH[frame] if frame is not None else SHUTTLE_PATH[0]
    g.put(img, left, SHUTTLE_ROW, SHUTTLE[0])
    g.put(img, left + 1, SHUTTLE_ROW, SHUTTLE[1])
    for x in (left - 1, left + 2):                    # its tips, where they are over the warp
        if 4 <= x <= 11:
            g.put(img, x, SHUTTLE_ROW, SHUTTLE[2])
    g.hline(img, 0, 7, 14, CLOTH[2])
    return img


def weaving(g):
    """The warp's frames while it weaves, one over the next."""
    sheet = Image.new("RGBA", (16, 16 * len(SHUTTLE_PATH)))
    for f in range(len(SHUTTLE_PATH)):
        sheet.paste(warp(g, f), (0, 16 * f))
    return sheet


def main(g):
    threads = tuple(c for pair in THREADS for c in pair)
    g.save(front(g), g.BLOCK, "powered_loom_front", 7710, keep=g.FRONT_KEEP + SPOOL_WOOD + threads, tuning=g.FRONT_SOFT)
    g.save(side(g), g.BLOCK, "powered_loom_side", 7711, keep=SPOOL_WOOD + WARP, tuning=g.FRONT_SOFT)
    g.save(top(g), g.BLOCK, "powered_loom_top", 7712, tuning=g.FRONT_SOFT)
    g.save_exact(frame(g), g.BLOCK, "powered_loom_frame")
    g.save_exact(warp(g), g.BLOCK, "powered_loom_warp")
    g.save_exact(weaving(g), g.BLOCK, "powered_loom_warp_weaving")
    (g.BLOCK / "powered_loom_warp_weaving.png.mcmeta").write_bytes(b'{"animation": {"frametime": 2}}\n')

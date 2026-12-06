"""The Tape Deck's textures: a reel-to-reel player on a lower cabinet (eleven pixels high, as the Woodcutter's) - two VU
meters, a volume knob and a row of transport keys on its front; on its lid two reels lying flat, the tape running from
one forward round the head at the front edge and back to the other. While it plays the reels turn and the meters'
levels flicker.

Run by tools/textures/gen_tec.py at the end of its main(), handed that script as {@code g}: its helpers, colours and
folders are used through it, so what is written here is written as its own is. Original work, deterministic.
"""
from PIL import Image

DECK_LOW = 5
# the tape, oxide brown (lit, mid, shaded, dark)
TAPE = ((104, 74, 54), (78, 54, 40), (58, 40, 30), (40, 28, 22))
# the meters' segments, dark and lit: green, the last one amber (the peak)
SEG_DIM = ((34, 52, 36), (64, 50, 30))
SEG_LIT = (((124, 236, 120), (96, 196, 92)), ((250, 176, 60), (214, 140, 44)))
# the meters (x0, x1 of the segments; the left channel's row, the right's)
METER_X = (4, 8)
METER_ROWS = (9, 10)
# while it plays: each frame the levels lit on the left and right channels (of five; the fifth the amber peak)
LEVELS = ((3, 2), (4, 3), (2, 4), (5, 3), (3, 5), (4, 4), (3, 2), (2, 3))
# the reel's top while it turns: its three windows go round the ring a place a frame; with three of them, four frames
# bring the pattern round again
REEL_FRAMES = 4
# the ring between the reel's rim and its hub (its texture's columns and rows 1..4), round in order
REEL_RING = ((1, 1), (2, 1), (3, 1), (4, 1), (4, 2), (4, 3), (4, 4), (3, 4), (2, 4), (1, 4), (1, 3), (1, 2))

# the parts sheet, laid out for tools/gen_models_tape_deck.py (u, v, width, height)
TAPE_SIDE = (0, 0, 6, 6)       # the tape's faces
TAPE_EDGE = (6, 0, 2, 6)       # its edge, seen from above
HEAD_TOP = (8, 0, 2, 2)        # the head's top: brass, its gap
HEAD_FRONT = (10, 0, 2, 2)
HEAD_SIDE = (12, 0, 2, 2)


def plate(g, img, swatch, ramp):
    """A part's face, lit from the upper left: its top row and left column in the light, its right column and foot in
    shadow."""
    x0, y0, w, h = swatch
    hi, mid, lo, dk = ramp
    for y in range(h):
        for x in range(w):
            c = hi if y == 0 or x == 0 else lo if x == w - 1 else mid
            if y == h - 1 and h > 2:
                c = dk
            g.put(img, x0 + x, y0 + y, c)


def front(g):
    """
    Its front, its meters dark: in a brass frame under the lid the two VU meters, a channel each, a row of five segments
    (the last the amber peak); beside them under the lamp the volume knob; along the foot of the panel three transport
    keys, and the red record key apart from them.
    """
    img = g.low_front(DECK_LOW)
    g.window(img, 3, 8, 9, 11)
    for y in METER_ROWS:
        for x in range(METER_X[0], METER_X[1] + 1):
            g.put(img, x, y, SEG_DIM[1] if x == METER_X[1] else SEG_DIM[0])
    g.put(img, 11, 9, g.BRASS_HI)                      # the knob
    g.put(img, 12, 9, g.BRASS)
    g.put(img, 11, 10, g.BRASS_LO)
    g.put(img, 12, 10, g.BRASS_DK)
    for x in (3, 6, 9):                                # the keys: rewind, play, fast forward
        g.put(img, x, 12, g.PALE_HI)
        g.put(img, x + 1, 12, g.PALE)
        g.hline(img, x, x + 1, 13, g.PALE_DK)
    g.put(img, 12, 12, (176, 70, 58))                  # record
    g.put(img, 12, 13, (118, 46, 40))
    return img


def levels(g, img, left, right):
    """The meters' segments lit to {@code left} and {@code right} of five."""
    for y, level in zip(METER_ROWS, (left, right)):
        for i, x in enumerate(range(METER_X[0], METER_X[1] + 1)):
            peak = x == METER_X[1]
            if i < level:
                g.put(img, x, y, SEG_LIT[1 if peak else 0][0 if y == METER_ROWS[0] else 1])
            else:
                g.put(img, x, y, SEG_DIM[1 if peak else 0])


def front_playing(g, finished):
    """Its front while it plays, from the finished dark one: the play key down, the meters' levels flickering a frame
    each (LEVELS)."""
    sheet = Image.new("RGBA", (16, 16 * len(LEVELS)))
    for f, (left, right) in enumerate(LEVELS):
        img = finished.copy()
        levels(g, img, left, right)
        g.put(img, 6, 12, g.PALE_LO)                   # play, held down
        g.put(img, 7, 12, g.PALE_DK)
        sheet.paste(img, (0, 16 * f))
    return sheet


def side(g):
    """Its sides: louvres, and the speaker's grille, a square of perforated steel."""
    img = g.blank()
    g.low_cabinet(img, DECK_LOW)
    g.louvres(img, 3, 6, (8, 10, 12))
    g.rect(img, 8, 8, 12, 12, g.DARK_LO)
    g.hline(img, 8, 12, 8, g.DARK_HI)
    g.vline(img, 8, 8, 12, g.DARK_HI)
    g.hline(img, 9, 12, 12, g.DARK_DK)
    g.vline(img, 12, 9, 12, g.DARK_DK)
    for x in (9, 11):
        for y in (9, 11):
            g.put(img, x, y, g.BAR_SH)
    g.put(img, 10, 10, g.BAR_SH)
    return img


def top(g):
    """Its lid: the frame round a dark plate (the reels lie over most of it)."""
    img = g.blank()
    g.plan_cabinet(img)
    return img


def reel(g, frame=0):
    """
    A reel, laid out for tools/gen_models_tape_deck.py: its top (columns and rows 0..5, a pixel circle six across) - the
    flange, pale steel, its rim lit at the upper left and shaded at the lower right, three windows in it onto the dark
    tape wound beneath (REEL_RING, a third of the way round from each other), the brass hub at its middle; its side
    (columns 0..5): the flange's edge over the tape wound on the reel (row 6) and the tape (row 7), shaded round. Turning
    ({@code frame}), the windows go round a place a frame.
    """
    img = g.blank()
    for y in range(6):
        for x in range(6):
            if x in (0, 5) and y in (0, 5):
                continue
            if x in (0, 5) or y in (0, 5):
                d = x + y
                c = g.PALE_HI if d < 4 else g.PALE_DK if d > 6 else g.PALE_LO
            else:
                c = g.PALE
            g.put(img, x, y, c)
    for k in (0, 4, 8):
        g.put(img, *REEL_RING[(k + frame) % len(REEL_RING)], TAPE[2])
    g.put(img, 2, 2, g.BRASS_HI)
    g.put(img, 3, 2, g.BRASS)
    g.put(img, 2, 3, g.BRASS_LO)
    g.put(img, 3, 3, g.BRASS_DK)
    for x in range(6):
        g.put(img, x, 6, g.cylinder_shade(x, 0, 5, g.PALE_HI, g.PALE, g.PALE_LO, g.PALE_DK))
        g.put(img, x, 7, g.cylinder_shade(x, 0, 5, TAPE[0], TAPE[1], TAPE[2], TAPE[3]))
    return img


def reel_turning(g):
    """The reel's frames while it plays, one over the next."""
    sheet = Image.new("RGBA", (16, 16 * REEL_FRAMES))
    for f in range(REEL_FRAMES):
        sheet.paste(reel(g, f), (0, 16 * f))
    return sheet


def parts(g):
    """The tape and the head, laid out for tools/gen_models_tape_deck.py (the swatches above)."""
    img = g.blank()
    g.rect(img, *TAPE_SIDE[:2], TAPE_SIDE[0] + TAPE_SIDE[2] - 1, TAPE_SIDE[1] + TAPE_SIDE[3] - 1, TAPE[1])
    g.rect(img, *TAPE_EDGE[:2], TAPE_EDGE[0] + TAPE_EDGE[2] - 1, TAPE_EDGE[1] + TAPE_EDGE[3] - 1, TAPE[0])
    plate(g, img, HEAD_TOP, (g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK))
    g.put(img, HEAD_TOP[0], HEAD_TOP[1] + 1, g.BRASS_LO)  # the head's gap across its top, where the tape runs
    g.put(img, HEAD_TOP[0] + 1, HEAD_TOP[1] + 1, g.BAR_SH)
    plate(g, img, HEAD_FRONT, g.DRAWN_STEEL)
    plate(g, img, HEAD_SIDE, g.DRAWN_STEEL)
    return img


def main(g):
    keep = g.FRONT_KEEP + SEG_DIM + (g.PALE_HI, g.PALE, g.PALE_DK, (176, 70, 58), (118, 46, 40))
    dark = g.save(front(g), g.BLOCK, "tape_deck_front", 7720, keep=keep, tuning=g.FRONT_SOFT)
    g.save_exact(front_playing(g, dark), g.BLOCK, "tape_deck_front_lit")
    (g.BLOCK / "tape_deck_front_lit.png.mcmeta").write_bytes(b'{"animation": {"frametime": 3}}\n')
    g.save(side(g), g.BLOCK, "tape_deck_side", 7721, tuning=g.FRONT_SOFT)
    g.save(top(g), g.BLOCK, "tape_deck_top", 7722, tuning=g.FRONT_SOFT)
    g.save_exact(parts(g), g.BLOCK, "tape_deck_parts")
    g.save_exact(reel(g), g.BLOCK, "tape_deck_reel")
    g.save_exact(reel_turning(g), g.BLOCK, "tape_deck_reel_turning")
    (g.BLOCK / "tape_deck_reel_turning.png.mcmeta").write_bytes(b'{"animation": {"frametime": 2}}\n')

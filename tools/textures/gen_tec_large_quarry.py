"""The Large Quarry's textures, run by gen_tec.py's main() with that module (its own look, 2026-12-04: the user,
「試しに新しいの作ってみて」, then of the trial 「それでいいよ。採用で。」).

The Quarry grown: the same lower cabinet and headframe, heavier, and in Tempered Velarium - what it is made of - where the
Quarry is brass. On its front, in place of the Quarry's window onto the pit, a screen showing its chunk map, a rectangle
of chunks chosen on it, lit while it digs. Its sides the Quarry's louvres beside a bolted Tempered Velarium plate. The
headframe (tools/gen_models.py's large_quarry lays it out): four dark steel uprights carrying two side beams, the crown
across between them in Tempered Velarium; under it the auger, half as wide again as the Quarry's, its flights Tempered
Velarium, going down through a collar of the same into the bore.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_large_quarry as s; s.main(g)"
"""
from PIL import Image

# Tempered Velarium, light to dark (Nookworks' tempered_velarium_ingot's own steps; a plate takes them from the third,
# the lighter only where a flight catches the light), and its cyan glint
TEMPERED = ((168, 190, 242), (118, 134, 214), (86, 96, 182), (60, 62, 144), (42, 38, 102), (26, 23, 82), (16, 11, 53))
GLINT, GLINT_HI = (70, 170, 226), (170, 226, 252)
# the screen: its dark glass, the map's grid, its chosen chunks' edge, a chunk dug, its own chunk
SCREEN = {False: ((14, 18, 40), (30, 40, 74), (46, 92, 128), (22, 28, 56), (92, 120, 150)),
          True: ((16, 26, 58), (40, 66, 116), (82, 196, 236), (24, 40, 80), (198, 240, 255))}
AUGER_FRAMES = 4
LOW = 6  # the cabinet's elevation from row 6, as the Quarry's (gen_tec.py's QUARRY_LOW)


def front(g, lit):
    """
    Its front: the lamp, and under it a screen in a Tempered Velarium bezel (columns 2..13, rows 9..13) showing its map -
    a grid of chunks on dark glass, the rectangle chosen on it edged, two of its chunks dug, and its own chunk at the
    map's middle - brighter while it digs.
    """
    img = g.low_front(LOW)
    hi, mid, lo, dk = TEMPERED[2], TEMPERED[3], TEMPERED[4], TEMPERED[5]
    g.rect(img, 2, 9, 13, 13, lo)
    g.hline(img, 2, 13, 9, hi)
    g.vline(img, 2, 9, 13, mid)
    g.hline(img, 3, 13, 13, dk)
    g.vline(img, 13, 10, 13, dk)
    glass, grid, edge, dug, own = SCREEN[lit]
    g.rect(img, 3, 10, 12, 12, glass)
    for x in range(3, 13):
        for y in range(10, 13):
            if (x + y) % 2 == 0:
                g.put(img, x, y, grid)
    for x in range(6, 12):                            # the rectangle chosen, its edge
        g.put(img, x, 10, edge)
        g.put(img, x, 12, edge)
    g.put(img, 6, 11, edge)
    g.put(img, 11, 11, edge)
    for x in (7, 8):                                  # two of its chunks dug
        g.put(img, x, 11, dug)
    g.put(img, 9, 11, grid)
    g.put(img, 4, 11, own)                            # its own chunk, outside what it digs
    return img


def plate(g, img, x0, y0, x1, y1):
    """
    A bolted Tempered Velarium plate: lit along its top and down its left, in shadow along its foot and right, a bolt at
    its upper left and lower right corners, and a short cyan glint across its middle.
    """
    hi, mid, lo, dk = TEMPERED[2], TEMPERED[3], TEMPERED[4], TEMPERED[5]
    g.rect(img, x0, y0, x1, y1, lo)
    g.hline(img, x0, x1, y0, hi)
    g.vline(img, x0, y0, y1, mid)
    g.hline(img, x0 + 1, x1, y1, dk)
    g.vline(img, x1, y0 + 1, y1, dk)
    g.put(img, x0 + 1, y0 + 1, g.STUD_HI)
    g.put(img, x1 - 1, y1 - 1, g.STUD_LO)
    mid_y = (y0 + y1) // 2
    g.put(img, x1 - 1, mid_y - 1, GLINT_HI)
    g.put(img, x0 + 1, mid_y + 1, GLINT)


def side(g):
    """Its sides: the Quarry's louvres for the drive, and beside them a bolted Tempered Velarium plate."""
    img = g.blank()
    g.low_cabinet(img, LOW)
    g.louvres(img, 3, 7, (8, 10, 12))
    plate(g, img, 9, 8, 12, 13)
    return img


def back(g):
    """Its back: louvres across it, for the drive."""
    img = g.blank()
    g.low_cabinet(img, LOW)
    g.louvres(img, 5, 10, (8, 10, 12))
    return img


def top(g):
    """Its lid: the frame round a dark plate, under the collar and the headframe."""
    img = g.blank()
    g.plan_cabinet(img)
    return img


def rig(g):
    """
    The headframe's steel and the collar, laid out for tools/gen_models.py's large_quarry: a side beam's long side
    (columns 0..11, rows 0..1), dark steel lit along its top, pale studs at its ends; its top (rows 2..3) and underside
    (rows 4..5); an upright's side (columns 12..13, rows 0..3), lit down its left, a bolt in it. The collar's top (columns
    0..9, rows 6..15): a Tempered Velarium ring bolted at its corners round the dark bore, its edge its own top row.
    """
    img = g.blank()
    g.hline(img, 0, 11, 0, g.DARK_HI)
    g.hline(img, 0, 11, 1, g.DARK_LO)
    for x in (0, 11):
        g.put(img, x, 0, g.STUD_HI)
        g.put(img, x, 1, g.STUD_LO)
    g.rect(img, 0, 2, 11, 3, g.DARK)
    g.hline(img, 0, 11, 2, g.DARK_HI)
    for x in (1, 10):
        g.put(img, x, 3, g.STUD)
    g.rect(img, 0, 4, 11, 5, g.DARK_DK)
    g.rect(img, 12, 0, 13, 3, g.DARK)                 # an upright's side
    g.vline(img, 12, 0, 3, g.DARK_HI)
    g.put(img, 13, 1, g.STUD_HI)
    hi, mid, lo, dk = TEMPERED[2], TEMPERED[3], TEMPERED[4], TEMPERED[5]
    g.rect(img, 0, 6, 9, 15, mid)                     # the collar's top: a ring round the bore
    g.hline(img, 0, 9, 6, hi)
    g.vline(img, 0, 6, 15, hi)
    g.hline(img, 1, 9, 15, dk)
    g.vline(img, 9, 7, 15, dk)
    g.rect(img, 2, 8, 7, 13, g.BAR_SH)
    g.hline(img, 2, 7, 8, g.DARK_DK)
    g.vline(img, 2, 8, 13, g.DARK_DK)
    for x, y in ((1, 7), (8, 7), (1, 14), (8, 14)):
        g.put(img, x, y, g.STUD_HI if x + y < 15 else g.STUD_LO)
    return img


def crown(g):
    """
    The crown across the headframe's top, laid out for tools/gen_models.py's large_quarry: its long side (columns 0..9,
    rows 0..1) - Tempered Velarium lit along its top, a sheave's dark slot at its middle, bolts at its ends; its end
    (columns 10..15, rows 0..1); its top (columns 0..9, rows 2..7), lit from the upper left round a steel grease cap, a
    glint along it; its underside (rows 8..13), in shadow, dark where the auger comes up into it.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    hi, mid, lo, dk, deep = TEMPERED[2], TEMPERED[3], TEMPERED[4], TEMPERED[5], TEMPERED[6]
    g.hline(img, 0, 9, 0, hi)
    g.hline(img, 0, 9, 1, lo)
    g.hline(img, 3, 6, 1, g.BAR_SH)                   # the sheave's slot
    g.hline(img, 4, 5, 0, mid)
    for x in (0, 9):
        g.put(img, x, 0, g.STUD_HI)
        g.put(img, x, 1, g.STUD_LO)
    g.hline(img, 10, 15, 0, mid)                      # its end
    g.hline(img, 10, 15, 1, dk)
    g.rect(img, 0, 2, 9, 7, mid)                      # its top
    g.hline(img, 0, 9, 2, hi)
    g.vline(img, 0, 2, 7, hi)
    g.hline(img, 1, 9, 7, dk)
    g.vline(img, 9, 3, 7, dk)
    for x in range(2, 8):
        g.put(img, x, 3, lo if x not in (2, 7) else mid)
    g.put(img, 2, 6, GLINT)
    g.put(img, 7, 3, GLINT_HI)
    for x, y, c in ((4, 4, g.STUD_HI), (5, 4, g.STUD), (4, 5, g.STUD_LO), (5, 5, g.STUD_DK)):
        g.put(img, x, y, c)
    g.rect(img, 0, 8, 9, 13, deep)                    # its underside
    g.rect(img, 2, 9, 7, 12, g.BAR_SH)
    return img


def auger(g, frame=0):
    """
    The auger, laid out for tools/gen_models.py's large_quarry: two strips of its sides (columns 0..5 and 6..11, rows 0..2,
    each a face six across, the four faces taking them in turn, so the flight runs on round it), a steel shaft shaded as
    the square shaft it is, a Tempered Velarium flight winding down it a row a column, a lit pixel and a shaded one
    trailing it, turning it {@code frame} steps winds it on; and its bit's end (columns 0..5, rows 4..9), a steel ring
    round a Tempered Velarium point, which the item shows under it.
    """
    from gen_tec import AUGER_STEEL
    face = (AUGER_STEEL[0], AUGER_STEEL[1], AUGER_STEEL[1], AUGER_STEEL[1], AUGER_STEEL[2], AUGER_STEEL[2])
    img = g.blank()
    for col in range(12):
        x = col % 6
        for y in range(3):
            k = (col + frame - y) % AUGER_FRAMES
            if k == 0:
                c = TEMPERED[0] if x < 3 else TEMPERED[1]
            elif k == 1:
                c = TEMPERED[3]
            else:
                c = face[x]
            g.put(img, col, y, c)
    g.rect(img, 0, 4, 5, 9, g.STUD_LO)
    g.hline(img, 0, 4, 4, g.STUD)
    g.vline(img, 0, 4, 8, g.STUD)
    g.hline(img, 1, 5, 9, g.STUD_DK)
    g.vline(img, 5, 5, 9, g.STUD_DK)
    g.rect(img, 2, 6, 3, 7, TEMPERED[1])
    g.put(img, 2, 6, GLINT_HI)
    g.put(img, 3, 7, TEMPERED[3])
    return img


def auger_turning(g):
    """The auger while it digs: its frames one under another, the flights winding round."""
    frames = Image.new("RGBA", (16, 16 * AUGER_FRAMES), (0, 0, 0, 0))
    for f in range(AUGER_FRAMES):
        frames.paste(auger(g, f), (0, 16 * f))
    return frames


def main(g):
    keep = g.FRONT_KEEP + TEMPERED + (GLINT, GLINT_HI) + SCREEN[False] + SCREEN[True]
    for lit in (False, True):
        g.save(front(g, lit), g.BLOCK, "large_quarry_front" + ("_lit" if lit else ""), 560, keep=keep, tuning=g.FRONT_SOFT)
    g.save(side(g), g.BLOCK, "large_quarry_side", 561, keep=keep + (g.PALE_HI, g.PALE_LO), tuning=g.FRONT_SOFT)
    g.save(back(g), g.BLOCK, "large_quarry_back", 563, keep=(g.DARK_HI,), tuning=g.FRONT_SOFT)
    g.save(top(g), g.BLOCK, "large_quarry_top", 562, tuning=g.FRONT_SOFT)
    g.save_exact(rig(g), g.BLOCK, "large_quarry_rig")
    g.save_exact(crown(g), g.BLOCK, "large_quarry_crown")
    g.save_exact(auger(g), g.BLOCK, "large_quarry_auger")
    g.save_exact(auger_turning(g), g.BLOCK, "large_quarry_auger_turning")
    (g.BLOCK / "large_quarry_auger_turning.png.mcmeta").write_bytes(b'{"animation": {"frametime": 3}}\n')

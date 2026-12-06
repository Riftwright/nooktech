"""The 23 item icons the author picked on 2026-12-04 (DECISIONS, "Twenty-three item icons redrawn"), run by gen_tec.py's
main() with that module: the four electrodes, the Zipline Anchor and Handle, the Ropeway Station, Tower and Gondola,
Slag, the five dusts, the Limestone Lump, Sinter, Iron Pellets, the Briquette, Steel Balls, the Weighted Core, Pitch and
Graphite. Drawn by Nookworks' icon session and picked by the author from its drafts beside the icons before them (which
gen_tec.py, gen_tec_ropeway, _steel, _parts, _centrifuge and _tools drew, and no longer do). The Ropeway Pier's draft was
not taken: its icon stays the block's own shape.

    python gen_tec_icons.py OUT_DIR      writes <item id>.png, 16x16 RGBA, into OUT_DIR (alone, Pillow only)

How they are drawn, after the author's own Coke and Coke Breeze: strong steps of light and dark, a ring of two fixed
colours (near black below and right of the shape, a step lighter above and left), bright highlights; every icon inside
14x14 with a clear pixel on each side; every pixel clear or solid; one viewing angle each. The six of the zipline and
ropeway are placed pixel by pixel with their own outlines (a ring laid round thin bars and ropes thickens them to a blob).
The five dusts share a heap of their own, nearer the Coke Breeze than Nookworks' (gen_materials.SULFUR_HEAP).
"""
import sys
from pathlib import Path
from PIL import Image

def from_map(rows, pal):
    """An icon from 16 strings of 16 letters; '.' or ' ' is clear."""
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [(i, len(r)) for i, r in enumerate(rows) if len(r) != 16] or len(rows)
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch not in ". ":
                px[x, y] = tuple(pal[ch]) + (255,)
    return im


def ring2(img, lit, dark):
    """A ring of two fixed colours round the shape, as the author's own icons have it: near black below and right of the
    shape, a step lighter above and left of it."""
    img = img.convert("RGBA")
    src = img.load()
    out = img.copy()
    o = out.load()
    solid = lambda x, y: 0 <= x < 16 and 0 <= y < 16 and src[x, y][3] == 255
    for y in range(16):
        for x in range(16):
            if src[x, y][3]:
                continue
            after = solid(x, y + 1) or solid(x + 1, y)
            before = solid(x, y - 1) or solid(x - 1, y)
            if after or before:
                o[x, y] = tuple(lit if after and not before else dark) + (255,)
    return out


def rows_at(spec):
    """An icon's inner rows from {y: (first x, "letters")}."""
    rows = [["."] * 16 for _ in range(16)]
    for y, (x0, letters) in spec.items():
        for i, ch in enumerate(letters):
            rows[y][x0 + i] = ch
    return ["".join(r) for r in rows]


def inside(pts, x, y):
    """Whether the point is in the polygon (even-odd)."""
    n, c = len(pts), False
    for i in range(n):
        (x1, y1), (x2, y2) = pts[i], pts[(i + 1) % n]
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            c = not c
    return c


def poly(img, pts, colour, within=None):
    """Fills the polygon's pixels (tested at their centres); only where `within` (a set of pixels) allows, if given."""
    done = set()
    for y in range(16):
        for x in range(16):
            if inside(pts, x + 0.5, y + 0.5) and (within is None or (x, y) in within):
                img.putpixel((x, y), tuple(colour) + (255,))
                done.add((x, y))
    return done


def mask(pts):
    return {(x, y) for y in range(16) for x in range(16) if inside(pts, x + 0.5, y + 0.5)}


def blank():
    return Image.new("RGBA", (16, 16))


# --------------------------------------------------------------------------------------------------------------------
# The electrodes
# --------------------------------------------------------------------------------------------------------------------

BRASS = {"Y": (255, 240, 176), "y": (236, 200, 108), "z": (206, 160, 72), "w": (168, 122, 42), "x": (122, 84, 24)}
RODS = {
    "iron": {"a": (226, 230, 238), "b": (178, 184, 196), "c": (132, 138, 154), "d": (92, 96, 114)},
    "graphite": {"a": (96, 102, 120), "b": (58, 62, 76), "c": (38, 41, 52), "d": (24, 26, 34)},
    "diamond": {"a": (226, 230, 238), "b": (178, 184, 196), "c": (132, 138, 154), "d": (92, 96, 114)},
    "velarium": {"a": (212, 198, 250), "b": (150, 122, 218), "c": (112, 80, 182), "d": (78, 50, 138)},
}
DIAMOND = {"a": (236, 255, 252), "b": (140, 240, 226), "c": (74, 196, 186), "d": (36, 132, 132)}

def electrode(material):
    """A thick rod on the diagonal (four diagonals across, six with its ring) from corner to corner as vanilla's rods lie,
    a brass terminal clamp round it near its upper end, the rod's own end showing beyond the clamp."""
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    rod = RODS[material]
    for y in range(16):
        for x in range(16):
            t, s = x + y - 15, x - y          # across the rod (-2..1), along it (-11 lower left .. 11 upper right)
            if -2 <= t <= 1 and -10 <= s <= 10:
                pal = rod
                if material == "diamond" and s <= -5:
                    pal = DIAMOND
                c = pal["a"] if t == -2 else pal["b"] if t == -1 else pal["c"] if t == 0 else pal["d"]
                if s <= -9:                    # its cut foot
                    c = pal["c"] if t <= -1 else pal["d"]
                if s >= 9:                     # its top end, catching the light
                    c = pal["a"] if t <= 0 else pal["b"]
                px[x, y] = c + (255,)
            if -3 <= t <= 2 and 4 <= s <= 5:   # the clamp, a pixel proud each side
                c = BRASS["Y"] if t == -3 else BRASS["y"] if t == -2 else BRASS["z"] if t <= 0 else BRASS["w"] if t == 1 else BRASS["x"]
                px[x, y] = c + (255,)
    if material == "diamond":
        for (x, y), k in {(3, 10): "a", (4, 10): "a", (3, 11): "b", (4, 11): "d", (2, 12): "a", (4, 12): "d", (3, 13): "d", (5, 11): "d"}.items():
            px[x, y] = DIAMOND[k] + (255,)       # facets: hard steps of light and dark
        for (x, y) in ((4, 9), (5, 9), (5, 10), (6, 10)):          # the steel collar the crystal is set in
            if px[x, y][3]:
                px[x, y] = (64, 68, 84, 255)
    if material == "velarium":
        for (x, y), c in {(4, 10): (172, 250, 222), (6, 8): (92, 210, 172), (3, 12): (236, 226, 255)}.items():
            px[x, y] = c + (255,)
    if material == "graphite":
        for (x, y) in ((5, 8), (3, 10)):
            px[x, y] = (128, 136, 158, 255)    # a faint sheen: graphite is not coal
    if material == "iron":
        px[5, 8] = (246, 248, 252, 255)
    lit, dark = {"iron": ((62, 66, 82), (26, 28, 38)), "graphite": ((24, 26, 34), (4, 4, 7)), "diamond": ((40, 60, 70), (14, 24, 32)),
                 "velarium": ((44, 26, 84), (20, 10, 44))}[material]
    return ring2(img, lit, dark)


# --------------------------------------------------------------------------------------------------------------------
# The dusts: one heap, five materials
# --------------------------------------------------------------------------------------------------------------------

# a cone heaped on the ground: straight slopes, a flat foot in shade, three grains rolled off it (vanilla's dusts are a
# round drop); lit from the upper left, its grains told by strong steps of light and dark as the author's Coke Breeze is
HEAP = rows_at({
    4: (7, "H4"),
    5: (6, "5H43"),
    6: (5, "455432"),
    7: (4, "45H45332"),
    8: (4, "54534231"),
    9: (3, "4535432321"),
    10: (3, "3443242211"),
    11: (3, "2323321211"),
    12: (4, "12212111"),
})
GRAINS = ((14, 11, "2"), (14, 13, "1"), (1, 12, "2"))
DUSTS = {
    # ramp 1..5 and H; ring lit, ring dark; flecks
    "iron_dust": ({"1": (42, 44, 52), "2": (70, 73, 84), "3": (100, 104, 116), "4": (134, 139, 151), "5": (172, 177, 188), "H": (240, 243, 250)},
                  (34, 36, 46), (14, 15, 21),
                  {(8, 9): (244, 247, 252), (5, 10): (244, 247, 252), (10, 8): (226, 230, 238), (7, 11): (36, 38, 46), (9, 10): (36, 38, 46)}),
    "slag_powder": ({"1": (44, 52, 42), "2": (68, 78, 62), "3": (94, 104, 84), "4": (122, 132, 108), "5": (152, 160, 134), "H": (206, 214, 188)},
                    (34, 40, 32), (14, 18, 13),
                    {(8, 9): (214, 222, 196), (5, 11): (30, 38, 30), (9, 10): (30, 38, 30), (7, 8): (30, 38, 30), (10, 12): (84, 70, 48)}),
    "limestone_powder": ({"1": (132, 124, 104), "2": (168, 160, 138), "3": (198, 190, 170), "4": (222, 216, 198), "5": (240, 236, 222), "H": (255, 253, 244)},
                         (104, 98, 82), (66, 62, 52),
                         {(8, 9): (150, 142, 122), (5, 10): (160, 152, 132), (10, 11): (132, 124, 104), (7, 12): (150, 142, 122), (9, 7): (168, 160, 138)}),
    "coal_dust": ({"1": (10, 10, 12), "2": (22, 22, 26), "3": (38, 38, 44), "4": (58, 58, 66), "5": (82, 82, 92), "H": (136, 138, 152)},
                  (6, 6, 8), (2, 2, 3),
                  {(8, 9): (104, 106, 118), (5, 10): (88, 90, 100), (10, 8): (70, 72, 82)}),
    "velarium_dust": ({"1": (44, 24, 84), "2": (72, 44, 130), "3": (108, 76, 178), "4": (148, 120, 216), "5": (184, 160, 240), "H": (232, 222, 255)},
                      (40, 22, 76), (22, 10, 46),
                      {(8, 9): (172, 250, 222), (5, 10): (92, 210, 172), (10, 8): (92, 210, 172), (8, 11): (60, 160, 140)}),
}

def dust(name):
    pal, lit, dark, flecks = DUSTS[name]
    img = from_map(HEAP, pal)
    for (x, y), c in flecks.items():
        assert img.getpixel((x, y))[3], (name, x, y)
        img.putpixel((x, y), c + (255,))
    img = ring2(img, lit, dark)
    for x, y, k in GRAINS:
        img.putpixel((x, y), pal[k] + (255,))
    return img


# --------------------------------------------------------------------------------------------------------------------
# Lumps: Limestone Lump, Slag, Sinter
# --------------------------------------------------------------------------------------------------------------------

def put(img, pts, c):
    for x, y in pts:
        if 0 <= x < 16 and 0 <= y < 16 and img.getpixel((x, y))[3]:
            img.putpixel((x, y), tuple(c) + (255,))

def limestone():
    # pale stone broken angular: three faces meeting at a corner - a lit top, a front in mid, a right side in shade;
    # a step broken out of its top right, bedding lines across its two sides, a crack down its front
    L = {"H": (255, 255, 250), "5": (232, 229, 216), "4": (202, 198, 182), "3": (168, 164, 148), "2": (130, 126, 112), "1": (94, 90, 78)}
    out = [(7, 3), (11, 2), (11, 4), (14, 4.6), (14, 10), (12.4, 12.2), (9, 13), (5, 13), (2, 11), (2, 7), (4, 5)]
    V = (7.6, 7.2)
    img = blank()
    body = mask(out)
    a = poly(img, [(2, 7), (4, 5), (7, 3), (11, 2), (11, 4), (13.2, 4.4), V], L["5"], body)
    b = poly(img, [V, (13.2, 4.4), (14, 4.6), (14, 10), (12.4, 12.2), (9, 13)], L["3"], body)
    c = poly(img, [(2, 7), V, (9, 13), (5, 13), (2, 11)], L["4"], body)
    for x, y in body - a - b - c:
        img.putpixel((x, y), L["3"] + (255,))
    put(img, [(x, y) for (x, y) in a if (x, y + 1) in c], L["H"])            # the top's front edge, lit
    put(img, [(6, 4), (7, 4), (5, 5), (9, 3)], L["H"])                       # its gleam
    put(img, [(9, 5), (8, 6), (11, 5), (6, 6)], L["4"])                      # grains on the top
    put(img, [(x, y) for (x, y) in b if y >= 10 or x >= 13], L["2"])        # the side falls into shade
    put(img, [(x, y) for (x, y) in b if y >= 12], L["1"])
    put(img, [(x, y) for (x, y) in c if y >= 12], L["3"])
    put(img, [(x, 10) for x in range(2, 9)], L["3"])                         # bedding
    put(img, [(x, 9) for x in range(9, 14)], L["2"])
    put(img, [(x, 7) for x in range(10, 14)], L["2"])
    put(img, [(5, 9), (5, 10), (4, 11), (4, 12)], L["2"])                    # a crack down the front
    put(img, [(6, 9), (5, 11)], L["5"])
    return ring2(img, (92, 88, 76), (44, 42, 36))

def slag():
    # melted and frozen, then broken: a glassy grey lump with a green cast - a broad lit face with a hard gleam along its
    # broken edge, its right in shade, gas bubbles in it (a dark pit, its far rim lit)
    S = {"H": (232, 238, 220), "5": (146, 156, 132), "4": (110, 120, 100), "3": (78, 88, 72), "2": (52, 60, 50), "1": (30, 36, 30), "p": (14, 18, 14)}
    out = [(5, 3), (8, 2), (9, 3.4), (12, 3), (14, 6), (13.4, 10), (11, 12.6), (7, 13), (3.4, 12), (2, 9), (2.4, 6)]
    V = (8.4, 7.4)
    img = blank()
    body = mask(out)
    a = poly(img, [(2.4, 6), (5, 3), (8, 2), (9, 3.4), V, (2, 9)], S["5"], body)
    b = poly(img, [(9, 3.4), (12, 3), (14, 6), (13.4, 10), (11, 12.6), (9.4, 13), V], S["3"], body)
    c = poly(img, [(2, 9), V, (9.4, 13), (7, 13), (3.4, 12)], S["4"], body)
    for x, y in body - a - b - c:
        img.putpixel((x, y), S["3"] + (255,))
    put(img, [(x, y) for (x, y) in a if ((x + 1, y) in b and y <= 5) or ((x, y + 1) in c and x <= 5)], S["H"])   # the lit face's broken edges gleam
    put(img, [(4, 5), (5, 4), (6, 4), (4, 6)], S["H"])
    put(img, [(6, 6), (5, 7), (7, 5)], S["4"])
    put(img, [(x, y) for (x, y) in b if y >= 9 or x >= 13], S["2"])
    put(img, [(x, y) for (x, y) in b if y >= 11], S["1"])
    put(img, [(x, y) for (x, y) in c if y >= 11], S["3"])
    put(img, [(x, y) for (x, y) in c if y >= 12], S["2"])
    # bubbles: shallow pits a step under the face they are in, each with its far rim lit - none paired with another, so
    # no two read as eyes
    for x, y, pit, rim in ((6, 8, "4", "H"), (11, 5, "2", "4"), (4, 10, "3", "5"), (11, 10, "1", "3"), (8, 11, "2", "4")):
        put(img, [(x, y)], S[pit])
        put(img, [(x, y + 1)], S[rim])
    return ring2(img, (34, 40, 34), (10, 13, 10))

def quicklime():
    # burnt lime: a heap of chalky white lumps, rounded where the fire took their edges, dry and matte - lit on their upper
    # left and falling to a pale grey, no gleam, as limestone's has; small dark pores where they meet
    Q = {"5": (252, 252, 246), "4": (234, 234, 226), "3": (208, 208, 200), "2": (174, 174, 166), "p": (128, 128, 120)}
    knobs = [(5.4, 6.0, 2.7), (10.4, 5.4, 2.5), (8.0, 9.4, 3.0), (4.2, 11.0, 2.3), (12.0, 10.4, 2.3)]
    img = blank()
    for cx, cy, r in sorted(knobs, key=lambda k: k[1]):
        for y in range(16):
            for x in range(16):
                dx, dy = x + 0.5 - cx, y + 0.5 - cy
                if dx * dx + dy * dy <= r * r:
                    d = (dx + dy) / r
                    img.putpixel((x, y), (Q["5"] if d < -0.55 else Q["4"] if d < 0.15 else Q["3"] if d < 0.8 else Q["2"]) + (255,))
    put(img, [(7, 7), (10, 8), (6, 9), (11, 12), (5, 13)], Q["p"])           # pores where the lumps meet
    put(img, [(5, 5), (10, 4), (9, 10)], Q["3"])                              # the chalk's grain on the lit tops
    return ring2(img, (122, 122, 114), (58, 58, 54))


def sinter():
    # fused grains: a knobbly lump of iron-grey clinker with fired red in it, each knob lit on its upper left, deep pores
    # between them
    T = {"H": (206, 198, 194), "5": (150, 140, 138), "4": (112, 102, 102), "3": (80, 72, 74), "2": (54, 48, 50), "1": (32, 28, 30),
         "p": (14, 11, 13), "r": (176, 84, 44), "R": (116, 52, 32)}
    knobs = [(5.0, 5.0, 2.6), (9.6, 4.4, 2.4), (12.2, 7.6, 2.2), (3.8, 9.0, 2.3), (8.0, 8.4, 2.9), (11.0, 11.0, 2.1), (6.0, 11.6, 2.0)]
    img = blank()
    for cx, cy, r in sorted(knobs, key=lambda k: k[1]):
        for y in range(16):
            for x in range(16):
                dx, dy = x + 0.5 - cx, y + 0.5 - cy
                if dx * dx + dy * dy <= r * r:
                    d = (dx + dy) / r
                    img.putpixel((x, y), (T["5"] if d < -0.55 else T["4"] if d < 0.15 else T["3"] if d < 0.8 else T["2"]) + (255,))
    for cx, cy, r in knobs[:2] + knobs[4:5]:                                 # a gleam on the three nearest the light
        put(img, [(int(cx - r * 0.45), int(cy - r * 0.45))], T["H"])
    put(img, [(7, 6), (10, 7), (5, 8), (9, 11), (12, 10)], T["p"])           # pores where the knobs meet
    put(img, [(6, 6), (10, 9), (12, 6)], T["r"])
    put(img, [(7, 7), (4, 11)], T["R"])
    return ring2(img, (38, 32, 34), (12, 9, 11))


# --------------------------------------------------------------------------------------------------------------------
# Pitch, Graphite, the Briquette, Iron Pellets, Steel Balls, the Weighted Core
# --------------------------------------------------------------------------------------------------------------------

def pitch():
    # a broken chunk of pitch: black and glassy, as obsidian breaks - a flat lit face with a slanting streak of gloss, a
    # darker face turned away with one small glint, its underside black with the ripples of the break. No light rim round
    # the top (that read as a pot's lid) and no brown (a leather sack)
    P = {"H": (240, 238, 234), "h": (146, 142, 140), "5": (86, 82, 81), "4": (58, 54, 53), "3": (40, 37, 36), "2": (27, 25, 24), "1": (12, 11, 11)}
    out = [(4, 3), (8, 3), (12, 6.5), (14, 9.5), (12.5, 12), (10, 13), (4.5, 13), (2, 10), (2, 6.5)]
    img = blank()
    body = mask(out)
    a = poly(img, [(4, 3), (8, 3), (9.5, 8), (2, 10), (2, 6.5)], P["4"], body)
    b = poly(img, [(8, 3), (12, 6.5), (14, 9.5), (9.5, 8)], P["2"], body)
    c = poly(img, [(2, 10), (9.5, 8), (14, 9.5), (12.5, 12), (10, 13), (4.5, 13)], P["1"], body)
    for x, y in body - a - b - c:
        img.putpixel((x, y), P["2"] + (255,))
    put(img, [(x, y) for (x, y) in a if (x + 1, y) in b], P["5"])            # the ridge between the lit face and the far one
    put(img, [(5, 4), (4, 5), (4, 6), (3, 7)], P["H"])                       # the gloss: a streak slanting down the lit face
    put(img, [(6, 4), (5, 5), (3, 8)], P["h"])
    put(img, [(6, 6), (5, 7), (7, 5)], P["5"])                               # and a fainter one beside it
    put(img, [(x, y) for (x, y) in b if (x - 1, y - 1) not in body or (x, y - 1) not in body], P["3"])   # the far face's top edge
    put(img, [(11, 8)], P["h"])                                              # its glint
    put(img, [(10, 8), (12, 9)], P["3"])
    put(img, [(4, 11), (5, 12), (6, 12), (8, 11), (9, 10), (7, 10)], P["2"])  # ripples of the break in the underside
    put(img, [(x, y) for (x, y) in c if (x, y - 1) in a], P["3"])            # the lit face's lower edge, a shade lighter
    return ring2(img, (36, 33, 32), (5, 4, 4))

def graphite():
    # a thick six-sided plate, as graphite's crystals are, lying a little tipped: its top silvery with a slanting sheen,
    # its sides dark and lined with its layers
    G = {"H": (238, 242, 250), "5": (176, 182, 196), "4": (132, 138, 154), "3": (94, 99, 114), "2": (62, 66, 80), "1": (38, 40, 52), "d": (20, 21, 29)}
    top = [(5, 3), (11, 3), (14, 6), (11, 9), (5, 9), (2, 6)]
    thick = 3.2
    img = blank()
    side = [(2, 6), (5, 9), (11, 9), (14, 6), (14, 6 + thick), (11, 9 + thick), (5, 9 + thick), (2, 6 + thick)]
    s = poly(img, side, G["2"])
    t = poly(img, top, G["4"])
    s -= t
    put(img, [(x, y) for (x, y) in s if x >= 11], G["1"])                    # the side turned from the light
    put(img, [(x, y) for (x, y) in s if (y - (9 if 5 <= x <= 10 else 0)) % 2 == 1 and 5 <= x <= 10], G["3"])   # layers
    put(img, [(x, y) for (x, y) in s if x < 5 and (x + y) % 2 == 0], G["3"])
    put(img, [(x, y) for (x, y) in s if x >= 11 and (y - x) % 2 == 0], G["d"])
    put(img, [(x, y) for (x, y) in t if (x, y + 1) in s], G["5"])            # the top's near edge, cut bright
    for x, y in t:                                                           # the sheen: a broad band and a thin one
        k = x + y
        if k in (10, 11):
            img.putpixel((x, y), G["H" if k == 10 else "5"] + (255,))
        if k == 14:
            img.putpixel((x, y), G["5"] + (255,))
        if k in (8, 17):
            img.putpixel((x, y), G["3"] + (255,))
    low = blank()
    low.paste(img, (0, 1))                                                   # a row lower: it lies on the slot's floor
    return ring2(low, (40, 42, 54), (10, 10, 15))

def briquette():
    # a honeycomb briquette: a drum of pressed coal dust seen from a little above, the holes of its draught through its top
    B = {"H": (176, 176, 192), "T": (126, 126, 140), "t": (92, 92, 104), "o": (6, 6, 8), "5": (60, 60, 68), "4": (44, 44, 51), "3": (31, 31, 37),
         "2": (21, 21, 26), "1": (12, 12, 15)}
    rows = rows_at({
        3: (5, "TTTTTT"),
        4: (3, "TTooTTooTT"),
        5: (2, "TooTTooTTooT"),
        6: (2, "5tooTTooTTt2"),
        7: (2, "554tttttt321"),
        8: (2, "554433333221"),
        9: (2, "554433333221"),
        10: (2, "554433333221"),
        11: (2, "454433333221"),
        12: (3, "4433333221"),
        13: (5, "333222"),
    })
    img = from_map(rows, B)
    put(img, [(5, 3), (6, 3), (3, 4), (4, 4), (2, 5)], B["H"])               # the top's far rim catching the light
    put(img, [(5, 7), (6, 7), (7, 7), (3, 6)], B["H"])                       # its near rim
    put(img, [(4, 9), (4, 10)], B["H"])                                      # a sheen down its lit side
    return ring2(img, (16, 16, 20), (3, 3, 4))

BALL4 = [".ab.", "aHbc", "bbcd", ".cd."]
BALL6 = ["..ab..", ".aHab.", "aHabbc", "bbcccd", ".dcce.", "..de.."]

def stamp(img, rows, x0, y0, pal):
    for dy, r in enumerate(rows):
        for dx, ch in enumerate(r):
            if ch != ".":
                img.putpixel((x0 + dx, y0 + dy), tuple(pal[ch]) + (255,))

def pellets():
    # iron ore rolled into balls and fired: six small ones heaped three, two, one - the dark grey-red of fired ore, a
    # hard gleam on each
    P = {"H": (220, 214, 218), "a": (128, 116, 122), "b": (94, 84, 92), "c": (64, 56, 64), "d": (38, 32, 40)}
    img = blank()
    for x, y in ((6, 4), (4, 7), (8, 7), (2, 10), (6, 10), (10, 10)):
        stamp(img, BALL4, x, y, P)
    return ring2(img, (36, 28, 34), (12, 8, 11))

def steel_balls():
    # three bearing balls, two with one on top: polished steel - a white gleam, a dark underside, light thrown back up
    # from below
    S = {"H": (250, 252, 255), "a": (160, 174, 198), "b": (106, 121, 148), "c": (62, 73, 97), "d": (30, 36, 52), "e": (122, 137, 164)}
    img = blank()
    for x, y in ((5, 3), (2, 8), (8, 8)):
        stamp(img, BALL6, x, y, S)
    return ring2(img, (40, 44, 56), (14, 16, 22))

def weighted_core():
    # a core seen face-on: an eight-sided block of hardened steel, bevelled and bolted, tempered velarium glowing in the
    # round window at its middle
    W = {"H": (206, 214, 228), "5": (150, 158, 172), "4": (112, 120, 134), "3": (78, 86, 100), "2": (50, 56, 68), "1": (30, 34, 44),
         "k": (16, 18, 26), "v": (36, 34, 96), "u": (60, 62, 144), "V": (96, 108, 196), "g": (176, 228, 252)}
    rows = rows_at({
        2: (5, "H55554"),
        3: (4, "H5444443"),
        4: (3, "H544444432"),
        5: (2, "H5443kkkk332"),
        6: (2, "544kkVVukk32"),
        7: (2, "544kVgVVuk32"),
        8: (2, "544kVVVuuk22"),
        9: (2, "543kkuuvkk21"),
        10: (2, "4433kkkk2221"),
        11: (3, "4333222221"),
        12: (4, "33222211"),
        13: (5, "222111"),
    })
    img = from_map(rows, W)
    put(img, [(4, 4), (11, 4), (4, 11)], W["H"])                              # bolts, each with its shadow
    put(img, [(5, 5), (12, 5), (5, 12)], W["1"])
    put(img, [(11, 11)], W["4"])
    return ring2(img, (36, 40, 52), (8, 9, 14))


# --------------------------------------------------------------------------------------------------------------------
# The zipline and the ropeway
# --------------------------------------------------------------------------------------------------------------------

# the ropeway's black steel, lifted enough to show its shape on the slot's grey; its brass, wire rope, leather and tub.
# These are drawn whole, edges and all (no ring laid on after): a ring round every thin bar would thicken it to a blob.
PAL = {
    "H": (156, 164, 178), "5": (108, 114, 128), "4": (76, 81, 94), "3": (52, 56, 67), "2": (34, 37, 46), "1": (20, 22, 29), "o": (9, 10, 14),
    "Y": (255, 236, 160), "y": (232, 192, 96), "z": (190, 142, 56), "x": (122, 84, 26),
    "R": (214, 218, 224), "r": (150, 154, 162), "q": (84, 87, 96),
    "W": (232, 236, 242), "a": (186, 192, 200), "b": (146, 152, 162), "c": (106, 112, 124), "d": (74, 79, 91), "e": (48, 52, 62), "i": (30, 33, 41),
    "L": (188, 122, 68), "l": (140, 84, 42), "m": (88, 50, 24),
    "w": (236, 232, 220), "g": (70, 150, 90),
}

MAPS = {
    # the post with its wire rope: black steel on a spread foot, brass bands, the rope running off from under its cap
    "zipline_anchor": [
        "................",
        "...ooooo........",
        "..oH5443o.......",
        "..o55432oqR.....",
        "...oyzxo.qrR....",
        "...o543o...rR...",
        "...o543o....rR..",
        "...o543o.....rR.",
        "...oyzxo......q.",
        "...o543o........",
        "...o543o........",
        "...oyzxo........",
        "..o55433o.......",
        ".oH5544332o.....",
        ".oooooooooo.....",
        "................",
    ],
    # a trolley riding a sloping wire rope - two sheaves over it, a steel cheek under - and the bar to hang from
    "zipline_handle": [
        "................",
        "......ooo.......",
        ".Rr..o5y5o......",
        "...Rro4z4o......",
        ".....RoooRr.....",
        "......o5o..Rr...",
        "......o4o....Rr.",
        ".....o5o4o......",
        "....o5o.o4o.....",
        "...o5o...o4o....",
        "..o5o.....o3o...",
        ".ooooooooooooo..",
        ".oLlLlLlLlLlmo..",
        ".ooooooooooooo..",
        "................",
        "................",
    ],
    # the tub under its hanger: a grey steel tub seen a little from above, its inside dark, hung by a black bail from a
    # two-sheave carriage on the rope
    "gondola": [
        "................",
        ".....oo..oo.....",
        ".rRrRoyooyoRrRr.",
        ".....o5443o.....",
        "....ooo53ooo....",
        "...o55444332o...",
        "..o53oooooo32o..",
        ".oo4o......o3oo.",
        ".oWaaaaaaaaabco.",
        ".oaiiiiiiiiiico.",
        ".oWWWaaaaaabbco.",
        "..oaabaabaabco..",
        "..oaaaabbbbcdo..",
        "...obbbbccddo...",
        "....oooooooo....",
        "................",
    ],
    # the station: its bullwheel seen from a little above on a lattice mast, the machine box at its foot
    "ropeway_station": [
        "................",
        "....oooooooo....",
        "..oo55555544oo..",
        ".o554..54..433o.",
        ".o54...43...32o.",
        ".o5433oyyo2232o.",
        ".o44...43...22o.",
        ".o443..32..322o.",
        "..oo43333322oo..",
        "....ooo53ooo....",
        "..oooooooooooo..",
        "..oH554444332o..",
        "..o5y4433w3x2o..",
        "..o4433333222o..",
        "..oooooooooooo..",
        "................",
    ],
    # the tower: a lattice mast, its crossarm carrying a sheave at each end, the rope over them
    "ropeway_tower": [
        "................",
        ".ooo........ooo.",
        ".oyo........oyo.",
        ".o555444433322o.",
        ".ooooo4oo2ooooo.",
        "......43.2......",
        "......4.32......",
        ".....4.23.2.....",
        ".....43..22.....",
        ".....4.33.2.....",
        "....4..23..2....",
        "....43....22....",
        "....4.3..2.2....",
        "...4...33...2...",
        "..444......222..",
        "................",
    ],
}

def draw(name):
    return from_map(MAPS[name], PAL)


ICONS = {
    "iron_electrode": lambda: electrode("iron"), "graphite_electrode": lambda: electrode("graphite"),
    "diamond_electrode": lambda: electrode("diamond"), "velarium_electrode": lambda: electrode("velarium"),
    "zipline_anchor": lambda: draw("zipline_anchor"), "zipline_handle": lambda: draw("zipline_handle"),
    "ropeway_station": lambda: draw("ropeway_station"), "ropeway_tower": lambda: draw("ropeway_tower"), "gondola": lambda: draw("gondola"),
    "slag": slag, "limestone_lump": limestone, "quicklime": quicklime, "sinter": sinter,
    "iron_dust": lambda: dust("iron_dust"), "limestone_powder": lambda: dust("limestone_powder"), "coal_dust": lambda: dust("coal_dust"),
    "slag_powder": lambda: dust("slag_powder"), "velarium_dust": lambda: dust("velarium_dust"),
    "iron_pellets": pellets, "briquette": briquette, "steel_balls": steel_balls, "weighted_core": weighted_core,
    "pitch": pitch, "graphite": graphite,
}

def main(g):
    """Saves every icon as drawn into the add-on's item textures (gen_tec's save_exact: each pixel meant)."""
    for name, make in ICONS.items():
        g.save_exact(make(), g.ITEM, name)


if __name__ == "__main__":
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for name, make in ICONS.items():
        make().save(out / f"{name}.png")
    print(len(ICONS), "icons written to", out)

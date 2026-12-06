"""The Ropeway's textures, run by gen_tec.py's main() with that module.

The Ropeway Station's foot is a framed cabinet as the add-on's machines are: its front the drive's tachometer beside
louvres, the lamp low at the right; its sides louvres over a hatch; its top the frame round the plate the
drive shaft rises through. Over it the frame and deck are the Zipline Anchor's dark steel (its post and plate textures,
already drawn); the bull wheel is a sheet of its own for tools/gen_models_ropeway.py, in Hardened Steel's cool grey - the
quenched steel it is made of - its groove dark, its hub brass - and so are the tower's sheaves and the gondola's grip
wheels, from the same sheet. The tower's lattice is a sheet with holes: two angle-iron legs down its edges, a girt across
every eight rows, and the bracing crossed between them in edge-joined steps, the sky showing through. The gondola's bucket is riveted plate in the same grey-blue as the wheel, lit along its rolled rim, with
a darker inside.

The Ropeway Cable's item is its heavy rope wound on a wooden cable drum, its end run off into a poured socket, or off
toward the node it was started at (a silhouette of its own: it was the Zipline Cable's coil in a darker grey). The
Gondola's, the Ropeway Station's and the Ropeway Tower's items are gen_tec_icons.py's (redrawn and picked by the author,
2026-12-04).

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_ropeway as s; s.main(g)"
"""
from PIL import Image

import texkit
from gen_tec_centrifuge import NEEDLE_TIP, REDLINE  # the Centrifuge's tachometer's, so the two read as one make of gauge

# Hardened Steel's ramp (gen_tec_steel.py's HARDENED), light to dark: the wheel, the bucket, the cable
HARD = ((144, 152, 166), (110, 118, 132), (80, 88, 102), (56, 62, 74), (34, 38, 48), (18, 20, 26))
DIAL = ((236, 232, 220), (204, 198, 184))
NEEDLE = (30, 30, 34)


def station_front(g):
    """The front: the drive's tachometer (columns 3..8, rows 3..8) beside louvres, the lamp low at the right as on every
    full cabinet. A square panel meter as the Centrifuge's: the red band down the face's right at its top, the needle
    from its pivot at the lower left up to it, dark at its root and lighter at its tip (two dark pixels alone on the face
    read as a dice's two). Kept square: a round pale face with a dark pixel in its middle reads as an eye."""
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    g.window(img, 3, 3, 8, 8)
    g.rect(img, 4, 4, 7, 7, DIAL[0])
    g.hline(img, 4, 7, 7, DIAL[1])
    g.put(img, 7, 4, REDLINE)
    g.put(img, 7, 5, REDLINE)
    g.put(img, 4, 7, NEEDLE)
    g.put(img, 5, 6, NEEDLE)
    g.put(img, 6, 5, NEEDLE_TIP)
    g.louvres(img, 10, 12, (4, 6, 8))
    g.lamp(img, 11, 13)
    return img


def station_side(g):
    """Its sides: louvres high up over the drive, and a hatch below, bolted at two corners."""
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    g.louvres(img, 3, 12, (4, 6))
    g.rect(img, 4, 9, 11, 12, g.DARK_LO)
    g.hline(img, 4, 11, 9, g.DARK_HI)
    g.vline(img, 4, 9, 12, g.DARK_HI)
    g.hline(img, 5, 11, 12, g.DARK_DK)
    g.vline(img, 11, 10, 12, g.DARK_DK)
    for x, y in ((5, 10), (10, 11)):
        g.put(img, x, y, g.STUD_LO)
    return img


def station_top(g):
    """Its top: the frame round a dark plate, the drive shaft's collar in its middle (where the frame's shaft rises)."""
    img = g.blank()
    g.plan_cabinet(img)
    g.rect(img, 6, 6, 9, 9, g.BRASS_LO)
    g.hline(img, 6, 9, 6, g.BRASS_HI)
    g.rect(img, 7, 7, 8, 8, g.BAR_SH)
    return img


# The tower's sheaves (tools/gen_models_ropeway.py tower()): each flange three stacked boxes, (half-width across z,
# half-height) about z 8, y 4.5 - the stepped disc they make seen side-on is drawn on the wheel's sheet in one frame,
# so the three boxes' coplanar faces all take the same texel at the same point (each box mapped on its own, its lit
# edge fell in a different place over the overlap and flickered).
SHEAVE_STEPS = ((1.0, 3.5), (2.2, 2.6), (3.0, 1.2))
# where that frame lies on the sheet: z 5..11 to columns 9..14, y 8..1 to rows 8..14
SHEAVE_UV = (9, 8)
# the Gondola grip's two small wheels the same way: (half-width across z, half-height) about its y 9.5, a 3x3 frame
GRIP_STEPS = ((0.6, 1.5), (1.2, 1.1), (1.5, 0.5))
GRIP_UV = (5, 9)


def stepped_disc(g, img, u0, v0, w, h, steps):
    """The disc stacked boxes of {@code steps} make, seen side-on, drawn in its frame {@code w} x {@code h} at
    ({@code u0}, {@code v0}): Hardened Steel's mid grey, lit along its upper left outline and shaded along its lower right
    (as every face is lit), the frame's corners outside it in the outline's tones, so a box's edge that just reaches one
    shows its rim and not a stray colour."""
    cu, cv = w / 2, h / 2

    def inside(x, y):
        return any(abs(x + 0.5 - cu) < dz and abs(y + 0.5 - cv) < dy for dz, dy in steps)

    for y in range(h):
        for x in range(w):
            edge = not inside(x, y) or not all(inside(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            lean = (x + 0.5 - cu) + (y + 0.5 - cv)
            c = HARD[1] if not edge else HARD[0] if lean < 0 else HARD[2] if lean > 0 else HARD[1]
            g.put(img, u0 + x, v0 + y, c)


def wheel(g):
    """
    The bull wheel's sheet, which the tower's sheaves and the gondola's grip wheels share (all Hardened Steel): rows 0..3
    the rim's outside - lit at the top, the groove dark across its middle (rows 1..2), where the rope runs round; rows
    4..7 the rim from above and below (its pieces take the plain rows 5..6 on top and row 7 under); row 8 (columns 0..7)
    a spoke, and columns 0..3 rows 8..11 plain mid grey, for the grip's and its clamps' narrow faces and the bull wheel's
    hub underneath; columns 5..7 rows 9..11 a grip wheel's face; column 8 rows 8..15 the same plain grey, for a sheave
    flange's edges (half a pixel wide); columns 9..14 rows 8..14 a sheave's face, the stepped disc its boxes make
    (SHEAVE_STEPS); columns 0..7 rows 12..15 the hub's cap, brass round a dark nut.
    The sheaves were Nookworks' galvanized steel, near white, its texels squeezed eight to a pixel on a flange half a
    pixel thick: against the sky each read as a white daisy, the brightest thing on the tower.
    """
    img = g.blank()
    for y, c in enumerate((HARD[0], HARD[4], HARD[5], HARD[2])):
        g.hline(img, 0, 15, y, c)
    for y, c in enumerate((HARD[0], HARD[1], HARD[1], HARD[2])):
        g.hline(img, 0, 15, 4 + y, c)
    g.rect(img, 0, 8, 15, 15, HARD[2])
    g.hline(img, 0, 7, 8, HARD[1])
    g.rect(img, 0, 8, 3, 11, HARD[1])
    g.vline(img, 8, 8, 15, HARD[1])
    stepped_disc(g, img, *GRIP_UV, 3, 3, GRIP_STEPS)
    stepped_disc(g, img, *SHEAVE_UV, 6, 7, SHEAVE_STEPS)
    for y in range(12, 16):
        for x in range(8):
            dx, dy = x + 0.5 - 4, y - 12 + 0.5 - 2
            g.put(img, x, y, g.BRASS_HI if dx + dy < -1 else g.BRASS if dx + dy < 1 else g.BRASS_DK)
    g.rect(img, 3, 13, 4, 14, g.DARK)
    return img


def lattice(g):
    """
    A face of the tower's lattice, columns 4..11 (the model's panels take that strip): angle-iron legs down columns 4 and
    11, lit on the left; a girt across rows 0 and 8; between them the bracing crossed corner to corner, each brace a
    two-pixel staircase - every step sharing an edge with the next, its lower pixel a shade darker (lit from above) - the
    two braces crossing in a small knot, a gusset; the rest clear. Drawn for 16 columns so the sheet tiles as any block
    face does. The braces were a pixel wide on the pure diagonal, touching only at their corners, one of them alternating
    two tones: with the far panel seen through the near one the tower read as confetti, scattered dark squares.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    leg_lit, leg, leg_dk = g.DARK_HI, g.DARK, g.DARK_LO
    for y in range(16):
        g.put(img, 4, y, leg_lit)
        g.put(img, 11, y, leg_dk)
    for y in (0, 8):
        g.hline(img, 4, 11, y, leg_lit)
    for half in (0, 8):
        for i in range(6):
            for x in (5 + i, 10 - i):
                g.put(img, x, half + 1 + i, leg)
                if half + 2 + i <= half + 7:
                    g.put(img, x, half + 2 + i, leg_dk)
    g.put(img, 4, 0, (leg_lit[0] + 20, leg_lit[1] + 20, leg_lit[2] + 20))
    return img


# The gondola's bucket, worked over by hand rather than by texkit (whose grain beside the rivets read as more rivets out
# of line, and whose specks inside read as holes): every pixel a tone on Hardened Steel's ramp taken in fractions, so a
# plate is many close greys, not one - lit at its top and darkening toward the seam under it, pillowed between its
# stiffeners, with a faint mottle of cool and warm (patches three pixels across, and single pixels) - and grime gathered
# low and run down from the rivets in short tears. Rivets and the bars they hold stay crisp: a head a light pixel over a
# dark one. The user, 2026-11-04: the flat fills and ruled lines looked unfinished beside the tower and the station.
GRIME = (70, 64, 58)
BUCKET_LIFT = 0.5


def _tone(v):
    """Hardened Steel's ramp at {v}, 0 (its lightest) to 5 (its darkest), between its steps; the bucket's own tones sit
    half a step lighter than they were drawn (BUCKET_LIFT), the plate in the shade under the line sinking to black."""
    v = max(0.0, min(5.0, v - BUCKET_LIFT))
    i = min(int(v), 4)
    f = v - i
    lo, hi = HARD[i], HARD[i + 1]
    return tuple(round(lo[k] + (hi[k] - lo[k]) * f) for k in range(3))


def _mix(c, d, t):
    return tuple(round(c[k] + (d[k] - c[k]) * t) for k in range(3))


def _hash(x, y, seed):
    h = (x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)
    h = (h * 2654435761) & 0xFFFFFFFF
    h ^= h >> 15
    h = (h * 2246822519) & 0xFFFFFFFF
    return ((h >> 8) & 0xFFFF) / 0xFFFF * 2 - 1


def _patch(x, y, seed, size=3.0):
    """Smooth noise {size} pixels across, -1..1, wrapping at 16 so a face still tiles."""
    fx, fy = x / size, y / size
    x0, y0 = int(fx), int(fy)
    tx, ty = fx - x0, fy - y0
    tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
    cells = round(16 / size)

    def at(i, j):
        return _hash(i % cells, j % cells, seed)
    top = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * tx
    bottom = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * tx
    return top + (bottom - top) * ty


def _grain(x, y, seed, patch=0.22, pixel=0.16):
    return patch * _patch(x, y, seed) + pixel * _hash(x, y, seed + 7)


# the bucket's outer face is columns 2..13, rows 0..10 of its sheet (tools/gen_models_ropeway.py's walls); its corners
# angle iron down columns 2 and 13, a flat bar across rows 6 and 7, rivets along it and down the corners
BAR = 6
BAR_RIVETS = (4, 6, 9, 11)
CORNER_RIVETS = (3, 9)


def bucket(g):
    """The bucket's plate: the rolled lip lit along row 0 over its shadow, two plates between the corner irons either side
    of the flat bar, each lit at its top and shading down to the bar or the foot, grime low and under the rivets."""
    img = g.blank()
    for y in range(16):
        for x in range(16):
            r = min(y, 10)
            if r == 0:
                v = 0.35 + 0.25 * _hash(x, y, 31)
            elif r == 1:
                v = 2.6
            else:
                # the plate above the bar (rows 2..5) and below it (8..10): lit at its top, darker toward its foot
                top, bottom = (2, 5) if r < BAR else (8, 10)
                t = (r - top) / max(1, bottom - top)
                v = 0.85 + 0.6 * t + (0.2 if r >= 8 else 0.0)
                if x in (3, 12):
                    v += 0.45  # in the corner iron's shadow
                elif x in (4, 11):
                    v += 0.15
                v += _grain(x, y, 33, patch=0.2, pixel=0.12)
            c = _tone(v)
            if r >= 9:
                c = _mix(c, GRIME, 0.1 + 0.06 * _patch(x, y, 35) + (0.06 if r == 10 else 0.0))
            g.put(img, x, y, c)
    # the flat bar: its top edge lit, its face, its underside dark, the plate under it in its shadow
    for x in range(3, 13):
        g.put(img, x, BAR, _tone(0.55 + 0.12 * _hash(x, BAR, 37)))
        g.put(img, x, BAR + 1, _tone(2.3 + 0.12 * _hash(x, BAR + 1, 37)))
    # the corner irons: the left one lit along its edge, the right one turned from the light
    for y in range(2, 16):
        r = min(y, 10)
        g.put(img, 2, y, _tone(0.5 + 0.08 * r + 0.12 * _hash(2, y, 39)))
        g.put(img, 13, y, _tone(1.6 + 0.08 * r + 0.12 * _hash(13, y, 39)))
    # rivets: a head lit over its shadow; tears of grime run down under the bar's
    for x in BAR_RIVETS:
        g.put(img, x, BAR, _tone(0.1))
        g.put(img, x, BAR + 1, _tone(3.4))
        for y, t in ((BAR + 2, 0.28), (BAR + 3, 0.14)):
            g.put(img, x, y, _mix(_tone(1.7), GRIME, t))
    for y in CORNER_RIVETS:
        g.put(img, 2, y, _tone(0.05))
        g.put(img, 2, y + 1, _tone(2.4))
        g.put(img, 13, y, _tone(0.6))
        g.put(img, 13, y + 1, _tone(3.0))
    # a scuff: a bright scratch where a load was dragged along it
    for x, y in ((8, 9), (9, 9), (10, 9)):
        g.put(img, x, y, _tone(0.35 + 0.1 * _hash(x, y, 41)))
    # the wall's narrow edges (column 0 seen end on): the plate's cut edge, lit
    for y in range(16):
        g.put(img, 0, y, _tone(0.8 + 0.08 * min(y, 10) + 0.1 * _hash(0, y, 43)))
    return img


def bucket_inside(g):
    """Its inner walls: the plate in the bucket's own shadow, the lip's inner edge lit, the back of the flat bar a dark
    seam, darker and dirtier toward the floor."""
    img = g.blank()
    for y in range(16):
        for x in range(16):
            r = min(y, 10)
            if r == 0:
                v = 1.5 + 0.2 * _hash(x, y, 51)
            else:
                v = 2.55 + 0.11 * r + _grain(x, y, 53, patch=0.25, pixel=0.14)
                if r == BAR + 1:
                    v += 0.5  # the bar's rivet line seen through
                if x in (2, 13):
                    v += 0.4  # the corners, out of the light
            c = _tone(v)
            if r >= 7:
                c = _mix(c, GRIME, 0.12 + 0.05 * (r - 7) + 0.1 * _patch(x, y, 55))
            g.put(img, x, y, c)
    for x in BAR_RIVETS:  # the rivets' tails, flush and dull
        g.put(img, x, BAR + 1, _tone(2.6))
    return img


def bucket_floor(g):
    """Its floor: ribbed plate across the line, each rib lit along its top with its shadow under it and plate between,
    worn bright in the middle where feet and loads go, grimy round the edges."""
    img = g.blank()
    for y in range(16):
        for x in range(16):
            edge = min(x - 3, 12 - x, y - 3, 12 - y)  # the floor shown is columns and rows 3..12
            worn = 0.35 if edge >= 2 else 0.15 if edge >= 1 else 0.0
            rib = y % 3
            v = (1.45 if rib == 0 else 3.55 if rib == 1 else 2.45) - worn
            v += _grain(x, y, 61, patch=0.25, pixel=0.16 if rib == 2 else 0.08)
            c = _tone(v)
            if edge <= 0:
                c = _mix(c, GRIME, 0.25 + 0.1 * _patch(x, y, 63))
            g.put(img, x, y, c)
    return img


def main(g):
    keep = g.FRONT_KEEP + DIAL + (NEEDLE, NEEDLE_TIP, REDLINE)
    g.save(station_front(g), g.BLOCK, "ropeway_station_front", 540, keep=keep, tuning=g.FRONT_SOFT)
    g.save(station_side(g), g.BLOCK, "ropeway_station_side", 541, tuning=g.FRONT_SOFT)
    g.save(station_top(g), g.BLOCK, "ropeway_station_top", 542, tuning=g.QUIET)
    g.save_exact(wheel(g), g.BLOCK, "ropeway_wheel")
    g.save_exact(lattice(g), g.BLOCK, "ropeway_tower_lattice")
    # the bucket's three sheets shaded and grained by hand (see bucket), so saved as drawn
    g.save_exact(bucket(g), g.BLOCK, "gondola_bucket")
    g.save_exact(bucket_inside(g), g.BLOCK, "gondola_bucket_inside")
    g.save_exact(bucket_floor(g), g.BLOCK, "gondola_bucket_floor")

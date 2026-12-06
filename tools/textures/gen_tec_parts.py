"""The end-game parts' item textures (DECISIONS, "End-game parts, 0.3.0"), run by gen_tec.py's main() with that module.

Drawn as the steelworks' materials are (tools/textures/gen_tec_steel.py), lit from the upper left and ringed as Nookworks'
items are (texkit's outline), each pixel meant, so saved as drawn. Every round part sits inside pixels 1..14, so the
ring closes all round it: run out to the sprite's edge, a disc had no ring on its left and top and read as cut off.

- Steel Wire: the Wire Drawer's spool (gen_tec's wire_spool), wound in steel's cool blue-grey - iron's is near white;
- (Steel Balls: gen_tec_icons.py, redrawn and picked by the author, 2026-12-04;)
- Bearing Races: the two rings of a bearing face-on, outer and inner, in polished steel (STEEL's upper steps, not
  Hardened Steel's - on its dark steps the old ones read as a black tyre), the groove between them black; 14 across ringed,
  as vanilla's round items are, centred with the same space all round;
- Precision Bearing: the same rings with eight balls in the groove, each a 2x2 with its gleam at the upper left and its
  shade at the lower right - the brightest thing in the sprite, so they read as balls and not as holes in a wheel - the
  bore open, so the slot shows through it (the user's pick B, 2026-11-24, drawn by Nookworks' icon session);
- Forged Rotor: a hub with five curved blades round it in Hardened Steel, each blade lit along its leading edge and
  shaded along its trailing one, a breath of straw temper colour on the hub's lit rim at the blades' roots where the
  forging heated them, the bore dark;
- Armature (once the High-Speed Motor): a motor's wound rotor with no housing - a
  laminated steel core with copper wound in its slots, the commutator's bars and a bearing at each end of the shaft;
- Magnetic Tape: a reel of brown iron-oxide tape - its pale flange with three windows through which the wound tape
  shows, a gloss round the pack, the hub's bore dark, its loose end trailing off the lower right.

Temper colour is laid as a run along an edge, never as single pixels: one straw or blue pixel on its own read as a speck
of dirt or rust (the visual review, 2026-11-04), so the races and the bearing, which are not tempered, carry none.

Run alone from the mod folder (with Nookworks' tools/textures on PYTHONPATH):
  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_parts as p; p.main(g)"
"""
import math

from PIL import Image

import gen_tec_steel as steel
import texkit

CLEAR = (0, 0, 0, 0)
# steel's ramp, darkest first (gen_tec_steel.STEEL), and Hardened Steel's darker one
STEEL = steel.STEEL
HARD = steel.HARDENED
# the rotor's ramp: Hardened Steel's above its near-black foot, with steel's top step as the gleam a blade's edge
# catches - on Hardened Steel's six dull steps alone the rotor's shaded half went black (9..21) into one dark mass
MACHINED = HARD[1:] + (STEEL[5],)
# the rotor's temper colour: straw, the first colour steel takes as it heats, toned to sit by the hub's lit steel
TEMPER_STRAW = (158, 136, 96)
# the Steel Wire's spool: steel's upper shades, lit to dark, for wire_spool's (hi, mid, lo, dk) - a step under them, the
# winding sank into the spool's near-black flanges and the wire read as a black spool; no brighter than steel's 204 top,
# so it stays bluer and darker than the Iron Wire's near white
WIRE = (STEEL[5], STEEL[4], STEEL[3], STEEL[2])
# the same lit to mid on the reel, its shade and dark a notch bluer and darker: on the reel's brass at 16 px the steel
# winding and the Iron Wire's near white read as one pale cylinder
WIRE_REEL = WIRE[:2] + ((104, 116, 140), (70, 79, 100))
# the tape: iron oxide on its backing, dark brown
TAPE = ((40, 26, 18), (58, 38, 26), (78, 52, 36), (100, 70, 48), (132, 98, 70))
# the reel's flange, lit to dark: Nookworks' pale steel a step down from its top (PALE, PALE_LO, PALE_DK and a darker
# one), so the reel reads as a reel without becoming the brightest thing among the dark parts; and its bore
FLANGE = ((199, 202, 207), (164, 168, 175), (124, 128, 136), (100, 104, 112))
BORE = (52, 50, 46)


def blank():
    return Image.new("RGBA", (16, 16), CLEAR)


def put(img, x, y, c):
    steel.put(img, x, y, c)


def shade(ramp, v):
    return steel.shade(ramp, max(0.0, min(1.0, v)))


def towards_light(dx, dy, r):
    """How far the point (dx, dy) from a centre lies towards the upper-left light: 1 there, -1 at the lower right."""
    return -(dx + dy) / r * 0.7 if r else 0.0


# polished bearing steel: the rings' steps (gen_tec_steel.STEEL's upper ones), a ball's gleam, the groove
BEARING_RING = {"hi": STEEL[5], "lit": STEEL[4], "mid": STEEL[3], "sh": STEEL[2]}
BEARING_BALL = {"g": (222, 228, 238), "b": STEEL[5], "d": STEEL[3]}
BEARING_GROOVE = (24, 24, 30)


def bearing_ring(img, cx, cy, radius, n_in, n_out):
    """A face-on ring between n_in and n_out of radius: its outer edge lit at the upper left, its inner edge at the lower
    right, the face between them light."""
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            n = math.hypot(dx, dy) / radius
            if not n_in <= n <= n_out:
                continue
            ul = -(dx + dy) / max(math.hypot(dx, dy), 0.01)
            w = n_out - n_in
            if n > n_out - 0.4 * w:
                c = BEARING_RING["hi"] if ul > 0.9 else BEARING_RING["lit"] if ul > -0.3 else BEARING_RING["sh"]
            elif n < n_in + 0.4 * w:
                c = BEARING_RING["lit"] if ul < -0.6 else BEARING_RING["mid"] if ul < 0.5 else BEARING_RING["sh"]
            else:
                c = BEARING_RING["lit"] if ul > -0.2 else BEARING_RING["mid"]
            put(img, x, y, c)


def bearing_groove(img, cx, cy, radius, n_in, n_out):
    for y in range(16):
        for x in range(16):
            if n_in <= math.hypot(x + 0.5 - cx, y + 0.5 - cy) / radius <= n_out:
                put(img, x, y, BEARING_GROOVE)


def bearing_balls(img, cx, cy, radius, pitch, count, phase):
    """count balls round the groove, each a 2x2 (gleam, two lit, one shaded), the upper ones first."""
    spots = set()
    for k in range(count):
        a = 2 * math.pi * k / count + phase
        spots.add((round(cx + pitch * radius * math.cos(a) - 1), round(cy + pitch * radius * math.sin(a) - 1)))
    for x, y in sorted(spots, key=lambda p: p[1]):
        put(img, x, y, BEARING_BALL["g"]); put(img, x + 1, y, BEARING_BALL["b"])
        put(img, x, y + 1, BEARING_BALL["b"]); put(img, x + 1, y + 1, BEARING_BALL["d"])


def races():
    # centred on the pixel corner (8, 8), 12 across before the ring: 14x14 ringed, one pixel clear all round
    img = blank()
    bearing_ring(img, 8, 8, 6, 0.70, 1.0)
    bearing_ring(img, 8, 8, 6, 0.28, 0.50)
    return texkit.outline(img)


def bearing():
    img = blank()
    bearing_groove(img, 8, 8, 6, 0.42, 0.78)
    bearing_ring(img, 8, 8, 6, 0.78, 1.0)
    bearing_ring(img, 8, 8, 6, 0.30, 0.50)
    bearing_balls(img, 8, 8, 6, 0.63, 8, math.pi / 8)
    return texkit.outline(img)


def rotor():
    """
    Five blades curving round a hub, shaded by blade rather than by which way each faces: every blade lit along its
    leading edge, mid along its body and dark along its trailing edge, with only a mild lean to the upper left - shaded
    by its angle from the centre, the whole lower-right half went near black and the blades never read as blades. The
    hub a ring round its square bore, its rim lit to the upper left, a short run of straw temper colour where it is lit.
    """
    img = blank()
    cx, cy, blades = 8.0, 8.0, 5
    step = 2 * math.pi / blades
    hub = 2.9
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = math.hypot(dx, dy)
            if r > 6.9:
                continue
            ul = towards_light(dx, dy, r)
            if r <= hub:
                if r > hub - 1.0:  # the hub's rim
                    c = TEMPER_STRAW if ul > 0.6 else shade(MACHINED, 0.55 + 0.4 * ul)
                else:
                    c = shade(MACHINED, 0.35)
                put(img, x, y, c)
                continue
            phase = ((math.atan2(dy, dx) + 0.30 * r) % step) / step  # the blades sweep back as they go out
            if phase > 0.5:
                continue
            if phase < 0.15:
                v = 0.86 + 0.06 * ul  # the leading edge
            elif phase > 0.36:
                v = 0.18 + 0.06 * ul  # the trailing edge
            else:
                v = 0.5 + 0.12 * ul
            put(img, x, y, shade(MACHINED, v))
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):  # the bore, square on the centre
        put(img, x, y, HARD[0])
    return texkit.outline(img)


def armature(g):
    """
    The Armature seen from its side, its shaft level across it: a laminated steel core with the copper winding laid in
    its slots and bulging round its ends, the commutator's copper bars on the shaft at its right, a bearing at each end
    of the shaft - a motor's wound rotor, no housing round it. The core's plates show as a pale and a dark line by turns
    only along its lit top: by turns down the whole core, crossed with the copper rows, they made a plaid. The shaft
    stops a pixel short of each edge so the ring closes round its ends.
    """
    img = blank()
    for x in range(1, 15):  # the shaft, through it end to end
        put(img, x, 7, steel.STEEL[5] if x not in (1, 14) else steel.STEEL[4])
        put(img, x, 8, steel.STEEL[3])
    core = (steel.STEEL[4], steel.STEEL[3], steel.STEEL[2], steel.STEEL[1])
    for x in range(4, 10):  # the core, lit at its top, its plates' lines on its top row
        for y in range(3, 13):
            i = min(3, int((y - 3) / 9 * 4))
            put(img, x, y, core[i + 1] if y == 3 and x % 2 else core[i])
    copper = (g.COPPER_HI, g.COPPER, g.COPPER_LO, g.COPPER_DK)
    for y in (4, 6, 9, 11):  # the winding in the core's slots, crossing it
        for x in range(4, 10):
            put(img, x, y, copper[0 if y == 4 else 1 if y == 6 else 2 if y == 9 else 3] if x % 2 == 0 else copper[min(3, (y - 4) // 2 + 1)])
    for x in (3, 10):  # the winding's ends bulging out of the core either side
        for y in range(4, 12):
            put(img, x, y, copper[1 if y < 7 else 2 if y < 10 else 3])
    for x in (11, 12):  # the commutator: copper bars round the shaft, a dark gap between them
        for y in range(5, 11):
            put(img, x, y, (g.COPPER_HI if y == 5 else g.COPPER if y < 8 else g.COPPER_LO) if y % 2 == 1 else g.COPPER_DK)
    for x in (1, 14):  # the bearings: steel rings on the shaft at its ends, a pixel of shaft still showing inside each
        for y in range(6, 10):
            put(img, x, y, steel.STEEL[4] if y == 6 else steel.STEEL[3] if y < 9 else steel.STEEL[2])
    return texkit.outline(img)


def tape():
    """
    A reel of tape: its pale flange round the outside and in three thin spokes to the hub, and through the three wide
    windows between them the brown pack of wound tape, lit to the upper left, a gloss ringing it where the turns catch
    the light; the bore square on the centre, the loose end trailing off the lower right. A plain brown disc with a pale
    hub read as a cookie or a button; the windows say reel. Ringed from the flange's own colours (the windows counted as
    flange), so the ring is the reel's grey, not the tape's brown round a pale edge.
    """
    img, ring_from = blank(), blank()
    cx = cy = 8.0
    big = 6.9
    step = 2 * math.pi / 3
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = math.hypot(dx, dy)
            if r > big:
                continue
            ul = towards_light(dx, dy, r)
            phase = ((math.atan2(dy, dx) + math.pi / 2) % step) / step
            if 2.0 < r < big - 1.0 and 0.08 < phase < 0.86:  # a window onto the pack
                v = 0.45 + 0.25 * -(dx + dy) / big + (0.18 if 4.2 < r < 4.9 else 0.0)
                c, under = shade(TAPE, v), FLANGE[3]
            elif r > big - 1.0:  # the flange's rim
                c = FLANGE[0] if ul > 0.35 else FLANGE[1] if ul > -0.2 else FLANGE[2] if ul > -0.7 else FLANGE[3]
                under = c
            else:  # the spokes and the hub
                c = FLANGE[0] if r < 2.4 and ul > 0.5 else FLANGE[1] if ul > 0 else FLANGE[2]
                under = c
            put(img, x, y, c)
            put(ring_from, x, y, under)
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        put(img, x, y, BORE)
    for x, y, c in ((12, 13, TAPE[2]), (13, 13, TAPE[2]), (13, 14, TAPE[1]), (14, 14, TAPE[1])):  # its loose end
        put(img, x, y, c)
        put(ring_from, x, y, c)
    ringed = texkit.outline(ring_from)
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3]:
                ringed.putpixel((x, y), img.getpixel((x, y)))
    return ringed


def main(g):
    item = g.ITEM
    g.save_exact(g.wire_spool(WIRE_REEL), item, "steel_wire")
    g.save_exact(races(), item, "bearing_races")
    g.save_exact(bearing(), item, "precision_bearing")
    g.save_exact(rotor(), item, "forged_rotor")
    g.save_exact(armature(g), item, "armature")
    g.save_exact(tape(), item, "magnetic_tape")
    print("end-game parts' textures written")

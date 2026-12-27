"""The steelworks' and the tar's textures, run by gen_tec.py at the end of its own (its extras): the materials (pig iron,
steel and the Coke Breeze; slag, the dusts, the Limestone Lump, sinter, iron pellets, the briquette and pitch are
gen_tec_icons.py's since 2026-12-04, coke the author's own), the liquids and their buckets and bottles, the machines'
faces, the steel block and the decoration. Drawn with gen_tec's helpers and Nookworks' kits (texkit, itemkit, its ingot's
placed bar, its heap and its liquids' animation), finished as gen_tec finishes its own.

Rolled steel (the Block of Steel, the H-beam, the catwalk, the Reinforced Machine Chassis) is drawn in whole rows or
columns - a mill rolls its streaks along the bar - and given a mill's grain, soft streaks a few levels lighter or darker
along the way it was rolled, tiled every block, so a beam stacked on a beam, or a catwalk laid by a catwalk, shows no
seam: texkit's speckle on a plain plate read as andesite or deepslate, even its quiet finish's flecks as holes, and saved
flat it was vector-flat (the visual reviews, 2026-10-29). Its grey is a cool one, as saturated as Nookworks' galvanised
and black iron are; bluer, it read as blue plastic beside them.
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[3].parents[0] / "mine_mod" / "tools" / "textures"))
import gen_liquids  # noqa: E402  (Nookworks': its liquids' animation, read only)
import gen_materials  # noqa: E402  (Nookworks': its ingot, nugget and heap, placed by hand)
import itemkit  # noqa: E402
import texkit  # noqa: E402

CLEAR = (0, 0, 0, 0)
# steel: a cool gunmetal blue-grey, darker and bluer than iron's white, from its foot to its ridge - its ridge no
# brighter than 204: on the same bar as Nookworks' Zinc Ingot, a step under zinc's ramp with a near-white ridge, the two
# were twins on the hotbar (the review, 2026-10-29); greyer, it would meet pig iron's neutral grey
STEEL = ((28, 32, 40), (52, 58, 70), (82, 90, 104), (112, 122, 138), (150, 160, 176), (178, 188, 204))
# and its mark, which zinc's smooth bar lacks: two streaks along its lit top as the mill rolled it, as the Block of
# Steel's grain runs - one a breath darker beside the ridge, one a breath lighter down the middle (gen_materials.BAR's
# top face: its ridge the 7s, the streaks the two lines of pixels behind it)
STEEL_DARK_STREAK = ((5, 5), (6, 5), (7, 6), (8, 6), (9, 7))
STEEL_LIGHT_STREAK = ((6, 4), (8, 5), (10, 6), (11, 7))
STEEL_TOP = ((7, 5), (9, 6))  # the bar's own flecks on that line, taken to the top's shade so the light streak runs on
# pig iron: matte cast grey on Nookworks' bar, its top no brighter than 152 (steel's catches 204), crusted with the sand
# of its mould and notched where the runner was broken off: a brown-grey ramp read as vanilla's netherite ingot
PIG = {"1": (40, 40, 42), "2": (52, 52, 54), "3": (66, 66, 68), "4": (92, 92, 92), "5": (116, 116, 114), "6": (138, 136, 132),
       "7": (152, 150, 144)}
PIG_SAND, PIG_SAND_DK, PIG_NOTCH = (168, 142, 106), (132, 108, 80), (84, 84, 84)
# a catwalk's rails, posts and toe board: Nookworks' near-black frame steel, bare (DECISIONS: steel decoration has no
# rust and no paint) - their tops lit, the top of a side catching the light, the sides, the undersides shaded, the
# darkest under them; a brass cap on each post (tools/gen_models_steel.py). Painted safety yellow, they were the loudest
# thing in the steelworks and read as plastic; a steel grey would have melted into the deck's
RAIL = ((78, 82, 89), (62, 65, 71), (50, 53, 58), (38, 40, 44), (26, 28, 31))


def put(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), tuple(c[:3]) + ((c[3],) if len(c) > 3 else (255,)))


def shade(colours, v):
    """A colour from a ramp (darkest first) by v in 0..1."""
    i = max(0, min(len(colours) - 1, int(round(v * (len(colours) - 1)))))
    return colours[i]


def rock(seed, colours, corners=7, rx=6.0, ry=5.2, cx=7.5, cy=8.0, pores=0, pore=None, gloss=(), speckle=0.0):
    """
    A broken rock: an outline of {@code corners} straight edges, each its own facet, shaded as a flat face turned that
    way from the upper-left light - the top facets bright, those towards the lower right dark - with a middle face
    between; {@code pores} dark holes, {@code gloss} pixels taking the brightest shade, a little {@code speckle}. A pixel
    the outline cut off with fewer than two of its four sides on the rock is taken off before the pores go in: the ring
    wrapped such a one-pixel spur as a nub (the slag's, at its left and its foot). Coke has none, so it is unchanged.
    """
    rng = random.Random(seed)
    angles = sorted(rng.uniform(0, 2 * math.pi) for _ in range(corners))
    radii = [rng.uniform(0.9, 1.06) for _ in range(corners)]
    pts = [(cx + rx * r * math.cos(a), cy + ry * r * math.sin(a)) for a, r in zip(angles, radii)]
    img = Image.new("RGBA", (16, 16), CLEAR)

    def inside(px, py):
        n = len(pts)
        hit = False
        for i in range(n):
            (x0, y0), (x1, y1) = pts[i], pts[(i + 1) % n]
            if (y0 > py) != (y1 > py) and px < x0 + (py - y0) * (x1 - x0) / (y1 - y0):
                hit = not hit
        return hit

    for y in range(16):
        for x in range(16):
            if not inside(x + 0.5, y + 0.5):
                continue
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx / rx, dy / ry)
            if d < 0.45:
                v = 0.62
            else:
                a = math.atan2(dy, dx)
                k = min(range(corners), key=lambda i: abs(math.remainder(a - (angles[i] + angles[(i + 1) % corners]
                                                                              + (2 * math.pi if i == corners - 1 else 0)) / 2, 2 * math.pi)))
                mid = (angles[k] + angles[(k + 1) % corners] + (2 * math.pi if k == corners - 1 else 0)) / 2
                v = 0.5 + 0.45 * math.cos(mid - math.radians(225))
            v = max(0.0, min(1.0, v + rng.uniform(-speckle, speckle)))
            put(img, x, y, shade(colours, v))
    spurs = [(x, y) for y in range(16) for x in range(16) if img.getpixel((x, y))[3]
             and sum(1 for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1))
                     if 0 <= x + ox < 16 and 0 <= y + oy < 16 and img.getpixel((x + ox, y + oy))[3]) < 2]
    for x, y in spurs:
        img.putpixel((x, y), CLEAR)
    if pores:
        cells = [(x, y) for y in range(2, 14) for x in range(2, 14) if img.getpixel((x, y))[3]
                 and all(img.getpixel((x + ox, y + oy))[3] for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
        for x, y in rng.sample(cells, min(pores, len(cells))):
            put(img, x, y, pore)
    for x, y in gloss:
        if img.getpixel((x, y))[3]:
            put(img, x, y, colours[-1])
    return texkit.outline(img)


def placed(rows, shades, flecks=()):
    """Nookworks' ingot or nugget, placed by hand, in shades; flecks as (x, y, colour) laid on it."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row.replace("t", "3").replace("u", "5").replace("v", "6")):
            if ch != ".":
                put(img, x, y, shades[ch])
    ring = texkit.outline(img)
    for x, y, c in flecks:
        if img.getpixel((x, y))[3]:
            put(ring, x, y, c)
    return ring


def heap(ramp, flecks):
    """A dust on Nookworks' own heap (its Sulfur Dust's and Salt's, as vanilla's gunpowder and sugar are peaked) in
    {@code ramp}, with its three grains rolled off the foot unringed, as Nookworks lays them, and flecks on it."""
    img = itemkit.sprite(gen_materials.SULFUR_HEAP, ramp)
    for x, y, c in ((13, 13, "4"), (14, 12, "3"), (1, 14, "3")):
        put(img, x, y, ramp[c])
    for x, y, c in flecks:
        put(img, x, y, c)
    return img


def bottle_fill(light, mid, deep):
    """The liquid seen through a glass bottle (the vanilla bottle drawn over it): its lit meniscus, deepening downwards."""
    body = ((7, 7, 9), (8, 6, 10), (9, 5, 11), (10, 5, 11), (11, 5, 11), (12, 5, 11), (13, 6, 10))
    img = Image.new("RGBA", (16, 16), CLEAR)
    for row, first, last in body:
        for x in range(first, last + 1):
            t = (row - 7) / 6 * 0.8
            c = light if row == 8 else tuple(round(a + (b - a) * t) for a, b in zip(mid, deep))
            put(img, x, row, c)
    return img


# ---------------------------------------------------------------- the materials


COKE_BREEZE = {"1": (30, 32, 38), "2": (50, 52, 60), "3": (72, 75, 84), "4": (98, 101, 112), "5": (132, 136, 148)}
COKE_BREEZE_FLECKS = ((6, 7, (176, 182, 198)), (9, 9, (176, 182, 198)), (12, 11, (150, 156, 172)), (5, 10, (14, 14, 17)),
                      (8, 11, (14, 14, 17)), (10, 8, (14, 14, 17)), (3, 12, (14, 14, 17)), (11, 10, (120, 124, 138)))
# steel hardened in brine: darker than the bright bar it was, the scale of the quench on it, a cool grey, a breath of
# temper colour where its edge cooled first - one run along the front's lower left edge, straw through bronze and purple
# to blue as temper colour grades; the mill streaks still along its top. As a straw pair and a blue pair at the bar's
# two ends, it read as a rust speck and a blue chip
HARDENED = ((18, 20, 26), (34, 38, 48), (56, 62, 74), (80, 88, 102), (110, 118, 132), (144, 152, 166))
HARDENED_TEMPER = ((2, 7, (150, 130, 92)), (3, 7, (150, 130, 92)), (4, 7, (132, 108, 90)), (4, 8, (112, 98, 116)),
                   (5, 9, (84, 102, 148)), (6, 9, (84, 102, 148)))


def mill_streaks(shades):
    """The Steel Ingot's streaks (STEEL_DARK_STREAK and the rest) as flecks laid on its bar."""
    def between(a, b):
        return tuple((x + y) // 2 for x, y in zip(shades[a], shades[b]))
    return ([(x, y, between("5", "6")) for x, y in STEEL_DARK_STREAK] + [(x, y, between("6", "7")) for x, y in STEEL_LIGHT_STREAK]
            + [(x, y, shades["6"]) for x, y in STEEL_TOP])


# An ingot as a small block, a slab 7x3 and one high on a foot 8x4 and two high (as Nookworks' in its oil cauldron): the
# faces of both on one sheet, a pixel of it one of the block's, in gen_materials.BAR's shades
QUENCHED_SHEET = [
    "7777776.........",  # the slab's top, 7x3, its ridge along the back
    "6666665.........",
    "6555554.........",
    "54444443........",  # the foot's top, 8x4: only its edge shows, half a pixel wide
    "44444433........",
    "44444433........",
    "33333332........",
    "6555545.444.....",  # the slab's long side, and its end
    "44443443.3433...",  # the foot's long side, and its end
    "33322332.2322...",
]
QUENCHED_TEMPER = ((0, 7, (150, 130, 92)), (1, 7, (150, 130, 92)), (1, 8, (132, 108, 90)), (2, 8, (112, 98, 116)),
                   (3, 8, (84, 102, 148)), (4, 8, (84, 102, 148)))


def quenched_bar(shades, flecks=()):
    """QUENCHED_SHEET in shades: the mill's two streaks along the slab's top, then flecks over it."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y, row in enumerate(QUENCHED_SHEET):
        for x, c in enumerate(row):
            if c != ".":
                put(img, x, y, shades[c])
    dark = tuple((a + b) // 2 for a, b in zip(shades["5"], shades["6"]))
    light = tuple((a + b) // 2 for a, b in zip(shades["6"], shades["7"]))
    for x in range(1, 6):
        put(img, x, 1, dark)
    for x in range(2, 6):
        put(img, x, 2, light if x < 5 else dark)
    for x, y, c in flecks:
        put(img, x, y, c)
    return img


def materials(g):
    item = g.ITEM
    steel = gen_materials.bar_shades(STEEL)
    g.save_exact(placed(gen_materials.BAR, steel, flecks=mill_streaks(steel)), item, "steel_ingot")
    g.save_exact(placed(gen_materials.NUGGET, steel), item, "steel_nugget")
    g.save_exact(placed(gen_materials.BAR, PIG, flecks=((7, 5, PIG_NOTCH), (8, 6, PIG_NOTCH), (4, 7, PIG_SAND), (9, 9, PIG_SAND),
                                                        (12, 8, PIG_SAND), (3, 6, PIG_SAND_DK), (6, 8, PIG_SAND_DK),
                                                        (10, 8, PIG_SAND_DK))), item, "pig_iron")
    # coke: a porous silver-grey lump, the metallic sheen coke has, full of the holes its gas left
    coke = ((22, 22, 26), (46, 48, 54), (72, 74, 82), (100, 102, 110), (136, 138, 146), (178, 180, 188))
    g.save_exact(rock(611, coke, corners=11, rx=7.0, ry=6.0, pores=18, pore=(12, 12, 14), speckle=0.12), item, "coke")
    # slag, pitch, the limestone lump, sinter, the dusts, iron pellets and the briquette: gen_tec_icons.py (2026-12-04)
    g.save_exact(heap(COKE_BREEZE, COKE_BREEZE_FLECKS), item, "coke_breeze")
    # the Steel Ingot out of the fire in Nookworks' own red-hot ramp, its mill streaks still on it, and hardened; its core
    # white-hot, a pale grey, where Nookworks' red-hot Velarium Ingot (the bare bar) glows yellow - the two read apart
    # (the user, 2026-11-06, D03-9: they looked all but alike)
    hot = {**gen_materials.RED_HOT_BAR, "6": (226, 196, 172), "7": (238, 234, 228)}
    g.save_exact(placed(gen_materials.BAR, hot, flecks=mill_streaks(hot)), item, "red_hot_steel_ingot")
    hard = gen_materials.bar_shades(HARDENED)
    g.save_exact(placed(gen_materials.BAR, hard, flecks=mill_streaks(hard) + list(HARDENED_TEMPER)), item, "hardened_steel")
    # and both as they lie in the Brine Cauldron (tools/gen_models_steel.py's quench): the hardened one its run of temper
    # colour along the lower edge of its slab and foot, the one that came too late the mill's streaks alone
    g.save_exact(quenched_bar(hard, QUENCHED_TEMPER), g.BLOCK, "quenched_steel_hardened")
    g.save_exact(quenched_bar(steel), g.BLOCK, "quenched_steel_plain")


# ---------------------------------------------------------------- the liquids

TAR = [gen_liquids.rgba((14, 12, 11), 255), gen_liquids.rgba((26, 23, 21), 255), gen_liquids.rgba((40, 36, 33), 255),
       gen_liquids.rgba((58, 53, 49), 255)]
# coal tar's sheen, as creosote's below: the streaks about 20 L* over its surface, as biodiesel's visible step is, and
# the glint a faint step over them - a near-white glint (L* 67 on a surface of 15) blinked alone in every block of a
# pool as a grid of white specks, and the brighter streaks tiled as a grid of grey dashes (the texture review, round 3)
TAR_LIGHT, TAR_GLINT = gen_liquids.rgba((92, 87, 82), 255), gen_liquids.rgba((110, 104, 98), 255)
# creosote: the dark olive-brown real creosote oil has, soft as biodiesel's surface - its amber-brown was a twin of
# Nookworks' biodiesel in a tank, a bucket and a bottle, and its hard blotches read as dirt. Its four stops lie close,
# about 1.5x apart from the darkest to the lightest, as Nookworks' oils' do: 2.4x apart, its swells broke into hard dark
# and light blotches that tiled across a pool as a camouflage chevron (the texture review, 2026-11-04). The soft streaks
# and the glint over them carry its sheen, matched to biodiesel's visible step over its surface (about 20 L*), not its
# ratio, since on a dark oil the same ratio barely shows; the glint a faint step over the streak. Left as bright as they
# were over the old, lighter ramp, the streaks tiled across a pool as a grid of yellow dashes and the lone glints as a
# grid of pale dots (round 2). The fog (TecLiquids, 0x3A3414) sits in the middle of the ramp.
CREOSOTE = [gen_liquids.rgba((44, 38, 15), 215), gen_liquids.rgba((51, 45, 18), 210), gen_liquids.rgba((58, 51, 21), 205),
            gen_liquids.rgba((67, 59, 25), 205)]
CREOSOTE_LIGHT, CREOSOTE_GLINT = gen_liquids.rgba((104, 93, 41), 210), gen_liquids.rgba((118, 106, 50), 220)
# benzene: crude benzol, nearly colourless - a faint pale straw, greyed, and clear: its stops let a little over half the
# light of what lies under a pool through (alpha 112-120, where Nookworks' oils keep 142-150), close together as the
# oils' are, so the floor shows through it under a light straw haze. Clearer, it was lost: at 68-76, and still at
# 96-104, a pool in the game was all but invisible - a pit with a dirt floor, its ripples only faint marks on its walls
# (2026-11-07, the agent client beside water, vegetable oil and creosote). Thin as water: its ripples and the glint over
# them near white and well over the surface's opacity, the light on a clear liquid that shows it is there, as many as
# the oils carry; the fog (TecLiquids, 0xB4AF8C) a step under the ramp, so the view through it is not washed out.
BENZENE = [gen_liquids.rgba((176, 170, 126), 120), gen_liquids.rgba((186, 180, 136), 116), gen_liquids.rgba((195, 190, 146), 112),
           gen_liquids.rgba((204, 200, 156), 112)]
BENZENE_LIGHT, BENZENE_GLINT = gen_liquids.rgba((236, 234, 212), 176), gen_liquids.rgba((250, 250, 240), 208)


def liquids(g):
    import json
    for flow, size, suffix in ((False, 16, "still"), (True, 32, "flow")):
        # coal tar: opaque, nearly black, slow heavy swells and a dull sheen, as mercury is drawn but dark
        tar = gen_liquids.liquid(size, flow, 71, TAR, steps=5, big=(2, 3), fine=(3, 4), contrast=1.0, lift=0.7, strokes=2,
                                 stroke_len=(3, 6), stroke_colour=TAR_LIGHT, glints=1, glint_colour=TAR_GLINT)
        creosote = gen_liquids.liquid(size, flow, 73, CREOSOTE, steps=5, big=(2, 3), fine=(3, 5), contrast=0.6, strokes=2,
                                      stroke_len=(6, 9), stroke_colour=CREOSOTE_LIGHT, glints=1, glint_colour=CREOSOTE_GLINT,
                                      bands=gen_liquids.BANDS, slant=not flow, soft=True, life=(14, 22))
        # benzene: thin and clear, its few long soft ripples on a slant while still, as the oils' are, a little quicker
        benzene = gen_liquids.liquid(size, flow, 79, BENZENE, steps=5, big=(2, 3), fine=(3, 5), contrast=0.6, strokes=2,
                                     stroke_len=(6, 9), stroke_colour=BENZENE_LIGHT, glints=1, glint_colour=BENZENE_GLINT,
                                     bands=gen_liquids.BANDS, slant=not flow, soft=True, life=(14, 22))
        for img, name, frametime in ((tar, f"coal_tar_{suffix}", 4), (creosote, f"creosote_oil_{suffix}", 3),
                                     (benzene, f"benzene_{suffix}", 2)):
            g.BLOCK.mkdir(parents=True, exist_ok=True)
            img.save(g.BLOCK / f"{name}.png")
            (g.BLOCK / f"{name}.png.mcmeta").write_bytes((json.dumps({"animation": {"frametime": frametime}}) + "\n").encode("utf-8"))
    # coal tar's bucket: near black was the empty bucket's own inside, so its surface is browner at the middle, a curved
    # gleam runs across it and a drip of the goo hangs over the front rim, as lava's bucket shows its own
    tar_bucket = itemkit.bucket_fill(((20, 18, 16), (46, 40, 34), (70, 64, 60), (150, 144, 138)),
                                     glints=((5, 3, (150, 144, 138)), (6, 3, (150, 144, 138)), (7, 3, (150, 144, 138)),
                                             (8, 3, (110, 104, 98)), (12, 5, (40, 36, 33)), (12, 6, (40, 36, 33)),
                                             (12, 7, (20, 18, 16))))
    g.save_exact(tar_bucket, g.ITEM, "coal_tar_bucket_fill")
    # creosote's: its light barely over its mid, so the bucket mouth's one highlight pixel stood alone on the oil as a
    # yellow crumb; a short sheen streak across the surface instead, as coal tar's and vanilla's water show
    g.save_exact(itemkit.bucket_fill(((40, 34, 12), (62, 54, 20), (92, 82, 34), (170, 156, 86)),
                                     glints=((5, 3, (92, 82, 34)), (6, 3, (170, 156, 86)), (7, 3, (170, 156, 86)),
                                             (8, 3, (128, 114, 52)))), g.ITEM, "creosote_oil_bucket_fill")
    g.save_exact(bottle_fill((96, 90, 84), (32, 29, 27), (12, 11, 10)), g.ITEM, "coal_tar_bottle_fill")
    g.save_exact(bottle_fill((150, 136, 64), (70, 62, 24), (36, 32, 12)), g.ITEM, "creosote_oil_bottle_fill")
    # benzene's: a pale greyed straw, deeper at the bucket's floor and the bottle's foot, where more of it is looked
    # through - a clear liquid, not milk's flat white nor mercury's blue-grey; the same short sheen streak as creosote's
    g.save_exact(itemkit.bucket_fill(((116, 112, 86), (168, 164, 130), (204, 200, 166), (238, 236, 212)),
                                     glints=((5, 3, (204, 200, 166)), (6, 3, (238, 236, 212)), (7, 3, (238, 236, 212)),
                                             (8, 3, (222, 219, 190)))), g.ITEM, "benzene_bucket_fill")
    g.save_exact(bottle_fill((234, 232, 208), (196, 192, 158), (160, 155, 118)), g.ITEM, "benzene_bottle_fill")


# ---------------------------------------------------------------- the brick furnaces' doors
# Three looks each, so building the furnace shows: open (its controller set but the furnace not yet whole - the oven's
# door stood open on its dark chamber, the tap hole a black bore), shut (built whole, idle: the door latched, the hole
# stopped with clay) and lit (working: the door's luted seams glow at their cracks, the hole runs with white-hot iron).

DOOR, DOOR_LIT, DOOR_SHADE = (46, 44, 46), (72, 70, 72), (24, 23, 25)
LUTE = (14, 13, 14)  # the clay luting round a shut door
OVEN_DARK, OVEN_JOINT, OVEN_FLOOR, OVEN_FLOOR_LIT = (18, 15, 14), (30, 22, 20), (44, 28, 24), (62, 38, 30)
FIREBRICK, FIREBRICK_SH, TAP_RIM = (176, 86, 62), (110, 46, 34), (36, 34, 36)
CLAY, CLAY_LIT, CLAY_SH = (168, 140, 104), (190, 164, 126), (124, 100, 72)
BORE_OPEN = (12, 10, 9)
# the open bore's far wall, its lower right, deep in the hearth but facing the light from the upper left, the brick's own
# hue a step under FIREBRICK_SH: so the black falls toward the upper left, as a deep hole's shadow does - a flat black
# disc in its ring had no depth and read as a porthole (the texture review, round 2, 2026-11-04)
BORE_WALL = (72, 32, 24)
TROUGH_LIT = (64, 62, 64)  # the runner's cast rim where it catches the light, a step over the jacket: brighter, it drew a
# handle off the hole (a magnifying glass)
# the runner's channel, its head under the hole's lip first, stepping down to the right; its rim over it; its foot
RUNNER = ((10, 11), (10, 12), (11, 12), (11, 13), (12, 13), (13, 13), (13, 14), (14, 14))
RUNNER_LIP = ((11, 10), (11, 11), (12, 11), (12, 12), (13, 12), (14, 12), (14, 13))
RUNNER_FOOT = ((9, 12), (9, 13), (10, 13), (10, 14), (11, 14), (12, 14))
# the hole round the tap hole's middle (7.5, 6.5): its bore out to TAP_BORE - a round hole six across, its rows 4, 6, 6,
# 6, 6, 4 wide - in a ring of firebrick out to TAP_BRICK, a pixel at its sides and two at its diagonals, so it stays
# whole where it steps round a corner, in the jacket's dark rim out to TAP_RIM_OUT, closed all round it. Out to 2.6
# only, the bore was a diamond (2, 4, 6, 6, 4, 2) in a round ring a pixel thick at its four sides and three at its
# diagonals: open, it read as a black four-pointed star; shut, as a pointed potato (the texture review, 2026-11-04).
# With the ring out to 4.2 only, it met itself at its diagonals corner to corner, the black bore touching the dark rim
# there, and in the world the ring showed four breaks. FurnaceSteelworkTests.tapPlug reads the plug and the ring at
# these radii.
TAP_BORE, TAP_BRICK, TAP_RIM_OUT = 2.95, 4.4, 5.2
# the shut hole's clay plug (the bore, x 5..10, rows 4..9; CLAY where not named): a lumpy mound rammed in by the clay
# gun, no bore - lit on a lump at its upper left, falling into shade toward its lower right, unevenly - and a lick of it
# squeezed out over the firebrick's lower edge toward the runner. (Rings lit evenly round a dark middle read as an eye,
# iris and pupil, or a porthole.)
CLAY_PLUG = {(7, 4): CLAY_LIT, (6, 4): CLAY_LIT, (6, 5): CLAY_LIT, (5, 5): CLAY_LIT, (7, 5): CLAY_LIT, (5, 6): CLAY_LIT,
             (8, 5): CLAY_LIT, (10, 6): CLAY_SH, (10, 7): CLAY_SH, (10, 8): CLAY_SH, (9, 8): CLAY_SH, (8, 9): CLAY_SH,
             (7, 9): CLAY_SH, (6, 8): CLAY_SH, (5, 8): CLAY}
CLAY_SMEAR = {(10, 9): CLAY, (10, 10): CLAY_SH}  # on the ring's foot and its rim, toward the runner
# the lit hole's white-hot skin: an uneven streak across the pool's upper middle - a white square at the pool's very
# middle, inside the orange and the rings round it, read as an eye's pupil or a target (the texture review, round 2,
# 2026-11-04), as a bright corner at its upper left reads as a glossy ball; a second hot point by the red lower edge
# stood alone there as a fleck in the world. The white-hot cells fade into the orange through a warm step (TAP_WARM in
# FIRE_WARM) on their left, right and lower edges: bare on the flat orange, the two-tone tetromino read up close as a
# lightning-bolt sign stamped on a coin, not a molten skin (round 3)
TAP_HOT = ((7, 5), (8, 5), (6, 6), (7, 6))
TAP_WARM = ((6, 5), (9, 5), (5, 6), (8, 6), (6, 7))
FIRE_WARM = (253, 184, 82)  # between Nookworks' FIRE[0] and FIRE[1]
FURNACE_KEEP = (DOOR_LIT, DOOR_SHADE, LUTE, OVEN_DARK, OVEN_JOINT, OVEN_FLOOR, OVEN_FLOOR_LIT, FIREBRICK, FIREBRICK_SH, TAP_RIM, CLAY,
                CLAY_LIT, CLAY_SH, BORE_OPEN, BORE_WALL, TROUGH_LIT)


# the open chamber's back wall: its head joints, each the full height of its two-row course and staggered course on
# course as a running bond is. Cut short to a lone pixel, half a course high, against bed joints stopping short of the
# chamber's sides, they joined them in Ts and Ls that read as brown scribbles, not brickwork (the texture review,
# 2026-11-04)
OVEN_HEAD_JOINTS = ((7, 3), (7, 4), (5, 6), (5, 7), (9, 6), (9, 7), (7, 9), (7, 10), (11, 9), (11, 10))
# the lit door's seam: deep red all round its sides and foot, the fire's orange finding a few cracks in the luting -
# more on the upper sides, nearer the arch where the heat rises - and the arch itself orange (furnace_door). Laid in a
# strict checker of the two, the seam read as a dotted string of beads (the texture review, 2026-11-04). (13, 8) and
# (13, 9) lie under the right latch hook, so no crack is set there.
SEAM_CRACKS = ((2, 4), (2, 5), (2, 6), (13, 4), (13, 7), (13, 11), (2, 11), (6, 14), (7, 14), (10, 14))


def door_cells():
    """The oven door's pixels: x 3..12, rows 2..13, its top arched (row 2 x 5..10, row 3 x 4..11)."""
    return {(x, y) for y in range(2, 14) for x in range(*((5, 11) if y == 2 else (4, 12) if y == 3 else (3, 13)))}


def furnace_door(g, state):
    """
    The Coke Oven's door, set in its brickwork: a cast door with an arched head in a steel frame bolted at its corners,
    three cast ribs down it, one latch bar across them into dark steel hooks on the frame, a sight port in its arch head.
    Open, the chamber's dark shows, its back wall's brick courses faint; shut, the clay luting round the door is a dark
    seam; lit, the seam glows deep red where the fire finds its cracks, orange at a few (SEAM_CRACKS) - brightest along
    the arch, where the heat rises - and the port shows the coal. Two bands
    across it into brass keepers, a slot of a port between them, read as a treasure chest set in the wall.
    """
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.DARK_LO)
    g.hline(img, 0, 15, 0, g.DARK_HI)
    g.vline(img, 0, 0, 15, g.DARK_HI)
    g.hline(img, 0, 15, 15, g.BAR_SH)
    g.vline(img, 15, 0, 15, g.BAR_SH)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        g.put(img, x, y, g.STUD)
    door = door_cells()
    seam = {(x + ox, y + oy) for x, y in door for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1))} - door
    for x, y in seam:
        if state == "lit":
            g.put(img, x, y, g.FIRE[1] if y < 4 else g.FIRE[2] if (x, y) in SEAM_CRACKS else g.FIRE[3])
        else:
            g.put(img, x, y, LUTE if state == "shut" else g.DARK_DK)
    if state == "open":
        # the chamber: dark, its back wall's brick courses faint - each bed joint across the whole chamber, a head joint
        # the height of its course, laid in a running bond (OVEN_HEAD_JOINTS) - its sooty floor catching a little light
        for x, y in door:
            g.put(img, x, y, OVEN_DARK)
        for y in (5, 8, 11):
            g.hline(img, 3, 12, y, OVEN_JOINT)
        for x, y in OVEN_HEAD_JOINTS:
            g.put(img, x, y, OVEN_JOINT)
        g.hline(img, 3, 12, 12, OVEN_FLOOR)
        g.hline(img, 3, 12, 13, OVEN_FLOOR_LIT)
    else:
        for x, y in door:
            g.put(img, x, y, DOOR)
        for x, y in door:
            if (x - 1, y) not in door or (x, y - 1) not in door:
                g.put(img, x, y, DOOR_LIT)
            elif (x + 1, y) not in door or (x, y + 1) not in door:
                g.put(img, x, y, DOOR_SHADE)
        for x in (5, 8, 11):  # the cast ribs, lit down their left, shaded on their right
            g.vline(img, x, 4, 12, DOOR_LIT)
            g.vline(img, x + 1, 4, 12, DOOR_SHADE)
        g.hline(img, 3, 12, 8, g.DARK_HI)  # the latch bar, lit along its top
        g.hline(img, 3, 12, 9, g.BAR_IN)
        g.hline(img, 7, 8, 3, g.BAR_SH)  # the sight port's lip, its slot under it
        g.hline(img, 7, 8, 4, g.FIRE[0] if state == "lit" else g.GLASS_DK)
    for x in (1, 13):  # the latch bar's hooks, dark steel bolted on the frame either side
        g.put(img, x, 8, g.DARK_HI)
        g.put(img, x + 1, 8, g.DARK)
        g.put(img, x, 9, g.DARK)
        g.put(img, x + 1, 9, g.BAR_SH)
    return img


def taphole(g, state):
    """
    The Blast Furnace's tap hole: a water-cooled steel jacket bolted on the hearth, its round hole in a ring of firebrick
    lit on its upper left, the jacket's dark rim closed all round it; shut, stopped with a lumpy plug of clay (CLAY_PLUG),
    a lick of it over the ring's foot; open (the furnace not yet whole), the bore black, its far wall catching the light at
    its lower right; lit, white-hot iron in it, a lick of it spilling over the
    lip into the runner. The runner a cast iron trough turned off to the lower right, stepping down to the jacket's edge,
    dark: a round hole with a stem of iron straight down from it read as a keyhole (the review, 2026-10-29). Lit, the
    iron runs the runner's whole length, cooling as it goes: lit at its head only, the bright ring with a dark stem off it
    read as a magnifying glass on the item (the review, 2026-10-31).
    """
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.DARK)
    for y in range(1, 15, 4):  # the jacket's cooling pipes, across it
        g.hline(img, 1, 14, y, g.DARK_HI)
        g.hline(img, 1, 14, y + 1, g.DARK_LO)
    g.hline(img, 0, 15, 0, g.DARK_HI)
    g.hline(img, 0, 15, 15, g.BAR_SH)
    for x, y in ((1, 1), (14, 1), (1, 13), (14, 13)):
        g.put(img, x, y, g.STUD)
    for y in range(1, 13):
        for x in range(1, 13):
            dx, dy = x - 7.5, y - 6.5
            d = math.hypot(dx, dy)
            if d >= TAP_RIM_OUT:
                continue
            if d >= TAP_BRICK:
                c = TAP_RIM
            elif d >= TAP_BORE:
                c = FIREBRICK if x + y < 13 else FIREBRICK_SH
            elif state == "lit":  # orange, white-hot in an uneven skin (TAP_HOT) fading through TAP_WARM, cooling to
                # red at its lower right edge, in the bore's shade
                c = (g.FIRE[0] if (x, y) in TAP_HOT else FIRE_WARM if (x, y) in TAP_WARM
                     else g.FIRE[2] if d >= 2.4 and x + y >= 14 else g.FIRE[1])
            elif state == "open":  # black, its far wall at the lower right lit (BORE_WALL)
                c = BORE_WALL if d >= 1.9 and x + y >= 15 else BORE_OPEN
            else:
                c = CLAY_PLUG.get((x, y), CLAY)
            g.put(img, x, y, c)
    if state == "shut":  # the clay squeezed out over the ring's lower edge, toward the runner
        for (x, y), c in CLAY_SMEAR.items():
            g.put(img, x, y, c)
    # the runner: a trough stepping down to the right from under the hole's lip, its upper rim lit, its channel and its
    # lower rim dark
    for x, y in RUNNER_LIP:
        g.put(img, x, y, TROUGH_LIT)
    for x, y in RUNNER:
        g.put(img, x, y, TAP_RIM)
    for x, y in RUNNER_FOOT:
        g.put(img, x, y, g.BAR_SH)
    if state == "lit":  # the iron over the lip and down the runner, orange to the deep red it cools to at its foot
        for i, (x, y) in enumerate(RUNNER):
            g.put(img, x, y, g.FIRE[1] if i < 2 else g.FIRE[2] if i < 5 else g.FIRE[3])
    return img


def lit_fire(g):
    """Every fire tone a lit front holds: Nookworks' four and the tap hole's warm step (FIRE_WARM) - kept out of
    texkit's shading and carried into the glow, or the glow had holes at the warm cells."""
    return tuple(g.FIRE) + (FIRE_WARM,)


def fire_only(g, img):
    """A lit front's fire alone, the rest clear: the furnaces' items lay it over their fronts at full light
    (tools/gen_models_steel.py's furnace), so the fire still glows in an item frame or on the ground in the dark."""
    out = Image.new("RGBA", (16, 16), CLEAR)
    fire = lit_fire(g)
    for y in range(16):
        for x in range(16):
            c = img.getpixel((x, y))
            if c[3] and tuple(c[:3]) in fire:
                put(out, x, y, c)
    return out


# ---------------------------------------------------------------- the powered machines

# the bed of sinter in the cool blue-grey of the Sinter item (its 'f', 'F' and 't'), so the machine shows what it makes
CLINKER, CLINKER_DK, CLINKER_HI = (92, 95, 103), (66, 69, 76), (122, 126, 134)


def pale_rim(g, img):
    """
    Nookworks' heavy machines' pale lid (its Crusher's, its Compressor's): the band round the lid inside the dark frame,
    rows and columns 1-2, in pale steel lit along its top and left; the frame's corner studs kept over it. It breaks a
    row of the black cabinets as Nookworks' row is broken.
    """
    for i in range(1, 15):
        for (x, y), c in (((i, 2), g.PALE), ((2, i), g.PALE), ((i, 13), g.PALE_LO), ((13, i), g.PALE_LO),
                          ((i, 1), g.PALE_HI), ((1, i), g.PALE_HI), ((i, 14), g.PALE_LO), ((14, i), g.PALE_LO)):
            g.put(img, x, y, c)
    for cx, cy in ((0, 0), (14, 0), (0, 14), (14, 14)):
        g.put(img, cx, cy, g.STUD)
        g.put(img, cx + 1, cy, g.STUD_LO)
        g.put(img, cx, cy + 1, g.STUD_LO)
        g.put(img, cx + 1, cy + 1, g.STUD_HI if (cx, cy) != (14, 14) else g.STUD_DK)


def sinter_front(g, lit):
    """The Sinter Machine: a burner hood's window onto the bed of sinter on its grate - cold clinker flecked darker and
    lighter, and while it fires the same clinker glowing: each of its lumps lit as hot as it stood proud (sinter_bed). A
    bed of embers laid out on its own read as a checker, or a pizza (the review, 2026-10-29)."""
    img = g.blank()
    g.low_cabinet(img, 0)
    g.rect(img, 3, 4, 12, 9, g.BAR_SH)
    for (x, y), c in sinter_bed(g, lit).items():
        g.put(img, x, y, c)
    g.hline(img, 3, 12, 4, g.BRASS_LO)
    g.hline(img, 3, 12, 9, g.BRASS_DK)
    g.louvres(img, 3, 9, (11,))  # one: a second's lip lay on the frame's bottom rim
    g.lamp(img, 11, 13)
    return img


def sinter_bed(g, lit):
    """
    The bed in the window (columns 4..11, rows 5..8): clinker flecked darker where it lies in hollows and lighter where it
    stands proud; burning, each pixel the fire's shade for what it is - the proud lumps white-hot, the clinker orange,
    the hollows a deep red or, every other one, a dull red - so the glow keeps the cold bed's own irregular lumps.
    """
    rng = random.Random(655)
    bed = [(x, y) for y in range(5, 9) for x in range(4, 12)]
    cold = {p: CLINKER for p in bed}
    flecks = rng.sample(bed, 13)
    for p in flecks[:9]:
        cold[p] = CLINKER_DK
    for p in flecks[9:]:
        cold[p] = CLINKER_HI
    if not lit:
        return cold
    hollows = [p for p in bed if cold[p] == CLINKER_DK]
    fire = {CLINKER_HI: g.FIRE[0], CLINKER: g.FIRE[1]}
    return {p: fire[c] if c in fire else g.FIRE[3] if hollows.index(p) % 2 == 0 else g.FIRE[2] for p, c in cold.items()}


def sinter_top(g):
    """Its top: the grate, bars across, the sinter bed between them, in its pale lid."""
    img = g.blank()
    g.plan_cabinet(img)
    pale_rim(g, img)
    for y in range(3, 13):
        g.hline(img, 3, 12, y, CLINKER if y % 2 else g.BAR_SH)
    return img


# the Lime Kiln's charge: limestone lumps, pale grey, lit and shaded; burning, lime's own white glow (limelight)
LIME, LIME_DK, LIME_HI = (196, 194, 182), (150, 148, 138), (226, 224, 214)
LIME_GLOW = (255, 252, 232)


def lime_kiln_front(g, lit):
    """The Lime Kiln: a firebrick-lined peep door onto its charge of limestone lumps - pale grey stones, each lit at its
    top left and shaded at its bottom right, dark gaps between them; while it burns the stones glow white as lime does
    in a flame and the gaps between them burn orange and red. Firebrick round the window where the Sinter Machine has
    brass rails, so the two read apart."""
    img = g.blank()
    g.low_cabinet(img, 0)
    g.rect(img, 3, 4, 12, 9, FIREBRICK_SH)
    for x in range(3, 13):  # the lining's courses, a joint every third brick
        g.put(img, x, 4, FIREBRICK if x % 3 else FIREBRICK_SH)
        g.put(img, x, 9, FIREBRICK if (x + 1) % 3 else FIREBRICK_SH)
    for (x, y), c in lime_charge(g, lit).items():
        g.put(img, x, y, c)
    g.louvres(img, 3, 9, (11,))
    g.lamp(img, 11, 13)
    return img


def lime_charge(g, lit):
    """
    The charge in the window (columns 4..11, rows 5..8): two courses of lumps two pixels square, the lower one set half
    a lump along, dark gaps between them; burning, each lump's lit corner white-hot, its body lime's glow, its shade the
    fire's brightest, and the gaps the fire's orange and red by turns.
    """
    charge = {(x, y): g.BAR_SH for y in range(5, 9) for x in range(4, 12)}
    lumps = [(x, 5) for x in (4, 7, 10)] + [(x, 7) for x in (5, 8)]
    for lx, ly in lumps:
        for dx in range(2):
            for dy in range(2):
                if (lx + dx, ly + dy) in charge:
                    charge[(lx + dx, ly + dy)] = LIME_HI if (dx, dy) == (0, 0) else LIME_DK if (dx, dy) == (1, 1) else LIME
    if not lit:
        return charge
    fire = {LIME_HI: LIME_GLOW, LIME: g.FIRE[0], LIME_DK: g.FIRE[1]}
    return {p: fire[c] if c in fire else g.FIRE[2] if (p[0] + p[1]) % 2 else g.FIRE[3] for p, c in charge.items()}


def lime_kiln_top(g):
    """Its top: the gas take-off in its pale lid - a steel collar round a dark mouth, where a Duct or a Chimney joins it
    and its carbon dioxide goes."""
    img = g.blank()
    g.plan_cabinet(img)
    pale_rim(g, img)
    g.rect(img, 4, 4, 11, 11, g.DARK_HI)
    g.rect(img, 5, 5, 10, 10, g.DARK_LO)
    g.rect(img, 6, 6, 9, 9, g.DARK_DK)
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):  # the collar's four bolts
        g.put(img, x, y, g.BOLT)
    return img


CONVERTER_LOW = 6  # its lower cabinet's rows 6..15 (tools/gen_models_steel.py's CONVERTER_TOP: ten high)
# the vessel's shell, in the steel it makes (lit, mid, shade, dark): on black iron the dark vessel was a pictogram no one
# could read from three blocks away
SHELL = ((116, 126, 140), (82, 90, 104), (52, 58, 70), (36, 40, 48))
REFRACTORY = (146, 64, 46)
NOSE_INSIDE = (34, 28, 26)
CRUST = ((40, 30, 26), (60, 34, 24), (32, 26, 24))


def converter_front(g, lit):
    """
    The Converter's front, on its lower cabinet (its vessel stands on the lid): the blower's intake louvred on the left,
    a small fire window framed in brass on the right that shows the vessel's glow while it blows, the lamp over it at the
    panel's top right, where the other lower cabinets' lamps are (gen_tec.py's low_front), so a running row lights at
    one height: at the foot, as a full cabinet has it, it lit six pixels under theirs.
    """
    img = g.low_front(CONVERTER_LOW)
    g.louvres(img, 3, 7, (8, 10, 12))
    g.rect(img, 9, 9, 12, 12, g.BRASS_LO)
    g.hline(img, 9, 12, 9, g.BRASS_HI)
    g.vline(img, 9, 9, 12, g.BRASS)
    g.hline(img, 10, 12, 12, g.BRASS_DK)
    g.vline(img, 12, 10, 12, g.BRASS_DK)
    if lit:
        g.rect(img, 10, 10, 11, 11, g.FIRE[1])
        g.put(img, 10, 10, g.FIRE[0])
        g.put(img, 11, 11, g.FIRE[2])
    else:
        g.rect(img, 10, 10, 11, 11, g.GLASS_DK)
        g.put(img, 10, 10, g.GLASS)
    return img


def converter_side(g):
    """Its sides: louvres for the blower, along the lower cabinet."""
    img = g.blank()
    g.low_cabinet(img, CONVERTER_LOW)
    g.louvres(img, 3, 12, (8, 10, 12))
    return img


def converter_top(g):
    """Its lid: the frame round a dark plate, a pouring pit grated under the vessel."""
    img = g.blank()
    g.plan_cabinet(img)
    g.rect(img, 5, 5, 10, 10, g.BAR_SH)
    for y in (6, 8):
        g.hline(img, 5, 10, y, g.DARK_LO)
    g.hline(img, 5, 10, 10, g.DARK_HI)
    return img


def converter_vessel(g):
    """
    The Converter's vessel on its lid, laid out for tools/gen_models_steel.py: the body's sides (columns 0..7, rows
    0..2), the brass trunnion ring's (0..8, row 3), the shoulder's (0..5, row 4) and the nose's (0..3, row 5) - each lit
    on its left and shaded on its right, as a round vessel is; the pillow blocks' dark steel (columns 10..12, rows 0..3,
    lit along the top); the mouth's pool glowing (7..8, rows 5..6) and crusted (9..10, rows 5..6); and in column 15 the
    single colours the small faces take: steel lit, mid, shade and dark (rows 0..3), brass lit, mid and dark (4..6), the
    refractory lip of its mouth (7), the mouth's inside (8), dark steel lit and shaded (9, 10).
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    lit, mid, sh, dk = SHELL
    for y in range(16):
        for x in range(16):
            put(img, x, y, mid)
    for x, c in enumerate((lit, lit, mid, mid, mid, mid, (66, 73, 86), sh)):
        for y in range(3):
            put(img, x, y, c)
    for x in range(9):
        put(img, x, 3, g.BRASS_HI if x == 0 else g.BRASS_LO if x == 8 else g.BRASS)
    put(img, 4, 3, g.BOLT)
    for x, c in enumerate((lit, mid, mid, mid, (66, 73, 86), sh)):
        put(img, x, 4, c)
    for x, c in enumerate((lit, mid, mid, sh)):
        put(img, x, 5, c)
    for x in range(10, 13):
        for y, c in enumerate((g.DARK_HI, g.DARK, g.DARK, g.DARK_LO)):
            put(img, x, y, c)
    for (x, y), c in (((7, 5), g.FIRE[0]), ((8, 5), g.FIRE[1]), ((7, 6), g.FIRE[1]), ((8, 6), g.FIRE[0]),
                      ((9, 5), CRUST[0]), ((10, 5), CRUST[1]), ((9, 6), CRUST[2]), ((10, 6), CRUST[0])):
        put(img, x, y, c)
    for y, c in enumerate((lit, mid, sh, dk, g.BRASS_HI, g.BRASS, g.BRASS_DK, REFRACTORY, NOSE_INSIDE, g.DARK_HI, g.DARK_LO)):
        put(img, 15, y, c)
    return img


# the Arc Furnace's slag door: its plate a step lighter than the panel, so it stands proud of it in its dark seam; its
# sill slot dark, or flaring blue-white while the arc burns
ARC_DOOR = (66, 70, 77)
SILL, SILL_LIT, SILL_WHITE = (16, 16, 20), (210, 226, 255), (255, 255, 255)
ARC_FRONT_KEEP = (ARC_DOOR, SILL, SILL_LIT, SILL_WHITE)


def arc_front(g, lit):
    """
    The Arc Furnace: its water-cooled panel - a copper serpentine across its upper half, two runs joined at a bend - and
    under it the slag door, arched, a plate raised in its dark seam (columns 3..9, rows 8..13: lit along its top and
    left, a latch bar across it with its handle, the sill slot at its foot flaring blue-white while the arc burns);
    louvres clear of it on the right, the lamp under them. Drawn on the panel's own dark in darks, and finished with
    texkit's default, the door was a mottle of grey patches no one could read (the review, 2026-10-29).
    """
    img = g.blank()
    g.low_cabinet(img, 0)
    # the two runs, round tubes standing off the panel: lit along their tops, a broken streak of light on each brightest
    # toward the lit left (offset run to run, so the two are not twins), their undersides shaded and their shadow on the
    # panel under each. As two flat bands of copper on the panel's dark they read as orange paint stripes (the texture
    # review, 2026-11-04). The shadow in DARK_DK, a step under the panel: BAR_SH's near-black cut a slot between the runs
    # and ran the lower one's shadow into the door's seam
    for y, streak in ((2, (4, 5, 6, 9)), (5, (3, 4, 5, 8))):
        g.hline(img, 3, 12, y, g.COPPER)
        for x in streak:
            g.put(img, x, y, g.COPPER_HI)
        g.hline(img, 3, 12, y + 1, g.COPPER_LO)
        g.hline(img, 3, 12, y + 2, g.DARK_DK)
    g.vline(img, 13, 2, 5, g.COPPER_LO)  # the bend joining them, its foot in shade, its shadow under it
    g.put(img, 13, 2, g.COPPER)
    g.put(img, 13, 6, g.COPPER_DK)
    g.put(img, 13, 7, g.DARK_DK)
    for y in (2, 5):  # where they come in and go out, through the frame
        g.put(img, 2, y, g.COPPER_HI)
        g.put(img, 2, y + 1, g.COPPER_DK)
    door = {(x, y) for y in range(8, 14) for x in range(*((4, 9) if y == 8 else (3, 10)))}
    for x, y in door:
        seam = any(n not in door for n in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)))
        g.put(img, x, y, g.BAR_SH if seam else g.DARK_HI if y == 9 or x == 4 else g.DARK if x == 8 else ARC_DOOR)
    g.hline(img, 4, 8, 11, g.BAR_IN)  # the latch bar, its handle over its right end
    g.put(img, 7, 10, g.STUD_LO)
    if lit:
        g.hline(img, 4, 8, 12, SILL_LIT)
        g.hline(img, 5, 7, 12, SILL_WHITE)
    else:
        g.hline(img, 4, 8, 12, SILL)
    g.louvres(img, 11, 12, (9, 11))
    g.lamp(img, 11, 13)
    return img


# the roof's refractory, fired grey (its ring, the dome lit and shaded), and the heat-darkened collar round each port:
# in warm browns the dome read as dirt in a tray, the more so with the rig hidden
REFRACTORY_RING, REFRACTORY_LIT, REFRACTORY_SH = (150, 144, 138), (128, 122, 116), (102, 96, 92)
PORT_COLLAR, PORT = (84, 78, 74), (30, 26, 26)
ARC_PORTS = ((6, 4, 9, 6), (3, 8, 6, 10), (9, 8, 12, 10))  # under tools/gen_models_steel.py's ELECTRODES


def arc_top(g):
    """Its roof in its pale lid: a refractory dome's ring and the three ports its electrodes go down through, each a dark
    collar round where its rod stands (tools/gen_models_steel.py's ELECTRODES), the brick round it burnt dark."""
    img = g.blank()
    g.plan_cabinet(img)
    pale_rim(g, img)
    for y in range(3, 13):
        for x in range(3, 13):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 4.9:
                g.put(img, x, y, REFRACTORY_RING if d > 3.9 else REFRACTORY_LIT if x + y < 15 else REFRACTORY_SH)
    # the collars: the dome's own brick beside a port, the pale ring round the dome left clean (collared all round, the
    # three ports ran together into one dark mass)
    ports = {(x, y) for x0, y0, x1, y1 in ARC_PORTS for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)}
    for x, y in {(x + dx, y + dy) for x, y in ports for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))} - ports:
        if math.hypot(x - 7.5, y - 7.5) <= 3.9:
            g.put(img, x, y, PORT_COLLAR)
    for x0, y0, x1, y1 in ARC_PORTS:
        g.rect(img, x0, y0, x1, y1, PORT)
        g.hline(img, x0, x1, y1, g.BAR_SH)
    return img


ROD = ((104, 108, 118), (62, 65, 72), (40, 42, 47))
ROD_JOINT = ((44, 45, 50), (24, 25, 28), (24, 25, 28))
ROD_JOINT_ROW = 3  # its threaded joint's row, just under its clamp: two plain rows of graphite between it and the glow
# at its foot (arc_heat) - a row lower, it stacked onto the glow as one more stripe


def arc_electrode(g):
    """
    The Arc Furnace's electrodes and their rig, laid out for tools/gen_models_steel.py: a graphite rod's side (columns
    0..2: lit, mid, shaded; a threaded joint across it at ROD_JOINT_ROW, under its clamp; soot at its foot, row 8); its
    cut top (columns 3..5, rows 0..2); the dark steel of the mast, crossbar and arms (columns 6..15, rows 0..3: lit, mid,
    shaded, dark). Graphite, its own: blackstone's purple-brown read as burnt twigs. (Its foot's glow while it burns
    has its own sheet, arc_electrode_heat.)
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, ROD[1])
    for y in range(16):
        for x, c in enumerate(ROD_JOINT if y == ROD_JOINT_ROW else tuple(tuple(v - 10 for v in r) for r in ROD) if y == 8 else ROD):
            put(img, x, y, c)
    for y in range(3):
        for x in range(3, 6):
            put(img, x, y, (112, 116, 126) if x == 3 or y == 0 else (58, 61, 68) if x == 5 or y == 2 else (84, 88, 96))
    for y, c in enumerate((g.DARK_HI, g.DARK, g.DARK_LO, g.DARK_DK)):
        for x in range(6, 16):
            put(img, x, y, c)
    return img


# an electrode's foot glowing while the arc burns: white-hot where it meets the roof, orange, then dull red into the
# graphite, a few frames flickering as the arc plays. Its heat climbs the rod unevenly - a tongue of it higher here, a
# cooler run there, never three flat bands of paint round it (cream, orange, rust: a striped totem close up, the v5
# look) - and the tongue goes round the rod from frame to frame. Drawn round the rod's four faces (HEAT_ROUND columns,
# 2.5 a face: tools/gen_models_steel.py's arc_glow lays them round it in turn, one texel a pixel, each rod from a
# column of its own) over its lowest three pixels; the foot row white-hot nearly all round, so the root reads hottest.
HEAT_WHITE, HEAT_ORANGE, HEAT_RED = (255, 236, 190), (250, 160, 70), (170, 70, 40)
HEAT_RAMP = (ROD[1], (126, 52, 34), HEAT_RED, (220, 110, 52), HEAT_ORANGE, (252, 190, 100), HEAT_WHITE, (255, 246, 224))
HEAT_FOOT = 6  # the foot row's step on HEAT_RAMP where the heat is even; each row up two steps cooler
HEAT_ROUND = 10
HEAT_TONGUES = (0, 1, 2, 1, 0, 0, -1, 0, 1, -1)  # how much hotter, column by column round the rod, the heat climbs there
# each frame: how far round the rod its tongues have gone, and how much the arc flares (+) or ebbs (-) in it (its foot
# row only flaring: white-hot at the roof however the arc plays); played 0, 1, 3, 2 (HEAT_TIMES) the tongue walks round
HEAT_FRAMES = ((0, 0), (3, 1), (8, -1), (5, 0))
# a few pixels a step off their neighbours, (column, row, step): the line where the heat gives out ragged, not ruled
HEAT_FLECKS = ((1, 0, -1), (4, 1, 1), (5, 0, 1), (7, 1, -1), (9, 0, 1))
HEAT_TIMES = ((0, 3), (1, 1), (3, 2), (2, 2), (0, 2), (1, 1), (2, 3))  # (frame, ticks): uneven, as an arc flickers


def heat_rows(frame):
    """A frame's three rows (top, into the graphite, to foot, at the roof), each HEAT_ROUND columns round the rod."""
    turn, flare = HEAT_FRAMES[frame]
    rows = []
    for r in range(3):
        row = []
        for s in range(HEAT_ROUND):
            step = HEAT_FOOT + HEAT_TONGUES[(s - turn) % HEAT_ROUND] - 2 * (2 - r) + (flare if r < 2 else max(flare, 0))
            step += sum(k for c, rr, k in HEAT_FLECKS if r == rr and (s - turn) % HEAT_ROUND == c)
            row.append(HEAT_RAMP[max(0, min(len(HEAT_RAMP) - 1, step))])
        rows.append(row)
    return rows


def arc_heat(g):
    """The electrode's glowing foot (heat_rows), its frames one under another as the game animates a block texture, with
    the .mcmeta that plays them (HEAT_TIMES). Each frame's rows run on across it, round and round, and its foot row down
    the rest, so the whole sheet is opaque glow: the game's smaller mipmaps of it, seen from afar, stay its colours."""
    import json
    img = Image.new("RGBA", (16, 16 * len(HEAT_FRAMES)), CLEAR)
    for i in range(len(HEAT_FRAMES)):
        rows = heat_rows(i)
        for y in range(16):
            row = rows[min(y, len(rows) - 1)]
            for x in range(16):
                img.putpixel((x, i * 16 + y), row[x % HEAT_ROUND] + (255,))
    g.BLOCK.mkdir(parents=True, exist_ok=True)
    img.save(g.BLOCK / "arc_electrode_heat.png")
    meta = {"animation": {"interpolate": False, "frames": [{"index": i, "time": t} for i, t in HEAT_TIMES]}}
    (g.BLOCK / "arc_electrode_heat.png.mcmeta").write_bytes((json.dumps(meta) + "\n").encode("utf-8"))


STILL_RED, STILL_RED_HI = (150, 36, 28), (196, 64, 44)  # its thermometer's column, and the lit side of it
STILL_SIGHT_X = 5  # its sight glass: column 5, the tar's level from row 6 down to row 11 (still_front)
STILL_TAR_ROWS = range(6, 12)
STILL_TAR, STILL_TAR_TOP = (24, 21, 19), (70, 64, 60)  # the tar in the glass, and its surface catching the light
# the tar boiling in it while it distils: hot, a warmer brown than the cold tar's near-black, a bubble rising through it
BOIL_TAR, BOIL_BUBBLE = (42, 30, 18), (107, 86, 56)


def still_front(g):
    """
    The Tar Still: a tall sight glass in brass showing the tar's dark level, and a thermometer for its heat on a pale
    plate - a red column up a glass tube from its bulb. A round dial there, a pale face beside the tall glass, read as an
    eye (the review, 2026-10-31).
    """
    img = g.blank()
    g.low_cabinet(img, 0)
    # the glass's brass frame in three values as a raised frame is lit: its left rail catching the light, its top a step
    # under, its right rail and its foot in shade (in two, lit left and shaded everywhere else, it read flat)
    g.vline(img, 4, 3, 12, g.BRASS_HI)
    g.hline(img, 5, 6, 3, g.BRASS)
    g.vline(img, 6, 4, 11, g.BRASS_LO)
    g.hline(img, 5, 6, 12, g.BRASS_DK)
    for y in range(4, 12):
        g.put(img, STILL_SIGHT_X, y, STILL_TAR if y > STILL_TAR_ROWS[0] else g.GLASS_DK)
    g.put(img, STILL_SIGHT_X, STILL_TAR_ROWS[0], STILL_TAR_TOP)
    g.rect(img, 9, 2, 11, 7, g.PALE_LO)   # the plate, lit on its left, shaded on its right
    g.vline(img, 9, 2, 7, g.PALE)
    g.vline(img, 11, 2, 7, g.PALE_DK)
    g.vline(img, 10, 3, 6, g.GLASS_DK)    # the tube, and the column up it
    g.vline(img, 10, 4, 6, STILL_RED)
    g.put(img, 10, 4, STILL_RED_HI)
    g.hline(img, 9, 11, 7, STILL_RED)     # its bulb across the plate's foot
    g.put(img, 9, 7, STILL_RED_HI)
    g.louvres(img, 9, 12, (10, 12))
    g.lamp(img, 11, 13)
    return img


def still_boil(g):
    """
    The tar boiling in the Tar Still's sight glass while it distils (tools/gen_models_steel.py's tar_still_boil lays it
    over the glass's column): a bubble rising up the tar a row a frame from the glass's foot to its surface, six frames
    three ticks each, with the .mcmeta that plays them. Each frame's column runs on across it, the rows over and under
    the tar its ends, so the whole sheet is opaque tar: the game's smaller mipmaps of it, seen from afar, stay its
    colours (as arc_heat's sheet does).
    """
    import json
    frames = len(STILL_TAR_ROWS)
    img = Image.new("RGBA", (16, 16 * frames), CLEAR)
    for f in range(frames):
        bubble = STILL_TAR_ROWS[-1] - f
        for y in range(16):
            row = min(max(y, STILL_TAR_ROWS[0]), STILL_TAR_ROWS[-1])
            for x in range(16):
                img.putpixel((x, f * 16 + y), (BOIL_BUBBLE if row == bubble else BOIL_TAR) + (255,))
    g.BLOCK.mkdir(parents=True, exist_ok=True)
    img.save(g.BLOCK / "tar_still_sight_boil.png")
    meta = {"animation": {"interpolate": False, "frametime": 3}}
    (g.BLOCK / "tar_still_sight_boil.png.mcmeta").write_bytes((json.dumps(meta) + "\n").encode("utf-8"))


STILL_BORE = (20, 18, 16)  # the outlet's bore, the dark of the pipe behind its flange


def still_side(g):
    """
    Its side: the creosote's outlet, a brass flange on a short copper stub, and louvres. The flange lit round from its
    upper left to its lower right in brass's four values, and the stub's wall catching the light at the bore's lower
    right: in one flat brass it read as a gold letter O painted on the panel (the texture review, 2026-11-04).
    """
    img = g.blank()
    g.low_cabinet(img, 0)
    for y in range(5, 10):
        for x in range(5, 10):
            d = math.hypot(x - 7, y - 7)
            if d >= 2.6:
                continue
            s = (x - 7) + (y - 7)  # along the light, upper left (lit) to lower right (shaded)
            if d > 1.6:
                g.put(img, x, y, g.BRASS_HI if s <= -2 else g.BRASS if s <= 0 else g.BRASS_LO if s <= 2 else g.BRASS_DK)
            else:
                g.put(img, x, y, STILL_BORE)
    g.put(img, 8, 8, g.COPPER_DK)  # the copper stub's wall, seen down the bore where the light reaches it
    g.louvres(img, 3, 12, (10, 12))  # their lips clear of the frame's bottom rim
    return img


def still_back(g):
    """
    Its back: the side's louvres, and no outlet - the side's brass ring beside it, the corner post between, the two read
    as a pair of eyes from a back corner - but a service hatch, bolted at two opposite corners (a level pair of bolts
    reads as eyes again), lit along its top and left edges, shaded along its foot and right.
    """
    img = g.blank()
    g.low_cabinet(img, 0)
    g.rect(img, 4, 3, 11, 8, g.DARK_LO)
    g.hline(img, 4, 11, 3, g.DARK_HI)
    g.vline(img, 4, 3, 8, g.DARK_HI)
    g.hline(img, 5, 11, 8, g.DARK_DK)
    g.vline(img, 11, 4, 8, g.DARK_DK)
    g.put(img, 5, 4, g.STUD_LO)
    g.put(img, 10, 7, g.STUD_LO)
    g.louvres(img, 3, 12, (10, 12))
    return img


# the top flange's four bolts, staggered round it so no two stand level (a level pair reads as eyes): two catching the
# light on its upper left, two in its shade on its lower right
STILL_TOP_BOLTS = ((4, 5, "BOLT"), (10, 4, "BOLT"), (11, 10, "PALE_LO"), (5, 11, "PALE_LO"))


# the Tar Still's top inside its ring: the lid's panel a hair off it, so texkit's shading can keep it plain (its specks
# there read as two eyes and a mouth), the rest of the lid shaded as before
def still_plate(g):
    return tuple(v + 1 for v in g.DARK)


def still_top(g):
    """
    Its top: a brass ring flange for the column that stands on it, bolted down, plain inside its ring. The ring is
    shaded as a raised round flange is, in brass's four values as Nookworks' Distiller top draws its own: its outer edge
    lit at its upper left and falling into shade round to its lower right, its body a step quieter, and its inner lip
    shaded where it is the bore's near wall (the upper left, facing away from the light). Split flat on the diagonal in
    two tones, its dark half was lost on the dark lid and the ring read as a gold letter C (the texture review,
    2026-11-04).
    """
    img = g.blank()
    g.plan_cabinet(img)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 3.0:
                g.put(img, x, y, still_plate(g))
            if not 3.0 < d < 5.5:
                continue
            s = (x - 7.5) + (y - 7.5)  # along the light, upper left (lit) to lower right (shaded)
            if d >= 4.6:  # the outer edge
                c = g.BRASS_HI if s < -4 else g.BRASS if s < 3 else g.BRASS_LO if s < 7 else g.BRASS_DK
            elif d >= 3.7:  # the flange's face
                c = g.BRASS_HI if s < -5 else g.BRASS if s < 4 else g.BRASS_LO
            else:  # the inner lip
                c = g.BRASS_LO if s < -2 else g.BRASS
            g.put(img, x, y, c)
    for x, y, c in STILL_TOP_BOLTS:
        g.put(img, x, y, getattr(g, c))
    return img


SOOT = (20, 20, 22)


def desulfurizer(g, gauge=True):
    """
    The Desulfurizer, a small kin of Nookworks' Distillation Column on the Generator, laid out for
    tools/gen_models_steel.py: its column's side (columns 0..9, rows 0..8) in Nookworks' pale steel, flat - each face
    lit by the game as a square column is, not each its own cylinder - lit on its left, shaded on its right, in the
    band's shadow at its top; the stack's outside (0..7, rows 9..11) and its sooty inside (8..15, rows 9..11); the flue's
    floor (columns 10..15, rows 0..5); its brass, each piece lit along its top edge, mid in its body and shaded at its
    foot as Nookworks' bands are - the band with its studs (0..10, row 12), the base flange bolted along its top (0..11,
    rows 13..14), the mouth's rim (0..8, row 15) - and at the right of rows 12 and 15 the single colours the narrow faces
    take: brass lit, mid, shaded and dark, soot. With {@code gauge} its column face carries the level gauge on the
    slurry (desulfurizer, its north and south faces), without it the plain plate with its welded seam (desulfurizer_column,
    its east and west): a sight glass on every face showed two at once from any corner, two eyes on a pale head under
    a brass hat (the review, 2026-10-29). Its brass all highlight read as gold trim on white plastic.
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, g.PALE)
    for y in range(9):
        for x in range(10):
            put(img, x, y, g.PALE_HI if x == 0 else g.PALE_DK if x == 9 else g.PALE_LO if y == 0 else g.PALE)
    for y in range(9, 12):
        for x in range(8):
            put(img, x, y, g.PALE_HI if x == 0 else g.PALE_DK if x == 7 else g.PALE_LO if y == 9 else g.PALE)
        for x in range(8, 16):
            put(img, x, y, (64, 66, 70) if y == 9 else (38, 40, 44))
    if gauge:
        # the level gauge, in the face's middle: a tall glass between a brass head valve and its foot, recessed in its
        # frame as Nookworks' column's window is (its left and top in shadow, its right and foot lit); the lime slurry
        # it scrubs with up to half way, the vapour dark over it, a glint on the glass
        g.hline(img, 3, 6, 1, g.BRASS)
        g.put(img, 3, 1, g.BRASS_HI)
        g.put(img, 6, 1, g.BRASS_LO)
        g.vline(img, 3, 2, 7, g.PALE_DK)
        g.vline(img, 6, 2, 7, g.PALE_HI)
        for y, c in ((2, g.GLASS_DK), (3, g.GLASS_DK), (4, g.GLASS_DK), (5, (186, 190, 182)), (6, (150, 156, 150))):
            g.hline(img, 4, 5, y, c)
        g.put(img, 4, 3, g.GLASS)
        g.hline(img, 3, 6, 7, g.BRASS_LO)
        g.put(img, 3, 7, g.BRASS)
    else:
        g.vline(img, 6, 1, 8, g.PALE_LO)  # the plate's welded seam, off the middle
    for y in range(6):
        for x in range(10, 16):
            put(img, x, y, SOOT)
    for x, y in ((12, 2), (13, 3), (11, 4)):
        put(img, x, y, (52, 44, 38))
    for x in range(11):
        put(img, x, 12, g.BRASS_HI if x == 0 else g.BRASS_LO if x == 10 else g.STUD if x in (2, 5, 8) else g.BRASS)
    for x in range(12):
        put(img, x, 13, g.BOLT if x in (2, 5, 8) else g.BRASS_HI if x == 0 else g.BRASS_LO if x == 11 else g.BRASS)
        put(img, x, 14, g.BRASS_DK if x == 11 else g.BRASS_LO)
    for x in range(9):
        put(img, x, 15, g.BRASS_HI if x == 0 else g.BRASS_LO if x == 8 else g.BRASS)
    for x, c in zip((12, 13, 14, 15), (g.BRASS_DK, g.BRASS_LO, g.BRASS_HI, g.BRASS)):
        put(img, x, 12, c)
        put(img, x, 15, c)
    put(img, 11, 15, SOOT)
    return img


# ---------------------------------------------------------------- steel to build with

def rolled_grain(img, seed, along, amp, keep=()):
    """
    A mill's grain on rolled steel (see the module notes): each pixel a few levels lighter or darker ({@code amp} at
    most) by a smooth noise whose cells are two pixels across and eight along the way it was rolled ({@code along}, "x"
    or "y"), wrapping at the block's edges; {@code keep} left as drawn.
    """
    rng = random.Random(seed)
    across_n, along_n = 8, 2
    lattice = [[rng.uniform(-1, 1) for _ in range(along_n)] for _ in range(across_n)]
    keep = {tuple(c[:3]) for c in keep}
    out = img.copy()
    for y in range(16):
        for x in range(16):
            r, g_, b, a = img.getpixel((x, y))
            if not a or (r, g_, b) in keep:
                continue
            fu, fv = ((x, y) if along == "y" else (y, x))
            fu, fv = fu / 16 * across_n, fv / 16 * along_n
            i0, j0 = int(fu) % across_n, int(fv) % along_n
            i1, j1 = (i0 + 1) % across_n, (j0 + 1) % along_n
            tu, tv = fu - int(fu), fv - int(fv)
            tu, tv = tu * tu * (3 - 2 * tu), tv * tv * (3 - 2 * tv)
            n = ((lattice[i0][j0] * (1 - tu) + lattice[i1][j0] * tu) * (1 - tv)
                 + (lattice[i0][j1] * (1 - tu) + lattice[i1][j1] * tu) * tv)
            d = round(n * amp)
            out.putpixel((x, y), (max(0, min(255, r + d)), max(0, min(255, g_ + d)), max(0, min(255, b + d)), a))
    return out


# a rivet a 2x2 dome kept as drawn: its head, the two half-tones beside and under it, its shade at the lower right. A
# head with a lone shadow pixel set off diagonally read as a dot and a hole, two specks, and the right and bottom ones'
# shadows notched the panel's lit seam (the review, 2026-11-04); as a dome it reads as one rivet at any distance
RIVET, RIVET_HALF, RIVET_SH = (200, 204, 209), (168, 173, 180), (98, 102, 108)
RIVETS = ((3, 3), (11, 3), (3, 11), (11, 11))  # each flush in its corner of the panel, rows and columns 3..4 and 11..12
PLATE_TOP, PLATE_FALL = 150, 22  # the plate's value at its top row inside the bevel, and how much it falls to its foot
STREAK = 8  # a mill streak's lift over the plate where it runs: the grain takes half of it, and +4 vanished


def steel_block(g):
    """
    The Block of Steel: one rolled plate a face, bevelled at its edges, a raised panel pressed into it two pixels in, a
    rivet at each of its corners; lighter at its top, two soft mill streaks across it. The plate falls from top to foot
    in one even ramp, a level or two a row: filled in three flat bands, each streak followed by a step down read as a
    ledge, the plate as three stacked slats (the review, 2026-11-04). Four plates of four rivets each read as dice; this
    tiles as clean plate, a step bluer and darker than iron.
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        v = PLATE_TOP - round((min(max(y, 1), 14) - 1) * PLATE_FALL / 13)  # rows 0 and 15 are the bevel's, drawn over
        for x in range(16):
            put(img, x, y, (v - 5, v, v + 7))
    for y in (5, 10):  # the streaks: a lift over the ramp at their row, the ramp running on under them
        for x in range(3, 13):
            r, g_, b, _ = img.getpixel((x, y))
            put(img, x, y, (r + STREAK, g_ + STREAK, b + STREAK))
    for i in range(2, 14):  # the panel's seam: its upper and left walls in shadow, its lower and right catching light
        put(img, i, 2, (94, 98, 104))
        put(img, 2, i, (94, 98, 104))
        put(img, i, 13, (159, 164, 170))
        put(img, 13, i, (159, 164, 170))
    for i in range(16):
        put(img, i, 0, (174, 179, 186))
        put(img, 0, i, (174, 179, 186))
        put(img, i, 15, (65, 68, 73))
        put(img, 15, i, (65, 68, 73))
    for x, y in RIVETS:
        put(img, x, y, RIVET)
        put(img, x + 1, y, RIVET_HALF)
        put(img, x, y + 1, RIVET_HALF)
        put(img, x + 1, y + 1, RIVET_SH)
    return img


# an H-beam's steel, a column at a time: uniform along the beam, so beams stacked or laid end to end run on unbroken
BEAM = (90, 94, 100)
BEAM_COLUMNS = (4, 0, -2, 2, 0, -3, 1, 0, -2, 3, 0, -1, 2, -4)


def beam_columns(base, lit, dark, fillets=(), edge=(0, 15)):
    """A beam face: column {@code edge}[0] its {@code lit} edge, {@code edge}[1] its {@code dark} one, between them
    {@code base} stepped a little column by column as the mill rolled it; {@code fillets} the columns in the shadow where
    a flange meets the web."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for x in range(16):
        c = lit if x == edge[0] else dark if x == edge[1] else tuple(v + BEAM_COLUMNS[max(0, min(13, x - 1))] for v in base)
        if x in fillets:
            c = tuple(v - 18 for v in base)
        for y in range(16):
            put(img, x, y, c)
    return img


# the flanges' faces, outside and in, take the same soft highlight along both their long edges, an arris catching the
# light: the model lays one texture on flanges facing opposite ways and turns it for a lying beam, so a face lit along
# one edge and near black along the other was right in no more than half the ways a beam stands - the black column read
# as a groove cut a pixel inside the edge, beside the flange's narrow edge face (the review, 2026-11-04). Some 25 over
# the face's body, no more, or the faces turn to pillows
BEAM_ARRIS = (118, 122, 129)
BEAM_INNER_ARRIS = (94, 98, 104)


def h_beam(g):
    """An H-beam's flanges, outside: rolled steel, a soft arris along each long edge, its mill marks the columns' own
    steps and its grain. The two short darker streaks it had came again every block up a column or along a girder, a
    dashed road marking (the review, 2026-10-29). Its arrises at columns 2 and 13: a flange is twelve pixels wide
    (HBeamBlock.WIDTH) and takes columns 2..13."""
    return beam_columns(BEAM, BEAM_ARRIS, BEAM_ARRIS, edge=(2, 13))


def h_beam_inner(g):
    """The flanges' inner faces, a step darker (the beam's own shadow), darkest beside the web at columns 7..8; their
    edges just over the body, as the outsides' are."""
    return beam_columns(tuple(v - 12 for v in BEAM), BEAM_INNER_ARRIS, BEAM_INNER_ARRIS, fillets=(6, 9), edge=(2, 13))


def h_beam_web(g):
    """The web's two faces, columns 2..13 of it (its twelve pixels between the flanges), in shadow where it meets them."""
    return beam_columns(tuple(v - 8 for v in BEAM), (102, 106, 112), (49, 51, 55), fillets=(2, 13))


def h_beam_end(g):
    """
    The cut ends, the H itself: bright ground steel, each strip lit along its upper or left pixel. Laid out as the
    standing beam's up face takes it - its flanges columns 2..13 of rows 0..1 and 14..15, its web columns 7..8 between
    them; the turned
    beam takes it turned (tools/gen_models_steel.py) - so the cut shows as a crisp H from above or at a girder's end.
    """
    base, lit = (143, 147, 153), (167, 171, 177)
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, lit if y in (0, 14) or (x == 7 and 1 < y < 14) or (x == 2 and y in (1, 15)) else base)
    return img


# the shop primer's red-brown (iron oxide, 錆止め塗装), laid over the beam's own shading: the steel's grey taken as the
# paint's light, so its arrises, its shadowed insides and its cut ends read as before (the user, 2026-11-05). A dull
# red-brown, as the real paint is: brighter and redder, its lit faces read vermilion in the sun (the user: 「もう少しくすんだ
# 色にしたほうがいい」)
PRIMER = (1.30, 0.66, 0.54)


def primed(img):
    """{@code img} in the primer's red-brown, each pixel's grey times PRIMER."""
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g_, b, a = px[x, y]
            grey = (r + g_ + b) / 3
            px[x, y] = tuple(min(255, round(grey * k)) for k in PRIMER) + (a,)
    return out


CAT_LIT, CAT_MID, CAT_SH, CAT_DK = (113, 117, 124), (82, 86, 92), (64, 67, 72), (45, 47, 51)


CAT_BAR_LIT, CAT_BAR_SH = 3, 0  # the bearing bars' lit and shaded columns, mod 4
CAT_RODS = (5, 10)  # the cross rods' rows


def catwalk_deck(g):
    """
    A catwalk's grating, bar grating as it is made: bearing bars four pixels apart, each lit along its top and shaded on
    its side, twisted cross rods at rows 5 and 10 between them, the gaps open (cut out). No border: the frame is its own
    part of the model, so decks laid side by side run on seamless both ways. In Nookworks' dark steel, so it reads on stone
    and on the inventory's grey, which its pale bars matched.

    The bars stand at columns 3..4, 7..8 and 11..12, so inside the frame (the model takes columns 1..14) every gap is
    two pixels and no bar lies against the frame: a lit bar at column 1 against the frame's lit top made a solid light
    band three pixels wide at every join, read from above as stray plates in the grating. The rods split the deck in
    three even bays; at rows 3, 7 and 11 they left a short one against the frame (the review, 2026-11-04).
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            if x % 4 == CAT_BAR_LIT:
                put(img, x, y, CAT_LIT)
            elif x % 4 == CAT_BAR_SH:
                put(img, x, y, CAT_SH)
            elif y in CAT_RODS:
                put(img, x, y, CAT_MID)
    return img


def catwalk_frame(g):
    """Its frame, the angle round the deck and the bearer under its middle: rows lit at the top, then mid, shaded at
    the foot (rows 14..15), so each face takes its row: tops 0, sides 0..1, insides 1..2, undersides 14..15."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, CAT_LIT if y == 0 else CAT_SH if y == 14 else CAT_DK if y == 15 else CAT_MID)
    return img


def catwalk_rail(g):
    """
    A catwalk's rails, posts and toe board, bare dark steel (RAIL), drawn in rows the model's faces take: their tops lit
    (row 0), the top of a side catching the light (1), the sides (2..9), their undersides shaded (10..11), the darkest
    under them (12..13), and the toe board's face lit along its top (14..15); a post takes rows 1..2 turned, so it is lit
    down one side. Given the rolled steel's grain along them (main). The two scuffs boots had worn in the toe board
    came again on every board, small dark squares read as holes.
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    top, edge, side, under, dark = RAIL
    for y in range(16):
        c = top if y == 0 else edge if y in (1, 14) else side if y < 10 or y == 15 else under if y < 12 else dark
        for x in range(16):
            put(img, x, y, c)
    return img


def machine_side(g):
    """The steelworks' cabinets' sides: louvres high and low for the air their fans and burners draw."""
    img = g.blank()
    g.low_cabinet(img, 0)
    g.louvres(img, 3, 12, (4, 6, 9, 11))
    return img


CHASSIS_STUD, CHASSIS_RIVET_SH = (205, 209, 215), (47, 49, 54)


def chassis(g):
    """
    The Reinforced Machine Chassis: Nookworks' frame in rolled steel, lighter than its black, laid out for its model -
    the frame's bars take the outer two pixels all round (a lit top and left edge, a shaded bottom and right), a pale
    stud at each corner and a brass rivet at each bar's middle; the X braces across its sides take columns 2..13 of rows
    6..7 (their faces, lit along the top) and 9..10 (their edges), the same all along, so the long braces may stretch them.
    """
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            put(img, x, y, (97, 101, 108))
    for x in range(2, 14):  # inside the border only: the bars' faces read every row of columns 0..1 and 14..15
        put(img, x, 6, (142, 147, 154))
        put(img, x, 7, (101, 105, 112))
        put(img, x, 9, (122, 127, 134))
        put(img, x, 10, (77, 81, 87))
    for i in range(16):
        put(img, i, 0, (162, 167, 174))
        put(img, 0, i, (142, 147, 154))
        put(img, i, 15, (54, 57, 63))
        put(img, 15, i, (62, 65, 71))
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        put(img, x, y, CHASSIS_STUD)
    for x, y, sx, sy in ((1, 7, 1, 8), (14, 7, 14, 8), (7, 1, 8, 1), (7, 14, 8, 14)):
        put(img, x, y, g.BRASS)
        put(img, sx, sy, CHASSIS_RIVET_SH)
    return img


def main(g):
    materials(g)
    liquids(g)
    b = g.BLOCK
    # the steelworks' plain panels finished as the Tar Still's are, without texkit's specks (FRONT_SOFT): QUIET's lone
    # flecks sat beside the tap hole's ring, on the converter's lid before its vessel, over the sinter window and in the
    # oven door's frame, as dirt and holes (the texture review, round 2, 2026-11-04); the arc furnace's slag door keeps
    # its mottle
    for state, suffix in (("open", "_open"), ("shut", ""), ("lit", "_lit")):
        g.save(furnace_door(g, state), b, f"coke_oven_front{suffix}", 651, keep=FURNACE_KEEP + tuple(g.FIRE),
               tuning=g.FRONT_SOFT)
        g.save(taphole(g, state), b, f"blast_furnace_front{suffix}", 653, keep=FURNACE_KEEP + lit_fire(g),
               tuning=g.FRONT_SOFT)
    g.save_exact(fire_only(g, furnace_door(g, "lit")), b, "coke_oven_front_glow")
    g.save_exact(fire_only(g, taphole(g, "lit")), b, "blast_furnace_front_glow")
    # brass kept clean of texkit's flecks wherever it is a one-pixel rail or rim: there a fleck reads as rust or dirt,
    # not wear (on a wide brass face, as Nookworks' are, it reads as texture)
    brass = (g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK)
    g.save(sinter_front(g, False), b, "sinter_machine_front", 655, keep=(g.LAMP_OFF, CLINKER, CLINKER_DK, CLINKER_HI) + brass,
           tuning=g.FRONT_SOFT)
    g.save(sinter_front(g, True), b, "sinter_machine_front_lit", 655, keep=(g.LAMP_OFF,) + tuple(g.FIRE) + brass,
           tuning=g.FRONT_SOFT)
    g.save(sinter_top(g), b, "sinter_machine_top", 656, keep=(g.PALE_HI, g.PALE, g.PALE_LO), tuning=g.FRONT_SOFT)
    lining = (FIREBRICK, FIREBRICK_SH)
    g.save(lime_kiln_front(g, False), b, "lime_kiln_front", 683, keep=(g.LAMP_OFF, LIME, LIME_DK, LIME_HI) + lining, tuning=g.FRONT_SOFT)
    g.save(lime_kiln_front(g, True), b, "lime_kiln_front_lit", 683, keep=(g.LAMP_OFF, LIME_GLOW) + tuple(g.FIRE) + lining,
           tuning=g.FRONT_SOFT)
    g.save(lime_kiln_top(g), b, "lime_kiln_top", 684, keep=(g.PALE_HI, g.PALE, g.PALE_LO, g.BOLT), tuning=g.FRONT_SOFT)
    g.save(converter_front(g, False), b, "converter_front", 657, keep=(g.LAMP_OFF,), tuning=g.FRONT_SOFT)
    g.save(converter_front(g, True), b, "converter_front_lit", 657, keep=(g.LAMP_OFF,) + tuple(g.FIRE), tuning=g.FRONT_SOFT)
    g.save(converter_side(g), b, "converter_side", 669, tuning=g.FRONT_SOFT)
    g.save(converter_top(g), b, "converter_top", 658, tuning=g.FRONT_SOFT)  # its pit grate clean bars, its lid unflecked
    g.save(converter_vessel(g), b, "converter_vessel", 914, keep=tuple(g.FIRE), tuning=g.FRONT_SOFT)  # finished since texkit.shade (2026-11-05)
    # a pipe a pixel high, kept clean of the finish's patches, and its shadow on the panel with it
    copper = (g.COPPER_HI, g.COPPER, g.COPPER_LO, g.COPPER_DK, g.DARK_DK)
    g.save(arc_front(g, False), b, "arc_furnace_front", 659, keep=(g.LAMP_OFF,) + copper + ARC_FRONT_KEEP, tuning=g.QUIET)
    g.save(arc_front(g, True), b, "arc_furnace_front_lit", 659, keep=(g.LAMP_OFF,) + copper + ARC_FRONT_KEEP, tuning=g.QUIET)
    g.save(arc_top(g), b, "arc_furnace_top", 660, keep=(g.PALE_HI, g.PALE, g.PALE_LO, PORT_COLLAR, PORT))
    g.save_exact(arc_electrode(g), b, "arc_electrode")
    arc_heat(g)
    # its brass, and the glass and its tar, kept as the hood's rails are; its plain panel finished as its back is
    g.save(still_front(g), b, "tar_still_front", 661, keep=(g.LAMP_OFF, g.PALE, g.PALE_LO, g.PALE_DK, STILL_RED, STILL_RED_HI)
           + brass + (STILL_TAR, STILL_TAR_TOP, g.GLASS_DK), tuning=g.FRONT_SOFT)
    still_boil(g)
    g.save(still_side(g), b, "tar_still_side", 662, keep=(g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK, STILL_BORE, g.COPPER_DK),
           tuning=g.FRONT_SOFT)  # as its back: a plain panel, no specks beside its flange
    g.save(still_back(g), b, "tar_still_back", 664, keep=(g.DARK_HI, g.DARK_LO, g.DARK_DK, g.STUD_LO),
           tuning=g.FRONT_SOFT)  # no grain on its plain panel, nor specks on its hatch
    g.save(still_top(g), b, "tar_still_top", 663, keep=(still_plate(g), g.DARK_HI, g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK, g.BOLT),
           tuning=g.FRONT_SOFT)  # no specks in its ring: a face
    g.save_exact(desulfurizer(g), b, "desulfurizer")
    g.save_exact(desulfurizer(g, gauge=False), b, "desulfurizer_column")
    # the rolled steel, its grain along the way each was rolled: the plates across; the beams, grating bars and rails along
    g.save_exact(rolled_grain(steel_block(g), 671, "x", 6, keep=(RIVET, RIVET_HALF, RIVET_SH)), b, "steel_block")
    g.save_exact(rolled_grain(h_beam(g), 672, "y", 6), b, "h_beam")
    g.save_exact(rolled_grain(h_beam_inner(g), 673, "y", 5), b, "h_beam_inner")
    g.save_exact(rolled_grain(h_beam_web(g), 674, "y", 5), b, "h_beam_web")
    g.save_exact(rolled_grain(h_beam_end(g), 675, "x", 4), b, "h_beam_end")
    g.save_exact(primed(rolled_grain(h_beam(g), 672, "y", 3)), b, "primed_h_beam")
    g.save_exact(primed(rolled_grain(h_beam_inner(g), 673, "y", 3)), b, "primed_h_beam_inner")
    g.save_exact(primed(rolled_grain(h_beam_web(g), 674, "y", 3)), b, "primed_h_beam_web")
    g.save_exact(primed(rolled_grain(h_beam_end(g), 675, "x", 2)), b, "primed_h_beam_end")
    g.save_exact(rolled_grain(catwalk_deck(g), 676, "y", 4), b, "catwalk_deck")
    g.save_exact(rolled_grain(catwalk_frame(g), 677, "x", 4), b, "catwalk_frame")
    g.save_exact(rolled_grain(catwalk_rail(g), 679, "x", 5), b, "catwalk_rail")
    g.save_exact(rolled_grain(chassis(g), 678, "x", 5, keep=(CHASSIS_STUD, CHASSIS_RIVET_SH, g.BRASS)), b,
                 "reinforced_machine_chassis")
    g.save(machine_side(g), b, "steel_machine_side", 668, tuning=g.FRONT_SOFT)
    print("steelworks textures written")

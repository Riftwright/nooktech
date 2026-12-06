"""The Ropeway's blockstates, block models, the models its renderers draw, and its items' models and definitions.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}.

The Ropeway Station is three blocks high (RopewayStationBlock.PART): its foot a framed cabinet as the add-on's machines
are, its front to the south, turned by its facing, Nookworks' lamp lit while a gondola of its line runs; over it a frame
of four dark steel corner posts with girts round them and the drive shaft up its middle; on top the frame's posts end
under a deck plate, the shaft's bearing standing on it. The bull wheel (ropeway_station_wheel, drawn by
client/RopewayRenderer, turned about the block's middle) lies flat over the deck: its rim 24 pixels across - the ropes
leave it at RopewayLine.GAUGE either side - its groove at the model's y 8, which the renderer sets at
RopewayLine.STATION_TIE over the foot; four spokes to a brass hub. A gondola's way leaves the wheel clear of the station's
blocks.

A Ropeway Tower section is a lattice eight pixels square: four thin panels of the lattice sheet, each with its face both
ways so the far side shows through the near (RopewayTowerBlock's shape); the top section ends at twelve pixels under a
cap. Its crossarm (ropeway_tower_arm, drawn turned square to the line by the renderer, which sets the model's y 8 at
RopewayLine.TOWER_TIE) is a dark steel bar 28 pixels long with a grooved sheave at each end, 24 apart, each rope resting
on one.

The gondola (client/GondolaRenderer): its bucket twelve pixels square and eleven deep, a floor a pixel up; a C-shaped
hanger down its back corner on the outer side, as an open cabin's is - a brass collar and strut on the bucket's corner
(gondola_bail), the leg up beside the rider (gondola_bail_arms), the arm over their head in to the middle
(gondola_hanger) - every part of it outside a rider facing any way, their arms out (0.3.0's checks: a bail's arms through
the rider's shoulders and head, then a U-bail's near arm across the face of a rider facing across the line); in a
rider's own first-person view the renderer leaves out the leg and the arm. The grip model, set two blocks over the floor
as the hanger's top is, holds the hanger on up from the arm to a clamp on the rope at its y 8 (RopewayLine.HANG over
the floor), two small wheels on it.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_ropeway as s; s.main(g)"
"""

import math

SIDES = ("north", "east", "south", "west")


def box(frm, to, tex, name, uv=None, skip=()):
    """A box with every face {@code tex} - {@code uv} of it, or a patch from its middle (a part out past the block's edge
    would have its own taken from outside the sheet) - but those in {@code skip}."""
    faces = {}
    for d in ("north", "east", "south", "west", "up", "down"):
        if d in skip:
            continue
        faces[d] = {"texture": tex, "uv": uv or [6, 6, 10, 10]}
    return {"from": list(frm), "to": list(to), "name": name, "faces": faces}


def fit(el, u0, v0, faces=None, flat=None):
    """{@code el} with each face's uv the face's own size, from ({@code u0}, {@code v0}): one texel to a pixel, as every
    face of the add-on's models is (box()'s patch squeezed four texels onto a face half a pixel across). {@code faces}
    limits it to those; {@code flat} gives a face its own origin instead (a plain patch for a box's narrow edges)."""
    (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
    size = {"north": (x1 - x0, y1 - y0), "south": (x1 - x0, y1 - y0), "east": (z1 - z0, y1 - y0),
            "west": (z1 - z0, y1 - y0), "up": (x1 - x0, z1 - z0), "down": (x1 - x0, z1 - z0)}
    for d, face in el["faces"].items():
        if faces is not None and d not in faces:
            continue
        u, v = (flat or {}).get(d, (u0, v0))
        w, h = size[d]
        face["uv"] = [round(u, 3), round(v, 3), round(u + w, 3), round(v + h, 3)]
    return el


def flat_bar(frm, to, name, lit_top=False):
    """A dark steel bar in one even tone along its length, from the Zipline Anchor's plate (its rows 0..1 plain DARK, its
    row 14 DARK_LO; its row 2 over row 3, columns 4..11, DARK_HI over DARK): its sides and top DARK, the posts' own body
    tone, its underside DARK_LO, and with {@code lit_top} its long sides lit along their top row. The post's texture,
    shaded by column for an upright, laid along a bar banded it every four pixels."""
    (x0, y0, z0), (x1, y1, z1) = frm, to
    h = y1 - y0
    along_x = x1 - x0 >= z1 - z0
    side = [4, 2, 12, 2 + min(h, 2)] if lit_top and h >= 2 else [0, 0, 8, min(h, 2)]
    end = [0, 0, min(z1 - z0 if along_x else x1 - x0, 8), min(h, 2)]
    faces = {}
    for d in SIDES:
        long_side = (d in ("north", "south")) == along_x
        faces[d] = {"texture": "#plate", "uv": side if long_side else end}
    faces["up"] = {"texture": "#plate", "uv": [0, 0, 8, 2]}
    faces["down"] = {"texture": "#plate", "uv": [0, 14, 8, 15]}
    return {"from": list(frm), "to": list(to), "name": name, "faces": faces}


def station(g):
    ns = g.NS
    front, side, top = f"{ns}:block/ropeway_station_front", f"{ns}:block/ropeway_station_side", f"{ns}:block/ropeway_station_top"
    g.cabinet("ropeway_station", front, side, top)
    g.lamp_overlay("ropeway_station_lamp", front)
    # the drive shaft in black iron, as the add-on's own Shaft's rod is (Nookworks' galvanized steel, near white up the
    # dark frame, read as a fluorescent tube)
    tex = {"post": f"{ns}:block/zipline_anchor_post", "plate": f"{ns}:block/zipline_anchor_plate", "brass": "nookworks:block/brass_fitting",
           "shaft": "nookworks:block/black_iron", "particle": f"{ns}:block/zipline_anchor_post"}

    def posts(y1):
        return [box([x, 0, z], [x + 2, y1, z + 2], "#post", "post", uv=[6, 16 - y1, 8, 16]) for x in (2, 12) for z in (2, 12)]

    def girts(y):
        return [flat_bar([4, y, 2.5], [12, y + 1, 3.5], "girt"), flat_bar([4, y, 12.5], [12, y + 1, 13.5], "girt"),
                flat_bar([2.5, y, 4], [3.5, y + 1, 12], "girt"), flat_bar([12.5, y, 4], [13.5, y + 1, 12], "girt")]

    shaft = lambda y0, y1: box([7, y0, 7], [9, y1, 9], "#shaft", "shaft", uv=[7, 16 - y1, 9, 16 - y0])
    g.block_model("ropeway_station_frame", {"parent": "minecraft:block/block", "textures": tex,
                                            "elements": posts(16) + girts(1) + girts(9) + [shaft(0, 16)]})
    g.block_model("ropeway_station_frame_top", {"parent": "minecraft:block/block", "textures": tex, "elements": posts(12) + girts(5) + [
        shaft(0, 12),
        {"from": [0, 12, 0], "to": [16, 13, 16], "name": "deck", "faces": {
            **{d: {"texture": "#plate", "uv": [0, 14, 16, 15]} for d in SIDES},
            "up": {"texture": "#plate", "uv": [0, 0, 16, 16]}, "down": {"texture": "#plate", "uv": [0, 0, 16, 16]}}},
        box([6, 13, 6], [10, 14.5, 10], "#brass", "bearing", uv=[0, 0, 4, 1.5])]})
    parts = []
    for facing, turn in g.TURN_SOUTH.items():
        parts.append({"when": {"part": "0", "facing": facing}, "apply": {"model": f"{ns}:block/ropeway_station", **turn}})
        parts.append({"when": {"part": "0", "facing": facing, "running": "true"}, "apply": {"model": f"{ns}:block/ropeway_station_lamp", **turn}})
    parts.append({"when": {"part": "1"}, "apply": {"model": f"{ns}:block/ropeway_station_frame"}})
    parts.append({"when": {"part": "2"}, "apply": {"model": f"{ns}:block/ropeway_station_frame_top"}})
    g.blockstate("ropeway_station", {"multipart": parts})
    g.flat_item("ropeway_station")
    wheel(g)


def wheel(g):
    """The bull wheel, flat, its middle at (8, 8, 8): the rim a ring of boxes round a radius of 12 pixels, its groove dark
    round the outside at y 7.5..8.5 between two lit flanges; four spokes to the brass hub, its underside the sheet's plain
    grey patch (columns 0..3 rows 8..11: what lay beside the cap there is now a sheave's face)."""
    ns = g.NS
    tex = {"wheel": f"{ns}:block/ropeway_wheel", "particle": f"{ns}:block/ropeway_wheel"}
    els = []
    # the rim: twenty-four short pieces round the circle, axis-aligned (a model turns a box only in 22.5 degree steps)
    ring = []
    for i in range(24):
        a0 = 2 * math.pi * i / 24
        a1 = 2 * math.pi * (i + 1) / 24
        x0, z0 = 8 + 12 * math.cos(a0), 8 + 12 * math.sin(a0)
        x1, z1 = 8 + 12 * math.cos(a1), 8 + 12 * math.sin(a1)
        lo_x, hi_x = sorted((x0, x1))
        lo_z, hi_z = sorted((z0, z1))
        ring.append(([round(lo_x - 0.6, 3), 7, round(lo_z - 0.6, 3)], [round(hi_x + 0.6, 3), 9, round(hi_z + 0.6, 3)]))
    # each piece's top and underside one flat tone (the sheet's rows 5..6 and 7): the pieces overlap at their ends, their
    # tops in one plane, and a lit row and a darker one mapped piece by piece met there as flickering stripes
    for frm, to in ring:
        els.append({"from": frm, "to": to, "name": "rim", "faces": {
            **{d: {"texture": "#wheel", "uv": [0, 0, 2, 4]} for d in SIDES},
            "up": {"texture": "#wheel", "uv": [0, 5, 2, 7]}, "down": {"texture": "#wheel", "uv": [0, 7, 2, 8]}}})
    for frm, to in (([8.5, 7.5, 7.25], [19.5, 8.5, 8.75]), ([-3.5, 7.5, 7.25], [7.5, 8.5, 8.75]),
                    ([7.25, 7.5, 8.5], [8.75, 8.5, 19.5]), ([7.25, 7.5, -3.5], [8.75, 8.5, 7.5])):
        els.append({"from": frm, "to": to, "name": "spoke", "faces": {d: {"texture": "#wheel", "uv": [0, 8, 4, 9]} for d in (*SIDES, "up", "down")}})
    els.append({"from": [6, 6.5, 6], "to": [10, 9.5, 10], "name": "hub", "faces": {
        **{d: {"texture": "#wheel", "uv": [0, 12, 4, 15]} for d in SIDES},
        "up": {"texture": "#wheel", "uv": [0, 12, 4, 16]}, "down": {"texture": "#wheel", "uv": [0, 8, 4, 12]}}})
    g.write(g.ASSETS / "models/item/ropeway_station_wheel.json", {"parent": "minecraft:block/block", "textures": tex, "elements": els})


def tower(g):
    ns = g.NS
    tex = {"lattice": f"{ns}:block/ropeway_tower_lattice", "plate": f"{ns}:block/zipline_anchor_plate", "particle": f"{ns}:block/zipline_anchor_post",
           "post": f"{ns}:block/zipline_anchor_post"}

    def panels(y1):
        """The lattice's four panels up to {@code y1}, each a skin with its face both ways, the far side seen through."""
        uv = [4, 16 - y1, 12, 16]
        return [
            {"from": [4, 0, 4], "to": [12, y1, 4], "name": "panel", "faces": {"north": {"texture": "#lattice", "uv": uv}, "south": {"texture": "#lattice", "uv": uv}}},
            {"from": [4, 0, 12], "to": [12, y1, 12], "name": "panel", "faces": {"north": {"texture": "#lattice", "uv": uv}, "south": {"texture": "#lattice", "uv": uv}}},
            {"from": [4, 0, 4], "to": [4, y1, 12], "name": "panel", "faces": {"west": {"texture": "#lattice", "uv": uv}, "east": {"texture": "#lattice", "uv": uv}}},
            {"from": [12, 0, 4], "to": [12, y1, 12], "name": "panel", "faces": {"west": {"texture": "#lattice", "uv": uv}, "east": {"texture": "#lattice", "uv": uv}}},
        ]

    g.block_model("ropeway_tower", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": tex, "elements": panels(16)})
    g.block_model("ropeway_tower_top", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": tex, "elements": panels(12) + [
        {"from": [3, 12, 3], "to": [13, 14, 13], "name": "cap", "faces": {
            **{d: {"texture": "#plate", "uv": [3, 14, 13, 16]} for d in SIDES},
            "up": {"texture": "#plate", "uv": [3, 3, 13, 13]}, "down": {"texture": "#plate", "uv": [3, 3, 13, 13]}}}]})
    g.blockstate("ropeway_tower", {"variants": {"top=false": {"model": f"{ns}:block/ropeway_tower"},
                                                "top=true": {"model": f"{ns}:block/ropeway_tower_top"}}})
    # its item a drawn sprite (gen_tec_ropeway's tower): the block's thin lattice was a speck in a slot
    g.flat_item("ropeway_tower")
    # the crossarm and its sheaves, the ropes on them at y 8 (the renderer sets that at RopewayLine.TOWER_TIE). The arm a
    # bar of the plate's even tones, lit along its top (the post's column shading stretched along 28 pixels was a mixel
    # seven times over); each sheave Hardened Steel (the wheel's sheet, the bull wheel's metal), every face one texel to a
    # pixel: a flange's flat faces all from one frame on the sheet (gen_tec_ropeway.py's SHEAVE_UV), each face sampling
    # it where it stands, so the three coplanar boxes of a flange agree; its narrow edges a plain grey strip. The groove
    # between them black iron, its side faces left out - they lay in the flanges' inner faces and fought them.
    arm_tex = {"post": f"{ns}:block/zipline_anchor_post", "plate": f"{ns}:block/zipline_anchor_plate", "sheave": f"{ns}:block/ropeway_wheel",
               "core": "nookworks:block/black_iron", "brass": "nookworks:block/brass_fitting", "particle": f"{ns}:block/zipline_anchor_post"}
    su, sv = 9, 8  # gen_tec_ropeway.SHEAVE_UV: the frame's z 5 and y 8
    els = [flat_bar([-6, 0.5, 7], [22, 2.5, 9], "crossarm", lit_top=True),
           fit(box([7, -2, 7], [9, 0.5, 9], "#post", "stem"), 6, 0)]
    for c in (-4, 20):
        for dz, dy in ((1.0, 3.5), (2.2, 2.6), (3.0, 1.2)):
            for x0 in (c - 1.5, c + 1.0):
                z0, z1, y0, y1 = 8 - dz, 8 + dz, 4.5 - dy, 4.5 + dy
                el = fit(box([x0, y0, z0], [x0 + 0.5, y1, z1], "#sheave", "flange"), 8, 8)
                # seen from the west the face's left is its low z, from the east its high z: each mapped so the frame's
                # left is the face's left as seen, its lit outline at the upper left either way
                v = [round(sv + 8 - y1, 3), round(sv + 8 - y0, 3)]
                el["faces"]["west"]["uv"] = [round(su + z0 - 5, 3), v[0], round(su + z1 - 5, 3), v[1]]
                el["faces"]["east"]["uv"] = [round(su + 11 - z1, 3), v[0], round(su + 11 - z0, 3), v[1]]
                els.append(el)
        for dz, dy in ((0.8, 3.0), (2.0, 2.2), (2.8, 0.9)):
            els.append(fit(box([c - 1.0, 4.5 - dy, 8 - dz], [c + 1.0, 4.5 + dy, 8 + dz], "#core", "groove", skip=("east", "west")), 0, 0))
        els.append(fit(box([c - 2.0, 4.0, 7.5], [c + 2.0, 5.0, 8.5], "#brass", "axle"), 6, 6))
        els.append(fit(box([c - 0.5, 2.5, 7.5], [c + 0.5, 4.0, 8.5], "#post", "bracket"), 7, 0))
    g.write(g.ASSETS / "models/item/ropeway_tower_arm.json", {"parent": "minecraft:block/block", "textures": arm_tex, "elements": els})


def gondola(g):
    ns = g.NS
    tex = {"plate": f"{ns}:block/gondola_bucket", "inside": f"{ns}:block/gondola_bucket_inside",
           "floor": f"{ns}:block/gondola_bucket_floor", "dark": "nookworks:block/black_iron",
           "steel": "nookworks:block/galvanized_steel", "brass": "nookworks:block/brass_fitting", "particle": f"{ns}:block/gondola_bucket"}
    walls = []
    for frm, to, out, inn in (([2, 0, 2], [14, 11, 3], "north", "south"), ([2, 0, 13], [14, 11, 14], "south", "north"),
                              ([2, 0, 3], [3, 11, 13], "west", "east"), ([13, 0, 3], [14, 11, 13], "east", "west")):
        faces = {out: {"texture": "#plate", "uv": [2, 0, 14, 11]}, inn: {"texture": "#inside", "uv": [2, 0, 14, 11]},
                 "up": {"texture": "#plate", "uv": [2, 0, 14, 1]}, "down": {"texture": "#plate", "uv": [2, 15, 14, 16]}}
        for d in SIDES:
            if d not in (out, inn):
                faces[d] = {"texture": "#plate", "uv": [0, 0, 1, 11]}
        walls.append({"from": frm, "to": to, "name": "wall", "faces": faces})
    walls.append({"from": [3, 0, 3], "to": [13, 1, 13], "name": "floor", "faces": {
        "up": {"texture": "#floor", "uv": [3, 3, 13, 13]}, "down": {"texture": "#plate", "uv": [3, 3, 13, 13]}}})
    walls.append(box([1.5, 10, 1.5], [14.5, 11, 2], "#steel", "rim", uv=[0, 0, 13, 1]))
    walls.append(box([1.5, 10, 14], [14.5, 11, 14.5], "#steel", "rim", uv=[0, 0, 13, 1]))
    g.write(g.ASSETS / "models/item/gondola_bucket.json", {"parent": "minecraft:block/block", "textures": tex, "elements": walls})
    # the hanger: one C down the gondola's back corner on its outer side (the rope's right, north-west in the model, which
    # runs south), every part of it 12 pixels and more off the middle - outside a rider whatever way they face, their arms
    # out (7.5) - so none of it passes in front of a rider or behind them, seen square across the line or along it (0.3.0's
    # second check: the U-bail's near arm crossed the face of a rider facing across the line). Its pieces lie along the
    # model's west, turned 45 degrees about the middle to the corner: a brass collar on the bucket's corner and a strut out
    # to the leg (gondola_bail, always drawn); the leg up beside the rider (gondola_bail_arms); and over their head the leg's
    # top, the knee and the arm in to the middle under the grip (gondola_hanger) - the last two left out of a rider's own
    # first-person view, where only the grip shows overhead.
    def corner(r0, r1, y0, y1, half, tex, name):
        el = box([8 - r1, y0, 8 - half], [8 - r0, y1, 8 + half], tex, name)
        el["rotation"] = {"origin": [8, (y0 + y1) / 2, 8], "axis": "y", "angle": -45}
        return el

    g.write(g.ASSETS / "models/item/gondola_bail.json", {"parent": "minecraft:block/block", "textures": tex, "elements": [
        corner(7.5, 9.5, 5.5, 8.5, 1.25, "#brass", "collar"),
        corner(9.5, 12.5, 6, 8, 0.75, "#dark", "strut")]})
    g.write(g.ASSETS / "models/item/gondola_bail_arms.json", {"parent": "minecraft:block/block", "textures": tex, "elements": [
        corner(12.25, 13.75, 6, 32, 0.75, "#dark", "leg")]})
    g.write(g.ASSETS / "models/item/gondola_hanger.json", {"parent": "minecraft:block/block", "textures": tex, "elements": [
        corner(12.25, 13.75, 0, 2.5, 0.75, "#dark", "leg"),
        corner(10.75, 12.25, -0.5, 1, 0.5, "#dark", "knee"),
        corner(-0.75, 12.25, 1, 2.5, 0.75, "#dark", "arm")]})
    # the grip, set two blocks over the floor: the hanger on up from the C's arm to the clamp round the rope (y 8), two
    # wheels on it - Hardened Steel as the tower's sheaves are, from the wheel's sheet one texel to a pixel: each wheel's
    # flat faces from one frame (gen_tec_ropeway.py's GRIP_UV, columns 5..7 rows 9..11), the three boxes of a wheel
    # agreeing where they overlap; their narrow faces and the clamps from its plain patch (columns 0..3 rows 8..11); the
    # hanger, carriage and axles one texel to a pixel too
    gu, gv = 5, 9
    els = [fit(box([7.25, 2.5, 7.25], [8.75, 6.5, 8.75], "#dark", "hanger"), 0, 0),
           fit(box([6.5, 6.5, 4], [9.5, 7.5, 12], "#dark", "carriage"), 0, 0),
           fit(box([6.75, 7.5, 7], [7.25, 9, 9], "#wheel", "clamp"), 0, 8),
           fit(box([8.75, 7.5, 7], [9.25, 9, 9], "#wheel", "clamp"), 0, 8)]
    for zc in (5, 11):
        for dz, dy in ((0.6, 1.5), (1.2, 1.1), (1.5, 0.5)):
            z0, z1, y0, y1 = zc - dz, zc + dz, 9.5 - dy, 9.5 + dy
            el = fit(box([7.25, y0, z0], [8.75, y1, z1], "#wheel", "wheel"), 0, 8)
            v = [round(gv + 11 - y1, 3), round(gv + 11 - y0, 3)]
            el["faces"]["west"]["uv"] = [round(gu + z0 - (zc - 1.5), 3), v[0], round(gu + z1 - (zc - 1.5), 3), v[1]]
            el["faces"]["east"]["uv"] = [round(gu + (zc + 1.5) - z1, 3), v[0], round(gu + (zc + 1.5) - z0, 3), v[1]]
            els.append(el)
        els.append(fit(box([6.5, 9, zc - 0.5], [9.5, 10, zc + 0.5], "#brass", "axle"), 6, 6))
    grip_tex = {**tex, "wheel": f"{ns}:block/ropeway_wheel"}
    del grip_tex["steel"]
    g.write(g.ASSETS / "models/item/gondola_grip.json", {"parent": "minecraft:block/block", "textures": grip_tex, "elements": els})
    g.flat_item("gondola")


def pier(g):
    """The station's pier (RopewayPierBlock), its open front to the south, turned by its facing: dark steel corner posts
    as the station frame's are, girts round its sides and back at its foot, middle and head; the cargo chute down the
    back in the drive shaft's black iron, a ladder's rungs in the catwalk's steel on the chute's face."""
    ns = g.NS
    tex = {"post": f"{ns}:block/zipline_anchor_post", "plate": f"{ns}:block/zipline_anchor_plate", "chute": "nookworks:block/black_iron",
           "frame": f"{ns}:block/catwalk_frame", "particle": f"{ns}:block/zipline_anchor_post"}
    els = [box([x, 0, z], [x + 2, 16, z + 2], "#post", "post", uv=[6, 0, 8, 16]) for x in (0, 14) for z in (0, 14)]
    for y in (0, 7.5, 15):
        els += [flat_bar([0.5, y, 2], [1.5, y + 1, 14], "girt"), flat_bar([14.5, y, 2], [15.5, y + 1, 14], "girt"),
                flat_bar([2, y, 0.5], [14, y + 1, 1.5], "girt")]
    els.append(fit(box([5, 0, 2], [11, 16, 6], "#chute", "chute", skip=("north",)), 5, 0))
    for y in (1.5, 5.5, 9.5, 13.5):
        els.append({"from": [5.5, y, 6], "to": [10.5, y + 1, 7], "name": "rung", "faces": {
            "up": {"texture": "#frame", "uv": [3, 0, 8, 1]}, "south": {"texture": "#frame", "uv": [3, 1, 8, 2]},
            "down": {"texture": "#frame", "uv": [3, 14, 8, 15]}, "east": {"texture": "#frame", "uv": [3, 1, 4, 2]},
            "west": {"texture": "#frame", "uv": [3, 1, 4, 2]}}})
    g.block_model("ropeway_pier", {"parent": "minecraft:block/block", "textures": tex, "elements": els})
    g.blockstate("ropeway_pier", {"variants": {f"facing={facing}": {"model": f"{ns}:block/ropeway_pier", **turn}
                                               for facing, turn in g.TURN_SOUTH.items()}})
    g.item("ropeway_pier", f"{ns}:block/ropeway_pier")


def main(g):
    station(g)
    tower(g)
    pier(g)
    gondola(g)

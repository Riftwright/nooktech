"""The steelworks' and the tar's models, run by gen_models.py at the end of its own (its extras): the brick furnaces'
doors, the powered machines, the Desulfurizer's stack, the materials, the liquids, the Block of Steel, the H-beam, the
catwalk and the Reinforced Machine Chassis. Written with gen_models' helpers; drawn facing south, as the add-on's machines
are. Every face of a part standing out over its block names its uv: left to the game, a face above y 16 or below 0 reads
the atlas outside its texture (the Arc Furnace's electrodes showed whatever sprite sat over blackstone's).
"""

import json

NS = "nooktech"
BRICKS = "minecraft:block/nether_bricks"
BRASS = "nookworks:block/brass_fitting"
FACINGS = {"south": {}, "west": {"y": 90}, "north": {"y": 180}, "east": {"y": 270}}
SIDES = ("north", "east", "south", "west")


def furnace(g, name):
    """
    A brick furnace's door: a block of its brickwork with the steel door on its front - so built into the furnace it reads
    as a door in the wall. Open while the furnace is not yet whole, shut once it is (so laying its last brick closes it
    up), lit while it works (built whole: it runs only so). The lamp is the door's own glow. Its item shows the door lit,
    the fire telling the oven from the furnace and both from a block of Nether Bricks: its fire laid again over the front
    in a second face of the same box (as vanilla's grass block lays its overlay), at full light, so it glows in an item
    frame or on the ground at night as the placed door does; and its top dressed as the built one's roof is (item_top),
    since the inventory shades the front: the two were the same dark brick cube at a small GUI scale.
    """
    for suffix in ("_open", "", "_lit"):
        g.block_model(f"{name}{suffix}", {"parent": "minecraft:block/cube", "textures": {
            "south": f"{NS}:block/{name}_front{suffix}", "north": BRICKS, "east": BRICKS, "west": BRICKS,
            "up": BRICKS, "down": BRICKS, "particle": BRICKS}})
    g.block_model(f"{name}_item", {"parent": "minecraft:block/block", "textures": {
        "south": f"{NS}:block/{name}_front_lit", "glow": f"{NS}:block/{name}_front_glow", "bricks": BRICKS, "particle": BRICKS,
        **ITEM_TOP_TEXTURES},
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "name": "door", "faces": {
                         d: {"texture": "#south" if d == "south" else "#bricks"} for d in ("north", "east", "south", "west", "down")}},
                     {"from": [0, 0, 0], "to": [16, 16, 16], "name": "fire", "light_emission": 15,
                      "faces": {"south": {"texture": "#glow"}}}] + item_top(name)})
    variants = {}
    for facing, turn in FACINGS.items():
        for formed in ("false", "true"):
            for running in ("false", "true"):
                suffix = "_open" if formed == "false" else "_lit" if running == "true" else ""
                variants[f"facing={facing},formed={formed},running={running}"] = {"model": f"{NS}:block/{name}{suffix}", **turn}
    g.blockstate(name, {"variants": variants})
    g.front_item(name, f"{NS}:block/{name}_item")


# the furnaces' items' tops (furnace below), laid flat in the top face's plane over a brick border; the Blast Furnace's
# charge its own eight by eight of rubble (gen_tec_furnace.py's ITEM_BURDEN): cut from the throat's sheet, it had a dark
# row and column through it, a cross or a four-pane window in its brass ring
ITEM_TOP_TEXTURES = {"brass": BRASS, "charge": f"{NS}:block/furnace_charge_item", "parts": f"{NS}:block/furnace_parts",
                     "fire": f"{NS}:block/furnace_glow"}


def plate(name, x0, z0, x1, z1, texture, uv=None, rotation=None, **extra):
    """A flat piece of the top face (y 16), x0..x1 by z0..z1, its up face {@code texture} at {@code uv} (its place on the
    block's top if none)."""
    face = {"texture": texture}
    if uv:
        face["uv"] = uv
    if rotation:
        face["rotation"] = rotation
    return {"from": [x0, 16, z0], "to": [x1, 16, z1], "name": name, **extra, "faces": {"up": face}}


def ring(name, lo, hi, texture, lit_v, shade_v, **extra):
    """A frame a pixel wide in the top face round lo..hi, its far and left sides from row {@code lit_v} of {@code texture}
    (lit) and its near and right sides from row {@code shade_v} (shaded)."""
    n = hi - lo
    return [plate(name, lo, lo, hi, lo + 1, texture, [0, lit_v, n, lit_v + 1], **extra),
            plate(name, lo, hi - 1, hi, hi, texture, [0, shade_v, n, shade_v + 1], **extra),
            plate(name, lo, lo + 1, lo + 1, hi - 1, texture, [0, lit_v, n - 2, lit_v + 1], 90, **extra),
            plate(name, hi - 1, lo + 1, hi, hi - 1, texture, [0, shade_v, n - 2, shade_v + 1], 90, **extra)]


def item_top(name):
    """
    A brick furnace's item's top, in the face's own plane (the outline unchanged), the inventory lighting it fully: a
    border of its bricks round the built furnace's roof as its middle shows it - the Blast Furnace's throat, a brass ring
    round its charge, lumps of blue-grey sinter, coke and limestone; the Coke Oven's cast charging lid in its seam
    glowing all round. A light, broken middle in yellow brass against a dark plate ringed in orange, so the two are told
    apart at a glance (with the funnel's dark step round the charge as well, the middle was too small to read).
    """
    hi_lo = {"blast_furnace": 3, "coke_oven": 2}[name]
    border = [plate("bricks", 0, 0, 16, hi_lo, "#bricks"), plate("bricks", 0, 16 - hi_lo, 16, 16, "#bricks"),
              plate("bricks", 0, hi_lo, hi_lo, 16 - hi_lo, "#bricks"), plate("bricks", 16 - hi_lo, hi_lo, 16, 16 - hi_lo, "#bricks")]
    if name == "blast_furnace":
        return border + ring("throat ring", 3, 13, "#brass", 0, 5) + [plate("charge", 4, 4, 12, 12, "#charge", [0, 0, 8, 8])]
    return (border + ring("lid seam", 2, 14, "#fire", 4, 4, light_emission=15)
            + [plate("charging lid", 3, 3, 13, 13, "#parts", [0, 6, 10, 16])])


def powered(g, name, side, top, extra=None, lit=True, extra_when=None, more=(), back=None):
    """A powered machine's cabinet, lit while it runs, its back {@code back}'s elevation if it has one of its own (else its
    side's), with {@code extra} (a model drawn on it, while its block state matches {@code extra_when} if given) if any,
    and {@code more}'s (when, model) pairs drawn as they say."""
    g.machine(name, f"{name}_front", side, top, lit_front=f"{name}_front_lit" if lit else None, states=extra is None, back=back)
    if extra is None:
        return
    parts = []
    for facing, turn in FACINGS.items():
        if lit:
            parts.append({"when": {"facing": facing, "running": "false"}, "apply": {"model": f"{NS}:block/{name}", **turn}})
            parts.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/{name}_lit", **turn}})
        else:
            parts.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/{name}", **turn}})
        parts.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/{name}_lamp", **turn}})
        parts.append({"when": {"facing": facing, **(extra_when or {})}, "apply": {"model": f"{NS}:block/{extra}", **turn}})
        for when, model in more:
            parts.append({"when": {"facing": facing, **when}, "apply": {"model": f"{NS}:block/{model}", **turn}})
    g.blockstate(name, {"multipart": parts})


# ---------------------------------------------------------------- the Converter

CONVERTER_TOP = 10  # its lower cabinet's height: its elevations' rows 6..15 (gen_tec_steel.py's CONVERTER_LOW)


def converter(g):
    """
    The Converter, on a lower cabinet as the cabinets that show what they do stand: its vessel on the lid - a squat
    pear of steel, its body, shoulder and open nose, hung in a brass trunnion ring on pins in two pillow blocks - its
    mouth a pool of slag crust, glowing white-hot while it blows. All of it under y 16, as a Loading Arm set on it
    stands in the block above. Its picture on a dark front was a dark pictogram, read as a knight's helmet.
    """
    h = CONVERTER_TOP
    V = "#vessel"

    def pick(row):  # one of the vessel sheet's single colours (its column 15), for a face too small for a picture
        return {"texture": V, "uv": [15, row, 16, row + 1]}

    def face(uv, rotation=None):
        f = {"texture": V, "uv": uv}
        if rotation:
            f["rotation"] = rotation
        return f

    vessel = [
        {"from": [4, h + 1, 4], "to": [12, h + 4, 12], "name": "body", "faces": {
            **{d: face([0, 0, 8, 3]) for d in SIDES}, "up": pick(0), "down": pick(3)}},
        {"from": [3.5, h + 2, 3.5], "to": [12.5, h + 3, 12.5], "name": "trunnion ring", "faces": {
            **{d: face([0, 3, 9, 4]) for d in SIDES}, "up": pick(4), "down": pick(6)}},
        {"from": [5, h + 4, 5], "to": [11, h + 5, 11], "name": "shoulder", "faces": {
            **{d: face([0, 4, 6, 5]) for d in SIDES}, "up": pick(0)}},
        # the nose: four walls round its open mouth, their tops its refractory lip
        {"from": [6, h + 5, 6], "to": [10, h + 6, 7], "name": "nose", "faces": {
            "north": face([0, 5, 4, 6]), "south": pick(8), "up": pick(7), "east": face([0, 5, 1, 6]), "west": face([3, 5, 4, 6])}},
        {"from": [6, h + 5, 9], "to": [10, h + 6, 10], "name": "nose", "faces": {
            "south": face([0, 5, 4, 6]), "north": pick(8), "up": pick(7), "east": face([3, 5, 4, 6]), "west": face([0, 5, 1, 6])}},
        {"from": [6, h + 5, 7], "to": [7, h + 6, 9], "name": "nose", "faces": {
            "west": face([1, 5, 3, 6]), "east": pick(8), "up": pick(7)}},
        {"from": [9, h + 5, 7], "to": [10, h + 6, 9], "name": "nose", "faces": {
            "east": face([1, 5, 3, 6]), "west": pick(8), "up": pick(7)}},
    ]
    for x0, x1, p0, p1 in ((1, 2.5, 2.5, 3.5), (13.5, 15, 12.5, 13.5)):
        vessel.append({"from": [x0, h, 6.5], "to": [x1, h + 3.5, 9.5], "name": "pillow block", "faces": {
            "north": face([10, 0, 11.5, 3.5]), "south": face([10, 0, 11.5, 3.5]), "east": face([10, 0, 13, 3.5]),
            "west": face([10, 0, 13, 3.5]), "up": pick(9)}})
        vessel.append({"from": [p0, h + 2, 7.5], "to": [p1, h + 3, 8.5], "name": "trunnion pin", "faces": {
            "north": pick(5), "south": pick(5), "up": pick(4), "down": pick(6)}})
    side, top = f"{NS}:block/converter_side", f"{NS}:block/converter_top"
    for lit in (False, True):
        mouth = {"from": [7, h + 5, 7], "to": [9, h + 5.5, 9], "name": "mouth",
                 "faces": {"up": face([7, 5, 9, 7] if lit else [9, 5, 11, 7])}}
        if lit:
            mouth["light_emission"] = 15
        g.block_model("converter_lit" if lit else "converter", {"parent": "minecraft:block/block", "textures": {
            "south": f"{NS}:block/converter_front{'_lit' if lit else ''}", "north": side, "east": side, "west": side, "up": top,
            "down": "nookworks:block/machine_bottom", "vessel": f"{NS}:block/converter_vessel", "particle": side},
            "elements": g.low_cabinet_elements(h) + vessel + [mouth]})
    g.lamp_overlay("converter_lamp", f"{NS}:block/converter_front", row=g.low_lamp_row(h))  # the lower cabinets' lamp row
    parts = []
    for facing, turn in FACINGS.items():
        parts.append({"when": {"facing": facing, "running": "false"}, "apply": {"model": f"{NS}:block/converter", **turn}})
        parts.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/converter_lit", **turn}})
        parts.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/converter_lamp", **turn}})
    g.blockstate("converter", {"multipart": parts})
    g.front_item("converter", f"{NS}:block/converter")


# ---------------------------------------------------------------- the Arc Furnace's electrodes

ELECTRODES = ((8, 5.5), (5, 10), (11, 10))  # the rods' centres on its roof, a delta with its point to the back (arc_top's ports)


def arc_electrodes(g, name="arc_furnace_electrodes", short=0):
    """
    The Arc Furnace's three graphite electrodes standing up out of its roof through their ports, each held in a brass
    clamp at the end of its arm; the three arms run parallel back to a crossbar on a mast at the roof's back edge, as an
    arc furnace's electrode arms reach from their masts. All the rig's faces name their uv (see the module notes). It
    stands eight pixels into the block over the furnace, so it is drawn only with air there (BrickFurnaceBlock.ArcFurnace).
    {@code short} pixels shorter, for the item (arc_furnace_item): the rods' tops cut off, the arms lowered with them.
    """
    R = "#rig"
    top, arm = 24 - short, 21 - short
    rod_side = {"texture": R, "uv": [0, short, 2.5, 9]}
    els = []
    for cx, cz in ELECTRODES:
        els.append({"from": [cx - 1.25, 15, cz - 1.25], "to": [cx + 1.25, top, cz + 1.25], "name": "electrode", "faces": {
            **{d: dict(rod_side) for d in SIDES}, "up": {"texture": R, "uv": [3, 0, 5.5, 2.5]}}})
        # its clamp, as high as its arm, so arm and clamp read as one bracket round the rod (taller, it capped the arm's
        # end and the three read as capped sticks); lit along its top
        els.append({"from": [cx - 1.5, arm, cz - 1.5], "to": [cx + 1.5, arm + 1.5, cz + 1.5], "name": "clamp", "faces": {
            **{d: {"texture": "#brass", "uv": [0, 1, 3, 2.5]} for d in SIDES},
            "up": {"texture": "#brass", "uv": [0, 2, 3, 5]}, "down": {"texture": "#brass", "uv": [0, 5, 3, 8]}}})
        # its arm, from the crossbar to the clamp's face, lit along its top: run on into the clamp, its top and its
        # underside lay in the clamp's own, and the two flickered where they met
        length = cz - 1.5 - 2.25
        els.append({"from": [cx - 0.75, arm, 2.25], "to": [cx + 0.75, arm + 1.5, cz - 1.5], "name": "arm", "faces": {
            "east": {"texture": R, "uv": [6, 0, 6 + length, 1.5]}, "west": {"texture": R, "uv": [6, 0, 6 + length, 1.5]},
            "up": {"texture": R, "uv": [6, 0, 6 + length, 1.5], "rotation": 90},
            "down": {"texture": R, "uv": [6, 2, 6 + length, 3.5], "rotation": 90}}})
    els.append({"from": [6.5, 15, 0.5], "to": [9.5, top, 2.5], "name": "mast", "faces": {
        **{d: {"texture": R, "uv": [6, 0, 15 - short, 3 if d in ("north", "south") else 2], "rotation": 270} for d in SIDES},
        "up": {"texture": R, "uv": [6, 0, 9, 2]}}})
    els.append({"from": [3.5, arm, 0.75], "to": [12.5, arm + 1.5, 2.25], "name": "crossbar", "faces": {
        "north": {"texture": R, "uv": [6, 0, 15, 1.5]}, "south": {"texture": R, "uv": [6, 0, 15, 1.5]},
        "up": {"texture": R, "uv": [6, 0, 15, 1.5]}, "down": {"texture": R, "uv": [6, 2, 15, 3.5]},
        "east": {"texture": R, "uv": [6, 0, 7.5, 1.5]}, "west": {"texture": R, "uv": [6, 0, 7.5, 1.5]}}})
    g.block_model(name, {"parent": "minecraft:block/block", "textures": {
        "rig": f"{NS}:block/arc_electrode", "brass": "nookworks:block/brass_fitting", "particle": f"{NS}:block/arc_electrode"},
        "elements": els})


ITEM_RIG_SHORT = 2  # the item's rig this much shorter (arc_furnace_item)


def arc_furnace_item(g):
    """
    The Arc Furnace's item: its cabinet and its electrodes as one model - the electrodes are its one silhouette, and the
    bare cabinet was a black box with a copper face beside the Sinter Machine's. Its front shown as every machine's, a
    little smaller in the inventory and the frame so the rig over the roof stays inside them; its rig two pixels shorter
    than the placed one's, so in the inventory it can be nearly as large as the other cabinets with the mast's top (the
    highest of it, at the roof's back edge, raised by the view's tilt) inside the slot: with the full rig no larger than
    0.535 kept it in, and it stood a size smaller than the rest.
    """
    arc_electrodes(g, "arc_furnace_electrodes_item", ITEM_RIG_SHORT)
    g.combined("arc_furnace_item", ("arc_furnace", "arc_furnace_electrodes_item"))
    display = {**g.FRONT_DISPLAY, "gui": {"rotation": [30, 45, 0], "translation": [0, -0.77, 0], "scale": [0.565, 0.565, 0.565]},
               "fixed": {"rotation": [0, 180, 0], "translation": [0, -1, 0], "scale": [0.42, 0.42, 0.42]}}
    g.write(g.ASSETS / "models/item/arc_furnace.json", {"parent": f"{NS}:block/arc_furnace_item", "display": display})
    g.item("arc_furnace", f"{NS}:item/arc_furnace")


SILL = (4, 12, 9, 13)  # the slag door's sill slot on its front (tools/textures/gen_tec_steel.py arc_front): x, row, to x, to row


HEAT_TOP = 18  # an electrode's foot glows from the roof (y 15) to here: two pixels over the cabinet's rim (16)
HEAT_OUT = 0.05  # how far the glow stands out round the rod's faces (the lamp's own step, clear of flicker)
HEAT_ROD_START = 3  # each rod's glow starts this many of the heat's columns further round (gen_tec_steel.py's HEAT_ROUND)


def arc_glow(g):
    """
    What shows an Arc Furnace burning, at night as by day: its door's sill slot glowing, laid again over the lit front a
    hair out from it at full light as the lamp is (with or without its rig: an arm or a hopper over it hides the rig);
    and, with its rig, each electrode's foot glowing from the roof up past the rim (HEAT_TOP), white-hot at the roof,
    orange, dull red into the graphite, flickering (gen_tec_steel.py's arc_heat) - a skin round the rod's four sides a
    hair out from them, one texel a pixel, no top. Only its lamp and a thin slot showed it running; then a ring round
    each foot, flat white and lavender, read as plastic cuffs by day and sank behind the rim at night (the reviews,
    2026-10-29).
    """
    lit = json.loads((g.ASSETS / "models/block/arc_furnace_lit.json").read_text(encoding="utf-8"))
    x0, row0, x1, row1 = SILL
    lit["elements"].append({"from": [x0, 16 - row1, 15.05], "to": [x1, 16 - row0, 15.05], "name": "sill glow", "light_emission": 15,
                            "shade_direction_override": "up", "faces": {"south": {"texture": "#south", "uv": list(SILL)}}})
    g.block_model("arc_furnace_lit", lit)
    els = []
    r = 1.25 + HEAT_OUT  # the rod's half width (arc_electrodes) and the step out
    for i, (cx, cz) in enumerate(ELECTRODES):
        # its four faces from the heat's columns in turn round the rod (north, west, south, east: each face's right edge
        # meets the next one's left), so its tongues run on round the corners; each rod from a column of its own, so the
        # three do not flicker as one
        start = HEAT_ROD_START * i
        els.append({"from": [cx - r, 15, cz - r], "to": [cx + r, HEAT_TOP, cz + r], "name": "electrode foot glowing",
                    "light_emission": 15, "shade_direction_override": "up",
                    "faces": {d: {"texture": "#heat", "uv": [start + 2.5 * k, 0, start + 2.5 * (k + 1), HEAT_TOP - 15]}
                              for k, d in enumerate(("north", "west", "south", "east"))}})
    g.block_model("arc_furnace_arc", {"parent": "minecraft:block/block", "textures": {
        "heat": f"{NS}:block/arc_electrode_heat", "particle": f"{NS}:block/arc_electrode"}, "elements": els})


# ---------------------------------------------------------------- the Desulfurizer

def desulfurizer(g):
    """
    The Desulfurizer: a scrubber stack standing on the generator, a small kin of Nookworks' Distillation Column - a
    column of pale steel on a bolted brass base flange, a studded brass band at its head, a narrower stack on that, its
    flue open (four walls round a sooty floor) under a brass rim. Every face names its place on its sheet (gen_tec_steel.py
    desulfurizer()); the brass is its own part, not the column's texture run over it. The level gauge on its north and
    south faces only, the plain plate (#p, desulfurizer_column) east and west, so any corner shows one: a glass on every
    face paired into two eyes from each corner (the review, 2026-10-29). The brass tops in mid brass, the game lighting
    them over their sides, which fall from mid to shade: in its highlight, top and sides alike, it read as plastic.
    """
    D = "#d"

    def f(uv, **kw):
        return {"texture": D, "uv": uv, **kw}

    brass, brass_lo, brass_dk = [15, 12, 16, 13], [13, 12, 14, 13], [12, 12, 13, 13]
    stack, stack_end_l, stack_mid, stack_end_r, inside = [0, 9, 8, 12], [0, 9, 1, 12], [1, 9, 7, 12], [7, 9, 8, 12], [8, 9, 16, 12]
    els = [
        {"from": [2, 0, 2], "to": [14, 2, 14], "name": "base flange", "faces": {
            **{d: f([0, 13, 12, 15]) for d in SIDES}, "up": f(brass), "down": f(brass_dk, cullface="down")}},
        {"from": [3, 2, 3], "to": [13, 11, 13], "name": "column", "faces": {
            "north": f([0, 0, 10, 9]), "south": f([0, 0, 10, 9]),
            "east": {"texture": "#p", "uv": [0, 0, 10, 9]}, "west": {"texture": "#p", "uv": [0, 0, 10, 9]}}},
        {"from": [2.5, 11, 2.5], "to": [13.5, 12, 13.5], "name": "band", "faces": {
            **{d: f([0, 12, 11, 13]) for d in SIDES}, "up": f(brass), "down": f(brass_lo)}},
        # the stack's four walls: its north and south run its width, its west and east between them; each side's outside
        # one strip of the sheet across the three walls it is made of, lit at the side's left as the face reads
        {"from": [4, 12, 4], "to": [12, 15, 5], "name": "stack", "faces": {
            "north": f(stack), "south": f(inside), "east": f(stack_end_r), "west": f(stack_end_l)}},
        {"from": [4, 12, 11], "to": [12, 15, 12], "name": "stack", "faces": {
            "south": f(stack), "north": f(inside), "east": f(stack_end_l), "west": f(stack_end_r)}},
        {"from": [4, 12, 5], "to": [5, 15, 11], "name": "stack", "faces": {"west": f(stack_mid), "east": f([8, 9, 14, 12])}},
        {"from": [11, 12, 5], "to": [12, 15, 11], "name": "stack", "faces": {"east": f(stack_mid), "west": f([8, 9, 14, 12])}},
        {"from": [5, 12, 5], "to": [11, 13, 11], "name": "flue floor", "faces": {"up": f([10, 0, 16, 6])}},
        # the rim round its mouth, standing half a pixel proud of the stack
        {"from": [3.5, 15, 3.5], "to": [12.5, 16, 5], "name": "rim", "faces": {
            "north": f([0, 15, 9, 16]), "south": f([0, 15, 9, 16]), "up": f(brass), "down": f(brass_dk),
            "east": f([0, 15, 1.5, 16]), "west": f([0, 15, 1.5, 16])}},
        {"from": [3.5, 15, 11], "to": [12.5, 16, 12.5], "name": "rim", "faces": {
            "north": f([0, 15, 9, 16]), "south": f([0, 15, 9, 16]), "up": f(brass), "down": f(brass_dk),
            "east": f([0, 15, 1.5, 16]), "west": f([0, 15, 1.5, 16])}},
        {"from": [3.5, 15, 5], "to": [5, 16, 11], "name": "rim", "faces": {
            "west": f([0, 15, 6, 16]), "east": f([0, 15, 6, 16]), "up": f(brass), "down": f(brass_dk)}},
        {"from": [11, 15, 5], "to": [12.5, 16, 11], "name": "rim", "faces": {
            "east": f([0, 15, 6, 16]), "west": f([0, 15, 6, 16]), "up": f(brass), "down": f(brass_dk)}},
    ]
    tex = f"{NS}:block/desulfurizer"
    g.block_model("desulfurizer", {"parent": "minecraft:block/block", "textures": {
        "d": tex, "p": f"{NS}:block/desulfurizer_column", "particle": tex}, "elements": els})
    g.blockstate("desulfurizer", {"multipart": [{"apply": {"model": f"{NS}:block/desulfurizer"}}]})
    g.item("desulfurizer")


# ---------------------------------------------------------------- steel to build with

def h_beam(g, block="h_beam"):
    """
    The H-beam, standing: flanges at its north and south, the web between them; turned, its flanges east and west. A lying
    beam is the standing one tipped over (its axis x or z), its flanges then top and bottom, or to the sides turned - its
    faces turned with it, so the mill's streaks run along it whichever way it lies. The flanges' outsides and edges are
    the beam's steel, their insides and the web a step darker in its own shadow, and the cut ends bright: the H shows.
    Twelve pixels wide over sixteen deep (HBeamBlock.WIDTH; a medium-width beam's proportions, the user 2026-11-05), so
    its flanges take columns 2..13 of their textures and their tips stand inside the block, never culled. {@code block}
    names the beam and its textures: the H-beam's, or the Primed H-Beam's red-brown ones.
    """
    textures = {k: f"{NS}:block/{block}{v}" for k, v in (("beam", ""), ("inner", "_inner"), ("web", "_web"),
                                                           ("end", "_end"), ("particle", ""))}

    # a flange's two-pixel edges: the two columns inside the beam texture's arris, one even tone (its arris column and
    # the next made a bright stripe beside a mid one, the edge split in two)
    def edges(*sides):
        return {d: {"texture": "#beam", "uv": [3, 0, 5, 16]} for d in sides}

    face = [2, 0, 14, 16]
    web = [2, 0, 14, 16]
    # the standing beam's ends lie on h_beam_end as they are; the turned one's take the same H turned a quarter
    ends = {"z": (None, None, None), "x": ([2, 0, 14, 2], [2, 14, 14, 16], [7, 2, 9, 14])}
    for name, flanges in ((block, "z"), (f"{block}_turned", "x")):
        lo_end, hi_end, web_end = ends[flanges]

        def cut(uv):
            up, down = {"texture": "#end", "cullface": "up"}, {"texture": "#end", "cullface": "down"}
            if uv:
                for f in (up, down):
                    f.update(uv=uv, rotation=270)
            return {"up": up, "down": down}

        if flanges == "z":
            els = [{"from": [2, 0, 0], "to": [14, 16, 2], "name": "flange", "faces": {
                       "north": {"texture": "#beam", "uv": face, "cullface": "north"}, "south": {"texture": "#inner", "uv": face},
                       **edges("east", "west"),
                       **cut(lo_end)}},
                   {"from": [2, 0, 14], "to": [14, 16, 16], "name": "flange", "faces": {
                       "south": {"texture": "#beam", "uv": face, "cullface": "south"}, "north": {"texture": "#inner", "uv": face},
                       **edges("east", "west"),
                       **cut(hi_end)}},
                   {"from": [7, 0, 2], "to": [9, 16, 14], "name": "web", "faces": {
                       "east": {"texture": "#web", "uv": web}, "west": {"texture": "#web", "uv": web}, **cut(web_end)}}]
        else:
            els = [{"from": [0, 0, 2], "to": [2, 16, 14], "name": "flange", "faces": {
                       "west": {"texture": "#beam", "uv": face, "cullface": "west"}, "east": {"texture": "#inner", "uv": face},
                       **edges("north", "south"),
                       **cut(lo_end)}},
                   {"from": [14, 0, 2], "to": [16, 16, 14], "name": "flange", "faces": {
                       "east": {"texture": "#beam", "uv": face, "cullface": "east"}, "west": {"texture": "#inner", "uv": face},
                       **edges("north", "south"),
                       **cut(hi_end)}},
                   {"from": [2, 0, 7], "to": [14, 16, 9], "name": "web", "faces": {
                       "north": {"texture": "#web", "uv": web}, "south": {"texture": "#web", "uv": web}, **cut(web_end)}}]
        g.block_model(name, {"parent": "minecraft:block/block", "textures": textures, "elements": els})
    variants = {
        "axis=y,turned=false": {"model": f"{NS}:block/{block}"},
        "axis=y,turned=true": {"model": f"{NS}:block/{block}_turned"},
        "axis=z,turned=false": {"model": f"{NS}:block/{block}", "x": 90},
        "axis=z,turned=true": {"model": f"{NS}:block/{block}_turned", "x": 90},
        "axis=x,turned=false": {"model": f"{NS}:block/{block}", "x": 90, "y": 90},
        "axis=x,turned=true": {"model": f"{NS}:block/{block}_turned", "x": 90, "y": 90},
    }
    parts = []
    for key, model in variants.items():
        axis, turned = (kv.split("=")[1] for kv in key.split(","))
        parts.append({"when": {"axis": axis, "turned": turned}, "apply": model})
    parts += h_beam_joints(g, block)
    g.blockstate(block, {"multipart": parts})
    # its item: in an item frame (which shows a model's north) turned and tipped to show its cut end, an H - its flanges
    # upright, its web across - rather than a flange's flat plate; in the inventory and the hand as a block
    g.write(g.ASSETS / f"models/item/{block}.json", {"parent": f"{NS}:block/{block}", "display": {
        "fixed": {"rotation": [-90, 90, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]}}})
    g.item(block, f"{NS}:item/{block}")


def fine_glass(g):
    """
    Fine Glass: a cube of its texture, drawn translucent (vanilla's force_translucent sprites), its faces joined between
    neighbours as glass's are; its pane as vanilla's glass pane, on vanilla's pane templates, with its own edge.
    """
    def sprite(name):
        return {"force_translucent": True, "sprite": f"{NS}:block/{name}"}

    g.block_model("fine_glass", {"parent": "minecraft:block/cube_all", "textures": {"all": sprite("fine_glass")}})
    g.blockstate("fine_glass", {"variants": {"": {"model": f"{NS}:block/fine_glass"}}})
    # its items shown in a firmer glass (fine_glass_icon): as faint as the placed block, the icon all but vanished on a slot
    g.block_model("fine_glass_icon", {"parent": "minecraft:block/cube_all", "textures": {"all": sprite("fine_glass_icon")}})
    g.item("fine_glass", f"{NS}:block/fine_glass_icon")
    for part in ("post", "side", "side_alt", "noside", "noside_alt"):
        textures = {"pane": sprite("fine_glass")}
        if part in ("post", "side", "side_alt"):
            textures["edge"] = sprite("fine_glass_pane_top")
        g.block_model(f"fine_glass_pane_{part}", {"parent": f"minecraft:block/template_glass_pane_{part}", "textures": textures})
    model = f"{NS}:block/fine_glass_pane_"
    g.blockstate("fine_glass_pane", {"multipart": [
        {"apply": {"model": model + "post"}},
        {"when": {"north": "true"}, "apply": {"model": model + "side"}},
        {"when": {"east": "true"}, "apply": {"model": model + "side", "y": 90}},
        {"when": {"south": "true"}, "apply": {"model": model + "side_alt"}},
        {"when": {"west": "true"}, "apply": {"model": model + "side_alt", "y": 90}},
        {"when": {"north": "false"}, "apply": {"model": model + "noside"}},
        {"when": {"east": "false"}, "apply": {"model": model + "noside_alt"}},
        {"when": {"south": "false"}, "apply": {"model": model + "noside_alt", "y": 90}},
        {"when": {"west": "false"}, "apply": {"model": model + "noside", "y": 270}}]})
    g.write(g.ASSETS / "models/item/fine_glass_pane.json", {"parent": "minecraft:item/generated",
                                                             "textures": {"layer0": f"{NS}:block/fine_glass_icon"}})
    g.item("fine_glass_pane", f"{NS}:item/fine_glass_pane")


def tools(g):
    """
    Fine Glass and the Weighted Core, flat; the Heavy Hammer held as a tool; the Block of Tempered Velarium, one texture
    all round. The Reinforced Mob Bottle is Nookworks' Mob Bottle with the add-on's look (its item_model): Nookworks' own
    layers - the glass, and filled the mob's colours by Nookworks' captured_mob tints - with the add-on's steel bands over
    them, at the neck and the foot.
    """
    g.flat_item("weighted_core")
    fine_glass(g)
    g.flat_item("heavy_hammer", "minecraft:item/handheld")
    g.block_model("tempered_velarium_block", {"parent": "minecraft:block/cube_all",
                                              "textures": {"all": f"{NS}:block/tempered_velarium_block"}})
    g.blockstate("tempered_velarium_block", {"variants": {"": {"model": f"{NS}:block/tempered_velarium_block"}}})
    g.item("tempered_velarium_block")
    band = f"{NS}:item/reinforced_mob_bottle_bands"
    g.write(g.ASSETS / "models/item/reinforced_mob_bottle.json", {"parent": "minecraft:item/generated", "textures": {
        "layer0": "nookworks:item/mob_bottle", "layer1": band}})
    g.write(g.ASSETS / "models/item/reinforced_mob_bottle_filled.json", {"parent": "minecraft:item/generated", "textures": {
        "layer0": "nookworks:item/mob_bottle_contents", "layer1": "nookworks:item/mob_bottle_spots",
        "layer2": "nookworks:item/mob_bottle_eyes", "layer3": "nookworks:item/mob_bottle", "layer4": band}})
    tint = [{"type": "nookworks:captured_mob", "which": which} for which in ("shell", "spots", "eyes")]
    g.write(g.ASSETS / "items/reinforced_mob_bottle.json", {"model": {
        "type": "minecraft:condition", "property": "minecraft:has_component", "component": "nookworks:captured_entity",
        "on_true": {"type": "minecraft:model", "model": f"{NS}:item/reinforced_mob_bottle_filled",
                    "tints": tint + [{"type": "minecraft:constant", "value": -1}, {"type": "minecraft:constant", "value": -1}]},
        "on_false": {"type": "minecraft:model", "model": f"{NS}:item/reinforced_mob_bottle"}}})


# HBeamBlock.flangeAxis: the axis an H-beam's flanges face along, by its axis and whether it is turned
H_BEAM_FLANGES = {("y", False): "z", ("y", True): "x", ("x", False): "y", ("x", True): "z", ("z", False): "y", ("z", True): "x"}
SIDE_NAMES = {("x", -1): "west", ("x", 1): "east", ("y", -1): "down", ("y", 1): "up", ("z", -1): "north", ("z", 1): "south"}


def h_beam_joints(g, block):
    """
    Where H-beams meet, the joints HBeamBlock works out, as multipart parts over the beam (the user, 2026-11-05: 「試作して
    みて」, on how steel beams are crossed). An end plate: a plate over the beam's cut end where it butts on another's
    flange, four nuts on its inside either side of the web, near the flanges (a column's cap and base plate the same). A
    fin plate, in the beam an other is framed
    into at its open side: that beam's web carried on from the block's edge to this one's web, between its flanges (its own
    flanges cut back at the edge), and a plate welded to this web beside it, two bolts through both, their heads on the
    plate and their nuts on the far side of the carried web. Each part is drawn in the world's axes for each way the beam
    can lie, so no rotation turns its faces. Drawn in {@code block}'s steel (its plates and bolts painted with it when
    primed).
    """
    textures = {"plate": f"{NS}:block/{block}_inner", "web": f"{NS}:block/{block}_web", "bolt": f"{NS}:block/{block}_end",
                "particle": f"{NS}:block/{block}"}

    def box(spans, name, texture):
        """A box by its {axis: (from, to)} spans, every face its texture laid by the box's own place."""
        frm = [spans[a][0] for a in "xyz"]
        to = [spans[a][1] for a in "xyz"]
        return {"from": frm, "to": to, "name": name, "faces": {
            d: {"texture": texture} for d in ("north", "south", "east", "west", "up", "down")}}

    made = set()

    def model(name, els):
        if name not in made:
            made.add(name)
            g.block_model(name, {"parent": "minecraft:block/block", "textures": textures, "elements": els})
        return {"model": f"{NS}:block/{name}"}

    def span(sign, near, far):
        """The span {@code near}..{@code far} from the block's lo side, or the same from its hi side when sign is +1."""
        return (near, far) if sign < 0 else (16 - far, 16 - near)

    parts = []
    for (axis, turned), flange in H_BEAM_FLANGES.items():
        web = next(a for a in "xyz" if a not in (axis, flange))
        when = {"axis": axis, "turned": str(turned).lower()}
        for sign, end in ((-1, "end_lo"), (1, "end_hi")):
            els = [box({axis: span(sign, 0, 1), flange: (0, 16), web: (2, 14)}, "end plate", "#plate")]
            for f in ((3, 5), (11, 13)):
                for w in ((4, 6), (10, 12)):
                    els.append(box({axis: span(sign, 1, 2), flange: f, web: w}, "nut", "#bolt"))
            name = f"{block}_end_plate_{SIDE_NAMES[(axis, sign)]}_{flange}"
            parts.append({"when": {**when, end: "true"}, "apply": model(name, els)})
        for sign, side in ((-1, "side_lo"), (1, "side_hi")):
            for joint, theirs in (("along", axis), ("across", flange)):
                # the framed beam's web: upright between its flanges along {@code theirs}, its thickness along {@code thick}
                thick = flange if theirs == axis else axis
                plate_side = (9, 10)
                els = [box({web: span(sign, 0, 7), theirs: (2, 14), thick: (7, 9)}, "framed web", "#web"),
                       box({web: span(sign, 1, 7), theirs: (3, 13), thick: plate_side}, "fin plate", "#plate")]
                for t in ((4.5, 6.5), (9.5, 11.5)):
                    els.append(box({web: span(sign, 2.5, 4.5), theirs: t, thick: (10, 11)}, "bolt head", "#bolt"))
                    els.append(box({web: span(sign, 2.5, 4.5), theirs: t, thick: (6, 7)}, "nut", "#bolt"))
                name = f"{block}_fin_{SIDE_NAMES[(web, sign)]}_{theirs}"
                parts.append({"when": {**when, side: joint}, "apply": model(name, els)})
        # a beam crossing flange to flange: four nuts on this flange's inside, either side of the web, where the two meet
        for sign, cross in ((-1, "cross_lo"), (1, "cross_hi")):
            els = []
            for a in ((4, 6), (10, 12)):
                for w in ((3.5, 5.5), (10.5, 12.5)):
                    els.append(box({flange: span(sign, 2, 3), axis: a, web: w}, "nut", "#bolt"))
            name = f"{block}_cross_{SIDE_NAMES[(flange, sign)]}_{axis}"
            parts.append({"when": {**when, cross: "true"}, "apply": model(name, els)})
        # its half of a splice: plates inside the flanges and either side of the web, four pixels from the joint, the
        # other beam's half matching; bolts through the web plates and heads standing just proud of the flanges
        for sign, splice in ((-1, "splice_lo"), (1, "splice_hi")):
            at = span(sign, 0, 4)
            bolt = span(sign, 1.5, 3)
            els = [box({axis: at, flange: f, web: w}, "flange splice", "#plate")
                   for f in ((2, 3), (13, 14)) for w in ((2, 6.5), (9.5, 14))]
            els += [box({axis: at, flange: (3, 13), web: w}, "web splice", "#plate") for w in ((6, 7), (9, 10))]
            for f in ((5, 6.5), (9.5, 11)):
                els += [box({axis: bolt, flange: f, web: w}, "bolt", "#bolt") for w in ((5, 6), (10, 11))]
            for f in ((-0.5, 0), (16, 16.5)):
                els += [box({axis: bolt, flange: f, web: w}, "bolt head", "#bolt") for w in ((4, 5.5), (10.5, 12))]
            name = f"{block}_splice_{SIDE_NAMES[(axis, sign)]}_{flange}"
            parts.append({"when": {**when, splice: "true"}, "apply": model(name, els)})
    return parts


# The catwalk: its deck - a frame of angle round its edge, a bearer under its middle, the grating inside - and for each
# railed side a rail run along it with one post at its middle. Its corner posts stand where CatwalkBlock says: where two
# rails meet, where a rail ends at a way off, where the rail of the catwalk beside it ends at an open corner (the inside
# of an L, either side of an opening). A rail's ends run to the block's edge where the next side is open and no post
# stands, to meet the next catwalk's rail or a post of the catwalk beside. So a run shows a post every block and never
# two side by side at its seams, and no two faces lie one in another (they flickered where two rails' end posts met).
RAILS = (  # y from, to; z from, to; the rail texture's rows its sides take
    (13.5, 15, 0.25, 1.25, "top rail", (1, 2.5)),
    (7.5, 8.5, 0.25, 1.25, "knee rail", (2, 3)),
    (2, 4, 0.25, 0.75, "toe board", (14, 16)),
)
POST_TOP = 15.5  # half a pixel over the top rail, so the rail's top never lies in the post's; its cap over it to 16
CAP_OVER = 0.25  # how far a post's brass cap stands out over the post all round
# the catwalk in an item frame (catwalk_framed): its deck face out, a stub of its railing along the deck's top edge -
# the rail a pixel proud, its posts' caps a pixel and a half - so the grating is what shows from any side of the frame:
# stood in three quarters, its railing went edge on from one side (a stick) and face on from the other (a window),
# and the grating showed from neither (the reviews, 2026-10-29). Turned so its deck's top faces the room and its north
# side (the railing's) is up, the frame turning a model half round; a size between a block's there (half, its grating's
# bars a blur) and a flat item's (whole, a grille filling the frame); moved out so its back, eight pixels behind its
# middle, stands just off the board (half a pixel thick): ItemFrameRenderer stands an item a pixel out from the wall at
# half size, turned half round, so out from the wall is -z here
FRAMED_RAIL_TOP, FRAMED_POST_TOP, FRAMED_CAP_TOP = 3, 3, 3.5
FRAMED_SCALE = 0.75
FRAMED_BACK = 0.6  # its back's distance from the wall, in the world's pixels
CATWALK_FRAMED_FIXED = {"rotation": [90, 0, 180], "translation": [0, 0, round(-2 * (FRAMED_BACK - (1 - 8 * FRAMED_SCALE / 2)), 3)],
                        "scale": [FRAMED_SCALE] * 3}
LEFT_OF = {"north": "west", "east": "north", "south": "east", "west": "south"}
RIGHT_OF = {"north": "east", "east": "south", "south": "west", "west": "north"}


def corner(one, other):
    """CatwalkBlock's post property at the corner of two sides: post_ne and the like."""
    north_south, east_west = (one, other) if one in ("north", "south") else (other, one)
    return f"post_{north_south[0]}{east_west[0]}"


def rail_pieces(x0, x1, ends=()):
    """The north rail's top rail, knee rail and toe board from x {@code x0} to {@code x1}, with end faces on {@code ends}
    (west, east); the faces' uvs read the rail texture where the whole length would, so the pieces join unseen."""
    R = "#rail"
    els = []
    for y0, y1, z0, z1, name, (r0, r1) in RAILS:
        depth = z1 - z0
        faces = {"north": {"texture": R, "uv": [16 - x1, r0, 16 - x0, r1]}, "south": {"texture": R, "uv": [x0, r0, x1, r1]},
                 "up": {"texture": R, "uv": [x0, 0, x1, depth]}}
        if name != "toe board":  # it stands on the frame, its underside never seen
            faces["down"] = {"texture": R, "uv": [x0, 10, x1, 10 + depth]}
        for end in ends:
            faces[end] = {"texture": R, "uv": [0, r0, depth, r1]}
        els.append({"from": [x0, y0, z0], "to": [x1, y1, z1], "name": name, "faces": faces})
    return els


def post(x0, top=POST_TOP, cap_top=16, over=CAP_OVER):
    """A post on the deck at x {@code x0}, 1.5 square, up to {@code top}, its sides the rail's lit and mid rows turned
    upright, and on its top to {@code cap_top} a brass cap {@code over} wider than it all round (as Nookworks caps its
    dark steel with brass): its sides and its top in mid brass, its underside the shade - the game lights the top over
    the sides; its top in the brass's highlight, every cap was a flat butter-yellow dot (the review, 2026-10-29)."""
    R = "#rail"
    side = {"texture": R, "uv": [0, 1, top - 2, 2.5], "rotation": 270}
    a, b = -over, 1.5 + over
    return [{"from": [x0, 2, 0], "to": [x0 + 1.5, top, 1.5], "name": "post", "faces": {
                **{d: dict(side) for d in SIDES}, "down": {"texture": R, "uv": [0, 10, 1.5, 11.5]}}},
            {"from": [x0 + a, top, a], "to": [x0 + b, cap_top, b], "name": "post cap", "faces": {
                **{d: {"texture": "#brass", "uv": [0, 2, b - a, 2 + cap_top - top]} for d in SIDES},
                "up": {"texture": "#brass", "uv": [0, 2, b - a, 2 + b - a]}, "down": {"texture": "#brass", "uv": [0, 5, b - a, 5 + b - a]}}}]


def framed_rail():
    """The framed catwalk's railing (catwalk_framed): a stub of its top rail along the deck's north edge between its end
    posts, standing a pixel off the deck, and its three posts cut down to stubs under their caps."""
    R = "#rail"
    rail = {"from": [1.5, 2, 0.25], "to": [14.5, FRAMED_RAIL_TOP, 1.25], "name": "top rail", "faces": {
        "north": {"texture": R, "uv": [1.5, 1, 14.5, 2]}, "south": {"texture": R, "uv": [1.5, 1, 14.5, 2]},
        "up": {"texture": R, "uv": [1.5, 0, 14.5, 1]}}}
    return [rail] + [el for x0 in (0, 7.25, 14.5) for el in post(x0, FRAMED_POST_TOP, FRAMED_CAP_TOP)]


def catwalk_deck_elements():
    F, G = "#frame", "#deck"

    def fr(uv, **kw):
        return {"texture": F, "uv": uv, **kw}

    return [
        {"from": [0, 0, 0], "to": [16, 2, 1], "name": "frame", "faces": {
            "north": fr([0, 0, 16, 2], cullface="north"), "south": fr([0, 1, 16, 3]), "up": fr([0, 0, 16, 1]),
            "down": fr([0, 15, 16, 16], cullface="down"), "east": fr([0, 0, 1, 2], cullface="east"),
            "west": fr([0, 0, 1, 2], cullface="west")}},
        {"from": [0, 0, 15], "to": [16, 2, 16], "name": "frame", "faces": {
            "south": fr([0, 0, 16, 2], cullface="south"), "north": fr([0, 1, 16, 3]), "up": fr([0, 0, 16, 1]),
            "down": fr([0, 15, 16, 16], cullface="down"), "east": fr([0, 0, 1, 2], cullface="east"),
            "west": fr([0, 0, 1, 2], cullface="west")}},
        {"from": [0, 0, 1], "to": [1, 2, 15], "name": "frame", "faces": {
            "west": fr([1, 0, 15, 2], cullface="west"), "east": fr([1, 1, 15, 3]), "up": fr([1, 0, 15, 1], rotation=90),
            "down": fr([1, 15, 15, 16], rotation=90, cullface="down")}},
        {"from": [15, 0, 1], "to": [16, 2, 15], "name": "frame", "faces": {
            "east": fr([1, 0, 15, 2], cullface="east"), "west": fr([1, 1, 15, 3]), "up": fr([1, 0, 15, 1], rotation=90),
            "down": fr([1, 15, 15, 16], rotation=90, cullface="down")}},
        {"from": [1, 0, 7], "to": [15, 1, 9], "name": "bearer", "faces": {
            "north": fr([1, 14, 15, 15]), "south": fr([1, 14, 15, 15]), "up": fr([1, 1, 15, 3]),
            "down": fr([1, 14, 15, 16], cullface="down")}},
        {"from": [1, 1, 1], "to": [15, 2, 15], "name": "grating", "faces": {
            "up": {"texture": G, "uv": [1, 1, 15, 15]}, "down": {"texture": G, "uv": [1, 1, 15, 15]}}},
    ]


def catwalk(g):
    """
    The catwalk: its deck, and a rail model for its north side turned to each railed side, with its ends and the corner
    posts as the sides beside it say (see the notes above). Its rails, posts and toe boards bare dark steel, the posts
    capped in brass (DECISIONS: steel decoration has no paint; in safety yellow they were the loudest thing about).
    """
    deck, frame, rail = f"{NS}:block/catwalk_deck", f"{NS}:block/catwalk_frame", f"{NS}:block/catwalk_rail"
    g.block_model("catwalk", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                              "textures": {"deck": deck, "frame": frame, "particle": frame}, "elements": catwalk_deck_elements()})
    rail_textures = {"rail": rail, "brass": BRASS, "particle": rail}
    g.block_model("catwalk_rail", {"parent": "minecraft:block/block", "textures": rail_textures,
                                   "elements": rail_pieces(1.5, 14.5) + post(7.25)})
    g.block_model("catwalk_rail_end_left", {"parent": "minecraft:block/block", "textures": rail_textures,
                                            "elements": rail_pieces(0, 1.5, ("west",))})
    g.block_model("catwalk_rail_end_right", {"parent": "minecraft:block/block", "textures": rail_textures,
                                             "elements": rail_pieces(14.5, 16, ("east",))})
    g.block_model("catwalk_post", {"parent": "minecraft:block/block", "textures": rail_textures, "elements": post(14.5)})
    parts = [{"apply": {"model": f"{NS}:block/catwalk"}}]
    for side, turn in (("north", {}), ("east", {"y": 90}), ("south", {"y": 180}), ("west", {"y": 270})):
        left, right = corner(side, LEFT_OF[side]), corner(side, RIGHT_OF[side])
        parts.append({"when": {side: "true"}, "apply": {"model": f"{NS}:block/catwalk_rail", **turn}})
        # a rail's end runs to the block's edge where the side beside it is open, unless a post stands there to end it
        parts.append({"when": {side: "true", LEFT_OF[side]: "false", left: "false"},
                      "apply": {"model": f"{NS}:block/catwalk_rail_end_left", **turn}})
        parts.append({"when": {side: "true", RIGHT_OF[side]: "false", right: "false"},
                      "apply": {"model": f"{NS}:block/catwalk_rail_end_right", **turn}})
    # the corner posts, where CatwalkBlock says (post_ne and the like); the model is the north-east one, turned
    for name, turn in (("post_ne", {}), ("post_se", {"y": 90}), ("post_sw", {"y": 180}), ("post_nw", {"y": 270})):
        parts.append({"when": {name: "true"}, "apply": {"model": f"{NS}:block/catwalk_post", **turn}})
    g.blockstate("catwalk", {"multipart": parts})
    # its item: the deck with a rail along its far side between end posts, a post at its middle, as a lone one stands
    # (its rail ending in the air at both ends read as floating bars). Held lifted as vanilla holds its carpets (or the
    # two-pixel deck sat under the screen's edge and only the rail showed), but turned so the rail runs across the far
    # side of the grating: as vanilla turns a carpet it ran away from the eye down the left edge, its posts and rails
    # seen end on, a yellow cross; in the inventory tipped a little more so the deck reads as a floor under the rail,
    # and lifted to sit in the middle of the slot. In an item frame it shows a model of its own (catwalk_framed, see
    # CATWALK_FRAMED_FIXED), its item definition choosing it there: this one laid top out stood its railing out of the
    # frame at the eye, a skewed ladder from under it, and stood in three quarters as in the inventory it was a stick
    # from one side and a window from the other (the reviews, 2026-10-29)
    textures = {"deck": deck, "frame": frame, "rail": rail, "brass": BRASS, "particle": frame}
    # its posts' caps as wide as the posts: standing out over them, each came out at the icon's size as a '+', a glint
    elements = catwalk_deck_elements() + rail_pieces(1.5, 14.5) + [el for x0 in (0, 7.25, 14.5) for el in post(x0, over=0)]
    g.write(g.ASSETS / "models/item/catwalk.json", {"parent": "minecraft:block/thin_block", "render_type": "minecraft:cutout",
                                                   "textures": textures, "elements": elements,
                                                   "display": {"gui": {"rotation": [35, 225, 0], "translation": [0, 2, 0],
                                                                       "scale": [0.625, 0.625, 0.625]},
                                                               "firstperson_righthand": {"rotation": [0, 315, 0], "translation": [0, 4.2, 0],
                                                                                         "scale": [0.4, 0.4, 0.4]}}})
    g.write(g.ASSETS / "models/item/catwalk_framed.json", {"parent": "minecraft:block/thin_block", "render_type": "minecraft:cutout",
                                                          "textures": textures, "elements": catwalk_deck_elements() + framed_rail(),
                                                          "display": {"fixed": CATWALK_FRAMED_FIXED}})
    # vanilla's own select on the display context (as its spyglass and trident choose their models)
    g.write(g.ASSETS / "items/catwalk.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": ["fixed"], "model": {"type": "minecraft:model", "model": f"{NS}:item/catwalk_framed"}}],
        "fallback": {"type": "minecraft:model", "model": f"{NS}:item/catwalk"}}})


def reinforced_chassis(g):
    """
    The Reinforced Machine Chassis: Nookworks' chassis' twelve bars (as its model lays them), in lighter rolled steel,
    and across each side an X of braces - two bars a pixel and a half square corner to corner, turned 45 degrees, the one
    set a quarter pixel behind the other where they cross - so at a glance it is not Nookworks' open black frame. The
    braces' ends lie inside the corner posts; their long faces read texture rows that are one colour all along.
    """
    T = "#all"
    els = []
    for x, z in ((0, 0), (0, 14), (14, 0), (14, 14)):
        out_x, out_z = ("west" if x == 0 else "east"), ("north" if z == 0 else "south")
        faces = {d: {"texture": T} for d in ("north", "south", "east", "west", "up", "down")}
        for d in (out_x, out_z, "up", "down"):
            faces[d]["cullface"] = d
        els.append({"from": [x, 0, z], "to": [x + 2, 16, z + 2], "name": "post", "faces": faces})
    for y, end in ((0, "down"), (14, "up")):
        for frm, to, along_x, out in (([2, y, 0], [14, y + 2, 2], True, "north"), ([2, y, 14], [14, y + 2, 16], True, "south"),
                                      ([0, y, 2], [2, y + 2, 14], False, "west"), ([14, y, 2], [16, y + 2, 14], False, "east")):
            sides = ("north", "south") if along_x else ("west", "east")
            faces = {d: {"texture": T} for d in sides + ("up", "down")}
            faces[out]["cullface"] = out
            faces[end]["cullface"] = end
            els.append({"from": frm, "to": to, "name": "rim", "faces": faces})
    face = {"texture": T, "uv": [2, 6, 14, 7.5]}
    for z0, origin_z in ((0, 1), (14, 15)):  # north and south sides: braces along x, turned about z
        for angle, inset in ((45, 0.25), (-45, 0.5)):
            edge = {"texture": T, "uv": [2, 9, 14, 11 - 2 * inset]}  # its depth: 1.5 or 1 pixel
            els.append({"from": [-1.9, 7.25, z0 + inset], "to": [17.9, 8.75, z0 + 2 - inset], "name": "brace",
                        "rotation": {"origin": [8, 8, origin_z], "axis": "z", "angle": angle},
                        "faces": {"north": dict(face), "south": dict(face), "up": dict(edge), "down": dict(edge)}})
    for x0, origin_x in ((0, 1), (14, 15)):  # west and east sides: braces along z, turned about x
        for angle, inset in ((45, 0.25), (-45, 0.5)):
            edge = {"texture": T, "uv": [2, 9, 14, 11 - 2 * inset], "rotation": 90}
            els.append({"from": [x0 + inset, 7.25, -1.9], "to": [x0 + 2 - inset, 8.75, 17.9], "name": "brace",
                        "rotation": {"origin": [origin_x, 8, 8], "axis": "x", "angle": angle},
                        "faces": {"west": dict(face), "east": dict(face), "up": dict(edge), "down": dict(edge)}})
    tex = f"{NS}:block/reinforced_machine_chassis"
    g.block_model("reinforced_machine_chassis", {"parent": "minecraft:block/block", "textures": {"all": tex, "particle": tex},
                                                 "elements": els})
    # set down as a block since 2026-11-08, as Nookworks' chassis is (the user: 「強化機械シャーシも置けたら嬉しい」): the same
    # open frame its item shows, one model whichever way it is set (its braces cross alike on every side)
    g.blockstate("reinforced_machine_chassis", {"variants": {"": {"model": f"{NS}:block/reinforced_machine_chassis"}}})
    g.item("reinforced_machine_chassis")


def tar_still_boil(g):
    """The tar boiling in the Tar Still's sight glass while it runs: its column (gen_tec_steel.py's still_front: column
    5, rows 6..11) laid over again, a hair out from the front panel as its lamp is, with the animated sheet of a bubble
    rising through it (still_boil). The glass's cold tar shows under it while it stands idle."""
    g.block_model("tar_still_boil", {"parent": "minecraft:block/block", "textures": {
        "boil": f"{NS}:block/tar_still_sight_boil", "particle": f"{NS}:block/tar_still_front"},
        "elements": [{"from": [5, 4, 15.05], "to": [6, 10, 15.05], "name": "sight glass", "faces": {
            "south": {"texture": "#boil", "uv": [5, 6, 6, 12]}}}]})


def liquids(g):
    """The liquids' blocks (their textures come from TecLiquids' fluid models: the block's model names only a particle),
    their buckets (the liquid laid over vanilla's bucket) and bottles (the liquid under vanilla's glass)."""
    for name in ("coal_tar", "creosote_oil", "benzene"):
        g.block_model(name, {"textures": {"particle": f"{NS}:block/{name}_still"}})
        g.blockstate(name, {"variants": {"": {"model": f"{NS}:block/{name}"}}})
        g.write(g.ASSETS / "models/item" / f"{name}_bucket.json", {"parent": "minecraft:item/generated", "textures": {
            "layer0": "minecraft:item/bucket", "layer1": f"{NS}:item/{name}_bucket_fill"}})
        g.item(f"{name}_bucket", f"{NS}:item/{name}_bucket")
        g.write(g.ASSETS / "models/item" / f"{name}_bottle.json", {"parent": "minecraft:item/generated", "textures": {
            "layer0": f"{NS}:item/{name}_bottle_fill", "layer1": "minecraft:item/glass_bottle"}})
        g.item(f"{name}_bottle", f"{NS}:item/{name}_bottle")


def liquid_cauldron(g):
    """The Liquid Cauldron (dev.nooktech.cauldron): vanilla's empty cauldron at every level - its liquid's surface is
    drawn over it by client.LiquidCauldronRenderer, in whichever liquid its block entity holds."""
    g.blockstate("liquid_cauldron", {"variants": {f"level={level}": {"model": "minecraft:block/cauldron"} for level in (1, 2, 3)}})


def quench(g):
    """Steel quenched (dev.nooktech.quench): the red-hot ingot glowing while hot, a Steel Ingot's look once cool
    (nooktech:still_hot, client.RedHotSteelLook), as Nookworks' red-hot Velarium Ingot; and the Brine Cauldron, vanilla's
    cauldron templates holding vanilla's water, tinted brine's grey-green (tint index 0), with what it quenched lying in
    it, its foot half in the brine, or on the bottom of a cauldron whose last brine is spent (BrineCauldronBlock.INGOT)."""
    g.write(g.ASSETS / "models/item/red_hot_steel_ingot.json", {"parent": "minecraft:item/generated",
                                                                "textures": {"layer0": f"{NS}:item/red_hot_steel_ingot"}})
    g.write(g.ASSETS / "items/red_hot_steel_ingot.json", {"model": {
        "type": "minecraft:condition", "property": f"{NS}:still_hot",
        "on_true": {"type": "minecraft:model", "model": f"{NS}:item/red_hot_steel_ingot"},
        "on_false": {"type": "minecraft:model", "model": f"{NS}:item/steel_ingot"}}})
    dry = "hardened_dry|plain_dry"
    states = []
    for level, suffix in ((1, "level1"), (2, "level2"), (3, "full")):
        name = f"brine_cauldron_{suffix}"
        g.block_model(name, {"parent": f"minecraft:block/template_cauldron_{suffix}", "render_type": "minecraft:translucent",
                             "textures": {"bottom": "minecraft:block/cauldron_bottom", "content": "minecraft:block/water_still",
                                          "inside": "minecraft:block/cauldron_inner", "particle": "minecraft:block/cauldron_side",
                                          "side": "minecraft:block/cauldron_side", "top": "minecraft:block/cauldron_top"}})
        # levels 2 and 3 are never dry; should a command make them so, the brine shows and the ingot lies under it
        states.append({"when": {"level": str(level), **({"ingot": "none|hardened|plain"} if level == 1 else {})},
                       "apply": {"model": f"{NS}:block/{name}"}})
    states.append({"when": {"level": "1", "ingot": dry}, "apply": {"model": "minecraft:block/cauldron"}})
    for kind in ("hardened", "plain"):
        for when, suffix, foot in (({"level": "1", "ingot": kind}, "level1", 8), ({"level": "2", "ingot": kind}, "level2", 11),
                                   ({"level": "3", "ingot": kind}, "full", 14), ({"ingot": f"{kind}_dry"}, "dry", 4)):
            name = f"quenched_steel_{kind}_{suffix}"
            g.block_model(name, quenched_ingot(f"{NS}:block/quenched_steel_{kind}", foot))
            states.append({"when": when, "apply": {"model": f"{NS}:block/{name}"}})
    g.blockstate("brine_cauldron", {"multipart": states})


def quenched_ingot(texture, y):
    """An ingot lying askew at y: a slab on a foot, their faces on one sheet (gen_tec_steel.QUENCHED_SHEET)."""
    def box(x0, y0, z0, x1, y1, z1, top, side, end, down):
        def face(uv):
            return {"uv": uv, "texture": "#ingot"}
        faces = {"up": face(top), "north": face(side), "south": face(side), "east": face(end), "west": face(end)}
        if down:
            faces["down"] = face(top)
        return {"from": [x0, y0, z0], "to": [x1, y1, z1], "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 22.5}, "faces": faces}
    return {"textures": {"ingot": texture, "particle": texture}, "elements": [
        box(4, y, 6, 12, y + 2, 10, [0, 3, 8, 7], [0, 8, 8, 10], [9, 8, 13, 10], True),
        box(4.5, y + 2, 6.5, 11.5, y + 3, 9.5, [0, 0, 7, 3], [0, 7, 7, 8], [8, 7, 11, 8], False)]}


def main(g):
    furnace(g, "coke_oven")
    furnace(g, "blast_furnace")
    powered(g, "sinter_machine", "steel_machine_side", "sinter_machine_top")
    powered(g, "lime_kiln", "steel_machine_side", "lime_kiln_top")
    converter(g)
    arc_electrodes(g)
    # the rig only with air over it (BrickFurnaceBlock.ArcFurnace.RIG): a Loading Arm, a hopper or a slab there would
    # stand through its rods
    powered(g, "arc_furnace", "steel_machine_side", "arc_furnace_top", extra="arc_furnace_electrodes", extra_when={"rig": "true"},
            more=(({"rig": "true", "running": "true"}, "arc_furnace_arc"),))
    arc_furnace_item(g)  # from the idle cabinet, before arc_glow lays the sill's glow on the lit one
    arc_glow(g)
    tar_still_boil(g)
    powered(g, "tar_still", "tar_still_side", "tar_still_top", lit=False, back="tar_still_back", extra="tar_still_boil",
            extra_when={"running": "true"})
    desulfurizer(g)
    g.block_model("steel_block", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/steel_block"}})
    g.blockstate("steel_block", {"variants": {"": {"model": f"{NS}:block/steel_block"}}})
    g.item("steel_block")
    h_beam(g)
    h_beam(g, "primed_h_beam")
    catwalk(g)
    liquids(g)
    liquid_cauldron(g)
    reinforced_chassis(g)
    for name in ("coke", "pig_iron", "slag", "steel_ingot", "steel_nugget", "iron_dust", "limestone_powder", "limestone_lump", "quicklime", "sinter",
                 "pitch", "slag_powder", "coke_breeze", "coal_dust", "iron_pellets", "briquette", "hardened_steel",
                 # the end-game parts (their textures: tools/textures/gen_tec_parts.py)
                 "steel_wire", "steel_balls", "bearing_races", "precision_bearing", "forged_rotor", "armature", "magnetic_tape",
                 # the Quarry's units and the wire (their textures: tools/textures/gen_tec_units.py)
                 "unplated_diamond_wire", "diamond_wire", "cutting_unit", "ore_dressing_unit"):
        g.flat_item(name)
    quench(g)
    tools(g)
    print("steelworks models written")

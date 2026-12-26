"""Blockstates, block and item models, and item definitions of Nook Technology.

The machines are Nookworks' framed cabinet (a panel box set a pixel in, posts and rims two pixels thick round it, as its
Electric Furnace's model is), each face its elevation (tools/textures/gen_tec.py), the front to the south as Nookworks'
are, turned by the facing. A machine that runs lights Nookworks' status lamp as an overlay that glows.

Run from the mod folder:  python tools/gen_models.py
"""
import json
import math
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
ASSETS = MOD / "src/main/resources/assets/nooktech"
NS = "nooktech"
LAMP_TEXTURE = "nookworks:block/machine_lamp"
GEARS = ("none", "gold", "diamond", "netherite", "velarium")
DIRS = ("north", "east", "south", "west", "up", "down")
# a model drawn facing north, turned to face each way
TURN_NORTH = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
# a machine drawn with its front to the south, turned as Nookworks' machines are
TURN_SOUTH = {"south": {}, "west": {"y": 90}, "north": {"y": 180}, "east": {"y": 270}}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def block_model(name, data):
    write(ASSETS / "models/block" / f"{name}.json", data)


def blockstate(name, data):
    write(ASSETS / "blockstates" / f"{name}.json", data)


def item(name, model=None):
    """The item's definition: its block's model, or a model of its own."""
    write(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": model or f"{NS}:block/{name}"}})


# the inventory shows a block from the north-east; our machines' fronts face south: turned half round, as the game turns
# them nowhere else, so the icon shows the front (the user, 2026-10-24: the Large Battery's icon showed its back)
GUI_FRONT = {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}
# and wherever else a machine's item is seen, its front too: held, as vanilla's furnace (orientable_with_bottom) is held
# with its north front to the player - ours turned half round again, and the left hand left to mirror the right, which it
# does only within one model - in an item frame and on a shelf, which both show a model's north (block/block's fixed and
# on_shelf), turned so the south front is to the room
FRONT_DISPLAY = {
    "gui": GUI_FRONT,
    "firstperson_righthand": {"rotation": [0, 315, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "on_shelf": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
}


def front_item(name, model):
    """The item of a machine whose front faces south: its block's model, its front shown in the inventory, in hand, in an
    item frame and on a shelf."""
    write(ASSETS / "models/item" / f"{name}.json", {"parent": model, "display": FRONT_DISPLAY})
    item(name, f"{NS}:item/{name}")


def flat_item(name, parent="minecraft:item/generated"):
    write(ASSETS / "models/item" / f"{name}.json", {"parent": parent, "textures": {"layer0": f"{NS}:item/{name}"}})
    item(name, f"{NS}:item/{name}")


def rod_item(name):
    """A rod held as vanilla's rods are (the stick, the blaze rod, Nookworks' Reinforced Rod): standing up out of the hand,
    not lying flat like a card."""
    flat_item(name, "minecraft:item/handheld")


def faces(tex, cull=None, **uvs):
    out = {}
    for d in DIRS:
        if d in uvs and uvs[d] is None:
            continue
        face = {"texture": tex}
        if d in uvs:
            face["uv"] = uvs[d]
        if cull and d in cull:
            face["cullface"] = d
        out[d] = face
    return out


# ---------------------------------------------------------------- the framed cabinet (Nookworks' machine model)

def cabinet_elements(top=True, bottom=True):
    """The panels and the frame round them; a half of a two-high cabinet leaves off the rims where the halves meet."""
    y0 = 1 if bottom else 0
    y1 = 15 if top else 16
    els = [{"from": [1, y0, 1], "to": [15, y1, 15], "name": "panels",
            "faces": {d: {"texture": f"#{d}"} for d in DIRS if (d != "up" or top) and (d != "down" or bottom)}}]
    posts = (((0, 0), "west", "north"), ((0, 14), "west", "south"), ((14, 0), "east", "north"), ((14, 14), "east", "south"))
    for (x, z), side_a, side_b in posts:
        f = {side_a: {"texture": f"#{side_a}", "cullface": side_a}, side_b: {"texture": f"#{side_b}", "cullface": side_b}}
        if top:
            f["up"] = {"texture": "#up", "cullface": "up"}
        if bottom:
            f["down"] = {"texture": "#down", "cullface": "down"}
        inner_x = "east" if x == 0 else "west"
        inner_z = "south" if z == 0 else "north"
        f[inner_x] = {"texture": f"#{side_b}", "uv": [14, 0, 16, 16] if (x == 0) == (z == 0) else [0, 0, 2, 16]}
        f[inner_z] = {"texture": f"#{side_a}", "uv": [0, 0, 2, 16] if (x == 0) == (z == 0) else [14, 0, 16, 16]}
        els.append({"from": [x, 0, z], "to": [x + 2, 16, z + 2], "name": "post", "faces": f})
    for y, end in ((14, "up"), (0, "down")):
        if (end == "up" and not top) or (end == "down" and not bottom):
            continue
        for frm, to, side, inward in (([2, y, 0], [14, y + 2, 2], "north", "south"), ([2, y, 14], [14, y + 2, 16], "south", "north"),
                                      ([0, y, 2], [2, y + 2, 14], "west", "east"), ([14, y, 2], [16, y + 2, 14], "east", "west")):
            f = {side: {"texture": f"#{side}", "cullface": side}, end: {"texture": f"#{end}", "cullface": end},
                 ("down" if end == "up" else "up"): {"texture": f"#{side}"}, inward: {"texture": f"#{end}"}}
            els.append({"from": frm, "to": to, "name": "rim", "faces": f})
    return els


def cabinet(name, front, side, top, bottom="nookworks:block/machine_bottom", back=None, top_rim=True, bottom_rim=True):
    """A framed cabinet; its breaking and running-over particles its side's dark steel, the body it is made of (as
    vanilla's enchanting table and lectern give their sides', not the decorated front's flecks of window and dial)."""
    block_model(name, {"parent": "minecraft:block/block", "textures": {
        "south": front, "north": back or side, "east": side, "west": side, "up": top, "down": bottom, "particle": side},
        "elements": cabinet_elements(top_rim, bottom_rim)})


def lamp_overlay(name, particle, x=11, row=13):
    """The status lamp, lit and glowing, over the front's dark one at pixel ({@code x}, {@code row})."""
    y = 15 - row
    block_model(name, {"parent": "minecraft:block/block", "textures": {"lamp": LAMP_TEXTURE, "particle": particle},
                       "elements": [{"from": [x, y, 15.05], "to": [x + 2, y + 1, 15.05], "name": "lamp", "light_emission": 15,
                                     "shade_direction_override": "up",
                                     "faces": {"south": {"texture": "#lamp", "uv": [0, 0, 2, 1]}}}]})


def machine(name, front, side, top, lit_front=None, states=True, back=None):
    """
    A machine block: its cabinet turned by its facing, the lamp lit while it runs (and a lit front, if it has one); its
    back its side's elevation, or {@code back}'s where the side has a round feature of its own - the same on the back
    stood level with the side's, the corner post between them, a pair of eyes from a back corner. A structure's
    controller has its blockstate from tools/gen_structures.py ({@code states} false): its models only here.
    """
    back = back and f"{NS}:block/{back}"
    cabinet(name, f"{NS}:block/{front}", f"{NS}:block/{side}", f"{NS}:block/{top}", back=back)
    lamp_overlay(f"{name}_lamp", f"{NS}:block/{front}")
    parts = []
    for facing, turn in TURN_SOUTH.items():
        if lit_front:
            parts.append({"when": {"facing": facing, "running": "false"}, "apply": {"model": f"{NS}:block/{name}", **turn}})
            parts.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/{name}_lit", **turn}})
        else:
            parts.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/{name}", **turn}})
        parts.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/{name}_lamp", **turn}})
    if lit_front:
        cabinet(f"{name}_lit", f"{NS}:block/{lit_front}", f"{NS}:block/{side}", f"{NS}:block/{top}", back=back)
    if states:
        blockstate(name, {"multipart": parts})
    front_item(name, f"{NS}:block/{name}")


# ---------------------------------------------------------------- the Long Hopper
# One item, three blocks (the user, 2026-10-25): set down a pipe, made an intake or an outlet by Nookworks' Wrench. The
# lead's look in play (2026-10-25): a collar at every block seam, all alike and bright, made a run a striped rod; the
# intake was a shallow tray on a stub; the outlet a dot of brass. Drawn now as Nookworks' pipes are, boxes only, the
# user's sketch (a funnel on top, a black pipe with green collars, into a machine's bottom): a straight run plain black
# iron, a cast fitting with a verdigris collar on each branch where it bends or branches, a capped bore where it ends;
# collars where the line meets its intake or outlet; a funnel stepping in from its rim to a band in its gear's metal and
# a neck; a spout widening to a brass-lipped mouth with a flap that swings back over it while items come through.

PIPE = f"{NS}:block/long_hopper_pipe"
COLLAR = f"{NS}:block/long_hopper_collar"
FITTING = f"{NS}:block/long_hopper_fitting"
BORE = f"{NS}:block/long_hopper_bore"
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}


def barrel(frm, to, along="z", cull=None, ends=True):
    """A length of pipe from {@code frm} to {@code to}, six across, its round shading across it whichever way it runs;
    its end faces only where an end shows ({@code ends}), else only its culled one."""
    x0, y0, z0 = frm
    x1, y1, z1 = to
    f = {}
    if along == "z":
        for d in ("east", "west"):
            f[d] = {"texture": "#pipe", "uv": [5, z0, 11, z1], "rotation": 90}
        for d in ("up", "down"):
            f[d] = {"texture": "#pipe", "uv": [5, z0, 11, z1]}
        end_faces = ("north", "south")
    else:  # along y
        for d in ("north", "south", "east", "west"):
            f[d] = {"texture": "#pipe", "uv": [5, 16 - y1, 11, 16 - y0]}
        end_faces = ("up", "down")
    for d in (end_faces if ends else [d for d in end_faces if d == cull]):
        f[d] = {"texture": "#pipe", "uv": [5, 5, 11, 11]}
        if cull == d:
            f[d]["cullface"] = d
    return {"from": list(frm), "to": list(to), "name": "barrel", "faces": f}


def collar_ring(z0, z1, cull=None, inset=(0, 0), top=None):
    """A verdigris collar eight across round the pipe, drawn on the north arm from z {@code z0} to {@code z1}; set in
    {@code inset} (across, up) a hair each side where collars on other axes meet it (FITTING_COLLARS); cut off at
    {@code top} where it runs in under a floor, its faces' pictures cut with it (not squeezed into what is left)."""
    dx, dy = inset
    y1 = 12 - dy if top is None else top
    cut = round(12 - y1, 4) if top is not None else 0  # how much of the picture's top is cut off
    band = [4, 6, 12, 6 + (z1 - z0)]
    # turned a quarter on the sides, the picture's u runs down the collar: its top the band's u0
    side = [4 + cut, 6, 12, 6 + (z1 - z0)]
    f = {"north": {"texture": "#collar", "uv": [4, 4 + cut, 12, 12]}, "south": {"texture": "#collar", "uv": [4, 4 + cut, 12, 12]},
         "east": {"texture": "#collar", "uv": side, "rotation": 90}, "west": {"texture": "#collar", "uv": side, "rotation": 90},
         "up": {"texture": "#collar", "uv": band}, "down": {"texture": "#collar", "uv": band}}
    if cull:
        f[cull]["cullface"] = cull
    return {"from": [4 + dx, 4 + dy, z0], "to": [12 - dx, y1, z1], "name": "collar", "faces": f}


# the collars round a fitting, by the axis of their branch: each axis's a hair smaller across than the last, as drawn on
# the north arm before it is turned - all one size, two collars meeting at a fitting's corner shared a sliver of face
# there and flickered (a z collar's sides are the x one's and the y one's top, the x one's ends the y one's sides)
FITTING_COLLARS = {"north": "", "south": "", "east": "x_", "west": "x_", "up": "y_", "down": "y_"}
FITTING_INSETS = {"": (0, 0), "x_": (0, 0.05), "y_": (0.1, 0.05)}


def pipe_models():
    textures = {"pipe": PIPE, "collar": COLLAR, "fitting": FITTING, "bore": BORE, "particle": PIPE}
    # each joined side's arm runs to the middle, so a straight run is two arms meeting, no core across them: a core's
    # faces lie across the run, and its shading across the arms' showed as a band at every block
    block_model("long_hopper_pipe_arm", {"parent": "minecraft:block/block", "textures": textures,
                                         "elements": [barrel((5, 5, 0), (11, 11, 8), cull="north", ends=False)]})
    # where it bends or branches: a cast fitting seven across over the core, a collar on each branch leaving it; its
    # faces the texture's columns and rows 4..10, whole texels (taken from 4.5, its drawn bevel showed as half-pixel
    # slivers round the face)
    block_model("long_hopper_pipe_fitting", {"parent": "minecraft:block/block", "textures": textures, "elements": [
        {"from": [4.5, 4.5, 4.5], "to": [11.5, 11.5, 11.5], "name": "fitting",
         "faces": faces("#fitting", **{d: [4, 4, 11, 11] for d in DIRS})}]})
    for axis, inset in FITTING_INSETS.items():
        block_model(f"long_hopper_pipe_{axis}collar", {"parent": "minecraft:block/block", "textures": textures,
                                                       "elements": [collar_ring(2.5, 4.5, inset=inset)]})
    # a fitting alone, joined to nothing: on each of its six faces a port plate, half a pixel proud and half a pixel in
    # from its edges, its face a collar's end round an open bore, its sides the fitting's black iron - a cross fitting
    # waiting for its line, its black edges and corners showing (the bare fitting read as a featureless black cube, the
    # first thing seen set down; a collar each way, eight across round a fitting seven across, met along all twelve edges
    # in a verdigris cage that read as a six-way junction). The plates never meet, so one serves every side
    port_side = {"texture": "#fitting", "uv": [0, 5, 0.5, 11]}
    block_model("long_hopper_pipe_port", {"parent": "minecraft:block/block", "textures": textures, "elements": [
        {"from": [5, 5, 4], "to": [11, 11, 4.5], "name": "port", "faces": {
            "north": {"texture": "#bore", "uv": [4, 4, 12, 12]}, "east": dict(port_side), "west": dict(port_side),
            "up": {**port_side, "rotation": 90}, "down": {**port_side, "rotation": 90}}}]})
    # where a run ends (joined only at its south): the pipe on from the middle to a collar capping it, the bore's face
    # to the north
    cap = collar_ring(3, 5)
    cap["faces"]["north"] = {"texture": "#bore", "uv": [4, 4, 12, 12]}
    block_model("long_hopper_pipe_end", {"parent": "minecraft:block/block", "textures": textures, "elements": [
        barrel((5, 5, 5), (11, 11, 8), ends=False), cap]})
    parts = []
    for d in DIRS:
        parts.append({"when": {d: "true"}, "apply": {"model": f"{NS}:block/long_hopper_pipe_arm", **TURN_NORTH[d]}})
    for mask in range(64):
        joined = [d for i, d in enumerate(DIRS) if mask >> i & 1]
        when = {d: "true" if d in joined else "false" for d in DIRS}
        if len(joined) == 2 and OPPOSITE[joined[0]] == joined[1]:
            continue  # a straight run: plain
        if len(joined) == 1:
            parts.append({"when": when, "apply": {"model": f"{NS}:block/long_hopper_pipe_end", **TURN_NORTH[OPPOSITE[joined[0]]]}})
            continue
        # none joined, or a bend, a branch: the fitting, a collar on each branch (alone, a port each way: a pipe set down
        # by itself is a fitting waiting for its line)
        parts.append({"when": when, "apply": {"model": f"{NS}:block/long_hopper_pipe_fitting"}})
        for d in joined or DIRS:
            collar = (FITTING_COLLARS[d] + "collar") if joined else "port"
            parts.append({"when": when, "apply": {"model": f"{NS}:block/long_hopper_pipe_{collar}", **TURN_NORTH[d]}})
    blockstate("long_hopper_pipe", {"multipart": parts})


# the intake's funnel, from its rim down: (inset from each side, bottom, top), as LongHopperIntakeBlock's shape has it -
# shallow, so its neck can bend out under it to a pipe at its side (the user, 2026-10-26: an L, not a T)
RIM = (0, 14.5, 16)
BOWL = (1, 11.5, 14.5)
FLOOR = (2, 11, 11.5)
BAND = (3.5, 9, 11)
NECK = (5, 0, 9)
# where it bends out: from the pipe's underside at a side up into the band, which clasps the bend
ELBOW = (5, 5, 9)


def ring(inset, y0, y1, wall, outer_tex, outer_rows, name):
    """A square ring {@code wall} thick, its outside {@code inset} in from the block's sides, from {@code y0} to {@code y1}."""
    lo, hi = inset, 16 - inset
    els = []
    for frm, to, outer in (([lo, y0, lo], [hi, y1, lo + wall], "north"), ([lo, y0, hi - wall], [hi, y1, hi], "south"),
                           ([lo, y0, lo + wall], [lo + wall, y1, hi - wall], "west"),
                           ([hi - wall, y0, lo + wall], [hi, y1, hi - wall], "east")):
        inner = OPPOSITE[outer]
        f = {inner: {"texture": "#inside", "uv": [0, 16 - y1, 16, 16 - y0]},
             "up": {"texture": "#top" if name == "rim" else "#body", "uv": [frm[0], frm[2], to[0], to[2]]},
             "down": {"texture": "#body", "uv": [frm[0], frm[2], to[0], to[2]]}}
        for d, (u0, u1) in (("north", (16 - to[0], 16 - frm[0])), ("south", (frm[0], to[0])),
                            ("west", (frm[2], to[2])), ("east", (16 - to[2], 16 - frm[2]))):
            if d not in f:
                f[d] = {"texture": outer_tex, "uv": [u0, outer_rows[0], u1, outer_rows[1]]}
                if name == "rim" and d == outer:
                    f[d]["cullface"] = d
        if name != "rim":
            del f["up"]  # under the rim's wall
        els.append({"from": frm, "to": to, "name": name, "faces": f})
    return els


def slab(inset, y0, y1, side_tex, rows, name, up=None, down=None):
    lo, hi = inset, 16 - inset
    f = {d: {"texture": side_tex, "uv": [lo, rows[0], hi, rows[1]]} for d in ("north", "east", "south", "west")}
    if up:
        f["up"] = {"texture": up, "uv": [lo, lo, hi, hi]}
    if down:
        f["down"] = {"texture": down, "uv": [lo, lo, hi, hi]}
    return {"from": [lo, y0, lo], "to": [hi, y1, hi], "name": name, "faces": f}


def intake_models():
    textures = {"pipe": PIPE, "collar": COLLAR, "bore": BORE, "rim": f"{NS}:block/long_hopper_intake_rim",
                "top": f"{NS}:block/long_hopper_intake_top", "inside": f"{NS}:block/long_hopper_intake_inside",
                "body": f"{NS}:block/long_hopper_intake_body", "floor": f"{NS}:block/long_hopper_intake_floor",
                "particle": "nookworks:block/black_iron"}  # its shaded iron: the near-black body broke into unseen bits (r21 review, D06-4)
    for gear in GEARS:
        els = ring(RIM[0], RIM[1], RIM[2], 2, "#rim", (0, 1.5), "rim")
        els += ring(BOWL[0], BOWL[1], BOWL[2], 1, "#body", (0, 3), "bowl")
        els.append(slab(FLOOR[0], FLOOR[1], FLOOR[2], "#body", (0, 0.5), "floor", up="#floor", down="#body"))
        els.append(slab(BAND[0], BAND[1], BAND[2], "#band", (0, 2), "band", down="#band"))
        block_model(f"long_hopper_intake_{gear}", {"parent": "minecraft:block/block",
                                                   "textures": {**textures, "band": f"{NS}:block/long_hopper_band_{gear}"},
                                                   "elements": els})
    # its neck: straight down to its bore at the block's bottom (joined below, or at no side), or ending where it bends
    # out to the pipes at its sides, its underside the bend's outer wall
    neck = barrel((5, NECK[1], 5), (11, NECK[2], 11), along="y", cull="down")
    neck["faces"]["down"]["texture"] = "#bore"
    neck["faces"]["down"]["uv"] = [5, 5, 11, 11]
    del neck["faces"]["up"]
    block_model("long_hopper_intake_neck", {"parent": "minecraft:block/block", "textures": textures, "elements": [neck]})
    elbow = barrel((5, ELBOW[1], 5), (11, ELBOW[2], 11), along="y")
    del elbow["faces"]["up"]
    block_model("long_hopper_intake_elbow", {"parent": "minecraft:block/block", "textures": textures, "elements": [elbow]})
    # a pipe beside it: a length of pipe to the neck, flush with the pipe beyond, its collar where it leaves the bend as a
    # pipe's fitting has one on each branch
    # (its collar a hair smaller up and down on the arms east and west, as a fitting's are: FITTING_COLLARS). Its collar
    # runs in under the bowl, so it stops a hair under the floor's top (up to 12, it came up through the floor as a green
    # bar beside the grate, seen down into an open intake) - the east and west arms' a hair lower again, as their sides are
    for axis, top in (("", round(FLOOR[2] - 0.05, 2)), ("x_", round(FLOOR[2] - 0.1, 2))):
        block_model(f"long_hopper_intake_{axis}arm", {"parent": "minecraft:block/block", "textures": textures, "elements": [
            barrel((5, 5, 0), (11, 11, 5), cull="north", ends=False), collar_ring(2.5, 4.5, inset=FITTING_INSETS[axis], top=top)]})
    neck_collar = collar_ring(0, 2, cull="north")
    block_model("long_hopper_intake_neck_collar", {"parent": "minecraft:block/block", "textures": textures, "elements": [neck_collar]})
    sides = ("north", "east", "south", "west")
    parts = [{"when": {"gear": g}, "apply": {"model": f"{NS}:block/long_hopper_intake_{g}"}} for g in GEARS]
    parts.append({"when": {"OR": [{"down": "true"}, {d: "false" for d in sides}]}, "apply": {"model": f"{NS}:block/long_hopper_intake_neck"}})
    parts.append({"when": {"OR": [{"down": "false", d: "true"} for d in sides]}, "apply": {"model": f"{NS}:block/long_hopper_intake_elbow"}})
    for d in sides:
        parts.append({"when": {d: "true"}, "apply": {"model": f"{NS}:block/long_hopper_intake_{FITTING_COLLARS[d]}arm", **TURN_NORTH[d]}})
    parts.append({"when": {"down": "true"}, "apply": {"model": f"{NS}:block/long_hopper_intake_neck_collar", **TURN_NORTH["down"]}})
    blockstate("long_hopper_intake", {"multipart": parts})


def outlet_models():
    """
    Drawn facing north: the spout flaring out in steps - the funnel's taper turned outward, so intake and outlet read as
    the line's two ends - to a brass lip round its mouth, shut by its flap (drawn still: a flap swung open while items came
    through flickered over a busy outlet, the user 2026-10-26). Its line comes in at its back - a collar at the block's
    face and the pipe to the spout - or, fed from a side, the same pipe from that side across to the spout's far wall, so
    the line bends into it.
    """
    def flare(lo, z0, z1, tex, name, rows, back):
        """A step {@code lo} in from the block's sides from z0 to z1, its four sides taking the texture's rows from
        {@code rows[0]} at its back (z1) to {@code rows[1]} at its front, each side turned so they agree."""
        hi = 16 - lo
        side = {"texture": tex, "uv": [0, rows[0], hi - lo, rows[1]]}
        return {"from": [lo, lo, z0], "to": [hi, hi, z1], "name": name, "faces": {
            "south": {"texture": tex, "uv": back},
            "east": {**side, "rotation": 270}, "west": {**side, "rotation": 90}, "up": {**side, "rotation": 180}, "down": dict(side)}}

    def step(lo, z0, z1, name):
        """A step of the spout: lit along its back edge, where it turns in to the step behind, into shadow toward the
        one before; its back a ring round its own middle (the spout texture's rings, round (11, 11))."""
        return flare(lo, z0, z1, "#steel", name, (0, z1 - z0), [lo + 3, lo + 3, 19 - lo, 19 - lo])

    lip = flare(2, 0, 2, "#lip", "lip", (2, 0), [2, 2, 14, 14])  # lit at the mouth, shaded behind
    lip["faces"]["north"] = {"texture": "#mouth", "uv": [2, 2, 14, 14], "cullface": "north"}
    textures = {"pipe": PIPE, "collar": COLLAR, "steel": f"{NS}:block/long_hopper_spout", "lip": f"{NS}:block/long_hopper_outlet",
                "mouth": f"{NS}:block/long_hopper_outlet_flap", "particle": FITTING}
    block_model("long_hopper_outlet", {"parent": "minecraft:block/block", "textures": textures,
                                       "elements": [step(4, 7, 10, "neck"), step(3, 2, 7, "flare"), lip]})
    # its line's arm, drawn on the north: from its back, to the spout; from a side, across to the pipe's far wall
    block_model("long_hopper_outlet_back", {"parent": "minecraft:block/block", "textures": textures, "elements": [
        collar_ring(0, 2, cull="north"), barrel((5, 5, 2), (11, 11, 6), ends=False)]})
    far = barrel((5, 5, 2), (11, 11, 11), ends=False)
    far["faces"]["south"] = {"texture": "#pipe", "uv": [5, 5, 11, 11]}
    block_model("long_hopper_outlet_side", {"parent": "minecraft:block/block", "textures": textures, "elements": [
        collar_ring(0, 2, cull="north"), far]})
    parts = []
    for facing in DIRS:
        parts.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/long_hopper_outlet", **TURN_NORTH[facing]}})
        # fed at its back (LongHopperOutletBlock.Feed.BACK whichever way it faces, or its back named)
        parts.append({"when": {"facing": facing, "feed": "back|" + OPPOSITE[facing]},
                      "apply": {"model": f"{NS}:block/long_hopper_outlet_back", **TURN_NORTH[OPPOSITE[facing]]}})
    for feed in DIRS:
        across = "|".join(d for d in DIRS if d not in (feed, OPPOSITE[feed]))
        parts.append({"when": {"feed": feed, "facing": across}, "apply": {"model": f"{NS}:block/long_hopper_outlet_side", **TURN_NORTH[feed]}})
    blockstate("long_hopper_outlet", {"multipart": parts})


# the Long Hopper's item: its funnel with a pipe run out of its side past the block - drawn smaller wherever it is seen
# and set back so the whole sits in the middle. In the hand, low in the corner as a block is held, the bowl tipped
# toward the eye and the pipe running back toward the middle of the screen, all of it in view (the user, 2026-10-31:
# lifted to show more than its rim, it floated large in the middle of the right side); the left hand takes the same
# numbers, which the game mirrors
# held in first person as a block is, low at the right, its funnel toward the player and its pipe going away behind it:
# drawn small and turned so its pipe lay along the bottom of the screen, it floated mid-view (the user, 2026-11-05:
# 「浮いて見える」)
LONG_HOPPER_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [-1.5, -0.5, 0], "scale": [0.5, 0.5, 0.5]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
    "fixed": {"rotation": [0, 90, 0], "translation": [2, 0, 0], "scale": [0.42, 0.42, 0.42]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_righthand": {"rotation": [0, 225, 0], "translation": [1.5, 0.3, 0], "scale": [0.34, 0.34, 0.34]},
    "firstperson_lefthand": {"rotation": [0, 45, 0], "translation": [1.5, 0.3, 0], "scale": [0.34, 0.34, 0.34]},
    "on_shelf": {"rotation": [0, 270, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
}


def long_hopper():
    pipe_models()
    intake_models()
    outlet_models()
    # the one item: the user's sketch - its funnel, and out of its side a length of its pipe to a capped end - so it
    # reads as a hopper whose pipe goes on, whichever of the three it is set down to be. The pipe runs out past the
    # block, north, toward the inventory's front right; the whole drawn smaller and set back to the middle
    intake = read_block_model("long_hopper_intake_none")
    arm = read_block_model("long_hopper_intake_arm")
    elbow = read_block_model("long_hopper_intake_elbow")
    end = collar_ring(-11, -9)
    end["faces"]["north"] = {"texture": "#bore", "uv": [4, 4, 12, 12]}
    pipe = barrel((5, 5, -9), (11, 11, 0), ends=False)
    for face in pipe["faces"].values():
        face["uv"] = [5, 0, 11, 9]  # past the block's edge: its place would take it off the sheet
    write(ASSETS / "models/item/long_hopper.json", {"parent": "minecraft:block/block", "textures": intake["textures"],
                                                    "elements": intake["elements"] + elbow["elements"] + turned(arm["elements"] + [pipe, end], "north"),
                                                    "display": LONG_HOPPER_DISPLAY})
    item("long_hopper", f"{NS}:item/long_hopper")


# ---------------------------------------------------------------- batteries

# a battery's faces but its front (its gauge), as dev.nooktech.power.BatteryBlock.Side names them - its own, not north or
# east, so its settings turn with it - and the way each looks when its front looks each way (seen from in front, the
# left is the front's clockwise turn)
BATTERY_SIDES = ("back", "left", "right", "top", "bottom")
FACE_MODES = ("input", "output", "off")
CLOCKWISE = {"north": "east", "east": "south", "south": "west", "west": "north"}
# how many segments of its gauge a battery shows, none to full (dev.nooktech.power.BatteryBlock.CHARGE)
CHARGES = range(7)


def side_toward(side, facing):
    return {"back": CLOCKWISE[CLOCKWISE[facing]], "left": CLOCKWISE[facing], "right": CLOCKWISE[CLOCKWISE[CLOCKWISE[facing]]],
            "top": "up", "bottom": "down"}[side]


# where a terminal flange's plain edge strips lie on its sheet (gen_tec.py's terminal): the top and bottom edges' rows,
# the left and right edges' columns, each a pixel wide
TERMINAL_EDGES = {"up": 12, "down": 13, "west": 12, "east": 13}


def terminal_part(texture, name, a, b, z0, z1, dy=0, cull=False, plain_edges=False):
    """One part of a terminal on a north face (a battery's, the Power Meter's): columns and rows a..b of its sheet, from
    z0 out to z1, {@code dy} up; its sides show its edge on the sheet - with {@code plain_edges} the sheet's plain edge
    strips instead (TERMINAL_EDGES), the face's border and the studs on it left on the face."""
    depth = z1 - z0
    north = {"texture": texture, "uv": [a, a, b, b]}
    if cull:
        north["cullface"] = "north"
    if plain_edges:
        e = TERMINAL_EDGES
        sides = {"east": [e["east"], a, e["east"] + depth, b], "west": [e["west"], a, e["west"] + depth, b],
                 "up": [a, e["up"], b, e["up"] + depth], "down": [a, e["down"], b, e["down"] + depth]}
    else:
        sides = {"east": [b - 1, a, b - 1 + depth, b], "west": [a, a, a + depth, b], "up": [a, a, b, a + depth],
                 "down": [a, b - depth, b, b]}
    return {"from": [a, a + dy, z0], "to": [b, b + dy, z1], "name": name, "faces": {
        "north": north} | {d: {"texture": texture, "uv": uv} for d, uv in sides.items()}}


def battery_terminal(mode, dy=0):
    """
    A battery face's terminal, drawn on the north face (tools/textures/gen_tec.py's terminal): a dark steel flange on
    the panel (z 1, inside the frame's rims), an insulating collar on it, and through that - while the face takes or
    gives power - a copper post, flush with the frame and no further, so a cable's plug meets it at the block's face;
    {@code dy} up from the face's middle. Each part's sides show its edge on the sheet. A face set off has the flange
    alone, a blanking plate.
    """
    part = lambda name, a, b, z0, z1, cull=False: terminal_part("#terminal", name, a, b, z0, z1, dy, cull)
    elements = [part("flange", 5, 11, 0.5, 1)]
    if mode != "off":  # a face set off has the flange alone, a blanking plate
        elements += [part("collar", 6, 10, 0.25, 0.5), part("post", 7, 9, 0, 0.25, cull=True)]
    return {"parent": "minecraft:block/block", "textures": {"terminal": f"{NS}:block/battery_terminal_{mode}", "particle": "#terminal"},
            "elements": elements}


def terminals(prefix_when=None, sides=BATTERY_SIDES, tall=()):
    """The terminals on a battery's faces, each as its face is set - a blue collar taking in, an amber one giving out, a
    plain cap off - where a side face is by the way the front faces, the top and bottom whichever way, each in the middle
    of its block's face, where a cable meets it; on the {@code tall} sides on the seam of two blocks (none since
    2026-11-08: the Large Battery's side terminals stood there, where no cable could meet one)."""
    parts = []
    for side in sides:
        facings = ("north", "east", "south", "west") if side not in ("top", "bottom") else (None,)
        for facing in facings:
            for mode in FACE_MODES:
                when = ({"facing": facing} if facing else {}) | {f"{side}_face": mode}
                if prefix_when:
                    when = {**prefix_when, **when}
                d = side_toward(side, facing or "north")
                model = f"{NS}:block/battery_terminal_{mode}" + ("_tall" if side in tall else "")
                parts.append({"when": when, "apply": {"model": model, **TURN_NORTH[d]}})
    return parts


# a model's parts turned as a blockstate's x and y turn it, a quarter at a time about the block's middle: where each point
# and face goes, and how far a face's texture turns in its own plane
def _turn_y(p):
    return [16 - p[2], p[1], p[0]]


def _turn_up(p):
    return [p[0], 16 - p[2], p[1]]


# (a north face tipped up, and a down face round to the north, come over half turned: a face's texture runs from its
# top left as seen from outside it, and tipping one over the block's edge brings its top left to the far corner)
TURNS = {
    "north": (),
    "east": ((_turn_y, {"north": "east", "east": "south", "south": "west", "west": "north"}, {"up": 90, "down": 270}),),
    "up": ((_turn_up, {"north": "up", "up": "south", "south": "down", "down": "north"},
            {"east": 270, "west": 90, "north": 180, "down": 180}),),
}
TURNS["south"] = TURNS["east"] * 2
TURNS["west"] = TURNS["east"] * 3
TURNS["down"] = TURNS["up"] * 3


def turned(elements, toward, lift=0):
    """{@code elements} drawn facing north, turned to face {@code toward} and lifted {@code lift} pixels: baked into one
    model as a blockstate's x and y would turn them (an item has no blockstate to turn its parts)."""
    out = []
    for e in elements:
        e = json.loads(json.dumps(e))
        for move, faces_to, spin in TURNS[toward]:
            a, b = move(e["from"]), move(e["to"])
            e["from"] = [min(a[i], b[i]) for i in range(3)]
            e["to"] = [max(a[i], b[i]) for i in range(3)]
            faces = {}
            for face, data in e["faces"].items():
                if face in spin:
                    data["rotation"] = (data.get("rotation", 0) + spin[face]) % 360
                faces[faces_to.get(face, face)] = data
            e["faces"] = faces
        for data in e["faces"].values():
            data.pop("cullface", None)
            if not data.get("rotation", 1):
                data.pop("rotation")
        out.append(lifted(e, lift))
    return out


def default_uv(face, frm, to):
    """The UV the game gives a face that names none (its FaceBakery#defaultFaceUV): taken from where the face lies."""
    return {"down": [frm[0], 16 - to[2], to[0], 16 - frm[2]], "up": [frm[0], frm[2], to[0], to[2]],
            "north": [16 - to[0], 16 - to[1], 16 - frm[0], 16 - frm[1]], "south": [frm[0], 16 - to[1], to[0], 16 - frm[1]],
            "west": [frm[2], 16 - to[1], to[2], 16 - frm[1]], "east": [16 - to[2], 16 - to[1], 16 - frm[2], 16 - frm[1]]}[face]


def lifted(element, lift):
    """{@code element} lifted {@code lift} pixels, each face keeping the UV it had where it was: the game would take a
    face's UV from its new place, off its texture above a block's height."""
    element = json.loads(json.dumps(element))
    for face, data in element["faces"].items():
        data.setdefault("uv", default_uv(face, element["from"], element["to"]))
    element["from"][1] += lift
    element["to"][1] += lift
    return element


def with_terminals(name, textures, elements, faces, display):
    """
    An item model: a battery's {@code elements} with a terminal on each of {@code faces} ((toward, mode, lift, tall), as
    a battery set down facing south has them - its back giving out, the rest taking in), shown front-on as the
    machines' items are ({@code display}). Its item is the battery as it stands set down, terminals and all.
    """
    textures = dict(textures)
    elements = [json.loads(json.dumps(e)) for e in elements]
    for e in elements:
        for data in e["faces"].values():
            data.pop("cullface", None)
    for toward, mode, lift, tall in faces:
        textures[f"terminal_{mode}"] = f"{NS}:block/battery_terminal_{mode}"
        terminal = battery_terminal(mode, 8 if tall else 0)["elements"]
        for e in terminal:
            for data in e["faces"].values():
                data["texture"] = f"#terminal_{mode}"
        elements += turned(terminal, toward, lift)
    write(ASSETS / "models/item" / f"{name}.json", {"parent": "minecraft:block/block", "textures": textures, "elements": elements,
                                                    "display": display})


def charge_item(name):
    """
    The item of a battery whose gauge follows its charge: a range dispatch on the add-on's charge property
    (dev.nooktech.client.BatteryCharge: the segments the battery would show set down, from the charge its item keeps)
    over a model for each, so a battery fresh from the bench shows an empty gauge and a charged one its charge.
    """
    entries = [{"threshold": c, "model": {"type": "minecraft:model", "model": f"{NS}:item/{name}_{c}"}} for c in CHARGES]
    write(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:range_dispatch", "property": f"{NS}:charge",
                                                       "entries": entries, "fallback": entries[0]["model"]}})


def read_block_model(name):
    return json.loads((ASSETS / "models/block" / f"{name}.json").read_text(encoding="utf-8"))


def foot_rim_from_back(name):
    """
    A battery cabinet's front foot rim, its face and the ledge it stands proud with, drawn from its back's elevation,
    whose foot rows (14..15) are its front's pixel for pixel: from the front's own, the game's smaller mipmaps took in
    the gauge's lowest lit segment just over the foot (row 13), and a dotted line of its green ran along the ledge.
    """
    model = read_block_model(name)
    for e in model["elements"]:
        if e["name"] == "rim" and e["from"] == [2, 0, 14]:
            for face in ("south", "up"):
                e["faces"][face]["texture"] = "#north"
    block_model(name, model)


def batteries():
    for mode in FACE_MODES:
        block_model(f"battery_terminal_{mode}", battery_terminal(mode))
        stale = ASSETS / "models/block" / f"battery_terminal_{mode}_tall.json"  # the seam's terminal, before 2026-11-08
        if stale.exists():
            stale.unlink()
    side, top = f"{NS}:block/battery_side", f"{NS}:block/battery_top"
    parts = []
    for charge in CHARGES:
        cabinet(f"battery_{charge}", f"{NS}:block/battery_front_{charge}", side, top)
        foot_rim_from_back(f"battery_{charge}")
        if charge:
            gauge_glow(f"battery_glow_{charge}", f"{NS}:block/battery_glow_{charge}")
        for facing, turn in TURN_SOUTH.items():
            parts.append({"when": {"facing": facing, "charge": str(charge)}, "apply": {"model": f"{NS}:block/battery_{charge}", **turn}})
            if charge:
                parts.append({"when": {"facing": facing, "charge": str(charge)}, "apply": {"model": f"{NS}:block/battery_glow_{charge}", **turn}})
        model = read_block_model(f"battery_{charge}")
        with_terminals(f"battery_{charge}", model["textures"], model["elements"],
                       (("north", "output", 0, False), ("west", "input", 0, False), ("east", "input", 0, False),
                        ("up", "input", 0, False), ("down", "input", 0, False)), FRONT_DISPLAY)
    blockstate("battery", {"multipart": parts + terminals()})
    charge_item("battery")

    # the Large Battery: one cabinet two blocks high, one gauge up its front, each half its slice of the whole
    # (tools/textures/gen_tec.py draws its faces whole and cuts them); a terminal in the middle of every block face that
    # takes or gives power, as the one-block Battery's - two up each side, one on each half, its top's on the upper half
    # and its foot's on the lower - so an Energy Cable beside either half meets one where it meets the face's middle (the
    # user, 2026-11-08: 「大型蓄電池の入出力用端子と思われる突起が、ど真ん中にあるせいで、見た目的に、電気ケーブルと絶対に
    # 繋がらない」: one a side on the seam of its blocks, a cable met neither)
    parts = []
    for charge in CHARGES:
        cabinet(f"large_battery_lower_{charge}", f"{NS}:block/large_battery_front_lower_{charge}", f"{NS}:block/large_battery_side_lower",
                top, top_rim=False)
        foot_rim_from_back(f"large_battery_lower_{charge}")
        cabinet(f"large_battery_upper_{charge}", f"{NS}:block/large_battery_front_upper_{charge}", f"{NS}:block/large_battery_side_upper",
                top, bottom_rim=False)
        # a half glows only where a lit segment reaches it (the upper's from the fourth segment up)
        lit = [h for h in ("lower", "upper") if (ASSETS / f"textures/block/large_battery_glow_{h}_{charge}.png").exists()]
        for half in lit:
            gauge_glow(f"large_battery_glow_{half}_{charge}", f"{NS}:block/large_battery_glow_{half}_{charge}",
                       *((1, 16) if half == "lower" else (0, 15)))
        for facing, turn in TURN_SOUTH.items():
            for half in ("lower", "upper"):
                parts.append({"when": {"facing": facing, "charge": str(charge), "half": half},
                              "apply": {"model": f"{NS}:block/large_battery_{half}_{charge}", **turn}})
                if half in lit:
                    parts.append({"when": {"facing": facing, "charge": str(charge), "half": half},
                                  "apply": {"model": f"{NS}:block/large_battery_glow_{half}_{charge}", **turn}})
        large_battery_item(charge)
    parts += terminals({"half": "lower"}, ("back", "left", "right", "bottom"))
    parts += terminals({"half": "upper"}, ("back", "left", "right", "top"))
    blockstate("large_battery", {"multipart": parts})
    charge_item("large_battery")


# the Large Battery's item, two blocks shrunk to fit a slot as Nookworks' Recycler's item is (its gui and ground display
# copied); its front shown wherever it is seen, as the one-block machines' (FRONT_DISPLAY), held up in first person a
# little bigger so the tall cabinet is not half off the screen's foot
LARGE_BATTERY_DISPLAY = {
    "gui": {"rotation": [30, 45, 0], "translation": [0, -3.2, 0], "scale": [0.4, 0.4, 0.4]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 1, 0], "scale": [0.2, 0.2, 0.2]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, -4, 0], "scale": [0.4, 0.4, 0.4]},
    "on_shelf": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 0.5, 1.5], "scale": [0.22, 0.22, 0.22]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 0.5, 1.5], "scale": [0.22, 0.22, 0.22]},
    # held lower: lifted, the two-block cabinet stood as a tall panel past the crosshair (r21 review, L-fp30-4)
    "firstperson_righthand": {"rotation": [0, 315, 0], "translation": [0, -2, 0], "scale": [0.28, 0.28, 0.28]},
    "firstperson_lefthand": {"rotation": [0, 315, 0], "translation": [0, -2, 0], "scale": [0.28, 0.28, 0.28]},
}


def large_battery_item(charge):
    """The Large Battery's item showing {@code charge}: both halves stacked into one model, with the terminals it is set
    down with (the lower half alone read as a stray cabinet)."""
    lower, upper = read_block_model(f"large_battery_lower_{charge}"), read_block_model(f"large_battery_upper_{charge}")
    textures = dict(lower["textures"])
    elements = [json.loads(json.dumps(e)) for e in lower["elements"]]
    for key, value in upper["textures"].items():
        textures["u_" + key] = value
    for e in upper["elements"]:
        e = lifted(e, 16)
        for face in e["faces"].values():
            face["texture"] = "#u_" + face["texture"][1:]
        elements.append(e)
    with_terminals(f"large_battery_{charge}", textures, elements,
                   tuple((toward, mode, lift, False) for toward, mode in (("north", "output"), ("west", "input"), ("east", "input"))
                         for lift in (0, 16)) + (("up", "input", 16, False), ("down", "input", 0, False)), LARGE_BATTERY_DISPLAY)


def fishing_machine():
    """
    The Fishing Machine: Nookworks' cabinet, its front to whoever set it down as every machine's; a brass socket on its
    lid at the back edge, and in it - while a rod is fitted (ROD), so an empty or worn-out one shows from outside - the
    rod, leaning out over the water behind it, its line down from the tip to the water's top with the bobber floating on
    it, or hanging short where there is no water; the lamp lit while it fishes. Drawn facing south, the rod to the north.
    """
    machine("fishing_machine", "fishing_machine_front", "fishing_machine_side", "fishing_machine_top", back="fishing_machine_back")
    model = json.loads((ASSETS / "models/block/fishing_machine.json").read_text(encoding="utf-8"))
    model["textures"]["socket"] = "nookworks:block/brass_fitting"
    model["textures"]["hole"] = "nookworks:block/black_iron"
    model["textures"]["spool"] = f"{NS}:block/fishing_machine_spool"
    sp = lambda u0, v0, u1, v1: {"texture": "#spool", "uv": [u0, v0, u1, v1]}
    # the socket stands on the lid just inside the back rim, a pixel and a half over it; its bore dark. Beside it the
    # spool of spare line, lying on its axis, as high - a dark steel flange at either end, the line wound on the drum
    # between them, set in from their rims, so it has a reel's shape from any side (one box of line read as a pale cube):
    # the lid has a reel's shape before a rod is fitted (its recipe has none), and the item shows it
    flange = lambda x0: {"from": [x0, 15, 2.5], "to": [x0 + 1, 17.5, 5.5], "name": "spool flange", "faces": {
        "north": sp(7, 0, 8, 2.5), "south": sp(7, 0, 8, 2.5), "up": sp(8, 0, 9, 3), "east": sp(4, 0, 7, 2.5), "west": sp(4, 0, 7, 2.5)}}
    model["elements"] += [
        {"from": [6.5, 15, 2], "to": [9.5, 17.5, 5], "name": "rod socket",
         "faces": {d: {"texture": "#socket", "uv": [0, 5, 3, 7.5] if d not in ("up", "down") else [0, 0, 3, 3]}
                   for d in ("north", "south", "east", "west", "up")}},
        {"from": [7.5, 17.55, 3], "to": [8.5, 17.55, 4], "name": "socket bore",
         "faces": {"up": {"texture": "#hole", "uv": [0, 0, 1, 1]}}},
        flange(10), flange(12),
        {"from": [11, 15, 3], "to": [12, 17, 5], "name": "line spool", "faces": {
            "north": sp(0, 0, 1, 2), "south": sp(0, 0, 1, 2), "up": sp(2, 0, 3, 2)}},
    ]
    (ASSETS / "models/block/fishing_machine.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8", newline="\n")
    # the rod: out of the socket's bore, leaning back over the water at 45 degrees; its tip 9.9 px past the back face
    # (z -6.4), 26.9 px up, where the line hangs from
    pole = {d: {"texture": "#rod", "uv": [0, 0, 1, 16]} for d in ("north", "south", "east", "west")}
    pole["up"] = {"texture": "#rod", "uv": [0, 0, 1, 1]}
    block_model("fishing_machine_rod", {"textures": {"rod": f"{NS}:block/fishing_rod_pole", "particle": f"{NS}:block/fishing_rod_pole"},
        "elements": [{"from": [7.5, 15, 3], "to": [8.5, 31, 4], "name": "rod", "faces": pole,
                      "rotation": {"origin": [8, 17, 3.5], "axis": "x", "angle": -45}}]})
    # its line, as long as it hangs, the bobber at its end: short over no water, the bobber dangling; else down to a water
    # source's top (14.2 px up its block) at the machine's level or the one below, the bobber floating half in it, over
    # the near edge of the pool that its open water takes in
    textures = {"line": f"{NS}:block/fishing_line", "bobber": f"{NS}:block/fishing_bobber", "particle": f"{NS}:block/fishing_line"}
    for line, water in ((0, None), (1, 14.2), (2, 14.2 - 16)):
        # with no water the bobber dangles eight pixels under the tip, clear of whatever stands behind (a bank, a wall)
        bottom = 17 if water is None else water - 1
        block_model(f"fishing_machine_line_{line}", {"textures": textures, "elements": [
            {"from": [7.9, bottom + 2, -6.5], "to": [8.1, 26.6, -6.3], "name": "line",
             "faces": {d: {"texture": "#line", "uv": [0, 0, 0.2, 16]} for d in ("north", "south", "east", "west")}},
            {"from": [7, bottom, -7.4], "to": [9, bottom + 2, -5.4], "name": "bobber",
             "faces": {**{d: {"texture": "#bobber", "uv": [0, 6, 2, 10]} for d in ("north", "south", "east", "west")},
                       "up": {"texture": "#bobber", "uv": [0, 0, 2, 2]}, "down": {"texture": "#bobber", "uv": [0, 14, 2, 16]}}}]})
    state = json.loads((ASSETS / "blockstates/fishing_machine.json").read_text(encoding="utf-8"))
    for facing, turn in TURN_SOUTH.items():
        state["multipart"].append({"when": {"facing": facing, "rod": "true"}, "apply": {"model": f"{NS}:block/fishing_machine_rod", **turn}})
        for line in range(3):
            state["multipart"].append({"when": {"facing": facing, "rod": "true", "line": str(line)},
                                       "apply": {"model": f"{NS}:block/fishing_machine_line_{line}", **turn}})
    blockstate("fishing_machine", state)


SLOPE_LENGTH = 16 * 2 ** 0.5  # a block along and a block up
BELT_TOP = 10   # the belt's top (ConveyorBeltBlock.HEIGHT): what rides it rides there
BELT_LOW = 6    # the belt's underside, the return run: the belt is as deep as its drums, their axle at a shaft's height
RAIL_TOP = 12   # its rails' top, standing two pixels proud of it
RAIL_LOW = 6    # the rails' foot: a channel six high, the frame standing on legs under it
AXLE = 8        # the drums' axle: a Motor's shaft height, so a shaft meets a belt's drive square on


def default_face_uv(face, frm, to):
    """The uv the game gives a face that names none: the face's own place on the block."""
    x0, y0, z0 = frm
    x1, y1, z1 = to
    return {"up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0], "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0],
            "south": [x0, 16 - y1, x1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0],
            "west": [z0, 16 - y1, z1, 16 - y0]}[face]


def mirrored_x(elements):
    """{@code elements} mirrored east for west: each face's picture flipped with it, so a part drawn for the right
    side stands on the left as its mirror image (a turned face, a rail's top along x, keeps its picture: it is the
    same either way)."""
    out = []
    for el in elements:
        el = json.loads(json.dumps(el))
        (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
        faces = {}
        for name, face in el["faces"].items():
            if name in ("east", "west"):
                name = "west" if name == "east" else "east"
                if "cullface" in face:
                    face["cullface"] = name
            elif "rotation" not in face:
                u0, v0, u1, v1 = face.get("uv") or default_face_uv(name, (x0, y0, z0), (x1, y1, z1))
                face["uv"] = [u1, v0, u0, v1]
            faces[name] = face
        el["from"], el["to"], el["faces"] = [16 - x1, y0, z0], [16 - x0, y1, z1], faces
        if "rotation" in el:
            # its pivot mirrored with it; a turn about y or z goes the other way in the mirror (about x, the same)
            el["rotation"]["origin"][0] = 16 - el["rotation"]["origin"][0]
            if el["rotation"].get("axis") in ("y", "z"):
                el["rotation"]["angle"] = -el["rotation"]["angle"]
        out.append(el)
    return out


def conveyor_rails(z0, z1, sides=("west", "east")):
    """The rails from z0 to z1, each a channel two pixels wide from RAIL_LOW to RAIL_TOP: their tops and feet, their
    sides inside and out (where they end, the next part goes on)."""
    out = []
    for x0, outer, inner in ((0, "west", "east"), (14, "east", "west")):
        if outer in sides:
            # the channel's picture (the texture's rows 10..15), along the face where the game would place it
            def side(face, x0=x0):
                u0, _, u1, _ = default_face_uv(face, (x0, 0, z0), (x0 + 2, 0, z1))
                return {"texture": "#side", "uv": [u0, 10, u1, 16]}
            out.append({"from": [x0, RAIL_LOW, z0], "to": [x0 + 2, RAIL_TOP, z1], "name": "rail", "faces": {
                "up": {"texture": "#rail"}, "down": {"texture": "#rail"},
                outer: side(outer) | {"cullface": outer}, inner: side(inner)}})
    return out


# What holds a belt up, by where it stands (dev.nooktech.conveyor.ConveyorSupports picks them, the belt's client model
# adds them): at each of its spots, a leg down to the ground under it, the ground's top found as much as half a block
# down (a slab, a belt under it) and the leg drawn that much longer, a pixel or two into it at most (SUPPORT_DROPS);
# with no ground, a bracket bolted to a wall beside it; with neither, under a ceiling, a hanger rod to it; else nothing,
# the frame alone. Each spot, drawn facing north (its left the west rail): the z its legs stand along, whether they are
# posts (a corner's, two across) or legs (one and a half), the height they hold up, whether a pair of legs is braced at
# its feet, and whether a bracket (and a hanger) stands in for its legs. The same table is ConveyorSupports.SPOTS.
SUPPORT_DROPS = (0, 2, 4, 6, 8)
SUPPORT_SPOTS = {
    # a flat belt's middle: under its rails, to their foot; the one a corner keeps on its outer side
    "body": {"z": (7, 9), "post": False, "top": RAIL_LOW, "brace": True, "bracket": True, "hanger": True},
    # under a drummed end's pillow blocks
    "head": {"z": (1, 3), "post": False, "top": AXLE - 2.5, "brace": False, "bracket": False, "hanger": False},
    "tail": {"z": (13, 15), "post": False, "top": AXLE - 2.5, "brace": False, "bracket": False, "hanger": False},
    # a corner's posts, at its head and its tail
    "post_head": {"z": (0, 2), "post": True, "top": RAIL_LOW, "brace": False, "bracket": False, "hanger": False},
    "post_tail": {"z": (14, 16), "post": True, "top": RAIL_LOW, "brace": False, "bracket": False, "hanger": False},
    # a slope's high end, under the ramp's underside there (its top line a block up, 4 * sqrt(2) above), and its middle
    "high_up": {"z": (0.25, 2.25), "post": False, "top": BELT_TOP + 16 - 6, "brace": True, "bracket": True, "hanger": False},
    "high_down": {"z": (13.75, 15.75), "post": False, "top": BELT_TOP + 16 - 6, "brace": True, "bracket": True, "hanger": False},
    "mid": {"z": (7, 9), "post": False, "top": BELT_TOP + 8 - 6, "brace": True, "bracket": True, "hanger": False},
}


def conveyor_motions():
    """
    Each moving texture at each speed and way (tools/textures/gen_tec.py's motions) as a model holding only it, as its
    particle: the client has their sprites from these (client.ConveyorSupportModel), drawing a running belt's moving
    quads with the one for its run.
    """
    for base in ("conveyor_belt_moving", "conveyor_belt_corner_moving", "conveyor_drum_moving"):
        for speed in ("1", "1_5", "2", "3", "4", "8", "16"):
            for back in (False, True):
                name = base if speed == "1" and not back else f"{base}_{'r' if back else 'f'}{speed}"
                block_model(f"conveyor_motion/{name}", {"textures": {"particle": f"{NS}:block/{name}"}})


def conveyor_supports():
    """
    Each support of SUPPORT_SPOTS as a model of its own, drawn facing north for the left (west) rail and mirrored for the
    right, under block/conveyor_support/: {spot}_{side}_leg{drop} for each drop, {spot}_brace{drop} where a pair is
    braced, {spot}_{side}_bracket and {spot}_{side}_hanger where they stand in. Dark steel as the frame is.

    A leg: from the ground to the spot's height, the ground {@code drop} pixels under the block. A brace: a bar across
    between the pair a pixel over their feet. A bracket: a plate bolted to the wall the rail stands against, an arm out
    under the belt to its middle and a strut from the plate's foot up to the arm, as a shelf's; two brass bolt heads on
    the plate. A hanger: a rod from the rail's top up to a plate on the ceiling, a brass nut on the rail.
    """
    textures = {"rail": f"{NS}:block/conveyor_rail", "side": f"{NS}:block/conveyor_side",
                "gearbox": f"{NS}:block/conveyor_gearbox", "rod": "nookworks:block/black_iron", "particle": f"{NS}:block/conveyor_rail"}
    brass = lambda: {"texture": "#gearbox", "uv": [0, 9, 1, 10]}
    steel = lambda u, v: {"texture": "#rail", "uv": [0, 0, min(u, 16), min(v, 16)]}

    def box(frm, to, name, faces):
        return {"from": [round(c, 4) for c in frm], "to": [round(c, 4) for c in to], "name": name, "faces": faces}

    def save(name, elements):
        block_model(f"conveyor_support/{name}", {"parent": "minecraft:block/block", "textures": textures, "elements": elements})

    for spot, at in SUPPORT_SPOTS.items():
        z0, z1 = at["z"]
        zc, top = (z0 + z1) / 2, at["top"]
        x0, w = (0, 2) if at["post"] else (0.25, 1.5)
        for drop in SUPPORT_DROPS:
            h = top + drop
            leg = [box([x0, -drop, z0], [x0 + w, top, z1], "post" if at["post"] else "leg", {
                **{f: steel(w if f in ("north", "south") else z1 - z0, h) for f in ("north", "south", "east", "west")},
                "down": steel(w, z1 - z0) | ({"cullface": "down"} if drop == 0 else {})})]
            save(f"{spot}_left_leg{drop}", leg)
            save(f"{spot}_right_leg{drop}", mirrored_x(leg))
            if at["brace"]:
                save(f"{spot}_brace{drop}", [box([1.75, 1 - drop, z0 + 0.5], [14.25, 2 - drop, z1 - 0.5], "brace", {
                    "up": {"texture": "#rail", "uv": [2, 0, 14, 1]}, "down": {"texture": "#rail", "uv": [2, 0, 14, 1]},
                    "north": {"texture": "#side", "uv": [2, 10, 14, 11]}, "south": {"texture": "#side", "uv": [2, 10, 14, 11]}})])
        if at["bracket"]:
            ends = lambda u, v: {"north": steel(u, v), "south": steel(u, v)}
            strut = 4.5 * math.sqrt(2)
            bracket = [
                box([0, top - 6, zc - 1.5], [0.5, top, zc + 1.5], "wall plate", {
                    "east": steel(3, 6), "west": steel(3, 6) | {"cullface": "west"}, "up": steel(0.5, 3), "down": steel(0.5, 3),
                    **ends(0.5, 6)}),
                box([0.5, top - 1, zc - 0.75], [6.5, top, zc + 0.75], "arm", {
                    "up": steel(6, 1.5), "down": steel(6, 1.5), "east": steel(1.5, 1), **ends(6, 1)}),
                {**box([0.5, top - 6, zc - 0.5], [0.5 + strut, top - 5, zc + 0.5], "strut", {
                    "up": steel(strut, 1), "down": steel(strut, 1), "east": steel(1, 1), **ends(strut, 1)}),
                 "rotation": {"origin": [0.5, top - 5.5, zc], "axis": "z", "angle": 45}},
            ]
            for y in (top - 5, top - 3):
                bracket.append(box([0.5, y, zc - 0.5], [0.75, y + 1, zc + 0.5], "bolt", {
                    f: brass() for f in ("east", "up", "down", "north", "south")}))
            save(f"{spot}_left_bracket", bracket)
            save(f"{spot}_right_bracket", mirrored_x(bracket))
        if at["hanger"]:
            hanger = [
                box([0.5, RAIL_TOP, zc - 0.5], [1.5, 15.5, zc + 0.5], "rod", {
                    f: {"texture": "#rod", "uv": [0, 0, 1, 15.5 - RAIL_TOP]} for f in ("north", "south", "east", "west")}),
                box([0.25, RAIL_TOP, zc - 0.75], [1.75, RAIL_TOP + 1, zc + 0.75], "nut", {
                    f: brass() for f in ("east", "west", "up", "north", "south")}),
                box([0, 15.5, zc - 1.5], [2, 16, zc + 1.5], "ceiling plate", {
                    "down": steel(2, 3), "up": steel(2, 3) | {"cullface": "up"}, "east": steel(3, 0.5), "west": steel(3, 0.5),
                    **{f: steel(2, 0.5) for f in ("north", "south")}}),
            ]
            save(f"{spot}_left_hanger", hanger)
            save(f"{spot}_right_hanger", mirrored_x(hanger))


def conveyor_trestle():
    """
    The Conveyor Trestle (conveyor.ConveyorTrestleBlock), drawn for a run along z: a frame across the block in its middle,
    where a belt's middle legs stand (SUPPORT_SPOTS' body) - two posts at the rails' outer edges, a crossbar over them a
    pixel deeper each way for the legs to stand on, and a cross brace of two flat bars at 45 degrees between, each a
    quarter pixel in from the posts' faces and on its own half of their depth, so no face lies on another's. In the
    belt's dark steel, lit as its legs are. Stacked, the posts run on from one to the next, a crossbar at each block.
    Its foot (conveyor_trestle_foot, where it stands on the ground): a base plate under each post, two brass bolts in it.
    """
    textures = {"rail": f"{NS}:block/conveyor_rail", "side": f"{NS}:block/conveyor_side",
                "gearbox": f"{NS}:block/conveyor_gearbox", "particle": f"{NS}:block/conveyor_rail"}
    steel = lambda u, v: {"texture": "#rail", "uv": [0, 0, min(u, 16), min(v, 16)]}
    lit_top = lambda u: {"texture": "#side", "uv": [0, 10, u, 11]}
    pan = {"texture": "#rail", "uv": [2, 0, 5, 16], "rotation": 90}
    brass = {"texture": "#gearbox", "uv": [0, 9, 1, 10]}
    post = [{"from": [0, 0, 7], "to": [2, 14, 9], "name": "post", "faces": {
        **{f: steel(2, 14) for f in ("north", "south", "east", "west")}, "down": steel(2, 2) | {"cullface": "down"}}}]
    crossbar = {"from": [0, 14, 6.5], "to": [16, 16, 9.5], "name": "crossbar", "faces": {
        "north": {"texture": "#side", "uv": [0, 10, 16, 12]}, "south": {"texture": "#side", "uv": [0, 10, 16, 12]},
        "up": {"texture": "#rail", "uv": [0, 0, 3, 16], "rotation": 90} | {"cullface": "up"}, "down": pan,
        "east": steel(3, 2) | {"cullface": "east"}, "west": steel(3, 2) | {"cullface": "west"}}}
    # the brace: a bar's middle at the panel's (8, 8), as long as the 12-pixel square's diagonal and a pixel more, so
    # its square-cut ends sink into the posts and the crossbar rather than leave a corner in the air
    length = 12 * math.sqrt(2) + 1
    brace = []
    for angle, (z0, z1) in ((45, (7.25, 8)), (-45, (8, 8.75))):
        brace.append({"from": [round(8 - length / 2, 4), 7.5, z0], "to": [round(8 + length / 2, 4), 8.5, z1], "name": "brace",
                      "rotation": {"origin": [8, 8, 8], "axis": "z", "angle": angle}, "faces": {
                          "north": {"texture": "#side", "uv": [0, 11, 16, 12]}, "south": {"texture": "#side", "uv": [0, 11, 16, 12]},
                          "up": lit_top(16), "down": {"texture": "#rail", "uv": [2, 0, 3, 16], "rotation": 90}}})
    frame = post + mirrored_x(post) + [crossbar] + brace
    plate = [{"from": [0, 0, 5.5], "to": [3, 1, 10.5], "name": "base plate", "faces": {
        "up": steel(3, 5), "down": {"texture": "#rail", "uv": [2, 0, 5, 5]} | {"cullface": "down"},
        "north": lit_top(3), "south": lit_top(3), "east": lit_top(5), "west": lit_top(5) | {"cullface": "west"}}}]
    for z0 in (5.75, 9.25):
        plate.append({"from": [0.5, 1, z0], "to": [1.5, 1.5, z0 + 1], "name": "bolt", "faces": {
            f: dict(brass) for f in ("up", "north", "south", "east", "west")}})
    foot = plate + mirrored_x(plate)
    block_model("conveyor_trestle", {"parent": "minecraft:block/block", "textures": textures, "elements": frame})
    block_model("conveyor_trestle_foot", {"parent": "minecraft:block/block", "textures": textures, "elements": foot})
    parts = []
    for axis, turn in (("z", {}), ("x", {"y": 90})):
        parts.append({"when": {"axis": axis}, "apply": {"model": f"{NS}:block/conveyor_trestle", **turn}})
        parts.append({"when": {"axis": axis, "foot": "true"}, "apply": {"model": f"{NS}:block/conveyor_trestle_foot", **turn}})
    blockstate("conveyor_trestle", {"multipart": parts})
    # its item: one standing on its plates, its frame turned a little off face-on so the brace reads as a cross, a
    # little larger than a block's icon to fill the slot as the Ropeway Tower's does. Held, turned a quarter more than a
    # block is: at a block's turn its flat frame was seen edge on, a lone post in the hand
    write(ASSETS / "models/item/conveyor_trestle.json", {"parent": "minecraft:block/block", "textures": textures,
          "elements": frame + foot, "display": {
              "gui": {"rotation": [30, 210, 0], "translation": [0, 0, 0], "scale": [0.68, 0.68, 0.68]},
              "thirdperson_righthand": {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
              "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
              "firstperson_lefthand": {"rotation": [0, 315, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]}}})
    item("conveyor_trestle", f"{NS}:item/conveyor_trestle")


def pillow_block(outer, z0, z1, axle=AXLE, proud=0):
    """
    A pillow block on the rail at the {@code outer} side, from z0 to z1: as long as a drum is deep, from under the
    drum's axle to half a pixel over the rails' top (no taller: a block standing proud of the frame read as a stray
    one), its outer face a step in for the axle to come out of it at {@code axle} in a brass hub - the feature of a
    belt's end, turning with the drum (conveyor_hub; the ConveyorBeltRenderer draws it); its leg to the ground, where
    there is ground under it, is one of the belt's supports (conveyor_supports). Its outer face {@code proud} further
    out, the block widened to it, where it stands on a slope's high end (SLOPE_BEARING_PROUD).
    """
    x0, x1 = (0.5 - proud, 2) if outer == "west" else (14, 15.5 + proud)
    wide = x1 - x0
    inner = "east" if outer == "west" else "west"
    y0, y1 = axle - 2.5, axle - 2 + RAIL_TOP - BELT_LOW + 0.5
    # each face on a region of its own size, its underside too (left to its place, on a slope's raised end it ran off
    # its texture onto the next one in the atlas); its plain ends' two columns stretched where it is wider
    end = {"texture": "#side", "uv": [14, 0, 14 + min(wide, 2), 7]}
    out = [
        {"from": [x0, y0, z0], "to": [x1, y1, z1], "name": "pillow block", "faces": {
            "up": {"texture": "#rail", "uv": [0, 0, wide, z1 - z0]}, "down": {"texture": "#rail", "uv": [0, 0, wide, z1 - z0]},
            outer: {"texture": "#side", "uv": [0, 0, 4, 7]}, inner: {"texture": "#side", "uv": [10, 0, 14, 7]},
            "north": end, "south": dict(end)}}]
    return out


# a slope's high end's pillow blocks stand a pixel further out than a flat end's, their studded faces a quarter pixel
# proud of the ramp's rail (its proud quarter pixel and a flat rail's half pixel in from it), and their hubs a pixel out
# with them (ConveyorBeltBlock.HIGH_END_OUT): at a flat end's place, the hub turned unseen inside the ramp's rail
SLOPE_BEARING_PROUD = 1


def conveyor_hub(x0, y, z):
    """A drum's brass hub out of a pillow block on the right (east) rail, 3 by 3, its axle at {@code y}, {@code z}, its
    axle's end dark in it (conveyor_side's hub)."""
    hub = {"texture": "#side", "uv": [7, 0, 8, 3]}
    return {"from": [x0, y - 1.5, z - 1.5], "to": [x0 + 0.5, y + 1.5, z + 1.5], "name": "hub", "faces": {
        "east": {"texture": "#side", "uv": [7, 0, 10, 3]}, "up": hub, "down": hub, "north": hub, "south": hub}}


# a slope's knees: where it meets a flat belt (or the next slope) its rails bend about the belt's top line there, 22.5
# degrees off upright half way between the flat and the ramp; a splice plate is bolted across each rail's outer face on
# that line - how far either side of it (toward the ramp's high end, back), how long, and how far out it stands: the
# high knee's a quarter pixel proud of the ramp's rail, the low knee's a twentieth further (a slope climbing on from
# another puts its low knee where the one under it has its high knee, the same plate: never two faces in one plane).
# Five long, three across, its corners inside the rail's top and foot either side of the bend (seven long by three, its
# corners stood a pixel over the convex knee's top line as horns against the sky)
SPLICE_AHEAD, SPLICE_BACK, SPLICE_LONG = 1.5, 1.5, 5
SPLICE_OUT = {"low": 0.55, "high": 0.5}


def slope_splices(pivot, knee, climbs):
    """
    The splice plates at one knee of a slope - its pivot (z, y) the belt's top line there, its low or high knee - one on
    each rail's outer face, drawn for the west rail and mirrored, along the line the bent rail would be mitred on (from
    the rail's foot to its top, through the belt's top line), over the two rail ends that meet there - the ramp's, cut
    square across it, and the flat rail's - which jutted out of the bend as stubs. A pillow block's face, near-black
    with a pale stud at each corner, on its face; descending, the same in mirror along the belt.
    At the high knee, where the rails bend over the top, their square ends leave a notch in the rail's top between them,
    from each one's top corner down to the belt's top line (the old plate covered it, standing over it): a mitre block
    along the bend closes it, its top a chamfer from the one's top corner to the other's, a hair in from the flat rail's
    faces so it shows only in the notch, inside the ramp's and the flat rail's (and a staircase's next ramp's) elsewhere.
    """
    lean = math.tan(math.radians(22.5))
    mid = (RAIL_TOP - BELT_TOP + RAIL_LOW - BELT_TOP) / 2  # the middle of the rail's height, from the belt's top line
    pz, py = pivot
    back = 1 if climbs else -1  # descending, the same in mirror: its high end at the back
    mz, my = pz + back * mid * lean, py + mid
    ahead, behind = (SPLICE_AHEAD, SPLICE_BACK) if climbs else (SPLICE_BACK, SPLICE_AHEAD)
    edge = lambda v: {"texture": "#side", "uv": [14, 0, 14.25, v]}
    turn = {"origin": [0, my, mz], "axis": "x", "angle": back * 22.5}
    plate = {"from": [-SPLICE_OUT[knee], my - SPLICE_LONG / 2, mz - ahead],
             "to": [-0.25, my + SPLICE_LONG / 2, mz + behind], "name": "splice plate", "rotation": dict(turn),
             # its back too: where it stands past the rail's top or foot it shows from the belt's side
             "faces": {"west": {"texture": "#side", "uv": [0, 0, 4, 7]}, "east": {"texture": "#side", "uv": [0, 0, 4, 7]},
                       "north": edge(SPLICE_LONG), "south": edge(SPLICE_LONG),
                       "up": edge(SPLICE_AHEAD + SPLICE_BACK), "down": edge(SPLICE_AHEAD + SPLICE_BACK)}}
    parts = [plate]
    if knee == "high":
        # drawn upright about the plate's middle, as the plate is, then laid along the bend with it: the rails' top
        # corners stand either side of the mitre line, the rail's height over the belt's top line from where it bends
        rise = RAIL_TOP - BELT_TOP
        half = round(rise * math.sin(math.radians(22.5)), 4)
        foot = -mid / math.cos(math.radians(22.5))  # the belt's top line, up the mitre from the plate's middle
        crown = round(foot + rise * math.cos(math.radians(22.5)), 4)
        below = round(foot - 0.5, 4)  # its foot in under the notch's, inside the rails
        side = {"texture": "#side", "uv": [5, 10, 5 + 2 * half, round(10 + crown - below, 4)]}  # the channel's lit flange along its top
        parts.append({"from": [0.05, round(my + below, 4), round(mz - half, 4)], "to": [1.95, round(my + crown, 4), round(mz + half, 4)],
                      "name": "mitre", "rotation": dict(turn),
                      "faces": {"up": {"texture": "#rail", "uv": [0.05, 0, 1.95, 2 * half]}, "west": side, "east": dict(side)}})
    return parts + mirrored_x(parts)


def conveyor_slopes(textures):
    """
    The Conveyor Belt climbing or descending a block a block, drawn facing north (carrying north): the belt and its
    rails, as a flat belt's are, turned 45 degrees about the line of the belt's top at its low end - so
    that line runs from a flat belt's top at the low end to the top of a belt a block up at the high end, meeting both,
    its tile stretched along the slope (it moves as far along a tick as what it carries does). Its low end is a flat
    belt's (the blockstate adds the flat end there); what holds its high end and its middle up is its supports
    (conveyor_supports); where nothing goes on from its high end, the belt rounds a drum there between pillow blocks. Climbing, the low end is at the
    back (south) and its chevrons point up the slope; descending, the low end is at the front and they point down it.
    Where it goes on into a belt at either end, a knee, a splice plate is bolted across each rail's bend (slope_splices);
    its low end joined is a flat belt's joined end, its rails cut short to where they bend into the ramp's.
    """
    # Its rails stand a quarter pixel proud of a flat rail's planes either side: where the flat end piece's rails and pillow blocks
    # (and the next belt's rail) run into them they are hidden inside them, a splice plate, not two faces in one plane
    for slope in ("up", "down"):
        climbs = slope == "up"
        # z0..z1: the ramp before it is turned, its pivot the belt's top at the low end (z 16 climbing, 0 descending)
        z0, z1 = (16 - SLOPE_LENGTH, 16) if climbs else (0, SLOPE_LENGTH)
        turn = {"origin": [8, BELT_TOP, 16 if climbs else 0], "axis": "x", "angle": 45 if climbs else -45}
        high = "north" if climbs else "south"
        for running in (False, True):
            suffix = "_running" if running else ""
            elements = []
            for x0, outer, inner in ((0, "west", "east"), (14, "east", "west")):
                top = [0, 0, 2.5, 16] if x0 == 0 else [13.5, 0, 16, 16]
                elements.append({"from": [x0 - 0.25, RAIL_LOW, z0], "to": [x0 + 2.25, RAIL_TOP, z1], "name": "rail", "rotation": turn, "faces": {
                    "up": {"texture": "#rail", "uv": top}, "down": {"texture": "#rail", "uv": top},
                    outer: {"texture": "#side", "uv": [0, 10, 16, 16]}, inner: {"texture": "#side", "uv": [0, 10, 16, 16]},
                    # both ends closed: at the low end the flat rail it runs into is narrower than it now
                    high: {"texture": "#side", "uv": [4, 0, 6.5, 6]}, OPPOSITE[high]: {"texture": "#side", "uv": [4, 0, 6.5, 6]}}})
            elements.append({"from": [2, BELT_LOW, z0], "to": [14, BELT_TOP, z1], "name": "belt", "rotation": turn, "faces": {
                "up": {"texture": "#belt", "uv": [2, 0, 14, 16]}, "down": {"texture": "#rail", "uv": [2, 0, 14, 16]}}})
            block_model(f"conveyor_belt_slope_{slope}{suffix}", {"parent": "minecraft:block/block", "textures": textures(running),
                                                                  "elements": elements})
            # the high end, where nothing goes on from it: the belt round a drum, its axle in a pillow block on each rail
            d0, d1 = (-2.5, 1.5) if climbs else (14.5, 18.5)
            top = BELT_TOP + 16
            drum = [{"from": [2, top - 3.5, d0 + (0 if climbs else 0.5)], "to": [14, top, d1 - (0.5 if climbs else 0)], "name": "drum",
                     "faces": {"up": {"texture": "#belt", "uv": [2, 0, 14, 3.5]}, high: {"texture": "#drum", "uv": [2, 0, 14, 4]},
                               "down": {"texture": "#rail", "uv": [2, 0, 14, 3.5]}}}]
            for outer in ("west", "east"):
                drum += pillow_block(outer, d0, d1, axle=top - 2, proud=SLOPE_BEARING_PROUD)
            end_name = "head" if climbs else "tail"
            block_model(f"conveyor_belt_slope_{slope}_{end_name}{suffix}", {"parent": "minecraft:block/block",
                                                                            "textures": textures(running), "elements": drum})
            # the low end going on into a belt: a flat belt's joined end, its rails cut short where the ramp's bend up out
            # of them (run on under the ramp as a flat belt's do, their ends hung below it as a stub), each cut closed,
            # and the knee's splice plates
            b0, b1 = (15, 16) if climbs else (0, 1)
            r0, r1 = (14, 16) if climbs else (0, 2)
            cut = "north" if climbs else "south"
            rails = conveyor_rails(r0, r1)
            for rail in rails:
                rail["faces"][cut] = {"texture": "#side", "uv": [4, 0, 6, 6]}
            low = [{"from": [2, BELT_LOW, b0], "to": [14, BELT_TOP, b1], "name": "belt", "faces": {
                "up": {"texture": "#belt", "uv": [2, b0, 14, b1]}, "down": {"texture": "#rail", "uv": [2, b0, 14, b1]}}}] + rails
            block_model(f"conveyor_belt_slope_{slope}_low_joined{suffix}", {"parent": "minecraft:block/block",
                        "textures": textures(running), "elements": low + slope_splices((16, BELT_TOP) if climbs else (0, BELT_TOP), "low", climbs)})
        # the high end going on into a belt: the knee's splice plates
        block_model(f"conveyor_belt_slope_{slope}_high_joined", {"parent": "minecraft:block/block", "textures": textures(False),
                    "elements": slope_splices((0, BELT_TOP + 16) if climbs else (16, BELT_TOP + 16), "high", climbs)})


def conveyor_belt():
    """
    The Conveyor Belt, drawn facing north (carrying north), in parts its blockstate puts together as what is round it
    has them (dev.nooktech.conveyor.ConveyorBeltBlock): two dark steel channel rails standing two pixels
    proud of the belt, studded along so a run reads as one frame, and the belt over it, its chevrons pointing the way it
    carries, moving while it runs. Each end is either joined - the belt and rails going straight on into the next belt -
    or, where nothing carries straight on from it or into it, drummed: the belt's top rounding down over the lagged drum,
    and on each rail a pillow block, the drum's axle in a brass hub. A corner (fed from one side only) is drawn as one:
    open to the side it is fed from, an L of rail round its outside with a post at the angle, its belt mitred across.
    Its top is at ten pixels, as deep as its drums, whose axles are at a Motor's shaft height: where
    a Motor's shaft or a Drive Wheel's axle meets a side, a bearing housing on that rail takes it square into the drive
    roller's axle.
    """
    side, rail = f"{NS}:block/conveyor_side", f"{NS}:block/conveyor_rail"

    def textures(running, corner=False):
        moving = "_moving" if running else ""
        belt = f"{NS}:block/conveyor_belt{'_corner' if corner else ''}{moving}"
        out = {"belt": belt, "drum": f"{NS}:block/conveyor_drum{moving}", "rail": rail, "side": side,
               "particle": f"{NS}:block/conveyor_belt"}
        if corner:
            out["straight"] = f"{NS}:block/conveyor_belt{moving}"
        return out

    def end_elements(head, joined, sides=("west", "east")):
        """
        One end, the head (north, where it carries off) or the tail (south): joined, the belt's top and the rails going
        on to the block's edge; drummed, the belt rounding down over its drum - going down over the head, coming up over
        the tail, as its texture moves on that face - between pillow blocks with their hubs. A corner's head has its
        outer side's rail or pillow block only: its inner side is the corner's post.
        """
        z0, z1 = (0, 1) if head else (15, 16)
        r0, r1 = (0, 4) if head else (12, 16)
        face = "north" if head else "south"
        if joined:
            # closed underneath, as the belt beside it is: open, a slit of sky showed under every seam of a run
            strip = {"from": [2, BELT_LOW, z0], "to": [14, BELT_TOP, z1], "name": "belt", "faces": {
                "up": {"texture": "#belt", "uv": [2, z0, 14, z1]}, "down": {"texture": "#rail", "uv": [2, z0, 14, z1]}}}
            return [strip] + conveyor_rails(r0, r1, sides)
        elements = [{"from": [2, BELT_LOW, z0], "to": [14, BELT_TOP, z1], "name": "drum", "faces": {
            "up": {"texture": "#belt", "uv": [2, z0, 14, z1]}, face: {"texture": "#drum", "uv": [2, 0, 14, 4]},
            "down": {"texture": "#rail", "uv": [2, z0, 14, z1]}}}]
        for outer in sides:
            elements += pillow_block(outer, r0, r1)
        return elements

    for name, head, joined in (("head", True, False), ("head_joined", True, True), ("tail", False, False), ("tail_joined", False, True)):
        for running in (False, True):
            block_model(f"conveyor_belt_{name}" + ("_running" if running else ""), {"parent": "minecraft:block/block",
                        "textures": textures(running), "elements": end_elements(head, joined)})

    for running in (False, True):
        suffix = "_running" if running else ""
        block_model("conveyor_belt" + suffix, {"parent": "minecraft:block/block",
            "textures": textures(running), "elements": conveyor_rails(4, 12) + [
                {"from": [2, BELT_LOW, 1], "to": [14, BELT_TOP, 15], "name": "belt", "faces": {
                    "up": {"texture": "#belt", "uv": [2, 1, 14, 15]}, "down": {"texture": "#rail", "uv": [2, 1, 14, 15]},
                    "north": {"texture": "#belt", "uv": [2, 4, 14, 0]}, "south": {"texture": "#belt", "uv": [2, 0, 14, 4]}}}]})
        # the corner, fed from the right (east): the belt coming in from there mitred against the one going on north
        # its posts from the rails' foot up: below that, to the ground, they are supports (conveyor_supports)
        post = lambda frm, to, cull: {"from": frm, "to": to, "name": "post", "faces": {
            "up": {"texture": "#rail", "uv": [0, 0, 2, 2]}, "down": {"texture": "#rail", "uv": [0, 0, 2, 2]},
            **{d: {"texture": "#rail", "uv": [0, 0, 2, to[1] - frm[1]], **({"cullface": d} if d in cull else {})}
               for d in ("north", "south", "east", "west")}}}
        right = [
            {"from": [2, BELT_LOW, 1], "to": [14, BELT_TOP, 14], "name": "belt", "faces": {
                "up": {"texture": "#belt", "uv": [2, 1, 14, 14]}, "down": {"texture": "#rail", "uv": [2, 1, 14, 14]},
                "north": {"texture": "#straight", "uv": [2, 4, 14, 0]}}},
            {"from": [14, BELT_LOW, 2], "to": [16, BELT_TOP, 14], "name": "belt in", "faces": {
                "up": {"texture": "#belt", "uv": [14, 2, 16, 14]}, "down": {"texture": "#rail", "uv": [14, 2, 16, 14]}}},
            {"from": [0, RAIL_LOW, 4], "to": [2, RAIL_TOP, 14], "name": "rail", "faces": {
                "up": {"texture": "#rail"}, "down": {"texture": "#rail"},
                "west": {"texture": "#side", "uv": [4, 10, 14, 16], "cullface": "west"}, "east": {"texture": "#side", "uv": [2, 10, 12, 16]}}},
            {"from": [2, RAIL_LOW, 14], "to": [16, RAIL_TOP, 16], "name": "rail round", "faces": {
                "up": {"texture": "#rail", "uv": [14, 2, 16, 16], "rotation": 90}, "down": {"texture": "#rail"},
                "south": {"texture": "#side", "uv": [2, 10, 16, 16], "cullface": "south"}, "north": {"texture": "#side", "uv": [0, 10, 14, 16]}}},
            post([0, RAIL_LOW, 14], [2, RAIL_TOP + 1, 16], ("west", "south")),
            post([14, RAIL_LOW, 0], [16, RAIL_TOP + 1, 2], ("east", "north"))]
        for corner, elements in (("right", right), ("left", mirrored_x(right))):
            block_model(f"conveyor_belt_corner_{corner}{suffix}", {"parent": "minecraft:block/block",
                        "textures": textures(running, corner=True), "elements": elements})
            outer = "east" if corner == "left" else "west"
            for joined in (False, True):
                block_model(f"conveyor_belt_corner_{corner}_head{'_joined' if joined else ''}{suffix}", {
                    "parent": "minecraft:block/block", "textures": textures(running),
                    "elements": end_elements(True, joined, (outer,))})

    # the bearing housing a drive meets, bolted over the right rail and the leg under it: 7 along, 9 high, centred on the
    # drive roller's axle at a shaft's height (8, as a Motor's shaft is), so the shaft goes square into it; a thin brass
    # ring round its bore, a quarter pixel proud, and the housing itself a quarter pixel out over the rail's face. The
    # ring's face its own six pixels on the housing's sheet (the gearbox's five-pixel collar stretched over it made an
    # uneven grid), its rims Nookworks' turned brass a quarter pixel deep - the top the lit row, the foot the shaded, the
    # ends its six rows down them, lit at the top (one texel of the collar's lit edge stretched over them read as flat
    # pale card)
    db = lambda u0, v0, u1, v1, **extra: {"texture": "#box", "uv": [u0, v0, u1, v1], **extra}
    rim = lambda v0, **extra: {"texture": "#brass", "uv": [0, v0, 6, v0 + 0.25], **extra}
    right_gearbox = [
        {"from": [13.5, AXLE - 4.5, 4.5], "to": [16.25, AXLE + 4.5, 11.5], "name": "bearing housing", "faces": {
            "east": db(0, 0, 7, 9), "west": db(7, 0, 13, 9), "up": db(0, 10, 7, 13, rotation=90),
            "down": db(0, 10, 7, 13, rotation=90), "north": db(13, 0, 16, 9), "south": db(13, 0, 16, 9)}},
        {"from": [16.25, AXLE - 3, 5], "to": [16.5, AXLE + 3, 11], "name": "ring", "faces": {
            "east": db(8, 10, 14, 16), "up": rim(0, rotation=90), "down": rim(5, rotation=90),
            "north": {"texture": "#brass", "uv": [0, 0, 0.25, 6]}, "south": {"texture": "#brass", "uv": [0, 0, 0.25, 6]}}}]
    for name, elements in (("right", right_gearbox), ("left", mirrored_x(right_gearbox))):
        block_model(f"conveyor_belt_gearbox_{name}", {"parent": "minecraft:block/block", "textures": {
            "gearbox": f"{NS}:block/conveyor_gearbox", "box": f"{NS}:block/conveyor_drive_box",
            "brass": "nookworks:block/brass_fitting", "shaft": "nookworks:block/black_iron",
            "particle": f"{NS}:block/conveyor_gearbox"}, "elements": elements})
    # where it carries onto another belt's side (conveyor.BeltJoints): the same housing at the end of its own rail and
    # over the other's, its ring round the drum's axle (2 from the end), the drum's hub turning in it. A twentieth of a
    # pixel out of the planes of the drive's housing and the rails it overlaps, so no two faces share one
    joint = [
        {"from": [13.45, 3.6, -2.05], "to": [16.3, 12.7, 5.05], "name": "joint housing", "faces": dict(right_gearbox[0]["faces"])},
        {"from": [16.3, AXLE - 3, -1], "to": [16.55, AXLE + 3, 5], "name": "joint ring", "faces": dict(right_gearbox[1]["faces"])}]
    for name, elements in (("right", joint), ("left", mirrored_x(joint))):
        block_model(f"conveyor_support/joint_{name}", {"parent": "minecraft:block/block", "textures": {
            "box": f"{NS}:block/conveyor_drive_box", "brass": "nookworks:block/brass_fitting",
            "particle": f"{NS}:block/conveyor_gearbox"}, "elements": elements})
    conveyor_slopes(textures)
    conveyor_supports()
    conveyor_motions()
    # where a Nookworks machine stands on it: a dark steel post at each corner from the rails up to the machine's foot,
    # a brass cap under it, so the machine stands on the belt's frame rather than over it
    stand = []
    for x0 in (0, 14):
        for z0 in (0, 14):
            # set in a quarter pixel as the legs are: flush, they shared their sides with the pillow blocks and a corner's posts
            stand.append({"from": [x0 + 0.25, RAIL_TOP, z0 + 0.25], "to": [x0 + 1.75, 15, z0 + 1.75], "name": "post", "faces": {
                d: {"texture": "#rail", "uv": [0, 0, 1.5, 15 - RAIL_TOP]} for d in ("north", "south", "east", "west")}})
            stand.append({"from": [x0 - (0.25 if x0 else 0), 15, z0 - (0.25 if z0 else 0)],
                          "to": [x0 + 2 + (0 if x0 else 0.25), 16, z0 + 2 + (0 if z0 else 0.25)], "name": "cap", "faces": {
                d: {"texture": "#gearbox", "uv": [0, 9, 2, 10]} for d in ("north", "south", "east", "west", "down")}})
    block_model("conveyor_belt_stand", {"parent": "minecraft:block/block", "textures": {
        "rail": rail, "gearbox": f"{NS}:block/conveyor_gearbox", "particle": rail}, "elements": stand})
    parts = []
    for facing, turn in TURN_NORTH.items():
        if facing in ("up", "down"):
            continue
        for running in ("false", "true"):
            suffix = "_running" if running == "true" else ""
            # flat: the belt and both its ends; sloped: the ramp, its low end as a flat belt's (joined, the rails and belt
            # going on into the belt there; drummed, its drum and pillow blocks), its high end drummed only where it ends
            for slope, low_end, high_end in (("flat", None, None), ("up", "tail", "head"), ("down", "head", "tail")):
                base = "conveyor_belt" if slope == "flat" else f"conveyor_belt_slope_{slope}"
                when = {"facing": facing, "running": running, "slope": slope}
                if slope == "flat":
                    when["corner"] = "none"
                parts.append({"when": when, "apply": {"model": f"{NS}:block/{base}{suffix}", **turn}})
                for end_name in ("head", "tail"):
                    if end_name == high_end:
                        parts.append({"when": when | {end_name: "true"},
                                      "apply": {"model": f"{NS}:block/{base}_{end_name}{suffix}", **turn}})
                        parts.append({"when": when | {end_name: "false"}, "apply": {"model": f"{NS}:block/{base}_high_joined", **turn}})
                        continue
                    for drummed in ("true", "false"):
                        model = f"{NS}:block/conveyor_belt_{end_name}" + ("" if drummed == "true" else "_joined") + suffix
                        if drummed == "false" and slope != "flat":
                            model = f"{NS}:block/{base}_low_joined{suffix}"
                        parts.append({"when": when | {end_name: drummed}, "apply": {"model": model, **turn}})
            # a corner: its own frame and belt, and its head as it ends (its tail is the closed outside of the L)
            for corner in ("left", "right"):
                when = {"facing": facing, "running": running, "slope": "flat", "corner": corner}
                parts.append({"when": when, "apply": {"model": f"{NS}:block/conveyor_belt_corner_{corner}{suffix}", **turn}})
                for drummed in ("true", "false"):
                    model = f"{NS}:block/conveyor_belt_corner_{corner}_head" + ("" if drummed == "true" else "_joined") + suffix
                    parts.append({"when": when | {"head": drummed}, "apply": {"model": model, **turn}})
        parts.append({"when": {"facing": facing, "stand": "true"}, "apply": {"model": f"{NS}:block/conveyor_belt_stand", **turn}})
        for side_name in ("left", "right"):
            parts.append({"when": {"facing": facing, f"{side_name}_drive": "true"},
                          "apply": {"model": f"{NS}:block/conveyor_belt_gearbox_{side_name}", **turn}})
    blockstate("conveyor_belt", {"multipart": parts})
    # its item: one belt as it stands set down alone, drummed at both ends, seen three-quarters from above and behind
    # its tail - the frame's depth, the brass hubs at both ends and its chevrons pointing away, two of them whole; raised
    # in the hand as vanilla raises its thin blocks (block/thin_block), so it is not held below the view; and in an item
    # frame lying on the frame's board, its top to the room and chevrons up, as a sign reads
    # the hub that turns, on its own about its axle (8, 8) for the ConveyorBeltRenderer to place and turn; and the four
    # of a lone belt, standing still, for its item
    side_textures = {"side": side, "particle": side}
    block_model("conveyor_hub", {"parent": "minecraft:block/block", "textures": side_textures,
                                 "elements": [conveyor_hub(15.5, 8, 8)]})
    lone = [conveyor_hub(15.5, AXLE, z) for z in (2, 14)]
    block_model("conveyor_belt_item_hubs", {"parent": "minecraft:block/block", "textures": side_textures,
                                            "elements": lone + mirrored_x(lone)})
    # no supports: they are the world's, round where it is set (with legs it read as a table in the inventory and a comb
    # in an item frame). Its belt's rows slid along by twelve, so the splice lies near its tail drum: across the middle
    # of a lone belt it split the rubber into two cushions between the raised rails, and the item read as a black sofa.
    # A run's belt is one tile slid along, so this is a stretch of the same belt, cut where a block of it ends
    slid = 12
    belt = []
    for z0, z1 in ((1, 16 - slid), (16 - slid, 15)):
        v0 = z0 + slid - (16 if z0 >= 16 - slid else 0)
        uv = [2, v0, 14, v0 + z1 - z0]
        faces = {"up": {"texture": "#belt", "uv": uv}, "down": {"texture": "#rail", "uv": uv}}
        if z0 == 1:
            faces["north"] = {"texture": "#belt", "uv": [2, 4, 14, 0]}
        if z1 == 15:
            faces["south"] = {"texture": "#belt", "uv": [2, 0, 14, 4]}
        belt.append({"from": [2, BELT_LOW, z0], "to": [14, BELT_TOP, z1], "name": "belt slid", "faces": faces})
    block_model("conveyor_belt_item_belt", {"parent": "minecraft:block/block", "textures": textures(False), "elements": belt})
    combined("conveyor_belt_item", ("conveyor_belt", "conveyor_belt_item_belt", "conveyor_belt_head", "conveyor_belt_tail",
                                    "conveyor_belt_item_hubs"), drop=("belt",))
    # seen from higher than a block is (55 degrees, not 35), so its belt and drummed ends fill the slot and the rails'
    # two pixels over the belt stand low: from lower they stood up as a sofa's arms
    write(ASSETS / "models/item/conveyor_belt.json", {"parent": f"{NS}:block/conveyor_belt_item", "display": {
        # a pixel of margin in the slot: at 0.75 it ran half a pixel past its edge (r21 review, D08-7)
        "gui": {"rotation": [55, 210, 0], "translation": [0, 0, 0], "scale": [0.66, 0.66, 0.66]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 2], "scale": [0.375, 0.375, 0.375]},
        "fixed": {"rotation": [-90, 180, 0], "translation": [0, 0, -1.25], "scale": [0.5, 0.5, 0.5]}}})
    item("conveyor_belt", f"{NS}:item/conveyor_belt")


def shafts():
    """
    A line of shafts (dev.nooktech.shaft): what stands still in the blocks' models, what turns in standalone models the
    ShaftRenderer goes round with the Motor's shaft, drawn pointing north and turned to their end. Nookworks' black iron
    for the rods (its Motor's shaft), and the Conveyor Belt's gearbox sheet for the cabinet and the collars' faces - the
    same gearbox drawn on a belt's rail where a drive meets it - with the collars' edges in Nookworks' turned brass.

    Shaft: a square rod three pixels across at the Motor's shaft height, a brass collar at each end (half a collar a
    piece, so two pieces end to end meet in one). Clutch: the same, and in its middle a brass shift collar and its
    lever between two dark steel drums on the rod, their brass faces meeting the collar; disengaged, the lever is thrown
    over and the drums stand a pixel back from it (the renderer). Bevel Gearbox: an eight-pixel cabinet in Nookworks'
    frame, a brass collar on its input and output faces, a shaft end out of each. Reversing Gear: the same cabinet in
    line, a collar on each of its ends and a shaft end out of each, its idler's boss on its side - black iron in a brass
    rim, the steel cap of its pin - and on top its shift lever - leaning back while it reverses, thrown forward while a redstone signal holds it straight.
    """
    gb = lambda u0, v0, u1, v1, **extra: {"texture": "#gearbox", "uv": [u0, v0, u1, v1], **extra}
    # Nookworks' turned brass (its fittings' bodies), lit in bands across: rows 0..1 lit, 2..4 its face, 5 shaded
    turned_brass = lambda u0, v0, u1, v1: {"texture": "#brass", "uv": [u0, v0, u1, v1]}
    iron = {"texture": "#rod"}
    textures = {"gearbox": f"{NS}:block/conveyor_gearbox", "rod": "nookworks:block/black_iron", "brass": "nookworks:block/brass_fitting",
                "particle": "nookworks:block/black_iron"}

    def rod(z0, z1, ends=("north", "south")):
        f = {d: dict(iron) for d in ("east", "west", "up", "down")}
        for d in ends:
            f[d] = {"texture": "#rod", "uv": [6.5, 6.5, 9.5, 9.5]}
        return {"from": [6.5, 6.5, z0], "to": [9.5, 9.5, z1], "name": "rod", "faces": f}

    def collar(z0, z1, cull=None, lo=5.5, hi=10.5, name="collar"):
        """A collar five across from z0 to z1: its faces the gearbox sheet's collar round the bore, its edges windows
        of Nookworks' turned brass as large as they are - its sides lit along their top two pixels over the brass's
        face, its top the lit row, its underside the shaded. (Its edges were one texel of the collar's lit corner
        stretched over them, the up and down ones squashed across: every collar on a line a flat pale bracket, like
        card.)"""
        w = z1 - z0
        side = turned_brass(0, 0, w, 5)
        f = {"north": gb(0, 9, 5, 14), "south": gb(0, 9, 5, 14), "east": dict(side), "west": dict(side),
             "up": turned_brass(0, 0, 5, w), "down": turned_brass(0, 5, 5, 5 + w)}
        if cull:
            f[cull]["cullface"] = cull
        return {"from": [lo, lo, z0], "to": [hi, hi, z1], "name": name, "faces": f}

    def model(name, elements, **more_textures):
        block_model(name, {"parent": "minecraft:block/block", "textures": {**textures, **more_textures}, "elements": elements})

    # ---- the Shaft
    ends = [collar(0, 1, "north"), collar(15, 16, "south")]
    model("shaft", ends)
    # the rod's ends left to the collars that cap them: drawn in the collars' own end planes, the two flickered
    model("shaft_rod", [rod(0, 16, ends=())])
    axis_turn = {"x": {"y": 90}, "y": {"x": 90}, "z": {}}
    blockstate("shaft", {"variants": {f"axis={a}": {"model": f"{NS}:block/shaft", **t} for a, t in axis_turn.items()}})

    # ---- the Clutch: its shift collar and lever stand; its halves (rod and drum, drum's brass face to the middle) turn
    # the shift collar seven across: its faces the gearbox sheet's own seven-pixel collar (the shaft collar's five,
    # stretched over it, made an uneven grid), its rim turned brass lit along its top
    ring = collar(7.5, 8.5, lo=4.5, hi=11.5, name="shift collar")
    ring["faces"].update({"north": gb(8, 9, 15, 16), "south": gb(8, 9, 15, 16), "up": turned_brass(0, 0, 7, 1),
                          "down": turned_brass(0, 3, 7, 4), "east": turned_brass(0, 0, 1, 7), "west": turned_brass(0, 0, 1, 7)})

    def lever(apart):
        arm = {"from": [7.25, 11.5, 7.5], "to": [8.75, 15, 8.5], "name": "lever", "faces": {
            "north": gb(12, 1, 13.5, 4.5), "south": gb(12, 1, 13.5, 4.5), "east": gb(12, 1, 13, 4.5), "west": gb(12, 1, 13, 4.5),
            "up": gb(12, 1, 13.5, 2)}}
        # the knob turned brass, lit across its top and round its upper edge (on the collar's sheet it took the bore's
        # dark pixels, a black eye in it)
        knob = {"from": [7, 14.5, 7.25], "to": [9, 16, 8.75], "name": "knob", "faces": {
            "north": turned_brass(0, 1, 2, 2.5), "south": turned_brass(0, 1, 2, 2.5), "east": turned_brass(0, 1, 1.5, 2.5),
            "west": turned_brass(0, 1, 1.5, 2.5), "up": turned_brass(0, 0, 2, 1.5), "down": turned_brass(0, 3, 2, 4.5)}}
        if apart:
            for e in (arm, knob):
                e["rotation"] = {"angle": 22.5, "axis": "x", "origin": [8, 11.5, 8]}
        return [arm, knob]

    for apart in (False, True):
        model("clutch" + ("_apart" if apart else ""), ends + [ring] + lever(apart))
    drum_side = gb(1, 1, 4.5, 7)
    model("clutch_half", [rod(0, 8, ends=()),
                          {"from": [5, 5, 4], "to": [11, 11, 7.5], "name": "drum", "faces": {
                              "north": gb(1, 1, 7, 7), "south": gb(0, 9, 5, 14),
                              "east": drum_side, "west": drum_side, "up": drum_side, "down": drum_side}}])
    blockstate("clutch", {"variants": {f"axis={a},powered={str(p).lower()}": {
        "model": f"{NS}:block/clutch" + ("_apart" if p else ""), **t} for a, t in axis_turn.items() for p in (False, True)}})

    # ---- the Bevel Gearbox
    cabinet = {"from": [4, 4, 4], "to": [12, 12, 12], "name": "gearbox", "faces": {d: gb(0, 0, 8, 8) for d in DIRS}}
    model("bevel_gearbox", [cabinet])
    model("bevel_gearbox_collar", [collar(3.5, 4)])
    model("bevel_gearbox_stub", [rod(0, 3.5, ends=("north",))])
    parts = [{"apply": {"model": f"{NS}:block/bevel_gearbox"}}]
    for prop in ("input", "output"):
        for facing, turn in TURN_NORTH.items():
            parts.append({"when": {prop: facing}, "apply": {"model": f"{NS}:block/bevel_gearbox_collar", **turn}})
    blockstate("bevel_gearbox", {"multipart": parts})

    # ---- the Reversing Gear: the gearbox's cabinet in line, its idler's boss on its east side, its lever on top
    # the boss six across in the block's own pixels, a black iron disc in a pixel-round brass rim, and on it the steel cap
    # of the idler's pin, two across and half a pixel proud (its own sheet, gen_tec's idler_boss): it was the shaft
    # collar's face, five across, whose black bore in a brass square read as an empty socket - with the band rising over
    # it, a padlock
    boss_tex = lambda u0, v0, u1, v1: {"texture": "#boss", "uv": [u0, v0, u1, v1]}
    boss_edge = boss_tex(12, 5, 13, 11)
    boss = {"from": [12, 5, 5], "to": [13, 11, 11], "name": "idler boss", "faces": {
        "east": boss_tex(5, 5, 11, 11), "north": boss_edge, "south": boss_edge, "up": boss_edge, "down": boss_edge}}
    cap_edge = boss_tex(13, 7, 13.5, 9)
    boss_cap = {"from": [13, 7, 7], "to": [13.5, 9, 9], "name": "idler cap", "faces": {
        "east": boss_tex(7, 7, 9, 9), "north": cap_edge, "south": cap_edge, "up": cap_edge, "down": cap_edge}}
    boss_sheet = {"boss": f"{NS}:block/reversing_gear_boss"}
    # a brass band round the case under the lever, a quarter pixel proud, so the lever rises out of a fitting rather than
    # from the bare lid, and the gear reads apart from the Bevel Gearbox at a glance: lit across its top, its sides the
    # brass's face, its rims the shift collar's lit and shaded edges
    band = {"from": [3.75, 3.75, 7.5], "to": [12.25, 12.25, 8.5], "name": "band", "faces": {
        "up": turned_brass(0, 0, 8.5, 1), "down": turned_brass(0, 3, 8.5, 4), "east": turned_brass(0, 2, 1, 4.5),
        "west": turned_brass(0, 2, 1, 4.5), "north": gb(8, 9, 15, 16), "south": gb(8, 9, 15, 16)}}

    def shift_lever(straight):
        arm = {"from": [7.25, 12, 7.5], "to": [8.75, 15, 8.5], "name": "lever", "faces": {
            "north": gb(12, 1, 13.5, 4), "south": gb(12, 1, 13.5, 4), "east": gb(12, 1, 13, 4), "west": gb(12, 1, 13, 4),
            "up": gb(12, 1, 13.5, 2)}}
        knob = {"from": [7, 14.5, 7.25], "to": [9, 16, 8.75], "name": "knob", "faces": {
            "north": turned_brass(0, 1, 2, 2.5), "south": turned_brass(0, 1, 2, 2.5), "east": turned_brass(0, 1, 1.5, 2.5),
            "west": turned_brass(0, 1, 1.5, 2.5), "up": turned_brass(0, 0, 2, 1.5), "down": turned_brass(0, 3, 2, 4.5)}}
        for e in (arm, knob):
            e["rotation"] = {"angle": 22.5 if straight else -22.5, "axis": "x", "origin": [8, 12, 8]}
        return [arm, knob]

    # no half collars at its faces: its turning shaft ends reach them, as the Bevel Gearbox's do (a collar's face there
    # stood in the plane of the turning end, and flickered)
    reverser = [cabinet, collar(3.5, 4), collar(12, 12.5), boss, boss_cap, band]
    for straight in (False, True):
        model("reversing_gear" + ("_straight" if straight else ""), reverser + shift_lever(straight), **boss_sheet)
    blockstate("reversing_gear", {"variants": {f"axis={a},powered={str(p).lower()}": {
        "model": f"{NS}:block/reversing_gear" + ("_straight" if p else ""), **t} for a, t in axis_turn.items() for p in (False, True)}})

    # ---- their items: as they look set down and turning nowhere - a shaft and a clutch lying across, a gearbox with its
    # input at the back and its output to the right, both shaft ends out
    model("shaft_item", ends + [rod(0, 16, ends=())])
    mirrored = lambda e: {**e, "from": [e["from"][0], e["from"][1], 16 - e["to"][2]], "to": [e["to"][0], e["to"][1], 16 - e["from"][2]],
                          "faces": {({"north": "south", "south": "north"}.get(d, d)): f for d, f in e["faces"].items()}}
    half = json.loads((ASSETS / "models/block/clutch_half.json").read_text(encoding="utf-8"))["elements"]
    model("clutch_item", ends + [ring] + lever(False) + half + [mirrored(e) for e in half])
    east = lambda e: {**e, "from": [16 - e["to"][2], e["from"][1], e["from"][0]], "to": [16 - e["from"][2], e["to"][1], e["to"][0]],
                      "faces": {({"north": "east", "east": "south", "south": "west", "west": "north"}.get(d, d)): f
                                for d, f in e["faces"].items()}}
    gear_parts = [collar(3.5, 4), rod(0, 3.5, ends=("north",))]
    model("bevel_gearbox_item", [cabinet] + gear_parts + [east(e) for e in gear_parts])
    stub = rod(0, 3.5, ends=("north",))
    model("reversing_gear_item", reverser + shift_lever(False) + [stub, mirrored(stub)], **boss_sheet)
    for name in ("shaft", "clutch", "bevel_gearbox", "reversing_gear"):
        # dropped, a shaft lies as large as a dropped stick, a little less; the housed ones - the clutch too - as a dropped
        # block (at a rod's scale a clutch lay twice the Reversing Gear's size beside it: r21 review, L-gr-3)
        ground = 0.35 if name == "shaft" else 0.3
        # held, lifted clear of the screen's foot as the belt and the Storage Cable are: the rod lay along its edge, only
        # a cap showing, and the boxes showed their tops (r21 review, L-fp30-1, L-fp30-3); the gearbox's box drawn back
        # over the pivot, its two stubs out to the right and the back
        held = [0, 3, 0] if name == "shaft" else [-1, 2.5, 1] if name == "bevel_gearbox" else [0, 2.5, 0]
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{NS}:block/{name}_item", "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [ground, ground, ground]},
            "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": held, "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.5, 0.5, 0.5]}}})
        item(name, f"{NS}:item/{name}")


# a Hobson's Joint's rods: how far out from each hub's axis they stand (client.ShaftRenderer's ROD_RADIUS), a sixth of a
# turn apart, the first a twelfth round from the hub's top; each arm reaching this far back from the rod's bend
HOBSON_R, HOBSON_RODS, HOBSON_ARM = 2.0, 6, 4.75
# each hub, along its shaft from the joint's face: far enough in that the other hub's rods, at their nearest, pass clear
HOBSON_HUB = (4.4, 5.4)


def hobson_joint():
    """
    Hobson's Joint (shaft.HobsonJointBlock), open to be seen. Standing: a base plate of Nookworks' black iron with a
    brass bolt at each corner (left out where a shaft comes up through the floor); at each side a shaft goes out of, an
    iron bearing plate standing on its foot, a brass bushing round the shaft on its inner face; where a shaft goes up or
    down, a brass collar at the face. Turning (the renderer): each hub, a pixel-round brass disc on a black iron spindle,
    drawn pointing north; and a rod, an L of bright polished steel (its own texture, gen_tec's hobson_rod, so it reads
    going round against the brass and iron), its bend at the block's middle, an arm back along -x and an arm back along -z.

    The rods' arms end inside their hubs at their nearest (a quarter pixel in) and short of the bearing plates at their
    farthest (a quarter pixel off): HOBSON_R, HOBSON_HUB and HOBSON_ARM keep the whole joint inside its block, and every
    rod clear of the spindles, the other hub and each other, at any angle.
    """
    gb = lambda u0, v0, u1, v1, **extra: {"texture": "#gearbox", "uv": [u0, v0, u1, v1], **extra}
    # its brass edges in Nookworks' turned brass as the Shaft's collars are (rows 0..1 lit, 2..4 its face, 5 shaded),
    # each a window as large as its face: one texel of the gearbox collar's lit corner stretched over them made the
    # collar, the hubs' rims and the bolts flat pale card
    brass = lambda u0, v0, u1, v1: {"texture": "#brass", "uv": [u0, v0, u1, v1]}
    iron = lambda **extra: {"texture": "#iron", **extra}
    steel = {"texture": "#steel"}
    textures = {"gearbox": f"{NS}:block/conveyor_gearbox", "iron": "nookworks:block/black_iron", "steel": f"{NS}:block/hobson_rod",
                "hub": f"{NS}:block/hobson_hub", "brass": "nookworks:block/brass_fitting", "particle": "nookworks:block/black_iron"}

    def box(frm, to, name, faces):
        return {"from": frm, "to": to, "name": name, "faces": faces}

    def model(name, elements):
        block_model(name, {"parent": "minecraft:block/block", "textures": textures, "elements": elements})

    # ---- standing
    # each bolt's head lit across its top, its sides the brass's face under it
    bolts = [box([x, 1, z], [x + 1, 1.5, z + 1], "bolt", {"up": brass(0, 0, 1, 1), **{d: brass(0, 2, 1, 2.5) for d in
                                                                                      ("north", "east", "south", "west")}})
             for x in (1.5, 13.5) for z in (1.5, 13.5)]
    base = box([0.5, 0, 0.5], [15.5, 1, 15.5], "base plate", {d: iron(cullface="down") if d == "down" else iron() for d in DIRS})
    model("hobson_joint_base", [base] + bolts)

    def bearing(lift):
        """The bearing plate at the north face, on its foot on the base plate (lift 1) or on the floor (0)."""
        foot = box([4, lift, 0.5], [12, lift + 1, 3], "foot", {d: iron() for d in DIRS})
        upright = box([5, lift + 1, 0], [11, 10, 1], "plate", {d: iron() for d in DIRS})
        cap = box([6, 10, 0], [10, 11, 1], "cap", {d: iron() for d in ("north", "east", "south", "west", "up")})
        # the bushing a brass ring on the plate's inner face, round the shaft (drawn on it: the rods come within a quarter
        # pixel of the plate, where a ring standing proud would be in their way)
        bushing = box([5.5, 5.5, 1.05], [10.5, 10.5, 1.05], "bushing", {"south": gb(0, 9, 5, 14)})
        return [foot, upright, cap, bushing]

    model("hobson_joint_bearing", bearing(1))
    model("hobson_joint_bearing_low", bearing(0))
    collar = box([5.5, 5.5, 0], [10.5, 10.5, 1], "collar", {"north": gb(0, 9, 5, 14), "south": gb(0, 9, 5, 14),
                                                            "east": brass(0, 0, 1, 5), "west": brass(0, 0, 1, 5),
                                                            "up": brass(0, 0, 5, 1), "down": brass(0, 5, 5, 6)})
    model("hobson_joint_collar", [collar])
    sides = "north|east|south|west|up"
    parts = [{"when": {"input": sides, "output": sides}, "apply": {"model": f"{NS}:block/hobson_joint_base"}}]
    for prop, other in (("input", "output"), ("output", "input")):
        for facing, turn in TURN_NORTH.items():
            if facing in ("up", "down"):
                parts.append({"when": {prop: facing}, "apply": {"model": f"{NS}:block/hobson_joint_collar", **turn}})
            else:
                parts.append({"when": {prop: facing, other: sides}, "apply": {"model": f"{NS}:block/hobson_joint_bearing", **turn}})
                parts.append({"when": {prop: facing, other: "down"}, "apply": {"model": f"{NS}:block/hobson_joint_bearing_low", **turn}})
    blockstate("hobson_joint", {"multipart": parts})

    # ---- turning: a hub on its spindle, pointing north; a rod, its bend at the middle
    h0, h1 = HOBSON_HUB
    spindle = box([7, 7, 0], [9, 9, h0], "spindle", {"north": iron(uv=[7, 7, 9, 9]), "east": iron(), "west": iron(), "up": iron(),
                                                    "down": iron()})
    # the hub's rim the two crossed boxes' sides; its two faces one disc over both, a texture of its own drawn to the
    # same pixel-round shape (its corner texels clear): each box's faces of its own met in one plane where they crossed,
    # and flickered as the hub turned
    # the rim's faces in the turned brass's rows by their height on the disc (5..11): the tops lit, the undersides
    # shaded, the sides lit along their top - the wide box's (6..10) from row 1, the tall one's (5..11) from row 0
    disc = {"texture": "#hub", "uv": [5, 5, 11, 11]}
    depth = h1 - h0
    hub = [box([5, 6, h0], [11, 10, h1], "hub", {"east": brass(0, 1, depth, 5), "west": brass(0, 1, depth, 5), "up": brass(0, 0, 6, depth),
                                                 "down": brass(0, 5, 6, 5 + depth)}),
           box([6, 5, h0], [10, 11, h1], "hub", {"east": brass(0, 0, depth, 6), "west": brass(0, 0, depth, 6), "up": brass(0, 0, 4, depth),
                                                 "down": brass(0, 5, 4, 5 + depth)}),
           box([5, 5, h0], [11, 11, h1], "hub face", {"north": dict(disc), "south": dict(disc)})]
    model("hobson_joint_hub", [spindle] + hub)

    def rod(cx, cy, cz):
        """A rod with its bend at (cx, cy, cz) pixels off the middle, in the joint's own frame."""
        lo = lambda c: 8 + c - 0.5
        hi = lambda c: 8 + c + 0.5
        return [box([8 + cx - HOBSON_ARM, lo(cy), lo(cz)], [hi(cx), hi(cy), hi(cz)], "rod", {d: dict(steel) for d in DIRS}),
                box([lo(cx), lo(cy), 8 + cz - HOBSON_ARM], [hi(cx), hi(cy), lo(cz)], "rod",
                    {d: dict(steel) for d in ("east", "west", "up", "down", "north")})]

    model("hobson_joint_rod", rod(0, 0, 0))

    # ---- its item: its input at the back (north), its output to the right (east), the rods a twelfth of a turn on from
    # where the renderer rests them (ShaftRenderer's +30): at that rest, seen in a slot, the two upper rods' gaps over
    # the lower rods' V read as a pair of eyes over a grin; a twelfth on, the rods stack as even nested chevrons. The
    # renderer turns them through this angle anyway, so every clearance holds. The joint's frame there: its +x south,
    # its +z west, its +y up
    def to_item(e):
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        return {**e, "from": [16 - z1, y0, x0], "to": [16 - z0, y1, x1], "faces": {d: dict(steel) for d in DIRS}}

    rods = []
    for i in range(HOBSON_RODS):
        a = math.radians(i * 360 / HOBSON_RODS)
        rods += [to_item(e) for e in rod(HOBSON_R * math.sin(a), HOBSON_R * math.cos(a), HOBSON_R * math.sin(a))]
    east = lambda e: {**e, "from": [16 - e["to"][2], e["from"][1], e["from"][0]], "to": [16 - e["from"][2], e["to"][1], e["to"][0]],
                      "faces": {({"north": "east", "east": "south", "south": "west", "west": "north"}.get(d, d)): f
                                for d, f in e["faces"].items()}}
    turning = [spindle] + hub
    model("hobson_joint_item", [base] + bolts + bearing(1) + [east(e) for e in bearing(1)] + turning + [east(e) for e in turning] + rods)
    # seen from the south-west, its open corner, wherever it is shown - in the inventory, in hand, in an item frame, on a
    # shelf (FRONT_DISPLAY's turns): from the north-east, as the game shows a block, its two bearing plates stood in
    # front of the hubs and rods. In a slot as large as fits it (the user, 2026-10-31: at 0.8 its base plate's corners
    # stood out of the slot - fifteen pixels across seen corner on), lifted to the slot's middle, being eleven high
    write(ASSETS / "models/item/hobson_joint.json", {"parent": f"{NS}:block/hobson_joint_item", "display": {
        "gui": {"rotation": [30, 45, 0], "translation": [0, 1.5, 0], "scale": [0.7, 0.7, 0.7]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
        "on_shelf": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
        "firstperson_righthand": {"rotation": [0, 315, 0], "translation": [0, 2.5, 0], "scale": [0.5, 0.5, 0.5]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.5, 0.5, 0.5]}}})
    item("hobson_joint", f"{NS}:item/hobson_joint")


# a Utility Pole insulator's layers, foot to top: half its width, from, to, and the row of its texture its sides take
# (the neck and the crown's foot in the sheds' shade) - narrower than the pole: as wide as it, a lone pole read as a
# little figure with white hands. As UtilityPoleBlock.INSULATOR; the wire, a pixel thick, is bound round the crown,
# as high as it (WireSpans.TIE_Y its middle)
INSULATOR_LAYERS = ((1.5, 12, 13, 4), (1, 13, 13.5, 6), (1.25, 13.5, 14.5, 4), (0.75, 14.5, 15.5, 5))
# its crossarm's braces: from the pole, this high, up to the arm's underside this far out from the pole's middle
BRACE_FOOT, BRACE_REACH = 6, 4
# how high the top pole's timber stands: a pixel over its crossarm (10 to 12)
POLE_TOP = 13


def utility_pole():
    """
    The Utility Pole, drawn facing north (its crossarm across, east to west), in parts its blockstate puts together as a
    stack of poles stands: the timber pole; its steel shoe, on the bottom pole of a stack only (a shoe at every seam read
    as black rings up the pole); the crossarm, braced up to it from the pole by two steel straps, and its two porcelain
    insulators, on the top one only - each insulator a shed, a neck, a smaller shed and a crown, where the wire is bound
    (WireSpans.TIE_Y), two pixels in from the arm's tip (WireSpans.INSULATOR). The crossarm's grain runs along it, its
    ends cut across the grain. The top pole's timber ends a pixel over the crossarm (POLE_TOP), its end grain up as the
    crossarm's cut ends show theirs. Its item all three, the top pole's.
    """
    pole = {"pole": "minecraft:block/stripped_spruce_log", "top": "minecraft:block/stripped_spruce_log_top",
            "particle": "minecraft:block/stripped_spruce_log"}
    block_model("utility_pole_shaft", {"parent": "minecraft:block/block", "textures": pole, "elements": [
        {"from": [6, 0, 6], "to": [10, 16, 10], "name": "pole", "faces": {
            **{d: {"texture": "#pole", "uv": [6, 0, 10, 16]} for d in SIDES},
            "up": {"texture": "#top", "uv": [6, 6, 10, 10], "cullface": "up"},
            "down": {"texture": "#top", "uv": [6, 6, 10, 10], "cullface": "down"}}}]})
    # the top pole's timber, cut off a pixel over the crossarm (UtilityPoleBlock.SHAFT_TOP): run up to the block's top,
    # the four pixels over the arm read with the insulators as a little figure's head between white fists
    block_model("utility_pole_shaft_top", {"parent": "minecraft:block/block", "textures": pole, "elements": [
        {"from": [6, 0, 6], "to": [10, POLE_TOP, 10], "name": "pole", "faces": {
            **{d: {"texture": "#pole", "uv": [6, 16 - POLE_TOP, 10, 16]} for d in SIDES},
            "up": {"texture": "#top", "uv": [6, 6, 10, 10]},
            "down": {"texture": "#top", "uv": [6, 6, 10, 10], "cullface": "down"}}}]})
    block_model("utility_pole_shoe", {"parent": "minecraft:block/block", "textures": {
        "shoe": "nookworks:block/machine_bottom", "bolt": "nookworks:block/brass_fitting", "particle": "nookworks:block/machine_bottom"},
        "elements": [
            {"from": [5, 0, 5], "to": [11, 2, 11], "name": "shoe", "faces": {
                **{d: {"texture": "#shoe", "uv": [5, 14, 11, 16]} for d in SIDES},
                "up": {"texture": "#shoe", "uv": [5, 5, 11, 11]}, "down": {"texture": "#shoe", "uv": [5, 5, 11, 11], "cullface": "down"}}},
        ] + [{"from": [x, 2, z], "to": [x + 1, 2.5, z + 1], "name": "bolt", "faces": {  # a bolt head on the shoe's rim, each side
                **{d: {"texture": "#bolt", "uv": [0, 0, 1, 0.5]} for d in SIDES}, "up": {"texture": "#bolt", "uv": [0, 0, 1, 1]}}}
             for x, z in ((5, 7.5), (10, 7.5), (7.5, 5), (7.5, 10))]})
    grain = {"texture": "#pole", "uv": [7, 0, 9, 16], "rotation": 90}  # along the arm, as a log lies
    elements = [{"from": [0, 10, 7], "to": [16, 12, 9], "name": "crossarm", "faces": {
        "north": grain, "south": grain, "up": grain, "down": grain,
        "east": {"texture": "#top", "uv": [7, 7, 9, 9]}, "west": {"texture": "#top", "uv": [7, 7, 9, 9]}}}]
    for c in (2, 14):
        for h, y0, y1, row in INSULATOR_LAYERS:
            w = 2 * h
            elements.append({"from": [c - h, y0, 8 - h], "to": [c + h, y1, 8 + h], "name": "insulator", "faces": {
                **{d: {"texture": "#insulator", "uv": [0, row, w, row + y1 - y0]} for d in SIDES},
                "up": {"texture": "#insulator", "uv": [0, 0, w, w]}, "down": {"texture": "#insulator", "uv": [0, 12, w, 12 + w]}}})
    # the braces, a galvanised steel strap each side from the pole up to the crossarm's underside, as a power pole's
    # crossarm is braced: each laid along the line from its foot to its head, its ends a little into the pole and arm;
    # half a pixel thick in the arm's plane, a pixel wide across it, so with the crossarm end on (walking along a line)
    # its broad face shows as grey steel, lit along one edge (a half-pixel rod of the darkest machine steel read there as
    # a black scratch on the timber); its narrow faces, seen with the arm across, the strap's face (pole_brace's columns)
    for side in (-1, 1):
        foot = (8 + 2 * side, BRACE_FOOT)
        head = (8 + BRACE_REACH * side, 10)
        mx, my = (foot[0] + head[0]) / 2, (foot[1] + head[1]) / 2
        length = math.dist(foot, head) + 0.5
        lean = math.degrees(math.atan2(head[0] - foot[0], head[1] - foot[1]))
        broad = {"texture": "#brace", "uv": [0.5, 0, 1.5, length]}
        narrow = {"texture": "#brace", "uv": [1, 0, 1.5, length]}
        elements.append({"from": [mx - 0.25, my - length / 2, 7.5], "to": [mx + 0.25, my + length / 2, 8.5], "name": "brace",
                         "rotation": {"origin": [mx, my, 8], "axis": "z", "angle": -lean},
                         "faces": {"east": dict(broad), "west": dict(broad), "north": dict(narrow), "south": dict(narrow),
                                   "up": {"texture": "#brace", "uv": [1, 0, 1.5, 1]}, "down": {"texture": "#brace", "uv": [1, 0, 1.5, 1]}}})
    block_model("utility_pole_arm", {"parent": "minecraft:block/block", "textures": {
        **pole, "insulator": f"{NS}:block/insulator", "brace": f"{NS}:block/utility_pole_brace"}, "elements": elements})
    utility_pole_feed()
    parts = [{"when": {"top": "false"}, "apply": {"model": f"{NS}:block/utility_pole_shaft"}},
             {"when": {"top": "true"}, "apply": {"model": f"{NS}:block/utility_pole_shaft_top"}},
             {"when": {"base": "true"}, "apply": {"model": f"{NS}:block/utility_pole_shoe"}}]
    for facing in ("north", "east", "south", "west"):
        parts.append({"when": {"top": "true", "facing": facing}, "apply": {"model": f"{NS}:block/utility_pole_arm", **TURN_NORTH[facing]}})
    # a feed into each side the bottom pole gives to (UtilityPoleBlock#feedTo); toward a Nookworks Energy Cable, whose
    # own arm stops at the block's edge at its middle, that cable drawn on to the pole, as into the next cable (its own
    # arm model: the flange at the edge against the cable's, its collar, its run up to the post)
    for side in ("north", "east", "south", "west"):
        parts.append({"when": {"base": "true", side: "true"}, "apply": {"model": f"{NS}:block/utility_pole_feed", **TURN_NORTH[side]}})
        parts.append({"when": {"base": "true", side: "cable"}, "apply": {"model": "nookworks:block/energy_cable_side", **TURN_NORTH[side]}})
    blockstate("utility_pole", {"multipart": parts})
    # the item: the whole pole, its crossarm across the slot, filling it as vanilla's end rod's custom display does
    combined("utility_pole_item", ("utility_pole_shaft_top", "utility_pole_shoe", "utility_pole_arm"))
    write(ASSETS / "models/item/utility_pole.json", {"parent": f"{NS}:block/utility_pole_item", "display": {
        "gui": {"rotation": [30, 225, 0], "translation": [0, -0.5, 0], "scale": [0.85, 0.85, 0.85]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
        # held with its crossarm nearly across the view and lifted into it, a T with an insulator at each end (block/block's
        # turn pointed the arm into the screen, the insulators stacked over the pole's top); the left hand mirrors it
        "firstperson_righthand": {"rotation": [0, 15, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]}}})
    item("utility_pole", f"{NS}:item/utility_pole")


def utility_pole_feed():
    """
    A pole's feed into the block beside its foot (UtilityPoleBlock's FEED_SHAPES), drawn toward the north: a length of
    Nookworks' energy cable, two across, just over the shoe's bolts, from the pole to the block's face, plugged in at each
    end with Nookworks' copper flange, three across, as its own cable plugs into a machine - and a grey collar on it near
    the pole, as on Nookworks' cable's arm. All of Nookworks' energy cable texture (its dark run, grey collar, copper
    flange), so it reads as that cable: power going in there.
    """
    run = {"texture": "#cable", "uv": [2, 2, 6, 4]}
    run_top = {"texture": "#cable", "uv": [2, 2, 4, 6]}

    def flange(z0, z1, cull):
        face = {"texture": "#cable", "uv": [9.5, 9.5, 12.5, 12.5]}
        return {"from": [6.5, 2.5, z0], "to": [9.5, 5.5, z1], "name": "flange", "faces": {
            "north": {**face, **({"cullface": "north"} if cull else {})}, "south": dict(face),
            "east": {"texture": "#cable", "uv": [9, 9.5, 10, 12.5]}, "west": {"texture": "#cable", "uv": [9, 9.5, 10, 12.5]},
            "up": {"texture": "#cable", "uv": [9.5, 9, 12.5, 10]}, "down": {"texture": "#cable", "uv": [9.5, 9, 12.5, 10]}}}

    collar = {"texture": "#cable", "uv": [1, 9, 3.5, 11.5]}
    block_model("utility_pole_feed", {"parent": "minecraft:block/block", "textures": {
        "cable": "nookworks:block/energy_cable", "particle": "nookworks:block/energy_cable"}, "elements": [
        flange(0, 1, True),
        {"from": [7, 3, 1], "to": [9, 5, 5], "name": "cable", "faces": {"east": run, "west": run, "up": run_top, "down": run_top}},
        {"from": [6.75, 2.75, 3.75], "to": [9.25, 5.25, 4.5], "name": "collar", "faces": {
            "north": collar, "south": collar, "east": {"texture": "#cable", "uv": [1, 9, 1.75, 11.5]},
            "west": {"texture": "#cable", "uv": [1, 9, 1.75, 11.5]}, "up": {"texture": "#cable", "uv": [1, 9, 3.5, 9.75]},
            "down": {"texture": "#cable", "uv": [1, 9, 3.5, 9.75]}}},
        flange(5, 6, False),
    ]})


def wire_coil():
    """The Power Wire's item (wire_coil): its cable drum with the bared end hanging, or - while a wire started from it is
    paid out to a pole (nooktech:wire_start) - with its end run off out of the slot, toward the pole."""
    flat_item("wire_coil")
    write(ASSETS / "models/item/wire_coil_started.json", {"parent": "minecraft:item/generated",
                                                          "textures": {"layer0": f"{NS}:item/wire_coil_started"}})
    write(ASSETS / "items" / "wire_coil.json", {"model": {"type": "minecraft:condition", "property": "minecraft:has_component",
        "component": f"{NS}:wire_start", "on_true": {"type": "minecraft:model", "model": f"{NS}:item/wire_coil_started"},
        "on_false": {"type": "minecraft:model", "model": f"{NS}:item/wire_coil"}}})


def zipline_trolley():
    """A Zipline Handle on its cable, as ZiplineTrolleyRenderer draws it over a rider (and ZiplineRiding draws its grip
    in a rider's own view): three models, all drawn with the cable running north to south through (8, 11, 8), the way
    the trolley runs to the south. The pulley - grooved, its flanges either side of the cable, its core resting on it -
    turns on its own as it rolls (its own model, about its axle at (8, 13.5, 8)); its frame is two dark steel cheeks
    either side of it, a brass axle through them, a yoke joining them under the cable and a strap down from the yoke to
    the grip; the grip is a steel bar across the way it runs, as wide as a player's shoulders, wooden where a rider's fists
    close on it, its middle 0.6 blocks under the cable (ZiplineTrolley.DROP)."""
    tex = {"steel": "nookworks:block/galvanized_steel", "dark": "nookworks:block/black_iron",
           "brass": "nookworks:block/brass_fitting", "wood": "minecraft:block/spruce_planks"}
    parent = "minecraft:block/block"
    wheel = []
    for x0, x1 in ((6.75, 7.5), (8.5, 9.25)):  # the flanges, 2.5 across
        for dz, dy in ((1.0, 2.5), (2.0, 2.0), (2.5, 1.0)):
            wheel.append({"from": [x0, 13.5 - dy, 8 - dz], "to": [x1, 13.5 + dy, 8 + dz], "name": "flange", "faces": faces("#steel")})
    for dz, dy in ((0.75, 2.0), (1.5, 1.5), (2.0, 0.75)):  # the groove's floor, 2 across, on the cable
        wheel.append({"from": [7.5, 13.5 - dy, 8 - dz], "to": [8.5, 13.5 + dy, 8 + dz], "name": "core", "faces": faces("#dark")})
    for x0, x1 in ((6.7, 6.75), (9.25, 9.3)):  # a hole either side of the hub, to see it turn by
        for y0 in (11.6, 14.65):
            wheel.append({"from": [x0, y0, 7.625], "to": [x1, y0 + 0.75, 8.375], "name": "hole", "faces": faces("#dark")})
    write(ASSETS / "models/item/zipline_trolley_wheel.json", {"parent": parent, "textures": {**tex, "particle": tex["steel"]},
                                                              "elements": wheel})
    write(ASSETS / "models/item/zipline_trolley_frame.json", {"parent": parent, "textures": {**tex, "particle": tex["dark"]}, "elements": [
        {"from": [6.25, 8.5, 6.5], "to": [6.75, 14.25, 9.5], "name": "cheek", "faces": faces("#dark")},
        {"from": [9.25, 8.5, 6.5], "to": [9.75, 14.25, 9.5], "name": "cheek", "faces": faces("#dark")},
        {"from": [5.75, 13, 7.5], "to": [10.25, 14, 8.5], "name": "axle", "faces": faces("#brass")},
        {"from": [6.25, 8.5, 7], "to": [9.75, 9.5, 9], "name": "yoke", "faces": faces("#dark")},
        {"from": [7.5, 2.5, 7.6], "to": [8.5, 8.5, 8.4], "name": "strap", "faces": faces("#dark")},
        {"from": [7, 1.9, 7.1], "to": [9, 2.9, 8.9], "name": "clamp", "faces": faces("#dark")},
    ]})
    write(ASSETS / "models/item/zipline_trolley_grip.json", {"parent": parent, "textures": {**tex, "particle": tex["steel"]}, "elements": [
        {"from": [0.5, 0.7, 7.3], "to": [15.5, 2.1, 8.7], "name": "bar", "faces": faces("#steel")},
        {"from": [0.25, 0.4, 7], "to": [4.25, 2.4, 9], "name": "grip", "faces": faces("#wood")},
        {"from": [11.75, 0.4, 7], "to": [15.75, 2.4, 9], "name": "grip", "faces": faces("#wood")},
    ]})


def zipline_anchor():
    """
    The Zipline Anchor, three blocks high, in Nookworks' dark steel (its textures from tools/textures/gen_tec.py, laid out
    for these parts): a square post four pixels across standing on a foot plate bolted down at its corners, braced by a
    stepped gusset each way; a brass band at the foot of each block above, where the post's lengths are joined; at the
    top a cap over a brass band, and on the cap a steel eye the cable is made fast to, a pixel and a half high, its top
    catching the light and its inside dark - the cable's tie (ZiplineAnchorBlockEntity.TIE_Y) through it just over that
    dark floor, so a cable from any side runs into it. As ZiplineAnchorBlock's shapes. The handle on the cable
    (zipline_trolley); the cable itself is drawn by client/ZiplineRenderer.
    """
    tex = {"post": f"{NS}:block/zipline_anchor_post", "plate": f"{NS}:block/zipline_anchor_plate", "brass": "nookworks:block/brass_fitting",
           "eye": "nookworks:block/galvanized_steel", "hole": "nookworks:block/black_iron", "particle": f"{NS}:block/zipline_anchor_post"}

    def post(y0, y1):
        """A length of the post: its ends always against another length, the plate or the cap's band, so no faces there."""
        return {"from": [6, y0, 6], "to": [10, y1, 10], "name": "post", "faces": {
            d: {"texture": "#post", "uv": [6, 16 - y1, 10, 16 - y0]} for d in SIDES}}

    def band(y, lo=5.75, hi=10.25):
        """A brass band a pixel high round the post (or under the cap), lit along its top."""
        w = hi - lo
        return {"from": [lo, y, lo], "to": [hi, y + 1, hi], "name": "band", "faces": {
            **{d: {"texture": "#brass", "uv": [0, 2, w, 3]} for d in SIDES},
            "up": {"texture": "#brass", "uv": [0, 0, w, w]}, "down": {"texture": "#brass", "uv": [0, 5, w, 5 + w]}}}

    def dark(frm, to):
        """A small piece of the plate's steel (a gusset's step, the eye's neck), its faces from the plate's middle."""
        size = [to[i] - frm[i] for i in range(3)]
        face = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}
        return {"from": frm, "to": to, "name": "gusset", "faces": {
            d: {"texture": "#plate", "uv": [6, 6, 6 + size[a], 6 + size[b]]} for d, (a, b) in face.items()}}

    foot = [{"from": [2, 0, 2], "to": [14, 2, 14], "name": "plate", "faces": {
        **{d: {"texture": "#plate", "uv": [2, 14, 14, 16]} for d in SIDES},
        "up": {"texture": "#plate", "uv": [2, 2, 14, 14]}, "down": {"texture": "#plate", "uv": [2, 2, 14, 14], "cullface": "down"}}},
        post(2, 16)]
    for x, z in ((3, 3), (12, 3), (3, 12), (12, 12)):  # the studs at the plate's corners
        foot.append({"from": [x, 2, z], "to": [x + 1, 2.5, z + 1], "name": "stud", "faces": {
            **{d: {"texture": "#plate", "uv": [x, z, x + 1, z + 0.5]} for d in SIDES}, "up": {"texture": "#plate", "uv": [x, z, x + 1, z + 1]}}})
    for step, length in enumerate((3, 2, 1)):  # a gusset each way, stepped up against the post
        y = 2 + step
        foot += [dark([10, y, 7.5], [10 + length, y + 1, 8.5]), dark([6 - length, y, 7.5], [6, y + 1, 8.5]),
                 dark([7.5, y, 10], [8.5, y + 1, 10 + length]), dark([7.5, y, 6 - length], [8.5, y + 1, 6])]
    block_model("zipline_anchor_foot", {"parent": "minecraft:block/block", "textures": tex, "elements": foot})
    block_model("zipline_anchor_post", {"parent": "minecraft:block/block", "textures": tex, "elements": [
        post(0, 16), band(0)]})
    eye = {"texture": "#eye"}

    def ring(frm, to, **skip):
        """A side of the eye: its sides the steel's own, lit along their top row; its top the steel's brightest, so the
        ring reads from above against the cap (in one grey it read as a slab)."""
        f = faces("#eye", **skip)
        f["up"] = {"texture": "#eye", "uv": [1, 6, 1 + to[0] - frm[0], 6 + to[2] - frm[2]]}
        return {"from": frm, "to": to, "name": "eye", "faces": f}

    block_model("zipline_anchor_top", {"parent": "minecraft:block/block", "textures": tex, "elements": [
        post(0, 11), band(0), band(11, 4, 12),
        {"from": [4, 12, 4], "to": [12, 14, 12], "name": "cap", "faces": {
            **{d: {"texture": "#plate", "uv": [4, 14, 12, 16]} for d in SIDES}, "up": {"texture": "#plate", "uv": [4, 4, 12, 12]}}},
        {"from": [7, 14, 7], "to": [9, 14.5, 9], "name": "neck", "faces": {d: eye for d in (*SIDES, "up")}},
        # the eye: a square ring standing on the neck, four across, the cable tied through it; inside it a floor of black
        # iron, so it reads as a hole from above and from the side (the cap's plate seen through it read as solid)
        ring([6, 14.5, 6], [10, 16, 7]),
        ring([6, 14.5, 9], [10, 16, 10]),
        ring([6, 14.5, 7], [7, 16, 9], north=None, south=None),
        ring([9, 14.5, 7], [10, 16, 9], north=None, south=None),
        {"from": [7, 14.5, 7], "to": [9, 15, 9], "name": "eye floor", "faces": {"up": {"texture": "#hole", "uv": [7, 7, 9, 9]}}},
    ]})
    blockstate("zipline_anchor", {"variants": {f"part={i}": {"model": f"{NS}:block/zipline_anchor_{h}"}
                                               for i, h in enumerate(("foot", "post", "top"))}})
    zipline_trolley()
    flat_item("zipline_anchor")


def zipline_cable():
    """The Wire Rope's item (zipline_cable): its steel reel with the end made up into an eye, or - while a cable started
    from it is paid out to an anchor (nooktech:wire_start) - with its end run off out of the slot, toward the anchor."""
    flat_item("zipline_cable")
    write(ASSETS / "models/item/zipline_cable_started.json", {"parent": "minecraft:item/generated",
                                                              "textures": {"layer0": f"{NS}:item/zipline_cable_started"}})
    write(ASSETS / "items" / "zipline_cable.json", {"model": {"type": "minecraft:condition", "property": "minecraft:has_component",
        "component": f"{NS}:wire_start", "on_true": {"type": "minecraft:model", "model": f"{NS}:item/zipline_cable_started"},
        "on_false": {"type": "minecraft:model", "model": f"{NS}:item/zipline_cable"}}})


# ---------------------------------------------------------------- the lower cabinets: what each machine does, on its lid

LOW_TOP = 12  # a lower cabinet's height: its elevations' rows 4..15 (tools/textures/gen_tec.py's LOW)
BREWER_TOP = 11  # the Auto Brewer's, lower for its bottles: rows 5..15 (gen_tec.py's BREWER_LOW)
SIDES = ("north", "east", "south", "west")


def low_cabinet_elements(h=LOW_TOP):
    """
    Nookworks' lower cabinet, as its Crusher, Printing Press and Compressor stand: the panels up to y {@code h}, the posts
    at the corners as high, the rims round its foot; its lid the panels' top, where the part of the machine stands that
    says what it does. Each face's texture is an elevation, its rows over the cabinet left to what stands on the lid.
    """
    els = [{"from": [1, 1, 1], "to": [15, h, 15], "name": "panels", "faces": {d: {"texture": f"#{d}"} for d in DIRS}}]
    posts = (((0, 0), "west", "north"), ((0, 14), "west", "south"), ((14, 0), "east", "north"), ((14, 14), "east", "south"))
    for (x, z), side_a, side_b in posts:
        f = {side_a: {"texture": f"#{side_a}", "cullface": side_a}, side_b: {"texture": f"#{side_b}", "cullface": side_b},
             "up": {"texture": "#up"}, "down": {"texture": "#down", "cullface": "down"}}
        inner_x = "east" if x == 0 else "west"
        inner_z = "south" if z == 0 else "north"
        f[inner_x] = {"texture": f"#{side_b}", "uv": [14, 16 - h, 16, 16] if (x == 0) == (z == 0) else [0, 16 - h, 2, 16]}
        f[inner_z] = {"texture": f"#{side_a}", "uv": [0, 16 - h, 2, 16] if (x == 0) == (z == 0) else [14, 16 - h, 16, 16]}
        els.append({"from": [x, 0, z], "to": [x + 2, h, z + 2], "name": "post", "faces": f})
    # each rim's top, the ledge it stands proud of the panel by, from its elevation's foot rail (row 14, the frame's
    # inner bar, across 2..14): its default rows were the empty rows over the cabinet, a see-through ledge
    ledge = {"uv": [2, 14, 14, 15]}
    for frm, to, side, inward, turn in (([2, 0, 0], [14, 2, 2], "north", "south", 0), ([2, 0, 14], [14, 2, 16], "south", "north", 0),
                                        ([0, 0, 2], [2, 2, 14], "west", "east", 90), ([14, 0, 2], [16, 2, 14], "east", "west", 90)):
        f = {side: {"texture": f"#{side}", "cullface": side}, "down": {"texture": "#down", "cullface": "down"},
             "up": {"texture": f"#{side}", **ledge, **({"rotation": turn} if turn else {})}, inward: {"texture": "#down"}}
        els.append({"from": frm, "to": to, "name": "rim", "faces": f})
    return els


def low_lamp_row(h):
    """The lamp's row on the front of a lower cabinet {@code h} high: its panel's top row, just under the lid, as
    tools/textures/gen_tec.py's lamp_row draws it."""
    return 16 - h + 2


# a lower cabinet's frame carried up to the block's top under a Loading Arm (TecMachineBlock.ARMED): its beams, each
# (side, from, to, thickness) - side the cabinet's side it runs along (its front south), from..to along that side, its
# thickness in from the block's edge; the four corner posts under them always. Every machine's own, round what stands on
# its lid (arm_frame's callers): a beam stops at what stands up to the top through it, and thins past what stands near
# the edge
ARM_BEAMS = (("north", 0, 16, 2), ("south", 0, 16, 2), ("west", 2, 14, 2), ("east", 2, 14, 2))


def arm_frame(h, beams=ARM_BEAMS, beam_y=14, bar=None):
    """
    The elements of a lower cabinet's frame carried up to the block's top, its cabinet {@code h} high: a post up each
    corner from the lid and {@code beams} round the top from {@code beam_y}, so a Loading Arm stands on it, its funnel
    over the open middle - what stands on the lid left in view between them. Its faces from the cabinet's own
    elevations, a cabinet higher (row y of the frame from the elevation's row 32 - h - y): the beams its top bar, the
    posts its corner posts, so the frame reads as the cabinet's own, carried up ({@code bar}, the row its top bar is drawn
    from instead, for a texture whose bar is elsewhere).
    """
    bar = 16 - h if bar is None else bar

    def uv(face, frm, to):
        x0, y0, z0 = frm
        x1, y1, z1 = to
        v0, v1 = bar + 16 - y1, bar + 16 - y0
        if face == "north":
            return [16 - x1, v0, 16 - x0, v1]
        if face == "south":
            return [x0, v0, x1, v1]
        if face == "west":
            return [z0, v0, z1, v1]
        return [16 - z1, v0, 16 - z0, v1]

    def box(name, side, frm, to):
        faces = {}
        for d in SIDES:
            f = {"texture": f"#{side}", "uv": uv(d, frm, to)}
            edge = {"north": frm[2] == 0, "south": to[2] == 16, "west": frm[0] == 0, "east": to[0] == 16}[d]
            if edge:
                f["cullface"] = d
            faces[d] = f
        if side in ("north", "south"):
            top = {"texture": f"#{side}", "uv": [frm[0], bar, to[0], bar + to[2] - frm[2]]}
        else:
            top = {"texture": f"#{side}", "uv": [frm[2], bar, to[2], bar + to[0] - frm[0]], "rotation": 90}
        if to[1] == 16:
            top["cullface"] = "up"
        faces["up"] = top
        faces["down"] = {"texture": "#down"}
        return {"from": frm, "to": to, "name": name, "faces": faces}

    els = []
    for x, z, side in ((0, 0, "north"), (14, 0, "north"), (0, 14, "south"), (14, 14, "south")):
        els.append(box("arm frame post", side, [x, h, z], [x + 2, beam_y, z + 2]))
    for side, a0, a1, t in beams:
        if side == "north":
            frm, to = [a0, beam_y, 0], [a1, 16, t]
        elif side == "south":
            frm, to = [a0, beam_y, 16 - t], [a1, 16, 16]
        elif side == "west":
            frm, to = [0, beam_y, a0], [t, 16, a1]
        else:
            frm, to = [16 - t, beam_y, a0], [16, 16, a1]
        els.append(box("arm frame beam", side, frm, to))
    return els


def arm_stands():
    """
    The stands a Loading Arm brings down to the Nookworks machines whose top is under the block's (LoadingArmBlock.Stand),
    each its model loading_arm_stand_<name> in the arm's block, a block under it: the machine's lower cabinet's frame
    carried up to the top as the add-on's own are (arm_frame), from that machine's own elevation - the Compressor's housing
    and the Diesel Generator's stack and filler cap in view between its beams, the Printing Press's side beams a pixel
    thin past the ends of its rollers; the Stirring Tank, a vessel on a plinth, a frame from its plinth up, drawn from
    its underside's rim (its plinth's band carries the nameplate). All four alike from every side (their posts at the corners, clear of what stands on the lid
    whichever way the machine faces), so the stand is not turned with the machine. Returns the stands' names.
    """
    nw = "nookworks:block/"
    cabinets = {
        "compressor": ("compressor_side", arm_frame(12)),
        "diesel_generator": ("diesel_generator_left", arm_frame(12)),
        "printing_press": ("printing_press_side", arm_frame(12, (("north", 0, 16, 2), ("south", 0, 16, 2), ("west", 2, 14, 1),
                                                                 ("east", 2, 14, 1)))),
        "stirring_tank": ("stirring_tank_bottom", arm_frame(3, bar=0)),
    }
    for name, (texture, elements) in cabinets.items():
        for e in elements:
            e["from"][1] -= 16
            e["to"][1] -= 16
            for d, face in e["faces"].items():
                if d == "up":
                    face.pop("cullface", None)
        block_model(f"loading_arm_stand_{name}", {"parent": "minecraft:block/block", "textures": {
            **{d: nw + texture for d in SIDES}, "down": nw + "machine_bottom", "particle": nw + texture}, "elements": elements})
    return tuple(cabinets)


def low_machine(name, textures, feature, parts=(), h=LOW_TOP, lit_front=None, arm=None):
    """
    A machine on a lower cabinet: its model {@code name} (the cabinet, {@code feature} on its lid), its front to the
    south, turned by its facing; the lamp lit while it runs (at the panel's top right), and a lit front while it runs if
    it has one ({@code lit_front}: its model {@code name}_lit); {@code arm}, the elements of its frame carried up under a
    Loading Arm (arm_frame), its model {@code name}_arm_frame added while one stands on it; {@code parts}, (when, model)
    pairs, added as each state
    says (a bottle in its place, the tray heaped) - a when of {"OR": [...]} added where any of its conditions holds. Its
    back its side's elevation, or textures' "back" where the side has a round feature (as machine's).
    """
    textures = dict(textures)
    side = textures["side"]
    back = textures.pop("back", side)
    data = {"parent": "minecraft:block/block", "textures": {
        "north": back, "east": side, "west": side, "down": "nookworks:block/machine_bottom", "particle": side, **textures},
        "elements": low_cabinet_elements(h) + feature}
    block_model(name, data)
    if lit_front:
        block_model(f"{name}_lit", {**data, "textures": {**data["textures"], "south": lit_front}})
    lamp_overlay(f"{name}_lamp", textures["south"], row=low_lamp_row(h))
    if arm:
        block_model(f"{name}_arm_frame", {"parent": "minecraft:block/block", "textures": dict(data["textures"]), "elements": arm})
        parts = tuple(parts) + (({"armed": "true"}, f"{name}_arm_frame"),)
    states = []
    for facing, turn in TURN_SOUTH.items():
        if lit_front:
            states.append({"when": {"facing": facing, "running": "false"}, "apply": {"model": f"{NS}:block/{name}", **turn}})
            states.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/{name}_lit", **turn}})
        else:
            states.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/{name}", **turn}})
        for when, model in parts:
            when = {"OR": [{"facing": facing, **w} for w in when["OR"]]} if "OR" in when else {"facing": facing, **when}
            states.append({"when": when, "apply": {"model": f"{NS}:block/{model}", **turn}})
        states.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/{name}_lamp", **turn}})
    blockstate(name, {"multipart": states})


# what the Electric Sifter's tray can show heaped on it (ElectricSifterBlock.Heap; tools/textures/gen_tec.py's HEAPS)
SIFTER_HEAPS = ("gravel", "sand", "red_sand", "dirt", "mud", "soul_sand", "deepslate_gravel", "nether_grit", "end_gravel", "salt")
# the colour its front's fines are tinted with gravel heaped, or nothing: gravel's lit tone (gen_tec.py's GRAVEL[0])
SIFTER_GRAVEL = 0xA09688


def electric_sifter():
    """
    The Electric Sifter: on its lower cabinet, its tray - a brass-rimmed mesh, the block being sifted heaped on it in
    that block's own colours while one is in (HEAP) - riding on springs at its corners; its shaker's eccentric and rod
    on its sides; under the tray, across the front, the fines falling from the chute's spout and heaped in the pan at
    its foot, tinted the colour of what is on the tray, while the tray holds something or it runs. The springs are the
    cabinet's; the tray is drawn by client/ElectricSifterRenderer, which shakes it on them while it sifts (one model a
    heap, electric_sifter_tray_<heap>, and electric_sifter_tray bare): standing still in the block's model, the tray of a
    sifter at work looked switched off.
    """
    textures = {"south": f"{NS}:block/electric_sifter_front", "side": f"{NS}:block/electric_sifter_side",
                "up": f"{NS}:block/electric_sifter_top"}
    springs = {"from": [3, 12, 3], "to": [13, 14, 13], "name": "springs", "faces": {d: {"texture": "#side"} for d in SIDES}}
    for heap in (None,) + SIFTER_HEAPS:
        # its top not culled: a renderer's model is drawn whole, and the tray rides up over the block's top as it shakes
        tray = {"from": [2, 14, 2], "to": [14, 16, 14], "name": "tray", "faces": {
            **{d: {"texture": "#side"} for d in SIDES}, "up": {"texture": "#tray"}, "down": {"texture": "#down"}}}
        name = "electric_sifter_tray" + (f"_{heap}" if heap else "")
        block_model(name, {"parent": "minecraft:block/block", "textures": {
            "side": textures["side"], "tray": f"{NS}:block/{name}", "down": "nookworks:block/machine_bottom", "particle": textures["side"]},
            "elements": [tray]})
    # the fines falling from its front's spout and heaped in its pan, over the front as Nookworks' lamps are (0.05 off
    # it), tinted the colour of what is on the tray (tint index 0: client/SifterTint, from HEAP alone), so the chute
    # shows what the tray holds (drawn in gravel's greys, it showed gravel under red sand on the tray) - a part of its
    # own, there while the tray holds something or it runs (a sifter run dry keeps its tone, gravel's, to the end of the
    # batch): an idle, empty sifter showed a grain falling onto a heap under a dark lamp and a bare mesh
    block_model("electric_sifter_fines", {"parent": "minecraft:block/block", "textures": {
        "fines": f"{NS}:block/electric_sifter_front_fines", "particle": textures["side"]}, "elements": [
            {"from": [4, 3, 15.05], "to": [12, 7, 15.05], "name": "fines", "faces": {
                "south": {"texture": "#fines", "uv": [4, 9, 12, 13], "tintindex": 0}}}]})
    # its side beams a pixel and a half thin, clear of the tray's throw (ElectricSifterRenderer's THROW, across)
    low_machine("electric_sifter", textures, [springs], arm=arm_frame(LOW_TOP, (("north", 0, 16, 2), ("south", 0, 16, 2),
                                                                               ("west", 2, 14, 1.5), ("east", 2, 14, 1.5))),
                parts=(({"OR": [{"heap": "|".join(SIFTER_HEAPS)}, {"running": "true"}]}, "electric_sifter_fines"),))
    # its item: the cabinet, the tray and the fines as one model, gravel heaped on the tray and its fines gravel's
    # (ElectricSifterBlock.Heap.GRAVEL's colour), so the two agree (the empty mesh read as a checkerboard, saying nothing
    # of sifting, under a front showing gravel)
    combined("electric_sifter_item", ("electric_sifter", "electric_sifter_tray_gravel", "electric_sifter_fines"))
    write(ASSETS / "models/item/electric_sifter.json", {"parent": f"{NS}:block/electric_sifter_item", "display": FRONT_DISPLAY})
    write(ASSETS / "items/electric_sifter.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/electric_sifter", "tints": [
        {"type": "minecraft:constant", "value": SIFTER_GRAVEL}]}})


# where the Auto Brewer's bottles stand on its lid, each its north-west corner (as tools/textures/gen_tec.py's
# BREWER_BOTTLES, whose collars they stand in): bottle place 0 at the east, 1 and 2 at the west, as a brewing stand's
BREWER_BOTTLES = ((10, 7), (3, 3), (3, 10))


def auto_brewer():
    """
    The Auto Brewer: on its lower cabinet, a brewing stand of brass - a dark steel foot plate rimmed in brass, its rod in
    the middle (two across, as a brewing stand's), an arm to the east and one to the west, branching to the two bottles
    there - and in each of its three places a bottle while one is in it (HAS_BOTTLE_0..2, as a brewing stand shows its
    own), stoppered, the brew in its lower part tinted the colour of what is in that place (tint index i for place i:
    AutoBrewerTint, from the colours its block entity tells the client); behind the front's window three bottles standing
    on its burner, one a place, each showing its place's brew while a bottle stands there and empty glass while none
    does, the burner glowing while it brews (its lit front, and the coil's glow over it in the lamp's overlay); a sight
    tube on its sides showing bottle place 0's brew while a bottle stands there. The stand's faces each from their own
    place on its texture, a pixel a texel.
    """
    textures = {"south": f"{NS}:block/auto_brewer_front", "side": f"{NS}:block/auto_brewer_side", "up": f"{NS}:block/auto_brewer_top",
                "stand": f"{NS}:block/auto_brewer_stand"}
    st = lambda u0, v0, u1, v1, **more: {"texture": "#stand", "uv": [u0, v0, u1, v1], **more}
    arm_x = lambda x0, x1: {"from": [x0, 14, 8], "to": [x1, 15, 9], "name": "arm", "faces": {
        "up": st(0, 6, x1 - x0, 7), "down": st(0, 8, x1 - x0, 9), "north": st(0, 7, x1 - x0, 8), "south": st(0, 7, x1 - x0, 8),
        "east": st(0, 7, 1, 8), "west": st(0, 7, 1, 8)}}
    stand = [
        {"from": [6, BREWER_TOP, 6], "to": [10, BREWER_TOP + 1, 10], "name": "foot plate", "faces": {
            **{d: st(4, 4, 8, 5) for d in SIDES}, "up": st(4, 0, 8, 4)}},
        {"from": [7, BREWER_TOP + 1, 7], "to": [9, 16, 9], "name": "rod", "faces": {
            **{d: st(0, 0, 2, 4) for d in SIDES}, "up": st(2, 0, 4, 2, cullface="up")}},
        arm_x(9, 11),
        arm_x(5, 7),
        {"from": [4, 14, 5], "to": [5, 15, 11], "name": "arm", "faces": {
            "up": st(0, 6, 6, 7, rotation=90), "down": st(0, 8, 6, 9, rotation=90), "east": st(0, 7, 6, 8), "west": st(0, 7, 6, 8),
            "north": st(0, 7, 1, 8), "south": st(0, 7, 1, 8)}},
    ]
    # the brew in the sight tube on its sides (the side elevation's columns 4..5, rows 10..12, gen_tec.py's TUBE_BREW),
    # over the empty glass as its lamp is over its panel: bottle place 0's brew, shown with that bottle, tinted as it is
    tube = lambda frm, to, face: {"from": frm, "to": to, "name": "sight tube brew", "faces": {
        face: {"texture": "#bottle", "uv": [4, 10, 6, 13], "tintindex": 0}}}
    tubes = [tube([15.05, 3, 10], [15.05, 6, 12], "east"), tube([0.95, 3, 4], [0.95, 6, 6], "west"),
             tube([10, 3, 0.95], [12, 6, 0.95], "north")]
    # the brew in that place's bottle behind the front's glass (gen_tec.py's FRONT_BOTTLES: its body, columns x..x+1 of
    # rows 10..11), over the empty glass as the tube's is: place 2 at the left, 1 beside it, 0 at the right, as the lid
    # shows them from the front - place 2 the west bottle nearer the front, 1 the one behind it (drawn rose, blue and
    # green whatever stood where, they told the wrong brews; with 1 leftmost, the two west bottles showed mirrored)
    front_bottle = {2: 4, 1: 7, 0: 10}
    front = lambda i: {"from": [front_bottle[i], 4, 15.05], "to": [front_bottle[i] + 2, 6, 15.05], "name": "front bottle brew", "faces": {
        "south": {"texture": "#bottle", "uv": [8, 10, 10, 12], "tintindex": i}}}
    for i, (x, z) in enumerate(BREWER_BOTTLES):
        b = lambda u0, v0, u1, v1, **more: {"texture": "#bottle", "uv": [u0, v0, u1, v1], **more}
        block_model(f"auto_brewer_bottle_{i}", {"parent": "minecraft:block/block", "textures": {
            "bottle": f"{NS}:block/auto_brewer_bottles", "particle": f"{NS}:block/auto_brewer_bottles"}, "elements": [
                {"from": [x, BREWER_TOP, z], "to": [x + 3, 13, z + 3], "name": "brew", "faces": {
                    d: b(0, 3, 3, 5, tintindex=i) for d in SIDES}},
                {"from": [x, 13, z], "to": [x + 3, 14, z + 3], "name": "shoulder", "faces": {
                    **{d: b(0, 2, 3, 3) for d in SIDES}, "up": b(0, 5, 3, 8)}},
                {"from": [x + 1, 14, z + 1], "to": [x + 2, 15, z + 2], "name": "neck", "faces": {d: b(1, 1, 2, 2) for d in SIDES}},
                {"from": [x + 1, 15, z + 1], "to": [x + 2, 16, z + 2], "name": "cork", "faces": {
                    **{d: b(1, 0, 2, 1) for d in SIDES}, "up": b(0, 0, 1, 1)}}, front(i)] + (tubes if i == 0 else [])})
    low_machine("auto_brewer", textures, stand, arm=arm_frame(BREWER_TOP),
                parts=tuple(({f"has_bottle_{i}": "true"}, f"auto_brewer_bottle_{i}") for i in range(len(BREWER_BOTTLES))), h=BREWER_TOP,
                lit_front=f"{NS}:block/auto_brewer_front_lit")
    # the coil's glow, over the lit front's burner row (gen_tec.py's BURNER_ROW, 12, columns 4..11, under the bottles)
    # with the lamp's, so it glows in the dark as the lamp does
    lamp = json.loads((ASSETS / "models/block/auto_brewer_lamp.json").read_text(encoding="utf-8"))
    lamp["textures"]["burner"] = f"{NS}:block/auto_brewer_front_lit"
    lamp["elements"].append({"from": [4, 15 - 12, 15.05], "to": [12, 16 - 12, 15.05], "name": "burner glow", "light_emission": 10,
                             "shade_direction_override": "up", "faces": {"south": {"texture": "#burner", "uv": [4, 12, 12, 13]}}})
    block_model("auto_brewer_lamp", lamp)
    combined("auto_brewer_item", ("auto_brewer",) + tuple(f"auto_brewer_bottle_{i}" for i in range(len(BREWER_BOTTLES))))
    # its item's bottles tinted rose, blue and green, as they were drawn before the brew took each place's colour (an
    # item holds no potions to show): on its lid and behind its front's glass alike, place for place
    write(ASSETS / "models/item/auto_brewer.json", {"parent": f"{NS}:block/auto_brewer_item", "display": FRONT_DISPLAY})
    write(ASSETS / "items/auto_brewer.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/auto_brewer", "tints": [
        {"type": "minecraft:constant", "value": (r << 16) | (g << 8) | bl} for r, g, bl in ((176, 108, 148), (112, 136, 190), (122, 170, 108))]}})


def enchanter():
    """
    The Enchanter: on its lower cabinet, a book lying open on a lectern, tilted to whoever stands at its front - a leather
    cover, its pages either side of the gutter; its store of liquid experience and its lapis behind the front's window,
    a shelf of books on its sides.
    """
    textures = {"south": f"{NS}:block/enchanter_front", "side": f"{NS}:block/enchanter_side", "up": f"{NS}:block/enchanter_top",
                "book": f"{NS}:block/enchanter_book", "post": "nookworks:block/black_iron"}
    # the book raised 0.3 over the lid and its cover 7 deep (not 8), so its low edge, tilted, rests on the lid at y 12
    # rather than sinking half a pixel into it, and the lectern's post shows under it
    tilt = {"origin": [8, 13.8, 8], "axis": "x", "angle": 22.5}
    book = [
        {"from": [7, 12, 7], "to": [9, 13.8, 9], "name": "lectern", "faces": {d: {"texture": "#post", "uv": [7, 7, 9, 8.8]} for d in SIDES}},
        {"from": [3, 13.3, 4.5], "to": [13, 13.8, 11.5], "name": "cover", "rotation": tilt, "faces": {
            **{d: {"texture": "#book", "uv": [0, 8, 10, 8.5]} for d in ("north", "south")},
            **{d: {"texture": "#book", "uv": [0, 8, 7, 8.5]} for d in ("east", "west")},
            "up": {"texture": "#book", "uv": [0, 8.5, 10, 15.5]}, "down": {"texture": "#book", "uv": [0, 8.5, 10, 15.5]}}},
        {"from": [4, 13.8, 5], "to": [12, 14.8, 11], "name": "pages", "rotation": tilt, "faces": {
            **{d: {"texture": "#book", "uv": [0, 6, 8, 7]} for d in ("north", "south")},
            **{d: {"texture": "#book", "uv": [0, 6, 6, 7]} for d in ("east", "west")},
            "up": {"texture": "#book", "uv": [0, 0, 8, 6]}}},
    ]
    low_machine("enchanter", textures, book, arm=arm_frame(LOW_TOP))
    front_item("enchanter", f"{NS}:block/enchanter")
    # a leaf of the book, turned over from the right page to the left while it works (client/EnchanterRenderer, about
    # the gutter, its middle): the right page's own face on top, and under it the left page's, upside down, so the leaf
    # landing on the left page looks like it - the renderer draws it only while it turns, the pages under it being
    # there all along. Half the decal clearance thin (0.05), tilted with the book, its edges too thin to draw
    block_model("enchanter_leaf", {"parent": "minecraft:block/block", "textures": {
        "book": textures["book"], "particle": textures["side"]}, "elements": [
            {"from": [8, 14.8, 5], "to": [12, 14.85, 11], "name": "leaf", "rotation": tilt, "faces": {
                "up": {"texture": "#book", "uv": [4, 0, 8, 6]}, "down": {"texture": "#book", "uv": [4, 6, 0, 0]}}}]})


def enchantment_extractor():
    """
    The Enchantment Extractor: on its lower cabinet, at the west a dark steel bed, a ring of glyphs cut in it, whose
    brass clamp - a jaw at either end, a screw in the front one - holds the item being worked lying flat between them
    (drawn by EnchantmentExtractorRenderer); at the east, facing it across the lid, a small lectern with an open book
    tilted towards the item - the Enchanter's book, smaller - that the glyphs drift into.
    """
    textures = {"south": f"{NS}:block/enchantment_extractor_front", "side": f"{NS}:block/enchantment_extractor_side",
                "back": f"{NS}:block/enchantment_extractor_back",
                "up": f"{NS}:block/enchantment_extractor_top", "parts": f"{NS}:block/enchantment_extractor_parts",
                "post": "nookworks:block/black_iron"}
    top = LOW_TOP
    pt = lambda u0, v0, u1, v1, **more: {"texture": "#parts", "uv": [u0, v0, u1, v1], **more}
    bed = {"from": [2, top, 3], "to": [9, top + 1, 13], "name": "bed", "faces": {
        "up": pt(0, 0, 7, 10), "north": pt(0, 10, 7, 11), "south": pt(0, 10, 7, 11), "east": pt(6, 13, 16, 14), "west": pt(6, 13, 16, 14)}}

    def jaw(z0, grip):
        """A jaw of the clamp, drawn steel, its brass grip on the face toward the item ({@code grip})."""
        outer = "north" if grip == "south" else "south"
        return {"from": [2, top + 1, z0], "to": [9, top + 2.5, z0 + 1.5], "name": "jaw", "faces": {
            "up": pt(8, 0, 15, 1.5), outer: pt(8, 1, 15, 2.5), grip: pt(8, 4, 15, 5.5),
            "east": pt(8, 1, 9.5, 2.5), "west": pt(8, 1, 9.5, 2.5)}}

    # the screw out through the front jaw, its pale handle across it a little in from its end, as a bench vise's
    screw = {"from": [5, top + 1.25, 13], "to": [6, top + 2.25, 15], "name": "screw", "faces": {
        **{d: pt(0, 12, 2, 13) for d in ("east", "west")}, **{d: pt(0, 12, 2, 13, rotation=90) for d in ("up", "down")},
        "south": pt(0, 12, 1, 13)}}
    handle = {"from": [3.5, top + 1.5, 14], "to": [7.5, top + 2, 14.5], "name": "screw handle", "faces": {
        **{d: pt(3, 12, 7, 12.5) for d in ("north", "south", "up", "down")}, "east": pt(3, 12, 3.5, 12.5), "west": pt(3, 12, 3.5, 12.5)}}
    tilt = {"origin": [12.5, top + 1.5, 8], "axis": "z", "angle": 22.5}
    # the small book, a pixel a texel as everything round it: its cover 4 by 7, its pages 3 by 6 - the gutter between
    # its leaves running toward the item, as a book reads to whoever faces it
    lectern = [
        {"from": [12, top, 7.5], "to": [13, top + 1.5, 8.5], "name": "lectern", "faces": {d: {"texture": "#post", "uv": [7, 7, 8, 8.5]} for d in SIDES}},
        {"from": [10.5, top + 1, 4.5], "to": [14.5, top + 1.5, 11.5], "name": "cover", "rotation": tilt, "faces": {
            **{d: pt(0, 15, 7, 15.5) for d in ("east", "west")}, **{d: pt(0, 15, 4, 15.5) for d in ("north", "south")},
            "up": pt(12, 6, 16, 13), "down": pt(12, 6, 16, 13)}},
        {"from": [11, top + 1.5, 5], "to": [14, top + 2.25, 11], "name": "pages", "rotation": tilt, "faces": {
            **{d: pt(0, 13, 6, 13.75) for d in ("east", "west")}, **{d: pt(0, 13, 3, 13.75) for d in ("north", "south")},
            "up": pt(8, 6, 11, 12)}},
    ]
    low_machine("enchantment_extractor", textures, [bed, jaw(3, "south"), jaw(11.5, "north"), screw, handle] + lectern,
                # its beams a half pixel higher, clear of the clamp's screw and the book's cover
                arm=arm_frame(top, beam_y=14.5))
    front_item("enchantment_extractor", f"{NS}:block/enchantment_extractor")


def combined(name, models, drop=()):
    """One block model of {@code models}' elements together (an item showing a machine's parts as one), each model's
    textures kept apart by a prefix; those of its elements named in {@code drop} left out."""
    textures, elements = {}, []
    for i, model in enumerate(models):
        data = json.loads((ASSETS / "models/block" / f"{model}.json").read_text(encoding="utf-8"))
        for key, value in data["textures"].items():
            textures[f"m{i}_{key}"] = value if not value.startswith("#") else f"#m{i}_{value[1:]}"
        for e in data["elements"]:
            if e.get("name") in drop:
                continue
            e = json.loads(json.dumps(e))
            for face in e["faces"].values():
                face["texture"] = f"#m{i}_{face['texture'][1:]}"
            elements.append(e)
    textures["particle"] = textures.get("m0_particle")
    block_model(name, {"parent": "minecraft:block/block", "textures": textures, "elements": elements})


CARVER_TOP = 10  # its lower cabinet's height: its elevations' rows 6..15 (tools/textures/gen_tec.py's CARVER_LOW)


def short_range_magnet_chest():
    """
    The Short-Range Magnet Chest: Nookworks' Magnet Chest as it is built since its new look (2026-11-24) - boards half a
    pixel in, iron fittings in relief, a real mouth cut two pixels into its front - with the mouth narrowed, four across
    in place of six, in a brass collar: the pull reined in, the two chests told apart at a glance. Its boxes and its
    front come from Nookworks' tools/textures/gen_magnet_chest.py --addon (the front holds Nookworks' boards, so it is
    drawn there, not in gen_tec.py), kept as tools/models/short_range_magnet_chest.json; after a change to the Magnet
    Chest's boards, run that again. Its back, sides, top, iron and chute are Nookworks' own textures.
    """
    block_model("short_range_magnet_chest",
                json.loads((MOD / "tools/models/short_range_magnet_chest.json").read_bytes().decode("utf-8")))
    turns = {"north": 0, "east": 90, "south": 180, "west": 270}
    blockstate("short_range_magnet_chest", {"variants": {
        f"facing={facing}": {"model": f"{NS}:block/short_range_magnet_chest", **({"y": y} if y else {})} for facing, y in turns.items()}})
    item("short_range_magnet_chest")



def pumpkin_carver():
    """
    The Pumpkin Carver: on its lower cabinet (ten pixels, its seed chute's window on the front), the spindle its
    turntable turns on and, at the back, the post its knife works from - what stands; and for PumpkinCarverRenderer what
    moves, drawn as the block is (facing south): the turntable, a brass disc of crossed boards; the pumpkin on it, five
    pixels of vanilla's own pumpkin, whole or carved - its face to the knife at the back, the table turning it round to
    the front; the knife's head, a ram out of the post with its blade, which the renderer runs forward into the
    pumpkin's back. A pumpkin's corners sweep three and a half pixels out from the table's middle as it turns: the knife
    at rest, its post, stand clear of them (the blade a sixth of a pixel off), and a cut takes its blade a fifth of a
    pixel into the pumpkin.
    """
    top = CARVER_TOP
    textures = {"south": f"{NS}:block/pumpkin_carver_front", "side": f"{NS}:block/pumpkin_carver_side",
                "up": f"{NS}:block/pumpkin_carver_top", "steel": f"{NS}:block/pumpkin_carver_steel",
                "gearbox": f"{NS}:block/conveyor_gearbox"}
    st = lambda **extra: {"texture": "#steel", **extra}
    post = {"from": [7, top, 0.5], "to": [9, 15.25, 3], "name": "knife post",
            "faces": {d: st() for d in ("north", "east", "south", "west")}}
    # its cap of brass, the knife's drive in it: so the post reads as a part of the machine, not a stub of steel
    gb = lambda u0, v0, u1, v1: {"texture": "#gearbox", "uv": [u0, v0, u1, v1]}
    cap = {"from": [6.5, 15.25, 0.25], "to": [9.5, 16, 3.25], "name": "knife post cap", "faces": {
        "north": gb(0, 9, 3, 10), "east": gb(0, 9, 3, 10), "south": gb(0, 9, 3, 10), "west": gb(0, 9, 3, 10), "up": gb(0, 9, 3, 12),
        "down": gb(0, 13, 3, 14)}}
    spindle = {"from": [6.5, top, 6.5], "to": [9.5, top + 0.5, 9.5], "name": "table spindle",
               "faces": {d: st() for d in ("north", "east", "south", "west", "up")}}
    # its back beam stops either side of the knife's post, which stands up to the top through it
    low_machine("pumpkin_carver", textures, [post, cap, spindle], h=top, lit_front=f"{NS}:block/pumpkin_carver_front_lit",
                arm=arm_frame(top, (("north", 0, 6.5, 2), ("north", 9.5, 16, 2), ("south", 0, 16, 2), ("west", 2, 14, 2), ("east", 2, 14, 2))))

    def model(name, tex, elements):
        block_model(name, {"parent": "minecraft:block/block", "textures": {**tex, "particle": next(iter(tex.values()))},
                           "elements": elements})

    # the turntable: two crossed boards, a pixel-round disc, its top the table texture in the block's own pixels
    board = lambda frm, to: {"from": frm, "to": to, "name": "turntable", "faces": {
        **{d: {"texture": "#table", "uv": [0, 14, to[0] - frm[0] if d in ("north", "south") else to[2] - frm[2], 15]}
           for d in ("north", "east", "south", "west")},
        "up": {"texture": "#table"}, "down": {"texture": "#table", "uv": [0, 14, 1, 15]}}}
    table = [board([5, top + 0.5, 4.5], [11, top + 1, 11.5]), board([4.5, top + 0.5, 5], [11.5, top + 1, 11])]
    model("pumpkin_carver_table", {"table": f"{NS}:block/pumpkin_carver_table"}, table)

    # the pumpkin: vanilla's, five pixels a side, standing on the table
    lo, hi, y0 = 5.5, 10.5, top + 1

    def pumpkin(face=None):
        faces = {d: {"texture": "#side", "uv": [0, 0, 16, 16]} for d in ("north", "east", "south", "west")}
        faces["up"] = {"texture": "#top", "uv": [0, 0, 16, 16]}
        faces["down"] = {"texture": "#top", "uv": [0, 0, 16, 16]}
        if face:
            faces[face] = {"texture": "#face", "uv": [0, 0, 16, 16]}
        return [{"from": [lo, y0, lo], "to": [hi, y0 + 5, hi], "name": "pumpkin", "faces": faces}]

    vanilla = {"side": "minecraft:block/pumpkin_side", "top": "minecraft:block/pumpkin_top"}
    model("pumpkin_carver_pumpkin", vanilla, pumpkin())
    model("pumpkin_carver_pumpkin_carved", {**vanilla, "face": "minecraft:block/carved_pumpkin"}, pumpkin("north"))
    model("pumpkin_carver_pumpkin_shown", {**vanilla, "face": "minecraft:block/carved_pumpkin"}, pumpkin("south"))  # its item's

    # the knife's head at rest: its ram run back into the post, the head block on it - a brass band round its back - and
    # the blade before it, bright polished steel, as tall as the head and standing out of its face
    knife = [
        {"from": [7.75, 13.75, 0.5], "to": [8.25, 14.25, 3.0], "name": "ram", "faces": {d: st() for d in ("east", "west", "up", "down")}},
        # no north face: the band's, a little larger, stands in that plane
        {"from": [6.75, 12.75, 3.0], "to": [9.25, 14.75, 3.9], "name": "head", "faces": {d: st() for d in DIRS if d != "north"}},
        {"from": [6.6, 12.6, 3.0], "to": [9.4, 14.9, 3.3], "name": "head band", "faces": {
            d: {"texture": "#gearbox", "uv": [0, 9, 3, 10]} for d in ("east", "west", "up", "down", "north")}},
        {"from": [7.6, 12.0, 3.9], "to": [8.4, 14.2, 4.3], "name": "blade", "faces": {
            d: {"texture": "#blade"} for d in ("east", "south", "west", "up", "down")}},
    ]
    model("pumpkin_carver_knife", {"steel": f"{NS}:block/pumpkin_carver_steel", "blade": f"{NS}:block/hobson_rod",
                                   "gearbox": f"{NS}:block/conveyor_gearbox"}, knife)

    # its item: the machine, its table, a carved pumpkin on it showing its face, the knife at rest
    combined("pumpkin_carver_item", ("pumpkin_carver", "pumpkin_carver_table", "pumpkin_carver_pumpkin_shown", "pumpkin_carver_knife"))
    front_item("pumpkin_carver", f"{NS}:block/pumpkin_carver_item")


def feeder():
    """
    The Animal Feeder, in the machine family: a dark steel trough, a near-black post at each corner capped with a pale
    stud and a brass rim along its walls' tops; behind it, on two frame legs, its square feed hopper in Nookworks'
    frame with a brass band round it under a brass lid, its spout down into the trough; the feed in the trough as deep as
    its slots are full (FILL: none, a third, two thirds, brimming). Drawn facing south, the hopper at the back.
    """
    hopper = f"{NS}:block/feeder_hopper_side"
    # the walls run between the corner posts, down to the ground, and the floor lies inside them: no face of a wall or
    # the floor shares a plane with a post's (they shimmered at the corners, a post's texels against a wall's), and the
    # floor has a texture of its own (its top had shown the walls' bolts and band lying on it)
    wall = lambda frm, to, cull, **skip: {"from": frm, "to": to, "name": "wall", "faces": faces("#trough", cull=cull, up=None, **skip)}
    walls = [
        {"from": [1, 0, 5], "to": [15, 2, 15], "name": "floor", "faces": {
            "up": {"texture": "#floor", "uv": [1, 0, 15, 10]}, "down": {"texture": "#trough", "cullface": "down"}}},
        wall([1.5, 0, 15], [14.5, 7, 16], ("south", "down"), east=None, west=None),
        wall([1.5, 0, 4], [14.5, 7, 5], ("down",), east=None, west=None),
        wall([0, 0, 5.5], [1, 7, 14.5], ("west", "down"), north=None, south=None),
        wall([15, 0, 5.5], [16, 7, 14.5], ("east", "down"), north=None, south=None),
    ]
    brass = {"texture": "#brass", "uv": [0, 0, 16, 1]}
    rims = [{"from": frm, "to": to, "name": "rim", "faces": {d: brass for d in ("north", "south", "east", "west", "up")}}
            for frm, to in (([1.5, 7, 15], [14.5, 7.5, 16]), ([1.5, 7, 4], [14.5, 7.5, 5]),
                            ([0, 7, 5.5], [1, 7.5, 14.5]), ([15, 7, 5.5], [16, 7.5, 14.5]))]
    post = lambda x, z: {"from": [x, 0, z], "to": [x + 1.5, 8, z + 1.5], "name": "post", "faces": {
        **{d: {"texture": "#trough", "uv": [14, 8, 15.5, 16]} for d in ("north", "south", "east", "west")},
        "up": {"texture": "#trough", "uv": [12, 0, 13.5, 1.5]}, "down": {"texture": "#trough", "uv": [14, 0, 15.5, 1.5], "cullface": "down"}}}
    posts = [post(x, z) for x in (0, 14.5) for z in (4, 14.5)]
    side = {"texture": "#hopper", "uv": [0, 0, 6, 8]}
    stand = [
        # its legs up to the hopper's foot (y 8), not into it, where their sides shared its sides' planes
        {"from": [5, 0, 2.5], "to": [6, 8, 3.5], "name": "leg", "faces": {**{d: {"texture": "#trough", "uv": [14, 8, 15, 16]}
                                                                            for d in ("north", "south", "east", "west")}}},
        {"from": [10, 0, 2.5], "to": [11, 8, 3.5], "name": "leg", "faces": {**{d: {"texture": "#trough", "uv": [14, 8, 15, 16]}
                                                                             for d in ("north", "south", "east", "west")}}},
        {"from": [7, 4, 5], "to": [9, 7, 7], "name": "spout", "faces": {d: {"texture": "#hopper", "uv": [6, 10, 8, 13]}
                                                                         for d in ("south", "east", "west", "down")}},
        {"from": [6, 7, 2], "to": [10, 8, 6], "name": "taper", "faces": {d: {"texture": "#hopper", "uv": [6, 8, 10, 9]}
                                                                          for d in ("north", "south", "east", "west", "down")}},
        {"from": [5, 8, 1], "to": [11, 16, 7], "name": "hopper", "faces": {
            **{d: side for d in ("north", "south", "east", "west")}, "down": {"texture": "#hopper", "uv": [6, 8, 12, 10]},
            "up": {"texture": "#lid", "uv": [0, 0, 6, 6], "cullface": "up"}}},
    ]
    textures = {"trough": f"{NS}:block/feeder_trough", "floor": f"{NS}:block/feeder_trough_floor", "brass": "nookworks:block/brass_fitting",
                "hopper": hopper, "lid": f"{NS}:block/feeder_hopper_top", "particle": f"{NS}:block/feeder_trough"}
    block_model("feeder", {"parent": "minecraft:block/block", "textures": textures, "elements": walls + rims + posts + stand})
    for fill, top in ((1, 4), (2, 5.25), (3, 6.5)):
        block_model(f"feeder_feed_{fill}", {"parent": "minecraft:block/block", "textures": {
            "feed": f"{NS}:block/feeder_feed", "particle": f"{NS}:block/feeder_feed"}, "elements": [
                {"from": [1, 2, 5], "to": [15, top, 15], "name": "feed", "faces": {"up": {"texture": "#feed", "uv": [1, 1, 15, 11]}}}]})
    # turned by its facing as the machines are (its hopper at the back), so it stands as it was set down and the Wrench turns it
    states = []
    for facing, turn in TURN_SOUTH.items():
        states.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/feeder", **turn}})
        for fill in (1, 2, 3):
            states.append({"when": {"facing": facing, "fill": str(fill)}, "apply": {"model": f"{NS}:block/feeder_feed_{fill}", **turn}})
    blockstate("feeder", {"multipart": states})
    # its item: the trough brimming, its front shown as the machines' are
    combined("feeder_item", ("feeder", "feeder_feed_3"))
    front_item("feeder", f"{NS}:block/feeder_item")


WIRE_DRAWER_TOP = 11  # its lower cabinet's height: its elevations' rows 5..15 (tools/textures/gen_tec.py's WIRE_DRAWER_LOW)
# the capstans' middles on its lid (x, z), behind the guard; the die block before them at the front
CAPSTANS = ((4, 5), (12, 5))
# the guard's bars (x), a pixel apart under its rail (x 1..14), the strand from the die passing between two (x 8..9)
GUARD_BARS = (1, 3, 5, 7, 9, 11, 13)
GUARD_Z = 9


def capstan(cx, cz):
    """
    A capstan standing at ({@code cx}, {@code cz}): its drum six across (two boxes crossed, a pixel circle, as Nookworks'
    round parts are) from the lid to the block's top, a flange at its foot and its head and the wire wound between them.
    Its faces from the capstan texture's regions (tools/textures/gen_tec.py's drawer_capstan), every side's running the
    same way round the drum, so the turning texture turns it one way.
    """
    els = []
    for hx, hz in ((3, 2), (2, 3)):
        across_x, across_z = [3 - hx, 0, 3 + hx, 5], [3 - hz, 0, 3 + hz, 5]
        els.append({"from": [cx - hx, WIRE_DRAWER_TOP, cz - hz], "to": [cx + hx, 16, cz + hz], "name": "capstan", "faces": {
            "north": {"texture": "#capstan", "uv": across_x}, "south": {"texture": "#capstan", "uv": across_x},
            "east": {"texture": "#capstan", "uv": across_z}, "west": {"texture": "#capstan", "uv": across_z},
            "up": {"texture": "#capstan", "uv": [9 - hx, 3 - hz, 9 + hx, 3 + hz], "cullface": "up"}}})
    return els


def wire_drawer():
    """
    The Wire Drawer: on its lower cabinet, two capstans standing behind a low guard of steel bars under a brass rail, and
    before them at the front the die block, the wire drawn from it between the bars to the right-hand capstan; its gearbox
    in the cabinet under them. The capstans are drawn by what is wound on them (WOUND: none, copper or iron), turning
    while it runs; the strand from the die only while something is in it to draw.
    """
    top = WIRE_DRAWER_TOP
    textures = {"south": f"{NS}:block/wire_drawer_front", "side": f"{NS}:block/wire_drawer_side", "up": f"{NS}:block/wire_drawer_top",
                "die": f"{NS}:block/wire_drawer_die"}
    die = {"from": [5, top, 12], "to": [11, top + 3, 16], "name": "die block", "faces": {
        "south": {"texture": "#die", "uv": [0, 0, 6, 3], "cullface": "south"}, "north": {"texture": "#die", "uv": [0, 4, 6, 7]},
        "up": {"texture": "#die", "uv": [6, 0, 12, 4]}, "east": {"texture": "#die", "uv": [12, 0, 16, 3]},
        "west": {"texture": "#die", "uv": [12, 0, 16, 3]},
        # its underside where it stands out past the panel (seen from below, a machine on a shelf): its back's dark foot row
        "down": {"texture": "#die", "uv": [0, 6, 6, 7]}}}
    guard = [{"from": [x, top, GUARD_Z], "to": [x + 1, top + 3, GUARD_Z + 1], "name": "guard bar", "faces": {
        "north": {"texture": "#die", "uv": [0, 8, 1, 11]}, "south": {"texture": "#die", "uv": [0, 8, 1, 11]},
        "west": {"texture": "#die", "uv": [0, 8, 1, 11]}, "east": {"texture": "#die", "uv": [1, 8, 2, 11]}}} for x in GUARD_BARS]
    guard.append({"from": [1, top + 3, GUARD_Z], "to": [14, top + 4, GUARD_Z + 1], "name": "guard rail", "faces": {
        "north": {"texture": "#die", "uv": [1, 12, 14, 13]}, "south": {"texture": "#die", "uv": [1, 12, 14, 13]},
        "east": {"texture": "#die", "uv": [0, 12, 1, 13]}, "west": {"texture": "#die", "uv": [0, 12, 1, 13]},
        "up": {"texture": "#die", "uv": [1, 12, 14, 13]}, "down": {"texture": "#die", "uv": [1, 13, 14, 14]}}})
    # its side beams a pixel thin, clear of the capstans and the guard's rail
    low_machine("wire_drawer", textures, [die] + guard, h=top,
                arm=arm_frame(top, (("north", 0, 16, 2), ("south", 0, 16, 2), ("west", 2, 14, 1), ("east", 2, 14, 1))))
    for wound in ("bare", "copper", "iron"):
        for turning in ((False, True) if wound != "bare" else (False,)):
            name = f"wire_drawer_capstans_{wound}" + ("_turning" if turning else "")
            texture = f"{NS}:block/wire_drawer_capstan_{wound}" + ("_turning" if turning else "")
            elements = [e for cx, cz in CAPSTANS for e in capstan(cx, cz)]
            if wound != "bare":
                # the strand from the die's bore, between the guard's bars, onto the near side of the right-hand capstan
                elements.append({"from": [8, top + 1, CAPSTANS[1][1]], "to": [9, top + 2, 12], "name": "strand", "faces": {
                    d: {"texture": "#capstan", "uv": [0, 6, 1, 7]} for d in ("north", "east", "west", "up", "down")}})
            block_model(name, {"parent": "minecraft:block/block", "textures": {"capstan": texture, "particle": texture},
                               "elements": elements})
    # the cabinet, die and guard; the capstans by what is wound on them, turning while it runs; the lamp
    states = []
    for facing, turn in TURN_SOUTH.items():
        states.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/wire_drawer", **turn}})
        states.append({"when": {"facing": facing, "wound": "none"}, "apply": {"model": f"{NS}:block/wire_drawer_capstans_bare", **turn}})
        for wound in ("copper", "iron"):
            for running in ("false", "true"):
                model = f"{NS}:block/wire_drawer_capstans_{wound}" + ("_turning" if running == "true" else "")
                states.append({"when": {"facing": facing, "wound": wound, "running": running}, "apply": {"model": model, **turn}})
        states.append({"when": {"facing": facing, "armed": "true"}, "apply": {"model": f"{NS}:block/wire_drawer_arm_frame", **turn}})
        states.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/wire_drawer_lamp", **turn}})
    blockstate("wire_drawer", {"multipart": states})
    # its item: the cabinet and its capstans wound with copper, as one model
    combined("wire_drawer_item", ("wire_drawer", "wire_drawer_capstans_copper"))
    front_item("wire_drawer", f"{NS}:block/wire_drawer_item")


CRAFTER_TOP = 10  # the Auto Crafter's lower cabinet's height: its elevations' rows 6..15 (tools/textures/gen_tec.py's CRAFTER_LOW)


def auto_crafter():
    """
    The Auto Crafter: on its lower cabinet, a fixture plate of nine pockets, 3x3 as a crafting grid, and over it, on a
    column at the back, an arm reaching to the plate's middle; under the arm's end its ram - a brass head on a steel rod -
    drawn apart (auto_crafter_ram), standing up as here at rest and brought down onto the plate for each thing made by
    the client (AutoCrafterRenderer). The column and arm are Nookworks' frame, as if the cabinet's posts went on up.
    """
    top = CRAFTER_TOP
    textures = {"south": f"{NS}:block/auto_crafter_front", "side": f"{NS}:block/auto_crafter_side", "up": f"{NS}:block/auto_crafter_top",
                "plate": f"{NS}:block/auto_crafter_plate", "arm": f"{NS}:block/auto_crafter_arm"}
    plate = {"from": [3, top, 4], "to": [13, top + 1, 14], "name": "fixture plate", "faces": {
        **{d: {"texture": "#plate", "uv": [0, 11, 10, 12]} for d in SIDES}, "up": {"texture": "#plate", "uv": [0, 0, 10, 10]}}}
    column = {"from": [6, top, 1], "to": [10, 16, 4], "name": "column", "faces": {
        "north": {"texture": "#arm", "uv": [0, 0, 4, 6]}, "south": {"texture": "#arm", "uv": [0, 0, 4, 6]},
        "east": {"texture": "#arm", "uv": [4, 0, 7, 6]}, "west": {"texture": "#arm", "uv": [4, 0, 7, 6]},
        "up": {"texture": "#arm", "uv": [8, 0, 12, 3], "cullface": "up"}}}
    arm = {"from": [6, 14, 4], "to": [10, 16, 11], "name": "arm", "faces": {
        "east": {"texture": "#arm", "uv": [0, 7, 7, 9]}, "west": {"texture": "#arm", "uv": [0, 7, 7, 9]},
        "up": {"texture": "#arm", "uv": [8, 4, 12, 11], "cullface": "up"}, "down": {"texture": "#arm", "uv": [8, 4, 12, 11]},
        "south": {"texture": "#arm", "uv": [12, 0, 16, 2]}}}
    # its back beam stops either side of the ram's column, which stands up to the top through it
    low_machine("auto_crafter", textures, [plate, column, arm], h=top,
                arm=arm_frame(top, (("north", 0, 6, 2), ("north", 10, 16, 2), ("south", 0, 16, 2), ("west", 2, 14, 2), ("east", 2, 14, 2))))
    # the ram at rest, its head's top against the arm: its rod up inside the arm, as long as the stroke, so it never
    # shows a gap under the arm nor stands out over it
    ram = f"{NS}:block/auto_crafter_ram"
    block_model("auto_crafter_ram", {"parent": "minecraft:block/block", "textures": {"ram": ram, "particle": ram}, "elements": [
        {"from": [6, 13, 7], "to": [10, 14, 11], "name": "ram head", "faces": {
            **{d: {"texture": "#ram", "uv": [0, 0, 4, 1]} for d in SIDES}, "up": {"texture": "#ram", "uv": [0, 2, 4, 6]},
            "down": {"texture": "#ram", "uv": [4, 2, 8, 6]}}},
        # (no top: it lives inside the arm, its top in the arm's top's plane, where it fought the arm's bolt)
        {"from": [7, 14, 8], "to": [9, 16, 10], "name": "ram rod", "faces": {
            **{d: {"texture": "#ram", "uv": [8, 0, 10, 2]} for d in SIDES}}}]})
    # its item: the cabinet, plate and arm, the ram at rest under it, as one model
    combined("auto_crafter_item", ("auto_crafter", "auto_crafter_ram"))
    front_item("auto_crafter", f"{NS}:block/auto_crafter_item")


CHUNK_TOP = 10  # the Chunk Loader's lower cabinet's height: its elevations' rows 6..15 (tools/textures/gen_tec.py's CHUNK_LOW)


def chunk_loader():
    """
    The Chunk Loader: on its lower cabinet a survey table - a brass-rimmed plate etched with the chunks round it, two of
    them lit as kept - and standing on its own chunk, the middle one, the anchor: a crystal in a cage of four brass posts
    between a steel pedestal and a brass cap, smoky while it stands and glowing while it keeps chunks, the kept ones on
    the plate with it (chunk_loader_core_lit, at the light of Nookworks' lamps).
    """
    top = CHUNK_TOP
    # the sight strip at the back half of both sides (the west side's own texture, its strip drawn the other way along)
    # and a back of louvres alone: no corner sets two windows level beside its post
    textures = {"south": f"{NS}:block/chunk_loader_front", "side": f"{NS}:block/chunk_loader_side", "up": f"{NS}:block/chunk_loader_top",
                "west": f"{NS}:block/chunk_loader_side_west", "back": f"{NS}:block/chunk_loader_back",
                "plate": f"{NS}:block/chunk_loader_plate", "cage": f"{NS}:block/chunk_loader_cage"}
    # the plate twelve across, between the corner posts: the pedestal covers its middle chunk alone (ten across, it hid
    # all but a ring of the chart), so the eight round it read as chunks
    plate = {"from": [2, top, 2], "to": [14, top + 1, 14], "name": "survey plate", "faces": {
        **{d: {"texture": "#plate", "uv": [0, 13, 12, 14]} for d in SIDES}, "up": {"texture": "#plate", "uv": [0, 0, 12, 12]}}}
    pedestal = {"from": [5, top + 1, 5], "to": [11, top + 2, 11], "name": "pedestal", "faces": {
        **{d: {"texture": "#cage", "uv": [8, 6, 14, 7]} for d in SIDES}, "up": {"texture": "#cage", "uv": [8, 0, 14, 6]}}}
    cap = {"from": [5, 15, 5], "to": [11, 16, 11], "name": "cap", "faces": {
        **{d: {"texture": "#cage", "uv": [0, 6, 6, 7]} for d in SIDES}, "up": {"texture": "#cage", "uv": [0, 0, 6, 6], "cullface": "up"},
        "down": {"texture": "#cage", "uv": [0, 8, 6, 14]}}}
    posts = [{"from": [x, top + 2, z], "to": [x + 1, 15, z + 1], "name": "cage post", "faces": {
        d: {"texture": "#cage", "uv": [6, 0, 7, 3]} for d in SIDES}} for x in (5, 10) for z in (5, 10)]
    low_machine("chunk_loader", textures, [plate, pedestal, cap] + posts, h=top,
                parts=(({"running": "false"}, "chunk_loader_core"), ({"running": "true"}, "chunk_loader_core_lit"),
                       ({"running": "true"}, "chunk_loader_glow")))
    # while it keeps chunks, the crystal's glow in its windows too - the front's porthole gem (its columns 6..9, rows
    # 10..12) and the sides' sight strip (columns 10..11, rows 9..12) - laid over the panels a breath out, at full light,
    # cut out to the crystal's pixels, as the lamp is laid over its front (they stayed dark while the caged crystal glowed)
    glow = lambda frm, to, face, uv: {"from": frm, "to": to, "name": "crystal's glow", "light_emission": 15,
                                      "shade_direction_override": "up", "faces": {face: {"texture": "#glow", "uv": uv}}}
    block_model("chunk_loader_glow", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                      "textures": {"glow": f"{NS}:block/chunk_loader_glow", "particle": textures["side"]},
                                      "elements": [glow([6, 3, 15.05], [10, 6, 15.05], "south", [6, 10, 10, 13]),
                                                   glow([15.05, 3, 4], [15.05, 7, 6], "east", [10, 9, 12, 13]),
                                                   glow([0.95, 3, 4], [0.95, 7, 6], "west", [10, 9, 12, 13])]})
    for lit in (False, True):
        name = "chunk_loader_core" + ("_lit" if lit else "")
        texture = f"{NS}:block/chunk_loader_crystal" + ("_lit" if lit else "")
        # turned a quarter about its upright, so it stands as a gem, an edge to the front (square on, it read as a box);
        # its diagonal clears the cage's posts
        crystal = {"from": [6.6, top + 2, 6.6], "to": [9.4, 15, 9.4], "name": "crystal",
                   "rotation": {"origin": [8, 13.5, 8], "axis": "y", "angle": 45}, "faces": {
            **{d: {"texture": "#crystal", "uv": [0, 0, 3, 3]} for d in SIDES}, "up": {"texture": "#crystal", "uv": [4, 0, 7, 3]}}}
        elements = [crystal]
        if lit:
            # lit evenly all round, as the add-on's lamps are (26.3 reads no "shade", only this)
            crystal["light_emission"] = 15
            crystal["shade_direction_override"] = "up"
            # and the chunks it keeps lit on the survey plate under it, as its screen lights them: the plate's own kept
            # cells (gen_tec.py's KEPT_CELLS: north of the pedestal, east of it) glowing a breath over the plate, as
            # Nookworks' lamps stand off their panels
            for x0, z0, x1, z1 in ((4, 1, 7, 2), (9, 4, 10, 7)):
                elements.append({"from": [2 + x0, top + 1.05, 2 + z0], "to": [3 + x1, top + 1.05, 3 + z1], "name": "kept chunk",
                                 "light_emission": 15, "shade_direction_override": "up",
                                 "faces": {"up": {"texture": "#plate", "uv": [x0, z0, x1 + 1, z1 + 1]}}})
        block_model(name, {"parent": "minecraft:block/block", "textures": {
            "crystal": texture, "particle": texture, "plate": f"{NS}:block/chunk_loader_plate"}, "elements": elements})
    # its item: the cabinet and table, its anchor glowing, as one model
    combined("chunk_loader_item", ("chunk_loader", "chunk_loader_core_lit", "chunk_loader_glow"))
    front_item("chunk_loader", f"{NS}:block/chunk_loader_item")


QUARRY_TOP = 10  # the Quarry's lower cabinet's height: its elevations' rows 6..15 (tools/textures/gen_tec.py's QUARRY_LOW)


def quarry():
    """
    The Quarry: on its lower cabinet a headframe, as a mine's - two dark steel uprights at its sides, kneed into a
    crossbeam over the lid, the brass sheave housing at the beam's middle - and under it the auger, steel with brass
    flights, going down through a brass collar bolted to the lid into the dark of its bore. The auger is drawn apart
    (quarry_auger), turning while it digs (quarry_auger_turning: its flights' frames). Its item shows the auger's tip
    under the cabinet too, so it reads as a machine that digs. Boxes only, in Nookworks' frame and brass.
    """
    top = QUARRY_TOP
    textures = {"south": f"{NS}:block/quarry_front", "side": f"{NS}:block/quarry_side", "back": f"{NS}:block/quarry_back",
                "up": f"{NS}:block/quarry_top", "rig": f"{NS}:block/quarry_rig"}
    collar = {"from": [4, top, 4], "to": [12, top + 1, 12], "name": "collar", "faces": {
        **{d: {"texture": "#rig", "uv": [0, 10, 8, 11]} for d in SIDES}, "up": {"texture": "#rig", "uv": [8, 8, 16, 16]}}}
    steel = lambda u0, v0, u1, v1: {"texture": "#rig", "uv": [u0, v0, u1, v1]}
    uprights = [{"from": [x, top, 7], "to": [x + 2, 14, 9], "name": "upright", "faces": {
        "north": steel(4, 6, 6, 10), "south": steel(4, 6, 6, 10), "east": steel(0, 6, 2, 10), "west": steel(0, 6, 2, 10)}}
        for x in (1, 13)]
    knees = [{"from": [x, 12.5, 7.5], "to": [x + 1.5, 14, 8.5], "name": "knee", "faces": {
        "north": steel(0, 6, 2, 8), "south": steel(0, 6, 2, 8), "down": steel(4, 6, 6, 8), "east": steel(4, 6, 6, 8),
        "west": steel(4, 6, 6, 8)}} for x in (3, 11.5)]
    # the crossbeam in two halves, the sheave housing clamped between them: one beam through it left the housing's top
    # and foot in the beam's planes (they fought). Each half's studded end over its upright, whichever side it is seen from
    beams = []
    for x0, x1, outer_left in ((1, 5, True), (11, 15, False)):
        studded_left, studded_right = steel(0, 0, 4, 2), steel(10, 0, 14, 2)
        beams.append({"from": [x0, 14, 7], "to": [x1, 16, 9], "name": "crossbeam", "faces": {
            # seen from the south its west end is on the left, from the north on the right
            "south": studded_left if outer_left else studded_right, "north": studded_right if outer_left else studded_left,
            ("west" if outer_left else "east"): steel(4, 6, 6, 8),
            "up": {"texture": "#rig", "uv": [0, 2, 4, 4] if outer_left else [10, 2, 14, 4], "cullface": "up"},
            "down": steel(0, 11, 4, 13) if outer_left else steel(10, 11, 14, 13)}})
    # the sheave housing its own (quarry_sheave), flush with the block's top - it stood half a pixel through it and into
    # any block above - and a pixel longer than the auger at each end along the beam, so it overhangs the auger as a part
    # of its own (as wide as the auger, the two read as one checkered column); its ends' faces, behind the beam's halves
    # but for a pixel either side, the middle of its side
    sheave_face = lambda u0, v0, u1, v1: {"texture": "#sheave", "uv": [u0, v0, u1, v1]}
    sheave = {"from": [5, 14, 6], "to": [11, 16, 10], "name": "sheave housing", "faces": {
        **{d: sheave_face(0, 0, 6, 2) for d in ("north", "south")}, **{d: sheave_face(1, 0, 5, 2) for d in ("east", "west")},
        "up": {**sheave_face(0, 4, 6, 8), "cullface": "up"}, "down": sheave_face(8, 4, 14, 8)}}
    textures["sheave"] = f"{NS}:block/quarry_sheave"
    low_machine("quarry", textures, [collar, sheave] + beams + uprights + knees, h=top,
                parts=(({"running": "false"}, "quarry_auger"), ({"running": "true"}, "quarry_auger_turning")))
    # the auger from the collar up into the housing, three pixels of it a pixel a pixel (it was two, its sides squeezed)
    auger_sides = lambda w, h: {d: {"texture": "#auger", "uv": [i * 4, 0, i * 4 + w, h]} for i, d in enumerate(SIDES)}
    for turning in (False, True):
        name = "quarry_auger" + ("_turning" if turning else "")
        texture = f"{NS}:block/quarry_auger" + ("_turning" if turning else "")
        auger = {"from": [6, top + 1, 6], "to": [10, 14, 10], "name": "auger", "faces": auger_sides(4, 3)}
        block_model(name, {"parent": "minecraft:block/block", "textures": {"auger": texture, "particle": texture}, "elements": [auger]})
    # the auger's tip under the cabinet, for the item only: a flighted length, a narrower one in two (each three high, as
    # its flights are drawn, so every side is a pixel a pixel) and its point, long enough to show past the cabinet's foot
    # in the inventory; each end the bit's (quarry_auger's end, a steel ring round a brass point)
    def tip(frm, to, end=True):
        w = to[0] - frm[0]
        faces = auger_sides(w, to[1] - frm[1])
        if end:
            faces["down"] = {"texture": "#auger", "uv": [0, 4, w, 4 + w]}
        return {"from": frm, "to": to, "name": "auger tip", "faces": faces}
    point = {"from": [7.5, -11, 7.5], "to": [8.5, -9, 8.5], "name": "auger point", "faces": {
        d: {"texture": "#auger", "uv": [i * 4 + 1, 0, i * 4 + 2, 2]} for i, d in enumerate(SIDES)} | {
        "down": {"texture": "#auger", "uv": [1, 5, 2, 6]}}}
    block_model("quarry_auger_tip", {"parent": "minecraft:block/block", "textures": {
        "auger": f"{NS}:block/quarry_auger", "particle": f"{NS}:block/quarry_auger"}, "elements": [
            tip([6, -3, 6], [10, 0, 10]), tip([6.75, -6, 6.75], [9.25, -3, 9.25], end=False),
            tip([6.75, -9, 6.75], [9.25, -6, 9.25]), point]})
    # its item: the cabinet and rig, the auger in it and its tip below (far enough to show past the cabinet's foot), as
    # one model, raised and a shade smaller in the inventory so the tip stays in the slot
    combined("quarry_item", ("quarry", "quarry_auger", "quarry_auger_tip"))
    write(ASSETS / "models/item/quarry.json", {"parent": f"{NS}:block/quarry_item", "display": FRONT_DISPLAY | {
        "gui": {"rotation": [30, 45, 0], "translation": [0, 2, 0], "scale": [0.56, 0.56, 0.56]}}})
    item("quarry", f"{NS}:item/quarry")


# a machine drawn with its front to the south, turned the four ways round by its blockstate and pointing up or down by
# models of its own (the Block Breaker, the Block Placer, the Power Meter)
VERTICAL = (("up", "_vertical", "down"), ("down", "_vertical_down", "up"))  # facing, model suffix, how its parts turn
BLOCK_FACE = {"north": (2, 0, "from"), "south": (2, 16, "to"), "west": (0, 0, "from"), "east": (0, 16, "to"),
              "down": (1, 0, "from"), "up": (1, 16, "to")}


def culled(elements):
    """{@code elements} (turned, which leaves them no cullface) culled again where a face lies on the block's face."""
    for e in elements:
        for face, data in e["faces"].items():
            axis, at, end = BLOCK_FACE[face]
            if e[end][axis] == at:
                data["cullface"] = face
    return elements


def front_machine(name, textures, feature, back_inset=0, flush=(), item_parts=()):
    """
    A framed cabinet whose front works on the block before it, pointing any of the six ways, as vanilla's dispenser:
    its model {@code name} (the cabinet, {@code feature} set into its front's frame - nothing past the block's face, which
    the block it works on hides), the lamp lit while it runs. Pointing up or down it has models of its own, as vanilla's
    dispenser_vertical: its front its top (or foot) and its back its foot (or top), its four sides upright, its parts
    turned with its front - the cabinet tipped over on its side showed its lid on two sides and its louvres stood on end,
    and a breaker is mostly set pointing down. Its back panel (textures' north, else its side) set {@code back_inset}
    deeper, where something stands on it. Its parts named in {@code flush} reach the block's face, and are culled there
    as the frame is, whichever way it points (the cabinet lets the block beside it draw its face, which they would
    fight). Its item is the block's model with {@code item_parts} (the models of the parts a renderer moves) in it.
    """
    side = textures["side"]
    front, back, plan = textures["south"], textures.get("north", side), textures.get("up", side)
    round_ = {d: side for d in SIDES}
    lamp_overlay(f"{name}_lamp", front)
    lamp = read_block_model(f"{name}_lamp")
    for suffix, faces, (axis, end, toward), turn in (
            ("", {"north": back, "east": side, "west": side, "south": front, "up": plan, "down": plan}, (2, "from", 1), None),
            ("_vertical", {**round_, "up": front, "down": back}, (1, "from", 1), "down"),
            ("_vertical_down", {**round_, "up": back, "down": front}, (1, "to", -1), "up")):
        elements = cabinet_elements()
        elements[0][end][axis] += toward * back_inset  # the panels' box, its back face set in
        # (each part's UVs fixed where it was drawn first, as the game would take them, then turned with it)
        parts = feature if turn is None else turned([lifted(e, 0) for e in feature], turn)
        parts = [culled([e])[0] if e.get("name") in flush else e for e in parts]
        block_model(name + suffix, {"parent": "minecraft:block/block", "textures": {**textures, **faces, "particle": side},
                                    "elements": elements + parts})
        if turn:
            block_model(f"{name}_lamp{suffix}", {**lamp, "elements": turned(lamp["elements"], turn)})
    states = []
    for facing, turn in TURN_SOUTH.items():
        states.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/{name}", **turn}})
        states.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/{name}_lamp", **turn}})
    for facing, suffix, _ in VERTICAL:
        states.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/{name}{suffix}"}})
        states.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{NS}:block/{name}_lamp{suffix}"}})
    blockstate(name, {"multipart": states})
    if item_parts:
        combined(f"{name}_item", (name,) + tuple(item_parts))
        front_item(name, f"{NS}:block/{name}_item")
    else:
        front_item(name, f"{NS}:block/{name}")


def large_quarry():
    """
    The Large Quarry (its own look, tried and taken, 2026-12-04): the Quarry grown. On the same lower cabinet a heavier
    headframe - four dark steel uprights carrying two side beams running front to back, and across between them the
    crown in Tempered Velarium (large_quarry_crown) - and under it the auger, six across where the Quarry's is four, its
    flights Tempered Velarium, going down through a Tempered Velarium collar into the bore; turning while it digs, and
    the screen on its front lit and glowing (large_quarry_screen). Its item shows the auger's tip under the cabinet, as
    the Quarry's does.
    """
    top = QUARRY_TOP
    textures = {"south": f"{NS}:block/large_quarry_front", "side": f"{NS}:block/large_quarry_side",
                "back": f"{NS}:block/large_quarry_back", "up": f"{NS}:block/large_quarry_top",
                "rig": f"{NS}:block/large_quarry_rig", "crown": f"{NS}:block/large_quarry_crown"}
    rig = lambda u0, v0, u1, v1, **kw: {"texture": "#rig", "uv": [u0, v0, u1, v1], **kw}
    crown_face = lambda u0, v0, u1, v1, **kw: {"texture": "#crown", "uv": [u0, v0, u1, v1], **kw}
    collar = {"from": [3, top, 3], "to": [13, top + 1, 13], "name": "collar", "faces": {
        **{d: rig(0, 6, 10, 7) for d in SIDES}, "up": rig(0, 6, 10, 16)}}
    uprights = [{"from": [x, top, z], "to": [x + 2, 14, z + 2], "name": "upright", "faces": {
        d: rig(12, 0, 14, 4) for d in SIDES}} for x in (1, 13) for z in (2, 12)]
    # the side beams, front to back over the uprights: their long sides the rig's beam, studded at each end; their ends
    # the beam's top's end; their tops and undersides turned along them
    beams = [{"from": [x, 14, 2], "to": [x + 2, 16, 14], "name": "side beam", "faces": {
        "east": rig(0, 0, 12, 2), "west": rig(0, 0, 12, 2), "north": rig(0, 2, 2, 4), "south": rig(0, 2, 2, 4),
        "up": rig(0, 2, 12, 4, rotation=90, cullface="up"), "down": rig(0, 4, 12, 6, rotation=90)}} for x in (1, 13)]
    crown = {"from": [3, 14, 5], "to": [13, 16, 11], "name": "crown", "faces": {
        "north": crown_face(0, 0, 10, 2), "south": crown_face(0, 0, 10, 2), "east": crown_face(10, 0, 16, 2),
        "west": crown_face(10, 0, 16, 2), "up": crown_face(0, 2, 10, 8, cullface="up"), "down": crown_face(0, 8, 10, 14)}}
    # its screen lit while it digs, glowing in the dark as the lamp does: the lit screen's glass (large_quarry_front_lit,
    # columns 3..12, rows 10..12) over the front's, as Nookworks' lamps are (0.05 off it)
    block_model("large_quarry_screen", {"parent": "minecraft:block/block", "textures": {
        "screen": f"{NS}:block/large_quarry_front_lit", "particle": textures["side"]}, "elements": [
            {"from": [3, 3, 15.05], "to": [13, 6, 15.05], "name": "screen", "light_emission": 12,
             "shade_direction_override": "up", "faces": {"south": {"texture": "#screen", "uv": [3, 10, 13, 13]}}}]})
    low_machine("large_quarry", textures, [collar, crown] + beams + uprights, h=top,
                parts=(({"running": "false"}, "large_quarry_auger"), ({"running": "true"}, "large_quarry_auger_turning"),
                       ({"running": "true"}, "large_quarry_screen")))
    # the auger from the collar up into the crown, its four faces taking the sheet's two strips in turn, so its flight
    # runs on round it
    strips = {"north": [0, 0, 6, 3], "east": [6, 0, 12, 3], "south": [0, 0, 6, 3], "west": [6, 0, 12, 3]}
    for turning in (False, True):
        name = "large_quarry_auger" + ("_turning" if turning else "")
        texture = f"{NS}:block/{name}"
        auger = {"from": [5, top + 1, 5], "to": [11, 14, 11], "name": "auger", "faces": {
            d: {"texture": "#auger", "uv": uv} for d, uv in strips.items()}}
        block_model(name, {"parent": "minecraft:block/block", "textures": {"auger": texture, "particle": texture},
                           "elements": [auger]})
    # the auger's tip under the cabinet, for the item only: a flighted length as wide as the auger, two narrower, and
    # its point, each end the bit's
    def tip(frm, to, end=True):
        w = to[0] - frm[0]
        faces = {d: {"texture": "#auger", "uv": [uv[0], 0, uv[0] + w, to[1] - frm[1]]} for d, uv in strips.items()}
        if end:
            faces["down"] = {"texture": "#auger", "uv": [0, 4, 6, 10]}
        return {"from": frm, "to": to, "name": "auger tip", "faces": faces}
    point = {"from": [7, -11, 7], "to": [9, -9, 9], "name": "auger point", "faces": {
        d: {"texture": "#auger", "uv": [uv[0] + 2, 0, uv[0] + 4, 2]} for d, uv in strips.items()} | {
        "down": {"texture": "#auger", "uv": [2, 6, 4, 8]}}}
    block_model("large_quarry_auger_tip", {"parent": "minecraft:block/block", "textures": {
        "auger": f"{NS}:block/large_quarry_auger", "particle": f"{NS}:block/large_quarry_auger"}, "elements": [
            tip([5, -3, 5], [11, 0, 11]), tip([6, -6, 6], [10, -3, 10], end=False), tip([6.5, -9, 6.5], [9.5, -6, 9.5]),
            point]})
    combined("large_quarry_item", ("large_quarry", "large_quarry_auger", "large_quarry_auger_tip"))
    write(ASSETS / "models/item/large_quarry.json", {"parent": f"{NS}:block/large_quarry_item", "display": FRONT_DISPLAY | {
        "gui": {"rotation": [30, 45, 0], "translation": [0, 2, 0], "scale": [0.56, 0.56, 0.56]}}})
    item("large_quarry", f"{NS}:item/large_quarry")


def block_breaker():
    """
    The Block Breaker: Nookworks' framed cabinet; in its front's frame a brass collar ring and in it the hardened cutter
    head - a steel boss fluted from its hub, four carbide teeth - set into the frame's depth, flush with the block's
    face, so the block it bites (which hides anything past the face) leaves it to be seen from round the edges. Round its
    front, between the frame's posts and rims, a band of hazard stripes two pixels wide standing half a pixel off its
    sides, lid and foot, and on its back the cutter's motor in a brass band, its back panel set two pixels in to take
    it: the one heavy, dangerous machine of the three, readable whichever way it is set and from behind (Nookworks marks
    its own so, its Crusher, Compressor and Recycler). Nothing past the block. The cutter - its boss and teeth - is a
    model of its own, block_breaker_cutter, drawn facing south by client/BlockBreakerRenderer, which turns it while it
    breaks; the collar it turns in stays the block's.
    """
    textures = {"south": f"{NS}:block/block_breaker_front", "side": f"{NS}:block/block_breaker_side",
                "up": f"{NS}:block/block_breaker_top", "north": f"{NS}:block/block_breaker_back",
                "head": f"{NS}:block/block_breaker_head", "hazard": f"{NS}:block/block_breaker_hazard",
                "motor": f"{NS}:block/block_breaker_motor"}
    head = lambda u0, v0, u1, v1, turn=0: {"texture": "#head", "uv": [u0, v0, u1, v1]} | ({"rotation": turn} if turn else {})
    collar = {"from": [3.5, 3.5, 15], "to": [12.5, 12.5, 15.5], "name": "collar", "faces": {
        "south": head(0, 0, 9, 9), "north": head(0, 0, 9, 9),
        "east": head(0, 9, 9, 9.5), "west": head(0, 9, 9, 9.5), "up": head(0, 9, 9, 9.5), "down": head(0, 9, 9, 9.5)}}
    boss = {"from": [5, 5, 15.5], "to": [11, 11, 16], "name": "cutter boss", "faces": {
        "south": head(10, 0, 16, 6), "east": head(10, 6, 16, 6.5), "west": head(10, 6, 16, 6.5), "up": head(10, 6, 16, 6.5),
        "down": head(10, 6, 16, 6.5)}}
    # the teeth at the boss's edges, two pixels by one, a pixel a pixel, their carbide bright on its lit half (the sheet's
    # tooth, columns 10..11 of row 10) - stood upright at its sides, lit at their tops
    teeth = []
    for frm, to in (([7, 11, 15.25], [9, 12, 16]), ([7, 4, 15.25], [9, 5, 16])):
        teeth.append({"from": frm, "to": to, "name": "tooth", "faces": {
            "south": head(10, 10, 12, 11), "up": head(10, 10, 12, 10.75), "down": head(10, 10, 12, 10.75),
            "west": head(10, 10, 10.75, 11), "east": head(11, 10, 11.75, 11)}})
    for frm, to in (([11, 7, 15.25], [12, 9, 16]), ([4, 7, 15.25], [5, 9, 16])):
        teeth.append({"from": frm, "to": to, "name": "tooth", "faces": {
            "south": head(10, 10, 12, 11, 90), "up": head(10, 10, 10.75, 11), "down": head(11, 10, 11.75, 11),
            "west": head(10, 10, 12, 10.75, 90), "east": head(10, 10, 12, 10.75, 90)}})
    # two pixels wide, its dashes three long (Nookworks' straight dashes, not diagonal stairs): they run along the
    # texture's width, turned a quarter on the upright sides, so they cross the band there as on its lid and foot. Each
    # dash runs on over the band's edge, yellow over yellow: a north face's texture runs east to west, so the lid's and
    # foot's edges take theirs mirrored (taken as their broad faces, each edge's dash was the other colour - a checker)
    stripes = lambda u1, v1, turn=0, u0=0: {"texture": "#hazard", "uv": [u0, 0, u1, v1]} | ({"rotation": turn} if turn else {})
    band = [{"from": [15, 2, 12], "to": [15.5, 14, 14], "name": "hazard band", "faces": {"east": stripes(12, 2, 90), "north": stripes(12, 0.5, 90)}},
            {"from": [0.5, 2, 12], "to": [1, 14, 14], "name": "hazard band", "faces": {"west": stripes(12, 2, 90), "north": stripes(12, 0.5, 90)}},
            {"from": [2, 15, 12], "to": [14, 15.5, 14], "name": "hazard band", "faces": {"up": stripes(12, 2), "north": stripes(0, 0.5, u0=12)}},
            {"from": [2, 0.5, 12], "to": [14, 1, 14], "name": "hazard band", "faces": {"down": stripes(12, 2), "north": stripes(0, 0.5, u0=12)}}]
    motor_face = lambda u0, v0, u1, v1, turn=0: {"texture": "#motor", "uv": [u0, v0, u1, v1]} | ({"rotation": turn} if turn else {})
    # the band a pixel deep, back to the panel, so its brass edge draws as a solid line (half a pixel, it broke into
    # dots); its ring a pixel and a half wide round the motor (the sheet's two-pixel ring, half its outer pixel off), as
    # a pixel's ring seen from over a breaker pointing down broke into dots too. The motor two pixels out, flush with the
    # frame's rims (culled with them against a block behind it), so its sides' brass lip stands clear of the band and of
    # the rims a standing player looks over: half a pixel out, only a sliver of it showed, dotted
    motor = [{"from": [2.5, 2.5, 1], "to": [13.5, 13.5, 2], "name": "motor band", "faces": {
                 "north": motor_face(0.5, 0.5, 11.5, 11.5), "up": motor_face(0, 15, 11, 16), "down": motor_face(0, 15, 11, 16),
                 "east": motor_face(12, 0, 13, 11), "west": motor_face(12, 0, 13, 11)}},
             {"from": [4, 4, 0], "to": [12, 12, 2], "name": "motor", "faces": {
                 "north": motor_face(2, 2, 10, 10), "up": motor_face(0, 13, 8, 15), "down": motor_face(0, 13, 8, 15, 180),
                 "east": motor_face(0, 13, 8, 15, 90), "west": motor_face(0, 13, 8, 15, 270)}}]
    block_model("block_breaker_cutter", {"parent": "minecraft:block/block", "textures": {
        "head": textures["head"], "particle": textures["head"]}, "elements": [boss] + teeth})
    front_machine("block_breaker", textures, [collar] + band + motor, back_inset=1, flush=("motor",), item_parts=("block_breaker_cutter",))


def block_placer():
    """
    The Block Placer: the framed cabinet, its front a dark recess with a dark steel bezel round it standing in the
    frame's depth, and in it the ram's pale steel plate, half a pixel off the recess (Nookworks' Compressor's press plate:
    a brass rim round a dark mouth read as an empty picture frame); its sides the cabinet's with the hopper's chute
    plates it is fed by. The plate is a model of its own, block_placer_ram, drawn facing south by
    client/BlockPlacerRenderer, which strokes it out and back for each block set.
    """
    textures = {"south": f"{NS}:block/block_placer_front", "side": f"{NS}:block/block_placer_side",
                "up": f"{NS}:block/block_placer_top", "lip": f"{NS}:block/block_placer_lip", "ram": f"{NS}:block/block_placer_ram"}
    lip = lambda u0, v0, u1, v1: {"texture": "#lip", "uv": [u0, v0, u1, v1]}
    bars = []
    for frm, to, uv in (([3, 12, 15], [13, 13, 16], (0, 0, 10, 1)), ([3, 3, 15], [13, 4, 16], (0, 1, 10, 2)),
                        ([3, 4, 15], [4, 12, 16], (10, 0, 11, 8)), ([12, 4, 15], [13, 12, 16], (11, 0, 12, 8))):
        bars.append({"from": frm, "to": to, "name": "bezel", "faces": {
            d: lip(*uv) for d in ("south", "east", "west", "up", "down")}})
    # the plate's face a texture of its own ("ram", not "south", which the models pointing up or down give the side:
    # gen_tec.py's placer_ram, the plate at RAM_PLATE, columns and rows 5..10, where the front's recess is - painted on
    # the front, it stayed behind in the recess as the plate stroked out), its edges lit as they face
    ram = {"from": [5, 5, 15], "to": [11, 11, 15.5], "name": "ram plate", "faces": {
        "south": {"texture": "#ram", "uv": [5, 5, 11, 11]}, "up": lip(0, 3, 6, 3.5), "down": lip(0, 4, 6, 4.5),
        "west": lip(12, 0, 12.5, 6), "east": lip(13, 0, 13.5, 6)}}
    block_model("block_placer_ram", {"parent": "minecraft:block/block", "textures": {
        "ram": textures["ram"], "lip": textures["lip"], "particle": textures["side"]}, "elements": [ram]})
    front_machine("block_placer", {k: v for k, v in textures.items() if k != "ram"}, bars, item_parts=("block_placer_ram",))


def power_meter():
    """
    The Power Meter: a box of Nookworks' dark steel twelve pixels across, a terminal at each end where the cable meets it
    - its in side's collar painted blue, its out side's amber, as the batteries' faces are - and on its four other faces a
    dark glass window its reading is lit in (PowerMeterRenderer). Its front (the out side) to the south, turned six ways.
    """
    window = f"{NS}:block/power_meter_side"
    textures = {"window": window, "end": f"{NS}:block/power_meter_end", "in": f"{NS}:block/battery_terminal_input",
                "out": f"{NS}:block/battery_terminal_output", "particle": window}
    # its terminals the batteries' own fitting and sheet (a dark steel flange with pale studs, a painted collar, a copper
    # post), each part twice a battery's depth: the box stands two pixels in from the block's faces, a battery's panel one.
    # The in side's at the back, the out side's (the same, turned half round) at the front, its post at the block's face.
    # The flange's edges the sheet's plain strips: a pixel deep, its face's lit corner studs wrapped onto its top as two
    # near-white nubs
    part = lambda name, a, b, z0, z1, **kw: terminal_part("#in", name, a, b, z0, z1, **kw)
    back = [part("flange", 5, 11, 1, 2, plain_edges=True), part("collar", 6, 10, 0.5, 1), part("post", 7, 9, 0, 0.5)]
    front = turned(back, "south")
    for e in front:
        for face in e["faces"].values():
            face["texture"] = "#out"
    terminals_ = back + front
    for suffix, ends, turn in (("", ("north", "south"), None), ("_vertical", ("up", "down"), "down"),
                               ("_vertical_down", ("up", "down"), "up")):
        body = {"from": [2, 2, 2], "to": [14, 14, 14], "name": "body", "faces": {
            d: {"texture": "#end" if d in ends else "#window", "uv": [2, 2, 14, 14]} for d in DIRS}}
        parts = culled(turned(terminals_, turn) if turn else turned(terminals_, "north"))
        block_model("power_meter" + suffix, {"parent": "minecraft:block/block", "textures": textures, "elements": [body] + parts})
    # pointing up or down a model of its own, its windows upright on its four sides (tipped over, two sides showed theirs
    # on end) - its readout is drawn upright on them whichever way it points (PowerMeterRenderer)
    states = {f"facing={facing}": {"model": f"{NS}:block/power_meter", **turn} for facing, turn in TURN_SOUTH.items()}
    states |= {f"facing={facing}": {"model": f"{NS}:block/power_meter{suffix}"} for facing, suffix, _ in VERTICAL}
    blockstate("power_meter", {"variants": states})
    # its item the block with a reading drawn in its windows (gen_tec's power_meter_side_item): no renderer lights an
    # item's, and an empty black window read as a dead screen
    block_model("power_meter_item", {"parent": f"{NS}:block/power_meter", "textures": {"window": f"{NS}:block/power_meter_side_item",
                                                                                      "particle": window}})
    front_item("power_meter", f"{NS}:block/power_meter_item")


def gauge_glow(name, texture, y0=1, y1=15):
    """A battery's lit gauge segments over its front (the panel at z 15), glowing: drawn cut out, at full light, as far
    off the panel as Nookworks' lamps are off theirs (0.05), clear of it at any distance; up the face from {@code y0} to
    {@code y1} (a Large Battery's half from its seam, where a segment runs on into the other half)."""
    block_model(name, {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                       "textures": {"glow": texture, "particle": texture},
                       "elements": [{"from": [1, y0, 15.05], "to": [15, y1, 15.05], "name": "glow", "light_emission": 15,
                                     "shade_direction_override": "up",
                                     "faces": {"south": {"texture": "#glow", "uv": [1, 16 - y1, 15, 16 - y0]}}}]})


def cube(name, texture=None, states=True):
    block_model(name, {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/{texture or name}"}})
    if states:
        blockstate(name, {"variants": {"": {"model": f"{NS}:block/{name}"}}})
    item(name)


ARM_SECTIONS = 4     # the Loading Arm's boom: nested tubes sliding out of each other (LoadingArmRenderer.SECTIONS)
ARM_SECTION = 9      # each tube's length, in pixels
ARM_STEP = 0.5       # how much further out each tube starts, all drawn in (so the boom drawn in is 9.5 long)
ARM_GAUGES = (3, 2.5, 2, 1.5)
ITEM_TILT = 22.5


def loading_arm():
    """
    The Loading Arm (dev.nooktech.conveyor.LoadingArmBlock), drawn facing north - the belt under its machine carrying
    north, the arm reaching back south over the machine's edge to the belt before it. Its block: a squat turret in
    Nookworks' frame at the back of the machine's top (toward the belt it reaches to, so the boom clears the machine's
    edge), a brass turntable on it and the shoulder's yoke; before it the funnel it drops things into, sheet steel round
    a dark mouth. Its arm, in parts the LoadingArmRenderer turns about
    their pivot (8, 8, 8), each drawn pointing south (+z): the boom's four tubes, drawn in, thick black iron out to thin
    bright iron, each with a brass collar at its mouth - the renderer slides each out by as much as the one before -
    and the claw hanging from the boom's end, open or closed. Its tubes and funnel on its own sheet
    (tools/textures/gen_tec.py's loading_arm_sheet), the tubes shaded round as rods; its turret and yoke on the belt's
    gearbox sheet, each face a region of its own size.
    """
    tex = {"gearbox": f"{NS}:block/conveyor_gearbox", "rail": f"{NS}:block/conveyor_rail", "arm": f"{NS}:block/loading_arm",
           "brass": "nookworks:block/brass_fitting", "particle": f"{NS}:block/conveyor_gearbox"}
    gb = lambda u0, v0, u1, v1, **extra: {"texture": "#gearbox", "uv": [u0, v0, u1, v1], **extra}
    arm = lambda u0, v0, u1, v1, **extra: {"texture": "#arm", "uv": [u0, v0, u1, v1], **extra}

    def brass(frm, to):
        """A brass part's faces in Nookworks' turned brass (brass_fitting: rows 0..1 lit, 2..4 its face, 5 shaded), each
        face a window of it as large as itself: a side lit along its top edge and its face under it - both lit rows on a
        side three pixels tall or more, one on a smaller, the upper half of one on a rim a pixel tall - a top lit, an
        underside in the shaded row. (One texel of the belt gearbox's brass stretched over every face made the joint,
        the collars and the turntable flat yellow blocks.)"""
        wx, wy, wz = (to[i] - frm[i] for i in range(3))
        top = 0 if wy >= 3 else 1 if wy > 1 else 1.5
        side = lambda w: {"texture": "#brass", "uv": [0, top, w, top + wy]}
        return {"north": side(wx), "south": side(wx), "east": side(wz), "west": side(wz),
                # an underside ending at the shaded row - or, longer than the rows above it (the claw's slide), from the top
                "up": {"texture": "#brass", "uv": [0, 0, wx, wz]}, "down": {"texture": "#brass", "uv": [0, max(0, 6 - wz), wx, max(6, wz)]}}
    dark = {"texture": "#rail", "uv": [4, 0, 12, 6]}
    # the funnel's walls: the sheet (8 by 4) up their faces and ends, its lit rim along their tops
    wall = arm(8, 0, 16, 4)
    base = [
        # the turret: Nookworks' framed panel (the gearbox's side) on every face at its own size
        {"from": [4, 0, 8.5], "to": [12, 5, 16], "name": "turret", "faces": {
            "north": gb(0, 0, 8, 5), "south": gb(0, 0, 8, 5), "east": gb(0, 0, 7.5, 5), "west": gb(0, 0, 7.5, 5),
            "up": gb(0, 0, 8, 7.5), "down": gb(0, 0, 8, 7.5, cullface="down")}},
        {"from": [5, 5, 9.5], "to": [11, 6, 15], "name": "turntable", "faces": {
            **{d: f for d, f in brass([5, 5, 9.5], [11, 6, 15]).items() if d != "down"}, "up": gb(0, 9, 5, 14)}},
        {"from": [5.5, 6, 10.75], "to": [6.5, 12.5, 13.75], "name": "yoke", "faces": {
            "north": gb(12, 0, 13, 6.5), "south": gb(12, 0, 13, 6.5), "east": gb(12, 0, 15, 6.5), "west": gb(12, 0, 15, 6.5),
            "up": gb(12, 0, 13, 3)}},
        {"from": [9.5, 6, 10.75], "to": [10.5, 12.5, 13.75], "name": "yoke", "faces": {
            "north": gb(12, 0, 13, 6.5), "south": gb(12, 0, 13, 6.5), "east": gb(12, 0, 15, 6.5), "west": gb(12, 0, 15, 6.5),
            "up": gb(12, 0, 13, 3)}},
        # the funnel: four sheet walls leaning in round its dark mouth, the long ones closed at their ends too (open, each
        # corner showed a slot through)
        {"from": [4, 0, 1], "to": [12, 4, 1.75], "name": "funnel", "faces": {
            "north": wall, "south": wall, "up": arm(8, 0, 16, 0.75), "east": arm(8, 0, 8.75, 4), "west": arm(8, 0, 8.75, 4)}},
        {"from": [4, 0, 5.75], "to": [12, 4, 6.5], "name": "funnel", "faces": {
            "north": wall, "south": wall, "up": arm(8, 0, 16, 0.75), "east": arm(8, 0, 8.75, 4), "west": arm(8, 0, 8.75, 4)}},
        {"from": [4, 0, 1.75], "to": [4.75, 4, 5.75], "name": "funnel", "faces": {
            "east": arm(8, 0, 12, 4), "west": arm(8, 0, 12, 4), "up": arm(8, 0, 12, 0.75, rotation=90)}},
        {"from": [11.25, 0, 1.75], "to": [12, 4, 5.75], "name": "funnel", "faces": {
            "east": arm(8, 0, 12, 4), "west": arm(8, 0, 12, 4), "up": arm(8, 0, 12, 0.75, rotation=90)}},
        {"from": [4.75, 0.5, 1.75], "to": [11.25, 1, 5.75], "name": "mouth", "faces": {"up": dark}},
    ]
    block_model("loading_arm", {"parent": "minecraft:block/block", "textures": tex, "elements": base})
    states = [{"when": {"facing": f}, "apply": {"model": f"{NS}:block/loading_arm", **t}}
              for f, t in TURN_NORTH.items() if f not in ("up", "down")]
    for stand in arm_stands():
        states.append({"when": {"stand": stand}, "apply": {"model": f"{NS}:block/loading_arm_stand_{stand}"}})
    blockstate("loading_arm", {"multipart": states})

    def tube(i):
        w = ARM_GAUGES[i]
        lo, hi = 8 - w / 2, 8 + w / 2
        z0 = 8 - 1 + ARM_STEP * i
        z1 = z0 + ARM_SECTION
        # a rod shaded across as thick as it is, along its length - black iron for the two thick tubes, bright steel for
        # the thin - its sides turned so their dark edge is underneath; its far end the shade's lit middle, its mouth's
        # end left to the collar round it (drawn in the collar's own end plane, the two fought)
        c0 = 0 if i < 2 else 4
        rod = arm(c0, 0, c0 + w, ARM_SECTION)
        out = [{"from": [lo, lo, z0], "to": [hi, hi, z1], "name": f"tube {i}", "faces": {
                    "east": {**rod, "rotation": 90}, "west": {**rod, "rotation": 90}, "up": dict(rod), "down": dict(rod),
                    "north": arm(c0 + 1, 0, c0 + 2, 1)}},
               # the collar round its mouth, the next tube sliding out of it
               {"from": [lo - 0.25, lo - 0.25, z1 - 1], "to": [hi + 0.25, hi + 0.25, z1], "name": "collar",
                "faces": brass([lo - 0.25, lo - 0.25, z1 - 1], [hi + 0.25, hi + 0.25, z1])}]
        if i == 0:  # the pin through the yoke it turns on, a quarter pixel proud of the tube as the collars are
            out.append({"from": [6.25, 6.25, 6.25], "to": [9.75, 9.75, 9.75], "name": "joint",
                        "faces": brass([6.25, 6.25, 6.25], [9.75, 9.75, 9.75])})
        return out

    for i in range(ARM_SECTIONS):
        block_model(f"loading_arm_boom_{i}", {"parent": "minecraft:block/block", "textures": tex, "elements": tube(i)})
    for name, spread in (("loading_arm_claw", 2.5), ("loading_arm_claw_shut", 1.25)):
        rail = {"texture": "#rail", "uv": [0, 0, 2, 4]}
        claw = [{"from": [6.5, 6, 6.5], "to": [9.5, 8, 9.5], "name": "wrist", "faces": brass([6.5, 6, 6.5], [9.5, 8, 9.5])},
                # the slide the fingers hang from and run along, under the wrist and a quarter pixel past them open (the
                # user, 2026-11-15: opened wider than the wrist, the fingers hung from nothing); half a pixel into the wrist,
                # so no face of it lies in the wrist's underside
                {"from": [7.25, 5.5, 4.5], "to": [8.75, 6.5, 11.5], "name": "slide", "faces": brass([7.25, 5.5, 4.5], [8.75, 6.5, 11.5])}]
        for z0 in (8 - spread - 0.75, 8 + spread - 0.25):
            # its top closed too: the slide is narrower than a finger, and a strip either side of it showed through
            claw.append({"from": [7, 3, z0], "to": [9, 6, z0 + 1], "name": "finger", "faces": {
                **{d: rail for d in ("north", "south", "east", "west", "down")}, "up": {"texture": "#rail", "uv": [0, 0, 2, 1]}}})
        block_model(name, {"parent": "minecraft:block/block", "textures": tex, "elements": claw})
    # the wire the claw is let down on past the boom's reach (a belt three blocks down, under a two-high machine): half a
    # pixel of bright steel a block long, down from the boom's end to the wrist, scaled by the renderer to its length
    # (meant unshaded; a renderer lights a face by the way it faces, whatever its model says)
    wire = arm(4.5, 0, 5, 8)
    block_model("loading_arm_cable", {"parent": "minecraft:block/block", "textures": tex, "elements": [
        {"from": [7.75, -8, 7.75], "to": [8.25, 8, 8.25], "name": "wire", "shade_direction_override": "up",
         "faces": {d: dict(wire) for d in ("north", "east", "south", "west")}}]})
    # its item: the turret and funnel, the boom drawn in and raised over them
    upper = []
    for i in range(ARM_SECTIONS):
        for e in tube(i):
            # pointing north over the funnel: mirrored in z about the shoulder (8, 11, 12.25)
            f, t = e["from"], e["to"]
            e["from"] = [f[0], f[1] + 3, 16.5 - t[2]]
            e["to"] = [t[0], t[1] + 3, 16.5 - f[2]]
            e["faces"] = {{"north": "south", "south": "north"}.get(d, d): v for d, v in e["faces"].items()}
            e["rotation"] = {"origin": [8, 11, 12.25], "axis": "x", "angle": ITEM_TILT}
            upper.append(e)
    # and under the turret and the funnel both, the dark mounting plate they stand on, half a pixel thick and half a pixel
    # proud of them round its edge (placed, both stand on the machine's top; alone, the funnel was a loose black box beside
    # the turret, in a frame and in the slot)
    plate = {"from": [3.5, -0.5, 0.5], "to": [12.5, 0, 16], "name": "mounting plate", "faces": {
        "north": {"texture": "#rail", "uv": [3.5, 0, 12.5, 0.5]}, "south": {"texture": "#rail", "uv": [3.5, 0, 12.5, 0.5]},
        "east": {"texture": "#rail", "uv": [0.5, 0, 16, 0.5]}, "west": {"texture": "#rail", "uv": [0.5, 0, 16, 0.5]},
        "up": {"texture": "#rail", "uv": [3.5, 0.5, 12.5, 16]}, "down": {"texture": "#rail", "uv": [3.5, 0.5, 12.5, 16]}}}
    block_model("loading_arm_item", {"parent": "minecraft:block/block", "textures": tex, "elements": base + upper + [plate]})
    # shown a size up in the inventory and lifted to the slot's middle (block/block's left it small and low); in an item
    # frame turned side on, the turret, its funnel and the raised boom in profile, and in the hand nearly so and lifted
    # into view (block/block's looked down the boom: in a frame a dark turret with its brass tip floating over it, in
    # hand a tube pointing into the screen); the left hand mirrors the right
    write(ASSETS / "models/item/loading_arm.json", {"parent": f"{NS}:block/loading_arm_item", "display": {
        "gui": {"rotation": [30, 225, 0], "translation": [0, 1.6, 0], "scale": [0.8, 0.8, 0.8]},
        "fixed": {"rotation": [0, 90, 0], "translation": [0, -0.5, 0], "scale": [0.65, 0.65, 0.65]},
        "firstperson_righthand": {"rotation": [0, 70, 0], "translation": [0, 3.5, 0], "scale": [0.4, 0.4, 0.4]}}})
    item("loading_arm", f"{NS}:item/loading_arm")



def extras(prefix, folder):
    """Runs every {@code <prefix>*.py} beside this script (a feature's own part of it), handing each this module, so it
    uses this script's helpers and what it writes counts as written here."""
    import importlib.util
    import sys
    me = sys.modules[__name__]
    for path in sorted(Path(folder).glob(prefix + "*.py")):
        spec = importlib.util.spec_from_file_location(path.stem, path)
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        module.main(me)

# ---------------------------------------------------------------- the Coordinate Transporter (a prototype, 2026-12-09)
EXIT_MODES = ("energy", "liquid", "block", "dispenser", "dropper")


def coordinate_transporter():
    """
    The Coordinate Transporter, a machine cabinet; and its exits: a cube of swirling light in its mode's colour, as large
    as its stage (a speck, then the whole cell), its mouth - a vortex into a dark eye - on its facing side; inside its
    veil a swirl turning the other way and a dark core in that, seen through it: a hole in the air from any side. Lit of themselves (light_emission), translucent, nothing culled: a cable or a
    pipe ending at an open one meets its bright square rim. Drawn facing north, turned by the blockstate.
    """
    machine("coordinate_transporter", "coordinate_transporter_front", "coordinate_transporter_side", "coordinate_transporter_top")
    variants = {}
    for mode in EXIT_MODES:
        side, mouth = f"{NS}:block/transporter_exit_{mode}", f"{NS}:block/transporter_exit_{mode}_mouth"
        core = f"{NS}:block/transporter_exit_{mode}_core"
        swirl = f"{NS}:block/transporter_exit_{mode}_swirl"
        for stage, half in enumerate((2, 4, 6, 8)):
            def cube(h, north, others, name):
                lo, hi = 8 - h, 8 + h
                face = lambda tex: {"texture": tex, "uv": [0, 0, 16, 16]}
                return {"from": [lo, lo, lo], "to": [hi, hi, hi], "name": name, "light_emission": 14,
                        "shade_direction_override": "up",
                        "faces": {"north": face(north), "south": face(others), "east": face(others), "west": face(others),
                                  "up": face(others), "down": face(others)}}
            block_model(f"transporter_exit_{mode}_{stage}", {
                "parent": "minecraft:block/block", "render_type": "minecraft:translucent", "ambientocclusion": False,
                "textures": {"particle": side, "side": side, "mouth": mouth, "core": core, "swirl": swirl},
                "elements": [cube(half * 0.4, "#core", "#core", "core"), cube(half * 0.75, "#swirl", "#swirl", "swirl"),
                             cube(half, "#mouth", "#side", "veil")]})
            for facing, turn in TURN_NORTH.items():
                variants[f"facing={facing},mode={mode},stage={stage}"] = {"model": f"{NS}:block/transporter_exit_{mode}_{stage}", **turn}
    blockstate("transporter_exit", {"variants": variants})


# ---------------------------------------------------------------- the Bulkhead Node and Plasma Bulkhead (2026-12-10)
# the membrane's quarters: for each plane (its normal), the two axes in it, in the order the block's properties name
# a quarter by (dev.nooktech.bulkhead.PlasmaBulkheadBlock#QUARTERS)
PLASMA_PLANES = {"x": ("y", "z"), "y": ("x", "z"), "z": ("x", "y")}
PLASMA_SIDES = {"x": ("west", "east"), "y": ("down", "up"), "z": ("north", "south")}
# the membrane's panel tints (gen_tec.py's PLASMA_TINTS; client.BulkheadNodeModel's TINTS), and how far each quarter's
# list of them is turned (nn, np, pn, pp), so no two panels of a block share one
PLASMA_TINTS = 6
PLASMA_TURNS = (0, 3, 5, 2)


def plasma_quarter(normal, su, sv):
    """A quarter of a membrane a pixel thin through the block's middle, its normal {@code normal}: the low (n) or high (p)
    half of the block along each of the plane's axes. Its two faces only, textured as the place in the block they are."""
    axes = "xyz"
    lo, hi = [0, 0, 0], [16, 16, 16]
    n = axes.index(normal)
    lo[n], hi[n] = 7.5, 8.5
    u, v = PLASMA_PLANES[normal]
    for axis, side in ((u, su), (v, sv)):
        i = axes.index(axis)
        lo[i], hi[i] = (0, 8) if side == "n" else (8, 16)
    return {"from": lo, "to": hi, "light_emission": 15, "shade_direction_override": "up",
            "faces": {d: {"texture": "#all"} for d in PLASMA_SIDES[normal]}}


# The node's shape (the user, 2026-12-11: 「ノードももう少し立体感的な形を足して、それっぽくできそうだな」; of four on trial,
# 「コレはbがカッコいいかな」): its frame and core, and a prong along each of the six ways - the ways a face's edges leave it
NODE_SIDES = ("north", "south", "east", "west", "up", "down")


def node_part(lo, hi, texture, tone=None):
    """One part of a node: Hardened Steel (shaded) or its light ({@code tone} given: unshaded, and glowing once full,
    brightly once on)."""
    part = {"from": list(lo), "to": list(hi), "faces": {d: {"texture": f"#{texture}"} for d in NODE_SIDES}}
    if tone is not None:
        part["shade_direction_override"] = "up"
        if tone != "dark":
            part["light_emission"] = 15 if tone == "lit" else 6
    return part


def node_parts(tone):
    """The node's model at one tone (dark, dim, lit): its frame round fine glass, its electrode's core inside, and along
    each of the six ways a collar, a prong and a light at its tip, to half a pixel short of its block's side
    (BulkheadNodeBlock.BODY, its shape)."""
    core = {"from": [6, 6, 6], "to": [10, 10, 10], "name": "core",
            "faces": {d: {"texture": "#core", "uv": [6, 6, 10, 10]} for d in NODE_SIDES}}
    if tone == "lit":
        core |= {"light_emission": 15, "shade_direction_override": "up"}
    frame = {"from": [5, 5, 5], "to": [11, 11, 11], "name": "frame",
             "faces": {d: {"texture": "#frame", "uv": [5, 5, 11, 11]} for d in NODE_SIDES}}
    parts = [core, frame]
    for axis in range(3):
        for high in (False, True):
            def span(a0, a1, w0, w1):
                lo, hi = [w0] * 3, [w1] * 3
                lo[axis], hi[axis] = (a0, a1) if high else (16 - a1, 16 - a0)
                return lo, hi
            parts.append(node_part(*span(11, 12.5, 6.5, 9.5), "steel"))
            parts.append(node_part(*span(12.5, 14.5, 7, 9), "steel"))
            parts.append(node_part(*span(14.5, 15.5, 7, 9), "glow", tone))
    return parts


def bulkhead():
    """
    The Bulkhead Node (node_parts): a hardened steel frame six pixels a side round fine glass, its Diamond Electrode's
    core four pixels a side inside - dark while it fills, dim once full, bright and lit of itself while it is on - and a
    prong along each of the six ways, a light at its tip. The Plasma Bulkhead: a membrane a pixel thin through the
    middle of its block (「バリアは薄く（1ピクセルとか）」), in quarters, each drawn where the block's state says a face covers
    it - a face runs from its nodes' middles, so a cell at its edge holds half of it and a box's edge an L of two planes.
    The quarters of a face inside a node's block are drawn by the node's model (client.BulkheadNodeModel), the same
    models. Lit of itself, translucent; it has no item.
    """
    sides = ("north", "south", "east", "west", "up", "down")
    for tone in ("dark", "dim", "lit"):
        block_model(f"bulkhead_node_{tone}", {
            "parent": "minecraft:block/block", "render_type": "minecraft:translucent",
            "textures": {"particle": f"{NS}:block/bulkhead_node_frame", "frame": f"{NS}:block/bulkhead_node_frame",
                         "core": f"{NS}:block/bulkhead_node_core_{tone}", "steel": f"{NS}:block/bulkhead_node_steel",
                         "glow": f"{NS}:block/bulkhead_node_glow_{tone}"},
            "elements": node_parts(tone)})
    blockstate("bulkhead_node", {"variants": {
        "active=false,charged=false": {"model": f"{NS}:block/bulkhead_node_dark"},
        "active=true,charged=false": {"model": f"{NS}:block/bulkhead_node_dark"},
        "active=false,charged=true": {"model": f"{NS}:block/bulkhead_node_dim"},
        "active=true,charged=true": {"model": f"{NS}:block/bulkhead_node_lit"}}})
    # held and shown as a block is (its prongs reach nearly a block's size)
    block_model("bulkhead_node_item", {"parent": f"{NS}:block/bulkhead_node_dim"})
    item("bulkhead_node", f"{NS}:block/bulkhead_node_item")
    # each quarter - one panel - in one of the membrane's tints (gen_tec's PLASMA_TINTS), chosen by its place: the tints
    # listed in another order for each quarter, so that the four panels of a block, drawn with one draw, are four tints
    parts = []
    for normal in PLASMA_PLANES:
        for su in "np":
            for sv in "np":
                turn = (PLASMA_TURNS[("n", "p").index(su) * 2 + ("n", "p").index(sv)] + "xyz".index(normal)) % PLASMA_TINTS
                apply = []
                for k in range(PLASMA_TINTS):
                    tint = (k + turn) % PLASMA_TINTS
                    name = f"plasma_bulkhead_{normal}_{su}{sv}_{tint}"
                    block_model(name, {
                        "parent": "minecraft:block/block", "render_type": "minecraft:translucent", "ambientocclusion": False,
                        "textures": {"particle": f"{NS}:block/plasma_bulkhead_0", "all": f"{NS}:block/plasma_bulkhead_{tint}"},
                        "elements": [plasma_quarter(normal, su, sv)]})
                    apply.append({"model": f"{NS}:block/{name}"})
                parts.append({"when": {f"{normal}_{su}{sv}": "true"}, "apply": apply})
    # where two planes meet at a right angle in a cell - a box's edge, its two walls' membranes each ending at the line
    # through the cell's middle - the half-pixel square between their ends, on the corner's outer side, filled: else a
    # hair of a gap runs down the edge (the user, 2026-12-11: 「バリアとバリアの間に微妙に隙間あるのが気になる」). Only
    # where each plane holds one side of the line there (an L): where one runs on across it, the other's end lies inside it
    for p_axis, q_axis in (("x", "y"), ("x", "z"), ("y", "z")):
        r_axis = next(a for a in "xyz" if a not in (p_axis, q_axis))
        for h in "np":
            for s1 in "np":  # which way along q the p-plane's leg goes
                for s2 in "np":  # which way along p the q-plane's leg goes
                    other = {"n": "p", "p": "n"}
                    when = {plasma_quarter_name(p_axis, {r_axis: h, q_axis: s1}): "true",
                            plasma_quarter_name(p_axis, {r_axis: h, q_axis: other[s1]}): "false",
                            plasma_quarter_name(q_axis, {r_axis: h, p_axis: s2}): "true",
                            plasma_quarter_name(q_axis, {r_axis: h, p_axis: other[s2]}): "false"}
                    lo, hi = {}, {}
                    lo[r_axis], hi[r_axis] = (0, 8) if h == "n" else (8, 16)
                    # the gap's side of the line: away from the other plane's leg
                    lo[p_axis], hi[p_axis] = (7.5, 8) if s2 == "p" else (8, 8.5)
                    lo[q_axis], hi[q_axis] = (7.5, 8) if s1 == "p" else (8, 8.5)
                    faces = {PLASMA_SIDES[p_axis][0 if s2 == "p" else 1]: {"texture": "#all"},
                             PLASMA_SIDES[q_axis][0 if s1 == "p" else 1]: {"texture": "#all"}}
                    name = f"plasma_bulkhead_joint_{p_axis}{q_axis}_{h}{s1}{s2}"
                    block_model(name, {
                        "parent": "minecraft:block/block", "render_type": "minecraft:translucent", "ambientocclusion": False,
                        "textures": {"particle": f"{NS}:block/plasma_bulkhead_0", "all": f"{NS}:block/plasma_bulkhead_0"},
                        "elements": [{"from": [lo[a] for a in "xyz"], "to": [hi[a] for a in "xyz"], "light_emission": 15,
                                      "shade_direction_override": "up", "faces": faces}]})
                    parts.append({"when": when, "apply": {"model": f"{NS}:block/{name}"}})
    blockstate("plasma_bulkhead", {"multipart": parts})
    # the membrane's edge (the user's picture, 2026-12-11: the wall's edge drawn in light; then 「くっきりしすぎ」): for each
    # quarter, a bar a pixel wide along each of its four edges, inside it, as thick as the membrane - drawn where the
    # quarter beside it across that edge is not held (client.PlasmaBulkheadModel, PlasmaBulkheadBlock.rims), so it runs
    # round a face, along its nodes' middles, and down a box's edges
    axes = "xyz"
    for normal in PLASMA_PLANES:
        u, v = PLASMA_PLANES[normal]
        for su in "np":
            for sv in "np":
                for edge in ("un", "up", "vn", "vp"):
                    lo, hi = [0, 0, 0], [16, 16, 16]
                    n = axes.index(normal)
                    lo[n], hi[n] = 7.45, 8.55  # the membrane's own thickness, a hair proud of its faces
                    for axis, side in ((u, su), (v, sv)):
                        i = axes.index(axis)
                        lo[i], hi[i] = (0, 8) if side == "n" else (8, 16)
                    i = axes.index(u if edge[0] == "u" else v)
                    if edge[1] == "n":
                        hi[i] = lo[i] + 1
                    else:
                        lo[i] = hi[i] - 1
                    block_model(f"plasma_bulkhead_rim_{normal}_{su}{sv}_{edge}", {
                        "parent": "minecraft:block/block", "render_type": "minecraft:translucent", "ambientocclusion": False,
                        "textures": {"particle": f"{NS}:block/plasma_bulkhead_rim", "rim": f"{NS}:block/plasma_bulkhead_rim"},
                        "elements": [{"from": lo, "to": hi, "light_emission": 15, "shade_direction_override": "up",
                                      "faces": {d: {"texture": "#rim"} for d in ("north", "south", "east", "west", "up", "down")}}]})
    # the ripple a strike sends out across the membrane - its rings, its haze and the point it struck
    # (client.BulkheadRippleParticle takes them in that order) - and the glints on it
    write(ASSETS / "particles/bulkhead_ripple.json",
          {"textures": [f"{NS}:bulkhead_ripple_ring", f"{NS}:bulkhead_ripple_haze", f"{NS}:bulkhead_ripple_point"]})
    write(ASSETS / "particles/bulkhead_glint.json", {"textures": [f"{NS}:bulkhead_glint"]})


def plasma_quarter_name(normal, halves):
    """The block property of the quarter of the plane facing along {@code normal} on the given halves of its two axes."""
    u, v = PLASMA_PLANES[normal]
    return f"{normal}_{halves[u]}{halves[v]}"

def main():
    long_hopper()
    short_range_magnet_chest()
    # a built furnace's works (steel.FurnaceWorksBlock): unseen, the furnace's renderer drawing its pipes; a particle only
    block_model("furnace_works", {"textures": {"particle": "minecraft:block/nether_bricks"}})
    blockstate("furnace_works", {"variants": {"": {"model": f"{NS}:block/furnace_works"}}})
    batteries()
    electric_sifter()
    fishing_machine()
    auto_brewer()
    enchanter()
    enchantment_extractor()
    feeder()
    wire_drawer()
    pumpkin_carver()
    auto_crafter()
    chunk_loader()
    quarry()
    large_quarry()
    block_breaker()
    block_placer()
    coordinate_transporter()
    bulkhead()
    power_meter()
    conveyor_belt()
    loading_arm()
    conveyor_trestle()
    shafts()
    hobson_joint()
    utility_pole()
    wire_coil()
    flat_item("zipline_handle")  # the same in hand and hotbar while riding: a rider's hands, and the handle, are drawn on the cable
    zipline_anchor()
    zipline_cable()
    print("models written to", ASSETS)
    extras("gen_models_", Path(__file__).parent)


if __name__ == "__main__":
    main()

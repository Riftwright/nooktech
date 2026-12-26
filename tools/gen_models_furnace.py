"""The brick furnaces' steelwork, run by gen_models.py at the end of its own (its extras).

Built whole, a Coke Oven or a Blast Furnace is dressed in steel (client/BrickFurnaceRenderer draws it over the bricks
while the controller shows FORMED), so it reads from across a field as the machine it is and not as a box of bricks -
DECISIONS: built structures are one machine, not stacked casing - and the two are told apart by their shapes:

- the Coke Oven as a real one is held: buckstays up its corners and either side of its door, the ones at its front and
  back tied across its roof by rods; at its back, where a real oven's ram pushes the coke out, a cast door under a
  lintel between the back buckstays; its charging lid on the roof's middle; its gas offtake - a standpipe, its head
  open to flare, a gooseneck bent over its back edge, its flange blind where the gas main would bolt on - at the back
  of the roof;
- the Blast Furnace banded: angles up its corners, hoops round it, the bustle main - the pale pipe of the hot blast -
  round its waist with two tuyeres down into the hearth on each side, a funnel and the charge in its throat, two
  uptakes off its top joined by a crossover and a downcomer down its back to the bustle main.

Every part stands at most about three pixels off the brick, and the bricks keep their own shape (the parts have no
collision). Drawn in the structure's own pixels, facing south as the add-on's machines are: x 0..48 across from its
left, z 0..48 from its back to its front (its door), y up from the ground. A part is split at every block (so its
texture tiles, a pixel to a pixel, with no seam) and each piece sorted by where it stands - a face at a course, a corner
at a course, or the roof - into a model of its own: the renderer lights each from the air in front of it, so a part up
on a dark side is not drawn lit by the open side's sky, nor by the controller's own glow. A model may only reach 16
pixels outside its block, so each is written about its own middle and moved back into place (its root transform).
"""
import math
import shutil

NS = "nooktech"
FOLDER = "furnace_dressing"
TEXTURES = {
    "upright": f"{NS}:block/furnace_upright", "run": f"{NS}:block/furnace_run", "parts": f"{NS}:block/furnace_parts",
    "glow": f"{NS}:block/furnace_glow", "brass": "nookworks:block/brass_fitting", "cast": "nookworks:block/black_iron",
    "charge": f"{NS}:block/furnace_charge", "charge_lit": f"{NS}:block/furnace_charge_lit",
    "pusher": f"{NS}:block/furnace_pusher_door", "opening": f"{NS}:block/coke_oven_opening",
}
# furnace_upright's columns and furnace_run's rows (tools/textures/gen_tec_furnace.py)
STUDDED, PLAIN, PALE_PIPE, IRON_PIPE = 0, 4, 8, 12
BAND, BAND_TOP, PALE_RUN, IRON_RUN, PLAIN_RUN = 0, 2, 4, 8, 12
# furnace_parts' pieces: (u, v) of their top left
HEAD_BORE, PEEP, LID, BOSS = (0, 0), (12, 0), (0, 6), (10, 6)
# where the renderer takes each model's light (BrickFurnaceRenderer.Side), in its order
SIDES = ("front", "back", "left", "right", "front_left", "front_right", "back_left", "back_right")
# and what glows while it works, drawn at full light: by the face it is on, or the roof (BrickFurnaceRenderer.GLOWS)
GLOW_SIDES = ("top", "front", "back", "left", "right")
WIDE = 48
FACES = ("north", "east", "south", "west", "up", "down")
EPS = 1e-6
# A hair, and how far a buckstay stands off the brick: a hair under two pixels. A pipe joined to a brick of the Coke
# Oven - any of them draws its tar - has a collar two pixels deep against the block it joins, and set to pull, a wider
# fitting as deep (Nookworks' copper_pipe_side and copper_pipe_pull). A buckstay two pixels proud had its studded face
# in the plane of theirs, and where a pipe stood on one the two flickered (the user, 2026-12-22, with a picture). So
# the pipe's fitting is seen whole, the buckstay under it; FurnaceSteelworkTests holds every part to it.
HAIR = 0.05
STAY = 2 - HAIR


# ---------------------------------------------------------------- pieces and their faces

def cells(lo, hi):
    """lo..hi cut where it crosses a block's edge."""
    out = []
    a = lo
    while a < hi - EPS:
        b = min(hi, (math.floor(a / 16 + EPS) + 1) * 16)
        out.append((a, b))
        a = b
    return out


def local(a, b):
    """lo..hi within one block, as that block's pixels."""
    k = math.floor(a / 16 + EPS)
    return a - 16 * k, b - 16 * k


def size(face, f, t):
    """A face's width and height, as its texture is laid on it."""
    dx, dy, dz = t[0] - f[0], t[1] - f[1], t[2] - f[2]
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}[face]


def num(v):
    v = round(v, 4)
    return int(v) if v == int(v) else v


def offset(face, f, t, part):
    """
    Where a piece's face (f..t) starts within its part's face ({@code part}: the part's from and to), as the texture is
    laid on the face - from its left as seen and from its top - so a part cut at a block's edge goes on with its picture.
    """
    pf, pt = part
    return {"north": (pt[0] - t[0], pt[1] - t[1]), "south": (f[0] - pf[0], pt[1] - t[1]),
            "west": (f[2] - pf[2], pt[1] - t[1]), "east": (pt[2] - t[2], pt[1] - t[1]),
            "up": (f[0] - pf[0], f[2] - pf[2]), "down": (f[0] - pf[0], pt[2] - t[2])}[face]


def patch(tex, u, v, face, f, t, rotation=None, part=None):
    """
    A face given the piece of {@code tex} at (u, v) as big as it is, a pixel to a pixel; a piece of a part cut at a
    block's edge, its own piece of the part's picture (a part longer than its texture is one even all along, as a flange's
    brass, and each piece starts it again).
    """
    w, h = size(face, f, t)
    if part is not None and rotation is None:
        whole_w, whole_h = size(face, *part)
        if u + whole_w <= 16 + EPS and v + whole_h <= 16 + EPS:
            du, dv = offset(face, f, t, part)
            u, v = u + du, v + dv
    if rotation in (90, 270):
        w, h = h, w
    out = {"texture": "#" + tex, "uv": [num(u), num(v), num(u + w), num(v + h)]}
    assert all(-EPS <= c <= 16 + EPS for c in out["uv"]), (tex, out["uv"], face, f, t)
    if rotation:
        out["rotation"] = rotation
    return out


def upright(cols, side=PLAIN + 1, cap=(PLAIN, 0), tex="upright"):
    """
    A part standing: each upright face the pattern starting at its column in {@code cols} (by face; the rest {@code
    side}, plain steel), the height where it stands - a stud lands at the same height on every block - and its ends
    plain.
    """
    def skin(face, f, t, part):
        if face in ("up", "down"):
            return patch(tex, cap[0], cap[1], face, f, t, part=part)
        w, _ = size(face, f, t)
        y0, y1 = local(f[1], t[1])
        col = cols.get(face, side) + offset(face, f, t, part)[0]
        assert col + w <= 16 + EPS, (face, f, t, part)
        return {"texture": "#" + tex, "uv": [num(col), num(16 - y1), num(col + w), num(16 - y0)]}
    return skin


def lying(axis, row, top=None, tex="run"):
    """
    A part lying along {@code axis} ("x" or "z"): its long faces the pattern from {@code row} down, its length where it
    lies; its top and underside the rows from {@code top}; its ends the same rows, end on.
    """
    top = row if top is None else top

    def skin(face, f, t, part):
        x0, x1 = local(f[0], t[0])
        z0, z1 = local(f[2], t[2])
        w, h = size(face, f, t)
        if face in ("up", "down"):
            if axis == "x":
                return {"texture": "#" + tex, "uv": [num(x0), num(top), num(x1), num(top + h)]}
            return {"texture": "#" + tex, "uv": [num(z0), num(top), num(z1), num(top + w)], "rotation": 90}
        along = {"x": ("north", "south"), "z": ("east", "west")}[axis]
        if face not in along:
            return {"texture": "#" + tex, "uv": [0, num(row), num(w), num(row + h)]}
        u0, u1 = {"south": (x0, x1), "north": (16 - x1, 16 - x0), "west": (z0, z1), "east": (16 - z1, 16 - z0)}[face]
        return {"texture": "#" + tex, "uv": [num(u0), num(row), num(u1), num(row + h)]}
    return skin


def solid(tex, u=0, v=0, side_v=None, turned=False):
    """
    A small part in one material: every face the piece of {@code tex} at (u, v); its upright faces from row {@code
    side_v}; its top and underside turned a quarter if it lies along z ({@code turned}), so a banded texture runs along it.
    """
    def skin(face, f, t, part):
        if face in ("up", "down"):
            return patch(tex, u, v, face, f, t, 90 if turned else None, part)
        return patch(tex, u, v if side_v is None else side_v, face, f, t, part=part)
    return skin


def mix(skin, **faces):
    """{@code skin}, but the faces named drawn by their own skins (a pipe's open end, a tuyere's sight)."""
    def mixed(face, f, t, part):
        return (faces[face] if face in faces else skin)(face, f, t, part)
    return mixed


def flange(axis, thick=2):
    """
    A bolted flange round a pipe along {@code axis} ("x", "y" or "z"), {@code thick} pixels along it: its rim (the faces
    {@code thick} across) furnace_run's band turned to run round it, a stud in its middle - a bolt head on each face -
    and its two faces across the pipe plain dark steel (only their half pixel proud of the pipe shows).
    """
    across = {"x": ("east", "west"), "y": ("up", "down"), "z": ("north", "south")}[axis]

    def skin(face, f, t, part):
        w, h = size(face, f, t)
        if face in across:
            return patch("upright", PLAIN, 0, face, f, t, part=part)
        if abs(h - thick) < EPS:  # the band lies along the face's width, out from its stud both ways
            return {"texture": "#run", "uv": [num(4 - w / 2), BAND, num(4 + w / 2), BAND + thick]}
        return {"texture": "#run", "uv": [num(4 - h / 2), BAND, num(4 + h / 2), BAND + thick], "rotation": 90}
    return skin


class Steelwork:
    """The parts of one furnace, cut into pieces and sorted into its models."""

    def __init__(self, name, height):
        self.name = name
        self.height = height
        self.models = {f"{s}_{c}": [] for c in range(height // 16) for s in SIDES}
        self.models["top"] = []
        for side in GLOW_SIDES:
            self.models[f"glow_{side}"] = []

    def add(self, name, f, t, skin, skip=(), only=None, model=None, tag=None):
        """
        A part from {@code f} to {@code t}, its faces drawn by {@code skin} but those in {@code skip} (against the brick,
        or another part) or not in {@code only}; cut at every block, the faces where it was cut left out. With a {@code
        tag}, each piece goes in its place's model of that tag (its face and course, then the tag): one the renderer
        draws in place of another, or moves.
        """
        for x0, x1 in cells(f[0], t[0]):
            for y0, y1 in cells(f[1], t[1]):
                for z0, z1 in cells(f[2], t[2]):
                    pf, pt = (x0, y0, z0), (x1, y1, z1)
                    inner = set()
                    if x0 > f[0] + EPS: inner.add("west")
                    if x1 < t[0] - EPS: inner.add("east")
                    if y0 > f[1] + EPS: inner.add("down")
                    if y1 < t[1] - EPS: inner.add("up")
                    if z0 > f[2] + EPS: inner.add("north")
                    if z1 < t[2] - EPS: inner.add("south")
                    faces = {}
                    for face in FACES:
                        if face in skip or face in inner or (only is not None and face not in only):
                            continue
                        faces[face] = skin(face, pf, pt, (f, t))
                    if not faces:
                        continue
                    element = {"name": name, "from": pf, "to": pt, "faces": faces}
                    if model == "glow":
                        # what glows is drawn at full light while the furnace works: unshaded, by the face it is on
                        # (the renderer lights a face by the way it faces, whatever its model says: the word is
                        # for a chunk's lighting, and says what is meant)
                        element["shade_direction_override"] = "up"
                        where = self.where(pf, pt)
                        # a face's glow is left out with its bottom course's steelwork (BrickFurnaceRenderer.GLOW_COURSE):
                        # it must stand there, on the face, not at a corner
                        assert where == "top" or where.endswith("_0") and where[:-2] in GLOW_SIDES, f"{name} glows at {where}"
                        self.models["glow_" + next((s for s in GLOW_SIDES if where.startswith(s)), "top")].append(element)
                    elif tag is not None:
                        if tag == "opening":
                            element["shade_direction_override"] = "up"  # drawn at full light, as the glows are
                        self.models.setdefault(f"{self.where(pf, pt)}_{tag}", []).append(element)
                    else:
                        self.models[model or self.where(pf, pt)].append(element)

    def where(self, f, t):
        """Which model a piece goes in: the face or corner it stands at, at its course, or the roof."""
        cx, cy, cz = ((a + b) / 2 for a, b in zip(f, t))
        across = "left" if cx < 4 else "right" if cx > WIDE - 4 else ""
        out = "back" if cz < 4 else "front" if cz > WIDE - 4 else ""
        if not across and not out:
            return "top"
        course = max(0, min(int(cy // 16), self.height // 16 - 1))
        return f"{'_'.join(s for s in (out, across) if s)}_{course}"

    def write(self, g):
        for key, elements in self.models.items():
            data = {"parent": "minecraft:block/block", "textures": {**TEXTURES, "particle": TEXTURES["upright"]}}
            if elements:
                # written about its own middle, within the 16 pixels outside its block a model may reach, and moved back
                shift = []
                for axis in range(3):
                    lo = min(e["from"][axis] for e in elements)
                    hi = max(e["to"][axis] for e in elements)
                    assert hi - lo <= 48, (self.name, key, axis, lo, hi)
                    shift.append(math.floor((lo + hi) / 2 - 8))
                data["transform"] = {"translation": [num(s / 16) for s in shift]}
                data["elements"] = [{**e, "from": [num(a - s) for a, s in zip(e["from"], shift)],
                                     "to": [num(a - s) for a, s in zip(e["to"], shift)]} for e in elements]
                for e in data["elements"]:
                    assert all(-16 <= c <= 32 for c in e["from"] + e["to"]), (self.name, key, e)
            else:
                data["elements"] = []
            g.block_model(f"{FOLDER}/{self.name}_{key}", data)


# ---------------------------------------------------------------- what both furnaces have

def corners(work, height):
    """
    An angle up each corner, four pixels each way and one thick, a stud every eight pixels up both its faces: the two
    legs drawn as one, the side leg's face and the front leg's end making one face four wide.
    """
    for left in (True, False):
        for front in (True, False):
            x0 = -1 if left else WIDE - 3       # the leg on the front or back face: four across, the corner's pixel with it
            z0 = WIDE if front else -1
            sx0 = -1 if left else WIDE           # the leg on the side
            sz0 = WIDE - 3 if front else 0
            out_z = "south" if front else "north"
            out_x = "west" if left else "east"
            # the side face's pattern runs from its left as seen: on the west face north to south, on the east south to north
            leg_first = (out_x == "west") != front  # whether the front leg's end is the left of that face
            face_leg = {out_z: STUDDED, out_x: STUDDED if leg_first else STUDDED + 3}
            side_leg = {out_x: STUDDED + 1 if leg_first else STUDDED}
            back_x = "east" if left else "west"
            back_z = "north" if front else "south"
            work.add("corner angle", (x0, 0, z0), (x0 + 4, height, z0 + 1), upright(face_leg), skip=("down", back_z))
            work.add("corner angle", (sx0, 0, sz0), (sx0 + 1, height, sz0 + 3), upright(side_leg),
                     skip=("down", back_x, "south" if front else "north"))


def buckstay(work, x0, z0, x1, z1, top, out, against, roof, tag=None):
    """
    A buckstay standing against the brick: its face out from the furnace studded, its sides plain; any of it standing
    over the roof is open all round.
    """
    work.add("buckstay", (x0, 0, z0), (x1, min(top, roof), z1), upright({out: STUDDED}),
             skip=("down", against) + (("up",) if top > roof else ()), tag=tag)
    if top > roof:
        work.add("buckstay", (x0, roof, z0), (x1, top, z1), upright({out: STUDDED}), skip=("down",), tag=tag)


# the Coke Oven's sides with a Coke Pusher against one (dev.nooktech.steel.FurnacePorts): a door each side at the
# chamber's course, between two buckstays as the front's door is (the one middle buckstay of a plain side would stand
# through it), under a lintel; the far side's door lifted for a push (DOOR, moved by client.BrickFurnaceRenderer), the
# pusher's side's the ram's head (gen_models_ports.py); behind each, the chamber seen hot (OPENING) while it is open
DOORWAY_STAYS = (12, 32)
DOOR_LO, DOOR_HI = 17, 31  # the door plate's square, in the structure's pixels along the side and up it
LINTEL_Y = 32


def coke_side(work, left):
    """A Coke Oven's side: its middle buckstay (tag stay), or its doorway (doorway), door (door) and chamber (opening)."""
    out, against = ("west", "east") if left else ("east", "west")
    x0, x1 = (-STAY, 0) if left else (WIDE, WIDE + STAY)
    buckstay(work, x0, 22, x1, 26, 48, out, against, 48, tag="stay")
    for z in DOORWAY_STAYS:
        buckstay(work, x0, z, x1, z + 4, 48, out, against, 48, tag="doorway")
    px0, px1 = (-1, 0) if left else (WIDE, WIDE + 1)
    work.add("lintel", (px0, LINTEL_Y, 16), (px1, LINTEL_Y + 2, 32), lying("z", BAND, BAND_TOP), skip=(against, "north", "south"),
             tag="doorway")
    work.add("door", (px0, DOOR_LO, DOOR_LO), (px1, DOOR_HI, DOOR_HI), mix(solid("pusher", 1, 1), down=solid("pusher", 1, 14, turned=True)),
             skip=(against,), tag="door")
    # the chamber's glow, a hair off the brick, under where the door stands
    ox0, ox1 = (-0.02, -0.01) if left else (WIDE + 0.01, WIDE + 0.02)
    work.add("chamber", (ox0, DOOR_LO, DOOR_LO), (ox1, DOOR_HI, DOOR_HI), solid("opening"), only=(out,), tag="opening")


# ---------------------------------------------------------------- the Coke Oven

def coke_oven():
    work = Steelwork("coke_oven", 48)
    corners(work, 48)
    # its door between two buckstays, front and back alike, risen two pixels over the roof to take the tie rods; a
    # lintel over the door between them
    for x in (12, 32):
        buckstay(work, x, WIDE, x + 4, WIDE + STAY, 50, "south", "north", 48)
        buckstay(work, x, -STAY, x + 4, 0, 50, "north", "south", 48)
        # the tie rod across the roof between a front buckstay and its back one, a brass nut on each end
        work.add("tie rod", (x + 1.5, 48.5, 0), (x + 2.5, 49.5, WIDE), lying("z", IRON_RUN + 1), skip=("north", "south"))
        work.add("nut", (x + 1, 48, WIDE + STAY), (x + 3, 50, WIDE + STAY + 1), solid("brass", 0, 1), skip=("north",))
        work.add("nut", (x + 1, 48, -STAY - 1), (x + 3, 50, -STAY), solid("brass", 0, 1), skip=("south",))
    work.add("lintel", (16, 16, WIDE), (32, 18, WIDE + 1), lying("x", BAND, BAND_TOP), skip=("north", "east", "west"))
    # its back, where the ram goes in to push the coke out through the door: a cast door a pixel in from the buckstays
    # either side of it (furnace_pusher_door: its face the sheet's rows and columns 1..14, its edges its rim), under a
    # lintel as the front's - a bare wall of brick there read as the box of bricks it is built of
    work.add("lintel", (16, 16, -1), (32, 18, 0), lying("x", BAND, BAND_TOP), skip=("south", "east", "west"))
    work.add("pusher door", (17, 1, -1), (31, 15, 0), mix(solid("pusher", 1, 1), down=solid("pusher", 1, 14)), skip=("south",))
    # the middle of each side: a buckstay, or with a Coke Pusher against one side, a door each side
    coke_side(work, True)
    coke_side(work, False)
    # the charging lid on the roof's middle: a cast plate, its boss and a brass bail to lift it by - the boss and bail a
    # model of their own (top_lid), left out under a block set on the roof's middle (a hopper charging it swallowed them)
    # (the plate a hair inside the ten pixels of a pipe's collar set on the roof's middle: its edges lay in the collar's sides)
    work.models["top_lid"] = []
    work.add("charging lid", (19 + HAIR, 48, 19 + HAIR), (29 - HAIR, 49, 29 - HAIR), solid("parts", LID[0], LID[1], side_v=LID[1] + 4),
             skip=("down",))
    work.add("lid boss", (21, 49, 21), (27, 50, 27), solid("parts", BOSS[0], BOSS[1], side_v=BOSS[1] + 2), skip=("down",),
             model="top_lid")
    for x in (22, 25):
        work.add("bail", (x, 50, 23.5), (x + 1, 51, 24.5), solid("brass", 0, 2), skip=("down", "up"), model="top_lid")
    work.add("bail", (22, 51, 23.5), (26, 52, 24.5), solid("brass", 0, 1), model="top_lid")
    # the gas offtake at the back of the roof: a standpipe in a brass foot, its head open to the sky (the bleeder, where
    # it flares), and its gooseneck bent back over the edge to where the gas main would run, its flange blind - a boss
    # on its underside, as the lid's: no main is there, and an open bore looked up into showed the sky through the pipe
    work.add("standpipe foot", (5, 48, 5), (11, 49, 11), solid("brass", 0, 2), skip=("down",))
    work.add("standpipe", (6, 49, 6), (10, 66, 10), upright({d: IRON_PIPE for d in ("north", "east", "south", "west")}),
             skip=("down", "up"))
    work.add("standpipe band", (5.5, 61, 5.5), (10.5, 62, 10.5), solid("brass", 0, 2))
    work.add("standpipe head", (5, 66, 5), (11, 70, 11), mix(solid("cast"), up=solid("parts", *HEAD_BORE)))
    work.add("gooseneck", (6, 66, 2), (10, 70, 5), lying("z", IRON_RUN), skip=("south", "north"))
    work.add("gooseneck", (6, 60, -2), (10, 70, 2), upright({d: IRON_PIPE for d in ("north", "east", "south", "west")},
                                                            cap=(IRON_PIPE, 0)), skip=("down",))
    work.add("gooseneck flange", (5, 59, -3), (11, 60, 3), mix(solid("brass", 0, 2), down=solid("parts", *BOSS)))
    # while it bakes: the seam round its lid glows
    # (its top a half pixel round the lid's plate, the rest of it under the plate)
    work.add("lid seam", (18.5, 48, 18.5), (29.5, 48.5, 29.5), solid("glow", 5, 5), skip=("down",), model="glow")
    return work


# ---------------------------------------------------------------- the Blast Furnace

FLANGE_AT = (24,)  # where the bustle main's lengths are bolted together: mid-way between the tuyeres, an even 12 apart
# (at the block seams each stood a pixel off a tuyere's collar, two fittings side by side)
FRONT_FLANGE_AT = (36,)  # on the front, off its middle: over the tap hole it made a nose between the tuyeres' two sights
# above the hole's mouth, and the front read as a face (the review, 2026-10-31)
TUYERES_AT = (12, 36)  # a quarter in from each face's corners (at 8 and 40 two stood by each corner, the middles bare)
FRONT_TUYERES_AT = (6, 42)  # and on the front out by its corners, clear of the tap hole's column (16..32): see above


def bustle_main(work, y0, y1, deep):
    """
    The bustle main: a pale pipe round all four faces at the furnace's waist, its corners the front and back runs' ends,
    its top lit along its edge; each run in two lengths bolted together, a flange half a pixel proud of it all round the
    joint (fifty pixels of pipe with no joint read as white plastic conduit).
    """
    for z0, against in ((WIDE, "north"), (-deep, "south")):
        work.add("bustle main", (-deep, y0, z0), (WIDE + deep, y1, z0 + deep), lying("x", PALE_RUN, PALE_RUN), skip=(against,))
        z_lo, z_hi = (z0, z0 + deep + 0.5) if z0 > 0 else (z0 - 0.5, z0 + deep)
        for a in FRONT_FLANGE_AT if z0 > 0 else FLANGE_AT:
            work.add("bustle flange", (a - 1, y0 - 0.5, z_lo), (a + 1, y1 + 0.5, z_hi), flange("x"), skip=(against,))
    for x0, against in ((-deep, "east"), (WIDE, "west")):
        work.add("bustle main", (x0, y0, 0), (x0 + deep, y1, WIDE), lying("z", PALE_RUN, PALE_RUN), skip=(against, "north", "south"))
        x_lo, x_hi = (x0, x0 + deep + 0.5) if x0 > 0 else (x0 - 0.5, x0 + deep)
        for a in FLANGE_AT:
            work.add("bustle flange", (x_lo, y0 - 0.5, a - 1), (x_hi, y1 + 0.5, a + 1), flange("z"), skip=(against,))


def tuyere(work, along, face, main_y, deep):
    """
    A tuyere where the blast goes in: a brass collar on the bustle main, a pale downleg off it, and a steel stock into the
    brick at the hearth's top with a peep sight - a pixel of the fire seen through it while the furnace blows.
    """
    # worked out on the front face, then turned to {@code face}
    def place(f, t):
        (x0, y0, z0), (x1, y1, z1) = f, t   # x along the face, z out from it (0 at the brick)
        if face == "front":
            return (x0, y0, WIDE + z0), (x1, y1, WIDE + z1)
        if face == "back":
            return (WIDE - x1, y0, -z1), (WIDE - x0, y1, -z0)
        if face == "left":
            return (-z1, y0, x0), (-z0, y1, x1)
        return (WIDE + z0, y0, WIDE - x1), (WIDE + z1, y1, WIDE - x0)

    out = {"front": "south", "back": "north", "left": "west", "right": "east"}[face]
    against = {"south": "north", "north": "south", "west": "east", "east": "west"}[out]
    work.add("tuyere collar", *place((along - 2, main_y - 0.5, 0), (along + 2, main_y + 4.5, deep + 0.5)), solid("brass", 0, 0),
             skip=(against,))
    work.add("tuyere downleg", *place((along - 1, 14.5, 1), (along + 1, main_y, deep)),
             upright({d: PALE_PIPE for d in ("north", "east", "south", "west")}), skip=("up", "down", against))
    work.add("tuyere stock", *place((along - 1.5, 11.5, 0), (along + 1.5, 14.5, deep + 0.5)),
             mix(solid("run", 0, PLAIN_RUN), **{out: solid("parts", *PEEP)}), skip=(against,))
    # the sight lit: its glass's pixel, a hair out from the stock's face
    work.add("tuyere sight", *place((along - 0.5, 12.5, deep + 0.5), (along + 0.5, 13.5, deep + 0.55)),
             solid("glow", PEEP[0] + 1, PEEP[1] + 1), only=(out,), model="glow")


def frame(work, name, lo, hi, width, y0, y1, skin_x, skin_z, skip=(), outer=True):
    """
    A square frame round the throat lo..hi each way, {@code width} wide: its four sides, the long two along x; its
    outer faces left off where they stand against the shaft's walls ({@code outer} false).
    """
    against = () if outer else ("east", "west")
    work.add(name, (lo, y0, lo), (hi, y1, lo + width), skin_x, skip=skip + against + (() if outer else ("north",)))
    work.add(name, (lo, y0, hi - width), (hi, y1, hi), skin_x, skip=skip + against + (() if outer else ("south",)))
    work.add(name, (lo, y0, lo + width), (lo + width, y1, hi - width), skin_z,
             skip=skip + ("north", "south") + (() if outer else ("west",)))
    work.add(name, (hi - width, y0, lo + width), (hi, y1, hi - width), skin_z,
             skip=skip + ("north", "south") + (() if outer else ("east",)))


DOWNCOMER_FLANGES = (40, 56)  # its joints, in the courses' middles: at the seams they lay on the hoops behind it
CHARGE_TOP = 60  # the charge's top in the throat, four pixels under the brass ring's foot (64)


def blast_furnace():
    work = Steelwork("blast_furnace", 64)
    corners(work, 64)
    # hoops round the hearth's top (over the tap hole) and the stack, between the angles
    for y in (16, 32, 48):
        for z0, against in ((WIDE, "north"), (-1, "south")):
            work.add("hoop", (3, y, z0), (WIDE - 3, y + 2, z0 + 1), lying("x", BAND, BAND_TOP), skip=(against, "east", "west"))
        for x0, against in ((-1, "east"), (WIDE, "west")):
            work.add("hoop", (x0, y, 3), (x0 + 1, y + 2, WIDE - 3), lying("z", BAND, BAND_TOP), skip=(against, "north", "south"))
    # the hot blast: the bustle main round the waist, two tuyeres off it on each face
    bustle_main(work, 20, 24, 3)
    for face in ("front", "back", "left", "right"):
        for along in FRONT_TUYERES_AT if face == "front" else TUYERES_AT:
            tuyere(work, along, face, 20, 3)
    # the throat: a brass ring round it on the roof, a funnel stepping in, and the charge filling it to the funnel's foot,
    # CHARGE_TOP (furnace_charge's twelve by twelve): six across, under a second step, nine pixels down, it was hidden
    # from a roof's view and a running furnace showed an empty dark well (the review, 2026-10-29)
    frame(work, "throat ring", 14, 34, 2, 64, 65, solid("brass", 0, 2), solid("brass", 0, 2, turned=True), skip=("down",))
    frame(work, "throat funnel", 16, 32, 2, CHARGE_TOP, 64, lying("x", PLAIN_RUN, PLAIN_RUN + 1),
          lying("z", PLAIN_RUN, PLAIN_RUN + 1), skip=("down",), outer=False)
    work.add("charge", (18, CHARGE_TOP - 1, 18), (30, CHARGE_TOP, 30), solid("charge"), only=("up",))
    work.add("charge burning", (18, CHARGE_TOP, 18), (30, CHARGE_TOP + 0.05, 30), solid("charge_lit"), only=("up",), model="glow")
    # the uptakes off the top's back corners, in brass feet, a bleeder over each, joined by the crossover
    pale = {d: PALE_PIPE for d in ("north", "east", "south", "west")}
    for x in (4, 40):
        work.add("uptake foot", (x - 1, 64, 3), (x + 5, 65, 9), solid("brass", 0, 2), skip=("down",))
        work.add("uptake", (x, 65, 4), (x + 4, 74, 8), upright(pale), skip=("down", "up"))
        work.add("uptake collar", (x - 0.5, 68, 3.5), (x + 4.5, 69, 8.5), solid("brass", 0, 2))
        # bolted to the crossover: a flange round the uptake's head, under the crossover's belly
        work.add("uptake flange", (x - 0.5, 72, 3.5), (x + 4.5, 74, 8.5), flange("y"))
        work.add("bleeder", (x + 1, 78, 5), (x + 3, 82, 7), upright(pale), skip=("down", "up"))
        work.add("bleeder cap", (x + 0.5, 82, 4.5), (x + 3.5, 83, 7.5), solid("brass", 0, 1))
    work.add("crossover", (4, 74, 4), (44, 78, 8), lying("x", PALE_RUN, PALE_RUN))
    # the downcomer: off the crossover's middle, over the back edge and down the back to the bustle main, bolted at its
    # lengths' joints
    work.add("downcomer", (22, 74, 0), (26, 78, 4), lying("z", PALE_RUN, PALE_RUN), skip=("north", "south"))
    work.add("downcomer", (22, 64, -3), (26, 78, 0), upright(pale, cap=(PALE_PIPE, 0)), skip=("down",))
    work.add("downcomer", (22, 24, -3), (26, 64, 0), upright(pale), skip=("down", "up", "south"))
    for y in (24, 69):  # where it meets the bustle main, against the brick; and over the roof, clear of it
        work.add("downcomer collar", (21.5, y, -3.5), (26.5, y + 1.5, 0), solid("brass", 0, 1), skip=("south",) if y < 64 else ())
    for y in DOWNCOMER_FLANGES:
        work.add("downcomer flange", (21.5, y - 1, -3.5), (26.5, y + 1, 0), flange("y"), skip=("south",))
    return work


def main(g):
    folder = g.ASSETS / "models/block" / FOLDER
    if folder.exists():
        shutil.rmtree(folder)  # all of it written again here: a model no longer made does not linger
    for work in (coke_oven(), blast_furnace()):
        work.write(g)
    print("furnace steelwork models written")

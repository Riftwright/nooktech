"""The brick furnaces' ports (dev.nooktech.steel.FurnacePorts): the Coke Pusher, the Iron Tap and the Slag Notch -
blockstates, block models, item models and item definitions.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}. All drawn facing south and turned
by TURN_SOUTH, as the machines are.

- The Coke Pusher, set out from the middle of a Coke Oven's side at its chamber's course, its ram toward the oven: a
  black iron cylinder in brass bands on a cradle, the cradle on a beam bolted across the oven's two buckstays either side
  of its door (gen_models_furnace.py's doorway: their faces a hair under two pixels off the brick - its STAY -, four
  pixels out past the block's edges) and braced down them, a brass handwheel on its top to work its valve. The beam
  ends on the buckstays' faces. A brace stands where the fitting of a pipe set to pull on the brick beside it comes -
  two pixels deep, its band's face four pixels off the brick - so it keeps its two pixels off the brick, a back on it
  over the hair to the buckstay, and its own face is a hair inside the four (FurnaceSteelworkTests holds both). Its ram
  (coke_pusher_ram, moved by client.CokePusherRenderer) is a polished steel beam through the cylinder, its tail
  standing out behind, and its head is the oven's door on that side - the cast door plate the oven's other doors are,
  a pixel off the brick.
- The Iron Tap and the Slag Notch, each a firebrick (vanilla's nether bricks) with a cast plate on its face: the tap's
  iron, its hole plugged with clay, a long black iron runner under it to its lip eight pixels out; the notch's copper
  cooling ring round a small notch, a short narrow runner to its lip seven out (FurnaceOutletBlock.Kind's lips). Clear
  of the furnace's hoops, which cross the bottom two pixels of the course. While they run ({@code tapping}) a glow is put
  on by the multipart: the hole lit and the runner full - vanilla's still lava for the iron, its magma for the slag - at
  full light.
"""

from gen_models_furnace import HAIR, STAY

DIRS = ("north", "east", "south", "west", "up", "down")
# where the buckstays' faces are in the pusher's own pixels: the oven's brick is at its z 16
ON_STAYS = round(16 - STAY, 4)


def face(tex, uv, rotation=None, cull=None):
    out = {"texture": "#" + tex, "uv": [round(v, 4) for v in uv]}
    if rotation:
        out["rotation"] = rotation
    if cull:
        out["cullface"] = cull
    return out


def box(name, f, t, faces):
    return {"name": name, "from": list(f), "to": list(t), "faces": faces}


def plain(tex, f, t, skip=(), u0=0, v0=0):
    """A box in one material, each face the piece of {@code tex} as big as it is, from (u0, v0)."""
    dx, dy, dz = t[0] - f[0], t[1] - f[1], t[2] - f[2]
    size = {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}
    faces = {}
    for d in DIRS:
        if d in skip:
            continue
        w, h = size[d]
        w, h = min(w, 16 - u0), min(h, 16 - v0)
        faces[d] = face(tex, [u0, v0, u0 + w, v0 + h])
    return faces


# ---------------------------------------------------------------- the Coke Pusher

PUSHER_TEX = {
    "cyl": "nooktech:block/coke_pusher_cylinder", "iron": "nookworks:block/black_iron", "brass": "nookworks:block/brass_fitting",
    "rod": "nooktech:block/hobson_rod", "run": "nooktech:block/furnace_run", "upright": "nooktech:block/furnace_upright",
    "door": "nooktech:block/furnace_pusher_door",
}
# furnace_run's rows and furnace_upright's columns (tools/textures/gen_tec_furnace.py)
BAND, BAND_TOP, PLAIN_RUN = 0, 2, 12
STUDDED, PLAIN = 0, 4


def pusher_body():
    e = []
    # the cylinder: shaded round along its length (coke_pusher_cylinder's rows 0..9), its corners cut back a pixel so it
    # reads round, not as a box (square, it read as a black crate)
    e.append(box("cylinder", (3, 4, 1), (13, 12, 12), {
        "east": face("cyl", [0, 1, 11, 9]), "west": face("cyl", [0, 1, 11, 9]),
        "up": face("cyl", [0, 9, 11, 10], 90), "down": face("cyl", [0, 9, 11, 10], 90), "south": face("iron", [3, 4, 13, 12])}))
    e.append(box("cylinder", (4, 3, 1), (12, 13, 12), {
        "east": face("cyl", [0, 0, 11, 10]), "west": face("cyl", [0, 0, 11, 10]),
        "up": face("cyl", [0, 1, 11, 9], 90), "down": face("cyl", [0, 1, 11, 9], 90), "south": face("iron", [4, 3, 12, 13])}))
    e.append(box("cylinder cap", (2.5, 2.5, 0), (13.5, 13.5, 1), plain("iron", (2.5, 2.5, 0), (13.5, 13.5, 1), u0=2, v0=2)))
    for z in (3, 9):
        e.append(box("cylinder band", (2.5, 2.5, z), (13.5, 13.5, z + 1),
                     plain("brass", (2.5, 2.5, z), (13.5, 13.5, z + 1), skip=("north", "south"), u0=2, v0=2)))
    e.append(box("gland", (4, 4, 12), (12, 12, 13.5), plain("brass", (4, 4, 12), (12, 12, 13.5), skip=("north",), u0=4, v0=4)))
    # the cradle under it: two rails on saddles, out to the beam
    for x in (3.5, 10.5):
        e.append(box("cradle rail", (x, 0, 1), (x + 2, 3, 12), plain("iron", (x, 0, 1), (x + 2, 3, 12), skip=("south",))))
    for z in (1.5, 8.5):
        e.append(box("cradle saddle", (5.5, 1, z), (10.5, 3, z + 2), plain("iron", (5.5, 1, z), (10.5, 3, z + 2), skip=("east", "west"))))
    # the beam across the buckstays, its studded band out from the wall (furnace_run), cut at the block's edges so each
    # piece takes its own run of the band
    for x0, x1 in ((-4, 0), (0, 16), (16, 20)):
        w = x1 - x0
        u0 = x0 % 16
        e.append(box("beam", (x0, -1, 11), (x1, 1, ON_STAYS), {
            "north": face("run", [u0, BAND, u0 + w, BAND + 2]),
            "up": face("run", [u0, BAND_TOP, u0 + w, BAND_TOP + 2]), "down": face("run", [u0, BAND_TOP, u0 + w, BAND_TOP + 2]),
            **({"west": face("run", [0, PLAIN_RUN, 3, PLAIN_RUN + 2])} if x0 == -4 else {}),
            **({"east": face("run", [0, PLAIN_RUN, 3, PLAIN_RUN + 2])} if x1 == 20 else {})}))
    # braced down the buckstays: an angle bolted to each, under the beam's ends
    for x in (-4, 18):
        out = "west" if x < 0 else "east"
        e.append(box("brace", (x, -9, 12 + HAIR), (x + 2, -1, 14), {
            "north": face("upright", [STUDDED, 8, STUDDED + 2, 16]), "south": face("upright", [PLAIN, 8, PLAIN + 2, 16]),
            out: face("upright", [PLAIN, 8, PLAIN + 2, 16]),
            "east" if x < 0 else "west": face("upright", [PLAIN, 8, PLAIN + 2, 16]), "down": face("upright", [PLAIN, 0, PLAIN + 2, 2])}))
    # its valve's handwheel on a stem over the cylinder
    e.append(box("valve stem", (7.5, 13, 5.5), (8.5, 15, 6.5), plain("brass", (7.5, 13, 5.5), (8.5, 15, 6.5), skip=("down",))))
    for f, t in (((5, 15, 3), (11, 15.75, 4)), ((5, 15, 8), (11, 15.75, 9)), ((5, 15, 4), (6, 15.75, 8)), ((10, 15, 4), (11, 15.75, 8)),
                 ((7.5, 15, 4), (8.5, 15.5, 8)), ((6, 15, 5.5), (10, 15.5, 6.5))):
        e.append(box("handwheel", f, t, plain("brass", f, t, u0=1, v0=1)))
    return e


# the ram's beam stands this far out behind its cylinder at rest: at the end of its stroke (client.CokePusherRenderer's
# TRAVEL, twelve pixels) its crosshead comes up against the cylinder's cap, not into it
RAM_TAIL = -13.5


def pusher_ram():
    e = []
    # its head: the door plate, a pixel off the brick (furnace_pusher_door, as the oven's other doors)
    e.append(box("ram head", (1, 1, 15), (15, 15, 16), {
        "north": face("door", [1, 1, 15, 15]), "south": face("door", [1, 1, 15, 15]),
        "east": face("door", [0, 1, 1, 15]), "west": face("door", [0, 1, 1, 15]),
        "up": face("door", [1, 0, 15, 1]), "down": face("door", [1, 15, 15, 16])}))
    # its beam, dark steel lit along its top (furnace_run's plain rows), through the cylinder and out behind it, cut at the
    # block's edge; at its tail a brass crosshead (in polished steel, a bare bar out of the cylinder read as a stand-in)
    for z0, z1 in ((RAM_TAIL, 0), (0, 15)):
        n = z1 - z0
        run = face("run", [0, PLAIN_RUN, n, PLAIN_RUN + 4])
        e.append(box("ram beam", (6, 6, z0), (10, 10, z1), {
            "east": run, "west": run, "up": face("run", [0, PLAIN_RUN, n, PLAIN_RUN + 4], 90),
            "down": face("run", [0, PLAIN_RUN + 3, n, PLAIN_RUN + 4], 90)}))
    e.append(box("crosshead", (5, 5, RAM_TAIL - 1), (11, 11, RAM_TAIL + 1.5),
                 plain("brass", (5, 5, RAM_TAIL - 1), (11, 11, RAM_TAIL + 1.5), u0=5, v0=5)))
    return e


def coke_pusher(g):
    ns = g.NS
    tex = {**PUSHER_TEX, "particle": PUSHER_TEX["iron"]}
    g.block_model("coke_pusher", {"parent": "minecraft:block/block", "textures": tex, "elements": pusher_body()})
    g.block_model("coke_pusher_ram", {"parent": "minecraft:block/block", "textures": tex, "elements": pusher_ram()})
    g.blockstate("coke_pusher", {"variants": {f"facing={f}": {"model": f"{ns}:block/coke_pusher", **turn} for f, turn in g.TURN_SOUTH.items()}})
    g.block_model("coke_pusher_item", {"parent": "minecraft:block/block", "textures": tex, "elements": pusher_body() + pusher_ram()})
    # its item a size down and drawn back to the slot's middle: its ram's tail stands out over a block behind it, its
    # beam under, and at a machine's size the tail ran out of the slot
    g.write(g.ASSETS / "models/item/coke_pusher.json", {"parent": f"{ns}:block/coke_pusher_item", "display": {
        **g.FRONT_DISPLAY,
        "gui": {"rotation": [30, 45, 0], "translation": [1.5, 1.5, 0], "scale": [0.42, 0.42, 0.42]},
        "firstperson_righthand": {"rotation": [0, 315, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.36, 0.36, 0.36]}}})
    g.item("coke_pusher", f"{ns}:item/coke_pusher")


# ---------------------------------------------------------------- the Iron Tap and the Slag Notch

def brick():
    return box("brick", (0, 0, 0), (16, 16, 16), {d: face("brick", [0, 0, 16, 16], cull=d) for d in DIRS})


def plate(f, t):
    """A cast plate on the face, a pixel proud: its face the sheet's piece where it stands, its edges its rim."""
    (x0, y0, _), (x1, y1, _) = f, t
    v0, v1 = 16 - y1, 16 - y0
    return box("plate", f, t, {
        "south": face("plate", [x0, v0, x1, v1]), "east": face("plate", [x1 - 1, v0, x1, v1]), "west": face("plate", [x0, v0, x0 + 1, v1]),
        "up": face("plate", [x0, v0, x1, v0 + 1]), "down": face("plate", [x0, v1 - 1, x1, v1])})


def runner(floor_x, wall, y0, floor_top, wall_top, z1):
    """A runner out from the face: its floor, open at the end; a wall either side."""
    x0, x1 = floor_x
    e = [box("runner floor", (x0, y0, 16), (x1, floor_top, z1), plain("iron", (x0, y0, 16), (x1, floor_top, z1), skip=("north",)))]
    for wx0, wx1 in ((x0 - wall, x0), (x1, x1 + wall)):
        e.append(box("runner wall", (wx0, y0, 16), (wx1, wall_top, z1), plain("iron", (wx0, y0, 16), (wx1, wall_top, z1), skip=("north",))))
    return e


def iron_tap():
    return [brick(), plate((3, 3, 16), (13, 14, 17)), *runner((6, 10), 1, 4, 5, 7, 24),
            box("runner bracket", (7, 2, 17), (9, 4, 21), plain("iron", (7, 2, 17), (9, 4, 21), skip=("north", "up")))]


def iron_tap_run():
    return [box("hole lit", (6, 5, 17.01), (10, 8, 17.01), {"south": face("hole", [6, 8, 10, 11])}),
            box("iron running", (6, 5, 16.5), (10, 5.6, 24), {"up": face("molten", [6, 0, 10, 7.5])})]


def slag_notch():
    return [brick(), plate((4, 6, 16), (12, 14, 17)), *runner((7, 9), 1, 6, 7, 9, 23)]


def slag_notch_run():
    return [box("notch lit", (7, 9, 17.01), (9, 12, 17.01), {"south": face("hole", [7, 5, 9, 8])}),
            box("slag running", (7, 7, 16.5), (9, 7.5, 23), {"up": face("molten", [7, 0, 9, 6.5])})]


def outlet(g, name, body, run, molten):
    ns = g.NS
    tex = {"brick": "minecraft:block/nether_bricks", "plate": f"{ns}:block/{name}_plate", "iron": "nookworks:block/black_iron",
           "particle": "minecraft:block/nether_bricks"}
    g.block_model(name, {"parent": "minecraft:block/block", "textures": tex, "elements": body})
    lit = {"hole": f"{ns}:block/{name}_hole_lit", "molten": molten, "particle": molten}
    elements = [{**e, "light_emission": 15, "shade_direction_override": "up"} for e in run]
    g.block_model(f"{name}_run", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": lit, "elements": elements})
    parts = []
    for facing, turn in g.TURN_SOUTH.items():
        parts.append({"when": {"facing": facing}, "apply": {"model": f"{ns}:block/{name}", **turn}})
        parts.append({"when": {"facing": facing, "tapping": "true"}, "apply": {"model": f"{ns}:block/{name}_run", **turn}})
    g.blockstate(name, {"multipart": parts})
    g.front_item(name, f"{ns}:block/{name}")


def main(g):
    coke_pusher(g)
    outlet(g, "iron_tap", iron_tap(), iron_tap_run(), "minecraft:block/lava_still")
    outlet(g, "slag_notch", slag_notch(), slag_notch_run(), "minecraft:block/magma")

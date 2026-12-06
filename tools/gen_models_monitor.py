"""The Monitor's blockstates, block models, item models and item definitions.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}: its helpers and folders are used
through it, so what is written here is written as its own is.

A Monitor Screen panel is drawn facing north, hung on the wall to its south: a pixel deep, its face the matte white
screen, its back painted steel; and on each side another panel does not continue, a strip of the slim dark frame, a
pixel wide and two deep (standing a pixel proud of the screen). Its sides, back and the strips' share textures and
take their UVs from where they stand, so where a strip and the panel meet in one plane they show the same pixels. The
controller is a small, wide dark box against the same wall, standing three pixels over the top of its block - over the
lower edge of the screen above - its power lamp two glowing pixels on its face.
"""

SIDES = ("up", "down", "left", "right")
# each frame strip, facing north: left and right as one looking at the screen sees them (east is the left)
STRIPS = {
    "up": ([0, 15, 14], [16, 16, 16]),
    "down": ([0, 0, 14], [16, 1, 16]),
    "left": ([15, 0, 14], [16, 16, 16]),
    "right": ([0, 0, 14], [1, 16, 16]),
}
# the controller's box, facing north: twelve wide from a pixel in from the screen's right edge, eight high from five
# pixels under the top of its block, four deep from the wall
BOX = ([1, 11, 12], [13, 19, 16])
# a cable joined to the controller (MonitorControllerBlock.Plug) is drawn on into its block in its own look, from the face
# to a junction box of the controller's dark steel, six pixels square on the cables' line (the block's middle): the box
# stands against the wall above the middle, so the hub is led to it - a spine from the hub back to the wall, a drop under
# the box against the wall (whose back meets a cable behind). Each joined side has its own face of the hub, so a Storage
# and an Energy Cable at once, on any two sides, never meet. Drawn toward the north and turned to the side:
# - a Storage Cable (whose side toward the controller is a run, no flange: StorageReader#socketed): its braided run, four
#   across, on from the face into a brass collar of its plug's, five across, against the hub's face;
# - Nookworks' Energy Cable: its copper flange at the face, against the cable's own (as two of its cables meet), its run,
#   four across, and a second flange against the hub's face, as the Utility Pole's feed is plugged in at both ends.
PORT_DROP = ([5, 5, 12], [11, 11, 16])
PORT_SPINE = ([5, 5, 5], [11, 11, 12])
HUB_FACE = 5
WORLD_SIDES = ("north", "east", "south", "west", "up", "down")
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}
ITEM_DISPLAY = {
    "gui": {"rotation": [25, 205, 0], "translation": [0, 0, 0], "scale": [0.68, 0.68, 0.68]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    # held face to the player, as vanilla holds its north-fronted blocks (orientable_with_bottom): block/block's turn
    # showed the back edge on; the left hand left to mirror the right, which it does only within one model
    "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0, 1, 0], "scale": [0.4, 0.4, 0.4]},
}


def every_face(texture, south_texture="#back", cull_south=True):
    faces = {d: {"texture": texture} for d in ("north", "east", "west", "up", "down")}
    faces["south"] = {"texture": south_texture}
    if cull_south:
        faces["south"]["cullface"] = "south"
    return faces


def screen_textures(g):
    ns = g.NS
    return {"screen": f"{ns}:block/monitor_screen", "frame": f"{ns}:block/monitor_screen_frame",
            "back": f"{ns}:block/monitor_screen_back", "particle": f"{ns}:block/monitor_screen"}


def panel_element(z0=15, z1=16):
    faces = every_face("#frame")
    faces["north"] = {"texture": "#screen"}
    return {"from": [0, 0, z0], "to": [16, 16, z1], "name": "panel", "faces": faces}


def strip_element(side, dz=0):
    frm, to = STRIPS[side]
    return {"from": [frm[0], frm[1], frm[2] + dz], "to": [to[0], to[1], to[2] + dz], "name": f"frame_{side}",
            "faces": every_face("#frame", cull_south=dz == 0)}


def monitor_screen(g):
    textures = screen_textures(g)
    g.block_model("monitor_screen", {"parent": "minecraft:block/block", "textures": textures, "elements": [panel_element()]})
    for side in SIDES:
        g.block_model(f"monitor_screen_frame_{side}", {"parent": "minecraft:block/block", "textures": textures,
                                                       "elements": [strip_element(side)]})
    parts = []
    for facing, turn in g.TURN_NORTH.items():
        if facing in ("up", "down"):
            continue
        parts.append({"when": {"facing": facing}, "apply": {"model": f"{g.NS}:block/monitor_screen", **turn}})
        for side in SIDES:
            parts.append({"when": {"facing": facing, side: "false"}, "apply": {"model": f"{g.NS}:block/monitor_screen_frame_{side}", **turn}})
    g.blockstate("monitor_screen", {"multipart": parts})
    # the item: a lone panel, framed all round, in the middle of its block, a picture on its face (gen_tec_monitor's
    # screen_item: a blank white panel read as a sign or a canvas); set down, the screen is plain white
    panel = panel_element(7.5, 8.5)
    panel["faces"]["north"] = {"texture": "#picture"}
    elements = [panel] + [strip_element(side, -7.5) for side in SIDES]
    g.write(g.ASSETS / "models/item/monitor_screen.json", {"parent": "minecraft:block/block",
                                                          "textures": {**textures, "picture": f"{g.NS}:block/monitor_screen_item"},
                                                          "elements": elements, "display": ITEM_DISPLAY})
    g.item("monitor_screen", f"{g.NS}:item/monitor_screen")


def box_element(frm, to, cull_south=True):
    south = {"texture": "#side", "uv": [2, 4, 14, 12]}
    if cull_south:
        south["cullface"] = "south"
    return {"from": frm, "to": to, "name": "box", "faces": {
        "north": {"texture": "#front", "uv": [2, 4, 14, 12]},
        "east": {"texture": "#side", "uv": [0, 4, 4, 12]},
        "west": {"texture": "#side", "uv": [12, 4, 16, 12]},
        "up": {"texture": "#side", "uv": [2, 0, 14, 4]},
        "down": {"texture": "#side", "uv": [2, 12, 14, 16]},
        "south": south}}


def port_element(frm, to):
    """A piece of the cable socket: the box's dark steel all round, its UVs taken from where it stands."""
    (x0, y0, z0), (x1, y1, z1) = frm, to
    side = lambda u0, v0, u1, v1: {"texture": "#side", "uv": [u0, v0, u1, v1]}
    return {"from": list(frm), "to": list(to), "name": "socket", "faces": {
        "north": side(16 - x1, 16 - y1, 16 - x0, 16 - y0) | ({"cullface": "north"} if z0 == 0 else {}),
        "south": side(x0, 16 - y1, x1, 16 - y0) | ({"cullface": "south"} if z1 == 16 else {}),
        "east": side(16 - z1, 16 - y1, 16 - z0, 16 - y0), "west": side(z0, 16 - y1, z1, 16 - y0),
        "up": side(x0, z0, x1, z1), "down": side(x0, 16 - z1, x1, 16 - z0)}}


def storage_run(g):
    """A Storage Cable carried on from the north face to the hub: its run, and its plug's brass collar at the hub."""
    ns = g.NS
    run = {"texture": "#run"}
    lip = {"texture": "#plug", "uv": [5.5, 0, 10.5, 1.5]}
    g.block_model("monitor_controller_storage_run", {"parent": "minecraft:block/block", "textures": {
        "run": f"{ns}:block/storage_cable", "plug": f"{ns}:block/storage_cable_plug", "particle": f"{ns}:block/storage_cable"}, "elements": [
        {"from": [6, 6, 0], "to": [10, 10, HUB_FACE - 1.5], "name": "run", "faces": {d: dict(run) for d in ("east", "west", "up", "down")}},
        {"from": [5.5, 5.5, HUB_FACE - 1.5], "to": [10.5, 10.5, HUB_FACE], "name": "collar", "faces": {
            "north": {"texture": "#plug", "uv": [5.5, 5.5, 10.5, 10.5]},
            "east": {**lip, "rotation": 90}, "west": {**lip, "rotation": 90}, "up": dict(lip), "down": dict(lip)}}]})


def energy_run(g):
    """
    Nookworks' Energy Cable carried on from the north face to the hub: its copper flange at the face (against the cable's
    own), its run, and a flange against the hub - all of Nookworks' energy cable texture, its UVs as its own side model
    (energy_cable_side) takes them, so it reads as that cable plugged in.
    """
    run = {"texture": "#cable", "uv": [1, 2, 4, 6]}
    run_top = {"texture": "#cable", "uv": [2, 1, 6, 4]}

    def flange(z0, z1, cull):
        face = {"texture": "#cable", "uv": [9, 9, 14, 14]}
        edge = {"texture": "#cable", "uv": [9, 9, 10, 14]}
        rim = {"texture": "#cable", "uv": [9, 9, 14, 10]}
        return {"from": [5.5, 5.5, z0], "to": [10.5, 10.5, z1], "name": "flange", "faces": {
            "north": {**face, **({"cullface": "north"} if cull else {})}, "south": dict(face),
            "east": dict(edge), "west": dict(edge), "up": dict(rim), "down": dict(rim)}}

    g.block_model("monitor_controller_energy_run", {"parent": "minecraft:block/block", "textures": {
        "cable": "nookworks:block/energy_cable", "particle": "nookworks:block/energy_cable"}, "elements": [
        flange(0, 1, True),
        {"from": [6, 6, 1], "to": [10, 10, HUB_FACE - 1], "name": "cable", "faces": {"east": run, "west": run, "up": run_top, "down": run_top}},
        flange(HUB_FACE - 1, HUB_FACE, False),
    ]})


def audio_run(g):
    """An Audio Cable carried on from the north face to the hub: its thin run, and a copper jack against the hub."""
    ns = g.NS
    edge = {"texture": "#plug", "uv": [6, 0, 10, 1]}
    g.block_model("monitor_controller_audio_run", {"parent": "minecraft:block/block", "textures": {
        "run": f"{ns}:block/audio_cable", "plug": f"{ns}:block/audio_cable_plug", "particle": f"{ns}:block/audio_cable"}, "elements": [
        {"from": [7, 7, 0], "to": [9, 9, HUB_FACE - 1], "name": "run", "faces": {d: {"texture": "#run"} for d in ("east", "west", "up", "down")}},
        {"from": [6, 6, HUB_FACE - 1], "to": [10, 10, HUB_FACE], "name": "jack", "faces": {
            "north": {"texture": "#plug", "uv": [6, 6, 10, 10]},
            "east": {**edge, "rotation": 90}, "west": {**edge, "rotation": 90}, "up": dict(edge), "down": dict(edge)}}]})


AUDIO_SIDES = ("north", "east", "south", "west", "up", "down")


def audio_cable(g):
    """
    The Audio Cable, drawn as the Storage Cable is and half as thick: a plain run where it goes straight on, a junction
    only where it turns, branches or ends, and a copper jack against each jukebox or note block. Each run and jack is
    drawn once, toward the north, and turned for each side. Its item is a flat picture of a coil (gen_tec_monitor).
    """
    ns = g.NS
    run = f"{ns}:block/audio_cable"
    textures = {"run": run, "particle": run}
    g.block_model("audio_cable_arm", {"parent": "minecraft:block/block", "textures": textures, "elements": [
        {"from": [7, 7, 0], "to": [9, 9, 6], "name": "run",
         "faces": {d: {"texture": "#run"} for d in ("east", "west", "up", "down")}}]})
    g.block_model("audio_cable_straight", {"parent": "minecraft:block/block", "textures": textures, "elements": [
        {"from": [7, 7, 6], "to": [9, 9, 10], "name": "run",
         "faces": {"east": {"texture": "#run", "uv": [0, 7, 4, 9]}, "west": {"texture": "#run", "uv": [0, 7, 4, 9]},
                   "up": {"texture": "#run", "uv": [7, 0, 9, 4]}, "down": {"texture": "#run", "uv": [7, 0, 9, 4]}}}]})
    g.block_model("audio_cable_core", {"parent": "minecraft:block/block",
                                       "textures": {"core": f"{ns}:block/audio_cable_core", "particle": run}, "elements": [
        {"from": [6, 6, 6], "to": [10, 10, 10], "name": "junction", "faces": {d: {"texture": "#core"} for d in AUDIO_SIDES}}]})
    edge = {"texture": "#plug", "uv": [5, 0, 11, 1]}
    g.block_model("audio_cable_plug", {"parent": "minecraft:block/block",
                                       "textures": {"plug": f"{ns}:block/audio_cable_plug", "particle": run}, "elements": [
        {"from": [5, 5, 0], "to": [11, 11, 1], "name": "jack", "faces": {
            "north": {"texture": "#plug", "cullface": "north"}, "south": {"texture": "#plug"},
            "east": {**edge, "rotation": 90}, "west": {**edge, "rotation": 90}, "up": dict(edge), "down": dict(edge)}}]})
    joined, loose = "cable|plug", "none"
    parts = []
    for a, b, turn in (("north", "south", {}), ("east", "west", {"y": 90}), ("up", "down", {"x": 90})):
        when = {side: (joined if side in (a, b) else loose) for side in AUDIO_SIDES}
        parts.append({"when": when, "apply": {"model": f"{ns}:block/audio_cable_straight", **turn}})
    box = []
    for i, a in enumerate(AUDIO_SIDES):
        for b in AUDIO_SIDES[i + 1:]:
            if OPPOSITE[a] != b:
                box.append({a: joined, b: joined})
    for side in AUDIO_SIDES:
        box.append({other: (joined if other == side else loose) for other in AUDIO_SIDES})
    box.append({side: loose for side in AUDIO_SIDES})
    parts.append({"when": {"OR": box}, "apply": {"model": f"{ns}:block/audio_cable_core"}})
    for side in AUDIO_SIDES:
        turn = g.TURN_NORTH[side]
        parts.append({"when": {side: joined}, "apply": {"model": f"{ns}:block/audio_cable_arm", **turn}})
        parts.append({"when": {side: "plug"}, "apply": {"model": f"{ns}:block/audio_cable_plug", **turn}})
    g.blockstate("audio_cable", {"multipart": parts})
    g.flat_item("audio_cable")


def monitor_controller(g):
    ns = g.NS
    textures = {"front": f"{ns}:block/monitor_controller_front", "side": f"{ns}:block/monitor_controller_side",
                "particle": f"{ns}:block/monitor_controller_side"}
    g.block_model("monitor_controller", {"parent": "minecraft:block/block", "textures": textures, "elements": [box_element(*BOX)]})
    # the power lamp, lit: both its pixels (columns 11 and 12, row 5 of the face's tile; on the north face x 2..4 is
    # columns 12..11) glowing just off the face, as Nookworks' status lamps glow off theirs
    g.block_model("monitor_controller_lamp", {"parent": "minecraft:block/block",
                                              "textures": {"lamp": g.LAMP_TEXTURE, "particle": f"{ns}:block/monitor_controller_side"},
                                              "elements": [{"from": [2, 17, 11.95], "to": [4, 18, 11.95], "name": "lamp", "light_emission": 15,
                                                            "shade_direction_override": "up",
                                                            "faces": {"north": {"texture": "#lamp", "uv": [0, 0, 2, 1]}}}]})
    for name, box in (("drop", PORT_DROP), ("spine", PORT_SPINE)):
        g.block_model(f"monitor_controller_port_{name}", {"parent": "minecraft:block/block", "textures": textures,
                                                         "elements": [port_element(*box)]})
    storage_run(g)
    energy_run(g)
    audio_run(g)
    joined = "true|energy|audio"
    parts = []
    for facing, turn in g.TURN_NORTH.items():
        if facing in ("up", "down"):
            continue
        parts.append({"when": {"facing": facing}, "apply": {"model": f"{ns}:block/monitor_controller", **turn}})
        parts.append({"when": {"facing": facing, "running": "true"}, "apply": {"model": f"{ns}:block/monitor_controller_lamp", **turn}})
        # the drop under the box for any cable joined; the hub and spine for any but one behind (it meets the drop's back)
        behind = OPPOSITE[facing]
        parts.append({"when": {"AND": [{"facing": facing}, {"OR": [{side: joined} for side in WORLD_SIDES]}]},
                      "apply": {"model": f"{ns}:block/monitor_controller_port_drop", **turn}})
        parts.append({"when": {"AND": [{"facing": facing}, {"OR": [{side: joined} for side in WORLD_SIDES if side != behind]}]},
                      "apply": {"model": f"{ns}:block/monitor_controller_port_spine", **turn}})
    for side in WORLD_SIDES:
        # each kind's run to every joined face but the wall's: a cable behind meets the drop's back, flush with the face
        # (a run drawn there would lie inside the drop, its flange in the drop's back plane)
        not_behind = {"OR": [{"facing": facing} for facing in ("north", "east", "south", "west") if OPPOSITE[facing] != side]}
        for value, model in (("true", "storage_run"), ("energy", "energy_run"), ("audio", "audio_run")):
            parts.append({"when": {"AND": [{side: value}, not_behind]},
                          "apply": {"model": f"{ns}:block/monitor_controller_{model}", **g.TURN_NORTH[side]}})
    g.blockstate("monitor_controller", {"multipart": parts})
    # the item: the box in the middle of its block, a size up - in the inventory, and in an item frame (at the panel's
    # half size it filled a quarter of the frame, a speck beside the things framed by it); held, lifted into view as the
    # other logistics items are (at the panel's height, half the box, half as tall as a panel, was under the screen's edge)
    display = {**ITEM_DISPLAY, "gui": {"rotation": [25, 205, 0], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
               "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
               "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0, 3, 0], "scale": [0.45, 0.45, 0.45]}}
    g.write(g.ASSETS / "models/item/monitor_controller.json", {"parent": "minecraft:block/block", "textures": textures,
                                                              "elements": [box_element([2, 4, 6], [14, 12, 10], False)], "display": display})
    g.item("monitor_controller", f"{ns}:item/monitor_controller")


def main(g):
    monitor_screen(g)
    monitor_controller(g)
    audio_cable(g)
    print("monitor models written")

"""The storage network's blockstates, models and items (the Storage Terminal and Storage Cable), run by gen_models.py's
main() with that module.

The terminal is the add-on's machine cabinet (gen_models' machine), its screen glowing over its front while it has power
(its lamp's running state), and its item showing that screen lit. The cable is drawn as Nookworks' pipes are: a plain run where it goes straight on, a junction
box only where it turns, branches or ends - a box at every block made a run a striped rod - and a flanged plug against
each container or terminal it joins. Each run and plug is drawn once, toward the north, and turned for each side.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_storage as s; s.main(g)"
"""
import json

SIDES = ("north", "east", "south", "west", "up", "down")
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}
JOINED = "cable|plug"
LOOSE = "none|cut"


def terminal(g):
    ns = g.NS
    # its back a dark steel flange round the bore, not the sides' brass socket ring (with the side's beside it, a pair of
    # goggles from a back corner); a plug meets it there all the same
    g.machine("storage_terminal", "storage_terminal_front", "storage_terminal_side", "storage_terminal_top", back="storage_terminal_back")
    g.gauge_glow("storage_terminal_screen", f"{ns}:block/storage_terminal_screen", 6, 13)
    path = g.ASSETS / "blockstates" / "storage_terminal.json"
    states = json.loads(path.read_text(encoding="utf-8"))
    for facing, turn in g.TURN_SOUTH.items():
        states["multipart"].append({"when": {"facing": facing, "running": "true"},
                                    "apply": {"model": f"{ns}:block/storage_terminal_screen", **turn}})
    g.blockstate("storage_terminal", states)
    # its item the block with its screen lit (gen_tec_storage's storage_terminal_front_item), as the Power Meter's item
    # shows a reading: no renderer lights an item's overlay, and the dark glass on the icon's shaded face read as a dead
    # screen beside the bright side ring
    g.block_model("storage_terminal_item", {"parent": f"{ns}:block/storage_terminal",
                                            "textures": {"south": f"{ns}:block/storage_terminal_front_item"}})
    g.front_item("storage_terminal", f"{ns}:block/storage_terminal_item")


STORAGE_CABLE_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0.8, 1.4, 0], "scale": [0.75, 0.75, 0.75]},
    # in a frame the plug turned to the room about 40 degrees, its lead running up across the board behind it: the
    # socket's brass rim a rectangle head-on and from the side the frames are seen from, the lead three quarters of its
    # length (laid near the board, the face went edge-on and the item read as a scraper; tipped further, a plug on a
    # stub), the whole on the board's middle and lifted a pixel so the lead's cut end is not sliced into a wedge by it
    "fixed": {"rotation": [5, 55, -45], "translation": [-1.56, 1.03, -2], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [10, 100, 0], "translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
}


def cable_plug(g, name, plug, run, sink):
    """
    A plug: its flange against the north face, its collar round the run behind it - or, sunk that many pixels past the
    face, its flange against what stands back from it there, its collar lengthened by as much to meet the run.
    """
    # the flange's and collar's edges all from the plug's one brass strip, so it reads as brass whichever of its six ways
    # it is turned (edges drawn lit and shaded for a plug at a side showed, turned up under a barrel, as a dark smear);
    # a lengthened collar takes as many rows of it, one to a pixel, its lit line at the flange as the flange's own is
    edge = {"texture": "#plug", "uv": [3, 0, 13, 1.5]}
    lip = {"texture": "#plug", "uv": [5, 0, 11, 1 + sink]}
    # culled only when it stands at the face: sunk, it is out in the next block's space, never hidden by it
    face = {"texture": "#plug", "cullface": "north"} if sink == 0 else {"texture": "#plug"}
    g.block_model(name, {"parent": "minecraft:block/block", "textures": {"plug": plug, "particle": run}, "elements": [
        {"from": [3, 3, -sink], "to": [13, 13, 1.5 - sink], "name": "flange", "faces": {
            "north": face, "south": {"texture": "#plug"},
            "east": {**edge, "rotation": 90}, "west": {**edge, "rotation": 90}, "up": dict(edge), "down": dict(edge)}},
        {"from": [5, 5, 1.5 - sink], "to": [11, 11, 2.5], "name": "collar", "faces": {
            "south": {"texture": "#plug", "uv": [5, 5, 11, 11]}, "east": {**lip, "rotation": 90}, "west": {**lip, "rotation": 90},
            "up": dict(lip), "down": dict(lip)}}]})


def cable(g):
    ns = g.NS
    run = f"{ns}:block/storage_cable"
    textures = {"run": run, "particle": run}
    # a run from the north face to the middle; the straight piece through the middle; the junction box; the flange
    g.block_model("storage_cable_arm", {"parent": "minecraft:block/block", "textures": textures, "elements": [
        {"from": [6, 6, 0], "to": [10, 10, 6], "name": "run",
         "faces": {d: {"texture": "#run"} for d in ("east", "west", "up", "down")}}]})
    g.block_model("storage_cable_straight", {"parent": "minecraft:block/block", "textures": textures, "elements": [
        {"from": [6, 6, 6], "to": [10, 10, 10], "name": "run",
         "faces": {"east": {"texture": "#run", "uv": [0, 6, 4, 10]}, "west": {"texture": "#run", "uv": [0, 6, 4, 10]},
                   "up": {"texture": "#run", "uv": [6, 0, 10, 4]}, "down": {"texture": "#run", "uv": [6, 0, 10, 4]}}}]})
    g.block_model("storage_cable_core", {"parent": "minecraft:block/block",
                                         "textures": {"core": f"{ns}:block/storage_cable_core", "particle": run}, "elements": [
        {"from": [5, 5, 5], "to": [11, 11, 11], "name": "junction box", "faces": {d: {"texture": "#core"} for d in SIDES}}]})
    plug = f"{ns}:block/storage_cable_plug"
    cable_plug(g, "storage_cable_plug", plug, run, 0)
    # the same plug sunk past the face, for a chest, whose sides stand a pixel back from its block and its lid two
    # (client.storage.StorageCablePlugModel draws them in place of the plug there: at the block's face it hung off the
    # chest on a stalk)
    cable_plug(g, "storage_cable_plug_deep", plug, run, 1)
    cable_plug(g, "storage_cable_plug_deeper", plug, run, 2)

    # a plug side is drawn as a cable side is, but for the plug itself: client.storage.StorageCablePlugModel draws a side
    # sunk into a chest from the state with that side a cable, its sunk plug added
    parts = []
    # straight through: a plain run, turned to its axis
    for a, b, turn in (("north", "south", {}), ("east", "west", {"y": 90}), ("up", "down", {"x": 90})):
        when = {side: (JOINED if side in (a, b) else LOOSE) for side in SIDES}
        parts.append({"when": when, "apply": {"model": f"{ns}:block/storage_cable_straight", **turn}})
    # anywhere else - an end, a lone cable, a turn, a branch - the junction box
    box = []
    for i, a in enumerate(SIDES):
        for b in SIDES[i + 1:]:
            if OPPOSITE[a] != b:
                box.append({a: JOINED, b: JOINED})
    for side in SIDES:
        box.append({other: (JOINED if other == side else LOOSE) for other in SIDES})
    box.append({side: LOOSE for side in SIDES})
    parts.append({"when": {"OR": box}, "apply": {"model": f"{ns}:block/storage_cable_core"}})
    for side in SIDES:
        turn = g.TURN_NORTH[side]
        parts.append({"when": {side: JOINED}, "apply": {"model": f"{ns}:block/storage_cable_arm", **turn}})
        parts.append({"when": {side: "plug"}, "apply": {"model": f"{ns}:block/storage_cable_plug", **turn}})
    g.blockstate("storage_cable", {"multipart": parts})

    # its item: a plug on its lead - one braided run across, its cut end to the west, into the plug's collar and flange
    # at the east, as a cable set against a container ends (a junction box in its middle, with a stub each side,
    # read as a box with a picture frame, never a cable)
    rim = lambda u0, u1, depth: {"texture": "#plug", "uv": [u0, 0, u1, depth], "rotation": 90}
    elements = [
        {"from": [0, 6, 6], "to": [13.5, 10, 10], "name": "run",
         "faces": {**{d: {"texture": "#run"} for d in ("north", "south", "up", "down")},
                   "west": {"texture": "#run", "uv": [6, 6, 10, 10]}}},  # its cut end, the braid across
        {"from": [13.5, 5, 5], "to": [14.5, 11, 11], "name": "collar", "faces": {
            "west": {"texture": "#plug", "uv": [5, 5, 11, 11]},
            **{d: rim(5, 11, 1) for d in ("north", "south", "up", "down")}}},
        {"from": [14.5, 3, 3], "to": [16, 13, 13], "name": "flange", "faces": {
            "east": {"texture": "#plug", "uv": [3, 3, 13, 13]}, "west": {"texture": "#plug", "uv": [3, 3, 13, 13]},
            **{d: rim(3, 13, 1.5) for d in ("north", "south", "up", "down")}}},
    ]
    g.block_model("storage_cable_item", {"parent": "minecraft:block/block",
                                         "textures": {"run": run, "plug": plug, "particle": run},
                                         "elements": elements,
                                         # the plug's bolted face foremost, the lead going away behind it (from the
                                         # other side the flange's back read as a picture frame); in a frame a size up
                                         # and across it corner to corner, the plug's face turned to the room (side on,
                                         # it was a dash in the frame); in the hand held by the lead, which runs up
                                         # across the view to the plug (end on, only the flange showed)
                                         "display": STORAGE_CABLE_DISPLAY})
    g.item("storage_cable", f"{ns}:block/storage_cable_item")


def energy_cable_sunk(g):
    """
    Nookworks' Energy Cable's side, toward the north, sunk one to CABLE_DEEPEST pixels past the cable's face
    (client.EnergyCablePlugModel): drawn against a machine whose side stands that far back from its block - a pixel
    between the framed machines' corner posts, six at a Solar Trough's pedestal - its flange meets that side, where at
    the face it left a gap (the user, 2026-11-25, of the Powered Smithing Table: 「ケーブルをつなぐと、微妙に隙間ができる
    のが気になる」; 2026-12-12, of the Solar Trough: 「発電機とケーブルの間に隙間ができるのが気になるな」). Its shape is
    Nookworks' own side's (energy_cable_side): its flange moved out, the run lengthened to meet it, its collar a pixel out;
    its texture Nookworks' own.
    """
    for pixels in range(1, CABLE_DEEPEST + 1):
        energy_cable_sunk_by(g, pixels)


# the deepest side the Energy Cable is drawn to: power.CableReach.DEEPEST
CABLE_DEEPEST = 10


def energy_cable_sunk_by(g, pixels):
    cable = "nookworks:block/energy_cable"
    out = 1 - pixels  # the flange's back, the run's end
    # the run past the cable's own block, the same braid on from its own (u 6 on; its top and bottom turned to run along it)
    further = [] if pixels == 1 else [
            {"from": [6, 6, out], "to": [10, 10, 0], "name": "run on", "faces": {
                **{d: {"texture": "#cable", "uv": [6, 2, 6 - out, 6]} for d in ("east", "west")},
                **{d: {"texture": "#cable", "uv": [6, 2, 6 - out, 6], "rotation": 90} for d in ("up", "down")}}}]
    g.block_model("energy_cable_side_sunk" + ("" if pixels == 1 else f"_{pixels}"), {
        "parent": "minecraft:block/block", "textures": {"particle": cable, "cable": cable},
        "elements": [
            {"from": [6, 6, 0], "to": [10, 10, 6], "name": "run", "faces": {
                "east": {"texture": "#cable", "uv": [0, 2, 6, 6]}, "west": {"texture": "#cable", "uv": [0, 2, 6, 6]},
                "up": {"texture": "#cable", "uv": [2, 0, 6, 6]}, "down": {"texture": "#cable", "uv": [2, 0, 6, 6]}}},
            {"from": [5.7, 5.7, 2], "to": [10.3, 10.3, 3], "name": "collar", "faces": {
                "east": {"texture": "#cable", "uv": [1, 9, 2, 13.6]}, "west": {"texture": "#cable", "uv": [1, 9, 2, 13.6]},
                "up": {"texture": "#cable", "uv": [1, 9, 5.6, 10]}, "down": {"texture": "#cable", "uv": [1, 9, 5.6, 10]},
                "north": {"texture": "#cable", "uv": [1, 9, 5.6, 13.6]}, "south": {"texture": "#cable", "uv": [1, 9, 5.6, 13.6]}}},
            *further,
            # out in the machine's block, so never culled by it
            {"from": [5.5, 5.5, -pixels], "to": [10.5, 10.5, out], "name": "flange", "faces": {
                "east": {"texture": "#cable", "uv": [9, 9, 10, 14]}, "west": {"texture": "#cable", "uv": [9, 9, 10, 14]},
                "up": {"texture": "#cable", "uv": [9, 9, 14, 10]}, "down": {"texture": "#cable", "uv": [9, 9, 14, 10]},
                "north": {"texture": "#cable", "uv": [9, 9, 14, 14]}, "south": {"texture": "#cable", "uv": [9, 9, 14, 14]}}}]})


def main(g):
    terminal(g)
    cable(g)
    energy_cable_sunk(g)

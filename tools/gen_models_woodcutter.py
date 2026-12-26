"""The Woodcutter's blockstate, block models and item model.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}: its helpers and folders are used
through it, so what is written here is written as its own is.

A saw bench: a lower cabinet (eleven pixels high, as the Wire Drawer's), and on its table a circular blade standing up
through the throat plate, front to back down the middle; behind it the splitter, the fin that keeps a cut from closing
on the blade; along the right a fence with a brass rule on it. The blade is a model of its own, drawn turning while the
machine runs (an animated texture, as the Wire Drawer's capstans).
"""

TOP = 11  # its lower cabinet's height: its elevations' rows 5..15 (tools/textures/gen_tec_woodcutter.py's WOODCUTTER_LOW)
# the blade's half above the table, a pixel thick, as steps: each row's height over the table and the depth it spans
# (gen_tec_woodcutter.py's BLADE_ROWS, from the table up)
BLADE_STEPS = ((0, 2, 3, 13), (2, 3, 4, 12), (3, 4, 5, 11), (4, 5, 6, 10))


def blade():
    """The blade's elements: its faces from the blade texture, a column of the texture a pixel of depth; unshaded, so
    it is as bright whichever way the machine faces."""
    elements = []
    for y0, y1, z0, z1 in BLADE_STEPS:
        face = {"texture": "#blade", "uv": [z0, 5 - y1, z1, 5 - y0]}
        rim = {"texture": "#blade", "uv": [15, z0, 16, z1]}
        end = {"texture": "#blade", "uv": [14, 5 - y1, 15, 5 - y0]}
        elements.append({"from": [7.5, TOP + y0, z0], "to": [8.5, TOP + y1, z1], "name": "blade",
                         "shade_direction_override": "up",
                         "faces": {"east": face, "west": face, "up": rim, "north": end, "south": end}})
    return elements


def hood():
    """
    The steel hood a Loading Arm on it closes over the table (TecMachineBlock.ARMED): from the table up to the block's
    top, so the arm stands on it; its top a frame round a hopper's mouth the arm drops into, the mouth's floor sunk
    under it; its back and sides closed, its front open below a header so the blade shows - the wood goes in at the top
    and is cut inside.
    """
    side = {"texture": "#side", "uv": [1, 5, 15, 5 + (16 - TOP)]}
    dark = {"texture": "#dark"}
    els = [
        # back and sides, inside the corner posts
        {"from": [1, TOP, 1], "to": [15, 16, 2], "name": "hood back", "faces": {"north": side, "south": dark, "up": dark}},
        {"from": [1, TOP, 2], "to": [2, 16, 15], "name": "hood side", "faces": {"west": side, "east": dark, "up": dark}},
        {"from": [14, TOP, 2], "to": [15, 16, 15], "name": "hood side", "faces": {"east": side, "west": dark, "up": dark}},
        # the front's header over the opening the blade shows through
        {"from": [2, 14, 14], "to": [14, 16, 15], "name": "hood header", "faces": {
            "south": {"texture": "#side", "uv": [2, 5, 14, 7]}, "north": dark, "down": dark, "up": dark}},
        # the top: a frame round the mouth
        {"from": [2, 15, 2], "to": [14, 16, 5], "name": "hood top", "faces": {"up": {"texture": "#fittings", "uv": [2, 0, 14, 3]},
                                                                               "down": dark, "south": dark}},
        {"from": [2, 15, 11], "to": [14, 16, 14], "name": "hood top", "faces": {"up": {"texture": "#fittings", "uv": [2, 0, 14, 3]},
                                                                                "down": dark, "north": dark}},
        {"from": [2, 15, 5], "to": [5, 16, 11], "name": "hood top", "faces": {"up": {"texture": "#fittings", "uv": [2, 0, 8, 3], "rotation": 90},
                                                                              "down": dark, "east": dark}},
        {"from": [11, 15, 5], "to": [14, 16, 11], "name": "hood top", "faces": {"up": {"texture": "#fittings", "uv": [2, 0, 8, 3], "rotation": 90},
                                                                                "down": dark, "west": dark}},
    ]
    return els


def main(g):
    ns = g.NS
    fittings = "#fittings"
    fence = {"from": [12, TOP, 1], "to": [14, TOP + 2, 15], "name": "fence", "faces": {
        "east": {"texture": fittings, "uv": [2, 0, 16, 2]}, "west": {"texture": fittings, "uv": [2, 0, 16, 2]},
        "up": {"texture": fittings, "uv": [0, 2, 2, 16]},
        "north": {"texture": fittings, "uv": [2, 3, 4, 5]}, "south": {"texture": fittings, "uv": [2, 3, 4, 5]}}}
    splitter = {"from": [7.5, TOP, 1], "to": [8.5, TOP + 4, 2], "name": "splitter", "faces": {
        "east": {"texture": fittings, "uv": [5, 3, 6, 7]}, "west": {"texture": fittings, "uv": [5, 3, 6, 7]},
        "north": {"texture": fittings, "uv": [6, 3, 7, 7]}, "south": {"texture": fittings, "uv": [6, 3, 7, 7]},
        "up": {"texture": fittings, "uv": [6, 3, 7, 4]}}}
    textures = {"south": f"{ns}:block/woodcutter_front", "side": f"{ns}:block/woodcutter_side", "up": f"{ns}:block/woodcutter_top",
                "fittings": f"{ns}:block/woodcutter_fittings"}
    g.low_machine("woodcutter", textures, [fence, splitter], h=TOP,
                  parts=(({"running": "false"}, "woodcutter_blade"), ({"running": "true"}, "woodcutter_blade_turning"),
                         ({"armed": "true"}, "woodcutter_hood")))
    g.block_model("woodcutter_hood", {"parent": "minecraft:block/block", "textures": {
        "side": f"{ns}:block/woodcutter_side", "dark": "nookworks:block/machine_bottom", "fittings": f"{ns}:block/woodcutter_fittings",
        "particle": f"{ns}:block/woodcutter_side"}, "elements": hood()})
    for name in ("woodcutter_blade", "woodcutter_blade_turning"):
        texture = f"{ns}:block/{name}"
        g.block_model(name, {"parent": "minecraft:block/block", "textures": {"blade": texture, "particle": texture}, "elements": blade()})
    # its item: the bench and its blade, as one model
    g.combined("woodcutter_item", ("woodcutter", "woodcutter_blade"))
    g.front_item("woodcutter", f"{ns}:block/woodcutter_item")

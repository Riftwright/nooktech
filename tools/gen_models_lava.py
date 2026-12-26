"""The lava line's blockstates, models and items - the Lava Pipe's and the Lava Tank's - run by gen_models.py's main() with
that module.

The Lava Pipe is Nookworks' pipe in its own textures (tools/textures/gen_tec_lava.py): its core, arms and bores are
Nookworks' Mercury Pipe models, as its Copper Pipe's are, put together by the same blockstate - the core always, an arm
to each side joined, a bore where a run ends. Over them, while lava runs through it (the block's LIT), the glass of each
sight port still showing - a core's face with no arm on it - is lit with the game's own lava, drawn just proud of the
face and bright of itself. Its item is drawn here, not Nookworks': the barrel lying on its side with its tube's shading
across it and a port in the middle of its length.

The Lava Tank is the Large Experience Tank's kin (tools/gen_models_xp.py): a full block, four bodies by which courses of
firebrick it shows, the lava in its windows a quad over each as high as its own tank is full (its LEVEL, ten steps of a
pixel) - the game's own lava, bright of itself, culled with the face. Its item is the lone tank with its windows
two-thirds full.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_lava as x; x.main(g)"
"""

PIPE, TANK = "lava_pipe", "lava_tank"
LAVA = "minecraft:block/lava_still"
# a model that points north, turned to each side (as Nookworks' pipes' arms are)
TURNS = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
SIDES = tuple(TURNS)
# where a run ends: the side joined -> the bore's turn on the face across from it (Nookworks' copper_pipe blockstate)
BORES = {"south": {}, "west": {"y": 90}, "north": {"y": 180}, "east": {"y": 270}, "down": {"x": 270}, "up": {"x": 90}}
PROUD = 0.02
# a port's glass on a core's north face, in model pixels: a round of twelve (gen_tec_lava's PORT_GLASS) as three quads
# that do not overlap (two on one plane flicker)
PORT_QUADS = (((7, 6), (9, 10)), ((6, 7), (7, 9)), ((9, 7), (10, 9)))


def pipe(g):
    ns = g.NS
    tex = {"particle": f"{ns}:block/{PIPE}", "barrel": f"{ns}:block/{PIPE}", "collar": f"{ns}:block/{PIPE}_collar",
           "bore": f"{ns}:block/{PIPE}_end"}
    for part in ("core", "side", "end"):
        g.block_model(f"{PIPE}_{part}", {"parent": f"nookworks:block/mercury_pipe_{part}", "textures": tex})
    # the flange of an arm set to pull (client/LavaLineClient hands it to Nookworks' PipePullRenderer)
    g.block_model(f"{PIPE}_pull", {"parent": "nookworks:block/copper_pipe_pull", "textures": {
        "particle": f"{ns}:block/{PIPE}_flange", "steel": f"{ns}:block/{PIPE}_flange", "band": f"{ns}:block/{PIPE}_collar"}})
    # the lava behind one port's glass, on the core's north face
    g.block_model(f"{PIPE}_port_lit", {
        "parent": "minecraft:block/block", "textures": {"particle": LAVA, "lava": LAVA},
        "elements": [{"from": [x0, y0, 4 - PROUD], "to": [x1, y1, 4 - PROUD], "name": "lava", "light_emission": 15,
                      "shade_direction_override": "up",
                      "faces": {"north": {"texture": "#lava", "uv": [x0, 16 - y1, x1, 16 - y0]}}}
                     for (x0, y0), (x1, y1) in PORT_QUADS]})
    parts = [{"apply": {"model": f"{ns}:block/{PIPE}_core"}}]
    parts += [{"when": {side: "true"}, "apply": {"model": f"{ns}:block/{PIPE}_side"} | turn} for side, turn in TURNS.items()]
    none = {side: "false" for side in SIDES}
    parts += [{"when": none | {joined: "true"}, "apply": {"model": f"{ns}:block/{PIPE}_end"} | turn} for joined, turn in BORES.items()]
    # alone, a bore at each end of its barrel
    parts += [{"when": none, "apply": {"model": f"{ns}:block/{PIPE}_end"} | turn} for turn in ({}, {"y": 180})]
    parts += [{"when": {"lit": "true", side: "false"}, "apply": {"model": f"{ns}:block/{PIPE}_port_lit"} | turn}
              for side, turn in TURNS.items()]
    g.blockstate(PIPE, {"multipart": parts})
    collar = lambda z: {"from": [3, 3, z], "to": [13, 13, z + 2], "name": "collar", "faces": {
        "north": {"texture": "#bore", "uv": [3, 3, 13, 13]}, "south": {"texture": "#bore", "uv": [3, 3, 13, 13]},
        "east": {"texture": "#collar", "uv": [3, 6, 13, 8], "rotation": 90},
        "west": {"texture": "#collar", "uv": [3, 6, 13, 8], "rotation": 90},
        "up": {"texture": "#collar", "uv": [3, 6, 13, 8]}, "down": {"texture": "#collar", "uv": [3, 6, 13, 8]}}}
    g.block_model(f"{PIPE}_inventory", {
        "parent": "minecraft:block/block", "textures": tex,
        "elements": [
            # the barrel on its side: the tube's shading (the texture's columns 4..11) across it, its length along it
            {"from": [4, 4, 0], "to": [12, 12, 16], "name": "barrel", "faces": {
                "east": {"texture": "#barrel", "uv": [4, 0, 12, 16], "rotation": 90},
                "west": {"texture": "#barrel", "uv": [4, 0, 12, 16], "rotation": 90},
                "up": {"texture": "#barrel", "uv": [4, 0, 12, 16]}, "down": {"texture": "#barrel", "uv": [4, 0, 12, 16]}}},
            collar(0), collar(14)],
        # Nookworks' pipes' own (its mercury_pipe_inventory)
        "display": {"firstperson_lefthand": {"rotation": [10, 10, 0], "translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
                    "firstperson_righthand": {"rotation": [10, 10, 0], "translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
                    "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]}}})
    g.item(PIPE, f"{ns}:block/{PIPE}_inventory")


# ---------------------------------------------------------------- the Lava Tank
STEPS = 10
# the window, in model pixels: six across in the middle of each side, ten high from three up (the other tank's)
WINDOW_X = (5, 11)
WINDOW_Y = 3
# the body, by which courses it shows: (up joined, down joined) -> its side texture
BODIES = {("false", "false"): "side", ("true", "false"): "side_lower", ("false", "true"): "side_upper", ("true", "true"): "side_middle"}
ITEM_LEVEL = 7


def lava_quads(level):
    """The lava's four quads standing {@code level} pixels high in the windows, just proud of each face."""
    x0, x1 = WINDOW_X
    y0, y1 = WINDOW_Y, WINDOW_Y + level
    uv = [x0, 16 - y1, x1, 16 - y0]
    faces = (
        ("north", [x0, y0, -PROUD], [x1, y1, -PROUD]),
        ("south", [x0, y0, 16 + PROUD], [x1, y1, 16 + PROUD]),
        ("west", [-PROUD, y0, x0], [-PROUD, y1, x1]),
        ("east", [16 + PROUD, y0, x0], [16 + PROUD, y1, x1]),
    )
    return [{"from": start, "to": end, "faces": {face: {"texture": "#lava", "uv": uv, "cullface": face}},
             "light_emission": 15, "shade_direction_override": "up", "name": "lava"} for face, start, end in faces]


def tank(g):
    ns = g.NS
    end = f"{ns}:block/{TANK}_end"
    for side in BODIES.values():
        tex = f"{ns}:block/{TANK}_{side}"
        g.block_model(f"{TANK}_{side}", {
            "parent": "minecraft:block/cube",
            "textures": {"particle": tex, "north": tex, "south": tex, "east": tex, "west": tex, "up": end, "down": end}})
    for level in range(1, STEPS + 1):
        g.block_model(f"{TANK}_gauge_{level}", {"parent": "minecraft:block/block", "textures": {"particle": LAVA, "lava": LAVA},
                                               "elements": lava_quads(level)})
    parts = [{"when": {"up": up, "down": down}, "apply": {"model": f"{ns}:block/{TANK}_{side}"}} for (up, down), side in BODIES.items()]
    parts += [{"when": {"level": str(level)}, "apply": {"model": f"{ns}:block/{TANK}_gauge_{level}"}} for level in range(1, STEPS + 1)]
    g.blockstate(TANK, {"multipart": parts})
    side = f"{ns}:block/{TANK}_side"
    cube = {"from": [0, 0, 0], "to": [16, 16, 16], "name": "tank", "faces": {
        **{d: {"texture": "#side", "uv": [0, 0, 16, 16], "cullface": d} for d in ("north", "east", "south", "west")},
        "up": {"texture": "#end", "uv": [0, 0, 16, 16], "cullface": "up"},
        "down": {"texture": "#end", "uv": [0, 0, 16, 16], "cullface": "down"}}}
    # the item: the lone tank with its windows two-thirds full, as the Large Experience Tank's says what it holds
    g.block_model(f"{TANK}_item", {"parent": "minecraft:block/block",
                                  "textures": {"particle": side, "side": side, "end": end, "lava": LAVA},
                                  "elements": [cube] + lava_quads(ITEM_LEVEL)})
    g.item(TANK, f"{ns}:block/{TANK}_item")


def main(g):
    pipe(g)
    tank(g)

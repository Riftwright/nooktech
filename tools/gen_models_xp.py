"""The Large Experience Tank's blockstate, models and item, run by gen_models.py's main() with that module.

A steel vessel, a full block, so a pipe meets its face flush (no port to draw): its sides one texture with a tall window
in each, its ends a plate with a manhole. Stacked, a tank drops its rim where another stands on it or under it - four
side textures, by which rims it shows (tools/textures/gen_tec_xp.py) - so a column reads as one vessel. The liquid in
its windows is a quad over each window as high as its own tank is full (its LEVEL, ten steps of a pixel), lit as
Nookworks' sight glasses are, drawn just proud of the face and culled with it. Its item is the lone tank with its windows
two-thirds full, so its icon says what it holds.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_xp as x; x.main(g)"
"""

NAME = "large_experience_tank"
STEPS = 10
# the window, in model pixels: six across in the middle of each side, ten high from three up
WINDOW_X = (5, 11)
WINDOW_Y = 3
# the body, by which rims it shows: (up joined, down joined) -> its side texture
BODIES = {("false", "false"): "side", ("true", "false"): "side_lower", ("false", "true"): "side_upper", ("true", "true"): "side_middle"}


def body(g, side):
    ns = g.NS
    tex = f"{ns}:block/{NAME}_{side}"
    end = f"{ns}:block/{NAME}_end"
    g.block_model(f"{NAME}_{side}", {
        "parent": "minecraft:block/cube",
        "textures": {"particle": tex, "north": tex, "south": tex, "east": tex, "west": tex, "up": end, "down": end},
    })


def liquid_quads(level):
    """The liquid's four quads standing {@code level} pixels high in the windows, just proud of each face."""
    x0, x1 = WINDOW_X
    y0, y1 = WINDOW_Y, WINDOW_Y + level
    uv = [0, 0, x1 - x0, level]
    proud = 0.02
    faces = (
        ("north", [x0, y0, -proud], [x1, y1, -proud]),
        ("south", [x0, y0, 16 + proud], [x1, y1, 16 + proud]),
        ("west", [-proud, y0, x0], [-proud, y1, x1]),
        ("east", [16 + proud, y0, x0], [16 + proud, y1, x1]),
    )
    return [{"from": start, "to": end, "faces": {face: {"texture": "#liquid", "uv": uv, "cullface": face}},
             "light_emission": 10, "name": "liquid"} for face, start, end in faces]


def gauge(g, level):
    """The liquid standing {@code level} pixels high in the four windows, just proud of each face."""
    ns = g.NS
    elements = liquid_quads(level)
    g.block_model(f"{NAME}_gauge_{level}", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{ns}:block/{NAME}_liquid", "liquid": f"{ns}:block/{NAME}_liquid"},
        "elements": elements,
    })


def main(g):
    ns = g.NS
    for side in BODIES.values():
        body(g, side)
    for level in range(1, STEPS + 1):
        gauge(g, level)
    parts = [{"when": {"up": up, "down": down}, "apply": {"model": f"{ns}:block/{NAME}_{side}"}} for (up, down), side in BODIES.items()]
    parts += [{"when": {"level": str(level)}, "apply": {"model": f"{ns}:block/{NAME}_gauge_{level}"}} for level in range(1, STEPS + 1)]
    g.blockstate(NAME, {"multipart": parts})
    item_model(g)
    g.item(NAME, f"{ns}:block/{NAME}_item")


ITEM_LEVEL = 7


def item_model(g):
    """The item: the lone tank with its windows two-thirds full (ITEM_LEVEL), the meniscus and its green on both faces the
    icon shows - as the bare block it was a grey steel box with black windows in a slot, nothing to say experience."""
    ns = g.NS
    side, end = f"{ns}:block/{NAME}_side", f"{ns}:block/{NAME}_end"
    cube = {"from": [0, 0, 0], "to": [16, 16, 16], "name": "tank", "faces": {
        **{d: {"texture": "#side", "uv": [0, 0, 16, 16], "cullface": d} for d in ("north", "east", "south", "west")},
        "up": {"texture": "#end", "uv": [0, 0, 16, 16], "cullface": "up"},
        "down": {"texture": "#end", "uv": [0, 0, 16, 16], "cullface": "down"}}}
    g.block_model(f"{NAME}_item", {
        "parent": "minecraft:block/block",
        "textures": {"particle": side, "side": side, "end": end, "liquid": f"{ns}:block/{NAME}_liquid"},
        "elements": [cube] + liquid_quads(ITEM_LEVEL),
    })

"""The Signal Display's blockstate, block models, item model and item definition.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}.

A whole block of dark steel, its screen on its front, drawn to the south as the machines' are and turned by TURN_SOUTH.
What the screen shows lit - the number and the bars for each strength, 0 to 15 - is an overlay a hair off the face,
cut out and drawn at full light (as the Stock Sensor's lamp and the batteries' gauges glow), one model to each strength,
put on by the blockstate's multipart beside the block itself. Its item shows the block with its screen at 15.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_signal as s; s.main(g)"
"""

SIDES = ("north", "east", "west", "up", "down")


def body(ns):
    faces = {"south": {"texture": "#front", "uv": [0, 0, 16, 16], "cullface": "south"}}
    for side in SIDES:
        faces[side] = {"texture": "#side", "uv": [0, 0, 16, 16], "cullface": side}
    return {"from": [0, 0, 0], "to": [16, 16, 16], "name": "case", "faces": faces}


def glow(n):
    """The lit screen at strength {@code n}: a plane a hair off the front, at full light."""
    return {"from": [0, 0, 16.01], "to": [16, 16, 16.01], "name": "screen", "light_emission": 15, "shade_direction_override": "up",
            "faces": {"south": {"texture": f"#glow{n}", "uv": [0, 0, 16, 16]}}}


def main(g):
    ns = g.NS
    textures = {"front": f"{ns}:block/signal_display_front", "side": f"{ns}:block/signal_display_side",
                "particle": f"{ns}:block/signal_display_side"}
    g.block_model("signal_display", {"parent": "minecraft:block/block", "textures": textures, "elements": [body(ns)]})
    for n in range(16):
        tex = f"{ns}:block/signal_display_glow_{n}"
        g.block_model(f"signal_display_glow_{n}", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                                   "textures": {f"glow{n}": tex, "particle": tex}, "elements": [glow(n)]})
    parts = []
    for facing, turn in g.TURN_SOUTH.items():
        parts.append({"when": {"facing": facing}, "apply": {"model": f"{ns}:block/signal_display", **turn}})
        for n in range(16):
            parts.append({"when": {"facing": facing, "power": str(n)}, "apply": {"model": f"{ns}:block/signal_display_glow_{n}", **turn}})
    g.blockstate("signal_display", {"multipart": parts})
    # its item: the block with its screen at 15, the front shown as a machine's is
    g.block_model("signal_display_item", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                          "textures": {**textures, "glow15": f"{ns}:block/signal_display_glow_15"},
                                          "elements": [body(ns), glow(15)]})
    g.front_item("signal_display", f"{ns}:block/signal_display_item")

"""The Solar Trough (2026-12-01, settled 2026-12-02): its pedestal's blockstate and model, its trough (a standalone model the
client turns to the sun, client.SolarTroughRenderer) and its item, run by gen_models.py's main() with that module.

The pedestal: a steel footing, a post, the axle's bearing at its top, and the engine and dynamo in a finned housing on the
footing. The trough: five strips of silvered glass bent to a parabola's cross-section across its north-south length
(flat at its foot, then 22.5 and 45 degrees up each side, the strips meeting edge to edge), wider than the block - about
two and a quarter blocks - the receiver tube along its focal line on two struts, a torque tube under its foot on the
axle. Its model's origin is the axle: y 0 is the axle's height, x and z the block's as usual. Its mirror faces take tint
0, the sky it shows (client.SolarTroughRenderer, SolarTroughBlockEntity#mirrorTint); its item's, a clear noon's. The trough's shape is
power.TroughSweep's too (what it swings through, so what is in its way): FOOT, STRIPS, FOOT_Y and THICK, the receiver,
struts and torque tube; a change here is one there.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_solar as s; s.main(g)"
"""
import math

NAME = "solar_trough"
# its item's mirror: a clear noon's sky in plains, as SolarTroughBlockEntity#CLEAR_NOON_TINT (a change there is one here)
CLEAR_NOON_TINT = 0xFFC2D7FF
# the trough's strips across it, each (width, angle) out from its flat foot, the same both sides; its foot's height over
# the axle and how thick a strip is, in pixels
FOOT = (10, 0)
STRIPS = ((8, 22.5), (7, 45))
FOOT_Y = 1.0
THICK = 0.6


def strip(x0, y0, width, angle, side):
    """A strip from its inner edge at ({@code x0}, {@code y0}) out {@code width} at {@code angle} up, toward +x for {@code
    side} 1 or -x for -1: its element and its outer edge."""
    a = math.radians(angle)
    x1 = x0 + side * width * math.cos(a)
    y1 = y0 + width * math.sin(a)
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    element = {
        "from": [round(cx - width / 2, 3), round(cy - THICK / 2, 3), 0],
        "to": [round(cx + width / 2, 3), round(cy + THICK / 2, 3), 16],
        "rotation": {"angle": side * angle, "axis": "z", "origin": [round(cx, 3), round(cy, 3), 8]},
        "faces": {
            "up": {"texture": "#mirror", "uv": [0, 0, 16, width], "tintindex": 0},
            "down": {"texture": "#back", "uv": [0, 0, 16, width]},
            "north": {"texture": "#back", "uv": [0, 0, width, 1]},
            "south": {"texture": "#back", "uv": [0, 0, width, 1]},
            "east": {"texture": "#back", "uv": [0, 0, 16, 1]},
            "west": {"texture": "#back", "uv": [0, 0, 16, 1]},
        },
        "name": "mirror",
    }
    return element, (x1, y1)


def trough_elements(lift=0.0):
    """The trough's elements, raised {@code lift} pixels (its item stands it on its pedestal)."""
    elements = []
    half = FOOT[0] / 2
    elements.append({"from": [8 - half, FOOT_Y - THICK / 2 + lift, 0], "to": [8 + half, FOOT_Y + THICK / 2 + lift, 16], "name": "mirror",
                     "faces": {"up": {"texture": "#mirror", "uv": [0, 0, 16, FOOT[0]], "tintindex": 0}, "down": {"texture": "#back", "uv": [0, 0, 16, FOOT[0]]},
                               "north": {"texture": "#back", "uv": [0, 0, FOOT[0], 1]}, "south": {"texture": "#back", "uv": [0, 0, FOOT[0], 1]}}})
    for side in (1, -1):
        x, y = 8 + side * half, FOOT_Y
        for width, angle in STRIPS:
            element, (x, y) = strip(x, y, width, angle, side)
            element["from"][1] += lift
            element["to"][1] += lift
            element["rotation"]["origin"][1] = round(element["rotation"]["origin"][1] + lift, 3)
            elements.append(element)
    # the focal line: where a parabola through the foot and the outer edges brings the light (y = x^2 / 4f)
    edge = x - 8
    focal = edge * edge / (4 * (y - FOOT_Y)) + FOOT_Y
    elements.append({"from": [7, focal - 1 + lift, 0], "to": [9, focal + 1 + lift, 16], "name": "receiver", "faces": {
        d: {"texture": "#tube", "uv": [0, 0, 16, 2]} for d in ("up", "down", "east", "west")} | {
        "north": {"texture": "#tube", "uv": [0, 7, 2, 9]}, "south": {"texture": "#tube", "uv": [0, 7, 2, 9]}}})
    for z in (1, 14.4):
        elements.append({"from": [7.7, FOOT_Y + THICK / 2 + lift, z], "to": [8.3, focal - 1 + lift, z + 0.6], "name": "strut", "faces": {
            d: {"texture": "#steel", "uv": [7, 0, 8, 10]} for d in ("north", "south", "east", "west")}})
    elements.append({"from": [7, -1 + lift, 0], "to": [9, FOOT_Y - THICK / 2 + lift, 16], "name": "torque_tube", "faces": {
        d: {"texture": "#steel", "uv": [0, 6, 16, 8]} for d in ("down", "east", "west")} | {
        "north": {"texture": "#steel", "uv": [7, 7, 9, 9]}, "south": {"texture": "#steel", "uv": [7, 7, 9, 9]}}})
    return elements


def pedestal_elements():
    def box(f, t, tex, name):
        return {"from": f, "to": t, "name": name, "faces": {d: {"texture": tex} for d in ("north", "south", "east", "west", "up", "down")}}

    return [
        box([1, 0, 1], [15, 2, 15], "#steel", "footing"),
        box([6, 2, 6], [10, 12, 10], "#steel", "post"),
        box([5.5, 12, 3], [10.5, 14, 13], "#steel", "bearing"),
        box([7, 14, 2], [9, 15, 14], "#dark", "axle"),
        box([3, 2, 11], [13, 7, 15], "#engine", "engine"),
    ]


def main(g):
    ns = g.NS
    textures = {"particle": f"{ns}:block/{NAME}_engine", "steel": f"{ns}:block/steel_block", "engine": f"{ns}:block/{NAME}_engine",
                "dark": f"{ns}:block/{NAME}_tube", "mirror": f"{ns}:block/{NAME}_mirror", "back": f"{ns}:block/{NAME}_back",
                "tube": f"{ns}:block/{NAME}_tube"}
    g.block_model(NAME, {"parent": "minecraft:block/block", "textures": textures, "elements": pedestal_elements()})
    # running or not (its engine heard while it is) the same pedestal
    g.blockstate(NAME, {"variants": {f"running={running}": {"model": f"{ns}:block/{NAME}"} for running in ("false", "true")}})
    g.block_model(f"{NAME}_mirror", {"textures": textures, "elements": trough_elements()})
    # the item: the pedestal with its trough facing the zenith, shrunk to fit a slot
    g.block_model(f"{NAME}_item", {
        "parent": "minecraft:block/block", "textures": textures,
        "elements": pedestal_elements() + trough_elements(lift=15),
        "display": {
            # as wide as a slot: the trough is over two blocks across
            "gui": {"rotation": [30, 225, 0], "translation": [0, -2.5, 0], "scale": [0.46, 0.46, 0.46]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.2, 0.2, 0.2]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, -2, 0], "scale": [0.4, 0.4, 0.4]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.25, 0.25, 0.25]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
        },
    })
    g.write(g.ASSETS / "items" / f"{NAME}.json", {"model": {"type": "minecraft:model", "model": f"{ns}:block/{NAME}_item", "tints": [
        {"type": "minecraft:constant", "value": CLEAR_NOON_TINT - (1 << 32)}]}})
    print("the Solar Trough's models written")

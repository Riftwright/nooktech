"""The Stock Sensor's blockstate, block models, item model and item definition.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}: its helpers and folders are used
through it, so what is written here is written as its own is.

The sensor is drawn with its back to the north, where the Storage Cable it is set on plugs into it: a brass plate ten
pixels across and one deep against the north face (the cable's own flange texture, so the plug and the plate read as one
fitting), and on it a box of dark steel as wide as the plate - ten across - and five deep, its face to the south: a
small window in a brass bezel and, at its foot, the lamp. The box is flush with the plate and the cable's flange behind
it, so the brass shows as a band under it (at eight across, the plate and flange stuck out a pixel round it as a brim,
and on its cable it read as a black top hat). While it gives a signal the lamp glows red (an overlay at full light, as
the batteries' gauges glow). Turned for each of its six ways by TURN_NORTH, its back toward the cable.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_stock as s; s.main(g)"
"""

FACINGS = ("north", "east", "south", "west", "up", "down")
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}


def elements(z):
    """The plate from {@code z} (its back) one pixel deep, the box on it five deep and as wide; the box's face to the
    south. The plate has no south face: the box covers it.

    Each edge and side samples a patch of one colour whose neighbours are that colour too, so where a face ends on a
    texel's border and the rasterizer picks the next row there is nothing else to pick: the plate's edges row 14 of the
    plug's brass margin (its row 0, beside the plug's lit row 1, drew a dashed pale line along the seam with the cable's
    flange). The box's four sides share the sensor side's one patch (columns 10..14, rows 1..10; that sheet is saved
    exact, so the patch has no specks), turned so its lit column lies along the face's edge and its dark one against the
    plate: as drawn on the east (where u runs from the face back), mirrored on the west (where it runs the other way),
    and a quarter turn each way on top and underneath, the five-by-ten patch on the ten-by-five face so a texel stays a
    pixel."""
    edge = {"texture": "#plate", "uv": [3, 14, 13, 15]}
    patch = {"texture": "#side", "uv": [10, 1, 15, 11]}
    return [
        {"from": [3, 3, z], "to": [13, 13, z + 1], "name": "plate", "faces": {
            "north": {"texture": "#plate", "uv": [3, 3, 13, 13]} | ({"cullface": "north"} if z == 0 else {}),
            "east": {**edge, "rotation": 90}, "west": {**edge, "rotation": 90}, "up": dict(edge), "down": dict(edge)}},
        {"from": [3, 3, z + 1], "to": [13, 13, z + 6], "name": "box", "faces": {
            "south": {"texture": "#front", "uv": [3, 3, 13, 13]},
            "east": dict(patch), "west": {"texture": "#side", "uv": [15, 1, 10, 11]},
            "up": {**patch, "rotation": 270}, "down": {**patch, "rotation": 90}}},
    ]


def main(g):
    ns = g.NS
    textures = {"plate": f"{ns}:block/storage_cable_plug", "side": f"{ns}:block/stock_sensor_side",
                "front": f"{ns}:block/stock_sensor_front", "particle": f"{ns}:block/stock_sensor_side"}
    g.block_model("stock_sensor", {"parent": "minecraft:block/block", "textures": textures, "elements": elements(0)})
    # the lamp lit: cut out, at full light, as far off the face as Nookworks' lamps are off theirs
    glow = f"{ns}:block/stock_sensor_glow"
    g.block_model("stock_sensor_lamp", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                        "textures": {"glow": glow, "particle": glow},
                                        "elements": [{"from": [3, 3, 6.05], "to": [13, 13, 6.05], "name": "glow", "light_emission": 15,
                                                      "shade_direction_override": "up",
                                                      "faces": {"south": {"texture": "#glow", "uv": [3, 3, 13, 13]}}}]})
    parts = []
    for facing in FACINGS:
        turn = g.TURN_NORTH[OPPOSITE[facing]]
        parts.append({"when": {"facing": facing}, "apply": {"model": f"{ns}:block/stock_sensor", **turn}})
        parts.append({"when": {"facing": facing, "lit": "true"}, "apply": {"model": f"{ns}:block/stock_sensor_lamp", **turn}})
    g.blockstate("stock_sensor", {"multipart": parts})
    # its item: the same, moved to the middle of its block (it stands at the block's back), its face shown as a machine's
    # is. In a slot a size up from a whole block's 0.625 (there it was a speck, 0.3.0's check), but no further than the
    # small blocks beside it - the Storage Cable, the Bevel Gearbox - are drawn: at 1.5 it was larger than a full machine
    # and ran past the slot's edge. Its box as wide as its plate, it is a plain cuboid on its block's middle, so it needs
    # no offset (with a plate wider than its box it was top-heavy and was moved back by a fraction of a pixel).
    g.block_model("stock_sensor_item", {"parent": "minecraft:block/block", "textures": textures, "elements": elements(5)})
    display = {key: dict(value) for key, value in g.FRONT_DISPLAY.items()}
    display["gui"] = {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]}
    display["fixed"] = {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]}
    display["firstperson_righthand"] = {"rotation": [0, 315, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]}
    g.write(g.ASSETS / "models/item" / "stock_sensor.json", {"parent": f"{ns}:block/stock_sensor_item", "display": display})
    g.item("stock_sensor", f"{ns}:item/stock_sensor")

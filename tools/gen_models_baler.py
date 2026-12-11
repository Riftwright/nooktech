"""Nookworks' Baler's moving parts as the add-on draws them (dev.nooktech.packing.BalerBlockEntity, client.BalerRenderer),
run by gen_models.py's main() with that module.

The Baler is Nookworks' block (its model nookworks:block/baler, drawn facing south); with the add-on installed it is one
of the add-on's machines and moves as it works (the user, 2026-11-14: 「動きも欲しいから、tec側でできるこことを考えて」).
Its ram, the rod over it and the bale under it are cut out of Nookworks' own model by their element names - read from
the Nookworks jar the add-on is built against, so they follow its model when this is run again - each a model of its
own, with Nookworks' textures: baler_ram, baler_rod, baler_bale. The renderer draws them moving and leaves them out of
the block's model (client.BalerRenderer.Frame, by the same boxes: its MOVING).

And the coil of Iron Wire it ties bales with, lying on the crosshead's end (x 0..3, over the crosshead's top at y 13)
along it while the Baler has wire: baler_spool, its two steel cheeks (z 4..5 and 11..12, a 3 x 3 pixel square each),
and baler_coil, the wire wound between them (x 0.5..2.5, y 13.5..15.5, z 5..11, the Wire Drawer's iron capstan's wound
wire), drawn thinner as the wire runs low and turned a quarter about its axis as a bale is tied.
"""
import json
import zipfile

NOOKWORKS_JAR = "libs/nookworks-1.13.0-mc26.3.jar"  # the published jar the add-on is built against (build.gradle)
MOVING = ("rod", "ram", "bale")


def nookworks_baler(g):
    with zipfile.ZipFile(g.MOD / NOOKWORKS_JAR) as jar:
        return json.loads(jar.read("assets/nookworks/models/block/baler.json"))


def cut(source, name):
    """The element(s) named {@code name} of Nookworks' model, with the textures they use."""
    elements = [e for e in source["elements"] if e.get("name") == name]
    if not elements:
        raise SystemExit(f"Nookworks' baler model has no element named {name}")
    used = {face["texture"].lstrip("#") for e in elements for face in e["faces"].values()}
    textures = {key: value for key, value in source["textures"].items() if key in used}
    textures["particle"] = source["textures"]["particle"]
    return {"parent": "minecraft:block/block", "textures": textures, "elements": elements}


def square(x0, y0, z0, x1, y1, z1, tex, uv_side=None):
    faces = {}
    for d in ("north", "south", "east", "west", "up", "down"):
        if d in ("north", "south"):
            uv = [x0, 16 - y1, x1, 16 - y0]
        elif d in ("east", "west"):
            uv = [z0, 16 - y1, z1, 16 - y0]
        else:
            uv = [x0, z0, x1, z1]
        faces[d] = {"texture": tex, "uv": uv_side or uv}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}


def spool():
    steel = "#steel"
    return {
        "parent": "minecraft:block/block",
        "textures": {"steel": "nooktech:block/steel_block", "particle": "nooktech:block/steel_block"},
        "elements": [
            dict(square(0, 13, 4, 3, 16, 5, steel), name="near cheek"),
            dict(square(0, 13, 11, 3, 16, 12, steel), name="far cheek"),
        ],
    }


def coil():
    wire = "#wire"
    element = square(0.5, 13.5, 5, 2.5, 15.5, 11, wire)
    # the wound wire runs round the coil: its turns across each long face
    for d in ("north", "south"):
        del element["faces"][d]
    for d in ("up", "down", "east", "west"):
        element["faces"][d] = {"texture": wire, "uv": [0, 5, 16, 11], "rotation": 90 if d in ("up", "down") else 0}
    element["faces"]["east"]["uv"] = [5, 6, 11, 10]
    element["faces"]["west"]["uv"] = [5, 6, 11, 10]
    element["name"] = "wire"
    return {
        "parent": "minecraft:block/block",
        "textures": {"wire": "nooktech:block/wire_drawer_capstan_iron", "particle": "nooktech:block/wire_drawer_capstan_iron"},
        "elements": [element],
    }


def main(g):
    source = nookworks_baler(g)
    for name in MOVING:
        model = cut(source, name)
        if name == "bale":
            # Nookworks' bale has no top, its ram always on it; lifted off it here (a press, an opening), its top shows
            model["textures"]["bale_top"] = "nookworks:block/scrap_bale_top"
            for element in model["elements"]:
                x0, _, z0 = element["from"]
                x1, _, z1 = element["to"]
                element["faces"]["up"] = {"texture": "#bale_top", "uv": [x0, z0, x1, z1]}
        g.block_model(f"baler_{name}", model)
    g.block_model("baler_spool", spool())
    g.block_model("baler_coil", coil())
    print("baler written")

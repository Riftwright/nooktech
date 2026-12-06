"""Packing's models and definitions (dev.nooktech.packing), run by gen_models.py's main() with that module. Their
textures: tools/textures/gen_tec_packing.py.

The Packed Storage Barrel set down (dev.nooktech.packing.PackedBarrelBlock) is a barrel wrapped for shipping in the
Packing Wrap's kraft paper, standing on the ground
(drawn first in tar-impregnated hessian on a wooden pallet; the user chose kraft and no pallet, 2026-11-10), drawn with
its front to the south and turned by its facing (south as drawn, west 90, north 180, east 270). A whole block, as the
barrel it holds is (2026-11-13: the user chose it beside the load a pixel in from each side, which read as a barrel
wrapped smaller than the barrel - 「大容量樽＞包まれた大容量樽にみえる」):

- the load, half a pixel in from each face: x and z 0.5..15.5, y 0..15.5, the wrap's side texture on its four sides
  (its columns 0.5..15.5, rows 0.5..16) and its top on its top;
- a steel band each way, two pixels wide, out to the block's faces, from the ground: the band along x (x 0..16,
  y 0..15.75, z 7..9) over the top and down the east and west sides, the band along z (x 7..9, y 0..16, z 0..16) over
  it where they cross and down the north and south sides, its front stretch stopping under and over the seal so the
  seal stands to the face;
- a steel angle at each upright edge (y 0..15.5), half a pixel thick from the paper out to the faces, a pixel and a
  half across each face;
- the seal on the front band near its top (x 6..10, y 11..13, z 15.5..16) and the tag hanging from it on its wire a
  breath in front of the front's left panel (x 3..7, y 5..11, z 15.6..15.85), cut out where the wire leaves the card's
  sides clear.

packed_storage_barrel is the model with a white shipping label for its tag (the item's, when it carries nothing);
packed_storage_barrel_<tier> its children, the tag in the tier's colours, one for each of the block's tiers. The item
shows its front as the machines' items do (gen_models.FRONT_DISPLAY), and picks its tier's model by
nooktech:packed_tier (what it carries).

The Packing Wrap is a flat icon: three sheets of the kraft fanned. The Cargo Bale is an item only, shown as a whole
block (cube_column: its tied top and bottom alike).

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_packing as s; s.main(g)"
"""

TIERS = ("iron", "gold", "diamond", "netherite", "velarium")
TURN = {"south": {}, "west": {"y": 90}, "north": {"y": 180}, "east": {"y": 270}}


def cube_item(g, name, parent, textures):
    """An item drawn as a block: a model of its own on {@code parent}, its textures by their slots in it."""
    tex = {slot: f"{g.NS}:block/{texture}" for slot, texture in textures.items()}
    tex["particle"] = tex.get("side")
    g.write(g.ASSETS / "models/item" / f"{name}.json", {"parent": parent, "textures": tex})
    g.item(name, f"{g.NS}:item/{name}")


def face(tex, uv):
    return {"texture": tex, "uv": [round(v, 3) for v in uv]}


def box(frm, to, faces):
    return {"from": list(frm), "to": list(to), "faces": faces}


def load():
    """The wrapped load: the paper x and z 0.5..15.5, y 0..15.5; the bands from face to face and up to the top (the one
    along z over the other), the front one stopping under and over the seal so the seal stands to the face; the angles
    from the paper out to the faces; the seal; the tag a breath in front of the paper."""
    side = face("#side", [0.5, 0.5, 15.5, 16])
    els = [box((0.5, 0, 0.5), (15.5, 15.5, 15.5), {"up": face("#top", [0.5, 0.5, 15.5, 15.5]), "north": side, "south": side,
                                                   "east": side, "west": side})]
    els.append(box((0, 0, 7), (16, 15.75, 9), {
        "up": face("#steel_across", [0, 0, 16, 2]),
        "east": face("#steel", [0, 0, 2, 15.75]), "west": face("#steel", [0, 0, 2, 15.75]),
        "north": face("#steel", [2, 0, 3, 15.75]), "south": face("#steel", [2, 0, 3, 15.75])}))
    els.append(box((7, 0, 0), (9, 16, 15.5), {
        "up": face("#steel", [14, 0, 16, 15.5]),
        "north": face("#steel", [0, 0, 2, 16]),
        "east": face("#steel", [2, 0, 3, 16]), "west": face("#steel", [2, 0, 3, 16])}))
    for y0, y1 in ((0, 11), (13, 16)):
        els.append(box((7, y0, 15.5), (9, y1, 16), {
            "south": face("#steel", [0, 16 - y1, 2, 16 - y0]), "up": face("#steel", [14, 15.5, 16, 16]),
            "east": face("#steel", [2, 16 - y1, 2.5, 16 - y0]), "west": face("#steel", [2, 16 - y1, 2.5, 16 - y0])}))
    edge = face("#steel", [11, 0, 11.5, 15.5])
    top = face("#steel", [10, 0, 11, 1])
    for cx in ("w", "e"):
        for cz in ("n", "s"):
            ns, ew = ("north" if cz == "n" else "south"), ("west" if cx == "w" else "east")
            bend_left = (cx == "w") == (cz == "s")
            els.append(box((0 if cx == "w" else 14.5, 0, 0 if cz == "n" else 15.5), (1.5 if cx == "w" else 16, 15.5, 0.5 if cz == "n" else 16), {
                "north": edge, "south": edge, "east": edge, "west": edge, "up": top,
                ns: face("#steel", [9, 0, 10.5, 15.5] if bend_left else [10.5, 0, 9, 15.5]), ew: face("#steel", [9, 0, 9.5, 15.5])}))
            els.append(box((0 if cx == "w" else 15.5, 0, 0.5 if cz == "n" else 14.5), (0.5 if cx == "w" else 16, 15.5, 1.5 if cz == "n" else 15.5), {
                "north": edge, "south": edge, "east": edge, "west": edge, "up": top, ew: face("#steel", [10, 0, 11, 15.5])}))
    els.append(box((6, 11, 15.5), (10, 13, 16), {
        "south": face("#steel", [4, 0, 8, 2]), "up": face("#steel", [4, 3, 8, 3.5]), "down": face("#steel", [4, 5, 8, 5.5]),
        "east": face("#steel", [4, 4, 4.5, 6]), "west": face("#steel", [4, 4, 4.5, 6])}))
    els.append(box((3, 5, 15.6), (7, 11, 15.85), {
        "south": face("#tag", [0, 0, 4, 6]), "east": face("#tag", [3, 0, 3.25, 6]), "west": face("#tag", [0, 0, 0.25, 6])}))
    return els


def packed_block(g):
    ns = f"{g.NS}:block/packed_storage_barrel"
    tex = {"side": f"{ns}_side", "top": f"{ns}_top", "steel": f"{ns}_steel", "steel_across": f"{ns}_steel_across",
           "tag": f"{ns}_tag", "particle": f"{ns}_side"}
    g.block_model("packed_storage_barrel", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                            "textures": tex, "elements": load()})
    for tier in TIERS:
        g.block_model(f"packed_storage_barrel_{tier}", {"parent": ns, "textures": {"tag": f"{ns}_tag_{tier}"}})
    g.blockstate("packed_storage_barrel", {"variants": {
        f"facing={facing},tier={tier}": {"model": f"{ns}_{tier}", **y} for facing, y in TURN.items() for tier in TIERS}})


def packed_item(g):
    """Its item: the kraft-tagged model when it carries nothing, else its tier's, each showing its front."""
    for name in ["packed_storage_barrel"] + [f"packed_storage_barrel_{tier}" for tier in TIERS]:
        g.write(g.ASSETS / "models/item" / f"{name}.json", {"parent": f"{g.NS}:block/{name}", "display": g.FRONT_DISPLAY})

    def model(name):
        return {"type": "minecraft:model", "model": f"{g.NS}:item/{name}"}
    g.write(g.ASSETS / "items/packed_storage_barrel.json", {"model": {
        "type": "minecraft:select", "property": f"{g.NS}:packed_tier",
        "cases": [{"when": tier, "model": model(f"packed_storage_barrel_{tier}")} for tier in TIERS],
        "fallback": model("packed_storage_barrel")}})


def main(g):
    packed_block(g)
    packed_item(g)
    g.flat_item("packing_wrap")
    cube_item(g, "bale", "minecraft:block/cube_column", {"side": "bale_side", "end": "bale_top"})
    print("packing written")

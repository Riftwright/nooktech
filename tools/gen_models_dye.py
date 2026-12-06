"""The Dye Works' blockstate, block models, item model and item definition, run by gen_models.py's main() with that
module.

The Dye Works is the add-on's machine cabinet (gen_models' machine) of Nookworks' dark steel: on its front a round sight
glass in a brass bezel onto its vat, beside it a colour card; on its sides the inlets its benzene and methanol come in at;
on its lid the vat's hatch (tools/textures/gen_tec_dye.py). While it makes a dye, the liquor stands in the glass: a part of
its own laid over the front as Nookworks' lamps are (0.03 off it, under the lamp's 0.05), its pixels the glass's, cut out
round, drawn in greys and tinted the dye's colour (tint index 0: client/DyeWorksTint, from its liquor state). Its item
shows the liquor in, magenta's, so the icon says what it makes.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_dye as s; s.main(g)"
"""
import json

# the colours its liquor stands in the glass for (DyeWorksBlock.Liquor, none aside)
LIQUORS = ("red", "orange", "yellow", "lime", "green", "cyan", "light_blue", "blue", "purple", "magenta", "pink", "brown")
# the item's liquor: magenta dye's colour (DyeColor.MAGENTA's texture diffuse colour)
ITEM_LIQUOR = 0xC74EBD


def main(g):
    ns = g.NS
    g.machine("dye_works", "dye_works_front", "dye_works_side", "dye_works_top", back="dye_works_back")
    # the liquor in the glass: the front's pixels of it (gen_tec_dye's GLASS, the bezel's inside), cut out round
    g.block_model("dye_works_liquor", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                      "textures": {"liquor": f"{ns}:block/dye_works_liquor", "particle": f"{ns}:block/dye_works_side"},
                                      "elements": [{"from": [4, 5, 15.03], "to": [12, 13, 15.03], "name": "liquor",
                                                    "shade_direction_override": "up",
                                                    "faces": {"south": {"texture": "#liquor", "uv": [4, 3, 12, 11], "tintindex": 0}}}]})
    path = g.ASSETS / "blockstates" / "dye_works.json"
    states = json.loads(path.read_text(encoding="utf-8"))
    for facing, turn in g.TURN_SOUTH.items():
        states["multipart"].append({"when": {"facing": facing, "liquor": "|".join(LIQUORS)},
                                    "apply": {"model": f"{ns}:block/dye_works_liquor", **turn}})
    g.blockstate("dye_works", states)
    # its item: the cabinet with liquor standing in the glass, magenta's (a constant tint, as the Electric Sifter's item
    # shows its fines gravel's)
    g.combined("dye_works_item", ("dye_works", "dye_works_liquor"))
    g.write(g.ASSETS / "models/item/dye_works.json", {"parent": f"{ns}:block/dye_works_item", "display": g.FRONT_DISPLAY})
    g.write(g.ASSETS / "items/dye_works.json", {"model": {"type": "minecraft:model", "model": f"{ns}:item/dye_works", "tints": [
        {"type": "minecraft:constant", "value": ITEM_LIQUOR}]}})

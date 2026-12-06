"""The cauldrons of the add-on's own liquids (dev.nooktech.cauldron.TecCauldrons): their blockstates and block models, run
by gen_models.py's main() with that module.

Each is vanilla's cauldron templates holding the liquid's own still texture - the one its fluid model draws it with
(client.TecLiquids), untinted as it is: the surface the Liquid Cauldron's renderer draws for a liquid (client.
LiquidCauldronRenderer: its still texture and tint, at a level's height), here in the block's own model as Nookworks
draws its methanol cauldron, at 9, 12 and 15 pixels as the templates have them. Translucent: benzene is nearly clear.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_cauldrons as s; s.main(g)"
"""

LIQUIDS = ("coal_tar", "creosote_oil", "benzene")


def main(g):
    ns = g.NS
    for liquid in LIQUIDS:
        name = f"{liquid}_cauldron"
        variants = {}
        for level, suffix in ((1, "level1"), (2, "level2"), (3, "full")):
            model = f"{name}_{suffix}"
            g.block_model(model, {"parent": f"minecraft:block/template_cauldron_{suffix}", "render_type": "minecraft:translucent",
                                  "textures": {"bottom": "minecraft:block/cauldron_bottom", "content": f"{ns}:block/{liquid}_still",
                                               "inside": "minecraft:block/cauldron_inner", "particle": "minecraft:block/cauldron_side",
                                               "side": "minecraft:block/cauldron_side", "top": "minecraft:block/cauldron_top"}})
            variants[f"level={level}"] = {"model": f"{ns}:block/{model}"}
        g.blockstate(name, {"variants": variants})
    print("liquid cauldrons written")

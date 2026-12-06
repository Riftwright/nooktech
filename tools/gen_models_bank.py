"""The Data Bank's blockstate, block models, item model and item definition.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}. A machine cabinet as Nookworks'
are (g.machine): turned by its facing, its front the tape window, its lit front - while it has power - the same window
with its reels turning (an animated texture) and Nookworks' status lamp lit over it.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_bank as s; s.main(g)"
"""


def main(g):
    g.machine("mob_data_bank", "mob_data_bank_front", "mob_data_bank_side", "mob_data_bank_top", lit_front="mob_data_bank_front_lit")
    # its item with its reels lit, as the Storage Terminal's shows its screen: dark, it was one of four near-alike black
    # cubes in a slot - the Battery, the Block Breaker and Placer (r21 review, L-ic23-2)
    g.block_model("mob_data_bank_item", {"parent": f"{g.NS}:block/mob_data_bank",
                                         "textures": {"south": f"{g.NS}:block/mob_data_bank_front_lit"}})
    g.front_item("mob_data_bank", f"{g.NS}:block/mob_data_bank_item")

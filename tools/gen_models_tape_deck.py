"""The Tape Deck's blockstate, block models and item model.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}: its helpers and folders are used
through it, so what is written here is written as its own is.

A reel-to-reel player on a lower cabinet (eleven pixels high, as the Woodcutter's), its meters, knob and keys on the
front - the meters' levels flickering while it plays (a lit front, an animated texture). On its lid the head at the
front edge, the tape running to it from the left-hand reel's near side, across its face and back to the right-hand
reel. The reels lie flat, each a pixel circle of two crossed boxes (as the Wire Drawer's capstans), a model of their own
turning while it plays.
"""

TOP = 11  # its lower cabinet's height: its elevations' rows 5..15 (tools/textures/gen_tec_tape_deck.py's DECK_LOW)
# the reels' middles on its lid (x, z), and how high they stand: the tape wound on the reel, the flange over it
REELS = ((4, 5), (12, 5))
REEL_H = 2
# the tape's runs: down from each reel's near side (x of its inner face) to the head, and across the head's back
TAPE_FRONT = 12      # where it crosses the head's back (z)
TAPE_T = 0.25        # the tape's thickness


def reel(cx, cz):
    """A reel lying at ({@code cx}, {@code cz}): two crossed boxes six across, its top the flange, its sides the flange's
    edge over the tape wound on it (gen_tec_tape_deck.py's reel)."""
    els = []
    for hx, hz in ((3, 2), (2, 3)):
        across_x, across_z = [3 - hx, 6, 3 + hx, 8], [3 - hz, 6, 3 + hz, 8]
        els.append({"from": [cx - hx, TOP, cz - hz], "to": [cx + hx, TOP + REEL_H, cz + hz], "name": "reel", "faces": {
            "north": {"texture": "#reel", "uv": across_x}, "south": {"texture": "#reel", "uv": across_x},
            "east": {"texture": "#reel", "uv": across_z}, "west": {"texture": "#reel", "uv": across_z},
            "up": {"texture": "#reel", "uv": [3 - hx, 3 - hz, 3 + hx, 3 + hz]}}})
    return els


def tape_and_head():
    """
    The tape and the head. The tape runs as high as the tape wound on the reels (a pixel over the lid), from each reel's
    inner side where it leaves the reel (x 7 and 9, the reels' crossed boxes ending at z 7 there) forward to the head and
    across its back; its faces against the head and the lid are left off (they stand in theirs). The head: a steel block
    with a brass top, its gap where the tape runs.
    """
    p = "#parts"
    z0 = REELS[0][1] + 2
    run = TAPE_FRONT + TAPE_T - z0
    side = {"texture": p, "uv": [0, 0, run, 1]}
    edge = {"texture": p, "uv": [6, 0, 6 + TAPE_T, run]}
    end = {"texture": p, "uv": [0, 0, TAPE_T, 1]}
    els = []
    for x0 in (7, 9 - TAPE_T):
        els.append({"from": [x0, TOP, z0], "to": [x0 + TAPE_T, TOP + 1, TAPE_FRONT + TAPE_T], "name": "tape",
                    "faces": {"east": side, "west": side, "up": edge, "north": end}})
    across = 9 - TAPE_T - (7 + TAPE_T)
    els.append({"from": [7 + TAPE_T, TOP, TAPE_FRONT], "to": [9 - TAPE_T, TOP + 1, TAPE_FRONT + TAPE_T], "name": "tape",
                "faces": {"north": {"texture": p, "uv": [0, 0, across, 1]},
                          "up": {"texture": p, "uv": [6, 0, 6 + across, TAPE_T]}}})
    z1 = TAPE_FRONT + TAPE_T
    els.append({"from": [7, TOP, z1], "to": [9, TOP + 2, 14], "name": "head", "faces": {
        "up": {"texture": p, "uv": [8, 0, 10, 14 - z1]}, "south": {"texture": p, "uv": [10, 0, 12, 2]},
        "north": {"texture": p, "uv": [10, 0, 12, 2]}, "east": {"texture": p, "uv": [12, 0, 12 + 14 - z1, 2]},
        "west": {"texture": p, "uv": [12, 0, 12 + 14 - z1, 2]}}})
    return els


def main(g):
    ns = g.NS
    name = "tape_deck"
    textures = {"south": f"{ns}:block/{name}_front", "side": f"{ns}:block/{name}_side", "up": f"{ns}:block/{name}_top",
                "parts": f"{ns}:block/{name}_parts"}
    g.low_machine(name, textures, tape_and_head(), h=TOP, lit_front=f"{ns}:block/{name}_front_lit",
                  parts=(({"running": "false"}, f"{name}_reels"), ({"running": "true"}, f"{name}_reels_turning")))
    for part, texture in ((f"{name}_reels", f"{ns}:block/{name}_reel"), (f"{name}_reels_turning", f"{ns}:block/{name}_reel_turning")):
        g.block_model(part, {"parent": "minecraft:block/block", "textures": {"reel": texture, "particle": texture},
                             "elements": [e for cx, cz in REELS for e in reel(cx, cz)]})
    # its item: the deck and its reels, as one model
    g.combined(f"{name}_item", (name, f"{name}_reels"))
    g.front_item(name, f"{ns}:block/{name}_item")

"""The Powered Loom's blockstate, block models and item model.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}: its helpers and folders are used
through it, so what is written here is written as its own is.

A lower cabinet (eleven pixels high, as the Woodcutter's), spools of dyed thread behind the front's window; on its lid a
small loom: two posts at the back joined by a beam across their tops, the warp beam between them, the warp running
forward under the reed - its brass bar on two uprights - to the woven cloth and the cloth roll at the front, on its
bearings. The warp and cloth are a model of their own, the shuttle passing to and fro across the warp while it works (an
animated texture, as the Woodcutter's blade).
"""

TOP = 11  # its lower cabinet's height: its elevations' rows 5..15 (tools/textures/gen_tec_loom.py's LOOM_LOW)


def uv(u, v, w, h):
    """A swatch of the frame sheet (gen_tec_loom.py's (u, v, width, height)) as a face's UV."""
    return [u, v, u + w, v + h]


# the swatches, as tools/textures/gen_tec_loom.py lays them out
POST_SIDE, POST_TOP = uv(0, 0, 2, 5), uv(2, 0, 2, 2)
BEAM_SIDE, BEAM_TOP = uv(4, 0, 8, 1), uv(4, 1, 8, 1)
WARP_SIDE, WARP_TOP = uv(4, 2, 8, 2), uv(4, 4, 8, 2)
CLOTH_SIDE, CLOTH_TOP = uv(4, 6, 8, 2), uv(4, 8, 8, 2)
REED_POST, REED_POST_TOP = uv(0, 6, 1, 3.5), uv(1, 6, 1, 1)
REED_BAR_SIDE, REED_BAR_TOP = uv(2, 10, 10, 0.5), uv(2, 11, 10, 1)
COMB, COMB_TOP = uv(4, 12, 8, 1.5), uv(4, 14, 8, 0.5)
BEARING_END, BEARING_FACE, BEARING_TOP = uv(12, 0, 2, 2), uv(12, 2, 1, 2), uv(13, 2, 1, 2)


def box(frm, to, name, tex, **faces):
    """An element whose faces each take the given UV of {@code tex}."""
    return {"from": frm, "to": to, "name": name, "faces": {d: {"texture": tex, "uv": u} for d, u in faces.items()}}


def loom():
    """The loom's frame, its rolls and its reed."""
    f = "#frame"
    els = []
    for x in (2, 12):
        els.append(box([x, TOP, 2], [x + 2, 16, 4], "post", f, north=POST_SIDE, south=POST_SIDE, east=POST_SIDE,
                       west=POST_SIDE, up=POST_TOP))
    els.append(box([4, 15, 2.5], [12, 16, 3.5], "beam", f, north=BEAM_SIDE, south=BEAM_SIDE, up=BEAM_TOP, down=BEAM_TOP))
    els.append(box([4, TOP + 1, 2], [12, TOP + 3, 4], "warp beam", f, north=WARP_SIDE, south=WARP_SIDE, up=WARP_TOP,
                   down=WARP_TOP))
    for x in (3, 12):
        els.append(box([x, TOP, 8], [x + 1, 14.5, 9], "reed upright", f, north=REED_POST, south=REED_POST,
                       east=REED_POST, west=REED_POST))
    els.append(box([3, 14.5, 8], [13, 15, 9], "reed bar", f, north=REED_BAR_SIDE, south=REED_BAR_SIDE,
                   east=uv(2, 10, 1, 0.5), west=uv(2, 10, 1, 0.5), up=REED_BAR_TOP, down=REED_BAR_TOP))
    els.append(box([4, TOP + 2, 8.25], [12, 14.5, 8.75], "reed", f, north=COMB, south=COMB))
    els.append(box([4, TOP, 12], [12, TOP + 2, 14], "cloth roll", f, north=CLOTH_SIDE, south=CLOTH_SIDE, up=CLOTH_TOP))
    for x in (3, 12):
        els.append(box([x, TOP, 12], [x + 1, TOP + 2, 14], "roll bearing", f, north=BEARING_FACE, south=BEARING_FACE,
                       east=BEARING_END, west=BEARING_END, up=BEARING_TOP))
    return els


def warp():
    """The warp and the woven cloth, a sheet from the warp beam to the cloth roll, its top in the block's own pixels.
    Its ends against the rolls are left off (they stand in the rolls' faces)."""
    edge = [0, 14, 8, 14.5]
    return [box([4, TOP + 1.5, 4], [12, TOP + 2, 12], "warp", "#warp", up=[4, 4, 12, 12], down=[4, 4, 12, 12],
                east=edge, west=edge)]


def main(g):
    ns = g.NS
    name = "powered_loom"
    textures = {"south": f"{ns}:block/{name}_front", "side": f"{ns}:block/{name}_side", "up": f"{ns}:block/{name}_top",
                "frame": f"{ns}:block/{name}_frame"}
    g.low_machine(name, textures, loom(), h=TOP,
                  parts=(({"running": "false"}, f"{name}_warp"), ({"running": "true"}, f"{name}_warp_weaving")),
                  arm=g.arm_frame(TOP))
    for part in (f"{name}_warp", f"{name}_warp_weaving"):
        texture = f"{ns}:block/{part}"
        g.block_model(part, {"parent": "minecraft:block/block", "textures": {"warp": texture, "particle": texture},
                             "elements": warp()})
    # its item: the loom and its warp, as one model
    g.combined(f"{name}_item", (name, f"{name}_warp"))
    g.front_item(name, f"{ns}:block/{name}_item")

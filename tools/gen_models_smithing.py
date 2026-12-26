"""The Powered Smithing Table's blockstate, block models and item model.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}: its helpers and folders are used
through it, so what is written here is written as its own is.

A lower cabinet (eleven pixels high, as the Woodcutter's), its forge behind the front's window, glowing while it works
(a lit front); on its lid a small anvil - foot, waist, face and horn - and behind it a power hammer: a post with a brass
drive housing round it, an arm reaching forward over the anvil and the hammer's head at its end. The workpiece on the
anvil is a model of its own, glowing and pulsing while the machine works (an animated texture, as the Woodcutter's blade).
"""

TOP = 11  # its lower cabinet's height: its elevations' rows 5..15 (tools/textures/gen_tec_smithing.py's SMITHING_LOW)


def uv(u, v, w, h):
    """A swatch of the fittings sheet (gen_tec_smithing.py's (u, v, width, height)) as a face's UV."""
    return [u, v, u + w, v + h]


# the swatches, as tools/textures/gen_tec_smithing.py lays them out
FACE_SIDE, FACE_END, FACE_TOP = uv(0, 0, 8, 1), uv(8, 0, 4, 1), uv(0, 1, 8, 4)
WAIST_SIDE, HORN, HORN_TOP = uv(12, 0, 2, 1), uv(14, 0, 2, 1), uv(15, 1, 1, 2)
FOOT_SIDE, FOOT_END, FOOT_TOP = uv(8, 1, 6, 1), uv(8, 2, 4, 1), uv(8, 3, 6, 4)
ARM_TOP, ARM_SIDE = uv(14, 3, 1, 4), uv(0, 12, 4, 1)
POST_SIDE, POST_TOP = uv(0, 6, 2, 5), uv(2, 6, 2, 2)
COLLAR_SIDE, COLLAR_TOP = uv(4, 6, 3, 1), uv(4, 7, 3, 3)
HEAD_SIDE, HEAD_TOP, HEAD_FACE = uv(8, 8, 3, 1), uv(8, 9, 3, 3), uv(11, 9, 3, 3)
FACE_DOWN = uv(4, 12, 8, 4)


def box(frm, to, name, tex, **faces):
    """An element whose faces each take the given UV of {@code tex}."""
    return {"from": frm, "to": to, "name": name, "faces": {d: {"texture": tex, "uv": u} for d, u in faces.items()}}


def fittings():
    """The anvil and the power hammer."""
    f = "#fittings"
    return [
        box([5, TOP, 7], [11, TOP + 1, 11], "anvil foot", f, north=FOOT_SIDE, south=FOOT_SIDE, east=FOOT_END,
            west=FOOT_END, up=FOOT_TOP),
        box([7, TOP + 1, 8], [9, TOP + 2, 10], "anvil waist", f, north=WAIST_SIDE, south=WAIST_SIDE, east=WAIST_SIDE,
            west=WAIST_SIDE),
        box([4, TOP + 2, 7], [12, TOP + 3, 11], "anvil face", f, north=FACE_SIDE, south=FACE_SIDE, east=FACE_END,
            west=FACE_END, up=FACE_TOP, down=FACE_DOWN),
        box([3, TOP + 2, 8], [4, TOP + 3, 10], "anvil horn", f, west=HORN, north=uv(14, 0, 1, 1), south=uv(14, 0, 1, 1),
            up=HORN_TOP, down=HORN_TOP),
        box([7, TOP, 1.5], [9, 16, 3.5], "hammer post", f, north=POST_SIDE, south=POST_SIDE, east=POST_SIDE,
            west=POST_SIDE, up=POST_TOP),
        box([6.5, TOP + 2, 1], [9.5, TOP + 3, 4], "hammer housing", f, north=COLLAR_SIDE, south=COLLAR_SIDE,
            east=COLLAR_SIDE, west=COLLAR_SIDE, up=COLLAR_TOP, down=COLLAR_TOP),
        box([7.5, 15, 3.5], [8.5, 16, 7.5], "hammer arm", f, east=ARM_SIDE, west=ARM_SIDE, up=ARM_TOP, down=ARM_TOP),
        box([6.5, 15, 7.5], [9.5, 16, 10.5], "hammer head", f, north=HEAD_SIDE, south=HEAD_SIDE, east=HEAD_SIDE,
            west=HEAD_SIDE, up=HEAD_TOP, down=HEAD_FACE),
    ]


def workpiece(hot):
    """The workpiece lying across the anvil's face under the hammer; hot, it glows."""
    e = box([6, TOP + 3, 8.5], [10, TOP + 3.5, 9.5], "workpiece", "#work", up=[0, 0, 4, 1], north=[0, 1, 4, 1.5],
            south=[0, 1, 4, 1.5], east=[4, 0, 5, 0.5], west=[4, 0, 5, 0.5])
    if hot:
        e["shade_direction_override"] = "up"
        e["light_emission"] = 10
    return [e]


def main(g):
    ns = g.NS
    name = "powered_smithing_table"
    textures = {"south": f"{ns}:block/{name}_front", "side": f"{ns}:block/{name}_side", "up": f"{ns}:block/{name}_top",
                "fittings": f"{ns}:block/{name}_fittings"}
    g.low_machine(name, textures, fittings(), h=TOP, lit_front=f"{ns}:block/{name}_front_lit",
                  parts=(({"running": "false"}, f"{name}_work"), ({"running": "true"}, f"{name}_work_hot")),
                  # its back beam stops either side of the hammer's post, which stands up to the top through it
                  arm=g.arm_frame(TOP, (("north", 0, 7, 2), ("north", 9, 16, 2), ("south", 0, 16, 2), ("west", 2, 14, 2), ("east", 2, 14, 2))))
    for part, hot in ((f"{name}_work", False), (f"{name}_work_hot", True)):
        texture = f"{ns}:block/{part}"
        g.block_model(part, {"parent": "minecraft:block/block", "textures": {"work": texture, "particle": texture},
                             "elements": workpiece(hot)})
    # its item: the table, its anvil and hammer, the cold workpiece, as one model
    g.combined(f"{name}_item", (name, f"{name}_work"))
    g.front_item(name, f"{ns}:block/{name}_item")

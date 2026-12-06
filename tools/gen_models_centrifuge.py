"""The Centrifuge's blockstate, block models, rotor model, item models and item definitions; its Velarium Dust's
item.

Run by tools/gen_models.py at the end of its main(), handed that script as {@code g}: its helpers and folders are used
through it, so what is written here is written as its own is.

The Centrifuge is a lower cabinet ten pixels high (as the Pumpkin Carver's: tools/textures/gen_tec_centrifuge.py's
CENTRIFUGE_LOW), its front to the south, and on its lid a square steel bowl, a brass rim round its top, the spindle
standing in its middle; in the bowl the rotor, drawn by client/CentrifugeRenderer, which spins it about the bowl's middle:
its brass hub on the spindle and four polished arms, each holding a swing-out bucket. Every corner of a bucket stays half
a pixel or more inside the bowl's walls whichever way the rotor stands (the farthest, 4.67 pixels from the middle, against
the walls' 5).

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_centrifuge as s; s.main(g)"
"""

TOP = 10  # the cabinet's height
BOWL_TOP = 14
SIDES = ("north", "east", "south", "west")
# a box turned a quarter round the block's middle, seen from above clockwise (+x to +z): each face to the next side
TURN = {"north": "east", "east": "south", "south": "west", "west": "north", "up": "up", "down": "down"}


def bowl():
    """The bowl's four walls, a pixel thick from 2 to 14 across: outside, the wall's steel under its brass rim; inside, in
    shadow; on top, the rim. And the spindle in its middle, which the rotor's hub sits on."""
    wall = lambda u0, u1: {"outside": {"texture": "#bowl", "uv": [u0, 0, u1, 4]}, "inside": {"texture": "#bowl", "uv": [u0, 4, u1, 8]},
                           "rim": {"texture": "#bowl", "uv": [u0, 8, u1, 9]}}
    els = []
    for frm, to, out, inn in (([2, TOP, 2], [14, BOWL_TOP, 3], "north", "south"), ([2, TOP, 13], [14, BOWL_TOP, 14], "south", "north"),
                              ([2, TOP, 3], [3, BOWL_TOP, 13], "west", "east"), ([13, TOP, 3], [14, BOWL_TOP, 13], "east", "west")):
        along_x = to[0] - frm[0] > 1
        u0, u1 = (frm[0], to[0]) if along_x else (frm[2], to[2])
        w = wall(u0, u1)
        ends = [d for d in SIDES if d not in (out, inn)]
        faces = {out: w["outside"], inn: w["inside"], "up": w["rim"]}
        for d in ends:
            faces[d] = {"texture": "#bowl", "uv": [0, 0, 1, 4]}
        els.append({"from": frm, "to": to, "name": "bowl wall", "faces": faces})
    els.append({"from": [7, TOP, 7], "to": [9, TOP + 0.5, 9], "name": "spindle", "faces": {
        **{d: {"texture": "#rotor", "uv": [8, 8, 10, 9]} for d in SIDES}, "up": {"texture": "#rotor", "uv": [8, 8, 10, 10]}}})
    return els


def turned(element, quarters):
    """{@code element} (a box) turned {@code quarters} quarter turns round the block's middle, clockwise from above."""
    e = {"from": list(element["from"]), "to": list(element["to"]), "name": element["name"], "faces": dict(element["faces"])}
    for _ in range(quarters):
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        e["from"], e["to"] = [16 - z1, y0, x0], [16 - z0, y1, x1]
        e["faces"] = {TURN[d]: face for d, face in e["faces"].items()}
    return e


def rotor():
    """The rotor, drawn facing south as the block is: the hub on the spindle, its cap's nut on top; an arm and a bucket
    to the east, and the same three times round. Every face one texel to a pixel (gen_tec_centrifuge.py's rotor sheet):
    the hub's cap its own three-pixel picture; a bucket's top plain pale steel, its dark mouth a face of its own laid on
    it a hair proud, half a pixel in from each edge, so the rim shows all round at the bucket's size. A bucket's top and
    mouth are each one flat tone, so they read the same on the buckets turned a quarter (whose faces lie across)."""
    hub = {"from": [6.5, TOP + 0.5, 6.5], "to": [9.5, 13, 9.5], "name": "hub", "faces": {
        **{d: {"texture": "#rotor", "uv": [8, 0, 11, 2.5]} for d in SIDES}, "up": {"texture": "#rotor", "uv": [0, 0, 3, 3]},
        "down": {"texture": "#rotor", "uv": [8, 8, 11, 11]}}}
    arm = {"from": [9.5, 12, 7.5], "to": [10.75, 12.5, 8.5], "name": "arm", "faces": {
        "north": {"texture": "#rotor", "uv": [8, 4, 9.25, 4.5]}, "south": {"texture": "#rotor", "uv": [8, 4, 9.25, 4.5]},
        "up": {"texture": "#rotor", "uv": [8, 4, 9.25, 5]}, "down": {"texture": "#rotor", "uv": [8, 6, 9.25, 7]}}}
    bucket = {"from": [10.75, 10.75, 6.75], "to": [12.5, 12.75, 9.25], "name": "bucket", "faces": {
        "north": {"texture": "#rotor", "uv": [0, 8, 1.75, 10]}, "south": {"texture": "#rotor", "uv": [0, 8, 1.75, 10]},
        "east": {"texture": "#rotor", "uv": [0, 8, 2.5, 10]}, "west": {"texture": "#rotor", "uv": [0, 8, 2.5, 10]},
        "up": {"texture": "#rotor", "uv": [0, 12, 1.75, 14.5]}, "down": {"texture": "#rotor", "uv": [8, 8, 9.75, 10.5]}}}
    proud = 0.02
    mouth = {"from": [11.25, 12.75 + proud, 7.25], "to": [12.0, 12.75 + proud, 8.75], "name": "bucket mouth", "faces": {
        "up": {"texture": "#rotor", "uv": [2, 12, 2.75, 13.5]}}}
    return [hub] + [turned(part, q) for q in range(4) for part in (arm, bucket, mouth)]


def main(g):
    ns = g.NS
    textures = {"south": f"{ns}:block/centrifuge_front", "side": f"{ns}:block/centrifuge_side", "up": f"{ns}:block/centrifuge_top",
                "bowl": f"{ns}:block/centrifuge_bowl", "rotor": f"{ns}:block/centrifuge_rotor"}
    g.low_machine("centrifuge", textures, bowl(), h=TOP, arm=g.arm_frame(TOP))
    rotor_textures = {"rotor": f"{ns}:block/centrifuge_rotor", "particle": f"{ns}:block/centrifuge_rotor"}
    g.block_model("centrifuge_rotor", {"parent": "minecraft:block/block", "textures": rotor_textures, "elements": rotor()})
    # its item: the cabinet, its bowl and the rotor standing in it, as one model
    g.combined("centrifuge_item", ("centrifuge", "centrifuge_rotor"))
    g.front_item("centrifuge", f"{ns}:block/centrifuge_item")
    g.flat_item("velarium_dust")

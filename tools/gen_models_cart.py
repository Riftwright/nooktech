"""The Hand Truck (dev.nooktech.cart.HandTruck): the models its renderer draws (client/HandTruckRenderer) and its item's
definition, run by gen_models.py's main() with that module.

Drawn as the truck stands parked, its toe plate forward to the south (+z, the way it faces), its middle - the middle of
the load it carries - at the model's (8, 0, 8): a load stands on the toe plate a pixel up, a block across, its back to
the frame. The frame is two upright steel rails at the load's back, 1.5 pixels square, from the plate up to 20 pixels,
joined by three cross bars, and over them a loop handle bent back two pixels, its grip in the tyres' rubber; at their
foot the toe plate, fourteen pixels across and ten deep, its tread plate up. Behind the rails' foot a bracket on each
runs back to the axle, which carries the wheels outside the rails and clear of the load: hand_truck_wheel, drawn by
itself about its middle (8, 8, 8) so the renderer turns it as it rolls - eight pixels across in the tyres' black rubber,
a disc stepped as a pixel circle is (three boxes, each a little thinner than the one over it, so no two faces lie in
one plane), its face a pressed steel disc in the tyre's ring, a small hub out over it each side. The renderer sets the axle at (the model's) y 4, z -4 - its tyres
touching the ground under it, as the plate does - and tilts the whole back about it while it is pushed.

Its item is a flat icon (tools/textures/gen_tec_cart.py).

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_cart as s; s.main(g)"
"""

# the axle, in the frame model's pixels: the renderer turns the wheels about it, and tilts the truck back about it
AXLE_Y = 4.0
AXLE_Z = -4.0
# the rails' depth (their front flush with the load's back, z 0) and their columns
RAIL_Z = (-1.75, -0.25)
RAILS = ((2.0, 3.5), (12.5, 14.0))
RAIL_TOP = 20.0


def fit(frm, to, faces, uv_of=None):
    """A box from {@code frm} to {@code to} with its {@code faces} ({face: texture}), each face's uv its own size in
    pixels, taken from the box's place in the model (so a sheet's grain runs on across the boxes it is cut for) or from
    {@code uv_of} (a face's own [u0, v0] origin)."""
    (x0, y0, z0), (x1, y1, z1) = frm, to
    size = {"north": (x1 - x0, y1 - y0), "south": (x1 - x0, y1 - y0), "east": (z1 - z0, y1 - y0), "west": (z1 - z0, y1 - y0),
            "up": (x1 - x0, z1 - z0), "down": (x1 - x0, z1 - z0)}
    place = {"north": (x0, 16 - y1), "south": (x0, 16 - y1), "east": (z0, 16 - y1), "west": (z0, 16 - y1), "up": (x0, z0), "down": (x0, z0)}
    out = {}
    for d, tex in faces.items():
        w, h = size[d]
        u, v = (uv_of or {}).get(d, place[d])
        u = min(max(u, 0), 16 - w)
        v = min(max(v, 0), 16 - h)
        out[d] = {"texture": tex, "uv": [round(u, 3), round(v, 3), round(u + w, 3), round(v + h, 3)]}
    return {"from": list(frm), "to": list(to), "faces": out}


ALL = ("north", "east", "south", "west", "up", "down")


def every(tex, but=()):
    return {d: tex for d in ALL if d not in but}


def frame(g):
    ns = g.NS
    tex = {"steel": f"{ns}:block/hand_truck_steel", "plate": f"{ns}:block/hand_truck_plate", "rubber": f"{ns}:block/hand_truck_tyre",
           "particle": f"{ns}:block/hand_truck_steel"}
    els = []
    z0, z1 = RAIL_Z
    # the toe plate, its tread up, and a lip along its front edge
    els.append(fit([1, 0, z1], [15, 1, 10], {"up": "#plate", "down": "#steel", "north": "#steel", "south": "#steel", "east": "#steel",
                                             "west": "#steel"}))
    els.append(fit([1, 1, 9.25], [15, 1.75, 10], every("#steel", but=("down",))))
    # the rails, from the plate up
    for x0, x1 in RAILS:
        els.append(fit([x0, 0, z0], [x1, RAIL_TOP, z1], every("#steel")))
    # three cross bars between them
    for y in (6.0, 11.0, 15.5):
        els.append(fit([RAILS[0][1], y, z0 + 0.25], [RAILS[1][0], y + 1.0, z1 - 0.25], every("#steel", but=("east", "west"))))
    # the loop handle: each rail's top bent back two pixels, a grip across their ends in rubber
    for x0, x1 in RAILS:
        els.append(fit([x0, RAIL_TOP - 1.5, z0 - 2.0], [x1, RAIL_TOP, z0], every("#steel", but=("south",))))
    els.append(fit([RAILS[0][0] - 0.5, RAIL_TOP - 1.75, z0 - 2.25], [RAILS[1][1] + 0.5, RAIL_TOP + 0.25, z0 - 0.75], every("#rubber")))
    # the brackets from the rails' foot back to the axle, and the axle across, out to the wheels
    for x0, x1 in RAILS:
        els.append(fit([x0, AXLE_Y - 1.0, AXLE_Z - 0.75], [x1, AXLE_Y + 1.0, z0], every("#steel")))
    els.append(fit([0.25, AXLE_Y - 0.5, AXLE_Z - 0.5], [15.75, AXLE_Y + 0.5, AXLE_Z + 0.5], every("#steel")))
    g.write(g.ASSETS / "models/item/hand_truck_frame.json", {"parent": "minecraft:block/block", "textures": tex, "elements": els})


def wheel(g):
    ns = g.NS
    tex = {"tyre": f"{ns}:block/hand_truck_tyre", "face": f"{ns}:block/hand_truck_wheel", "steel": f"{ns}:block/hand_truck_steel",
           "particle": f"{ns}:block/hand_truck_tyre"}
    els = []
    # a pixel circle eight across: tall and narrow, square, wide and low - each a little thinner than the one before
    for (y0, y1, z0, z1), half in (((4, 12, 6, 10), 1.0), ((5, 11, 5, 11), 0.95), ((6, 10, 4, 12), 0.9)):
        faces = {d: "#tyre" for d in ("north", "south", "up", "down")}
        faces |= {"east": "#face", "west": "#face"}
        els.append(fit([8 - half, y0, z0], [8 + half, y1, z1], faces))
    # the hub, out over the tyre each side
    els.append(fit([6.6, 6.75, 6.75], [9.4, 9.25, 9.25], every("#steel")))
    g.write(g.ASSETS / "models/item/hand_truck_wheel.json", {"parent": "minecraft:block/block", "textures": tex, "elements": els})


def item(g):
    g.write(g.ASSETS / "models/item/hand_truck.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{g.NS}:item/hand_truck"}})
    g.write(g.ASSETS / "items/hand_truck.json", {"model": {"type": "minecraft:model", "model": f"{g.NS}:item/hand_truck"}})


def main(g):
    frame(g)
    wheel(g)
    item(g)
    print("hand truck written")

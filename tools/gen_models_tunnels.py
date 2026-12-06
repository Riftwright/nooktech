"""The Sorting Tunnels (dev.nooktech.conveyor.SortingTunnelBlock): their blockstates, block models, item models and item
definitions, run by gen_models.py's main() with that module.

A tunnel is a length of Conveyor Belt, drawn facing north (carrying north) as the belt is: its ends are the belt's own
parts (joined or drummed as what is round it has them, the moving belt's texture sliding at its run's speed, its
drums' hubs turned by the ConveyorBeltRenderer), its middle the belt's without its rails. Over its middle half stands
the hood: a pillar at each corner of it, from the frame's foot up past the belt, and a roof on them five pixels over
an item lying on the belt's top - an item stands upright as it is drawn, bobbing, half a block tall, so a roof at the
block's top would cut through every one passing under it. Between each side's pillars the rail gives way to a sill
flush with the belt's top: the outlet, which what the tunnel turns aside slides out over - or, where a drive meets that
side (a Motor's shaft, a Drive Wheel's axle, a line of Shafts), the belt's own bearing housing bolted across it over the
pillars, the outlet closed (SortingTunnelBlockEntity#takes; the user, 2026-11-29). Its ends and sides are open:
what rides through shows as in any tunnel, only its roof over it. The hood in the steel of the Nookworks sorter it
follows (tools/textures/gen_tec_tunnel.py); the roof's louvres and the sorter's mark on it, the Precision's lamp lit.

Its item: a lone tunnel, drummed at both ends, seen as the belt's item is.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools']; import gen_models as g, gen_models_tunnels as s; s.main(g)"
"""

TUNNELS = ("sorting_tunnel", "precision_sorting_tunnel", "splitter_tunnel", "precision_splitter_tunnel")
# the hood, in pixels: its pillars and outlets along the belt, the roof's underside and top
PILLARS = ((4, 5.5), (10.5, 12))
OUTLET = (5.5, 10.5)
ROOF = (21, 22)


def belt(g, running):
    """The tunnel's belt along its middle: the belt's own, its rails left out (the hood's pillars and sills stand there)."""
    ns = g.NS
    moving = "_moving" if running else ""
    g.block_model("sorting_tunnel_belt" + ("_running" if running else ""), {
        "parent": "minecraft:block/block",
        "textures": {"belt": f"{ns}:block/conveyor_belt{moving}", "rail": f"{ns}:block/conveyor_rail", "particle": f"{ns}:block/conveyor_belt"},
        "elements": [{"from": [2, g.BELT_LOW, 1], "to": [14, g.BELT_TOP, 15], "name": "belt", "faces": {
            "up": {"texture": "#belt", "uv": [2, 1, 14, 15]}, "down": {"texture": "#rail", "uv": [2, 1, 14, 15]},
            "north": {"texture": "#belt", "uv": [2, 4, 14, 0]}, "south": {"texture": "#belt", "uv": [2, 0, 14, 4]}}}]})


def housing(g, name):
    """The hood over the tunnel's middle: four pillars, a sill in each outlet, and the roof."""
    ns = g.NS
    low, top = g.RAIL_LOW, ROOF[0]
    elements = []
    for x0 in (0, 14):
        outer = "west" if x0 == 0 else "east"
        inner = "east" if x0 == 0 else "west"
        for z0, z1 in PILLARS:
            side = {"texture": "#frame", "uv": [0, 0, 2, top - low]}
            end = {"texture": "#frame", "uv": [0, 0, z1 - z0, top - low]}
            elements.append({"from": [x0, low, z0], "to": [x0 + 2, top, z1], "name": "pillar", "faces": {
                outer: dict(side), inner: dict(side), "north": dict(end), "south": dict(end),
                "down": {"texture": "#frame", "uv": [0, 14, 2, 15.5]}}})
        # the sill: the outlet's floor, flush with the belt's top, its face the frame's steel
        z0, z1 = OUTLET
        elements.append({"from": [x0, low, z0], "to": [x0 + 2, g.BELT_TOP, z1], "name": "sill", "faces": {
            "up": {"texture": "#frame", "uv": [4, 1, 6, 1 + z1 - z0]}, outer: {"texture": "#frame", "uv": [4, 6, 4 + z1 - z0, 6 + g.BELT_TOP - low]},
            "down": {"texture": "#frame", "uv": [8, 1, 10, 1 + z1 - z0]}}})
    z0, z1 = PILLARS[0][0], PILLARS[1][1]
    elements.append({"from": [0, ROOF[0], z0], "to": [16, ROOF[1], z1], "name": "roof", "faces": {
        "up": {"texture": "#roof", "uv": [0, 4, 16, 12]}, "down": {"texture": "#frame", "uv": [4, 2, 12, 14], "rotation": 90},
        "north": {"texture": "#roof", "uv": [0, 3, 16, 4]}, "south": {"texture": "#roof", "uv": [0, 3, 16, 4]},
        "east": {"texture": "#roof", "uv": [4, 3, 12, 4]}, "west": {"texture": "#roof", "uv": [4, 3, 12, 4]}}})
    g.block_model(f"{name}_housing", {"parent": "minecraft:block/block", "textures": {
        "frame": f"{ns}:block/{name}_frame", "roof": f"{ns}:block/{name}_roof", "particle": f"{ns}:block/{name}_roof"},
        "elements": elements})


def blockstate(g, name):
    """The belt's parts as a flat, straight belt's (a tunnel is never a slope or a corner), the hood, and the belt's bearing
    housing where a drive meets a side."""
    ns = g.NS
    parts = []
    for facing, turn in g.TURN_NORTH.items():
        if facing in ("up", "down"):
            continue
        for running in ("false", "true"):
            suffix = "_running" if running == "true" else ""
            when = {"facing": facing, "running": running}
            parts.append({"when": when, "apply": {"model": f"{ns}:block/sorting_tunnel_belt{suffix}", **turn}})
            for end in ("head", "tail"):
                for drummed in ("true", "false"):
                    model = f"{ns}:block/conveyor_belt_{end}" + ("" if drummed == "true" else "_joined") + suffix
                    parts.append({"when": when | {end: drummed}, "apply": {"model": model, **turn}})
        parts.append({"when": {"facing": facing}, "apply": {"model": f"{ns}:block/{name}_housing", **turn}})
        for side_name in ("left", "right"):
            parts.append({"when": {"facing": facing, f"{side_name}_drive": "true"},
                          "apply": {"model": f"{ns}:block/conveyor_belt_gearbox_{side_name}", **turn}})
    g.blockstate(name, {"multipart": parts})


def item(g, name):
    """A lone tunnel, drummed at both ends, its hubs standing still, seen as the belt's item is - a little smaller, for the hood's height."""
    ns = g.NS
    g.combined(f"{name}_item", ("sorting_tunnel_belt", "conveyor_belt_head", "conveyor_belt_tail", "conveyor_belt_item_hubs", f"{name}_housing"))
    g.write(g.ASSETS / "models/item" / f"{name}.json", {"parent": f"{ns}:block/{name}_item", "display": {
        "gui": {"rotation": [35, 210, 0], "translation": [0, -1.5, 0], "scale": [0.6, 0.6, 0.6]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 1], "scale": [0.375, 0.375, 0.375]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, -1, 0], "scale": [0.5, 0.5, 0.5]}}})
    g.item(name, f"{ns}:item/{name}")


def main(g):
    for running in (False, True):
        belt(g, running)
    for name in TUNNELS:
        housing(g, name)
        blockstate(g, name)
        item(g, name)
    print("sorting tunnels written")

"""The steel decoration's own data, run by gen_data.py's main() with that module: the Steel Ladder in
#minecraft:climbable, so it is climbed as vanilla's ladder is (a LadderBlock climbs by the tag, not by its class). Its
loot table, its pickaxe and its recipe come with the catwalk's (gen_data's PLAIN and steelworks())."""


def main(g):
    # and the Ropeway Station Pier, climbed from inside by the ladder up its chute
    g.write(g.DATA / "minecraft/tags/block/climbable.json", {"replace": False, "values": [f"{g.NS}:steel_ladder", f"{g.NS}:ropeway_pier"]})

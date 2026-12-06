"""The storage network's data, run by gen_data.py's main() with that module.

#nooktech:not_storage: blocks a Storage Terminal never joins as containers though they offer their slots to other mods -
trash cans above all, which would destroy what the list put into them. Each entry optional, so a pack without that mod
loads the tag as it is; a pack adds its own. (Nookworks' own blocks other than its stores are left out in code already,
its Trash Can among them; it is listed too, so the tag says so.) A container that takes things in and keeps nothing - a
trash can of a mod not named here - is also found by trying it (StorageNetwork#voids).
"""

TRASH = (
    "nookworks:trash_can",
    "trashcans:item_trash_can",
    "trashcans:ultimate_trash_can",
    "trashcans:liquid_trash_can",
    "trashcans:energy_trash_can",
    "extrautils2:trashcan",
    "extrautils2:trashcanfluid",
    "extrautils2:trashcanenergy",
)


def main(g):
    g.write(g.DATA / g.NS / "tags/block/not_storage.json",
            {"values": [{"id": block, "required": False} for block in TRASH]})

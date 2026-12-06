"""The Sorting Tunnels' textures, run by gen_tec.py's main() with that module.

Each tunnel's hood (tools/gen_models_tunnels.py) in the steel of the Nookworks sorter it follows: the Sorting Tunnel in
the Item Sorter's pale steel, the Precision Sorting Tunnel in the Precision Sorter's dark steel trimmed in brass, its
green lamp lit on its roof as on that sorter's front.

- {name}_roof: the hood's roof seen from above, rows 4..11 (the roof spans the belt's middle half, 8 deep): a framed
  plate, rivets at its corners, its middle louvred - three slats lit along their tops over dark gaps, the vents a sorter
  breathes through - and on its middle a brass plate with the sorter's mark, an arrow out to each side (the Item Sorter's
  arrow, doubled: a tunnel puts out both ways). Row 3 is its edge, lit, for the roof's narrow sides.
- The Splitter Tunnels (2026-11-25) in the same steels, their plate copper and marked with a fork - a crossbar out to
  each side, a stem on ahead from its middle - so a splitter reads apart from a sorter at a glance.
- {name}_frame: the hood's pillars and the sills of its outlets: columns 0..1 a pillar, lit down its left, shaded down
  its right, a rivet near its head and its foot; columns 4..15 the sill's top, the frame's steel.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_tunnel as s; s.main(g)"
"""


def palettes(g):
    """Each tunnel's steel (lit, mid, shaded, dark) and its trim."""
    pale = (g.PALE_HI, g.PALE, g.PALE_LO, g.PALE_DK)
    dark = (g.DARK_HI, g.DARK, g.DARK_LO, g.DARK_DK)
    brass = (g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK)
    return {"sorting_tunnel": (pale, None), "precision_sorting_tunnel": (dark, brass),
            "splitter_tunnel": (pale, None), "precision_splitter_tunnel": (dark, brass)}


def roof(g, steel, trim, lamp, split=False):
    hi, mid, lo, dk = steel
    img = g.blank()
    # the plate: framed, lit along its top and left edges, shaded along its foot and right
    g.rect(img, 0, 3, 15, 12, mid)
    g.hline(img, 0, 15, 3, hi if trim is None else trim[1])   # its edge, seen on the roof's sides
    g.hline(img, 0, 15, 4, hi)
    g.vline(img, 0, 4, 11, hi)
    g.hline(img, 0, 15, 11, lo)
    g.vline(img, 15, 4, 11, lo)
    g.hline(img, 0, 15, 12, dk)
    for x, y in ((1, 5), (14, 5), (1, 10), (14, 10)):
        g.put(img, x, y, g.STUD)
    # the louvres: three slats over dark gaps, each slat lit along its top
    for y in (5, 7, 9):
        g.hline(img, 2, 13, y, hi)
        g.hline(img, 2, 13, y + 1, g.BAR_IN)
    # the brass plate in its middle (a splitter's copper), the mark on it: an arrow out to each side, dark on the brass
    plate = (g.COPPER_HI, g.COPPER, g.COPPER_LO, g.COPPER_DK) if split else trim or (g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK)
    g.rect(img, 4, 5, 11, 9, plate[1])
    g.hline(img, 4, 11, 5, plate[0])
    g.vline(img, 4, 5, 9, plate[0])
    g.hline(img, 4, 11, 9, plate[3])
    g.vline(img, 11, 6, 9, plate[2])
    if split:
        # a fork: a crossbar low on the plate, out to each side, and a stem on ahead from its middle - three ways
        g.hline(img, 5, 10, 8, g.BAR)
        g.vline(img, 7, 6, 7, g.BAR)
        g.vline(img, 8, 6, 7, g.BAR)
    else:
        g.hline(img, 5, 10, 7, g.BAR)
        for x in (6, 9):
            g.put(img, x, 6, g.BAR)
            g.put(img, x, 8, g.BAR)
    if lamp:
        # the Precision Sorter's green lamp, lit, beside the plate
        g.rect(img, 12, 6, 13, 7, g.LAMP_ON)
        g.put(img, 12, 6, (190, 250, 180))
    return img


def frame(g, steel, trim):
    hi, mid, lo, dk = steel
    img = g.blank()
    # a pillar, two wide: lit down its left, shaded down its right, a rivet near its head and its foot; a band of the
    # trim at its head where it meets the roof
    g.rect(img, 0, 0, 1, 15, mid)
    g.vline(img, 0, 0, 15, hi)
    g.vline(img, 1, 0, 15, lo)
    for y in (2, 13):
        g.put(img, 0, y, g.STUD_HI)
        g.put(img, 1, y, g.STUD_DK)
    if trim is not None:
        g.hline(img, 0, 1, 0, trim[0])
        g.hline(img, 0, 1, 1, trim[2])
    # the sill's top and face: the frame's steel, a lit lip along the outlet
    g.rect(img, 4, 0, 15, 15, mid)
    g.hline(img, 4, 15, 0, hi)
    g.hline(img, 4, 15, 15, dk)
    g.rect(img, 2, 0, 3, 15, dk)
    return img


def main(g):
    for name, (steel, trim) in palettes(g).items():
        split = name.endswith("splitter_tunnel")
        g.save(roof(g, steel, trim, lamp=trim is not None, split=split), g.BLOCK, f"{name}_roof",
               (4215 if split else 4211) + (0 if trim is None else 1))
        g.save(frame(g, steel, trim), g.BLOCK, f"{name}_frame", (4217 if split else 4213) + (0 if trim is None else 1))
    print("sorting tunnels' textures written")

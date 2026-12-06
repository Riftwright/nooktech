"""The storage network's textures (the Storage Terminal and Storage Cable), run by gen_tec.py's main() with that module.

The terminal is a cabinet of Nookworks' dark steel, its front a screen of dark glass in a brass bezel, a row of keys and
the lamp under it, its sides each a socket for the cable's plug in a brass ring, its back a plain flange for it; lit,
its screen shows the terminal's own layout - the container tiles down its left, a search line along its top, items in
rows. The cable is a run of braided black iron four pixels across, a junction box of dark steel rimmed in brass where
it turns or ends, and a brass-rimmed flange where it plugs into a container.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_storage as s; s.main(g)"
"""
from PIL import Image

# the screen's lit pixels: amber search line, green and brass tiles, items in their own colours
AMBER = ((246, 196, 96), (196, 140, 52))
TILE_LIT = ((150, 236, 150), (226, 194, 122))
ITEMS = ((214, 220, 226), (246, 210, 96), (222, 70, 60), (90, 214, 120), (96, 140, 236), (200, 150, 230), (180, 120, 72))
GLOW_BG = (20, 40, 44)
# the socket's and the plug's bore, where the run goes in
SOCKET = (14, 15, 17)


def terminal_front(g):
    """
    The front: the frame round a screen of dark glass in a brass bezel; a row of keys and the lamp under it. The glass
    catches the light at its upper left, as Nookworks' Barter Terminal's and Electric Furnace's windows do (at its upper
    right it was the family's one window lit from the other side); the bezel's corners a step under the frame's studs
    (bolts as bright as polished steel drew the eye to two white specks); each key's shadow under it the panel's darkest
    steel, not a bore's black (white over black, the row read as teeth or holes).
    """
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    g.rect(img, 3, 3, 12, 10, g.BRASS_LO)                 # the bezel, lit along its top and left
    g.hline(img, 3, 12, 3, g.BRASS_HI)
    g.vline(img, 3, 3, 10, g.BRASS)
    g.hline(img, 4, 12, 10, g.BRASS_DK)
    g.vline(img, 12, 4, 10, g.BRASS_DK)
    for x, y in ((3, 3), (12, 3), (3, 10), (12, 10)):
        g.put(img, x, y, g.STUD if y == 3 else g.STUD_LO)
    g.rect(img, 4, 4, 11, 9, g.GLASS_DK)                  # the glass, its top in the bezel's shadow
    g.hline(img, 4, 11, 4, g.BAR_SH)
    g.put(img, 5, 5, g.GLASS_HI)                          # catching the light at its upper left
    g.put(img, 6, 5, g.GLASS)
    g.put(img, 5, 6, g.GLASS)
    for x in (4, 6, 8):                                   # the keys, each lit at its top, its shadow under it
        g.put(img, x, 12, g.PALE_LO)
        g.put(img, x, 13, g.DARK_DK)
    g.put(img, 4, 12, g.PALE)
    g.lamp(img, 11, 13)
    return img


def terminal_screen(g):
    """
    The screen lit (an overlay drawn glowing over the front): the glass's dark teal behind the terminal's own layout - two
    tiles down its left, the search line along its top, items on a grid of two pixels as its list lays them out (items
    off the grid read as scattered confetti) - every pixel meant, saved as drawn.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    g.rect(img, 4, 4, 11, 9, GLOW_BG)
    for y, colour in ((5, TILE_LIT[0]), (7, TILE_LIT[1]), (9, TILE_LIT[0])):
        g.put(img, 4, y, colour)
    g.hline(img, 6, 10, 4, AMBER[1])
    g.put(img, 6, 4, AMBER[0])
    cells = ((7, 6), (9, 6), (11, 6), (7, 8), (9, 8), (11, 8))
    for (x, y), colour in zip(cells, ITEMS):
        g.put(img, x, y, colour)
    g.put(img, 5, 6, (60, 90, 92))                        # the line between tiles and list
    g.put(img, 5, 8, (60, 90, 92))
    return img


def terminal_side(g):
    """
    Its sides: the frame round a socket for the cable's plug - a machined brass ring eight across round a dark
    bore four across, square in the face's middle (columns and rows 4..11) - bolted at its corners, and a slit under it,
    clear of the ring, the frame's rim its lip. (A ring seven across centred a pixel up and left read as a crumpled C; a
    louvre's own lip under the slit lay over the rim.)

    The ring is set pixel by pixel as a turned, raised ring is lit: its outer edge bright at the upper left and dark at
    the lower right, its inner lip the other way round - in shadow at the upper left, catching the light at the lower
    right - so it stands off the panel with the bore sunk in it. (Drawn by texkit's ring, lit only by a diagonal split -
    a flat pale half, a dark chunk - it read as a stepped gold blob.) The bolts are single pixels with no shadow, as
    Nookworks' panel bolts are: a near-black pixel beside each read as a hole, and the lower one's ran into the slit.
    """
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    g.rect(img, 6, 6, 9, 9, SOCKET)
    shade = {"H": g.BRASS_HI, "B": g.BRASS, "L": g.BRASS_LO, "D": g.BRASS_DK}
    for y, row in SOCKET_RING.items():
        for x, ch in enumerate(row, 4):
            if ch != ".":
                g.put(img, x, y, shade[ch])
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        g.put(img, x, y, g.STUD_LO)
    g.hline(img, 5, 10, 13, g.BAR_SH)
    return img


# the side socket's brass ring, rows 4..11 from column 4: H lit, B brass, L shaded, D dark; its outer edge lit at the upper
# left and dark at the lower right, its inner lip shaded at the upper left and lit at the lower right
SOCKET_RING = {
    4: "..HHHB..",
    5: ".HLLLBB.",
    6: "HL....BL",
    7: "HL....HL",
    8: "HL....HD",
    9: "BB....HD",
    10: ".BBHHHD.",
    11: "..LLDD..",
}


def terminal_back(g):
    """
    Its back, where a cable's plug can meet it from behind as at its sides: a small flange of dark steel round the bore
    (columns and rows 5..10), lit along its top and left, in shadow along its foot and right, a pale stud at two of its
    corners across it - not the sides' brass ring, which with the side's beside it read as a pair of goggles from a back
    corner - and the sides' slit under it.
    """
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    g.rect(img, 5, 5, 10, 10, g.DARK)
    g.hline(img, 5, 10, 5, g.DARK_HI)
    g.vline(img, 5, 5, 10, g.DARK_HI)
    g.hline(img, 6, 10, 10, g.DARK_DK)
    g.vline(img, 10, 6, 10, g.DARK_DK)
    g.rect(img, 7, 7, 8, 8, SOCKET)
    g.hline(img, 7, 8, 7, g.BAR_SH)
    g.put(img, 6, 6, g.STUD)
    g.put(img, 9, 9, g.STUD_LO)
    g.hline(img, 5, 10, 13, g.BAR_SH)
    return img


def terminal_top(g):
    """Its lid: the frame round a plate, louvres across it for the screen's warmth (finished softly, its louvres kept as
    drawn: texkit's patch over the first louvre read as a smudge on the lid)."""
    img = g.blank()
    g.plan_cabinet(img)
    g.louvres(img, 4, 11, (5, 8, 11))
    return img


# the cable's braid: black iron, lit along one edge, shaded round
BRAID = ((86, 90, 98), (62, 65, 72), (44, 46, 52), (30, 31, 35), (19, 20, 23))


def cable(g):
    """
    The run: four pixels across, as the models take it - along rows 6..9 for a side seen running across, along columns 6..9
    for its top running up the texture - lit at its first edge, dark at its last, a fine braid along it. Where the two
    cross (columns and rows 6..9) the run across is left whole: no block model takes that square, but the item's run
    takes the whole width of the texture and its cut end that square, and the run up the texture written over it there
    put a lit notch in the item's shaded edge.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    shade = (BRAID[0], BRAID[1], BRAID[2], BRAID[4])
    for along in range(16):
        for across in range(4):
            c = shade[across]
            if across in (1, 2) and (along + 2 * across) % 4 == 0:
                c = BRAID[across - 1]                          # the braid's crossings, a step lighter, running aslant
            img.putpixel((along, 6 + across), c + (255,))
            if not 6 <= along <= 9:
                img.putpixel((6 + across, along), c + (255,))
    return img


def cable_core(g):
    """
    The junction box where the run turns, branches or ends (columns and rows 5..10): a plain cover plate of dark steel,
    bevelled - lit along its top and left, shaded along its foot and right - in a brass rim lit at its top, mid brass down
    its left, shaded down its right and dark along its foot, every pixel meant (saved as drawn). No bolt in the middle:
    a pale stud and a grey pixel in so small a plate, a fleck of texkit's black beside them, read as an eye or a smudge
    on every face; and a rim of only its lightest and darkest brass looked harder than the family's other brass.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    g.rect(img, 5, 5, 10, 10, g.BRASS)
    g.vline(img, 10, 5, 10, g.BRASS_LO)
    g.hline(img, 5, 10, 5, g.BRASS_HI)
    g.hline(img, 5, 10, 10, g.BRASS_DK)
    g.put(img, 10, 5, g.BRASS)                            # the rim's corners a step between the edges meeting there
    g.put(img, 5, 10, g.BRASS_LO)
    g.rect(img, 6, 6, 9, 9, g.DARK)
    g.hline(img, 6, 9, 6, g.DARK_HI)
    g.vline(img, 6, 7, 8, g.DARK_HI)
    g.hline(img, 7, 9, 9, g.DARK_LO)
    g.vline(img, 9, 7, 8, g.DARK_LO)
    return img


def cable_plug(g):
    """
    The plug's flange, laid out for the models: its face (columns and rows 3..12) a brass ring round dark steel, a bolt at
    each corner; its edges, a pixel and a half thick, all four from one strip (rows 0..1, the collar's from the same rows):
    brass with a lit line along it, light and shade left to the face shading, so the plug reads as brass whichever of
    its six ways it is turned (the shaded edge of a plug drawn for a side, turned up under a barrel, read as a smear).
    The strip's first row, the whole of a one-pixel edge (the Stock Sensor's plate, a collar), is mid brass and its
    second the lit line - the flange's half pixel of it a thin bright arris: edges all of the lightest brass read as pale
    cream slabs beside the faces' gold.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    g.rect(img, 0, 0, 15, 15, g.BRASS)
    g.hline(img, 0, 15, 1, g.BRASS_HI)
    g.rect(img, 3, 3, 12, 12, g.BRASS)
    g.hline(img, 3, 12, 3, g.BRASS_HI)
    g.vline(img, 3, 3, 12, g.BRASS_HI)
    g.hline(img, 4, 12, 12, g.BRASS_DK)
    g.vline(img, 12, 4, 12, g.BRASS_DK)
    g.rect(img, 4, 4, 11, 11, g.DARK)
    g.hline(img, 4, 11, 4, g.DARK_LO)
    g.vline(img, 4, 4, 11, g.DARK_LO)
    g.hline(img, 5, 11, 11, g.DARK_HI)
    g.vline(img, 11, 5, 11, g.DARK_HI)
    for x, y in ((5, 5), (10, 5), (5, 10), (10, 10)):
        g.put(img, x, y, g.STUD_HI if (x, y) == (5, 5) else g.STUD_LO)
    g.rect(img, 6, 6, 9, 9, SOCKET)                      # where the run goes in
    return img


def terminal_front_item(front, screen):
    """
    The terminal's front as its item shows it: the finished front with the lit screen laid over it (no renderer lights
    an item's overlay, and the unlit glass on the icon's shaded face read as a dead black hole beside the bright side
    ring - as the Power Meter's item shows a reading in its windows).
    """
    img = front.copy()
    img.alpha_composite(screen)
    return img


def main(g):
    # the bezel's brass, the glint and the keys kept as drawn, as on the machines' fronts (gen_tec's FRONT_KEEP): texkit's
    # re-tints on the bezel read as wear on polished brass. Its panel finished softly, as the cabinet's other faces are:
    # texkit's light specks between the keys' shadows made a checker of the row under them, like teeth
    front = g.save(terminal_front(g), g.BLOCK, "storage_terminal_front", 470,
                   keep=(g.LAMP_OFF, g.GLASS_DK, g.GLASS, g.GLASS_HI, g.BAR_SH, g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK,
                         g.STUD, g.STUD_LO, g.PALE, g.PALE_LO, g.DARK_DK),
                   tuning=g.FRONT_SOFT)
    screen = terminal_screen(g)
    g.save_exact(screen, g.BLOCK, "storage_terminal_screen")
    g.save_exact(terminal_front_item(front, screen), g.BLOCK, "storage_terminal_front_item")
    # the socket's brass kept as drawn: texkit re-tinted pixels of a ring so small into lumps; its panel finished softly,
    # as its back's is (texkit's single specks round the ring read as dirt beside it)
    g.save(terminal_side(g), g.BLOCK, "storage_terminal_side", 471, keep=(SOCKET, g.BRASS_HI, g.BRASS, g.BRASS_LO, g.BRASS_DK),
           tuning=g.FRONT_SOFT)
    g.save(terminal_back(g), g.BLOCK, "storage_terminal_back", 475, keep=(SOCKET, g.DARK_HI, g.DARK_DK, g.STUD, g.STUD_LO),
           tuning=g.FRONT_SOFT)
    g.save(terminal_top(g), g.BLOCK, "storage_terminal_top", 472, keep=(g.BAR_SH, g.DARK_HI), tuning=g.FRONT_SOFT)
    g.save_exact(cable(g), g.BLOCK, "storage_cable")
    g.save_exact(cable_core(g), g.BLOCK, "storage_cable_core")
    # its brass kept unspeckled, as Nookworks' brass is (speckled, it read as sponge)
    g.save(cable_plug(g), g.BLOCK, "storage_cable_plug", 474, tuning=g.QUIET, keep=(SOCKET, g.BRASS_HI, g.BRASS, g.BRASS_DK))

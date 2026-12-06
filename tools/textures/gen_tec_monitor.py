"""The Monitor's textures: its panels (a matte white screen, its slim dark frame, its painted back), its controller's
small box, and the sheet of signs it shows (textures/monitor/symbols.png) with the plain white it fills with.

Run by tools/textures/gen_tec.py at the end of its main(), handed that script as {@code g}: its helpers, colours and
folders are used through it, so what is written here is written as its own is. Original work, deterministic.
"""
import math
import random

from PIL import Image, ImageDraw

# the screen's white: a touch warm, as a projector screen's matte fabric is, never pure white
SCREEN = (233, 232, 225)
# the frame: satin black aluminium, a step lighter than Nookworks' darkest steel so its edge reads
FRAME = ((70, 73, 79), (46, 48, 53), (36, 38, 42), (24, 25, 28))
# the controller's display window: dark glass, its readout a soft cyan
READOUT = (104, 206, 214)
READOUT_DIM = (58, 128, 136)


def screen():
    """
    The matte screen, tiling with no seam: an even warm white with the faint weave of its fabric - every other pixel a
    single step lighter, a checker one pixel fine, and a fleck a step lighter or darker here and there - so up close it
    is cloth and from across a room it is plain white. (A weave of two-pixel squares, two steps deep, showed across a
    screen of several blocks as an even grid of light and dark squares: an image editor's 'transparent' checkerboard.)
    """
    rng = random.Random(7310)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            step = 1 if (x + y) % 2 == 0 else 0
            roll = rng.random()
            step += 1 if roll < 0.05 else -1 if roll < 0.10 else 0
            img.putpixel((x, y), tuple(max(0, min(255, c + step)) for c in SCREEN) + (255,))
    return img


# the picture the item's screen shows, as a projector throws it on the white: a sky going paler to the horizon, a green
# hill lit along its crest, a sun
PICTURE_SKY = ((128, 172, 218), (146, 186, 226), (164, 198, 232))
PICTURE_HILL = ((122, 178, 104), (92, 150, 82))
PICTURE_SUN = (244, 218, 132)


def screen_item():
    """
    The Monitor Screen item's face (its item model's only): the screen with a picture on it, inside the white two pixels
    round it - so the icon reads as a screen that shows pictures, not a blank sign or canvas. Set down it is a plain
    projector screen, as decided; the picture is the item's alone.
    """
    img = screen()
    for y in range(4, 12):
        for x in range(3, 13):
            img.putpixel((x, y), PICTURE_SKY[min(2, max(0, y - 5))] + (255,))
    # the hill's crest, column by column: rising from the left, falling away to the right
    for x, top in zip(range(3, 13), (9, 8, 8, 8, 8, 8, 9, 9, 10, 10)):
        for y in range(top, 12):
            img.putpixel((x, y), (PICTURE_HILL[0] if y == top else PICTURE_HILL[1]) + (255,))
    for x, y in ((10, 5), (11, 5), (10, 6), (11, 6)):
        img.putpixel((x, y), PICTURE_SUN + (255,))
    return img


def frame(g):
    """The frame's satin black: an even dark, a step lighter or darker here and there and no more, so a strip of it reads
    as one smooth piece round the screen however the panels join (texkit's grain read as speckle on so thin a strip)."""
    img = Image.new("RGBA", (16, 16))
    rng = random.Random(7311)
    for y in range(16):
        for x in range(16):
            roll = rng.random()
            step = 2 if roll < 0.15 else -2 if roll < 0.3 else 0
            img.putpixel((x, y), tuple(c + step for c in FRAME[1]) + (255,))
    return img


def back(g):
    """The panel's back: Nookworks' pale steel, painted, with the hanging rail across its middle and a bolt at each end
    (finished softly, its edges and rail kept as drawn: texkit's specks and a break in its top edge, repeated along every
    panel of a freestanding screen, read as dirt)."""
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.PALE_LO)
    g.hline(img, 0, 15, 0, g.PALE)
    g.hline(img, 0, 15, 15, g.PALE_DK)
    g.rect(img, 0, 6, 15, 9, g.PALE)
    g.hline(img, 0, 15, 6, g.PALE_HI)
    g.hline(img, 0, 15, 9, g.PALE_DK)
    for x in (2, 13):
        g.put(img, x, 7, g.DARK_HI)
        g.put(img, x, 8, g.DARK)
    return img


def controller_side(g):
    """The box's sides, top and bottom: Nookworks' dark steel, lit along the top edge, in shadow along the bottom."""
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.DARK)
    g.hline(img, 0, 15, 0, g.DARK_HI)
    g.hline(img, 0, 15, 15, g.DARK_DK)
    return img


def controller_front(g):
    """
    The box's face, twelve pixels wide and eight high (columns 2-13, rows 4-11 of the tile, where its model takes it):
    dark steel with a lit top edge; at the left a small dark glass window with two lines of soft cyan readout, a dark row
    between them (touching, they ran together into one notched block); at the right the power lamp, Nookworks' status
    lamp of two pixels with its dark bezel (one pixel with a brass pixel beside it read lit as two lamps, amber and green,
    and unlit as a fleck of rust), over two pale buttons; two vent dots along the foot, apart (a row of three black
    pixels on the dark foot ran into one notch).
    """
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.DARK)
    x0, y0, x1, y1 = 2, 4, 13, 11
    g.rect(img, x0, y0, x1, y1, g.DARK)
    g.hline(img, x0, x1, y0, g.DARK_HI)
    g.hline(img, x0, x1, y1, g.DARK_DK)
    for y in range(y0 + 1, y1):
        g.put(img, x0, y, g.DARK_LO)
        g.put(img, x1, y, g.DARK_LO)
    # the readout window, sunk a pixel: its lip dark above and left, lit below and right
    g.rect(img, 3, 5, 8, 8, g.GLASS_DK)
    g.hline(img, 3, 8, 5, g.DARK_DK)
    g.hline(img, 4, 8, 6, g.GLASS_DK)
    g.hline(img, 4, 7, 6, READOUT)
    g.hline(img, 4, 5, 8, READOUT_DIM)
    g.put(img, 7, 8, READOUT_DIM)
    g.hline(img, 3, 8, 9, g.DARK_HI)
    # the lamp (lit by the model's glowing overlay over both its pixels)
    g.lamp(img, 11, 5)
    # two pale buttons
    for x in (10, 12):
        g.put(img, x, 7, g.PALE_HI)
        g.put(img, x, 8, g.PALE_LO)
    # vent dots along the foot
    for x in (10, 12):
        g.put(img, x, 10, g.DARK_LO)
    return img


# ---------------------------------------------------------------- the signs
# Drawn white, four times over and brought down, so their edges are smooth at any size the screen shows them; tinted
# the text's colour where they are shown. Each in a cell of 64, in MonitorSymbols.NAMES' order, kept a few pixels clear
# of its cell's edge so no neighbour bleeds in.

CELL = 64
SUPER = 4
S = CELL * SUPER
ON = 255
OFF = 0


def canvas():
    img = Image.new("L", (S, S), OFF)
    return img, ImageDraw.Draw(img)


def P(x, y):
    return (x * S, y * S)


def stroke(d, points, width, value=ON):
    """A thick line through {@code points} with round ends and joints."""
    w = width * S
    pts = [P(x, y) for x, y in points]
    d.line(pts, fill=value, width=round(w))
    for x, y in pts:
        d.ellipse((x - w / 2, y - w / 2, x + w / 2, y + w / 2), fill=value)


def disc(d, cx, cy, r, value=ON):
    d.ellipse((P(cx - r, cy - r), P(cx + r, cy + r)), fill=value)


def poly(d, points, value=ON):
    d.polygon([P(x, y) for x, y in points], fill=value)


def curve(*segments, steps=24):
    """An outline through cubic Bezier segments, each (start, control, control, end), the next starting at the last's end."""
    points = []
    for p0, p1, p2, p3 in segments:
        for i in range(steps + 1):
            t = i / steps
            a, b, c, e = (1 - t) ** 3, 3 * (1 - t) ** 2 * t, 3 * (1 - t) * t * t, t ** 3
            points.append((a * p0[0] + b * p1[0] + c * p2[0] + e * p3[0], a * p0[1] + b * p1[1] + c * p2[1] + e * p3[1]))
    return points


def arrow(d, angle):
    """An arrow pointing {@code angle} degrees round from up, clockwise: a broad head on a shaft."""
    def turn(x, y):
        a = math.radians(angle)
        dx, dy = x - 0.5, y - 0.5
        return (0.5 + dx * math.cos(a) - dy * math.sin(a), 0.5 + dx * math.sin(a) + dy * math.cos(a))
    poly(d, [turn(*p) for p in ((0.5, 0.1), (0.88, 0.5), (0.63, 0.5), (0.63, 0.9), (0.37, 0.9), (0.37, 0.5), (0.12, 0.5))])


def sym_exit(d):
    """A figure running out through a doorway, as an emergency exit sign shows."""
    stroke(d, [(0.62, 0.9), (0.62, 0.1), (0.92, 0.1), (0.92, 0.9)], 0.07)
    disc(d, 0.36, 0.2, 0.085)
    stroke(d, [(0.4, 0.33), (0.31, 0.58)], 0.12)
    stroke(d, [(0.14, 0.42), (0.26, 0.33), (0.4, 0.33), (0.52, 0.47)], 0.075)
    stroke(d, [(0.31, 0.58), (0.46, 0.7), (0.43, 0.9)], 0.085)
    stroke(d, [(0.31, 0.58), (0.22, 0.75), (0.08, 0.78)], 0.085)


def sym_warning(d):
    """A triangle edged thick, an exclamation mark in it."""
    poly(d, [(0.5, 0.06), (0.97, 0.9), (0.03, 0.9)])
    poly(d, [(0.5, 0.25), (0.81, 0.8), (0.19, 0.8)], OFF)
    stroke(d, [(0.5, 0.4), (0.5, 0.6)], 0.085)
    disc(d, 0.5, 0.71, 0.05)


def sym_no_entry(d):
    """A disc with a bar across it, as the no-entry sign."""
    disc(d, 0.5, 0.5, 0.42)
    d.rectangle((P(0.2, 0.42), P(0.8, 0.58)), fill=OFF)


def sym_power(d):
    """The power symbol: a ring broken at the top, a stroke down into the gap."""
    w = 0.1 * S
    d.arc((P(0.16, 0.18), P(0.84, 0.86)), start=-58, end=238, fill=ON, width=round(w))
    for a in (-58, 238):
        r = 0.34 - 0.05
        cx = 0.5 + r * math.cos(math.radians(a))
        cy = 0.52 + r * math.sin(math.radians(a))
        disc(d, cx, cy, 0.05)
    stroke(d, [(0.5, 0.1), (0.5, 0.48)], 0.1)


def sym_fire(d):
    """
    A flame over a bar, as ISO 7010's flame stands on its base line: a main tongue whose tip hooks over to the left, a
    smaller tongue licking up beside it, the inner flame cut low in its body leaning the other way. Nothing in it is
    symmetric, and the bar is under it, so at a button's size it is never the water drop (a drop with a hole read as fuel).
    """
    poly(d, curve(
        ((0.25, 0.60), (0.27, 0.74), (0.38, 0.80), (0.50, 0.80)),  # the round of its foot
        ((0.50, 0.80), (0.65, 0.80), (0.76, 0.71), (0.76, 0.56)),
        ((0.76, 0.56), (0.76, 0.40), (0.67, 0.30), (0.60, 0.21)),  # up its right side
        ((0.60, 0.21), (0.55, 0.14), (0.50, 0.08), (0.40, 0.03)),  # the main tip, hooking over
        ((0.40, 0.03), (0.46, 0.13), (0.48, 0.23), (0.45, 0.32)),  # down its inner edge
        ((0.45, 0.32), (0.43, 0.36), (0.41, 0.39), (0.39, 0.42)),  # into the notch between the tongues
        ((0.39, 0.42), (0.33, 0.37), (0.28, 0.31), (0.25, 0.21)),  # up the side tongue
        ((0.25, 0.21), (0.18, 0.34), (0.21, 0.48), (0.25, 0.60)),  # and down its outer edge
    ))
    poly(d, curve(
        ((0.51, 0.71), (0.43, 0.71), (0.41, 0.63), (0.45, 0.57)),
        ((0.45, 0.57), (0.49, 0.52), (0.53, 0.49), (0.56, 0.41)),
        ((0.56, 0.41), (0.63, 0.50), (0.65, 0.60), (0.61, 0.67)),
        ((0.61, 0.67), (0.58, 0.70), (0.55, 0.71), (0.51, 0.71)),
    ), OFF)
    d.rectangle((P(0.12, 0.87), P(0.88, 0.97)), fill=ON)


def sym_water(d):
    """A drop, a curved glint cut into its left side."""
    disc(d, 0.5, 0.63, 0.28)
    poly(d, [(0.5, 0.06), (0.75, 0.52), (0.25, 0.52)])
    d.arc((P(0.3, 0.43), P(0.7, 0.83)), start=130, end=200, fill=OFF, width=round(0.05 * S))


def sym_recycle(d):
    """Three arrows chasing round a ring."""
    w = 0.11 * S
    box = (P(0.17, 0.17), P(0.83, 0.83))
    for start in (-80, 40, 160):
        d.arc(box, start=start, end=start + 82, fill=ON, width=round(w))
        a = math.radians(start + 82)
        r = 0.33 - 0.055
        cx, cy = 0.5 + r * math.cos(a), 0.5 + r * math.sin(a)
        tx, ty = -math.sin(a), math.cos(a)  # along the ring, the way it runs
        nx, ny = math.cos(a), math.sin(a)  # out from the middle
        poly(d, [(cx + tx * 0.16, cy + ty * 0.16), (cx + nx * 0.13, cy + ny * 0.13), (cx - nx * 0.13, cy - ny * 0.13)])


def sym_electricity(d):
    """A lightning bolt."""
    poly(d, [(0.6, 0.05), (0.22, 0.55), (0.46, 0.55), (0.36, 0.95), (0.8, 0.4), (0.55, 0.4), (0.7, 0.05)])


def sym_info(d):
    """A disc with an 'i' cut out of it."""
    disc(d, 0.5, 0.5, 0.42)
    disc(d, 0.5, 0.29, 0.065, OFF)
    d.rectangle((P(0.44, 0.41), P(0.56, 0.75)), fill=OFF)
    d.rectangle((P(0.37, 0.41), P(0.56, 0.47)), fill=OFF)
    d.rectangle((P(0.37, 0.7), P(0.63, 0.76)), fill=OFF)


def sym_check(d):
    stroke(d, [(0.16, 0.54), (0.4, 0.78), (0.86, 0.24)], 0.14)


def sym_cross(d):
    stroke(d, [(0.2, 0.2), (0.8, 0.8)], 0.14)
    stroke(d, [(0.8, 0.2), (0.2, 0.8)], 0.14)


def sym_music(d):
    """Two notes beamed together."""
    for cx, cy in ((0.3, 0.78), (0.72, 0.7)):
        d.ellipse((P(cx - 0.13, cy - 0.095), P(cx + 0.13, cy + 0.095)), fill=ON)
    stroke(d, [(0.415, 0.76), (0.415, 0.2)], 0.06)
    stroke(d, [(0.835, 0.68), (0.835, 0.12)], 0.06)
    poly(d, [(0.385, 0.16), (0.865, 0.06), (0.865, 0.2), (0.385, 0.3)])


SYMBOLS = {
    "arrow_up": lambda d: arrow(d, 0),
    "arrow_right": lambda d: arrow(d, 90),
    "arrow_down": lambda d: arrow(d, 180),
    "arrow_left": lambda d: arrow(d, 270),
    "exit": sym_exit,
    "warning": sym_warning,
    "no_entry": sym_no_entry,
    "power": sym_power,
    "fire": sym_fire,
    "water": sym_water,
    "recycle": sym_recycle,
    "electricity": sym_electricity,
    "info": sym_info,
    "check": sym_check,
    "cross": sym_cross,
    "music": sym_music,
}


def symbol(draw):
    """One sign in a cell: drawn large, brought down to the cell with a margin of four pixels round it."""
    img, d = canvas()
    draw(d)
    inner = CELL - 8
    mask = img.resize((inner, inner), Image.LANCZOS)
    cell = Image.new("RGBA", (CELL, CELL), (255, 255, 255, 0))
    white = Image.new("RGBA", (inner, inner), (255, 255, 255, 255))
    cell.paste(white, (4, 4), mask)
    return cell


def sheet():
    out = Image.new("RGBA", (CELL * 4, CELL * 4), (255, 255, 255, 0))
    for i, draw in enumerate(SYMBOLS.values()):
        out.alpha_composite(symbol(draw), (i % 4 * CELL, i // 4 * CELL))
    return out


# ---------------------------------------------------------------- the Audio Cable
# A thin rubber-sheathed line with copper jacks, apart at a glance from the Storage Cable's brass braid and the Energy
# Cable's copper: near black, lit along its upper edge, its junction a small rubber boot, its jack a copper ring.
RUBBER = ((84, 87, 94), (58, 60, 66), (38, 40, 45), (24, 25, 29))


def audio_cable():
    """The run, two pixels across: rows 7..8 for a side seen running across, columns 7..8 for its top running up."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for along in range(16):
        # a paler fleck every fourth pixel along its lit edge: the sheath's weave, so a long run is not a flat stripe
        lit = RUBBER[0] if along % 4 == 1 else RUBBER[1]
        img.putpixel((along, 7), lit + (255,))
        img.putpixel((along, 8), RUBBER[3] + (255,))
        if not 7 <= along <= 8:
            img.putpixel((7, along), lit + (255,))
            img.putpixel((8, along), RUBBER[3] + (255,))
    return img


def audio_cable_core(g):
    """The junction where the run turns, branches or ends (columns and rows 6..9): a rubber boot, lit at its top and left."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    g.rect(img, 6, 6, 9, 9, RUBBER[2])
    g.hline(img, 6, 9, 6, RUBBER[0])
    g.vline(img, 6, 7, 9, RUBBER[1])
    g.hline(img, 7, 9, 9, RUBBER[3])
    g.vline(img, 9, 7, 8, RUBBER[3])
    return img


def audio_cable_plug(g):
    """
    The jack against a jukebox or a note block (columns and rows 5..10): a copper ring round a dark socket; its edge, a
    pixel thick, from the strip along row 0 (mid copper, as the Storage Cable's plug takes its edges from one strip).
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    g.hline(img, 0, 15, 0, g.COPPER)
    g.rect(img, 5, 5, 10, 10, g.COPPER)
    g.hline(img, 5, 10, 5, g.COPPER_HI)
    g.vline(img, 5, 6, 10, g.COPPER_HI)
    g.hline(img, 6, 10, 10, g.COPPER_DK)
    g.vline(img, 10, 6, 9, g.COPPER_DK)
    g.rect(img, 6, 6, 9, 9, g.COPPER_LO)
    g.rect(img, 7, 7, 8, 8, RUBBER[3])
    return img


def audio_cable_item(g):
    """
    Its item: a coil of the cable with a copper jack at each end. A thin line as a block model was a hair in a slot; a
    coil reads as cable, and is no other item's shape.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    cx, cy = 7.5, 6.5
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if 3.4 <= d <= 5.9:
                # lit from the upper left, as vanilla's items are; the coil's inner edge in shadow
                lit = (cx - x) + (cy - y)
                c = RUBBER[0] if lit > 4.5 and d > 4.6 else RUBBER[1] if lit > 0 else RUBBER[2] if d > 4.2 else RUBBER[3]
                img.putpixel((x, y), c + (255,))
    # the two ends leave the coil at its foot, each to a jack
    for x, y in ((4, 11), (3, 12), (11, 11), (12, 12)):
        img.putpixel((x, y), RUBBER[2] + (255,))
    for (x, y), c in (((2, 13), g.COPPER_HI), ((3, 13), g.COPPER), ((2, 14), g.COPPER), ((3, 14), g.COPPER_DK),
                      ((12, 13), g.COPPER_HI), ((13, 13), g.COPPER), ((12, 14), g.COPPER), ((13, 14), g.COPPER_DK)):
        img.putpixel((x, y), c + (255,))
    return img


def main(g):
    g.save_exact(audio_cable(), g.BLOCK, "audio_cable")
    g.save_exact(audio_cable_core(g), g.BLOCK, "audio_cable_core")
    g.save_exact(audio_cable_plug(g), g.BLOCK, "audio_cable_plug")
    g.save_exact(audio_cable_item(g), g.ITEM, "audio_cable")
    g.save_exact(screen(), g.BLOCK, "monitor_screen")
    g.save_exact(screen_item(), g.BLOCK, "monitor_screen_item")
    g.save(frame(g), g.BLOCK, "monitor_screen_frame", 913, tuning=g.FRONT_SOFT)  # finished since texkit.shade (2026-11-05)
    g.save(back(g), g.BLOCK, "monitor_screen_back", 7312, keep=(g.PALE_HI, g.PALE, g.PALE_LO, g.PALE_DK, g.DARK_HI, g.DARK),
           tuning=g.FRONT_SOFT)
    # the controller's plain panels in the soft finish the machines' fronts have (gen_tec's FRONT_SOFT): texkit's single
    # specks on them read as dirt beside the cleaned machines
    g.save(controller_side(g), g.BLOCK, "monitor_controller_side", 7313, tuning=g.FRONT_SOFT)
    g.save(controller_front(g), g.BLOCK, "monitor_controller_front", 7314,
           keep=(g.LAMP_OFF, g.GLASS_DK, READOUT, READOUT_DIM, g.PALE_HI, g.PALE_LO, g.DARK_DK, g.DARK_LO),
           tuning=g.FRONT_SOFT)
    folder = g.ASSETS / "monitor"
    g.save_exact(sheet(), folder, "symbols")
    g.save_exact(Image.new("RGBA", (4, 4), (255, 255, 255, 255)), folder, "blank")
    print("monitor textures written")

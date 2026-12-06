"""The Signal Display's textures, run by gen_tec.py's main() with that module.

A block of Nookworks' dark steel with a screen on its face, the Nested Timer's meter grown to a whole face (the user's
drawing, 2026-11-25): the strength of the redstone signal it is given, 0 to 15, as a number of two pixel-font digits
and, under it, eight bars rising left to right - each bar two strengths, so 16 pixels hold 15 (the user: 「2つで1メモリ」)
- shading from a dull red through orange to yellow. Under the lit parts the dark glass shows a ghost "88" and the eight
bars unlit, as a real meter's segments show through.

- block/signal_display_front.png      the face: case, glass, the ghost digits and the bars unlit
- block/signal_display_side.png       the case (its sides, top and back)
- block/signal_display_glow_<n>.png   what is lit at strength n, alone on a clear sheet (drawn glowing over the face)

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_signal as s; s.main(g)"
"""
from PIL import Image

# the screen's glass, as the Nested Timer's meter
SCREEN = (22, 26, 24)
# the digits lit, warm white with a dimmer edge, and their ghost
DIGIT = (240, 232, 220)
GHOST = (32, 37, 35)
# the eight bars lit, a dull red to yellow, and unlit (each its own hue, dark)
BARS = ((150, 30, 26), (186, 36, 28), (220, 48, 32), (238, 84, 30), (246, 124, 34), (250, 164, 40), (250, 204, 52), (248, 238, 80))
BARS_OFF = tuple(tuple(int(c * 0.17 + s * 0.83) for c, s in zip(colour, SCREEN)) for colour in BARS)

# the screen's glass x 2..13, y 2..13; the digits rows 3..7, the bars from row 12 up, columns 4..11
DIGIT_TOP = 3
BAR_FOOT = 12
BAR_LEFT = 4
# a three-by-five pixel font, rows top to bottom, '#' lit: each digit lit on the ghost 8's own pixels, as a segment display's
# are (a 1 and a 7 down its right side; a 1 with a foot and a flag lit the 8's holes, 2026-11-25)
FONT = {
    "0": ("###", "#.#", "#.#", "#.#", "###"),
    "1": ("..#", "..#", "..#", "..#", "..#"),
    "2": ("###", "..#", "###", "#..", "###"),
    "3": ("###", "..#", ".##", "..#", "###"),
    "4": ("#.#", "#.#", "###", "..#", "..#"),
    "5": ("###", "#..", "###", "..#", "###"),
    "6": ("###", "#..", "###", "#.#", "###"),
    "7": ("###", "..#", "..#", "..#", "..#"),
    "8": ("###", "#.#", "###", "#.#", "###"),
    "9": ("###", "#.#", "###", "..#", "###"),
}

# every digit lit only where the ghost 8 is
assert all(a == '#' or b == '.' for ch in FONT for a_row, b_row in zip(FONT['8'], FONT[ch]) for a, b in zip(a_row, b_row))

def bar_height(k):
    """Bar k's height (0..7, left to right): a pair of bars to each step, one to four pixels."""
    return k // 2 + 1


def digit(img, ch, x, colour):
    for row, line in enumerate(FONT[ch]):
        for col, mark in enumerate(line):
            if mark == "#":
                img.putpixel((x + col, DIGIT_TOP + row), colour + (255,))


def digits_at(n):
    """Where the digits of {@code n} stand: the ones always on the right, as a meter's are, the tens left of them."""
    text = str(n)
    return [(text[0], 9)] if len(text) == 1 else [(text[0], 5), (text[1], 9)]


def front(g):
    """The case lit along its top and left and shaded along its foot and right, a pixel of steel round the glass; in
    the glass the ghost digits and the bars unlit."""
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.DARK)
    g.hline(img, 0, 15, 0, g.DARK_HI)
    g.vline(img, 0, 0, 15, g.DARK_HI)
    g.hline(img, 1, 15, 15, g.DARK_DK)
    g.vline(img, 15, 1, 15, g.DARK_DK)
    g.rect(img, 2, 2, 13, 13, SCREEN)
    g.hline(img, 1, 14, 1, g.DARK_DK)          # the glass sunk: the case's lip shades its top and left
    g.vline(img, 1, 1, 14, g.DARK_DK)
    g.hline(img, 2, 14, 14, g.DARK_HI)         # and catches the light along its foot and right
    g.vline(img, 14, 2, 14, g.DARK_HI)
    for ch, x in (("8", 5), ("8", 9)):
        digit(img, ch, x, GHOST)
    for k in range(8):
        for y in range(BAR_FOOT - bar_height(k) + 1, BAR_FOOT + 1):
            img.putpixel((BAR_LEFT + k, y), BARS_OFF[k] + (255,))
    return img


def side(g):
    """The case: dark steel lit along its top edge, shaded along its foot."""
    img = g.blank()
    g.rect(img, 0, 0, 15, 15, g.DARK)
    g.hline(img, 0, 15, 0, g.DARK_HI)
    g.hline(img, 0, 15, 15, g.DARK_DK)
    return img


def glow(n):
    """What is lit at strength {@code n}: its number, and a bar for each two strengths begun (1-2 one bar, 15 all eight)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for ch, x in digits_at(n):
        digit(img, ch, x, DIGIT)
    for k in range((n + 1) // 2):
        for y in range(BAR_FOOT - bar_height(k) + 1, BAR_FOOT + 1):
            img.putpixel((BAR_LEFT + k, y), BARS[k] + (255,))
    return img


def main(g):
    g.save(front(g), g.BLOCK, "signal_display_front", 1525, keep=(SCREEN, GHOST) + BARS_OFF, tuning=g.FRONT_SOFT)
    g.save(side(g), g.BLOCK, "signal_display_side", 1526, tuning=g.FRONT_SOFT)
    for n in range(16):
        g.save_exact(glow(n), g.BLOCK, f"signal_display_glow_{n}")

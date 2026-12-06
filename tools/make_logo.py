"""The mod's icon and project logo: the add-on's Fishing Machine, big, seen from above its front corner - its own block
textures on its faces, the brass rod socket and the spool of line on its lid, the rod leaning out over the pool behind it,
the bobber floating in its ripples - on a warm amber ground darkening to burnt orange at its edges, as Nookworks' logo has
its green one (the user's picks: the drawing 2026-10-29, the amber ground 2026-11-01).

The ground was a deep steel-blue at first: the dark machine on it sank into CurseForge's dark theme at 64 and 32 px, the
sizes its search results and cards show. Amber is the steelworks' fire and the brass, it holds the dark machine out as a
silhouette at any size, and the pool's blue stands out against it as its opposite.

All original pixel art: the machine's faces are this mod's own textures (tools/textures/gen_tec.py's output), drawn on the
block's three faces texel for texel; the rest is drawn here.

Run from the mod folder after the textures:  python tools/make_logo.py   -> src/main/resources/nooktech.png (128 x 128,
the mods list's icon; tools/make_guide.py also takes it for the guide site's tab and bar), docs/listing/icon.png
(512 x 512, the CurseForge logo) and tools/nooktech.ico (the desktop shortcut's icon, for tools/play.cmd)
"""
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

MOD = Path(__file__).resolve().parents[1]
TEX = MOD / "src/main/resources/assets/nooktech/textures/block"
MOD_ICON = MOD / "src/main/resources/nooktech.png"
LISTING = MOD / "docs/listing/icon.png"
ICON = MOD / "tools/nooktech.ico"
ICON_SIZES = [(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)]
SIZE = 512

BG_IN = (232, 140, 52)   # the ground, amber behind the machine
BG_OUT = (110, 44, 10)   # and burnt orange at the edges
BRASS = {"hi": (240, 204, 128), "mid": (200, 154, 82), "lo": (140, 98, 50)}   # Nookworks' brass
SPOOL_FLANGE = ((70, 74, 82), (52, 55, 62), (34, 36, 41))
SPOOL_LINE = ((226, 224, 214), (196, 194, 184), (150, 148, 140))
WATER = ((38, 74, 160), (44, 84, 176), (52, 96, 190))
RIPPLE = (128, 168, 226)
LINE = (224, 224, 220)
ROD, ROD_HI = (176, 120, 62), (222, 168, 98)
GRIP, GRIP_HI = (60, 40, 30), (90, 62, 46)
BOBBER_RED, BOBBER_RED_HI, BOBBER_WHITE = (208, 48, 40), (244, 120, 100), (236, 236, 232)

# the view: a texel S px, the isometric axes, where the block's (0, 0, 0) corner lands
S = 11
A, B, C = S * math.sqrt(3) / 2, S / 2, S
CX, CY = 226, 296


def P(x, y, z):
    """A point in the block's own texels (x east, y up, z south) on the picture."""
    return (CX + (x - z) * A, CY + (x + z) * B - y * C)


def lerp(a, b, t):
    return tuple(round(a[k] + (b[k] - a[k]) * t) for k in range(3))


def tex(name):
    """A block texture's first frame."""
    return Image.open(TEX / f"{name}.png").convert("RGBA").crop((0, 0, 16, 16))


def face(img, t, p0, eu, ev, shade):
    """Texture t (16 x 16) on the parallelogram p0 + u * eu + v * ev (u, v in texels), texel for texel, shaded."""
    det = eu[0] * ev[1] - eu[1] * ev[0]
    ia, ib, ic, id_ = ev[1] / det, -ev[0] / det, -eu[1] / det, eu[0] / det
    coeffs = (ia, ib, -(ia * p0[0] + ib * p0[1]), ic, id_, -(ic * p0[0] + id_ * p0[1]))
    if shade != 1.0:
        r, g, b, a = t.split()
        t = Image.merge("RGBA", [*(ch.point(lambda v: min(255, int(v * shade))) for ch in (r, g, b)), a])
    img.alpha_composite(t.transform((SIZE, SIZE), Image.AFFINE, coeffs, resample=Image.NEAREST, fillcolor=(0, 0, 0, 0)))


def box(img, x0, y0, z0, x1, y1, z1, top, south, east, shade=(1.0, 0.92, 0.72)):
    """A box seen from above its south-east corner: its top, south and east faces each a texture or a colour; lit from
    above, the south face a shade under it, the east in shadow as Minecraft shades a block's sides."""
    def solid(c):
        return Image.new("RGBA", (16, 16), c + (255,))
    w, d, h = (x1 - x0) / 16, (z1 - z0) / 16, (y1 - y0) / 16
    for t, p0, eu, ev, sh in ((top, P(x0, y1, z0), (A * w, B * w), (-A * d, B * d), shade[0]),
                              (south, P(x0, y1, z1), (A * w, B * w), (0, C * h), shade[1]),
                              (east, P(x1, y1, z1), (A * d, -B * d), (0, C * h), shade[2])):
        face(img, solid(t) if isinstance(t, tuple) else t, p0, eu, ev, sh)


def ground():
    img = Image.new("RGB", (SIZE, SIZE))
    d = img.load()
    for y in range(SIZE):
        for x in range(SIZE):
            d[x, y] = lerp(BG_IN, BG_OUT, min(1.0, math.hypot(x - 256, y - 250) / (SIZE * 0.75)))
    return img.convert("RGBA")


def pool(img):
    """The water behind the machine (north of it: up and right here), texel by texel in three blues with a pale ripple
    here and there, fading into the ground at its far side and its east."""
    d = ImageDraw.Draw(img, "RGBA")
    for z in range(-30, 0):
        for x in range(-6, 17):
            far = max(0.0, min(1.0, max((-z - 16) / 12, (x - 9) / 8)))
            r = (x * 7 + z * 13) % 9
            c = WATER[0] if r < 3 else WATER[1] if r < 7 else WATER[2]
            if (x + 2 * z) % 11 == 0 and r % 2 == 0:
                c = RIPPLE
            d.polygon([P(x, 0, z), P(x + 1, 0, z), P(x + 1, 0, z + 1), P(x, 0, z + 1)], fill=c + (int(255 * (1 - far)),))


def draw():
    img = ground()
    pool(img)
    # the machine's shadow on the floor, south-east of it
    sh = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(sh).polygon([P(0, 0, 16), P(16, 0, 16), P(16, 0, 0), P(22, 0, 4), P(22, 0, 22), P(4, 0, 22)], fill=150)
    sh = sh.filter(ImageFilter.GaussianBlur(6))
    img = Image.composite(Image.new("RGBA", (SIZE, SIZE), (6, 8, 12, 255)), img, sh)
    # the line from the rod's tip to the bobber, its ripples, the bobber - behind the machine, so drawn before it
    socket, tip, bobber = (8, 17.5, 3.5), (8, 22, -12), (8, 0.4, -12)
    d = ImageDraw.Draw(img)
    a, (bx, by) = P(*tip), P(*bobber)
    d.line((a[0], a[1], bx, by), fill=LINE, width=2)
    for r in (26, 16):
        d.ellipse((bx - r, by - r / 2, bx + r, by + r / 2), outline=(170, 200, 240))
    d.rectangle((bx - 7, by - 9, bx + 7, by - 1), fill=BOBBER_RED)
    d.rectangle((bx - 7, by - 9, bx - 3, by - 6), fill=BOBBER_RED_HI)
    d.rectangle((bx - 7, by - 1, bx + 7, by + 4), fill=BOBBER_WHITE)
    # the machine, its socket and its spool as tools/gen_models.py places them on the lid
    box(img, 0, 0, 0, 16, 16, 16, tex("fishing_machine_top"), tex("fishing_machine_front"), tex("fishing_machine_side"))
    box(img, 6.5, 16, 2, 9.5, 18.5, 5, BRASS["hi"], BRASS["mid"], BRASS["lo"])
    for fx in (10, 12):
        box(img, fx, 16, 2.5, fx + 1, 18.5, 5.5, *SPOOL_FLANGE)
    box(img, 11, 16, 3, 12, 18, 5, *SPOOL_LINE)
    # the rod: out of the socket to the tip, thinning, lit along its upper edge, its butt wound with a dark grip
    pa = P(*socket)
    d = ImageDraw.Draw(img)
    steps = int(math.hypot(a[0] - pa[0], a[1] - pa[1]) / 2)
    for i in range(steps + 1):
        t = i / steps
        x, y = pa[0] + (a[0] - pa[0]) * t, pa[1] + (a[1] - pa[1]) * t
        w = 5 - 2.5 * t
        body, hi = (GRIP, GRIP_HI) if t < 0.18 else (ROD, ROD_HI)
        d.rectangle((x - w, y - w, x + w, y + w), fill=body)
        d.rectangle((x - w, y - w, x - w / 3, y + w), fill=hi)
    d.rectangle((a[0] - 3, a[1] - 3, a[0] + 3, a[1] + 3), fill=BOBBER_WHITE)   # the tip ring
    return img.convert("RGB")


def main():
    img = draw()
    LISTING.parent.mkdir(parents=True, exist_ok=True)
    img.save(LISTING, optimize=True)
    img.resize((128, 128), Image.LANCZOS).save(MOD_ICON, optimize=True)
    img.resize((256, 256), Image.LANCZOS).save(ICON, format="ICO", sizes=ICON_SIZES)
    print(f"wrote {MOD_ICON.name} (128 x 128), {LISTING.name} ({SIZE} x {SIZE}) and {ICON.name}")


if __name__ == "__main__":
    main()

"""The Mob Data Bank's textures, run by gen_tec.py's main() with that module.

A tape library in the add-on's machine cabinet: its front a window across the panel's top in a brass bezel, behind the
glass two reels of tape - the left one full, the right one nearly bare - the tape running between them over a steel head
along the window's foot; under the window a short label strip, and Nookworks' status lamp at its usual place. The full
reel is a disc of wound tape with a darker rim, its pack lit at its upper left, so it stands out round against the brass
bezel and the steel reel beside it (a rim in the pack's lit brown melted into the bezel, and with the tape run under its
foot the reel read as a brown lump). The bare one is its solid steel flange, lit at its upper left, one slot pressed in
it in a dark steel - so the pair reads as full and empty, brown and steel, not as two matching rings: a pale ring round
dark glass with a pale hub in it read as an eye beside the brown reel (two grey rings with pale middles over the tape's
line read as a pair of eyes over a mouth), and the glass's own dark in the slot, beside the pale hub, as a pupil and its
highlight. Each hub is one pale pixel, with no dark bore, and the full reel has one spoke beside it: while the bank has
power the reels turn, its lit front the same face in four frames (an animation, two ticks a frame), the spoke and the
slot stepping a quarter turn clockwise a frame. The 0.3.0 hubs - spokes to the four ways and to the four corners in
turn, a dark bore in each - read as a brown and white chessboard flickering, with no way round to it. The tape runs only
between the reels, so each keeps a round foot, and the head sits on its row alone, glass under it, so it never joins the
bezel's foot (the brass head down to the bezel read as a notch in it). The label strip is a muted card under the full
reel, not a pale bar across the window's width (that, under the two reels, read as a mouth). Its sides louvres for the
drives, finished soft as the 0.3.0 cabinets' sides are (texkit's grain broke the louvres' lips); its lid an access
plate. The window is drawn over the finished panel exactly, as an overlay is: texkit's specks on a five-pixel reel read
as dirt in the glass.

Run alone from the mod folder:  python -c "import sys; sys.path[:0]=['tools/textures']; import gen_tec as g, gen_tec_bank as s; s.main(g)"
"""
from PIL import Image

# the tape wound on a reel: oxide brown, lit and shaded, and the full reel's rim at its darkest (so the disc has an edge)
TAPE = ((112, 78, 52), (84, 56, 36), (60, 40, 26))
TAPE_DK = (46, 30, 20)
# a hub, Nookworks' pale steel, and its spoke, a step down
SPOKE = (196, 202, 210)
SPOKE_LO = (150, 156, 166)
# the bare reel's steel flange, lit to shaded (the add-on's pale steel, a step under the hub so the hub stands out), and
# the slot pressed in it, a step under its shade
FLANGE = ((164, 168, 175), (124, 128, 136), (88, 92, 100))
FLANGE_SLOT = (66, 70, 78)
# a reel's inner ring clockwise from its upper left: its spoke steps round it, two places (a quarter turn) a frame
RING = ((-1, -1), (0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0))
# the label strip's card and the line written on it: a muted card, a step over the cabinet (a cream one read as a mouth)
CARD = (146, 138, 116)
CARD_LO = (120, 112, 94)
INK = (70, 66, 60)
FRAMES = 4


def base(g):
    """The cabinet's front with the window's place left plain: the frame, the label strip, the lamp."""
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    g.rect(img, 3, 11, 7, 12, CARD_LO)                  # the label strip, under the full reel: lit top, a line on it
    g.hline(img, 3, 7, 11, CARD)
    g.hline(img, 4, 6, 12, INK)
    g.lamp(img, 11, 13)
    return img


def reel(g, img, cx, cy, full, step):
    """A reel of tape round ({@code cx}, {@code cy}), five across and round (no corners). Full: wound tape, its outer ring
    a rim darker than the pack (the tape's shaded tones, lit to its darkest from the upper left), its inner ring the pack
    in the tape's two lit tones. Bare: its steel flange, the rim lit to shaded and its inner ring the flange's mid and
    shaded steel. The hub a pale pixel; on the full reel a spoke turned {@code step} quarters round the inner ring, the
    hub's own pale a step down, and on the bare one a slot in the flange at the same place."""
    rim = (TAPE[1], TAPE[2], TAPE_DK) if full else FLANGE
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            if max(abs(dx), abs(dy)) != 2 or (abs(dx), abs(dy)) == (2, 2):
                continue
            g.put(img, cx + dx, cy + dy, rim[0] if dx + dy < -1 else rim[1] if dx + dy <= 1 else rim[2])
    spoke = (2 * step) % len(RING)
    for i, (dx, dy) in enumerate(RING):
        if i == spoke:
            c = SPOKE_LO if full else FLANGE_SLOT
        elif full:
            c = TAPE[0] if dx + dy <= 0 else TAPE[1]
        else:
            c = FLANGE[1] if dx + dy < 0 else FLANGE[2]
        g.put(img, cx + dx, cy + dy, c)
    g.put(img, cx, cy, SPOKE)


def window(g, img, step):
    """The window over the panel's top: a brass bezel, dark glass, the two reels turned {@code step}, the tape between
    their feet on row 8 (the tape's lit tone: its shaded one was lost on the glass) over a steel head, and one glint. The
    glass shows under each reel's foot, so neither runs into the tape."""
    g.rect(img, 2, 2, 13, 10, g.BRASS_LO)
    g.hline(img, 2, 13, 2, g.BRASS_HI)
    g.vline(img, 2, 2, 10, g.BRASS)
    g.hline(img, 3, 13, 10, g.BRASS_DK)
    g.vline(img, 13, 3, 10, g.BRASS_DK)
    g.rect(img, 3, 3, 12, 9, g.GLASS_DK)
    reel(g, img, 5, 5, True, step)
    reel(g, img, 10, 5, False, step)
    g.hline(img, 6, 10, 8, TAPE[1])                     # the tape from reel to reel, between their feet
    g.put(img, 7, 8, FLANGE[0])                         # the head it runs over, on its row alone: glass under it
    g.put(img, 8, 8, FLANGE[1])
    g.put(img, 12, 3, g.GLASS)                          # the glass catching the light at its upper right


def front(g, step=0):
    img = g.finish(base(g), 560, keep=g.FRAME_KEEP + g.FRONT_KEEP + (CARD, CARD_LO, INK), tile=False, **g.FRONT_SOFT)
    window(g, img, step)
    return img


def front_turning(g):
    """The lit front: four frames stacked, the reels a quarter turn further round each."""
    strip = Image.new("RGBA", (16, 16 * FRAMES), (0, 0, 0, 0))
    for frame in range(FRAMES):
        strip.paste(front(g, frame), (0, 16 * frame))
    return strip


def side(g):
    """Its sides: the cabinet's frame round louvres for the tape drives."""
    img = g.blank()
    g.cabinet_elev(img, 0, 15)
    g.louvres(img, 4, 11, (4, 7, 10))
    return img


def top(g):
    """Its lid: an access plate over the drives."""
    img = g.blank()
    g.plan_cabinet(img)
    g.access_plate(img, 4, 5, 11, 10)
    return img


def main(g):
    g.save_exact(front(g), g.BLOCK, "mob_data_bank_front")
    g.save_exact(front_turning(g), g.BLOCK, "mob_data_bank_front_lit")
    (g.BLOCK / "mob_data_bank_front_lit.png.mcmeta").write_bytes(b'{"animation": {"frametime": 2}}\n')
    plate_keep = (g.DARK_HI, g.DARK_DK, g.BAR_SH)
    g.save(side(g), g.BLOCK, "mob_data_bank_side", 561, keep=plate_keep, tuning=g.FRONT_SOFT)
    g.save(top(g), g.BLOCK, "mob_data_bank_top", 562, keep=plate_keep, tuning=g.QUIET)

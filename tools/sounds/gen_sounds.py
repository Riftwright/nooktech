"""The add-on's own sound effects, computed with Nookworks' sound kit (tools/sounds/sfx.py here is a copy of
Nookworks' tools/sounds/sfx.py - keep the two alike): no recording, no other mod's or Mojang's sound in them.

    python tools/sounds/gen_sounds.py [name-part ...] [--wav DIR]

writes assets/nooktech/sounds/<file>_<n>.ogg for every sound below (or only those whose event name holds one of the
name parts), tools/sounds/own_sounds.json (which tools/gen_lang.py reads: a sound listed there plays what it lists - its
own files, or another of our sounds (PLAYS_AS) - the rest go on playing vanilla's events) and the same entries into
assets/nooktech/sounds.json. The same bytes every run (needs ffmpeg on the PATH).

As Nookworks' are meant: a machine's work sound is a second or two of what it is doing, heard now and then, in several
variants; soft and dull rather than bright; what turns keeps one pitch; no creaking wood, no tone on the mains' 50/60 Hz.
Heavier than Nookworks' workshop all the same - this is the factory: more weight under the strokes, a little more room.
Left on vanilla's sounds on purpose: the Enchanter's pages and the Extractor's wheel (an enchanting table's and a
grindstone's are what they are), the Feeder's hay, the Carver's wet cut, the cables' tying (as Nookworks' Thin Chain
sounds) and the gondola's one creak.

Worked on against judges that can hear, as Nookworks' are (its tools/sounds/hear.py, judge.py and bench.py, run from
its checkout with --nooktech pointing here; its gen_sounds.py says what they taught).
"""
import json
import subprocess
import sys
import zlib
from pathlib import Path

import numpy as np
from scipy import signal

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sfx  # noqa: E402
from sfx import (SR, n_of, white, colored, lp, hp, bp, reson, reson_bank, svf, exp_decay, env_ad, env_points, fade, wobble,  # noqa: E402
                 place, mix, drive, modes, modal, click, strike, thump, bubble, bubbles, crackles, crunches,
                 band_tone, harmonics, glide, pulses, room, loopable, norm, bed, hiss, boxed, PLATE, BAR, CUP,
                 burst, clang, thud, cracks, whirr, buzz, boil, ring_of, dense_modes, WOOD, STONE, HEAVY,
                 air_chord, clicks, rmsn, breathy_boil, Loop)

MOD = Path(__file__).resolve().parents[2]
ASSETS = MOD / "src/main/resources/assets/nooktech"
OWN = Path(__file__).resolve().parent / "own_sounds.json"
MODID = "nooktech"


def small_hit(rng, f, t60=0.02, cut=7000.0):
    """A small metal part touching another: a tick, and a short ring of a few close modes about f."""
    ring = ring_of(max(0.04, t60 * 3), dense_modes(rng, f * 0.8, min(f * 3.2, 12000.0), 7, t60, t60 * 0.4), rng)
    tick = burst(0.03, rng, ((f * 0.6, min(f * 3.0, 11000.0), 0.006, 1.0),))
    return norm(lp(place(norm(ring), norm(tick), 0.0, 0.8), cut))


def clunk(rng, f_plate, t60=0.15, weight=0.8, f_thump=(150, 80), bright=0.5):
    """A heavy part landing: the blow's low thud and the plate or frame it lands on answering with a dense clank."""
    x = np.zeros(n_of(max(0.3, t60 * 2.2)))
    place(x, norm(thud(0.3, rng, float(f_thump[1]), 0.09, tone=0.3)), 0.0, weight)
    place(x, norm(clang(max(0.25, t60 * 2), rng, f_plate, min(f_plate * 18.0, 7000.0), t60, count=40, hard=bright)), 0.002, 0.6)
    return x


def slow_curve(n, rng, rate, lo=0.0, hi=1.0):
    """A smooth chance curve between lo and hi for rates under 10 Hz, where wobble() cannot go (its low-pass is held
    at 10 Hz): a few slow sines of chance phase about the rate."""
    n = int(n)
    t = np.arange(n) / SR
    x = np.zeros(n)
    for mult, w in ((0.55, 1.0), (0.85, 0.75), (1.18, 0.55), (1.55, 0.35)):
        x += w * np.sin(2.0 * np.pi * rate * mult * t + rng.uniform(0.0, 2.0 * np.pi))
    x = (x - np.min(x)) / (np.max(x) - np.min(x) + 1e-12)
    return lo + (hi - lo) * x


def iron_modes(rng, lo, hi, count=100, t60_lo=0.22, t60_hi=0.10, tilt=-1.2):
    """Many close iron modes, each living as long as its pitch says and no longer (t60_lo at the bottom to t60_hi at
    the top): left to chance a few outlast the rest, and what is left ringing is a note."""
    raw = dense_modes(rng, lo, hi, count, t60_lo, t60_hi, tilt=tilt)
    log_span = np.log(hi / lo)
    out = []
    for f, _, a in raw:
        u = np.log(f / lo) / log_span
        t60 = t60_lo * (t60_hi / t60_lo) ** u * rng.uniform(0.92, 1.08)
        out.append((f, t60, a))
    return out


def part_modes(name, lo, hi, count, t60_lo, t60_hi, tilt, damp=1.0):
    """A thing's own modes, by its name: the same at every blow and in every sound of it (drawn anew at each blow,
    three taps on one anvil are three anvils). damp shortens them - a hand or a workpiece on it."""
    modes = iron_modes(np.random.default_rng(zlib.crc32(name.encode())), lo, hi, count, t60_lo, t60_hi, tilt)
    return [(f, t60 * damp, a) for f, t60, a in modes]


def blow_of(rng, dur, bands, attack, tilt=-2.0):
    """The blow itself: a burst of noise in bands, brought to full scale."""
    return norm(burst(dur, rng, bands, tilt=tilt, attack=attack))


# ------------------------------------------------------------------ work sounds: Nookworks-sized machines

def electric_sifter_run(rng, v):
    """A sieve shaken by a motor: pebbles tumbling one way and the other, dry and hard, the tray's tin knocking."""
    dur = 0.95
    n = n_of(dur)
    t = np.arange(n) / SR
    shake = 7.0  # shakes a second, the same in every variant
    throw = np.abs(np.sin(2 * np.pi * shake * t + rng.uniform(0, np.pi) + 0.5 * wobble(n, rng, 3.0))) ** 3 * wobble(n, rng, 5.0, 0.5, 1.0)
    stones = cracks(dur, rng, 120, 700, 3200, sigma=0.9, density=0.15 + 0.85 * throw, ms=(2.0, 8), ring=0.35)[:n]
    x = norm(stones)
    at = rng.uniform(0.0, 0.07)
    while at < dur - 0.05:  # the tray knocking its stops
        place(x, small_hit(rng, float(rng.uniform(900, 1400)), 0.03, 5000), at, rng.uniform(0.3, 0.55))
        at += rng.uniform(0.05, 0.1)
    x = fade(lp(x, 5000), 0.05, 0.22)
    return room(x, rng, 0.2, 0.08)


def fishing_machine_run(rng, v):
    """A reel wound in: its ratchet ticking, quick at first and slowing as the line comes home."""
    dur = 0.7
    f = float(rng.uniform(2200, 2700))
    x = np.zeros(n_of(dur))
    at, gap = rng.uniform(0.0, 0.02), rng.uniform(0.03, 0.036)
    while at < dur - 0.06:
        place(x, small_hit(rng, f * rng.uniform(0.95, 1.05), 0.012, 3500), at, rng.uniform(0.6, 1.0))
        place(x, norm(burst(0.03, rng, ((500.0, 1500.0, 0.012, 1.0),))), at, 0.4)
        at += gap * rng.uniform(0.9, 1.1)
        gap *= 1.06
    return room(fade(lp(x, 4500), 0.0, 0.1), rng, 0.14, 0.05)


def auto_brewer_run(rng, v):
    """Bottles over a burner: a full, quick boil in glass, the flame's breath under it."""
    dur = 1.55
    n = n_of(dur)
    bub = boil(dur, rng, 70, 400, 1900, sigma=0.55, density=wobble(n, rng, 3.0, 0.4, 1.0), splash=0.3, rise=0.12)[:n]
    glass = reson_bank(bub, [(1620 * (1 + rng.uniform(-0.05, 0.05)), 11.0, 1.0), (2900, 10.0, 0.5)])
    flame = bp(colored(n, rng, -5), 150, 700) * wobble(n, rng, 6.0, 0.5, 1.0)
    x = fade(mix(norm(bub), 0.25 * norm(glass), bed(flame, -38)), 0.1, 0.38)
    return room(x, rng, 0.16, 0.07, tone=5000)


DIE = part_modes("wire_drawer.die", 1050.0, 4300.0, 26, 1.0, 1.0, -0.6)      # the die block's own modes: where the rub rings


def wire_drawer_run(rng, v):
    """Wire hauled through a steel die: the rub is steel's, ringing in the die block's own close modes (the same
    block in every variant), chattering as it catches and lets go, and the catches themselves. Clean pings of
    four partials were a glockenspiel, a music box (the review of 2026-12-02); the rub as a plain band of noise
    was static."""
    dur = 1.15
    n = n_of(dur)
    pull = env_points(n, [(0.0, 0.0), (0.08, 0.85), (0.55, 1.0), (0.95, 0.8), (1.15, 0.0)])
    t = np.arange(n) / SR
    chatter = 0.5 + 0.5 * np.abs(np.sin(np.pi * 31.0 * t + rng.uniform(0, np.pi))) ** 2      # catching and letting go
    slip = chatter * slow_curve(n, rng, 3.2, 0.6, 1.0)
    raw = bp(colored(n, rng, -1.5), 900.0, 4200.0) * pull * slip
    die = reson_bank(raw, [(f, 28.0, a) for f, _, a in DIE]) + 0.12 * raw
    catches = np.zeros(n)
    at = float(rng.uniform(0.06, 0.14))
    while at < dur - 0.2:
        ring = ring_of(0.16, [(f, 0.09, a) for f, _, a in DIE], rng)
        scrape = burst(0.05, rng, ((1000.0, 2400.0, 0.022, 1.0), (2400.0, 4600.0, 0.012, 0.6)), attack=0.003)
        hit = norm(ring)
        place(hit, norm(scrape), 0.0, 0.5)
        place(catches, norm(hit), at, float(rng.uniform(0.45, 0.95)))
        at += float(rng.uniform(0.13, 0.26))
    capstan = bp(colored(n, rng, -4.0), 220.0, 780.0) * pull * slow_curve(n, rng, 2.5, 0.75, 1.0)
    x = mix(0.5 * norm(catches), bed(die, -17.0), bed(capstan, -27.0))
    x = fade(lp(hp(x, 140.0), 5000.0, 3), 0.05, 0.22)
    return room(x, rng, 0.18, 0.07, tone=3800.0)


PRESS = dict(lo=260.0, hi=5000.0, count=100, t60_lo=0.3, t60_hi=0.08, tilt=-1.15)


def auto_crafter_run(rng, v):
    """A small press ram seating on steel, and the parts settling. The blow's edge is taken down and the plate
    left to answer in many close modes: on one long narrow ring it was a pipe, a bamboo tube, a wood block (the
    review of 2026-12-02); a bare wide burst gone at once is a pistol shot, and many small parts after it are
    coins."""
    x = np.zeros(n_of(0.8))
    place(x, blow_of(rng, 0.025, ((700.0, 2600.0, 0.008, 1.0),), 0.0006), 0.0, 0.22)
    ram_at = 0.034 + float(rng.uniform(-0.004, 0.006))
    ring = ring_of(0.6, part_modes("auto_crafter.plate", **PRESS), rng)
    blow = blow_of(rng, 0.12, ((110.0, 350.0, 0.07, 1.0), (350.0, 1800.0, 0.03, 0.8), (1800.0, 4600.0, 0.012, 0.25)), 0.002, tilt=-2.2)
    place(x, blow, ram_at, 0.6)
    place(x, norm(ring), ram_at + 0.001, 1.0)
    place(x, norm(thud(0.2, rng, f=90.0, t60=0.09, tone=0.0, top=1500.0)), ram_at, 0.5)
    at = ram_at + 0.07 + float(rng.uniform(0.0, 0.02))
    for k in range(1 + v % 2):
        small = ring_of(0.12, part_modes("auto_crafter.parts", 600.0, 3600.0, 44, 0.07, 0.03, -1.2), rng)
        place(x, blow_of(rng, 0.028, ((500.0, 2400.0, 0.01, 1.0),), 0.0006), at, 0.1 * (0.72 ** k))
        place(x, norm(small), at, 0.12 * (0.72 ** k))
        at += float(rng.uniform(0.035, 0.06))
    x = lp(hp(x, 75.0), 5400.0, 3)
    return room(x, rng, 0.22, 0.1, tone=3600.0)


def conveyor_belt_run(rng, v):
    """A belt on its rollers: low, dry knocks as it goes over them - goto, goto, koto - never quite evenly."""
    dur = 1.3
    n = n_of(dur)
    x = np.zeros(n)
    at = rng.uniform(0.0, 0.1)
    while at < dur - 0.1:
        low = rng.random() < 0.7
        knock = burst(0.1, rng, ((110.0, 420.0, 0.04, 1.0), (420.0, 1500.0, 0.02, 0.5)) if low else ((300.0, 1000.0, 0.025, 1.0), (1000.0, 3000.0, 0.012, 0.5)))
        place(x, norm(knock), at, rng.uniform(0.55, 1.0) * (1.0 if low else 0.6))
        at += rng.uniform(0.09, 0.2)
    rub = bp(colored(n, rng, -4), 200, 1200) * wobble(n, rng, 5.0, 0.5, 1.0)
    x = fade(x + bed(rub, -34), 0.05, 0.3)
    return room(lp(hp(x, 80), 3500), rng, 0.2, 0.08)


def chunk_loader_run(rng, v):
    """A soft wind held in one place, two clear notes of air in it, wavering - a thing that never sleeps, and no hum."""
    dur = 2.2
    n = n_of(dur)
    wind = bp(colored(n, rng, -4), 250, 1500) * wobble(n, rng, 0.8, 0.5, 1.0)
    notes = air_chord(n, rng, [(220.0, 1.0), (329.6, 0.7), (493.9, 0.3)], width=0.03)  # the same in every variant
    shape = env_points(n, [(0, 0), (0.6, 1.0), (1.3, 0.85), (2.2, 0.0)])
    x = (bed(wind, -20) + bed(notes, -20)) * shape
    return room(lp(hp(x, 150), 3200), rng, 0.6, 0.22, tone=3000)


def mob_data_bank_run(rng, v):
    """Reels stepping round: a few soft ticks, unevenly, as tape is paid out and taken up."""
    x = np.zeros(n_of(0.55))
    at = rng.uniform(0.0, 0.03)
    for k in range(3 + v % 2):
        place(x, small_hit(rng, 1450.0, 0.012, 5000), at, rng.uniform(0.6, 1.0))
        place(x, norm(burst(0.05, rng, ((350.0, 900.0, 0.018, 1.0),))), at, 0.4)
        at += rng.uniform(0.07, 0.16)
    return room(x, rng, 0.12, 0.05)


def mob_data_bank_rewind(rng, v):
    """The reels run back: a light, high whirr with the spokes chattering past faster and faster, and a soft stop."""
    dur = 0.55
    n = n_of(dur)
    t = np.arange(n) / SR
    rise = env_points(n, [(0, 0), (0.06, 0.6), (0.42, 1.0), (0.55, 0.0)])
    air = svf(white(n, rng), 2500 + 2500 * (t / dur) ** 0.7, 1.2, "bp") * rise * wobble(n, rng, 50.0, 0.6, 1.0)
    x = bed(air, -22)
    at, gap = 0.01, 0.034
    while at < dur - 0.07:  # the spokes: kyururururu
        place(x, small_hit(rng, 2600.0 + 2500.0 * at / dur, 0.006, 8000), at, 0.5 + 0.5 * at / dur)
        at += gap
        gap = max(0.009, gap * 0.9)
    x = np.concatenate([lp(x, 7500), np.zeros(n_of(0.2))])
    place(x, norm(burst(0.08, rng, ((250.0, 900.0, 0.03, 1.0), (900.0, 3500.0, 0.015, 0.8)))), dur - 0.01, 0.6)
    return room(x, rng, 0.14, 0.06)


def mob_data_bank_register(rng, v):
    """A spawn egg taken in and written down: its drawer pushed home with a clack, and the head stepping twice over the
    tape, the second tick the higher - kachat, chi-chi. Nothing turns in it: the reels' stepping and their running back
    are the Bank's other two sounds."""
    x = np.zeros(n_of(0.42))
    place(x, norm(burst(0.06, rng, ((180.0, 600.0, 0.03, 1.0), (600.0, 2400.0, 0.012, 0.7)))), 0.0, 0.8)  # the drawer's stop
    place(x, norm(clang(0.16, rng, float(rng.uniform(1000, 1200)), 6500.0, 0.05, count=24, hard=0.7)), 0.004, 0.55)  # its latch
    at = 0.13 + rng.uniform(0, 0.015)
    place(x, small_hit(rng, 1700.0, 0.014, 6000), at, 0.5)
    place(x, small_hit(rng, 2300.0, 0.014, 7000), at + 0.075 + rng.uniform(0, 0.01), 0.6)
    return room(lp(x, 8000), rng, 0.14, 0.06)


def centrifuge_run(rng, v):
    """A rotor at speed: the air dragged round in a smooth, held whir, a faint throb where it is not quite true."""
    dur = 2.0
    n = n_of(dur)
    t = np.arange(n) / SR
    spin = harmonics(n, rng, 311.0, [1.0, 0.4, 0.25, 0.1, 0.05], width=0.025, steady=0.4)  # the same in every variant
    drag = svf(white(n, rng), 622.0, 6.0, "bp") + 0.6 * svf(white(n, rng), 1244.0, 6.0, "bp")
    air = bp(colored(n, rng, -4), 300, 2500) * wobble(n, rng, 2.0, 0.8, 1.0)
    throb = 1 + 0.1 * np.sin(2 * np.pi * 5.5 * t + rng.uniform(0, 2 * np.pi))
    x = (bed(spin, -22) + bed(drag, -20) + bed(air, -23)) * throb
    return fade(lp(x, 5500), 0.3, 0.6)


def dye_works_run(rng, v):
    """A vat of dye liquor on the boil: slow, round bubbles breaking thickly, the vat's wall humming to them."""
    dur = 1.65
    n = n_of(dur)
    bub = boil(dur, rng, 38, 220, 1100, sigma=0.6, density=wobble(n, rng, 2.5, 0.4, 1.0), splash=0.3, rise=0.08)[:n]
    vat = bub + 0.45 * reson_bank(bub, [(float(rng.uniform(300, 340)), 5.0, 1.0), (float(rng.uniform(610, 670)), 4.0, 0.5)])
    stir = lp(bp(colored(n, rng, -4), 250, 1200) * wobble(n, rng, 1.6, 0.2, 1.0), 1800, 4)
    x = fade(mix(norm(vat), bed(stir, -28)), 0.12, 0.4)
    return room(lp(x, 5000), rng, 0.18, 0.07)


TERMINAL_HEAD = dict(lo=1400.0, hi=4400.0, count=36, t60_lo=0.035, t60_hi=0.014, tilt=-1.2)


def storage_terminal_run(rng, v):
    """A terminal left on: its small fan's air, on at once and thin below 400 Hz, a faint note of the fan in it,
    a few ticks as it looks something up. A sawtooth hum was a buzzer left on (the review of 2026-12-02); a band
    of low air fading in is an explosion to the judges."""
    dur = 2.0
    n = n_of(dur)
    t = np.arange(n) / SR
    blade = 28.0 * 5.0
    breath = slow_curve(n, rng, 1.1, 0.9, 1.0)
    air = bp(colored(n, rng, -4.0), 380.0, 1700.0) * (1.0 + 0.22 * np.sin(2.0 * np.pi * blade * t + float(rng.uniform(0.0, 2.0 * np.pi)))) * breath
    whir = band_tone(n, rng, 470.0, width=0.06, steady=0.0) * breath
    x = bed(air, -21.0) + bed(whir, -25.0)
    at = float(rng.uniform(0.28, 0.52))
    for k in range(3 + v % 3):
        if at < dur - 0.35:
            tk_b = blow_of(rng, 0.02, ((1100.0, 3800.0, 0.005, 1.0),), 0.0005, tilt=-1.6)
            tk_r = ring_of(0.05, part_modes("storage_terminal.head", **TERMINAL_HEAD), rng)
            gain = float(rng.uniform(0.16, 0.26))
            place(x, tk_b, at, gain)
            place(x, norm(tk_r), at + 0.0005, 0.65 * gain)
        at += float(rng.uniform(0.055, 0.12)) if k % 2 == 0 else float(rng.uniform(0.24, 0.44))
    x = fade(lp(hp(x, 350.0), 4200.0, 3), 0.04, 0.3)
    return room(x, rng, 0.14, 0.05, tone=3200.0)


# ------------------------------------------------------------------ work sounds: the workshop's powered benches

def woodcutter_run(rng, v):
    """A saw bench: a circular blade biting through a board - the teeth's rasp (one tooth rate, every variant),
    the wood tearing, chips thrown off, the bench answering. Not settled: no judge hears a saw in it (a vacuum
    cleaner, static), nor did any in the whine it replaces (compressed air, a strong wind: the review of
    2026-12-02) or in six other ways tried then - teeth as strokes ringing in the blade, a whine on the tooth
    rate, the top left open. The user's ear put this one over the whine. A sustained cut is where computing a
    sound has failed before."""
    dur = 1.2
    n = n_of(dur)
    t = np.arange(n) / SR
    turn = 43.0
    teeth = turn * 28.0
    feed = env_points(n, [(0.0, 0.15), (0.14, 0.35), (0.28, 1.0), (0.78, 0.92), (0.96, 0.35), (1.2, 0.15)])
    grain_load = slow_curve(n, rng, 4.5, 0.72, 1.0)
    cut_env = feed * grain_load
    f_tooth = teeth * (1.0 - 0.035 * feed)
    phase_j = 2.0 * np.pi * np.cumsum(f_tooth * (1.0 + 0.012 * wobble(n, np.random.default_rng(35), 35.0))) / SR
    tooth_drive = np.tanh(1.8 * np.sin(phase_j) + 0.7 * np.sin(2.0 * phase_j + 0.6))
    tooth_band = bp(tooth_drive * (0.45 + 0.55 * white(n, rng)), 550.0, 3200.0)
    untrue = 1.0 + 0.22 * np.sin(2.0 * np.pi * turn * t + rng.uniform(0.0, 2.0 * np.pi))
    tears = cracks(dur, rng, 150.0, lo=420.0, hi=2400.0, sigma=0.75, density=np.clip(cut_env, 0.05, 1.0), ms=(2.0, 9.0), ring=0.06)[:n]
    kerf_body = bp(colored(n, rng, -2.5), 350.0, 1900.0) * (cut_env ** 1.3) * wobble(n, rng, 55.0, 0.5, 1.0)
    chips = crackles(dur, rng, 55.0, f_lo=1200.0, f_hi=3800.0, sigma=0.8, density=np.clip(feed, 0.0, 1.0), ms=(0.6, 2.2))[:n]
    x = (
        bed(tooth_band, -19.0) * (0.35 + 0.65 * feed)
        + 0.55 * norm(tears) * (0.25 + 0.75 * feed)
        + bed(kerf_body, -21.0)
        + 0.12 * norm(chips)
    ) * untrue
    x = boxed(x, rng, 220.0, 720.0, count=3, q=(2.0, 4.0), amount=0.22, cut=4400.0)
    x = fade(lp(hp(x, 140.0), 4500.0, 4), 0.1, 0.26)
    return room(x, rng, 0.18, 0.07, tone=3600.0)


SMITH_ANVIL = dict(lo=260.0, hi=4200.0, count=104, t60_lo=0.34, t60_hi=0.09, tilt=-1.15)
SMITH_TUP = dict(lo=420.0, hi=4600.0, count=84, t60_lo=0.18, t60_hi=0.055, tilt=-1.05)


def powered_smithing_table_run(rng, v):
    """A small power hammer on its crank: three measured blows on a hot piece - the anvil dense iron ringing a
    third of a second, the tup, dull weight under them, a small tick as the crank comes round. A drum's thud
    under it was a pile driver (the review of 2026-12-02); the anvil damped to a fifth of a second is a knock on
    a door."""
    beat = 0.36
    x = np.zeros(n_of(beat * 3 + 0.4))
    at = float(rng.uniform(0.0, 0.02))
    for k in range(3):
        gain = float(rng.uniform(0.84, 1.0))
        hit = blow_of(rng, 0.14, ((110.0, 340.0, 0.065, 0.8), (340.0, 1500.0, 0.032, 1.0), (1500.0, 4200.0, 0.012, 0.4)), 0.004, tilt=-2.2)
        weight = thud(0.20, rng, f=82.0, t60=0.09, tone=0.0, top=1100.0)
        anvil = ring_of(0.5, part_modes("smithing.anvil", **SMITH_ANVIL), rng)
        tup = ring_of(0.3, part_modes("smithing.tup", **SMITH_TUP), rng)
        place(x, hit, at, 0.6 * gain)
        place(x, norm(weight), at, 0.3 * gain)
        place(x, norm(anvil), at + 0.001, 1.0 * gain)
        place(x, norm(tup), at + 0.001, 0.5 * gain)
        crank_at = at + beat * 0.55
        place(x, blow_of(rng, 0.03, ((650.0, 2600.0, 0.009, 1.0),), 0.001, tilt=-1.6), crank_at, 0.08)
        at += beat * float(rng.uniform(0.98, 1.02))
    x = lp(hp(x, 70.0), 4800.0, 3)
    return room(x, rng, 0.24, 0.10, tone=3400.0)


def powered_loom_run(rng, v):
    """A loom at work, twice over: the shuttle thrown across with a whisper and knocking into its box, then the reed
    beating the weft up with a soft, padded thump. Wooden and dry."""
    pick = 0.46  # a pick: the same in every variant
    x = np.zeros(n_of(pick * 2 + 0.22))
    at = rng.uniform(0.0, 0.02)
    for k in range(2):
        n = n_of(0.1)
        fly = bp(colored(n, rng, -2), 1500, 4500) * env_points(n, [(0, 0), (0.02, 1), (0.08, 0.7), (0.1, 0)])
        place(x, norm(fly), at, 0.1)
        knock = norm(burst(0.09, rng, ((350.0, 1100.0, 0.03, 1.0), (1100.0, 3800.0, 0.014, 0.6), (3800.0, 7000.0, 0.005, 0.2))))
        place(x, knock, at + 0.1, rng.uniform(0.75, 1.0))
        beat_at = at + 0.26 + rng.uniform(-0.01, 0.01)
        place(x, norm(burst(0.14, rng, WOOD, tilt=-3.0)), beat_at, 0.7)
        place(x, norm(thud(0.16, rng, 115.0, 0.05, tone=0.2, top=1200.0)), beat_at, 0.5)
        at += pick * rng.uniform(0.98, 1.02)
    return room(lp(hp(x, 70), 6000), rng, 0.16, 0.07)


# ------------------------------------------------------------------ work sounds: digging and placing

QUARRY_BIT = part_modes("quarry.bit", 280.0, 2800.0, 28, 1.0, 1.0, -1.2)


def quarry_run(rng, v):
    """A drill head biting into rock at a steady turn: the bit's grind ringing in its own steel (the same in
    every variant), stone crumbling at each bite, a chunk giving way now and then, rounded and off the beat. A
    low swell and a high rub apart were two sounds (the review of 2026-12-02); a hard blow on every other beat is
    a machine gun."""
    dur = 1.58
    n = n_of(dur)
    t = np.arange(n) / SR
    step = 0.34
    bites = []
    pos = 0.05 + float(rng.uniform(0.0, 0.04))
    while pos < dur - 0.18:
        bites.append(pos)
        pos += step * float(rng.uniform(0.92, 1.08))
    bite_env = np.full(n, 0.08)
    for at in bites:
        bite_env = np.maximum(bite_env, np.exp(-((t - (at + 0.05)) / 0.11) ** 2))
    chatter = 0.45 + 0.55 * np.abs(np.sin(np.pi * 26.0 * t + float(rng.uniform(0.0, np.pi)))) ** 2
    raw = bp(colored(n, rng, -2.6), 240.0, 2600.0) * bite_env * chatter * slow_curve(n, rng, 3.2, 0.65, 1.0)
    drill = reson_bank(raw, [(f, 14.0, a) for f, _, a in QUARRY_BIT]) + 0.16 * raw
    crunch = crunches(dur, rng, 80.0, f_lo=280.0, f_hi=1700.0, sigma=0.75, density=np.clip(bite_env, 0.0, 1.0), ms=(7.0, 24.0), q=(1.2, 2.8))[:n]
    rubble = cracks(dur, rng, 40.0, lo=500.0, hi=2800.0, sigma=0.82, density=np.clip(bite_env, 0.0, 1.0), ms=(2.5, 12.0), ring=0.0)[:n]
    x = mix(0.9 * norm(crunch), 0.3 * norm(rubble), bed(drill, -19.0))
    for k, at in enumerate(bites):
        if k % 2 == 0:
            gain = float(rng.uniform(0.7, 1.0))
            chunk = blow_of(rng, 0.16, ((150.0, 450.0, 0.075, 1.0), (450.0, 1400.0, 0.04, 0.7)), 0.018, tilt=-2.6)
            place(x, chunk, at + float(rng.uniform(0.03, 0.09)), 0.25 * gain)
    x = boxed(x, rng, 190.0, 680.0, count=3, q=(1.8, 3.2), amount=0.2, cut=3400.0)
    x = fade(lp(hp(x, 100.0), 3400.0, 3), 0.05, 0.28)
    return room(x, rng, 0.26, 0.11, tone=2800.0)


BREAKER_CHISEL = dict(lo=420.0, hi=4600.0, count=88, t60_lo=0.22, t60_hi=0.065, tilt=-1.0)


def block_breaker_run(rng, v):
    """A steel chisel hammered into stone: five or six blows, the chisel ringing, chips breaking away. Eighteen
    light taps a second were a woodpecker (the review of 2026-12-02); the blows left bare are chopping on a
    board."""
    dur = 0.86
    n = n_of(dur)
    t = np.arange(n) / SR
    x = np.zeros(n)
    step = 0.125
    blow_env = np.zeros(n)
    at = 0.015 + float(rng.uniform(0.0, 0.01))
    for k in range(5 + v % 2):
        if at > dur - 0.12:
            break
        gain = (0.85, 0.92, 0.78, 1.0, 0.88, 0.95)[k % 6] * float(rng.uniform(0.92, 1.04))
        blow_env = np.maximum(blow_env, np.exp(-((t - (at + 0.02)) / 0.045) ** 2))
        hit = blow_of(rng, 0.08, ((200.0, 600.0, 0.035, 0.7), (600.0, 2000.0, 0.022, 1.0), (2000.0, 4000.0, 0.009, 0.4)), 0.004, tilt=-2.0)
        chisel = ring_of(0.24, part_modes("block_breaker.chisel", **BREAKER_CHISEL), rng)
        place(x, hit, at, 0.5 * gain)
        place(x, norm(chisel), at + 0.001, 0.75 * gain)
        at += step * float(rng.uniform(0.92, 1.08))
    crunch = crunches(dur, rng, 75.0, f_lo=350.0, f_hi=1900.0, sigma=0.75, density=np.clip(blow_env, 0.0, 1.0), ms=(4.0, 16.0), q=(1.3, 3.0))[:n]
    chips = cracks(dur, rng, 60.0, lo=700.0, hi=3400.0, sigma=0.8, density=np.clip(blow_env, 0.0, 1.0), ms=(1.5, 6.5), ring=0.0)[:n]
    x = mix(x, 0.7 * norm(crunch), 0.35 * norm(chips))
    x = fade(lp(hp(x, 110.0), 4400.0, 3), 0.008, 0.14)
    return room(x, rng, 0.20, 0.09, tone=3400.0)


def block_placer_run(rng, v):
    """A pusher: air let in, the block slid out, set down with a knock."""
    x = np.zeros(n_of(0.55))
    place(x, norm(hiss(0.2, rng, 6500, 3200, 0.008, 0.16)), 0.0, 0.3)
    n = n_of(0.14)
    slide = svf(colored(n, rng, -3), env_points(n, [(0, 400), (0.14, 1300)]), 1.5, "bp") * env_points(n, [(0, 0), (0.03, 1), (0.11, 0.8), (0.14, 0)])
    place(x, norm(slide), 0.04, 0.3)
    place(x, norm(clunk(rng, float(rng.uniform(390, 460)), 0.1, 0.7, (150, 85))), 0.17 + rng.uniform(-0.01, 0.01), 1.0)
    return room(lp(x, 7000), rng, 0.22, 0.1)


def loading_arm_pick(rng, v):
    """An arm reaching and gripping: a short whine of its joint, the fingers closing with a double tick."""
    x = np.zeros(n_of(0.3))
    n = n_of(0.1)
    joint = whirr(n, rng, 900, 1350, q=8.0, tone=0.3) * env_points(n, [(0, 0), (0.02, 1), (0.08, 0.8), (0.1, 0)])
    place(x, lp(norm(joint), 5000), 0.02, 0.16)
    place(x, small_hit(rng, float(rng.uniform(1500, 1800)), 0.02), 0.13, 1.0)
    place(x, small_hit(rng, float(rng.uniform(2100, 2500)), 0.015), 0.148 + rng.uniform(0, 0.006), 0.6)
    return room(x, rng, 0.14, 0.06)


def loading_arm_drop(rng, v):
    """The fingers letting go, and the thing landing in the machine's hopper."""
    x = np.zeros(n_of(0.36))
    place(x, small_hit(rng, float(rng.uniform(1900, 2300)), 0.014), 0.0, 0.5)
    at = 0.07 + rng.uniform(-0.01, 0.01)
    place(x, norm(thud(0.16, rng, 105.0, 0.05, tone=0.25, top=1500.0)), at, 0.8)
    place(x, norm(burst(0.12, rng, WOOD)), at, 0.8)
    place(x, small_hit(rng, float(rng.uniform(1200, 1600)), 0.02, 4000), 0.13 + rng.uniform(0, 0.02), 0.2)
    return room(x, rng, 0.18, 0.08)


# ------------------------------------------------------------------ a hand on the machines

def wrench_set(rng, v):
    """A setting turned over with the Wrench: the detent going home with a solid clack, a lighter click after it."""
    x = np.zeros(n_of(0.24))
    place(x, small_hit(rng, float(rng.uniform(1250, 1450)), 0.03, 6500), 0.0, 1.0)
    place(x, norm(burst(0.06, rng, ((350.0, 950.0, 0.02, 1.0),))), 0.0, 0.6)
    place(x, small_hit(rng, float(rng.uniform(2300, 2700)), 0.015), 0.058 + rng.uniform(-0.005, 0.005), 0.5)
    return room(x, rng, 0.12, 0.05, tone=5000)


def shaft_shift(rng, v):
    """A clutch or gear thrown: the dogs grating for an instant, then meeting with a clunk."""
    x = np.zeros(n_of(0.6))
    grate = cracks(0.05, rng, 320, 1200, 5000, sigma=0.5, ms=(0.5, 2.0), ring=0.3)
    place(x, norm(grate), 0.0, 0.35)
    place(x, norm(clunk(rng, float(rng.uniform(260, 310)), 0.3, 0.8, (160, 92))), 0.045, 1.0)
    return room(lp(x, 7500), rng, 0.18, 0.08)


# ------------------------------------------------------------------ the steelworks

DOOR = dict(lo=190.0, hi=4600.0, count=105, t60_lo=0.5, t60_hi=0.18, tilt=-0.85)
LATCH = dict(lo=480.0, hi=5000.0, count=76, t60_lo=0.16, t60_hi=0.05, tilt=-0.9)


def brick_furnace_formed(rng, v):
    """A heavy cast-iron furnace door swung shut, and its latch dropping home: one door and one latch, the same
    in both sounds. Many close modes dying within half a second, dull weight under them: a plate left ringing for
    a second on a few modes was an empty drum struck with a rubber mallet (the review of 2026-12-02), and a door
    dead in a fifth of a second is a knock on wood."""
    x = np.zeros(n_of(1.0))
    ring = ring_of(0.9, part_modes("brick_furnace.door", **DOOR), rng)
    blow = blow_of(rng, 0.2, ((90.0, 260.0, 0.11, 1.0), (260.0, 1200.0, 0.05, 0.8), (1200.0, 4000.0, 0.018, 0.35)), 0.0015, tilt=-2.5)
    weight = thud(0.3, rng, f=78.0, t60=0.13, tone=0.0, top=1500.0)
    place(x, blow, 0.0, 0.6)
    place(x, norm(ring), 0.002, 1.0)
    place(x, norm(weight), 0.0, 0.4)
    latch_at = 0.13 + float(rng.uniform(-0.01, 0.015))
    place(x, blow_of(rng, 0.06, ((320.0, 1400.0, 0.022, 1.0), (1400.0, 4800.0, 0.01, 0.6)), 0.0005), latch_at, 0.4)
    place(x, norm(ring_of(0.32, part_modes("brick_furnace.latch", **LATCH), rng)), latch_at + 0.001, 0.42)
    x = lp(hp(x, 60.0), 5200.0, 3)
    return room(x, rng, 0.3, 0.12, tone=3200.0)


def brick_furnace_unformed(rng, v):
    """The latch knocked up, and the same door coming off its seat: lighter than its closing, the door only
    stirred."""
    x = np.zeros(n_of(0.9))
    place(x, blow_of(rng, 0.05, ((360.0, 1600.0, 0.018, 1.0), (1600.0, 5000.0, 0.009, 0.6)), 0.0004), 0.0, 0.6)
    place(x, norm(ring_of(0.3, part_modes("brick_furnace.latch", **LATCH), rng)), 0.001, 0.62)
    swing_at = 0.075 + float(rng.uniform(-0.008, 0.01))
    ring = ring_of(0.7, part_modes("brick_furnace.door", **DOOR, damp=0.75), rng)
    blow = blow_of(rng, 0.14, ((110.0, 380.0, 0.07, 1.0), (380.0, 1600.0, 0.035, 0.7), (1600.0, 4200.0, 0.014, 0.3)), 0.002, tilt=-2.2)
    place(x, blow, swing_at, 0.5)
    place(x, norm(ring), swing_at + 0.002, 0.9)
    place(x, norm(thud(0.2, rng, f=85.0, t60=0.09, tone=0.0, top=1500.0)), swing_at, 0.35)
    x = lp(hp(x, 70.0), 5400.0, 3)
    return room(x, rng, 0.28, 0.11, tone=3200.0)


def furnace_roar(rng, v):
    """A blast furnace at work: the fire's deep roar and the blast's rush in it, never quite even, nothing breaking up."""
    dur = 2.4
    n = n_of(dur)
    deep = bp(colored(n, rng, -4), 110, 700) * wobble(n, rng, 7.0, 0.55, 1.0)
    blast = bp(colored(n, rng, -2), 420, 2400) * wobble(n, rng, 2.2, 0.55, 1.0) * wobble(n, rng, 15.0, 0.75, 1.0)
    sparks = cracks(dur, rng, 8, 1200, 4500, sigma=0.8, ms=(1, 5), ring=0.1)[:n]
    x = mix(bed(deep, -19), bed(blast, -22), 0.12 * norm(sparks))
    return room(fade(lp(hp(x, 100), 5000), 0.3, 0.7), rng, 0.35, 0.12)


def coke_oven_run(rng, v):
    """Coal baking behind a door: a slow fire's soft snapping, a piece settling, the flames' low flutter."""
    dur = 2.1
    n = n_of(dur)
    snaps = crackles(dur, rng, 13, 700, 4000, sigma=0.9, density=wobble(n, rng, 2.5, 0.15, 1.0))[:n]
    settle = cracks(dur, rng, 1.8, 300, 1200, sigma=0.4, ms=(8, 22), ring=0.0)[:n]
    flame = bp(colored(n, rng, -5), 150, 800) * wobble(n, rng, 7.0, 0.3, 1.0) * wobble(n, rng, 1.5, 0.6, 1.0)
    x = mix(norm(snaps), 0.4 * norm(settle), bed(flame, -32))
    x = fade(boxed(x, rng, 250, 800, 3, amount=0.2, cut=4800), 0.2, 0.6)
    return room(x, rng, 0.25, 0.09)


def sinter_machine_run(rng, v):
    """Burners over a moving grate: a sharp, busy crackle, the ore popping as it fuses."""
    dur = 1.6
    n = n_of(dur)
    snap = crackles(dur, rng, 48, 1500, 7000, sigma=0.9, density=wobble(n, rng, 4.0, 0.3, 1.0), ms=(0.4, 3.0))[:n]
    pops = crunches(dur, rng, 4, 500, 1600, sigma=0.5, ms=(4, 12), q=(1.5, 3.0))[:n]
    burner = bp(colored(n, rng, -4), 200, 1500) * wobble(n, rng, 9.0, 0.6, 1.0)
    x = mix(norm(snap), 0.5 * norm(pops), bed(burner, -35))
    return room(fade(lp(x, 8500), 0.1, 0.4), rng, 0.25, 0.09)


def converter_run(rng, v):
    """Air blown through molten iron: a deep, burning roar, the jet's rush over it, sparks spat out of the mouth."""
    dur = 2.2
    n = n_of(dur)
    burn = bp(colored(n, rng, -3), 150, 1500) * wobble(n, rng, 9.0, 0.55, 1.0) * wobble(n, rng, 1.8, 0.75, 1.0)
    jet = bp(colored(n, rng, -2), 1200, 4000) * wobble(n, rng, 14.0, 0.6, 1.0)
    sparks = cracks(dur, rng, 30, 2000, 6000, sigma=0.9, ms=(0.8, 3.5), ring=0.1)[:n]
    x = mix(bed(burn, -15), bed(jet, -24), 0.25 * norm(sparks))
    return room(fade(lp(hp(x, 90), 6500), 0.25, 0.65), rng, 0.35, 0.12)


def converter_done(rng, v):
    """The blow ending: the roar sinking and falling away, the last sparks."""
    dur = 1.4
    n = n_of(dur)
    t = np.arange(n) / SR
    sink = env_points(n, [(0, 0), (0.18, 1.0), (0.45, 0.6), (1.4, 0.0)])
    fall = svf(colored(n, rng, -2), 350 + 3000 * np.exp(-t / 0.4), 0.8, "lp") * sink * wobble(n, rng, 12.0, 0.7, 1.0)
    low = bp(colored(n, rng, -5), 70, 260) * sink
    sparks = crackles(dur, rng, 30, 2000, 7000, sigma=0.9, density=sink, ms=(0.4, 2.5))[:n]
    x = mix(bed(hp(fall, 120), -15), bed(low, -26), 0.2 * norm(sparks))
    return room(lp(x, 7000), rng, 0.35, 0.13)


def arc_furnace_run(rng, v):
    """An arc struck on scrap: it spits and tears in fits, never holding - a harsh, bright crackle, a snarl in it."""
    dur = 1.6
    n = n_of(dur)
    t = np.arange(n) / SR
    fits = np.clip(wobble(n, rng, 9.0, -0.5, 1.0), 0, 1) ** 1.5
    spit = crackles(dur, rng, 520, 1500, 9000, sigma=0.9, density=fits, ms=(0.2, 1.5))[:n]
    tear = np.abs(np.sin(2 * np.pi * 58.0 * np.cumsum(1 + 0.15 * wobble(n, rng, 25.0)) / SR)) ** 6  # the arc catching again and again, unevenly
    snarl = bp(white(n, rng), 900, 7500) * tear * fits
    melt = bp(colored(n, rng, -6), 70, 240) * wobble(n, rng, 4.0, 0.5, 1.0)
    x = mix(norm(spit), bed(snarl, -20), bed(melt, -35))
    return room(fade(lp(x, 10000), 0.08, 0.35), rng, 0.3, 0.1)


def arc_furnace_done(rng, v):
    """The melt done: the arc sputtering out, and the breaker dropping open."""
    dur = 1.15
    n = n_of(dur)
    t = np.arange(n) / SR
    dying = np.clip(wobble(n, rng, 8.0, -0.4, 1.0), 0, 1) * np.exp(-t / 0.3)
    spit = crackles(dur, rng, 480, 1500, 9000, sigma=0.9, density=dying, ms=(0.2, 1.5))[:n]
    tear = np.abs(np.sin(2 * np.pi * 58.0 * np.cumsum(1 + 0.15 * wobble(n, rng, 25.0)) / SR)) ** 6
    x = mix(norm(spit), bed(bp(white(n, rng), 900, 7500) * tear * dying, -22))
    x = np.concatenate([x, np.zeros(n_of(0.3))])
    place(x, norm(clunk(rng, float(rng.uniform(330, 400)), 0.14, 0.8, (150, 80))), 0.8 + rng.uniform(-0.03, 0.03), 0.8)
    return room(lp(x, 10000), rng, 0.3, 0.12)


TAP_BAR = dict(lo=260.0, hi=4200.0, count=100, t60_lo=0.42, t60_hi=0.13, tilt=-1.0)


def blast_furnace_tap(rng, v):
    """The taphole knocked open and the iron let run: a heavy steel bar's blow (dense, weight under it), then the
    pour - low, heavy, thick. The bar was a tin can's clank (the review of 2026-12-02); the pour is the one the
    judges call molten metal pouring, a little higher and thinner at the bottom (lower and swelling it is far
    thunder, an explosion)."""
    dur = 1.9
    n = n_of(dur)
    x = np.zeros(n)
    bar_blow = blow_of(rng, 0.15, ((110.0, 360.0, 0.075, 1.0), (360.0, 1600.0, 0.036, 0.9), (1600.0, 4200.0, 0.014, 0.4)), 0.004, tilt=-2.2)
    bar_ring = ring_of(0.62, part_modes("blast_furnace.bar", **TAP_BAR), rng)
    place(x, bar_blow, 0.0, 0.5)
    place(x, norm(bar_ring), 0.001, 0.75)
    place(x, norm(thud(0.22, rng, f=82.0, t60=0.10, tone=0.0, top=1200.0)), 0.0, 0.3)
    run = env_points(n, [(0, 0), (0.12, 0.0), (0.3, 1.0), (1.2, 0.8), (1.9, 0.0)])
    pour = bp(colored(n, rng, -4), 220, 1500) * run * wobble(n, rng, 11.0, 0.55, 1.0)
    thick = breathy_boil(dur, rng, 26, 160, 700, sigma=0.6, density=run, splash=0.3, breath=0.5, rise=0.08)[:n]
    sparks = cracks(dur, rng, 30, 2000, 5000, sigma=0.8, density=run, ms=(0.6, 2.5), ring=0.0)[:n]
    x = mix(x, bed(pour, -19), 0.6 * norm(thick), 0.1 * norm(sparks))
    return room(lp(hp(x, 90.0), 5200.0, 3), rng, 0.35, 0.13)


def tar_still_run(rng, v):
    """Tar at the boil: big, slow bubbles heaving up and breaking with a thick plop."""
    dur = 1.65
    n = n_of(dur)
    heave = boil(dur, rng, 13, 140, 560, sigma=0.5, density=wobble(n, rng, 2.0, 0.4, 1.0), splash=0.5, rise=0.06)[:n]
    plop = cracks(dur, rng, 7, 300, 1100, sigma=0.4, ms=(4, 10), ring=0.0)[:n]
    simmer = boil(dur, rng, 34, 500, 1500, sigma=0.5, splash=0.3)[:n]
    thick = bp(colored(n, rng, -4), 150, 900) * wobble(n, rng, 5.0, 0.2, 1.0)
    still = mix(norm(heave), 0.3 * norm(plop), 0.2 * norm(simmer), bed(thick, -27))
    still = still + 0.35 * reson_bank(still, [(float(rng.uniform(250, 290)), 4.0, 1.0), (float(rng.uniform(540, 600)), 4.0, 0.5)])
    return room(fade(lp(still, 4500), 0.1, 0.4), rng, 0.2, 0.08)


def desulfurizer_run(rng, v):
    """Gas driven through the bed: a long, even hiss, soft at the top, the pipework breathing with it."""
    dur = 1.35
    n = n_of(dur)
    gas = svf(white(n, rng), 2800 + 500 * wobble(n, rng, 1.5), 0.9, "bp") * wobble(n, rng, 3.0, 0.75, 1.0) * wobble(n, rng, 30.0, 0.8, 1.0)
    pipe = reson_bank(colored(n, rng, -2), [(float(rng.uniform(550, 650)), 3.0, 1.0), (float(rng.uniform(1100, 1300)), 3.0, 0.6)])
    x = mix(bed(gas, -16), bed(pipe, -27))
    return room(fade(lp(x, 4500), 0.2, 0.5), rng, 0.2, 0.07, tone=4000)


# ------------------------------------------------------------------ the power wire and the Hand Truck

def wire_tie(rng, v):
    """A copper wire made fast: drawn tight about its insulator - a few dry ticks as the turns bite, closer and closer -
    and nipped; the span answering faintly, duller than a steel rope's."""
    x = np.zeros(n_of(0.42))
    at, gap = 0.0, 0.03
    for k in range(5):
        place(x, small_hit(rng, float(rng.uniform(2600, 3400)), 0.008, 8000), at, 0.3 + 0.1 * k)
        place(x, norm(burst(0.03, rng, ((900.0, 3500.0, 0.008, 1.0),))), at, 0.25)
        at += gap
        gap *= 0.78
    at += 0.012
    place(x, small_hit(rng, float(rng.uniform(1900, 2300)), 0.03, 7500), at, 1.0)  # the nip
    place(x, norm(burst(0.05, rng, ((300.0, 1200.0, 0.02, 1.0),))), at, 0.5)
    f = float(rng.uniform(300, 350))
    span = modal(0.3, [(f * k * (1 + 0.001 * k * k), 0.14 / k ** 0.5, 1.0 / k) for k in range(1, 7)])  # soft copper, soon still
    place(x, norm(span), at + 0.004, 0.1)
    return room(x, rng, 0.16, 0.06)


def wire_snip(rng, v):
    """A copper wire cut through: the cutter's jaws biting and meeting with a hard little snap, the pull in the wire gone
    at once - its end flicking against the fitting, twice, and nothing ringing on."""
    x = np.zeros(n_of(0.36))
    place(x, norm(burst(0.04, rng, ((1500.0, 7000.0, 0.005, 1.0), (500.0, 1500.0, 0.012, 0.5)))), 0.0, 1.0)  # the bite
    place(x, small_hit(rng, float(rng.uniform(3000, 3600)), 0.012, 9000), 0.0, 0.7)
    place(x, small_hit(rng, float(rng.uniform(2200, 2600)), 0.02, 8000), 0.014 + rng.uniform(0, 0.004), 0.8)  # the jaws meeting
    at = 0.09 + rng.uniform(0, 0.02)
    for k in range(2):
        place(x, small_hit(rng, float(rng.uniform(1500, 2100)), 0.012, 6000), at, 0.28 * 0.6 ** k)
        at += rng.uniform(0.05, 0.08)
    return room(lp(x, 9000), rng, 0.15, 0.06)


def hand_truck_roll(rng, v):
    """A Hand Truck pushed (played round and round, quicker and louder the faster it goes): two small wheels over the
    ground - a low, dry, even rumble, their turning just felt in it - and nothing over it. Made whole (Loop), not folded.
    The user took this loop by ear (2026-11-15) over a lower one, and it had the frame's light chatter in it then (many
    small ticks at 700 to 4500 Hz, 7 dB under the rumble). Pushing the truck in the game they wanted that gone - the
    rattle mixed into the low rumble is out of place, the low rumble alone will do - so this is the rumble they heard,
    from the seed it was heard with, and the frame says nothing."""
    rng = sfx.rng_for(MODID, "entity.hand_truck.roll.light", 0)
    loop = Loop(2.0)
    lead = loop.lead(rng, 0.004)
    ground = loop.noise(rng, 140.0, 1100.0, tilt=-4.0) * loop.slow(rng, ((3, 1.0), (5, 0.7), (8, 0.5), (13, 0.4)), 0.65, 1.0)
    ground = ground * loop.turn(rng, 11.0, lead, 0.14)  # the wheels' turning, at the pace it is made at
    return loop.room(loop.keep(ground, 110.0, 6500.0), rng, 0.16, 0.06)


# ------------------------------------------------------------------ the zipline and the ropeway

def zipline_hook(rng, v):
    """The handle's pulley dropped onto the cable: a hard little clack, and the cable answering along its length."""
    x = np.zeros(n_of(0.45))
    place(x, norm(clang(0.25, rng, float(rng.uniform(1200, 1500)), 7500.0, 0.1, count=26, hard=0.8)), 0.0, 1.0)
    place(x, small_hit(rng, float(rng.uniform(2300, 2800)), 0.015), 0.022 + rng.uniform(0, 0.006), 0.45)
    f = float(rng.uniform(400, 450))
    cable = modal(0.4, [(f * k * (1 + 0.0006 * k * k), 0.3 / k ** 0.6, 1.0 / k) for k in range(1, 9)])  # a taut steel string
    place(x, norm(cable), 0.004, 0.14)
    return room(x, rng, 0.2, 0.08)


def zipline_roll(rng, v):
    """A pulley running down a steel cable (played round and round, higher and louder the faster it goes): the
    wheel's whir, the cable singing under it, the bearing's tick."""
    loop, cross = 1.6, 0.25
    dur = loop + cross
    n = n_of(dur)
    t = np.arange(n) / SR
    turn = 30.0  # wheel turns a second at the pitch it is made at
    whir = bp(colored(n, rng, -2), 700, 2900) * (1 + 0.3 * np.sin(2 * np.pi * turn * t)) * wobble(n, rng, 2.5, 0.8, 1.0)
    sing = reson_bank(whir, [(520.0, 28.0, 1.0), (1135.0, 30.0, 0.8), (1790.0, 30.0, 0.6), (2660.0, 26.0, 0.35)])

    def tick(r, i):
        return small_hit(r, 3100.0, 0.006, 7000)

    bearing = pulses(dur, rng, turn, tick, jitter=0.03, amp_jitter=0.4)
    x = mix(bed(whir, -18), bed(sing, -19), 0.1 * norm(bearing))
    return loopable(x, loop, cross)


def zipline_unhook(rng, v):
    """Let go: the pulley lifting off with a click, the cable freed and springing a little."""
    x = np.zeros(n_of(0.34))
    place(x, small_hit(rng, float(rng.uniform(1900, 2300)), 0.022), 0.0, 1.0)
    place(x, norm(burst(0.05, rng, ((500.0, 1400.0, 0.02, 1.0),))), 0.0, 0.5)
    f = float(rng.uniform(430, 480))
    cable = modal(0.3, [(f * k * (1 + 0.0006 * k * k), 0.2 / k ** 0.6, 1.0 / k) for k in range(1, 8)])
    place(x, norm(cable), 0.006, 0.1)
    return room(x, rng, 0.18, 0.07)


def zipline_blocked(rng, v):
    """Brought up short against something on the line: a jarring knock, the handle rattling on the cable."""
    x = np.zeros(n_of(0.6))
    place(x, norm(clunk(rng, float(rng.uniform(480, 560)), 0.3, 0.7, (175, 100), 0.7)), 0.0, 1.0)
    at = 0.05
    for k in range(3):
        place(x, small_hit(rng, float(rng.uniform(1700, 2600)), 0.016), at, 0.4 * 0.7 ** k)
        at += rng.uniform(0.03, 0.05)
    return room(lp(x, 8000), rng, 0.2, 0.09)


def ropeway_station_run(rng, v):
    """A bull wheel taking the haul rope round: the rollers' dry rumble, the rope's splice knocking over a sheave -
    goro goro, katan."""
    dur = 2.0
    n = n_of(dur)
    rumble = bp(colored(n, rng, -3), 200, 1300) * wobble(n, rng, 6.0, 0.4, 1.0) * wobble(n, rng, 1.3, 0.7, 1.0)
    x = bed(rumble, -22)
    at = rng.uniform(0.15, 0.35)
    while at < dur - 0.25:
        place(x, norm(burst(0.1, rng, ((200.0, 800.0, 0.035, 1.0), (800.0, 3000.0, 0.016, 0.7)))), at, rng.uniform(0.25, 0.4))
        place(x, small_hit(rng, float(rng.uniform(900, 1400)), 0.02, 5000), at + rng.uniform(0.05, 0.08), rng.uniform(0.12, 0.2))
        at += rng.uniform(0.5, 0.75)
    return room(fade(lp(hp(x, 120), 4000), 0.3, 0.6), rng, 0.25, 0.09)


ROPEWAY_SHEAVE = dict(lo=380.0, hi=4600.0, count=96, t60_lo=0.22, t60_hi=0.065, tilt=-1.05)
ROPEWAY_TOWER = dict(lo=190.0, hi=3000.0, count=100, t60_lo=0.46, t60_hi=0.14, tilt=-1.2)


def ropeway_tower_clatter(rng, v):
    """A gondola's grip going over a tower's sheaves: a quick run of five or six clacks, the tower's steel
    answering after them - one sheave and one tower in every clack and variant. Drawn anew at each clack on a few
    modes it was wood blocks, hard plastic (the review of 2026-12-02); bright clacks in a row are coins dropped,
    so they are dull and the tower loud."""
    x = np.zeros(n_of(0.9))
    at = 0.0
    for k in range(5 + v % 2):
        gain = float(rng.uniform(0.68, 1.0))
        hit = blow_of(rng, 0.06, ((220.0, 750.0, 0.026, 1.0), (750.0, 2400.0, 0.015, 0.8)), 0.003, tilt=-2.0)
        sheave = ring_of(0.2, part_modes("ropeway.sheave", **ROPEWAY_SHEAVE, damp=0.6), rng)
        tower = ring_of(0.55, part_modes("ropeway.tower", **ROPEWAY_TOWER), rng)
        place(x, hit, at, 0.6 * gain)
        place(x, norm(sheave), at + 0.001, 0.45 * gain)
        place(x, norm(tower), at + 0.002, 0.5 * gain)
        place(x, norm(thud(0.10, rng, f=105.0, t60=0.045, tone=0.0, top=1100.0)), at, 0.3 * gain)
        at += float(rng.uniform(0.055, 0.082)) * (1.55 if k == 2 else 1.0)
    x = lp(hp(x, 85.0), 3400.0, 3)
    return room(x, rng, 0.26, 0.10, tone=3200.0)


GONDOLA_SHACKLE = dict(lo=320.0, hi=3600.0, count=92, t60_lo=0.22, t60_hi=0.065, tilt=-1.15)
GONDOLA_FRAME = dict(lo=210.0, hi=2800.0, count=84, t60_lo=0.30, t60_hi=0.09, tilt=-1.3)


def gondola_rattle(rng, v):
    """A gondola on its hanger, running: the pin and shackle knocking, two or three times, unevenly - wrought
    iron, the frame answering under the shackle. Five to seven light bright hits were dice, plastic (the review
    of 2026-12-02); three or four bright ones close together are coins dropped, and too dull they are a knock on
    a door."""
    x = np.zeros(n_of(0.48))
    at = float(rng.uniform(0.0, 0.02))
    gains = (0.75, 1.0, 0.6)
    for k in range(2 + v % 2):
        gain = gains[k] * float(rng.uniform(0.88, 1.04))
        hit = blow_of(rng, 0.065, ((200.0, 620.0, 0.028, 0.8), (620.0, 2200.0, 0.015, 1.0), (2200.0, 3800.0, 0.006, 0.3)), 0.0025, tilt=-2.2)
        shackle = ring_of(0.24, part_modes("gondola.shackle", **GONDOLA_SHACKLE, damp=0.8), rng)
        frame = ring_of(0.3, part_modes("gondola.frame", **GONDOLA_FRAME, damp=0.8), rng)
        place(x, hit, at, 0.6 * gain)
        place(x, norm(shackle), at + 0.001, 0.65 * gain)
        place(x, norm(frame), at + 0.002, 0.5 * gain)
        place(x, norm(thud(0.10, rng, f=105.0, t60=0.045, tone=0.0, top=1100.0)), at, 0.18 * gain)
        at += float(rng.uniform(0.07, 0.11)) if k == 0 else float(rng.uniform(0.11, 0.16))
    x = lp(hp(x, 120.0), 3800.0, 3)
    return room(x, rng, 0.16, 0.06, tone=3200.0)


# ------------------------------------------------------------------ the table

# event: (maker, variants, volume in sounds.json, extra) - extra: pitch = the pitch the code plays it at when that is
# not about 1 (the file is stored slowed or quickened by it, so it is heard as made), loop for one played round and
# round, and finish()'s settings. Every file is finished to one loudness (-23 dB as sfx.loudness hears it), so the
# volume alone says how loud a sound plays: a machine's work about -34 to -42 dB (0.28 to 0.11), a stroke about -30,
# what is meant to be noticed (a furnace door, a tap, the Wrench) -28 and up.
SOUNDS = {
    "block.electric_sifter.run": (electric_sifter_run, 3, 0.28, {}),
    "block.fishing_machine.run": (fishing_machine_run, 3, 0.18, {}),
    "block.auto_brewer.run": (auto_brewer_run, 3, 0.28, {}),
    "block.wire_drawer.run": (wire_drawer_run, 3, 0.22, {}),
    "block.auto_crafter.run": (auto_crafter_run, 4, 0.28, {}),
    "block.conveyor_belt.run": (conveyor_belt_run, 3, 0.14, {}),
    "block.chunk_loader.run": (chunk_loader_run, 2, 0.11, dict(fout=0.3)),
    "block.mob_data_bank.run": (mob_data_bank_run, 3, 0.22, {}),
    "block.mob_data_bank.rewind": (mob_data_bank_rewind, 2, 0.3, {}),
    "block.mob_data_bank.register": (mob_data_bank_register, 3, 0.6, {}),
    "block.centrifuge.run": (centrifuge_run, 2, 0.14, dict(fout=0.3)),
    "block.dye_works.run": (dye_works_run, 3, 0.25, {}),
    "block.storage_terminal.run": (storage_terminal_run, 2, 0.09, dict(fout=0.3)),
    "block.woodcutter.run": (woodcutter_run, 3, 0.22, {}),
    "block.powered_smithing_table.run": (powered_smithing_table_run, 3, 0.28, {}),
    "block.powered_loom.run": (powered_loom_run, 3, 0.25, {}),
    "block.quarry.run": (quarry_run, 3, 0.28, {}),
    "block.block_breaker.run": (block_breaker_run, 3, 0.22, {}),
    "block.block_placer.run": (block_placer_run, 3, 0.22, {}),
    "block.loading_arm.pick": (loading_arm_pick, 3, 0.22, {}),
    "block.loading_arm.drop": (loading_arm_drop, 3, 0.18, {}),
    "block.machine.wrench_set": (wrench_set, 3, 0.9, {}),
    "block.shaft.shift": (shaft_shift, 3, 0.8, {}),
    "block.brick_furnace.formed": (brick_furnace_formed, 2, 1.0, {}),
    "block.brick_furnace.unformed": (brick_furnace_unformed, 2, 0.9, {}),
    "block.brick_furnace.roar": (furnace_roar, 3, 0.22, {}),
    "block.coke_oven.run": (coke_oven_run, 3, 0.14, {}),
    "block.sinter_machine.run": (sinter_machine_run, 3, 0.18, {}),
    "block.converter.run": (converter_run, 3, 0.25, {}),
    "block.converter.done": (converter_done, 2, 0.56, {}),
    "block.arc_furnace.run": (arc_furnace_run, 3, 0.22, {}),
    "block.arc_furnace.done": (arc_furnace_done, 2, 0.45, {}),
    "block.blast_furnace.tap": (blast_furnace_tap, 2, 0.56, dict(fout=0.5)),
    "block.tar_still.run": (tar_still_run, 3, 0.25, {}),
    "block.desulfurizer.run": (desulfurizer_run, 2, 0.18, {}),
    "entity.zipline_trolley.hook": (zipline_hook, 3, 0.9, {}),
    "entity.zipline_trolley.roll": (zipline_roll, 1, 0.8, dict(loop=True)),
    "entity.zipline_trolley.unhook": (zipline_unhook, 3, 0.75, {}),
    "entity.zipline_trolley.blocked": (zipline_blocked, 2, 0.6, {}),
    "block.ropeway_station.run": (ropeway_station_run, 2, 0.22, dict(fout=0.3)),
    "block.ropeway_tower.clatter": (ropeway_tower_clatter, 3, 0.9, {}),
    "entity.gondola.rattle": (gondola_rattle, 4, 0.45, dict(pitch=0.7)),
    "item.wire_coil.tie": (wire_tie, 3, 0.7, {}),
    "item.wire_coil.snip": (wire_snip, 3, 0.7, {}),
    "entity.hand_truck.roll": (hand_truck_roll, 1, 0.5, dict(loop=True)),
}


# Held back: their recipes stay above to be worked on; their events go on playing vanilla's sounds as tools/gen_lang.py's
# SOUNDS says, and no file of theirs ships. The user chose by ear (2026-11-10), every sound beside what it would replace,
# both as the game plays them: these four kept what they play now; every other sound here went in, the judges' and an
# outside listener's verdicts overruled where they had held one back.
HELD_BACK = {"block.conveyor_belt.run", "block.converter.run", "block.converter.done", "block.desulfurizer.run"}
# The four of the sound audit after 0.5.0 (2026-11-14: an egg registered in the Mob Data Bank, a power wire tied and cut,
# the Hand Truck rolling) waited here until the user had heard them. They took all four by ear, 2026-11-15 (the egg
# beside the rewind, the wire's two beside a lead's sounds as the code plays them, the Hand Truck's loop the lighter
# of two candidates), and they ship with their events registered (TecSounds, tools/lang_sound1115.py).

# Sounds that play another's: event -> (the event it plays, the volume it plays it at). sounds.json gives it one entry
# of type "event" naming the other, so it plays the other's files at the other's volume times this one; none of its own
# ship (its recipe stays above). The Blast Furnace roars as the Coke Oven smoulders (the user, 2026-11-10: the Coke
# Oven's sound will do for it); both are a brick furnace's work sound, played by the same call (1.0), so as loud.
PLAYS_AS = {"block.brick_furnace.roar": ("block.coke_oven.run", 1.0)}


def file_of(event):
    kind, thing, what = event.split(".")
    return f"{kind}/{thing}_{what}"


def render(event, variant):
    make, _, _, extra = SOUNDS[event]
    extra = dict(extra)
    pitch = extra.pop("pitch", 1.0)
    x = sfx.finish(make(sfx.rng_for(MODID, event, variant), variant), **extra)
    if pitch != 1.0:  # the code plays it at this pitch: stored the other way, so it is heard as made
        x = sfx.finish(signal.resample_poly(x, int(round(pitch * 100)), 100), **{**extra, "lowcut": 20.0, "highcut": 20000.0})
    return x


def main(args):
    wav = None
    if "--wav" in args:
        wav = Path(args[args.index("--wav") + 1])
        wav.mkdir(parents=True, exist_ok=True)
        args = [a for a in args if a != "--wav" and a != str(wav)]
    own = json.loads(OWN.read_bytes()) if OWN.exists() else {}
    for event, (make, variants, volume, extra) in SOUNDS.items():
        if args and not any(a in event for a in args):
            continue
        if event in HELD_BACK or event in PLAYS_AS:
            for stale in (ASSETS / "sounds").glob(f"{file_of(event)}*.ogg"):
                stale.unlink()
            if event in HELD_BACK:
                own.pop(event, None)
                print(f"{event}: held back, plays vanilla's sounds")
            else:
                other, volume = PLAYS_AS[event]
                if other in HELD_BACK or other in PLAYS_AS:
                    raise SystemExit(f"{event} plays {other}'s sound, which has no files of its own")
                own[event] = [{"name": f"{MODID}:{other}", "type": "event", "volume": volume}]
                print(f"{event}: plays {other}'s sound at {volume}")
            continue
        entry = []
        for v in range(variants):
            x = render(event, v)
            name = f"{file_of(event)}_{v + 1}" if variants > 1 else file_of(event)
            sfx.write_ogg(ASSETS / "sounds" / f"{name}.ogg", x)
            if wav:
                sfx.write_wav(wav / f"{name.replace('/', '-')}.wav", x)
            entry.append({"name": f"{MODID}:{name}", "volume": volume})
            print(f"{name}.ogg  {len(x) / SR:.2f} s  {sfx.loudness(x):6.1f} dB  peak {20 * np.log10(np.max(np.abs(x))):5.1f}")
        own[event] = entry
    own = {event: own[event] for event in SOUNDS if event in own and event not in HELD_BACK}
    OWN.write_bytes((json.dumps(own, indent=2) + "\n").encode("utf-8"))
    # sounds.json is tools/gen_lang.py's to write (our files where own_sounds.json lists them, vanilla's events elsewhere)
    subprocess.run([sys.executable, str(MOD / "tools" / "gen_lang.py")], check=True, capture_output=True)


if __name__ == "__main__":
    main(sys.argv[1:])

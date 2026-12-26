"""The add-on's sound effects that are computed, with Nookworks' sound kit (tools/sounds/sfx.py here is a copy of
Nookworks' tools/sounds/sfx.py - keep the two alike): no recording, no other mod's or Mojang's sound in them.

    python tools/sounds/gen_sounds.py [name-part ...] [--wav DIR]

writes assets/nooktech/sounds/<file>_<n>.ogg for every sound below (or only those whose event name holds one of the
name parts) and tools/sounds/own_sounds.json, which tools/gen_lang.py reads, and has it write sounds.json. The same
bytes every run (needs ffmpeg on the PATH).

Four are left of what stood here. Since 2026-12-26 nearly every sound of the add-on is one the user picked by ear
from recordings made for it: tools/sounds/picked.py lists those and puts them in, and this script leaves their events
alone. What is still computed is what the user kept as it was - the Auto Brewer's boil, the Sinter Machine's crackle,
the Industrial Blast Furnace's fire - and the Hand Truck's rumble, whose new recording waits (it steps in loudness
where it goes round). The recipes that went are in the repository's history.

As Nookworks' are meant: a machine's work sound is a second or two of what it is doing, heard now and then, in several
variants; soft and dull rather than bright; what turns keeps one pitch; no creaking wood, no tone on the mains' 50/60 Hz.
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sfx  # noqa: E402
from sfx import (SR, n_of, colored, lp, bp, reson_bank, fade, wobble, mix,  # noqa: E402
                 crackles, crunches, room, norm, bed, boxed, cracks, boil, Loop)

MOD = Path(__file__).resolve().parents[2]
ASSETS = MOD / "src/main/resources/assets/nooktech"
OWN = Path(__file__).resolve().parent / "own_sounds.json"
PICKED = Path(__file__).resolve().parent / "picked_sounds.json"
MODID = "nooktech"


# ------------------------------------------------------------------ work sounds: Nookworks-sized machines


def auto_brewer_run(rng, v):
    """Bottles over a burner: a full, quick boil in glass, the flame's breath under it."""
    dur = 1.55
    n = n_of(dur)
    bub = boil(dur, rng, 70, 400, 1900, sigma=0.55, density=wobble(n, rng, 3.0, 0.4, 1.0), splash=0.3, rise=0.12)[:n]
    glass = reson_bank(bub, [(1620 * (1 + rng.uniform(-0.05, 0.05)), 11.0, 1.0), (2900, 10.0, 0.5)])
    flame = bp(colored(n, rng, -5), 150, 700) * wobble(n, rng, 6.0, 0.5, 1.0)
    x = fade(mix(norm(bub), 0.25 * norm(glass), bed(flame, -38)), 0.1, 0.38)
    return room(x, rng, 0.16, 0.07, tone=5000)


# ------------------------------------------------------------------ the steelworks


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


# ------------------------------------------------------------------ the power wire and the Hand Truck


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


# ------------------------------------------------------------------ the table

# event: (maker, variants, volume in sounds.json, extra) - extra: seed = the event whose name its sound is drawn
# from, where that is not its own; loop for one played round and round; and finish()'s settings. Every file is
# finished to one loudness (-23 dB as sfx.loudness hears it), so the volume alone says how loud a sound plays.
SOUNDS = {
    "block.auto_brewer.run": (auto_brewer_run, 3, 0.28, {}),
    # the Industrial Blast Furnace's fire is what the Coke Oven smouldered as until 2026-12-26: the furnace played the
    # Coke Oven's sound (the user, 2026-11-10: it will do for it). The Coke Oven has a recording now and the furnace
    # keeps what it had (the user's pick, 2026-12-26), so these are files of its own, from the seed they were heard with.
    "block.brick_furnace.roar": (coke_oven_run, 3, 0.14, dict(seed="block.coke_oven.run")),
    "block.sinter_machine.run": (sinter_machine_run, 3, 0.18, {}),
    "entity.hand_truck.roll": (hand_truck_roll, 1, 0.5, dict(loop=True)),
}


def file_of(event):
    kind, thing, what = event.split(".")
    return f"{kind}/{thing}_{what}"


def render(event, variant):
    make, _, _, extra = SOUNDS[event]
    extra = dict(extra)
    seed = extra.pop("seed", event)
    return sfx.finish(make(sfx.rng_for(MODID, seed, variant), variant), **extra)


def main(args):
    wav = None
    if "--wav" in args:
        wav = Path(args[args.index("--wav") + 1])
        wav.mkdir(parents=True, exist_ok=True)
        args = [a for a in args if a != "--wav" and a != str(wav)]
    picked = json.loads(PICKED.read_bytes()) if PICKED.exists() else {}
    own = json.loads(OWN.read_bytes()) if OWN.exists() else {}
    for event, (make, variants, volume, extra) in SOUNDS.items():
        if event in picked:
            raise SystemExit(f"{event} plays a recording the user picked (picked.py): it is not this script's to make")
        if args and not any(a in event for a in args):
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
    own = {event: own[event] for event in SOUNDS if event in own}
    OWN.write_bytes((json.dumps(own, indent=2) + "\n").encode("utf-8"))
    # sounds.json is tools/gen_lang.py's to write (the picked recordings, our files here, vanilla's events elsewhere)
    subprocess.run([sys.executable, str(MOD / "tools" / "gen_lang.py")], check=True, capture_output=True)


if __name__ == "__main__":
    main(sys.argv[1:])

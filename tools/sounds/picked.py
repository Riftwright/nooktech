"""The sounds the user picked by ear on 2026-12-26: made with an AI sound model from a written list, one
prompt a take, in three rounds, and heard one by one on a page beside what played there until then (DECISIONS "Every
sound heard and picked"). As Nookworks' tools/sounds/picked.py puts its own in, with the same kit - keep the two alike.

From mod/ (numpy, scipy, and ffmpeg on the PATH):
    python tools/sounds/picked.py RECORDINGS [name-part ...]
RECORDINGS is the folder the takes were delivered into (out/, out2/, out3/ - a round each - with TEC/<name>_<take>.wav in
it); it is not in the repo. For every sound below (or only those whose event name holds one of the name parts) it writes
assets/nooktech/sounds/<file>_<n>.ogg, takes away the files the event played before, sets the event's entry in
tools/sounds/picked_sounds.json and has tools/gen_lang.py write sounds.json, which plays what that file lists before
anything else. gen_sounds.py leaves these events alone.

What was heard is kept as it was heard: a take is only turned up or down (its highest peaks held by the kit's soft knee,
4 dB of them at most), a drone recorded to go round and played now and then is faded in and out, and each is set, by the
volume in sounds.json, to be heard as loud as the sound it took the place of (measured by sfx.loudness as the game played
it: vanilla's by its files, its own volumes and pitch, and the pitch the code gives where that is always one figure) -
except three that were next to nothing by that measure, set by their neighbours (below).
"""
import json
import subprocess
import sys
from collections import namedtuple
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sfx  # noqa: E402

MOD = Path(__file__).resolve().parents[2]
ASSETS = MOD / "src/main/resources/assets/nooktech"
LISTED = Path(__file__).resolve().parent / "picked_sounds.json"
MODID = "nooktech"

# round: the folder the takes lie in; takes: their numbers there; loud: how loud it is heard, in dB (sfx.loudness), when the
# code plays it at volume 1; code: the loudest the code does play it, where that is under 1 (the volume here can go over
# 1 by as much); pitch: set against the pitch the code plays it at, so it is heard as it was recorded - only where the
# code always gives one pitch (a cable untied, a ropeway's rope let go, the gondola's creak), not where its pitch says
# something (a first knot and a second, a gear's two ways, the Wrench's settings); how: "once"; "phrase", recorded to go
# round but played now and then; "held", going round for as long as the thing runs
Pick = namedtuple("Pick", "round takes loud code pitch how", defaults=(1.0, 1.0, "once"))

PICKED = {
    "block.electric_sifter.run": Pick("out", (1, 2, 3), -34),
    "block.fishing_machine.run": Pick("out", (1, 2, 3), -38),
    "block.enchanter.run": Pick("out2", (1, 2, 3), -34),
    "block.enchantment_extractor.run": Pick("out2", (1, 2, 3), -39),
    "block.feeder.run": Pick("out", (1, 2, 3), -46.5),
    "block.wire_drawer.run": Pick("out", (1, 2, 3), -36.5, how="phrase"),
    "block.powered_smithing_table.run": Pick("out", (1, 2, 3), -34.5),
    "block.powered_loom.run": Pick("out", (1, 2, 3), -35.5),
    "block.woodcutter.run": Pick("out", (1, 2, 3), -36.5, how="phrase"),
    "block.pumpkin_carver.run": Pick("out", (1, 2), -38.5),
    "block.auto_crafter.run": Pick("out", (1, 2, 3), -34),
    "block.chunk_loader.run": Pick("out", (1, 2), -42.5, how="phrase"),
    "block.quarry.run": Pick("out2", (1, 2, 3), -34.5, how="phrase"),
    "block.block_breaker.run": Pick("out2", (1, 2, 3), -36.5),
    "block.conveyor_belt.run": Pick("out", (1,), -41, how="phrase"),
    "entity.zipline_trolley.hook": Pick("out", (1, 2, 3), -24),
    "entity.zipline_trolley.roll": Pick("out", (1,), -25, code=0.7, how="held"),
    "item.zipline_cable.tie": Pick("out", (1, 2), -26.5),
    "item.zipline_cable.untie": Pick("out", (1, 2, 3), -28.5, code=0.8, pitch=0.769),
    "entity.gondola.rattle": Pick("out", (1, 2, 3, 4), -30),
    "block.baler.press": Pick("out", (1, 2), -34.5),
    "block.baler.thump": Pick("out", (1, 2), -30.5),
    "block.baler.hiss": Pick("out", (1, 2, 3), -44),  # was -52.3
    "block.baler.lift": Pick("out", (1, 2, 3), -33),
    "block.baler.snap": Pick("out", (1, 2, 3), -32),
    "block.mob_data_bank.run": Pick("out3", (2,), -36.5),
    "block.mob_data_bank.rewind": Pick("out", (1, 2), -33.5, code=0.8),
    "block.centrifuge.run": Pick("out", (1, 2), -40.5, how="phrase"),
    "block.dye_works.run": Pick("out", (1, 2, 3), -35, how="phrase"),
    "block.loading_arm.pick": Pick("out", (1, 2, 3), -36.5),
    "block.loading_arm.drop": Pick("out", (1, 2, 3), -38),
    "block.machine.wrench_set": Pick("out", (1, 2, 3), -24),
    "block.shaft.shift": Pick("out", (1, 2), -25),
    "block.brick_furnace.formed": Pick("out", (1, 2), -23.5),
    "block.brick_furnace.unformed": Pick("out", (1, 2), -24.5),
    "block.blast_furnace.tap": Pick("out", (1, 2), -28),
    "block.converter.done": Pick("out", (1, 2), -30.5),
    "block.arc_furnace.done": Pick("out", (1, 2), -30.5),
    "block.coke_oven.run": Pick("out2", (1, 2, 3), -40.5, how="phrase"),
    "entity.zipline_trolley.unhook": Pick("out", (1, 2, 3), -25.5),
    "entity.zipline_trolley.blocked": Pick("out", (1, 2), -28),
    "block.ropeway_station.run": Pick("out", (1, 2), -36.5, how="phrase"),
    "block.ropeway_tower.clatter": Pick("out", (1, 2, 3), -24, code=0.9),
    "entity.gondola.creak": Pick("out", (1, 2), -34.5, code=0.7, pitch=0.833),
    "item.zipline_cable.fasten": Pick("out", (1, 2), -26.5),
    "item.zipline_cable.unfasten": Pick("out", (1, 2), -28, code=0.8, pitch=0.833),
    "block.mob_data_bank.register": Pick("out", (1, 2, 3), -28),
    "item.wire_coil.tie": Pick("out", (1, 2, 3), -26.5),
    "item.wire_coil.snip": Pick("out", (1, 2, 3), -26.5),
    "block.lime_kiln.run": Pick("out", (1, 2, 3), -42, how="phrase"),  # was -58.8
    "block.converter.run": Pick("out", (1, 2, 3), -38.5, how="phrase"),
    "block.arc_furnace.run": Pick("out", (1, 2, 3), -36.5, how="phrase"),
    "block.tar_still.run": Pick("out2", (1, 2, 3), -35, how="phrase"),
    "block.desulfurizer.run": Pick("out", (1, 2, 3), -44, how="phrase"),  # was -50.4
}

# Next to nothing as they were measured, so not matched: the Lime Kiln's crackle (vanilla's blast furnace's, slowed: a
# few sparse snaps) is set a little under the Coke Oven's fire; the Baler's hiss and the Desulfurizer's (vanilla's fizz
# at less than a tenth of its volume, far up in pitch) are set where Nookworks' quietest work sounds are.
#
# Not here, though picked: the Hand Truck's rolling (entity.hand_truck.roll) - its recording steps in loudness where it
# goes round, and the take mended for that was heard by nobody. It plays what it played (gen_sounds.py). The picks that
# need a sound event of their own (nineteen places that play one of the game's sounds from the code) wait for the next
# version. What the user wanted no sound for is gone with its event: the Block Placer's ram (the block it sets is heard
# as a hand's is), the Solar Trough's engine, the Storage Terminal's hum; and salt dissolving into a cauldron of brine.

LEVEL = -23.0  # dB, as gen_sounds.py's files
PEAK = -1.5
KNEE = 4.0  # dB of a take's highest peaks the soft knee may take
ALIKE = (0.97, 1.0, 1.03)  # a sound with one take is played a hair lower or higher by turns, so it does not sound stamped


def file_of(event):
    kind, thing, what = event.split(".")
    return f"{kind}/{thing}_{what}"


def ready(x, how):
    """A take made ready: its level as near LEVEL as its peaks let it, nothing else changed but a drone's fades."""
    x = np.asarray(x, dtype=float)
    level = min(LEVEL, sfx.loudness(x) + PEAK - 20 * np.log10(np.max(np.abs(x))) + KNEE)
    more = dict(loop=True) if how == "held" else dict(fin=0.15, fout=0.5) if how == "phrase" else {}
    return sfx.finish(x, level=level, peak=PEAK, lowcut=20.0, highcut=20000.0, **more)


def main(args):
    if not args:
        sys.exit(__doc__)
    recordings, parts = Path(args[0]), args[1:]
    listed = json.loads(LISTED.read_bytes()) if LISTED.exists() else {}
    for event, pick in PICKED.items():
        if parts and not any(p in event for p in parts):
            continue
        base = Path(file_of(event)).name
        for stale in (ASSETS / "sounds").glob(f"{file_of(event)}*.ogg"):
            if stale.stem == base or stale.stem[len(base):].lstrip("_").isdigit():
                stale.unlink()
        entry = []
        for n, take in enumerate(pick.takes, 1):
            x = ready(sfx.read_audio(recordings / pick.round / "TEC" / f"{event}_{take}.wav"), pick.how)
            level = sfx.loudness(x)
            want = 10 ** ((pick.loud - level) / 20)
            volume = float(f"{min(want, 1 / pick.code):.2g}")
            name = f"{file_of(event)}_{n}"
            sfx.write_ogg(ASSETS / "sounds" / f"{name}.ogg", x)
            one = pick.how != "held" and len(pick.takes) == 1
            for bend in ALIKE if one else (1.0,):
                sound = {"name": f"{MODID}:{name}", "volume": volume}
                if round(pick.pitch * bend, 3) != 1.0:
                    sound["pitch"] = round(pick.pitch * bend, 3)
                entry.append(sound)
            short = 20 * np.log10(want * pick.code) if want * pick.code > 1.01 else 0.0
            print(f"{name}.ogg  {len(x) / sfx.SR:.2f} s  {level:6.1f} dB  volume {volume:g}" + (f"  - {short:.1f} dB under what was asked" if short else ""))
        listed[event] = entry
    listed = {event: listed[event] for event in PICKED if event in listed}
    LISTED.write_bytes((json.dumps(listed, indent=2) + "\n").encode("utf-8"))
    # sounds.json is tools/gen_lang.py's to write
    subprocess.run([sys.executable, str(MOD / "tools" / "gen_lang.py")], check=True, capture_output=True)


if __name__ == "__main__":
    main(sys.argv[1:])

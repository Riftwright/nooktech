# Nook Technology

An industrial add-on to [Nookworks](https://www.curseforge.com/minecraft/mc-mods/nookworks) for Minecraft Java Edition
on NeoForge: a steelworks of brick furnaces, Forge Energy machines, conveyor belts and loading arms, power lines on
poles, quarries, ziplines and a ropeway with gondolas, all in a vanilla style.

- Download: [CurseForge](https://www.curseforge.com/minecraft/mc-mods/nook-technology)
- Player guide (English, 日本語, 简体中文, 繁體中文, 한국어, Español, Русский, Português): <https://riftwright.github.io/nooktech-guide/>
- Changes: [CHANGELOG.md](CHANGELOG.md)

This repository is the mod's source, updated at each release. Nook Technology is a personal project:
bug reports are welcome (Issues, or the comments on CurseForge), but pull requests are not accepted.

## For modpack makers

Nook Technology is MIT-licensed, so you can include it in any modpack. It needs Nookworks on both the client and the
server.

- **Switching parts off.** `config/nooktech-startup.toml` has a `[parts]` section with one switch for each of the
  add-on's parts (the steelworks, the conveyor, wiring, the ropeway, the quarries and the rest). A part that is off
  loses its recipes, advancements and creative tab entries; blocks already in a world keep working. On a server, the
  server's settings apply. If a part of Nookworks that one of ours needs is off (the Motor or the Electrolytic Cell,
  for example), our part goes with it.
- **Data maps and tags.** `nooktech:wire_drawing` (data map): what the Wire Drawer draws into wire.
  `#nooktech:feeder_food`: what the Animal Feeder takes. `#nooktech:belt_machines`: the machines a Loading Arm works
  on. `#nooktech:not_storage`: blocks that never join a Storage Cable network. `#c:bosses` and
  `#c:capturing_not_supported`: the mobs a Mob Data Bank registers when they are killed.
- **Shared materials.** Iron Dust is in `#c:dusts/iron` and Fine Glass in `#c:glass_blocks`.
- **Recipes** are ordinary JSON files in `data/nooktech/recipe/`; a data pack replaces one by using the same id.

Nook Technology adds nothing to world generation (no ores, plants or structures). New materials come from its
machines and from Nookworks' Sifter.

## Building

Requires a Java 25 JDK. The build compiles against the published Nookworks jar in `libs/`.

```
./gradlew build                # the jar in build/libs
./gradlew runGameTestServer    # the in-game test suite (fails on any failure)
./gradlew runClient            # a development client
```

The development runs (`runGameTestServer`, `runClient`) run beside a Nookworks development jar,
`libs/nookworks-dev-<version>.jar` (the version `build.gradle` names), which is not included here: build it from
[Riftwright/nookworks](https://github.com/Riftwright/nookworks) at the matching release.

On Windows, `tools/gradle.ps1 <task>` (or `tools/gradle.sh` from Git Bash or WSL) finds a Java 25 JDK for you.

The textures, sounds, models and much of the data are made by the scripts under `tools/` (Python 3,
`pip install -r tools/requirements.txt`; the sounds also need ffmpeg): `tools/textures/`, `tools/sounds/`,
`tools/gen_*.py`. The texture and sound scripts use Nookworks' kits from its own repository
([Riftwright/nookworks](https://github.com/Riftwright/nookworks), `tools/textures/` and `tools/sounds/`).

## How it is made

Nook Technology is made with AI (Claude, by Anthropic) under the author's direction: the author decides what goes in,
plays it and judges it; the AI writes the code and most of the textures, drawn by the scripts kept here. A few item
icons were redrawn by other AI tools or by the author and kept by hand (`tools/textures/HAND_FINISHED.md`).

## License

MIT - see [LICENSE](LICENSE). The add-on's textures are its own; no vanilla images are included (its models refer to
vanilla's textures where they use them). Its own sounds are computed by a script (`tools/sounds/gen_sounds.py`), with
no recordings in them.

---

自作のマイクラMod「Nook Technology」（Nookworks のアドオン）のソースコードです（リリースごとに公開しています）。
個人で作っているModなので、不具合の報告は歓迎しますが（Issue か CurseForge のコメントへ）、プルリクエストは受け付けていません。

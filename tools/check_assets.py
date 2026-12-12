"""Checks every model the add-on's blocks and items use resolves, down to its textures, as Nookworks' AssetAudit does.

Follows each blockstate and item definition to its models, each model to its parents, and every texture to a PNG: ours
in src/main/resources, Nookworks' in the jar in libs/ the add-on compiles against (build.gradle's nookworksJar: a
next-version dev jar between releases, the release jar before one), vanilla's in
the patched game jar the build keeps. A missing one would show as a magenta block in game. The standalone models the
renderers draw are followed too, read from the client code that registers them. Also: every block and item has a
blockstate or item definition, every texture we ship is used, and a machine's item shows its front wherever it is seen.

Run from the mod folder, after a build:  python tools/check_assets.py
"""
import json
import re
import sys
import zipfile
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
ASSETS = MOD / "src/main/resources/assets"


def newest_nookworks():
    """The newest Nookworks release jar in libs/ by its version (not the dev jar, which only the game is run with)."""
    jars = [(tuple(int(n) for n in m.group(1).split(".")), j) for j in (MOD / "libs").glob("nookworks-*.jar")
            if (m := re.fullmatch(r"nookworks-(\d+(?:\.\d+)*)\.jar", j.name))]
    return max(jars)[1]


def compiled_against():
    """The Nookworks jar build.gradle compiles the add-on against (its nookworksJar), or the newest release jar: between
    releases the add-on may use textures only Nookworks' next has (r24 review: 15 of the Short-Range Magnet Chest's read
    as missing against the release jar)."""
    found = re.search(r"def nookworksJar = files\('(libs/[^']+\.jar)'\)", (MOD / "build.gradle").read_text(encoding="utf-8"))
    jar = MOD / found.group(1) if found else None
    return jar if jar is not None and jar.is_file() else newest_nookworks()


NOOKWORKS = zipfile.ZipFile(compiled_against())
GAME_JARS = sorted((MOD / "build/moddev/artifacts").glob("minecraft-patched-*.jar"))
GAME = zipfile.ZipFile(next(j for j in GAME_JARS if "sources" not in j.name and "merged" not in j.name)) if GAME_JARS else None
BUILTIN = {"minecraft:block/block", "minecraft:item/generated", "minecraft:item/handheld", "builtin/generated", "builtin/entity"}


def read_json(ref, kind):
    """The JSON of {@code ref} (namespace:path) under assets/<ns>/<kind>/, from wherever it lives; None if nowhere."""
    ns, path = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    rel = f"assets/{ns}/{kind}/{path}.json"
    local = MOD / "src/main/resources" / rel
    if local.exists():
        return json.loads(local.read_text(encoding="utf-8"))
    for jar in (NOOKWORKS, GAME):
        if jar and rel in jar.namelist():
            return json.loads(jar.read(rel))
    return None


def texture_exists(ref):
    ns, path = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    rel = f"assets/{ns}/textures/{path}.png"
    if (MOD / "src/main/resources" / rel).exists():
        return True
    return any(jar and rel in jar.namelist() for jar in (NOOKWORKS, GAME))


problems = []
used_textures = set()


def check_model(ref, seen=None):
    seen = seen or set()
    if ref in seen or ref in BUILTIN:
        return {}
    seen.add(ref)
    model = read_json(ref, "models")
    if model is None:
        problems.append(f"missing model {ref}")
        return {}
    textures = {}
    if "parent" in model:
        textures.update(check_model(model["parent"], seen))
    textures.update(model.get("textures", {}))
    for element in model.get("elements", []):
        for face in element.get("faces", {}).values():
            key = face.get("texture", "")
            if key.startswith("#") and key[1:] not in textures and ref.startswith("nooktech:"):
                problems.append(f"{ref}: face texture {key} is not defined")
    for value in model.get("textures", {}).values():
        if isinstance(value, dict):  # a sprite with its settings (vanilla's force_translucent): its sprite
            value = value.get("sprite", "")
        if not value.startswith("#"):
            used_textures.add(value)
            if not texture_exists(value):
                problems.append(f"{ref}: missing texture {value}")
    return textures


def models_in(data):
    found = []
    if isinstance(data, dict):
        for key, value in data.items():
            if key == "model" and isinstance(value, str):
                found.append(value)
            else:
                found += models_in(value)
    elif isinstance(data, list):
        for value in data:
            found += models_in(value)
    return found


def main():
    ours = ASSETS / "nooktech"
    for path in sorted((ours / "models/block/furnace_dressing").glob("*.json")):  # the furnaces' steelwork: BrickFurnaceRenderer
        check_model("nooktech:block/furnace_dressing/" + path.stem)
    # a belt's supports and its moving textures at each speed and way: standalone models (client.ConveyorSupportModel);
    for folder in ("conveyor_support", "conveyor_motion"):
        for path in sorted((ours / "models/block" / folder).glob("*.json")):
            check_model(f"nooktech:block/{folder}/" + path.stem)
    # the moving parts renderers draw - a line of shafts' rods, a Clutch's halves, gearbox stubs, a Hobson's Joint's hubs
    # and rods (client.ShaftRenderer), the Pumpkin Carver's table, pumpkins and knife (client.PumpkinCarverRenderer), the
    # Block Breaker's cutter, the Enchanter's leaf, a trolley's frame, and every other renderer's - standalone models too,
    # named where each keys them (key("...")) or registers them (simpleModelWrapper(NookTech.id("block/..."))). Those
    # whose names are put together in code are found by their folders (above) or their constants (below); one that names
    # its models neither way, and is none of those, would go unchecked, so it is reported
    # (client.BulkheadNodeModel draws the Plasma Bulkhead's quarter models, checked through its blockstate below;
    # client.PlasmaBulkheadModel its rims, every normal, quarter and edge of them checked here)
    for normal in "xyz":
        for quarter in ("nn", "np", "pn", "pp"):
            for edge in ("un", "up", "vn", "vp"):
                check_model(f"nooktech:block/plasma_bulkhead_rim_{normal}_{quarter}_{edge}")
    # the Energy Cable's side drawn into a machine's block, a model for each pixel (power.CableReach names them)
    deepest = re.search(r"DEEPEST = (\d+);", (MOD / "src/main/java/dev/nooktech/power/CableReach.java").read_text(encoding="utf-8"))
    for pixels in range(1, int(deepest[1]) + 1):
        check_model("nooktech:block/energy_cable_side_sunk" + ("" if pixels == 1 else f"_{pixels}"))
    found_otherwise = {"EnergyCablePlugModel", "BrickFurnaceRenderer", "ConveyorSupportModel", "ElectricSifterRenderer", "BulkheadNodeModel", "PlasmaBulkheadModel"}
    for java_file in sorted((MOD / "src/main/java/dev/nooktech/client").rglob("*.java")):
        java_text = java_file.read_text(encoding="utf-8")
        if "StandaloneModelKey" in java_text:
            refs = ["nooktech:block/" + name for name in re.findall(r'key\("(\w+)"\)', java_text)]
            refs += ["nooktech:" + path for path in
                     re.findall(r'simpleModelWrapper\(\s*NookTech\.id\("((?:block|item)/[\w/]+)"\)', java_text)]
            for ref in refs:
                check_model(ref)
            if not refs and java_file.stem not in found_otherwise:
                problems.append(f"{java_file.name}: its standalone models are named neither by key(\"...\") nor by "
                                f"simpleModelWrapper(NookTech.id(\"...\")): check_assets cannot follow them")
    # the Electric Sifter's tray, one model for each thing it can show heaped and one bare (client.ElectricSifterRenderer
    # names them from ElectricSifterBlock.Heap, not with key("..."): its constants read here)
    heaps = re.findall(r"\b([A-Z][A-Z_]*)\((?:\(\) -> |ModBlocks\.)",
                       (MOD / "src/main/java/dev/nooktech/sifter/ElectricSifterBlock.java").read_text(encoding="utf-8"))
    if "NONE" not in heaps or "GRAVEL" not in heaps:
        problems.append("ElectricSifterBlock.Heap: its constants were not found")
    for heap in heaps:
        check_model("nooktech:block/electric_sifter_tray" + ("" if heap == "NONE" else "_" + heap.lower()))
    for kind in ("blockstates", "items"):
        for path in sorted((ours / kind).glob("*.json")):
            for ref in models_in(json.loads(path.read_text(encoding="utf-8"))):
                check_model(ref)
    # every block and item registered has its file: names read from the registries' Java
    java = MOD / "src/main/java/dev/nooktech/registry"
    blocks = re.findall(r'registerBlock\("(\w+)"|registerSimpleBlock\("(\w+)"', (java / "TecBlocks.java").read_text(encoding="utf-8"))
    for name in {a or b for a, b in blocks}:
        if not (ours / "blockstates" / f"{name}.json").exists():
            problems.append(f"block {name} has no blockstate")
    items = re.findall(r'registerItem\("(\w+)"|registerSimpleItem\("(\w+)"|registerSimpleBlockItem\(TecBlocks\.(\w+)\)',
                       (java / "TecItems.java").read_text(encoding="utf-8"))
    block_names = dict(re.findall(r'(\w+) = BLOCKS\.register\w*\("(\w+)"', (java / "TecBlocks.java").read_text(encoding="utf-8")))
    for a, b, c in items:
        name = a or b or block_names.get(c, c.lower())
        if not (ours / "items" / f"{name}.json").exists():
            problems.append(f"item {name} has no item definition")
    # a machine's item shown front-on in the inventory (its front faces south: gui turned to [30, 45, 0]) shows its front
    # wherever else it is seen too - held, in an item frame, on a shelf - or it shows its side or back there
    for path in sorted((ours / "models/item").glob("*.json")):
        display = json.loads(path.read_text(encoding="utf-8")).get("display", {})
        if display.get("gui", {}).get("rotation") == [30, 45, 0]:
            for context, turn in (("firstperson_righthand", 315), ("fixed", 180), ("on_shelf", 0)):
                if display.get(context, {}).get("rotation", [0, None, 0])[1] != turn:
                    problems.append(f"item model {path.stem}: {context} does not show its front (y {turn})")
    # the liquids' still and flowing textures, named by their fluid models in code (client.TecLiquids)
    used_textures.update("nooktech:" + ref for ref in re.findall(r'NookTech\.id\("(block/[a-z_]+)"\)',
                                                                  (java.parent / "client" / "TecLiquids.java").read_text(encoding="utf-8")))
    for png in sorted((ours / "textures/block").rglob("*.png")) + sorted((ours / "textures/item").glob("*.png")):
        ref = "nooktech:" + png.relative_to(ours / "textures").with_suffix("").as_posix()
        if ref not in used_textures:
            problems.append(f"texture {ref} is used by no model")
    if GAME is None:
        problems.append("no patched game jar under build/moddev/artifacts: build first")
    for line in problems:
        print(line)
    print(f"{len(problems)} problems" if problems else "assets: every model and texture resolves")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())

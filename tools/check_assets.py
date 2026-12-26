"""Checks every model the add-on's blocks and items use resolves, down to its textures, as Nookworks' AssetAudit does.

Follows each blockstate and item definition to its models, each model to its parents, and every texture to a PNG: ours
in src/main/resources, Nookworks' in the jar in libs/ the add-on compiles against (build.gradle's nookworksJar: a
next-version dev jar between releases, the release jar before one), vanilla's in
the patched game jar the build keeps. A missing one would show as a magenta block in game. The standalone models the
renderers draw are followed too, read from the client code that registers them. Also: every block and item has a
blockstate or item definition, every texture and model we ship is used, a machine's item shows its front wherever it
is seen, no
file of ours the game reads here - a model, a blockstate, an item's definition, sounds.json, a particle, a texture's
settings - carries a word it does not read, and no model has a face the game would blend that does not say so.

Run from the mod folder, after a build:  python tools/check_assets.py
Its own readers are held to made-up files by tools/check_assets_selftest.py: run that after changing this.
"""
import io
import json
import math
import re
import sys
import zipfile
from pathlib import Path

from PIL import Image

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
    found = re.search(r"def nookworksJar = files\((?:\w+ \?: )?'(libs/[^']+\.jar)'\)",
                      (MOD / "build.gradle").read_text(encoding="utf-8"))
    jar = MOD / found.group(1) if found else None
    return jar if jar is not None and jar.is_file() else newest_nookworks()


def game_jar():
    """The patched game jar of the NeoForge this line builds against (gradle.properties' neo_version), or None before a
    build. The build's folder keeps those of every NeoForge it was ever built against: the first by name was read, on
    the 26.4 line an alpha's (found 2026-12-25) - vanilla's parents and textures came from it."""
    version = re.search(r"^neo_version=(\S+)", (MOD / "gradle.properties").read_text(encoding="utf-8"), re.M)
    jar = MOD / "build/moddev/artifacts" / f"minecraft-patched-{version.group(1)}.jar" if version else None
    return zipfile.ZipFile(jar) if jar is not None and jar.is_file() else None


NOOKWORKS = zipfile.ZipFile(compiled_against())
GAME = game_jar()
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


def read_file(rel):
    """The bytes of the file at {@code rel} (assets/...), from wherever it lives; None if nowhere."""
    local = MOD / "src/main/resources" / rel
    if local.exists():
        return local.read_bytes()
    for jar in (NOOKWORKS, GAME):
        if jar and rel in jar.namelist():
            return jar.read(rel)
    return None


def texture_exists(ref):
    ns, path = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    rel = f"assets/{ns}/textures/{path}.png"
    if (MOD / "src/main/resources" / rel).exists():
        return True
    return any(jar and rel in jar.namelist() for jar in (NOOKWORKS, GAME))


problems = []
used_textures = set()
followed = set()
# Written by the generators only to be put together into an item's model (their combined(...)): nothing draws them alone
ONLY_PARTS = {"nooktech:block/arc_furnace_electrodes_item", "nooktech:block/conveyor_belt_item_belt",
              "nooktech:block/conveyor_belt_item_hubs", "nooktech:block/large_quarry_auger_tip",
              "nooktech:block/pumpkin_carver_pumpkin_shown", "nooktech:block/quarry_auger_tip"}


def check_model(ref, seen=None):
    seen = seen or set()
    followed.add(ref)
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
            # a slot's name, with or without its # (TextureSlots.getMaterial): a texture's path here names no slot
            if key.removeprefix("#") not in textures and ref.startswith("nooktech:"):
                problems.append(f"{ref}: face texture {key} is not defined")
    for value in model.get("textures", {}).values():
        if isinstance(value, dict):  # a sprite with its settings (vanilla's force_translucent): its sprite
            value = value.get("sprite", "")
        if not value.startswith("#"):
            used_textures.add(value)
            if not texture_exists(value):
                problems.append(f"{ref}: missing texture {value}")
    return textures


# The words the game reads in a model's file, the same on 26.3 and 26.4: the client's CuboidModel, ItemTransforms,
# ItemTransform, CuboidModelElement and CuboidFace, and NeoForge's UnbakedModelParser and NeoForgeModelProperties. A box's
# "name" is only for whoever opens the file; "render_type" is not read either, and is held to its pixels (blended_faces).
# A model with a "loader" is the loader's to read, "visibility" among its words: none of ours has one
MODEL_WORDS = {"parent", "textures", "elements", "ambientocclusion", "display", "gui_light", "transform", "render_type"}
DISPLAY_WORDS = {"thirdperson_lefthand", "thirdperson_righthand", "firstperson_lefthand", "firstperson_righthand", "head", "gui",
                 "ground", "fixed", "on_shelf"}
PLACING_WORDS = {"rotation", "right_rotation", "translation", "scale"}
BOX_WORDS = {"name", "from", "to", "rotation", "faces", "shade_direction_override", "light_emission", "neoforge_data"}
TURN_WORDS = {"origin", "axis", "angle", "rescale", "x", "y", "z"}
FACE_WORDS = {"uv", "texture", "cullface", "rotation", "tintindex", "neoforge_data"}
# a texture given as an object (Material), NeoForge's "neoforge_data" (ExtraFaceData) on a box, a face or an item
# layer's texture, and the item layers that take it (ItemModelGenerator.LAYERS)
MATERIAL_WORDS = {"sprite", "force_translucent"}
EXTRA_WORDS = {"color", "light_emission", "ambient_occlusion"}
ITEM_LAYERS = {f"layer{n}" for n in range(5)}


def unread_words(model):
    """The words in a model's file that the game does not read. It passes over a word it does not know without a warning,
    so an old or misspelt one goes on looking as if it did something: "shade": false, which the game no longer reads,
    left what glows in 182 of our models shaded as any block's side is (2026-12-25, as Nookworks found of its own;
    the word since is "shade_direction_override")."""
    if "loader" in model:
        return ["a loader, whose words check_assets does not know"]
    unread = set(model) - MODEL_WORDS
    for slot, value in model.get("textures", {}).items():
        if isinstance(value, dict):  # a misspelt force_translucent left the face to its pixels, and nothing said so
            unread |= {"texture." + word for word in set(value) - MATERIAL_WORDS - ({"neoforge_data"} if slot in ITEM_LAYERS else set())}
            if slot in ITEM_LAYERS:
                unread |= {"neoforge_data." + word for word in set(value.get("neoforge_data", {})) - EXTRA_WORDS}
    for context, placing in model.get("display", {}).items():
        if context not in DISPLAY_WORDS:
            unread.add("display." + context)
        unread |= {"display." + word for word in set(placing) - PLACING_WORDS}
    for box in model.get("elements", []):
        unread |= {"box." + word for word in set(box) - BOX_WORDS}
        unread |= {"neoforge_data." + word for word in set(box.get("neoforge_data", {})) - EXTRA_WORDS}
        turn = box.get("rotation", {})
        unread |= {"rotation." + word for word in set(turn) - TURN_WORDS}
        if "axis" in turn or "angle" in turn:  # a turn is about one axis by an angle, or by x, y and z: not both
            unread |= {f"rotation.{word} (beside axis and angle)" for word in set(turn) & {"x", "y", "z"}}
        for face in box.get("faces", {}).values():
            unread |= {"face." + word for word in set(face) - FACE_WORDS}
            unread |= {"neoforge_data." + word for word in set(face.get("neoforge_data", {})) - EXTRA_WORDS}
    return sorted(unread)


# And in the files beside the models, the same on both lines. A blockstate (BlockStateModelDispatcher, Variant,
# BlockStateModel, multipart.Selector); what a "when" names is the block's own
STATE_WORDS = {"variants", "multipart"}
VARIANT_WORDS = {"model", "x", "y", "z", "uvlock", "weight"}
PART_WORDS = {"when", "apply"}
# An item's definition (ClientItem), its models by their "type" (CuboidItemModelWrapper, ConditionalItemModel,
# SelectItemModel, RangeSelectItemModel) and what each "property" and each tint takes besides - only those the add-on
# uses: another is added here with the words its reader takes (ours and Nookworks' from their codecs)
ITEM_WORDS = {"model", "hand_animation_on_swap", "oversized_in_gui", "swap_animation_scale"}
ITEM_MODEL_WORDS = {"minecraft:model": {"model", "tints", "transformation"},
                    "minecraft:condition": {"property", "on_true", "on_false", "transformation"},
                    "minecraft:select": {"property", "cases", "fallback", "transformation"},
                    "minecraft:range_dispatch": {"property", "scale", "entries", "fallback", "transformation"}}
PROPERTY_WORDS = {"minecraft:has_component": {"component", "ignore_default"}, "minecraft:display_context": set(),
                  "nooktech:still_hot": set(), "nooktech:charge": set(), "nooktech:packed_tier": set()}
TINT_WORDS = {"minecraft:constant": {"value"}, "nookworks:captured_mob": {"which"}}
# sounds.json (SoundEventRegistrationSerializer), a particle (ParticleDescription), a texture's settings (the
# animation, texture and gui sections of its .mcmeta)
SOUND_EVENT_WORDS = {"sounds", "subtitle", "replace"}
SOUND_WORDS = {"name", "type", "volume", "pitch", "weight", "preload", "stream", "attenuation_distance"}
PARTICLE_WORDS = {"textures"}
META_WORDS = {"animation": {"frames", "frametime", "width", "height", "interpolate"},
              "texture": {"blur", "clamp", "mipmap_strategy", "alpha_cutoff_bias"}, "gui": {"scaling"}}
FRAME_WORDS = {"index", "time"}


def unread_in_state(state):
    """The words in a blockstate's file that the game does not read."""
    unread = set(state) - STATE_WORDS
    given = list(state.get("variants", {}).values())
    for part in state.get("multipart", []):
        unread |= {"part." + word for word in set(part) - PART_WORDS}
        given.append(part.get("apply", []))
    for value in given:
        for variant in value if isinstance(value, list) else [value]:
            unread |= {"variant." + word for word in set(variant) - VARIANT_WORDS}
            if "weight" in variant and not isinstance(value, list):  # one of a list is drawn by its weight: one alone has none
                unread.add("variant.weight (of a variant that is not one of a list)")
    return sorted(unread)


def unread_in_item(definition):
    """The words in an item's definition that the game does not read, and any type, property or tint this check does
    not know the words of (named so: it is added above with the words its reader takes)."""
    unread = set(definition) - ITEM_WORDS

    def whole(name):
        """An id as the game reads it: one with no namespace is minecraft's."""
        return "minecraft:" + name if isinstance(name, str) and ":" not in name else name

    def look(model):
        kind = whole(model.get("type"))
        if kind not in ITEM_MODEL_WORDS:
            unread.add(f"the type {kind}, which check_assets does not know the words of")
            return
        words = ITEM_MODEL_WORDS[kind] | {"type"}
        if "property" in words:
            if whole(model.get("property")) not in PROPERTY_WORDS:
                unread.add(f"the property {model.get('property')}, which check_assets does not know the words of")
                return
            words = words | PROPERTY_WORDS[whole(model["property"])]
        unread.update(f"{kind}.{word}" for word in set(model) - words)
        for tint in model.get("tints", []):
            if whole(tint.get("type")) not in TINT_WORDS:
                unread.add(f"the tint {tint.get('type')}, which check_assets does not know the words of")
            else:
                unread.update(f"{tint['type']}.{word}" for word in set(tint) - TINT_WORDS[whole(tint["type"])] - {"type"})
        for case in model.get("cases", []):
            unread.update("case." + word for word in set(case) - {"when", "model"})
        for entry in model.get("entries", []):
            unread.update("entry." + word for word in set(entry) - {"threshold", "model"})
        for inner in [model.get(key) for key in ("on_true", "on_false", "fallback")] + \
                [one.get("model") for one in model.get("cases", []) + model.get("entries", [])]:
            if isinstance(inner, dict):
                look(inner)

    if isinstance(definition.get("model"), dict):
        look(definition["model"])
    return sorted(unread)


def unread_in_sounds(sounds):
    """The words in sounds.json that the game does not read, each with its sound event."""
    unread = set()
    for event, entry in sounds.items():
        unread |= {f"{event}.{word}" for word in set(entry) - SOUND_EVENT_WORDS}
        for sound in entry.get("sounds", []):
            if isinstance(sound, dict):
                unread |= {f"{event}'s sound.{word}" for word in set(sound) - SOUND_WORDS}
    return sorted(unread)


# The folders under textures/ whose pictures are an atlas's sprites - the game reads "animation" for those alone, and of
# "texture" only how they are mipmapped; "gui" for the GUI atlas's (gui/sprites) - and those whose pictures are drawn
# whole, which take "texture"'s blur and clamp and nothing else (SpriteResourceLoader, SpriteContents; TextureContents).
# Only the add-on's own folders: another is named until it is told here which it is
SPRITE_FOLDERS = ("block/", "item/", "particle/", "gui/sprites/")
WHOLE_FOLDERS = ("gui/", "entity/", "monitor/")
SPRITE_TEXTURE_WORDS = {"mipmap_strategy", "alpha_cutoff_bias"}
WHOLE_TEXTURE_WORDS = {"blur", "clamp"}


def unread_in_meta(meta, where):
    """The words in the .mcmeta of the texture at {@code where} (under textures/) that the game does not read, or reads
    and does nothing with there."""
    unread = set(meta) - set(META_WORDS)
    for section, words in META_WORDS.items():
        unread |= {f"{section}.{word}" for word in set(meta.get(section, {})) - words}
    for frame in meta.get("animation", {}).get("frames", []):
        if isinstance(frame, dict):
            unread |= {"frame." + word for word in set(frame) - FRAME_WORDS}
    if where.startswith(SPRITE_FOLDERS):
        unread |= {f"texture.{word} (an atlas's sprite takes none)" for word in set(meta.get("texture", {})) & WHOLE_TEXTURE_WORDS}
        if "gui" in meta and not where.startswith("gui/sprites/"):
            unread.add("gui (read for the GUI's sprites alone)")
    elif where.startswith(WHOLE_FOLDERS):
        unread |= {f"{section} (read for an atlas's sprite alone)" for section in ("animation", "gui") if section in meta}
        unread |= {f"texture.{word} (a picture drawn whole takes none)" for word in set(meta.get("texture", {})) & SPRITE_TEXTURE_WORDS}
    else:
        unread.add(f"anything: check_assets is not told whether textures/{where.split('/')[0]} holds an atlas's sprites")
    return sorted(unread)


def through_parents(ref):
    """A model's textures, boxes and "render_type" with what its parents give it (its own over theirs)."""
    chain = []
    while ref and ref not in BUILTIN and len(chain) < 20:
        model = read_json(ref, "models")
        if model is None:
            break
        chain.append(model)
        ref = model.get("parent")
    textures, boxes, layer = {}, [], None
    for model in reversed(chain):
        textures.update(model.get("textures", {}))
        boxes = model.get("elements", boxes)
        layer = model.get("render_type", layer)
    return textures, boxes, layer


SPRITES = {}


def sprite(ref):
    """A texture's image, the size of one frame of it, where the frames it shows start, and whether it has a clear pixel
    and a half-clear one anywhere (in every frame's cell, shown or not: the game judges the whole picture so)."""
    if ref not in SPRITES:
        ns, path = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
        raw = read_file(f"assets/{ns}/textures/{path}.png")
        if raw is None:
            SPRITES[ref] = None
        else:
            image = Image.open(io.BytesIO(raw)).convert("RGBA")
            meta = read_file(f"assets/{ns}/textures/{path}.png.mcmeta")
            moving = json.loads(meta).get("animation") if meta else None
            frame, starts = frames_of(image.size, moving)
            SPRITES[ref] = (image, frame, starts, see_through(image))
    return SPRITES[ref]


def frames_of(size, moving):
    """One frame's size and the corners of the frames a texture shows, as the game takes them (AnimationMetadataSection's
    calculateFrameSize, SpriteContents.createAnimatedTexture): a width given alone leaves the height the picture's, and
    the other way round; with neither a frame is a square of the shorter side. The frames are those the animation
    lists, or every cell; a texture left with one frame or none does not move, and is read at its first cell alone."""
    if moving is None:
        return size, [(0, 0)]
    side = min(size)
    if "width" in moving or "height" in moving:
        frame = (moving.get("width", size[0]), moving.get("height", size[1]))
    else:
        frame = (side, side)
    if frame[0] <= 0 or frame[1] <= 0:
        return size, [(0, 0)]  # refused whole (whole_frames names it)
    across, cells = size[0] // frame[0], (size[0] // frame[0]) * (size[1] // frame[1])
    listed = moving.get("frames")
    if listed is None:
        shown = list(range(cells))
    else:
        default = moving.get("frametime", 1)
        shown = [index for index, time in ((one["index"], one.get("time", default)) if isinstance(one, dict) else (one, default)
                                           for one in listed) if 0 <= index < cells and time > 0]
    if len(shown) <= 1:
        return frame, [(0, 0)]
    return frame, [(index % across * frame[0], index // across * frame[1]) for index in dict.fromkeys(shown)]


def whole_frames(size, moving):
    """Whether a moving texture's picture is a whole number of its frames each way. The game leaves out a texture
    whose picture is not, and one whose frame has no size (SpriteResourceLoader): it shows as the missing one."""
    width = moving.get("width", size[0] if "height" in moving else min(size))
    height = moving.get("height", size[1] if "width" in moving else min(size))
    return width > 0 and height > 0 and size[0] % width == 0 and size[1] % height == 0


def see_through(image):
    """(a clear pixel, a half-clear one) in an image: what the game cuts a face out for, and what it blends one for.
    Neither in a picture of no area: a uv of no width takes in no pixel."""
    if image.width == 0 or image.height == 0:
        return False, False
    lowest, highest = image.getchannel("A").getextrema()
    if lowest == 255:
        return False, False
    counts = image.getchannel("A").histogram()
    return counts[0] > 0, sum(counts[1:255]) > 0


# the uv the game gives a face that names none (FaceBakery.defaultFaceUV)
DEFAULT_UV = {"down": lambda f, t: (f[0], 16 - t[2], t[0], 16 - f[2]), "up": lambda f, t: (f[0], f[2], t[0], t[2]),
              "north": lambda f, t: (16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]),
              "south": lambda f, t: (f[0], 16 - t[1], t[0], 16 - f[1]),
              "west": lambda f, t: (f[2], 16 - t[1], t[2], 16 - f[1]),
              "east": lambda f, t: (16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1])}


# the faces of a box that look along each axis: a box flat along one keeps only those (UnbakedCuboidGeometry.bake)
ALONG = {"west": 0, "east": 0, "down": 1, "up": 1, "north": 2, "south": 2}


def blended_faces(ref):
    """The faces of a model the game would blend, as glass is, where the model does not mean it: one that names no
    layer or a cut-out or solid one ("render_type") with half-clear pixels under a face, and one named so whose texture
    says force_translucent.

    The game no longer reads "render_type": it draws each face solid, cut out or blended by the pixels under its uv - a
    clear one cuts it out, a half-clear one blends it (FaceBakery.computeMaterialTransparency, ChunkSectionLayer's
    byTransparency; over the frames a moving texture shows) - or blended whatever they are where the model's texture
    says force_translucent. The generators still write the word, as the word of what is meant (the add-on's editions
    for older games need it read); here it is held to what it says, so a half-clear pixel straying into a texture is
    found, not left to sort and blend - in a model that names no layer too. What is meant blended says so: by the
    word, or by force_translucent in a model that names none. A uv past its texture's edge is named in any model:
    the game refuses to work such a face out."""
    textures, boxes, layer = through_parents(ref)
    meant = isinstance(layer, str) and layer.split(":")[-1] == "translucent"
    named = f"is named {layer}" if layer else "names no layer"
    found = []
    for box in boxes:
        flat = [box["from"][axis] == box["to"][axis] for axis in range(3)]
        for side, face in box.get("faces", {}).items():
            if any(flat[axis] and axis != ALONG[side] for axis in range(3)):
                continue  # never drawn: a flat box's edge
            value, hops = "#" + face.get("texture", "").removeprefix("#"), 0
            while isinstance(value, str) and value.startswith("#") and hops < 20:
                value, hops = textures.get(value[1:]), hops + 1
            forced = isinstance(value, dict) and value.get("force_translucent", False)
            if isinstance(value, dict):
                value = value.get("sprite")
            got = sprite(value) if isinstance(value, str) else None
            if got is None:
                continue  # a missing texture is reported by check_model
            image, (width, height), starts, (clear, half_clear) = got
            where = f"{box.get('name', 'a box')}'s {side} ({value})"
            if forced:
                if layer and not meant:
                    found.append(f"the model {named}, but the game would blend {where}: force_translucent")
                continue
            if not clear and not half_clear:
                continue
            uv = face.get("uv") or DEFAULT_UV[side](box["from"], box["to"])
            u0, v0, u1, v1 = min(uv[0], uv[2]) / 16, min(uv[1], uv[3]) / 16, max(uv[0], uv[2]) / 16, max(uv[1], uv[3]) / 16
            if (u0, v0, u1, v1) != (0, 0, 1, 1):
                x0, y0, x1, y1 = math.floor(u0 * width), math.floor(v0 * height), math.ceil(u1 * width), math.ceil(v1 * height)
                if x0 < 0 or y0 < 0 or x1 > width or y1 > height:
                    found.append(f"{where}: its uv {list(uv)} is past the texture's edge")
                    continue
                half_clear = any(see_through(image.crop((fx + x0, fy + y0, fx + x1, fy + y1)))[1] for fx, fy in starts)
            if half_clear and not meant:
                found.append(f"the model {named}, but the game would blend {where}: half-clear pixels under it")
    return found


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
    # the Lava Pipe's arm set to pull: client.LavaLineClient registers the model its block names (lava.LavaPipeBlock)
    flange = re.search(r'PULL_FLANGE = NookTech\.id\("(block/\w+)"\)',
                       (MOD / "src/main/java/dev/nooktech/lava/LavaPipeBlock.java").read_text(encoding="utf-8"))
    if flange is None:
        problems.append("LavaPipeBlock.PULL_FLANGE: its model's name was not found")
    else:
        check_model("nooktech:" + flange[1])
    found_otherwise = {"EnergyCablePlugModel", "BrickFurnaceRenderer", "ConveyorSupportModel", "ElectricSifterRenderer", "BulkheadNodeModel", "PlasmaBulkheadModel",
                       "LavaLineClient"}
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
        for path in sorted((ours / kind).rglob("*.json")):  # the game lists a folder's folders too
            for ref in models_in(json.loads(path.read_text(encoding="utf-8"))):
                check_model(ref)
    # what the game reads here beyond these goes unchecked: a folder of another kind (equipment, font, atlases...) is named
    for other in sorted(set(path.name for path in ours.iterdir()) - {"blockstates", "items", "lang", "models", "particles", "sounds",
                                                                    "sounds.json", "textures"}):
        problems.append(f"assets/nooktech/{other}: check_assets does not look into it")
    # every model we ship, used or not: no word the game does not read, and no face it would blend that is not meant so
    for path in sorted((ours / "models").rglob("*.json")):
        ref = "nooktech:" + path.relative_to(ours / "models").with_suffix("").as_posix()
        unread = unread_words(json.loads(path.read_text(encoding="utf-8")))
        if unread:
            problems.append(f"{ref}: the game does not read {unread} in a model")
        for face in blended_faces(ref):
            problems.append(f"{ref}: {face}")
        # a model reached from no blockstate, item or renderer read above is one whose textures went unlooked at: a
        # renderer naming it in a way this cannot read, or a model left over
        if ref not in followed and ref not in ONLY_PARTS:
            problems.append(f"{ref}: nothing check_assets follows draws it")
    # and the files beside them
    for folder, reader, what in (("blockstates", unread_in_state, "a blockstate"), ("items", unread_in_item, "an item's definition"),
                                 ("particles", lambda particle: sorted(set(particle) - PARTICLE_WORDS), "a particle")):
        for path in sorted((ours / folder).rglob("*.json")):
            unread = reader(json.loads(path.read_text(encoding="utf-8")))
            if unread:
                problems.append(f"{path.relative_to(ours).as_posix()}: the game does not read {unread} in {what}")
    unread = unread_in_sounds(json.loads((ours / "sounds.json").read_text(encoding="utf-8")))
    if unread:
        problems.append(f"sounds.json: the game does not read {unread}")
    for path in sorted((ours / "textures").rglob("*.mcmeta")):
        meta, where = json.loads(path.read_text(encoding="utf-8")), path.relative_to(ours / "textures").as_posix()
        unread = unread_in_meta(meta, where)
        if unread:
            problems.append(f"{path.relative_to(ours).as_posix()}: the game does not read {unread} in a texture's settings")
        picture = path.with_suffix("")  # x.png.mcmeta is x.png's
        if not picture.is_file():
            problems.append(f"{path.relative_to(ours).as_posix()}: the settings of a picture that is not there")
        elif "animation" in meta and where.startswith(SPRITE_FOLDERS):
            size = Image.open(picture).size
            if not whole_frames(size, meta["animation"]):
                problems.append(f"{path.relative_to(ours).as_posix()}: the picture, {size[0]} by {size[1]}, is not a whole number of "
                                f"its frames: the game leaves the texture out")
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
        problems.append("no patched game jar of this line's NeoForge under build/moddev/artifacts: build first")
    for line in problems:
        print(line)
    print(f"{len(problems)} problems" if problems else "assets: every model and texture resolves")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())

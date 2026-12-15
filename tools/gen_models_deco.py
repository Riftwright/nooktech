"""The catwalk's stairs and ladder (dev.nooktech.deco), run by gen_models.py at the end of its own (its extras). Built
of the catwalk's own textures - its grating, its frame steel, its black iron rail and Nookworks' brass - so the three
read as one make; drawn facing north (the stairs climbing north, the ladder on a wall to its south) and turned.

Steel Stairs: four grating treads a block, each four pixels up and four on, its front edged in the frame's angle,
between two stringers of frame steel laid at 45 degrees; along each railed side a top rail and a knee rail at 45
degrees, a post at the middle capped in brass, and where the flight ends at nothing to meet (SteelStairsBlock FOOT,
HEAD) a post at that end. The rails run from fifteen pixels over the floor at its foot - the catwalk's rail top over its
deck - to fifteen over the block above at its head, so they meet a catwalk's rail at either end level, and one flight's
run on into the next's set a block up and on: each sloped part is cut square to its slope at the block's edges, the next
one's cut lying in the same plane. Its stringers run so too, standing a little over a catwalk's deck where they meet it.
Where the flight ends at a post, its parts end short of the block's edge instead (sloped()'s foot and head): cut square
across the slope, a part's end leans out past the block's edge at one corner, and those corners poked through the posts'
far faces as spikes and stood the stringers' heads up over the top tread (the review, 2026-11-04). So each side's rail
and stringer come in a model for each way its ends meet, the blockstate choosing by foot_post, head_post and its rail.

Steel Ladder: two black iron stiles standing off the wall on a bracket, four steel rungs a block; flat in the hand and
the inventory as vanilla's ladder is (its icon: tools/textures/gen_tec_deco.py). Its top finishes where it goes
(SteelLadderBlock.TOP): at a catwalk its stiles reach on to the deck's top; up a wall that ends there they rise past the
top and bend back over the edge down onto the roof, a goose-neck - in the stiles' black iron, chamfered at both bends,
each coming down on a foot plate.
"""

import math

NS = "nooktech"
BRASS = "nookworks:block/brass_fitting"
TURNS = (("north", {}), ("east", {"y": 90}), ("south", {"y": 180}), ("west", {"y": 270}))
SLOPE = 16 * math.sqrt(2)  # a sloped part's length across one block at 45 degrees
TREADS = 4
RISE = 16 // TREADS
TREAD_ROWS = (1, 4)  # the grating's rows every tread takes, three deep between its cross rods, so the four look alike
# the sloped parts: their middle's height over z 8 (so 8 less at the block's foot edge, 8 more at its head edge) and their
# thickness square to the slope (their height seen from the side is that times the square root of two)
# The stringer is five pixels deep seen from the side, its underside y = 15 - z and its top y = 20 - z: its underside
# meets each tread's back at its bottom (y 4i + 3 at z 12 - 4i) and its top each nosing's front at its top (y 4i + 4 at
# z 16 - 4i), so the treads' ends lie wholly inside it. Four deep and half a pixel higher, each tread's back hung under
# it, a row of teeth along its underside seen from the side (the review, 2026-11-04)
STRINGER = (9.5, 5 / math.sqrt(2))
STRINGER_ROWS = (1, round(1 + 5 / math.sqrt(2), 2))  # the frame's rows its inner long face takes, as many as it is thick
TOP_RAIL = (22.12, 1.25)  # its top 15 over the floor at the foot, as the catwalk's top rail over its deck
KNEE_RAIL = (16.0, 1.0)
RAIL_X = {"left": (0.25, 1.25), "right": (14.75, 15.75)}  # as the catwalk's west and east rails
# a stringer's x: flush with the block's side where no rail stands (against a wall, or the next flight's stringer in a
# wide stair); under a rail its outer face a quarter pixel in, in the rails' plane, so the posts stand proud of it as
# they stand proud of the rails. Flush there too, the posts' outer faces lay in its own where it ran into them, and the
# stringer showed through the foot post's face in place of the post
STRINGER_X = {("left", False): (0, 1), ("right", False): (15, 16), ("left", True): (0.25, 1), ("right", True): (15, 15.75)}
POST_X = {"left": 0.0, "right": 14.5}
POST_W = 1.5
CAP_OVER = 0.25
# a rail ending at a post is drawn in along it by the post's half width over the slope's cosine: its middle line then
# ends over the post's middle, both its corners inside the post
RAIL_INTO_POST = POST_W / 2 * math.sqrt(2)
LANDING = 4  # where an unrailed side's stringer ends at the flight's head: its top corner at the top tread's nosing


def r(v):
    return round(v, 4)


def sloped(x0, x1, mid, thick, name, tex, side_rows, top_row, under_row, foot=0.0, head=0.0):
    """
    A part laid at 45 degrees up toward the north across the block: centred over z 8 at height {@code mid}, its ends cut
    square to the slope at the block's edges, or drawn in from them along the part by {@code foot} and {@code head};
    its long faces read {@code side_rows} of {@code tex} along it, as much of the texture's width as is left of it.
    """
    y0, y1 = mid - thick / 2, mid + thick / 2
    z0, z1 = 8 - SLOPE / 2 + head, 8 + SLOPE / 2 - foot  # unturned, its z0 end is the one turned up to the head
    w = x1 - x0
    a, b = side_rows
    k = 16 / SLOPE
    west = {"texture": tex, "uv": [r(head * k), a, r(16 - foot * k), b]}  # a west face's u runs north to south
    east = {"texture": tex, "uv": [r(foot * k), a, r(16 - head * k), b]}
    return {"from": [r(x0), r(y0), r(z0)], "to": [r(x1), r(y1), r(z1)], "name": name,
            "rotation": {"origin": [r((x0 + x1) / 2), r(mid), 8], "axis": "x", "angle": 45},
            "faces": {"west": west, "east": east,
                      "up": {"texture": tex, "uv": [0, top_row, w, top_row + 1], "rotation": 90},
                      "down": {"texture": tex, "uv": [0, under_row, w, under_row + 1], "rotation": 90},
                      "north": {"texture": tex, "uv": [0, a, w, b]}, "south": {"texture": tex, "uv": [0, a, w, b]}}}


def post(x0, z0, y0, top, cap_top):
    """A post 1.5 square at {@code x0}, {@code z0} from {@code y0} to {@code top}, its sides the rail's lit and mid rows
    turned upright, and a brass cap over it to {@code cap_top} standing out all round, as the catwalk's posts."""
    R = "#rail"
    side = {"texture": R, "uv": [0, 1, r(min(16, top - y0)), 2.5], "rotation": 270}
    a, b = -CAP_OVER, POST_W + CAP_OVER
    return [{"from": [x0, r(y0), z0], "to": [x0 + POST_W, top, z0 + POST_W], "name": "post", "faces": {
                **{d: dict(side) for d in ("north", "east", "south", "west")}, "down": {"texture": R, "uv": [0, 10, 1.5, 11.5]}}},
            {"from": [x0 + a, top, z0 + a], "to": [x0 + b, cap_top, z0 + b], "name": "post cap", "faces": {
                **{d: {"texture": "#brass", "uv": [0, 2, b - a, 2 + cap_top - top]} for d in ("north", "east", "south", "west")},
                "up": {"texture": "#brass", "uv": [0, 2, b - a, 2 + b - a]}, "down": {"texture": "#brass", "uv": [0, 5, b - a, 5 + b - a]}}}]


def stair_elements():
    """
    The flight's treads, each a grating plate with the frame's angle along its front. Every tread takes the same rows of
    the grating (TREAD_ROWS), clear of its cross rods: taken by where each lay, two had a rod and two had none. Each
    tread and nosing has its ends, in the frame's steel, hidden by the stringers but where one ends under the top tread.
    """
    G, F = "#deck", "#frame"
    v0, v1 = TREAD_ROWS
    els = []
    for i in range(TREADS):
        top = RISE * (i + 1)
        front, back = 16 - RISE * i, 16 - RISE * (i + 1)
        end = {"texture": F, "uv": [1, 1, front - back, 2]}
        els.append({"from": [1, top - 1, back], "to": [15, top, front - 1], "name": "tread", "faces": {
            "up": {"texture": G, "uv": [1, v0, 15, v1]}, "down": {"texture": G, "uv": [1, v0, 15, v1]},
            "north": {"texture": F, "uv": [1, 1, 15, 2]}, "west": dict(end), "east": dict(end)}})
        nose_end = {"texture": F, "uv": [0, 0, 1, 1.5]}
        els.append({"from": [1, top - 1.5, front - 1], "to": [15, top, front], "name": "nosing", "faces": {
            "up": {"texture": F, "uv": [1, 0, 15, 1]}, "south": {"texture": F, "uv": [1, 0, 15, 1.5]},
            "north": {"texture": F, "uv": [1, 1, 15, 1.5]}, "down": {"texture": F, "uv": [1, 14, 15, 15]},
            "west": dict(nose_end), "east": dict(nose_end)}})
    return els


def stringer(side, railed, foot=False, head=False):
    """
    A side's stringer ({@code railed} or not: STRINGER_X), its ends as the flight's are. At a foot post ({@code foot})
    drawn in so its top corner comes to the block's foot edge, inside the post, not through it. Where the flight ends at
    nothing to meet at its head ({@code head}): on a railed side drawn in so its lower corner comes to the head edge and
    the head post still stands on it; on an unrailed side (the inner sides of a wide stair) ended under the top tread's
    nosing, where it stood over the tread as a stub. Where the flight meets a catwalk or runs on into the next flight,
    its ends run to the block's edges.
    """
    x0, x1 = STRINGER_X[side, railed]
    mid, thick = STRINGER
    across = thick / 2 / math.sqrt(2)  # how far, in z, its corners stand either side of its middle line's end
    edge_in = across * math.sqrt(2)  # drawn in that far in z (along it, over the slope's cosine): its corner to the edge
    foot_in = edge_in if foot else 0.0
    head_in = 0.0 if not head else edge_in if railed else (LANDING - across) * math.sqrt(2)
    el = sloped(x0, x1, mid, thick, "stringer", "#frame", STRINGER_ROWS, 0, 14, foot=r(foot_in), head=r(head_in))
    # its outer long face takes the frame's lit top row over as many rows as it is thick, as the catwalk frame's outer
    # faces do (its inner face, as theirs, skips it): on the frame's flat mid rows alone the largest face of the flight
    # seen from the side was one even dark plank (the review, 2026-11-04)
    outer = el["faces"]["west" if side == "left" else "east"]
    outer["uv"][1], outer["uv"][3] = 0, round(STRINGER_ROWS[1] - STRINGER_ROWS[0], 2)
    return [el]


def stringer_model(side, railed, foot, head):
    """The name of a side's stringer model, railed or not, with those ends (stringer())."""
    return f"steel_stairs_stringer_{side}" + ("_railed" if railed else "") + ("_foot" if foot else "") + ("_head" if head else "")


def rail_elements(side, foot=False, head=False):
    """A railed side's top rail and knee rail at 45 degrees, ended inside the posts at its {@code foot} or {@code head}
    where those stand, and its middle post standing on the stringer."""
    x0, x1 = RAIL_X[side]
    mid_top = TOP_RAIL[0] + TOP_RAIL[1] * math.sqrt(2) / 2  # the top rail's top over z 8
    stringer_top = STRINGER[0] + STRINGER[1] * math.sqrt(2) / 2
    cut = {"foot": r(RAIL_INTO_POST) if foot else 0.0, "head": r(RAIL_INTO_POST) if head else 0.0}
    return ([sloped(x0, x1, *TOP_RAIL, "top rail", "#rail", (1, 2.5), 0, 10, **cut),
             sloped(x0, x1, *KNEE_RAIL, "knee rail", "#rail", (2, 3), 0, 10, **cut)]
            # its foot over the stringer's face, half a pixel under its top edge at the post's lower side: a pixel and a
            # half under it, the post's underside lay in the third nosing's
            + post(POST_X[side], 7.25, r(stringer_top - 1.25), r(mid_top + 0.5), r(mid_top + 1)))


def foot_post(side):
    """The post a rail ends at where the flight starts from the floor: at its foot edge, as tall as the catwalk's."""
    return post(POST_X[side], 14.5, 0, 15.5, 16)


def head_post(side):
    """The post a rail ends at where the flight comes up to a floor: on its top tread at its head edge, over the rail's end."""
    return post(POST_X[side], 0, 15, 31.5, 32)


# a side's rail and stringer models by their ends: steel_stairs_rail_left runs to both edges, _foot, _head and
# _foot_head end at the flight's foot and head posts (a stringer's head on an unrailed side under the top tread)
RAIL_ENDS = ((False, False, ""), (True, False, "_foot"), (False, True, "_head"), (True, True, "_foot_head"))


def steel_stairs(g):
    textures = {"deck": f"{NS}:block/catwalk_deck", "frame": f"{NS}:block/catwalk_frame", "rail": f"{NS}:block/catwalk_rail",
                "brass": BRASS, "particle": f"{NS}:block/catwalk_frame"}
    base = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": textures}
    g.block_model("steel_stairs", {**base, "elements": stair_elements()})
    for side in ("left", "right"):
        for foot, head, suffix in RAIL_ENDS:
            g.block_model(f"steel_stairs_rail_{side}{suffix}", {**base, "elements": rail_elements(side, foot, head)})
        for railed in (False, True):
            for foot, head, _ in RAIL_ENDS:
                g.block_model(stringer_model(side, railed, foot, head), {**base, "elements": stringer(side, railed, foot, head)})
        g.block_model(f"steel_stairs_foot_{side}", {**base, "elements": foot_post(side)})
        g.block_model(f"steel_stairs_head_{side}", {**base, "elements": head_post(side)})
    parts = []
    for facing, turn in TURNS:
        parts.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/steel_stairs", **turn}})
        for side in ("left", "right"):
            rail = f"{side}_rail"
            for foot, head, suffix in RAIL_ENDS:
                parts.append({"when": {"facing": facing, rail: "true", "foot_post": str(foot).lower(), "head_post": str(head).lower()},
                              "apply": {"model": f"{NS}:block/steel_stairs_rail_{side}{suffix}", **turn}})
            for railed in (False, True):  # its stringer, by its rail and its ends
                for foot, head, _ in RAIL_ENDS:
                    parts.append({"when": {"facing": facing, rail: str(railed).lower(), "foot_post": str(foot).lower(),
                                           "head_post": str(head).lower()},
                                  "apply": {"model": f"{NS}:block/{stringer_model(side, railed, foot, head)}", **turn}})
            parts.append({"when": {"facing": facing, rail: "true", "foot_post": "true"},
                          "apply": {"model": f"{NS}:block/steel_stairs_foot_{side}", **turn}})
            parts.append({"when": {"facing": facing, rail: "true", "head_post": "true"},
                          "apply": {"model": f"{NS}:block/steel_stairs_head_{side}", **turn}})
    g.blockstate("steel_stairs", {"multipart": parts})
    # its item: a lone flight seen from its foot's corner, its treads climbing away to the right, railed along its far
    # (left) side only, with a post at its foot and its head post drawn only to the knee rail's height, so the rail ends
    # at a post rather than in the air. Railed both sides with full posts at both ends it stood two blocks high to its
    # head posts' caps, so it was drawn small, a cage of black sticks with the treads hidden behind the near rail (the
    # review, 2026-11-04); seen from the side, as vanilla's stairs' icon is, the near rail hid them too.
    # Its handrail is the knee rail alone, its middle post cut down to it: with the top rail climbing to 31 at its head
    # the whole had to be drawn at 0.455 to fit the slot top to bottom, its treads small, the weakest icon of the family
    # in the slot (the review, 2026-11-04); without it the flight is drawn about a fifth larger, filling the slot top to
    # bottom, moved down and half a pixel right to sit in its middle. The bare flight without any rail filled the slot
    # too but read as a rack. Without a head post the knee rail, cut for one, ended in the air over the top tread, a bare
    # slanted stick standing up out of the flight as the icon's tallest point, where the placed block ends every railed
    # end at a capped post (the review, 2026-11-04): its head post, cut down to the rail, is drawn a little smaller
    # (0.515) to keep its cap's top inside the slot, measured by the model's projected corners, not the drawn pixels
    knee_top = KNEE_RAIL[0] + KNEE_RAIL[1] * math.sqrt(2) / 2  # the knee rail's top over z 8
    stringer_top = STRINGER[0] + STRINGER[1] * math.sqrt(2) / 2
    head_rail_top = knee_top + (8 - POST_W / 2)  # the knee rail's top over the head post's middle (z 0.75)
    elements = (stair_elements() + stringer("left", True, True, True) + stringer("right", False, True, True)
                + [e for e in rail_elements("left", foot=True, head=True) if e["name"] == "knee rail"]
                + post(POST_X["left"], 7.25, r(stringer_top - 1.25), r(knee_top + 0.5), r(knee_top + 1))
                + post(POST_X["left"], 0, 15, r(head_rail_top + 0.5), r(head_rail_top + 1))
                + foot_post("left"))
    g.write(g.ASSETS / "models/item/steel_stairs.json", {**base, "elements": elements, "display": {
        "gui": {"rotation": [30, 315, 0], "translation": [0.5, -2.6, 0], "scale": [0.515, 0.515, 0.515]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 1, 0], "scale": [0.2, 0.2, 0.2]},
        # in a frame larger and lifted to its middle, its flight side on (it sat low, a thin outline like a bed's frame);
        # held turned a quarter so the treads climb in profile and lifted over the hotbar line, a little larger: only its
        # posts and caps showed (r21 review, L-fr-8, L-st50-1, L-fp30-5)
        "fixed": {"rotation": [0, 90, 0], "translation": [0, -2.25, 0], "scale": [0.5, 0.5, 0.5]},
        "thirdperson_righthand": {"rotation": [75, 135, 0], "translation": [0, 1.5, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_righthand": {"rotation": [0, 225, 0], "translation": [0, 2, 0], "scale": [0.35, 0.35, 0.35]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 2, 0], "scale": [0.35, 0.35, 0.35]}}})
    g.item("steel_stairs", f"{NS}:item/steel_stairs")


# the Steel Ladder's stiles: their west edges, their depth off the wall (z), their width square
LADDER_STILES = (1.5, 13)
STILE_Z = (13.5, 15)
STILE_W = 1.5
# how far a ladder's stiles reach on at a catwalk: to its deck's top (gen_models_steel.py's deck, two pixels)
CATWALK_DECK = 2
# the goose-neck over a roof's edge (the wall's top at y 16, the wall from z 16): its rise straight up out of the stile, a
# 45-degree bend over to the top bar, the top bar across the edge, a bend down and the drop onto the roof, each bend a
# pixel and a half on and as much up along its middle line; the drop's middle line HOOK_DROP_Z, the top bar's HOOK_TOP_Y.
# Six pixels over the roof and six across from the stile's face to the drop's far side (the user, 2026-11-12: at ten
# and three quarters by eight 「ちょっと大きすぎるというか、主張が強すぎる」)
HOOK_TOP_Y = 21.25
HOOK_BEND = 1.5
HOOK_DROP_Z = 18.75


def vertical_bar(x0, z0, y0, y1, name, ends=("up",)):
    """A stile's piece standing from y0 to y1 at z0 (STILE_W square), its faces read off the rail texture as the stile's
    are - lit down the face away from the wall and the one toward it, its sides a step darker - its {@code ends} capped."""
    R = "#rail"
    length = round(y1 - y0, 4)
    lit = {"texture": R, "uv": [0, 1, length, 1 + STILE_W], "rotation": 270}
    side = {"texture": R, "uv": [0, 3, length, 3 + STILE_W], "rotation": 270}
    faces = {"north": dict(lit), "south": dict(lit), "east": dict(side), "west": dict(side)}
    if "up" in ends:
        faces["up"] = {"texture": R, "uv": [0, 0, STILE_W, STILE_W]}
    if "down" in ends:
        faces["down"] = {"texture": R, "uv": [0, 10, STILE_W, 10 + STILE_W]}
    return {"from": [x0, y0, z0], "to": [x0 + STILE_W, y1, z0 + STILE_W], "name": name, "faces": faces}


def ladder_catwalk_top():
    """A ladder's top under a catwalk's step: each stile on up to the deck's top, so the climber's hands end at the
    walkway (the user, 2026-11-08: 「上り先にキャットウォークがあるときは、あと数ピクセルだけ上まで伸ばす」)."""
    return [vertical_bar(x0, STILE_Z[0], 16, 16 + CATWALK_DECK, "stile top") for x0 in LADDER_STILES]


def ladder_hook():
    """
    A ladder's top hooked over the roof's edge (the user, 2026-11-08: 「屋上によくある梯子みたいに、上に引っ掛ける形」): each
    stile rises on past the top, bends over at 45 degrees to a bar across the wall's edge, bends down again and drops onto
    the roof on a foot plate - a rooftop access ladder's goose-neck. The climber steps off between its rails (drawn only:
    the ladder's shape is vanilla's).
    <p>
    Each joint mitred as a bent tube's is: a straight piece and its bend meet at the miter's outer corner exactly - the
    straight one runs on to it, the bend's square end starts from it - so the outline turns without a step, and each
    piece's square end lies inside the other. Ends run a little past (as before 2026-11-12) left the bend's corner standing
    out of the outline and a notch beside it, read as a gap at each bend (the user, 「カーブのところに隙間」).
    """
    R = "#rail"
    half = STILE_W / 2
    rise_z = STILE_Z[0] + half  # the stile's middle line
    top_lo, top_hi = HOOK_TOP_Y - half, HOOK_TOP_Y + half
    bend_y = HOOK_TOP_Y - HOOK_BEND  # where each straight upright's middle line meets its bend's
    miter = half * (2 ** 0.5 - 1)  # from a joint's middle to its miter's outer corner, along either piece
    els = []
    for x0 in LADDER_STILES:
        # each upright on to its miter's outer corner
        els.append(vertical_bar(x0, STILE_Z[0], 16, round(bend_y + miter, 4), "hook rise", ends=()))
        els.append(vertical_bar(x0, HOOK_DROP_Z - half, 16.5, round(bend_y + miter, 4), "hook drop", ends=()))
        # the top bar across the edge, its length along z, from miter corner to miter corner: lit on top, shaded under,
        # its sides the stile's lit row
        z0, z1 = round(rise_z + HOOK_BEND - miter, 4), round(HOOK_DROP_Z - HOOK_BEND + miter, 4)
        length = round(z1 - z0, 4)
        els.append({"from": [x0, top_lo, z0], "to": [x0 + STILE_W, top_hi, z1], "name": "hook top", "faces": {
            "up": {"texture": R, "uv": [0, 0, length, STILE_W], "rotation": 90},
            "down": {"texture": R, "uv": [0, 10, length, 10 + STILE_W], "rotation": 90},
            "east": {"texture": R, "uv": [0, 1, length, 1 + STILE_W]},
            "west": {"texture": R, "uv": [0, 1, length, 1 + STILE_W]}}})
        # the bends: a bar standing up turned 45 degrees about x through each bend's middle, over toward the wall (+45)
        # and back down from it (-45), from miter corner to miter corner
        reach = HOOK_BEND * 2 ** 0.5 + 2 * miter
        mid_y = HOOK_TOP_Y - HOOK_BEND / 2
        for mid_z, angle in ((rise_z + HOOK_BEND / 2, 45), (HOOK_DROP_Z - HOOK_BEND / 2, -45)):
            bend = vertical_bar(x0, mid_z - half, round(mid_y - reach / 2, 4), round(mid_y + reach / 2, 4), "hook bend", ends=())
            bend["rotation"] = {"origin": [x0 + half, mid_y, mid_z], "axis": "x", "angle": angle}
            els.append(bend)
        # its foot plate on the roof, a quarter pixel proud of the bar at its sides and three quarters along it
        p0, p1 = HOOK_DROP_Z - half - 0.75, HOOK_DROP_Z + half + 0.75
        foot = round(p1 - p0, 4)
        els.append({"from": [x0 - 0.25, 16, p0], "to": [x0 + STILE_W + 0.25, 16.5, p1], "name": "hook foot", "faces": {
            "up": {"texture": R, "uv": [0, 0, STILE_W + 0.5, foot]},
            "north": {"texture": R, "uv": [0, 1, STILE_W + 0.5, 1.5]}, "south": {"texture": R, "uv": [0, 1, STILE_W + 0.5, 1.5]},
            "east": {"texture": R, "uv": [0, 3, foot, 3.5]}, "west": {"texture": R, "uv": [0, 3, foot, 3.5]}}})
    return els


def steel_ladder(g):
    """Its stiles in the rail's black iron, lit down their front; its rungs in the frame's steel, lit along their tops;
    a bracket from each stile to the wall at the block's middle. Its top finished where it goes (ladder_catwalk_top,
    ladder_hook), as SteelLadderBlock.TOP has it."""
    R, F = "#rail", "#frame"
    stile_front = {"texture": R, "uv": [0, 1, 16, 2.5], "rotation": 270}
    stile_side = {"texture": R, "uv": [0, 3, 16, 4.5], "rotation": 270}
    els = []
    for x0 in LADDER_STILES:
        els.append({"from": [x0, 0, 13.5], "to": [x0 + 1.5, 16, 15], "name": "stile", "faces": {
            "north": dict(stile_front), "south": dict(stile_side), "east": dict(stile_side), "west": dict(stile_side),
            "up": {"texture": R, "uv": [0, 0, 1.5, 1.5]}, "down": {"texture": R, "uv": [0, 10, 1.5, 11.5]}}})
        els.append({"from": [x0 + 0.25, 7, 15], "to": [x0 + 1.25, 8.5, 16], "name": "bracket", "faces": {
            "up": {"texture": R, "uv": [0, 0, 1, 1]}, "down": {"texture": R, "uv": [0, 10, 1, 11]},
            "east": {"texture": R, "uv": [0, 2, 1, 3.5]}, "west": {"texture": R, "uv": [0, 2, 1, 3.5]}}})
    for y in (2, 6, 10, 14):
        els.append({"from": [3, y, 13.75], "to": [13, y + 1, 14.75], "name": "rung", "faces": {
            "up": {"texture": F, "uv": [3, 0, 13, 1]}, "north": {"texture": F, "uv": [3, 1, 13, 2]},
            "south": {"texture": F, "uv": [3, 2, 13, 3]}, "down": {"texture": F, "uv": [3, 14, 13, 15]}}})
    textures = {"rail": f"{NS}:block/catwalk_rail", "frame": f"{NS}:block/catwalk_frame", "particle": f"{NS}:block/catwalk_rail"}
    g.block_model("steel_ladder", {"parent": "minecraft:block/block", "textures": textures, "elements": els})
    g.block_model("steel_ladder_top_catwalk", {"parent": "minecraft:block/block", "textures": textures, "elements": ladder_catwalk_top()})
    g.block_model("steel_ladder_top_hook", {"parent": "minecraft:block/block", "textures": textures, "elements": ladder_hook()})
    parts = []
    for facing, turn in TURNS:
        parts.append({"when": {"facing": facing}, "apply": {"model": f"{NS}:block/steel_ladder", **turn}})
        for top in ("catwalk", "hook"):
            parts.append({"when": {"facing": facing, "top": top}, "apply": {"model": f"{NS}:block/steel_ladder_top_{top}", **turn}})
    g.blockstate("steel_ladder", {"multipart": parts})
    g.flat_item("steel_ladder")


# ---- the Steel Brace (SteelBraceBlock), drawn in the upright plane facing south (normal z: its a axis x, its b axis y).
# Two bars of angle pass either side of the plane's middle pixel - the rising one before it, the falling one behind - so
# an X's never meet; the gusset plates they are bolted to are that middle pixel. A bar is drawn lying along x, its leg
# along its upper edge, and turned 45 degrees about the block's middle; each half of it apart, since each end is its own:
# run to the block's corner, to meet the next brace, or stopped short on a gusset.
BRACE_HALF = 8 * 2 ** 0.5  # from the block's middle to its corner
BRACE_STOP = 3.5  # how far short of the corner a bolted end stops
BRACE_BOLTS = (4.75, 6.75)  # its bolts' middles, from the corner
BRACE_GUSSET = ((0, 3, 6), (3, 5, 5), (5, 6, 3))  # a gusset's rows out from the corner: from, to, how far along


def brace_half(rising, hi, bolted):
    """Half a bar, from the middle to its end toward x's high side ({@code hi}) or low: the angle's flat against the
    gusset's plane, its leg standing out from it; {@code bolted} short of the corner, with its bolts."""
    turn = {"origin": [8, 8, 8], "axis": "z", "angle": 45 if rising else -45}
    length = BRACE_HALF - (BRACE_STOP if bolted else 0)

    def across(near, far):
        """A span out from the gusset's face (z 8.5, or 7.5 behind), the way this bar lies."""
        return (round(8.5 + near, 3), round(8.5 + far, 3)) if rising else (round(7.5 - far, 3), round(7.5 - near, 3))

    def along(near, far):
        """A span from the middle toward this half's end."""
        return (round(8 + near, 4), round(8 + far, 4)) if hi else (round(8 - far, 4), round(8 - near, 4))

    def long(side, u0, u1):
        """A long face's uv, the texture's columns u0..u1 laid lengthwise, u0 uppermost, its rows counted from the bar's
        middle: the two halves mirror there, and a run of braces at each corner, so no joint shows."""
        toward = hi if side != "north" else not hi  # whether this face's right is the far end
        v = (round(length, 4), 0) if toward else (0, round(length, 4))
        return {"texture": "#bar", "uv": [u0, v[0], u1, v[1]], "rotation": 90}

    def box(name, span, y, z, faces):
        return {"from": [span[0], y[0], z[0]], "to": [span[1], y[1], z[1]], "rotation": turn, "name": name, "faces": faces}

    cut = {"texture": "#bar", "uv": [12, 0, 16, 1]}
    far_end = "east" if hi else "west"
    front, back = ("south", "north") if rising else ("north", "south")
    span = along(0, length)
    # the up faces run from the gusset's side out or in as the bar lies: the leg's edge column is the angle's outer one
    els = [box("flat", span, (6, 10), across(0, 1), {
               front: long(front, 0, 4), back: long(back, 0, 4), "up": long("up", *((4, 5) if rising else (5, 4))),
               "down": long("down", 8, 9), far_end: dict(cut)}),
           box("leg", span, (9, 10), across(1, 3), {
               front: long(front, 0, 1), "up": long("up", *((5, 7) if rising else (7, 5))), "down": long("down", 10, 12),
               far_end: {"texture": "#bar", "uv": [12, 2, 14, 3]}})]
    if bolted:
        for at in BRACE_BOLTS:
            bolt = along(BRACE_HALF - at - 0.5, BRACE_HALF - at + 0.5)
            for name, z in (("bolt head", across(1, 1.5)), ("nut", across(-1.5, -1))):
                els.append(box(name, bolt, (7.25, 8.25), z, brace_bolt()))
    return els


def brace_bolt():
    """A bolt head's faces, a pixel of the cut steel's bright."""
    return {d: {"texture": "#bar", "uv": [13, 5, 14, 6]} for d in ("north", "south", "east", "west", "up", "down")}


def brace_span(hi, near, far):
    """The span {@code near}..{@code far} in from the block's low side, or from its high side."""
    return (16 - far, 16 - near) if hi else (near, far)


def brace_gusset(a_hi, b_hi):
    """A gusset plate at one corner: its far corner cut off across the bar, as they are cut."""
    els = []
    for near, far, reach in BRACE_GUSSET:
        (x0, x1), (y0, y1) = brace_span(a_hi, 0, reach), brace_span(b_hi, near, far)
        first, last = near == 0, far == BRACE_GUSSET[-1][1]
        inner, outer = ("west", "east") if a_hi else ("east", "west")
        faces = {d: {"texture": "#plate", "uv": [x0, 16 - y1, x1, 16 - y0]} for d in ("south", "north")}
        faces |= {d: {"texture": "#plate", "uv": [15, 16 - y1, 16, 16 - y0]} for d in (inner, outer)}
        for d, shown in ((("up", True), ("down", first)) if not b_hi else (("down", True), ("up", first))):
            if shown:
                faces[d] = {"texture": "#plate", "uv": [x0, 15, x1, 16]}
        els.append({"from": [x0, y0, 7.5], "to": [x1, y1, 8.5], "name": "gusset", "faces": faces})
    return els


def brace_web(along_a, a_hi, b_hi):
    """The gusset carried on through a side to an H-beam's web, between its flanges: seven pixels into the beam's block."""
    out = (16, 23) if (a_hi if along_a else b_hi) else (-7, 0)
    wide = brace_span(b_hi if along_a else a_hi, 0.5, 5)
    x, y = (out, wide) if along_a else (wide, out)
    long, short = 7, 4.5
    flat = [0, 0, long, short] if along_a else [0, 0, short, long]
    edges = ("up", "down") if along_a else ("east", "west")
    return [{"from": [x[0], y[0], 7.5], "to": [x[1], y[1], 8.5], "name": "gusset to the web", "faces": {
        **{d: {"texture": "#plate", "uv": flat} for d in ("south", "north")},
        **{d: {"texture": "#plate", "uv": [0, 15, long, 16] if along_a else [15, 0, 16, long]} for d in edges}}}]


def brace_heart():
    """Where an X's bars pass: a packing plate between them, the gusset's thickness, and a bolt through all three."""
    turn = {"origin": [8, 8, 8], "axis": "z", "angle": 45}
    sides = {d: {"texture": "#plate", "uv": [15, 6, 16, 9]} for d in ("east", "west")} | {
        d: {"texture": "#plate", "uv": [6, 15, 9, 16]} for d in ("up", "down")}
    return [{"from": [6.5, 6.5, 7.5], "to": [9.5, 9.5, 8.5], "rotation": turn, "name": "packing", "faces": sides},
            {"from": [7.5, 7.25, 9.5], "to": [8.5, 8.25, 10], "rotation": turn, "name": "bolt head", "faces": brace_bolt()},
            {"from": [7.5, 7.25, 6], "to": [8.5, 8.25, 6.5], "rotation": {**turn, "angle": -45}, "name": "nut", "faces": brace_bolt()}]


# SteelBraceBlock.NORMAL: how the model is turned to it. Laid flat (x 90) the model's up goes north, the low side of z:
# its rising bar is the block's falling one, its low b side the block's high one
BRACE_PLANES = (("z", {}, False), ("x", {"y": 90}, False), ("y", {"x": 90}, True))


def steel_brace(g):
    """
    The Steel Brace, a multipart of its four corners' halves: where neither side at a corner holds it ({@code none}) the
    bar runs on to the corner; where either does, it stops on a gusset, which an H-beam's open side takes on to its web.
    Its item a flat picture of it, as a ladder's is.
    """
    textures = {"bar": f"{NS}:block/steel_brace", "plate": f"{NS}:block/steel_brace_plate", "particle": f"{NS}:block/steel_brace"}

    def model(name, els):
        g.block_model(f"steel_brace_{name}", {"parent": "minecraft:block/block", "textures": textures, "elements": els})

    parts = []
    model("heart", brace_heart())
    for a_hi in (False, True):
        for b_hi in (False, True):
            name = f"{'hi' if a_hi else 'lo'}_{'hi' if b_hi else 'lo'}"
            rising = a_hi == b_hi
            model(f"run_{name}", brace_half(rising, a_hi, False))
            model(f"bolted_{name}", brace_half(rising, a_hi, True) + brace_gusset(a_hi, b_hi))
            model(f"web_a_{name}", brace_web(True, a_hi, b_hi))
            model(f"web_b_{name}", brace_web(False, a_hi, b_hi))
    for normal, turn, flat in BRACE_PLANES:
        parts.append({"when": {"normal": normal, "slope": "cross"}, "apply": {"model": f"{NS}:block/steel_brace_heart", **turn}})
        for a_hi in (False, True):
            for b_hi in (False, True):
                name = f"{'hi' if a_hi else 'lo'}_{'hi' if b_hi else 'lo'}"
                there = b_hi != flat  # the block's b side this corner of the model stands at
                a, b = "a_hi" if a_hi else "a_lo", "b_hi" if there else "b_lo"
                has = {"normal": normal, "slope": ("rising" if a_hi == there else "falling") + "|cross"}
                parts += [{"when": when, "apply": {"model": f"{NS}:block/steel_brace_{part}_{name}", **turn}} for part, when in (
                    ("run", {**has, a: "none", b: "none"}),
                    ("bolted", {"OR": [{**has, a: "flush|web"}, {**has, b: "flush|web"}]}),
                    ("web_a", {**has, a: "web"}),
                    ("web_b", {**has, b: "web"}))]
    g.blockstate("steel_brace", {"multipart": parts})
    g.flat_item("steel_brace")


def main(g):
    steel_stairs(g)
    steel_ladder(g)
    steel_brace(g)
    print("steel stairs, ladder and brace models written")

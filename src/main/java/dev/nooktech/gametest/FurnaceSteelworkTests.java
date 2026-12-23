package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.registry.TecBlocks;
import dev.nooktech.steel.BrickFurnaceBlock;
import dev.nooktech.steel.BrickStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The brick furnaces' steelwork (client/BrickFurnaceRenderer): what the client draws it by, tested where a server can -
 * the controller showing the furnace built (the steelwork is drawn only then), the box it is drawn while any of it is
 * in view, and the flue its smoke goes up from, for a furnace facing each way; and from its models, what a player sees
 * of it: the Blast Furnace's charge up in its throat, and the two furnaces' items told apart by their tops.
 */
final class FurnaceSteelworkTests {
    static void register() {
        test("structure_a_built_coke_oven_is_drawn_dressed_in_steel", 100, helper -> dressed(helper, BrickStructure.COKE_OVEN, TecBlocks.COKE_OVEN.get()));
        test("structure_a_built_blast_furnace_is_drawn_dressed_in_steel", 100,
                helper -> dressed(helper, BrickStructure.BLAST_FURNACE, TecBlocks.BLAST_FURNACE.get()));
        test("structure_a_blast_furnaces_charge_fills_its_throat_in_view", FurnaceSteelworkTests::throat);
        test("structure_the_brick_furnaces_items_show_their_roofs", FurnaceSteelworkTests::itemTops);
        test("structure_a_shut_tap_hole_is_a_lump_of_clay_not_an_eye", FurnaceSteelworkTests::tapPlug);
        test("structure_a_blast_furnaces_front_keeps_its_middle_clear", FurnaceSteelworkTests::frontClear);
        test("structure_a_coke_ovens_lid_bail_is_a_model_of_its_own", FurnaceSteelworkTests::lidApart);
        test("structure_a_coke_ovens_back_has_a_door_and_its_gooseneck_a_blind_flange", FurnaceSteelworkTests::ovenBack);
        test("structure_a_furnaces_steelwork_is_left_out_only_where_a_whole_face_has_no_room", 100, FurnaceSteelworkTests::room);
        test("structure_a_blast_furnaces_tuyere_sights_glow_on_the_course_left_out_with_them", FurnaceSteelworkTests::glowCourse);
        test("structure_a_coke_ovens_steelwork_shares_no_plane_with_a_pipes_fittings", FurnaceSteelworkTests::pipesClear);
    }

    /**
     * The steelwork on a face is left out only where it has no room along the face's whole width (BrickStructure#room, the
     * renderer's question): one block before the middle of a Coke Oven's door, or two of the three, leave it drawn - its
     * buckstays stand at the door's sides, and hidden with it they floated - three in a row hide it; loose Nether Bricks
     * are a wall like any other; a second built oven beside it is a furnace there at every course, its corners left out
     * too, and the first one to the second.
     */
    static void room(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(4, 1, 1);
        SteelTests.build(helper, BrickStructure.COKE_OVEN, a, TecBlocks.COKE_OVEN.get());
        SteelTests.build(helper, BrickStructure.COKE_OVEN, b, TecBlocks.COKE_OVEN.get());
        // out from the first's front (z 0, x 0..2): only before its middle at the door's course, all along the next, two of
        // three at the top
        helper.setBlock(new BlockPos(1, 1, 0), Blocks.STONE);
        for (int x = 0; x <= 2; x++) {
            helper.setBlock(new BlockPos(x, 2, 0), Blocks.STONE);
        }
        helper.setBlock(new BlockPos(0, 3, 0), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 3, 0), Blocks.STONE);
        // out from its back (z 4): loose Nether Bricks all along the door's course
        for (int x = 0; x <= 2; x++) {
            helper.setBlock(new BlockPos(x, 1, 4), Blocks.NETHER_BRICKS);
        }
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(a).getValue(BrickFurnaceBlock.FORMED) && helper.getBlockState(b).getValue(BrickFurnaceBlock.FORMED),
                    "both built");
            BlockPos first = helper.absolutePos(a);
            BlockPos second = helper.absolutePos(b);
            BrickStructure.Room room = roomAt(helper, first, Direction.NORTH, 0);
            check(helper, room == BrickStructure.Room.OPEN, "a block before the door's middle alone leaves its steelwork drawn: " + room);
            room = roomAt(helper, first, Direction.NORTH, 1);
            check(helper, room == BrickStructure.Room.WALLED, "blocks all along a course hide it: " + room);
            room = roomAt(helper, first, Direction.NORTH, 2);
            check(helper, room == BrickStructure.Room.OPEN, "two of three leave it drawn: " + room);
            room = roomAt(helper, first, Direction.SOUTH, 0);
            check(helper, room == BrickStructure.Room.WALLED, "loose Nether Bricks are a wall, no furnace: " + room);
            room = roomAt(helper, first, Direction.SOUTH, 1);
            check(helper, room == BrickStructure.Room.OPEN, "open air over them: " + room);
            for (int course = 0; course < BrickStructure.COKE_OVEN.height; course++) {
                room = roomAt(helper, first, Direction.EAST, course);
                check(helper, room == BrickStructure.Room.FURNACE, "the second oven beside the first at course " + course + ": " + room);
                room = roomAt(helper, second, Direction.WEST, course);
                check(helper, room == BrickStructure.Room.FURNACE, "and the first beside the second at course " + course + ": " + room);
            }
            room = roomAt(helper, second, Direction.EAST, 0);
            check(helper, room == BrickStructure.Room.OPEN, "the second's far side open: " + room);
        });
    }

    /** The room on the face toward {@code face} at course {@code course} of a furnace facing north, its controller at {@code at}. */
    private static BrickStructure.Room roomAt(GameTestHelper helper, BlockPos at, Direction face, int course) {
        return BrickStructure.room(helper.getLevel(), at, Direction.NORTH, face, course);
    }

    /**
     * What glows on a furnace's face - the Blast Furnace's tuyeres' sights - stands on the face's bottom course, not at a
     * corner: the renderer leaves it out with that course's steelwork (BrickFurnaceRenderer.GLOW_COURSE), so a sight is
     * never lit where its stock is not drawn.
     */
    static void glowCourse(GameTestHelper helper) {
        for (String side : List.of("front", "back", "left", "right")) {
            List<JsonObject> sights = placed("blast_furnace_glow_" + side);
            check(helper, !sights.isEmpty(), "the " + side + "'s tuyeres' sights glow");
            for (JsonObject el : sights) {
                double[] f = SteelTests.xyz(el, "from");
                double[] t = SteelTests.xyz(el, "to");
                check(helper, f[1] >= 0 && t[1] <= 16, "the " + side + "'s sight on the bottom course: " + f[1] + ".." + t[1]);
                // along the face: x across the front and back, z along the sides; a corner's steelwork is the outer 4 pixels
                int along = side.equals("front") || side.equals("back") ? 0 : 2;
                double middle = (f[along] + t[along]) / 2;
                check(helper, middle >= 4 && middle <= 44, "the " + side + "'s sight on the face, not at a corner: " + middle);
            }
        }
        helper.succeed();
    }

    /**
     * The Blast Furnace's front keeps its fittings off the tap hole's column (16..32 across): its tuyeres out by its
     * corners, the bustle main's flange off its middle. Two tuyeres' sights over a flange in the middle over the hole read
     * as a face. Its other faces keep their tuyeres a quarter in from their corners.
     */
    static void frontClear(GameTestHelper helper) {
        int tuyeres = 0;
        for (int course = 0; course < BrickStructure.BLAST_FURNACE.height; course++) {
            for (JsonObject el : placed("blast_furnace_front_" + course)) {
                String name = el.get("name").getAsString();
                if (name.startsWith("tuyere") || name.equals("bustle flange")) {
                    double[] f = SteelTests.xyz(el, "from");
                    double[] t = SteelTests.xyz(el, "to");
                    check(helper, t[0] <= 14 || f[0] >= 34, "the front's " + name + " clear of the tap hole's column: " + f[0] + ".." + t[0]);
                    tuyeres += name.equals("tuyere stock") ? 1 : 0;
                }
            }
        }
        check(helper, tuyeres == 2, "two tuyeres on the front: " + tuyeres);
        boolean quarter = false;
        for (int course = 0; course < BrickStructure.BLAST_FURNACE.height; course++) {
            for (JsonObject el : placed("blast_furnace_back_" + course)) {
                quarter |= el.get("name").getAsString().equals("tuyere stock") && SteelTests.xyz(el, "from")[0] == 10.5;
            }
        }
        check(helper, quarter, "the back's tuyeres a quarter in from its corners");
        helper.succeed();
    }

    /**
     * The Coke Oven's charging lid stays on the roof, but its boss and bail, standing up into the block over the roof's
     * middle, are a model of their own - left out under a block set there (a hopper charging it swallowed them).
     */
    static void lidApart(GameTestHelper helper) {
        Set<String> top = new HashSet<>();
        placed("coke_oven_top").forEach(el -> top.add(el.get("name").getAsString()));
        Set<String> lid = new HashSet<>();
        placed("coke_oven_top_lid").forEach(el -> lid.add(el.get("name").getAsString()));
        check(helper, top.contains("charging lid") && !top.contains("bail") && !top.contains("lid boss"), "the roof keeps the lid's plate only: " + top);
        check(helper, lid.equals(Set.of("lid boss", "bail")), "the boss and bail apart: " + lid);
        for (JsonObject el : placed("coke_oven_top_lid")) {
            check(helper, SteelTests.xyz(el, "from")[1] >= 48, "standing up off the roof: " + el.get("name"));
        }
        helper.succeed();
    }

    /** The throat's opening (the funnel's foot), x and z, in the structure's pixels; and the charge's top (gen_models_furnace). */
    private static final double THROAT_FROM = 18, THROAT_TO = 30, CHARGE_TOP = 60;

    /**
     * The charge fills the throat's opening wall to wall four pixels under its brass ring, and burning, its fire lies on
     * it at full light: so a running furnace shows fire from its roof at a catwalk's angle, not an empty dark well (the
     * charge six across, nine pixels down under two steps of the funnel, was hidden). No step of the funnel under it.
     */
    static void throat(GameTestHelper helper) {
        boolean charge = false;
        for (JsonObject el : placed("blast_furnace_top")) {
            double[] f = SteelTests.xyz(el, "from");
            double[] t = SteelTests.xyz(el, "to");
            String name = el.get("name").getAsString();
            if (name.equals("charge")) {
                charge = t[1] == CHARGE_TOP && f[0] == THROAT_FROM && t[0] == THROAT_TO && f[2] == THROAT_FROM && t[2] == THROAT_TO
                        && el.getAsJsonObject("faces").has("up");
            }
            if (name.equals("throat funnel")) {
                check(helper, f[1] >= CHARGE_TOP, "no step of the funnel under the charge: " + f[1]);
            }
        }
        check(helper, charge, "the charge's top fills the throat's opening at its foot");
        boolean burning = false;
        for (JsonObject el : placed("blast_furnace_glow_top")) {
            double[] f = SteelTests.xyz(el, "from");
            double[] t = SteelTests.xyz(el, "to");
            burning |= el.get("name").getAsString().equals("charge burning") && f[1] >= CHARGE_TOP && t[1] - CHARGE_TOP < 0.1
                    && f[0] == THROAT_FROM && t[0] == THROAT_TO && f[2] == THROAT_FROM && t[2] == THROAT_TO;
        }
        check(helper, burning, "burning, its fire lies on the whole charge");
        helper.succeed();
    }

    /**
     * The Coke Oven's and the Blast Furnace's items, the same brick cube, are told apart by their tops, which the
     * inventory lights fully (it shades the fronts): the top drawn in the face's own plane over the whole of it, every
     * part inside the block (its outline unchanged) - the Blast Furnace's throat ring in brass round its charge, the Coke
     * Oven's charging lid in its glowing seam. The Blast Furnace's charge its own patch of rubble with a light lump
     * across every row and column inside it - no line of gaps and coke through it (a dark row and column through it read
     * as a cross or a four-pane window).
     */
    static void itemTops(GameTestHelper helper) {
        for (String name : List.of("blast_furnace", "coke_oven")) {
            JsonObject item = SteelTests.model("block/" + name + "_item");
            double area = 0;
            Set<String> middle = new HashSet<>();
            for (JsonElement e : item.getAsJsonArray("elements")) {
                JsonObject el = e.getAsJsonObject();
                double[] f = SteelTests.xyz(el, "from");
                double[] t = SteelTests.xyz(el, "to");
                for (int i = 0; i < 3; i++) {
                    check(helper, f[i] >= 0 && t[i] <= 16, name + ": its item inside its block: " + el.get("name"));
                }
                JsonObject up = el.getAsJsonObject("faces").getAsJsonObject("up");
                if (up == null) {
                    continue;
                }
                check(helper, f[1] == 16 && t[1] == 16, name + ": its top in the top face's plane: " + el.get("name"));
                area += (t[0] - f[0]) * (t[2] - f[2]);
                String texture = SteelTests.texture(item, up);
                if (!texture.equals("minecraft:block/nether_bricks")) {
                    middle.add(texture);
                }
                if (el.get("name").getAsString().equals("charge")) {
                    var uv = up.getAsJsonArray("uv");
                    java.awt.image.BufferedImage charge = SteelTests.image("/assets/" + texture.replace(":", "/textures/") + ".png");
                    int u0 = uv.get(0).getAsInt(), v0 = uv.get(1).getAsInt(), w = uv.get(2).getAsInt() - u0, h = uv.get(3).getAsInt() - v0;
                    for (int i = 1; i < w - 1; i++) {
                        int gaps = 0;
                        for (int j = 0; j < h; j++) {
                            gaps += SteelTests.luma(charge.getRGB(u0 + i, v0 + j)) <= 900 ? 1 : 0;
                        }
                        check(helper, gaps < h, name + ": no column of its charge all gaps and coke: " + (u0 + i));
                    }
                    for (int j = 1; j < h - 1; j++) {
                        int gaps = 0;
                        for (int i = 0; i < w; i++) {
                            gaps += SteelTests.luma(charge.getRGB(u0 + i, v0 + j)) <= 900 ? 1 : 0;
                        }
                        check(helper, gaps < w, name + ": no row of its charge all gaps and coke: " + (v0 + j));
                    }
                }
            }
            check(helper, Math.abs(area - 256) < 1.0E-6, name + ": its top covers the face once over: " + area);
            Set<String> wanted = name.equals("blast_furnace")
                    ? Set.of("nookworks:block/brass_fitting", "nooktech:block/furnace_charge_item")
                    : Set.of("nooktech:block/furnace_glow", "nooktech:block/furnace_parts");
            check(helper, middle.equals(wanted), name + ": its top's middle " + middle);
        }
        helper.succeed();
    }

    /**
     * A Blast Furnace built and idle shows its tap hole stopped with a lump of clay, not an eye (its shut front: the plug
     * inside the firebrick ring round the hole's middle, 7.5, 6.5 - the round bore out to 2.95, the ring out to 4.4, as
     * gen_tec_steel.py's TAP_BORE and TAP_BRICK draw them): no dark bore in the plug (rings lit evenly round a dark pupil
     * read as an eye, or a porthole), its light falling unevenly from its upper left to its lower right, and its clay
     * squeezed out over the ring's lower right, toward the runner - the ring's upper left firebrick still.
     */
    static void tapPlug(GameTestHelper helper) {
        java.awt.image.BufferedImage shut = SteelTests.image("/assets/nooktech/textures/block/blast_furnace_front.png");
        check(helper, shut != null, "the shut front is there");
        int darkest = Integer.MAX_VALUE;
        double upLeft = 0, downRight = 0;
        int nUpLeft = 0, nDownRight = 0, smeared = 0, ringUpLeftClay = 0;
        for (int y = 1; y < 13; y++) {
            for (int x = 1; x < 13; x++) {
                double d = Math.hypot(x - 7.5, y - 6.5);
                int c = shut.getRGB(x, y);
                int lean = (int) Math.signum((x - 7.5) + (y - 6.5));
                boolean clay = ((c >> 8) & 0xFF) * 10 >= ((c >> 16) & 0xFF) * 7 && ((c >> 16) & 0xFF) > 100;
                if (d < 2.95) {
                    darkest = Math.min(darkest, SteelTests.luma(c));
                    if (lean < 0) {
                        upLeft += SteelTests.luma(c);
                        nUpLeft++;
                    } else if (lean > 0) {
                        downRight += SteelTests.luma(c);
                        nDownRight++;
                    }
                } else if (d < 4.4) {
                    smeared += clay && x + y > 15 ? 1 : 0;
                    ringUpLeftClay += clay && x + y < 13 ? 1 : 0;
                }
            }
        }
        check(helper, darkest >= 1000, "no dark bore in the clay plug: its darkest " + darkest);
        check(helper, upLeft / nUpLeft > downRight / nDownRight + 100, "lit at its upper left, shaded to its lower right: "
                + (int) (upLeft / nUpLeft) + " over " + (int) (downRight / nDownRight));
        check(helper, smeared > 0 && ringUpLeftClay == 0, "clay squeezed over the ring toward the runner only: " + smeared + ", " + ringUpLeftClay);
        helper.succeed();
    }

    /**
     * The Coke Oven's back is no bare wall of brick: a cast door on its bottom course between the back buckstays (12..16
     * and 32..36), a pixel clear of each, its face the door sheet's plain cast plate - no glass, nothing glowing - under a lintel
     * as the front's; and the gooseneck's flange over the back edge is blind, a boss on its underside where an open bore
     * showed the sky through the pipe. The door sheet: a cast plate, two latch bars ending in dark steel hooks as the
     * front door's latch bar does (brass keepers at the ends of two bands read as a strongbox's).
     */
    static void ovenBack(GameTestHelper helper) {
        JsonObject door = null;
        for (JsonObject el : placed("coke_oven_back_0")) {
            if (el.get("name").getAsString().equals("pusher door")) {
                door = el;
            }
        }
        check(helper, door != null, "a door on the back's bottom course");
        double[] f = SteelTests.xyz(door, "from");
        double[] t = SteelTests.xyz(door, "to");
        check(helper, f[0] == 17 && t[0] == 31 && f[1] == 1 && t[1] == 15 && f[2] == -1 && t[2] == 0,
                "a pixel clear of the buckstays, a pixel proud of the brick: " + f[0] + ".." + t[0]);
        JsonObject face = door.getAsJsonObject("faces").getAsJsonObject("north");
        JsonObject model = SteelTests.model("block/furnace_dressing/coke_oven_back_0");
        check(helper, SteelTests.texture(model, face).equals("nooktech:block/furnace_pusher_door")
                && face.getAsJsonArray("uv").toString().equals("[1,1,15,15]"), "its face the door sheet's plate: " + face);
        check(helper, !door.getAsJsonObject("faces").has("south"), "nothing drawn against the brick");
        boolean lintel = false;
        for (JsonObject el : placed("coke_oven_back_1")) {
            lintel |= el.get("name").getAsString().equals("lintel") && SteelTests.xyz(el, "from")[1] == 16 && SteelTests.xyz(el, "to")[2] == 0;
        }
        check(helper, lintel, "a lintel over it, as over the front door");
        int blind = 0;
        for (String key : List.of("back_1", "back_2", "top")) {
            JsonObject m = SteelTests.model("block/furnace_dressing/coke_oven_" + key);
            for (JsonElement e : m.getAsJsonArray("elements")) {
                JsonObject el = e.getAsJsonObject();
                if (el.get("name").getAsString().equals("gooseneck flange") && el.getAsJsonObject("faces").has("down")) {
                    JsonObject down = el.getAsJsonObject("faces").getAsJsonObject("down");
                    check(helper, SteelTests.texture(m, down).equals("nooktech:block/furnace_parts")
                            && down.getAsJsonArray("uv").get(0).getAsDouble() >= 10 && down.getAsJsonArray("uv").get(1).getAsDouble() >= 6,
                            "the gooseneck's flange blind, the lid's boss under it, no bore: " + down);
                    blind++;
                }
            }
        }
        check(helper, blind > 0, "the gooseneck's flange found");
        java.awt.image.BufferedImage sheet = SteelTests.image("/assets/nooktech/textures/block/furnace_pusher_door.png");
        check(helper, sheet != null, "the door sheet is there");
        for (int y : new int[] {4, 10}) {
            int keeper = sheet.getRGB(1, y);
            int bar = sheet.getRGB(7, y);
            check(helper, Math.abs(((keeper >> 16) & 0xFF) - (keeper & 0xFF)) <= 16 && SteelTests.luma(keeper) < SteelTests.luma(bar),
                    "a dark steel hook, no brass, at row " + y + ": " + Integer.toHexString(keeper));
            check(helper, SteelTests.luma(bar) > SteelTests.luma(sheet.getRGB(7, y - 1)), "a latch bar lit along row " + y);
        }
        for (int y = 2; y <= 13; y++) {
            for (int x = 3; x <= 12; x++) {
                int c = sheet.getRGB(x, y);
                int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
                check(helper, Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 8,
                        "a plain cast plate, no glass nor glow, at " + x + "," + y + ": " + Integer.toHexString(c));
            }
        }
        helper.succeed();
    }

    /** A steelwork model's elements, each moved back by the model's own transform into the structure's pixels. */
    private static List<JsonObject> placed(String model) {
        JsonObject m = SteelTests.model("block/furnace_dressing/" + model);
        var shift = m.getAsJsonObject("transform").getAsJsonArray("translation");
        List<JsonObject> out = new java.util.ArrayList<>();
        for (JsonElement e : m.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject().deepCopy();
            for (String key : List.of("from", "to")) {
                var a = el.getAsJsonArray(key);
                var moved = new com.google.gson.JsonArray();
                for (int i = 0; i < 3; i++) {
                    moved.add(a.get(i).getAsDouble() + shift.get(i).getAsDouble() * 16);
                }
                el.add(key, moved);
            }
            out.add(el);
        }
        return out;
    }

    private static final BlockPos FRONT = new BlockPos(3, 1, 1);

    /**
     * Built, the controller shows it (the renderer draws the steelwork only then); its box holds every brick, its hollow and
     * its flue, and the flue stands over its roof, inside its walls, whichever way it faces - the steelwork's pixels turned
     * with it as the renderer turns them.
     */
    static void dressed(GameTestHelper helper, BrickStructure structure, Block controller) {
        SteelTests.build(helper, structure, FRONT, controller);
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(FRONT).getValue(BrickFurnaceBlock.FORMED), "shown built");
            BlockPos at = helper.absolutePos(FRONT);
            for (Direction front : Direction.Plane.HORIZONTAL) {
                AABB box = structure.bounds(at, front);
                for (BlockPos brick : structure.bricks(at, front)) {
                    check(helper, box.contains(Vec3.atCenterOf(brick)), front + ": its box holds the brick at " + brick);
                }
                for (BlockPos hollow : structure.inside(at, front)) {
                    check(helper, box.contains(Vec3.atCenterOf(hollow)), front + ": its box holds its hollow at " + hollow);
                }
                check(helper, box.getYsize() < structure.height + 2 && box.getXsize() < 4 && box.getZsize() < 4,
                        front + ": its box no bigger than it and its steelwork: " + box);
                Vec3 flue = structure.flue(at, front);
                check(helper, box.contains(flue), front + ": its box holds its flue " + flue);
                check(helper, flue.y >= at.getY() + structure.height, front + ": its flue over its roof " + flue);
                AABB walls = AABB.encapsulatingFullBlocks(BrickStructure.at(at, front, -1, 0, 0), BrickStructure.at(at, front, 1, 0, 2));
                check(helper, flue.x > walls.minX && flue.x < walls.maxX && flue.z > walls.minZ && flue.z < walls.maxZ,
                        front + ": its flue inside its walls " + flue);
                // the point the steelwork's middle is drawn at is the middle of its hollow, whichever way it faces
                Vec3 middle = BrickStructure.point(at, front, 24, 8, 24);
                check(helper, middle.distanceTo(Vec3.atCenterOf(BrickStructure.at(at, front, 0, 0, 1))) < 1.0E-6,
                        front + ": its middle where its hollow is " + middle);
            }
        });
    }

    /** A model's faces by where they look, as {@link #sharedPlanes} asks them: an axis' low side, then its high one. */
    private static final String[] LOOKS = {"west", "east", "down", "up", "north", "south"};

    /**
     * A pipe joins any brick of a built Coke Oven (each draws its tar): its arm ends in a collar two pixels deep against
     * the brick and, set to pull, in a wider fitting as deep. No part of the oven's steelwork has a face lying in the plane
     * of one of theirs and looking the same way where the two overlap - drawn so, the two flickered (the user, 2026-12-22,
     * with a picture of a pipe set to pull beside a buckstay, which stood two pixels proud). The pipe's shapes are read
     * from Nookworks' own models, set against every brick of every side and of the roof; the lid's boss and bail are not
     * asked, being left out under a block on the roof's middle. A Coke Pusher on a side is asked with it: its beam and
     * braces reach over the bricks either side of it and below.
     */
    static void pipesClear(GameTestHelper helper) {
        List<JsonObject> fittings = new java.util.ArrayList<>();
        for (String name : List.of("copper_pipe_side", "copper_pipe_pull")) {
            List<JsonObject> elements = nookworksElements(name);
            check(helper, !elements.isEmpty(), "Nookworks' " + name + " has its shapes");
            fittings.addAll(elements);
        }
        List<String> models = new java.util.ArrayList<>(List.of("top", "glow_top", "glow_front", "glow_back", "glow_left", "glow_right"));
        for (String side : List.of("front", "back", "left", "right", "front_left", "front_right", "back_left", "back_right")) {
            for (int course = 0; course < BrickStructure.COKE_OVEN.height; course++) {
                for (String tag : List.of("", "_stay", "_doorway", "_door", "_opening")) {
                    models.add(side + "_" + course + tag);
                }
            }
        }
        int parts = 0;
        List<String> shared = new java.util.ArrayList<>();
        for (String model : models) {
            JsonObject there = SteelTests.model("block/furnace_dressing/coke_oven_" + model);
            if (there == null || !there.has("transform")) {
                continue; // no such model, or nothing in it
            }
            for (JsonObject part : placed("coke_oven_" + model)) {
                parts++;
                for (String face : List.of("front", "back", "left", "right", "top")) {
                    for (int a = 0; a < 48; a += 16) {
                        for (int b = 0; b < 48; b += 16) {
                            against(shared, model, part, face, a, b, fittings);
                        }
                    }
                }
            }
        }
        check(helper, parts > 40, "the oven's steelwork read: " + parts + " parts");
        // the Coke Pusher: out from the middle of a side at the chamber's course, so a pipe stands on any brick but that one
        int pusher = 0;
        for (JsonElement element : SteelTests.model("block/coke_pusher").getAsJsonArray("elements")) {
            JsonObject part = onASide(element.getAsJsonObject());
            pusher++;
            for (int a = 0; a < 48; a += 16) {
                for (int b = 0; b < 48; b += 16) {
                    if (a != 16 || b != 16) {
                        against(shared, "the Coke Pusher", part, "front", a, b, fittings);
                    }
                }
            }
        }
        check(helper, pusher > 10, "the Coke Pusher read: " + pusher + " parts");
        check(helper, shared.isEmpty(), shared.size() + " faces share a plane with a pipe's, the first: " + (shared.isEmpty() ? "" : shared.get(0)));
        helper.succeed();
    }

    private static void against(List<String> shared, String whose, JsonObject part, String face, int a, int b, List<JsonObject> fittings) {
        for (JsonObject fitting : fittings) {
            String look = sharedPlanes(part, face, a, b, fitting);
            if (look != null) {
                shared.add(whose + "'s " + named(part) + " and a pipe's " + named(fitting) + " on the " + face + " at " + a + ", " + b + " looking " + look);
            }
        }
    }

    /**
     * A part of the Coke Pusher's model - drawn facing south, the oven's brick at its z 16 - as it stands out from the
     * middle of a side at the chamber's course, in the pixels {@link #sharedPlanes} reads a front in: across the side,
     * up it, and out from the brick past 48. Turned half round, so its north is that frame's south and its east its west.
     */
    private static JsonObject onASide(JsonObject element) {
        double[] f = SteelTests.xyz(element, "from");
        double[] t = SteelTests.xyz(element, "to");
        JsonObject out = new JsonObject();
        out.addProperty("name", named(element));
        com.google.gson.JsonArray from = new com.google.gson.JsonArray();
        com.google.gson.JsonArray to = new com.google.gson.JsonArray();
        for (double v : new double[] {32 - t[0], 16 + f[1], 64 - t[2]}) {
            from.add(v);
        }
        for (double v : new double[] {32 - f[0], 16 + t[1], 64 - f[2]}) {
            to.add(v);
        }
        out.add("from", from);
        out.add("to", to);
        JsonObject faces = new JsonObject();
        java.util.Map<String, String> turned = java.util.Map.of("north", "south", "south", "north", "east", "west", "west", "east", "up", "up", "down", "down");
        for (String face : element.getAsJsonObject("faces").keySet()) {
            faces.add(turned.get(face), element.getAsJsonObject("faces").get(face));
        }
        out.add("faces", faces);
        return out;
    }

    private static String named(JsonObject element) {
        return element.has("name") ? element.get("name").getAsString() : "part";
    }

    /** The shapes of Nookworks' block model {@code name}, its own or its parent's. */
    private static List<JsonObject> nookworksElements(String name) {
        List<JsonObject> out = new java.util.ArrayList<>();
        for (int depth = 0; depth < 4 && name != null; depth++) {
            JsonObject model;
            try (java.io.InputStream in = dev.nookworks.registry.ModItems.class.getResourceAsStream("/assets/nookworks/models/block/" + name + ".json")) {
                if (in == null) {
                    return out;
                }
                model = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (java.io.IOException e) {
                return out;
            }
            if (model.has("elements")) {
                model.getAsJsonArray("elements").forEach(e -> out.add(e.getAsJsonObject()));
                return out;
            }
            String parent = model.has("parent") ? model.get("parent").getAsString() : "";
            name = parent.startsWith("nookworks:block/") ? parent.substring("nookworks:block/".length()) : null;
        }
        return out;
    }

    /**
     * Where a face of {@code part} (in the structure's pixels) lies in the plane of a face of {@code fitting} looking the
     * same way, the two overlapping: that way, or null. The fitting is a pipe's, drawn toward the block it joins (its
     * model's north), set against the brick at {@code a} along {@code face} and {@code b} up it (the roof's: across and back).
     */
    private static String sharedPlanes(JsonObject part, String face, int a, int b, JsonObject fitting) {
        double[] f = SteelTests.xyz(fitting, "from");
        double[] t = SteelTests.xyz(fitting, "to");
        double[] from;
        double[] to;
        java.util.Map<String, String> turned; // the fitting's own word for a way, by the way it looks once set there
        switch (face) {
            case "front" -> {
                from = new double[] {a + f[0], b + f[1], 48 + f[2]};
                to = new double[] {a + t[0], b + t[1], 48 + t[2]};
                turned = java.util.Map.of("north", "north", "south", "south", "west", "west", "east", "east", "down", "down", "up", "up");
            }
            case "back" -> {
                from = new double[] {a + f[0], b + f[1], -t[2]};
                to = new double[] {a + t[0], b + t[1], -f[2]};
                turned = java.util.Map.of("north", "south", "south", "north", "west", "west", "east", "east", "down", "down", "up", "up");
            }
            case "left" -> {
                from = new double[] {-t[2], b + f[1], a + f[0]};
                to = new double[] {-f[2], b + t[1], a + t[0]};
                turned = java.util.Map.of("west", "south", "east", "north", "north", "west", "south", "east", "down", "down", "up", "up");
            }
            case "right" -> {
                from = new double[] {48 + f[2], b + f[1], a + f[0]};
                to = new double[] {48 + t[2], b + t[1], a + t[0]};
                turned = java.util.Map.of("east", "south", "west", "north", "north", "west", "south", "east", "down", "down", "up", "up");
            }
            default -> {
                from = new double[] {a + f[0], 48 + f[2], b + f[1]};
                to = new double[] {a + t[0], 48 + t[2], b + t[1]};
                turned = java.util.Map.of("up", "south", "down", "north", "north", "down", "south", "up", "west", "west", "east", "east");
            }
        }
        double[] pf = SteelTests.xyz(part, "from");
        double[] pt = SteelTests.xyz(part, "to");
        for (int look = 0; look < LOOKS.length; look++) {
            int axis = look / 2;
            boolean high = look % 2 == 1;
            if (!part.getAsJsonObject("faces").has(LOOKS[look]) || !fitting.getAsJsonObject("faces").has(turned.get(LOOKS[look]))
                    || Math.abs((high ? pt : pf)[axis] - (high ? to : from)[axis]) > 1.0e-4) {
                continue;
            }
            double area = 1;
            for (int other = 0; other < 3; other++) {
                if (other != axis) {
                    area *= Math.max(0, Math.min(pt[other], to[other]) - Math.max(pf[other], from[other]));
                }
            }
            if (area > 1.0e-6) {
                return LOOKS[look];
            }
        }
        return null;
    }

    private FurnaceSteelworkTests() {}
}

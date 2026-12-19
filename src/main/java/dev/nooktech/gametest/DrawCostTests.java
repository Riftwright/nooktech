package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.joml.Vector3f;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.cart.HandTruck;
import dev.nooktech.client.CokePusherRenderer;
import dev.nooktech.client.EnchanterRenderer;
import dev.nooktech.client.HandTruckRenderer;
import dev.nooktech.client.WireRenderer;
import dev.nooktech.registry.TecItems;
import dev.nooktech.wire.WireSpans;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What a big factory was measured to cost (2026-12-06: the filming world's 339 machines of the add-on and 271 of
 * Nookworks') made cheaper, and what three renderers were found to draw outside the boxes they are culled by:
 * <ul>
 * <li>a pole's wires drawn from each cord's section worked out with its strand, not again each
 * frame (WireRenderer.section): still a square cord a pixel thick round its line, one pair of faces level;</li>
 * <li>which parts an item is of, and what is under it, looked up by the item (TecParts), not by going down every part's
 * list and naming it by its id - the same answers;</li>
 * <li>the Coke Pusher's ram, the Enchanter's turning leaf and a Hand Truck's load within the boxes they are culled by,
 * all the way through their strokes - with the old boxes each went from the view while some of it was still in it.</li>
 * </ul>
 * And what a review of those found (2026-12-06): a cord's faces wound inside out since the first cords, each lit as the
 * face across from it; a Hand Truck's box leaving out its rock when struck, and boxed where it is, not where it is drawn.
 */
final class DrawCostTests {
    private static final float EPSILON = 1.0E-4F;

    static void register() {
        test("a_wire_s_cord_is_worked_out_square_and_level", DrawCostTests::cord);
        test("a_wire_s_cord_is_drawn_each_face_looking_out", DrawCostTests::cordDrawn);
        test("the_parts_lookup_answers_as_the_part_lists_do", DrawCostTests::parts);
        test("the_coke_pusher_s_ram_stays_in_its_box_all_its_stroke", DrawCostTests::pusher);
        test("the_enchanter_s_leaf_stays_in_its_box_all_its_turn", DrawCostTests::enchanter);
        test("a_hand_truck_s_load_stays_in_its_box_tilted_any_way", DrawCostTests::handTruck);
        test("a_hand_truck_s_box_follows_it_where_it_is_drawn", DrawCostTests::handTruckDrawn);
    }

    /**
     * A drooping span's cord: each point's four corners half a pixel out each way from it, across the way the cord runs;
     * each face's normal a unit long, square to the cord and out from it; the side faces level, so it does not twist.
     */
    private static void cord(GameTestHelper helper) {
        Vec3 a = new Vec3(0.5, WireSpans.TIE_Y, 0.5);
        Vec3 b = new Vec3(12.5, WireSpans.TIE_Y - 2, 5.5);
        int steps = 24;
        Vec3[] points = new Vec3[steps + 1];
        int[] lights = new int[steps + 1];
        for (int i = 0; i <= steps; i++) {
            points[i] = WireSpans.at(a, b, (double) i / steps);
            lights[i] = i;
        }
        WireRenderer.Strand strand = WireRenderer.section(points, new long[steps + 1], lights);
        check(helper, strand.points() == steps + 1 && strand.lights()[steps] == steps, "a point and a light for each point");
        float half = 0.5F / 16;
        for (int i = 0; i <= steps; i++) {
            Vec3 along = points[Math.min(steps, i + 1)].subtract(points[Math.max(0, i - 1)]).normalize();
            for (int k = 0; k < 4; k++) {
                int at = (i * 4 + k) * 3;
                Vec3 corner = vec(strand.corners(), at);
                Vec3 out = corner.subtract(points[i]);
                check(helper, Math.abs(out.length() - half * Math.sqrt(2)) < EPSILON, "corner " + k + " of point " + i + " half a pixel out each way: " + out.length());
                check(helper, Math.abs(out.dot(along)) < EPSILON, "corner " + k + " of point " + i + " across the cord");
                Vec3 normal = vec(strand.normals(), at);
                Vec3 edge = vec(strand.corners(), (i * 4 + (k + 1) % 4) * 3).subtract(corner);
                Vec3 middle = corner.add(edge.scale(0.5)).subtract(points[i]);
                check(helper, Math.abs(normal.length() - 1) < EPSILON && Math.abs(normal.dot(along)) < EPSILON && Math.abs(normal.dot(edge)) < EPSILON
                        && normal.dot(middle) > 0, "face " + k + " of point " + i + " looks out, square to the cord");
                if (k % 2 == 1) {
                    check(helper, Math.abs(normal.y) < EPSILON, "the cord's sides level at point " + i + ": " + normal);
                }
            }
        }
        helper.succeed();
    }

    /**
     * A drooping span's cord and one hanging straight down, as drawn: four faces between each two points, each face's
     * corners round anticlockwise seen from outside (the way its normal looks - the entity pipeline lights a face's
     * back as if it looked the other way), its normal the strand's for that face, its texture's column across it and
     * its length along, the light of the point at each end.
     */
    private static void cordDrawn(GameTestHelper helper) {
        Vec3 a = new Vec3(0.5, WireSpans.TIE_Y, 0.5);
        Vec3[][] spans = {new Vec3[25], new Vec3[9]};
        for (int i = 0; i < 25; i++) {
            spans[0][i] = WireSpans.at(a, new Vec3(12.5, WireSpans.TIE_Y - 2, 5.5), i / 24.0);
        }
        for (int i = 0; i < 9; i++) {
            spans[1][i] = a.subtract(0, i / 4.0, 0);
        }
        for (Vec3[] points : spans) {
            int[] lights = new int[points.length];
            for (int i = 0; i < points.length; i++) {
                lights[i] = i * 7;
            }
            WireRenderer.Strand strand = WireRenderer.section(points, new long[points.length], lights);
            List<float[]> drawn = CordDrawn.of(strand);
            check(helper, drawn.size() == (points.length - 1) * 16, "four faces of four corners between each two points: " + drawn.size());
            for (int i = 0; i < points.length - 1; i++) {
                for (int k = 0; k < 4; k++) {
                    String face = "face " + k + " after point " + i + " of a " + (points == spans[0] ? "drooping" : "hanging") + " cord";
                    float[][] q = new float[4][];
                    for (int v = 0; v < 4; v++) {
                        q[v] = drawn.get((i * 4 + k) * 4 + v);
                    }
                    Vec3 normal = vec(strand.normals(), (i * 4 + k) * 3);
                    Vec3 p0 = vec(q[0], 0);
                    Vec3 wound = vec(q[1], 0).subtract(p0).cross(vec(q[2], 0).subtract(p0));
                    Vec3 wound2 = vec(q[2], 0).subtract(p0).cross(vec(q[3], 0).subtract(p0));
                    check(helper, wound.dot(normal) > 0 && wound2.dot(normal) > 0, face + " wound round the way it looks, " + normal + ": " + wound);
                    for (int v = 0; v < 4; v++) {
                        check(helper, vec(q[v], 3).distanceTo(normal) < EPSILON, face + " has its strand's normal at every corner");
                        boolean far = v >= 2;
                        check(helper, q[v][7] == (far ? 1 : 0) && (int) q[v][8] == lights[far ? i + 1 : i], face + "'s corner " + v + " has its end's length and light");
                        check(helper, q[v][6] == ((v == 0 || v == 3) ? (k + 1) / 4.0F : k / 4.0F), face + "'s corner " + v + " on its column of the texture");
                    }
                }
            }
        }
        helper.succeed();
    }

    private static Vec3 vec(float[] values, int at) {
        return new Vec3(values[at], values[at + 1], values[at + 2]);
    }

    /**
     * Every item's parts as the part lists have them, the parts under it and the things of Nookworks' it is made of as
     * the data files have them, and whether its own parts let it be had worked out from those, as before.
     */
    private static void parts(GameTestHelper helper) {
        Map<String, List<List<String>>> under = new java.util.HashMap<>();
        for (Map.Entry<String, JsonElement> entry : DataTests.read("/" + NookTech.MODID + "/part_under.json").entrySet()) {
            List<List<String>> clauses = new ArrayList<>();
            entry.getValue().getAsJsonArray().forEach(clause -> clauses.add(clause.getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList()));
            under.put(entry.getKey(), clauses);
        }
        JsonObject madeOf = DataTests.read("/" + NookTech.MODID + "/made_of.json");
        int ofParts = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            List<String> parts = TecParts.names().stream().filter(part -> TecParts.items(part).contains(item)).toList();
            check(helper, TecParts.partsOf(item).equals(parts), id + " is of " + parts + ", not " + TecParts.partsOf(item));
            List<List<String>> clauses = under.getOrDefault(id, List.of());
            check(helper, TecParts.partsUnder(item).equals(clauses), id + " is under " + clauses + ", not " + TecParts.partsUnder(item));
            List<String> things = madeOf.has(id) ? madeOf.getAsJsonArray(id).asList().stream().map(JsonElement::getAsString).toList() : List.of();
            check(helper, TecParts.madeOf(item).equals(things), id + " is made of " + things + ", not " + TecParts.madeOf(item));
            boolean had = clauses.stream().allMatch(clause -> clause.stream().anyMatch(TecParts::enabled))
                    && (parts.isEmpty() || parts.stream().anyMatch(TecParts::enabled));
            check(helper, TecParts.ownPartsOn(item) == had, id + "'s own parts " + (had ? "let" : "do not let") + " it be had");
            ofParts += parts.isEmpty() ? 0 : 1;
        }
        check(helper, ofParts > 100, "the add-on's items found in their parts: " + ofParts);
        check(helper, TecParts.partsOf(TecItems.GRAPHITE.get()).equals(List.of(TecParts.BATTERIES, TecParts.STEELWORKS, TecParts.MACHINE_UPGRADES)),
                "graphite is of the three parts that use it: " + TecParts.partsOf(TecItems.GRAPHITE.get()));
        check(helper, !TecParts.nookworksNeeds(TecItems.BALE.get()).isEmpty() && TecParts.nookworksNeeds(TecItems.QUARRY.get()).isEmpty(),
                "what needs a part of Nookworks' still says so, and what needs none none");
        helper.succeed();
    }

    /** The ram, all the way in, a block and a half long from behind its block into the oven: in its box any way it faces. */
    private static void pusher(GameTestHelper helper) {
        List<Vector3f[]> ram = elements("block/coke_pusher_ram");
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            AABB box = CokePusherRenderer.box(BlockPos.ZERO, facing);
            boolean out = false;
            for (float in = 0; in <= 1; in += 0.125F) {
                float at = in;
                for (Vector3f corner : drawn(ram, pose -> CokePusherRenderer.ram(pose, facing, at))) {
                    check(helper, holds(box, corner), "the ram " + at + " in, facing " + facing + ", at " + corner + " within " + box);
                    out |= !holds(new AABB(BlockPos.ZERO), corner);
                }
            }
            check(helper, out, "the ram reaches out of its block, facing " + facing);
        }
        helper.succeed();
    }

    /** The leaf turned over, standing up over the book's top on its way: in its box any way the machine faces. */
    private static void enchanter(GameTestHelper helper) {
        List<Vector3f[]> leaf = elements("block/enchanter_leaf");
        AABB box = EnchanterRenderer.box(BlockPos.ZERO);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            float top = 0;
            for (float turn = 0; turn <= 180; turn += 5) {
                float at = turn;
                for (Vector3f corner : drawn(leaf, pose -> EnchanterRenderer.leaf(pose, facing, at))) {
                    check(helper, holds(box, corner), "the leaf " + at + " degrees over, facing " + facing + ", at " + corner + " within " + box);
                    top = Math.max(top, corner.y);
                }
            }
            check(helper, top > 1, "the leaf stands up over the block's top, facing " + facing + ": " + top);
        }
        helper.succeed();
    }

    /**
     * A load a block, two high, two wide or two every way, on a truck turned any way, tilted back or not, rocked either
     * way as hard as a strike rocks it, loaded any way: every corner of its blocks, placed as the truck draws it (the
     * renderer's own posed and onPlate), in its box. A two-high load tilted back reaches 2.38 over the ground - its
     * top's front corner swung up about the axle - where the old box ended at 1.8; a load two every way, rocked, stands
     * out of a box that leaves the rock out.
     */
    private static void handTruck(GameTestHelper helper) {
        float hardest = 0;
        for (float hurt = 0.125F; hurt <= 10; hurt += 0.125F) {
            hardest = Math.max(hardest, Math.abs(HandTruckRenderer.rock(hurt, 40, 1)));
        }
        check(helper, hardest > 15 && hardest < 16.5F, "struck hard, it rocks about 16 degrees: " + hardest);
        int[][] loads = {{0, 0, 0, 0, 0, 0}, {0, 0, 0, 1, 0, 0}, {0, 1, 0, 0, 0, 0}, {0, 1, 0, 1, 0, 1}};
        boolean rockShows = false;
        for (int[] extent : loads) {
            for (float yaw = 0; yaw < 360; yaw += 45) {
                for (float tilt : new float[] {0, HandTruckRenderer.TILT / 2, HandTruckRenderer.TILT}) {
                    for (float turn = 0; turn < 360; turn += 90) {
                        AABB still = HandTruckRenderer.loadBox(yaw, 0, tilt, turn, extent);
                        for (float rock : new float[] {-hardest, 0, hardest}) {
                            AABB box = HandTruckRenderer.loadBox(yaw, rock, tilt, turn, extent);
                            for (Vector3f corner : loadCorners(yaw, rock, tilt, turn, extent)) {
                                check(helper, holds(box, corner), "a load " + java.util.Arrays.toString(extent) + " turned " + yaw + ", rocked " + rock
                                        + ", tilted " + tilt + ", loaded " + turn + ": its corner " + corner + " within " + box);
                                rockShows |= !holds(still, corner);
                            }
                        }
                    }
                }
            }
        }
        check(helper, rockShows, "a load rocked stands out of a box that leaves the rock out");
        float top = 0;
        for (Vector3f corner : loadCorners(0, 0, HandTruckRenderer.TILT, 0, loads[1])) {
            top = Math.max(top, corner.y);
        }
        AABB tall = HandTruckRenderer.loadBox(0, 0, HandTruckRenderer.TILT, 0, loads[1]);
        check(helper, top > 2.37F && top < 2.4F && Math.abs(tall.maxY - (top + 0.25)) < EPSILON,
                "a two-high load tilted back reaches 2.38 over the ground, its box a quarter over that: " + top + ", " + tall.maxY);
        helper.succeed();
    }

    /**
     * A truck catching up a block and a fifth a tick, tilted back and struck hard, empty and loaded: any part of a tick,
     * its culling box holds its own box a block round (its handle) and its load's every corner where they are drawn -
     * from where it was last tick towards where it is - not where it now is (a box round it now left an empty truck's
     * handle out of the view the frame after a fast tick).
     */
    private static void handTruckDrawn(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, Blocks.CHEST.defaultBlockState());
        HandTruck empty = HandTruckTests.truck(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        HandTruck loaded = HandTruckTests.truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        check(helper, loaded.load(helper.getLevel(), helper.absolutePos(at), null) && !loaded.look().isEmpty(), "loaded");
        for (HandTruck truck : List.of(empty, loaded)) {
            String which = truck == empty ? "an empty truck" : "a loaded truck";
            truck.tilt = 1.0F;
            truck.tiltO = 1.0F;
            truck.setHurtTime(8);
            truck.setDamage(40);
            truck.setHurtDir(1);
            Vec3 now = truck.position();
            truck.xo = truck.xOld = now.x - 1.2;
            truck.yo = truck.yOld = now.y;
            truck.zo = truck.zOld = now.z;
            for (float tick = 0; tick <= 1; tick += 0.25F) {
                AABB box = HandTruckRenderer.cullingBox(truck, tick);
                Vec3 drawnAt = new Vec3(Mth.lerp(tick, now.x - 1.2, now.x), now.y, now.z);
                AABB own = truck.getBoundingBox().move(drawnAt.subtract(now)).inflate(1.0, 0.5, 1.0);
                check(helper, box.minX <= own.minX + EPSILON && box.minY <= own.minY + EPSILON && box.minZ <= own.minZ + EPSILON
                        && box.maxX >= own.maxX - EPSILON && box.maxY >= own.maxY - EPSILON && box.maxZ >= own.maxZ - EPSILON,
                        which + ", " + tick + " into the tick: its own box a block round where it is drawn, " + own + ", within " + box);
                if (truck == loaded) {
                    // the corners from where it is drawn, the box moved there too: a test's place, millions out, is past a float's reach
                    AABB around = box.move(drawnAt.scale(-1));
                    float rock = HandTruckRenderer.rock(8 - tick, 40 - tick, 1);
                    for (Vector3f corner : loadCorners(truck.getYRot(), rock, HandTruckRenderer.TILT, truck.loadedFacing().toYRot(), new int[6])) {
                        check(helper, holds(around, corner), which + ", " + tick + " into the tick: its load's corner " + corner + " within " + around
                                + ", from where it is drawn");
                    }
                }
            }
        }
        helper.succeed();
    }

    /** The corners of a load's blocks of {@code extent}, placed as the truck draws them, from its middle at the ground. */
    private static List<Vector3f> loadCorners(float yaw, float rock, float tilt, float turn, int[] extent) {
        PoseStack pose = new PoseStack();
        HandTruckRenderer.posed(pose, yaw, rock, tilt);
        HandTruckRenderer.onPlate(pose, turn, extent);
        List<Vector3f> corners = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            corners.add(pose.last().pose().transformPosition((i & 1) == 0 ? extent[0] : extent[1] + 1, (i & 2) == 0 ? extent[2] : extent[3] + 1,
                    (i & 4) == 0 ? extent[4] : extent[5] + 1, new Vector3f()));
        }
        return corners;
    }

    /** Whether {@code box} holds {@code corner}, give or take a hair. */
    private static boolean holds(AABB box, Vector3f corner) {
        return corner.x >= box.minX - EPSILON && corner.x <= box.maxX + EPSILON && corner.y >= box.minY - EPSILON && corner.y <= box.maxY + EPSILON
                && corner.z >= box.minZ - EPSILON && corner.z <= box.maxZ + EPSILON;
    }

    /** Every element's corners of the add-on's model {@code name}, in blocks, each turned by its element's own rotation. */
    private static List<Vector3f[]> elements(String name) {
        JsonObject model = DataTests.read("/assets/" + NookTech.MODID + "/models/" + name + ".json");
        List<Vector3f[]> elements = new ArrayList<>();
        for (JsonElement e : model.getAsJsonArray("elements")) {
            JsonObject element = e.getAsJsonObject();
            float[] from = floats(element, "from");
            float[] to = floats(element, "to");
            Vector3f[] corners = new Vector3f[8];
            for (int i = 0; i < 8; i++) {
                corners[i] = new Vector3f((i & 1) == 0 ? from[0] : to[0], (i & 2) == 0 ? from[1] : to[1], (i & 4) == 0 ? from[2] : to[2]);
            }
            if (element.has("rotation")) {
                JsonObject rotation = element.getAsJsonObject("rotation");
                float[] origin = floats(rotation, "origin");
                float angle = (float) Math.toRadians(rotation.get("angle").getAsFloat());
                for (Vector3f corner : corners) {
                    corner.sub(origin[0], origin[1], origin[2]);
                    switch (rotation.get("axis").getAsString()) {
                        case "x" -> corner.rotateX(angle);
                        case "y" -> corner.rotateY(angle);
                        default -> corner.rotateZ(angle);
                    }
                    corner.add(origin[0], origin[1], origin[2]);
                }
            }
            for (Vector3f corner : corners) {
                corner.div(16);
            }
            elements.add(corners);
        }
        return elements;
    }

    private static float[] floats(JsonObject object, String key) {
        var array = object.getAsJsonArray(key);
        return new float[] {array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
    }

    /** {@code elements}' corners where {@code placed} sets them, from the block's corner. */
    private static List<Vector3f> drawn(List<Vector3f[]> elements, Consumer<PoseStack> placed) {
        PoseStack pose = new PoseStack();
        placed.accept(pose);
        List<Vector3f> corners = new ArrayList<>();
        for (Vector3f[] element : elements) {
            for (Vector3f corner : element) {
                corners.add(pose.last().pose().transformPosition(corner, new Vector3f()));
            }
        }
        return corners;
    }

    private DrawCostTests() {}
}

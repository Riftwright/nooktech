package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.deco.CatwalkBlock;
import dev.nooktech.deco.SteelLadderBlock;
import dev.nooktech.deco.SteelStairsBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecTabs;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The steel decoration's catwalk under the Wrench, and its Steel Stairs and Steel Ladder (dev.nooktech.deco). */
final class DecoTests {
    static void register() {
        test("a_catwalks_rail_turns_over_under_the_wrench_and_stays_so", DecoTests::catwalkWrench);
        test("steel_stairs_climb_rail_their_open_sides_and_join_catwalks_and_flights", DecoTests::stairs);
        test("steel_stairs_rails_meet_a_catwalks_rail_at_both_ends", DecoTests::stairRails);
        test("a_steel_ladder_climbs_as_a_ladder_and_opens_a_catwalks_rail", DecoTests::ladder);
        test("steel_stairs_and_ladders_are_made_dropped_mined_and_listed_beside_the_catwalk", DecoTests::data);
    }

    /**
     * The Wrench puts up or takes down the rail on the side clicked - the nearest side on the deck, the side whose outer
     * face is clicked - set so by hand and kept whatever is built beside it, a second click leaving it to the rule again;
     * the posts stand by the rails as they are; each click wears the Wrench a point and says what it did.
     */
    static void catwalkWrench(GameTestHelper helper) {
        BlockState fresh = TecBlocks.CATWALK.get().defaultBlockState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            check(helper, !fresh.getValue(CatwalkBlock.forced(side)), "a catwalk set down, or saved before, leaves its " + side + " side to itself");
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos pos = new BlockPos(2, 2, 2);
        place(helper, pos, fresh);
        // its deck clicked near its north edge: the north rail comes down
        check(helper, click(helper, player, wrench, pos, new Vec3(0.5, 2 / 16.0, 0.1), Direction.UP).consumesAction(), "the Wrench's click is taken");
        BlockState state = helper.getBlockState(pos);
        check(helper, !state.getValue(CatwalkBlock.NORTH) && state.getValue(CatwalkBlock.FORCED_NORTH), "the north rail taken down by hand");
        check(helper, state.getValue(CatwalkBlock.EAST) && state.getValue(CatwalkBlock.SOUTH) && state.getValue(CatwalkBlock.WEST),
                "the other sides as they were");
        check(helper, state.getValue(CatwalkBlock.POST_NE) && state.getValue(CatwalkBlock.POST_NW),
                "posts where the east and west rails now end at the open north");
        check(helper, wrench.getDamageValue() == 1, "the Wrench worn a point: " + wrench.getDamageValue());
        check(helper, key(CatwalkBlock.said(state, Direction.NORTH)).equals("message.nooktech.catwalk.rail_down"), "it says the rail came down");
        // a catwalk beside it to the east: that side opens by itself, the north stays down
        place(helper, pos.east(), fresh);
        state = helper.getBlockState(pos);
        check(helper, !state.getValue(CatwalkBlock.EAST) && !state.getValue(CatwalkBlock.NORTH), "east open to the next catwalk, north still down");
        // its east frame's outer face clicked: the rail goes up there, though a catwalk is beside it
        click(helper, player, wrench, pos, new Vec3(1.0, 1 / 16.0, 0.5), Direction.EAST);
        state = helper.getBlockState(pos);
        check(helper, state.getValue(CatwalkBlock.EAST) && state.getValue(CatwalkBlock.FORCED_EAST), "the east rail put up by hand between two catwalks");
        check(helper, state.getValue(CatwalkBlock.POST_SE), "a post where the forced rail meets the south one");
        check(helper, !state.getValue(CatwalkBlock.POST_NE) || !state.getValue(CatwalkBlock.NORTH), "no rail meets it at the open north");
        check(helper, key(CatwalkBlock.said(state, Direction.EAST)).equals("message.nooktech.catwalk.rail_up"), "it says the rail went up");
        // a rail's inner face clicked (the face looking into the deck): the rail's own side, not the face's
        check(helper, CatwalkBlock.sideClicked(new BlockHitResult(Vec3.atLowerCornerOf(helper.absolutePos(pos)).add(0.5, 0.5, 1.25 / 16),
                Direction.SOUTH, helper.absolutePos(pos), false), helper.absolutePos(pos)) == Direction.NORTH, "the north rail's inner face means north");
        // the forced east rail stays up with its neighbour gone; the north clicked again goes back to the rule (up, over air)
        helper.setBlock(pos.east(), Blocks.AIR);
        click(helper, player, wrench, pos, new Vec3(0.5, 2 / 16.0, 0.05), Direction.UP);
        state = helper.getBlockState(pos);
        check(helper, state.getValue(CatwalkBlock.EAST) && state.getValue(CatwalkBlock.FORCED_EAST), "the forced rail kept with its neighbour gone");
        check(helper, state.getValue(CatwalkBlock.NORTH) && !state.getValue(CatwalkBlock.FORCED_NORTH), "the north left to itself again, railed over air");
        check(helper, key(CatwalkBlock.said(state, Direction.NORTH)).equals("message.nooktech.catwalk.rail_auto"), "it says the rail is automatic again");
        check(helper, wrench.getDamageValue() == 3, "three clicks, three points: " + wrench.getDamageValue());
        BlockState turned = state.rotate(Rotation.CLOCKWISE_90);
        check(helper, turned.getValue(CatwalkBlock.FORCED_SOUTH) && !turned.getValue(CatwalkBlock.FORCED_EAST), "a forced side turns with the block");
        // a wall built against a forced-up side leaves it up; a side left to itself opens to it
        helper.setBlock(pos.south(), Blocks.STONE);
        helper.setBlock(pos.east(), Blocks.STONE);
        state = helper.getBlockState(pos);
        check(helper, state.getValue(CatwalkBlock.EAST) && !state.getValue(CatwalkBlock.SOUTH), "forced up against a wall, open to one by itself");
        helper.succeed();
    }

    private static InteractionResult click(GameTestHelper helper, Player player, ItemStack wrench, BlockPos pos, Vec3 local, Direction face) {
        BlockPos at = helper.absolutePos(pos);
        return helper.getBlockState(pos).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(at).add(local), face, at, false));
    }

    private static String key(net.minecraft.network.chat.Component said) {
        return said.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    /**
     * A flight stands the right way up and straight, climbs in four steps to a full block, rails both sides with posts at
     * its ends; a catwalk at its foot and one a block up at its head open their rails to it and take its end posts' place;
     * a flight a block up and on carries it on; a wall or a flight beside it leaves that side open; mirrored, its rails
     * keep their sides.
     */
    static void stairs(GameTestHelper helper) {
        BlockState north = TecBlocks.STEEL_STAIRS.get().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        check(helper, north.getBlock() instanceof StairBlock, "Steel Stairs are stairs to vanilla's stairs and the catwalk");
        BlockPos foot = new BlockPos(1, 1, 4);
        place(helper, foot, north.setValue(StairBlock.HALF, Half.TOP));
        BlockState lone = helper.getBlockState(foot);
        check(helper, lone.getValue(SteelStairsBlock.LEFT) && lone.getValue(SteelStairsBlock.RIGHT), "a lone flight rails both sides");
        check(helper, lone.getValue(SteelStairsBlock.FOOT) && lone.getValue(SteelStairsBlock.HEAD), "and ends its rails in posts at both ends");
        check(helper, lone.getValue(StairBlock.SHAPE) == StairsShape.STRAIGHT, "a flight takes no corner");
        check(helper, lone.getValue(StairBlock.HALF) == Half.BOTTOM, "nor hangs upside down");
        // walked up as stairs: its first tread four pixels up at its foot, its last a full block at its head, its middle clear over the treads
        BlockPos at = helper.absolutePos(foot);
        VoxelShape body = lone.getCollisionShape(helper.getLevel(), at, CollisionContext.empty());
        check(helper, solid(body, 0.3, 0.2, 0.8, 0.7, 0.24, 0.95) && !solid(body, 0.3, 0.27, 0.8, 0.7, 0.5, 0.95), "its first tread four pixels high");
        check(helper, solid(body, 0.3, 0.9, 0.05, 0.7, 0.99, 0.2) && !solid(body, 0.3, 1.01, 0.05, 0.7, 1.5, 0.2), "its last tread a full block high");
        check(helper, solid(body, 0.0, 1.6, 0.05, 0.05, 1.8, 0.2) && solid(body, 0.96, 1.6, 0.05, 1.0, 1.8, 0.2),
                "its rails too high to step over from its top tread");
        check(helper, lone.propagatesSkylightDown(), "its grating lets the light through");
        // a catwalk at its foot and one a block up at its head
        place(helper, foot.south(), TecBlocks.CATWALK.get().defaultBlockState());
        place(helper, foot.north().above(), TecBlocks.CATWALK.get().defaultBlockState());
        BlockState met = helper.getBlockState(foot);
        check(helper, !met.getValue(SteelStairsBlock.FOOT) && !met.getValue(SteelStairsBlock.HEAD), "no end posts where catwalks meet it");
        BlockState low = helper.getBlockState(foot.south());
        BlockState high = helper.getBlockState(foot.north().above());
        check(helper, !low.getValue(CatwalkBlock.NORTH) && low.getValue(CatwalkBlock.POST_NE) && low.getValue(CatwalkBlock.POST_NW),
                "the catwalk at its foot opens to it, a post at each corner its rails meet");
        check(helper, !high.getValue(CatwalkBlock.SOUTH) && high.getValue(CatwalkBlock.POST_SE) && high.getValue(CatwalkBlock.POST_SW),
                "the catwalk at its head opens to it, a post at each corner its rails meet");
        // two flights in a row: the lower one's head and the upper one's foot carry on, no posts between them
        BlockPos a = new BlockPos(4, 1, 5);
        place(helper, a, north);
        place(helper, a.north().above(), north);
        BlockState lower = helper.getBlockState(a);
        BlockState upper = helper.getBlockState(a.north().above());
        check(helper, lower.getValue(SteelStairsBlock.FOOT) && !lower.getValue(SteelStairsBlock.HEAD), "the lower flight runs on at its head");
        check(helper, !upper.getValue(SteelStairsBlock.FOOT) && upper.getValue(SteelStairsBlock.HEAD), "the upper flight runs on from its foot");
        // the upper one taken away: the lower one ends in posts again
        helper.setBlock(a.north().above(), Blocks.AIR);
        check(helper, helper.getBlockState(a).getValue(SteelStairsBlock.HEAD), "a flight's head post comes back when the next flight goes");
        // side by side, one wide stair; against a wall, open
        place(helper, a.east(), north);
        helper.setBlock(a.west(), Blocks.STONE);
        lower = helper.getBlockState(a);
        BlockState beside = helper.getBlockState(a.east());
        check(helper, !lower.getValue(SteelStairsBlock.RIGHT) && !beside.getValue(SteelStairsBlock.LEFT) && beside.getValue(SteelStairsBlock.RIGHT),
                "two flights side by side rail only their outer sides");
        check(helper, !lower.getValue(SteelStairsBlock.LEFT), "no rail against a wall");
        BlockState mirrored = lone.setValue(SteelStairsBlock.LEFT, false).mirror(Mirror.LEFT_RIGHT);
        check(helper, mirrored.getValue(SteelStairsBlock.LEFT) && !mirrored.getValue(SteelStairsBlock.RIGHT), "mirrored, its rails keep their sides");
        check(helper, lone.rotate(Rotation.CLOCKWISE_90).getValue(StairBlock.FACING) == Direction.EAST, "turned with the world");
        helper.succeed();
    }

    private static boolean solid(VoxelShape shape, double x0, double y0, double z0, double x1, double y1, double z1) {
        return Shapes.joinIsNotEmpty(shape, Shapes.box(x0, y0, z0, x1, y1, z1), BooleanOp.AND);
    }

    /**
     * The flight's top rail, laid at 45 degrees, has its top at the catwalk's rail top (15) over its foot edge and 16 more
     * over its head edge, so it meets a catwalk's rail level at both ends and runs on into the next flight's.
     */
    static void stairRails(GameTestHelper helper) {
        double catwalkTop = 0;
        for (JsonElement e : SteelTests.model("block/catwalk_rail").getAsJsonArray("elements")) {
            if (e.getAsJsonObject().get("name").getAsString().equals("top rail")) {
                catwalkTop = SteelTests.xyz(e.getAsJsonObject(), "to")[1];
            }
        }
        check(helper, catwalkTop > 10, "the catwalk's top rail found");
        for (String side : List.of("left", "right")) {
            JsonObject model = SteelTests.model("block/steel_stairs_rail_" + side);
            check(helper, model != null, "a rail model for its " + side + " side");
            JsonObject rail = null;
            for (JsonElement e : model.getAsJsonArray("elements")) {
                if (e.getAsJsonObject().get("name").getAsString().equals("top rail")) {
                    rail = e.getAsJsonObject();
                }
            }
            check(helper, rail != null, "its top rail");
            JsonObject turn = rail.getAsJsonObject("rotation");
            check(helper, turn.get("axis").getAsString().equals("x") && turn.get("angle").getAsDouble() == 45, "laid at 45 degrees, up to the north");
            double atFoot = topAt(rail, 16);
            double atHead = topAt(rail, 0);
            check(helper, Math.abs(atFoot - catwalkTop) < 0.25, "its top " + atFoot + " over its foot edge, the catwalk's " + catwalkTop);
            check(helper, Math.abs(atHead - catwalkTop - 16) < 0.25, "its top " + atHead + " over its head edge, the catwalk's a block up");
        }
        JsonObject state = SteelTests.blockstate("steel_stairs");
        // each way it faces: its treads; for each side a rail for each way its ends meet posts (4), a stringer for each
        // of those, railed or not (8), and its two end posts
        check(helper, state != null && state.getAsJsonArray("multipart").size() == 4 * (1 + 2 * (4 + 8 + 2)),
                "a part for its flight, rails, stringers and posts each way it faces");
        helper.succeed();
    }

    /** The height of the top face of a sloped element where it crosses {@code z}, after its rotation about x. */
    private static double topAt(JsonObject element, double z) {
        double[] from = SteelTests.xyz(element, "from");
        double[] to = SteelTests.xyz(element, "to");
        JsonArray origin = element.getAsJsonObject("rotation").getAsJsonArray("origin");
        double oy = origin.get(1).getAsDouble();
        double oz = origin.get(2).getAsDouble();
        double angle = Math.toRadians(element.getAsJsonObject("rotation").get("angle").getAsDouble());
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        double y = to[1] - oy;
        // a point (y, u) of the top face turns to z' = oz + y s + u c, y' = oy + y c - u s (u along the unturned z, from oz)
        double u = (z - oz - y * s) / c;
        return oy + y * c - u * s;
    }

    /**
     * A Steel Ladder is a ladder: in #minecraft:climbable, a zombie in it climbs as in vanilla's; it hangs on its wall,
     * no bucket of water washes it away; a catwalk beside it, or with it coming up from below, opens its rail there -
     * the latter even set down after the catwalk.
     */
    static void ladder(GameTestHelper helper) {
        BlockState ladder = TecBlocks.STEEL_LADDER.get().defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        check(helper, ladder.getBlock() instanceof LadderBlock && ladder.getBlock() instanceof SteelLadderBlock, "a ladder to the catwalk and to trapdoors");
        check(helper, ladder.is(BlockTags.CLIMBABLE), "in #minecraft:climbable");
        check(helper, !ladder.canBeReplaced(Fluids.WATER), "no water washes it away");
        // a catwalk set first, then the ladder coming up beside it from below: its rail opens
        BlockPos catwalk = new BlockPos(2, 2, 2);
        place(helper, catwalk, TecBlocks.CATWALK.get().defaultBlockState());
        check(helper, helper.getBlockState(catwalk).getValue(CatwalkBlock.EAST), "railed over air");
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.STONE);
        BlockPos rung = new BlockPos(3, 1, 2);
        helper.setBlock(rung, ladder);
        check(helper, ladder.canSurvive(helper.getLevel(), helper.absolutePos(rung)), "it hangs on the wall to its south");
        check(helper, !helper.getBlockState(catwalk).getValue(CatwalkBlock.EAST), "the catwalk opens where the ladder comes up beside it");
        // and a ladder at its level beside it
        BlockPos other = new BlockPos(5, 1, 2);
        place(helper, other, TecBlocks.CATWALK.get().defaultBlockState());
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.STONE);
        place(helper, new BlockPos(4, 1, 2), ladder);
        check(helper, !helper.getBlockState(other).getValue(CatwalkBlock.WEST), "a catwalk opens to a ladder beside it");
        // climbed as vanilla's: a zombie in it climbs, as one in a vanilla ladder does
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, rung);
        helper.setBlock(new BlockPos(1, 1, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 1, 2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        Zombie vanilla = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 2));
        check(helper, zombie.onClimbable() && vanilla.onClimbable() == zombie.onClimbable(), "climbed as vanilla's ladder is");
        helper.succeed();
    }

    /**
     * Both are of the steelworks, in the building tab next to the catwalk, dropped by themselves and mined with a pickaxe
     * as it is; stairs four of six catwalks, ladders three of seven steel nuggets.
     */
    static void data(GameTestHelper helper) {
        JsonObject stairs = DataTests.read("/data/nooktech/recipe/steel_stairs.json");
        JsonObject ladder = DataTests.read("/data/nooktech/recipe/steel_ladder.json");
        check(helper, stairs != null && stairs.getAsJsonObject("result").get("count").getAsInt() == 4
                && stairs.getAsJsonObject("key").get("C").toString().contains("nooktech:catwalk"), "four stairs of catwalks");
        check(helper, ladder != null && ladder.getAsJsonObject("result").get("count").getAsInt() == 3
                && ladder.getAsJsonObject("key").get("N").toString().contains("nuggets/steel"), "three ladders of steel nuggets");
        for (String name : List.of("steel_stairs", "steel_ladder")) {
            JsonObject recipe = DataTests.read("/data/nooktech/recipe/" + name + ".json");
            check(helper, recipe.get("category").getAsString().equals("building"), name + " is in the building tab");
            check(helper, recipe.toString().contains("steelworks"), name + " goes with the steelworks");
            check(helper, DataTests.read("/data/nooktech/loot_table/blocks/" + name + ".json") != null, name + " drops itself");
            check(helper, DataTests.read(ProgressTests.unlockOf(name)) != null, name + " is unlocked in the recipe book");
        }
        check(helper, TecBlocks.STEEL_STAIRS.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE)
                && TecBlocks.STEEL_LADDER.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE), "mined with a pickaxe, as the catwalk");
        int catwalk = -1;
        for (int i = 0; i < TecTabs.ORDER.size(); i++) {
            if (TecTabs.ORDER.get(i).get().asItem() == TecItems.CATWALK.get()) {
                catwalk = i;
            }
        }
        check(helper, catwalk >= 0 && TecTabs.ORDER.get(catwalk + 1).get().asItem() == TecItems.STEEL_STAIRS.get()
                && TecTabs.ORDER.get(catwalk + 2).get().asItem() == TecItems.STEEL_LADDER.get(), "next to the catwalk in the tab");
        helper.succeed();
    }
}

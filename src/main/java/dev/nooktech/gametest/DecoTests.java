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
import dev.nooktech.deco.SteelStairsItem;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecTabs;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
        test("steel_stairs_used_on_a_flight_carry_it_up_down_and_beside_and_set_nothing_where_blocked", DecoTests::stairsCarryOn);
        test("a_steel_stair_under_a_catwalks_edge_climbs_to_it_and_its_outline_stays_in_its_block", DecoTests::stairsToCatwalk);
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
     * Steel Stairs used on a stair (the user, 2026-12-18: 「全然思った位置に設置できない」): its upper half carries the flight on a
     * block up and on past its head, its lower half a block down and back past its foot, climbing the way the stair
     * clicked does though the player looks the other way; a rail's inner face is the stair's body, its outer side sets one
     * beside it; where the next place is taken nothing is set, not even over the tread clicked (2026-12-19 review: the
     * stair's own use of the click setting nothing, the game went on to the item's placement there); sneaking, the
     * stairs are set against the face clicked as any block is. Each click goes the game's whole way
     * (ServerPlayerGameMode#useItemOn), and the preview's reckoning (SteelStairsItem#placing) names the place it fills.
     */
    static void stairsCarryOn(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(new Vec3(0.5, 1.0, 0.5)), 0.0F, 0.0F); // looking south, against the flight
        ItemStack stack = new ItemStack(TecItems.STEEL_STAIRS.get(), 16);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos first = new BlockPos(2, 3, 4);
        place(helper, first, TecBlocks.STEEL_STAIRS.get().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        // its top tread: a block up and on; then again, past that one to the next
        stairClick(helper, player, stack, first, new Vec3(0.5, 1.0, 0.1), Direction.UP, first.north().above());
        stairClick(helper, player, stack, first, new Vec3(0.5, 1.0, 0.1), Direction.UP, first.north(2).above(2));
        // its first tread: a block down and back
        stairClick(helper, player, stack, first, new Vec3(0.5, 0.25, 0.9), Direction.UP, first.south().below());
        // high on the left rail's inner face: the stair's own, so up the flight past the two, not beside it
        stairClick(helper, player, stack, first, new Vec3(1 / 16.0, 0.8, 0.3), Direction.EAST, first.north(3).above(3));
        check(helper, helper.getBlockState(first.east()).isAir(), "nothing set beside it for a rail's inner face");
        // its right side's outer face: one beside it, climbing as it does, the two one wide stair
        stairClick(helper, player, stack, first, new Vec3(1.0, 0.5, 0.5), Direction.EAST, first.east());
        check(helper, !helper.getBlockState(first).getValue(SteelStairsBlock.RIGHT), "the two side by side, one wide stair");
        // the place past the flight's head taken: nothing set, and not over the tread clicked either
        helper.setBlock(first.north(4).above(4), Blocks.STONE);
        BlockPos at = helper.absolutePos(first);
        BlockHitResult top = new BlockHitResult(Vec3.atLowerCornerOf(at).add(0.5, 1.0, 0.1), Direction.UP, at, false);
        SteelStairsItem item = (SteelStairsItem) stack.getItem();
        check(helper, item.placing(player, InteractionHand.MAIN_HAND, stack, top) == null, "no preview where nothing would be set");
        int count = stack.getCount();
        InteractionResult blocked = player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, top);
        check(helper, !blocked.consumesAction() && stack.getCount() == count, "the click comes to nothing: " + blocked);
        check(helper, helper.getBlockState(first.above()).isAir() && helper.getBlockState(first.north(4).above(4)).is(Blocks.STONE),
                "nothing over the tread, the stone left as it was");
        // the lower half with the ground under the flight's foot: nothing either, not over the first tread
        helper.setBlock(first.south(2).below(2), Blocks.STONE);
        BlockHitResult low = new BlockHitResult(Vec3.atLowerCornerOf(at).add(0.5, 0.25, 0.9), Direction.UP, at, false);
        check(helper, !player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, low).consumesAction()
                && helper.getBlockState(first.south(2).below(2)).is(Blocks.STONE) && helper.getBlockState(first.above()).isAir()
                && stack.getCount() == count, "past the foot into the ground: nothing set");
        // someone standing where the next goes: nothing set, nothing foreseen
        helper.setBlock(first.north(4).above(4), Blocks.AIR);
        net.minecraft.world.entity.animal.pig.Pig pig = helper.spawn(EntityTypes.PIG, first.north(4).above(4));
        check(helper, item.placing(player, InteractionHand.MAIN_HAND, stack, top) == null, "no preview with a pig in the place");
        check(helper, !player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, top).consumesAction()
                && helper.getBlockState(first.north(4).above(4)).isAir() && stack.getCount() == count, "nor a stair");
        pig.discard();
        // sneaking, the stairs are used on the face clicked as any block is: over its tread, as the player looks
        player.setShiftKeyDown(true);
        BlockPlaceContext foreseen = item.placing(player, InteractionHand.MAIN_HAND, stack, top);
        check(helper, foreseen != null && foreseen.getClickedPos().equals(at.above()), "sneaking, the preview shows it over the tread");
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, top);
        BlockState over = helper.getBlockState(first.above());
        check(helper, over.is(TecBlocks.STEEL_STAIRS.get()) && over.getValue(StairBlock.FACING) == Direction.SOUTH,
                "sneaking, set over the tread clicked, facing the way the player looks");
        helper.succeed();
    }

    /**
     * {@code stack} used on the stair at {@code stair} at {@code local} on {@code face}, the game's whole way: one stair set
     * at {@code expected}, foreseen there.
     */
    private static void stairClick(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos stair, Vec3 local, Direction face,
            BlockPos expected) {
        BlockPos at = helper.absolutePos(stair);
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(at).add(local), face, at, false);
        BlockPlaceContext foreseen = ((SteelStairsItem) stack.getItem()).placing(player, InteractionHand.MAIN_HAND, stack, hit);
        check(helper, foreseen != null && foreseen.getClickedPos().equals(helper.absolutePos(expected)),
                "the preview shows " + expected + ": " + (foreseen == null ? null : helper.relativePos(foreseen.getClickedPos())));
        int count = stack.getCount();
        Direction climbs = helper.getBlockState(stair).getValue(StairBlock.FACING);
        InteractionResult result = player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
        BlockState set = helper.getBlockState(expected);
        check(helper, result.consumesAction() && set.is(TecBlocks.STEEL_STAIRS.get()) && set.getValue(StairBlock.FACING) == climbs,
                "a stair set at " + expected + " climbing as the one clicked: " + result + ", " + set);
        check(helper, stack.getCount() == count - 1, "one stair used for it");
    }

    /**
     * A stair set where one catwalk stands a block up beside it climbs to that catwalk though set looking away from it,
     * as from the catwalk's edge, and its head meets it; with a catwalk a block up on two sides, or sneaking, it faces the
     * way its player looks. Its outline stays in its block (a click aimed over it is not taken by a rail's top), while its
     * body keeps the rails too high to step over.
     */
    static void stairsToCatwalk(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(new Vec3(6.5, 1.0, 6.5)), 0.0F, 0.0F); // looking south
        ItemStack stack = new ItemStack(TecItems.STEEL_STAIRS.get(), 8);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockState catwalk = TecBlocks.CATWALK.get().defaultBlockState();
        // one catwalk a block up to the north
        place(helper, new BlockPos(2, 2, 2), catwalk);
        BlockPos foot = new BlockPos(2, 1, 3);
        check(helper, floorClick(helper, player, stack, foot) == Direction.NORTH, "the preview has it climb to the catwalk");
        BlockState set = helper.getBlockState(foot);
        check(helper, set.getValue(StairBlock.FACING) == Direction.NORTH && !set.getValue(SteelStairsBlock.HEAD),
                "set looking away, it climbs to the catwalk and meets it: " + set);
        check(helper, !helper.getBlockState(new BlockPos(2, 2, 2)).getValue(CatwalkBlock.SOUTH), "the catwalk opens its rail to it");
        // a catwalk a block up to the north and to the south: as the player looks
        place(helper, new BlockPos(4, 2, 2), catwalk);
        place(helper, new BlockPos(4, 2, 4), catwalk);
        floorClick(helper, player, stack, new BlockPos(4, 1, 3));
        check(helper, helper.getBlockState(new BlockPos(4, 1, 3)).getValue(StairBlock.FACING) == Direction.SOUTH,
                "two catwalks round it: set as the player looks");
        // sneaking: as the player looks, the one catwalk notwithstanding
        place(helper, new BlockPos(1, 2, 4), catwalk);
        player.setShiftKeyDown(true);
        floorClick(helper, player, stack, new BlockPos(1, 1, 5));
        check(helper, helper.getBlockState(new BlockPos(1, 1, 5)).getValue(StairBlock.FACING) == Direction.SOUTH,
                "sneaking, set as the player looks");
        // its outline within its block, its body still railed high
        BlockPos at = helper.absolutePos(foot);
        check(helper, set.getShape(helper.getLevel(), at, CollisionContext.empty()).max(Direction.Axis.Y) <= 1.0,
                "its outline kept to its block");
        check(helper, set.getCollisionShape(helper.getLevel(), at, CollisionContext.empty()).max(Direction.Axis.Y) > 1.5,
                "its rails still too high to step over");
        helper.succeed();
    }

    /** {@code stack} used on the floor's top under {@code pos}, the game's whole way: the facing the preview foresees for the stair set there. */
    private static @org.jspecify.annotations.Nullable Direction floorClick(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos pos) {
        BlockPos floor = helper.absolutePos(pos.below());
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(floor).add(0.5, 1.0, 0.5), Direction.UP, floor, false);
        SteelStairsItem item = (SteelStairsItem) stack.getItem();
        BlockPlaceContext foreseen = item.placing(player, InteractionHand.MAIN_HAND, stack, hit);
        BlockState state = foreseen == null ? null : item.getBlock().getStateForPlacement(foreseen);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
        check(helper, helper.getBlockState(pos).is(TecBlocks.STEEL_STAIRS.get()), "a stair set at " + pos);
        return state == null ? null : state.getValue(StairBlock.FACING);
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

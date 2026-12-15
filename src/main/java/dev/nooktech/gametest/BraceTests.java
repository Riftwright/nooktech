package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;

import dev.nooktech.deco.HBeamBlock;
import dev.nooktech.deco.SteelBraceBlock;
import dev.nooktech.deco.SteelBraceBlock.Fix;
import dev.nooktech.deco.SteelBraceBlock.Slope;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The Steel Brace (dev.nooktech.deco): where it starts, how it is carried across a bay, what holds it. */
final class BraceTests {
    static void register() {
        test("brace_starts_from_the_corner_clicked", BraceTests::corners);
        test("brace_used_again_and_again_crosses_its_bay", BraceTests::bay);
        test("brace_crosses_a_bay_of_an_even_number_between_its_middle_four", BraceTests::evenBay);
        test("brace_lies_flat_sneaking_and_crosses_where_it_stands", BraceTests::sneaking);
        test("brace_is_held_by_beams_and_solid_faces", BraceTests::held);
        test("brace_turns_with_its_structure", BraceTests::turned);
        test("brace_drops_one_for_each_bar_and_lets_a_look_past", BraceTests::drops);
        test("brace_stands_in_water_and_keeps_it_crossed", BraceTests::wet);
    }

    private static BlockState beam(Direction.Axis axis) {
        return TecBlocks.H_BEAM.get().defaultBlockState().setValue(HBeamBlock.AXIS, axis);
    }

    private static Player builder(GameTestHelper helper, int braces) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TecItems.STEEL_BRACE.get(), braces));
        // out of the way of what it builds, looking north
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 7))), 180, 0);
        return player;
    }

    /** The braces in {@code player}'s hand used on {@code pos}'s {@code face}, at {@code local} in its block. */
    private static InteractionResult use(GameTestHelper helper, Player player, BlockPos pos, Direction face, Vec3 local) {
        BlockPos at = helper.absolutePos(pos);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(at).add(local), face, at, false)));
    }

    private static void is(GameTestHelper helper, BlockPos pos, Direction.Axis normal, Slope slope, String what) {
        BlockState state = helper.getBlockState(pos);
        check(helper, state.is(TecBlocks.STEEL_BRACE.get()) && state.getValue(SteelBraceBlock.NORMAL) == normal
                && state.getValue(SteelBraceBlock.SLOPE) == slope, what + ": " + state);
    }

    /**
     * Against a column it goes up from the lower half of the side clicked and down from the upper, whichever side; on a
     * floor it faces the player and leans from the side clicked; under a lying beam it runs along the beam, however the
     * player stands.
     */
    private static void corners(GameTestHelper helper) {
        Player player = builder(helper, 64);
        BlockPos column = new BlockPos(3, 2, 3);
        for (int up = 0; up < 2; up++) {
            helper.setBlock(column.above(up), beam(Direction.Axis.Y));
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction.Axis normal = side.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            boolean out = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            Vec3 face = new Vec3(0.5, 0, 0.5).add(side.getStepX() * 0.5, 0, side.getStepZ() * 0.5);
            use(helper, player, column, side, face.add(0, 0.2, 0));
            is(helper, column.relative(side), normal, out ? Slope.RISING : Slope.FALLING, "up from the column's " + side + " foot");
            use(helper, player, column.above(), side, face.add(0, 0.8, 0));
            is(helper, column.above().relative(side), normal, out ? Slope.FALLING : Slope.RISING, "down from the column's " + side + " head");
        }
        BlockPos floor = new BlockPos(1, 1, 5);
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(floor.east(4), Blocks.STONE);
        use(helper, player, floor, Direction.UP, new Vec3(0.2, 1, 0.5));
        is(helper, floor.above(), Direction.Axis.Z, Slope.RISING, "from a floor's west half, the player looking north");
        use(helper, player, floor.east(4), Direction.UP, new Vec3(0.8, 1, 0.5));
        is(helper, floor.east(4).above(), Direction.Axis.Z, Slope.FALLING, "from a floor's east half");
        BlockPos girder = new BlockPos(1, 6, 1);
        helper.setBlock(girder, beam(Direction.Axis.Z));
        use(helper, player, girder, Direction.DOWN, new Vec3(0.5, 0, 0.2));
        is(helper, girder.below(), Direction.Axis.X, Slope.FALLING, "under a girder along z, along it, down from its north end");
        helper.succeed();
    }

    /** A bay {@code size} blocks square in the plane facing south at z 3, framed in H-beams, its low corner block (2, 2, 3). */
    private static void frame(GameTestHelper helper, int size) {
        for (int i = 0; i < size; i++) {
            place(helper, new BlockPos(1, 2 + i, 3), beam(Direction.Axis.Y));
            place(helper, new BlockPos(2 + size, 2 + i, 3), beam(Direction.Axis.Y));
        }
        for (int x = 1; x <= 2 + size; x++) {
            place(helper, new BlockPos(x, 1, 3), beam(Direction.Axis.X));
            place(helper, new BlockPos(x, 2 + size, 3), beam(Direction.Axis.X));
        }
    }

    /**
     * A bay of three: the first brace set against a column's foot, then the same click on it again and again - the line
     * carried to the far corner, then the other bar from the middle out, six braces in five blocks; the seventh goes
     * nowhere and is kept. The ends stand bolted at the corners, and the middle's run on.
     */
    private static void bay(GameTestHelper helper) {
        frame(helper, 3);
        Player player = builder(helper, 16);
        use(helper, player, new BlockPos(1, 2, 3), Direction.EAST, new Vec3(1, 0.2, 0.5));
        BlockPos first = new BlockPos(2, 2, 3);
        Vec3 near = new Vec3(0.3, 0.3, 0.4);
        is(helper, first, Direction.Axis.Z, Slope.RISING, "the first, at the column's foot");
        use(helper, player, first, Direction.SOUTH, near);
        is(helper, first.offset(1, 1, 0), Direction.Axis.Z, Slope.RISING, "the second, in the bay's middle");
        use(helper, player, first, Direction.SOUTH, near);
        is(helper, first.offset(2, 2, 0), Direction.Axis.Z, Slope.RISING, "the third, at the far corner");
        check(helper, player.getMainHandItem().getCount() == 13, "three used: " + player.getMainHandItem());
        use(helper, player, first, Direction.SOUTH, near);
        is(helper, first.offset(1, 1, 0), Direction.Axis.Z, Slope.CROSS, "the fourth crosses the line in its middle");
        use(helper, player, first, Direction.SOUTH, near);
        use(helper, player, first, Direction.SOUTH, near);
        is(helper, first.offset(0, 2, 0), Direction.Axis.Z, Slope.FALLING, "the other bar's upper end");
        is(helper, first.offset(2, 0, 0), Direction.Axis.Z, Slope.FALLING, "and its lower");
        check(helper, player.getMainHandItem().getCount() == 10, "six in all: " + player.getMainHandItem());
        check(helper, !use(helper, player, first, Direction.SOUTH, near).consumesAction(), "the bay is crossed: the next goes nowhere");
        check(helper, player.getMainHandItem().getCount() == 10, "and is kept");
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                check(helper, (x + y) % 2 == 0 ? helper.getBlockState(first.offset(x, y, 0)).is(TecBlocks.STEEL_BRACE.get())
                        : helper.getBlockState(first.offset(x, y, 0)).isAir(), "the bay's " + x + ", " + y);
            }
        }
        BlockState corner = helper.getBlockState(first);
        check(helper, corner.getValue(SteelBraceBlock.A_LO) == Fix.WEB && corner.getValue(SteelBraceBlock.B_LO) == Fix.FLUSH,
                "bolted to the column's web and the beam under it: " + corner);
        check(helper, corner.getValue(SteelBraceBlock.A_HI) == Fix.NONE && corner.getValue(SteelBraceBlock.B_HI) == Fix.NONE, "open toward the middle");
        helper.succeed();
    }

    /** A bay of two: no block in its middle, so the other bar goes in the two blocks beside the line's, four in all; a bay of one: an X in one. */
    private static void evenBay(GameTestHelper helper) {
        frame(helper, 2);
        Player player = builder(helper, 8);
        use(helper, player, new BlockPos(1, 3, 3), Direction.EAST, new Vec3(1, 0.8, 0.5));
        BlockPos head = new BlockPos(2, 3, 3);
        for (int i = 0; i < 4; i++) {
            use(helper, player, head, Direction.SOUTH, new Vec3(0.5, 0.5, 0.4));
        }
        is(helper, head, Direction.Axis.Z, Slope.FALLING, "down from the column's head");
        is(helper, head.offset(1, -1, 0), Direction.Axis.Z, Slope.FALLING, "to the far foot");
        is(helper, head.below(), Direction.Axis.Z, Slope.RISING, "the other bar's foot");
        is(helper, head.east(), Direction.Axis.Z, Slope.RISING, "and its head");
        check(helper, player.getMainHandItem().getCount() == 4, "four used, the fifth kept: " + player.getMainHandItem());
        // a bay of one block, its bars an X in it
        for (int x = 1; x <= 3; x++) {
            for (int y = 1; y <= 3; y++) {
                if (x != 2 || y != 2) {
                    helper.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
                }
            }
        }
        use(helper, player, new BlockPos(1, 2, 6), Direction.EAST, new Vec3(1, 0.2, 0.5));
        use(helper, player, new BlockPos(2, 2, 6), Direction.SOUTH, new Vec3(0.3, 0.3, 0.4));
        is(helper, new BlockPos(2, 2, 6), Direction.Axis.Z, Slope.CROSS, "an X in a bay of one");
        check(helper, player.getMainHandItem().getCount() == 2, "two used: " + player.getMainHandItem());
        helper.succeed();
    }

    /** Sneaking, it lies flat from the corner clicked; on a brace, it crosses that one where it stands, its line open or not. */
    private static void sneaking(GameTestHelper helper) {
        Player player = builder(helper, 8);
        player.setShiftKeyDown(true);
        BlockPos wall = new BlockPos(2, 3, 2);
        helper.setBlock(wall, Blocks.STONE);
        use(helper, player, wall, Direction.EAST, new Vec3(1, 0.5, 0.2));
        is(helper, wall.east(), Direction.Axis.Y, Slope.RISING, "flat, from the wall's north end");
        use(helper, player, wall, Direction.WEST, new Vec3(0, 0.5, 0.2));
        is(helper, wall.west(), Direction.Axis.Y, Slope.FALLING, "flat, from its north end the other way");
        use(helper, player, wall.east(), Direction.UP, new Vec3(0.5, 0.6, 0.5));
        is(helper, wall.east(), Direction.Axis.Y, Slope.CROSS, "crossed where it stands");
        player.setShiftKeyDown(false);
        use(helper, player, wall.west(), Direction.UP, new Vec3(0.2, 0.6, 0.8));
        is(helper, wall.offset(-2, 0, 1), Direction.Axis.Y, Slope.FALLING, "carried on flat, the way clicked");
        // against the block beside a brace: the bar that click asks for, in the same block
        BlockPos column = new BlockPos(2, 3, 5);
        helper.setBlock(column, beam(Direction.Axis.Y));
        use(helper, player, column, Direction.EAST, new Vec3(1, 0.2, 0.5));
        use(helper, player, column, Direction.EAST, new Vec3(1, 0.8, 0.5));
        is(helper, column.east(), Direction.Axis.Z, Slope.CROSS, "a foot and a head clicked on one column");
        helper.succeed();
    }

    /** Its sides say what is there: an H-beam's web or its flange, a solid block, a catwalk's deck over it; nothing by glass panes or air. */
    private static void held(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 3, 3);
        BlockState brace = TecBlocks.STEEL_BRACE.get().defaultBlockState();
        helper.setBlock(at, brace);
        helper.setBlock(at.west(), beam(Direction.Axis.Y)); // a column, its flanges north and south: open toward the brace
        helper.setBlock(at.east(), beam(Direction.Axis.Y).setValue(HBeamBlock.TURNED, true));
        helper.setBlock(at.above(), TecBlocks.CATWALK.get().defaultBlockState());
        helper.setBlock(at.north(), Blocks.STONE); // out of its plane
        BlockState state = helper.getBlockState(at);
        check(helper, state.getValue(SteelBraceBlock.A_LO) == Fix.WEB, "the column's web: " + state);
        check(helper, state.getValue(SteelBraceBlock.A_HI) == Fix.FLUSH, "the turned column's flange: " + state);
        check(helper, state.getValue(SteelBraceBlock.B_HI) == Fix.FLUSH, "the catwalk's deck: " + state);
        check(helper, state.getValue(SteelBraceBlock.B_LO) == Fix.NONE, "nothing under it: " + state);
        helper.setBlock(at.west(), Blocks.AIR);
        helper.setBlock(at.below(), Blocks.OAK_FENCE);
        state = helper.getBlockState(at);
        check(helper, state.getValue(SteelBraceBlock.A_LO) == Fix.NONE && state.getValue(SteelBraceBlock.B_LO) == Fix.NONE, "gone, and no fence: " + state);
        // every side said has a part of its model: a blockstate with no part for a state would draw nothing there
        JsonObject blockstate = DataTests.read("/assets/nooktech/blockstates/steel_brace.json");
        check(helper, blockstate != null && blockstate.getAsJsonArray("multipart").size() == 3 * (1 + 4 * 4), "its parts");
        helper.succeed();
    }

    /** Where each direction's side of a brace stands, and which corners its bars meet, turned and mirrored with it. */
    private static void turned(GameTestHelper helper) {
        for (Direction.Axis normal : Direction.Axis.values()) {
            for (Slope slope : Slope.values()) {
                BlockState state = TecBlocks.STEEL_BRACE.get().defaultBlockState().setValue(SteelBraceBlock.NORMAL, normal)
                        .setValue(SteelBraceBlock.SLOPE, slope).setValue(SteelBraceBlock.A_HI, Fix.WEB).setValue(SteelBraceBlock.B_LO, Fix.FLUSH);
                for (Rotation rotation : Rotation.values()) {
                    Map<BlockPos, Boolean> there = new HashMap<>();
                    corners(state).forEach((corner, in) -> there.put(corner.rotate(rotation), in));
                    check(helper, corners(state.rotate(rotation)).equals(there), state + " turned " + rotation + " is " + state.rotate(rotation));
                }
                for (Mirror mirror : Mirror.values()) {
                    Map<BlockPos, Boolean> there = new HashMap<>();
                    corners(state).forEach((corner, in) -> there.put(new BlockPos(mirror == Mirror.FRONT_BACK ? -corner.getX() : corner.getX(),
                            corner.getY(), mirror == Mirror.LEFT_RIGHT ? -corner.getZ() : corner.getZ()), in));
                    check(helper, corners(state.mirror(mirror)).equals(there), state + " mirrored " + mirror + " is " + state.mirror(mirror));
                }
                check(helper, state.rotate(Rotation.CLOCKWISE_90).rotate(Rotation.COUNTERCLOCKWISE_90) == state, state + " turned and back");
            }
        }
        BlockState state = TecBlocks.STEEL_BRACE.get().defaultBlockState().setValue(SteelBraceBlock.A_HI, Fix.WEB); // east, in a plane facing south
        check(helper, state.rotate(Rotation.CLOCKWISE_90).getValue(SteelBraceBlock.A_HI) == Fix.WEB, "east turns to south");
        check(helper, state.rotate(Rotation.CLOCKWISE_180).getValue(SteelBraceBlock.A_LO) == Fix.WEB, "east turns to west");
        helper.succeed();
    }

    /** The four corners of a brace's plane as directions from its middle, and whether a bar goes to each. */
    private static Map<BlockPos, Boolean> corners(BlockState state) {
        Direction.Axis normal = state.getValue(SteelBraceBlock.NORMAL);
        Map<BlockPos, Boolean> corners = new HashMap<>();
        for (int a : new int[] {-1, 1}) {
            for (int b : new int[] {-1, 1}) {
                corners.put(BlockPos.ZERO.relative(SteelBraceBlock.a(normal), a).relative(SteelBraceBlock.b(normal), b),
                        state.getValue(SteelBraceBlock.SLOPE).has(a == b ? Slope.RISING : Slope.FALLING));
            }
        }
        return corners;
    }

    /**
     * One dropped for each bar; its outline the bar, so what is behind it is clicked past it; six made of three ingots set
     * corner to corner, in the building tab, gone with the steelworks.
     */
    private static void drops(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        BlockState one = TecBlocks.STEEL_BRACE.get().defaultBlockState();
        for (BlockState state : List.of(one, one.setValue(SteelBraceBlock.SLOPE, Slope.CROSS))) {
            helper.setBlock(at, state);
            int count = Block.getDrops(state, helper.getLevel(), helper.absolutePos(at), null, null, ItemStack.EMPTY).stream()
                    .filter(s -> s.is(TecItems.STEEL_BRACE.get())).mapToInt(ItemStack::getCount).sum();
            check(helper, count == (state == one ? 1 : 2), state + " drops " + count);
        }
        helper.setBlock(at, one);
        BlockPos from = helper.absolutePos(at);
        var shape = one.getShape(helper.getLevel(), from);
        Vec3 corner = Vec3.atLowerCornerOf(from);
        check(helper, shape.clip(corner.add(0.2, 0.8, 1.5), corner.add(0.2, 0.8, -0.5), from) == null, "a look goes past it, over its bar");
        check(helper, shape.clip(corner.add(0.5, 0.5, 1.5), corner.add(0.5, 0.5, -0.5), from) != null, "and stops on its bar");
        JsonObject recipe = DataTests.read("/data/nooktech/recipe/steel_brace.json");
        check(helper, recipe != null && recipe.getAsJsonObject("result").get("count").getAsInt() == 6 && recipe.toString().contains("steelworks")
                && recipe.get("category").getAsString().equals("building"), "six of three ingots, with the steelworks");
        check(helper, DataTests.read(ProgressTests.unlockOf("steel_brace")) != null, "unlocked in the recipe book");
        helper.succeed();
    }

    /** Set in standing water it stands wet, and stays so when the other bar is set in its block. */
    private static void wet(GameTestHelper helper) {
        Player player = builder(helper, 4);
        BlockPos pool = new BlockPos(2, 2, 2);
        for (Direction side : Direction.values()) {
            helper.setBlock(pool.relative(side), Blocks.STONE);
        }
        helper.setBlock(pool, Blocks.WATER);
        use(helper, player, pool.west(), Direction.EAST, new Vec3(1, 0.2, 0.5));
        check(helper, helper.getBlockState(pool).getValue(SteelBraceBlock.WATERLOGGED), "wet: " + helper.getBlockState(pool));
        player.setShiftKeyDown(true); // its line is open at its corners: crossed here, not carried on
        use(helper, player, pool, Direction.SOUTH, new Vec3(0.3, 0.3, 0.4));
        is(helper, pool, Direction.Axis.Z, Slope.CROSS, "crossed under water");
        check(helper, helper.getBlockState(pool).getValue(SteelBraceBlock.WATERLOGGED), "still wet: " + helper.getBlockState(pool));
        helper.succeed();
    }

    private BraceTests() {
    }
}

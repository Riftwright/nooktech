package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;

import dev.nooktech.TecParts;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorSupports;
import dev.nooktech.conveyor.ConveyorTrestleBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecTabs;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The Conveyor Trestle (dev.nooktech.conveyor.ConveyorTrestleBlock): a belt stood on a stack of them, and its data. */
final class TrestleTests {
    static void register() {
        test("conveyor_trestles_stacked_under_a_belt_turn_to_it_and_stand_its_legs_on_them", TrestleTests::holdsUp);
        test("a_conveyor_trestle_is_set_across_its_setters_way_or_its_belts_and_turned_by_the_wrench_standing_free", TrestleTests::setAndTurned);
        test("conveyor_trestles_are_made_dropped_mined_and_listed_by_the_belt", TrestleTests::data);
    }

    /**
     * Three trestles stacked on the floor: base plates under the bottom one only. A belt set on them carrying east turns
     * all three across its run, and its middle legs stand on the top one's crossbar, braced, as on a floor; turned to
     * carry north, the stack turns with it; taken away, it leaves them as they lie. A belt over nothing has no legs.
     */
    static void holdsUp(GameTestHelper helper) {
        List<BlockPos> stack = List.of(new BlockPos(2, 1, 2), new BlockPos(2, 2, 2), new BlockPos(2, 3, 2));
        for (BlockPos pos : stack) {
            place(helper, pos, TecBlocks.CONVEYOR_TRESTLE.get().defaultBlockState());
        }
        check(helper, foot(helper, stack.get(0)) && !foot(helper, stack.get(1)) && !foot(helper, stack.get(2)),
                "base plates under the bottom trestle only");
        BlockPos belt = new BlockPos(2, 4, 2);
        place(helper, belt, belt(Direction.EAST));
        check(helper, stack.stream().allMatch(pos -> axis(helper, pos) == Direction.Axis.X), "the stack turns across a belt carrying east");
        List<String> legs = legs(helper, belt);
        check(helper, legs.containsAll(List.of("body_left_leg0", "body_right_leg0", "body_brace0")),
                "the belt's middle legs stand on the top trestle's crossbar, braced: " + legs);
        place(helper, belt, belt(Direction.NORTH));
        check(helper, stack.stream().allMatch(pos -> axis(helper, pos) == Direction.Axis.Z), "the belt turned, the stack turns with it");
        check(helper, legs(helper, belt).containsAll(List.of("body_left_leg0", "body_right_leg0")), "and its legs still stand on it");
        helper.setBlock(belt, Blocks.AIR);
        check(helper, stack.stream().allMatch(pos -> axis(helper, pos) == Direction.Axis.Z), "the belt taken away, they lie as they were");
        BlockPos hung = new BlockPos(5, 4, 5);
        place(helper, hung, belt(Direction.NORTH));
        check(helper, legs(helper, hung).isEmpty(), "a belt over nothing has no legs: " + legs(helper, hung));
        helper.succeed();
    }

    /**
     * Set alone, a trestle lies across the way its setter faces, as a belt is laid; under a belt, across the belt's run
     * whichever way its setter faces; under a trestle or on one, as that one lies. The Wrench turns a stack standing free
     * from its top, clicked there or lower down; clicked on one under a belt, it says that one turns with the belt and
     * leaves it.
     */
    static void setAndTurned(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        Player player = ConveyorTests.listening(helper, said);
        player.setYRot(90); // facing west: along x
        BlockPos alone = new BlockPos(2, 1, 2);
        set(helper, player, alone, Direction.UP);
        check(helper, axis(helper, alone) == Direction.Axis.X && foot(helper, alone), "set alone, across its setter's way, on its plates");

        BlockPos beltAt = new BlockPos(4, 3, 2);
        helper.setBlock(beltAt, belt(Direction.NORTH));
        set(helper, player, beltAt, Direction.DOWN);
        BlockPos under = beltAt.below();
        check(helper, axis(helper, under) == Direction.Axis.Z && !foot(helper, under), "under a belt, across the belt's run, hanging with no plates");
        BlockPos onTop = new BlockPos(6, 3, 2);
        helper.setBlock(onTop, TecBlocks.CONVEYOR_TRESTLE.get().defaultBlockState());
        set(helper, player, onTop, Direction.DOWN);
        set(helper, player, onTop, Direction.UP);
        check(helper, axis(helper, onTop.below()) == Direction.Axis.Z && axis(helper, onTop.above()) == Direction.Axis.Z,
                "under a trestle or on one, as it lies");

        // the Wrench: a second trestle on the first, the pair standing free
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos top = alone.above();
        set(helper, player, alone, Direction.UP);
        check(helper, axis(helper, top) == Direction.Axis.X, "set on the first, as it lies");
        BlockHitResult hit = hit(helper, top, Direction.NORTH);
        InteractionResult first = helper.getBlockState(top).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, first == InteractionResult.TRY_WITH_EMPTY_HAND, "standing free, its own click leaves the Wrench to turn it: " + first);
        wrench.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        check(helper, axis(helper, top) == Direction.Axis.Z && axis(helper, alone) == Direction.Axis.Z && wrench.getDamageValue() == 1,
                "the Wrench turns the top one, the one under it turning with it, and wears a point");
        var heard = TecGameTests.heard(helper);
        InteractionResult lower = helper.getBlockState(alone).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                hit(helper, alone, Direction.NORTH));
        // with the Wrench's own sound, as it turns the top (the sound check of 2026-11-14: an iron trapdoor's)
        check(helper, heard.contains(dev.nookworks.registry.ModSounds.WRENCH_TURN.get())
                && !heard.contains(net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN), "turned with the Wrench's sound: " + heard);
        check(helper, lower == InteractionResult.SUCCESS && axis(helper, top) == Direction.Axis.X && axis(helper, alone) == Direction.Axis.X
                && wrench.getDamageValue() == 2 && said.isEmpty(), "clicked lower down, the stack turns from its top, nothing said: " + said);

        helper.setBlock(top.above(), belt(Direction.NORTH));
        check(helper, axis(helper, top) == Direction.Axis.Z && axis(helper, alone) == Direction.Axis.Z, "a belt set on them turns them");
        InteractionResult led = helper.getBlockState(top).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, led == InteractionResult.SUCCESS && axis(helper, top) == Direction.Axis.Z
                && said.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents key
                        && key.getKey().equals("message.nooktech.conveyor_trestle.led")),
                "under a belt, the Wrench's click says it turns with the belt, and it is left: " + said);
        helper.succeed();
    }

    /**
     * Of the conveyor part, eight a craft: an H of steel round iron bars, of iron instead with the steelworks switched
     * off; in the building tab of the recipe book, next to the Loading Arm in the creative tab, dropped by itself and
     * mined with a pickaxe.
     */
    static void data(GameTestHelper helper) {
        JsonObject steel = DataTests.read("/data/nooktech/recipe/conveyor_trestle.json");
        JsonObject iron = DataTests.read("/data/nooktech/recipe/conveyor_trestle_from_iron.json");
        check(helper, steel != null && steel.getAsJsonObject("result").get("count").getAsInt() == 8
                && steel.get("pattern").toString().equals("[\"S S\",\"SBS\",\"S S\"]")
                && steel.getAsJsonObject("key").get("S").getAsString().equals("#c:ingots/steel")
                && steel.getAsJsonObject("key").get("B").getAsString().equals("minecraft:iron_bars"), "eight of six steel round iron bars");
        check(helper, iron != null && iron.getAsJsonObject("result").get("id").getAsString().equals("nooktech:conveyor_trestle")
                && iron.getAsJsonObject("key").get("S").getAsString().equals("minecraft:iron_ingot")
                && iron.get("neoforge:conditions").toString().contains("neoforge:not")
                && !steel.get("neoforge:conditions").toString().contains("neoforge:not"), "of iron with the steelworks switched off");
        check(helper, steel.get("category").getAsString().equals("building"), "in the building tab");
        check(helper, DataTests.read("/data/nooktech/loot_table/blocks/conveyor_trestle.json") != null, "drops itself");
        check(helper, DataTests.read(ProgressTests.unlockOf("conveyor_trestle")) != null, "unlocked in the recipe book");
        check(helper, TecBlocks.CONVEYOR_TRESTLE.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE), "mined with a pickaxe");
        check(helper, TecParts.items(TecParts.CONVEYOR).contains(TecItems.CONVEYOR_TRESTLE.get()), "of the conveyor part");
        int arm = -1;
        for (int i = 0; i < TecTabs.ORDER.size(); i++) {
            if (TecTabs.ORDER.get(i).get().asItem() == TecItems.LOADING_ARM.get()) {
                arm = i;
            }
        }
        check(helper, arm >= 0 && TecTabs.ORDER.get(arm + 1).get().asItem() == TecItems.CONVEYOR_TRESTLE.get(), "next to the Loading Arm in the tab");
        helper.succeed();
    }

    /** {@code player} sets a trestle against {@code face} of the block at {@code against}, as a click does. */
    private static void set(GameTestHelper helper, Player player, BlockPos against, Direction face) {
        BlockPlaceContext context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, new ItemStack(TecItems.CONVEYOR_TRESTLE.get()),
                hit(helper, against, face));
        BlockState state = TecBlocks.CONVEYOR_TRESTLE.get().getStateForPlacement(context);
        helper.getLevel().setBlockAndUpdate(context.getClickedPos(), state);
    }

    private static BlockHitResult hit(GameTestHelper helper, BlockPos pos, Direction face) {
        BlockPos at = helper.absolutePos(pos);
        return new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false);
    }

    private static List<String> legs(GameTestHelper helper, BlockPos belt) {
        return ConveyorSupports.of(helper.getLevel(), helper.absolutePos(belt), helper.getBlockState(belt));
    }

    private static Direction.Axis axis(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(ConveyorTrestleBlock.AXIS);
    }

    private static boolean foot(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(ConveyorTrestleBlock.FOOT);
    }

    private static BlockState belt(Direction facing) {
        return TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, facing);
    }
}

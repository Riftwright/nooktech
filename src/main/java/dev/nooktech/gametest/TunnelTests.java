package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.conveyor.SortingTunnelBlock;
import dev.nooktech.conveyor.SortingTunnelBlockEntity;
import dev.nooktech.conveyor.SplitterTunnelBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.registry.ModOil;
import dev.nookworks.sorter.SorterSettings;
import dev.nookworks.sorter.SorterTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Sorting Tunnels (dev.nooktech.conveyor.SortingTunnelBlock; the user, 2026-11-08/10): a line of belts carrying east
 * along z 3 into a chest at its end, a tunnel at x 3 in it, a Motor at its first belt's side. Its right (looking east) is
 * south, z 4; its left north, z 2. What its lists name goes out at that side - into a chest there, onto a belt beside it
 * (running alongside or away), dropped with nothing there - and the rest rides through; held at its entrance while its
 * side cannot take it, and while redstone stops it, so nothing set aside passes; the Precision Sorting Tunnel matches as
 * the Precision Sorter does (Exact, tag entries).
 */
final class TunnelTests {
    private static final double ON_BELT = 1 + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05;
    private static final BlockPos TUNNEL = new BlockPos(3, 1, 3);
    private static final BlockPos RIGHT = new BlockPos(3, 1, 4);
    private static final BlockPos LEFT = new BlockPos(3, 1, 2);
    private static final BlockPos END = new BlockPos(6, 1, 3);

    private TunnelTests() {}

    static void register() {
        test("sorting_tunnel_pushes_right_and_left_and_lets_the_rest_ride_through", 300, TunnelTests::rightAndLeft);
        test("sorting_tunnel_sets_what_it_pushes_onto_a_belt_beside_it", 400, TunnelTests::ontoBelts);
        test("sorting_tunnel_drops_what_it_pushes_where_nothing_stands", 300, TunnelTests::drops);
        test("sorting_tunnel_set_to_exclude_sends_all_else_that_way", 300, TunnelTests::exclude);
        test("splitter_tunnel_s_sliders_keep_100_as_drawn", TunnelTests::splitShares);
        test("splitter_tunnel_s_even_button_splits_evenly_round_its_lock", TunnelTests::splitEven);
        test("precision_splitter_tunnel_in_turn_sends_its_shares_exactly", 600, TunnelTests::splitInTurn);
        test("splitter_tunnel_sends_each_item_one_of_its_ways_at_random", 600, TunnelTests::splitRandom);
        test("precision_splitter_tunnel_sends_a_run_one_way_at_a_time", 600, TunnelTests::splitRuns);
        test("splitter_tunnel_lets_go_what_it_drops_beside_it", 600, TunnelTests::splitDropsLetGo);
        test("splitter_tunnel_deals_what_a_sorting_tunnels_side_outlet_sets_onto_it", 600, TunnelTests::splitFromSideOutlet);
        test("splitter_tunnel_deals_what_is_set_down_or_dropped_onto_it", 400, TunnelTests::splitSetDown);
        test("sorting_tunnel_holds_at_its_entrance_what_its_side_cannot_take", 600, TunnelTests::held);
        test("sorting_tunnel_holds_for_a_cart_at_an_empty_rail_beside_it", 400, TunnelTests::heldForCart);
        test("splitter_tunnel_holds_for_a_cart_at_an_empty_rail_beside_it", 400, TunnelTests::splitHeldForCart);
        test("sorting_tunnel_stopped_by_redstone_lets_nothing_in", 400, TunnelTests::redstone);
        test("precision_sorting_tunnel_matches_as_the_precision_sorter", 400, TunnelTests::precision);
        test("sorting_tunnel_matches_as_the_item_sorter_and_has_no_switches", TunnelTests::itemTier);
        test("sorting_tunnel_takes_a_belts_place_clicked_onto_its_top", TunnelTests::replacesBelt);
        test("sorting_tunnel_takes_a_belts_place_only_where_the_belt_may_be_taken_and_the_tunnel_set", TunnelTests::replacesClaimed);
        test("sorting_tunnel_and_belt_hand_nothing_into_a_chest_in_a_claim_their_owner_may_not_break_in", 600, TunnelTests::claimedChests);
        test("a_strangers_motor_turns_no_belt_in_a_claim", 300, TunnelTests::strangersMotor);
        test("sorting_tunnel_joins_its_run_in_line_and_takes_drive_at_its_sides_as_a_belt", TunnelTests::joins);
        test("sorting_tunnel_laid_over_the_belt_its_motor_drives_keeps_the_line_running", 400, TunnelTests::overDrivenBelt);
        test("sorting_tunnel_keeps_its_lists_through_a_save", TunnelTests::saved);
        test("sorting_tunnel_over_a_belt_comes_off_it_and_leaves_the_belt", TunnelTests::comesOff);
        test("sorting_tunnel_s_item_never_says_it_covers_a_belt", TunnelTests::picked);
        test("sorting_tunnel_taken_up_by_the_wrench_leaves_its_belt", 20, TunnelTests::wrenched);
        test("sorting_tunnel_is_aimed_at_from_its_side_under_its_roof", TunnelTests::aimed);
        test("sorting_tunnel_opens_to_a_tunnel_in_hand_and_lays_one_on_crouching", TunnelTests::tunnelInHand);
    }

    private static BlockState belt(Direction facing) {
        return TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, facing);
    }

    private static BlockState tunnel(Block block, Direction facing) {
        return block.defaultBlockState().setValue(ConveyorBeltBlock.FACING, facing);
    }

    /** A Motor at {@code pos} with its shaft into {@code facing}, charged full. */
    private static MotorBlockEntity motor(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, facing));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        return motor;
    }

    /**
     * The line: belts east along z 3 from x 0 to 5, {@code block} (a tunnel) at x 3 in it, a chest at its end, its Motor
     * at its first belt's north side. The tunnel returned.
     */
    private static SortingTunnelBlockEntity line(GameTestHelper helper, Block block) {
        for (int x = 0; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 3), x == TUNNEL.getX() ? tunnel(block, Direction.EAST) : belt(Direction.EAST));
        }
        helper.setBlock(END, Blocks.CHEST);
        motor(helper, new BlockPos(0, 1, 2), Direction.SOUTH);
        return helper.getBlockEntity(TUNNEL, SortingTunnelBlockEntity.class);
    }

    /** {@code stack} set lying at {@code x} along the line's belts, still. */
    private static ItemEntity lying(GameTestHelper helper, ItemStack stack, double x) {
        Vec3 there = helper.absoluteVec(new Vec3(x, ON_BELT, 3.5));
        ItemEntity item = new ItemEntity(helper.getLevel(), there.x, there.y, there.z, stack, 0.0, 0.0, 0.0);
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    private static int in(GameTestHelper helper, BlockPos chest, Item item) {
        return countIn(helper.getBlockEntity(chest, ChestBlockEntity.class), item);
    }

    /** The items of {@code kind} lying in the block at {@code pos} (as found, not those in containers). */
    private static int lyingIn(GameTestHelper helper, BlockPos pos, Item kind) {
        int count = 0;
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)), ItemEntity::isAlive)) {
            if (item.getItem().is(kind)) {
                count += item.getItem().getCount();
            }
        }
        return count;
    }

    /**
     * Iron in its right list, gold in its left, a chest at each side: the iron goes into the right chest, the gold into the
     * left one, and cobblestone, which neither list names, rides through into the chest at the line's end. The five it
     * turned aside are counted to its owner, each once, the cobblestone not (TecStats#ITEMS_SORTED).
     */
    static void rightAndLeft(GameTestHelper helper) {
        SortingTunnelBlockEntity tunnel = line(helper, TecBlocks.SORTING_TUNNEL.get());
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        tunnel.setOwner(owner.getUUID());
        tunnel.rightList().setItem(0, new ItemStack(Items.IRON_INGOT));
        tunnel.leftList().setItem(4, new ItemStack(Items.GOLD_INGOT));
        helper.setBlock(RIGHT, Blocks.CHEST);
        helper.setBlock(LEFT, Blocks.CHEST);
        check(helper, tunnel.route(new ItemStack(Items.IRON_INGOT)) == Direction.SOUTH && tunnel.route(new ItemStack(Items.GOLD_INGOT)) == Direction.NORTH
                && tunnel.route(new ItemStack(Items.COBBLESTONE)) == null, "iron to its right (south), gold to its left (north), cobblestone along");
        lying(helper, new ItemStack(Items.IRON_INGOT, 3), 0.5);
        lying(helper, new ItemStack(Items.GOLD_INGOT, 2), 1.3);
        lying(helper, new ItemStack(Items.COBBLESTONE, 5), 2.1);
        helper.succeedWhen(() -> {
            check(helper, in(helper, RIGHT, Items.IRON_INGOT) == 3, "the iron into the right chest: " + in(helper, RIGHT, Items.IRON_INGOT));
            check(helper, in(helper, LEFT, Items.GOLD_INGOT) == 2, "the gold into the left chest: " + in(helper, LEFT, Items.GOLD_INGOT));
            check(helper, in(helper, END, Items.COBBLESTONE) == 5, "the cobblestone through, into the end chest: " + in(helper, END, Items.COBBLESTONE));
            check(helper, in(helper, END, Items.IRON_INGOT) + in(helper, END, Items.GOLD_INGOT) == 0, "nothing set aside rode through");
            check(helper, TecStats.value(owner, TecStats.ITEMS_SORTED) == 5, "the five turned aside counted to its owner, each once: "
                    + TecStats.value(owner, TecStats.ITEMS_SORTED));
        });
    }

    /**
     * Coal in its left list, the left set to Exclude, on the plain tunnel (the user, 2026-11-25: 「石炭だけ直進、それ以外は左へ」):
     * the cobblestone and the iron go into the left chest, the coal rides through into the chest at the line's end. Thrown
     * again, the switch is kept through a save; an empty list set to Exclude takes everything, the right before the left.
     */
    static void exclude(GameTestHelper helper) {
        SortingTunnelBlockEntity tunnel = line(helper, TecBlocks.SORTING_TUNNEL.get());
        tunnel.leftList().setItem(0, new ItemStack(Items.COAL));
        tunnel.toggleExclude(false);
        helper.setBlock(RIGHT, Blocks.CHEST);
        helper.setBlock(LEFT, Blocks.CHEST);
        check(helper, tunnel.excludes(false) && !tunnel.excludes(true), "its left set to Exclude, its right not");
        check(helper, tunnel.route(new ItemStack(Items.COAL)) == null && tunnel.route(new ItemStack(Items.COBBLESTONE)) == Direction.NORTH,
                "coal along, cobblestone to its left (north)");
        var saved = tunnel.saveWithoutMetadata(helper.getLevel().registryAccess());
        check(helper, saved.getBooleanOr("left_exclude", false) && !saved.getBooleanOr("right_exclude", true), "the switch saved: " + saved);
        lying(helper, new ItemStack(Items.COBBLESTONE, 4), 0.5);
        lying(helper, new ItemStack(Items.COAL, 3), 1.3);
        lying(helper, new ItemStack(Items.IRON_INGOT, 2), 2.1);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    check(helper, in(helper, LEFT, Items.COBBLESTONE) == 4 && in(helper, LEFT, Items.IRON_INGOT) == 2,
                            "all else into the left chest: " + in(helper, LEFT, Items.COBBLESTONE) + " cobblestone, " + in(helper, LEFT, Items.IRON_INGOT) + " iron");
                    check(helper, in(helper, END, Items.COAL) == 3, "the coal through: " + in(helper, END, Items.COAL));
                })
                .thenExecute(() -> {
                    tunnel.toggleExclude(true);
                    check(helper, tunnel.route(new ItemStack(Items.COAL)) == Direction.SOUTH && tunnel.route(new ItemStack(Items.DIRT)) == Direction.SOUTH,
                            "an empty right list set to Exclude takes everything, before the left");
                })
                .thenSucceed();
    }

    /**
     * The even split's button (the user, 2026-11-29: 「ロックかかってるときは残りの2つを同じ％に。ロックなしの時は33%ずつ（真ん中は
     * 34％）」), pressed through the menu as the screen sends it: with no lock 33, 34, 33; with one, its share kept and the
     * other two alike - the odd point to straight on where it is one of them, else to the left.
     */
    static void splitEven(GameTestHelper helper) {
        place(helper, TUNNEL, tunnel(TecBlocks.SPLITTER_TUNNEL.get(), Direction.EAST));
        SplitterTunnelBlockEntity tunnel = helper.getBlockEntity(TUNNEL, SplitterTunnelBlockEntity.class);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        var menu = new dev.nooktech.conveyor.SplitterTunnelMenu(0, player.getInventory(), tunnel);
        int left = SplitterTunnelBlockEntity.LEFT;
        int straight = SplitterTunnelBlockEntity.STRAIGHT;
        int right = SplitterTunnelBlockEntity.RIGHT;
        check(helper, menu.clickMenuButton(player, dev.nooktech.conveyor.SplitterTunnelMenu.BUTTON_EVEN), "the button is taken");
        check(helper, Arrays.equals(tunnel.shares(), new int[] {33, 34, 33}), "no lock: 33, 34, 33: " + Arrays.toString(tunnel.shares()));
        tunnel.setShare(left, 20);
        tunnel.pressLock(left);
        menu.clickMenuButton(player, dev.nooktech.conveyor.SplitterTunnelMenu.BUTTON_EVEN);
        check(helper, Arrays.equals(tunnel.shares(), new int[] {20, 40, 40}), "the left locked at 20: the other two 40 each: "
                + Arrays.toString(tunnel.shares()));
        check(helper, tunnel.lock() == left, "the lock kept");
        check(helper, Arrays.equals(SplitterTunnelBlockEntity.even(new int[] {30, 33, 37}, straight), new int[] {34, 33, 33}),
                "straight on locked at 33: the odd point to the left");
        check(helper, Arrays.equals(SplitterTunnelBlockEntity.even(new int[] {50, 25, 25}, right), new int[] {37, 38, 25}),
                "the right locked at 25: the odd point to straight on");
        check(helper, Arrays.equals(SplitterTunnelBlockEntity.even(new int[] {0, 0, 100}, right), new int[] {0, 0, 100}),
                "the right locked at 100: nothing left to share");
        helper.succeed();
    }

    /**
     * The sliders as the user drew them (2026-11-25): straight on takes all as it is set down; lowered, the right takes
     * what it gives (「真ん中を下げるとその分右が増える」); a side raised takes from straight on first, then the other side;
     * with a lock on one, the third alone gives or takes, and the locked one cannot be moved; one lock at most - another
     * pressed moves it there, the same pressed again lets it go. Its settings come through a save.
     */
    static void splitShares(GameTestHelper helper) {
        place(helper, TUNNEL, tunnel(TecBlocks.PRECISION_SPLITTER_TUNNEL.get(), Direction.EAST));
        SplitterTunnelBlockEntity tunnel = helper.getBlockEntity(TUNNEL, SplitterTunnelBlockEntity.class);
        int left = SplitterTunnelBlockEntity.LEFT;
        int straight = SplitterTunnelBlockEntity.STRAIGHT;
        int right = SplitterTunnelBlockEntity.RIGHT;
        check(helper, Arrays.equals(tunnel.shares(), new int[] {0, 100, 0}) && tunnel.lock() == SplitterTunnelBlockEntity.NO_LOCK,
                "set down: straight 100, no lock: " + Arrays.toString(tunnel.shares()));
        tunnel.setShare(straight, 60);
        check(helper, Arrays.equals(tunnel.shares(), new int[] {0, 60, 40}), "straight lowered, the right takes it: " + Arrays.toString(tunnel.shares()));
        tunnel.setShare(left, 70);
        check(helper, Arrays.equals(tunnel.shares(), new int[] {70, 0, 30}), "the left raised past straight's, the right gives the rest: "
                + Arrays.toString(tunnel.shares()));
        tunnel.pressLock(right);
        tunnel.setShare(left, 20);
        check(helper, Arrays.equals(tunnel.shares(), new int[] {20, 50, 30}), "the right locked, straight takes what the left gives: "
                + Arrays.toString(tunnel.shares()));
        tunnel.setShare(right, 90);
        tunnel.setShare(straight, 100);
        check(helper, Arrays.equals(tunnel.shares(), new int[] {0, 70, 30}), "the locked right stays, straight goes no higher than it leaves: "
                + Arrays.toString(tunnel.shares()));
        tunnel.pressLock(left);
        check(helper, tunnel.lock() == left, "another lock pressed moves it there: " + tunnel.lock());
        tunnel.pressLock(left);
        check(helper, tunnel.lock() == SplitterTunnelBlockEntity.NO_LOCK, "pressed again, let go");
        check(helper, Arrays.equals(SplitterTunnelBlockEntity.adjusted(new int[] {10, 80, 10}, straight, straight, 0), new int[] {10, 80, 10}),
                "the screen works the same out: a locked share is not moved");
        tunnel.setInTurn(true);
        tunnel.setBatch(16);
        var saved = tunnel.saveWithoutMetadata(helper.getLevel().registryAccess());
        check(helper, Arrays.equals(saved.getIntArray("split_shares").orElse(new int[0]), new int[] {0, 70, 30})
                && saved.getBooleanOr("split_in_turn", false) && saved.getIntOr("split_batch", 0) == 16, "its settings saved: " + saved);
        helper.succeed();
    }

    /** A splitter at x 3 of the line, chests at both its sides, set to the shares given; the tunnel returned. */
    private static SplitterTunnelBlockEntity splitLine(GameTestHelper helper, Block block, int left, int straight, int right) {
        SplitterTunnelBlockEntity tunnel = (SplitterTunnelBlockEntity) line(helper, block);
        helper.setBlock(RIGHT, Blocks.CHEST);
        helper.setBlock(LEFT, Blocks.CHEST);
        shares(helper, tunnel, left, straight, right);
        return tunnel;
    }

    /** {@code tunnel} set to the shares given, through its sliders and locks as a player sets them; no lock left on. */
    private static void shares(GameTestHelper helper, SplitterTunnelBlockEntity tunnel, int left, int straight, int right) {
        tunnel.pressLock(SplitterTunnelBlockEntity.LEFT);
        tunnel.setShare(SplitterTunnelBlockEntity.RIGHT, right);
        tunnel.pressLock(SplitterTunnelBlockEntity.RIGHT);
        tunnel.setShare(SplitterTunnelBlockEntity.LEFT, left);
        tunnel.pressLock(SplitterTunnelBlockEntity.RIGHT);
        check(helper, Arrays.equals(tunnel.shares(), new int[] {left, straight, right}), "set to " + left + "/" + straight + "/" + right
                + ": " + Arrays.toString(tunnel.shares()));
    }

    /**
     * The Sorting Tunnel's right outlet onto a Precision Splitter Tunnel beside it running away from it, south - in turn,
     * half to its left and half to its right, a chest at each of its sides and one past the belt after it, its own Motor
     * there (the self-check of 2026-11-28: what a side outlet set onto a splitter was never dealt, and all went straight
     * on): eight iron, coming as one stack, are dealt as they come in, four to each side, none straight on; the
     * cobblestone rides through the sorter into the line's end chest.
     */
    static void splitFromSideOutlet(GameTestHelper helper) {
        SortingTunnelBlockEntity sorter = line(helper, TecBlocks.SORTING_TUNNEL.get());
        sorter.rightList().setItem(0, new ItemStack(Items.IRON_INGOT));
        place(helper, RIGHT, tunnel(TecBlocks.PRECISION_SPLITTER_TUNNEL.get(), Direction.SOUTH));
        place(helper, new BlockPos(3, 1, 5), belt(Direction.SOUTH));
        motor(helper, new BlockPos(4, 1, 5), Direction.WEST);
        BlockPos straight = new BlockPos(3, 1, 6);
        BlockPos itsRight = new BlockPos(2, 1, 4); // facing south, its right is west
        BlockPos itsLeft = new BlockPos(4, 1, 4);
        helper.setBlock(straight, Blocks.CHEST);
        helper.setBlock(itsRight, Blocks.CHEST);
        helper.setBlock(itsLeft, Blocks.CHEST);
        SplitterTunnelBlockEntity splitter = helper.getBlockEntity(RIGHT, SplitterTunnelBlockEntity.class);
        shares(helper, splitter, 50, 0, 50);
        splitter.setInTurn(true);
        lying(helper, new ItemStack(Items.IRON_INGOT, 8), 0.5);
        lying(helper, new ItemStack(Items.COBBLESTONE), 1.5);
        helper.succeedWhen(() -> {
            check(helper, in(helper, itsRight, Items.IRON_INGOT) == 4 && in(helper, itsLeft, Items.IRON_INGOT) == 4,
                    "four iron to each of the splitter's sides: " + in(helper, itsLeft, Items.IRON_INGOT) + " left, "
                            + in(helper, itsRight, Items.IRON_INGOT) + " right, " + in(helper, straight, Items.IRON_INGOT) + " straight on");
            check(helper, in(helper, straight, Items.IRON_INGOT) == 0, "none straight on");
            check(helper, in(helper, END, Items.COBBLESTONE) == 1 && in(helper, END, Items.IRON_INGOT) == 0, "the cobblestone through the sorter");
        });
    }

    /**
     * A Splitter Tunnel all to its right (0 / 0 / 100), a chest at each side: two iron dropped onto it past its entrance,
     * and two cobblestone a Long Hopper outlet over it sets down into it, are dealt where they lie and go out at its right,
     * none on along (the self-check of 2026-11-28: what never came in from the belt before it went straight on, whatever
     * its shares).
     */
    static void splitSetDown(GameTestHelper helper) {
        splitLine(helper, TecBlocks.SPLITTER_TUNNEL.get(), 0, 0, 100);
        place(helper, new BlockPos(3, 4, 3), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(3, 3, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 3), TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState()
                .setValue(dev.nooktech.hopper.LongHopperOutletBlock.FACING, Direction.DOWN));
        helper.getBlockEntity(new BlockPos(3, 4, 3), dev.nooktech.hopper.LongHopperIntakeBlockEntity.class)
                .setItem(0, new ItemStack(Items.COBBLESTONE, 2));
        lying(helper, new ItemStack(Items.IRON_INGOT, 2), 3.3);
        helper.succeedWhen(() -> {
            check(helper, in(helper, RIGHT, Items.IRON_INGOT) == 2, "the iron dropped onto it out at its right: " + in(helper, RIGHT, Items.IRON_INGOT)
                    + ", " + in(helper, END, Items.IRON_INGOT) + " on along");
            check(helper, in(helper, RIGHT, Items.COBBLESTONE) == 2, "the cobblestone set down into it out at its right: "
                    + in(helper, RIGHT, Items.COBBLESTONE) + ", " + in(helper, END, Items.COBBLESTONE) + " on along");
            check(helper, in(helper, END, Items.IRON_INGOT) + in(helper, END, Items.COBBLESTONE) + in(helper, LEFT, Items.IRON_INGOT)
                    + in(helper, LEFT, Items.COBBLESTONE) == 0, "none on along, none to its left");
        });
    }

    /**
     * In turn, 30 / 50 / 20, one at a time: twenty cobblestone, coming as one stack, go 6 left, 10 straight on, 4 right -
     * exactly, the stack split as it was dealt. Dealt all three ways, it earns the player near it the quest book's
     * (TecTriggers#SPLIT_THREE_WAYS).
     */
    static void splitInTurn(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, TUNNEL);
        SplitterTunnelBlockEntity tunnel = splitLine(helper, TecBlocks.PRECISION_SPLITTER_TUNNEL.get(), 30, 50, 20);
        tunnel.setInTurn(true);
        lying(helper, new ItemStack(Items.COBBLESTONE, 20), 0.5);
        helper.succeedWhen(() -> {
            check(helper, in(helper, LEFT, Items.COBBLESTONE) == 6 && in(helper, END, Items.COBBLESTONE) == 10
                    && in(helper, RIGHT, Items.COBBLESTONE) == 4, "6 / 10 / 4: " + in(helper, LEFT, Items.COBBLESTONE) + " / "
                    + in(helper, END, Items.COBBLESTONE) + " / " + in(helper, RIGHT, Items.COBBLESTONE));
            check(helper, TecGameTests.earned(helper, near, TecTriggers.SPLIT_THREE_WAYS), "dealt all three ways: earned near it");
        });
    }

    /**
     * The plain splitter, half left and half right, none straight on: 32 cobblestone in a stack all go out at its sides,
     * some each way, none on along - each item dealt at random.
     */
    static void splitRandom(GameTestHelper helper) {
        splitLine(helper, TecBlocks.SPLITTER_TUNNEL.get(), 50, 0, 50);
        lying(helper, new ItemStack(Items.COBBLESTONE, 32), 0.5);
        helper.succeedWhen(() -> {
            int left = in(helper, LEFT, Items.COBBLESTONE);
            int right = in(helper, RIGHT, Items.COBBLESTONE);
            check(helper, left + right == 32 && left > 0 && right > 0 && in(helper, END, Items.COBBLESTONE) == 0,
                    "all 32 out at its sides, some each way: " + left + " left, " + right + " right, " + in(helper, END, Items.COBBLESTONE) + " on");
        });
    }

    /**
     * In turn, half left and half right, nothing at its sides: the eight cobblestone it drops there lie four a side, let go
     * once out of it - merging and despawning as any (the 2026-11-26 review: kept for good, they lay out of every hand's
     * and magnet's reach), with a dropped item's five minutes from there and not the game's ten (the user, 2026-12-22);
     * while it keeps them, on its belt, they may still be picked up. One dropped onto a pile let go long before keeps its
     * own five minutes, as on any pile.
     */
    static void splitDropsLetGo(GameTestHelper helper) {
        SplitterTunnelBlockEntity tunnel = splitLine(helper, TecBlocks.PRECISION_SPLITTER_TUNNEL.get(), 50, 0, 50);
        tunnel.setInTurn(true);
        helper.setBlock(RIGHT, Blocks.AIR);
        helper.setBlock(LEFT, Blocks.AIR);
        lying(helper, new ItemStack(Items.COBBLESTONE, 8), 0.5);
        boolean[] seenKept = {false};
        helper.onEachTick(() -> {
            for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), tunnel::keeps)) {
                seenKept[0] |= !item.hasPickUpDelay(); // a drop's own short delay aside
            }
        });
        ItemEntity[] dropped = {null};
        helper.startSequence().thenWaitUntil(() -> {
            check(helper, seenKept[0], "it kept them going their ways, and one kept could be picked up");
            check(helper, lyingIn(helper, LEFT, Items.COBBLESTONE) == 4 && lyingIn(helper, RIGHT, Items.COBBLESTONE) == 4,
                    "four dropped at each side: " + lyingIn(helper, LEFT, Items.COBBLESTONE) + " / " + lyingIn(helper, RIGHT, Items.COBBLESTONE));
            for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), ItemEntity::isAlive)) {
                check(helper, !item.getPersistentData().contains("nooktech_split") && item.getAge() != -32768 && !tunnel.keeps(item),
                        "each let go, out of it: " + item);
                int left = item.lifespan - item.getAge();
                check(helper, left > 0 && left <= 6000, "each let go has a dropped item's five minutes, no more: " + left + " ticks");
            }
        }).thenExecute(() -> {
            // the piles let go four minutes ago, and one more dropped onto one of them now
            List<ItemEntity> piles = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), ItemEntity::isAlive);
            for (ItemEntity pile : piles) {
                ((dev.nooktech.mixin.ItemEntityAccess) pile).nooktech$setAge(4800);
            }
            ItemEntity on = piles.get(0);
            dropped[0] = new ItemEntity(helper.getLevel(), on.getX(), on.getY(), on.getZ(), new ItemStack(Items.COBBLESTONE));
            dropped[0].setDeltaMovement(0.0, 0.0, 0.0);
            helper.getLevel().addFreshEntity(dropped[0]);
        }).thenIdle(40).thenExecute(() -> {
            List<ItemEntity> there = helper.getLevel().getEntitiesOfClass(ItemEntity.class, dropped[0].getBoundingBox().inflate(0.75), ItemEntity::isAlive);
            check(helper, !there.isEmpty() && lyingIn(helper, LEFT, Items.COBBLESTONE) + lyingIn(helper, RIGHT, Items.COBBLESTONE) == 9,
                    "the one dropped lies with the pile: " + there);
            for (ItemEntity pile : there) {
                int left = pile.lifespan - pile.getAge();
                check(helper, left > 5000, "a pile let go and dropped onto has the newcomer's time, as any pile: " + left + " ticks for " + pile.getItem());
            }
        }).thenSucceed();
    }

    /**
     * In turn, half left and half right, eight at a time: sixteen go eight each way; its Jade line says its shares. The
     * plain splitter has no runs: set on it, a run's length stays one.
     */
    static void splitRuns(GameTestHelper helper) {
        SplitterTunnelBlockEntity tunnel = splitLine(helper, TecBlocks.PRECISION_SPLITTER_TUNNEL.get(), 50, 0, 50);
        tunnel.setInTurn(true);
        tunnel.setBatch(8);
        check(helper, tunnel.batch() == 8 && tunnel.inTurn(), "eight at a time, in turn");
        List<Component> lines = new ArrayList<>();
        tunnel.readout(lines::add);
        check(helper, lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents t
                && t.getKey().equals("gui.nooktech.splitter_tunnel.shares")), "Jade says its shares: " + lines);
        lying(helper, new ItemStack(Items.COBBLESTONE, 16), 0.5);
        helper.succeedWhen(() -> check(helper, in(helper, LEFT, Items.COBBLESTONE) == 8 && in(helper, RIGHT, Items.COBBLESTONE) == 8,
                "eight each way: " + in(helper, LEFT, Items.COBBLESTONE) + " left, " + in(helper, RIGHT, Items.COBBLESTONE) + " right"));
    }

    /**
     * Its right a belt running alongside it the same way, into a chest; its left a belt running away from it, north, into a
     * chest of its own (its own Motor): the iron is set onto the one beside it and carried into its chest, the gold onto
     * the one running away and carried into its - a belt beside it running any way but into it takes what it puts out.
     */
    static void ontoBelts(GameTestHelper helper) {
        SortingTunnelBlockEntity tunnel = line(helper, TecBlocks.SORTING_TUNNEL.get());
        tunnel.rightList().setItem(0, new ItemStack(Items.IRON_INGOT));
        tunnel.leftList().setItem(0, new ItemStack(Items.GOLD_INGOT));
        for (int x = 2; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 4), belt(Direction.EAST));
        }
        BlockPos alongside = new BlockPos(6, 1, 4);
        helper.setBlock(alongside, Blocks.CHEST);
        place(helper, LEFT, belt(Direction.NORTH));
        place(helper, new BlockPos(3, 1, 1), belt(Direction.NORTH));
        BlockPos away = new BlockPos(3, 1, 0);
        helper.setBlock(away, Blocks.CHEST);
        motor(helper, new BlockPos(2, 1, 1), Direction.EAST);
        lying(helper, new ItemStack(Items.IRON_INGOT, 4), 0.5);
        lying(helper, new ItemStack(Items.GOLD_INGOT, 2), 1.4);
        lying(helper, new ItemStack(Items.COBBLESTONE), 2.2);
        helper.succeedWhen(() -> {
            check(helper, in(helper, alongside, Items.IRON_INGOT) == 4, "the iron onto the belt alongside, into its chest: "
                    + in(helper, alongside, Items.IRON_INGOT));
            check(helper, in(helper, away, Items.GOLD_INGOT) == 2, "the gold onto the belt running away, into its chest: " + in(helper, away, Items.GOLD_INGOT));
            check(helper, in(helper, END, Items.COBBLESTONE) == 1, "the cobblestone through");
        });
    }

    /** Nothing at its right: the iron it puts out there is dropped there, on the ground beside it, and rides no further. */
    static void drops(GameTestHelper helper) {
        SortingTunnelBlockEntity tunnel = line(helper, TecBlocks.SORTING_TUNNEL.get());
        tunnel.rightList().setItem(0, new ItemStack(Items.IRON_INGOT));
        lying(helper, new ItemStack(Items.IRON_INGOT, 2), 0.5);
        lying(helper, new ItemStack(Items.COBBLESTONE), 1.5);
        helper.succeedWhen(() -> {
            check(helper, lyingIn(helper, RIGHT, Items.IRON_INGOT) == 2, "the iron dropped beside it: " + lyingIn(helper, RIGHT, Items.IRON_INGOT));
            check(helper, in(helper, END, Items.COBBLESTONE) == 1 && in(helper, END, Items.IRON_INGOT) == 0, "the cobblestone through, no iron");
            for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(RIGHT)))) {
                check(helper, item.onGround(), "the iron lies on the ground there, fallen");
            }
        });
    }

    /**
     * A stone block at its right: the iron for that side waits at its entrance, on the belt before it, and cobblestone
     * behind it waits with it - nothing comes in while its entrance is held, Jade saying why; the stone taken away, the iron
     * is dropped there and the cobblestone rides on into the chest. Then a full chest at its left: the gold for it waits
     * the same way until the chest is emptied, and goes in.
     */
    static void held(GameTestHelper helper) {
        SortingTunnelBlockEntity tunnel = line(helper, TecBlocks.SORTING_TUNNEL.get());
        tunnel.rightList().setItem(0, new ItemStack(Items.IRON_INGOT));
        tunnel.leftList().setItem(0, new ItemStack(Items.GOLD_INGOT));
        helper.setBlock(RIGHT, Blocks.STONE);
        helper.setBlock(LEFT, Blocks.CHEST);
        ChestBlockEntity left = helper.getBlockEntity(LEFT, ChestBlockEntity.class);
        for (int i = 0; i < left.getContainerSize(); i++) {
            left.setItem(i, new ItemStack(Items.DIRT, 64));
        }
        ItemEntity iron = lying(helper, new ItemStack(Items.IRON_INGOT), 1.2);
        lying(helper, new ItemStack(Items.COBBLESTONE), 0.4);
        double entrance = helper.absoluteVec(new Vec3(TUNNEL.getX(), 0, 0)).x;
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, tunnel.hold() == SortingTunnelBlockEntity.Hold.RIGHT, "the entrance held for the right side: " + tunnel.hold()))
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, iron.isAlive() && iron.getX() < entrance && iron.getX() > entrance - 0.5,
                            "the iron waits before the entrance: " + (iron.getX() - entrance));
                    check(helper, in(helper, END, Items.COBBLESTONE) == 0, "the cobblestone behind it waits too");
                    check(helper, tunnel.waiting().is(Items.IRON_INGOT), "it says what waits: " + tunnel.waiting());
                    List<String> lines = readout(tunnel);
                    check(helper, lines.getFirst().equals("gui.nooktech.sorting_tunnel.waiting.right")
                            && lines.contains("gui.nooktech.sorting_tunnel.right_list") && lines.contains("gui.nooktech.sorting_tunnel.left_list"),
                            "Jade says why, then its lists: " + lines);
                    helper.setBlock(RIGHT, Blocks.AIR);
                })
                .thenWaitUntil(() -> {
                    check(helper, lyingIn(helper, RIGHT, Items.IRON_INGOT) == 1, "the stone gone, the iron dropped there");
                    check(helper, in(helper, END, Items.COBBLESTONE) == 1, "and the cobblestone through");
                })
                .thenExecute(() -> lying(helper, new ItemStack(Items.GOLD_INGOT, 3), 0.5))
                .thenWaitUntil(() -> check(helper, tunnel.hold() == SortingTunnelBlockEntity.Hold.LEFT, "the full chest holds the gold: " + tunnel.hold()))
                .thenIdle(30)
                .thenExecute(() -> {
                    check(helper, in(helper, LEFT, Items.GOLD_INGOT) == 0 && in(helper, END, Items.GOLD_INGOT) == 0, "the gold waits, nowhere else");
                    left.setItem(0, ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> check(helper, in(helper, LEFT, Items.GOLD_INGOT) == 3 && tunnel.hold() == SortingTunnelBlockEntity.Hold.NONE,
                        "room made, the gold goes in: " + in(helper, LEFT, Items.GOLD_INGOT)))
                .thenSucceed();
    }

    /**
     * A rail at its right with no cart on it (r24 review, CX-04 / GM-02): the iron for that side waits before its entrance,
     * none let in to wait at the rail's edge; a chest minecart come onto the rail, the iron goes into it.
     */
    static void heldForCart(GameTestHelper helper) {
        SortingTunnelBlockEntity tunnel = line(helper, TecBlocks.SORTING_TUNNEL.get());
        tunnel.rightList().setItem(0, new ItemStack(Items.IRON_INGOT));
        helper.setBlock(RIGHT, Blocks.RAIL);
        ItemEntity iron = lying(helper, new ItemStack(Items.IRON_INGOT, 2), 1.2);
        waitsForCart(helper, tunnel, iron);
    }

    /** The same for a Splitter Tunnel set all to its right, whose kept items would never be let go there. */
    static void splitHeldForCart(GameTestHelper helper) {
        SplitterTunnelBlockEntity tunnel = splitLine(helper, TecBlocks.SPLITTER_TUNNEL.get(), 0, 0, 100);
        helper.setBlock(RIGHT, Blocks.RAIL);
        ItemEntity iron = lying(helper, new ItemStack(Items.IRON_INGOT, 2), 1.2);
        waitsForCart(helper, tunnel, iron);
    }

    private static void waitsForCart(GameTestHelper helper, SortingTunnelBlockEntity tunnel, ItemEntity iron) {
        double entrance = helper.absoluteVec(new Vec3(TUNNEL.getX(), 0, 0)).x;
        net.minecraft.world.entity.vehicle.minecart.MinecartChest[] cart = new net.minecraft.world.entity.vehicle.minecart.MinecartChest[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, tunnel.hold() == SortingTunnelBlockEntity.Hold.RIGHT, "the entrance held for the rail: " + tunnel.hold()))
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, iron.isAlive() && iron.getX() < entrance, "the iron waits before the entrance: " + (iron.getX() - entrance));
                    cart[0] = helper.spawn(net.minecraft.world.entity.EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(RIGHT));
                    TecGameTests.afterTest(helper, cart[0]::discard);
                })
                .thenWaitUntil(() -> check(helper, countIn(cart[0], Items.IRON_INGOT) == 2 && tunnel.hold() == SortingTunnelBlockEntity.Hold.NONE,
                        "a cart come, the iron into it: " + countIn(cart[0], Items.IRON_INGOT)))
                .thenExecute(() -> check(helper, lyingIn(helper, RIGHT, Items.IRON_INGOT) == 0, "none left on the rail"))
                .thenSucceed();
    }

    /**
     * The tunnel and the line's last belt set down by a stranger, the chest at the tunnel's right and the one at the end
     * in a claim they may not break in (the user, 2026-11-11, on r1 T1-COD-002: as the Long Hopper keeps to claims): the
     * iron for the right is held at the entrance, as before a full chest, the cobblestone waits at the end, and neither
     * chest takes anything. Owned by the claim's owner, both go in.
     */
    static void claimedChests(GameTestHelper helper) {
        SortingTunnelBlockEntity tunnel = line(helper, TecBlocks.SORTING_TUNNEL.get());
        tunnel.rightList().setItem(0, new ItemStack(Items.IRON_INGOT));
        helper.setBlock(RIGHT, Blocks.CHEST);
        ConveyorBeltBlockEntity last = helper.getBlockEntity(new BlockPos(5, 1, 3), ConveyorBeltBlockEntity.class);
        java.util.UUID stranger = java.util.UUID.randomUUID();
        java.util.UUID owner = java.util.UUID.randomUUID();
        tunnel.setOwner(stranger);
        last.setOwner(stranger);
        java.util.Set<BlockPos> claimed = java.util.Set.of(helper.absolutePos(RIGHT), helper.absolutePos(END));
        java.util.function.Consumer<net.neoforged.neoforge.event.level.block.BreakBlockEvent> claim = event -> {
            if (claimed.contains(event.getPos()) && (event.getPlayer() == null || !owner.equals(event.getPlayer().getUUID()))) {
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, claim);
        TecGameTests.afterTest(helper, () -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(claim));
        lying(helper, new ItemStack(Items.IRON_INGOT, 3), 0.5);
        lying(helper, new ItemStack(Items.COBBLESTONE, 5), 4.2);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, tunnel.hold() == SortingTunnelBlockEntity.Hold.RIGHT, "the iron held for the claimed right: " + tunnel.hold()))
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, in(helper, RIGHT, Items.IRON_INGOT) == 0 && in(helper, END, Items.COBBLESTONE) == 0,
                            "neither claimed chest takes anything: " + in(helper, RIGHT, Items.IRON_INGOT) + ", " + in(helper, END, Items.COBBLESTONE));
                    int waiting = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(5, 1, 3))).inflate(0.5),
                            e -> e.getItem().is(Items.COBBLESTONE)).stream().mapToInt(e -> e.getItem().getCount()).sum();
                    check(helper, waiting == 5, "the cobblestone waits at the end: " + waiting);
                    tunnel.setOwner(owner);
                    last.setOwner(owner);
                    lying(helper, new ItemStack(Items.COBBLESTONE, 1), 4.2);
                })
                .thenWaitUntil(() -> check(helper, in(helper, RIGHT, Items.IRON_INGOT) == 3 && in(helper, END, Items.COBBLESTONE) == 6,
                        "the owner's, both go in: " + in(helper, RIGHT, Items.IRON_INGOT) + ", " + in(helper, END, Items.COBBLESTONE)))
                .thenSucceed();
    }

    /** Its readout's lines, by their keys. */
    private static List<String> readout(SortingTunnelBlockEntity tunnel) {
        List<String> keys = new ArrayList<>();
        tunnel.readout(line -> keys.add(key(line)));
        return keys;
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents t ? t.getKey() : text.getString();
    }

    /**
     * A redstone block over it: its entrance shut, so cobblestone - which it would let ride through - waits on the belt
     * before it, Jade saying it is stopped; the signal gone, the cobblestone rides on into the chest.
     */
    static void redstone(GameTestHelper helper) {
        SortingTunnelBlockEntity tunnel = line(helper, TecBlocks.SORTING_TUNNEL.get());
        helper.setBlock(TUNNEL.above(), Blocks.REDSTONE_BLOCK);
        lying(helper, new ItemStack(Items.COBBLESTONE, 2), 0.5);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, tunnel.hold() == SortingTunnelBlockEntity.Hold.STOPPED, "redstone stops it: " + tunnel.hold()))
                .thenIdle(60)
                .thenExecute(() -> {
                    check(helper, in(helper, END, Items.COBBLESTONE) == 0, "nothing comes in while it is stopped");
                    check(helper, readout(tunnel).getFirst().equals("gui.nooktech.sorting_tunnel.stopped"), "Jade says it is stopped: " + readout(tunnel));
                    helper.setBlock(TUNNEL.above(), Blocks.AIR);
                })
                .thenWaitUntil(() -> check(helper, in(helper, END, Items.COBBLESTONE) == 2, "let go, the cobblestone rides through"))
                .thenSucceed();
    }

    /**
     * The Precision Sorting Tunnel: in its right list a stick named "Marked", in its left a tag entry for planks. With
     * Exact on, a plain stick is not the marked one and rides through, the marked one goes right - as the Precision
     * Sorter's own matching has it (Nookworks' SorterSettings); birch planks, in the planks tag, go left. Exact off, the
     * plain stick goes right too.
     */
    static void precision(GameTestHelper helper) {
        SortingTunnelBlockEntity tunnel = line(helper, TecBlocks.PRECISION_SORTING_TUNNEL.get());
        ItemStack marked = new ItemStack(Items.STICK);
        marked.set(DataComponents.CUSTOM_NAME, Component.literal("Marked"));
        tunnel.rightList().setItem(0, marked.copy());
        tunnel.leftList().setItem(0, SorterTags.entry(new ItemStack(Items.OAK_PLANKS), ItemTags.PLANKS));
        tunnel.toggleExact();
        check(helper, tunnel.exact(), "its Exact switch on");
        SorterSettings precise = new SorterSettings();
        precise.toggle(SorterSettings.MATCH_COMPONENTS);
        ItemStack plain = new ItemStack(Items.STICK);
        check(helper, tunnel.route(plain) == null && !precise.matches(plain, marked), "a plain stick is not the marked one, Exact on: as the sorter");
        check(helper, tunnel.route(marked) == Direction.SOUTH && precise.matches(marked, marked), "the marked one goes right");
        check(helper, tunnel.route(new ItemStack(Items.BIRCH_PLANKS)) == Direction.NORTH, "birch planks, in the tag, go left");
        check(helper, tunnel.route(new ItemStack(Items.OAK_LOG)) == null, "a log, in no list, rides through");
        helper.setBlock(RIGHT, Blocks.CHEST);
        helper.setBlock(LEFT, Blocks.CHEST);
        lying(helper, plain.copyWithCount(2), 0.5);
        lying(helper, marked.copyWithCount(3), 1.2);
        lying(helper, new ItemStack(Items.BIRCH_PLANKS, 4), 2.0);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    check(helper, in(helper, RIGHT, Items.STICK) == 3, "the marked sticks right: " + in(helper, RIGHT, Items.STICK));
                    check(helper, in(helper, END, Items.STICK) == 2, "the plain sticks through: " + in(helper, END, Items.STICK));
                    check(helper, in(helper, LEFT, Items.BIRCH_PLANKS) == 4, "the planks left: " + in(helper, LEFT, Items.BIRCH_PLANKS));
                })
                .thenExecute(() -> {
                    tunnel.toggleExact();
                    check(helper, !tunnel.exact() && tunnel.route(plain) == Direction.SOUTH && new SorterSettings().matches(plain, marked),
                            "Exact off, a plain stick matches the marked one, as the sorter");
                })
                .thenSucceed();
    }

    /**
     * The Sorting Tunnel matches as the Item Sorter does: the same item, components aside - a renamed stick catches a plain
     * one - nine to a list (both tunnels'); it has no Exact switch to throw.
     */
    static void itemTier(GameTestHelper helper) {
        helper.setBlock(TUNNEL, tunnel(TecBlocks.SORTING_TUNNEL.get(), Direction.EAST));
        SortingTunnelBlockEntity tunnel = helper.getBlockEntity(TUNNEL, SortingTunnelBlockEntity.class);
        ItemStack marked = new ItemStack(Items.STICK);
        marked.set(DataComponents.CUSTOM_NAME, Component.literal("Marked"));
        tunnel.rightList().setItem(0, marked);
        tunnel.toggleExact();
        check(helper, !tunnel.exact(), "no Exact switch on the Sorting Tunnel");
        check(helper, tunnel.route(new ItemStack(Items.STICK)) == Direction.SOUTH, "a plain stick matches a renamed one, as the Item Sorter's");
        check(helper, SortingTunnelBlockEntity.LIST == 9 && tunnel.tier() == dev.nookworks.sorter.SorterTier.ITEM
                && ((SortingTunnelBlock) TecBlocks.PRECISION_SORTING_TUNNEL.get()).tier == dev.nookworks.sorter.SorterTier.PRECISION,
                "nine to a list, the Item Sorter's filter; the two tunnels the two sorters' tiers");
        check(helper, tunnel.leftList().getContainerSize() == SortingTunnelBlockEntity.LIST, "a list holds nine: " + tunnel.leftList().getContainerSize());
        helper.succeed();
    }

    /**
     * Its item clicked onto a flat belt's top: the tunnel is laid over that belt, facing as it did, joined in its line, and
     * covers it - no belt given back (the belt stays under it, left when it comes off: comesOff).
     */
    static void replacesBelt(GameTestHelper helper) {
        for (int x = 1; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 2), belt(Direction.EAST));
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(TecItems.SORTING_TUNNEL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 2));
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
        BlockState state = helper.getBlockState(new BlockPos(2, 1, 2));
        check(helper, state.is(TecBlocks.SORTING_TUNNEL.get()) && state.getValue(ConveyorBeltBlock.FACING) == Direction.EAST,
                "the tunnel in the belt's place, facing as it did: " + state);
        check(helper, !state.getValue(ConveyorBeltBlock.HEAD) && !state.getValue(ConveyorBeltBlock.TAIL), "joined in its line both ways");
        ConveyorBeltBlockEntity first = helper.getBlockEntity(new BlockPos(1, 1, 2), ConveyorBeltBlockEntity.class);
        check(helper, first.run(helper.getLevel()).size() == 4, "one run still, through the tunnel: " + first.run(helper.getLevel()).size());
        check(helper, helper.getBlockEntity(new BlockPos(2, 1, 2), SortingTunnelBlockEntity.class).overBelt(), "it covers the belt");
        helper.runAfterDelay(2, () -> {
            check(helper, player.getInventory().countItem(TecItems.SORTING_TUNNEL.get()) == 0 && player.getInventory().countItem(TecItems.CONVEYOR_BELT.get()) == 0,
                    "the tunnel used, no belt given back: it is under the tunnel");
            helper.succeed();
        });
    }

    /**
     * Clicked onto a belt where a claim keeps the belt from being taken up (r1 T1-CMP-003), or the tunnel from being set
     * there (T1-COD-005: the place event refused after, the belt and tunnel were put back and the belt given back kept -
     * a belt more each time), or where a claim mod lets the question asked before go and refuses the event after (the r1
     * subagent review): nothing changes - the belt stands, the tunnel kept, no belt given, then or a tick later. Let, the
     * tunnel goes in over the belt, which it covers.
     */
    static void replacesClaimed(GameTestHelper helper) {
        for (int x = 1; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 2), belt(Direction.EAST));
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 2));
        java.util.function.Consumer<net.neoforged.neoforge.event.level.block.BreakBlockEvent> noTaking = event -> {
            if (event.getPos().equals(at)) {
                event.setCanceled(true);
            }
        };
        java.util.function.Consumer<net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent> noSetting = event -> {
            if (event.getPos().equals(at)) {
                event.setCanceled(true);
            }
        };
        java.util.function.Consumer<net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent> noSettingAfter = event -> {
            if (event.getPos().equals(at) && !dev.nookworks.feature.Permission.asking()) {
                event.setCanceled(true); // the real event only, not the question asked before
            }
        };
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        String[] why = {"the belt may not be taken", "the tunnel may not be set", "the place event refused after"};
        Runnable[] tries = new Runnable[3];
        for (int i = 0; i < 3; i++) {
            int refused = i;
            tries[i] = () -> {
                ItemStack stack = new ItemStack(TecItems.SORTING_TUNNEL.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                Object listener = refused == 0 ? noTaking : refused == 1 ? noSetting : noSettingAfter;
                if (refused == 0) {
                    bus.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, noTaking);
                } else {
                    bus.addListener(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent.class, refused == 1 ? noSetting : noSettingAfter);
                }
                try {
                    stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
                } finally {
                    bus.unregister(listener);
                }
            };
        }
        var sequence = helper.startSequence();
        for (int i = 0; i < 3; i++) {
            int refused = i;
            sequence.thenExecute(tries[i]).thenIdle(3).thenExecute(() -> {
                check(helper, helper.getBlockState(new BlockPos(2, 1, 2)).is(TecBlocks.CONVEYOR_BELT.get()), why[refused] + ": the belt stands");
                check(helper, player.getInventory().countItem(TecItems.SORTING_TUNNEL.get()) == 1
                        && player.getInventory().countItem(TecItems.CONVEYOR_BELT.get()) == 0, why[refused] + ": the tunnel kept, no belt given: "
                        + player.getInventory().countItem(TecItems.CONVEYOR_BELT.get()));
                check(helper, lying(helper, new BlockPos(2, 1, 2), TecItems.CONVEYOR_BELT.get()) == 0, why[refused] + ": nor any belt dropped");
            });
        }
        sequence.thenExecute(() -> {
            ItemStack stack = new ItemStack(TecItems.SORTING_TUNNEL.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
        }).thenIdle(3).thenExecute(() -> check(helper, helper.getBlockState(new BlockPos(2, 1, 2)).is(TecBlocks.SORTING_TUNNEL.get())
                && helper.getBlockEntity(new BlockPos(2, 1, 2), SortingTunnelBlockEntity.class).overBelt()
                && player.getInventory().countItem(TecItems.CONVEYOR_BELT.get()) == 0, "let, the tunnel goes in over the belt, none given"))
                .thenSucceed();
    }

    /**
     * A belt line set down by its owner inside their claim, a Motor of a stranger's against its first belt from outside
     * (the r1 subagent review: with belts keeping owners as Nookworks' Owned blocks, Nookworks' rule asked whether the
     * belt's owner could break the Motor's cell - yes, outside the claim - and the stranger's Motor turned the claimed line,
     * or jammed it against the owner's): the line does not turn; the Motor its owner's, it does.
     */
    static void strangersMotor(GameTestHelper helper) {
        line(helper, TecBlocks.SORTING_TUNNEL.get());
        java.util.UUID owner = java.util.UUID.randomUUID();
        java.util.Set<BlockPos> claimed = new java.util.HashSet<>();
        for (int x = 0; x <= 5; x++) {
            helper.getBlockEntity(new BlockPos(x, 1, 3), ConveyorBeltBlockEntity.class).setOwner(owner);
            claimed.add(helper.absolutePos(new BlockPos(x, 1, 3)));
        }
        MotorBlockEntity motor = helper.getBlockEntity(new BlockPos(0, 1, 2), MotorBlockEntity.class);
        motor.setOwner(java.util.UUID.randomUUID());
        java.util.function.Consumer<net.neoforged.neoforge.event.level.block.BreakBlockEvent> claim = event -> {
            if (claimed.contains(event.getPos()) && (event.getPlayer() == null || !owner.equals(event.getPlayer().getUUID()))) {
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, claim);
        TecGameTests.afterTest(helper, () -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(claim));
        ItemEntity item = lying(helper, new ItemStack(Items.COBBLESTONE), 0.5);
        double start = item.getX();
        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    check(helper, item.isAlive() && Math.abs(item.getX() - start) < 0.2 && in(helper, END, Items.COBBLESTONE) == 0,
                            "a stranger's Motor turns no claimed belt: moved " + (item.getX() - start));
                    motor.setOwner(owner);
                })
                .thenWaitUntil(() -> check(helper, in(helper, END, Items.COBBLESTONE) == 1, "its owner's Motor turns it: the cobblestone through"))
                .thenSucceed();
    }

    /**
     * A belt running into its side is not joined to it (it would hand into an outlet): its run stops there, against the
     * tunnel's side. A drive meets its sides as a belt's (the user, 2026-11-29) - not its floor, with no Bevel Gearbox
     * under it - and a Motor at its right has the belt's bearing housing drawn there; it lies flat, with no stand.
     */
    static void joins(GameTestHelper helper) {
        place(helper, new BlockPos(2, 1, 3), belt(Direction.EAST));
        place(helper, TUNNEL, tunnel(TecBlocks.SORTING_TUNNEL.get(), Direction.EAST));
        place(helper, new BlockPos(4, 1, 3), belt(Direction.EAST));
        place(helper, new BlockPos(3, 1, 1), belt(Direction.SOUTH));
        place(helper, LEFT, belt(Direction.SOUTH));
        var level = helper.getLevel();
        BlockPos side = helper.absolutePos(LEFT);
        check(helper, ConveyorBeltBlock.next(level, level.getBlockState(side), side) == null, "a belt running into its side is not joined to it");
        ConveyorBeltBlockEntity behind = helper.getBlockEntity(new BlockPos(2, 1, 3), ConveyorBeltBlockEntity.class);
        check(helper, behind.run(level).size() == 3, "the line through it is one run of three: " + behind.run(level).size());
        SortingTunnelBlockEntity tunnel = helper.getBlockEntity(TUNNEL, SortingTunnelBlockEntity.class);
        check(helper, tunnel.drivenFrom(Direction.NORTH) && tunnel.drivenFrom(Direction.SOUTH) && !tunnel.drivenFrom(Direction.DOWN),
                "a drive meets its sides, as a belt's, and not its floor with no gearbox under it");
        check(helper, !tunnel.drivenFrom(Direction.EAST) && !tunnel.drivenFrom(Direction.WEST), "nor its ends");
        helper.setBlock(RIGHT, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.NORTH));
        place(helper, TUNNEL, helper.getBlockState(TUNNEL));
        BlockState state = helper.getBlockState(TUNNEL);
        check(helper, state.getValue(ConveyorBeltBlock.RIGHT_DRIVE) && !state.getValue(ConveyorBeltBlock.LEFT_DRIVE)
                && !state.getValue(ConveyorBeltBlock.STAND) && state.getValue(ConveyorBeltBlock.SLOPE) == ConveyorBeltBlock.Slope.FLAT
                && state.getValue(ConveyorBeltBlock.CORNER) == ConveyorBeltBlock.Corner.NONE, "flat, straight, the housing at its right: " + state);
        check(helper, tunnel.driveAt(Direction.SOUTH) && !tunnel.driveAt(Direction.NORTH), "its right outlet closed by the drive, its left open");
        helper.succeed();
    }

    /**
     * The user's line (2026-11-29: 「モーターとつながっているコンベアの上に仕分け機をおくと、コンベア自体が止まる」): belts east,
     * their Motor at the side of the fourth, and the tunnel laid over that belt with its item. The Motor goes on turning
     * the line through the tunnel - the cobblestone rides through into the chest at its end. The iron its right list
     * names waits before its entrance: the Motor's housing closes that outlet, as a block standing there would.
     */
    static void overDrivenBelt(GameTestHelper helper) {
        for (int x = 0; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        helper.setBlock(END, Blocks.CHEST);
        motor(helper, RIGHT, Direction.NORTH);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(TecItems.SORTING_TUNNEL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(TUNNEL);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
        SortingTunnelBlockEntity tunnel = helper.getBlockEntity(TUNNEL, SortingTunnelBlockEntity.class);
        check(helper, tunnel.overBelt() && helper.getBlockState(TUNNEL).getValue(ConveyorBeltBlock.RIGHT_DRIVE),
                "the tunnel over the Motor's belt, the housing at its right: " + helper.getBlockState(TUNNEL));
        tunnel.rightList().setItem(0, new ItemStack(Items.IRON_INGOT));
        lying(helper, new ItemStack(Items.COBBLESTONE, 2), 1.2);
        double entrance = helper.absoluteVec(new Vec3(TUNNEL.getX(), 0, 0)).x;
        ItemEntity[] iron = new ItemEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, in(helper, END, Items.COBBLESTONE) == 2, "the Motor turns the line through the tunnel: the cobblestone through"))
                .thenExecute(() -> iron[0] = lying(helper, new ItemStack(Items.IRON_INGOT), 0.5))
                .thenWaitUntil(() -> check(helper, tunnel.hold() == SortingTunnelBlockEntity.Hold.RIGHT, "the iron held for the closed right outlet: " + tunnel.hold()))
                .thenIdle(30)
                .thenExecute(() -> {
                    check(helper, iron[0].isAlive() && iron[0].getX() < entrance && iron[0].getX() > entrance - 0.5,
                            "the iron waits before the entrance: " + (iron[0].getX() - entrance));
                    check(helper, in(helper, END, Items.IRON_INGOT) == 0 && lyingIn(helper, RIGHT, Items.IRON_INGOT) == 0, "and goes nowhere else");
                })
                .thenSucceed();
    }

    /** Its lists, its Exact switch, its redstone mode and whether it covers a belt saved and loaded as they were. */
    static void saved(GameTestHelper helper) {
        helper.setBlock(TUNNEL, tunnel(TecBlocks.PRECISION_SORTING_TUNNEL.get(), Direction.EAST));
        SortingTunnelBlockEntity tunnel = helper.getBlockEntity(TUNNEL, SortingTunnelBlockEntity.class);
        tunnel.rightList().setItem(8, new ItemStack(Items.IRON_INGOT));
        tunnel.leftList().setItem(3, SorterTags.modEntry(new ItemStack(Items.DIRT)));
        tunnel.toggleExact();
        tunnel.setRedstoneMode(dev.nookworks.machine.RedstoneMode.WITH_SIGNAL);
        tunnel.setOverBelt(true);
        SortingTunnelBlockEntity loaded = SaveTests.reload(helper, TUNNEL, SortingTunnelBlockEntity.class);
        check(helper, loaded.rightList().getItem(8).is(Items.IRON_INGOT) && "minecraft".equals(SorterTags.modOf(loaded.leftList().getItem(3)))
                && loaded.exact() && loaded.redstoneMode() == dev.nookworks.machine.RedstoneMode.WITH_SIGNAL, "kept: its lists, Exact and redstone mode");
        check(helper, loaded.overBelt(), "and that it covers a belt");
        helper.succeed();
    }

    /** The items lying round {@code pos}, counted by item. */
    /**
     * What lies dropped at {@code pos}, the tick it fell: half a block round it (a block and a half took in, once, what
     * the arena beside dropped - the tunnel test failed once in many runs, 2026-11-15).
     */
    private static int lying(GameTestHelper helper, BlockPos pos, Item item) {
        int count = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(0.5))) {
            count += entity.getItem().is(item) ? entity.getItem().getCount() : 0;
        }
        return count;
    }

    /**
     * Laid over a belt and broken by a player, a tunnel comes off it: a plain belt left in its place, facing as it did, its
     * run whole, the tunnel dropped and no belt (the user, 2026-11-14: 「壊すと、コンベアごと壊れちゃうのが少しストレス」).
     * Set on its own and broken, it goes whole. Laid over a belt and gone by no player's hand (destroyed as an explosion
     * would), the belt it covered drops with it: nothing gained or lost either way.
     */
    static void comesOff(GameTestHelper helper) {
        for (int x = 1; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 2), belt(Direction.EAST));
        }
        // the third inside the arena (it stood at z 8, past its edge, where the next test's arena may stand: with the Large
        // Quarry's tests added, the full run put one there and its belt was gone)
        place(helper, new BlockPos(5, 1, 5), belt(Direction.EAST));
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        for (BlockPos at : List.of(new BlockPos(2, 1, 2), new BlockPos(5, 1, 5))) {
            ItemStack stack = new ItemStack(TecItems.SORTING_TUNNEL.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos abs = helper.absolutePos(at);
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
            check(helper, helper.getBlockEntity(at, SortingTunnelBlockEntity.class).overBelt(), "laid over the belt at " + at);
        }
        place(helper, new BlockPos(2, 1, 5), tunnel(TecBlocks.SORTING_TUNNEL.get(), Direction.EAST));
        check(helper, !helper.getBlockEntity(new BlockPos(2, 1, 5), SortingTunnelBlockEntity.class).overBelt(), "one set on its own covers none");
        SortingTunnelBlockEntity over = helper.getBlockEntity(new BlockPos(2, 1, 2), SortingTunnelBlockEntity.class);
        java.util.UUID owner = java.util.UUID.randomUUID();
        over.setOwner(owner);
        over.kinetic(-dev.nooktech.kinetic.Spin.BARE, false, false, false, false, false, false, helper.getLevel().getGameTime());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 1, 2)));
        BlockState left = helper.getBlockState(new BlockPos(2, 1, 2));
        check(helper, left.is(TecBlocks.CONVEYOR_BELT.get()) && left.getValue(ConveyorBeltBlock.FACING) == Direction.EAST,
                "the belt left where the tunnel was, facing as it did: " + left);
        ConveyorBeltBlockEntity leftBelt = helper.getBlockEntity(new BlockPos(2, 1, 2), ConveyorBeltBlockEntity.class);
        // a belt of no owner hands into anything, a claimed chest too (the self-review of 2026-11-14)
        check(helper, owner.equals(leftBelt.owner()) && leftBelt.speed() == -dev.nooktech.kinetic.Spin.BARE,
                "the tunnel's owner and its run's way kept on it: " + leftBelt.owner() + ", " + leftBelt.speed());
        ConveyorBeltBlockEntity first = helper.getBlockEntity(new BlockPos(1, 1, 2), ConveyorBeltBlockEntity.class);
        check(helper, first.run(helper.getLevel()).size() == 4, "its run whole: " + first.run(helper.getLevel()).size());
        check(helper, lying(helper, new BlockPos(2, 1, 2), TecItems.SORTING_TUNNEL.get()) == 1
                && lying(helper, new BlockPos(2, 1, 2), TecItems.CONVEYOR_BELT.get()) == 0, "the tunnel dropped, no belt");
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 1, 5)));
        check(helper, helper.getBlockState(new BlockPos(2, 1, 5)).isAir() && lying(helper, new BlockPos(2, 1, 5), TecItems.SORTING_TUNNEL.get()) == 1
                && lying(helper, new BlockPos(2, 1, 5), TecItems.CONVEYOR_BELT.get()) == 0, "one on its own goes whole, the tunnel dropped");
        helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(5, 1, 5)), true);
        check(helper, helper.getBlockState(new BlockPos(5, 1, 5)).isAir() && lying(helper, new BlockPos(5, 1, 5), TecItems.SORTING_TUNNEL.get()) == 1
                && lying(helper, new BlockPos(5, 1, 5), TecItems.CONVEYOR_BELT.get()) == 1, "gone by no player's hand, its belt drops with it");
        helper.succeed();
    }

    /**
     * Its item never says it covers a belt - a creative pick of it copies its data, and one set down from that on its own
     * would leave a belt that never was - while its clients are told, so a break there leaves the belt as the server's
     * does (the self-review of 2026-11-14).
     */
    static void picked(GameTestHelper helper) {
        place(helper, new BlockPos(2, 1, 2), tunnel(TecBlocks.SORTING_TUNNEL.get(), Direction.EAST));
        SortingTunnelBlockEntity tunnel = helper.getBlockEntity(new BlockPos(2, 1, 2), SortingTunnelBlockEntity.class);
        tunnel.setOverBelt(true);
        var registries = helper.getLevel().registryAccess();
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, registries);
        tunnel.saveCustomOnly(output);
        tunnel.removeComponentsFromTag(output);
        check(helper, !output.buildResult().contains("over_belt"), "its picked item says nothing of a belt");
        check(helper, tunnel.getUpdateTag(registries).getBooleanOr("over_belt", false), "its clients are told it covers one");
        helper.succeed();
    }

    /**
     * Both tunnels are taken up by Nookworks' Wrench (the user, 2026-11-14: 「トンネルはレンチで回収できるようにしてほしいな」):
     * one laid over a belt comes off it - the belt left, its owner kept, the tunnel in the inventory and no belt there.
     */
    static void wrenched(GameTestHelper helper) {
        check(helper, TecBlocks.SORTING_TUNNEL.get().defaultBlockState().is(dev.nookworks.feature.WrenchRecovery.PICKUP)
                && TecBlocks.PRECISION_SORTING_TUNNEL.get().defaultBlockState().is(dev.nookworks.feature.WrenchRecovery.PICKUP),
                "the Wrench takes both tunnels up");
        for (int x = 1; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 2), belt(Direction.EAST));
        }
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(TecItems.SORTING_TUNNEL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = helper.absolutePos(new BlockPos(2, 1, 2));
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
        SortingTunnelBlockEntity tunnel = helper.getBlockEntity(new BlockPos(2, 1, 2), SortingTunnelBlockEntity.class);
        java.util.UUID owner = java.util.UUID.randomUUID();
        tunnel.setOwner(owner);
        player.getInventory().clearContent();
        var result = dev.nookworks.feature.WrenchRecovery.recover(helper.getLevel(), abs, player, InteractionHand.MAIN_HAND);
        BlockState left = helper.getBlockState(new BlockPos(2, 1, 2));
        check(helper, result.consumesAction() && left.is(TecBlocks.CONVEYOR_BELT.get()) && left.getValue(ConveyorBeltBlock.FACING) == Direction.EAST,
                "taken up, the belt left facing as it did: " + left);
        check(helper, owner.equals(helper.getBlockEntity(new BlockPos(2, 1, 2), ConveyorBeltBlockEntity.class).owner()), "its owner kept");
        check(helper, player.getInventory().countItem(TecItems.SORTING_TUNNEL.get()) == 1 && player.getInventory().countItem(TecItems.CONVEYOR_BELT.get()) == 0
                && lying(helper, new BlockPos(2, 1, 2), TecItems.CONVEYOR_BELT.get()) == 0, "the tunnel in the inventory, no belt");
        ConveyorBeltBlockEntity first = helper.getBlockEntity(new BlockPos(1, 1, 2), ConveyorBeltBlockEntity.class);
        check(helper, first.run(helper.getLevel()).size() == 4, "its run whole: " + first.run(helper.getLevel()).size());
        helper.succeed();
    }

    /**
     * Any of the four tunnels in hand, a tunnel clicked on its top, its front end or its side opens its screen and nothing
     * is set (the user, 2026-12-17: 「手に分割トンネルをもっていると、分割トンネルのGUI開けないの、地味に不便だな」 - until
     * then it laid the run's next tunnel on, or set one against it, and the screen opened only with the hand emptied).
     * Crouching, a tunnel is laid on from its top as before; a Conveyor Belt in hand still lays the run's next belt on from it.
     * Clicked as the game does (ServerPlayerGameMode), so that crouching passes the block by as a player's click does.
     */
    static void tunnelInHand(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos splitter = new BlockPos(1, 1, 2);
        BlockPos sorting = new BlockPos(1, 1, 5);
        place(helper, splitter, tunnel(TecBlocks.SPLITTER_TUNNEL.get(), Direction.EAST));
        place(helper, sorting, tunnel(TecBlocks.SORTING_TUNNEL.get(), Direction.EAST));
        List<Item> tunnels = List.of(TecItems.SORTING_TUNNEL.get(), TecItems.PRECISION_SORTING_TUNNEL.get(), TecItems.SPLITTER_TUNNEL.get(),
                TecItems.PRECISION_SPLITTER_TUNNEL.get());
        for (Item item : tunnels) {
            for (BlockPos at : List.of(splitter, sorting)) {
                for (Direction face : List.of(Direction.UP, Direction.EAST, Direction.NORTH)) {
                    ItemStack stack = new ItemStack(item);
                    player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    String what = item + " clicked onto " + helper.getBlockState(at).getBlock() + "'s " + face;
                    check(helper, opens(helper, player, at, face), what + " should open its screen");
                    check(helper, stack.getCount() == 1 && helper.getBlockState(at.east()).isAir() && helper.getBlockState(at.north()).isAir(),
                            what + " should set nothing: " + helper.getBlockState(at.east()) + ", " + helper.getBlockState(at.north()));
                }
            }
        }
        player.setShiftKeyDown(true);
        ItemStack stack = new ItemStack(TecItems.SPLITTER_TUNNEL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        check(helper, !opens(helper, player, splitter, Direction.UP), "crouching, no screen");
        BlockState laid = helper.getBlockState(splitter.east());
        check(helper, laid.is(TecBlocks.SPLITTER_TUNNEL.get()) && laid.getValue(ConveyorBeltBlock.FACING) == Direction.EAST && stack.isEmpty(),
                "crouching, the tunnel laid on as the run's next: " + laid);
        player.setShiftKeyDown(false);
        ItemStack belt = new ItemStack(TecItems.CONVEYOR_BELT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, belt);
        check(helper, !opens(helper, player, sorting, Direction.UP), "a belt in hand opens no screen");
        BlockState next = helper.getBlockState(sorting.east());
        check(helper, next.is(TecBlocks.CONVEYOR_BELT.get()) && next.getValue(ConveyorBeltBlock.FACING) == Direction.EAST && belt.isEmpty(),
                "a belt in hand lays the run's next belt on from the tunnel, as before: " + next);
        helper.succeed();
    }

    /**
     * Whether {@code player} clicking the block at {@code pos} on its {@code face} with its main hand, as the game takes a
     * player's click, opens a screen: the test's stand-in player cannot be sent one, which says it was opened (as
     * ScreenTests#motorAfterItems asks).
     */
    private static boolean opens(GameTestHelper helper, ServerPlayer player, BlockPos pos, Direction face) {
        player.closeContainer();
        BlockPos abs = helper.absolutePos(pos);
        try {
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs).relative(face, 0.5), face, abs, false));
            return player.containerMenu != player.inventoryMenu;
        } catch (RuntimeException refused) {
            return String.valueOf(refused.getMessage()).contains("open_screen");
        }
    }

    /**
     * Aimed at from its side, at its hood's height between its pillars - its open outlet - a look finds the tunnel (the
     * user, 2026-11-14: 「真横から上の方をクリックすると、なんか開かない」), though nothing moving is stopped there: only its belt
     * and its roof stop what moves.
     */
    static void aimed(GameTestHelper helper) {
        place(helper, new BlockPos(2, 1, 2), tunnel(TecBlocks.SORTING_TUNNEL.get(), Direction.EAST));
        BlockPos abs = helper.absolutePos(new BlockPos(2, 1, 2));
        var level = helper.getLevel();
        Vec3 from = new Vec3(abs.getX() + 0.5, abs.getY() + 0.9, abs.getZ() - 1.5);
        Vec3 to = new Vec3(abs.getX() + 0.5, abs.getY() + 0.9, abs.getZ() + 0.5);
        BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.OUTLINE,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        check(helper, hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && hit.getBlockPos().equals(abs),
                "a look from its side under the roof finds it: " + hit.getType() + " " + hit.getBlockPos());
        BlockState state = level.getBlockState(abs);
        boolean open = state.getCollisionShape(level, abs).toAabbs().stream()
                .noneMatch(box -> box.move(abs).contains(abs.getX() + 0.5, abs.getY() + 0.9, abs.getZ() + 0.05));
        check(helper, open, "nothing stops what moves at its outlet");
        // its hood's top, in the block above it (the user, 2026-11-25: 「上4ピクセル分くらいの範囲で、さわり判定が出てない」): a
        // look along it at 20 pixels, never entering the tunnel's own block, finds the tunnel - as the crosshair picks
        Vec3 over = new Vec3(abs.getX() + 0.5, abs.getY() + 1.25, abs.getZ() - 1.5);
        Vec3 past = new Vec3(abs.getX() + 0.5, abs.getY() + 1.25, abs.getZ() + 2.5);
        BlockHitResult hood = dev.nooktech.conveyor.TunnelAim.over(level, over, past);
        check(helper, hood != null && hood.getBlockPos().equals(abs), "a look along the hood's top finds the tunnel: " + (hood == null ? null : hood.getBlockPos()));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setPos(over.x, over.y - player.getEyeHeight(), over.z);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        // and its head, which the view follows: since 26.4 a new player faces any way round
        player.setYHeadRot(0.0F);
        player.yHeadRotO = 0.0F;
        var picked = player.pick(4.0, 1.0F, false);
        check(helper, picked instanceof BlockHitResult block && block.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                && block.getBlockPos().equals(abs), "the crosshair picks it there: " + picked.getType() + " " + picked.getLocation());
        helper.succeed();
    }
}

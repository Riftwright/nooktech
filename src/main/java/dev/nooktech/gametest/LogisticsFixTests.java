package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.afterTest;
import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.machine.CartContainers;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.BlastFurnaceBlockEntity;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.FurnaceOutletBlock;
import dev.nooktech.steel.FurnacePorts;
import dev.nooktech.storage.GridFill;
import dev.nooktech.storage.StorageMenu;
import dev.nooktech.storage.StorageTerminalBlockEntity;
import dev.nookworks.rope.ChestVehicles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * The r25 check of 2026-11-28's logistics fixes:
 * <ul>
 * <li>nothing handed into, set down or dropped in a cell whose chunk's entities are not in yet (a chunk's blocks load
 * before its entities: a cart or chest boat there unseen, a pile there uncounted) - a Long Hopper outlet and a furnace
 * port wait, then deliver once they are in, nothing lost or doubled. A GameTest cannot load blocks without entities,
 * so the cell is marked so (CartContainers#entitiesOutForTest);</li>
 * <li>the Storage Terminal's JEI + chooses one item a cell for all its cells together (GridFill): with Shift the most
 * sets, and a set wherever one can be made, the client's check and the server's fill alike.</li>
 * </ul>
 */
final class LogisticsFixTests {
    private LogisticsFixTests() {}

    static void register() {
        test("logifix_outlet_waits_for_a_chest_boat_unseen_then_fills_it", 240, LogisticsFixTests::outletBoat);
        test("logifix_outlet_sets_nothing_down_until_the_entities_are_in", 240, LogisticsFixTests::outletFloor);
        test("logifix_iron_tap_waits_for_the_entities_beside_it_then_runs_once", 300, LogisticsFixTests::tapWaits);
        test("logifix_furnace_port_waits_for_a_cart_unseen_then_fills_it", 20, LogisticsFixTests::portCart);
        test("logifix_a_tied_chest_vehicle_is_not_filled_by_our_machines", 240, LogisticsFixTests::tiedChests);
        test("logifix_grid_fill_plans_the_most_sets", 20, LogisticsFixTests::plans);
        test("logifix_jei_fill_with_shift_makes_seven_chests_of_birch", 40, LogisticsFixTests::mostChests);
        test("logifix_jei_fill_one_set_where_a_tag_cell_overlaps_an_item_cell", 40, LogisticsFixTests::overlap);
        test("logifix_jei_fill_a_simple_fill_is_as_before", 40, LogisticsFixTests::simple);
        test("logifix_jei_fill_with_shift_weighs_a_seventeenth_kind_before_the_slot_is_cut_to_sixteen", 40, LogisticsFixTests::seventeenKinds);
    }

    // ---- entities not in yet

    /** Counts {@code pos} (in the arena) as in a chunk whose entities are not in, until the test ends. */
    private static BlockPos entitiesOut(GameTestHelper helper, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        CartContainers.entitiesOutForTest(at, true);
        afterTest(helper, () -> CartContainers.entitiesOutForTest(at, false));
        return at;
    }

    /** How many of {@code item} lie anywhere in the arena. */
    private static int lyingInArena(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), e -> e.isAlive() && e.getItem().is(item)).stream()
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * A Long Hopper line, its outlet facing a chest boat on the floor before it, that cell's entities not in: the outlet
     * takes nothing, hands nothing over and sets nothing down on the boat's place (it did: the boat unseen, the floor
     * there open); the four wait in the intake. The entities in, all four go into the boat, none lying, none left.
     */
    static void outletBoat(GameTestHelper helper) {
        BlockPos front = HopperTests.line(helper, 1, 4);
        helper.setBlock(front, Blocks.AIR);
        helper.setBlock(front.below(), Blocks.STONE);
        BlockPos at = entitiesOut(helper, front);
        ChestBoat boat = helper.spawn(EntityTypes.OAK_CHEST_BOAT, Vec3.atBottomCenterOf(front));
        afterTest(helper, boat::discard);
        ServerLevel level = helper.getLevel();
        LongHopperOutletBlockEntity outlet = helper.getBlockEntity(new BlockPos(4, 2, 1), LongHopperOutletBlockEntity.class);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        check(helper, outlet.target(level) == null && !outlet.setsDown(level), "the boat unseen, and nothing set down where it is");
        check(helper, outlet.wouldTake(level, new ItemStack(Items.COBBLESTONE, 4), Map.of()) == 0, "it takes none while the entities are out");
        ItemStack back = outlet.handOver(level, new ItemStack(Items.COBBLESTONE, 4));
        check(helper, back.getCount() == 4 && countIn(boat, Items.COBBLESTONE) == 0 && lyingInArena(helper, Items.COBBLESTONE) == 0,
                "an arrival comes back whole: " + back);
        intake.setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        helper.startSequence().thenExecuteAfter(40, () -> {
            check(helper, countIn(boat, Items.COBBLESTONE) == 0 && lyingInArena(helper, Items.COBBLESTONE) == 0, "nothing out while they are out");
            check(helper, countIn(intake, Items.COBBLESTONE) == 4 && intake.inTransit() == 0, "the four wait in the intake: " + countIn(intake, Items.COBBLESTONE));
            CartContainers.entitiesOutForTest(at, false);
        }).thenWaitUntil(() -> check(helper, countIn(boat, Items.COBBLESTONE) == 4, "the four into the boat: " + countIn(boat, Items.COBBLESTONE)))
                .thenIdle(20)
                .thenExecute(() -> {
                    check(helper, countIn(boat, Items.COBBLESTONE) == 4 && lyingInArena(helper, Items.COBBLESTONE) == 0, "none lying, none doubled");
                    check(helper, countIn(intake, Items.COBBLESTONE) == 0 && intake.inTransit() == 0, "none left in the line");
                })
                .thenSucceed();
    }

    /**
     * The same line before open floor, that cell's entities not in: nothing set down (it counted none of a pile lying
     * there, and set its allowance down again on top); in, the four are set down once - four lying, and no more.
     */
    static void outletFloor(GameTestHelper helper) {
        BlockPos front = HopperTests.line(helper, 1, 4);
        helper.setBlock(front, Blocks.AIR);
        helper.setBlock(front.below(), Blocks.STONE);
        BlockPos at = entitiesOut(helper, front);
        ServerLevel level = helper.getLevel();
        LongHopperOutletBlockEntity outlet = helper.getBlockEntity(new BlockPos(4, 2, 1), LongHopperOutletBlockEntity.class);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        check(helper, !outlet.setsDown(level) && outlet.wouldTake(level, new ItemStack(Items.COBBLESTONE, 4), Map.of()) == 0,
                "it sets nothing down while the entities are out");
        ItemStack back = outlet.handOver(level, new ItemStack(Items.COBBLESTONE, 4));
        check(helper, back.getCount() == 4 && lyingInArena(helper, Items.COBBLESTONE) == 0, "an arrival comes back whole: " + back);
        intake.setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        helper.startSequence().thenExecuteAfter(40, () -> {
            check(helper, lyingInArena(helper, Items.COBBLESTONE) == 0, "nothing set down while they are out");
            check(helper, countIn(intake, Items.COBBLESTONE) == 4, "the four wait in the intake: " + countIn(intake, Items.COBBLESTONE));
            CartContainers.entitiesOutForTest(at, false);
            check(helper, outlet.setsDown(level), "in, it sets down there");
        }).thenWaitUntil(() -> check(helper, lyingInArena(helper, Items.COBBLESTONE) == 4, "the four set down: " + lyingInArena(helper, Items.COBBLESTONE)))
                .thenIdle(20)
                .thenExecute(() -> {
                    check(helper, lyingInArena(helper, Items.COBBLESTONE) == 4, "set down once: " + lyingInArena(helper, Items.COBBLESTONE));
                    check(helper, countIn(intake, Items.COBBLESTONE) == 0 && intake.inTransit() == 0, "none left in the line");
                })
                .thenSucceed();
    }

    private static final BlockPos FRONT = new BlockPos(3, 1, 1);

    /**
     * A Blast Furnace's Iron Tap, the cell out from it counted in a chunk whose entities are not in: its pig iron waits
     * in the furnace, none dropped; in, all three run out once, and no more after.
     */
    static void tapWaits(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlockPos at = helper.absolutePos(FRONT);
        BlockPos tap = BrickStructure.at(at, Direction.NORTH, 1, FurnacePorts.OUTLET_LOW, 1);
        helper.getLevel().setBlockAndUpdate(tap, TecBlocks.IRON_TAP.get().defaultBlockState().setValue(FurnaceOutletBlock.FACING, Direction.EAST));
        BlockPos out = tap.east();
        CartContainers.entitiesOutForTest(out, true);
        afterTest(helper, () -> CartContainers.entitiesOutForTest(out, false));
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        furnace.setItem(BlastFurnaceBlockEntity.PIG_IRON, new ItemStack(TecItems.PIG_IRON.get(), 3));
        helper.startSequence().thenExecuteAfter(60, () -> {
            check(helper, furnace.formed(), "built whole");
            check(helper, furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).getCount() == 3, "the pig iron waits: " + furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON));
            check(helper, lyingInArena(helper, TecItems.PIG_IRON.get()) == 0, "none dropped while the entities are out");
            CartContainers.entitiesOutForTest(out, false);
        }).thenWaitUntil(() -> check(helper, lyingInArena(helper, TecItems.PIG_IRON.get()) == 3 && furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).isEmpty(),
                "in, the three run out: " + lyingInArena(helper, TecItems.PIG_IRON.get())))
                .thenIdle(BlastFurnaceBlockEntity.TAP_EVERY + 5)
                .thenExecute(() -> check(helper, lyingInArena(helper, TecItems.PIG_IRON.get()) == 3, "once: " + lyingInArena(helper, TecItems.PIG_IRON.get())))
                .thenSucceed();
    }

    /**
     * FurnacePorts' give and canGive (an Iron Tap's run, a Coke Pusher's push) into a cell beside a furnace that may be in
     * the next chunk: with a chest minecart there unseen, nothing can go and all of it comes back; in, all of it goes into
     * the cart. Over open floor alike: waited, then dropped once.
     */
    static void portCart(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos cartAt = new BlockPos(2, 2, 2);
        helper.setBlock(cartAt.below(), Blocks.STONE);
        MinecartChest cart = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(cartAt));
        afterTest(helper, cart::discard);
        BlockPos out = entitiesOut(helper, cartAt);
        ItemStack coke = new ItemStack(TecItems.COKE.get(), 5);
        check(helper, !FurnacePorts.canGive(level, out, Direction.EAST, coke), "nothing can go while the entities are out");
        ItemStack left = FurnacePorts.give(level, out, Direction.EAST, coke, Vec3.atCenterOf(out));
        check(helper, left.getCount() == 5 && countIn(cart, TecItems.COKE.get()) == 0 && lyingInArena(helper, TecItems.COKE.get()) == 0,
                "all of it comes back, none dropped: " + left);
        CartContainers.entitiesOutForTest(out, false);
        check(helper, FurnacePorts.canGive(level, out, Direction.EAST, coke), "in, the cart takes it");
        left = FurnacePorts.give(level, out, Direction.EAST, coke, Vec3.atCenterOf(out));
        check(helper, left.isEmpty() && countIn(cart, TecItems.COKE.get()) == 5 && lyingInArena(helper, TecItems.COKE.get()) == 0,
                "into the cart, none dropped: " + countIn(cart, TecItems.COKE.get()));
        BlockPos floorAt = new BlockPos(5, 2, 4);
        helper.setBlock(floorAt.below(), Blocks.STONE);
        BlockPos open = entitiesOut(helper, floorAt);
        ItemStack slag = new ItemStack(TecItems.SLAG.get(), 3);
        check(helper, !FurnacePorts.canGive(level, open, Direction.EAST, slag), "over open floor, nothing while they are out");
        check(helper, FurnacePorts.give(level, open, Direction.EAST, slag, Vec3.atCenterOf(open)).getCount() == 3
                && lyingInArena(helper, TecItems.SLAG.get()) == 0, "and none dropped");
        CartContainers.entitiesOutForTest(open, false);
        check(helper, FurnacePorts.give(level, open, Direction.EAST, slag, Vec3.atCenterOf(open)).isEmpty()
                && lyingInArena(helper, TecItems.SLAG.get()) == 3, "in, dropped once: " + lyingInArena(helper, TecItems.SLAG.get()));
        helper.succeed();
    }

    // ---- a chest tied up with Rope

    /**
     * A chest boat before a Long Hopper outlet and a chest minecart beside a furnace's port, each chest tied up with Rope
     * (Nookworks' ChestVehicles): neither is filled, as Nookworks' machines and hoppers leave one be - and nothing is set
     * down or dropped where it stands instead: all of it comes back, the intake's four wait in the line. Untied, each is
     * filled again. The 1.21.1 port's review before 1.5.0: the add-on's own lookup (CartContainers#at) filled a tied one.
     */
    static void tiedChests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos front = HopperTests.line(helper, 1, 4);
        helper.setBlock(front, Blocks.AIR);
        helper.setBlock(front.below(), Blocks.STONE);
        ChestBoat boat = helper.spawn(EntityTypes.OAK_CHEST_BOAT, Vec3.atBottomCenterOf(front));
        afterTest(helper, boat::discard);
        ChestVehicles.tie(level, boat, null);
        LongHopperOutletBlockEntity outlet = helper.getBlockEntity(new BlockPos(4, 2, 1), LongHopperOutletBlockEntity.class);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(new BlockPos(1, 2, 1), LongHopperIntakeBlockEntity.class);
        check(helper, outlet.target(level) != null, "the tied boat is there to the outlet, full - not nothing, when it would set down there");
        check(helper, outlet.wouldTake(level, new ItemStack(Items.COBBLESTONE, 4), Map.of()) == 0, "it would take none");
        ItemStack back = outlet.handOver(level, new ItemStack(Items.COBBLESTONE, 4));
        check(helper, back.getCount() == 4 && countIn(boat, Items.COBBLESTONE) == 0 && lyingInArena(helper, Items.COBBLESTONE) == 0,
                "an arrival comes back whole, nothing in the boat or set down: " + back);

        BlockPos cartAt = new BlockPos(2, 2, 4);
        helper.setBlock(cartAt.below(), Blocks.STONE);
        MinecartChest cart = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(cartAt));
        afterTest(helper, cart::discard);
        ChestVehicles.tie(level, cart, null);
        BlockPos out = helper.absolutePos(cartAt);
        ItemStack coke = new ItemStack(TecItems.COKE.get(), 5);
        check(helper, !FurnacePorts.canGive(level, out, Direction.EAST, coke), "the furnace's port can give nothing into the tied cart");
        ItemStack left = FurnacePorts.give(level, out, Direction.EAST, coke, Vec3.atCenterOf(out));
        check(helper, left.getCount() == 5 && countIn(cart, TecItems.COKE.get()) == 0 && lyingInArena(helper, TecItems.COKE.get()) == 0,
                "all of it comes back, none dropped beside the cart: " + left);
        ChestVehicles.untie(level, cart);
        left = FurnacePorts.give(level, out, Direction.EAST, coke, Vec3.atCenterOf(out));
        check(helper, left.isEmpty() && countIn(cart, TecItems.COKE.get()) == 5, "untied, into the cart: " + countIn(cart, TecItems.COKE.get()));

        intake.setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        helper.startSequence().thenExecuteAfter(40, () -> {
            check(helper, countIn(boat, Items.COBBLESTONE) == 0 && lyingInArena(helper, Items.COBBLESTONE) == 0, "nothing out while it is tied");
            check(helper, countIn(intake, Items.COBBLESTONE) + intake.inTransit() == 4, "the four wait in the line: " + countIn(intake, Items.COBBLESTONE));
            ChestVehicles.untie(level, boat);
        }).thenWaitUntil(() -> check(helper, countIn(boat, Items.COBBLESTONE) == 4, "untied, the four into the boat: " + countIn(boat, Items.COBBLESTONE)))
                .thenIdle(20)
                .thenExecute(() -> check(helper, countIn(boat, Items.COBBLESTONE) == 4 && lyingInArena(helper, Items.COBBLESTONE) == 0,
                        "none lying, none doubled"))
                .thenSucceed();
    }

    // ---- JEI's + on the Storage Terminal

    // made when asked: an item's resource cannot be made before the registries are bound, when the tests are registered
    private static ItemResource oak() {
        return ItemResource.of(Items.OAK_PLANKS);
    }

    private static ItemResource birch() {
        return ItemResource.of(Items.BIRCH_PLANKS);
    }

    /** A #planks slot's choices, as JEI lists them. */
    private static List<ItemResource> planks() {
        return List.of(oak(), ItemResource.of(Items.SPRUCE_PLANKS), birch());
    }

    /** {@code cell} options in each of {@code at}, the other cells of nine empty. */
    private static List<List<ItemResource>> cells(List<ItemResource> cell, int... at) {
        List<List<ItemResource>> cells = new ArrayList<>();
        for (int i = 0; i < StorageMenu.GRID; i++) {
            cells.add(List.of());
        }
        for (int i : at) {
            cells.set(i, cell);
        }
        return cells;
    }

    /** Each slot's options there are some of with {@code pool} in the list, each slot cut on its own: what the client sent until 2026-12-26, and sends still for slots of sixteen kinds or fewer. */
    private static List<List<ItemResource>> offered(List<List<ItemResource>> slots, Map<ItemResource, Long> pool) {
        return slots.stream().map(slot -> GridFill.offered(slot, item -> pool.getOrDefault(item, 0L))).toList();
    }

    /**
     * GridFill alone: the most sets with Shift (all birch, seven, where the first-fit pick made one); a set where a tag
     * cell overlaps an item cell; two options taking a cell each for more sets; a stack's cap; the first-fit pick kept
     * where it makes as many; a cell no choice fills; nothing asked.
     */
    static void plans(GameTestHelper helper) {
        int[] ring = {0, 1, 2, 3, 5, 6, 7, 8};
        GridFill.Plan chest = GridFill.plan(cells(planks(), ring), stock(oak(), 4, birch(), 60), true);
        check(helper, chest.sets() == 7 && chest.chosen().stream().filter(birch()::equals).count() == 8, "seven chests of birch: " + chest);
        List<List<ItemResource>> overlap = cells(List.of(oak(), birch()), 0);
        overlap.set(1, List.of(oak()));
        GridFill.Plan one = GridFill.plan(overlap, stock(oak(), 1, birch(), 1), false);
        check(helper, one.sets() == 1 && one.chosen().get(0).equals(birch()) && one.chosen().get(1).equals(oak()) && one.missing().isEmpty(),
                "the tag cell takes the birch, the oak left for the oak cell: " + one);
        GridFill.Plan shared = GridFill.plan(cells(planks(), 0, 3), stock(oak(), 20, birch(), 20), true);
        check(helper, shared.sets() == 20 && shared.chosen().get(0).equals(oak()) && shared.chosen().get(3).equals(birch()),
                "an oak cell and a birch cell make twenty: " + shared);
        GridFill.Plan pearls = GridFill.plan(cells(List.of(ItemResource.of(Items.ENDER_PEARL)), 4), stock(ItemResource.of(Items.ENDER_PEARL), 100, oak(), 0), true);
        check(helper, pearls.sets() == 16, "no cell past its item's stack: " + pearls.sets());
        GridFill.Plan sticks = GridFill.plan(cells(planks(), 0, 3), stock(oak(), 20, birch(), 5), true);
        check(helper, sticks.sets() == 10 && sticks.chosen().get(0).equals(oak()) && sticks.chosen().get(3).equals(oak()),
                "both oak, ten, as the first-fit pick: " + sticks);
        GridFill.Plan firstFit = GridFill.plan(cells(planks(), 0, 3), stock(oak(), 1, birch(), 5), false);
        check(helper, firstFit.chosen().get(0).equals(oak()) && firstFit.chosen().get(3).equals(birch()), "the earlier cell its first option: " + firstFit);
        List<List<ItemResource>> short1 = cells(List.of(oak()), 0, 1);
        GridFill.Plan none = GridFill.plan(short1, stock(oak(), 1, birch(), 0), true);
        check(helper, none.sets() == 0 && none.missing().equals(List.of(1)), "one oak for two oak cells: the second missing: " + none);
        GridFill.Plan nothing = GridFill.plan(cells(planks()), stock(oak(), 9, birch(), 9), true);
        check(helper, nothing.sets() == 0 && nothing.missing().isEmpty(), "nothing asked, nothing missing: " + nothing);
        helper.succeed();
    }

    private static java.util.function.ToLongFunction<ItemResource> stock(ItemResource a, long countA, ItemResource b, long countB) {
        Map<ItemResource, Long> stock = Map.of(a, countA, b, countB);
        return item -> stock.getOrDefault(item, 0L);
    }

    /** Seventeen kinds of log a slot may take: the first sixteen, and last the one there is a stack of. */
    private static List<ItemResource> seventeen() {
        return java.util.stream.Stream.of(Items.OAK_LOG, Items.SPRUCE_LOG, Items.BIRCH_LOG, Items.JUNGLE_LOG, Items.ACACIA_LOG, Items.DARK_OAK_LOG,
                Items.MANGROVE_LOG, Items.CHERRY_LOG, Items.PALE_OAK_LOG, Items.OAK_WOOD, Items.SPRUCE_WOOD, Items.BIRCH_WOOD, Items.JUNGLE_WOOD,
                Items.ACACIA_WOOD, Items.DARK_OAK_WOOD, Items.MANGROVE_WOOD, Items.CHERRY_WOOD).map(ItemResource::of).toList();
    }

    /**
     * A slot that takes seventeen kinds, all in the list - one of each of the first sixteen, a stack of the last - with
     * Shift: all of them are weighed before the slot is cut to the sixteen the server may be sent, and the cut holds the
     * one chosen, so the client finds 64 sets of the last kind and the server fills them (the review of 2026-12-26: cut to
     * its first sixteen before anything was weighed, it made one set). Two cells of the slot share the stack, 32 sets.
     * For one set the first sixteen are sent as they were.
     */
    static void seventeenKinds(GameTestHelper helper) {
        List<ItemResource> logs = seventeen();
        ItemResource last = logs.get(16);
        StorageTerminalBlockEntity terminal = terminal(helper, logs.get(0).toStack(1), last.toStack(64));
        for (int i = 1; i < 16; i++) {
            chestAt(helper, 2).setItem(i, logs.get(i).toStack(1));
        }
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(terminal, player);
            Map<ItemResource, Long> pool = new java.util.HashMap<>();
            logs.forEach(log -> pool.put(log, 1L));
            pool.put(last, 64L);
            java.util.function.ToLongFunction<ItemResource> has = item -> pool.getOrDefault(item, 0L);
            GridFill.Plan cutFirst = GridFill.plan(offered(cells(logs, 0), pool), has, true);
            check(helper, cutFirst.sets() == 1, "(the premise) the slot cut to its first sixteen before it is weighed makes one set: " + cutFirst.sets());
            List<List<ItemResource>> one = GridFill.offered(cells(logs, 0), has, false);
            check(helper, one.get(0).equals(logs.subList(0, 16)), "for one set, the first sixteen as they were: " + one.get(0));
            List<List<ItemResource>> shared = GridFill.offered(cells(logs, 0, 1), has, true);
            GridFill.Plan two = GridFill.plan(shared, has, true);
            check(helper, two.sets() == 32 && two.chosen().get(0).equals(last) && two.chosen().get(1).equals(last),
                    "two cells of the slot share the stack, 32 sets: " + two);
            List<List<ItemResource>> sent = GridFill.offered(cells(logs, 0), has, true);
            check(helper, sent.get(0).size() == StorageMenu.MOST_OPTIONS && sent.get(0).subList(0, 15).equals(logs.subList(0, 15))
                    && sent.get(0).get(15).equals(last), "with Shift sixteen are sent still, the kind there is a stack of last among them: " + sent.get(0));
            GridFill.Plan client = GridFill.plan(sent, has, true);
            check(helper, client.sets() == 64 && client.chosen().get(0).equals(last) && client.missing().isEmpty(),
                    "the client finds 64 sets of it: " + client);
            menu.fill(player, sent, true);
            check(helper, gridIs(menu, client), "the server fills as the client planned: " + menu.grid().getItem(0));
            check(helper, countIn(chestAt(helper, 3), last.getItem()) == 0 && countIn(chestAt(helper, 2), Items.OAK_LOG) == 1,
                    "the stack taken, the single logs left: " + countIn(chestAt(helper, 3), last.getItem()));
            helper.succeed();
        });
    }

    private static final BlockPos TERMINAL = new BlockPos(1, 1, 3);

    /** A powered Storage Terminal with a cable east of it to x 4, a chest on the cable at x 2 and x 3 holding {@code a} and {@code b}. */
    private static StorageTerminalBlockEntity terminal(GameTestHelper helper, ItemStack a, ItemStack b) {
        helper.setBlock(TERMINAL, TecBlocks.STORAGE_TERMINAL.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        StorageTerminalBlockEntity terminal = helper.getBlockEntity(TERMINAL, StorageTerminalBlockEntity.class);
        terminal.energy().set((int) terminal.energy().getCapacityAsLong());
        for (int x = 2; x <= 4; x++) {
            place(helper, new BlockPos(x, 1, 3), TecBlocks.STORAGE_CABLE.get().defaultBlockState());
        }
        helper.setBlock(new BlockPos(2, 2, 3), Blocks.CHEST);
        helper.getBlockEntity(new BlockPos(2, 2, 3), ChestBlockEntity.class).setItem(0, a);
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.CHEST);
        helper.getBlockEntity(new BlockPos(3, 2, 3), ChestBlockEntity.class).setItem(0, b);
        return terminal;
    }

    private static Container chestAt(GameTestHelper helper, int x) {
        return helper.getBlockEntity(new BlockPos(x, 2, 3), ChestBlockEntity.class);
    }

    private static StorageMenu menu(StorageTerminalBlockEntity terminal, ServerPlayer player) {
        StorageMenu menu = new StorageMenu(1, player.getInventory(), terminal, terminal.getBlockPos());
        menu.refresh();
        return menu;
    }

    /** Whether the grid holds {@code plan}: each cell its chosen item, as many as the plan's sets. */
    private static boolean gridIs(StorageMenu menu, GridFill.Plan plan) {
        for (int i = 0; i < StorageMenu.GRID; i++) {
            ItemStack in = menu.grid().getItem(i);
            ItemResource want = i < plan.chosen().size() ? plan.chosen().get(i) : ItemResource.EMPTY;
            if (want.isEmpty() ? !in.isEmpty() : !(ItemResource.of(in).equals(want) && in.getCount() == plan.sets())) {
                return false;
            }
        }
        return true;
    }

    /**
     * A chest's eight #planks cells with Shift, 4 oak and 60 birch in the list: all eight birch, seven sets (the first-fit
     * pick put the oak in four and made one); the client's check, from the same counts, plans the same as the server fills.
     */
    static void mostChests(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, new ItemStack(Items.OAK_PLANKS, 4), new ItemStack(Items.BIRCH_PLANKS, 60));
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(terminal, player);
            Map<ItemResource, Long> pool = Map.of(oak(), 4L, birch(), 60L);
            List<List<ItemResource>> sent = offered(cells(planks(), 0, 1, 2, 3, 5, 6, 7, 8), pool);
            GridFill.Plan client = GridFill.plan(sent, item -> pool.getOrDefault(item, 0L), true);
            check(helper, client.sets() == 7 && client.missing().isEmpty(), "the client finds seven sets: " + client);
            menu.fill(player, sent, true);
            check(helper, gridIs(menu, client), "the server fills as the client planned: " + menu.grid().getItem(0));
            check(helper, menu.result().is(Items.CHEST), "a chest: " + menu.result());
            check(helper, countIn(chestAt(helper, 2), Items.OAK_PLANKS) == 4 && countIn(chestAt(helper, 3), Items.BIRCH_PLANKS) == 4,
                    "the oak left, 56 birch taken: " + countIn(chestAt(helper, 3), Items.BIRCH_PLANKS));
            helper.succeed();
        });
    }

    /**
     * One set of a tag cell ([oak, birch]) and an oak cell, one oak and one birch in the list: the client marks nothing
     * missing (the first-fit pick gave the tag cell the oak and found the oak cell none) and the server fills the birch
     * and the oak.
     */
    static void overlap(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, new ItemStack(Items.OAK_PLANKS, 1), new ItemStack(Items.BIRCH_PLANKS, 1));
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(terminal, player);
            Map<ItemResource, Long> pool = Map.of(oak(), 1L, birch(), 1L);
            List<List<ItemResource>> slots = cells(List.of(oak(), birch()), 0);
            slots.set(1, List.of(oak()));
            List<List<ItemResource>> sent = offered(slots, pool);
            GridFill.Plan client = GridFill.plan(sent, item -> pool.getOrDefault(item, 0L), false);
            check(helper, client.sets() == 1 && client.missing().isEmpty(), "the client finds the set: " + client);
            menu.fill(player, sent, false);
            check(helper, gridIs(menu, client) && menu.grid().getItem(0).is(Items.BIRCH_PLANKS) && menu.grid().getItem(1).is(Items.OAK_PLANKS),
                    "the birch in the tag cell, the oak in the oak cell: " + menu.grid().getItem(0) + ", " + menu.grid().getItem(1));
            check(helper, countIn(chestAt(helper, 2), Items.OAK_PLANKS) == 0 && countIn(chestAt(helper, 3), Items.BIRCH_PLANKS) == 0, "both taken");
            helper.succeed();
        });
    }

    /**
     * Sticks of two #planks cells, 20 oak and 5 birch: with Shift both oak, ten sets, as the first-fit pick filled them;
     * one set a tick later, the grid given back first, both oak again; the client plans each the same.
     */
    static void simple(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, new ItemStack(Items.OAK_PLANKS, 20), new ItemStack(Items.BIRCH_PLANKS, 5));
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Map<ItemResource, Long> pool = Map.of(oak(), 20L, birch(), 5L);
        List<List<ItemResource>> sent = offered(cells(planks(), 0, 3), pool);
        StorageMenu[] menu = new StorageMenu[1];
        helper.startSequence().thenExecuteAfter(2, () -> {
            menu[0] = menu(terminal, player);
            GridFill.Plan client = GridFill.plan(sent, item -> pool.getOrDefault(item, 0L), true);
            menu[0].fill(player, sent, true);
            check(helper, client.sets() == 10 && gridIs(menu[0], client) && menu[0].grid().getItem(0).is(Items.OAK_PLANKS)
                    && menu[0].grid().getItem(3).is(Items.OAK_PLANKS), "ten sets of oak: " + menu[0].grid().getItem(0) + ", " + menu[0].grid().getItem(3));
            check(helper, menu[0].result().is(Items.STICK), "sticks: " + menu[0].result());
        }).thenIdle(1).thenExecute(() -> {
            GridFill.Plan client = GridFill.plan(sent, item -> pool.getOrDefault(item, 0L), false);
            menu[0].fill(player, sent, false);
            check(helper, client.sets() == 1 && gridIs(menu[0], client) && menu[0].grid().getItem(0).is(Items.OAK_PLANKS)
                    && menu[0].grid().getItem(3).is(Items.OAK_PLANKS), "one set of oak: " + menu[0].grid().getItem(0) + ", " + menu[0].grid().getItem(3));
            int oak = countIn(chestAt(helper, 2), Items.OAK_PLANKS) + countIn(chestAt(helper, 3), Items.OAK_PLANKS);
            int birch = countIn(chestAt(helper, 2), Items.BIRCH_PLANKS) + countIn(chestAt(helper, 3), Items.BIRCH_PLANKS);
            check(helper, oak == 18 && birch == 5, "the grid given back first, two oak taken: " + oak + " oak, " + birch + " birch");
        }).thenSucceed();
    }
}

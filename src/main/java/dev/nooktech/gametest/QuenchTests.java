package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.HashMap;
import java.util.Map;

import dev.nooktech.quench.BrineCauldronBlock;
import dev.nooktech.quench.BrineCauldronBlock.Ingot;
import dev.nooktech.quench.SteelQuenching;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.quench.Quenching;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Steel quenched in the Brine Cauldron (dev.nooktech.quench): what comes of it lies there until a hopper, a Long Hopper or
 * a hand takes it out, as in Nookworks' oil cauldron - a cauldron is no machine (the user, 2026-12-27).
 */
final class QuenchTests {
    private QuenchTests() {}

    static void register() {
        test("a_hopper_quenches_red_hot_steel_in_brine_and_one_under_it_draws_the_hardened_steel", 160, QuenchTests::hoppers);
        test("a_long_hopper_draws_hardened_and_cooled_steel_out_of_the_brine", 300, QuenchTests::longHopper);
        test("a_long_hopper_brings_tempered_velarium_from_nookworks_oil_cauldron", 300, QuenchTests::longHopperOil);
        test("quenched_steel_stays_in_the_brine_over_a_chest_and_the_next_waits", 100, QuenchTests::staysOverAChest);
        test("a_hand_takes_the_quenched_steel_out_of_the_brine", QuenchTests::handTakes);
        test("brine_press_that_took_the_ingot_does_no_more_held_on", 120, QuenchTests::heldOnTaking);
        test("brine_ingot_taken_with_a_full_creative_inventory_is_dropped", QuenchTests::fullCreative);
        test("brine_cauldron_gone_before_the_commit_is_not_set_back", QuenchTests::goneBeforeCommit);
        test("a_brine_cauldron_that_goes_leaves_its_ingot_once", QuenchTests::leavesItsIngot);
        test("a_piston_moves_a_brine_cauldron_with_its_ingot", 40, QuenchTests::pistonMovesIt);
        test("brine_that_puts_out_a_fire_keeps_the_ingot_lying_in_it", 60, QuenchTests::putsOutFire);
        test("red_hot_steel_falling_into_brine_is_quenched_one_at_a_time", 160, QuenchTests::fallsIn);
        test("a_dispenser_dips_red_hot_steel_into_brine_and_waits_while_an_ingot_lies_there", 80, QuenchTests::dispenserDips);
        test("a_cached_brine_bath_spends_a_level_a_quench_and_nothing_when_simulated", QuenchTests::cachedBath);
    }

    static ItemStack hot(GameTestHelper helper) {
        return SteelQuenching.stamp(new ItemStack(TecItems.RED_HOT_STEEL_INGOT.get()), helper.getLevel().getGameTime());
    }

    private static ItemStack cold(GameTestHelper helper) {
        ItemStack stack = new ItemStack(TecItems.RED_HOT_STEEL_INGOT.get());
        stack.set(ModDataComponents.HEATED_AT.get(), helper.getLevel().getGameTime() - SteelQuenching.HOT_TICKS - 1);
        return stack;
    }

    private static BlockState brine(int level, Ingot ingot) {
        return TecBlocks.BRINE_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, level).setValue(BrineCauldronBlock.INGOT, ingot);
    }

    private static BlockState hopperDown() {
        return Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN);
    }

    /** What lies loose round {@code pos}: how many of {@code item}. */
    private static int loose(GameTestHelper helper, BlockPos pos, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(0.9), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * A hopper over the brine, one under it over a chest: a hot ingot comes out hardened and spends a level, a cooled one
     * comes out a Steel Ingot and spends none; the last level spent and the steel out, it is an empty cauldron.
     */
    static void hoppers(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 4, 1);
        helper.setBlock(pos.below(2), Blocks.CHEST);
        helper.setBlock(pos.below(), hopperDown());
        helper.setBlock(pos, brine(2, Ingot.NONE));
        helper.setBlock(pos.above(), hopperDown());
        ChestBlockEntity chest = helper.getBlockEntity(pos.below(2), ChestBlockEntity.class);
        HopperBlockEntity hopper = helper.getBlockEntity(pos.above(), HopperBlockEntity.class);
        hopper.setItem(0, hot(helper));
        helper.runAfterDelay(30, () -> {
            check(helper, countIn(chest, TecItems.HARDENED_STEEL.get()) == 1, "hardened, drawn down into the chest");
            check(helper, helper.getBlockState(pos) == brine(1, Ingot.NONE), "a level spent, nothing left in it: " + helper.getBlockState(pos));
            hopper.setItem(0, cold(helper));
            helper.runAfterDelay(30, () -> {
                check(helper, countIn(chest, TecItems.STEEL_INGOT.get()) == 1 && helper.getBlockState(pos) == brine(1, Ingot.NONE),
                        "a cooled one comes out a steel ingot, no brine spent: " + helper.getBlockState(pos));
                hopper.setItem(0, hot(helper));
                helper.runAfterDelay(30, () -> {
                    check(helper, countIn(chest, TecItems.HARDENED_STEEL.get()) == 2 && helper.getBlockState(pos).is(Blocks.CAULDRON),
                            "the last level spent and the steel out, an empty cauldron: " + helper.getBlockState(pos));
                    check(helper, loose(helper, pos, TecItems.HARDENED_STEEL.get()) == 0, "and none beside it");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A Long Hopper's intake under the brine carries what lies there to the chest at its end: the hardened steel of the last
     * level, leaving an empty cauldron, and beside it, on a line of its own, a cooled ingot, the brine as it was.
     */
    static void longHopper(GameTestHelper helper) {
        BlockPos hardened = HopperTests.line(helper, 1, 4);
        BlockPos plain = HopperTests.line(helper, 4, 4);
        BlockPos one = new BlockPos(1, 3, 1);
        BlockPos two = new BlockPos(1, 3, 4);
        helper.setBlock(one, brine(1, Ingot.NONE));
        helper.setBlock(two, brine(2, Ingot.NONE));
        check(helper, SteelQuenching.dip(helper.getLevel(), helper.absolutePos(one), hot(helper)), "a hot one goes in");
        check(helper, SteelQuenching.dip(helper.getLevel(), helper.absolutePos(two), cold(helper)), "a cooled one goes in");
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(hardened, ChestBlockEntity.class), TecItems.HARDENED_STEEL.get()) == 1, "the hardened steel at the line's end");
            check(helper, helper.getBlockState(one).is(Blocks.CAULDRON), "its cauldron empty: " + helper.getBlockState(one));
            check(helper, countIn(helper.getBlockEntity(plain, ChestBlockEntity.class), TecItems.STEEL_INGOT.get()) == 1, "the cooled one at the other's");
            check(helper, helper.getBlockState(two) == brine(2, Ingot.NONE), "its brine as it was: " + helper.getBlockState(two));
        });
    }

    /**
     * Nookworks' oil cauldron over a Long Hopper's intake: tempered velarium quenched in the last of its oil, and one that
     * cooled first, at the lines' ends. Its own hopper test the add-on's way: drawn out since the version after 1.17.0,
     * handed down by the cauldron itself until then.
     */
    static void longHopperOil(GameTestHelper helper) {
        BlockPos tempered = HopperTests.line(helper, 1, 4);
        BlockPos plain = HopperTests.line(helper, 4, 4);
        BlockPos one = new BlockPos(1, 3, 1);
        BlockPos two = new BlockPos(1, 3, 4);
        BlockState oil = ModBlocks.VEGETABLE_OIL_CAULDRON.get().defaultBlockState();
        helper.setBlock(one, oil.setValue(LayeredCauldronBlock.LEVEL, 1));
        helper.setBlock(two, oil.setValue(LayeredCauldronBlock.LEVEL, 2));
        long now = helper.getLevel().getGameTime();
        ItemStack hot = Quenching.stamp(new ItemStack(ModItems.RED_HOT_VELARIUM_INGOT.get()), now);
        ItemStack cold = Quenching.stamp(new ItemStack(ModItems.RED_HOT_VELARIUM_INGOT.get()), now - Quenching.HOT_TICKS - 1);
        check(helper, Quenching.dip(helper.getLevel(), helper.absolutePos(one), hot), "a hot one goes in");
        check(helper, Quenching.dip(helper.getLevel(), helper.absolutePos(two), cold), "a cooled one goes in");
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(tempered, ChestBlockEntity.class), ModItems.TEMPERED_VELARIUM_INGOT.get()) == 1,
                    "the tempered one at the line's end");
            check(helper, helper.getBlockState(one).is(Blocks.CAULDRON), "its cauldron empty: " + helper.getBlockState(one));
            check(helper, countIn(helper.getBlockEntity(plain, ChestBlockEntity.class), ModItems.VELARIUM_INGOT.get()) == 1, "the cooled one at the other's");
            check(helper, helper.getBlockState(two) == oil.setValue(LayeredCauldronBlock.LEVEL, 2), "its oil as it was: " + helper.getBlockState(two));
        });
    }

    /** Over a chest it puts nothing into it, nor onto its rim: the steel lies in the brine, the next waits above, none spent on it. */
    static void staysOverAChest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, brine(3, Ingot.NONE));
        helper.setBlock(pos.above(), hopperDown());
        HopperBlockEntity hopper = helper.getBlockEntity(pos.above(), HopperBlockEntity.class);
        hopper.setItem(0, hot(helper));
        hopper.setItem(1, hot(helper));
        helper.runAfterDelay(40, () -> {
            check(helper, helper.getBlockState(pos) == brine(2, Ingot.HARDENED), "one quenched, lying there: " + helper.getBlockState(pos));
            check(helper, helper.getBlockEntity(pos.below(), ChestBlockEntity.class).isEmpty(), "nothing in the chest below");
            check(helper, hopper.countItem(TecItems.RED_HOT_STEEL_INGOT.get()) == 1, "the second waits in the hopper");
            check(helper, loose(helper, pos, TecItems.HARDENED_STEEL.get()) == 0, "nothing on the rim");
            check(helper, SteelQuenching.take(helper.getLevel(), helper.absolutePos(pos)).is(TecItems.HARDENED_STEEL.get()), "taken out");
            helper.runAfterDelay(12, () -> {
                check(helper, helper.getBlockState(pos) == brine(1, Ingot.HARDENED) && hopper.isEmpty(), "the second goes in: " + helper.getBlockState(pos));
                helper.succeed();
            });
        });
    }

    private static void click(GameTestHelper helper, BlockPos pos, Player player) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(pos)), Direction.UP, helper.absolutePos(pos), false);
        // as the game does it: the item first, then the hand
        if (helper.getBlockState(pos).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND, hit)
                instanceof InteractionResult.TryEmptyHandInteraction) {
            helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit);
        }
    }

    private static int signal(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
    }

    /**
     * A click takes the ingot, whatever is in hand, and does nothing else: a bucket of water pours at the next. It is cool,
     * and burns nobody. Out of a cauldron whose last brine is spent it leaves an empty one, read as no brine already.
     */
    static void handTakes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        float health = player.getHealth();
        helper.setBlock(pos, brine(2, Ingot.HARDENED));
        click(helper, pos, player);
        check(helper, player.getInventory().countItem(TecItems.HARDENED_STEEL.get()) == 1 && helper.getBlockState(pos) == brine(2, Ingot.NONE),
                "an empty hand takes it: " + helper.getBlockState(pos));
        check(helper, player.getMainHandItem().isEmpty() && player.getHealth() == health, "the hand free after, and not burnt");
        click(helper, pos, player);
        check(helper, player.getInventory().countItem(TecItems.HARDENED_STEEL.get()) == 1, "and there is no second");

        helper.setBlock(pos, brine(2, Ingot.PLAIN));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        click(helper, pos, player);
        check(helper, player.getInventory().countItem(TecItems.STEEL_INGOT.get()) == 1 && player.getMainHandItem().is(Items.WATER_BUCKET)
                && helper.getBlockState(pos) == brine(2, Ingot.NONE), "a bucket in hand waits its turn: " + helper.getBlockState(pos));
        click(helper, pos, player);
        check(helper, player.getMainHandItem().is(Items.BUCKET) && helper.getBlockState(pos).is(Blocks.WATER_CAULDRON), "and pours then");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        helper.setBlock(pos, brine(1, Ingot.HARDENED));
        check(helper, signal(helper, pos) == 1, "a level left reads one");
        for (Ingot dry : new Ingot[] {Ingot.HARDENED_DRY, Ingot.PLAIN_DRY}) {
            helper.setBlock(pos, brine(1, dry));
            Item item = SteelQuenching.lyingIn(helper.getBlockState(pos)).getItem();
            int had = player.getInventory().countItem(item);
            check(helper, signal(helper, pos) == 0, "no brine left reads none");
            click(helper, pos, player);
            check(helper, helper.getBlockState(pos).is(Blocks.CAULDRON) && player.getInventory().countItem(item) == had + 1
                    && loose(helper, pos, item) == 0, dry + " taken out: an empty cauldron and the one ingot");
        }
        helper.succeed();
    }

    /** A click as the server gets it, what listens to clicks asked first. */
    private static void press(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(0.0, 0.5, 0.0), Direction.UP, at, false));
    }

    /**
     * The press that took the ingot, held on (the game clicks again every four ticks), pours no water over the brine and sets
     * no block down, on the bare cauldron its last level left either; a click made anew does. A new ingot is taken still.
     */
    static void heldOnTaking(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos some = new BlockPos(1, 2, 1);
        BlockPos last = new BlockPos(4, 2, 1);
        BlockPos again = new BlockPos(1, 2, 4);
        BlockPos stone = new BlockPos(4, 2, 4);
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        helper.setBlock(some, brine(2, Ingot.HARDENED));
        helper.setBlock(last, brine(1, Ingot.HARDENED_DRY));
        helper.setBlock(again, brine(3, Ingot.HARDENED));
        helper.setBlock(stone, brine(2, Ingot.PLAIN));
        ItemStack blocks = new ItemStack(Items.STONE, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        press(helper, player, some);
        check(helper, player.getInventory().countItem(TecItems.HARDENED_STEEL.get()) == 1, "taken");
        helper.runAfterDelay(4, () -> press(helper, player, some));
        helper.runAfterDelay(8, () -> {
            press(helper, player, some);
            check(helper, helper.getBlockState(some) == brine(2, Ingot.NONE) && player.getMainHandItem().is(Items.WATER_BUCKET),
                    "held on, the brine stays: " + helper.getBlockState(some));
        });
        helper.runAfterDelay(20, () -> press(helper, player, last));
        helper.runAfterDelay(24, () -> {
            press(helper, player, last);
            check(helper, helper.getBlockState(last).is(Blocks.CAULDRON) && player.getMainHandItem().is(Items.WATER_BUCKET),
                    "nor into the cauldron its last brine left: " + helper.getBlockState(last));
        });
        helper.runAfterDelay(36, () -> {
            press(helper, player, last);
            check(helper, helper.getBlockState(last).is(Blocks.WATER_CAULDRON), "clicked anew, it fills it (the control): " + helper.getBlockState(last));
        });
        helper.runAfterDelay(48, () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            press(helper, player, again);
            helper.setBlock(again, brine(2, Ingot.HARDENED));
        });
        helper.runAfterDelay(52, () -> {
            press(helper, player, again);
            check(helper, helper.getBlockState(again) == brine(2, Ingot.NONE), "the next ingot is taken with the button held: " + helper.getBlockState(again));
        });
        helper.runAfterDelay(64, () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, blocks);
            press(helper, player, stone);
        });
        helper.runAfterDelay(68, () -> {
            press(helper, player, stone);
            check(helper, blocks.getCount() == 5 && helper.getBlockState(stone.above()).isAir(), "nor a block on it: " + blocks);
        });
        helper.runAfterDelay(80, () -> {
            press(helper, player, stone);
            check(helper, blocks.getCount() == 4 && helper.getBlockState(stone.above()).is(Blocks.STONE), "clicked anew, it is (the control): " + blocks);
            helper.succeed();
        });
    }

    /** In creative the game has what finds no room in the inventory vanish: the ingot lies at the player's feet instead. */
    static void fullCreative(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.CREATIVE);
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(pos.west())));
        for (int slot = 0; slot < player.getInventory().getNonEquipmentItems().size(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        helper.setBlock(pos, brine(2, Ingot.HARDENED));
        press(helper, player, pos);
        int there = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0),
                e -> e.getItem().is(TecItems.HARDENED_STEEL.get())).size();
        check(helper, helper.getBlockState(pos) == brine(2, Ingot.NONE) && there == 1, "taken, and dropped: " + there);
        helper.succeed();
    }

    /** Something else in the cauldron's place by the time a transaction commits stays there; what went in lies on it. */
    static void goneBeforeCommit(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        BlockPos at = helper.absolutePos(pos);
        for (boolean in : new boolean[] {true, false}) {
            helper.setBlock(pos, brine(2, in ? Ingot.NONE : Ingot.HARDENED));
            var bath = SteelQuenching.handler(helper.getLevel(), at);
            try (Transaction tx = Transaction.openRoot()) {
                int moved = in ? bath.insert(ItemResource.of(hot(helper)), 1, tx) : bath.extract(ItemResource.of(TecItems.HARDENED_STEEL.get()), 1, tx);
                check(helper, moved == 1, "one goes " + (in ? "in" : "out"));
                // without a neighbour's update or a drop: the block alone changes under the transaction
                helper.getLevel().setBlock(at, brine(2, Ingot.NONE), 0);
                helper.getLevel().setBlock(at, Blocks.STONE.defaultBlockState(), 0);
                tx.commit();
            }
            check(helper, helper.getBlockState(pos).is(Blocks.STONE), "the stone stays: " + helper.getBlockState(pos));
            check(helper, loose(helper, pos, TecItems.HARDENED_STEEL.get()) == (in ? 1 : 0), "what went in lies on it, what came out does not again");
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(0.9)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    /** Broken with an ingot in it, whichever it is, it leaves that ingot, one of it. */
    static void leavesItsIngot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(2, 2, 2);
        for (Ingot ingot : Ingot.values()) {
            helper.setBlock(pos, brine(1, ingot));
            Item item = SteelQuenching.lyingIn(helper.getBlockState(pos)).getItem();
            level.destroyBlock(helper.absolutePos(pos), false);
            var out = level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(0.9));
            check(helper, out.size() == (ingot == Ingot.NONE ? 0 : 1) && out.stream().allMatch(e -> e.getItem().is(item) && e.getItem().getCount() == 1),
                    ingot + " broken leaves " + out);
            out.forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    /** Pushed by a piston, the cauldron keeps its ingot, and none is left where it stood. */
    static void pistonMovesIt(GameTestHelper helper) {
        BlockPos piston = new BlockPos(1, 2, 2);
        helper.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
        helper.setBlock(piston.east(), brine(2, Ingot.HARDENED));
        helper.setBlock(piston.west(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(20, () -> {
            check(helper, helper.getBlockState(piston.east(2)) == brine(2, Ingot.HARDENED), "moved with its ingot: " + helper.getBlockState(piston.east(2)));
            check(helper, loose(helper, piston.east(), TecItems.HARDENED_STEEL.get()) == 0, "and none left behind");
            helper.succeed();
        });
    }

    /**
     * Something burning in the brine is put out for a level, as in water, and the ingot stays where it lies - in the last
     * level too, which leaves it alone in the cauldron; one with no brine left puts nothing out.
     */
    static void putsOutFire(GameTestHelper helper) {
        BlockState[][] cases = {
                {brine(1, Ingot.NONE), Blocks.CAULDRON.defaultBlockState()},
                {brine(3, Ingot.HARDENED), brine(2, Ingot.HARDENED)},
                {brine(1, Ingot.HARDENED), brine(1, Ingot.HARDENED_DRY)},
                {brine(1, Ingot.PLAIN), brine(1, Ingot.PLAIN_DRY)},
                {brine(1, Ingot.HARDENED_DRY), brine(1, Ingot.HARDENED_DRY)}};
        Map<BlockPos, Entity> burning = new HashMap<>();
        BlockPos[] at = {new BlockPos(1, 2, 1), new BlockPos(3, 2, 1), new BlockPos(5, 2, 1), new BlockPos(1, 2, 4), new BlockPos(4, 2, 4)};
        for (int i = 0; i < cases.length; i++) {
            helper.setBlock(at[i], cases[i][0]);
            Entity chicken = helper.spawnWithNoFreeWill(EntityTypes.CHICKEN, new Vec3(at[i].getX() + 0.5, at[i].getY() + 0.3, at[i].getZ() + 0.5));
            chicken.setRemainingFireTicks(400);
            TecGameTests.afterTest(helper, chicken::discard);
            burning.put(at[i], chicken);
        }
        helper.runAfterDelay(12, () -> {
            for (int i = 0; i < cases.length; i++) {
                check(helper, helper.getBlockState(at[i]) == cases[i][1], cases[i][0] + " should be " + cases[i][1] + ": " + helper.getBlockState(at[i]));
                check(helper, burning.get(at[i]).isOnFire() == (cases[i][0] == cases[i][1]), "burning only where there was no brine: " + cases[i][0]);
                check(helper, loose(helper, at[i], TecItems.HARDENED_STEEL.get()) + loose(helper, at[i], TecItems.STEEL_INGOT.get()) == 0, "nothing thrown out");
            }
            helper.succeed();
        });
    }

    /**
     * A stack of four red-hot ingots dropped into three levels of brine over a hopper: one at a time they are quenched, the
     * hopper drawing each out, a level each - three, and the fourth lies unquenched in the empty cauldron or was picked up
     * out of it by the hopper, still red-hot. Dropped where nothing draws it out, one is quenched and the rest wait.
     */
    static void fallsIn(GameTestHelper helper) {
        BlockPos drawn = new BlockPos(1, 4, 1);
        helper.setBlock(drawn.below(2), Blocks.CHEST);
        helper.setBlock(drawn.below(), hopperDown());
        BlockPos kept = new BlockPos(5, 4, 1);
        helper.setBlock(kept.below(), Blocks.STONE);
        ItemEntity[] waiting = new ItemEntity[1];
        for (BlockPos pos : new BlockPos[] {drawn, kept}) {
            helper.setBlock(pos, brine(3, Ingot.NONE));
            BlockPos at = helper.absolutePos(pos);
            ItemStack four = hot(helper);
            four.setCount(4);
            waiting[0] = new ItemEntity(helper.getLevel(), at.getX() + 0.5, at.getY() + 0.9, at.getZ() + 0.5, four, 0, 0, 0);
            helper.getLevel().addFreshEntity(waiting[0]);
        }
        helper.runAfterDelay(100, () -> {
            ChestBlockEntity chest = helper.getBlockEntity(drawn.below(2), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.HARDENED_STEEL.get()) == 3, "three quenched and drawn out: " + countIn(chest, TecItems.HARDENED_STEEL.get()));
            check(helper, countIn(chest, TecItems.RED_HOT_STEEL_INGOT.get()) + loose(helper, drawn, TecItems.RED_HOT_STEEL_INGOT.get()) <= 1,
                    "at most the fourth still hot");
            check(helper, helper.getBlockState(drawn).is(Blocks.CAULDRON), "a level each: the cauldron empty: " + helper.getBlockState(drawn));
            check(helper, helper.getBlockState(kept) == brine(2, Ingot.HARDENED), "one lies in the other: " + helper.getBlockState(kept));
            check(helper, waiting[0].isAlive() && waiting[0].getItem().getCount() == 3, "the other three wait: " + waiting[0].getItem());
            helper.succeed();
        });
    }

    /** A dispenser facing brine dips the ingot, which lies in it; the next it keeps while one lies there, and throws nothing. */
    static void dispenserDips(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        BlockPos dispenser = pos.west();
        helper.setBlock(pos, brine(3, Ingot.NONE));
        helper.setBlock(dispenser, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        DispenserBlockEntity held = helper.getBlockEntity(dispenser, DispenserBlockEntity.class);
        held.setItem(0, hot(helper));
        helper.setBlock(dispenser.west(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(10, () -> {
            check(helper, held.isEmpty() && helper.getBlockState(pos) == brine(2, Ingot.HARDENED), "dipped, and lies there: " + helper.getBlockState(pos));
            held.setItem(0, hot(helper));
            helper.setBlock(dispenser.west(), Blocks.AIR);
            helper.runAfterDelay(6, () -> {
                helper.setBlock(dispenser.west(), Blocks.REDSTONE_BLOCK);
                helper.runAfterDelay(10, () -> {
                    check(helper, held.countItem(TecItems.RED_HOT_STEEL_INGOT.get()) == 1 && helper.getBlockState(pos) == brine(2, Ingot.HARDENED),
                            "the next waits in the dispenser");
                    check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "nothing thrown out");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A pipe that keeps its connection: a quench and a draw only tried change nothing; three quenches spend three levels,
     * the third leaving the steel alone in the cauldron, which is empty once it is out and takes nothing more.
     */
    static void cachedBath(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, brine(3, Ingot.NONE));
        var cache = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, helper.absolutePos(pos), Direction.UP);
        var bath = cache.getCapability();
        ItemResource hardened = ItemResource.of(TecItems.HARDENED_STEEL.get());
        try (Transaction tx = Transaction.openRoot()) {
            check(helper, bath.insert(ItemResource.of(hot(helper)), 1, tx) == 1 && bath.insert(ItemResource.of(hot(helper)), 1, tx) == 0,
                    "it would take a hot one, and no second on top of it");
            check(helper, bath.getResource(0).equals(hardened) && bath.extract(0, hardened, 1, tx) == 1, "which could be drawn out");
        } // not committed
        check(helper, helper.getBlockState(pos) == brine(3, Ingot.NONE) && bath.getResource(0).isEmpty(), "only tried, nothing changed");
        check(helper, !bath.isValid(0, ItemResource.of(TecItems.STEEL_INGOT.get())), "a cold ingot is not taken");
        for (int left = 2; left >= 0; left--) {
            try (Transaction tx = Transaction.openRoot()) {
                check(helper, bath.insert(ItemResource.of(hot(helper)), 1, tx) == 1, "a hot one goes in");
                tx.commit();
            }
            check(helper, helper.getBlockState(pos) == (left == 0 ? brine(1, Ingot.HARDENED_DRY) : brine(left, Ingot.HARDENED)),
                    "a level spent: " + helper.getBlockState(pos));
            try (Transaction tx = Transaction.openRoot()) {
                check(helper, bath.extract(hardened, 1, tx) == 1, "and is drawn out");
                tx.commit();
            }
        }
        check(helper, helper.getBlockState(pos).is(Blocks.CAULDRON) && loose(helper, pos, TecItems.HARDENED_STEEL.get()) == 0, "an empty cauldron");
        try (Transaction tx = Transaction.openRoot()) {
            var now = cache.getCapability();
            check(helper, now == null || now.insert(ItemResource.of(hot(helper)), 1, tx) == 0, "which takes nothing more");
        }
        helper.succeed();
    }
}

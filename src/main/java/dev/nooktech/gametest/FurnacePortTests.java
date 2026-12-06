package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.BlastFurnaceBlockEntity;
import dev.nooktech.steel.BrickFurnaceBlock;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nooktech.steel.CokePusherBlock;
import dev.nooktech.steel.CokePusherBlockEntity;
import dev.nooktech.steel.FurnaceOutletBlock;
import dev.nooktech.steel.FurnacePorts;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * Where the brick furnaces give out at a side (steel.FurnacePorts; the user, 2026-11-26): the Coke Oven's Coke Pusher
 * pushing its coke out through the far door, dropped or into a chest there; two pushers, none; the Blast Furnace's Iron
 * Tap and Slag Notch each running its own out, turned to face out, lit a moment; one set where an outlet may not be
 * leaves the furnace unbuilt. The furnaces are SteelTests.build's, their fronts north: side +1 is east.
 */
final class FurnacePortTests {
    private FurnacePortTests() {}

    private static final BlockPos FRONT = new BlockPos(3, 1, 1);
    private static final Direction NORTH = Direction.NORTH;

    static void register() {
        test("furnace_ports_coke_pusher_drops_the_coke_out_of_the_far_door", 200, FurnacePortTests::pushDrops);
        test("furnace_ports_coke_pusher_fills_a_chest_at_the_far_door", 200, FurnacePortTests::pushChest);
        test("furnace_ports_two_coke_pushers_push_nothing", 120, FurnacePortTests::twoPushers);
        test("furnace_ports_iron_tap_and_slag_notch_run_out_their_own", 200, FurnacePortTests::outlets);
        test("furnace_ports_an_outlet_out_of_its_place_leaves_the_furnace_unbuilt", 80, FurnacePortTests::misplaced);
        test("furnace_ports_iron_tap_waits_over_a_rail_and_fills_the_cart_that_comes", 300, FurnacePortTests::tapOverRail);
        test("furnace_ports_the_chest_under_the_door_fills_before_an_iron_tap", 300, FurnacePortTests::belowFirst);
        test("furnace_ports_an_iron_tap_set_sideways_turns_before_its_first_run", 60, FurnacePortTests::turnedIdle);
        test("furnace_ports_a_coke_pusher_taken_away_mid_push_pushes_nothing", 200, FurnacePortTests::pusherTakenMidPush);
        test("furnace_ports_sulfur_pushed_out_where_only_the_coke_is_refused", 200, FurnacePortTests::sulfurPast);
    }

    /**
     * A chest under the Blast Furnace's door and an Iron Tap at its side (r24 review, GM-03): the pig iron goes into the
     * chest, none out of the tap; the chest filled, what comes after runs out of the tap.
     */
    static void belowFirst(GameTestHelper helper) {
        floor(helper);
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlockPos at = helper.absolutePos(FRONT);
        BlockPos tap = BrickStructure.at(at, NORTH, 1, FurnacePorts.OUTLET_LOW, 1);
        helper.getLevel().setBlockAndUpdate(tap, TecBlocks.IRON_TAP.get().defaultBlockState().setValue(FurnaceOutletBlock.FACING, Direction.EAST));
        helper.setBlock(FRONT.below(), Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(FRONT.below(), ChestBlockEntity.class);
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        BlockPos under = tap.east().below(FurnacePorts.OUTLET_LOW);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, furnace.formed(), "built whole"))
                .thenExecute(() -> furnace.setItem(BlastFurnaceBlockEntity.PIG_IRON, new ItemStack(TecItems.PIG_IRON.get(), 3)))
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, countIn(chest, TecItems.PIG_IRON.get()) == 3, "into the chest under its door: " + countIn(chest, TecItems.PIG_IRON.get()));
                    check(helper, lying(helper, under, 1.5, TecItems.PIG_IRON.get()) == 0, "none out of the tap");
                    for (int i = 0; i < chest.getContainerSize(); i++) {
                        chest.setItem(i, new ItemStack(Blocks.DIRT, 64));
                    }
                    furnace.setItem(BlastFurnaceBlockEntity.PIG_IRON, new ItemStack(TecItems.PIG_IRON.get(), 2));
                })
                .thenWaitUntil(() -> check(helper, lying(helper, under, 1.5, TecItems.PIG_IRON.get()) == 2,
                        "the chest full, out of the tap: " + lying(helper, under, 1.5, TecItems.PIG_IRON.get())))
                .thenSucceed();
    }

    /** An Iron Tap set facing along the wall, the furnace with nothing in it: turned to face out all the same. */
    static void turnedIdle(GameTestHelper helper) {
        floor(helper);
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlockPos tap = BrickStructure.at(helper.absolutePos(FRONT), NORTH, 1, FurnacePorts.OUTLET_LOW, 1);
        helper.getLevel().setBlockAndUpdate(tap, TecBlocks.IRON_TAP.get().defaultBlockState().setValue(FurnaceOutletBlock.FACING, Direction.SOUTH));
        helper.succeedWhen(() -> check(helper, helper.getLevel().getBlockState(tap).getValue(FurnaceOutletBlock.FACING) == Direction.EAST,
                "turned to face out before anything ran"));
    }

    /** The pusher broken while its ram goes in: nothing is pushed out of the far door, the coke kept. */
    static void pusherTakenMidPush(GameTestHelper helper) {
        CokeOvenBlockEntity oven = ovenWithPusher(helper, 1);
        BlockPos at = helper.absolutePos(FRONT);
        BlockPos out = FurnacePorts.doorOut(at, NORTH, 1);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, oven.doorsAt() > Long.MIN_VALUE / 2, "a push begun"))
                .thenExecute(() -> helper.getLevel().setBlockAndUpdate(FurnacePorts.pusherAt(at, NORTH, 1), Blocks.AIR.defaultBlockState()))
                .thenIdle(CokeOvenBlockEntity.PUSH_TICKS)
                .thenExecute(() -> {
                    check(helper, oven.getItem(CokeOvenBlockEntity.COKE).getCount() == 5 && oven.getItem(CokeOvenBlockEntity.SULFUR).getCount() == 1,
                            "its coke and sulfur kept: " + oven.getItem(CokeOvenBlockEntity.COKE));
                    check(helper, lying(helper, out, 1.5, TecItems.COKE.get()) == 0, "none dropped out of the far door");
                })
                .thenSucceed();
    }

    /** A chest at the far door with no room for coke but room for sulfur: the sulfur goes into it, the coke waits. */
    static void sulfurPast(GameTestHelper helper) {
        CokeOvenBlockEntity oven = ovenWithPusher(helper, -1);
        BlockPos out = FurnacePorts.doorOut(helper.absolutePos(FRONT), NORTH, -1);
        helper.getLevel().setBlockAndUpdate(out, Blocks.CHEST.defaultBlockState());
        ChestBlockEntity chest = (ChestBlockEntity) helper.getLevel().getBlockEntity(out);
        chest.setItem(0, new ItemStack(ModItems.SULFUR_DUST.get(), 1));
        for (int i = 1; i < chest.getContainerSize(); i++) {
            chest.setItem(i, new ItemStack(Blocks.DIRT, 64));
        }
        helper.succeedWhen(() -> {
            check(helper, countIn(chest, ModItems.SULFUR_DUST.get()) == 2 && oven.getItem(CokeOvenBlockEntity.SULFUR).isEmpty(),
                    "the sulfur into the chest: " + countIn(chest, ModItems.SULFUR_DUST.get()));
            check(helper, oven.getItem(CokeOvenBlockEntity.COKE).getCount() == 5, "the coke waits: " + oven.getItem(CokeOvenBlockEntity.COKE));
            check(helper, lying(helper, out, 2.0, TecItems.COKE.get()) == 0, "none dropped");
        });
    }

    /** Stone under it all, for what drops to land on. */
    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
    }

    /** The oven built, a pusher on side {@code side} facing in, coke and sulfur waiting in it. */
    private static CokeOvenBlockEntity ovenWithPusher(GameTestHelper helper, int side) {
        floor(helper);
        SteelTests.build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        BlockPos at = helper.absolutePos(FRONT);
        helper.getLevel().setBlockAndUpdate(FurnacePorts.pusherAt(at, NORTH, side),
                TecBlocks.COKE_PUSHER.get().defaultBlockState().setValue(CokePusherBlock.FACING, FurnacePorts.out(NORTH, -side)));
        CokeOvenBlockEntity oven = helper.getBlockEntity(FRONT, CokeOvenBlockEntity.class);
        oven.setItem(CokeOvenBlockEntity.COKE, new ItemStack(TecItems.COKE.get(), 5));
        oven.setItem(CokeOvenBlockEntity.SULFUR, new ItemStack(ModItems.SULFUR_DUST.get(), 1));
        return oven;
    }

    private static int lying(GameTestHelper helper, BlockPos absolute, double reach, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(absolute).inflate(reach)).stream()
                .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Nothing out from the far door: the coke and the sulfur dropped there, the pusher's ram sent in. */
    static void pushDrops(GameTestHelper helper) {
        CokeOvenBlockEntity oven = ovenWithPusher(helper, 1);
        BlockPos at = helper.absolutePos(FRONT);
        BlockPos out = FurnacePorts.doorOut(at, NORTH, 1);
        CokePusherBlockEntity pusher = (CokePusherBlockEntity) helper.getLevel().getBlockEntity(FurnacePorts.pusherAt(at, NORTH, 1));
        helper.succeedWhen(() -> {
            check(helper, oven.formed(), "built whole");
            check(helper, oven.getItem(CokeOvenBlockEntity.COKE).isEmpty() && oven.getItem(CokeOvenBlockEntity.SULFUR).isEmpty(),
                    "its coke and sulfur pushed out: " + oven.getItem(CokeOvenBlockEntity.COKE));
            check(helper, lying(helper, out, 1.2, TecItems.COKE.get()) == 5 && lying(helper, out, 1.2, ModItems.SULFUR_DUST.get()) == 1,
                    "dropped out of the far door: " + lying(helper, out, 1.2, TecItems.COKE.get()));
            check(helper, lying(helper, FurnacePorts.pusherAt(at, NORTH, 1), 1.0, TecItems.COKE.get()) == 0, "none on the pusher's side");
            check(helper, pusher.pushedAt() > Long.MIN_VALUE / 2, "its ram sent in");
        });
    }

    /** A chest out from the far door takes it all, nothing dropped. */
    static void pushChest(GameTestHelper helper) {
        CokeOvenBlockEntity oven = ovenWithPusher(helper, -1);
        BlockPos out = FurnacePorts.doorOut(helper.absolutePos(FRONT), NORTH, -1);
        helper.getLevel().setBlockAndUpdate(out, Blocks.CHEST.defaultBlockState());
        ChestBlockEntity chest = (ChestBlockEntity) helper.getLevel().getBlockEntity(out);
        helper.succeedWhen(() -> {
            check(helper, countIn(chest, TecItems.COKE.get()) == 5 && countIn(chest, ModItems.SULFUR_DUST.get()) == 1,
                    "into the chest: " + countIn(chest, TecItems.COKE.get()));
            check(helper, oven.getItem(CokeOvenBlockEntity.COKE).isEmpty(), "none left in the oven");
            check(helper, lying(helper, out, 2.0, TecItems.COKE.get()) == 0, "none dropped");
        });
    }

    /** A pusher each side: neither has a door to push through, so the coke stays. */
    static void twoPushers(GameTestHelper helper) {
        CokeOvenBlockEntity oven = ovenWithPusher(helper, 1);
        BlockPos at = helper.absolutePos(FRONT);
        helper.getLevel().setBlockAndUpdate(FurnacePorts.pusherAt(at, NORTH, -1),
                TecBlocks.COKE_PUSHER.get().defaultBlockState().setValue(CokePusherBlock.FACING, FurnacePorts.out(NORTH, 1)));
        helper.runAfterDelay(100, () -> {
            check(helper, oven.formed(), "built whole");
            check(helper, FurnacePorts.pusherSide(helper.getLevel(), at, NORTH) == 0, "no side works it");
            check(helper, oven.getItem(CokeOvenBlockEntity.COKE).getCount() == 5, "its coke kept: " + oven.getItem(CokeOvenBlockEntity.COKE));
            helper.succeed();
        });
    }

    /**
     * An Iron Tap in the east side's third course, set facing the wrong way, and a Slag Notch in the west side's fourth:
     * each turned to face out, the pig iron run out of the tap and the slag out of the notch, each dropped under its own
     * lip, each lit while it runs.
     */
    static void outlets(GameTestHelper helper) {
        floor(helper);
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlockPos at = helper.absolutePos(FRONT);
        BlockPos tap = BrickStructure.at(at, NORTH, 1, FurnacePorts.OUTLET_LOW, 1);
        BlockPos notch = BrickStructure.at(at, NORTH, -1, FurnacePorts.OUTLET_HIGH, 1);
        helper.getLevel().setBlockAndUpdate(tap, TecBlocks.IRON_TAP.get().defaultBlockState().setValue(FurnaceOutletBlock.FACING, Direction.SOUTH));
        helper.getLevel().setBlockAndUpdate(notch, TecBlocks.SLAG_NOTCH.get().defaultBlockState().setValue(FurnaceOutletBlock.FACING, Direction.WEST));
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        furnace.setItem(BlastFurnaceBlockEntity.PIG_IRON, new ItemStack(TecItems.PIG_IRON.get(), 3));
        furnace.setItem(BlastFurnaceBlockEntity.SLAG, new ItemStack(TecItems.SLAG.get(), 2));
        boolean[] lit = new boolean[2];
        helper.onEachTick(() -> {
            lit[0] |= helper.getLevel().getBlockState(tap).getValue(FurnaceOutletBlock.TAPPING);
            lit[1] |= helper.getLevel().getBlockState(notch).getValue(FurnaceOutletBlock.TAPPING);
        });
        helper.succeedWhen(() -> {
            check(helper, furnace.formed(), "built whole, the outlets standing for its bricks");
            check(helper, helper.getLevel().getBlockState(tap).getValue(FurnaceOutletBlock.FACING) == Direction.EAST,
                    "the tap turned to face out");
            check(helper, furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).isEmpty() && furnace.getItem(BlastFurnaceBlockEntity.SLAG).isEmpty(),
                    "both run out");
            BlockPos tapOut = tap.east();
            BlockPos notchOut = notch.west();
            check(helper, lying(helper, tapOut.below(FurnacePorts.OUTLET_LOW), 1.2, TecItems.PIG_IRON.get()) == 3,
                    "the pig iron under the tap: " + lying(helper, tapOut.below(FurnacePorts.OUTLET_LOW), 1.2, TecItems.PIG_IRON.get()));
            check(helper, lying(helper, notchOut.below(FurnacePorts.OUTLET_HIGH), 1.2, TecItems.SLAG.get()) == 2, "the slag under the notch");
            check(helper, lying(helper, notchOut.below(FurnacePorts.OUTLET_HIGH), 1.2, TecItems.PIG_IRON.get()) == 0, "no iron out of the notch");
            check(helper, lit[0] && lit[1], "each lit while it ran");
        });
    }

    /**
     * A rail on the ground under an Iron Tap's lip, no cart on it: the pig iron waits in the furnace, none dropped onto the
     * rail (as Nookworks' machines since its f1227370, MachineIO#railAt, followed down to where it would land); a chest
     * minecart come onto it is filled, as a hopper fills one.
     */
    static void tapOverRail(GameTestHelper helper) {
        floor(helper);
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlockPos at = helper.absolutePos(FRONT);
        BlockPos tap = BrickStructure.at(at, NORTH, 1, FurnacePorts.OUTLET_LOW, 1);
        helper.getLevel().setBlockAndUpdate(tap, TecBlocks.IRON_TAP.get().defaultBlockState().setValue(FurnaceOutletBlock.FACING, Direction.EAST));
        BlockPos rail = tap.east().below(FurnacePorts.OUTLET_LOW);
        helper.getLevel().setBlockAndUpdate(rail, Blocks.RAIL.defaultBlockState());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        furnace.setItem(BlastFurnaceBlockEntity.PIG_IRON, new ItemStack(TecItems.PIG_IRON.get(), 3));
        net.minecraft.world.entity.vehicle.minecart.MinecartChest[] cart = new net.minecraft.world.entity.vehicle.minecart.MinecartChest[1];
        helper.startSequence().thenExecuteAfter(80, () -> {
            check(helper, furnace.formed(), "built whole");
            check(helper, furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).getCount() == 3, "the pig iron waits: " + furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON));
            check(helper, lying(helper, rail, 1.5, TecItems.PIG_IRON.get()) == 0, "none on the rail");
            cart[0] = new net.minecraft.world.entity.vehicle.minecart.MinecartChest(net.minecraft.world.entity.EntityTypes.CHEST_MINECART, helper.getLevel());
            cart[0].setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(rail));
            helper.getLevel().addFreshEntity(cart[0]);
            TecGameTests.afterTest(helper, cart[0]::discard);
        }).thenWaitUntil(() -> {
            check(helper, countIn(cart[0], TecItems.PIG_IRON.get()) == 3, "into the cart: " + countIn(cart[0], TecItems.PIG_IRON.get()));
            check(helper, furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).isEmpty(), "none left in the furnace");
        }).thenSucceed();
    }

    /** An Iron Tap in the hearth's course, where no outlet may be: the furnace falls short there. */
    static void misplaced(GameTestHelper helper) {
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlockPos at = helper.absolutePos(FRONT);
        BlockPos wrong = BrickStructure.at(at, NORTH, 1, 1, 1);
        helper.getLevel().setBlockAndUpdate(wrong, TecBlocks.IRON_TAP.get().defaultBlockState());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        helper.runAfterDelay(40, () -> {
            check(helper, !furnace.formed() && !helper.getBlockState(FRONT).getValue(BrickFurnaceBlock.FORMED), "not built");
            check(helper, wrong.equals(BrickStructure.BLAST_FURNACE.wrong(helper.getLevel(), at, NORTH)), "it is where it falls short");
            helper.succeed();
        });
    }
}

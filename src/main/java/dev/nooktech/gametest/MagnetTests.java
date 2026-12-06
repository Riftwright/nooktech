package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;

import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.magnet.ShortRangeMagnetChestBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.steel.DesulfurizerBlockEntity;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The Short-Range Magnet Chest (magnet.ShortRangeMagnetChestBlockEntity) and what it was made for, the Desulfurizer's dust
 * out of its flue (the user, 2026-10-31): it pulls what lies within a block of it and nothing further, waits out a pickup
 * delay, is drawn from by a hopper and gives up what it holds when broken; the Desulfurizer puffs its dust into its flue,
 * where it lies for good, a stack at most, the rest waiting inside, and hands nothing to the chest beside it - which pulls
 * it out of the flue. What a running belt carries past it, it leaves to the belt.
 */
final class MagnetTests {
    static void register() {
        test("short_range_magnet_chest_pulls_only_what_lies_within_a_block", 100, MagnetTests::reach);
        test("short_range_magnet_chest_is_drawn_from_by_a_hopper_and_spills_when_broken", 100, MagnetTests::hopperAndBreak);
        test("a_desulfurizer_puffs_its_dust_into_its_flue_a_stack_at_most", 200, MagnetTests::flue);
        test("a_short_range_magnet_chest_takes_a_desulfurizers_dust_out_of_its_flue", 200, MagnetTests::desulfurizer);
        test("short_range_magnet_chest_leaves_what_a_running_belt_carries", 300, MagnetTests::belt);
    }

    private static ShortRangeMagnetChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.SHORT_RANGE_MAGNET_CHEST.get());
        return helper.getBlockEntity(pos, ShortRangeMagnetChestBlockEntity.class);
    }

    /** An apple beside it and one on a block over it are pulled; one two blocks off, and one still in its pickup delay, are not. */
    static void reach(GameTestHelper helper) {
        ShortRangeMagnetChestBlockEntity chest = chest(helper, new BlockPos(3, 1, 3));
        helper.spawnItem(Items.APPLE, new Vec3(4.5, 1.2, 3.5));
        helper.spawnItem(Items.BREAD, new Vec3(3.5, 2.6, 4.5));
        ItemEntity far = helper.spawnItem(Items.CARROT, new Vec3(5.5, 1.2, 3.5));
        ItemEntity held = helper.spawnItem(Items.STICK, new Vec3(2.5, 1.2, 3.5));
        held.setPickUpDelay(1000);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, countIn(chest, Items.APPLE) == 1 && countIn(chest, Items.BREAD) == 1,
                        "the apple beside it and the bread over the block beside it are pulled in"))
                .thenExecuteAfter(20, () -> {
                    check(helper, countIn(chest, Items.CARROT) == 0 && far.isAlive(), "the carrot two blocks off is left lying");
                    check(helper, countIn(chest, Items.STICK) == 0 && held.isAlive(), "the stick still in its pickup delay is left");
                })
                .thenSucceed();
    }

    /**
     * Beside a run of belts its Motor turns, into a chest at its end: an apple carried past the magnet chest goes on into
     * the end chest. The Motor run dry and the run stood, bread set on the belt beside it is pulled in.
     */
    static void belt(GameTestHelper helper) {
        BlockPos end = new BlockPos(6, 1, 3);
        helper.setBlock(end, Blocks.CHEST);
        for (int x = 0; x <= 5; x++) {
            TecGameTests.place(helper, new BlockPos(x, 1, 3),
                    TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        ShortRangeMagnetChestBlockEntity chest = chest(helper, new BlockPos(3, 1, 4));
        helper.setBlock(new BlockPos(0, 1, 2), ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.SOUTH));
        MotorBlockEntity motor = helper.getBlockEntity(new BlockPos(0, 1, 2), MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        double onBelt = 1 + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05;
        helper.spawnItem(Items.APPLE, new Vec3(0.5, onBelt, 3.5));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, countIn(helper.getBlockEntity(end, ChestBlockEntity.class), Items.APPLE) == 1,
                        "the apple should be carried past the magnet chest into the chest at the run's end"))
                .thenExecute(() -> {
                    check(helper, countIn(chest, Items.APPLE) == 0, "the magnet chest leaves the apple the belt carries");
                    motor.energy().set(0);
                })
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(new BlockPos(3, 1, 3)).getValue(ConveyorBeltBlock.RUNNING),
                        "its Motor run dry, the run should stop"))
                .thenExecute(() -> helper.spawnItem(Items.BREAD, new Vec3(3.5, onBelt, 3.5)))
                .thenWaitUntil(() -> check(helper, countIn(chest, Items.BREAD) == 1, "bread lying on the stood belt beside it is pulled in"))
                .thenSucceed();
    }

    /** A hopper under it draws out of it as out of a chest; broken, what it held spills (itself only to a pickaxe, as Nookworks' Magnet Chest). */
    static void hopperAndBreak(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.HOPPER);
        ShortRangeMagnetChestBlockEntity chest = chest(helper, new BlockPos(3, 2, 3));
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 3));
        BlockPos other = new BlockPos(5, 1, 3);
        ShortRangeMagnetChestBlockEntity full = chest(helper, other);
        full.setItem(4, new ItemStack(Items.GOLD_INGOT, 7));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, countIn(helper.getBlockEntity(new BlockPos(3, 1, 3), HopperBlockEntity.class), Items.IRON_INGOT) == 3,
                        "the hopper under it draws its iron out"))
                .thenExecute(() -> helper.destroyBlock(other))
                .thenWaitUntil(() -> {
                    List<ItemEntity> drops = helper.getEntities(EntityTypes.ITEM);
                    int gold = drops.stream().filter(item -> item.getItem().is(Items.GOLD_INGOT)).mapToInt(item -> item.getItem().getCount()).sum();
                    check(helper, gold == 7, "broken, its seven gold spill: " + gold);
                })
                .thenSucceed();
    }

    private static int lying(GameTestHelper helper, BlockPos pos) {
        int count = 0;
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, DesulfurizerBlockEntity.flue(helper.absolutePos(pos)))) {
            if (item.getItem().is(ModItems.SULFUR_DUST.get())) {
                count += item.getItem().getCount();
            }
        }
        return count;
    }

    /**
     * Five dust in it puff out into its flue and come to lie there, inside its stack, for good; a chest beside it gets
     * none. Sixty-four more: fifty-nine join them, a stack, and five wait inside until the flue is cleared.
     */
    static void flue(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, TecBlocks.DESULFURIZER.get());
        DesulfurizerBlockEntity stack = helper.getBlockEntity(at, DesulfurizerBlockEntity.class);
        helper.setBlock(at.east(), Blocks.CHEST);
        stack.setItem(DesulfurizerBlockEntity.RESULT, new ItemStack(ModItems.SULFUR_DUST.get(), 5));
        double top = helper.absolutePos(at).getY() + 1.0;
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, lying(helper, at) == 5 && stack.getItem(DesulfurizerBlockEntity.RESULT).isEmpty(),
                        "the five puff out into its flue: " + lying(helper, at)))
                .thenExecuteAfter(30, () -> {
                    for (ItemEntity item : helper.getEntities(EntityTypes.ITEM)) {
                        check(helper, item.getY() < top - 0.1 && item.getY() > top - 0.3, "it lies inside the stack, on the flue's floor: y " + (item.getY() - top + 1));
                        check(helper, item.getAge() < 0, "and never despawns there");
                    }
                    check(helper, countIn(helper.getBlockEntity(at.east(), ChestBlockEntity.class), ModItems.SULFUR_DUST.get()) == 0,
                            "the chest beside it gets none");
                    stack.setItem(DesulfurizerBlockEntity.RESULT, new ItemStack(ModItems.SULFUR_DUST.get(), 64));
                })
                .thenWaitUntil(() -> check(helper, lying(helper, at) == 64, "a stack lies there: " + lying(helper, at)))
                .thenExecuteAfter(20, () -> {
                    check(helper, stack.getItem(DesulfurizerBlockEntity.RESULT).getCount() == 5 && lying(helper, at) == 64,
                            "and the other five wait inside: " + stack.getItem(DesulfurizerBlockEntity.RESULT));
                    helper.getEntities(EntityTypes.ITEM).forEach(ItemEntity::discard);
                })
                .thenWaitUntil(() -> check(helper, lying(helper, at) == 5 && stack.getItem(DesulfurizerBlockEntity.RESULT).isEmpty(),
                        "the flue cleared, they puff out too"))
                .thenSucceed();
    }

    /** A Short-Range Magnet Chest beside a Desulfurizer takes the dust it puffs into its flue. */
    static void desulfurizer(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, TecBlocks.DESULFURIZER.get());
        DesulfurizerBlockEntity stack = helper.getBlockEntity(at, DesulfurizerBlockEntity.class);
        ShortRangeMagnetChestBlockEntity chest = chest(helper, at.west());
        stack.setItem(DesulfurizerBlockEntity.RESULT, new ItemStack(ModItems.SULFUR_DUST.get(), 9));
        helper.succeedWhen(() -> check(helper, countIn(chest, ModItems.SULFUR_DUST.get()) == 9 && lying(helper, at) == 0,
                "the chest takes the nine out of the flue: " + countIn(chest, ModItems.SULFUR_DUST.get())));
    }

    private MagnetTests() {}
}

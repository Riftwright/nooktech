package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.steel.BrickFurnaceBlock;
import dev.nooktech.steel.BrickStructure;
import dev.nookworks.feature.WrenchRecovery;
import dev.nookworks.item.WrenchItem;
import dev.nookworks.item.WrenchMode;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Nookworks' Wrench in its Recover mode takes the add-on's machines and fittings up (#nookworks:wrench_pickup; the user,
 * 2026-11-14: 「回収できるようにしてくだされ」): each one set down on its own and clicked is gone, its item in the
 * inventory. (A Sorting Tunnel over a belt, which leaves the belt: TunnelTests.)
 */
final class WrenchTests {
    private WrenchTests() {}

    static void register() {
        test("wrench_takes_up_the_add_on_s_machines_and_fittings", 20, WrenchTests::takesUp);
        test("wrench_leaves_a_built_coke_ovens_door_as_it_stands", 200, helper -> doorStays(helper, BrickStructure.COKE_OVEN, TecBlocks.COKE_OVEN.get()));
        test("wrench_leaves_a_built_blast_furnaces_door_as_it_stands", 200, helper -> doorStays(helper, BrickStructure.BLAST_FURNACE, TecBlocks.BLAST_FURNACE.get()));
    }

    /**
     * A built furnace's door is not turned by the Wrench (the user, 2026-12-14: 「まわらないようにして」), which left it
     * unbuilt: a plain click opens its screen as with anything else held, a sneaking one does nothing, and the Wrench is
     * not worn. A brick taken out, the door turns as any machine does, both ways.
     */
    private static void doorStays(GameTestHelper helper, BrickStructure structure, Block door) {
        SteelTests.build(helper, structure, SteelTests.FRONT, door);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos brick = structure.bricks(helper.absolutePos(SteelTests.FRONT), Direction.NORTH).iterator().next();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(SteelTests.FRONT).getValue(BrickFurnaceBlock.FORMED), "built"))
                .thenExecute(() -> {
                    check(helper, opens(helper, player, false), "a plain click opens its screen");
                    check(helper, faces(helper) == Direction.NORTH, "and leaves the door as it stands: " + faces(helper));
                    check(helper, !opens(helper, player, true), "a sneaking click opens nothing");
                    check(helper, faces(helper) == Direction.NORTH, "and turns nothing: " + faces(helper));
                    check(helper, player.getMainHandItem().getDamageValue() == 0, "the Wrench is not worn by it");
                })
                .thenExecuteAfter(60, () -> check(helper, helper.getBlockState(SteelTests.FRONT).getValue(BrickFurnaceBlock.FORMED), "it stands built still"))
                .thenExecute(() -> helper.getLevel().setBlockAndUpdate(brick, Blocks.AIR.defaultBlockState()))
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(SteelTests.FRONT).getValue(BrickFurnaceBlock.FORMED), "broken open"))
                .thenExecute(() -> {
                    check(helper, !opens(helper, player, false) && faces(helper) == Direction.EAST, "not built, it turns: " + faces(helper));
                    check(helper, !opens(helper, player, true) && faces(helper) == Direction.NORTH, "and turns back: " + faces(helper));
                })
                .thenSucceed();
    }

    private static Direction faces(GameTestHelper helper) {
        return TecMachineBlock.front(helper.getBlockState(SteelTests.FRONT));
    }

    /** {@code player}'s whole click with a new Wrench on the door's front, as the server makes one: whether it opened a screen. */
    private static boolean opens(GameTestHelper helper, ServerPlayer player, boolean sneaking) {
        player.closeContainer();
        player.setShiftKeyDown(sneaking);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        BlockPos at = helper.absolutePos(SteelTests.FRONT);
        try {
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at).relative(Direction.NORTH, 0.5), Direction.NORTH, at, false));
            return player.containerMenu != player.inventoryMenu;
        } catch (RuntimeException refused) {
            // the test's stand-in player cannot be sent a screen, which says one was opened (ScreenTests#motorAfterItems)
            if (String.valueOf(refused.getMessage()).contains("open_screen")) {
                return true;
            }
            throw refused;
        }
    }

    static void takesUp(GameTestHelper helper) {
        List<Block> blocks = new ArrayList<>();
        for (Holder<Block> holder : BuiltInRegistries.BLOCK.getTagOrEmpty(WrenchRecovery.PICKUP)) {
            if (holder.value().builtInRegistryHolder().key().identifier().getNamespace().equals(NookTech.MODID)) {
                blocks.add(holder.value());
            }
        }
        check(helper, blocks.size() >= 40, "the add-on's machines and fittings are in the Wrench's list: " + blocks.size());
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        WrenchItem.setMode(wrench, WrenchMode.RECOVER);
        List<String> wrong = new ArrayList<>();
        BlockPos at = new BlockPos(3, 1, 3);
        for (Block block : blocks) {
            helper.setBlock(at, block.defaultBlockState());
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, wrench.copy());
            BlockPos abs = helper.absolutePos(at);
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
            if (!helper.getBlockState(at).isAir() || player.getInventory().countItem(block.asItem()) < 1) {
                wrong.add(block.builtInRegistryHolder().key().identifier().getPath() + " (" + helper.getBlockState(at) + ")");
            }
            helper.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
            helper.setBlock(at.above(), net.minecraft.world.level.block.Blocks.AIR);
        }
        check(helper, wrong.isEmpty(), "taken up, each into the inventory: not " + wrong);
        helper.succeed();
    }
}

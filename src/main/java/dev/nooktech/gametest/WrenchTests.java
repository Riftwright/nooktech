package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.NookTech;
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

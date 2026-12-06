package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.block.PipeSides;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The batteries, and the steam plant: Boiler to Turbine, fed and drawn on at its outside, and kept whole. */
final class PowerTests {
    static void register() {
        test("a_battery_takes_in_at_its_inputs_and_gives_out_at_its_back", PowerTests::batteryFlow);
        test("a_battery_keeps_its_charge_when_broken", PowerTests::batteryKeeps);
        test("a_large_batterys_upper_half_reaches_its_store", PowerTests::largeBattery);
    }

    private static int insert(GameTestHelper helper, BlockPos pos, Direction side, int amount) {
        var handler = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), side);
        if (handler == null) {
            return -1;
        }
        try (Transaction transaction = Transaction.openRoot()) {
            int put = handler.insert(amount, transaction);
            transaction.commit();
            return put;
        }
    }

    static void batteryFlow(GameTestHelper helper) {
        // facing north: its gauge north, its back (south) out, the rest in - as any battery is set down
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, ((BatteryBlock) TecBlocks.BATTERY.get()).defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        helper.setBlock(pos.south(), ModBlocks.CRUSHER.get());
        check(helper, insert(helper, pos, Direction.EAST, 10_000) == BatteryBlockEntity.RATE, "an input face takes its rate a tick");
        check(helper, insert(helper, pos, Direction.SOUTH, 10_000) == 0, "the output face takes nothing in");
        check(helper, helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), Direction.NORTH) == null,
                "the gauge face has no terminal");
        helper.succeedWhen(() -> check(helper, helper.getBlockEntity(pos.south(), CrusherBlockEntity.class).energyStored() > 0,
                "the battery should push power out of its back into the crusher"));
    }

    static void batteryKeeps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, TecBlocks.BATTERY.get());
        helper.getBlockEntity(pos, BatteryBlockEntity.class).energy().set(500_000_000);
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        helper.succeedWhen(() -> check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(),
                e -> e.getItem().is(TecBlocks.BATTERY.get().asItem())
                        && Integer.valueOf(500_000_000).equals(e.getItem().get(ModDataComponents.HELD_ENERGY.get()))).size() == 1,
                "the broken battery should drop holding its half a billion FE"));
    }

    static void largeBattery(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        BlockState lower = TecBlocks.LARGE_BATTERY.get().defaultBlockState();
        helper.setBlock(pos, lower);
        helper.setBlock(pos.above(), lower.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER));
        check(helper, insert(helper, pos.above(), Direction.UP, 100_000) == BatteryBlockEntity.LARGE_RATE,
                "the upper half's top takes power in, at the large battery's rate");
        check(helper, helper.getBlockEntity(pos, BatteryBlockEntity.class).energyStored() == BatteryBlockEntity.LARGE_RATE,
                "into the store in the lower half");
        helper.succeed();
    }

    private PowerTests() {}
}

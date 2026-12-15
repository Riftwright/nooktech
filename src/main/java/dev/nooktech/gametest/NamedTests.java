package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.nooktech.NookTech;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.SortingTunnelBlockEntity;
import dev.nooktech.packing.Bales;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nookworks.block.MachineBellBlock;
import dev.nookworks.block.entity.Named;
import dev.nookworks.experience.Move;
import dev.nookworks.machine.MachineAlerts;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * What the user settled on 2026-12-14, with Nookworks' next: a machine keeps the name it was given at an anvil, and a
 * Machine Bell hears the Tar Still anywhere on its tower.
 */
final class NamedTests {
    private static final Component GIVEN = Component.literal("Ores");

    private NamedTests() {}

    static void register() {
        test("named_a_machine_keeps_its_anvil_name_set_down_and_taken_up", NamedTests::namesKept);
        test("named_a_tunnel_laid_over_a_belt_keeps_its_name", NamedTests::overABelt);
        test("named_a_machine_bell_on_the_tar_stills_tower_hears_it", 60, NamedTests::bellByTower);
    }

    /**
     * Every block of the add-on's that goes by a name ({@link Named}: its machines, the belts' tunnels and the Stock
     * Sensor), and the two of Nookworks' whose drops are the add-on's to make, goes by the name its item had and has it on
     * its item again when broken; one with no name drops with none. As Nookworks' own test of its.
     */
    private static void namesKept(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        BlockPos at = new BlockPos(3, 2, 3);
        int seen = 0;
        check(helper, Bales.on(), "the Baler is the add-on's machine");
        for (Block block : BuiltInRegistries.BLOCK) {
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            boolean ours = id.startsWith(NookTech.MODID + ":") || block.asItem() == ModRecycling.BALER.get() || block == ModBlocks.STIRRING_TANK.get();
            if (!ours || !(block instanceof EntityBlock entity) || block.asItem() == Items.AIR) {
                continue;
            }
            BlockEntity sample = entity.newBlockEntity(helper.absolutePos(at), block.defaultBlockState());
            if (!(sample instanceof Named)) {
                if (sample instanceof MenuProvider && !(block == TecBlocks.LONG_HOPPER_INTAKE.get() || block == TecBlocks.LONG_HOPPER_OUTLET.get()
                        || block == TecBlocks.SHORT_RANGE_MAGNET_CHEST.get())) {
                    problems.add(id + " has a screen and goes by no name");
                }
                continue;
            }
            seen++;
            for (boolean named : new boolean[] {true, false}) {
                clear(helper, at);
                ItemStack stack = new ItemStack(block);
                if (named) {
                    stack.set(DataComponents.CUSTOM_NAME, GIVEN);
                }
                setDown(helper, stack, at.below(), Direction.UP);
                BlockEntity set = helper.getLevel().getBlockEntity(helper.absolutePos(at));
                BlockState state = helper.getBlockState(at);
                if (!state.is(block) || !(set instanceof Named machine)) {
                    problems.add(id + " was not set down: " + state);
                    break;
                }
                Component own = named ? GIVEN : block.getName();
                if (!machine.getName().equals(own) || !machine.getDisplayName().equals(own) || machine.hasCustomName() != named) {
                    problems.add(id + " goes by " + machine.getName().getString() + " / " + machine.getDisplayName().getString());
                }
                List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(at), set, null, ItemStack.EMPTY);
                ItemStack back = drops.stream().filter(s -> s.is(block.asItem())).findFirst().orElse(ItemStack.EMPTY);
                if (back.isEmpty()) {
                    problems.add(id + " dropped " + drops);
                } else if (!Objects.equals(back.get(DataComponents.CUSTOM_NAME), named ? GIVEN : null)) {
                    problems.add(id + " dropped with the name " + back.get(DataComponents.CUSTOM_NAME));
                }
            }
        }
        clear(helper, at);
        check(helper, problems.isEmpty(), String.join(" | ", problems));
        check(helper, seen >= 40, "the machines were looked at: " + seen);
        helper.succeed();
    }

    /** A tunnel laid over a belt goes by its item's name, as one set on the ground does. */
    private static void overABelt(GameTestHelper helper) {
        BlockPos belt = new BlockPos(2, 2, 2);
        helper.setBlock(belt, TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        ItemStack stack = new ItemStack(TecItems.SORTING_TUNNEL.get());
        stack.set(DataComponents.CUSTOM_NAME, GIVEN);
        setDown(helper, stack, belt, Direction.UP);
        SortingTunnelBlockEntity tunnel = helper.getBlockEntity(belt, SortingTunnelBlockEntity.class);
        check(helper, tunnel.overBelt() && GIVEN.equals(tunnel.getDisplayName()), "over the belt, by its name: " + tunnel.getDisplayName().getString());
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(belt), helper.getLevel(), helper.absolutePos(belt), tunnel, null, ItemStack.EMPTY);
        check(helper, drops.size() == 1 && GIVEN.equals(drops.get(0).get(DataComponents.CUSTOM_NAME)), "and off it with the name: " + drops);
        helper.succeed();
    }

    /**
     * A Machine Bell beside a Distillation Column or the Condenser of a whole Tar Still hears it stop, as one beside its base
     * does; with its Condenser gone, only at its base. As Nookworks' own test of its Vacuum Distiller.
     */
    private static void bellByTower(GameTestHelper helper) {
        BlockPos base = new BlockPos(2, 1, 2);
        int top = TarStillBlockEntity.COLUMNS + 1;
        helper.setBlock(base, TecBlocks.TAR_STILL.get());
        for (int up = 1; up < top; up++) {
            helper.setBlock(base.above(up), ModBlocks.DISTILLATION_COLUMN.get());
        }
        helper.setBlock(base.above(top), ModBlocks.CONDENSER.get());
        TarStillBlockEntity still = helper.getBlockEntity(base, TarStillBlockEntity.class);
        for (int up = 0; up <= top; up++) {
            check(helper, MachineAlerts.at(helper.getLevel(), helper.absolutePos(base.above(up))) == still, "the still's own, " + up + " up");
        }
        helper.setBlock(base.above(top + 1), ModBlocks.DISTILLATION_COLUMN.get());
        check(helper, MachineAlerts.at(helper.getLevel(), helper.absolutePos(base.above(top + 1))) == null, "one set over its Condenser is not");
        helper.setBlock(base.above(top + 1), Blocks.AIR);
        Move.insert(still.fluids(), FluidResource.of(TecFluids.COAL_TAR.get()), 1000);
        helper.runAfterDelay(25, () -> {
            check(helper, still.guiStatus() == MachineStatus.NO_POWER, "it stands for want of power: " + still.guiStatus());
            for (int up = 0; up <= top; up++) {
                check(helper, MachineBellBlock.machineStopped(helper.getLevel(), helper.absolutePos(base.above(up).east())), "heard " + up + " up");
            }
            helper.setBlock(base.above(top), Blocks.AIR);
            check(helper, MachineAlerts.at(helper.getLevel(), helper.absolutePos(base.above(1))) == null
                    && MachineAlerts.at(helper.getLevel(), helper.absolutePos(base)) == still, "a tower with its Condenser gone is told of at its base alone");
            helper.succeed();
        });
    }

    /** A clear place round {@code at}, stone under it. */
    private static void clear(GameTestHelper helper, BlockPos at) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 3, 1))) {
            helper.setBlock(pos, Blocks.AIR);
        }
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, -1, 1))) {
            helper.setBlock(pos, Blocks.STONE);
        }
    }

    /** {@code stack} used by hand on the {@code face} of the block at {@code clicked}. */
    private static void setDown(GameTestHelper helper, ItemStack stack, BlockPos clicked, Direction face) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(clicked);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false)));
    }
}

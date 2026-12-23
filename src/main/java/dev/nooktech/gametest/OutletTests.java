package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.woodcutting.WoodcutterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/**
 * What the add-on's machines make waits in them for another mod's pipe, funnel or arm that draws it, and with none falls
 * as it always has (Nookworks' machine.ForeignOutlets, told what is asked by registry.TecCapabilities.AnyFace and asked by
 * machine.OutputBuffer where a result would be dropped): the user's word of 2026-12-20, for Nookworks' machines and the
 * add-on's alike. The pipes here are played by the test, through the handler every other mod is given and with NeoForge's
 * own way of moving a thing ({@link ResourceHandlerUtil#move}), which looks first and asks only for what it sees - as in
 * Nookworks' own tests of the rule (its ForeignOutletTests, which also cover how long what is only looked at waits).
 */
final class OutletTests {
    private OutletTests() {}

    private static final BlockPos AT = new BlockPos(3, 4, 3);
    private static final int MADE = 7;
    /** Every machine of the add-on that lets what it makes fall out of its result slots, by a name for its tests. */
    private static final Map<String, Supplier<? extends Block>> MACHINES = new LinkedHashMap<>();

    static {
        MACHINES.put("electric_sifter", TecBlocks.ELECTRIC_SIFTER);
        MACHINES.put("fishing_machine", TecBlocks.FISHING_MACHINE);
        MACHINES.put("enchanter", TecBlocks.ENCHANTER);
        MACHINES.put("enchantment_extractor", TecBlocks.ENCHANTMENT_EXTRACTOR);
        MACHINES.put("wire_drawer", TecBlocks.WIRE_DRAWER);
        MACHINES.put("centrifuge", TecBlocks.CENTRIFUGE);
        MACHINES.put("pumpkin_carver", TecBlocks.PUMPKIN_CARVER);
        MACHINES.put("woodcutter", TecBlocks.WOODCUTTER);
        MACHINES.put("powered_smithing_table", TecBlocks.POWERED_SMITHING_TABLE);
        MACHINES.put("powered_loom", TecBlocks.POWERED_LOOM);
        MACHINES.put("auto_crafter", TecBlocks.AUTO_CRAFTER);
        MACHINES.put("block_breaker", TecBlocks.BLOCK_BREAKER);
        MACHINES.put("sinter_machine", TecBlocks.SINTER_MACHINE);
        MACHINES.put("lime_kiln", TecBlocks.LIME_KILN);
        MACHINES.put("converter", TecBlocks.CONVERTER);
        MACHINES.put("arc_furnace", TecBlocks.ARC_FURNACE);
        MACHINES.put("tar_still", TecBlocks.TAR_STILL);
        MACHINES.put("dye_works", TecBlocks.DYE_WORKS);
    }

    static void register() {
        MACHINES.forEach((name, block) -> {
            test("draws_what_a_" + name + "_made", 300, h -> draws(h, block.get()));
            test("is_not_there_and_what_a_" + name + "_made_falls", 80, h -> falls(h, block.get()));
        });
        test("with_no_room_has_what_was_made_wait_and_gone_lets_it_fall", 600, OutletTests::noRoom);
        test("with_no_room_has_the_wire_drawer_work_on_until_it_is_full", 900, OutletTests::worksOnUntilFull);
        test("that_passes_a_thing_over_lets_it_fall", 600, OutletTests::filtered);
        test("leaves_what_a_woodcutter_did_not_make_to_fall", 200, OutletTests::stray);
        test("comes_after_a_chest_below", 100, OutletTests::chestBelow);
        test("that_drew_and_no_longer_looks_counts_while_its_block_stands", 500, OutletTests::stands);
    }

    private static void test(String name, int ticks, Consumer<GameTestHelper> body) {
        TecGameTests.test("another_mods_pipe_" + name, ticks, body);
    }

    /** Another mod's pipe: it keeps the handler the machine gave it, as NeoForge has it do. */
    static final class Pipe {
        private final BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> from;
        private final ItemStacksResourceHandler into = new ItemStacksResourceHandler(9);

        /** At the block at {@code at} (in the test's own places), asking from {@code side}. */
        Pipe(GameTestHelper helper, BlockPos at, @Nullable Direction side) {
            this.from = BlockCapabilityCache.create(Capabilities.Item.BLOCK, helper.getLevel(), helper.absolutePos(at), side);
        }

        /** Its other end is full. */
        Pipe jammed() {
            for (int slot = 0; slot < this.into.size(); slot++) {
                this.into.set(slot, ItemResource.of(Items.DIRT), 64);
            }
            return this;
        }

        /** Its other end is emptied. */
        void cleared() {
            for (int slot = 0; slot < this.into.size(); slot++) {
                this.into.set(slot, ItemResource.EMPTY, 0);
            }
        }

        void draw(int most) {
            ResourceHandlerUtil.move(this.from.getCapability(), this.into, thing -> true, most, null);
        }

        void draw(Item only) {
            ResourceHandlerUtil.move(this.from.getCapability(), this.into, thing -> thing.is(only), 1, null);
        }

        int got(Item item) {
            int got = 0;
            for (int slot = 0; slot < this.into.size(); slot++) {
                got += this.into.getResource(slot).is(item) ? this.into.getAmountAsInt(slot) : 0;
            }
            return got;
        }
    }

    static void every(GameTestHelper helper, int ticks, Runnable act) {
        int[] tick = {0};
        helper.onEachTick(() -> {
            if (++tick[0] % ticks == 0) {
                act.run();
            }
        });
    }

    private static TecMachineBlockEntity machine(GameTestHelper helper, Block block) {
        helper.setBlock(AT, block);
        return helper.getBlockEntity(AT, TecMachineBlockEntity.class);
    }

    /** The slots {@code machine} lets {@code stack} out of through some face: where it keeps what it made. */
    private static List<Integer> resultSlots(WorldlyContainer machine, ItemStack stack) {
        List<Integer> slots = new ArrayList<>();
        for (Direction face : Direction.values()) {
            for (int slot : machine.getSlotsForFace(face)) {
                if (!slots.contains(slot) && machine.canTakeItemThroughFace(slot, stack, face)) {
                    slots.add(slot);
                }
            }
        }
        return slots;
    }

    private static int resultSlot(GameTestHelper helper, TecMachineBlockEntity machine) {
        List<Integer> slots = resultSlots(machine, new ItemStack(Items.GRAVEL));
        check(helper, !slots.isEmpty(), machine.getBlockState().getBlock() + " lets what it made out of some slot");
        return slots.get(0);
    }

    /** How many of {@code item} lie about the machine at {@link #AT}: under it, on it, beside it. */
    static int lying(GameTestHelper helper, BlockPos at, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(3, 6, 3), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** A pipe on its side that comes by twice a second: what the machine made waits for it, all of it drawn, none let fall. */
    private static void draws(GameTestHelper helper, Block block) {
        TecMachineBlockEntity machine = machine(helper, block);
        int slot = resultSlot(helper, machine);
        Pipe pipe = new Pipe(helper, AT, Direction.EAST);
        every(helper, 10, () -> pipe.draw(1));
        helper.startSequence().thenExecuteAfter(21, () -> machine.setItem(slot, new ItemStack(Items.GRAVEL, MADE)))
                .thenWaitUntil(() -> {
                    check(helper, lying(helper, AT, Items.GRAVEL) == 0, "none falls: " + lying(helper, AT, Items.GRAVEL) + ", " + pipe.got(Items.GRAVEL) + " drawn");
                    check(helper, pipe.got(Items.GRAVEL) == MADE && machine.getItem(slot).isEmpty(),
                            "all drawn: " + pipe.got(Items.GRAVEL) + ", " + machine.getItem(slot) + " kept");
                }).thenSucceed();
    }

    /** With nothing set on it, a machine lets what it makes fall as it always has. */
    private static void falls(GameTestHelper helper, Block block) {
        TecMachineBlockEntity machine = machine(helper, block);
        int slot = resultSlot(helper, machine);
        helper.startSequence().thenExecuteAfter(5, () -> machine.setItem(slot, new ItemStack(Items.GRAVEL, MADE)))
                .thenWaitUntil(() -> check(helper, lying(helper, AT, Items.GRAVEL) == MADE && machine.getItem(slot).isEmpty(),
                        "it falls: " + lying(helper, AT, Items.GRAVEL) + ", " + machine.getItem(slot) + " kept")).thenSucceed();
    }

    /**
     * A pipe that asks with nowhere to put a thing: what the machine made waits in it, none dropped. The pipe gone (it asks
     * no more), it falls.
     */
    private static void noRoom(GameTestHelper helper) {
        TecMachineBlockEntity sifter = machine(helper, TecBlocks.ELECTRIC_SIFTER.get());
        int slot = resultSlot(helper, sifter);
        Pipe pipe = new Pipe(helper, AT, Direction.EAST).jammed();
        int[] tick = {0};
        helper.onEachTick(() -> {
            if (++tick[0] < 300 && tick[0] % 20 == 0) {
                pipe.draw(64);
            }
        });
        helper.startSequence().thenExecuteAfter(50, () -> sifter.setItem(slot, new ItemStack(Items.GRAVEL, MADE)))
                .thenExecuteAfter(240, () -> check(helper, sifter.getItem(slot).getCount() == MADE && lying(helper, AT, Items.GRAVEL) == 0,
                        "it waits for the pipe: " + sifter.getItem(slot) + ", " + lying(helper, AT, Items.GRAVEL) + " lying"))
                .thenWaitUntil(() -> check(helper, lying(helper, AT, Items.GRAVEL) == MADE && sifter.getItem(slot).isEmpty(),
                        "the pipe gone, it falls: " + lying(helper, AT, Items.GRAVEL))).thenSucceed();
    }

    /**
     * A Wire Drawer with a pipe that has no room: it draws on, its wire piled in its slot, until that is full, and then
     * stands for want of room, said so - nothing dropped. The pipe given room, it takes the wire and the drawer the rest
     * of its ingots.
     */
    private static void worksOnUntilFull(GameTestHelper helper) {
        TecMachineBlockEntity drawer = machine(helper, TecBlocks.WIRE_DRAWER.get());
        Item wire = TecItems.IRON_WIRE.get();
        Pipe pipe = new Pipe(helper, AT, Direction.UP).jammed();
        every(helper, 10, () -> {
            drawer.energy().set((int) drawer.energy().getCapacityAsLong());
            pipe.draw(64);
        });
        helper.startSequence().thenExecuteAfter(25, () -> {
            drawer.setItem(WireDrawerBlockEntity.OUTPUT, new ItemStack(wire, 56));
            drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.IRON_INGOT, 8));
        }).thenWaitUntil(() -> {
            check(helper, drawer.getItem(WireDrawerBlockEntity.OUTPUT).getCount() == 64 && drawer.machineStatus() == TecStatus.OUTPUT_BLOCKED,
                    "it draws on until its slot is full, and says it has no room: " + drawer.getItem(WireDrawerBlockEntity.OUTPUT) + ", "
                            + drawer.machineStatus());
            check(helper, lying(helper, AT, wire) == 0, "none dropped: " + lying(helper, AT, wire));
            check(helper, drawer.getItem(WireDrawerBlockEntity.INPUT).getCount() == 6, "two ingots drawn, four wires each, six waiting: "
                    + drawer.getItem(WireDrawerBlockEntity.INPUT));
        }).thenIdle(60).thenExecute(() -> {
            check(helper, drawer.getItem(WireDrawerBlockEntity.INPUT).getCount() == 6 && lying(helper, AT, wire) == 0,
                    "it stands so, nothing dropped: " + drawer.getItem(WireDrawerBlockEntity.INPUT) + ", " + lying(helper, AT, wire) + " lying");
            pipe.cleared();
        }).thenWaitUntil(() -> check(helper, drawer.getItem(WireDrawerBlockEntity.INPUT).isEmpty() && pipe.got(wire) == 88 && lying(helper, AT, wire) == 0,
                "room given, the pipe has all its wire: " + pipe.got(wire) + " of 88, " + lying(helper, AT, wire) + " lying")).thenSucceed();
    }

    /** A pipe that wants flint alone: the flint waits for it, the gravel beside it falls once it has been passed over. */
    private static void filtered(GameTestHelper helper) {
        TecMachineBlockEntity sifter = machine(helper, TecBlocks.ELECTRIC_SIFTER.get());
        List<Integer> slots = resultSlots(sifter, new ItemStack(Items.GRAVEL));
        check(helper, slots.size() >= 2, "an Electric Sifter keeps what it sifted in several slots: " + slots);
        Pipe pipe = new Pipe(helper, AT, Direction.EAST);
        every(helper, 10, () -> pipe.draw(Items.FLINT));
        helper.startSequence().thenExecuteAfter(21, () -> {
            sifter.setItem(slots.get(0), new ItemStack(Items.GRAVEL, MADE));
            sifter.setItem(slots.get(1), new ItemStack(Items.FLINT, MADE));
        }).thenWaitUntil(() -> {
            check(helper, pipe.got(Items.FLINT) == MADE && lying(helper, AT, Items.FLINT) == 0,
                    "the flint drawn: " + pipe.got(Items.FLINT) + ", " + lying(helper, AT, Items.FLINT) + " lying");
            check(helper, lying(helper, AT, Items.GRAVEL) == MADE && sifter.getItem(slots.get(0)).isEmpty(),
                    "the gravel let go: " + lying(helper, AT, Items.GRAVEL));
        }).thenSucceed();
    }

    /**
     * What a machine holds that it did not make is no pipe's to draw, and goes down as before: a Woodcutter hands down what
     * it does not cut, though a pipe with no room asks for the very same thing lying in its result slot - that waits.
     */
    private static void stray(GameTestHelper helper) {
        TecMachineBlockEntity cutter = machine(helper, TecBlocks.WOODCUTTER.get());
        Pipe pipe = new Pipe(helper, AT, Direction.EAST).jammed();
        every(helper, 10, () -> pipe.draw(64));
        helper.startSequence().thenExecuteAfter(25, () -> {
            cutter.setItem(WoodcutterBlockEntity.OUTPUT, new ItemStack(Items.GRAVEL, MADE));
            cutter.setItem(WoodcutterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 5));
        }).thenIdle(60).thenExecute(() -> {
            check(helper, cutter.getItem(WoodcutterBlockEntity.INPUT).isEmpty() && lying(helper, AT, Items.GRAVEL) == 5,
                    "what it does not cut is handed down: " + cutter.getItem(WoodcutterBlockEntity.INPUT) + ", " + lying(helper, AT, Items.GRAVEL) + " lying");
            check(helper, cutter.getItem(WoodcutterBlockEntity.OUTPUT).getCount() == MADE, "what it made waits: " + cutter.getItem(WoodcutterBlockEntity.OUTPUT));
        }).thenSucceed();
    }

    /**
     * An outlet that drew once and no longer looks in at all, as Create's funnel does while what it put out last lies
     * before it: it counts for as long as its block stands beside the machine (Nookworks 1.16.0, told the place asked at
     * by registry.TecCapabilities#askedAt) - what the machine makes long after waits. Its block taken away, that falls.
     * The block is an enchanting table: one with a block entity that is no container, and that gives no signal (a
     * machine stops at a redstone signal, and nothing it holds is then let go).
     */
    private static void stands(GameTestHelper helper) {
        TecMachineBlockEntity sifter = machine(helper, TecBlocks.ELECTRIC_SIFTER.get());
        int slot = resultSlot(helper, sifter);
        helper.setBlock(AT.east(), Blocks.ENCHANTING_TABLE);
        Pipe pipe = new Pipe(helper, AT, Direction.EAST);
        helper.startSequence().thenExecuteAfter(5, () -> {
            sifter.setItem(slot, new ItemStack(Items.FLINT));
            pipe.draw(1);
            check(helper, pipe.got(Items.FLINT) == 1, "it drew once: " + pipe.got(Items.FLINT));
        }).thenExecuteAfter(160, () -> sifter.setItem(slot, new ItemStack(Items.GRAVEL, MADE)))
                .thenExecuteAfter(160, () -> {
                    check(helper, sifter.getItem(slot).getCount() == MADE && lying(helper, AT, Items.GRAVEL) == 0,
                            "eight seconds after it last looked, what is made waits for it: " + sifter.getItem(slot) + ", "
                                    + lying(helper, AT, Items.GRAVEL) + " lying");
                    helper.setBlock(AT.east(), Blocks.AIR);
                }).thenWaitUntil(() -> check(helper, lying(helper, AT, Items.GRAVEL) == MADE && sifter.getItem(slot).isEmpty(),
                        "its block gone, it falls: " + lying(helper, AT, Items.GRAVEL))).thenSucceed();
    }

    /** A chest under the machine still comes first, a pipe asking or not. */
    private static void chestBelow(GameTestHelper helper) {
        helper.setBlock(AT.below(), Blocks.CHEST);
        TecMachineBlockEntity sifter = machine(helper, TecBlocks.ELECTRIC_SIFTER.get());
        int slot = resultSlot(helper, sifter);
        Pipe pipe = new Pipe(helper, AT, Direction.EAST).jammed();
        helper.onEachTick(() -> pipe.draw(64));
        ChestBlockEntity chest = helper.getBlockEntity(AT.below(), ChestBlockEntity.class);
        helper.startSequence().thenExecuteAfter(10, () -> sifter.setItem(slot, new ItemStack(Items.GRAVEL, MADE)))
                .thenWaitUntil(() -> check(helper, TecGameTests.countIn(chest, Items.GRAVEL) == MADE && lying(helper, AT, Items.GRAVEL) == 0,
                        "into the chest under it: " + TecGameTests.countIn(chest, Items.GRAVEL))).thenSucceed();
    }
}

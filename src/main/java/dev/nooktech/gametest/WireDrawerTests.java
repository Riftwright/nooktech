package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.drawing.WireDrawerBlock;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.drawing.WireDrawing;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Wire Drawer: ingots drawn into wire by its data map, forty ticks an ingot, faster with a gear; its wire into the
 * container below or waiting in its output, a job finished only when there is room for it; its capstans showing what is
 * wound on them; and the Wire Coil and Zipline Cable made from what it draws, no longer from ingots by hand; the machine
 * itself built on Nookworks' plain Machine Chassis.
 */
final class WireDrawerTests {
    static void register() {
        test("wire_drawer_draws_copper_and_iron_into_wire_below", 200, WireDrawerTests::draws);
        test("the_wire_drawing_map_draws_an_ingot_into_four_wires", WireDrawerTests::map);
        test("a_gear_has_the_wire_drawer_draw_faster", WireDrawerTests::faster);
        test("a_velarium_gear_draws_an_ingot_every_two_and_a_half_ticks", 40, WireDrawerTests::velarium);
        test("the_wire_drawer_waits_for_room_for_its_wire", 60, WireDrawerTests::waits);
        test("the_wire_drawer_idles_without_power", 80, WireDrawerTests::noPower);
        test("a_machine_bell_rings_beside_a_wire_drawer_with_no_power", 200, WireDrawerTests::bell);
        test("a_machine_bell_on_a_wire_drawer_meets_its_side_and_is_fitted_again_when_it_turns", WireDrawerTests::bellFitted);
        test("the_wire_drawer_takes_only_what_it_draws", WireDrawerTests::takes);
        test("the_wire_drawers_capstans_show_what_is_wound_on_them", 50, WireDrawerTests::wound);
        test("wire_coils_and_zipline_cables_are_made_from_drawn_wire", WireDrawerTests::recipes);
        test("the_wire_drawer_is_built_on_the_plain_machine_chassis", WireDrawerTests::chassis);
        test("the_wire_drawers_comparator_reads_its_stock_not_its_gear", WireDrawerTests::comparator);
    }

    /**
     * A comparator reads its ingots and its wire, not the gear fitted in it: with a gold gear and nothing else, 0 (it read
     * 1); with ingots in, more - the same through its block.
     */
    static void comparator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        WireDrawerBlockEntity drawer = drawer(helper, pos, false, false);
        drawer.setItem(WireDrawerBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        check(helper, drawer.comparatorSignal() == 0, "a gear alone reads 0: " + drawer.comparatorSignal());
        drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COPPER_INGOT, 32));
        int signal = drawer.comparatorSignal();
        check(helper, signal > 0, "with ingots in, more: " + signal);
        int read = helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
        check(helper, read == signal, "the same through its block: " + read);
        helper.succeed();
    }

    private static WireDrawerBlockEntity drawer(GameTestHelper helper, BlockPos pos, boolean chest, boolean powered) {
        if (chest) {
            helper.setBlock(pos.below(), Blocks.CHEST);
        }
        helper.setBlock(pos, TecBlocks.WIRE_DRAWER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        WireDrawerBlockEntity drawer = helper.getBlockEntity(pos, WireDrawerBlockEntity.class);
        if (powered) {
            drawer.energy().set((int) drawer.energy().getCapacityAsLong());
        }
        return drawer;
    }

    /** Two copper ingots become eight Copper Wire in the chest below, an iron ingot four Iron Wire in the other's. */
    static void draws(GameTestHelper helper) {
        BlockPos copper = new BlockPos(1, 2, 1);
        BlockPos iron = new BlockPos(4, 2, 4);
        WireDrawerBlockEntity drawsCopper = drawer(helper, copper, true, true);
        WireDrawerBlockEntity drawsIron = drawer(helper, iron, true, true);
        drawsCopper.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COPPER_INGOT, 2));
        drawsIron.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.IRON_INGOT));
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(copper.below(), ChestBlockEntity.class), TecItems.COPPER_WIRE.get()) == 8,
                    "two copper ingots should be eight Copper Wire in the chest below");
            check(helper, countIn(helper.getBlockEntity(iron.below(), ChestBlockEntity.class), TecItems.IRON_WIRE.get()) == 4,
                    "an iron ingot should be four Iron Wire in the chest below");
            check(helper, drawsCopper.getItem(WireDrawerBlockEntity.INPUT).isEmpty() && drawsCopper.getItem(WireDrawerBlockEntity.OUTPUT).isEmpty(),
                    "with nothing left in the drawer");
        });
    }

    /** The map's own drawings, through the common ingot tags; what it does not list, it does not draw. */
    static void map(GameTestHelper helper) {
        WireDrawing copper = WireDrawing.of(new ItemStack(Items.COPPER_INGOT));
        WireDrawing iron = WireDrawing.of(new ItemStack(Items.IRON_INGOT));
        check(helper, copper != null && copper.output().is(TecItems.COPPER_WIRE.get()) && copper.output().getCount() == 4,
                "a copper ingot draws into four Copper Wire: " + copper);
        check(helper, iron != null && iron.output().is(TecItems.IRON_WIRE.get()) && iron.output().getCount() == 4,
                "an iron ingot into four Iron Wire: " + iron);
        check(helper, WireDrawing.of(new ItemStack(Items.GOLD_INGOT)) == null && WireDrawing.of(new ItemStack(Items.RAW_COPPER)) == null,
                "a gold ingot or raw copper draws into nothing");
        List<ItemStack[]> pages = WireDrawing.recipes();
        check(helper, pages.stream().anyMatch(page -> page[0].is(Items.COPPER_INGOT) && page[1].is(TecItems.COPPER_WIRE.get()))
                && pages.stream().anyMatch(page -> page[0].is(Items.IRON_INGOT) && page[1].is(TecItems.IRON_WIRE.get())),
                "JEI's page lists both drawings");
        helper.succeed();
    }

    static void faster(GameTestHelper helper) {
        WireDrawerBlockEntity drawer = drawer(helper, new BlockPos(3, 2, 3), true, true);
        double plain = drawer.ingotsPerTick();
        check(helper, Math.abs(plain - 1.0 / WireDrawerBlockEntity.job()) < 1e-9 && drawer.guiEnergyRate() == 20,
                "an ingot in forty ticks at 20 FE/t: " + plain + ", " + drawer.guiEnergyRate());
        drawer.setItem(WireDrawerBlockEntity.GEAR, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, Math.abs(drawer.ingotsPerTick() - plain * 4) < 1e-9, "a diamond gear draws four times as fast: " + drawer.ingotsPerTick());
        check(helper, Math.abs(drawer.energyPerTick() - 20 * 5.6) < 0.01, "at 5.6 times the power: " + drawer.energyPerTick());
        List<String> lines = new ArrayList<>();
        drawer.jade(line -> lines.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString()));
        check(helper, lines.contains("gui.nooktech.jade.fitted"), "Jade says what gear it is fitted with: " + lines);
        helper.succeed();
    }

    /**
     * A velarium gear (x16) draws an ingot every two and a half ticks: the part of an ingot a tick's work leaves over is
     * kept, so four are drawn in ten ticks, not one a tick nor one in three.
     */
    static void velarium(GameTestHelper helper) {
        WireDrawerBlockEntity drawer = drawer(helper, new BlockPos(3, 2, 3), true, true);
        drawer.setItem(WireDrawerBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COPPER_INGOT, 64));
        helper.runAfterDelay(10, () -> {
            int drawn = 64 - drawer.getItem(WireDrawerBlockEntity.INPUT).getCount();
            check(helper, drawn >= 3 && drawn <= 5, "in ten ticks it should draw about four: " + drawn);
            helper.succeed();
        });
    }

    /**
     * With no container under it, its wire is dropped out as Nookworks' machines drop theirs (on top, stone under it) and
     * it draws on; over a full chest, its output too full for the next ingot's wire, it waits, the ingot kept, nothing
     * made out of sight.
     */
    static void waits(GameTestHelper helper) {
        WireDrawerBlockEntity alone = drawer(helper, new BlockPos(1, 1, 1), false, true);
        alone.setItem(WireDrawerBlockEntity.OUTPUT, new ItemStack(TecItems.COPPER_WIRE.get(), 62));
        alone.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COPPER_INGOT));
        BlockPos over = new BlockPos(4, 2, 4);
        WireDrawerBlockEntity overFull = drawer(helper, over, true, true);
        ChestBlockEntity chest = helper.getBlockEntity(over.below(), ChestBlockEntity.class);
        for (int s = 0; s < chest.getContainerSize(); s++) {
            chest.setItem(s, new ItemStack(Items.DIRT, 64));
        }
        overFull.setItem(WireDrawerBlockEntity.OUTPUT, new ItemStack(TecItems.IRON_WIRE.get(), 63));
        overFull.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.IRON_INGOT));
        helper.runAfterDelay(10, () -> {
            check(helper, overFull.machineStatus() == TecStatus.OUTPUT_BLOCKED, "over a full chest it is blocked: " + overFull.machineStatus());
            check(helper, overFull.getItem(WireDrawerBlockEntity.INPUT).getCount() == 1 && overFull.getItem(WireDrawerBlockEntity.OUTPUT).getCount() == 63,
                    "it does not draw its ingot, and nothing is made out of sight");
        });
        helper.runAfterDelay(55, () -> {
            check(helper, alone.getItem(WireDrawerBlockEntity.INPUT).isEmpty()
                    && TecGameTests.lying(helper, new BlockPos(1, 1, 1), TecItems.COPPER_WIRE.get(), true) == 66,
                    "with nothing below its wire drops out on top and it draws its ingot: "
                            + TecGameTests.lying(helper, new BlockPos(1, 1, 1), TecItems.COPPER_WIRE.get(), true));
            helper.succeed();
        });
    }

    static void noPower(GameTestHelper helper) {
        WireDrawerBlockEntity drawer = drawer(helper, new BlockPos(3, 2, 3), true, false);
        drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COPPER_INGOT));
        helper.runAfterDelay(60, () -> {
            check(helper, drawer.getItem(WireDrawerBlockEntity.INPUT).getCount() == 1, "no power, no drawing");
            check(helper, drawer.machineStatus() == TecStatus.NO_POWER, "and it says so: " + drawer.machineStatus());
            // told to Nookworks as its own no power, which alerts - its stop heard, a Machine Bell rung - not as idle (r1
            // T1-CMP-002, T1-PLY-001)
            check(helper, drawer.guiStatus() == dev.nookworks.machine.MachineStatus.NO_POWER && drawer.guiStatus().alerts(),
                    "Nookworks is told it has no power: " + drawer.guiStatus());
            for (TecStatus status : TecStatus.values()) {
                if (status.working()) {
                    continue; // told as running
                }
                dev.nookworks.machine.MachineStatus told = status.told();
                // amber or red alerts, as Nookworks' do - but the Power Meter's "nothing takes it", which is as meant, and
                // a set still coming in, the usual wait between two jobs
                boolean alerts = (status.tone == dev.nookworks.machine.MachineStatus.Tone.WARN
                        || status.tone == dev.nookworks.machine.MachineStatus.Tone.BAD || status.same == dev.nookworks.machine.MachineStatus.NO_FUEL)
                        && status != TecStatus.NO_RECEIVER && status != TecStatus.MISSING_INGREDIENTS;
                check(helper, told != dev.nookworks.machine.MachineStatus.RUNNING && told.alerts() == alerts,
                        status + " is told as " + told + ", which " + (told.alerts() ? "alerts" : "does not") + " as its tone " + status.tone);
            }
            helper.succeed();
        });
    }

    /**
     * A Machine Bell set on the east side of a Wire Drawer facing north: its pad reaches the side panel, set in a pixel from
     * the frame, and it sits two pixels lower, where the side is (the add-on's bell table, Nookworks' survey of the
     * drawer's model, 2026-11-13). The drawer turned to face east, the bell is on its front: fitted again, level.
     */
    static void bellFitted(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        drawer(helper, pos, false, false);
        BlockPos at = pos.east();
        helper.setBlock(at, dev.nookworks.block.MachineBellBlock.fitted(dev.nookworks.registry.ModBlocks.MACHINE_BELL.get().defaultBlockState()
                .setValue(dev.nookworks.block.MachineBellBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                .setValue(dev.nookworks.block.MachineBellBlock.FACING, Direction.EAST), helper.getLevel(), helper.absolutePos(at)));
        int level = dev.nookworks.block.MachineBellBlock.LEVEL;
        check(helper, helper.getBlockState(at).getValue(dev.nookworks.block.MachineBellBlock.INSET) == 1
                && helper.getBlockState(at).getValue(dev.nookworks.block.MachineBellBlock.SHIFT) == level - 2,
                "on the drawer's side, its pad a pixel deep and two pixels down: " + helper.getBlockState(at));
        helper.setBlock(pos, helper.getBlockState(pos).setValue(TecMachineBlock.FACING, Direction.EAST));
        check(helper, helper.getBlockState(at).is(dev.nookworks.registry.ModBlocks.MACHINE_BELL.get())
                && helper.getBlockState(at).getValue(dev.nookworks.block.MachineBellBlock.INSET) == 1
                && helper.getBlockState(at).getValue(dev.nookworks.block.MachineBellBlock.SHIFT) == level,
                "on the drawer's front once it turns, level: " + helper.getBlockState(at));
        helper.succeed();
    }

    /**
     * A Wire Drawer with iron in and no power, a Nookworks Machine Bell on the floor beside it and dust beside that: the
     * bell rings and the dust has its signal, as beside a Nookworks Crusher - the add-on's machines are watched by the
     * bell and the stop cue since Nookworks f628e03e, and read through the status the add-on tells it (r1 T1-CMP-002,
     * T1-PLY-001: it rang for none of them) - and the drawer gets no signal from it.
     */
    static void bell(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 2);
        BlockPos bell = pos.east();
        BlockPos wire = bell.east();
        WireDrawerBlockEntity drawer = drawer(helper, pos, false, false);
        for (BlockPos p : new BlockPos[] {bell, wire}) {
            helper.setBlock(p.below(), Blocks.STONE);
        }
        helper.setBlock(bell, dev.nookworks.registry.ModBlocks.MACHINE_BELL.get().defaultBlockState()
                .setValue(dev.nookworks.block.MachineBellBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)
                .setValue(dev.nookworks.block.MachineBellBlock.FACING, Direction.EAST));
        helper.setBlock(wire, Blocks.REDSTONE_WIRE);
        drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.IRON_INGOT));
        check(helper, dev.nookworks.machine.MachineAlerts.isMachine(drawer), "a machine to the bell and the stop cue");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, dev.nookworks.machine.MachineAlerts.watched(drawer), "watched from its load"))
                .thenWaitUntil(() -> check(helper, helper.getBlockState(bell).getValue(dev.nookworks.block.MachineBellBlock.POWERED),
                        "the bell has rung for a drawer with no power: " + drawer.machineStatus()))
                .thenExecute(() -> {
                    check(helper, dev.nookworks.machine.MachineAlerts.statusOf(drawer) == dev.nookworks.machine.MachineStatus.NO_POWER,
                            "read as no power: " + dev.nookworks.machine.MachineAlerts.statusOf(drawer));
                    check(helper, helper.getBlockState(wire).getValue(net.minecraft.world.level.block.RedstoneWireBlock.POWER) > 0,
                            "the dust beside it has its signal");
                    check(helper, !helper.getLevel().hasNeighborSignal(helper.absolutePos(pos)), "but the drawer gets none from it");
                })
                .thenSucceed();
    }

    /**
     * Its input takes only what the map draws, its fitting a speed gear, its output nothing; a hopper above or a pipe at
     * its side puts an ingot in and no gear, and one below takes out only its wire.
     */
    static void takes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        WireDrawerBlockEntity drawer = drawer(helper, pos, false, false);
        ItemStack gear = new ItemStack(ModItems.GOLD_SORTER_GEAR.get());
        check(helper, drawer.canPlaceItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COPPER_INGOT))
                && drawer.canPlaceItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.IRON_INGOT)), "copper and iron ingots go in");
        check(helper, !drawer.canPlaceItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.GOLD_INGOT))
                && !drawer.canPlaceItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COBBLESTONE))
                && !drawer.canPlaceItem(WireDrawerBlockEntity.INPUT, gear), "nothing it does not draw");
        check(helper, drawer.canPlaceItem(WireDrawerBlockEntity.GEAR, gear) && !drawer.canPlaceItem(WireDrawerBlockEntity.GEAR, new ItemStack(Items.COPPER_INGOT)),
                "its fitting takes a speed gear");
        check(helper, !drawer.canPlaceItem(WireDrawerBlockEntity.OUTPUT, new ItemStack(TecItems.COPPER_WIRE.get())), "its output takes nothing");
        BlockPos at = helper.absolutePos(pos);
        var fromAbove = helper.getLevel().getCapability(Capabilities.Item.BLOCK, at, Direction.UP);
        var fromSide = helper.getLevel().getCapability(Capabilities.Item.BLOCK, at, Direction.EAST);
        var fromBelow = helper.getLevel().getCapability(Capabilities.Item.BLOCK, at, Direction.DOWN);
        check(helper, fromAbove != null && fromSide != null && fromBelow != null, "it offers its slots to pipes");
        drawer.setItem(WireDrawerBlockEntity.OUTPUT, new ItemStack(TecItems.COPPER_WIRE.get(), 8));
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, insert(fromAbove, new ItemStack(Items.COPPER_INGOT, 4), transaction) == 4, "a hopper above puts ingots in");
            check(helper, insert(fromSide, gear, transaction) == 0, "a pipe at its side puts no gear in");
            check(helper, insert(fromSide, new ItemStack(Items.GOLD_INGOT), transaction) == 0, "nor what it does not draw");
            transaction.commit();
        }
        check(helper, drawer.getItem(WireDrawerBlockEntity.INPUT).getCount() == 4, "the ingots are in its input");
        try (Transaction transaction = Transaction.openRoot()) {
            int ingots = 0;
            int wire = 0;
            for (int i = 0; i < fromBelow.size(); i++) {
                ingots += fromBelow.extract(i, ItemResource.of(Items.COPPER_INGOT), 4, transaction);
                wire += fromBelow.extract(i, ItemResource.of(TecItems.COPPER_WIRE.get()), 8, transaction);
            }
            check(helper, ingots == 0 && wire == 8, "below, only its wire comes out: " + ingots + " ingots, " + wire + " wire");
        }
        helper.succeed();
    }

    private static int insert(net.neoforged.neoforge.transfer.ResourceHandler<ItemResource> handler, ItemStack stack, Transaction transaction) {
        int moved = 0;
        for (int i = 0; i < handler.size() && moved < stack.getCount(); i++) {
            moved += handler.insert(i, ItemResource.of(stack), stack.getCount() - moved, transaction);
        }
        return moved;
    }

    /**
     * Its capstans show what is wound on them: copper wire for copper, iron for iron, bare drums with nothing to draw - but
     * only once it has stood empty for the lamp's hold, so ingots fed one at a time do not have them flicker bare.
     */
    static void wound(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        WireDrawerBlockEntity drawer = drawer(helper, pos, true, false);
        drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COPPER_INGOT));
        helper.runAfterDelay(2, () -> {
            check(helper, helper.getBlockState(pos).getValue(WireDrawerBlock.WOUND) == WireDrawerBlock.Wound.COPPER, "copper on its capstans");
            drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.IRON_INGOT));
        });
        helper.runAfterDelay(4, () -> {
            check(helper, helper.getBlockState(pos).getValue(WireDrawerBlock.WOUND) == WireDrawerBlock.Wound.IRON, "iron on its capstans");
            drawer.setItem(WireDrawerBlockEntity.INPUT, ItemStack.EMPTY);
        });
        helper.runAfterDelay(8, () -> check(helper, helper.getBlockState(pos).getValue(WireDrawerBlock.WOUND) == WireDrawerBlock.Wound.IRON,
                "just emptied, the iron stays on them a moment"));
        helper.runAfterDelay(6 + MachineBlockEntity.LAMP_HOLD + 4, () -> {
            check(helper, helper.getBlockState(pos).getValue(WireDrawerBlock.WOUND) == WireDrawerBlock.Wound.NONE, "bare drums with nothing in it");
            helper.succeed();
        });
    }

    /**
     * A diamond die over iron, two Drive Wheels beside Nookworks' own Machine Chassis, redstone below make it: no steel in
     * it, so power lines and ziplines come in Nookworks' middle game (the user, 2026-11-01), and the Reinforced Machine
     * Chassis in its place makes nothing. The recipe book shows it to whoever has the plain chassis.
     */
    static void chassis(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getRecipeManager();
        ItemStack i = new ItemStack(Items.IRON_INGOT);
        ItemStack wheel = new ItemStack(ModOil.DRIVE_WHEEL.get());
        for (boolean plain : new boolean[] {true, false}) {
            ItemStack frame = new ItemStack(plain ? ModItems.MACHINE_CHASSIS.get() : TecItems.REINFORCED_MACHINE_CHASSIS.get());
            CraftingInput grid = CraftingInput.of(3, 3, List.of(i, new ItemStack(Items.DIAMOND), i, wheel, frame, wheel, i, new ItemStack(Items.REDSTONE), i));
            boolean made = manager.getRecipeFor(RecipeType.CRAFTING, grid, level).map(recipe -> recipe.value().assemble(grid).is(TecItems.WIRE_DRAWER.get()))
                    .orElse(false);
            check(helper, made == plain, plain ? "on the plain Machine Chassis it is made" : "on the Reinforced Machine Chassis it is not");
        }
        try (InputStream in = WireDrawerTests.class.getResourceAsStream("/data/nooktech/advancement/recipes/misc/wire_drawer.json")) {
            String unlock = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
            check(helper, unlock.contains("\"nookworks:machine_chassis\"") && !unlock.contains("reinforced_machine_chassis"),
                    "shown in the recipe book with the plain chassis, not the reinforced one: " + unlock.length() + " characters");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        helper.succeed();
    }

    /**
     * Three Copper Wire and a dried kelp make a Wire Coil, and Iron Wire twisted with string Zipline Cables; with the Wire
     * Drawer's part on, ingots make neither by hand (the machine is the way) - their old recipes stand only for a pack that
     * switches it off.
     */
    static void recipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getRecipeManager();
        ItemStack copper = new ItemStack(TecItems.COPPER_WIRE.get());
        ItemStack iron = new ItemStack(TecItems.IRON_WIRE.get());
        ItemStack kelp = new ItemStack(Items.DRIED_KELP);
        ItemStack string = new ItemStack(Items.STRING);
        List<ItemStack> coil = new ArrayList<>(List.of(copper, copper, copper, kelp));
        Collections.reverse(coil);
        var madeCoil = manager.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 2, coil), level);
        check(helper, madeCoil.isPresent() && madeCoil.get().value().assemble(CraftingInput.of(2, 2, coil)).is(TecItems.WIRE_COIL.get()),
                "three Copper Wire and a dried kelp make a Wire Coil");
        var cable = CraftingInput.of(3, 3, List.of(iron, iron, iron, string, string, string, iron, iron, iron));
        var madeCable = manager.getRecipeFor(RecipeType.CRAFTING, cable, level);
        check(helper, madeCable.isPresent() && madeCable.get().value().assemble(cable).is(TecItems.ZIPLINE_CABLE.get())
                && madeCable.get().value().assemble(cable).getCount() == 2, "six Iron Wire round three string make two Zipline Cables");
        ItemStack ingot = new ItemStack(Items.COPPER_INGOT);
        var byHand = manager.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 2, List.of(ingot, ingot, ingot, kelp)), level);
        check(helper, byHand.isEmpty() || !byHand.get().value().assemble(CraftingInput.of(2, 2, List.of(ingot, ingot, ingot, kelp)))
                .is(TecItems.WIRE_COIL.get()), "copper ingots make no Wire Coil by hand");
        ItemStack bar = new ItemStack(Items.IRON_INGOT);
        var cableByHand = CraftingInput.of(3, 2, List.of(bar, bar, bar, string, string, string));
        var ironByHand = manager.getRecipeFor(RecipeType.CRAFTING, cableByHand, level);
        check(helper, ironByHand.isEmpty() || !ironByHand.get().value().assemble(cableByHand).is(TecItems.ZIPLINE_CABLE.get()),
                "nor iron ingots a Zipline Cable");
        for (String name : List.of("wire_coil_from_ingots", "zipline_cable_from_ingots", "audio_cable_from_ingots")) {
            check(helper, manager.byKey(ResourceKey.create(Registries.RECIPE, NookTech.id(name))).isEmpty(),
                    name + " stands only with the Wire Drawer switched off");
        }
        check(helper, manager.byKey(ResourceKey.create(Registries.RECIPE, NookTech.id("wire_drawer"))).isPresent(), "the Wire Drawer is made");
        helper.succeed();
    }

    private WireDrawerTests() {}
}

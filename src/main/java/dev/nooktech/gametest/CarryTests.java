package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.afterTest;
import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import dev.nooktech.carry.TecCarry;
import dev.nooktech.chunk.ChunkLoaderBlockEntity;
import dev.nooktech.chunk.ChunkLoaders;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.quarry.Quarries;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.carry.CarryEvent;
import dev.nookworks.carry.Carrying;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The add-on's blocks under Nookworks' carried blocks (dev.nookworks.carry; dev.nooktech.carry.TecCarry): which go and
 * which stay, every block decided; a full machine taken and put back, turned, working as before, its gear with it; a
 * Large Battery gathered whole and its lower half never dropped while its upper is taken off it; a built furnace and a
 * still under its tower refused with a reason; a Quarry and a Chunk Loader letting their chunks go, the Quarry's job over
 * where it is set down.
 */
final class CarryTests {
    private CarryTests() {}

    static void register() {
        test("carry_every_add_on_block_goes_or_stays_as_decided", CarryTests::everyBlock);
        test("carry_takes_a_full_machine_and_puts_it_back_turned_and_working", 200, CarryTests::machine);
        test("carry_takes_a_nookworks_machine_with_the_add_ons_gear_in_it", CarryTests::gearedMachine);
        test("carry_takes_a_large_battery_whole_and_drops_nothing", CarryTests::largeBattery);
        test("carry_refuses_a_built_furnace_and_a_still_under_its_tower", CarryTests::refusals);
        test("carry_lets_a_quarrys_chunks_go_and_ends_its_job", 60, CarryTests::quarry);
        TecGameTests.testAlone("carry_lets_a_chunk_loaders_chunks_go_and_keeps_its_pattern", 80, CarryTests::chunkLoader);
        test("carry_takes_a_mob_data_bank_with_its_book", CarryTests::dataBank);
    }

    // ---- which go and which stay

    /** Full blocks, and the Feeder and a packed Storage Barrel by #nookworks:carriable: taken with all they hold. */
    static final Set<String> GO = Set.of("short_range_magnet_chest", "electric_sifter", "fishing_machine", "auto_brewer", "enchanter",
            "enchantment_extractor", "feeder", "wire_drawer", "pumpkin_carver", "woodcutter", "powered_smithing_table", "powered_loom", "tape_deck", "centrifuge", "auto_crafter", "quarry", "large_quarry", "block_breaker",
            "block_placer", "power_meter", "battery", "coke_oven", "blast_furnace", "sinter_machine", "lime_kiln", "converter", "arc_furnace", "tar_still",
            "dye_works", "reinforced_machine_chassis", "steel_block", "fine_glass", "tempered_velarium_block", "large_experience_tank", "lava_tank",
            "storage_terminal", "packed_storage_barrel", "signal_display", "iron_tap", "slag_notch");
    /**
     * In Create's #c:relocation_not_supported, which keeps other mods' movers off them, and in #nookworks:carriable too,
     * which Nookworks lets stand over it (its tools-trial e11ea6f0, Carrying.tagsLet): a carry moves them whole - the Large
     * Battery both halves gathered (TecCarry), the Chunk Loader its tickets let go first, the Data Bank its book with it.
     */
    static final Set<String> GO_PAST_CREATE = Set.of("large_battery", "chunk_loader", "mob_data_bank");
    /** Linked blocks, parts of a line or a run, shapes Nookworks does not tie (half blocks, stairs, panes), liquids. */
    static final Set<String> STAY = Set.of("long_hopper_intake", "long_hopper_pipe", "long_hopper_outlet", "monitor_screen",
            "monitor_controller", "conveyor_belt", "sorting_tunnel", "precision_sorting_tunnel", "splitter_tunnel",
            "precision_splitter_tunnel", "loading_arm", "conveyor_trestle", "shaft",
            "bevel_gearbox", "clutch", "reversing_gear", "hobson_joint", "utility_pole", "zipline_anchor", "ropeway_station", "ropeway_tower",
            "ropeway_pier", "furnace_works", "desulfurizer", "brine_cauldron", "liquid_cauldron", "coal_tar_cauldron", "creosote_oil_cauldron",
            "benzene_cauldron", "h_beam", "primed_h_beam", "steel_brace", "fine_glass_pane", "catwalk", "steel_stairs", "steel_ladder", "storage_cable", "lava_pipe",
            "audio_cable", "stock_sensor", "coal_tar", "creosote_oil", "benzene", "coke_pusher",
            // the Coordinate Transporter keeps exits open at its coordinates, each found from where it stands; and an exit
            "coordinate_transporter", "transporter_exit",
            // the Bulkhead Node and its wall, which nothing breaks or moves: the Wrench's Recover mode alone takes a node up
            "bulkhead_node", "plasma_bulkhead",
            // its trough wider than its block, drawn over its neighbours
            "solar_trough");

    /**
     * Every block of the add-on is decided - goes, goes past Create's tag, or stays - and is so: each set down alone (its
     * default state) and asked of Nookworks' Carrying.check, and the client's guess (Carrying.couldCarry) agreeing. A new
     * block fails here until it is put in one of the lists. The linked blocks are in #nookworks:not_carriable themselves,
     * not only by Create's tag; the three past it are in both tags, and the tags alone let them (Carrying.tagsLet).
     */
    static void everyBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        ServerLevel level = helper.getLevel();
        Set<String> seen = new HashSet<>();
        for (var entry : TecBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            seen.add(name);
            int lists = (GO.contains(name) ? 1 : 0) + (STAY.contains(name) ? 1 : 0) + (GO_PAST_CREATE.contains(name) ? 1 : 0);
            check(helper, lists == 1, name + " should be in exactly one list (go, go past Create's tag, stay): " + lists);
            helper.setBlock(pos.above(), Blocks.AIR);
            helper.setBlock(pos, block.defaultBlockState());
            BlockState state = helper.getBlockState(pos);
            Carrying.Check carry = Carrying.check(level, helper.absolutePos(pos), null);
            boolean goes = !STAY.contains(name);
            if (GO_PAST_CREATE.contains(name)) {
                check(helper, state.is(net.neoforged.neoforge.common.Tags.Blocks.RELOCATION_NOT_SUPPORTED) && Carrying.tagsLet(state::is),
                        name + " should be kept off Create's movers and let go by the carry tags");
            }
            check(helper, carry.isOk() == goes, name + (goes ? " should go" : " should stay") + ": " + (carry.isOk() ? "goes" : carry.reason().getString()));
            check(helper, Carrying.couldCarry(state) == goes || !state.is(block), name + ": the client's guess should agree");
            helper.setBlock(pos, Blocks.AIR);
        }
        for (String linked : List.of("utility_pole", "zipline_anchor", "ropeway_station", "ropeway_pier", "ropeway_tower", "long_hopper_intake",
                "long_hopper_outlet")) {
            Block block = BuiltInRegistries.BLOCK.getValue(dev.nooktech.NookTech.id(linked));
            check(helper, block.defaultBlockState().is(Carrying.NOT_CARRIABLE), linked + " should be in #nookworks:not_carriable itself");
        }
        Set<String> listed = new HashSet<>(GO);
        listed.addAll(STAY);
        listed.addAll(GO_PAST_CREATE);
        listed.removeAll(seen);
        check(helper, listed.isEmpty(), "listed but no block of the add-on: " + listed);
        helper.succeed();
    }

    // ---- a machine taken and put back

    /**
     * A Wire Drawer with copper in, power and a gold gear, facing north: taken, its cell is air and nothing is dropped;
     * put back turned a quarter, it faces east with its ingots, gear and power, and draws its copper on.
     */
    static void machine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = new BlockPos(1, 2, 1);
        BlockPos to = new BlockPos(4, 2, 4);
        helper.setBlock(from, TecBlocks.WIRE_DRAWER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        WireDrawerBlockEntity drawer = helper.getBlockEntity(from, WireDrawerBlockEntity.class);
        drawer.energy().set((int) drawer.energy().getCapacityAsLong());
        drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COPPER_INGOT, 3));
        drawer.setItem(WireDrawerBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        int energy = drawer.energyStored();
        Optional<CarriedBlock> taken = Carrying.take(level, helper.absolutePos(from), null);
        check(helper, taken.isPresent(), "a Wire Drawer should be taken");
        check(helper, helper.getBlockState(from).isAir(), "its cell left air");
        check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(from)).inflate(3)).isEmpty(), "nothing dropped");
        helper.setBlock(to.below(), Blocks.CHEST);
        check(helper, Carrying.put(level, helper.absolutePos(to), Rotation.CLOCKWISE_90, taken.get(), null).placed(), "put back");
        BlockState state = helper.getBlockState(to);
        check(helper, state.getValue(TecMachineBlock.FACING) == Direction.EAST, "turned a quarter, it faces east: " + state);
        WireDrawerBlockEntity back = helper.getBlockEntity(to, WireDrawerBlockEntity.class);
        check(helper, back.getItem(WireDrawerBlockEntity.GEAR).is(ModItems.GOLD_SORTER_GEAR.get()), "its gear with it");
        check(helper, back.getItem(WireDrawerBlockEntity.INPUT).getCount() == 3 || back.energyStored() < energy, "its copper with it");
        check(helper, back.energyStored() >= energy - WireDrawerBlockEntity.FE_PER_TICK * 4, "its power with it: " + back.energyStored());
        helper.succeedWhen(() -> check(helper, TecGameTests.countIn(helper.getBlockEntity(to.below(), net.minecraft.world.level.block.entity.ChestBlockEntity.class),
                TecItems.COPPER_WIRE.get()) == 12, "set down, it draws its three ingots on into twelve wires below"));
    }

    /**
     * A Nookworks Crusher with the add-on's diamond gear in it (an attachment, not a slot of its own): taken and put back,
     * the gear is still fitted and none was dropped - the add-on's removal hook, which gives a broken machine's gear back,
     * is skipped with the block's other removal side effects.
     */
    static void gearedMachine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = new BlockPos(1, 2, 1);
        BlockPos to = new BlockPos(4, 2, 4);
        helper.setBlock(from, ModBlocks.CRUSHER.get());
        CrusherBlockEntity crusher = helper.getBlockEntity(from, CrusherBlockEntity.class);
        crusher.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        Optional<CarriedBlock> taken = Carrying.take(level, helper.absolutePos(from), null);
        check(helper, taken.isPresent(), "a Crusher should be taken");
        check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(from)).inflate(3)).isEmpty(), "no gear dropped");
        check(helper, Carrying.put(level, helper.absolutePos(to), Rotation.NONE, taken.get(), null).placed(), "put back");
        var upgrades = helper.getBlockEntity(to, CrusherBlockEntity.class).getExistingDataOrNull(TecAttachments.UPGRADES.get());
        check(helper, upgrades != null && upgrades.part().is(ModItems.DIAMOND_SORTER_GEAR.get()), "its gear still fitted");
        helper.succeed();
    }

    // ---- the Large Battery

    /**
     * A charged Large Battery asked about by its upper half: the lower is gathered with it (TecCarry's CarryEvent.Gather),
     * and taken by that half - as Nookworks takes a set asked about by its upper part - both cells are air and nothing is
     * dropped: no copy of the battery with its charge beside the one carried (taken a part at a time, the lower half came
     * down as a door's does; Nookworks removes the whole set before telling neighbours since its e11ea6f0, so the add-on's
     * own guard went). Put back elsewhere it stands whole, with its charge. Not carried, a lone lower half still comes down.
     */
    static void largeBattery(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lower = new BlockPos(1, 1, 1);
        BlockState state = TecBlocks.LARGE_BATTERY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH);
        helper.setBlock(lower, state);
        helper.setBlock(lower.above(), state.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER));
        BatteryBlockEntity battery = helper.getBlockEntity(lower, BatteryBlockEntity.class);
        battery.energy().set(123_456);
        BlockPos upperAt = helper.absolutePos(lower.above());
        Set<BlockPos> set = new LinkedHashSet<>(List.of(upperAt));
        NeoForge.EVENT_BUS.post(new CarryEvent.Gather(level, upperAt, helper.getBlockState(lower.above()), set));
        check(helper, set.equals(new LinkedHashSet<>(List.of(upperAt, helper.absolutePos(lower)))), "asked by its upper half, both go: " + set);
        check(helper, Carrying.couldCarry(state) && Carrying.check(level, upperAt, null).isOk(), "a Large Battery may be carried");

        Optional<CarriedBlock> taken = Carrying.take(level, upperAt, null);
        check(helper, taken.isPresent() && taken.get().parts().size() == 2, "taken whole by its upper half");
        check(helper, helper.getBlockState(lower).isAir() && helper.getBlockState(lower.above()).isAir(), "both cells air");
        check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(lower)).inflate(3)).isEmpty(),
                "nothing dropped: no copy of it beside the one carried");
        BlockPos to = new BlockPos(4, 2, 4);
        CarriedBlock carried = taken.get();
        check(helper, Carrying.put(level, dev.nooktech.cart.HandTruck.anchor(carried, Rotation.NONE, helper.absolutePos(to.below())),
                Rotation.NONE, carried, null).placed(), "put back, its lowest at the spot");
        check(helper, helper.getBlockState(to.below()).is(TecBlocks.LARGE_BATTERY.get()) && helper.getBlockState(to).is(TecBlocks.LARGE_BATTERY.get())
                && helper.getBlockState(to.below()).getValue(LargeBatteryBlock.HALF) == DoubleBlockHalf.LOWER, "standing whole");
        check(helper, helper.getBlockEntity(to.below(), BatteryBlockEntity.class).energyStored() == 123_456, "with its charge");

        // not being carried, a lone lower half comes down as a door's does
        BlockPos other = new BlockPos(5, 1, 1);
        helper.setBlock(other, state);
        helper.setBlock(other.above(), state.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER));
        helper.setBlock(other.above(), Blocks.AIR);
        check(helper, helper.getBlockState(other).isAir(), "a lower half left alone still comes down");
        helper.succeed();
    }

    // ---- what stays for what it is part of

    /**
     * A built Coke Oven's door stays, saying why (its works stand in the oven's air); unbuilt, it goes. A Tar Still with a
     * Distillation Column on it stays, saying why; bare, it goes.
     */
    static void refusals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SteelTests.build(helper, BrickStructure.COKE_OVEN, SteelTests.FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(SteelTests.FRONT, CokeOvenBlockEntity.class);
        CokeOvenBlockEntity.serverTick(level, oven.getBlockPos(), oven.getBlockState(), oven);
        check(helper, oven.formed(), "the oven built");
        Carrying.Check built = Carrying.check(level, helper.absolutePos(SteelTests.FRONT), null);
        check(helper, !built.isOk() && keyOf(built.reason()).equals("message.nooktech.carry.furnace_built"), "a built oven's door stays: " + built);
        check(helper, TecCarry.refusal(level, helper.absolutePos(SteelTests.FRONT)) != null, "TecCarry says so");

        BlockPos still = new BlockPos(5, 1, 5);
        helper.setBlock(still, TecBlocks.TAR_STILL.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        check(helper, Carrying.check(level, helper.absolutePos(still), null).isOk(), "a bare Tar Still goes");
        helper.setBlock(still.above(), ModBlocks.DISTILLATION_COLUMN.get());
        Carrying.Check tower = Carrying.check(level, helper.absolutePos(still), null);
        check(helper, !tower.isOk() && keyOf(tower.reason()).equals("message.nooktech.carry.still_tower"), "under its tower it stays: " + tower);
        helper.succeed();
    }

    private static String keyOf(Component reason) {
        return reason != null && reason.getContents() instanceof TranslatableContents key ? key.getKey() : String.valueOf(reason);
    }

    // ---- what holds chunks

    /**
     * A Quarry started on a test grid holds its chunks; taken, it lets them go (CarryAware#beforeCarried), and set down
     * again its job is over - not started, nothing chosen - its power, its unit and its gear with it.
     */
    static void quarry(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at.below(), Blocks.CHEST);
        helper.setBlock(at, TecBlocks.QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        QuarryBlockEntity quarry = helper.getBlockEntity(at, QuarryBlockEntity.class);
        quarry.setOwner(UUID.randomUUID());
        quarry.energy().set((int) quarry.energy().getCapacityAsLong());
        // its test grid two blocks a cell round its own column (as QuarryTests'), the cell east of it stone to dig
        for (int x = 4; x < 6; x++) {
            for (int z = 2; z < 4; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        BlockPos corner = helper.absolutePos(new BlockPos(2, 0, 2));
        quarry.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
        quarry.setItem(QuarryBlockEntity.UNIT, new ItemStack(dev.nooktech.registry.TecItems.CUTTING_UNIT.get()));
        afterTest(helper, () -> level.setBlock(helper.absolutePos(at), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        check(helper, quarry.choose(QuarryBlockEntity.CENTRE + 1, true) && quarry.start(), "chosen and started");
        for (int i = 0; i < 3; i++) {
            QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        }
        ChunkPos own = ChunkPos.containing(quarry.getBlockPos());
        check(helper, quarry.keptCount() > 0 && quarry.keeps(own), "working, it holds its chunks: " + quarry.keptCount());
        // fitted only now: at a gold gear's pace its cell was dug out, and its chunks let go, in the three ticks above
        quarry.setItem(QuarryBlockEntity.GEAR, new ItemStack(dev.nookworks.registry.ModItems.GOLD_SORTER_GEAR.get()));
        int energy = quarry.energyStored();
        Optional<CarriedBlock> taken = Carrying.take(level, quarry.getBlockPos(), null);
        check(helper, taken.isPresent(), "a Quarry should be taken");
        check(helper, quarry.keptCount() == 0, "taken, it let its chunks go");
        boolean held = Quarries.TICKETS.forceChunk(level, quarry.getBlockPos(), own.x(), own.z(), false, false);
        check(helper, !held, "no ticket of its left on its chunk");
        BlockPos to = new BlockPos(5, 2, 5);
        check(helper, Carrying.put(level, helper.absolutePos(to), Rotation.NONE, taken.get(), null).placed(), "put back");
        afterTest(helper, () -> level.setBlock(helper.absolutePos(to), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        QuarryBlockEntity back = helper.getBlockEntity(to, QuarryBlockEntity.class);
        check(helper, !back.started() && back.chosenCells() == 0, "set down, its job is over: started " + back.started() + ", cells " + back.chosenCells());
        check(helper, back.energyStored() == energy && back.getItem(QuarryBlockEntity.UNIT).is(dev.nooktech.registry.TecItems.CUTTING_UNIT.get())
                && back.getItem(QuarryBlockEntity.GEAR).is(dev.nookworks.registry.ModItems.GOLD_SORTER_GEAR.get()), "its power, its unit and its gear with it");
        helper.runAfterDelay(3, () -> {
            check(helper, back.keptCount() == 0, "and it holds no chunks till it is started again: " + back.keptCount());
            helper.succeed();
        });
    }

    /**
     * A Chunk Loader keeping its chunk and the one east of it: taken, it lets both go (CarryAware#beforeCarried), as
     * breaking it does; put back elsewhere its pattern goes with it - the chunk east of its own still chosen - and from its
     * first ticks there it keeps its chunks round its new place, paid for out of the power it brought.
     */
    static void chunkLoader(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(3, 2, 3);
        BlockPos to = new BlockPos(1, 2, 5);
        helper.setBlock(pos, TecBlocks.CHUNK_LOADER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        ChunkLoaderBlockEntity loader = helper.getBlockEntity(pos, ChunkLoaderBlockEntity.class);
        loader.setOwner(UUID.randomUUID());
        loader.energy().set((int) loader.energy().getCapacityAsLong());
        BlockPos at = helper.absolutePos(pos);
        BlockPos toAt = helper.absolutePos(to);
        // whatever the test leaves, its tickets go with it, at both places
        afterTest(helper, () -> {
            for (BlockPos place : List.of(at, toAt)) {
                if (level.getBlockEntity(place) instanceof ChunkLoaderBlockEntity there) {
                    for (long chunk : new it.unimi.dsi.fastutil.longs.LongOpenHashSet(there.keptChunks())) {
                        ChunkLoaders.TICKETS.forceChunk(level, place, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
                    }
                    level.setBlock(place, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        });
        check(helper, loader.choose(ChunkLoaderBlockEntity.CENTRE + 1, true), "the chunk east chosen");
        helper.runAfterDelay(3, () -> {
            check(helper, loader.keptCount() == 2, "it keeps two: " + loader.keptCount());
            ChunkPos own = ChunkPos.containing(at);
            Optional<CarriedBlock> taken = Carrying.take(level, at, null);
            check(helper, taken.isPresent(), "a Chunk Loader should be taken");
            check(helper, loader.keptCount() == 0 && !ChunkLoaderTests.held(level, at, own)
                    && !ChunkLoaderTests.held(level, at, new ChunkPos(own.x() + 1, own.z())), "taken, it let its chunks go");
            check(helper, Carrying.put(level, toAt, Rotation.NONE, taken.get(), null).placed(), "put back elsewhere");
            ChunkLoaderBlockEntity back = helper.getBlockEntity(to, ChunkLoaderBlockEntity.class);
            check(helper, back.chosenCells().get(ChunkLoaderBlockEntity.CENTRE + 1), "its pattern with it: the chunk east of its own chosen");
            helper.runAfterDelay(4, () -> {
                ChunkPos newOwn = ChunkPos.containing(toAt);
                check(helper, back.keptCount() == 2 && ChunkLoaderTests.held(level, toAt, newOwn)
                        && ChunkLoaderTests.held(level, toAt, new ChunkPos(newOwn.x() + 1, newOwn.z())),
                        "it keeps them round its new place: " + back.keptCount());
                check(helper, !ChunkLoaderTests.held(level, at, own), "and nothing at its old one");
                helper.succeed();
            });
        });
    }

    /**
     * A Mob Data Bank with a zombie in its book, an enchantment learnt and an egg in its slot: taken and put back, all of
     * it is there, as in its item when it is broken.
     */
    static void dataBank(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = new BlockPos(1, 2, 1);
        BlockPos to = new BlockPos(4, 2, 4);
        helper.setBlock(from, TecBlocks.MOB_DATA_BANK.get());
        dev.nooktech.databank.MobDataBankBlockEntity bank = helper.getBlockEntity(from, dev.nooktech.databank.MobDataBankBlockEntity.class);
        bank.registerForTest(net.minecraft.world.entity.EntityTypes.ZOMBIE);
        net.minecraft.resources.Identifier sharpness = net.minecraft.world.item.enchantment.Enchantments.SHARPNESS.identifier();
        bank.learnForTest(sharpness, 3);
        bank.eggs().setItem(0, new ItemStack(Items.ZOMBIE_SPAWN_EGG));
        check(helper, Carrying.check(level, helper.absolutePos(from), null).isOk(), "a Data Bank may be carried");
        Optional<CarriedBlock> taken = Carrying.take(level, helper.absolutePos(from), null);
        check(helper, taken.isPresent() && helper.getBlockState(from).isAir(), "taken, its cell air");
        check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(from)).inflate(3)).isEmpty(), "its egg not spilt");
        check(helper, Carrying.put(level, helper.absolutePos(to), Rotation.NONE, taken.get(), null).placed(), "put back");
        dev.nooktech.databank.MobDataBankBlockEntity back = helper.getBlockEntity(to, dev.nooktech.databank.MobDataBankBlockEntity.class);
        check(helper, back.knows(net.minecraft.world.entity.EntityTypes.ZOMBIE), "its book with it");
        check(helper, back.learnt(sharpness) == 3, "its enchantments with it: " + back.learnt(sharpness));
        check(helper, back.eggs().getItem(0).is(Items.ZOMBIE_SPAWN_EGG), "its egg with it");
        helper.succeed();
    }
}

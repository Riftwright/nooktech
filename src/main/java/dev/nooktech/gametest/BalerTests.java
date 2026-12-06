package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.machine.TecStatus;
import dev.nooktech.packing.BalerBlockEntity;
import dev.nooktech.packing.Bales;
import dev.nooktech.registry.TecItems;
import dev.nooktech.ropeway.Gondola;
import dev.nooktech.ropeway.RopewayStationBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Nookworks' Baler as the add-on's machine (dev.nooktech.packing.BalerBlockEntity; the user, 2026-11-14, DECISIONS "The
 * Baler a machine of the add-on's"): its block has the add-on's block entity - made too for a Baler that had none, as
 * one set down before the add-on gave it one - taking Iron Wire and power at its faces and read by a comparator; it draws
 * on the station beside it only while short and never below the station's power for a gondola's round trip, and not at
 * all while a cable keeps it up; with no power its station's cargo goes loose and a bale reaching it is handed on as it
 * is; a station's wire kept for bales before is moved into it once; broken, it drops its wire and keeps its power in
 * its item. Its baling and opening with power and wire: PackingTests.
 */
final class BalerTests {
    private BalerTests() {}

    static void register() {
        test("baler_is_a_machine_taking_wire_and_power", BalerTests::machine);
        TecGameTests.testAlone("baler_draws_on_its_station_but_leaves_it_a_round_trip", 200, BalerTests::draws);
        test("baler_beside_a_pier_or_an_upper_part_is_the_station_s", 60, BalerTests::pier);
        TecGameTests.testAlone("baler_with_no_power_sends_cargo_loose_and_hands_bales_on", 600, BalerTests::noPower);
        test("ropeway_station_moves_the_wire_it_kept_into_the_baler_once", 40, BalerTests::movesTies);
        test("ropeway_station_moved_its_wire_only_into_a_baler_by_its_foot", 40, BalerTests::movesTiesFootOnly);
        test("baler_broken_drops_its_wire_and_keeps_its_power", BalerTests::broken);
        TecGameTests.testAlone("baler_takes_no_machine_beside_it_for_a_cable", 120, BalerTests::noCable);
        TecGameTests.testAlone("baler_with_a_live_cable_is_topped_up_to_half_by_its_station", 240, BalerTests::cableFirst);
        test("baler_stopped_by_redstone_is_as_no_baler", 40, BalerTests::stopped);
        test("baler_and_station_of_strangers_share_nothing_across_a_claim", 40, BalerTests::claims);
    }

    /** A Baler set down at {@code pos}, its block entity. */
    static BalerBlockEntity baler(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModRecycling.BALER_BLOCK.get());
        return helper.getBlockEntity(pos, BalerBlockEntity.class);
    }

    private static int insert(ResourceHandler<ItemResource> handler, ItemStack stack) {
        int moved = 0;
        try (Transaction transaction = Transaction.openRoot()) {
            for (int i = 0; i < handler.size() && moved < stack.getCount(); i++) {
                moved += handler.insert(i, ItemResource.of(stack), stack.getCount() - moved, transaction);
            }
            transaction.commit();
        }
        return moved;
    }

    /**
     * A Baler set down is the add-on's machine: Iron Wire goes in at its faces and nothing else does, power has a way in,
     * a comparator reads its wire; alone it says no station is beside it. Its block entity taken away (a Baler from before
     * the add-on gave it one), it is made again when asked for.
     */
    static void machine(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        BalerBlockEntity baler = baler(helper, at);
        check(helper, baler != null, "the Baler has the add-on's block entity");
        BlockPos abs = helper.absolutePos(at);
        var level = helper.getLevel();
        ResourceHandler<ItemResource> items = level.getCapability(Capabilities.Item.BLOCK, abs, Direction.UP);
        check(helper, items != null && level.getCapability(Capabilities.Energy.BLOCK, abs, Direction.WEST) != null,
                "it takes items and power at its faces");
        check(helper, insert(items, new ItemStack(Items.COBBLESTONE, 4)) == 0, "no cobblestone goes in");
        check(helper, insert(items, new ItemStack(TecItems.IRON_WIRE.get(), 32)) == 32 && baler.wire() == 32, "Iron Wire does");
        BlockState state = level.getBlockState(abs);
        int signal = state.getAnalogOutputSignal(level, abs, Direction.NORTH);
        check(helper, state.hasAnalogOutputSignal() && signal > 0 && signal < 15, "a comparator reads half a stack of wire: " + signal);
        helper.runAfterDelay(2, () -> {
            check(helper, baler.machineStatus() == TecStatus.NO_STATION, "alone, no station beside it: " + baler.machineStatus());
            level.removeBlockEntity(abs);
            check(helper, level.getBlockEntity(abs) instanceof BalerBlockEntity again && again.wire() == 0,
                    "a Baler with no block entity is given one when asked");
            helper.succeed();
        });
    }

    /**
     * With no cable, the Baler draws on the station beside it - leaving the station its power for a gondola's round trip
     * along its line - and says the station powers it, and the station fills it, past half (it stopped at half, which read
     * as a fault: the user, 2026-11-14); a cable at it giving it power (Nookworks' Creative Generator) keeps it, and it
     * draws nothing on the station, full or used.
     */
    static void draws(GameTestHelper helper) {
        RopewayTests.line(helper);
        RopewayStationBlockEntity a = RopewayTests.stationAt(helper, RopewayTests.A);
        int keep = a.keepsForGondola();
        check(helper, keep > 0 && keep < 2_000, "a six-block line's round trip, kept back: " + keep);
        a.energy().set(2_000);
        BalerBlockEntity baler = baler(helper, RopewayTests.A.south());
        helper.runAfterDelay(3, () -> {
            check(helper, a.energyStored() == keep, "the station keeps its gondola's power: " + a.energyStored() + " of " + keep);
            check(helper, baler.energyStored() == 2_000 - keep, "the Baler has the rest: " + baler.energyStored());
            check(helper, baler.guiExtra() == BalerBlockEntity.SOURCE_STATION, "powered from the station: " + baler.guiExtra());
            a.energy().set(RopewayStationBlockEntity.CAPACITY);
        });
        helper.runAfterDelay(40, () -> {
            check(helper, baler.energyStored() > BalerBlockEntity.CAPACITY / 2,
                    "with no cable the station fills it past half: " + baler.energyStored());
            helper.setBlock(RopewayTests.A.south().south(), ModBlocks.CREATIVE_GENERATOR.get());
            baler.energy().set(BalerBlockEntity.CAPACITY);
            a.energy().set(RopewayStationBlockEntity.CAPACITY);
        });
        helper.runAfterDelay(60, () -> {
            check(helper, a.energyStored() == RopewayStationBlockEntity.CAPACITY && baler.energyStored() == BalerBlockEntity.CAPACITY,
                    "a cable keeping it full, it draws nothing on the station: " + a.energyStored());
            baler.energy().set(BalerBlockEntity.CAPACITY - 5_000);
        });
        helper.runAfterDelay(90, () -> {
            check(helper, a.energyStored() == RopewayStationBlockEntity.CAPACITY,
                    "used, it is filled by the cable, not the station: " + a.energyStored());
            check(helper, baler.energyStored() == BalerBlockEntity.CAPACITY, "full again: " + baler.energyStored());
            helper.succeed();
        });
    }

    /**
     * A Baler beside a pier under a station is the station's Baler, as one beside the station's foot is, and one beside
     * the station's top part too; it draws on the station's power through the pier, which it does not take for a cable.
     */
    static void pier(GameTestHelper helper) {
        RopewayTests.piers(helper, new BlockPos(1, 1, 1), 2);
        RopewayTests.station(helper, new BlockPos(1, 3, 1));
        RopewayStationBlockEntity station = RopewayTests.stationAt(helper, new BlockPos(1, 3, 1));
        station.energy().set(5_000);
        BalerBlockEntity low = baler(helper, new BlockPos(2, 1, 1));
        BalerBlockEntity high = baler(helper, new BlockPos(0, 5, 1));
        var level = helper.getLevel();
        check(helper, BalerBlockEntity.stationBeside(level, helper.absolutePos(new BlockPos(2, 1, 1))) == station,
                "beside a pier, the station on it is its");
        check(helper, BalerBlockEntity.stationBeside(level, helper.absolutePos(new BlockPos(0, 5, 1))) == station,
                "beside the station's top part, the station is its");
        check(helper, station.baler() == low, "the station's Baler is the one by its lowest pier: " + station.baler());
        helper.runAfterDelay(3, () -> {
            check(helper, low.energyStored() > 0 && high.energyStored() > 0, "both draw on the station's power: " + low.energyStored()
                    + ", " + high.energyStored());
            high.setRedstoneMode(dev.nookworks.machine.RedstoneMode.WITH_SIGNAL); // stopped: draws no more
            station.energy().set(RopewayStationBlockEntity.CAPACITY);
        });
        helper.runAfterDelay(28, () -> {
            check(helper, low.energyStored() == BalerBlockEntity.CAPACITY, "filled by the station: " + low.energyStored());
            low.energy().set(BalerBlockEntity.CAPACITY / 4);
            station.energy().set(RopewayStationBlockEntity.CAPACITY);
        });
        helper.runAfterDelay(38, () -> {
            // the pier passes the station's power on, and was taken for a cable: drawn on just after being full, it was
            // topped up to half only, as if a cable gave it the rest
            check(helper, low.energyStored() > BalerBlockEntity.CAPACITY / 2, "drawn on just after being full, it is filled again past half: "
                    + low.energyStored());
            check(helper, low.guiExtra() == BalerBlockEntity.SOURCE_STATION, "a pier is not taken for a cable: " + low.guiExtra());
            helper.succeed();
        });
    }

    /**
     * A Baler with wire and no power, its station's power only its gondola's: the cobblestone goes loose, its wire untouched,
     * and it says it has no power; a bale sent as cargo reaches the other station, whose Baler has no power either, and is
     * handed on as it is.
     */
    static void noPower(GameTestHelper helper) {
        Gondola gondola = RopewayTests.gondola(helper);
        RopewayStationBlockEntity a = RopewayTests.stationAt(helper, RopewayTests.A);
        RopewayStationBlockEntity b = RopewayTests.stationAt(helper, RopewayTests.B);
        a.energy().set(a.keepsForGondola());
        BalerBlockEntity balerA = baler(helper, RopewayTests.A.south());
        BalerBlockEntity balerB = baler(helper, RopewayTests.B.south());
        balerA.setItem(BalerBlockEntity.WIRE, new ItemStack(TecItems.IRON_WIRE.get(), 5));
        a.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        a.setItem(1, Bales.bale(new ItemStack(Items.DIRT), 100));
        helper.runAfterDelay(10, () -> {
            check(helper, countIn(gondola.cargo(), Items.COBBLESTONE) == 64, "the cobblestone loose: " + countIn(gondola.cargo(), Items.COBBLESTONE));
            check(helper, PackingTests.bales(gondola.cargo()) == 1 && PackingTests.baled(gondola.cargo(), Items.DIRT) == 100,
                    "the bale sent as cargo as it was, nothing baled: " + PackingTests.bales(gondola.cargo()));
            check(helper, balerA.wire() == 5 && balerA.machineStatus() == TecStatus.NO_POWER,
                    "its wire untouched, short of power: " + balerA.wire() + ", " + balerA.machineStatus());
            RopewayTests.pulse(helper);
        });
        // the gondola gone, its station's power back for its run home (the Baler has nothing left to bale)
        helper.runAfterDelay(14, () -> a.energy().set(RopewayStationBlockEntity.CAPACITY));
        helper.succeedWhen(() -> {
            check(helper, countIn(b, Items.COBBLESTONE) == 64, "B has the cobblestone");
            check(helper, PackingTests.bales(b) == 1 && PackingTests.baled(b, Items.DIRT) == 100 && balerB.energyStored() == 0,
                    "and the bale as it is, its Baler with no power to open it");
            check(helper, gondola.state() == Gondola.State.DOCKED && gondola.cargo().isEmpty(), "the gondola back, empty");
        });
    }

    /**
     * A station from before the Baler kept its own wire (no ties_moved in its save) with a Baler beside it moves the wire
     * it kept into the Baler, its other cargo left; once only - wire put in its cargo after is cargo.
     */
    static void movesTiesFootOnly(GameTestHelper helper) {
        // a station of 0.5.0 kept its wire only while a Baler stood beside its foot: with one beside a pier under it (the
        // station's since), its wire was cargo, and stays so
        RopewayTests.piers(helper, new BlockPos(1, 1, 1), 2);
        RopewayTests.station(helper, new BlockPos(1, 3, 1));
        RopewayStationBlockEntity station = RopewayTests.stationAt(helper, new BlockPos(1, 3, 1));
        BalerBlockEntity baler = baler(helper, new BlockPos(2, 1, 1));
        station.setItem(2, new ItemStack(TecItems.IRON_WIRE.get(), 12));
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = station.saveWithoutMetadata(registries);
        tag.remove("ties_moved");
        station.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        helper.runAfterDelay(3, () -> {
            check(helper, station.getItem(2).getCount() == 12 && baler.wire() == 0,
                    "with a Baler by a pier only, its wire stays cargo: " + station.getItem(2) + ", " + baler.wire());
            helper.succeed();
        });
    }

    /**
     * A machine beside the Baler that only takes power (a Wire Drawer) is no cable: filled by its station and drawn on
     * just after, it is filled again past half - a cable it took that machine for would have left it at half - and says
     * the station powers it, now and once nothing has come in for a while (the self-review of 2026-11-14).
     */
    static void noCable(GameTestHelper helper) {
        RopewayTests.station(helper, RopewayTests.A);
        RopewayStationBlockEntity a = RopewayTests.stationAt(helper, RopewayTests.A);
        a.energy().set(RopewayStationBlockEntity.CAPACITY);
        BalerBlockEntity baler = baler(helper, RopewayTests.A.south());
        helper.setBlock(RopewayTests.A.south().south(), dev.nooktech.registry.TecBlocks.WIRE_DRAWER.get());
        helper.runAfterDelay(25, () -> {
            check(helper, baler.energyStored() == BalerBlockEntity.CAPACITY, "filled by its station: " + baler.energyStored());
            baler.energy().set(BalerBlockEntity.CAPACITY / 4);
            a.energy().set(RopewayStationBlockEntity.CAPACITY);
        });
        helper.runAfterDelay(35, () -> check(helper, baler.energyStored() > BalerBlockEntity.CAPACITY / 2,
                "drawn on just after, filled again past half: " + baler.energyStored()));
        helper.runAfterDelay(110, () -> {
            check(helper, baler.guiExtra() == BalerBlockEntity.SOURCE_STATION, "the station powers it, not a cable: " + baler.guiExtra());
            helper.succeed();
        });
    }

    /**
     * A cable giving the Baler power (some FE a tick, put in as a cable would): its station tops it up only to half, and it
     * says both power it; the cable gone dead, after a while the station fills it.
     */
    static void cableFirst(GameTestHelper helper) {
        RopewayTests.station(helper, RopewayTests.A);
        RopewayStationBlockEntity a = RopewayTests.stationAt(helper, RopewayTests.A);
        a.energy().set(RopewayStationBlockEntity.CAPACITY);
        BalerBlockEntity baler = baler(helper, RopewayTests.A.south());
        baler.energy().set(1_000);

        for (int tick = 1; tick < 30; tick++) {
            helper.runAfterDelay(tick, () -> baler.energy().set(Math.min(BalerBlockEntity.CAPACITY, baler.energyStored() + 20)));
        }
        helper.runAfterDelay(30, () -> {
            int now = baler.energyStored();
            check(helper, now >= BalerBlockEntity.CAPACITY / 2 && now < BalerBlockEntity.CAPACITY / 2 + 2_000,
                    "a cable live, the station tops it up to half only: " + now);
            check(helper, baler.guiExtra() == BalerBlockEntity.SOURCE_BOTH, "both power it: " + baler.guiExtra());

        });
        helper.runAfterDelay(180, () -> {
            check(helper, baler.energyStored() == BalerBlockEntity.CAPACITY, "the cable dead a while, the station fills it: " + baler.energyStored());
            check(helper, baler.guiExtra() == BalerBlockEntity.SOURCE_STATION, "the station powers it: " + baler.guiExtra());
            helper.succeed();
        });
    }

    /**
     * Stopped by redstone, a Baler is as no Baler: it draws nothing on its station, and one beside the same station that
     * works is the station's - a stopped one with wire and power, found first, stood in its way (the self-review of
     * 2026-11-14).
     */
    static void stopped(GameTestHelper helper) {
        RopewayTests.station(helper, RopewayTests.A);
        RopewayStationBlockEntity a = RopewayTests.stationAt(helper, RopewayTests.A);
        a.energy().set(RopewayStationBlockEntity.CAPACITY);
        BalerBlockEntity off = baler(helper, RopewayTests.A.north());
        BalerBlockEntity on = baler(helper, RopewayTests.A.south());
        off.setRedstoneMode(dev.nookworks.machine.RedstoneMode.WITH_SIGNAL);
        off.setItem(BalerBlockEntity.WIRE, new ItemStack(TecItems.IRON_WIRE.get(), 8));
        on.setItem(BalerBlockEntity.WIRE, new ItemStack(TecItems.IRON_WIRE.get(), 8));
        off.energy().set(1_000);
        helper.runAfterDelay(5, () -> {
            check(helper, off.energyStored() == 1_000, "stopped, it draws nothing on the station: " + off.energyStored());
            check(helper, on.energyStored() > 0, "the one that works does: " + on.energyStored());
            check(helper, a.baler() == on, "the station's Baler is the one that works: " + a.baler());
            helper.succeed();
        });
    }

    /**
     * Across a claim, a stranger's Baler draws nothing on a station whose owner's claim it could not break into, and a
     * station uses no stranger's Baler in a claim its owner could not break into - its wire and power not its (the
     * self-review of 2026-11-14, as every other passing between owners: DrawRights). (A stand-in claim mod: it refuses the
     * claimed cells to all but their owner.)
     */
    static void claims(GameTestHelper helper) {
        java.util.UUID owner = java.util.UUID.randomUUID();
        java.util.UUID stranger = java.util.UUID.randomUUID();
        RopewayTests.station(helper, RopewayTests.A);
        RopewayStationBlockEntity a = RopewayTests.stationAt(helper, RopewayTests.A);
        a.setOwner(owner);
        a.energy().set(RopewayStationBlockEntity.CAPACITY);
        BalerBlockEntity theirs = baler(helper, RopewayTests.A.south());
        theirs.setOwner(stranger);
        theirs.setItem(BalerBlockEntity.WIRE, new ItemStack(TecItems.IRON_WIRE.get(), 8));
        java.util.Map<BlockPos, java.util.UUID> claimed = new java.util.HashMap<>();
        for (int y = 0; y < dev.nooktech.ropeway.RopewayStationBlock.HEIGHT; y++) {
            claimed.put(helper.absolutePos(RopewayTests.A.above(y)), owner);
        }
        java.util.function.Consumer<net.neoforged.neoforge.event.level.block.BreakBlockEvent> claim = event -> {
            java.util.UUID whose = claimed.get(event.getPos());
            if (whose != null && (event.getPlayer() == null || !whose.equals(event.getPlayer().getUUID()))) {
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, claim);
        TecGameTests.afterTest(helper, () -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(claim));
        helper.runAfterDelay(5, () -> {
            check(helper, theirs.energyStored() == 0, "a stranger's Baler draws nothing on a claimed station: " + theirs.energyStored());
            // now the Baler's cell is the stranger's claim, the station in none: the station may not use the Baler
            claimed.clear();
            claimed.put(helper.absolutePos(RopewayTests.A.south()), stranger);
            theirs.energy().set(5_000);
            check(helper, a.baler() == null, "nor does a station use a stranger's Baler in their claim: " + a.baler());
            theirs.setOwner(owner);
            check(helper, a.baler() == theirs, "its owner's Baler it uses");
            helper.succeed();
        });
    }

    static void movesTies(GameTestHelper helper) {
        RopewayTests.station(helper, RopewayTests.A);
        RopewayStationBlockEntity a = RopewayTests.stationAt(helper, RopewayTests.A);
        BalerBlockEntity baler = baler(helper, RopewayTests.A.south());
        a.setItem(0, new ItemStack(Items.COBBLESTONE, 5));
        a.setItem(3, new ItemStack(TecItems.IRON_WIRE.get(), 10));
        a.setItem(4, new ItemStack(TecItems.IRON_WIRE.get(), 64));
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = a.saveWithoutMetadata(registries);
        check(helper, tag.getBooleanOr("ties_moved", false), "a station set down now has moved nothing it need move");
        tag.remove("ties_moved");
        a.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        helper.runAfterDelay(3, () -> {
            check(helper, baler.wire() == 64 && a.getItem(3).isEmpty() && a.getItem(4).getCount() == 10,
                    "its kept wire moved into the Baler as far as it takes it, the rest left as cargo: " + baler.wire() + ", " + a.getItem(4));
            check(helper, a.getItem(0).is(Items.COBBLESTONE) && a.getItem(0).getCount() == 5, "its cobblestone left as it was");
            a.setItem(5, new ItemStack(TecItems.IRON_WIRE.get(), 4));
        });
        helper.runAfterDelay(8, () -> {
            check(helper, a.getItem(5).getCount() == 4 && a.getItem(4).getCount() == 10 && baler.wire() == 64,
                    "wire put in after is cargo, left where it is");
            helper.succeed();
        });
    }

    /**
     * Broken, a Baler drops its wire, and the Baler it drops keeps its power; blown up too (an explosion fires no
     * BlockDropsEvent: its power was lost, the self-review of 2026-11-14).
     */
    static void broken(GameTestHelper helper) {
        BlockPos blown = new BlockPos(3, 1, 1);
        BalerBlockEntity other = baler(helper, blown);
        other.energy().set(4_321);
        BlockPos blownAbs = helper.absolutePos(blown);
        var level = helper.getLevel();
        var explosion = new net.minecraft.world.level.ServerExplosion(level, null, null, null, net.minecraft.world.phys.Vec3.atCenterOf(blownAbs),
                1, false, net.minecraft.world.level.Explosion.BlockInteraction.DESTROY);
        java.util.List<ItemStack> fell = new java.util.ArrayList<>();
        level.getBlockState(blownAbs).onExplosionHit(level, blownAbs, explosion, (stack, where) -> fell.add(stack));
        Integer blownKept = fell.stream().filter(stack -> stack.is(ModRecycling.BALER.get())).findFirst()
                .map(stack -> stack.get(ModDataComponents.HELD_ENERGY.get())).orElse(null);
        check(helper, blownKept != null && blownKept == 4_321, "blown up, the Baler dropped keeps its power: " + blownKept);
        BlockPos at = new BlockPos(1, 1, 1);
        BalerBlockEntity baler = baler(helper, at);
        baler.setItem(BalerBlockEntity.WIRE, new ItemStack(TecItems.IRON_WIRE.get(), 7));
        baler.energy().set(1_234);
        BlockPos abs = helper.absolutePos(at);
        helper.getLevel().destroyBlock(abs, true);
        int wire = 0;
        Integer kept = null;
        for (ItemEntity drop : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2))) {
            ItemStack stack = drop.getItem();
            if (stack.is(TecItems.IRON_WIRE.get())) {
                wire += stack.getCount();
            } else if (stack.is(ModRecycling.BALER.get())) {
                kept = stack.get(ModDataComponents.HELD_ENERGY.get());
            }
        }
        check(helper, wire == 7, "its wire dropped: " + wire);
        check(helper, kept != null && kept == 1_234, "the Baler dropped keeps its power: " + kept);
        helper.succeed();
    }
}

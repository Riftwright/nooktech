package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;
import java.util.function.Consumer;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.ropeway.Gondola;
import dev.nooktech.ropeway.GondolaItem;
import dev.nooktech.ropeway.RopewayStringing;
import dev.nooktech.ropeway.RopewayLine;
import dev.nooktech.ropeway.RopewayLinks;
import dev.nooktech.ropeway.RopewayNode;
import dev.nooktech.ropeway.RopewayPath;
import dev.nooktech.ropeway.RopewayPierBlock;
import dev.nooktech.ropeway.RopewaySpans;
import dev.nooktech.ropeway.RopewayStationBlock;
import dev.nooktech.ropeway.RopewayStationBlockEntity;
import dev.nooktech.ropeway.RopewayTowerBlock;
import dev.nooktech.ropeway.RopewayTowerBlockEntity;
import dev.nooktech.ropeway.Ropeways;
import dev.nooktech.wire.WireCutting;
import dev.nooktech.zipline.ZiplineCableItem;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The ropeway, on a short line across the arena - a station at each side, a tower three sections high between, three
 * blocks of ground each span: a cable strung station to tower to station by its rules (its reach of 64 blocks, the least
 * span, the slope, a turn at a tower, a station's one cable), the stations told the whole line; a gondola hung at a
 * station carrying its cargo to the other and coming back empty; a rider carried, kept aboard while it runs and set down
 * at the other station; the line's chunks kept loaded while a gondola runs and let go after; a gondola saved and read
 * mid-line going on; a line broken ahead of a gondola sending it back with its cargo, one cut under it stopping it where it
 * is, its cargo kept; claims asked; towers stacked, and coming down with what stood on them.
 */
final class RopewayTests {
    static final BlockPos A = new BlockPos(0, 1, 3);
    static final BlockPos TOWER = new BlockPos(3, 1, 3);
    static final BlockPos TOWER_TOP = new BlockPos(3, 3, 3);
    static final BlockPos B = new BlockPos(6, 1, 3);

    /**
     * The tests whose gondolas run keep their line's chunks loaded meanwhile: each in a batch of its own, so no test beside
     * it that wants a chunk unloaded (the wire cut with its far end out of the world) finds one of ours forced.
     */
    static void register() {
        test("ropeway_wire_rope_strings_a_line_by_its_rules", 60, RopewayTests::stringing);
        TecGameTests.testAlone("ropeway_gondola_carries_cargo_end_to_end_and_comes_back", 500, RopewayTests::cargo);
        TecGameTests.testAlone("ropeway_bale_set_down_at_the_far_station_earns_its_senders_owner", 500, RopewayTests::baleCargo);
        TecGameTests.testAlone("ropeway_rider_is_carried_and_set_down_at_the_other_station", 300, RopewayTests::rider);
        TecGameTests.testAlone("ropeway_keeps_its_chunks_loaded_while_a_gondola_is_away_from_home", 450, RopewayTests::chunks);
        TecGameTests.testAlone("ropeway_gondola_saved_mid_line_goes_on_from_where_it_was", 300, RopewayTests::saved);
        TecGameTests.testAlone("ropeway_line_broken_ahead_sends_the_gondola_back_with_its_cargo", 300, RopewayTests::brokenAhead);
        TecGameTests.testAlone("ropeway_wire_rope_cut_under_a_gondola_stops_it_keeping_its_cargo", 300, RopewayTests::brokenUnder);
        TecGameTests.testAlone("ropeway_tower_struck_down_behind_a_gondola_stops_it_on_the_span_after", 300, RopewayTests::brokenBehind);
        TecGameTests.testAlone("ropeway_gondola_at_home_with_no_power_lets_its_line_go", 300, RopewayTests::noPowerAtHome);
        TecGameTests.testAlone("ropeway_gondola_stuck_without_power_on_its_line_lets_it_go_and_goes_on_when_it_can", 2000,
                RopewayTests::stuckWithoutPower);
        TecGameTests.testAlone("ropeway_gondola_handing_cargo_to_a_full_station_lets_its_line_go", 1200, RopewayTests::stuckAtFullStation);
        TecGameTests.testAlone("ropeway_gondola_run_back_waits_for_a_gondola_hung_at_its_wheel", 300, RopewayTests::runBackWaits);
        test("ropeway_station_keeps_its_redstone_through_a_save", RopewayTests::poweredKept);
        test("ropeway_asks_claims", 60, RopewayTests::claims);
        test("ropeway_station_comes_down_only_where_every_block_of_it_may", RopewayTests::claimedByHeight);
        test("ropeway_towers_stack_and_come_down_with_their_cable", 60, RopewayTests::towers);
        test("ropeway_shears_cut_the_span_looked_at", 60, RopewayTests::shears);
        test("ropeway_span_struck_comes_down_with_no_shears_its_rope_back", 60, RopewayTests::struck);
        TecGameTests.testAlone("ropeway_docked_gondola_hangs_clear_of_its_station", 60, RopewayTests::dockClear);
        TecGameTests.testAlone("ropeway_middle_span_cut_and_strung_again_finishes_the_line", 400, RopewayTests::mended);
        // its ticks go by in a millisecond each while the chunk ahead loads in the machine's own time: on a busy one 4,000
        // of them, under five seconds, were not enough (2026-12-26). It ends as soon as the cargo is in
        TecGameTests.testAlone("ropeway_gondola_waits_at_a_chunk_not_ticking_yet", 40000, RopewayTests::notTickingAhead);
        TecGameTests.testAlone("ropeway_cargo_screen_only_while_docked_and_near", 300, RopewayTests::cargoScreen);
        TecGameTests.testAlone("ropeway_two_gondolas_on_a_line_make_room_for_each_other", 1000, RopewayTests::twoGondolas);
        TecGameTests.testAlone("ropeway_pulse_is_kept_until_the_gondola_leaves", 200, RopewayTests::pulseKept);
        TecGameTests.testAlone("ropeway_pulse_does_not_send_back_a_delivering_gondola", 500, RopewayTests::pulseWhileDelivering);
        test("ropeway_station_taken_from_above_drops_its_foot", 40, RopewayTests::footDrops);
        TecGameTests.testAlone("ropeway_gondola_held_by_a_block_draws_no_power", 300, RopewayTests::blockedNoPower);
        TecGameTests.testAlone("ropeway_rider_leaving_the_game_is_let_off_and_the_gondola_goes_on", 300, RopewayTests::riderLeaves);
        TecGameTests.testAlone("ropeway_station_broken_under_a_docked_gondola_gives_it_back", 60, RopewayTests::stationBrokenUnder);
        TecGameTests.testAlone("ropeway_runs_on_power_from_the_far_station_alone", 300, RopewayTests::farPower);
        TecGameTests.testAlone("ropeway_gondola_goes_by_a_tower_on_a_line_off_the_compass", 500, RopewayTests::offCompass);
        test("ropeway_pier_passes_the_station_s_cargo_and_power", 100, RopewayTests::pier);
        test("ropeway_gondola_keeps_its_cargo_slot_by_slot_and_reads_the_old_list", RopewayTests::cargoSlots);
        test("ropeway_raised_station_strings_downhill_and_lands_its_rider_at_the_pier_foot", 60, RopewayTests::raised);
        test("ropeway_wire_rope_started_at_an_anchor_starts_again_at_a_station", 40, RopewayTests::oneRope);
        test("ropeway_every_block_in_the_way_is_found", 40, RopewayTests::allInTheWay);
    }

    static void piers(GameTestHelper helper, BlockPos foot, int count) {
        for (int i = 0; i < count; i++) {
            helper.setBlock(foot.above(i), TecBlocks.ROPEWAY_PIER.get().defaultBlockState().setValue(RopewayPierBlock.FACING, Direction.SOUTH));
        }
    }

    /**
     * A station on three piers over a hopper: the piers find it; cargo goes in at a pier's side, not at its top, and out
     * only at the lowest one's underside; power at any of them is the station's; what the station received is handed down
     * past the piers into the hopper under them, not back into itself.
     */
    static void pier(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.HOPPER);
        piers(helper, new BlockPos(1, 2, 1), 3);
        station(helper, new BlockPos(1, 5, 1));
        BlockPos foot = helper.absolutePos(new BlockPos(1, 5, 1));
        BlockPos low = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos mid = helper.absolutePos(new BlockPos(1, 3, 1));
        check(helper, foot.equals(RopewayPierBlock.stationOver(level, low)) && foot.equals(RopewayPierBlock.stationOver(level, mid)),
                "each pier finds the station on it");
        check(helper, low.equals(RopewayPierBlock.footOfStack(level, foot)), "and the station the piers' foot");
        check(helper, level.getCapability(Capabilities.Item.BLOCK, mid, Direction.NORTH) != null, "cargo goes in at a pier's side");
        check(helper, level.getCapability(Capabilities.Item.BLOCK, mid, Direction.UP) == null, "nothing at a pier's top");
        check(helper, level.getCapability(Capabilities.Item.BLOCK, mid, Direction.DOWN) == null, "nor under a pier with a pier under it");
        check(helper, level.getCapability(Capabilities.Item.BLOCK, low, Direction.DOWN) != null, "what it received comes out under the lowest");
        RopewayStationBlockEntity station = stationAt(helper, new BlockPos(1, 5, 1));
        station.energy().set(0);
        EnergyHandler power = level.getCapability(Capabilities.Energy.BLOCK, mid, Direction.WEST);
        check(helper, power != null, "power goes in at a pier");
        try (Transaction tx = Transaction.openRoot()) {
            power.insert(500, tx);
            tx.commit();
        }
        check(helper, station.energy().getAmountAsLong() == 500, "into the station: " + station.energy().getAmountAsLong());
        station.setItem(RopewayStationBlockEntity.FIRST_RECEIVED, new ItemStack(Items.IRON_INGOT, 3));
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(new BlockPos(1, 1, 1), net.minecraft.world.level.block.entity.HopperBlockEntity.class),
                    Items.IRON_INGOT) == 3, "what it received is handed down into the hopper under the piers");
            check(helper, countIn(station, Items.IRON_INGOT) == 0, "and not kept, nor put back as cargo to send");
        });
    }

    /**
     * Station A raised four piers over ground that rises toward B: a line strung downhill from it with nothing beside it
     * in the way (on the ground, the ground a block up beside it was); a rider let off at A with nowhere to stand up there is
     * set down at the piers' foot, and with a deck beside it, on the deck.
     */
    static void raised(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        piers(helper, new BlockPos(0, 1, 3), 4);
        station(helper, new BlockPos(0, 5, 3));
        for (int x = 1; x <= 6; x++) {
            helper.setBlock(new BlockPos(x, 1, 3), Blocks.STONE);
        }
        station(helper, new BlockPos(6, 2, 3));
        ItemStack rope = new ItemStack(TecItems.ZIPLINE_CABLE.get(), 2);
        RopewayStringing.use(level, null, rope, helper.absolutePos(new BlockPos(0, 5, 3)));
        String said = RopewayStringing.use(level, null, rope, helper.absolutePos(new BlockPos(6, 2, 3)));
        check(helper, said.equals("message.nooktech.ropeway.finished"), "a line strung downhill from the raised station: " + said);
        Player rider = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos foot = helper.absolutePos(new BlockPos(0, 5, 3));
        Vec3 ground = Gondola.landing(level, rider, foot, Vec3.atCenterOf(foot.east()));
        check(helper, ground != null && Math.abs(ground.y - helper.absolutePos(new BlockPos(0, 1, 3)).getY()) <= 1.0,
                "with no deck, the rider is set down by the piers' foot: " + ground);
        helper.setBlock(new BlockPos(0, 5, 2), TecBlocks.CATWALK.get()); // a catwalk's floor is at its block's foot
        Vec3 deck = Gondola.landing(level, rider, foot, Vec3.atCenterOf(foot.north()));
        check(helper, deck != null && deck.y >= foot.getY() - 0.5, "with a deck beside the station, on the deck: " + deck);
        helper.succeed();
    }

    /** One Wire Rope for both: started at a Zipline Anchor and used on a station, it is started again at the station. */
    static void oneRope(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ZiplineTests.anchor(helper, new BlockPos(0, 1, 0));
        station(helper, new BlockPos(4, 1, 0));
        ItemStack rope = new ItemStack(TecItems.ZIPLINE_CABLE.get());
        check(helper, ZiplineCableItem.use(level, null, rope, helper.absolutePos(new BlockPos(0, 1, 0))).equals("message.nooktech.zipline.started"),
                "started at the anchor");
        check(helper, RopewayStringing.use(level, null, rope, helper.absolutePos(new BlockPos(4, 1, 0))).equals("message.nooktech.ropeway.started"),
                "used on a station: started again there");
        GlobalPos start = rope.get(TecComponents.WIRE_START.get());
        check(helper, start != null && start.pos().equals(helper.absolutePos(new BlockPos(4, 1, 0))), "its start is the station now: " + start);
        check(helper, rope.getCount() == 1, "no coil spent");
        helper.succeed();
    }

    /**
     * A refused cable is shown every block in its way, nearest first, each once - not only the first. In the arena's
     * middle row: at its edge the ropes, 0.75 off the line, and their gondolas reach past the arena.
     */
    static void allInTheWay(GameTestHelper helper) {
        station(helper, new BlockPos(0, 1, 3));
        station(helper, new BlockPos(6, 1, 3));
        helper.setBlock(new BlockPos(2, 2, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 2, 3), Blocks.STONE);
        ServerLevel level = helper.getLevel();
        List<BlockPos> found = RopewayLine.allInTheWay(level, stationAt(helper, new BlockPos(0, 1, 3)), stationAt(helper, new BlockPos(6, 1, 3)), 24);
        check(helper, found.equals(List.of(helper.absolutePos(new BlockPos(2, 2, 3)), helper.absolutePos(new BlockPos(4, 2, 3)))),
                "both stones, nearest first: " + found);
        check(helper, RopewayLine.inTheWay(level, stationAt(helper, new BlockPos(0, 1, 3)), stationAt(helper, new BlockPos(6, 1, 3)))
                .equals(helper.absolutePos(new BlockPos(2, 2, 3))), "the first is the nearest");
        helper.succeed();
    }

    static void station(GameTestHelper helper, BlockPos foot) {
        BlockState state = TecBlocks.ROPEWAY_STATION.get().defaultBlockState().setValue(RopewayStationBlock.FACING, Direction.NORTH);
        for (int part = 0; part < RopewayStationBlock.HEIGHT; part++) {
            helper.setBlock(foot.above(part), state.setValue(RopewayStationBlock.PART, part));
        }
    }

    static void tower(GameTestHelper helper, BlockPos foot, int height) {
        for (int i = 0; i < height; i++) {
            helper.setBlock(foot.above(i), TecBlocks.ROPEWAY_TOWER.get().defaultBlockState().setValue(RopewayTowerBlock.TOP, i == height - 1));
        }
    }

    static RopewayStationBlockEntity stationAt(GameTestHelper helper, BlockPos foot) {
        return helper.getBlockEntity(foot, RopewayStationBlockEntity.class);
    }

    static RopewayTowerBlockEntity towerAt(GameTestHelper helper, BlockPos top) {
        return helper.getBlockEntity(top, RopewayTowerBlockEntity.class);
    }

    /** The two stations and the tower, the cable strung between them: the line finished. */
    static void line(GameTestHelper helper) {
        station(helper, A);
        tower(helper, TOWER, 3);
        station(helper, B);
        ServerLevel level = helper.getLevel();
        RopewayLinks.connect(level, stationAt(helper, A), towerAt(helper, TOWER_TOP));
        double length = RopewayLinks.connect(level, towerAt(helper, TOWER_TOP), stationAt(helper, B));
        check(helper, length > 5.9 && length < 6.1, "the line should be finished, six blocks long: " + length);
    }

    /** A gondola hung at station A, its power full. */
    static Gondola gondola(GameTestHelper helper) {
        line(helper);
        RopewayStationBlockEntity a = stationAt(helper, A);
        a.energy().set(RopewayStationBlockEntity.CAPACITY);
        ItemStack item = new ItemStack(TecItems.GONDOLA.get());
        check(helper, GondolaItem.hang(helper.getLevel(), null, item, helper.absolutePos(A)).isEmpty(), "a gondola hangs at a finished line's station");
        check(helper, item.isEmpty(), "and is spent");
        List<Gondola> gondolas = gondolas(helper);
        check(helper, gondolas.size() == 1, "one gondola at the station: " + gondolas.size());
        Gondola gondola = gondolas.getFirst();
        check(helper, gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(A)), "waiting at A's wheel");
        check(helper, GondolaItem.hang(helper.getLevel(), null, new ItemStack(TecItems.GONDOLA.get()), helper.absolutePos(A))
                .equals("message.nooktech.gondola.taken"), "a second waits for the wheel to be free");
        return gondola;
    }

    static List<Gondola> gondolas(GameTestHelper helper) {
        AABB arena = AABB.encapsulatingFullBlocks(helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(6, 9, 6)));
        return helper.getLevel().getEntitiesOfClass(Gondola.class, arena, Gondola::isAlive);
    }

    /** Sends the gondola at A now, as a redstone pulse at the station does. */
    static void pulse(GameTestHelper helper) {
        helper.setBlock(A.north(), Blocks.REDSTONE_BLOCK);
    }

    static void stringing(GameTestHelper helper) {
        station(helper, A);
        tower(helper, TOWER, 3);
        station(helper, B);
        ServerLevel level = helper.getLevel();
        ItemStack coil = new ItemStack(TecItems.ZIPLINE_CABLE.get(), 3);
        check(helper, RopewayStringing.nodeAt(level, helper.absolutePos(TOWER)).equals(helper.absolutePos(TOWER_TOP)),
                "a cable used on any section of a tower goes to its top");
        check(helper, RopewayStringing.nodeAt(level, helper.absolutePos(A.above(2))).equals(helper.absolutePos(A)),
                "and on any block of a station to its foot");
        check(helper, RopewayStringing.use(level, null, coil, helper.absolutePos(A)).equals("message.nooktech.ropeway.started"), "started at A");
        check(helper, RopewayStringing.use(level, null, coil, helper.absolutePos(TOWER_TOP)).equals("message.nooktech.ropeway.tied_on"),
                "made fast at the tower, and paid out on from it");
        check(helper, coil.getCount() == 2, "a coil spent a span: " + coil.getCount());
        check(helper, stationAt(helper, A).line() == null, "not a line yet");
        GlobalPos on = coil.get(TecComponents.WIRE_START.get());
        check(helper, on != null && on.pos().equals(helper.absolutePos(TOWER_TOP)), "the cable now starts at the tower: " + on);
        check(helper, RopewayStringing.use(level, null, coil, helper.absolutePos(B)).equals("message.nooktech.ropeway.finished"),
                "one pass: finished at B with no second click at the tower");
        check(helper, !coil.has(TecComponents.WIRE_START.get()) && coil.getCount() == 1, "the line done, nothing started: " + coil);
        List<BlockPos> line = List.of(helper.absolutePos(A), helper.absolutePos(TOWER_TOP), helper.absolutePos(B));
        check(helper, line.equals(stationAt(helper, A).line()), "A is told the whole line: " + stationAt(helper, A).line());
        check(helper, line.reversed().equals(stationAt(helper, B).line()), "and B, from its end: " + stationAt(helper, B).line());
        check(helper, RopewayStringing.use(level, null, coil, helper.absolutePos(A)).equals("message.nooktech.ropeway.full"),
                "a station takes one cable");
        check(helper, RopewayStringing.use(level, null, coil, helper.absolutePos(TOWER_TOP)).equals("message.nooktech.ropeway.full"),
                "a tower two");
        // the last coil spent at a tower: nothing left in hand to pay out on
        station(helper, new BlockPos(0, 1, 5));
        tower(helper, new BlockPos(3, 1, 5), 3);
        ItemStack last = new ItemStack(TecItems.ZIPLINE_CABLE.get());
        RopewayStringing.use(level, null, last, helper.absolutePos(new BlockPos(0, 1, 5)));
        String tied = RopewayStringing.use(level, null, last, helper.absolutePos(new BlockPos(3, 3, 5)));
        check(helper, tied.equals("message.nooktech.ropeway.tied") && last.isEmpty(), "the last coil made fast at a tower, and none left to go on with: " + tied);
        // the rules by length: 64 blocks reached, 65 not; three blocks of ground at least; no steeper than one in one
        Vec3 here = RopewayLine.centre(BlockPos.ZERO, true);
        check(helper, RopewayLine.reach(here, RopewayLine.centre(new BlockPos(64, 0, 0), true)) == RopewayLine.Tie.TIED, "64 blocks are reached");
        check(helper, RopewayLine.reach(here, RopewayLine.centre(new BlockPos(65, 0, 0), true)) == RopewayLine.Tie.TOO_FAR, "65 are not");
        check(helper, RopewayLine.reach(here, RopewayLine.centre(new BlockPos(30, 0, 50), true)) == RopewayLine.Tie.TIED,
                "nor counted square: 58 blocks off on a slant are reached");
        check(helper, RopewayLine.reach(here, RopewayLine.centre(new BlockPos(2, 0, 0), true)) == RopewayLine.Tie.TOO_SHORT, "two blocks are too short");
        check(helper, RopewayLine.reach(here, RopewayLine.centre(new BlockPos(10, 11, 0), true)) == RopewayLine.Tie.TOO_STEEP,
                "climbing more than it runs is too steep");
        check(helper, RopewayLine.turn(Vec3.ZERO, new Vec3(10, 0, 0), new Vec3(20, 0, 9)) <= RopewayLine.MOST_TURN, "42 degrees at a tower is taken");
        check(helper, RopewayLine.turn(Vec3.ZERO, new Vec3(10, 0, 0), new Vec3(10, 0, 10)) > RopewayLine.MOST_TURN, "a right angle is not");
        // a block in the way of a gondola hanging from a new span refuses it
        // (in a middle row: on the arena's edge row its edge refused the cable as much as the stone did)
        station(helper, new BlockPos(0, 1, 1));
        station(helper, new BlockPos(6, 1, 1));
        check(helper, RopewayLine.inTheWay(level, stationAt(helper, new BlockPos(0, 1, 1)), stationAt(helper, new BlockPos(6, 1, 1))) == null,
                "nothing in the way before the stone");
        helper.setBlock(new BlockPos(3, 2, 1), Blocks.STONE);
        ItemStack more = new ItemStack(TecItems.ZIPLINE_CABLE.get());
        RopewayStringing.use(level, null, more, helper.absolutePos(new BlockPos(0, 1, 1)));
        String blocked = RopewayStringing.use(level, null, more, helper.absolutePos(new BlockPos(6, 1, 1)));
        check(helper, blocked.equals("message.nooktech.ropeway.blocked"), "a block where a gondola would hang refuses the cable: " + blocked);
        helper.succeed();
    }

    /**
     * A's cargo loaded into the waiting gondola, sent by a pulse, handed into B, and the gondola back at A empty; the load
     * set down earns A's owner, whose station sent it, the quest book's (TecTriggers#ROPEWAY_CARGO) - and with no Cargo
     * Bale among it, not the bale's.
     */
    static void cargo(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        RopewayStationBlockEntity a = stationAt(helper, A);
        RopewayStationBlockEntity b = stationAt(helper, B);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        a.setOwner(owner.getUUID());
        a.setItem(0, new ItemStack(Items.COBBLESTONE, 10));
        a.setItem(1, new ItemStack(Items.IRON_INGOT, 3));
        helper.runAfterDelay(6, () -> {
            check(helper, countIn(gondola.cargo(), Items.COBBLESTONE) == 10 && countIn(gondola.cargo(), Items.IRON_INGOT) == 3,
                    "the station loads its cargo into the waiting gondola");
            check(helper, gondola.state() == Gondola.State.DOCKED, "which waits for a full load or its time");
            pulse(helper);
        });
        boolean[] ran = {false};
        helper.onEachTick(() -> ran[0] |= gondola.state() == Gondola.State.MOVING);
        helper.succeedWhen(() -> {
            check(helper, ran[0], "the pulse sends it");
            check(helper, countIn(b, Items.COBBLESTONE) == 10 && countIn(b, Items.IRON_INGOT) == 3, "B receives all of it: "
                    + countIn(b, Items.COBBLESTONE) + ", " + countIn(b, Items.IRON_INGOT));
            check(helper, gondola.isAlive() && gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(A)),
                    "and it comes back to A: " + gondola.state() + " at " + gondola.from());
            check(helper, gondola.cargo().isEmpty(), "empty");
            check(helper, a.isEmpty(), "A has nothing left to send");
            check(helper, TecGameTests.earned(helper, owner, TecTriggers.ROPEWAY_CARGO), "the load set down at B: its sender's owner's");
            check(helper, !TecGameTests.earned(helper, owner, TecTriggers.BALE_DELIVERED), "no bale among it, no bale delivered");
        });
    }

    /**
     * A Cargo Bale sent from A to B, A and B each a different player's: the bale handed into B earns A's owner, whose
     * station sent it, both the load set down and the bale delivered (TecTriggers#ROPEWAY_CARGO, #BALE_DELIVERED); B's
     * owner, whose station only took it in, neither.
     */
    static void baleCargo(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        RopewayStationBlockEntity a = stationAt(helper, A);
        RopewayStationBlockEntity b = stationAt(helper, B);
        ServerPlayer sender = TecGameTests.serverPlayer(helper);
        ServerPlayer receiver = TecGameTests.serverPlayer(helper);
        a.setOwner(sender.getUUID());
        b.setOwner(receiver.getUUID());
        a.setItem(0, dev.nooktech.packing.Bales.bale(new ItemStack(Items.DIRT), 100));
        helper.runAfterDelay(6, () -> {
            check(helper, PackingTests.baled(gondola.cargo(), Items.DIRT) == 100, "the bale loaded into the gondola");
            pulse(helper);
        });
        helper.succeedWhen(() -> {
            check(helper, PackingTests.bales(b) == 1 && PackingTests.baled(b, Items.DIRT) == 100, "B receives the bale as it is: "
                    + PackingTests.baled(b, Items.DIRT));
            check(helper, gondola.isAlive() && gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(A)),
                    "and the gondola comes back to A: " + gondola.state());
            check(helper, TecGameTests.earned(helper, sender, TecTriggers.ROPEWAY_CARGO)
                    && TecGameTests.earned(helper, sender, TecTriggers.BALE_DELIVERED), "a bale set down at B: both its sender's owner's");
            check(helper, !TecGameTests.earned(helper, receiver, TecTriggers.ROPEWAY_CARGO)
                    && !TecGameTests.earned(helper, receiver, TecTriggers.BALE_DELIVERED), "none the receiving station's owner's");
        });
    }

    static void rider(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Vec3 at = gondola.position();
        player.snapTo(at.x + 1.0, helper.absoluteVec(Vec3.ZERO).y + 1, at.z, 0, 0);
        gondola.interact(player, InteractionHand.MAIN_HAND, at);
        check(helper, player.getVehicle() == gondola, "the player steps into the gondola at the station");
        check(helper, Math.abs(player.getY() - (gondola.getY() + Gondola.FLOOR)) < 1.0E-3, "standing on its floor: " + (player.getY() - gondola.getY()));
        boolean[] went = {false};
        boolean[] fell = {false};
        helper.onEachTick(() -> {
            if (player.getVehicle() == gondola && gondola.state() == Gondola.State.MOVING) {
                went[0] = true;
                player.setShiftKeyDown(true); // sneaking does not drop them mid-air
                fell[0] |= player.fallDistance > 0;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, went[0], "it leaves with its rider a few seconds after they step in");
            check(helper, !player.isPassenger(), "the rider is set down at the far station");
            Vec3 b = Vec3.atBottomCenterOf(helper.absolutePos(B));
            check(helper, Math.hypot(player.getX() - b.x, player.getZ() - b.z) < 2.0, "beside it: " + player.position() + " by " + b);
            check(helper, Math.abs(player.getY() - b.y) < 0.6, "on the ground there: " + player.getY());
            check(helper, !fell[0], "no fall counted on the way, sneaking all the while");
            check(helper, TecGameTests.earned(helper, player, TecTriggers.ROPEWAY_RIDDEN), "Over the Valley is earned");
            player.setShiftKeyDown(false);
        });
    }

    /**
     * The line's chunks kept while a gondola runs, and while it waits at the far station (longer than the tickets' grace:
     * 0.3.0's review found one frozen at an unattended far station once they lapsed), and let go once it is home.
     */
    static void chunks(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        ServerLevel level = helper.getLevel();
        ChunkPos chunk = ChunkPos.containing(helper.absolutePos(A));
        BlockPos owner = Ropeways.owner(helper.absolutePos(A), helper.absolutePos(B));
        check(helper, Ropeways.kept(level, owner) == 0, "no chunk kept while the gondola waits at home");
        pulse(helper);
        boolean[] kept = {false};
        boolean[] keptAtB = {true};
        long[] atB = {-1};
        long[] home = {-1};
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            if (gondola.state() == Gondola.State.MOVING) {
                kept[0] |= Ropeways.keeps(level, chunk) && Ropeways.kept(level, owner) > 0;
            }
            if (gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(B))) {
                if (atB[0] < 0) {
                    atB[0] = now;
                }
                keptAtB[0] &= Ropeways.kept(level, owner) > 0;
            }
            if (home[0] < 0 && atB[0] >= 0 && gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(A))) {
                home[0] = now;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, kept[0], "the line's chunks are kept while it runs");
            check(helper, atB[0] >= 0 && keptAtB[0], "and all the while it waits at B (" + Gondola.DWELL + " ticks, past the grace)");
            check(helper, home[0] >= 0 && level.getGameTime() - home[0] > Ropeways.GRACE + 2, "it comes home and waits there a while");
            check(helper, gondola.state() == Gondola.State.DOCKED, "still waiting there");
            check(helper, Ropeways.kept(level, owner) == 0, "and its chunks are let go");
        });
    }

    static void saved(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        gondola.cargo().setItem(0, new ItemStack(Items.DIAMOND, 5));
        pulse(helper);
        Gondola[] copy = {null};
        helper.onEachTick(() -> {
            if (copy[0] == null && gondola.state() == Gondola.State.MOVING && gondola.along() > 2.0) {
                ProblemReporter.Collector problems = new ProblemReporter.Collector();
                TagValueOutput output = TagValueOutput.createWithContext(problems, helper.getLevel().registryAccess());
                check(helper, gondola.save(output), "a gondola is saved");
                CompoundTag tag = output.buildResult();
                Gondola loaded = TecEntities.GONDOLA.get().create(helper.getLevel(), EntitySpawnReason.LOAD);
                check(helper, loaded != null, "a gondola can be made to load into");
                loaded.load(TagValueInput.create(problems, helper.getLevel().registryAccess(), tag));
                check(helper, !problems.hasAnyProblems(), "saved and read without problems: " + problems.getTreeReport());
                check(helper, loaded.state() == Gondola.State.MOVING && loaded.along() == gondola.along() && loaded.line().equals(gondola.line()),
                        "running, as far along the same line");
                check(helper, loaded.position().distanceTo(gondola.position()) < 1.0E-6, "where it was");
                check(helper, countIn(loaded.cargo(), Items.DIAMOND) == 5, "with its cargo");
                gondola.discard();
                loaded.setUUID(java.util.UUID.randomUUID());
                helper.getLevel().addFreshEntity(loaded);
                copy[0] = loaded;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, copy[0] != null, "it was saved and read mid-line");
            check(helper, countIn(stationAt(helper, B), Items.DIAMOND) == 5, "and went on to deliver its cargo");
        });
    }

    /**
     * A gondola's cargo saved and read again stays in its slots, gaps and all (saved before 1.0 as a bare list, it came
     * back with its gaps closed); a save of before, its cargo the bare list, is still read, in that order.
     */
    static void cargoSlots(GameTestHelper helper) {
        ProblemReporter.Collector problems = new ProblemReporter.Collector();
        var registries = helper.getLevel().registryAccess();
        Gondola gondola = TecEntities.GONDOLA.get().create(helper.getLevel(), EntitySpawnReason.LOAD);
        check(helper, gondola != null, "a gondola can be made");
        gondola.cargo().setItem(0, new ItemStack(Items.IRON_INGOT, 24));
        gondola.cargo().setItem(3, new ItemStack(Items.OAK_LOG, 7));
        gondola.cargo().setItem(gondola.cargo().getContainerSize() - 1, new ItemStack(Items.DIAMOND, 2));
        TagValueOutput output = TagValueOutput.createWithContext(problems, registries);
        check(helper, gondola.save(output), "a gondola is saved");
        CompoundTag tag = output.buildResult();
        Gondola loaded = TecEntities.GONDOLA.get().create(helper.getLevel(), EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(problems, registries, tag));
        check(helper, !problems.hasAnyProblems(), "saved and read without problems: " + problems.getTreeReport());
        for (int slot = 0; slot < gondola.cargo().getContainerSize(); slot++) {
            check(helper, ItemStack.matches(loaded.cargo().getItem(slot), gondola.cargo().getItem(slot)),
                    "slot " + slot + " as it was: " + loaded.cargo().getItem(slot));
        }
        // a save of before: the cargo a bare list, no slots
        TagValueOutput old = TagValueOutput.createWithContext(problems, registries);
        var list = old.list("cargo", ItemStack.CODEC);
        list.add(new ItemStack(Items.IRON_INGOT, 24));
        list.add(new ItemStack(Items.OAK_LOG, 7));
        tag.remove("cargo_slots");
        tag.put("cargo", old.buildResult().get("cargo"));
        Gondola before = TecEntities.GONDOLA.get().create(helper.getLevel(), EntitySpawnReason.LOAD);
        before.load(TagValueInput.create(problems, registries, tag));
        check(helper, !problems.hasAnyProblems(), "an old save read without problems: " + problems.getTreeReport());
        check(helper, before.cargo().getItem(0).is(Items.IRON_INGOT) && before.cargo().getItem(0).getCount() == 24
                && before.cargo().getItem(1).is(Items.OAK_LOG) && before.cargo().getItem(1).getCount() == 7
                && countIn(before.cargo(), Items.DIAMOND) == 0, "an old save's cargo read, in its order");
        helper.succeed();
    }

    static void brokenAhead(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        gondola.cargo().setItem(0, new ItemStack(Items.DIAMOND, 5));
        pulse(helper);
        boolean[] broke = {false};
        boolean[] back = {false};
        helper.onEachTick(() -> {
            if (!broke[0] && gondola.state() == Gondola.State.MOVING && gondola.along() > 1.6) {
                broke[0] = true;
                helper.setBlock(B, Blocks.AIR); // the far station gone: the line is broken ahead of it
            }
            back[0] |= gondola.returning();
        });
        helper.succeedWhen(() -> {
            check(helper, broke[0] && back[0], "broken ahead, it runs back");
            check(helper, gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(A)), "to A: " + gondola.state());
            check(helper, countIn(gondola.cargo(), Items.DIAMOND) == 5, "with all its cargo");
            int cables = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new AABB(helper.absolutePos(B)).inflate(3), e -> e.getItem().is(TecItems.ZIPLINE_CABLE.get())).stream()
                    .mapToInt(e -> e.getItem().getCount()).sum();
            check(helper, cables == 1, "the station's cable given back once: " + cables);
            check(helper, stationAt(helper, A).line() == null, "A knows its line is gone");
        });
    }

    static void brokenUnder(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        gondola.cargo().setItem(0, new ItemStack(Items.DIAMOND, 5));
        pulse(helper);
        ServerLevel level = helper.getLevel();
        BlockPos owner = Ropeways.owner(helper.absolutePos(A), helper.absolutePos(B));
        long[] cut = {-1};
        helper.onEachTick(() -> {
            if (cut[0] < 0 && gondola.state() == Gondola.State.MOVING && gondola.along() > 1.6) {
                cut[0] = level.getGameTime();
                helper.setBlock(TOWER_TOP, Blocks.AIR); // the tower its span hangs from gone
            }
        });
        helper.succeedWhen(() -> {
            check(helper, cut[0] >= 0 && gondola.state() == Gondola.State.HELD, "cut under it, it stops where it is: " + gondola.state());
            check(helper, gondola.isAlive() && countIn(gondola.cargo(), Items.DIAMOND) == 5, "keeping its cargo");
            check(helper, level.getGameTime() - cut[0] > Ropeways.GRACE + 15 && Ropeways.kept(level, owner) == 0, "its chunks let go");
        });
    }

    /**
     * The tower struck down while the gondola runs on the span after it (the review of 2026-12-05: the span before read
     * broken first, it took the break as behind it, and ran on through the air to B): each span is read by itself, and it
     * stops on its own, keeping its cargo, short of B.
     */
    static void brokenBehind(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        ServerLevel level = helper.getLevel();
        List<BlockPos> whole = List.of(helper.absolutePos(A), helper.absolutePos(TOWER_TOP), helper.absolutePos(B));
        check(helper, !RopewayLine.spanBroken(level, whole, 0) && !RopewayLine.spanBroken(level, whole, 1), "the line whole, span by span");
        gondola.cargo().setItem(0, new ItemStack(Items.DIAMOND, 5));
        pulse(helper);
        long[] cut = {-1};
        helper.onEachTick(() -> {
            if (cut[0] < 0 && gondola.state() == Gondola.State.MOVING && gondola.path().spanAt(gondola.along()) == 1) {
                cut[0] = level.getGameTime();
                helper.setBlock(TOWER_TOP, Blocks.AIR);
                check(helper, RopewayLine.spanBroken(level, whole, 0) && RopewayLine.spanBroken(level, whole, 1), "both its spans broken with it");
            }
        });
        helper.succeedWhen(() -> {
            check(helper, cut[0] >= 0 && gondola.state() == Gondola.State.HELD, "struck down behind it, it stops on its span: " + gondola.state());
            check(helper, gondola.isAlive() && countIn(gondola.cargo(), Items.DIAMOND) == 5, "keeping its cargo");
            check(helper, countIn(stationAt(helper, B), Items.DIAMOND) == 0, "and does not reach B");
        });
    }

    /**
     * A gondola run back from a break to a station where another was hung since it left (the review of 2026-12-05: it
     * docked on top of that one): it waits short of the wheel, and docks once that one is gone; never two at one wheel.
     */
    static void runBackWaits(GameTestHelper helper) {
        Gondola first = gondola(helper);
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(A);
        first.cargo().setItem(0, new ItemStack(Items.DIAMOND, 5));
        pulse(helper);
        Gondola[] second = {null};
        boolean[] waited = {false};
        helper.onEachTick(() -> {
            if (second[0] == null && first.state() == Gondola.State.MOVING && first.along() > 1.6) {
                check(helper, GondolaItem.hang(level, null, new ItemStack(TecItems.GONDOLA.get()), a).isEmpty(), "a second hung at A behind it");
                second[0] = gondolas(helper).stream().filter(g -> g != first).findFirst().orElseThrow();
                helper.setBlock(B, Blocks.AIR); // the far station gone: the first runs back
            }
            long docked = gondolas(helper).stream().filter(g -> g.state() == Gondola.State.DOCKED && g.from().equals(a)).count();
            check(helper, docked <= 1, "never two at A's wheel: " + docked);
            if (second[0] != null && !waited[0] && first.queued() && first.returning()) {
                waited[0] = true;
                check(helper, second[0].state() == Gondola.State.DOCKED, "the second at the wheel meanwhile: " + second[0].state());
                second[0].discard();
            }
        });
        helper.succeedWhen(() -> {
            check(helper, waited[0], "run back, it waited for the wheel");
            check(helper, first.state() == Gondola.State.DOCKED && first.from().equals(a), "then docked at A: " + first.state());
            check(helper, countIn(first.cargo(), Items.DIAMOND) == 5, "with all its cargo");
        });
    }

    /**
     * A gondola at home, sent, with no power at either end (the review of 2026-12-05: it tried to set off every tick,
     * asking every tick for its line's chunks, and kept the line loaded for good): it waits, and its line is let go.
     */
    static void noPowerAtHome(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        stationAt(helper, A).energy().set(0);
        stationAt(helper, B).energy().set(0);
        gondola.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 2));
        pulse(helper);
        ServerLevel level = helper.getLevel();
        BlockPos owner = Ropeways.owner(helper.absolutePos(A), helper.absolutePos(B));
        long start = level.getGameTime();
        helper.succeedWhen(() -> {
            check(helper, level.getGameTime() - start > Ropeways.GRACE + 5, "a while past the tickets' grace");
            check(helper, gondola.state() == Gondola.State.DOCKED && countIn(gondola.cargo(), Items.COBBLESTONE) == 2, "it waits at home with its cargo");
            check(helper, Ropeways.kept(level, owner) == 0, "its line let go: " + Ropeways.kept(level, owner));
        });
    }

    /**
     * A gondola out on its line when the power at both ends runs out (the review of 2026-12-05: stalled there it asked for
     * its line's chunks for good): after Gondola#STUCK ticks it asks no more and its line is let go, the gondola where it
     * stopped; power back, it asks again within Gondola#STUCK_RETRY ticks (the test's chunks keep it ticking, as a player
     * by it would) and runs on to the far station.
     */
    static void stuckWithoutPower(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        pulse(helper);
        ServerLevel level = helper.getLevel();
        BlockPos owner = Ropeways.owner(helper.absolutePos(A), helper.absolutePos(B));
        long[] at = {-1, -1, -1}; // when it ran, when it was let go, when the power came back
        boolean[] keptAgain = {false};
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            if (at[0] < 0 && gondola.state() == Gondola.State.MOVING) {
                at[0] = now;
            } else if (at[0] >= 0 && at[1] < 0 && now - at[0] == 15) {
                stationAt(helper, A).energy().set(0); // out on its line: no power at either end now
                stationAt(helper, B).energy().set(0);
            } else if (at[0] >= 0 && at[1] < 0 && gondola.stuckForTest() >= Gondola.STUCK + Ropeways.GRACE + 5) {
                check(helper, gondola.state() == Gondola.State.MOVING && gondola.stopped(), "stalled on its line: " + gondola.state());
                check(helper, Ropeways.kept(level, owner) == 0, "its line let go: " + Ropeways.kept(level, owner));
                at[1] = now;
                stationAt(helper, A).energy().set(RopewayStationBlockEntity.CAPACITY); // the power back
            } else if (at[1] >= 0 && gondola.state() == Gondola.State.MOVING && !gondola.stopped() && Ropeways.kept(level, owner) > 0) {
                keptAgain[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, at[1] >= 0, "let go first");
            check(helper, keptAgain[0], "asking again as it ran on");
            check(helper, gondola.state() != Gondola.State.MOVING && gondola.from().equals(helper.absolutePos(B)) || gondola.state() == Gondola.State.SHUNTING,
                    "on to the far station: " + gondola.state());
        });
    }

    /**
     * A gondola handing its cargo into a far station that is full: after Gondola#STUCK ticks it asks no more and its line
     * is let go, its cargo kept; room made there, it hands it in and asks again.
     */
    static void stuckAtFullStation(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        RopewayStationBlockEntity b = stationAt(helper, B);
        for (int slot = RopewayStationBlockEntity.FIRST_RECEIVED; slot < RopewayStationBlockEntity.FIRST_RECEIVED + RopewayStationBlockEntity.RECEIVED; slot++) {
            b.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        gondola.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 3));
        pulse(helper);
        ServerLevel level = helper.getLevel();
        BlockPos owner = Ropeways.owner(helper.absolutePos(A), helper.absolutePos(B));
        boolean[] letGo = {false};
        boolean[] keptAgain = {false};
        helper.onEachTick(() -> {
            if (!letGo[0] && gondola.stuckForTest() >= Gondola.STUCK + Ropeways.GRACE + 5) {
                check(helper, gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(B)), "waiting at B: " + gondola.state());
                check(helper, countIn(gondola.cargo(), Items.COBBLESTONE) == 3, "its cargo kept");
                check(helper, Ropeways.kept(level, owner) == 0, "its line let go: " + Ropeways.kept(level, owner));
                letGo[0] = true;
                b.setItem(RopewayStationBlockEntity.FIRST_RECEIVED, ItemStack.EMPTY); // room made
            } else if (letGo[0] && Ropeways.kept(level, owner) > 0) {
                keptAgain[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, letGo[0], "let go first");
            check(helper, countIn(gondola.cargo(), Items.COBBLESTONE) == 0
                    && b.getItem(RopewayStationBlockEntity.FIRST_RECEIVED).is(Items.COBBLESTONE), "handed in once there was room");
            check(helper, keptAgain[0], "its line asked for again");
        });
    }

    /**
     * A station held by a redstone signal, saved and loaded with a gondola at its wheel: no pulse is read from the signal it
     * already had (the review of 2026-12-05: its signal unsaved, a load read it as a pulse, and the gondola set off with
     * its cargo); one saved before its signal was is read as it is found, no pulse either; one saved unpowered pulses.
     */
    static void poweredKept(GameTestHelper helper) {
        gondola(helper);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(A);
        RopewayStationBlockEntity a = stationAt(helper, A);
        helper.setBlock(A.north(), Blocks.REDSTONE_BLOCK);
        RopewayStationBlockEntity.serverTick(level, at, level.getBlockState(at), a);
        net.minecraft.nbt.CompoundTag tag = a.saveWithoutMetadata(level.registryAccess());
        check(helper, tag.getBooleanOr("powered", false), "its signal saved: " + tag.get("powered"));
        java.util.function.Function<net.minecraft.nbt.CompoundTag, Boolean> pulsesOnLoad = saved -> {
            RopewayStationBlockEntity loaded = new RopewayStationBlockEntity(at, level.getBlockState(at));
            loaded.setLevel(level);
            loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
            RopewayStationBlockEntity.serverTick(level, at, level.getBlockState(at), loaded);
            return loaded.pulsed();
        };
        check(helper, !pulsesOnLoad.apply(tag.copy()), "loaded held, no pulse");
        net.minecraft.nbt.CompoundTag before = tag.copy();
        before.remove("powered");
        check(helper, !pulsesOnLoad.apply(before), "saved before its signal was: read as found, no pulse");
        net.minecraft.nbt.CompoundTag unpowered = tag.copy();
        unpowered.putBoolean("powered", false);
        check(helper, pulsesOnLoad.apply(unpowered), "saved unpowered, the signal is a pulse");
        helper.succeed();
    }

    /**
     * Shears cut the span a player looks at, as they cut a zipline cable (the user, 2026-11-03): both its nodes let it go,
     * its Ropeway Cable is given back once, the shears worn a point, the stations and the tower stand, and the stations no
     * longer have a line; the other span is left; looked at again, nothing more is cut there.
     */
    static void shears(GameTestHelper helper) {
        line(helper);
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack shears = new ItemStack(Items.SHEARS);
        player.setItemInHand(InteractionHand.MAIN_HAND, shears);
        // under the span from A to the tower, looking up at the middle of its near rope
        Vec3 a = RopewayLine.centre(helper.absolutePos(A), true);
        Vec3 t = RopewayLine.centre(helper.absolutePos(TOWER_TOP), false);
        Vec3 middle = a.add(t).scale(0.5);
        player.snapTo(middle.x, helper.absolutePos(A).getY(), middle.z - 1.6, 0, 0);
        Vec3 off = new Vec3(0, 0, -RopewayLine.GAUGE);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, dev.nooktech.zipline.ZiplineAnchorBlockEntity.at(a.add(off), t.add(off), 0.5));
        RopewaySpans.Pick pick = RopewaySpans.pickToCut(level, player);
        check(helper, pick != null && java.util.Set.of(pick.a(), pick.b()).equals(java.util.Set.of(helper.absolutePos(A), helper.absolutePos(TOWER_TOP))),
                "the player looks at the span from A to the tower: " + pick);
        InteractionResult result = WireCutting.onWire(level, player, shears, InteractionHand.MAIN_HAND);
        check(helper, result == InteractionResult.SUCCESS, "shears cut it: " + result);
        check(helper, stationAt(helper, A).links().isEmpty() && towerAt(helper, TOWER_TOP).links().equals(List.of(helper.absolutePos(B))),
                "both its ends let it go, the other span left: " + towerAt(helper, TOWER_TOP).links());
        check(helper, player.getInventory().countItem(TecItems.ZIPLINE_CABLE.get()) == 1, "its coil is given back");
        check(helper, shears.getDamageValue() == 1, "the shears are worn a point");
        check(helper, stationAt(helper, A).line() == null, "station A has no line now");
        check(helper, helper.getBlockState(A).is(TecBlocks.ROPEWAY_STATION.get()) && helper.getBlockState(TOWER_TOP).is(TecBlocks.ROPEWAY_TOWER.get()),
                "the station and the tower stand");
        check(helper, RopewaySpans.pickToCut(level, player) == null || WireCutting.onWire(level, player, shears, InteractionHand.MAIN_HAND) == null
                || player.getInventory().countItem(TecItems.ZIPLINE_CABLE.get()) == 1, "nothing more given there");
        helper.succeed();
    }

    /** A span struck with an empty hand comes down as shears cut it: both its ends let it go, its Wire Rope back once. */
    static void struck(GameTestHelper helper) {
        line(helper);
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 a = RopewayLine.centre(helper.absolutePos(A), true);
        Vec3 t = RopewayLine.centre(helper.absolutePos(TOWER_TOP), false);
        Vec3 middle = a.add(t).scale(0.5);
        player.snapTo(middle.x, helper.absolutePos(A).getY(), middle.z - 1.6, 0, 0);
        Vec3 off = new Vec3(0, 0, -RopewayLine.GAUGE);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, dev.nooktech.zipline.ZiplineAnchorBlockEntity.at(a.add(off), t.add(off), 0.5));
        check(helper, WireCutting.striking(level, player), "a strike there is the span's");
        WireCutting.strike(level, player);
        check(helper, stationAt(helper, A).links().isEmpty() && towerAt(helper, TOWER_TOP).links().equals(List.of(helper.absolutePos(B))),
                "both its ends let it go, the other span left: " + towerAt(helper, TOWER_TOP).links());
        check(helper, player.getInventory().countItem(TecItems.ZIPLINE_CABLE.get()) == 1, "its Wire Rope is given back");
        helper.succeed();
    }

    /**
     * A gondola waiting at a station hangs clear of it (0.3.0's check: its rim cut into the cabinet's front corner): its
     * bucket's near edge, and its hanger's leg on the corner nearest the station, well out past the station's block across
     * the ground - on a level span and on one climbing as steeply as a span may, where the dock is kept as far out across
     * the ground.
     */
    static void dockClear(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        Vec3 station = Vec3.atBottomCenterOf(helper.absolutePos(A));
        Vec3 way = RopewayLine.centre(helper.absolutePos(TOWER_TOP), false).subtract(RopewayLine.centre(helper.absolutePos(A), true)).multiply(1, 0, 1).normalize();
        double out = gondola.position().subtract(station).dot(way);
        // the bucket's rim six and a half pixels either way along its rope, the station's cabinet half a block
        double gap = out - 6.5 / 16 - 0.5;
        check(helper, gap >= 0.4, "the docked bucket a good way clear of the station: " + gap + " (out " + out + ")");
        // the hanger's leg, down the bucket's back corner (the end towards the station it waits at): 10.25 pixels back
        double legGap = out - 10.25 / 16 - 0.5;
        check(helper, legGap >= 0.2, "and its hanger's leg clear of it too: " + legGap);
        // a span climbing one in one: the dock's run across the ground the same
        RopewayPath steep = new RopewayPath(List.of(helper.absolutePos(A), helper.absolutePos(A).offset(5, 5, 0), helper.absolutePos(A).offset(10, 0, 0)));
        Vec3 docked = steep.at(steep.dockStart());
        Vec3 first = RopewayLine.ropeAt(RopewayLine.centre(helper.absolutePos(A), true), null, RopewayLine.centre(helper.absolutePos(A).offset(5, 5, 0), false));
        check(helper, Math.abs(Math.hypot(docked.x - first.x, docked.z - first.z) - RopewayLine.DOCK) < 0.05,
                "on a steep span the dock is as far out across the ground: " + Math.hypot(docked.x - first.x, docked.z - first.z));
        Vec3 arriving = steep.at(steep.dockEnd());
        Vec3 last = RopewayLine.ropeAt(RopewayLine.centre(helper.absolutePos(A).offset(10, 0, 0), true),
                RopewayLine.centre(helper.absolutePos(A).offset(5, 5, 0), false), null);
        check(helper, Math.abs(Math.hypot(arriving.x - last.x, arriving.z - last.z) - RopewayLine.DOCK) < 0.05, "and arriving at its far end");
        helper.succeed();
    }

    static void claims(GameTestHelper helper) {
        station(helper, A);
        tower(helper, TOWER, 3);
        station(helper, B);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        BlockPos claimed = helper.absolutePos(B);
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(claimed) || event.getPos().equals(helper.absolutePos(A))) {
                event.setCanceled(true);
            }
        };
        RopewayLinks.connect(level, stationAt(helper, A), towerAt(helper, TOWER_TOP));
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            ItemStack coil = new ItemStack(TecItems.ZIPLINE_CABLE.get());
            RopewayStringing.use(level, player, coil, helper.absolutePos(TOWER_TOP));
            check(helper, RopewayStringing.use(level, player, coil, claimed).equals("message.nooktech.ropeway.protected"),
                    "no cable strung into a station its player may not build at");
            check(helper, towerAt(helper, TOWER_TOP).links().size() == 1 && coil.getCount() == 1, "nothing tied, nothing spent");
            RopewayLinks.connect(level, towerAt(helper, TOWER_TOP), stationAt(helper, B));
            check(helper, GondolaItem.hang(level, player, new ItemStack(TecItems.GONDOLA.get()), claimed).equals("message.nooktech.gondola.protected"),
                    "nor a gondola hung there");
            check(helper, GondolaItem.hang(level, null, new ItemStack(TecItems.GONDOLA.get()), helper.absolutePos(A)).isEmpty(), "one hung at A");
            Gondola gondola = gondolas(helper).getFirst();
            check(helper, !gondola.hurtServer(level, level.damageSources().playerAttack(player), 1.0F) && gondola.isAlive(),
                    "and not taken down by a player who may not break blocks at its station");
            player.setShiftKeyDown(true);
            check(helper, gondola.interact(player, InteractionHand.MAIN_HAND, gondola.position())
                    == InteractionResult.FAIL, "nor its cargo opened, asked at its station, not where it hangs");
            player.setShiftKeyDown(false);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        Gondola gondola = gondolas(helper).getFirst();
        check(helper, gondola.hurtServer(level, level.damageSources().playerAttack(player), 1.0F) && !gondola.isAlive(),
                "taken down by one who may");
        helper.succeed();
    }

    /**
     * A claim divided by height holding only a station's top (the review of 2026-12-05: its foot struck, the whole station
     * came down): a player breaking its foot or its middle is refused, the station left whole; with the claim gone, it
     * comes down from any block.
     */
    static void claimedByHeight(GameTestHelper helper) {
        station(helper, A);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        BlockPos top = helper.absolutePos(A.above(2));
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(top)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            check(helper, !player.gameMode.destroyBlock(helper.absolutePos(A)), "its foot not broken");
            check(helper, !player.gameMode.destroyBlock(helper.absolutePos(A.above())), "nor its middle");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        for (int part = 0; part < RopewayStationBlock.HEIGHT; part++) {
            BlockState state = helper.getBlockState(A.above(part));
            check(helper, state.is(TecBlocks.ROPEWAY_STATION.get()) && state.getValue(RopewayStationBlock.PART) == part, "the station whole: " + part);
        }
        check(helper, player.gameMode.destroyBlock(helper.absolutePos(A.above())), "the claim gone, its middle breaks");
        helper.runAfterDelay(2, () -> {
            for (int part = 0; part < RopewayStationBlock.HEIGHT; part++) {
                check(helper, !helper.getBlockState(A.above(part)).is(TecBlocks.ROPEWAY_STATION.get()), "and all of it comes down: " + part);
            }
            helper.succeed();
        });
    }

    static void towers(GameTestHelper helper) {
        tower(helper, TOWER, 3);
        station(helper, A);
        for (int i = 0; i < 3; i++) {
            BlockState state = helper.getBlockState(TOWER.above(i));
            check(helper, state.getValue(RopewayTowerBlock.TOP) == (i == 2), "only the top section is the top: " + i);
        }
        ServerLevel level = helper.getLevel();
        ItemStack coil = new ItemStack(TecItems.ZIPLINE_CABLE.get(), 2);
        RopewayStringing.use(level, null, coil, helper.absolutePos(A));
        check(helper, RopewayStringing.use(level, null, coil, helper.absolutePos(TOWER)).equals("message.nooktech.ropeway.tied_on"),
                "a cable used on the tower's foot is made fast at its top (and paid out on from there)");
        RopewayNode top = towerAt(helper, TOWER_TOP);
        check(helper, top.links().contains(helper.absolutePos(A)), "at its top");
        helper.setBlock(TOWER.above(), Blocks.AIR);
        helper.runAfterDelay(3, () -> {
            check(helper, helper.getBlockState(TOWER_TOP).isAir(), "the section with nothing under it comes down");
            check(helper, stationAt(helper, A).links().isEmpty(), "and its cable with it");
            // the cable is dropped a block over the top it was tied to, thrown up as a chest's contents are: round the
            // tower's foot (3 blocks) it was missed now and then, risen past the box (2026-11-04)
            AABB round = new AABB(helper.absolutePos(TOWER)).inflate(3).expandTowards(0, 4, 0);
            int towers = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    round, e -> e.getItem().is(TecItems.ROPEWAY_TOWER.get())).stream()
                    .mapToInt(e -> e.getItem().getCount()).sum();
            check(helper, towers == 1, "given back: " + towers);
            int cables = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    round, e -> e.getItem().is(TecItems.ZIPLINE_CABLE.get())).stream()
                    .mapToInt(e -> e.getItem().getCount()).sum();
            check(helper, cables == 1, "the cable given back once: " + cables);
            helper.succeed();
        });
    }

    /**
     * A middle span cut and strung again tower to tower finishes the line again (0.3.0's second check found a mended line
     * unfinished: it had been cut again after the mending): a line of two towers - longer than the arena, so strung in
     * the open air over it - a gondola running on its middle span when that is cut (as shears cut it) stops there and both
     * stations find their line broken; strung again from the first tower to the second, the cable says the line is
     * finished, both stations are given the whole of it, the gondola goes on with its cargo to the far station, and
     * another may be hung on the line. The line lies within the chunk the arena stands in (held, and ticking, by the test
     * itself), so how long fresh chunks take to load plays no part here: that is {@link #notTickingAhead}'s.
     */
    static void mended(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        // the line 3 to 12 blocks into the arena's chunk (the chunks 2 blocks either side of a gondola count as its line's)
        BlockPos base = new BlockPos(SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(origin.getX())) + 3, origin.getY() + 40,
                origin.getZ());
        RopewayStationBlockEntity[] stations = twoTowerLine(helper, base);
        RopewayStationBlockEntity stationA = stations[0];
        RopewayStationBlockEntity stationB = stations[1];
        BlockPos a = stationA.getBlockPos();
        BlockPos top1 = base.offset(3, 3, 3);
        BlockPos top2 = base.offset(6, 3, 3);
        List<BlockPos> whole = List.of(a, top1, top2, stationB.getBlockPos());
        AABB round = new AABB(base).inflate(12);
        check(helper, GondolaItem.hang(level, null, new ItemStack(TecItems.GONDOLA.get()), a).isEmpty(), "a gondola hangs at A");
        Gondola gondola = level.getEntitiesOfClass(Gondola.class, round, Gondola::isAlive).getFirst();
        gondola.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 7));
        level.setBlockAndUpdate(a.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        long[] cut = {-1};
        boolean[] mended = {false};
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            if (cut[0] < 0 && gondola.state() == Gondola.State.MOVING && gondola.getX() > top1.getX() + 1.4 && gondola.getX() < top2.getX() - 0.4) {
                check(helper, RopewayLinks.cut(level, top1, top2), "the middle span cut under the gondola");
                cut[0] = now;
            }
            if (cut[0] >= 0 && !mended[0] && now - cut[0] == 45) {
                check(helper, gondola.state() == Gondola.State.HELD, "the gondola stopped on the cut span: " + gondola.state());
                check(helper, stationA.line() == null && stationB.line() == null, "both stations find their line broken");
                ItemStack again = new ItemStack(TecItems.ZIPLINE_CABLE.get());
                check(helper, RopewayStringing.use(level, null, again, top1).equals("message.nooktech.ropeway.started"), "started again at the first tower");
                String said = RopewayStringing.use(level, null, again, top2);
                check(helper, said.equals("message.nooktech.ropeway.finished"), "made fast at the second, the line is finished: " + said);
                check(helper, whole.equals(stationA.line()), "A is given the whole line again: " + stationA.line());
                check(helper, whole.reversed().equals(stationB.line()), "and B: " + stationB.line());
                mended[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, mended[0], "the span mended");
            check(helper, countIn(stationB, Items.COBBLESTONE) == 7, "the gondola goes on across it to B with its cargo: " + countIn(stationB, Items.COBBLESTONE));
            check(helper, stationA.line() != null && stationB.line() != null, "both stations keep the line: " + stationA.line() + " / " + stationB.line());
            String hung = GondolaItem.hang(level, null, new ItemStack(TecItems.GONDOLA.get()), a);
            check(helper, hung.isEmpty() || hung.equals("message.nooktech.gondola.taken"), "and another gondola may be hung on it: " + hung);
        });
    }

    /**
     * A line of two towers 40 blocks over the arena's floor at {@code base} - station A, a tower 3 east, another 6 east,
     * station B 9 east, all 3 south - built, strung in one pass and told to both stations, A charged; taken down when the
     * test ends, its gondolas and drops with it. Returns the stations A and B.
     */
    static RopewayStationBlockEntity[] twoTowerLine(GameTestHelper helper, BlockPos base) {
        ServerLevel level = helper.getLevel();
        BlockPos a = base.offset(0, 1, 3);
        BlockPos t1 = base.offset(3, 1, 3);
        BlockPos t2 = base.offset(6, 1, 3);
        BlockPos b = base.offset(9, 1, 3);
        List<BlockPos> built = new java.util.ArrayList<>();
        BlockState stationState = TecBlocks.ROPEWAY_STATION.get().defaultBlockState().setValue(RopewayStationBlock.FACING, Direction.NORTH);
        for (BlockPos foot : List.of(a, b)) {
            level.setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
            built.add(foot.below());
            for (int part = 0; part < RopewayStationBlock.HEIGHT; part++) {
                level.setBlockAndUpdate(foot.above(part), stationState.setValue(RopewayStationBlock.PART, part));
                built.add(foot.above(part));
            }
        }
        for (BlockPos foot : List.of(t1, t2)) {
            level.setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
            built.add(foot.below());
            for (int i = 0; i < 3; i++) {
                level.setBlockAndUpdate(foot.above(i), TecBlocks.ROPEWAY_TOWER.get().defaultBlockState().setValue(RopewayTowerBlock.TOP, i == 2));
                built.add(foot.above(i));
            }
        }
        AABB round = new AABB(base).inflate(12);
        TecGameTests.afterTest(helper, () -> {
            for (Gondola gondola : level.getEntitiesOfClass(Gondola.class, round, Gondola::isAlive)) {
                gondola.discard();
            }
            for (BlockPos pos : built.reversed()) {
                level.removeBlockEntity(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
            level.setBlock(a.north(), Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            for (net.minecraft.world.entity.item.ItemEntity item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, round)) {
                item.discard();
            }
        });
        BlockPos top1 = t1.above(2);
        BlockPos top2 = t2.above(2);
        ItemStack coil = new ItemStack(TecItems.ZIPLINE_CABLE.get(), 4);
        RopewayStringing.use(level, null, coil, a);
        RopewayStringing.use(level, null, coil, top1);
        RopewayStringing.use(level, null, coil, top2);
        check(helper, RopewayStringing.use(level, null, coil, b).equals("message.nooktech.ropeway.finished"), "the line strung in one pass");
        RopewayStationBlockEntity stationA = (RopewayStationBlockEntity) level.getBlockEntity(a);
        RopewayStationBlockEntity stationB = (RopewayStationBlockEntity) level.getBlockEntity(b);
        List<BlockPos> whole = List.of(a, top1, top2, b);
        check(helper, whole.equals(stationA.line()) && whole.reversed().equals(stationB.line()), "both stations have the line: " + stationA.line());
        stationA.energy().set(RopewayStationBlockEntity.CAPACITY);
        return new RopewayStationBlockEntity[] {stationA, stationB};
    }

    /**
     * A gondola never runs into a chunk that is not ticking yet (0.3.0's third check: one ran into its far station's chunk
     * while that was still loading, stopped there with nothing ticking it, asked for its line no more and so was stranded
     * for good): a line from the chunk the arena stands in to the next one east, which nothing but the line's own tickets
     * holds - the gondola waits at that chunk's edge until they have it ticking, then goes on and hands its cargo in at B.
     * The test server ticks as fast as it can while chunks load in their own time: the wait may come to hundreds of ticks.
     */
    static void notTickingAhead(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        // A 8 blocks into the last chunk the arena reaches, so the gondola's stop at B (8 blocks on) is in the next one
        int chunkX = SectionPos.blockToSectionCoord(origin.getX() + 6);
        BlockPos base = new BlockPos(SectionPos.sectionToBlockCoord(chunkX) + 8, origin.getY() + 40, origin.getZ());
        RopewayStationBlockEntity[] stations = twoTowerLine(helper, base);
        BlockPos a = stations[0].getBlockPos();
        RopewayStationBlockEntity stationB = stations[1];
        check(helper, GondolaItem.hang(level, null, new ItemStack(TecItems.GONDOLA.get()), a).isEmpty(), "a gondola hangs at A");
        Gondola gondola = level.getEntitiesOfClass(Gondola.class, new AABB(base).inflate(12), Gondola::isAlive).getFirst();
        gondola.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 7));
        check(helper, SectionPos.blockToSectionCoord(Mth.floor(gondola.path().at(gondola.path().dockEnd()).x)) == chunkX + 1,
                "its stop at B is in the chunk past the arena's");
        level.setBlockAndUpdate(a.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.onEachTick(() -> check(helper, !gondola.isAlive() || level.isPositionEntityTicking(gondola.blockPosition()),
                "never where it stops ticking: " + gondola.position()));
        helper.succeedWhen(() -> check(helper, countIn(stationB, Items.COBBLESTONE) == 7,
                "it waits for the chunk and goes on to B with its cargo: " + countIn(stationB, Items.COBBLESTONE) + ", " + gondola.state()
                        + String.format(" at %.2f", gondola.along())));
    }

    /** How many of {@code item} lie dropped round {@code at}. */
    static int dropped(GameTestHelper helper, BlockPos at, net.minecraft.world.item.Item item) {
        return helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(4),
                e -> e.isAlive() && e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * A gondola's cargo screen (0.3.0's review: it stayed open as the gondola left, a way to copy items): open while it
     * waits at a station and the player stands near, not from afar, and closed as it sets off.
     */
    static void cargoScreen(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Vec3 at = gondola.position();
        double ground = helper.absoluteVec(Vec3.ZERO).y + 1;
        player.snapTo(at.x + 1.0, ground, at.z, 0, 0);
        player.setShiftKeyDown(true);
        gondola.interact(player, InteractionHand.MAIN_HAND, at);
        player.setShiftKeyDown(false);
        check(helper, player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu chest && chest.getContainer() == gondola.cargo(),
                "sneak-use opens its cargo: " + player.containerMenu);
        check(helper, player.containerMenu.stillValid(player), "open while it waits at the station and the player is near");
        player.snapTo(at.x + 12.0, ground, at.z, 0, 0);
        check(helper, !player.containerMenu.stillValid(player), "not from twelve blocks off");
        player.snapTo(at.x + 1.0, ground, at.z, 0, 0);
        check(helper, player.containerMenu.stillValid(player), "near again");
        gondola.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 5));
        pulse(helper);
        boolean[] left = {false};
        helper.onEachTick(() -> {
            if (!left[0] && gondola.state() == Gondola.State.MOVING) {
                left[0] = true;
                check(helper, player.containerMenu == player.inventoryMenu, "its screen closed as it sets off: " + player.containerMenu);
                check(helper, !gondola.cargo().stillValid(player), "and its cargo not to be opened while it runs");
            }
        });
        helper.succeedWhen(() -> {
            check(helper, left[0], "it left");
            check(helper, countIn(stationAt(helper, B), Items.COBBLESTONE) == 5, "with its cargo, all of it delivered");
        });
    }

    /**
     * Two gondolas on one line (0.3.0's review: the second, run up to a far wheel the first waited at for cargo, waited for
     * ever, holding the line's chunks): the one at home makes room at once, empty, and both come to rest, one at each
     * station; the one waiting holds no tickets meanwhile - seen with the gondola at home kept from leaving a while (its
     * station's line taken from it) - and the cargo arrives.
     */
    static void twoGondolas(GameTestHelper helper) {
        Gondola first = gondola(helper);
        ServerLevel level = helper.getLevel();
        RopewayStationBlockEntity b = stationAt(helper, B);
        check(helper, GondolaItem.hang(level, null, new ItemStack(TecItems.GONDOLA.get()), helper.absolutePos(B)).isEmpty(), "a second hung at B");
        Gondola second = gondolas(helper).stream().filter(g -> g != first).findFirst().orElseThrow();
        check(helper, helper.absolutePos(B).equals(second.home()), "at home at B");
        List<BlockPos> bLine = b.line();
        b.setLine(null); // the second cannot leave until it is given back
        BlockPos owner = Ropeways.owner(helper.absolutePos(A), helper.absolutePos(B));
        first.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        pulse(helper);
        long[] queued = {-1};
        boolean[] restored = {false};
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            if (queued[0] < 0 && first.queued()) {
                queued[0] = now;
            }
            if (!restored[0] && queued[0] >= 0 && now - queued[0] >= Ropeways.GRACE + 5) {
                check(helper, first.queued() && second.state() == Gondola.State.DOCKED, "the first waits at B's wheel, the second there: "
                        + first.state() + " / " + second.state());
                check(helper, Ropeways.kept(level, owner) == 0, "and asks for no chunks while it waits: " + Ropeways.kept(level, owner));
                b.setLine(bLine);
                restored[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, restored[0], "the second could leave again");
            check(helper, countIn(b, Items.COBBLESTONE) == 4, "the first's cargo arrives at B: " + countIn(b, Items.COBBLESTONE));
            check(helper, first.state() == Gondola.State.DOCKED && second.state() == Gondola.State.DOCKED, "both at rest: " + first.state() + " / " + second.state());
            check(helper, !first.from().equals(second.from()), "one at each station");
            check(helper, first.cargo().isEmpty() && second.cargo().isEmpty(), "empty");
        });
    }

    /** A redstone pulse kept until the gondola can leave (here its station has no line a while), and spent by its leaving. */
    static void pulseKept(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        RopewayStationBlockEntity a = stationAt(helper, A);
        List<BlockPos> line = a.line();
        a.setLine(null);
        pulse(helper);
        helper.runAfterDelay(20, () -> {
            check(helper, gondola.state() == Gondola.State.DOCKED, "it cannot leave yet: " + gondola.state());
            check(helper, a.pulsed(), "the pulse is kept meanwhile");
            a.setLine(line);
        });
        boolean[] ran = {false};
        helper.onEachTick(() -> ran[0] |= gondola.state() == Gondola.State.MOVING);
        helper.succeedWhen(() -> {
            check(helper, ran[0], "it leaves on the kept pulse");
            check(helper, !a.pulsed(), "which its leaving spent");
        });
    }

    /**
     * A pulse at a station no gondola waits at is not kept for the next; one while a gondola hands its cargo in (B's
     * received slots full) does not send it back with it: it stays until it has handed in all it brought.
     */
    static void pulseWhileDelivering(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        ServerLevel level = helper.getLevel();
        RopewayStationBlockEntity a = stationAt(helper, A);
        RopewayStationBlockEntity b = stationAt(helper, B);
        for (int slot = RopewayStationBlockEntity.FIRST_RECEIVED; slot < RopewayStationBlockEntity.FIRST_RECEIVED + RopewayStationBlockEntity.RECEIVED; slot++) {
            b.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        helper.setBlock(B.north(), Blocks.REDSTONE_BLOCK); // no gondola at B
        helper.runAfterDelay(3, () -> {
            check(helper, !b.pulsed(), "a pulse with no gondola at the station is dropped");
            helper.setBlock(B.north(), Blocks.AIR);
            gondola.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 6));
            pulse(helper);
        });
        long[] atB = {-1};
        boolean[] emptied = {false};
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            if (atB[0] < 0 && gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(B))) {
                atB[0] = now;
            }
            if (atB[0] >= 0 && now - atB[0] == 10) {
                helper.setBlock(B.north(), Blocks.REDSTONE_BLOCK); // a pulse while it cannot hand its cargo in
            }
            if (atB[0] >= 0 && now - atB[0] == 40) {
                check(helper, gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(B)),
                        "the pulse does not send it back: " + gondola.state() + " at " + gondola.from());
                check(helper, countIn(gondola.cargo(), Items.COBBLESTONE) == 6, "it still has what it brought");
                for (int slot = RopewayStationBlockEntity.FIRST_RECEIVED; slot < RopewayStationBlockEntity.FIRST_RECEIVED + RopewayStationBlockEntity.RECEIVED; slot++) {
                    b.setItem(slot, ItemStack.EMPTY);
                }
                emptied[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, emptied[0], "B's received slots were emptied");
            check(helper, countIn(b, Items.COBBLESTONE) == 6, "and all it brought handed in: " + countIn(b, Items.COBBLESTONE));
            check(helper, countIn(a, Items.COBBLESTONE) == 0 && countIn(gondola.cargo(), Items.COBBLESTONE) == 0, "none carried back");
            check(helper, gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(A)), "and it comes home");
        });
    }

    /**
     * A station's top taken by no player (a Block Breaker, a Quarry, an explosion): its foot comes down too with its drops
     * - the station, its power on it as the loot table keeps it, and its slots' contents - not into thin air.
     */
    static void footDrops(GameTestHelper helper) {
        station(helper, A);
        RopewayStationBlockEntity a = stationAt(helper, A);
        a.energy().set(5_000);
        a.setItem(0, new ItemStack(Items.COBBLESTONE, 7));
        helper.setBlock(A.above(2), Blocks.AIR);
        helper.runAfterDelay(4, () -> {
            check(helper, helper.getBlockState(A).isAir() && helper.getBlockState(A.above()).isAir(), "the whole station is down");
            List<net.minecraft.world.entity.item.ItemEntity> stations = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new AABB(helper.absolutePos(A)).inflate(4), e -> e.getItem().is(TecItems.ROPEWAY_STATION.get()));
            check(helper, stations.size() == 1 && stations.getFirst().getItem().getCount() == 1, "the station given back once: " + stations.size());
            Integer held = stations.getFirst().getItem().get(dev.nookworks.registry.ModDataComponents.HELD_ENERGY.get());
            check(helper, held != null && held == 5_000, "with its power: " + held);
            check(helper, dropped(helper, A, Items.COBBLESTONE) == 7, "and what was in it");
            helper.succeed();
        });
    }

    /** A gondola stopped by a block put in its way draws no power while it waits; the block gone, it goes on. */
    static void blockedNoPower(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        RopewayStationBlockEntity a = stationAt(helper, A);
        gondola.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 3));
        pulse(helper);
        BlockPos[] stone = {null};
        long[] since = {-1};
        int[] energy = {-1};
        boolean[] cleared = {false};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            if (stone[0] == null && gondola.state() == Gondola.State.MOVING) {
                stone[0] = BlockPos.containing(gondola.getX() + 0.6, gondola.getY() + 0.5, gondola.getZ());
                check(helper, helper.getLevel().getBlockState(stone[0]).isAir(), "the block goes into open air before it: " + stone[0]);
                helper.getLevel().setBlockAndUpdate(stone[0], Blocks.STONE.defaultBlockState());
            }
            if (stone[0] != null && since[0] < 0 && gondola.blocked()) {
                since[0] = now;
                energy[0] = a.energyStored();
            }
            if (since[0] >= 0 && !cleared[0] && now - since[0] == 30) {
                check(helper, gondola.blocked() && gondola.state() == Gondola.State.MOVING, "it waits at the block");
                check(helper, a.energyStored() == energy[0], "drawing nothing meanwhile: " + (energy[0] - a.energyStored()) + " FE");
                helper.getLevel().setBlockAndUpdate(stone[0], Blocks.AIR.defaultBlockState());
                cleared[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, since[0] >= 0, "the block stopped it");
            check(helper, cleared[0] && countIn(stationAt(helper, B), Items.COBBLESTONE) == 3, "and, taken away, it goes on to B");
        });
    }

    /**
     * A rider leaving the game mid-ride is let off before they are saved, the fall from where they hung forgiven: the
     * gondola stays on its line and goes on (the user, 2026-11-06, D12-5: the game took it along with them), nothing is
     * dropped, and the line's chunks are kept while it runs.
     */
    static void riderLeaves(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        ServerLevel level = helper.getLevel();
        BlockPos owner = Ropeways.owner(helper.absolutePos(A), helper.absolutePos(B));
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Vec3 at = gondola.position();
        player.snapTo(at.x + 1.0, helper.absoluteVec(Vec3.ZERO).y + 1, at.z, 0, 0);
        gondola.interact(player, InteractionHand.MAIN_HAND, at);
        check(helper, player.getVehicle() == gondola, "the player steps in");
        long[] left = {-1};
        helper.onEachTick(() -> {
            if (left[0] < 0 && gondola.state() == Gondola.State.MOVING && gondola.along() > 1.6) {
                check(helper, player.getVehicle() == gondola, "riding when they leave");
                level.getServer().getPlayerList().remove(player);
                left[0] = level.getGameTime();
                check(helper, !gondola.isRemoved() && !player.isPassenger(), "let off, the gondola left on its line");
                check(helper, dev.nooktech.zipline.ZiplineTrolley.guarded(player), "the fall from where they hung forgiven");
            }
        });
        helper.succeedWhen(() -> {
            check(helper, left[0] >= 0 && level.getGameTime() - left[0] > 5, "they left a while ago");
            check(helper, gondolas(helper).size() == 1 && gondola.isAlive(), "the gondola still on the line");
            check(helper, dropped(helper, TOWER, TecItems.GONDOLA.get()) == 0, "and none dropped");
            check(helper, gondola.state() != Gondola.State.MOVING || Ropeways.kept(level, owner) > 0, "its line's chunks kept while it runs");
        });
    }

    /** A station broken under a docked gondola: the gondola given back where it hung, with its cargo. */
    static void stationBrokenUnder(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        gondola.cargo().setItem(0, new ItemStack(Items.DIAMOND, 3));
        helper.setBlock(A, Blocks.AIR);
        helper.runAfterDelay(5, () -> {
            check(helper, !gondola.isAlive(), "the gondola falls");
            check(helper, dropped(helper, A, TecItems.GONDOLA.get()) == 1, "given back once: " + dropped(helper, A, TecItems.GONDOLA.get()));
            check(helper, dropped(helper, A, Items.DIAMOND) == 3, "with its cargo");
            helper.succeed();
        });
    }

    /** One powered end suffices: the station it leaves empty, it runs on the far station's power. */
    static void farPower(GameTestHelper helper) {
        Gondola gondola = gondola(helper);
        RopewayStationBlockEntity a = stationAt(helper, A);
        RopewayStationBlockEntity b = stationAt(helper, B);
        a.energy().set(0);
        b.energy().set(RopewayStationBlockEntity.CAPACITY);
        gondola.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 2));
        pulse(helper);
        helper.succeedWhen(() -> {
            check(helper, countIn(b, Items.COBBLESTONE) == 2, "it arrives with its cargo");
            check(helper, a.energyStored() == 0, "A, unpowered, gave nothing");
            check(helper, b.energyStored() < RopewayStationBlockEntity.CAPACITY, "B paid for the run: " + b.energyStored());
        });
    }

    /**
     * A line running off the compass - across the arena's diagonal, and one turning 45 degrees at its tower - lets its
     * gondolas by the tower: on the diagonal they stopped beside it, the square box round the bucket reaching the corner of
     * the lattice it hangs clear of (the user, 2026-11-04). Each way along each line is walked looking for a block in the
     * gondola's way, then a gondola carries cargo along the diagonal and comes back.
     */
    static void offCompass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos[][] lines = {
                {new BlockPos(0, 1, 3), new BlockPos(3, 1, 3), new BlockPos(6, 1, 6)},
                {new BlockPos(0, 1, 2), new BlockPos(3, 1, 3), new BlockPos(6, 1, 4)},
                {new BlockPos(0, 1, 0), new BlockPos(3, 1, 3), new BlockPos(6, 1, 6)}};
        for (BlockPos[] nodes : lines) {
            for (BlockPos cell : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(6, 4, 6))) {
                helper.setBlock(cell, Blocks.AIR);
            }
            station(helper, nodes[0]);
            tower(helper, nodes[1], 3);
            station(helper, nodes[2]);
            BlockPos top = nodes[1].above(2);
            RopewayLinks.connect(level, stationAt(helper, nodes[0]), towerAt(helper, top));
            double length = RopewayLinks.connect(level, towerAt(helper, top), stationAt(helper, nodes[2]));
            check(helper, length > 0, "the line is finished: " + List.of(nodes));
            List<BlockPos> line = List.of(helper.absolutePos(nodes[0]), helper.absolutePos(top), helper.absolutePos(nodes[2]));
            for (List<BlockPos> way : List.of(line, line.reversed())) {
                RopewayPath path = new RopewayPath(way);
                for (double along = path.dockStart(); along <= path.dockEnd(); along += 0.05) {
                    BlockPos hit = RopewayLine.blocking(level, RopewayLine.gondolaBox(path.at(along)), way);
                    check(helper, hit == null, "nothing in a gondola's way along " + List.of(nodes) + ": " + hit + " at " + along);
                }
            }
        }
        // the diagonal left standing: a gondola runs it
        BlockPos a = new BlockPos(0, 1, 0);
        BlockPos b = new BlockPos(6, 1, 6);
        stationAt(helper, a).energy().set(RopewayStationBlockEntity.CAPACITY);
        check(helper, GondolaItem.hang(level, null, new ItemStack(TecItems.GONDOLA.get()), helper.absolutePos(a)).isEmpty(),
                "a gondola hangs at the diagonal's station");
        Gondola gondola = gondolas(helper).getFirst();
        gondola.cargo().setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        helper.setBlock(a.west(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            check(helper, countIn(stationAt(helper, b), Items.COBBLESTONE) == 4, "it goes by the tower to the far station");
            check(helper, gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(a)), "and back by it: "
                    + gondola.state() + (gondola.blocked() ? ", blocked" : ""));
        });
    }
}

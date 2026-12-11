package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;

import dev.nooktech.bulkhead.BulkheadFace;
import dev.nooktech.bulkhead.BulkheadNetwork;
import dev.nooktech.bulkhead.BulkheadNodeBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Bulkhead Node and its Plasma Bulkhead (the user, 2026-12-10): a face between four full, switched-on nodes; a
 * sealed box and its shared edges; the charge, at its rate, and only a full one switching on; redstone on its change and
 * a click always winning; a block in the way; a creature pushed out; an empty hand on the wall; the Wrench alone taking a
 * node up, its charge kept; and a Wither shut in a sealed box breaking none of it.
 */
final class BulkheadTests {
    private BulkheadTests() {}

    static void register() {
        test("bulkhead_a_face_rises_between_four_full_nodes_and_falls_with_one_off", 80, BulkheadTests::face);
        test("bulkhead_a_box_of_eight_nodes_seals_and_one_off_lowers_only_its_three_faces", 80, BulkheadTests::box);
        test("bulkhead_the_membrane_runs_between_the_nodes_middles_a_pixel_thin", 80, BulkheadTests::membrane);
        test("bulkhead_a_strike_ripples_across_the_membrane_square_by_square", 80, BulkheadTests::ripple);
        test("bulkhead_a_node_fills_at_its_rate_and_switches_on_only_full", 40, BulkheadTests::charging);
        test("bulkhead_redstone_switches_a_node_on_its_change_and_a_click_always_wins", 100, BulkheadTests::redstone);
        test("bulkhead_a_redstone_clock_neither_flickers_a_face_nor_shuts_a_player_in", 200, BulkheadTests::clock);
        test("bulkhead_a_face_at_the_top_of_the_world_comes_down_with_its_corner", 80, BulkheadTests::worldTop);
        test("bulkhead_a_piston_drawing_back_takes_neither_a_node_nor_its_wall", BulkheadTests::piston);
        test("bulkhead_a_saved_face_out_of_reach_is_not_loaded", BulkheadTests::badSave);
        test("bulkhead_the_wall_answers_only_both_hands_empty_and_a_stray_cell_goes", 60, BulkheadTests::hands);
        test("bulkhead_a_block_in_a_face_keeps_it_down_until_it_goes", 100, BulkheadTests::blocked);
        test("bulkhead_a_creature_in_a_rising_face_is_pushed_out_to_its_side", 60, BulkheadTests::pushed);
        test("bulkhead_an_empty_hand_on_the_wall_switches_off_the_nearest_corner", 80, BulkheadTests::wallClick);
        test("bulkhead_nothing_breaks_it_and_only_the_wrench_takes_a_node_up", 80, BulkheadTests::unbreakable);
        test("bulkhead_a_wither_shut_in_a_sealed_box_breaks_none_of_it", 160, BulkheadTests::wither);
        test("bulkhead_a_wither_against_the_wall_breaks_nothing_beyond_it", 120, BulkheadTests::witherAgainstTheWall);
        test("bulkhead_a_skull_loosed_beyond_the_wall_is_stopped_there", 60, BulkheadTests::skullBeyond);
        test("bulkhead_a_node_saves_its_charge_switch_and_faces", 60, BulkheadTests::saved);
        test("bulkhead_a_rising_floor_lifts_a_small_creature_onto_it_not_into_the_ground", 60, BulkheadTests::floorLifts);
        test("bulkhead_a_click_on_a_nodes_quarter_of_the_wall_is_one_on_the_wall", 80, BulkheadTests::finClick);
        test("bulkhead_a_node_takes_its_rate_a_tick_from_all_that_feed_it", 40, BulkheadTests::rateATick);
        test("bulkhead_a_redstone_change_waiting_out_its_gap_outlasts_a_save", 100, BulkheadTests::redstoneSaved);
        test("bulkhead_a_client_shows_no_more_ripple_panels_at_once_than_its_budget", BulkheadTests::rippleBudget);
    }

    /** A node set at {@code pos}, filled if {@code full}, switched on if {@code on}. */
    static BulkheadNodeBlockEntity node(GameTestHelper helper, BlockPos pos, boolean full, boolean on) {
        helper.setBlock(pos, TecBlocks.BULKHEAD_NODE.get());
        BulkheadNodeBlockEntity node = helper.getBlockEntity(pos, BulkheadNodeBlockEntity.class);
        if (full) {
            node.energy().set(BulkheadNodeBlockEntity.CAPACITY);
        }
        if (on) {
            node.setSwitched(helper.getLevel(), true, null);
        }
        return node;
    }

    static boolean plasma(GameTestHelper helper, int x, int y, int z) {
        return helper.getBlockState(new BlockPos(x, y, z)).is(TecBlocks.PLASMA_BULKHEAD.get());
    }

    /** Eight full, switched-on nodes at the corners of the box from {@code lo} to {@code hi}. */
    static BulkheadNodeBlockEntity[] box(GameTestHelper helper, BlockPos lo, BlockPos hi) {
        BulkheadNodeBlockEntity[] nodes = new BulkheadNodeBlockEntity[8];
        int i = 0;
        for (int x : new int[] {lo.getX(), hi.getX()}) {
            for (int y : new int[] {lo.getY(), hi.getY()}) {
                for (int z : new int[] {lo.getZ(), hi.getZ()}) {
                    nodes[i++] = node(helper, new BlockPos(x, y, z), true, true);
                }
            }
        }
        return nodes;
    }

    /** A face in the plane z = 2 from (1, 1) to (5, 5): its middle, its sides, not its corners; one node off, it falls. */
    static void face(GameTestHelper helper) {
        node(helper, new BlockPos(1, 1, 2), true, true);
        node(helper, new BlockPos(5, 1, 2), true, true);
        node(helper, new BlockPos(1, 5, 2), true, true);
        BulkheadNodeBlockEntity last = node(helper, new BlockPos(5, 5, 2), true, true);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    check(helper, plasma(helper, 3, 3, 2) && plasma(helper, 3, 1, 2) && plasma(helper, 1, 3, 2) && plasma(helper, 5, 4, 2),
                            "the face's middle and sides are plasma");
                    check(helper, helper.getBlockState(new BlockPos(1, 1, 2)).is(TecBlocks.BULKHEAD_NODE.get()), "its corners stay nodes");
                    check(helper, !plasma(helper, 3, 3, 1) && !plasma(helper, 3, 3, 3), "nothing before or behind it");
                })
                .thenExecute(() -> last.setSwitched(helper.getLevel(), false, null))
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(3, 3, 2)).isAir()
                        && helper.getBlockState(new BlockPos(3, 1, 2)).isAir(), "one corner off, the face falls"))
                .thenSucceed();
    }

    /**
     * Eight nodes at a box's corners raise its six faces, sealing it, edges and all; the corner at (1, 1, 1) switched off,
     * its three faces fall, while the three across from it stand - the edges they share with the fallen ones too.
     */
    static void box(GameTestHelper helper) {
        BulkheadNodeBlockEntity[] nodes = box(helper, new BlockPos(1, 1, 1), new BlockPos(5, 5, 5));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (int a = 1; a <= 5; a++) {
                        for (int b = 1; b <= 5; b++) {
                            boolean corner = (a == 1 || a == 5) && (b == 1 || b == 5);
                            if (!corner) {
                                check(helper, plasma(helper, 1, a, b) && plasma(helper, 5, a, b) && plasma(helper, a, 1, b) && plasma(helper, a, 5, b)
                                        && plasma(helper, a, b, 1) && plasma(helper, a, b, 5), "every face's cell is plasma at " + a + ", " + b);
                            }
                        }
                    }
                    check(helper, helper.getBlockState(new BlockPos(3, 3, 3)).isAir(), "the inside stays air");
                })
                .thenExecute(() -> nodes[0].setSwitched(helper.getLevel(), false, null))
                .thenWaitUntil(() -> {
                    check(helper, helper.getBlockState(new BlockPos(1, 3, 3)).isAir() && helper.getBlockState(new BlockPos(3, 1, 3)).isAir()
                            && helper.getBlockState(new BlockPos(3, 3, 1)).isAir(), "the three faces at the corner switched off fall");
                    check(helper, helper.getBlockState(new BlockPos(1, 1, 3)).isAir(), "with the edge between two of them");
                    check(helper, plasma(helper, 5, 3, 3) && plasma(helper, 3, 5, 3) && plasma(helper, 3, 3, 5), "the three across stand");
                    check(helper, plasma(helper, 5, 3, 1) && plasma(helper, 1, 5, 3) && plasma(helper, 3, 1, 5),
                            "and keep the edges they share with fallen faces");
                })
                .thenSucceed();
    }

    /**
     * The membrane (the user, 2026-12-11: 「バリアは薄く（1ピクセルとか）」, 「ノードはコンジットサイズにして」): a face's
     * middle cell holds all four quarters of its plane, a cell at its edge the half toward its inside, a box's edge an L of
     * two planes; its shape a pixel thin. A node is a conduit's size, with the quarters of the faces it is a corner of in
     * its block - read from the plasma beside it - so nothing slips past a corner; and with a face fallen, the edge it
     * shared keeps the standing face's half.
     */
    static void membrane(GameTestHelper helper) {
        BulkheadNodeBlockEntity[] nodes = box(helper, new BlockPos(1, 1, 1), new BlockPos(5, 5, 5));
        java.util.function.BiFunction<Direction.Axis, int[], Integer> bit = (normal, s) -> 1 << dev.nooktech.bulkhead.PlasmaBulkheadBlock.bit(normal, s[0], s[1]);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, plasma(helper, 3, 3, 1), "the box is sealed"))
                .thenExecute(() -> {
                    int middle = dev.nooktech.bulkhead.PlasmaBulkheadBlock.mask(helper.getBlockState(new BlockPos(3, 3, 1)));
                    check(helper, middle == 0xF << Direction.Axis.Z.ordinal() * 4, "a face's middle cell holds its plane's four quarters: " + middle);
                    // the floor (y = 1), its plane's axes x and z
                    int edge = dev.nooktech.bulkhead.PlasmaBulkheadBlock.mask(helper.getBlockState(new BlockPos(3, 1, 3)));
                    int floor = bit.apply(Direction.Axis.Y, new int[] {0, 0}) | bit.apply(Direction.Axis.Y, new int[] {0, 1})
                            | bit.apply(Direction.Axis.Y, new int[] {1, 0}) | bit.apply(Direction.Axis.Y, new int[] {1, 1});
                    check(helper, edge == floor, "a floor's middle cell holds the floor's four quarters: " + edge);
                    int corner = dev.nooktech.bulkhead.PlasmaBulkheadBlock.mask(helper.getBlockState(new BlockPos(1, 3, 1)));
                    int l = bit.apply(Direction.Axis.X, new int[] {0, 1}) | bit.apply(Direction.Axis.X, new int[] {1, 1})
                            | bit.apply(Direction.Axis.Z, new int[] {1, 0}) | bit.apply(Direction.Axis.Z, new int[] {1, 1});
                    check(helper, corner == l, "a box's upright edge holds an L: the inner halves of the two walls: " + corner + " not " + l);
                    BlockPos cell = helper.absolutePos(new BlockPos(3, 3, 1));
                    net.minecraft.world.phys.AABB shape = helper.getBlockState(new BlockPos(3, 3, 1))
                            .getCollisionShape(helper.getLevel(), cell).bounds();
                    check(helper, Math.abs(shape.maxZ - shape.minZ - 1 / 16.0) < 1e-6 && Math.abs(shape.minZ - 7.5 / 16) < 1e-6,
                            "its shape a pixel thin through the middle: " + shape);
                    BlockPos node = helper.absolutePos(new BlockPos(1, 1, 1));
                    int fins = dev.nooktech.bulkhead.BulkheadNodeBlock.fins(helper.getLevel(), node);
                    int inner = bit.apply(Direction.Axis.X, new int[] {1, 1}) | bit.apply(Direction.Axis.Y, new int[] {1, 1})
                            | bit.apply(Direction.Axis.Z, new int[] {1, 1});
                    check(helper, fins == inner, "a box's corner node holds the inner quarter of each of its three faces: " + fins);
                    // the inner quarter of its face at z: out toward +x and +y, past its frame and between its prongs
                    var nodeShape = helper.getBlockState(new BlockPos(1, 1, 1)).getCollisionShape(helper.getLevel(), node);
                    Vec3 inFin = new Vec3(0.85, 0.85, 0.5);
                    check(helper, nodeShape.toAabbs().stream().anyMatch(box -> box.contains(inFin)),
                            "its shape takes in the membrane's quarters inside its block: " + nodeShape.bounds());
                    check(helper, dev.nooktech.bulkhead.BulkheadNodeBlock.BODY.toAabbs().stream().noneMatch(box -> box.contains(inFin)),
                            "where its body alone is not");
                    BlockPos lone = helper.absolutePos(new BlockPos(7, 1, 7));
                    helper.setBlock(new BlockPos(7, 1, 7), TecBlocks.BULKHEAD_NODE.get());
                    check(helper, !net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(
                            helper.getBlockState(new BlockPos(7, 1, 7)).getCollisionShape(helper.getLevel(), lone),
                            dev.nooktech.bulkhead.BulkheadNodeBlock.BODY, net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME),
                            "a node alone is its body, its frame and its prongs");
                })
                .thenExecute(() -> nodes[0].setSwitched(helper.getLevel(), false, null))
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(3, 3, 1)).isAir(), "the corner off, its faces fall"))
                .thenExecute(() -> {
                    // (3, 1, 5): the floor's (y = 1, fallen) edge with the wall at z = 5 (standing), its plane's axes x and y
                    int kept = dev.nooktech.bulkhead.PlasmaBulkheadBlock.mask(helper.getBlockState(new BlockPos(3, 1, 5)));
                    int half = bit.apply(Direction.Axis.Z, new int[] {0, 1}) | bit.apply(Direction.Axis.Z, new int[] {1, 1});
                    check(helper, kept == half, "the edge the fallen floor shared keeps the standing wall's upper half: " + kept);
                })
                .thenSucceed();
    }

    /**
     * A strike on the wall sends a ripple (the user, 2026-12-11: 「波紋状に、ブロックのテクスチャが変わっていくイメージ」,
     * then a picture of square rings a pixel thin): across the membrane's own panels as far as it reaches - every panel
     * of the face, the nodes' fins too, when it reaches far, none past the membrane's edge, none of another plane - its
     * rings spreading pixel by pixel, the first ahead of the others, none past its reach, all gone when it ends; and the
     * ripple's particle reaches a player near. And the membrane's bright edge runs round the face, not across it.
     */
    static void ripple(GameTestHelper helper) {
        node(helper, new BlockPos(1, 1, 2), true, true);
        node(helper, new BlockPos(5, 1, 2), true, true);
        node(helper, new BlockPos(1, 5, 2), true, true);
        node(helper, new BlockPos(5, 5, 2), true, true);
        ServerLevel level = helper.getLevel();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, plasma(helper, 3, 3, 2), "the face rises"))
                .thenExecute(() -> {
                    // the membrane from 1.5 to 5.5 along x and y: four blocks a side, eight panels
                    BlockPos middle = helper.absolutePos(new BlockPos(3, 3, 2));
                    Vec3 centre = helper.absoluteVec(new Vec3(3.5, 3.5, 2.5));
                    var all = dev.nooktech.bulkhead.BulkheadRipple.panels(level, middle, Direction.Axis.Z, centre, 160);
                    check(helper, all.size() == 64, "reaching far, every panel of the face, the nodes' fins too: " + all.size());
                    Vec3 low = helper.absoluteVec(new Vec3(1.5, 1.5, 2.5));
                    Vec3 high = helper.absoluteVec(new Vec3(5.5, 5.5, 2.5));
                    for (var panel : all) {
                        Vec3 c = panel.centre();
                        check(helper, c.x > low.x && c.x < high.x && c.y > low.y && c.y < high.y && Math.abs(c.z - centre.z) < 1e-9,
                                "no panel past the membrane's edge: " + c);
                    }
                    // a block's reach, square: the panel struck, two each way along each axis
                    check(helper, dev.nooktech.bulkhead.BulkheadRipple.panels(level, middle, Direction.Axis.Z, centre, 16).size() == 25,
                            "reaching a block, the panels within it, square");
                    check(helper, dev.nooktech.bulkhead.BulkheadRipple.panels(level, middle, Direction.Axis.X, centre, 160).isEmpty(),
                            "none of a plane the wall does not stand in");
                    int reach = 40;
                    check(helper, dev.nooktech.bulkhead.BulkheadRipple.ring(0, 0, reach) == 1
                            && dev.nooktech.bulkhead.BulkheadRipple.ring(0, 5, reach) > dev.nooktech.bulkhead.BulkheadRipple.ring(0, 2, reach)
                            && dev.nooktech.bulkhead.BulkheadRipple.ring(1, 5, reach) < dev.nooktech.bulkhead.BulkheadRipple.ring(0, 5, reach)
                            && dev.nooktech.bulkhead.BulkheadRipple.ring(2, 1, reach) == -1,
                            "the rings spread pixel by pixel, the first ahead of the others");
                    int lasts = dev.nooktech.bulkhead.BulkheadRipple.lasts(reach);
                    for (double t = 0; t <= lasts; t += 0.5) {
                        for (int k = 0; k < dev.nooktech.bulkhead.BulkheadRipple.RINGS; k++) {
                            check(helper, dev.nooktech.bulkhead.BulkheadRipple.ring(k, t, reach) <= reach, "no ring past its reach");
                        }
                    }
                    for (int c = 0; c <= reach; c++) {
                        check(helper, dev.nooktech.bulkhead.BulkheadRipple.ring(0, lasts, reach) == -1
                                && dev.nooktech.bulkhead.BulkheadRipple.ring(dev.nooktech.bulkhead.BulkheadRipple.RINGS - 1, lasts, reach) == -1
                                && dev.nooktech.bulkhead.BulkheadRipple.haze(c, lasts, reach) == 0.0
                                && dev.nooktech.bulkhead.BulkheadRipple.point(c, lasts) == 0.0, "all gone when it ends");
                    }
                    // the bright edge: of the face's quarters, those on its rim, along its rim only - 8 a side
                    long rimEdges = 0;
                    for (int x = 1; x <= 5; x++) {
                        for (int y = 1; y <= 5; y++) {
                            BlockPos cell = helper.absolutePos(new BlockPos(x, y, 2));
                            rimEdges += Long.bitCount(dev.nooktech.bulkhead.PlasmaBulkheadBlock.rims(level, cell,
                                    dev.nooktech.bulkhead.PlasmaBulkheadBlock.held(level, cell)));
                        }
                    }
                    check(helper, rimEdges == 32, "the bright edge round the face, a quarter's edge at a time: " + rimEdges);
                    check(helper, dev.nooktech.bulkhead.PlasmaBulkheadBlock.rims(level, middle,
                            dev.nooktech.bulkhead.PlasmaBulkheadBlock.held(level, middle)) == 0, "none across the face's middle");
                    ServerPlayer player = TecGameTests.serverPlayer(helper);
                    player.snapTo(helper.absoluteVec(new Vec3(3.5, 2, 0.5)));
                    io.netty.channel.embedded.EmbeddedChannel channel = (io.netty.channel.embedded.EmbeddedChannel) player.connection.getConnection().channel();
                    channel.runPendingTasks();
                    channel.flushOutbound();
                    while (channel.readOutbound() != null) {
                        // what was sent before the strike
                    }
                    check(helper, dev.nooktech.bulkhead.BulkheadHits.ripple(level, middle, centre, Direction.NORTH, 2.5), "a strike sends a ripple");
                    channel.runPendingTasks();
                    channel.flushOutbound();
                    boolean sent = false;
                    for (Object out = channel.readOutbound(); out != null; out = channel.readOutbound()) {
                        sent |= out instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket particles
                                && particles.particle().getType() == dev.nooktech.registry.TecParticles.BULKHEAD_RIPPLE.get();
                    }
                    check(helper, sent, "and its ripple reaches the player near");
                })
                .thenSucceed();
    }

    /**
     * A node takes power at 2,000 FE a tick at most, gives none, and is full at 10,000,000; before that a click on it
     * only says how full it is, and it does not switch on; full, a click switches it on.
     */
    static void charging(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        BulkheadNodeBlockEntity node = node(helper, pos, false, false);
        int took;
        try (Transaction tx = Transaction.openRoot()) {
            took = node.energy().insert(1_000_000, tx);
            tx.commit();
        }
        check(helper, took == BulkheadNodeBlockEntity.RATE, "it takes its rate at most: " + took);
        try (Transaction tx = Transaction.openRoot()) {
            check(helper, node.energy().extract(1_000, tx) == 0, "and gives none out");
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit);
        check(helper, !node.switched(), "not full, a click does not switch it on");
        node.energy().set(BulkheadNodeBlockEntity.CAPACITY);
        check(helper, node.charged(), "full at 10,000,000 FE");
        helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit);
        check(helper, node.switched(), "full, a click switches it on");
        helper.succeedWhen(() -> check(helper, helper.getBlockState(pos).getValue(dev.nooktech.bulkhead.BulkheadNodeBlock.ACTIVE),
                "and it is active"));
    }

    /**
     * A redstone signal coming on switches a full node on; a click then switches it off though the signal stays, and the
     * signal going and coming back leaves it off - held off by the hand - until a click switches it on; the signal going
     * then switches it off.
     */
    static void redstone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        BulkheadNodeBlockEntity node = node(helper, pos, true, false);
        BlockPos lever = new BlockPos(3, 1, 2);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(lever, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> check(helper, node.switched(), "the signal coming on switches it on"))
                .thenExecute(() -> helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit))
                .thenWaitUntil(() -> check(helper, !node.switched() && node.heldOff(), "a click switches it off though the signal stays"))
                .thenExecute(() -> helper.setBlock(lever, Blocks.AIR))
                .thenExecuteAfter(12, () -> helper.setBlock(lever, Blocks.REDSTONE_BLOCK))
                .thenExecuteAfter(25, () -> check(helper, !node.switched(), "the signal going and coming back leaves it off, held by the hand"))
                .thenExecute(() -> helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit))
                .thenExecute(() -> check(helper, node.switched() && !node.heldOff(), "a click switches it on again"))
                .thenExecute(() -> helper.setBlock(lever, Blocks.AIR))
                .thenWaitUntil(() -> check(helper, !node.switched(), "and the signal going switches it off"))
                .thenSucceed();
    }

    /**
     * A redstone clock on a box's corner: switched at most every ten ticks, not every change; and once the wall is clicked
     * from inside, the clock never raises the face again under the player walking out.
     */
    static void clock(GameTestHelper helper) {
        BulkheadNodeBlockEntity[] nodes = box(helper, new BlockPos(1, 1, 1), new BlockPos(5, 5, 5));
        BulkheadNodeBlockEntity corner = nodes[7]; // (5, 5, 5)
        BlockPos clock = new BlockPos(6, 5, 5);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
        int[] ticks = {0};
        int[] flips = {0};
        boolean[] last = {true};
        var sequence = helper.startSequence()
                .thenWaitUntil(() -> check(helper, plasma(helper, 5, 3, 3), "the box is sealed"));
        for (int i = 0; i < 20; i++) {
            int n = i;
            sequence = sequence.thenExecuteAfter(2, () -> {
                helper.setBlock(clock, n % 2 == 0 ? Blocks.REDSTONE_BLOCK : Blocks.AIR);
                if (corner.switched() != last[0]) {
                    last[0] = corner.switched();
                    flips[0]++;
                }
                ticks[0] += 2;
            });
        }
        sequence.thenExecute(() -> check(helper, flips[0] <= ticks[0] / BulkheadNodeBlockEntity.REDSTONE_GAP + 1,
                        "a clock of four ticks switches it at most every ten: " + flips[0] + " in " + ticks[0]))
                .thenExecute(() -> corner.switchByHand(helper.getLevel(), true, null)) // on again by hand, the clock stopped
                .thenWaitUntil(() -> check(helper, plasma(helper, 5, 3, 3), "the box sealed again"))
                .thenExecute(() -> {
                    BlockPos cell = helper.absolutePos(new BlockPos(5, 3, 4));
                    check(helper, BulkheadNetwork.switchOffNearest(helper.getLevel(), cell, Direction.WEST, player), "the wall answers the click");
                    check(helper, !corner.switched() && corner.heldOff(), "its nearest corner switched off and held: " + corner.getBlockPos());
                })
                .thenExecuteAfter(2, () -> helper.setBlock(clock, Blocks.AIR))
                .thenExecuteAfter(2, () -> helper.setBlock(clock, Blocks.REDSTONE_BLOCK))
                .thenExecuteAfter(2, () -> helper.setBlock(clock, Blocks.AIR))
                .thenExecuteAfter(2, () -> helper.setBlock(clock, Blocks.REDSTONE_BLOCK))
                .thenExecuteAfter(30, () -> {
                    check(helper, !corner.switched(), "the clock does not switch it on again");
                    check(helper, helper.getBlockState(new BlockPos(5, 3, 3)).isAir(), "and the wall stays down");
                })
                .thenSucceed();
    }

    /** A stone in the face's way keeps it down, said in its owner's look; the stone gone, the face rises. */
    static void blocked(GameTestHelper helper) {
        BlockPos stone = new BlockPos(3, 2, 2);
        helper.setBlock(stone, Blocks.STONE);
        BulkheadNodeBlockEntity owner = node(helper, new BlockPos(1, 1, 2), true, true);
        node(helper, new BlockPos(5, 1, 2), true, true);
        node(helper, new BlockPos(1, 5, 2), true, true);
        node(helper, new BlockPos(5, 5, 2), true, true);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, owner.look(0).why() == BulkheadNodeBlockEntity.Why.BLOCKED
                        && helper.absolutePos(stone).equals(owner.look(0).blockedAt()), "the stone keeps the face down: " + owner.look(0)))
                .thenExecute(() -> check(helper, !plasma(helper, 3, 3, 2), "no plasma while it is there"))
                .thenExecute(() -> helper.setBlock(stone, Blocks.AIR))
                .thenWaitUntil(() -> check(helper, plasma(helper, 3, 3, 2) && plasma(helper, 3, 2, 2), "the stone gone, the face rises"))
                .thenSucceed();
    }

    /** A pig standing in a face as it rises is moved out of it, to the side its middle was on. */
    static void pushed(GameTestHelper helper) {
        Pig pig = helper.spawn(EntityTypes.PIG, new Vec3(3.5, 1, 2.65));
        pig.setNoAi(true);
        node(helper, new BlockPos(1, 1, 2), true, true);
        node(helper, new BlockPos(5, 1, 2), true, true);
        node(helper, new BlockPos(1, 5, 2), true, true);
        node(helper, new BlockPos(5, 5, 2), true, true);
        double plane = helper.absolutePos(new BlockPos(0, 0, 2)).getZ();
        helper.succeedWhen(() -> {
            check(helper, plasma(helper, 3, 2, 2), "the face rises");
            check(helper, pig.getBoundingBox().minZ >= plane + dev.nooktech.bulkhead.PlasmaBulkheadBlock.TO,
                    "the pig is out of its membrane, on its far side: " + pig.getBoundingBox());
        });
    }

    /**
     * A player shut in a sealed box clicks its wall with an empty hand: the node at the corner of that face nearest them
     * switches off, and the faces at it fall - the way out (the user: 「閉じ込められても…出られる」).
     */
    static void wallClick(GameTestHelper helper) {
        BulkheadNodeBlockEntity[] nodes = box(helper, new BlockPos(1, 1, 1), new BlockPos(5, 5, 5));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, plasma(helper, 5, 3, 3), "the box is sealed"))
                .thenExecute(() -> {
                    BlockPos cell = helper.absolutePos(new BlockPos(5, 2, 4));
                    check(helper, BulkheadNetwork.switchOffNearest(helper.getLevel(), cell, Direction.WEST, player), "the wall answers the click");
                })
                .thenWaitUntil(() -> {
                    // the player's eyes (y 3.62) nearer the wall's top corner by them, (5, 5, 5), than its foot (5, 1, 5);
                    // box() sets its nodes x, then y, then z
                    check(helper, !nodes[7].switched() && nodes[7].heldOff(), "the corner of that wall nearest the player's eyes switched off, held");
                    check(helper, nodes[5].switched() && nodes[3].switched(), "and no other");
                    check(helper, helper.getBlockState(new BlockPos(5, 3, 3)).isAir(), "and the wall clicked falls");
                })
                .thenSucceed();
    }

    /**
     * No tool mines a node or the plasma, no Wither or dragon breaks either, no piston pushes either, a blast beside the
     * wall leaves it; the Wrench's Recover mode takes a node up, its charge in its item, and the face falls.
     */
    static void unbreakable(GameTestHelper helper) {
        BulkheadNodeBlockEntity owner = node(helper, new BlockPos(1, 1, 2), true, true);
        node(helper, new BlockPos(5, 1, 2), true, true);
        node(helper, new BlockPos(1, 5, 2), true, true);
        node(helper, new BlockPos(5, 5, 2), true, true);
        ServerLevel level = helper.getLevel();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, plasma(helper, 3, 3, 2), "the face rises"))
                .thenExecute(() -> {
                    for (BlockPos pos : List.of(new BlockPos(1, 1, 2), new BlockPos(3, 3, 2))) {
                        BlockState state = helper.getBlockState(pos);
                        check(helper, state.getDestroySpeed(level, helper.absolutePos(pos)) < 0, "nothing mines " + state);
                        check(helper, !WitherBoss.canDestroy(state) && state.is(BlockTags.DRAGON_IMMUNE), "no Wither or dragon breaks " + state);
                        check(helper, state.getPistonPushReaction() == PushReaction.IMMOVEABLE, "nothing pushes " + state);
                    }
                    Vec3 blast = helper.absoluteVec(new Vec3(3.5, 3.5, 3.5));
                    level.explode(null, blast.x, blast.y, blast.z, 6.0F, Level.ExplosionInteraction.TNT);
                })
                .thenExecuteAfter(2, () -> check(helper, plasma(helper, 3, 3, 2) && plasma(helper, 3, 4, 2)
                        && helper.getBlockState(new BlockPos(1, 1, 2)).is(TecBlocks.BULKHEAD_NODE.get()), "a blast beside it leaves the wall"))
                .thenExecute(() -> {
                    ServerPlayer player = TecGameTests.serverPlayer(helper);
                    player.setGameMode(GameType.SURVIVAL);
                    ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
                    dev.nookworks.item.WrenchItem.setMode(wrench, dev.nookworks.item.WrenchMode.RECOVER);
                    player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
                    BlockPos at = helper.absolutePos(new BlockPos(5, 5, 2));
                    wrench.getItem().onItemUseFirst(wrench, new UseOnContext(player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false)));
                    check(helper, helper.getBlockState(new BlockPos(5, 5, 2)).isAir(), "the Wrench takes the node up");
                    int held = 0;
                    for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                        ItemStack stack = player.getInventory().getItem(slot);
                        if (stack.is(TecBlocks.BULKHEAD_NODE.get().asItem())) {
                            held = stack.getOrDefault(ModDataComponents.HELD_ENERGY.get(), 0);
                        }
                    }
                    check(helper, held == BulkheadNodeBlockEntity.CAPACITY, "its charge is kept in its item: " + held);
                })
                .thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(3, 3, 2)).isAir() && owner.raised().isEmpty(),
                        "and the face falls"))
                .thenSucceed();
    }

    /**
     * A Wither in a sealed box one block wide, its walls inside the reach of its breaking: hurt, it breaks what is round
     * it, and none of the box goes.
     */
    static void wither(GameTestHelper helper) {
        box(helper, new BlockPos(2, 1, 2), new BlockPos(4, 6, 4));
        WitherBoss[] wither = new WitherBoss[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, plasma(helper, 2, 3, 3) && plasma(helper, 3, 1, 3) && plasma(helper, 3, 6, 3), "the box is sealed"))
                .thenExecute(() -> {
                    wither[0] = helper.spawn(EntityTypes.WITHER, new Vec3(3.5, 2, 3.5));
                    wither[0].setInvulnerableTicks(0);
                    wither[0].hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
                })
                .thenExecuteAfter(30, () -> {
                    for (int y = 2; y <= 5; y++) {
                        check(helper, plasma(helper, 2, y, 3) && plasma(helper, 4, y, 3) && plasma(helper, 3, y, 2) && plasma(helper, 3, y, 4),
                                "the walls stand round the Wither at y " + y);
                        check(helper, plasma(helper, 2, y, 2) && plasma(helper, 4, y, 4), "and the edges at y " + y);
                    }
                    check(helper, plasma(helper, 3, 1, 3), "and the floor");
                    // inside the membranes through the nodes' middles: x and z from 2.5 to 4.5, y from 1.5
                    Vec3 lo = helper.absoluteVec(new Vec3(2.5, 1.5, 2.5));
                    Vec3 hi = helper.absoluteVec(new Vec3(4.5, 6.5, 4.5));
                    net.minecraft.world.phys.AABB body = wither[0].getBoundingBox();
                    check(helper, wither[0].isAlive() && body.minX >= lo.x && body.maxX <= hi.x && body.minZ >= lo.z && body.maxZ <= hi.z
                            && body.minY >= lo.y, "the Wither is still shut in: " + body);
                    wither[0].discard();
                })
                .thenSucceed();
    }

    /**
     * A Wither hurt while it presses against the wall breaks what is round it (vanilla: its block and a block each way
     * beside it, up three): with the membrane through the cells' middles its block is the wall's own cell there, so a
     * block each way beside it is the cell beyond the wall - which it must not reach (2026-12-11, checking that the
     * barrier holds a Wither: planks set against the outside of a wall went). What is on its own side it still breaks.
     */
    static void witherAgainstTheWall(GameTestHelper helper) {
        box(helper, new BlockPos(2, 1, 2), new BlockPos(5, 6, 5));
        BlockPos inside = new BlockPos(3, 5, 4);
        // the wall's inner face at x 2.53125 (its membrane from 7.5 to 8.5 pixels); the Wither 0.9 wide, pressed to it
        Vec3 against = new Vec3(2.53125 + 0.45 + 0.004, 2.0, 3.5);
        WitherBoss[] wither = new WitherBoss[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, plasma(helper, 2, 3, 3) && plasma(helper, 3, 1, 3), "the box is sealed"))
                .thenExecute(() -> {
                    for (int y = 2; y <= 5; y++) {
                        helper.setBlock(new BlockPos(1, y, 3), Blocks.OAK_PLANKS);
                        helper.setBlock(new BlockPos(1, y, 4), Blocks.OAK_PLANKS);
                    }
                    helper.setBlock(inside, Blocks.COBBLESTONE);
                    wither[0] = helper.spawn(EntityTypes.WITHER, against);
                    wither[0].setInvulnerableTicks(0);
                    helper.onEachTick(() -> {
                        if (wither[0].isAlive()) {
                            Vec3 at = helper.absoluteVec(against);
                            wither[0].setPos(at.x, at.y, at.z);
                            wither[0].setDeltaMovement(Vec3.ZERO);
                        }
                    });
                    check(helper, wither[0].getBlockX() == helper.absolutePos(new BlockPos(2, 0, 0)).getX(),
                            "the Wither stands in the wall's cell: " + wither[0].position());
                    wither[0].hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
                })
                .thenExecuteAfter(30, () -> {
                    check(helper, helper.getBlockState(inside).isAir(), "it breaks what is on its own side");
                    for (int y = 2; y <= 5; y++) {
                        check(helper, helper.getBlockState(new BlockPos(1, y, 3)).is(Blocks.OAK_PLANKS)
                                && helper.getBlockState(new BlockPos(1, y, 4)).is(Blocks.OAK_PLANKS), "the planks beyond the wall stand at y " + y);
                        check(helper, plasma(helper, 2, y, 3), "and the wall at y " + y);
                    }
                    wither[0].discard();
                })
                .thenSucceed();
    }

    /**
     * A Wither's side heads stand 1.3 blocks out from its middle: pressed against the wall, one stands beyond it, and the
     * skulls it looses there are stopped by the wall (2026-12-11: they had flown free outside, the blue ones breaking what
     * stood against the wall and cratering the ground). One loosed on its own side flies.
     */
    static void skullBeyond(GameTestHelper helper) {
        box(helper, new BlockPos(2, 1, 2), new BlockPos(5, 6, 5));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, plasma(helper, 2, 3, 3), "the box is sealed"))
                .thenExecute(() -> {
                    WitherBoss wither = helper.spawn(EntityTypes.WITHER, new Vec3(2.99, 2.0, 3.5));
                    wither.setNoAi(true);
                    net.minecraft.server.level.ServerLevel level = helper.getLevel();
                    var out = new net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull(level, wither, new Vec3(-1, 0, 0));
                    out.setDangerous(true);
                    Vec3 beyond = helper.absoluteVec(new Vec3(1.69, 3.5, 3.5)); // a side head's place, 1.3 west of its middle
                    out.setPos(beyond.x, beyond.y, beyond.z);
                    check(helper, !level.addFreshEntity(out), "a skull loosed beyond the wall is not let into the world");
                    var in = new net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull(level, wither, new Vec3(1, 0, 0));
                    Vec3 within = helper.absoluteVec(new Vec3(4.29, 3.5, 3.5));
                    in.setPos(within.x, within.y, within.z);
                    check(helper, level.addFreshEntity(in), "one loosed on its own side flies");
                    in.discard();
                    wither.discard();
                })
                .thenSucceed();
    }

    /**
     * A face up against the top of the world - its lower corners sixteen blocks under it, so a search upward from them
     * runs past the top: its upper corner over its owner taken away, the face comes down (it stood for good, the search
     * finding the world's top "not loaded").
     */
    static void worldTop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int top = level.getMaxY();
        BlockPos base = helper.absolutePos(new BlockPos(1, 0, 2));
        BlockPos owner = new BlockPos(base.getX(), top - 10, base.getZ());
        List<BlockPos> corners = List.of(owner, owner.east(4), owner.above(6), owner.east(4).above(6));
        TecGameTests.afterTest(helper, () -> {
            for (BlockPos corner : corners) {
                level.setBlock(corner, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
            }
            for (int x = 0; x <= 4; x++) {
                for (int y = 0; y <= 6; y++) {
                    level.setBlock(owner.offset(x, y, 0), Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
                }
            }
        });
        for (BlockPos corner : corners) {
            level.setBlock(corner, TecBlocks.BULKHEAD_NODE.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
            BulkheadNodeBlockEntity node = (BulkheadNodeBlockEntity) level.getBlockEntity(corner);
            node.energy().set(BulkheadNodeBlockEntity.CAPACITY);
            node.setSwitched(level, true, null);
        }
        BlockPos middle = owner.offset(2, 3, 0);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, level.getBlockState(middle).is(TecBlocks.PLASMA_BULKHEAD.get()), "the face rises at the top"))
                .thenExecute(() -> level.setBlock(owner.above(6), Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL))
                .thenWaitUntil(() -> check(helper, level.getBlockState(middle).isAir() && level.getBlockState(owner.offset(0, 3, 0)).isAir(),
                        "its corner over its owner gone, it comes down"))
                .thenSucceed();
    }

    /**
     * A piston drawing back clears the block at its head, whatever it is (how bedrock is broken): not a node, nor a cell
     * of its wall.
     */
    static void piston(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (BlockState head : List.of(TecBlocks.BULKHEAD_NODE.get().defaultBlockState(), TecBlocks.PLASMA_BULKHEAD.get().defaultBlockState())) {
            BlockPos pistonPos = new BlockPos(1, 1, head.is(TecBlocks.BULKHEAD_NODE.get()) ? 1 : 3);
            helper.setBlock(pistonPos.east(), head);
            BlockState piston = Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, Direction.EAST)
                    .setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED, true);
            helper.setBlock(pistonPos, piston);
            piston.triggerEvent(level, helper.absolutePos(pistonPos), 1, Direction.EAST.get3DDataValue());
            check(helper, helper.getBlockState(pistonPos.east()).is(head.getBlock()), "a piston drawing back leaves " + head + ": " + helper.getBlockState(pistonPos.east()));
        }
        helper.succeed();
    }

    /** A node whose saved faces reach past sixteen blocks (an item's data, say) loads with none, so it lowers nothing far off. */
    static void badSave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        BulkheadNodeBlockEntity node = node(helper, pos, true, false);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putIntArray("raised_faces", new int[] {1, 1_000_000, 1_000_000, 1, 1, 1, 1, 17, 2});
        node.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,
                helper.getLevel().registryAccess(), tag));
        check(helper, node.raised().isEmpty(), "no face out of reach, none with no cell, none past sixteen: " + node.raised());
        check(helper, TecBlocks.BULKHEAD_NODE.get().defaultBlockState().hasBlockEntity()
                && dev.nooktech.registry.TecBlockEntities.BULKHEAD_NODE.get().onlyOpCanSetNbt(), "and an item's data sets it for operators only");
        helper.succeed();
    }

    /**
     * The wall answers a click only with both hands empty - a torch in the off hand is set on it; and a cell of plasma no
     * face stands over (left behind) goes at a click at once.
     */
    static void hands(GameTestHelper helper) {
        BlockPos cell = new BlockPos(2, 2, 2);
        helper.setBlock(cell, TecBlocks.PLASMA_BULKHEAD.get());
        BlockState wall = helper.getBlockState(cell);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(cell);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(net.minecraft.world.item.Items.TORCH));
        check(helper, wall.useItemOn(ItemStack.EMPTY, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit)
                == net.minecraft.world.InteractionResult.PASS, "a torch in the off hand: the wall does not answer");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        check(helper, wall.useItemOn(ItemStack.EMPTY, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit)
                == net.minecraft.world.InteractionResult.TRY_WITH_EMPTY_HAND, "both hands empty: it does");
        wall.useWithoutItem(helper.getLevel(), player, hit);
        check(helper, helper.getBlockState(cell).isAir(), "a cell no face stands over goes at the click");
        helper.succeed();
    }

    /**
     * A floor rising at a chicken's middle, the chicken standing on the ground under it: lifted onto the membrane, not sunk
     * into the ground below (where it would suffocate) - the side its middle is on has no room.
     */
    static void floorLifts(GameTestHelper helper) {
        var chicken = helper.spawn(EntityTypes.CHICKEN, new Vec3(3.5, 1, 3.5));
        chicken.setNoAi(true);
        node(helper, new BlockPos(1, 1, 1), true, true);
        node(helper, new BlockPos(5, 1, 1), true, true);
        node(helper, new BlockPos(1, 1, 5), true, true);
        node(helper, new BlockPos(5, 1, 5), true, true);
        double plane = helper.absolutePos(new BlockPos(0, 1, 0)).getY();
        helper.succeedWhen(() -> {
            check(helper, plasma(helper, 3, 1, 3), "the floor rises");
            check(helper, chicken.isAlive() && chicken.getBoundingBox().minY >= plane + dev.nooktech.bulkhead.PlasmaBulkheadBlock.TO,
                    "the chicken stands on the membrane: " + chicken.getBoundingBox());
            check(helper, !chicken.isInWall(), "and in no block");
        });
    }

    /**
     * A click on a node's fins - the wall's quarter in its block - is one on the wall: with a torch in either hand the item's
     * (the wall to build against, not the corner switched off), with both hands empty the node's; on its body anything in
     * hand switches it, as a lever.
     */
    static void finClick(GameTestHelper helper) {
        BulkheadNodeBlockEntity corner = node(helper, new BlockPos(1, 1, 2), true, true);
        node(helper, new BlockPos(5, 1, 2), true, true);
        node(helper, new BlockPos(1, 5, 2), true, true);
        node(helper, new BlockPos(5, 5, 2), true, true);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 2));
        BlockHitResult fin = new BlockHitResult(Vec3.atLowerCornerOf(at).add(0.8, 0.8, 0.47), Direction.NORTH, at, false);
        BlockHitResult body = new BlockHitResult(Vec3.atCenterOf(at).add(0, 0, -0.1875), Direction.NORTH, at, false);
        ItemStack torch = new ItemStack(net.minecraft.world.item.Items.TORCH);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, plasma(helper, 3, 3, 2), "the face rises"))
                .thenExecute(() -> {
                    BlockState state = helper.getBlockState(new BlockPos(1, 1, 2));
                    check(helper, dev.nooktech.bulkhead.BulkheadNodeBlock.onFin(at, fin) && !dev.nooktech.bulkhead.BulkheadNodeBlock.onFin(at, body),
                            "the fin and the body told apart");
                    player.setItemInHand(InteractionHand.OFF_HAND, torch.copy());
                    check(helper, state.useItemOn(ItemStack.EMPTY, helper.getLevel(), player, InteractionHand.MAIN_HAND, fin)
                            == net.minecraft.world.InteractionResult.PASS, "a torch in the off hand on the fin: the item's");
                    player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.MAIN_HAND, torch.copy());
                    check(helper, state.useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND, fin)
                            == net.minecraft.world.InteractionResult.PASS, "a torch in the main hand on the fin: the item's");
                    check(helper, state.useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND, body)
                            == net.minecraft.world.InteractionResult.TRY_WITH_EMPTY_HAND, "a torch on the body: the node's, as a lever");
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    check(helper, state.useItemOn(ItemStack.EMPTY, helper.getLevel(), player, InteractionHand.MAIN_HAND, fin)
                            == net.minecraft.world.InteractionResult.TRY_WITH_EMPTY_HAND, "both hands empty on the fin: the node's");
                    check(helper, corner.switched() && plasma(helper, 3, 3, 2), "the face still stands");
                })
                .thenSucceed();
    }

    /**
     * A node takes RATE a tick in all, however many give: two givers in one tick share it, what a rolled-back giving took
     * is free again, and the next tick it takes its rate again.
     */
    static void rateATick(GameTestHelper helper) {
        BulkheadNodeBlockEntity node = node(helper, new BlockPos(2, 1, 2), false, false);
        try (Transaction tx = Transaction.openRoot()) {
            check(helper, node.energy().insert(BulkheadNodeBlockEntity.RATE, tx) == BulkheadNodeBlockEntity.RATE, "a giving asked about takes its rate");
        }
        int first;
        int second;
        try (Transaction tx = Transaction.openRoot()) {
            first = node.energy().insert(1_500, tx);
            tx.commit();
        }
        try (Transaction tx = Transaction.openRoot()) {
            second = node.energy().insert(1_500, tx);
            tx.commit();
        }
        check(helper, first == 1_500 && second == BulkheadNodeBlockEntity.RATE - 1_500, "two givers share its rate: " + first + ", " + second);
        helper.runAfterDelay(2, () -> {
            int next;
            try (Transaction tx = Transaction.openRoot()) {
                next = node.energy().insert(5_000, tx);
                tx.commit();
            }
            check(helper, next == BulkheadNodeBlockEntity.RATE, "its rate again a tick on: " + next);
            helper.succeed();
        });
    }

    /**
     * A signal's change still waiting out its gap when the chunk is saved and loaded is kept: the lever off, the node goes
     * off once loaded, not left on with the lever off.
     */
    static void redstoneSaved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        BulkheadNodeBlockEntity[] now = {node(helper, pos, true, false)};
        BlockPos lever = new BlockPos(3, 1, 2);
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(lever, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> check(helper, now[0].switched(), "the signal coming on switches it on"))
                .thenExecute(() -> {
                    helper.setBlock(lever, Blocks.AIR); // within its gap: the change waits
                    now[0] = SaveTests.reload(helper, pos, BulkheadNodeBlockEntity.class);
                })
                .thenWaitUntil(() -> check(helper, !now[0].switched(), "loaded again, the waiting change switches it off"))
                .thenSucceed();
    }

    /**
     * A client shows ripples up to PANEL_BUDGET panels at once (a Wither's skulls on its cage): one past it is not shown,
     * room comes back as they run out, one larger than the budget shows alone, and the clock run back forgets them.
     */
    static void rippleBudget(GameTestHelper helper) {
        var showing = new dev.nooktech.bulkhead.BulkheadRipple.Showing();
        int budget = dev.nooktech.bulkhead.BulkheadRipple.PANEL_BUDGET;
        check(helper, showing.take(100, budget - 100, 30), "the first shows");
        check(helper, !showing.take(105, 200, 30), "one past the budget does not");
        check(helper, showing.take(105, 100, 30), "one within it does");
        check(helper, showing.take(131, 300, 30), "the first run out, there is room again");
        check(helper, !showing.take(132, 1, 30), "and then none");
        check(helper, new dev.nooktech.bulkhead.BulkheadRipple.Showing().take(0, budget * 2, 30), "one larger than the budget shows alone");
        check(helper, showing.take(10, budget, 30), "the clock run back (another world): the old ones forgotten");
        helper.succeed();
    }

    /** Saved and loaded, a node keeps its charge, its switch and the faces it raised. */
    static void saved(GameTestHelper helper) {
        BulkheadNodeBlockEntity owner = node(helper, new BlockPos(1, 1, 2), true, true);
        node(helper, new BlockPos(5, 1, 2), true, true);
        node(helper, new BlockPos(1, 5, 2), true, true);
        node(helper, new BlockPos(5, 5, 2), true, true);
        helper.succeedWhen(() -> {
            check(helper, owner.raised().size() == 1, "the face is raised");
            BulkheadFace face = owner.raised().getFirst();
            BulkheadNodeBlockEntity loaded = SaveTests.reload(helper, new BlockPos(1, 1, 2), BulkheadNodeBlockEntity.class);
            check(helper, loaded.charged() && loaded.switched(), "its charge and switch kept");
            check(helper, loaded.raised().equals(List.of(face)), "and its face: " + loaded.raised());
        });
    }
}

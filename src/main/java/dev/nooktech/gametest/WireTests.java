package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.NookTech;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecText;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nooktech.wire.UtilityPoleBlock;
import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nooktech.wire.WireCoilItem;
import dev.nooktech.wire.WireCutting;
import dev.nooktech.wire.WireSpans;
import dev.nookworks.block.PipeSides;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Utility Poles as a line: its whole rate carried however long it is, power taken in at a pole's sides or foot and given
 * out under its poles (never back down the foot it came up), a cable under a pole joined to it, wires taken up a stack,
 * the Wire Coil's rules and cost, a started wire let go, shears cutting a wire, a wire left dangling untied, claims, and
 * a pole standing in water, the wire strung earning its advancement, and a pole broken giving back its wires' coils -
 * once, its far end read even out of the loaded world; a wire raised past its reach let go, and one started at a pole
 * since stacked on tied from the stack's top. And the quest book's judges of a line: a pole of three wires, a pole
 * feeding what stands beside its foot, a battery's push carried on, a line of sixteen poles.
 */
final class WireTests {
    static void register() {
        test("a_long_pole_line_carries_its_whole_rate", 200, WireTests::longLine);
        test("a_pole_takes_power_in_at_its_foot", 120, WireTests::foot);
        test("a_cable_under_a_pole_joins_it_and_is_fed", 120, WireTests::cableUnder);
        test("a_pole_feeds_what_stands_beside_its_foot", 120, WireTests::beside);
        test("a_pole_set_on_the_ground_stands_three_high_and_comes_down_whole", 60, WireTests::tall);
        test("power_up_a_pole_does_not_go_back_down_it", 120, WireTests::notBack);
        test("a_pole_set_on_a_wired_pole_takes_its_wires_up", 60, WireTests::stacking);
        test("a_pole_used_on_a_poles_side_raises_it", 60, WireTests::raisedFromItsSide);
        test("a_wire_coil_ties_by_its_rules", 60, WireTests::tying);
        test("a_started_wire_is_let_go_away_from_its_pole", 60, WireTests::lapse);
        test("shears_cut_the_wire_looked_at", 60, WireTests::shears);
        test("a_wire_struck_comes_down_with_no_shears_its_coils_all_back", 60, WireTests::struck);
        test("a_wire_left_dangling_is_untied", 100, WireTests::dangling);
        test("poles_ask_claims", 60, WireTests::claims);
        test("a_pole_stands_in_water", 60, WireTests::water);
        test("a_wire_strung_earns_power_lines", 40, WireTests::earns);
        test("a_pole_broken_gives_back_its_wires_coils", WireTests::broken);
        test("a_pole_takes_four_wires_and_no_more", WireTests::four);
        test("a_wire_raised_past_its_reach_is_let_go", 60, WireTests::raisedPastReach);
        test("a_wire_is_tied_from_the_top_of_its_first_poles_stack", 60, WireTests::startStacked);
        test("a_wire_cut_with_its_far_end_unloaded_gives_its_coils_back_once", 200, WireTests::paidOnce);
        test("a_three_high_pole_reads_as_one_pole", 60, WireTests::readsAsOne);
        test("a_pole_fitting_its_feeds_loads_no_chunk", WireTests::feedsLoadNoChunk);
        test("a_pole_draws_a_cable_beside_it_on_into_itself", WireTests::cableDrawn);
        test("a_pole_stacked_on_one_taken_away_comes_down", 60, WireTests::stackedFalls);
        test("a_cable_beside_one_pole_feeds_the_cable_beside_another", 120, WireTests::cableToCable);
        test("power_a_cable_brought_into_a_pole_does_not_go_back_into_it", 160, WireTests::notBackIntoCable);
        test("a_batterys_push_through_a_cable_beside_a_pole_goes_along_the_line", 120, WireTests::batteryThroughCable);
        test("two_pole_lines_on_one_cable_network_make_and_lose_no_power", 140, WireTests::twoLinesConserve);
        test("a_pole_of_an_old_world_keeps_its_feeds", WireTests::oldFeeds);
        test("a_pole_stacked_on_one_broken_in_creative_gives_no_pole_back", 60, WireTests::stackedFreeInCreative);
        test("a_pole_tied_its_third_wire_earns_the_quest_books_hub", 40, WireTests::hub);
        // alone: it checks a line of fifteen earns its player near nothing, which a line of sixteen beside it would
        TecGameTests.testAlone("a_line_of_sixteen_poles_giving_power_earns_the_quest_books_judge", 200, WireTests::bigLine);
    }

    /**
     * A pole fitting its feeds reads only chunks already loaded: one at a chunk's east edge, the chunk past it not
     * loaded, keeps that side's feed as drawn and leaves that chunk unloaded (read through a block lookup, it was loaded,
     * and a pole at its own edge loaded the next, along a line). Set up far off, where no other test loads chunks: the
     * pole's chunk loaded for the test (which loads no chunk beside it), its east edge's neighbour not.
     */
    static void feedsLoadNoChunk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int column = SectionPos.blockToSectionCoord(origin.getX() + 4_000);
        BlockPos at = new BlockPos(SectionPos.sectionToBlockCoord(column) + 15, origin.getY() + 3, origin.getZ() + 3);
        BlockPos past = at.east();
        level.getChunk(column, SectionPos.blockToSectionCoord(at.getZ()));
        check(helper, MachineIO.loadedChunk(level, at) != null && MachineIO.loadedChunk(level, past) == null,
                "the pole's chunk is loaded, the one east of it not");
        BlockState fitted = UtilityPoleBlock.withFeeds(level, at, TecBlocks.UTILITY_POLE.get().defaultBlockState());
        check(helper, MachineIO.loadedChunk(level, past) == null, "fitting its feeds loads no chunk beside it");
        for (Direction side : Direction.Plane.HORIZONTAL) {
            check(helper, fitted.getValue(UtilityPoleBlock.feed(side)) == UtilityPoleBlock.Feed.NONE, "no feed drawn " + side + ": " + fitted);
        }
        helper.succeed();
    }

    /**
     * Jade reads a pole set down three high as one pole, whichever of its blocks it is pointed at: alone, no line (it read
     * "a line of 3 poles" by itself, and "Wires 0/4" at eye level); wired to a second pole - a Creative Generator beside
     * that one's foot, a battery beside this one's - its middle reads the wire tied at its top, a line of two poles, and
     * what its foot gives out, as its foot and top read.
     */
    static void readsAsOne(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        BlockPos near = new BlockPos(1, 1, 1);
        BlockPos far = new BlockPos(5, 1, 5);
        helper.setBlock(near, Blocks.STONE);
        helper.setBlock(far, Blocks.STONE);
        setPole(helper, player, near);
        setPole(helper, player, far);
        BlockPos foot = near.above();
        List<BlockPos> column = List.of(foot, foot.above(), foot.above(2));
        helper.runAfterDelay(3, () -> {
            for (BlockPos pos : column) {
                List<String> said = keys(helper.getBlockEntity(pos, UtilityPoleBlockEntity.class));
                check(helper, !said.contains("gui.nooktech.utility_pole.line") && !said.contains("gui.nooktech.utility_pole.line_carrying"),
                        "a lone pole three high is no line, at " + pos + ": " + said);
            }
            wire(helper, foot.above(2), far.above(3));
            battery(helper, foot.east());
            helper.setBlock(far.above().east(), ModBlocks.CREATIVE_GENERATOR.get());
            helper.runAfterDelay(10, () -> {
                UtilityPoleBlockEntity footPole = helper.getBlockEntity(foot, UtilityPoleBlockEntity.class);
                List<Object[]> middle = lines(helper.getBlockEntity(foot.above(), UtilityPoleBlockEntity.class));
                check(helper, footPole.lastOut() > 0, "the foot feeds the battery beside it: " + footPole.lastOut());
                check(helper, args(middle, "gui.nooktech.utility_pole.wires")[0].equals(1), "its middle reads the wire at its top");
                Object[] line = args(middle, "gui.nooktech.utility_pole.line_carrying");
                check(helper, line != null && line[0] instanceof net.minecraft.network.chat.Component poles && poles.getString().equals("2"), "a line of two poles, carrying: " + (line == null ? null : List.of(line)));
                check(helper, args(middle, "gui.nooktech.utility_pole.giving")[0].equals(TecText.number(footPole.lastOut())),
                        "and what its foot gives out: " + footPole.lastOut());
                String read = said(middle);
                for (BlockPos pos : column) {
                    String there = said(lines(helper.getBlockEntity(pos, UtilityPoleBlockEntity.class)));
                    check(helper, there.equals(read), "every block of it reads the same: " + there + " / " + read);
                }
                helper.succeed();
            });
        });
    }

    /** The lines Jade shows of {@code pole}: each line's key, then its arguments. */
    private static List<Object[]> lines(UtilityPoleBlockEntity pole) {
        List<Object[]> lines = new ArrayList<>();
        pole.readout((Component line) -> {
            TranslatableContents t = (TranslatableContents) line.getContents();
            Object[] keyed = new Object[t.getArgs().length + 1];
            keyed[0] = t.getKey();
            System.arraycopy(t.getArgs(), 0, keyed, 1, t.getArgs().length);
            lines.add(keyed);
        });
        return lines;
    }

    /** The arguments of the line with {@code key}, or null for none. */
    private static Object @Nullable [] args(List<Object[]> lines, String key) {
        for (Object[] line : lines) {
            if (line[0].equals(key)) {
                return java.util.Arrays.copyOfRange(line, 1, line.length);
            }
        }
        return null;
    }

    private static String said(List<Object[]> lines) {
        return lines.stream().map(java.util.Arrays::toString).toList().toString();
    }

    /**
     * A pole set on a wired one takes up only what still reaches from its crossarm: a span strung near its full length and
     * raised a block at its high end goes past a wire's reach, and is let go at both ends, its coils dropped there - kept,
     * the loader let go of it (a client at once, the server on the next load) and its coils with it - while a short wire
     * beside it is taken up, its far pole told, and kept when the pole is loaded again. Strung up over the arena.
     */
    static void raisedPastReach(GameTestHelper helper) {
        BlockPos low = new BlockPos(0, 1, 0);
        BlockPos high = new BlockPos(6, 23, 6); // 6, 22 and 6 blocks off: 556, within a wire's reach squared (600.25)
        BlockPos near = new BlockPos(6, 23, 0);
        BlockPos top = high.above(); // 601: past it
        TecGameTests.afterTest(helper, () -> {
            for (BlockPos pos : List.of(high, near, top)) {
                helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
            }
        });
        pole(helper, low);
        pole(helper, high);
        pole(helper, near);
        wire(helper, low, high);
        wire(helper, high, near);
        check(helper, !helper.absolutePos(low).closerThan(helper.absolutePos(top), UtilityPoleBlockEntity.REACH + 0.5),
                "a pole on the high end is past a wire's reach of the low one");
        pole(helper, top);
        place(helper, high, helper.getBlockState(high));
        helper.runAfterDelay(2, () -> {
            UtilityPoleBlockEntity lowPole = helper.getBlockEntity(low, UtilityPoleBlockEntity.class);
            UtilityPoleBlockEntity lower = helper.getBlockEntity(high, UtilityPoleBlockEntity.class);
            UtilityPoleBlockEntity upper = helper.getBlockEntity(top, UtilityPoleBlockEntity.class);
            UtilityPoleBlockEntity nearPole = helper.getBlockEntity(near, UtilityPoleBlockEntity.class);
            check(helper, lowPole.wires().isEmpty(), "the long wire is let go at its low end: " + lowPole.wires());
            check(helper, lower.wires().isEmpty() && upper.wires().equals(List.of(helper.absolutePos(near))),
                    "the short one alone is taken up: " + lower.wires() + " / " + upper.wires());
            check(helper, nearPole.wires().equals(List.of(helper.absolutePos(top))), "its far pole names the top: " + nearPole.wires());
            int coils = coilsAround(helper.getLevel(), helper.absolutePos(top));
            int took = WireSpans.coilsFor(helper.absolutePos(low), helper.absolutePos(high));
            check(helper, coils == took, "the long wire's " + took + " coils are dropped: " + coils);
            UtilityPoleBlockEntity loaded = SaveTests.reload(helper, top, UtilityPoleBlockEntity.class);
            check(helper, loaded.wires().equals(List.of(helper.absolutePos(near))), "and what was taken up is kept, loaded again: " + loaded.wires());
            helper.succeed();
        });
    }

    /**
     * A wire started at a pole that has since been stacked on is tied from the top of that stack, its crossarm, not from
     * the bare timber under it; used on that stack's top, the started wire is let go (its first pole again), not tied
     * straight up the stack for a coil; and no wire is tied up a column.
     */
    static void startStacked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(5, 1, 1);
        BlockPos c = new BlockPos(1, 1, 5);
        pole(helper, a);
        pole(helper, b);
        pole(helper, c);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        ItemStack coils = new ItemStack(TecItems.WIRE_COIL.get(), 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, coils);

        check(helper, WireCoilItem.use(level, player, coils, helper.absolutePos(a)).equals("message.nooktech.wire.started"), "started at A");
        BlockPos onA = a.above();
        pole(helper, onA);
        place(helper, a, helper.getBlockState(a));
        check(helper, WireCoilItem.use(level, player, coils, helper.absolutePos(b)).equals("message.nooktech.wire.tied"), "tied off at B");
        UtilityPoleBlockEntity under = helper.getBlockEntity(a, UtilityPoleBlockEntity.class);
        UtilityPoleBlockEntity over = helper.getBlockEntity(onA, UtilityPoleBlockEntity.class);
        check(helper, under.wires().isEmpty() && over.wires().equals(List.of(helper.absolutePos(b))),
                "tied at the top of A's stack, not the timber under it: " + under.wires() + " / " + over.wires());
        check(helper, helper.getBlockEntity(b, UtilityPoleBlockEntity.class).wires().equals(List.of(helper.absolutePos(onA))), "B names the top");
        check(helper, coils.getCount() == 3, "one coil spent: " + coils.getCount());

        check(helper, WireCoilItem.use(level, player, coils, helper.absolutePos(c)).equals("message.nooktech.wire.started"), "started at C");
        BlockPos onC = c.above();
        pole(helper, onC);
        place(helper, c, helper.getBlockState(c));
        check(helper, WireCoilItem.use(level, player, coils, helper.absolutePos(onC)).equals("message.nooktech.wire.dropped")
                && !coils.has(TecComponents.WIRE_START.get()), "used on C's own stack, the started wire is let go");
        UtilityPoleBlockEntity bottom = helper.getBlockEntity(c, UtilityPoleBlockEntity.class);
        UtilityPoleBlockEntity stacked = helper.getBlockEntity(onC, UtilityPoleBlockEntity.class);
        check(helper, bottom.wires().isEmpty() && stacked.wires().isEmpty() && coils.getCount() == 3,
                "no wire up the stack, no coil spent: " + bottom.wires() + " / " + stacked.wires() + ", " + coils.getCount());
        check(helper, bottom.connect(stacked) == UtilityPoleBlockEntity.Tie.SAME_COLUMN, "no wire is tied up a column");
        helper.succeed();
    }

    /**
     * A wire whose far end is out of the loaded world when its pole is broken (a block breaker beside a chunk loader) is
     * cut at both ends at once, the far pole read where it stands, its chunk loaded for it, and its coils given back that
     * once: given back with the far end left listing it, they were given again when that end was broken in its turn. Set
     * up well clear of every test's arena, the near pole's chunk held loaded by the test's own ticket (no wider than that
     * chunk), the far pole in the chunk beyond, loaded a moment to set it down and then let unload. It stood two chunks past
     * the batch's last forced chunk (PLAN.md's 0.3.0 list had it flaky): its far chunk unloaded only if no other test of the
     * batch held chunks there (a Chunk Loader with its gear, a Quarry), and its near one came only as the batch's chunks
     * were made.
     */
    static void paidOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int y = origin.getY() + 3;
        int z = origin.getZ() + 3;
        int edge = Integer.MIN_VALUE;
        for (long forced : level.getForceLoadedChunks()) {
            edge = Math.max(edge, ChunkPos.getX(forced));
        }
        check(helper, edge != Integer.MIN_VALUE, "the arena's chunks are forced");
        // past every arena of the batch by more than any loader of theirs reaches (a Chunk Loader's map, a Quarry's), the
        // near pole's chunk held by a forced ticket of the test's own, of no radius: loaded whole itself, the chunks round
        // it not
        ChunkPos held = new ChunkPos(edge + 24, SectionPos.blockToSectionCoord(z));
        level.getChunkSource().addTicketWithRadius(TicketType.FORCED, held, 0);
        BlockPos here = new BlockPos(held.getMinBlockX() + 10, y, z);
        BlockPos far = new BlockPos(held.getMinBlockX() + 22, y, z); // twelve blocks on, in the next chunk: two coils
        TecGameTests.afterTest(helper, () -> {
            for (BlockPos pos : List.of(here, far)) {
                if (MachineIO.loadedChunk(level, pos) != null) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
                }
            }
            level.getChunkSource().removeTicketWithRadius(TicketType.FORCED, held, 0);
        });
        int took = WireSpans.coilsFor(here, far);
        helper.startSequence()
                .thenExecute(() -> {
                    // both made and loaded now, the near one then kept by the ticket, the far one let go: fresh chunks, and
                    // the GameTest server, which runs its next tick without a pause between, finishes a chunk's making only
                    // when asked for it so (by the ticket alone the near one was still unmade ten seconds on)
                    level.getChunk(here);
                    level.getChunk(far);
                    check(helper, MachineIO.loadedChunk(level, here) != null, "the near pole's chunk is loaded");
                    BlockState pole = TecBlocks.UTILITY_POLE.get().defaultBlockState();
                    level.setBlock(here, pole, Block.UPDATE_ALL);
                    level.setBlock(far, pole, Block.UPDATE_ALL);
                    check(helper, level.getBlockEntity(here) instanceof UtilityPoleBlockEntity first && level.getBlockEntity(far) instanceof UtilityPoleBlockEntity second
                            && first.connect(second) == UtilityPoleBlockEntity.Tie.TIED, "the two poles are wired");
                })
                .thenWaitUntil(() -> check(helper, MachineIO.loadedChunk(level, far) == null, "the far pole's chunk unloads"))
                .thenExecute(() -> {
                    // its wires let go as breaking it lets them go (UtilityPoleBlock.dropWires), the coils counted, not dropped
                    // out here at the edge of the loaded world
                    int coils = ((UtilityPoleBlockEntity) level.getBlockEntity(here)).disconnectAll(level);
                    check(helper, coils == took, "the near pole broken gives the wire's " + took + " coils back: " + coils);
                    check(helper, MachineIO.loadedChunk(level, far) != null && level.getBlockEntity(far) instanceof UtilityPoleBlockEntity other
                            && other.wires().isEmpty(), "and the far pole, read where it stands, lets go of it");
                    int again = ((UtilityPoleBlockEntity) level.getBlockEntity(far)).disconnectAll(level);
                    check(helper, again == 0, "so the far pole broken in its turn gives none again: " + again);
                })
                .thenSucceed();
    }

    /** The Wire Coils lying round {@code at}, counted and taken away. */
    private static int coilsAround(ServerLevel level, BlockPos at) {
        int count = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3), e -> e.getItem().is(TecItems.WIRE_COIL.get()))) {
            count += item.getItem().getCount();
            item.discard();
        }
        return count;
    }

    /** Power Lines is earned by a wire strung between two poles, not by a coil had or a wire started (TecTriggers.did). */
    static void earns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos b = helper.absolutePos(new BlockPos(5, 2, 1));
        pole(helper, new BlockPos(1, 2, 1));
        pole(helper, new BlockPos(5, 2, 1));
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.snapTo(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        ItemStack coils = new ItemStack(TecItems.WIRE_COIL.get(), 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, coils);
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.WIRE_STRUNG), "coils in hand are no wire strung");
        check(helper, WireCoilItem.use(level, player, coils, a).equals("message.nooktech.wire.started"), "started at the first pole");
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.WIRE_STRUNG), "nor is a wire started");
        check(helper, WireCoilItem.use(level, player, coils, b).equals("message.nooktech.wire.tied"), "tied off at the second");
        check(helper, TecGameTests.earned(helper, player, TecTriggers.WIRE_STRUNG), "a wire strung earns Power Lines");
        helper.succeed();
    }

    /**
     * A pole with three wires earns the quest book's hub to the player who tied the third, whichever end of it that pole
     * is (WireCoilItem#use): two wires tied from the middle pole earn nothing; the third, started at its far end and tied
     * off at the middle, earns it.
     */
    static void hub(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = new BlockPos(3, 2, 3);
        pole(helper, middle);
        List<BlockPos> ends = List.of(new BlockPos(1, 2, 1), new BlockPos(5, 2, 1), new BlockPos(1, 2, 5));
        for (BlockPos end : ends) {
            pole(helper, end);
        }
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.snapTo(Vec3.atCenterOf(helper.absolutePos(new BlockPos(5, 1, 5))));
        ItemStack coils = new ItemStack(TecItems.WIRE_COIL.get(), 8);
        player.setItemInHand(InteractionHand.MAIN_HAND, coils);
        BlockPos at = helper.absolutePos(middle);
        for (int i = 0; i < 2; i++) {
            check(helper, WireCoilItem.use(level, player, coils, at).equals("message.nooktech.wire.started"), "started at the middle pole");
            check(helper, WireCoilItem.use(level, player, coils, helper.absolutePos(ends.get(i))).equals("message.nooktech.wire.tied"),
                    "tied off at " + ends.get(i));
        }
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.POLE_HUB), "a pole of two wires is no hub");
        check(helper, WireCoilItem.use(level, player, coils, helper.absolutePos(ends.get(2))).equals("message.nooktech.wire.started"),
                "the third started at its far end");
        check(helper, WireCoilItem.use(level, player, coils, at).equals("message.nooktech.wire.tied"), "and tied off at the middle pole");
        UtilityPoleBlockEntity hub = helper.getBlockEntity(middle, UtilityPoleBlockEntity.class);
        check(helper, hub.wires().size() == 3, "the middle pole holds three wires: " + hub.wires());
        check(helper, TecGameTests.earned(helper, player, TecTriggers.POLE_HUB), "its third wire earns the quest book's hub");
        helper.succeed();
    }

    /**
     * A line of sixteen poles as they stand, giving power out, earns the quest book's judge to those near any pole of it
     * (PoleNetwork#judge), and one of fifteen nothing: a four by four grid of poles two apart, wired as a snake, a
     * Creative Generator under the first and a battery under the second. Its last pole is tied on once the fifteen have
     * given power out for over a second.
     */
    static void bigLine(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(3, 2, 3));
        List<BlockPos> line = new ArrayList<>();
        for (int row = 0; row < 4; row++) {
            for (int i = 0; i < 4; i++) {
                line.add(new BlockPos(row % 2 == 0 ? 2 * i : 6 - 2 * i, 2, 2 * row));
            }
        }
        for (BlockPos pos : line) {
            pole(helper, pos);
        }
        for (int i = 0; i + 2 < line.size(); i++) {
            wire(helper, line.get(i), line.get(i + 1));
        }
        helper.setBlock(line.get(0).below(), ModBlocks.CREATIVE_GENERATOR.get());
        BatteryBlockEntity battery = battery(helper, line.get(1).below());
        UtilityPoleBlockEntity first = helper.getBlockEntity(line.get(0), UtilityPoleBlockEntity.class);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, battery.lastIn() > 0, "the line gives power out"))
                .thenExecuteAfter(25, () -> {
                    check(helper, first.network(helper.getLevel()).columns() == 15, "fifteen poles: " + first.network(helper.getLevel()).columns());
                    check(helper, !TecGameTests.earned(helper, near, TecTriggers.POLE_NETWORK_BIG), "a line of fifteen poles earns nothing");
                    wire(helper, line.get(14), line.get(15));
                })
                .thenWaitUntil(() -> check(helper, first.network(helper.getLevel()).columns() == 16
                        && TecGameTests.earned(helper, near, TecTriggers.POLE_NETWORK_BIG), "a line of sixteen giving power earns its judge near it"))
                .thenSucceed();
    }

    /**
     * A pole broken gives back the Wire Coils its wires took - a coil for every eight blocks each ran across - and the
     * poles at their far ends let go of it.
     */
    static void broken(GameTestHelper helper) {
        BlockPos a = new BlockPos(0, 2, 0);
        BlockPos far = new BlockPos(6, 2, 6);
        BlockPos near = new BlockPos(6, 2, 0);
        pole(helper, a);
        pole(helper, far);
        pole(helper, near);
        wire(helper, a, far); // eight and a half blocks across: two coils
        wire(helper, a, near); // six: one
        helper.getLevel().destroyBlock(helper.absolutePos(a), false);
        int coils = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2), e -> e.getItem().is(TecItems.WIRE_COIL.get()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        check(helper, coils == 3, "its two wires' three coils should come back: " + coils);
        check(helper, helper.getBlockEntity(far, UtilityPoleBlockEntity.class).wires().isEmpty()
                && helper.getBlockEntity(near, UtilityPoleBlockEntity.class).wires().isEmpty(), "the far poles let go of it");
        helper.succeed();
    }

    /**
     * A pole takes four wires and no more: a fifth is refused at either end, and a coil says so - started at the full
     * pole, or tied off at it.
     */
    static void four(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = new BlockPos(3, 2, 3);
        UtilityPoleBlockEntity full = pole(helper, middle);
        for (BlockPos corner : List.of(new BlockPos(1, 2, 1), new BlockPos(5, 2, 1), new BlockPos(1, 2, 5), new BlockPos(5, 2, 5))) {
            pole(helper, corner);
            wire(helper, middle, corner);
        }
        check(helper, full.wires().size() == UtilityPoleBlockEntity.MOST_WIRES, "four wires tied");
        BlockPos fifth = new BlockPos(3, 2, 0);
        UtilityPoleBlockEntity other = pole(helper, fifth);
        check(helper, full.connect(other) == UtilityPoleBlockEntity.Tie.FULL_HERE && other.connect(full) == UtilityPoleBlockEntity.Tie.FULL_THERE,
                "a fifth is refused, from either end");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack coils = new ItemStack(TecItems.WIRE_COIL.get(), 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, coils);
        check(helper, WireCoilItem.use(level, player, coils, helper.absolutePos(middle)).equals("message.nooktech.wire.full")
                && coils.get(TecComponents.WIRE_START.get()) == null, "no wire is started at a full pole");
        check(helper, WireCoilItem.use(level, player, coils, helper.absolutePos(fifth)).equals("message.nooktech.wire.started"), "started at the fifth");
        check(helper, WireCoilItem.use(level, player, coils, helper.absolutePos(middle)).equals("message.nooktech.wire.full")
                && coils.getCount() == 4 && full.wires().size() == UtilityPoleBlockEntity.MOST_WIRES, "nor tied off at one, no coil spent");
        helper.succeed();
    }

    private static UtilityPoleBlockEntity pole(GameTestHelper helper, BlockPos pos) {
        place(helper, pos, TecBlocks.UTILITY_POLE.get().defaultBlockState());
        return helper.getBlockEntity(pos, UtilityPoleBlockEntity.class);
    }

    private static BatteryBlockEntity battery(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.BATTERY.get()); // its top takes power in, as every face but its back and gauge
        return helper.getBlockEntity(pos, BatteryBlockEntity.class);
    }

    private static void wire(GameTestHelper helper, BlockPos a, BlockPos b) {
        UtilityPoleBlockEntity from = helper.getBlockEntity(a, UtilityPoleBlockEntity.class);
        UtilityPoleBlockEntity to = helper.getBlockEntity(b, UtilityPoleBlockEntity.class);
        check(helper, from.connect(to) == UtilityPoleBlockEntity.Tie.TIED, "a wire should be tied from " + a + " to " + b);
    }

    /**
     * Ten poles, nine wires and a stack: a Creative Generator beside the first, a battery under the last. The battery
     * takes the line's whole rate, 2,000 FE/t (passed on by halves pole to pole, a line this long gave a third of it).
     */
    static void longLine(GameTestHelper helper) {
        List<BlockPos> line = List.of(new BlockPos(1, 2, 1), new BlockPos(3, 2, 1), new BlockPos(5, 2, 1), new BlockPos(5, 2, 3),
                new BlockPos(3, 2, 3), new BlockPos(1, 2, 3), new BlockPos(1, 2, 5), new BlockPos(3, 2, 5), new BlockPos(5, 2, 5));
        for (BlockPos pos : line) {
            pole(helper, pos);
        }
        BlockPos top = new BlockPos(5, 3, 5);
        pole(helper, top);
        place(helper, new BlockPos(5, 2, 5), helper.getBlockState(new BlockPos(5, 2, 5)));
        for (int i = 0; i + 1 < line.size(); i++) {
            wire(helper, line.get(i), i + 2 == line.size() ? top : line.get(i + 1));
        }
        helper.setBlock(new BlockPos(0, 2, 1), ModBlocks.CREATIVE_GENERATOR.get());
        BatteryBlockEntity battery = battery(helper, new BlockPos(5, 1, 5));
        long[] at40 = new long[1];
        helper.runAfterDelay(40, () -> at40[0] = battery.energy().getAmountAsLong());
        helper.runAfterDelay(60, () -> {
            long per = (battery.energy().getAmountAsLong() - at40[0]) / 20;
            check(helper, per >= UtilityPoleBlockEntity.RATE - 100, "the battery should take the line's whole rate: " + per + " FE/t");
            UtilityPoleBlockEntity last = helper.getBlockEntity(new BlockPos(5, 2, 5), UtilityPoleBlockEntity.class);
            check(helper, last.network(helper.getLevel()).size() == 10, "ten poles are one line: " + last.network(helper.getLevel()).size());
            List<String> said = keys(last);
            check(helper, said.contains("gui.nooktech.utility_pole.line_carrying") && said.contains("gui.nooktech.utility_pole.giving"),
                    "Jade reads the line, what it carries, and what the pole gives below: " + said);
            helper.succeed();
        });
    }

    /** A pole set on a Creative Generator takes its power in at its foot and the line gives it out at the far pole. */
    static void foot(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.CREATIVE_GENERATOR.get());
        pole(helper, new BlockPos(1, 2, 1));
        pole(helper, new BlockPos(5, 2, 5));
        wire(helper, new BlockPos(1, 2, 1), new BlockPos(5, 2, 5));
        BatteryBlockEntity battery = battery(helper, new BlockPos(5, 1, 5));
        helper.succeedWhen(() -> {
            check(helper, battery.lastIn() >= UtilityPoleBlockEntity.RATE - 100, "the far battery should take the foot's power: " + battery.lastIn());
            check(helper, helper.getBlockEntity(new BlockPos(1, 2, 1), UtilityPoleBlockEntity.class).lastIn() > 0, "taken in at the foot");
        });
    }

    /**
     * Nookworks' Energy Cable under a pole joins its foot (it asks the pole's foot, which now answers), and the line
     * feeds the battery that cable reaches.
     */
    static void cableUnder(GameTestHelper helper) {
        pole(helper, new BlockPos(1, 2, 1));
        helper.setBlock(new BlockPos(0, 2, 1), ModBlocks.CREATIVE_GENERATOR.get());
        BatteryBlockEntity battery = battery(helper, new BlockPos(4, 2, 5));
        place(helper, new BlockPos(5, 2, 5), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        pole(helper, new BlockPos(5, 3, 5));
        place(helper, new BlockPos(5, 2, 5), helper.getBlockState(new BlockPos(5, 2, 5)));
        wire(helper, new BlockPos(1, 2, 1), new BlockPos(5, 3, 5));
        check(helper, helper.getBlockState(new BlockPos(5, 2, 5)).getValue(PipeBlock.UP), "the cable joins the pole's foot over it");
        helper.succeedWhen(() -> check(helper, battery.lastIn() > 0, "the battery beside the cable is fed by the line: " + battery.lastIn()));
    }

    /**
     * The bottom pole of a stack feeds what stands beside its foot (the user, 2026-10-31: set on a machine's top it looked
 * out of place): the far pole, on the arena's floor, feeds a battery beside it and draws a feed to it, draws the Energy
     * Cable on its other side on into itself, and draws nothing toward open air; the upper pole of a stack
     * feeds nothing beside it, and draws no feed. The battery's face toward the pole takes power in, as every face but its
     * back and gauge does; a Creative Generator under the near pole. The far pole feeding the battery beside its foot
     * earns those near it the quest book's judge (PoleNetwork#judge).
     */
    static void beside(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(5, 1, 5));
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.CREATIVE_GENERATOR.get());
        pole(helper, new BlockPos(1, 2, 1));
        pole(helper, new BlockPos(5, 1, 5));
        BatteryBlockEntity fed = battery(helper, new BlockPos(6, 1, 5));
        place(helper, new BlockPos(4, 1, 5), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        pole(helper, new BlockPos(1, 1, 5));
        pole(helper, new BlockPos(1, 2, 5));
        BatteryBlockEntity high = battery(helper, new BlockPos(2, 2, 5));
        wire(helper, new BlockPos(1, 2, 1), new BlockPos(5, 1, 5));
        wire(helper, new BlockPos(1, 2, 1), new BlockPos(1, 2, 5));
        BlockState far = helper.getBlockState(new BlockPos(5, 1, 5));
        check(helper, far.getValue(UtilityPoleBlock.EAST) == UtilityPoleBlock.Feed.MACHINE && far.getValue(UtilityPoleBlock.WEST) == UtilityPoleBlock.Feed.CABLE
                && far.getValue(UtilityPoleBlock.NORTH) == UtilityPoleBlock.Feed.NONE && far.getValue(UtilityPoleBlock.SOUTH) == UtilityPoleBlock.Feed.NONE,
                "the far pole draws a feed to the battery, the cable on into itself, nothing to the air: " + far);
        BlockState upper = helper.getBlockState(new BlockPos(1, 2, 5));
        check(helper, !upper.getValue(UtilityPoleBlock.BASE) && upper.getValue(UtilityPoleBlock.EAST) == UtilityPoleBlock.Feed.NONE,
                "a stack's upper pole draws no feed: " + upper);
        helper.succeedWhen(() -> {
            check(helper, fed.lastIn() > 0, "the battery beside the far pole's foot is fed: " + fed.lastIn());
            check(helper, high.energy().getAmountAsLong() == 0, "the battery beside the stack's upper pole is not: " + high.energy().getAmountAsLong());
            check(helper, TecGameTests.earned(helper, near, TecTriggers.POLE_FEEDING), "feeding beside its foot earns the quest book's judge near it");
        });
    }

    /**
     * Power put up a pole's foot goes along the line, not back down that foot: pole A stands on a battery that takes power
     * in at its top, its foot fed each tick; the battery under pole B gets it all and A's none.
     */
    static void notBack(GameTestHelper helper) {
        BatteryBlockEntity under = battery(helper, new BlockPos(1, 1, 1));
        pole(helper, new BlockPos(1, 2, 1));
        pole(helper, new BlockPos(5, 2, 5));
        wire(helper, new BlockPos(1, 2, 1), new BlockPos(5, 2, 5));
        BatteryBlockEntity far = battery(helper, new BlockPos(5, 1, 5));
        var foot = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(new BlockPos(1, 2, 1)), Direction.DOWN);
        check(helper, foot != null, "a pole takes power in at its foot");
        helper.onEachTick(() -> {
            try (Transaction transaction = Transaction.openRoot()) {
                foot.insert(1_000, transaction);
                transaction.commit();
            }
        });
        helper.runAfterDelay(40, () -> {
            check(helper, far.energy().getAmountAsLong() > 20_000, "the far battery gets what came up A's foot: " + far.energy().getAmountAsLong());
            check(helper, under.energy().getAmountAsLong() == 0, "and the battery under A none of it: " + under.energy().getAmountAsLong());
            helper.succeed();
        });
    }

    /**
     * A pole set on a wired pole takes its wire up to its own crossarm, the far pole told; the one under it is plain
     * timber now, its shoe still on, and the top has no shoe of its own.
     */
    static void stacking(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 2, 1);
        BlockPos b = new BlockPos(5, 2, 5);
        pole(helper, a);
        pole(helper, b);
        wire(helper, a, b);
        BlockPos top = a.above();
        pole(helper, top);
        place(helper, a, helper.getBlockState(a));
        helper.runAfterDelay(2, () -> {
            UtilityPoleBlockEntity lower = helper.getBlockEntity(a, UtilityPoleBlockEntity.class);
            UtilityPoleBlockEntity upper = helper.getBlockEntity(top, UtilityPoleBlockEntity.class);
            UtilityPoleBlockEntity far = helper.getBlockEntity(b, UtilityPoleBlockEntity.class);
            check(helper, lower.wires().isEmpty() && upper.wires().equals(List.of(helper.absolutePos(b))),
                    "the wire is on the top pole now: " + lower.wires() + " / " + upper.wires());
            check(helper, far.wires().equals(List.of(helper.absolutePos(top))), "and the far pole names it: " + far.wires());
            BlockState below = helper.getBlockState(a);
            BlockState above = helper.getBlockState(top);
            check(helper, !below.getValue(UtilityPoleBlock.TOP) && below.getValue(UtilityPoleBlock.BASE), "the lower pole: no crossarm, its shoe");
            check(helper, above.getValue(UtilityPoleBlock.TOP) && !above.getValue(UtilityPoleBlock.BASE), "the top: its crossarm, no shoe");
            helper.succeed();
        });
    }

    /**
     * The Wire Coil: started at a pole, refused through a block in its way, short of coils, tied off for a coil every
     * eight blocks it runs across (the crossarms turned across it), refused between two poles already wired; a start
     * too far away, or in another dimension, read without loading its chunk.
     */
    static void tying(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos b = helper.absolutePos(new BlockPos(6, 2, 6));
        pole(helper, new BlockPos(0, 2, 0));
        pole(helper, new BlockPos(6, 2, 6));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        ItemStack coils = new ItemStack(TecItems.WIRE_COIL.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, coils);
        check(helper, WireSpans.coilsFor(a, b) == 2, "eight and a half blocks across take two coils");
        var heard = TecGameTests.heard(helper);

        check(helper, WireCoilItem.use(level, player, coils, a).equals("message.nooktech.wire.started"), "started at the first pole");
        check(helper, a.equals(pos(coils.get(TecComponents.WIRE_START.get()))), "the coil names its start");
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.STONE);
        check(helper, WireCoilItem.use(level, player, coils, b).equals("message.nooktech.wire.blocked"), "a block in the way refuses it");
        // each block in its way is named, to be lit for the player refused (the user, 2026-12-22), as the wire rope's are
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.STONE);
        java.util.List<BlockPos> lit = WireSpans.allInTheWay(level, a, b, dev.nooktech.TecNetwork.Obstacles.MOST);
        check(helper, lit.size() == 2 && lit.contains(helper.absolutePos(new BlockPos(2, 2, 2))) && lit.contains(helper.absolutePos(new BlockPos(3, 2, 3))),
                "both blocks in the way are named: " + lit);
        BlockPos nearest = WireSpans.inTheWay(level, a, b);
        check(helper, nearest != null && WireSpans.allInTheWay(level, a, b, 1).equals(java.util.List.of(nearest)) && lit.getFirst().equals(nearest),
                "the first of them alone when one is asked for, the one a refusal went by: " + nearest);
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.AIR);
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.AIR);
        coils.setCount(1);
        check(helper, WireCoilItem.use(level, player, coils, b).equals("message.nooktech.wire.needs"), "one coil is short of two");
        coils.setCount(3);
        check(helper, WireCoilItem.use(level, player, coils, b).equals("message.nooktech.wire.tied"), "tied off");
        // the wire's own tie (the sound check of 2026-11-14: a lead's knot)
        check(helper, heard.contains(dev.nooktech.registry.TecSounds.WIRE_TIE.get()) && !heard.contains(net.minecraft.sounds.SoundEvents.LEAD_TIED),
                "heard tied as a wire: " + heard);
        check(helper, coils.getCount() == 1 && coils.get(TecComponents.WIRE_START.get()) == null, "two coils spent, the start let go");
        UtilityPoleBlockEntity first = (UtilityPoleBlockEntity) level.getBlockEntity(a);
        check(helper, first.wires().equals(List.of(b)), "the wire is tied: " + first.wires());
        check(helper, level.getBlockState(a).getValue(UtilityPoleBlock.FACING).getAxis() == Direction.Axis.X,
                "its crossarm turned across the wire (facing along it)");

        coils.setCount(3);
        WireCoilItem.use(level, player, coils, a);
        check(helper, WireCoilItem.use(level, player, coils, b).equals("message.nooktech.wire.already"), "two poles already wired say so");

        BlockPos far = a.offset(2_000, 0, 0);
        coils.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), far));
        check(helper, level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "the far start's chunk is not loaded");
        check(helper, WireCoilItem.use(level, player, coils, b).equals("message.nooktech.wire.too_far"), "a start far off is too far");
        check(helper, level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "and its chunk was not loaded to say so");

        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        BlockPos there = new BlockPos(48_000, 64, 48_000);
        coils.set(TecComponents.WIRE_START.get(), GlobalPos.of(Level.NETHER, there));
        check(helper, WireCoilItem.use(level, player, coils, b).equals("message.nooktech.wire.started"),
                "a start in another dimension is none here: the wire is started anew");
        check(helper, nether == null || nether.getChunkSource().getChunkNow(there.getX() >> 4, there.getZ() >> 4) == null,
                "and the Nether was not loaded (or made) to look");
        coils.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), helper.absolutePos(new BlockPos(3, 2, 0))));
        check(helper, WireCoilItem.use(level, player, coils, b).equals("message.nooktech.wire.started")
                && b.equals(pos(coils.get(TecComponents.WIRE_START.get()))), "a start whose pole is gone: started anew here");
        helper.succeed();
    }

    private static BlockPos pos(GlobalPos start) {
        return start == null ? null : start.pos();
    }

    /** A started wire is let go when its coil is put out of hand, or its player walks off past its reach. */
    static void lapse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(1, 2, 1));
        pole(helper, new BlockPos(1, 2, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        ItemStack coil = new ItemStack(TecItems.WIRE_COIL.get(), 4);
        coil.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), a));
        coil.inventoryTick(level, player, EquipmentSlot.MAINHAND);
        check(helper, coil.has(TecComponents.WIRE_START.get()), "held near its pole, the wire stays started");
        coil.inventoryTick(level, player, null);
        check(helper, !coil.has(TecComponents.WIRE_START.get()), "put out of hand, it is let go");
        coil.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), a));
        player.snapTo(Vec3.atCenterOf(a).add(UtilityPoleBlockEntity.REACH + 10, 0, 0));
        coil.inventoryTick(level, player, EquipmentSlot.MAINHAND);
        check(helper, !coil.has(TecComponents.WIRE_START.get()), "walked off past its reach, it is let go");
        helper.succeed();
    }

    /** Shears cut the wire a player looks at: both poles let it go, its coil is given back, the shears worn. */
    static void shears(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 2, 1);
        BlockPos b = new BlockPos(5, 2, 1);
        pole(helper, a);
        pole(helper, b);
        wire(helper, a, b);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack shears = new ItemStack(Items.SHEARS);
        player.setItemInHand(InteractionHand.MAIN_HAND, shears);
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 4))));
        // both crossarms lie across the wire (north to south): its two conductors run at z 1.5 -/+ 6/16
        Vec3 aim = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(3.0, 2 + WireSpans.TIE_Y - 0.1, 1.5 + WireSpans.INSULATOR);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
        check(helper, WireSpans.pick(helper.getLevel(), player) != null, "the player looks at the wire");
        var heard = TecGameTests.heard(helper);
        InteractionResult result = WireCutting.onWire(helper.getLevel(), player, shears, InteractionHand.MAIN_HAND);
        check(helper, result == InteractionResult.SUCCESS, "shears cut it: " + result);
        // the shears' own snip, not the wire's (the self-review of 2026-11-15)
        check(helper, heard.contains(net.minecraft.sounds.SoundEvents.SHEARS_SNIP.value())
                && !heard.contains(dev.nooktech.registry.TecSounds.WIRE_SNIP.get()), "heard as shears: " + heard);
        check(helper, helper.getBlockEntity(a, UtilityPoleBlockEntity.class).wires().isEmpty()
                && helper.getBlockEntity(b, UtilityPoleBlockEntity.class).wires().isEmpty(), "both poles let it go");
        check(helper, player.getInventory().countItem(TecItems.WIRE_COIL.get()) == 1, "its coil is given back");
        check(helper, shears.getDamageValue() == 1, "the shears are worn a point");
        check(helper, WireCutting.onWire(helper.getLevel(), player, shears, InteractionHand.MAIN_HAND) == null, "nothing more to cut there");
        helper.succeed();
    }

    /**
     * A wire struck with an empty hand comes down as shears cut it: both poles let it go and all its coils come back, no
     * shears needed (the user, 2026-11-06: 「いちいちハサミを持ってこなきゃならないのは不便」).
     */
    static void struck(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 2, 1);
        BlockPos b = new BlockPos(5, 2, 1);
        pole(helper, a);
        pole(helper, b);
        wire(helper, a, b);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 4))));
        Vec3 aim = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(3.0, 2 + WireSpans.TIE_Y - 0.1, 1.5 + WireSpans.INSULATOR);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
        check(helper, WireCutting.striking(helper.getLevel(), player), "a strike there is the wire's");
        var heard = TecGameTests.heard(helper);
        WireCutting.strike(helper.getLevel(), player);
        // the wire's own snip (the sound check of 2026-11-14: a chain's untying)
        check(helper, heard.contains(dev.nooktech.registry.TecSounds.WIRE_SNIP.get()), "heard snipped: " + heard);
        check(helper, helper.getBlockEntity(a, UtilityPoleBlockEntity.class).wires().isEmpty()
                && helper.getBlockEntity(b, UtilityPoleBlockEntity.class).wires().isEmpty(), "both poles let it go");
        check(helper, player.getInventory().countItem(TecItems.WIRE_COIL.get()) == WireSpans.coilsFor(helper.absolutePos(a), helper.absolutePos(b)),
                "all its coils are given back: " + player.getInventory().countItem(TecItems.WIRE_COIL.get()));
        check(helper, !WireCutting.striking(helper.getLevel(), player), "nothing more to strike there");
        helper.succeed();
    }

    /** A pole taken away by a command (no side effects, so it let go of nothing): the pole at the wire's other end unties it. */
    static void dangling(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 2, 1);
        BlockPos b = new BlockPos(5, 2, 5);
        pole(helper, a);
        pole(helper, b);
        wire(helper, a, b);
        helper.getLevel().setBlock(helper.absolutePos(b), Blocks.AIR.defaultBlockState(),
                Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
        helper.succeedWhen(() -> check(helper, helper.getBlockEntity(a, UtilityPoleBlockEntity.class).wires().isEmpty(),
                "the wire to a pole gone should be untied"));
    }

    /**
     * Claims, as Nookworks' Generator asks them: a pole gives a stranger's machine under it nothing where its owner has a
     * claim the stranger could not break into, and its owner's own machine its power; a stranger's pole stacked on the
     * owner's is no part of its line there. (A stand-in claim mod: it refuses the claimed poles to all but their owner.)
     */
    static void claims(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        BlockPos theirs = new BlockPos(1, 2, 1);
        BlockPos mine = new BlockPos(5, 2, 1);
        BlockPos stack = new BlockPos(3, 1, 5);
        List<BlockPos> claimed = List.of(helper.absolutePos(theirs), helper.absolutePos(mine), helper.absolutePos(stack));
        Consumer<BreakBlockEvent> claim = event -> {
            if (claimed.contains(event.getPos()) && (event.getPlayer() == null || !owner.equals(event.getPlayer().getUUID()))) {
                event.setCanceled(true);
            }
        };
        List<UtilityPoleBlockEntity> poles = new ArrayList<>();
        List<CrusherBlockEntity> crushers = new ArrayList<>();
        for (BlockPos pos : List.of(theirs, mine)) {
            helper.setBlock(pos.below(), ModBlocks.CRUSHER.get());
            CrusherBlockEntity crusher = helper.getBlockEntity(pos.below(), CrusherBlockEntity.class);
            crusher.setOwner(pos == theirs ? stranger : owner);
            crushers.add(crusher);
            UtilityPoleBlockEntity pole = pole(helper, pos);
            pole.setOwner(owner);
            poles.add(pole);
        }
        UtilityPoleBlockEntity lower = pole(helper, stack);
        lower.setOwner(owner);
        UtilityPoleBlockEntity upper = pole(helper, stack.above());
        upper.setOwner(stranger);
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            for (int i = 0; i < 2; i++) {
                UtilityPoleBlockEntity pole = poles.get(i);
                var side = level.getCapability(Capabilities.Energy.BLOCK, pole.getBlockPos(), Direction.EAST);
                try (Transaction transaction = Transaction.openRoot()) {
                    side.insert(UtilityPoleBlockEntity.RATE, transaction);
                    transaction.commit();
                }
                UtilityPoleBlockEntity.serverTick(level, pole.getBlockPos(), pole.getBlockState(), pole);
            }
            check(helper, crushers.get(0).energyStored() == 0, "a stranger's machine under the claimed pole gets nothing");
            check(helper, crushers.get(1).energyStored() > 0, "its owner's gets its power");
            check(helper, lower.network(level).size() == 1 && upper.network(level).size() == 1,
                    "a stranger's pole stacked on the claimed one is no part of its line");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.succeed();
    }

    /** {@code player} sets a pole down on the top of {@code on}, as a player does. */
    private static void setPole(GameTestHelper helper, Player player, BlockPos on) {
        ItemStack stack = new ItemStack(TecItems.UTILITY_POLE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(on);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false)));
    }

    /**
     * A pole used on a pole's side raises it by a block, as one set on its top is (the user, 2026-12-22: its top, three
     * blocks up, is out of reach from the ground) - on its foot or higher, none set beside it; with no room over it
     * nothing is set and none is taken; sneaking, it is set beside the pole as any block.
     */
    static void raisedFromItsSide(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        BlockPos stone = new BlockPos(2, 1, 2);
        helper.setBlock(stone, Blocks.STONE);
        setPole(helper, player, stone);
        BlockPos foot = stone.above();
        ItemStack poles = new ItemStack(TecItems.UTILITY_POLE.get(), 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, poles);
        useOnSide(helper, player, poles, foot, Direction.NORTH);
        check(helper, partAt(helper, foot.above(3)) == 0 && helper.getBlockState(foot.above(3)).getValue(UtilityPoleBlock.TOP)
                && !helper.getBlockState(foot.above(2)).getValue(UtilityPoleBlock.TOP) && !helper.getBlockState(foot.above(3)).getValue(UtilityPoleBlock.BASE),
                "used on its foot's side, one block more on its top, the crossarm up on that: " + helper.getBlockState(foot.above(3)));
        check(helper, poles.getCount() == 4 && helper.getBlockState(foot.north()).isAir(), "one pole taken, none set beside it: " + poles);
        useOnSide(helper, player, poles, foot.above(3), Direction.EAST);
        check(helper, partAt(helper, foot.above(4)) == 0 && helper.getBlockState(foot.above(4)).getValue(UtilityPoleBlock.TOP) && poles.getCount() == 3
                && helper.getBlockState(foot.above(3).east()).isAir(), "used on a block it was raised by, one more: " + helper.getBlockState(foot.above(4)));
        // the side that looks at a fence: the game asks first whether the fence can be replaced, and it cannot
        helper.setBlock(foot.south(), Blocks.OAK_FENCE);
        useOnSide(helper, player, poles, foot, Direction.SOUTH);
        check(helper, partAt(helper, foot.above(5)) == 0 && poles.getCount() == 2 && helper.getBlockState(foot.south()).is(Blocks.OAK_FENCE),
                "used on the side a fence stands at, one more all the same: " + helper.getBlockState(foot.above(5)));
        helper.setBlock(foot.above(6), Blocks.STONE);
        useOnSide(helper, player, poles, foot, Direction.NORTH);
        check(helper, poles.getCount() == 2 && helper.getBlockState(foot.north()).isAir() && helper.getBlockState(foot.above(6)).is(Blocks.STONE),
                "with no room over it nothing is set, beside it either, and none is taken: " + poles);
        player.setShiftKeyDown(true);
        useOnSide(helper, player, poles, foot, Direction.NORTH);
        check(helper, partAt(helper, foot.north()) == 0 && helper.getBlockState(foot.north()).getValue(UtilityPoleBlock.BASE) && poles.getCount() == 1,
                "sneaking, it is set beside the pole as any block: " + helper.getBlockState(foot.north()));
        helper.succeed();
    }

    private static void useOnSide(GameTestHelper helper, Player player, ItemStack stack, BlockPos pole, Direction side) {
        BlockPos at = helper.absolutePos(pole);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(side.getStepX() * 0.125, 0, side.getStepZ() * 0.125), side, at, false)));
    }

    private static int partAt(GameTestHelper helper, BlockPos pos) {
        BlockState state = helper.getBlockState(pos);
        return state.getBlock() instanceof UtilityPoleBlock ? state.getValue(UtilityPoleBlock.PART) : -1;
    }

    /**
     * Set down on the ground, a pole stands three blocks high (the user, 2026-10-31: 「置いたら3ブロックの高さになって、積んだら
     * 1ブロックずつ増えていく」): its foot with the shoe, the crossarm on the third; set on it, one block more; under a ceiling,
 * as high as fits - and under a pole, which then stands on it, its crossarm the only one. Struck at its middle in
     * survival, the three come down together and give back one pole; the one set on it comes down after them, given back too
     * (it stood floating, given a shoe).
     */
    static void tall(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        BlockPos stone = new BlockPos(2, 1, 2);
        helper.setBlock(stone, Blocks.STONE);
        setPole(helper, player, stone);
        BlockPos foot = stone.above();
        check(helper, partAt(helper, foot) == 0 && partAt(helper, foot.above()) == 1 && partAt(helper, foot.above(2)) == 2,
                "set down on the ground it stands three high: " + partAt(helper, foot) + partAt(helper, foot.above()) + partAt(helper, foot.above(2)));
        check(helper, helper.getBlockState(foot).getValue(UtilityPoleBlock.BASE) && !helper.getBlockState(foot).getValue(UtilityPoleBlock.TOP)
                && helper.getBlockState(foot.above(2)).getValue(UtilityPoleBlock.TOP), "the shoe on its foot, the crossarm on its top");
        setPole(helper, player, foot.above(2));
        check(helper, partAt(helper, foot.above(3)) == 0 && helper.getBlockState(foot.above(3)).getValue(UtilityPoleBlock.TOP)
                && !helper.getBlockState(foot.above(2)).getValue(UtilityPoleBlock.TOP), "set on it, one block more, the crossarm up on that");
        BlockPos low = new BlockPos(5, 1, 5);
        helper.setBlock(low, Blocks.STONE);
        helper.setBlock(low.above(3), Blocks.STONE);
        setPole(helper, player, low);
        check(helper, partAt(helper, low.above()) == 0 && partAt(helper, low.above(2)) == 1 && helper.getBlockState(low.above(2)).getValue(UtilityPoleBlock.TOP),
                "under a ceiling it stands as high as fits: two");
        BlockPos under = new BlockPos(5, 1, 1);
        helper.setBlock(under, Blocks.STONE);
        helper.setBlock(under.above(3), TecBlocks.UTILITY_POLE.get());
        setPole(helper, player, under);
        check(helper, partAt(helper, under.above(2)) == 1 && !helper.getBlockState(under.above(2)).getValue(UtilityPoleBlock.TOP)
                && helper.getBlockState(under.above(3)).getValue(UtilityPoleBlock.TOP),
                "under a pole it stands as high as fits, that pole on it: the crossarm on that one, not under it");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.destroyBlock(helper.absolutePos(foot.above()));
        helper.succeedWhen(() -> {
            for (int part = 0; part < UtilityPoleBlock.HEIGHT; part++) {
                check(helper, helper.getBlockState(foot.above(part)).isAir(), "the whole pole comes down: " + foot.above(part));
            }
            check(helper, helper.getBlockState(foot.above(3)).isAir(), "the pole set on it comes down too");
            int back = helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, foot.above(), 3).stream()
                    .filter(item -> item.getItem().is(TecItems.UTILITY_POLE.get())).mapToInt(item -> item.getItem().getCount()).sum();
            check(helper, back == 2, "it gives back one pole, and the one set on it its own: " + back);
        });
    }

    /** Set down in water, a pole stands in it, as a fence post does, and the water stays round it. */
    static void water(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        helper.setBlock(pos, Blocks.WATER);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack item = new ItemStack(TecItems.UTILITY_POLE.get());
        BlockPos at = helper.absolutePos(pos);
        BlockState placed = TecBlocks.UTILITY_POLE.get().getStateForPlacement(new BlockPlaceContext(helper.getLevel(), player,
                InteractionHand.MAIN_HAND, item, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
        check(helper, placed != null && placed.getValue(UtilityPoleBlock.WATERLOGGED), "set down in water, it is in water");
        helper.setBlock(pos, placed);
        check(helper, helper.getLevel().getFluidState(at).is(Fluids.WATER), "the water stays round it");
        helper.succeed();
    }

    private static List<String> keys(UtilityPoleBlockEntity pole) {
        List<String> keys = new ArrayList<>();
        pole.readout((Component line) -> keys.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString()));
        return keys;
    }

    /**
     * A Nookworks Energy Cable joined to the bottom pole of a stack is drawn on into the pole, at the cable's own height
     * (the user, 2026-11-03: the cable's arm stopped at the block's edge, a gap short of the post): the cable joins the
     * pole, the pole draws it on (Nookworks' own cable arm, by its blockstate), and its shape reaches the block's edge
     * there. The cable's side toward the pole turned off, it is joined no more, and nothing is drawn.
     */
    static void cableDrawn(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        BlockPos cable = at.west();
        place(helper, cable, ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        pole(helper, at);
        check(helper, helper.getBlockState(cable).getValue(PipeBlock.EAST), "the cable joins the pole: " + helper.getBlockState(cable));
        BlockState drawn = helper.getBlockState(at);
        check(helper, drawn.getValue(UtilityPoleBlock.WEST) == UtilityPoleBlock.Feed.CABLE, "the pole draws the cable on into itself: " + drawn);
        check(helper, drawn.getShape(helper.getLevel(), helper.absolutePos(at)).bounds().minX == 0, "its shape reaches the cable");
        boolean modelled = false;
        for (JsonElement e : DataTests.read("/assets/" + NookTech.MODID + "/blockstates/utility_pole.json").getAsJsonArray("multipart")) {
            JsonObject part = e.getAsJsonObject();
            JsonObject when = part.getAsJsonObject("when");
            modelled |= when != null && when.has("west") && when.get("west").getAsString().equals("cable")
                    && part.getAsJsonObject("apply").get("model").getAsString().equals("nookworks:block/energy_cable_side");
        }
        check(helper, modelled, "drawn as Nookworks' own cable arm");
        place(helper, cable, helper.getBlockState(cable).setValue(PipeSides.OFF.get(Direction.EAST), true));
        check(helper, helper.getBlockState(at).getValue(UtilityPoleBlock.WEST) == UtilityPoleBlock.Feed.NONE,
                "its side toward the pole turned off, nothing is drawn: " + helper.getBlockState(at));
        helper.succeed();
    }

    /**
     * A pole stacked on another stands on it (the user, 2026-11-03: the pole under it broken, it stayed floating, given a
     * shoe): a pole set down three high with two stacked on it, the top one wired, broken at its foot in survival - all
     * of it comes down, the stacked ones a tick after another, giving back three poles and the wire's coils, the far pole
     * let go of the wire. A pole set on the ground keeps standing when what it stands on goes (a pole of a world from
     * before, one block, is so too).
     */
    static void stackedFalls(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        BlockPos stone = new BlockPos(2, 1, 2);
        helper.setBlock(stone, Blocks.STONE);
        setPole(helper, player, stone);
        BlockPos foot = stone.above();
        setPole(helper, player, foot.above(2));
        setPole(helper, player, foot.above(3));
        BlockPos top = foot.above(4);
        check(helper, partAt(helper, foot.above(3)) == 0 && partAt(helper, top) == 0 && !helper.getBlockState(top).getValue(UtilityPoleBlock.BASE),
                "two poles stacked on the pole set down");
        BlockPos far = new BlockPos(5, 1, 5);
        pole(helper, far);
        wire(helper, top, far);
        int coils = WireSpans.coilsFor(helper.absolutePos(top), helper.absolutePos(far));
        BlockPos ground = new BlockPos(5, 1, 1);
        helper.setBlock(ground, Blocks.STONE);
        place(helper, ground.above(), TecBlocks.UTILITY_POLE.get().defaultBlockState());
        helper.setBlock(ground, Blocks.AIR);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.destroyBlock(helper.absolutePos(foot));
        helper.succeedWhen(() -> {
            for (int y = 0; y <= 4; y++) {
                check(helper, helper.getBlockState(foot.above(y)).isAir(), "it all comes down: " + foot.above(y));
            }
            List<ItemEntity> items = helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, foot.above(2), 4);
            int poles = items.stream().filter(item -> item.getItem().is(TecItems.UTILITY_POLE.get())).mapToInt(item -> item.getItem().getCount()).sum();
            int back = items.stream().filter(item -> item.getItem().is(TecItems.WIRE_COIL.get())).mapToInt(item -> item.getItem().getCount()).sum();
            check(helper, poles == 3, "three poles given back: " + poles);
            check(helper, back == coils, "and the wire's coils: " + back + " of " + coils);
            check(helper, helper.getBlockEntity(far, UtilityPoleBlockEntity.class).wires().isEmpty(), "the far pole lets go of the wire");
            BlockState standing = helper.getBlockState(ground.above());
            check(helper, standing.getBlock() instanceof UtilityPoleBlock && standing.getValue(UtilityPoleBlock.BASE),
                    "a pole set on the ground stands, its ground gone: " + standing);
        });
    }

    /**
     * Power a cable brings into one pole goes along the line and out into the cable beside another (the user, 2026-11-03:
     * it went from a cable into a pole, not out of one into a cable): a Creative Generator on a cable beside pole A, pole
     * B wired to it, a cable beside B and a battery on that cable - the battery takes the line's rate.
     */
    static void cableToCable(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 1), ModBlocks.CREATIVE_GENERATOR.get());
        place(helper, new BlockPos(1, 1, 1), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        UtilityPoleBlockEntity a = pole(helper, new BlockPos(2, 1, 1));
        pole(helper, new BlockPos(4, 1, 5));
        place(helper, new BlockPos(5, 1, 5), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        BatteryBlockEntity battery = battery(helper, new BlockPos(6, 1, 5));
        wire(helper, new BlockPos(2, 1, 1), new BlockPos(4, 1, 5));
        check(helper, helper.getBlockState(new BlockPos(4, 1, 5)).getValue(UtilityPoleBlock.EAST) == UtilityPoleBlock.Feed.CABLE,
                "the far pole draws the cable beside it on: " + helper.getBlockState(new BlockPos(4, 1, 5)));
        helper.succeedWhen(() -> {
            check(helper, a.lastIn() > 0, "pole A takes the generator's power in from its cable");
            check(helper, battery.lastIn() >= UtilityPoleBlockEntity.RATE - 100, "the battery on the far cable takes the line's rate: " + battery.lastIn());
        });
    }

    /**
     * What a cable brought into a pole is not sent back into that cable, while the line's other power goes into it: pole
     * A, a cable beside it with a battery X on it, its side toward that cable put 1,000 FE into each tick (as the cable
     * puts it in: a Creative Generator on the cable would fill X itself); A wired to pole B with a battery Y beside it. Y
     * gets it all and X none (A's cable its only outlet: no ping-pong). Then a Creative Generator beside B: the line's
     * power from it goes into A's cable, to X, while A still takes its cable's in.
     */
    static void notBackIntoCable(GameTestHelper helper) {
        BatteryBlockEntity x = battery(helper, new BlockPos(0, 1, 1)); // its east face, toward the cable, takes power in
        place(helper, new BlockPos(1, 1, 1), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        UtilityPoleBlockEntity a = pole(helper, new BlockPos(2, 1, 1));
        pole(helper, new BlockPos(4, 1, 5));
        BatteryBlockEntity y = battery(helper, new BlockPos(5, 1, 5));
        wire(helper, new BlockPos(2, 1, 1), new BlockPos(4, 1, 5));
        var side = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(new BlockPos(2, 1, 1)), Direction.WEST);
        check(helper, side != null, "a pole takes power in at its side");
        helper.onEachTick(() -> {
            try (Transaction transaction = Transaction.openRoot()) {
                side.insert(1_000, transaction);
                transaction.commit();
            }
        });
        helper.runAfterDelay(40, () -> {
            check(helper, y.energy().getAmountAsLong() > 20_000, "Y gets what came in from A's cable: " + y.energy().getAmountAsLong());
            check(helper, x.energy().getAmountAsLong() == 0 && a.lastOut() == 0,
                    "and none of it goes back into that cable: X " + x.energy().getAmountAsLong() + ", A out " + a.lastOut());
            helper.setBlock(new BlockPos(4, 1, 4), ModBlocks.CREATIVE_GENERATOR.get());
        });
        helper.runAfterDelay(70, () -> {
            check(helper, a.lastOut() > 0 && x.lastIn() > 0, "the line's other power goes into A's cable, to X: " + a.lastOut() + ", " + x.lastIn());
            check(helper, a.lastIn() > 0, "and A still takes its cable's in: " + a.lastIn());
            helper.succeed();
        });
    }

    /**
     * A battery's push through a cable beside a pole is passed straight on along the line (its rule round a network kept):
     * battery X, charged, gives out at its back into a cable beside pole A; battery Y, empty, beside the far pole B, is
     * topped up from it, and X is handed none of its own push back. The line carrying the battery's push on earns those
     * near pole A the quest book's judge.
     */
    static void batteryThroughCable(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(1, 1, 2));
        BatteryBlockEntity x = battery(helper, new BlockPos(0, 1, 1)); // set down facing north: its back, south, gives out
        x.energy().set(500_000_000);
        place(helper, new BlockPos(0, 1, 2), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        UtilityPoleBlockEntity a = pole(helper, new BlockPos(1, 1, 2));
        pole(helper, new BlockPos(4, 1, 5));
        BatteryBlockEntity y = battery(helper, new BlockPos(5, 1, 5));
        wire(helper, new BlockPos(1, 1, 2), new BlockPos(4, 1, 5));
        helper.succeedWhen(() -> {
            check(helper, a.lastIn() > 0, "A takes X's push in from the cable");
            check(helper, y.energy().getAmountAsLong() > 10L * UtilityPoleBlockEntity.RATE, "Y is topped up from X: " + y.energy().getAmountAsLong());
            check(helper, x.lastIn() == 0 && x.energy().getAmountAsLong() + y.energy().getAmountAsLong() == 500_000_000,
                    "X takes none of its own push back, nothing lost: in " + x.lastIn() + ", " + x.energy().getAmountAsLong());
            check(helper, TecGameTests.earned(helper, near, TecTriggers.POLE_FROM_BATTERY), "a battery's push carried on earns the quest book's judge near A");
        });
    }

    /**
     * Two pole lines on one cable network hand power back and forth across ticks, making and losing none (the user's
     * first play batch: "nothing made"): a charged battery X pushes into a cable beside pole A of one line and pole C of
     * another; A is wired to B, C to D, and a battery Y takes from B at its side and pushes out of its back into D - and
     * round again. Over a hundred ticks the power of X, Y and every store of the four poles stays what X held, Y
     * fills, and no pole's store ever holds more than a tick's worth (2,000).
     */
    static void twoLinesConserve(GameTestHelper helper) {
        BatteryBlockEntity x = battery(helper, new BlockPos(0, 1, 1)); // facing north: its back, south, gives out into the cable
        long charge = 1_000_000;
        x.energy().set((int) charge);
        for (int z = 2; z <= 4; z++) {
            place(helper, new BlockPos(0, 1, z), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        }
        List<UtilityPoleBlockEntity> poles = new ArrayList<>();
        poles.add(pole(helper, new BlockPos(1, 1, 2)));
        poles.add(pole(helper, new BlockPos(1, 1, 4)));
        poles.add(pole(helper, new BlockPos(4, 1, 3)));
        poles.add(pole(helper, new BlockPos(5, 1, 4)));
        // facing north: its gauge north, its back south into D, its west side taking from B
        BatteryBlockEntity y = battery(helper, new BlockPos(5, 1, 3));
        wire(helper, new BlockPos(1, 1, 2), new BlockPos(4, 1, 3));
        wire(helper, new BlockPos(1, 1, 4), new BlockPos(5, 1, 4));
        int[] ticks = {0};
        helper.onEachTick(() -> {
            long total = x.energy().getAmountAsLong() + y.energy().getAmountAsLong();
            for (UtilityPoleBlockEntity pole : poles) {
                for (Direction face : Direction.values()) {
                    long held = pole.heldAt(face);
                    check(helper, held <= UtilityPoleBlockEntity.RATE, "a pole's store holds a tick's worth at most: " + held + " at "
                            + pole.getBlockPos() + " " + face);
                    total += held;
                }
            }
            check(helper, total == charge, "no power made or lost: " + total + " of " + charge + " at tick " + ticks[0]);
            ticks[0]++;
        });
        helper.runAfterDelay(100, () -> {
            check(helper, y.energy().getAmountAsLong() > 10L * UtilityPoleBlockEntity.RATE, "Y is filled along the lines: " + y.energy().getAmountAsLong());
            helper.succeed();
        });
    }

    /**
     * A pole's feeds as a world from before saved them: a side drawn or not was saved "true" or "false", and still reads so
     * - a machine's feed and none - beside the Nookworks cable's "cable" added since.
     */
    static void oldFeeds(GameTestHelper helper) {
        check(helper, UtilityPoleBlock.Feed.NONE.getSerializedName().equals("false") && UtilityPoleBlock.Feed.MACHINE.getSerializedName().equals("true")
                && UtilityPoleBlock.Feed.CABLE.getSerializedName().equals("cable"), "a side saved as it always was");
        // a pole as the game saves a block (its own codec): its north side a machine's feed, saved "true" as before, its
        // east none, "false"; and read back so
        net.minecraft.nbt.Tag saved = BlockState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,
                TecBlocks.UTILITY_POLE.get().defaultBlockState().setValue(UtilityPoleBlock.NORTH, UtilityPoleBlock.Feed.MACHINE)).getOrThrow();
        String text = saved.toString();
        check(helper, java.util.regex.Pattern.compile("north[^a-z]{1,3}true").matcher(text).find()
                && java.util.regex.Pattern.compile("east[^a-z]{1,3}false").matcher(text).find(),"its sides saved \"true\" and \"false\": " + text);
        BlockState state = BlockState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow();
        check(helper, state.is(TecBlocks.UTILITY_POLE.get()) && state.getValue(UtilityPoleBlock.NORTH) == UtilityPoleBlock.Feed.MACHINE
                && state.getValue(UtilityPoleBlock.EAST) == UtilityPoleBlock.Feed.NONE, "an old pole's north feed reads as a machine's, its east none: " + state);
        helper.succeed();
    }

    /**
     * A pole broken in creative gives nothing back, and neither do the poles stacked on it as they come down after it - they
     * came back free, each a pole, with nothing paid for the stack. Broken in survival (a_pole_stacked_on_one_taken_away_comes_down),
     * every pole comes back.
     */
    static void stackedFreeInCreative(GameTestHelper helper) {
        ServerPlayer builder = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        BlockPos stone = new BlockPos(2, 1, 2);
        helper.setBlock(stone, Blocks.STONE);
        setPole(helper, builder, stone);
        BlockPos foot = stone.above();
        setPole(helper, builder, foot.above(2));
        setPole(helper, builder, foot.above(3));
        check(helper, partAt(helper, foot.above(4)) == 0 && !helper.getBlockState(foot.above(4)).getValue(UtilityPoleBlock.BASE),
                "two poles stacked on the pole set down");
        ServerPlayer creative = (ServerPlayer) helper.makeMockServerPlayer(GameType.CREATIVE);
        creative.gameMode.destroyBlock(helper.absolutePos(foot));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (int y = 0; y <= 4; y++) {
                        check(helper, helper.getBlockState(foot.above(y)).isAir(), "it all comes down: " + foot.above(y));
                    }
                })
                .thenExecuteAfter(3, () -> {
                    int poles = helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, foot.above(2), 6).stream()
                            .filter(item -> item.getItem().is(TecItems.UTILITY_POLE.get())).mapToInt(item -> item.getItem().getCount()).sum();
                    check(helper, poles == 0, "no pole given back: " + poles);
                })
                .thenSucceed();
    }

    private WireTests() {}
}

package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.afterTest;
import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;

import java.util.List;
import java.util.UUID;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.TecParts;
import dev.nooktech.quarry.HeldKind;
import dev.nooktech.quarry.LargeQuarryBlockEntity;
import dev.nooktech.quarry.LargeQuarryMenu;
import dev.nooktech.quarry.Quarries;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.TicketStorage;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * The Large Quarry, on the Quarry's small test grid in the arena (two blocks a cell, three layers deep):
 * two chosen cells cleared in one tick, one after the other, into the chest under it - what a chest in them held and
 * the chest itself taken in, bedrock left; what it digs kept with nowhere to put it, and its store full, it waits, and
 * goes on with room; a rectangle of its map chosen and let go, never its own chunk; saved halfway through a chunk, it
 * goes on where it stopped; however many chunks are chosen it keeps only its own, the one it digs and the next two; its
 * discard filter; liquid just outside walled off and liquid inside taken out; a keeper, what it holds in its item; the
 * server's chunks command; the world border; a chunk chosen unlooked-into let go with a machine in it; the server's time
 * shared. Each test ticks it by hand, as the Quarry's do.
 */
final class LargeQuarryTests {
    private static final BlockPos AT = new BlockPos(2, 2, 2);
    private static final BlockPos CENTRE = new BlockPos(2, 0, 2);
    private static final int EAST = LargeQuarryBlockEntity.CENTRE + 1;
    private static final int WEST = LargeQuarryBlockEntity.CENTRE - 1;

    static void register() {
        TecGameTests.test("large_quarry_clears_two_cells_in_one_tick_into_the_chest_below", 40, LargeQuarryTests::clears);
        TecGameTests.test("large_quarry_at_its_chunks_edge_leaves_the_cable_and_the_barrel_set_against_it", 40,
                LargeQuarryTests::leavesWhatServesIt);
        TecGameTests.test("large_quarry_keeps_what_it_digs_and_waits_with_its_store_full", 60, LargeQuarryTests::keeps);
        TecGameTests.test("large_quarry_waits_with_64_kinds_of_things_with_data_held", 40, LargeQuarryTests::dataKinds);
        TecGameTests.test("large_quarry_hands_on_sixteen_kinds_a_time", 20, LargeQuarryTests::flushKinds);
        TecGameTests.test("large_quarry_comes_round_to_the_one_kind_with_room", 20, LargeQuarryTests::flushRound);
        TecGameTests.test("large_quarry_tries_a_full_output_less_often_and_hands_on_once_there_is_room", 300, LargeQuarryTests::flushBackOff);
        TecGameTests.test("large_quarry_leaves_a_station_whole_when_a_claim_holds_part_of_it", 40, LargeQuarryTests::stationClaimed);
        TecGameTests.test("large_quarry_digs_a_station_whole_and_pays_for_the_block_it_met", 40, LargeQuarryTests::stationWhole);
        TecGameTests.test("large_quarry_chooses_a_rectangle_never_its_own_chunk", 20, LargeQuarryTests::rectangle);
        TecGameTests.test("large_quarry_saved_halfway_through_a_chunk_goes_on_there", 40, LargeQuarryTests::reopened);
        TecGameTests.test("large_quarry_keeps_only_the_chunks_it_digs_next_loaded", 20, LargeQuarryTests::tickets);
        TecGameTests.test("large_quarry_has_a_chunk_ahead_loaded_off_the_thread_before_it_keeps_it", 20, LargeQuarryTests::ahead);
        TecGameTests.test("large_quarry_voids_what_its_filter_marks", 40, LargeQuarryTests::discard);
        TecGameTests.test("large_quarry_filter_voids_what_it_already_holds_and_done_says_what_is_left", 40, LargeQuarryTests::filterOnHeld);
        TecGameTests.test("large_quarry_walls_off_liquid_outside_and_takes_liquid_inside", 40, LargeQuarryTests::liquids);
        TecGameTests.test("large_quarry_sets_no_wall_in_another_ones_area_loaded_or_not", 40, LargeQuarryTests::othersArea);
        TecGameTests.test("large_quarry_takes_out_water_run_into_a_cleared_chunk_and_leaves_no_cobblestone", 40, LargeQuarryTests::ranIn);
        TecGameTests.test("large_quarry_stops_a_cave_mouth_one_cell_outside_and_leaves_the_open_air", 40, LargeQuarryTests::mouths);
        TecGameTests.test("large_quarry_takes_what_a_liquid_would_wash_away_out_of_a_cave_mouth_and_stops_it", 40, LargeQuarryTests::washedMouths);
        TecGameTests.test("large_quarry_leaves_the_air_under_a_branch_or_a_mushroom_cap_and_stops_a_mouth_under_a_tree", 40,
                LargeQuarryTests::underTrees);
        TecGameTests.test("large_quarry_seals_with_stone_under_silk_touch_and_fine_glass_set_in_creative", 40, LargeQuarryTests::seal);
        TecGameTests.test("large_quarry_leaves_the_air_under_a_build_over_its_rim_and_stops_a_mouth_under_the_grass", 40,
                LargeQuarryTests::underBuilds);
        TecGameTests.test("quarries_seal_with_a_data_packs_choice_or_their_dimensions_own_stone", 20, LargeQuarryTests::dimensionStone);
        TecGameTests.test("large_quarry_counts_natural_ice_as_ground_and_not_ice_bricks", 20, LargeQuarryTests::iceGround);
        TecGameTests.test("large_quarry_takes_sand_caught_falling_in_its_chunk", 40, LargeQuarryTests::falling);
        TecGameTests.test("large_quarry_works_out_plain_drops_once_and_rolls_the_rest", 40, LargeQuarryTests::plainDrops);
        TecGameTests.test("large_quarry_fills_the_chests_a_long_hopper_line_reaches_straight", 40, LargeQuarryTests::line);
        TecGameTests.test("large_quarry_takes_no_books_and_sets_its_drops_on_its_settings_tab", 40, LargeQuarryTests::drops);
        TecGameTests.test("large_quarry_is_a_part_of_its_own_under_the_quarry", 20, LargeQuarryTests::part);
        TecGameTests.test("large_quarry_keeps_what_it_holds_in_its_item_and_stands_any_explosion", 40, LargeQuarryTests::keeper);
        TecGameTests.test("large_quarry_is_listed_and_released_by_the_chunks_command", 20, LargeQuarryTests::command);
        TecGameTests.test("large_quarry_skips_a_chunk_past_the_world_border", 40, LargeQuarryTests::border);
        TecGameTests.test("large_quarry_leaves_a_cell_begun_when_the_world_border_is_drawn_in_over_it", 40, LargeQuarryTests::borderDrawnIn);
        TecGameTests.test("large_quarry_lets_go_a_chunk_looked_into_late_with_a_machine_in_it", 40, LargeQuarryTests::unseen);
        TecGameTests.test("large_quarry_shares_the_servers_time_between_all_of_them", 20, LargeQuarryTests::budget);
        TecGameTests.test("large_quarry_takes_fixed_item_frames_as_the_quarry_does", 40, LargeQuarryTests::frames);
        TecGameTests.test("large_quarry_puts_out_a_gate_whose_frame_it_digs", 40, LargeQuarryTests::gate);
        TecGameTests.test("large_quarry_puts_out_a_gate_half_in_its_area_and_leaves_the_frame_outside", 40, LargeQuarryTests::gateOnEdge);
    }

    private static LargeQuarryBlockEntity quarry(GameTestHelper helper, boolean chest) {
        if (chest) {
            helper.setBlock(AT.below(), Blocks.CHEST);
        }
        helper.setBlock(AT, TecBlocks.LARGE_QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        LargeQuarryBlockEntity quarry = helper.getBlockEntity(AT, LargeQuarryBlockEntity.class);
        quarry.setOwner(UUID.randomUUID());
        quarry.energy().set((int) quarry.energy().getCapacityAsLong());
        BlockPos corner = helper.absolutePos(CENTRE);
        quarry.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
        afterTest(helper, () -> helper.getLevel().setBlock(helper.absolutePos(AT), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        return quarry;
    }

    /** Fills cell {@code minX}.. (two by two, from z 2) three layers deep with {@code state}. */
    private static void fill(GameTestHelper helper, int minX, BlockState state) {
        for (int x = minX; x < minX + 2; x++) {
            for (int z = 2; z < 4; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(new BlockPos(x, y, z), state);
                }
            }
        }
    }

    private static boolean emptied(GameTestHelper helper, int minX, BlockPos... except) {
        for (int x = minX; x < minX + 2; x++) {
            for (int z = 2; z < 4; z++) {
                for (int y = 1; y <= 3; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!List.of(except).contains(pos) && !helper.getBlockState(pos).isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static int standing(GameTestHelper helper, int minX) {
        int left = 0;
        for (int x = minX; x < minX + 2; x++) {
            for (int z = 2; z < 4; z++) {
                for (int y = 1; y <= 3; y++) {
                    if (!helper.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        left++;
                    }
                }
            }
        }
        return left;
    }

    private static void tick(GameTestHelper helper, LargeQuarryBlockEntity quarry, int ticks) {
        ServerLevel level = helper.getLevel();
        for (int i = 0; i < ticks; i++) {
            LargeQuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        }
    }

    private static ChestBlockEntity chest(GameTestHelper helper) {
        return helper.getBlockEntity(AT.below(), ChestBlockEntity.class);
    }

    /**
     * A lit gate to the Nether set up in the east cell and the one south of it (x 4, z 2 to 5, y 1 to 5): a frame of ten
     * obsidian, no corners, round six cells of portal, which are returned. A grid five layers deep holds all of it.
     */
    static List<BlockPos> litGate(GameTestHelper helper) {
        for (int z = 3; z <= 4; z++) {
            helper.setBlock(new BlockPos(4, 1, z), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(4, 5, z), Blocks.OBSIDIAN);
        }
        for (int y = 2; y <= 4; y++) {
            helper.setBlock(new BlockPos(4, y, 2), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(4, y, 5), Blocks.OBSIDIAN);
        }
        List<BlockPos> gate = new java.util.ArrayList<>();
        for (int y = 2; y <= 4; y++) {
            for (int z = 3; z <= 4; z++) {
                BlockPos pos = new BlockPos(4, y, z);
                helper.setBlock(pos, Blocks.NETHER_PORTAL.defaultBlockState().setValue(net.minecraft.world.level.block.NetherPortalBlock.AXIS,
                        Direction.Axis.Z));
                gate.add(pos);
            }
        }
        return gate;
    }

    /**
     * A lit gate standing in two cells it digs: the frame is dug as any block and taken in, and the gate itself - which no
     * tool breaks, so it is passed as bedrock is - goes out, as it does when a player breaks its frame (the user,
     * 2026-12-22, with a picture of a gate left lit in a dug pit, its frame gone).
     */
    static void gate(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        BlockPos corner = helper.absolutePos(CENTRE);
        quarry.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 5);
        List<BlockPos> gate = litGate(helper);
        check(helper, gate.stream().allMatch(pos -> helper.getBlockState(pos).is(Blocks.NETHER_PORTAL)), "the gate is lit");
        check(helper, quarry.choose(EAST, true) && quarry.choose(EAST + LargeQuarryBlockEntity.SIDE, true) && quarry.start(), "started");
        tick(helper, quarry, 3);
        long lit = gate.stream().filter(pos -> helper.getBlockState(pos).is(Blocks.NETHER_PORTAL)).count();
        check(helper, lit == 0, "the gate goes out with its frame: " + lit + " of its six cells still lit");
        long obsidian = quarry.held().getLong(ItemResource.of(Items.OBSIDIAN)) + countIn(chest(helper), Items.OBSIDIAN);
        check(helper, obsidian == 10, "its frame taken in: " + obsidian + " obsidian of 10");
        helper.succeed();
    }

    /**
     * The same gate with only its north half in the area: the half of the frame in the cell is dug and taken in, the
     * whole gate goes out - the cells outside the area too, by the game's own telling - and the frame outside stands.
     * (Where the gate was outside the area, under the frame's top, is then an opening under a roof on the rim: stopped
     * as any such is, by the cave mouths' rule.)
     */
    static void gateOnEdge(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        BlockPos corner = helper.absolutePos(CENTRE);
        quarry.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 5);
        List<BlockPos> gate = litGate(helper);
        check(helper, gate.stream().allMatch(pos -> helper.getBlockState(pos).is(Blocks.NETHER_PORTAL)), "the gate is lit");
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 3);
        long lit = gate.stream().filter(pos -> helper.getBlockState(pos).is(Blocks.NETHER_PORTAL)).count();
        long open = gate.stream().filter(pos -> pos.getZ() == 3 && helper.getBlockState(pos).isAir()).count();
        check(helper, lit == 0 && open == 3, "the whole gate goes out, its cells in the area open: " + lit + " lit, " + open + " open");
        long obsidian = quarry.held().getLong(ItemResource.of(Items.OBSIDIAN)) + countIn(chest(helper), Items.OBSIDIAN);
        check(helper, obsidian == 5, "the half of the frame in its cell taken in: " + obsidian + " obsidian of 5");
        int standing = 0;
        for (BlockPos frame : List.of(new BlockPos(4, 1, 4), new BlockPos(4, 5, 4), new BlockPos(4, 2, 5), new BlockPos(4, 3, 5), new BlockPos(4, 4, 5))) {
            standing += helper.getBlockState(frame).is(Blocks.OBSIDIAN) ? 1 : 0;
        }
        check(helper, standing == 5, "the frame outside its area stands: " + standing + " of 5");
        helper.succeed();
    }

    /**
     * Both cells cleared in its first tick - the Quarry takes twelve ticks a cell - one after the other, a chest in one
     * broken with what it held taken in, bedrock left; the next tick all of it is in the chest under it, and it is done.
     */
    static void clears(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        BlockPos bedrock = new BlockPos(4, 1, 2);
        helper.setBlock(bedrock, Blocks.BEDROCK);
        BlockPos box = new BlockPos(1, 2, 3);
        helper.setBlock(box, Blocks.CHEST);
        helper.getBlockEntity(box, ChestBlockEntity.class).setItem(4, new ItemStack(Items.DIAMOND, 5));
        check(helper, !quarry.choose(LargeQuarryBlockEntity.CENTRE, true), "its own cell is never chosen");
        check(helper, quarry.choose(EAST, true) && quarry.choose(WEST, true), "the cells either side are chosen");
        check(helper, quarry.start(), "it starts");
        tick(helper, quarry, 1);
        check(helper, emptied(helper, 4, bedrock) && emptied(helper, 0) && helper.getBlockState(bedrock).is(Blocks.BEDROCK),
                "both cells cleared in one tick, bedrock left: " + standing(helper, 4) + " and " + standing(helper, 0) + " standing");
        check(helper, quarry.cleared(EAST) && quarry.cleared(WEST), "both cells marked cleared");
        tick(helper, quarry, 1);
        ChestBlockEntity chest = chest(helper);
        check(helper, countIn(chest, Items.COBBLESTONE) == 22 && countIn(chest, Items.DIAMOND) == 5 && countIn(chest, Items.CHEST) == 1,
                "the next tick all of it is in the chest: " + countIn(chest, Items.COBBLESTONE) + " cobblestone, " + countIn(chest, Items.DIAMOND)
                        + " diamonds, " + countIn(chest, Items.CHEST) + " chest");
        check(helper, quarry.heldCount() == 0 && quarry.machineStatus() == TecStatus.CLEARED && !quarry.started(),
                "it holds nothing back and is done: " + quarry.heldCount() + ", " + quarry.machineStatus());
        check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(helper.absolutePos(BlockPos.ZERO),
                        helper.absolutePos(new BlockPos(6, 9, 6)))).isEmpty(),
                "nothing dropped on the ground");
        helper.succeed();
    }

    /**
     * At its own cell's corner, an Energy Cable (a block with no block entity) set against it in the one cell it digs and a
     * barrel in the other are left where they are; the cable a block further on is dug, as everything else of the cells is.
     */
    static void leavesWhatServesIt(GameTestHelper helper) {
        BlockPos at = AT.east(); // its own cell is x 2 and 3, z 2 and 3: the next ones begin right beside it, east and north
        BlockPos cable = at.east();
        BlockPos barrel = at.north();
        helper.setBlock(at, TecBlocks.LARGE_QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        LargeQuarryBlockEntity quarry = helper.getBlockEntity(at, LargeQuarryBlockEntity.class);
        quarry.setOwner(UUID.randomUUID());
        quarry.energy().set((int) quarry.energy().getCapacityAsLong());
        BlockPos corner = helper.absolutePos(CENTRE);
        quarry.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
        afterTest(helper, () -> helper.getLevel().setBlock(helper.absolutePos(at), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        helper.setBlock(at.below(), Blocks.CHEST);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        helper.setBlock(barrel.above(), Blocks.STONE);
        helper.setBlock(barrel, Blocks.BARREL);
        helper.setBlock(cable, ModBlocks.ENERGY_CABLE.get());
        helper.setBlock(cable.east(), ModBlocks.ENERGY_CABLE.get());
        check(helper, quarry.choose(EAST, true) && quarry.choose(LargeQuarryBlockEntity.CENTRE - LargeQuarryBlockEntity.SIDE, true), "the cells east and north of it are chosen");
        check(helper, quarry.start(), "it starts");
        tick(helper, quarry, 4);
        check(helper, quarry.machineStatus() == TecStatus.CLEARED, "it has dug both: " + quarry.machineStatus());
        check(helper, helper.getBlockState(cable).is(ModBlocks.ENERGY_CABLE.get()), "the cable set against it is left: " + helper.getBlockState(cable));
        check(helper, helper.getBlockState(barrel).is(Blocks.BARREL) && helper.getBlockState(barrel.above()).isAir(),
                "the barrel set against it is left, the stone over that dug: " + helper.getBlockState(barrel));
        check(helper, emptied(helper, 4, cable), "the rest of the cell is dug, the next cable with it");
        check(helper, countIn(helper.getBlockEntity(at.below(), ChestBlockEntity.class), ModBlocks.ENERGY_CABLE.get().asItem()) == 1,
                "the one cable dug is in the chest");
        helper.succeed();
    }

    /**
     * With nowhere to put it, it keeps all it digs; its store filled, as a world saved so brings it back, it waits and digs
     * nothing; a chest set under it takes what it can, and it goes on.
     */
    static void keeps(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, false);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started on the east cell");
        tick(helper, quarry, 2);
        check(helper, emptied(helper, 4) && quarry.heldCount() == 12 && quarry.machineStatus() == TecStatus.CLEARED,
                "with nowhere to put it, it keeps all twelve: " + quarry.heldCount() + ", " + quarry.machineStatus());
        // its store full, as a saved world brings it back
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        CompoundTag saved = quarry.saveWithoutMetadata(registries);
        CompoundTag full = new CompoundTag();
        full.put("resource", ItemResource.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), ItemResource.of(Items.COBBLESTONE))
                .getOrThrow());
        full.putLong("count", LargeQuarryBlockEntity.BUFFER_ITEMS);
        ListTag held = new ListTag();
        held.add(full);
        saved.put("held", held);
        quarry.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        check(helper, quarry.heldCount() == LargeQuarryBlockEntity.BUFFER_ITEMS && quarry.choose(WEST, true) && quarry.start(),
                "its store full, the west cell chosen, started: " + quarry.heldCount());
        tick(helper, quarry, 3);
        check(helper, standing(helper, 0) == 12 && quarry.machineStatus() == TecStatus.NO_OUTPUT,
                "full, with nowhere to put it, it digs nothing and says so: " + standing(helper, 0) + ", " + quarry.machineStatus());
        helper.setBlock(AT.below(), Blocks.CHEST);
        // its last try with nowhere to put things waits a hopper's beat: the rest as the game's ticks go
        helper.startSequence()
                .thenWaitUntil(() -> {
                    check(helper, countIn(chest(helper), Items.COBBLESTONE) == 27 * 64, "a chest under it takes all it can: "
                            + countIn(chest(helper), Items.COBBLESTONE));
                    check(helper, emptied(helper, 0), "and it goes on: " + standing(helper, 0) + " standing, " + quarry.machineStatus());
                })
                .thenSucceed();
    }

    /**
     * Things with data of their own held back (each a kind apart: a filled shulker box, a named stone) stop it at
     * MAX_DATA_KINDS kinds, as its store full does, however few they are (the review of 2026-12-05: a base of filled
     * shulker boxes dug with nowhere to put them made a save too big to load); one kind fewer, it digs on.
     */
    /** Twenty kinds, each a stack's worth of room or less: the order it holds them in. */
    private static final List<net.minecraft.world.item.Item> TWENTY = List.of(Items.COBBLESTONE, Items.DIRT, Items.GRAVEL, Items.SAND,
            Items.ANDESITE, Items.DIORITE, Items.GRANITE, Items.TUFF, Items.COBBLED_DEEPSLATE, Items.CALCITE, Items.CLAY_BALL, Items.FLINT,
            Items.COAL, Items.RAW_IRON, Items.RAW_COPPER, Items.RAW_GOLD, Items.REDSTONE, Items.LAPIS_LAZULI, Items.DIAMOND, Items.EMERALD);

    /** {@code quarry} made to hold one of each of {@code kinds}, in that order, and nothing else. */
    private static void hold(GameTestHelper helper, LargeQuarryBlockEntity quarry, List<net.minecraft.world.item.Item> kinds) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = quarry.saveWithoutMetadata(registries);
        ListTag held = new ListTag();
        for (net.minecraft.world.item.Item item : kinds) {
            CompoundTag kind = new CompoundTag();
            kind.put("resource", ItemResource.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), ItemResource.of(item)).getOrThrow());
            kind.putLong("count", 1);
            held.add(kind);
        }
        saved.put("held", held);
        quarry.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
    }

    /** How many kinds of {@link #TWENTY} the chest under it holds. */
    private static int kindsIn(GameTestHelper helper) {
        int found = 0;
        for (net.minecraft.world.item.Item item : TWENTY) {
            if (countIn(chest(helper), item) > 0) {
                found++;
            }
        }
        return found;
    }

    /**
     * What it holds handed on sixteen kinds a time, the rest at the next (the review of 2026-12-05: a full chest tried
     * with sixty kinds took most of a millisecond each beat, and twenty quarries tried theirs in one tick): twenty kinds
     * held over an empty chest, the first handing on puts sixteen in, the next the other four.
     */
    static void flushKinds(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        hold(helper, quarry, TWENTY);
        check(helper, quarry.heldCount() == 20, "holding twenty kinds: " + quarry.heldCount());
        tick(helper, quarry, 1);
        check(helper, kindsIn(helper) == 16 && quarry.heldCount() == 4, "sixteen kinds handed on at once: " + kindsIn(helper) + ", " + quarry.heldCount() + " held");
        tick(helper, quarry, 1);
        check(helper, kindsIn(helper) == 20 && quarry.heldCount() == 0, "the other four next: " + kindsIn(helper) + ", " + quarry.heldCount() + " held");
        helper.succeed();
    }

    /**
     * The kinds it tries come round: a chest with room for one emerald alone (its twentieth kind), the first handing on
     * tries the first sixteen and puts nothing in; a tick on, the next comes to the emerald.
     */
    static void flushRound(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        ChestBlockEntity chest = chest(helper);
        for (int slot = 0; slot < chest.getContainerSize() - 1; slot++) {
            chest.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        chest.setItem(chest.getContainerSize() - 1, new ItemStack(Items.EMERALD, 63));
        hold(helper, quarry, TWENTY);
        tick(helper, quarry, 1);
        check(helper, quarry.heldCount() == 20, "the first sixteen kinds find no room: " + quarry.heldCount());
        helper.runAfterDelay(3, () -> {
            check(helper, quarry.heldCount() == 19 && countIn(chest, Items.EMERALD) == 64 && quarry.held().getLong(ItemResource.of(Items.EMERALD)) == 0,
                    "the emerald put in a tick on: " + quarry.heldCount() + " held, " + countIn(chest, Items.EMERALD) + " emeralds");
            helper.succeed();
        });
    }

    /**
     * Every kind tried and none taken, it tries less often - a beat later, then twice as long each time, up to a little
     * over three seconds - and once the chest has room it hands on within that.
     */
    static void flushBackOff(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        ChestBlockEntity chest = chest(helper);
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        hold(helper, quarry, TWENTY.subList(0, 3));
        helper.runAfterDelay(150, () -> {
            check(helper, quarry.heldCount() == 3, "no room for a while: all three held: " + quarry.heldCount());
            chest.clearContent();
        });
        helper.runAfterDelay(150 + 64 + 8 + 2, () -> {
            check(helper, quarry.heldCount() == 0 && countIn(chest, Items.COBBLESTONE) == 1 && countIn(chest, Items.GRAVEL) == 1,
                    "room made, all three handed on within the longest wait: " + quarry.heldCount());
            helper.succeed();
        });
    }

    static void dataKinds(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, false);
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        CompoundTag base = quarry.saveWithoutMetadata(registries);
        java.util.function.IntFunction<CompoundTag> holding = kinds -> {
            CompoundTag saved = base.copy();
            ListTag held = new ListTag();
            for (int i = 0; i < kinds; i++) {
                CompoundTag kind = new CompoundTag();
                ItemResource named = ItemResource.of(Items.COBBLESTONE, net.minecraft.core.component.DataComponentPatch.builder()
                        .set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("stone " + i)).build());
                kind.put("resource", ItemResource.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), named).getOrThrow());
                kind.putLong("count", 1);
                held.add(kind);
            }
            saved.put("held", held);
            return saved;
        };
        quarry.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, holding.apply(LargeQuarryBlockEntity.MAX_DATA_KINDS)));
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        check(helper, quarry.heldCount() == LargeQuarryBlockEntity.MAX_DATA_KINDS && quarry.choose(WEST, true) && quarry.start(),
                "holding 64 named stones, the west cell chosen, started: " + quarry.heldCount());
        tick(helper, quarry, 3);
        check(helper, standing(helper, 0) == 12 && quarry.machineStatus() == TecStatus.NO_OUTPUT,
                "64 kinds with data held, it digs nothing and says so: " + standing(helper, 0) + ", " + quarry.machineStatus());
        quarry.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, holding.apply(LargeQuarryBlockEntity.MAX_DATA_KINDS - 1)));
        check(helper, quarry.choose(WEST, true) && quarry.start(), "one kind fewer, started again");
        tick(helper, quarry, 3);
        check(helper, emptied(helper, 0) && quarry.heldCount() == LargeQuarryBlockEntity.MAX_DATA_KINDS - 1 + 12,
                "it digs on, its cobblestone held as one plain kind: " + standing(helper, 0) + " standing, " + quarry.heldCount());
        helper.succeed();
    }

    /**
     * A Ropeway Station standing in the cell it digs, met at its top: its foot is dug with it and its frame goes with the
     * foot, so the station and what it held are taken in - and the block it met is paid for, as any block dug. (Its
     * frame gone by the time its own change was asked, air into air, was read as a change refused: the station taken in
     * for nothing. Seen 2026-12-26, when the Quarry took this one for its model.)
     */
    static void stationWhole(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        BlockPos foot = new BlockPos(0, 1, 2);
        RopewayTests.station(helper, foot);
        helper.getBlockEntity(foot, dev.nooktech.ropeway.RopewayStationBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 7));
        long power = quarry.energyStored();
        check(helper, quarry.choose(WEST, true) && quarry.start(), "started on the west cell");
        tick(helper, quarry, 3);
        long spent = power - quarry.energyStored();
        long one = quarry.cost(TecBlocks.ROPEWAY_STATION.get().defaultBlockState().getDestroySpeed(helper.getLevel(), helper.absolutePos(foot)));
        long stations = countIn(chest(helper), TecItems.ROPEWAY_STATION.get()) + quarry.held().object2LongEntrySet().stream()
                .filter(entry -> entry.getKey().getItem() == TecItems.ROPEWAY_STATION.get()).mapToLong(entry -> entry.getLongValue()).sum();
        long held = countIn(chest(helper), Items.COBBLESTONE) + quarry.held().getLong(ItemResource.of(Items.COBBLESTONE));
        check(helper, emptied(helper, 0), "the whole station is dug: " + standing(helper, 0) + " standing");
        check(helper, stations == 1 && held == 7, "the station and what it held taken in: " + stations + " and " + held);
        check(helper, one > 0 && spent == one, "paid for as the one block it met: " + spent + " FE for " + one);
        helper.succeed();
    }

    /**
     * A Ropeway Station in the cell it digs with only its top in a claim divided by height (the review of 2026-12-05: its
     * middle broken, the whole station came down): it digs the rest of the cell and leaves the whole station standing.
     */
    static void stationClaimed(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        BlockPos foot = new BlockPos(0, 1, 2);
        RopewayTests.station(helper, foot);
        BlockPos top = helper.absolutePos(foot.above(2));
        java.util.function.Consumer<net.neoforged.neoforge.event.level.block.BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(top)) {
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, claim);
        try {
            check(helper, quarry.choose(WEST, true) && quarry.start(), "started on the west cell");
            tick(helper, quarry, 3);
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(claim);
        }
        check(helper, emptied(helper, 0, foot, foot.above(), foot.above(2)), "the rest of the cell dug: " + standing(helper, 0) + " standing");
        for (int part = 0; part < dev.nooktech.ropeway.RopewayStationBlock.HEIGHT; part++) {
            BlockState state = helper.getBlockState(foot.above(part));
            check(helper, state.is(TecBlocks.ROPEWAY_STATION.get()) && state.getValue(dev.nooktech.ropeway.RopewayStationBlock.PART) == part,
                    "the station left whole: " + part + " " + state);
        }
        helper.succeed();
    }

    /** A rectangle of its map chosen with one press, its own chunk left out; one chunk let go; all on and all off. */
    static void rectangle(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, false);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        quarry.setOwner(player.getUUID());
        LargeQuarryMenu menu = LargeQuarryMenu.server(0, player.getInventory(), quarry, "", true);
        int side = LargeQuarryBlockEntity.SIDE;
        int c = LargeQuarryBlockEntity.CENTRE;
        check(helper, menu.clickMenuButton(player, LargeQuarryMenu.rect(c + 2 + 2 * side, c - 2 - 2 * side, true)), "a five by five rectangle chosen");
        check(helper, quarry.chosenCount() == 24 && !quarry.chosen(c) && quarry.chosen(c - 2 - 2 * side) && quarry.chosen(c + 2 + 2 * side),
                "its 24 chunks, never its own: " + quarry.chosenCount());
        check(helper, menu.clickMenuButton(player, LargeQuarryMenu.rect(c + 1, c + 1, false)) && quarry.chosenCount() == 23 && !quarry.chosen(c + 1),
                "a click lets one go: " + quarry.chosenCount());
        check(helper, !menu.clickMenuButton(player, LargeQuarryMenu.rect(c, c, true)), "its own chunk alone is never chosen");
        check(helper, menu.clickMenuButton(player, LargeQuarryMenu.ALL_ON) && quarry.chosenCount() == LargeQuarryBlockEntity.CELLS - 1,
                "all on: " + quarry.chosenCount());
        check(helper, menu.clickMenuButton(player, LargeQuarryMenu.ALL_OFF) && quarry.chosenCount() == 0, "all off: " + quarry.chosenCount());
        ServerPlayer other = TecGameTests.serverPlayer(helper);
        check(helper, !menu.clickMenuButton(other, LargeQuarryMenu.rect(c + 1, c + 1, true)) && quarry.chosenCount() == 0, "only its owner may");
        RedstoneMode mode = quarry.redstoneMode();
        check(helper, !menu.clickMenuButton(other, LargeQuarryMenu.BUTTON_REDSTONE) && quarry.redstoneMode() == mode,
                "nor set its redstone mode, which could hold its whole dig: " + quarry.redstoneMode());
        check(helper, menu.clickMenuButton(player, LargeQuarryMenu.BUTTON_REDSTONE) && quarry.redstoneMode() != mode, "its owner sets it");
        helper.succeed();
    }

    /** Short of power halfway through the west cell, saved and loaded into a new block entity, it goes on and clears both. */
    static void reopened(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(EAST, true) && quarry.choose(WEST, true), "both chosen");
        int stone = quarry.cost(1.5F);
        quarry.energy().set(5 * stone);
        check(helper, quarry.start(), "started");
        tick(helper, quarry, 1);
        int dug = 24 - standing(helper, 0) - standing(helper, 4);
        check(helper, dug == 5 && quarry.machineStatus() == TecStatus.NO_POWER, "five stones' power digs five: " + dug + ", " + quarry.machineStatus());
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        LargeQuarryBlockEntity reopened = new LargeQuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
        reopened.setLevel(level);
        reopened.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, quarry.saveWithoutMetadata(registries)));
        BlockPos corner = helper.absolutePos(CENTRE);
        reopened.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
        check(helper, reopened.started() && reopened.workingCell() == quarry.workingCell() && reopened.layer() == quarry.layer(),
                "reopened where it stood: cell " + reopened.workingCell() + ", layer " + reopened.layer());
        reopened.energy().set((int) reopened.energy().getCapacityAsLong());
        tick(helper, reopened, 2);
        check(helper, emptied(helper, 0) && emptied(helper, 4) && reopened.cleared(EAST) && reopened.cleared(WEST),
                "and it clears both: " + standing(helper, 0) + " and " + standing(helper, 4) + " standing");
        helper.succeed();
    }

    /** However many chunks are chosen, it would keep only its own, the one it digs and the next two loaded. */
    static void tickets(GameTestHelper helper) {
        helper.setBlock(AT, TecBlocks.LARGE_QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        LargeQuarryBlockEntity quarry = helper.getBlockEntity(AT, LargeQuarryBlockEntity.class);
        quarry.setOwner(UUID.randomUUID());
        afterTest(helper, () -> helper.getLevel().setBlock(helper.absolutePos(AT), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        check(helper, quarry.chooseAll(), "every chunk of its map chosen");
        LongSet wanted = quarry.ticketsWanted();
        ChunkPos own = ChunkPos.containing(quarry.getBlockPos());
        check(helper, wanted.size() == 1 + LargeQuarryBlockEntity.LOOKAHEAD && wanted.contains(own.pack()),
                "of " + quarry.chosenCount() + " chosen it would keep its own and the next " + LargeQuarryBlockEntity.LOOKAHEAD + ": " + wanted.size());
        helper.succeed();
    }

    /**
     * A chunk it will dig soon, not loaded yet, is not forced there and then - NeoForge's forcing loads (or makes) it on the
     * server thread at once, up to ten milliseconds a chunk with twenty Large Quarries at work (measured 2026-12-05) - but
     * asked to load off the thread with a ticket of its own, and kept once it is in. (Brought in here by the test: a test
     * server runs its ticks too fast to wait for a new chunk to be made.)
     */
    static void ahead(GameTestHelper helper) {
        helper.setBlock(AT, TecBlocks.LARGE_QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        LargeQuarryBlockEntity quarry = helper.getBlockEntity(AT, LargeQuarryBlockEntity.class);
        quarry.setOwner(UUID.randomUUID());
        afterTest(helper, () -> helper.getLevel().setBlock(helper.absolutePos(AT), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        ServerLevel level = helper.getLevel();
        ChunkPos far = ChunkPos.containing(helper.absolutePos(AT).offset(-40_000, 0, 40_000));
        check(helper, level.getChunkSource().getChunkNow(far.x(), far.z()) == null, "the chunk far off not loaded");
        LongSet wanted = new LongOpenHashSet();
        wanted.add(far.pack());
        quarry.keepOnly(wanted);
        check(helper, !quarry.keeps(far) && level.getChunkSource().getChunkNow(far.x(), far.z()) == null,
                "asked for, it is neither kept nor loaded there and then");
        check(helper, level.getDataStorage().computeIfAbsent(TicketStorage.TYPE).getTickets(far.pack()).stream()
                .anyMatch(ticket -> ticket.getType() == Quarries.AHEAD.get()), "but asked to load");
        quarry.keepOnly(wanted);
        check(helper, !quarry.keeps(far), "and not kept while it is not in");
        level.getChunk(far.x(), far.z());
        quarry.keepOnly(wanted);
        check(helper, quarry.keeps(far) && quarry.keptCount() == 1, "in, it is kept: " + quarry.keptCount());
        quarry.keepOnly(new LongOpenHashSet());
        check(helper, quarry.keptCount() == 0, "and let go: " + quarry.keptCount());
        helper.succeed();
    }

    /**
     * As the Quarry's (QuarryTests#filterOnHeld; the user, 2026-12-22): with nowhere to send it, it keeps a cell's
     * cobblestone and coal and says how many under Done - not while a redstone signal holds them; cobblestone marked then,
     * what it held of it is gone - a named stone with it, a kind with data of its own no longer counted - and the coal stays.
     */
    static void filterOnHeld(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, false);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.COAL_ORE);
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        ItemResource stone = ItemResource.of(Items.COBBLESTONE);
        ItemResource coal = ItemResource.of(Items.COAL);
        long cobble = quarry.held().getLong(stone);
        check(helper, emptied(helper, 4) && cobble > 0 && quarry.held().getLong(coal) == 1 && quarry.heldCount() == cobble + 1,
                "what it dug kept in it: " + quarry.held() + ", " + quarry.heldCount() + " in all");
        check(helper, quarry.machineStatus() == TecStatus.CLEARED
                && dev.nooktech.quarry.QuarryBlockEntity.stillHolds(quarry.machineStatus(), quarry.heldCount()) != null,
                "Done, and it says what it still holds: " + quarry.machineStatus());
        RedstoneMode mode = quarry.redstoneMode();
        check(helper, quarry.unsent() == cobble + 1, "all it holds it could not hand on: " + quarry.unsent());
        quarry.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        check(helper, quarry.unsent() == 0 && quarry.heldCount() == cobble + 1, "stopped by redstone, what it holds is held by that: " + quarry.unsent());
        quarry.setRedstoneMode(mode);
        quarry.discard().setItem(0, new ItemStack(Items.COBBLESTONE));
        check(helper, quarry.held().getLong(stone) == 0 && quarry.held().getLong(coal) == 1 && quarry.heldCount() == 1,
                "cobblestone marked: what it held of it is voided, the coal stays: " + quarry.held());
        // named stones, each a kind with data of its own, are voided with the plain and counted no more
        var registries = helper.getLevel().registryAccess();
        quarry.discard().setItem(0, ItemStack.EMPTY);
        CompoundTag saved = quarry.saveWithoutMetadata(registries);
        ListTag named = new ListTag();
        for (int i = 0; i < 3; i++) {
            CompoundTag kind = new CompoundTag();
            kind.put("resource", ItemResource.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), ItemResource.of(Items.COBBLESTONE,
                    net.minecraft.core.component.DataComponentPatch.builder().set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                            net.minecraft.network.chat.Component.literal("stone " + i)).build())).getOrThrow());
            kind.putLong("count", 2);
            named.add(kind);
        }
        CompoundTag plain = new CompoundTag();
        plain.put("resource", ItemResource.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), coal).getOrThrow());
        plain.putLong("count", 5);
        named.add(plain);
        saved.put("held", named);
        quarry.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        check(helper, quarry.heldCount() == 11 && quarry.dataKinds() == 3, "three named stones, two of each, and five coal held: " + quarry.heldCount()
                + ", " + quarry.dataKinds() + " kinds with data");
        quarry.discard().setItem(0, new ItemStack(Items.COBBLESTONE));
        check(helper, quarry.heldCount() == 5 && quarry.dataKinds() == 0 && quarry.held().getLong(coal) == 5 && quarry.held().size() == 1,
                "cobblestone marked: the named stones voided and counted no more, the coal stays: " + quarry.held() + ", " + quarry.dataKinds());
        helper.succeed();
    }

    static void discard(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.COAL_ORE);
        quarry.discard().setItem(0, new ItemStack(Items.COBBLESTONE));
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        check(helper, emptied(helper, 4) && countIn(chest(helper), Items.COBBLESTONE) == 0 && countIn(chest(helper), Items.COAL) == 1,
                "the cobblestone voided, the coal kept: " + countIn(chest(helper), Items.COBBLESTONE) + ", " + countIn(chest(helper), Items.COAL));
        helper.succeed();
    }

    /**
     * A fixed item frame, and a fixed and invulnerable one, taken in with what they show, as the Quarry takes them (the
     * user, 2026-11-19: 「固定された額縁もきれいに回収できる方が良いと思います」): no blow takes one down, and with its block dug it hung
     * over the pit for good (the review of 2026-12-14).
     */
    static void frames(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        ServerLevel level = helper.getLevel();
        for (int x = 4; x < 6; x++) {
            for (int z = 2; z < 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        BlockPos fixedAt = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos sealedAt = helper.absolutePos(new BlockPos(5, 2, 2));
        var commands = level.getServer().getCommands();
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        commands.performPrefixedCommand(source, "summon minecraft:item_frame " + fixedAt.getX() + " " + fixedAt.getY() + " " + fixedAt.getZ()
                + " {Facing:1b,Fixed:1b,Item:{id:\"minecraft:book\",count:1}}");
        commands.performPrefixedCommand(source, "summon minecraft:item_frame " + sealedAt.getX() + " " + sealedAt.getY() + " " + sealedAt.getZ()
                + " {Facing:1b,Fixed:1b,Invulnerable:1b,Item:{id:\"minecraft:paper\",count:1}}");
        var frames = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, AABB.encapsulatingFullBlocks(fixedAt, sealedAt));
        afterTest(helper, () -> frames.forEach(net.minecraft.world.entity.Entity::discard));
        check(helper, frames.size() == 2, "two fixed frames are set: " + frames.size());
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 3);
        ChestBlockEntity chest = chest(helper);
        check(helper, emptied(helper, 4) && frames.stream().noneMatch(net.minecraft.world.entity.Entity::isAlive), "the cell cleared, no frame left over it");
        check(helper, countIn(chest, Items.ITEM_FRAME) == 2 && countIn(chest, Items.BOOK) == 1 && countIn(chest, Items.PAPER) == 1,
                "both frames in, the book and the paper with them: " + countIn(chest, Items.ITEM_FRAME) + ", " + countIn(chest, Items.BOOK) + ", "
                        + countIn(chest, Items.PAPER));
        helper.succeed();
    }

    /** Water just outside the east cell walled off with cobblestone; water inside taken out, the hole left clean. */
    static void liquids(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        BlockPos inside = new BlockPos(5, 3, 3);
        BlockPos outside = new BlockPos(6, 3, 3);
        helper.setBlock(inside, Blocks.WATER);
        helper.setBlock(outside, Blocks.WATER);
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 1);
        check(helper, emptied(helper, 4) && helper.getBlockState(outside).is(Blocks.COBBLESTONE),
                "the hole clean, the water outside walled off: " + standing(helper, 4) + " standing, outside " + helper.getBlockState(outside));
        helper.succeed();
    }

    /**
     * Liquid just outside its area, in another Large Quarry's - one far off and not loaded, known only by the dimension's
     * index of areas (the review of 2026-12-05: a finished one far off had let its chunks go, and one dug beside it walled
     * its pit with pillars): no wall set there. One kept in the index where none stands any more is forgotten, and walls
     * are set again. Its own area is in the index once it has ticked, and out of it once it is broken.
     */
    static void othersArea(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        ServerLevel level = helper.getLevel();
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        BlockPos outside = new BlockPos(6, 3, 3);
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.WATER);
        helper.setBlock(outside, Blocks.WATER);
        BlockPos far = helper.absolutePos(AT).offset(40_000, 0, 40_000);
        BlockPos gone = helper.absolutePos(new BlockPos(0, 1, 0));
        BlockPos there = helper.absolutePos(outside);
        java.util.BitSet one = new java.util.BitSet();
        one.set(0);
        dev.nooktech.quarry.LargeQuarryAreas areas = dev.nooktech.quarry.LargeQuarryAreas.of(level);
        afterTest(helper, () -> {
            areas.remove(far);
            areas.remove(gone);
        });
        check(helper, !level.isLoaded(far), "the other quarry's place not loaded");
        areas.put(far, there.getX(), there.getZ(), 2, one); // its first cell the two by two the water outside stands in
        check(helper, quarry.anotherDigsForTest(there), "its area known, loaded or not");
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 1);
        check(helper, areas.has(quarry.getBlockPos()), "its own area indexed as it ticked");
        check(helper, emptied(helper, 4) && helper.getBlockState(outside).is(Blocks.WATER),
                "the hole clean, the water in the other's area not walled: " + standing(helper, 4) + " standing, outside " + helper.getBlockState(outside));
        areas.remove(far);
        areas.put(gone, there.getX(), there.getZ(), 2, one); // kept at a loaded place where no Large Quarry stands
        check(helper, !quarry.anotherDigsForTest(there) && !areas.has(gone), "one gone from where it stood forgotten");
        helper.destroyBlock(AT);
        check(helper, !areas.has(helper.absolutePos(AT)), "broken, its own area out of the index");
        helper.succeed();
    }

    /** Whether the cell at ({@code minX}, {@code minZ}), two by two and three layers deep, is all air; else what stands in it. */
    private static String leftIn(GameTestHelper helper, int minX, int minZ) {
        StringBuilder left = new StringBuilder();
        for (int x = minX; x < minX + 2; x++) {
            for (int z = minZ; z < minZ + 2; z++) {
                for (int y = 1; y <= 3; y++) {
                    BlockState state = helper.getBlockState(new BlockPos(x, y, z));
                    if (!state.isAir()) {
                        left.append(' ').append(x).append(',').append(y).append(',').append(z).append('=').append(state.getBlock().getDescriptionId());
                    }
                }
            }
        }
        return left.toString();
    }

    /**
     * Water run into a cleared chunk from the one beside it not yet dug - as a spring the world left waiting starts when
     * the quarry's tickets load that chunk - is taken out, never walled off: the east cell cleared, a fall of water set in
     * it against the cell north of it, that cell chosen and dug; both left clean, no cobblestone, the rounds over them done.
     * Until 2026-12-03 digging the next cell walled such a fall off as liquid outside its own chunk, and the cobblestone
     * stood in the hole, in a chunk already cleared (a 33 x 33 dig: pillars up to 109 blocks high on the chunks' edges).
     */
    static void ranIn(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        int north = EAST - LargeQuarryBlockEntity.SIDE;
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        for (int x = 4; x < 6; x++) {
            for (int z = 0; z < 2; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started on the east cell");
        tick(helper, quarry, 2);
        check(helper, leftIn(helper, 4, 2).isEmpty() && quarry.cleared(EAST) && quarry.machineStatus() == TecStatus.CLEARED,
                "the east cell cleared:" + leftIn(helper, 4, 2) + " " + quarry.machineStatus());
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(new BlockPos(5, y, 2), Blocks.WATER);
        }
        check(helper, quarry.choose(north, true) && quarry.start(), "the cell north of it chosen and started");
        tick(helper, quarry, 2);
        check(helper, leftIn(helper, 4, 2).isEmpty() && leftIn(helper, 4, 0).isEmpty(),
                "both cells clean, the water taken out, no cobblestone: east" + leftIn(helper, 4, 2) + ", north" + leftIn(helper, 4, 0));
        check(helper, quarry.cleared(north) && !quarry.started() && quarry.machineStatus() == TecStatus.CLEARED && !quarry.sweepDue()
                        && quarry.sweep() == 0,
                "done, its rounds over the cleared cells made: " + quarry.machineStatus() + ", round " + quarry.sweep() + ", due " + quarry.sweepDue());
        helper.succeed();
    }

    /**
     * A cave's mouth in the rock just outside the east cell is stopped with cobblestone, one cell out, so liquid that starts
     * to move later cannot run in by it; the open air beside it, over the rim, is left; the hole is clean.
     */
    static void mouths(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        BlockPos roof = new BlockPos(6, 3, 3);
        BlockPos mouth = new BlockPos(6, 2, 3);
        BlockPos floor = new BlockPos(6, 1, 3);
        BlockPos open = new BlockPos(6, 2, 2);
        helper.setBlock(roof, Blocks.STONE);
        helper.setBlock(floor, Blocks.STONE);
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        check(helper, leftIn(helper, 4, 2).isEmpty(), "the hole clean:" + leftIn(helper, 4, 2));
        check(helper, helper.getBlockState(mouth).is(Blocks.COBBLESTONE) && helper.getBlockState(roof).is(Blocks.STONE)
                        && helper.getBlockState(floor).is(Blocks.STONE),
                "the cave's mouth stopped, its rock as it was: " + helper.getBlockState(mouth));
        check(helper, helper.getBlockState(open).isAir(), "the open air over the rim left: " + helper.getBlockState(open));
        helper.succeed();
    }

    /**
     * What stands in a cave's mouth and is no wall to a liquid - a torch, a rose bush two blocks high: what the game's
     * liquids wash away - is broken as a block dug, taken in with what comes loose with it (the bush's lower half, which
     * holds its drop), and the mouth stopped (the user, 2026-12-22: 「いいよ、ふさいで」). A rail, which a flow goes round,
     * stays where it lies; so does a torch under the open sky, which stands in no mouth.
     */
    static void washedMouths(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        // east of the cell a torch under a roof of rock and one under the open sky; south of it a rose bush on earth under
        // rock; in the quarry's own cell a rail under rock
        BlockPos torch = new BlockPos(6, 2, 3);
        BlockPos open = new BlockPos(6, 2, 2);
        BlockPos bush = new BlockPos(4, 1, 4);
        BlockPos rail = new BlockPos(3, 2, 3);
        for (BlockPos cave : List.of(torch, rail)) {
            helper.setBlock(cave.above(), Blocks.STONE);
            helper.setBlock(cave.below(), Blocks.STONE);
        }
        helper.setBlock(open.below(), Blocks.STONE);
        helper.setBlock(bush.below(), Blocks.DIRT);
        helper.setBlock(bush.above(2), Blocks.STONE);
        helper.setBlock(torch, Blocks.TORCH);
        helper.setBlock(open, Blocks.TORCH);
        helper.setBlock(rail, Blocks.RAIL);
        helper.setBlock(bush, Blocks.ROSE_BUSH);
        helper.setBlock(bush.above(), Blocks.ROSE_BUSH.defaultBlockState().setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        check(helper, helper.getBlockState(bush).is(Blocks.ROSE_BUSH) && helper.getBlockState(bush.above()).is(Blocks.ROSE_BUSH), "the bush stands");
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        check(helper, leftIn(helper, 4, 2).isEmpty(), "the hole clean:" + leftIn(helper, 4, 2));
        check(helper, helper.getBlockState(torch).is(Blocks.COBBLESTONE), "the mouth a torch stood in stopped: " + helper.getBlockState(torch));
        check(helper, helper.getBlockState(bush).is(Blocks.COBBLESTONE) && helper.getBlockState(bush.above()).is(Blocks.COBBLESTONE),
                "the mouth a rose bush stood in stopped, both its cells: " + helper.getBlockState(bush) + ", " + helper.getBlockState(bush.above()));
        java.util.function.ToLongFunction<net.minecraft.world.item.Item> got =
                item -> quarry.held().getLong(ItemResource.of(item)) + countIn(chest(helper), item);
        check(helper, got.applyAsLong(Items.TORCH) == 1 && got.applyAsLong(Items.ROSE_BUSH) == 1,
                "the torch and the bush taken in: " + got.applyAsLong(Items.TORCH) + ", " + got.applyAsLong(Items.ROSE_BUSH));
        check(helper, helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(helper.absolutePos(bush)).inflate(3)).isEmpty(), "nothing left lying by the bush");
        check(helper, helper.getBlockState(rail).is(Blocks.RAIL), "a rail, which a flow goes round, left: " + helper.getBlockState(rail));
        check(helper, helper.getBlockState(open).is(Blocks.TORCH), "a torch under the open sky left: " + helper.getBlockState(open));
        helper.succeed();
    }

    /**
     * The air under a tree's branch and under a huge mushroom's cap just outside the east cell is left as it is - a tree's
     * parts and the air under them are not the ground (2026-12-09: an oak's branches and a mushroom's cap left cobblestone
     * pillars on a dug area's rim) - while a cave's mouth in the rock a tree stands on is still stopped.
     */
    static void underTrees(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        BlockPos branch = new BlockPos(6, 3, 3);
        BlockPos underBranch = new BlockPos(6, 2, 3);
        BlockPos cap = new BlockPos(6, 3, 2);
        BlockPos underCap = new BlockPos(6, 2, 2);
        BlockPos trunk = new BlockPos(4, 3, 1);
        BlockPos rock = new BlockPos(4, 2, 1);
        BlockPos mouth = new BlockPos(4, 1, 1);
        helper.setBlock(branch, Blocks.OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
        helper.setBlock(cap, Blocks.BROWN_MUSHROOM_BLOCK);
        helper.setBlock(underBranch.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(underCap.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(trunk, Blocks.OAK_LOG);
        helper.setBlock(rock, Blocks.STONE);
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        check(helper, leftIn(helper, 4, 2).isEmpty(), "the hole clean:" + leftIn(helper, 4, 2));
        check(helper, helper.getBlockState(underBranch).isAir() && helper.getBlockState(underCap).isAir(),
                "the air under the branch and the cap left: " + helper.getBlockState(underBranch) + ", " + helper.getBlockState(underCap));
        check(helper, helper.getBlockState(branch).is(Blocks.OAK_LOG) && helper.getBlockState(cap).is(Blocks.BROWN_MUSHROOM_BLOCK),
                "the branch and the cap as they were");
        check(helper, helper.getBlockState(mouth).is(Blocks.COBBLESTONE) && helper.getBlockState(rock).is(Blocks.STONE)
                        && helper.getBlockState(trunk).is(Blocks.OAK_LOG),
                "the mouth under the tree's rock stopped: " + helper.getBlockState(mouth));
        helper.succeed();
    }

    /**
     * What the quarries seal with in a dimension (QuarrySeals; the user, 2026-12-09: 「自動で読む案で、データパック指定も入れて」):
     * a data pack's choice, Silk Touch's own or the same; one that is no plain block (sand falls) passed over for the
     * dimension's own stone, which a pickaxe breaks as it would (stone into cobblestone, deepslate into cobbled deepslate,
     * netherrack as it is) and which is ground over a cave's mouth in its dimension though no tag names it.
     */
    static void dimensionStone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var blocks = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        BlockState[] chosen = dev.nooktech.quarry.QuarrySeals.resolveForTest(level,
                new dev.nooktech.quarry.QuarrySeals.Choice(blocks.wrapAsHolder(Blocks.MOSSY_COBBLESTONE), java.util.Optional.empty()));
        check(helper, chosen[0].is(Blocks.MOSSY_COBBLESTONE) && chosen[1].is(Blocks.MOSSY_COBBLESTONE),
                "a data pack's block, with Silk Touch too: " + chosen[0] + ", " + chosen[1]);
        BlockState[] both = dev.nooktech.quarry.QuarrySeals.resolveForTest(level, new dev.nooktech.quarry.QuarrySeals.Choice(
                blocks.wrapAsHolder(Blocks.COBBLED_DEEPSLATE), java.util.Optional.of(blocks.wrapAsHolder(Blocks.DEEPSLATE))));
        check(helper, both[0].is(Blocks.COBBLED_DEEPSLATE) && both[1].is(Blocks.DEEPSLATE), "and its Silk Touch block: " + both[0] + ", " + both[1]);
        BlockState[] sand = dev.nooktech.quarry.QuarrySeals.resolveForTest(level,
                new dev.nooktech.quarry.QuarrySeals.Choice(blocks.wrapAsHolder(Blocks.SAND), java.util.Optional.empty()));
        BlockState[] own = dev.nooktech.quarry.QuarrySeals.resolveForTest(level, null);
        check(helper, sand[0] == own[0] && sand[1] == own[1], "falling sand passed over for its own stone: " + sand[0] + " / " + own[0]);
        check(helper, dev.nooktech.quarry.QuarrySeals.dugForm(level, Blocks.DEEPSLATE.defaultBlockState()).is(Blocks.COBBLED_DEEPSLATE),
                "a dimension's stone as a pickaxe breaks it: deepslate into cobbled deepslate");
        // the game's own worlds' stone (the test server's Nether and End are flat ones), as a quarry breaks it
        var settings = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.NOISE_SETTINGS);
        BlockState overworld = dev.nooktech.quarry.QuarrySeals.baseStone(settings.getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD).value());
        BlockState nether = dev.nooktech.quarry.QuarrySeals.baseStone(settings.getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.NETHER).value());
        BlockState end = dev.nooktech.quarry.QuarrySeals.baseStone(settings.getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.END).value());
        check(helper, overworld != null && nether != null && end != null, "each of the game's worlds has a stone of its own");
        check(helper, overworld.is(Blocks.STONE) && dev.nooktech.quarry.QuarrySeals.dugForm(level, overworld).is(Blocks.COBBLESTONE),
                "the Overworld's stone, cobblestone dug: " + overworld);
        check(helper, nether.is(Blocks.NETHERRACK) && dev.nooktech.quarry.QuarrySeals.dugForm(level, nether).is(Blocks.NETHERRACK),
                "the Nether's netherrack, as it is dug: " + nether);
        check(helper, end.is(Blocks.END_STONE) && dev.nooktech.quarry.QuarrySeals.dugForm(level, end).is(Blocks.END_STONE),
                "the End's end stone, as it is dug: " + end);
        check(helper, dev.nooktech.quarry.QuarrySeals.ground(Blocks.SMOOTH_STONE.defaultBlockState(), Blocks.SMOOTH_STONE)
                        && !dev.nooktech.quarry.QuarrySeals.ground(Blocks.SMOOTH_STONE.defaultBlockState(), null)
                        && dev.nooktech.quarry.QuarrySeals.ground(Blocks.STONE.defaultBlockState(), null),
                "a dimension's own stone is its ground, no tag naming it");
        helper.succeed();
    }

    /**
     * The ice that is ground over a cave's mouth: what the world makes of ice (an ice cave's packed ice and 26.4's brittle
     * ice too), never what is built of it - 26.4's #minecraft:ice holds packed ice bricks and chiseled packed ice, which
     * the tag no longer takes in (the 26.4 review, 2026-12-09). The 26.4 blocks are looked up, so the test runs on 26.3 too.
     */
    static void iceGround(GameTestHelper helper) {
        for (Block ice : List.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE)) {
            check(helper, ice.defaultBlockState().is(LargeQuarryBlockEntity.GROUND), ice + " is ground");
        }
        var blocks = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        blocks.getOptional(net.minecraft.resources.Identifier.withDefaultNamespace("brittle_ice")).ifPresent(brittle ->
                check(helper, brittle.defaultBlockState().is(LargeQuarryBlockEntity.GROUND), "an ice cave's brittle ice is ground"));
        for (String built : List.of("packed_ice_bricks", "chiseled_packed_ice")) {
            blocks.getOptional(net.minecraft.resources.Identifier.withDefaultNamespace(built)).ifPresent(block ->
                    check(helper, !block.defaultBlockState().is(LargeQuarryBlockEntity.GROUND), built + " is built, not ground"));
        }
        helper.succeed();
    }

    /**
     * The air under a barrel and under a planks roof just outside the east cell is left as it is - only natural terrain is
     * the ground over a cave (2026-12-09: a row of barrels over a dug area's rim had Fine Glass set under it) - while a
     * cave's mouth under the grass is still stopped.
     */
    static void underBuilds(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        BlockPos barrel = new BlockPos(6, 3, 3);
        BlockPos underBarrel = new BlockPos(6, 2, 3);
        BlockPos roof = new BlockPos(6, 3, 2);
        BlockPos room = new BlockPos(6, 2, 2);
        BlockPos grass = new BlockPos(5, 3, 1);
        BlockPos mouth = new BlockPos(5, 2, 1);
        helper.setBlock(barrel, Blocks.BARREL);
        helper.setBlock(underBarrel.below(), Blocks.STONE);
        helper.setBlock(roof, Blocks.OAK_PLANKS);
        helper.setBlock(room.below(), Blocks.STONE);
        helper.setBlock(grass, Blocks.GRASS_BLOCK);
        helper.setBlock(mouth.below(), Blocks.STONE);
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        check(helper, leftIn(helper, 4, 2).isEmpty(), "the hole clean:" + leftIn(helper, 4, 2));
        check(helper, helper.getBlockState(underBarrel).isAir() && helper.getBlockState(room).isAir(),
                "the air under the barrel and the roof left: " + helper.getBlockState(underBarrel) + ", " + helper.getBlockState(room));
        check(helper, helper.getBlockState(barrel).is(Blocks.BARREL) && helper.getBlockState(roof).is(Blocks.OAK_PLANKS),
                "the barrel and the roof as they were");
        check(helper, helper.getBlockState(mouth).is(Blocks.COBBLESTONE) && helper.getBlockState(grass).is(Blocks.GRASS_BLOCK),
                "the mouth under the grass stopped: " + helper.getBlockState(mouth));
        helper.succeed();
    }

    /**
     * What it seals its rim with: cobblestone, stone with its drops set to Silk Touch (the test server's world is a flat
     * one: no stone of its own), and Fine Glass once a player in
     * creative mode sets it - its owner only, and never in survival, either way (the user, 2026-12-09) - kept through a
     * save. A cave's mouth and the water just outside the east cell are stopped with Fine Glass.
     */
    static void seal(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        // the test server's own mock player is always in creative mode: one of each, made for it
        ServerPlayer survival = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        ServerPlayer creative = (ServerPlayer) helper.makeMockServerPlayer(GameType.CREATIVE);
        quarry.setOwner(survival.getUUID());
        LargeQuarryMenu menu = LargeQuarryMenu.server(0, survival.getInventory(), quarry, "", true);
        check(helper, quarry.seal() == LargeQuarryBlockEntity.Seal.DUG && quarry.sealState().is(Blocks.COBBLESTONE),
                "cobblestone at first: " + quarry.sealState());
        quarry.setDrops(LargeQuarryBlockEntity.Drops.SILK_TOUCH);
        check(helper, quarry.sealState().is(Blocks.STONE), "stone with Silk Touch: " + quarry.sealState());
        quarry.setDrops(LargeQuarryBlockEntity.Drops.FORTUNE);
        check(helper, quarry.sealState().is(Blocks.COBBLESTONE), "cobblestone with Fortune V: " + quarry.sealState());
        check(helper, !survival.isCreative() && !menu.clickMenuButton(survival, LargeQuarryMenu.NEXT_SEAL)
                && quarry.seal() == LargeQuarryBlockEntity.Seal.DUG, "its owner in survival cannot set it: " + quarry.seal());
        check(helper, !menu.clickMenuButton(creative, LargeQuarryMenu.NEXT_SEAL) && quarry.seal() == LargeQuarryBlockEntity.Seal.DUG,
                "nor can another player in creative mode");
        quarry.setOwner(creative.getUUID());
        check(helper, menu.clickMenuButton(creative, LargeQuarryMenu.NEXT_SEAL) && quarry.seal() == LargeQuarryBlockEntity.Seal.FINE_GLASS
                && quarry.sealState().is(TecBlocks.FINE_GLASS.get()), "its owner in creative mode sets Fine Glass: " + quarry.sealState());
        quarry.setOwner(survival.getUUID());
        check(helper, !menu.clickMenuButton(survival, LargeQuarryMenu.NEXT_SEAL) && quarry.seal() == LargeQuarryBlockEntity.Seal.FINE_GLASS,
                "nor sets it back in survival");
        var registries = helper.getLevel().registryAccess();
        LargeQuarryBlockEntity reopened = new LargeQuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
        reopened.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, quarry.saveWithoutMetadata(registries)));
        check(helper, reopened.seal() == LargeQuarryBlockEntity.Seal.FINE_GLASS, "kept through a save: " + reopened.seal());
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        BlockPos mouth = new BlockPos(6, 2, 3);
        helper.setBlock(mouth.above(), Blocks.STONE);
        helper.setBlock(mouth.below(), Blocks.STONE);
        BlockPos water = new BlockPos(6, 2, 2);
        helper.setBlock(water.below(), Blocks.STONE);
        helper.setBlock(water, Blocks.WATER);
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        check(helper, leftIn(helper, 4, 2).isEmpty(), "the hole clean:" + leftIn(helper, 4, 2));
        check(helper, helper.getBlockState(mouth).is(TecBlocks.FINE_GLASS.get()) && helper.getBlockState(water).is(TecBlocks.FINE_GLASS.get()),
                "the mouth and the water stopped with Fine Glass: " + helper.getBlockState(mouth) + ", " + helper.getBlockState(water));
        helper.succeed();
    }

    /**
     * Sand set falling in the east cell - as a block beside a buried chest broken there would set it - is taken as the
     * sand it is when the cell is done, not left to land in the cleared hole.
     */
    static void falling(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        BlockPos sand = new BlockPos(4, 3, 2);
        helper.setBlock(sand, Blocks.SAND);
        net.minecraft.world.entity.item.FallingBlockEntity falling = net.minecraft.world.entity.item.FallingBlockEntity.fall(helper.getLevel(),
                helper.absolutePos(sand), Blocks.SAND.defaultBlockState());
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        check(helper, !falling.isAlive(), "the falling sand taken");
        check(helper, leftIn(helper, 4, 2).isEmpty() && countIn(chest(helper), Items.SAND) == 1,
                "the hole clean, the sand in the chest:" + leftIn(helper, 4, 2) + " " + countIn(chest(helper), Items.SAND));
        helper.succeed();
    }

    /**
     * Blocks whose loot gives one answer for a tool - stone, deepslate, dirt, sand, granite, grass - are plain, their drops
     * worked out once a kind; gravel (its flint), ores (Fortune), leaves (their chances) are rolled every time - gravel dug
     * with its drops set to Fortune V, rolled as a pickaxe would roll it, gives flint every time.
     */
    static void plainDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Block plain : List.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.DIRT, Blocks.SAND, Blocks.GRANITE, Blocks.GRASS_BLOCK)) {
            check(helper, dev.nooktech.quarry.PlainDrops.plain(level, plain.defaultBlockState()), plain + " is plain: "
                    + dev.nooktech.quarry.PlainDrops.explain(level, plain.defaultBlockState()));
        }
        for (Block rolled : List.of(Blocks.GRAVEL, Blocks.IRON_ORE, Blocks.DIAMOND_ORE, Blocks.OAK_LEAVES)) {
            check(helper, !dev.nooktech.quarry.PlainDrops.plain(level, rolled.defaultBlockState()), rolled + " is rolled every time: "
                    + dev.nooktech.quarry.PlainDrops.explain(level, rolled.defaultBlockState()));
        }
        // a count limited between bounds rolled each time is rolled every time (the 2026-12-04 review); fixed bounds are plain
        String table = "{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:stone\","
                + "\"functions\":[{\"function\":\"minecraft:limit_count\",\"limit\":%s}]}]}]}";
        check(helper, dev.nooktech.quarry.PlainDrops.plainTable(com.google.gson.JsonParser.parseString(table.formatted("{\"min\":1,\"max\":2}")).getAsJsonObject())
                && !dev.nooktech.quarry.PlainDrops.plainTable(com.google.gson.JsonParser.parseString(table.formatted(
                        "{\"max\":{\"type\":\"minecraft:uniform\",\"min\":1,\"max\":4}}")).getAsJsonObject()),
                "a limit of fixed bounds plain, of rolled bounds rolled");
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.GRAVEL.defaultBlockState());
        fill(helper, 0, Blocks.GRAVEL.defaultBlockState());
        quarry.setDrops(LargeQuarryBlockEntity.Drops.FORTUNE);
        check(helper, quarry.choose(EAST, true) && quarry.choose(WEST, true) && quarry.start(), "started on both cells of gravel, Fortune V");
        tick(helper, quarry, 3);
        int flint = countIn(chest(helper), Items.FLINT);
        int gravel = countIn(chest(helper), Items.GRAVEL);
        check(helper, flint == 24 && gravel == 0, "gravel rolled with Fortune V: " + flint + " flint and " + gravel + " gravel of 24");
        helper.succeed();
    }

    /**
     * A Long Hopper intake under it, its line's two outlets filling two chests: what it digs goes straight into the chests,
     * the first filled before the second, in the tick after - not a stack a beat through the intake (no gear: one item each
     * eight ticks, twelve would take 96) - the intake's buffer left empty.
     */
    static void line(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, false);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        BlockPos intake = AT.below();
        helper.setBlock(intake, TecBlocks.LONG_HOPPER_INTAKE.get());
        helper.setBlock(new BlockPos(2, 1, 3), TecBlocks.LONG_HOPPER_PIPE.get());
        BlockPos south = new BlockPos(2, 1, 4);
        BlockPos west = new BlockPos(1, 1, 3);
        helper.setBlock(south, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState()
                .setValue(dev.nooktech.hopper.LongHopperOutletBlock.FACING, Direction.SOUTH)
                .setValue(dev.nooktech.hopper.LongHopperOutletBlock.FEED, dev.nooktech.hopper.LongHopperOutletBlock.Feed.BACK));
        helper.setBlock(west, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState()
                .setValue(dev.nooktech.hopper.LongHopperOutletBlock.FACING, Direction.WEST)
                .setValue(dev.nooktech.hopper.LongHopperOutletBlock.FEED, dev.nooktech.hopper.LongHopperOutletBlock.Feed.BACK));
        BlockPos southChest = new BlockPos(2, 1, 5);
        BlockPos westChest = new BlockPos(0, 1, 3);
        helper.setBlock(southChest, Blocks.CHEST);
        helper.setBlock(westChest, Blocks.CHEST);
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        int a = countIn(helper.getBlockEntity(southChest, ChestBlockEntity.class), Items.COBBLESTONE);
        int b = countIn(helper.getBlockEntity(westChest, ChestBlockEntity.class), Items.COBBLESTONE);
        var hopper = helper.getBlockEntity(intake, dev.nooktech.hopper.LongHopperIntakeBlockEntity.class);
        check(helper, a + b == 12 && (a == 12 || b == 12), "all twelve straight into the first chest of the line: " + a + " and " + b);
        check(helper, hopper.isEmpty() && quarry.heldCount() == 0, "nothing left in the intake or the quarry: " + quarry.heldCount());
        helper.succeed();
    }

    /**
     * Nothing goes in it (it has no slot), its price is the Quarry's less 30% (stone 70 FE), and its owner sets
     * its drops round on its settings tab - plain, Silk Touch, Fortune V - kept through a save: stone dug with Silk Touch
     * comes out stone.
     */
    static void drops(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        check(helper, quarry.getContainerSize() == 0 && !quarry.canPlaceItem(0, new ItemStack(TecItems.CUTTING_UNIT.get())), "no slots: "
                + quarry.getContainerSize());
        check(helper, quarry.cost(1.5F) == 70 && quarry.cost(3.0F) == 112, "stone 70 FE, deepslate 112: " + quarry.cost(1.5F) + ", " + quarry.cost(3.0F));
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        check(helper, LargeQuarryBlockEntity.tool(LargeQuarryBlockEntity.Drops.FORTUNE, enchantments::get).getEnchantments()
                .getLevel(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FORTUNE)) == 5, "its Fortune is V");
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        quarry.setOwner(player.getUUID());
        LargeQuarryMenu menu = LargeQuarryMenu.server(0, player.getInventory(), quarry, "", true);
        check(helper, quarry.drops() == LargeQuarryBlockEntity.Drops.PLAIN && menu.clickMenuButton(player, LargeQuarryMenu.NEXT_DROPS)
                && quarry.drops() == LargeQuarryBlockEntity.Drops.SILK_TOUCH, "plain at first, Silk Touch after one press: " + quarry.drops());
        ServerPlayer other = TecGameTests.serverPlayer(helper);
        check(helper, !menu.clickMenuButton(other, LargeQuarryMenu.NEXT_DROPS) && quarry.drops() == LargeQuarryBlockEntity.Drops.SILK_TOUCH,
                "only its owner sets them");
        var registries = helper.getLevel().registryAccess();
        LargeQuarryBlockEntity reopened = new LargeQuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
        reopened.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, quarry.saveWithoutMetadata(registries)));
        check(helper, reopened.drops() == LargeQuarryBlockEntity.Drops.SILK_TOUCH, "kept through a save: " + reopened.drops());
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        tick(helper, quarry, 2);
        check(helper, countIn(chest(helper), Items.STONE) == 12 && countIn(chest(helper), Items.COBBLESTONE) == 0,
                "Silk Touch: stone comes out stone: " + countIn(chest(helper), Items.STONE));
        helper.succeed();
    }

    /**
     * The Large Quarry is a part of its own, switched in nooktech-startup.toml as largeQuarry, so a server keeps the Quarry
     * without it; made of a Quarry (and a Chunk Loader, Weighted Cores of the Heavy Hammer's part, steel), it goes with
     * those parts too, the Quarry not with it.
     */
    static void part(GameTestHelper helper) {
        check(helper, TecParts.items(TecParts.LARGE_QUARRY).equals(List.of(TecItems.LARGE_QUARRY.get()))
                        && !TecParts.items(TecParts.QUARRY).contains(TecItems.LARGE_QUARRY.get()),
                "its own part, the Quarry's without it: " + TecParts.items(TecParts.LARGE_QUARRY) + " / " + TecParts.items(TecParts.QUARRY));
        check(helper, "largeQuarry".equals(dev.nooktech.TecStartupConfig.settingKeys().get(TecParts.LARGE_QUARRY)),
                "its switch is largeQuarry: " + dev.nooktech.TecStartupConfig.settingKeys().get(TecParts.LARGE_QUARRY));
        check(helper, TecParts.partsUnder(TecItems.LARGE_QUARRY.get()).contains(List.of(TecParts.QUARRY))
                        && TecParts.partsUnder(TecItems.QUARRY.get()).stream().noneMatch(way -> way.contains(TecParts.LARGE_QUARRY)),
                "under the Quarry's part, not over it: " + TecParts.partsUnder(TecItems.LARGE_QUARRY.get()));
        helper.succeed();
    }

    private static ItemStack droppedQuarry(GameTestHelper helper) {
        return helper.getEntities(EntityTypes.ITEM, AT, 3.0).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(TecItems.LARGE_QUARRY.get())).findFirst().orElse(ItemStack.EMPTY);
    }

    private static long heldIn(ItemStack stack) {
        List<HeldKind> kinds = stack.get(TecComponents.LARGE_QUARRY_HELD.get());
        return kinds == null ? 0 : kinds.stream().mapToLong(HeldKind::count).sum();
    }

    /**
     * A keeper (the 2026-12-04 self-review: broken, it threw its whole store on the ground, up to some two thousand
     * stacks): broken by a bare hand, its item keeps what it held and nothing lies on the ground; set down again it holds
     * it once more; broken in creative, it still comes out in its item; no explosion breaks it.
     */
    static void keeper(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, false);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started on the east cell");
        tick(helper, quarry, 2);
        check(helper, quarry.heldCount() == 12, "with nowhere to put it, it holds the twelve: " + quarry.heldCount());
        check(helper, TecBlocks.LARGE_QUARRY.get().getExplosionResistance() >= ModBlocks.KEEPER_BLAST_RESISTANCE, "no explosion breaks it");
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, player.hasCorrectToolForDrops(helper.getBlockState(AT)), "a bare hand gets it");
        player.gameMode.destroyBlock(helper.absolutePos(AT));
        ItemStack dropped = droppedQuarry(helper);
        List<HeldKind> kept = dropped.get(TecComponents.LARGE_QUARRY_HELD.get());
        check(helper, kept != null && kept.size() == 1 && kept.getFirst().resource().is(Items.COBBLESTONE) && kept.getFirst().count() == 12,
                "its item keeps the twelve: " + kept);
        check(helper, helper.getEntities(EntityTypes.ITEM, AT, 3.0).stream().noneMatch(item -> item.getItem().is(Items.COBBLESTONE)),
                "and none of it lies on the ground");
        helper.getEntities(EntityTypes.ITEM, AT, 3.0).forEach(ItemEntity::discard);
        helper.setBlock(AT, TecBlocks.LARGE_QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        LargeQuarryBlockEntity again = helper.getBlockEntity(AT, LargeQuarryBlockEntity.class);
        again.applyComponentsFromItemStack(dropped);
        check(helper, again.heldCount() == 12 && again.held().getLong(ItemResource.of(Items.COBBLESTONE)) == 12,
                "set down, it holds them again: " + again.heldCount());
        ServerPlayer creative = (ServerPlayer) helper.makeMockServerPlayer(GameType.CREATIVE);
        creative.gameMode.destroyBlock(helper.absolutePos(AT));
        check(helper, helper.getBlockState(AT).isAir() && heldIn(droppedQuarry(helper)) == 12,
                "broken in creative, what it held still comes out in its item: " + heldIn(droppedQuarry(helper)));
        // taken up in creative by the Wrench's Recover mode: one quarry, not two (the review of 2026-12-05: its own drop for
        // a creative player and the Wrench's both came)
        ItemStack kept2 = droppedQuarry(helper);
        helper.getEntities(EntityTypes.ITEM, AT, 3.0).forEach(ItemEntity::discard);
        helper.setBlock(AT, TecBlocks.LARGE_QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        helper.getBlockEntity(AT, LargeQuarryBlockEntity.class).applyComponentsFromItemStack(kept2);
        ServerPlayer taker = TecGameTests.serverPlayer(helper);
        taker.setGameMode(GameType.CREATIVE);
        ItemStack wrench = new ItemStack(dev.nookworks.registry.ModItems.WRENCH.get());
        dev.nookworks.item.WrenchItem.setMode(wrench, dev.nookworks.item.WrenchMode.RECOVER);
        taker.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos at = helper.absolutePos(AT);
        taker.gameMode.useItemOn(taker, helper.getLevel(), wrench, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), Direction.UP, at, false));
        long lying = helper.getEntities(EntityTypes.ITEM, AT, 3.0).stream().filter(item -> item.getItem().is(TecItems.LARGE_QUARRY.get())).count();
        int taken = taker.getInventory().countItem(TecItems.LARGE_QUARRY.get());
        check(helper, helper.getBlockState(AT).isAir() && taken + lying == 1, "taken up by the Wrench in creative: one quarry, " + taken + " + " + lying);
        helper.succeed();
    }

    /**
     * The server's {@code /nooktech chunks}: a Large Quarry keeping its chunks is listed by its own name where it stands
     * (it read "Quarry"); released, it stops and keeps none (it was not let go: the 2026-12-04 review).
     */
    static void command(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(EAST, true) && quarry.start(), "started");
        quarry.energy().set(0); // started with power in store, as Start asks, then run dry
        tick(helper, quarry, 1);
        check(helper, quarry.keptCount() > 0, "short of power, it keeps its chunks a while: " + quarry.keptCount());
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        String where = at.getX() + " " + at.getY() + " " + at.getZ();
        // known as loaded from the level's next tick (a block entity set down is loaded then), as a Chunk Loader's test waits
        helper.runAfterDelay(2, () -> {
            check(helper, quarry.keptCount() > 0, "still keeping them: " + quarry.keptCount());
            check(helper, dev.nooktech.chunk.ChunkCommands.lines(level.getServer()).stream().anyMatch(line -> line.getContents()
                            instanceof net.minecraft.network.chat.contents.TranslatableContents key
                            && key.getKey().equals("commands.nooktech.chunks.large_quarry") && java.util.Arrays.asList(key.getArgs()).contains(where)),
                    "listed by its own name where it stands");
            check(helper, dev.nooktech.chunk.ChunkCommands.release(level, at) && quarry.keptCount() == 0 && !quarry.started(),
                    "released, it stops and keeps none: " + quarry.keptCount() + ", started " + quarry.started());
            helper.succeed();
        });
    }

    /**
     * A chunk past the world border is not dug, nor walled (until the 2026-12-04 review it dug there, and walled it outside
     * with cobblestone): the border set for one moment between the west cell and the east, the west is cleared and the
     * east left as it stood. (Set and put back within the one tick, so no other test meets it.)
     */
    static void border(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(EAST, true) && quarry.choose(WEST, true) && quarry.start(), "both chosen, started");
        WorldBorder border = helper.getLevel().getWorldBorder();
        double centreX = border.getCenterX();
        double centreZ = border.getCenterZ();
        double size = border.getSize();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        boolean eastOut;
        boolean westIn;
        try {
            // x from the arena's -1 to its 4, the east cell's west side: the east cell out, the west cell and the quarry in
            border.setCenter(origin.getX() + 1.5, origin.getZ() + 3.0);
            border.setSize(5.0);
            eastOut = !border.isWithinBounds(helper.absolutePos(new BlockPos(4, 1, 2)));
            westIn = border.isWithinBounds(helper.absolutePos(new BlockPos(0, 1, 2))) && border.isWithinBounds(helper.absolutePos(new BlockPos(1, 1, 3)));
            tick(helper, quarry, 3);
        } finally {
            border.setSize(size);
            border.setCenter(centreX, centreZ);
        }
        check(helper, eastOut && westIn, "the border between the cells");
        check(helper, emptied(helper, 0) && quarry.cleared(WEST), "the west cell, inside, cleared: " + standing(helper, 0) + " standing");
        check(helper, standing(helper, 4) == 12 && !quarry.cleared(EAST), "the east cell, past the border, left as it stood: " + standing(helper, 4)
                + " standing");
        helper.succeed();
    }

    /**
     * The world border drawn in over a cell begun (the review of 2026-12-05: it was dug on to its floor): the rest of it left
     * as it stands, and it is not cleared. (Set and put back within the one tick, as in border().)
     */
    static void borderDrawnIn(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(EAST, true), "the east cell chosen");
        int stone = quarry.cost(1.5F);
        quarry.energy().set(5 * stone);
        check(helper, quarry.start(), "started");
        tick(helper, quarry, 1);
        int begun = standing(helper, 4);
        check(helper, begun == 7 && quarry.workingCell() >= 0, "begun, five dug: " + begun + " standing");
        quarry.energy().set((int) quarry.energy().getCapacityAsLong());
        WorldBorder border = helper.getLevel().getWorldBorder();
        double centreX = border.getCenterX();
        double centreZ = border.getCenterZ();
        double size = border.getSize();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        boolean eastOut;
        try {
            border.setCenter(origin.getX() + 1.5, origin.getZ() + 3.0);
            border.setSize(5.0);
            eastOut = !border.isWithinBounds(helper.absolutePos(new BlockPos(4, 1, 2)));
            tick(helper, quarry, 3);
        } finally {
            border.setSize(size);
            border.setCenter(centreX, centreZ);
        }
        check(helper, eastOut, "the border drawn in over the east cell");
        check(helper, standing(helper, 4) == begun && !quarry.cleared(EAST), "the rest of it left as it stood: " + standing(helper, 4) + " standing");
        helper.succeed();
    }

    /**
     * A chunk "chunks without machines" chose while it was not loaded is looked into as it comes up (the 2026-12-04
     * self-review: it was dug whatever stood in it): a chest found in the east cell, it is let go and left as it stood,
     * and the west cell is dug; the mark is kept through a save.
     */
    static void unseen(GameTestHelper helper) {
        LargeQuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        BlockPos box = new BlockPos(5, 2, 3);
        helper.setBlock(box, Blocks.CHEST);
        check(helper, quarry.chooseUnseen(EAST) && quarry.choose(WEST, true) && quarry.unseen(EAST) && !quarry.unseen(WEST),
                "the east cell chosen unlooked-into, the west cell by hand");
        var registries = helper.getLevel().registryAccess();
        LargeQuarryBlockEntity reopened = new LargeQuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
        reopened.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, quarry.saveWithoutMetadata(registries)));
        check(helper, reopened.unseen(EAST) && !reopened.unseen(WEST), "kept through a save");
        check(helper, quarry.start(), "started");
        tick(helper, quarry, 3);
        check(helper, !quarry.chosen(EAST) && !quarry.unseen(EAST) && !quarry.cleared(EAST) && helper.getBlockState(box).is(Blocks.CHEST)
                        && standing(helper, 4) == 12,
                "the east cell, a chest in it, let go and left as it stood: " + standing(helper, 4) + " standing, chosen " + quarry.chosen(EAST));
        check(helper, emptied(helper, 0) && quarry.cleared(WEST), "the west cell dug: " + standing(helper, 0) + " standing");
        helper.succeed();
    }

    /**
     * The server's time shared (the 2026-12-04 review: each took half a millisecond at least, a hundred a tick of over
     * 50 ms): a quiet server's 15 ms split between the three that dug last tick, as each takes its turn; nothing once it is
     * taken; their own time not counted as the rest of the server's; a busy server's least share, 2 ms, split between a
     * hundred, every one digging a little and all of them together no more than it.
     */
    static void budget(GameTestHelper helper) {
        long ms = 1_000_000L;
        check(helper, LargeQuarryBlockEntity.budget(5 * ms, 0, 0, 3, 0) == 5 * ms, "the first of three: " + LargeQuarryBlockEntity.budget(5 * ms, 0, 0, 3, 0));
        check(helper, LargeQuarryBlockEntity.budget(5 * ms, 0, 5 * ms, 3, 1) == 5 * ms, "the second, the first's taken");
        check(helper, LargeQuarryBlockEntity.budget(5 * ms, 0, 15 * ms, 3, 2) == 0, "nothing once the share is taken");
        check(helper, LargeQuarryBlockEntity.budget(0, 0, 0, 1, 0, 10 * ms) == 3 * ms, "at a hundred ticks a second a fifth of it");
        check(helper, LargeQuarryBlockEntity.budget(25 * ms, 15 * ms, 0, 1, 0) == 10 * ms,
                "a 25 ms tick of which 15 theirs: 10 ms: " + LargeQuarryBlockEntity.budget(25 * ms, 15 * ms, 0, 1, 0));
        long spent = 0;
        long least = Long.MAX_VALUE;
        for (int i = 0; i < 100; i++) {
            long each = LargeQuarryBlockEntity.budget(60 * ms, 0, spent, 100, i);
            least = Math.min(least, each);
            spent += each;
        }
        check(helper, spent <= LargeQuarryBlockEntity.MIN_NANOS && least > 0,
                "a hundred on a busy server: " + spent + " ns in all, the least " + least);
        helper.succeed();
    }

    private LargeQuarryTests() {}
}

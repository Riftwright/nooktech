package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.afterTest;
import static dev.nooktech.gametest.TecGameTests.check;

import java.util.UUID;

import dev.nooktech.TecServerConfig;
import dev.nooktech.chunk.ChunkLoaderBlockEntity;
import dev.nooktech.chunk.ChunkLoaderMenu;
import dev.nooktech.chunk.ChunkLoaders;
import dev.nooktech.chunk.ChunkMapFloor;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModItems;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

/**
 * The Chunk Loader: tickets taken for its own chunk and those chosen while it has power, and let go of when it is broken,
 * runs out of power, is stopped by redstone, or its owner is away (by the server's setting); a second's worth stored to
 * start again; its owner's allowance; an ownerless one kept nothing until a player chose a chunk, only its owner choosing
 * after; the tickets a world's save held taken up by the loader standing there, or let go of where none stands; its
 * choice kept through a save; its reach set by its speed gear, chunks beyond it kept chosen but not kept; the default
 * allowance a velarium loader's whole square.
 */
final class ChunkLoaderTests {
    static void register() {
        TecGameTests.test("chunk_loader_keeps_its_chunks_and_lets_them_go_when_broken", 60, ChunkLoaderTests::keepsAndLetsGo);
        TecGameTests.test("chunk_loader_lets_go_without_power_and_starts_again_with_a_seconds_worth", 60, ChunkLoaderTests::power);
        TecGameTests.test("chunk_loader_stops_on_redstone", 60, ChunkLoaderTests::redstone);
        TecGameTests.test("chunk_loader_without_an_owner_is_the_first_choosers", 60, ChunkLoaderTests::owner);
        TecGameTests.test("chunk_loader_all_on_and_all_off", 40, ChunkLoaderTests::allOnOff);
        TecGameTests.test("chunk_loader_refused_map_click_sends_its_map_again", 20, ChunkLoaderTests::refusedClick);
        // looks into the chunks round its arena, and stands a chest in the one east of it
        TecGameTests.testAlone("chunk_loader_chooses_only_the_chunks_with_machines", 40, ChunkLoaderTests::machines);
        // sets the server's allowance, which every loader goes by, and stands loaders in the chunks east of its arena
        TecGameTests.testAlone("chunk_loader_keeps_no_more_than_its_owners_allowance", 100, ChunkLoaderTests::allowance);
        // sets the server's allowance to its default, which every loader goes by
        TecGameTests.testAlone("chunk_loader_keeps_a_whole_velarium_square_on_the_default_allowance", 20, ChunkLoaderTests::defaultAllowance);
        // sets the server's allowance, which every loader goes by, and stands a loader in the chunk east of its arena
        TecGameTests.testAlone("chunk_loader_released_by_an_operator_wakes_its_owners_sleepers", 60, ChunkLoaderTests::releaseWakes);
        TecGameTests.test("chunk_loader_map_finds_the_floor_under_a_ceiling", ChunkLoaderTests::floor);
        TecGameTests.test("chunk_loader_takes_up_saved_tickets_and_drops_orphans", 60, ChunkLoaderTests::saved);
        TecGameTests.test("chunk_loader_keeps_its_choice_through_a_save", 60, ChunkLoaderTests::save);
        TecGameTests.test("chunk_loader_reaches_as_far_as_its_speed_gear", 60, ChunkLoaderTests::reach);
        // changes a server setting every loader goes by while it runs
        TecGameTests.testAlone("chunk_loader_sleeps_while_its_owner_is_away", 80, ChunkLoaderTests::ownerAway);
        TecGameTests.testAlone("the_operators_command_lists_what_keeps_chunks_and_frees_a_loader", 60, ChunkLoaderTests::command);
        TecGameTests.test("the_operators_command_builds_into_26_4s_command_tree", ChunkLoaderTests::commandTree);
        TecGameTests.test("the_operators_command_is_on_the_server", ChunkLoaderTests::commandOnServer);
    }

    /**
     * Another player's click on a map that is not theirs is refused, and the map sent again as the server holds it: the
     * client shows a click at once (ChunkLoaderMenu#predict), and with a refused click never answered and a value sent
     * only as it changes, a chunk shown chosen that never was stayed so (the self-check of 2026-11-28). Seen as the menu's
     * record of what its client was last sent, spoilt first.
     */
    static void refusedClick(GameTestHelper helper) {
        ChunkLoaderBlockEntity loader = loader(helper, new BlockPos(1, 2, 1), UUID.randomUUID(), true);
        net.minecraft.server.level.ServerPlayer other = TecGameTests.serverPlayer(helper);
        ChunkLoaderMenu menu = ChunkLoaderMenu.server(0, other.getInventory(), loader, "", false);
        menu.sendAllDataToRemote();
        it.unimi.dsi.fastutil.ints.IntList remote = SelfCheckTests.remoteData(menu);
        int sent = remote.getInt(0);
        remote.set(0, sent ^ 1); // as if its client had shown the first cell chosen
        int cell = 0;
        check(helper, !menu.clickMenuButton(other, ChunkLoaderMenu.CHOOSE + cell) && !loader.chosenCells().get(cell),
                "another's click on the map refused, nothing chosen");
        check(helper, remote.getInt(0) == sent, "and the map sent again as it is: " + remote.getInt(0) + " for " + sent);
        helper.succeed();
    }

    private static ChunkLoaderBlockEntity loader(GameTestHelper helper, BlockPos pos, @org.jspecify.annotations.Nullable UUID owner, boolean powered) {
        helper.setBlock(pos, TecBlocks.CHUNK_LOADER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        ChunkLoaderBlockEntity loader = helper.getBlockEntity(pos, ChunkLoaderBlockEntity.class);
        loader.setOwner(owner);
        if (powered) {
            loader.energy().set((int) loader.energy().getCapacityAsLong());
        }
        // whatever the test leaves, its tickets go with it: broken, it lets them go. One stood outside the arena (the
        // allowance test's, chunks east) may be gone already: the runner sets the next batch down before this test's own
        // listeners run, and clearing the ground for it takes the loader away without its side effects - its tickets were
        // kept for good, chunks loaded where later tests stood (a wire test waiting for its far chunk to unload timed out)
        afterTest(helper, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(pos);
            if (level.getBlockState(at).is(TecBlocks.CHUNK_LOADER.get())) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            } else {
                for (long chunk : new LongOpenHashSet(loader.keptChunks())) {
                    ChunkLoaders.TICKETS.forceChunk(level, at, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
                }
            }
        });
        return loader;
    }

    /** Whether NeoForge holds a ticket of the loader at {@code pos} on {@code chunk}: let go of to see, and taken again if it was. */
    static boolean held(ServerLevel level, BlockPos pos, ChunkPos chunk) {
        boolean had = ChunkLoaders.TICKETS.forceChunk(level, pos, chunk.x(), chunk.z(), false, false);
        if (had) {
            ChunkLoaders.TICKETS.forceChunk(level, pos, chunk.x(), chunk.z(), true, false);
        }
        return had;
    }

    /** The chunk east of the loader's own. */
    private static int east() {
        return ChunkLoaderBlockEntity.CENTRE + 1;
    }

    static void keepsAndLetsGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ChunkLoaderBlockEntity loader = loader(helper, pos, UUID.randomUUID(), true);
        BlockPos at = helper.absolutePos(pos);
        ChunkPos own = ChunkPos.containing(at);
        ChunkPos east = ChunkLoaderBlockEntity.chunkOf(at, east());
        check(helper, east.x() == own.x() + 1 && east.z() == own.z(), "the cell east of the middle is the chunk east of its own: " + east);
        check(helper, loader.choose(east(), true) && !loader.choose(ChunkLoaderBlockEntity.CENTRE, false), "it chooses another; its own stays");
        int before = loader.energyStored();
        helper.runAfterDelay(3, () -> {
            ServerLevel level = helper.getLevel();
            check(helper, loader.keptCount() == 2 && loader.machineStatus() == TecStatus.KEEPING, "it keeps two: " + loader.keptCount() + ", "
                    + loader.machineStatus());
            check(helper, held(level, at, own) && held(level, at, east), "with a ticket on each");
            check(helper, before - loader.energyStored() >= 2 * ChunkLoaderBlockEntity.cost(2) && loader.guiEnergyRate() == ChunkLoaderBlockEntity.cost(2),
                    "paying for both: " + (before - loader.energyStored()) + " FE, " + loader.guiEnergyRate() + " FE/t");
            check(helper, ChunkLoaderBlockEntity.cost(2) == 2 * ChunkLoaderBlockEntity.cost(1) || ChunkLoaderBlockEntity.cost(1) == 0,
                    "each chunk costs the same");
            loader.choose(east(), false);
            helper.runAfterDelay(2, () -> {
                check(helper, !held(level, at, east) && held(level, at, own), "let go of, the east chunk's ticket goes; its own stays");
                helper.setBlock(pos, Blocks.AIR);
                check(helper, !held(level, at, own), "broken, it lets go of its own too");
                helper.succeed();
            });
        });
    }

    static void power(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ChunkLoaderBlockEntity loader = loader(helper, pos, UUID.randomUUID(), false);
        BlockPos at = helper.absolutePos(pos);
        ChunkPos own = ChunkPos.containing(at);
        int start = ChunkLoaderBlockEntity.cost(1) * ChunkLoaderBlockEntity.START_TICKS;
        loader.energy().set(start - 1);
        helper.runAfterDelay(2, () -> {
            check(helper, loader.keptCount() == 0 && loader.machineStatus() == TecStatus.NO_POWER && !held(helper.getLevel(), at, own),
                    "short of a second's worth it does not start: " + loader.machineStatus());
            loader.energy().set(start);
            helper.runAfterDelay(2, () -> {
                check(helper, loader.keptCount() == 1 && held(helper.getLevel(), at, own), "with a second's worth it starts");
                loader.energy().set(0);
                helper.runAfterDelay(2, () -> {
                    check(helper, loader.keptCount() == 0 && loader.machineStatus() == TecStatus.NO_POWER && !held(helper.getLevel(), at, own),
                            "run dry, it lets its chunk go");
                    helper.succeed();
                });
            });
        });
    }

    static void redstone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ChunkLoaderBlockEntity loader = loader(helper, pos, UUID.randomUUID(), true);
        BlockPos at = helper.absolutePos(pos);
        helper.runAfterDelay(2, () -> {
            check(helper, loader.keptCount() == 1, "it keeps its own chunk");
            loader.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
            helper.runAfterDelay(2, () -> {
                check(helper, loader.keptCount() == 0 && loader.machineStatus() == TecStatus.REDSTONE
                        && !held(helper.getLevel(), at, ChunkPos.containing(at)), "with no signal where it wants one, it lets go");
                helper.succeed();
            });
        });
    }

    /**
     * All on chooses every chunk within its reach - three by three with no gear, five by five with a gold one - and takes
     * the loader on for whoever presses it while it has no owner; All off lets every chosen chunk go, those beyond its reach
     * too, its own kept; no one but its owner presses either (the user, 2026-11-14).
     */
    static void allOnOff(GameTestHelper helper) {
        ChunkLoaderBlockEntity loader = loader(helper, new BlockPos(3, 2, 3), null, true);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        ServerPlayer other = TecGameTests.serverPlayer(helper);
        ChunkLoaderMenu mine = ChunkLoaderMenu.server(0, owner.getInventory(), loader, "", true);
        // All off on one of no owner, nothing to let go, claims nothing (the self-review of 2026-11-14: it took the loader
        // on, which then kept its own chunk on the presser's allowance)
        check(helper, !mine.clickMenuButton(owner, ChunkLoaderMenu.ALL_OFF) && loader.owner() == null, "All off on one of no owner claims nothing");
        check(helper, mine.clickMenuButton(owner, ChunkLoaderMenu.ALL_ON) && owner.getUUID().equals(loader.owner()) && loader.chosenCount() == 9,
                "All on: the three by three it reaches, and it is the presser's: " + loader.chosenCount());
        loader.setItem(ChunkLoaderBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        check(helper, mine.clickMenuButton(owner, ChunkLoaderMenu.ALL_ON) && loader.chosenCount() == 25,
                "with a gold gear, the five by five: " + loader.chosenCount());
        check(helper, !mine.clickMenuButton(owner, ChunkLoaderMenu.ALL_ON), "pressed again, nothing more to choose");
        loader.setItem(ChunkLoaderBlockEntity.GEAR, ItemStack.EMPTY);
        ChunkLoaderMenu theirs = ChunkLoaderMenu.server(0, other.getInventory(), loader, owner.getGameProfile().name(), false);
        check(helper, !theirs.clickMenuButton(other, ChunkLoaderMenu.ALL_OFF) && loader.chosenCells().cardinality() == 25,
                "no one else lets them go");
        check(helper, mine.clickMenuButton(owner, ChunkLoaderMenu.ALL_OFF) && loader.chosenCells().cardinality() == 1
                && loader.chosenCells().get(ChunkLoaderBlockEntity.CENTRE), "All off: every one let go, those beyond its reach too, its own kept");
        check(helper, !mine.clickMenuButton(owner, ChunkLoaderMenu.ALL_OFF), "pressed again, nothing to let go");
        check(helper, !theirs.clickMenuButton(other, ChunkLoaderMenu.ALL_ON) && loader.chosenCells().cardinality() == 1, "no one else chooses them");
        helper.succeed();
    }

    /**
     * Only the chunks within its reach that hold a player's machine (the user, 2026-11-14): a chest set down in the chunk
     * east of it is chosen, and the loader, of no owner, becomes the presser's; one chosen beside it with none (whichever
     * of the chunks round it holds none, other tests' arenas standing in some) is let go, one chosen beyond its reach kept (the self-review of 2026-11-15: let go, a far choice kept for a bigger
     * gear was lost); every chunk it chose holds a machine; its own kept.
     */
    static void machines(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ChunkLoaderBlockEntity loader = loader(helper, pos, null, true);
        loader.setItem(ChunkLoaderBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        ServerLevel level = helper.getLevel();
        BlockPos chest = helper.absolutePos(pos).offset(16, 3, 0);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        afterTest(helper, () -> level.setBlock(chest, Blocks.AIR.defaultBlockState(), 3));
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        ChunkLoaderMenu menu = ChunkLoaderMenu.server(0, owner.getInventory(), loader, "", true);
        // chosen before: a chunk beside it with nothing in it, and one at the gold gear's edge, then the gear taken out.
        // Which chunk beside it is empty is looked for: the arena of the test set up west of this one, with the machines
        // that test left, may lie in the chunk west (it did once two tests were added before it, 2026-11-20)
        int bare = -1;
        for (int cell = 0; cell < ChunkLoaderBlockEntity.CELLS && bare < 0; cell++) {
            ChunkPos chunk = ChunkLoaderBlockEntity.chunkOf(helper.absolutePos(pos), cell);
            if (ChunkLoaderBlockEntity.ring(cell) == 1 && cell != ChunkLoaderBlockEntity.CENTRE + 1
                    && dev.nooktech.chunk.PlayerMachines.in(level, chunk.x() << 4, chunk.z() << 4, (chunk.x() << 4) + 15, (chunk.z() << 4) + 15,
                            level.getMinY(), level.getMaxY()) == dev.nooktech.chunk.PlayerMachines.Found.NONE) {
                bare = cell;
            }
        }
        check(helper, bare >= 0, "a chunk beside it holds no machine");
        int far = ChunkLoaderBlockEntity.CENTRE - loader.reach();
        int reachWithGear = loader.reach();
        check(helper, loader.choose(bare, true) && loader.choose(far, true), "two chosen before");
        loader.setItem(ChunkLoaderBlockEntity.GEAR, ItemStack.EMPTY);
        check(helper, ChunkLoaderBlockEntity.ring(far) > loader.reach() && loader.reach() >= 1 && reachWithGear > loader.reach(),
                "the far one beyond its reach without the gear");
        check(helper, menu.clickMenuButton(owner, ChunkLoaderMenu.MACHINES) && owner.getUUID().equals(loader.owner()),
                "pressed, it chose something, and is the presser's");
        check(helper, loader.chosenCells().get(ChunkLoaderBlockEntity.CENTRE + 1), "the chunk east of it, with the chest, chosen");
        check(helper, !loader.chosenCells().get(bare), "the chunk beside it with no machine, let go");
        check(helper, loader.chosenCells().get(far), "the one beyond its reach kept");
        check(helper, loader.chosenCells().get(ChunkLoaderBlockEntity.CENTRE), "its own kept");
        for (int cell = 0; cell < ChunkLoaderBlockEntity.CELLS; cell++) {
            if (cell == ChunkLoaderBlockEntity.CENTRE || cell == far || !loader.chosenCells().get(cell)) {
                continue;
            }
            ChunkPos chunk = ChunkLoaderBlockEntity.chunkOf(helper.absolutePos(pos), cell);
            check(helper, ChunkLoaderBlockEntity.ring(cell) <= loader.reach(), "none chosen beyond its reach: " + cell);
            check(helper, dev.nooktech.chunk.PlayerMachines.in(level, chunk.x() << 4, chunk.z() << 4, (chunk.x() << 4) + 15, (chunk.z() << 4) + 15,
                    level.getMinY(), level.getMaxY()) == dev.nooktech.chunk.PlayerMachines.Found.SOME, "every one chosen holds a machine: " + cell);
        }
        // pressed again within a second, it chooses from the same look (the review of 2026-12-05: each press looked into
        // every chunk again, and a client pressing over and over held up the server); a second on, it looks again
        ChunkPos bareChunk = ChunkLoaderBlockEntity.chunkOf(helper.absolutePos(pos), bare);
        BlockPos laterChest = new BlockPos((bareChunk.x() << 4) + 8, helper.absolutePos(pos).getY() + 3, (bareChunk.z() << 4) + 8);
        level.setBlock(laterChest, Blocks.CHEST.defaultBlockState(), 3);
        afterTest(helper, () -> level.setBlock(laterChest, Blocks.AIR.defaultBlockState(), 3));
        int bareCell = bare;
        check(helper, !menu.clickMenuButton(owner, ChunkLoaderMenu.MACHINES) && !loader.chosenCells().get(bareCell),
                "pressed again at once: the same look, the chest set down since not seen yet");
        helper.runAfterDelay(dev.nooktech.chunk.PlayerMachines.Looks.KEPT, () -> {
            check(helper, menu.clickMenuButton(owner, ChunkLoaderMenu.MACHINES) && loader.chosenCells().get(bareCell),
                    "a second on, it looks again and chooses the chunk with the chest");
            helper.succeed();
        });
    }

    static void owner(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ChunkLoaderBlockEntity loader = loader(helper, pos, null, true);
        ServerPlayer first = TecGameTests.serverPlayer(helper);
        ServerPlayer second = TecGameTests.serverPlayer(helper);
        helper.runAfterDelay(2, () -> {
            check(helper, loader.keptCount() == 0 && loader.machineStatus() == TecStatus.NO_OWNER, "with no owner it keeps nothing");
            check(helper, loader.mayChange(first) && loader.mayChange(second), "anyone may take it on");
            ChunkLoaderMenu firsts = ChunkLoaderMenu.server(0, first.getInventory(), loader, "", true);
            check(helper, firsts.clickMenuButton(first, ChunkLoaderMenu.CHOOSE + east()), "the first to choose a chunk");
            check(helper, first.getUUID().equals(loader.owner()), "owns it");
            ChunkLoaderMenu seconds = ChunkLoaderMenu.server(0, second.getInventory(), loader, first.getGameProfile().name(), false);
            check(helper, !loader.mayChange(second) && !seconds.clickMenuButton(second, ChunkLoaderMenu.CLEAR + east()),
                    "and no one else chooses for it");
            RedstoneMode mode = loader.redstoneMode();
            check(helper, !seconds.clickMenuButton(second, ChunkLoaderMenu.BUTTON_REDSTONE) && loader.redstoneMode() == mode,
                    "nor turns its redstone mode, which lets every chunk go (the review of 2026-12-14)");
            check(helper, firsts.clickMenuButton(first, ChunkLoaderMenu.BUTTON_REDSTONE) && loader.redstoneMode() != mode, "its owner does");
            loader.setRedstoneMode(mode);
            check(helper, !firsts.clickMenuButton(first, ChunkLoaderMenu.CHOOSE + ChunkLoaderBlockEntity.CELLS),
                    "a button past the map is nothing");
            helper.runAfterDelay(2, () -> {
                check(helper, loader.keptCount() == 2 && loader.machineStatus() == TecStatus.KEEPING, "it keeps both now: " + loader.keptCount());
                helper.succeed();
            });
        });
    }

    /**
     * Its owner's allowance, all their loaders together, a chunk two of them keep counted once. An allowance of one: two
     * loaders in one chunk both keep it, one chunk of one. Of nine: a velarium loader with all its map chosen keeps its
     * nine nearest (its own among them, the corners not), over; a bare one a chunk east, its own 3 x 3 chosen, keeps the
     * six the first keeps already - its own one of them - and none of its three new, over, nine of nine; one two chunks
     * east, none of whose chunks either keeps, keeps nothing and sleeps; another player's keeps its own. The first let go
     * of all but its own, the sleeper is woken and keeps its own, and the one between takes up its whole 3 x 3.
     */
    static void allowance(GameTestHelper helper) {
        int was = TecServerConfig.chunksPerPlayer();
        afterTest(helper, () -> TecServerConfig.CHUNKS_PER_PLAYER.set(was));
        TecServerConfig.CHUNKS_PER_PLAYER.set(1);
        UUID pair = UUID.randomUUID();
        ChunkLoaderBlockEntity lower = loader(helper, new BlockPos(3, 2, 3), pair, true);
        ChunkLoaderBlockEntity upper = loader(helper, new BlockPos(3, 3, 3), pair, true);
        helper.runAfterDelay(3, () -> {
            check(helper, lower.keptCount() == 1 && upper.keptCount() == 1 && lower.machineStatus() == TecStatus.KEEPING
                    && upper.machineStatus() == TecStatus.KEEPING, "two loaders in one chunk both keep it on an allowance of one: "
                    + lower.machineStatus() + ", " + upper.machineStatus());
            check(helper, lower.ownerKept() == 1 && upper.ownerKept() == 1, "one chunk of one, counted once: " + lower.ownerKept() + ", "
                    + upper.ownerKept());
            TecServerConfig.CHUNKS_PER_PLAYER.set(9);
            UUID owner = UUID.randomUUID();
            BlockPos firstPos = new BlockPos(1, 2, 1);
            BlockPos first = helper.absolutePos(firstPos);
            ChunkLoaderBlockEntity wide = loader(helper, firstPos, owner, true);
            wide.setItem(ChunkLoaderBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
            for (int cell = 0; cell < ChunkLoaderBlockEntity.CELLS; cell++) {
                wide.choose(cell, true);
            }
            ChunkLoaderBlockEntity stranger = loader(helper, new BlockPos(1, 3, 1), UUID.randomUUID(), true);
            helper.runAfterDelay(3, () -> {
                check(helper, wide.keptCount() == 9 && wide.machineStatus() == TecStatus.OVER_CAP, "a velarium loader keeps its nine nearest, over: "
                        + wide.keptCount() + ", " + wide.machineStatus());
                check(helper, wide.keeps(ChunkPos.containing(first)) && !wide.keeps(ChunkLoaderBlockEntity.chunkOf(first, 0)),
                        "its own among them, the corners last");
                check(helper, stranger.keptCount() == 1, "another player's loader keeps its own");
                // a chunk east: the first keeps that chunk and the two either side of it, and the three west of them
                ChunkLoaderBlockEntity east = loader(helper, firstPos.east(16), owner, true);
                for (int cell = 0; cell < ChunkLoaderBlockEntity.CELLS; cell++) {
                    east.choose(cell, ChunkLoaderBlockEntity.ring(cell) <= 1);
                }
                helper.runAfterDelay(3, () -> {
                    check(helper, east.keptCount() == 6 && east.keeps(ChunkPos.containing(first.east(16))) && east.machineStatus() == TecStatus.OVER_CAP,
                            "a bare one a chunk east keeps the six shared, its own among them, over: " + east.keptCount() + ", " + east.machineStatus());
                    check(helper, east.ownerKept() == 9 && !ChunkLoaders.asleep(helper.getLevel(), first.east(16)), "nine of nine: " + east.ownerKept());
                    ChunkLoaderBlockEntity far = loader(helper, firstPos.east(32), owner, true);
                    helper.runAfterDelay(3, () -> {
                        check(helper, far.keptCount() == 0 && far.machineStatus() == TecStatus.OVER_CAP && ChunkLoaders.asleep(helper.getLevel(),
                                first.east(32)), "two chunks east, with none left even for its own chunk, it sleeps: " + far.machineStatus());
                        for (int cell = 0; cell < ChunkLoaderBlockEntity.CELLS; cell++) {
                            wide.choose(cell, false); // all but its own, which is always chosen
                        }
                        helper.runAfterDelay(5, () -> {
                            check(helper, wide.keptCount() == 1, "the first keeps its own alone: " + wide.keptCount());
                            check(helper, far.keptCount() == 1 && !ChunkLoaders.asleep(helper.getLevel(), first.east(32)),
                                    "the allowance freed, the sleeper is woken and keeps its own: " + far.keptCount());
                            check(helper, east.keptCount() == 9 && east.machineStatus() == TecStatus.KEEPING && east.ownerKept() == 9,
                                    "and the one between takes up its whole 3 x 3, nine of nine: " + east.keptCount() + ", " + east.ownerKept());
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * An allowance of one: an owner's loader keeps its own chunk, their second, a chunk east (ticking beside the first's
     * kept chunk), sleeps over the allowance. The server's operator releases the first (`/nooktech chunks release`): it keeps nothing, and the chunk it
     * let go wakes the sleeper, which keeps its own - as a loader broken or run down wakes it (the self-check of
     * 2026-11-28: the released one had no owner by the time it let go, so nobody's sleepers were woken).
     */
    static void releaseWakes(GameTestHelper helper) {
        int was = TecServerConfig.chunksPerPlayer();
        afterTest(helper, () -> TecServerConfig.CHUNKS_PER_PLAYER.set(was));
        TecServerConfig.CHUNKS_PER_PLAYER.set(1);
        UUID owner = UUID.randomUUID();
        BlockPos firstPos = new BlockPos(1, 2, 1);
        BlockPos farAt = helper.absolutePos(firstPos.east(16));
        ChunkLoaderBlockEntity first = loader(helper, firstPos, owner, true);
        helper.runAfterDelay(3, () -> {
            check(helper, first.keptCount() == 1, "the first keeps its own chunk, the whole allowance: " + first.keptCount());
            ChunkLoaderBlockEntity far = loader(helper, firstPos.east(16), owner, true);
            helper.runAfterDelay(3, () -> {
                check(helper, far.keptCount() == 0 && ChunkLoaders.asleep(helper.getLevel(), farAt), "the second sleeps over the allowance: "
                        + far.keptCount() + ", " + far.machineStatus() + ", asleep " + ChunkLoaders.asleep(helper.getLevel(), farAt)
                        + ", the first " + first.keptCount() + ", allowance " + TecServerConfig.chunksPerPlayer());
                first.release();
                helper.runAfterDelay(5, () -> {
                    check(helper, first.keptCount() == 0, "the released one keeps nothing: " + first.keptCount());
                    check(helper, far.keptCount() == 1 && !ChunkLoaders.asleep(helper.getLevel(), farAt),
                            "its chunk let go, the owner's sleeper is woken and keeps its own: " + far.keptCount());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The server's default allowance is one velarium loader's whole 11 x 11 (it was 25, a gold one's square, which left the
     * diamond, netherite and velarium gears buying reach no player could keep): with all its map chosen it keeps every
     * chunk of it, nothing over. Ticked by hand and broken in the same tick, so its 121 tickets come and go before the
     * chunks they would load are asked for.
     */
    static void defaultAllowance(GameTestHelper helper) {
        int was = TecServerConfig.chunksPerPlayer();
        afterTest(helper, () -> TecServerConfig.CHUNKS_PER_PLAYER.set(was));
        int allowance = TecServerConfig.CHUNKS_PER_PLAYER.getDefault();
        TecServerConfig.CHUNKS_PER_PLAYER.set(allowance);
        check(helper, allowance == ChunkLoaderBlockEntity.CELLS, "the default allowance is a velarium loader's whole map: " + allowance);
        BlockPos pos = new BlockPos(3, 2, 3);
        ChunkLoaderBlockEntity loader = loader(helper, pos, UUID.randomUUID(), true);
        loader.setItem(ChunkLoaderBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        for (int cell = 0; cell < ChunkLoaderBlockEntity.CELLS; cell++) {
            loader.choose(cell, true);
        }
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(pos);
        ChunkPos corner = ChunkLoaderBlockEntity.chunkOf(at, 0);
        ChunkLoaderBlockEntity.serverTick(level, at, loader.getBlockState(), loader);
        check(helper, loader.keptCount() == ChunkLoaderBlockEntity.CELLS && loader.machineStatus() == TecStatus.KEEPING
                && loader.keeps(corner) && held(level, at, corner), "a velarium loader with all its map chosen keeps all of it: "
                + loader.keptCount() + ", " + loader.machineStatus());
        helper.setBlock(pos, Blocks.AIR);
        check(helper, !held(level, at, corner) && !held(level, at, ChunkPos.containing(at)), "broken, it lets them all go");
        helper.succeed();
    }

    /**
     * Under a ceiling a chunk map draws the floor under the machine's height (ChunkMapFloor): from a pocket of air under a
     * stone roof, the pocket's floor; from inside the roof, through it and down to the same floor; from open air, the
     * ground; with no air within its reach, rock.
     */
    static void floor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.NETHERRACK);
                helper.setBlock(new BlockPos(x, 2, z), Blocks.AIR);
                helper.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
                helper.setBlock(new BlockPos(x, 4, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
            }
        }
        BlockPos column = helper.absolutePos(new BlockPos(2, 0, 2));
        int floorY = helper.absolutePos(new BlockPos(2, 1, 2)).getY();
        int minY = level.getMinY();
        check(helper, ChunkMapFloor.floor(level, column.getX(), column.getZ(), floorY + 2, minY) == floorY,
                "from the pocket, its floor: " + ChunkMapFloor.floor(level, column.getX(), column.getZ(), floorY + 2, minY));
        check(helper, ChunkMapFloor.floor(level, column.getX(), column.getZ(), floorY + 4, minY) == floorY, "from inside the roof, through it to the same floor");
        BlockPos open = helper.absolutePos(new BlockPos(5, 0, 5));
        helper.setBlock(new BlockPos(5, 1, 5), Blocks.LAVA);
        for (int y = 2; y <= 5; y++) {
            helper.setBlock(new BlockPos(5, y, 5), Blocks.AIR);
        }
        check(helper, ChunkMapFloor.floor(level, open.getX(), open.getZ(), floorY + 4, minY) == floorY, "from open air, the ground (lava too)");
        check(helper, ChunkMapFloor.floor(level, column.getX(), column.getZ(), floorY + 4, floorY + 3) == ChunkMapFloor.SOLID,
                "no air within its reach: rock");
        helper.succeed();
    }

    static void saved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // a ticket the save held for a loader no longer there: let go of
        BlockPos gone = helper.absolutePos(new BlockPos(1, 2, 1));
        ChunkPos chunk = ChunkPos.containing(gone);
        ChunkLoaders.TICKETS.forceChunk(level, gone, chunk.x(), chunk.z(), true, false);
        LongSet chunks = new LongOpenHashSet(new long[] {chunk.pack()});
        ChunkLoaders.check(level, gone, chunks);
        check(helper, !held(level, gone, chunk), "where no loader stands its ticket goes");
        // one held for a loader standing there with no power: taken up by it, then let go of as it wants none
        BlockPos pos = new BlockPos(5, 2, 5);
        ChunkLoaderBlockEntity loader = loader(helper, pos, UUID.randomUUID(), false);
        BlockPos at = helper.absolutePos(pos);
        ChunkPos far = ChunkLoaderBlockEntity.chunkOf(at, 0);
        ChunkLoaders.TICKETS.forceChunk(level, at, far.x(), far.z(), true, false);
        ChunkLoaders.check(level, at, new LongOpenHashSet(new long[] {far.pack()}));
        check(helper, held(level, at, far) && loader.keeps(far), "the loader there takes it up");
        helper.runAfterDelay(2, () -> {
            check(helper, !held(level, at, far) && loader.keptCount() == 0, "and, wanting none of it, lets it go");
            helper.succeed();
        });
    }

    static void save(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ChunkLoaderBlockEntity loader = loader(helper, pos, UUID.randomUUID(), true);
        loader.choose(0, true);
        loader.choose(east(), true);
        loader.setItem(ChunkLoaderBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        check(helper, loader.choose(0, true), "with a velarium gear it chooses the far corner");
        java.util.BitSet chosen = loader.chosenCells();
        ChunkLoaderBlockEntity loaded = SaveTests.reload(helper, pos, ChunkLoaderBlockEntity.class);
        check(helper, loaded.chosenCells().equals(chosen) && loaded.chosenCount() == 3 && loaded.reach() == ChunkLoaderBlockEntity.RADIUS,
                "its choice and its gear come back: " + loaded.chosenCount());
        helper.succeed();
    }

    /** The cell {@code dx} chunks east of its own. */
    private static int eastBy(int dx) {
        return ChunkLoaderBlockEntity.CENTRE + dx;
    }

    static void reach(GameTestHelper helper) {
        check(helper, ChunkLoaderBlockEntity.reachOf(null) == 1
                && ChunkLoaderBlockEntity.reachOf(SpeedGear.of(new ItemStack(ModItems.GOLD_SORTER_GEAR.get()))) == 2
                && ChunkLoaderBlockEntity.reachOf(SpeedGear.of(new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()))) == 3
                && ChunkLoaderBlockEntity.reachOf(SpeedGear.of(new ItemStack(ModItems.NETHERITE_SORTER_GEAR.get()))) == 4
                && ChunkLoaderBlockEntity.reachOf(SpeedGear.of(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()))) == 5,
                "3 x 3 bare, 5 x 5 gold, 7 x 7 diamond, 9 x 9 netherite, 11 x 11 velarium");
        BlockPos pos = new BlockPos(3, 2, 3);
        ChunkLoaderBlockEntity loader = loader(helper, pos, UUID.randomUUID(), true);
        BlockPos at = helper.absolutePos(pos);
        check(helper, !loader.canPlaceItem(ChunkLoaderBlockEntity.GEAR, new ItemStack(Items.STONE))
                && loader.canPlaceItem(ChunkLoaderBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get())), "its fitting takes a speed gear only");
        check(helper, loader.getSlotsForFace(Direction.UP).length == 0 && loader.getSlotsForFace(Direction.NORTH).length == 0,
                "and no hopper reaches it");
        check(helper, loader.choose(eastBy(1), true) && !loader.choose(eastBy(2), true), "bare, it chooses a chunk out but not two");
        loader.setItem(ChunkLoaderBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        check(helper, loader.reach() == 2 && loader.choose(eastBy(2), true), "with a gold gear, two out");
        ChunkPos two = ChunkLoaderBlockEntity.chunkOf(at, eastBy(2));
        helper.runAfterDelay(2, () -> {
            check(helper, loader.keptCount() == 3 && loader.keeps(two) && held(helper.getLevel(), at, two), "it keeps three: " + loader.keptCount());
            loader.removeItemNoUpdate(ChunkLoaderBlockEntity.GEAR);
            loader.setChanged();
            helper.runAfterDelay(2, () -> {
                check(helper, loader.keptCount() == 2 && !loader.keeps(two) && !held(helper.getLevel(), at, two),
                        "the gear out, the chunk two out is let go: " + loader.keptCount());
                check(helper, loader.chosenCells().get(eastBy(2)) && loader.chosenCount() == 2,
                        "but stays chosen, not counted while out of reach");
                check(helper, loader.choose(eastBy(2), false), "and may be let go of by hand");
                helper.succeed();
            });
        });
    }

    static void ownerAway(GameTestHelper helper) {
        boolean was = TecServerConfig.ownerOnline();
        TecServerConfig.OWNER_ONLINE.set(true);
        afterTest(helper, () -> TecServerConfig.OWNER_ONLINE.set(was));
        ServerLevel level = helper.getLevel();
        UUID away = UUID.randomUUID();
        BlockPos pos = new BlockPos(1, 2, 1);
        ChunkLoaderBlockEntity loader = loader(helper, pos, away, true);
        BlockPos at = helper.absolutePos(pos);
        ServerPlayer here = TecGameTests.serverPlayer(helper);
        ChunkLoaderBlockEntity theirs = loader(helper, new BlockPos(5, 2, 5), here.getUUID(), true);
        helper.runAfterDelay(3, () -> {
            check(helper, loader.keptCount() == 0 && loader.machineStatus() == TecStatus.OWNER_AWAY && !held(level, at, ChunkPos.containing(at)),
                    "its owner away, it keeps nothing: " + loader.machineStatus());
            check(helper, ChunkLoaders.asleep(level, at), "and waits for them");
            check(helper, theirs.keptCount() == 1, "one whose owner is on keeps its chunk");
            check(helper, ChunkLoaders.wake(level.getServer(), away) == 1 && !ChunkLoaders.asleep(level, at), "woken, it decides again");
            helper.runAfterDelay(2, () -> {
                // as a change of the settings wakes every loader (wakeAll), its owner still away
                check(helper, ChunkLoaders.asleep(level, at) && loader.machineStatus() == TecStatus.OWNER_AWAY,
                        "its owner still away, it goes back on the list to wait for them");
                TecServerConfig.OWNER_ONLINE.set(false);
                helper.runAfterDelay(2, () -> {
                    check(helper, loader.keptCount() == 1 && held(level, at, ChunkPos.containing(at)), "kept again without the setting");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The operator's command built into 26.4's command tree as the server builds its own at start - which stops there on
     * an argument type of Brigadier's own rather than 26.4's - and its lines read as a player would type them. Built here
     * from ChunkCommands alone, so a fault in it is named here rather than as the server not starting.
     */
    static void commandTree(GameTestHelper helper) {
        net.minecraft.commands.Commands commands = new net.minecraft.commands.Commands(dev.nooktech.chunk.ChunkCommands::register);
        net.minecraft.commands.CommandSourceStack source = helper.getLevel().getServer().createCommandSourceStack();
        for (String line : java.util.List.of("nooktech chunks", "nooktech chunks release 1 64 -3")) {
            try {
                commands.parseBox().parse(line, net.minecraft.commands.ParseContext.of(source)).unpack();
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                check(helper, false, "\"" + line + "\" reads: " + e.getMessage());
            }
        }
        helper.succeed();
    }

    /**
     * The server this test runs on has {@code /nooktech chunks}: NeoForge fires the event mods register their commands
     * from (its first 26.4 test build never did, leaving the operator without it), and the server's own tree takes the
     * lines; a line it has no command for is refused.
     */
    static void commandOnServer(GameTestHelper helper) {
        net.minecraft.commands.Commands server = helper.getLevel().getServer().getCommands();
        net.minecraft.commands.CommandSourceStack source = helper.getLevel().getServer().createCommandSourceStack();
        for (String line : java.util.List.of("nooktech chunks", "nooktech chunks release 1 64 -3")) {
            try {
                server.parseBox().parse(line, net.minecraft.commands.ParseContext.of(source)).unpack();
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                check(helper, false, "the server takes \"" + line + "\": " + e.getMessage());
            }
        }
        boolean unknownRefused;
        try {
            server.parseBox().parse("nooktech no_such_part", net.minecraft.commands.ParseContext.of(source)).unpack();
            unknownRefused = false;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            unknownRefused = true;
        }
        check(helper, unknownRefused, "control: the server refuses a line it has no command for");
        helper.succeed();
    }

    /**
     * The server operator's command (ChunkCommands, the user, 2026-11-06, D12-4): a Chunk Loader keeping its chunk is
     * listed, with where it stands and how many it keeps; released, it keeps none and has no owner, until a player
     * chooses its chunks again; nothing at a place is said so.
     */
    static void command(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(1, 2, 1);
        ChunkLoaderBlockEntity loader = loader(helper, pos, UUID.randomUUID(), true);
        BlockPos at = helper.absolutePos(pos);
        String where = at.getX() + " " + at.getY() + " " + at.getZ();
        helper.runAfterDelay(3, () -> {
            check(helper, loader.keptCount() == 1, "it keeps its chunk: " + loader.keptCount());
            check(helper, dev.nooktech.chunk.ChunkCommands.lines(level.getServer()).stream().anyMatch(line -> line.getContents()
                    instanceof net.minecraft.network.chat.contents.TranslatableContents key && key.getKey().equals("commands.nooktech.chunks.loader")
                    && java.util.Arrays.asList(key.getArgs()).contains(where)), "listed where it stands");
            check(helper, dev.nooktech.chunk.ChunkCommands.release(level, at) && loader.owner() == null, "released, it has no owner");
            check(helper, !dev.nooktech.chunk.ChunkCommands.release(level, at.above(3)), "nothing to free in the air");
            helper.runAfterDelay(2, () -> {
                check(helper, loader.keptCount() == 0 && !held(level, at, ChunkPos.containing(at)), "and keeps nothing: " + loader.keptCount());
                helper.succeed();
            });
        });
    }

    private ChunkLoaderTests() {}
}

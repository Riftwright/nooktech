package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.afterTest;
import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.quarry.Quarries;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.quarry.QuarryMenu;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.poster.NookItemFrame;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModEntities;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * The Quarry, on a small grid in the arena (two blocks a cell, three layers deep, QuarryBlockEntity#useTestGrid) in place of
 * the chunks round it: a chosen cell cleared top down - bedrock left, a chest's contents taken in - into the chest under
 * it, its tickets held while it works and let go when done, its power and pace; Silk Touch and Fortune drops, the two
 * never together; liquid just outside turned to cobblestone (nothing left inside) and liquid inside taken out; a chest
 * minecart and an armor stand in the area taken in with what they hold; its discard filter; nothing dropped with nowhere
 * to put it; a cell its owner may not break into skipped. Each test ticks it by hand, all in one game tick, so no water
 * flows and nothing falls.
 */
final class QuarryTests {
    private static final BlockPos AT = new BlockPos(2, 2, 2);
    /** The middle cell's corner: the quarry stands in it. */
    private static final BlockPos CENTRE = new BlockPos(2, 0, 2);
    /** The cell east of the middle, x 4..5, z 2..3; and west, x 0..1. */
    private static final int EAST = QuarryBlockEntity.CENTRE + 1;
    private static final int WEST = QuarryBlockEntity.CENTRE - 1;

    static void register() {
        TecGameTests.test("quarry_clears_a_chosen_cell_and_lets_its_tickets_go", 60, QuarryTests::clears);
        TecGameTests.test("quarry_at_its_chunks_edge_leaves_the_cable_and_the_barrel_set_against_it", 60, QuarryTests::leavesWhatServesIt);
        TecGameTests.test("quarry_all_on_and_all_off", 40, QuarryTests::allOnOff);
        TecGameTests.test("quarry_refused_map_click_sends_its_map_again", 20, QuarryTests::refusedClick);
        // its grid's cells reach past its arena: alone, so no other test stands in them
        TecGameTests.testAlone("quarry_chooses_every_chunk_without_machines", 40, QuarryTests::clearOfMachines);
        TecGameTests.test("quarry_drops_as_silk_touch_and_fortune", 60, QuarryTests::enchantments);
        TecGameTests.test("quarry_walls_off_liquid_outside_and_takes_liquid_inside", 60, QuarryTests::liquids);
        TecGameTests.test("quarry_takes_container_entities_in_the_area", 60, QuarryTests::entities);
        TecGameTests.test("quarry_takes_item_frames_with_what_they_show_fixed_ones_too", 60, QuarryTests::frames);
        TecGameTests.test("quarry_rolls_an_unopened_chests_loot_as_it_digs_it_and_takes_it_in", 60, QuarryTests::unopened);
        TecGameTests.test("quarry_voids_what_its_filter_marks", 60, QuarryTests::discard);
        TecGameTests.test("quarry_keeps_what_it_digs_with_nowhere_to_put_it", 60, QuarryTests::nowhere);
        TecGameTests.test("quarry_takes_in_a_door_whose_lower_half_breaks_for_want_of_its_upper", 60, QuarryTests::door);
        TecGameTests.test("quarry_skips_a_cell_its_owner_may_not_break", 60, QuarryTests::claims);
        TecGameTests.test("quarry_leaves_a_station_whole_when_a_claim_holds_part_of_it", 60, QuarryTests::stationClaimed);
        TecGameTests.test("quarry_digs_only_once_started_with_power_and_holds_its_map_while_it_digs", 60, QuarryTests::startStop);
        TecGameTests.test("quarry_saved_halfway_through_a_layer_finishes_it_before_going_deeper", 60, QuarryTests::reopened);
        TecGameTests.test("quarry_stopped_and_reopened_digs_a_chunk_chosen_since_from_its_top", 60, QuarryTests::reopenedAndChosen);
        TecGameTests.test("quarry_leaves_a_protected_block_inside_an_allowed_chunk", 60, QuarryTests::protectedBlock);
        TecGameTests.test("quarry_comparator_reads_its_buffer", 60, QuarryTests::comparator);
        TecGameTests.test("quarry_opens_its_screen_to_a_book_clicked_on_it", QuarryTests::bookClicked);
        TecGameTests.test("quarry_advancement_is_earned_by_starting_it", QuarryTests::advancement);
        TecGameTests.test("quarry_started_with_silk_touch_or_fortune_earns_the_quest_books_judge", QuarryTests::startedEnchanted);
        TecGameTests.test("quarry_asks_no_claims_while_it_cannot_dig", 60, QuarryTests::noAskingUnpowered);
        TecGameTests.test("quarry_counts_a_protected_liquid_once", 60, QuarryTests::protectedLiquid);
        TecGameTests.test("quarry_is_heard_where_it_digs_now_and_then", 100, QuarryTests::heardDigging);
        TecGameTests.test("quarry_waiting_on_power_lets_its_chunks_go_until_it_can_go_on", 60, QuarryTests::letGoForPower);
        TecGameTests.test("quarry_waiting_on_room_lets_its_chunks_go_until_it_has_room", 120, QuarryTests::letGoForRoom);
        TecGameTests.test("quarry_fills_a_chest_minecart_under_it", 60, QuarryTests::intoCart);
    }

    /** Its readout's keys (Jade's lines), in order: a translated line's key, else its text. */
    private static List<String> said(QuarryBlockEntity quarry) {
        List<String> keys = new ArrayList<>();
        quarry.readout(line -> keys.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString()));
        return keys;
    }

    /**
     * Started on a trickle of power it digs a block now and then and keeps its chunks; its power cut, it holds them while
     * it waits, and ten seconds digging nothing lets them go - its own too - still started, saying what takes them again
     * (its screen is sent the same); a reopened world leaves them let go; short of a second's digging stored it waits on,
     * and with it takes them again and digs on.
     */
    static void letGoForPower(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        ServerLevel level = helper.getLevel();
        Runnable tick = () -> QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        ChunkPos chunk = quarry.chunkOf(EAST);
        ChunkPos own = ChunkPos.containing(quarry.getBlockPos());
        check(helper, quarry.choose(EAST, true), "the cell east of it is chosen");
        quarry.energy().set(1);
        check(helper, quarry.start(), "it starts with power in store");
        // one FE a tick: a stone (100 FE) every hundred ticks, sooner than it gives up waiting - it digs, slowly, and keeps them
        for (int i = 0; i < 2 * QuarryBlockEntity.LET_GO_AFTER; i++) {
            quarry.energy().set(quarry.energyStored() + 1);
            tick.run();
        }
        check(helper, !quarry.letGo() && quarry.keeps(chunk) && quarry.keeps(own) && dugAt(helper, 4, 3) == 4,
                "on a trickle it digs now and then and keeps its chunks: " + dugAt(helper, 4, 3) + " dug, let go " + quarry.letGo());
        // a tick's digging at full power, so the wait counts from nothing; then one FE, short of any block
        quarry.energy().set((int) quarry.energy().getCapacityAsLong());
        tick.run();
        quarry.energy().set(1);
        for (int i = 1; i < QuarryBlockEntity.LET_GO_AFTER; i++) {
            tick.run();
        }
        check(helper, quarry.machineStatus() == TecStatus.NO_POWER && !quarry.letGo() && quarry.keeps(chunk) && held(helper, quarry, chunk),
                "waiting on power it holds its chunks a while: " + quarry.machineStatus());
        tick.run();
        check(helper, quarry.letGo() && !quarry.keeps(chunk) && !quarry.keeps(own) && !held(helper, quarry, chunk) && !held(helper, quarry, own),
                "ten seconds digging nothing, it lets them go, its own too");
        check(helper, quarry.started() && quarry.machineStatus() == TecStatus.NO_POWER, "still started, waiting for power: " + quarry.machineStatus());
        int goOnAt = (int) Math.ceil(quarry.speed() * QuarryBlockEntity.GO_ON_TICKS) * quarry.cost(1.5F);
        check(helper, quarry.goOnAt() == goOnAt, "it takes them again with a second's digging of stone stored, " + goOnAt + " FE: " + quarry.goOnAt());
        check(helper, said(quarry).contains("gui.nooktech.quarry.let_go.power"), "and says so under its status: " + said(quarry));
        QuarryMenu menu = QuarryMenu.server(0, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), quarry, "", true);
        Component line = QuarryBlockEntity.letGoLine(menu.letGo(), menu.status(), menu.goOnAt());
        check(helper, menu.letGo() && menu.goOnAt() == goOnAt && line != null && line.getContents() instanceof TranslatableContents t
                && t.getKey().equals("gui.nooktech.quarry.let_go.power"), "its screen is sent the same: " + menu.letGo() + ", " + menu.goOnAt());
        // a reopened world: still let go, nothing loaded for it until it can go on
        var registries = level.registryAccess();
        QuarryBlockEntity reopened = new QuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
        reopened.setLevel(level);
        reopened.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, quarry.saveWithoutMetadata(registries)));
        BlockPos corner = helper.absolutePos(CENTRE);
        reopened.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
        QuarryBlockEntity.serverTick(level, reopened.getBlockPos(), reopened.getBlockState(), reopened);
        check(helper, reopened.letGo() && reopened.goOnAt() == goOnAt && !reopened.keeps(chunk) && !held(helper, quarry, chunk),
                "reopened, it is still let go: " + reopened.letGo() + ", " + reopened.goOnAt());
        quarry.energy().set(goOnAt - 1);
        tick.run();
        check(helper, quarry.letGo() && !quarry.keeps(chunk) && quarry.machineStatus() == TecStatus.NO_POWER, "a FE short of it, it waits on");
        quarry.energy().set(goOnAt);
        tick.run();
        check(helper, !quarry.letGo() && quarry.keeps(chunk) && quarry.keeps(own) && held(helper, quarry, chunk)
                && quarry.machineStatus() == TecStatus.QUARRYING, "with it, it takes them again and digs on: " + quarry.machineStatus());
        check(helper, !said(quarry).contains("gui.nooktech.quarry.let_go.power"), "saying nothing more of it: " + said(quarry));
        for (int i = 0; i < 20; i++) {
            tick.run();
        }
        check(helper, emptied(helper, 4) && quarry.machineStatus() == TecStatus.CLEARED, "and clears the cell: " + quarry.machineStatus());
        helper.succeed();
    }

    /**
     * Holding back all it may with nowhere to put it, it holds its chunks while it waits, then lets them go and says it
     * waits for room; a chest with room for five of its eighteen stacks takes them, and with more than half its store
     * still held it waits on, its chunks let go (a hopper letting a chest out slowly would have it take and drop them for
     * every stack); the chest emptied, it takes them again and digs on.
     */
    static void letGoForRoom(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, false);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        ServerLevel level = helper.getLevel();
        Runnable tick = () -> QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        ChunkPos chunk = quarry.chunkOf(EAST);
        check(helper, quarry.choose(EAST, true), "the cell east of it is chosen");
        // all it may hold back, as a world saved with it so brings it back
        var registries = level.registryAccess();
        CompoundTag saved = quarry.saveWithoutMetadata(registries);
        List<ItemStack> held = new ArrayList<>();
        for (int i = 0; i < QuarryBlockEntity.BUFFER_STACKS; i++) {
            held.add(new ItemStack(Items.COBBLESTONE, 64));
        }
        saved.put("held", ItemStack.CODEC.listOf().encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), held).getOrThrow());
        quarry.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        check(helper, quarry.held().size() == QuarryBlockEntity.BUFFER_STACKS && quarry.start(), "eighteen stacks held back, it starts");
        for (int i = 1; i < QuarryBlockEntity.LET_GO_AFTER; i++) {
            tick.run();
        }
        check(helper, quarry.machineStatus() == TecStatus.NO_OUTPUT && !quarry.letGo() && quarry.keeps(chunk) && held(helper, quarry, chunk),
                "with nowhere to put what it holds, it holds its chunks a while: " + quarry.machineStatus());
        tick.run();
        check(helper, quarry.letGo() && !quarry.keeps(chunk) && !held(helper, quarry, chunk) && said(quarry).contains("gui.nooktech.quarry.let_go.room"),
                "ten seconds, and it lets them go, waiting for room: " + said(quarry));
        // a chest with room for five stacks: what it holds is handed on at a hopper's beat, as the game's ticks go
        helper.setBlock(AT.below(), Blocks.CHEST);
        ChestBlockEntity chest = chest(helper);
        for (int slot = 5; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        boolean[] took = {false};
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    check(helper, quarry.held().size() == QuarryBlockEntity.BUFFER_STACKS - 5 && quarry.letGo() && !quarry.keeps(chunk)
                            && quarry.machineStatus() == TecStatus.OUTPUT_BLOCKED, "five stacks handed on, more than half its store held: it waits on, "
                            + quarry.held().size() + " stacks, " + quarry.machineStatus());
                    for (int slot = 5; slot < chest.getContainerSize(); slot++) {
                        chest.setItem(slot, ItemStack.EMPTY);
                    }
                })
                .thenWaitUntil(() -> {
                    took[0] |= quarry.keeps(chunk); // looked at every tick it waits: it holds them only while it digs
                    check(helper, took[0] && !quarry.letGo() && emptied(helper, 4) && quarry.held().isEmpty() && quarry.machineStatus() == TecStatus.CLEARED,
                            "the chest emptied, it takes them again and digs on: took them " + took[0] + ", " + quarry.machineStatus());
                })
                .thenSucceed();
    }

    /**
     * Started, but with too little power to dig the block it has come to, it asks no claim of it: each question is a break
     * event other mods hear (a logging mod), and it asked the same block every tick it stood waiting. Powered again, it
     * asks and digs.
     */
    static void noAskingUnpowered(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        int[] asked = {0};
        Consumer<BreakBlockEvent> count = event -> asked[0]++;
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, count);
        try {
            quarry.choose(WEST, true);
            check(helper, quarry.start(), "it starts");
            int power = quarry.energyStored();
            quarry.energy().set(1);
            ServerLevel level = helper.getLevel();
            // its first tick scopes the job, its map asking at the cell's middle (askClaims): that question is asked once
            QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
            int scoped = asked[0];
            for (int i = 0; i < 20; i++) {
                QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
            }
            check(helper, quarry.machineStatus() == TecStatus.NO_POWER, "it waits for power: " + quarry.machineStatus());
            check(helper, scoped <= 1 && asked[0] == scoped, "and asks nothing while it waits: " + (asked[0] - scoped) + " break events in 20 ticks");
            quarry.energy().set(power);
            for (int i = 0; i < 40; i++) {
                QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(count);
        }
        check(helper, emptied(helper, 0) && asked[0] >= 12, "powered, it asks of each block and digs them: " + asked[0]);
        helper.succeed();
    }

    /**
     * A protected water source in a claim's corner comes to both passes of its layer - the liquids taken out first, then
     * the rest dug - and is left standing, counted once (it read two for one block).
     */
    static void protectedLiquid(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        BlockPos corner = new BlockPos(0, 2, 2);
        helper.setBlock(corner, Blocks.WATER);
        BlockPos guarded = helper.absolutePos(corner);
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(guarded)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            quarry.choose(WEST, true);
            run(helper, quarry, 40);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        check(helper, helper.getBlockState(corner).is(Blocks.WATER), "the guarded water is left standing");
        check(helper, emptied(helper, 0, corner), "the blocks round it are dug");
        check(helper, quarry.protectedLeft() == 1, "and counted once: " + quarry.protectedLeft());
        helper.succeed();
    }

    /**
     * Digging, it is heard where it digs - the block's own break, a little lower and softer - every fourth tick at most,
     * not at every block (a rattle) nor only at the machine.
     */
    static void heardDigging(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        List<PumpkinCarverTests.Heard> heard = PumpkinCarverTests.heard(helper);
        quarry.choose(WEST, true);
        check(helper, quarry.start(), "it starts");
        helper.succeedWhen(() -> {
            check(helper, emptied(helper, 0), "the cell dug");
            List<Long> breaks = PumpkinCarverTests.ticksOf(helper, heard, BlockSounds.event(SoundEvents.STONE.breakSound()), new BlockPos(1, 2, 3), 2.5);
            check(helper, breaks.size() >= 2, "heard where it digs: " + breaks);
            for (int i = 1; i < breaks.size(); i++) {
                check(helper, breaks.get(i) - breaks.get(i - 1) >= 4, "every fourth tick at most: " + breaks);
            }
        });
    }

    /**
     * With a chest minecart on a rail under it and no chest, it finds somewhere to put what it digs and fills the cart, as
     * a hopper fills one (Nookworks' audit of vanilla's item blocks; the user, 2026-11-25).
     */
    static void intoCart(GameTestHelper helper) {
        helper.setBlock(AT.below(), Blocks.RAIL);
        MinecartChest cart = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(AT.below()));
        afterTest(helper, cart::discard);
        QuarryBlockEntity quarry = quarry(helper, false);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(WEST, true) && quarry.start(), "with the cart under it, it starts");
        run(helper, quarry, 40);
        check(helper, emptied(helper, 0), "the cell dug");
        check(helper, countIn(cart, Items.COBBLESTONE) == 12 && quarry.held().isEmpty(),
                "its stone in the cart: " + countIn(cart, Items.COBBLESTONE) + ", held " + quarry.held().size());
        helper.succeed();
    }

    /**
     * Another player's click on its map is refused, and the map sent again as the server holds it, as the Chunk Loader's
     * (the self-check of 2026-11-28: a cell shown chosen that never was stayed so).
     */
    static void refusedClick(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        quarry.setOwner(java.util.UUID.randomUUID());
        ServerPlayer other = TecGameTests.serverPlayer(helper);
        QuarryMenu menu = QuarryMenu.server(0, other.getInventory(), quarry, "", false);
        menu.sendAllDataToRemote();
        it.unimi.dsi.fastutil.ints.IntList remote = SelfCheckTests.remoteData(menu);
        int sent = remote.getInt(0);
        remote.set(0, sent ^ 1);
        long before = quarry.chosenCells();
        check(helper, !menu.clickMenuButton(other, QuarryMenu.CHOOSE) && quarry.chosenCells() == before, "another's click on the map refused");
        check(helper, remote.getInt(0) == sent, "and the map sent again as it is: " + remote.getInt(0) + " for " + sent);
        helper.succeed();
    }

    private static QuarryBlockEntity quarry(GameTestHelper helper, boolean chest) {
        if (chest) {
            helper.setBlock(AT.below(), Blocks.CHEST);
        }
        helper.setBlock(AT, TecBlocks.QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        QuarryBlockEntity quarry = helper.getBlockEntity(AT, QuarryBlockEntity.class);
        quarry.setOwner(UUID.randomUUID());
        quarry.energy().set((int) quarry.energy().getCapacityAsLong());
        BlockPos corner = helper.absolutePos(CENTRE);
        quarry.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
        // its tickets go with it, whatever the test leaves
        afterTest(helper, () -> helper.getLevel().setBlock(helper.absolutePos(AT), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        return quarry;
    }

    /** Fills cell {@code minX}.. (two by two, x and z from z 2) three layers deep with {@code state}. */
    private static void fill(GameTestHelper helper, int minX, BlockState state) {
        for (int x = minX; x < minX + 2; x++) {
            for (int z = 2; z < 4; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(new BlockPos(x, y, z), state);
                }
            }
        }
    }

    /** Starts it, as its owner's Start, and ticks it {@code ticks} times. */
    private static void run(GameTestHelper helper, QuarryBlockEntity quarry, int ticks) {
        quarry.start();
        ServerLevel level = helper.getLevel();
        for (int i = 0; i < ticks; i++) {
            QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        }
    }

    private static ItemStack book(GameTestHelper helper, ResourceKey<Enchantment> key, int level) {
        return EnchantmentHelper.createBook(new EnchantmentInstance(
                helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key), level));
    }

    private static ChestBlockEntity chest(GameTestHelper helper) {
        return helper.getBlockEntity(AT.below(), ChestBlockEntity.class);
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

    static void clears(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        BlockPos bedrock = new BlockPos(4, 1, 2);
        helper.setBlock(bedrock, Blocks.BEDROCK);
        BlockPos box = new BlockPos(5, 2, 3);
        helper.setBlock(box, Blocks.CHEST);
        helper.getBlockEntity(box, ChestBlockEntity.class).setItem(4, new ItemStack(Items.DIAMOND, 5));
        check(helper, !quarry.choose(QuarryBlockEntity.CENTRE, true), "its own cell is never chosen");
        check(helper, quarry.choose(EAST, true), "the cell east of it is chosen");
        ChunkPos chunk = quarry.chunkOf(EAST);
        run(helper, quarry, 1);
        check(helper, quarry.keeps(chunk) && held(helper, quarry, chunk), "it holds a ticket on the cell's chunk while it works");
        check(helper, quarry.machineStatus() == TecStatus.QUARRYING, "it digs: " + quarry.machineStatus());
        run(helper, quarry, 30);
        check(helper, emptied(helper, 4, bedrock) && helper.getBlockState(bedrock).is(Blocks.BEDROCK), "the cell is cleared, the bedrock left");
        ChestBlockEntity chest = chest(helper);
        check(helper, countIn(chest, Items.COBBLESTONE) == 10, "its stone as cobblestone below: " + countIn(chest, Items.COBBLESTONE));
        check(helper, countIn(chest, Items.DIAMOND) == 5 && countIn(chest, Items.CHEST) == 1, "the chest and what was in it taken in too");
        check(helper, quarry.machineStatus() == TecStatus.CLEARED, "done: " + quarry.machineStatus());
        check(helper, !quarry.keeps(chunk) && !held(helper, quarry, chunk), "done, it lets its tickets go");
        check(helper, quarry.energyStored() < quarry.energy().getCapacityAsLong(), "it paid for the digging");
        check(helper, QuarryBlockEntity.costOf(1.5F, 0, 0) == 100 && QuarryBlockEntity.costOf(3.0F, 0, 0) == 160
                && QuarryBlockEntity.costOf(1.5F, 5, 0) == 200, "stone 100 FE, deepslate 160, stone at Efficiency V 200: "
                + QuarryBlockEntity.costOf(1.5F, 0, 0) + ", " + QuarryBlockEntity.costOf(3.0F, 0, 0) + ", " + QuarryBlockEntity.costOf(1.5F, 5, 0));
        // its first second: ten stone and the chest dug
        check(helper, quarry.pace() == 11 && quarry.guiExtra() == 11, "its pace, blocks a second, for its screen: " + quarry.pace());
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
        helper.setBlock(at, TecBlocks.QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        QuarryBlockEntity quarry = helper.getBlockEntity(at, QuarryBlockEntity.class);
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
        check(helper, quarry.choose(EAST, true) && quarry.choose(QuarryBlockEntity.CENTRE - QuarryBlockEntity.SIDE, true), "the cells east and north of it are chosen");
        run(helper, quarry, 40);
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
     * A door in a chosen cell: dug top-down, its upper half drops nothing and its lower half breaks for want of it,
     * dropping the door beside the dug block - taken in all the same, not left lying in the hole.
     */
    static void door(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        helper.setBlock(new BlockPos(4, 1, 2), Blocks.STONE);
        BlockState door = Blocks.OAK_DOOR.defaultBlockState();
        helper.setBlock(new BlockPos(4, 2, 2), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
        helper.setBlock(new BlockPos(4, 3, 2), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        check(helper, quarry.choose(EAST, true), "the cell east of it is chosen");
        run(helper, quarry, 30);
        check(helper, countIn(chest(helper), Items.OAK_DOOR) == 1, "the door taken in: " + countIn(chest(helper), Items.OAK_DOOR));
        check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "nothing left lying");
        helper.succeed();
    }

    /** Whether NeoForge holds a ticket of the quarry on {@code chunk}: let go of to see, and taken again if it was. */
    private static boolean held(GameTestHelper helper, QuarryBlockEntity quarry, ChunkPos chunk) {
        ServerLevel level = helper.getLevel();
        boolean had = Quarries.TICKETS.forceChunk(level, quarry.getBlockPos(), chunk.x(), chunk.z(), false, false);
        if (had) {
            Quarries.TICKETS.forceChunk(level, quarry.getBlockPos(), chunk.x(), chunk.z(), true, false);
        }
        return had;
    }

    static void enchantments(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        ItemStack silk = book(helper, Enchantments.SILK_TOUCH, 1);
        ItemStack fortune = book(helper, Enchantments.FORTUNE, 3);
        check(helper, quarry.canPlaceItem(0, silk), "a Silk Touch book goes in");
        quarry.setItem(0, silk);
        check(helper, !quarry.canPlaceItem(1, fortune), "Fortune never beside Silk Touch, as an anvil has it");
        check(helper, quarry.canPlaceItem(1, book(helper, Enchantments.EFFICIENCY, 5)), "Efficiency beside it");
        check(helper, !quarry.canPlaceItem(1, book(helper, Enchantments.SHARPNESS, 5)), "a book of nothing it works with stays out");
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        // water just outside the east cell, walled off with stone rather than cobblestone while it digs with Silk Touch
        BlockPos water = new BlockPos(6, 2, 2);
        helper.setBlock(water.below(), Blocks.STONE);
        helper.setBlock(water, Blocks.WATER);
        afterTest(helper, () -> helper.getLevel().setBlock(helper.absolutePos(water), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        check(helper, countIn(chest(helper), Items.STONE) == 12 && countIn(chest(helper), Items.COBBLESTONE) == 0,
                "with Silk Touch, stone as stone: " + countIn(chest(helper), Items.STONE));
        check(helper, helper.getBlockState(water).is(Blocks.STONE), "the water outside walled off with stone: " + helper.getBlockState(water));
        quarry.setItem(0, ItemStack.EMPTY);
        check(helper, quarry.canPlaceItem(0, fortune), "with the Silk Touch book out, Fortune goes in");
        quarry.setItem(0, fortune);
        fill(helper, 0, Blocks.COAL_ORE.defaultBlockState());
        quarry.choose(WEST, true);
        run(helper, quarry, 30);
        int coal = countIn(chest(helper), Items.COAL);
        check(helper, emptied(helper, 0) && coal > 12, "with Fortune III, twelve coal ore give more than twelve coal: " + coal);
        check(helper, quarry.getItem(0).is(Items.ENCHANTED_BOOK), "its books are never used up");
        helper.succeed();
    }

    static void liquids(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        // just outside the cell: water against its east edge, flowing lava against its west (in the quarry's own cell), a
        // waterlogged slab against its south; water inside it at the top
        BlockPos water = new BlockPos(6, 2, 2);
        BlockPos lava = new BlockPos(3, 1, 3);
        BlockPos slab = new BlockPos(4, 3, 4);
        BlockPos inside = new BlockPos(4, 3, 3);
        helper.setBlock(water, Blocks.WATER);
        helper.setBlock(lava, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 3));
        helper.setBlock(slab, Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        helper.setBlock(inside, Blocks.WATER);
        afterTest(helper, () -> {
            for (BlockPos pos : List.of(water, lava, slab)) {
                helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        });
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        check(helper, emptied(helper, 4), "the cell is cleared, the water inside taken out - no cobblestone left in it");
        check(helper, helper.getBlockState(water).is(Blocks.COBBLESTONE), "the water just outside is cobblestone now: " + helper.getBlockState(water));
        check(helper, helper.getBlockState(lava).is(Blocks.COBBLESTONE), "so is the flowing lava: " + helper.getBlockState(lava));
        BlockState drained = helper.getBlockState(slab);
        check(helper, drained.is(Blocks.OAK_SLAB) && !drained.getValue(BlockStateProperties.WATERLOGGED),
                "the waterlogged slab outside is kept, its water let out: " + drained);
        check(helper, countIn(chest(helper), Items.COBBLESTONE) == 11, "its walls cost it no stone of its own: " + countIn(chest(helper), Items.COBBLESTONE));
        helper.succeed();
    }

    /**
     * A chest minecart resting in the cell (as one from a mineshaft falls into the hole) and an armor stand wearing a
     * helmet: broken as a player would break them, their contents and themselves taken in, the entities gone.
     */
    static void entities(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        for (int x = 4; x < 6; x++) {
            for (int z = 2; z < 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        MinecartChest cart = helper.spawn(EntityTypes.CHEST_MINECART, new Vec3(4.5, 2, 2.5));
        cart.setItem(0, new ItemStack(Items.DIAMOND, 3));
        ArmorStand stand = helper.spawn(EntityTypes.ARMOR_STAND, new Vec3(5.5, 2, 3.5));
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        afterTest(helper, () -> {
            cart.discard();
            stand.discard();
        });
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        ChestBlockEntity chest = chest(helper);
        check(helper, !cart.isAlive() && !stand.isAlive(), "the cart and the stand are gone");
        check(helper, countIn(chest, Items.DIAMOND) == 3 && countIn(chest, Items.CHEST_MINECART) == 1,
                "the cart's loot and the cart taken in: " + countIn(chest, Items.DIAMOND) + ", " + countIn(chest, Items.CHEST_MINECART));
        check(helper, countIn(chest, Items.ARMOR_STAND) == 1 && countIn(chest, Items.IRON_HELMET) == 1, "the stand and its helmet taken in");
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 2));
        check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4)).isEmpty(), "nothing left lying in the hole");
        helper.succeed();
    }

    /**
     * Item frames in the cell (the user, 2026-11-19: 「クァーリーって額縁は回収しないのかな」): one lying on the floor showing
     * a bone, and a dark oak frame of Nookworks' on a wall showing paper, are taken in as a player would take them - the
     * frame and what it shows, each as its own item - before the block they hang on is dug. A fixed frame (a structure's,
     * or one summoned so: no player's blow takes it) is taken in too, with its book - left, it hung in the air over the
     * pit for good (the user: 「固定された額縁もきれいに回収できる方が良いと思います」); so is one fixed and invulnerable, whose
     * diamond, set never to drop, is not.
     */
    static void frames(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        ServerLevel level = helper.getLevel();
        for (int x = 4; x < 6; x++) {
            for (int z = 2; z < 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        helper.setBlock(new BlockPos(5, 2, 3), Blocks.STONE);
        ItemFrame floor = new ItemFrame(level, helper.absolutePos(new BlockPos(4, 2, 2)), Direction.UP);
        floor.setItem(new ItemStack(Items.BONE), false);
        level.addFreshEntity(floor);
        // hung on the stone south of it, facing north
        ItemFrame wall = new NookItemFrame(ModEntities.DARK_OAK_ITEM_FRAME.get(), level, helper.absolutePos(new BlockPos(5, 2, 2)), Direction.NORTH);
        wall.setItem(new ItemStack(Items.PAPER), false);
        level.addFreshEntity(wall);
        // on the floor beside it, fixed; and over the wall's stone, fixed and invulnerable, its diamond set never to drop
        BlockPos fixedAt = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos sealedAt = helper.absolutePos(new BlockPos(5, 3, 3));
        var commands = level.getServer().getCommands();
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        commands.performPrefixedCommand(source, "summon minecraft:item_frame " + fixedAt.getX() + " " + fixedAt.getY() + " " + fixedAt.getZ()
                + " {Facing:1b,Fixed:1b,Item:{id:\"minecraft:book\",count:1}}");
        commands.performPrefixedCommand(source, "summon minecraft:item_frame " + sealedAt.getX() + " " + sealedAt.getY() + " " + sealedAt.getZ()
                + " {Facing:1b,Fixed:1b,Invulnerable:1b,ItemDropChance:0.0f,Item:{id:\"minecraft:diamond\",count:1}}");
        List<ItemFrame> fixed = level.getEntitiesOfClass(ItemFrame.class, new AABB(fixedAt).minmax(new AABB(sealedAt)),
                frame -> frame != floor && frame != wall);
        afterTest(helper, () -> {
            floor.discard();
            wall.discard();
            fixed.forEach(ItemFrame::discard);
        });
        check(helper, fixed.size() == 2 && fixed.stream().anyMatch(frame -> frame.getItem().is(Items.BOOK))
                && fixed.stream().anyMatch(frame -> frame.getItem().is(Items.DIAMOND) && frame.isInvulnerable()),
                "two fixed frames are set, one showing a book, one invulnerable showing a diamond: " + fixed.size());
        // no blow takes a fixed frame down, and with its block gone it stays: what a player meets
        ItemFrame book = fixed.stream().filter(frame -> frame.getItem().is(Items.BOOK)).findFirst().orElseThrow();
        check(helper, !book.hurtServer(level, level.damageSources().generic(), 1.0F) && book.isAlive() && book.survives(), "no blow takes a fixed frame down");
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        ChestBlockEntity chest = chest(helper);
        check(helper, emptied(helper, 4), "the cell is cleared");
        check(helper, !floor.isAlive() && countIn(chest, Items.BONE) == 1, "the frame on the floor and its bone are taken in: " + countIn(chest, Items.BONE));
        check(helper, !wall.isAlive() && countIn(chest, ModItems.DARK_OAK_ITEM_FRAME.get()) == 1 && countIn(chest, Items.PAPER) == 1,
                "Nookworks' frame on the wall and its paper too: " + countIn(chest, ModItems.DARK_OAK_ITEM_FRAME.get()) + ", " + countIn(chest, Items.PAPER));
        check(helper, fixed.stream().noneMatch(ItemFrame::isAlive) && countIn(chest, Items.BOOK) == 1,
                "the fixed frames are taken in too, the book with its frame: " + countIn(chest, Items.BOOK));
        check(helper, countIn(chest, Items.ITEM_FRAME) == 3, "three frames of vanilla's in all: " + countIn(chest, Items.ITEM_FRAME));
        check(helper, countIn(chest, Items.DIAMOND) == 0, "a diamond set never to drop is not handed out: " + countIn(chest, Items.DIAMOND));
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 2));
        check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4)).isEmpty(), "nothing left lying in the hole");
        helper.succeed();
    }

    /**
     * A chest and a barrel whose loot nobody has rolled yet (a dungeon's, a village's), dug: their loot is rolled as they
     * break - as when a player breaks one unopened, with no player's luck - and taken in with the chest and the barrel.
     * What they give is what their table and seed give (the user, 2026-11-19: 「まだ中身が決まってないチェストや樽を掘ったときは、
     * どうなる？」).
     */
    static void unopened(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        ServerLevel level = helper.getLevel();
        BlockPos[] boxes = {new BlockPos(4, 1, 2), new BlockPos(5, 1, 3)};
        helper.setBlock(boxes[0], Blocks.CHEST);
        helper.setBlock(boxes[1], Blocks.BARREL);
        Map<Item, Integer> loot = new HashMap<>();
        for (int i = 0; i < boxes.length; i++) {
            RandomizableContainerBlockEntity box = helper.getBlockEntity(boxes[i], RandomizableContainerBlockEntity.class);
            box.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 4242L + i);
            // what that table and seed give at that place, rolled apart
            SimpleContainer rolled = new SimpleContainer(27);
            LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(boxes[i])))
                    .create(LootContextParamSets.CHEST);
            level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.SIMPLE_DUNGEON).fill(rolled, params, 4242L + i);
            for (int slot = 0; slot < rolled.getContainerSize(); slot++) {
                ItemStack stack = rolled.getItem(slot);
                if (!stack.isEmpty()) {
                    loot.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
            }
            check(helper, box.getLootTable() != null, "its loot is not rolled yet");
        }
        check(helper, !loot.isEmpty(), "the table gives something");
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        check(helper, emptied(helper, 4), "the cell is cleared");
        ChestBlockEntity chest = chest(helper);
        Map<Item, Integer> got = new HashMap<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (!chest.getItem(slot).isEmpty()) {
                got.merge(chest.getItem(slot).getItem(), chest.getItem(slot).getCount(), Integer::sum);
            }
        }
        quarry.held().forEach(stack -> got.merge(stack.getItem(), stack.getCount(), Integer::sum));
        check(helper, got.getOrDefault(Items.CHEST, 0) == 1 + loot.getOrDefault(Items.CHEST, 0)
                && got.getOrDefault(Items.BARREL, 0) == 1 + loot.getOrDefault(Items.BARREL, 0), "the chest and the barrel themselves are taken in");
        got.merge(Items.CHEST, -1, Integer::sum);
        got.merge(Items.BARREL, -1, Integer::sum);
        got.values().removeIf(count -> count == 0);
        check(helper, got.equals(loot), "and their loot, rolled as they broke: " + got + ", for " + loot);
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 2));
        check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4)).isEmpty(), "nothing left lying in the hole");
        helper.succeed();
    }

    static void discard(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        quarry.discard().setItem(0, new ItemStack(Items.COBBLESTONE));
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        helper.setBlock(new BlockPos(4, 3, 2), Blocks.DIRT);
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        ChestBlockEntity chest = chest(helper);
        check(helper, emptied(helper, 4), "the cell is cleared");
        check(helper, countIn(chest, Items.COBBLESTONE) == 0 && countIn(chest, Items.DIRT) == 1, "the cobblestone voided, the dirt kept");
        helper.succeed();
    }

    static void nowhere(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, false);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        int held = quarry.held().stream().filter(stack -> stack.is(Items.COBBLESTONE)).mapToInt(ItemStack::getCount).sum();
        check(helper, held == 12, "what it dug kept in it: " + held);
        BlockPos at = helper.absolutePos(AT);
        check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4)).isEmpty(), "nothing dropped");
        helper.succeed();
    }

    /**
     * A cell chosen: nothing dug till Start, which takes no power-less press; started, it digs and its map is held; Stop
     * halts it where it is, and Start again goes on; done, it waits for Start again.
     */
    static void startStop(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        ServerLevel level = helper.getLevel();
        Runnable tick = () -> QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        check(helper, quarry.choose(EAST, true), "the cell east of it is chosen");
        for (int i = 0; i < 10; i++) {
            tick.run();
        }
        check(helper, !quarry.started() && quarry.machineStatus() == TecStatus.READY && !emptied(helper, 4) && quarry.layer() == Integer.MIN_VALUE,
                "chosen, it waits for Start: " + quarry.machineStatus());
        int power = quarry.energyStored();
        quarry.energy().set(0);
        tick.run();
        check(helper, quarry.machineStatus() == TecStatus.NO_POWER && !quarry.start(), "with no power it says so, and does not start");
        quarry.energy().set(power);
        check(helper, quarry.start() && quarry.started(), "with power, it starts");
        tick.run();
        tick.run();
        check(helper, quarry.machineStatus() == TecStatus.QUARRYING && !quarry.choose(WEST, true) && !quarry.choose(EAST, false),
                "it digs, its map held: " + quarry.machineStatus());
        check(helper, quarry.halt() && !quarry.started(), "Stop halts it");
        int layer = quarry.layer();
        tick.run();
        check(helper, quarry.machineStatus() == TecStatus.READY && quarry.layer() == layer, "stopped where it was: layer " + quarry.layer());
        check(helper, quarry.start(), "and starts again");
        for (int i = 0; i < 30; i++) {
            tick.run();
        }
        check(helper, emptied(helper, 4) && quarry.machineStatus() == TecStatus.CLEARED && !quarry.started(), "done, it waits for Start again");
        check(helper, quarry.choose(WEST, true) && !quarry.started(), "a cell chosen afterwards does not start it");
        helper.succeed();
    }

    /** How many of cell {@code minX}..'s four places at height {@code y} are dug (air). */
    private static int dugAt(GameTestHelper helper, int minX, int y) {
        int dug = 0;
        for (int x = minX; x < minX + 2; x++) {
            for (int z = 2; z < 4; z++) {
                if (helper.getBlockState(new BlockPos(x, y, z)).isAir()) {
                    dug++;
                }
            }
        }
        return dug;
    }

    /**
     * Saved halfway through a layer, as a world closed while it digs, and loaded into a new block entity, as the world
     * opened again makes one (the user, 2026-10-31: 「クァーリー途中でワールド閉じて、戻ってきたら、掘りかけのところちょっとだけ
     * バグってた」): it goes on with that layer where it stopped - the west cell's top dug, the east cell's not - and goes no
     * deeper anywhere before the layer is done, so no part of a layer is left standing over a dug one.
     */
    static void reopened(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(EAST, true) && quarry.choose(WEST, true), "both cells chosen");
        ServerLevel level = helper.getLevel();
        quarry.start();
        for (int i = 0; i < 200 && dugAt(helper, 0, 3) < 4; i++) {
            QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        }
        check(helper, dugAt(helper, 0, 3) == 4 && dugAt(helper, 4, 3) == 0, "halfway through its top layer: the west cell's dug ("
                + dugAt(helper, 0, 3) + "), the east cell's not (" + dugAt(helper, 4, 3) + ")");
        var registries = level.registryAccess();
        CompoundTag saved = quarry.saveWithoutMetadata(registries);
        QuarryBlockEntity reopened = new QuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
        reopened.setLevel(level);
        reopened.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        BlockPos corner = helper.absolutePos(CENTRE);
        reopened.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
        check(helper, reopened.started() && reopened.layer() == quarry.layer(), "loaded, it is still started, on the same layer: "
                + reopened.layer() + " (was " + quarry.layer() + ")");
        for (int i = 0; i < 120 && !(emptied(helper, 0) && emptied(helper, 4)); i++) {
            QuarryBlockEntity.serverTick(level, reopened.getBlockPos(), reopened.getBlockState(), reopened);
            boolean deeper = dugAt(helper, 0, 2) + dugAt(helper, 4, 2) > 0;
            check(helper, !deeper || dugAt(helper, 4, 3) == 4, "nothing under the top layer dug while the east cell's top stands: tick " + i);
        }
        check(helper, emptied(helper, 0) && emptied(helper, 4) && reopened.machineStatus() == TecStatus.CLEARED,
                "and it clears both: " + reopened.machineStatus());
        helper.succeed();
    }

    /**
     * Stopped under its top layer, saved and loaded, then given another cell before Start: that cell is dug from its top,
     * not only from the layer it had reached (U5-1: its upper part was left standing over the pit, the cell shown cleared).
     */
    static void reopenedAndChosen(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(WEST, true), "the west cell chosen");
        ServerLevel level = helper.getLevel();
        quarry.start();
        for (int i = 0; i < 200 && dugAt(helper, 0, 2) < 4; i++) {
            QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        }
        check(helper, dugAt(helper, 0, 2) == 4 && quarry.halt(), "stopped under its top layer: " + quarry.layer());
        var registries = level.registryAccess();
        CompoundTag saved = quarry.saveWithoutMetadata(registries);
        QuarryBlockEntity reopened = new QuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
        reopened.setLevel(level);
        reopened.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        BlockPos corner = helper.absolutePos(CENTRE);
        reopened.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
        check(helper, reopened.choose(EAST, true) && reopened.start(), "loaded, the east cell chosen and started again");
        for (int i = 0; i < 200 && !(emptied(helper, 0) && emptied(helper, 4)); i++) {
            QuarryBlockEntity.serverTick(level, reopened.getBlockPos(), reopened.getBlockState(), reopened);
        }
        check(helper, emptied(helper, 4) && emptied(helper, 0), "both cleared, the east cell from its top: " + dugAt(helper, 4, 3) + " dug at its top");
        helper.succeed();
    }

    /**
     * A Ropeway Station with its foot alone in a claim: left whole, its frame not dug with the foot coming down after it, as
     * the Large Quarry leaves one (the review of 2026-12-14; LargeQuarryTests#stationClaimed).
     */
    static void stationClaimed(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        BlockPos foot = new BlockPos(0, 1, 2);
        RopewayTests.station(helper, foot);
        BlockPos claimed = helper.absolutePos(foot);
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(claimed)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            quarry.choose(WEST, true);
            run(helper, quarry, 60);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        for (int part = 0; part < dev.nooktech.ropeway.RopewayStationBlock.HEIGHT; part++) {
            BlockState state = helper.getBlockState(foot.above(part));
            check(helper, state.is(TecBlocks.ROPEWAY_STATION.get()) && state.getValue(dev.nooktech.ropeway.RopewayStationBlock.PART) == part,
                    "the station left whole: " + part + " " + state);
        }
        helper.succeed();
    }

    static void claims(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        List<BlockPos> claimed = new ArrayList<>();
        for (int x = 4; x < 6; x++) {
            for (int z = 2; z < 4; z++) {
                for (int y = 0; y <= 4; y++) {
                    claimed.add(helper.absolutePos(new BlockPos(x, y, z)));
                }
            }
        }
        Consumer<BreakBlockEvent> claim = event -> {
            if (claimed.contains(event.getPos())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            quarry.choose(EAST, true);
            quarry.choose(WEST, true);
            run(helper, quarry, 40);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        check(helper, emptied(helper, 0), "the cell it may dig is cleared");
        check(helper, helper.getBlockState(new BlockPos(4, 3, 2)).is(Blocks.STONE) && helper.getBlockState(new BlockPos(5, 1, 3)).is(Blocks.STONE),
                "the claimed cell is left whole");
        check(helper, (quarry.deniedCells() >>> EAST & 1L) != 0, "and shown so on its map");
        check(helper, quarry.machineStatus() == TecStatus.CLAIMED, "with only the claimed cell left, it says so: " + quarry.machineStatus());
        helper.succeed();
    }

    /**
     * A block its owner may not break inside a cell they may (asked at its middle): a claim's corner. It is asked of on its
     * own as it is come to, and left standing, the blocks round it dug, and Jade counts it.
     */
    static void protectedBlock(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        BlockPos corner = new BlockPos(0, 2, 2);
        BlockPos guarded = helper.absolutePos(corner);
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(guarded)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            quarry.choose(WEST, true);
            run(helper, quarry, 40);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        check(helper, (quarry.deniedCells() >>> WEST & 1L) == 0, "the cell is let in by what is asked at its middle");
        check(helper, helper.getBlockState(corner).is(Blocks.STONE), "the guarded block is left standing");
        check(helper, emptied(helper, 0, corner), "the blocks round it are dug");
        check(helper, quarry.protectedLeft() == 1, "and counted: " + quarry.protectedLeft());
        helper.succeed();
    }

    /**
     * A comparator reads what it holds back for want of a chest, not its books: with books in and nothing held, 0; with a
     * stack held, 1 to 15 - the same through its block.
     */
    static void comparator(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, false);
        quarry.setItem(0, book(helper, Enchantments.EFFICIENCY, 5));
        quarry.setItem(1, book(helper, Enchantments.UNBREAKING, 3));
        check(helper, quarry.comparatorSignal() == 0, "its books are not read: nothing held, 0, not 15: " + quarry.comparatorSignal());
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        quarry.choose(EAST, true);
        run(helper, quarry, 20);
        int signal = quarry.comparatorSignal();
        check(helper, !quarry.held().isEmpty() && signal >= 1 && signal < 15, "a stack held back reads low, not full: " + signal);
        int read = helper.getBlockState(AT).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(AT), Direction.NORTH);
        check(helper, read == signal, "the same through its block: " + read);
        helper.succeed();
    }

    /**
     * A book clicked on it opens its screen and stays in hand, the book slots left as they were: nothing goes into a machine
     * by a click (the click rules, 2026-11-05).
     */
    static void bookClicked(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(AT);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        ItemStack efficiency = book(helper, Enchantments.EFFICIENCY, 5);
        InteractionResult first = helper.getBlockState(AT).useItemOn(efficiency, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, first == InteractionResult.TRY_WITH_EMPTY_HAND && efficiency.getCount() == 1 && quarry.level(Enchantments.EFFICIENCY) == 0
                && quarry.getItem(0).isEmpty(), "a book clicked on it opens its screen, not going in: " + first);
        helper.succeed();
    }

    /**
     * All on chooses every chunk of its map but its own, All off lets them all go - as the Chunk Loader's (the user,
     * 2026-11-14); not while it digs, and no one's but its owner's.
     */
    static void allOnOff(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        ServerPlayer other = TecGameTests.serverPlayer(helper);
        QuarryMenu menu = QuarryMenu.server(0, player.getInventory(), quarry, "", true);
        quarry.setOwner(null);
        check(helper, !menu.clickMenuButton(player, QuarryMenu.ALL_OFF) && quarry.owner() == null,
                "All off on one of no owner, nothing to let go, claims nothing");
        quarry.setOwner(player.getUUID());
        check(helper, menu.clickMenuButton(player, QuarryMenu.ALL_ON) && Long.bitCount(quarry.chosenCells()) == QuarryBlockEntity.CELLS - 1
                && (quarry.chosenCells() & 1L << QuarryBlockEntity.CENTRE) == 0, "All on: every chunk but its own: " + Long.bitCount(quarry.chosenCells()));
        QuarryMenu theirs = QuarryMenu.server(0, other.getInventory(), quarry, "", false);
        check(helper, !theirs.clickMenuButton(other, QuarryMenu.ALL_OFF) && Long.bitCount(quarry.chosenCells()) == QuarryBlockEntity.CELLS - 1,
                "no one else lets them go");
        check(helper, menu.clickMenuButton(player, QuarryMenu.ALL_OFF) && quarry.chosenCells() == 0, "All off: every one let go");
        check(helper, !theirs.clickMenuButton(other, QuarryMenu.ALL_ON) && quarry.chosenCells() == 0, "no one else chooses them");
        check(helper, menu.clickMenuButton(player, QuarryMenu.CHOOSE + EAST) && menu.clickMenuButton(player, QuarryMenu.START) && quarry.started(),
                "one chosen, started");
        check(helper, !menu.clickMenuButton(player, QuarryMenu.ALL_ON) && !menu.clickMenuButton(player, QuarryMenu.ALL_OFF)
                && Long.bitCount(quarry.chosenCells()) == 1, "while it digs, its map is held");
        helper.succeed();
    }

    /**
     * Every chunk of its map without a player's machine (the user, 2026-11-14: a base under a chunk it dug was taken whole
     * into it): a chest or a crafting table set down in a cell keeps it unchosen, at the floor it digs to and at its top
     * too, and a Mob Data Bank (no inventory, no screen of its own: counted by its owner); a chest the chunk was made with
     * (NaturalBlocks), a chest whose loot nobody has rolled and a spawner do not; its own cell never. A press that only
     * lets cells go claims no Quarry of no owner (the self-review of 2026-11-15). Not while it digs.
     */
    static void clearOfMachines(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        quarry.setOwner(player.getUUID());
        QuarryMenu menu = QuarryMenu.server(0, player.getInventory(), quarry, "", true);
        // a cell is two blocks, its column and row from the grid's corner, six west and north of CENTRE; dug y 1 to 3
        int[][] cells = {{2, 2}, {4, 2}, {2, 4}, {4, 4}, {6, 2}, {6, 4}, {2, 6}, {4, 6}};
        int[] ys = {2, 2, 2, 2, 1, 3, 2, 2};
        BlockPos[] at = new BlockPos[cells.length];
        for (int i = 0; i < cells.length; i++) {
            at[i] = new BlockPos(CENTRE.getX() - 6 + cells[i][0] * 2, ys[i], CENTRE.getZ() - 6 + cells[i][1] * 2);
        }
        helper.setBlock(at[0], Blocks.CHEST);
        helper.setBlock(at[1], Blocks.CRAFTING_TABLE);
        helper.setBlock(at[2], Blocks.CHEST);
        helper.setBlock(at[3], Blocks.SPAWNER);
        helper.setBlock(at[4], Blocks.CHEST); // at the floor it digs to
        helper.setBlock(at[5], Blocks.CRAFTING_TABLE); // at its top
        helper.setBlock(at[6], Blocks.CHEST);
        helper.getBlockEntity(at[6], net.minecraft.world.level.block.entity.ChestBlockEntity.class).setLootTable(
                net.minecraft.world.level.storage.loot.BuiltInLootTables.SIMPLE_DUNGEON, 1L); // a dungeon's, never opened
        helper.setBlock(at[7], TecBlocks.MOB_DATA_BANK.get());
        var level = helper.getLevel();
        BlockPos natural = helper.absolutePos(at[2]);
        dev.nooktech.chunk.NaturalBlocks.mark(level.getChunkAt(natural), natural);
        TecGameTests.afterTest(helper, () -> dev.nooktech.chunk.NaturalBlocks.unmark(level, natural));
        check(helper, menu.clickMenuButton(player, QuarryMenu.CLEAR_OF_MACHINES), "pressed, it chose something");
        long chosen = quarry.chosenCells();
        int[] index = new int[cells.length];
        for (int i = 0; i < cells.length; i++) {
            index[i] = cells[i][1] * QuarryBlockEntity.SIDE + cells[i][0];
        }
        check(helper, (chosen & 1L << index[0]) == 0 && (chosen & 1L << index[1]) == 0, "a cell with a chest or a crafting table set down is left");
        check(helper, (chosen & 1L << index[4]) == 0 && (chosen & 1L << index[5]) == 0, "at the floor it digs to and at its top too");
        check(helper, (chosen & 1L << index[7]) == 0, "a Mob Data Bank's cell is left");
        check(helper, (chosen & 1L << index[2]) != 0 && (chosen & 1L << index[3]) != 0 && (chosen & 1L << index[6]) != 0,
                "one with the chunk's own chest, a chest nobody has opened or a spawner is chosen");
        check(helper, (chosen & 1L << QuarryBlockEntity.CENTRE) == 0, "its own never");
        // of no owner: a press that only lets a cell go claims nothing
        quarry.setOwner(null);
        check(helper, quarry.choose(index[0], true) && menu.clickMenuButton(player, QuarryMenu.CLEAR_OF_MACHINES)
                && quarry.owner() == null && quarry.chosenCells() == chosen, "only letting a cell go, it stays no one's");
        quarry.setOwner(player.getUUID());
        check(helper, menu.clickMenuButton(player, QuarryMenu.START) && quarry.started(), "started");
        check(helper, !menu.clickMenuButton(player, QuarryMenu.ALL_OFF) && !menu.clickMenuButton(player, QuarryMenu.CLEAR_OF_MACHINES)
                && quarry.chosenCells() == chosen, "while it digs, its map is held");
        helper.succeed();
    }

    /**
     * Choosing a chunk earns nothing - it digs nothing; Start without power neither; started digging, it is earned. Its
     * twelve blocks dug count to its owner; started with no Silk Touch or Fortune, the quest book's judge of those is not
     * earned.
     */
    static void advancement(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        quarry.setOwner(player.getUUID());
        QuarryMenu menu = QuarryMenu.server(0, player.getInventory(), quarry, "", true);
        check(helper, menu.clickMenuButton(player, QuarryMenu.CHOOSE + EAST) && !TecGameTests.earned(helper, player, TecTriggers.QUARRY_STARTED),
                "a chunk chosen earns nothing");
        int full = (int) quarry.energy().getCapacityAsLong();
        quarry.energy().set(0);
        check(helper, !menu.clickMenuButton(player, QuarryMenu.START) && !TecGameTests.earned(helper, player, TecTriggers.QUARRY_STARTED),
                "Start with no power starts nothing and earns nothing");
        quarry.energy().set(full);
        check(helper, menu.clickMenuButton(player, QuarryMenu.START) && quarry.started()
                && TecGameTests.earned(helper, player, TecTriggers.QUARRY_STARTED), "started digging, it is earned");
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.QUARRY_ENCHANTED), "with no book in it, not the enchanted one");
        // Rock Bottom: its chunk cleared to the floor, for its owner - not before
        ServerLevel level = helper.getLevel();
        QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        check(helper, quarry.machineStatus() == TecStatus.QUARRYING && !TecGameTests.earned(helper, player, TecTriggers.ROCK_BOTTOM),
                "digging, not yet at the floor: " + quarry.machineStatus());
        for (int i = 0; i < 30; i++) {
            QuarryBlockEntity.serverTick(level, quarry.getBlockPos(), quarry.getBlockState(), quarry);
        }
        check(helper, quarry.machineStatus() == TecStatus.CLEARED && TecGameTests.earned(helper, player, TecTriggers.ROCK_BOTTOM),
                "its chunk cleared to the floor earns its owner Rock Bottom: " + quarry.machineStatus());
        check(helper, TecStats.value(player, TecStats.BLOCKS_QUARRIED) == 12, "its twelve stone dug counted to its owner: "
                + TecStats.value(player, TecStats.BLOCKS_QUARRIED));
        helper.succeed();
    }

    /**
     * Started with a Silk Touch or a Fortune book in it, the quest book's judge is earned by the one who pressed Start;
     * with an Efficiency book alone, not (it digs faster, but what it digs drops as plainly).
     */
    static void startedEnchanted(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        quarry.choose(EAST, true);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        quarry.setOwner(player.getUUID());
        QuarryMenu menu = QuarryMenu.server(0, player.getInventory(), quarry, "", true);
        quarry.setItem(0, book(helper, Enchantments.EFFICIENCY, 5));
        check(helper, menu.clickMenuButton(player, QuarryMenu.START) && TecGameTests.earned(helper, player, TecTriggers.QUARRY_STARTED)
                && !TecGameTests.earned(helper, player, TecTriggers.QUARRY_ENCHANTED), "Efficiency alone is no enchanted digging");
        check(helper, menu.clickMenuButton(player, QuarryMenu.STOP), "stopped");
        quarry.setItem(1, book(helper, Enchantments.SILK_TOUCH, 1));
        check(helper, menu.clickMenuButton(player, QuarryMenu.START) && TecGameTests.earned(helper, player, TecTriggers.QUARRY_ENCHANTED),
                "started with Silk Touch, it is earned");
        // another's quarry, with Fortune
        ServerPlayer other = TecGameTests.serverPlayer(helper);
        check(helper, menu.clickMenuButton(player, QuarryMenu.STOP), "stopped again");
        quarry.setOwner(other.getUUID());
        quarry.setItem(1, book(helper, Enchantments.FORTUNE, 3));
        QuarryMenu theirs = QuarryMenu.server(0, other.getInventory(), quarry, "", true);
        check(helper, theirs.clickMenuButton(other, QuarryMenu.START) && TecGameTests.earned(helper, other, TecTriggers.QUARRY_ENCHANTED),
                "started with Fortune, it is earned too");
        helper.succeed();
    }
}

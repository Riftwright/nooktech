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
import dev.nooktech.quarry.LargeQuarryBlockEntity.Drops;
import dev.nooktech.quarry.Quarries;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.quarry.QuarryMenu;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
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
 * it, its tickets held while it works and let go when done, its power and pace; its drops as its unit
 * says, its pace as its gear, an old save's books given back; liquid just outside turned to cobblestone (nothing left inside) and liquid inside taken out; a chest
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
        TecGameTests.test("quarry_drops_as_its_unit_says", 60, QuarryTests::units);
        TecGameTests.test("quarry_digs_as_fast_as_its_gear", QuarryTests::gears);
        TecGameTests.test("quarry_units_are_made_of_plated_wire_and_give_the_creosote_bucket_back", QuarryTests::unitRecipes);
        TecGameTests.test("quarry_gives_its_old_books_back_and_digs_on", helper -> oldBooks(helper, true, Enchantments.EFFICIENCY, Enchantments.UNBREAKING,
                Enchantments.EFFICIENCY));
        TecGameTests.test("quarry_that_dug_with_silk_touch_gives_its_books_back_and_waits", helper -> oldBooks(helper, false, Enchantments.EFFICIENCY,
                Enchantments.UNBREAKING, Enchantments.SILK_TOUCH));
        TecGameTests.test("quarry_that_dug_with_fortune_gives_its_book_back_and_waits", helper -> oldBooks(helper, false, Enchantments.FORTUNE));
        TecGameTests.test("quarry_walls_off_liquid_outside_and_takes_liquid_inside", 60, QuarryTests::liquids);
        TecGameTests.test("quarry_stops_a_cave_mouth_one_cell_outside_in_its_own_chunk_too_and_leaves_the_open_air", 60, QuarryTests::mouths);
        TecGameTests.test("quarry_looks_over_the_rim_of_a_layer_of_only_air_for_a_mouth_and_a_liquid", 60, QuarryTests::rimOfAir);
        TecGameTests.test("quarry_takes_what_a_liquid_would_wash_away_out_of_a_cave_mouth_and_stops_it", 60, QuarryTests::washedMouths);
        TecGameTests.test("quarry_puts_out_a_gate_whose_frame_it_digs", 60, QuarryTests::gate);
        TecGameTests.test("quarry_takes_container_entities_in_the_area", 60, QuarryTests::entities);
        TecGameTests.test("quarry_takes_item_frames_with_what_they_show_fixed_ones_too", 60, QuarryTests::frames);
        TecGameTests.test("quarry_rolls_an_unopened_chests_loot_as_it_digs_it_and_takes_it_in", 60, QuarryTests::unopened);
        TecGameTests.test("quarry_voids_what_its_filter_marks", 60, QuarryTests::discard);
        TecGameTests.test("quarry_filter_voids_what_it_already_holds_and_done_says_what_is_left", 60, QuarryTests::filterOnHeld);
        TecGameTests.test("quarry_keeps_what_it_digs_with_nowhere_to_put_it", 60, QuarryTests::nowhere);
        TecGameTests.test("quarry_takes_in_a_door_whose_lower_half_breaks_for_want_of_its_upper", 60, QuarryTests::door);
        TecGameTests.test("quarry_skips_a_cell_its_owner_may_not_break", 60, QuarryTests::claims);
        TecGameTests.test("quarry_leaves_a_station_whole_when_a_claim_holds_part_of_it", 60, QuarryTests::stationClaimed);
        TecGameTests.test("quarry_digs_a_station_whole_and_pays_for_the_block_it_met", 60, QuarryTests::stationWhole);
        TecGameTests.test("quarry_digs_only_once_started_with_power_and_holds_its_map_while_it_digs", 60, QuarryTests::startStop);
        TecGameTests.test("quarry_saved_halfway_through_a_layer_finishes_it_before_going_deeper", 60, QuarryTests::reopened);
        TecGameTests.test("quarry_stopped_and_reopened_digs_a_chunk_chosen_since_from_its_top", 60, QuarryTests::reopenedAndChosen);
        TecGameTests.test("quarry_digs_a_cleared_cell_let_go_and_chosen_again_from_its_top", 60, QuarryTests::chosenAgain);
        TecGameTests.test("quarry_stopped_halfway_through_a_layer_and_a_cell_let_go_digs_the_next_cells_whole_layer", 60, helper -> letGoMidLayer(helper, false, false));
        TecGameTests.test("quarry_stopped_halfway_and_a_cell_let_go_digs_the_next_cells_whole_layer_after_a_save_too", 60, helper -> letGoMidLayer(helper, true, false));
        TecGameTests.test("quarry_stopped_halfway_and_a_cell_let_go_chosen_and_let_go_again_digs_the_next_cells_whole_layer", 60,
                helper -> letGoMidLayer(helper, false, true));
        TecGameTests.test("quarry_stopped_halfway_and_a_cell_let_go_chosen_and_let_go_again_digs_the_whole_layer_after_a_save_too", 60,
                helper -> letGoMidLayer(helper, true, true));
        TecGameTests.test("quarry_reopened_after_a_cleared_cell_was_let_go_goes_on_where_it_stopped", 60, QuarryTests::clearedLetGoThenSaved);
        TecGameTests.test("quarry_leaves_a_protected_block_inside_an_allowed_chunk", 60, QuarryTests::protectedBlock);
        TecGameTests.test("quarry_takes_in_and_pays_nothing_for_a_block_whose_change_the_level_refuses", 60, QuarryTests::refusedChange);
        TecGameTests.test("quarry_comparator_reads_its_buffer", 60, QuarryTests::comparator);
        TecGameTests.test("quarry_opens_its_screen_to_a_unit_clicked_on_it", QuarryTests::unitClicked);
        TecGameTests.test("quarry_is_named_on_the_speed_gears_page_in_every_language", QuarryTests::gearPageNamesIt);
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

    /**
     * A lit gate standing in two cells it digs: the frame is dug and taken in, and the gate, which no tool breaks, goes
     * out with it, as it does when a player breaks its frame (LargeQuarryTests#gate has the Large Quarry's).
     */
    static void gate(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        BlockPos corner = helper.absolutePos(CENTRE);
        quarry.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 5);
        List<BlockPos> gate = LargeQuarryTests.litGate(helper);
        check(helper, gate.stream().allMatch(pos -> helper.getBlockState(pos).is(Blocks.NETHER_PORTAL)), "the gate is lit");
        quarry.choose(EAST, true);
        quarry.choose(EAST + QuarryBlockEntity.SIDE, true);
        run(helper, quarry, 120);
        long lit = gate.stream().filter(pos -> helper.getBlockState(pos).is(Blocks.NETHER_PORTAL)).count();
        check(helper, lit == 0, "the gate goes out with its frame: " + lit + " of its six cells still lit");
        int obsidian = countIn(chest(helper), Items.OBSIDIAN);
        check(helper, obsidian == 10, "its frame taken in: " + obsidian + " obsidian of 10");
        helper.succeed();
    }

    /**
     * A block gone between its question and its dig - taken away by another hand on the break event itself - so the level
     * refuses its change (air into air): nothing is taken in for it, it costs nothing, and the rest of the cell is dug as
     * ever; as the Large Quarry leaves a block whose change is refused. (The review of 2026-12-26: the drops of the block
     * it had read were taken in all the same and its power paid - a block that stood through a refused change gave them
     * too.)
     */
    static void refusedChange(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        BlockPos gone = helper.absolutePos(new BlockPos(0, 2, 3));
        Consumer<BreakBlockEvent> takes = event -> {
            if (event.getPos().equals(gone)) {
                helper.getLevel().setBlock(gone, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        };
        quarry.choose(WEST, true);
        long power = quarry.energyStored();
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, takes);
        try {
            run(helper, quarry, 40);
        } finally {
            NeoForge.EVENT_BUS.unregister(takes);
        }
        int taken = countIn(chest(helper), Items.COBBLESTONE);
        long spent = power - quarry.energyStored();
        long stone = quarry.cost(Blocks.STONE.defaultBlockState().getDestroySpeed(helper.getLevel(), gone));
        check(helper, emptied(helper, 0), "the cell is cleared");
        check(helper, taken == 11, "nothing taken in for the block that was gone: " + taken + " cobblestone for eleven blocks dug");
        check(helper, spent == 11 * stone, "and nothing paid for it: " + spent + " FE for eleven blocks at " + stone);
        helper.succeed();
    }

    /** Starts it, as its owner's Start, and ticks it {@code ticks} times. */
    private static void run(GameTestHelper helper, QuarryBlockEntity quarry, int ticks) {
        quarry.start();
        tick(helper, quarry, ticks);
    }

    /** Its ticks, Start not pressed. */
    private static void tick(GameTestHelper helper, QuarryBlockEntity quarry, int ticks) {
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
        check(helper, QuarryBlockEntity.costOf(1.5F) == 100 && QuarryBlockEntity.costOf(3.0F) == 160, "stone 100 FE, deepslate 160: "
                + QuarryBlockEntity.costOf(1.5F) + ", " + QuarryBlockEntity.costOf(3.0F));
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

    /**
     * Its unit (the user, 2026-12-20, in place of enchanted books): none, and it digs plain; a Cutting Unit, with Silk
     * Touch, the liquid outside walled off with stone; an Ore Dressing Unit, with Fortune V. One slot, so never both; no
     * enchanted book goes in either slot any more. Neither is used up.
     */
    static void units(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        ItemStack cutting = new ItemStack(TecItems.CUTTING_UNIT.get());
        ItemStack dressing = new ItemStack(TecItems.ORE_DRESSING_UNIT.get());
        ItemStack gear = new ItemStack(ModItems.GOLD_SORTER_GEAR.get());
        check(helper, quarry.getContainerSize() == 2 && quarry.canPlaceItem(QuarryBlockEntity.UNIT, cutting)
                && quarry.canPlaceItem(QuarryBlockEntity.UNIT, dressing) && quarry.canPlaceItem(QuarryBlockEntity.GEAR, gear), "a unit and a gear go in");
        check(helper, !quarry.canPlaceItem(QuarryBlockEntity.GEAR, cutting) && !quarry.canPlaceItem(QuarryBlockEntity.UNIT, gear), "each in its own slot");
        ItemStack silk = book(helper, Enchantments.SILK_TOUCH, 1);
        check(helper, !quarry.canPlaceItem(QuarryBlockEntity.UNIT, silk) && !quarry.canPlaceItem(QuarryBlockEntity.GEAR, silk), "no enchanted book");
        check(helper, quarry.drops() == Drops.PLAIN && quarry.sealState().is(Blocks.COBBLESTONE), "with neither, plain: " + quarry.drops());
        quarry.setItem(QuarryBlockEntity.UNIT, cutting);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        // water just outside the east cell, walled off with stone rather than cobblestone while it digs with Silk Touch
        BlockPos water = new BlockPos(6, 2, 2);
        helper.setBlock(water.below(), Blocks.STONE);
        helper.setBlock(water, Blocks.WATER);
        afterTest(helper, () -> helper.getLevel().setBlock(helper.absolutePos(water), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        check(helper, countIn(chest(helper), Items.STONE) == 12 && countIn(chest(helper), Items.COBBLESTONE) == 0,
                "with a Cutting Unit, stone as stone: " + countIn(chest(helper), Items.STONE));
        check(helper, helper.getBlockState(water).is(Blocks.STONE), "the water outside walled off with stone: " + helper.getBlockState(water));
        quarry.setItem(QuarryBlockEntity.UNIT, dressing);
        fill(helper, 0, Blocks.COAL_ORE.defaultBlockState());
        quarry.choose(WEST, true);
        run(helper, quarry, 30);
        int coal = countIn(chest(helper), Items.COAL);
        check(helper, emptied(helper, 0) && coal > 12, "with an Ore Dressing Unit, twelve coal ore give more than twelve coal: " + coal);
        check(helper, quarry.getItem(QuarryBlockEntity.UNIT).is(TecItems.ORE_DRESSING_UNIT.get()), "its unit is never used up");
        helper.succeed();
    }

    /**
     * Its speed gear, as every machine's: two blocks a tick without, times the gear's pace with one; a block dearer by the
     * gear's power a tick over its pace - and even at a velarium gear's pace it takes in the power deepslate asks.
     */
    static void gears(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        check(helper, quarry.speed() == 2 && quarry.cost(1.5F) == 100, "no gear: " + quarry.speed() + " a tick, stone " + quarry.cost(1.5F));
        List<Item> gears = List.of(ModItems.GOLD_SORTER_GEAR.get(), ModItems.DIAMOND_SORTER_GEAR.get(), ModItems.NETHERITE_SORTER_GEAR.get(),
                ModItems.VELARIUM_SORTER_GEAR.get());
        int[] speeds = {4, 8, 16, 32};
        int[] stone = {120, 140, 160, 200};
        for (int i = 0; i < gears.size(); i++) {
            quarry.setItem(QuarryBlockEntity.GEAR, new ItemStack(gears.get(i)));
            check(helper, quarry.speed() == speeds[i] && quarry.cost(1.5F) == stone[i], gears.get(i) + ": " + quarry.speed() + " a tick, stone " + quarry.cost(1.5F));
        }
        check(helper, quarry.speed() * quarry.cost(3.0F) <= QuarryBlockEntity.MAX_INSERT, "deepslate at full pace: "
                + quarry.speed() * quarry.cost(3.0F) + " FE a tick, taking in " + QuarryBlockEntity.MAX_INSERT);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        quarry.choose(EAST, true);
        run(helper, quarry, 6); // a layer a tick and its liquids' pass: twelve blocks took six ticks and more with no gear
        check(helper, emptied(helper, 4) && countIn(chest(helper), Items.COBBLESTONE) == 12, "its cell cleared in six ticks: "
                + countIn(chest(helper), Items.COBBLESTONE));
        helper.succeed();
    }

    /**
     * How its units are made (the user, 2026-12-20: 「ユニットもNtecの機械で手間かけて作るのはどうかな」): steel wire and a
     * diamond, plated in Nookworks' Electrolytic Cell, for the Cutting Unit; the Ore Dressing Unit gives its creosote oil's
     * bucket back; both, and a Velarium Pickaxe, go into the Large Quarry.
     */
    static void unitRecipes(GameTestHelper helper) {
        ItemStack wire = new ItemStack(TecItems.DIAMOND_WIRE.get());
        check(helper, made(helper, 2, 1, TecItems.STEEL_WIRE.get(), Items.DIAMOND).is(TecItems.UNPLATED_DIAMOND_WIRE.get()), "steel wire and a diamond");
        var plating = dev.nookworks.machine.Electrolysis.of(new ItemStack(TecItems.UNPLATED_DIAMOND_WIRE.get()));
        check(helper, plating != null && plating.output().is(wire.getItem()) && plating.water() == 250 && !plating.needsMercury(), "plated in the cell: " + plating);
        check(helper, dev.nookworks.machine.Electrolysis.of(wire) == null, "once");
        Item w = wire.getItem();
        Item b = TecItems.PRECISION_BEARING.get();
        Item h = TecItems.HARDENED_STEEL.get();
        Item m = TecItems.ARMATURE.get();
        check(helper, made(helper, 3, 3, w, b, w, h, m, h, w, b, w).is(TecItems.CUTTING_UNIT.get()), "the Cutting Unit");
        Item v = dev.nookworks.registry.ModItems.VELARIUM_INGOT.get();
        Item mesh = dev.nookworks.registry.ModItems.BRASS_MESH.get();
        Item oil = dev.nooktech.registry.TecFluids.CREOSOTE_OIL_BUCKET.get();
        Item[] ore = {v, oil, v, b, TecItems.FORGED_ROTOR.get(), b, mesh, m, mesh};
        check(helper, made(helper, 3, 3, ore).is(TecItems.ORE_DRESSING_UNIT.get()), "the Ore Dressing Unit");
        var left = recipe(helper, input(3, 3, ore)).getRemainingItems(input(3, 3, ore));
        check(helper, left.get(1).is(Items.BUCKET) && left.stream().filter(stack -> !stack.isEmpty()).count() == 1, "its bucket alone back: " + left);
        Item t = dev.nookworks.registry.ModItems.TEMPERED_VELARIUM_INGOT.get();
        check(helper, made(helper, 3, 3, t, dev.nookworks.registry.ModItems.VELARIUM_PICKAXE.get(), t, TecItems.CUTTING_UNIT.get(), TecItems.QUARRY.get(),
                TecItems.ORE_DRESSING_UNIT.get(), t, TecItems.CHUNK_LOADER.get(), t).is(TecItems.LARGE_QUARRY.get()), "the Large Quarry");
        helper.succeed();
    }

    private static net.minecraft.world.item.crafting.CraftingInput input(int width, int height, Item... items) {
        return net.minecraft.world.item.crafting.CraftingInput.of(width, height, java.util.Arrays.stream(items).map(ItemStack::new).toList());
    }

    private static net.minecraft.world.item.crafting.CraftingRecipe recipe(GameTestHelper helper, net.minecraft.world.item.crafting.CraftingInput input) {
        ServerLevel level = helper.getLevel();
        return level.getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
                .orElseThrow(() -> new IllegalStateException("no recipe for " + input.items())).value();
    }

    private static ItemStack made(GameTestHelper helper, int width, int height, Item... items) {
        return recipe(helper, input(width, height, items)).assemble(input(width, height, items));
    }

    /**
     * A save from when it took enchanted books: all three come back - those in the slots its unit and gear have now on top
     * of it, the third as Nookworks puts out a lost slot's, into the chest - none left in a slot or lost to a save made
     * before it ticked. Digging with Silk Touch or Fortune among them, it waits for Start again; with neither, it goes on.
     */
    @SafeVarargs
    private static void oldBooks(GameTestHelper helper, boolean digsOn, ResourceKey<Enchantment>... books) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        quarry.choose(EAST, true);
        check(helper, quarry.start(), "started");
        var registries = helper.getLevel().registryAccess();
        var saved = quarry.saveWithoutMetadata(registries);
        List<net.minecraft.world.ItemStackWithSlot> slots = new java.util.ArrayList<>();
        for (int i = 0; i < books.length; i++) {
            slots.add(new net.minecraft.world.ItemStackWithSlot(i, book(helper, books[i], 1)));
        }
        saved.store("Items", net.minecraft.world.ItemStackWithSlot.CODEC.listOf(), registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), slots);
        QuarryBlockEntity old = new QuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
        old.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        // saved again before its first tick, and read again
        quarry.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, old.saveWithoutMetadata(registries)));
        check(helper, quarry.isEmpty(), "no book left in a slot: " + quarry.getItem(0) + ", " + quarry.getItem(1));
        check(helper, quarry.started() == digsOn, "started still: " + quarry.started());
        check(helper, (quarry.chosenCells() >>> EAST & 1L) != 0, "its chunks stay chosen");
        tick(helper, quarry, 1);
        int back = countIn(chest(helper), Items.ENCHANTED_BOOK)
                + (int) helper.getEntities(EntityTypes.ITEM).stream().filter(e -> e.getItem().is(Items.ENCHANTED_BOOK)).count();
        check(helper, back == books.length, "every book back, once: " + back + " of " + books.length);
        // on top of it they lie until fetched, not the five minutes of a thing dropped: its owner may be far off
        check(helper, helper.getEntities(EntityTypes.ITEM).stream().filter(e -> e.getItem().is(Items.ENCHANTED_BOOK)).allMatch(e -> e.getAge() == -32768),
                "the books on top of it do not despawn");
        check(helper, !quarry.saveWithoutMetadata(registries).contains("retired_parts") && !quarry.hasLeftovers(), "nothing more to give back");
        tick(helper, quarry, 30);
        check(helper, emptied(helper, 4) == digsOn, "its cell dug: " + emptied(helper, 4));
        check(helper, digsOn || quarry.start(), "and Start has it go on");
        tick(helper, quarry, 30);
        check(helper, emptied(helper, 4), "to its end");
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
     * A cave's mouth in the rock just outside the cell is stopped with cobblestone, one cell out, as the Large Quarry stops
     * it - on the side of the Quarry's own cell too, which is never dug (the user, 2026-12-22, of a pit flooded later by a
     * spring in the Quarry's own chunk) - so liquid that starts to move later cannot run in by it; the open air beside it,
     * over the rim, is left, the rock round the mouth as it was, the hole clean, and with a Cutting Unit it is stone. A
     * mouth two cells wide with water running in by one of them is stopped whole: in the pit that flooded, the three cells
     * the stream ran in by were walled and the stream turned to the cell beside them, still open.
     */
    static void mouths(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        // east of the cell: a mouth under a roof of rock, and the open air beside it; west, in the quarry's own cell, another
        BlockPos mouth = new BlockPos(6, 2, 3);
        BlockPos open = new BlockPos(6, 2, 2);
        BlockPos own = new BlockPos(3, 2, 3);
        for (BlockPos cave : List.of(mouth, own)) {
            helper.setBlock(cave.above(), Blocks.STONE);
            helper.setBlock(cave.below(), Blocks.STONE);
        }
        long power = quarry.energyStored();
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        check(helper, emptied(helper, 4), "the cell is cleared, nothing set in it");
        check(helper, helper.getBlockState(mouth).is(Blocks.COBBLESTONE) && helper.getBlockState(mouth.above()).is(Blocks.STONE)
                        && helper.getBlockState(mouth.below()).is(Blocks.STONE),
                "the cave's mouth stopped, its rock as it was: " + helper.getBlockState(mouth));
        check(helper, helper.getBlockState(own).is(Blocks.COBBLESTONE), "so is the one in its own cell: " + helper.getBlockState(own));
        check(helper, helper.getBlockState(open).isAir(), "the open air over the rim left: " + helper.getBlockState(open));
        check(helper, countIn(chest(helper), Items.COBBLESTONE) == 12, "its walls cost it no stone of its own: " + countIn(chest(helper), Items.COBBLESTONE));
        long spent = power - quarry.energyStored();
        long stone = quarry.cost(Blocks.STONE.defaultBlockState().getDestroySpeed(helper.getLevel(), helper.absolutePos(mouth)));
        check(helper, spent == 12 * stone + 2 * QuarryBlockEntity.LIQUID_FE, "a mouth stopped costs what a liquid walled does: " + spent);
        // with a Cutting Unit the next cell's wall is stone, as its liquid's is: a mouth two cells wide, a stream in one
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        BlockPos west = new BlockPos(1, 2, 4);
        BlockPos stream = new BlockPos(0, 2, 4);
        for (BlockPos cave : List.of(west, stream)) {
            helper.setBlock(cave.above(), Blocks.STONE);
            helper.setBlock(cave.below(), Blocks.STONE);
        }
        helper.setBlock(stream, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 3));
        afterTest(helper, () -> helper.getLevel().setBlock(helper.absolutePos(stream), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        quarry.setItem(QuarryBlockEntity.UNIT, new ItemStack(TecItems.CUTTING_UNIT.get()));
        quarry.choose(WEST, true);
        run(helper, quarry, 30);
        check(helper, emptied(helper, 0) && helper.getBlockState(west).is(Blocks.STONE), "with a Cutting Unit, stone: " + helper.getBlockState(west));
        check(helper, helper.getBlockState(stream).is(Blocks.STONE), "and the cell the stream ran in by: " + helper.getBlockState(stream));
        helper.succeed();
    }

    /**
     * What stands in a cave's mouth and is no wall to a liquid - a torch, a cobweb: what the game's liquids wash away - is
     * dug as a block is, taken in, and the mouth stopped (the user, 2026-12-22: 「いいよ、ふさいで」: such a cell was left
     * until then, and a liquid could come in by it). A rail, which a flow goes round, stays where it lies; so does a
     * torch under the open sky, which stands in no mouth; and powder snow under powder snow, which a liquid washes
     * away but is the ground itself, stays snow.
     */
    static void washedMouths(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        // east of the cell a torch and, in the quarry's own cell, a cobweb, each under a roof of rock; south of the cell a
        // rail under one; and east again a torch under the open sky
        BlockPos torch = new BlockPos(6, 2, 3);
        BlockPos web = new BlockPos(3, 2, 3);
        BlockPos rail = new BlockPos(5, 2, 4);
        BlockPos open = new BlockPos(6, 2, 2);
        for (BlockPos cave : List.of(torch, web, rail)) {
            helper.setBlock(cave.above(), Blocks.STONE);
            helper.setBlock(cave.below(), Blocks.STONE);
        }
        helper.setBlock(open.below(), Blocks.STONE);
        helper.setBlock(torch, Blocks.TORCH);
        helper.setBlock(web, Blocks.COBWEB);
        helper.setBlock(rail, Blocks.RAIL);
        helper.setBlock(open, Blocks.TORCH);
        // north of the cell: a grove's powder snow two deep
        BlockPos snow = new BlockPos(4, 2, 1);
        helper.setBlock(snow.below(), Blocks.STONE);
        helper.setBlock(snow, Blocks.POWDER_SNOW);
        helper.setBlock(snow.above(), Blocks.POWDER_SNOW);
        long power = quarry.energyStored();
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        check(helper, emptied(helper, 4), "the cell is cleared, nothing set in it");
        check(helper, helper.getBlockState(snow).is(Blocks.POWDER_SNOW) && helper.getBlockState(snow.above()).is(Blocks.POWDER_SNOW),
                "powder snow, the ground itself, stays snow: " + helper.getBlockState(snow) + ", " + helper.getBlockState(snow.above()));
        check(helper, helper.getBlockState(torch).is(Blocks.COBBLESTONE) && helper.getBlockState(web).is(Blocks.COBBLESTONE),
                "the mouths a torch and a cobweb stood in stopped: " + helper.getBlockState(torch) + ", " + helper.getBlockState(web));
        ChestBlockEntity chest = chest(helper);
        int webs = countIn(chest, Items.STRING) + countIn(chest, Items.COBWEB);
        check(helper, countIn(chest, Items.TORCH) == 1 && webs == 1 && countIn(chest, Items.COBBLESTONE) == 12,
                "the torch and what the cobweb drops taken in with its stone: " + countIn(chest, Items.TORCH) + ", " + webs + ", "
                        + countIn(chest, Items.COBBLESTONE));
        check(helper, helper.getBlockState(rail).is(Blocks.RAIL), "a rail, which a flow goes round, left: " + helper.getBlockState(rail));
        check(helper, helper.getBlockState(open).is(Blocks.TORCH), "a torch under the open sky left: " + helper.getBlockState(open));
        long spent = power - quarry.energyStored();
        long stone = quarry.cost(Blocks.STONE.defaultBlockState().getDestroySpeed(helper.getLevel(), helper.absolutePos(torch)));
        check(helper, spent == 12 * stone + 2 * QuarryBlockEntity.LIQUID_FE, "each costs what any mouth stopped costs: " + spent);
        helper.succeed();
    }

    /**
     * A layer of only air in a cell is passed over, as a chunk's section of only air is in play - but on the area's edge
     * the places along its sides are still looked at, so a cave's mouth beside it and a liquid against it are stopped all
     * the same; and its job begins from as high as the land beside it, so a mouth in higher land over the cell's own top
     * is stopped too. The open air is left.
     */
    static void rimOfAir(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        quarry.passOverAirForTest();
        // only its lowest layer is rock: the two over it are air
        for (int x = 4; x < 6; x++) {
            for (int z = 2; z < 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        BlockPos mouth = new BlockPos(6, 2, 3);
        BlockPos open = new BlockPos(6, 2, 2);
        BlockPos water = new BlockPos(4, 3, 4);
        // over the grid's own top (three layers): a mouth in the land beside it, rock over it
        BlockPos high = new BlockPos(6, 5, 3);
        helper.setBlock(mouth.above(), Blocks.STONE);
        helper.setBlock(mouth.below(), Blocks.STONE);
        helper.setBlock(high.above(), Blocks.STONE);
        helper.setBlock(water, Blocks.WATER);
        afterTest(helper, () -> helper.getLevel().setBlock(helper.absolutePos(water), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        check(helper, emptied(helper, 4), "the cell is cleared, nothing set in it");
        check(helper, helper.getBlockState(mouth).is(Blocks.COBBLESTONE), "the mouth beside a layer of only air stopped: " + helper.getBlockState(mouth));
        check(helper, helper.getBlockState(water).is(Blocks.COBBLESTONE), "the water against it walled off: " + helper.getBlockState(water));
        check(helper, helper.getBlockState(high).is(Blocks.COBBLESTONE) && helper.getBlockState(high.above()).is(Blocks.STONE),
                "the mouth over the cell's own top, in the land beside, stopped: " + helper.getBlockState(high));
        check(helper, helper.getBlockState(open).isAir() && helper.getBlockState(open.above(3)).isAir(),
                "the open air over the rim left: " + helper.getBlockState(open) + ", " + helper.getBlockState(open.above(3)));
        check(helper, countIn(chest(helper), Items.COBBLESTONE) == 4, "its four stones dug: " + countIn(chest(helper), Items.COBBLESTONE));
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

    /**
     * The filter is for what it holds as for what it digs (the user, 2026-12-22: cobblestone marked once its chest had
     * filled, what it held came out all the same and the filter looked broken). With nowhere to send it, it keeps a cell's
     * cobblestone and dirt and says how many under Done; cobblestone marked then, what it held of it is gone and the dirt
     * stays; and a save from before the filter looked at what is held loses what it marks as it loads.
     */
    static void filterOnHeld(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, false);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        helper.setBlock(new BlockPos(4, 3, 2), Blocks.DIRT);
        quarry.choose(EAST, true);
        run(helper, quarry, 30);
        java.util.function.ToIntFunction<net.minecraft.world.item.Item> held =
                item -> quarry.held().stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
        int cobble = held.applyAsInt(Items.COBBLESTONE);
        check(helper, cobble > 0 && held.applyAsInt(Items.DIRT) == 1 && quarry.heldItems() == cobble + 1,
                "what it dug kept in it: " + cobble + " cobblestone, " + held.applyAsInt(Items.DIRT) + " dirt, " + quarry.heldItems() + " in all");
        net.minecraft.network.chat.Component says = QuarryBlockEntity.stillHolds(quarry.machineStatus(), quarry.heldItems());
        check(helper, quarry.machineStatus() == TecStatus.CLEARED && says != null
                && says.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                && line.getKey().equals("gui.nooktech.quarry.still_holds"), "Done, and it says what it still holds: " + quarry.machineStatus() + ", " + says);
        check(helper, QuarryBlockEntity.stillHolds(TecStatus.CLEARED, 0) == null && QuarryBlockEntity.stillHolds(TecStatus.QUARRYING, 5) == null,
                "with nothing held, or while it digs, no such line");
        // held by a redstone signal, it is not for want of room: the line tells of room, and is not said
        dev.nookworks.machine.RedstoneMode mode = quarry.redstoneMode();
        check(helper, quarry.unsent() == cobble + 1, "all it holds it could not hand on: " + quarry.unsent());
        quarry.setRedstoneMode(dev.nookworks.machine.RedstoneMode.WITH_SIGNAL);
        check(helper, quarry.unsent() == 0 && quarry.heldItems() == cobble + 1, "stopped by redstone, what it holds is held by that: " + quarry.unsent());
        quarry.setRedstoneMode(mode);
        var registries = helper.getLevel().registryAccess();
        net.minecraft.nbt.CompoundTag before = quarry.saveWithoutMetadata(registries);
        quarry.discard().setItem(0, new ItemStack(Items.COBBLESTONE));
        check(helper, held.applyAsInt(Items.COBBLESTONE) == 0 && held.applyAsInt(Items.DIRT) == 1 && quarry.heldItems() == 1,
                "cobblestone marked: what it held of it is voided, the dirt stays: " + quarry.held());
        net.minecraft.nbt.CompoundTag old = before.copy();
        old.put("discard", quarry.saveWithoutMetadata(registries).get("discard").copy());
        quarry.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, old));
        check(helper, held.applyAsInt(Items.COBBLESTONE) == 0 && held.applyAsInt(Items.DIRT) == 1,
                "a save holding what its filter marks loses it as it loads: " + quarry.held());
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
     * A cell cleared, then let go and chosen again on its map, and Start pressed: it reads the cell's top again and digs
     * what stands there since. It stood "Quarrying" for good, digging nothing and holding its chunks: the cells it was
     * asked for were the ones it had last worked, so it took the job for the one under way and read no top (found
     * measuring its load on a server, 2026-12-20).
     */
    static void chosenAgain(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        quarry.setOwner(player.getUUID());
        QuarryMenu menu = QuarryMenu.server(0, player.getInventory(), quarry, "", true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        check(helper, menu.clickMenuButton(player, QuarryMenu.CHOOSE + EAST) && menu.clickMenuButton(player, QuarryMenu.START),
                "the cell east of it chosen on its map, and Start pressed");
        tick(helper, quarry, 30);
        check(helper, emptied(helper, 4) && quarry.machineStatus() == TecStatus.CLEARED && !quarry.started(), "the cell is cleared: " + quarry.machineStatus());
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        check(helper, menu.clickMenuButton(player, QuarryMenu.CLEAR + EAST) && menu.clickMenuButton(player, QuarryMenu.CHOOSE + EAST),
                "the same cell let go and chosen again");
        check(helper, menu.clickMenuButton(player, QuarryMenu.START), "and Start pressed again");
        tick(helper, quarry, 30);
        check(helper, emptied(helper, 4), "it digs the cell again from its top: " + quarry.machineStatus() + ", layer " + quarry.layer());
        check(helper, quarry.machineStatus() == TecStatus.CLEARED && !quarry.started() && !quarry.keeps(quarry.chunkOf(EAST)),
                "and is done, its chunks let go: " + quarry.machineStatus());
        helper.succeed();
    }

    /**
     * Two cells chosen, it is stopped halfway through the first one's top layer, that cell is let go and Start pressed:
     * it begins the layer again in the cell left and digs all of it. Its place in the layer was kept, pointing into the
     * next cell, whose first blocks of that layer stayed standing over the pit while it said the cell was cleared.
     */
    static void letGoMidLayer(GameTestHelper helper, boolean saved, boolean again) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(WEST, true) && quarry.choose(EAST, true) && quarry.start(), "the cells west and east of it chosen, and started");
        int dug = 0;
        for (int i = 0; i < 40 && dug == 0; i++) {
            tick(helper, quarry, 1);
            dug = dugAt(helper, 0, 3);
        }
        check(helper, dug > 0 && dug < 4 && dugAt(helper, 4, 3) == 0, "stopped halfway through the west cell's top layer: " + dug + " of 4 dug");
        check(helper, quarry.halt() && quarry.choose(WEST, false), "stopped, and the west cell let go");
        if (again) {
            // chosen and let go once more: the chunks left are the ones it worked last again, its place among them not
            check(helper, quarry.choose(WEST, true) && quarry.choose(WEST, false), "chosen again, and let go again");
        }
        if (saved) {
            // the world closed and opened before Start: it is not taken up where its save left off, its map changed since
            // (the save held the place in the layer and no word of the change; 1.5.0 had this too)
            var registries = helper.getLevel().registryAccess();
            QuarryBlockEntity reopened = new QuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
            reopened.setLevel(helper.getLevel());
            reopened.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, quarry.saveWithoutMetadata(registries)));
            BlockPos corner = helper.absolutePos(CENTRE);
            reopened.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
            quarry = reopened;
        }
        check(helper, quarry.start(), "started again");
        tick(helper, quarry, 40);
        check(helper, emptied(helper, 4), "the east cell is dug whole, its top layer too: " + dugAt(helper, 4, 3) + " of 4 dug there");
        check(helper, dugAt(helper, 0, 3) == dug && dugAt(helper, 0, 2) == 0, "the cell let go is left as it was");
        check(helper, quarry.machineStatus() == TecStatus.CLEARED && !quarry.started(), "and it is done: " + quarry.machineStatus());
        helper.succeed();
    }

    /**
     * A change to its map that leaves the chunks it works as they were - a cell cleared before, let go while it is stopped
     * partway down another - and the world closed before Start: it goes on where it stopped, as without the change. What
     * it has passed is not gone over again: a block put back over its layer stays (begun again from the tops, as any
     * change to its map had it the night this was written, the Quarry dug it).
     */
    static void clearedLetGoThenSaved(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 0, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(WEST, true) && quarry.start(), "the west cell chosen, and started");
        tick(helper, quarry, 60);
        check(helper, emptied(helper, 0) && quarry.machineStatus() == TecStatus.CLEARED, "the west cell is cleared: " + quarry.machineStatus());
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        check(helper, quarry.choose(EAST, true) && quarry.start(), "the east cell chosen, and started");
        int dug = 0;
        for (int i = 0; i < 80 && dug == 0; i++) {
            tick(helper, quarry, 1);
            dug = dugAt(helper, 4, 2);
        }
        check(helper, dug > 0 && dug < 4 && dugAt(helper, 4, 3) == 4, "stopped halfway through the east cell's second layer: " + dug + " of 4 dug");
        check(helper, quarry.halt() && quarry.choose(WEST, false), "stopped, and the cleared west cell let go");
        BlockPos put = new BlockPos(4, 3, 2);
        helper.setBlock(put, Blocks.STONE);
        var registries = helper.getLevel().registryAccess();
        QuarryBlockEntity reopened = new QuarryBlockEntity(quarry.getBlockPos(), quarry.getBlockState());
        reopened.setLevel(helper.getLevel());
        reopened.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, quarry.saveWithoutMetadata(registries)));
        BlockPos corner = helper.absolutePos(CENTRE);
        reopened.useTestGrid(corner, 2, corner.getY() + 1, corner.getY() + 3);
        check(helper, reopened.start(), "the world opened again, it is started");
        tick(helper, reopened, 60);
        check(helper, helper.getBlockState(put).is(Blocks.STONE), "it went on where it stopped: the block put back over its layer stands");
        check(helper, emptied(helper, 4, put) && reopened.machineStatus() == TecStatus.CLEARED, "and the rest of the east cell is dug: " + reopened.machineStatus());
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
     * A Ropeway Station standing in a cell it digs, met at its top: its foot is dug with it and its frame goes with the
     * foot, so the station and what it held are taken in - and the block it met is paid for, as any block dug. (Its
     * frame gone by the time its own change was asked, air into air, is no change refused: read as one - in the mend of
     * 2026-12-26 before it was kept - the station was taken in for nothing.)
     */
    static void stationWhole(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        BlockPos foot = new BlockPos(0, 1, 2);
        RopewayTests.station(helper, foot);
        helper.getBlockEntity(foot, dev.nooktech.ropeway.RopewayStationBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 7));
        quarry.choose(WEST, true);
        long power = quarry.energyStored();
        run(helper, quarry, 40);
        long spent = power - quarry.energyStored();
        long one = quarry.cost(TecBlocks.ROPEWAY_STATION.get().defaultBlockState().getDestroySpeed(helper.getLevel(), helper.absolutePos(foot)));
        int stations = countIn(chest(helper), TecItems.ROPEWAY_STATION.get());
        int held = countIn(chest(helper), Items.COBBLESTONE);
        check(helper, emptied(helper, 0), "the whole station is dug");
        check(helper, stations == 1 && held == 7, "the station and what it held taken in: " + stations + " and " + held);
        check(helper, one > 0 && spent == one, "paid for as the one block it met: " + spent + " FE for " + one);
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
     * A comparator reads what it holds back for want of a chest, not its unit or gear: with both in and nothing held, 0; with a
     * stack held, 1 to 15 - the same through its block.
     */
    static void comparator(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, false);
        quarry.setItem(QuarryBlockEntity.UNIT, new ItemStack(TecItems.CUTTING_UNIT.get()));
        quarry.setItem(QuarryBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        check(helper, quarry.comparatorSignal() == 0, "its fittings are not read: nothing held, 0, not 15: " + quarry.comparatorSignal());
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
     * The speed gear's JEI page names every machine that takes one (DECISIONS, the gears' fitting): the Quarry too, since
     * it takes a gear - in each language by the name its block has there, whatever case its grammar puts it in.
     */
    static void gearPageNamesIt(GameTestHelper helper) {
        for (String lang : List.of("en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br")) {
            com.google.gson.JsonObject texts = DataTests.read("/assets/nooktech/lang/" + lang + ".json");
            String name = texts.get("block.nooktech.quarry").getAsString().toLowerCase(java.util.Locale.ROOT);
            String page = texts.get("jei.nooktech.info.speed_gear").getAsString().toLowerCase(java.util.Locale.ROOT);
            check(helper, page.contains(name), lang + ": the speed gear's page names the Quarry (" + name + ")");
        }
        helper.succeed();
    }

    /**
     * A unit clicked on it opens its screen and stays in hand, its slot left as it was: nothing goes into a machine by a
     * click (the click rules, 2026-11-05).
     */
    static void unitClicked(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(AT);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        ItemStack unit = new ItemStack(TecItems.CUTTING_UNIT.get());
        InteractionResult first = helper.getBlockState(AT).useItemOn(unit, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, first == InteractionResult.TRY_WITH_EMPTY_HAND && unit.getCount() == 1 && quarry.isEmpty(),
                "a unit clicked on it opens its screen, not going in: " + first);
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
     * twelve blocks dug count to its owner; started with no unit in, the quest book's judge of those is not earned.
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
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.QUARRY_ENCHANTED), "with no unit in it, not that one's");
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
     * Started with a Cutting Unit or an Ore Dressing Unit in it, the quest book's judge is earned by the one who pressed
     * Start; with a speed gear alone, not (it digs faster, but what it digs drops as plainly).
     */
    static void startedEnchanted(GameTestHelper helper) {
        QuarryBlockEntity quarry = quarry(helper, true);
        fill(helper, 4, Blocks.STONE.defaultBlockState());
        quarry.choose(EAST, true);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        quarry.setOwner(player.getUUID());
        QuarryMenu menu = QuarryMenu.server(0, player.getInventory(), quarry, "", true);
        quarry.setItem(QuarryBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        check(helper, menu.drops() == Drops.PLAIN && menu.clickMenuButton(player, QuarryMenu.START)
                && TecGameTests.earned(helper, player, TecTriggers.QUARRY_STARTED)
                && !TecGameTests.earned(helper, player, TecTriggers.QUARRY_ENCHANTED), "a gear alone is no unit");
        check(helper, menu.clickMenuButton(player, QuarryMenu.STOP), "stopped");
        quarry.setItem(QuarryBlockEntity.UNIT, new ItemStack(TecItems.CUTTING_UNIT.get()));
        check(helper, menu.drops() == Drops.SILK_TOUCH && menu.clickMenuButton(player, QuarryMenu.START)
                && TecGameTests.earned(helper, player, TecTriggers.QUARRY_ENCHANTED), "started with a Cutting Unit, it is earned");
        // another's quarry, with an Ore Dressing Unit
        ServerPlayer other = TecGameTests.serverPlayer(helper);
        check(helper, menu.clickMenuButton(player, QuarryMenu.STOP), "stopped again");
        quarry.setOwner(other.getUUID());
        quarry.setItem(QuarryBlockEntity.UNIT, new ItemStack(TecItems.ORE_DRESSING_UNIT.get()));
        QuarryMenu theirs = QuarryMenu.server(0, other.getInventory(), quarry, "", true);
        check(helper, theirs.drops() == Drops.FORTUNE && theirs.clickMenuButton(other, QuarryMenu.START)
                && TecGameTests.earned(helper, other, TecTriggers.QUARRY_ENCHANTED), "started with an Ore Dressing Unit, it is earned too");
        helper.succeed();
    }
}

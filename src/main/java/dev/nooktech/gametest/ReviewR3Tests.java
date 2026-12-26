package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;
import static dev.nooktech.gametest.TecGameTests.testAlone;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.nooktech.GhostSlots;
import dev.nooktech.TecNetwork;
import dev.nooktech.automation.BlockBreakerBlockEntity;
import dev.nooktech.TecServerConfig;
import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.chunk.ChunkLoaderBlockEntity;
import dev.nooktech.client.ConveyorBeltRenderer;
import dev.nooktech.compat.recipes.UpgradePages;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.conveyor.SortingTunnelBlockEntity;
import dev.nooktech.conveyor.SortingTunnelMenu;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.deck.TapeDeckBlockEntity;
import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.kinetic.Kinetics;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.monitor.MonitorControllerBlock;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import dev.nooktech.monitor.MonitorMenu;
import dev.nooktech.power.PowerMeterBlock;
import dev.nooktech.power.PowerMeterBlockEntity;
import dev.nooktech.power.SolarTroughBlockEntity;
import dev.nooktech.quarry.LargeQuarryBlockEntity;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nooktech.ropeway.Gondola;
import dev.nooktech.ropeway.RopewayStationBlockEntity;
import dev.nooktech.steel.ArcFurnaceBlockEntity;
import dev.nooktech.steel.BrickFurnaceBlock;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.FurnaceWorksBlock;
import dev.nooktech.storage.StockSensorBlockEntity;
import dev.nooktech.storage.StorageNetwork;
import dev.nooktech.storage.StorageSettings;
import dev.nooktech.transport.CoordinateTransporterBlockEntity;
import dev.nookworks.NookworksConfig;
import dev.nookworks.carry.Carrying;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModRecycling;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.transfer.InfiniteResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * What the review of 2026-12-14 found (the user: ten reviewers, each for one kind of fault), one test a fault. Where a
 * fault belongs with a machine's own tests it is there instead (LargeQuarryTests, DataBankTests).
 */
final class ReviewR3Tests {
    private ReviewR3Tests() {}

    static void register() {
        test("r3_a_pier_tells_a_pipe_its_station_is_gone", 100, ReviewR3Tests::pierStationGoes);
        test("r3_a_pier_tells_a_pipe_a_station_was_set_on_it", 100, ReviewR3Tests::pierStationComes);
        test("structure_r3_a_throat_tells_a_pipe_its_furnace_is_gone", 300, ReviewR3Tests::throatFurnaceGoes);
        test("structure_r3_a_throat_tells_a_pipe_its_furnace_is_built", 300, ReviewR3Tests::throatFurnaceComes);
        test("r3_a_blow_named_far_away_loads_no_chunk", ReviewR3Tests::farBlow);
        test("r3_the_splitter_tunnels_screen_moves_a_stack_to_the_hotbar_and_back", ReviewR3Tests::splitterShiftClick);
        testAlone("r3_a_tick_dearer_than_the_store_holds_is_still_worked", 200, ReviewR3Tests::dearTick);
        testAlone("r3_a_solar_trough_sends_all_it_makes_whatever_the_output_setting", 40, ReviewR3Tests::troughSends);
        test("r3_jei_names_the_water_pump_among_the_geared_machines", ReviewR3Tests::pumpGeared);
        test("r3_a_ghost_heavy_with_data_keeps_its_kind_alone", ReviewR3Tests::heavyGhost);
        test("r3_a_gondola_carries_on_a_rider_holding_sneak", 200, ReviewR3Tests::sneakingRider);
        test("r3_a_teleport_takes_a_sneaking_rider_off_a_running_gondola", 200, ReviewR3Tests::teleportedRider);
        test("r3_lanes_side_by_side_walk_each_run_once", ReviewR3Tests::lanesWalk);
        test("r3_only_belts_with_drums_are_drawn", ReviewR3Tests::drums);
        test("r3_a_brewers_potion_stays_finished_through_a_draw_called_off", 400, ReviewR3Tests::brewerAsked);
        test("r3_a_filter_whose_item_is_gone_moves_no_other", ReviewR3Tests::filterGone);
        test("r3_a_started_coil_put_away_lets_its_start_go", ReviewR3Tests::startPutAway);
        test("r3_a_tape_deck_carried_off_stops_its_song", ReviewR3Tests::deckCarried);
        test("r3_a_client_is_not_sent_what_a_station_or_an_arm_holds_whole", ReviewR3Tests::heavyHeld);
        test("r3_a_creative_players_machine_is_their_own_whoever_its_item_names", ReviewR3Tests::forgedOwner);
        test("r3_a_spectators_wrench_sets_no_coordinate", ReviewR3Tests::spectatorLinks);
        testAlone("r3_a_data_bank_between_two_full_decks_is_paid_at_the_dearest_energy", 100, helper -> bankOfTwo(helper, 10.0));
        testAlone("r3_a_chunk_loader_holds_and_takes_in_what_the_dearest_chunks_ask", 20, ReviewR3Tests::dearChunks);
        test("r3_a_power_meters_signal_reads_on_as_its_chunk_loads", 80, ReviewR3Tests::meterSignal);
        test("r3_a_power_meters_ten_seconds_reading_reads_on_as_its_chunk_loads", 80, ReviewR3Tests::meterTen);
        test("r3_a_stock_sensor_holds_its_signal_while_a_store_is_not_loaded", 100, ReviewR3Tests::sensorPartAway);
        test("r3_a_large_quarry_digs_plain_without_its_enchantment", ReviewR3Tests::quarryToolPlain);
        test("r3_an_endless_store_counts_as_much_as_there_can_be", ReviewR3Tests::endlessCount);
        testAlone("r3_calcite_stirs_however_short_the_work_is_set", 200, ReviewR3Tests::shortStir);
    }

    /** A pipe and a cable at a pier under a station; the station broken, the pier offers them nothing more. */
    private static void pierStationGoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        RopewayTests.piers(helper, new BlockPos(1, 2, 1), 2);
        RopewayTests.station(helper, new BlockPos(1, 4, 1));
        BlockPos pier = helper.absolutePos(new BlockPos(1, 2, 1));
        var items = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, pier, Direction.NORTH);
        var power = BlockCapabilityCache.create(Capabilities.Energy.BLOCK, level, pier, Direction.NORTH);
        check(helper, items.getCapability() != null && power.getCapability() != null, "a pipe and a cable at the pier reach the station on it");
        helper.startSequence()
                .thenExecuteAfter(2, () -> level.destroyBlock(helper.absolutePos(new BlockPos(1, 4, 1)), false))
                .thenExecuteAfter(5, () -> check(helper, items.getCapability() == null && power.getCapability() == null,
                        "the station gone, what the pipe and the cable kept is taken back: what went in would be lost"))
                .thenSucceed();
    }

    /** A pipe laid to a pier before its station is set on the stack finds the station once it stands. */
    private static void pierStationComes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        RopewayTests.piers(helper, new BlockPos(1, 2, 1), 2);
        BlockPos pier = helper.absolutePos(new BlockPos(1, 2, 1));
        var items = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, pier, Direction.NORTH);
        check(helper, items.getCapability() == null, "no station yet: the pier offers nothing");
        helper.startSequence()
                .thenExecuteAfter(2, () -> RopewayTests.station(helper, new BlockPos(1, 4, 1)))
                .thenExecuteAfter(5, () -> check(helper, items.getCapability() != null, "the station set, the pipe finds it"))
                .thenSucceed();
    }

    private static BlockPos throat(GameTestHelper helper) {
        return BrickStructure.at(helper.absolutePos(SteelTests.FRONT), Direction.NORTH, 0, 3, 1);
    }

    private static boolean built(GameTestHelper helper) {
        BlockState works = helper.getLevel().getBlockState(throat(helper));
        return helper.getBlockState(SteelTests.FRONT).getValue(BrickFurnaceBlock.FORMED) && works.is(TecBlocks.FURNACE_WORKS.get())
                && works.getValue(FurnaceWorksBlock.UP) == 3;
    }

    /** A pipe over a built Blast Furnace's throat; its door broken, the pipe is told. */
    private static void throatFurnaceGoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, SteelTests.FRONT, TecBlocks.BLAST_FURNACE.get());
        @SuppressWarnings("unchecked")
        BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction>[] pipe = new BlockCapabilityCache[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, built(helper), "built, its throat filled"))
                .thenExecute(() -> {
                    pipe[0] = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, throat(helper), Direction.UP);
                    check(helper, pipe[0].getCapability() != null, "a pipe over the throat reaches the furnace");
                })
                .thenExecuteAfter(2, () -> level.destroyBlock(helper.absolutePos(SteelTests.FRONT), false))
                .thenExecuteAfter(5, () -> check(helper, pipe[0].getCapability() == null, "the furnace gone, what the pipe kept is taken back"))
                .thenSucceed();
    }

    /** A pipe set over the shaft before the furnace stands built finds its throat once it does. */
    private static void throatFurnaceComes(GameTestHelper helper) {
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, SteelTests.FRONT, TecBlocks.BLAST_FURNACE.get());
        var pipe = BlockCapabilityCache.create(Capabilities.Item.BLOCK, helper.getLevel(), throat(helper), Direction.UP);
        check(helper, pipe.getCapability() == null, "not built yet: nothing in the shaft's top");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, built(helper), "built, its throat filled"))
                .thenExecuteAfter(5, () -> check(helper, pipe.getCapability() != null, "the furnace built, the pipe finds its throat"))
                .thenSucceed();
    }

    /**
     * A blow at a place far out of reach, as a changed client may send one: its chunk is not loaded to look at the block.
     * Ours alone is asked, not the whole event: Nookworks 1.13.0 looks the block up there itself (NEEDS_FROM_NOOKWORKS.md).
     */
    private static void farBlow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        BlockPos far = helper.absolutePos(BlockPos.ZERO).offset(8_192, 0, 8_192);
        check(helper, !level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "nobody is there");
        dev.nooktech.bulkhead.BulkheadHits.onBlow(new PlayerInteractEvent.LeftClickBlock(player, far, Direction.UP, PlayerInteractEvent.LeftClickBlock.Action.START));
        check(helper, !level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "and nothing was loaded for it");
        helper.succeed();
    }

    /** Shift-clicked, a stack goes between the inventory and the hotbar, as on the other screens; the waiting one stays. */
    private static void splitterShiftClick(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, TecBlocks.CONVEYOR_BELT.get());
        helper.setBlock(at, TecBlocks.SPLITTER_TUNNEL.get());
        var tunnel = helper.getBlockEntity(at, dev.nooktech.conveyor.SplitterTunnelBlockEntity.class);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.getInventory().clearContent();
        player.getInventory().setItem(9, new ItemStack(Items.COBBLESTONE, 10));
        var menu = new dev.nooktech.conveyor.SplitterTunnelMenu(0, player.getInventory(), tunnel);
        menu.quickMoveStack(player, 1);
        check(helper, player.getInventory().getItem(9).isEmpty() && player.getInventory().getItem(0).getCount() == 10,
                "to the hotbar: " + player.getInventory().getItem(0));
        menu.quickMoveStack(player, 28);
        check(helper, player.getInventory().getItem(0).isEmpty() && player.getInventory().getItem(9).getCount() == 10,
                "and back: " + player.getInventory().getItem(9));
        helper.succeed();
    }

    /**
     * Nookworks' energyUse at its greatest: an Arc Furnace at x16 and a Block Breaker before obsidian want more for a tick,
     * and for a block, than their stores hold. Full, they work all the same.
     */
    private static void dearTick(GameTestHelper helper) {
        double was = NookworksConfig.MACHINE_ENERGY.get();
        TecGameTests.afterTest(helper, () -> NookworksConfig.MACHINE_ENERGY.set(was));
        NookworksConfig.MACHINE_ENERGY.set(10.0);
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below(), Blocks.CHEST);
        helper.setBlock(at, TecBlocks.ARC_FURNACE.get());
        ArcFurnaceBlockEntity furnace = helper.getBlockEntity(at, ArcFurnaceBlockEntity.class);
        furnace.setItem(ArcFurnaceBlockEntity.INPUT, new ItemStack(ModRecycling.SCRAP.get(), ArcFurnaceBlockEntity.SCRAP_PER_STEEL));
        furnace.setItem(ArcFurnaceBlockEntity.ELECTRODE, new ItemStack(TecItems.GRAPHITE_ELECTRODE.get()));
        furnace.setPowerStep(4);
        check(helper, furnace.energyPerTick() > ArcFurnaceBlockEntity.CAPACITY, "a tick wants more than it holds: " + furnace.energyPerTick());
        BlockPos breakerAt = new BlockPos(4, 1, 4);
        helper.setBlock(breakerAt, TecBlocks.BLOCK_BREAKER.get().defaultBlockState()
                .setValue(((TecMachineBlock) TecBlocks.BLOCK_BREAKER.get()).facing(), Direction.NORTH));
        BlockBreakerBlockEntity breaker = helper.getBlockEntity(breakerAt, BlockBreakerBlockEntity.class);
        breaker.setOwner(java.util.UUID.randomUUID());
        helper.setBlock(breakerAt.north(), Blocks.OBSIDIAN);
        helper.onEachTick(() -> {
            furnace.energy().set(ArcFurnaceBlockEntity.CAPACITY);
            breaker.energy().set((int) breaker.energy().getCapacityAsLong());
        });
        helper.succeedWhen(() -> {
            check(helper, furnace.machineStatus() != TecStatus.NO_POWER && breaker.machineStatus() != TecStatus.NO_POWER,
                    "full, neither says it has no power: " + furnace.machineStatus() + ", " + breaker.machineStatus());
            var chest = helper.getBlockEntity(at.below(), net.minecraft.world.level.block.entity.ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.STEEL_INGOT.get()) == 1, "the furnace melts its steel");
            check(helper, helper.getBlockState(breakerAt.north()).isAir(), "the breaker breaks the obsidian");
        });
    }

    /** Nookworks' generatorOutput at its greatest: a trough's store lets out as much a tick as it makes at noon. */
    private static void troughSends(GameTestHelper helper) {
        double was = NookworksConfig.GENERATOR_OUTPUT.get();
        TecGameTests.afterTest(helper, () -> NookworksConfig.GENERATOR_OUTPUT.set(was));
        NookworksConfig.GENERATOR_OUTPUT.set(10.0);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, TecBlocks.SOLAR_TROUGH.get());
        helper.setBlock(at.below(), TecBlocks.BATTERY.get());
        SolarTroughBlockEntity trough = helper.getBlockEntity(at, SolarTroughBlockEntity.class);
        trough.energy().set(SolarTroughBlockEntity.CAPACITY);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int out = trough.energy().extract(SolarTroughBlockEntity.CAPACITY, tx);
            check(helper, out >= SolarTroughBlockEntity.peak() && SolarTroughBlockEntity.peak() == 10 * SolarTroughBlockEntity.PEAK,
                    "it makes " + SolarTroughBlockEntity.peak() + " at noon and lets out " + out + " a tick");
        }
        helper.succeed();
    }

    /** The Large Quarry's pickaxe: enchanted as its drops are set, and plain - not an error - where a data pack left that enchantment out. */
    private static void quarryToolPlain(GameTestHelper helper) {
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        for (LargeQuarryBlockEntity.Drops drops : LargeQuarryBlockEntity.Drops.values()) {
            check(helper, LargeQuarryBlockEntity.tool(drops, enchantments::get).isEnchanted() == (drops != LargeQuarryBlockEntity.Drops.PLAIN),
                    "its pickaxe for " + drops);
            check(helper, !LargeQuarryBlockEntity.tool(drops, key -> java.util.Optional.empty()).isEnchanted(), "plain without it: " + drops);
        }
        helper.succeed();
    }

    /** JEI's page of what a speed gear paces names Nookworks' Water Pump, which takes one (Upgrades#kindOf). */
    private static void pumpGeared(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("jei")) {
            helper.succeed(); // a run without JEI (26.4's, till it has a build) has no page to read
            return;
        }
        check(helper, UpgradePages.recipes().stream().anyMatch(recipe -> recipe.machines().stream().anyMatch(stack -> stack.is(ModItems.WATER_PUMP.get()))),
                "the Water Pump is on a gear's page");
        helper.succeed();
    }

    /** A transporter's three filters, the second's item gone from the game (its mod taken out): the third stays the third's. */
    private static void filterGone(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, TecBlocks.COORDINATE_TRANSPORTER.get());
        CoordinateTransporterBlockEntity transporter = helper.getBlockEntity(at, CoordinateTransporterBlockEntity.class);
        CompoundTag saved = transporter.saveWithoutMetadata(registries);
        ListTag filters = new ListTag();
        for (String id : List.of("minecraft:stone", "gone:ingot", "minecraft:iron_ingot")) {
            CompoundTag filter = new CompoundTag();
            filter.putByte("Slot", (byte) filters.size());
            filter.putString("id", id);
            filter.putInt("count", 1);
            filters.add(filter);
        }
        saved.put("filters_by_place", filters);
        transporter.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        check(helper, transporter.filters().getItem(0).is(Items.STONE) && transporter.filters().getItem(1).isEmpty()
                && transporter.filters().getItem(2).is(Items.IRON_INGOT), "each filter at its own coordinate still: "
                + transporter.filters().getItem(1) + ", " + transporter.filters().getItem(2));
        CompoundTag again = transporter.saveWithoutMetadata(registries);
        transporter.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, again));
        check(helper, transporter.filters().getItem(2).is(Items.IRON_INGOT), "and saved and read again");
        helper.succeed();
    }

    /** A stack heavier than a client takes in with a chunk, in a Ropeway Station, an Enchantment Extractor: what is sent can be read. */
    private static void heavyHeld(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack heaviest = heavy();
        CompoundTag more = new CompoundTag();
        more.putByteArray("x", new byte[2_500_000]);
        heaviest.set(DataComponents.CUSTOM_DATA, CustomData.of(more));
        BlockPos foot = new BlockPos(2, 1, 2);
        RopewayTests.station(helper, foot);
        RopewayStationBlockEntity station = helper.getBlockEntity(foot, RopewayStationBlockEntity.class);
        station.setItem(0, heaviest.copy());
        CompoundTag told = station.getUpdateTag(registries);
        check(helper, clientReads(told) && !told.contains("Items") && !told.contains("Owner"), "a station tells its cables, not what it holds: " + told.keySet());
        check(helper, station.saveWithoutMetadata(registries).contains("powered") && station.saveWithoutMetadata(registries).contains("Items"),
                "its save has it all still");
        BlockPos at = new BlockPos(5, 2, 5);
        helper.setBlock(at, TecBlocks.ENCHANTMENT_EXTRACTOR.get());
        EnchantmentExtractorBlockEntity extractor = helper.getBlockEntity(at, EnchantmentExtractorBlockEntity.class);
        extractor.setItem(EnchantmentExtractorBlockEntity.INPUT, heaviest.copy());
        check(helper, clientReads(extractor.getUpdateTag(registries)), "nor an extractor");
        helper.succeed();
    }

    /** A creative player, no operator, sets down a Quarry whose item says it is another's: it is theirs. An operator's copy stays as it was. */
    private static void forgedOwner(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        UUID other = UUID.randomUUID();
        check(helper, player.getAbilities().instabuild && !player.canUseGameMasterBlocks(), "a creative player who is no operator");
        BlockPos floor = new BlockPos(3, 1, 3);
        helper.setBlock(floor, Blocks.STONE);
        CompoundTag data = new CompoundTag();
        data.store("Owner", UUIDUtil.CODEC, other);
        ItemStack forged = new ItemStack(TecItems.QUARRY.get());
        forged.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(TecBlockEntities.QUARRY.get(), data));
        player.setItemInHand(InteractionHand.MAIN_HAND, forged);
        BlockPos on = helper.absolutePos(floor);
        player.snapTo(on.getX() + 0.5, on.getY() + 1, on.getZ() + 3.5);
        player.gameMode.useItemOn(player, helper.getLevel(), forged, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(on.above()), Direction.UP, on, false));
        QuarryBlockEntity quarry = helper.getBlockEntity(floor.above(), QuarryBlockEntity.class);
        check(helper, player.getUUID().equals(quarry.owner()), "its owner is whoever set it down: " + quarry.owner() + ", named " + other);
        helper.succeed();
    }

    /** A Wrench linked to a transporter, its holder a spectator: a click on a wall adds no coordinate; back in creative, it does. */
    private static void spectatorLinks(GameTestHelper helper) {
        Player watching = helper.makeMockPlayer(GameType.SPECTATOR);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, TecBlocks.COORDINATE_TRANSPORTER.get());
        CoordinateTransporterBlockEntity transporter = helper.getBlockEntity(at, CoordinateTransporterBlockEntity.class);
        BlockPos wall = new BlockPos(5, 2, 5);
        helper.setBlock(wall, Blocks.STONE);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        wrench.set(TecComponents.TRANSPORTER_LINK.get(), GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(at)));
        watching.setItemInHand(InteractionHand.MAIN_HAND, wrench.copy());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos on = helper.absolutePos(wall);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false);
        CommonHooks.onRightClickBlock(watching, InteractionHand.MAIN_HAND, on, hit);
        check(helper, transporter.targets().isEmpty(), "a spectator's click sets nothing");
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, on, hit);
        check(helper, transporter.targets().size() == 1, "a player's does: " + transporter.targets().size());
        helper.succeed();
    }

    /** A Data Bank between two full Tape Decks, with {@code energyUse} as the server sets it: a period's standing power for two is more than a deck holds. */
    private static void bankOfTwo(GameTestHelper helper, double energyUse) {
        double was = MachineTuning.factor(NookworksConfig.MACHINE_ENERGY);
        NookworksConfig.MACHINE_ENERGY.set(energyUse);
        TecGameTests.afterTest(helper, () -> NookworksConfig.MACHINE_ENERGY.set(was));
        BlockPos at = new BlockPos(3, 2, 2);
        helper.setBlock(at.west(), TecBlocks.TAPE_DECK.get());
        helper.setBlock(at.east(), TecBlocks.TAPE_DECK.get());
        helper.setBlock(at, TecBlocks.MOB_DATA_BANK.get());
        TapeDeckBlockEntity west = helper.getBlockEntity(at.west(), TapeDeckBlockEntity.class);
        TapeDeckBlockEntity east = helper.getBlockEntity(at.east(), TapeDeckBlockEntity.class);
        MobDataBankBlockEntity bank = helper.getBlockEntity(at, MobDataBankBlockEntity.class);
        helper.onEachTick(() -> {
            west.energy().set((int) west.energy().getCapacityAsLong());
            east.energy().set((int) east.energy().getCapacityAsLong());
        });
        helper.runAfterDelay(45, () -> {
            check(helper, bank.uses() == 2, "the bank serves its two decks: " + bank.uses());
            check(helper, bank.powered(), "energyUse " + energyUse + ": both decks full (" + west.energyStored() + " FE each), and the bank between them has no power: a period's "
                    + (long) MobDataBankBlockEntity.standingCost() * MobDataBankBlockEntity.PERIOD * bank.uses() + " FE is asked of one deck in one draw");
            helper.succeed();
        });
    }

    /** The power a chunk asks set to its most: a loader's store holds its whole square's start, and it takes in more than it draws. */
    private static void dearChunks(GameTestHelper helper) {
        int was = TecServerConfig.energyPerChunk();
        TecGameTests.afterTest(helper, () -> TecServerConfig.ENERGY_PER_CHUNK.set(was));
        TecServerConfig.ENERGY_PER_CHUNK.set(1_000);
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, TecBlocks.CHUNK_LOADER.get());
        ChunkLoaderBlockEntity loader = helper.getBlockEntity(at, ChunkLoaderBlockEntity.class);
        int whole = ChunkLoaderBlockEntity.cost(ChunkLoaderBlockEntity.CELLS);
        check(helper, loader.energy().getCapacityAsLong() >= (long) whole * ChunkLoaderBlockEntity.START_TICKS, "it holds a whole square's start: "
                + loader.energy().getCapacityAsLong());
        int in;
        try (Transaction tx = Transaction.openRoot()) {
            in = loader.energy().insert(Integer.MAX_VALUE, tx);
        }
        check(helper, in > whole, "and takes in more in a tick than it draws: " + in + " of " + whole);
        helper.succeed();
    }

    /**
     * Two chests on a Stock Sensor's network, one of them out of the loaded world: what is left is under the count, and the
     * signal stays as it was, the sensor saying why. With enough in what is loaded it goes by that; all loaded again, it
     * counts as ever.
     */
    private static void sensorPartAway(GameTestHelper helper) {
        for (int x = 1; x <= 4; x++) {
            StockTests.cable(helper, new BlockPos(x, 1, 3));
        }
        Container near = StockTests.chest(helper, new BlockPos(1, 1, 2), new ItemStack(Items.IRON_INGOT, 20));
        BlockPos far = new BlockPos(4, 1, 2);
        Container store = StockTests.chest(helper, far, new ItemStack(Items.IRON_INGOT, 64));
        StockSensorBlockEntity sensor = StockTests.sensorAt(helper, new BlockPos(2, 1, 4), Direction.SOUTH);
        sensor.setFilter(new ItemStack(Items.IRON_INGOT));
        sensor.setCount(64);
        BlockPos away = helper.absolutePos(far);
        helper.startSequence()
                .thenExecuteAfter(12, () -> {
                    check(helper, sensor.signal() == 0 && sensor.state() == StockSensorBlockEntity.State.ENOUGH, "84 of 64: no signal, " + sensor.signal());
                    sensor.useTestAway(away::equals);
                })
                .thenExecuteAfter(12, () -> {
                    check(helper, sensor.signal() == 0, "a store out of sight is no empty one: " + sensor.signal());
                    check(helper, sensor.state() == StockSensorBlockEntity.State.PART_AWAY && sensor.held() == 20, "it says so: " + sensor.state());
                    near.setItem(1, new ItemStack(Items.IRON_INGOT, 64));
                })
                .thenExecuteAfter(12, () -> {
                    check(helper, sensor.state() == StockSensorBlockEntity.State.ENOUGH, "enough in what is loaded: " + sensor.state());
                    near.clearContent();
                    store.clearContent();
                    sensor.useTestAway(null);
                })
                .thenExecuteAfter(12, () -> check(helper, sensor.signal() == 15 && sensor.state() == StockSensorBlockEntity.State.BELOW,
                        "all of it seen, and empty: 15, " + sensor.signal()))
                .thenSucceed();
    }

    /**
     * A flow begun a little over a second ago through a Power Meter, the meter saved and loaded: its last ten seconds'
     * reading is what it was, well under its last second's - not the last second's (the review of 2026-12-26: all ten
     * seconds were given the last second's flow, so its screen read ten seconds of it at once). And read from saves
     * made by hand, each pair of readings a meter can come to reads as it was saved - those a rounding parts too (5 FE/t
     * for 19 ticks reads 5 and 0: its ten seconds' came back 1, and the meter saved again differed from its save).
     */
    private static void meterTen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, TecBlocks.POWER_METER.get().defaultBlockState().setValue(PowerMeterBlock.FACING, Direction.EAST));
        helper.setBlock(pos.east(), TecBlocks.POWER_METER.get().defaultBlockState().setValue(PowerMeterBlock.FACING, Direction.EAST));
        PowerMeterBlockEntity meter = helper.getBlockEntity(pos, PowerMeterBlockEntity.class);
        meter.setRedstoneMode(RedstoneMode.ALWAYS);
        PowerMeterBlockEntity next = helper.getBlockEntity(pos.east(), PowerMeterBlockEntity.class);
        next.setRedstoneMode(RedstoneMode.ALWAYS);
        helper.onEachTick(() -> {
            EnergyHandler in = level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), Direction.WEST);
            if (in != null) {
                try (Transaction tx = Transaction.openRoot()) {
                    in.insert(600, tx);
                    tx.commit();
                }
            }
            next.energy().set(0);
        });
        helper.runAfterDelay(30, () -> {
            int second = meter.lastSecond();
            int ten = meter.lastTen();
            check(helper, second == 600 && ten > 0 && ten < 200, "(the premise) 600 FE/t for a second and a half: its last second reads 600, its last ten far less: "
                    + second + ", " + ten);
            PowerMeterBlockEntity loaded = SaveTests.reload(helper, pos, PowerMeterBlockEntity.class);
            check(helper, loaded.lastSecond() == second && loaded.lastTen() == ten,
                    "loaded again, both read what they read: " + loaded.lastSecond() + " and " + loaded.lastTen() + " for " + second + " and " + ten);
            var registries = level.registryAccess();
            net.minecraft.nbt.CompoundTag saved = loaded.saveWithoutMetadata(registries);
            int most = PowerMeterBlockEntity.RATE;
            for (int[] pair : new int[][] {{5, 0}, {105, 10}, {15, 1}, {600, 90}, {0, 0}, {7, 7}, {0, 30}, {1, 0}, {most, most}, {0, most * 9 / 10}}) {
                saved.putInt("flow_second", pair[0]);
                saved.putInt("flow_ten", pair[1]);
                PowerMeterBlockEntity read = new PowerMeterBlockEntity(loaded.getBlockPos(), loaded.getBlockState());
                read.setLevel(level);
                read.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, saved));
                check(helper, read.lastSecond() == pair[0] && read.lastTen() == pair[1],
                        "saved reading " + pair[0] + " and " + pair[1] + ", it reads " + read.lastSecond() + " and " + read.lastTen());
            }
            helper.succeed();
        });
    }

    /** A steady flow through a Power Meter, the meter saved and loaded: its comparator reads what it read, not from nothing up again. */
    private static void meterSignal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, TecBlocks.POWER_METER.get().defaultBlockState().setValue(PowerMeterBlock.FACING, Direction.EAST));
        helper.setBlock(pos.east(), TecBlocks.POWER_METER.get().defaultBlockState().setValue(PowerMeterBlock.FACING, Direction.EAST));
        PowerMeterBlockEntity meter = helper.getBlockEntity(pos, PowerMeterBlockEntity.class);
        meter.setRedstoneMode(RedstoneMode.ALWAYS);
        PowerMeterBlockEntity next = helper.getBlockEntity(pos.east(), PowerMeterBlockEntity.class);
        next.setRedstoneMode(RedstoneMode.ALWAYS);
        helper.onEachTick(() -> {
            // asked for anew each tick: the meter loaded again is a new block entity
            EnergyHandler in = level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), Direction.WEST);
            if (in != null) {
                try (Transaction tx = Transaction.openRoot()) {
                    in.insert(600, tx);
                    tx.commit();
                }
            }
            next.energy().set(0);
        });
        helper.runAfterDelay(45, () -> {
            int before = meter.signal();
            check(helper, before == 9, "(the premise) 600 FE/t on the 1,000 scale reads 9: " + before + " (" + meter.lastSecond() + " FE/t)");
            PowerMeterBlockEntity loaded = SaveTests.reload(helper, pos, PowerMeterBlockEntity.class);
            helper.runAfterDelay(3, () -> {
                check(helper, loaded.signal() == before, "its chunk loaded again with the flow unbroken, a comparator should still read "
                        + before + ": it reads " + loaded.signal() + " (" + loaded.lastSecond() + " FE/t on its screen)");
                helper.succeed();
            });
        });
    }

    /** A coil with a wire started, shift-clicked into a chest: the chest shut, it stacks with another; in the hand it keeps it. */
    private static void startPutAway(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        ItemStack coil = new ItemStack(TecItems.WIRE_COIL.get(), 3);
        coil.set(TecComponents.WIRE_START.get(), GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(1, 2, 1))));
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(at, ChestBlockEntity.class);
        player.getInventory().setItem(0, coil.copy());
        player.openMenu(chest);
        chest.setItem(0, coil.copy());
        player.closeContainer();
        check(helper, ItemStack.isSameItemSameComponents(chest.getItem(0), new ItemStack(TecItems.WIRE_COIL.get())) && chest.getItem(0).getCount() == 3,
                "in the chest the coils are plain ones: " + chest.getItem(0).getComponentsPatch());
        check(helper, player.getInventory().getItem(0).has(TecComponents.WIRE_START.get()), "in hand the wire is still started");
        helper.succeed();
    }

    /** A Tape Deck carried off as it plays: set down it is silent, not thinking it plays a song stopped with its old place. */
    private static void deckCarried(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = new BlockPos(2, 2, 2);
        BlockPos to = new BlockPos(5, 2, 2);
        helper.setBlock(from, TecBlocks.TAPE_DECK.get());
        TapeDeckBlockEntity deck = helper.getBlockEntity(from, TapeDeckBlockEntity.class);
        deck.energy().set((int) deck.energy().getCapacityAsLong());
        deck.setItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_CAT));
        check(helper, deck.play(level, Items.MUSIC_DISC_CAT) && deck.playing(), "it plays");
        var taken = Carrying.take(level, helper.absolutePos(from), null);
        check(helper, taken.isPresent() && Carrying.put(level, helper.absolutePos(to), Rotation.NONE, taken.get(), null).placed(), "carried to another place");
        TapeDeckBlockEntity there = helper.getBlockEntity(to, TapeDeckBlockEntity.class);
        check(helper, !there.playing() && there.getItem(TapeDeckBlockEntity.DISC).is(Items.MUSIC_DISC_CAT), "silent there, its disc in it");
        helper.succeed();
    }

    /** A stack heavy with data, as a changed client names one - or as a box of written books is. */
    private static ItemStack heavy() {
        ItemStack stack = new ItemStack(Items.SHULKER_BOX);
        CompoundTag tag = new CompoundTag();
        tag.putByteArray("x", new byte[1_200_000]);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    /** {@code told} read as a client reads a chunk's block entities: past 2 MiB it refuses, and is cut off. */
    private static boolean clientReads(CompoundTag told) {
        ByteBuf buf = Unpooled.buffer();
        try {
            FriendlyByteBuf.writeNbt(buf, told);
            FriendlyByteBuf.readNbt(buf);
            return true;
        } catch (RuntimeException refused) {
            return false;
        } finally {
            buf.release();
        }
    }

    /**
     * Ghosts of stacks heavy with data, set from JEI on a Monitor and by hand on a Sorting Tunnel: kept as their kind alone,
     * and what a client is sent with the chunk it can read; a named and enchanted tool keeps all it has.
     */
    private static void heavyGhost(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        var registries = helper.getLevel().registryAccess();
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH));
        MonitorControllerBlockEntity controller = helper.getBlockEntity(at, MonitorControllerBlockEntity.class);
        BlockPos near = helper.absolutePos(at);
        player.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 1.5);
        player.containerMenu = MonitorMenu.server(5, player.getInventory(), controller);
        for (int line = 0; line < 2; line++) {
            TecNetwork.ghostSet(player, new TecNetwork.Ghost(5, MonitorMenu.STOCK_SLOT + line, heavy()));
            ItemStack kept = player.containerMenu.slots.get(MonitorMenu.STOCK_SLOT + line).getItem();
            check(helper, kept.is(Items.SHULKER_BOX) && kept.isComponentsPatchEmpty(), "a heavy stack's kind alone is kept: " + kept);
        }
        check(helper, clientReads(controller.getUpdateTag(registries)), "a Monitor's stock lines can be read by the clients sent them");
        player.closeContainer();
        BlockPos there = new BlockPos(4, 1, 4);
        helper.setBlock(there, TecBlocks.SORTING_TUNNEL.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        SortingTunnelBlockEntity tunnel = helper.getBlockEntity(there, SortingTunnelBlockEntity.class);
        SortingTunnelMenu menu = new SortingTunnelMenu(6, player.getInventory(), tunnel);
        for (int entry = 0; entry < 2; entry++) {
            menu.setCarried(heavy());
            menu.clicked(entry, 0, ContainerInput.PICKUP, player);
        }
        menu.setCarried(ItemStack.EMPTY);
        check(helper, clientReads(tunnel.getUpdateTag(registries)), "and a Sorting Tunnel's entries");
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE, 1);
        tool.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("a name"));
        tool.setDamageValue(7);
        check(helper, ItemStack.matches(GhostSlots.of(tool, registries), tool), "a named, worn tool is kept as it is");
        helper.succeed();
    }

    private static ServerPlayer aboard(GameTestHelper helper, Gondola gondola) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Vec3 at = gondola.position();
        player.snapTo(at.x + 1.0, helper.absoluteVec(Vec3.ZERO).y + 1, at.z, 0, 0);
        gondola.interact(player, InteractionHand.MAIN_HAND, at);
        check(helper, player.getVehicle() == gondola, "the player steps in");
        return player;
    }

    /**
     * A rider presses sneak once on a running gondola and holds it (their game sends the key's state only as it changes):
     * ten ticks on, the server still has them in the gondola's place, not where they pressed it.
     */
    private static void sneakingRider(GameTestHelper helper) {
        Gondola gondola = RopewayTests.gondola(helper);
        ServerPlayer player = aboard(helper, gondola);
        int[] held = {-1};
        helper.onEachTick(() -> {
            if (held[0] > 10 || gondola.state() != Gondola.State.MOVING || player.getVehicle() != gondola) {
                return;
            }
            if (held[0] < 0) {
                if (gondola.speed() >= 0.05) {
                    player.setShiftKeyDown(true); // pressed now, and held: no further word of it comes from their game
                    held[0] = 0;
                }
                return;
            }
            if (++held[0] == 10) {
                double behind = Math.hypot(player.getX() - gondola.getX(), player.getZ() - gondola.getZ());
                check(helper, player.getVehicle() == gondola, "kept aboard while it runs");
                check(helper, behind < 0.3, "a rider holding sneak is carried on with the running gondola on the server: left "
                        + behind + " blocks behind it after ten ticks");
                helper.succeed();
            }
        });
    }

    /** A rider teleported while their sneak key is down (a command, a pearl landing, another mod's warp) leaves the gondola. */
    private static void teleportedRider(GameTestHelper helper) {
        Gondola gondola = RopewayTests.gondola(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = aboard(helper, gondola);
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0] || gondola.state() != Gondola.State.MOVING || player.getVehicle() != gondola || gondola.speed() < 0.05) {
                return;
            }
            done[0] = true;
            player.setShiftKeyDown(true);
            Vec3 to = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
            player.teleportTo(level, to.x, to.y, to.z, Set.of(), 0.0F, 0.0F, false);
            check(helper, player.getVehicle() == null, "a rider teleported away is off the gondola, their sneak key down or not: still its passenger");
            helper.succeed();
        });
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Two lanes of seven belts side by side: one reckoning of them walks each run once, not once for every belt of it. */
    private static void lanesWalk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> places = new ArrayList<>();
        for (int z = 2; z <= 3; z++) {
            for (int x = 0; x <= 6; x++) {
                places.add(new BlockPos(x, 1, z));
            }
        }
        for (BlockPos pos : places) {
            TecGameTests.place(helper, pos, TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        List<ConveyorBeltBlockEntity> belts = places.stream().map(pos -> helper.getBlockEntity(pos, ConveyorBeltBlockEntity.class)).toList();
        check(helper, belts.get(0).run(level).size() == 7, "a lane is a run of seven: " + belts.get(0).run(level).size());
        int walked = 0;
        try {
            Field walkedAt = field(ConveyorBeltBlockEntity.class, "walkedAt");
            for (ConveyorBeltBlockEntity belt : belts) {
                walkedAt.setLong(belt, Long.MIN_VALUE); // nothing walked this tick but what the reckoning asks
            }
            Field changes = field(ConveyorBeltBlockEntity.class, "changes");
            changes.setLong(null, changes.getLong(null) + 1);
            ((java.util.Map<?, ?>) field(Kinetics.class, "TICKS").get(null)).clear();
            Kinetics.netFor(level, belts.get(0));
            for (ConveyorBeltBlockEntity belt : belts) {
                walked += walkedAt.getLong(belt) == level.getGameTime() ? 1 : 0;
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        check(helper, walked == 2, "two runs side by side are each walked once for a reckoning: " + walked + " of " + belts.size() + " belts walked theirs");
        helper.succeed();
    }

    /** The renderer draws exactly the belts that have a hub, whatever their shape. */
    private static void drums(GameTestHelper helper) {
        for (BlockState state : TecBlocks.CONVEYOR_BELT.get().getStateDefinition().getPossibleStates()) {
            check(helper, ConveyorBeltRenderer.drums(state) != ConveyorBeltBlock.hubs(state).isEmpty(), "drawn for its hubs alone: " + state);
        }
        helper.succeed();
    }

    /**
     * A finished potion waiting in a brewer walled in above and below; a pipe asks whether it could draw it and calls the
     * transaction off (ResourceHandlerUtil#move asks so before every move); then a chest is set under the brewer: it hands
     * the potion down as it would have.
     */
    private static void brewerAsked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos.above(), Blocks.STONE);
        helper.setBlock(pos, TecBlocks.AUTO_BREWER.get());
        AutoBrewerBlockEntity brewer = helper.getBlockEntity(pos, AutoBrewerBlockEntity.class);
        brewer.energy().set((int) brewer.energy().getCapacityAsLong());
        brewer.setPowerStep(4);
        brewer.setItem(0, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.WATER));
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.DRAGON_BREATH));
        BrewerTests.closeFrom(brewer, 1);
        int[] before = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, brewer.getItem(0).is(Items.LINGERING_POTION) && finished(level, brewer) == 1,
                        "brewed, and waiting finished with nowhere to go"))
                .thenExecute(() -> {
                    before[0] = finished(level, brewer);
                    ResourceHandler<ItemResource> pipe = level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.NORTH);
                    check(helper, pipe != null, "a pipe at its side reaches it");
                    int asked;
                    try (Transaction tx = Transaction.openRoot()) { // asked only: never committed
                        asked = pipe.extract(0, ItemResource.of(brewer.getItem(0)), 1, tx);
                    }
                    check(helper, asked == 1 && brewer.getItem(0).is(Items.LINGERING_POTION), "the pipe could draw it, and took nothing");
                    helper.setBlock(pos.below(), Blocks.CHEST);
                })
                .thenExecuteAfter(60, () -> {
                    ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
                    check(helper, TecGameTests.countIn(chest, Items.LINGERING_POTION) == 1,
                            "room came below and the brewer did not hand its finished potion down: finished was " + before[0] + " before the pipe asked and is "
                                    + finished(level, brewer) + " now, the potion still in its place: " + brewer.getItem(0));
                })
                .thenSucceed();
    }

    private static int finished(ServerLevel level, AutoBrewerBlockEntity brewer) {
        return brewer.saveCustomOnly(level.registryAccess()).getIntOr("finished", 0);
    }

    /** An endless store (NeoForge's own handler for one: Long.MAX_VALUE of its item) and a chest of the same count as no less than one. */
    private static void endlessCount(GameTestHelper helper) {
        ItemResource stone = ItemResource.of(Items.STONE);
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        StorageNetwork.Member endless = new StorageNetwork.Member(at, Direction.UP, at.asLong(), false);
        StorageNetwork.Member chest = new StorageNetwork.Member(at.above(), Direction.UP, at.above().asLong(), false);
        long count = StorageNetwork.count(List.of(
                new StorageNetwork.Link(endless, new InfiniteResourceHandler<>(stone), StorageSettings.DEFAULT, 0),
                new StorageNetwork.Link(chest, VanillaContainerWrapper.of(new SimpleContainer(new ItemStack(Items.STONE, 64))), StorageSettings.DEFAULT, 1)), stone);
        check(helper, count > 0, "an endless store and a chest of 64 stone count as " + count + " stone: the terminal's take refuses a count of none or less");
        helper.succeed();
    }

    /** A Stirring Tank with the best gear at a Lime Kiln, work set to half its length: a tick's share of gas is more than it held. */
    private static void shortStir(GameTestHelper helper) {
        double was = NookworksConfig.MACHINE_TIME.get();
        TecGameTests.afterTest(helper, () -> NookworksConfig.MACHINE_TIME.set(was));
        NookworksConfig.MACHINE_TIME.set(0.5);
        BlockPos tank = new BlockPos(3, 2, 3);
        LimeKilnTests.stirring(helper, new BlockPos(1, 2, 3), tank);
        helper.succeedWhen(() -> check(helper, LimeKilnTests.calcite(helper, tank) > 0, "calcite comes out, the tank's work two ticks long"));
    }
}

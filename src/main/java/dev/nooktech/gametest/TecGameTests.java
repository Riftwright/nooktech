package dev.nooktech.gametest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import dev.nooktech.NookTech;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Nook Technology's headless tests: {@code .\tools\gradle.ps1 runGameTestServer} runs them all and fails the build if
 * one fails. Classes by theme, each registering its own; the arena (data/nooktech/structure/arena.nbt, Nookworks') is 7
 * wide, 10 high and 7 deep, a stone floor at y 0. {@code -PonlyTests=prefix_} runs only the tests named so.
 */
public final class TecGameTests {
    private static final Map<String, Integer> TIMEOUTS = new HashMap<>();
    /** Tests that change a setting every machine works by while they run, each in a batch of its own (see {@link #testAlone}). */
    private static final Set<String> ALONE = new HashSet<>();
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, NookTech.MODID);

    static {
        HopperTests.register();
        ToolTests.register();
        UpgradeTests.register();
        PumpTests.register();
        SifterTests.register();
        WireDrawerTests.register();
        CentrifugeTests.register();
        PumpkinCarverTests.register();
        AutoCrafterTests.register();
        ChunkLoaderTests.register();
        QuarryTests.register();
        LargeQuarryTests.register();
        TextFixTests.register();
        VanillaFitTests.register();
        SignalDisplayTests.register();
        FurnacePortTests.register();
        TooltipLinesTests.register();
        StoppedOutputTests.register();
        OutletTests.register();
        FishingTests.register();
        FarmTests.register();
        ConveyorTests.register();
        TrestleTests.register();
        ReviewTests.register();
        Round4Tests.register();
        ShaftTests.register();
        KineticTests.register();
        WireTests.register();
        ZiplineTests.register();
        RopewayTests.register();
        FeederTests.register();
        BrewerTests.register();
        EnchanterTests.register();
        ExtractorTests.register();
        AutomationTests.register();
        TransporterTests.register();
        PlacingAuditTests.register();
        WitherLineTests.register();
        BulkheadTests.register();
        PowerMeterTests.register();
        PowerTests.register();
        RenewableTests.register();
        MaterialTests.register();
        QuenchTests.register();
        SteelTests.register();
        LimeKilnTests.register();
        BenzeneTests.register();
        DyeWorksTests.register();
        TarOutletTests.register();
        DecoTests.register();
        BraceTests.register();
        MagnetTests.register();
        TankTests.register();
        LargeExperienceTankTests.register();
        LavaTests.register();
        FurnaceSteelworkTests.register();
        BatteryTests.register();
        SolarTests.register();
        DataTests.register();
        ProgressTests.register();
        BlockTests.register();
        ScreenTests.register();
        FilledScreenTests.register();
        TabTests.register();
        SaveTests.register();
        SaveCompat.register();
        StorageTests.register();
        MonitorTests.register();
        VisualizerTests.register();
        WoodcutterTests.register();
        PoweredSmithingTests.register();
        PoweredLoomTests.register();
        TapeDeckTests.register();
        WadeTests.register();
        StockTests.register();
        DataBankTests.register();
        PartsTests.register();
        MixinTests.register();
        PlayFixTests.register();
        LiquidTests.register();
        TunnelTests.register();
        WrenchTests.register();
        PlanterGearTests.register();
        PlanterTillTests.register();
        SoulStirTests.register();
        MachineScanTests.register();
        CarryTests.register();
        HandTruckTests.register();
        PackingTests.register();
        Review1224Tests.register();
        LeanedOnTests.register();
        DataWordTests.register();
        LeftoverTests.register();
        BalerTests.register();
        R24FixTests.register();
        NightTests.register();
        ReviewR3Tests.register();
        WorkTimeTests.register();
        NamedTests.register();
        SelfCheckTests.register();
        RecipePageTests.register();
        SelfCheckMachineTests.register();
        SelfCheckRuleTests.register();
        LogisticsFixTests.register();
        BlockFixTests.register();
        StatTests.register();
        DrawCostTests.register();
        LineLightTests.register();
        if (ModList.get().isLoaded("jade")) {
            JadeTests.register();
        }
    }

    public static void register(IEventBus modEventBus) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        FUNCTIONS.register(modEventBus);
        ProbeLiquids.register(modEventBus);
        modEventBus.addListener(TecGameTests::onRegisterTests);
    }

    /**
     * Whether JEI is in this run: what a JEI page shows is read from its categories, which are JEI's classes. Since 26.4
     * it is not (JEI has no 26.4 build yet, and build.gradle runs without it): those tests, and the checks of a page in a
     * test, wait for it, as the Jade tests wait for Jade.
     */
    static boolean jei() {
        return ModList.get().isLoaded("jei");
    }

    static void test(String name, Consumer<GameTestHelper> body) {
        FUNCTIONS.register(name, () -> body);
    }

    static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        TIMEOUTS.put(name, maxTicks);
        test(name, body);
    }

    /**
     * Waits by the clock, here on the server's thread, until the level's light has followed the blocks a test set -
     * {@code settled} - with its light engine set going meanwhile; five seconds at most. Whether it did.
     * <p>
     * The GameTest server runs its next tick with no pause between, so a light change - a lamp set, a roof's shadow -
     * waits unworked unless a thousand others, or a chunk let go, set the engine going (the sifter's tray, 2026-11-07,
     * asks in its own wait); and once going it works on another thread, in its own time, while a batch's ticks run on:
     * 200 of them can pass before a lamp's light is in. So which tests share a batch decided whether one that reads the
     * level's light passed: two tests added before the lines' and the roofed Solar Troughs' moved the batches on 26.4,
     * and they failed in most whole runs (2026-12-22) - with the engine set going at each of their ticks, too.
     */
    static boolean lightSettles(GameTestHelper helper, java.util.function.BooleanSupplier settled) {
        net.minecraft.server.level.ThreadedLevelLightEngine engine = helper.getLevel().getChunkSource().getLightEngine();
        long from = System.nanoTime();
        boolean in = settled.getAsBoolean();
        while (!in && System.nanoTime() - from < 5_000_000_000L) {
            engine.tryScheduleUpdate();
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            in = settled.getAsBoolean();
        }
        long waited = (System.nanoTime() - from) / 1_000_000;
        if (!in || waited >= 100) {
            // said, so that a slow light shows in a run's log by how much
            com.mojang.logging.LogUtils.getLogger().info("The level's light {} after {} ms, by the test at {}",
                    in ? "was in" : "was not in", waited, helper.absolutePos(net.minecraft.core.BlockPos.ZERO).toShortString());
        }
        return in;
    }

    /**
     * A test run in a batch of its own, the others' batches before or after it: one that changes a setting of the
     * server's for its length (Nookworks' workTime), which would change the pace of every test running beside it; or one
     * that checks a machine of its own earns the players near it nothing (TecTriggers.didNear), which a machine of a test
     * beside it, within reach of them, could.
     */
    static void testAlone(String name, int maxTicks, Consumer<GameTestHelper> body) {
        ALONE.add(name);
        test(name, maxTicks, body);
    }

    private static void onRegisterTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(NookTech.id("default"));
        String only = System.getProperty("nooktech.onlyTests", "");
        List<String> prefixes = only.isBlank() ? List.of() : List.of(only.split(","));
        FUNCTIONS.getEntries().forEach(fn -> {
            ResourceKey<Consumer<GameTestHelper>> key = fn.key();
            String name = key.identifier().getPath();
            if (!prefixes.isEmpty() && prefixes.stream().noneMatch(name::startsWith)) {
                return;
            }
            // the multiblocks fill the arena, and some tests change a setting: each in a batch of its own, out of the others' way
            Holder<TestEnvironmentDefinition<?>> batch = name.startsWith("structure_") || ALONE.contains(name)
                    ? event.registerEnvironment(NookTech.id(name)) : env;
            event.registerTest(key.identifier(), new FunctionGameTestInstance(key,
                    new TestData<>(batch, NookTech.id("arena"), TIMEOUTS.getOrDefault(name, 100), 0, true)));
        });
    }

    /**
     * A player in the level, as the helper's own mock is, taken out of it when the test ends, passed or failed: one left
     * behind stays in the server's player list, awake, and Nookworks' test that a night passes when everyone sleeps (run
     * beside ours with -PwithNookworksTests) never saw it pass. As Nookworks' own MockPlayers.inLevel does.
     */
    @SuppressWarnings("removal")
    static ServerPlayer serverPlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        // facing south, head and all, as Nookworks' MockPlayers since 26.4: a new living thing now faces any way round
        // (26.3 at most 6 degrees), and a test that turns its player by its yaw leaves the head - and the view, which
        // follows the head - where it was
        player.setYRot(0.0F);
        player.setYBodyRot(0.0F);
        player.setYHeadRot(0.0F);
        player.yHeadRotO = 0.0F;
        player.setOldPosAndRot();
        MinecraftServer server = helper.getLevel().getServer();
        afterTest(helper, () -> {
            if (server.getPlayerList().getPlayer(player.getUUID()) == player) {
                server.getPlayerList().remove(player); // unless the test took it out itself
            }
        });
        return player;
    }

    /**
     * The sounds played round the test's arena from now until it ends, in order (another test's, further off, left out):
     * what the server plays through its level (NeoForge's PlayLevelSoundEvent), heard by players near it.
     */
    static List<net.minecraft.sounds.SoundEvent> heard(GameTestHelper helper) {
        List<net.minecraft.sounds.SoundEvent> heard = new java.util.ArrayList<>();
        AABB around = helper.getBounds().inflate(4);
        Consumer<net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition> listen = event -> {
            if (event.getLevel() == helper.getLevel() && event.getSound() != null && around.contains(event.getPosition())) {
                heard.add(event.getSound().value());
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition.class, listen);
        afterTest(helper, () -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listen));
        return heard;
    }

    /** Runs {@code undo} when the test ends, passed or failed: what it changed outside its arena, put back. */
    static void afterTest(GameTestHelper helper, Runnable undo) {
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {}

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                undo.run();
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                undo.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {}
        });
    }

    /** Whether {@code player} has earned the add-on's advancement {@code name} (failing the test if there is none so). */
    static boolean earned(GameTestHelper helper, ServerPlayer player, String name) {
        AdvancementHolder advancement = helper.getLevel().getServer().getAdvancements().get(NookTech.id(name));
        check(helper, advancement != null, "no advancement " + name);
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            throw helper.assertionException(Component.literal(message));
        }
    }

    /** Sets {@code state} at {@code pos}, then works out its shape from its neighbours, as being set down by hand would. */
    static void place(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.setBlock(pos, state);
        BlockPos at = helper.absolutePos(pos);
        BlockState shaped = Block.updateFromNeighbourShapes(state, helper.getLevel(), at);
        helper.getLevel().setBlock(at, shaped, Block.UPDATE_ALL);
    }

    static int countIn(Container container, Item item) {
        int count = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).is(item)) {
                count += container.getItem(i).getCount();
            }
        }
        return count;
    }

    /**
     * A chest at {@code pos} filled with dirt: a machine over it keeps its results in its slots, as with a full chest a
     * player left there (with no container under it, a machine drops them out, as Nookworks' do).
     */
    static ChestBlockEntity fullChest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
        for (int s = 0; s < chest.getContainerSize(); s++) {
            chest.setItem(s, new ItemStack(Items.DIRT, 64));
        }
        return chest;
    }

    /**
     * How many of {@code item} lie as item entities in {@code pos}'s column, within three blocks over its foot (on a
     * low machine as on a full one), or with {@code above} false within three under it.
     */
    static int lying(GameTestHelper helper, BlockPos pos, Item item, boolean above) {
        BlockPos at = helper.absolutePos(pos);
        double y = at.getY();
        AABB column = new AABB(at.getX(), y + (above ? 0 : -3), at.getZ(), at.getX() + 1, y + (above ? 3 : 0), at.getZ() + 1);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, column, e -> e.isAlive() && e.getItem().is(item)).stream()
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    private TecGameTests() {}
}

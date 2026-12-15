package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.TecParts;
import dev.nooktech.TecSettings;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.carving.PumpkinCarverBlockEntity;
import dev.nooktech.client.settings.SettingsModel;
import dev.nooktech.databank.Collected;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.deck.TapeDeckBlockEntity;
import dev.nooktech.loom.BannerDesign;
import dev.nooktech.loom.PoweredLoomBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.power.PowerMeterBlockEntity;
import dev.nooktech.quarry.PlainDrops;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.smithing.PoweredSmithingTableBlockEntity;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/**
 * What the night of 2026-12-14 found, the whole mod read again: a piece or a banner held, not lost, while the Data Bank
 * it is made from is short of power; a bank's disc playing on when its chunk is loaded again; a Power Meter at the loaded
 * world's rim asking nothing of the chunk across it; a slow pumpkin's time sent whole;
 * a block whose class this side cannot read only rolled every time by the Large Quarry; a named banner woven with its
 * name; what came back to a full Long Hopper intake handed over with the rest.
 */
final class NightTests {
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private NightTests() {}

    static void register() {
        test("night_a_piece_is_held_while_its_data_bank_is_short_of_power", 80, NightTests::pieceHeld);
        test("night_a_banner_is_held_while_its_data_bank_is_short_of_power", 120, NightTests::bannerHeld);
        test("night_a_banks_disc_plays_on_when_its_chunk_is_loaded_again", 60, NightTests::discPlaysOn);
        test("night_a_power_meter_at_the_rim_loads_no_chunk", NightTests::rim);
        test("night_a_slow_pumpkins_time_reaches_its_players_whole", NightTests::slowPumpkin);
        test("night_every_setting_stands_once_on_the_settings_screen", NightTests::settings);
        test("night_the_settings_screen_shows_what_goes_with_a_part", NightTests::goesWith);
        test("night_every_screen_is_whole_in_the_smallest_window", NightTests::small);
        test("night_a_pack_keeps_a_block_from_the_digging_machines", NightTests::notDug);
        test("night_a_block_whose_class_cannot_be_read_is_only_not_plain", NightTests::unreadable);
        test("night_a_named_banner_keeps_its_name_in_the_powered_loom", 120, NightTests::namedBanner);
        test("night_a_wrench_hands_over_what_came_back_to_a_full_intake", 320, NightTests::cameBack);
    }

    private static <T> T machine(GameTestHelper helper, Block block, Class<T> kind) {
        helper.setBlock(AT, block.defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        return kind.cast(helper.getLevel().getBlockEntity(helper.absolutePos(AT)));
    }

    private static MobDataBankBlockEntity bank(GameTestHelper helper) {
        helper.setBlock(AT.east(), TecBlocks.MOB_DATA_BANK.get().defaultBlockState());
        return helper.getBlockEntity(AT.east(), MobDataBankBlockEntity.class);
    }

    /**
     * Set to its bank's template, its power cut while a piece is in work: it waits for the bank, the piece kept as far as
     * it was, and goes on from there with power again. Zeroed at every period the bank missed, a supply under the bank's
     * draw (100 FE a tick) never finished one.
     */
    static void pieceHeld(GameTestHelper helper) {
        PoweredSmithingTableBlockEntity table = machine(helper, TecBlocks.POWERED_SMITHING_TABLE.get(), PoweredSmithingTableBlockEntity.class);
        MobDataBankBlockEntity bank = bank(helper);
        bank.collectForTest(Collected.Kind.TEMPLATES, Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
        table.choose(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
        boolean[] fed = {true};
        int[] held = {0};
        helper.onEachTick(() -> table.energy().set(fed[0] ? (int) table.energy().getCapacityAsLong() : 0));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, bank.powered(), "the bank has the table's power"))
                .thenExecute(() -> {
                    table.setItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.IRON_HELMET));
                    table.setItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.GOLD_INGOT));
                })
                .thenWaitUntil(() -> check(helper, table.guiProgress() >= 5, "a piece in work: " + table.guiProgress()))
                .thenExecute(() -> fed[0] = false)
                .thenWaitUntil(() -> check(helper, !bank.powered() && table.machineStatus() == TecStatus.NO_BANK, "the bank short of power: it waits"))
                .thenExecute(() -> held[0] = table.guiProgress())
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, held[0] >= 5 && table.guiProgress() == held[0], "its piece held where it was: " + held[0] + " then " + table.guiProgress());
                    table.choose(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE);
                })
                .thenIdle(2)
                .thenExecute(() -> check(helper, table.guiProgress() == 0, "set to one the bank has not: that piece is begun anew"))
                .thenSucceed();
    }

    /** The same of a banner whose pattern only its bank has. */
    static void bannerHeld(GameTestHelper helper) {
        PoweredLoomBlockEntity loom = machine(helper, TecBlocks.POWERED_LOOM.get(), PoweredLoomBlockEntity.class);
        MobDataBankBlockEntity bank = bank(helper);
        bank.collectForTest(Collected.Kind.PATTERNS, Items.CREEPER_BANNER_PATTERN);
        loom.setDesign(BannerDesign.EMPTY.added(new BannerDesign.Layer(Identifier.withDefaultNamespace("creeper"), DyeColor.RED)));
        boolean[] fed = {true};
        int[] held = {0};
        helper.onEachTick(() -> loom.energy().set(fed[0] ? (int) loom.energy().getCapacityAsLong() : 0));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, bank.powered(), "the bank has the loom's power"))
                .thenExecute(() -> {
                    loom.setItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE)));
                    loom.setItem(PoweredLoomBlockEntity.FIRST_DYE, new ItemStack(Items.DYE.pick(DyeColor.RED)));
                })
                .thenWaitUntil(() -> check(helper, loom.guiProgress() >= 3, "a banner in work: " + loom.guiProgress()))
                .thenExecute(() -> fed[0] = false)
                .thenWaitUntil(() -> check(helper, !bank.powered() && loom.machineStatus() == TecStatus.NO_BANNER_PATTERN, "the bank short of power: it waits"))
                .thenExecute(() -> held[0] = loom.guiProgress())
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, held[0] >= 3 && loom.guiProgress() == held[0], "its banner held where it was: " + held[0] + " then " + loom.guiProgress());
                    helper.setBlock(AT.east(), net.minecraft.world.level.block.Blocks.AIR);
                })
                .thenIdle(2)
                .thenExecute(() -> check(helper, loom.guiProgress() == 0, "the bank gone: begun anew"))
                .thenSucceed();
    }

    /**
     * A disc of its bank's playing, both unloaded and loaded again: it plays on. The bank read as without power till its
     * first period, so the deck found its track gone and stopped for good.
     */
    static void discPlaysOn(GameTestHelper helper) {
        TapeDeckBlockEntity deck = machine(helper, TecBlocks.TAPE_DECK.get(), TapeDeckBlockEntity.class);
        MobDataBankBlockEntity bank = bank(helper);
        bank.collectForTest(Collected.Kind.DISCS, Items.MUSIC_DISC_13);
        TapeDeckBlockEntity[] now = {deck};
        helper.onEachTick(() -> now[0].energy().set((int) now[0].energy().getCapacityAsLong()));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, bank.powered() && deck.play(helper.getLevel(), Items.MUSIC_DISC_13), "a disc of the bank's plays"))
                .thenIdle(MobDataBankBlockEntity.PERIOD / 2)
                .thenExecute(() -> {
                    MobDataBankBlockEntity loaded = SaveTests.reload(helper, AT.east(), MobDataBankBlockEntity.class);
                    now[0] = SaveTests.reload(helper, AT, TapeDeckBlockEntity.class);
                    check(helper, loaded.powered() && now[0].playing() && now[0].tracks().contains(Items.MUSIC_DISC_13),
                            "loaded with the power it had, the disc in the list: " + now[0].tracks());
                })
                .thenIdle(MobDataBankBlockEntity.PERIOD + 5)
                .thenExecute(() -> check(helper, now[0].playing() && now[0].track() == Items.MUSIC_DISC_13, "it plays on: " + now[0].track()))
                .thenSucceed();
    }

    /** A lone chunk far off: in its middle a meter's neighbours are all loaded; at its edge one is not, and asking loads none. */
    static void rim(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos far = helper.absolutePos(AT).offset(4_096, 0, 4_096);
        BlockPos middle = new BlockPos((far.getX() & ~15) + 8, far.getY(), (far.getZ() & ~15) + 8);
        BlockPos edge = middle.offset(7, 0, 0);
        level.getChunk(middle);
        check(helper, MachineIO.loadedChunk(level, middle) != null && MachineIO.loadedChunk(level, edge.east()) == null, "a lone chunk loaded, the next not");
        check(helper, PowerMeterBlockEntity.surrounded(level, middle), "in its middle every neighbour is loaded");
        check(helper, !PowerMeterBlockEntity.surrounded(level, edge), "at its edge one is not: nothing is passed on there");
        check(helper, MachineIO.loadedChunk(level, edge.east()) == null, "and asking has loaded no chunk");
        helper.succeed();
    }

    /** A pumpkin's ticks fit the byte a block event carries, and come back as they were up to 200, within a step of four past it. */
    static void slowPumpkin(GameTestHelper helper) {
        for (int ticks = 1; ticks <= 420; ticks++) {
            int sent = PumpkinCarverBlockEntity.toByte(ticks);
            int told = PumpkinCarverBlockEntity.fromByte(sent);
            check(helper, sent > 0 && sent < 256 && told >= ticks && told - ticks < (ticks <= 200 ? 1 : 4), ticks + " ticks sent as " + sent + ", told as " + told);
        }
        helper.succeed();
    }

    /** Names a class its loader has not got in one of its methods, as another mod's block may name a client's. */
    static class Names {
        Gone never(Gone gone) {
            return gone;
        }
    }

    static class Gone {}

    /**
     * A class with a method naming one that is not there (a client's, on a dedicated server): asked whether it rolls its
     * table, the game throws a LinkageError and not a plain answer; the Large Quarry takes it for one to roll every time.
     */
    static void unreadable(GameTestHelper helper) {
        ClassLoader lacking = new ClassLoader(NightTests.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.equals(Gone.class.getName())) {
                    throw new ClassNotFoundException(name);
                }
                if (name.equals(Names.class.getName())) {
                    Class<?> known = this.findLoadedClass(name);
                    if (known != null) {
                        return known;
                    }
                    try (java.io.InputStream in = NightTests.class.getResourceAsStream("NightTests$Names.class")) {
                        byte[] code = in.readAllBytes();
                        return this.defineClass(name, code, 0, code.length);
                    } catch (java.io.IOException | NullPointerException e) {
                        throw new ClassNotFoundException(name, e);
                    }
                }
                return super.loadClass(name, resolve);
            }
        };
        Class<?> names;
        try {
            names = lacking.loadClass(Names.class.getName());
        } catch (ClassNotFoundException e) {
            throw helper.assertionException("the class could not be read again: " + e);
        }
        boolean threw = false;
        try {
            PlainDrops.rollsItsTable(names);
        } catch (LinkageError e) {
            threw = true;
        }
        check(helper, threw, "asked bare, the class's missing one is thrown");
        check(helper, !PlainDrops.understood(() -> PlainDrops.rollsItsTable(names)), "asked as the quarry asks, it is only not plain");
        check(helper, PlainDrops.understood(() -> PlainDrops.rollsItsTable(Block.class)), "a plain block still is");
        helper.succeed();
    }

    /** A plain banner named at an anvil comes out woven with its name on, as from vanilla's loom. */
    static void namedBanner(GameTestHelper helper) {
        helper.setBlock(AT.below(), net.minecraft.world.level.block.Blocks.CHEST);
        PoweredLoomBlockEntity loom = machine(helper, TecBlocks.POWERED_LOOM.get(), PoweredLoomBlockEntity.class);
        loom.energy().set((int) loom.energy().getCapacityAsLong());
        loom.setDesign(BannerDesign.EMPTY.added(new BannerDesign.Layer(Identifier.withDefaultNamespace("stripe_bottom"), DyeColor.RED)));
        ItemStack named = new ItemStack(Items.BANNER.pick(DyeColor.WHITE));
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Harbour"));
        loom.setItem(PoweredLoomBlockEntity.BANNER, named);
        loom.setItem(PoweredLoomBlockEntity.FIRST_DYE, new ItemStack(Items.DYE.pick(DyeColor.RED)));
        helper.succeedWhen(() -> {
            ItemStack made = helper.getBlockEntity(AT.below(), net.minecraft.world.level.block.entity.ChestBlockEntity.class).getItem(0);
            check(helper, made.is(Items.BANNER.pick(DyeColor.WHITE)) && made.getHoverName().getString().equals("Harbour"), "woven with its name: " + made);
            check(helper, made.getOrDefault(DataComponents.BANNER_PATTERNS, net.minecraft.world.level.block.entity.BannerPatternLayers.EMPTY).layers().size() == 1,
                    "and its layer");
        });
    }

    /**
     * An intake full, two emeralds come back along its line held besides, made an outlet by the Wrench: the player has them
     * with the rest, none at the block.
     */
    static void cameBack(GameTestHelper helper) {
        HopperTests.line(helper, 1, 5);
        BlockPos at = new BlockPos(1, 2, 1);
        dev.nooktech.hopper.LongHopperIntakeBlockEntity intake = helper.getBlockEntity(at, dev.nooktech.hopper.LongHopperIntakeBlockEntity.class);
        intake.setItem(0, new ItemStack(Items.EMERALD, 3));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, intake.inTransit() == 2, "two emeralds on their way: " + intake.inTransit()))
                .thenExecute(() -> {
                    for (int i = 0; i < dev.nooktech.hopper.LongHopperIntakeBlockEntity.BUFFER; i++) {
                        intake.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
                    }
                    helper.destroyBlock(new BlockPos(5, 2, 1));
                })
                .thenWaitUntil(() -> check(helper, intake.givenBackCount() == 2, "come back, held with no room: " + intake.givenBackCount()))
                .thenExecute(() -> {
                    int emeralds = 0;
                    for (ItemStack stack : intake.takeEverything()) {
                        emeralds += stack.is(Items.EMERALD) ? stack.getCount() : 0;
                    }
                    check(helper, emeralds == 2 && intake.givenBackCount() == 0, "handed over with the rest: " + emeralds);
                })
                .thenSucceed();
    }

    /**
     * A block a pack has put in nooktech:not_dug: the Block Breaker says it cannot break it, as of bedrock, and the machines
     * leave it; out of the tag again, it is broken as before. (The tag is bound as a pack's loading binds it: by a method
     * the game keeps to itself.)
     */
    static void notDug(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        Block kept = net.minecraft.world.level.block.Blocks.CHISELED_TUFF_BRICKS;
        helper.setBlock(AT, kept);
        var state = kept.defaultBlockState();
        check(helper, dev.nooktech.automation.BlockBreakerBlockEntity.breakable(level, at, state) && !dev.nooktech.quarry.NotDug.leaves(state),
                "the tag empty as it comes, it is broken");
        var holder = kept.builtInRegistryHolder();
        java.util.List<net.minecraft.tags.TagKey<Block>> before = holder.tags().toList();
        java.util.List<net.minecraft.tags.TagKey<Block>> with = new java.util.ArrayList<>(before);
        with.add(dev.nooktech.quarry.NotDug.TAG);
        try {
            var bind = net.minecraft.core.Holder.Reference.class.getDeclaredMethod("bindTags", java.util.Collection.class);
            bind.setAccessible(true);
            bind.invoke(holder, with);
            try {
                check(helper, dev.nooktech.quarry.NotDug.leaves(state) && !dev.nooktech.automation.BlockBreakerBlockEntity.breakable(level, at, state),
                        "in the tag, it is left as bedrock is");
            } finally {
                bind.invoke(holder, before);
            }
        } catch (ReflectiveOperationException e) {
            throw helper.assertionException("the tag could not be bound: " + e);
        }
        check(helper, dev.nooktech.automation.BlockBreakerBlockEntity.breakable(level, at, state), "and broken again out of it");
        helper.succeed();
    }

    /** Every value of the three files is in one group and once, each number's steps hold its default and stay in its range. */
    static void settings(GameTestHelper helper) {
        java.util.List<Object> shown = new java.util.ArrayList<>();
        var words = net.minecraft.locale.Language.getInstance();
        for (SettingsModel.Group group : TecSettings.groups()) {
            check(helper, words.has("nooktech.settings.group." + group.id()) && words.has("nooktech.settings.group." + group.id() + ".desc"), group.id() + " has its words");
            for (SettingsModel.Opt opt : group.opts()) {
                check(helper, !shown.contains(opt.value()), opt.key() + " stands once");
                shown.add(opt.value());
                check(helper, words.has(opt.key()) && words.has(opt.key() + ".tooltip"), opt.key() + " has its name and what it does");
                if (opt.value().getDefault() instanceof Number least) {
                    java.util.List<Double> steps = SettingsModel.steps(opt);
                    check(helper, steps.contains(least.doubleValue()) && steps.stream().allMatch(step -> opt.value().getSpec().test((int) Math.round(step))),
                            opt.key() + "'s steps: " + steps);
                }
            }
        }
        int kept = 0;
        for (var spec : java.util.List.of(TecStartupConfig.SPEC, dev.nooktech.TecServerConfig.SPEC, dev.nooktech.TecClientConfig.SPEC)) {
            kept += values(spec.getValues());
        }
        check(helper, kept == shown.size(), "every setting of the files is on the screen: " + shown.size() + " of " + kept);
        helper.succeed();
    }

    private static int values(com.electronwill.nightconfig.core.UnmodifiableConfig config) {
        int count = 0;
        for (Object value : config.valueMap().values()) {
            count += value instanceof com.electronwill.nightconfig.core.UnmodifiableConfig under ? values(under) : 1;
        }
        return count;
    }

    /** Every screen is whole in the game's own window (854 x 480, 240 high at scale 2), a bank machine's with its tabs. */
    static void small(GameTestHelper helper) {
        try {
            for (var field : dev.nooktech.machine.TecLayout.class.getFields()) {
                if (field.getType() == dev.nooktech.machine.TecLayout.class) {
                    var layout = (dev.nooktech.machine.TecLayout) field.get(null);
                    boolean tabs = layout == dev.nooktech.machine.TecLayout.POWERED_LOOM || layout == dev.nooktech.machine.TecLayout.POWERED_SMITHING_TABLE
                            || layout == dev.nooktech.machine.TecLayout.TAPE_DECK || layout == dev.nooktech.machine.TecLayout.ENCHANTER;
                    int height = layout.height() + (tabs ? 14 : 0);
                    check(helper, height <= dev.nooktech.machine.TecLayout.LEAST_WINDOW, layout.name() + " is " + height + " high");
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        check(helper, dev.nooktech.transport.TransporterMenu.INVENTORY_Y + 82 <= 240, "the transporter's screen");
        check(helper, dev.nooktech.monitor.MonitorMenu.INVENTORY_Y + 82 <= 240, "the monitor's screen");
        check(helper, dev.nooktech.storage.StockSensorMenu.INVENTORY_Y + 82 <= 240, "the stock sensor's screen");
        check(helper, dev.nooktech.storage.StorageMenu.HEIGHT <= 240, "the terminal's screen: " + dev.nooktech.storage.StorageMenu.HEIGHT);
        check(helper, dev.nooktech.conveyor.SplitterTunnelMenu.HEIGHT <= 240, "the splitter tunnel's screen");
        for (var tier : dev.nookworks.sorter.SorterTier.values()) {
            check(helper, dev.nooktech.conveyor.SortingTunnelMenu.height(tier) <= 240, "the sorting tunnel's screen, " + tier);
        }
        helper.succeed();
    }

    /** With the steelworks off, the Centrifuge, built of Hardened Steel, goes too; with the Tape Deck's part off, nothing else does. */
    static void goesWith(GameTestHelper helper) {
        var lost = TecSettings.goesWith(TecParts.STEELWORKS, part -> true);
        check(helper, lost.contains(TecBlocks.CENTRIFUGE.get().asItem()) && !lost.contains(TecParts.items(TecParts.STEELWORKS).getFirst()),
                "with the steelworks: " + lost);
        check(helper, TecSettings.goesWith(TecParts.WORKSTATIONS, part -> true).isEmpty(), "with the workstations, nothing more");
        check(helper, !TecSettings.goesWith(TecParts.STEELWORKS, part -> !part.equals(TecParts.CENTRIFUGE)).contains(TecBlocks.CENTRIFUGE.get().asItem()),
                "what is off already is not lost again");
        helper.succeed();
    }
}

package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.afterTest;
import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.centrifuge.CentrifugeBlockEntity;
import dev.nooktech.centrifuge.Spin;
import dev.nooktech.chunk.NaturalBlocks;
import dev.nooktech.client.storage.StorageList;
import dev.nooktech.compat.recipes.TecPages;
import dev.nooktech.machine.Renewables;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nookworks.feature.Permission;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The fixes of the self-check of 2026-11-28 (the user: 「すべておすすめで直していいです」) not tested where their feature's
 * tests are: the Storage Terminal's tooltip search asked as a search, a chunk's own chest keeping its mark through a
 * claim's question, the Centrifuge's hint showing only what its slot takes, the Compressor's gated pressings gone with
 * machine upgrades off, and a switched-off part's liquids hidden from JEI. A refused map click put back as the server
 * holds it is tested with the Chunk Loader's and the Quarry's own.
 */
final class SelfCheckTests {
    /** Whether a tooltip asked now is recorded ({@link #asked}); the server thread only. */
    private static boolean watching;
    /** For each tooltip asked while {@link #watching}: whether it was asked with no player. */
    private static final List<Boolean> asked = new ArrayList<>();

    private SelfCheckTests() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> {
            if (watching) {
                asked.add(event.getEntity() == null);
            }
        });
        test("selfcheck_terminal_search_reads_tooltips_as_a_search", 20, SelfCheckTests::terminalSearch);
        test("selfcheck_a_chunks_own_chest_keeps_its_mark_through_a_claims_question", 20, SelfCheckTests::naturalMark);
        test("selfcheck_centrifuge_hint_shows_only_what_its_slot_takes", 20, SelfCheckTests::centrifugeHint);
        test("selfcheck_compressor_has_no_gated_pressing_without_machine_upgrades", 20, SelfCheckTests::ungeared);
        if (TecGameTests.jei()) {
            test("selfcheck_jei_hides_a_switched_off_parts_liquids", 20, SelfCheckTests::offLiquids);
        }
        test("selfcheck_tab_opens_with_a_thing_of_no_part", 20, SelfCheckTests::rootOfNoPart);
        test("selfcheck_wrench_recovers_the_desulfurizer_tank_and_chassis", 20, SelfCheckTests::wrenchRecovers);
        test("selfcheck_coke_oven_page_promises_no_tar_it_burns_off", 20, SelfCheckTests::cokeOvenPage);
    }

    /**
     * The terminal's {@code $word} search asks an item's tooltip with no player, as the creative search and JEI do: so its
     * hints come in their own words, never the "Shift" line a shown tooltip carries while Shift is up (it asked for the
     * player, and {@code $shift} found every hinted item).
     */
    static void terminalSearch(GameTestHelper helper) {
        asked.clear();
        watching = true;
        try {
            StorageList.searchTooltip(new ItemStack(TecItems.COKE_OVEN.get()), helper.getLevel());
        } finally {
            watching = false;
        }
        check(helper, !asked.isEmpty() && asked.stream().allMatch(none -> none), "asked as a search, with no player: " + asked);
        helper.succeed();
    }

    /**
     * A chest marked as made with its chunk keeps its mark while Nookworks' Permission asks whether it may be drawn from or
     * broken - the terminal's look round, the Stock Sensor, the Block Breaker and the Quarry ask, posting a break event as
     * a question - and lets it go only when a player breaks it (a break event not asked).
     */
    static void naturalMark(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Blocks.CHEST);
        ServerLevel level = helper.getLevel();
        BlockPos chest = helper.absolutePos(at);
        LevelChunk chunk = level.getChunkAt(chest);
        NaturalBlocks.mark(chunk, chest);
        afterTest(helper, () -> NaturalBlocks.unmark(level, chest));
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Permission.mayTake(level, chest, player);
        Permission.mayBreak(level, chest, player);
        check(helper, NaturalBlocks.isNatural(chunk, chest, level.getBlockState(chest), level.getBlockEntity(chest)),
                "asked whether it may be drawn from and broken, it is still the chunk's own");
        NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, chest, level.getBlockState(chest), player));
        check(helper, !NaturalBlocks.isNatural(chunk, chest, level.getBlockState(chest), level.getBlockEntity(chest)),
                "broken by a player, its mark goes");
        helper.succeed();
    }

    /**
     * What the Centrifuge's empty slot shows in turn (Spin#shown, as its hint and JEI show it) is what the slot takes:
     * with every part on, and with the steelworks off, whose Scrap it then refuses (its hint went over every spin, the
     * refused shown faded).
     */
    static void centrifugeHint(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        sameAsSlot(wrong, "all on");
        TecStartupConfig.followServer(Map.of(TecParts.STEELWORKS, false));
        try {
            check(helper, !Spin.shown().contains(Spin.SCRAP), "with the steelworks off, no Scrap shown");
            sameAsSlot(wrong, "steelworks off");
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, wrong.isEmpty(), "what it shows is what it takes: " + wrong);
        helper.succeed();
    }

    private static void sameAsSlot(List<String> wrong, String when) {
        for (Spin spin : Spin.values()) {
            boolean takes = CentrifugeBlockEntity.takes(CentrifugeBlockEntity.INPUT, new ItemStack(spin.input()));
            if (takes != Spin.shown().contains(spin)) {
                wrong.add(when + ": " + spin + (takes ? " taken, not shown" : " shown, not taken"));
            }
        }
    }

    /**
     * With machine upgrades off the Compressor has no gear slot, so Graphite's diamond and Hardened Steel's Forged Rotor -
     * pressings that ask for a gear - are not its pressings at all: not in what it takes (Compressing#compressible, as
     * the mixin adds them), not asking for a gear on its screen, not in JEI. Back on, they are.
     */
    static void ungeared(GameTestHelper helper) {
        ItemStack graphite = new ItemStack(TecItems.GRAPHITE.get());
        check(helper, Renewables.pressed().containsKey(TecItems.GRAPHITE.get()) && Renewables.gated(graphite),
                "with upgrades on, sixteen Graphite press into a diamond under a velarium gear");
        TecStartupConfig.followServer(Map.of(TecParts.MACHINE_UPGRADES, false));
        try {
            check(helper, !Renewables.pressed().containsKey(TecItems.GRAPHITE.get()) && !Renewables.pressed().containsKey(TecItems.HARDENED_STEEL.get()),
                    "with them off, neither Graphite nor Hardened Steel is pressed");
            check(helper, Renewables.gate(graphite) == Renewables.Gate.NONE && !Renewables.gated(graphite), "nor asks for a gear");
            check(helper, Renewables.pressed().containsKey(TecItems.IRON_DUST.get()), "the ungated pressings stay");
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, Renewables.pressed().containsKey(TecItems.GRAPHITE.get()), "and back on, Graphite again");
        helper.succeed();
    }

    /** JEI hides a switched-off part's liquids as its items: none with every part on; with the steelworks off its three. */
    static void offLiquids(GameTestHelper helper) {
        check(helper, TecPages.hiddenLiquids().isEmpty(), "every part on, no liquid hidden: " + TecPages.hiddenLiquids());
        TecStartupConfig.followServer(Map.of(TecParts.STEELWORKS, false));
        try {
            List<FluidStack> off = TecPages.hiddenLiquids();
            check(helper, off.size() == 3 && off.stream().anyMatch(stack -> stack.is(TecFluids.COAL_TAR.get()))
                    && off.stream().anyMatch(stack -> stack.is(TecFluids.CREOSOTE_OIL.get()))
                    && off.stream().anyMatch(stack -> stack.is(TecFluids.BENZENE.get())), "the steelworks off, its tar, creosote and benzene hidden: " + off);
        } finally {
            TecStartupConfig.followServer(null);
        }
        helper.succeed();
    }

    /**
     * The add-on's tab opens (its root) for a player holding only a thing of no part - a Signal Display, had with every
     * part switched off - as for one of any part's (the root counted the parts' things alone).
     */
    static void rootOfNoPart(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        net.minecraft.advancements.AdvancementHolder root = helper.getLevel().getServer().getAdvancements().get(dev.nooktech.NookTech.id("root"));
        check(helper, root != null && !player.getAdvancements().getOrStartProgress(root).isDone(), "a new player has not the tab");
        player.getInventory().add(new ItemStack(TecItems.SIGNAL_DISPLAY.get()));
        player.inventoryMenu.broadcastChanges();
        check(helper, player.getAdvancements().getOrStartProgress(root).isDone(), "holding a Signal Display alone, the tab opens");
        helper.succeed();
    }

    /**
     * Nookworks' Wrench, in its Recover mode, takes up the Desulfurizer, the Large Experience Tank, the Reinforced
     * Machine Chassis, the Lava Pipe and the Lava Tank, as their kin (the Converter, Nookworks' tanks, pipes and Machine
     * Chassis): they are in its tag.
     */
    static void wrenchRecovers(GameTestHelper helper) {
        List<String> left = new ArrayList<>();
        for (var block : List.of(dev.nooktech.registry.TecBlocks.DESULFURIZER, dev.nooktech.registry.TecBlocks.LARGE_EXPERIENCE_TANK,
                dev.nooktech.registry.TecBlocks.REINFORCED_MACHINE_CHASSIS, dev.nooktech.registry.TecBlocks.LAVA_PIPE,
                dev.nooktech.registry.TecBlocks.LAVA_TANK)) {
            if (!block.get().defaultBlockState().is(dev.nookworks.feature.WrenchRecovery.PICKUP)) {
                left.add(block.getId().toString());
            }
        }
        check(helper, left.isEmpty(), "each in #nookworks:wrench_pickup: " + left);
        helper.succeed();
    }

    /**
     * The Coke Oven's JEI page promises its tar only where it keeps it (CokeOvenBlockEntity#keepsTar): with the coal tar
     * part off, the page that says its tar is burnt off, written in every language as each page is.
     */
    static void cokeOvenPage(GameTestHelper helper) {
        check(helper, pageOf(TecItems.COKE_OVEN.get().asItem()).equals("coke_oven"), "with its tar kept, the page of its tar");
        TecStartupConfig.followServer(Map.of(TecParts.COAL_TAR, false));
        try {
            check(helper, pageOf(TecItems.COKE_OVEN.get().asItem()).equals("coke_oven_flared")
                    && dev.nooktech.compat.recipes.TecInfoPages.keys().contains("coke_oven_flared"), "the coal tar part off, the page of none");
        } finally {
            TecStartupConfig.followServer(null);
        }
        helper.succeed();
    }

    private static String pageOf(net.minecraft.world.item.Item item) {
        List<String> keys = new ArrayList<>();
        dev.nooktech.compat.recipes.TecInfoPages.each((shown, key) -> {
            if (shown == item) {
                keys.add(key);
            }
        });
        return String.join(",", keys);
    }

    /**
     * The values a server menu last sent its client, by data slot (AbstractContainerMenu's own record): a test spoils one
     * to see a refused click send them all again.
     */
    static IntList remoteData(AbstractContainerMenu menu) {
        try {
            java.lang.reflect.Field field = AbstractContainerMenu.class.getDeclaredField("remoteDataSlots");
            field.setAccessible(true);
            return (IntList) field.get(menu);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}

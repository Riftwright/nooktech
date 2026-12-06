package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.databank.Collected;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.deck.TapeDeckBlockEntity;
import dev.nooktech.deck.TapeDeckMenu;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.monitor.AudioCableBlock;
import dev.nooktech.monitor.VisualizerSources;
import dev.nooktech.registry.TecBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * The Tape Deck: its one disc played and stopped, power taken while it plays; beside a Data Bank its list the bank's
 * discs too, any played with none in hand; what follows a track as its mode says; a redstone signal picking a track by
 * its strength; a comparator reading the song; the Monitor's visualizer taking it for a source; its screen's keys.
 */
final class TapeDeckTests {
    static void register() {
        test("tape_deck_plays_its_disc_and_stops", 40, TapeDeckTests::plays);
        test("tape_deck_plays_the_banks_discs_with_none_in_hand", 60, TapeDeckTests::banked);
        test("tape_deck_goes_on_as_its_mode_says", TapeDeckTests::modes);
        test("tape_deck_shuffle_next_is_random_and_back_goes_to_the_one_heard", TapeDeckTests::shuffleKeys);
        test("tape_deck_takes_its_track_from_a_redstone_signals_strength", 40, TapeDeckTests::redstone);
        test("tape_deck_is_a_source_for_the_visualizer", TapeDeckTests::source);
        test("tape_deck_screen_keys_play_stop_and_step", 40, TapeDeckTests::screen);
        test("data_bank_serves_no_strangers_machine_across_a_claim", TapeDeckTests::strangers);
        test("data_bank_without_power_shows_no_collecting_slot", TapeDeckTests::dark);
        test("data_bank_takes_only_what_it_can_use_and_its_users_can_pay_for_it", TapeDeckTests::usable);
    }

    private static TapeDeckBlockEntity deck(GameTestHelper helper, BlockPos pos, boolean powered) {
        helper.setBlock(pos, TecBlocks.TAPE_DECK.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        TapeDeckBlockEntity deck = helper.getBlockEntity(pos, TapeDeckBlockEntity.class);
        if (powered) {
            deck.energy().set((int) deck.energy().getCapacityAsLong());
        }
        return deck;
    }

    /** Its disc plays from its slot, staying in it; power goes while it plays; stopped, none; with no power it does not start. */
    static void plays(GameTestHelper helper) {
        TapeDeckBlockEntity deck = deck(helper, new BlockPos(2, 2, 2), true);
        TapeDeckBlockEntity dark = deck(helper, new BlockPos(4, 2, 2), false);
        dark.setItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_13));
        check(helper, deck.tracks().isEmpty() && !deck.play(helper.getLevel(), Items.MUSIC_DISC_13), "with no disc, nothing to play");
        check(helper, deck.canPlaceItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_CAT)) && !deck.canPlaceItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.DIRT))
                && deck.getSlotsForFace(Direction.UP).length == 0, "its slot takes a disc, by hand alone");
        deck.setItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_CAT));
        check(helper, deck.tracks().equals(List.of(Items.MUSIC_DISC_CAT)) && !deck.play(helper.getLevel(), Items.MUSIC_DISC_13), "a disc not in its list is not played");
        check(helper, deck.play(helper.getLevel(), Items.MUSIC_DISC_CAT) && deck.playing() && deck.track() == Items.MUSIC_DISC_CAT, "its disc plays");
        check(helper, SoundEvents.MUSIC_DISC_CAT.value().location().toString().equals(deck.playingSong()), "the song of that disc: " + deck.playingSong());
        check(helper, deck.comparatorSignal() == TapeDeckBlockEntity.song(Items.MUSIC_DISC_CAT).value().comparatorOutput() && deck.comparatorSignal() > 0,
                "a comparator reads it as off a jukebox: " + deck.comparatorSignal());
        check(helper, !dark.play(helper.getLevel(), Items.MUSIC_DISC_13) && !dark.playing(), "with no power it does not start");
        long before = deck.energy().getAmountAsLong();
        helper.runAfterDelay(20, () -> {
            check(helper, deck.playing() && deck.machineStatus() == TecStatus.RUNNING && deck.getItem(TapeDeckBlockEntity.DISC).is(Items.MUSIC_DISC_CAT),
                    "it goes on playing, its disc kept: " + deck.machineStatus());
            long used = before - deck.energy().getAmountAsLong();
            check(helper, used >= 18 * TapeDeckBlockEntity.cost() && used <= 21 * TapeDeckBlockEntity.cost() && TapeDeckBlockEntity.cost() == 5,
                    "5 FE a tick while it plays: " + used);
            check(helper, deck.elapsed() >= 18 && deck.guiProgressMax() == TapeDeckBlockEntity.song(Items.MUSIC_DISC_CAT).value().lengthInTicks(),
                    "how far the song has run: " + deck.elapsed());
            deck.stop(helper.getLevel());
            check(helper, !deck.playing() && deck.playingSong() == null && deck.comparatorSignal() == 0, "stopped");
            check(helper, dark.machineStatus() == TecStatus.NO_POWER, "the one with no power says so: " + dark.machineStatus());
            helper.succeed();
        });
    }

    /**
     * Beside a Data Bank with power its list is its own disc and then the bank's, each once; a disc of the bank's plays
     * with none in hand, the bank's owner's quest book's tape from the bank (its own disc played is not); the bank gone,
     * that song stops.
     */
    static void banked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        TapeDeckBlockEntity deck = deck(helper, pos, true);
        helper.setBlock(pos.east(), TecBlocks.MOB_DATA_BANK.get().defaultBlockState());
        MobDataBankBlockEntity bank = helper.getBlockEntity(pos.east(), MobDataBankBlockEntity.class);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        bank.setOwner(owner.getUUID());
        bank.collectForTest(Collected.Kind.DISCS, Items.MUSIC_DISC_13);
        bank.collectForTest(Collected.Kind.DISCS, Items.MUSIC_DISC_CAT);
        deck.setItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_CAT));
        helper.onEachTick(() -> deck.energy().set((int) deck.energy().getCapacityAsLong()));
        helper.runAfterDelay(15, () -> {
            check(helper, bank.powered() && bank.uses() == 1, "the bank has the deck's power");
            check(helper, deck.tracks().equals(List.of(Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_13)), "its own disc, then the bank's, each once: " + deck.tracks());
            check(helper, deck.play(helper.getLevel(), Items.MUSIC_DISC_CAT) && !TecGameTests.earned(helper, owner, TecTriggers.TAPE_FROM_BANK),
                    "its own disc played is nothing lent");
            check(helper, deck.play(helper.getLevel(), Items.MUSIC_DISC_13) && deck.track() == Items.MUSIC_DISC_13, "a disc of the bank's plays, none in hand");
            check(helper, TecGameTests.earned(helper, owner, TecTriggers.TAPE_FROM_BANK), "the bank's disc played: its owner's quest");
            helper.setBlock(pos.east(), Blocks.AIR);
        });
        helper.runAfterDelay(25, () -> {
            check(helper, !deck.playing() && deck.tracks().equals(List.of(Items.MUSIC_DISC_CAT)), "the bank gone, its song stops: " + deck.tracks());
            helper.succeed();
        });
    }

    /**
     * A bank and a machine beside it work together only where their owners may take from each other (r2, Gemini C-02):
     * a stranger's deck set against a claimed bank is no user of it - not counted, not served, its screen with no bank -
     * and the bank's own owner's deck is. (A stand-in claim: the bank's cell refused to all but its owner.)
     */
    static void strangers(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        TapeDeckBlockEntity deck = deck(helper, pos, true);
        helper.setBlock(pos.east(), TecBlocks.MOB_DATA_BANK.get().defaultBlockState());
        MobDataBankBlockEntity bank = helper.getBlockEntity(pos.east(), MobDataBankBlockEntity.class);
        java.util.UUID owner = java.util.UUID.randomUUID();
        bank.setOwner(owner);
        deck.setOwner(java.util.UUID.randomUUID());
        bank.collectForTest(Collected.Kind.DISCS, Items.MUSIC_DISC_CAT);
        BlockPos claimed = helper.absolutePos(pos.east());
        java.util.function.Consumer<net.neoforged.neoforge.event.level.block.BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(claimed) && (event.getPlayer() == null || !owner.equals(event.getPlayer().getUUID()))) {
                event.setCanceled(true);
            }
        };
        dev.nookworks.feature.DrawRights.forget(helper.getLevel());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, claim);
        try {
            check(helper, bank.users().isEmpty() && bank.uses() == 0, "a stranger's deck is no user of a claimed bank: " + bank.uses());
            check(helper, deck.bank() == null && MobDataBankBlockEntity.besideUser(helper.getLevel(), helper.absolutePos(pos)) == null,
                    "and has no bank");
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            TapeDeckMenu menu = TapeDeckMenu.server(1, player.getInventory(), deck);
            check(helper, menu.bankState() == 0 && menu.learnt().isEmpty() && menu.collecting().isEmpty(), "its screen shows none of it");
            deck.setOwner(owner);
            check(helper, bank.users().size() == 1 && bank.uses() == 1 && deck.bank() == bank, "the owner's own deck is served");
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(claim);
            dev.nookworks.feature.DrawRights.forget(helper.getLevel());
        }
        // with no claim anyone's machine is served, as before
        deck.setOwner(java.util.UUID.randomUUID());
        check(helper, bank.users().size() == 1, "with no claim a neighbour's machine is served");
        helper.succeed();
    }

    /**
     * A bank without power shows no collecting slot on a machine's page: it reads empty, gives nothing and takes nothing,
     * as the Spawner Controller's page has it (r2, Gemini I-04); with power it takes a disc in again.
     */
    static void dark(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        TapeDeckBlockEntity deck = deck(helper, pos, false);
        helper.setBlock(pos.east(), TecBlocks.MOB_DATA_BANK.get().defaultBlockState());
        MobDataBankBlockEntity bank = helper.getBlockEntity(pos.east(), MobDataBankBlockEntity.class);
        bank.collecting().setItem(Collected.Kind.DISCS.ordinal(), new ItemStack(Items.MUSIC_DISC_13));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TapeDeckMenu menu = TapeDeckMenu.server(1, player.getInventory(), deck);
        var slot = menu.slots.get(menu.collectSlot());
        check(helper, !bank.powered() && menu.bankState() == 1, "a bank beside it, without power");
        check(helper, !slot.isActive() || menu.collecting().isEmpty(), "its collecting slot shows nothing");
        check(helper, menu.collecting().isEmpty() && !slot.mayPlace(new ItemStack(Items.MUSIC_DISC_CAT)) && slot.remove(1).isEmpty(),
                "it reads empty, takes nothing and gives nothing");
        check(helper, bank.collecting().getItem(Collected.Kind.DISCS.ordinal()).is(Items.MUSIC_DISC_13), "what lay in it is the bank's still");
        helper.succeed();
    }

    /**
     * Only what the bank can use by its item alone is taken in: a stick given a disc's song by a command would be used up
     * and play nothing (r2, Gemini M-04). And a machine a bank draws on takes in enough for itself and the bank's whole
     * draw, six uses at the most (I-06).
     */
    static void usable(GameTestHelper helper) {
        ItemStack stick = new ItemStack(Items.STICK);
        stick.set(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE,
                new ItemStack(Items.MUSIC_DISC_CAT).get(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE));
        var recipes = helper.getLevel().recipeAccess();
        check(helper, Collected.Kind.DISCS.accepts(new ItemStack(Items.MUSIC_DISC_CAT), recipes) && !Collected.Kind.DISCS.accepts(stick, recipes),
                "a disc is taken; a stick with a disc's song is not");
        int bankAtMost = 6 * MobDataBankBlockEntity.STANDING_FE;
        check(helper, TapeDeckBlockEntity.MAX_INSERT >= TapeDeckBlockEntity.FE_PER_TICK + bankAtMost, "the deck takes in its own and a bank's whole draw");
        check(helper, dev.nooktech.loom.PoweredLoomBlockEntity.MAX_INSERT >= dev.nooktech.loom.PoweredLoomBlockEntity.FE_PER_TICK * 32 + bankAtMost,
                "the loom at its top gear too");
        check(helper, dev.nooktech.smithing.PoweredSmithingTableBlockEntity.MAX_INSERT
                >= dev.nooktech.smithing.PoweredSmithingTableBlockEntity.FE_PER_TICK * 32 + bankAtMost, "and the smithing table");
        helper.succeed();
    }

    /**
     * Shuffling, the next key picks a track at random, never the one playing (the user, 2026-11-23), and the back key
     * goes to the one heard before; in order, they step through the list.
     */
    static void shuffleKeys(GameTestHelper helper) {
        TapeDeckBlockEntity deck = deck(helper, new BlockPos(2, 2, 2), true);
        helper.setBlock(new BlockPos(3, 2, 2), TecBlocks.MOB_DATA_BANK.get().defaultBlockState());
        MobDataBankBlockEntity bank = helper.getBlockEntity(new BlockPos(3, 2, 2), MobDataBankBlockEntity.class);
        List<net.minecraft.world.item.Item> discs = List.of(Items.MUSIC_DISC_13, Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_BLOCKS,
                Items.MUSIC_DISC_CHIRP, Items.MUSIC_DISC_FAR, Items.MUSIC_DISC_MALL);
        discs.forEach(disc -> bank.collectForTest(Collected.Kind.DISCS, disc));
        helper.onEachTick(() -> deck.energy().set((int) deck.energy().getCapacityAsLong()));
        helper.runAfterDelay(15, () -> {
            var level = helper.getLevel();
            check(helper, deck.play(level, Items.MUSIC_DISC_13), "the first plays");
            check(helper, deck.next(level) == Items.MUSIC_DISC_CAT, "in order, next is the next in the list");
            deck.setMode(TapeDeckBlockEntity.Mode.SHUFFLE);
            java.util.Set<net.minecraft.world.item.Item> picked = new java.util.HashSet<>();
            for (int i = 0; i < 60; i++) {
                net.minecraft.world.item.Item next = deck.next(level);
                check(helper, next != null && next != Items.MUSIC_DISC_13 && discs.contains(next), "shuffling, next is another of the list: " + next);
                picked.add(next);
            }
            check(helper, picked.size() >= 3, "and at random, not the next in order: " + picked);
            net.minecraft.world.item.Item second = deck.next(level);
            deck.play(level, second);
            net.minecraft.world.item.Item third = deck.next(level);
            deck.play(level, third);
            check(helper, deck.previous() == second, "back goes to the one heard before: " + second);
            deck.play(level, second);
            check(helper, deck.previous() == Items.MUSIC_DISC_13, "and on back: " + deck.track());
            helper.succeed();
        });
    }

    /** Its list stepped on and back, round its ends; its mode kept. */
    static void modes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        TapeDeckBlockEntity deck = deck(helper, pos, true);
        deck.setItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_CAT));
        check(helper, deck.mode() == TapeDeckBlockEntity.Mode.ALL && deck.step(1) == Items.MUSIC_DISC_CAT && deck.step(-1) == Items.MUSIC_DISC_CAT,
                "a list of one steps to itself");
        deck.setMode(TapeDeckBlockEntity.Mode.SHUFFLE);
        var registries = helper.getLevel().registryAccess();
        var tag = deck.saveWithoutMetadata(registries);
        deck.setMode(TapeDeckBlockEntity.Mode.ALL);
        deck.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, tag));
        check(helper, deck.mode() == TapeDeckBlockEntity.Mode.SHUFFLE, "its mode kept through a save: " + deck.mode());
        check(helper, TapeDeckBlockEntity.Mode.byId(1) == TapeDeckBlockEntity.Mode.ONE && TapeDeckBlockEntity.Mode.byId(9) == TapeDeckBlockEntity.Mode.ALL,
                "modes by their numbers");
        helper.succeed();
    }

    /**
     * A redstone signal that comes on picks the track of its strength, where its redstone setting lets it work with a
     * signal: a block of redstone, strength fifteen, the fifteenth of a list the bank fills; with a list shorter than the
     * strength, nothing. On the setting every machine starts with - it works without a signal - a signal stops it, as
     * it stops any machine.
     */
    static void redstone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        TapeDeckBlockEntity deck = deck(helper, pos, true);
        TapeDeckBlockEntity lone = deck(helper, new BlockPos(5, 2, 2), true);
        lone.setItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_CAT));
        TapeDeckBlockEntity usual = deck(helper, new BlockPos(5, 2, 5), true);
        usual.setItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_CAT));
        deck.setRedstoneMode(dev.nookworks.machine.RedstoneMode.ALWAYS);
        lone.setRedstoneMode(dev.nookworks.machine.RedstoneMode.ALWAYS);
        helper.setBlock(pos.east(), TecBlocks.MOB_DATA_BANK.get().defaultBlockState());
        MobDataBankBlockEntity bank = helper.getBlockEntity(pos.east(), MobDataBankBlockEntity.class);
        List<net.minecraft.world.item.Item> discs = Collected.Kind.DISCS.all(helper.getLevel().recipeAccess());
        for (int i = 0; i < 15; i++) {
            bank.collectForTest(Collected.Kind.DISCS, discs.get(i));
        }
        helper.onEachTick(() -> deck.energy().set((int) deck.energy().getCapacityAsLong()));
        helper.runAfterDelay(15, () -> {
            check(helper, bank.powered() && deck.tracks().size() == 15 && !deck.playing(), "fifteen tracks, none playing: " + deck.tracks().size());
            check(helper, usual.play(helper.getLevel(), Items.MUSIC_DISC_CAT), "the one on the usual setting plays by hand");
            helper.setBlock(pos.above(), Blocks.REDSTONE_BLOCK);
            helper.setBlock(new BlockPos(5, 3, 2), Blocks.REDSTONE_BLOCK);
            helper.setBlock(new BlockPos(5, 3, 5), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(25, () -> {
            check(helper, deck.playing() && deck.track() == discs.get(14), "strength fifteen plays the fifteenth: " + deck.track());
            check(helper, !lone.playing(), "a strength past a list of one picks nothing");
            check(helper, !usual.playing() && usual.machineStatus() == TecStatus.REDSTONE, "on the usual setting a signal stops it: " + usual.machineStatus());
            helper.succeed();
        });
    }

    /** The Audio Cable plugs into it as into a jukebox, and a controller's walk finds it among its jukeboxes. */
    static void source(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        deck(helper, pos, true);
        check(helper, AudioCableBlock.isSource(helper.getBlockState(pos)) && AudioCableBlock.isDeck(helper.getBlockState(pos))
                && !AudioCableBlock.isDeck(Blocks.JUKEBOX.defaultBlockState()), "the visualizer takes it for a source");
        helper.setBlock(pos.west(), TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState());
        VisualizerSources.Found found = VisualizerSources.walk(helper.getLevel(), helper.absolutePos(pos.west()));
        check(helper, found.jukeboxes().contains(helper.absolutePos(pos)) && found.notes().isEmpty(), "found beside a controller, as a jukebox is: " + found);
        helper.succeed();
    }

    /** Its screen's keys: a disc's button plays it, stop stops, on and back step, the mode's turns; what plays is sent. */
    static void screen(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        TapeDeckBlockEntity deck = deck(helper, pos, true);
        deck.setItem(TapeDeckBlockEntity.DISC, new ItemStack(Items.MUSIC_DISC_CAT));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TapeDeckMenu menu = TapeDeckMenu.server(1, player.getInventory(), deck);
        int cat = menu.all().indexOf(Items.MUSIC_DISC_CAT);
        int thirteen = menu.all().indexOf(Items.MUSIC_DISC_13);
        check(helper, cat >= 0 && thirteen >= 0 && menu.all().size() >= 15, "every disc has its place: " + menu.all().size());
        check(helper, !menu.playing() && menu.track() == null && menu.tracks().equals(List.of(Items.MUSIC_DISC_CAT)), "still, its list its one disc");
        menu.clickMenuButton(player, TapeDeckMenu.PLAY_BUTTON + thirteen);
        check(helper, !deck.playing(), "a disc not in its list is not played");
        menu.clickMenuButton(player, TapeDeckMenu.PLAY_BUTTON + cat);
        check(helper, deck.playing() && menu.playing() && menu.track() == Items.MUSIC_DISC_CAT, "its disc's button plays it, and the screen is sent so");
        menu.clickMenuButton(player, TapeDeckMenu.STOP);
        check(helper, !deck.playing(), "stop stops");
        menu.clickMenuButton(player, TapeDeckMenu.NEXT);
        check(helper, deck.playing() && deck.track() == Items.MUSIC_DISC_CAT, "on steps, round a list of one");
        menu.clickMenuButton(player, TapeDeckMenu.MODE);
        check(helper, deck.mode() == TapeDeckBlockEntity.Mode.ONE && menu.mode() == TapeDeckBlockEntity.Mode.ONE, "the mode's key turns it: " + deck.mode());
        menu.clickMenuButton(player, TapeDeckMenu.MODE);
        menu.clickMenuButton(player, TapeDeckMenu.MODE);
        check(helper, deck.mode() == TapeDeckBlockEntity.Mode.ALL, "and round again");
        helper.succeed();
    }
}

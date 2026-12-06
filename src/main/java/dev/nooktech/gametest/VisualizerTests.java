package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.client.monitor.VisualizerDraw;
import dev.nooktech.monitor.AudioCableBlock;
import dev.nooktech.monitor.MonitorControllerBlock;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import dev.nooktech.monitor.MonitorLayout;
import dev.nooktech.monitor.MonitorScreenBlock;
import dev.nooktech.monitor.MonitorSettings;
import dev.nooktech.monitor.MonitorVisualizer;
import dev.nooktech.monitor.VisualizerBands;
import dev.nooktech.monitor.VisualizerSources;
import dev.nooktech.registry.TecBlocks;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

/**
 * The Monitor's Sound page, its visualizer: the Audio Cable joining its own kind, a controller and the blocks that sound;
 * a controller listening to what touches it and what its cable leads to - as far as sixty-four blocks of cable, no
 * further, and to nothing in range that is not joined; the record of the nearest playing jukebox told to clients, with
 * when it began; a joined note block's notes shown, and no other's; the page's settings made sound and kept; the sums
 * that find a tone in its band and a note at its pitch; and every type laid out inside its screen.
 */
final class VisualizerTests {
    private static final Direction FACING = Direction.NORTH;
    private static final BlockPos CONTROLLER = new BlockPos(1, 1, 4);

    static void register() {
        TecGameTests.test("audio_cable_joins_its_own_kind_a_controller_and_what_sounds", VisualizerTests::cable);
        TecGameTests.test("visualizer_listens_to_what_touches_it_and_what_its_cable_leads_to", 60, VisualizerTests::sources);
        TecGameTests.test("audio_cable_carries_sixty_four_blocks_and_no_further", VisualizerTests::reach);
        TecGameTests.test("visualizer_is_told_the_record_of_its_nearest_playing_jukebox", 80, VisualizerTests::record);
        TecGameTests.test("visualizer_shows_a_joined_note_blocks_notes_and_no_others", 60, VisualizerTests::notes);
        TecGameTests.test("visualizer_settings_are_made_sound_and_kept", VisualizerTests::settings);
        TecGameTests.test("visualizer_finds_a_tone_in_its_band_and_a_note_at_its_pitch", VisualizerTests::bands);
        TecGameTests.test("visualizer_types_are_laid_out_inside_the_screen", VisualizerTests::layout);
        TecGameTests.test("visualizer_falling_rows_stand_for_fixed_moments_two_worked_out_a_frame", VisualizerTests::fallRows);
        TecGameTests.test("visualizer_page_with_the_screen_off_says_so_not_that_nothing_is_joined", VisualizerTests::screenOff);
    }

    private static BlockState cableState() {
        return TecBlocks.AUDIO_CABLE.get().defaultBlockState();
    }

    private static AudioCableBlock.Side side(GameTestHelper helper, BlockPos pos, Direction dir) {
        return helper.getBlockState(pos).getValue(AudioCableBlock.SIDES.get(dir));
    }

    /** A 2 x 2 screen over a powered controller showing the visualizer page. */
    private static MonitorControllerBlockEntity visualizer(GameTestHelper helper) {
        for (int across = 0; across < 2; across++) {
            for (int up = 0; up < 2; up++) {
                place(helper, MonitorLayout.panel(CONTROLLER, FACING, across, up),
                        TecBlocks.MONITOR_SCREEN.get().defaultBlockState().setValue(MonitorScreenBlock.FACING, FACING));
            }
        }
        place(helper, CONTROLLER, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, FACING));
        MonitorControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER, MonitorControllerBlockEntity.class);
        controller.energy().set(MonitorControllerBlockEntity.CAPACITY);
        controller.rescanSoon();
        controller.setSettings(MonitorSettings.DEFAULT.withMode(MonitorSettings.VISUALIZER));
        return controller;
    }

    /** Each side drawn as what it meets: a run to a cable and into a controller, a jack on a jukebox and a note block. */
    static void cable(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        place(helper, at, cableState());
        for (Direction dir : Direction.values()) {
            check(helper, side(helper, at, dir) == AudioCableBlock.Side.NONE, "alone, it joins nothing " + dir);
        }
        place(helper, at.east(), Blocks.JUKEBOX.defaultBlockState());
        place(helper, at.above(), Blocks.NOTE_BLOCK.defaultBlockState());
        place(helper, at.west(), cableState());
        place(helper, at.south(), Blocks.CHEST.defaultBlockState());
        place(helper, at.north(), TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, FACING));
        check(helper, side(helper, at, Direction.EAST) == AudioCableBlock.Side.PLUG, "a jack on a jukebox: " + helper.getBlockState(at));
        check(helper, side(helper, at, Direction.UP) == AudioCableBlock.Side.PLUG, "a jack on a note block");
        check(helper, side(helper, at, Direction.WEST) == AudioCableBlock.Side.CABLE && side(helper, at.west(), Direction.EAST) == AudioCableBlock.Side.CABLE,
                "a run to another cable, both ways");
        check(helper, side(helper, at, Direction.SOUTH) == AudioCableBlock.Side.NONE, "a chest is nothing to it");
        check(helper, side(helper, at, Direction.NORTH) == AudioCableBlock.Side.CABLE, "a run into a controller");
        BlockState controller = helper.getBlockState(at.north());
        check(helper, controller.getValue(MonitorControllerBlock.CABLED.get(Direction.SOUTH)) == MonitorControllerBlock.Plug.AUDIO,
                "the controller draws it on into its hub: " + controller);
        // the jukebox taken away: the jack goes with it
        helper.setBlock(at.east(), Blocks.AIR);
        check(helper, side(helper, at, Direction.EAST) == AudioCableBlock.Side.NONE, "the jukebox gone, no jack");
        helper.setBlock(at, Blocks.AIR);
        check(helper, helper.getBlockState(at.north()).getValue(MonitorControllerBlock.CABLED.get(Direction.SOUTH)) == MonitorControllerBlock.Plug.NONE,
                "the cable gone, the controller's socket goes");
        helper.succeed();
    }

    /** What touches the controller and what its cable leads to is joined; what merely stands near is not. */
    static void sources(GameTestHelper helper) {
        MonitorControllerBlockEntity controller = visualizer(helper);
        // a jukebox against the controller; a cable north from it to a note block, a branch east to another
        place(helper, CONTROLLER.west(), Blocks.JUKEBOX.defaultBlockState());
        place(helper, CONTROLLER.north(), cableState());
        place(helper, CONTROLLER.north(2), cableState());
        place(helper, CONTROLLER.north(3), Blocks.NOTE_BLOCK.defaultBlockState());
        place(helper, CONTROLLER.north(2).east(), cableState());
        place(helper, CONTROLLER.north(2).east(2), Blocks.NOTE_BLOCK.defaultBlockState());
        // near, and joined by nothing
        place(helper, new BlockPos(5, 1, 0), Blocks.NOTE_BLOCK.defaultBlockState());
        place(helper, new BlockPos(5, 1, 5), Blocks.JUKEBOX.defaultBlockState());
        helper.runAfterDelay(5, () -> {
            check(helper, controller.isOn(), "the screen is on");
            check(helper, controller.jukeboxCount() == 1 && controller.noteCount() == 2,
                    "one jukebox and two note blocks joined: " + controller.jukeboxCount() + ", " + controller.noteCount());
            CompoundTag update = controller.getUpdateTag(helper.getLevel().registryAccess());
            check(helper, update.getIntOr("visualizer_jukeboxes", -1) == 1 && update.getIntOr("visualizer_notes", -1) == 2,
                    "a client is told how many are joined: " + update);
            // the cable cut at its first block: only the jukebox against the controller is left, at once
            helper.setBlock(CONTROLLER.north(), Blocks.AIR);
        });
        helper.runAfterDelay(8, () -> {
            check(helper, controller.jukeboxCount() == 1 && controller.noteCount() == 0,
                    "the cable cut, its note blocks are let go: " + controller.jukeboxCount() + ", " + controller.noteCount());
            // off the page, it listens to nothing
            controller.setSettings(MonitorSettings.DEFAULT.withMode(MonitorSettings.TEXT));
        });
        helper.runAfterDelay(11, () -> {
            check(helper, controller.jukeboxCount() == 0 && controller.noteCount() == 0, "another page up, nothing is listened to");
            helper.succeed();
        });
    }

    /** A cable run that doubles back and forth without touching itself, {@code length} blocks from beside {@code start}. */
    private static List<BlockPos> run(BlockPos start, int length) {
        List<BlockPos> path = new ArrayList<>();
        // up from the start, then two floors of rows two apart joined at alternate ends, a riser between the floors
        path.add(new BlockPos(0, 2, 0));
        for (int floor = 0; floor < 2; floor++) {
            int y = 3 + floor * 2;
            for (int row = 0; row < 4; row++) {
                int z = floor == 0 ? row * 2 : 6 - row * 2;
                boolean eastward = row % 2 == 0;
                for (int i = 0; i < 7; i++) {
                    path.add(new BlockPos(eastward ? i : 6 - i, y, z));
                }
                if (row < 3) {
                    path.add(new BlockPos(eastward ? 6 : 0, y, floor == 0 ? z + 1 : z - 1));
                }
            }
            if (floor == 0) {
                path.add(new BlockPos(0, 4, 6));
            }
        }
        return path.subList(0, length);
    }

    /** Sixty-four blocks of cable from the controller reach a note block; a sixty-fifth does not. */
    static void reach(GameTestHelper helper) {
        BlockPos start = new BlockPos(0, 1, 0);
        place(helper, start, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, FACING));
        List<BlockPos> path = run(start, VisualizerSources.MAX_CABLE);
        check(helper, path.size() == VisualizerSources.MAX_CABLE && path.getLast().equals(new BlockPos(0, 5, 0)),
                "the test's run is " + VisualizerSources.MAX_CABLE + " long: " + path.size() + " to " + path.getLast());
        for (BlockPos pos : path) {
            place(helper, pos, cableState());
        }
        BlockPos end = path.getLast();
        place(helper, end.above(), Blocks.NOTE_BLOCK.defaultBlockState());
        VisualizerSources.Found found = VisualizerSources.walk(helper.getLevel(), helper.absolutePos(start));
        check(helper, found.notes().contains(helper.absolutePos(end.above())),
                "a note block at the end of " + VisualizerSources.MAX_CABLE + " blocks of cable is joined: " + found);
        // a look walks so many blocks of cable at most (MAX_WALKED, the review of 2026-12-05: a lump of cable was walked whole)
        check(helper, VisualizerSources.walk(helper.getLevel(), helper.absolutePos(start), 10).notes().isEmpty()
                && VisualizerSources.walk(helper.getLevel(), helper.absolutePos(start), VisualizerSources.MAX_CABLE).notes().size() == 1,
                "walking ten blocks of cable it stops short; walking a run's length it is there");
        // one block of cable more, the note block on it
        place(helper, end.above(), cableState());
        place(helper, end.above(2), Blocks.NOTE_BLOCK.defaultBlockState());
        found = VisualizerSources.walk(helper.getLevel(), helper.absolutePos(start));
        check(helper, found.notes().isEmpty(), "past " + VisualizerSources.MAX_CABLE + " blocks nothing is joined: " + found);
        helper.succeed();
    }

    private static JukeboxBlockEntity jukebox(GameTestHelper helper, BlockPos pos) {
        place(helper, pos, Blocks.JUKEBOX.defaultBlockState());
        return helper.getBlockEntity(pos, JukeboxBlockEntity.class);
    }

    /** The record playing on the nearest jukebox that plays is told to clients, with when it began. */
    static void record(GameTestHelper helper) {
        MonitorControllerBlockEntity controller = visualizer(helper);
        JukeboxBlockEntity near = jukebox(helper, CONTROLLER.west());
        place(helper, CONTROLLER.north(), cableState());
        place(helper, CONTROLLER.north(2), cableState());
        JukeboxBlockEntity far = jukebox(helper, CONTROLLER.north(3));
        long[] began = new long[1];
        helper.runAfterDelay(5, () -> {
            check(helper, controller.song().isEmpty(), "nothing playing, no record is shown: " + controller.song());
            far.setTheItem(new ItemStack(Items.MUSIC_DISC_CAT));
            began[0] = helper.getLevel().getGameTime();
        });
        helper.runAfterDelay(10, () -> {
            check(helper, controller.song().equals("minecraft:music_disc.cat"), "the far jukebox's record, the only one playing: " + controller.song());
            check(helper, Math.abs(controller.songStarted() - began[0]) <= 2,
                    "and when it began: " + controller.songStarted() + " for " + began[0]);
            CompoundTag update = controller.getUpdateTag(helper.getLevel().registryAccess());
            check(helper, update.getStringOr("visualizer_song", "").equals("minecraft:music_disc.cat")
                    && update.getLongOr("visualizer_started", -1L) == controller.songStarted(), "a client is told both: " + update);
            near.setTheItem(new ItemStack(Items.MUSIC_DISC_BLOCKS));
        });
        helper.runAfterDelay(15, () -> {
            // a jukebox gives a redstone signal while it plays: one against the controller does not switch its screen off
            check(helper, controller.isOn(), "a jukebox playing against it leaves the screen on: " + controller.state());
            check(helper, controller.song().equals("minecraft:music_disc.blocks"), "the nearer one playing too, it is shown: " + controller.song());
            near.setTheItem(ItemStack.EMPTY);
        });
        helper.runAfterDelay(20, () -> {
            check(helper, controller.song().equals("minecraft:music_disc.cat"), "the nearer stopped, the far one again: " + controller.song());
            // a record's song is one of the game's own sounds, never a guess: the id a client looks its file up by
            far.setTheItem(ItemStack.EMPTY);
        });
        helper.runAfterDelay(25, () -> {
            check(helper, controller.song().isEmpty(), "both stopped, none: " + controller.song());
            // redstone from anything else stops it as ever
            helper.setBlock(CONTROLLER.east(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(30, () -> {
            check(helper, !controller.isOn() && controller.state() == MonitorControllerBlockEntity.State.REDSTONE,
                    "a redstone block beside it stops it: " + controller.state());
            helper.succeed();
        });
    }

    /** A note block joined by cable has its notes shown; one beside it that is not joined has not. */
    static void notes(GameTestHelper helper) {
        MonitorControllerBlockEntity controller = visualizer(helper);
        BlockPos joined = CONTROLLER.north(3);
        BlockPos loose = new BlockPos(5, 1, 1);
        place(helper, CONTROLLER.north(), cableState());
        place(helper, CONTROLLER.north(2), cableState());
        place(helper, joined, Blocks.NOTE_BLOCK.defaultBlockState());
        place(helper, loose, Blocks.NOTE_BLOCK.defaultBlockState());
        helper.runAfterDelay(5, () -> {
            check(helper, controller.listensTo(helper.absolutePos(joined)) && !controller.listensTo(helper.absolutePos(loose)),
                    "it listens to the joined note block alone");
            helper.getLevel().blockEvent(helper.absolutePos(loose), Blocks.NOTE_BLOCK, 0, 0);
            helper.getLevel().blockEvent(helper.absolutePos(joined), Blocks.NOTE_BLOCK, 0, 0);
        });
        // a tick on: two of one block's notes in one tick are one to the game
        helper.runAfterDelay(6, () -> helper.getLevel().blockEvent(helper.absolutePos(joined), Blocks.NOTE_BLOCK, 0, 0));
        helper.runAfterDelay(8, () -> {
            check(helper, controller.notesHeard() == 2, "the joined block's two notes shown, the other's not: " + controller.notesHeard());
            controller.setSettings(MonitorSettings.DEFAULT.withMode(MonitorSettings.PHOTOS));
            helper.getLevel().blockEvent(helper.absolutePos(joined), Blocks.NOTE_BLOCK, 0, 0);
        });
        helper.runAfterDelay(11, () -> {
            check(helper, controller.notesHeard() == 2, "another page up, a note is not shown: " + controller.notesHeard());
            helper.succeed();
        });
    }

    /** The page and its look come through a save and a packet; a number from anywhere is one it knows. */
    static void settings(GameTestHelper helper) {
        MonitorSettings set = MonitorSettings.DEFAULT.withMode(MonitorSettings.VISUALIZER)
                .withVisualizer(new MonitorVisualizer(MonitorVisualizer.FALL, 6, 2));
        check(helper, set.sanitized().equals(set) && set.mode() == MonitorSettings.VISUALIZER, "the visualizer page is a page: " + set);
        Tag saved = MonitorSettings.CODEC.encodeStart(NbtOps.INSTANCE, set).getOrThrow();
        check(helper, MonitorSettings.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(set), "kept through a save: " + saved);
        ByteBuf buf = Unpooled.buffer();
        MonitorSettings.STREAM_CODEC.encode(buf, set);
        check(helper, MonitorSettings.STREAM_CODEC.decode(buf).equals(set), "and through a packet");
        check(helper, new MonitorVisualizer(99, -1, 7).sanitized().equals(MonitorVisualizer.DEFAULT), "a type, colour or ground unknown is the first");
        check(helper, MonitorSettings.DEFAULT.withMode(MonitorSettings.MODES).sanitized().mode() == MonitorSettings.PHOTOS,
                "a page unknown is the photos");
        // a save from before the page: the look it starts with
        MonitorSettings old = MonitorSettings.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
        check(helper, old.visualizer().equals(MonitorVisualizer.DEFAULT), "an old save has the look it starts with");
        for (int type = 0; type < MonitorVisualizer.TYPES; type++) {
            check(helper, new MonitorVisualizer(type, 0, 0).sanitized().type() == type, "type " + type + " is known");
        }
        helper.succeed();
    }

    private static int loudest(float[] bands) {
        int best = 0;
        for (int band = 1; band < bands.length; band++) {
            if (bands[band] > bands[best]) {
                best = band;
            }
        }
        return best;
    }

    private static VisualizerBands.Analysis tone(double hertz, int rate, int channels, double seconds) {
        VisualizerBands.Analyser analyser = new VisualizerBands.Analyser(rate, channels);
        for (int i = 0; i < rate * seconds; i++) {
            float sample = (float) (0.5 * Math.sin(2 * Math.PI * hertz * i / rate));
            for (int channel = 0; channel < channels; channel++) {
                analyser.accept(sample);
            }
        }
        return analyser.finish();
    }

    /** A pure tone stands in the band of its pitch, mono or stereo, at any sample rate; a note at the pitch of its key. */
    static void bands(GameTestHelper helper) {
        check(helper, Math.abs(VisualizerBands.hertzAt(VisualizerBands.bandOf(440.0)) - 440.0) < 0.001, "a pitch's band and back");
        for (double hertz : new double[] {60, 440, 1000, 6000}) {
            int band = (int) VisualizerBands.bandOf(hertz);
            for (int[] format : new int[][] {{44_100, 1}, {48_000, 2}}) {
                VisualizerBands.Analysis analysis = tone(hertz, format[0], format[1], 1.0);
                check(helper, analysis.frames() == VisualizerBands.FRAMES_PER_SECOND, "a second is " + VisualizerBands.FRAMES_PER_SECOND
                        + " pictures: " + analysis.frames());
                float[] levels = new float[VisualizerBands.BANDS];
                for (int b = 0; b < levels.length; b++) {
                    levels[b] = analysis.level(b, 0.5);
                }
                check(helper, Math.abs(loudest(levels) - band) <= 1 && levels[band] > 0.8F,
                        hertz + " Hz at " + format[0] + " x" + format[1] + " stands in band " + band + ": loudest " + loudest(levels) + " at " + levels[band]);
                // far from it, nothing
                int away = band < 16 ? band + 12 : band - 12;
                check(helper, levels[away] < 0.2F, hertz + " Hz leaves band " + away + " quiet: " + levels[away]);
            }
        }
        VisualizerBands.Analysis silence = tone(0, 44_100, 1, 0.5);
        check(helper, silence.level(10, 0.25) == 0, "silence is nothing");
        // a tone cut off falls away over a moment, it does not vanish at once
        VisualizerBands.Analyser cut = new VisualizerBands.Analyser(44_100, 1);
        for (int i = 0; i < 44_100; i++) {
            cut.accept(i < 22_050 ? (float) (0.5 * Math.sin(2 * Math.PI * 1000 * i / 44_100.0)) : 0);
        }
        VisualizerBands.Analysis fallen = cut.finish();
        int band = (int) VisualizerBands.bandOf(1000);
        check(helper, fallen.level(band, 0.4) > 0.8F && fallen.level(band, 0.7) > 0.05F && fallen.level(band, 0.7) < 0.7F
                && fallen.level(band, 0.99) == 0, "a tone cut off falls away: " + fallen.level(band, 0.4) + ", " + fallen.level(band, 0.7) + ", "
                        + fallen.level(band, 0.99));

        check(helper, Math.abs(VisualizerBands.frequency(NoteBlockInstrument.HARP, 12) - 370.0) < 0.5, "the harp's middle F sharp is 370 Hz");
        check(helper, Math.abs(VisualizerBands.frequency(NoteBlockInstrument.BASS, 0) - 46.25) < 0.1
                && Math.abs(VisualizerBands.frequency(NoteBlockInstrument.BELL, 24) - 2960.0) < 1, "the bass two octaves under, the bell two over");
        float[] harp = VisualizerBands.strike(NoteBlockInstrument.HARP, 12);
        check(helper, loudest(harp) == (int) VisualizerBands.bandOf(370.0) && harp[loudest(harp)] > 0.7F, "a harp note stands at its pitch: " + loudest(harp));
        check(helper, loudest(VisualizerBands.strike(NoteBlockInstrument.HARP, 24)) > loudest(VisualizerBands.strike(NoteBlockInstrument.HARP, 0)),
                "a higher key stands further up");
        check(helper, loudest(VisualizerBands.strike(NoteBlockInstrument.BASEDRUM, 12)) < 6 && loudest(VisualizerBands.strike(NoteBlockInstrument.HAT, 12)) > 22,
                "the bass drum low, the click high");
        for (NoteBlockInstrument instrument : NoteBlockInstrument.values()) {
            float[] struck = VisualizerBands.strike(instrument, 12);
            check(helper, struck[loudest(struck)] > 0.5F && struck[loudest(struck)] <= 1, instrument + " shows: " + struck[loudest(struck)]);
            VisualizerBands.Kind kind = VisualizerBands.kind(instrument);
            check(helper, VisualizerBands.fade(kind, 0) == 1 && VisualizerBands.fade(kind, 0.3) < 1 && VisualizerBands.fade(kind, 4) < 0.02F
                    && VisualizerBands.fade(kind, -0.1) == 0, instrument + " fades away, and is not there before it sounds");
        }
        check(helper, VisualizerBands.together(0.6F, 0.6F) > 0.6F && VisualizerBands.together(1, 1) == 1 && VisualizerBands.together(0, 0.3F) == 0.3F,
                "two sounds in a band stand taller than one, never over the top");
        helper.succeed();
    }

    /** Every type, loud and quiet, on a small screen and the largest: its shapes inside the screen, on its ground. */
    /**
     * The falling type's rows (VisualizerDraw#fall): at any clock the two newest are worked out at each frame, and each row
     * below them is asked for by its step and stands for that step's middle however far it has fallen - so one worked out
     * once may be kept as it falls (VisualizerClient#levelsOf; the review of 2026-12-05: 33 rows of up to 256 notes each,
     * every frame, took a 16 x 9 screen half a millisecond).
     */
    static void fallRows(GameTestHelper helper) {
        MonitorVisualizer look = new MonitorVisualizer(MonitorVisualizer.FALL, 0, 0);
        for (double seconds : new double[] {12.0, 12.031, 12.077, 12.09, 3599.95}) {
            int[] fresh = {0};
            List<double[]> rows = new ArrayList<>();
            VisualizerDraw.Levels levels = new VisualizerDraw.Levels() {
                @Override
                public void at(double ago, float[] out) {
                    fresh[0]++;
                    java.util.Arrays.fill(out, 0.5F);
                }

                @Override
                public void row(long row, double ago, float[] out) {
                    rows.add(new double[] {row, ago});
                    java.util.Arrays.fill(out, 0.5F);
                }
            };
            VisualizerDraw.layout(new VisualizerDraw.Quads(), look, 16, 9, levels, seconds);
            check(helper, fresh[0] <= 2 && rows.size() >= 20, "at " + seconds + " s, two rows worked out and the rest asked by step: " + fresh[0] + ", " + rows.size());
            for (double[] row : rows) {
                double moment = seconds - row[1];
                check(helper, Math.abs(moment - (row[0] + 0.5) * VisualizerDraw.FALL_STEP) < 1e-6,
                        "at " + seconds + " s, row " + (long) row[0] + " stands for its step's middle: " + moment);
            }
        }
        helper.succeed();
    }

    /**
     * What the Sound page says of its sources (MonitorVisualizer#sourcesKeys): joined, their counts and which the screen
     * shows; none, that none is and how to join one; the screen off - joined or not - that it listens for nothing until it
     * is on, quietly, with which the screen shows under it and in its preview, never that nothing is joined nor how to join
     * one. Every key is in each of the eight languages.
     */
    static void screenOff(GameTestHelper helper) {
        String v = "gui.nooktech.monitor.visualizer.";
        check(helper, java.util.Arrays.equals(MonitorVisualizer.sourcesKeys(true, false),
                new String[] {v + "sources", v + "sources.detail", "gui.nooktech.monitor.screen.no_sources"}), "joined: counts and what is shown");
        check(helper, java.util.Arrays.equals(MonitorVisualizer.sourcesKeys(false, false),
                new String[] {v + "no_sources", v + "no_sources.detail", "gui.nooktech.monitor.screen.no_sources"}), "none: none, and how to join one");
        for (boolean joined : new boolean[] {true, false}) {
            check(helper, java.util.Arrays.equals(MonitorVisualizer.sourcesKeys(joined, true), new String[] {v + "screen_off", v + "sources.detail", v + "screen_off"}),
                    "the screen off (joined " + joined + "): it listens for nothing until on, and what it shows");
        }
        for (String lang : List.of("en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br")) {
            com.google.gson.JsonObject texts = DataTests.read("/assets/nooktech/lang/" + lang + ".json");
            for (String key : List.of(v + "screen_off", v + "sources.detail", v + "no_sources", v + "no_sources.detail", v + "sources")) {
                check(helper, texts != null && texts.has(key) && !texts.get(key).getAsString().isBlank(), lang + " has " + key);
            }
        }
        helper.succeed();
    }

    static void layout(GameTestHelper helper) {
        float[][] sizes = {{0.875F, 0.875F}, {3, 2}, {16, 9}, {9, 1}, {1, 6}};
        for (int type = 0; type < MonitorVisualizer.TYPES; type++) {
            for (float[] size : sizes) {
                for (float level : new float[] {0, 0.5F, 1}) {
                    float w = size[0];
                    float h = size[1];
                    VisualizerDraw.Quads quads = new VisualizerDraw.Quads();
                    VisualizerDraw.layout(quads, new MonitorVisualizer(type, 2, 1), w, h, (ago, out) -> java.util.Arrays.fill(out, level), 12.34);
                    String what = "type " + type + " at " + w + " x " + h + ", level " + level;
                    check(helper, quads.count() > 1 && quads.plane(0) == VisualizerDraw.GROUND, what + ": a ground and shapes on it: " + quads.count());
                    check(helper, quads.x(0, 0) == 0 && quads.y(0, 0) == 0 && quads.x(0, 2) == w && quads.y(0, 2) == h
                            && quads.colour(0, 0) == MonitorVisualizer.backArgb(1), what + ": the ground is the whole screen in its colour");
                    for (int quad = 1; quad < quads.count(); quad++) {
                        for (int corner = 0; corner < 4; corner++) {
                            float x = quads.x(quad, corner);
                            float y = quads.y(quad, corner);
                            check(helper, x >= -0.001F && x <= w + 0.001F && y >= -0.001F && y <= h + 0.001F,
                                    what + ": quad " + quad + " inside the screen: " + x + ", " + y);
                            check(helper, quads.colour(quad, corner) >>> 24 == 0xFF, what + ": quad " + quad + " opaque");
                        }
                    }
                }
            }
        }
        // louder, the bars stand taller: the highest shape of the bars type
        float[] tops = new float[2];
        for (int i = 0; i < 2; i++) {
            float level = i == 0 ? 0.2F : 0.9F;
            VisualizerDraw.Quads quads = new VisualizerDraw.Quads();
            VisualizerDraw.layout(quads, new MonitorVisualizer(MonitorVisualizer.BARS, 0, 0), 3, 2, (ago, out) -> java.util.Arrays.fill(out, level), 0);
            for (int quad = 1; quad < quads.count(); quad++) {
                if (quads.plane(quad) == VisualizerDraw.SHAPES) {
                    tops[i] = Math.max(tops[i], quads.y(quad, 2));
                }
            }
        }
        check(helper, tops[1] > tops[0] + 0.8F, "louder, the bars stand taller: " + tops[0] + " then " + tops[1]);
        helper.succeed();
    }

    private VisualizerTests() {}
}

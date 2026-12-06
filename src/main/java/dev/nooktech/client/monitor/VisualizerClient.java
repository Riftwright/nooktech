package dev.nooktech.client.monitor;

import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import dev.nooktech.monitor.MonitorNetwork;
import dev.nooktech.monitor.VisualizerBands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * What a client knows of the sound a Monitor's visualizer shows (MonitorRenderer draws it): each record's bands, worked
 * out once from the record's own file as this client has it - a resource pack's or another mod's as well as vanilla's -
 * off the game's thread, and kept while the resources stand; and the notes lately sounded for each controller, as the
 * server sent them. From the two, the bands' levels at any moment.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class VisualizerClient {
    /** A note keeps on the list this long after it sounded: longer than any fades, and than the falling page looks back. */
    private static final double KEPT_SECONDS = 5.0;
    private static final int MOST_NOTES = 256;

    /** A note sounded for a controller: when (the client's game time), and the bands it stands in. */
    private record Struck(long time, float[] bands, VisualizerBands.Kind kind) {}

    private static final Map<BlockPos, ArrayDeque<Struck>> NOTES = new HashMap<>();
    /** By a record's sound event: its bands, or {@link VisualizerBands.Analysis#NONE} while they are worked out or if they cannot be. */
    private static final Map<String, VisualizerBands.Analysis> RECORDS = new ConcurrentHashMap<>();
    private static final Map<Integer, float[]> STRIKES = new HashMap<>();
    private static @Nullable ExecutorService worker;
    /** Raised each time the resources are loaded again or the world left: work begun before is dropped when it ends. */
    private static volatile int generation;

    /** The falling type's rows kept for each controller drawn (VisualizerDraw.Levels#row): on the render thread only. */
    private static final Map<MonitorControllerBlockEntity, Rows> ROWS = new WeakHashMap<>();

    /**
     * Rows of a controller's levels by their step, the last {@link #KEPT_ROWS} of them; let go of whole when its record,
     * the record's start or the record's bands (worked out after it began) change.
     */
    private static final class Rows {
        private static final int KEPT_ROWS = 64;
        private final long[] steps = new long[KEPT_ROWS];
        private final float[][] levels = new float[KEPT_ROWS][VisualizerBands.BANDS];
        private String song = "";
        private long songStarted;
        private VisualizerBands.@Nullable Analysis record;

        Rows() {
            java.util.Arrays.fill(this.steps, Long.MIN_VALUE);
        }
    }

    /**
     * {@code controller}'s levels for VisualizerDraw, at {@code partialTicks}: {@link #levels} at each call, but for the
     * falling type's rows a few steps past, worked out once and kept while they fall.
     */
    public static VisualizerDraw.Levels levelsOf(MonitorControllerBlockEntity controller, float partialTicks) {
        return new VisualizerDraw.Levels() {
            @Override
            public void at(double ago, float[] out) {
                levels(controller, partialTicks, ago, out);
            }

            @Override
            public void row(long row, double ago, float[] out) {
                Rows rows = ROWS.computeIfAbsent(controller, key -> new Rows());
                String song = controller.song();
                VisualizerBands.Analysis record = song.isEmpty() ? null : RECORDS.get(song);
                if (!song.equals(rows.song) || controller.songStarted() != rows.songStarted || record != rows.record) {
                    rows.song = song;
                    rows.songStarted = controller.songStarted();
                    rows.record = record;
                    java.util.Arrays.fill(rows.steps, Long.MIN_VALUE);
                }
                int slot = (int) Math.floorMod(row, (long) Rows.KEPT_ROWS);
                if (rows.steps[slot] != row) {
                    levels(controller, partialTicks, ago, rows.levels[slot]);
                    rows.steps[slot] = row;
                }
                System.arraycopy(rows.levels[slot], 0, out, 0, Math.min(out.length, rows.levels[slot].length));
            }
        };
    }

    /** The server's word that a note block joined to a controller sounded. */
    public static void heard(MonitorNetwork.Note payload) {
        Level level = Minecraft.getInstance().level;
        NoteBlockInstrument[] instruments = NoteBlockInstrument.values();
        if (level == null || payload.instrument() < 0 || payload.instrument() >= instruments.length) {
            return;
        }
        NoteBlockInstrument instrument = instruments[payload.instrument()];
        int note = Math.clamp(payload.note(), 0, 24);
        float[] bands = STRIKES.computeIfAbsent(payload.instrument() * 32 + note, key -> VisualizerBands.strike(instrument, note));
        if (!NOTES.containsKey(payload.pos())) {
            // a controller heard first: the lists of those not drawn since their notes faded let go (the review of
            // 2026-12-05: they were kept until the world was left)
            long now = level.getGameTime();
            NOTES.values().removeIf(kept -> kept.isEmpty() || now - kept.peekLast().time() > KEPT_SECONDS * 20);
        }
        ArrayDeque<Struck> notes = NOTES.computeIfAbsent(payload.pos().immutable(), key -> new ArrayDeque<>());
        notes.addLast(new Struck(level.getGameTime(), bands, VisualizerBands.kind(instrument)));
        while (notes.size() > MOST_NOTES) {
            notes.removeFirst();
        }
    }

    /**
     * The bands' levels for {@code controller} as they were {@code ago} seconds before now, into {@code out}: the record
     * its jukebox plays, where it has got to, and the notes its note blocks sounded, as far as each has faded. Returns
     * whether anything stands at all.
     */
    public static boolean levels(MonitorControllerBlockEntity controller, float partialTicks, double ago, float[] out) {
        java.util.Arrays.fill(out, 0);
        Level level = controller.getLevel();
        if (level == null) {
            return false;
        }
        boolean any = false;
        long now = level.getGameTime();
        String song = controller.song();
        if (!song.isEmpty()) {
            VisualizerBands.Analysis record = record(song);
            double at = (now - controller.songStarted() + partialTicks) / 20.0 - ago;
            if (record.frames() > 0 && at >= 0) {
                for (int band = 0; band < VisualizerBands.BANDS; band++) {
                    out[band] = record.level(band, at);
                    any |= out[band] > 0;
                }
            }
        }
        ArrayDeque<Struck> notes = NOTES.get(controller.getBlockPos());
        if (notes != null) {
            for (Iterator<Struck> i = notes.iterator(); i.hasNext(); ) {
                Struck note = i.next();
                double since = (now - note.time() + partialTicks) / 20.0;
                if (since > KEPT_SECONDS || since < -1) {
                    i.remove();
                    continue;
                }
                float share = VisualizerBands.fade(note.kind(), since - ago);
                if (share < 0.02F) {
                    continue;
                }
                for (int band = 0; band < VisualizerBands.BANDS; band++) {
                    if (note.bands()[band] > 0.01F) {
                        out[band] = VisualizerBands.together(out[band], note.bands()[band] * share);
                        any = true;
                    }
                }
            }
        }
        return any;
    }

    /** The bands of the record whose sound event is {@code song}; nothing yet while they are being worked out. */
    private static VisualizerBands.Analysis record(String song) {
        VisualizerBands.Analysis known = RECORDS.get(song);
        if (known != null) {
            return known;
        }
        RECORDS.put(song, VisualizerBands.Analysis.NONE);
        Identifier id = Identifier.tryParse(song);
        WeighedSoundEvents events = id == null ? null : Minecraft.getInstance().getSoundManager().getSoundEvent(id);
        if (events == null) {
            return VisualizerBands.Analysis.NONE;
        }
        Sound sound = events.getSound(RandomSource.create(0));
        Identifier file = sound.getPath();
        int begun = generation;
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "nooktech-visualizer");
                thread.setDaemon(true);
                thread.setPriority(Thread.MIN_PRIORITY);
                return thread;
            });
        }
        worker.execute(() -> {
            VisualizerBands.Analysis analysis = analyse(file);
            if (begun == generation) {
                RECORDS.put(song, analysis);
            }
        });
        return VisualizerBands.Analysis.NONE;
    }

    /** A record's file decoded from end to end with the game's own decoder, its bands kept as it goes. */
    private static VisualizerBands.Analysis analyse(Identifier file) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(file); JOrbisAudioStream stream = new JOrbisAudioStream(in)) {
            VisualizerBands.Analyser analyser = new VisualizerBands.Analyser((int) stream.getFormat().getSampleRate(), stream.getFormat().getChannels());
            while (stream.readChunk(analyser::accept)) {
                // each chunk's samples go to the analyser as they are decoded
            }
            return analyser.finish();
        } catch (Exception | LinkageError e) {
            NookTech.LOGGER.warn("The visualizer could not read {}: {}", file, e.toString());
            return VisualizerBands.Analysis.NONE;
        }
    }

    /** The resources loaded again (a pack changed): every record is worked out anew when next played. */
    public static void resourcesChanged() {
        generation++;
        RECORDS.clear();
    }

    /** Gone to another dimension (or respawned): notes heard in the one left are not shown by a controller at the same place in this. */
    @SubscribeEvent
    static void changedWorld(ClientPlayerNetworkEvent.Clone event) {
        NOTES.clear();
        ROWS.clear();
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        NOTES.clear();
        ROWS.clear();
        generation++;
        RECORDS.clear();
    }

    private VisualizerClient() {}
}

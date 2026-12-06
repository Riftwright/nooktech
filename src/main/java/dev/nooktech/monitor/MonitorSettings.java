package dev.nooktech.monitor;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a Monitor shows, as set on its controller's screen and kept in its controller: its photos as a slideshow (the
 * photos are the controller's slots; here how long each stays up, and whether it is fitted whole with bars beside it or
 * fills the screen cropped), its text and sign (up to {@link #LINES} lines, a colour for them and one for the screen
 * behind, a size, an alignment, a symbol beside them or alone), or its stock (the items are the controller's ghost slots;
 * here each line's threshold, under which it shows red - 0 for none - and what counts as its item, a StockMatch's id:
 * wear ignored, exact or the item alone; an old save's lines wear ignored), or its visualizer (the sound of the jukebox
 * and note blocks joined to its controller; here its look, a {@link MonitorVisualizer}).
 * <p>
 * Whatever comes in - a save, a client's packet - is made sound by {@link #sanitized}: lines cut to {@link #MAX_CHARS}
 * and stripped of formatting codes and control characters, every number brought into range.
 */
public record MonitorSettings(int mode, List<String> lines, int textColour, int backColour, int size, int align, int symbol, int interval,
        boolean fill, List<Integer> thresholds, List<Integer> matches, MonitorVisualizer visualizer) {
    public static final int PHOTOS = 0;
    public static final int TEXT = 1;
    public static final int STOCK = 2;
    public static final int VISUALIZER = 3;
    /** How many pages there are: the modes 0 to this, less one. */
    public static final int MODES = 4;
    /** The stock page's lines: one an item in the controller's ghost slots. */
    public static final int STOCK_LINES = 8;
    /** The highest threshold a stock line takes: a million. */
    public static final int MAX_THRESHOLD = 1_000_000;
    private static final List<Integer> NO_THRESHOLDS = java.util.Collections.nCopies(STOCK_LINES, 0);
    /** Every line wear ignored (StockMatch.WEAR_IGNORED's id). */
    private static final List<Integer> NO_MATCHES = java.util.Collections.nCopies(STOCK_LINES, 0);
    public static final int LINES = 4;
    public static final int MAX_CHARS = 40;
    /** The text's sizes: its line height in quarter blocks, 1 to {@link #MAX_SIZE}. */
    public static final int MAX_SIZE = 12;
    public static final int LEFT = 0;
    public static final int CENTRE = 1;
    public static final int RIGHT = 2;
    /** How long each photo stays up, in seconds, by the interval's step. */
    public static final int[] INTERVAL_SECONDS = {2, 3, 5, 8, 10, 15, 20, 30, 60};

    public static final MonitorSettings DEFAULT = new MonitorSettings(PHOTOS, List.of("", "", "", ""), MonitorPalette.WHITE, MonitorPalette.BLACK,
            2, CENTRE, MonitorSymbols.NONE, 2, false, NO_THRESHOLDS, NO_MATCHES, MonitorVisualizer.DEFAULT);

    public static final Codec<MonitorSettings> CODEC = RecordCodecBuilder.<MonitorSettings>create(i -> i.group(
            Codec.INT.optionalFieldOf("mode", DEFAULT.mode).forGetter(MonitorSettings::mode),
            Codec.STRING.listOf().optionalFieldOf("lines", DEFAULT.lines).forGetter(MonitorSettings::lines),
            Codec.INT.optionalFieldOf("text_colour", DEFAULT.textColour).forGetter(MonitorSettings::textColour),
            Codec.INT.optionalFieldOf("back_colour", DEFAULT.backColour).forGetter(MonitorSettings::backColour),
            Codec.INT.optionalFieldOf("size", DEFAULT.size).forGetter(MonitorSettings::size),
            Codec.INT.optionalFieldOf("align", DEFAULT.align).forGetter(MonitorSettings::align),
            Codec.INT.optionalFieldOf("symbol", DEFAULT.symbol).forGetter(MonitorSettings::symbol),
            Codec.INT.optionalFieldOf("interval", DEFAULT.interval).forGetter(MonitorSettings::interval),
            Codec.BOOL.optionalFieldOf("fill", DEFAULT.fill).forGetter(MonitorSettings::fill),
            Codec.INT.listOf().optionalFieldOf("thresholds", NO_THRESHOLDS).forGetter(MonitorSettings::thresholds),
            Codec.INT.listOf().optionalFieldOf("match_modes", NO_MATCHES).forGetter(MonitorSettings::matches),
            MonitorVisualizer.CODEC.optionalFieldOf("visualizer", MonitorVisualizer.DEFAULT).forGetter(MonitorSettings::visualizer))
            .apply(i, MonitorSettings::new)).xmap(MonitorSettings::sanitized, settings -> settings);

    public static final StreamCodec<ByteBuf, MonitorSettings> STREAM_CODEC = StreamCodec.of((buf, s) -> {
        ByteBufCodecs.VAR_INT.encode(buf, s.mode);
        ByteBufCodecs.VAR_INT.encode(buf, s.lines.size());
        for (String line : s.lines) {
            ByteBufCodecs.stringUtf8(MAX_CHARS * 4).encode(buf, line);
        }
        ByteBufCodecs.VAR_INT.encode(buf, s.textColour);
        ByteBufCodecs.VAR_INT.encode(buf, s.backColour);
        ByteBufCodecs.VAR_INT.encode(buf, s.size);
        ByteBufCodecs.VAR_INT.encode(buf, s.align);
        ByteBufCodecs.VAR_INT.encode(buf, s.symbol + 1);
        ByteBufCodecs.VAR_INT.encode(buf, s.interval);
        ByteBufCodecs.BOOL.encode(buf, s.fill);
        ByteBufCodecs.VAR_INT.encode(buf, s.thresholds.size());
        for (int threshold : s.thresholds) {
            ByteBufCodecs.VAR_INT.encode(buf, threshold);
        }
        ByteBufCodecs.VAR_INT.encode(buf, s.matches.size());
        for (int match : s.matches) {
            ByteBufCodecs.VAR_INT.encode(buf, match);
        }
        ByteBufCodecs.VAR_INT.encode(buf, s.visualizer.type());
        ByteBufCodecs.VAR_INT.encode(buf, s.visualizer.colour());
        ByteBufCodecs.VAR_INT.encode(buf, s.visualizer.back());
    }, buf -> {
        int mode = ByteBufCodecs.VAR_INT.decode(buf);
        int count = Math.min(ByteBufCodecs.VAR_INT.decode(buf), LINES);
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            lines.add(ByteBufCodecs.stringUtf8(MAX_CHARS * 4).decode(buf));
        }
        int textColour = ByteBufCodecs.VAR_INT.decode(buf);
        int backColour = ByteBufCodecs.VAR_INT.decode(buf);
        int size = ByteBufCodecs.VAR_INT.decode(buf);
        int align = ByteBufCodecs.VAR_INT.decode(buf);
        int symbol = ByteBufCodecs.VAR_INT.decode(buf) - 1;
        int interval = ByteBufCodecs.VAR_INT.decode(buf);
        boolean fill = ByteBufCodecs.BOOL.decode(buf);
        int thresholdCount = Math.min(ByteBufCodecs.VAR_INT.decode(buf), STOCK_LINES);
        List<Integer> thresholds = new ArrayList<>();
        for (int i = 0; i < thresholdCount; i++) {
            thresholds.add(ByteBufCodecs.VAR_INT.decode(buf));
        }
        int matchCount = Math.min(ByteBufCodecs.VAR_INT.decode(buf), STOCK_LINES);
        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i < matchCount; i++) {
            matches.add(ByteBufCodecs.VAR_INT.decode(buf));
        }
        MonitorVisualizer visualizer = new MonitorVisualizer(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf));
        return new MonitorSettings(mode, lines, textColour, backColour, size, align, symbol, interval, fill, thresholds, matches, visualizer)
                .sanitized();
    });

    public MonitorSettings {
        lines = List.copyOf(lines);
        visualizer = visualizer == null ? MonitorVisualizer.DEFAULT : visualizer;
        thresholds = List.copyOf(thresholds);
        matches = List.copyOf(matches);
    }

    /** Settings with no stock thresholds set (all 0), every line wear ignored and the visualizer as it starts. */
    public MonitorSettings(int mode, List<String> lines, int textColour, int backColour, int size, int align, int symbol, int interval,
            boolean fill) {
        this(mode, lines, textColour, backColour, size, align, symbol, interval, fill, NO_THRESHOLDS, NO_MATCHES, MonitorVisualizer.DEFAULT);
    }

    /** These settings with every value in range and every line clean (exactly {@link #LINES} of them). */
    public MonitorSettings sanitized() {
        List<String> clean = new ArrayList<>();
        for (int i = 0; i < LINES; i++) {
            clean.add(i < this.lines.size() ? cleanLine(this.lines.get(i)) : "");
        }
        List<Integer> thresholds = new ArrayList<>();
        for (int i = 0; i < STOCK_LINES; i++) {
            thresholds.add(i < this.thresholds.size() ? Math.clamp(this.thresholds.get(i), 0, MAX_THRESHOLD) : 0);
        }
        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i < STOCK_LINES; i++) {
            matches.add(i < this.matches.size() ? dev.nooktech.storage.StockMatch.byId(this.matches.get(i)).id() : 0);
        }
        return new MonitorSettings(this.mode >= 0 && this.mode < MODES ? this.mode : PHOTOS, clean, colour(this.textColour),
                colour(this.backColour), Math.clamp(this.size, 1, MAX_SIZE), Math.clamp(this.align, LEFT, RIGHT),
                this.symbol >= 0 && this.symbol < MonitorSymbols.count() ? this.symbol : MonitorSymbols.NONE,
                Math.clamp(this.interval, 0, INTERVAL_SECONDS.length - 1), this.fill, thresholds, matches, this.visualizer.sanitized());
    }

    /** A line as it may be shown: no formatting codes, no control characters, at most {@link #MAX_CHARS} code points. */
    public static String cleanLine(String line) {
        StringBuilder out = new StringBuilder();
        int taken = 0;
        for (int i = 0; i < line.length() && taken < MAX_CHARS; ) {
            int cp = line.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '§' || Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT && cp != 0x200D) {
                continue;
            }
            out.appendCodePoint(cp);
            taken++;
        }
        return out.toString();
    }

    private static int colour(int index) {
        return index >= 0 && index < MonitorPalette.SIZE ? index : MonitorPalette.WHITE;
    }

    /** How long each photo stays up, in ticks. */
    public int intervalTicks() {
        return INTERVAL_SECONDS[this.interval] * 20;
    }

    /** The lines to show: up to the last that has anything in it (the empty ones between kept, as blank lines). */
    public List<String> shownLines() {
        int last = -1;
        for (int i = 0; i < this.lines.size(); i++) {
            if (!this.lines.get(i).isBlank()) {
                last = i;
            }
        }
        return this.lines.subList(0, last + 1);
    }

    public MonitorSettings withMode(int mode) {
        return new MonitorSettings(mode, this.lines, this.textColour, this.backColour, this.size, this.align, this.symbol, this.interval,
                this.fill, this.thresholds, this.matches, this.visualizer);
    }

    public MonitorSettings withLine(int index, String line) {
        List<String> next = new ArrayList<>(this.lines);
        while (next.size() < LINES) {
            next.add("");
        }
        next.set(index, cleanLine(line));
        return new MonitorSettings(this.mode, next, this.textColour, this.backColour, this.size, this.align, this.symbol, this.interval,
                this.fill, this.thresholds, this.matches, this.visualizer);
    }

    public MonitorSettings withTextColour(int colour) {
        return new MonitorSettings(this.mode, this.lines, colour, this.backColour, this.size, this.align, this.symbol, this.interval,
                this.fill, this.thresholds, this.matches, this.visualizer);
    }

    public MonitorSettings withBackColour(int colour) {
        return new MonitorSettings(this.mode, this.lines, this.textColour, colour, this.size, this.align, this.symbol, this.interval,
                this.fill, this.thresholds, this.matches, this.visualizer);
    }

    public MonitorSettings withSize(int size) {
        return new MonitorSettings(this.mode, this.lines, this.textColour, this.backColour, size, this.align, this.symbol, this.interval,
                this.fill, this.thresholds, this.matches, this.visualizer);
    }

    public MonitorSettings withAlign(int align) {
        return new MonitorSettings(this.mode, this.lines, this.textColour, this.backColour, this.size, align, this.symbol, this.interval,
                this.fill, this.thresholds, this.matches, this.visualizer);
    }

    public MonitorSettings withSymbol(int symbol) {
        return new MonitorSettings(this.mode, this.lines, this.textColour, this.backColour, this.size, this.align, symbol, this.interval,
                this.fill, this.thresholds, this.matches, this.visualizer);
    }

    public MonitorSettings withInterval(int interval) {
        return new MonitorSettings(this.mode, this.lines, this.textColour, this.backColour, this.size, this.align, this.symbol, interval,
                this.fill, this.thresholds, this.matches, this.visualizer);
    }

    /** The threshold of stock line {@code line}: under it the line shows red; 0 for none. */
    public int threshold(int line) {
        return line >= 0 && line < this.thresholds.size() ? this.thresholds.get(line) : 0;
    }

    public MonitorSettings withThreshold(int line, int threshold) {
        List<Integer> next = new ArrayList<>(this.thresholds);
        while (next.size() < STOCK_LINES) {
            next.add(0);
        }
        if (line >= 0 && line < STOCK_LINES) {
            next.set(line, Math.clamp(threshold, 0, MAX_THRESHOLD));
        }
        return new MonitorSettings(this.mode, this.lines, this.textColour, this.backColour, this.size, this.align, this.symbol, this.interval,
                this.fill, next, this.matches, this.visualizer);
    }

    /** What stock line {@code line} counts as its item. */
    public dev.nooktech.storage.StockMatch match(int line) {
        return dev.nooktech.storage.StockMatch.byId(line >= 0 && line < this.matches.size() ? this.matches.get(line) : 0);
    }

    /** Every stock line's match mode, in order. */
    public List<dev.nooktech.storage.StockMatch> matchModes() {
        List<dev.nooktech.storage.StockMatch> modes = new ArrayList<>();
        for (int i = 0; i < STOCK_LINES; i++) {
            modes.add(this.match(i));
        }
        return modes;
    }

    public MonitorSettings withMatch(int line, dev.nooktech.storage.StockMatch match) {
        List<Integer> next = new ArrayList<>(this.matches);
        while (next.size() < STOCK_LINES) {
            next.add(0);
        }
        if (line >= 0 && line < STOCK_LINES) {
            next.set(line, match.id());
        }
        return new MonitorSettings(this.mode, this.lines, this.textColour, this.backColour, this.size, this.align, this.symbol, this.interval,
                this.fill, this.thresholds, next, this.visualizer);
    }

    public MonitorSettings withVisualizer(MonitorVisualizer visualizer) {
        return new MonitorSettings(this.mode, this.lines, this.textColour, this.backColour, this.size, this.align, this.symbol, this.interval,
                this.fill, this.thresholds, this.matches, visualizer.sanitized());
    }

    public MonitorSettings withFill(boolean fill) {
        return new MonitorSettings(this.mode, this.lines, this.textColour, this.backColour, this.size, this.align, this.symbol,
                this.interval, fill, this.thresholds, this.matches, this.visualizer);
    }
}

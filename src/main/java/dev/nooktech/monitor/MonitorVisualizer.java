package dev.nooktech.monitor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.chat.Component;

/**
 * How a Monitor's visualizer page looks ({@link MonitorSettings#VISUALIZER}): which of its types draws the sound, in
 * which of its own calm colours, on which dark ground. What it draws is the sound of the jukebox and the note blocks
 * joined to its controller (VisualizerSources); it has nothing else to set - how tall the sound stands is worked out.
 * <p>
 * The types are a list to be added to: a new one takes the next number and a name, and a save naming a type this
 * version does not know shows the first.
 */
public record MonitorVisualizer(int type, int colour, int back) {
    /** Bars standing on the screen's foot, cut into segments. */
    public static final int BARS = 0;
    /** Bars about a middle line, their reflection dimmer below it. */
    public static final int MIRROR = 1;
    /** Thin lines about a middle line, a dot where it is quiet. */
    public static final int LINES = 2;
    /** A disc, the bars standing out round it. */
    public static final int DISC = 3;
    /** What just sounded flowing down from the screen's top, fading as it goes. */
    public static final int FALL = 4;
    private static final String[] TYPE_NAMES = {"bars", "mirror", "lines", "disc", "fall"};
    public static final int TYPES = TYPE_NAMES.length;

    // its own colours, calmer than the sixteen dyes' (the user, 2026-11-20: 「色はちょっと落ち着いたカラーの方がいい」)
    private static final String[] COLOUR_NAMES = {"slate", "sage", "amber", "brick", "wisteria", "sand", "aqua", "white"};
    private static final int[] COLOUR_RGB = {0x7F97B6, 0x8DB28A, 0xD8A852, 0xC46E5F, 0xA78FC8, 0xD0BC92, 0x86C6D0, 0xE6E6E0};
    public static final int COLOURS = COLOUR_NAMES.length;
    private static final String[] BACK_NAMES = {"black", "navy", "charcoal"};
    private static final int[] BACK_RGB = {0x0A0B0D, 0x0E1626, 0x202328};
    public static final int BACKS = BACK_NAMES.length;

    public static final MonitorVisualizer DEFAULT = new MonitorVisualizer(BARS, 0, 0);

    public static final Codec<MonitorVisualizer> CODEC = RecordCodecBuilder.<MonitorVisualizer>create(i -> i.group(
            Codec.INT.optionalFieldOf("type", DEFAULT.type).forGetter(MonitorVisualizer::type),
            Codec.INT.optionalFieldOf("colour", DEFAULT.colour).forGetter(MonitorVisualizer::colour),
            Codec.INT.optionalFieldOf("back", DEFAULT.back).forGetter(MonitorVisualizer::back))
            .apply(i, MonitorVisualizer::new)).xmap(MonitorVisualizer::sanitized, visualizer -> visualizer);

    /** This with every number one it knows: a type, colour or ground out of range its first. */
    public MonitorVisualizer sanitized() {
        return new MonitorVisualizer(this.type >= 0 && this.type < TYPES ? this.type : BARS,
                this.colour >= 0 && this.colour < COLOURS ? this.colour : 0, this.back >= 0 && this.back < BACKS ? this.back : 0);
    }

    public MonitorVisualizer withType(int type) {
        return new MonitorVisualizer(type, this.colour, this.back).sanitized();
    }

    public MonitorVisualizer withColour(int colour) {
        return new MonitorVisualizer(this.type, colour, this.back).sanitized();
    }

    public MonitorVisualizer withBack(int back) {
        return new MonitorVisualizer(this.type, this.colour, back).sanitized();
    }

    /**
     * What the Sound page says of its sources (lang keys): its line on them, the quieter line under it, and what its
     * preview shows with none - by whether any are joined and whether the screen is off. Off, the controller listens to
     * nothing and its counts stand at nought: it says so, quietly, and neither that nothing is joined nor how to join one
     * (the review of 2026-12-05: a screen off read as a cable laid wrong).
     */
    public static String[] sourcesKeys(boolean joined, boolean off) {
        String v = "gui.nooktech.monitor.visualizer.";
        if (off) {
            return new String[] {v + "screen_off", v + "sources.detail", v + "screen_off"};
        }
        return joined ? new String[] {v + "sources", v + "sources.detail", "gui.nooktech.monitor.screen.no_sources"}
                : new String[] {v + "no_sources", v + "no_sources.detail", "gui.nooktech.monitor.screen.no_sources"};
    }

    /** Colour {@code index} as opaque ARGB; one out of range is the first. */
    public static int colourArgb(int index) {
        return 0xFF000000 | COLOUR_RGB[index >= 0 && index < COLOURS ? index : 0];
    }

    /** Ground {@code index} as opaque ARGB; one out of range is the first. */
    public static int backArgb(int index) {
        return 0xFF000000 | BACK_RGB[index >= 0 && index < BACKS ? index : 0];
    }

    public static Component typeName(int type) {
        return Component.translatable("gui.nooktech.monitor.visualizer.type." + TYPE_NAMES[type >= 0 && type < TYPES ? type : BARS]);
    }

    public static Component colourName(int colour) {
        return Component.translatable("gui.nooktech.monitor.visualizer.colour." + COLOUR_NAMES[colour >= 0 && colour < COLOURS ? colour : 0]);
    }

    public static Component backName(int back) {
        return Component.translatable("gui.nooktech.monitor.visualizer.back." + BACK_NAMES[back >= 0 && back < BACKS ? back : 0]);
    }

    /** {@code colour} at {@code share} of its light (0 to 1), opaque: a dimmer bar, a reflection, a fading trail. */
    public static int dimmed(int argb, float share) {
        float s = Math.clamp(share, 0.0F, 1.0F);
        int r = Math.round((argb >> 16 & 0xFF) * s);
        int g = Math.round((argb >> 8 & 0xFF) * s);
        int b = Math.round((argb & 0xFF) * s);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** {@code from} blended toward {@code to} by {@code share} (0 to 1), opaque. */
    public static int blended(int from, int to, float share) {
        float s = Math.clamp(share, 0.0F, 1.0F);
        int r = Math.round((from >> 16 & 0xFF) * (1 - s) + (to >> 16 & 0xFF) * s);
        int g = Math.round((from >> 8 & 0xFF) * (1 - s) + (to >> 8 & 0xFF) * s);
        int b = Math.round((from & 0xFF) * (1 - s) + (to & 0xFF) * s);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}

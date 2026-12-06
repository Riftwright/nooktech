package dev.nooktech.monitor;

import java.util.Arrays;

import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

/**
 * The sums behind a Monitor's visualizer: sound cut into {@link #BANDS} bands, low to high, each a level from 0 to 1.
 * <p>
 * A record's bands are worked out from its own sound ({@link Analyser}: fed its samples as they are decoded, it keeps a
 * picture of the bands {@link #FRAMES_PER_SECOND} times a second - a short Fourier transform of each moment, read on a
 * decibel scale against the record's own loudest, so a quiet record stands as tall as a loud one; nothing is set by
 * hand). A note block's note is not listened to but drawn from what is known of it ({@link #strike}): its pitch, and its
 * instrument's kind - a tone with its overtones, or a drum's thud, crack or hiss.
 * <p>
 * No client class is used here, so the sums are tested on the server (MonitorTests).
 */
public final class VisualizerBands {
    public static final int BANDS = 32;
    /** The bands run from this pitch to {@link #HIGHEST}, each as wide in pitch as the last (some 3.7 to an octave). */
    public static final double LOWEST = 40.0;
    public static final double HIGHEST = 16_000.0;
    public static final int FRAMES_PER_SECOND = 40;
    /** The transform's length in samples: about a twentieth of a second of a record. */
    static final int WINDOW = 2048;
    /**
     * How far under the record's loudest a band still shows, in decibels, and how its height is bent ({@link #CURVE}): a
     * record's bands mostly stand some ten decibels under its loudest, so a wide range and a straight scale drew every
     * bar three quarters up, all the time - a wall, not a picture that moves (the agent client, 2026-11-22, Pigstep).
     * This narrow, and bent so the middle stands lower, the usual band stands about half up and a beat stands out.
     */
    private static final double RANGE = 26.0;
    private static final double CURVE = 1.3;
    /** A band, once struck, falls from full to nothing in this long: so a beat is seen to fall, not to flicker. */
    private static final double FALL_SECONDS = 0.3;
    /** Higher bands lifted by this much an octave, as music carries less there: a little under what would stand it level, so the low end leads. */
    private static final double TILT = 2.0;

    /** Where {@code hertz} lies among the bands: 0 at the lowest band's foot, {@link #BANDS} at the highest's top. */
    public static double bandOf(double hertz) {
        return Math.log(hertz / LOWEST) / Math.log(HIGHEST / LOWEST) * BANDS;
    }

    /** The pitch at {@code band} (0 the lowest band's foot, fractions between). */
    public static double hertzAt(double band) {
        return LOWEST * Math.pow(HIGHEST / LOWEST, band / BANDS);
    }

    /** A record's bands over its length: {@link #FRAMES_PER_SECOND} pictures a second, each band 0 to 255. */
    public record Analysis(int frames, byte[] levels) {
        public static final Analysis NONE = new Analysis(0, new byte[0]);

        public double seconds() {
            return this.frames / (double) FRAMES_PER_SECOND;
        }

        /** Band {@code band}'s level, 0 to 1, {@code seconds} into the record: between two pictures, between their levels. */
        public float level(int band, double seconds) {
            if (this.frames == 0 || seconds < 0 || band < 0 || band >= BANDS) {
                return 0;
            }
            double at = seconds * FRAMES_PER_SECOND;
            int frame = (int) at;
            if (frame >= this.frames) {
                return 0;
            }
            float here = (this.levels[frame * BANDS + band] & 0xFF) / 255.0F;
            float next = frame + 1 < this.frames ? (this.levels[(frame + 1) * BANDS + band] & 0xFF) / 255.0F : 0;
            float share = (float) (at - frame);
            return here + (next - here) * share;
        }
    }

    /** Takes a record's samples as they come and keeps its bands; {@link #finish} gives the whole. */
    public static final class Analyser {
        private final int channels;
        private final int sampleRate;
        private final float[] ring = new float[WINDOW];
        private final float[] window = new float[WINDOW];
        private final float[] re = new float[WINDOW];
        private final float[] im = new float[WINDOW];
        /** For each band, the transform's bins it is read from: first, last (inclusive), or one point between two bins. */
        private final int[] firstBin = new int[BANDS];
        private final int[] lastBin = new int[BANDS];
        private final float[] between = new float[BANDS];
        private final float[] tilt = new float[BANDS];
        private int written;
        private float mixed;
        private int channel;
        private float[] decibels = new float[BANDS * 1024];
        private int frames;

        public Analyser(int sampleRate, int channels) {
            this.channels = Math.max(1, channels);
            this.sampleRate = Math.max(1, sampleRate);
            for (int i = 0; i < WINDOW; i++) {
                this.window[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (WINDOW - 1)));
            }
            double binWidth = sampleRate / (double) WINDOW;
            for (int band = 0; band < BANDS; band++) {
                double low = hertzAt(band) / binWidth;
                double high = hertzAt(band + 1) / binWidth;
                int first = (int) Math.ceil(low);
                int last = (int) Math.floor(high);
                if (last < first) {
                    // narrower than a bin: read at its middle, between the two bins beside it
                    double middle = (low + high) / 2;
                    first = (int) Math.floor(middle);
                    last = first;
                    this.between[band] = (float) (middle - first);
                } else {
                    this.between[band] = -1;
                }
                this.firstBin[band] = Math.clamp(first, 1, WINDOW / 2 - 2);
                this.lastBin[band] = Math.clamp(last, this.firstBin[band], WINDOW / 2 - 2);
                this.tilt[band] = (float) (TILT * Math.log(hertzAt(band + 0.5) / 1000.0) / Math.log(2));
            }
        }

        /** One sample, the channels in turn as the decoder gives them. */
        public void accept(float sample) {
            this.mixed += sample;
            if (++this.channel < this.channels) {
                return;
            }
            this.ring[this.written % WINDOW] = this.mixed / this.channels;
            this.mixed = 0;
            this.channel = 0;
            this.written++;
            // a picture each fortieth of a second exactly, whatever the sample rate: a record minutes long keeps its time
            if ((long) this.written * FRAMES_PER_SECOND >= (long) (this.frames + 1) * this.sampleRate) {
                this.frame();
            }
        }

        private void frame() {
            // the last WINDOW samples, oldest first (silence before the record's start)
            for (int i = 0; i < WINDOW; i++) {
                int at = this.written - WINDOW + i;
                this.re[i] = at < 0 ? 0 : this.ring[at % WINDOW] * this.window[i];
                this.im[i] = 0;
            }
            transform(this.re, this.im);
            if ((this.frames + 1) * BANDS > this.decibels.length) {
                this.decibels = Arrays.copyOf(this.decibels, this.decibels.length * 2);
            }
            for (int band = 0; band < BANDS; band++) {
                double power;
                if (this.between[band] >= 0) {
                    int bin = this.firstBin[band];
                    double here = power(bin);
                    power = here + (power(bin + 1) - here) * this.between[band];
                } else {
                    double sum = 0;
                    for (int bin = this.firstBin[band]; bin <= this.lastBin[band]; bin++) {
                        sum += power(bin);
                    }
                    power = sum / (this.lastBin[band] - this.firstBin[band] + 1);
                }
                this.decibels[this.frames * BANDS + band] = (float) (10 * Math.log10(power + 1e-12)) + this.tilt[band];
            }
            this.frames++;
        }

        private double power(int bin) {
            return this.re[bin] * this.re[bin] + this.im[bin] * this.im[bin];
        }

        /**
         * The record's bands: each read against the level only a hundredth of its pictures' bands stand over (its loudest,
         * a stray peak aside), {@link #RANGE} decibels under which is nothing; and each let fall no faster than
         * {@link #FALL_SECONDS} from full.
         */
        public Analysis finish() {
            if (this.frames == 0) {
                return Analysis.NONE;
            }
            int count = this.frames * BANDS;
            float[] sorted = Arrays.copyOf(this.decibels, count);
            Arrays.sort(sorted);
            double top = Math.max(sorted[Math.min(count - 1, (int) (count * 0.99))], -70.0);
            float fall = (float) (1.0 / (FALL_SECONDS * FRAMES_PER_SECOND));
            byte[] levels = new byte[count];
            float[] held = new float[BANDS];
            for (int frame = 0; frame < this.frames; frame++) {
                for (int band = 0; band < BANDS; band++) {
                    float level = (float) Math.pow(Math.clamp((this.decibels[frame * BANDS + band] - (top - RANGE)) / RANGE, 0.0, 1.0), CURVE);
                    held[band] = Math.max(level, held[band] - fall);
                    levels[frame * BANDS + band] = (byte) Math.round(held[band] * 255);
                }
            }
            return new Analysis(this.frames, levels);
        }
    }

    /** A fast Fourier transform in place, of a length that is a power of two. */
    static void transform(float[] re, float[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) {
                j ^= bit;
            }
            j ^= bit;
            if (i < j) {
                float t = re[i];
                re[i] = re[j];
                re[j] = t;
                t = im[i];
                im[i] = im[j];
                im[j] = t;
            }
        }
        for (int length = 2; length <= n; length <<= 1) {
            double angle = -2 * Math.PI / length;
            float stepRe = (float) Math.cos(angle);
            float stepIm = (float) Math.sin(angle);
            for (int start = 0; start < n; start += length) {
                float wRe = 1;
                float wIm = 0;
                for (int k = 0; k < length / 2; k++) {
                    int a = start + k;
                    int b = a + length / 2;
                    float xRe = re[b] * wRe - im[b] * wIm;
                    float xIm = re[b] * wIm + im[b] * wRe;
                    re[b] = re[a] - xRe;
                    im[b] = im[a] - xIm;
                    re[a] += xRe;
                    im[a] += xIm;
                    float nextRe = wRe * stepRe - wIm * stepIm;
                    wIm = wRe * stepIm + wIm * stepRe;
                    wRe = nextRe;
                }
            }
        }
    }

    // ---------------------------------------------------------------- a note block's note

    /** What kind of sound an instrument makes, for how its note is drawn. */
    public enum Kind {
        /** A pitched note: its pitch and three overtones, ringing on a little. */
        TONE(0.45),
        /** A pitched note that rings on: a bell, chimes. */
        RING(0.9),
        /** The bass drum: a low thud. */
        THUD(0.2),
        /** The snare: a crack across the middle. */
        CRACK(0.16),
        /** Clicks and sticks: a hiss up high. */
        HISS(0.1),
        /** A mob's head: its cry, broad across the middle. */
        CRY(0.5);

        /** How long its level takes to fall to about a third, in seconds. */
        public final double fades;

        Kind(double fades) {
            this.fades = fades;
        }
    }

    public static Kind kind(NoteBlockInstrument instrument) {
        return switch (instrument) {
            case BASEDRUM -> Kind.THUD;
            case SNARE -> Kind.CRACK;
            case HAT -> Kind.HISS;
            case BELL, CHIME -> Kind.RING;
            default -> instrument.isTunable() ? Kind.TONE : Kind.CRY;
        };
    }

    /** How many octaves over the harp an instrument sounds a note. */
    private static int octave(NoteBlockInstrument instrument) {
        return switch (instrument) {
            case BASS, DIDGERIDOO -> -2;
            case GUITAR -> -1;
            case FLUTE, COW_BELL -> 1;
            case BELL, CHIME, XYLOPHONE -> 2;
            default -> 0;
        };
    }

    /** The pitch of {@code note} (0 to 24, F sharp to F sharp two octaves up) on {@code instrument}, in hertz. */
    public static double frequency(NoteBlockInstrument instrument, int note) {
        return 185.0 * Math.pow(2, Math.clamp(note, 0, 24) / 12.0 + octave(instrument));
    }

    /** The bands a note stands in as it sounds, each 0 to 1: its picture at its loudest. */
    public static float[] strike(NoteBlockInstrument instrument, int note) {
        float[] out = new float[BANDS];
        switch (kind(instrument)) {
            case THUD -> lump(out, bandOf(70), 2.2, 1.0F);
            case CRACK -> {
                lump(out, bandOf(220), 1.6, 0.55F);
                lump(out, bandOf(2500), 4.5, 0.85F);
            }
            case HISS -> lump(out, bandOf(8000), 3.5, 0.75F);
            case CRY -> lump(out, bandOf(900), 5.0, 0.8F);
            default -> {
                double pitch = frequency(instrument, note);
                float[] overtones = {1.0F, 0.5F, 0.3F, 0.18F};
                for (int i = 0; i < overtones.length; i++) {
                    lump(out, bandOf(pitch * (i + 1)), 0.75, overtones[i]);
                }
            }
        }
        return out;
    }

    /** A rounded lump of height {@code height} about {@code centre} (a band, fractions between), {@code width} bands wide, laid over {@code out}. */
    private static void lump(float[] out, double centre, double width, float height) {
        for (int band = 0; band < BANDS; band++) {
            double off = (band + 0.5 - centre) / width;
            float level = (float) (height * Math.exp(-off * off));
            out[band] = Math.max(out[band], level);
        }
    }

    /** A note's level {@code seconds} after it sounded, as a share of its loudest: full at once, then falling away. */
    public static float fade(Kind kind, double seconds) {
        return seconds < 0 ? 0 : (float) Math.exp(-seconds / kind.fades * 1.1);
    }

    /** Two levels shown together: each fills some of what the other leaves, never over 1. */
    public static float together(float a, float b) {
        return 1 - (1 - Math.clamp(a, 0.0F, 1.0F)) * (1 - Math.clamp(b, 0.0F, 1.0F));
    }

    private VisualizerBands() {}
}

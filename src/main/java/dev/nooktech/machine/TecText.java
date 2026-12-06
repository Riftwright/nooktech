package dev.nooktech.machine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import dev.nookworks.machine.MachineStatus;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Figures and colours the add-on's screens and its Jade lines share, so the two cannot come to say a thing differently:
 * numbers with their thousands marked, a wait, a battery's time to full or empty, a job's percent, and each status
 * tone's colour - Nookworks' own, which its screens and Jade lines use (MachineStyle's are on the client only; these are
 * safe on a server, where Jade's lines are made).
 */
public final class TecText {
    /**
     * The tones' colours as a Component's style takes them ({@code withColor}): RGB, no alpha (a text colour with one does
     * not travel). Never a colour to draw with: drawn text of alpha 0 is skipped, so a screen draws with
     * MachineStyle#toneColour.
     */
    public static final int GOOD = 0x7EDC7E;
    public static final int QUIET = 0xA3A9B2;
    public static final int WARN = 0xF0C050;
    public static final int BAD = 0xFF6A5A;

    /**
     * {@code n} with its thousands marked as the reader's language marks them: 4,000 in English, 4.000 in Spanish and
     * Portuguese, 4 000 in Russian (the key nooktech.thousands), as the JEI pages' own figures are written in each - a
     * comma in every language read as a decimal point beside the fractions (TecText#decimal; the user, 2026-11-28, to
     * marking them so in both mods: 「おすすめ通りで」). A Component, so a figure made on a server - a Jade line - reads right
     * on each client; a drawn one takes its {@code getString()} on the client.
     */
    public static Component number(long n) {
        return grouped(Long.toString(n));
    }

    /** A whole figure written out ({@code -1234}), its thousands marked as {@link #number} marks them. */
    private static MutableComponent grouped(String figure) {
        String digits = figure;
        String sign = digits.startsWith("-") ? "-" : "";
        digits = digits.substring(sign.length());
        int first = (digits.length() - 1) % 3 + 1;
        MutableComponent written = Component.literal(sign + digits.substring(0, first));
        for (int at = first; at < digits.length(); at += 3) {
            written.append(Component.translatable("nooktech.thousands")).append(digits.substring(at, at + 3));
        }
        return written;
    }

    /**
     * {@code value} to at most {@code places} decimal places, the zeros at its end left off (2, 0.5, 1.25), written as the
     * reader's language writes a fraction: 0,5 in Spanish, Russian and Portuguese (the key nooktech.decimal). A Component,
     * so a figure made on a server - a Jade line - reads right on each client. As Nookworks' Decimals#of (its r25), which
     * the add-on can call once its Nookworks floor has it (the r25 check of 2026-11-28).
     */
    public static Component decimal(double value, int places) {
        return written(BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP).stripTrailingZeros());
    }

    /** {@code value} to exactly {@code places} decimal places (10.0, 1.00), as {@link #decimal} writes it. */
    public static Component decimalFixed(double value, int places) {
        return written(BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP));
    }

    /** Its whole part's thousands marked too (1,234.5; 1.234,5 in Spanish), as Nookworks' Decimals marks them. */
    private static Component written(BigDecimal number) {
        String plain = number.toPlainString();
        int point = plain.indexOf('.');
        return point < 0 ? grouped(plain)
                : Component.translatable("nooktech.decimal", grouped(plain.substring(0, point)), plain.substring(point + 1));
    }

    /**
     * {@code n} in three figures and an SI prefix, where a screen has no room for it in full (a Large Battery's two
     * billion): 10.4M, 2.00G, its fraction as the reader's language writes one ({@link #decimal}); under ten thousand, as
     * it is. A drawn figure takes its {@code getString()} on the client.
     */
    public static Component shortNumber(long n) {
        if (n < 10_000) {
            return number(n);
        }
        String[] prefixes = {"k", "M", "G"};
        double v = n;
        int i = -1;
        // a figure that rounds up to the next step is written as it rounds: a battery just short of full is 1.00G, not
        // 1000M, and 99,960 is 100k, not 100.0k
        while (v >= 999.5 && i < prefixes.length - 1) {
            v /= 1000;
            i++;
        }
        return Component.empty().append(decimalFixed(v, v >= 99.95 ? 0 : v >= 9.995 ? 1 : 2)).append(prefixes[i]);
    }

    /**
     * {@code ticks} as a time to wait, in its two largest units and in the player's own words for them (the keys
     * gui.nooktech.time.s, .ms and .hm): 2h 13m, 4m 05s, 12s - 4分05秒 in Japanese - the second figure always in two
     * digits, so a line that counts down holds its width, the first with its thousands marked. Rounded up to the whole
     * second, so a wait not over never reads 0s; nothing left is 0s. A Component, not a string, so a Jade line made on a
     * server still reads in each player's language.
     */
    public static Component duration(long ticks) {
        long seconds = ticks <= 0 ? 0 : (ticks + 19) / 20;
        if (seconds < 60) {
            return Component.translatable("gui.nooktech.time.s", String.valueOf(seconds));
        }
        if (seconds < 3600) {
            return Component.translatable("gui.nooktech.time.ms", number(seconds / 60), twoDigits(seconds % 60));
        }
        return Component.translatable("gui.nooktech.time.hm", number(seconds / 3600), twoDigits(seconds % 3600 / 60));
    }

    private static String twoDigits(long n) {
        return String.format(Locale.ROOT, "%02d", n);
    }

    /**
     * How long a battery holding {@code energy} of {@code capacity} takes to fill, or to run dry, at the flow it last had
     * ({@code rate} a tick: what came in less what went out), rounded up so one not yet full never reads "Full in 0s" -
     * "Full in 4m 05s", "Empty in 12s" - its screen's charge on hover and its Jade line alike (BatteryBlockEntity#readout);
     * null while it holds steady, full or empty.
     */
    public static @Nullable Component chargeTime(long energy, long capacity, long rate) {
        if (rate > 0 && energy < capacity) {
            return Component.translatable("gui.nooktech.battery.full_in", duration(Math.ceilDiv(capacity - energy, rate)));
        }
        if (rate < 0 && energy > 0) {
            return Component.translatable("gui.nooktech.battery.empty_in", duration(Math.ceilDiv(energy, -rate)));
        }
        return null;
    }

    /** How far {@code progress} of {@code max} is, in whole percent, 0 to 100. */
    public static int percent(int progress, int max) {
        return max <= 0 ? 0 : (int) Math.clamp(progress * 100L / max, 0, 100);
    }

    /** A status line's colour by its tone, as Nookworks' screens and Jade lines colour theirs. */
    public static int colour(MachineStatus.Tone tone) {
        return switch (tone) {
            case GOOD -> GOOD;
            case QUIET -> QUIET;
            case WARN -> WARN;
            case BAD -> BAD;
        };
    }

    private TecText() {}
}

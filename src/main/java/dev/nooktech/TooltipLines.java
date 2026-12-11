package dev.nooktech;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.datafixers.util.Either;

import dev.nookworks.compat.jei.CjkLines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.jspecify.annotations.Nullable;

/**
 * A tooltip's lines broken to the room right of the pointer, so the tooltip stays there as the game's short ones do (the
 * user, 2026-11-26, of the creative inventory: 「ポインタの右に出たり左に出たりで、飛びまくる」, and again when a hint broken
 * at 170 px still jumped: 「全然治ってないじゃん」). The game sets a tooltip 12 px right of the pointer and moves it to the
 * left of it as soon as its text would run past the screen's edge; in a narrow window there are less than 170 px right
 * of an inventory's last columns, so a long name or a 160 px line jumped too. Broken here to the room there is instead:
 * Japanese and Chinese between words (Nookworks' CjkLines), anything else at its spaces - a word longer than the room
 * broken where it runs out, as the game's own splitter breaks one - each piece in its own style, measured in it (a bold
 * letter is a pixel wider: r24 review, CX-08 / GM-10, a Russian name or an F3+H id still jumped). Shown by
 * client.TooltipRoom; measured with the caller's font, so it is tested without one.
 * <p>
 * Since 26.4 the game itself breaks an item's tooltip lines at {@link #VANILLA_WIDTH} first, and in Japanese and Chinese
 * between any two characters, a closing bracket or a small kana at a line's start; {@link #breakForVanilla} breaks such a
 * line of ours there between words before it does, as Nookworks' TooltipRoom does its own.
 */
public final class TooltipLines {
    private TooltipLines() {}

    /** The game's tooltip starts 12 px right of the pointer, its frame 4 px beyond its text (NeoForge's own margin). */
    public static final int OFFSET = 16;
    /** With less room than this right of the pointer, a tooltip is left where the game sets it: left of the pointer. */
    public static final int LEAST = 48;

    /** What the game breaks an item's tooltip lines to since 26.4 ({@code Tooltip.splitTooltip}). */
    public static final int VANILLA_WIDTH = 170;

    /** The room for a tooltip's text right of the pointer at {@code mouseX} on a screen {@code screenWidth} wide. */
    public static int room(int screenWidth, int mouseX) {
        return screenWidth - mouseX - OFFSET;
    }

    /** How wide a piece of text is in a style: the font's measure, or a test's. */
    @FunctionalInterface
    public interface Measure {
        int width(String text, Style style);
    }

    /**
     * Each text element of a tooltip wider than {@code room} broken into lines that fit it, in place; pictures (a
     * bundle's contents) are left as they are. Whether any was broken: none is when all fit, so a second pass does
     * nothing, nor with less room than {@link #LEAST}.
     */
    public static boolean fit(List<Either<FormattedText, TooltipComponent>> elements, int room, Measure measure) {
        if (room < LEAST) {
            return false;
        }
        boolean broke = false;
        for (int i = 0; i < elements.size(); i++) {
            Optional<FormattedText> text = elements.get(i).left();
            if (text.isEmpty() || width(text.get(), measure) <= room) {
                continue;
            }
            List<FormattedText> lines = lines(text.get(), room, measure);
            elements.remove(i);
            for (FormattedText line : lines) {
                elements.add(i++, Either.left(line));
            }
            i--;
            broke = true;
        }
        return broke;
    }

    /**
     * {@code lines} with each Japanese or Chinese one wider than {@link #VANILLA_WIDTH} broken to it between words, each
     * character in its own style ({@link #lines}), so the game finds nothing of it left to break; null when there is none.
     * Other languages the game breaks at spaces, and they are left to it.
     */
    public static @Nullable List<Component> breakForVanilla(List<Component> lines, Measure measure) {
        List<Component> out = null;
        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            if (width(line, measure) <= VANILLA_WIDTH || !CjkLines.needed(line.getString(Integer.MAX_VALUE))) {
                if (out != null) {
                    out.add(line);
                }
                continue;
            }
            if (out == null) {
                out = new ArrayList<>(lines.subList(0, i));
            }
            for (FormattedText piece : lines(line, VANILLA_WIDTH, measure)) {
                out.add(piece instanceof Component component ? component : Component.literal(piece.getString(Integer.MAX_VALUE)));
            }
        }
        return out;
    }

    /**
     * {@code lines} as they go to the game with {@code room} right of the pointer: each line wider than the room broken to
     * it ({@link #fit}), while the room is under the game's own {@link #VANILLA_WIDTH} and not under {@link #LEAST}; else
     * only {@link #breakForVanilla}'s. Null when nothing changes. Since 26.4 a slot's tooltip is drawn from lines the game
     * has already broken, with no GatherComponents asked of them, so they are broken to the room here, before it does (the
     * 26.4 review, 2026-12-09; as Nookworks' TooltipRoom#forRoom, baa9a2a2: one rule for the two).
     */
    public static @Nullable List<Component> forRoom(List<Component> lines, int room, Measure measure) {
        if (room < LEAST || room >= VANILLA_WIDTH) {
            return breakForVanilla(lines, measure);
        }
        List<Either<FormattedText, TooltipComponent>> elements = new ArrayList<>();
        for (Component line : lines) {
            elements.add(Either.left(line));
        }
        if (!fit(elements, room, measure)) {
            return null;
        }
        List<Component> out = new ArrayList<>();
        for (Either<FormattedText, TooltipComponent> element : elements) {
            element.ifLeft(text -> out.add(text instanceof Component component ? component : Component.literal(text.getString(Integer.MAX_VALUE))));
        }
        return out;
    }

    /**
     * {@link #forRoom} for an item's own tooltip lines, its name kept one line: the name's pieces joined by line breaks,
     * which the game's splitter keeps, the other lines broken as forRoom breaks them. Since 26.4 the creative screen puts
     * the tab's name (and in a search, the item's tags) second in the list and draws the first as the tooltip's title, so a
     * name broken into list lines had the tab's name drawn between its pieces (Nookworks found it in its own, V2,
     * 2026-12-10; its TooltipRoom#forItem, ffc494c6). Null when nothing changes.
     */
    public static @Nullable List<Component> forItem(List<Component> lines, int room, Measure measure) {
        if (lines.isEmpty()) {
            return null;
        }
        List<Component> name = forRoom(lines.subList(0, 1), room, measure);
        List<Component> rest = forRoom(lines.subList(1, lines.size()), room, measure);
        if (name == null && rest == null) {
            return null;
        }
        List<Component> out = new ArrayList<>();
        if (name == null) {
            out.add(lines.getFirst());
        } else {
            MutableComponent whole = Component.empty();
            for (int i = 0; i < name.size(); i++) {
                if (i > 0) {
                    whole.append("\n");
                }
                whole.append(name.get(i));
            }
            out.add(whole);
        }
        out.addAll(rest == null ? lines.subList(1, lines.size()) : rest);
        return out;
    }

    /** How wide {@code text} is, each run measured in its own style. */
    public static int width(FormattedText text, Measure measure) {
        int[] width = {0};
        text.visitUnbounded((style, part) -> {
            width[0] += measure.width(part, style);
            return Optional.empty();
        }, Style.EMPTY);
        return width[0];
    }

    /**
     * {@code text} in lines no wider than {@code width}: Japanese and Chinese between words, never before a closing mark
     * or a small kana ({@link CjkLines}, measured in the text's first style), anything else at its spaces, a word longer
     * than a line broken where the line runs out; a space where it is broken dropped, every other character kept in its
     * own style.
     */
    public static List<FormattedText> lines(FormattedText text, int width, Measure measure) {
        StringBuilder plain = new StringBuilder();
        List<Style> styles = new ArrayList<>();
        text.visitUnbounded((style, part) -> {
            plain.append(part);
            for (int k = 0; k < part.length(); k++) {
                styles.add(style);
            }
            return Optional.empty();
        }, Style.EMPTY);
        String all = plain.toString();
        Style first = styles.isEmpty() ? Style.EMPTY : styles.getFirst();
        List<String> pieces = CjkLines.needed(all) ? List.of(CjkLines.wrap(all, width, s -> measure.width(s, first)).split("\n", -1))
                : spaced(all, width, (from, to) -> width(all, styles, from, to, measure));
        List<FormattedText> lines = new ArrayList<>();
        int at = 0;
        for (String piece : pieces) {
            while (at < all.length() && !all.startsWith(piece, at) && (all.charAt(at) == ' ' || all.charAt(at) == '\n')) {
                at++; // the space or line break the line was broken at
            }
            if (!all.startsWith(piece, at)) {
                return List.of(text); // broken otherwise than read: left whole rather than garbled
            }
            lines.add(styled(all, styles, at, at + piece.length()));
            at += piece.length();
        }
        return lines;
    }

    /** How wide the characters {@code from} to {@code to} of {@code all} are, each run in its style. */
    private static int width(String all, List<Style> styles, int from, int to, Measure measure) {
        int width = 0;
        int start = from;
        for (int k = from + 1; k <= to; k++) {
            if (k == to || !styles.get(k).equals(styles.get(start))) {
                width += measure.width(all.substring(start, k), styles.get(start));
                start = k;
            }
        }
        return width;
    }

    /** How wide a span of the text being broken is: its characters {@code from} to {@code to}. */
    @FunctionalInterface
    private interface Span {
        int width(int from, int to);
    }

    /**
     * {@code text} broken at its spaces into lines no wider than {@code width}; a word wider than that alone is broken
     * where it runs out, a character at least to a line.
     */
    private static List<String> spaced(String text, int width, Span span) {
        List<String> lines = new ArrayList<>();
        int paragraph = 0;
        while (paragraph <= text.length()) {
            int end = text.indexOf('\n', paragraph);
            if (end < 0) {
                end = text.length();
            }
            int start = -1;
            int last = -1;
            int word = paragraph;
            while (word <= end) {
                int next = text.indexOf(' ', word);
                int wordEnd = next < 0 || next > end ? end : next;
                if (start < 0) {
                    start = word;
                    last = wordEnd;
                } else if (span.width(start, wordEnd) > width) {
                    lines.add(text.substring(start, last));
                    start = word;
                    last = wordEnd;
                } else {
                    last = wordEnd;
                }
                while (span.width(start, last) > width && text.offsetByCodePoints(start, 1) < last) {
                    int cut = text.offsetByCodePoints(start, 1);
                    while (cut < last && span.width(start, text.offsetByCodePoints(cut, 1)) <= width) {
                        cut = text.offsetByCodePoints(cut, 1);
                    }
                    lines.add(text.substring(start, cut));
                    start = cut;
                }
                word = wordEnd + 1;
            }
            lines.add(text.substring(start, last));
            paragraph = end + 1;
        }
        return lines;
    }

    /** The characters {@code from} to {@code to} of {@code all}, each run of one style a piece in that style. */
    private static FormattedText styled(String all, List<Style> styles, int from, int to) {
        MutableComponent line = Component.empty();
        int start = from;
        for (int k = from + 1; k <= to; k++) {
            if (k == to || !styles.get(k).equals(styles.get(start))) {
                line.append(Component.literal(all.substring(start, k)).setStyle(styles.get(start)));
                start = k;
            }
        }
        return line;
    }
}

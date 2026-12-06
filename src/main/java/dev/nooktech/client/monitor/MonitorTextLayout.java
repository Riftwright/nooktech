package dev.nooktech.client.monitor;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.monitor.MonitorSettings;
import dev.nooktech.monitor.MonitorSymbols;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Where a Monitor's text and sign go on its screen: worked out once for the world (MonitorRenderer) and for the preview on
 * the controller's screen (MonitorScreen), so the two always agree. In blocks, from the content's top-left corner.
 * <p>
 * The text's size is its line height ({@link MonitorSettings#size} quarter blocks); a sign beside it stands as tall as the
 * text (at least a line and a quarter), a sign alone three lines tall. The whole group is aligned left, centred or right
 * across the screen and centred up and down, inside a margin; if it is too big for the screen it is shrunk to fit,
 * never cut.
 */
public final class MonitorTextLayout {
    /** The game's font's line, in its units. */
    private static final float LINE = 9.0F;

    /** One line: its text, where its top-left goes, and the blocks one unit of the font takes. */
    public record Line(FormattedCharSequence text, float x, float y, float scale) {}

    /**
     * Where everything goes: the sign (a square, side 0 for none) and the lines; and the share of its set size the whole
     * is shown at - 1 as Size sets it, less where it was shrunk to fit the screen (the controller's screen says which).
     */
    public record Placed(int symbol, float symbolX, float symbolY, float symbolSize, List<Line> lines, float fit) {}

    /** The text and sign of {@code settings} laid out on content {@code width} x {@code height} blocks. */
    public static Placed layout(Font font, MonitorSettings settings, float width, float height) {
        List<FormattedCharSequence> texts = new ArrayList<>();
        for (String line : settings.shownLines()) {
            texts.add(Component.literal(line).getVisualOrderText());
        }
        boolean hasText = !texts.isEmpty();
        boolean hasSymbol = settings.symbol() != MonitorSymbols.NONE;
        float lineHeight = settings.size() * 0.25F;
        float unit = lineHeight / LINE;
        float textWidth = 0;
        for (FormattedCharSequence text : texts) {
            textWidth = Math.max(textWidth, font.width(text) * unit);
        }
        float textHeight = hasText ? (texts.size() * LINE - 2) * unit : 0;
        float symbol = !hasSymbol ? 0 : hasText ? Math.max(textHeight, lineHeight * 1.25F) : lineHeight * 3;
        float gap = hasSymbol && hasText ? symbol * 0.3F : 0;
        float groupWidth = symbol + gap + textWidth;
        float groupHeight = Math.max(symbol, textHeight);
        float margin = Math.min(width, height) * 0.07F;
        float roomWidth = Math.max(0.01F, width - margin * 2);
        float roomHeight = Math.max(0.01F, height - margin * 2);
        float fit = 1;
        if (groupWidth > 0 && groupHeight > 0) {
            fit = Math.min(1, Math.min(roomWidth / groupWidth, roomHeight / groupHeight));
        }
        unit *= fit;
        symbol *= fit;
        gap *= fit;
        textWidth *= fit;
        textHeight *= fit;
        groupWidth *= fit;
        groupHeight *= fit;
        float left = switch (settings.align()) {
            case MonitorSettings.LEFT -> margin;
            case MonitorSettings.RIGHT -> width - margin - groupWidth;
            default -> (width - groupWidth) / 2;
        };
        float top = (height - groupHeight) / 2;
        float textLeft = left + symbol + gap;
        float textTop = top + (groupHeight - textHeight) / 2;
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            float w = font.width(texts.get(i)) * unit;
            float x = switch (settings.align()) {
                case MonitorSettings.LEFT -> textLeft;
                case MonitorSettings.RIGHT -> textLeft + textWidth - w;
                default -> textLeft + (textWidth - w) / 2;
            };
            lines.add(new Line(texts.get(i), x, textTop + i * LINE * unit, unit));
        }
        return new Placed(settings.symbol(), left, top + (groupHeight - symbol) / 2, symbol, lines, fit);
    }

    /** One line of {@code text} centred on content {@code width} x {@code height} blocks, at most {@code lineHeight} tall. */
    public static Line centred(Font font, Component text, float width, float height, float lineHeight) {
        FormattedCharSequence seq = text.getVisualOrderText();
        float unit = lineHeight / LINE;
        float w = font.width(seq) * unit;
        float room = width * 0.86F;
        if (w > room && w > 0) {
            unit *= room / w;
            w = room;
        }
        return new Line(seq, (width - w) / 2, (height - (LINE - 2) * unit) / 2, unit);
    }

    private MonitorTextLayout() {}
}

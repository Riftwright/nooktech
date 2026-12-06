package dev.nooktech.client.monitor;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.machine.TecText;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * Where a Monitor's stock lines go on its screen: worked out once for the world (MonitorRenderer) and for the preview on
 * the controller's screen (MonitorScreen), so the two always agree. In blocks, from the content's top-left corner, y down.
 * <p>
 * Each line is a row: the item's icon at its left; its name, and at the right how many the network holds; under them a
 * bar. With a threshold set the bar measures the count against twice the threshold - the threshold at its middle, marked
 * - and the line is red while the count is under it; with none, against the largest count of the lines. The rows share
 * the screen's height, at most a seventh of its width each (a wide screen of two lines is not two giant ones), centred up
 * and down inside a margin. On a near-black ground, as a screen with nothing else on it is.
 */
public final class MonitorStockLayout {
    /** The game's font's line, in its units. */
    private static final float LINE = 9.0F;
    public static final int BACK = 0xFF0D1014;
    public static final int TEXT = 0xFFE6E8EA;
    public static final int LOW = 0xFFFF5A4A;
    public static final int TRACK = 0xFF262B31;
    public static final int FULL = 0xFF5FC46E;
    public static final int FULL_LOW = 0xFFE0473A;
    public static final int MARK = 0xFFB9C0C8;

    /** A filled box, from ({@code x0}, {@code y0}) at its top left to ({@code x1}, {@code y1}). */
    public record Box(float x0, float y0, float x1, float y1, int colour) {}

    /** An item's icon, centred on ({@code x}, {@code y}), {@code size} across. */
    public record Icon(ItemStack item, float x, float y, float size) {}

    /** Everything drawn: the boxes (the bars' pieces, none over another), the icons and the text. */
    public record Placed(List<Box> boxes, List<Icon> icons, List<MonitorTextLayout.Line> lines, List<Integer> colours) {}

    /** The stock {@code lines} laid out on content {@code width} x {@code height} blocks. */
    public static Placed layout(Font font, List<MonitorControllerBlockEntity.StockLine> lines, float width, float height) {
        List<Box> boxes = new ArrayList<>();
        List<Icon> icons = new ArrayList<>();
        List<MonitorTextLayout.Line> texts = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        int n = lines.size();
        if (n == 0) {
            return new Placed(boxes, icons, texts, colours);
        }
        long most = 1;
        for (MonitorControllerBlockEntity.StockLine line : lines) {
            most = Math.max(most, line.count());
        }
        float margin = Math.min(width, height) * 0.06F;
        float row = Math.min((height - margin * 2) / n, (width - margin * 2) / 7);
        float top = (height - row * n) / 2;
        float left = margin;
        float right = width - margin;
        float textLeft = left + row;
        float unit = row * 0.40F / (LINE - 2);
        for (int i = 0; i < n; i++) {
            MonitorControllerBlockEntity.StockLine line = lines.get(i);
            float rowTop = top + i * row;
            int colour = line.low() ? LOW : TEXT;
            icons.add(new Icon(line.item(), left + row * 0.42F, rowTop + row / 2, row * 0.74F));
            // the count at the right, the name in what is left before it, cut short with an ellipsis where it is too long
            String count = TecText.shortNumber(line.count()).getString();
            float countWidth = font.width(count) * unit;
            float textY = rowTop + row * 0.10F;
            texts.add(new MonitorTextLayout.Line(Component.literal(count).getVisualOrderText(), right - countWidth, textY, unit));
            colours.add(colour);
            float room = Math.max(0, right - textLeft - countWidth - row * 0.25F);
            texts.add(new MonitorTextLayout.Line(fitted(font, line.item().getHoverName(), room / unit), textLeft, textY, unit));
            colours.add(colour);
            // the bar under them
            float barTop = rowTop + row * 0.64F;
            float barBottom = barTop + row * 0.14F;
            double share = line.threshold() > 0 ? line.count() / (2.0 * line.threshold()) : line.count() / (double) most;
            bar(boxes, textLeft, right, barTop, barBottom, share, line.low(), line.threshold() > 0, Math.max(row * 0.02F, 0.004F), row * 0.05F);
        }
        return new Placed(boxes, icons, texts, colours);
    }

    /**
     * A bar from {@code left} to {@code right}, {@code top} to {@code bottom}: filled from the left by {@code share} of it
     * (green, or red when {@code low}), the grey track after the fill, and - when {@code marked} - the threshold's mark at
     * its middle, {@code half} each side of it and {@code out} over and under the bar. Added to {@code boxes} without one
     * overlapping another: the fill and track meet where the fill ends and stop either side of the mark, so the screen draws
     * them all in one plane (MonitorRenderer) without their fighting for a pixel - laid one over another there, the bars
     * flickered as the player moved. Public for tests.
     */
    public static void bar(List<Box> boxes, float left, float right, float top, float bottom, double share, boolean low, boolean marked,
            float half, float out) {
        float end = left + (float) Math.clamp(share, 0, 1) * (right - left);
        float markLeft = left + (right - left) / 2 - half;
        float markRight = markLeft + half * 2;
        int fill = low ? FULL_LOW : FULL;
        // the fill, then the track, each in the pieces either side of the mark
        span(boxes, left, end, top, bottom, fill, marked, markLeft, markRight);
        span(boxes, end, right, top, bottom, TRACK, marked, markLeft, markRight);
        if (marked) {
            boxes.add(new Box(markLeft, top - out, markRight, bottom + out, MARK));
        }
    }

    /** A box from {@code x0} to {@code x1}, less what of it the mark ({@code markLeft} to {@code markRight}) stands over. */
    private static void span(List<Box> boxes, float x0, float x1, float top, float bottom, int colour, boolean marked, float markLeft, float markRight) {
        if (!marked) {
            if (x1 > x0) {
                boxes.add(new Box(x0, top, x1, bottom, colour));
            }
            return;
        }
        if (Math.min(x1, markLeft) > x0) {
            boxes.add(new Box(x0, top, Math.min(x1, markLeft), bottom, colour));
        }
        if (x1 > Math.max(x0, markRight)) {
            boxes.add(new Box(Math.max(x0, markRight), top, x1, bottom, colour));
        }
    }

    /** {@code name} as fits in {@code room} font units: whole, or cut short with an ellipsis. */
    private static FormattedCharSequence fitted(Font font, Component name, float room) {
        // plain: the line's own colour (red under its threshold) over an item name's rarity colour
        String plain = name.getString();
        if (font.width(plain) <= room) {
            return Component.literal(plain).getVisualOrderText();
        }
        String ellipsis = "…";
        String cut = font.plainSubstrByWidth(plain, Math.max(0, (int) (room - font.width(ellipsis))));
        return Component.literal(cut + ellipsis).getVisualOrderText();
    }

    private MonitorStockLayout() {}
}

package dev.nooktech.compat.rei;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.nookworks.compat.jei.CjkLines;
import me.shedaniel.math.Point;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Text for the add-on's REI pages. REI gathers its pages on a thread of its own, where no font may measure (the first
 * Japanese letter not drawn before throws there, and REI then loses every information page - Nookworks' finding), so
 * nothing here is broken into lines before it is drawn: a recipe page's words as its widgets are made, an information
 * page's as it is first read on the render thread. Japanese and Chinese, which have no spaces, are broken between words
 * by Nookworks' CjkLines, as on JEI's pages (JeiText); the rest at its spaces.
 */
final class ReiText implements Component {
    /** The pages' text on REI's light panel - the dark grey JEI's pages are written in - and on its dark one, REI's own. */
    static final int TEXT = 0xFF404040;
    static final int SOFT = 0xFF505050;
    static final int ON_DARK = 0xFFBBBBBB;
    /** The width of an information page's text: REI's page, less its margins and scroll bar (as Nookworks' pages have it). */
    private static final int INFO_WIDTH = (int) (150 * 0.95) - 11;

    private final Component page;
    private Component fitted;

    /** An information page's text, fitted to REI's page when it is first read on the render thread. */
    ReiText(Component page) {
        this.page = page;
    }

    private Component text() {
        if (this.fitted == null && RenderSystem.isOnRenderThread()) {
            String text = this.page.getString();
            this.fitted = CjkLines.needed(text) ? Component.literal(CjkLines.wrap(text, INFO_WIDTH, Minecraft.getInstance().font::width))
                    : this.page;
        }
        return this.fitted != null ? this.fitted : this.page;
    }

    @Override
    public Style getStyle() {
        return this.text().getStyle();
    }

    @Override
    public ComponentContents getContents() {
        return this.text().getContents();
    }

    @Override
    public List<Component> getSiblings() {
        return this.text().getSiblings();
    }

    @Override
    public FormattedCharSequence getVisualOrderText() {
        return Language.getInstance().getVisualOrder(this);
    }

    /**
     * {@code paragraphs} as labels from ({@code x}, {@code y}) down, each broken into lines {@code width} wide, in
     * {@code colour} on the light panel; a paragraph of a colour of its own (a page's second, greyer line) a shade
     * softer. Called as a page's widgets are made, on the render thread.
     */
    static void labels(List<Widget> widgets, List<Component> paragraphs, int x, int y, int width, int colour) {
        Font font = Minecraft.getInstance().font;
        for (Component paragraph : paragraphs) {
            int light = paragraph.getStyle().getColor() != null ? SOFT : colour;
            for (Component line : lines(paragraph, width, font)) {
                widgets.add(Widgets.createLabel(new Point(x, y), line).leftAligned().noShadow().color(light, ON_DARK));
                y += font.lineHeight + 1;
            }
        }
    }

    /** {@code text} in lines {@code width} wide, its own colour left behind (a label has the panel's). */
    private static List<Component> lines(Component text, int width, Font font) {
        String plain = text.getString();
        if (font.width(plain) <= width) {
            return List.of(Component.literal(plain));
        }
        List<Component> lines = new ArrayList<>();
        if (CjkLines.needed(plain)) {
            for (String line : CjkLines.wrap(plain, width, font::width).split("\n")) {
                lines.add(Component.literal(line));
            }
        } else {
            // the game's own breaking, by its places in the text: the one call 26.3 and 26.4 spell alike
            font.getSplitter().splitLines(plain, width, Style.EMPTY, false, (style, from, to) -> lines.add(Component.literal(plain.substring(from, to))));
        }
        return lines;
    }
}

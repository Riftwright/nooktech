package dev.nooktech.compat.jei;

import java.util.ArrayList;
import java.util.List;

import dev.nookworks.compat.jei.CjkLines;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

/**
 * Text for the add-on's JEI pages. JEI breaks a line only at spaces, so Japanese and Chinese, which have none, were cut
 * mid-word with a hyphen: those are broken into lines here first, as Nookworks' pages are (its CjkLines), each keeping
 * the paragraph's style.
 */
final class JeiText {
    /** The pages' text, in the dark grey JEI writes its own in. */
    static final int TEXT = 0xFF404040;

    static List<FormattedText> lines(List<Component> paragraphs, int width) {
        List<FormattedText> lines = new ArrayList<>();
        for (Component paragraph : paragraphs) {
            String text = paragraph.getString();
            if (!CjkLines.needed(text)) {
                lines.add(paragraph);
                continue;
            }
            for (String line : CjkLines.wrap(text, width, Minecraft.getInstance().font::width).split("\n")) {
                lines.add(Component.literal(line).withStyle(paragraph.getStyle()));
            }
        }
        return lines;
    }

    private JeiText() {}
}

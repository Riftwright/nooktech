package dev.nooktech.client;

import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * A steel button whose words may be longer than it is - a block's or an enchantment's name, the game's own word in the
 * player's language: cut with an ellipsis there, where the plain one draws them out over both its sides (the review of
 * 2026-12-14). Words of our own are measured as the language files are made (tools/gen_lang.py's ROOMS) and never cut.
 */
public class FittedButton extends SteelButton {
    /** Kept clear between the words and the button's rim, on each side. */
    private static final int MARGIN = 2;

    public FittedButton(int x, int y, int width, int height, Component message, Runnable action) {
        super(x, y, width, height, message, action);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        Font font = Minecraft.getInstance().font;
        int room = this.getWidth() - 2 * MARGIN;
        if (font.width(this.getMessage()) <= room) {
            super.extractContents(g, mouseX, mouseY, a);
            return;
        }
        MachineStyle.button(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.active && this.isHoveredOrFocused(), this.active);
        MachineStyle.fitText(g, font, this.getMessage(), this.getX() + MARGIN, this.getY() + (this.getHeight() - 8) / 2, room,
                this.active ? MachineStyle.TEXT : MachineStyle.DIM, true);
    }
}

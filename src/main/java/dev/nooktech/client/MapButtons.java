package dev.nooktech.client;

import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * A chunk map's choices at once, the Chunk Loader's and the Quarry's alike, in their Settings tab under the redstone
 * mode, each named beside it (the user, 2026-11-14: 「調整タブに入れちゃえばよかったな」 - in the top bar they cut the titles
 * short): a small steel button showing a three by three grid of chunks, those it chooses filled - every one, none, the
 * chunks with a player's machine, every chunk but those - its hint on hover, read aloud by its name.
 */
final class MapButtons {
    static final String ON = "gui.nooktech.chunk_map.all_on";
    static final String OFF = "gui.nooktech.chunk_map.all_off";
    /** Each button's side, as the redstone button's. */
    static final int SIZE = 14;
    /** The filled cells' green, as the Chunk Loader's map edges a chunk it keeps. */
    private static final int FILLED = 0xFF6FE08A;
    /** All nine cells. */
    private static final int ALL = 0x1FF;
    /** The cells drawn as chunks holding a machine: three of the nine, spread. */
    private static final int MACHINE_CELLS = 1 | 1 << 5 | 1 << 7;

    private MapButtons() {}

    static SteelButton allOn(Runnable press) {
        return new Icon(ALL, Component.translatable(ON), press);
    }

    static SteelButton allOff(Runnable press) {
        return new Icon(0, Component.translatable(OFF), press);
    }

    /** Only the chunks with a machine: those cells filled. */
    static SteelButton withMachines(String key, Runnable press) {
        return new Icon(MACHINE_CELLS, Component.translatable(key), press);
    }

    /** Every chunk but those with a machine: the rest filled. */
    static SteelButton withoutMachines(String key, Runnable press) {
        return new Icon(ALL & ~MACHINE_CELLS, Component.translatable(key), press);
    }

    /** A steel button showing a three by three grid of chunks, the cells of {@code filled} (a bit each) filled, the rest empty. */
    private static final class Icon extends SteelButton {
        private final int filled;

        Icon(int filled, Component name, Runnable press) {
            super(0, 0, SIZE, SIZE, name, press);
            this.filled = filled;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            MachineStyle.button(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.active && this.isHoveredOrFocused(),
                    this.active);
            int left = this.getX() + (this.getWidth() - 11) / 2;
            int top = this.getY() + (this.getHeight() - 11) / 2;
            for (int cell = 0; cell < 9; cell++) {
                int x = left + cell % 3 * 4;
                int y = top + cell / 3 * 4;
                if ((this.filled >> cell & 1) != 0) {
                    g.fill(x, y, x + 3, y + 3, this.active ? FILLED : MachineStyle.DIM);
                } else {
                    int colour = this.active ? MachineStyle.TEXT : MachineStyle.DIM;
                    g.fill(x, y, x + 3, y + 1, colour);
                    g.fill(x, y + 2, x + 3, y + 3, colour);
                    g.fill(x, y + 1, x + 1, y + 2, colour);
                    g.fill(x + 2, y + 1, x + 3, y + 2, colour);
                }
            }
        }
    }
}

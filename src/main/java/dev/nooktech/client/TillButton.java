package dev.nooktech.client;

import java.util.function.BooleanSupplier;

import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The Planter's tilling, a row of its screen's Settings tab under the redstone mode (upgrade.PlanterTilling;
 * mixin.client.MachineScreenMixin): a small steel button, as the redstone button's and the chunk maps', showing three
 * furrows - earth with a sprout's green while it tills, bare outlines while it does not - its state in words beside it.
 */
public final class TillButton extends SteelButton {
    public static final String NAME = "gui.nooktech.planter.till";
    public static final String ON = "gui.nooktech.planter.till.on";
    public static final String OFF = "gui.nooktech.planter.till.off";
    public static final String TOOLTIP = "gui.nooktech.planter.till.tooltip";
    /** Its side, as the redstone button's. */
    public static final int SIZE = 14;
    private static final int EARTH = 0xFF9A6A3C;
    private static final int EARTH_DARK = 0xFF6E4726;
    private static final int SPROUT = 0xFF6FE08A;

    private final BooleanSupplier tilling;

    public TillButton(BooleanSupplier tilling, Runnable press) {
        super(0, 0, SIZE, SIZE, Component.translatable(NAME), press);
        this.tilling = tilling;
    }

    /** The row's words beside it: "Till: on" or "Till: off". */
    public Component label() {
        return Component.translatable(this.tilling.getAsBoolean() ? ON : OFF);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        MachineStyle.button(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.active && this.isHoveredOrFocused(),
                this.active);
        boolean on = this.tilling.getAsBoolean();
        int left = this.getX() + 3;
        int top = this.getY() + 3;
        for (int row = 0; row < 3; row++) {
            int y = top + row * 3;
            if (on) {
                g.fill(left, y, left + 8, y + 1, EARTH);
                g.fill(left, y + 1, left + 8, y + 2, EARTH_DARK);
                // a sprout on each furrow, set off row by row
                int x = left + 1 + (row % 2) * 2;
                g.fill(x, y - 1, x + 1, y, SPROUT);
                g.fill(x + 4, y - 1, x + 5, y, SPROUT);
            } else {
                g.fill(left, y, left + 8, y + 1, MachineStyle.DIM);
            }
        }
    }
}

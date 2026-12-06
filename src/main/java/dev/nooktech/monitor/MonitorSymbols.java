package dev.nooktech.monitor;

import java.util.List;

import net.minecraft.network.chat.Component;

/**
 * The signs a Monitor shows beside its text, or alone: drawn white by tools/textures/gen_tec_monitor.py into one sheet
 * ({@code textures/monitor/symbols.png}, four by four cells of {@link #CELL} pixels, in this order) and tinted the text's
 * colour where they are shown. Saved by their index: new ones go at the end.
 */
public final class MonitorSymbols {
    /** Each symbol's side in the sheet, in pixels. */
    public static final int CELL = 64;
    public static final int COLUMNS = 4;
    public static final int SHEET = CELL * COLUMNS;
    /** No symbol. */
    public static final int NONE = -1;

    public static final List<String> NAMES = List.of("arrow_up", "arrow_right", "arrow_down", "arrow_left", "exit", "warning", "no_entry",
            "power", "fire", "water", "recycle", "electricity", "info", "check", "cross", "music");

    public static int count() {
        return NAMES.size();
    }

    /** Symbol {@code index}'s name on the screen. */
    public static Component name(int index) {
        return index >= 0 && index < count() ? Component.translatable("gui.nooktech.monitor.symbol." + NAMES.get(index))
                : Component.translatable("gui.nooktech.monitor.symbol.none");
    }

    /** The left edge of symbol {@code index}'s cell in the sheet, in pixels. */
    public static int u(int index) {
        return index % COLUMNS * CELL;
    }

    /** The top edge of symbol {@code index}'s cell in the sheet, in pixels. */
    public static int v(int index) {
        return index / COLUMNS * CELL;
    }

    private MonitorSymbols() {}
}

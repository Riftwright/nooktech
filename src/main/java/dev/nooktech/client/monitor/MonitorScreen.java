package dev.nooktech.client.monitor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;

import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.client.TecScreen;
import dev.nooktech.machine.TecText;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import dev.nooktech.monitor.MonitorLayout;
import dev.nooktech.monitor.MonitorMenu;
import dev.nooktech.monitor.MonitorNetwork;
import dev.nooktech.monitor.MonitorPalette;
import dev.nooktech.monitor.MonitorSettings;
import dev.nooktech.monitor.MonitorSymbols;
import dev.nooktech.monitor.MonitorVisualizer;
import dev.nookworks.client.gui.DrawnSlot;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.RedstoneButton;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.client.gui.StepSlider;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The Monitor Controller's screen, in the add-on's machine look (Nookworks' MachineStyle): its power down the left; a
 * live preview of the screen it drives, at the screen's own shape, beside its size, draw and photo; the status under
 * them; then three pages, which are also what the screen shows - Photos (the nine photo places in a row, a poster faded in
 * each empty one, the one up now marked, how long each stays up, whole or filling; the inventory under them - or, while
 * the player carries a camera and its button is pressed, that camera's photos in its place, one clicked put on the
 * screen as it is, no print needed), Text &
 * Signs (four lines, the text's and the background's colour from sixteen, the size, the alignment, and a sign beside the
 * text or alone) and Stock (eight ghost slots in the photos' row, the line chosen marked, a button clearing it, and the
 * chosen line's threshold typed under them beside a button cycling what counts as its item - wear ignored, exact, the
 * item alone; the inventory under that, to pick the items from) and Visualizer (its five types, each a button drawn as a
 * small picture of itself, its eight colours and three grounds, and what sound is joined). Every change shows at
 * once in the preview and goes to the controller as it is made.
 * <p>
 * It is 236 high, so the whole of it shows in the 240 a 1280 x 720 window (or the game's own 854 x 480) leaves at the
 * automatic GUI scale: the bay and the status where every machine has them, the page buttons under them, then each page
 * packed to the same foot - three or two pixels between its rows, seven to the panel's rim.
 */
public class MonitorScreen extends AbstractContainerScreen<MonitorMenu> implements TabbedScreen {
    private static final int W = MonitorMenu.PANEL_W;
    private static final int H = MonitorMenu.INVENTORY_Y + 82;
    /** Nookworks' machine tabs, as every machine's screen: its redstone mode in Settings. */
    private ScreenTabs tabs;
    private static final int BAY_TOP = 16;
    private static final int BAY_BOTTOM = 76;
    private static final int ENERGY_X = 8;
    private static final int ICON_Y = BAY_TOP + 3;
    private static final int GAUGE_Y = ICON_Y + 10;
    private static final int GAUGE_H = BAY_BOTTOM - 3 - GAUGE_Y;
    /** The preview's room, inside its bezel: the bezel from the power icon's top to the gauge's foot. */
    private static final int PREVIEW_X = 24;
    private static final int PREVIEW_Y = 21;
    private static final int PREVIEW_W = 94;
    private static final int PREVIEW_H = 50;
    private static final int INFO_X = 124;
    private static final int INFO_W = W - 7 - INFO_X;
    private static final int STATUS_Y = 79;
    private static final int TAB_Y = 94;
    private static final int TAB_H = 12;
    /** The page buttons share the panel's width inside its rim (#tabEdges), two pixels between them. */
    private static final int TAB_LEFT = 7;
    private static final int TAB_ROOM = W - 14;
    private static final int TAB_GAP = 2;
    /** The room a page button keeps either side of its label. */
    private static final int TAB_PAD = 3;
    /** One page button to each mode, in the modes' order: photos, text, stock, visualizer. */
    private static final int TABS = MonitorSettings.MODES;
    private static final String[] TAB_KEYS = {"photos", "text", "stock", "visualizer"};
    // the photo page: the photo places (MonitorMenu.SLOT_Y), this row under them, the inventory
    private static final int ROW_Y = 129;
    private static final int INTERVAL_X = 40;
    private static final int INTERVAL_W = 50;
    private static final int FILL_X = 118;
    private static final int FILL_W = 51;
    // the camera button at the inventory label's right, and the camera's photos over the inventory: two rows of five
    private static final int CAMERA_W = 64;
    private static final int CAMERA_X = W - 7 - CAMERA_W;
    private static final int CAMERA_Y = MonitorMenu.INVENTORY_Y - 13;
    private static final int THUMB_W = 30;
    private static final int THUMB_H = 22;
    private static final int THUMB_GAP = 3;
    private static final int THUMBS_A_ROW = 5;
    private static final int THUMB_Y = MonitorMenu.INVENTORY_Y + 4;
    // the text page
    private static final int LINE_Y = 110;
    private static final int LINE_H = 11;
    private static final int LINE_PITCH = 12;
    private static final int SWATCH_X = 40;
    private static final int SWATCH = 8;
    private static final int TEXT_COLOUR_Y = 160;
    private static final int BACK_COLOUR_Y = 170;
    private static final int SIZE_Y = 181;
    private static final int SIZE_X = 40;
    private static final int SIZE_W = 60;
    private static final int ALIGN_X = 126;
    private static final int ALIGN_W = 13;
    private static final int SYMBOL_Y = 196;
    private static final int SYMBOL_W = 17;
    private static final int SYMBOL_H = 16;
    private static final int SYMBOLS_A_ROW = 9;
    // the stock page: its ghost slots in the photos' row, the clear button at its end, the threshold row under them - its
    // label, the box, and the chosen line's match button (StockMatch) to the right edge
    private static final int CLEAR_X = 151;
    private static final int THRESHOLD_X = 54;
    private static final int THRESHOLD_W = 48;
    private static final int MATCH_X = THRESHOLD_X + THRESHOLD_W + 4;
    private static final int MATCH_W = W - 7 - MATCH_X;
    // the visualizer page: a row of the types' buttons, the colours' chips, the grounds' chips, then a line saying what is
    // joined; its controls start further in than the text page's swatches, its row labels being longer words
    private static final int VIZ_X = 48;
    private static final int TYPE_Y = 112;
    private static final int TYPE_W = 22;
    private static final int TYPE_H = 16;
    private static final int TYPE_PITCH = TYPE_W + 2;
    private static final int VIZ_COLOUR_Y = 136;
    private static final int VIZ_BACK_Y = 156;
    private static final int CHIP = 12;
    private static final int SOURCES_Y = 176;

    private static final int BEZEL = 0xFF101114;
    private static final int MATTE = 0xFFE8E7E1;
    private static final int FIELD = 0xFF0C0E11;
    private static final int FIELD_EDGE = 0xFF2B2F35;
    private static final int SELECTED = 0xFFE2C27A;
    private static final int HOVER = 0xFFF2F2F2;

    private final EditBox[] lines = new EditBox[MonitorSettings.LINES];
    /** What it sent the controller and heard back: another player's settings shown as they come. */
    private final dev.nooktech.machine.Echo<MonitorSettings> echo;
    /** What an empty photo place shows faded, as every machine's empty slot shows what goes in it: a poster, rolled. */
    private final ItemStack poster = new ItemStack(ModItems.POSTER.get());
    private @Nullable StepSlider interval;
    private @Nullable StepSlider size;
    private @Nullable EditBox threshold;
    /** The stock line chosen: its threshold is the one typed, its slot marked; the clear button clears it. */
    private int chosen;
    /** The visualizer preview's shapes, laid out anew each frame. */
    private final VisualizerDraw.Quads quads = new VisualizerDraw.Quads();

    public MonitorScreen(MonitorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.echo = new dev.nooktech.machine.Echo<>(menu.settings());
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelY = MonitorMenu.INVENTORY_Y - 11;
    }

    private MonitorSettings settings() {
        return this.menu.settings();
    }

    private boolean photoPage() {
        return this.settings().mode() == MonitorSettings.PHOTOS;
    }

    private boolean stockPage() {
        return this.settings().mode() == MonitorSettings.STOCK;
    }

    private boolean textPage() {
        return this.settings().mode() == MonitorSettings.TEXT;
    }

    private boolean visualizerPage() {
        return this.settings().mode() == MonitorSettings.VISUALIZER;
    }

    private static Component tabLabel(int tab) {
        return Component.translatable("gui.nooktech.monitor.tab." + TAB_KEYS[tab]);
    }

    /**
     * Where the page buttons stand: button {@code i} from {@code edges[i]} to {@code edges[i + 1] - TAB_GAP}. Even widths
     * where every label fits one; otherwise each as wide as its label in this language, the room left shared out, so a
     * long word takes its room from the short ones before any label is cut.
     */
    private int[] tabEdges() {
        int room = TAB_ROOM - (TABS - 1) * TAB_GAP;
        int even = room / TABS;
        int[] wanted = new int[TABS];
        int total = 0;
        boolean fits = true;
        for (int tab = 0; tab < TABS; tab++) {
            wanted[tab] = this.font.width(tabLabel(tab)) + 2 * TAB_PAD;
            total += wanted[tab];
            fits &= wanted[tab] <= even;
        }
        int[] edges = new int[TABS + 1];
        edges[0] = TAB_LEFT;
        int given = 0;
        for (int tab = 0; tab < TABS; tab++) {
            int width;
            if (fits) {
                width = even + (tab < room % TABS ? 1 : 0);
            } else if (total <= room) {
                width = wanted[tab] + (room - total) / TABS + (tab < (room - total) % TABS ? 1 : 0);
            } else {
                width = tab == TABS - 1 ? room - given : wanted[tab] * room / total;
            }
            given += width;
            edges[tab + 1] = edges[tab] + width + TAB_GAP;
        }
        return edges;
    }

    /** The page button under the pointer; -1 for none. */
    private int tabAt(double mouseX, double mouseY) {
        int[] edges = this.tabEdges();
        for (int tab = 0; tab < TABS; tab++) {
            if (this.isHovering(edges[tab], TAB_Y, edges[tab + 1] - TAB_GAP - edges[tab], TAB_H, mouseX, mouseY)) {
                return tab;
            }
        }
        return -1;
    }

    /** The settings as just changed: shown at once, and sent to the controller. */
    private void send(MonitorSettings next) {
        if (next.equals(this.settings())) {
            return;
        }
        this.menu.setSettingsLocally(next);
        this.echo.sent(this.settings());
        ClientPacketDistributor.sendToServer(new MonitorNetwork.Settings(this.menu.containerId, this.settings()));
    }

    /**
     * The controller's settings as the client is told them (its block's update): one changed by another player at it is
     * shown, its boxes put right but for the one being typed in (the review of 2026-12-05: two at one controller, the
     * second's next click sent back the settings it opened with, over the first's).
     */
    @Override
    protected void containerTick() {
        super.containerTick();
        MonitorControllerBlockEntity controller = this.controller();
        if (controller == null) {
            return;
        }
        MonitorSettings shown = this.settings();
        MonitorSettings next = this.echo.tick(controller.settings(), shown);
        if (next.equals(shown)) {
            return;
        }
        this.menu.setSettingsLocally(next);
        for (int i = 0; i < this.lines.length; i++) {
            EditBox box = this.lines[i];
            if (box != null && !box.isFocused() && !box.getValue().equals(this.settings().lines().get(i))) {
                box.setValue(this.settings().lines().get(i));
            }
        }
        if (this.threshold != null && !this.threshold.isFocused()) {
            this.showThreshold();
        }
        this.showPage();
    }

    @Override
    public ScreenTabs tabs() {
        return this.tabs;
    }

    /** Where the screen stands, for JEI's drag onto a ghost slot. */
    public int left() {
        return this.leftPos;
    }

    public int top() {
        return this.topPos;
    }

    @Override
    protected void init() {
        super.init();
        this.tabs = new ScreenTabs(this, this.menu.tabs());
        this.tabs.addSetting(this.addRenderableWidget(new RedstoneButton(0, 0, this.menu::redstoneMode,
                () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, MonitorMenu.BUTTON_REDSTONE))),
                () -> Component.translatable(this.menu.redstoneMode().translationKey()));
        this.leftPos -= this.tabs.fit(this.children()); // an open tab kept inside a small window, before the rest is placed
        int x = this.leftPos;
        int y = this.topPos;
        for (int i = 0; i < MonitorSettings.LINES; i++) {
            int line = i;
            EditBox box = new EditBox(this.font, x + 19, y + LINE_Y + i * LINE_PITCH + 2, 147, LINE_H - 2,
                    Component.translatable("gui.nooktech.monitor.line", i + 1));
            box.setBordered(false);
            box.setMaxLength(MonitorSettings.MAX_CHARS);
            box.setTextColor(MachineStyle.TEXT);
            box.setTextColorUneditable(MachineStyle.DIM);
            box.setTextShadow(false);
            box.setValue(this.settings().lines().get(i));
            box.setHint(Component.translatable("gui.nooktech.monitor.line.hint"));
            box.setResponder(value -> this.send(this.settings().withLine(line, value)));
            this.lines[i] = this.addRenderableWidget(box);
        }
        this.interval = this.addRenderableWidget(new StepSlider(x + INTERVAL_X, y + ROW_Y, INTERVAL_W, MonitorSettings.INTERVAL_SECONDS.length,
                Component.translatable("gui.nooktech.monitor.interval"), () -> this.settings().interval(),
                step -> this.send(this.settings().withInterval(step))));
        this.size = this.addRenderableWidget(new StepSlider(x + SIZE_X, y + SIZE_Y, SIZE_W, MonitorSettings.MAX_SIZE,
                Component.translatable("gui.nooktech.monitor.size"), () -> this.settings().size() - 1,
                step -> this.send(this.settings().withSize(step + 1))));
        EditBox box = new EditBox(this.font, x + THRESHOLD_X + 4, y + ROW_Y + 2, THRESHOLD_W - 6, 10,
                Component.translatable("gui.nooktech.monitor.threshold"));
        box.setBordered(false);
        box.setMaxLength(String.valueOf(MonitorSettings.MAX_THRESHOLD).length());
        box.setTextColor(MachineStyle.TEXT);
        box.setTextShadow(false);
        box.setHint(Component.translatable("gui.nooktech.monitor.threshold.none"));
        // digits only: anything else typed or pasted is taken out again at once
        box.setResponder(text -> {
            String digits = text.replaceAll("[^0-9]", "");
            if (!digits.equals(text)) {
                box.setValue(digits);
                return;
            }
            if (!digits.isEmpty() && Long.parseLong(digits) > MonitorSettings.MAX_THRESHOLD) {
                box.setValue(String.valueOf(MonitorSettings.MAX_THRESHOLD)); // what is kept, not a higher figure (r21 review, T12-4)
                return;
            }
            this.thresholdTyped(text);
        });
        this.threshold = this.addRenderableWidget(box);
        this.showThreshold();
        this.showPage();
    }

    /** A threshold typed for the chosen line: an empty box is none (0). */
    private void thresholdTyped(String text) {
        int value;
        try {
            value = text.isEmpty() ? 0 : Integer.parseInt(text);
        } catch (NumberFormatException e) {
            value = MonitorSettings.MAX_THRESHOLD;
        }
        this.send(this.settings().withThreshold(this.chosen, value));
    }

    /** The box shows the chosen line's threshold (empty for none). */
    private void showThreshold() {
        if (this.threshold == null) {
            return;
        }
        int value = this.settings().threshold(this.chosen);
        String shown = value > 0 ? String.valueOf(value) : "";
        if (!shown.equals(this.threshold.getValue())) {
            this.threshold.setValue(shown);
        }
    }

    /** Shows the page the settings are on: its widgets and slots, the other's put away. */
    private void showPage() {
        boolean photos = this.photoPage();
        boolean stock = this.stockPage();
        boolean text = this.textPage();
        this.menu.photosShown = photos;
        this.menu.stockShown = stock;
        if (!photos) {
            this.menu.cameraShown = false;
        }
        for (EditBox box : this.lines) {
            box.setVisible(text);
            if (!text) {
                box.setFocused(false);
            }
        }
        if (this.interval != null) {
            this.interval.setVisible(photos);
        }
        if (this.size != null) {
            this.size.setVisible(text);
        }
        if (this.threshold != null) {
            this.threshold.setVisible(stock);
            if (!stock) {
                this.threshold.setFocused(false);
            }
        }
        if (this.getFocused() instanceof EditBox focused && !focused.isVisible()) {
            this.setFocused(null);
        }
    }

    // ---------------------------------------------------------------- drawing

    private MachineStatus.Tone tone() {
        return switch (this.menu.state()) {
            case ON -> MachineStatus.Tone.GOOD;
            case NO_POWER -> MachineStatus.Tone.BAD;
            case REDSTONE -> MachineStatus.Tone.QUIET;
            case NO_SCREEN -> MachineStatus.Tone.WARN;
        };
    }

    private Component statusLine() {
        return MonitorControllerBlockEntity.line(this.menu.state(), this.menu.rect(), this.menu.rate());
    }

    private @Nullable Component statusDetail() {
        return switch (this.menu.state()) {
            case NO_POWER -> Component.translatable("gui.nookworks.machine.status.no_power.detail", TecText.number(this.menu.rate()));
            case NO_SCREEN -> Component.translatable("gui.nooktech.monitor.status.no_screen.detail");
            default -> null;
        };
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        this.leftPos -= this.tabs.fit(this.children()); // first: all that follows is drawn from the left edge
        super.extractBackground(g);
        int x = this.leftPos;
        int y = this.topPos;
        this.tabs.extractBackground(g, mouseX, mouseY); // under the panel, which covers their inner edge
        MachineStyle.panel(g, x, y, this.imageWidth, this.imageHeight);
        MachineStyle.bay(g, x + 5, y + BAY_TOP, this.imageWidth - 10, BAY_BOTTOM - BAY_TOP);
        MachineStyle.icon(g, MachineStyle.Icon.ENERGY, x + ENERGY_X + 1, y + ICON_Y, this.menu.energy() <= 0);
        // framed red when empty, whatever the status line says (with no screen built it said so, the empty gauge left
        // unmarked), as every powered screen of both mods frames it (r21 review, L-gui14-6)
        MachineStyle.energy(g, x + ENERGY_X, y + GAUGE_Y, GAUGE_H, this.menu.energy(), this.menu.energyCapacity(),
                this.menu.state() == MonitorControllerBlockEntity.State.NO_POWER || this.menu.energy() <= 0 ? MachineStatus.Tone.BAD
                        : MachineStatus.Tone.GOOD);
        this.preview(g, x + PREVIEW_X, y + PREVIEW_Y, PREVIEW_W, PREVIEW_H, g.partialTicks());
        MachineStyle.display(g, x + 7, y + STATUS_Y, this.imageWidth - 14, 12, this.tone());
        int[] edges = this.tabEdges();
        int hovered = this.tabAt(mouseX, mouseY);
        for (int tab = 0; tab < TABS; tab++) {
            boolean selected = tab == this.settings().mode();
            MachineStyle.button(g, x + edges[tab], y + TAB_Y, edges[tab + 1] - TAB_GAP - edges[tab], TAB_H, !selected && hovered == tab, !selected);
        }
        if (this.photoPage()) {
            this.photoPageBackground(g, x, y, mouseX, mouseY);
        } else if (this.stockPage()) {
            this.stockPageBackground(g, x, y, mouseX, mouseY);
        } else if (this.visualizerPage()) {
            this.visualizerPageBackground(g, x, y, mouseX, mouseY);
        } else {
            this.textPageBackground(g, x, y, mouseX, mouseY);
        }
    }

    private void visualizerPageBackground(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        MonitorVisualizer look = this.settings().visualizer();
        for (int type = 0; type < MonitorVisualizer.TYPES; type++) {
            int bx = x + VIZ_X + type * TYPE_PITCH;
            boolean selected = look.type() == type;
            boolean hover = !selected && this.isHovering(VIZ_X + type * TYPE_PITCH, TYPE_Y, TYPE_W, TYPE_H, mouseX, mouseY);
            MachineStyle.button(g, bx, y + TYPE_Y, TYPE_W, TYPE_H, hover, !selected);
            typeIcon(g, type, bx, y + TYPE_Y, selected ? SELECTED : MachineStyle.TEXT);
        }
        this.swatches(g, x, y + VIZ_COLOUR_Y, VIZ_X, MonitorVisualizer.COLOURS, CHIP, MonitorVisualizer::colourArgb, look.colour(), mouseX, mouseY);
        this.swatches(g, x, y + VIZ_BACK_Y, VIZ_X, MonitorVisualizer.BACKS, CHIP, MonitorVisualizer::backArgb, look.back(), mouseX, mouseY);
    }

    /**
     * Type {@code type}'s button face: a picture of it a few pixels across, in the button at ({@code bx}, {@code by}) -
     * bars on a foot, bars over their fainter reflection, thin lines about a middle, a disc ringed with ticks, dots fading
     * as they fall.
     */
    private static void typeIcon(GuiGraphicsExtractor g, int type, int bx, int by, int colour) {
        int faint = colour & 0xFFFFFF | 0x80 << 24;
        switch (type) {
            case MonitorVisualizer.MIRROR -> {
                int[] up = {4, 7, 5, 6, 3};
                for (int i = 0; i < up.length; i++) {
                    int lx = bx + 4 + i * 3;
                    g.fill(lx, by + 9 - up[i], lx + 2, by + 9, colour);
                    g.fill(lx, by + 10, lx + 2, by + 10 + (up[i] + 1) / 2, faint);
                }
            }
            case MonitorVisualizer.LINES -> {
                int[] half = {1, 2, 4, 5, 5, 5, 4, 2, 1};
                for (int i = 0; i < half.length; i++) {
                    int lx = bx + 3 + i * 2;
                    g.fill(lx, by + 8 - half[i], lx + 1, by + 8 + half[i], colour);
                }
            }
            case MonitorVisualizer.DISC -> {
                int cx = bx + TYPE_W / 2;
                int cy = by + TYPE_H / 2;
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dy = -3; dy <= 3; dy++) {
                        int d = dx * dx + dy * dy;
                        if (d >= 4 && d < 9) {
                            g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, colour);
                        }
                    }
                }
                for (int k = 0; k < 8; k++) {
                    double angle = Math.PI / 4 * k;
                    for (int r = 4; r <= 5; r++) {
                        int tx = cx + (int) Math.round(Math.cos(angle) * r);
                        int ty = cy + (int) Math.round(Math.sin(angle) * r);
                        g.fill(tx, ty, tx + 1, ty + 1, colour);
                    }
                }
            }
            case MonitorVisualizer.FALL -> {
                // the newest row at the top, the rows under it older and fainter
                int[][] rows = {{1, 1, 0, 1, 1}, {1, 0, 1, 1, 0}, {0, 1, 0, 1, 0}};
                int[] alpha = {0xFF, 0xA0, 0x60};
                for (int row = 0; row < rows.length; row++) {
                    int dot = colour & 0xFFFFFF | alpha[row] << 24;
                    for (int c = 0; c < rows[row].length; c++) {
                        if (rows[row][c] != 0) {
                            int lx = bx + 4 + c * 3;
                            int ly = by + 3 + row * 4;
                            g.fill(lx, ly, lx + 2, ly + 2, dot);
                        }
                    }
                }
            }
            default -> {
                int[] heights = {5, 9, 7, 11, 6};
                for (int i = 0; i < heights.length; i++) {
                    int lx = bx + 4 + i * 3;
                    g.fill(lx, by + 13 - heights[i], lx + 2, by + 13, colour);
                }
            }
        }
    }

    /** The visualizer type button under the pointer; -1 for none. */
    private int typeAt(double mouseX, double mouseY) {
        for (int type = 0; type < MonitorVisualizer.TYPES; type++) {
            if (this.isHovering(VIZ_X + type * TYPE_PITCH, TYPE_Y, TYPE_W, TYPE_H, mouseX, mouseY)) {
                return type;
            }
        }
        return -1;
    }

    /** Whether any sound is joined to the controller for its visualizer: a jukebox or a note block. */
    private boolean sourcesJoined() {
        MonitorControllerBlockEntity controller = this.controller();
        return controller != null && controller.jukeboxCount() + controller.noteCount() > 0;
    }

    private void stockPageBackground(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        // the inventory framed as every screen's slots are; the stock items as filters, as Nookworks' Sorter draws its own
        for (Slot slot : this.menu.slots) {
            if (!slot.isActive()) {
                continue;
            }
            if (slot.index >= MonitorMenu.STOCK_SLOT) {
                MachineStyle.filterSlot(g, x + slot.x - 1, y + slot.y - 1);
            } else {
                MachineStyle.slot(g, x + slot.x - 1, y + slot.y - 1);
            }
        }
        Slot chosen = this.menu.slots.get(MonitorMenu.STOCK_SLOT + this.chosen);
        g.outline(x + chosen.x - 1, y + chosen.y - 1, 18, 18, SELECTED);
        boolean filled = !this.menu.stockItem(this.chosen).isEmpty();
        boolean hover = filled && this.isHovering(CLEAR_X, MonitorMenu.SLOT_Y - 1, 18, 18, mouseX, mouseY);
        MachineStyle.button(g, x + CLEAR_X, y + MonitorMenu.SLOT_Y - 1, 18, 18, hover, filled);
        int colour = filled ? MachineStyle.TEXT : MachineStyle.DIM;
        for (int d = 0; d < 7; d++) {
            // a cross: clears the chosen line
            g.fill(x + CLEAR_X + 5 + d, y + MonitorMenu.SLOT_Y + 4 + d, x + CLEAR_X + 6 + d, y + MonitorMenu.SLOT_Y + 5 + d, colour);
            g.fill(x + CLEAR_X + 11 - d, y + MonitorMenu.SLOT_Y + 4 + d, x + CLEAR_X + 12 - d, y + MonitorMenu.SLOT_Y + 5 + d, colour);
        }
        MachineStyle.well(g, x + THRESHOLD_X, y + ROW_Y, THRESHOLD_W, 13);
        MachineStyle.button(g, x + MATCH_X, y + ROW_Y, MATCH_W, 13, this.isHovering(MATCH_X, ROW_Y, MATCH_W, 13, mouseX, mouseY), true);
    }

    private void photoPageBackground(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        // the photo places and the player's inventory, framed as every screen's slots are
        for (Slot slot : this.menu.slots) {
            if (slot.isActive()) {
                MachineStyle.slot(g, x + slot.x - 1, y + slot.y - 1);
            }
        }
        // the photo up now: its frame's edge in brass, inside the frame (its neighbours' frames touch it)
        int up = this.menu.slideSlot();
        if (up >= 0 && up < MonitorControllerBlockEntity.SLOTS && this.menu.state() == MonitorControllerBlockEntity.State.ON) {
            Slot slot = this.menu.slots.get(up);
            g.outline(x + slot.x - 1, y + slot.y - 1, 18, 18, SELECTED);
        }
        boolean hover = this.isHovering(FILL_X, ROW_Y, FILL_W, 12, mouseX, mouseY);
        MachineStyle.button(g, x + FILL_X, y + ROW_Y, FILL_W, 12, hover, true);
        List<Integer> camera = this.cameraPhotos();
        if (!camera.isEmpty() || this.menu.cameraShown) {
            MachineStyle.button(g, x + CAMERA_X, y + CAMERA_Y, CAMERA_W, 11, this.isHovering(CAMERA_X, CAMERA_Y, CAMERA_W, 11, mouseX, mouseY),
                    !this.menu.cameraShown);
        }
        if (this.menu.cameraShown) {
            for (int i = 0; i < camera.size(); i++) {
                int tx = x + this.thumbX(i);
                int ty = y + this.thumbY(i);
                int photo = camera.get(i);
                g.fill(tx - 1, ty - 1, tx + THUMB_W + 1, ty + THUMB_H + 1, FIELD_EDGE);
                g.fill(tx, ty, tx + THUMB_W, ty + THUMB_H, MonitorRenderer.EMPTY);
                Identifier texture = MonitorRenderer.picture(photo);
                if (texture != null) {
                    this.photo(g, texture, true, tx, ty, THUMB_W, THUMB_H);
                }
                boolean shown = this.onScreen(photo);
                if (shown) {
                    g.fill(tx, ty, tx + THUMB_W, ty + THUMB_H, 0x88000000);
                    g.outline(tx - 1, ty - 1, THUMB_W + 2, THUMB_H + 2, SELECTED);
                } else if (this.isHovering(this.thumbX(i), this.thumbY(i), THUMB_W, THUMB_H, mouseX, mouseY)) {
                    g.outline(tx - 1, ty - 1, THUMB_W + 2, THUMB_H + 2, HOVER);
                }
            }
        }
    }

    /** The photos in the cameras the player carries, as the controller counts them (its camera buttons). */
    private List<Integer> cameraPhotos() {
        return this.minecraft == null || this.minecraft.player == null ? List.of() : MonitorControllerBlockEntity.cameraPhotos(this.minecraft.player);
    }

    private boolean onScreen(int photo) {
        for (int i = 0; i < MonitorControllerBlockEntity.SLOTS; i++) {
            if (MonitorControllerBlockEntity.photoOf(this.menu.slots.get(i).getItem()) == photo) {
                return true;
            }
        }
        return false;
    }

    private int thumbX(int i) {
        return 8 + (i % THUMBS_A_ROW) * (THUMB_W + THUMB_GAP);
    }

    private int thumbY(int i) {
        return THUMB_Y + (i / THUMBS_A_ROW) * (THUMB_H + THUMB_GAP + 10);
    }

    /** The camera photo under the mouse, its place in the list; -1 for none. */
    private int thumbAt(double mouseX, double mouseY, int count) {
        for (int i = 0; i < count; i++) {
            if (this.isHovering(this.thumbX(i), this.thumbY(i), THUMB_W, THUMB_H, mouseX, mouseY)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * An empty photo place shows a poster faded in it, so the row reads as the photos' and not a fourth row of the
     * inventory; on hover it says it takes a photo print (#tooltip). Since 26.4 every slot is a widget of its own, drawn
     * here as Nookworks draws its own (its DrawnSlot), from the panel's corner.
     */
    @Override
    protected void updateSlotWidgets() {
        this.setSlotWidgets(DrawnSlot.all(this, this::drawSlot));
    }

    private void drawSlot(GuiGraphicsExtractor g, DrawnSlot drawn) {
        Slot slot = drawn.slot();
        if (slot.index < MonitorControllerBlockEntity.SLOTS && !slot.hasItem() && this.photoPage()) {
            MachineStyle.ghost(g, this.poster, slot.x, slot.y);
            return;
        }
        drawn.drawItem(g);
    }

    private void textPageBackground(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        MonitorSettings s = this.settings();
        for (int i = 0; i < MonitorSettings.LINES; i++) {
            int top = y + LINE_Y + i * LINE_PITCH;
            g.fill(x + 7, top - 1, x + 169, top + LINE_H, FIELD_EDGE);
            g.fill(x + 8, top, x + 168, top + LINE_H - 1, FIELD);
            g.fill(x + 16, top, x + 17, top + LINE_H - 1, FIELD_EDGE);
        }
        this.swatches(g, x, y + TEXT_COLOUR_Y, SWATCH_X, MonitorPalette.SIZE, SWATCH, MonitorPalette::argb, s.textColour(), mouseX, mouseY);
        this.swatches(g, x, y + BACK_COLOUR_Y, SWATCH_X, MonitorPalette.SIZE, SWATCH, MonitorPalette::argb, s.backColour(), mouseX, mouseY);
        for (int align = 0; align < 3; align++) {
            int bx = x + ALIGN_X + align * (ALIGN_W + 2);
            boolean selected = s.align() == align;
            boolean hover = !selected && this.isHovering(ALIGN_X + align * (ALIGN_W + 2), SIZE_Y, ALIGN_W, 12, mouseX, mouseY);
            MachineStyle.button(g, bx, y + SIZE_Y, ALIGN_W, 12, hover, !selected);
            int colour = selected ? SELECTED : MachineStyle.TEXT;
            for (int row = 0; row < 4; row++) {
                int len = row % 2 == 0 ? 7 : 4;
                int lx = switch (align) {
                    case MonitorSettings.LEFT -> bx + 3;
                    case MonitorSettings.RIGHT -> bx + ALIGN_W - 3 - len;
                    default -> bx + (ALIGN_W - len) / 2;
                };
                g.fill(lx, y + SIZE_Y + 3 + row * 2, lx + len, y + SIZE_Y + 4 + row * 2, colour);
            }
        }
        for (int cell = 0; cell <= MonitorSymbols.count(); cell++) {
            int symbol = cell - 1;
            int cx = symbolX(cell);
            int cy = SYMBOL_Y + cell / SYMBOLS_A_ROW * (SYMBOL_H + 1);
            boolean selected = s.symbol() == symbol;
            boolean hover = !selected && this.isHovering(cx, cy, SYMBOL_W, SYMBOL_H, mouseX, mouseY);
            MachineStyle.button(g, x + cx, y + cy, SYMBOL_W, SYMBOL_H, hover, !selected);
            int colour = selected ? SELECTED : MachineStyle.TEXT;
            if (symbol == MonitorSymbols.NONE) {
                // nothing: an empty square, struck through
                int sx = x + cx + 4;
                int sy = y + cy + 3;
                g.outline(sx, sy, 9, 9, colour);
                for (int d = 0; d < 9; d++) {
                    g.fill(sx + d, sy + 8 - d, sx + d + 1, sy + 9 - d, colour);
                }
            } else {
                this.symbol(g, symbol, x + cx + 2.5F, y + cy + 2, 12, colour);
            }
        }
    }

    private static int symbolX(int cell) {
        return 8 + cell % SYMBOLS_A_ROW * (SYMBOL_W + 1);
    }

    /**
     * A row of {@code count} colours from {@code left}, each a chip {@code size} square in the bezel: lit along its top
     * and left edge in its own colour brought a third of the way to white, so every chip reads as one - black too, a step
     * from the bezel round it (the panel's one lit grey would have read as a shadow on the pale chips). The text page's
     * sixteen dyes and the visualizer's own colours and grounds are each such a row.
     */
    private void swatches(GuiGraphicsExtractor g, int x, int top, int left, int count, int size, IntUnaryOperator colours, int chosen, int mouseX,
            int mouseY) {
        for (int i = 0; i < count; i++) {
            int sx = x + left + i * size;
            int colour = colours.applyAsInt(i);
            g.fill(sx, top, sx + size, top + size, BEZEL);
            g.fill(sx + 1, top + 1, sx + size - 1, top + size - 1, colour);
            int lit = lit(colour);
            g.fill(sx + 1, top + 1, sx + size - 1, top + 2, lit);
            g.fill(sx + 1, top + 2, sx + 2, top + size - 1, lit);
        }
        int sx = x + left + chosen * size;
        g.outline(sx - 1, top - 1, size + 2, size + 2, SELECTED);
        int hovered = this.swatchAt(mouseX, mouseY, top - this.topPos, left, count, size);
        if (hovered >= 0 && hovered != chosen) {
            g.outline(x + left + hovered * size, top, size, size, HOVER);
        }
    }

    /** {@code argb} lit: each channel a third of the way (seven twentieths) to white. */
    static int lit(int argb) {
        int r = argb >> 16 & 0xFF;
        int gr = argb >> 8 & 0xFF;
        int b = argb & 0xFF;
        return 0xFF000000 | (r + (255 - r) * 7 / 20) << 16 | (gr + (255 - gr) * 7 / 20) << 8 | (b + (255 - b) * 7 / 20);
    }

    /** Symbol {@code symbol} drawn {@code side} pixels square at ({@code x}, {@code y}) in {@code colour}. */
    private void symbol(GuiGraphicsExtractor g, int symbol, float x, float y, float side, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(side / MonitorSymbols.CELL, side / MonitorSymbols.CELL);
        g.blit(GuiPipeline.TEXTURED, MonitorRenderer.SYMBOLS, 0, 0, MonitorSymbols.u(symbol), MonitorSymbols.v(symbol), MonitorSymbols.CELL,
                MonitorSymbols.CELL, MonitorSymbols.SHEET, MonitorSymbols.SHEET, colour);
        g.pose().popMatrix();
    }

    /**
     * The screen as it will show, at its own shape in the room given: its frame, and inside it the photo up now (or the
     * first) whole or filling, or the text and sign on their background, or the visualizer moving to the sound - drawn as
     * the world draws them (MonitorTextLayout, VisualizerDraw). With no screen, a dashed outline where one would be.
     */
    private void preview(GuiGraphicsExtractor g, int left, int top, int room, int roomHeight, float partialTick) {
        g.fill(left - 2, top - 2, left + room + 2, top + roomHeight + 2, BEZEL);
        MonitorLayout.Rect rect = this.menu.rect();
        if (rect.isNone()) {
            for (int i = 0; i < room; i += 4) {
                g.fill(left + i, top + 3, left + i + 2, top + 4, FIELD_EDGE);
                g.fill(left + i, top + roomHeight - 4, left + i + 2, top + roomHeight - 3, FIELD_EDGE);
            }
            for (int i = 0; i < roomHeight; i += 4) {
                g.fill(left + 3, top + i, left + 4, top + i + 2, FIELD_EDGE);
                g.fill(left + room - 4, top + i, left + room - 3, top + i + 2, FIELD_EDGE);
            }
            Component none = Component.translatable("gui.nooktech.monitor.no_screen");
            MachineStyle.fitText(g, this.font, none, left + Math.max(6, (room - this.font.width(none)) / 2), top + roomHeight / 2 - 4, room - 12,
                    MachineStyle.DIM, false);
            return;
        }
        float scale = Math.min((float) room / rect.width(), (float) roomHeight / rect.height());
        int pw = Math.max(2, Math.round(rect.width() * scale));
        int ph = Math.max(2, Math.round(rect.height() * scale));
        int px = left + (room - pw) / 2;
        int py = top + (roomHeight - ph) / 2;
        g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFF2A2C31);
        g.enableScissor(px, py, px + pw, py + ph);
        MonitorSettings s = this.settings();
        if (s.mode() == MonitorSettings.STOCK) {
            g.fill(px, py, px + pw, py + ph, MonitorStockLayout.BACK);
            List<MonitorControllerBlockEntity.StockLine> lines = this.previewStock();
            MonitorControllerBlockEntity controller = this.controller();
            String hint = controller == null || !controller.stockJoined() ? "gui.nooktech.monitor.screen.stock_not_joined"
                    : lines.isEmpty() ? "gui.nooktech.monitor.screen.no_stock" : null;
            if (hint != null) {
                MonitorTextLayout.Line line = MonitorTextLayout.centred(this.font, Component.translatable(hint), pw, ph, Math.min(9.0F, ph * 0.18F));
                this.line(g, line, px, py, 1, MonitorRenderer.EMPTY_TEXT);
            } else {
                MonitorStockLayout.Placed placed = MonitorStockLayout.layout(this.font, lines, rect.width(), rect.height());
                for (MonitorStockLayout.Box box : placed.boxes()) {
                    g.fill(Math.round(px + box.x0() * scale), Math.round(py + box.y0() * scale), Math.max(Math.round(px + box.x0() * scale) + 1,
                            Math.round(px + box.x1() * scale)), Math.max(Math.round(py + box.y0() * scale) + 1, Math.round(py + box.y1() * scale)),
                            box.colour());
                }
                for (int i = 0; i < placed.lines().size(); i++) {
                    this.line(g, placed.lines().get(i), px, py, scale, placed.colours().get(i));
                }
                for (MonitorStockLayout.Icon icon : placed.icons()) {
                    float side = icon.size() * scale;
                    g.pose().pushMatrix();
                    g.pose().translate(px + icon.x() * scale - side / 2, py + icon.y() * scale - side / 2);
                    g.pose().scale(side / 16.0F, side / 16.0F);
                    g.fakeItem(icon.item(), 0, 0);
                    g.pose().popMatrix();
                }
            }
        } else if (s.mode() == MonitorSettings.PHOTOS) {
            int photo = this.previewPhoto();
            g.fill(px, py, px + pw, py + ph, photo > 0 ? MonitorRenderer.LETTERBOX : MonitorRenderer.EMPTY);
            Identifier texture = photo > 0 ? MonitorRenderer.picture(photo) : null;
            if (texture != null) {
                this.photo(g, texture, s.fill(), px, py, pw, ph);
            } else if (photo <= 0) {
                MonitorTextLayout.Line hint = MonitorTextLayout.centred(this.font, Component.translatable("gui.nooktech.monitor.screen.no_photos"),
                        pw, ph, Math.min(9.0F, ph * 0.18F));
                this.line(g, hint, px, py, 1, MonitorRenderer.EMPTY_TEXT);
            }
        } else if (s.mode() == MonitorSettings.VISUALIZER) {
            MonitorControllerBlockEntity controller = this.controller();
            if (controller == null || !this.sourcesJoined()) {
                // nothing joined: its ground alone, and what is missing, as the world's screen shows it - or, the screen off,
                // that nothing is listened for until it is on (the controller's count stays nought while it is off)
                g.fill(px, py, px + pw, py + ph, MonitorVisualizer.backArgb(s.visualizer().back()));
                String missing = MonitorVisualizer.sourcesKeys(false, controller != null && !controller.isOn())[2];
                MonitorTextLayout.Line hint = MonitorTextLayout.centred(this.font, Component.translatable(missing),
                        pw, ph, Math.min(9.0F, ph * 0.18F));
                this.line(g, hint, px, py, 1, MonitorRenderer.EMPTY_TEXT);
            } else {
                Level level = controller.getLevel();
                // the world's screen's clock for the falling type (MonitorRenderer): within the hour, the partial tick kept
                double seconds = level == null ? 0 : (level.getGameTime() % 72000L + partialTick) / 20.0;
                this.quads.clear();
                VisualizerDraw.layout(this.quads, s.visualizer(), rect.width(), rect.height(),
                        VisualizerClient.levelsOf(controller, partialTick), seconds);
                // each plane over the one before it, as the world stacks them: the ground, the shapes, the cuts across the bars
                for (int plane = VisualizerDraw.GROUND; plane <= VisualizerDraw.CUTS; plane++) {
                    for (int quad = 0; quad < this.quads.count(); quad++) {
                        if (this.quads.plane(quad) == plane) {
                            shape(g, this.quads, quad, px, py + ph, scale);
                        }
                    }
                }
            }
        } else {
            g.fill(px, py, px + pw, py + ph, MonitorPalette.argb(s.backColour()));
            MonitorTextLayout.Placed placed = MonitorTextLayout.layout(this.font, s, rect.width(), rect.height());
            int colour = MonitorPalette.argb(s.textColour());
            if (placed.symbolSize() > 0) {
                this.symbol(g, placed.symbol(), px + placed.symbolX() * scale, py + placed.symbolY() * scale, placed.symbolSize() * scale, colour);
            }
            for (MonitorTextLayout.Line line : placed.lines()) {
                this.line(g, line, px, py, scale, colour);
            }
        }
        g.disableScissor();
        if (this.menu.state() != MonitorControllerBlockEntity.State.ON) {
            // off, the screen itself is plain white: the preview says so with a veil and a word in its corner
            g.fill(px, py, px + pw, py + ph, 0x99E8E7E1);
            Component off = Component.translatable("gui.nooktech.monitor.off");
            g.fill(px, py + ph - 10, px + this.font.width(off) + 4, py + ph, MATTE);
            g.text(this.font, off, px + 2, py + ph - 9, 0xFF3A3D42, false);
        }
    }

    /**
     * Visualizer quad {@code quad} drawn in the preview, its layout's bottom-left corner at ({@code left}, {@code foot})
     * and {@code scale} pixels to a block (the layout's y runs up, the screen's down). An upright box is a fill to whole
     * pixels, a vertical gradient where its foot and top differ; a shape at least a pixel each way, so thin lines show at
     * this size, while the cuts across the bars may round away where the bars are too small to be cut. The disc's slanted
     * quads are filled through a matrix mapping a unit square onto them.
     */
    private static void shape(GuiGraphicsExtractor g, VisualizerDraw.Quads q, int quad, float left, float foot, float scale) {
        float ax = left + q.x(quad, 0) * scale;
        float ay = foot - q.y(quad, 0) * scale;
        float bx = left + q.x(quad, 1) * scale;
        float by = foot - q.y(quad, 1) * scale;
        float cx = left + q.x(quad, 2) * scale;
        float cy = foot - q.y(quad, 2) * scale;
        float dx = left + q.x(quad, 3) * scale;
        float dy = foot - q.y(quad, 3) * scale;
        int c0 = q.colour(quad, 0);
        int c1 = q.colour(quad, 1);
        int c2 = q.colour(quad, 2);
        int c3 = q.colour(quad, 3);
        if (q.x(quad, 0) == q.x(quad, 3) && q.y(quad, 0) == q.y(quad, 1) && q.x(quad, 1) == q.x(quad, 2) && q.y(quad, 3) == q.y(quad, 2)) {
            boolean min = q.plane(quad) != VisualizerDraw.CUTS;
            int x0 = Math.round(Math.min(ax, bx));
            int x1 = Math.round(Math.max(ax, bx));
            int y0 = Math.round(Math.min(ay, dy));
            int y1 = Math.round(Math.max(ay, dy));
            if (min) {
                x1 = Math.max(x1, x0 + 1);
                y1 = Math.max(y1, y0 + 1);
            } else if (x1 <= x0 || y1 <= y0) {
                return;
            }
            int high = dy < ay ? c3 : c0;
            int low = dy < ay ? c0 : c3;
            if (high == low) {
                g.fill(x0, y0, x1, y1, low);
            } else {
                g.fillGradient(x0, y0, x1, y1, high, low);
            }
            return;
        }
        // the colours run between one pair of opposite edges: from edge A-D to edge B-C, or from A-B to D-C
        boolean acrossAB = c0 != c1;
        if (Math.abs(ax + cx - bx - dx) < 0.25F && Math.abs(ay + cy - by - dy) < 0.25F) {
            // a parallelogram (the disc's bars): one fill covers it exactly
            if (acrossAB) {
                parallelogram(g, ax, ay, bx - ax, by - ay, dx - ax, dy - ay, c0, c1);
            } else {
                parallelogram(g, ax, ay, dx - ax, dy - ay, bx - ax, by - ay, c0, c3);
            }
            return;
        }
        // any other four-sided shape (the disc's ring pieces): the halves either side of B-D, each as the parallelogram
        // on its two edges, which overshoots the shape only by a sliver as narrow as the ring piece's two ends differ
        if (acrossAB) {
            parallelogram(g, ax, ay, bx - ax, by - ay, dx - ax, dy - ay, c0, c1);
            parallelogram(g, cx, cy, dx - cx, dy - cy, bx - cx, by - cy, c2, c3);
        } else {
            parallelogram(g, ax, ay, dx - ax, dy - ay, bx - ax, by - ay, c0, c3);
            parallelogram(g, cx, cy, bx - cx, by - cy, dx - cx, dy - cy, c2, c1);
        }
    }

    /**
     * The parallelogram from ({@code ox}, {@code oy}) along ({@code gx}, {@code gy}) and ({@code ex}, {@code ey}), its
     * colour {@code from} at the origin's edge running to {@code to} along the first: a unit square's gradient fill, set
     * onto it by the pose (turned the same way round as the screen's own, so nothing is drawn face away).
     */
    private static void parallelogram(GuiGraphicsExtractor g, float ox, float oy, float gx, float gy, float ex, float ey, int from, int to) {
        if (ex * gy - ey * gx < 0) {
            ox += ex;
            oy += ey;
            ex = -ex;
            ey = -ey;
        }
        if (ex * gy - ey * gx < 1.0E-4F) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().mul(new Matrix3x2f(ex, ey, gx, gy, ox, oy));
        if (from == to) {
            g.fill(0, 0, 1, 1, from);
        } else {
            g.fillGradient(0, 0, 1, 1, from, to);
        }
        g.pose().popMatrix();
    }

    /** The controller the screen is of, as the client has it (its counts, as it was told them); null if it is not here. */
    private @Nullable MonitorControllerBlockEntity controller() {
        return this.minecraft.level != null && this.minecraft.level.getBlockEntity(this.menu.pos()) instanceof MonitorControllerBlockEntity c ? c : null;
    }

    /**
     * The stock lines as the preview shows them: the items and thresholds as set on this screen (shown at once), the
     * counts as the controller last told the client.
     */
    private List<MonitorControllerBlockEntity.StockLine> previewStock() {
        MonitorControllerBlockEntity controller = this.controller();
        List<MonitorControllerBlockEntity.StockLine> lines = new ArrayList<>();
        for (int i = 0; i < MonitorSettings.STOCK_LINES; i++) {
            ItemStack item = this.menu.stockItem(i);
            if (item.isEmpty()) {
                continue;
            }
            long count = controller == null ? 0 : controller.stockCount(i);
            int threshold = this.settings().threshold(i);
            lines.add(new MonitorControllerBlockEntity.StockLine(i, item, count, threshold, threshold > 0 && count < threshold));
        }
        return lines;
    }

    /** The photo the preview shows: the one up now, or the first in its places. */
    private int previewPhoto() {
        int up = this.menu.slideSlot();
        if (up >= 0) {
            int photo = MonitorControllerBlockEntity.photoOf(this.menu.slots.get(up).getItem());
            if (photo > 0) {
                return photo;
            }
        }
        for (int i = 0; i < MonitorControllerBlockEntity.SLOTS; i++) {
            int photo = MonitorControllerBlockEntity.photoOf(this.menu.slots.get(i).getItem());
            if (photo > 0) {
                return photo;
            }
        }
        return 0;
    }

    private void photo(GuiGraphicsExtractor g, Identifier texture, boolean fill, int px, int py, int pw, int ph) {
        float aspect = 4.0F / 3.0F;
        if (fill) {
            float u = 0;
            float v = 0;
            if ((float) pw / ph > aspect) {
                v = (1 - ((float) ph / pw) * aspect) / 2;
            } else {
                u = (1 - ((float) pw / ph) / aspect) / 2;
            }
            g.blit(texture, px, py, px + pw, py + ph, u, 1 - u, v, 1 - v);
            return;
        }
        int w = Math.round(Math.min(pw, ph * aspect));
        int h = Math.round(w / aspect);
        int x = px + (pw - w) / 2;
        int y = py + (ph - h) / 2;
        g.blit(texture, x, y, x + w, y + h, 0, 1, 0, 1);
    }

    private void line(GuiGraphicsExtractor g, MonitorTextLayout.Line line, float px, float py, float scale, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(px + line.x() * scale, py + line.y() * scale);
        g.pose().scale(line.scale() * scale, line.scale() * scale);
        g.text(this.font, line.text(), 0, 0, colour, false);
        g.pose().popMatrix();
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        MachineStyle.fitText(g, this.font, this.title, this.titleLabelX, this.titleLabelY, this.imageWidth - 8 - this.titleLabelX, MachineStyle.TITLE, true);
        MachineStyle.fitText(g, this.font, this.statusLine(), 18, STATUS_Y + 2, this.imageWidth - 32, MachineStyle.toneColour(this.tone()), false);
        // the figures beside the preview: the screen's size, then the page's own - the power and which photo is up of how
        // many; or the lines shown of four and the share of Size they are shown at, in amber where shrunk to fit (there
        // the power and the panel count only repeated the status line under it and the size multiplied out)
        String k = "gui.nooktech.monitor.";
        MonitorLayout.Rect rect = this.menu.rect();
        Component screen = rect.isNone() ? Component.literal("-") : Component.translatable(k + "size_of", rect.width(), rect.height());
        int percent = this.textPage() ? this.scalePercent() : -1;
        MonitorControllerBlockEntity controller = this.controller();
        boolean joined = controller != null && controller.stockJoined();
        List<MonitorControllerBlockEntity.StockLine> stock = this.stockPage() ? this.previewStock() : List.of();
        long low = stock.stream().filter(MonitorControllerBlockEntity.StockLine::low).count();
        Component[][] rows = this.photoPage() ? new Component[][] {
            {Component.translatable(k + "screen"), screen},
            {Component.translatable(k + "power"), Component.translatable(k + "rate", TecText.number(this.menu.rate()))},
            {Component.translatable(k + "photo"), this.photoCount()},
        } : this.stockPage() ? new Component[][] {
            {Component.translatable(k + "screen"), screen},
            {Component.translatable(k + "stock_lines"), Component.translatable(k + "of", stock.size(), MonitorSettings.STOCK_LINES)},
            {Component.translatable(k + "network"), joined ? Component.translatable(k + "containers", controller.stockContainers())
                    : Component.translatable(k + "not_joined")},
        } : this.visualizerPage() ? new Component[][] {
            {Component.translatable(k + "screen"), screen},
            {Component.translatable(k + "visualizer.type"), MonitorVisualizer.typeName(this.settings().visualizer().type())},
            {Component.translatable(k + "visualizer.colour"), MonitorVisualizer.colourName(this.settings().visualizer().colour())},
        } : new Component[][] {
            {Component.translatable(k + "screen"), screen},
            {Component.translatable(k + "lines"), Component.translatable(k + "of", this.settings().shownLines().size(), MonitorSettings.LINES)},
            {Component.translatable(k + "scale"), percent < 0 ? Component.literal("-") : Component.literal(percent + "%")},
        };
        for (int i = 0; i < rows.length; i++) {
            int ry = PREVIEW_Y - 1 + i * 18;
            boolean warn = i == 2 && (percent >= 0 && percent < 100 || this.stockPage() && !joined);
            MachineStyle.fitText(g, this.font, rows[i][0], INFO_X, ry, INFO_W, MachineStyle.DIM, false);
            MachineStyle.fitText(g, this.font, rows[i][1], INFO_X, ry + 9, INFO_W,
                    warn ? MachineStyle.toneColour(MachineStatus.Tone.WARN) : i == 1 && low > 0 ? MachineStyle.toneColour(MachineStatus.Tone.BAD)
                            : MachineStyle.TEXT, false);
        }
        int[] edges = this.tabEdges();
        for (int tab = 0; tab < TABS; tab++) {
            boolean selected = tab == this.settings().mode();
            Component label = tabLabel(tab);
            int room = edges[tab + 1] - TAB_GAP - edges[tab] - 2 * TAB_PAD;
            int width = Math.min(this.font.width(label), room);
            MachineStyle.fitText(g, this.font, label, edges[tab] + TAB_PAD + (room - width) / 2, TAB_Y + 2, room,
                    selected ? MachineStyle.TITLE : MachineStyle.TEXT, false);
        }
        if (this.photoPage()) {
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.monitor.interval"), 8, ROW_Y + 2, INTERVAL_X - 10,
                    MachineStyle.DIM, false);
            int seconds = MonitorSettings.INTERVAL_SECONDS[this.interval != null ? this.interval.shown() : this.settings().interval()];
            g.text(this.font, Component.translatable("gui.nooktech.monitor.seconds", seconds), INTERVAL_X + INTERVAL_W + 4, ROW_Y + 2,
                    MachineStyle.TEXT, false);
            Component fill = Component.translatable(this.settings().fill() ? "gui.nooktech.monitor.fill" : "gui.nooktech.monitor.fit");
            int width = Math.min(this.font.width(fill), FILL_W - 6);
            MachineStyle.fitText(g, this.font, fill, FILL_X + (FILL_W - width) / 2, ROW_Y + 2, FILL_W - 6, MachineStyle.TEXT, false);
            List<Integer> camera = this.cameraPhotos();
            if (!camera.isEmpty() || this.menu.cameraShown) {
                Component button = Component.translatable(this.menu.cameraShown ? "gui.nooktech.monitor.camera.close" : "gui.nooktech.monitor.camera");
                int bw = Math.min(this.font.width(button), CAMERA_W - 6);
                MachineStyle.fitText(g, this.font, button, CAMERA_X + (CAMERA_W - bw) / 2, CAMERA_Y + 2, CAMERA_W - 6,
                        this.menu.cameraShown ? MachineStyle.TITLE : MachineStyle.TEXT, false);
            }
            if (this.menu.cameraShown) {
                MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.monitor.camera.title"), this.inventoryLabelX,
                        this.inventoryLabelY, CAMERA_X - 4 - this.inventoryLabelX, MachineStyle.DIM, false);
                for (int i = 0; i < camera.size(); i++) {
                    if (this.onScreen(camera.get(i))) {
                        Component on = Component.translatable("gui.nooktech.monitor.camera.on");
                        int ow = Math.min(this.font.width(on), THUMB_W + 2);
                        MachineStyle.fitText(g, this.font, on, this.thumbX(i) + (THUMB_W - ow) / 2, this.thumbY(i) + THUMB_H + 2, THUMB_W + 2,
                                SELECTED, false);
                    }
                }
                if (camera.isEmpty()) {
                    MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.monitor.camera.none"), 8, THUMB_Y + 4, this.imageWidth - 16,
                            MachineStyle.DIM, false);
                }
            } else {
                MachineStyle.fitText(g, this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
                        camera.isEmpty() ? this.imageWidth - 16 : CAMERA_X - 4 - this.inventoryLabelX, MachineStyle.DIM, false);
            }
        } else if (this.stockPage()) {
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.monitor.threshold"), 8, ROW_Y + 2, THRESHOLD_X - 10,
                    MachineStyle.DIM, false);
            Component match = this.settings().match(this.chosen).label();
            int width = Math.min(this.font.width(match), MATCH_W - 4);
            MachineStyle.fitText(g, this.font, match, MATCH_X + (MATCH_W - width) / 2, ROW_Y + 3, MATCH_W - 4, MachineStyle.TEXT, false);
            g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, MachineStyle.DIM, false);
        } else if (this.visualizerPage()) {
            String v = k + "visualizer.";
            MachineStyle.fitText(g, this.font, Component.translatable(v + "type"), 8, TYPE_Y + 4, VIZ_X - 10, MachineStyle.DIM, false);
            MachineStyle.fitText(g, this.font, Component.translatable(v + "colour"), 8, VIZ_COLOUR_Y + 2, VIZ_X - 10, MachineStyle.DIM, false);
            MachineStyle.fitText(g, this.font, Component.translatable(v + "back"), 8, VIZ_BACK_Y + 2, VIZ_X - 10, MachineStyle.DIM, false);
            // what sound is joined: the counts, or that there is none in the warning's amber, as the stock page's network;
            // with the screen off the controller listens for nothing, so it says that, quietly, not that nothing is joined
            MonitorControllerBlockEntity joinedTo = this.controller();
            boolean off = joinedTo != null && !joinedTo.isOn();
            String[] keys = MonitorVisualizer.sourcesKeys(this.sourcesJoined() && joinedTo != null, off);
            Component sources = !off && this.sourcesJoined() && joinedTo != null
                    ? Component.translatable(keys[0], joinedTo.jukeboxCount(), joinedTo.noteCount())
                    : Component.translatable(keys[0]);
            MachineStyle.fitText(g, this.font, sources, 8, SOURCES_Y, this.imageWidth - 16,
                    off ? MachineStyle.DIM : this.sourcesJoined() ? MachineStyle.TEXT : MachineStyle.toneColour(MachineStatus.Tone.WARN), false);
            // under it, quietly: how to join a source, or - with some joined, or the screen off (what is joined then unknown:
            // not told to join what may be joined already) - which of them the screen shows
            Component detail = Component.translatable(keys[1]);
            int detailY = SOURCES_Y + 12;
            for (FormattedCharSequence line : TecScreen.wrap(this.font, detail, this.imageWidth - 16)) {
                g.text(this.font, line, 8, detailY, MachineStyle.DIM, false);
                detailY += 10;
            }
        } else {
            for (int i = 0; i < MonitorSettings.LINES; i++) {
                g.text(this.font, String.valueOf(i + 1), 10, LINE_Y + i * LINE_PITCH + 2, MachineStyle.DIM, false);
            }
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.monitor.text_colour"), 8, TEXT_COLOUR_Y, SWATCH_X - 10,
                    MachineStyle.DIM, false);
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.monitor.back_colour"), 8, BACK_COLOUR_Y, SWATCH_X - 10,
                    MachineStyle.DIM, false);
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.monitor.size"), 8, SIZE_Y + 2, SIZE_X - 10, MachineStyle.DIM,
                    false);
            int size = this.size != null ? this.size.shown() + 1 : this.settings().size();
            g.text(this.font, String.valueOf(size), SIZE_X + SIZE_W + 4, SIZE_Y + 2, MachineStyle.TEXT, false);
        }
    }

    /**
     * The share of Size, in percent, the text page's text and sign are shown at, as the preview and the wall lay them out:
     * 100 as set, less where they are shrunk to fit the screen (never shown as 100 then); -1 with no screen or nothing
     * to show.
     */
    private int scalePercent() {
        MonitorLayout.Rect rect = this.menu.rect();
        MonitorSettings s = this.settings();
        if (rect.isNone() || s.shownLines().isEmpty() && s.symbol() == MonitorSymbols.NONE) {
            return -1;
        }
        float fit = MonitorTextLayout.layout(this.font, s, rect.width(), rect.height()).fit();
        return fit >= 1 ? 100 : Math.min(99, Math.round(fit * 100));
    }

    private Component photoCount() {
        int count = 0;
        for (int i = 0; i < MonitorControllerBlockEntity.SLOTS; i++) {
            if (MonitorControllerBlockEntity.photoOf(this.menu.slots.get(i).getItem()) > 0) {
                count++;
            }
        }
        if (count == 0) {
            return Component.literal("-");
        }
        int up = this.menu.slideSlot();
        int place = 0;
        for (int i = 0; i <= up && i < MonitorControllerBlockEntity.SLOTS; i++) {
            if (MonitorControllerBlockEntity.photoOf(this.menu.slots.get(i).getItem()) > 0) {
                place++;
            }
        }
        return Component.translatable("gui.nooktech.monitor.of", Math.max(1, place), count);
    }

    /** The screen's own tooltips are set before the slots' (the first one set is the one shown), as Nookworks' screens'. */
    @Override
    protected void extractSlots(GuiGraphicsExtractor g) {
        this.extractTooltip(g, g.mouseX(), g.mouseY());
        super.extractSlots(g);
    }

    /** A widget before the slots lying round it (Nookworks' DrawnSlot#widgetFirst), as up to 26.3. */
    @Override
    public Optional<GuiEventListener> getChildAt(double x, double y) {
        return DrawnSlot.widgetFirst(this.children(), x, y);
    }

    private void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>(this.tabs.tooltip(mouseX, mouseY)); // the tabs' own first
        if (lines.isEmpty()) {
            this.tooltip(lines, mouseX, mouseY);
        }
        if (!lines.isEmpty() && this.menu.getCarried().isEmpty()) {
            this.tooltip(g, lines, mouseX, mouseY);
        }
    }

    /**
     * {@code lines} as a tooltip, each wrapped at {@link TecScreen#TOOLTIP_W} as the machine screens' are: Chinese,
     * Japanese and Korean between the characters they may break between, never mid-word (TecScreen#wrap).
     */
    private void tooltip(GuiGraphicsExtractor g, List<Component> lines, int mouseX, int mouseY) {
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) {
            wrapped.addAll(TecScreen.wrap(this.font, line, TecScreen.TOOLTIP_W));
        }
        g.setTooltipForNextFrame(this.font, wrapped, mouseX, mouseY);
    }

    private void tooltip(List<Component> lines, int mouseX, int mouseY) {
        String k = "gui.nooktech.monitor.";
        if (this.isHovering(7, STATUS_Y, this.imageWidth - 14, 12, mouseX, mouseY)) {
            // as the machines' screens: only where there is more to say, or the line is cut short
            Component detail = this.statusDetail();
            if (detail != null || this.font.width(this.statusLine()) > this.imageWidth - 32) {
                lines.add(this.statusLine());
            }
            if (detail != null) {
                lines.add(detail.copy().withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        if (this.isHovering(ENERGY_X, ICON_Y, 10, GAUGE_Y + GAUGE_H - ICON_Y, mouseX, mouseY)) {
            lines.add(Component.translatable(k + "energy", TecText.number(this.menu.energy()), TecText.number(this.menu.energyCapacity())));
            lines.add(Component.translatable(k + "energy.tooltip", TecText.number(MonitorControllerBlockEntity.cost(1))).withStyle(ChatFormatting.GRAY));
            return;
        }
        if (this.isHovering(PREVIEW_X - 2, PREVIEW_Y - 2, PREVIEW_W + 4, PREVIEW_H + 4, mouseX, mouseY)) {
            return; // the preview says nothing over itself: a tooltip there hid what it shows (the user, 2026-11-25)
        }
        if (this.isHovering(INFO_X, PREVIEW_Y - 1, INFO_W, 18, mouseX, mouseY)) {
            lines.add(Component.translatable(k + "screen.tooltip", MonitorLayout.MAX_WIDTH, MonitorLayout.MAX_HEIGHT));
            return;
        }
        int tab = this.tabAt(mouseX, mouseY);
        if (tab >= 0) {
            // a tab is its label: said again on hover only where the label is cut short
            int[] edges = this.tabEdges();
            if (this.font.width(tabLabel(tab)) > edges[tab + 1] - TAB_GAP - edges[tab] - 2 * TAB_PAD) {
                lines.add(tabLabel(tab));
            }
            return;
        }
        if (this.visualizerPage()) {
            int type = this.typeAt(mouseX, mouseY);
            if (type >= 0) {
                lines.add(MonitorVisualizer.typeName(type));
                return;
            }
            int colour = this.swatchAt(mouseX, mouseY, VIZ_COLOUR_Y, VIZ_X, MonitorVisualizer.COLOURS, CHIP);
            if (colour >= 0) {
                lines.add(MonitorVisualizer.colourName(colour));
                return;
            }
            int back = this.swatchAt(mouseX, mouseY, VIZ_BACK_Y, VIZ_X, MonitorVisualizer.BACKS, CHIP);
            if (back >= 0) {
                lines.add(MonitorVisualizer.backName(back));
            }
            return;
        }
        if (this.stockPage()) {
            if (this.getRawHoveredSlot() != null && this.getRawHoveredSlot().index >= MonitorMenu.STOCK_SLOT && !this.getRawHoveredSlot().hasItem()) {
                lines.add(Component.translatable(k + "stock_slot", this.getRawHoveredSlot().index - MonitorMenu.STOCK_SLOT + 1));
                lines.add(Component.translatable(k + "stock_slot.tooltip").withStyle(ChatFormatting.GRAY));
                return;
            }
            if (this.isHovering(CLEAR_X, MonitorMenu.SLOT_Y - 1, 18, 18, mouseX, mouseY)) {
                lines.add(Component.translatable(k + "stock_clear", this.chosen + 1));
                return;
            }
            if (this.isHovering(8, ROW_Y, THRESHOLD_X + THRESHOLD_W - 8, 13, mouseX, mouseY)) {
                lines.add(Component.translatable(k + "threshold.tooltip", this.chosen + 1));
                return;
            }
            if (this.isHovering(MATCH_X, ROW_Y, MATCH_W, 13, mouseX, mouseY)) {
                dev.nooktech.storage.StockMatch match = this.settings().match(this.chosen);
                lines.add(Component.translatable(k + "stock_line", this.chosen + 1).append(": ").append(match.label()));
                lines.add(match.description().copy().withStyle(ChatFormatting.GRAY)); // a button: no "click to change"
                return;
            }
            return;
        }
        if (this.photoPage()) {
            if (this.getRawHoveredSlot() != null && this.getRawHoveredSlot().index < MonitorControllerBlockEntity.SLOTS && !this.getRawHoveredSlot().hasItem()) {
                lines.add(Component.translatable(k + "slot"));
                lines.add(Component.translatable(k + "slot.tooltip").withStyle(ChatFormatting.GRAY));
                return;
            }
            if (this.getRawHoveredSlot() != null && this.getRawHoveredSlot().index < MonitorControllerBlockEntity.SLOTS
                    && MonitorControllerBlockEntity.isScreenCopy(this.getRawHoveredSlot().getItem())) {
                lines.add(Component.translatable(k + "camera.copy"));
                lines.add(Component.translatable(k + "camera.copy.tooltip").withStyle(ChatFormatting.GRAY));
                return;
            }
            return;
        }
        int swatch = this.swatchAt(mouseX, mouseY, TEXT_COLOUR_Y, SWATCH_X, MonitorPalette.SIZE, SWATCH);
        if (swatch >= 0) {
            lines.add(Component.translatable(k + "text_colour.tooltip", MonitorPalette.name(swatch)));
            return;
        }
        swatch = this.swatchAt(mouseX, mouseY, BACK_COLOUR_Y, SWATCH_X, MonitorPalette.SIZE, SWATCH);
        if (swatch >= 0) {
            lines.add(Component.translatable(k + "back_colour.tooltip", MonitorPalette.name(swatch)));
            return;
        }
        int align = this.alignAt(mouseX, mouseY);
        if (align >= 0) {
            lines.add(Component.translatable(k + "align." + (align == MonitorSettings.LEFT ? "left" : align == MonitorSettings.RIGHT ? "right" : "centre")));
            return;
        }
        int cell = this.symbolAt(mouseX, mouseY);
        if (cell >= 0) {
            lines.add(MonitorSymbols.name(cell - 1)); // its name alone: where it goes, the preview shows
        }
    }

    // ---------------------------------------------------------------- input

    /** The chip under the pointer in a row of {@code count}, {@code size} square from ({@code left}, {@code top}); -1 off it. */
    private int swatchAt(double mouseX, double mouseY, int top, int left, int count, int size) {
        double mx = mouseX - this.leftPos - left;
        double my = mouseY - this.topPos - top;
        if (mx < 0 || my < 0 || my >= size || mx >= size * count) {
            return -1;
        }
        return (int) (mx / size);
    }

    private int alignAt(double mouseX, double mouseY) {
        for (int align = 0; align < 3; align++) {
            if (this.isHovering(ALIGN_X + align * (ALIGN_W + 2), SIZE_Y, ALIGN_W, 12, mouseX, mouseY)) {
                return align;
            }
        }
        return -1;
    }

    /** The cell of the symbol picker under the pointer: 0 for none, then each symbol; -1 off it. */
    private int symbolAt(double mouseX, double mouseY) {
        for (int cell = 0; cell <= MonitorSymbols.count(); cell++) {
            int cy = SYMBOL_Y + cell / SYMBOLS_A_ROW * (SYMBOL_H + 1);
            if (this.isHovering(symbolX(cell), cy, SYMBOL_W, SYMBOL_H, mouseX, mouseY)) {
                return cell;
            }
        }
        return -1;
    }

    private void click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
    }

    /** A click on a tab is no click outside the screen: it throws nothing. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY) {
        return super.hasClickedOutside(mouseX, mouseY) && !this.tabs.inside(mouseX, mouseY);
    }

    /**
     * The wheel over the stock page's figure moves it one, as over the Coordinate Transporter's numbers; at nought, none.
     * Over a stock line's ghost or a photo's screen copy it stops here (GhostSlots#keepsWheel).
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.threshold != null && this.threshold.isVisible() && scrollY != 0
                && this.isHovering(THRESHOLD_X, ROW_Y, THRESHOLD_W, 13, mouseX, mouseY)) {
            int value = this.settings().threshold(this.chosen) + (scrollY > 0 ? 1 : -1);
            this.send(this.settings().withThreshold(this.chosen, Math.max(0, Math.min(MonitorSettings.MAX_THRESHOLD, value))));
            this.showThreshold();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
                || dev.nooktech.GhostSlots.keepsWheel(this.menu, this.minecraft.player, slot -> this.isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY));
    }

    /** Whether the mouse's press was on a tab: its release is not the slots' either, as on the machines' screens (TecScreen#mouseReleased). */
    private boolean tabPressed;

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.tabPressed) {
            this.tabPressed = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        this.tabPressed = this.tabs.mouseClicked(event);
        if (this.tabPressed) {
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            double mx = event.x();
            double my = event.y();
            // a click off the box typed in takes the typing from it (the review of 2026-12-05: a stock line's match
            // button pressed, the threshold box kept it - E did not close the screen and Backspace took the threshold)
            if (this.getFocused() instanceof EditBox typing && !typing.isMouseOver(mx, my)) {
                typing.setFocused(false);
                this.setFocused(null);
            }
            int tab = this.tabAt(mx, my);
            if (tab >= 0) {
                int mode = tab; // the tabs in the modes' order: photos, text, stock, visualizer
                if (this.settings().mode() != mode) {
                    this.send(this.settings().withMode(mode));
                    this.showPage();
                    this.click();
                }
                return true;
            }
            if (this.photoPage()) {
                if (this.isHovering(FILL_X, ROW_Y, FILL_W, 12, mx, my)) {
                    this.send(this.settings().withFill(!this.settings().fill()));
                    this.click();
                    return true;
                }
                List<Integer> camera = this.cameraPhotos();
                if ((!camera.isEmpty() || this.menu.cameraShown) && this.isHovering(CAMERA_X, CAMERA_Y, CAMERA_W, 11, mx, my)) {
                    this.menu.cameraShown = !this.menu.cameraShown;
                    this.click();
                    return true;
                }
                int thumb = this.menu.cameraShown ? this.thumbAt(mx, my, camera.size()) : -1;
                if (thumb >= 0) {
                    if (!this.onScreen(camera.get(thumb))) {
                        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, MonitorMenu.BUTTON_CAMERA + thumb);
                        this.click();
                    }
                    return true;
                }
            } else if (this.stockPage()) {
                if (this.isHovering(MATCH_X, ROW_Y, MATCH_W, 13, mx, my)) {
                    this.send(this.settings().withMatch(this.chosen, this.settings().match(this.chosen).next()));
                    this.click();
                    return true;
                }
                if (this.isHovering(CLEAR_X, MonitorMenu.SLOT_Y - 1, 18, 18, mx, my)) {
                    if (!this.menu.stockItem(this.chosen).isEmpty()) {
                        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, MonitorMenu.BUTTON_CLEAR_STOCK + this.chosen);
                        this.click();
                    }
                    return true;
                }
            } else if (this.visualizerPage()) {
                MonitorVisualizer look = this.settings().visualizer();
                int type = this.typeAt(mx, my);
                if (type >= 0) {
                    this.send(this.settings().withVisualizer(look.withType(type)));
                    this.click();
                    return true;
                }
                int colour = this.swatchAt(mx, my, VIZ_COLOUR_Y, VIZ_X, MonitorVisualizer.COLOURS, CHIP);
                if (colour >= 0) {
                    this.send(this.settings().withVisualizer(look.withColour(colour)));
                    this.click();
                    return true;
                }
                int back = this.swatchAt(mx, my, VIZ_BACK_Y, VIZ_X, MonitorVisualizer.BACKS, CHIP);
                if (back >= 0) {
                    this.send(this.settings().withVisualizer(look.withBack(back)));
                    this.click();
                    return true;
                }
            } else {
                int swatch = this.swatchAt(mx, my, TEXT_COLOUR_Y, SWATCH_X, MonitorPalette.SIZE, SWATCH);
                if (swatch >= 0) {
                    this.send(this.settings().withTextColour(swatch));
                    this.click();
                    return true;
                }
                swatch = this.swatchAt(mx, my, BACK_COLOUR_Y, SWATCH_X, MonitorPalette.SIZE, SWATCH);
                if (swatch >= 0) {
                    this.send(this.settings().withBackColour(swatch));
                    this.click();
                    return true;
                }
                int align = this.alignAt(mx, my);
                if (align >= 0) {
                    this.send(this.settings().withAlign(align));
                    this.click();
                    return true;
                }
                int cell = this.symbolAt(mx, my);
                if (cell >= 0) {
                    this.send(this.settings().withSymbol(cell - 1));
                    this.click();
                    return true;
                }
            }
        }
        // a stock item's slot clicked, with something in hand or not: its line chosen (the menu sets or clears it)
        if (this.stockPage() && this.getRawHoveredSlot() != null && this.getRawHoveredSlot().index >= MonitorMenu.STOCK_SLOT) {
            this.chosen = this.getRawHoveredSlot().index - MonitorMenu.STOCK_SLOT;
            if (this.threshold != null) {
                this.threshold.setFocused(false);
            }
            this.showThreshold();
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Typing goes into the line being written: the inventory key and the rest do nothing while it has the cursor. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            this.minecraft.player.closeContainer();
            return true;
        }
        if (this.threshold != null && this.threshold.isVisible() && this.threshold.isFocused()) {
            if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
                this.threshold.setFocused(false);
                this.setFocused(null);
                return true;
            }
            return this.threshold.keyPressed(event) || this.threshold.canConsumeInput() || super.keyPressed(event);
        }
        for (EditBox box : this.lines) {
            if (box.isVisible() && box.isFocused()) {
                if (event.key() == InputConstants.KEY_TAB || event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_DOWN
                        || event.key() == InputConstants.KEY_UP) {
                    int at = List.of(this.lines).indexOf(box);
                    int next = event.key() == InputConstants.KEY_UP || event.hasShiftDown() && event.key() == InputConstants.KEY_TAB
                            ? at - 1 : at + 1;
                    if (next >= 0 && next < this.lines.length) {
                        box.setFocused(false);
                        this.setFocused(this.lines[next]);
                        this.lines[next].setFocused(true);
                    }
                    return true;
                }
                return box.keyPressed(event) || box.canConsumeInput() || super.keyPressed(event);
            }
        }
        return super.keyPressed(event);
    }
}

package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.conveyor.SplitterTunnelBlockEntity;
import dev.nooktech.conveyor.SplitterTunnelMenu;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import dev.nookworks.client.gui.StepSlider;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * A Splitter Tunnel's screen (SplitterTunnelMenu), as the user drew it (2026-11-25): three upright sliders in a row -
 * left, straight on, right, each a small arrow and its share in percent over it - a brass knob on each, the three always
 * making 100, and a lock under each. Dragging a knob (or the wheel over it: 5 % a notch, 1 % with Shift) moves the
 * others as SplitterTunnelBlockEntity#adjusted says; a locked one stays put and its knob goes grey, and one lock at most
 * is pressed. What the screen shows follows the drag at once, the server's figures after. The Precision Splitter Tunnel
 * sets how it deals in its Settings tab: at random or in turn, and how many go one way at a time.
 */
public class SplitterTunnelScreen extends TecScreen<SplitterTunnelMenu> implements TabbedScreen {
    private static final int BRASS = 0xFFE2C27A;
    private static final int BRASS_DARK = 0xFFB08A3E;
    private static final int TRACK = 0xFF15171B;
    private static final int TRACK_EDGE = 0xFF3A3F46;
    private static final int TICK = 0xFF4A5059;
    private static final int GREY = 0xFF6A717B;
    private static final int GREY_DARK = 0xFF4A5059;
    /** How wide a slider is taken to be for the pointer, its track's middle out each side. */
    private static final int REACH = 9;
    /** How long a share just set is shown before the server's figures, if they have not come. */
    private static final long SHOWN_FOR = 1000;

    /** The way being dragged, or -1. */
    private int dragging = -1;
    /** The shares last set here, shown till the server's are them or a second has gone; null for the server's. */
    private int @Nullable [] predicted;
    private long predictedAt;

    public SplitterTunnelScreen(SplitterTunnelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, SplitterTunnelMenu.WIDTH, SplitterTunnelMenu.HEIGHT, SplitterTunnelMenu.BAY_BOTTOM,
                SplitterTunnelMenu.STATUS_Y, SplitterTunnelMenu.INVENTORY_Y);
    }

    @Override
    protected ScreenTabs makeTabs() {
        return new ScreenTabs(this, this.menu.tabs());
    }

    @Override
    public ScreenTabs tabs() {
        return this.screenTabs();
    }

    @Override
    protected RedstoneMode redstoneMode() {
        return this.menu.redstoneMode();
    }

    @Override
    protected int redstoneButton() {
        return SplitterTunnelMenu.BUTTON_REDSTONE;
    }

    @Override
    protected void init() {
        super.init();
        if (!this.menu.tier().configurable || this.screenTabs() == null) {
            return;
        }
        // how it deals: a button naming the way, at random or in turn; and a run's length, 1 to 64
        SteelButton dealing = this.addRenderableWidget(new SteelButton(0, 0, 56, 14, this.dealingName(),
                () -> this.press(SplitterTunnelMenu.BUTTON_IN_TURN + (this.menu.inTurn() ? 0 : 1))) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
                this.setMessage(SplitterTunnelScreen.this.dealingName());
                super.extractContents(g, mouseX, mouseY, a);
            }
        });
        this.screenTabs().addSetting(dealing, () -> Component.translatable("gui.nooktech.splitter_tunnel.dealing"));
        RunSlider run = this.addRenderableWidget(new RunSlider(() -> this.menu.batch() - 1,
                step -> this.press(SplitterTunnelMenu.BUTTON_BATCH + step + 1)));
        this.screenTabs().addSetting(run, () -> Component.translatable("gui.nooktech.splitter_tunnel.batch", run.shown() + 1));
    }

    private Component dealingName() {
        return Component.translatable(this.menu.inTurn() ? "gui.nooktech.splitter_tunnel.in_turn" : "gui.nooktech.splitter_tunnel.random");
    }

    private void press(int id) {
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
    }

    // ---- the shares ----

    /** The shares on show: those just set here, or the server's. */
    private int[] shown() {
        int[] server = this.menu.shares();
        if (this.predicted != null && (java.util.Arrays.equals(this.predicted, server) && this.dragging < 0
                || Util.getMillis() - this.predictedAt > SHOWN_FOR && this.dragging < 0)) {
            this.predicted = null;
        }
        return this.predicted != null ? this.predicted : server;
    }

    /** {@code way}'s share set to {@code value}: shown at once, as the server will work it out, and sent. */
    private void set(int way, int value) {
        int[] now = SplitterTunnelBlockEntity.adjusted(this.shown(), this.menu.lock(), way, value);
        if (!java.util.Arrays.equals(now, this.shown())) {
            this.predicted = now;
            this.predictedAt = Util.getMillis();
            this.press(SplitterTunnelMenu.BUTTON_SHARE + way * 128 + now[way]);
        }
    }

    /** The share a pointer at {@code mouseY} puts a slider at: 5 % notches, or each 1 % with Shift. */
    private int valueAt(double mouseY, boolean fine) {
        double t = (this.topPos + SplitterTunnelMenu.TRACK_BOTTOM - mouseY) / (SplitterTunnelMenu.TRACK_BOTTOM - SplitterTunnelMenu.TRACK_TOP);
        int value = (int) Math.round(Mth.clamp(t, 0, 1) * 100);
        return fine ? value : Math.round(value / 5.0F) * 5;
    }

    /** The slider under the pointer, its track and knob's reach, or -1. */
    private int sliderAt(double mouseX, double mouseY) {
        for (int way = 0; way < 3; way++) {
            int cx = SplitterTunnelMenu.COLUMN_X[way];
            if (this.isHovering(cx - REACH, SplitterTunnelMenu.TRACK_TOP - 4, 2 * REACH, SplitterTunnelMenu.TRACK_BOTTOM - SplitterTunnelMenu.TRACK_TOP + 8,
                    mouseX, mouseY)) {
                return way;
            }
        }
        return -1;
    }

    /** Whether the pointer is on the even split's button. */
    private boolean onEven(double mouseX, double mouseY) {
        return this.isHovering(SplitterTunnelMenu.EVEN_X, SplitterTunnelMenu.LOCK_Y, SplitterTunnelMenu.LOCK_SIZE, SplitterTunnelMenu.LOCK_SIZE,
                mouseX, mouseY);
    }

    /** The lock under the pointer, or -1. */
    private int lockAt(double mouseX, double mouseY) {
        for (int way = 0; way < 3; way++) {
            int x = SplitterTunnelMenu.COLUMN_X[way] - SplitterTunnelMenu.LOCK_SIZE / 2;
            if (this.isHovering(x, SplitterTunnelMenu.LOCK_Y, SplitterTunnelMenu.LOCK_SIZE, SplitterTunnelMenu.LOCK_SIZE, mouseX, mouseY)) {
                return way;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            if (this.onEven(event.x(), event.y())) {
                // shown at once, as the server will work it out, and sent
                this.predicted = SplitterTunnelBlockEntity.even(this.shown(), this.menu.lock());
                this.predictedAt = Util.getMillis();
                this.press(SplitterTunnelMenu.BUTTON_EVEN);
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            int lock = this.lockAt(event.x(), event.y());
            if (lock >= 0) {
                this.press(SplitterTunnelMenu.BUTTON_LOCK + lock);
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            int way = this.sliderAt(event.x(), event.y());
            if (way >= 0 && way != this.menu.lock()) {
                this.dragging = way;
                this.set(way, this.valueAt(event.y(), event.hasShiftDown()));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging >= 0) {
            this.set(this.dragging, this.valueAt(event.y(), event.hasShiftDown()));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.dragging >= 0) {
            this.dragging = -1;
            this.predictedAt = Util.getMillis();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int way = this.sliderAt(x, y);
        if (way >= 0 && way != this.menu.lock() && scrollY != 0) {
            int step = this.minecraft.hasShiftDown() ? 1 : 5;
            int now = this.shown()[way];
            int next = scrollY > 0 ? (now / step + 1) * step : ((now + step - 1) / step - 1) * step;
            this.set(way, Mth.clamp(next, 0, 100));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    // ---- drawing ----

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        int[] shares = this.shown();
        int lock = this.menu.lock();
        int hovered = this.dragging >= 0 ? this.dragging : this.sliderAt(this.lastMouseX, this.lastMouseY);
        for (int way = 0; way < 3; way++) {
            int cx = x + SplitterTunnelMenu.COLUMN_X[way];
            boolean locked = way == lock;
            // its arrow and share over it
            Component figure = Component.literal(shares[way] + "%");
            int w = this.font.width(figure) + 10;
            int left = cx - w / 2;
            this.arrow(g, left, y + SplitterTunnelMenu.LABEL_Y + 1, way, shares[way] > 0 ? BRASS : GREY);
            g.text(this.font, figure, left + 10, y + SplitterTunnelMenu.LABEL_Y, shares[way] > 0 ? MachineStyle.TEXT : MachineStyle.DIM, false);
            // the track: a groove with its ends and its middle marked across it
            int top = y + SplitterTunnelMenu.TRACK_TOP;
            int foot = y + SplitterTunnelMenu.TRACK_BOTTOM;
            g.fill(cx - 2, top, cx + 2, foot + 1, TRACK_EDGE);
            g.fill(cx - 1, top + 1, cx + 1, foot, TRACK);
            for (int mark : new int[] {top, (top + foot) / 2, foot}) {
                g.fill(cx - 5, mark, cx + 5, mark + 1, TICK);
            }
            // filled up from its foot to the knob
            int at = foot - Math.round((foot - top) * shares[way] / 100.0F);
            g.fill(cx - 1, at, cx + 1, foot, locked ? GREY_DARK : 0xFF7A5F2E);
            // the knob: a brass pill, grey while locked, lit while pointed at or dragged
            boolean lit = !locked && hovered == way;
            int face = locked ? GREY : lit ? BRASS : BRASS_DARK;
            g.fill(cx - 5, at - 2, cx + 5, at + 3, 0xFF121418);
            g.fill(cx - 4, at - 3, cx + 4, at + 4, 0xFF121418);
            g.fill(cx - 4, at - 2, cx + 4, at + 3, face);
            g.fill(cx - 4, at - 2, cx + 4, at - 1, locked ? 0xFF8A919B : lit ? 0xFFF4E2B0 : BRASS);
            // its lock
            this.lock(g, cx - SplitterTunnelMenu.LOCK_SIZE / 2, y + SplitterTunnelMenu.LOCK_Y, locked,
                    this.lockAt(this.lastMouseX, this.lastMouseY) == way);
        }
        this.evenButton(g, x + SplitterTunnelMenu.EVEN_X, y + SplitterTunnelMenu.LOCK_Y, this.onEven(this.lastMouseX, this.lastMouseY));
    }

    /** The even split's button: three bars of one height, as the three sliders it sets alike. */
    private void evenButton(GuiGraphicsExtractor g, int x, int y, boolean hover) {
        int s = SplitterTunnelMenu.LOCK_SIZE;
        MachineStyle.button(g, x, y, s, s, hover, true);
        for (int bar = 0; bar < 3; bar++) {
            int bx = x + 3 + bar * 3;
            g.fill(bx, y + 4, bx + 2, y + 11, hover ? BRASS : BRASS_DARK);
            g.fill(bx, y + 10, bx + 2, y + 11, 0xFF7A5F2E);
        }
        g.fill(x + 2, y + 11, x + 12, y + 12, GREY_DARK);
    }

    private int lastMouseX;
    private int lastMouseY;

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        super.extractBackground(g, mouseX, mouseY, a);
    }

    /** An arrow for a way, a shaft with a head, 7 by 5 (up: 5 by 7): left, up, or right. */
    private void arrow(GuiGraphicsExtractor g, int x, int y, int way, int colour) {
        switch (way) {
            case SplitterTunnelBlockEntity.LEFT -> {
                g.fill(x, y + 2, x + 7, y + 3, colour);       // the shaft
                g.fill(x + 1, y + 1, x + 2, y + 4, colour);   // the head
                g.fill(x + 2, y, x + 3, y + 5, colour);
            }
            case SplitterTunnelBlockEntity.RIGHT -> {
                g.fill(x, y + 2, x + 7, y + 3, colour);
                g.fill(x + 5, y + 1, x + 6, y + 4, colour);
                g.fill(x + 4, y, x + 5, y + 5, colour);
            }
            default -> {
                g.fill(x + 3, y - 1, x + 4, y + 6, colour);
                g.fill(x + 2, y, x + 5, y + 1, colour);
                g.fill(x + 1, y + 1, x + 6, y + 2, colour);
            }
        }
    }

    /** A padlock on a small steel button: shut and brass while it holds its share, open and grey while not. */
    private void lock(GuiGraphicsExtractor g, int x, int y, boolean locked, boolean hover) {
        int s = SplitterTunnelMenu.LOCK_SIZE;
        MachineStyle.button(g, x, y, s, s, hover, true);
        int body = locked ? BRASS : GREY;
        int shade = locked ? BRASS_DARK : GREY_DARK;
        // its body, a keyhole in it
        g.fill(x + 3, y + 7, x + 11, y + 12, body);
        g.fill(x + 3, y + 11, x + 11, y + 12, shade);
        g.fill(x + 6, y + 8, x + 8, y + 10, 0xFF121418);
        // its shackle: an arch shut into the body, or lifted and swung open on its right
        if (locked) {
            g.fill(x + 5, y + 2, x + 9, y + 3, body);
            g.fill(x + 4, y + 3, x + 5, y + 7, body);
            g.fill(x + 9, y + 3, x + 10, y + 7, body);
        } else {
            g.fill(x + 5, y + 1, x + 9, y + 2, body);
            g.fill(x + 4, y + 2, x + 5, y + 7, body);
            g.fill(x + 9, y + 2, x + 10, y + 4, body);
        }
    }

    // ---- status ----

    @Override
    protected Component statusLine() {
        return switch (this.menu.hold()) {
            case RIGHT -> Component.translatable("gui.nooktech.sorting_tunnel.status.waiting_right");
            case LEFT -> Component.translatable("gui.nooktech.sorting_tunnel.status.waiting_left");
            case STOPPED -> Component.translatable("gui.nooktech.sorting_tunnel.stopped");
            case BACKWARD -> Component.translatable("gui.nooktech.sorting_tunnel.status.backward");
            case NONE -> Component.translatable(this.menu.running() ? "gui.nooktech.splitter_tunnel.status.splitting"
                    : "gui.nooktech.sorting_tunnel.status.still");
        };
    }

    @Override
    protected MachineStatus.Tone tone() {
        return switch (this.menu.hold()) {
            case NONE -> this.menu.running() ? MachineStatus.Tone.GOOD : MachineStatus.Tone.QUIET;
            default -> MachineStatus.Tone.WARN;
        };
    }

    @Override
    protected @Nullable Component statusDetail() {
        return switch (this.menu.hold()) {
            case RIGHT, LEFT -> Component.translatable("gui.nooktech.sorting_tunnel.status.waiting.detail");
            case STOPPED -> Component.translatable("gui.nooktech.sorting_tunnel.status.stopped.detail");
            case BACKWARD -> Component.translatable("gui.nooktech.sorting_tunnel.status.backward.detail");
            case NONE -> null;
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        super.extractLabels(g, xm, ym);
        ItemStack waiting = this.menu.waiting();
        if (!waiting.isEmpty()) {
            // what waits at its entrance, at the caption row's right end, as the Sorting Tunnel shows it
            Component word = Component.translatable("gui.nooktech.sorting_tunnel.waiting_item");
            g.text(this.font, word, SplitterTunnelMenu.WAITING_X - 3 - this.font.width(word), this.inventoryLabelY, MachineStyle.DIM, false);
            g.item(waiting, SplitterTunnelMenu.WAITING_X, SplitterTunnelMenu.INVENTORY_Y - 17);
            g.itemDecorations(this.font, waiting, SplitterTunnelMenu.WAITING_X, SplitterTunnelMenu.INVENTORY_Y - 17);
        }
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        if (this.onEven(mouseX, mouseY)) {
            lines.add(Component.translatable("gui.nooktech.splitter_tunnel.even"));
            lines.add(Component.translatable(this.menu.lock() == SplitterTunnelBlockEntity.NO_LOCK ? "gui.nooktech.splitter_tunnel.even.all"
                    : "gui.nooktech.splitter_tunnel.even.locked").withColor(MachineStyle.DIM));
        }
        int lock = this.lockAt(mouseX, mouseY);
        if (lock >= 0) {
            lines.add(Component.translatable(lock == this.menu.lock() ? "gui.nooktech.splitter_tunnel.unlock" : "gui.nooktech.splitter_tunnel.lock"));
        }
    }

    /** A run's length, 1 to 64, in the Settings tab: Nookworks' step slider, a pixel a step, and the wheel a step. */
    private static final class RunSlider extends StepSlider {
        RunSlider(java.util.function.IntSupplier current, java.util.function.IntConsumer choose) {
            super(0, 0, SplitterTunnelBlockEntity.MOST_BATCH + 7, SplitterTunnelBlockEntity.MOST_BATCH,
                    Component.translatable("gui.nooktech.splitter_tunnel.batch.name"), current, choose);
        }

        @Override
        public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
            if (scrollY == 0) {
                return false;
            }
            this.keyPressed(new net.minecraft.client.input.KeyEvent(scrollY > 0 ? com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT
                    : com.mojang.blaze3d.platform.InputConstants.KEY_LEFT, 0, 0));
            return true;
        }
    }
}

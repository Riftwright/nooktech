package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.client.databank.BankMachineScreen;
import dev.nooktech.deck.TapeDeckBlockEntity;
import dev.nooktech.deck.TapeDeckMenu;
import dev.nookworks.Clamp;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;

/**
 * The Tape Deck's screen, laid out as a player is: a dark readout across the top with the song playing, how far it has
 * run and a bar of it; under it the keys - back, play or stop, on - and the mode, as a word; its own disc's slot at the
 * right; and under those its list, a disc a cell, the one playing framed in brass: a disc clicked plays. On the Data
 * Bank's page every disc there is stands in a grid, those the bank has on tape drawn plainly; one of those clicked
 * plays too.
 */
public class TapeDeckScreen extends BankMachineScreen<TapeDeckMenu> {
    // ---- the readout
    private static final int READOUT_X = 30;
    private static final int READOUT_Y = 20;
    private static final int READOUT_W = 136;
    private static final int READOUT_H = 26;
    // ---- the keys: back, play or stop, on; then the mode
    private static final int KEYS_X = 30;
    private static final int KEYS_Y = 50;
    private static final int KEY_W = 20;
    private static final int KEY_H = 16;
    private static final int MODE_X = KEYS_X + 3 * (KEY_W + 2);
    private static final int MODE_W = 50;
    // ---- its list
    private static final int LIST_X = 30;
    private static final int LIST_Y = 74;
    private static final int LIST_COLUMNS = 7;
    private static final int LIST_ROWS = 2;
    // ---- the Data Bank's page
    private static final int GRID_X = 8;
    private static final int GRID_Y = 20;
    private static final int COLUMNS = 8;
    private static final int ROWS = 4;
    private static final int READOUT_BACK = 0xFF101418;
    private static final int BAR_BACK = 0xFF2A3038;
    private static final int BAR = 0xFF86C6D0;

    private int listScroll;
    private int bankScroll;

    public TapeDeckScreen(TapeDeckMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    private static @Nullable JukeboxSong song(@Nullable Item disc) {
        Holder<JukeboxSong> song = TapeDeckBlockEntity.song(disc);
        return song == null ? null : song.value();
    }

    /** Minutes and seconds of {@code ticks}. */
    private static String clock(int ticks) {
        int seconds = ticks / 20;
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    // ---------------------------------------------------------------- the deck's page

    @Override
    protected void extractWork(GuiGraphicsExtractor g, int x, int y) {
        super.extractWork(g, x, y);
        // the readout
        MachineStyle.well(g, x + READOUT_X, y + READOUT_Y, READOUT_W, READOUT_H);
        g.fill(x + READOUT_X + 1, y + READOUT_Y + 1, x + READOUT_X + READOUT_W - 1, y + READOUT_Y + READOUT_H - 1, READOUT_BACK);
        JukeboxSong song = this.menu.playing() ? song(this.menu.track()) : null;
        if (song != null) {
            String time = clock(this.menu.progress()) + " / " + clock(song.lengthInTicks());
            int timeW = this.font.width(time);
            MachineStyle.fitText(g, this.font, song.description(), x + READOUT_X + 4, y + READOUT_Y + 4, READOUT_W - 8, MachineStyle.TITLE, false);
            g.text(this.font, time, x + READOUT_X + READOUT_W - 4 - timeW, y + READOUT_Y + 14, MachineStyle.TEXT, false);
            int barW = READOUT_W - 8 - timeW - 4;
            int bx = x + READOUT_X + 4;
            int by = y + READOUT_Y + 17;
            g.fill(bx, by, bx + barW, by + 3, BAR_BACK);
            g.fill(bx, by, bx + Math.round(barW * Math.min(1.0F, this.menu.progress() / (float) Math.max(1, song.lengthInTicks()))), by + 3, BAR);
        } else {
            Component line = Component.translatable(this.menu.tracks().isEmpty() ? "gui.nooktech.tape_deck.no_tracks" : "gui.nooktech.tape_deck.stopped");
            MachineStyle.fitText(g, this.font, line, x + READOUT_X + 4, y + READOUT_Y + 9, READOUT_W - 8, MachineStyle.DIM, false);
        }
        // the keys
        int over = this.keyAt(this.lastX, this.lastY);
        boolean any = !this.menu.tracks().isEmpty();
        for (int key = 0; key < 3; key++) {
            int kx = x + KEYS_X + key * (KEY_W + 2);
            MachineStyle.button(g, kx, y + KEYS_Y, KEY_W, KEY_H, any && over == key, any);
            int colour = any ? MachineStyle.TEXT : MachineStyle.DIM;
            int cx = kx + KEY_W / 2;
            int cy = y + KEYS_Y + KEY_H / 2;
            if (key == 0) {
                g.fill(cx - 5, cy - 4, cx - 4, cy + 3, colour);
                triangle(g, cx + 2, cy - 4, false, colour);
            } else if (key == 2) {
                triangle(g, cx - 5, cy - 4, true, colour);
                g.fill(cx + 3, cy - 4, cx + 4, cy + 3, colour);
            } else if (this.menu.playing()) {
                g.fill(cx - 3, cy - 4, cx + 3, cy + 3, colour); // as tall as the keys beside it
            } else {
                triangle(g, cx - 2, cy - 4, true, colour);
            }
        }
        MachineStyle.button(g, x + MODE_X, y + KEYS_Y, MODE_W, KEY_H, over == 3, true);
        Component mode = Component.translatable("gui.nooktech.tape_deck.mode." + this.menu.mode().key());
        // the mode's word to the button's very edges: the longest (シャッフル, Aleatório) is 45 pixels of its 50
        MachineStyle.fitText(g, this.font, mode, x + MODE_X + Math.max(2, (MODE_W - this.font.width(mode)) / 2), y + KEYS_Y + 4, MODE_W - 4, MachineStyle.TEXT, false);
        // its list
        List<Item> tracks = this.menu.tracks();
        int rows = (tracks.size() + LIST_COLUMNS - 1) / LIST_COLUMNS;
        this.listScroll = Clamp.clamp(this.listScroll, 0, Math.max(0, rows - LIST_ROWS));
        MachineStyle.well(g, x + LIST_X - 1, y + LIST_Y - 1, LIST_COLUMNS * CELL + 5, LIST_ROWS * CELL + 2);
        int hovered = this.listAt(this.lastX, this.lastY);
        Item now = this.menu.playing() ? this.menu.track() : null;
        for (int cell = 0; cell < LIST_COLUMNS * LIST_ROWS; cell++) {
            int index = this.listScroll * LIST_COLUMNS + cell;
            if (index >= tracks.size()) {
                break;
            }
            int cx = x + LIST_X + cell % LIST_COLUMNS * CELL;
            int cy = y + LIST_Y + cell / LIST_COLUMNS * CELL;
            if (tracks.get(index) == now) {
                g.fill(cx, cy, cx + CELL, cy + CELL, BRASS);
                g.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, CHOSEN);
            } else if (index == hovered) {
                g.fill(cx, cy, cx + CELL, cy + CELL, HOVER);
            }
            g.fakeItem(new ItemStack(tracks.get(index)), cx + 1, cy + 1);
        }
        if (rows > LIST_ROWS) {
            int track = LIST_ROWS * CELL;
            int thumb = Math.max(6, track * LIST_ROWS / rows);
            int top = (track - thumb) * this.listScroll / (rows - LIST_ROWS);
            g.fill(x + LIST_X + LIST_COLUMNS * CELL + 1, y + LIST_Y + top, x + LIST_X + LIST_COLUMNS * CELL + 3, y + LIST_Y + top + thumb, THUMB);
        }
    }

    /** A triangle seven high and four across from ({@code x}, {@code y}), pointing right or left. */
    private static void triangle(GuiGraphicsExtractor g, int x, int y, boolean right, int colour) {
        for (int i = 0; i < 4; i++) {
            int column = right ? x + i : x + 3 - i;
            g.fill(column, y + i, column + 1, y + 7 - i, colour);
        }
    }

    /** The key under the pointer: 0 back, 1 play or stop, 2 on, 3 the mode; -1 for none. */
    private int keyAt(double mouseX, double mouseY) {
        for (int key = 0; key < 3; key++) {
            if (this.isHovering(KEYS_X + key * (KEY_W + 2), KEYS_Y, KEY_W, KEY_H, mouseX, mouseY)) {
                return key;
            }
        }
        return this.isHovering(MODE_X, KEYS_Y, MODE_W, KEY_H, mouseX, mouseY) ? 3 : -1;
    }

    /** The place in its list of the cell under the pointer; -1 for none. */
    private int listAt(double mouseX, double mouseY) {
        if (!this.isHovering(LIST_X, LIST_Y, LIST_COLUMNS * CELL, LIST_ROWS * CELL, mouseX, mouseY)) {
            return -1;
        }
        int column = Clamp.clamp((int) (mouseX - this.leftPos - LIST_X) / CELL, 0, LIST_COLUMNS - 1);
        int row = Clamp.clamp((int) (mouseY - this.topPos - LIST_Y) / CELL, 0, LIST_ROWS - 1);
        int index = (this.listScroll + row) * LIST_COLUMNS + column;
        return index < this.menu.tracks().size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && this.workShown()) {
            int key = this.keyAt(event.x(), event.y());
            if (key >= 0) {
                boolean any = !this.menu.tracks().isEmpty();
                if (key == 3) {
                    this.button(TapeDeckMenu.MODE);
                } else if (any) {
                    Item resume = this.menu.track() != null && this.menu.tracks().contains(this.menu.track()) ? this.menu.track() : this.menu.tracks().get(0);
                    this.button(key == 0 ? TapeDeckMenu.PREVIOUS : key == 2 ? TapeDeckMenu.NEXT
                            : this.menu.playing() ? TapeDeckMenu.STOP : TapeDeckMenu.PLAY_BUTTON + this.menu.all().indexOf(resume));
                }
                return true;
            }
            int at = this.listAt(event.x(), event.y());
            if (at >= 0) {
                this.button(TapeDeckMenu.PLAY_BUTTON + this.menu.all().indexOf(this.menu.tracks().get(at)));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.workShown() && this.isHovering(LIST_X, LIST_Y, LIST_COLUMNS * CELL + 4, LIST_ROWS * CELL, x, y)) {
            int rows = (this.menu.tracks().size() + LIST_COLUMNS - 1) / LIST_COLUMNS;
            this.listScroll = Clamp.clamp(this.listScroll - (int) Math.signum(scrollY), 0, Math.max(0, rows - LIST_ROWS));
            return true;
        }
        if (this.onBankPage() && this.isHovering(GRID_X, GRID_Y, COLUMNS * CELL + 4, ROWS * CELL, x, y)) {
            this.bankScroll = this.gridScrolled(this.bankScroll, scrollY, COLUMNS, ROWS);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    /**
     * A disc's lines: its song, how long it runs, and "Playing" for the one playing - no "click to play", nor on the
     * bank's grid what registering it takes: the list and grid show that (the user, 2026-11-25: a name where a name will do).
     */
    private void disc(List<Component> lines, Item disc) {
        JukeboxSong song = song(disc);
        lines.add(song == null ? new ItemStack(disc).getHoverName() : song.description());
        if (song != null) {
            lines.add(Component.literal(clock(song.lengthInTicks())).withStyle(ChatFormatting.GRAY));
        }
        if (this.menu.playing() && disc == this.menu.track()) {
            lines.add(Component.translatable("gui.nooktech.tape_deck.track.playing").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    protected void workTooltip(List<Component> lines, int mouseX, int mouseY) {
        int key = this.keyAt(mouseX, mouseY);
        if (key >= 0) {
            lines.add(Component.translatable("gui.nooktech.tape_deck.key." + (key == 0 ? "previous" : key == 2 ? "next" : key == 3 ? "mode"
                    : this.menu.playing() ? "stop" : "play")));
            if (key == 3) {
                lines.add(Component.translatable("gui.nooktech.tape_deck.mode." + this.menu.mode().key() + ".hint").withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        int at = this.listAt(mouseX, mouseY);
        if (at >= 0) {
            this.disc(lines, this.menu.tracks().get(at));
            return;
        }
        super.workTooltip(lines, mouseX, mouseY);
    }

    /** Its disc's slot shows, faded, the discs in turn. */
    @Override
    protected ItemStack hint(Slot slot) {
        if (slot.index == TapeDeckBlockEntity.DISC) {
            List<Item> all = this.menu.all();
            return all.isEmpty() ? ItemStack.EMPTY : new ItemStack(all.get((int) (System.currentTimeMillis() / 1_000 % all.size())));
        }
        return super.hint(slot);
    }

    @Override
    protected Component takes(Slot slot, ItemStack hint) {
        if (slot.index == TapeDeckBlockEntity.DISC) {
            return Component.translatable("gui.nooktech.tape_deck.slot.disc").withStyle(ChatFormatting.GRAY);
        }
        return super.takes(slot, hint);
    }

    // ---------------------------------------------------------------- the Data Bank's page

    @Override
    protected void extractBankPage(GuiGraphicsExtractor g, int x, int y) {
        List<Item> learnt = this.menu.learnt();
        this.bankScroll = this.gridScrolled(this.bankScroll, 0, COLUMNS, ROWS);
        this.grid(g, x, y, GRID_X, GRID_Y, COLUMNS, ROWS, this.bankScroll, learnt, this.menu.playing() ? this.menu.track() : null);
        g.text(this.font, this.count(learnt), x + TapeDeckMenu.COLLECT_X + 22, y + TapeDeckMenu.COLLECT_Y + 4, MachineStyle.TEXT, false);
    }

    @Override
    protected boolean bankClicked(MouseButtonEvent event) {
        int at = this.gridAt(GRID_X, GRID_Y, COLUMNS, ROWS, this.bankScroll, event.x(), event.y());
        if (at < 0) {
            return false;
        }
        if (this.menu.learnt().contains(this.all().get(at))) {
            this.button(TapeDeckMenu.PLAY_BUTTON + this.menu.all().indexOf(this.all().get(at)));
        }
        return true;
    }

    @Override
    protected void bankTooltip(List<Component> lines, int mouseX, int mouseY) {
        int at = this.gridAt(GRID_X, GRID_Y, COLUMNS, ROWS, this.bankScroll, mouseX, mouseY);
        if (at < 0) {
            return;
        }
        this.disc(lines, this.all().get(at));
    }
}

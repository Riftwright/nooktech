package dev.nooktech.client.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.TecClientConfig;
import dev.nooktech.client.TecScreen;
import dev.nooktech.machine.TecText;
import dev.nooktech.storage.StorageMenu;
import dev.nooktech.storage.StoragePayloads;
import dev.nooktech.storage.StorageSettings;
import dev.nooktech.storage.StorageTerminalBlockEntity;
import dev.nooktech.storage.StorageTile;
import dev.nooktech.storage.StorageView;
import dev.nookworks.Clamp;
import dev.nookworks.client.gui.DrawnSlot;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.RedstoneButton;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * The Storage Terminal's screen, as the user drew it (2026-10-28), in Nookworks' machine look: at the left the network's
 * containers as tiles, two across and seven down, scrolling - a click shows only that one, Ctrl adds or drops one, Shift
 * a run of them, the buttons over them all or none; each tile says how full it is along its foot, is edged red when full
 * and carries a padlock when locked (a right-click). In the middle the chosen containers' items, each kind once with how
 * many, searched (JEI's box with it) and put in order by count, name or mod, either way round. Under them the status line
 * and the inventory; at the right two tabs, opening at the side a crafting grid that crafts from the containers and the
 * chosen containers' settings - locked, and where items put into the list go and come from first. While one is open the
 * screen stands left of the middle, as vanilla's inventory does for its recipe book, so the side panel and its tabs fit
 * a window 426 wide (1280 x 720, or the game's own 854 x 480, at the automatic GUI scale).
 * <p>
 * A click on an item takes a stack into the hand (right: half, Shift: into the inventory); what is held is put into the
 * list with a click there (right: one), or into one container by clicking or dropping it on its tile - pick up a stack
 * in the inventory and let it go over a tile. Shift held, a drag with the left button takes every item it passes over
 * into the inventory and quick-moves every slot, as Nookworks' Shift+drag does on its own screens (its setting followed).
 * Everything is asked of the server, which does it and says what came of it.
 * <p>
 * What the pointer is over says what it is at once - an item's name and how many are stored, a container's name and how
 * full it is - but what to do with it, and what a button or setting does, only once the pointer rests there a moment
 * (the user, 2026-10-31: 「説明がちょっと邪魔な時ある」), and the how-to lines and longer words only while the ? button
 * beside the redstone button has them shown (TecClientConfig, the player's own).
 */
public class StorageScreen extends AbstractContainerScreen<StorageMenu> {
    private static final int W = StorageMenu.WIDTH;
    private static final int H = StorageMenu.HEIGHT;
    private static final int TILE = StorageMenu.TILE;
    /** Nookworks' narrow font for a long count, as its Storage Barrel's screen writes one (its assets/nookworks/font/count.json). */
    private static final FontDescription COUNT_FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("nookworks", "count"));
    /** How far left of a cell's right edge its count may reach, as at the barrel: across its own cell, short of the next one's count. */
    private static final int COUNT_ROOM = 17;
    private static final int TILES_X = StorageMenu.TILES_X;
    private static final int TILES_Y = StorageMenu.TILES_Y;
    private static final int TILE_COLS = StorageMenu.TILE_COLS;
    private static final int TILE_ROWS = StorageMenu.TILE_ROWS;
    private static final int LIST_X = StorageMenu.LIST_X;
    private static final int LIST_Y = StorageMenu.LIST_Y;
    private static final int COLS = StorageMenu.LIST_COLS;
    private static final int ROWS = StorageMenu.LIST_ROWS;
    private static final int TILE_BAR_X = TILES_X + TILE_COLS * TILE + 1;
    private static final int LIST_BAR_X = LIST_X + COLS * TILE + 2;
    private static final int BAR_W = 6;
    private static final int TOP_Y = 6;
    private static final int TOP_H = 12;
    private static final int SEARCH_X = LIST_X;
    private static final int SEARCH_W = 129;
    private static final int SORT_X = SEARCH_X + SEARCH_W + 3;
    private static final int DIR_X = SORT_X + 20;
    private static final int ALL_X = TILES_X;
    private static final int NONE_X = TILES_X + 19;
    private static final int BAY_BOTTOM = LIST_Y + ROWS * TILE + 2;
    private static final int STATUS_Y = BAY_BOTTOM + 3;
    /** The hints switch, as big as the redstone button, between it and the status display. */
    private static final int HELP_SIZE = RedstoneButton.SIZE;
    private static final int STATUS_W = W - 14 - RedstoneButton.SIZE - 2 - HELP_SIZE - 2;
    private static final int HELP_X = 7 + STATUS_W + 2;
    private static final int SIDE_X = StorageMenu.SIDE_X;
    private static final int SIDE_W = StorageMenu.SIDE_W;
    private static final int SIDE_H = 150;
    private static final int TAB_W = 24;
    private static final int TAB_H = 24;
    private static final int TAB_Y = 6;

    private static final int EDGE = 0xFF121418;
    private static final int WELL = 0xFF15171B;
    private static final int BRASS = 0xFFB08A3E;
    private static final int BRASS_LIT = 0xFFE2C27A;
    private static final int BRASS_DARK = 0xFF6E5424;
    private static final int FACE_LIT = 0xFF4A5059;
    private static final int FACE_DARK = 0xFF2B2F35;
    /** The status display's dark glass (MachineStyle#display), and its lines' pitch as an empty list's words use it. */
    private static final int DISPLAY = 0xFF0C0E11;
    private static final int EMPTY_PITCH = 10;
    private static final int STEEL_LIT = 0xFF5A616B;
    private static final int FULL = 0xFFD0503E;
    private static final int FULL_DARK = 0xFF7A2A22;
    private static final int GOOD = 0xFF6FCB5A;
    private static final int WARN = 0xFFE8A84A;
    private static final int VEIL = 0x99101216;
    /** The plate under a tile's badge: the display's dark glass, a quarter clear so the icon under it is not cut off hard. */
    private static final int BADGE_PLATE = 0xC00C0E11;
    private static final int HOVER = 0x60FFFFFF;
    private static final int TARGET = 0x50E2C27A;
    private static final int GUARDED = 0xA0301416;
    /** How long the pointer rests on something before what to do with it shows. */
    private static final long REST_MS = 600;
    private static final boolean MOUSE_TWEAKS = ModList.get().isLoaded("mousetweaks");

    /** The side panel open: none, the crafting grid, or the chosen containers' settings. Kept between openings. */
    private enum Tab {
        NONE, CRAFTING, SETTINGS
    }

    private static Tab tab = Tab.NONE;

    /** The list as shown; a search's {@code $word} reads each item's tooltip as a search does (StorageList#searchTooltip). */
    private final StorageList list = new StorageList(stack -> StorageList.searchTooltip(stack, Minecraft.getInstance().level));
    private @Nullable EditBox search;
    private int tileScroll;
    private int listScroll;
    /** Which scroll bar the pointer holds: 0 none, 1 the tiles', 2 the list's. */
    private int dragging;
    /** A stack picked up from a slot with the button still held: let go over a tile or the list, it goes in there. */
    private boolean carryingFromSlot;
    private String pushedToJei = "";
    /** The settings drawer's labels cut short this frame (drawn before the tooltip is chosen). */
    private final List<Cut> cuts = new ArrayList<>();
    /** What the pointer rests on (a key for each control, item and container), and since when. */
    private Object restingOn = "";
    private long restingSince;
    /**
     * The list as it stood when a Shift-drag began on it, shown and passed over until the button is let go: taken from as
     * it closed up, the drag took what had slid under the pointer, not what was seen there.
     */
    private @Nullable List<StorageList.Shown> frozen;
    /** A Shift-drag's way so far: the list cell it is on, the items taken and the slots moved. */
    private int sweptCell = -1;
    private final Set<ItemResource> sweptItems = new HashSet<>();
    private final Set<Integer> sweptSlots = new HashSet<>();
    /** Each tile's badge (what it holds most of), by its number, with the tile it was worked out from. */
    private final Map<Integer, Badge> badges = new HashMap<>();

    private record Badge(StorageTile tile, ItemStack stack) {}

    public StorageScreen(StorageMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = StorageMenu.INVENTORY_X;
        this.inventoryLabelY = StorageMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        if (this.sideOpen()) {
            // the panel, its side panel and the tabs at its edge centred together (the JEI areas and widgets follow leftPos)
            // - in a window too narrow for all three the panel runs off on its left, as the recipe book pushes one: the tabs
            // stay in it, as nothing else shuts the side panel (the review of 2026-12-14)
            int all = SIDE_X + SIDE_W - 4 + TAB_W;
            this.leftPos = Math.min(Math.max(2, (this.width - all) / 2), this.width - all);
            // 26.4 lays the slots out in super.init() at the centred leftPos and draws them there: moved with it (the 26.4
            // review, 2026-12-09: with a side tab open the items stood 62 px right of their wells, clicked there too)
            this.updateScreenPositions();
        }
        this.menu.showCrafting(tab == Tab.CRAFTING);
        EditBox box = new EditBox(this.font, this.leftPos + SEARCH_X + 14, this.topPos + TOP_Y + 2, SEARCH_W - 17, 9,
                Component.translatable("gui.nooktech.storage.search"));
        box.setBordered(false);
        box.setMaxLength(64);
        box.setTextColor(MachineStyle.TEXT);
        box.setHint(Component.translatable("gui.nooktech.storage.search.hint").withStyle(ChatFormatting.DARK_GRAY));
        box.setValue(StorageList.search);
        box.setResponder(text -> {
            StorageList.search = text;
            this.listScroll = 0;
            this.pushToJei(text);
        });
        this.search = this.addRenderableWidget(box);
        this.pushToJei(StorageList.search);
        this.addRenderableWidget(new RedstoneButton(this.leftPos + W - 7 - RedstoneButton.SIZE, this.topPos + STATUS_Y - 1, this.menu::redstoneMode,
                () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0)));
    }

    // ---- JEI's search box, kept saying the same as ours

    private void pushToJei(String text) {
        if (StorageList.jeiSetText != null && !text.equals(this.pushedToJei)) {
            this.pushedToJei = text;
            StorageList.jeiSetText.accept(text);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (StorageList.jeiText != null && this.search != null) {
            String theirs = StorageList.jeiText.get();
            if (theirs != null && !theirs.equals(this.pushedToJei) && !theirs.equals(this.search.getValue())) {
                this.pushedToJei = theirs; // typed in JEI's box: ours follows
                this.search.setValue(theirs);
            }
        }
        int maxList = this.maxListScroll();
        this.listScroll = Clamp.clamp(this.listScroll, 0, maxList);
        this.tileScroll = Clamp.clamp(this.tileScroll, 0, this.maxTileScroll());
    }

    // ---- what is where

    private StorageView view() {
        return this.menu.view();
    }

    private List<StorageList.Shown> shown() {
        return this.frozen != null ? this.frozen : this.list.of(this.view());
    }

    private int maxListScroll() {
        return Math.max(0, Mth.positiveCeilDiv(this.shown().size(), COLS) - ROWS);
    }

    private int maxTileScroll() {
        return Math.max(0, Mth.positiveCeilDiv(this.view().tiles().size(), TILE_COLS) - TILE_ROWS);
    }

    private boolean sideOpen() {
        return tab != Tab.NONE;
    }

    /** The tabs' left edge: on the side panel's right edge while it is open, else on the screen's. */
    private int tabX() {
        return this.sideOpen() ? SIDE_X + SIDE_W - 4 : W - 4;
    }

    private boolean in(double mouseX, double mouseY, int x, int y, int w, int h) {
        double mx = mouseX - this.leftPos;
        double my = mouseY - this.topPos;
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** The tile under the pointer, or null. */
    private @Nullable StorageTile tileAt(double mouseX, double mouseY) {
        if (!this.in(mouseX, mouseY, TILES_X, TILES_Y, TILE_COLS * TILE, TILE_ROWS * TILE)) {
            return null;
        }
        int col = (int) (mouseX - this.leftPos - TILES_X) / TILE;
        int row = (int) (mouseY - this.topPos - TILES_Y) / TILE;
        int index = (this.tileScroll + row) * TILE_COLS + col;
        List<StorageTile> tiles = this.view().tiles();
        return index >= 0 && index < tiles.size() ? tiles.get(index) : null;
    }

    private boolean overList(double mouseX, double mouseY) {
        return this.in(mouseX, mouseY, LIST_X, LIST_Y, COLS * TILE, ROWS * TILE);
    }

    /** The item under the pointer in the list, or null. */
    private StorageList.@Nullable Shown shownAt(double mouseX, double mouseY) {
        if (!this.overList(mouseX, mouseY)) {
            return null;
        }
        int col = (int) (mouseX - this.leftPos - LIST_X) / TILE;
        int row = (int) (mouseY - this.topPos - LIST_Y) / TILE;
        int index = (this.listScroll + row) * COLS + col;
        List<StorageList.Shown> shown = this.shown();
        return index >= 0 && index < shown.size() ? shown.get(index) : null;
    }

    /** The list cell under the pointer, counted from the list's first (scrolled past included); -1 off the list. */
    private int listCell(double mouseX, double mouseY) {
        if (!this.overList(mouseX, mouseY)) {
            return -1;
        }
        int col = (int) (mouseX - this.leftPos - LIST_X) / TILE;
        int row = (int) (mouseY - this.topPos - LIST_Y) / TILE;
        return (this.listScroll + row) * COLS + col;
    }

    /** The item under the pointer, for JEI's keys over the list (StorageJeiPlugin). */
    public @Nullable ItemStack stackAt(double mouseX, double mouseY) {
        StorageList.Shown shown = this.shownAt(mouseX, mouseY);
        return shown == null ? null : shown.stack();
    }

    /** Where the item under the pointer is drawn, on the screen. */
    public Rect2i cellAt(double mouseX, double mouseY) {
        int col = (int) (mouseX - this.leftPos - LIST_X) / TILE;
        int row = (int) (mouseY - this.topPos - LIST_Y) / TILE;
        return new Rect2i(this.leftPos + LIST_X + col * TILE + 1, this.topPos + LIST_Y + row * TILE + 1, 16, 16);
    }

    /** What the screen draws beyond its main panel - the side panel and the tabs - for JEI to keep clear of. */
    public List<Rect2i> extraAreas() {
        List<Rect2i> areas = new ArrayList<>();
        if (this.sideOpen()) {
            areas.add(new Rect2i(this.leftPos + SIDE_X, this.topPos, SIDE_W, SIDE_H));
        }
        areas.add(new Rect2i(this.leftPos + this.tabX(), this.topPos + TAB_Y, TAB_W, TAB_H * 2 + 2));
        return areas;
    }

    /** Opens the crafting tab (JEI's + fills its grid). */
    public void showCraftingTab() {
        this.open(Tab.CRAFTING);
    }

    /** Opens side panel {@code next} (or closes it): the screen moves to make room for it, or back to the middle. */
    private void open(Tab next) {
        boolean moves = (tab == Tab.NONE) != (next == Tab.NONE);
        tab = next;
        this.menu.showCrafting(tab == Tab.CRAFTING);
        if (moves && this.minecraft != null) {
            this.rebuildWidgets();
        }
    }

    // ---- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        super.extractBackground(g);
        int x = this.leftPos;
        int y = this.topPos;
        if (this.sideOpen()) {
            this.extractSide(g, x + SIDE_X, y, mouseX, mouseY);
        }
        MachineStyle.panel(g, x, y, W, H);
        MachineStyle.bay(g, x + 5, y + 4, W - 10, BAY_BOTTOM - 4);
        MachineStyle.display(g, x + 7, y + STATUS_Y, STATUS_W, 12, this.tone());
        this.button(g, x + HELP_X, y + STATUS_Y - 1, HELP_SIZE, HELP_SIZE, mouseX, mouseY, true);
        g.centeredText(this.font, "?", x + HELP_X + HELP_SIZE / 2, y + STATUS_Y + 2, TecClientConfig.storageHints() ? BRASS_LIT : MachineStyle.DIM);
        MachineStyle.divider(g, x + 7, y + StorageMenu.INVENTORY_Y - 5, W - 14);
        for (Slot slot : this.menu.slots) {
            if (slot.index >= StorageMenu.INVENTORY_START) {
                MachineStyle.slot(g, x + slot.x - 1, y + slot.y - 1);
            }
        }
        this.extractTopRow(g, x, y, mouseX, mouseY);
        this.extractTiles(g, x, y, mouseX, mouseY);
        this.extractList(g, x, y, mouseX, mouseY);
        this.extractTabs(g, x, y, mouseX, mouseY);
    }

    private void extractTopRow(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        // the search field: a dark glass strip, a lens at its left
        int sx = x + SEARCH_X;
        int sy = y + TOP_Y;
        g.fill(sx, sy, sx + SEARCH_W, sy + TOP_H, FACE_DARK);
        g.fill(sx + 1, sy + 1, sx + SEARCH_W, sy + TOP_H, FACE_LIT);
        g.fill(sx + 1, sy + 1, sx + SEARCH_W - 1, sy + TOP_H - 1, EDGE);
        g.fill(sx + 2, sy + 2, sx + SEARCH_W - 2, sy + TOP_H - 2, 0xFF0C0E11);
        boolean focused = this.search != null && this.search.isFocused();
        lens(g, sx + 4, sy + 3, focused ? BRASS_LIT : MachineStyle.DIM);
        // sort and its direction
        this.button(g, x + SORT_X, y + TOP_Y, 18, TOP_H, mouseX, mouseY, true);
        String mode = switch (StorageList.sort) {
            case COUNT -> "#";
            case NAME -> "Az";
            case MOD -> "@";
        };
        g.centeredText(this.font, mode, x + SORT_X + 9, y + TOP_Y + 2, MachineStyle.TEXT);
        this.button(g, x + DIR_X, y + TOP_Y, 18, TOP_H, mouseX, mouseY, true);
        arrow(g, x + DIR_X + 6, y + TOP_Y + 3, StorageList.descending, MachineStyle.TEXT);
        // all and none, over the tiles
        StorageView view = this.view();
        boolean all = view.allChosen();
        boolean none = !all && view.chosenTiles().isEmpty();
        this.button(g, x + ALL_X, y + TOP_Y, 17, TOP_H, mouseX, mouseY, true);
        squares(g, x + ALL_X + 4, y + TOP_Y + 2, true, all ? BRASS_LIT : MachineStyle.TEXT);
        this.button(g, x + NONE_X, y + TOP_Y, 17, TOP_H, mouseX, mouseY, true);
        squares(g, x + NONE_X + 4, y + TOP_Y + 2, false, none ? BRASS_LIT : MachineStyle.TEXT);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, int mouseX, int mouseY, boolean active) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        MachineStyle.button(g, x, y, w, h, hover && active, active);
    }

    /** A magnifying glass, 7 across. */
    private static void lens(GuiGraphicsExtractor g, int x, int y, int colour) {
        g.fill(x + 1, y, x + 4, y + 1, colour);
        g.fill(x, y + 1, x + 1, y + 4, colour);
        g.fill(x + 4, y + 1, x + 5, y + 4, colour);
        g.fill(x + 1, y + 4, x + 4, y + 5, colour);
        g.fill(x + 4, y + 4, x + 5, y + 5, colour);
        g.fill(x + 5, y + 5, x + 6, y + 6, colour);
        g.fill(x + 6, y + 6, x + 7, y + 7, colour);
    }

    /** A small arrow, 6 across and 6 high, pointing down (or up). */
    private static void arrow(GuiGraphicsExtractor g, int x, int y, boolean down, int colour) {
        for (int i = 0; i < 3; i++) {
            int row = down ? y + 3 + i : y + 2 - i;
            g.fill(x + i, row, x + 6 - i, row + 1, colour);
        }
        g.fill(x + 2, down ? y : y + 3, x + 4, down ? y + 3 : y + 6, colour);
    }

    /** Four little squares, filled (all) or hollow (none). */
    private static void squares(GuiGraphicsExtractor g, int x, int y, boolean filled, int colour) {
        for (int i = 0; i < 4; i++) {
            int sx = x + i % 2 * 5;
            int sy = y + i / 2 * 5;
            if (filled) {
                g.fill(sx, sy, sx + 4, sy + 4, colour);
            } else {
                g.outline(sx, sy, 4, 4, colour);
            }
        }
    }

    /** A padlock, 5 across and 6 high: brass when locked. */
    private static void padlock(GuiGraphicsExtractor g, int x, int y, int body) {
        g.fill(x + 1, y, x + 4, y + 1, 0xFFC8CCD2);
        g.fill(x, y + 1, x + 1, y + 3, 0xFFC8CCD2);
        g.fill(x + 4, y + 1, x + 5, y + 3, 0xFF8A9098);
        g.fill(x - 1, y + 3, x + 6, y + 7, EDGE);
        g.fill(x, y + 3, x + 5, y + 6, body);
        g.fill(x + 2, y + 4, x + 3, y + 5, EDGE);
    }

    private void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, int scroll, int max, int visible, int total, boolean held) {
        g.fill(x, y, x + BAR_W, y + h, FACE_DARK);
        g.fill(x + 1, y + 1, x + BAR_W, y + h, STEEL_LIT);
        g.fill(x + 1, y + 1, x + BAR_W - 1, y + h - 1, WELL);
        if (max <= 0) {
            return;
        }
        int inner = h - 2;
        int thumb = Math.max(8, inner * visible / Math.max(visible, total));
        int top = y + 1 + (inner - thumb) * scroll / max;
        g.fill(x + 1, top, x + BAR_W - 1, top + thumb, held ? BRASS : FACE_LIT);
        g.fill(x + 1, top, x + BAR_W - 2, top + 1, held ? BRASS_LIT : STEEL_LIT);
        g.fill(x + 1, top, x + 2, top + thumb - 1, held ? BRASS_LIT : STEEL_LIT);
        g.fill(x + 2, top + thumb - 1, x + BAR_W - 1, top + thumb, held ? BRASS_DARK : FACE_DARK);
        g.fill(x + 2, top + thumb / 2, x + BAR_W - 2, top + thumb / 2 + 1, held ? BRASS_DARK : FACE_DARK);
    }

    private void extractTiles(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        List<StorageTile> tiles = this.view().tiles();
        StorageView view = this.view();
        boolean holding = !this.menu.getCarried().isEmpty();
        StorageTile hovered = this.tileAt(mouseX, mouseY);
        for (int i = 0; i < TILE_COLS * TILE_ROWS; i++) {
            MachineStyle.slot(g, x + TILES_X + i % TILE_COLS * TILE, y + TILES_Y + i / TILE_COLS * TILE);
        }
        int first = this.tileScroll * TILE_COLS;
        for (int i = 0; i < TILE_COLS * TILE_ROWS && first + i < tiles.size(); i++) {
            g.item(icon(tiles.get(first + i)), x + TILES_X + i % TILE_COLS * TILE + 1, y + TILES_Y + i / TILE_COLS * TILE + 1);
        }
        g.nextStratum();
        for (int i = 0; i < TILE_COLS * TILE_ROWS && first + i < tiles.size(); i++) {
            this.badge(g, tiles.get(first + i), x + TILES_X + i % TILE_COLS * TILE, y + TILES_Y + i / TILE_COLS * TILE);
        }
        g.nextStratum();
        boolean partial = !view.allChosen();
        // with the pointer on an item in the list, the containers its count comes from edged in brass and the rest veiled
        // (the choice's own brass edge giving way meanwhile), those scrolled out of sight ticked on the bar
        Set<Integer> holders = this.holdersOfPointed(mouseX, mouseY);
        boolean pointed = !holders.isEmpty();
        for (int i = 0; i < TILE_COLS * TILE_ROWS && first + i < tiles.size(); i++) {
            StorageTile tile = tiles.get(first + i);
            int tx = x + TILES_X + i % TILE_COLS * TILE;
            int ty = y + TILES_Y + i / TILE_COLS * TILE;
            boolean chosen = view.isChosen(tile.id());
            boolean holder = holders.contains(tile.id());
            if (partial && !chosen || pointed && !holder) {
                g.fill(tx + 1, ty + 1, tx + 17, ty + 17, VEIL);
            }
            // its foot: how full, green to amber, red when full
            int fill = Math.max(tile.used() > 0 ? 1 : 0, tile.fill() * 16 / 1000);
            g.fill(tx + 1, ty + 16, tx + 17, ty + 17, 0xFF0A0B0D);
            g.fill(tx + 1, ty + 16, tx + 1 + fill, ty + 17, tile.full() ? FULL : tile.fill() >= 750 ? WARN : GOOD);
            if (tile.full()) {
                g.outline(tx, ty, 18, 18, FULL);
                g.fill(tx + 1, ty + 1, tx + 4, ty + 2, FULL);
                g.fill(tx + 1, ty + 2, tx + 3, ty + 3, FULL);
                g.fill(tx + 1, ty + 3, tx + 2, ty + 4, FULL_DARK);
            }
            if (pointed ? holder : chosen && partial) {
                g.outline(tx, ty, 18, 18, BRASS_LIT);
            }
            if (tile.settings().locked()) {
                padlock(g, tx + 12, ty + 1, BRASS);
            }
            if (tile.guarded()) {
                g.fill(tx + 1, ty + 1, tx + 17, ty + 17, GUARDED);
                for (int d = 0; d < 16; d += 4) { // hatched across, as the chunk map hatches what it cannot see
                    g.fill(tx + 1 + d, ty + 16 - d, tx + 3 + d, ty + 15 - d, FULL_DARK);
                }
                padlock(g, tx + 12, ty + 1, FULL);
            }
            if (tile == hovered) {
                g.fill(tx + 1, ty + 1, tx + 17, ty + 17, holding ? TARGET : HOVER);
                if (holding) {
                    g.outline(tx, ty, 18, 18, BRASS_LIT);
                }
            }
        }
        int rows = Mth.positiveCeilDiv(tiles.size(), TILE_COLS);
        this.scrollbar(g, x + TILE_BAR_X, y + TILES_Y, TILE_ROWS * TILE, this.tileScroll, this.maxTileScroll(), TILE_ROWS, rows, this.dragging == 1);
        if (pointed && this.maxTileScroll() > 0) {
            // each a row's place along the bar's track, as its thumb stands for the rows in sight
            int track = TILE_ROWS * TILE - 2;
            for (int i = 0; i < tiles.size(); i++) {
                int row = i / TILE_COLS;
                if ((row < this.tileScroll || row >= this.tileScroll + TILE_ROWS) && holders.contains(tiles.get(i).id())) {
                    int tick = y + TILES_Y + 1 + track * (2 * row + 1) / (2 * rows);
                    g.fill(x + TILE_BAR_X + 2, tick, x + TILE_BAR_X + 4, tick + 1, BRASS_LIT);
                }
            }
        }
    }

    /** A container's icon: its block's item, or for a block that has none a chest, veiled by {@link #badge}. */
    private static ItemStack icon(StorageTile tile) {
        return tile.icon().isEmpty() ? new ItemStack(Items.CHEST) : tile.icon().toStack(1);
    }

    /**
     * Over a container's icon in its slot at {@code (x, y)}, drawn in the stratum after the icons: the stand-in chest
     * veiled, and in the lower right corner on a plate of the display's glass what it holds most of at half size, so a
     * wall of like chests tells itself apart. The foot's fill bar stays clear under the plate.
     */
    private void badge(GuiGraphicsExtractor g, StorageTile tile, int x, int y) {
        if (tile.icon().isEmpty()) {
            g.fill(x + 1, y + 1, x + 17, y + 17, VEIL);
        }
        ItemStack most = this.mostHeld(tile);
        if (most.isEmpty()) {
            return;
        }
        g.fill(x + 8, y + 7, x + 17, y + 16, BADGE_PLATE);
        g.pose().pushMatrix();
        g.pose().translate(x + 9, y + 8);
        g.pose().scale(0.5F, 0.5F);
        g.item(most, 0, 0);
        g.pose().popMatrix();
    }

    /** What {@code tile} holds most of (StorageTile#mostHeld) as a stack to draw, kept until the server sends the tile anew. */
    private ItemStack mostHeld(StorageTile tile) {
        Badge badge = this.badges.get(tile.id());
        if (badge == null || badge.tile() != tile) {
            ItemResource most = tile.mostHeld();
            badge = new Badge(tile, most.isEmpty() ? ItemStack.EMPTY : most.toStack(1));
            this.badges.put(tile.id(), badge);
        }
        return badge.stack();
    }

    /**
     * The numbers of the containers holding the item the pointer is on in the list (StorageView#holders), with nothing
     * held; none off the list.
     */
    private Set<Integer> holdersOfPointed(int mouseX, int mouseY) {
        StorageList.Shown item = this.menu.getCarried().isEmpty() ? this.shownAt(mouseX, mouseY) : null;
        if (item == null) {
            return Set.of();
        }
        Set<Integer> ids = new HashSet<>();
        for (StorageTile tile : this.view().holders(item.entry().resource())) {
            ids.add(tile.id());
        }
        return ids;
    }

    private void extractList(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        for (int i = 0; i < COLS * ROWS; i++) {
            MachineStyle.slot(g, x + LIST_X + i % COLS * TILE, y + LIST_Y + i / COLS * TILE);
        }
        List<StorageList.Shown> shown = this.shown();
        int first = this.listScroll * COLS;
        for (int i = 0; i < COLS * ROWS && first + i < shown.size(); i++) {
            StorageList.Shown item = shown.get(first + i);
            int ix = x + LIST_X + i % COLS * TILE + 1;
            int iy = y + LIST_Y + i / COLS * TILE + 1;
            g.item(item.stack(), ix, iy);
            g.itemDecorations(this.font, item.stack(), ix, iy, ""); // its bar and cooldown; its count below
        }
        g.nextStratum();
        // every count as Nookworks' Storage Barrel shows its own (its StorageScreen): two figures full size, longer ones in
        // its narrow count font, as large as whole screen pixels let them stand within the cell (the user, 2026-11-06, D02-6)
        for (int i = 0; i < COLS * ROWS && first + i < shown.size(); i++) {
            long count = shown.get(first + i).entry().count();
            if (count > 1) {
                String text = StorageList.shortCount(count);
                int ix = x + LIST_X + i % COLS * TILE + 1;
                int iy = y + LIST_Y + i / COLS * TILE + 1;
                g.pose().pushMatrix();
                g.pose().translate(ix + 17, iy + 17);
                if (text.length() > 2) {
                    Component narrow = Component.literal(text).withStyle(style -> style.withFont(COUNT_FONT));
                    int width = this.font.width(narrow);
                    float scale = this.countScale(width);
                    g.pose().scale(scale, scale);
                    g.text(this.font, narrow, -width, -8, 0xFFFFFFFF, true);
                } else {
                    g.text(this.font, text, -this.font.width(text), -8, 0xFFFFFFFF, true);
                }
                g.pose().popMatrix();
            }
        }
        for (int i = 0; i < COLS * ROWS && first + i < shown.size(); i++) {
            StorageList.Shown item = shown.get(first + i);
            if (item.entry().takeable() <= 0) {
                int ix = x + LIST_X + i % COLS * TILE + 1;
                int iy = y + LIST_Y + i / COLS * TILE + 1;
                g.fill(ix, iy, ix + 16, iy + 16, VEIL);
                padlock(g, ix + 11, iy, BRASS);
            }
        }
        if (this.overList(mouseX, mouseY)) {
            boolean holding = !this.menu.getCarried().isEmpty();
            if (holding) {
                g.fill(x + LIST_X, y + LIST_Y, x + LIST_X + COLS * TILE, y + LIST_Y + ROWS * TILE, 0x18E2C27A);
                g.outline(x + LIST_X - 1, y + LIST_Y - 1, COLS * TILE + 2, ROWS * TILE + 2, BRASS_LIT);
            } else if (this.shownAt(mouseX, mouseY) != null) {
                Rect2i cell = this.cellAt(mouseX, mouseY);
                g.fill(cell.getX(), cell.getY(), cell.getX() + 16, cell.getY() + 16, HOVER);
            }
        }
        if (shown.isEmpty()) {
            Component empty = this.emptyLine();
            if (empty != null) {
                this.emptyPlate(g, x, y, this.font.split(empty, COLS * TILE - 16));
            }
        }
        this.scrollbar(g, this.leftPos + LIST_BAR_X, this.topPos + LIST_Y, ROWS * TILE, this.listScroll, this.maxListScroll(), ROWS,
                Mth.positiveCeilDiv(shown.size(), COLS), this.dragging == 2);
    }

    /**
     * An empty list's words, centred on its grid on a plate of the status display's dark glass in its sunken bezel
     * (MachineStyle#display, without its lamp): four pixels round the widest line, two over and under, so no slot's edge
     * runs through a word (drawn straight on the grid, a row's edge ran along the first line's foot).
     */
    private void emptyPlate(GuiGraphicsExtractor g, int x, int y, List<FormattedCharSequence> lines) {
        int widest = 0;
        for (FormattedCharSequence line : lines) {
            widest = Math.max(widest, this.font.width(line));
        }
        int cx = x + LIST_X + COLS * TILE / 2;
        int textTop = y + LIST_Y + (ROWS * TILE - (lines.size() * EMPTY_PITCH - 2)) / 2;
        // the glass: from four left of the widest line's first ink to four right of its last (a width counts the gap after
        // its last glyph), two over the first line and under the last's foot
        int x0 = cx - widest / 2 - 4;
        int x1 = cx - widest / 2 + widest + 3;
        int y0 = textTop - 2;
        int y1 = textTop + lines.size() * EMPTY_PITCH;
        g.fill(x0 - 2, y0 - 2, x1 + 2, y1 + 2, FACE_DARK);
        g.fill(x0 - 1, y0 - 1, x1 + 2, y1 + 2, FACE_LIT);
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, EDGE);
        g.fill(x0, y0, x1, y1, DISPLAY);
        int ty = textTop;
        for (FormattedCharSequence line : lines) {
            g.text(this.font, line, cx - this.font.width(line) / 2, ty, MachineStyle.DIM, false);
            ty += EMPTY_PITCH;
        }
    }

    /** What an empty list says, if anything: why there is nothing in it. */
    private @Nullable Component emptyLine() {
        StorageView view = this.view();
        String k = "gui.nooktech.storage.";
        if (!view.heard() || view.state() != StoragePayloads.WORKING) {
            return null; // the status line says it
        }
        if (view.tiles().isEmpty()) {
            return Component.translatable(k + "empty.no_containers");
        }
        if (view.chosenTiles().isEmpty()) {
            return Component.translatable(k + "empty.none_chosen");
        }
        if (!StorageList.search.isBlank() && !view.entries().isEmpty()) {
            return Component.translatable(k + "empty.no_match");
        }
        return Component.translatable(k + "empty.nothing");
    }

    private void extractTabs(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        int tx = x + this.tabX();
        for (Tab each : new Tab[] {Tab.CRAFTING, Tab.SETTINGS}) {
            int ty = y + TAB_Y + (each.ordinal() - 1) * (TAB_H + 2);
            boolean open = tab == each;
            boolean hover = mouseX >= tx && mouseX < tx + TAB_W && mouseY >= ty && mouseY < ty + TAB_H;
            // a brass-rimmed tab standing out of the panel, its inner edge under the rim
            g.fill(tx, ty, tx + TAB_W, ty + TAB_H, EDGE);
            g.fill(tx, ty + 1, tx + TAB_W - 1, ty + TAB_H - 1, open || hover ? BRASS_LIT : BRASS);
            g.fill(tx, ty + 2, tx + TAB_W - 2, ty + TAB_H - 2, BRASS_DARK);
            g.fill(tx, ty + 2, tx + TAB_W - 3, ty + TAB_H - 3, open ? FACE_LIT : FACE_DARK);
            MachineStyle.steel(g, tx, ty + 3, TAB_W - 4, TAB_H - 6, open ? 0xFFFFFFFF : 0xFFB4B8C0);
            ItemStack icon = new ItemStack(each == Tab.CRAFTING ? Items.CRAFTING_TABLE : Items.COMPARATOR);
            g.item(icon, tx + 3, ty + 4);
        }
    }

    // ---- the side panel

    private void extractSide(GuiGraphicsExtractor g, int sx, int sy, int mouseX, int mouseY) {
        MachineStyle.panel(g, sx, sy, SIDE_W, SIDE_H);
        MachineStyle.bay(g, sx + 5, sy + 16, SIDE_W - 10, SIDE_H - 21);
        if (tab == Tab.CRAFTING) {
            for (Slot slot : this.menu.slots) {
                if (slot.index > StorageMenu.RESULT_SLOT && slot.index < StorageMenu.INVENTORY_START) {
                    MachineStyle.slot(g, this.leftPos + slot.x - 1, this.topPos + slot.y - 1);
                }
            }
            // the result in a wider brass-edged frame, an arrow down to it from the grid
            int rx = this.leftPos + StorageMenu.RESULT_X;
            int ry = this.topPos + StorageMenu.RESULT_Y;
            g.fill(rx - 5, ry - 5, rx + 21, ry + 21, BRASS_LIT);
            g.fill(rx - 4, ry - 4, rx + 21, ry + 21, BRASS_DARK);
            g.fill(rx - 4, ry - 4, rx + 20, ry + 20, BRASS);
            MachineStyle.slot(g, rx - 1, ry - 1);
            boolean makes = !this.menu.slots.get(StorageMenu.RESULT_SLOT).getItem().isEmpty();
            int ax = rx + 5;
            int ay = this.topPos + StorageMenu.GRID_Y + 3 * TILE + 2;
            // with nothing to make, recessed as an arrow's empty fill is (MachineStyle#arrow): the bay's own dark lost it
            g.fill(ax + 2, ay, ax + 4, ay + 6, makes ? BRASS_LIT : WELL);
            arrow(g, ax, ay + 4, true, makes ? BRASS_LIT : WELL);
            // put the grid back: a button at the grid's top right
            int bx = sx + SIDE_W - 19;
            int by = sy + 3;
            this.button(g, bx, by, 13, 11, mouseX, mouseY, true);
            arrow(g, bx + 4, by + 2, false, MachineStyle.TEXT);
            g.fill(bx + 3, by + 8, bx + 10, by + 9, MachineStyle.TEXT);
            return;
        }
        this.extractSettings(g, sx, sy, mouseX, mouseY);
    }

    /**
     * The settings page's rows: the head beside the first one's icon; how many of their slots are used, over a bar of
     * them, six pixels under the icon's slot (one pixel under it, the line crowded the slot over an empty band under the
     * bar); lock, then the two priorities, each a label over [-] value [+].
     */
    public static final int SET_HEAD_Y = 20;
    public static final int SET_BAR_Y = 53;
    public static final int SET_LOCK_Y = 66;
    private static final int SET_IN_Y = 84;
    private static final int SET_OUT_Y = 114;
    private static final int SET_ROW_H = 14;
    /** The head's two lines, right of the icon's slot by its bay's own 2-px gutter, to the drawer's right margin. */
    private static final int HEAD_X = 28;
    private static final int HEAD_W = SIDE_W - 8 - HEAD_X;

    /** A drawer label cut short this frame: where it is, and what it says in full, read on hover. */
    private record Cut(int x, int y, int w, int h, List<Component> lines) {}

    private void extractSettings(GuiGraphicsExtractor g, int sx, int sy, int mouseX, int mouseY) {
        List<StorageTile> chosen = this.settingsTiles();
        if (chosen.isEmpty()) {
            int ty = sy + SET_HEAD_Y + 4;
            for (var line : this.font.split(Component.translatable("gui.nooktech.storage.settings.choose"), SIDE_W - 20)) {
                g.text(this.font, line, sx + 10, ty, MachineStyle.DIM, false);
                ty += 10;
            }
            return;
        }
        StorageTile first = chosen.get(0);
        MachineStyle.slot(g, sx + 8, sy + SET_HEAD_Y);
        g.item(icon(first), sx + 9, sy + SET_HEAD_Y + 1);
        g.nextStratum();
        this.badge(g, first, sx + 8, sy + SET_HEAD_Y);
        long used = 0;
        long slots = 0;
        for (StorageTile tile : chosen) {
            used += tile.used();
            slots += tile.slots();
        }
        // the slots used, as the line over it says (the tiles' own bars and tooltips say how full their stacks are)
        MachineStyle.bar(g, sx + 8, sy + SET_BAR_Y, SIDE_W - 16, 5, slots == 0 ? 0 : (float) used / slots);
        boolean locked = chosen.stream().allMatch(tile -> tile.settings().locked());
        int lx = sx + 8;
        int ly = sy + SET_LOCK_Y;
        this.button(g, lx, ly, SIDE_W - 16, SET_ROW_H, mouseX, mouseY, true);
        padlock(g, lx + 5, ly + 4, locked ? BRASS_LIT : 0xFF8A9098);
        for (int row = 0; row < 2; row++) {
            int ry = sy + (row == 0 ? SET_IN_Y : SET_OUT_Y) + 10;
            this.button(g, sx + 8, ry, 16, SET_ROW_H, mouseX, mouseY, true);
            this.button(g, sx + SIDE_W - 24, ry, 16, SET_ROW_H, mouseX, mouseY, true);
            g.fill(sx + 26, ry, sx + SIDE_W - 26, ry + SET_ROW_H, FACE_DARK);
            g.fill(sx + 27, ry + 1, sx + SIDE_W - 26, ry + SET_ROW_H, FACE_LIT);
            g.fill(sx + 27, ry + 1, sx + SIDE_W - 27, ry + SET_ROW_H - 1, DISPLAY);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        this.cuts.clear();
        // no title or inventory label: the screen is as tall as a large chest's, so it fits a 720-line window at the
        // game's own scale; its name is the status display's first line on hover
        MachineStyle.fitText(g, this.font, this.statusLine(), 18, STATUS_Y + 2, STATUS_W - 20, MachineStyle.toneColour(this.tone()), false);
        if (this.sideOpen()) {
            int sx = SIDE_X;
            Component heading = Component.translatable(tab == Tab.CRAFTING ? "gui.nooktech.storage.crafting" : "gui.nooktech.storage.settings");
            MachineStyle.fitText(g, this.font, heading, sx + 8, 6, SIDE_W - (tab == Tab.CRAFTING ? 30 : 16), MachineStyle.TITLE, true);
            if (tab == Tab.SETTINGS) {
                this.settingsLabels(g, sx);
            }
        }
    }

    private void settingsLabels(GuiGraphicsExtractor g, int sx) {
        List<StorageTile> chosen = this.settingsTiles();
        if (chosen.isEmpty()) {
            return;
        }
        StorageTile first = chosen.get(0);
        String k = "gui.nooktech.storage.settings.";
        // the head, right of the first one's icon: its name and where it stands (an Ender Chest: whose it shows), or how
        // many are chosen and that they are set together - each worded to fit (gen_lang's ROOMS), a name or a far place
        // still cut is read whole on hover, as the tile's own tooltip words it
        Component name = chosen.size() == 1 ? first.name() : Component.translatable(this.view().allChosen() ? k + "all" : k + "many", chosen.size());
        Component where = chosen.size() > 1 ? Component.translatable(k + "together") : first.ender() ? Component.translatable(k + "ender")
                : Component.translatable(k + "at", first.pos().getX(), first.pos().getY(), first.pos().getZ());
        boolean nameCut = MachineStyle.fitText(g, this.font, name, sx + HEAD_X, SET_HEAD_Y + 1, HEAD_W, MachineStyle.TEXT, false);
        boolean whereCut = MachineStyle.fitText(g, this.font, where, sx + HEAD_X, SET_HEAD_Y + 10, HEAD_W, MachineStyle.DIM, false);
        if (nameCut || whereCut) {
            this.cuts.add(new Cut(sx + 8, SET_HEAD_Y, SIDE_W - 16, 18,
                    List.of(name, (chosen.size() == 1 ? where(first) : where).copy().withStyle(ChatFormatting.GRAY))));
        }
        long used = 0;
        long slots = 0;
        for (StorageTile tile : chosen) {
            used += tile.used();
            slots += tile.slots();
        }
        Component slotsLine = Component.translatable(k + "slots", TecText.number(used), TecText.number(slots));
        if (MachineStyle.fitText(g, this.font, slotsLine, sx + 8, SET_BAR_Y - 9, SIDE_W - 16, MachineStyle.DIM, false)) {
            this.cuts.add(new Cut(sx + 8, SET_BAR_Y - 9, SIDE_W - 16, 14, List.of(slotsLine)));
        }
        boolean locked = chosen.stream().allMatch(tile -> tile.settings().locked());
        Component lockLine = Component.translatable(locked ? k + "locked" : k + "unlocked");
        if (MachineStyle.fitText(g, this.font, lockLine, sx + 20, SET_LOCK_Y + 3, SIDE_W - 30, locked ? MachineStyle.TITLE : MachineStyle.TEXT, false)) {
            this.cuts.add(new Cut(sx + 8, SET_LOCK_Y, SIDE_W - 16, SET_ROW_H, List.of(lockLine)));
        }
        for (int row = 0; row < 2; row++) {
            int ry = row == 0 ? SET_IN_Y : SET_OUT_Y;
            Component label = Component.translatable(row == 0 ? k + "insert" : k + "extract");
            if (MachineStyle.fitText(g, this.font, label, sx + 8, ry, SIDE_W - 16, MachineStyle.DIM, false)) {
                this.cuts.add(new Cut(sx + 8, ry, SIDE_W - 16, 10, List.of(label)));
            }
            g.centeredText(this.font, "-", sx + 16, ry + 13, MachineStyle.TEXT);
            g.centeredText(this.font, "+", sx + SIDE_W - 16, ry + 13, MachineStyle.TEXT);
            int value = row == 0 ? first.settings().insert() : first.settings().extract();
            final int r = row;
            boolean same = chosen.stream().allMatch(tile -> (r == 0 ? tile.settings().insert() : tile.settings().extract()) == value);
            String text = same ? (value > 0 ? "+" + value : Integer.toString(value)) : "…";
            g.centeredText(this.font, text, sx + SIDE_W / 2, ry + 13, value == 0 || !same ? MachineStyle.DIM : MachineStyle.TITLE);
        }
    }

    private static Component where(StorageTile tile) {
        if (tile.ender()) {
            return Component.translatable("gui.nooktech.storage.tile.ender");
        }
        BlockPos pos = tile.pos();
        return Component.translatable("gui.nooktech.storage.tile.pos", pos.getX(), pos.getY(), pos.getZ());
    }

    // ---- the status line

    private MachineStatus.Tone tone() {
        StorageView view = this.view();
        if (!view.heard()) {
            return MachineStatus.Tone.QUIET;
        }
        return switch (view.state()) {
            case StoragePayloads.NO_POWER -> MachineStatus.Tone.BAD;
            case StoragePayloads.REDSTONE -> MachineStatus.Tone.QUIET;
            default -> view.tiles().isEmpty() || view.leftOut() > 0 || view.tooLong() ? MachineStatus.Tone.WARN : MachineStatus.Tone.GOOD;
        };
    }

    private Component statusLine() {
        StorageView view = this.view();
        String k = "gui.nooktech.storage.status.";
        if (!view.heard()) {
            return Component.translatable(k + "connecting");
        }
        return switch (view.state()) {
            case StoragePayloads.NO_POWER -> Component.translatable(k + "no_power");
            case StoragePayloads.REDSTONE -> Component.translatable(k + "redstone");
            default -> view.tiles().isEmpty() ? Component.translatable(k + "none")
                    : view.leftOut() > 0 ? Component.translatable(k + "over", view.tiles().size())
                    : Component.translatable(k + "line", view.tiles().size(), view.allChosen() ? view.tiles().size() : view.chosenTiles().size(),
                            TecText.number(this.shown().size()));
        };
    }

    private @Nullable Component statusDetail() {
        StorageView view = this.view();
        String k = "gui.nooktech.storage.status.";
        if (!view.heard()) {
            return null;
        }
        return switch (view.state()) {
            case StoragePayloads.NO_POWER -> Component.translatable(k + "no_power.detail", TecText.number(StorageTerminalBlockEntity.cost()));
            case StoragePayloads.REDSTONE -> Component.translatable(k + "redstone.detail");
            default -> view.tiles().isEmpty() ? Component.translatable(k + "none.detail")
                    : view.leftOut() > 0 ? Component.translatable(k + "over.detail", dev.nooktech.storage.StorageNetwork.MAX_CONTAINERS, view.leftOut())
                    : view.tooLong() ? Component.translatable(k + "too_long.detail", dev.nooktech.storage.StorageNetwork.MAX_NODES)
                    : Component.translatable(k + "line.detail", TecText.number(StorageTerminalBlockEntity.cost()));
        };
    }

    // ---- tooltips

    /**
     * Whether the pointer has rested on {@code target} long enough for what to do with it; anything else under it starts
     * the wait over. Asked once a frame, with what the pointer is over ("" for nothing of ours).
     */
    private boolean rested(Object target) {
        long now = Util.getMillis();
        if (!target.equals(this.restingOn)) {
            this.restingOn = target;
            this.restingSince = now;
        }
        return now - this.restingSince >= REST_MS;
    }

    /** Whether the how-to lines and longer words show once the pointer rests: the ? button's switch, the player's own. */
    private static boolean hints() {
        return TecClientConfig.storageHints();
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
        List<Component> lines = new ArrayList<>();
        boolean holding = !this.menu.getCarried().isEmpty();
        StorageList.Shown item = holding ? null : this.shownAt(mouseX, mouseY);
        if (item != null) {
            ItemStack stack = item.stack();
            List<Component> tooltip = new ArrayList<>(getTooltipFromItem(this.minecraft, stack));
            this.itemLines(tooltip, item.entry(), this.rested(item.entry().resource()) && hints());
            g.setTooltipForNextFrame(this.font, tooltip, stack.getTooltipImage(), stack, mouseX, mouseY, stack.get(DataComponents.TOOLTIP_STYLE));
            return;
        }
        StorageTile tile = this.tileAt(mouseX, mouseY);
        if (tile != null) {
            this.tileLines(lines, tile, holding, this.rested("tile:" + tile.id()) && hints());
        } else if (this.in(mouseX, mouseY, 7, STATUS_Y, STATUS_W, 12)) {
            this.rested("status");
            lines.add(this.title.copy().withColor(MachineStyle.TITLE));
            lines.add(this.statusLine());
            Component detail = this.statusDetail();
            if (detail != null) {
                lines.add(detail.copy().withStyle(ChatFormatting.GRAY));
            }
        } else if (holding && this.overList(mouseX, mouseY)) {
            // the list's brass edge already says it takes what is held
            if (this.rested("put") && hints()) {
                lines.add(Component.translatable("gui.nooktech.storage.put_list"));
                lines.add(Component.translatable("gui.nooktech.storage.put_list.hint").withStyle(ChatFormatting.GRAY));
            }
        } else if (!holding) {
            this.controlLines(lines, mouseX, mouseY);
        } else {
            this.rested("");
        }
        if (!lines.isEmpty()) {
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

    /** An item's lines: how many are stored, in which containers (and locked away) at once; {@code more}, what a click does. */
    private void itemLines(List<Component> lines, StorageView.Entry entry, boolean more) {
        String k = "gui.nooktech.storage.item.";
        lines.add(Component.translatable(k + "stored", TecText.number(entry.count())).withStyle(ChatFormatting.GOLD));
        // where: the one container by name and place, or how many, as their tiles are edged meanwhile
        List<StorageTile> holders = this.view().holders(entry.resource());
        if (holders.size() == 1) {
            StorageTile holder = holders.getFirst();
            BlockPos pos = holder.pos();
            lines.add(Component.translatable(k + "in_one", holder.name(), pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GRAY));
        } else if (holders.size() > 1) {
            lines.add(Component.translatable(k + "in", TecText.number(holders.size())).withStyle(ChatFormatting.GRAY));
        }
        if (entry.takeable() < entry.count()) {
            lines.add(Component.translatable(k + "locked", TecText.number(entry.count() - entry.takeable())).withStyle(ChatFormatting.GRAY));
        }
        if (entry.takeable() > 0 && more) {
            lines.add(Component.translatable(k + "hint").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** A container's lines: its name, where it is, how full and how set, at once; {@code more}, what a click does. */
    private void tileLines(List<Component> lines, StorageTile tile, boolean holding, boolean more) {
        String k = "gui.nooktech.storage.tile.";
        lines.add(tile.name());
        lines.add(where(tile).copy().withStyle(ChatFormatting.GRAY));
        if (tile.guarded()) {
            lines.add(Component.translatable(k + (tile.guard() == 2 ? "keyed" : "claimed")).withColor(FULL));
            lines.add(Component.translatable(k + "guarded.hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        lines.add(Component.translatable(k + "fill", TecText.number(tile.used()), TecText.number(tile.slots()), tile.fill() / 10)
                .withStyle(ChatFormatting.GRAY));
        if (tile.full()) {
            lines.add(Component.translatable(k + "full").withColor(FULL));
        }
        StorageSettings settings = tile.settings();
        if (settings.locked()) {
            lines.add(Component.translatable(k + "locked").withColor(BRASS_LIT));
        }
        if (settings.insert() != 0 || settings.extract() != 0) {
            lines.add(Component.translatable(k + "priority", signed(settings.insert()), signed(settings.extract())).withStyle(ChatFormatting.GRAY));
        }
        if (!more) {
            return;
        }
        if (holding) {
            lines.add(Component.translatable(k + "put").withColor(BRASS_LIT));
        } else {
            lines.add(Component.translatable(k + "hint").withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.translatable(k + "hint.lock").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static String signed(int value) {
        return value > 0 ? "+" + value : Integer.toString(value);
    }

    /**
     * The buttons, tabs and settings, once the pointer rests on one: its name (and a warning), and with the hints shown
     * what it does. A settings label cut short says itself in full at once.
     */
    private void controlLines(List<Component> lines, int mouseX, int mouseY) {
        String k = "gui.nooktech.storage.";
        List<Component> name = new ArrayList<>();
        List<Component> about = new ArrayList<>();
        String over = "";
        if (this.in(mouseX, mouseY, ALL_X, TOP_Y, 17, TOP_H)) {
            over = "all";
            name.add(Component.translatable(k + "all"));
        } else if (this.in(mouseX, mouseY, NONE_X, TOP_Y, 17, TOP_H)) {
            over = "none";
            name.add(Component.translatable(k + "none"));
        } else if (this.in(mouseX, mouseY, SORT_X, TOP_Y, 18, TOP_H)) {
            over = "sort";
            name.add(Component.translatable(k + "sort", Component.translatable(k + "sort." + StorageList.sort.name().toLowerCase(java.util.Locale.ROOT))));
        } else if (this.in(mouseX, mouseY, DIR_X, TOP_Y, 18, TOP_H)) {
            over = "direction";
            name.add(Component.translatable(StorageList.descending ? k + "descending" : k + "ascending"));
        } else if (this.in(mouseX, mouseY, SEARCH_X, TOP_Y, SEARCH_W, TOP_H)) {
            over = "search";
            name.add(Component.translatable(k + "search"));
            about.add(Component.translatable(k + "search.syntax").withStyle(ChatFormatting.GRAY));
            if (StorageList.jeiSetText != null) {
                about.add(Component.translatable(k + "search.jei").withStyle(ChatFormatting.GRAY));
            }
            about.add(Component.translatable(k + "search.clear").withStyle(ChatFormatting.DARK_GRAY));
        } else if (this.in(mouseX, mouseY, HELP_X, STATUS_Y - 1, HELP_SIZE, HELP_SIZE)) {
            over = "hints"; // the switch says what it does whatever it is set to
            name.add(Component.translatable(hints() ? k + "hints.on" : k + "hints.off"));
            name.add(Component.translatable(hints() ? k + "hints.hide" : k + "hints.show").withStyle(ChatFormatting.GRAY));
        } else {
            Tab tabOver = this.tabAt(mouseX, mouseY);
            if (tabOver != Tab.NONE) {
                over = "tab:" + tabOver;
                name.add(Component.translatable(tabOver == Tab.CRAFTING ? k + "crafting" : k + "settings"));
                about.add(Component.translatable((tabOver == Tab.CRAFTING ? k + "crafting" : k + "settings") + ".tooltip").withStyle(ChatFormatting.GRAY));
            } else if (tab == Tab.CRAFTING && this.in(mouseX, mouseY, SIDE_X + SIDE_W - 19, 3, 13, 11)) {
                over = "clear_grid";
                name.add(Component.translatable(k + "clear_grid"));
            } else if (tab == Tab.SETTINGS) {
                over = this.settingsControlLines(lines, name, about, mouseX, mouseY);
            }
        }
        if (this.rested(over) && !over.isEmpty()) {
            lines.addAll(name);
            if (hints()) {
                lines.addAll(about);
            }
        }
    }

    /** The containers the settings page sets: those chosen, or every one while all are (guarded ones are not set). */
    private List<StorageTile> settingsTiles() {
        return this.view().chosenTiles().stream().filter(tile -> !tile.guarded()).toList();
    }

    /**
     * The settings page under the pointer: a label cut short in full at once (into {@code lines}); what a row does over
     * its label, and over its buttons and number a short line each - the label's words were crowding the list
     * (the user, 2026-10-31). The key of the part the pointer is on, "" for none.
     */
    private String settingsControlLines(List<Component> lines, List<Component> name, List<Component> about, int mouseX, int mouseY) {
        String k = "gui.nooktech.storage.settings.";
        List<StorageTile> chosen = this.settingsTiles();
        if (chosen.isEmpty()) {
            return "";
        }
        for (Cut cut : this.cuts) {
            if (this.in(mouseX, mouseY, cut.x(), cut.y(), cut.w(), cut.h())) {
                lines.addAll(cut.lines());
            }
        }
        if (this.in(mouseX, mouseY, SIDE_X + 8, SET_LOCK_Y, SIDE_W - 16, SET_ROW_H)) {
            about.add(Component.translatable(k + "lock.tooltip"));
            return "lock";
        }
        for (int row = 0; row < 2; row++) {
            int label = row == 0 ? SET_IN_Y : SET_OUT_Y;
            int ry = label + 10;
            String part;
            if (this.in(mouseX, mouseY, SIDE_X + 8, label, SIDE_W - 16, 10)) {
                part = "label";
                about.add(Component.translatable(k + (row == 0 ? "insert" : "extract") + ".tooltip"));
            } else if (this.in(mouseX, mouseY, SIDE_X + 8, ry, 16, SET_ROW_H)) {
                part = "minus";
                about.add(Component.translatable(k + "minus").withStyle(ChatFormatting.GRAY));
            } else if (this.in(mouseX, mouseY, SIDE_X + SIDE_W - 24, ry, 16, SET_ROW_H)) {
                part = "plus";
                about.add(Component.translatable(k + "plus").withStyle(ChatFormatting.GRAY));
            } else if (this.in(mouseX, mouseY, SIDE_X + 26, ry, SIDE_W - 52, SET_ROW_H)) {
                part = "number";
                about.add(Component.translatable(k + "zero").withStyle(ChatFormatting.GRAY));
            } else {
                continue;
            }
            int r = row;
            if (chosen.stream().map(tile -> r == 0 ? tile.settings().insert() : tile.settings().extract()).distinct().count() > 1) {
                name.add(Component.translatable(k + "mixed").withColor(WARN)); // what a click will do, hints or none
            }
            return "priority:" + row + ":" + part;
        }
        return "";
    }

    private Tab tabAt(double mouseX, double mouseY) {
        for (Tab each : new Tab[] {Tab.CRAFTING, Tab.SETTINGS}) {
            if (this.in(mouseX, mouseY, this.tabX(), TAB_Y + (each.ordinal() - 1) * (TAB_H + 2), TAB_W, TAB_H)) {
                return each;
            }
        }
        return Tab.NONE;
    }

    // ---- input

    private void send(int op, int a, int b, ItemResource resource, List<Integer> ids) {
        ClientPacketDistributor.sendToServer(new StoragePayloads.Action(this.menu.containerId, op, a, b, resource, ids));
    }

    private void sendChoice() {
        StorageView view = this.view();
        this.send(StorageMenu.CHOOSE, view.allChosen() ? 1 : 0, 0, ItemResource.EMPTY, view.allChosen() ? List.of() : view.chosenIds());
        this.listScroll = 0;
    }

    private void click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        this.carryingFromSlot = false;
        this.tabPressed = false;
        if (this.search != null && !this.in(mx, my, SEARCH_X, TOP_Y, SEARCH_W, TOP_H)) {
            this.search.setFocused(false);
        }
        if (this.in(mx, my, SEARCH_X, TOP_Y, SEARCH_W, TOP_H) && this.search != null) {
            if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
                this.search.setValue("");
            }
            this.search.setFocused(true);
            this.setFocused(this.search);
            return super.mouseClicked(event, doubleClick) || true;
        }
        // a Shift-drag starts here: the click itself takes what it is on, the drag what it passes over after
        this.frozen = button == InputConstants.MOUSE_BUTTON_LEFT && event.hasShiftDown() && this.menu.getCarried().isEmpty()
                && this.overList(mx, my) ? List.copyOf(this.list.of(this.view())) : null;
        this.sweptItems.clear();
        this.sweptSlots.clear();
        this.sweptCell = this.listCell(mx, my);
        StorageList.Shown pressed = this.shownAt(mx, my);
        if (pressed != null) {
            this.sweptItems.add(pressed.entry().resource());
        }
        if (this.getRawHoveredSlot() != null) {
            this.sweptSlots.add(this.getRawHoveredSlot().index);
        }
        Tab over = this.tabAt(mx, my);
        if (over != Tab.NONE) {
            this.tabPressed = true;
            this.open(tab == over ? Tab.NONE : over);
            this.click();
            return true;
        }
        if (this.topRowClicked(mx, my)) {
            return true;
        }
        if (this.in(mx, my, HELP_X, STATUS_Y - 1, HELP_SIZE, HELP_SIZE)) {
            TecClientConfig.setStorageHints(!TecClientConfig.storageHints());
            this.click();
            return true;
        }
        if (this.sideOpen() && this.sideClicked(mx, my, event)) {
            return true;
        }
        // a scroll bar taken hold of
        if (this.in(mx, my, TILE_BAR_X, TILES_Y, BAR_W, TILE_ROWS * TILE) && this.maxTileScroll() > 0) {
            this.dragging = 1;
            this.dragTo(my);
            return true;
        }
        if (this.in(mx, my, LIST_BAR_X, LIST_Y, BAR_W, ROWS * TILE) && this.maxListScroll() > 0) {
            this.dragging = 2;
            this.dragTo(my);
            return true;
        }
        boolean holding = !this.menu.getCarried().isEmpty();
        StorageTile tile = this.tileAt(mx, my);
        if (tile != null) {
            if (holding) {
                this.send(StorageMenu.PUT, tile.id(), button == InputConstants.MOUSE_BUTTON_RIGHT ? StorageMenu.PUT_ONE : StorageMenu.PUT_ALL,
                        ItemResource.EMPTY, List.of());
            } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
                this.send(StorageMenu.LOCK, tile.settings().locked() ? 0 : 1, 0, ItemResource.EMPTY, List.of(tile.id()));
                this.click();
            } else if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                StorageView view = this.view();
                if (event.hasShiftDown()) {
                    view.chooseRange(tile.id(), event.hasControlDown());
                } else if (event.hasControlDown()) {
                    view.toggle(tile.id());
                } else if (!view.allChosen() && view.chosenTiles().size() == 1 && view.isChosen(tile.id()) && doubleClick) {
                    view.chooseAll(); // a double click on the one shown shows them all again
                } else {
                    view.chooseOnly(tile.id());
                }
                this.sendChoice();
                this.click();
            }
            return true;
        }
        if (this.overList(mx, my)) {
            if (holding) {
                this.send(StorageMenu.PUT, StorageMenu.LIST, button == InputConstants.MOUSE_BUTTON_RIGHT ? StorageMenu.PUT_ONE : StorageMenu.PUT_ALL,
                        ItemResource.EMPTY, List.of());
                return true;
            }
            StorageList.Shown item = this.shownAt(mx, my);
            if (item != null && item.entry().takeable() > 0 && this.view().state() == StoragePayloads.WORKING) {
                int how = event.hasShiftDown() ? StorageMenu.TAKE_TO_INVENTORY
                        : button == InputConstants.MOUSE_BUTTON_RIGHT ? StorageMenu.TAKE_HALF : StorageMenu.TAKE_STACK;
                if (button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT) {
                    this.send(StorageMenu.TAKE, how, 0, item.entry().resource(), List.of());
                }
            }
            return true;
        }
        Slot slot = this.getRawHoveredSlot();
        boolean picks = !holding && slot != null && slot.hasItem() && button == InputConstants.MOUSE_BUTTON_LEFT && !event.hasShiftDown();
        boolean done = super.mouseClicked(event, doubleClick);
        this.carryingFromSlot = picks;
        return done;
    }

    /** The search row's buttons: all, none, the sort and its direction. */
    private boolean topRowClicked(double mx, double my) {
        StorageView view = this.view();
        if (this.in(mx, my, ALL_X, TOP_Y, 17, TOP_H)) {
            view.chooseAll();
            this.sendChoice();
        } else if (this.in(mx, my, NONE_X, TOP_Y, 17, TOP_H)) {
            view.chooseNone();
            this.sendChoice();
        } else if (this.in(mx, my, SORT_X, TOP_Y, 18, TOP_H)) {
            StorageList.sort = StorageList.sort.next();
            StorageList.descending = StorageList.sort == StorageList.Sort.COUNT; // each its natural way round to start
        } else if (this.in(mx, my, DIR_X, TOP_Y, 18, TOP_H)) {
            StorageList.descending = !StorageList.descending;
        } else {
            return false;
        }
        this.click();
        return true;
    }

    /** The side panel's controls; a click anywhere else on it is kept from falling through. */
    private boolean sideClicked(double mx, double my, MouseButtonEvent event) {
        if (!this.in(mx, my, SIDE_X + 4, 0, SIDE_W - 4, SIDE_H)) {
            return false;
        }
        if (tab == Tab.CRAFTING) {
            if (this.in(mx, my, SIDE_X + SIDE_W - 19, 3, 13, 11)) {
                this.send(StorageMenu.CLEAR_GRID, 0, 0, ItemResource.EMPTY, List.of());
                this.click();
                return true;
            }
            return false; // its slots are the menu's
        }
        List<StorageTile> chosen = this.settingsTiles();
        if (chosen.isEmpty()) {
            return true;
        }
        List<Integer> ids = chosen.stream().map(StorageTile::id).toList();
        StorageTile first = chosen.get(0);
        if (this.in(mx, my, SIDE_X + 8, SET_LOCK_Y, SIDE_W - 16, SET_ROW_H)) {
            boolean locked = chosen.stream().allMatch(tile -> tile.settings().locked());
            this.send(StorageMenu.LOCK, locked ? 0 : 1, 0, ItemResource.EMPTY, ids);
            this.click();
            return true;
        }
        int step = event.hasShiftDown() ? 10 : 1;
        for (int row = 0; row < 2; row++) {
            int ry = (row == 0 ? SET_IN_Y : SET_OUT_Y) + 10;
            int now = row == 0 ? first.settings().insert() : first.settings().extract();
            int to = Integer.MIN_VALUE;
            if (this.in(mx, my, SIDE_X + 8, ry, 16, SET_ROW_H)) {
                to = now - step;
            } else if (this.in(mx, my, SIDE_X + SIDE_W - 24, ry, 16, SET_ROW_H)) {
                to = now + step;
            } else if (this.in(mx, my, SIDE_X + 26, ry, SIDE_W - 52, SET_ROW_H) && event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                to = 0;
            }
            if (to != Integer.MIN_VALUE) {
                this.send(StorageMenu.PRIORITY, row, StorageSettings.clamp(to), ItemResource.EMPTY, ids);
                this.click();
                return true;
            }
        }
        return true;
    }

    private void dragTo(double my) {
        if (this.dragging == 1) {
            int max = this.maxTileScroll();
            double at = (my - this.topPos - TILES_Y) / (TILE_ROWS * TILE);
            this.tileScroll = Clamp.clamp((int) Math.round(at * (max + 1) - 0.5), 0, max);
        } else if (this.dragging == 2) {
            int max = this.maxListScroll();
            double at = (my - this.topPos - LIST_Y) / (ROWS * TILE);
            this.listScroll = Clamp.clamp((int) Math.round(at * (max + 1) - 0.5), 0, max);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging != 0) {
            this.dragTo(event.y());
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.hasShiftDown() && this.menu.getCarried().isEmpty() && shiftDrag()) {
            this.sweep(event.x(), event.y());
        }
        return super.mouseDragged(event, dx, dy);
    }

    /** Nookworks' own setting for its Shift+drag (on by default), followed here. */
    private static boolean shiftDrag() {
        try {
            return dev.nookworks.client.NookworksClientConfig.SHIFT_DRAG.getAsBoolean();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    /**
     * Shift held, the left button dragged on from a click (the user, 2026-10-31: Nookworks' chests and Storage Barrels
     * have it, so the terminal should): each item of the list it passes over goes into the inventory, a stack each, as a
     * Shift-click on it does - once a drag, as the pointer comes into its cell, the list held as it was seen until the
     * button is let go (frozen; from the click, or from where a drag begun in the inventory first comes onto the list, so
     * the items taken do not close up under the pointer and leave the next one out); each slot passed over is
     * quick-moved, as Nookworks' Shift+drag does on its own screens (not a crafting result; none when Mouse Tweaks, which
     * moves slots itself, is installed).
     */
    private void sweep(double mx, double my) {
        int cell = this.listCell(mx, my);
        if (cell >= 0) {
            if (this.frozen == null) {
                this.frozen = List.copyOf(this.list.of(this.view()));
            }
            if (cell != this.sweptCell) {
                this.sweptCell = cell;
                StorageList.Shown item = this.shownAt(mx, my);
                if (item != null && item.entry().takeable() > 0 && this.view().state() == StoragePayloads.WORKING
                        && this.sweptItems.add(item.entry().resource())) {
                    this.send(StorageMenu.TAKE, StorageMenu.TAKE_TO_INVENTORY, 0, item.entry().resource(), List.of());
                }
            }
            return;
        }
        this.sweptCell = -1;
        Slot slot = this.getRawHoveredSlot();
        if (MOUSE_TWEAKS || slot == null || !slot.hasItem() || !this.sweptSlots.add(slot.index) || !slot.mayPlace(slot.getItem())
                || this.minecraft.gameMode == null || this.minecraft.player == null) {
            return;
        }
        this.minecraft.gameMode.handleContainerInput(this.menu.containerId, slot.index, 0, ContainerInput.QUICK_MOVE, this.minecraft.player);
    }

    /** Whether the mouse's press was on a side tab: the screen has moved by its release, which is not the slots' (TecScreen#mouseReleased). */
    private boolean tabPressed;

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.frozen = null;
        if (this.tabPressed) {
            this.tabPressed = false;
            return true;
        }
        if (this.dragging != 0) {
            this.dragging = 0;
            return true;
        }
        if (this.carryingFromSlot && !this.menu.getCarried().isEmpty()) {
            this.carryingFromSlot = false;
            StorageTile tile = this.tileAt(event.x(), event.y());
            if (tile != null) {
                this.send(StorageMenu.PUT, tile.id(), StorageMenu.PUT_ALL, ItemResource.EMPTY, List.of());
            } else if (this.overList(event.x(), event.y())) {
                this.send(StorageMenu.PUT, StorageMenu.LIST, StorageMenu.PUT_ALL, ItemResource.EMPTY, List.of());
            }
        }
        this.carryingFromSlot = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int steps = (int) Math.signum(scrollY);
        if (steps != 0 && (this.overList(x, y) || this.in(x, y, LIST_BAR_X, LIST_Y, BAR_W, ROWS * TILE))) {
            this.listScroll = Clamp.clamp(this.listScroll - steps, 0, this.maxListScroll());
            return true;
        }
        if (steps != 0 && this.in(x, y, TILES_X, TILES_Y, TILE_COLS * TILE + BAR_W + 1, TILE_ROWS * TILE)) {
            this.tileScroll = Clamp.clamp(this.tileScroll - steps, 0, this.maxTileScroll());
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    /** While the search box has the keys, everything typed goes into it (the inventory key too); Escape still closes. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.search != null && this.search.isFocused() && !event.isEscape()) {
            if (this.search.keyPressed(event)) {
                return true;
            }
            return this.search.canConsumeInput() || super.keyPressed(event);
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (this.search != null && this.search.isFocused()) {
            return this.search.charTyped(event);
        }
        return super.charTyped(event);
    }

    /** A click on the side panel or the tabs is on the screen: what is held is not thrown out there. */
    @Override
    protected boolean hasClickedOutside(double mx, double my) {
        if (this.sideOpen() && this.in(mx, my, SIDE_X, 0, SIDE_W, SIDE_H)) {
            return false;
        }
        if (this.in(mx, my, this.tabX(), TAB_Y, TAB_W, TAB_H * 2 + 2)) {
            return false;
        }
        return super.hasClickedOutside(mx, my);
    }

    @Override
    public void removed() {
        super.removed();
        this.menu.showCrafting(false);
    }

    /**
     * How large a long count of {@code width} is drawn, as at Nookworks' barrel: three quarters of its size at most, in
     * whole screen pixels, small enough to stand within {@link #COUNT_ROOM}.
     */
    private float countScale(int width) {
        int gui = (int) Math.round(this.minecraft.getWindow().getGuiScale());
        for (int pixels = gui * 3 / 4; pixels >= 1; pixels--) {
            if (width * pixels <= COUNT_ROOM * gui) {
                return (float) pixels / gui;
            }
        }
        return Math.min(0.75F, (float) COUNT_ROOM / width); // GUI scale 1: no whole screen pixel is small enough
    }
}

package dev.nooktech.client.loom;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.joml.Vector2i;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;

import dev.nooktech.TecNetwork;
import dev.nooktech.client.PoweredLoomScreen;
import dev.nooktech.client.databank.BankMachineScreen;
import dev.nooktech.loom.BannerDesign;
import dev.nooktech.loom.PoweredLoomBlockEntity;
import dev.nooktech.loom.PoweredLoomMenu;
import dev.nooktech.loom.SavedDesigns;
import dev.nookworks.Clamp;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BannerPatternTags;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The Powered Loom's design screen (the user, 2026-12-05: 「説明不要なくらい直感的に使えて、Adobeも真っ青になるくらいの、快適な
 * 機織り機のGUI」): the machine's screen grown for the work, opened from its Design tab and with the same tabs over it, so
 * it reads as that page made large. No inventory: everything on it is the design's.
 * <ul>
 * <li>At the left the banner, large, as it will be woven - or the shield it would make, at a click. Whatever the pointer
 * is on shows there before it is clicked: a pattern laid, a colour, a saved design, a banner of the player's, the
 * design undone, a layer taken off or moved; marked "Preview" while it is not yet the design.</li>
 * <li>In the middle the patterns, each drawn in the colour it would be laid in, on the design's own base - a pattern the
 * loom cannot lay yet veiled and locked - and under them the sixteen dyes, as the dyes themselves, two rows of eight.
 * A line over them says what a click does now.</li>
 * <li>At the right the layers as a list, the top layer first as it lies on the cloth, the base at the bottom and "Add a
 * layer" over the top: a click chooses one, a drag lays it elsewhere, its cross takes it off, its eye hides it (kept,
 * not woven) or shows it again; the pointer on one lights that layer alone on the banner, a hidden one too.</li>
 * <li>Under them the player's own saved designs ({@link SavedDesigns}: kept by their game, at every loom in every world)
 * and the patterned banners they carry, each put on the loom at a click.</li>
 * <li>Over it undo, redo and clear, with Ctrl+Z, Ctrl+Y (or Ctrl+Shift+Z), Delete, the arrow keys and Ctrl+S.</li>
 * </ul>
 * Each change is shown at once and sent whole ({@link TecNetwork.LoomDesign}); what the server sends back is the design
 * from then on, so another player's change at the same loom shows here too. Leaving it for the loom's other tabs keeps
 * the loom's screen open, as a tab does; Esc closes it, as any machine's screen.
 */
public final class LoomDesignScreen extends Screen {
    private static final String K = "gui.nooktech.loom_design.";
    private static final int W = 336;
    private static final int H = 224;
    private static final int TAB_H = 14;
    private static final int TAB_MOST = 88;
    // ---- the banner
    private static final int CANVAS_X = 8;
    private static final int CANVAS_Y = 20;
    private static final int CANVAS_W = 68;
    private static final int CANVAS_H = 128;
    private static final int BADGE_Y = 151;
    private static final int VIEW_Y = 163;
    private static final int VIEW_H = 14;
    // ---- the patterns and the dyes
    private static final int TOOLS_X = 82;
    private static final int HINT_Y = 20;
    private static final int TOOLS_W = 148;
    private static final int GRID_Y = 31;
    private static final int CELL_W = 16;
    private static final int CELL_H = 26;
    private static final int COLUMNS = 9;
    private static final int ROWS = 4;
    private static final int COLOURS_Y = 140;
    private static final int SWATCH = 18;
    private static final int ACROSS = 8;
    /** The dyes, in the middle of a well as wide as the patterns'. */
    private static final int SWATCH_X = TOOLS_X + (COLUMNS * CELL_W + 4 - ACROSS * SWATCH) / 2;
    // ---- the layers
    private static final int LIST_X = 236;
    private static final int LIST_Y = 31;
    private static final int ROW_W = 92;
    private static final int ROW_H = 18;
    /** A layer's eye, in a column of its own at the row's left; its banner and its name after it. */
    private static final int EYE_W = 12;
    private static final int ROW_ART = EYE_W + 2;
    private static final int ROW_TEXT = ROW_ART + 11;
    // ---- saved designs and the player's banners
    private static final int SHELF_CAPTION_Y = 182;
    private static final int SHELF_Y = 193;
    private static final int THUMB_W = 12;
    private static final int THUMB_H = 22;
    private static final int SAVED_X = 8;
    private static final int SAVED_END = 228;
    private static final int HELD_X = 236;
    private static final int HELD_END = 328;
    // ---- undo, redo, clear
    private static final int TOOL_Y = 3;
    private static final int TOOL_W = 16;
    private static final int TOOL_H = 12;
    private static final int UNDO_X = W - 62;
    private static final int REDO_X = W - 44;
    private static final int CLEAR_X = W - 24;
    private static final int HISTORY = 64;
    /** The widest a tooltip's line runs before it wraps, so it stays clear of the banner. */
    private static final int TOOLTIP_W = 170;
    /** What a tooltip's line may be broken after. */
    private static final String BREAKS = " 、。・，：；！？,;:";
    // ---- colours: the add-on's machine screens' (BankMachineScreen)
    private static final int CHOSEN = 0xFF3A3222;
    private static final int HOVER = 0xFF2E333A;
    private static final int BRASS = 0xFFB08A3E;
    private static final int THUMB = 0xFF7E858F;
    private static final int WELL = 0xFF15171B;
    private static final int MISSING = 0xFFFF6A5A;
    private static final int LOCKED = 0xC01B1D21;
    private static final int FAINT = 0x46;
    /** A hidden layer's own banner in its row, and its name. */
    private static final int HIDDEN_ART = 0x50;
    private static final int HIDDEN_TEXT = 0xFF5E636B;
    /** The rows of the layer list that are no layer. */
    private static final int NEW = -1;
    private static final int BASE = 0;

    private static final String[] UNDO_ICON = {
            "..#....",
            ".##....",
            "######.",
            ".##...#",
            "..#...#",
            "......#",
            "..####."};
    private static final String[] CLEAR_ICON = {
            "..###..",
            "#######",
            ".#####.",
            ".#.#.#.",
            ".#.#.#.",
            ".#.#.#.",
            ".#####."};
    private static final String[] PLUS_ICON = {
            "..#..",
            "..#..",
            "#####",
            "..#..",
            "..#.."};
    private static final String[] CROSS_ICON = {
            "#...#",
            ".#.#.",
            "..#..",
            ".#.#.",
            "#...#"};
    private static final String[] EYE_ICON = {
            "..#####..",
            ".#..#..#.",
            "#..###..#",
            ".#..#..#.",
            "..#####.."};
    private static final String[] SHUT_EYE_ICON = {
            ".........",
            "#.......#",
            ".#######.",
            "..#.#.#..",
            "........."};
    private static final String[] LOCK_ICON = {
            ".###.",
            "#...#",
            "#####",
            "##.##",
            "#####"};

    /** The colour a new layer is laid in, the last one clicked: kept while the game runs. */
    private static DyeColor brush = DyeColor.BLACK;
    /** Whether the banner is shown as the shield it would make: kept while the game runs. */
    private static boolean shieldView;

    private final PoweredLoomMenu menu;
    /** The patterns the grid offers, in its order; null until first wanted. */
    private @Nullable List<Holder<BannerPattern>> choices;
    /** The item that gives each pattern a loom lays only with one. */
    private final Map<Holder<BannerPattern>, Item> needs = new HashMap<>();
    private final Component machine;
    private int left;
    private int top;
    /** The design as this screen shows it set: what it last sent, or the server's when it changed it otherwise. */
    private BannerDesign working;
    /** What it sent and heard back. */
    private final dev.nooktech.machine.Echo<BannerDesign> echo;
    private final Deque<BannerDesign> undo = new ArrayDeque<>();
    private final Deque<BannerDesign> redo = new ArrayDeque<>();
    /** The row chosen in the layer list: {@link #NEW}, {@link #BASE} or a layer from 1. */
    private int selected;
    private int gridScroll;
    private int savedScroll;
    private int heldScroll;
    /** The layer pressed in the list (from 0), and where; dragged once the pointer has moved a little. */
    private int pressed = -1;
    private double pressedY;
    private boolean dragging;
    /** The design the pressed layer was taken up from: changed under it (a key, another player), the drag ends. */
    private @Nullable BannerDesign pressedOn;
    private int mouseX;
    private int mouseY;
    /** Set while this screen gives way to the loom's own: the menu stays open under it. */
    private boolean toLoom;

    private enum Kind { NONE, TAB_WORK, TAB_BANK, UNDO, REDO, CLEAR, PATTERN, COLOUR, ROW, ROW_OFF, EYE, VIEW, SAVE, SAVED, SAVED_OFF, HELD }

    private record Hit(Kind kind, int index) {
        static final Hit NONE = new Hit(Kind.NONE, 0);
    }

    /** A banner the player carries, its design to copy. */
    private record Held(ItemStack banner, BannerDesign design) {}

    public LoomDesignScreen(PoweredLoomMenu menu, Component machine) {
        super(Component.translatable("gui.nooktech.powered_loom.tab.design"));
        this.menu = menu;
        this.machine = machine;
        this.working = menu.design();
        this.echo = new dev.nooktech.machine.Echo<>(this.working);
        this.selected = this.working.layers().size() < BannerDesign.MAX ? NEW : this.working.layers().size();
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = Math.max(TAB_H, (this.height - H + TAB_H) / 2);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Drawn over the world as a machine's screen is: the world dimmed, not blurred. */
    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.player.containerMenu != this.menu) {
            this.minecraft.gui.setScreen(null); // closed by the server: the loom broken, or out of reach
            return;
        }
        this.working = this.echo.tick(this.menu.design(), this.working);
        this.selected = this.fit(this.selected);
    }

    @Override
    public void onClose() {
        this.minecraft.player.closeContainer();
    }

    /** Closed, the menu is let go on this side as a machine's screen lets it go; not when the loom's own screen takes over. */
    @Override
    public void removed() {
        if (!this.toLoom && this.minecraft.player != null) {
            this.menu.removed(this.minecraft.player);
        }
    }

    // ---------------------------------------------------------------- the design

    private List<BannerDesign.Layer> layers() {
        return this.working.layers();
    }

    /** {@code row} kept to the rows there are. */
    private int fit(int row) {
        int layers = this.layers().size();
        if (row == NEW) {
            return layers < BannerDesign.MAX ? NEW : layers;
        }
        return Clamp.clamp(row, BASE, layers);
    }

    private boolean onLayer() {
        return this.selected >= 1 && this.selected <= this.layers().size();
    }

    /** The colour a click on a pattern lays it in: the chosen layer's, else the brush. */
    private DyeColor layingColour() {
        return this.onLayer() ? this.layers().get(this.selected - 1).colour() : brush;
    }

    /** The design after a click on {@code pattern}: the chosen layer's pattern changed (shown, if it was hidden), or a layer laid on top. */
    private BannerDesign withPattern(Holder<BannerPattern> pattern) {
        var key = pattern.unwrapKey();
        if (key.isEmpty() || !this.menu.has(pattern)) {
            return this.working;
        }
        BannerDesign.Layer laid = new BannerDesign.Layer(key.get().identifier(), this.layingColour());
        return this.onLayer() ? this.working.set(this.selected - 1, laid) : this.working.added(laid);
    }

    /** The design after a click on {@code colour}: the base's or the chosen layer's colour (shown, if it was hidden); none for a layer to come. */
    private BannerDesign withColour(DyeColor colour) {
        if (this.selected == BASE) {
            return this.working.withBase(colour);
        }
        if (this.onLayer()) {
            BannerDesign.Layer layer = this.layers().get(this.selected - 1);
            return this.working.set(this.selected - 1, new BannerDesign.Layer(layer.pattern(), colour));
        }
        return this.working;
    }

    private BannerDesign cleared() {
        return new BannerDesign(this.working.base(), List.of());
    }

    /** Makes {@code next} the design: shown at once, sent whole, the one before kept to undo. */
    private void apply(BannerDesign next, SoundEvent sound) {
        if (next.equals(this.working)) {
            return;
        }
        this.undo.push(this.working);
        while (this.undo.size() > HISTORY) {
            this.undo.removeLast();
        }
        this.redo.clear();
        this.send(next);
        this.play(sound, 1.0F);
    }

    private void send(BannerDesign next) {
        this.working = next;
        this.echo.sent(next);
        ClientPacketDistributor.sendToServer(new TecNetwork.LoomDesign(this.menu.containerId, next));
        this.selected = this.fit(this.selected);
    }

    private void undo() {
        if (!this.undo.isEmpty()) {
            this.redo.push(this.working);
            this.bringBack(this.undo.pop());
            this.play(SoundEvents.UI_BUTTON_CLICK.value(), 0.9F);
        }
    }

    private void redo() {
        if (!this.redo.isEmpty()) {
            this.undo.push(this.working);
            this.bringBack(this.redo.pop());
            this.play(SoundEvents.UI_BUTTON_CLICK.value(), 1.1F);
        }
    }

    /** A design undone or done again made the design, the layer chosen still chosen wherever it now lies. */
    private void bringBack(BannerDesign design) {
        BannerDesign.Layer chosen = this.onLayer() ? this.layers().get(this.selected - 1) : null;
        this.send(design);
        int at = chosen == null ? -1 : design.layers().indexOf(chosen);
        if (at >= 0) {
            this.selected = at + 1;
        }
    }

    private void removeLayer(int layer) {
        this.apply(this.working.removed(layer), SoundEvents.UI_BUTTON_CLICK.value());
        this.selected = this.fit(layer >= this.layers().size() ? this.layers().size() : layer + 1);
        if (this.layers().isEmpty()) {
            this.selected = NEW;
        }
    }

    private void save() {
        if (!this.layers().isEmpty()) {
            DesignLibrary.save(this.working);
            this.savedScroll = 0;
            this.play(SoundEvents.UI_LOOM_TAKE_RESULT, 1.0F);
        }
    }

    private void play(SoundEvent sound, float pitch) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(sound), pitch, 0.25F));
    }

    // ---------------------------------------------------------------- what is where

    /**
     * The patterns the grid offers: first those a loom lays with no item, in the order the game's own loom shows them
     * (its tag's, like beside like), then those an item gives, as the items come; never one that nothing lets a loom
     * lay (the base's, which is the cloth itself).
     */
    private List<Holder<BannerPattern>> choices() {
        if (this.choices == null) {
            Map<ResourceKey<BannerPattern>, Holder<BannerPattern>> known = new LinkedHashMap<>();
            for (Holder<BannerPattern> pattern : this.menu.patterns()) {
                pattern.unwrapKey().ifPresent(key -> known.put(key, pattern));
            }
            Map<ResourceKey<BannerPattern>, Holder<BannerPattern>> order = new LinkedHashMap<>();
            Minecraft.getInstance().level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN).get(BannerPatternTags.NO_ITEM_REQUIRED)
                    .ifPresent(plain -> plain.forEach(pattern -> pattern.unwrapKey().filter(known::containsKey).ifPresent(key -> order.put(key, known.get(key)))));
            for (Item item : BuiltInRegistries.ITEM) {
                HolderSet<BannerPattern> given = new ItemStack(item).get(DataComponents.PROVIDES_BANNER_PATTERNS);
                if (given != null) {
                    for (Holder<BannerPattern> pattern : given) {
                        pattern.unwrapKey().filter(known::containsKey).ifPresent(key -> {
                            order.putIfAbsent(key, known.get(key));
                            this.needs.putIfAbsent(known.get(key), item);
                        });
                    }
                }
            }
            this.choices = List.copyOf(order.values());
        }
        return this.choices;
    }

    private boolean in(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= this.left + rx && x < this.left + rx + rw && y >= this.top + ry && y < this.top + ry + rh;
    }

    /** The rows of the layer list, top to bottom: "Add a layer" (while there is room), the top layer down, the base. */
    private List<Integer> rows() {
        List<Integer> rows = new ArrayList<>();
        if (this.layers().size() < BannerDesign.MAX) {
            rows.add(NEW);
        }
        for (int layer = this.layers().size(); layer >= 1; layer--) {
            rows.add(layer);
        }
        rows.add(BASE);
        return rows;
    }

    private int rowY(int row) {
        return LIST_Y + this.rows().indexOf(row) * ROW_H;
    }

    private List<BannerDesign> saved() {
        return DesignLibrary.designs();
    }

    /** The banners with patterns the player carries, each design once. */
    private List<Held> held() {
        List<Held> held = new ArrayList<>();
        Inventory inventory = this.minecraft.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            BannerDesign design = BannerDesign.of(stack);
            if (design != null && !design.layers().isEmpty() && held.stream().noneMatch(h -> h.design().equals(design))) {
                held.add(new Held(stack, design));
            }
        }
        return held;
    }

    private int shelfRoom(int from, int end) {
        return (end - from) / THUMB_W;
    }

    private List<Integer> tabs() {
        return this.menu.bankState() != 0 ? List.of(0, 1, 2) : List.of(0, 1);
    }

    private Component tabTitle(int tab) {
        return switch (tab) {
            case 0 -> Component.translatable("gui.nooktech.powered_loom.tab.work");
            case 1 -> this.title;
            default -> Component.translatable("gui.nooktech.enchanter.bank.tab");
        };
    }

    private int tabWidth(int tab) {
        return Math.max(24, Math.min(TAB_MOST, this.font.width(this.tabTitle(tab)) + 12));
    }

    private int tabX(int tab) {
        int x = 4;
        for (int before = 0; before < tab; before++) {
            x += this.tabWidth(before) + 2;
        }
        return x;
    }

    /** What is under the pointer at ({@code x}, {@code y}). */
    private Hit hit(double x, double y) {
        for (int tab : this.tabs()) {
            if (tab != 1 && x >= this.left + this.tabX(tab) && x < this.left + this.tabX(tab) + this.tabWidth(tab) && y >= this.top - TAB_H && y < this.top) {
                return new Hit(tab == 0 ? Kind.TAB_WORK : Kind.TAB_BANK, 0);
            }
        }
        if (this.in(x, y, UNDO_X, TOOL_Y, TOOL_W, TOOL_H)) {
            return new Hit(Kind.UNDO, 0);
        }
        if (this.in(x, y, REDO_X, TOOL_Y, TOOL_W, TOOL_H)) {
            return new Hit(Kind.REDO, 0);
        }
        if (this.in(x, y, CLEAR_X, TOOL_Y, TOOL_W, TOOL_H)) {
            return new Hit(Kind.CLEAR, 0);
        }
        if (this.in(x, y, CANVAS_X, VIEW_Y, CANVAS_W, VIEW_H)) {
            return new Hit(Kind.VIEW, (int) (x - this.left - CANVAS_X) / (CANVAS_W / 2));
        }
        if (this.in(x, y, TOOLS_X, GRID_Y, COLUMNS * CELL_W, ROWS * CELL_H)) {
            int column = (int) (x - this.left - TOOLS_X) / CELL_W;
            int row = (int) (y - this.top - GRID_Y) / CELL_H;
            int index = (this.gridScroll + row) * COLUMNS + column;
            return index >= 0 && index < this.choices().size() ? new Hit(Kind.PATTERN, index) : Hit.NONE;
        }
        if (this.in(x, y, SWATCH_X, COLOURS_Y, ACROSS * SWATCH, 2 * SWATCH)) {
            int column = (int) (x - this.left - SWATCH_X) / SWATCH;
            int row = (int) (y - this.top - COLOURS_Y) / SWATCH;
            return new Hit(Kind.COLOUR, row * ACROSS + column);
        }
        List<Integer> rows = this.rows();
        if (this.in(x, y, LIST_X, LIST_Y, ROW_W, rows.size() * ROW_H)) {
            int row = rows.get((int) (y - this.top - LIST_Y) / ROW_H);
            if (row >= 1 && this.in(x, y, LIST_X, this.rowY(row), EYE_W, ROW_H)) {
                return new Hit(Kind.EYE, row);
            }
            boolean off = row >= 1 && this.in(x, y, LIST_X + ROW_W - 13, this.rowY(row) + 4, 10, 10);
            return new Hit(off ? Kind.ROW_OFF : Kind.ROW, row);
        }
        if (this.in(x, y, SAVED_X, SHELF_Y, THUMB_W, THUMB_H)) {
            return new Hit(Kind.SAVE, 0);
        }
        if (this.in(x, y, SAVED_X + THUMB_W + 2, SHELF_Y, SAVED_END - SAVED_X - THUMB_W - 2, THUMB_H)) {
            int at = this.savedScroll + (int) (x - this.left - SAVED_X - THUMB_W - 2) / THUMB_W;
            if (at >= 0 && at < this.saved().size()) {
                int cx = SAVED_X + THUMB_W + 2 + (at - this.savedScroll) * THUMB_W;
                return new Hit(this.in(x, y, cx + 5, SHELF_Y, 7, 7) ? Kind.SAVED_OFF : Kind.SAVED, at);
            }
            return Hit.NONE;
        }
        if (this.in(x, y, HELD_X, SHELF_Y, HELD_END - HELD_X, THUMB_H)) {
            int at = this.heldScroll + (int) (x - this.left - HELD_X) / THUMB_W;
            return at >= 0 && at < this.held().size() ? new Hit(Kind.HELD, at) : Hit.NONE;
        }
        return Hit.NONE;
    }

    /** The layer a dragged one would be laid at, from where the pointer is over the list (from 0). */
    private int dropAt(double y) {
        int layers = this.layers().size();
        int top = this.rowY(layers);
        int row = (int) Math.floor((y - this.top - top) / ROW_H);
        return Clamp.clamp(layers - 1 - row, 0, layers - 1);
    }

    /** What the banner shows with the pointer at {@code hit}: the design as a click there would leave it. */
    private BannerDesign shown(Hit hit) {
        if (this.dragging()) {
            return this.working.movedTo(this.pressed, this.dropAt(this.mouseY));
        }
        return switch (hit.kind()) {
            case PATTERN -> this.withPattern(this.choices().get(hit.index()));
            case COLOUR -> this.withColour(DyeColor.byId(hit.index()));
            case ROW_OFF -> this.working.removed(hit.index() - 1);
            case EYE -> this.working.toggled(hit.index() - 1);
            case CLEAR -> this.cleared();
            case UNDO -> this.undo.isEmpty() ? this.working : this.undo.peek();
            case REDO -> this.redo.isEmpty() ? this.working : this.redo.peek();
            case SAVED -> this.saved().get(hit.index());
            case HELD -> this.held().get(hit.index()).design();
            default -> this.working;
        };
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        super.extractRenderState(g);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.clampScrolls();
        Hit hit = this.dragging() ? Hit.NONE : this.hit(mouseX, mouseY);
        this.tabs(g, hit);
        MachineStyle.panel(g, this.left, this.top, W, H);
        MachineStyle.bay(g, this.left + 5, this.top + 16, W - 10, H - 21);
        MachineStyle.fitText(g, this.font, this.machine, this.left + 8, this.top + 6, UNDO_X - 14, MachineStyle.TITLE, true);
        this.toolbar(g, hit);
        this.canvas(g, hit);
        this.patterns(g, hit);
        this.colours(g, hit);
        this.layerList(g, hit);
        this.shelves(g, hit);
        this.cursor(g, hit);
        List<Component> lines = new ArrayList<>();
        this.tooltip(lines, hit);
        if (!lines.isEmpty()) {
            List<FormattedCharSequence> wrapped = new ArrayList<>();
            for (Component line : lines) {
                wrapped.addAll(this.wrap(line));
            }
            g.setTooltipForNextFrame(this.font, wrapped, this.clearOfBanner(), mouseX, mouseY, false);
        }
    }

    /**
     * {@code line} in lines no wider than {@link #TOOLTIP_W}, broken after a mark or a space where one fits - Japanese
     * and Chinese have no spaces, and broken anywhere a word was cut in two ("Delete" over two lines) - else anywhere.
     */
    private List<FormattedCharSequence> wrap(Component line) {
        String text = line.getString();
        Style style = line.getStyle();
        List<FormattedCharSequence> lines = new ArrayList<>();
        while (this.font.width(text) > TOOLTIP_W) {
            int cut = -1;
            for (int i = 1; i < text.length(); i++) {
                if (BREAKS.indexOf(text.charAt(i - 1)) >= 0 && this.font.width(text.substring(0, i)) <= TOOLTIP_W) {
                    cut = i;
                }
            }
            if (cut < 0) {
                break;
            }
            lines.add(Component.literal(text.substring(0, cut).strip()).withStyle(style).getVisualOrderText());
            text = text.substring(cut).strip();
        }
        lines.addAll(this.font.split(Component.literal(text).withStyle(style), TOOLTIP_W));
        return lines;
    }

    /**
     * Where a tooltip goes: as anywhere, right of the pointer or else left of it - but never over the banner, which shows
     * what the thing pointed at would do; pushed off it, under the pointer instead.
     */
    private ClientTooltipPositioner clearOfBanner() {
        int keep = this.left + CANVAS_X + CANVAS_W + 4;
        return (screenW, screenH, x, y, w, h) -> {
            int tx = x + 12;
            int ty = y - 12;
            if (tx + w + 4 > screenW) {
                tx = x - 16 - w;
                if (tx < keep && x >= keep) {
                    tx = Clamp.clamp(x - w / 2, keep, Math.max(keep, screenW - w - 4));
                    ty = y + 16;
                }
            }
            tx = Math.max(4, tx);
            if (ty + h + 4 > screenH) {
                ty = ty > y ? y - h - 12 : screenH - h - 4;
            }
            return new Vector2i(tx, Math.max(4, ty));
        };
    }

    private void tabs(GuiGraphicsExtractor g, Hit hit) {
        for (int tab : this.tabs()) {
            int x = this.left + this.tabX(tab);
            int y = this.top - TAB_H;
            int w = this.tabWidth(tab);
            boolean open = tab == 1;
            boolean hover = hit.kind() == (tab == 0 ? Kind.TAB_WORK : Kind.TAB_BANK);
            MachineStyle.button(g, x, y, w, TAB_H, hover, true);
            if (open) {
                g.fill(x + 2, y + TAB_H - 3, x + w - 2, y + TAB_H - 2, MachineStyle.TITLE);
            }
            MachineStyle.fitText(g, this.font, this.tabTitle(tab), x + 4, y + 3, w - 8, open ? MachineStyle.TITLE : hover ? MachineStyle.TEXT : MachineStyle.DIM,
                    false);
        }
    }

    private void toolbar(GuiGraphicsExtractor g, Hit hit) {
        this.tool(g, UNDO_X, UNDO_ICON, false, !this.undo.isEmpty(), hit.kind() == Kind.UNDO);
        this.tool(g, REDO_X, UNDO_ICON, true, !this.redo.isEmpty(), hit.kind() == Kind.REDO);
        this.tool(g, CLEAR_X, CLEAR_ICON, false, !this.layers().isEmpty(), hit.kind() == Kind.CLEAR);
    }

    private void tool(GuiGraphicsExtractor g, int x, String[] icon, boolean mirrored, boolean active, boolean hover) {
        MachineStyle.button(g, this.left + x, this.top + TOOL_Y, TOOL_W, TOOL_H, hover && active, active);
        icon(g, icon, this.left + x + (TOOL_W - 7) / 2, this.top + TOOL_Y + (TOOL_H - 7) / 2, active ? MachineStyle.TEXT : MachineStyle.DIM, mirrored);
    }

    private void canvas(GuiGraphicsExtractor g, Hit hit) {
        BannerDesign shown = this.shown(hit);
        boolean preview = !shown.equals(this.working);
        int lit = hit.kind() == Kind.ROW && hit.index() >= 1 ? hit.index() - 1 : -1;
        int x = this.left + CANVAS_X;
        int y = this.top + CANVAS_Y;
        MachineStyle.well(g, x, y, CANVAS_W, CANVAS_H);
        if (preview) {
            g.outline(x, y, CANVAS_W, CANVAS_H, BRASS);
        }
        // a hidden layer is not drawn - but for the one the pointer is on, lit so it can be found
        List<BannerDesign.Layer> layers = shown.layers();
        java.util.function.IntUnaryOperator alpha = i -> i == lit ? 0xFF : layers.get(i).hidden() ? 0 : lit < 0 ? 0xFF : FAINT;
        if (shieldView) {
            BannerArt.shield(g, x + 4, y + 9, 5.0F, shown.base(), layers, alpha);
        } else {
            BannerArt.cloth(g, x + 4, y + 4, 3.0F, shown.base(), layers, alpha);
        }
        if (preview) {
            g.centeredText(this.font, Component.translatable(K + "preview"), x + CANVAS_W / 2, this.top + BADGE_Y, MachineStyle.TITLE);
        } else {
            Component count = Component.translatable(K + "count.layers", shown.layers().size(), BannerDesign.MAX);
            if (this.font.width(count) <= CANVAS_W) {
                g.centeredText(this.font, count, x + CANVAS_W / 2, this.top + BADGE_Y, MachineStyle.DIM);
            } else { // a language's longer words cut to the banner's width (the review of 2026-12-05)
                MachineStyle.fitText(g, this.font, count, x, this.top + BADGE_Y, CANVAS_W, MachineStyle.DIM, false);
            }
        }
        // the banner, or the shield it makes: each drawn small, the design on it
        for (int half = 0; half < 2; half++) {
            int bx = x + half * (CANVAS_W / 2);
            int by = this.top + VIEW_Y;
            int bw = CANVAS_W / 2 - (half == 0 ? 1 : 0);
            boolean on = (half == 1) == shieldView;
            boolean hover = hit.kind() == Kind.VIEW && hit.index() == half;
            if (on) {
                g.fill(bx, by, bx + bw, by + VIEW_H, BRASS);
                g.fill(bx + 1, by + 1, bx + bw - 1, by + VIEW_H - 1, CHOSEN);
            } else {
                MachineStyle.button(g, bx, by, bw, VIEW_H, hover, true);
            }
            if (half == 0) {
                BannerArt.cloth(g, bx + (bw - 5) / 2, by + 2, 0.25F, this.working.base(), this.working.woven());
            } else {
                BannerArt.shield(g, bx + (bw - 6) / 2, by + 1, 0.5F, this.working.base(), this.working.woven(), i -> 0xFF);
            }
        }
    }

    private Component hint() {
        if (this.dragging()) {
            return Component.translatable(K + "hint.drag");
        }
        if (this.selected == BASE) {
            return Component.translatable(K + "hint.base");
        }
        if (this.onLayer()) {
            return Component.translatable(K + "hint.layer", this.selected);
        }
        return Component.translatable(K + "hint.new");
    }

    private void patterns(GuiGraphicsExtractor g, Hit hit) {
        MachineStyle.fitText(g, this.font, this.hint(), this.left + TOOLS_X, this.top + HINT_Y, TOOLS_W, MachineStyle.TEXT, false);
        List<Holder<BannerPattern>> patterns = this.choices();
        int rows = (patterns.size() + COLUMNS - 1) / COLUMNS;
        this.gridScroll = Clamp.clamp(this.gridScroll, 0, Math.max(0, rows - ROWS));
        int gx = this.left + TOOLS_X;
        int gy = this.top + GRID_Y;
        MachineStyle.well(g, gx - 1, gy - 1, COLUMNS * CELL_W + 6, ROWS * CELL_H + 2);
        // each drawn as it would be laid: in the colour of the layer chosen or the brush (the one under the pointer while
        // a dye is pointed at), on the design's base - on grey where the two are one colour, or it could not be seen
        DyeColor colour = hit.kind() == Kind.COLOUR && this.selected != BASE ? DyeColor.byId(hit.index()) : this.layingColour();
        DyeColor base = hit.kind() == Kind.COLOUR && this.selected == BASE ? DyeColor.byId(hit.index()) : this.working.base();
        if (base == colour) {
            base = colour == DyeColor.GRAY ? DyeColor.LIGHT_GRAY : DyeColor.GRAY;
        }
        int laid = -1;
        if (this.onLayer()) {
            Holder<BannerPattern> current = BannerArt.pattern(this.layers().get(this.selected - 1).pattern());
            laid = current == null ? -1 : patterns.indexOf(current);
        }
        for (int cell = 0; cell < COLUMNS * ROWS; cell++) {
            int index = this.gridScroll * COLUMNS + cell;
            if (index >= patterns.size()) {
                break;
            }
            int cx = gx + cell % COLUMNS * CELL_W;
            int cy = gy + cell / COLUMNS * CELL_H;
            Holder<BannerPattern> pattern = patterns.get(index);
            boolean has = this.menu.has(pattern);
            if (index == laid) {
                g.fill(cx, cy, cx + CELL_W, cy + CELL_H, BRASS);
                g.fill(cx + 1, cy + 1, cx + CELL_W - 1, cy + CELL_H - 1, CHOSEN);
            } else if (hit.kind() == Kind.PATTERN && hit.index() == index && has) {
                g.fill(cx, cy, cx + CELL_W, cy + CELL_H, HOVER);
            }
            var key = pattern.unwrapKey();
            if (key.isPresent()) {
                BannerArt.cloth(g, cx + 2, cy + 1, 0.6F, base, List.of(new BannerDesign.Layer(key.get().identifier(), colour)));
            }
            if (!has) {
                g.fill(cx + 2, cy + 1, cx + 14, cy + 25, LOCKED);
                icon(g, LOCK_ICON, cx + 6, cy + 10, MachineStyle.DIM, false);
            }
        }
        if (rows > ROWS) {
            int track = ROWS * CELL_H;
            int thumb = Math.max(8, track * ROWS / rows);
            int at = (track - thumb) * this.gridScroll / (rows - ROWS);
            g.fill(gx + COLUMNS * CELL_W + 1, gy + at, gx + COLUMNS * CELL_W + 4, gy + at + thumb, THUMB);
        }
    }

    private void colours(GuiGraphicsExtractor g, Hit hit) {
        MachineStyle.well(g, this.left + TOOLS_X - 1, this.top + COLOURS_Y - 1, COLUMNS * CELL_W + 6, 2 * SWATCH + 2);
        int gx = this.left + SWATCH_X;
        int gy = this.top + COLOURS_Y;
        DyeColor now = this.selected == BASE ? this.working.base() : this.layingColour();
        for (DyeColor dye : DyeColor.values()) {
            int cx = gx + dye.getId() % ACROSS * SWATCH;
            int cy = gy + dye.getId() / ACROSS * SWATCH;
            if (dye == now) {
                g.fill(cx, cy, cx + SWATCH, cy + SWATCH, BRASS);
                g.fill(cx + 1, cy + 1, cx + SWATCH - 1, cy + SWATCH - 1, CHOSEN);
            } else if (hit.kind() == Kind.COLOUR && hit.index() == dye.getId()) {
                g.fill(cx, cy, cx + SWATCH, cy + SWATCH, HOVER);
            }
            g.fakeItem(new ItemStack(BannerArt.dye(dye)), cx + 1, cy + 1);
        }
    }

    private Component layerName(BannerDesign.Layer layer) {
        Holder<BannerPattern> pattern = BannerArt.pattern(layer.pattern());
        return pattern == null ? Component.literal(layer.pattern().toString())
                : Component.translatable(pattern.value().translationKey() + "." + layer.colour().getName());
    }

    private void layerList(GuiGraphicsExtractor g, Hit hit) {
        int x = this.left + LIST_X;
        g.text(this.font, Component.translatable(K + "layers"), x, this.top + HINT_Y, MachineStyle.TEXT, false);
        MachineStyle.well(g, x - 1, this.top + LIST_Y - 1, ROW_W + 2, 8 * ROW_H + 2);
        // while a layer is dragged the others make room for it where it would go, as they will lie
        int to = this.dragging() ? this.dropAt(this.mouseY) : -1;
        BannerDesign shown = this.dragging() ? this.working.movedTo(this.pressed, to) : this.working;
        for (int row : this.rows()) {
            int y = this.top + this.rowY(row);
            if (this.dragging() && row == to + 1) {
                g.fill(x + 1, y + 1, x + ROW_W - 1, y + ROW_H - 1, 0xFF101215);
                g.outline(x + 1, y + 1, ROW_W - 2, ROW_H - 2, 0xFF5A4A2A);
                continue;
            }
            boolean hover = !this.dragging() && (hit.kind() == Kind.ROW || hit.kind() == Kind.ROW_OFF || hit.kind() == Kind.EYE) && hit.index() == row;
            boolean chosen = !this.dragging() && row == this.selected;
            if (chosen) {
                g.fill(x, y, x + ROW_W, y + ROW_H, BRASS);
                g.fill(x + 1, y + 1, x + ROW_W - 1, y + ROW_H - 1, CHOSEN);
            } else if (hover) {
                g.fill(x, y, x + ROW_W, y + ROW_H, HOVER);
            }
            this.row(g, shown, row, x, y, hover || chosen, hit.kind() == Kind.ROW_OFF && hit.index() == row, hit.kind() == Kind.EYE && hit.index() == row);
        }
        if (this.dragging()) {
            // the layer itself, under the pointer, kept to the layers' rows
            int y = Clamp.clamp(this.mouseY - ROW_H / 2, this.top + this.rowY(this.layers().size()), this.top + this.rowY(1));
            g.nextStratum();
            g.fill(x - 2, y + 1, x + ROW_W + 2, y + ROW_H + 1, 0x60000000);
            g.fill(x - 2, y - 1, x + ROW_W + 2, y + ROW_H - 1, BRASS);
            g.fill(x - 1, y, x + ROW_W + 1, y + ROW_H - 2, CHOSEN);
            this.row(g, this.working, this.pressed + 1, x, y - 1, true, false, false);
        }
    }

    /**
     * One row of the layer list for {@code design} at ({@code x}, {@code y}): a layer's eye, its banner and its name, and
     * lit its cross; a hidden layer's faint, its eye shut.
     */
    private void row(GuiGraphicsExtractor g, BannerDesign design, int row, int x, int y, boolean lit, boolean overCross, boolean overEye) {
        if (row == NEW) {
            g.fill(x + ROW_ART, y + 1, x + ROW_ART + 8, y + 17, 0xFF23262B);
            icon(g, PLUS_ICON, x + ROW_ART + 2, y + 7, lit ? MachineStyle.TITLE : MachineStyle.DIM, false);
            MachineStyle.fitText(g, this.font, Component.translatable(K + "add"), x + ROW_TEXT, y + 5, ROW_W - ROW_TEXT - 3, lit ? MachineStyle.TEXT : MachineStyle.DIM,
                    false);
            return;
        }
        if (row == BASE) {
            BannerArt.cloth(g, x + ROW_ART, y + 1, 0.4F, design.base(), List.of());
            Component colour = Component.translatable("color.minecraft." + design.base().getName());
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.powered_loom.base", colour), x + ROW_TEXT, y + 5, ROW_W - ROW_TEXT - 3,
                    lit ? MachineStyle.TEXT : MachineStyle.DIM, false);
            return;
        }
        BannerDesign.Layer layer = design.layers().get(row - 1);
        // the eye, in its own column: open while the layer is woven, shut while it is hidden
        if (overEye) {
            g.fill(x + 1, y + 1, x + EYE_W, y + ROW_H - 1, HOVER);
        }
        g.fill(x + EYE_W, y + 2, x + EYE_W + 1, y + ROW_H - 2, 0xFF23262B);
        icon(g, layer.hidden() ? SHUT_EYE_ICON : EYE_ICON, x + 2, y + 6, overEye ? MachineStyle.TITLE : layer.hidden() ? MachineStyle.DIM : MachineStyle.TEXT, false);
        BannerArt.cloth(g, x + ROW_ART, y + 1, 0.4F, design.base(), List.of(layer), i -> layer.hidden() ? HIDDEN_ART : 0xFF);
        Holder<BannerPattern> pattern = BannerArt.pattern(layer.pattern());
        boolean missing = !layer.hidden() && (pattern == null || !this.menu.has(pattern));
        int room = ROW_W - ROW_TEXT - 3 - (lit ? 13 : 0);
        int colour = missing ? MISSING : layer.hidden() ? HIDDEN_TEXT : lit ? MachineStyle.TEXT : MachineStyle.DIM;
        MachineStyle.fitText(g, this.font, this.layerName(layer), x + ROW_TEXT, y + 5, room, colour, false);
        if (lit) {
            int cx = x + ROW_W - 13;
            MachineStyle.button(g, cx, y + 4, 10, 10, overCross, true);
            icon(g, CROSS_ICON, cx + 3, y + 7, overCross ? MachineStyle.TITLE : MachineStyle.DIM, false);
        }
    }

    private void shelves(GuiGraphicsExtractor g, Hit hit) {
        // the player's saved designs, "+" first
        List<BannerDesign> saved = this.saved();
        g.text(this.font, Component.translatable(K + "saved"), this.left + SAVED_X, this.top + SHELF_CAPTION_Y, MachineStyle.TEXT, false);
        Component count = Component.translatable(K + "count", saved.size(), SavedDesigns.MOST);
        g.text(this.font, count, this.left + SAVED_END - this.font.width(count), this.top + SHELF_CAPTION_Y, MachineStyle.DIM, false);
        MachineStyle.well(g, this.left + SAVED_X - 1, this.top + SHELF_Y - 1, SAVED_END - SAVED_X + 2, THUMB_H + 2);
        boolean canSave = !this.layers().isEmpty();
        MachineStyle.button(g, this.left + SAVED_X, this.top + SHELF_Y, THUMB_W, THUMB_H, hit.kind() == Kind.SAVE && canSave, canSave);
        icon(g, PLUS_ICON, this.left + SAVED_X + 4, this.top + SHELF_Y + 9, canSave ? hit.kind() == Kind.SAVE ? MachineStyle.TITLE : MachineStyle.TEXT
                : MachineStyle.DIM, false);
        int room = this.shelfRoom(SAVED_X + THUMB_W + 2, SAVED_END);
        this.savedScroll = Clamp.clamp(this.savedScroll, 0, Math.max(0, saved.size() - room));
        if (saved.isEmpty()) {
            MachineStyle.fitText(g, this.font, Component.translatable(K + "saved.none"), this.left + SAVED_X + THUMB_W + 6, this.top + SHELF_Y + 7,
                    SAVED_END - SAVED_X - THUMB_W - 8, MachineStyle.DIM, false);
        }
        for (int i = 0; i < room && this.savedScroll + i < saved.size(); i++) {
            int at = this.savedScroll + i;
            int cx = this.left + SAVED_X + THUMB_W + 2 + i * THUMB_W;
            boolean over = (hit.kind() == Kind.SAVED || hit.kind() == Kind.SAVED_OFF) && hit.index() == at;
            this.thumb(g, saved.get(at), cx, this.top + SHELF_Y, over, saved.get(at).equals(this.working));
            if (over) {
                g.fill(cx + 5, this.top + SHELF_Y, cx + 12, this.top + SHELF_Y + 7, 0xE0101215);
                icon(g, CROSS_ICON, cx + 6, this.top + SHELF_Y + 1, hit.kind() == Kind.SAVED_OFF ? MISSING : MachineStyle.TEXT, false);
            }
        }
        this.shelfThumb(g, saved.size(), room, this.savedScroll, SAVED_X + THUMB_W + 2, SAVED_END);
        // the banners the player carries
        List<Held> held = this.held();
        g.text(this.font, Component.translatable(K + "held"), this.left + HELD_X, this.top + SHELF_CAPTION_Y, MachineStyle.TEXT, false);
        MachineStyle.well(g, this.left + HELD_X - 1, this.top + SHELF_Y - 1, HELD_END - HELD_X + 2, THUMB_H + 2);
        int heldRoom = this.shelfRoom(HELD_X, HELD_END);
        this.heldScroll = Clamp.clamp(this.heldScroll, 0, Math.max(0, held.size() - heldRoom));
        if (held.isEmpty()) {
            MachineStyle.fitText(g, this.font, Component.translatable(K + "held.none"), this.left + HELD_X + 3, this.top + SHELF_Y + 7,
                    HELD_END - HELD_X - 6, MachineStyle.DIM, false);
        }
        for (int i = 0; i < heldRoom && this.heldScroll + i < held.size(); i++) {
            int at = this.heldScroll + i;
            this.thumb(g, held.get(at).design(), this.left + HELD_X + i * THUMB_W, this.top + SHELF_Y, hit.kind() == Kind.HELD && hit.index() == at,
                    held.get(at).design().equals(this.working));
        }
        this.shelfThumb(g, held.size(), heldRoom, this.heldScroll, HELD_X, HELD_END);
    }

    private void thumb(GuiGraphicsExtractor g, BannerDesign design, int x, int y, boolean over, boolean current) {
        if (current) {
            g.fill(x, y, x + THUMB_W, y + THUMB_H, BRASS);
            g.fill(x + 1, y + 1, x + THUMB_W - 1, y + THUMB_H - 1, CHOSEN);
        } else if (over) {
            g.fill(x, y, x + THUMB_W, y + THUMB_H, HOVER);
        }
        BannerArt.cloth(g, x + 1, y + 1, 0.5F, design.base(), design.woven());
    }

    /** A shelf's thumb along its well's foot, while it holds more than it shows. */
    private void shelfThumb(GuiGraphicsExtractor g, int size, int room, int scroll, int from, int end) {
        if (size > room) {
            int track = end - from;
            int thumb = Math.max(8, track * room / size);
            int at = (track - thumb) * scroll / (size - room);
            g.fill(this.left + from + at, this.top + SHELF_Y + THUMB_H, this.left + from + at + thumb, this.top + SHELF_Y + THUMB_H + 1, THUMB);
        }
    }

    private void cursor(GuiGraphicsExtractor g, Hit hit) {
        if (this.dragging()) {
            g.requestCursor(CursorTypes.RESIZE_NS);
            return;
        }
        boolean live = switch (hit.kind()) {
            case NONE -> false;
            case PATTERN -> {
                if (!this.menu.has(this.choices().get(hit.index()))) {
                    g.requestCursor(CursorTypes.NOT_ALLOWED);
                }
                yield this.menu.has(this.choices().get(hit.index()));
            }
            case UNDO -> !this.undo.isEmpty();
            case REDO -> !this.redo.isEmpty();
            case CLEAR, SAVE -> !this.layers().isEmpty();
            default -> true;
        };
        if (live) {
            g.requestCursor(CursorTypes.POINTING_HAND);
        }
    }

    private void tooltip(List<Component> lines, Hit hit) {
        switch (hit.kind()) {
            case UNDO -> lines.add(Component.translatable(K + "undo"));
            case REDO -> lines.add(Component.translatable(K + "redo"));
            case CLEAR -> lines.add(Component.translatable(K + "clear"));
            case PATTERN -> {
                Holder<BannerPattern> pattern = this.choices().get(hit.index());
                lines.add(Component.translatable(pattern.value().translationKey() + "." + this.layingColour().getName()));
                if (!this.menu.has(pattern)) {
                    Item item = this.needs.get(pattern);
                    if (item != null) {
                        lines.add(Component.translatable(K + "pattern.needs", new ItemStack(item).getHoverName()).withStyle(ChatFormatting.GOLD));
                    }
                    lines.add(Component.translatable("gui.nooktech.powered_loom.pattern.missing").withStyle(ChatFormatting.GRAY));
                }
            }
            case COLOUR -> {
                DyeColor dye = DyeColor.byId(hit.index());
                lines.add(Component.translatable("color.minecraft." + dye.getName()));
                lines.add(Component.translatable(K + "colour.carried", this.carried(dye)).withStyle(ChatFormatting.GRAY));
            }
            case ROW -> {
                if (hit.index() == NEW) {
                    lines.add(Component.translatable(K + "add"));
                    lines.add(Component.translatable(K + "add.hint").withStyle(ChatFormatting.GRAY));
                } else if (hit.index() == BASE) {
                    lines.add(Component.translatable("gui.nooktech.powered_loom.base", Component.translatable("color.minecraft." + this.working.base().getName())));
                    lines.add(Component.translatable(K + "base.hint").withStyle(ChatFormatting.GRAY));
                } else {
                    BannerDesign.Layer layer = this.layers().get(hit.index() - 1);
                    lines.add(Component.translatable("gui.nooktech.powered_loom.layer", hit.index(), this.layerName(layer)));
                    Holder<BannerPattern> pattern = BannerArt.pattern(layer.pattern());
                    if (layer.hidden()) {
                        lines.add(Component.translatable(K + "layer.hidden").withStyle(ChatFormatting.GOLD));
                    } else if (pattern == null || !this.menu.has(pattern)) {
                        lines.add(Component.translatable("gui.nooktech.powered_loom.pattern.missing").withStyle(ChatFormatting.RED));
                    }
                    ItemStack dye = this.menu.slots.get(PoweredLoomBlockEntity.FIRST_DYE + hit.index() - 1).getItem();
                    lines.add(Component.translatable(K + "layer.dye", dye.getCount()).withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable(K + "layer.hint").withStyle(ChatFormatting.GRAY));
                }
            }
            case ROW_OFF -> lines.add(Component.translatable(K + "layer.off"));
            case EYE -> {
                lines.add(Component.translatable(K + (this.layers().get(hit.index() - 1).hidden() ? "layer.show" : "layer.hide")));
                lines.add(Component.translatable(K + "layer.hidden.hint").withStyle(ChatFormatting.GRAY));
            }
            case VIEW -> lines.add(Component.translatable(K + (hit.index() == 0 ? "view.banner.hint" : "view.shield.hint")));
            case SAVE -> {
                lines.add(Component.translatable(K + "save"));
                lines.add(Component.translatable(K + "save.hint").withStyle(ChatFormatting.GRAY));
            }
            case SAVED -> lines.add(Component.translatable(K + "saved.use"));
            case SAVED_OFF -> lines.add(Component.translatable(K + "saved.off"));
            case HELD -> {
                lines.add(this.held().get(hit.index()).banner().getHoverName());
                lines.add(Component.translatable(K + "held.use").withStyle(ChatFormatting.GRAY));
            }
            default -> { }
        }
    }

    /** How many dyes of {@code colour} the player carries. */
    private int carried(DyeColor colour) {
        int count = 0;
        Inventory inventory = this.minecraft.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.get(DataComponents.DYE) == colour) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** A small picture drawn from {@code rows} ('#' a pixel), mirrored left to right when asked. */
    private static void icon(GuiGraphicsExtractor g, String[] rows, int x, int y, int colour, boolean mirrored) {
        for (int r = 0; r < rows.length; r++) {
            int w = rows[r].length();
            for (int c = 0; c < w; c++) {
                if (rows[r].charAt(c) == '#') {
                    int px = x + (mirrored ? w - 1 - c : c);
                    g.fill(px, y + r, px + 1, y + r + 1, colour);
                }
            }
        }
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        Hit hit = this.hit(event.x(), event.y());
        switch (hit.kind()) {
            case TAB_WORK, TAB_BANK -> {
                this.play(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F);
                BankMachineScreen.showBankPage(PoweredLoomScreen.class, hit.kind() == Kind.TAB_BANK);
                this.toLoom = true;
                this.minecraft.gui.setScreen(new PoweredLoomScreen(this.menu, this.minecraft.player.getInventory(), this.machine));
            }
            case UNDO -> this.undo();
            case REDO -> this.redo();
            case CLEAR -> {
                this.apply(this.cleared(), SoundEvents.UI_BUTTON_CLICK.value());
                this.selected = NEW;
            }
            case PATTERN -> {
                BannerDesign next = this.withPattern(this.choices().get(hit.index()));
                boolean added = next.layers().size() > this.layers().size();
                this.apply(next, SoundEvents.UI_LOOM_SELECT_PATTERN.value());
                if (added) {
                    this.selected = this.layers().size(); // the layer just laid, for its colour to be changed next
                }
            }
            case COLOUR -> {
                DyeColor colour = DyeColor.byId(hit.index());
                BannerDesign next = this.withColour(colour);
                if (this.selected != BASE) {
                    brush = colour;
                }
                if (next.equals(this.working)) {
                    this.play(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F);
                } else {
                    this.apply(next, SoundEvents.UI_LOOM_SELECT_PATTERN.value());
                }
            }
            case ROW -> {
                if (this.selected != hit.index()) {
                    this.selected = hit.index();
                    this.play(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F);
                }
                if (hit.index() >= 1) {
                    this.pressed = hit.index() - 1;
                    this.pressedY = event.y();
                    this.pressedOn = this.working;
                }
            }
            case ROW_OFF -> this.removeLayer(hit.index() - 1);
            case EYE -> this.apply(this.working.toggled(hit.index() - 1), SoundEvents.UI_BUTTON_CLICK.value());
            case VIEW -> {
                if (shieldView != (hit.index() == 1)) {
                    shieldView = hit.index() == 1;
                    this.play(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F);
                }
            }
            case SAVE -> this.save();
            case SAVED -> {
                this.apply(this.saved().get(hit.index()), SoundEvents.UI_LOOM_SELECT_PATTERN.value());
                this.selected = this.fit(NEW);
            }
            case SAVED_OFF -> {
                DesignLibrary.remove(hit.index());
                this.play(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F);
            }
            case HELD -> {
                this.apply(this.held().get(hit.index()).design(), SoundEvents.UI_LOOM_SELECT_PATTERN.value());
                this.selected = this.fit(NEW);
            }
            default -> {
                return super.mouseClicked(event, doubleClick);
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseDragged(event, dx, dy);
        }
        if (!this.dragging() && this.pressed >= 0 && Math.abs(event.y() - this.pressedY) > 3 && this.layers().size() > 1) {
            this.dragging = true;
        }
        return this.dragging() || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseReleased(event); // the left button's alone: another pressed and let go meanwhile ends no drag (the review of 2026-12-05)
        }
        if (this.dragging()) {
            int to = this.dropAt(event.y());
            if (to != this.pressed) {
                this.apply(this.working.movedTo(this.pressed, to), SoundEvents.UI_LOOM_SELECT_PATTERN.value());
                this.selected = to + 1;
            }
        }
        this.pressed = -1;
        this.dragging = false;
        this.pressedOn = null;
        return super.mouseReleased(event);
    }

    /**
     * Whether a layer is being dragged: only while the design is still the one it was taken up from (the review of
     * 2026-12-05: another player's change, or Delete or Ctrl+Z meanwhile, left it dragging a layer that was gone).
     */
    private boolean dragging() {
        if (this.pressed >= 0 && (this.pressedOn == null || !this.pressedOn.equals(this.working) || this.pressed >= this.layers().size())) {
            this.pressed = -1;
            this.dragging = false;
            this.pressedOn = null;
        }
        return this.dragging;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int step = (int) -Math.signum(scrollY);
        if (this.in(x, y, TOOLS_X, GRID_Y, COLUMNS * CELL_W + 6, ROWS * CELL_H)) {
            this.gridScroll += step;
        } else if (this.in(x, y, SAVED_X, SHELF_Y, SAVED_END - SAVED_X, THUMB_H)) {
            this.savedScroll += step;
        } else if (this.in(x, y, HELD_X, SHELF_Y, HELD_END - HELD_X, THUMB_H)) {
            this.heldScroll += step;
        } else if (this.in(x, y, LIST_X, LIST_Y, ROW_W, this.rows().size() * ROW_H)) {
            this.step(step);
        } else {
            return super.mouseScrolled(x, y, scrollX, scrollY);
        }
        this.clampScrolls();
        return true;
    }

    /**
     * The pattern grid's and the two shelves' scrolls kept within what they hold (the review of 2026-12-05: the wheel
     * turned past the top left them below nought until they were next drawn, and a pointer over them read before that).
     */
    private void clampScrolls() {
        int rows = (this.choices().size() + COLUMNS - 1) / COLUMNS;
        this.gridScroll = Clamp.clamp(this.gridScroll, 0, Math.max(0, rows - ROWS));
        this.savedScroll = Clamp.clamp(this.savedScroll, 0, Math.max(0, this.saved().size() - this.shelfRoom(SAVED_X + THUMB_W + 2, SAVED_END)));
        this.heldScroll = Clamp.clamp(this.heldScroll, 0, Math.max(0, this.held().size() - this.shelfRoom(HELD_X, HELD_END)));
    }

    /** The choice in the layer list moved {@code by} rows down (or up, negative). */
    private void step(int by) {
        List<Integer> rows = this.rows();
        int at = Clamp.clamp(rows.indexOf(this.selected) + by, 0, rows.size() - 1);
        if (rows.get(at) != this.selected) {
            this.selected = rows.get(at);
            this.play(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.hasControlDownWithQuirk() && !event.hasAltDown()) {
            int key = event.shortcutKey();
            if (key == 'z' && !event.hasShiftDown()) {
                this.undo();
                return true;
            }
            if (key == 'y' || key == 'z') {
                this.redo();
                return true;
            }
            if (key == 's') {
                this.save();
                return true;
            }
        }
        if ((event.key() == InputConstants.KEY_DELETE || event.key() == InputConstants.KEY_BACKSPACE) && this.onLayer()) {
            this.removeLayer(this.selected - 1);
            return true;
        }
        if (event.isUp() || event.isDown()) {
            this.step(event.isUp() ? -1 : 1);
            return true;
        }
        if (this.minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(event))) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}

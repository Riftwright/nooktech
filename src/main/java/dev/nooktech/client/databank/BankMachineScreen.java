package dev.nooktech.client.databank;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.client.TecMachineScreen;
import dev.nooktech.databank.BankMachineMenu;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The screen of a machine that uses a Data Bank's collection from beside it ({@link BankMachineMenu}): the add-on's
 * machine screen with, while a bank stands beside the machine, two tabs over its panel as the Enchanter's has - the
 * machine's own page and the Data Bank's - drawn as Nookworks' Spawner Controller draws its tabs, the open one lit with
 * a brass line. The page open stays as the player left it while the game runs, each machine's its own. On the bank's
 * page the machine's slots, gauges and arrow are not drawn; a bank without power shows only that, as the Spawner
 * Controller's page does. What each machine shows there is its own ({@link #extractBankPage}); the grid of a collection
 * - everything of the kind there is, what the bank has learnt drawn plainly and the rest faded, the one in use framed in
 * brass - is drawn here for all three ({@link #grid}).
 */
public abstract class BankMachineScreen<M extends BankMachineMenu> extends TecMachineScreen<M> {
    protected static final int TAB_H = 14;
    /** The widest a tab is drawn: room for "Banco de dados", cut short at 80 (r2, Gemini M-05). */
    private static final int TAB_MOST = 88;
    protected static final int CELL = 18;
    protected static final int CHOSEN = 0xFF3A3222;
    protected static final int HOVER = 0xFF2E333A;
    protected static final int BRASS = 0xFFB08A3E;
    protected static final int THUMB = 0xFF7E858F;
    private static final int NO_POWER = 0xFFFF6A5A;
    /** The veil over a thing the bank has not learnt: nearly its silhouette. */
    private static final int UNLEARNT = 0xD8;
    /** Whether the Data Bank's page is open, a machine's screen each: the player's, kept while the game runs. */
    private static final java.util.Map<Class<?>, Boolean> BANK_PAGE = new java.util.HashMap<>();
    /** The machine's own further page open (1 and up), or 0 for its work page: this screen's. */
    private int ownPage;
    protected int lastX;
    protected int lastY;
    /** The page the server was last told this screen shows; null before it was told. */
    private @Nullable Integer told;
    private @Nullable List<Item> all;

    protected BankMachineScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected int over() {
        return TAB_H;
    }

    protected boolean hasBank() {
        return this.menu.bankState() != 0;
    }

    protected boolean onBankPage() {
        return BANK_PAGE.getOrDefault(this.getClass(), false) && this.hasBank();
    }

    /** The titles of the machine's own pages after its work page (the Powered Loom's design); none for most. */
    protected List<Component> ownPages() {
        return List.of();
    }

    /** The page shown: {@link BankMachineMenu#WORK}, one of the machine's own from 1, or {@link BankMachineMenu#BANK}. */
    protected int page() {
        return this.onBankPage() ? BankMachineMenu.BANK : Math.min(this.ownPage, this.ownPages().size());
    }

    @Override
    protected boolean workShown() {
        return this.page() == BankMachineMenu.WORK;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.menu.showPage(this.page());
        if (this.told == null || this.told != this.page()) {
            this.told = this.page();
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, BankMachineMenu.PAGE_BUTTON + this.told);
        }
    }

    /** Everything of the machine's kind there is, in the registry's order: the collection's pages. */
    protected List<Item> all() {
        if (this.all == null) {
            this.all = this.minecraft == null || this.minecraft.level == null ? List.of() : this.menu.kind().all(this.minecraft.level.recipeAccess());
        }
        return this.all;
    }

    // ---------------------------------------------------------------- the tabs

    /** The pages that have a tab, in the tabs' order: the work page, the machine's own, the bank's while one is beside it. */
    private List<Integer> pageTabs() {
        List<Integer> pages = new java.util.ArrayList<>();
        pages.add(BankMachineMenu.WORK);
        for (int own = 1; own <= this.ownPages().size(); own++) {
            pages.add(own);
        }
        if (this.hasBank()) {
            pages.add(BankMachineMenu.BANK);
        }
        return pages.size() > 1 ? pages : List.of();
    }

    /** The work page's tab reads as the machine does, unless a screen with three tabs gives it a shorter word. */
    protected Component workTabTitle() {
        return this.title;
    }

    private Component tabTitle(int page) {
        return page == BankMachineMenu.BANK ? Component.translatable("gui.nooktech.enchanter.bank.tab")
                : page == BankMachineMenu.WORK ? this.workTabTitle() : this.ownPages().get(page - 1);
    }

    private int tabWidth(int page) {
        // each as wide as its word; three that do not fit the panel's width together give way, the widest first
        List<Integer> pages = this.pageTabs();
        int[] widths = new int[pages.size()];
        int total = 2 * (pages.size() - 1);
        for (int i = 0; i < widths.length; i++) {
            widths[i] = Math.max(24, Math.min(TAB_MOST, this.font.width(this.tabTitle(pages.get(i))) + 12));
            total += widths[i];
        }
        while (total > this.imageWidth - 8) {
            int widest = 0;
            for (int i = 1; i < widths.length; i++) {
                widest = widths[i] > widths[widest] ? i : widest;
            }
            widths[widest]--;
            total--;
        }
        int at = pages.indexOf(page);
        return at < 0 ? 24 : widths[at];
    }

    private int tabX(int page) {
        int x = this.leftPos + 4;
        for (int before : this.pageTabs()) {
            if (before == page) {
                break;
            }
            x += this.tabWidth(before) + 2;
        }
        return x;
    }

    private boolean overTab(double x, double y, int page) {
        int tx = this.tabX(page);
        return this.pageTabs().contains(page) && x >= tx && x < tx + this.tabWidth(page) && y >= this.topPos - TAB_H && y < this.topPos;
    }

    private boolean overAnyTab(double x, double y) {
        return this.pageTabs().stream().anyMatch(page -> this.overTab(x, y, page));
    }

    private void extractTab(GuiGraphicsExtractor g, int page) {
        int x = this.tabX(page);
        int y = this.topPos - TAB_H;
        int w = this.tabWidth(page);
        boolean open = page == this.page();
        boolean hover = !open && this.overTab(this.lastX, this.lastY, page);
        MachineStyle.button(g, x, y, w, TAB_H, hover, true);
        if (open) {
            g.fill(x + 2, y + TAB_H - 3, x + w - 2, y + TAB_H - 2, MachineStyle.TITLE);
        }
        MachineStyle.fitText(g, this.font, this.tabTitle(page), x + 4, y + 3, w - 8, open ? MachineStyle.TITLE : hover ? MachineStyle.TEXT : MachineStyle.DIM,
                false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        this.lastX = mouseX;
        this.lastY = mouseY;
        this.menu.showPage(this.page());
        super.extractBackground(g, mouseX, mouseY, a);
        this.pageTabs().forEach(page -> this.extractTab(g, page));
    }

    // ---------------------------------------------------------------- the pages

    @Override
    protected final void extractBay(GuiGraphicsExtractor g, int x, int y) {
        if (this.page() == BankMachineMenu.WORK) {
            this.extractWork(g, x, y);
        } else if (!this.onBankPage()) {
            this.extractOwnPage(g, x, y, this.page());
        } else if (this.menu.bankState() == 2) {
            this.extractBankPage(g, x, y);
        } else {
            // a bank without power shows that and nothing more, as the Spawner Controller's page
            Component line = Component.translatable("gui.nooktech.enchanter.bank.no_power");
            MachineStyle.fitText(g, this.font, line, x + 10, y + 16 + (this.bayHeight() - 9) / 2, this.imageWidth - 20, NO_POWER, false);
        }
    }

    /** The machine's own page: its gauges, its arrow, its marks. */
    protected void extractWork(GuiGraphicsExtractor g, int x, int y) {
        super.extractBay(g, x, y);
    }

    /** One of the machine's own further pages ({@link #ownPages}). */
    protected void extractOwnPage(GuiGraphicsExtractor g, int x, int y, int page) {}

    /** A left click on one of the machine's own further pages: whether it did something. */
    protected boolean ownPageClicked(MouseButtonEvent event, int page) {
        return false;
    }

    /** What the pointer is told on one of the machine's own further pages. */
    protected void ownPageTooltip(List<Component> lines, int mouseX, int mouseY, int page) {}

    /** The Data Bank's page, with power. */
    protected abstract void extractBankPage(GuiGraphicsExtractor g, int x, int y);

    /** A left click on the Data Bank's page, with power: whether it did something. */
    protected boolean bankClicked(MouseButtonEvent event) {
        return false;
    }

    /** What the pointer is told on the Data Bank's page. */
    protected void bankTooltip(List<Component> lines, int mouseX, int mouseY) {}

    /** What the pointer is told on the machine's own page. */
    protected void workTooltip(List<Component> lines, int mouseX, int mouseY) {
        super.tooltip(lines, mouseX, mouseY);
    }

    @Override
    protected final void tooltip(List<Component> lines, int mouseX, int mouseY) {
        if (this.page() == BankMachineMenu.WORK) {
            this.workTooltip(lines, mouseX, mouseY);
        } else if (!this.onBankPage()) {
            this.ownPageTooltip(lines, mouseX, mouseY, this.page());
        } else if (this.menu.bankState() == 2) {
            this.bankTooltip(lines, mouseX, mouseY);
        }
    }

    // ---------------------------------------------------------------- the collecting slot

    @Override
    protected boolean isFitting(Slot slot) {
        return slot.index == this.menu.collectSlot() || super.isFitting(slot);
    }

    /** The collecting slot shows, faded, the things of its kind in turn. */
    @Override
    protected ItemStack hint(Slot slot) {
        if (slot.index != this.menu.collectSlot()) {
            return super.hint(slot);
        }
        List<Item> all = this.all();
        return all.isEmpty() ? ItemStack.EMPTY : new ItemStack(all.get((int) (System.currentTimeMillis() / 1_000 % all.size())));
    }

    @Override
    protected Component takes(Slot slot, ItemStack hint) {
        if (slot.index == this.menu.collectSlot()) {
            return Component.translatable("gui.nooktech.bank_page.collect." + this.menu.kind().key()).withStyle(ChatFormatting.GRAY);
        }
        return super.takes(slot, hint);
    }

    // ---------------------------------------------------------------- clicks

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (int page : this.pageTabs()) {
                if (this.overTab(event.x(), event.y(), page)) {
                    if (this.page() != page && this.opensElsewhere(page)) {
                        this.click();
                    } else if (this.page() != page) {
                        BANK_PAGE.put(this.getClass(), page == BankMachineMenu.BANK);
                        if (page != BankMachineMenu.BANK) {
                            this.ownPage = page;
                        }
                        this.menu.showPage(this.page());
                        this.click();
                    }
                    return true;
                }
            }
            if (this.onBankPage() ? this.menu.bankState() == 2 && this.bankClicked(event)
                    : this.page() != BankMachineMenu.WORK && this.ownPageClicked(event, this.page())) {
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * Whether the tab of {@code page} opens a screen of its own rather than a page of this one (the Powered Loom's design,
     * too large for a machine's panel): it opens it, and this screen's page is left as it was.
     */
    protected boolean opensElsewhere(int page) {
        return false;
    }

    /** Opens the Data Bank's page, or the machine's work page, on {@code screen}'s next opening. */
    public static void showBankPage(Class<?> screen, boolean bank) {
        BANK_PAGE.put(screen, bank);
    }

    /** A click on a tab, over the screen's top edge, drops nothing from the cursor. */
    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top) {
        return !this.overAnyTab(x, y) && super.hasClickedOutside(x, y, left, top);
    }

    /** Presses the menu's button {@code id}, heard as a button is. */
    protected void button(int id) {
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        this.click();
    }

    protected void click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    // ---------------------------------------------------------------- a collection's grid

    /**
     * The grid of a collection in a well at ({@code gx}, {@code gy}) of the panel, {@code columns} across and
     * {@code rows} down, scrolled {@code scroll} rows: everything of the kind, what {@code learnt} holds drawn plainly
     * and the rest nearly a silhouette, {@code chosen} framed in brass, the cell under the pointer lit if it is learnt; a
     * thumb at its right when it scrolls.
     */
    protected void grid(GuiGraphicsExtractor g, int x, int y, int gx, int gy, int columns, int rows, int scroll, List<Item> learnt,
            @Nullable Item chosen) {
        List<Item> all = this.all();
        MachineStyle.well(g, x + gx - 1, y + gy - 1, columns * CELL + 5, rows * CELL + 2);
        int hovered = this.gridAt(gx, gy, columns, rows, scroll, this.lastX, this.lastY);
        for (int cell = 0; cell < columns * rows; cell++) {
            int index = scroll * columns + cell;
            if (index >= all.size()) {
                break;
            }
            Item item = all.get(index);
            int cx = x + gx + cell % columns * CELL;
            int cy = y + gy + cell / columns * CELL;
            boolean known = learnt.contains(item);
            if (item == chosen) { // in use, held by the bank still or not
                g.fill(cx, cy, cx + CELL, cy + CELL, BRASS);
                g.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, CHOSEN);
            } else if (index == hovered && known) {
                g.fill(cx, cy, cx + CELL, cy + CELL, HOVER);
            }
            if (known) {
                g.fakeItem(new ItemStack(item), cx + 1, cy + 1);
            } else {
                MachineStyle.ghost(g, new ItemStack(item), cx + 1, cy + 1, UNLEARNT);
            }
        }
        int total = this.gridRows(columns);
        if (total > rows) {
            int track = rows * CELL;
            int thumb = Math.max(6, track * rows / total);
            int top = (track - thumb) * scroll / (total - rows);
            g.fill(x + gx + columns * CELL + 1, y + gy + top, x + gx + columns * CELL + 3, y + gy + top + thumb, THUMB);
        }
    }

    /** How many rows the collection's grid has, {@code columns} across. */
    protected int gridRows(int columns) {
        return (this.all().size() + columns - 1) / columns;
    }

    /** The grid scrolled by a wheel's turn, kept within its rows. */
    protected int gridScrolled(int scroll, double wheel, int columns, int rows) {
        return Mth.clamp(scroll - (int) Math.signum(wheel), 0, Math.max(0, this.gridRows(columns) - rows));
    }

    /** The place in the collection of the cell at ({@code mouseX}, {@code mouseY}) of a grid; -1 for none. */
    protected int gridAt(int gx, int gy, int columns, int rows, int scroll, double mouseX, double mouseY) {
        if (!this.isHovering(gx, gy, columns * CELL, rows * CELL, mouseX, mouseY)) {
            return -1;
        }
        int column = Mth.clamp((int) (mouseX - this.leftPos - gx) / CELL, 0, columns - 1);
        int row = Mth.clamp((int) (mouseY - this.topPos - gy) / CELL, 0, rows - 1);
        int index = (scroll + row) * columns + column;
        return index < this.all().size() ? index : -1;
    }

    /** "7 / 19": how much of the collection the bank holds, of the game's own and other mods' together. */
    protected Component count(List<Item> learnt) {
        return Component.translatable("gui.nooktech.bank_page.count", learnt.size(), this.all().size());
    }
}

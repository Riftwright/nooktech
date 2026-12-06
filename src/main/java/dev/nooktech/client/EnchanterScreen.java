package dev.nooktech.client;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.enchanting.EnchanterMenu;
import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.machine.TecText;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * The Enchanter's screen: the add-on's machine screen, and with a Mob Data Bank beside it two tabs over its panel, as the
 * Spawner Controller's pages stand (the user, 2026-11-05: 「スポナーコントローラーみたいにタブで切り替える方が、一貫性があって
 * いい」) - the Enchanter's own page and the Data Bank's. The Data Bank's page fills the bay, the machine's slots hidden: a
 * list - first the table's own choice, as with no bank, then each enchantment the bank has learnt with its level and, in
 * experience green, the levels a job of it costs - a row clicked chosen, framed in brass; under it the chosen level, a step
 * down or up between 1 and the one learnt, or what the bank holds; at its right a slot an enchanted book is put in to
 * teach the bank (the user, 2026-11-05: as the Spawner Controller's page takes eggs). The page open stays as the player
 * left it while the game runs. Tabs drawn as Nookworks' controller draws its own: the open one lit with a brass line.
 */
public class EnchanterScreen extends TecMachineScreen<EnchanterMenu> {
    static final int TAB_H = 14;
    static final int ROW_H = 10;
    static final int ROWS = 4;
    static final int LIST_X = 7;
    static final int LIST_Y = 18;
    static final int LIST_W = 140;
    static final int FOOT_Y = LIST_Y + ROWS * ROW_H + 5;
    private static final int CHOSEN = 0xFF3A3222;
    private static final int HOVER = 0xFF2E333A;
    private static final int BRASS = 0xFFB08A3E;
    private static final int THUMB = 0xFF7E858F;
    /** Whether the Data Bank's page is open: the player's, kept while the game runs. */
    private static boolean bankPage;
    private int scroll;
    private int lastX;
    private int lastY;

    public EnchanterScreen(EnchanterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    private boolean hasBank() {
        return this.menu.bankState() != 0;
    }

    private boolean onBankPage() {
        return bankPage && this.hasBank();
    }

    @Override
    protected boolean workShown() {
        return !this.onBankPage();
    }

    /** The page the server was last told this screen shows; null before it was told. */
    private Boolean told;

    @Override
    protected void containerTick() {
        super.containerTick();
        this.menu.showBankPage(this.onBankPage());
        if (this.told == null || this.told != this.onBankPage()) {
            this.told = this.onBankPage();
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, this.told ? EnchanterMenu.BANK_PAGE : EnchanterMenu.MACHINE_PAGE);
        }
    }

    // ---------------------------------------------------------------- the tabs

    private Component tabTitle(boolean bank) {
        return bank ? Component.translatable("gui.nooktech.enchanter.bank.tab") : this.title;
    }

    private int tabWidth(boolean bank) {
        return Math.max(24, Math.min(80, this.font.width(this.tabTitle(bank)) + 12));
    }

    private int tabX(boolean bank) {
        return this.leftPos + 4 + (bank ? this.tabWidth(false) + 2 : 0);
    }

    private boolean overTab(double x, double y, boolean bank) {
        int tx = this.tabX(bank);
        return this.hasBank() && x >= tx && x < tx + this.tabWidth(bank) && y >= this.topPos - TAB_H && y < this.topPos;
    }

    private void extractTab(GuiGraphicsExtractor g, boolean bank) {
        int x = this.tabX(bank);
        int y = this.topPos - TAB_H;
        int w = this.tabWidth(bank);
        boolean open = bank == this.onBankPage();
        boolean hover = !open && this.overTab(this.lastX, this.lastY, bank);
        MachineStyle.button(g, x, y, w, TAB_H, hover, true);
        if (open) {
            g.fill(x + 2, y + TAB_H - 3, x + w - 2, y + TAB_H - 2, MachineStyle.TITLE);
        }
        MachineStyle.fitText(g, this.font, this.tabTitle(bank), x + 4, y + 3, w - 8,
                open ? MachineStyle.TITLE : hover ? MachineStyle.TEXT : MachineStyle.DIM, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        this.lastX = mouseX;
        this.lastY = mouseY;
        this.menu.showBankPage(this.onBankPage());
        super.extractBackground(g, mouseX, mouseY, a);
        if (this.hasBank()) {
            this.extractTab(g, false);
            this.extractTab(g, true);
        }
    }

    // ---------------------------------------------------------------- the Data Bank's page

    /** The row under the point: -1 for none, 0 the table's choice, 1 on the bank's enchantments. */
    private int rowAt(double x, double y, int count) {
        if (!this.onBankPage()) {
            return -1;
        }
        for (int i = 0; i < Math.min(ROWS, count - this.scroll); i++) {
            if (this.isHovering(LIST_X, LIST_Y + 1 + i * ROW_H, LIST_W - 5, ROW_H, x, y)) {
                return this.scroll + i;
            }
        }
        return -1;
    }

    private boolean overStep(double x, double y, boolean up) {
        int bx = up ? LIST_X + LIST_W - 14 : LIST_X;
        return this.onBankPage() && this.menu.chosen() != null && this.isHovering(bx, FOOT_Y, 14, 12, x, y);
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        if (!this.onBankPage()) {
            super.extractBay(g, x, y);
            return;
        }
        List<EnchanterBlockEntity.Learnt> rows = this.menu.rows();
        int lx = x + LIST_X;
        int ly = y + LIST_Y;
        MachineStyle.well(g, lx, ly, LIST_W, ROWS * ROW_H + 2);
        int count = rows.size() + 1;
        this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, count - ROWS));
        Holder<Enchantment> chosen = this.menu.chosen();
        int hovered = this.rowAt(this.lastX, this.lastY, count);
        boolean scrolls = count > ROWS;
        int rowW = LIST_W - (scrolls ? 5 : 2);
        for (int i = 0; i < Math.min(ROWS, count - this.scroll); i++) {
            int index = this.scroll + i;
            int ry = ly + 1 + i * ROW_H;
            boolean isChosen = index == 0 ? chosen == null : chosen != null && rows.get(index - 1).enchantment().is(chosen);
            if (isChosen) {
                g.fill(lx + 1, ry, lx + 1 + rowW, ry + ROW_H, BRASS);
                g.fill(lx + 2, ry + 1, lx + rowW, ry + ROW_H - 1, CHOSEN);
            } else if (index == hovered) {
                g.fill(lx + 1, ry, lx + 1 + rowW, ry + ROW_H, HOVER);
            }
            if (index == 0) {
                MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.enchanter.bank.table"), lx + 4, ry + 1, rowW - 6,
                        isChosen ? MachineStyle.TITLE : MachineStyle.DIM, false);
                continue;
            }
            EnchanterBlockEntity.Learnt row = rows.get(index - 1);
            int level = isChosen ? this.menu.chosenLevel() : row.level();
            Component cost = Component.literal(String.valueOf(EnchantmentExtractorBlockEntity.levels(row.enchantment(), level)));
            int costW = this.font.width(cost);
            MachineStyle.fitText(g, this.font, EnchantmentExtractorScreen.name(row.enchantment(), level), lx + 4, ry + 1, rowW - 8 - costW,
                    isChosen ? MachineStyle.TITLE : MachineStyle.TEXT, false);
            g.text(this.font, cost, lx + rowW - 1 - costW, ry + 1, MachineStyle.EXPERIENCE_LIT, false);
        }
        if (scrolls) {
            int track = ROWS * ROW_H;
            int thumb = Math.max(6, track * ROWS / count);
            int top = (track - thumb) * this.scroll / Math.max(1, count - ROWS);
            g.fill(lx + LIST_W - 3, ly + 1 + top, lx + LIST_W - 1, ly + 1 + top + thumb, THUMB);
        }
        if (rows.isEmpty()) {
            // under the table's row, how to teach it
            List<FormattedCharSequence> lines = this.font.split(Component.translatable("gui.nooktech.enchanter.bank.empty"), LIST_W - 8);
            for (int i = 0; i < Math.min(lines.size(), ROWS - 1); i++) {
                g.text(this.font, lines.get(i), lx + 4, ly + 2 + (i + 1) * ROW_H, MachineStyle.DIM, false);
            }
        }
        // the book slot at the list's right, a book's ghost in it while empty: a book put in is learnt by the bank
        MachineStyle.slot(g, x + EnchanterMenu.BOOK_X - 1, y + EnchanterMenu.BOOK_Y - 1);
        if (this.menu.book().isEmpty()) {
            MachineStyle.ghost(g, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK),
                    x + EnchanterMenu.BOOK_X, y + EnchanterMenu.BOOK_Y);
        }
        int fy = y + FOOT_Y;
        if (chosen != null) {
            MachineStyle.button(g, lx, fy, 14, 12, this.overStep(this.lastX, this.lastY, false), true);
            MachineStyle.button(g, lx + LIST_W - 14, fy, 14, 12, this.overStep(this.lastX, this.lastY, true), true);
            this.centred(g, Component.literal("<"), lx + 7, fy + 2, MachineStyle.TEXT);
            this.centred(g, Component.literal(">"), lx + LIST_W - 7, fy + 2, MachineStyle.TEXT);
            this.centred(g, Component.translatable("gui.nooktech.enchanter.bank.level",
                    Component.translatable("enchantment.level." + this.menu.chosenLevel())), lx + LIST_W / 2, fy + 2, MachineStyle.TITLE);
        } else {
            boolean powered = this.menu.bankState() == 2;
            // a book that teaches it nothing new stays in its slot: said so, the page saying a book is used up (U9-5)
            boolean known = powered && this.bookKnown(rows);
            Component state = known ? Component.translatable("gui.nooktech.enchanter.bank.book_known")
                    : powered ? Component.translatable("gui.nooktech.enchanter.bank.count", rows.size())
                    : Component.translatable("gui.nooktech.enchanter.bank.no_power");
            // the whole width, under the book slot's column too: "データバンクに電気が来ていません" was cut in the list's
            int width = EnchanterMenu.BOOK_X + 17 - LIST_X - 4;
            MachineStyle.fitText(g, this.font, state, lx + 2, fy + 2, width,
                    known ? 0xFF000000 | TecText.WARN : powered ? MachineStyle.DIM : 0xFFFF6A5A, false);
        }
    }

    /** Whether the book in the bank's slot teaches it nothing new: every enchantment on it at or under the level learnt. */
    private boolean bookKnown(List<EnchanterBlockEntity.Learnt> rows) {
        ItemEnchantments stored = this.menu.book().getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (stored.isEmpty()) {
            return false;
        }
        for (var entry : stored.entrySet()) {
            int learnt = rows.stream().filter(row -> row.enchantment().is(entry.getKey())).mapToInt(EnchanterBlockEntity.Learnt::level)
                    .max().orElse(0);
            if (entry.getIntValue() > learnt) {
                return false;
            }
        }
        return true;
    }

    private void centred(GuiGraphicsExtractor g, Component text, int x, int y, int colour) {
        g.text(this.font, text, x - this.font.width(text) / 2, y, colour, false);
    }

    // ---------------------------------------------------------------- clicks

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (boolean bank : new boolean[] {false, true}) {
                if (this.overTab(event.x(), event.y(), bank)) {
                    if (bankPage != bank) {
                        bankPage = bank;
                        this.menu.showBankPage(this.onBankPage());
                        this.click();
                    }
                    return true;
                }
            }
            if (this.onBankPage()) {
                int row = this.rowAt(event.x(), event.y(), this.menu.rows().size() + 1);
                if (row == 0) {
                    this.button(EnchanterMenu.TABLE_BUTTON);
                    return true;
                }
                if (row > 0 && row - 1 < EnchanterMenu.MOST_ROWS) {
                    this.button(EnchanterMenu.ROW_BUTTON + row - 1);
                    return true;
                }
                if (this.overStep(event.x(), event.y(), false)) {
                    this.button(EnchanterMenu.LEVEL_DOWN);
                    return true;
                }
                if (this.overStep(event.x(), event.y(), true)) {
                    this.button(EnchanterMenu.LEVEL_UP);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** A click on a tab, over the screen's top edge, drops nothing from the cursor. */
    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top) {
        return !this.overTab(x, y, false) && !this.overTab(x, y, true) && super.hasClickedOutside(x, y, left, top);
    }

    private void button(int id) {
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        this.click();
    }

    private void click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.onBankPage() && this.isHovering(LIST_X, LIST_Y, LIST_W, ROWS * ROW_H + 2, x, y)) {
            this.scroll = Mth.clamp(this.scroll - (int) Math.signum(scrollY), 0, Math.max(0, this.menu.rows().size() + 1 - ROWS));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        List<EnchanterBlockEntity.Learnt> rows = this.menu.rows();
        int row = this.rowAt(mouseX, mouseY, rows.size() + 1);
        if (row == 0) {
            lines.add(Component.translatable("gui.nooktech.enchanter.bank.table"));
            lines.add(Component.translatable("gui.nooktech.enchanter.bank.table.tip").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (row > 0) {
            EnchanterBlockEntity.Learnt learnt = rows.get(row - 1);
            Holder<Enchantment> chosen = this.menu.chosen();
            int level = chosen != null && learnt.enchantment().is(chosen) ? this.menu.chosenLevel() : learnt.level();
            int levels = EnchantmentExtractorBlockEntity.levels(learnt.enchantment(), level);
            lines.add(EnchantmentExtractorScreen.name(learnt.enchantment(), level).withStyle(ChatFormatting.WHITE));
            lines.add(Component.translatable("gui.nooktech.enchanter.bank.learnt",
                    Component.translatable("enchantment.level." + learnt.level())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.nooktech.enchanter.bank.cost", levels,
                    number(EnchantmentExtractorBlockEntity.experience(levels))).withStyle(ChatFormatting.GRAY));
            return;
        }
        super.tooltip(lines, mouseX, mouseY);
    }
}

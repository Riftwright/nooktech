package dev.nooktech.client;

import java.util.List;
import java.util.function.ToIntFunction;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.enchanting.EnchantmentExtractorMenu;
import dev.nookworks.Clamp;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * The Enchantment Extractor's screen: the enchanted item at the top left, and beside it the list of its enchantments -
 * each its name and level, and at the right in experience green the levels it costs, as an anvil shows a price. A row
 * clicked is the kind it takes off, framed in brass; clicked again, none. A curse's row is shown dimmed in red and does
 * nothing. With more than five the list scrolls. With no item in, the list says what to do, or which kind it takes off
 * and that what comes in without it is passed on. Along the foot, the plain books, the arrow and its two results.
 */
public class EnchantmentExtractorScreen extends TecMachineScreen<EnchantmentExtractorMenu> {
    /**
     * The list's well, its rows ten pixels high, five shown; its frame two pixels clear of the item's slot on its left
     * and of the tank on its right (TecLayout#TANK_X), as the bay's other parts keep apart.
     */
    public static final int LIST_X = 50;
    static final int LIST_Y = 19;
    public static final int LIST_W = 99;
    static final int ROW_H = 10;
    static final int ROWS = 5;
    private static final int CURSE = 0xFFB85A50;
    private static final int CHOSEN = 0xFF3A3222;
    private static final int HOVER = 0xFF2E333A;
    private static final int BRASS = 0xFFB08A3E;
    private static final int THUMB = 0xFF7E858F;
    /** The first row shown: the list scrolled down. */
    private int scroll;
    private int lastX;
    private int lastY;

    public EnchantmentExtractorScreen(EnchantmentExtractorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    private List<EnchantmentExtractorBlockEntity.Entry> entries() {
        return EnchantmentExtractorBlockEntity.entries(this.menu.input(), this.minecraft == null || this.minecraft.level == null ? null
                : this.minecraft.level.registryAccess());
    }

    /** The list row under ({@code mouseX}, {@code mouseY}), as its number in the whole list; -1 for none. */
    private int rowAt(double mouseX, double mouseY, int count) {
        for (int i = 0; i < Math.min(ROWS, count - this.scroll); i++) {
            if (this.isHovering(LIST_X, LIST_Y + 1 + i * ROW_H, LIST_W - 4, ROW_H, mouseX, mouseY)) {
                return this.scroll + i;
            }
        }
        return -1;
    }

    /** An enchantment's name and level, as its tooltip line reads, uncoloured. */
    static MutableComponent name(Holder<Enchantment> enchantment, int level) {
        return enchantment.value().description().copy().append(level(enchantment, level));
    }

    /** The level after an enchantment's name, with its space; nothing for one that has only the one level. */
    private static Component level(Holder<Enchantment> enchantment, int level) {
        return level != 1 || enchantment.value().getMaxLevel() != 1
                ? CommonComponents.SPACE.copy().append(Component.translatable("enchantment.level." + level)) : CommonComponents.EMPTY;
    }

    /**
     * A row's name in its room, worked on plain text: a class of its own holding no client class, so GameTests can read
     * it (the screen's would not load on a server).
     */
    public static final class RowText {
        private static final String ELLIPSIS = "\u2026";

        /**
         * An enchantment's {@code name} and its {@code level} (with its space, empty for one of one level) as a row writes
         * them in {@code room} pixels, by {@code width}: whole while they fit; past that the name alone cut short with an
         * ellipsis, as MachineStyle#fitText cuts, and the level after it - cut whole, the level went first, and a row
         * showed the levels it costs with no level for them (範囲ダメージ増… 12, for Sweeping Edge III).
         */
        public static String fit(String name, String level, int room, ToIntFunction<String> width) {
            if (width.applyAsInt(name + level) <= room) {
                return name + level;
            }
            int left = room - width.applyAsInt(level) - width.applyAsInt(ELLIPSIS);
            int end = 0;
            while (end < name.length()) {
                int next = name.offsetByCodePoints(end, 1);
                if (width.applyAsInt(name.substring(0, next)) > left) {
                    break;
                }
                end = next;
            }
            return name.substring(0, end).stripTrailing() + ELLIPSIS + level;
        }

        private RowText() {}
    }

    private boolean chosen(EnchantmentExtractorBlockEntity.Entry entry) {
        Holder<Enchantment> chosen = this.menu.chosen();
        return chosen != null && entry.enchantment().is(chosen);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        this.lastX = mouseX;
        this.lastY = mouseY;
        super.extractBackground(g);
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        super.extractBay(g, x, y);
        int lx = x + LIST_X;
        int ly = y + LIST_Y;
        g.fill(lx - 1, ly - 1, lx + LIST_W + 1, ly + ROWS * ROW_H + 3, 0xFF1A1C20);
        MachineStyle.well(g, lx, ly, LIST_W, ROWS * ROW_H + 2);
        List<EnchantmentExtractorBlockEntity.Entry> entries = this.entries();
        this.scroll = Clamp.clamp(this.scroll, 0, Math.max(0, entries.size() - ROWS));
        if (entries.isEmpty()) {
            this.emptyList(g, lx, ly);
            return;
        }
        int hovered = this.rowAt(this.lastX, this.lastY, entries.size());
        boolean scrolls = entries.size() > ROWS;
        int rowW = LIST_W - (scrolls ? 5 : 2);
        for (int i = 0; i < Math.min(ROWS, entries.size() - this.scroll); i++) {
            int index = this.scroll + i;
            EnchantmentExtractorBlockEntity.Entry entry = entries.get(index);
            int ry = ly + 1 + i * ROW_H;
            boolean chosen = this.chosen(entry);
            if (chosen) {
                g.fill(lx + 1, ry, lx + 1 + rowW, ry + ROW_H, BRASS);
                g.fill(lx + 2, ry + 1, lx + rowW, ry + ROW_H - 1, CHOSEN);
            } else if (index == hovered && entry.extractable()) {
                g.fill(lx + 1, ry, lx + 1 + rowW, ry + ROW_H, HOVER);
            }
            Component cost = Component.literal(String.valueOf(entry.levels()));
            int costW = entry.extractable() ? this.font.width(cost) : 0;
            int colour = !entry.extractable() ? CURSE : chosen ? MachineStyle.TITLE : MachineStyle.TEXT;
            // a name that fits as it always was; one too long cut short before its level, which stays (RowText)
            Component name = name(entry.enchantment(), entry.level());
            int room = rowW - 8 - costW;
            if (this.font.width(name) <= room) {
                g.text(this.font, name, lx + 4, ry + 1, colour, false);
            } else {
                g.text(this.font, RowText.fit(entry.enchantment().value().description().getString(),
                        level(entry.enchantment(), entry.level()).getString(), room, this.font::width), lx + 4, ry + 1, colour, false);
            }
            if (entry.extractable()) {
                g.text(this.font, cost, lx + rowW - 1 - costW, ry + 1, MachineStyle.EXPERIENCE_LIT, false);
            }
        }
        if (scrolls) {
            // a thumb down the right edge, as long as the part of the list shown
            int track = ROWS * ROW_H;
            int thumb = Math.max(6, track * ROWS / entries.size());
            int top = (track - thumb) * this.scroll / Math.max(1, entries.size() - ROWS);
            g.fill(lx + LIST_W - 3, ly + 1 + top, lx + LIST_W - 1, ly + 1 + top + thumb, THUMB);
        }
    }

    /**
     * With nothing in: what to do, or which kind it takes off and that the rest pass on. Japanese, Chinese and Korean are
     * broken into lines in their texts, at phrase boundaries (tools/gen_lang.py checks each fits): the font would break
     * them anywhere, mid-word.
     */
    private void emptyList(GuiGraphicsExtractor g, int lx, int ly) {
        Holder<Enchantment> chosen = this.menu.chosen();
        List<FormattedCharSequence> lines;
        int room = ROWS; // a line to a row: five down the well, three under the kind it takes off
        if (chosen == null) {
            lines = this.font.split(Component.translatable("gui.nooktech.enchantment_extractor.empty"), LIST_W - 8);
        } else {
            g.text(this.font, Component.translatable("gui.nooktech.enchantment_extractor.takes_off"), lx + 4, ly + 3, MachineStyle.DIM, false);
            MachineStyle.fitText(g, this.font, chosen.value().description(), lx + 4, ly + 3 + ROW_H, LIST_W - 8, MachineStyle.TITLE, false);
            lines = this.font.split(Component.translatable("gui.nooktech.enchantment_extractor.passes"), LIST_W - 8);
            ly += ROW_H * 2;
            room -= 2;
        }
        for (int i = 0; i < Math.min(lines.size(), room); i++) {
            g.text(this.font, lines.get(i), lx + 4, ly + 3 + i * ROW_H, MachineStyle.DIM, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        List<EnchantmentExtractorBlockEntity.Entry> entries = this.entries();
        int row = this.rowAt(event.x(), event.y(), entries.size());
        if (row < 0 || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        if (entries.get(row).extractable() && row < EnchantmentExtractorMenu.MOST_ROWS) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, EnchantmentExtractorMenu.ROW_BUTTON + row);
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.isHovering(LIST_X, LIST_Y, LIST_W, ROWS * ROW_H + 2, x, y)) {
            this.scroll = Clamp.clamp(this.scroll - (int) Math.signum(scrollY), 0, Math.max(0, this.entries().size() - ROWS));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        List<EnchantmentExtractorBlockEntity.Entry> entries = this.entries();
        int row = this.rowAt(mouseX, mouseY, entries.size());
        if (row >= 0) {
            EnchantmentExtractorBlockEntity.Entry entry = entries.get(row);
            lines.add(name(entry.enchantment(), entry.level()).withStyle(entry.extractable() ? ChatFormatting.WHITE : ChatFormatting.RED));
            if (!entry.extractable()) {
                lines.add(Component.translatable("gui.nooktech.enchantment_extractor.curse").withStyle(ChatFormatting.GRAY));
                return;
            }
            lines.add(Component.translatable("gui.nooktech.enchantment_extractor.cost", entry.levels(), number(entry.experience()))
                    .withStyle(ChatFormatting.GRAY));
            return; // its name and cost: the brass frame shows the kind chosen (the user, 2026-11-25: no "click to...")
        }
        super.tooltip(lines, mouseX, mouseY);
    }
}

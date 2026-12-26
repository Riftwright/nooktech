package dev.nooktech.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nookworks.client.gui.DrawnSlot;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.RedstoneButton;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.menu.tab.TabSlot;
import dev.nookworks.compat.jei.CjkLines;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

/**
 * The add-on's screens, in Nookworks' machine look (its MachineStyle): a steel panel, a recessed bay for the machine's
 * slots and gauges, a status display under it, the title in brass, and Nookworks' machine tabs on the right edge ({@link
 * #makeTabs}: Settings, with the redstone mode in it, Liquid and Add-on), as Nookworks' own machine screens have them. Subclasses say where
 * the bay ends, what the status says, and draw their own gauges. As Nookworks' screens do, they answer "why not?" on
 * hover: the status's detail under its line, and what an empty slot takes under its faded hint.
 */
public abstract class TecScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    protected static final int REDSTONE_X = 156;
    protected static final int REDSTONE_Y = 3;
    /** How wide a tooltip runs before it is broken onto another line: as Nookworks' Sorter breaks its hints. */
    public static final int TOOLTIP_W = 200;
    private final int bayBottom;
    private final int statusY;
    private final boolean inventory;
    private boolean titleCut;
    private boolean statusCut;
    /** Nookworks' machine tabs, on a screen that has them ({@link #makeTabs}); null on one without. */
    private @Nullable ScreenTabs tabs;

    protected TecScreen(M menu, Inventory inventory, Component title, int width, int height, int bayBottom, int statusY, int inventoryY) {
        super(menu, inventory, title, width, height);
        this.bayBottom = bayBottom;
        this.statusY = statusY;
        this.inventory = inventoryY >= 0;
        this.inventoryLabelY = inventoryY - 11;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    /** The redstone mode shown on its button, or null for a screen without one. */
    protected RedstoneMode redstoneMode() {
        return null;
    }

    /** The menu button the redstone button presses. */
    protected int redstoneButton() {
        return 0;
    }

    /**
     * Nookworks' machine tabs for this screen, made as it opens (after the screen's own init), or null for a screen
     * without them: every screen with a redstone mode has them (the Long Hopper's too since 2026-12-14), the Stock Sensor's
     * has nothing to put in one.
     */
    protected @Nullable ScreenTabs makeTabs() {
        return null;
    }

    /** How much of the screen stands over its panel (a page's tabs): the panel keeps that far from the window's top. */
    protected int over() {
        return 0;
    }

    /** The machine tabs, or null on a screen without them. */
    protected @Nullable ScreenTabs screenTabs() {
        return this.tabs;
    }

    @Override
    protected void init() {
        super.init();
        this.topPos = Math.max(this.topPos, this.over());
        this.tabs = this.makeTabs();
        if (this.redstoneMode() != null) {
            Runnable press = () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, this.redstoneButton());
            if (this.tabs != null) {
                // in the Settings tab, its mode named beside it, as on Nookworks' machine screens
                this.tabs.addSetting(this.addRenderableWidget(new RedstoneButton(0, 0, this::redstoneMode, press)),
                        () -> Component.translatable(this.redstoneMode().translationKey()));
            } else {
                this.addRenderableWidget(new RedstoneButton(this.leftPos + REDSTONE_X, this.topPos + REDSTONE_Y, this::redstoneMode, press));
            }
        }
        if (this.tabs != null) {
            // an open tab kept inside a small window, as Nookworks' machine screens keep theirs (its ScreenTabs.fit, 1.5):
            // the panel moved left as far as needs be. Here, before a screen's own widgets: they are set from the left
            // edge moved already, and the tabs move them with it from then on
            this.leftPos -= this.tabs.fit(this.children());
        }
    }

    /**
     * The wheel goes to the widget under the pointer first: vanilla's container screens ask their slots alone, so the
     * Coordinate Transporter's sliders never turned with it (found 2026-12-14). Over a ghost it stops here, unanswered
     * by anything of ours: left to go on, another mod's wheel clicked the ghost away (GhostSlots#keepsWheel).
     */
    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return this.getChildAt(x, y).filter(child -> child.mouseScrolled(x, y, scrollX, scrollY)).isPresent() || super.mouseScrolled(x, y, scrollX, scrollY)
                || dev.nooktech.GhostSlots.keepsWheel(this.menu, this.minecraft.player, slot -> this.isHovering(slot.x, slot.y, 16, 16, x, y));
    }

    /** What was just told its player - why a press did nothing -, shown on the status display till {@link #saidTill}. */
    private @Nullable Component said;
    private long saidTill;

    /** Shows {@code message} on the status display for three seconds. */
    protected void say(Component message) {
        this.said = message;
        this.saidTill = Util.getMillis() + 3000L;
    }

    /**
     * A message of ours over the hotbar while one of our screens is open: the screen hides it, so its status display says
     * it (a refused coordinate, a list that is full).
     */
    public static void onMessage(ClientChatReceivedEvent.System event) {
        if (event.isOverlay() && Minecraft.getInstance().gui.screen() instanceof TecScreen<?> screen
                && event.getMessage().getContents() instanceof TranslatableContents words && words.getKey().startsWith("message.nooktech.")) {
            screen.say(event.getMessage().plainCopy());
        }
    }

    private boolean saying() {
        return this.said != null && Util.getMillis() < this.saidTill;
    }

    private Component shownStatus() {
        return this.saying() ? this.said : this.statusLine();
    }

    private MachineStatus.Tone shownTone() {
        return this.saying() ? MachineStatus.Tone.BAD : this.tone();
    }

    /** What the status display says, and how it reads. */
    protected abstract Component statusLine();

    protected abstract MachineStatus.Tone tone();

    /** More about the status than its line has room for (what is missing, where it goes), shown on hover; null for none. */
    protected @Nullable Component statusDetail() {
        return null;
    }

    /** What fittings among the menu's slots are (a gear, a mesh): framed in brass. */
    protected boolean isFitting(Slot slot) {
        return false;
    }

    /**
     * Whether an empty slot stands for a thing the machine uses from elsewhere - the Data Bank's template set in the
     * Powered Smithing Table's template slot: framed wholly in brass and its hint drawn as the thing itself, not faded (the
     * user, 2026-11-25: corners of brass round a faded template did not say it was in use).
     */
    protected boolean inUse(Slot slot) {
        return false;
    }

    private static final int IN_USE_FRAME = 0xFFB08A3E;
    private static final int IN_USE_WELL = 0xFF3A3222;

    /**
     * Whether a slot {@link #inUse} stands for a thing that cannot be had now - the bank's template with no Data Bank
     * beside it that has it, with power: framed red, not brass, a red "!" at its corner, and its hover says why (the user,
     * 2026-11-26: 「選べない、ということが分かるようにして」).
     */
    protected boolean unavailable(Slot slot) {
        return false;
    }

    /** Why a slot {@link #unavailable} cannot be had, said under its hover's line. */
    protected Component unavailableWhy(Slot slot) {
        return Component.empty();
    }

    private static final int UNAVAILABLE_FRAME = 0xFFB0443A;
    private static final int UNAVAILABLE_WELL = 0xFF3A2424;
    private static final int UNAVAILABLE_MARK = 0xFFFF5A4A;

    /**
     * The menu slot its machine takes from next, framed in brass as a fitting is so the order it goes through a grid
     * shows (the Block Placer's next block); -1 for none.
     */
    protected int nextSlot() {
        return -1;
    }

    /** What an empty slot shows faded, saying what goes there; empty for nothing. */
    protected ItemStack hint(Slot slot) {
        return ItemStack.EMPTY;
    }

    /** What an empty slot with {@code hint} faded in it says on hover: "Takes" the thing, as Nookworks' slots do. */
    protected Component takes(Slot slot, ItemStack hint) {
        return Component.translatable("gui.nookworks.machine.slot_takes", hint.getHoverName()).withStyle(ChatFormatting.GRAY);
    }

    /**
     * Where the title's room ends: at the redstone button, or at whatever stands before it in the top bar; with the tabs
     * holding the redstone mode, at the panel's edge, as Nookworks' machine screens' titles run.
     */
    protected int titleEnd() {
        return this.redstoneMode() != null && this.tabs == null ? REDSTONE_X : this.imageWidth - 4;
    }

    /** The machine's own gauges and marks, drawn over the bay. */
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {}

    /** How deep the recessed bay is drawn: down to where the screen says it ends, unless a screen keeps a row out of it. */
    protected int bayHeight() {
        return this.bayBottom - 16;
    }

    /**
     * {@code line} broken into lines no wider than {@code width}, as a tooltip shows them. The font breaks only at spaces,
     * so Japanese and Chinese, which have none, were cut mid-word: those are broken by Nookworks' CjkLines instead - never
     * before a closing mark or a small kana, never between a figure and its unit - each piece in the line's own style.
     * Anything else as the font breaks it.
     */
    public static List<FormattedCharSequence> wrap(Font font, Component line, int width) {
        String text = line.getString();
        if (!CjkLines.needed(text)) {
            return font.split(line, width);
        }
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (String piece : CjkLines.wrap(text, width, font::width).split("\n")) {
            lines.add(Component.literal(piece).withStyle(line.getStyle()).getVisualOrderText());
        }
        return lines;
    }

    /**
     * {@code tip} as a button's tooltip, broken into lines as {@link #wrap} breaks them: vanilla's tooltip breaks a line only
     * at a space, so a Japanese or Chinese hint was cut mid-word. Its words read aloud as they are.
     */
    protected Tooltip wrappedTip(Component tip) {
        StringBuilder text = new StringBuilder();
        for (FormattedCharSequence line : wrap(this.font, tip, TIP_W)) {
            if (!text.isEmpty()) {
                text.append('\n');
            }
            line.accept((index, style, codePoint) -> {
                text.appendCodePoint(codePoint);
                return true;
            });
        }
        return Tooltip.create(Component.literal(text.toString()).withStyle(tip.getStyle()), tip);
    }

    /** How wide a button's tooltip runs before it is broken, as vanilla's tooltips. */
    private static final int TIP_W = 170;

    /** What the pointer over the screen at ({@code mouseX}, {@code mouseY}) is told; nothing for the slots' own. */
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {}

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        if (this.tabs != null) {
            this.leftPos -= this.tabs.fit(this.children()); // first: all that follows is drawn from the left edge
        }
        super.extractBackground(g);
        int x = this.leftPos;
        int y = this.topPos;
        if (this.tabs != null) {
            this.tabs.extractBackground(g, mouseX, mouseY); // under the panel, which covers their inner edge
        }
        MachineStyle.panel(g, x, y, this.imageWidth, this.imageHeight);
        MachineStyle.bay(g, x + 5, y + 16, this.imageWidth - 10, this.bayHeight());
        MachineStyle.display(g, x + 7, y + this.statusY, this.imageWidth - 14, 12, this.shownTone());
        for (Slot slot : this.menu.slots) {
            if (!slot.isActive() || slot instanceof TabSlot) {
                continue; // shown some other way, or not at all (what the Auto Crafter's pattern makes); a tab frames its own
            }
            if (this.inUse(slot) && !slot.hasItem()) {
                // a full brass frame round a warm well, as the Data Bank's grid frames the one in use; red, the thing
                // not to be had now
                boolean away = this.unavailable(slot);
                g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, away ? UNAVAILABLE_FRAME : IN_USE_FRAME);
                g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, away ? UNAVAILABLE_WELL : IN_USE_WELL);
            } else if (this.isFitting(slot) || slot.index == this.nextSlot()) {
                MachineStyle.fittingSlot(g, x + slot.x - 1, y + slot.y - 1, slot.hasItem());
            } else {
                MachineStyle.slot(g, x + slot.x - 1, y + slot.y - 1);
            }
        }
        this.extractBay(g, x, y);
    }

    /** The veil over a block's hint: lighter than the family's 0xB0, which made a block's colours unreadable. */
    private static final int BLOCK_VEIL = 0x90;

    /**
     * The slots drawn as ours ({@link #drawSlot}): since 26.4 every slot is a widget of its own, and the screen gives
     * them, drawn by what its {@code extractSlot} drew up to 26.3 (Nookworks' DrawnSlot, as its own machine screens).
     */
    @Override
    protected void updateSlotWidgets() {
        this.setSlotWidgets(DrawnSlot.all(this, this.slotTooltips(), this::drawSlot));
    }

    /** What a slot with something in it says on hover: its item's own tooltip, as vanilla's slots say. */
    protected SlotWidget.TooltipProvider slotTooltips() {
        return SlotWidget.defaultTooltip(this.minecraft);
    }

    /**
     * An empty slot shows its faded hint of what goes in it - but not while a stack is dragged across it, where vanilla
     * shows the share each slot will get (r21 review, T11-2: the hint hid it). Drawn from the panel's corner.
     */
    protected void drawSlot(GuiGraphicsExtractor g, DrawnSlot drawn) {
        Slot slot = drawn.slot();
        if (!slot.hasItem() && drawn.dragged() == null) {
            // the Liquid tab's slots show what the tabs say (an empty bucket, a filled one of what the machine takes)
            ItemStack tabHint = this.tabs != null && slot instanceof TabSlot ? this.tabs.hint(slot) : ItemStack.EMPTY;
            ItemStack hint = tabHint.isEmpty() ? this.hint(slot) : tabHint;
            if (!hint.isEmpty() && this.inUse(slot)) {
                g.fakeItem(hint, slot.x, slot.y); // the thing in use, as it is
                if (this.unavailable(slot)) {
                    g.text(this.font, "!", slot.x + 13, slot.y - 1, UNAVAILABLE_MARK, true);
                }
                return;
            }
            if (!hint.isEmpty()) {
                // a block's hint under a lighter veil: under the family's, a pumpkin's orange went a dull brown, a log or a
                // barrel at a glance (r21 review, L-gui14-5; Nookworks' MachineStyle#ghost with its veil, 1.4)
                MachineStyle.ghost(g, hint, slot.x, slot.y, hint.getItem() instanceof net.minecraft.world.item.BlockItem ? BLOCK_VEIL : 0xB0);
                return;
            }
        }
        drawn.drawItem(g);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        this.titleCut = MachineStyle.fitText(g, this.font, this.title, this.titleLabelX, this.titleLabelY, this.titleEnd() - 4 - this.titleLabelX,
                MachineStyle.TITLE, true);
        if (this.inventory) {
            g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, MachineStyle.DIM, false);
        }
        this.statusCut = MachineStyle.fitText(g, this.font, this.shownStatus(), 18, this.statusY + 2, this.imageWidth - 32,
                MachineStyle.toneColour(this.shownTone()), false);
    }

    /** The screen's own tooltips are set before the slots' (the first one set is the one shown), as Nookworks' screens'. */
    @Override
    protected void extractSlots(GuiGraphicsExtractor g) {
        this.extractTooltip(g, g.mouseX(), g.mouseY());
        super.extractSlots(g);
    }

    /** What the pointer is told by the screen itself; a slot's item tells its own (its widget's tooltip). */
    private void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        // the tabs' own first: a tab's name, a Settings label cut short, the Liquid tab's slots, dials and choices
        List<Component> lines = new ArrayList<>(this.tabs == null ? List.of() : this.tabs.tooltip(mouseX, mouseY));
        boolean overStatus = lines.isEmpty() && this.isHovering(7, this.statusY, this.imageWidth - 14, 12, mouseX, mouseY);
        Component detail = overStatus ? this.statusDetail() : null;
        if (!lines.isEmpty()) {
            // the tabs said it
        } else if (this.titleCut && this.isHovering(this.titleLabelX, this.titleLabelY, this.titleEnd() - 4 - this.titleLabelX, 9, mouseX, mouseY)) {
            lines.add(this.title);
        } else if (overStatus && (this.statusCut || detail != null)) {
            lines.add(this.shownStatus());
            if (detail != null && !this.saying()) {
                lines.add(detail.copy().withStyle(ChatFormatting.GRAY));
            }
        } else {
            this.tooltip(lines, mouseX, mouseY);
            // an empty slot with a faded hint in it says what it takes, as Nookworks' do
            Slot hovered = this.getRawHoveredSlot();
            if (lines.isEmpty() && hovered != null && !hovered.hasItem()) {
                ItemStack hint = this.hint(hovered);
                if (!hint.isEmpty()) {
                    lines.add(this.takes(hovered, hint));
                    if (this.inUse(hovered) && this.unavailable(hovered)) {
                        lines.add(this.unavailableWhy(hovered).copy().withColor(UNAVAILABLE_MARK));
                    }
                }
            }
        }
        if (!lines.isEmpty() && this.menu.getCarried().isEmpty()) {
            // broken here, Japanese and Chinese between words (wrap), and handed over as lines: given as texts, the game
            // would break them again at the screen's edge, mid-word
            List<FormattedCharSequence> broken = new ArrayList<>();
            for (Component line : lines) {
                broken.addAll(wrap(this.font, line, TOOLTIP_W));
            }
            if (this.tooltipLeft(mouseX, mouseY)) {
                g.setTooltipForNextFrame(this.font, broken, Optional.empty(), LEFT_OF_POINTER, mouseX, mouseY, false, null);
            } else {
                g.setTooltipForNextFrame(broken, mouseX, mouseY);
            }
        }
    }

    /**
     * Whether the tooltip at ({@code mouseX}, {@code mouseY}) is drawn to the left of the pointer: over a picker whose
     * preview stands to its right (the Powered Smithing Table's armour stand, the Powered Loom's banner), so the name of
     * what is pointed at does not cover the very thing it shows (the user, 2026-11-25).
     */
    protected boolean tooltipLeft(int mouseX, int mouseY) {
        return false;
    }

    /** A tooltip ending just left of the pointer, as vanilla's starts just right of it; kept on the screen. */
    private static final net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner LEFT_OF_POINTER =
            (screenWidth, screenHeight, x, y, width, height) -> new org.joml.Vector2i(
                    Math.max(4, x - 12 - width), Math.max(4, Math.min(y - 12, screenHeight - height - 4)));

    /** Whether the mouse's press was on a tab, so its release is not the slots' either ({@link #mouseReleased}). */
    private boolean tabPressed;

    /** The tabs first: a click on one opens or shuts it, on the Liquid tab's choices picks the liquid drawn. */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        this.tabPressed = this.tabs != null && this.tabs.mouseClicked(event);
        return this.tabPressed || super.mouseClicked(event, doubleClick);
    }

    /**
     * The release of a press on a tab does nothing: the tab has moved or shut under the pointer by then, and the game took
     * the release for a click outside the screen and threw what was on the cursor (the review of 2026-12-14).
     */
    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.tabPressed) {
            this.tabPressed = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    /** A click on a tab is no click outside the screen: it throws nothing. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY) {
        return super.hasClickedOutside(mouseX, mouseY) && (this.tabs == null || !this.tabs.inside(mouseX, mouseY));
    }

    /** A widget before the slots lying round it (Nookworks' DrawnSlot#widgetFirst), as on its machine screens. */
    @Override
    public Optional<GuiEventListener> getChildAt(double x, double y) {
        return DrawnSlot.widgetFirst(this.children(), x, y);
    }
}

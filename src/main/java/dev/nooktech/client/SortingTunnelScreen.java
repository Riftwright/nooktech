package dev.nooktech.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.conveyor.SortingTunnelBlockEntity;
import dev.nooktech.conveyor.SortingTunnelMenu;
import dev.nookworks.client.gui.DrawnSlot;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import dev.nookworks.client.gui.TagPickerView;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A Sorting Tunnel's screen (SortingTunnelMenu), in the machines' look: its two lists in brass-edged ghost slots as
 * Nookworks' sorter's filter - the left list on the left, the right list on the right, each under its caption, a lamp
 * switch: lit, the list is set to Exclude and reads "All else: left" (the user, 2026-11-25) - and
 * between them the tunnel seen from above, its belt running up the screen the way it carries, an arrow out of each side
 * lit brass where that side's list names something and one on up for what rides through. The Precision Sorting Tunnel
 * has the Precision Sorter's Exact switch (its lamp lit while it is on) and its Tags button in a row under the lists; the tag
 * picker is the Precision Sorter's own (Nookworks' TagPickerView), opening over the lists - a sample slot, the sample's
 * mod and its tags to tick, each with how many items it holds and what they are on hover - with Register left and
 * Register right in a row and Back under them. A tag entry wears a brass "#", a mod entry a brass "@", and says on hover
 * what it catches, as on the sorter. What waits at its entrance shows at the right of the inventory's caption, as the
 * sorter shows what it holds; its status under the bay says why it waits. Its redstone mode in Nookworks' Settings tab
 * on the right edge.
 */
public class SortingTunnelScreen extends TecScreen<SortingTunnelMenu> implements TabbedScreen {
    /** The picture's column, between the lists' frames, and its middle. */
    private static final int MID_X = 64;
    private static final int MID_W = 50;
    private static final int MID = MID_X + MID_W / 2;
    /** The Precision Sorting Tunnel's switch and button, in a row under the lists, the screen's middle between them. */
    private static final int BUTTON_W = 52;
    private static final int BUTTON_H = 18;
    private static final int BUTTONS_X = (SortingTunnelMenu.WIDTH - 2 * BUTTON_W - 4) / 2;
    /** A list's caption's room: from its list's edge to the bay's middle. */
    private static final int CAPTION_W = 78;
    private static final int BRASS = 0xFFE2C27A;
    private static final int GREY = 0xFF6A717B;

    private final List<SteelButton> sorting = new ArrayList<>();
    private @Nullable SteelButton exact;
    /** The lists' captions, each its Exclude switch: the left's and the right's. */
    private @Nullable SteelButton excludeLeft;
    private @Nullable SteelButton excludeRight;
    /** A caption switch's height, in the bay over its list. */
    private static final int CAPTION_H = 11;
    /** The Precision Sorting Tunnel's tag picker, the left list's Register first as the menu's destinations are; null on the plain one. */
    private final @Nullable TagPickerView view;

    public SortingTunnelScreen(SortingTunnelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, SortingTunnelMenu.WIDTH, SortingTunnelMenu.height(menu.tier()), SortingTunnelMenu.bayBottom(menu.tier()),
                SortingTunnelMenu.statusY(menu.tier()), SortingTunnelMenu.inventoryY(menu.tier()));
        this.view = menu.tier().configurable ? new TagPickerView(this, menu.picker(), List.of(
                TagPickerView.Destination.plain(() -> Component.translatable("gui.nooktech.sorting_tunnel.register_left"),
                        () -> Component.translatable("gui.nooktech.sorting_tunnel.list_full"),
                        () -> Component.translatable("gui.nooktech.sorting_tunnel.picker.taken_left")),
                TagPickerView.Destination.plain(() -> Component.translatable("gui.nooktech.sorting_tunnel.register_right"),
                        () -> Component.translatable("gui.nooktech.sorting_tunnel.list_full"),
                        () -> Component.translatable("gui.nooktech.sorting_tunnel.picker.taken_right"))), this::showMode) : null;
    }

    /** Where the screen's panel stands, for JEI's ghosts (compat.jei.StockGhosts). */
    public int left() {
        return this.leftPos;
    }

    public int top() {
        return this.topPos;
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
        return SortingTunnelMenu.BUTTON_REDSTONE;
    }

    /** The picture's foot: the lists'. */
    private int pictureBottom() {
        return SortingTunnelMenu.LIST_Y + SortingTunnelMenu.rows(this.menu.tier()) * 18;
    }

    @Override
    protected void init() {
        super.init();
        this.sorting.clear();
        int captionY = this.topPos + SortingTunnelMenu.LIST_Y - CAPTION_H - 2;
        this.excludeLeft = this.addRenderableWidget(new SteelButton(this.leftPos + SortingTunnelMenu.LEFT_X - 1, captionY, CAPTION_W, CAPTION_H,
                this.captionLabel(false), () -> this.press(SortingTunnelMenu.BUTTON_EXCLUDE_LEFT)));
        this.excludeRight = this.addRenderableWidget(new SteelButton(this.leftPos + SortingTunnelMenu.RIGHT_X + 3 * 18 - 1 - CAPTION_W, captionY,
                CAPTION_W, CAPTION_H, this.captionLabel(true), () -> this.press(SortingTunnelMenu.BUTTON_EXCLUDE_RIGHT)));
        for (SteelButton caption : List.of(this.excludeLeft, this.excludeRight)) {
            caption.setTooltip(this.wrappedTip(Component.translatable("gui.nooktech.sorting_tunnel.exclude.tooltip")));
            this.sorting.add(caption);
        }
        if (this.view == null) {
            this.showMode();
            return;
        }
        int y = this.topPos + SortingTunnelMenu.BUTTONS_Y;
        this.exact = this.addRenderableWidget(new SteelButton(this.leftPos + BUTTONS_X, y, BUTTON_W, BUTTON_H, this.exactLabel(),
                () -> this.press(SortingTunnelMenu.BUTTON_EXACT)));
        this.exact.setTooltip(Tooltip.create(Component.translatable("gui.nooktech.sorting_tunnel.exact.tooltip")));
        this.sorting.add(this.exact);
        SteelButton tags = this.addRenderableWidget(new SteelButton(this.leftPos + BUTTONS_X + BUTTON_W + 4, y, BUTTON_W, BUTTON_H,
                Component.translatable("gui.nookworks.sorter.pick_tags"), this.view::open));
        tags.setTooltip(Tooltip.create(Component.translatable("gui.nooktech.sorting_tunnel.pick_tags.tooltip")));
        this.sorting.add(tags);
        // Register left and Register right in a row under the picker's list, Back under them (TagPicker's rule)
        this.view.init(this.leftPos, this.topPos, this::addRenderableWidget);
        this.viewLeft = this.leftPos;
        this.showMode();
    }

    /**
     * The left edge the picker was laid out from. Nookworks' TagPickerView keeps the edge it is made at, and lays its
     * buttons and list out from it each tick; the panel moved by an open tab in a small window (TecScreen, ScreenTabs.fit)
     * left the picker where the panel had been. So the screen's widgets are made again, from the edge moved, once it moves.
     */
    private int viewLeft;

    private void press(int id) {
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
    }

    /** Its own widgets hidden while the picker covers the lists; the picker shows and hides its own. */
    private void showMode() {
        boolean picking = this.menu.picking();
        this.sorting.forEach(w -> w.setVisible(!picking));
    }

    /** A list's caption: where it sends, its lamp lit while it is set to Exclude ("All else: left"). */
    private Component captionLabel(boolean right) {
        boolean on = this.menu.excludes(right);
        String key = "gui.nooktech.sorting_tunnel.to_" + (right ? "right" : "left") + (on ? ".except" : "");
        return Component.literal("● ").withColor(on ? 0xE2A33A : 0x3A3F46).append(Component.translatable(key).withColor(on ? 0xE6E0CE : 0xA3A9B2));
    }

    private Component exactLabel() {
        boolean on = this.menu.exact();
        return Component.literal("● ").withColor(on ? 0x7EDC7E : 0x3A3F46)
                .append(Component.translatable("gui.nookworks.sorter.components.name").withColor(on ? 0xE6E0CE : 0xA3A9B2));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.view != null && this.leftPos != this.viewLeft) {
            this.rebuildWidgets(); // the panel moved by an open tab: the picker laid out again from where it is now
        }
        if (this.exact != null) {
            this.exact.setMessage(this.exactLabel());
        }
        if (this.excludeLeft != null && this.excludeRight != null) {
            this.excludeLeft.setMessage(this.captionLabel(false));
            this.excludeRight.setMessage(this.captionLabel(true));
        }
        this.showMode();
        if (this.view != null) {
            this.view.tick();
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
            case NONE -> Component.translatable(this.menu.running() ? "gui.nooktech.sorting_tunnel.status.sorting"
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
            case NONE -> this.menu.running() ? null : Component.translatable("gui.nooktech.sorting_tunnel.status.still.detail");
        };
    }

    // ---- the picker: its lines, its bar, and a release after Register or Back kept off the slots back under it ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.view != null && this.view.mouseClicked(event)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.view != null && this.view.mouseDragged(event)) {
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.view != null && this.view.mouseReleased(event)) {
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.view != null && this.view.mouseScrolled(x, y, scrollY)) {
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    // ---- drawing ----

    /** Whether {@code slot} is one of the lists' ghosts. */
    private boolean isEntry(@Nullable Slot slot) {
        return slot != null && slot.index < 2 * SortingTunnelBlockEntity.LIST;
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        // the lists' slots edged in brass, as a sorter's filter: patterns, not stores (the picker edges its sample's)
        for (Slot slot : this.menu.slots) {
            if (slot.isActive() && this.isEntry(slot)) {
                MachineStyle.filterSlot(g, x + slot.x - 1, y + slot.y - 1);
            }
        }
        if (this.menu.picking()) {
            return; // the picker's list over the lists (extractBackground)
        }
        // the captions are the lists' Exclude switches (init), over each list as far as the bay's middle
        this.drawTunnel(g, x + MID, y + SortingTunnelMenu.LIST_Y, y + this.pictureBottom());
    }

    /**
     * The tunnel from above, between {@code top} and {@code bottom} round the column's middle {@code cx}: its belt up the
     * screen, the housing over its middle with an outlet each side, an arrow out of each - brass where that side's list
     * names something, grey where it is empty - and one on up out of its front for what rides through.
     */
    private void drawTunnel(GuiGraphicsExtractor g, int cx, int top, int bottom) {
        int mid = (top + bottom) / 2;
        // the belt, its rails either side
        g.fill(cx - 7, top + 6, cx + 7, bottom - 2, 0xFF121418);
        g.fill(cx - 8, top + 6, cx - 7, bottom - 2, 0xFF4A5059);
        g.fill(cx + 7, top + 6, cx + 8, bottom - 2, 0xFF4A5059);
        for (int sy = top + 9; sy < bottom - 4; sy += 4) {
            g.fill(cx - 5, sy, cx + 5, sy + 1, 0xFF23262B); // the belt's grooves
        }
        // the housing over its middle: a roof of slats, an outlet open each side
        int h0 = mid - 10;
        int h1 = mid + 10;
        g.fill(cx - 10, h0, cx + 10, h1, 0xFF2C3037);
        g.fill(cx - 9, h0 + 1, cx + 9, h1 - 1, 0xFF6A717B);
        for (int sy = h0 + 3; sy < h1 - 2; sy += 3) {
            g.fill(cx - 8, sy, cx + 8, sy + 1, 0xFF3A3F46);
        }
        g.fill(cx - 10, mid - 3, cx - 9, mid + 4, 0xFF121418);
        g.fill(cx + 9, mid - 3, cx + 10, mid + 4, 0xFF121418);
        // the arrows: out of each side, lit where its list names something or is set to Exclude; on up for what rides through
        int leftColour = this.menu.excludes(false) || this.menu.free(this.menu.leftList()) < SortingTunnelBlockEntity.LIST ? BRASS : GREY;
        int rightColour = this.menu.excludes(true) || this.menu.free(this.menu.rightList()) < SortingTunnelBlockEntity.LIST ? BRASS : GREY;
        g.fill(cx - 22, mid, cx - 11, mid + 2, leftColour);
        g.fill(cx - 23, mid - 2, cx - 22, mid + 4, leftColour);
        g.fill(cx - 24, mid - 1, cx - 23, mid + 3, leftColour);
        g.fill(cx + 11, mid, cx + 22, mid + 2, rightColour);
        g.fill(cx + 22, mid - 2, cx + 23, mid + 4, rightColour);
        g.fill(cx + 23, mid - 1, cx + 24, mid + 3, rightColour);
        g.fill(cx - 1, top + 1, cx + 1, h0 - 1, GREY);
        g.fill(cx - 3, top + 2, cx + 3, top + 3, GREY);
        g.fill(cx - 2, top + 1, cx + 2, top + 2, GREY);
    }

    /** The picker over the lists while it is open: its sample's frame, its list, its scrollbar. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        super.extractBackground(g);
        if (this.view != null) {
            this.view.extractBackground(g, mouseX, mouseY);
        }
    }

    /** A tag entry wears a brass "#", a mod entry a brass "@", as on Nookworks' sorter. */
    @Override
    protected void drawSlot(GuiGraphicsExtractor graphics, DrawnSlot drawn) {
        super.drawSlot(graphics, drawn);
        Slot slot = drawn.slot();
        if (this.isEntry(slot)) {
            TagPickerView.markEntry(graphics, slot);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        super.extractLabels(g);
        ItemStack waiting = this.menu.waiting();
        if (!waiting.isEmpty()) {
            // what waits at its entrance, at the caption row's right end, as Nookworks' sorter shows what it holds
            int y = SortingTunnelMenu.inventoryY(this.menu.tier()) - 17;
            Component word = Component.translatable("gui.nooktech.sorting_tunnel.waiting_item");
            g.text(this.font, word, SortingTunnelMenu.WAITING_X - 3 - this.font.width(word), this.inventoryLabelY, MachineStyle.DIM, false);
            g.item(waiting, SortingTunnelMenu.WAITING_X, y);
            g.itemDecorations(this.font, waiting, SortingTunnelMenu.WAITING_X, y);
        }
        if (this.view != null) {
            this.view.extractLabels(g); // "Sample" under its slot
        }
    }

    // ---- what the pointer is told ----

    /**
     * What a tag or mod entry catches, in place of its sample's own tooltip, in the sorter's words: the slot's widget's
     * tooltip since 26.4, as on Nookworks' sorter.
     */
    @Override
    protected SlotWidget.TooltipProvider slotTooltips() {
        return (slot, stack) -> {
            List<Component> entry = this.isEntry(slot) ? TagPickerView.entryTooltip(stack, "gui.nookworks.sorter.tag_entry") : null;
            return Tooltip.createForItem(entry != null ? entry : getTooltipFromItem(this.minecraft, stack), stack);
        };
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        // the picker's: a line's tag or mod and which list holds it already, a Register switched off and why, the sample slot
        if (this.view != null) {
            lines.addAll(this.view.tooltip(mouseX, mouseY));
        }
        if (!lines.isEmpty() || this.menu.picking()) {
            return;
        }
        // what waits at the entrance, on its picture at the caption row's end
        ItemStack waiting = this.menu.waiting();
        Component word = Component.translatable("gui.nooktech.sorting_tunnel.waiting_item");
        int waitingLeft = SortingTunnelMenu.WAITING_X - 3 - this.font.width(word);
        if (!waiting.isEmpty() && this.isHovering(waitingLeft, SortingTunnelMenu.inventoryY(this.menu.tier()) - 17,
                SortingTunnelMenu.WAITING_X + 16 - waitingLeft, 16, mouseX, mouseY)) {
            lines.add(waiting.getHoverName());
            lines.add(Component.translatable("gui.nooktech.sorting_tunnel.waiting_item.tooltip").withStyle(ChatFormatting.GRAY));
            return;
        }
        // an empty entry: what the list does and how it is set (a caption, its switch, says its own)
        if (this.isEntry(this.getRawHoveredSlot()) && !this.getRawHoveredSlot().hasItem()) {
            boolean right = this.getRawHoveredSlot().container == this.menu.rightList();
            lines.add(Component.translatable(right ? "gui.nooktech.sorting_tunnel.right_list.tooltip" : "gui.nooktech.sorting_tunnel.left_list.tooltip"));
            lines.add(Component.translatable("gui.nooktech.sorting_tunnel.list.tooltip").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (this.isHovering(MID_X, SortingTunnelMenu.LIST_Y, MID_W, this.pictureBottom() - SortingTunnelMenu.LIST_Y, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.nooktech.sorting_tunnel.picture.tooltip"));
        }
    }
}

package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.quarry.QuarryMenu;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;

/**
 * The Quarry's screen: its power down the left as every machine's; its chunk map as the Chunk Loader's - the seven by
 * seven chunks round it drawn from above, each chosen to clear edged amber, the one it digs now lit green, those cleared
 * steel blue, those skipped for a claim red, the rest dimmed, its own in the middle marked and never chosen; and at the
 * right its three enchanted books over its discard filter. A click on the map chooses a chunk or lets it go, a drag
 * carries that on (only its owner may); a chunk on hover says how far along it is. The status's detail, on hover, says
 * the layer it is on and the blocks left, or, its chunks let go while it waited, what takes them again. Its Start button,
 * in the machine screens' steel, stands at the top bar's right end (its redstone mode is in the Settings tab), Stop while
 * it digs (DECISIONS: it digs only once started); it starts only with chunks chosen and power in store, and its map is
 * held while it digs. Its discard filter's ghosts are framed in the dull red of a filter that keeps things out.
 */
public class QuarryScreen extends TecMachineScreen<QuarryMenu> {
    private static final int CELL = 10;
    private static final int SIDE = QuarryBlockEntity.SIDE;
    public static final int MAP = CELL * SIDE;
    private static final int MAP_X = 25;
    /** The map's frame ends on the power gauge's foot and the discard filter's (TecLayout#QUARRY). */
    public static final int MAP_Y = 22;
    /** The right column's labels: its books', its filter's. */
    private static final int COLUMN_X = 103;
    private static final int BOOKS_LABEL_Y = 18;
    private static final int FILTER_LABEL_Y = 48;
    private static final int COLUMN_W = 176 - 7 - COLUMN_X;

    private static final int TO_DIG_FILL = 0x33E0A040;
    private static final int TO_DIG_EDGE = 0xFFE8A84A;
    private static final int DIGGING_FILL = 0x4448D06C;
    private static final int DIGGING_EDGE = 0xFF6FE08A;
    private static final int CLEARED_FILL = 0x66324A66;
    private static final int CLEARED_EDGE = 0xFF8AA8C8;
    private static final int DENIED_FILL = 0x55902A20;
    private static final int DENIED_EDGE = 0xFFE0604A;
    private static final int UNCHOSEN = 0x8C0C0D10;
    private static final int GRID = 0x40000000;
    private static final int HOVER = 0xFFF2F2F2;
    /** The books shown faded in an empty book slot, in turn: every enchantment it works with. */
    private static final List<ResourceKey<Enchantment>> SHOWN = List.of(Enchantments.SILK_TOUCH, Enchantments.FORTUNE, Enchantments.EFFICIENCY,
            Enchantments.UNBREAKING);

    /**
     * The Start button's height, as the redstone button's; where it ends, at the top bar's right end, where the redstone
     * button stood before the machine tabs took it into Settings; and the gap the title keeps before it.
     */
    private static final int START_H = 14;
    private static final int START_END = REDSTONE_X + 14;
    private static final int START_GAP = 2;

    private final ChunkMapLand land = new ChunkMapLand(SIDE, CELL);
    private @Nullable SteelButton start;
    /**
     * Its map's choices at once, in the Settings tab under its redstone mode, each named beside it (the user, 2026-11-14,
     * as the Chunk Loader's): every chunk, none, and every chunk with no player's machine in it, so a base under it is
     * never dug (QuarryBlockEntity#chooseClear).
     */
    private static final String CLEAR = "gui.nooktech.quarry.clear_of_machines";
    private @Nullable SteelButton allOn;
    private @Nullable SteelButton allOff;
    private @Nullable SteelButton clear;
    private @Nullable Component allTip;
    /** Whether their hints have been set since the screen was laid out. */
    private boolean tipsSet;
    /** What its hint says now, so it is broken into lines only when that changes. */
    private @Nullable Component startTip;
    private int painting = -1;

    public QuarryScreen(QuarryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        if (this.minecraft.level != null && this.menu.pos() != null) {
            this.land.read(this.minecraft.level, this.menu.pos());
        }
        int w = this.startWidth();
        this.startTip = null;
        this.start = this.addRenderableWidget(new SteelButton(this.leftPos + START_END - w, this.topPos + REDSTONE_Y, w, START_H,
                this.startLabel(), () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId,
                        this.menu.started() ? QuarryMenu.STOP : QuarryMenu.START)));
        this.allOn = this.setting(MapButtons.allOn(this.press(QuarryMenu.ALL_ON)), MapButtons.ON);
        this.allOff = this.setting(MapButtons.allOff(this.press(QuarryMenu.ALL_OFF)), MapButtons.OFF);
        this.clear = this.setting(MapButtons.withoutMachines(CLEAR, this.press(QuarryMenu.CLEAR_OF_MACHINES)), CLEAR);
        this.allTip = null;
        this.tipsSet = false;
        this.updateStart();
    }

    /** {@code button} in the Settings tab, named {@code key} beside it. */
    private SteelButton setting(SteelButton button, String key) {
        return this.screenTabs().addSetting(this.addRenderableWidget(button), () -> Component.translatable(key));
    }

    private Runnable press(int id) {
        return () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
    }

    /** Wide enough for its words either way. */
    private int startWidth() {
        return Math.max(this.font.width(Component.translatable("gui.nooktech.quarry.start")),
                this.font.width(Component.translatable("gui.nooktech.quarry.stop"))) + 10;
    }

    private Component startLabel() {
        return Component.translatable(this.menu.started() ? "gui.nooktech.quarry.stop" : "gui.nooktech.quarry.start");
    }

    /**
     * Its words, whether it may be pressed, and on hover only why not: not its owner's player, no chunks left to dig, no
     * power. Pressable, it says nothing more than its word (the user, 2026-11-25: no words a button's own name says).
     */
    private void updateStart() {
        if (this.start == null) {
            return;
        }
        this.start.setMessage(this.startLabel());
        String why = !this.menu.mayChange() || this.menu.started() ? null
                : !this.menu.workLeft() ? "gui.nooktech.quarry.start.no_chunks"
                : this.menu.energy() <= 0 ? "gui.nooktech.quarry.start.no_power" : null;
        this.start.active = this.menu.mayChange() && (this.menu.started() || this.menu.workLeft() && this.menu.energy() > 0);
        Component tip = why != null ? Component.translatable(why)
                : !this.menu.mayChange() ? Component.translatable("gui.nooktech.chunk_loader.not_yours", this.menu.ownerName()) : null;
        if (!java.util.Objects.equals(tip, this.startTip)) {
            this.startTip = tip;
            this.start.setTooltip(tip == null ? null : this.wrappedTip(tip));
        }
        // its map's choices at once: its owner's, and not while it digs (its map is held then)
        if (this.allOn != null && this.allOff != null && this.clear != null) {
            boolean may = this.menu.mayChange() && !this.menu.started();
            this.allOn.active = may;
            this.allOff.active = may;
            this.clear.active = may;
            Component held = !this.menu.mayChange() ? Component.translatable("gui.nooktech.chunk_loader.not_yours", this.menu.ownerName())
                    : this.menu.started() ? Component.translatable("gui.nooktech.quarry.map_held") : null;
            if (!java.util.Objects.equals(held, this.allTip) || !this.tipsSet) {
                this.tipsSet = true;
                this.allTip = held;
                // "all" and "none" are named beside them: on hover only why they are held
                this.allOn.setTooltip(held != null ? this.wrappedTip(held) : null);
                this.allOff.setTooltip(held != null ? this.wrappedTip(held) : null);
                this.clear.setTooltip(this.wrappedTip(held != null ? held : Component.translatable(CLEAR + ".hint")));
            }
        }
    }

    /** The title ends before the Start button. */
    @Override
    protected int titleEnd() {
        return START_END - START_GAP - this.startWidth();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updateStart();
        if (this.minecraft.level != null && this.menu.pos() != null) {
            this.land.tick(this.minecraft.level, this.menu.pos());
        }
    }

    private int cellAt(double x, double y) {
        int mx = (int) Math.floor(x) - this.leftPos - MAP_X;
        int my = (int) Math.floor(y) - this.topPos - MAP_Y;
        return mx < 0 || my < 0 || mx >= MAP || my >= MAP ? -1 : my / CELL * SIDE + mx / CELL;
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        super.extractBay(g, x, y);
        int left = x + MAP_X;
        int top = y + MAP_Y;
        this.land.draw(g, left, top);
        int working = this.menu.workingCell();
        for (int cell = 0; cell < QuarryBlockEntity.CELLS; cell++) {
            int cx = left + cell % SIDE * CELL;
            int cy = top + cell / SIDE * CELL;
            int fill;
            int edge;
            if (!this.menu.chosen(cell)) {
                fill = UNCHOSEN;
                edge = GRID;
            } else if (this.menu.denied(cell)) {
                fill = DENIED_FILL;
                edge = DENIED_EDGE;
            } else if (this.menu.cleared(cell)) {
                fill = CLEARED_FILL;
                edge = CLEARED_EDGE;
            } else if (cell == working) {
                fill = DIGGING_FILL;
                edge = DIGGING_EDGE;
            } else {
                fill = TO_DIG_FILL;
                edge = TO_DIG_EDGE;
            }
            g.fill(cx, cy, cx + CELL, cy + CELL, fill);
            g.outline(cx, cy, CELL, CELL, edge);
        }
        int ox = left + QuarryBlockEntity.CENTRE % SIDE * CELL + CELL / 2;
        int oy = top + QuarryBlockEntity.CENTRE / SIDE * CELL + CELL / 2;
        g.fill(ox - 2, oy - 2, ox + 2, oy + 2, ChunkMapLand.FRAME);
        g.fill(ox - 1, oy - 1, ox + 1, oy + 1, MachineStyle.TITLE);
    }

    /**
     * Its discard filter's ghosts framed in a filter's dull red, as Nookworks' Sorters frame what they keep out: drawn in
     * the brass of its books' fittings beside them, they read as three more places for books.
     */
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        for (Slot slot : this.menu.slots) {
            if (this.menu.isDiscard(slot)) {
                MachineStyle.denySlot(g, this.leftPos + slot.x - 1, this.topPos + slot.y - 1);
            }
        }
        int cell = this.cellAt(mouseX, mouseY);
        if (cell >= 0 && this.menu.mayChange() && cell != QuarryBlockEntity.CENTRE) {
            g.outline(this.leftPos + MAP_X + cell % SIDE * CELL, this.topPos + MAP_Y + cell / SIDE * CELL, CELL, CELL, HOVER);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        super.extractLabels(g, xm, ym);
        MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.quarry.books"), COLUMN_X, BOOKS_LABEL_Y, COLUMN_W, MachineStyle.DIM, false);
        MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.quarry.discard"), COLUMN_X, FILTER_LABEL_Y, COLUMN_W, MachineStyle.DIM,
                false);
    }

    /** An empty book slot shows the books it takes, in turn. */
    @Override
    protected ItemStack hint(Slot slot) {
        if (slot.index >= QuarryBlockEntity.BOOKS || this.minecraft == null || this.minecraft.level == null) {
            return ItemStack.EMPTY;
        }
        ResourceKey<Enchantment> key = SHOWN.get((int) ((Util.getMillis() / 1000 + slot.index) % SHOWN.size()));
        return this.minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key)
                .map(holder -> EnchantmentHelper.createBook(new EnchantmentInstance(holder, holder.value().getMaxLevel()))).orElse(ItemStack.EMPTY);
    }

    @Override
    protected Component takes(Slot slot, ItemStack hint) {
        return Component.translatable("gui.nooktech.quarry.book").withStyle(ChatFormatting.GRAY);
    }

    /** Digging, how fast beside its power: the blocks it dug over the last second (DECISIONS: its pace, not only its FE/t). */
    @Override
    protected Component statusLine() {
        if (this.menu.status() == TecStatus.QUARRYING) {
            return Component.translatable("gui.nooktech.quarry.status", number(this.menu.energyRate()), number(this.menu.extra()));
        }
        return super.statusLine();
    }

    /**
     * Digging, the layer it is on and the blocks left; else its status's own detail, and under it, with its chunks let go
     * while it waited, what takes them again (the power, or room) - a "No power" over a gauge with power in it says why.
     */
    @Override
    protected @Nullable Component statusDetail() {
        if (this.menu.status() == TecStatus.QUARRYING && this.menu.working()) {
            return Component.translatable("gui.nooktech.quarry.progress", this.menu.layer(), number(this.menu.leftInAll()));
        }
        Component detail = super.statusDetail();
        Component letGo = QuarryBlockEntity.letGoLine(this.menu.letGo(), this.menu.status(), this.menu.goOnAt());
        if (letGo == null) {
            return detail;
        }
        // a line of its own: the tooltip breaks there (TecScreen#wrap)
        return detail == null ? letGo : detail.copy().append(CommonComponents.NEW_LINE).append(letGo);
    }

    /** Nothing while a drag chooses chunks: a chunk's tooltip covered the cells being dragged over. */
    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        if (this.painting >= 0) {
            return;
        }
        int cell = this.cellAt(mouseX, mouseY);
        if (cell >= 0) {
            this.cellTooltip(lines, cell);
            return;
        }
        Slot slot = this.hoveredSlot;
        if (slot != null && this.menu.isDiscard(slot) && slot.hasItem()) {
            lines.add(slot.getItem().getHoverName());
            lines.add(Component.translatable("gui.nooktech.quarry.discarded").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (slot != null && this.menu.isDiscard(slot)) {
            lines.add(Component.translatable("gui.nooktech.quarry.discard.slot"));
            lines.add(Component.translatable("gui.nooktech.quarry.discard.hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        super.tooltip(lines, mouseX, mouseY);
    }

    /**
     * A chunk on the map: where it is and how far along, and why a click does nothing (not its owner's player, or its map
     * held while it digs) - not what a click does: the chunk under the pointer is edged, its JEI page tells the drag.
     */
    private void cellTooltip(List<Component> lines, int cell) {
        BlockPos pos = this.menu.pos();
        String k = "gui.nooktech.quarry.";
        if (pos != null) {
            ChunkPos chunk = new ChunkPos((pos.getX() >> 4) + cell % SIDE - QuarryBlockEntity.RADIUS, (pos.getZ() >> 4) + cell / SIDE - QuarryBlockEntity.RADIUS);
            lines.add(Component.translatable("gui.nooktech.chunk_loader.chunk", chunk.x(), chunk.z()));
        }
        if (cell == QuarryBlockEntity.CENTRE) {
            lines.add(Component.translatable(k + "own").withStyle(ChatFormatting.GRAY));
            return;
        }
        int left = this.menu.left(cell);
        if (!this.menu.chosen(cell)) {
            lines.add(Component.translatable(k + "cell.free").withStyle(ChatFormatting.GRAY));
        } else if (this.menu.denied(cell)) {
            lines.add(Component.translatable(k + "cell.denied").withColor(TecText.colour(TecStatus.CLAIMED.tone)));
        } else if (this.menu.cleared(cell)) {
            lines.add(Component.translatable(k + "cell.cleared").withColor(TecText.colour(TecStatus.CLEARED.tone)));
        } else if (this.menu.working() && left >= 0) {
            lines.add(Component.translatable(k + "cell.digging", this.menu.layer(), number(left)).withColor(TecText.colour(TecStatus.QUARRYING.tone)));
        } else {
            lines.add(Component.translatable(k + "cell.waiting").withColor(TecText.colour(TecStatus.OVER_CAP.tone)));
        }
        if (!this.menu.mayChange()) {
            lines.add(Component.translatable("gui.nooktech.chunk_loader.not_yours", this.menu.ownerName()).withStyle(ChatFormatting.GRAY));
        } else if (this.menu.started()) {
            lines.add(Component.translatable(k + "locked").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int cell = this.cellAt(event.x(), event.y());
        if (cell < 0 || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        if (this.menu.mayChange() && !this.menu.started() && cell != QuarryBlockEntity.CENTRE) {
            this.painting = this.menu.chosen(cell) ? 0 : 1;
            this.paint(cell);
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.painting >= 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int cell = this.cellAt(event.x(), event.y());
            if (cell >= 0) {
                this.paint(cell);
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        // the left button's alone: another pressed and let go meanwhile ends no drag (the review of 2026-12-05)
        if (this.painting >= 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.painting = -1;
            return true;
        }
        return super.mouseReleased(event);
    }

    private void paint(int cell) {
        boolean dig = this.painting == 1;
        if (cell == QuarryBlockEntity.CENTRE || this.menu.chosen(cell) == dig) {
            return;
        }
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, (dig ? QuarryMenu.CHOOSE : QuarryMenu.CLEAR) + cell);
        this.menu.predict(cell, dig);
    }
}

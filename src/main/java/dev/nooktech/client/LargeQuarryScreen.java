package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.quarry.LargeQuarryBlockEntity;
import dev.nooktech.quarry.LargeQuarryMenu;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;

/**
 * The Large Quarry's screen (a prototype): the Quarry's with nothing to fit, with its map 65 x 65 chunks in 99 pixels (a chunk one or two), the land
 * under them as the Quarry's map draws it (dark where the client has not loaded it). A press on the map and a drag
 * choose the rectangle between - or let it go, when the chunk pressed was chosen - shown edged white as it is dragged;
 * a click is a rectangle of one. Chunks chosen are tinted amber, cleared steel blue, skipped for a claim red, the one it
 * digs green. How its drops are set is written under the map (its settings tab sets them), its discard filter
 * at the right over the count of chunks cleared.
 */
public class LargeQuarryScreen extends TecMachineScreen<LargeQuarryMenu> {
    private static final int SIDE = LargeQuarryBlockEntity.SIDE;
    /** The map's width and height: the 33 x 33 map's at three pixels a chunk, its 65 x 65 chunks a pixel or two each. */
    public static final int MAP = 99;
    private static final int MAP_X = 25;
    public static final int MAP_Y = 19;
    private static final int COLUMN_X = 129;
    private static final int COLUMN_W = 176 - 7 - COLUMN_X;
    /** Where how its drops are set is written: under the map. */
    private static final int DROPS_Y = 120;
    private static final int DROPS_BUTTON_W = 70;
    private static final int COUNT_Y = 86;

    private static final int TO_DIG = 0x66E0A040;
    private static final int DIGGING = 0xCC48D06C;
    private static final int CLEARED = 0x99324A66;
    private static final int DENIED = 0x99902A20;
    private static final int UNCHOSEN = 0x8C0C0D10;
    private static final int HOVER = 0xFFF2F2F2;
    private static final int DRAG_FILL = 0x33F2F2F2;

    private static final int START_H = 14;
    private static final int START_END = REDSTONE_X + 14;
    private static final int START_GAP = 2;
    private static final String CLEAR = "gui.nooktech.quarry.clear_of_machines";

    private final ChunkMapLand land = ChunkMapLand.across(SIDE, MAP);
    private @Nullable SteelButton start;
    private @Nullable SteelButton allOn;
    private @Nullable SteelButton allOff;
    private @Nullable SteelButton clear;
    private @Nullable SteelButton drops;
    private @Nullable SteelButton seal;
    /** Whether the seal button's tooltip was last set for a player in creative mode; null before it was set. */
    private @Nullable Boolean sealTipCreative;
    private @Nullable Component startTip;
    /** The chunk a drag began on, -1 for none; the chunk it is over now; whether it chooses (or lets go). */
    private int anchor = -1;
    private int over = -1;
    private boolean dig;

    public LargeQuarryScreen(LargeQuarryMenu menu, Inventory inventory, Component title) {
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
                        this.menu.started() ? LargeQuarryMenu.STOP : LargeQuarryMenu.START)));
        this.allOn = this.setting(MapButtons.allOn(this.press(LargeQuarryMenu.ALL_ON)), MapButtons.ON);
        this.allOff = this.setting(MapButtons.allOff(this.press(LargeQuarryMenu.ALL_OFF)), MapButtons.OFF);
        this.clear = this.setting(MapButtons.withoutMachines(CLEAR, this.press(LargeQuarryMenu.CLEAR_OF_MACHINES)), CLEAR);
        // how its drops are worked out: a button naming the way, plain, Silk Touch, Fortune V in turn
        SteelButton drops = this.addRenderableWidget(new FittedButton(0, 0, DROPS_BUTTON_W, 14, this.menu.drops().label(),
                this.press(LargeQuarryMenu.NEXT_DROPS)) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
                this.setMessage(LargeQuarryScreen.this.menu.drops().label());
                super.extractContents(g, mouseX, mouseY, a);
            }
        });
        this.drops = this.screenTabs().addSetting(drops, () -> Component.translatable("gui.nooktech.large_quarry.drops"));
        // what it stops a cave's mouth and the liquid outside with: the stone it digs, or Fine Glass (in creative mode only)
        SteelButton seal = this.addRenderableWidget(new FittedButton(0, 0, DROPS_BUTTON_W, 14, this.sealLabel(),
                this.press(LargeQuarryMenu.NEXT_SEAL)) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
                this.setMessage(LargeQuarryScreen.this.sealLabel());
                super.extractContents(g, mouseX, mouseY, a);
            }
        });
        this.sealTipCreative = null;
        this.seal = this.screenTabs().addSetting(seal, () -> Component.translatable("gui.nooktech.large_quarry.seal"));
        this.updateStart();
    }

    /** The block it seals with as the server has it: its dimension's stone, or Fine Glass. */
    private Component sealLabel() {
        return this.menu.sealBlock().getName();
    }

    private SteelButton setting(SteelButton button, String key) {
        return this.screenTabs().addSetting(this.addRenderableWidget(button), () -> Component.translatable(key));
    }

    private Runnable press(int id) {
        return () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
    }

    private int startWidth() {
        return Math.max(this.font.width(Component.translatable("gui.nooktech.quarry.start")),
                this.font.width(Component.translatable("gui.nooktech.quarry.stop"))) + 10;
    }

    private Component startLabel() {
        return Component.translatable(this.menu.started() ? "gui.nooktech.quarry.stop" : "gui.nooktech.quarry.start");
    }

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
        if (this.allOn != null && this.allOff != null && this.clear != null) {
            boolean may = this.menu.mayChange() && !this.menu.started();
            this.allOn.active = may;
            this.allOff.active = may;
            this.clear.active = may;
        }
        if (this.drops != null) {
            this.drops.active = this.menu.mayChange(); // its owner's, digging or not
        }
        if (this.seal != null) {
            // its owner's, in creative mode only; a survival player is told why it does not press
            boolean creative = this.minecraft.player != null && this.minecraft.player.isCreative();
            this.seal.active = this.menu.mayChange() && creative;
            if (this.sealTipCreative == null || this.sealTipCreative != creative) {
                this.sealTipCreative = creative;
                Component hint = Component.translatable("gui.nooktech.large_quarry.seal.hint");
                this.seal.setTooltip(this.wrappedTip(creative ? hint
                        : Component.translatable("gui.nooktech.large_quarry.seal.creative_only").append("\n").append(hint)));
            }
        }
    }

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

    /** The chunk of the map under ({@code x}, {@code y}), or -1 off it; {@code clamp}ed to its edge for a drag. */
    private int cellAt(double x, double y, boolean clamp) {
        int mx = (int) Math.floor(x) - this.leftPos - MAP_X;
        int my = (int) Math.floor(y) - this.topPos - MAP_Y;
        if (clamp) {
            mx = Math.max(0, Math.min(MAP - 1, mx));
            my = Math.max(0, Math.min(MAP - 1, my));
        }
        return mx < 0 || my < 0 || mx >= MAP || my >= MAP ? -1 : my * SIDE / MAP * SIDE + mx * SIDE / MAP;
    }

    private boolean mayPick() {
        return this.menu.mayChange() && !this.menu.started();
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        super.extractBay(g, x, y);
        int left = x + MAP_X;
        int top = y + MAP_Y;
        this.land.draw(g, left, top);
        int working = this.menu.workingCell();
        // a row's run of one colour a fill, all of them one thing to the game: 4,225 chunks
        Fills tints = new Fills();
        for (int row = 0; row < SIDE; row++) {
            int start = 0;
            int runColour = this.colourOf(row * SIDE, working);
            for (int column = 1; column <= SIDE; column++) {
                int colour = column < SIDE ? this.colourOf(row * SIDE + column, working) : 0;
                if (column == SIDE || colour != runColour) {
                    tints.fill(left + edge(start), top + edge(row), left + edge(column), top + edge(row + 1), runColour);
                    start = column;
                    runColour = colour;
                }
            }
        }
        tints.draw(g);
        int ox = LargeQuarryBlockEntity.CENTRE % SIDE;
        int oy = LargeQuarryBlockEntity.CENTRE / SIDE;
        g.fill(left + edge(ox) - 1, top + edge(oy) - 1, left + edge(ox + 1) + 1, top + edge(oy + 1) + 1, ChunkMapLand.FRAME);
        g.fill(left + edge(ox), top + edge(oy), left + edge(ox + 1), top + edge(oy + 1), MachineStyle.TITLE);
        if (this.anchor >= 0 && this.over >= 0) {
            int x0 = Math.min(this.anchor % SIDE, this.over % SIDE);
            int z0 = Math.min(this.anchor / SIDE, this.over / SIDE);
            int x1 = Math.max(this.anchor % SIDE, this.over % SIDE) + 1;
            int z1 = Math.max(this.anchor / SIDE, this.over / SIDE) + 1;
            g.fill(left + edge(x0), top + edge(z0), left + edge(x1), top + edge(z1), DRAG_FILL);
            g.outline(left + edge(x0), top + edge(z0), edge(x1) - edge(x0), edge(z1) - edge(z0), HOVER);
        }
    }

    /**
     * Where column or row {@code i} of the map begins, in pixels from its edge ({@code SIDE} for its far edge): rounded up,
     * so the pixels from it to the next are those {@link #cellAt} reads as {@code i}.
     */
    private static int edge(int i) {
        return (i * MAP + SIDE - 1) / SIDE;
    }

    /** The tint over chunk {@code cell}: the chunk it works on shown so, a cleared one too while it goes over them again. */
    private int colourOf(int cell, int working) {
        return !this.menu.chosen(cell) ? UNCHOSEN : this.menu.denied(cell) ? DENIED : cell == working ? DIGGING
                : this.menu.cleared(cell) ? CLEARED : TO_DIG;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        for (Slot slot : this.menu.slots) {
            if (this.menu.isDiscard(slot)) {
                MachineStyle.denySlot(g, this.leftPos + slot.x - 1, this.topPos + slot.y - 1);
            }
        }
        int cell = this.cellAt(mouseX, mouseY, false);
        if (cell >= 0 && this.anchor < 0 && this.mayPick()) {
            int x0 = edge(cell % SIDE);
            int z0 = edge(cell / SIDE);
            g.outline(this.leftPos + MAP_X + x0 - 1, this.topPos + MAP_Y + z0 - 1, edge(cell % SIDE + 1) - x0 + 2, edge(cell / SIDE + 1) - z0 + 2, HOVER);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        super.extractLabels(g, xm, ym);
        MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.large_quarry.drops_now", this.menu.drops().label()), MAP_X, DROPS_Y, MAP,
                MachineStyle.DIM, false);
        MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.quarry.discard"), COLUMN_X, 18, COLUMN_W, MachineStyle.DIM, false);
        MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.large_quarry.chunks"), COLUMN_X, COUNT_Y, COLUMN_W, MachineStyle.DIM, false);
        // cleared over chosen, on two lines: "1,088 / 1,088" is wider than the column
        MachineStyle.fitText(g, this.font, number(this.menu.clearedCount()), COLUMN_X, COUNT_Y + 10, COLUMN_W, MachineStyle.TITLE, false);
        MachineStyle.fitText(g, this.font, Component.literal("/ ").append(number(this.menu.chosenCount())), COLUMN_X, COUNT_Y + 20, COLUMN_W,
                MachineStyle.DIM, false);
    }

    @Override
    protected ItemStack hint(Slot slot) {
        return ItemStack.EMPTY;
    }

    /** Digging, how fast beside its power, as the Quarry's; going over its cleared chunks again, which round. */
    @Override
    protected Component statusLine() {
        if (this.menu.status() == TecStatus.QUARRYING && this.menu.sweep() > 0) {
            return Component.translatable("gui.nooktech.large_quarry.sweeping", number(this.menu.sweep()));
        }
        if (this.menu.status() == TecStatus.QUARRYING) {
            return Component.translatable("gui.nooktech.quarry.status", number(this.menu.energyRate()), number(this.menu.extra()));
        }
        return super.statusLine();
    }

    @Override
    protected @Nullable Component statusDetail() {
        Component detail = super.statusDetail();
        Component holds = dev.nooktech.quarry.QuarryBlockEntity.stillHolds(this.menu.status(), this.menu.heldItems());
        if (holds != null) {
            detail = detail == null ? holds : detail.copy().append(CommonComponents.NEW_LINE).append(holds);
        }
        Component letGo = dev.nooktech.quarry.QuarryBlockEntity.letGoLine(this.menu.letGo(), this.menu.status(), this.menu.goOnAt());
        if (letGo == null) {
            return detail;
        }
        return detail == null ? letGo : detail.copy().append(CommonComponents.NEW_LINE).append(letGo);
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        if (this.anchor >= 0) {
            return;
        }
        int cell = this.cellAt(mouseX, mouseY, false);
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

    private void cellTooltip(List<Component> lines, int cell) {
        BlockPos pos = this.menu.pos();
        String k = "gui.nooktech.quarry.";
        if (pos != null) {
            ChunkPos chunk = new ChunkPos((pos.getX() >> 4) + cell % SIDE - LargeQuarryBlockEntity.RADIUS,
                    (pos.getZ() >> 4) + cell / SIDE - LargeQuarryBlockEntity.RADIUS);
            lines.add(Component.translatable("gui.nooktech.chunk_loader.chunk", chunk.x(), chunk.z()));
        }
        if (cell == LargeQuarryBlockEntity.CENTRE) {
            lines.add(Component.translatable(k + "own").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!this.menu.chosen(cell)) {
            lines.add(Component.translatable(k + "cell.free").withStyle(ChatFormatting.GRAY));
        } else if (this.menu.denied(cell)) {
            lines.add(Component.translatable(k + "cell.denied").withColor(TecText.colour(TecStatus.CLAIMED.tone)));
        } else if (this.menu.cleared(cell)) {
            lines.add(Component.translatable(k + "cell.cleared").withColor(TecText.colour(TecStatus.CLEARED.tone)));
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
        int cell = this.cellAt(event.x(), event.y(), false);
        if (cell < 0 || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        if (this.mayPick()) {
            this.anchor = cell;
            this.over = cell;
            this.dig = cell == LargeQuarryBlockEntity.CENTRE || !this.menu.chosen(cell);
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.anchor >= 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.over = this.cellAt(event.x(), event.y(), true);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        // the left button's alone: another pressed and let go meanwhile ends no drag (the review of 2026-12-05)
        if (this.anchor >= 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int to = this.over >= 0 ? this.over : this.anchor;
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, LargeQuarryMenu.rect(this.anchor, to, this.dig));
            this.menu.predict(this.anchor, to, this.dig);
            this.anchor = -1;
            this.over = -1;
            return true;
        }
        return super.mouseReleased(event);
    }
}

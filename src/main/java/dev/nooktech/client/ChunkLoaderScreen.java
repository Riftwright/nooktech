package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.chunk.ChunkLoaderBlockEntity;
import dev.nooktech.chunk.ChunkLoaderMenu;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.ChunkPos;

/**
 * The Chunk Loader's screen: its power down the left as every machine's, and its chunk map - the eleven by eleven
 * chunks round it, drawn from above as a map draws the land (the client's own copy of the world, so a chunk it has not
 * loaded is shown hatched) - with each chunk kept lit green, each chosen but not kept now edged amber, the rest dimmed;
 * its own in the middle, marked, always chosen. A click chooses a chunk or lets one go, and a drag carries that on over
 * the chunks passed; only its owner may (anyone else sees whose it is). At the right its figures: chunks kept of those
 * chosen, the power they draw, its owner's chunks of the server's allowance, and its owner.
 */
public class ChunkLoaderScreen extends TecMachineScreen<ChunkLoaderMenu> {
    private static final int CELL = 7;
    private static final int SIDE = ChunkLoaderBlockEntity.SIDE;
    private static final int MAP = CELL * SIDE;
    /** The map's top-left corner, inside its frame: right of the power gauge. */
    private static final int MAP_X = 28;
    private static final int MAP_Y = 20;
    /** The figures' column, right of the map. */
    private static final int INFO_X = MAP_X + MAP + 6;
    private static final int INFO_W = TecLayout.WIDTH - 7 - INFO_X;
    private static final int ROW_Y = 20;
    private static final int ROW_H = 18;

    private static final int FRAME = ChunkMapLand.FRAME;
    private static final int KEPT_FILL = 0x3348D06C;
    private static final int KEPT_EDGE = 0xFF6FE08A;
    private static final int WAITING_FILL = 0x33E0A040;
    private static final int WAITING_EDGE = 0xFFE8A84A;
    /** A chunk not chosen: only dimmed, so the land it could keep shows plainly. */
    private static final int UNCHOSEN = 0x500C0D10;
    private static final int GRID = 0x40000000;
    private static final int HOVER = 0xFFF2F2F2;

    /** The land under the map: read from the client's world now and then. */
    private final ChunkMapLand land = new ChunkMapLand(SIDE, CELL);
    /** While a drag paints: whether it chooses (1) or lets go (0) the chunks it passes; -1 for none. */
    private int painting = -1;

    public ChunkLoaderScreen(ChunkLoaderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /**
     * Its map's choices at once, in the Settings tab under its redstone mode, each named beside it (the user, 2026-11-14:
     * 「調整タブに入れちゃえばよかったな」, the top bar left to its title): every chunk of its map, none, and only those
     * that hold a player's machine (ChunkLoaderBlockEntity#chooseMachines).
     */
    private static final String MACHINES = "gui.nooktech.chunk_loader.machines";
    private @Nullable SteelButton allOn;
    private @Nullable SteelButton allOff;
    private @Nullable SteelButton machines;
    /** What their hints say now: its owner's name where this player is not its owner, else none. */
    private @Nullable Component allTip;
    /** Whether their hints have been set since the screen was laid out. */
    private boolean tipsSet;

    @Override
    protected void init() {
        super.init();
        if (this.minecraft.level != null && this.menu.pos() != null) {
            this.land.read(this.minecraft.level, this.menu.pos());
        }
        this.allOn = this.setting(MapButtons.allOn(this.press(ChunkLoaderMenu.ALL_ON)), MapButtons.ON);
        this.allOff = this.setting(MapButtons.allOff(this.press(ChunkLoaderMenu.ALL_OFF)), MapButtons.OFF);
        this.machines = this.setting(MapButtons.withMachines(MACHINES, this.press(ChunkLoaderMenu.MACHINES)), MACHINES);
        this.allTip = null;
        this.tipsSet = false;
        this.updateButtons();
    }

    /** {@code button} in the Settings tab, named {@code key} beside it. */
    private SteelButton setting(SteelButton button, String key) {
        return this.screenTabs().addSetting(this.addRenderableWidget(button), () -> Component.translatable(key));
    }

    private Runnable press(int id) {
        return () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
    }

    /**
     * Its owner's only, as its map is; anyone else told whose it is. To its owner "all" and "none" say nothing on hover -
     * their names stand beside them - and the machines' button only what counts as a machine.
     */
    private void updateButtons() {
        if (this.allOn == null || this.allOff == null || this.machines == null) {
            return;
        }
        this.allOn.active = this.menu.mayChange();
        this.allOff.active = this.menu.mayChange();
        this.machines.active = this.menu.mayChange();
        Component theirs = this.menu.mayChange() ? null : Component.translatable("gui.nooktech.chunk_loader.not_yours", this.menu.ownerName());
        if (!java.util.Objects.equals(theirs, this.allTip) || !this.tipsSet) {
            this.tipsSet = true;
            this.allTip = theirs;
            this.allOn.setTooltip(theirs != null ? this.wrappedTip(theirs) : null);
            this.allOff.setTooltip(theirs != null ? this.wrappedTip(theirs) : null);
            this.machines.setTooltip(theirs != null ? this.wrappedTip(theirs) : null);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updateButtons();
        if (this.minecraft.level != null && this.menu.pos() != null) {
            this.land.tick(this.minecraft.level, this.menu.pos());
        }
    }

    /** The cell under the pointer at screen ({@code x}, {@code y}); -1 off the map. */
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
        for (int cell = 0; cell < ChunkLoaderBlockEntity.CELLS; cell++) {
            int cx = left + cell % SIDE * CELL;
            int cy = top + cell / SIDE * CELL;
            if (this.menu.kept(cell)) {
                g.fill(cx, cy, cx + CELL, cy + CELL, KEPT_FILL);
                g.outline(cx, cy, CELL, CELL, KEPT_EDGE);
            } else {
                g.fill(cx, cy, cx + CELL, cy + CELL, this.menu.chosen(cell) ? WAITING_FILL : UNCHOSEN);
                g.outline(cx, cy, CELL, CELL, this.menu.chosen(cell) ? WAITING_EDGE : GRID);
            }
        }
        // its own chunk: where it stands, marked as a brass stud
        int ox = left + ChunkLoaderBlockEntity.CENTRE % SIDE * CELL + CELL / 2;
        int oy = top + ChunkLoaderBlockEntity.CENTRE / SIDE * CELL + CELL / 2;
        g.fill(ox - 1, oy - 1, ox + 2, oy + 2, FRAME);
        g.fill(ox, oy, ox + 1, oy + 1, MachineStyle.TITLE);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int cell = this.cellAt(mouseX, mouseY);
        if (cell >= 0 && this.menu.mayChange() && cell != ChunkLoaderBlockEntity.CENTRE) {
            g.outline(this.leftPos + MAP_X + cell % SIDE * CELL, this.topPos + MAP_Y + cell / SIDE * CELL, CELL, CELL, HOVER);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        super.extractLabels(g, xm, ym);
        String owner = this.menu.ownerName();
        Component[][] rows = {
            {Component.translatable("gui.nooktech.chunk_loader.kept"),
                Component.translatable("gui.nooktech.chunk_loader.of", this.menu.keptCount(), this.menu.chosenCount())},
            {Component.translatable("gui.nooktech.chunk_loader.power"),
                Component.translatable("gui.nooktech.chunk_loader.rate", number(this.menu.energyRate()))},
            {Component.translatable("gui.nooktech.chunk_loader.allowance"),
                Component.translatable("gui.nooktech.chunk_loader.of", this.menu.ownerKept(), this.menu.allowance())},
            {Component.translatable("gui.nooktech.chunk_loader.owner"),
                owner.isEmpty() ? Component.translatable("gui.nooktech.chunk_loader.nobody") : Component.literal(owner)},
        };
        for (int i = 0; i < rows.length; i++) {
            int ry = ROW_Y + i * ROW_H;
            MachineStyle.fitText(g, this.font, rows[i][0], INFO_X, ry, INFO_W, MachineStyle.DIM, false);
            // drawn text takes a colour with its alpha (one of none is not drawn at all): MachineStyle's, not TecText's
            int colour = i == 0 && this.menu.keptCount() < this.menu.chosenCount() ? MachineStyle.toneColour(TecStatus.OVER_CAP.tone)
                    : MachineStyle.TEXT;
            MachineStyle.fitText(g, this.font, rows[i][1], INFO_X, ry + 9, INFO_W, colour, false);
        }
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
        if (this.isHovering(INFO_X, ROW_Y, INFO_W, ROW_H * 4, mouseX, mouseY)) {
            int row = (mouseY - this.topPos - ROW_Y) / ROW_H;
            String k = "gui.nooktech.chunk_loader.";
            switch (row) {
                case 1 -> lines.add(Component.translatable(k + "power.tooltip", number(ChunkLoaderBlockEntity.cost(1))));
                case 2 -> lines.add(Component.translatable(k + "allowance.tooltip", this.menu.allowance()));
                default -> {}
            }
            return;
        }
        super.tooltip(lines, mouseX, mouseY);
    }

    /**
     * A chunk on the map: where it is and whether it is kept (and to anyone but its owner, whose it is) - not what a click
     * does: the chunk under the pointer is edged, and its JEI page tells the drag (the user, 2026-11-25).
     */
    private void cellTooltip(List<Component> lines, int cell) {
        BlockPos pos = this.menu.pos();
        String k = "gui.nooktech.chunk_loader.";
        if (pos != null) {
            ChunkPos chunk = ChunkLoaderBlockEntity.chunkOf(pos, cell);
            lines.add(Component.translatable(k + "chunk", chunk.x(), chunk.z()));
        }
        boolean own = cell == ChunkLoaderBlockEntity.CENTRE;
        if (own) {
            lines.add(Component.translatable(k + "own").withStyle(ChatFormatting.GRAY));
        }
        if (this.menu.kept(cell)) {
            lines.add(Component.translatable(k + "cell.kept").withColor(TecText.colour(TecStatus.KEEPING.tone)));
        } else if (this.menu.chosen(cell)) {
            lines.add(Component.translatable(k + "cell.waiting").withColor(TecText.colour(TecStatus.OVER_CAP.tone)));
        } else {
            lines.add(Component.translatable(k + "cell.free").withStyle(ChatFormatting.GRAY));
        }
        if (own) {
            return;
        }
        if (!this.menu.mayChange()) {
            lines.add(Component.translatable(k + "not_yours", this.menu.ownerName()).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int cell = this.cellAt(event.x(), event.y());
        if (cell < 0 || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        boolean chosen = this.menu.chosen(cell);
        if (this.menu.mayChange() && cell != ChunkLoaderBlockEntity.CENTRE) {
            this.painting = chosen ? 0 : 1;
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

    /** Chooses cell {@code cell} or lets it go, as the drag under way does, if it is not so already. */
    private void paint(int cell) {
        boolean keep = this.painting == 1;
        if (cell == ChunkLoaderBlockEntity.CENTRE || this.menu.chosen(cell) == keep) {
            return;
        }
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, (keep ? ChunkLoaderMenu.CHOOSE : ChunkLoaderMenu.CLEAR) + cell);
        this.menu.predict(cell, keep);
    }
}

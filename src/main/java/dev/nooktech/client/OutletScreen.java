package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.hopper.LongHopperOutletBlock;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.hopper.OutletMenu;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Long Hopper outlet's screen: its priority, between two buttons, and its redstone mode; its status line says where
 * what reaches it goes (what it fills, by name) or what keeps items from it, with what to do about it on hover.
 */
public class OutletScreen extends TecScreen<OutletMenu> implements TabbedScreen {
    private static final int WIDTH = OutletMenu.WIDTH;
    private static final int BAY_BOTTOM = 50;
    private static final int STATUS_Y = 53;
    private static final int HEIGHT = 71;
    private static final int ROW_Y = 26;
    private SteelButton lower;
    private SteelButton higher;

    public OutletScreen(OutletMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT, BAY_BOTTOM, STATUS_Y, -1);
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
    protected void init() {
        super.init();
        this.lower = this.addRenderableWidget(new SteelButton(this.leftPos + 92, this.topPos + ROW_Y, 18, 16, Component.literal("-"),
                () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, OutletMenu.BUTTON_LOWER)));
        this.higher = this.addRenderableWidget(new SteelButton(this.leftPos + 142, this.topPos + ROW_Y, 18, 16, Component.literal("+"),
                () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, OutletMenu.BUTTON_HIGHER)));
        this.dimEnds();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.dimEnds();
    }

    /** Each button dimmed at its end of the priorities, where a press changes nothing. */
    private void dimEnds() {
        int priority = this.menu.priority();
        this.lower.active = priority > -LongHopperOutletBlockEntity.MOST_PRIORITY;
        this.higher.active = priority < LongHopperOutletBlockEntity.MOST_PRIORITY;
    }

    @Override
    protected RedstoneMode redstoneMode() {
        return this.menu.redstoneMode();
    }

    @Override
    protected int redstoneButton() {
        return OutletMenu.BUTTON_REDSTONE;
    }

    @Override
    protected Component statusLine() {
        return this.menu.status().line(this.target());
    }

    /** The name of what it fills, from the blocks and carts the client has. */
    private Component target() {
        BlockState outlet = this.minecraft.level.getBlockState(this.menu.pos());
        if (!outlet.hasProperty(LongHopperOutletBlock.FACING)) {
            return Component.empty();
        }
        return LongHopperOutletBlockEntity.fillsName(this.minecraft.level, this.menu.pos(), outlet.getValue(LongHopperOutletBlock.FACING));
    }

    @Override
    protected MachineStatus.Tone tone() {
        return this.menu.status().tone;
    }

    @Override
    protected @Nullable Component statusDetail() {
        String key = this.menu.status().detailKey();
        return key == null ? null : Component.translatable(key);
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        MachineStyle.well(g, x + 112, y + ROW_Y, 28, 16);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        super.extractLabels(g, xm, ym);
        g.text(this.font, Component.translatable("gui.nooktech.outlet.priority"), 14, ROW_Y + 4, MachineStyle.TEXT, false);
        int priority = this.menu.priority();
        String shown = priority > 0 ? "+" + priority : String.valueOf(priority);
        g.text(this.font, Component.literal(shown), 126 - this.font.width(shown) / 2, ROW_Y + 4, MachineStyle.TITLE, false);
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        // over its label alone, not the buttons beside it: a three-line note opened over every - and + clicked (r21 review, L-gui14-1)
        int label = this.font.width(Component.translatable("gui.nooktech.outlet.priority"));
        if (this.isHovering(14, ROW_Y, label, 16, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.nooktech.outlet.priority.tooltip", LongHopperOutletBlockEntity.MOST_PRIORITY));
        }
    }
}

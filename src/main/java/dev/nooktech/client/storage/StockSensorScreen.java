package dev.nooktech.client.storage;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.client.TecScreen;
import dev.nooktech.machine.TecText;
import dev.nooktech.storage.StockSensorBlockEntity;
import dev.nooktech.storage.StockSensorMenu;
import dev.nooktech.storage.StoragePayloads;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * A Stock Sensor's screen, in the add-on's machine look: its item in a filter slot (a comparator faded in it while it
 * has none), the item's name and how many its network holds; the signal it gives, as a number and fifteen segments; its
 * count, typed, and its mode, a button; under them what counts as its item (StockMatch), a button cycling wear ignored,
 * exact and the item alone; the status line saying how it stands, with what to do about it on hover; the inventory to
 * pick the item from.
 */
public class StockSensorScreen extends TecScreen<StockSensorMenu> {
    private static final int WIDTH = 176;
    private static final int BAY_BOTTOM = 87;
    private static final int STATUS_Y = 90;
    private static final int HEIGHT = StockSensorMenu.INVENTORY_Y + 82;
    private static final int TEXT_X = 34;
    private static final int SIGNAL_X = 124;
    private static final int SIGNAL_Y = 24;
    private static final int ROW_Y = 50;
    private static final int COUNT_X = 52;
    private static final int COUNT_W = 50;
    private static final int MODE_X = 108;
    private static final int MODE_W = 61;
    private static final int MATCH_Y = ROW_Y + 17;
    private static final int MATCH_X = COUNT_X;
    private static final int MATCH_W = WIDTH - 7 - MATCH_X;
    private static final int LIT = 0xFFE0352B;
    private static final int UNLIT = 0xFF3A1D1B;

    private @Nullable EditBox count;
    private @Nullable SteelButton mode;
    private @Nullable SteelButton match;
    /** Set while the box is filled from the sensor's figure, so filling it sends nothing back. */
    private boolean filling;

    public StockSensorScreen(StockSensorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT, BAY_BOTTOM, STATUS_Y, StockSensorMenu.INVENTORY_Y);
    }

    /** Where the screen stands, for JEI's drag onto a ghost slot. */
    public int left() {
        return this.leftPos;
    }

    public int top() {
        return this.topPos;
    }

    @Override
    protected void init() {
        super.init();
        EditBox box = new EditBox(this.font, this.leftPos + COUNT_X + 4, this.topPos + ROW_Y + 3, COUNT_W - 6, 10,
                Component.translatable("gui.nooktech.stock_sensor.count"));
        box.setBordered(false);
        box.setMaxLength(String.valueOf(StockSensorBlockEntity.MOST).length());
        box.setTextColor(MachineStyle.TEXT);
        box.setTextShadow(false);
        // digits only: anything else typed or pasted is taken out again at once
        box.setResponder(text -> {
            String digits = text.replaceAll("[^0-9]", "");
            if (!digits.equals(text)) {
                box.setValue(digits);
                return;
            }
            this.typed(text);
        });
        this.count = this.addRenderableWidget(box);
        this.fill();
        this.mode = this.addRenderableWidget(new SteelButton(this.leftPos + MODE_X, this.topPos + ROW_Y, MODE_W, 14, this.modeName(),
                () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, StockSensorMenu.BUTTON_MODE)));
        this.match = this.addRenderableWidget(new SteelButton(this.leftPos + MATCH_X, this.topPos + MATCH_Y, MATCH_W, 14, this.menu.match().label(),
                () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, StockSensorMenu.BUTTON_MATCH)));
    }

    private Component modeName() {
        return Component.translatable(this.menu.mode() == StockSensorBlockEntity.Mode.BELOW ? "gui.nooktech.stock_sensor.mode.below"
                : "gui.nooktech.stock_sensor.mode.proportion");
    }

    /** The box shows the sensor's count while the player is not typing in it. */
    private void fill() {
        if (this.count == null || this.count.isFocused()) {
            return;
        }
        String shown = String.valueOf(this.menu.count());
        if (this.menu.count() > 0 && !shown.equals(this.count.getValue())) {
            this.filling = true;
            this.count.setValue(shown);
            this.filling = false;
        }
    }

    /** A count typed: sent at once, the sensor making it sound (1 to a million); an empty box sends nothing. */
    private void typed(String text) {
        if (this.filling || text.isEmpty()) {
            return;
        }
        int value;
        try {
            value = Integer.parseInt(text);
        } catch (NumberFormatException e) {
            value = StockSensorBlockEntity.MOST;
        }
        ClientPacketDistributor.sendToServer(new StoragePayloads.SensorCount(this.menu.containerId, value));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.fill();
        if (this.mode != null) {
            this.mode.setMessage(this.modeName());
        }
        if (this.match != null) {
            this.match.setMessage(this.menu.match().label());
        }
    }

    @Override
    protected Component statusLine() {
        return StockSensorBlockEntity.line(this.menu.state(), this.menu.filter(), this.menu.held(), this.menu.count());
    }

    @Override
    protected MachineStatus.Tone tone() {
        return this.menu.state().tone();
    }

    @Override
    protected @Nullable Component statusDetail() {
        return switch (this.menu.state()) {
            case NOT_JOINED -> Component.translatable("gui.nooktech.stock_sensor.status.not_joined.detail");
            case NO_FILTER -> Component.translatable("gui.nooktech.stock_sensor.status.no_filter.detail");
            case PART_AWAY -> Component.translatable("gui.nooktech.stock_sensor.status.part_away.detail");
            default -> Component.translatable("gui.nooktech.stock_sensor.status.counted.detail", this.menu.containers());
        };
    }

    /**
     * No faded item in its filter slot: a faded item says what goes in a slot, and a comparator does not go in this one,
     * anything counted does - an empty filter slot as Nookworks' Sorter's (r21 review, L-gui14-3); its hover says so.
     */
    @Override
    protected ItemStack hint(Slot slot) {
        return ItemStack.EMPTY;
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        // its item's slot a filter's, as Nookworks' Sorter draws its own
        MachineStyle.filterSlot(g, x + StockSensorMenu.FILTER_X - 1, y + StockSensorMenu.FILTER_Y - 1);
        MachineStyle.well(g, x + COUNT_X, y + ROW_Y, COUNT_W, 14);
        int signal = this.menu.signal();
        for (int i = 0; i < 15; i++) {
            int sx = x + SIGNAL_X + i * 3;
            g.fill(sx, y + SIGNAL_Y + 12, sx + 2, y + SIGNAL_Y + 18, i < signal ? LIT : UNLIT);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        super.extractLabels(g);
        ItemStack item = this.menu.filter();
        Component name = item.isEmpty() ? Component.translatable("gui.nooktech.stock_sensor.no_item") : item.getHoverName();
        MachineStyle.fitText(g, this.font, name, TEXT_X, StockSensorMenu.FILTER_Y, SIGNAL_X - 6 - TEXT_X, item.isEmpty() ? MachineStyle.DIM
                : MachineStyle.TEXT, false);
        if (!item.isEmpty()) {
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.stock_sensor.held", TecText.number(this.menu.held())), TEXT_X,
                    StockSensorMenu.FILTER_Y + 10, SIGNAL_X - 6 - TEXT_X, MachineStyle.DIM, false);
        }
        MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.stock_sensor.signal", this.menu.signal()), SIGNAL_X, SIGNAL_Y,
                WIDTH - 7 - SIGNAL_X, this.menu.signal() > 0 ? MachineStyle.TITLE : MachineStyle.DIM, false);
        MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.stock_sensor.count"), 8, ROW_Y + 3, COUNT_X - 10, MachineStyle.DIM,
                false);
        MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.stock.match"), 8, MATCH_Y + 3, MATCH_X - 10, MachineStyle.DIM, false);
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        if (this.getRawHoveredSlot() != null && this.getRawHoveredSlot().index == 0 && !this.getRawHoveredSlot().hasItem()) {
            lines.add(Component.translatable("gui.nooktech.stock_sensor.item"));
            lines.add(Component.translatable("gui.nooktech.stock_sensor.item.tooltip").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (this.isHovering(MODE_X, ROW_Y, MODE_W, 14, mouseX, mouseY)) {
            lines.add(this.modeName());
            lines.add(Component.translatable(this.menu.mode() == StockSensorBlockEntity.Mode.BELOW ? "gui.nooktech.stock_sensor.mode.below.tooltip"
                    : "gui.nooktech.stock_sensor.mode.proportion.tooltip").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (this.isHovering(8, MATCH_Y, MATCH_X + MATCH_W - 8, 14, mouseX, mouseY)) {
            lines.add(this.menu.match().label());
            lines.add(this.menu.match().description().copy().withStyle(ChatFormatting.GRAY)); // a button: no "click to change"
        }
    }

    /** The wheel over the count moves it one, as over the Coordinate Transporter's numbers. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.count != null && scrollY != 0 && this.isHovering(COUNT_X, ROW_Y, COUNT_W, 14, mouseX, mouseY)) {
            int now = this.count.getValue().isEmpty() ? this.menu.count() : Integer.parseInt(this.count.getValue());
            this.count.setValue(String.valueOf(Math.max(1, Math.min(StockSensorBlockEntity.MOST, now + (scrollY > 0 ? 1 : -1)))));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Typing goes into the count: the inventory key does nothing while it has the cursor; Enter lets go of it. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.count != null && this.count.isFocused() && !event.isEscape()) {
            if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
                this.count.setFocused(false);
                this.setFocused(null);
                return true;
            }
            return this.count.keyPressed(event) || this.count.canConsumeInput() || super.keyPressed(event);
        }
        return super.keyPressed(event);
    }
}

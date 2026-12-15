package dev.nooktech.client;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.power.PowerMeterBlockEntity;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Power Meter's screen: its three readings across the bay on dark glass readouts, as Nookworks' screens show a figure -
 * FE a tick now, and on average over the last second and the last ten, each its label over the reading over its unit,
 * the reading lit green while power passes (the readouts have no lamp: a reading of seven figures runs their width) - and
 * under them the button that sets the scale a comparator reads it on, a comparator drawn small at its left so the button
 * says what it is for in fewer words. The machine sends its readings as its screen's figures: now as its rate, the second
 * as its extra figure, the ten seconds as its progress, the scale as its level (PowerMeterBlockEntity).
 */
public class PowerMeterScreen extends TecMachineScreen<TecMachineMenu> {
    private static final int COLUMNS = 3;
    private static final int DISPLAY_X = 10;
    private static final int DISPLAY_Y = 20;
    private static final int DISPLAY_W = 50;
    private static final int DISPLAY_GAP = 3;
    private static final int DISPLAY_H = 33;
    /** A readout's lines, down from its top: ten pixels apart, so no two touch. */
    private static final int LABEL_DY = 3;
    private static final int VALUE_DY = 13;
    private static final int UNIT_DY = 23;
    private static final int BUTTON_X = 10;
    private static final int BUTTON_Y = 57;
    private static final int BUTTON_W = DISPLAY_W * COLUMNS + DISPLAY_GAP * (COLUMNS - 1);
    private static final int BUTTON_H = 14;
    /** The comparator on the button: three quarters of an item's size, a pixel clear of its top and foot; its text after it. */
    private static final float ICON_SCALE = 0.75F;
    private static final int ICON_DX = 2;
    private static final int TEXT_DX = 16;
    private static final int EDGE = 0xFF121418;
    private static final int FACE_LIT = 0xFF4A5059;
    private static final int FACE_DARK = 0xFF2B2F35;
    private static final int GLASS = 0xFF0C0E11;
    private static final String[] LABELS = {"now", "second", "ten"};

    public PowerMeterScreen(TecMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    private int reading(int column) {
        return switch (column) {
            case 0 -> this.menu.energyRate();
            case 1 -> this.menu.extra();
            default -> this.menu.progress();
        };
    }

    private int fullScale() {
        int[] scales = PowerMeterBlockEntity.SCALES;
        return scales[Math.floorMod(this.menu.level(), scales.length)];
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        super.extractBay(g, x, y);
        for (int i = 0; i < COLUMNS; i++) {
            readout(g, x + DISPLAY_X + i * (DISPLAY_W + DISPLAY_GAP), y + DISPLAY_Y, DISPLAY_W, DISPLAY_H);
        }
    }

    /** A readout: the status display's glass and frame (MachineStyle#display), without its lamp. */
    private static void readout(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, FACE_DARK);
        g.fill(x + 1, y + 1, x + w, y + h, FACE_LIT);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, EDGE);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, GLASS);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        int xm = g.mouseX();
        int ym = g.mouseY();
        super.extractLabels(g);
        for (int i = 0; i < COLUMNS; i++) {
            int dx = DISPLAY_X + i * (DISPLAY_W + DISPLAY_GAP);
            Component label = Component.translatable("gui.nooktech.power_meter." + LABELS[i]);
            int reading = this.reading(i);
            Component value = this.font.width(number(reading)) > DISPLAY_W - 6 ? shortNumber(reading) : number(reading);
            Component unit = Component.literal("FE/t");
            centred(g, label, dx, DISPLAY_Y + LABEL_DY, MachineStyle.DIM);
            // the reading lit as an LED is while power passes, the tone the lamp gave; dark at nothing
            centred(g, value, dx, DISPLAY_Y + VALUE_DY, reading > 0 ? MachineStyle.toneColour(MachineStatus.Tone.GOOD) : MachineStyle.DIM);
            centred(g, unit, dx, DISPLAY_Y + UNIT_DY, MachineStyle.DIM);
        }
        boolean hover = this.isHovering(BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H, xm, ym);
        MachineStyle.button(g, BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H, hover, true);
        g.pose().pushMatrix();
        g.pose().translate(BUTTON_X + ICON_DX, BUTTON_Y + (BUTTON_H - 16 * ICON_SCALE) / 2);
        g.pose().scale(ICON_SCALE, ICON_SCALE);
        g.fakeItem(new ItemStack(Items.COMPARATOR), 0, 0);
        g.pose().popMatrix();
        Component scale = Component.translatable("gui.nooktech.power_meter.scale", number(this.fullScale()));
        MachineStyle.fitText(g, this.font, scale, BUTTON_X + TEXT_DX, BUTTON_Y + 3, BUTTON_W - TEXT_DX - 4, MachineStyle.TEXT, false);
    }

    private void centred(GuiGraphicsExtractor g, Component text, int x, int y, int colour) {
        int w = Math.min(this.font.width(text), DISPLAY_W - 4);
        MachineStyle.fitText(g, this.font, text, x + (DISPLAY_W - w) / 2, y, DISPLAY_W - 4, colour, false);
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        if (this.isHovering(BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.nooktech.power_meter.scale", number(this.fullScale())));
            lines.add(Component.translatable("gui.nooktech.power_meter.scale.hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        for (int i = 0; i < COLUMNS; i++) {
            if (this.isHovering(DISPLAY_X + i * (DISPLAY_W + DISPLAY_GAP), DISPLAY_Y, DISPLAY_W, DISPLAY_H, mouseX, mouseY)) {
                lines.add(Component.translatable("gui.nooktech.power_meter.value", number(this.reading(i))));
                if (LABELS[i].equals("second")) {
                    lines.add(Component.translatable("gui.nooktech.power_meter.second.hint").withStyle(ChatFormatting.GRAY));
                }
                return;
            }
        }
        super.tooltip(lines, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && this.isHovering(BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H, event.x(), event.y())) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, PowerMeterBlockEntity.BUTTON_SCALE);
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}

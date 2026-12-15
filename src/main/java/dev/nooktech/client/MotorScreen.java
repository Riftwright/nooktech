package dev.nooktech.client;

import java.util.List;

import dev.nooktech.kinetic.MotorMenu;
import dev.nooktech.kinetic.Spin;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecText;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModItems;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A Nookworks Motor's screen, as the add-on gives it, laid out as the machine screens are: its power down the left, as
 * every machine's; the way it is set to turn on a steel button that steps through auto, forward and reverse, across the
 * bay; under it how it turns now - the way, seen from its shaft's end, and its speed in revolutions a minute, or that it
 * stands - and what a working machine and its idling draw; its status under the bay, stalled or sharing included; on its
 * right edge Nookworks' machine tabs, as every machine screen's: its redstone mode in Settings, its speed gear's fitting
 * in Add-on.
 */
public class MotorScreen extends TecScreen<MotorMenu> implements TabbedScreen {
    private static final int ENERGY_X = 8;
    private static final int ICON_Y = TecLayout.BAY_TOP + 3;
    /**
     * The power gauge, down to three pixels over the bay's foot as on every machine: 32 high, seven of Nookworks' cells
     * (stacked four pixels apart up from its foot) with the top one under its frame as on the machines' screens.
     */
    private static final int GAUGE_H = MotorMenu.BAY_BOTTOM - 3 - TecLayout.GAUGE_TOP;
    /**
     * The button: from past the power gauge's column to the bay's inside right, as its lines under it run (its gear's
     * fitting, which stood at its right, is in the Add-on tab), its top six pixels under the bay's.
     */
    private static final int TURN_X = 26;
    private static final int TURN_Y = 22;
    private static final int TURN_H = 18;
    /** Its two lines under the button, from the button's left edge to the bay's inside right, a line's height apart. */
    private static final int LINE_X = TURN_X;
    private static final int LINE_W = MotorMenu.WIDTH - 8 - LINE_X;
    private static final int TURN_W = LINE_W;
    private static final int TURNING_Y = TURN_Y + TURN_H + 3;
    private static final int DRAW_Y = TURNING_Y + 10;
    private SteelButton turn;

    public MotorScreen(MotorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, MotorMenu.WIDTH, MotorMenu.HEIGHT, MotorMenu.BAY_BOTTOM, MotorMenu.STATUS_Y, MotorMenu.INVENTORY_Y);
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
        this.turn = this.addRenderableWidget(new SteelButton(this.leftPos + TURN_X, this.topPos + TURN_Y, TURN_W, TURN_H, this.turnLabel(),
                () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, MotorMenu.BUTTON_TURN)));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.turn.setMessage(this.turnLabel());
    }

    @Override
    protected RedstoneMode redstoneMode() {
        return this.menu.redstoneMode();
    }

    @Override
    protected int redstoneButton() {
        return MotorMenu.BUTTON_REDSTONE;
    }

    /** The setting, on its button: "Turn: Auto (forward)", "Turn: Reverse". */
    private Component turnLabel() {
        Component setting = switch (this.menu.turn()) {
            case AUTO -> Component.translatable("gui.nooktech.motor.auto", this.way());
            case FORWARD -> Component.translatable("gui.nooktech.motor.forward_short");
            case REVERSE -> Component.translatable("gui.nooktech.motor.reverse_short");
        };
        return Component.translatable("gui.nooktech.motor.button", setting);
    }

    /** The way it turns, or would: forward or reverse, in short. */
    private Component way() {
        return Component.translatable(this.menu.sense() < 0 ? "gui.nooktech.motor.reverse_short" : "gui.nooktech.motor.forward_short");
    }

    @Override
    protected Component statusLine() {
        if (this.menu.jammed()) {
            return Component.translatable("gui.nooktech.motor.jammed");
        }
        MachineStatus status = this.menu.status();
        if (this.menu.sharing() > 1 && status != MachineStatus.STOPPED && status != MachineStatus.NO_POWER) {
            return Component.translatable("gui.nooktech.motor.sharing", this.menu.sharing());
        }
        return Component.translatable(status.translationKey());
    }

    @Override
    protected MachineStatus.Tone tone() {
        return this.menu.jammed() ? MachineStatus.Tone.WARN : this.menu.status().tone();
    }

    @Override
    protected @org.jspecify.annotations.Nullable Component statusDetail() {
        if (this.menu.jammed()) {
            return Component.translatable("gui.nooktech.motor.jammed.detail");
        }
        return this.menu.quernFromSide() ? Component.translatable("nookworks.motor.quern_from_side") : null; // Nookworks' own words
    }

    /**
     * Its power gauge's colour, as Nookworks' screens work theirs out: green while there is power for a tick of a
     * machine's turning, amber when it runs low, red when there is not.
     */
    private MachineStatus.Tone energyTone() {
        int energy = this.menu.energy();
        if (energy < Math.max(1, MotorBlockEntity.FE_PER_TICK * this.energyFactor())) {
            return MachineStatus.Tone.BAD;
        }
        return energy < this.menu.energyCapacity() / 5 ? MachineStatus.Tone.WARN : MachineStatus.Tone.GOOD;
    }

    /**
     * Its power down the left, as every machine's; under its button how it turns now - its way and speed, or dimmed, that
     * it stands - then what it draws: two lines, each kept to the bay.
     */
    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        MachineStyle.icon(g, MachineStyle.Icon.ENERGY, x + ENERGY_X + 1, y + ICON_Y, this.menu.energy() <= 0);
        MachineStyle.energy(g, x + ENERGY_X, y + TecLayout.GAUGE_TOP, GAUGE_H, this.menu.energy(), this.menu.energyCapacity(), this.energyTone());
        boolean turning = this.menu.turning();
        Component line = turning ? Component.translatable("gui.nooktech.motor.turning", this.way(), Spin.rpm(this.menu.speed()))
                : Component.translatable("gui.nooktech.motor.turn_stopped", this.way());
        MachineStyle.fitText(g, this.font, line, x + LINE_X, y + TURNING_Y, LINE_W, turning ? MachineStyle.TEXT : MachineStyle.DIM, false);
        Component draw = Component.translatable("gui.nooktech.motor.draw", this.workDraw(), this.idleDraw());
        MachineStyle.fitText(g, this.font, draw, x + LINE_X, y + DRAW_Y, LINE_W, MachineStyle.DIM, false);
    }

    /** What its gear's energy column makes of a tick's power (1 with none). */
    private double energyFactor() {
        return Upgrades.motorGear(SpeedGear.of(this.menu.gear())).energy();
    }

    /** What it draws for each machine it turns that has work: Nookworks' figure through its gear. */
    private Component workDraw() {
        return fe(MotorBlockEntity.FE_PER_TICK * this.energyFactor());
    }

    /** What it draws turning idle: Nookworks' figure through its gear. */
    private Component idleDraw() {
        return fe(MotorBlockEntity.IDLE_FE_PER_TICK * this.energyFactor());
    }

    private static Component fe(double energy) {
        return Upgrades.times(Math.round(energy * 10) / 10.0);
    }

    @Override
    protected boolean isFitting(Slot slot) {
        return this.menu.geared() && slot.index == 0;
    }

    @Override
    protected ItemStack hint(Slot slot) {
        return this.isFitting(slot) ? new ItemStack(ModItems.GOLD_SORTER_GEAR.get()) : ItemStack.EMPTY;
    }

    /** Its empty gear fitting says what every machine's does: it takes a speed gear (what each does is the gear's tooltip). */
    @Override
    protected Component takes(Slot slot, ItemStack hint) {
        return this.isFitting(slot) ? UpgradeScreenParts.takes(Upgrades.Kind.GEAR) : super.takes(slot, hint);
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        if (this.isHovering(ENERGY_X, ICON_Y, 10, TecLayout.GAUGE_TOP + GAUGE_H - ICON_Y, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.nookworks.machine.energy", TecText.number(this.menu.energy()),
                    TecText.number(this.menu.energyCapacity())));
        } else if (this.isHovering(TURN_X, TURN_Y, TURN_W, TURN_H, mouseX, mouseY)) {
            // what Auto goes by; the other two in full, seen from its shaft's end
            lines.add(Component.translatable(switch (this.menu.turn()) {
                case AUTO -> "gui.nooktech.motor.button.tip.auto";
                case FORWARD -> "gui.nooktech.motor.forward";
                case REVERSE -> "gui.nooktech.motor.reverse";
            }));
        } else if (this.isHovering(LINE_X, TURNING_Y - 1, LINE_W, 10, mouseX, mouseY)) {
            // the way it turns, said in full: seen from its shaft's end
            lines.add(Component.translatable(this.menu.sense() < 0 ? "gui.nooktech.motor.reverse" : "gui.nooktech.motor.forward"));
        } else if (this.isHovering(LINE_X, DRAW_Y - 1, LINE_W, 10, mouseX, mouseY)) {
            // the short line's two figures, said in full
            lines.add(Component.translatable("gui.nooktech.motor.draw.tip", this.workDraw(), this.idleDraw()));
        }
    }
}

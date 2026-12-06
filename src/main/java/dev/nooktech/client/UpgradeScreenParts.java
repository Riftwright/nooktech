package dev.nooktech.client;

import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.compat.jei.CjkLines;
import dev.nookworks.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * What the add-on's parts say on a machine's screen: the power slider of a heat machine, a row of the screen's Settings
 * tab (Nookworks' machine tabs, since its next version: the top bar holds only the title now), its step named beside it;
 * the faded part in an empty fitting and what the fitting takes. Nookworks' screens (mixin.client.MachineScreenMixin) and
 * the add-on's own (TecMachineScreen) use the same.
 */
public final class UpgradeScreenParts {
    /**
     * The slider's width: Nookworks' StepSlider sets its five notches over the width less 7, so 47 puts them ten pixels
     * apart, even - the Settings tab has the room the top bar did not (there 31, six apart, beside the title).
     */
    public static final int SLIDER_W = 47;
    /** How wide a widget's tooltip runs (vanilla's Tooltip breaks its lines at this). */
    private static final int TOOLTIP_W = 170;

    /** The step's value: "x4". */
    public static Component value(int step) {
        return Component.translatable("gui.nooktech.power.value", times(Upgrades.power(step).speed()));
    }

    /** The slider's row label in the Settings tab: "Power x4". */
    public static Component label(int step) {
        return Component.translatable("gui.nooktech.power.label", value(step));
    }

    /** What the slider says at {@code step}: the pace and the power it draws. */
    public static Component powerTooltip(int step) {
        Upgrades.Factor factor = Upgrades.power(step);
        return Component.translatable("gui.nooktech.power.tooltip", times(factor.speed()), times(factor.energy()));
    }

    /**
     * {@link #powerTooltip} as a tooltip, made again only when the step changes. A widget's tooltip is broken at
     * {@link #TOOLTIP_W} by the font, which breaks only at spaces: Japanese and Chinese, which have none, are broken
     * between words here first (Nookworks' CjkLines, as the screens' own tooltips are: TecScreen#wrap), so the font
     * finds nothing more to break.
     */
    public static final class SliderTooltip {
        private int step = -1;
        private Tooltip tooltip;

        public Tooltip at(int step) {
            if (step != this.step || this.tooltip == null) {
                this.step = step;
                Component line = powerTooltip(step);
                String text = line.getString();
                Font font = Minecraft.getInstance().font;
                this.tooltip = Tooltip.create(CjkLines.needed(text) ? Component.literal(CjkLines.wrap(text, TOOLTIP_W, font::width)) : line);
            }
            return this.tooltip;
        }
    }

    /**
     * {@code line} as a widget's tooltip, broken as {@link SliderTooltip} breaks its own: between words for Japanese and
     * Chinese, which the font cannot break.
     */
    public static Tooltip tooltip(Component line) {
        String text = line.getString();
        Font font = Minecraft.getInstance().font;
        return Tooltip.create(CjkLines.needed(text) ? Component.literal(CjkLines.wrap(text, TOOLTIP_W, font::width)) : line);
    }

    /** A factor as "2" or "2.4" (Upgrades.times). */
    public static Component times(double factor) {
        return Upgrades.times(factor);
    }

    /** What an empty slot of {@code kind} shows, faded. */
    public static ItemStack hint(Upgrades.Kind kind) {
        return kind == Upgrades.Kind.ELECTRODE ? new ItemStack(TecItems.IRON_ELECTRODE.get())
                : new ItemStack(ModItems.GOLD_SORTER_GEAR.get());
    }

    /**
     * What an empty fitting of {@code kind} says it takes, in Nookworks' words ("Takes %s"): any speed gear or any
     * electrode, not the faded one's name - the gold gear shown would read as the only one that fits.
     */
    public static Component takes(Upgrades.Kind kind) {
        String noun = kind == Upgrades.Kind.ELECTRODE ? "gui.nooktech.slot.electrode" : "gui.nooktech.slot.speed_gear";
        return Component.translatable("gui.nookworks.machine.slot_takes", Component.translatable(noun)).withStyle(ChatFormatting.GRAY);
    }

    private UpgradeScreenParts() {}
}

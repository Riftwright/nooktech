package dev.nooktech.client;

import java.util.List;

import dev.nooktech.machine.TecText;
import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.power.BatteryItem;
import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.Electrode;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.Upgrades;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * What a speed gear and an electrode do, under their names: a gear's pace and power in a machine, and while Shift is held
 * what a job then costs and what it does in a Motor, a generator, the Planter, a Long Hopper intake (its pace) and a
 * Chunk Loader; an electrode in the
 * Electrolytic Cell and, the graphite one, in the Arc Furnace, and its life left - each only while something
 * takes it there (no Long Hopper lines with the Long Hopper switched off). The Sorter Gear's own line (Nookworks', "In a
 * sorter: ...") stays above ours. And a battery's charge, of its capacity.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class UpgradeTooltips {
    /** A battery's charge, said once, in place of Nookworks' line for any machine's item (BatteryItem#chargeLine). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void charge(ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof BatteryItem) {
            BatteryItem.chargeLine(event.getToolTip(), event.getItemStack());
        }
    }

    @SubscribeEvent
    static void describe(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        SpeedGear gear = SpeedGear.of(stack);
        if (gear != null) {
            Component speed = UpgradeScreenParts.times(gear.speed());
            Component energy = UpgradeScreenParts.times(gear.energy());
            // the machines' pace and power, and the rest only while Shift is held (the user, 2026-11-25: 「説明長すぎ多すぎ」 -
            // a line for every kind of thing it fits made a tooltip of eight), a dim line saying so till then, as the
            // add-on's hints have (TecHintTooltips#shiftLine)
            // read for a search (no player, or a recipe viewer asking for everything), all of it and no key asked (r24, GM-04)
            boolean more = event.getFlags().shouldDisplayAllInformation() || event.getEntity() == null
                    || net.minecraft.client.Minecraft.getInstance().hasShiftDown();
            if (Upgrades.machinesTakeGears()) {
                MutableComponent machine = Component.translatable("tooltip.nooktech.speed_gear.machine", speed, energy);
                lines.add((more ? machine.append(perJob(gear.speed(), gear.energy())) : machine).withStyle(ChatFormatting.GRAY));
            }
            List<Component> detail = new java.util.ArrayList<>();
            // a Motor takes a gear with Nookworks' machines (machine upgrades on): a line of its own, its pace gentler
            // (Upgrades#MOTOR_SPEED)
            boolean nookworks = TecStartupConfig.machineUpgrades();
            if (nookworks) {
                detail.add(motorLine(gear));
                detail.add(Component.translatable("tooltip.nooktech.speed_gear.generator", speed,
                        UpgradeScreenParts.times(Upgrades.generatorFuel(gear.speed()))));
                // Nookworks' Planter: its pace and power a plant are the machines' line's; its field grows (PlanterGears)
                int step = dev.nooktech.upgrade.PlanterGears.steps(gear.speed());
                detail.add(Component.translatable("tooltip.nooktech.speed_gear.planter", 3 + 2 * step, 5 + 2 * step));
            }
            if (TecParts.enabled(TecParts.LONG_HOPPER)) {
                detail.add(Component.translatable("tooltip.nooktech.speed_gear.hopper", hopperPace(gear)));
            }
            if (TecParts.enabled(TecParts.CHUNK_LOADER)) {
                int side = dev.nooktech.chunk.ChunkLoaderBlockEntity.reachOf(gear) * 2 + 1;
                detail.add(Component.translatable("tooltip.nooktech.speed_gear.chunk_loader", side));
            }
            if (more) {
                detail.forEach(line -> lines.add(line.copy().withStyle(ChatFormatting.GRAY)));
            } else if (!detail.isEmpty()) {
                lines.add(TecHintTooltips.shiftLine());
            }
            return;
        }
        Electrode electrode = Electrode.of(stack);
        if (electrode != null) {
            if (TecStartupConfig.machineUpgrades()) {
                // its pace and power; what a job then costs is JEI's Machine Upgrades page's (the user, 2026-11-25: say less)
                lines.add(Component.translatable("tooltip.nooktech.electrode", UpgradeScreenParts.times(electrode.speed()),
                        UpgradeScreenParts.times(electrode.energy())).withStyle(ChatFormatting.GRAY));
            }
            if (stack.is(TecItems.GRAPHITE_ELECTRODE.get()) && TecParts.enabled(TecParts.STEELWORKS)) {
                lines.add(Component.translatable("tooltip.nooktech.electrode.arc").withStyle(ChatFormatting.GRAY));
            }
            lines.add((stack.isDamageableItem()
                    ? Component.translatable("tooltip.nooktech.electrode.life", stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage())
                    : Component.translatable("tooltip.nooktech.electrode.lasting")).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** What {@code gear} does in a Motor, in words: its turns and its draw, by the Motor's own table (Upgrades#motorGear). */
    public static MutableComponent motorLine(SpeedGear gear) {
        Upgrades.Factor motor = Upgrades.motorGear(gear);
        return Component.translatable("tooltip.nooktech.speed_gear.motor", Upgrades.times(motor.speed()), Upgrades.times(motor.energy()));
    }

    /**
     * What a job costs with a part that works {@code speed} times as fast at {@code energy} times the power - the power
     * over the pace, put after the line that gives the two (" (x1.4 a job)"): nothing where a job costs what it did.
     */
    public static Component perJob(double speed, double energy) {
        double job = energy / speed;
        return Math.abs(job - 1.0) < 0.05 ? Component.empty() : Component.translatable("tooltip.nooktech.per_job", Upgrades.times(job));
    }

    /**
     * How a Long Hopper's intake sends with {@code gear}, in words: Nookworks' own for a sorter's pace (its
     * SorterGearItem.speed), so the hopper's line under the gear's sorter line reads as it does, in every language.
     */
    public static Component hopperPace(SpeedGear gear) {
        if (gear.batch() >= 64) {
            return Component.translatable("tooltip.nookworks.sorter_gear.stack");
        }
        if (gear.batch() > 1) {
            return Component.translatable("tooltip.nookworks.sorter_gear.batch", gear.batch());
        }
        return Component.translatable("tooltip.nookworks.sorter_gear.interval", TecText.decimal(gear.interval() / 20.0, 1));
    }

    private UpgradeTooltips() {}
}

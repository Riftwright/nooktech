package dev.nooktech.upgrade;

import dev.nookworks.machine.PlanterBlockEntity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecItems;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.DieselGeneratorBlockEntity;
import dev.nookworks.machine.ElectricFurnaceBlockEntity;
import dev.nookworks.machine.ElectrolyticCellBlockEntity;
import dev.nookworks.machine.GeneratorBlockEntity;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.fluid.WaterPumpBlockEntity;
import dev.nookworks.machine.StoneMakerBlockEntity;
import dev.nookworks.mercury.DistillerBlockEntity;
import dev.nookworks.mercury.RetortBlockEntity;
import dev.nookworks.mercury.StirringTankBlockEntity;
import dev.nookworks.poster.PrintingPressBlockEntity;
import dev.nookworks.recycling.CompressorBlockEntity;
import dev.nookworks.recycling.RecyclerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Prediction;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Which of Nookworks' machines take which upgrade, and what it makes of them. A machine that turns or strokes takes a
 * speed gear; a heat machine a power setting (its screen's slider); the Electrolytic Cell an electrode (DECISIONS:
 * "Gears only where gears make sense"). What is fitted lives in an attachment of ours on the machine
 * ({@link MachineUpgrades}); Nookworks keeps nothing of it. The Water Pump takes its gear in a screen of the add-on's
 * (pump.WaterPumpMenu; the user, 2026-12-06), as the Motor does: Nookworks gives neither one.
 */
public final class Upgrades {
    /** What a machine is fitted with. */
    public enum Kind {
        GEAR, POWER, ELECTRODE
    }

    /** How much faster a machine works, and how much more power a working tick draws. */
    public record Factor(double speed, double energy) {
        public static final Factor NONE = new Factor(1.0, 1.0);

        public boolean none() {
            return this.speed == 1.0 && this.energy == 1.0;
        }
    }

    /** The power setting's five steps (x1 is Nookworks' own pace) and what each draws, as the gears' table. */
    public static final double[] POWER_SPEED = {1.0, 2.0, 4.0, 8.0, 16.0};
    public static final double[] POWER_ENERGY = {1.0, 2.4, 5.6, 12.8, 32.0};
    /**
     * How much faster a generator geared up burns its fuel, by the gear's speed (x1, x2, x4, x8, x16): gentler than the
     * machines' energy column (the user, 2026-10-28) - an engine driven harder loses a little to heat, 95 % of its fuel's
     * worth at x2 down to 80 % at x16, never gains.
     */
    public static final double[] GENERATOR_FUEL = {1.0, 2.1, 4.4, 9.2, 20.0};

    /** How many times faster a generator making {@code speed} times its power burns its fuel ({@link #GENERATOR_FUEL}). */
    public static double generatorFuel(double speed) {
        for (int i = 0; i < POWER_SPEED.length; i++) {
            if (speed <= POWER_SPEED[i]) {
                return GENERATOR_FUEL[i];
            }
        }
        return GENERATOR_FUEL[GENERATOR_FUEL.length - 1];
    }

    /**
     * How much faster a Motor geared up turns, by the gear's speed in a machine (x1, x2, x4, x8, x16): x1.5, x2, x3, x4 for
     * the gold, diamond, netherite and velarium gears (the user, 2026-11-03: at x16 its belts and lines went absurdly
     * fast). Whatever it turns goes at this pace - its belts, its lines, its machines' turns.
     */
    public static final double[] MOTOR_SPEED = {1.0, 1.5, 2.0, 3.0, 4.0};
    /** What a Motor geared up draws, by the same gears: along the gears' own table (POWER_ENERGY) at its gentler pace. */
    public static final double[] MOTOR_ENERGY = {1.0, 1.7, 2.4, 3.9, 5.6};

    /** What {@code gear} makes of a Motor: its pace ({@link #MOTOR_SPEED}) and its draw ({@link #MOTOR_ENERGY}); none for null. */
    public static Factor motorGear(@Nullable SpeedGear gear) {
        if (gear == null) {
            return Factor.NONE;
        }
        for (int i = 0; i < POWER_SPEED.length; i++) {
            if (gear.speed() <= POWER_SPEED[i]) {
                return new Factor(MOTOR_SPEED[i], MOTOR_ENERGY[i]);
            }
        }
        return new Factor(MOTOR_SPEED[MOTOR_SPEED.length - 1], MOTOR_ENERGY[MOTOR_ENERGY.length - 1]);
    }

    /** Whether {@code machine} is one of Nookworks' generators, which a gear makes make more rather than work faster. */
    public static boolean generator(BlockEntity machine) {
        return machine instanceof GeneratorBlockEntity || machine instanceof DieselGeneratorBlockEntity;
    }

    /** The kind of upgrade {@code machine} takes, or null for none (or with upgrades switched off). */
    public static @Nullable Kind kindOf(BlockEntity machine) {
        if (!TecStartupConfig.machineUpgrades()) {
            return null;
        }
        if (machine instanceof CrusherBlockEntity || machine instanceof CompressorBlockEntity || machine instanceof RecyclerBlockEntity
                || machine instanceof StirringTankBlockEntity || machine instanceof StoneMakerBlockEntity
                || machine instanceof PrintingPressBlockEntity || machine instanceof PlanterBlockEntity || machine instanceof GeneratorBlockEntity
                || machine instanceof DieselGeneratorBlockEntity || machine instanceof MotorBlockEntity
                || machine instanceof WaterPumpBlockEntity) {
            return Kind.GEAR;
        }
        if (machine instanceof ElectricFurnaceBlockEntity || machine instanceof RetortBlockEntity || machine instanceof DistillerBlockEntity) {
            return Kind.POWER;
        }
        if (machine instanceof ElectrolyticCellBlockEntity) {
            return Kind.ELECTRODE;
        }
        return null;
    }

    /** The kind of upgrade the machine whose screen is {@code layout} takes, or null: the client knows only the layout. */
    public static @Nullable Kind kindOf(MachineLayout layout) {
        if (!TecStartupConfig.machineUpgrades()) {
            return null;
        }
        return switch (layout) {
            case CRUSHER, COMPRESSOR, RECYCLER, STIRRING_TANK, STONE_MAKER, PLANTER, GENERATOR, DIESEL_GENERATOR -> Kind.GEAR;
            case ELECTRIC_FURNACE, RETORT, DISTILLER -> Kind.POWER;
            case ELECTROLYTIC_CELL -> Kind.ELECTRODE;
            default -> null;
        };
    }

    /**
     * The add-on's own machines that take a speed gear in their screen, each while its part is on: they take it whatever
     * the machine_upgrades switch says, which is for Nookworks' machines.
     */
    public static List<Item> addOnGearMachines() {
        List<Item> machines = new ArrayList<>();
        if (TecParts.enabled(TecParts.ELECTRIC_SIFTER)) {
            machines.add(TecItems.ELECTRIC_SIFTER.get());
        }
        if (TecParts.enabled(TecParts.WIRE_DRAWER)) {
            machines.add(TecItems.WIRE_DRAWER.get());
        }
        if (TecParts.enabled(TecParts.PUMPKIN_CARVER)) {
            machines.add(TecItems.PUMPKIN_CARVER.get());
        }
        if (TecParts.enabled(TecParts.WOODCUTTER)) {
            machines.add(TecItems.WOODCUTTER.get());
        }
        if (TecParts.enabled(TecParts.WORKSTATIONS)) {
            machines.add(TecItems.POWERED_SMITHING_TABLE.get());
            machines.add(TecItems.POWERED_LOOM.get());
        }
        if (TecParts.enabled(TecItems.CENTRIFUGE.get())) {
            machines.add(TecItems.CENTRIFUGE.get());
        }
        if (TecParts.enabled(TecParts.AUTO_CRAFTER)) {
            machines.add(TecItems.AUTO_CRAFTER.get());
        }
        if (TecParts.enabled(TecParts.STEELWORKS)) {
            machines.add(TecItems.CONVERTER.get());
        }
        return machines;
    }

    /** The add-on's own heat machines, with a power setting in their screen as Nookworks' have, each while its part is on. */
    public static List<Item> addOnPowerMachines() {
        List<Item> machines = new ArrayList<>();
        if (TecParts.enabled(TecParts.AUTO_BREWER)) {
            machines.add(TecItems.AUTO_BREWER.get());
        }
        if (TecParts.enabled(TecParts.STEELWORKS)) {
            machines.add(TecItems.SINTER_MACHINE.get());
            machines.add(TecItems.LIME_KILN.get());
            machines.add(TecItems.ARC_FURNACE.get());
        }
        if (TecParts.enabled(TecParts.COAL_TAR)) {
            machines.add(TecItems.TAR_STILL.get());
        }
        return machines;
    }

    /** Whether any machine takes a speed gear: Nookworks' with upgrades on, or one of the add-on's own. */
    public static boolean machinesTakeGears() {
        return TecStartupConfig.machineUpgrades() || !addOnGearMachines().isEmpty();
    }

    /** Whether {@code stack} can be fitted where a {@code kind} goes. */
    public static boolean fits(Kind kind, ItemStack stack) {
        return switch (kind) {
            case GEAR -> SpeedGear.of(stack) != null;
            case ELECTRODE -> Electrode.of(stack) != null;
            case POWER -> false;
        };
    }

    /** What the upgrade fitted in {@code machine} makes of it; {@link Factor#NONE} for nothing fitted. */
    public static Factor factor(BlockEntity machine) {
        Kind kind = kindOf(machine);
        if (kind == null) {
            return Factor.NONE;
        }
        MachineUpgrades fitted = machine.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        if (fitted == null) {
            return Factor.NONE;
        }
        return switch (kind) {
            case GEAR -> {
                SpeedGear gear = SpeedGear.of(fitted.part());
                if (machine instanceof MotorBlockEntity) {
                    // a Motor's turns come no faster (its gear gives each machine more turns for each of its own,
                    // mixin.MotorBlockEntityMixin: no rounding of a turn's ticks); only what a tick draws grows, by its
                    // own gentler table
                    yield gear == null ? Factor.NONE : new Factor(1.0, motorGear(gear).energy());
                }
                yield gear == null ? Factor.NONE : new Factor(gear.speed(), gear.energy());
            }
            case ELECTRODE -> {
                Electrode electrode = Electrode.of(fitted.part());
                yield electrode == null ? Factor.NONE : new Factor(electrode.speed(), electrode.energy());
            }
            case POWER -> power(fitted.power());
        };
    }

    /** The power setting's step {@code step} (0 for x1). */
    public static Factor power(int step) {
        int at = Math.clamp(step, 0, POWER_SPEED.length - 1);
        return new Factor(POWER_SPEED[at], POWER_ENERGY[at]);
    }

    /**
     * A factor as "2" or "2.4" (the lines put the "x" before it), "2,4" in the languages that write a fraction so
     * (TecText#decimal; the r25 check of 2026-11-28).
     */
    public static Component times(double factor) {
        return dev.nooktech.machine.TecText.decimal(factor, 1);
    }

    /** Jade's grey for a line that only informs, as Nookworks' quiet tone. */
    private static final int QUIET = 0xA3A9B2;

    /**
     * What Jade adds under a machine's status about its upgrade (mixin.JadeServerMixin; the Auto Brewer's own readout): the
     * part fitted in it, or its power setting when above x1; null for nothing to say.
     */
    public static @Nullable Component jadeLine(BlockEntity machine) {
        Kind kind = kindOf(machine);
        MachineUpgrades fitted = kind == null ? null : machine.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        if (fitted == null) {
            return null;
        }
        if (kind == Kind.POWER) {
            return powerLine(fitted.power());
        }
        if (fitted.part().isEmpty()) {
            return null;
        }
        SpeedGear gear = generator(machine) ? SpeedGear.of(fitted.part()) : null;
        if (gear != null) {
            return Component.translatable("gui.nooktech.jade.generator", fitted.part().getHoverName(), times(gear.speed()),
                    times(generatorFuel(gear.speed()))).withColor(QUIET);
        }
        return Component.translatable("gui.nooktech.jade.fitted", fitted.part().getHoverName()).withColor(QUIET);
    }

    /** A power setting's line for Jade, or null at x1. */
    public static @Nullable Component powerLine(int step) {
        return step <= 0 ? null : Component.translatable("gui.nooktech.jade.power", times(power(step).speed())).withColor(QUIET);
    }

    /**
     * A working tick's power {@code energy}, as Nookworks reckons it, drawn {@code factor} times over: whole FE, never
     * under one. The one rounding for the machine's own tick (mixin.MachineTuningMixin) and for a screen that works the
     * figure out itself (the Printing Press's), so both say the same.
     */
    public static int scaledEnergy(int energy, double factor) {
        return factor == 1.0 ? energy : Math.max(1, (int) Math.round(energy * factor));
    }

    /**
     * Drops the part fitted in {@code machine}, being removed at {@code pos}, where its slots spill, and clears it so
     * nothing gives it back twice (mixin.BlockEntityMixin). On the server only; nothing for a block entity with none.
     */
    public static void dropPart(BlockEntity machine, BlockPos pos) {
        Level level = machine.getLevel();
        MachineUpgrades fitted = level == null || level.isClientSide() ? null : machine.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        if (fitted != null && !fitted.part().isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), fitted.part().copy());
            fitted.setPart(ItemStack.EMPTY);
        }
    }

    /**
     * With upgrades switched off a machine's screen has no slot for its part, so a part fitted while they were on would
     * sit in it unseen until the machine is broken: given back to {@code player} (on the floor if their inventory is
     * full) as they open its screen. Nothing while upgrades are on, on the client, or with nothing fitted.
     */
    public static void handBack(@Nullable BlockEntity machine, Player player) {
        if (machine == null || TecStartupConfig.machineUpgrades() || player.level().isClientSide()) {
            return;
        }
        MachineUpgrades fitted = machine.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        if (fitted != null && !fitted.part().isEmpty()) {
            player.getInventory().placeItemBackInInventory(fitted.part().copy(), Prediction.SERVER_ONLY);
            fitted.setPart(ItemStack.EMPTY);
            machine.setChanged();
        }
    }

    private Upgrades() {}
}

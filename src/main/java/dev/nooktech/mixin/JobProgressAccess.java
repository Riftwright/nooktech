package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import dev.nookworks.fluid.WaterPumpBlockEntity;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.ElectricFurnaceBlockEntity;
import dev.nookworks.machine.StoneMakerBlockEntity;
import dev.nookworks.mercury.MercuryMachineBlockEntity;
import dev.nookworks.poster.PrintingPressBlockEntity;
import dev.nookworks.recycling.CompressorBlockEntity;
import dev.nookworks.recycling.RecyclerBlockEntity;

/**
 * The ticks a Nookworks machine has worked on its job, for a change of its fitting to keep the job's share of its work:
 * the heat machines the add-on gives a power setting - the Electric Furnace, Sealed Retort and Vacuum Distiller, the
 * latter two keeping theirs in Nookworks' MercuryMachineBlockEntity (upgrade.MachinePower; r1 subagent review: as the
 * Dye Works did before its fix, ticks counted at x1 finished the job at once at x16, for a sixteenth of the power) - and
 * the ones a speed gear fits with a job: the Crusher, Stone Maker, Compressor, Recycler, Printing Press and Stirring
 * Tank (a MercuryMachineBlockEntity too; upgrade.GearPace#changing, the review of 2026-12-05), and the Water Pump, whose
 * screen's arrow reads it too (pump.PumpInfo; the user, 2026-12-06).
 */
@Mixin({ElectricFurnaceBlockEntity.class, MercuryMachineBlockEntity.class, CrusherBlockEntity.class, StoneMakerBlockEntity.class,
        CompressorBlockEntity.class, RecyclerBlockEntity.class, PrintingPressBlockEntity.class, WaterPumpBlockEntity.class})
public interface JobProgressAccess {
    @Accessor("progress")
    int nooktech$progress();

    @Accessor("progress")
    void nooktech$setProgress(int progress);
}

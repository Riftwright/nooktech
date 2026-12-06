package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineStatus;

/** A Nookworks machine's redstone mode and status, as the add-on's kinetic reckoning asks them of a Motor (kinetic.Motors, KineticHooks). */
@Mixin(MachineBlockEntity.class)
public interface MachineBlockEntityAccess {
    @Invoker("redstoneAllows")
    boolean nooktech$redstoneAllows();

    /** What it is doing, as its own tick last said (a Motor's Jade line, kinetic.KineticHooks). */
    @Accessor("status")
    MachineStatus nooktech$status();
}

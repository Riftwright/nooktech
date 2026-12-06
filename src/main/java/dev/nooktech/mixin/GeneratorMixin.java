package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nooktech.upgrade.GeneratorFuel;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.machine.MachineBlockEntity;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import dev.nookworks.machine.GeneratorBlockEntity;
import net.minecraft.server.level.ServerLevel;

/**
 * A geared Generator burns its fuel faster, by the generators' own fuel table (Upgrades.GENERATOR_FUEL): what it lights (a coal, a bottle, a gulp from
 * its tank) lasts that many times shorter, while it makes that many times its power by the speed column
 * (MachineTuningMixin's {@code generated}). It is lit only from {@code startBurning}, its burn time 0 before.
 */
@Mixin(GeneratorBlockEntity.class)
abstract class GeneratorMixin implements GeneratorFuel {
    @Shadow
    private int burnTime;
    @Shadow
    private int burnTotal;
    /**
     * The fuel factor the fire burning now was lit under (1 for none). Saved beside the fire's ticks: unsaved, a fire lit
     * geared came back as lit plain, and its first tick "regeared" it, a twentieth of what was left kept (the 2026-10-29
     * review).
     */
    @Unique
    private double nooktech$litFuel = 1.0;

    /** The gear changed under a burning fire: what is left of it burns at the new gear's rate, its worth kept. */
    @Override
    public void nooktech$regear(double fuel) {
        if (fuel != this.nooktech$litFuel && this.burnTime > 0) {
            this.burnTime = Math.max(1, (int) Math.round(this.burnTime * this.nooktech$litFuel / fuel));
            this.burnTotal = Math.max(this.burnTime, (int) Math.round(this.burnTotal * this.nooktech$litFuel / fuel));
        }
        this.nooktech$litFuel = fuel;
    }

    /** Each tick, before it burns: a gear fitted or taken out since its fire was lit rescales the fire. */
    @Inject(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/machine/GeneratorBlockEntity;)V",
            at = @At("HEAD"))
    private static void nooktech$regearEachTick(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state, GeneratorBlockEntity gen, CallbackInfo ci) {
        if (!level.isClientSide()) {
            ((GeneratorFuel) gen).nooktech$regear(Upgrades.generatorFuel(Upgrades.factor(gen).speed()));
        }
    }

    @Inject(method = "saveAdditional(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("RETURN"))
    private void nooktech$saveLitFuel(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
        if (this.nooktech$litFuel != 1.0) {
            output.putDouble("nooktech_lit_fuel", this.nooktech$litFuel);
        }
    }

    @Inject(method = "loadAdditional(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("RETURN"))
    private void nooktech$loadLitFuel(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
        this.nooktech$litFuel = input.getDoubleOr("nooktech_lit_fuel", 1.0);
    }

    /** A coal about to be lit, scrubbed by a Desulfurizer on top if there is one (DesulfurizerBlockEntity). */
    @Inject(method = "startBurning(Lnet/minecraft/server/level/ServerLevel;)V", at = @At("HEAD"))
    private void nooktech$scrub(ServerLevel level, CallbackInfo ci) {
        GeneratorBlockEntity generator = (GeneratorBlockEntity) (Object) this;
        dev.nooktech.steel.DesulfurizerBlockEntity.scrub(level, generator.getBlockPos(), generator.getItem(0));
    }

    @Inject(method = "startBurning(Lnet/minecraft/server/level/ServerLevel;)V", at = @At("RETURN"))
    private void nooktech$burnsFaster(ServerLevel level, CallbackInfo ci) {
        double fuel = Upgrades.generatorFuel(MachineContext.factor().speed());
        if (fuel > 1.0 && this.burnTime > 0) {
            this.burnTime = Math.max(1, (int) Math.round(this.burnTime / fuel));
            this.burnTotal = this.burnTime;
        }
        this.nooktech$litFuel = fuel;
    }

    /**
     * What it sends out each tick is taken through its energy as the world sees it (BoostedEnergy), not its bare store:
     * the bare store gives its plain limit a call, so a velarium gear's output stopped short of a lone receiver.
     */
    @ModifyArg(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/machine/GeneratorBlockEntity;)V",
            at = @At(value = "INVOKE", target = "Ldev/nookworks/machine/MachineIO;pushEnergy(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/transfer/energy/EnergyHandler;I)I"),
            index = 2)
    private static EnergyHandler nooktech$sendGeared(EnergyHandler store) {
        return MachineContext.current() instanceof MachineBlockEntity machine ? machine.energy() : store;
    }
}

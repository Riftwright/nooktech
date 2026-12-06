package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nooktech.upgrade.GeneratorFuel;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.machine.MachineBlockEntity;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import dev.nookworks.machine.DieselGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A geared Diesel Generator gets less out of a gulp of biodiesel, by the generators' own fuel table (Upgrades.GENERATOR_FUEL): the power a mB is good for
 * in what it burns (its FE_PER_MB, 1,280) divided by it, while it makes its speed column times its power a tick
 * (MachineTuningMixin's {@code generated}) - so its fuel goes that many times faster, and the time its tank lasts is
 * told so. What it has taken in and not burned yet ({@code burning}, in power at a mB's worth under the gear it was
 * taken in under) is rescaled when the gear changes while it burns, as a Generator's fire is (GeneratorMixin): a gulp
 * taken plain and burned under a velarium gear made sixteen times the power for as long as it would have lasted plain.
 */
@Mixin(DieselGeneratorBlockEntity.class)
abstract class DieselGeneratorMixin implements GeneratorFuel {
    @Shadow
    private int burning;
    /**
     * The fuel factor what is burning now was taken in under (1 for none); saved beside it, as a Generator's fire's is.
     * NaN, loaded from a save made before 0.2, which kept none: 0.1 burned a gulp under whatever gear was in, so its first
     * tick takes what is burning as taken under the gear it is in, not as taken plain (that kept a twentieth of a
     * velarium-geared gulp).
     */
    @Unique
    private double nooktech$litFuel = 1.0;

    @ModifyConstant(method = "fuelUp()Z", constant = @Constant(intValue = 1280))
    private int nooktech$lessAMb(int perMb) {
        double fuel = Upgrades.generatorFuel(MachineContext.factor().speed());
        return fuel > 1.0 ? Math.max(1, (int) Math.round(perMb / fuel)) : perMb;
    }

    /**
     * The ticks its fuel lasts, as its screen and Jade tell them ("seconds left"): its tank's mB each worth what
     * {@code fuelUp} takes in for one under the gear, rounded alike - read plain, a velarium-geared tank said twenty
     * times too long.
     */
    @ModifyConstant(method = "ticksLeft()I", constant = @Constant(longValue = 1280L))
    private long nooktech$lessLeftAMb(long perMb) {
        double fuel = Upgrades.generatorFuel(MachineContext.factor().speed());
        return fuel > 1.0 ? Math.max(1L, Math.round(perMb / fuel)) : perMb;
    }

    /**
     * The gear changed while it burns: what is left burns at the new gear's rate, its worth kept. (The gear it was taken
     * in under not known, from a save before 0.2: it is taken as {@code fuel}, as 0.1 burned it.)
     */
    @Override
    public void nooktech$regear(double fuel) {
        if (!Double.isNaN(this.nooktech$litFuel) && fuel != this.nooktech$litFuel && this.burning > 0) {
            this.burning = Math.max(0, (int) Math.round(this.burning * this.nooktech$litFuel / fuel));
        }
        this.nooktech$litFuel = fuel;
    }

    /** Each tick, before it takes a gulp or burns: a gear fitted or taken out since rescales what is burning. */
    @Inject(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/machine/DieselGeneratorBlockEntity;)V",
            at = @At("HEAD"))
    private static void nooktech$regearEachTick(Level level, BlockPos pos, BlockState state, DieselGeneratorBlockEntity gen, CallbackInfo ci) {
        if (!level.isClientSide()) {
            ((GeneratorFuel) gen).nooktech$regear(Upgrades.generatorFuel(Upgrades.factor(gen).speed()));
        }
    }

    /**
     * Saved: the gear what is burning was taken in under, plain (1) too, so a save without it is one from before 0.2 -
     * unless that is still not known (such a save loaded and saved again before its first tick stays one).
     */
    @Inject(method = "saveAdditional(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("RETURN"))
    private void nooktech$saveLitFuel(ValueOutput output, CallbackInfo ci) {
        if (!Double.isNaN(this.nooktech$litFuel)) {
            output.putDouble("nooktech_lit_fuel", this.nooktech$litFuel);
        }
    }

    /**
     * Loaded: the gear it was burning under (NaN with none saved, a save from before 0.2); and what was burning read
     * again within a bound with room for a gear taken out mid-gulp. Nookworks lets a gulp and a tick's worth be burning
     * at most, and a gulp taken in under a fast gear, then burned plain, is up to that gear's factor times a tick's worth
     * more (cut back to Nookworks' bound, a save made just after the gear came out lost a few mB).
     */
    @Inject(method = "loadAdditional(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("RETURN"))
    private void nooktech$loadLitFuel(ValueInput input, CallbackInfo ci) {
        this.nooktech$litFuel = input.getDoubleOr("nooktech_lit_fuel", Double.NaN);
        double fastest = Upgrades.GENERATOR_FUEL[Upgrades.GENERATOR_FUEL.length - 1];
        int most = DieselGeneratorBlockEntity.GULP * DieselGeneratorBlockEntity.FE_PER_MB
                + (int) Math.ceil(DieselGeneratorBlockEntity.FE_PER_TICK * fastest);
        this.burning = Math.clamp(input.getIntOr("Burning", 0), 0, most);
    }

    /**
     * What it sends out each tick is taken through its energy as the world sees it (BoostedEnergy), not its bare store:
     * the bare store gives its plain limit a call, so a velarium gear's output stopped short of a lone receiver.
     */
    @ModifyArg(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/machine/DieselGeneratorBlockEntity;)V",
            at = @At(value = "INVOKE", target = "Ldev/nookworks/machine/MachineIO;pushEnergy(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/transfer/energy/EnergyHandler;I)I"),
            index = 2)
    private static EnergyHandler nooktech$sendGeared(EnergyHandler store) {
        return MachineContext.current() instanceof MachineBlockEntity machine ? machine.energy() : store;
    }
}

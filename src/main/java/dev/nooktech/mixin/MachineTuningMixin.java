package dev.nooktech.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import dev.nooktech.upgrade.GearPace;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.machine.MachineTuning;

/**
 * Nookworks' machines ask here how long a job takes and what a working tick draws. For the machine being worked out
 * (MachineContext: ticking, or its screen's numbers read), its upgrade's factor comes on top: a job divided by its speed,
 * in whole ticks never under one, the fraction carried to its next job so that on average it goes at exactly its speed
 * (GearPace; the self-check of 2026-11-28 - each job rounded on its own, the short ones went at x6.7 or x20 for x8 and
 * x16); a tick's power times its energy; a generator's output a tick times its speed (its fuel burning faster by its
 * energy: GeneratorMixin, DieselGeneratorMixin). With nothing being worked out, or nothing fitted, as Nookworks says.
 */
@Mixin(MachineTuning.class)
abstract class MachineTuningMixin {
    @ModifyReturnValue(method = "time(I)I", at = @At("RETURN"))
    private static int nooktech$faster(int ticks) {
        Upgrades.Factor factor = MachineContext.factor();
        return factor.speed() == 1.0 ? ticks : GearPace.ticks(MachineContext.current(), ticks, factor.speed());
    }

    @ModifyReturnValue(method = "workEnergy(I)I", at = @At("RETURN"))
    private static int nooktech$drawsMore(int energy) {
        return Upgrades.scaledEnergy(energy, MachineContext.factor().energy());
    }

    @ModifyReturnValue(method = "workEnergyExact(I)D", at = @At("RETURN"))
    private static double nooktech$owesMore(double energy) {
        return energy * MachineContext.factor().energy();
    }

    /**
     * The Planter's power a plant (Nookworks asks MachineTuning#energy for it, in its tick): a geared one pays for its
     * pace as a geared machine's job does - its gear's power over its speed, x1.2 to x2 - planting x2 to x16 as often
     * (the user, 2026-11-14: 「速度はそのまま16倍にしちゃっていいよ」). Any other machine's such power, as Nookworks says.
     */
    @ModifyReturnValue(method = "energy(I)I", at = @At("RETURN"))
    private static int nooktech$plantCosts(int energy) {
        if (!(MachineContext.current() instanceof dev.nookworks.machine.PlanterBlockEntity)) {
            return energy;
        }
        Upgrades.Factor factor = MachineContext.factor();
        return Upgrades.scaledEnergy(energy, factor.energy() / factor.speed());
    }

    @ModifyReturnValue(method = "generated(I)I", at = @At("RETURN"))
    private static int nooktech$makesMore(int energy) {
        double speed = MachineContext.factor().speed();
        return speed == 1.0 ? energy : (int) Math.round(energy * speed);
    }
}

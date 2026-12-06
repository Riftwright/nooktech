package dev.nooktech.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import dev.nooktech.upgrade.GearPace;
import dev.nooktech.upgrade.MachineContext;
import dev.nookworks.NookworksConfig;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.PlanterBlockEntity;
import net.minecraft.server.level.ServerLevel;

/**
 * Nookworks' Planter with a speed gear plants exactly its gear's times as often (the user, 2026-11-14: x2 to x16):
 * its beat, every {@code MachineTuning.time(INTERVAL)} ticks, is reached every tick, and each tick has its speed's share
 * of beats - one, two at x16, or none (GearPace#beats), each on a phase of its own as Nookworks staggers them. A beat a
 * whole number of ticks long, as MachineTuningMixin made it, had velarium plant no faster than netherite (a tick each, x10
 * for x8 and x16) at twice the power a plant (the self-check of 2026-11-28). Ungeared, as Nookworks has it.
 */
@Mixin(PlanterBlockEntity.class)
abstract class PlanterPaceMixin {
    /** Geared, every tick comes to its beat's work, where how many beats this tick has is counted (below). */
    @ModifyExpressionValue(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/machine/PlanterBlockEntity;)V",
            at = @At(value = "INVOKE", target = "Ldev/nookworks/machine/MachineTuning;time(I)I"))
    private static int nooktech$everyTick(int interval) {
        return MachineContext.factor().speed() == 1.0 ? interval : 1;
    }

    @WrapOperation(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/machine/PlanterBlockEntity;)V",
            at = @At(value = "INVOKE", target = "Ldev/nookworks/machine/PlanterBlockEntity;work(Lnet/minecraft/server/level/ServerLevel;)V"))
    private static void nooktech$beats(PlanterBlockEntity planter, ServerLevel level, Operation<Void> original) {
        double speed = MachineContext.factor().speed();
        if (speed == 1.0) {
            original.call(planter, level);
            return;
        }
        // Nookworks' own beat, its workTime setting applied, as its MachineTuning.time works it out
        int interval = MachineTuning.scale(PlanterBlockEntity.INTERVAL, MachineTuning.factor(NookworksConfig.MACHINE_TIME));
        int beats = GearPace.beats(level.getGameTime() + planter.getBlockPos().hashCode(), interval, speed);
        for (int i = 0; i < beats; i++) {
            original.call(planter, level);
        }
    }
}

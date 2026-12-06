package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.nooktech.upgrade.PlanterTilling;
import dev.nookworks.machine.PlanterBlockEntity;
import net.minecraft.server.level.ServerLevel;

/**
 * Nookworks' Planter set to till (upgrade.PlanterTilling) works the ground of its field before it plants: a beat that
 * tilled a spot is a beat's work done, as one that planted (its status says it runs), and it plants once nothing is
 * left to till. Its redstone mode and its power are asked before this, by its {@code work}.
 */
@Mixin(PlanterBlockEntity.class)
abstract class PlanterTillMixin {
    @Shadow
    private boolean refused;

    /**
     * A beat that neither tilled nor planted, with a spot a claim kept its tilling off: it says it is protected, as it
     * does when a claim keeps its planting off one (its status goes by this flag; r2, Gemini M-01).
     */
    @Inject(method = "plantOne(Lnet/minecraft/server/level/ServerLevel;)Z", at = @At("RETURN"))
    private void nooktech$tillRefused(ServerLevel level, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && PlanterTilling.refusedNow((PlanterBlockEntity) (Object) this, level)) {
            this.refused = true;
        }
    }

    @Inject(method = "plantOne(Lnet/minecraft/server/level/ServerLevel;)Z", at = @At("HEAD"), cancellable = true)
    private void nooktech$tillFirst(ServerLevel level, CallbackInfoReturnable<Boolean> cir) {
        if (PlanterTilling.tillOne((PlanterBlockEntity) (Object) this, level)) {
            cir.setReturnValue(true);
        }
    }
}

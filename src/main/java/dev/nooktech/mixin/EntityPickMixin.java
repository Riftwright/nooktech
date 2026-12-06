package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.nooktech.conveyor.TunnelAim;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What a look picks takes in a tunnel's hood above its own block (conveyor.TunnelAim): the crosshair, and so the
 * outline, a click and a break (the client's LocalPlayer#raycastHitResult asks Entity#pick). Only where a tunnel stands
 * below a block along the look does anything change.
 */
@Mixin(Entity.class)
abstract class EntityPickMixin {
    @Inject(method = "pick(DFZ)Lnet/minecraft/world/phys/HitResult;", at = @At("RETURN"), cancellable = true)
    private void nooktech$tunnelHood(double range, float a, boolean withLiquids, CallbackInfoReturnable<HitResult> cir) {
        Entity self = (Entity) (Object) this;
        Vec3 from = self.getEyePosition(a);
        Vec3 view = self.getViewVector(a);
        Vec3 to = from.add(view.x * range, view.y * range, view.z * range);
        HitResult found = cir.getReturnValue();
        HitResult hit = TunnelAim.nearer(self.level(), from, to, found);
        if (hit != found) {
            cir.setReturnValue(hit);
        }
    }
}

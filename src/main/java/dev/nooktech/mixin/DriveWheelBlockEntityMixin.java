package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import dev.nooktech.kinetic.KineticHooks;
import dev.nooktech.kinetic.Spin;
import dev.nookworks.drive.DriveWheelBlockEntity;

/**
 * A Nookworks Drive Wheel drawn turning as the Motors on its belts turn it (kinetic.Kinetics, sent as the wheel's
 * kinetic spin): as fast as their speed gear makes them - four times at most, as a Motor's shaft is drawn
 * (kinetic.Spin#DRAWN_MOST) - and the way they go, its belts running with it. Nookworks alone, or not worked out yet: as
 * it was.
 */
@Mixin(DriveWheelBlockEntity.class)
abstract class DriveWheelBlockEntityMixin {
    @ModifyExpressionValue(
            method = "clientTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/drive/DriveWheelBlockEntity;)V",
            at = @At(value = "CONSTANT", args = "floatValue=9.0F"))
    private static float nooktech$fast(float degrees, @Local(argsOnly = true) DriveWheelBlockEntity wheel) {
        KineticHooks.hit(KineticHooks.WHEEL_LOOK);
        return degrees * Math.clamp(Math.abs(KineticHooks.wheelSpin(wheel)), Spin.BARE, Spin.DRAWN_MOST) / Spin.BARE;
    }

    @ModifyReturnValue(method = "shaftDegrees(F)F", at = @At("RETURN"))
    private float nooktech$way(float degrees) {
        KineticHooks.hit(KineticHooks.WHEEL_WAY);
        return KineticHooks.wheelSpin((DriveWheelBlockEntity) (Object) this) < 0 ? -degrees : degrees;
    }

    @ModifyReturnValue(method = "beltTravel(F)F", at = @At("RETURN"))
    private float nooktech$belts(float travel) {
        KineticHooks.hit(KineticHooks.WHEEL_BELTS);
        return KineticHooks.wheelSpin((DriveWheelBlockEntity) (Object) this) < 0 ? 1.0F - travel : travel;
    }
}

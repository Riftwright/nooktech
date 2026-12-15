package dev.nooktech.mixin;

import java.util.List;
import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;

import dev.nooktech.kinetic.KineticHooks;
import dev.nooktech.kinetic.Motors;
import dev.nooktech.kinetic.Spin;
import dev.nooktech.kinetic.WheelReach;
import dev.nookworks.drive.DriveWheelBlockEntity;
import dev.nookworks.machine.Crankable;
import dev.nookworks.machine.MotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Nookworks Motor turning as the add-on reckons it (kinetic.Kinetics): it stands while another Motor is set against it
 * through what they both turn; a speed gear in it gives every machine it turns more turns for each of its own (x1.5 to x4, Upgrades#MOTOR_SPEED) (its
 * work's power scaled by the gear's energy column as the machines' is, mixin.MachineTuningMixin); and its shaft is drawn
 * going round as fast as that - four times at most (kinetic.Spin#DRAWN_MOST: faster, it was seen turning backward) - and
 * the way it turns, clockwise seen from its shaft's end or the other way reversed, rather than always about its axis's
 * positive end; and it turns the Drive Wheels lines of Shafts reach as its own (kinetic.WheelReach). Nookworks alone: as
 * it was. Every target is named with its full descriptor, so a Nookworks method of the same name added beside it is
 * never taken for it.
 */
@Mixin(MotorBlockEntity.class)
abstract class MotorBlockEntityMixin {
    @ModifyExpressionValue(
            method = "tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At(value = "INVOKE", target = "Ldev/nookworks/machine/MotorBlockEntity;redstoneAllows()Z"))
    private boolean nooktech$notStalled(boolean allows, @Local(argsOnly = true) ServerLevel level) {
        KineticHooks.hit(KineticHooks.MOTOR_STALL);
        return allows && !KineticHooks.stalled(level, (MotorBlockEntity) (Object) this);
    }

    /**
     * What it turns, gathered (its {@code machines} and {@code wheels}, before the game time is read for the turning):
     * where lines of Shafts reach wheels - from its shaft, or from a wheel of its - those wheels are driven and their
     * machines turned with the rest, as if belted to its own.
     */
    @Inject(
            method = "tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getGameTime()J", ordinal = 0))
    private void nooktech$throughShafts(ServerLevel level, BlockPos pos, BlockState state, CallbackInfo ci,
            @Local(ordinal = 0) LocalRef<List<BlockEntity>> machines, @Local(ordinal = 1) LocalRef<List<DriveWheelBlockEntity>> wheels) {
        KineticHooks.hit(KineticHooks.MOTOR_REACH);
        WheelReach.Reach reach = WheelReach.of(level, (MotorBlockEntity) (Object) this, machines.get(), wheels.get());
        if (reach != null) {
            machines.set(reach.machines());
            wheels.set(reach.wheels());
        }
    }

    @WrapOperation(
            method = "tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At(value = "INVOKE", target = "Ldev/nookworks/machine/Crankable;turn(Lnet/minecraft/server/level/ServerLevel;)V"))
    private void nooktech$geared(Crankable machine, ServerLevel level, Operation<Void> original) {
        KineticHooks.hit(KineticHooks.MOTOR_TURNS);
        MotorBlockEntity motor = (MotorBlockEntity) (Object) this;
        int turns = Motors.turns(motor, Motors.speed(motor), level.getGameTime());
        for (int i = 0; i < turns; i++) {
            original.call(machine, level);
        }
    }

    @ModifyExpressionValue(
            method = "clientTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/machine/MotorBlockEntity;)V",
            at = @At(value = "CONSTANT", args = "floatValue=9.0F"))
    private static float nooktech$fast(float degrees, @Local(argsOnly = true) MotorBlockEntity motor) {
        KineticHooks.hit(KineticHooks.MOTOR_LOOK);
        return degrees * Math.min(Motors.drawnSpeed(motor), Spin.DRAWN_MOST) / Spin.BARE;
    }

    @ModifyReturnValue(method = "shaftDegrees(F)F", at = @At("RETURN"))
    private float nooktech$way(float degrees) {
        KineticHooks.hit(KineticHooks.MOTOR_WAY);
        return degrees * KineticHooks.drawnSign((MotorBlockEntity) (Object) this);
    }

    /**
     * Jade's lines: one Motor of several sharing a run's load says so, rather than flicking between running and idling; any
     * other says what Nookworks has it say; and under either its way and speed.
     */
    @WrapMethod(method = "jade(Ljava/util/function/Consumer;)V")
    private void nooktech$sharing(Consumer<Component> lines, Operation<Void> original) {
        KineticHooks.hit(KineticHooks.MOTOR_JADE);
        if (!KineticHooks.jade((MotorBlockEntity) (Object) this, lines)) {
            original.call(lines);
        }
        KineticHooks.jadeTurn((MotorBlockEntity) (Object) this, lines);
    }
}

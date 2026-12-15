package dev.nooktech.kinetic;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Consumer;

import dev.nooktech.machine.TecText;
import dev.nooktech.mixin.MachineBlockEntityAccess;
import dev.nooktech.registry.TecAttachments;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.cooking.HandQuernBlock;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.drive.DriveWheelBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * What the add-on's mixins into Nookworks' Motor and Drive Wheel call (mixin.MotorBlockEntityMixin,
 * DriveWheelBlockEntityMixin), and a record of which of them have been reached, so a GameTest can tell a Nookworks
 * update has moved one out from under its hook (the mixins are written to be skipped, not to crash, where they miss).
 */
public final class KineticHooks {
    private KineticHooks() {}

    /** Each hook, by what it does. */
    public enum Hook {
        MOTOR_STALL, MOTOR_TURNS, MOTOR_REACH, MOTOR_LOOK, MOTOR_WAY, MOTOR_JADE, WHEEL_LOOK, WHEEL_WAY, WHEEL_BELTS
    }

    public static final Hook MOTOR_STALL = Hook.MOTOR_STALL;
    public static final Hook MOTOR_REACH = Hook.MOTOR_REACH;
    public static final Hook MOTOR_TURNS = Hook.MOTOR_TURNS;
    public static final Hook MOTOR_LOOK = Hook.MOTOR_LOOK;
    public static final Hook MOTOR_WAY = Hook.MOTOR_WAY;
    public static final Hook MOTOR_JADE = Hook.MOTOR_JADE;
    public static final Hook WHEEL_LOOK = Hook.WHEEL_LOOK;
    public static final Hook WHEEL_WAY = Hook.WHEEL_WAY;
    public static final Hook WHEEL_BELTS = Hook.WHEEL_BELTS;

    private static final Set<Hook> HIT = EnumSet.noneOf(Hook.class);

    public static void hit(Hook hook) {
        if (!HIT.contains(hook)) {
            synchronized (HIT) {
                HIT.add(hook);
            }
        }
    }

    /** Whether {@code hook} has been reached since the game started. */
    public static boolean reached(Hook hook) {
        synchronized (HIT) {
            return HIT.contains(hook);
        }
    }

    public static boolean stalled(ServerLevel level, MotorBlockEntity motor) {
        return Kinetics.stalled(level, motor);
    }

    /**
     * Whether {@code motor} turns now: its coil lit (Nookworks' POWERED, which it sets while it runs - powered, let by
     * redstone) and not stalled against another Motor through what they both turn. A stall darkens the coil only a moment
     * later (it stays lit a little after its last turn, so as not to blink), so the server asks the reckoning too; a client,
     * which has no reckoning, goes by the coil alone.
     */
    public static boolean turning(MotorBlockEntity motor) {
        if (!motor.getBlockState().getValueOrElse(MotorBlock.POWERED, false)) {
            return false;
        }
        return !(motor.getLevel() instanceof ServerLevel level) || !Kinetics.stalled(level, motor);
    }

    /**
     * The sign to draw a Motor's shaft by, about its axis's positive end as Nookworks draws it: clockwise seen from its
     * shaft's end, run forward, whichever way it points.
     */
    public static float drawnSign(MotorBlockEntity motor) {
        return Integer.signum(Spin.motor(Motors.facing(motor), Motors.drawnSense(motor), 1));
    }

    public static int wheelSpin(DriveWheelBlockEntity wheel) {
        Integer spin = wheel.getExistingDataOrNull(TecAttachments.WHEEL_SPIN.get());
        return spin == null ? 0 : spin;
    }

    /**
     * What a Motor is doing, to Jade, where Nookworks' own words would say only "stopped", or flick between running and
     * idling as Motors take turns: stalled against another Motor, or running with others sharing a run's load. Returns
     * whether it said so; if not, Nookworks' own line stands, whole ("a Hand Quern is turned from above or below").
     */
    public static boolean jade(MotorBlockEntity motor, Consumer<Component> lines) {
        if (!(motor.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        Kinetics.Net net = Kinetics.netFor(level, motor);
        MachineStatus status = ((MachineBlockEntityAccess) motor).nooktech$status();
        if (net != null && net.jammed()) {
            lines.accept(Component.translatable("gui.nooktech.motor.jammed").withColor(TecText.WARN));
        } else if (net != null && net.motors() > 1 && net.drivesRun() && status != MachineStatus.STOPPED && status != MachineStatus.NO_POWER) {
            lines.accept(Component.translatable("gui.nooktech.motor.sharing", net.motors()).withColor(TecText.GOOD));
        } else {
            return false;
        }
        return true;
    }

    /** Under it, its way and speed ({@link #turnLine}). */
    public static void jadeTurn(MotorBlockEntity motor, Consumer<Component> lines) {
        if (motor.getLevel() instanceof ServerLevel) {
            lines.accept(turnLine(motor).copy().withColor(TecText.QUIET));
        }
    }

    /**
     * Whether {@code motor} turns nothing because a Hand Quern stands before its level shaft, which is turned from above or
     * below: Nookworks' own line says so (MotorBlockEntity#doing), which the screen the add-on opens in its place does too.
     */
    public static boolean quernFromSide(MotorBlockEntity motor) {
        Direction shaft = motor.getBlockState().getValue(MotorBlock.FACING);
        return ((MachineBlockEntityAccess) motor).nooktech$status() == MachineStatus.NOTHING_ON_SHAFT && shaft.getAxis().isHorizontal()
                && motor.getLevel() != null && motor.getLevel().getBlockState(motor.getBlockPos().relative(shaft)).getBlock() instanceof HandQuernBlock;
    }

    /**
     * Its way and speed in words: "Forward · 60 rpm", or Auto with the way it goes now - and while it does not turn
     * ({@link #turning}: out of power, held by redstone, or stalled), its way and "stopped", where its gear's rpm read as
     * though it ran.
     */
    public static Component turnLine(MotorBlockEntity motor) {
        MotorDrive.Turn turn = Motors.turn(motor);
        int sense = Motors.drawnSense(motor);
        Component way = Component.translatable(sense < 0 ? "gui.nooktech.motor.reverse_short" : "gui.nooktech.motor.forward_short");
        Component setting = turn == MotorDrive.Turn.AUTO ? Component.translatable("gui.nooktech.motor.auto", way) : way;
        if (!turning(motor)) {
            return Component.translatable("gui.nooktech.motor.turn_stopped", setting);
        }
        return Component.translatable("gui.nooktech.motor.turn", setting, Spin.rpm(Motors.speed(motor)));
    }
}

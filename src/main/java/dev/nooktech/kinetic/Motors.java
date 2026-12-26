package dev.nooktech.kinetic;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecStartupConfig;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.mixin.MachineBlockEntityAccess;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.MachineUpgrades;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.NookworksConfig;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.MotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A Nookworks Motor as the add-on turns it: how fast (its speed gear, fitted in the screen the add-on gives it), which way
 * ({@link MotorDrive}), and whether it is trying to turn at all.
 */
public final class Motors {
    private Motors() {}

    public static Direction facing(MotorBlockEntity motor) {
        return motor.getBlockState().getValue(MotorBlock.FACING);
    }

    /** The speed gear fitted in it, or empty. */
    public static ItemStack gear(MotorBlockEntity motor) {
        MachineUpgrades fitted = motor.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        return fitted == null ? ItemStack.EMPTY : fitted.part();
    }

    /**
     * Its speed in half Motor turns (kinetic.Spin's number): its gear's in a Motor (Upgrades#MOTOR_SPEED: x1.5, x2, x3,
     * x4 - 3, 4, 6, 8), or {@link Spin#BARE} with none, or with machine upgrades switched off.
     */
    public static int speed(MotorBlockEntity motor) {
        if (!TecStartupConfig.machineUpgrades()) {
            return Spin.BARE;
        }
        SpeedGear gear = SpeedGear.of(gear(motor));
        return gear == null ? Spin.BARE : Math.max(1, (int) Math.round(Upgrades.motorGear(gear).speed() * Spin.BARE));
    }

    /**
     * How many times it turns each machine it drives at its turn in {@code gameTime} at {@code speed} (half turns): half
     * of it, an odd half carried to its next turn - so x1.5 turns them once, then twice. Its turns come every ten ticks
     * (Nookworks' Motor), so the half is carried by the Motor ({@link MotorDrive}), not read off the game time's parity:
     * that never changed between its turns, and a gold gear turned its machines x1 or x2, never x1.5. Asked once for
     * each machine it turns in one tick, it counts that tick once.
     */
    public static int turns(MotorBlockEntity motor, int speed, long gameTime) {
        if (speed % Spin.BARE == 0) {
            return speed / Spin.BARE;
        }
        return drive(motor).turnsAt(speed, gameTime);
    }

    /** What it keeps of its turning (made as first asked). */
    public static MotorDrive drive(MotorBlockEntity motor) {
        return motor.getData(TecAttachments.MOTOR_DRIVE.get());
    }

    /** What it keeps of its turning, without making it: null where nothing was ever kept. */
    public static @Nullable MotorDrive driveOrNull(MotorBlockEntity motor) {
        return motor.getExistingDataOrNull(TecAttachments.MOTOR_DRIVE.get());
    }

    public static MotorDrive.Turn turn(MotorBlockEntity motor) {
        MotorDrive drive = driveOrNull(motor);
        return drive == null ? MotorDrive.Turn.AUTO : drive.turn();
    }

    /**
     * The way it turns as set, where it is fixed: +1 forward, -1 reversed - Auto as settled - or 0 for Auto not settled
     * yet (it takes the way what it drives wants).
     */
    public static int fixedSense(MotorBlockEntity motor) {
        MotorDrive drive = driveOrNull(motor);
        if (drive == null) {
            return 0;
        }
        return switch (drive.turn()) {
            case FORWARD -> 1;
            case REVERSE -> -1;
            case AUTO -> drive.resolved;
        };
    }

    /**
     * Settles an Auto Motor on the way {@code sense} (kinetic.Kinetics, the first time it drives a run or turns with
     * others), keeping what it settled on: its own facing, and {@code belt}, the belt it drives the run at (null for none:
     * it turns with other Motors only).
     */
    static void settle(MotorBlockEntity motor, int sense, @Nullable ConveyorBeltBlockEntity belt) {
        MotorDrive drive = drive(motor);
        if (drive.turn() != MotorDrive.Turn.AUTO) {
            return;
        }
        boolean way = drive.resolved != sense;
        drive.resolved = sense;
        boolean on = drive.settledOn(facing(motor), belt == null ? null : belt.getBlockPos(), belt == null ? null : belt.facing());
        if (way || on) {
            motor.setChanged();
        }
        if (way) {
            motor.syncData(TecAttachments.MOTOR_DRIVE.get());
        }
    }

    /** Settled, the place of the belt it drove the run at then; null for none, or not settled. */
    static @Nullable BlockPos settledBelt(MotorBlockEntity motor) {
        MotorDrive drive = driveOrNull(motor);
        return drive == null || drive.resolved == 0 ? null : drive.settledBelt;
    }

    /**
     * Before an Auto Motor that has settled is reckoned (kinetic.Kinetics): {@code belt} is the belt it drives a run at
     * now - the one it settled on where it still does, else the nearest - or null for none. Where what it settled on no
     * longer stands as it did, it forgets its way and settles anew this tick: it faces another way (turned with the
     * Wrench), or the belt is laid another way (turned round, or taken up and laid again) or is another belt. Driving no
     * belt, it keeps its way: one taken up to be laid again is not there for a while. Settled with other Motors and no run,
     * and now driving one, it settles anew too: another Motor that keeps its way gives it that way again, and alone it
     * runs the belt as it was laid. One settled before it kept what on (a save from before) takes the belt it drives,
     * once it drives one, as what it settled on and keeps its way, so its runs carry on as they did - a Reversing Gear set
     * in after it settled still sending its run back; not before, so a belt whose chunk is not loaded yet when it is first
     * reckoned is not taken for another later.
     */
    static void recheck(MotorBlockEntity motor, @Nullable ConveyorBeltBlockEntity belt) {
        MotorDrive drive = driveOrNull(motor);
        if (drive == null || drive.turn() != MotorDrive.Turn.AUTO || drive.resolved == 0) {
            return;
        }
        Direction facing = facing(motor);
        BlockPos at = belt == null ? null : belt.getBlockPos();
        Direction laid = belt == null ? null : belt.facing();
        if (drive.settledFacing == null) {
            if (belt != null) {
                drive.settledOn(facing, at, laid);
                motor.setChanged();
            }
            return;
        }
        boolean same = drive.settledFacing == facing
                && (belt == null || at.equals(drive.settledBelt) && laid == drive.settledBeltFacing);
        if (!same) {
            drive.unsettle();
            motor.setChanged();
            motor.syncData(TecAttachments.MOTOR_DRIVE.get());
        }
    }

    /** Sets the way it turns (its screen's button); set to Auto, it settles anew. */
    public static void setTurn(MotorBlockEntity motor, MotorDrive.Turn turn) {
        MotorDrive drive = drive(motor);
        if (drive.turn() != turn) {
            drive.setTurn(turn);
            motor.setChanged();
            motor.syncData(TecAttachments.MOTOR_DRIVE.get());
        }
    }

    /**
     * Whether it is trying to turn: its redstone mode lets it and it has power in store for a working tick ({@link #canPay}).
     * A Motor that is not is let go in the reckoning - it freewheels, turned by nothing and turning nothing - so a dead one
     * never holds the others up. Run dry, a Motor keeps the few FE short of a tick, which it never spends: counted by
     * any power at all, it went on claiming its belt from a live Motor's line, and its line said it turned (U3-2).
     */
    public static boolean active(MotorBlockEntity motor) {
        return canPay(motor) && ((MachineBlockEntityAccess) motor).nooktech$redstoneAllows();
    }

    /**
     * Whether {@code motor} has power for a working tick of one machine, as its own gear has it priced: a tick of its turn,
     * as Nookworks' Motor pays it (the turn's power shared among its whole ticks: at a third of the time 67 FE, where the
     * 61 asked here before counted a Motor that could not pay as turning).
     */
    public static boolean canPay(MotorBlockEntity motor) {
        BlockEntity before = MachineContext.push(motor);
        try {
            return motor.energyStored() > 0 && motor.energyStored()
                    >= Math.ceil(MachineTuning.workEnergyExact(MotorBlockEntity.FE_PER_TICK, MotorBlockEntity.TICKS_PER_TURN));
        } finally {
            MachineContext.pop(before);
        }
    }

    /**
     * What a Motor's screen says it draws for each machine it turns that has work, through a gear whose energy column is
     * {@code gearEnergy}: a tick of its turn as it pays it ({@link #canPay}) - by the server's energyUse and workTime, the
     * turn's power shared among its whole ticks. Worked out from the settings themselves, so it is the same whether or
     * not a machine is being worked out. The screen showed Nookworks' figure as made, 20, where a Motor paid 40 at twice
     * the energyUse and 67 at a third of the time (the self-review of 2026-12-27).
     */
    public static double workDraw(double gearEnergy) {
        double time = MachineTuning.factor(NookworksConfig.MACHINE_TIME);
        return MachineTuning.workEnergyExact(MotorBlockEntity.FE_PER_TICK, MachineTuning.factor(NookworksConfig.MACHINE_ENERGY), time)
                * MachineTuning.evened(MotorBlockEntity.TICKS_PER_TURN, time) * gearEnergy;
    }

    /** What its screen says it draws turning nothing: by energyUse alone, as Nookworks' Motor pays it (it has no length for workTime to change). */
    public static double idleDraw(double gearEnergy) {
        return MotorBlockEntity.IDLE_FE_PER_TICK * MachineTuning.factor(NookworksConfig.MACHINE_ENERGY) * gearEnergy;
    }

    /** Records what it turns now, telling the client where it changed: its sense (+1 forward) and its speed. */
    static void turning(MotorBlockEntity motor, int sense, int speed) {
        MotorDrive drive = driveOrNull(motor);
        if (drive == null && sense == 1 && speed == Spin.BARE) {
            return; // as a Motor with nothing kept draws itself
        }
        drive = drive(motor);
        if (drive.sense != sense || drive.speed != speed) {
            drive.sense = sense;
            drive.speed = speed;
            motor.syncData(TecAttachments.MOTOR_DRIVE.get());
        }
    }

    /** Its sense to draw: +1 forward, -1 reversed, as last worked out (on the client, as last sent). */
    public static int drawnSense(MotorBlockEntity motor) {
        MotorDrive drive = driveOrNull(motor);
        return drive == null ? 1 : drive.sense;
    }

    /** Its speed to draw, as last worked out (half turns). */
    public static int drawnSpeed(MotorBlockEntity motor) {
        MotorDrive drive = driveOrNull(motor);
        return drive == null ? Spin.BARE : Math.max(1, drive.speed);
    }
}

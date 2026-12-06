package dev.nooktech.automation;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Block Breaker's and the Block Placer's base: the block in front of it, and how redstone sets it working. Set to
 * work "with a signal" it works once for each pulse, as a dispenser fires once for each (a lever held on works it once,
 * a clock as often as it ticks); set to work always, or without a signal, it works on and on while its mode lets it, as
 * Nookworks' machines run. A pulse that finds nothing to do (nothing in front, nothing to place) is spent, so a block
 * that turns up later is not worked by a pulse long gone.
 */
public abstract class FrontMachineBlockEntity extends TecMachineBlockEntity {
    /** Whether it had a signal last tick, for a pulse's rising edge. */
    private boolean powered;
    /** A pulse come and its work not yet done. */
    private boolean pulse;

    protected FrontMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int capacity, int maxInsert) {
        super(type, pos, state, slots, capacity, maxInsert, 0);
    }

    /** Which way its front faces. */
    public Direction front() {
        return TecMachineBlock.front(this.getBlockState());
    }

    /** The place in front of it, where it works. */
    public BlockPos target() {
        return this.worldPosition.relative(this.front());
    }

    /** Whether it works once a pulse: its redstone mode set to work with a signal. */
    public boolean onPulse() {
        return this.redstone == RedstoneMode.WITH_SIGNAL;
    }

    /** Reads its signal this tick: a signal come on, to a machine worked by pulses, is one job owed. */
    protected void readSignal(Level level) {
        boolean now = level.hasNeighborSignal(this.worldPosition);
        if (now && !this.powered && this.onPulse()) {
            this.pulse = true;
        }
        if (now != this.powered) {
            this.powered = now;
            this.setChanged();
        }
    }

    /** Whether it may work now: a pulse owed, or its redstone mode letting it. */
    protected boolean mayWork() {
        return this.onPulse() ? this.pulse : this.redstoneAllows();
    }

    /**
     * Worked by pulses, it is waiting between them, not stopped: what it broke goes out between pulses as ever. Else
     * held while its redstone mode stops it, as Nookworks' machines are (its next db2bc0ab).
     */
    @Override
    protected boolean holdsOutput() {
        return !this.onPulse() && super.holdsOutput();
    }

    /** The pulse it was working on is done with: its job done, or nothing there to do. */
    protected void spend() {
        if (this.pulse) {
            this.pulse = false;
            this.setChanged();
        }
    }

    /** What it says while it may not work: waiting for a pulse, or stopped by redstone. */
    protected TecStatus waiting() {
        return this.onPulse() ? TecStatus.WAITING_PULSE : TecStatus.REDSTONE;
    }

    /** Its mode changed, a pulse owed under the old one is forgotten. */
    @Override
    public void setRedstoneMode(RedstoneMode mode) {
        super.setRedstoneMode(mode);
        this.pulse = false;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("was_powered", this.powered);
        output.putBoolean("pulse_owed", this.pulse);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.powered = input.getBooleanOr("was_powered", false);
        this.pulse = input.getBooleanOr("pulse_owed", false);
    }
}

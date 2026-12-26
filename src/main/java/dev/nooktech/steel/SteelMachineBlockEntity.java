package dev.nooktech.steel;

import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The steelworks' powered machines (the Sinter Machine, the Converter, the Arc Furnace): one job at a time, made faster as
 * the add-on's machines are - a speed gear in its fitting where something turns (the Converter's blower), the power
 * setting where it is heat (the Sinter Machine's burners, the Arc Furnace's arc) - and its results into the container
 * below, as Nookworks' machines hand theirs out ({@link OutputBuffer}). A job's inputs are taken when it is done, and only
 * if its results have room, so nothing goes in that comes out nowhere. A job done is heard and seen at the machine
 * ({@link #finished}): the Converter's blow dying away, the Arc Furnace's melt breaking off in sparks.
 */
public abstract class SteelMachineBlockEntity extends TecMachineBlockEntity {
    public static final int CAPACITY = 40_000;
    /**
     * The fewest ticks between two jobs heard and seen done ({@link #finished}): at x16, or under a fast server's machine
     * time, a machine finishes every few ticks, and each finish heard would run on into a drone over its work sound. Two
     * seconds is about the longest of the finishing sounds, the Arc Furnace's.
     */
    public static final int FINISH_GAP = 40;
    protected final OutputBuffer output;
    private final int gearSlot;
    private double progress;
    /** The power setting's step (a heat machine's); 0 for x1. Saved. */
    private int power;
    /** The game time its last job was heard and seen done, or -1 for none since it was loaded. Not saved. */
    private long finishedAt = -1;

    protected SteelMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int firstResult, int results,
            int gearSlot, int fePerTick) {
        super(type, pos, state, slots, CAPACITY, fePerTick * 32 * 2, 0);
        this.output = new OutputBuffer(this.items, firstResult, results).heldWhile(this::holdsOutput);
        this.gearSlot = gearSlot;
    }

    /** Ungeared ticks a job takes, before the server's machine time. */
    protected abstract int ticks();

    /** Power a working tick draws at x1. */
    protected abstract int fePerTick();

    /** What one job makes now, or null for no job to do (nothing in, or missing something). */
    protected abstract List<ItemStack> results();

    /** Why it cannot start, when {@link #results} is null: the status to show. */
    protected TecStatus waiting() {
        return TecStatus.IDLE;
    }

    /**
     * Why a job that could be done is not worked on, besides its results' room below: the status to show, or null for
     * nothing in its way. The Arc Furnace's lava with no room in its tank.
     */
    protected @Nullable TecStatus stopped() {
        return null;
    }

    /** Takes a finished job's inputs. */
    protected abstract void consume(ServerLevel level);

    /**
     * A job done, heard and seen at the machine: its own sound and particles. Once for a tick however many jobs it
     * finished, and not again within {@link #FINISH_GAP} ticks. Nothing by default: the Sinter Machine's cake comes off
     * its grate quietly.
     */
    protected void finished(ServerLevel level, BlockPos pos) {}

    /** The game time its last job was heard and seen done, or -1 for none since it was loaded (for tests). */
    public long finishedAt() {
        return this.finishedAt;
    }

    /** Whether it is a heat machine, with the power setting, rather than a geared one. */
    protected boolean heated() {
        return this.gearSlot < 0;
    }

    public Upgrades.Factor factor() {
        if (this.heated()) {
            return Upgrades.power(this.power);
        }
        SpeedGear gear = SpeedGear.orNone(this.items.get(this.gearSlot));
        return new Upgrades.Factor(gear.speed(), gear.energy());
    }

    public int job() {
        return Math.max(1, MachineTuning.time(this.ticks()));
    }

    public double energyPerTick() {
        return MachineTuning.workEnergyExact(this.fePerTick(), this.ticks()) * this.factor().energy();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SteelMachineBlockEntity machine) {
        ServerLevel server = (ServerLevel) level;
        machine.output.flush(server, pos);
        machine.tick(server, pos);
        machine.showLamp(level, pos);
    }

    private void tick(ServerLevel level, BlockPos pos) {
        List<ItemStack> results = this.results();
        if (results == null) {
            this.progress = 0;
            TecStatus why = this.waiting();
            this.setStatus(why == TecStatus.IDLE ? this.tecIdleOrHeld(this.output) : why);
            return;
        }
        if (!this.output.fits(results)) {
            this.setStatus(this.tecOutputWaits());
            return;
        }
        TecStatus stopped = this.stopped();
        if (stopped != null) {
            this.setStatus(stopped);
            return;
        }
        if (!this.redstoneAllows()) {
            this.setStatus(TecStatus.REDSTONE);
            return;
        }
        double exact = this.energyPerTick();
        if (this.energyStored() < this.tickCost(exact)) {
            this.setStatus(TecStatus.NO_POWER);
            return;
        }
        this.payTick(exact);
        this.setStatus(TecStatus.RUNNING);
        this.progress += this.factor().speed();
        int job = this.job();
        boolean done = false;
        while (this.progress >= job) {
            List<ItemStack> now = this.results();
            if (now == null || !this.output.fits(now) || this.stopped() != null) {
                break;
            }
            this.progress -= job;
            this.consume(level);
            now.forEach(this.output::store);
            done = true;
        }
        if (done && (this.finishedAt < 0 || level.getGameTime() - this.finishedAt >= FINISH_GAP)) {
            this.finishedAt = level.getGameTime();
            this.finished(level, pos);
        }
        this.progress = Math.min(this.progress, job);
        this.output.flush(level, pos);
        this.setChanged();
    }

    @Override
    public int powerStep() {
        return this.power;
    }

    @Override
    public void setPowerStep(int step) {
        if (this.heated()) {
            this.power = Math.clamp(step, 0, Upgrades.POWER_SPEED.length - 1);
            this.setChanged();
        }
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    @Override
    public int guiProgress() {
        return (int) Math.min(this.progress, this.job());
    }

    @Override
    public int guiProgressMax() {
        return this.job();
    }

    /** Its status, and its gear or power setting, as Nookworks' upgraded machines read in Jade with the add-on. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        if (this.heated()) {
            Component power = Upgrades.powerLine(this.power);
            if (power != null) {
                lines.accept(power);
            }
        } else if (!this.items.get(this.gearSlot).isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.jade.fitted", this.items.get(this.gearSlot).getHoverName()).withColor(TecText.QUIET));
        }
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && this.output.isResult(slot);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("progress", this.progress);
        output.putInt("power", this.power);
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = Math.max(0, input.getDoubleOr("progress", 0));
        this.power = Math.clamp(input.getIntOr("power", 0), 0, Upgrades.POWER_SPEED.length - 1);
        this.output.load(input);
    }
}

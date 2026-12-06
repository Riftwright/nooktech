package dev.nooktech.upgrade;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import dev.nookworks.machine.MachineInfo;
import dev.nookworks.machine.PlanterBlockEntity;
import dev.nookworks.poster.PrintingPressBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * How many ticks each job of a geared Nookworks machine takes (mixin.MachineTuningMixin): its job's ticks over its speed,
 * whole ticks, the fraction carried from one job to the next - so on average it works at exactly its gear's pace, x2 to
 * x16 as its tooltip and JEI say, and pays a job's power for it (the self-check of 2026-11-28: each job rounded on its
 * own, a Stone Maker's 20 ticks took 3 at x8 and 1 at x16 - x6.7 and x20 - and a Crusher's 60 took 4 at x16, x15).
 * <p>
 * A job's length is chosen at its first working tick, as its tick asks Nookworks' {@code MachineTuning.time} - only its
 * own tick chooses (MachineContext#ticking): its screen and Jade are told the length chosen - and held until its
 * progress is back at 0 after one of its ticks (done, or given up: {@link #ticked}), so the job ends by the length its
 * screen's bar showed. Its gear changed, or a job of another length (a Recycler's next recipe), it is chosen again. What
 * is carried is not saved: a reload costs a job at most a tick.
 * <p>
 * A gear fitted, changed or taken out with a job under way keeps the job's share of its work ({@link #changing}): its
 * ticks worked scaled by its job's length before and after, as its screen's bar shows them, the fraction of a tick kept
 * for the next change (the review of 2026-12-05: counted on as they were, a job at 50 of 60 ticks finished at once at x16,
 * and one all but done at x16 fell back with the gear taken out).
 * <p>
 * Nookworks' Planter has no job: its beat is its speed's own share of each tick (mixin.PlanterPaceMixin), so it is told
 * its beat's length here only for its figures.
 */
public final class GearPace {
    /** Each machine's pace, kept while it is loaded. Its tick and its screen are the server thread's. */
    private static final Map<BlockEntity, Pace> PACES = Collections.synchronizedMap(new WeakHashMap<>());

    private static final class Pace {
        /** The exact length of a job of the kind under way, in ticks; NaN before the first. */
        double exact = Double.NaN;
        /** What the jobs before came short of their exact length, 0 to under a tick: added to the next. */
        double carry;
        /** The job under way's length in ticks, chosen at its first working tick; 0 between jobs. */
        int length;
        /** What its ticks worked came to over a whole number at its last change of gear, 0 to under 1; 0 between jobs. */
        double partial;
    }

    private GearPace() {}

    /**
     * The ticks a job of {@code ticks} (Nookworks' own, its workTime setting applied) takes in {@code machine}, working
     * {@code speed} times its pace: the length chosen for the job under way, or with none chosen the one its next job
     * would take.
     */
    public static int ticks(BlockEntity machine, int ticks, double speed) {
        double exact = ticks / speed;
        if (machine instanceof PlanterBlockEntity) {
            return next(exact, 0);
        }
        Pace pace = PACES.computeIfAbsent(machine, m -> new Pace());
        boolean ticking = MachineContext.ticking();
        if (pace.exact != exact) {
            if (!ticking) {
                return next(exact, pace.carry); // its screen asking of another job's length: as its next would go
            }
            pace.exact = exact;
            pace.length = 0; // another gear, or another job's length: chosen again
        }
        if (pace.length == 0 && ticking) {
            pace.length = next(exact, pace.carry);
            // never under a tick: a job shorter than one (none of Nookworks' at x16) carries nothing on
            pace.carry = Math.max(0, exact + pace.carry - pace.length);
        }
        return pace.length > 0 ? pace.length : next(exact, pace.carry);
    }

    /**
     * How many beats of {@code interval} ticks a machine working {@code speed} times its pace has in tick {@code tick}
     * (its game time, offset by its own phase): its speed's share of a tick, beat by beat, so over any run of ticks it has
     * exactly its pace's - x16 on a 10-tick beat, eight beats in five ticks, one or two each. Nookworks' Planter's beat
     * (mixin.PlanterPaceMixin). Public for tests.
     */
    public static int beats(long tick, int interval, double speed) {
        double each = speed / Math.max(1, interval);
        return (int) Math.max(0, Math.floor((tick + 1) * each) - Math.floor(tick * each));
    }

    /** A job's whole ticks, {@code exact} with {@code carry} added, rounded down: never under 1. */
    private static int next(double exact, double carry) {
        return Math.max(1, (int) Math.floor(exact + carry + 1e-9));
    }

    /** After {@code machine}'s tick: its progress back at 0, its job is done or given up, and the next chooses its length. */
    public static void ticked(BlockEntity machine) {
        Pace pace = PACES.get(machine);
        if (pace != null && (pace.length > 0 || pace.partial > 0) && progress(machine) <= 0) {
            pace.length = 0;
            pace.partial = 0;
        }
    }

    /**
     * Runs {@code change}, a change of {@code machine}'s gear (fitted, swapped, taken out), keeping a job under way at its
     * share of its work: its ticks worked, with the fraction kept from the change before, times its job's length after
     * over its length before - each as its screen's bar shows it (whole ticks, as the job will end) - the whole of it its
     * progress, the fraction kept. Its length never reached by the change: a job is finished only by working.
     */
    public static void changing(BlockEntity machine, Runnable change) {
        if (!(machine instanceof dev.nooktech.mixin.JobProgressAccess work) || machine.getLevel() == null || machine.getLevel().isClientSide()
                || work.nooktech$progress() <= 0) {
            change.run();
            return;
        }
        Pace pace = PACES.get(machine);
        double worked = work.nooktech$progress() + (pace == null ? 0 : pace.partial);
        int before = jobLength(machine);
        change.run();
        int after = jobLength(machine);
        if (before <= 0 || after <= 0 || before == after) {
            return;
        }
        double now = Math.min(worked * after / before, after - 1);
        int whole = (int) Math.floor(now + 1e-9);
        work.nooktech$setProgress(Math.max(0, whole));
        PACES.computeIfAbsent(machine, m -> new Pace()).partial = Math.max(0, now - whole);
        machine.setChanged();
    }

    /** The length of {@code machine}'s job as its screen's bar shows it, with what is fitted now: 0 for one that tells none. */
    private static int jobLength(BlockEntity machine) {
        int[] length = {0};
        MachineContext.run(machine, () -> length[0] = machine instanceof PrintingPressBlockEntity
                ? dev.nookworks.machine.MachineTuning.time(PrintingPressBlockEntity.TICKS)
                // the Water Pump tells no screen of Nookworks' its bucket's length: its own figure, as its tick asks it
                : machine instanceof dev.nookworks.fluid.WaterPumpBlockEntity
                        ? dev.nookworks.machine.MachineTuning.time(dev.nookworks.fluid.WaterPumpBlockEntity.TICKS)
                : machine instanceof MachineInfo info ? info.guiProgressMax() : 0);
        return length[0];
    }

    /** How far {@code machine} is along its job, in ticks, as its screen reads it: 0 for one that tells none. */
    private static int progress(BlockEntity machine) {
        if (machine instanceof PrintingPressBlockEntity press) {
            return press.progress();
        }
        if (machine instanceof dev.nookworks.fluid.WaterPumpBlockEntity) {
            return ((dev.nooktech.mixin.JobProgressAccess) machine).nooktech$progress();
        }
        return machine instanceof MachineInfo info ? info.guiProgress() : 0;
    }
}

package dev.nooktech.upgrade;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The Nookworks machine being worked out on this thread, while it ticks or its screen's numbers are read: Nookworks
 * asks {@code MachineTuning.time} and {@code workEnergy} by a job's base figures alone, so the machine they are for is
 * kept here for the scaling (mixin.MachineTuningMixin). Set only round an upgradable machine (Upgrades.kindOf).
 */
public final class MachineContext {
    private static final ThreadLocal<BlockEntity> CURRENT = new ThreadLocal<>();
    /**
     * The machine whose own tick this is (BoundTickingBlockEntityMixin), as against its screen or Jade asking for its
     * figures: a geared job's length is chosen only by its tick (GearPace).
     */
    private static final ThreadLocal<BlockEntity> TICKING = new ThreadLocal<>();

    /** The machine now being worked out, or null. */
    public static @Nullable BlockEntity current() {
        return CURRENT.get();
    }

    /** What the machine now being worked out is fitted with, or {@link Upgrades.Factor#NONE}. */
    public static Upgrades.Factor factor() {
        BlockEntity machine = CURRENT.get();
        return machine == null ? Upgrades.Factor.NONE : Upgrades.factor(machine);
    }

    /** Runs {@code work} with {@code machine} as the one worked out, putting back whatever was before. */
    public static void run(BlockEntity machine, Runnable work) {
        BlockEntity before = push(machine);
        try {
            work.run();
        } finally {
            pop(before);
        }
    }

    /** Makes {@code machine} the one worked out; returns the one before, for {@link #pop}. */
    public static @Nullable BlockEntity push(BlockEntity machine) {
        BlockEntity before = CURRENT.get();
        CURRENT.set(machine);
        return before;
    }

    /** Puts back {@code before}, as {@link #push} gave it. */
    public static void pop(@Nullable BlockEntity before) {
        if (before == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(before);
        }
    }

    /** Whether the machine now worked out is ticking (its own tick, not a screen or Jade asking of it). */
    public static boolean ticking() {
        BlockEntity machine = CURRENT.get();
        return machine != null && machine == TICKING.get();
    }

    /** Runs {@code tick}, the tick of {@code machine}, with it as the one worked out and ticking; what was before put back. */
    public static void tick(BlockEntity machine, Runnable tick) {
        BlockEntity before = push(machine);
        BlockEntity tickingBefore = TICKING.get();
        TICKING.set(machine);
        try {
            tick.run();
        } finally {
            if (tickingBefore == null) {
                TICKING.remove();
            } else {
                TICKING.set(tickingBefore);
            }
            pop(before);
        }
    }

    private MachineContext() {}
}

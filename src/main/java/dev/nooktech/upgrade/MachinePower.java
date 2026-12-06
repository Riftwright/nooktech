package dev.nooktech.upgrade;

import dev.nooktech.mixin.JobProgressAccess;
import dev.nooktech.registry.TecAttachments;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The power setting the add-on gives Nookworks' Electric Furnace, Sealed Retort and Vacuum Distiller, set from their
 * screen's slider (mixin.MachineMenuMixin). A job under way keeps its share of its work across the change, as the
 * add-on's own Auto Brewer, Dye Works and Tar Still keep theirs: its ticks worked are scaled by the speeds before and
 * after (rounded down). Counted on as they were, a job begun at x1 finished at once at x16, for a fraction of the power
 * (r1 subagent review); the other way, one all but done fell back.
 */
public final class MachinePower {
    private MachinePower() {}

    /** Sets {@code machine}'s power step to {@code step}, its job under way kept at the same share. */
    public static void set(BlockEntity machine, int step) {
        MachineUpgrades upgrades = machine.getData(TecAttachments.UPGRADES.get());
        double before = Upgrades.power(upgrades.power()).speed();
        upgrades.setPower(step);
        double after = Upgrades.power(upgrades.power()).speed();
        if (before != after && machine instanceof JobProgressAccess work) {
            work.nooktech$setProgress((int) (work.nooktech$progress() * before / after));
        }
        machine.setChanged();
    }
}

package dev.nooktech.upgrade;

import dev.nooktech.registry.TecAttachments;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A heat machine's power setting, as its screen's menu sends it from the server: read live, set only by the buttons. */
public final class PowerDataSlot extends DataSlot {
    private final BlockEntity machine;

    public PowerDataSlot(BlockEntity machine) {
        this.machine = machine;
    }

    @Override
    public int get() {
        MachineUpgrades fitted = this.machine.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        return fitted == null ? 0 : fitted.power();
    }

    @Override
    public void set(int value) {}
}

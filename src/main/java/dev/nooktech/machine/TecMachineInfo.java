package dev.nooktech.machine;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nookworks.machine.RedstoneMode;
import net.minecraft.world.Container;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** One of the add-on's machines, as its screen sees it: implemented by its block entity. */
public interface TecMachineInfo {
    /** Which layout its screen uses. */
    TecLayout layout();

    /** The container whose slots, in order, are the layout's. */
    Container slots();

    int guiEnergy();

    int guiEnergyCapacity();

    /** FE a tick it uses while it works, or makes, or (a battery) moves: negative for out. */
    int guiEnergyRate();

    default int guiProgress() {
        return 0;
    }

    default int guiProgressMax() {
        return 0;
    }

    /** One more figure its screen's status detail may want, as Nookworks' guiExtra: the Enchanter's mB for its next job. */
    default int guiExtra() {
        return 0;
    }

    /** The enchanting level its next job works at, as a table's choice shows it (the Enchanter's); 0 for none. */
    default int guiLevel() {
        return 0;
    }

    /**
     * Its power setting's step, 0 for x1, on a machine whose layout has one (TecLayout#powerSetting): as Nookworks' heat
     * machines have with the add-on, faster at more power by the same table (Upgrades.power).
     */
    default int powerStep() {
        return 0;
    }

    /** Sets its power setting's step, from its screen's slider. */
    default void setPowerStep(int step) {}

    /** Its tanks, in the order its layout places them. */
    default List<TecTank> guiTanks() {
        return List.of();
    }

    /**
     * The tank behind gauge {@code index} ({@link #guiTanks()}' order), itself and not a side of it: its screen's Liquid
     * tab fills a bucket or bottle from it, or pours one into it where the gauge shows it flowing in (TecTanks), by hand
     * past the rules that keep a pipe one way, as on Nookworks' screens. Null where there is none.
     */
    default @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return null;
    }

    /**
     * A button of its own on its screen pressed (one of the menu's ids it does not handle itself: the Power Meter's
     * comparator scale): whether it was the machine's.
     */
    default boolean pressed(int id) {
        return false;
    }

    TecStatus machineStatus();

    RedstoneMode redstoneMode();

    void setRedstoneMode(RedstoneMode mode);

    /** A tank on the screen: what it holds, how much, of how much. */
    record TecTank(TankKind kind, int amount, int capacity) {}
}

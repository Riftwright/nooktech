package dev.nooktech.upgrade;

import org.jspecify.annotations.Nullable;

/**
 * A Nookworks machine's menu with the add-on's part in it (mixin.MachineMenuMixin): the slot a gear or electrode goes in,
 * or the power setting's step, whichever the machine takes.
 */
public interface UpgradeMenu {
    /** Button ids the power slider sends: this, plus the step. */
    int POWER_BUTTON = 100;
    /** The button id a Planter's tilling button sends: on to off, off to on ({@link PlanterTilling}). */
    int TILL_BUTTON = 110;

    /** What the machine takes, or null for nothing. */
    Upgrades.@Nullable Kind nooktech$kind();

    /** The index of the upgrade's slot in the menu, or -1. */
    int nooktech$upgradeSlot();

    /** The power setting's step, 0 for x1 (as the server last said, or as the client has just set it). */
    int nooktech$power();

    /**
     * On the client, the step the player has just chosen, shown at once: the server's word on it comes a round trip
     * later, and a slider showing the old step until then jumped back under the pointer. Nothing on the server.
     */
    default void nooktech$predictPower(int step) {}

    /** Whether this is a Planter's menu with the tilling setting in it. */
    default boolean nooktech$tills() {
        return false;
    }

    /** Whether the Planter is set to till (as the server last said, or as the client has just set it). */
    default boolean nooktech$tilling() {
        return false;
    }

    /** On the client, the setting the player has just chosen, shown at once as {@link #nooktech$predictPower}. */
    default void nooktech$predictTilling(boolean on) {}
}

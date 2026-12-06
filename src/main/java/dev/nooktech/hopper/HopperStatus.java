package dev.nooktech.hopper;

import java.util.Locale;

import dev.nookworks.machine.MachineStatus;

/** What a Long Hopper's intake last found, for its screen's status line. */
public enum HopperStatus {
    /** Sending, or something it sent still on its way. */
    RUNNING(MachineStatus.Tone.GOOD),
    /** Nothing to send, and nothing on its way. */
    IDLE(MachineStatus.Tone.QUIET),
    /**
     * No outlet on its line: amber, as every "join it to" of both mods - red is kept for no power and what is not built
     * (r21 review, L-famgui-9).
     */
    NO_OUTLET(MachineStatus.Tone.WARN),
    /** No outlet on its line, but one beside it pointing its nozzle into it: set the wrong way round. */
    OUTLET_FACES_BACK(MachineStatus.Tone.WARN),
    /** Every outlet full, or stopped. */
    FULL(MachineStatus.Tone.WARN),
    /** Its redstone mode holds it. */
    REDSTONE(MachineStatus.Tone.QUIET),
    /** As much on its way as a line carries at once: it waits for some to arrive. */
    JAMMED(MachineStatus.Tone.WARN);

    public final MachineStatus.Tone tone;

    HopperStatus(MachineStatus.Tone tone) {
        this.tone = tone;
    }

    public String translationKey() {
        return "gui.nooktech.long_hopper.status." + this.name().toLowerCase(Locale.ROOT);
    }

    public static HopperStatus byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : IDLE;
    }
}

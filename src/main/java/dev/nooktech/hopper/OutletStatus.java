package dev.nooktech.hopper;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import dev.nookworks.machine.MachineStatus;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * What a Long Hopper outlet can do as it stands, for its screen's status line and its Jade line: where what reaches it
 * goes, or what keeps it from going - the first thing wrong, in the order a player would put it right (set it the right
 * way round on its line, then see to what is before it).
 */
public enum OutletStatus {
    /** On its line, and what is before its nozzle takes items: it fills that (its name in the line). */
    FILLS(MachineStatus.Tone.GOOD),
    /** On its line, open floor or a Conveyor Belt before its nozzle: it sets what reaches it down there. */
    SETS_DOWN(MachineStatus.Tone.GOOD),
    /** What it fills has no room. */
    FULL(MachineStatus.Tone.WARN),
    /** What it set down lies piled before it: it waits for that to be taken away. */
    CROWDED(MachineStatus.Tone.WARN),
    /** What it set down on the Conveyor Belt before it lies piled at the end of the belt's run: it waits for that to go. */
    BELT_BACKED_UP(MachineStatus.Tone.WARN),
    /**
     * A rail before its nozzle with no cart on it that takes items, or one a block or more below where what it let go
     * would land (Nookworks' MachineIO#railBelow): it lets nothing onto the rail, what reaches it waiting in its line for
     * the next cart, which it fills (r24 review: it said in red that nothing took items).
     */
    WAITS_FOR_CART(MachineStatus.Tone.QUIET),
    /** Its redstone mode holds it: an intake passes it over. */
    STOPPED(MachineStatus.Tone.QUIET),
    /** Nothing before its nozzle takes items, and no floor or belt there to set them down on. */
    NO_TARGET(MachineStatus.Tone.BAD),
    /** Its back is on no line: no intake's walk reaches it. */
    NOT_JOINED(MachineStatus.Tone.WARN),
    /** Its nozzle points into a pipe or an intake: set the wrong way round. */
    FACES_BACK(MachineStatus.Tone.BAD);

    public final MachineStatus.Tone tone;

    OutletStatus(MachineStatus.Tone tone) {
        this.tone = tone;
    }

    /** Its line's key: a stopped one says it as Nookworks' machines do. */
    public String translationKey() {
        return this == STOPPED ? MachineStatus.REDSTONE.translationKey() : "gui.nooktech.outlet.status." + this.name().toLowerCase(Locale.ROOT);
    }

    /** The key of what more its line has to say on hover - what to do about it - or null when it has nothing more. */
    public @Nullable String detailKey() {
        return switch (this) {
            case FILLS, SETS_DOWN, STOPPED -> null;
            default -> this.translationKey() + ".detail";
        };
    }

    /** Its line; {@code target} the name of what it fills, for {@link #FILLS}. */
    public MutableComponent line(Component target) {
        return this == FILLS ? Component.translatable(this.translationKey(), target) : Component.translatable(this.translationKey());
    }

    public static OutletStatus byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : NOT_JOINED;
    }
}

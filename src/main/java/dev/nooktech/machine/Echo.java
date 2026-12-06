package dev.nooktech.machine;

import java.util.ArrayList;
import java.util.List;

/**
 * A screen's account of what it sent the server and heard back, for a screen that shows a change at once and sends the
 * whole of what it sets (the Powered Loom's design, the Monitor Controller's settings): what comes back - over its menu,
 * or its block's update - a tick or so later is matched with the sends before it, and one not sent from here is another
 * player's change (or the server's own), shown as it comes. A send never heard back within {@link #ANSWER_WAIT} was taken
 * with no change the server could show - two sends in one of its ticks, the second undoing the first, or a value it
 * already had once it was put right - and what the server holds is shown (the review of 2026-12-05: such a send was left
 * waiting and took another player's same change for its answer, and the Monitor's screen never heard another's change
 * at all - its next click sent back the settings it was opened with, over theirs).
 */
public final class Echo<T> {
    /** How long a send may go unheard: 3 s. */
    public static final int ANSWER_WAIT = 60;

    private record Sent<T>(T value, int at) {}

    private final List<Sent<T>> pending = new ArrayList<>();
    private T heard;
    private int age;

    public Echo(T heard) {
        this.heard = heard;
    }

    /** {@code value} sent to the server. */
    public void sent(T value) {
        this.pending.add(new Sent<>(value, this.age));
    }

    /** A tick of the screen, the server's value {@code now}, the screen showing {@code shown}: what it should show. */
    public T tick(T now, T shown) {
        this.age++;
        if (!now.equals(this.heard)) {
            this.heard = now;
            int at = -1;
            for (int i = 0; i < this.pending.size() && at < 0; i++) {
                at = this.pending.get(i).value().equals(now) ? i : -1;
            }
            if (at >= 0) {
                this.pending.subList(0, at + 1).clear();
            } else if (!now.equals(shown)) {
                this.pending.clear();
                return now; // changed by another player, or not taken as sent
            }
        }
        this.pending.removeIf(sent -> this.age - sent.at() > ANSWER_WAIT);
        return this.pending.isEmpty() ? this.heard : shown;
    }

    /** How many sends wait to be heard back (for tests). */
    public int waiting() {
        return this.pending.size();
    }
}

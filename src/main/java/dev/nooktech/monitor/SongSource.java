package dev.nooktech.monitor;

import org.jspecify.annotations.Nullable;

/**
 * A block entity of the add-on's that plays a record's song as a jukebox does (the Tape Deck): what the Monitor's
 * visualizer reads of it, joined by Audio Cable or standing against the controller, where it reads a jukebox's own song
 * player.
 */
public interface SongSource {
    /** The sound event of the song playing, as its id's text; null while none plays. */
    @Nullable String playingSong();

    /** The game time the song playing began. */
    long songStarted();
}

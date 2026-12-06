package dev.nooktech.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * How a terminal treats one container of its network: whether it is locked - left out of where the item list puts things
 * and takes them from, though still shown, and still filled by a stack dropped on its own tile - and its priorities, from
 * {@link #MIN} to {@link #MAX}: where items put into the list go first ({@code insert}), and where items taken out of it
 * come from first ({@code extract}), the highest first.
 */
public record StorageSettings(boolean locked, int insert, int extract) {
    public static final int MIN = -99;
    public static final int MAX = 99;
    public static final StorageSettings DEFAULT = new StorageSettings(false, 0, 0);

    /** A container's settings as a terminal saves them, by the container's key (StorageNetwork#key). */
    public record Saved(long key, StorageSettings settings) {
        public static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("pos").forGetter(Saved::key),
                Codec.BOOL.optionalFieldOf("locked", false).forGetter(saved -> saved.settings().locked()),
                Codec.INT.optionalFieldOf("insert", 0).forGetter(saved -> saved.settings().insert()),
                Codec.INT.optionalFieldOf("extract", 0).forGetter(saved -> saved.settings().extract()))
                .apply(i, (key, locked, insert, extract) -> new Saved(key, new StorageSettings(locked, clamp(insert), clamp(extract)))));
    }

    public static int clamp(int priority) {
        return Math.clamp(priority, MIN, MAX);
    }

    public StorageSettings withLocked(boolean locked) {
        return new StorageSettings(locked, this.insert, this.extract);
    }

    public StorageSettings withInsert(int insert) {
        return new StorageSettings(this.locked, clamp(insert), this.extract);
    }

    public StorageSettings withExtract(int extract) {
        return new StorageSettings(this.locked, this.insert, clamp(extract));
    }

    public boolean isDefault() {
        return this.equals(DEFAULT);
    }
}

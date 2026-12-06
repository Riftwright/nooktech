package dev.nooktech.quarry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Where each Large Quarry of a dimension digs, loaded or not: the cells chosen on its map, by its place. One walling off
 * liquid at its area's edge sets no cobblestone in another's area (LargeQuarryBlockEntity#anotherDigs): the loaded ones
 * are asked as they stand, the rest here - a finished one far off lets its chunks go, and one dug beside it walled its
 * pit with cobblestone pillars (the review of 2026-12-05). Kept as each chooses, is loaded, carried off or broken; one
 * found gone where it stood is forgotten. Server thread only.
 */
public final class LargeQuarryAreas extends SavedData {
    /** A Large Quarry's map: its cells' corner, their size, and which are chosen. */
    public record Area(int originX, int originZ, int size, BitSet chosen) {
        static final Codec<Area> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("x").forGetter(Area::originX),
                Codec.INT.fieldOf("z").forGetter(Area::originZ),
                Codec.INT.fieldOf("size").forGetter(Area::size),
                Codec.LONG_STREAM.xmap(longs -> BitSet.valueOf(longs.toArray()), bits -> Arrays.stream(bits.toLongArray()))
                        .fieldOf("chosen").forGetter(Area::chosen)
        ).apply(instance, Area::new));

        /** Whether ({@code x}, {@code z}) lies in a cell chosen. */
        public boolean contains(int x, int z) {
            int column = Math.floorDiv(x - this.originX, this.size);
            int row = Math.floorDiv(z - this.originZ, this.size);
            int side = LargeQuarryBlockEntity.SIDE;
            return column >= 0 && row >= 0 && column < side && row < side && this.chosen.get(row * side + column);
        }
    }

    private record Entry(long pos, Area area) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("pos").forGetter(Entry::pos),
                Area.CODEC.fieldOf("area").forGetter(Entry::area)
        ).apply(instance, Entry::new));
    }

    static final Codec<LargeQuarryAreas> CODEC = Entry.CODEC.listOf().xmap(LargeQuarryAreas::new, LargeQuarryAreas::entries);
    static final SavedDataType<LargeQuarryAreas> TYPE = new SavedDataType<>(NookTech.id("large_quarry_areas"), LargeQuarryAreas::new, CODEC);

    private final Map<Long, Area> areas = new HashMap<>();

    LargeQuarryAreas() {}

    private LargeQuarryAreas(List<Entry> entries) {
        entries.forEach(entry -> this.areas.put(entry.pos(), entry.area()));
    }

    private List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        this.areas.forEach((pos, area) -> entries.add(new Entry(pos, area)));
        return entries;
    }

    public static LargeQuarryAreas of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** The Large Quarry at {@code pos} digs the cells {@code chosen} (a copy kept) of the map at that corner and size; none, forgotten. */
    public void put(BlockPos pos, int originX, int originZ, int size, BitSet chosen) {
        if (chosen.isEmpty()) {
            this.remove(pos);
            return;
        }
        Area area = new Area(originX, originZ, size, (BitSet) chosen.clone());
        if (!area.equals(this.areas.get(pos.asLong()))) {
            this.areas.put(pos.asLong(), area);
            this.setDirty();
        }
    }

    public void remove(BlockPos pos) {
        if (this.areas.remove(pos.asLong()) != null) {
            this.setDirty();
        }
    }

    /** Whether a Large Quarry is kept at {@code pos}. */
    public boolean has(BlockPos pos) {
        return this.areas.containsKey(pos.asLong());
    }

    /**
     * Whether a Large Quarry other than the one at {@code self} and not loaded now digs ({@code x}, {@code z}) - those
     * loaded asked as they stand by the caller. One kept at a loaded place where none stands any more is forgotten.
     */
    boolean unloadedDigs(ServerLevel level, BlockPos self, int x, int z) {
        List<Long> gone = null;
        boolean digs = false;
        for (Map.Entry<Long, Area> entry : this.areas.entrySet()) {
            BlockPos at = BlockPos.of(entry.getKey());
            if (at.equals(self)) {
                continue;
            }
            if (level.isLoaded(at)) {
                if (!(level.getBlockEntity(at) instanceof LargeQuarryBlockEntity)) {
                    (gone == null ? gone = new ArrayList<>() : gone).add(entry.getKey());
                }
                continue;
            }
            if (entry.getValue().contains(x, z)) {
                digs = true;
                break;
            }
        }
        if (gone != null) {
            gone.forEach(this.areas::remove);
            this.setDirty();
        }
        return digs;
    }
}

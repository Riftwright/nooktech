package dev.nooktech.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * How a reader of the storage network ({@link StorageReader}) counts what its containers hold: the network walked at most
 * every {@link #SCAN_EVERY} ticks and kept, and the containers' slots read at most every {@link #COUNT_EVERY} - a
 * network of 128 chests read twice a second, never every tick. The containers walked to are only those its owner could
 * take from (Nookworks' DrawRights, asked as the terminal asks: a claim it may not break into is not counted, as a
 * terminal shows nothing of what such a container holds), and an Ender Chest is left out: what it shows is the inventory
 * of whoever looks, and a reader is nobody.
 * <p>
 * An item is counted as its filter by the line's {@link StockMatch}: by default the same item with the same components,
 * wear aside - a worn pickaxe counts as a new one, an enchanted book of Mending not as one of Unbreaking, a potion of
 * healing not as a water bottle; or exactly, wear too; or by the item alone.
 */
public final class StockReader {
    /** How often, in ticks, the containers' slots are read: a few times a second at most. */
    public static final int COUNT_EVERY = 10;
    /** How often, in ticks, the network is walked again (a cable laid or a chest set down is found within two seconds). */
    public static final int SCAN_EVERY = 40;

    /** Never walked yet (or to be walked again at once). */
    private static final long NEVER = Long.MIN_VALUE / 2;

    private List<StorageNetwork.Member> members = List.of();
    private long scannedAt = NEVER;
    private boolean joined;
    private int containers;
    /** Whether the last walk was cut short by a chunk not loaded, and whether the last count saw every container. */
    private boolean cut;
    private boolean whole = true;
    /** The places a test has it take for not loaded, or none. */
    private @Nullable Predicate<BlockPos> away;

    /** Walks the network again at the next count (a cable or chest set down beside the reader, or its settings changed). */
    public void forget() {
        this.scannedAt = NEVER;
    }

    /**
     * The world beside the reader at {@code pos} changed: if a cable or terminal joined toward it now stands beside it where
     * none did, or none where one did, its network is walked again at the next count, and true is returned. Anything else
     * - a redstone line pulsing beside a sensor - changes nothing: the network is walked again every two seconds anyway.
     */
    public boolean besideChanged(net.minecraft.world.level.Level level, BlockPos pos, BlockState state) {
        boolean now = !StorageNetwork.readerStarts(level, pos, state).isEmpty();
        if (now != this.joined) {
            this.forget();
            return true;
        }
        return false;
    }

    /** Whether, when last walked, a cable or terminal joined toward it stood beside it. */
    public boolean joined() {
        return this.joined;
    }

    /** The containers it counted in, when last walked. */
    public int containers() {
        return this.containers;
    }

    /**
     * Whether the last count saw the whole network: false with a part of it in chunks not loaded, when what was counted is
     * the least there is.
     */
    public boolean whole() {
        return this.whole;
    }

    /** For tests: the containers it is to take for out of the loaded world (null: none). */
    public void useTestAway(@Nullable Predicate<BlockPos> away) {
        this.away = away;
    }

    /**
     * How many of each of {@code filters} the network of the reader at {@code pos} holds (an empty filter, 0), its owner
     * {@code owner}; the network walked again first if it was not within {@link #SCAN_EVERY} ticks.
     */
    public long[] count(ServerLevel level, BlockPos pos, BlockState state, DrawRights.Owned owner, List<ItemStack> filters) {
        return this.count(level, pos, state, owner, filters, List.of());
    }

    /**
     * How many of each of {@code filters} the network holds, each counted by its own {@link StockMatch} in {@code modes}
     * (wear ignored for a filter with none there).
     */
    public long[] count(ServerLevel level, BlockPos pos, BlockState state, DrawRights.Owned owner, List<ItemStack> filters,
            List<StockMatch> modes) {
        long now = level.getGameTime();
        if (now - this.scannedAt >= SCAN_EVERY) {
            // the first walk taken as made a share of SCAN_EVERY sooner, by its place: readers loaded or set up together walk
            // in ticks of their own after it, not all in one (twenty stock pages on a network of 4,096 cables walked it in
            // one tick every two seconds, 2026-12-05)
            this.scannedAt = this.scannedAt == NEVER ? now - Math.floorMod(pos.hashCode(), SCAN_EVERY) : now;
            this.walk(level, pos, state, owner);
        }
        ItemResource[] wanted = new ItemResource[filters.size()];
        StockMatch[] match = new StockMatch[filters.size()];
        for (int i = 0; i < wanted.length; i++) {
            match[i] = i < modes.size() ? modes.get(i) : StockMatch.WEAR_IGNORED;
            wanted[i] = match[i].key(filters.get(i));
        }
        long[] counts = new long[wanted.length];
        this.whole = !this.cut;
        if (filters.stream().allMatch(ItemStack::isEmpty)) {
            return counts; // nothing asked of it: no slot of the network read for that
        }
        for (StorageNetwork.Member member : this.members) {
            if (!level.isLoaded(member.pos()) || this.away != null && this.away.test(member.pos())) {
                this.whole = false;
                continue; // its chunk unloaded since the walk: not counted, and never loaded again just to be read
            }
            ResourceHandler<ItemResource> handler = StorageNetwork.handler(level, member, null);
            if (handler == null) {
                continue;
            }
            for (int slot = 0; slot < handler.size(); slot++) {
                ItemResource held = handler.getResource(slot);
                if (held.isEmpty()) {
                    continue;
                }
                long amount = handler.getAmountAsLong(slot);
                for (int i = 0; i < wanted.length; i++) {
                    if (match[i].matches(wanted[i], held)) {
                        counts[i] = StorageNetwork.plus(counts[i], amount);
                    }
                }
            }
        }
        return counts;
    }

    private void walk(ServerLevel level, BlockPos pos, BlockState state, DrawRights.Owned owner) {
        List<BlockPos> starts = StorageNetwork.readerStarts(level, pos, state);
        this.joined = !starts.isEmpty();
        List<StorageNetwork.Member> reached = new ArrayList<>();
        StorageNetwork.Scan scan = StorageNetwork.scan(level, starts);
        this.cut = scan.cut();
        for (StorageNetwork.Member member : scan.members()) {
            // a large chest's other half too, its handler counting both: one standing in a claim its owner may not
            // break into was counted from the half outside it (r21 review, T01-2)
            BlockPos other = StorageNetwork.otherHalf(level.getBlockState(member.pos()), member.pos());
            if (!member.ender() && owner.drawRights().couldBreak(level, pos, member.pos(), owner.owner())
                    && (other == null || owner.drawRights().couldBreak(level, pos, other, owner.owner()))) {
                reached.add(member);
            }
        }
        this.members = List.copyOf(reached);
        this.containers = reached.size();
    }

    /** What {@code filter} counts by default ({@link StockMatch#WEAR_IGNORED}): its item and components, its wear left out. */
    public static ItemResource key(ItemStack filter) {
        return StockMatch.WEAR_IGNORED.key(filter);
    }

    /** Whether {@code held} is counted under the filter {@code key} ({@link #key}) by default. */
    public static boolean matches(ItemResource key, ItemResource held) {
        return StockMatch.WEAR_IGNORED.matches(key, held);
    }
}

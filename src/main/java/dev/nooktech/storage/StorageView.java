package dev.nooktech.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * A terminal's network as its screen knows it, from the server's {@link StoragePayloads.Sync}: the containers in order
 * and which of them are chosen, and from those the item list - each kind once, with how many the chosen containers hold
 * and how many of them the list may take (a locked container's are shown but not taken, unless it is the one chosen).
 * Kept with the client's menu; the server's menu keeps the choice too, as the screen tells it.
 */
public final class StorageView {
    /** An item in the list: what it is, how many the chosen containers hold, and how many of them the list may take. */
    public record Entry(ItemResource resource, long count, long takeable) {}

    private final Map<Integer, StorageTile> tiles = new HashMap<>();
    private List<Integer> order = List.of();
    private int state = StoragePayloads.WORKING;
    private int leftOut;
    private boolean tooLong;
    private boolean heard;

    private final Set<Integer> chosen = new LinkedHashSet<>();
    private boolean all = true;
    /** The container a Shift-click chooses a range from: the last one clicked. */
    private int anchor = -1;

    private int version;
    private @Nullable List<Entry> entries;
    /** The item {@link #holders} was last asked about, and its answer; forgotten on every change. */
    private @Nullable ItemResource holdersOf;
    private List<StorageTile> holders = List.of();

    /** Takes in what the server sent. */
    public void apply(StoragePayloads.Sync sync) {
        this.heard = true;
        this.state = sync.state();
        this.leftOut = sync.leftOut();
        this.tooLong = sync.tooLong();
        for (StorageTile tile : sync.tiles()) {
            this.tiles.put(tile.id(), tile);
        }
        this.order = List.copyOf(sync.order());
        this.tiles.keySet().retainAll(this.order);
        this.chosen.retainAll(this.order);
        this.changed();
    }

    private void changed() {
        this.version++;
        this.entries = null;
        this.holdersOf = null;
    }

    /** Goes up on every change, so a screen knows to look again. */
    public int version() {
        return this.version;
    }

    /** Whether the server has said anything yet. */
    public boolean heard() {
        return this.heard;
    }

    public int state() {
        return this.state;
    }

    public int leftOut() {
        return this.leftOut;
    }

    public boolean tooLong() {
        return this.tooLong;
    }

    /** The containers, in order. */
    public List<StorageTile> tiles() {
        List<StorageTile> out = new ArrayList<>(this.order.size());
        for (int id : this.order) {
            StorageTile tile = this.tiles.get(id);
            if (tile != null) {
                out.add(tile);
            }
        }
        return out;
    }

    public @Nullable StorageTile tile(int id) {
        return this.tiles.get(id);
    }

    // ---- the choice

    public boolean allChosen() {
        return this.all;
    }

    public boolean isChosen(int id) {
        return this.all ? this.tiles.containsKey(id) : this.chosen.contains(id);
    }

    /** The chosen containers, in order. */
    public List<StorageTile> chosenTiles() {
        return this.tiles().stream().filter(tile -> this.isChosen(tile.id())).toList();
    }

    /** The numbers of the chosen containers, as the server is told them ({@link #allChosen} says when it is all of them). */
    public List<Integer> chosenIds() {
        return this.chosenTiles().stream().map(StorageTile::id).toList();
    }

    public void chooseAll() {
        this.all = true;
        this.chosen.clear();
        this.changed();
    }

    public void chooseNone() {
        this.all = false;
        this.chosen.clear();
        this.anchor = -1;
        this.changed();
    }

    /** A plain click: this one only. */
    public void chooseOnly(int id) {
        this.all = false;
        this.chosen.clear();
        this.chosen.add(id);
        this.anchor = id;
        this.changed();
    }

    /** A Ctrl-click: this one in or out, the rest as they were. */
    public void toggle(int id) {
        if (this.all) {
            this.all = false;
            this.chosen.clear();
            this.chosen.addAll(this.order);
        }
        if (!this.chosen.remove(id)) {
            this.chosen.add(id);
        }
        this.anchor = id;
        if (this.chosen.size() == this.order.size() && !this.order.isEmpty()) {
            this.all = true;
            this.chosen.clear();
        }
        this.changed();
    }

    /** A Shift-click: every one from the last clicked to this one (Ctrl too: added to those chosen). */
    public void chooseRange(int id, boolean add) {
        int from = this.order.indexOf(this.anchor);
        int to = this.order.indexOf(id);
        if (from < 0 || to < 0) {
            this.chooseOnly(id);
            return;
        }
        if (this.all) {
            this.all = false;
            this.chosen.clear();
            if (add) {
                this.chosen.addAll(this.order);
            }
        } else if (!add) {
            this.chosen.clear();
        }
        for (int i = Math.min(from, to); i <= Math.max(from, to); i++) {
            this.chosen.add(this.order.get(i));
        }
        this.changed();
    }

    // ---- the list

    /**
     * The tiles the list takes from and puts into: the chosen, less those locked - unless it is the one chosen, which a
     * player chose to reach into by itself.
     */
    public static boolean routable(StorageTile tile, int chosenCount) {
        return !tile.guarded() && (chosenCount == 1 || !tile.settings().locked());
    }

    /**
     * The chosen containers holding {@code resource}, in order: those the list's count of it comes from, which the screen
     * marks while the pointer is on it in the list. Worked out once for the item pointed at, and again after a change.
     */
    public List<StorageTile> holders(ItemResource resource) {
        if (!resource.equals(this.holdersOf)) {
            this.holdersOf = resource;
            this.holders = this.chosenTiles().stream().filter(tile -> tile.count(resource) > 0).toList();
        }
        return this.holders;
    }

    /** Every kind of item the chosen containers hold, in the order first found, with how many. */
    public List<Entry> entries() {
        if (this.entries == null) {
            List<StorageTile> chosenTiles = this.chosenTiles();
            Map<ItemResource, long[]> sums = new LinkedHashMap<>();
            for (StorageTile tile : chosenTiles) {
                boolean takeable = routable(tile, chosenTiles.size());
                for (int i = 0; i < tile.items().size(); i++) {
                    long[] sum = sums.computeIfAbsent(tile.items().get(i), r -> new long[2]);
                    sum[0] = StorageNetwork.plus(sum[0], tile.counts().get(i));
                    if (takeable) {
                        sum[1] = StorageNetwork.plus(sum[1], tile.counts().get(i));
                    }
                }
            }
            List<Entry> out = new ArrayList<>(sums.size());
            sums.forEach((resource, sum) -> out.add(new Entry(resource, sum[0], sum[1])));
            this.entries = out;
        }
        return this.entries;
    }

    /** How many of {@code resource} the list may take now. */
    public long takeable(ItemResource resource) {
        for (Entry entry : this.entries()) {
            if (entry.resource().equals(resource)) {
                return entry.takeable();
            }
        }
        return 0;
    }
}

package dev.nooktech.storage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Which item each cell of a Storage Terminal's crafting grid is filled with by JEI's +, and how many sets: one of its
 * options a cell, the same in every set, chosen to make the most sets (with Shift, at most {@link #MOST_SETS}) or any one
 * set - each item's use (the cells choosing it, times the sets) within what there is of it, and no cell past its item's
 * stack. Of the choices making as many sets, each cell's earliest option, the cells in order: the first-fit pick it was
 * whenever that makes as many. Worked out alike on the server (StorageMenu#fill) and on the client before it asks
 * (compat.recipes.CraftingFills#storage), so the two agree on what is missing.
 * <p>
 * The r25 check of 2026-11-28: each cell took the first option there was some of, so with Shift a chest's eight #planks
 * cells over 4 oak and 60 birch took the oak in four cells and made one set, where all birch makes seven; and a cell of
 * a tag before one wanting a single item of it took the only one there was, the other then finding none - the client
 * marked it missing and the server filled nothing, though another choice made the set. At most nine cells of at most
 * {@link StorageMenu#MOST_OPTIONS} options: each count of sets, from the most any choice could make down, is tried as a
 * matching of cells to items (each item taking as many cells as it has sets' worth) by augmenting paths.
 */
public final class GridFill {
    private GridFill() {}

    /** The most sets JEI's + with Shift fills the grid with. */
    public static final int MOST_SETS = 64;

    /**
     * A fill: each cell's item ({@link ItemResource#EMPTY} for one left empty) and the sets, one or more; or no sets,
     * {@code chosen} empty, and {@code missing} the cells (by index) left out when as many as can be are given an item
     * for one set, the cells in order - none when no cell asks for anything.
     */
    public record Plan(List<ItemResource> chosen, int sets, List<Integer> missing) {}

    /**
     * Of a recipe slot's {@code options}, those there is some of in {@code pool}, the first {@link StorageMenu#MOST_OPTIONS}:
     * a slot cut on its own, before anything is weighed. What the client asked with until 2026-12-26, and what the form
     * below sends still where no slot has more kinds than that; kept for the tests, which hold what that cut cost.
     */
    public static List<ItemResource> offered(Collection<ItemResource> options, ToLongFunction<ItemResource> pool) {
        return options.stream().filter(option -> !option.isEmpty() && pool.applyAsLong(option) > 0).distinct().limit(StorageMenu.MOST_OPTIONS).toList();
    }

    /**
     * What the client asks the server to fill the grid from: for each recipe slot of {@code slots} its options there is
     * some of in {@code pool}, cut to {@link StorageMenu#MOST_OPTIONS} - the first of them, but where a slot has more and
     * as many sets as can be are asked for ({@code max}), the choice is made from them all first, and such a slot's cut
     * holds the item chosen for it, last, where it comes in the slot's order. The server, choosing from what it is sent,
     * then makes that same choice and as many sets: every cell's chosen item is among its options, and an earlier option
     * it could take instead it could have taken here too. (The review of 2026-12-26: seventeen kinds of log in the
     * containers, one of each of the first sixteen and a stack of the last, and Shift filled one set - the slot was cut
     * before anything was weighed.) For one set the first sixteen do as they are: each of them is there, and the other
     * cells, eight at most, cannot take them all.
     */
    public static List<List<ItemResource>> offered(List<? extends Collection<ItemResource>> slots, ToLongFunction<ItemResource> pool, boolean max) {
        List<List<ItemResource>> there = new ArrayList<>(slots.size());
        boolean cut = false;
        for (Collection<ItemResource> slot : slots) {
            List<ItemResource> some = slot.stream().filter(option -> !option.isEmpty() && pool.applyAsLong(option) > 0).distinct().toList();
            cut |= some.size() > StorageMenu.MOST_OPTIONS;
            there.add(some);
        }
        Plan all = cut && max ? plan(there, pool, true, Integer.MAX_VALUE) : null;
        List<List<ItemResource>> offered = new ArrayList<>(slots.size());
        for (int c = 0; c < there.size(); c++) {
            List<ItemResource> some = there.get(c);
            if (some.size() <= StorageMenu.MOST_OPTIONS) {
                offered.add(some);
                continue;
            }
            List<ItemResource> first = new ArrayList<>(some.subList(0, StorageMenu.MOST_OPTIONS));
            ItemResource chosen = all != null && all.sets() > 0 ? all.chosen().get(c) : ItemResource.EMPTY;
            if (!chosen.isEmpty() && !first.contains(chosen)) {
                first.set(StorageMenu.MOST_OPTIONS - 1, chosen);
            }
            offered.add(List.copyOf(first));
        }
        return offered;
    }

    /**
     * The fill of {@code cells} - each the items a recipe slot takes, in its order, or none for a cell left empty - from
     * {@code stock} (asked once an item): as many sets as can be made ({@code max}), else one.
     */
    public static Plan plan(List<List<ItemResource>> cells, ToLongFunction<ItemResource> stock, boolean max) {
        return plan(cells, stock, max, StorageMenu.MOST_OPTIONS);
    }

    /**
     * {@link #plan(List, ToLongFunction, boolean)} from each cell's first {@code limit} options: the server's and the
     * client's check at {@link StorageMenu#MOST_OPTIONS} (what is sent is never more), the client's choice before it cuts a
     * slot at them all ({@link #offered(List, ToLongFunction, boolean)}).
     */
    private static Plan plan(List<List<ItemResource>> cells, ToLongFunction<ItemResource> stock, boolean max, int limit) {
        List<ItemResource> items = new ArrayList<>();
        Map<ItemResource, Integer> index = new HashMap<>();
        int[][] options = new int[cells.size()][];
        boolean asked = false;
        for (int c = 0; c < cells.size(); c++) {
            List<ItemResource> cell = cells.get(c).stream().filter(option -> !option.isEmpty()).distinct().limit(limit).toList();
            options[c] = new int[cell.size()];
            for (int k = 0; k < cell.size(); k++) {
                options[c][k] = index.computeIfAbsent(cell.get(k), item -> {
                    items.add(item);
                    return items.size() - 1;
                });
            }
            asked |= !cell.isEmpty();
        }
        if (!asked) {
            return new Plan(List.of(), 0, List.of());
        }
        long[] have = new long[items.size()];
        int[] stack = new int[items.size()];
        for (int i = 0; i < items.size(); i++) {
            have[i] = Math.max(0, stock.applyAsLong(items.get(i)));
            stack[i] = items.get(i).getMaxStackSize();
        }
        // the most sets any choice could make: each cell's best option alone
        long most = max ? MOST_SETS : 1;
        for (int[] cell : options) {
            if (cell.length > 0) {
                long best = 0;
                for (int option : cell) {
                    best = Math.max(best, Math.min(have[option], stack[option]));
                }
                most = Math.min(most, best);
            }
        }
        for (int sets = (int) most; sets >= 1; sets--) {
            int[] room = room(have, stack, sets, cells.size());
            int[] fixed = new int[cells.size()];
            Arrays.fill(fixed, -1);
            int[] at = new int[cells.size()];
            if (!unmatched(options, room, fixed, at).isEmpty()) {
                continue;
            }
            // each cell in turn held to its earliest option the rest can still be matched round (one always is: the
            // cells before it were held only where the rest could)
            for (int c = 0; c < cells.size(); c++) {
                for (int k = 0; k < options[c].length; k++) {
                    if (room[options[c][k]] == 0) {
                        continue;
                    }
                    fixed[c] = k;
                    if (unmatched(options, room, fixed, at).isEmpty()) {
                        break;
                    }
                    fixed[c] = -1;
                }
            }
            unmatched(options, room, fixed, at);
            List<ItemResource> chosen = new ArrayList<>(cells.size());
            for (int c = 0; c < cells.size(); c++) {
                chosen.add(options[c].length == 0 ? ItemResource.EMPTY : items.get(at[c]));
            }
            return new Plan(List.copyOf(chosen), sets, List.of());
        }
        int[] fixed = new int[cells.size()];
        Arrays.fill(fixed, -1);
        return new Plan(List.of(), 0, unmatched(options, room(have, stack, 1, cells.size()), fixed, new int[cells.size()]));
    }

    /** How many cells each item can fill for {@code sets} sets: its sets' worth, none past its stack, at most {@code cells}. */
    private static int[] room(long[] have, int[] stack, int sets, int cells) {
        int[] room = new int[have.length];
        for (int i = 0; i < have.length; i++) {
            room[i] = stack[i] < sets ? 0 : (int) Math.min(cells, have[i] / sets);
        }
        return room;
    }

    /**
     * Gives each cell with options one whose {@code room} it fits in, into {@code at} (the item's index; -1 for none):
     * those {@code fixed} (an option's place in the cell's list, -1 for free) held to theirs, the free ones in cell
     * order, each found room by moving those before it to another of theirs where it must. Returns the cells left out.
     */
    private static List<Integer> unmatched(int[][] options, int[] room, int[] fixed, int[] at) {
        Arrays.fill(at, -1);
        int[] used = new int[room.length];
        List<Integer> left = new ArrayList<>();
        for (int c = 0; c < options.length; c++) {
            if (fixed[c] >= 0) {
                int option = options[c][fixed[c]];
                if (used[option] >= room[option]) {
                    left.add(c);
                } else {
                    at[c] = option;
                    used[option]++;
                }
            }
        }
        for (int c = 0; c < options.length; c++) {
            if (options[c].length > 0 && fixed[c] < 0 && !place(c, options, room, fixed, at, used, new boolean[room.length])) {
                left.add(c);
            }
        }
        left.sort(null);
        return left;
    }

    /** Finds cell {@code c} room (an augmenting path): a free place in one of its items, or one made by moving a free cell on. */
    private static boolean place(int c, int[][] options, int[] room, int[] fixed, int[] at, int[] used, boolean[] seen) {
        for (int option : options[c]) {
            if (room[option] == 0 || seen[option]) {
                continue;
            }
            seen[option] = true;
            if (used[option] < room[option]) {
                at[c] = option;
                used[option]++;
                return true;
            }
            for (int d = 0; d < at.length; d++) {
                if (d != c && at[d] == option && fixed[d] < 0 && place(d, options, room, fixed, at, used, seen)) {
                    at[c] = option; // d moved on to another of its items: its place here is c's
                    return true;
                }
            }
        }
        return false;
    }
}

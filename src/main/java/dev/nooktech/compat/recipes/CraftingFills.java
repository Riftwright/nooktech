package dev.nooktech.compat.recipes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.nooktech.TecNetwork;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.storage.GridFill;
import dev.nooktech.storage.StorageMenu;
import dev.nooktech.storage.StoragePayloads;
import dev.nooktech.storage.StorageView;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * A recipe viewer's + on a crafting recipe, over a screen of the add-on's: what it sets or fills, said once for JEI
 * (AutoCrafterTransfer, StorageTransfer) and REI (ReiFills). Over the Auto Crafter the recipe is set as its pattern;
 * over a Storage Terminal its crafting grid is filled from the network.
 */
public final class CraftingFills {
    /** How many cells a crafting page has: three by three, read left to right, top to bottom. */
    public static final int CELLS = 9;

    /**
     * One cell of a crafting page as a viewer lays it out: the items it takes any of (none: an empty cell), and the one
     * the viewer shows in it now - null where the viewer does not say.
     */
    public record Cell(List<ItemStack> options, @Nullable ItemStack shown) {
        public static final Cell EMPTY = new Cell(List.of(), null);
    }

    // ---- the Auto Crafter's pattern

    /**
     * The Auto Crafter's nine cells from a crafting page's: cell for cell as the viewer lays them out; a page with fewer
     * is set from the first cell on. Nothing is moved - a pattern is ghosts - so it is never refused for want of the
     * items. Where a cell takes any of several items (any planks), the one the player has is set, else one the machine's
     * stock holds, else the one the viewer shows.
     */
    public static List<ItemStack> pattern(AutoCrafterMenu menu, List<Cell> inputs, Player player) {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            cells.add(i < inputs.size() ? choose(menu, inputs.get(i), player) : ItemStack.EMPTY);
        }
        return cells;
    }

    private static ItemStack choose(AutoCrafterMenu menu, Cell cell, Player player) {
        List<ItemStack> options = cell.options();
        if (options.isEmpty()) {
            return ItemStack.EMPTY;
        }
        for (ItemStack option : options) {
            if (player.getInventory().hasAnyMatching(held -> ItemStack.isSameItemSameComponents(held, option))) {
                return option.copyWithCount(1);
            }
        }
        for (ItemStack option : options) {
            for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
                if (ItemStack.isSameItemSameComponents(menu.slots.get(i).getItem(), option)) {
                    return option.copyWithCount(1);
                }
            }
        }
        return (cell.shown() != null ? cell.shown() : options.get(0)).copyWithCount(1);
    }

    /** {@code cells} set as the pattern: shown at once, the server's word follows. */
    public static void setPattern(AutoCrafterMenu menu, List<ItemStack> cells) {
        menu.setPattern(cells);
        ClientPacketDistributor.sendToServer(new TecNetwork.Pattern(menu.containerId, cells));
    }

    // ---- the Storage Terminal's crafting grid

    /**
     * What a + over a Storage Terminal comes to: for each cell of its grid the items that may fill it; the cells that
     * lack theirs; and why it is refused - null when it can be filled.
     */
    public record Fill(List<List<ItemResource>> cells, List<Integer> missing, @Nullable Component refusal) {}

    /**
     * A crafting recipe over a Storage Terminal's screen: its grid is filled - with Shift ({@code max}), as many sets as
     * fit - only from what the item list shows and may take now (the chosen containers, the locked left out) and what is
     * in the grid already; never the player's inventory (the user, 2026-10-28). A recipe short of something is refused,
     * its missing cells named, and told so when all it lacks is there but only in locked containers; where a cell takes
     * any of several items, one of those there is chosen for it as the server will choose (GridFill: the most sets, the
     * list's earlier where as many).
     */
    public static Fill storage(StorageMenu menu, List<Cell> inputs, boolean max) {
        StorageView view = menu.view();
        if (view.state() != StoragePayloads.WORKING) {
            return new Fill(List.of(), List.of(), Component.translatable("gui.nooktech.storage.jei.no_power"));
        }
        // what there is to take: the list's takeable; and what is there only locked away
        Map<ItemResource, Long> pool = new HashMap<>();
        Set<ItemResource> lockedOnly = new HashSet<>();
        for (StorageView.Entry entry : view.entries()) {
            if (entry.takeable() > 0) {
                pool.merge(entry.resource(), entry.takeable(), Long::sum);
            } else if (entry.count() > 0) {
                lockedOnly.add(entry.resource());
            }
        }
        // what is in the grid now goes back into the containers before it is filled, so it counts as there
        for (int i = 0; i < StorageMenu.GRID; i++) {
            ItemStack stack = menu.slots.get(StorageMenu.GRID_START + i).getItem();
            if (!stack.isEmpty()) {
                pool.merge(ItemResource.of(stack), (long) stack.getCount(), Long::sum);
            }
        }
        List<Set<ItemResource>> asked = new ArrayList<>();
        for (int i = 0; i < StorageMenu.GRID; i++) {
            LinkedHashSet<ItemResource> options = new LinkedHashSet<>();
            if (i < inputs.size()) {
                inputs.get(i).options().forEach(stack -> options.add(ItemResource.of(stack)));
            }
            asked.add(options);
        }
        // what the server is asked to fill each cell from: its options there are some of - a slot with more than may be
        // sent cut to hold the one that all of them, weighed together, give it (GridFill#offered)
        List<List<ItemResource>> cells = GridFill.offered(asked, option -> pool.getOrDefault(option, 0L), max);
        boolean[] lacking = new boolean[StorageMenu.GRID];
        for (int i = 0; i < StorageMenu.GRID; i++) {
            lacking[i] = !asked.get(i).isEmpty() && cells.get(i).isEmpty();
        }
        // one choice for all the cells together, as the server will make it (GridFill): a cell whose items the others
        // must have is missing too, and one the first-fit pick would have left short is not (the r25 check of 2026-11-28)
        GridFill.Plan plan = GridFill.plan(cells, option -> pool.getOrDefault(option, 0L), max);
        if (plan.sets() == 0) {
            plan.missing().forEach(cell -> lacking[cell] = true);
        }
        List<Integer> missing = new ArrayList<>();
        boolean allLocked = true; // every missing ingredient is there, only in locked containers
        for (int i = 0; i < StorageMenu.GRID; i++) {
            if (lacking[i]) {
                missing.add(i);
                allLocked &= asked.get(i).stream().anyMatch(lockedOnly::contains);
            }
        }
        if (!missing.isEmpty()) {
            return new Fill(cells, List.copyOf(missing),
                    Component.translatable(allLocked ? "gui.nooktech.storage.jei.locked" : "gui.nooktech.storage.jei.missing"));
        }
        return new Fill(cells, List.of(), null);
    }

    /** {@code fill} asked of the server (its screen's crafting tab is the caller's to open). */
    public static void fill(StorageMenu menu, Fill fill, boolean max) {
        ClientPacketDistributor.sendToServer(new StoragePayloads.Fill(menu.containerId, fill.cells(), max));
    }

    private CraftingFills() {}
}

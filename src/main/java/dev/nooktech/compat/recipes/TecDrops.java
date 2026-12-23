package dev.nooktech.compat.recipes;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

import dev.nooktech.GhostSlots;
import dev.nooktech.TecNetwork;
import dev.nooktech.client.AutoCrafterScreen;
import dev.nooktech.client.SortingTunnelScreen;
import dev.nooktech.client.monitor.MonitorScreen;
import dev.nooktech.client.storage.StockSensorScreen;
import dev.nooktech.conveyor.SortingTunnelBlockEntity;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.monitor.MonitorMenu;
import dev.nooktech.monitor.MonitorSettings;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Where an item dragged from a recipe viewer's list lands on a screen of the add-on's, said once for JEI (TecGhosts) and
 * REI (TecReiPlugin): a ghost each time, nothing taken. A cell of the Auto Crafter's pattern is set, as clicking it
 * there with the item in hand would; and a stock ghost slot - the Stock Sensor's item, a Monitor's stock lines (on its
 * stock page only), a Sorting Tunnel's list entries (its tag picker shut), and the Precision Sorting Tunnel's picker
 * sample while it is open (Nookworks' TagPicker, as on its Precision Sorter: the item's tags listed at once). The
 * client's menu takes a ghost at once through the same setGhost the server applies from TecNetwork.Ghost, so a sample's
 * ticks clear on both sides alike.
 */
public final class TecDrops {
    /** A place a dragged item may be dropped: where its sixteen pixels stand on the screen, and what dropping there does. */
    public record Target(int x, int y, Consumer<ItemStack> drop) {
        public boolean holds(double mouseX, double mouseY) {
            return mouseX >= this.x && mouseX < this.x + 16 && mouseY >= this.y && mouseY < this.y + 16;
        }
    }

    /** Whether {@code screen} is one of those an item is dragged onto. */
    public static boolean takes(Screen screen) {
        return screen instanceof AutoCrafterScreen || screen instanceof StockSensorScreen || screen instanceof MonitorScreen
                || screen instanceof SortingTunnelScreen;
    }

    /** The places of {@code screen} that take a dragged item now; none on any other screen. */
    public static List<Target> targets(Screen screen) {
        return switch (screen) {
            case AutoCrafterScreen crafter -> pattern(crafter);
            // the Stock Sensor's item slot (its menu's first)
            case StockSensorScreen sensor -> ghosts(sensor, sensor.left(), sensor.top(), slot -> slot == 0);
            // a Monitor's stock lines, while its stock page is open
            case MonitorScreen monitor -> ghosts(monitor, monitor.left(), monitor.top(), slot -> monitor.getMenu().stockShown
                    && slot >= MonitorMenu.STOCK_SLOT && slot < MonitorMenu.STOCK_SLOT + MonitorSettings.STOCK_LINES);
            // a Sorting Tunnel's two lists while its tag picker does not cover them, and the picker's sample while it is open
            case SortingTunnelScreen tunnel -> ghosts(tunnel, tunnel.left(), tunnel.top(), slot -> !tunnel.getMenu().picking()
                    && slot < 2 * SortingTunnelBlockEntity.LIST || tunnel.getMenu().picker().takesGhost(slot));
            default -> List.of();
        };
    }

    private static List<Target> pattern(AutoCrafterScreen screen) {
        List<Target> targets = new ArrayList<>();
        AutoCrafterMenu menu = screen.getMenu();
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            int cell = i;
            Slot slot = menu.slots.get(AutoCrafterMenu.PATTERN_SLOT + i);
            targets.add(new Target(screen.left() + slot.x, screen.top() + slot.y, stack -> {
                List<ItemStack> cells = new ArrayList<>();
                for (int c = 0; c < AutoCrafterBlockEntity.STOCK; c++) {
                    cells.add(c == cell ? stack.copyWithCount(1) : menu.cell(c).copy());
                }
                CraftingFills.setPattern(menu, cells);
            }));
        }
        return targets;
    }

    private static List<Target> ghosts(AbstractContainerScreen<?> screen, int left, int top, IntPredicate takes) {
        List<Target> targets = new ArrayList<>();
        var menu = screen.getMenu();
        for (Slot slot : menu.slots) {
            if (!takes.test(slot.index)) {
                continue;
            }
            int index = slot.index;
            targets.add(new Target(left + slot.x, top + slot.y, stack -> {
                if (!stack.isEmpty() && menu instanceof GhostSlots slots && slots.setGhost(index, stack)) {
                    ClientPacketDistributor.sendToServer(new TecNetwork.Ghost(menu.containerId, index, stack.copyWithCount(1)));
                }
            }));
        }
        return targets;
    }

    private TecDrops() {}
}

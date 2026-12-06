package dev.nooktech.compat.jei;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import dev.nooktech.GhostSlots;
import dev.nooktech.TecNetwork;
import dev.nooktech.client.monitor.MonitorScreen;
import dev.nooktech.client.storage.StockSensorScreen;
import dev.nooktech.monitor.MonitorMenu;
import dev.nooktech.monitor.MonitorSettings;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * An item dragged from JEI's list onto a stock ghost slot sets it, as clicking it there with the item in hand would: the
 * Stock Sensor's item, a Monitor's stock lines (on its stock page only), a Sorting Tunnel's list entries (its tag
 * picker shut), and the Precision Sorting Tunnel's picker sample while it is open (Nookworks' TagPicker, as on its
 * Precision Sorter: the item's tags listed at once). The client's menu takes it at once through the same setGhost the
 * server applies from TecNetwork.Ghost, so a sample's ticks clear on both sides alike.
 */
final class StockGhosts<S extends AbstractContainerScreen<?>> implements IGhostIngredientHandler<S> {
    /** The Stock Sensor's item slot (its menu's first). */
    static StockGhosts<StockSensorScreen> sensor() {
        return new StockGhosts<>((screen, slot) -> slot == 0, StockSensorScreen::left, StockSensorScreen::top);
    }

    /** A Monitor's stock lines, while its stock page is open. */
    static StockGhosts<MonitorScreen> monitor() {
        return new StockGhosts<>((screen, slot) -> screen.getMenu().stockShown && slot >= MonitorMenu.STOCK_SLOT
                && slot < MonitorMenu.STOCK_SLOT + MonitorSettings.STOCK_LINES, MonitorScreen::left, MonitorScreen::top);
    }

    /** A Sorting Tunnel's two lists while its tag picker does not cover them, and the picker's sample while it is open. */
    static StockGhosts<dev.nooktech.client.SortingTunnelScreen> tunnel() {
        return new StockGhosts<>((screen, slot) -> !screen.getMenu().picking() && slot < 2 * dev.nooktech.conveyor.SortingTunnelBlockEntity.LIST
                || screen.getMenu().picker().takesGhost(slot),
                dev.nooktech.client.SortingTunnelScreen::left, dev.nooktech.client.SortingTunnelScreen::top);
    }

    interface Takes<S> {
        boolean ghost(S screen, int slot);
    }

    private final Takes<S> takes;
    private final ToIntFunction<S> left;
    private final ToIntFunction<S> top;

    private StockGhosts(Takes<S> takes, ToIntFunction<S> left, ToIntFunction<S> top) {
        this.takes = takes;
        this.left = left;
        this.top = top;
    }

    @Override
    public <I> List<Target<I>> getTargetsTyped(S screen, ITypedIngredient<I> ingredient, boolean doStart) {
        List<Target<I>> targets = new ArrayList<>();
        if (!(ingredient.getIngredient() instanceof ItemStack)) {
            return targets;
        }
        var menu = screen.getMenu();
        for (Slot slot : menu.slots) {
            if (!this.takes.ghost(screen, slot.index)) {
                continue;
            }
            Rect2i area = new Rect2i(this.left.applyAsInt(screen) + slot.x, this.top.applyAsInt(screen) + slot.y, 16, 16);
            int index = slot.index;
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I dropped) {
                    if (dropped instanceof ItemStack stack && !stack.isEmpty() && menu instanceof GhostSlots slots
                            && slots.setGhost(index, stack)) {
                        ClientPacketDistributor.sendToServer(new TecNetwork.Ghost(menu.containerId, index, stack.copyWithCount(1)));
                    }
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {}
}

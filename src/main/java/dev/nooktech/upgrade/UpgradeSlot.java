package dev.nooktech.upgrade;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabSlot;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The slot a speed gear or an electrode is fitted into on a Nookworks machine's screen: one item, of its kind only, in
 * the screen's Add-on tab (Nookworks' machine tabs: shown, clicked and shift-clicked into only while the tab is open,
 * framed in brass by the tabs). What {@code player} (the screen's, on the server) fits in it counts for their
 * advancements.
 */
public final class UpgradeSlot extends TabSlot {
    public final Upgrades.Kind kind;
    private final @Nullable Player player;

    public UpgradeSlot(MenuTabs tabs, Container container, Upgrades.Kind kind, int x, int y, @Nullable Player player) {
        super(tabs, MachineTab.ADDON, container, 0, x, y);
        this.kind = kind;
        this.player = player;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (this.player != null) {
            TecTriggers.fitted(this.player, this.getItem(), this.container instanceof UpgradeContainer fitting ? fitting.machine() : null);
        }
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return Upgrades.fits(this.kind, stack);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}

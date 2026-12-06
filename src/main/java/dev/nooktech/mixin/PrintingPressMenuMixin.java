package dev.nooktech.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nooktech.TecStartupConfig;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.UpgradeContainer;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nooktech.upgrade.UpgradeSlot;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
import dev.nookworks.poster.PrintingPressBlockEntity;
import dev.nookworks.poster.PrintingPressMenu;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The Printing Press's screen, which is its own: a speed gear's slot in its Add-on tab, as on Nookworks' other machines
 * (MachineMenuMixin; Nookworks' machine tabs, its next version: the press's menu has Settings and Add-on), Nookworks'
 * own shift-click rules taking it as a tab's slot; and its numbers read as the press. The press is the constructor's own
 * argument, not Nookworks' private field.
 */
@Mixin(PrintingPressMenu.class)
abstract class PrintingPressMenuMixin extends AbstractContainerMenu implements UpgradeMenu {
    @Unique
    private @Nullable PrintingPressBlockEntity nooktech$press;
    @Unique
    private int nooktech$upgradeSlot = -1;

    protected PrintingPressMenuMixin(@Nullable MenuType<?> type, int containerId) {
        super(type, containerId);
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;Ldev/nookworks/poster/PrintingPressBlockEntity;)V",
            at = @At("RETURN"))
    private void nooktech$addGear(int containerId, Inventory inventory, Container container, ContainerData data,
            @Nullable PrintingPressBlockEntity press, CallbackInfo ci) {
        this.nooktech$press = press;
        if (!TecStartupConfig.machineUpgrades()) {
            Upgrades.handBack(press, inventory.player);
            return;
        }
        Container part = press == null ? new SimpleContainer(1) : new UpgradeContainer(press);
        MenuTabs tabs = ((TabbedMenu) (Object) this).tabs();
        int[] spot = tabs.nextAddonSpot();
        this.nooktech$upgradeSlot = this.addSlot(tabs.add(new UpgradeSlot(tabs, part, Upgrades.Kind.GEAR, spot[0], spot[1], inventory.player))).index;
    }

    @Override
    public Upgrades.@Nullable Kind nooktech$kind() {
        return this.nooktech$upgradeSlot >= 0 ? Upgrades.Kind.GEAR : null;
    }

    @Override
    public int nooktech$upgradeSlot() {
        return this.nooktech$upgradeSlot;
    }

    @Override
    public int nooktech$power() {
        return 0;
    }

    @Override
    public void broadcastChanges() {
        BlockEntity at = this.nooktech$press;
        if (at == null || this.nooktech$upgradeSlot < 0) {
            super.broadcastChanges();
            return;
        }
        BlockEntity before = MachineContext.push(at);
        try {
            super.broadcastChanges();
        } finally {
            MachineContext.pop(before);
        }
    }

    @Override
    public void sendAllDataToRemote() {
        BlockEntity at = this.nooktech$press;
        if (at == null || this.nooktech$upgradeSlot < 0) {
            super.sendAllDataToRemote();
            return;
        }
        BlockEntity before = MachineContext.push(at);
        try {
            super.sendAllDataToRemote();
        } finally {
            MachineContext.pop(before);
        }
    }
}

package dev.nooktech.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.GeneratorLava;
import dev.nooktech.machine.SoulStirring;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.PlanterTilling;
import dev.nooktech.upgrade.PowerDataSlot;
import dev.nooktech.upgrade.UpgradeContainer;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nooktech.upgrade.UpgradeSlot;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineMenu;
import dev.nookworks.machine.PlanterBlockEntity;
import dev.nookworks.menu.tab.LiquidTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The add-on's part of a Nookworks machine's screen, with the add-on installed: a slot for the machine's speed gear or
 * electrode in the screen's Add-on tab (Nookworks' machine tabs, its next version: a TabSlot placed by
 * MenuTabs#nextAddonSpot and registered with MenuTabs#add, so Nookworks' own shift-click rules take it - out to the
 * inventory, in one at a time only while the tab is open, and never filled from the machine's slots), or a data slot for
 * its power setting (its slider is in the Settings tab; set by its buttons, ids {@link UpgradeMenu#POWER_BUTTON} +
 * step); on the Planter, a data slot for its tilling besides (a button of its Settings tab,
 * {@link UpgradeMenu#TILL_BUTTON}). The numbers the menu sends (power a tick, the job's length) are read as the machine (MachineContext), so they
 * show what it does now. Nothing of Nookworks' private fields is reached for: the machine is the constructor's own
 * argument, the tabs its public {@code tabs()}.
 */
@Mixin(MachineMenu.class)
abstract class MachineMenuMixin extends AbstractContainerMenu implements UpgradeMenu, SoulStirring.Shown, GeneratorLava.Shown {
    @Unique
    private @Nullable BlockEntity nooktech$machine;
    @Unique
    private Upgrades.@Nullable Kind nooktech$kind;
    @Unique
    private int nooktech$upgradeSlot = -1;
    @Unique
    private @Nullable DataSlot nooktech$power;
    @Unique
    private @Nullable DataSlot nooktech$till;
    /** A Stirring Tank's two tanks of ours, what each holds (machine.SoulStirring). */
    @Unique
    private DataSlot @Nullable [] nooktech$soul;
    /** A Generator's lava tank of ours, what it holds (machine.GeneratorLava); none on another machine's screen. */
    @Unique
    private @Nullable DataSlot nooktech$lava;

    protected MachineMenuMixin(@Nullable MenuType<?> type, int containerId) {
        super(type, containerId);
    }

    /**
     * A Stirring Tank's Liquid tab works the add-on's two tanks after its own (machine.SoulStirring.Liquids): the tanks
     * it is given, wrapped as the menu is built. A Generator's its lava tank the same (machine.GeneratorLava.Liquids).
     */
    @ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Ldev/nookworks/machine/MachineLayout;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;Lnet/minecraft/world/level/block/entity/BlockEntity;)V",
            at = @At(value = "INVOKE",
                    target = "Ldev/nookworks/menu/tab/LiquidTab;add(Ldev/nookworks/menu/tab/MenuTabs;Ldev/nookworks/menu/tab/LiquidTab$Tanks;Ljava/util/function/Function;Ljava/util/function/Function;)Ldev/nookworks/menu/tab/LiquidTab;"),
            index = 1)
    private LiquidTab.Tanks nooktech$soulLiquids(LiquidTab.Tanks own) {
        MachineMenu menu = (MachineMenu) (Object) this;
        return SoulStirring.Liquids.of(menu) ? new SoulStirring.Liquids(own, menu)
                : GeneratorLava.Liquids.of(menu) ? new GeneratorLava.Liquids(own, menu) : own;
    }

    @Override
    public boolean nooktech$soulTanks() {
        return this.nooktech$soul != null;
    }

    @Override
    public int nooktech$soulAmount(int which) {
        return this.nooktech$soul == null ? 0 : this.nooktech$soul[which].get();
    }

    @Override
    public boolean nooktech$lavaShown() {
        return this.nooktech$lava != null;
    }

    @Override
    public int nooktech$lavaAmount() {
        return this.nooktech$lava == null ? 0 : this.nooktech$lava.get();
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Ldev/nookworks/machine/MachineLayout;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;Lnet/minecraft/world/level/block/entity/BlockEntity;)V",
            at = @At("RETURN"))
    private void nooktech$addUpgrade(int containerId, Inventory inventory, MachineLayout layout, Container container, ContainerData data,
            @Nullable BlockEntity machine, CallbackInfo ci) {
        this.nooktech$machine = machine;
        if (SoulStirring.Liquids.of((MachineMenu) (Object) this)) {
            // its two tanks' numbers, whatever the machine upgrades' switch says: read live on the server, sent to the screen.
            // Their gauges stand in its tank row (client/SoulTankGauges, since 2026-11-26), no longer in the Extra Slots tab:
            // that tab is the gear slot's alone, and with the machine upgrades off it has none (the 2026-11-26 review)
            this.nooktech$soul = new DataSlot[2];
            for (int which = 0; which < 2; which++) {
                int tank = which;
                this.nooktech$soul[which] = this.addDataSlot(machine instanceof SoulStirring.Held held ? new DataSlot() {
                    @Override
                    public int get() {
                        return held.nooktech$soulStored(tank);
                    }

                    @Override
                    public void set(int value) {}
                } : DataSlot.standalone());
            }
        }
        if (GeneratorLava.Liquids.of((MachineMenu) (Object) this)) {
            // its lava tank's number, read live on the server and sent to the screen (client/GeneratorLavaGauge draws it)
            this.nooktech$lava = this.addDataSlot(machine instanceof GeneratorLava.Held held ? new DataSlot() {
                @Override
                public int get() {
                    return held.nooktech$lavaStored();
                }

                @Override
                public void set(int value) {}
            } : DataSlot.standalone());
        }
        Upgrades.Kind kind = Upgrades.kindOf(layout);
        if (kind == null) {
            Upgrades.handBack(machine, inventory.player);
            return;
        }
        if (machine != null && Upgrades.kindOf(machine) != kind) {
            return;
        }
        this.nooktech$kind = kind;
        if (layout == MachineLayout.PLANTER) {
            // the Planter's tilling, a row of its Settings tab (upgrade.PlanterTilling)
            this.nooktech$till = this.addDataSlot(machine instanceof PlanterBlockEntity planter ? new PlanterTilling.Slot(planter)
                    : DataSlot.standalone());
        }
        if (kind == Upgrades.Kind.POWER) {
            this.nooktech$power = this.addDataSlot(machine == null ? DataSlot.standalone() : new PowerDataSlot(machine));
            return;
        }
        MenuTabs tabs = ((TabbedMenu) (Object) this).tabs();
        int[] spot = tabs.nextAddonSpot();
        Container part = machine == null ? new SimpleContainer(1) : new UpgradeContainer(machine);
        this.nooktech$upgradeSlot = this.addSlot(tabs.add(new UpgradeSlot(tabs, part, kind, spot[0], spot[1], inventory.player))).index;
    }

    @Override
    public Upgrades.@Nullable Kind nooktech$kind() {
        return this.nooktech$kind;
    }

    @Override
    public int nooktech$upgradeSlot() {
        return this.nooktech$upgradeSlot;
    }

    @Override
    public int nooktech$power() {
        return this.nooktech$power == null ? 0 : this.nooktech$power.get();
    }

    @Override
    public void nooktech$predictPower(int step) {
        if (this.nooktech$machine == null && this.nooktech$power != null) {
            this.nooktech$power.set(step);
        }
    }

    @Override
    public boolean nooktech$tills() {
        return this.nooktech$till != null;
    }

    @Override
    public boolean nooktech$tilling() {
        return this.nooktech$till != null && this.nooktech$till.get() != 0;
    }

    @Override
    public void nooktech$predictTilling(boolean on) {
        if (this.nooktech$machine == null && this.nooktech$till != null) {
            this.nooktech$till.set(on ? 1 : 0);
        }
    }

    @Inject(method = "clickMenuButton(Lnet/minecraft/world/entity/player/Player;I)Z", at = @At("HEAD"), cancellable = true)
    private void nooktech$setPower(Player player, int id, CallbackInfoReturnable<Boolean> cir) {
        int step = id - POWER_BUTTON;
        BlockEntity machine = this.nooktech$machine;
        if (id == TILL_BUTTON && this.nooktech$till != null && machine instanceof PlanterBlockEntity planter) {
            PlanterTilling.set(planter, !PlanterTilling.set(planter));
            this.sendAllDataToRemote(); // as the Auto Brewer's lids: two players' clicks in one tick leave it as it was, unsent
            cir.setReturnValue(true);
            return;
        }
        if (this.nooktech$kind == Upgrades.Kind.POWER && step >= 0 && step < Upgrades.POWER_SPEED.length && machine != null) {
            dev.nooktech.upgrade.MachinePower.set(machine, step); // its job under way kept at the same share
            TecTriggers.powerSet(player, step);
            cir.setReturnValue(true);
        }
    }

    @Override
    public void broadcastChanges() {
        BlockEntity at = this.nooktech$machine;
        if (at == null || this.nooktech$kind == null) {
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
        BlockEntity at = this.nooktech$machine;
        if (at == null || this.nooktech$kind == null) {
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

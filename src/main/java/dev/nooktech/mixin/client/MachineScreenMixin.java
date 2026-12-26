package dev.nooktech.mixin.client;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.nooktech.client.TillButton;
import dev.nooktech.client.UpgradeScreenParts;
import dev.nooktech.machine.GeneratorLava;
import dev.nooktech.machine.Renewables;
import dev.nooktech.machine.SoulStirring;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nooktech.upgrade.UpgradeSlot;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.client.gui.DrawnSlot;
import dev.nookworks.client.gui.MachineHints;
import dev.nookworks.client.gui.MachineScreen;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.StepSlider;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.machine.MachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The add-on's part of a Nookworks machine's screen: in its Add-on tab the gear or electrode slot (framed in brass by
 * Nookworks' tabs), a faded gear or electrode in it while empty and what it takes on hover; on a heat machine, the
 * power slider in its Settings tab under the redstone mode, its step named beside it (Nookworks' machine tabs, its next
 * version: the top bar holds only the title); on the Planter, its tilling button there (client.TillButton).
 */
@Mixin(MachineScreen.class)
abstract class MachineScreenMixin extends AbstractContainerScreen<MachineMenu> {
    @Unique
    private StepSlider nooktech$slider;
    @Unique
    private final UpgradeScreenParts.SliderTooltip nooktech$sliderTooltip = new UpgradeScreenParts.SliderTooltip();
    @Unique
    private TillButton nooktech$till;

    protected MachineScreenMixin(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 186);
    }

    @Unique
    private UpgradeMenu nooktech$menu() {
        return (UpgradeMenu) this.menu;
    }

    /**
     * The Stirring Tank stirring the add-on's stone short of its catalyst names it - magma cream for Nether Grit, sulfur
     * dust for End Gravel - where Nookworks names its caustic soda (machine.Renewables.Stir).
     */
    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "statusDetail()Lnet/minecraft/network/chat/Component;", at = @At("RETURN"))
    private Component nooktech$stirCatalyst(Component detail) {
        ItemStack waiting = this.nooktech$waitingForGear();
        if (!waiting.isEmpty()) {
            // which gear, by name: a Netherite one or better for Hardened Steel, a Velarium one for Graphite
            Component gear = Renewables.gate(waiting) == Renewables.Gate.VELARIUM
                    ? new ItemStack(dev.nookworks.registry.ModItems.VELARIUM_SORTER_GEAR.get()).getHoverName()
                    : Component.translatable("gui.nooktech.status.compressor.gear_either",
                            new ItemStack(dev.nookworks.registry.ModItems.NETHERITE_SORTER_GEAR.get()).getHoverName(),
                            new ItemStack(dev.nookworks.registry.ModItems.VELARIUM_SORTER_GEAR.get()).getHoverName());
            return Component.translatable("gui.nooktech.status.compressor.needs_gear.detail", waiting.getHoverName(), gear);
        }
        if (this.menu.layout() != dev.nookworks.machine.MachineLayout.STIRRING_TANK
                || this.menu.status() != dev.nookworks.machine.MachineStatus.NO_REAGENT) {
            return detail;
        }
        dev.nooktech.machine.Renewables.Stir stir = dev.nooktech.machine.Renewables.Stir.of(
                this.menu.slots.get(dev.nookworks.mercury.StirringTankBlockEntity.INPUT).getItem());
        if (stir != null && stir.gassed()) {
            // waiting for a Lime Kiln's gas, which comes by duct while the kiln burns - not a thing to put in
            return Component.translatable("gui.nooktech.status.stirring_tank.kiln_gas.detail");
        }
        if (stir != null && stir.soul()) {
            // which of its two liquids is short, by name, where Nookworks names its caustic soda: the creosote oil first
            SoulStirring.Shown tanks = (SoulStirring.Shown) this.menu;
            int short_ = tanks.nooktech$soulAmount(SoulStirring.CREOSOTE) < stir.creosote() ? SoulStirring.CREOSOTE : SoulStirring.EXPERIENCE;
            return Component.translatable("gui.nookworks.machine.status.no_reagent.detail",
                    Component.translatable(SoulStirring.kind(short_).translationKey()));
        }
        return stir == null || stir.catalyst() == null ? detail : Component.translatable("gui.nookworks.machine.status.no_reagent.detail",
                new net.minecraft.world.item.ItemStack(stir.catalyst()).getHoverName());
    }

    /**
     * The Compressor holding Graphite or Hardened Steel without the speed gear its pressing asks for says so, where
     * Nookworks' line said it waited for nine (or nothing): a hand may put them in at its screen without the gear (the
     * user, 2026-11-06), and the press then waits for it.
     */
    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "statusLine()Lnet/minecraft/network/chat/Component;", at = @At("RETURN"))
    private Component nooktech$needsGear(Component line) {
        return this.nooktech$waitingForGear().isEmpty() ? line : Component.translatable("gui.nooktech.status.compressor.needs_gear");
    }

    /**
     * The first of the Compressor's inputs whose pressing asks for a speed gear its fitting (a slot of the menu, synced)
     * does not hold, while it presses nothing; empty for none, or another machine.
     */
    @Unique
    private ItemStack nooktech$waitingForGear() {
        if (this.menu.layout() != dev.nookworks.machine.MachineLayout.COMPRESSOR || this.menu.status() != dev.nookworks.machine.MachineStatus.IDLE
                && this.menu.status() != dev.nookworks.machine.MachineStatus.NEEDS_NINE) {
            return ItemStack.EMPTY;
        }
        int fitting = this.nooktech$menu().nooktech$upgradeSlot();
        ItemStack gear = fitting >= 0 ? this.menu.slots.get(fitting).getItem() : ItemStack.EMPTY;
        for (int i = 0; i < this.menu.layout().slotCount(); i++) {
            ItemStack in = this.menu.slots.get(i).getItem();
            if (!this.menu.layout().spots().get(i).output() && !in.isEmpty() && !Renewables.gate(in).admits(gear)) {
                return in;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * The Stirring Tank's Liquid tab names the add-on's two tanks after its own (machine.SoulStirring.Liquids): their
     * icons and names for its selector; everything else is Nookworks' as it was. The Generator's names its lava tank the
     * same (machine.GeneratorLava.Liquids).
     */
    @ModifyArg(method = "init()V", at = @At(value = "INVOKE",
            target = "Ldev/nookworks/client/gui/tab/ScreenTabs;liquidChoices(Ldev/nookworks/client/gui/tab/ScreenTabs$LiquidChoices;)V"))
    private ScreenTabs.LiquidChoices nooktech$soulChoices(ScreenTabs.LiquidChoices own) {
        boolean lava = ((GeneratorLava.Shown) this.menu).nooktech$lavaShown();
        if (!lava && !((SoulStirring.Shown) this.menu).nooktech$soulTanks()) {
            return own;
        }
        int first = this.menu.layout().tanks().size();
        java.util.function.IntFunction<dev.nooktech.machine.TankKind> ours = lava ? tank -> dev.nooktech.machine.TankKind.LAVA : SoulStirring::kind;
        return new ScreenTabs.LiquidChoices() {
            @Override
            public void icon(GuiGraphicsExtractor g, int tank, int x, int y) {
                if (tank < first) {
                    own.icon(g, tank, x, y);
                } else {
                    dev.nooktech.client.TecIcons.tank(g, ours.apply(tank - first), x, y, false);
                }
            }

            @Override
            public Component name(int tank) {
                return tank < first ? own.name(tank) : Component.translatable(ours.apply(tank - first).translationKey());
            }

            @Override
            public ItemStack drawHint() {
                return own.drawHint();
            }

            @Override
            public ItemStack pourHint() {
                // the Generator's bottom slot takes a Lava Bucket too: it turns among its own fuels' bottles and buckets
                return lava ? MachineHints.filledContainer(GeneratorLava.poured()) : own.pourHint();
            }
        };
    }

    @Inject(method = "init()V", at = @At("TAIL"))
    private void nooktech$addSlider(CallbackInfo ci) {
        this.nooktech$slider = null;
        this.nooktech$till = null;
        if (this.nooktech$menu().nooktech$tills()) {
            // the Planter's tilling, under the redstone mode: on to off and back, shown at once
            TillButton till = this.addRenderableWidget(new TillButton(() -> this.nooktech$menu().nooktech$tilling(), () -> {
                boolean on = !this.nooktech$menu().nooktech$tilling();
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, UpgradeMenu.TILL_BUTTON);
                this.nooktech$menu().nooktech$predictTilling(on);
            }));
            this.nooktech$till = till;
            ((TabbedScreen) (Object) this).tabs().addSetting(till, till::label);
        }
        // the Stirring Tank's two tanks of ours stand in its row now, drawn by Nookworks (client.SoulTankGauges)
        if (this.nooktech$menu().nooktech$kind() != Upgrades.Kind.POWER) {
            return;
        }
        StepSlider slider = this.addRenderableWidget(new StepSlider(0, 0, UpgradeScreenParts.SLIDER_W, Upgrades.POWER_SPEED.length,
                Component.translatable("gui.nooktech.power"), () -> this.nooktech$menu().nooktech$power(), step -> {
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, UpgradeMenu.POWER_BUTTON + step);
                    this.nooktech$menu().nooktech$predictPower(step);
                }));
        this.nooktech$slider = slider;
        ((TabbedScreen) (Object) this).tabs().addSetting(slider, () -> UpgradeScreenParts.label(slider.shown()));
    }

    @Inject(method = "extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("TAIL"))
    private void nooktech$sliderTooltip(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (this.nooktech$slider != null) {
            this.nooktech$slider.setTooltip(this.nooktech$sliderTooltip.at(this.nooktech$slider.shown()));
        }
    }

    /** Drawn in the slot's widget, as Nookworks draws its own slots since 26.4 (its DrawnSlot, the screen's drawSlot). */
    @Inject(method = "drawSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ldev/nookworks/client/gui/DrawnSlot;)V", at = @At("HEAD"),
            cancellable = true)
    private void nooktech$hintUpgrade(GuiGraphicsExtractor g, DrawnSlot drawn, CallbackInfo ci) {
        Slot slot = drawn.slot();
        if (slot instanceof UpgradeSlot upgrade && !slot.hasItem()) {
            MachineStyle.ghost(g, UpgradeScreenParts.hint(upgrade.kind), slot.x, slot.y);
            ci.cancel();
        }
    }

    /**
     * An empty fitting says what it takes, as Nookworks' own fitting slots do (the Sifter's mesh): its hint is only for
     * the layout's slots, and ours comes after the inventory. Only where nothing else has a word there.
     */
    @Inject(method = "tooltipAt(II)Ljava/util/List;", at = @At("RETURN"))
    private void nooktech$whatItTakes(int mouseX, int mouseY, CallbackInfoReturnable<List<Component>> cir) {
        List<Component> lines = cir.getReturnValue();
        if (lines.isEmpty() && this.getRawHoveredSlot() instanceof UpgradeSlot upgrade && !upgrade.hasItem()) {
            lines.add(UpgradeScreenParts.takes(upgrade.kind));
        }
    }
}

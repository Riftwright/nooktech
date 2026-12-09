package dev.nooktech.mixin.client;

import java.util.List;
import java.util.Optional;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nooktech.client.UpgradeScreenParts;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nooktech.upgrade.UpgradeSlot;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.client.gui.DrawnSlot;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.PrintingPressScreen;
import dev.nookworks.poster.PrintingPressMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The Printing Press's gear slot, in its Add-on tab (framed in brass by Nookworks' tabs): a faded gear in it while empty
 * and what it takes on hover (as MachineScreenMixin does). The press's screen works out the power a tick takes itself,
 * from Nookworks' base figure, and the client has no machine to scale it by: the gear in the fitting does it here, so its
 * power line, its gauge's colour and its status say what a geared press draws (with a velarium gear, 640 FE/t, not 20).
 */
@Mixin(PrintingPressScreen.class)
abstract class PrintingPressScreenMixin extends AbstractContainerScreen<PrintingPressMenu> {
    protected PrintingPressScreenMixin(PrintingPressMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 224);
    }

    /** Drawn in the slot's widget, as Nookworks draws its own slots since 26.4 (its DrawnSlot, the screen's drawSlot). */
    @Inject(method = "drawSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ldev/nookworks/client/gui/DrawnSlot;)V", at = @At("HEAD"),
            cancellable = true)
    private void nooktech$hintGear(GuiGraphicsExtractor g, DrawnSlot drawn, CallbackInfo ci) {
        Slot slot = drawn.slot();
        if (slot instanceof UpgradeSlot upgrade && !slot.hasItem()) {
            MachineStyle.ghost(g, UpgradeScreenParts.hint(upgrade.kind), slot.x, slot.y);
            ci.cancel();
        }
    }

    /**
     * The empty fitting says what it takes: the press's own hints are only for its own slots. Its screen's own tooltips
     * are set before its slots' since 26.4 (the first one set is the one shown).
     */
    @Inject(method = "extractTooltip(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V", at = @At("HEAD"), cancellable = true)
    private void nooktech$whatItTakes(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
        if (this.getRawHoveredSlot() instanceof UpgradeSlot upgrade && !upgrade.hasItem() && this.menu.getCarried().isEmpty()) {
            g.setTooltipForNextFrame(this.font, List.of(UpgradeScreenParts.takes(upgrade.kind)), Optional.empty(), mouseX, mouseY);
            ci.cancel();
        }
    }

    @ModifyExpressionValue(method = {"extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            "tone()Ldev/nookworks/machine/MachineStatus$Tone;", "statusLine()Lnet/minecraft/network/chat/Component;",
            "extractTooltip(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"},
            at = @At(value = "INVOKE", target = "Ldev/nookworks/machine/MachineTuning;workEnergy(I)I"))
    private int nooktech$geared(int energy) {
        return Upgrades.scaledEnergy(energy, this.nooktech$gear().energy());
    }

    /** The gear in the fitting, as the client has it from the slot's sync; none with upgrades off. */
    @Unique
    private SpeedGear nooktech$gear() {
        int index = ((UpgradeMenu) this.menu).nooktech$upgradeSlot();
        return index < 0 ? SpeedGear.NONE : SpeedGear.orNone(this.menu.slots.get(index).getItem());
    }
}

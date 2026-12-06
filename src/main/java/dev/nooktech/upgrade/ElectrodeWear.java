package dev.nooktech.upgrade;

import dev.nooktech.registry.TecAttachments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * An electrode wears a point of its durability for each electrolysis its cell finishes; used up, it is gone, with the
 * sound of a tool breaking, and the cell goes on at Nookworks' own pace. One without durability (velarium) never wears.
 */
public final class ElectrodeWear {
    public static void wear(BlockEntity cell, ServerLevel level) {
        if (Upgrades.kindOf(cell) != Upgrades.Kind.ELECTRODE) {
            return; // upgrades switched off: the electrode does nothing, so it wears nothing
        }
        MachineUpgrades fitted = cell.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        if (fitted == null || Electrode.of(fitted.part()) == null) {
            return;
        }
        ItemStack electrode = fitted.part();
        if (!electrode.isDamageableItem()) {
            return;
        }
        int damage = electrode.getDamageValue() + 1;
        if (damage >= electrode.getMaxDamage()) {
            fitted.setPart(ItemStack.EMPTY);
            level.playSound(null, cell.getBlockPos(), SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 0.6F, 1.2F);
        } else {
            electrode.setDamageValue(damage);
        }
        cell.setChanged();
    }

    private ElectrodeWear() {}
}

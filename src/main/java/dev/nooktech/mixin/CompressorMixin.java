package dev.nooktech.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import dev.nooktech.machine.Renewables;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.recycling.CompressorBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * Nookworks' Compressor presses nine at a time ({@code Compressing.TAKES}, a constant its code has inlined); the add-on's
 * pressings that take another number (sixteen Graphite into a Diamond, {@link Renewables#takes}) or a velarium speed gear
 * fitted ({@link Renewables#pressesIn}) are ready, and taken, by their own count - a pressing of nine as before. With no
 * velarium gear in it, no Graphite goes in through its faces: a hopper's would sit in its slot for nothing. Extends the
 * Compressor's own superclass for its slots (never constructed).
 */
@Mixin(CompressorBlockEntity.class)
abstract class CompressorMixin extends MachineBlockEntity {
    private CompressorMixin() {
        super(null, null, null, 0, 0, 0, 0);
    }

    /** A slot is ready with its pressing's own count in it, and the gear that pressing asks for fitted. */
    @ModifyReturnValue(method = "full(Lnet/minecraft/server/level/ServerLevel;I)Z", at = @At("RETURN"))
    private boolean nooktech$full(boolean full, ServerLevel level, int slot) {
        ItemStack in = this.items.get(slot);
        int takes = Renewables.takes(in);
        if (takes == Renewables.NINE && !Renewables.gated(in)) {
            return full;
        }
        return in.getCount() >= takes && Renewables.pressesIn(this, in) && !CompressorBlockEntity.resultOf(level, in).isEmpty();
    }

    /** What a press takes: its pressing's own count. */
    @WrapOperation(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/recycling/CompressorBlockEntity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private static void nooktech$takes(ItemStack in, int nine, Operation<Void> shrink) {
        shrink.call(in, nine == Renewables.NINE ? Renewables.takes(in) : nine);
    }

    /**
     * Graphite only into one with a velarium gear fitted, Hardened Steel only with a netherite or velarium one, through its
     * faces: a hopper's or a pipe's would sit in its slot for nothing. A hand puts them in at its screen whatever is fitted,
     * as its screen's client judges - it is not told what is fitted, and asked of the slots the two differed (Nookworks'
     * check, r21): the press waits for the gear.
     */
    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return super.canPlaceItemThroughFace(slot, stack, side) && Renewables.pressesIn(this, stack);
    }
}

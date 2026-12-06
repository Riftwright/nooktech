package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nooktech.registry.TecFluids;
import dev.nookworks.fluid.CopperTankBlockEntity;
import net.minecraft.world.level.material.Fluid;

/**
 * Nookworks' Copper Tank holds the add-on's coal tar, creosote oil and benzene too, as its pipes carry them
 * (CopperPipeMixin): a tank of tar beside the Coke Oven, of creosote beside the Tar Still, of benzene on its Condenser,
 * filled and drawn by bucket and bottle.
 */
@Mixin(CopperTankBlockEntity.class)
abstract class CopperTankMixin {
    @ModifyReturnValue(method = "holds(Lnet/minecraft/world/level/material/Fluid;)Z", at = @At("RETURN"))
    private static boolean nooktech$holdsTar(boolean holds, Fluid fluid) {
        return holds || fluid.isSame(TecFluids.COAL_TAR.get()) || fluid.isSame(TecFluids.CREOSOTE_OIL.get())
                || fluid.isSame(TecFluids.BENZENE.get());
    }
}

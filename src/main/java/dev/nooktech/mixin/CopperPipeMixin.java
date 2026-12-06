package dev.nooktech.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nooktech.registry.TecFluids;
import dev.nookworks.fluid.CopperPipeBlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Nookworks' Copper Pipe carries the add-on's coal tar, creosote oil and benzene too, beside its water and oils: the Coke
 * Oven's tar to the Tar Still, the still's creosote and benzene to a tank.
 */
@Mixin(CopperPipeBlockEntity.class)
abstract class CopperPipeMixin {
    @ModifyReturnValue(method = "carries(Lnet/neoforged/neoforge/transfer/fluid/FluidResource;)Z", at = @At("RETURN"))
    private boolean nooktech$carriesTar(boolean carries, FluidResource resource) {
        return carries || resource.getFluid() == TecFluids.COAL_TAR.get() || resource.getFluid() == TecFluids.CREOSOTE_OIL.get()
                || resource.getFluid() == TecFluids.BENZENE.get();
    }

    @ModifyReturnValue(method = "candidates()Ljava/util/List;", at = @At("RETURN"))
    private List<Fluid> nooktech$tarCandidates(List<Fluid> fluids) {
        List<Fluid> all = new ArrayList<>(fluids);
        all.add(TecFluids.COAL_TAR.get());
        all.add(TecFluids.CREOSOTE_OIL.get());
        all.add(TecFluids.BENZENE.get());
        return List.copyOf(all);
    }
}

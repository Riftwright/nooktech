package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.nooktech.upgrade.BoostedEnergy;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/**
 * An upgradable Nookworks machine's energy as the world sees it (its capability, Jade): {@link BoostedEnergy}, which
 * takes in as much more a tick as the upgrade draws. Its Jade line is read as the machine (mixin.JadeServerMixin).
 */
@Mixin(MachineBlockEntity.class)
abstract class MachineBlockEntityMixin {
    @Unique
    private SimpleEnergyHandler nooktech$boosted;

    @Inject(method = "energy()Lnet/neoforged/neoforge/transfer/energy/SimpleEnergyHandler;", at = @At("RETURN"), cancellable = true)
    private void nooktech$boosted(CallbackInfoReturnable<SimpleEnergyHandler> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (Upgrades.kindOf(self) == null) {
            return;
        }
        if (this.nooktech$boosted == null) {
            this.nooktech$boosted = BoostedEnergy.over(self, cir.getReturnValue());
        }
        cir.setReturnValue(this.nooktech$boosted);
    }
}

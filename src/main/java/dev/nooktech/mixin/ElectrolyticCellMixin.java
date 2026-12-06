package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.nooktech.upgrade.ElectrodeWear;
import dev.nookworks.machine.ElectrolyticCellBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Each electrolysis the Electrolytic Cell finishes wears its electrode a point (ElectrodeWear), as it makes its result. */
@Mixin(ElectrolyticCellBlockEntity.class)
abstract class ElectrolyticCellMixin {
    @Inject(method = "work(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Z", at = @At(value = "INVOKE",
            target = "Ldev/nookworks/machine/Electrolysis;output(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private void nooktech$wearElectrode(ServerLevel level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        ElectrodeWear.wear((BlockEntity) (Object) this, level);
    }
}

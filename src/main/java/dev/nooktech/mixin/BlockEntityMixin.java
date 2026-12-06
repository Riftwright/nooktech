package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nooktech.upgrade.Upgrades;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Nookworks machine's fitted gear or electrode comes out where vanilla spills a removed block's container
 * (BlockEntity.preRemoveSideEffects): every removal with side effects runs it - broken with the right tool or none, in
 * creative, blown up, a Recycler's body taken with its intake - and Nookworks' own overrides pass it on. The part came
 * back before only with the block's drops (none broken by hand or in creative) and from an explosion's list, which also
 * names the blocks a blast leaves standing: a creeper with mob griefing off popped the gears out of standing machines.
 */
@Mixin(BlockEntity.class)
abstract class BlockEntityMixin {
    @Inject(method = "preRemoveSideEffects(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V", at = @At("HEAD"))
    private void nooktech$dropUpgrade(BlockPos pos, BlockState state, CallbackInfo ci) {
        Upgrades.dropPart((BlockEntity) (Object) this, pos);
    }
}

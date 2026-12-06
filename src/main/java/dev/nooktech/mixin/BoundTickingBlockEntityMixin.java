package dev.nooktech.mixin;

import dev.nookworks.machine.PlanterBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import dev.nooktech.upgrade.GearPace;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Every block entity's tick goes through here: an upgradable Nookworks machine ticks as the machine worked out
 * (MachineContext, as ticking), so the job lengths and power its tick asks Nookworks for come scaled by its upgrade -
 * each job's length chosen by its tick and let go once its progress is back at 0 after one (GearPace). Nookworks'
 * machines tick by several tickers of their own; this is the one place all of them pass. Anything else: untouched.
 */
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
abstract class BoundTickingBlockEntityMixin {
    @WrapOperation(method = "tick()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/BlockEntityTicker;tick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private void nooktech$asTheMachine(BlockEntityTicker<BlockEntity> ticker, Level level, BlockPos pos, BlockState state,
            BlockEntity entity, Operation<Void> original) {
        // Nookworks' machines, and its Planter, which is no MachineBlockEntity (its speed gear: the user, 2026-11-14)
        if ((entity instanceof MachineBlockEntity || entity instanceof PlanterBlockEntity) && !level.isClientSide()
                && Upgrades.kindOf(entity) != null) {
            MachineContext.tick(entity, () -> original.call(ticker, level, pos, state, entity));
            // its job done (or given up) this tick, the next takes a length of its own (the self-check of 2026-11-28)
            GearPace.ticked(entity);
            return;
        }
        original.call(ticker, level, pos, state, entity);
    }
}

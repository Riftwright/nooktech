package dev.nooktech.quench;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A cauldron of brine (塩水の大釜): a water cauldron given Nookworks' Salt, a salt a level, in three levels as water is -
 * what steel is quenched in ({@link SteelQuenching}). Rain does not fill it (it would only thin it); it puts out a burning
 * entity as water does, a level spent. A red-hot steel ingot that falls into it is quenched as one a hopper feeds. A water
 * bucket makes it plain water again; it has no bucket of its own.
 */
public class BrineCauldronBlock extends LayeredCauldronBlock {
    public BrineCauldronBlock(BlockBehaviour.Properties properties) {
        super(Biome.Precipitation.NONE, SteelQuenching.BRINE, properties);
    }

    /**
     * NeoForge refreshes a cauldron's capabilities only when it stops or starts being a cauldron at all; this one has an
     * item handler a plain cauldron has not, so a cache that asked one is told when one turns into the other (as
     * Nookworks' oil cauldron does).
     */
    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            level.invalidateCapabilities(pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (!level.getBlockState(pos).is(this)) {
            SteelQuenching.forget(level, pos);
            level.invalidateCapabilities(pos);
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier,
            boolean isPrecise) {
        if (entity instanceof ItemEntity item) {
            if (item.getY() < pos.getY() + this.getContentHeight(state)) {
                SteelQuenching.fallenIn(level, pos, item);
            }
            return;
        }
        super.entityInside(state, level, pos, entity, effectApplier, isPrecise);
    }

    /**
     * A middle-click picks the Cauldron, as on vanilla's water cauldron (the r25 check of 2026-11-28: it picked nothing,
     * the block having no item of its own).
     */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(Items.CAULDRON);
    }
}

package dev.nooktech.cauldron;

import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A cauldron of one of the add-on's own liquids - coal tar, creosote oil, benzene ({@link TecCauldrons}) - as Nookworks'
 * cauldrons of its liquids are: a bucket's worth in three levels, filled by its bucket or a pipe and taken back by an
 * empty bucket or a pipe, a comparator reading its level as a water cauldron's; rain and dripstone fill none of it, and
 * it puts out no fire. Its surface is drawn in the liquid's still texture, as the Liquid Cauldron draws one
 * (tools/gen_models_cauldrons.py).
 */
public class TecCauldronBlock extends LayeredCauldronBlock {
    public TecCauldronBlock(CauldronInteraction.Dispatcher interactions, BlockBehaviour.Properties properties) {
        super(Biome.Precipitation.NONE, interactions, properties);
    }

    /** What stands in it is not put out (a cauldron of water's way), nor is the cauldron drawn down by it. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier,
            boolean isPrecise) {
    }

    /**
     * A middle-click picks the Cauldron, as on vanilla's filled cauldrons (the r25 check of 2026-11-28: it picked nothing,
     * the block having no item of its own).
     */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(Items.CAULDRON);
    }
}

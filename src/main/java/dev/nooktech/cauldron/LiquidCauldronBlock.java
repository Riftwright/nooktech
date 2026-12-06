package dev.nooktech.cauldron;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A cauldron of a liquid that has none of its own (液体入りの大釜; the user, 2026-11-10: 「液体全般を大釜に入るように
 * できませんか？」): any other mod's liquid with a bucket and no cauldron of its own ({@link LiquidCauldrons#takes}) - the
 * add-on's coal tar, creosote oil and benzene have cauldrons of their own since 2026-11-10 ({@link TecCauldrons}), and
 * one of those an earlier build put in a Liquid Cauldron becomes its own cauldron as it loads or is next used
 * ({@link LiquidCauldronBlockEntity#becomeOwn}). Which liquid it holds is its block entity's
 * ({@link LiquidCauldronBlockEntity}); its surface is drawn in that liquid's still texture and tint
 * (client.LiquidCauldronRenderer), over vanilla's empty cauldron.
 * <p>
 * As Nookworks' cauldrons of its own liquids are (its LiquidCauldronBlock): a bucket's worth in three levels, filled by
 * the liquid's bucket and taken back by an empty bucket, a comparator reading its level as a water cauldron's; rain and
 * dripstone fill none of it and it puts out no fire. No bottles go in or come out (a level is a third of a bucket and a
 * bottle a quarter).
 */
public class LiquidCauldronBlock extends LayeredCauldronBlock implements EntityBlock {
    public LiquidCauldronBlock(BlockBehaviour.Properties properties) {
        super(Biome.Precipitation.NONE, LiquidCauldrons.LIQUID, properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LiquidCauldronBlockEntity(pos, state);
    }

    /**
     * Holding one of the add-on's own liquids (from an earlier build), it becomes that liquid's cauldron first, and what
     * was used on it is used on that: nothing done to it is lost. On the client the server's answer is waited for.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof LiquidCauldronBlockEntity cauldron && TecCauldrons.cauldronOf(cauldron.fluid()) != null) {
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (cauldron.becomeOwn()) {
                return level.getBlockState(pos).useItemOn(stack, level, player, hand, hit);
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** The tick its block entity asks for as it loads holding one of the add-on's own liquids: it becomes that liquid's cauldron. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof LiquidCauldronBlockEntity cauldron) {
            cauldron.becomeOwn();
        }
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

    /**
     * NeoForge refreshes a cauldron's capabilities only when it stops or starts being one of the cauldrons it knows; this
     * one has a fluid handler of its own, so a pipe's cache that asked the empty cauldron is told when it turns into this
     * one and back (as the add-on's Brine Cauldron and Nookworks' oil cauldron do).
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
            level.invalidateCapabilities(pos);
        }
    }
}

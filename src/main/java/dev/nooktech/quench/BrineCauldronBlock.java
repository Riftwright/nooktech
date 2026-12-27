package dev.nooktech.quench;

import java.util.Locale;

import dev.nookworks.rope.HeldClick;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.InsideBlockEffectType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A cauldron of brine (塩水の大釜): a water cauldron given Nookworks' Salt, a salt a level, in three levels as water is -
 * what steel is quenched in ({@link SteelQuenching}). Rain does not fill it (it would only thin it); it puts out a burning
 * entity as water does, a level spent. A red-hot steel ingot that falls into it is quenched as one a hopper feeds. A water
 * bucket makes it plain water again; it has no bucket of its own. What it quenched lies in it until a hand takes it or a
 * hopper draws it out ({@link #INGOT}): a cauldron is no machine, and puts nothing out by itself (the user, 2026-12-27;
 * Nookworks' oil cauldron the same).
 */
public class BrineCauldronBlock extends LayeredCauldronBlock {
    /** The ingot lying in the cauldron. */
    public enum Ingot implements StringRepresentable {
        NONE,
        HARDENED,
        /** Hardened steel in a cauldron whose last brine is spent: nothing but the ingot in it, whatever {@link #LEVEL} says (1). */
        HARDENED_DRY,
        /** One that came too late, cooled into a Steel Ingot. */
        PLAIN,
        /** And that with the last of the brine gone, spent on something burning (a cooled ingot spends none itself). */
        PLAIN_DRY;

        /** The same ingot with no brine left round it. */
        Ingot dry() {
            return switch (this) {
                case NONE -> NONE;
                case HARDENED, HARDENED_DRY -> HARDENED_DRY;
                case PLAIN, PLAIN_DRY -> PLAIN_DRY;
            };
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Ingot> INGOT = EnumProperty.create("ingot", Ingot.class);

    public BrineCauldronBlock(BlockBehaviour.Properties properties) {
        super(Biome.Precipitation.NONE, SteelQuenching.BRINE, properties);
        this.registerDefaultState(this.defaultBlockState().setValue(INGOT, Ingot.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(INGOT);
    }

    /** The levels of brine in it: none once the last is spent and only an ingot lies there. */
    public static int brine(BlockState state) {
        Ingot ingot = state.getValue(INGOT);
        return ingot == Ingot.HARDENED_DRY || ingot == Ingot.PLAIN_DRY ? 0 : state.getValue(LEVEL);
    }

    @Override
    protected double getContentHeight(BlockState state) {
        return brine(state) == 0 ? FLOOR_LEVEL / 16.0 : super.getContentHeight(state);
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return brine(state);
    }

    /** With an ingot in it, a click takes the ingot, whatever is in hand: a bucket of water fills it at the next. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        return state.getValue(INGOT) != Ingot.NONE ? InteractionResult.TRY_WITH_EMPTY_HAND : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(INGOT) == Ingot.NONE) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        // not with the press that dipped it: a creative player's hand, empty since
        if (!level.isClientSide() && !HeldClick.emptied(player)) {
            SteelQuenching.takeByHand(level, pos, player);
        }
        return InteractionResult.SUCCESS;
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

    /** Broken or blown up with an ingot in it, it leaves the ingot, as a chest its things; a piston takes it along. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (!level.getBlockState(pos).is(this)) {
            SteelQuenching.forget(level, pos);
            level.invalidateCapabilities(pos);
            if (!movedByPiston && state.getValue(INGOT) != Ingot.NONE) {
                SteelQuenching.putOut(level, pos, SteelQuenching.lyingIn(state));
            }
        }
    }

    /**
     * A red-hot ingot fallen in is quenched; anything else burning is put out, a level spent, as in vanilla's cauldron of
     * water - by our own hand, since vanilla's makes a plain cauldron of the last level and would throw out the ingot
     * lying in it.
     */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier,
            boolean isPrecise) {
        if (entity instanceof ItemEntity item) {
            if (item.getY() < pos.getY() + this.getContentHeight(state)) {
                SteelQuenching.fallenIn(level, pos, item);
            }
            return;
        }
        if (brine(state) == 0) {
            return;
        }
        if (level instanceof ServerLevel server) {
            BlockPos at = pos.immutable();
            effectApplier.runBefore(InsideBlockEffectType.EXTINGUISH, e -> {
                if (e.isOnFire() && e.mayInteract(server, at)) {
                    SteelQuenching.spendLevel(server, at);
                }
            });
        }
        effectApplier.apply(InsideBlockEffectType.EXTINGUISH);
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

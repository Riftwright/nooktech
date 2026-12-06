package dev.nooktech.dye;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.block.Clicks;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/**
 * See {@link DyeWorksBlockEntity}. A framed cabinet of the add-on's dark steel, a round sight glass in its front showing
 * the liquor of the dye it is making ({@link #LIQUOR}, tinted: client/DyeWorksTint), dark glass while it makes none; its
 * benzene and methanol inlets on its sides, a vat's hatch on its lid. A bucket or a bottle of benzene or of methanol used
 * on it pours into its tanks; anything else - an empty bucket or bottle too - opens its screen.
 */
public class DyeWorksBlock extends TecMachineBlock {
    /** The liquor in its sight glass: the dye in work, or none. */
    public static final EnumProperty<Liquor> LIQUOR = EnumProperty.create("liquor", Liquor.class);

    public DyeWorksBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(LIQUOR, Liquor.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIQUOR);
    }

    /** Its liquor stirred, now and then while it works. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.DYE_WORKS_RUN.get() : null;
    }

    /**
     * A bucket or bottle of benzene pours into its benzene tank, a bucket or Bottle of Methanol into its methanol - the
     * empty one handed back - or why not is said (full, or a liquid it does not take); anything else opens its screen,
     * an empty bucket or bottle too: nothing is drawn out of a machine by a click (the rule of 2026-11-08), and its
     * liquids are for its dyes.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof DyeWorksBlockEntity works) || !poursLiquid(stack)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS; // the client does not know how full it is: the server decides
        }
        if (stack.is(ModOil.METHANOL.get())) {
            if (!Move.insertExactly(works.fluids(), FluidResource.of(MethanolStore.bottled()), MethanolStore.BOTTLE)) {
                return refused(player);
            }
            return poured(level, pos, player, hand, stack);
        }
        Fluid bottled = Bottles.fluidOf(stack);
        if (bottled != null) {
            if (!Move.insertExactly(works.fluids(), FluidResource.of(bottled), TecFluids.BOTTLE)) {
                return refused(player);
            }
            return poured(level, pos, player, hand, stack);
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, pos, works.fluids(), null)) {
            return InteractionResult.SUCCESS;
        }
        return refused(player);
    }

    /** A filled bucket or bottle of any liquid (Nookworks' bottle table), or another mod's container holding one. */
    private static boolean poursLiquid(ItemStack stack) {
        return Bottles.fluidOf(stack) != null || !FluidUtil.getFirstStackContained(stack).isEmpty();
    }

    private static InteractionResult poured(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack) {
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    /** A click that moved nothing, said over the hotbar (the click rules: none refused without a word). */
    private static InteractionResult refused(Player player) {
        player.sendOverlayMessage(Component.translatable("message.nooktech.dye_works.cannot"));
        return Clicks.REFUSED;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DyeWorksBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.DYE_WORKS.get(), DyeWorksBlockEntity::serverTick);
    }

    /** What its sight glass shows: no liquor, or the dye in work's. */
    public enum Liquor implements StringRepresentable {
        NONE, RED, ORANGE, YELLOW, LIME, GREEN, CYAN, LIGHT_BLUE, BLUE, PURPLE, MAGENTA, PINK, BROWN;

        public static Liquor of(Dye dye) {
            return values()[dye.ordinal() + 1];
        }

        /** Its dye, or null for none. */
        public @Nullable Dye dye() {
            return this == NONE ? null : Dye.ALL[this.ordinal() - 1];
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}

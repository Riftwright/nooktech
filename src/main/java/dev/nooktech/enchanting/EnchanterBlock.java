package dev.nooktech.enchanting;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.block.Clicks;
import dev.nookworks.experience.ExperienceBottling;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/** See {@link EnchanterBlockEntity}. */
public class EnchanterBlock extends TecMachineBlock {
    /** On its lower cabinet, its frame carried up under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    public EnchanterBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Its book's pages turning now and then while it enchants. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.ENCHANTER_RUN.get() : null;
    }

    /**
     * While it works, glyphs drift into its book as into an enchanting table's: from the bookshelves round it (vanilla's
     * {@link EnchantingTableBlock#BOOKSHELF_OFFSETS}), and now and then from the air over it. The book lies open on the
     * lid of its lower cabinet, as low as an enchanting table's floats.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (!state.getValue(MachineBlockEntity.RUNNING)) {
            return;
        }
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            if (random.nextInt(16) == 0 && EnchantingTableBlock.isValidBookShelf(level, pos, offset)) {
                level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.35, pos.getZ() + 0.5,
                        offset.getX() + random.nextFloat() - 0.5, offset.getY() - random.nextFloat() - 0.6, offset.getZ() + random.nextFloat() - 0.5);
            }
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5,
                    (random.nextFloat() - 0.5) * 1.6, random.nextFloat() * 0.6, (random.nextFloat() - 0.5) * 1.6);
        }
    }

    /**
     * A bucket or bottle of Liquid Experience (or another mod's container of #c:experience) pours in, the empty given
     * back, as Nookworks' Repair Box takes one; any other liquid is turned away with a word and kept in hand. An empty
     * bucket takes nothing out and, as anything else in hand, goes on to the machine's slots or its screen.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        FluidStack liquid = liquidIn(stack);
        if (liquid.isEmpty() || !(level.getBlockEntity(pos) instanceof EnchanterBlockEntity machine)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!liquid.is(ExperienceFluids.EXPERIENCE)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.nooktech.enchanter.experience_only"));
            }
            return Clicks.REFUSED;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS; // the client does not know how full it is: the server decides
        }
        if (machine.pourFrom(player, hand, stack)) {
            return InteractionResult.SUCCESS;
        }
        player.sendOverlayMessage(Component.translatable("message.nooktech.enchanter.no_room", TecText.number(machine.experience()),
                TecText.number(EnchanterBlockEntity.TANK)));
        return Clicks.REFUSED; // and the bucket or bottle stays as it was
    }

    /** The liquid a filled bottle or bucket (or another mod's container) would pour; empty for anything else. */
    private static FluidStack liquidIn(ItemStack stack) {
        if (stack.is(ModItems.LIQUID_EXPERIENCE_BOTTLE.get())) {
            return new FluidStack(ExperienceFluids.SOURCE.get(), ExperienceBottling.BOTTLE);
        }
        return FluidUtil.getFirstStackContained(stack);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnchanterBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.ENCHANTER.get(), EnchanterBlockEntity::serverTick);
    }
}

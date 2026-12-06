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
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/**
 * See {@link EnchantmentExtractorBlockEntity}. On the lid of its lower cabinet, a dark steel bed whose brass clamp holds
 * the item being worked (drawn by EnchantmentExtractorRenderer), and facing it across the lid a small lectern with an
 * open book: while it works, glyphs drift off the item into the book, as into an enchanting table's.
 */
public class EnchantmentExtractorBlock extends TecMachineBlock {
    /** On its lower cabinet, its frame carried up under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    /** Where the item lies in its clamp and where the book stands, in pixels of the model drawn facing south. */
    private static final Vec3 ITEM = new Vec3(5.5, 13.5, 8.0);
    private static final Vec3 BOOK = new Vec3(12.5, 14.5, 8.0);

    public EnchantmentExtractorBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** A grindstone's rasp and a page turned, now and then while it works. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.ENCHANTMENT_EXTRACTOR_RUN.get() : null;
    }

    /**
     * While it works, glyphs flow from the item in the clamp to the book on the lectern: vanilla's enchanting glyphs,
     * which drift from where they start to where they are sent, started over the item and sent into the book.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (!state.getValue(MachineBlockEntity.RUNNING)) {
            return;
        }
        Direction facing = state.getValue(FACING);
        Vec3 book = at(pos, facing, BOOK);
        for (int i = 0; i < 2; i++) {
            Vec3 from = at(pos, facing, ITEM.add((random.nextFloat() - 0.5) * 4, random.nextFloat() * 1.5, (random.nextFloat() - 0.5) * 5));
            level.addParticle(ParticleTypes.ENCHANT, book.x, book.y, book.z, from.x - book.x, from.y - book.y, from.z - book.z);
        }
    }

    /**
     * The point {@code pixel} of the model drawn facing south, in the world, the model turned to {@code facing}; the other
     * lower cabinets' particles are placed by it too (the sifter's fines, the brewer's corks, the fishing machine's bobber).
     */
    public static Vec3 at(BlockPos pos, Direction facing, Vec3 pixel) {
        double right = pixel.x / 16.0 - 0.5; // the model's east, when it faces south
        double front = pixel.z / 16.0 - 0.5; // the model's south
        Direction side = facing.getCounterClockWise();
        return new Vec3(pos.getX() + 0.5 + side.getStepX() * right + facing.getStepX() * front, pos.getY() + pixel.y / 16.0,
                pos.getZ() + 0.5 + side.getStepZ() * right + facing.getStepZ() * front);
    }

    /**
     * A bucket or bottle of Liquid Experience pours in, the empty given back, as the Enchanter takes one; any other
     * liquid is turned away with a word and kept in hand. Anything else goes on to its slots or its screen.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        FluidStack liquid = liquidIn(stack);
        if (liquid.isEmpty() || !(level.getBlockEntity(pos) instanceof EnchantmentExtractorBlockEntity machine)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!liquid.is(ExperienceFluids.EXPERIENCE)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.nooktech.enchantment_extractor.experience_only"));
            }
            return Clicks.REFUSED;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (machine.pourFrom(player, hand, stack)) {
            return InteractionResult.SUCCESS;
        }
        player.sendOverlayMessage(Component.translatable("message.nooktech.enchantment_extractor.no_room", TecText.number(machine.experience()),
                TecText.number(EnchantmentExtractorBlockEntity.TANK)));
        return Clicks.REFUSED;
    }

    private static FluidStack liquidIn(ItemStack stack) {
        if (stack.is(ModItems.LIQUID_EXPERIENCE_BOTTLE.get())) {
            return new FluidStack(ExperienceFluids.SOURCE.get(), ExperienceBottling.BOTTLE);
        }
        return FluidUtil.getFirstStackContained(stack);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnchantmentExtractorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, TecBlockEntities.ENCHANTMENT_EXTRACTOR.get(), EnchantmentExtractorBlockEntity::serverTick);
    }
}

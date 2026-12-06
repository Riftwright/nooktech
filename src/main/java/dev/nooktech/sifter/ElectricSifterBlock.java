package dev.nooktech.sifter;

import java.util.Locale;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nooktech.enchanting.EnchantmentExtractorBlock;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * See {@link ElectricSifterBlockEntity}. Its tray stands on its lid, the block being sifted heaped on it in that block's
 * own colours while one is in ({@link #HEAP}); while it sifts, fines drift down past the tray's springs.
 * <p>
 * Solid as a block to stand on, to bump into and to hold a chest under it shut, but drawn as the lower cabinet it is: it
 * hides of the blocks round it only what its model closes - its foot ({@link #getOcclusionShape}).
 */
public class ElectricSifterBlock extends TecMachineBlock {
    /** On its lower cabinet, its frame carried up under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    /** What is heaped on its tray: what waits in its input, by the block it is, or none. */
    public static final EnumProperty<Heap> HEAP = EnumProperty.create("heap", Heap.class);

    /**
     * What it hides of its neighbours' faces: its foot alone - its base and the rims and posts round it, which close the
     * block's bottom and the lowest two pixels of each side. Taken for a whole block (its shape, unless told), it hid the
     * faces of the ground it was set into (the user, 2026-11-08: 「電動ふるい機を埋めると、なぜか周りのブロックのテクスチャが
     * 消えて、地面が透ける」): its sides stand a pixel in from the block's edge, open over its lid, and through that the
     * blocks beside it showed no face - the world seen through them.
     */
    private static final VoxelShape FOOT = Block.box(0, 0, 0, 16, 2, 16);

    public ElectricSifterBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(HEAP, Heap.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HEAP);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return FOOT;
    }

    /**
     * While it sifts, now and then a speck of what it sifts drifts down from just past the tray's rim, on one side or
     * another, past the springs it shakes on - a shaker that never shook looked switched off. The client's alone, from
     * its block state.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        Heap heap = state.getValue(HEAP);
        if (!state.getValue(MachineBlockEntity.RUNNING) || heap == Heap.NONE || random.nextInt(2) != 0) {
            return;
        }
        double along = 2.4 + random.nextDouble() * 11.2;  // in pixels, along a side of the tray (x 2..14)
        double past = random.nextBoolean() ? 1.6 : 14.4;  // just outside its rim
        Vec3 at = random.nextBoolean() ? new Vec3(past, 13.5, along) : new Vec3(along, 13.5, past);
        Vec3 speck = EnchantmentExtractorBlock.at(pos, front(state), at);
        level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, heap.dust()), speck.x, speck.y, speck.z, 0, 0, 0);
    }

    /**
     * The colour the fines on its front are tinted (tools/gen_models.py's electric_sifter, tint index 0: client/SifterTint),
     * from its state alone: what is heaped on its tray's own lit tone ({@link Heap#fines}), so the chute under the tray
     * shows what the tray holds; gravel's with nothing heaped.
     */
    public static int finesColour(BlockState state) {
        return state.getValue(HEAP).fines();
    }

    /** Its sieve shaking now and then while it sifts. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.ELECTRIC_SIFTER_RUN.get() : null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectricSifterBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.ELECTRIC_SIFTER.get(), ElectricSifterBlockEntity::serverTick);
    }

    /**
     * What its tray shows heaped (tools/textures/gen_tec.py's HEAPS draws each): the block waiting in its input, by
     * what it is - coarse and rooted dirt as dirt; what another mod adds to Nookworks' siftable tag as gravel - and the
     * block its fines drift down as.
     */
    public enum Heap implements StringRepresentable {
        NONE(() -> Blocks.AIR, 0xA09688), GRAVEL(() -> Blocks.GRAVEL, 0xA09688), SAND(() -> Blocks.SAND, 0xDBCFA3),
        RED_SAND(() -> Blocks.RED_SAND, 0xC46E2C), DIRT(() -> Blocks.DIRT, 0x966C4A), MUD(() -> Blocks.MUD, 0x5C5458),
        SOUL_SAND(() -> Blocks.SOUL_SAND, 0x665040), DEEPSLATE_GRAVEL(ModBlocks.DEEPSLATE_GRAVEL, 0x707078),
        NETHER_GRIT(ModBlocks.NETHER_GRIT, 0xA65242), END_GRAVEL(ModBlocks.END_GRAVEL, 0xECECB2),
        SALT(() -> Blocks.SNOW_BLOCK, 0xECE8E2);

        private final Supplier<? extends Block> dust;
        private final int fines;

        Heap(Supplier<? extends Block> dust, int fines) {
            this.dust = dust;
            this.fines = 0xFF000000 | fines;
        }

        /**
         * The colour its fines are drawn on the front in: its heap's lit tone on the tray (tools/textures/gen_tec.py's
         * HEAPS, the first of each four; the front's fines are drawn in greys under it: FINES_GREY); gravel's for none.
         */
        public int fines() {
            return this.fines;
        }

        /** What {@code input} shows as heaped on the tray. */
        public static Heap of(ItemStack input) {
            if (input.isEmpty()) {
                return NONE;
            }
            if (input.is(Items.SAND)) {
                return SAND;
            }
            if (input.is(Items.RED_SAND)) {
                return RED_SAND;
            }
            if (input.is(Items.DIRT) || input.is(Items.COARSE_DIRT) || input.is(Items.ROOTED_DIRT)) {
                return DIRT;
            }
            if (input.is(Items.MUD)) {
                return MUD;
            }
            if (input.is(Items.SOUL_SAND)) {
                return SOUL_SAND;
            }
            if (input.is(ModItems.DEEPSLATE_GRAVEL.get())) {
                return DEEPSLATE_GRAVEL;
            }
            if (input.is(ModItems.NETHER_GRIT.get())) {
                return NETHER_GRIT;
            }
            if (input.is(ModItems.END_GRAVEL.get())) {
                return END_GRAVEL;
            }
            if (input.is(ModItems.CRUDE_SALT.get())) {
                return SALT;
            }
            return GRAVEL;
        }

        /** The block its fines drift down as, coloured as that block's dust falls. */
        BlockState dust() {
            return this.dust.get().defaultBlockState();
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}

package dev.nooktech.steel;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;

/**
 * A brick furnace's controller: a steel door in its brickwork's front (the Coke Oven's, the Blast Furnace's tap hole),
 * see {@link BrickStructure}. Built whole ({@link #FORMED}) the furnace is drawn dressed in its steelwork
 * (client/BrickFurnaceRenderer), its door's sight glass glows with the fire while it works, and smoke goes up out of its
 * flue.
 */
public class BrickFurnaceBlock extends TecMachineBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    /** The Arc Furnace's electrodes' places on its roof, {x, z} in pixels facing south (tools/gen_models_steel.py's ELECTRODES). */
    static final double[][] ELECTRODES = {{8, 5.5}, {5, 10}, {11, 10}};
    private final BrickStructure structure;

    public BrickFurnaceBlock(BrickStructure structure, BlockBehaviour.Properties properties) {
        super(properties);
        this.structure = structure;
        this.registerDefaultState(this.defaultBlockState().setValue(FORMED, false));
    }

    public BrickStructure structure() {
        return this.structure;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FORMED);
    }

    /** The Blast Furnace roars with its blast; the Coke Oven, sealed and baking on its own gas, has a quieter sound of its own. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        if (!state.getValue(FORMED) || !state.getValue(MachineBlockEntity.RUNNING)) {
            return null;
        }
        return this.structure == BrickStructure.COKE_OVEN ? TecSounds.COKE_OVEN_RUN.get() : TecSounds.FURNACE_ROAR.get();
    }

    /**
     * Smoke while it works, out of its flue (BrickStructure#flue): the oven's gas at its standpipe's open head, flaming
     * there when it is flared tar and all (no still to draw its tar off: CokeOvenBlockEntity#keepsTar, the one rule for
     * what it does and how it looks), the furnace's top gas out
     * of its throat, a plume over it seen from far off. Every time the client asks: it asks a block only a few times a
     * second, and less was a puff every few seconds - a furnace that looked cold.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (!state.getValue(FORMED) || !state.getValue(MachineBlockEntity.RUNNING)) {
            return;
        }
        Vec3 flue = this.structure.flue(pos, front(state));
        if (this.structure == BrickStructure.COKE_OVEN) {
            // the head is four pixels across
            for (int i = 0; i < 2; i++) {
                level.addParticle(ParticleTypes.LARGE_SMOKE, flue.x + random.nextGaussian() * 0.05, flue.y + 0.05,
                        flue.z + random.nextGaussian() * 0.05, 0.0, 0.07, 0.0);
            }
            if (!CokeOvenBlockEntity.keepsTar()) {
                level.addParticle(ParticleTypes.FLAME, flue.x + random.nextGaussian() * 0.04, flue.y + 0.05,
                        flue.z + random.nextGaussian() * 0.04, 0.0, 0.02, 0.0);
            }
            return;
        }
        // the throat's funnel narrows to a third of a block
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, flue.x + random.nextGaussian() * 0.12, flue.y + 0.1,
                    flue.z + random.nextGaussian() * 0.12, 0.0, 0.07, 0.0);
        }
        level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, flue.x + random.nextGaussian() * 0.1, flue.y + 0.2,
                flue.z + random.nextGaussian() * 0.1, 0.0, 0.07, 0.0);
    }

    /**
     * Where pixel (x, y, z) of a one-block machine drawn facing south (as its model is) is, standing at {@code pos} facing
     * {@code front}.
     */
    static Vec3 inBlock(BlockPos pos, Direction front, double x, double y, double z) {
        Direction right = front.getCounterClockWise();
        double across = x / 16 - 0.5;
        double out = z / 16 - 0.5;
        return new Vec3(pos.getX() + 0.5 + across * right.getStepX() + out * front.getStepX(), pos.getY() + y / 16,
                pos.getZ() + 0.5 + across * right.getStepZ() + out * front.getStepZ());
    }

    /**
     * A full bucket or bottle on the Coke Oven's door is turned away, said why (it takes no liquid in); an empty one opens
     * its screen as anything else does - its tar is drawn off by a pipe, or at its gauge (the rule of 2026-11-08: nothing
     * drawn by a click on a machine). Not built, the door used shows its user where it falls short, on their own client
     * ({@link FurnaceGuide}).
     *
     * <p>Built, the door is not the Wrench's to turn (the user, 2026-12-14: 「まわらないようにして」): turned in its wall it
     * left the furnace unbuilt, for somebody who only meant to open it. The click is taken here, before the Wrench turns
     * it: a plain one opens the screen as anything else held does, a sneaking one does nothing. Not built, it turns.
     */
    @Override
    protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (level.isClientSide()) {
            FurnaceGuide.show(level, pos);
        }
        if (level.getBlockEntity(pos) instanceof CokeOvenBlockEntity oven && Liquids.poursLiquid(stack)) {
            return Liquids.click(level, pos, player, hand, oven.fluids());
        }
        if (state.getValue(FORMED) && stack.is(net.neoforged.neoforge.common.Tags.Items.TOOLS_WRENCH)) {
            return player.isSecondaryUseActive() ? net.minecraft.world.InteractionResult.CONSUME
                    : net.minecraft.world.InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return this.structure == BrickStructure.COKE_OVEN ? new CokeOvenBlockEntity(pos, state) : new BlastFurnaceBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return this.structure == BrickStructure.COKE_OVEN
                ? createTickerHelper(type, TecBlockEntities.COKE_OVEN.get(), CokeOvenBlockEntity::serverTick)
                : createTickerHelper(type, TecBlockEntities.BLAST_FURNACE.get(), BlastFurnaceBlockEntity::serverTick);
    }

    /** A machine of the steelworks with one block entity type and a ticker; for the Sinter Machine, Converter and Arc Furnace. */
    public static class Machine<E extends BlockEntity> extends TecMachineBlock {
        private final Supplier<BlockEntityType<E>> type;
        private final BlockEntityType.BlockEntitySupplier<E> factory;
        private final BlockEntityTicker<E> ticker;
        private final Supplier<SoundEvent> sound;

        public Machine(Supplier<BlockEntityType<E>> type, BlockEntityType.BlockEntitySupplier<E> factory, BlockEntityTicker<E> ticker,
                Supplier<SoundEvent> sound, BlockBehaviour.Properties properties) {
            super(properties);
            this.type = type;
            this.factory = factory;
            this.ticker = ticker;
            this.sound = sound;
        }

        @Override
        public @Nullable SoundEvent workSound(BlockState state) {
            return state.getValue(MachineBlockEntity.RUNNING) ? this.sound.get() : null;
        }

        /**
         * What shows it working, besides its lamp: the Converter blowing - sparks of metal thrown up out of its vessel's
         * mouth, and flame; the Arc Furnace arcing at its electrodes' feet, a wisp of smoke from its ports now and then (its
         * rig not drawn, under a block, at its slag door's sill instead); the Sinter Machine's bed smoking up through its
         * grate; the Tar Still's heat out of a louvre's slit on its sides now and then (its tar boils in its sight glass
         * besides: tools/gen_models_steel.py's tar_still_boil). Placed on their models (tools/gen_models_steel.py: the
         * Converter's vessel on its lower cabinet, CONVERTER_TOP; the Arc Furnace's ELECTRODES;
         * tools/textures/gen_tec_steel.py's arc_front and still_side), turned with the machine.
         */
        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            super.animateTick(state, level, pos, random);
            if (!state.getValue(MachineBlockEntity.RUNNING)) {
                return;
            }
            BlockEntityType<E> kind = this.type.get();
            if (kind == TecBlockEntities.CONVERTER.get()) {
                // its mouth: two pixels across in the middle of the vessel's nose, 15.5 pixels up
                Vec3 mouth = inBlock(pos, front(state), 8, 15.5, 8);
                for (int i = random.nextInt(2); i < 2; i++) {
                    level.addParticle(ParticleTypes.LAVA, mouth.x + random.nextGaussian() * 0.03, mouth.y, mouth.z + random.nextGaussian() * 0.03,
                            0.0, 0.0, 0.0);
                }
                level.addParticle(ParticleTypes.FLAME, mouth.x + random.nextGaussian() * 0.03, mouth.y + 0.02,
                        mouth.z + random.nextGaussian() * 0.03, 0.0, 0.03, 0.0);
            } else if (kind == TecBlockEntities.ARC_FURNACE.get()) {
                Direction front = front(state);
                if (!state.getValue(ArcFurnace.RIG)) {
                    // the rig not drawn (a block over it): the arc shows only at the slag door's sill, its slot on the front
                    // five pixels across, three up (tools/textures/gen_tec_steel.py's arc_front)
                    if (random.nextInt(2) == 0) {
                        Vec3 sill = inBlock(pos, front, 6.5 + Math.clamp(random.nextGaussian(), -1.0, 1.0) * 2.0, 3.5, 16.3);
                        level.addParticle(ParticleTypes.ELECTRIC_SPARK, sill.x, sill.y, sill.z, front.getStepX() * 0.04, 0.02,
                                front.getStepZ() * 0.04);
                    }
                    return;
                }
                for (double[] rod : ELECTRODES) {
                    Vec3 foot = inBlock(pos, front, rod[0], 16.2, rod[1]);
                    for (int i = random.nextInt(2); i < 2; i++) {
                        level.addParticle(ParticleTypes.ELECTRIC_SPARK, foot.x + random.nextGaussian() * 0.04, foot.y,
                                foot.z + random.nextGaussian() * 0.04, random.nextGaussian() * 0.04, 0.03, random.nextGaussian() * 0.04);
                    }
                }
                if (random.nextInt(3) == 0) {
                    double[] rod = ELECTRODES[random.nextInt(ELECTRODES.length)];
                    Vec3 port = inBlock(pos, front, rod[0], 16.2, rod[1]);
                    level.addParticle(ParticleTypes.SMOKE, port.x, port.y, port.z, 0.0, 0.02, 0.0);
                }
            } else if (kind == TecBlockEntities.SINTER_MACHINE.get()) {
                for (int i = 0; i < 2; i++) {
                    level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.02,
                            pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0.0, 0.02, 0.0);
                }
            } else if (kind == TecBlockEntities.TAR_STILL.get() && random.nextInt(4) == 0) {
                // one side or the other, out of either louvre's slit (rows 10 and 12, columns 3..12 of its side), just off
                // its panel and inside its frame's line, drifting out from it and up
                Direction front = front(state);
                boolean right = random.nextBoolean();
                Direction out = right ? front.getCounterClockWise() : front.getClockWise();
                double slit = random.nextBoolean() ? 5.5 : 3.5;
                Vec3 at = inBlock(pos, front, right ? 15.2 : 0.8, slit, 3 + random.nextDouble() * 10);
                level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, out.getStepX() * 0.02, 0.015, out.getStepZ() * 0.02);
            }
        }

        /** A full bucket or bottle on the Tar Still pours its tar in (Liquids); an empty one opens its screen. */
        @Override
        protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level,
                BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
                net.minecraft.world.phys.BlockHitResult hit) {
            if (level.getBlockEntity(pos) instanceof dev.nooktech.tar.TarStillBlockEntity still && Liquids.poursLiquid(stack)) {
                return Liquids.click(level, pos, player, hand, still.fluids());
            }
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return this.factory.create(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide() ? null : createTickerHelper(type, this.type.get(), this.ticker);
        }
    }

    /**
     * The Desulfurizer: shaped as it is drawn - its base flange, column, band and stack, the flue hollow over its floor -
     * so the sulfur dust it puffs out falls back into its flue and lies there (DesulfurizerBlockEntity#puff), where a
     * full block's top would have held it up over the stack.
     */
    public static class Desulfurizer extends Machine<DesulfurizerBlockEntity> {
        private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 2, 14), Block.box(3, 2, 3, 13, 11, 13),
                Block.box(2.5, 11, 2.5, 13.5, 12, 13.5), Block.box(4, 12, 4, 12, 13, 12),
                Block.box(4, 13, 4, 12, 15, 5), Block.box(4, 13, 11, 12, 15, 12), Block.box(4, 13, 5, 5, 15, 11), Block.box(11, 13, 5, 12, 15, 11),
                Block.box(3.5, 15, 3.5, 12.5, 16, 5), Block.box(3.5, 15, 11, 12.5, 16, 12.5), Block.box(3.5, 15, 5, 5, 16, 11),
                Block.box(11, 15, 5, 12.5, 16, 11));

        public Desulfurizer(Supplier<SoundEvent> sound, BlockBehaviour.Properties properties) {
            super(TecBlockEntities.DESULFURIZER, DesulfurizerBlockEntity::new, DesulfurizerBlockEntity::serverTick, sound, properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        /** While it scrubs, the washed smoke goes up out of its stack's mouth as white steam. */
        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            super.animateTick(state, level, pos, random);
            if (state.getValue(MachineBlockEntity.RUNNING) && random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.5 + random.nextGaussian() * 0.08, pos.getY() + 1.0,
                        pos.getZ() + 0.5 + random.nextGaussian() * 0.08, 0.0, 0.04, 0.0);
            }
        }
    }

    /**
     * The Arc Furnace: its electrode rig stands eight pixels up into the block over it, so it is drawn only with air over
     * it ({@link #RIG}); under anything else - a Loading Arm, a hopper, a slab, a ceiling - it is not, and the roof shows
     * only the ports its rods go down through (its top texture), where an arm or a hopper feeds it: drawn, the rods and
     * clamps stood through the arm's turret and funnel and through the hopper's body.
     */
    public static class ArcFurnace extends Machine<ArcFurnaceBlockEntity> {
        public static final BooleanProperty RIG = BooleanProperty.create("rig");

        public ArcFurnace(Supplier<SoundEvent> sound, BlockBehaviour.Properties properties) {
            super(TecBlockEntities.ARC_FURNACE, ArcFurnaceBlockEntity::new, SteelMachineBlockEntity::serverTick, sound, properties);
            this.registerDefaultState(this.defaultBlockState().setValue(RIG, true));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(RIG);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return super.getStateForPlacement(context).setValue(RIG, rigUnder(context.getLevel().getBlockState(context.getClickedPos().above())));
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            BlockState shaped = super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbourState, random);
            return dir == Direction.UP && shaped.is(this) ? shaped.setValue(RIG, rigUnder(neighbourState)) : shaped;
        }

        /** Whether the rig is drawn with {@code above} over the furnace: only under air (of any kind, a cave's too). */
        static boolean rigUnder(BlockState above) {
            return above.isAir();
        }
    }

    /**
     * The Lime Kiln: ticked on the client too, to show where the gas it lets out comes out - at the open ends of its
     * ducts and the tops of their chimneys, as Nookworks' range hoods' smoke does, or out of its own top with no duct or
     * chimney joined to it (LimeKilnBlockEntity.clientTick).
     */
    public static class LimeKiln extends Machine<LimeKilnBlockEntity> {
        public LimeKiln(Supplier<SoundEvent> sound, BlockBehaviour.Properties properties) {
            super(TecBlockEntities.LIME_KILN, LimeKilnBlockEntity::new, LimeKilnBlockEntity::serverTick, sound, properties);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide() ? createTickerHelper(type, TecBlockEntities.LIME_KILN.get(), LimeKilnBlockEntity::clientTick)
                    : super.getTicker(level, state, type);
        }
    }
}

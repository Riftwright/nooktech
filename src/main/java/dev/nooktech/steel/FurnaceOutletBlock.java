package dev.nooktech.steel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;

/**
 * An outlet of the Blast Furnace (FurnacePorts), set for a brick in the middle of one of its sides at its third or fourth
 * course: the Iron Tap, whose pig iron runs out down its runner, and the Slag Notch, whose slag runs out of its cooled
 * notch. A firebrick with a cast iron plate on its face - the tap's hole plugged with clay, the notch ringed in copper - and
 * its spout standing out half a block. While it runs ({@link #TAPPING}, a moment after each) its spout glows and gives
 * light, the iron bright and the slag dull, and drips; it is turned to face out of the furnace when the furnace finds it.
 */
public class FurnaceOutletBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty TAPPING = BooleanProperty.create("tapping");
    /** How long its spout glows after a run, in ticks. */
    public static final int RUN_TICKS = 30;
    /**
     * Its kinds, and where each one's run falls from: its spout's lip, so many pixels out from its face and up its block
     * (tools/gen_models_ports.py) - the tap's long runner, the notch's short one.
     */
    public enum Kind {
        IRON(8, 5), SLAG(7, 7);

        final double lipOut;
        final double lipUp;

        Kind(double out, double up) {
            this.lipOut = out / 16;
            this.lipUp = up / 16;
        }
    }

    private static final DustParticleOptions SLAG_DROP = new DustParticleOptions(0x8A4A22, 0.8F);
    private final Kind kind;

    public FurnaceOutletBlock(Kind kind, BlockBehaviour.Properties properties) {
        super(properties);
        this.kind = kind;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TAPPING, false));
    }

    public Kind kind() {
        return this.kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TAPPING);
    }

    /** Its face toward whoever sets it: set into a gap in a wall from outside, that is out of the furnace. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** Where what an outlet of {@code kind} gives out is let fall: at its spout's lip, in the cell out from its face. */
    public static Vec3 lip(BlockPos pos, Direction out, Kind kind) {
        return new Vec3(pos.getX() + 0.5 + out.getStepX() * (0.5 + kind.lipOut), pos.getY() + kind.lipUp,
                pos.getZ() + 0.5 + out.getStepZ() * (0.5 + kind.lipOut));
    }

    /** A run out of it: its spout lit a moment, and seen and heard - the iron spitting sparks, the slag smoking. */
    public void ran(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.getValue(TAPPING)) {
            level.setBlock(pos, state.setValue(TAPPING, true), 3);
        }
        level.scheduleTick(pos, this, RUN_TICKS);
        Vec3 lip = lip(pos, state.getValue(FACING), this.kind);
        if (this.kind == Kind.IRON) {
            level.playSound(null, pos, dev.nooktech.registry.TecSounds.BLAST_FURNACE_TAP.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.LAVA, lip.x, lip.y + 0.05, lip.z, 5, 0.06, 0.02, 0.06, 0.0);
            level.sendParticles(ParticleTypes.FLAME, lip.x, lip.y + 0.05, lip.z, 2, 0.03, 0.02, 0.03, 0.01);
        } else {
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.LAVA_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, 0.6F);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, lip.x, lip.y + 0.1, lip.z, 3, 0.05, 0.05, 0.05, 0.01);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(TAPPING)) {
            level.setBlock(pos, state.setValue(TAPPING, false), 3);
        }
    }

    /** While it runs, its run drips from the lip: the iron in drops of fire, the slag in dull orange beads and a wisp of smoke. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(TAPPING)) {
            return;
        }
        Vec3 lip = lip(pos, state.getValue(FACING), this.kind);
        if (this.kind == Kind.IRON) {
            level.addParticle(ParticleTypes.FALLING_LAVA, lip.x + random.nextGaussian() * 0.02, lip.y - 0.02, lip.z + random.nextGaussian() * 0.02, 0, 0, 0);
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.SMALL_FLAME, lip.x, lip.y + 0.04, lip.z, 0, 0.01, 0);
            }
        } else {
            level.addParticle(SLAG_DROP, lip.x + random.nextGaussian() * 0.02, lip.y - 0.02, lip.z + random.nextGaussian() * 0.02, 0, -0.05, 0);
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.SMOKE, lip.x, lip.y + 0.06, lip.z, 0, 0.02, 0);
            }
        }
    }

    /** The light of its run: the iron's white heat, the slag's dull glow. */
    public static int light(BlockState state) {
        if (!state.getValue(TAPPING)) {
            return 0;
        }
        return state.getBlock() instanceof FurnaceOutletBlock outlet && outlet.kind == Kind.SLAG ? 6 : 11;
    }
}

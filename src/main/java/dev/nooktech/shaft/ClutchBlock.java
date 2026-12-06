package dev.nooktech.shaft;

import java.util.EnumMap;
import java.util.Map;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Clutch: a piece of shaft with two drums that meet in its middle, round a shift collar with its lever. Engaged, it is
 * shaft; its lever thrown - by an empty hand, or by a redstone signal ({@link LeveredShaftBlock}) - pulls its drums apart
 * ({@link #POWERED}: the gap shows, the lever over), and the line ends there - what is beyond it stands still while the
 * Motor turns on, so one branch of a works can be stopped while the Motor runs the rest.
 */
public class ClutchBlock extends LeveredShaftBlock {
    /** Its drums and shift collar round the middle, by axis, over the rod's own room. */
    private static final Map<Direction.Axis, VoxelShape> DRUMS = new EnumMap<>(Direction.Axis.class);

    static {
        DRUMS.put(Direction.Axis.X, Block.box(3, 4.5, 4.5, 13, 11.5, 11.5));
        DRUMS.put(Direction.Axis.Y, Block.box(4.5, 3, 4.5, 11.5, 13, 11.5));
        DRUMS.put(Direction.Axis.Z, Block.box(4.5, 4.5, 3, 11.5, 11.5, 13));
    }

    public ClutchBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.or(super.getShape(state, level, pos, context), DRUMS.get(state.getValue(AXIS)));
    }

    /** Engaged, in the good tone; disengaged, a warning - what is beyond it stands. */
    @Override
    public Component leverLine(BlockState state) {
        return state.getValue(POWERED) ? Component.translatable("gui.nooktech.clutch.disengaged").withColor(TecText.WARN)
                : Component.translatable("gui.nooktech.clutch.engaged").withColor(TecText.GOOD);
    }

    /** Its drums let go, or meet again, a little lower (its event's own files play as made: 1.0 and 0.87 as heard). */
    @Override
    protected void shifted(Level level, BlockPos pos, boolean over) {
        level.playSound(null, pos, TecSounds.SHAFT_SHIFT.get(), SoundSource.BLOCKS, 1.0F, over ? 1.0F : 0.87F);
    }
}

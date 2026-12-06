package dev.nooktech.shaft;

import java.util.EnumMap;
import java.util.Map;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.kinetic.Kinetics;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
 * Reversing Gear: a piece of a line in a gear case - three bevel wheels, the middle one an idler - so the shaft going out
 * turns the other way to the one coming in, at the same speed. Its shift lever thrown - by an empty hand, or by a
 * redstone signal ({@link LeveredShaftBlock}) - it passes the turning straight through ({@link #POWERED}), so a hand, a
 * lever or a circuit sends a belt one way or the other.
 */
public class ReversingGearBlock extends LeveredShaftBlock {
    /** Its gear case round the middle, by axis, over the rod's own room: the Bevel Gearbox's cabinet, eight pixels. */
    private static final Map<Direction.Axis, VoxelShape> CASE = new EnumMap<>(Direction.Axis.class);

    static {
        CASE.put(Direction.Axis.X, Block.box(4, 3.5, 3.5, 12, 12.5, 12.5));
        CASE.put(Direction.Axis.Y, Block.box(3.5, 4, 3.5, 12.5, 12, 12.5));
        CASE.put(Direction.Axis.Z, Block.box(3.5, 3.5, 4, 12.5, 12.5, 12));
    }

    public ReversingGearBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** The other way round, or straight through while its lever is thrown. */
    @Override
    public int transfer(BlockState state, Direction in, Direction out) {
        return state.getValue(POWERED) ? 1 : -1;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.or(super.getShape(state, level, pos, context), CASE.get(state.getValue(AXIS)));
    }

    /** Reversing, or straight through, in the quiet tone: either way is a way to run. */
    @Override
    public Component leverLine(BlockState state) {
        return Component.translatable(state.getValue(POWERED) ? "gui.nooktech.reversing_gear.straight" : "gui.nooktech.reversing_gear.reversing")
                .withColor(TecText.QUIET);
    }

    /**
     * Its gears sliding into mesh the other way (its event's own files play as made: 1.13 thrown over, 0.93 back, as
     * heard); thrown while its line turns, what the line turns goes the other way: "About Turn" for those near it, by hand
     * or by a signal.
     */
    @Override
    protected void shifted(Level level, BlockPos pos, boolean over) {
        level.playSound(null, pos, TecSounds.SHAFT_SHIFT.get(), SoundSource.BLOCKS, 1.0F, over ? 1.13F : 0.93F);
        if (level instanceof ServerLevel server && server.getBlockEntity(pos) instanceof ShaftBlockEntity shaft
                && (shaft.line().status() == ShaftLine.Status.DRIVES || shaft.line().status() == ShaftLine.Status.WHEELS)
                && Kinetics.driving(server, shaft.line().drive())) {
            TecTriggers.didNear(server, pos, TecTriggers.REVERSED);
        }
    }
}

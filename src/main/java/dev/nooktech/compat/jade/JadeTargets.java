package dev.nooktech.compat.jade;

import org.jspecify.annotations.Nullable;

import dev.nooktech.monitor.MonitorLayout;
import dev.nooktech.monitor.MonitorScreenBlock;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.zipline.ZiplineAnchorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Which block Jade reads when it is pointed at a part of a bigger whole: the whole's, where its block entity - its
 * status, its power, its tanks - is, as a click on the part reaches it. Kept apart from the plugin, which loads only
 * with Jade, so a test can check it.
 */
public final class JadeTargets {
    /**
     * Where the block entity of the whole that the block {@code state} at {@code pos} is a part of stands - a Large
     * Battery's lower half for its upper, a Zipline Anchor's foot for its post, a built structure's controller for its
     * casing and Steam Ports (the machine they are drawn as), a Monitor Controller for the panels of the screen it drives;
     * null for a block that is a whole of its own, or a part standing in no whole (a casing not built into a structure, a
     * panel in no controller's screen).
     */
    public static @Nullable BlockPos body(Level level, BlockState state, BlockPos pos) {
        if (state.getBlock() instanceof LargeBatteryBlock && state.getValue(LargeBatteryBlock.HALF) == DoubleBlockHalf.UPPER) {
            return level.getBlockState(pos.below()).is(state.getBlock()) ? pos.below() : null;
        }
        if (state.getBlock() instanceof ZiplineAnchorBlock && state.getValue(ZiplineAnchorBlock.PART) > 0) {
            BlockPos foot = ZiplineAnchorBlock.footOf(state, pos);
            return level.getBlockState(foot).is(state.getBlock()) ? foot : null;
        }
        if (state.is(dev.nooktech.steel.BrickStructure.FIREBRICKS)) {
            // by the blocks alone (the controller's FORMED state), as the renderer finds it: Jade asks on the client,
            // where a furnace's block entity is never told whether it is built (nothing of it is sent), so asking it
            // left every brick of a built furnace reading as plain Nether Bricks (the self-check of 2026-11-28)
            return dev.nooktech.steel.BrickStructure.builtController(level, pos);
        }
        if (state.getBlock() instanceof MonitorScreenBlock) {
            return monitorController(level, state.getValue(MonitorScreenBlock.FACING), pos);
        }
        return null;
    }

    /**
     * The block whose face {@code face} was looked at, at the point {@code hit} on it, where Jade was turned to the whole's
     * body ({@link #body}, at {@code body}) and so reads the body's block {@code shown}: a Large Battery's upper half when
     * the hit is in it - its sides' terminals are its own (set apart from the lower's since 2026-12-04) - else
     * {@code shown}. Which half by the hit's height alone, a step back into the face's block: found by the whole point, a
     * hit on the edge between it and a battery beside it read that one's terminal (the 2026-12-04 review).
     */
    public static BlockState lookedAt(Level level, BlockPos body, BlockState shown, Vec3 hit, Direction face) {
        if (hit.y - face.getStepY() * 1.0E-4 < body.getY() + 1) {
            return shown;
        }
        BlockState there = level.getBlockState(body.above());
        return there.is(shown.getBlock()) ? there : shown;
    }

    /**
     * The Monitor Controller whose screen takes in the panel at {@code panel}, or null where none does. A screen is a
     * whole rectangle with its controller under its bottom-right corner (MonitorLayout), so that corner is reached from
     * any of its panels by going right along the row, then down a column of panels. A wall of panels can hold several
     * screens side by side, so each column to the right is tried in turn, down to its foot, while the row goes on: a
     * controller under a foot is the one only if its own screen, as it finds it, takes the panel in.
     */
    private static @Nullable BlockPos monitorController(Level level, Direction facing, BlockPos panel) {
        Direction right = MonitorLayout.left(facing).getOpposite();
        BlockPos column = panel;
        for (int across = 0; across < MonitorLayout.MAX_WIDTH && isPanel(level, column, facing); across++) {
            BlockPos foot = column;
            for (int down = 1; down < MonitorLayout.MAX_HEIGHT && isPanel(level, foot.below(), facing); down++) {
                foot = foot.below();
            }
            BlockPos controller = foot.below();
            if (level.isLoaded(controller) && MonitorLayout.isController(level.getBlockState(controller), facing)
                    && drives(level, controller, facing, panel)) {
                return controller;
            }
            column = column.relative(right);
        }
        return null;
    }

    /** A panel facing {@code facing} at {@code pos}, where that is loaded: nothing is loaded for a look. */
    private static boolean isPanel(Level level, BlockPos pos, Direction facing) {
        return level.isLoaded(pos) && MonitorLayout.isPanel(level.getBlockState(pos), facing);
    }

    /** Whether the screen the controller at {@code controller} drives takes in the panel at {@code panel}. */
    private static boolean drives(Level level, BlockPos controller, Direction facing, BlockPos panel) {
        MonitorLayout.Rect screen = MonitorLayout.find(level, controller, facing);
        BlockPos corner = MonitorLayout.corner(controller);
        Direction left = MonitorLayout.left(facing);
        int across = (panel.getX() - corner.getX()) * left.getStepX() + (panel.getZ() - corner.getZ()) * left.getStepZ();
        int up = panel.getY() - corner.getY();
        return across >= 0 && across < screen.width() && up >= 0 && up < screen.height();
    }

    private JadeTargets() {}
}

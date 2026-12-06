package dev.nooktech.steel;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dev.nooktech.registry.TecBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What a built brick furnace stands into the air round its bricks, to be bumped into and stood on (the user, 2026-10-31:
 * 「高炉の中に入れてしまうのは、いかがなものか」「この白いパイプはさすがに当たり判定つけたほうが良い」): drawn by
 * client.BrickFurnaceRenderer, held by {@link FurnaceWorksBlock}s it sets in the air it passes through while it stands
 * built and takes away when it does not. The Blast Furnace's throat filled to its charge's top, four pixels under the
 * roof, so nothing falls into its shaft; its uptakes, their bleeders, the crossover and the downcomer down its back; the
 * Coke Oven's standpipe and gooseneck. Boxes in the pixels its steelwork is drawn in (tools/gen_models_furnace.py, the
 * structure facing south: x across from its left, y up from its foot, z from its back), a little fuller than the pipes'
 * own where collars stand out. Set only where they may stand ({@link #stand}): never round anyone, nor into a claim.
 */
public final class FurnaceWorks {
    private FurnaceWorks() {}

    private record Box(double x0, double y0, double z0, double x1, double y1, double z1) {}

    private static final List<Box> BLAST = List.of(
            new Box(16, 48, 16, 32, 60, 32), // the throat, to the charge's top
            new Box(3, 64, 3, 9, 74, 9), new Box(39, 64, 3, 45, 74, 9), // the uptakes in their feet
            new Box(4, 74, 4, 44, 78, 8), // the crossover
            new Box(5, 78, 5, 7, 83, 7), new Box(41, 78, 5, 43, 83, 7), // the bleeders
            new Box(22, 74, 0, 26, 78, 4), // the downcomer over the back edge
            new Box(21.5, 24, -3.5, 26.5, 78, 0)); // and down the back to the bustle main
    private static final List<Box> COKE = List.of(
            new Box(5, 48, 5, 11, 70, 11), // the standpipe in its foot, to its head
            new Box(6, 66, 2, 10, 70, 5), new Box(5, 59, -3, 11, 70, 2)); // the gooseneck over the back edge and down

    /** The cells a furnace's works pass through, by their place from its door, each with the works' shape in it. */
    private static final Map<String, Map<BlockPos, VoxelShape>> CELLS = new ConcurrentHashMap<>();

    /** The works of {@code structure} with its door at {@code controller} facing {@code front}: each cell, and the shape in it. */
    public static Map<BlockPos, VoxelShape> cells(BrickStructure structure, BlockPos controller, Direction front) {
        Map<BlockPos, VoxelShape> at = CELLS.computeIfAbsent(structure.name() + "/" + front.getName(), key -> {
            Map<BlockPos, VoxelShape> cells = new LinkedHashMap<>();
            for (Box box : structure == BrickStructure.BLAST_FURNACE ? BLAST : COKE) {
                Vec3 a = BrickStructure.point(BlockPos.ZERO, front, box.x0(), box.y0(), box.z0());
                Vec3 b = BrickStructure.point(BlockPos.ZERO, front, box.x1(), box.y1(), box.z1());
                AABB world = new AABB(a, b);
                for (BlockPos cell : BlockPos.betweenClosed(BlockPos.containing(world.minX + 1e-4, world.minY + 1e-4, world.minZ + 1e-4),
                        BlockPos.containing(world.maxX - 1e-4, world.maxY - 1e-4, world.maxZ - 1e-4))) {
                    AABB local = world.intersect(new AABB(cell)).move(-cell.getX(), -cell.getY(), -cell.getZ());
                    if (local.getXsize() > 1e-4 && local.getYsize() > 1e-4 && local.getZsize() > 1e-4) {
                        cells.merge(cell.immutable(), Shapes.create(local), Shapes::or);
                    }
                }
            }
            Map<BlockPos, VoxelShape> optimized = new HashMap<>();
            cells.forEach((cell, shape) -> optimized.put(cell, shape.optimize()));
            return Map.copyOf(optimized);
        });
        if (controller.equals(BlockPos.ZERO)) {
            return at;
        }
        Map<BlockPos, VoxelShape> moved = new LinkedHashMap<>();
        at.forEach((cell, shape) -> moved.put(cell.offset(controller), shape));
        return moved;
    }

    /**
     * Sets the works' blocks of {@code furnace} where there is air for them, and keeps them while it stands built. Never
     * round anyone: a works block is solid, and set where a player or a mob stands it would shut them in - it waits for
     * them to step out of its way (looked at again with the brickwork, every second). Out of the furnace's own brickwork
     * (its throat stands in its own hollow) only where its owner could break the block there, as the add-on's machines
     * ask before they take a block: a stranger's furnace beside a claim would stand its pipes up into the claim's air as
     * blocks no one there could take away.
     */
    public static void stand(ServerLevel level, BrickFurnaceBlockEntity furnace, Direction front) {
        BlockPos controller = furnace.getBlockPos();
        BrickStructure structure = furnace.structure();
        List<BlockPos> hollow = null;
        for (Map.Entry<BlockPos, VoxelShape> cell : cells(structure, BlockPos.ZERO, front).entrySet()) {
            BlockPos pos = controller.offset(cell.getKey());
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState here = level.getBlockState(pos);
            if (FurnaceWorksBlock.belongs(here, structure, front, cell.getKey())) {
                // one of its own out of its brickwork, on land since claimed by another: taken away, or it would stand
                // in their claim for good, no hand able to break it (U6-1)
                if (hollow == null) {
                    hollow = structure.inside(controller, front);
                }
                if (!hollow.contains(pos) && !furnace.drawRights().couldBreak(level, controller, pos, furnace.owner())) {
                    level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                continue;
            }
            if (!here.isAir()) {
                continue;
            }
            AABB shape = cell.getValue().bounds().move(pos.getX(), pos.getY(), pos.getZ());
            if (!level.getEntitiesOfClass(LivingEntity.class, shape, EntitySelector.NO_SPECTATORS).isEmpty()) {
                continue;
            }
            if (hollow == null) {
                hollow = structure.inside(controller, front);
            }
            if (!hollow.contains(pos) && !furnace.drawRights().couldBreak(level, controller, pos, furnace.owner())) {
                continue;
            }
            level.setBlock(pos, FurnaceWorksBlock.of(structure, front, cell.getKey()), 3);
        }
    }

    /** Takes the furnace's works' blocks away: its bricks are no longer whole, or its door is gone. */
    public static void clear(Level level, BlockPos controller, BrickStructure structure, Direction front) {
        for (BlockPos cell : cells(structure, BlockPos.ZERO, front).keySet()) {
            BlockPos pos = controller.offset(cell);
            if (level.isLoaded(pos) && FurnaceWorksBlock.belongs(level.getBlockState(pos), structure, front, cell)) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    /** Whether {@code state} is a works block - the Blast Furnace's throat stands in its shaft's top, where air is asked for. */
    public static boolean isWorks(BlockState state) {
        return state.is(TecBlocks.FURNACE_WORKS.get());
    }
}

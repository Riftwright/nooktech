package dev.nooktech.chunk;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;

/**
 * Where a chunk map (the Chunk Loader's, the Quarry's: client.ChunkMapLand) finds the land in a world with a ceiling - the
 * Nether - where the top block of every column is the bedrock roof, and a map drawn from above was one flat grey square.
 * It looks down a column from about the machine's own height instead: through any rock it starts in, then through the
 * air under it, to the first block under that air - the floor of the cave the machine stands in, or of the next one down.
 * Here, not with the map, so a GameTest can ask it of a built column on the server.
 */
public final class ChunkMapFloor {
    /** How far down a column is looked, rock and air together, before it gives up. */
    public static final int STEPS = 48;
    /** No air within {@link #STEPS} of the start: the column is rock to there. */
    public static final int SOLID = Integer.MIN_VALUE;
    /** Air under the start, but no floor under it within {@link #STEPS} (or above the world's foot). */
    public static final int OPEN = Integer.MIN_VALUE + 1;

    private ChunkMapFloor() {}

    /**
     * The height of the floor in the column at ({@code x}, {@code z}) of {@code level} (a chunk will do), looked for from
     * {@code fromY} down, never under {@code minY}: the first block under the air that lies under any rock at the start.
     * {@link #SOLID} or {@link #OPEN} where there is none.
     */
    public static int floor(BlockGetter level, int x, int z, int fromY, int minY) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, fromY, z);
        int y = fromY;
        int steps = 0;
        while (y >= minY && steps < STEPS && !level.getBlockState(at.setY(y)).isAir()) {
            y--;
            steps++;
        }
        if (y < minY || steps >= STEPS) {
            return SOLID;
        }
        while (y >= minY && steps < STEPS && level.getBlockState(at.setY(y)).isAir()) {
            y--;
            steps++;
        }
        return y < minY || steps >= STEPS ? OPEN : y;
    }
}

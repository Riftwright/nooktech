package dev.nooktech.client;

import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

/**
 * The light along a line strung in the world - a pole's wires, a zipline's cables, a ropeway's ropes: as the air each of
 * its points passes through. Looked up apart from the line's shape, which is kept, and often: once a second, as it was
 * up to 1.4.0, a line stayed dark for up to a second in a room just lit, and bright in one gone dark.
 */
public final class LineLight {
    /**
     * How often the light along a line is looked up again, in milliseconds: a tick's time. By the clock, not by the
     * game's ticks, whose pace can be changed (/tick).
     */
    public static final long RELIGHT_MILLIS = 50;

    private LineLight() {}

    /**
     * The packed light in each of {@code blocks} (as {@link BlockPos#asLong}), the ones a line's points lie in from end
     * to end: several points in a row lie in one block, which is looked up once for them.
     */
    static int[] along(Level level, long[] blocks) {
        int[] lights = new int[blocks.length];
        for (int i = 0; i < blocks.length; i++) {
            lights[i] = i > 0 && blocks[i] == blocks[i - 1] ? lights[i - 1] : at(level, BlockPos.of(blocks[i]));
        }
        return lights;
    }

    private static int at(Level level, BlockPos pos) {
        return LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos));
    }
}

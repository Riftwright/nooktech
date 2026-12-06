package dev.nooktech.chunk;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Whether a stretch of the world holds a player's machine, for the chunk maps' choices by machines (the user,
 * 2026-11-14): the Chunk Loader's "only chunks with machines", the Quarry's "every chunk without machines" (dug, a base
 * under it was taken whole into the Quarry). A machine is any block with an inventory, a screen, an owner or a way in
 * for items, liquids or power - a chest, a hopper, a furnace, a machine of Nookworks' or the add-on's, a pipe - or a
 * block of {@link NaturalBlocks#COUNTS_AS_MACHINE} (a crafting table, an anvil, an ender chest); one the chunk was made
 * with is no player's (NaturalBlocks). Read from the loaded chunks only: a chunk not loaded cannot be looked into. Only
 * blocks are looked at: a chest minecart or a chest boat is not.
 */
public final class PlayerMachines {
    /** What a look found: no machine, a machine, or not all of it could be looked into (none found in what could). */
    public enum Found { NONE, SOME, UNKNOWN }

    /**
     * What a choice by machines did to a map: nothing, only let chunks go, or chose one at least - only that claims a
     * machine of no owner (the self-review of 2026-11-15: a press that only let go claimed it).
     */
    public enum Picked {
        NOTHING, LET_GO, CHOSE;

        public static Picked of(boolean chose, boolean letGo) {
            return chose ? CHOSE : letGo ? LET_GO : NOTHING;
        }
    }

    /**
     * A map's last look by machines, kept a second: pressed again within it, the choice is made from the same look (the
     * review of 2026-12-05: each press looked into every loaded chunk of the map again, and a client sending the press
     * over and over held up the server's tick).
     */
    public static final class Looks {
        public static final int KEPT = 20;
        private Found @Nullable [] found;
        private @Nullable Object over;
        private long at;

        /**
         * What each of {@code cells} holds ({@code look}'s answer; null for one not looked into): looked into now, or as
         * looked into within the last second over the same map ({@code over}).
         */
        public Found[] of(ServerLevel level, int cells, Object over, java.util.function.IntFunction<@Nullable Found> look) {
            long now = level.getGameTime();
            if (this.found == null || this.found.length != cells || !over.equals(this.over) || now < this.at || now - this.at >= KEPT) {
                Found[] next = new Found[cells];
                for (int cell = 0; cell < cells; cell++) {
                    next[cell] = look.apply(cell);
                }
                this.found = next;
                this.over = over;
                this.at = now;
            }
            return this.found;
        }
    }

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private PlayerMachines() {}

    /** Whether the blocks from ({@code minX}, {@code minY}, {@code minZ}) to ({@code maxX}, {@code maxY}, {@code maxZ}) hold a player's machine. */
    public static Found in(ServerLevel level, int minX, int minZ, int maxX, int maxZ, int minY, int maxY) {
        boolean unknown = false;
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    unknown = true;
                } else if (holds(level, chunk, minX, minZ, maxX, maxZ, minY, maxY)) {
                    return Found.SOME;
                }
            }
        }
        return unknown ? Found.UNKNOWN : Found.NONE;
    }

    private static boolean holds(ServerLevel level, LevelChunk chunk, int minX, int minZ, int maxX, int maxZ, int minY, int maxY) {
        for (BlockEntity entity : chunk.getBlockEntities().values()) {
            BlockPos pos = entity.getBlockPos();
            if (pos.getX() >= minX && pos.getX() <= maxX && pos.getZ() >= minZ && pos.getZ() <= maxZ && pos.getY() >= minY && pos.getY() <= maxY
                    && machineLike(level, pos, entity.getBlockState(), entity) && !NaturalBlocks.isNatural(chunk, pos, entity.getBlockState(), entity)) {
                return true;
            }
        }
        // the tag's blocks with no block entity: looked for only in the sections whose palette may hold one
        int baseX = chunk.getPos().x() << 4;
        int baseZ = chunk.getPos().z() << 4;
        int fromX = Math.max(minX, baseX) - baseX;
        int toX = Math.min(maxX, baseX + 15) - baseX;
        int fromZ = Math.max(minZ, baseZ) - baseZ;
        int toZ = Math.min(maxZ, baseZ + 15) - baseZ;
        LevelChunkSection[] sections = chunk.getSections();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < sections.length; i++) {
            int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
            LevelChunkSection section = sections[i];
            if (baseY + 15 < minY || baseY > maxY || section.hasOnlyAir() || !section.maybeHas(NaturalBlocks::taggedOnly)) {
                continue;
            }
            for (int y = Math.max(minY, baseY) - baseY; y <= Math.min(maxY, baseY + 15) - baseY; y++) {
                for (int z = fromZ; z <= toZ; z++) {
                    for (int x = fromX; x <= toX; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (NaturalBlocks.taggedOnly(state) && !NaturalBlocks.isNatural(chunk, at.set(baseX + x, baseY + y, baseZ + z), state, null)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** Whether the block at {@code pos} is a machine, as the chunk maps' choices count one (the class's note). */
    public static boolean machineLike(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity entity) {
        if (state.is(NaturalBlocks.COUNTS_AS_MACHINE)) {
            return true;
        }
        if (entity == null) {
            return false;
        }
        // an inventory, a screen, or an owner - a block of Nookworks' or the add-on's that remembers whose it is (the
        // Mob Data Bank, a Daemon Door: the self-review of 2026-11-15 found them missed, the Data Bank losing its mobs
        // after ten hours in the Quarry's chest)
        if (entity instanceof Container || entity instanceof MenuProvider || entity instanceof dev.nookworks.feature.DrawRights.Owned) {
            return true;
        }
        for (Direction side : SIDES) {
            if (level.getCapability(Capabilities.Item.BLOCK, pos, state, entity, side) != null
                    || level.getCapability(Capabilities.Fluid.BLOCK, pos, state, entity, side) != null
                    || level.getCapability(Capabilities.Energy.BLOCK, pos, state, entity, side) != null) {
                return true;
            }
        }
        return false;
    }
}

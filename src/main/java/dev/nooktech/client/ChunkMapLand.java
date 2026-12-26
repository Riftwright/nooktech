package dev.nooktech.client;

import dev.nooktech.chunk.ChunkMapFloor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * The land under a chunk map (the Chunk Loader's, the Quarry's): the {@code side} by {@code side} chunks round a machine,
 * {@code cell} pixels a chunk, drawn from above as a map item draws the land - from the client's own copy of the world, so
 * a chunk it has not loaded is hatched dark. In a world with a ceiling (the Nether) the top of every column is its roof,
 * so there the floor under the machine's own height is drawn instead (ChunkMapFloor). Read whole as its screen opens,
 * then again every {@link #REDRAW} ticks a quarter of its columns a tick ({@link #tick}), so no one frame reads it all;
 * drawn every frame.
 */
final class ChunkMapLand {
    static final int FRAME = 0xFF101114;
    static final int UNLOADED = 0xFF1C1E22;
    private static final int UNLOADED_HATCH = 0xFF2A2D33;
    /** How often it is read again, in ticks, and over how many ticks a reading is spread. */
    private static final int REDRAW = 40;
    private static final int PARTS = 4;

    private final int side;
    private final int size;
    /** A colour a pixel, row by row. */
    private final int[] land;
    /** Ticks since the last reading began; the part of it to read next ({@link #PARTS} when it is done). */
    private int sinceRead;
    private int part = PARTS;

    ChunkMapLand(int side, int cell) {
        this(side, cell, false);
    }

    /** {@code side} chunks drawn {@code size} pixels across whole, a chunk a pixel or two (the Large Quarry's 65 in 99). */
    static ChunkMapLand across(int side, int size) {
        return new ChunkMapLand(side, size, true);
    }

    private ChunkMapLand(int side, int length, boolean across) {
        this.side = side;
        this.size = across ? length : side * length;
        this.land = new int[this.size * this.size];
    }

    /** Reads it whole now, as its screen opens; the next reading {@link #REDRAW} ticks on. */
    void read(ClientLevel level, BlockPos centre) {
        for (int part = 0; part < PARTS; part++) {
            this.read(level, centre, part);
        }
        this.sinceRead = 0;
        this.part = PARTS;
    }

    /** A tick of its screen's: every {@link #REDRAW} ticks a reading begins, a quarter of its columns read each tick. */
    void tick(ClientLevel level, BlockPos centre) {
        if (++this.sinceRead >= REDRAW) {
            this.sinceRead = 0;
            this.part = 0;
        }
        if (this.part < PARTS) {
            this.read(level, centre, this.part++);
        }
    }

    /**
     * Reads part {@code part} of {@link #PARTS} of its columns round the chunk of {@code centre}: under each pixel the
     * colour of the land's top block - or, under a ceiling, of the floor under the machine's height - lighter where it
     * stands higher than the land north of it and darker where lower, water and lava by their depth; hatched dark where the
     * client has no chunk. Under a ceiling, rock with no cave in reach is drawn in its own colour at its darkest, and a
     * cave with no floor in reach dark.
     */
    private void read(ClientLevel level, BlockPos centre, int part) {
        int radius = this.side / 2;
        int minX = ((centre.getX() >> 4) - radius) * 16;
        int minZ = ((centre.getZ() >> 4) - radius) * 16;
        int blocks = this.side * 16;
        boolean ceiling = level.dimensionType().hasCeiling();
        int fromY = Math.min(centre.getY() + 1, level.getMaxY());
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int px = part * this.size / PARTS; px < (part + 1) * this.size / PARTS; px++) {
            int bx = minX + (px * blocks + blocks / 2) / this.size;
            int north = Integer.MIN_VALUE;
            for (int pz = 0; pz < this.size; pz++) {
                int bz = minZ + (pz * blocks + blocks / 2) / this.size;
                LevelChunk chunk = level.getChunkSource().getChunk(bx >> 4, bz >> 4, false);
                int colour;
                if (chunk == null) {
                    colour = (px + pz) % 4 == 0 ? UNLOADED_HATCH : UNLOADED;
                    north = Integer.MIN_VALUE;
                } else {
                    int y = ceiling ? ChunkMapFloor.floor(chunk, bx, bz, fromY, level.getMinY())
                            : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, bx & 15, bz & 15);
                    if (y == ChunkMapFloor.SOLID) {
                        BlockState rock = chunk.getBlockState(at.set(bx, fromY, bz));
                        colour = rock.getMapColor(level, at).calculateARGBColor(MapColor.Brightness.LOWEST);
                        north = Integer.MIN_VALUE;
                    } else if (y == ChunkMapFloor.OPEN) {
                        colour = UNLOADED;
                        north = Integer.MIN_VALUE;
                    } else {
                        // glass, a torch, a rail, a pane: no colour of its own, so the land under it, as a map shows it -
                        // they were drawn in the colour of land not loaded (U8-3)
                        while (y > level.getMinY() && chunk.getBlockState(at.set(bx, y, bz)).getMapColor(level, at) == MapColor.NONE) {
                            y--;
                        }
                        colour = this.colourAt(level, chunk, at, bx, y, bz, north);
                        north = y;
                    }
                }
                this.land[pz * this.size + px] = colour;
            }
        }
    }

    /**
     * The colour of the block at ({@code x}, {@code y}, {@code z}) as a map shows it: water and lava lighter the shallower
     * they are, the rest lighter or darker than the land {@code north} of it (the height there, MIN_VALUE for none).
     */
    private int colourAt(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos at, int x, int y, int z, int north) {
        BlockState state = chunk.getBlockState(at.set(x, y, z));
        MapColor mapColour = state.getMapColor(level, at);
        if (mapColour == MapColor.NONE) {
            return UNLOADED;
        }
        MapColor.Brightness light;
        if (mapColour == MapColor.WATER || state.getFluidState().is(FluidTags.LAVA)) {
            int depth = 1;
            while (depth < 8 && chunk.getBlockState(at.set(x, y - depth, z)).getMapColor(level, at) == mapColour) {
                depth++;
            }
            light = depth < 3 ? MapColor.Brightness.HIGH : depth < 6 ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW;
        } else {
            light = north == Integer.MIN_VALUE || y == north ? MapColor.Brightness.NORMAL
                    : y > north ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW;
        }
        return mapColour.calculateARGBColor(light);
    }

    /**
     * Draws it framed, its top-left corner at ({@code left}, {@code top}): a run of one colour a fill, all of them one
     * thing to the game ({@link Fills}) - land not loaded is hatched a pixel in four, half its pixels a fill of their own,
     * and the Large Quarry's map, 65 chunks across, is mostly that: its 3,800 fills had the screen at 30 frames a second
     * where no screen ran at 450 (2026-12-24).
     */
    void draw(GuiGraphicsExtractor g, int left, int top) {
        int size = this.size;
        Fills map = new Fills();
        map.fill(left - 1, top - 1, left + size + 1, top + size + 1, FRAME);
        for (int pz = 0; pz < size; pz++) {
            int start = 0;
            for (int px = 1; px <= size; px++) {
                if (px == size || this.land[pz * size + px] != this.land[pz * size + start]) {
                    int colour = this.land[pz * size + start];
                    map.fill(left + start, top + pz, left + px, top + pz + 1, colour == 0 ? UNLOADED : colour);
                    start = px;
                }
            }
        }
        map.draw(g);
    }
}

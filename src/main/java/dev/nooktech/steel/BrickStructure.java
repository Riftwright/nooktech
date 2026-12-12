package dev.nooktech.steel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.machine.TecMachineBlock;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The shapes of the brick furnaces, built of Nether Bricks - the firebrick: baked netherrack, the stone of the fortresses
 * that ghasts' fire does not break (the user, 2026-10-28: 「ネザーレンガって耐火煉瓦だと思う」; any of #nooktech:firebricks,
 * the Nether Bricks, red, cracked and chiseled, mixed as the builder likes) - round a steel controller set in the middle of
 * the front's bottom row, facing out:
 * <ul>
 * <li><b>Coke Oven</b>: a cube three blocks each way, its middle hollow - the oven chamber the coal is baked in, sealed
 * from the air. 25 bricks.</li>
 * <li><b>Blast Furnace</b>: three wide, three deep and four high: a solid hearth, and above it a shaft three blocks tall
 * whose middle is hollow and open at the top - where it is charged. 32 bricks.</li>
 * </ul>
 * Built, every brick of it is the furnace to a hopper or a pipe (TecCapabilities): what goes in at any face goes in, what
 * it makes comes out at any face, as the brickwork of a real furnace is charged at its top and tapped at its foot. The
 * Blast Furnace's Iron Tap and Slag Notch stand for a brick in the middle of a side at its third or fourth course, and
 * nowhere else (FurnacePorts).
 */
public enum BrickStructure {
    COKE_OVEN(3),
    BLAST_FURNACE(4);

    /** What a furnace may be built of. */
    public static final TagKey<Block> FIREBRICKS = TagKey.create(Registries.BLOCK, NookTech.id("firebricks"));

    /**
     * Where the controller of the built furnace each brick asked of a server ({@link #furnaceAt}) was found, by level and
     * brick: the hoppers and pipes at a furnace's bricks ask at them again and again, and each look round a brick reads
     * a hundred blocks. An answer kept is taken only while it still holds - that controller there, built, the brick one of
     * its own, as a look round asks - and a furnace forgets its bricks' whenever it is built, falls short or goes
     * ({@link #forget}): a brick in the wall two furnaces share answers as a look round does, not as it did. Server levels
     * only, all on the server's thread; a level is held weakly and the answers hold no level, so a world closed is
     * forgotten with it.
     */
    private static final Map<Level, Long2ObjectOpenHashMap<BlockPos>> FOUND = new WeakHashMap<>();

    public final int height;

    BrickStructure(int height) {
        this.height = height;
    }

    /** Whether the block at local (x, y, z) - x across the front, y up from the controller's row, z back from it - is hollow. */
    public boolean hollow(int x, int y, int z) {
        if (x != 0 || z != 1) {
            return false;
        }
        return this == COKE_OVEN ? y == 1 : y >= 1;
    }

    /** Where local (x, y, z) is for a controller at {@code controller} facing {@code front}. */
    public static BlockPos at(BlockPos controller, Direction front, int x, int y, int z) {
        Direction across = front.getClockWise();
        Direction back = front.getOpposite();
        return controller.relative(across, x).above(y).relative(back, z);
    }

    /** Every brick of it, for a controller at {@code controller} facing {@code front}. */
    public List<BlockPos> bricks(BlockPos controller, Direction front) {
        List<BlockPos> bricks = new ArrayList<>();
        for (int y = 0; y < this.height; y++) {
            for (int z = 0; z < 3; z++) {
                for (int x = -1; x <= 1; x++) {
                    if ((x != 0 || y != 0 || z != 0) && !this.hollow(x, y, z)) {
                        bricks.add(at(controller, front, x, y, z));
                    }
                }
            }
        }
        return bricks;
    }

    /**
     * Whether {@code pos} is one of its bricks ({@link #bricks}), for a controller at {@code controller} facing
     * {@code front}: worked out from where it stands from the controller, with no list made.
     */
    public boolean holds(BlockPos controller, Direction front, BlockPos pos) {
        Direction across = front.getClockWise();
        Direction back = front.getOpposite();
        int dx = pos.getX() - controller.getX();
        int dz = pos.getZ() - controller.getZ();
        int x = dx * across.getStepX() + dz * across.getStepZ();
        int y = pos.getY() - controller.getY();
        int z = dx * back.getStepX() + dz * back.getStepZ();
        return x >= -1 && x <= 1 && y >= 0 && y < this.height && z >= 0 && z <= 2 && (x != 0 || y != 0 || z != 0) && !this.hollow(x, y, z);
    }

    /** Its hollow: the chamber, or the shaft. */
    public List<BlockPos> inside(BlockPos controller, Direction front) {
        List<BlockPos> inside = new ArrayList<>();
        for (int y = 0; y < this.height; y++) {
            if (this.hollow(0, y, 1)) {
                inside.add(at(controller, front, 0, y, 1));
            }
        }
        return inside;
    }

    /**
     * Whether {@code state}, standing at {@code pos}, one of its bricks' places, is laid there as one of them: a firebrick,
     * or the Blast Furnace's Iron Tap or Slag Notch where an outlet may be (FurnacePorts), and only there. The one rule for
     * its standing whole ({@link #wrong}) and for the bricks its unbuilt status counts as laid (TecStatus#unbuilt), which
     * left the outlets out: "29 of 32" for a furnace one brick short with both of them in (the self-check of 2026-11-28).
     */
    public boolean laid(BlockState state, BlockPos controller, Direction front, BlockPos pos) {
        return state.is(FIREBRICKS) || state.getBlock() instanceof FurnaceOutletBlock && FurnacePorts.outletPlace(this, controller, front, pos);
    }

    /**
     * What is missing or in the way of it standing whole, for the controller at {@code controller} facing {@code front}:
     * the first place found wrong, or null for none. Its hollow must be open (air), not filled.
     */
    public @Nullable BlockPos wrong(Level level, BlockPos controller, Direction front) {
        for (BlockPos pos : this.bricks(controller, front)) {
            if (!level.isLoaded(pos)) {
                return pos;
            }
            if (!this.laid(level.getBlockState(pos), controller, front, pos)) {
                return pos;
            }
        }
        for (BlockPos pos : this.inside(controller, front)) {
            // open, or the Blast Furnace's throat filled to its charge by its works (FurnaceWorks)
            if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir() && !FurnaceWorks.isWorks(level.getBlockState(pos))) {
                return pos;
            }
        }
        return null;
    }

    /**
     * Everything {@link #wrong} would come to, one after the other, for the controller at {@code controller} facing
     * {@code front}: the places still {@code missing} their brick, with nothing there a brick set would not replace; and
     * those {@code blocked} - a brick's place taken by something else, and whatever fills its hollow. Places not loaded
     * are left out. Safe on either side: a client shows them of its own world (FurnaceGuide).
     */
    public Shortfall shortOf(Level level, BlockPos controller, Direction front) {
        Set<BlockPos> missing = new HashSet<>();
        Set<BlockPos> blocked = new HashSet<>();
        for (BlockPos pos : this.bricks(controller, front)) {
            BlockState state = level.getBlockState(pos);
            if (level.isLoaded(pos) && !this.laid(state, controller, front, pos)) {
                (state.canBeReplaced() ? missing : blocked).add(pos);
            }
        }
        for (BlockPos pos : this.inside(controller, front)) {
            BlockState state = level.getBlockState(pos);
            if (level.isLoaded(pos) && !state.isAir() && !FurnaceWorks.isWorks(state)) {
                blocked.add(pos);
            }
        }
        return new Shortfall(missing, blocked);
    }

    /** Where a furnace falls short of standing whole ({@link #shortOf}). */
    public record Shortfall(Set<BlockPos> missing, Set<BlockPos> blocked) {
        public static final Shortfall NONE = new Shortfall(Set.of(), Set.of());

        /** Nothing is missing or in the way: it stands whole. */
        public boolean none() {
            return this.missing.isEmpty() && this.blocked.isEmpty();
        }
    }

    /**
     * Where a point of it is, for a controller at {@code controller} facing {@code front}: given in pixels of the
     * structure drawn facing south, as its steelwork is (tools/gen_models_furnace.py, client/BrickFurnaceRenderer) - x
     * across from its left as its front is faced, y up from its foot, z from its back to its front.
     */
    public static Vec3 point(BlockPos controller, Direction front, double x, double y, double z) {
        Direction right = front.getCounterClockWise();
        // from the middle of the controller's own block: the structure's left is a block to its left, its back two behind it
        double across = x / 16 - 1.5;
        double out = z / 16 - 2.5;
        return new Vec3(controller.getX() + 0.5 + across * right.getStepX() + out * front.getStepX(), controller.getY() + y / 16,
                controller.getZ() + 0.5 + across * right.getStepZ() + out * front.getStepZ());
    }

    /**
     * Where its fumes leave it, built, to go up as smoke: the Coke Oven's standpipe's open head at the back of its roof,
     * the Blast Furnace's throat.
     */
    public Vec3 flue(BlockPos controller, Direction front) {
        return this == COKE_OVEN ? point(controller, front, 8, 70, 8) : point(controller, front, 24, 64, 24);
    }

    /**
     * Its bricks and the steelwork drawn on them while it stands built: a little out from its faces, and its pipes up
     * over its roof - all that has to be in view for any of it to be drawn.
     */
    public AABB bounds(BlockPos controller, Direction front) {
        return AABB.encapsulatingFullBlocks(at(controller, front, -1, 0, 0), at(controller, front, 1, this.height - 1, 2))
                .inflate(0.25, 0, 0.25).expandTowards(0, 1.5, 0);
    }

    /** How many bricks it takes. */
    public int brickCount() {
        return this.bricks(BlockPos.ZERO, Direction.NORTH).size();
    }

    /**
     * Where the controller of a furnace shown built ({@link BrickFurnaceBlock#FORMED}) whose brick {@code pos} is stands, or
     * null: by its blocks alone, so a client can ask it (the renderer, leaving out what has no room against another
     * furnace). Looked for in the few places a controller can be from one of its bricks.
     */
    public static @Nullable BlockPos builtController(Level level, BlockPos pos) {
        for (int dy = -3; dy <= 0; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos at = pos.offset(dx, dy, dz);
                    BlockState state = level.isLoaded(at) ? level.getBlockState(at) : null;
                    if (state != null && state.getBlock() instanceof BrickFurnaceBlock furnace && state.getValue(BrickFurnaceBlock.FORMED)
                            && furnace.structure().holds(at, TecMachineBlock.front(state), pos)) {
                        return at;
                    }
                }
            }
        }
        return null;
    }

    /**
     * How much room the steelwork drawn on a face has at one course (client/BrickFurnaceRenderer, asking the client's
     * world). Its pieces stand across the face's whole width - buckstays at its edges, the bustle main along it, tuyeres
     * toward its sides - so it is left out only where all three blocks out from that course are solid: one block before
     * its middle (a barrel, a step of ground) left the pieces either side of it floating, and a tuyere's sight lit in the
     * air.
     */
    public enum Room {
        /** Some of it in the open: drawn whole, what stands into a block hidden in that block. */
        OPEN,
        /** Solid blocks all along it: left out, not drawn into them. */
        WALLED,
        /**
         * One built furnace's brickwork all along it: left out, and its corners with it - two furnaces side by side drew
         * their angles in the same place, and both flickered.
         */
        FURNACE
    }

    /**
     * The room the steelwork on the face of a furnace toward {@code face} has at course {@code course}, for a controller
     * at {@code controller} facing {@code front}: by the three blocks just out from that face at that course, before its
     * middle and either side of it.
     */
    public static Room room(Level level, BlockPos controller, Direction front, Direction face, int course) {
        BlockPos out = at(controller, front, 0, course, 1).relative(face, 2);
        BlockPos[] along = {out.relative(face.getCounterClockWise()), out, out.relative(face.getClockWise())};
        for (BlockPos pos : along) {
            if (!level.getBlockState(pos).isSolidRender()) {
                return Room.OPEN;
            }
        }
        BlockPos owner = null;
        for (BlockPos pos : along) {
            BlockPos of = level.getBlockState(pos).is(FIREBRICKS) ? builtController(level, pos) : null;
            if (of == null || owner != null && !owner.equals(of)) {
                return Room.WALLED;
            }
            owner = of;
        }
        return Room.FURNACE;
    }

    /**
     * The controller of a standing furnace whose brick {@code pos} is, of either kind, or null: looked for in the few
     * places a controller can be from one of its bricks - on a server, first where it was found last ({@link #FOUND}).
     */
    public static @Nullable BrickFurnaceBlockEntity furnaceAt(Level level, BlockPos pos) {
        Long2ObjectOpenHashMap<BlockPos> found = level.isClientSide() ? null : FOUND.computeIfAbsent(level, key -> new Long2ObjectOpenHashMap<>());
        BlockPos was = found == null ? null : found.get(pos.asLong());
        BrickFurnaceBlockEntity furnace = was == null ? null : standing(level, was, pos);
        if (furnace != null) {
            return furnace;
        }
        for (int dy = -3; dy <= 0; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos at = pos.offset(dx, dy, dz);
                    furnace = standing(level, at, pos);
                    if (furnace != null) {
                        if (found != null) {
                            found.put(pos.asLong(), at.immutable());
                        }
                        return furnace;
                    }
                }
            }
        }
        if (was != null) {
            found.remove(pos.asLong());
        }
        return null;
    }

    /** The furnace whose controller is at {@code at}, if it stands built and {@code pos} is one of its bricks; else null. */
    private static @Nullable BrickFurnaceBlockEntity standing(Level level, BlockPos at, BlockPos pos) {
        if (!level.isLoaded(at)) {
            return null;
        }
        BlockState state = level.getBlockState(at);
        return state.getBlock() instanceof BrickFurnaceBlock && level.getBlockEntity(at) instanceof BrickFurnaceBlockEntity furnace
                && furnace.formed() && furnace.structure().holds(at, TecMachineBlock.front(state), pos) ? furnace : null;
    }

    /**
     * Forgets where the furnace of each of {@code bricks} was found ({@link #furnaceAt}): their furnace was just built,
     * fell short or went, and a brick of two furnaces side by side may now be the other's.
     */
    static void forget(Level level, List<BlockPos> bricks) {
        Long2ObjectOpenHashMap<BlockPos> found = level.isClientSide() ? null : FOUND.get(level);
        if (found != null) {
            for (BlockPos brick : bricks) {
                found.remove(brick.asLong());
            }
        }
    }

    /** Where the controller of brick {@code pos}'s furnace was last found on this server and is still kept, or null (for tests). */
    public static @Nullable BlockPos foundController(Level level, BlockPos pos) {
        Long2ObjectOpenHashMap<BlockPos> found = level.isClientSide() ? null : FOUND.get(level);
        return found == null ? null : found.get(pos.asLong());
    }
}

package dev.nooktech.steel;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * An unbuilt brick furnace shown to the player building it: every place still missing its brick and everything in the way
 * at once ({@link BrickStructure#shortOf}), framed as the Building Wands frame what a click would build
 * (client/FurnaceGuideFrames). Its door used while it falls short sets it going, on that player's own client - nothing is
 * sent - and it follows the bricks as they are laid, for half a minute from the last one laid; a screen open over the
 * view holds its time. Over once the furnace stands whole, its door is gone or the player has gone off.
 * <p>
 * (The user, 2026-12-12: 「他のガイド（コンベアや建築ワンド）と雰囲気が違いすぎて浮く気がするかな」, of the first one's red dust
 * along the edges of one place after another for five seconds, which ran out behind the door's own screen.)
 * <p>
 * Drawn by the client, worked out here in common code, so the tests can see it.
 */
public final class FurnaceGuide {
    /** How long it stays from the last change to the brickwork, in ticks. */
    public static final int LIFE = 600;
    /** How far from the door the player may go and still see it. */
    public static final double REACH = 32.0;

    private static @Nullable FurnaceGuide shown;

    private final BlockPos door;
    private BrickStructure.Shortfall left = BrickStructure.Shortfall.NONE;
    private int age;
    private int life = LIFE;

    public FurnaceGuide(BlockPos door) {
        this.door = door.immutable();
    }

    /** The furnace of the door at {@code pos}, just used, shown from now on in place of any other (client only). */
    static void show(Level level, BlockPos pos) {
        FurnaceGuide guide = new FurnaceGuide(pos);
        shown = guide.look(level) ? guide : null;
    }

    /** The one being shown on this client, or null. */
    public static @Nullable FurnaceGuide shown() {
        return shown;
    }

    /** Shows none (the world left). */
    public static void clear() {
        shown = null;
    }

    /** A tick of the one being shown, for a player whose eye is at {@code eye}; {@code held} while a screen covers their view. */
    public static void tickShown(Level level, Vec3 eye, boolean held) {
        if (shown != null && !shown.tick(level, eye, held)) {
            shown = null;
        }
    }

    /** Looks the brickwork over again and counts a tick down; false when it is over. Public for tests. */
    public boolean tick(Level level, Vec3 eye, boolean held) {
        BrickStructure.Shortfall before = this.left;
        if (!this.look(level) || !this.door.closerToCenterThan(eye, REACH)) {
            return false;
        }
        this.age++;
        if (!this.left.equals(before)) {
            this.life = LIFE;
        } else if (!held) {
            this.life--;
        }
        return this.life > 0;
    }

    /** Looks at what the furnace still falls short by; false if it does not, or its door is no longer there. */
    private boolean look(Level level) {
        BlockState state = level.getBlockState(this.door);
        this.left = state.getBlock() instanceof BrickFurnaceBlock furnace
                ? furnace.structure().shortOf(level, this.door, TecMachineBlock.front(state)) : BrickStructure.Shortfall.NONE;
        return !this.left.none();
    }

    /** What it still falls short by. */
    public BrickStructure.Shortfall left() {
        return this.left;
    }

    /** How long it has been shown, in ticks. */
    public int age() {
        return this.age;
    }

    /** How many ticks it has left. */
    public int life() {
        return this.life;
    }
}

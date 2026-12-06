package dev.nooktech.hopper;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/**
 * Items on their way along a Long Hopper's pipes, unseen: what they are, the outlet they make for, the pipes they pass
 * (from the intake out: their route's own, shared with every other on it) and the ticks until they reach it. Kept by
 * the intake that sent them; saved with it without their pipes - a line's every pipe written again for every item on it
 * made a busy long line's chunk half a megabyte - and given their route's again when the intake next walks its line.
 */
public final class Transit {
    public static final Codec<Transit> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.fieldOf("stack").forGetter(t -> t.stack),
            BlockPos.CODEC.fieldOf("outlet").forGetter(t -> t.outlet),
            Codec.INT.fieldOf("ticks").forGetter(t -> t.ticks)).apply(i, (stack, outlet, ticks) -> new Transit(stack, outlet, null, ticks)));

    ItemStack stack;
    BlockPos outlet;
    /** Its pipes; null after loading until its intake's walk finds its outlet again. */
    long @Nullable [] path;
    int ticks;
    /**
     * When its outlet was found off the line (turned away, taken away) with no other to take it, the game time; or
     * {@link #ON_LINE}. Not saved: one loaded waits its while again from when its intake next walks its line.
     */
    long lostAt = ON_LINE;

    /** {@link #lostAt} while its outlet is on the line (or out of the loaded world, where it is waited for). */
    static final long ON_LINE = Long.MIN_VALUE;

    Transit(ItemStack stack, BlockPos outlet, long @Nullable [] path, int ticks) {
        this.stack = stack;
        this.outlet = outlet;
        this.path = path;
        this.ticks = ticks;
    }
}

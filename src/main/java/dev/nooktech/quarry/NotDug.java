package dev.nooktech.quarry;

import dev.nooktech.NookTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The blocks the digging machines leave where they stand - the Quarry, the Large Quarry and the Block Breaker - as they
 * leave bedrock: those of the tag {@link #TAG}, empty as it comes, for a modpack to fill (2026-12-14: a pack had no way to
 * keep a block from them but a claim).
 */
public final class NotDug {
    public static final TagKey<Block> TAG = TagKey.create(Registries.BLOCK, NookTech.id("not_dug"));

    private NotDug() {}

    /** Whether the machines leave {@code state}. */
    public static boolean leaves(BlockState state) {
        return state.is(TAG);
    }
}

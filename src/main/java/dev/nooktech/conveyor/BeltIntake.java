package dev.nooktech.conveyor;

import dev.nooktech.NookTech;
import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nookworks.sorter.SorterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;

/**
 * What a Conveyor Belt hands down into, as an item passes the middle of the belt over it: a block that takes from above
 * ({@code nooktech:takes_from_belts}) - a hopper (not one locked by redstone), a Long Hopper Intake (as its redstone mode
 * lets it), Nookworks' sorters - through its item handler on its top, as much as it takes; the rest rides on. So nothing
 * passes over one unseen at any belt speed (a hopper alone takes a lying stack every eight ticks, and a fast belt carried
 * things past it).
 * <p>
 * A sorter takes off the belt only what it is set to sort ({@code SorterBlockEntity.isRegistered}, its settings' sense
 * included), and lets the rest ride on - a sorting line, where under a chest it takes everything (agreed with the
 * Nookworks session, 2026-10-30) - and what its Keep Out row names it refuses through its handler itself.
 */
public final class BeltIntake {
    /** The blocks a belt hands down into. */
    public static final TagKey<Block> TAKES_FROM_BELTS = TagKey.create(Registries.BLOCK, NookTech.id("takes_from_belts"));

    private BeltIntake() {}

    /**
     * Hands {@code item}, passing the middle of the belt at {@code belt}, down into the block under it, as much of it as
     * that takes; returns whether all of it went.
     */
    static boolean handDown(ServerLevel level, BlockPos belt, ItemEntity item) {
        BlockPos below = belt.below();
        BlockState state = level.getBlockState(below);
        ItemStack stack = item.getItem();
        if (!item.isAlive() || stack.isEmpty() || !state.is(TAKES_FROM_BELTS) || !takes(level, below, state, stack)) {
            return false;
        }
        ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, below, Direction.UP);
        if (handler == null) {
            return false;
        }
        ItemStack left = ItemUtil.insertItemReturnRemaining(handler, stack.copy(), false, null);
        if (left.getCount() == stack.getCount()) {
            return false;
        }
        if (left.isEmpty()) {
            item.discard();
            return true;
        }
        item.setItem(left);
        return false;
    }

    /** Whether the block at {@code pos} would take {@code stack} from a belt over it now. */
    private static boolean takes(ServerLevel level, BlockPos pos, BlockState state, ItemStack stack) {
        if (state.hasProperty(HopperBlock.ENABLED) && !state.getValue(HopperBlock.ENABLED)) {
            return false;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof LongHopperIntakeBlockEntity intake) {
            return intake.takesIn();
        }
        if (entity instanceof SorterBlockEntity sorter) {
            return sorter.isRegistered(stack);
        }
        return true;
    }
}

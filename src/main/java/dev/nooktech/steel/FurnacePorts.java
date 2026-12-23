package dev.nooktech.steel;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.CartContainers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;

/**
 * Where the brick furnaces give out at a side (the user, 2026-11-26: taking out only from below was 「見た目的に」 poor;
 * then 「コークス炉は 押し出し機 反対側に排出する扉」「高炉は出口を2つにするのはよいと思う...横側3段目くらいに作っておけば、
 * コンベアやホッパーで受け止められるし」):
 * <ul>
 * <li>the Coke Oven's {@link CokePusherBlock} set against the middle of one of its sides at the chamber's course, facing
 * in; its coke and sulfur pushed out through a door in the side opposite, dropped there;</li>
 * <li>the Blast Furnace's {@link FurnaceOutletBlock}s - the Iron Tap, the Slag Notch - set for a brick in the middle of
 * a side, at its third or fourth course, each dropping its own as it is made.</li>
 * </ul>
 * Into a container or a chest minecart there if there is one, else dropped straight down from the opening, where a hopper
 * or a belt under it catches it; with neither, it waits in the furnace. A furnace with none of them works as before.
 * Sides are by {@link BrickStructure#at}'s x: +1 the side clockwise of its front, -1 the other.
 */
public final class FurnacePorts {
    private FurnacePorts() {}

    /** The courses an outlet may stand at in the Blast Furnace's sides: its third and fourth (over its bustle main and tuyeres). */
    public static final int OUTLET_LOW = 2;
    public static final int OUTLET_HIGH = 3;
    /** The Coke Oven's chamber's course: its pusher and its door stand at it. */
    public static final int CHAMBER = 1;

    /** The way out from side {@code x} (+1 or -1) of a furnace facing {@code front}. */
    public static Direction out(Direction front, int x) {
        return x > 0 ? front.getClockWise() : front.getCounterClockWise();
    }

    /** Whether {@code pos} is where an Iron Tap or a Slag Notch may stand for a brick of {@code structure}. */
    public static boolean outletPlace(BrickStructure structure, BlockPos controller, Direction front, BlockPos pos) {
        if (structure != BrickStructure.BLAST_FURNACE) {
            return false;
        }
        for (int x = -1; x <= 1; x += 2) {
            for (int y = OUTLET_LOW; y <= OUTLET_HIGH; y++) {
                if (BrickStructure.at(controller, front, x, y, 1).equals(pos)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** An outlet of a built Blast Furnace: where it stands, which way out, what kind. */
    public record Outlet(BlockPos pos, Direction out, FurnaceOutletBlock.Kind kind) {}

    /**
     * The Blast Furnace's outlets standing in its sides, each turned to face out of the furnace if it was not: it is set
     * into a gap in the wall from outside, whichever way its setter faced.
     */
    public static List<Outlet> outlets(Level level, BlockPos controller, Direction front) {
        List<Outlet> outlets = new ArrayList<>();
        for (int x = -1; x <= 1; x += 2) {
            Direction out = out(front, x);
            for (int y = OUTLET_LOW; y <= OUTLET_HIGH; y++) {
                BlockPos pos = BrickStructure.at(controller, front, x, y, 1);
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof FurnaceOutletBlock outlet) {
                    if (state.getValue(FurnaceOutletBlock.FACING) != out && !level.isClientSide()) {
                        level.setBlock(pos, state.setValue(FurnaceOutletBlock.FACING, out), 3);
                    }
                    outlets.add(new Outlet(pos, out, outlet.kind()));
                }
            }
        }
        return outlets;
    }

    /** Where the Coke Oven's pusher stands on side {@code x}: out from the middle of that side at the chamber's course. */
    public static BlockPos pusherAt(BlockPos controller, Direction front, int x) {
        return BrickStructure.at(controller, front, 2 * x, CHAMBER, 1);
    }

    /** Whether a pusher stands on side {@code x} of the oven, facing into it. */
    public static boolean pusherOn(Level level, BlockPos controller, Direction front, int x) {
        BlockState state = level.getBlockState(pusherAt(controller, front, x));
        return state.getBlock() instanceof CokePusherBlock && state.getValue(CokePusherBlock.FACING) == out(front, -x);
    }

    /**
     * The side the Coke Oven's pusher works from: +1 or -1, or 0 for none - none set against it, or one on each side, when
     * neither has a door to push through.
     */
    public static int pusherSide(Level level, BlockPos controller, Direction front) {
        boolean right = pusherOn(level, controller, front, 1);
        boolean left = pusherOn(level, controller, front, -1);
        return right == left ? 0 : right ? 1 : -1;
    }

    /** The cell out from the Coke Oven's door, on the side opposite its pusher's ({@code pusher}). */
    public static BlockPos doorOut(BlockPos controller, Direction front, int pusher) {
        return BrickStructure.at(controller, front, -2 * pusher, CHAMBER, 1);
    }

    /** The container at {@code out}, opening toward the furnace ({@code from} its way out): a block's, or a chest minecart's or boat's. */
    private static @Nullable ResourceHandler<ItemResource> containerAt(ServerLevel level, BlockPos out, Direction from) {
        ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, out, from.getOpposite());
        return handler != null ? handler : CartContainers.at(level, out, from.getOpposite());
    }

    /** Whether what is dropped can fall through the cell at {@code pos}: nothing in it to collide with. */
    private static boolean open(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /**
     * Whether {@code stack} can go out into the cell {@code out}: a container there with room for some of it; or, the
     * cell open, a cart with room on the rail it would land on (MachineIO#railBelow), or no rail under it at all. Never
     * onto a rail with no cart on it, as Nookworks' machines since its f1227370 and 1b18f07a (the user, 2026-11-26:
     * 「NWに確認して、揃えて対応して」): it waits for the next cart. Nor, with no block there that takes it, while the
     * entities there are not in ({@link CartContainers#entitiesIn}): {@code out} may be in the next chunk, its blocks
     * loaded before its entities, a cart or boat there unseen - it waits for them (the r25 check of 2026-11-28).
     */
    public static boolean canGive(ServerLevel level, BlockPos out, Direction from, ItemStack stack) {
        return canGive(level, out, from, stack, null);
    }

    /**
     * {@link #canGive(ServerLevel, BlockPos, Direction, ItemStack)} for what the furnace at {@code furnace} made: nor
     * dropped into the open while another mod's pipe, funnel or arm set on the furnace draws it - it waits in the furnace
     * for that (Nookworks' ForeignOutlets, as {@code machine.OutputBuffer}; the user's word of 2026-12-20). A container or
     * a cart out there still comes first.
     */
    public static boolean canGive(ServerLevel level, BlockPos out, Direction from, ItemStack stack, @Nullable BlockPos furnace) {
        ResourceHandler<ItemResource> handler = containerAt(level, out, from);
        if (handler == null && open(level, out)) {
            if (!CartContainers.entitiesIn(level, out)) {
                return false;
            }
            BlockPos rail = dev.nookworks.machine.MachineIO.railBelow(level, out);
            if (rail == null) {
                return furnace == null || !dev.nookworks.machine.ForeignOutlets.takes(level, furnace, stack);
            }
            handler = dev.nookworks.machine.MachineIO.entitiesLoaded(level, rail) ? dev.nookworks.machine.MachineIO.itemsAt(level, rail, Direction.UP) : null;
            if (handler == null) {
                return false;
            }
        }
        return handler != null && ItemUtil.insertItemReturnRemaining(handler, stack.copy(), true, null).getCount() < stack.getCount();
    }

    /**
     * Gives {@code stack} out into the cell {@code out}: into a container there, or a cart on the rail it would fall onto,
     * or dropped at {@code at} with nothing to throw it, so it falls straight down. What could not go comes back - all of
     * it, with no block there that takes it, while the entities there are not in ({@link #canGive}).
     */
    public static ItemStack give(ServerLevel level, BlockPos out, Direction from, ItemStack stack, Vec3 at) {
        return give(level, out, from, stack, at, null);
    }

    /**
     * {@link #give(ServerLevel, BlockPos, Direction, ItemStack, Vec3)} for what the furnace at {@code furnace} made: all of
     * it comes back as well where it would be dropped while another mod's outlet set on the furnace draws it
     * ({@link #canGive(ServerLevel, BlockPos, Direction, ItemStack, BlockPos)}).
     */
    public static ItemStack give(ServerLevel level, BlockPos out, Direction from, ItemStack stack, Vec3 at, @Nullable BlockPos furnace) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ResourceHandler<ItemResource> handler = containerAt(level, out, from);
        if (handler != null) {
            return ItemUtil.insertItemReturnRemaining(handler, stack.copy(), false, null);
        }
        if (!open(level, out) || !CartContainers.entitiesIn(level, out)) {
            return stack; // a cart or boat there unseen, and a drop there maybe lost, until they are in (the r25 check of 2026-11-28)
        }
        // landing on a rail: into a cart there, the rest waiting (Nookworks' one reckoning of a fall)
        ItemStack onto = dev.nookworks.machine.MachineIO.ontoRail(level, out, stack);
        if (onto != null) {
            return onto;
        }
        if (furnace != null && dev.nookworks.machine.ForeignOutlets.takes(level, furnace, stack)) {
            return stack;
        }
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack.copy(), 0.0, 0.0, 0.0);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        return ItemStack.EMPTY;
    }
}

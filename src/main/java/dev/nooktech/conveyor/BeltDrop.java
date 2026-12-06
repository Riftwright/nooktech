package dev.nooktech.conveyor;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A Conveyor Belt's top as what stands over it sees it: what a block over a flat belt hands down - Nookworks' machines
 * hand what they make into the container below, a hopper pushes down - drops out of that block's foot onto the belt's
 * front half, to be carried on (a Loading Arm on a machine feeds it from the belt before it: LoadingArmBlockEntity). It
 * takes nothing while what lies on it, what lies still on the way from it to its run's end and what is piled there are
 * pile enough, as a Long Hopper outlet sets nothing down then (what rides on along the way counts for nothing: it piles
 * nowhere); it gives nothing out.
 */
final class BeltDrop extends SnapshotJournal<List<ItemStack>> implements ResourceHandler<ItemResource> {
    /** How far ahead of the belt's middle what is handed down is set. */
    static final double SET_AT = 0.25;
    /** How far under the block over the belt what it hands down comes out, its bottom: an item's height, and a little. */
    static final double DROP_FROM = 0.27;

    private final ConveyorBeltBlockEntity belt;
    private List<ItemStack> coming = new ArrayList<>();

    BeltDrop(ConveyorBeltBlockEntity belt) {
        this.belt = belt;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public ItemResource getResource(int index) {
        return ItemResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int index) {
        return 0;
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return resource.isEmpty() ? 64 : resource.getMaxStackSize();
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return true;
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (index != 0 || resource.isEmpty() || amount <= 0 || !(this.belt.getLevel() instanceof ServerLevel level)
                || this.belt.isRemoved() || this.belt.getBlockState().getValue(ConveyorBeltBlock.SLOPE) != ConveyorBeltBlock.Slope.FLAT
                || this.crowded(level)) {
            return 0;
        }
        int taken = Math.min(amount, resource.getMaxStackSize());
        this.updateSnapshots(transaction);
        this.coming.add(resource.toStack(taken));
        return taken;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        return 0;
    }

    /** Whether what lies on the belt, still on its way to its run's end and there, and on its way here is pile enough to take no more. */
    private boolean crowded(ServerLevel level) {
        BlockPos pos = this.belt.getBlockPos();
        List<ItemEntity> lying = ConveyorBeltBlockEntity.wayPile(level, pos);
        int things = lying.size() + this.coming.size();
        double stacks = 0;
        for (ItemEntity item : lying) {
            stacks += (double) item.getItem().getCount() / item.getItem().getMaxStackSize();
        }
        for (ItemStack stack : this.coming) {
            stacks += (double) stack.getCount() / stack.getMaxStackSize();
        }
        return things >= LongHopperOutletBlockEntity.MOST_LYING_ITEMS || stacks >= LongHopperOutletBlockEntity.MOST_LYING;
    }

    @Override
    protected List<ItemStack> createSnapshot() {
        return new ArrayList<>(this.coming);
    }

    @Override
    protected void revertToSnapshot(List<ItemStack> snapshot) {
        this.coming = snapshot;
    }

    @Override
    protected void onRootCommit(List<ItemStack> original) {
        if (!(this.belt.getLevel() instanceof ServerLevel level) || this.coming.isEmpty()) {
            return;
        }
        BlockPos pos = this.belt.getBlockPos();
        Direction facing = this.belt.facing();
        double x = pos.getX() + 0.5 + facing.getStepX() * SET_AT;
        // out of the foot of what stands over it, dropping the few pixels onto the belt: things popping out one by one
        double y = pos.getY() + 1.0 - DROP_FROM;
        double z = pos.getZ() + 0.5 + facing.getStepZ() * SET_AT;
        for (ItemStack stack : this.coming) {
            ItemEntity item = new ItemEntity(level, x, y, z, stack, 0.0, 0.0, 0.0);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
        this.coming = new ArrayList<>();
        this.belt.droppedOn(level.getGameTime());
    }
}

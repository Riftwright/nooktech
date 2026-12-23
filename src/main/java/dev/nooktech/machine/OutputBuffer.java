package dev.nooktech.machine;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import dev.nookworks.machine.ForeignOutlets;
import dev.nookworks.machine.MachineIO;
import net.neoforged.neoforge.transfer.item.ItemUtil;

/**
 * A machine's results: into its result slots ({@code first} on, {@code count} of them, or slots listed in the order they
 * fill), and from there out as Nookworks' Crusher, Sifter and Compressor hand theirs out (MachineIO.deliverBelow): into
 * the container below, or with none there dropped out of the machine - below it if that is open, else on top if that is
 * ({@link #handDown}). Only a full container below, or a block both under the machine and on it, keeps them in the slots -
 * or another mod's pipe, funnel or arm set on the machine that draws them: what it takes waits in its slot for it where it
 * would have been dropped, the machine working on while they have room (Nookworks' ForeignOutlets, the user's word of
 * 2026-12-20; a container or a cart below still comes first, what such a pipe passes over falls, and with none all is as
 * before) - and what the slots cannot take is kept back ({@code pending}), saved, handed out first, and dropped if the
 * machine is broken. With no room below, the
 * slots are tried again a hopper's beat later, not every tick (Nookworks' OutputRetry: a full chest under a line of
 * machines cost each of them a lookup and a try at every slot, every tick); the beat is not saved, so a machine just
 * loaded tries at once.
 */
public final class OutputBuffer {
    /** A hopper's beat, in ticks: how long a try that moved nothing waits before the next. */
    public static final int BEAT = 8;
    private final NonNullList<ItemStack> items;
    private final int[] slots;
    /** The result slots as a list, read and written through to the machine's own. */
    private final List<ItemStack> view;
    private final List<ItemStack> pending = new ArrayList<>();
    private long retryAt;
    /** Whether the machine holds what it has made, handing nothing out: stopped by redstone ({@link #heldWhile}). */
    private BooleanSupplier held = () -> false;

    public OutputBuffer(NonNullList<ItemStack> items, int first, int count) {
        this(items, range(first, count));
    }

    /**
     * Results into {@code slots}, filled in that order: a machine given more result slots after its others (the Auto
     * Crafter's, after its gear's fitting) lists them so, and what a save held in each slot stays where it was.
     */
    public OutputBuffer(NonNullList<ItemStack> items, int[] slots) {
        this.items = items;
        this.slots = slots.clone();
        this.view = new AbstractList<>() {
            @Override
            public ItemStack get(int index) {
                return OutputBuffer.this.items.get(OutputBuffer.this.slots[index]);
            }

            @Override
            public ItemStack set(int index, ItemStack stack) {
                return OutputBuffer.this.items.set(OutputBuffer.this.slots[index], stack);
            }

            @Override
            public int size() {
                return OutputBuffer.this.slots.length;
            }
        };
    }

    private static int[] range(int first, int count) {
        int[] slots = new int[count];
        for (int i = 0; i < count; i++) {
            slots[i] = first + i;
        }
        return slots;
    }

    /**
     * Hands nothing out while {@code held} says so - the machine stopped by redstone, as Nookworks' machines hold theirs
     * since its next db2bc0ab (MachineBlockEntity#holdsOutput, a locked hopper's rule: nothing into the container below,
     * no cart filled, nothing dropped) - what it made waiting in its slots, where a pipe or hopper may still draw it.
     */
    public OutputBuffer heldWhile(BooleanSupplier held) {
        this.held = held;
        return this;
    }

    /** Whether it holds what it has made now: {@link #heldWhile}. */
    public boolean held() {
        return this.held.getAsBoolean();
    }

    /** Whether anything it made waits in it: in its slots or kept back. */
    public boolean holdsAny() {
        if (!this.pending.isEmpty()) {
            return true;
        }
        for (ItemStack stack : this.view) {
            if (!stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Whether something is kept back for want of room: the machine waits. */
    public boolean blocked() {
        return !this.pending.isEmpty();
    }

    /**
     * Whether the result slots have room for all of {@code stack} now, nothing kept back: a machine that waits for room
     * before it finishes a job (the Wire Drawer) asks this, so nothing it makes is kept out of sight.
     */
    public boolean fits(ItemStack stack) {
        return this.fits(List.of(stack));
    }

    /**
     * Whether the result slots have room for all of {@code stacks} at once, each stored in turn as {@link #store} stores
     * it, nothing kept back: what a craft makes and what its recipe leaves (a cake and its buckets) are asked together,
     * so neither is made to wait out of sight.
     */
    public boolean fits(List<ItemStack> stacks) {
        if (this.blocked()) {
            return false;
        }
        List<ItemStack> trial = new ArrayList<>(this.view.size());
        for (ItemStack held : this.view) {
            trial.add(held.copy());
        }
        for (ItemStack stack : stacks) {
            ItemStack left = stack.copy();
            put(trial, left);
            if (!left.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public boolean isResult(int slot) {
        for (int s : this.slots) {
            if (s == slot) {
                return true;
            }
        }
        return false;
    }

    public int[] slots() {
        return this.slots.clone();
    }

    /**
     * Into the result slots - topping up stacks of the same thing first, then into empty ones, so one result is not
     * split over two slots - what does not fit kept back.
     */
    public void store(ItemStack stack) {
        put(this.view, stack);
        if (!stack.isEmpty()) {
            this.pending.add(stack);
        }
    }

    /** Puts what it can of {@code stack} into {@code slots} as {@link #store} does; what does not fit is left in it. */
    private static void put(List<ItemStack> slots, ItemStack stack) {
        for (int i = 0; i < slots.size() && !stack.isEmpty(); i++) {
            ItemStack held = slots.get(i);
            if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, stack) && held.getCount() < held.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
                held.grow(move);
                stack.shrink(move);
            }
        }
        for (int i = 0; i < slots.size() && !stack.isEmpty(); i++) {
            if (slots.get(i).isEmpty()) {
                slots.set(i, stack.copy());
                stack.setCount(0);
            }
        }
    }

    /**
     * What was kept back goes into the result slots as they have room, nothing handed out: for a machine whose results are
     * drawn from its slots by others (a brick furnace's hoppers), with no container of its own to flush into.
     */
    public void settle() {
        if (!this.pending.isEmpty()) {
            List<ItemStack> waiting = new ArrayList<>(this.pending);
            this.pending.clear();
            waiting.forEach(this::store);
        }
    }

    /**
     * What waits goes into the container below, or with none there is dropped out (below if open, else on top if open),
     * then what was kept back into the slots; with a full container below taking none of it, or nowhere open to drop it,
     * again a beat later.
     */
    public void flush(ServerLevel level, BlockPos pos) {
        this.flush(level, pos, Direction.DOWN);
    }

    /**
     * As {@link #flush(ServerLevel, BlockPos)}, handed out at {@code side} instead of below: the Block Breaker pointing
     * down, whose space below is the hole it digs, hands what it breaks up, into a container on top of it or onto it.
     */
    public void flush(ServerLevel level, BlockPos pos, Direction side) {
        if (this.held()) {
            // held: nothing handed out, but what was kept back still goes into the slots as they make room (a pipe
            // drawing from them), so it is not out of reach
            if (!this.pending.isEmpty()) {
                this.settle();
                changed(level, pos);
            }
            return;
        }
        if (level.getGameTime() < this.retryAt) {
            return;
        }
        boolean anyHeld = false;
        boolean moved = false;
        for (int i : this.slots) {
            ItemStack held = this.items.get(i);
            if (!held.isEmpty()) {
                anyHeld = true;
                ItemStack left = deliver(level, pos, side, held, true);
                moved |= left.getCount() != held.getCount();
                this.items.set(i, left);
            }
        }
        this.retryAt = anyHeld && !moved ? level.getGameTime() + BEAT : 0;
        if (!this.pending.isEmpty()) {
            List<ItemStack> waiting = new ArrayList<>(this.pending);
            this.pending.clear();
            waiting.forEach(this::store);
            moved = true;
        }
        if (moved) {
            // what went out is no longer the machine's: its chunk is saved again. Dropped into another chunk or onto a
            // belt, nothing else marked it, and a reload gave back the slots as last saved beside what had been dropped
            // (the 2026-10-29 review)
            changed(level, pos);
        }
    }

    /**
     * The machine at {@code pos}'s slots changed by its buffer: its chunk saved again, and the comparators reading it told,
     * as a block entity's setChanged tells them - an idle machine whose results waited behind a full chest handed them
     * down when it was emptied, and a comparator on it went on reading them (the self-check of 2026-11-28).
     */
    private static void changed(ServerLevel level, BlockPos pos) {
        level.blockEntityChanged(pos);
        BlockState state = level.getBlockState(pos);
        if (!state.isAir()) {
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
    }

    /**
     * Into the container below {@code pos} (what did not fit comes back), or with none there dropped out as Nookworks'
     * machines drop theirs (MachineIO.deliverBelow) - below if that cell is open, else on top - but never into a block:
     * with something solid both under it and on it, all of it comes back, kept for the machine to wait with (set on top
     * regardless, a result came out inside the block standing there and was pushed out of it wherever it could go -
     * stone on an Electric Sifter, 2026-11-01). For what a machine hands down that it can keep and did not make: a
     * crafter's or a loom's stray stock, wood a Woodcutter no longer cuts. No pipe draws those from where they lie, so they
     * wait for none.
     */
    public static ItemStack handDown(ServerLevel level, BlockPos pos, ItemStack stack) {
        return deliver(level, pos, Direction.DOWN, stack, false);
    }

    /**
     * As {@link #handDown}, for what the machine made and keeps in a slot a pipe can have it from (a brewer's finished
     * bottles): with another mod's pipe set on the machine that draws it, it comes back and waits for that, as the results
     * {@link #flush} hands out do.
     */
    public static ItemStack handDownMade(ServerLevel level, BlockPos pos, ItemStack stack) {
        return deliver(level, pos, Direction.DOWN, stack, true);
    }

    /**
     * Into the container at {@code side} of {@code pos} - a block, or with none a chest minecart or boat there
     * ({@link CartContainers}) - what did not fit coming back; or with none there dropped out:
     * into that side's space if it is open, else on top if that is; with neither open, all of it comes back. Never onto
     * a rail, as Nookworks' machines since its f1227370 and 1b18f07a (the user, 2026-11-26: 「NWに確認して、揃えて対応して」):
     * where what it lets go would land on a rail (MachineIO#ontoRail: there, or falling to it), it fills a cart there, the
     * rest - all of it with no cart - waiting for the next, not set on top instead; a rail on top is passed over.
     * {@code made}: the machine made it, and it comes back as well where it would be dropped while another mod's outlet
     * set on the machine draws it (ForeignOutlets#takes, asked at every try: the class comment).
     */
    private static ItemStack deliver(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean made) {
        BlockPos next = pos.relative(side);
        var handler = level.getCapability(Capabilities.Item.BLOCK, next, side.getOpposite());
        if (handler == null) {
            handler = CartContainers.at(level, next, side.getOpposite()); // a chest minecart or boat there, as a hopper fills one
        }
        if (handler != null) {
            return ItemUtil.insertItemReturnRemaining(handler, stack.copy(), false, null);
        }
        if (!CartContainers.entitiesIn(level, next)) {
            // a chunk's blocks tick before its entities are in: a cart there is not found yet, and what is dropped there
            // may be lost - it waits for them, a beat later (the r25 check of 2026-11-28)
            return stack;
        }
        ItemStack onto = MachineIO.ontoRail(level, next, stack);
        if (onto != null) {
            return onto;
        }
        if (made && ForeignOutlets.takes(level, pos, stack)) {
            return stack;
        }
        boolean open = open(level, next);
        if (!open && (side == Direction.UP || !open(level, pos.above()) || MachineIO.railAt(level, pos.above()))) {
            return stack;
        }
        BlockPos at = open ? next : pos.above();
        level.addFreshEntity(new ItemEntity(level, at.getX() + 0.5, at.getY() + (open && side == Direction.DOWN ? 0.6 : 0.1), at.getZ() + 0.5,
                stack.copy(), 0.0, 0.0, 0.0));
        return ItemStack.EMPTY;
    }

    /** Whether what is dropped out can lie in the cell at {@code pos}: nothing there to collide with, as Nookworks judges below. */
    private static boolean open(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** The machine is broken: what was kept back drops with it. */
    public void drop(Level level, BlockPos pos) {
        for (ItemStack stack : this.pending) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        }
        this.pending.clear();
    }

    public void save(ValueOutput output) {
        if (!this.pending.isEmpty()) {
            output.store("pending", ItemStack.CODEC.listOf(), List.copyOf(this.pending));
        }
    }

    public void load(ValueInput input) {
        this.pending.clear();
        this.pending.addAll(input.read("pending", ItemStack.CODEC.listOf()).orElse(List.of()));
    }
}

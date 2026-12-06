package dev.nooktech.packing;

import java.util.function.Predicate;
import java.util.function.BooleanSupplier;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecParts;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nooktech.ropeway.RopewayPierBlock;
import dev.nooktech.ropeway.RopewayStationBlock;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Cargo Bales (貨物ベール): a Ropeway Station with a Nookworks Baler beside it bales what it loads into a gondola - one
 * kind of item a bale, up to {@link #STACKS} stacks of it, each bale tied with one Iron Wire from the Baler's slot - and
 * a station with a Baler beside it opens the bales it is handed, as far as its received slots have room (the user,
 * 2026-11-10, DECISIONS "Baler packing: the spec", points 8-10); the Baler, the add-on's machine since 2026-11-14
 * (BalerBlockEntity), does both on power, short of which the cargo goes loose and a bale is handed on as it is. A
 * bale's wire is cut and gone when it is opened. A gondola carries nine, so up to 72 stacks a trip. A bale opened by
 * hand gives its contents to the inventory.
 */
public final class Bales {
    /** The stacks of its item a bale holds at most. */
    public static final int STACKS = 8;

    /**
     * The Nookworks Baler beside the Ropeway Station whose foot is at {@code foot}, as the add-on's machine (its block
     * entity made now if it has none yet: a Baler set down before the add-on gave it one): at any of the four sides of
     * the station's foot, of a part of it over that, or of a pier of the stack it stands on (BalerBlockEntity#stationBeside,
     * the same from the Baler's side), and {@code may} be used; where several stand there, the first working with power
     * and wire, else the first working, else the first (one stopped by redstone is as no Baler, and never stands in the
     * way of one that works: the self-review of 2026-11-14); null for none.
     */
    public static @Nullable BalerBlockEntity balerBeside(Level level, BlockPos foot, Predicate<BalerBlockEntity> may) {
        BalerBlockEntity best = null;
        int bestRank = 0;
        BlockPos low = RopewayPierBlock.footOfStack(level, foot);
        BlockPos top = foot.above(RopewayStationBlock.HEIGHT - 1);
        for (BlockPos at : BlockPos.betweenClosed(low, top)) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos by = at.relative(side);
                if (level.isLoaded(by) && level.getBlockState(by).is(ModRecycling.BALER_BLOCK.get())
                        && level.getBlockEntity(by) instanceof BalerBlockEntity baler && may.test(baler)) {
                    int rank = !baler.working() ? 1 : baler.wire() > 0 && baler.energyStored() > 0 ? 3 : 2;
                    if (rank == 3) {
                        return baler;
                    }
                    if (rank > bestRank) {
                        best = baler;
                        bestRank = rank;
                    }
                }
            }
        }
        return best;
    }

    /**
     * The Baler at one of the four sides of the station's foot at {@code foot}, where a station of 0.5.0 and before kept
     * Iron Wire in its cargo to tie bales (RopewayStationBlockEntity#moveTies); null for none.
     */
    public static @Nullable BalerBlockEntity balerAtFoot(Level level, BlockPos foot) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos by = foot.relative(side);
            if (level.getBlockState(by).is(ModRecycling.BALER_BLOCK.get()) && level.getBlockEntity(by) instanceof BalerBlockEntity baler) {
                return baler;
            }
        }
        return null;
    }

    /** Whether bales are made at all: the packing part on. */
    public static boolean on() {
        return TecParts.enabled(TecParts.PACKING);
    }

    /** Whether {@code stack} is what ties a bale: Iron Wire. */
    public static boolean tie(ItemStack stack) {
        return stack.is(TecItems.IRON_WIRE.get());
    }

    /**
     * Whether {@code stack} may go into a bale: anything that may go into a container item (a shulker box, a bundle) and is
     * not a bale already - so never a packed barrel, nor a shulker box, nor a bale in a bale.
     */
    public static boolean baleable(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof BaleItem) && stack.getItem().canFitInsideContainerItems(stack);
    }

    /** What {@code stack} holds if it is a Cargo Bale; null for anything else. */
    public static @Nullable BaleContents contents(ItemStack stack) {
        return stack.getItem() instanceof BaleItem ? stack.get(TecComponents.BALE.get()) : null;
    }

    /** A Cargo Bale of {@code count} of {@code item}'s kind. */
    public static ItemStack bale(ItemStack item, int count) {
        ItemStack bale = new ItemStack(TecItems.BALE.get());
        bale.set(TecComponents.BALE.get(), new BaleContents(item, count));
        return bale;
    }

    /** How many more {@code stack} takes if it is a bale; 0 for anything else. */
    public static int room(ItemStack stack) {
        BaleContents held = contents(stack);
        return held == null ? 0 : held.room();
    }

    /**
     * Puts what it can of {@code loose} into the bales in {@code into}: first topping up a bale of its kind there, then -
     * if {@code tie} gives up a wire - starting a new one in an empty slot. How many it put in; {@code loose} is left as it
     * was (the caller takes them off).
     */
    public static int intoBales(Container into, ItemStack loose, BooleanSupplier tie) {
        int left = loose.getCount();
        for (int slot = 0; slot < into.getContainerSize() && left > 0; slot++) {
            BaleContents held = contents(into.getItem(slot));
            if (held != null && held.holds(loose) && held.room() > 0) {
                int move = Math.min(left, held.room());
                into.setItem(slot, bale(held.item(), held.count() + move));
                left -= move;
            }
        }
        for (int slot = 0; slot < into.getContainerSize() && left > 0; slot++) {
            if (into.getItem(slot).isEmpty()) {
                if (!tie.getAsBoolean()) {
                    break;
                }
                int move = Math.min(left, new BaleContents(loose, 1).most());
                into.setItem(slot, bale(loose, move));
                left -= move;
            }
        }
        if (left != loose.getCount()) {
            into.setChanged();
        }
        return loose.getCount() - left;
    }

    /**
     * Opens {@code bale} into {@code into}'s slots {@code from} to {@code to} (exclusive), as far as they have room: what is
     * left of it, or empty once all of it is out (its wire cut and gone).
     */
    public static ItemStack openInto(Container into, int from, int to, ItemStack bale) {
        BaleContents held = contents(bale);
        if (held == null) {
            return bale;
        }
        int left = held.count();
        int max = Math.max(1, held.item().getMaxStackSize());
        for (int slot = from; slot < to && left > 0; slot++) {
            ItemStack there = into.getItem(slot);
            if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, held.item()) && there.getCount() < there.getMaxStackSize()) {
                int move = Math.min(left, there.getMaxStackSize() - there.getCount());
                there.grow(move);
                left -= move;
            }
        }
        for (int slot = from; slot < to && left > 0; slot++) {
            if (into.getItem(slot).isEmpty()) {
                int move = Math.min(left, max);
                into.setItem(slot, held.item().copyWithCount(move));
                left -= move;
            }
        }
        if (left != held.count()) {
            into.setChanged();
        }
        return left <= 0 ? ItemStack.EMPTY : bale(held.item(), left);
    }

    /**
     * Opens the bale in {@code player}'s {@code hand} into their inventory (server side): whether any of it came out. In
     * survival all of it does, what does not fit dropped at their feet, and the bale is gone. A creative player's
     * inventory deletes what it has no room for, and so would their walking over what was dropped (r1 T1-CMP-001: a full
     * inventory took 64 of 128 diamonds and the other 64 were gone): they take out what fits, the rest left in the bale
     * in their hand - none fitting, they are told so.
     */
    public static boolean openFor(Player player, InteractionHand hand) {
        ItemStack bale = player.getItemInHand(hand);
        BaleContents held = contents(bale);
        if (held == null) {
            return false;
        }
        int count = held.count();
        if (player.hasInfiniteMaterials()) {
            int room = room(player, held.item()); // the bale's own slot still taken
            int freed = hand == InteractionHand.MAIN_HAND ? player.getInventory().getMaxStackSize(held.item()) : 0;
            if (room + freed < count) {
                if (room <= 0) {
                    Packing.tell(player, Component.translatable("message.nooktech.packing.no_room"));
                    return false;
                }
                player.setItemInHand(hand, bale(held.item(), count - room));
                give(player, held.item(), room);
                return true;
            }
        }
        player.setItemInHand(hand, ItemStack.EMPTY);
        give(player, held.item(), count);
        return true;
    }

    /** {@code count} like {@code item} into {@code player}'s inventory, what does not fit dropped at their feet. */
    private static void give(Player player, ItemStack item, int count) {
        int max = Math.max(1, item.getMaxStackSize());
        for (int left = count; left > 0; left -= max) {
            ItemStack stack = item.copyWithCount(Math.min(left, max));
            player.getInventory().add(stack);
            if (!stack.isEmpty()) {
                player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY); // what did not go in
            }
        }
    }

    /**
     * How many like {@code item} {@code player}'s inventory takes in, as Inventory.add puts them: onto its stacks of the
     * same in the main inventory and the offhand, and into its free main slots.
     */
    static int room(Player player, ItemStack item) {
        Inventory inventory = player.getInventory();
        int max = inventory.getMaxStackSize(item);
        int room = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            room += roomIn(inventory.getItem(slot), item, max, true);
        }
        return room + roomIn(player.getOffhandItem(), item, max, false);
    }

    private static int roomIn(ItemStack there, ItemStack item, int max, boolean free) {
        if (there.isEmpty()) {
            return free ? max : 0;
        }
        return ItemStack.isSameItemSameComponents(there, item) ? Math.max(0, max - there.getCount()) : 0;
    }

    private Bales() {}
}

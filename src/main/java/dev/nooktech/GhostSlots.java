package dev.nooktech;

import java.util.function.Predicate;

import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A screen with ghost slots set from JEI's list (an item dragged onto one): the Stock Sensor's item, a Monitor's stock
 * lines, a Sorting Tunnel's list entries and the Precision Sorting Tunnel's picker sample. The item comes over in
 * {@link TecNetwork.Ghost}, set as a click with it in hand would set it - a copy of one, nothing taken from the player;
 * the client's menu applies it too as it sends it.
 */
public interface GhostSlots {
    /** Sets ghost slot {@code slot} (the menu's slot index) to a copy of one of {@code stack}; false if it is no ghost slot. */
    boolean setGhost(int slot, ItemStack stack);

    /** The most data a ghost keeps, as the game measures a tag: a book of enchantments or a named tool is some hundred bytes. */
    int HEAVIEST = 8_192;

    /**
     * What a ghost slot keeps of {@code shown}: one of it, with all its data - or of one heavy with data (a shulker box of
     * written books, or what a changed client makes up) its kind alone. A Monitor's and a Sorting Tunnel's ghosts go to
     * every client with their chunk, and a client refuses a block entity of over 2 MiB and is cut off; every ghost stays in
     * the server's memory and the save besides (the review of 2026-12-14).
     */
    static ItemStack of(ItemStack shown, HolderGetter.Provider registries) {
        if (shown.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack one = shown.copyWithCount(1);
        if (one.isComponentsPatchEmpty()) {
            return one;
        }
        Tag saved = ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), one).result().orElse(null);
        return saved != null && saved.sizeInBytes() <= HEAVIEST ? one : new ItemStack(shown.getItem());
    }

    /**
     * Whether the wheel turned over a screen of {@code menu} stops there: its pointer over a slot that holds what no
     * hand takes out of it - a ghost, a Monitor's screen copy. {@code under} says which slot the pointer is over, asked
     * of the shown ones in their order, as a container screen finds it. A screen that leaves the wheel unanswered hands
     * it to other mods, and Mouse Tweaks (2.31, in the series' pack) answers a notch down with a plain click on that
     * slot, to send what it holds to the other inventory: over a Sorting Tunnel's entry, an Auto Crafter's pattern, a
     * Quarry's filter or a Transporter's row it cleared the ghost, as an empty hand's click does, and over a Monitor's
     * screen copy it took the photo off (Nookworks' whole review of 2026-12-24, passed on; read in that jar and seen
     * in a game). Nothing of ours turns with the wheel over such a slot, and one that is empty is left to whoever
     * asks: nothing is clicked for it.
     */
    static boolean keepsWheel(AbstractContainerMenu menu, Player player, Predicate<Slot> under) {
        for (Slot slot : menu.slots) {
            if (slot.isActive() && under.test(slot)) {
                return slot.hasItem() && !slot.mayPickup(player);
            }
        }
        return false;
    }
}

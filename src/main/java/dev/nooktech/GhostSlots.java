package dev.nooktech;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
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
    static ItemStack of(ItemStack shown, HolderLookup.Provider registries) {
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
}

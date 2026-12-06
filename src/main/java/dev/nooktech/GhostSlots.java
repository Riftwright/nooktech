package dev.nooktech;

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
}

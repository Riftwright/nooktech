package dev.nooktech.storage;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that reads the storage network without being a part of it - it counts what the containers hold and passes
 * nothing on: the Stock Sensor (on the cable behind it) and the Monitor Controller (on a cable on any side). A Storage
 * Cable beside one plugs into it, as into a terminal, on a side it reads from; a network is not walked on through it.
 */
public interface StorageReader {
    /** Whether the block {@code state} reads the network through a cable or terminal on its {@code side}. */
    boolean readsFrom(BlockState state, Direction side);

    /**
     * Whether the block {@code state} draws its own socket for a Storage Cable beside it, the cable running on into it as
     * into another cable (its side {@code cable}, no flange at the face): the Monitor Controller, whose box stands back
     * against the wall, off the cable's line. Otherwise the cable plugs into it with its flange, as into a terminal.
     */
    default boolean socketed(BlockState state) {
        return false;
    }
}

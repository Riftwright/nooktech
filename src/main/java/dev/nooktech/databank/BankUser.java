package dev.nooktech.databank;

/**
 * A machine that uses a Data Bank's collections from beside it (the Powered Smithing Table, the Powered Loom, the Tape
 * Deck): it counts as one of the bank's uses - each takes the bank's standing power once more - and, with no Spawner
 * Link Receiver and no Enchanter beside the bank to draw on, the bank draws on it.
 */
public interface BankUser {
    /** Takes {@code cost} FE of this machine's store for the bank's standing power; false, taking none, if it has not that much (nor is full). */
    boolean drawForBank(long cost);
}

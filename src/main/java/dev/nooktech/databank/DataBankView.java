package dev.nooktech.databank;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.resources.Identifier;

/**
 * What the client was last sent of the bank its open Spawner Controller screen works ({@link DataBankNetwork.Book}): the
 * page draws from it. Plain data, so the payload's handler loads no client class on a server.
 */
public final class DataBankView {
    private static volatile DataBankNetwork.@Nullable Book latest;

    private DataBankView() {}

    static void heard(DataBankNetwork.Book book) {
        latest = book;
    }

    /** The book sent for the screen {@code containerId}, or null while none has come for it. */
    public static DataBankNetwork.@Nullable Book of(int containerId) {
        DataBankNetwork.Book book = latest;
        return book != null && book.containerId() == containerId ? book : null;
    }

    /** The mob mapped to strength {@code strength} in {@code book}, or null. */
    public static @Nullable Identifier mapped(DataBankNetwork.Book book, int strength) {
        if (strength < 0 || strength >= book.map().size() || book.map().get(strength).isEmpty()) {
            return null;
        }
        return Identifier.tryParse(book.map().get(strength));
    }

    /** The book's mobs as a set. */
    public static Set<Identifier> known(DataBankNetwork.Book book) {
        return Set.copyOf(book.book());
    }
}

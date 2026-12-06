package dev.nooktech;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings of the player's own ({@code nooktech-client.toml}, not synced): how the add-on's screens speak to them. */
public final class TecClientConfig {
    public static final ModConfigSpec SPEC;
    /** Whether the Storage Terminal shows its how-to lines and longer descriptions (its ? button switches it). */
    public static final ModConfigSpec.BooleanValue STORAGE_HINTS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        STORAGE_HINTS = builder.comment("Show the Storage Terminal's how-to lines and longer descriptions on hover (after the pointer rests a",
                "moment). The ? button beside its redstone button switches it too.")
                .translation("nooktech.configuration.storageHints").define("storageHints", true);
        SPEC = builder.build();
    }

    public static boolean storageHints() {
        try {
            return STORAGE_HINTS.getAsBoolean();
        } catch (IllegalStateException notLoaded) {
            return STORAGE_HINTS.getDefault();
        }
    }

    /** Switches the Storage Terminal's hints, kept in the file at once. */
    public static void setStorageHints(boolean shown) {
        try {
            STORAGE_HINTS.set(shown);
            STORAGE_HINTS.save();
        } catch (IllegalStateException notLoaded) {
            // no file yet (a test): nothing to keep it in
        }
    }

    private TecClientConfig() {}
}

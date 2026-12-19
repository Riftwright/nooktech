package dev.nooktech;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Settings of the server's ({@code nooktech-server.toml}, synced to its players as Nookworks' own server settings are), read
 * as they are now, so an operator may change them while it runs: what the Chunk Loader may keep and what keeping costs,
 * and how long a Conveyor Belt run may be.
 */
public final class TecServerConfig {
    public static final ModConfigSpec SPEC;
    /**
     * The chunks one player's Chunk Loaders keep loaded at most, all of them together, in every dimension: by default 121,
     * one velarium-geared loader's whole 11 x 11, so every gear's reach can be filled out of the box (25, a gold one's,
     * left the diamond, netherite and velarium gears buying chunks the rules never let a player keep). A server lowers it.
     */
    public static final ModConfigSpec.IntValue CHUNKS_PER_PLAYER;
    /** Whether a Chunk Loader keeps its chunks only while its owner is on the server. */
    public static final ModConfigSpec.BooleanValue OWNER_ONLINE;
    /** The power a kept chunk costs, a tick, before Nookworks' energy use setting. */
    public static final ModConfigSpec.IntValue ENERGY_PER_CHUNK;
    /**
     * The belts one Conveyor Belt run holds at most, its Motors turning it whole (the user, 2026-11-08: 「設定でもう少し長くても
     * 動くようにできないかな。あれで長距離輸送とか、ロマンがあっていいと思うんだ」): 1,024 by default, the most it may be
     * (the user, 2026-12-17: 「初期値1024でいいよ。64とか意味わかんない」; 64 until then). Its key was {@code longestRun} while
     * 64 was the default: it is {@code beltsPerRun} since, so every server's file, which had 64 written in it, takes the new
     * default - NeoForge drops a key its spec no longer has and writes the new one's default - and a server that had set its
     * own sets it again. What grows with it is linear in the run's belts and bounded by this: the coupled set's reckoning walks every belt of a
     * driven run once a tick (its sides looked at for drives, its speed handed to each), and the run is walked again
     * from its driven belt whenever a belt is set down, taken away or turned anywhere in the dimension, or every second
     * or two; a Long Hopper outlet or a machine dropping onto it follows its way to where it piles. Read through loaded
     * chunks only, as before: a run past the loaded world's edge ends there. At 1,024 - sixteen times the default - a run's
     * reckoning is a few thousand block lookups a tick, about what its own belts' ticking costs; more than that is left
     * to a run of several, each with its Motor.
     */
    public static final ModConfigSpec.IntValue LONGEST_RUN;
    /** The most a server may set {@link #LONGEST_RUN} to (see there why). */
    public static final int LONGEST_RUN_MOST = 1024;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("The Chunk Loader: what one keeps loaded - chunks chosen on its map, as far round it as its speed gear reaches",
                "(up to 11 x 11) - and what that costs.")
                .translation("nooktech.configuration.chunkLoaders").push("chunkLoader");
        CHUNKS_PER_PLAYER = builder.comment("The chunks one player's Chunk Loaders keep loaded at most, all of them together, in every",
                "dimension. Past it, a loader keeps the chunks nearest it and says it is over the limit. 121 by default: one",
                "velarium-geared loader's whole 11 x 11.")
                .translation("nooktech.configuration.chunksPerPlayer").defineInRange("chunksPerPlayer", 121, 0, 1024);
        OWNER_ONLINE = builder.comment("Keep a Chunk Loader's chunks only while its owner is on the server; they are loaded again",
                "when the owner comes back.")
                .translation("nooktech.configuration.ownerOnline").define("onlyWhileOwnerOnline", false);
        ENERGY_PER_CHUNK = builder.comment("The power each kept chunk costs, in FE a tick (Nookworks' energy use setting applies too).")
                .translation("nooktech.configuration.energyPerChunk").defineInRange("energyPerChunk", 5, 0, 1000);
        builder.pop();
        builder.comment("The Conveyor Belt: how long one run may be.").translation("nooktech.configuration.conveyorBelts").push("conveyorBelt");
        LONGEST_RUN = builder.comment("The belts one run holds at most - its belts round corners and every belt carrying into it - for",
                "its Motors to turn it; a longer one stands and says it is too long. 1024 by default, the most it may be. A longer",
                "run asks a little more of the server each tick, in step with its length, and runs only through loaded chunks (a",
                "Chunk Loader keeps a long line's chunks loaded).")
                .translation("nooktech.configuration.longestRun").defineInRange("beltsPerRun", LONGEST_RUN_MOST, 1, LONGEST_RUN_MOST);
        builder.pop();
        SPEC = builder.build();
    }

    /** The chunks one player may keep loaded; the default before the server's file is read. */
    public static int chunksPerPlayer() {
        return read(CHUNKS_PER_PLAYER);
    }

    public static boolean ownerOnline() {
        try {
            return OWNER_ONLINE.getAsBoolean();
        } catch (IllegalStateException notLoaded) {
            return OWNER_ONLINE.getDefault();
        }
    }

    public static int energyPerChunk() {
        return read(ENERGY_PER_CHUNK);
    }

    /** The belts one Conveyor Belt run holds at most; the default before the server's file is read. */
    public static int longestRun() {
        return read(LONGEST_RUN);
    }

    private static int read(ModConfigSpec.IntValue value) {
        try {
            return value.getAsInt();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    private TecServerConfig() {}
}

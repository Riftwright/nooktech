package dev.nooktech.chunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Chunk Loaders' side of the server: their NeoForge ticket controller, the loaders loaded now (to count a player's
 * chunks against the server's limit), and the loaders put to sleep while their owners are away.
 * <p>
 * Tickets are NeoForge's forced chunks, owned by the loader's position and saved with the level, so a world opens with
 * its loaders' chunks loaded as they were. They are checked as it opens: the controller's callback, called before the
 * level ticks, notes each owner's tickets, and the level's first tick hands them to the loader standing there, which
 * keeps or lets go of each as it now wants - or lets them all go where no loader stands any more (broken while the add-on
 * was out, or by a world editor). A loader that keeps anything keeps its own chunk too, so a loader holding tickets is
 * always loaded and ticking, and can always let go of them: unpowered, stopped by redstone, broken, or its owner away.
 * <p>
 * Server thread only.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class ChunkLoaders {
    public static final TicketController TICKETS = new TicketController(NookTech.id("chunk_loader"), ChunkLoaders::validate);
    /** The loaders loaded now, in every level. */
    private static final Set<ChunkLoaderBlockEntity> LOADED = Collections.newSetFromMap(new IdentityHashMap<>());
    /** By level, the tickets the save held as it opened, by the position that owns them: for its first tick to look at. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, LongSet>> TO_CHECK = new HashMap<>();

    @SubscribeEvent
    static void onRegisterTickets(RegisterTicketControllersEvent event) {
        event.register(TICKETS);
    }

    /**
     * The tickets a level's save held, as it opens: noted, to be looked at on its first tick, when its chunks can be read
     * (here the level is still being made).
     */
    private static void validate(ServerLevel level, TicketHelper helper) {
        Map<BlockPos, LongSet> found = new HashMap<>();
        helper.getBlockTickets().forEach((pos, tickets) -> {
            LongSet chunks = new LongOpenHashSet(tickets.normal());
            chunks.addAll(tickets.naturalSpawning());
            found.put(pos.immutable(), chunks);
        });
        if (!found.isEmpty()) {
            TO_CHECK.put(level.dimension(), found);
        }
    }

    /** A level's first tick: its saved tickets handed to their loaders, or let go of where none stands. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Pre event) {
        if (TO_CHECK.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Map<BlockPos, LongSet> saved = TO_CHECK.remove(level.dimension());
        if (saved != null) {
            saved.forEach((pos, chunks) -> check(level, pos, chunks));
        }
    }

    /** What a level's save held at {@code pos}: the loader's there to keep or let go of, or let go of with none there. */
    public static void check(ServerLevel level, BlockPos pos, LongSet chunks) {
        if (level.getBlockEntity(pos) instanceof ChunkLoaderBlockEntity loader) {
            loader.adopt(chunks);
            return;
        }
        for (long chunk : chunks) {
            TICKETS.forceChunk(level, pos, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
        }
        NookTech.LOGGER.info("Let go of {} chunk(s) kept for a Chunk Loader no longer at {} in {}", chunks.size(), pos, level.dimension().identifier());
    }

    static void loaded(ChunkLoaderBlockEntity loader) {
        LOADED.add(loader);
    }

    /** The loaders loaded now, a copy (the server's command lists those keeping chunks). */
    public static java.util.List<ChunkLoaderBlockEntity> loaded() {
        return java.util.List.copyOf(LOADED);
    }

    static void unloaded(ChunkLoaderBlockEntity loader) {
        LOADED.remove(loader);
    }

    /**
     * The chunks {@code owner}'s loaders other than {@code except} keep now, by level, each chunk once however many of them
     * keep it: a loader keeping any is loaded, so all are counted. A chunk two loaders share is one chunk of the owner's
     * allowance (it was counted once for each, so two loaders in one chunk used up an allowance of one between them).
     */
    static Map<ResourceKey<Level>, LongSet> heldByOthers(UUID owner, ChunkLoaderBlockEntity except) {
        Map<ResourceKey<Level>, LongSet> held = new HashMap<>();
        for (ChunkLoaderBlockEntity loader : LOADED) {
            if (loader != except && !loader.isRemoved() && loader.getLevel() != null && owner.equals(loader.owner())) {
                held.computeIfAbsent(loader.getLevel().dimension(), key -> new LongOpenHashSet()).addAll(loader.keptChunks());
            }
        }
        return held;
    }

    /** {@code loader}, at {@code pos}, has let its chunks go while its owner is away: woken when they come back. */
    public static void sleep(ServerLevel level, BlockPos pos, UUID owner) {
        Sleepers sleepers = Sleepers.of(level.getServer());
        if (sleepers.all.add(new Sleeper(owner, GlobalPos.of(level.dimension(), pos.immutable())))) {
            sleepers.setDirty();
        }
    }

    /** The loader at {@code pos} is awake again, or gone. */
    static void unsleep(ServerLevel level, BlockPos pos) {
        Sleepers sleepers = Sleepers.of(level.getServer());
        GlobalPos at = GlobalPos.of(level.dimension(), pos);
        if (sleepers.all.removeIf(sleeper -> sleeper.pos().equals(at))) {
            sleepers.setDirty();
        }
    }

    @SubscribeEvent
    static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) {
            wake(level.getServer(), event.getEntity().getUUID());
        }
    }

    /**
     * {@code owner} has come back: each loader of theirs put to sleep while they were away is loaded again by a ticket on
     * its own chunk, and on its first tick takes up what it keeps (or lets the ticket go, if it now keeps nothing). One
     * whose chunk ticks already (a player stood by it) needs none: it ticks, and sees its owner back. One loaded but not
     * ticking - a chunk a player only sees, past the simulation distance, or the edge of another loader's square - needs
     * it all the same: it was let off the sleepers with no ticket and never woke (r21 review, X07-1); it is told it was
     * woken, so its next tick lets that ticket go even if it ticked before. How many were woken.
     */
    public static int wake(MinecraftServer server, UUID owner) {
        Sleepers sleepers = Sleepers.of(server);
        List<Sleeper> woken = new ArrayList<>();
        for (Sleeper sleeper : sleepers.all) {
            if (sleeper.owner().equals(owner)) {
                woken.add(sleeper);
            }
        }
        for (Sleeper sleeper : woken) {
            sleepers.all.remove(sleeper);
            ServerLevel level = server.getLevel(sleeper.pos().dimension());
            BlockPos pos = sleeper.pos().pos();
            if (level == null) {
                continue;
            }
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ChunkLoaderBlockEntity loader) {
                loader.woken();
            }
            if (!level.shouldTickBlocksAt(pos)) {
                TICKETS.forceChunk(level, pos, pos.getX() >> 4, pos.getZ() >> 4, true, false);
            }
        }
        if (!woken.isEmpty()) {
            sleepers.setDirty();
        }
        return woken.size();
    }

    /**
     * Every loader asleep wakes and decides again by the server's settings as they are now; one that should still sleep
     * goes back to sleep after a tick. Asleep, a loader ticked no more and never read them again: an operator turning
     * onlyWhileOwnerOnline off, or raising chunksPerPlayer, saw no change, even across a restart (r21 round 3, T8-2). How
     * many were woken.
     */
    public static int wakeAll(MinecraftServer server) {
        Set<UUID> owners = new HashSet<>();
        for (Sleeper sleeper : Sleepers.of(server).all) {
            owners.add(sleeper.owner());
        }
        int woken = 0;
        for (UUID owner : owners) {
            woken += wake(server, owner);
        }
        return woken;
    }

    /** The server's settings read again (an operator's change): the sleepers decide again, on the server's thread. */
    @SubscribeEvent
    static void onConfigReloading(ModConfigEvent.Reloading event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (event.getConfig().getSpec() == dev.nooktech.TecServerConfig.SPEC && server != null) {
            server.execute(() -> wakeAll(server));
        }
    }

    /** A server started keeping chunks whatever its owners are doing: its sleepers wake, the setting changed while it was stopped. */
    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        if (!dev.nooktech.TecServerConfig.ownerOnline()) {
            wakeAll(event.getServer());
        }
    }

    /** Whether the loader at {@code pos} is asleep, waiting for its owner. */
    public static boolean asleep(ServerLevel level, BlockPos pos) {
        GlobalPos at = GlobalPos.of(level.dimension(), pos);
        return Sleepers.of(level.getServer()).all.stream().anyMatch(sleeper -> sleeper.pos().equals(at));
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LOADED.clear();
        TO_CHECK.clear();
    }

    /** A loader asleep while its owner is away: whose, and where. */
    record Sleeper(UUID owner, GlobalPos pos) {
        static final Codec<Sleeper> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Sleeper::owner),
                GlobalPos.CODEC.fieldOf("pos").forGetter(Sleeper::pos)).apply(i, Sleeper::new));
    }

    /** The loaders asleep, kept with the world: their chunks unloaded, they cannot remember themselves. */
    static final class Sleepers extends SavedData {
        static final Codec<Sleepers> CODEC = Sleeper.CODEC.listOf().xmap(Sleepers::new, sleepers -> List.copyOf(sleepers.all));
        static final SavedDataType<Sleepers> TYPE = new SavedDataType<>(NookTech.id("chunk_loader_sleepers"), Sleepers::new, CODEC);
        final Set<Sleeper> all = new HashSet<>();

        Sleepers() {}

        Sleepers(List<Sleeper> saved) {
            this.all.addAll(saved);
        }

        static Sleepers of(MinecraftServer server) {
            return server.getDataStorage().computeIfAbsent(TYPE);
        }
    }

    private ChunkLoaders() {}
}

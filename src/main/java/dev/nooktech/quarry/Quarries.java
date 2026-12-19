package dev.nooktech.quarry;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.nooktech.NookTech;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Quarries' chunk tickets: NeoForge forced chunks owned by the quarry's position and saved with the level, so a world
 * opens with a working quarry's chunks loaded as they were - its own among them, so it ticks and goes on. As the Chunk
 * Loaders' (ChunkLoaders), the save's tickets are noted as the level is made and handed on its first tick to the quarry
 * standing there, or let go of where none stands any more. Server thread only.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class Quarries {
    public static final TicketController TICKETS = new TicketController(NookTech.id("quarry"), Quarries::validate);
    public static final DeferredRegister<TicketType> TICKET_TYPES = DeferredRegister.create(Registries.TICKET_TYPE, NookTech.MODID);
    /**
     * A chunk a Large Quarry will dig soon, loaded (made, if new) off the server thread before it is forced: loading only,
     * not ticking, not saved, gone a moment and a half after it is in unless asked for again (LargeQuarryBlockEntity#reconcile).
     */
    public static final DeferredHolder<TicketType, TicketType> AHEAD = TICKET_TYPES.register("large_quarry_ahead",
            () -> new TicketType(30L, TicketType.FLAG_LOADING));
    private static final Map<ResourceKey<Level>, Map<BlockPos, LongSet>> TO_CHECK = new HashMap<>();
    /** The quarries loaded now, in every level: one keeping chunks keeps its own, so all those keeping any are here. */
    private static final Set<QuarryBlockEntity> LOADED = Collections.newSetFromMap(new IdentityHashMap<>());
    /** The Large Quarries loaded now: they keep their chunks with the same tickets, owned by their positions. */
    private static final Set<LargeQuarryBlockEntity> LARGE = Collections.newSetFromMap(new IdentityHashMap<>());

    static void loaded(QuarryBlockEntity quarry) {
        LOADED.add(quarry);
    }

    static void unloaded(QuarryBlockEntity quarry) {
        LOADED.remove(quarry);
    }

    static void loaded(LargeQuarryBlockEntity quarry) {
        LARGE.add(quarry);
    }

    static void unloaded(LargeQuarryBlockEntity quarry) {
        LARGE.remove(quarry);
    }

    /** The quarries loaded now, a copy (the server's command lists those keeping chunks). */
    public static List<QuarryBlockEntity> loaded() {
        return List.copyOf(LOADED);
    }

    /** The Large Quarries loaded now, a copy. */
    public static List<LargeQuarryBlockEntity> largeLoaded() {
        return List.copyOf(LARGE);
    }

    /**
     * Whether what stands at {@code pos} is set against the quarry at {@code quarry} to serve it, in the next chunk when it
     * stands at its own chunk's edge: a block entity (its chest, its battery), or a block that carries power and has none,
     * as Nookworks' Energy Cable (2026-12-16: it dug the cable it ran on). Neither Quarry digs those.
     */
    static boolean serves(Level level, BlockPos quarry, BlockPos pos) {
        if (pos.distManhattan(quarry) != 1) {
            return false;
        }
        if (level.getBlockEntity(pos) != null) {
            return true;
        }
        Direction toQuarry = Direction.getApproximateNearest(quarry.getX() - pos.getX(), quarry.getY() - pos.getY(), quarry.getZ() - pos.getZ());
        return level.getCapability(Capabilities.Energy.BLOCK, pos, toQuarry) != null;
    }

    @SubscribeEvent
    static void onRegisterTickets(RegisterTicketControllersEvent event) {
        event.register(TICKETS);
    }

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

    /** What a level's save held at {@code pos}: the quarry's there to keep or let go of, or let go of with none there. */
    public static void check(ServerLevel level, BlockPos pos, LongSet chunks) {
        if (level.getBlockEntity(pos) instanceof QuarryBlockEntity quarry) {
            quarry.adopt(chunks);
            return;
        }
        if (level.getBlockEntity(pos) instanceof LargeQuarryBlockEntity quarry) {
            quarry.adopt(chunks);
            return;
        }
        for (long chunk : chunks) {
            TICKETS.forceChunk(level, pos, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
        }
        NookTech.LOGGER.info("Let go of {} chunk(s) kept for a Quarry no longer at {} in {}", chunks.size(), pos, level.dimension().identifier());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TO_CHECK.clear();
        LOADED.clear();
        LARGE.clear();
    }

    private Quarries() {}
}

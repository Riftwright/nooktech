package dev.nooktech.ropeway;

import java.util.HashMap;
import java.util.Map;

import dev.nooktech.NookTech;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The ropeways' chunk tickets: while a gondola runs between stations, every chunk along its line is kept loaded, so it
 * goes on with nobody near and never runs into a chunk that is not there - NeoForge forced chunks owned by the line (its
 * station nearer the world's corner: both its stations name the same), saved with the level as the Quarry's are.
 * <p>
 * A line's tickets are held while any of its gondolas keeps asking for them ({@link #keep}, every tick it runs, waits on
 * the way, turns round at a station, waits at the station away from its home or hands its cargo in), and let go
 * {@link #GRACE} ticks after the last asked - a gondola docked at home, waiting for a far wheel another holds, stopped by
 * a broken line, unable to go on for Gondola#STUCK ticks, taken away or gone with its rider out of the game asks no more. A world opens with them as they were
 * saved: the gondolas in those chunks come back, and ask again; tickets no gondola asks for within {@link #OPENING_GRACE}
 * ticks of the level's first are let go. Server thread only.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class Ropeways {
    public static final TicketController TICKETS = new TicketController(NookTech.id("ropeway"), Ropeways::validate);
    /** How long a line's tickets outlast its gondolas' last asking, in ticks. */
    public static final int GRACE = 40;
    /** How long a level's saved tickets wait, from its first tick, for a gondola to ask for them again (its chunks loading). */
    public static final int OPENING_GRACE = 200;
    private static final Map<ResourceKey<Level>, Map<BlockPos, Hold>> HOLDS = new HashMap<>();
    private static final Map<ResourceKey<Level>, Map<BlockPos, LongSet>> TO_CHECK = new HashMap<>();

    /** A line's tickets: its chunks, and the last tick a gondola asked for them. */
    private static final class Hold {
        final LongSet chunks = new LongOpenHashSet();
        long asked;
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

    /** The line's owner: its station nearer the world's corner, the same whichever end asks. */
    public static BlockPos owner(BlockPos a, BlockPos b) {
        return a.asLong() <= b.asLong() ? a : b;
    }

    /** A gondola running on the line owned by {@code owner} wants {@code chunks} kept loaded, now. */
    public static void keep(ServerLevel level, BlockPos owner, LongSet chunks) {
        Hold hold = HOLDS.computeIfAbsent(level.dimension(), key -> new HashMap<>()).computeIfAbsent(owner.immutable(), key -> new Hold());
        hold.asked = Math.max(hold.asked, level.getGameTime());
        if (!hold.chunks.equals(chunks)) {
            for (long chunk : hold.chunks) {
                if (!chunks.contains(chunk)) {
                    TICKETS.forceChunk(level, owner, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
                }
            }
            for (long chunk : chunks) {
                if (!hold.chunks.contains(chunk)) {
                    TICKETS.forceChunk(level, owner, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), true, false);
                }
            }
            hold.chunks.clear();
            hold.chunks.addAll(chunks);
        }
    }

    /** Whether a line holds a ticket on {@code chunk} now. */
    public static boolean keeps(ServerLevel level, ChunkPos chunk) {
        Map<BlockPos, Hold> holds = HOLDS.get(level.dimension());
        return holds != null && holds.values().stream().anyMatch(hold -> hold.chunks.contains(chunk.pack()));
    }

    /** The lines keeping chunks loaded now in {@code level}: each by its owning station, with how many chunks. */
    public static Map<BlockPos, Integer> lines(ServerLevel level) {
        Map<BlockPos, Integer> lines = new java.util.LinkedHashMap<>();
        HOLDS.getOrDefault(level.dimension(), Map.of()).forEach((owner, hold) -> {
            if (!hold.chunks.isEmpty()) {
                lines.put(owner, hold.chunks.size());
            }
        });
        return lines;
    }

    /** How many chunks the line owned by {@code owner} keeps loaded now. */
    public static int kept(ServerLevel level, BlockPos owner) {
        Map<BlockPos, Hold> holds = HOLDS.get(level.dimension());
        Hold hold = holds == null ? null : holds.get(owner);
        return hold == null ? 0 : hold.chunks.size();
    }

    /** Each tick: a level's saved tickets taken up on its first; tickets no gondola has asked for in a while let go. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        Map<BlockPos, LongSet> saved = TO_CHECK.remove(level.dimension());
        if (saved != null) {
            Map<BlockPos, Hold> holds = HOLDS.computeIfAbsent(level.dimension(), key -> new HashMap<>());
            saved.forEach((owner, chunks) -> {
                Hold hold = holds.computeIfAbsent(owner, key -> new Hold());
                hold.chunks.addAll(chunks);
                hold.asked = Math.max(hold.asked, now + OPENING_GRACE - GRACE);
            });
        }
        Map<BlockPos, Hold> holds = HOLDS.get(level.dimension());
        if (holds == null || holds.isEmpty()) {
            return;
        }
        holds.entrySet().removeIf(entry -> {
            Hold hold = entry.getValue();
            if (now - hold.asked <= GRACE) {
                return false;
            }
            for (long chunk : hold.chunks) {
                TICKETS.forceChunk(level, entry.getKey(), ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
            }
            return true;
        });
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        HOLDS.clear();
        TO_CHECK.clear();
    }

    private Ropeways() {}
}

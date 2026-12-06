package dev.nooktech.advancement;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;

import dev.nooktech.NookTech;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The quest book's "works that never stop": a player's Centrifuge building Velarium Dust, Data Bank at work (spawners
 * switched to a mob of it, or a template, a pattern, a disc or an enchantment of it lent to a machine) and Quarry digging,
 * all within one day of the game ({@link #DAY} ticks of the world's time, whatever its clock shows) - each counted to the
 * machine's owner, kept in the world's {@code nooktech_works} so a restart does not forget the day's work.
 */
public final class TecWorks {
    /** The machines whose work it asks for. */
    public enum Kind {
        CENTRIFUGE, DATA_BANK, QUARRY
    }

    /** A day of the game, in ticks: the three at work within it. */
    public static final long DAY = 24000L;

    /** A machine of {@code owner}'s of {@code kind} did its work now: with the other two within the day, the quest's. */
    public static void worked(Level level, @Nullable UUID owner, Kind kind) {
        if (owner == null || !(level instanceof ServerLevel server)) {
            return;
        }
        long now = server.getGameTime();
        Log log = Log.of(server.getServer());
        Map<Kind, Long> last = log.at.computeIfAbsent(owner, o -> new EnumMap<>(Kind.class));
        Long before = last.put(kind, now);
        if (before == null || before != now) {
            log.setDirty();
        }
        for (Kind each : Kind.values()) {
            Long at = last.get(each);
            if (at == null || now - at > DAY) {
                return;
            }
        }
        TecTriggers.didOwner(server, owner, TecTriggers.WORKS_RUNNING);
    }

    /** When each player's machines of each kind last worked (game time). */
    static final class Log extends SavedData {
        static final Codec<Map<UUID, Map<Kind, Long>>> MAP_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC,
                Codec.unboundedMap(Codec.STRING, Codec.LONG).xmap(Log::known, Log::named));

        /**
         * The kinds read by name, one this version does not know passed over (the review of 2026-12-05: a world played
         * last with a later version, its kinds more, threw on loading).
         */
        private static Map<Kind, Long> known(Map<String, Long> named) {
            Map<Kind, Long> kinds = new EnumMap<>(Kind.class);
            for (Kind kind : Kind.values()) {
                Long at = named.get(kind.name());
                if (at != null) {
                    kinds.put(kind, at);
                }
            }
            return kinds;
        }

        private static Map<String, Long> named(Map<Kind, Long> kinds) {
            Map<String, Long> named = new HashMap<>();
            kinds.forEach((kind, at) -> named.put(kind.name(), at));
            return named;
        }
        static final Codec<Log> CODEC = MAP_CODEC.xmap(Log::new, log -> log.at);
        static final SavedDataType<Log> TYPE = new SavedDataType<>(NookTech.id("works"), Log::new, CODEC);
        final Map<UUID, Map<Kind, Long>> at = new HashMap<>();

        Log() {}

        Log(Map<UUID, Map<Kind, Long>> saved) {
            saved.forEach((owner, kinds) -> {
                Map<Kind, Long> copy = new EnumMap<>(Kind.class);
                copy.putAll(kinds);
                this.at.put(owner, copy);
            });
        }

        static Log of(MinecraftServer server) {
            return server.getDataStorage().computeIfAbsent(TYPE);
        }
    }

    private TecWorks() {}
}

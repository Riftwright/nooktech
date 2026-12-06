package dev.nooktech.databank;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;

import dev.nooktech.NookTech;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * The bosses (and the mobs not to be taken out) each player has killed, and when, kept with the world: the Mob Data
 * Banks a player owns take them in from here ({@link MobDataBankBlockEntity}), each those killed since it last looked
 * - so a kill reaches every bank its killer owns, those far off and unloaded too, as soon as each is loaded and has power.
 * Every player who fought it counts, not only the one who struck last (the user, 2026-11-06, D12-9: a boss fought
 * together went into one player's banks): each player who hurt it is kept on the mob ({@link #FOUGHT}, saved with it,
 * so a fight across a save still counts), and its death credits them all. Only a player's own blows count (their arrow
 * too), never a machine's fake player.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class DataBankKills {
    /** On a mob that joins the book by being killed: the players who have hurt it, each a key (their id) set true. */
    private static final String FOUGHT = "nooktech_fought";

    private DataBankKills() {}

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        LivingEntity mob = event.getEntity();
        if (!mob.level().isClientSide() && MobBook.killOnly(mob.getType()) && event.getSource().getEntity() instanceof ServerPlayer player
                && !(player instanceof FakePlayer)) {
            CompoundTag fought = mob.getPersistentData().getCompoundOrEmpty(FOUGHT);
            fought.putBoolean(player.getUUID().toString(), true);
            mob.getPersistentData().put(FOUGHT, fought);
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !MobBook.killOnly(event.getEntity().getType())) {
            return;
        }
        Set<UUID> fighters = new LinkedHashSet<>();
        if (event.getSource().getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            fighters.add(player.getUUID());
        }
        for (String key : event.getEntity().getPersistentData().getCompoundOrEmpty(FOUGHT).keySet()) {
            try {
                fighters.add(UUID.fromString(key));
            } catch (IllegalArgumentException notAnId) {
                // not one of ours
            }
        }
        fighters.forEach(fighter -> killed(level, event.getEntity().getType(), fighter));
    }

    /** {@code killer} killed a mob of {@code type}: kept if it is one that joins the book by being killed. Public for tests. */
    public static void killed(ServerLevel level, EntityType<?> type, UUID killer) {
        if (MobBook.killOnly(type)) {
            Log.of(level.getServer()).add(killer, BuiltInRegistries.ENTITY_TYPE.getKey(type), level.getGameTime());
        }
    }

    /** The kills of {@code owner} at game time {@code from} or later, by mob, each at its last kill. */
    public static Map<Identifier, Long> since(MinecraftServer server, UUID owner, long from) {
        Map<Identifier, Long> kills = Log.of(server).kills.get(owner);
        if (kills == null) {
            return Map.of();
        }
        Map<Identifier, Long> later = new LinkedHashMap<>();
        kills.forEach((mob, at) -> {
            if (at >= from) {
                later.put(mob, at);
            }
        });
        return later;
    }

    /** The game time of {@code owner}'s last kill that counts, or {@link Long#MIN_VALUE} for none. */
    public static long latest(MinecraftServer server, UUID owner) {
        Map<Identifier, Long> kills = Log.of(server).kills.get(owner);
        return kills == null ? Long.MIN_VALUE : kills.values().stream().mapToLong(Long::longValue).max().orElse(Long.MIN_VALUE);
    }

    /** Each player's kills that count: mob to the game time of its last kill. */
    static final class Log extends SavedData {
        static final Codec<Map<UUID, Map<Identifier, Long>>> MAP_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC,
                Codec.unboundedMap(Identifier.CODEC, Codec.LONG));
        static final Codec<Log> CODEC = MAP_CODEC.xmap(Log::new, log -> log.kills);
        static final SavedDataType<Log> TYPE = new SavedDataType<>(NookTech.id("mob_data_bank_kills"), Log::new, CODEC);
        final Map<UUID, Map<Identifier, Long>> kills = new HashMap<>();

        Log() {}

        Log(Map<UUID, Map<Identifier, Long>> saved) {
            saved.forEach((owner, mobs) -> this.kills.put(owner, new LinkedHashMap<>(mobs)));
        }

        void add(UUID owner, Identifier mob, long at) {
            this.kills.computeIfAbsent(owner, o -> new LinkedHashMap<>()).put(mob, at);
            this.setDirty();
        }

        static Log of(MinecraftServer server) {
            return server.getDataStorage().computeIfAbsent(TYPE);
        }
    }
}

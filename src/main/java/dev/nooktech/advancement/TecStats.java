package dev.nooktech.advancement;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The add-on's statistics: what its machines did, counted to each machine's owner (Nookworks' DrawRights.Owned, set on
 * placing) as vanilla counts what a player did - {@code stat custom nooktech:<name>}, and two of a block each
 * ({@code nooktech:placed_by_machine}, {@code nooktech:broken_by_machine}). A machine of no owner (set down before owners
 * were kept, or by no player) counts to no one. They show on the statistics screen (the custom ones) and are what the
 * pack's quests count; "Steel Town" is earned on the 1,000th steel ingot.
 *
 * <p>A machine works on in a loaded chunk while its owner is away: what it does then is kept in the world's
 * {@code nooktech_stats_pending} and counted to them when they next join, so nothing is lost to a player's absence.
 */
public final class TecStats {
    public static final DeferredRegister<Identifier> CUSTOM = DeferredRegister.create(Registries.CUSTOM_STAT, NookTech.MODID);
    public static final DeferredRegister<StatType<?>> TYPES = DeferredRegister.create(Registries.STAT_TYPE, NookTech.MODID);

    /** Items a Long Hopper Outlet put into what it faces. */
    public static final DeferredHolder<Identifier, Identifier> LONG_HOPPER_DELIVERED = custom("long_hopper_delivered");
    /** Items a Sorting Tunnel (or a Precision one) turned aside. */
    public static final DeferredHolder<Identifier, Identifier> ITEMS_SORTED = custom("items_sorted");
    /** Items a Loading Arm dropped into its machine. */
    public static final DeferredHolder<Identifier, Identifier> ARM_FED = custom("arm_fed");
    /** Pig iron the Blast Furnace made. */
    public static final DeferredHolder<Identifier, Identifier> PIG_IRON_MADE = custom("pig_iron_made");
    /** Steel ingots the Converter and the Arc Furnace made. */
    public static final DeferredHolder<Identifier, Identifier> STEEL_MADE = custom("steel_made");
    /** Steel ingots the Arc Furnace made of scrap. */
    public static final DeferredHolder<Identifier, Identifier> STEEL_FROM_SCRAP = custom("steel_from_scrap");
    /** Wire the Wire Drawer drew. */
    public static final DeferredHolder<Identifier, Identifier> WIRE_DRAWN = custom("wire_drawn");
    /**
     * Power through a Power Meter, in whole MFE (a million FE; {@link #METERED_UNIT}), shown as MFE, GFE, TFE or PFE
     * ({@link #METERED_FORMAT}). Until 2026-12 an int of FE, full at 2.1 GFE - what another mod's generator puts through a
     * meter in hours (the user: 「しっかり測れたほうがいい」); in MFE an int holds 2.1 PFE, a meter at its full 100,000
     * FE/t for 34 years. What is under a million is kept, exact, in {@link Metered} until it makes one; a figure of the old
     * FE is turned into MFE the first time its player joins ({@link #joined}).
     */
    public static final DeferredHolder<Identifier, Identifier> FE_METERED = custom("fe_metered");
    /** The FE in one of {@link #FE_METERED}'s units: a million, an MFE. */
    public static final long METERED_UNIT = 1_000_000L;
    /** {@link #FE_METERED}'s figure, in MFE, as the statistics screen shows it: MFE up to a thousand, then GFE, TFE, PFE. */
    public static final StatFormatter METERED_FORMAT = mfe -> {
        if (mfe < 1_000) {
            return mfe + " MFE";
        }
        double gfe = mfe / 1_000.0;
        if (gfe < 1_000) {
            return StatFormatter.DECIMAL_FORMAT.format(gfe) + " GFE";
        }
        double tfe = gfe / 1_000.0;
        return tfe < 1_000 ? StatFormatter.DECIMAL_FORMAT.format(tfe) + " TFE" : StatFormatter.DECIMAL_FORMAT.format(tfe / 1_000.0) + " PFE";
    };
    /** Pairs of animals a Feeder bred. */
    public static final DeferredHolder<Identifier, Identifier> FEEDER_BRED = custom("feeder_bred");
    /** Siftings by the Electric Sifter. */
    public static final DeferredHolder<Identifier, Identifier> ITEMS_SIFTED = custom("items_sifted");
    /** Things the Enchanter enchanted. */
    public static final DeferredHolder<Identifier, Identifier> ITEMS_ENCHANTED = custom("items_enchanted");
    /** Enchantments the Enchantment Extractor took off into books. */
    public static final DeferredHolder<Identifier, Identifier> ENCHANTMENTS_EXTRACTED = custom("enchantments_extracted");
    /** Items the Auto Crafter made. */
    public static final DeferredHolder<Identifier, Identifier> AUTO_CRAFTED = custom("auto_crafted");
    /** Items the Woodcutter cut. */
    public static final DeferredHolder<Identifier, Identifier> WOOD_CUT = custom("wood_cut");
    /** Coal tar (mB) the Tar Still distilled. */
    public static final DeferredHolder<Identifier, Identifier> TAR_DISTILLED = custom("tar_distilled");
    /** Dyes the Dye Works made. */
    public static final DeferredHolder<Identifier, Identifier> DYES_MADE = custom("dyes_made");
    /** Velarium Dust the Centrifuge built up. */
    public static final DeferredHolder<Identifier, Identifier> VELARIUM_DUST_MADE = custom("velarium_dust_made");
    /** Items the Centrifuge spun that are not for Velarium Dust (scrap, crude salt, oil cake). */
    public static final DeferredHolder<Identifier, Identifier> CENTRIFUGED = custom("centrifuged");
    /** Blocks a Quarry dug. */
    public static final DeferredHolder<Identifier, Identifier> BLOCKS_QUARRIED = custom("blocks_quarried");

    /** Blocks a Block Placer set down, by the block. */
    public static final DeferredHolder<StatType<?>, StatType<Block>> PLACED_BY_MACHINE = blocks("placed_by_machine");
    /** Blocks a Block Breaker broke, by the block. */
    public static final DeferredHolder<StatType<?>, StatType<Block>> BROKEN_BY_MACHINE = blocks("broken_by_machine");

    /** The steel ingots of "Steel Town" (advancement steel_town). */
    public static final int STEEL_TOWN = 1000;

    private static DeferredHolder<Identifier, Identifier> custom(String name) {
        return CUSTOM.register(name, () -> NookTech.id(name));
    }

    private static DeferredHolder<StatType<?>, StatType<Block>> blocks(String name) {
        return TYPES.register(name, () -> new StatType<>(BuiltInRegistries.BLOCK, Component.translatable("stat_type." + NookTech.MODID + "." + name)));
    }

    /** {@code amount} more of custom statistic {@code stat} to {@code owner}, the owner of the machine that did it. */
    public static void credit(Level level, @Nullable UUID owner, DeferredHolder<Identifier, Identifier> stat, int amount) {
        creditStat(level, owner, Stats.CUSTOM, stat.get(), amount);
    }

    /** {@code amount} more of {@code block} in statistic {@code type} (placed or broken by a machine) to {@code owner}. */
    public static void credit(Level level, @Nullable UUID owner, StatType<Block> type, Block block, int amount) {
        creditStat(level, owner, type, block, amount);
    }

    private static <T> void creditStat(Level level, @Nullable UUID owner, StatType<T> type, T value, int amount) {
        if (owner == null || amount <= 0 || !(level instanceof ServerLevel server)) {
            return;
        }
        ServerPlayer player = server.getServer().getPlayerList().getPlayer(owner);
        if (player != null) {
            award(player, type.get(value), amount);
        } else {
            Identifier typeId = BuiltInRegistries.STAT_TYPE.getKey(type);
            Identifier valueId = type.getRegistry().getKey(value);
            if (typeId != null && valueId != null) {
                Pending.of(server.getServer()).add(owner, typeId + KEY_SPLIT + valueId, amount);
            }
        }
    }

    /**
     * {@code fe} more through a Power Meter of {@code owner}'s ({@link #FE_METERED}): added to what is kept of theirs under
     * a whole MFE, and each whole MFE of it counted to them now, or when they next join.
     */
    public static void metered(Level level, @Nullable UUID owner, long fe) {
        if (owner == null || fe <= 0 || !(level instanceof ServerLevel server)) {
            return;
        }
        Metered metered = Metered.of(server.getServer());
        metered.add(owner, fe);
        ServerPlayer player = server.getServer().getPlayerList().getPlayer(owner);
        if (player != null) {
            metered.pay(player);
        }
    }

    /** The FE {@code owner} has through Power Meters under a whole MFE, not counted yet. Public for tests. */
    public static long meteredRest(MinecraftServer server, UUID owner) {
        return Metered.of(server).rest.getOrDefault(owner, 0L);
    }

    /** {@code player}'s figure of {@link #FE_METERED} as one of FE again, to be turned into MFE when they join. For tests. */
    public static void meteredInFeForTest(ServerPlayer player, int fe) {
        Metered metered = Metered.of(player.level().getServer());
        metered.moved.remove(player.getUUID());
        metered.rest.remove(player.getUUID());
        player.getStats().setValue(player, Stats.CUSTOM.get(FE_METERED.get()), fe);
    }

    /** Owed {@code fe} of {@link #FE_METERED} from before it was counted in MFE, as it was kept while its owner was away. For tests. */
    public static void owedMeteredFeForTest(MinecraftServer server, UUID owner, int fe) {
        Pending.of(server).add(owner, METERED_FE_KEY, fe);
    }

    /**
     * {@code player} joins: a figure of {@link #FE_METERED} still in FE (from before 2026-12) turned into MFE, the FE under
     * a million kept; then what was counted to them while they were away, and every whole MFE they have through meters.
     */
    public static void joined(ServerPlayer player) {
        Metered metered = Metered.of(player.level().getServer());
        if (metered.moved.add(player.getUUID())) {
            Stat<Identifier> stat = Stats.CUSTOM.get(FE_METERED.get());
            int fe = player.getStats().getValue(stat);
            if (fe > 0) {
                player.resetStat(stat);
                metered.add(player.getUUID(), fe);
            }
            metered.setDirty();
        }
        settle(player);
        metered.pay(player);
    }

    /** The figure {@code player} has of custom statistic {@code stat}. */
    public static int value(ServerPlayer player, DeferredHolder<Identifier, Identifier> stat) {
        return player.getStats().getValue(Stats.CUSTOM.get(stat.get()));
    }

    private static void award(ServerPlayer player, Stat<?> stat, int amount) {
        player.awardStat(stat, amount);
        if (stat.getType() == Stats.CUSTOM && STEEL_MADE.get().equals(stat.getValue())
                && player.getStats().getValue(stat) >= STEEL_TOWN) {
            TecTriggers.did(player, TecTriggers.STEEL_TOWN);
        }
    }

    private static final String KEY_SPLIT = " ";
    /** The pending key FE through meters was kept under while its owner was away, before 2026-12: an amount of FE. */
    private static final String METERED_FE_KEY = "minecraft:custom" + KEY_SPLIT + NookTech.MODID + ":fe_metered";
    /** A pending key that is an advancement's name, not a statistic's (TecTriggers#didOwner). */
    private static final String ADVANCEMENT = "advancement" + KEY_SPLIT;

    /** Advancement {@code name}, earned by a machine of {@code owner}'s while they were away: theirs when they next join. */
    static void owe(MinecraftServer server, UUID owner, String name) {
        Pending.of(server).add(owner, ADVANCEMENT + name, 1);
    }

    /** What was counted to {@code player} while they were away, counted now. */
    public static void settle(ServerPlayer player) {
        Pending pending = Pending.of(player.level().getServer());
        Map<String, Integer> owed = pending.take(player.getUUID());
        if (owed == null) {
            return;
        }
        owed.forEach((key, amount) -> {
            if (key.equals(METERED_FE_KEY)) {
                // FE through meters, kept while they were away before it was counted in MFE (nothing is kept so now)
                Metered.of(player.level().getServer()).add(player.getUUID(), amount);
                return;
            }
            if (key.startsWith(ADVANCEMENT)) {
                TecTriggers.did(player, key.substring(ADVANCEMENT.length()));
                return;
            }
            int split = key.indexOf(KEY_SPLIT);
            if (split < 0) {
                return; // no key of ours: passed over, the rest still counted (the review of 2026-12-05: it threw, and all were lost)
            }
            Identifier typeId = Identifier.tryParse(key.substring(0, split));
            Identifier valueId = Identifier.tryParse(key.substring(split + 1));
            StatType<?> type = typeId == null ? null : BuiltInRegistries.STAT_TYPE.getValue(typeId);
            if (type != null && valueId != null) {
                Stat<?> stat = statOf(type, valueId);
                if (stat != null) {
                    award(player, stat, amount);
                }
            }
        });
    }

    private static <T> @Nullable Stat<T> statOf(StatType<T> type, Identifier valueId) {
        Registry<T> registry = type.getRegistry();
        return registry.containsKey(valueId) ? type.get(registry.getValue(valueId)) : null;
    }

    /** The custom statistics, each with its formatter: made before any is shown, as vanilla's (Stats#makeCustomStat). */
    static List<DeferredHolder<Identifier, Identifier>> all() {
        return CUSTOM.getEntries().stream().map(holder -> {
            @SuppressWarnings("unchecked")
            DeferredHolder<Identifier, Identifier> stat = (DeferredHolder<Identifier, Identifier>) (DeferredHolder<?, ?>) holder;
            return stat;
        }).toList();
    }

    @EventBusSubscriber(modid = NookTech.MODID)
    static final class Events {
        @SubscribeEvent
        static void setup(FMLCommonSetupEvent event) {
            event.enqueueWork(() -> all().forEach(stat -> Stats.CUSTOM.get(stat.get(), stat == FE_METERED ? METERED_FORMAT : StatFormatter.DEFAULT)));
        }

        @SubscribeEvent
        static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                joined(player);
            }
        }

        private Events() {}
    }

    /** What machines counted to owners who were away: owner, then "type value" to the amount. */
    static final class Pending extends SavedData {
        static final Codec<Map<UUID, Map<String, Integer>>> MAP_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC,
                Codec.unboundedMap(Codec.STRING, Codec.INT));
        static final Codec<Pending> CODEC = MAP_CODEC.xmap(Pending::new, pending -> pending.owed);
        static final SavedDataType<Pending> TYPE = new SavedDataType<>(NookTech.id("stats_pending"), Pending::new, CODEC);
        final Map<UUID, Map<String, Integer>> owed = new HashMap<>();

        Pending() {}

        Pending(Map<UUID, Map<String, Integer>> saved) {
            saved.forEach((owner, stats) -> this.owed.put(owner, new LinkedHashMap<>(stats)));
        }

        void add(UUID owner, String key, int amount) {
            this.owed.computeIfAbsent(owner, o -> new LinkedHashMap<>()).merge(key, amount, (a, b) -> (int) Math.min((long) a + b, Integer.MAX_VALUE));
            this.setDirty();
        }

        @Nullable Map<String, Integer> take(UUID owner) {
            Map<String, Integer> taken = this.owed.remove(owner);
            if (taken != null) {
                this.setDirty();
            }
            return taken;
        }

        static Pending of(MinecraftServer server) {
            return server.getDataStorage().computeIfAbsent(TYPE);
        }
    }

    /**
     * The FE through each owner's Power Meters under a whole MFE, not counted yet ({@link #FE_METERED}), and the players
     * whose figure is counted in MFE (one still in FE is turned when they join: {@link #joined}).
     */
    static final class Metered extends SavedData {
        static final Codec<Metered> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("rest", Map.of()).forGetter(metered -> metered.rest),
                UUIDUtil.CODEC_SET.optionalFieldOf("moved", Set.of()).forGetter(metered -> metered.moved)
        ).apply(instance, Metered::new));
        static final SavedDataType<Metered> TYPE = new SavedDataType<>(NookTech.id("metered"), Metered::new, CODEC);
        final Map<UUID, Long> rest = new HashMap<>();
        final Set<UUID> moved = new HashSet<>();

        Metered() {}

        Metered(Map<UUID, Long> rest, Set<UUID> moved) {
            this.rest.putAll(rest);
            this.moved.addAll(moved);
        }

        void add(UUID owner, long fe) {
            this.rest.merge(owner, fe, (a, b) -> Long.MAX_VALUE - a < b ? Long.MAX_VALUE : a + b);
            this.setDirty();
        }

        /** Every whole MFE kept of {@code player}'s counted to them, what is under one kept. */
        void pay(ServerPlayer player) {
            long fe = this.rest.getOrDefault(player.getUUID(), 0L);
            long whole = fe / METERED_UNIT;
            if (whole > 0) {
                award(player, Stats.CUSTOM.get(FE_METERED.get()), (int) Math.min(whole, Integer.MAX_VALUE));
                this.rest.put(player.getUUID(), fe % METERED_UNIT);
                this.setDirty();
            }
        }

        static Metered of(MinecraftServer server) {
            return server.getDataStorage().computeIfAbsent(TYPE);
        }
    }

    private TecStats() {}
}

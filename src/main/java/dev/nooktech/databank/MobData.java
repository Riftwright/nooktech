package dev.nooktech.databank;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * What a Mob Data Bank holds, kept in its item when it is broken (its loot table copies it) and its own again when it is
 * set down: the mobs in its book, its redstone map (sixteen strengths, an empty string for one with no mob), the game
 * time it last had power - so the hours it lay unpowered in a chest count against its data as they would standing - the
 * game time up to which its owner's kills were taken in, the mob it last set its spawners to, and the enchantments it
 * has learnt for an Enchanter beside it, each at the highest level learnt (an old save has none), and what it has
 * collected for the machines beside it ({@link Collected}: an old save has none).
 */
public record MobData(List<Identifier> book, List<String> redstoneMap, long lastPowered, long killsSeen, Optional<Identifier> lastMob,
        Map<Identifier, Integer> enchantments, Collected collected) {
    public static final Codec<MobData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.listOf().fieldOf("book").forGetter(MobData::book),
            Codec.STRING.listOf().fieldOf("redstone_map").forGetter(MobData::redstoneMap),
            Codec.LONG.fieldOf("last_powered").forGetter(MobData::lastPowered),
            Codec.LONG.fieldOf("kills_seen").forGetter(MobData::killsSeen),
            Identifier.CODEC.optionalFieldOf("last_mob").forGetter(MobData::lastMob),
            Codec.unboundedMap(Identifier.CODEC, Codec.INT).optionalFieldOf("enchantments", Map.of()).forGetter(MobData::enchantments),
            Collected.CODEC.optionalFieldOf("collected", Collected.EMPTY).forGetter(MobData::collected))
            .apply(i, MobData::new));
    public static final StreamCodec<ByteBuf, MobData> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), MobData::book,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), MobData::redstoneMap,
            ByteBufCodecs.VAR_LONG, MobData::lastPowered,
            ByteBufCodecs.VAR_LONG, MobData::killsSeen,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), MobData::lastMob,
            ByteBufCodecs.<ByteBuf, Identifier, Integer, Map<Identifier, Integer>>map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT),
            MobData::enchantments,
            Collected.STREAM_CODEC, MobData::collected,
            MobData::new);

    public MobData {
        book = List.copyOf(book);
        redstoneMap = List.copyOf(redstoneMap);
        enchantments = Map.copyOf(enchantments);
    }

    /** One with no enchantments learnt. */
    public MobData(List<Identifier> book, List<String> redstoneMap, long lastPowered, long killsSeen, Optional<Identifier> lastMob) {
        this(book, redstoneMap, lastPowered, killsSeen, lastMob, Map.of());
    }

    /** One with nothing collected. */
    public MobData(List<Identifier> book, List<String> redstoneMap, long lastPowered, long killsSeen, Optional<Identifier> lastMob,
            Map<Identifier, Integer> enchantments) {
        this(book, redstoneMap, lastPowered, killsSeen, lastMob, enchantments, Collected.EMPTY);
    }

    /** Whether it holds anything to lose: a mob in its book or on its redstone map, an enchantment learnt, a thing collected. */
    public boolean hasData() {
        return !this.book.isEmpty() || this.redstoneMap.stream().anyMatch(mob -> !mob.isEmpty()) || !this.enchantments.isEmpty()
                || !this.collected.isEmpty();
    }

    /**
     * Its item's tooltip line on its data at game time {@code now}: how long it is kept still, or that it is gone (ten
     * hours past, an item having no power); null when it holds nothing or its time was never set.
     */
    public @Nullable Component lifeLine(long now) {
        if (!this.hasData() || this.lastPowered == Long.MIN_VALUE) {
            return null;
        }
        long left = MobDataBankBlockEntity.DATA_LIFE - (now - this.lastPowered);
        return (left > 0 ? Component.translatable("gui.nooktech.mob_data_bank.item_left", TecText.duration(left))
                : Component.translatable("gui.nooktech.mob_data_bank.item_lost")).withStyle(ChatFormatting.RED);
    }
}

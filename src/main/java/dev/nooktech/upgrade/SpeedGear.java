package dev.nooktech.upgrade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * What a speed gear does, by item (the data map {@code nooktech:speed_gears}: Nookworks' four Sorter Gears, which the
 * add-on renames speed gears). In a machine that turns or strokes it multiplies the pace by {@code speed} and the power a
 * working tick draws by {@code energy}; in a Long Hopper's intake it sets how often it sends ({@code interval} ticks), how
 * many at once ({@code batch}), how long an item takes along each pipe ({@code pipe_ticks}, 0 for at once).
 * It picks up only what lies over its own funnel, gear or none (the user, 2026-11-25).
 */
public record SpeedGear(double speed, double energy, int interval, int batch, int pipeTicks) {
    public static final Codec<SpeedGear> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.doubleRange(0.1, 64).fieldOf("speed").forGetter(SpeedGear::speed),
            Codec.doubleRange(0.1, 256).fieldOf("energy").forGetter(SpeedGear::energy),
            Codec.intRange(1, 200).optionalFieldOf("interval", 8).forGetter(SpeedGear::interval),
            Codec.intRange(1, 64).optionalFieldOf("batch", 1).forGetter(SpeedGear::batch),
            Codec.intRange(0, 200).optionalFieldOf("pipe_ticks", 8).forGetter(SpeedGear::pipeTicks)).apply(i, SpeedGear::new));

    public static final DataMapType<Item, SpeedGear> MAP = DataMapType.builder(NookTech.id("speed_gears"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    /** No gear: a hopper's pace. */
    public static final SpeedGear NONE = new SpeedGear(1.0, 1.0, 8, 1, 8);

    /** What {@code stack} does as a speed gear, or null when it is none. */
    public static @Nullable SpeedGear of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.typeHolder().getData(MAP);
    }

    /** {@link #of}, or {@link #NONE}. */
    public static SpeedGear orNone(ItemStack stack) {
        SpeedGear gear = of(stack);
        return gear == null ? NONE : gear;
    }
}

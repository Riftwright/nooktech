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
 * What an electrode does in the Electrolytic Cell, by item (the data map {@code nooktech:electrodes}): the pace times
 * {@code speed}, a working tick's power times {@code energy}. How long it lasts is the item's own durability, one point an
 * electrolysis (an electrode with none never wears): iron dissolves as an anode, graphite burns away slowly, diamond
 * barely, velarium not at all. A cell with no electrode works as Nookworks has it.
 */
public record Electrode(double speed, double energy) {
    public static final Codec<Electrode> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.doubleRange(0.1, 64).fieldOf("speed").forGetter(Electrode::speed),
            Codec.doubleRange(0.1, 256).fieldOf("energy").forGetter(Electrode::energy)).apply(i, Electrode::new));

    public static final DataMapType<Item, Electrode> MAP = DataMapType.builder(NookTech.id("electrodes"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    /** What {@code stack} does as an electrode, or null when it is none. */
    public static @Nullable Electrode of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.typeHolder().getData(MAP);
    }
}

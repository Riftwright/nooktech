package dev.nooktech.quarry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * What a Large Quarry holds of one kind for want of room: saved with it ("held"), and kept in its item when it is broken
 * (TecComponents.LARGE_QUARRY_HELD).
 */
public record HeldKind(ItemResource resource, long count) {
    public static final Codec<HeldKind> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemResource.CODEC.fieldOf("resource").forGetter(HeldKind::resource),
            Codec.LONG.fieldOf("count").forGetter(HeldKind::count)).apply(i, HeldKind::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, HeldKind> STREAM_CODEC = StreamCodec.composite(
            ItemResource.STREAM_CODEC, HeldKind::resource,
            ByteBufCodecs.VAR_LONG, HeldKind::count,
            HeldKind::new);
}

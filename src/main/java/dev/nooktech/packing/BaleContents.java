package dev.nooktech.packing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * What a Cargo Bale holds: one kind of item ({@code item}, kept as one, its components and all) and how many of it
 * ({@code count}) - kept apart, as Nookworks keeps a barrel's, since an item's own count stops at 99 and a bale holds up
 * to {@link Bales#STACKS} stacks of it.
 */
public record BaleContents(ItemStack item, int count) {
    public static final Codec<BaleContents> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.fieldOf("item").forGetter(BaleContents::item),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("count").forGetter(BaleContents::count)
    ).apply(i, BaleContents::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, BaleContents> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, BaleContents::item,
            ByteBufCodecs.VAR_INT, BaleContents::count,
            BaleContents::new);

    public BaleContents {
        item = item.copyWithCount(1);
    }

    /** The most it holds: {@link Bales#STACKS} of its item's stacks. */
    public int most() {
        return Bales.STACKS * Math.max(1, this.item.getMaxStackSize());
    }

    /** How many more of its item it takes. */
    public int room() {
        return Math.max(0, this.most() - this.count);
    }

    /** Whether {@code stack} is its kind: the same item with the same components. */
    public boolean holds(ItemStack stack) {
        return ItemStack.isSameItemSameComponents(this.item, stack);
    }

    public BaleContents withCount(int count) {
        return new BaleContents(this.item, count);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BaleContents that && this.count == that.count && ItemStack.matches(this.item, that.item);
    }

    @Override
    public int hashCode() {
        return 31 * ItemStack.hashItemAndComponents(this.item) + this.count;
    }
}

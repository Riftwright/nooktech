package dev.nooktech.loom;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.jspecify.annotations.Nullable;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * The banner a Powered Loom is set to weave: the colour of the plain banner it starts from, and up to six layers, each
 * a pattern in a dye's colour, laid in order - as a loom lays them one by one. Kept by the patterns' ids, so a design
 * outlives a pattern that is gone (it is left out of the banner then). A layer may be hidden (the user, 2026-12-05: an
 * eye to show and hide each layer, as a paint program's): kept in the design, in its place, but not woven - its dye not
 * wanted - until it is shown again. A banner is read as a design ({@link #of}: how a finished banner is copied) and a
 * design woven as one ({@link #banner}); the design screen and the loom send each other it whole ({@link #STREAM_CODEC}).
 */
public record BannerDesign(DyeColor base, List<Layer> layers) {
    /** The most layers a banner takes, as the game's loom lays. */
    public static final int MAX = 6;
    public static final BannerDesign EMPTY = new BannerDesign(DyeColor.WHITE, List.of());

    /** One layer: a pattern, by its id, in a colour; hidden, it is kept but not woven. */
    public record Layer(Identifier pattern, DyeColor colour, boolean hidden) {
        /** "hidden" written only for a hidden layer, so a design of none reads as before. */
        public static final Codec<Layer> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("pattern").forGetter(Layer::pattern),
                DyeColor.CODEC.fieldOf("color").forGetter(Layer::colour),
                Codec.BOOL.optionalFieldOf("hidden", false).forGetter(Layer::hidden)).apply(i, Layer::new));
        public static final StreamCodec<ByteBuf, Layer> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Layer::pattern, DyeColor.STREAM_CODEC, Layer::colour, ByteBufCodecs.BOOL, Layer::hidden, Layer::new);

        /** A layer shown. */
        public Layer(Identifier pattern, DyeColor colour) {
            this(pattern, colour, false);
        }

        public Layer withHidden(boolean hidden) {
            return new Layer(this.pattern, this.colour, hidden);
        }
    }

    public static final Codec<BannerDesign> CODEC = RecordCodecBuilder.create(i -> i.group(
            DyeColor.CODEC.optionalFieldOf("base", DyeColor.WHITE).forGetter(BannerDesign::base),
            Layer.CODEC.listOf().optionalFieldOf("layers", List.of()).forGetter(BannerDesign::layers)).apply(i, BannerDesign::new));
    /** A design across the network: no more than six layers are read. */
    public static final StreamCodec<ByteBuf, BannerDesign> STREAM_CODEC = StreamCodec.composite(
            DyeColor.STREAM_CODEC, BannerDesign::base, Layer.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)), BannerDesign::layers, BannerDesign::new);

    public BannerDesign {
        layers = List.copyOf(layers.subList(0, Math.min(layers.size(), MAX)));
    }

    /** The plain banner it starts from. */
    public ItemStack plain() {
        return new ItemStack(Items.BANNER.pick(this.base));
    }

    /** The layers woven: those not hidden, in order. */
    public List<Layer> woven() {
        return this.layers.stream().filter(layer -> !layer.hidden()).toList();
    }

    /** The banner woven: the plain one with its layers on it, those shown whose pattern {@code registries} knows. */
    public ItemStack banner(HolderLookup.Provider registries) {
        ItemStack banner = this.plain();
        List<Layer> woven = this.woven();
        if (!woven.isEmpty()) {
            var patterns = registries.lookupOrThrow(Registries.BANNER_PATTERN);
            BannerPatternLayers.Builder built = new BannerPatternLayers.Builder();
            for (Layer layer : woven) {
                patterns.get(ResourceKey.create(Registries.BANNER_PATTERN, layer.pattern())).ifPresent(pattern -> built.add(pattern, layer.colour()));
            }
            banner.set(DataComponents.BANNER_PATTERNS, built.build());
        }
        return banner;
    }

    /** The design of {@code banner}: its colour and its layers (the first six); null for what is no banner. */
    public static @Nullable BannerDesign of(ItemStack banner) {
        if (!(banner.getItem() instanceof BannerItem item)) {
            return null;
        }
        List<Layer> layers = new ArrayList<>();
        for (BannerPatternLayers.Layer layer : banner.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers()) {
            layer.pattern().unwrapKey().ifPresent(key -> layers.add(new Layer(key.identifier(), layer.color())));
        }
        return new BannerDesign(item.getColor(), layers);
    }

    public BannerDesign withBase(DyeColor colour) {
        return new BannerDesign(colour, this.layers);
    }

    /** With {@code layer} laid last; unchanged if it has six. */
    public BannerDesign added(Layer layer) {
        if (this.layers.size() >= MAX) {
            return this;
        }
        List<Layer> all = new ArrayList<>(this.layers);
        all.add(layer);
        return new BannerDesign(this.base, all);
    }

    /** With layer {@code at} replaced; unchanged if there is none there. */
    public BannerDesign set(int at, Layer layer) {
        if (at < 0 || at >= this.layers.size()) {
            return this;
        }
        List<Layer> all = new ArrayList<>(this.layers);
        all.set(at, layer);
        return new BannerDesign(this.base, all);
    }

    public BannerDesign removed(int at) {
        if (at < 0 || at >= this.layers.size()) {
            return this;
        }
        List<Layer> all = new ArrayList<>(this.layers);
        all.remove(at);
        return new BannerDesign(this.base, all);
    }

    /** With layer {@code at} hidden, or shown again; unchanged if there is none there. */
    public BannerDesign toggled(int at) {
        return at < 0 || at >= this.layers.size() ? this : this.set(at, this.layers.get(at).withHidden(!this.layers.get(at).hidden()));
    }

    /** With layer {@code from} taken out and laid again at {@code to}, the layers between moving over. */
    public BannerDesign movedTo(int from, int to) {
        if (from < 0 || from >= this.layers.size() || to < 0 || to >= this.layers.size() || from == to) {
            return this;
        }
        List<Layer> all = new ArrayList<>(this.layers);
        all.add(to, all.remove(from));
        return new BannerDesign(this.base, all);
    }
}

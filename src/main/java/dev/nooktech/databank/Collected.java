package dev.nooktech.databank;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.item.crafting.RecipePropertySet;

/**
 * The collections a Data Bank keeps for the machines beside it (the user, 2026-11-22: the game's things to collect -
 * smithing templates, banner patterns - "registered once in the Data Bank, used whenever"): the items it has learnt,
 * by their ids, a list a kind in the order they were learnt. An item is used up to be learnt, as a spawn egg and an
 * enchanted book are; lost with the rest after ten hours without power. An old save has none.
 */
public record Collected(List<Identifier> templates, List<Identifier> patterns, List<Identifier> discs) {
    public static final Collected EMPTY = new Collected(List.of(), List.of(), List.of());
    public static final Codec<Collected> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.listOf().optionalFieldOf("templates", List.of()).forGetter(Collected::templates),
            Identifier.CODEC.listOf().optionalFieldOf("banner_patterns", List.of()).forGetter(Collected::patterns),
            Identifier.CODEC.listOf().optionalFieldOf("discs", List.of()).forGetter(Collected::discs))
            .apply(i, Collected::new));
    public static final StreamCodec<ByteBuf, Collected> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Collected::templates,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Collected::patterns,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Collected::discs,
            Collected::new);

    public Collected {
        templates = List.copyOf(templates);
        patterns = List.copyOf(patterns);
        discs = List.copyOf(discs);
    }

    public boolean isEmpty() {
        return this.templates.isEmpty() && this.patterns.isEmpty() && this.discs.isEmpty();
    }

    public List<Identifier> of(Kind kind) {
        return switch (kind) {
            case TEMPLATES -> this.templates;
            case PATTERNS -> this.patterns;
            case DISCS -> this.discs;
        };
    }

    /** A kind of thing collected, and the machine that uses it: the Powered Smithing Table, the Powered Loom, the Tape Deck. */
    public enum Kind {
        TEMPLATES, PATTERNS, DISCS;

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /**
         * Whether {@code stack} is one of this kind: a smithing template as the smithing table's own slot knows one (the
         * recipes' synced set, so a client can ask too), an item that gives a loom banner patterns, a disc a jukebox plays.
         */
        public boolean accepts(ItemStack stack, RecipeAccess recipes) {
            return !stack.isEmpty() && switch (this) {
                case TEMPLATES -> recipes.propertySet(RecipePropertySet.SMITHING_TEMPLATE).test(stack);
                // by the item itself, as it is kept: a thing given the component by a command or a datapack would be
                // used up and then be nothing the bank can lay or play (r2, Gemini M-04)
                case PATTERNS -> stack.has(DataComponents.PROVIDES_BANNER_PATTERNS)
                        && stack.getItem().components().has(DataComponents.PROVIDES_BANNER_PATTERNS);
                case DISCS -> stack.has(DataComponents.JUKEBOX_PLAYABLE) && stack.getItem().components().has(DataComponents.JUKEBOX_PLAYABLE);
            };
        }

        /** Every item of this kind there is, in the registry's order: a collection's pages, learnt or not. */
        public List<Item> all(RecipeAccess recipes) {
            List<Item> all = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (this.accepts(new ItemStack(item), recipes)) {
                    all.add(item);
                }
            }
            return all;
        }

        /** Whether {@code learnt} holds every one of the game's own (other mods' are not asked for), and there is one. */
        public boolean vanillaWhole(Collection<Identifier> learnt, RecipeAccess recipes) {
            boolean any = false;
            for (Item item : this.all(recipes)) {
                Identifier id = BuiltInRegistries.ITEM.getKey(item);
                if (id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) {
                    any = true;
                    if (!learnt.contains(id)) {
                        return false;
                    }
                }
            }
            return any;
        }
    }
}

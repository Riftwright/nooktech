package dev.nooktech.databank;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
import net.neoforged.neoforge.common.Tags;

/**
 * The Mob Data Bank's book: which mobs it can hold, and how each comes into it.
 * <p>
 * Its pages are every mob a spawner can be set to: each living kind of mob the game can summon that has a spawn egg
 * ({@link Kind#SPAWNABLE}; the player is never one), whichever mod it comes from - registered by feeding its egg in. Two
 * kinds are kept apart ({@link Kind#BOSS}, {@link Kind#DANGER}): the bosses (common tag {@code #c:bosses}: the Wither,
 * the Ender Dragon, Nook of the Dead's Vandal) and what is not to be taken anywhere ({@code #c:capturing_not_supported}:
 * Nook of the Dead's infected). No egg of theirs registers; each joins the book when a player kills one, in every bank
 * that player owns, and is shown there as never to be set on a spawner. Those two count in the book whether or not they
 * have an egg. A third ({@link Kind#RARE}, the tag {@code #nooktech:data_bank_kill_only}): vanilla's mobs whose egg no
 * survival world gives and that no Mob Bottle may hold - the Elder Guardian, the Warden and the Vex - which join the
 * same way, so the book can be had whole in survival (the user, 2026-11-04).
 * <p>
 * The same rule on both sides (the entity types' tags are synced), worked out afresh each time it is asked: there are a
 * few hundred entity types at most.
 */
public final class MobBook {
    /** How a mob comes into the book, and whether a spawner may be set to it. */
    public enum Kind {
        /** Registered by its spawn egg; a spawner can be set to it. */
        SPAWNABLE,
        /** A boss: joins the book when killed, never set on a spawner. */
        BOSS,
        /** Not to be taken out (capturing not supported): joins when killed, never set on a spawner. */
        DANGER,
        /** No egg in survival (#nooktech:data_bank_kill_only): joins when killed, never set on a spawner. */
        RARE;

        public boolean spawnable() {
            return this == SPAWNABLE;
        }
    }

    /** Which mod a mob is of, for the book's count by mod. */
    public enum Group {
        VANILLA, NOOKWORKS, OTHER;

        public static Group of(Identifier id) {
            return switch (id.getNamespace()) {
                case "minecraft" -> VANILLA;
                case "nookworks" -> NOOKWORKS;
                default -> OTHER;
            };
        }
    }

    /** One page of the book: a mob, how it comes in, the mod it is of. */
    public record Page(Identifier id, EntityType<?> type, Kind kind, Group group) {}

    /** Mobs whose egg survival never gives: joined by a kill, as the bosses are. */
    public static final TagKey<EntityType<?>> KILL_ONLY = TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath("nooktech", "data_bank_kill_only"));
    /**
     * Mobs with no page at all ({@code #nooktech:data_bank_unlisted}): the Creaking, which no survival world gives an egg of
     * and Nookworks' Mob Bottle may not hold (1.4), and which is not killed but undone with its heart - neither way into
     * the book, so it would have kept the book from ever being whole (r21 round 3, T2-4).
     */
    public static final TagKey<EntityType<?>> UNLISTED = TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath("nooktech", "data_bank_unlisted"));

    private MobBook() {}

    /** The kind of mob {@code type} is in the book, or null when it has no page (no egg and no boss, an item frame, the player). */
    public static @Nullable Kind kind(EntityType<?> type) {
        return kind(type, type.builtInRegistryHolder()::is);
    }

    /**
     * The kind of mob {@code type} is, its tags as {@code tagged} says (the game's own, but for a test standing in for a
     * mod's mob in a tag no vanilla mob is in: #c:capturing_not_supported is empty without Nook of the Dead).
     */
    public static @Nullable Kind kind(EntityType<?> type, Predicate<TagKey<EntityType<?>>> tagged) {
        if (type == net.minecraft.world.entity.EntityTypes.PLAYER || tagged.test(UNLISTED)) {
            return null;
        }
        if (tagged.test(Tags.EntityTypes.BOSSES)) {
            return living(type) || egg(type).isPresent() ? Kind.BOSS : null;
        }
        if (tagged.test(Tags.EntityTypes.CAPTURING_NOT_SUPPORTED)) {
            return living(type) || egg(type).isPresent() ? Kind.DANGER : null;
        }
        if (!type.canSummon() || egg(type).isEmpty()) {
            return null;
        }
        return tagged.test(KILL_ONLY) ? Kind.RARE : Kind.SPAWNABLE;
    }

    /**
     * {@code type}'s spawn egg, if it has one: the item that names it in its entity data and is an egg - 26.4's boats and
     * minecarts name their entity the same way (the 26.4 review, 2026-12-09: 22 boats and 6 minecarts had pages no egg
     * could fill, and the book could never be whole).
     */
    public static java.util.Optional<net.minecraft.core.Holder<net.minecraft.world.item.Item>> egg(EntityType<?> type) {
        return SpawnEggItem.byId(type).filter(item -> item.value() instanceof SpawnEggItem);
    }

    /** A mob of a category that lives: monsters, animals, water creatures (a miscellaneous entity is a thing, not a mob). */
    private static boolean living(EntityType<?> type) {
        return type.getCategory() != MobCategory.MISC;
    }

    /** Whether a mob of {@code type} joins the book by being killed rather than by its egg. */
    public static boolean killOnly(EntityType<?> type) {
        Kind kind = kind(type);
        return kind != null && !kind.spawnable();
    }

    /** The mob {@code stack}'s egg registers, or null when it is no egg or registers none (a boss's, an infected's). */
    public static @Nullable EntityType<?> registers(ItemStack stack) {
        if (!(stack.getItem() instanceof SpawnEggItem)) {
            return null;
        }
        EntityType<?> type = TypedEntityData.getType(stack);
        return type != null && kind(type) == Kind.SPAWNABLE ? type : null;
    }

    /**
     * Every page, in the book's order: what a spawner can be set to first, then what joins only when killed; within each,
     * vanilla's, Nookworks' and then other mods', and by name.
     */
    public static List<Page> pages() {
        List<Page> pages = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Kind kind = kind(type);
            if (kind != null) {
                Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                pages.add(new Page(id, type, kind, Group.of(id)));
            }
        }
        pages.sort(Comparator.comparing((Page p) -> !p.kind().spawnable()).thenComparing(Page::group)
                .thenComparing(p -> p.id().getNamespace()).thenComparing(p -> p.id().getPath()));
        return pages;
    }

    /** The page of {@code id}, or null when it has none. */
    public static @Nullable Page page(Identifier id) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        Kind kind = type == null ? null : kind(type);
        return kind == null ? null : new Page(id, type, kind, Group.of(id));
    }

    /** How many of the {@code pages} of {@code group} (all, with null) {@code known} holds, and how many there are: {have, of}. */
    public static int[] count(List<Page> pages, Set<Identifier> known, @Nullable Group group) {
        int have = 0;
        int of = 0;
        for (Page page : pages) {
            if (group == null || page.group() == group) {
                of++;
                if (known.contains(page.id())) {
                    have++;
                }
            }
        }
        return new int[] {have, of};
    }

    /** Whether {@code known} holds every one of vanilla's pages, the Wither and the Ender Dragon among them. */
    public static boolean vanillaWhole(List<Page> pages, Set<Identifier> known) {
        int[] vanilla = count(pages, known, Group.VANILLA);
        return vanilla[1] > 0 && vanilla[0] == vanilla[1];
    }
}

package dev.nooktech.client.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nooktech.storage.StorageView;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.fml.ModList;

/**
 * The item list of a Storage Terminal's screen as shown: the chosen containers' items (StorageView#entries) narrowed by
 * the search box and put in order. Worked out again only when one of those changes. The search reads as JEI's does, so
 * what is typed in one box finds the same in the other ({@link #parse}): words, every one of which an item must match -
 * in its name as shown (in the player's language, its enchantments' names with it, so "mending" finds the book), or its
 * id; {@code @word} in the name or id of the mod it is from, {@code #word} in one of its tags, {@code $word} in its
 * tooltip, {@code &word} in its full id; {@code -word} leaves out what matches, {@code "two words"} is one, and
 * {@code a|b} finds what either finds. And the bridge to JEI's own search box, set by the JEI plugin when JEI is there,
 * so the two say the same.
 */
public final class StorageList {
    /** What the list is put in order by. */
    public enum Sort {
        COUNT, NAME, MOD;

        public Sort next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    /** JEI's search box, read and written, while JEI is there (StorageJeiPlugin); null otherwise. */
    public static @Nullable Supplier<String> jeiText;
    public static @Nullable Consumer<String> jeiSetText;

    /**
     * The terminal's search box and JEI's kept saying the same, from the moment either is typed in. As the screen opens,
     * a word of its own goes into JEI's box; with none, JEI's is left as it stands and nothing is taken from it (the
     * user, 2026-12-22: a terminal first opened showed nothing, searched by the last word looked up in JEI) - only what
     * is typed into JEI's box after that comes over.
     */
    public static final class JeiLink {
        /** What both boxes last agreed on, or JEI's word left alone as the screen opened. */
        private String last = "";

        /** The screen opens, or is laid out again, with {@code ours} in its box. */
        public void open(String ours) {
            if (ours.isEmpty()) {
                String theirs = jeiText == null ? null : jeiText.get();
                this.last = theirs == null ? "" : theirs;
            } else {
                this.typed(ours);
            }
        }

        /** {@code text} typed into the terminal's box: JEI's follows. */
        public void typed(String text) {
            if (jeiSetText != null && !text.equals(this.last)) {
                this.last = text;
                jeiSetText.accept(text);
            }
        }

        /** What was typed into JEI's box since, for the terminal's - {@code ours} now - to follow; null with nothing new. */
        public @Nullable String theirs(String ours) {
            String theirs = jeiText == null ? null : jeiText.get();
            if (theirs == null || theirs.equals(this.last)) {
                return null;
            }
            this.last = theirs; // also where it says what ours does: the word left alone at opening is no longer JEI's
            return theirs.equals(ours) ? null : theirs;
        }
    }

    /** The list's order and search, kept from one opening of a terminal's screen to the next while the game runs. */
    static Sort sort = Sort.COUNT;
    static boolean descending = true;
    static String search = "";

    /** One item as the list shows it: the entry, and a stack of one to draw. */
    public record Shown(StorageView.Entry entry, ItemStack stack) {}

    /**
     * A search as typed, worked out: {@code groups} split at {@code |}, any one of which an item matches to be found; in
     * each, terms every one of which it matches. None: everything is found. {@code tooltip}: a term reads tooltips.
     */
    public record Search(List<List<Term>> groups, boolean tooltip) {}

    /**
     * One term of a search: {@code kind} is {@code @} (mod), {@code #} (tag), {@code $} (tooltip), {@code &} (full id), or
     * a space for a plain word (the name, its enchantments' names, or the id's path); {@code text} lower-case;
     * {@code not}: what matches is left out.
     */
    public record Term(char kind, String text, boolean not) {}

    private int version = -1;
    private String searched = "";
    private Sort sorted = Sort.COUNT;
    private boolean down = true;
    private List<Shown> shown = List.of();
    private final Map<Object, ItemStack> stacks = new HashMap<>();
    /**
     * Each shown item's tooltip as one lower-case text, made only once a search reads tooltips, and dropped with the
     * item. The list lives as long as its screen, so a change of language, made on another screen, finds a new one.
     */
    private final Map<Object, String> tooltips = new HashMap<>();
    /** An item's tooltip lines, as a search reads them ({@link #searchTooltip}). */
    private final Function<ItemStack, List<Component>> tooltipOf;

    StorageList(Function<ItemStack, List<Component>> tooltipOf) {
        this.tooltipOf = tooltipOf;
    }

    /**
     * {@code stack}'s tooltip as a {@code $word} search reads it: asked with no player, as the creative search and JEI
     * ask theirs - an item's hints in their own words, never the "Shift" line a shown tooltip carries while Shift is up.
     * Asked for the player, as a shown tooltip, it held that line instead of the hints unless Shift happened to be down
     * when the list was first searched, so {@code $shift} found every hinted item and a hint's words found none (the
     * self-check of 2026-11-28; the r24 review's GM-04 fixed the creative search and JEI, not the terminal).
     */
    public static List<Component> searchTooltip(ItemStack stack, net.minecraft.world.level.@Nullable Level level) {
        return stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(level), null, net.minecraft.world.item.TooltipFlag.NORMAL);
    }

    /** The list for {@code view} as it is now. */
    public List<Shown> of(StorageView view) {
        if (view.version() != this.version || !search.equals(this.searched) || sort != this.sorted || descending != this.down) {
            this.version = view.version();
            this.searched = search;
            this.sorted = sort;
            this.down = descending;
            this.shown = this.build(view.entries());
        }
        return this.shown;
    }

    private List<Shown> build(List<StorageView.Entry> entries) {
        Search parsed = parse(search);
        Map<Object, String> names = new HashMap<>();
        List<Shown> out = new ArrayList<>();
        Map<Object, ItemStack> keep = new HashMap<>();
        for (StorageView.Entry entry : entries) {
            ItemStack stack = this.stacks.computeIfAbsent(entry.resource(), r -> entry.resource().toStack(1));
            keep.put(entry.resource(), stack);
            String name = stack.getHoverName().getString();
            names.put(entry.resource(), name);
            String tooltip = parsed.tooltip() ? this.tooltips.computeIfAbsent(entry.resource(), r -> tooltipText(this.tooltipOf.apply(stack))) : "";
            if (parsed.groups().isEmpty() || matches(stack, searchName(stack), tooltip, parsed)) {
                out.add(new Shown(entry, stack));
            }
        }
        this.stacks.keySet().retainAll(keep.keySet());
        this.tooltips.keySet().retainAll(keep.keySet());
        Comparator<Shown> byName = Comparator.comparing((Shown s) -> names.get(s.entry().resource()), String.CASE_INSENSITIVE_ORDER);
        // the order chosen, its way round; between equals always by name, A to Z
        Comparator<Shown> primary = switch (sort) {
            case COUNT -> Comparator.comparingLong((Shown s) -> s.entry().count());
            case NAME -> byName;
            case MOD -> Comparator.comparing((Shown s) -> namespace(s.stack()));
        };
        if (descending) {
            primary = primary.reversed();
        }
        out.sort(sort == Sort.NAME ? primary : primary.thenComparing(byName));
        return out;
    }

    private static String namespace(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace();
    }

    /**
     * {@code typed} worked out as JEI works out its search box: split at {@code |} into groups, each into terms at the
     * spaces; a term in quotes keeps its spaces; a leading {@code -} leaves out, then {@code @ # $ &} say what it is
     * matched against. A term that is only its marks (typed half-way, "-" or "@") asks nothing.
     */
    public static Search parse(String typed) {
        List<List<Term>> groups = new ArrayList<>();
        List<Term> group = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        boolean quoted = false;
        String text = typed.toLowerCase(Locale.ROOT) + ' '; // the last term ended as any other
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (!quoted && (Character.isWhitespace(c) || c == '|')) {
                addTerm(group, token.toString());
                token.setLength(0);
                if (c == '|') {
                    addGroup(groups, group);
                    group = new ArrayList<>();
                }
            } else {
                token.append(c);
            }
        }
        addTerm(group, token.toString());
        addGroup(groups, group);
        boolean tooltip = groups.stream().flatMap(List::stream).anyMatch(term -> term.kind() == '$');
        return new Search(List.copyOf(groups), tooltip);
    }

    private static void addTerm(List<Term> group, String token) {
        boolean not = token.startsWith("-");
        String rest = not ? token.substring(1) : token;
        char kind = !rest.isEmpty() && "@#$&".indexOf(rest.charAt(0)) >= 0 ? rest.charAt(0) : ' ';
        String text = kind == ' ' ? rest : rest.substring(1);
        if (!text.isBlank()) {
            group.add(new Term(kind, text.strip(), not));
        }
    }

    private static void addGroup(List<List<Term>> groups, List<Term> group) {
        if (!group.isEmpty()) {
            groups.add(List.copyOf(group));
        }
    }

    /** What a plain word is looked for in: {@code stack}'s name as shown and its enchantments' (a book's stored ones too), lower-case. */
    public static String searchName(ItemStack stack) {
        StringBuilder name = new StringBuilder(stack.getHoverName().getString());
        for (ItemEnchantments enchantments : new ItemEnchantments[] {stack.get(DataComponents.STORED_ENCHANTMENTS), stack.get(DataComponents.ENCHANTMENTS)}) {
            if (enchantments != null) {
                for (var entry : enchantments.entrySet()) {
                    Holder<Enchantment> enchantment = entry.getKey();
                    name.append('\n').append(Enchantment.getFullname(enchantment, entry.getIntValue()).getString());
                }
            }
        }
        return name.toString().toLowerCase(Locale.ROOT);
    }

    /** {@code lines} of a tooltip as one lower-case text, a line a line. */
    public static String tooltipText(List<Component> lines) {
        StringBuilder text = new StringBuilder();
        for (Component line : lines) {
            text.append(line.getString()).append('\n');
        }
        return text.toString().toLowerCase(Locale.ROOT);
    }

    /**
     * Whether {@code stack} is found by {@code search}: it matches every term of at least one of its groups.
     * {@code name} is its {@link #searchName}, {@code tooltip} its {@link #tooltipText} (needed only where
     * {@link Search#tooltip}).
     */
    public static boolean matches(ItemStack stack, String name, String tooltip, Search search) {
        for (List<Term> group : search.groups()) {
            if (group.stream().allMatch(term -> matches(stack, name, tooltip, term))) {
                return true;
            }
        }
        return search.groups().isEmpty();
    }

    private static boolean matches(ItemStack stack, String name, String tooltip, Term term) {
        String text = term.text();
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        boolean found = switch (term.kind()) {
            case '@' -> {
                String namespace = id.getNamespace();
                String modName = ModList.get().getModContainerById(namespace).map(c -> c.getModInfo().getDisplayName()).orElse(namespace);
                yield namespace.contains(text) || modName.toLowerCase(Locale.ROOT).contains(text);
            }
            case '#' -> stack.typeHolder().tags().anyMatch(key -> key.location().toString().contains(text));
            case '$' -> tooltip.contains(text);
            case '&' -> id.toString().contains(text);
            default -> name.contains(text) || id.getPath().contains(text);
        };
        return found != term.not();
    }

    /**
     * {@code n} as a slot shows a count, in Nookworks' Storage Barrel's way (its StorageMenu#shortCount): 999, 6.4K, 12K,
     * 1.2M, 34M, 1.0B, 12B - always rounded down, so the screen never shows more than is there (the user, 2026-11-06,
     * D02-6: the terminal wrote 1.2k and 1G beside the barrel's 1.2K and 1.0B). A network holds past the barrel's int.
     */
    public static String shortCount(long n) {
        if (n < 1_000) {
            return Long.toString(n);
        }
        String[] units = {"K", "M", "B", "T"};
        long scale = 1_000;
        for (String unit : units) {
            if (n < scale * 10) {
                long tenths = n / (scale / 10);
                return tenths / 10 + "." + tenths % 10 + unit;
            }
            if (n < scale * 1_000 || unit.equals("T")) {
                return n / scale + unit;
            }
            scale *= 1_000;
        }
        return Long.toString(n);
    }

}

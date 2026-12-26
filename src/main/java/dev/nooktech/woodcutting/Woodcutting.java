package dev.nooktech.woodcutting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * What the Woodcutter cuts wood into. It takes two kinds of wood, each set apart on its screen (the user, 2026-11-23:
 * 「原木がきたらこれを作る 板材が来たらこれを作る が別々に設定できて欲しい」): logs - logs, stems, woods and their
 * stripped forms, blocks of bamboo ({@link Side#LOG}) - and planks ({@link Side#PLANKS}).
 * <p>
 * Its rates are worth their wood (the user: 「基本的には材料に見合った成果物がでるようにしてくれ」, a little gain
 * allowed): each shape takes so many planks and gives so many ({@link Shape#taken}, {@link Shape#given}) - about
 * three quarters of what the crafting table asks, sticks counted in - and a log counts as the planks its recipe makes
 * (four; a block of bamboo two), rounded down. Stairs stay one for one and a slab two, the stonecutter's (the user,
 * 2026-11-22). A log's own shapes - stripped, its wood, planks, a shelf, Nookworks' support - are cut a log at a time,
 * each log into its own tree's: where two trees' logs make the same planks (another mod's cork oak, whose logs make
 * oak planks) what the planks are cut into is shared, and a log's wood, shelf and support are its own tree's - or,
 * of what its tree has none of, the planks' own mod's ({@link Tree}).
 * <p>
 * Nothing is listed by hand: what a wood is cut into is read off the game's crafting recipes and its wooden tags each
 * time the recipes load, so another mod's wood is cut as vanilla's is, and the furniture Nookworks makes of each wood
 * ({@link Shape#CHAIR} to {@link Shape#SUPPORT}) with it - told by Nookworks' tags of them, which an add-on that makes
 * that furniture of its own woods joins (Nook Endear's four woods; the user, 2026-12-24: it was told by Nookworks' name,
 * and theirs could not be cut). Held per recipe load ({@link #of}); a client is sent what can be made ({@link Made})
 * when a Woodcutter's screen opens - it has no crafting recipes to read - and on joining and on a reload, for JEI's
 * pages ({@link #told}).
 */
public final class Woodcutting {
    /** The two kinds of wood it takes, each with a setting of its own. */
    public enum Side {
        LOG, PLANKS;

        private static final Side[] VALUES = values();

        public static @Nullable Side byId(int id) {
            return id >= 0 && id < VALUES.length ? VALUES[id] : null;
        }

        /** Which kind {@code item} is: planks; a log, stem, wood, their stripped forms or a block of bamboo; else null. */
        public static @Nullable Side of(Item item) {
            Holder<Item> holder = BuiltInRegistries.ITEM.wrapAsHolder(item);
            if (holder.is(ItemTags.PLANKS)) {
                return PLANKS;
            }
            return holder.is(ItemTags.LOGS) || holder.is(ItemTags.BAMBOO_BLOCKS) ? LOG : null;
        }

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /** What it is set to as it comes: a log stripped, planks into slabs (the user, 2026-11-23). */
        public Shape standard() {
            return this == LOG ? Shape.STRIP : Shape.SLAB;
        }
    }

    /**
     * What wood is cut to, in the order the screen shows them; saved by name. A shape of {@code logOnly} is cut from a
     * log alone, a log at a time; the others from planks at {@code taken} planks for {@code given}, and from a log as the
     * planks it makes.
     */
    public enum Shape {
        STRIP(null, true, 1, 1), WOOD(null, true, 1, 1), STRIPPED_WOOD(null, true, 1, 1), PLANKS(ItemTags.PLANKS, true, 1, 1),
        STAIRS(ItemTags.WOODEN_STAIRS, false, 1, 1), SLAB(ItemTags.WOODEN_SLABS, false, 1, 2), FENCE(ItemTags.WOODEN_FENCES, false, 4, 3),
        FENCE_GATE(ItemTags.FENCE_GATES, false, 3, 1), DOOR(ItemTags.WOODEN_DOORS, false, 3, 2), TRAPDOOR(ItemTags.WOODEN_TRAPDOORS, false, 2, 1),
        PRESSURE_PLATE(ItemTags.WOODEN_PRESSURE_PLATES, false, 3, 2), BUTTON(ItemTags.WOODEN_BUTTONS, false, 1, 1), SIGN(ItemTags.SIGNS, false, 3, 2),
        SHELF(ItemTags.WOODEN_SHELVES, true, 1, 1), STICK(null, false, 1, 3),
        CHAIR(furniture("chairs"), false, 4, 1), STOOL(furniture("stools"), false, 3, 1), BENCH(furniture("benches"), false, 2, 1),
        DESK(furniture("desks"), false, 4, 1), SUPPORT(furniture("supports"), true, 1, 2);

        private static final Shape[] VALUES = values();
        private final @Nullable TagKey<Item> tag;
        private final boolean logOnly;
        private final int taken;
        private final int given;

        Shape(@Nullable TagKey<Item> tag, boolean logOnly, int taken, int given) {
            this.tag = tag;
            this.logOnly = logOnly;
            this.taken = taken;
            this.given = given;
        }

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /**
         * Nookworks' tag of a kind of furniture: what it makes of every wood, and what an add-on makes so of its own woods
         * and puts in the tag. Their rates are for Nookworks' recipes, which such an add-on's are made after.
         */
        private static TagKey<Item> furniture(String name) {
            return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("nookworks", name));
        }

        /** The tag a thing of this shape is told by; null for one told another way (a stripped log, a stick). */
        public @Nullable TagKey<Item> tag() {
            return this.tag;
        }

        public String translationKey() {
            return "gui.nooktech.woodcutter.shape." + this.key();
        }

        /** Whether it is cut from a log alone. */
        public boolean logOnly() {
            return this.logOnly;
        }

        /** How many planks a cut of it takes, from planks. */
        public int taken() {
            return this.taken;
        }

        /** How many a cut of it gives, from planks (from a log alone, for a log's own shapes). */
        public int given() {
            return this.given;
        }

        public static @Nullable Shape byId(int id) {
            return id >= 0 && id < VALUES.length ? VALUES[id] : null;
        }

        public static @Nullable Shape byKey(String key) {
            for (Shape shape : VALUES) {
                if (shape.key().equals(key)) {
                    return shape;
                }
            }
            return null;
        }

        /**
         * The shape of a piece cut from planks, by its wooden tag or, for furniture, Nookworks' tag of it; null for
         * anything else. Stairs and slabs of a block an axe digs count though the game leaves them out of its wooden
         * tags (bamboo mosaic's).
         */
        static @Nullable Shape of(Item made) {
            Holder<Item> holder = BuiltInRegistries.ITEM.wrapAsHolder(made);
            for (Shape shape : VALUES) {
                if (shape.tag != null && !shape.logOnly && holder.is(shape.tag)) {
                    return shape;
                }
            }
            if (made == Items.STICK) {
                return STICK;
            }
            if (made instanceof BlockItem block) {
                var state = block.getBlock().defaultBlockState();
                if (state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE)) {
                    return state.is(net.minecraft.tags.BlockTags.STAIRS) ? STAIRS : state.is(net.minecraft.tags.BlockTags.SLABS) ? SLAB : null;
                }
            }
            return null;
        }
    }

    /** One cut: {@code takes} of an {@code input} become {@code count} of {@code result}. */
    public record Cut(Item input, Item result, int takes, int count, Shape shape) {
        public ItemStack output() {
            return new ItemStack(this.result, this.count);
        }
    }

    /** A thing it can make from one kind of wood, and all it makes it from: a cell of the screen's list, sent to the client. */
    public record Made(Item result, Shape shape, Side side, int takes, int count, List<Item> inputs) {
        public static void write(RegistryFriendlyByteBuf buf, List<Made> all) {
            buf.writeVarInt(all.size());
            for (Made made : all) {
                buf.writeVarInt(BuiltInRegistries.ITEM.getId(made.result));
                buf.writeVarInt(made.shape.ordinal());
                buf.writeVarInt(made.side.ordinal());
                buf.writeVarInt(made.takes);
                buf.writeVarInt(made.count);
                buf.writeVarInt(made.inputs.size());
                made.inputs.forEach(input -> buf.writeVarInt(BuiltInRegistries.ITEM.getId(input)));
            }
        }

        public static List<Made> read(RegistryFriendlyByteBuf buf) {
            int size = buf.readVarInt();
            List<Made> all = new ArrayList<>(Math.min(size, 4096));
            for (int i = 0; i < size; i++) {
                Item result = BuiltInRegistries.ITEM.byId(buf.readVarInt());
                Shape shape = Shape.byId(buf.readVarInt());
                Side side = Side.byId(buf.readVarInt());
                int takes = buf.readVarInt();
                int count = buf.readVarInt();
                int inputs = buf.readVarInt();
                List<Item> from = new ArrayList<>(Math.min(inputs, 64));
                for (int j = 0; j < inputs; j++) {
                    from.add(BuiltInRegistries.ITEM.byId(buf.readVarInt()));
                }
                if (shape != null && side != null) {
                    all.add(new Made(result, shape, side, takes, count, List.copyOf(from)));
                }
            }
            return List.copyOf(all);
        }
    }

    /** Every cut there is: by what goes in, and as the list of what comes out ({@link #made}, in the screen's order). */
    public static final class Table {
        public static final Table EMPTY = new Table(List.of());
        private final Map<Item, List<Cut>> byInput = new HashMap<>();
        private final List<Made> made;

        Table(List<Cut> cuts) {
            Map<String, List<Cut>> byResult = new LinkedHashMap<>();
            for (Cut cut : cuts) {
                this.byInput.computeIfAbsent(cut.input, i -> new ArrayList<>()).add(cut);
                Side side = Side.of(cut.input);
                // a row a result, a kind of wood and a rate: a mod's second planks of another count gets a row of its own
                byResult.computeIfAbsent(side + "|" + BuiltInRegistries.ITEM.getId(cut.result) + "|" + cut.takes + "|" + cut.count,
                        i -> new ArrayList<>()).add(cut);
            }
            List<Made> all = new ArrayList<>();
            byResult.values().forEach(from -> {
                Cut first = from.get(0);
                all.add(new Made(first.result, first.shape, Side.of(first.input), first.takes, first.count, from.stream().map(Cut::input).toList()));
            });
            all.sort(Comparator.<Made>comparingInt(m -> m.side.ordinal()).thenComparingInt(m -> m.shape.ordinal())
                    .thenComparingInt(m -> BuiltInRegistries.ITEM.getId(m.result)));
            this.made = List.copyOf(all);
        }

        public List<Made> made() {
            return this.made;
        }

        public List<Cut> cuts(Item input) {
            return this.byInput.getOrDefault(input, List.of());
        }

        /**
         * The cut {@code input} gets with its kind set to {@code shape}, of any wood, or to {@code target} alone (which,
         * set, must be of that shape); null if it cannot become that.
         */
        public @Nullable Cut cut(Item input, Shape shape, @Nullable Item target) {
            for (Cut cut : this.cuts(input)) {
                if (cut.shape == shape && (target == null || cut.result == target)) {
                    return cut;
                }
            }
            return null;
        }
    }

    /** On a client: what the server it is on can cut, as it was last told (TecNetwork.Woodcuts); for JEI's pages. */
    private static volatile List<Made> told = List.of();

    public static void heard(List<Made> made) {
        told = made;
    }

    public static List<Made> told() {
        return told;
    }

    private static @Nullable RecipeMap readFrom;
    private static Table table = Table.EMPTY;

    /** The table of {@code server}'s recipes as they are now: read once a load. */
    public static synchronized Table of(MinecraftServer server) {
        RecipeMap recipes = server.getRecipeManager().recipeMap();
        if (recipes != readFrom) {
            table = read(server.getRecipeManager().getRecipes());
            readFrom = recipes;
        }
        return table;
    }

    /** A plain recipe of one wood: what it takes, how many of it ({@code count}), what it makes. */
    private record Plain(Ingredient wood, ItemStack result, boolean single, int count) {}

    /** A wood: its planks, what they are cut into, and the logs that make them, each of a {@link Tree}. */
    private static final class Family {
        final Item planks;
        /**
         * The planks each of its logs makes, by the recipe of one log that made the log one of its: a log four, a block
         * of bamboo two. Kept by the log: one figure for the planks, the first recipe's, had another mod's log of two
         * oak planks halve what an oak log is cut into, that recipe's name before vanilla's (2026-12-26).
         */
        final Map<Item, Integer> planksOf = new HashMap<>();
        final List<Item> logs = new ArrayList<>();
        final Map<Item, Tree> trees = new HashMap<>();
        final Map<Shape, Cut> pieces = new LinkedHashMap<>();
        /** The logs' own shapes any of its trees has, in the order they were found: the order they are listed in. */
        final List<Shape> logShapes = new ArrayList<>();

        Family(Item planks) {
            this.planks = planks;
        }

        void add(Item log, int planks) {
            this.logs.add(log);
            this.trees.put(log, new Tree());
            this.planksOf.put(log, planks);
        }

        /** Two of its logs are of one tree. */
        void tie(Item log, Item other) {
            Tree kept = this.trees.get(log);
            Tree gone = this.trees.get(other);
            if (kept != gone) {
                this.trees.replaceAll((item, tree) -> tree == gone ? kept : tree);
            }
        }

        /**
         * What {@code log} is cut into of one of a log's own shapes: its own tree's. A tree with none takes the one the
         * trees of the planks' own mod have - a log with no wood of its own that makes oak planks counts as oak,
         * whatever other wood makes them too - or, where those have none, the one the others have; null where there is
         * none, or two to choose between. Only trees whose logs make as many planks as {@code log} are asked: a log of
         * two oak planks cut to the oak's wood came out worth four, and to its shelf a whole log's (the self-review of
         * 2026-12-27).
         */
        @Nullable Item of(Item log, Function<Tree, @Nullable Item> what) {
            Item its = what.apply(this.trees.get(log));
            if (its != null) {
                return its;
            }
            Integer planks = this.planksOf.get(log);
            Set<Item> ofPlanksMod = new HashSet<>();
            Set<Item> ofAll = new HashSet<>();
            this.trees.forEach((item, tree) -> {
                Item has = what.apply(tree);
                if (has != null && this.planksOf.get(item).equals(planks)) {
                    ofAll.add(has);
                    if (own(this.planks, item)) {
                        ofPlanksMod.add(has);
                    }
                }
            });
            Set<Item> among = ofPlanksMod.isEmpty() ? ofAll : ofPlanksMod;
            return among.size() == 1 ? among.iterator().next() : null;
        }
    }

    /**
     * One tree among those whose logs make the same planks: its log, its wood and their stripped forms - tied by the
     * wood's recipe and by a stripped form's name, within one mod - and what is made of them alone. Each of vanilla's
     * woods is one tree. Another mod's log that makes vanilla's planks is a tree of its own beside vanilla's: Nook Cask & Cup's
     * cork oak makes oak planks, and an oak log cut to wood came out cork oak wood, whose recipe's name comes first
     * (found by Nookworks' session, 2026-12-26).
     */
    private static final class Tree {
        @Nullable Item wood;
        @Nullable Item strippedWood;
        final Map<Shape, Item> logShapes = new HashMap<>();
    }

    /**
     * The table of {@code recipes}; in the recipes' ids' order, so two recipes for one cut settle the same way each load.
     * Public for tests.
     */
    public static Table read(Iterable<RecipeHolder<?>> recipes) {
        List<RecipeHolder<?>> sorted = new ArrayList<>();
        recipes.forEach(sorted::add);
        sorted.sort(Comparator.comparing(holder -> holder.id().identifier()));
        List<Plain> plain = new ArrayList<>();
        for (RecipeHolder<?> holder : sorted) {
            Recipe<?> recipe = holder.value();
            if (!(recipe instanceof ShapedRecipe) && !(recipe instanceof ShapelessRecipe)) {
                continue;
            }
            ItemStack result = result(recipe);
            if (result.isEmpty()) {
                continue;
            }
            List<Ingredient> ingredients = recipe.placementInfo().ingredients();
            Ingredient wood = wood(ingredients, result.getItem() == Items.STICK);
            if (wood != null) {
                plain.add(new Plain(wood, result, wood.getSingleItem().isPresent() && ingredients.size() > 0, ingredients.size()));
            }
        }
        // the woods, by their planks: every log a planks recipe of one log makes them from (a log four, bamboo two)
        Map<Item, Family> byPlanks = new LinkedHashMap<>();
        Map<Item, Family> byLog = new HashMap<>();
        for (Plain recipe : plain) {
            Item made = recipe.result.getItem();
            // of one log only: another mod's recipe of four logs for sixteen planks read as sixteen to a log (the review
            // of 2026-12-05), its id before vanilla's
            if (!BuiltInRegistries.ITEM.wrapAsHolder(made).is(ItemTags.PLANKS) || recipe.count != 1) {
                continue;
            }
            recipe.wood.items().forEach(log -> {
                if (Side.of(log.value()) != Side.LOG || byLog.containsKey(log.value())) {
                    return;
                }
                Family family = byPlanks.computeIfAbsent(made, Family::new);
                family.add(log.value(), recipe.result.getCount());
                byLog.put(log.value(), family);
            });
        }
        // the trees of a wood: a log and the log of its own mod a recipe makes of it alone (its wood), a log and its
        // stripped form. A recipe that makes one mod's log of another's is none of a tree's: it would make two trees one
        for (Plain recipe : plain) {
            Item made = recipe.result.getItem();
            Item from = recipe.wood.getSingleItem().map(Holder::value).orElse(null);
            Family family = from == null ? null : byLog.get(from);
            if (family != null && made != from && byLog.get(made) == family && own(from, made)) {
                family.tie(from, made);
            }
        }
        for (Family family : byPlanks.values()) {
            for (Item log : family.logs) {
                Item strip = strippedOf(log);
                if (strip != null && byLog.get(strip) == family) {
                    family.tie(log, strip);
                }
            }
        }
        // a log's wood (four logs, three woods) and a stripped log's stripped wood
        for (Plain recipe : plain) {
            Item made = recipe.result.getItem();
            Item from = recipe.wood.getSingleItem().map(Holder::value).orElse(null);
            Family family = from == null ? null : byLog.get(from);
            if (family == null || Side.of(made) != Side.LOG || made == from) {
                continue;
            }
            Tree tree = family.trees.get(from);
            if (stripped(from)) {
                tree.strippedWood = tree.strippedWood == null ? made : tree.strippedWood;
            } else if (!stripped(made)) {
                tree.wood = tree.wood == null ? made : tree.wood;
            }
        }
        // what a log alone is cut into: a shelf, a support as Nookworks makes it - recipes of a stripped log of the wood
        for (Plain recipe : plain) {
            Item made = recipe.result.getItem();
            Item from = recipe.wood.getSingleItem().map(Holder::value).orElse(null);
            Family family = from == null ? null : byLog.get(from);
            if (family == null) {
                continue;
            }
            Holder<Item> holder = BuiltInRegistries.ITEM.wrapAsHolder(made);
            Shape shape = holder.is(ItemTags.WOODEN_SHELVES) ? Shape.SHELF : holder.is(Shape.SUPPORT.tag) ? Shape.SUPPORT : null;
            if (shape != null) {
                family.trees.get(from).logShapes.putIfAbsent(shape, made);
                if (!family.logShapes.contains(shape)) {
                    family.logShapes.add(shape);
                }
            }
        }
        // what planks are cut into: a recipe of one kind of thing, sticks aside, whose result is a piece of wood - from the
        // planks themselves, or from their slab (Nookworks' bench); sticks of any planks
        Map<Item, Item> slabOf = new HashMap<>();
        for (Plain recipe : plain) {
            if (Shape.of(recipe.result.getItem()) == Shape.SLAB) {
                recipe.wood.getSingleItem().ifPresent(p -> slabOf.putIfAbsent(recipe.result.getItem(), p.value()));
            }
        }
        Map<Family, Map<Shape, Boolean>> named = new HashMap<>();
        for (Plain recipe : plain) {
            Item made = recipe.result.getItem();
            Shape shape = Shape.of(made);
            if (shape == null || shape.logOnly) {
                continue;
            }
            recipe.wood.items().forEach(holder -> {
                Item from = holder.value();
                Item planks = BuiltInRegistries.ITEM.wrapAsHolder(from).is(ItemTags.PLANKS) ? from : slabOf.get(from);
                Family family = planks == null ? null : byPlanks.get(planks);
                if (family == null || made == planks) {
                    return;
                }
                Cut cut = new Cut(planks, made, shape.taken, shape.given, shape);
                Cut had = family.pieces.get(shape);
                boolean hadNamed = had != null && named.getOrDefault(family, Map.of()).getOrDefault(shape, false);
                // a recipe naming the planks before one naming a tag; of two as good, the one of the wood's own mod
                if (had == null || recipe.single && !hadNamed || recipe.single == hadNamed && own(planks, made) && !own(planks, had.result)) {
                    family.pieces.put(shape, cut);
                    named.computeIfAbsent(family, f -> new HashMap<>()).put(shape, recipe.single);
                }
            });
        }
        List<Cut> all = new ArrayList<>();
        for (Family family : byPlanks.values()) {
            all.addAll(family.pieces.values());
            for (Item log : family.logs) {
                boolean bare = stripped(log);
                Item strip = bare ? log : strippedOf(log);
                if (strip != null) {
                    all.add(new Cut(log, strip, 1, 1, Shape.STRIP));
                }
                Item treeWood = family.of(log, tree -> tree.wood);
                Item treeStrippedWood = family.of(log, tree -> tree.strippedWood);
                Item wood = bare ? treeStrippedWood : treeWood;
                if (log == treeWood || log == treeStrippedWood) {
                    wood = log;
                }
                if (wood != null) {
                    all.add(new Cut(log, wood, 1, 1, Shape.WOOD));
                }
                if (treeStrippedWood != null) {
                    all.add(new Cut(log, treeStrippedWood, 1, 1, Shape.STRIPPED_WOOD));
                }
                int planks = family.planksOf.get(log);
                all.add(new Cut(log, family.planks, 1, planks, Shape.PLANKS));
                for (Shape shape : family.logShapes) {
                    Item made = family.of(log, tree -> tree.logShapes.get(shape));
                    if (made != null) {
                        all.add(new Cut(log, made, shape.taken, shape.given, shape));
                    }
                }
                // the planks' pieces from the log, a log as the planks it makes, rounded down
                family.pieces.forEach((shape, cut) -> {
                    int count = planks * shape.given / shape.taken;
                    if (count > 0) {
                        all.add(new Cut(log, cut.result, 1, count, shape));
                    }
                });
            }
        }
        return new Table(all);
    }

    /** Whether a cut's result is of the same mod as what it is cut from. */
    private static boolean own(Item from, Item made) {
        return BuiltInRegistries.ITEM.getKey(from).getNamespace().equals(BuiltInRegistries.ITEM.getKey(made).getNamespace());
    }

    /** What a shaped or shapeless recipe makes, whatever is in the grid; empty for one that will not say. */
    private static ItemStack result(Recipe<?> recipe) {
        try {
            if (recipe instanceof ShapedRecipe shaped) {
                return shaped.assemble(CraftingInput.EMPTY);
            }
            return ((ShapelessRecipe) recipe).assemble(CraftingInput.EMPTY);
        } catch (RuntimeException e) {
            return ItemStack.EMPTY; // another mod's recipe that reads its grid
        }
    }

    /**
     * The one ingredient a recipe is made of, sticks aside (unless it makes sticks); null if it takes two kinds, or one
     * that is no plain list.
     */
    private static @Nullable Ingredient wood(List<Ingredient> ingredients, boolean makesSticks) {
        Ingredient wood = null;
        ItemStack stick = new ItemStack(Items.STICK);
        for (Ingredient ingredient : ingredients) {
            if (ingredient.isCustom()) {
                return null;
            }
            if (!makesSticks && ingredient.test(stick)) {
                continue;
            }
            if (wood != null && !wood.equals(ingredient)) {
                return null;
            }
            wood = ingredient;
        }
        return wood;
    }

    /** Whether a log is stripped already, by its name. */
    static boolean stripped(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath().startsWith("stripped_");
    }

    /**
     * The stripped form of a log by its name ({@code stripped_} in the same namespace), only to a log or a block of
     * bamboo; null for a thing with none.
     */
    static @Nullable Item strippedOf(Item item) {
        if (!(item instanceof BlockItem) || Side.of(item) != Side.LOG || stripped(item)) {
            return null;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        Identifier name = Identifier.fromNamespaceAndPath(id.getNamespace(), "stripped_" + id.getPath());
        return BuiltInRegistries.ITEM.getOptional(name).filter(BlockItem.class::isInstance).filter(made -> Side.of(made) == Side.LOG).orElse(null);
    }

    private Woodcutting() {}
}

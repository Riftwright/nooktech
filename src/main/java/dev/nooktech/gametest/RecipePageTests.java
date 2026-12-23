package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.compat.recipes.CraftingFills;
import dev.nooktech.compat.recipes.ProcessPages;
import dev.nooktech.compat.recipes.TecPages;
import dev.nooktech.compat.recipes.UpgradePages;
import dev.nooktech.compat.recipes.WirePages;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecItems;
import dev.nooktech.storage.StorageMenu;
import dev.nooktech.storage.StoragePayloads;
import dev.nooktech.storage.StorageSettings;
import dev.nooktech.storage.StorageTile;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * What the add-on tells a recipe viewer, checked where neither JEI nor REI is asked ({@code dev.nooktech.compat.recipes}):
 * every recipe of every page lies on its page, a machine's arrow opens its pages and the stations follow their parts, and
 * what a + over the Auto Crafter and over a Storage Terminal comes to.
 */
final class RecipePageTests {
    static void register() {
        test("recipe_pages_lay_every_recipe_out_on_its_page", 20, RecipePageTests::layouts);
        test("recipe_pages_a_machines_arrow_opens_its_pages", 20, RecipePageTests::arrows);
        test("recipe_pages_stations_follow_their_parts", 20, RecipePageTests::stations);
        test("recipe_pages_a_plus_sets_the_auto_crafters_pattern", 20, RecipePageTests::pattern);
        test("recipe_pages_a_plus_fills_a_terminals_grid_or_names_what_it_lacks", 20, RecipePageTests::storageFill);
    }

    /** A box on a page: a slot's frame, the arrow. */
    private record Box(String what, int x, int y, int width, int height) {
        boolean meets(Box other) {
            return this.x < other.x + other.width && other.x < this.x + this.width && this.y < other.y + other.height && other.y < this.y + this.height;
        }
    }

    /**
     * Every recipe of every process page, laid out as both viewers draw it: no slot empty, each on the page, none on
     * another or under the arrow (a result's large frame is 26 wide, the plain one 18, the arrow 24 by 17), the amounts
     * of its liquids written once for those in and once for those out; the Wire Drawer's drawings each of something
     * into something; and the upgrades' machines on their page, with room under them for its words.
     */
    static void layouts(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int recipes = 0;
        for (ProcessPages.Page page : ProcessPages.ALL) {
            List<ProcessPages.Recipe> shown = page.recipes().get();
            // the Woodcutter's cuts are read off the server's crafting recipes and told to each client (Woodcutting#told): none here
            if (shown.isEmpty() && page != ProcessPages.WOODCUTTING) {
                wrong.add(page.id() + ": no recipe, every part on");
            }
            for (ProcessPages.Recipe recipe : shown) {
                recipes++;
                String name = page.id().getPath() + " (" + recipe.outputs().stream().map(stack -> stack.getItem().toString()).toList() + ")";
                ProcessPages.Layout layout = ProcessPages.lay(page, recipe);
                List<Box> boxes = new ArrayList<>();
                boxes.add(new Box("the arrow", layout.arrowX(), layout.arrowY(), 24, 17));
                for (ProcessPages.Slot slot : layout.slots()) {
                    if (slot.liquid() == null ? slot.items().isEmpty() || slot.items().stream().anyMatch(ItemStack::isEmpty)
                            : slot.liquid().amount() <= 0 || !slot.items().isEmpty()) {
                        wrong.add(name + ": the slot at " + slot.x() + " shows nothing, or two kinds of thing");
                    }
                    // a slot's own frame on the page; a lone result's large one may stand in the page's margin, which both
                    // viewers leave round it (JEI's border, REI's five pixels)
                    int frame = slot.large() ? 5 : 1;
                    int margin = slot.large() ? 4 : 0;
                    if (slot.x() - frame < -margin || slot.x() + 16 + frame > ProcessPages.WIDTH + margin || slot.y() - frame < -margin
                            || slot.y() + 16 + frame > page.height() + margin) {
                        wrong.add(name + ": the slot at " + slot.x() + ", " + slot.y() + " is off the page");
                    }
                    boxes.add(new Box("the slot at " + slot.x(), slot.x() - frame, slot.y() - frame, 16 + 2 * frame, 16 + 2 * frame));
                }
                for (int a = 0; a < boxes.size(); a++) {
                    for (int b = a + 1; b < boxes.size(); b++) {
                        if (boxes.get(a).meets(boxes.get(b))) {
                            wrong.add(name + ": " + boxes.get(a).what() + " lies on " + boxes.get(b).what());
                        }
                    }
                }
                int runs = (recipe.liquidsIn().isEmpty() ? 0 : 1) + (recipe.liquidsOut().isEmpty() ? 0 : 1);
                if (layout.amounts().size() != runs || runs > 0 && !page.liquids()) {
                    wrong.add(name + ": " + layout.amounts().size() + " lines of amounts for " + runs + " runs of liquids, the page "
                            + (page.liquids() ? "with" : "without") + " room for them");
                }
                if (layout.ticks() <= 0 && layout.ticks() != ProcessPages.UNTIMED) {
                    wrong.add(name + ": its arrow takes " + layout.ticks() + " ticks");
                }
                // each liquid by itself: one with a bucket and a bottle would hide another with neither in a count of all
                for (List<ProcessPages.Liquid> run : List.of(recipe.liquidsIn(), recipe.liquidsOut())) {
                    for (ProcessPages.Liquid liquid : run) {
                        if (ProcessPages.heldBy(List.of(liquid)).isEmpty()) {
                            wrong.add(name + ": " + liquid.fluid() + " has neither a bucket nor a bottle to be found by");
                        }
                    }
                }
                if (layout.heldIn().size() != ProcessPages.heldBy(recipe.liquidsIn()).size()
                        || layout.heldOut().size() != ProcessPages.heldBy(recipe.liquidsOut()).size()) {
                    wrong.add(name + ": the buckets and bottles handed to a viewer are not its liquids'");
                }
            }
        }
        check(helper, recipes > 40, "the pages' recipes should be read: " + recipes);
        List<WirePages.Recipe> wires = WirePages.recipes();
        check(helper, !wires.isEmpty() && wires.stream().noneMatch(recipe -> recipe.input().isEmpty() || recipe.output().isEmpty()),
                "the Wire Drawer's drawings, each of something into something: " + wires);
        List<UpgradePages.Recipe> upgrades = UpgradePages.recipes();
        check(helper, !upgrades.isEmpty(), "the upgrades' pages");
        for (UpgradePages.Recipe recipe : upgrades) {
            String name = "upgrades (" + recipe.part().getItem() + ", " + recipe.machines().size() + " machines)";
            Set<Long> places = new HashSet<>();
            for (int i = 0; i < recipe.machines().size(); i++) {
                int x = recipe.machineX(i);
                int y = recipe.machineY(i);
                if (x < 1 || x + 17 > UpgradePages.WIDTH || y < 1 || !places.add(((long) x << 32) | y) || !recipe.part().isEmpty() && x < 19 && y < 19) {
                    wrong.add(name + ": machine " + i + " at " + x + ", " + y + " is off the page, or on another slot");
                }
            }
            // its words under its machines, on the page that shows them whole: room for a line each, and one more for the longer that breaks
            if (recipe.lines().isEmpty() || UpgradePages.TALL - recipe.textY() < 10 * (recipe.lines().size() + 1)) {
                wrong.add(name + ": " + recipe.lines().size() + " lines of words from " + recipe.textY() + " down");
            }
        }
        check(helper, wrong.isEmpty(), wrong.size() + " wrong on the recipe pages, such as " + wrong.stream().limit(10).toList());
        helper.succeed();
    }

    /**
     * A machine's arrow opens the recipe pages it works by, whichever viewer shows them (TecPages#arrowPages): each
     * layout with an arrow but for those with no pages; the Auto Crafter's the crafting pages, the Auto Brewer's the
     * brewing ones, the Electric Sifter's Nookworks' sifting, the Wire Drawer's and the Coke Oven's their own; and none
     * of a part the server has switched off.
     */
    static void arrows(GameTestHelper helper) {
        List<TecLayout> none = List.of(TecLayout.FISHING_MACHINE, TecLayout.ENCHANTER, TecLayout.ENCHANTMENT_EXTRACTOR, TecLayout.BLOCK_BREAKER,
                TecLayout.BLOCK_PLACER, TecLayout.POWERED_LOOM, TecLayout.WATER_PUMP);
        List<String> wrong = new ArrayList<>();
        for (Field field : TecLayout.class.getFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != TecLayout.class) {
                continue;
            }
            TecLayout layout;
            try {
                layout = (TecLayout) field.get(null);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
            boolean opens = TecPages.arrowPages(layout) != null;
            boolean arrow = layout.gauge() == TecLayout.Gauge.ARROW;
            if (opens != (arrow && !none.contains(layout))) {
                wrong.add(layout.name() + (opens ? " opens pages" : " opens none"));
            }
        }
        check(helper, wrong.isEmpty(), "each arrow opens its machine's pages: " + wrong);
        check(helper, TecPages.arrowPages(TecLayout.AUTO_CRAFTER) == TecPages.Other.CRAFTING
                && TecPages.arrowPages(TecLayout.AUTO_BREWER) == TecPages.Other.BREWING
                && TecPages.arrowPages(TecLayout.POWERED_SMITHING_TABLE) == TecPages.Other.SMITHING
                && TecPages.arrowPages(TecLayout.ELECTRIC_SIFTER) == TecPages.Other.SIFTING
                && TecPages.arrowPages(TecLayout.WIRE_DRAWER) == TecPages.Own.WIRE_DRAWING
                && TecPages.arrowPages(TecLayout.COKE_OVEN) == ProcessPages.COKE_OVEN,
                "the Auto Crafter's opens crafting, the Auto Brewer's brewing, the Powered Smithing Table's smithing, the Electric Sifter's "
                        + "sifting, the Wire Drawer's its drawings, the Coke Oven's its own");
        TecStartupConfig.followServer(Map.of(TecParts.STEELWORKS, false));
        try {
            check(helper, TecPages.arrowPages(TecLayout.COKE_OVEN) == null && TecPages.arrowPages(TecLayout.WIRE_DRAWER) != null,
                    "on a server without the steelworks the Coke Oven's opens nothing, the Wire Drawer's still its drawings");
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, TecPages.arrowPages(TecLayout.COKE_OVEN) == ProcessPages.COKE_OVEN, "and back in its own world, it does again");
        helper.succeed();
    }

    private record Station(TecPages.Opens page, Item machine) {}

    private static Set<Station> stationsNow() {
        Set<Station> stations = new HashSet<>();
        TecPages.stations((page, machine) -> stations.add(new Station(page, machine.asItem())));
        return stations;
    }

    /**
     * The machines that are stations of a page: every process page has one; the add-on's stand on Nookworks' sifting
     * pages and the game's own, Nookworks' Generator, Stirring Tank and Compressor on the add-on's; the Storage Terminal
     * is a crafting station of the storage part's; and a part the server has switched off has no station, and no recipe.
     */
    static void stations(GameTestHelper helper) {
        Set<Station> stations = stationsNow();
        List<String> bare = ProcessPages.ALL.stream().filter(page -> stations.stream().noneMatch(station -> station.page() == page))
                .map(page -> page.id().getPath()).toList();
        check(helper, bare.isEmpty(), "every page has a machine it is done at: " + bare);
        Map<TecPages.Opens, ItemLike> expected = Map.of(TecPages.Other.SIFTING, TecItems.ELECTRIC_SIFTER.get(),
                TecPages.Other.CRAFTING, TecItems.AUTO_CRAFTER.get(), TecPages.Other.BREWING, TecItems.AUTO_BREWER.get(),
                TecPages.Other.SMITHING, TecItems.POWERED_SMITHING_TABLE.get(), TecPages.Own.WIRE_DRAWING, TecItems.WIRE_DRAWER.get(),
                ProcessPages.DESULFURIZER, ModItems.GENERATOR.get(), ProcessPages.STIRRING, ModItems.STIRRING_TANK.get(),
                ProcessPages.PRESSING, ModRecycling.COMPRESSOR_ITEM.get());
        expected.forEach((page, machine) -> check(helper, stations.contains(new Station(page, machine.asItem())),
                machine.asItem() + " should be a station of " + page));
        Set<Station> storage = new HashSet<>();
        TecPages.storageStations((page, machine) -> storage.add(new Station(page, machine.asItem())));
        check(helper, storage.equals(Set.of(new Station(TecPages.Other.CRAFTING, TecItems.STORAGE_TERMINAL.get().asItem()))),
                "the Storage Terminal a crafting station: " + storage);
        TecStartupConfig.followServer(Map.of(TecParts.STEELWORKS, false));
        try {
            Set<Station> without = stationsNow();
            check(helper, without.stream().noneMatch(station -> station.page() == ProcessPages.COKE_OVEN || station.page() == ProcessPages.DESULFURIZER),
                    "the steelworks off, its pages have no station: " + without);
            check(helper, without.contains(new Station(TecPages.Own.WIRE_DRAWING, TecItems.WIRE_DRAWER.get().asItem())), "the Wire Drawer still has");
            check(helper, ProcessPages.COKE_OVEN.recipes().get().isEmpty() && !WirePages.recipes().isEmpty(), "and its pages no recipe");
        } finally {
            TecStartupConfig.followServer(null);
        }
        helper.succeed();
    }

    /**
     * A + on a crafting recipe over the Auto Crafter (CraftingFills#pattern): cell for cell; where a cell takes any of
     * several items, the one the player has, else one the machine's stock holds, else the one the viewer shows, else its
     * first; an empty cell empty, and a page of fewer cells set from the first on.
     */
    static void pattern(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SimpleContainer stock = new SimpleContainer(TecLayout.AUTO_CRAFTER.slotCount());
        AutoCrafterMenu menu = new AutoCrafterMenu(1, player.getInventory(), stock, new SimpleContainer(AutoCrafterBlockEntity.STOCK),
                new SimpleContainer(1), TecMachineMenu.clientData(), null, BlockPos.ZERO);
        player.getInventory().add(new ItemStack(Items.BIRCH_PLANKS, 3));
        stock.setItem(2, new ItemStack(Items.BLACKSTONE, 5));
        List<CraftingFills.Cell> page = List.of(
                new CraftingFills.Cell(List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS)), new ItemStack(Items.OAK_PLANKS)),
                new CraftingFills.Cell(List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.BLACKSTONE)), new ItemStack(Items.COBBLESTONE)),
                new CraftingFills.Cell(List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT)), new ItemStack(Items.GOLD_INGOT, 4)),
                new CraftingFills.Cell(List.of(new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.GOLD_INGOT)), null),
                CraftingFills.Cell.EMPTY,
                new CraftingFills.Cell(List.of(new ItemStack(Items.STICK, 2)), null));
        List<ItemStack> cells = CraftingFills.pattern(menu, page, player);
        List<Item> items = cells.stream().map(ItemStack::getItem).toList();
        check(helper, items.equals(List.of(Items.BIRCH_PLANKS, Items.BLACKSTONE, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.AIR, Items.STICK,
                Items.AIR, Items.AIR, Items.AIR)), "the planks in hand, the stone in stock, the ingot shown, the first, none, the stick: " + items);
        check(helper, cells.stream().allMatch(stack -> stack.isEmpty() || stack.getCount() == 1), "one of each: " + cells);
        helper.succeed();
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : text.getString();
    }

    /**
     * A + on a crafting recipe over a Storage Terminal (CraftingFills#storage): filled from what the list may take - a
     * cell that takes either of two items offered those there; refused, its cells named, when something is not there;
     * told that it is locked away when all it lacks is there but only in a locked container; the same with Shift; and
     * refused whole while the terminal does not work.
     */
    static void storageFill(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        StorageMenu menu = new StorageMenu(1, player.getInventory(), null, BlockPos.ZERO);
        ItemResource coal = ItemResource.of(Items.COAL);
        ItemResource stick = ItemResource.of(Items.STICK);
        ItemResource planks = ItemResource.of(Items.OAK_PLANKS);
        StorageTile open = new StorageTile(1, BlockPos.ZERO, Component.literal("a"), ItemResource.of(Items.CHEST), false, 27, 2, 9, false,
                StorageSettings.DEFAULT, 0, List.of(coal, stick), List.of(5L, 4L));
        StorageTile shut = new StorageTile(2, BlockPos.ZERO, Component.literal("b"), ItemResource.of(Items.CHEST), false, 27, 1, 7, false,
                new StorageSettings(true, 0, 0), 0, List.of(planks), List.of(7L));
        menu.view().apply(new StoragePayloads.Sync(1, StoragePayloads.WORKING, 0, false, List.of(1, 2), List.of(open, shut)));
        CraftingFills.Cell fuel = new CraftingFills.Cell(List.of(new ItemStack(Items.CHARCOAL), new ItemStack(Items.COAL)), null);
        CraftingFills.Cell rod = new CraftingFills.Cell(List.of(new ItemStack(Items.STICK)), null);
        CraftingFills.Cell none = CraftingFills.Cell.EMPTY;
        // a torch: coal or charcoal over a stick
        CraftingFills.Fill torch = CraftingFills.storage(menu, List.of(fuel, none, none, rod), false);
        check(helper, torch.refusal() == null && torch.missing().isEmpty() && torch.cells().size() == StorageMenu.GRID
                && torch.cells().get(0).equals(List.of(coal)) && torch.cells().get(3).equals(List.of(stick)) && torch.cells().get(1).isEmpty(),
                "a torch from the coal and the sticks there: " + torch);
        // an iron ingot is nowhere
        CraftingFills.Fill iron = CraftingFills.storage(menu, List.of(new CraftingFills.Cell(List.of(new ItemStack(Items.IRON_INGOT)), null), rod),
                false);
        check(helper, iron.refusal() != null && key(iron.refusal()).equals("gui.nooktech.storage.jei.missing") && iron.missing().equals(List.of(0)),
                "no iron: its cell named: " + iron);
        // planks are there, but only locked away
        CraftingFills.Fill table = CraftingFills.storage(menu, List.of(new CraftingFills.Cell(List.of(new ItemStack(Items.OAK_PLANKS)), null)),
                false);
        check(helper, table.refusal() != null && key(table.refusal()).equals("gui.nooktech.storage.jei.locked") && table.missing().equals(List.of(0)),
                "the planks locked away: said so: " + table);
        // five sticks asked of four: the cells in order have theirs, the fifth goes short and is the one named
        CraftingFills.Fill sticks = CraftingFills.storage(menu, List.of(rod, rod, rod, rod, rod), false);
        check(helper, sticks.refusal() != null && key(sticks.refusal()).equals("gui.nooktech.storage.jei.missing")
                && sticks.missing().equals(List.of(4)), "five sticks of four: the fifth cell named: " + sticks);
        // with Shift (as many sets as there are): what can be made once is filled from the same items, and what
        // cannot be made once is refused the same - more sets asked for make no cell less short
        CraftingFills.Fill many = CraftingFills.storage(menu, List.of(fuel, none, none, rod), true);
        check(helper, many.refusal() == null && many.missing().isEmpty() && many.cells().get(0).equals(List.of(coal))
                && many.cells().get(3).equals(List.of(stick)), "torches with Shift, from the same coal and sticks: " + many);
        CraftingFills.Fill manySticks = CraftingFills.storage(menu, List.of(rod, rod, rod, rod, rod), true);
        check(helper, manySticks.refusal() != null && manySticks.missing().equals(List.of(4)), "five sticks of four with Shift: " + manySticks);
        menu.view().apply(new StoragePayloads.Sync(1, StoragePayloads.NO_POWER, 0, false, List.of(1, 2), List.of(open, shut)));
        CraftingFills.Fill dark = CraftingFills.storage(menu, List.of(fuel, none, none, rod), false);
        check(helper, dark.refusal() != null && key(dark.refusal()).equals("gui.nooktech.storage.jei.no_power") && dark.missing().isEmpty(),
                "without power, refused whole: " + dark);
        helper.succeed();
    }

    private RecipePageTests() {}
}

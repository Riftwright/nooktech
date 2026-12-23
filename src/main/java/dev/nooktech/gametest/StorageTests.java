package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.client.storage.StorageList;
import dev.nooktech.client.storage.StorageScreen;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.storage.StorageCableBlock;
import dev.nooktech.storage.StorageMenu;
import dev.nooktech.storage.StorageNetwork;
import dev.nooktech.storage.StoragePayloads;
import dev.nooktech.storage.StorageSettings;
import dev.nooktech.storage.StorageTerminalBlockEntity;
import dev.nooktech.storage.StorageView;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * The storage network: what a terminal joins (containers touching its cables, a large chest once, an Ender Chest as the
 * viewer's own; never a machine; at most 128); where items put into its list go and come from (holding it already, then by
 * priority; never a locked one, unless it alone is chosen); the crafting grid refilled as a shift-click crafts, and filled
 * by JEI's +, with nothing made or lost; its grid given back when closed; nothing reached without power; its settings
 * kept through a save; the client's view of locked and chosen containers.
 */
final class StorageTests {
    static void register() {
        TecGameTests.test("storage_network_joins_containers_by_its_cables", 40, StorageTests::joins);
        TecGameTests.test("storage_cable_tells_whether_its_network_reaches_a_terminal", 20, StorageTests::reach);
        TecGameTests.test("storage_network_never_joins_machines", 20, StorageTests::machines);
        TecGameTests.test("storage_network_joins_at_most_128_containers", 60, StorageTests::cap);
        TecGameTests.test("storage_list_puts_where_held_then_by_priority_never_locked", 40, StorageTests::insert);
        TecGameTests.test("storage_list_takes_by_priority_never_locked_unless_chosen_alone", 40, StorageTests::extract);
        TecGameTests.test("storage_tile_takes_a_stack_dropped_on_it_even_locked", 40, StorageTests::dropOnTile);
        TecGameTests.test("storage_shift_crafting_refills_and_loses_nothing", 40, StorageTests::shiftCraft);
        TecGameTests.test("storage_jei_fill_takes_only_from_the_list_and_inventory", 40, StorageTests::fill);
        TecGameTests.test("storage_grid_goes_back_to_the_containers_when_closed", 40, StorageTests::closed);
        TecGameTests.test("storage_terminal_without_power_reaches_nothing", 40, StorageTests::unpowered);
        TecGameTests.test("storage_terminal_shows_the_draw_it_pays", StorageTests::drawShown);
        TecGameTests.test("storage_ender_chest_shows_the_viewers_own", 40, StorageTests::ender);
        TecGameTests.test("storage_grid_of_a_player_leaving_stays_out_of_their_ender_chest", 40, StorageTests::leaving);
        TecGameTests.test("storage_terminal_keeps_its_settings_through_a_save", 20, StorageTests::save);
        TecGameTests.test("storage_view_chooses_and_counts_as_the_screen_shows", 20, StorageTests::view);
        TecGameTests.test("storage_ctrl_q_on_the_result_throws_one_craft", 40, StorageTests::throwResult);
        TecGameTests.test("storage_keyed_chest_is_not_reached_into", 40, StorageTests::keyed);
        TecGameTests.test("storage_barrel_too_full_to_break_is_still_reached_into", 40, StorageTests::fullBarrel);
        TecGameTests.test("storage_trash_that_keeps_nothing_never_joins", 20, StorageTests::trash);
        TecGameTests.test("storage_search_finds_enchantments_tooltips_and_operators", 20, StorageTests::search);
        TecGameTests.test("storage_search_opens_empty_whatever_jei_searched_last", 20, StorageTests::searchOpensEmpty);
        TecGameTests.test("storage_cable_lies_along_its_item_frame", StorageTests::cableFramed);
        TecGameTests.test("storage_cable_plug_sits_flush_on_a_chest", 20, StorageTests::flush);
        TecGameTests.test("storage_settings_drawer_sets_its_slots_line_clear_of_the_icon", StorageTests::drawer);
        TecGameTests.test("storage_terminal_item_shows_its_screen_lit", StorageTests::itemScreen);
        TecGameTests.test("storage_terminal_reaching_ten_containers_earns_the_quest_books_judge", 40, StorageTests::ten);
    }

    /**
     * The Storage Terminal's item shows its screen lit (no renderer lights an item's overlay; the dark glass on the icon's
     * shaded face read as a dead screen): its model is the block's with the front from storage_terminal_front_item, which
     * is the block's front pixel for pixel but where the lit screen covers it, and there the screen.
     */
    static void itemScreen(GameTestHelper helper) {
        String parent = SteelTests.model("item/storage_terminal").get("parent").getAsString();
        check(helper, parent.equals("nooktech:block/storage_terminal_item"), "the terminal's item from its lit model: " + parent);
        JsonObject model = SteelTests.model("block/storage_terminal_item");
        check(helper, model.get("parent").getAsString().equals("nooktech:block/storage_terminal")
                && model.getAsJsonObject("textures").get("south").getAsString().equals("nooktech:block/storage_terminal_front_item"),
                "the lit model is the block's, its front the lit one: " + model);
        java.awt.image.BufferedImage front = SteelTests.image("/assets/nooktech/textures/block/storage_terminal_front.png");
        java.awt.image.BufferedImage screen = SteelTests.image("/assets/nooktech/textures/block/storage_terminal_screen.png");
        java.awt.image.BufferedImage item = SteelTests.image("/assets/nooktech/textures/block/storage_terminal_front_item.png");
        check(helper, front != null && screen != null && item != null, "the fronts and the screen are there");
        int lit = 0;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean shown = (screen.getRGB(x, y) >>> 24) == 255;
                lit += shown ? 1 : 0;
                check(helper, item.getRGB(x, y) == (shown ? screen : front).getRGB(x, y),
                        "the item's front at " + x + "," + y + " is the " + (shown ? "lit screen's" : "block's front's"));
            }
        }
        check(helper, lit >= 40, "the screen covers the glass: " + lit + " pixels");
        helper.succeed();
    }

    private static final BlockPos TERMINAL = new BlockPos(1, 1, 3);

    /** A powered terminal at {@link #TERMINAL} with a run of cable east of it to x {@code to}. */
    private static StorageTerminalBlockEntity terminal(GameTestHelper helper, int to) {
        helper.setBlock(TERMINAL, TecBlocks.STORAGE_TERMINAL.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        StorageTerminalBlockEntity terminal = helper.getBlockEntity(TERMINAL, StorageTerminalBlockEntity.class);
        terminal.energy().set((int) terminal.energy().getCapacityAsLong());
        for (int x = 2; x <= to; x++) {
            cable(helper, new BlockPos(x, 1, 3));
        }
        return terminal;
    }

    private static void cable(GameTestHelper helper, BlockPos pos) {
        place(helper, pos, TecBlocks.STORAGE_CABLE.get().defaultBlockState());
    }

    /** A chest at {@code pos} holding {@code stacks}; cables beside it are told. */
    private static Container chest(GameTestHelper helper, BlockPos pos, ItemStack... stacks) {
        helper.setBlock(pos, Blocks.CHEST);
        Container chest = helper.getBlockEntity(pos, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        for (int i = 0; i < stacks.length; i++) {
            chest.setItem(i, stacks[i]);
        }
        return chest;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return TecGameTests.serverPlayer(helper);
    }

    /** The terminal's screen as the server keeps it, open for {@code player}, the network walked. */
    private static StorageMenu menu(GameTestHelper helper, StorageTerminalBlockEntity terminal, Player player) {
        StorageMenu menu = new StorageMenu(1, player.getInventory(), terminal, terminal.getBlockPos());
        menu.refresh();
        return menu;
    }

    private static int id(GameTestHelper helper, StorageMenu menu, BlockPos pos) {
        return menu.idOf(helper.absolutePos(pos).asLong());
    }

    private static void choose(StorageMenu menu, Player player, int... ids) {
        menu.act(player, new StoragePayloads.Action(menu.containerId, StorageMenu.CHOOSE, 0, 0, ItemResource.EMPTY,
                java.util.Arrays.stream(ids).boxed().toList()));
    }

    private static void settings(StorageTerminalBlockEntity terminal, GameTestHelper helper, BlockPos pos, StorageSettings settings) {
        terminal.setSettings(helper.absolutePos(pos).asLong(), settings);
    }

    // ---- the network

    static void joins(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 5);
        chest(helper, new BlockPos(2, 2, 3));                      // on the cable
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.BARREL);   // at its end
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.SHULKER_BOX); // on the terminal itself
        // a large chest whose two halves both touch the cable: one container
        BlockState left = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT);
        helper.setBlock(new BlockPos(3, 1, 2), left);
        helper.setBlock(new BlockPos(4, 1, 2), left.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        helper.setBlock(new BlockPos(5, 1, 5), Blocks.CHEST);     // touching nothing of the network
        helper.runAfterDelay(2, () -> {
            StorageNetwork.Scan scan = StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL));
            check(helper, scan.members().size() == 4, "a chest, a barrel, a shulker box and one large chest: " + scan.members());
            BlockState cable = helper.getBlockState(new BlockPos(5, 1, 3));
            check(helper, cable.getValue(StorageCableBlock.SIDES.get(Direction.EAST)) == StorageCableBlock.Side.PLUG
                    && cable.getValue(StorageCableBlock.SIDES.get(Direction.WEST)) == StorageCableBlock.Side.CABLE, "the cable's end plugs into the barrel: " + cable);
            // cut by a wrench, the barrel leaves the network
            StorageCableBlock.cut(helper.getLevel(), helper.absolutePos(new BlockPos(5, 1, 3)), Direction.EAST, true);
            int cut = StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL)).members().size();
            check(helper, cut == 3, "cut from the cable, the barrel leaves: " + cut);
            StorageCableBlock.cut(helper.getLevel(), helper.absolutePos(new BlockPos(5, 1, 3)), Direction.EAST, false);
            // a cable between two others cut: the far side is lost
            StorageCableBlock.cut(helper.getLevel(), helper.absolutePos(new BlockPos(3, 1, 3)), Direction.EAST, true);
            check(helper, helper.getBlockState(new BlockPos(4, 1, 3)).getValue(StorageCableBlock.SIDES.get(Direction.WEST)) == StorageCableBlock.Side.CUT,
                    "the cable on the other side is cut with it");
            int split = StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL)).members().size();
            check(helper, split == 3, "the barrel beyond a cut run is lost, the large chest still touches the near side: " + split);
            helper.succeed();
        });
    }

    /**
     * A cable looked at (Jade's line, StorageNetwork#reach; the user, 2026-12-22): a chest and a barrel joined by cables
     * alone reach no terminal; with a terminal set on the run - without power too: it is what was missing - the cable
     * says so and counts the two; a cable of another run still reaches none. A chest of loot not yet rolled is counted
     * without rolling it (the review of 2026-12-22: the walk's probe for a trash can rolled it, for a cable only looked at).
     */
    static void reach(GameTestHelper helper) {
        for (int x = 2; x <= 5; x++) {
            cable(helper, new BlockPos(x, 1, 3));
        }
        chest(helper, new BlockPos(2, 2, 3));
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.BARREL);
        cable(helper, new BlockPos(4, 1, 6));
        helper.runAfterDelay(2, () -> {
            BlockPos middle = helper.absolutePos(new BlockPos(4, 1, 3));
            StorageNetwork.Reach alone = StorageNetwork.reach(helper.getLevel(), middle);
            check(helper, !alone.terminal() && alone.containers() == 2 && alone.whole() && alone.sure(), "cables and two containers, no terminal: " + alone);
            check(helper, !new StorageNetwork.Reach(false, 2, false).sure() && new StorageNetwork.Reach(true, 2, false).sure(),
                    "a walk that saw no terminal and not all of the network says nothing; one that saw a terminal does");
            helper.setBlock(TERMINAL, TecBlocks.STORAGE_TERMINAL.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
            helper.runAfterDelay(2, () -> {
                StorageNetwork.Reach joined = StorageNetwork.reach(helper.getLevel(), middle);
                check(helper, joined.terminal() && joined.containers() == 2, "a terminal set at the run's end: reached, two containers: " + joined);
                check(helper, StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL)).members().size() == 2, "as the terminal's own walk finds");
                StorageNetwork.Reach other = StorageNetwork.reach(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 6)));
                check(helper, !other.terminal() && other.containers() == 0, "a cable of another run reaches none: " + other);
                // a chest whose loot is not rolled is counted and left as it is: looking at a cable opens no chest
                BlockPos loot = new BlockPos(4, 2, 6);
                helper.setBlock(loot, Blocks.CHEST);
                net.minecraft.world.level.block.entity.ChestBlockEntity unopened = helper.getBlockEntity(loot, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
                unopened.setLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.SIMPLE_DUNGEON, 7L);
                helper.runAfterDelay(2, () -> {
                    StorageNetwork.Reach beside = StorageNetwork.reach(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 6)));
                    check(helper, beside.containers() == 1 && unopened.getLootTable() != null, "a chest of loot not yet rolled is counted and not rolled: "
                            + beside + ", " + unopened.getLootTable());
                    helper.succeed();
                });
            });
        });
    }

    static void machines(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = new BlockPos(3, 1, 3);
        record Case(BlockState state, boolean storage) {}
        List<Case> cases = List.of(new Case(Blocks.CHEST.defaultBlockState(), true), new Case(Blocks.BARREL.defaultBlockState(), true),
                new Case(Blocks.SHULKER_BOX.defaultBlockState(), true), new Case(Blocks.ENDER_CHEST.defaultBlockState(), true),
                new Case(Blocks.FURNACE.defaultBlockState(), false), new Case(Blocks.HOPPER.defaultBlockState(), false),
                new Case(Blocks.DROPPER.defaultBlockState(), false), new Case(Blocks.BREWING_STAND.defaultBlockState(), false),
                new Case(Blocks.CRAFTER.defaultBlockState(), false), new Case(TecBlocks.ELECTRIC_SIFTER.get().defaultBlockState(), false),
                new Case(TecBlocks.AUTO_CRAFTER.get().defaultBlockState(), false),
                new Case(dev.nookworks.registry.ModBlocks.CRATE.get().defaultBlockState(), true));
        for (Case each : cases) {
            helper.setBlock(at, each.state());
            boolean storage = StorageNetwork.isStorage(level, helper.absolutePos(at), level.getBlockState(helper.absolutePos(at)), Direction.UP);
            check(helper, storage == each.storage(), each.state().getBlock() + (each.storage() ? " should" : " should not") + " join a network");
        }
        helper.succeed();
    }

    /** Four planes of barrels between three of cable: 250 containers, of which the network joins the 128 nearest. */
    static void cap(GameTestHelper helper) {
        for (int x : new int[] {0, 2, 4, 6}) {
            for (int y = 1; y <= 9; y++) {
                for (int z = 0; z <= 6; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.BARREL);
                }
            }
        }
        // the cable planes joined across the barrels at their foot
        helper.setBlock(new BlockPos(1, 1, 0), TecBlocks.STORAGE_TERMINAL.get().defaultBlockState());
        StorageTerminalBlockEntity terminal = helper.getBlockEntity(new BlockPos(1, 1, 0), StorageTerminalBlockEntity.class);
        terminal.energy().set((int) terminal.energy().getCapacityAsLong());
        cable(helper, new BlockPos(2, 1, 0));
        cable(helper, new BlockPos(4, 1, 0));
        for (int x : new int[] {1, 3, 5}) {
            for (int y = 1; y <= 9; y++) {
                for (int z = 0; z <= 6; z++) {
                    if (x != 1 || y != 1 || z != 0) {
                        cable(helper, new BlockPos(x, y, z));
                    }
                }
            }
        }
        helper.runAfterDelay(2, () -> {
            StorageNetwork.Scan scan = StorageNetwork.scan(helper.getLevel(), terminal.getBlockPos());
            check(helper, scan.members().size() == StorageNetwork.MAX_CONTAINERS, "it joins 128: " + scan.members().size());
            check(helper, scan.leftOut() == 250 - StorageNetwork.MAX_CONTAINERS, "and says how many it left out: " + scan.leftOut());
            BlockPos nearest = helper.absolutePos(new BlockPos(0, 1, 0));
            check(helper, scan.members().stream().anyMatch(member -> member.pos().equals(nearest)), "the nearest among them");
            helper.succeed();
        });
    }

    // ---- routing

    static void insert(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 5);
        BlockPos a = new BlockPos(2, 2, 3);
        BlockPos b = new BlockPos(3, 2, 3);
        BlockPos c = new BlockPos(4, 2, 3);
        BlockPos d = new BlockPos(5, 2, 3);
        Container chestA = chest(helper, a);
        Container chestB = chest(helper, b, new ItemStack(Items.DIRT, 1));
        Container chestC = chest(helper, c);
        Container chestD = chest(helper, d);
        settings(terminal, helper, c, new StorageSettings(true, 10, 0));
        settings(terminal, helper, d, new StorageSettings(false, 5, 0));
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            menu.setCarried(new ItemStack(Items.DIRT, 20));
            menu.put(StorageMenu.LIST, false);
            check(helper, countIn(chestD, Items.DIRT) == 20 && countIn(chestB, Items.DIRT) == 1 && menu.getCarried().isEmpty(),
                    "priority first: the highest takes it, though a lower one holds dirt already");
            settings(terminal, helper, d, StorageSettings.DEFAULT);
            menu.setCarried(new ItemStack(Items.DIRT, 7));
            menu.put(StorageMenu.LIST, true);
            check(helper, countIn(chestB, Items.DIRT) == 2 && countIn(chestA, Items.DIRT) == 0 && menu.getCarried().getCount() == 6,
                    "within one priority, where it is already, before the empty one nearer: one by a right-click");
            menu.put(StorageMenu.LIST, false);
            check(helper, countIn(chestB, Items.DIRT) == 8 && countIn(chestC, Items.DIRT) == 0, "never into the locked one, whatever its priority");
            // a full network keeps what does not fit in the hand
            for (int i = 0; i < 27; i++) {
                for (Container chest : List.of(chestA, chestB, chestD)) {
                    chest.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
                }
            }
            menu.setCarried(new ItemStack(Items.GOLD_INGOT, 7));
            menu.put(StorageMenu.LIST, false);
            check(helper, menu.getCarried().getCount() == 7 && countIn(chestC, Items.GOLD_INGOT) == 0, "with only the locked one left, it stays in the hand");
            helper.succeed();
        });
    }

    /** Ctrl+Q on the result throws one craft, refilled once, not the network. */
    static void throwResult(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 3);
        Container chest = chest(helper, new BlockPos(2, 2, 3), new ItemStack(Items.OAK_PLANKS, 20));
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            menu.grid().setItem(0, new ItemStack(Items.OAK_PLANKS, 1));
            menu.grid().setItem(3, new ItemStack(Items.OAK_PLANKS, 1));
            menu.clicked(StorageMenu.RESULT_SLOT, 1, ContainerInput.THROW, player);
            check(helper, countIn(chest, Items.OAK_PLANKS) == 18 && menu.result().is(Items.STICK),
                    "one craft thrown, its cells refilled once: " + countIn(chest, Items.OAK_PLANKS) + " planks left");
            helper.succeed();
        });
    }

    /** A chest locked by a key the player does not hold: shown, its contents untold, never reached into. */
    static void keyed(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 3);
        BlockPos at = new BlockPos(2, 2, 3);
        Container chest = chest(helper, at, new ItemStack(Items.EMERALD, 9));
        try {
            net.minecraft.nbt.CompoundTag tag = net.minecraft.nbt.TagParser.parseCompoundFully("{lock:{items:\"minecraft:diamond\"}}");
            helper.getBlockEntity(at, net.minecraft.world.level.block.entity.ChestBlockEntity.class).loadWithComponents(
                    net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
        } catch (Exception e) {
            throw helper.assertionException(net.minecraft.network.chat.Component.literal("could not lock the chest: " + e));
        }
        chest.setItem(0, new ItemStack(Items.EMERALD, 9));
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            menu.take(player, ItemResource.of(Items.EMERALD), StorageMenu.TAKE_STACK);
            check(helper, menu.getCarried().isEmpty() && countIn(chest, Items.EMERALD) == 9, "a keyed chest is not reached into");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
            menu.refresh();
            menu.take(player, ItemResource.of(Items.EMERALD), StorageMenu.TAKE_STACK);
            check(helper, menu.getCarried().getCount() == 9, "holding its key, it is");
            helper.succeed();
        });
    }

    /**
     * A Netherite Storage Barrel holding 300 stacks, more than Nookworks lets a hand break (256 by default), beside an
     * owned terminal's cable: the terminal reaches into it, as no claim keeps it out; and the barrel is still not to be
     * broken, asked as anyone would ask.
     */
    static void fullBarrel(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 3);
        terminal.setOwner(java.util.UUID.randomUUID());
        BlockPos at = new BlockPos(2, 2, 3);
        helper.setBlock(at, dev.nookworks.registry.ModBlocks.NETHERITE_STORAGE.get());
        dev.nookworks.storage.StorageBlockEntity barrel = helper.getBlockEntity(at, dev.nookworks.storage.StorageBlockEntity.class);
        try (net.neoforged.neoforge.transfer.transaction.Transaction transaction = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            barrel.inventory().insert(ItemResource.of(Items.COBBLESTONE), 64 * 300, transaction);
            transaction.commit();
        }
        check(helper, barrel.tooFullToBreak(), "the barrel is too full to break by hand: " + barrel.stacksToSpill() + " stacks");
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            menu.take(player, ItemResource.of(Items.COBBLESTONE), StorageMenu.TAKE_STACK);
            check(helper, menu.getCarried().is(Items.COBBLESTONE) && menu.getCarried().getCount() == 64,
                    "the terminal takes out of it, no claim keeping it out: " + menu.getCarried());
            check(helper, !dev.nookworks.feature.Permission.mayBreak(helper.getLevel(), helper.absolutePos(at), player),
                    "and it is still not to be broken");
            helper.succeed();
        });
    }

    static void extract(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 5);
        BlockPos a = new BlockPos(2, 2, 3);
        BlockPos b = new BlockPos(3, 2, 3);
        BlockPos c = new BlockPos(4, 2, 3);
        Container chestA = chest(helper, a, new ItemStack(Items.IRON_INGOT, 10));
        Container chestB = chest(helper, b, new ItemStack(Items.IRON_INGOT, 10));
        Container chestC = chest(helper, c, new ItemStack(Items.IRON_INGOT, 10));
        settings(terminal, helper, b, new StorageSettings(false, 0, 3));
        settings(terminal, helper, c, new StorageSettings(true, 0, 9));
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            ItemResource iron = ItemResource.of(Items.IRON_INGOT);
            menu.take(player, iron, StorageMenu.TAKE_HALF);
            check(helper, menu.getCarried().getCount() == 10 && countIn(chestB, Items.IRON_INGOT) == 0 && countIn(chestA, Items.IRON_INGOT) == 10,
                    "half of the twenty it may take, from the highest priority first: " + menu.getCarried());
            menu.setCarried(ItemStack.EMPTY);
            menu.take(player, iron, StorageMenu.TAKE_STACK);
            check(helper, menu.getCarried().getCount() == 10 && countIn(chestC, Items.IRON_INGOT) == 10, "the locked one's are never taken");
            menu.setCarried(ItemStack.EMPTY);
            choose(menu, player, id(helper, menu, c));
            menu.take(player, iron, StorageMenu.TAKE_TO_INVENTORY);
            check(helper, countIn(chestC, Items.IRON_INGOT) == 0 && player.getInventory().countItem(Items.IRON_INGOT) == 10,
                    "chosen alone, the locked one is reached into, straight into the inventory");
            helper.succeed();
        });
    }

    static void dropOnTile(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 3);
        BlockPos a = new BlockPos(2, 2, 3);
        BlockPos b = new BlockPos(3, 2, 3);
        Container chestA = chest(helper, a, new ItemStack(Items.DIRT, 1));
        Container chestB = chest(helper, b);
        settings(terminal, helper, b, new StorageSettings(true, 0, 0));
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            menu.setCarried(new ItemStack(Items.DIRT, 12));
            menu.put(id(helper, menu, b), false);
            check(helper, countIn(chestB, Items.DIRT) == 12 && countIn(chestA, Items.DIRT) == 1 && menu.getCarried().isEmpty(),
                    "dropped on a tile it goes into that one, locked or not");
            // shift-clicked from the inventory: into the list by its routing
            player.getInventory().setItem(9, new ItemStack(Items.DIRT, 30));
            int slot = StorageMenu.INVENTORY_START; // the inventory's first row starts at its slot 9
            menu.clicked(slot, 0, ContainerInput.QUICK_MOVE, player);
            check(helper, countIn(chestA, Items.DIRT) == 31 && player.getInventory().getItem(9).isEmpty(),
                    "shift-clicked from the inventory into the list: " + countIn(chestA, Items.DIRT));
            helper.succeed();
        });
    }

    // ---- crafting

    private static int total(Container container, Item item) {
        return countIn(container, item);
    }

    /**
     * A shift-click on the result crafts as long as the containers refill the grid, nothing made or lost; a craft taken at
     * a terminal reaching its containers earns the quest book's judge, not before.
     */
    static void shiftCraft(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 3);
        Container chest = chest(helper, new BlockPos(2, 2, 3), new ItemStack(Items.OAK_PLANKS, 20));
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            menu.grid().setItem(0, new ItemStack(Items.OAK_PLANKS, 1));
            menu.grid().setItem(3, new ItemStack(Items.OAK_PLANKS, 1));
            check(helper, menu.result().is(Items.STICK) && menu.result().getCount() == 4, "two planks make four sticks: " + menu.result());
            check(helper, !TecGameTests.earned(helper, player, TecTriggers.TERMINAL_CRAFTED), "nothing crafted yet, nothing earned");
            menu.clicked(StorageMenu.RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, player);
            int sticks = player.getInventory().countItem(Items.STICK);
            int planksLeft = total(chest, Items.OAK_PLANKS) + menu.grid().getItem(0).getCount() + menu.grid().getItem(3).getCount();
            check(helper, sticks == 44 && planksLeft == 0, "every plank made into sticks, none lost or doubled: " + sticks + " sticks, "
                    + planksLeft + " planks left");
            check(helper, TecGameTests.earned(helper, player, TecTriggers.TERMINAL_CRAFTED), "crafted at a terminal reaching its chest: the quest book's judge");
            helper.succeed();
        });
    }

    /**
     * A terminal opened that reaches ten containers earns its player the quest book's judge; nine, nothing: barrels round
     * a run of three cables, then a tenth at its end, the screen walking the network again.
     */
    static void ten(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 4);
        for (int x = 2; x <= 4; x++) {
            for (BlockPos at : List.of(new BlockPos(x, 1, 2), new BlockPos(x, 1, 4), new BlockPos(x, 2, 3))) {
                helper.setBlock(at, Blocks.BARREL);
            }
        }
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            check(helper, menu.members().size() == 9, "nine barrels on its cables: " + menu.members().size());
            check(helper, TecGameTests.earned(helper, player, TecTriggers.TERMINAL_JOINED) && !TecGameTests.earned(helper, player, TecTriggers.TERMINAL_TEN),
                    "nine containers reached: Everything in Its Place, not the ten's judge");
            helper.setBlock(new BlockPos(5, 1, 3), Blocks.BARREL);
            helper.runAfterDelay(2, () -> {
                menu.refresh();
                check(helper, menu.members().size() == 10, "a tenth at the run's end: " + menu.members().size());
                check(helper, TecGameTests.earned(helper, player, TecTriggers.TERMINAL_TEN), "ten containers reached earn the quest book's judge");
                helper.succeed();
            });
        });
    }

    static void fill(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 4);
        BlockPos a = new BlockPos(2, 2, 3);
        BlockPos locked = new BlockPos(3, 2, 3);
        Container chestA = chest(helper, a, new ItemStack(Items.COBBLESTONE, 10));
        Container chestL = chest(helper, locked, new ItemStack(Items.COBBLESTONE, 64));
        settings(terminal, helper, locked, new StorageSettings(true, 0, 0));
        ServerPlayer player = player(helper);
        player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 3));
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            // a furnace: eight cobblestone round an empty middle
            List<ItemResource> cobble = List.of(ItemResource.of(Items.COBBLESTONE));
            List<List<ItemResource>> furnace = List.of(cobble, cobble, cobble, cobble, List.of(), cobble, cobble, cobble, cobble);
            menu.fill(player, furnace, false);
            check(helper, menu.result().is(Items.FURNACE), "one set fills the grid: " + menu.result());
            check(helper, countIn(chestA, Items.COBBLESTONE) == 2 && countIn(chestL, Items.COBBLESTONE) == 64
                    && player.getInventory().countItem(Items.COBBLESTONE) == 3, "from the list first, never the locked one");
            menu.fill(player, furnace, true);
            int inGrid = 0;
            for (int i = 0; i < StorageMenu.GRID; i++) {
                inGrid += menu.grid().getItem(i).getCount();
            }
            check(helper, inGrid == 8 && countIn(chestA, Items.COBBLESTONE) + player.getInventory().countItem(Items.COBBLESTONE) == 5,
                    "with Shift as many whole sets as there are: the grid emptied back, then one set (13 of them, 8 to a set): " + inGrid);
            helper.succeed();
        });
    }

    static void closed(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 3);
        Container chest = chest(helper, new BlockPos(2, 2, 3));
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            menu.grid().setItem(4, new ItemStack(Items.DIAMOND, 3));
            menu.removed(player);
            check(helper, countIn(chest, Items.DIAMOND) == 3 && menu.grid().isEmpty(), "closed, its grid goes back into the containers");
            helper.succeed();
        });
    }

    static void unpowered(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 3);
        terminal.energy().set(0);
        Container chest = chest(helper, new BlockPos(2, 2, 3), new ItemStack(Items.EMERALD, 5));
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            check(helper, !terminal.powered() && menu.members().isEmpty(), "without power it reaches no container");
            check(helper, !TecGameTests.earned(helper, player, TecTriggers.TERMINAL_JOINED), "opened so, it earns nothing");
            menu.take(player, ItemResource.of(Items.EMERALD), StorageMenu.TAKE_STACK);
            check(helper, menu.getCarried().isEmpty() && countIn(chest, Items.EMERALD) == 5, "and takes nothing");
            terminal.energy().set(1000);
            helper.runAfterDelay(2, () -> {
                int before = terminal.energyStored();
                helper.runAfterDelay(10, () -> {
                    check(helper, terminal.powered() && before - terminal.energyStored() >= 10 * StorageTerminalBlockEntity.DRAW,
                            "with power it draws its " + StorageTerminalBlockEntity.DRAW + " FE a tick: " + (before - terminal.energyStored()));
                    menu.refresh();
                    check(helper, !menu.members().isEmpty() && TecGameTests.earned(helper, player, TecTriggers.TERMINAL_JOINED),
                            "open with power, it reaches the chest: Everything in Its Place");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A player leaving the game with the terminal open: their grid goes into the world's containers, not into their Ender
     * Chest - they were saved before their screen closed, and what went into it then was lost. With no world container,
     * it is dropped, as vanilla drops a leaving player's crafting grid.
     */
    static void leaving(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 3);
        helper.setBlock(new BlockPos(2, 2, 3), Blocks.ENDER_CHEST);
        ServerPlayer player = player(helper);
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            menu.grid().setItem(4, new ItemStack(Items.DIAMOND, 3));
            player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5))); // by the terminal, where it drops
            player.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_WITH_PLAYER);
            menu.removed(player);
            int lying = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    helper.getBounds().inflate(4),
                    e -> e.getItem().is(Items.DIAMOND)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            check(helper, player.getEnderChestInventory().countItem(Items.DIAMOND) == 0, "nothing into the leaving player's Ender Chest");
            check(helper, lying == 3 && menu.grid().isEmpty(), "the grid dropped instead: " + lying);
            helper.succeed();
        });
    }

    static void ender(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 3);
        helper.setBlock(new BlockPos(2, 2, 3), Blocks.ENDER_CHEST);
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.ENDER_CHEST); // a second: the same inventory, once
        ServerPlayer player = player(helper);
        player.getEnderChestInventory().setItem(0, new ItemStack(Items.ENDER_PEARL, 6));
        helper.runAfterDelay(2, () -> {
            StorageMenu menu = menu(helper, terminal, player);
            check(helper, menu.members().size() == 1 && menu.members().get(0).ender(), "two Ender Chests are one: " + menu.members());
            menu.take(player, ItemResource.of(Items.ENDER_PEARL), StorageMenu.TAKE_STACK);
            check(helper, menu.getCarried().getCount() == 6 && player.getEnderChestInventory().isEmpty(), "taken out of the viewer's own");
            helper.succeed();
        });
    }

    /**
     * The terminal's draw, wherever it is told - its screen's status line, JEI's page, Jade - is the figure it pays (the
     * server's energy setting on it), handed to the words, never a figure written into them.
     */
    static void drawShown(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 2);
        int cost = StorageTerminalBlockEntity.cost();
        check(helper, cost == (int) Math.ceil(StorageTerminalBlockEntity.DRAW * MachineTuning.factor(dev.nookworks.NookworksConfig.MACHINE_ENERGY)) && terminal.guiEnergyRate() == cost,
                "its draw is the server's energy setting on it: " + cost + ", shown " + terminal.guiEnergyRate());
        for (String code : DataTests.LANGUAGES) {
            JsonObject table = DataTests.read("/assets/nooktech/lang/" + code + ".json");
            for (String key : List.of("jei.nooktech.info.storage_terminal", "gui.nooktech.storage.status.line.detail",
                    "gui.nooktech.storage.status.no_power.detail", "gui.nooktech.storage.jade.draw")) {
                String text = table == null || !table.has(key) ? "" : table.get(key).getAsString();
                check(helper, text.split("%s", -1).length == 2 && !text.matches("(?s).*\\d FE.*"),
                        code + ": " + key + " takes the draw as its one figure: " + text);
            }
        }
        List<Component> lines = new ArrayList<>();
        terminal.readout(lines::add);
        check(helper, lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents t
                && t.getKey().equals("gui.nooktech.storage.jade.draw") && t.getArgs().length == 1 && TecText.number(cost).equals(t.getArgs()[0])),
                "Jade tells the same figure: " + lines);
        helper.succeed();
    }

    static void save(GameTestHelper helper) {
        StorageTerminalBlockEntity terminal = terminal(helper, 2);
        long key = helper.absolutePos(new BlockPos(2, 2, 3)).asLong();
        terminal.setSettings(key, new StorageSettings(true, 4, -7));
        StorageTerminalBlockEntity loaded = SaveTests.reload(helper, TERMINAL, StorageTerminalBlockEntity.class);
        check(helper, loaded.settings(key).equals(new StorageSettings(true, 4, -7)), "its settings come back: " + loaded.settings(key));
        helper.succeed();
    }

    /**
     * The client's view: a locked container's items shown but not taken, unless it alone is chosen; Ctrl and Shift choose;
     * the containers an item's count comes from, which the screen edges while it is pointed at, are the chosen ones holding it;
     * a tile's badge is what it holds most of.
     */
    static void view(GameTestHelper helper) {
        StorageView view = new StorageView();
        ItemResource coal = ItemResource.of(Items.COAL);
        var open = new dev.nooktech.storage.StorageTile(1, BlockPos.ZERO, net.minecraft.network.chat.Component.literal("a"), ItemResource.of(Items.CHEST),
                false, 27, 1, 37, false, StorageSettings.DEFAULT, 0, List.of(coal), List.of(5L));
        var shut = new dev.nooktech.storage.StorageTile(2, BlockPos.ZERO, net.minecraft.network.chat.Component.literal("b"), ItemResource.of(Items.CHEST),
                false, 27, 1, 37, false, new StorageSettings(true, 0, 0), 0, List.of(coal), List.of(7L));
        var third = new dev.nooktech.storage.StorageTile(3, BlockPos.ZERO, net.minecraft.network.chat.Component.literal("c"), ItemResource.of(Items.BARREL),
                false, 27, 0, 0, false, StorageSettings.DEFAULT, 0, List.of(), List.of());
        view.apply(new StoragePayloads.Sync(0, StoragePayloads.WORKING, 0, false, List.of(1, 2, 3), List.of(open, shut, third)));
        StorageView.Entry entry = view.entries().get(0);
        check(helper, entry.count() == 12 && entry.takeable() == 5, "all chosen: twelve shown, five takeable: " + entry);
        check(helper, view.holders(coal).stream().map(dev.nooktech.storage.StorageTile::id).toList().equals(List.of(1, 2)),
                "the coal in the first two, the locked one among them: " + view.holders(coal));
        check(helper, view.holders(ItemResource.of(Items.DIAMOND)).isEmpty(), "diamonds in none");
        // each tile's badge: what it holds most of, the first of two as many, nothing when empty
        var mixed = new dev.nooktech.storage.StorageTile(4, BlockPos.ZERO, net.minecraft.network.chat.Component.literal("d"), ItemResource.of(Items.CHEST),
                false, 27, 3, 90, false, StorageSettings.DEFAULT, 0, List.of(coal, ItemResource.of(Items.IRON_INGOT), ItemResource.of(Items.GOLD_INGOT)),
                List.of(5L, 9L, 9L));
        check(helper, open.mostHeld().equals(coal) && mixed.mostHeld().equals(ItemResource.of(Items.IRON_INGOT)) && third.mostHeld().isEmpty(),
                "a tile's badge, what it holds most of: " + open.mostHeld() + ", " + mixed.mostHeld() + ", " + third.mostHeld());
        view.chooseOnly(2);
        check(helper, view.takeable(coal) == 7, "the locked one chosen alone is reached into");
        check(helper, view.holders(coal).stream().map(dev.nooktech.storage.StorageTile::id).toList().equals(List.of(2)),
                "one chosen: only it is told, asked again after the choice: " + view.holders(coal));
        view.toggle(1);
        check(helper, view.chosenIds().equals(List.of(1, 2)) && view.takeable(coal) == 5, "Ctrl adds one: " + view.chosenIds());
        view.chooseOnly(1);
        view.chooseRange(3, false);
        check(helper, view.chosenIds().equals(List.of(1, 2, 3)) && view.allChosen() == false, "Shift chooses the run: " + view.chosenIds());
        view.chooseNone();
        check(helper, view.entries().isEmpty(), "none chosen, none shown");
        view.apply(new StoragePayloads.Sync(0, StoragePayloads.WORKING, 0, false, List.of(1, 3), List.of()));
        view.chooseAll();
        check(helper, view.tiles().size() == 2 && view.entries().get(0).count() == 5, "a container gone is dropped from the view");
        check(helper, view.holders(coal).stream().map(dev.nooktech.storage.StorageTile::id).toList().equals(List.of(1)),
                "and from those holding its coal: " + view.holders(coal));
        helper.succeed();
    }

    /**
     * The terminal's search reads as JEI's: a plain word finds a book by its enchantment's name, {@code $} by its tooltip;
     * {@code a|b} either, {@code -word} leaves out, quotes keep two words one, {@code @} the mod, {@code &} the full id;
     * a term typed half-way asks nothing.
     */
    static void search(GameTestHelper helper) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.enchant(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING), 1);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack gold = new ItemStack(Items.GOLD_INGOT);
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        java.util.function.BiPredicate<String, ItemStack> finds = (typed, stack) -> StorageList.matches(stack, StorageList.searchName(stack),
                StorageList.tooltipText(stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, net.minecraft.world.item.TooltipFlag.NORMAL)),
                StorageList.parse(typed));
        check(helper, finds.test("mending", book) && !finds.test("mending", iron), "a plain word finds the book by its enchantment");
        check(helper, finds.test("$mending", book) && !finds.test("$mending", iron), "$ finds it by its tooltip");
        check(helper, finds.test("iron|gold", iron) && finds.test("iron|gold", gold) && !finds.test("iron|gold", cobble), "a|b finds either");
        check(helper, finds.test("-cobble", iron) && !finds.test("-cobble", cobble), "-word leaves out what it finds");
        check(helper, finds.test("ingot -gold", iron) && !finds.test("ingot -gold", gold), "every word of a group must match");
        check(helper, finds.test("\"iron ingot\"", iron) && !finds.test("\"ingot iron\"", iron), "quotes keep two words one");
        check(helper, finds.test("@minecraft", iron) && !finds.test("@nooktech", iron), "@ finds by mod");
        check(helper, finds.test("&minecraft:iron_", iron) && !finds.test("&minecraft:gold", iron), "& finds by full id");
        check(helper, finds.test("", cobble) && finds.test("-", cobble) && finds.test("@ |", cobble), "a term typed half-way asks nothing");
        helper.succeed();
    }

    /**
     * The terminal's search box beside JEI's (the user, 2026-12-22: first opened, it was searched by the last word looked
     * up in JEI and showed nothing): opened with no word of its own it takes none from JEI's box and leaves that as it is;
     * what is typed into either after that comes over to the other; opened again with its own word kept, JEI's says it.
     */
    static void searchOpensEmpty(GameTestHelper helper) {
        java.util.function.Supplier<String> text = StorageList.jeiText;
        java.util.function.Consumer<String> setText = StorageList.jeiSetText;
        String[] jei = {"wire"};
        StorageList.jeiText = () -> jei[0];
        StorageList.jeiSetText = typed -> jei[0] = typed;
        try {
            StorageList.JeiLink link = new StorageList.JeiLink();
            link.open("");
            check(helper, link.theirs("") == null && jei[0].equals("wire"), "opened with no word, it takes none from JEI's box and leaves it: " + jei[0]);
            jei[0] = "wires";
            check(helper, "wires".equals(link.theirs("")), "what is typed into JEI's box after that comes over");
            link.typed("wires");
            check(helper, jei[0].equals("wires") && link.theirs("wires") == null, "and is not sent back");
            link.typed("chest");
            check(helper, jei[0].equals("chest") && link.theirs("chest") == null, "what is typed into the terminal's goes to JEI's: " + jei[0]);
            link.typed("");
            check(helper, jei[0].isEmpty(), "cleared, JEI's is cleared with it");
            jei[0] = "coal";
            StorageList.JeiLink again = new StorageList.JeiLink();
            again.open("chest");
            check(helper, jei[0].equals("chest") && again.theirs("chest") == null, "opened again with its word kept, JEI's box says that word: " + jei[0]);
            // JEI's box cleared and then given, at once, the word it held as the screen opened: that is typed since
            jei[0] = "wire";
            StorageList.JeiLink third = new StorageList.JeiLink();
            third.open("");
            jei[0] = "";
            check(helper, third.theirs("") == null, "JEI's box cleared says what the terminal's empty one does");
            jei[0] = "wire";
            check(helper, "wire".equals(third.theirs("")), "the same word put back into JEI's box comes over");
        } finally {
            StorageList.jeiText = text;
            StorageList.jeiSetText = setText;
        }
        helper.succeed();
    }

    /**
     * A handler that takes anything and keeps nothing - a trash can - is found out and left out; a drawer full of
     * cobblestone that takes more and voids it, as a void upgrade does, keeps what it holds and joins.
     */
    static void trash(GameTestHelper helper) {
        net.neoforged.neoforge.transfer.ResourceHandler<ItemResource> trash = new net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler(1) {
            @Override
            public int insert(int index, ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
                return amount;
            }
        };
        check(helper, StorageNetwork.voids(trash), "a trash can keeps nothing");
        net.neoforged.neoforge.transfer.ResourceHandler<ItemResource> box = new net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler(3);
        check(helper, !StorageNetwork.voids(box), "a plain store keeps what it takes");
        var drawer = new net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler(1) {
            @Override
            public int insert(int index, ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
                return resource.is(Items.COBBLESTONE) ? amount : 0;
            }
        };
        drawer.set(0, ItemResource.of(Items.COBBLESTONE), 64);
        check(helper, !StorageNetwork.voids(drawer), "a drawer full of cobblestone that voids more keeps its 64");
        helper.succeed();
    }

    /**
     * In an item frame the Storage Cable's plug is turned to the room between 30 and 41 degrees, its lead going into the
     * board behind it: its face (square across the lead) is seen at least half as wide as tall, and the lead keeps three
     * quarters of its length (near the board the face went edge-on, a scraper; tipped further, a plug on a stub). The lead's
     * cut end reaches at most a pixel and a quarter into the wall (the frame's middle a pixel out from it, as
     * ItemFrameRenderer places the item, its display then at half size): sunk deeper, the wall cut it to a wedge. The whole
     * sits on the board's middle.
     */
    static void cableFramed(GameTestHelper helper) {
        com.google.gson.JsonObject item = SteelTests.model("block/storage_cable_item");
        com.google.gson.JsonObject fixed = item.getAsJsonObject("display").getAsJsonObject("fixed");
        // a display's -z faces the room (the frame turns the item half round), so a lead going into the board is +z
        org.joml.Vector3f lead = SteelTests.transform(fixed, new org.joml.Vector3f(-1, 0, 0), false).normalize();
        double tip = Math.toDegrees(Math.asin(lead.z));
        check(helper, tip >= 30 && tip <= 41.4, "the plug is turned to the room 30 to 41 degrees, its lead into the board: " + tip + " degrees");
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE, back = -Float.MAX_VALUE;
        for (org.joml.Vector3f corner : SteelTests.corners(item, fixed)) {
            minX = Math.min(minX, corner.x);
            maxX = Math.max(maxX, corner.x);
            minY = Math.min(minY, corner.y);
            maxY = Math.max(maxY, corner.y);
            back = Math.max(back, corner.z);
        }
        check(helper, back * 0.5F - 1 <= 1.25F, "its lead's cut end only just reaches into the wall: " + (back * 0.5F - 1) + " pixels");
        float x = (minX + maxX) / 2 * 0.5F;
        float y = (minY + maxY) / 2 * 0.5F;
        check(helper, Math.abs(x) < 0.25F && Math.abs(y) < 0.25F, "and it sits on the board's middle: " + x + ", " + y + " pixels off");
        helper.succeed();
    }

    /**
     * A cable's plug is drawn sunk as far as a chest's face stands back from its block - a pixel at its side (an Ender
     * Chest's too), two on its lid, none under its bottom - and at the cable's face against anything else; each sunk
     * plug's flange is set that deep, and its collar still reaches the run where the plug's own does. Its outline takes in
     * the sunk plugs, out in the chests' blocks; what stops a body stays in the cable's own.
     */
    static void flush(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at.north(), Blocks.CHEST);      // its side
        helper.setBlock(at.below(), Blocks.CHEST);      // its lid
        helper.setBlock(at.above(), Blocks.CHEST);      // its bottom
        helper.setBlock(at.east(), Blocks.ENDER_CHEST); // its side
        helper.setBlock(at.west(), Blocks.BARREL);      // a whole block's face
        cable(helper, at);
        helper.runAfterDelay(1, () -> {
            BlockState cable = helper.getBlockState(at);
            java.util.Map<Direction, Integer> sinks = java.util.Map.of(Direction.NORTH, 1, Direction.DOWN, 2, Direction.UP, 0,
                    Direction.EAST, 1, Direction.WEST, 0);
            sinks.forEach((side, sink) -> {
                check(helper, cable.getValue(StorageCableBlock.SIDES.get(side)) == StorageCableBlock.Side.PLUG, "a plug toward " + side + ": " + cable);
                int drawn = StorageCableBlock.plugSink(helper.getLevel(), helper.absolutePos(at), side);
                check(helper, drawn == sink, "the plug toward " + side + " sunk " + sink + " pixels, not " + drawn);
            });
            check(helper, StorageCableBlock.plugSink(helper.getLevel(), helper.absolutePos(at), Direction.SOUTH) == 0, "nothing south: no plug sunk");
            AABB outline = cable.getShape(helper.getLevel(), helper.absolutePos(at)).bounds();
            check(helper, outline.minZ == -1 / 16.0 && outline.minY == -2 / 16.0 && outline.maxX == 1 + 1 / 16.0 && outline.minX == 0 && outline.maxY == 1,
                    "its outline out to the sunk plugs, a pixel into the chest at its side and two into the one under it, no more: " + outline);
            AABB body = cable.getCollisionShape(helper.getLevel(), helper.absolutePos(at)).bounds();
            check(helper, body.minZ == 0 && body.minY == 0 && body.maxX == 1, "what stops a body its own block's: " + body);
            com.google.gson.JsonArray own = SteelTests.model("block/storage_cable_plug").getAsJsonArray("elements");
            float runEnd = own.get(1).getAsJsonObject().getAsJsonArray("to").get(2).getAsFloat();
            String[] models = {"storage_cable_plug_deep", "storage_cable_plug_deeper"};
            check(helper, models.length == StorageCableBlock.MOST_PLUG_SINK, "a sunk plug drawn for every depth");
            for (int sink = 1; sink <= models.length; sink++) {
                com.google.gson.JsonArray elements = SteelTests.model("block/" + models[sink - 1]).getAsJsonArray("elements");
                com.google.gson.JsonObject flange = elements.get(0).getAsJsonObject();
                com.google.gson.JsonObject collar = elements.get(1).getAsJsonObject();
                float face = flange.getAsJsonArray("from").get(2).getAsFloat();
                float back = flange.getAsJsonArray("to").get(2).getAsFloat();
                check(helper, face == -sink && back - face == 1.5F, models[sink - 1] + ": its flange from " + -sink + ", 1.5 thick: " + face + ".." + back);
                check(helper, collar.getAsJsonArray("from").get(2).getAsFloat() == back && collar.getAsJsonArray("to").get(2).getAsFloat() == runEnd,
                        models[sink - 1] + ": its collar from the flange to the run, as the plug's own reaches it");
                check(helper, !flange.getAsJsonObject("faces").getAsJsonObject("north").has("cullface"),
                        models[sink - 1] + ": its face out in the chest's block, never culled by it");
            }
            helper.succeed();
        });
    }

    /**
     * The settings drawer's slots line stands six pixels under the first container's icon slot, its bar under it and as
     * clear of the lock button: one pixel under the slot, the line crowded it over an empty band under the bar. (The
     * screen's numbers, read as constants: its class does not load on a server.)
     */
    static void drawer(GameTestHelper helper) {
        int slotFoot = StorageScreen.SET_HEAD_Y + 18;
        int line = StorageScreen.SET_BAR_Y - 9;
        int barFoot = StorageScreen.SET_BAR_Y + 5;
        check(helper, line - slotFoot == 6, "the slots line six pixels under the icon's slot: " + (line - slotFoot));
        check(helper, line + 8 < StorageScreen.SET_BAR_Y && StorageScreen.SET_LOCK_Y - barFoot >= 6,
                "its bar under it, and at least six pixels over the lock button: " + (StorageScreen.SET_LOCK_Y - barFoot));
        helper.succeed();
    }

    private StorageTests() {}
}

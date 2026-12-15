package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;

import java.util.List;

import dev.nooktech.TecNetwork;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.client.monitor.MonitorRenderer;
import dev.nooktech.client.monitor.MonitorStockLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.monitor.MonitorControllerBlock;
import dev.nooktech.monitor.MonitorControllerBlock.Plug;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import dev.nooktech.monitor.MonitorLayout;
import dev.nooktech.monitor.MonitorMenu;
import dev.nooktech.monitor.MonitorScreenBlock;
import dev.nooktech.monitor.MonitorSettings;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.storage.StockMatch;
import dev.nooktech.storage.StockReader;
import dev.nooktech.storage.StockSensorBlock;
import dev.nooktech.storage.StockSensorBlockEntity;
import dev.nooktech.storage.StockSensorBlockEntity.Mode;
import dev.nooktech.storage.StockSensorMenu;
import dev.nooktech.storage.StorageCableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import dev.nookworks.block.PipeSides;
import dev.nookworks.registry.ModBlocks;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Reading the storage network's stock: the Stock Sensor (its strength below the count and in proportion, crossing the
 * count as a chest on its network fills; read by redstone beside it and by a comparator; lit while it gives one; its item
 * set by a ghost click that takes nothing; nothing given off a cable) and the Monitor Controller's stock lines (each item's
 * count across the chests of the cable touching it, red under its threshold and not over it, the cable plugged into it).
 * Worn things count as new ones by default; per line, and on the sensor, exactly (wear too) or by the item alone, the mode
 * saved, sent to the client and an old save's wear ignored. A cable plugged into the controller meets a socket of its own
 * on the cable's line, led to the box.
 */
final class StockTests {
    static void register() {
        TecGameTests.test("stock_sensor_strength_below_the_count_and_in_proportion", StockTests::strength);
        TecGameTests.test("stock_sensor_counts_its_network_and_crosses_the_count", 80, StockTests::sensor);
        TecGameTests.test("stock_sensor_off_a_cable_gives_nothing", 30, StockTests::loose);
        TecGameTests.test("stock_sensor_item_is_set_by_a_ghost_click", StockTests::ghost);
        TecGameTests.test("stock_sensor_and_monitor_lines_are_set_from_jei", StockTests::jeiGhost);
        TecGameTests.test("stock_counts_worn_things_as_new_ones", StockTests::wear);
        TecGameTests.test("monitor_second_screen_follows_the_page_another_turned_and_keeps_their_lines", StockTests::twoScreens);
        TecGameTests.test("monitor_stock_lines_count_the_network_and_go_red_below_threshold", 80, StockTests::monitor);
        // alone: it checks a stock page earns its player near nothing of a control room, which one beside it could
        TecGameTests.testAlone("monitor_stock_page_of_a_network_with_a_terminal_and_a_sensor_earns_the_control_room", 120, StockTests::controlRoom);
        TecGameTests.testAlone("control_room_is_looked_for_only_for_one_near_who_has_not_earned_it", 20, StockTests::controlRoomLacking);
        TecGameTests.test("stock_match_modes_tell_worn_enchanted_and_plain_apart", StockTests::matchRules);
        TecGameTests.test("monitor_stock_lines_count_each_by_its_match_mode", 60, StockTests::monitorMatch);
        TecGameTests.test("stock_sensor_counts_by_its_match_mode", 60, StockTests::sensorMatch);
        TecGameTests.test("stock_match_modes_are_saved_and_sent", 20, StockTests::matchSaved);
        TecGameTests.test("monitor_controller_draws_a_socket_for_each_cable_plugged_in", StockTests::socket);
        TecGameTests.test("monitor_controller_takes_a_storage_and_an_energy_cable_at_once", StockTests::bothCables);
        TecGameTests.test("monitor_controller_fits_an_old_saves_cables", StockTests::oldCables);
        TecGameTests.test("monitor_controller_states_with_cables_on_the_same_sides_share_one_shape", StockTests::stateCache);
        TecGameTests.test("monitor_stock_bars_never_overlap_and_stand_in_planes_apart", StockTests::bars);
        TecGameTests.test("stock_sensor_icon_fits_its_slot_as_the_small_blocks_do", StockTests::sensorIcon);
    }

    /** A chest at {@code pos} holding {@code stacks}. */
    static Container chest(GameTestHelper helper, BlockPos pos, ItemStack... stacks) {
        helper.setBlock(pos, Blocks.CHEST);
        Container chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
        for (int i = 0; i < stacks.length; i++) {
            chest.setItem(i, stacks[i]);
        }
        return chest;
    }

    static void cable(GameTestHelper helper, BlockPos pos) {
        place(helper, pos, TecBlocks.STORAGE_CABLE.get().defaultBlockState());
    }

    /** A sensor at {@code pos}, its face {@code facing} (its back against the block the other way). */
    static StockSensorBlockEntity sensorAt(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, TecBlocks.STOCK_SENSOR.get().defaultBlockState().setValue(StockSensorBlock.FACING, facing));
        return helper.getBlockEntity(pos, StockSensorBlockEntity.class);
    }

    /** The rule alone: 15 below the count, else 0; in proportion 15 with none, 0 at the count, rounded between. */
    static void strength(GameTestHelper helper) {
        check(helper, StockSensorBlockEntity.strength(0, 64, Mode.BELOW) == 15, "none below 64: 15");
        check(helper, StockSensorBlockEntity.strength(63, 64, Mode.BELOW) == 15, "63 below 64: 15");
        check(helper, StockSensorBlockEntity.strength(64, 64, Mode.BELOW) == 0, "64 at 64: 0");
        check(helper, StockSensorBlockEntity.strength(1000, 64, Mode.BELOW) == 0, "over it: 0");
        check(helper, StockSensorBlockEntity.strength(0, 64, Mode.PROPORTION) == 15, "none in proportion: 15");
        check(helper, StockSensorBlockEntity.strength(32, 64, Mode.PROPORTION) == 8, "half of 64 in proportion: 7.5, rounded to 8");
        check(helper, StockSensorBlockEntity.strength(50, 64, Mode.PROPORTION) == 3, "50 of 64 in proportion: 3.28, rounded to 3");
        check(helper, StockSensorBlockEntity.strength(63, 64, Mode.PROPORTION) == 0, "63 of 64 in proportion: 0.23, rounded to 0");
        check(helper, StockSensorBlockEntity.strength(64, 64, Mode.PROPORTION) == 0, "64 at 64 in proportion: 0");
        check(helper, StockSensorBlockEntity.strength(1, 1, Mode.PROPORTION) == 0, "1 at 1 in proportion: 0");
        helper.succeed();
    }

    /**
     * A run of cable with chests on it - 20 iron in one, 30 iron and 5 gold in another, 100 iron in a chest off the cable
     * - and a sensor on it counting iron to 64: 50 held, 15 below it, 3 in proportion; 14 more put in a chest on the
     * network, 64 held, 0 either way. Redstone beside it and a comparator read what it gives; its lamp is lit while it
     * gives any, and the cable plugs into it. Its "below" signal going out as the stock comes back earns its owner the
     * quest book's restock judge; a proportion's going out does not.
     */
    static void sensor(GameTestHelper helper) {
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        for (int x = 1; x <= 4; x++) {
            cable(helper, new BlockPos(x, 1, 3));
        }
        Container first = chest(helper, new BlockPos(1, 1, 2), new ItemStack(Items.IRON_INGOT, 20));
        chest(helper, new BlockPos(3, 1, 2), new ItemStack(Items.IRON_INGOT, 30), new ItemStack(Items.GOLD_INGOT, 5));
        chest(helper, new BlockPos(5, 1, 5), new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 36)); // off it
        BlockPos at = new BlockPos(2, 1, 4);
        StockSensorBlockEntity sensor = sensorAt(helper, at, Direction.SOUTH);
        sensor.setFilter(new ItemStack(Items.IRON_INGOT, 7));
        sensor.setCount(64);
        sensor.setOwner(owner.getUUID());
        BlockState cable = helper.getBlockState(new BlockPos(2, 1, 3));
        check(helper, cable.getValue(StorageCableBlock.SIDES.get(Direction.SOUTH)) == StorageCableBlock.Side.PLUG,
                "the cable plugs into the sensor set on it: " + cable);
        check(helper, sensor.filter().getCount() == 1, "its item is one, a ghost: " + sensor.filter());
        helper.runAfterDelay(12, () -> {
            check(helper, sensor.state() == StockSensorBlockEntity.State.BELOW, "it is joined and below its count: " + sensor.state());
            check(helper, sensor.held() == 50, "50 iron on its network (not the 100 off it): " + sensor.held());
            check(helper, sensor.containers() == 2, "two chests on its network: " + sensor.containers());
            check(helper, sensor.signal() == 15, "15 below the count: " + sensor.signal());
            readBoth(helper, at, 15);
            check(helper, helper.getBlockState(at).getValue(StockSensorBlock.LIT), "its lamp lit while it gives a signal");
            sensor.setMode(Mode.PROPORTION);
            helper.runAfterDelay(3, () -> {
                check(helper, sensor.signal() == 3, "50 of 64 in proportion: 3, " + sensor.signal());
                readBoth(helper, at, 3);
                first.setItem(1, new ItemStack(Items.IRON_INGOT, 14));
                helper.runAfterDelay(12, () -> {
                    check(helper, sensor.held() == 64, "64 iron now: " + sensor.held());
                    check(helper, sensor.signal() == 0 && sensor.state() == StockSensorBlockEntity.State.ENOUGH,
                            "at its count in proportion: 0, " + sensor.signal());
                    readBoth(helper, at, 0);
                    check(helper, !helper.getBlockState(at).getValue(StockSensorBlock.LIT), "its lamp out with no signal");
                    check(helper, !TecGameTests.earned(helper, owner, TecTriggers.SENSOR_RESTOCKED), "a proportion's signal going out is no restock");
                    sensor.setMode(Mode.BELOW);
                    helper.runAfterDelay(3, () -> {
                        check(helper, sensor.signal() == 0, "at its count below it: 0, " + sensor.signal());
                        first.setItem(1, new ItemStack(Items.IRON_INGOT, 13));
                        helper.runAfterDelay(12, () -> {
                            check(helper, sensor.held() == 63 && sensor.signal() == 15, "one short again: 15, " + sensor.signal());
                            check(helper, !TecGameTests.earned(helper, owner, TecTriggers.SENSOR_RESTOCKED), "nothing restocked yet");
                            first.setItem(1, new ItemStack(Items.IRON_INGOT, 14));
                            helper.runAfterDelay(12, () -> {
                                check(helper, sensor.signal() == 0 && sensor.state() == StockSensorBlockEntity.State.ENOUGH, "restocked: 0, " + sensor.signal());
                                check(helper, TecGameTests.earned(helper, owner, TecTriggers.SENSOR_RESTOCKED),
                                        "its signal going out as the stock came back earns its owner the quest book's judge");
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /** Redstone beside the sensor at {@code at} and a comparator reading it both get {@code strength}. */
    private static void readBoth(GameTestHelper helper, BlockPos at, int strength) {
        BlockPos abs = helper.absolutePos(at);
        int beside = helper.getLevel().getBestNeighborSignal(abs.east());
        check(helper, beside == strength, "redstone beside it gets " + strength + ": " + beside);
        BlockState state = helper.getLevel().getBlockState(abs);
        int comparator = state.getAnalogOutputSignal(helper.getLevel(), abs, Direction.EAST);
        check(helper, state.hasAnalogOutputSignal() && comparator == strength, "a comparator reads " + strength + ": " + comparator);
    }

    /** A sensor on a chest, with no cable at its back, counts nothing and gives nothing, whatever its count. */
    static void loose(GameTestHelper helper) {
        chest(helper, new BlockPos(2, 1, 2), new ItemStack(Items.IRON_INGOT, 3));
        StockSensorBlockEntity sensor = sensorAt(helper, new BlockPos(2, 1, 3), Direction.SOUTH);
        sensor.setFilter(new ItemStack(Items.IRON_INGOT));
        sensor.setCount(64);
        helper.runAfterDelay(12, () -> {
            check(helper, sensor.state() == StockSensorBlockEntity.State.NOT_JOINED, "on no cable: " + sensor.state());
            check(helper, sensor.signal() == 0, "it gives nothing: " + sensor.signal());
            helper.succeed();
        });
    }

    /** Its screen's item slot: a click with a stack sets a copy of one and leaves the stack in hand; an empty hand clears it. */
    static void ghost(GameTestHelper helper) {
        StockSensorBlockEntity sensor = sensorAt(helper, new BlockPos(2, 1, 2), Direction.UP);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        StockSensorMenu menu = new StockSensorMenu(1, player.getInventory(), sensor);
        menu.setCarried(new ItemStack(Items.REDSTONE, 12));
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        check(helper, sensor.filter().is(Items.REDSTONE) && sensor.filter().getCount() == 1, "a copy of one set: " + sensor.filter());
        check(helper, menu.getCarried().getCount() == 12, "the stack still in hand: " + menu.getCarried());
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        check(helper, sensor.filter().isEmpty(), "an empty hand clears it: " + sensor.filter());
        helper.succeed();
    }

    /**
     * An item dragged from JEI (TecNetwork.Ghost, its server side): it sets the Stock Sensor's item to a copy of one, and a
     * Monitor's stock line; never another screen's, a slot that is no ghost's, or a spectator's; nothing is taken.
     */
    static void jeiGhost(GameTestHelper helper) {
        StockSensorBlockEntity sensor = sensorAt(helper, new BlockPos(2, 1, 2), Direction.UP);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 2));
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() - 1.5);
        StockSensorMenu menu = new StockSensorMenu(3, player.getInventory(), sensor);
        player.containerMenu = menu;
        check(helper, !TecNetwork.ghostSet(player, new TecNetwork.Ghost(4, 0, new ItemStack(Items.DIAMOND, 5))) && sensor.filter().isEmpty(),
                "another screen's id sets nothing");
        check(helper, !TecNetwork.ghostSet(player, new TecNetwork.Ghost(3, 5, new ItemStack(Items.DIAMOND, 5))) && sensor.filter().isEmpty(),
                "an inventory slot is no ghost");
        check(helper, TecNetwork.ghostSet(player, new TecNetwork.Ghost(3, 0, new ItemStack(Items.DIAMOND, 5)))
                && sensor.filter().is(Items.DIAMOND) && sensor.filter().getCount() == 1, "the sensor's item set to one diamond: " + sensor.filter());
        @SuppressWarnings("removal")
        ServerPlayer watching = (ServerPlayer) helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SPECTATOR);
        watching.setPos(player.getX(), player.getY(), player.getZ());
        watching.containerMenu = menu;
        check(helper, !TecNetwork.ghostSet(watching, new TecNetwork.Ghost(3, 0, new ItemStack(Items.EMERALD))) && sensor.filter().is(Items.DIAMOND),
                "a spectator's drop sets nothing");
        player.closeContainer();
        helper.setBlock(CONTROLLER, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH));
        MonitorControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER, MonitorControllerBlockEntity.class);
        BlockPos near = helper.absolutePos(CONTROLLER);
        player.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 1.5);
        player.containerMenu = MonitorMenu.server(5, player.getInventory(), controller);
        int id = 5;
        check(helper, TecNetwork.ghostSet(player, new TecNetwork.Ghost(id, MonitorMenu.STOCK_SLOT + 2, new ItemStack(Items.IRON_INGOT, 9)))
                && controller.stockSlots().getItem(2).is(Items.IRON_INGOT) && controller.stockSlots().getItem(2).getCount() == 1,
                "its third stock line set to one iron: " + controller.stockSlots().getItem(2));
        check(helper, !TecNetwork.ghostSet(player, new TecNetwork.Ghost(id, 0, new ItemStack(Items.IRON_INGOT))) && controller.stockSlots().getItem(0).isEmpty(),
                "a photo place is no ghost");
        check(helper, TecGameTests.countIn(player.getInventory(), Items.IRON_INGOT) == 0, "nothing given or taken");
        player.closeContainer();
        helper.succeed();
    }

    /**
     * Two players at one controller (the review of 2026-12-05): the first turns it to its stock page and writes a line;
     * the second's shift-click follows the page it is on now - not the one the second's screen opened on - and the
     * second's settings sent after (its screen following the controller, as it does now) keep the first's line.
     */
    static void twoScreens(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH));
        MonitorControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER, MonitorControllerBlockEntity.class);
        ServerPlayer first = TecGameTests.serverPlayer(helper);
        ServerPlayer second = TecGameTests.serverPlayer(helper);
        MonitorMenu firstMenu = MonitorMenu.server(1, first.getInventory(), controller);
        MonitorMenu secondMenu = MonitorMenu.server(2, second.getInventory(), controller);
        check(helper, controller.settings().mode() == MonitorSettings.PHOTOS && secondMenu.settings().mode() == MonitorSettings.PHOTOS, "both open on its photos");
        firstMenu.apply(controller.settings().withMode(MonitorSettings.STOCK).withLine(0, "Iron"));
        check(helper, controller.settings().mode() == MonitorSettings.STOCK, "the first turns it to its stock page");
        second.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 7));
        int index = -1;
        for (int i = 0; i < secondMenu.slots.size(); i++) {
            net.minecraft.world.inventory.Slot slot = secondMenu.slots.get(i);
            index = index < 0 && slot.container == second.getInventory() && slot.getContainerSlot() == 9 ? i : index;
        }
        secondMenu.quickMoveStack(second, index);
        check(helper, controller.stockSlots().getItem(0).is(Items.IRON_INGOT),
                "the second's shift-click sets a stock line, the page it is on now: " + controller.stockSlots().getItem(0));
        check(helper, second.getInventory().getItem(9).getCount() == 7, "a ghost: nothing taken");
        secondMenu.apply(controller.settings().withThreshold(0, 50));
        check(helper, controller.settings().lines().get(0).equals("Iron") && controller.settings().threshold(0) == 50
                && controller.settings().mode() == MonitorSettings.STOCK, "the second's change keeps the first's: " + controller.settings());
        helper.succeed();
    }

    /** A worn pickaxe counts as a new one; a stack of another item never does. */
    static void wear(GameTestHelper helper) {
        ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.set(DataComponents.DAMAGE, 100);
        ItemResource key = StockReader.key(new ItemStack(Items.IRON_PICKAXE));
        check(helper, StockReader.matches(key, ItemResource.of(worn)), "a worn pickaxe counts under a new one");
        check(helper, StockReader.matches(StockReader.key(worn), ItemResource.of(new ItemStack(Items.IRON_PICKAXE))), "and a new one under a worn");
        check(helper, !StockReader.matches(key, ItemResource.of(new ItemStack(Items.GOLDEN_PICKAXE))), "a golden pickaxe is another item");
        check(helper, !StockReader.matches(StockReader.key(ItemStack.EMPTY), ItemResource.of(worn)), "no item counts nothing");
        helper.succeed();
    }

    /** The Monitor's arena wall faces north; its controller under the panel. */
    private static final BlockPos CONTROLLER = new BlockPos(1, 1, 4);

    /**
     * A one-panel Monitor on its stock page, a cable touching its controller from behind, chests on the cable: 40 iron in
     * one, 10 gold and 5 iron in another. Iron in its first line, red under 50; gold in its third, red under 5: iron 45 and
     * red, gold 10 and not; 10 iron more, iron 55 and no longer red. The cable plugs into the controller. Its network's
     * stock up earns those near it the quest book's judge of the stock page.
     */
    static void monitor(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, CONTROLLER);
        place(helper, MonitorLayout.panel(CONTROLLER, Direction.NORTH, 0, 0),
                TecBlocks.MONITOR_SCREEN.get().defaultBlockState().setValue(MonitorScreenBlock.FACING, Direction.NORTH));
        helper.setBlock(CONTROLLER, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH));
        MonitorControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER, MonitorControllerBlockEntity.class);
        controller.energy().set(MonitorControllerBlockEntity.CAPACITY);
        controller.rescanSoon();
        for (int x = 1; x <= 3; x++) {
            cable(helper, new BlockPos(x, 1, 5));
        }
        Container irons = chest(helper, new BlockPos(1, 1, 6), new ItemStack(Items.IRON_INGOT, 40));
        chest(helper, new BlockPos(3, 1, 6), new ItemStack(Items.GOLD_INGOT, 10), new ItemStack(Items.IRON_INGOT, 5));
        BlockState cable = helper.getBlockState(new BlockPos(1, 1, 5));
        check(helper, cable.getValue(StorageCableBlock.SIDES.get(Direction.NORTH)) == StorageCableBlock.Side.CABLE,
                "the cable runs on into the controller it touches: " + cable);
        controller.setSettings(MonitorSettings.DEFAULT.withMode(MonitorSettings.STOCK).withThreshold(0, 50).withThreshold(2, 5));
        controller.setStockItem(0, new ItemStack(Items.IRON_INGOT, 9));
        controller.setStockItem(2, new ItemStack(Items.GOLD_INGOT));
        helper.runAfterDelay(14, () -> {
            check(helper, controller.isOn(), "its screen is on: " + controller.state());
            check(helper, controller.stockJoined() && controller.stockContainers() == 2, "joined to two chests: " + controller.stockContainers());
            check(helper, TecGameTests.earned(helper, near, TecTriggers.MONITOR_STOCK), "its network's stock up earns the quest book's judge near it");
            List<MonitorControllerBlockEntity.StockLine> lines = controller.stockLines();
            check(helper, lines.size() == 2, "two lines, the empty slot between left out: " + lines);
            MonitorControllerBlockEntity.StockLine iron = lines.get(0);
            MonitorControllerBlockEntity.StockLine gold = lines.get(1);
            check(helper, iron.slot() == 0 && iron.item().is(Items.IRON_INGOT) && iron.item().getCount() == 1, "iron first, a ghost of one: " + iron);
            check(helper, iron.count() == 45 && iron.threshold() == 50 && iron.low(), "45 iron, under 50: red, " + iron);
            check(helper, gold.slot() == 2 && gold.count() == 10 && gold.threshold() == 5 && !gold.low(), "10 gold, over 5: not red, " + gold);
            irons.setItem(1, new ItemStack(Items.IRON_INGOT, 10));
            helper.runAfterDelay(12, () -> {
                MonitorControllerBlockEntity.StockLine more = controller.stockLines().get(0);
                check(helper, more.count() == 55 && !more.low(), "55 iron, over 50: no longer red, " + more);
                // the client is told the lines' counts with the rest of what it draws
                var tag = controller.getUpdateTag(helper.getLevel().registryAccess());
                check(helper, tag.contains("stock_counts") && tag.contains("stock_items"), "the client is told the stock: " + tag.keySet());
                helper.succeed();
            });
        });
    }

    /**
     * A control room (StorageNetwork#hasTerminalAndSensor): a one-panel Monitor's stock page reading a cable with a chest
     * and a Storage Terminal on it earns those near it the stock page's judge, and not the control room's; a Stock Sensor
     * set on the cable reading it, it earns that too - the network walked for it now and then (its judge's beat, not each
     * change of its counts: the review of 2026-12-05), and only while one near has not earned it.
     */
    static void controlRoom(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, CONTROLLER);
        place(helper, MonitorLayout.panel(CONTROLLER, Direction.NORTH, 0, 0),
                TecBlocks.MONITOR_SCREEN.get().defaultBlockState().setValue(MonitorScreenBlock.FACING, Direction.NORTH));
        helper.setBlock(CONTROLLER, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH));
        MonitorControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER, MonitorControllerBlockEntity.class);
        helper.onEachTick(() -> controller.energy().set(MonitorControllerBlockEntity.CAPACITY));
        controller.rescanSoon();
        helper.setBlock(new BlockPos(4, 1, 5), TecBlocks.STORAGE_TERMINAL.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        for (int x = 1; x <= 3; x++) {
            cable(helper, new BlockPos(x, 1, 5));
        }
        Container irons = chest(helper, new BlockPos(1, 1, 6), new ItemStack(Items.IRON_INGOT, 40));
        controller.setSettings(MonitorSettings.DEFAULT.withMode(MonitorSettings.STOCK));
        controller.setStockItem(0, new ItemStack(Items.IRON_INGOT));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, controller.stockJoined() && TecGameTests.earned(helper, near, TecTriggers.MONITOR_STOCK),
                        "its stock up earns the stock page's judge near it"))
                .thenExecuteAfter(12, () -> {
                    check(helper, !TecGameTests.earned(helper, near, TecTriggers.CONTROL_ROOM), "a terminal and no sensor on the network is no control room");
                    StockSensorBlockEntity sensor = sensorAt(helper, new BlockPos(2, 1, 6), Direction.SOUTH);
                    sensor.setFilter(new ItemStack(Items.IRON_INGOT));
                    sensor.setCount(64);
                    irons.setItem(1, new ItemStack(Items.IRON_INGOT, 5));
                })
                .thenWaitUntil(() -> check(helper, controller.stockCount(0) == 45 && TecGameTests.earned(helper, near, TecTriggers.CONTROL_ROOM),
                        "a sensor reading it too, the control room's judge: " + controller.stockCount(0)))
                .thenSucceed();
    }

    /**
     * The control room's network walk is made only for one near who has not earned it (TecTriggers#anyNearLacking; the
     * review of 2026-12-05: twenty stock pages walked a network of 4,096 cables in one tick every two seconds, for players
     * who had it): looked for with one near without it, not once they have it, nor where no one is near.
     */
    static void controlRoomLacking(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, CONTROLLER);
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(CONTROLLER);
        check(helper, TecTriggers.anyNearLacking(level, at, TecTriggers.CONTROL_ROOM), "one near without it: looked for");
        check(helper, !TecTriggers.anyNearLacking(level, at.offset(40, 0, 0), TecTriggers.CONTROL_ROOM), "no one near: not looked for");
        TecTriggers.did(near, TecTriggers.CONTROL_ROOM);
        check(helper, TecGameTests.earned(helper, near, TecTriggers.CONTROL_ROOM) && !TecTriggers.anyNearLacking(level, at, TecTriggers.CONTROL_ROOM),
                "all near have it: not looked for");
        helper.succeed();
    }

    /** An iron pickaxe: plain, worn (100 damage), or enchanted with Efficiency I. */
    private static ItemStack pickaxe(GameTestHelper helper, boolean worn, boolean enchanted) {
        ItemStack stack = new ItemStack(Items.IRON_PICKAXE);
        if (worn) {
            stack.set(DataComponents.DAMAGE, 100);
        }
        if (enchanted) {
            stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 1);
        }
        return stack;
    }

    /**
     * The three rules alone, on a plain, a worn and an enchanted pickaxe: wear ignored takes the plain and the worn under
     * either and not the enchanted; exact only the very same one, wear too; the item alone all three, and never a golden
     * pickaxe or anything under an empty filter.
     */
    static void matchRules(GameTestHelper helper) {
        ItemResource plain = ItemResource.of(pickaxe(helper, false, false));
        ItemResource worn = ItemResource.of(pickaxe(helper, true, false));
        ItemResource enchanted = ItemResource.of(pickaxe(helper, false, true));
        ItemStack plainFilter = pickaxe(helper, false, false);
        ItemStack wornFilter = pickaxe(helper, true, false);
        StockMatch wear = StockMatch.WEAR_IGNORED;
        check(helper, wear.matches(wear.key(plainFilter), plain) && wear.matches(wear.key(plainFilter), worn)
                && wear.matches(wear.key(wornFilter), plain) && !wear.matches(wear.key(plainFilter), enchanted), "wear ignored: plain and worn, not enchanted");
        StockMatch exact = StockMatch.EXACT;
        check(helper, exact.matches(exact.key(plainFilter), plain) && !exact.matches(exact.key(plainFilter), worn)
                && exact.matches(exact.key(wornFilter), worn) && !exact.matches(exact.key(wornFilter), plain)
                && !exact.matches(exact.key(plainFilter), enchanted), "exact: only the very same, wear too");
        StockMatch item = StockMatch.ITEM_ONLY;
        check(helper, item.matches(item.key(plainFilter), plain) && item.matches(item.key(plainFilter), worn)
                && item.matches(item.key(wornFilter), enchanted), "the item alone: all three");
        for (StockMatch mode : StockMatch.values()) {
            check(helper, !mode.matches(mode.key(plainFilter), ItemResource.of(new ItemStack(Items.GOLDEN_PICKAXE)))
                    && !mode.matches(mode.key(ItemStack.EMPTY), plain), mode + ": never another item, nothing under no filter");
        }
        check(helper, StockMatch.byId(99) == StockMatch.WEAR_IGNORED && StockMatch.WEAR_IGNORED.next() == StockMatch.EXACT
                && StockMatch.EXACT.next() == StockMatch.ITEM_ONLY && StockMatch.ITEM_ONLY.next() == StockMatch.WEAR_IGNORED,
                "the button cycles wear ignored, exact, the item alone; an unknown id is wear ignored");
        helper.succeed();
    }

    /** A cable run with a chest of pickaxes on it: two plain, one worn, one enchanted, one worn and enchanted. */
    private static void pickaxes(GameTestHelper helper, BlockPos chestAt) {
        chest(helper, chestAt, pickaxe(helper, false, false), pickaxe(helper, false, false), pickaxe(helper, true, false),
                pickaxe(helper, false, true), pickaxe(helper, true, true));
    }

    /**
     * The Monitor's stock page with a plain pickaxe on three lines, each by its own mode, over a network holding two plain,
     * a worn, an enchanted and a worn enchanted one: wear ignored 3, exact 2, the item alone 5; a worn pickaxe's line exact
     * 1. A mode changed is counted again at once.
     */
    static void monitorMatch(GameTestHelper helper) {
        place(helper, MonitorLayout.panel(CONTROLLER, Direction.NORTH, 0, 0),
                TecBlocks.MONITOR_SCREEN.get().defaultBlockState().setValue(MonitorScreenBlock.FACING, Direction.NORTH));
        helper.setBlock(CONTROLLER, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH));
        MonitorControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER, MonitorControllerBlockEntity.class);
        helper.onEachTick(() -> controller.energy().set(MonitorControllerBlockEntity.CAPACITY));
        controller.rescanSoon();
        for (int x = 1; x <= 2; x++) {
            cable(helper, new BlockPos(x, 1, 5));
        }
        pickaxes(helper, new BlockPos(2, 1, 6));
        controller.setSettings(MonitorSettings.DEFAULT.withMode(MonitorSettings.STOCK).withMatch(1, StockMatch.EXACT)
                .withMatch(2, StockMatch.ITEM_ONLY).withMatch(3, StockMatch.EXACT));
        controller.setStockItem(0, pickaxe(helper, false, false));
        controller.setStockItem(1, pickaxe(helper, false, false));
        controller.setStockItem(2, pickaxe(helper, false, false));
        controller.setStockItem(3, pickaxe(helper, true, false));
        helper.runAfterDelay(14, () -> {
            check(helper, controller.stockCount(0) == 3, "wear ignored: two plain and the worn: " + controller.stockCount(0));
            check(helper, controller.stockCount(1) == 2, "exact: the two plain: " + controller.stockCount(1));
            check(helper, controller.stockCount(2) == 5, "the item alone: all five: " + controller.stockCount(2));
            check(helper, controller.stockCount(3) == 1, "exact on a worn one: the worn one: " + controller.stockCount(3));
            controller.setSettings(controller.settings().withMatch(1, StockMatch.ITEM_ONLY));
            helper.runAfterDelay(3, () -> {
                check(helper, controller.stockCount(1) == 5, "its mode changed, counted again at once: " + controller.stockCount(1));
                helper.succeed();
            });
        });
    }

    /** A sensor on the same network counting a plain pickaxe to 3: wear ignored 3 (enough), exact 2 (below), item 5. */
    static void sensorMatch(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            cable(helper, new BlockPos(x, 1, 3));
        }
        pickaxes(helper, new BlockPos(1, 1, 2));
        StockSensorBlockEntity sensor = sensorAt(helper, new BlockPos(2, 1, 4), Direction.SOUTH);
        sensor.setFilter(pickaxe(helper, false, false));
        sensor.setCount(3);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        StockSensorMenu menu = new StockSensorMenu(1, player.getInventory(), sensor);
        helper.runAfterDelay(12, () -> {
            check(helper, sensor.match() == StockMatch.WEAR_IGNORED && sensor.held() == 3 && sensor.signal() == 0,
                    "wear ignored by default: 3 held, at its count: " + sensor.held());
            check(helper, menu.clickMenuButton(player, StockSensorMenu.BUTTON_MATCH) && sensor.match() == StockMatch.EXACT,
                    "its button turns it exact: " + sensor.match());
            helper.runAfterDelay(3, () -> {
                check(helper, sensor.held() == 2 && sensor.signal() == 15, "exact: the two plain, below 3: " + sensor.held());
                menu.clickMenuButton(player, StockSensorMenu.BUTTON_MATCH);
                helper.runAfterDelay(3, () -> {
                    check(helper, sensor.match() == StockMatch.ITEM_ONLY && sensor.held() == 5, "the item alone: all five: " + sensor.held());
                    menu.clickMenuButton(player, StockSensorMenu.BUTTON_MATCH);
                    check(helper, sensor.match() == StockMatch.WEAR_IGNORED, "and round to wear ignored");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The modes kept: the Monitor's settings through their save (match_modes) and their packet; settings saved before
     * the modes, wear ignored on every line; the sensor's through a save, and an old save's wear ignored.
     */
    static void matchSaved(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        MonitorSettings set = MonitorSettings.DEFAULT.withMatch(2, StockMatch.EXACT).withMatch(7, StockMatch.ITEM_ONLY);
        var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        net.minecraft.nbt.Tag saved = MonitorSettings.CODEC.encodeStart(ops, set).getOrThrow();
        MonitorSettings back = MonitorSettings.CODEC.parse(ops, saved).getOrThrow();
        check(helper, back.match(2) == StockMatch.EXACT && back.match(7) == StockMatch.ITEM_ONLY && back.match(0) == StockMatch.WEAR_IGNORED,
                "saved and read: " + back.matches());
        net.minecraft.nbt.CompoundTag old = (net.minecraft.nbt.CompoundTag) saved.copy();
        old.remove("match_modes");
        MonitorSettings before = MonitorSettings.CODEC.parse(ops, old).getOrThrow();
        check(helper, before.matchModes().stream().allMatch(mode -> mode == StockMatch.WEAR_IGNORED), "an old save's lines wear ignored");
        io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        MonitorSettings.STREAM_CODEC.encode(buf, set);
        MonitorSettings sent = MonitorSettings.STREAM_CODEC.decode(buf);
        check(helper, sent.equals(set), "sent to the client as set: " + sent.matches());
        BlockPos at = new BlockPos(2, 1, 2);
        StockSensorBlockEntity sensor = sensorAt(helper, at, Direction.UP);
        sensor.setMatch(StockMatch.ITEM_ONLY);
        StockSensorBlockEntity loaded = SaveTests.reload(helper, at, StockSensorBlockEntity.class);
        check(helper, loaded.match() == StockMatch.ITEM_ONLY, "the sensor's kept: " + loaded.match());
        net.minecraft.nbt.CompoundTag tag = loaded.saveWithoutMetadata(registries);
        tag.remove("match_mode");
        loaded.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, tag));
        check(helper, loaded.match() == StockMatch.WEAR_IGNORED, "an old sensor's wear ignored: " + loaded.match());
        helper.succeed();
    }

    /**
     * A Storage Cable joined to the Monitor Controller runs on into it to a socket of its own on the cable's line: from
     * behind, from a side and from below the controller's state says so (a storage plug), the cable's side toward it is a
     * run (no flange at the face: the controller draws the rest), and its shape reaches the face the cable meets, at the
     * cable's line (the block's middle), and runs on unbroken to the box; cut with a wrench, the socket goes; with no
     * cable, it is the box alone.
     */
    static void socket(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH));
        BlockState alone = helper.getBlockState(at);
        check(helper, MonitorControllerBlock.CABLED.values().stream().allMatch(side -> alone.getValue(side) == Plug.NONE)
                && MonitorControllerBlock.shapeOf(alone).bounds().minY > 10.9 / 16, "with no cable, the box alone");
        List<Direction> sides = List.of(Direction.SOUTH, Direction.EAST, Direction.DOWN, Direction.NORTH);
        for (Direction side : sides) {
            cable(helper, at.relative(side));
        }
        BlockState state = helper.getBlockState(at);
        for (Direction side : sides) {
            check(helper, state.getValue(MonitorControllerBlock.CABLED.get(side)) == Plug.STORAGE, "a storage cable " + side + " is plugged in: " + state);
            BlockState cable = helper.getBlockState(at.relative(side));
            check(helper, cable.getValue(StorageCableBlock.SIDES.get(side.getOpposite())) == StorageCableBlock.Side.CABLE,
                    "and the cable runs on into it: " + cable);
        }
        reaches(helper, state, sides);
        StorageCableBlock.cut(helper.getLevel(), helper.absolutePos(at.relative(Direction.EAST)), Direction.WEST, true);
        check(helper, helper.getBlockState(at).getValue(MonitorControllerBlock.CABLED.get(Direction.EAST)) == Plug.NONE, "cut, its east socket goes");
        helper.succeed();
    }

    /**
     * The game builds every state's cache once (on 26.3 at start; on 1.21.1, which the 1.21.1 port found, again each time a
     * player joins a server - 13 seconds for this block's 32,768 states, past the server's 15-second wait): each asks its
     * shape some twenty times. Built once by facing and the sides a cable is on, two states alike there are one shape, and
     * every state's cache is built again here in well under a second of this thread's own work: the fastest of three passes
     * (one alone, the code still cold, took 1,001 to 1,062 ms beside three other games, 2026-12-14).
     */
    static void stateCache(GameTestHelper helper) {
        BlockState a = TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.EAST)
                .setValue(MonitorControllerBlock.CABLED.get(Direction.NORTH), Plug.STORAGE).setValue(MonitorControllerBlock.CABLED.get(Direction.DOWN), Plug.AUDIO);
        BlockState b = a.setValue(dev.nookworks.machine.MachineBlockEntity.RUNNING, true)
                .setValue(MonitorControllerBlock.CABLED.get(Direction.NORTH), Plug.ENERGY).setValue(MonitorControllerBlock.CABLED.get(Direction.DOWN), Plug.STORAGE);
        List<BlockState> states = TecBlocks.MONITOR_CONTROLLER.get().getStateDefinition().getPossibleStates();
        java.lang.management.ThreadMXBean clock = java.lang.management.ManagementFactory.getThreadMXBean();
        long ms = Long.MAX_VALUE;
        for (int pass = 0; pass < 3; pass++) {
            long start = clock.getCurrentThreadCpuTime();
            for (BlockState state : states) {
                state.initCache();
            }
            ms = Math.min(ms, (clock.getCurrentThreadCpuTime() - start) / 1_000_000);
        }
        check(helper, ms < 1_000, "its " + states.size() + " states' caches built in " + ms + " ms");
        check(helper, MonitorControllerBlock.shapeOf(a) == MonitorControllerBlock.shapeOf(b), "cables on the same sides, one shape");
        helper.succeed();
    }

    /** Its shape reaches each of {@code sides} at the cable's line, and runs from the middle back to the wall and up into the box. */
    private static void reaches(GameTestHelper helper, BlockState state, List<Direction> sides) {
        net.minecraft.world.phys.shapes.VoxelShape shape = MonitorControllerBlock.shapeOf(state);
        for (Direction side : sides) {
            // the face it meets, a hair inside, at the cable's line
            net.minecraft.world.phys.Vec3 face = new net.minecraft.world.phys.Vec3(0.5, 0.5, 0.5).add(
                    side.getStepX() * 0.49, side.getStepY() * 0.49, side.getStepZ() * 0.49);
            check(helper, inside(shape, face), "its socket reaches the " + side + " face at the cable's line: " + state);
        }
        // unbroken from the middle back under the box, and up into it (the box against the south wall, over the middle)
        for (double z = 0.5; z <= 0.97; z += 0.05) {
            check(helper, inside(shape, new net.minecraft.world.phys.Vec3(0.5, 0.5, z)), "the spine and drop run back to the wall: " + z);
        }
        for (double y = 0.5; y <= 0.97; y += 0.05) {
            check(helper, inside(shape, new net.minecraft.world.phys.Vec3(0.5, y, 0.85)), "and up into the box: " + y);
        }
    }

    /**
     * A Storage Cable and Nookworks' Energy Cable joined to the controller at once, on two sides: each side says which
     * (storage, energy), its shape reaches both faces, and the controller takes power through the energy cable's side;
     * the energy cable switched off there with the wrench, or broken, its socket goes and the storage one stays; set down
     * again below, it is drawn there - and set down between cables, the controller reads both at once.
     */
    static void bothCables(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH));
        cable(helper, at.east());
        place(helper, at.west(), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        BlockState state = helper.getBlockState(at);
        check(helper, state.getValue(MonitorControllerBlock.CABLED.get(Direction.EAST)) == Plug.STORAGE, "the storage cable east: " + state);
        check(helper, state.getValue(MonitorControllerBlock.CABLED.get(Direction.WEST)) == Plug.ENERGY, "the energy cable west: " + state);
        check(helper, PipeSides.joined(helper.getBlockState(at.west()), Direction.EAST), "the energy cable joins it");
        reaches(helper, state, List.of(Direction.EAST, Direction.WEST));
        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN)) {
            check(helper, state.getValue(MonitorControllerBlock.CABLED.get(side)) == Plug.NONE, "nothing " + side + ": " + state);
        }
        // switched off at the cable with the wrench (its side to the controller), the socket goes; on again, it comes back
        PipeSides.toggle(helper.getLevel(), helper.absolutePos(at.west()), helper.getBlockState(at.west()), Direction.EAST);
        check(helper, helper.getBlockState(at).getValue(MonitorControllerBlock.CABLED.get(Direction.WEST)) == Plug.NONE,
                "the energy cable switched off there, its socket goes");
        PipeSides.toggle(helper.getLevel(), helper.absolutePos(at.west()), helper.getBlockState(at.west()), Direction.EAST);
        check(helper, helper.getBlockState(at).getValue(MonitorControllerBlock.CABLED.get(Direction.WEST)) == Plug.ENERGY,
                "on again, it is drawn again");
        helper.setBlock(at.west(), Blocks.AIR);
        state = helper.getBlockState(at);
        check(helper, state.getValue(MonitorControllerBlock.CABLED.get(Direction.WEST)) == Plug.NONE
                && state.getValue(MonitorControllerBlock.CABLED.get(Direction.EAST)) == Plug.STORAGE, "broken, its socket goes, the storage one stays: " + state);
        place(helper, at.below(), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        check(helper, helper.getBlockState(at).getValue(MonitorControllerBlock.CABLED.get(Direction.DOWN)) == Plug.ENERGY, "an energy cable below, drawn there");
        // set down between them, it reads both at once
        BlockPos second = new BlockPos(3, 2, 6);
        cable(helper, second.below());
        place(helper, second.east(), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        place(helper, second, TecBlocks.MONITOR_CONTROLLER.get().getStateForPlacement(
                new net.minecraft.world.item.context.BlockPlaceContext(helper.getLevel(), null, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new ItemStack(TecBlocks.MONITOR_CONTROLLER.get()), new net.minecraft.world.phys.BlockHitResult(
                                net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(second)), Direction.NORTH, helper.absolutePos(second), false))));
        BlockState placed = helper.getBlockState(second);
        check(helper, placed.getValue(MonitorControllerBlock.CABLED.get(Direction.DOWN)) == Plug.STORAGE
                && placed.getValue(MonitorControllerBlock.CABLED.get(Direction.EAST)) == Plug.ENERGY, "set down, both read: " + placed);
        helper.succeed();
    }

    /**
     * A world saved before the Storage Cable ran on into the controller and before the controller drew Nookworks' cable:
     * its storage side saved "true" loads as a storage plug, and at its first tick the cable's side saved as a plug toward
     * it is made a run, and an energy cable joined beside it, saved unseen ("false"), is drawn.
     */
    static void oldCables(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        check(helper, Plug.STORAGE.getSerializedName().equals("true") && Plug.NONE.getSerializedName().equals("false"),
                "an old save's sides read as they were saved");
        helper.setBlock(at.east(), TecBlocks.STORAGE_CABLE.get().defaultBlockState()
                .setValue(StorageCableBlock.SIDES.get(Direction.WEST), StorageCableBlock.Side.PLUG));
        helper.setBlock(at.west(), ModBlocks.ENERGY_CABLE.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(Direction.EAST), true));
        // set as an old world loads it: no shape updates round it
        helper.getLevel().setBlock(helper.absolutePos(at), TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState()
                .setValue(MonitorControllerBlock.FACING, Direction.NORTH)
                .setValue(MonitorControllerBlock.CABLED.get(Direction.EAST), Plug.STORAGE), net.minecraft.world.level.block.Block.UPDATE_CLIENTS
                | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
        helper.runAfterDelay(3, () -> {
            BlockState cable = helper.getBlockState(at.east());
            check(helper, cable.getValue(StorageCableBlock.SIDES.get(Direction.WEST)) == StorageCableBlock.Side.CABLE, "its plug made a run: " + cable);
            BlockState state = helper.getBlockState(at);
            check(helper, state.getValue(MonitorControllerBlock.CABLED.get(Direction.EAST)) == Plug.STORAGE
                    && state.getValue(MonitorControllerBlock.CABLED.get(Direction.WEST)) == Plug.ENERGY, "both drawn: " + state);
            helper.succeed();
        });
    }

    /**
     * A Monitor's stock bars are laid out with no piece over another - the fill, the track after it, both stopping either
     * side of the threshold's mark - for a bar empty, part full on either side of its mark, at the mark and full, low or
     * not, marked or not, so the screen draws them in one plane without their flickering; the pieces cover the whole bar
     * (with the mark), the fill from the left as far as the share. And the stock page's planes - its ground, the bars, the
     * text, the back of the deepest icon - stand each in front of the last by a clear step.
     */
    static void bars(GameTestHelper helper) {
        float left = 1.0F;
        float right = 3.0F;
        float top = 0.5F;
        float bottom = 0.6F;
        float half = 0.02F;
        for (double share : new double[] {0, 0.2, 0.49, 0.5, 0.51, 0.8, 1, 1.5}) {
            for (boolean marked : new boolean[] {false, true}) {
                for (boolean low : new boolean[] {false, true}) {
                    List<MonitorStockLayout.Box> boxes = new java.util.ArrayList<>();
                    MonitorStockLayout.bar(boxes, left, right, top, bottom, share, low, marked, half, 0.05F);
                    String what = "share " + share + (marked ? ", marked" : "") + (low ? ", low" : "") + ": " + boxes;
                    double area = 0;
                    for (int i = 0; i < boxes.size(); i++) {
                        MonitorStockLayout.Box a = boxes.get(i);
                        check(helper, a.x1() > a.x0() && a.y1() > a.y0(), "no empty piece, " + what);
                        for (int j = i + 1; j < boxes.size(); j++) {
                            MonitorStockLayout.Box b = boxes.get(j);
                            float w = Math.min(a.x1(), b.x1()) - Math.max(a.x0(), b.x0());
                            float h = Math.min(a.y1(), b.y1()) - Math.max(a.y0(), b.y0());
                            check(helper, w <= 1e-6F || h <= 1e-6F, "pieces " + a + " and " + b + " overlap, " + what);
                        }
                        // within the bar's own rows, how much of it is covered
                        area += (a.x1() - a.x0()) * (Math.min(a.y1(), bottom) - Math.max(a.y0(), top));
                    }
                    check(helper, Math.abs(area - (right - left) * (bottom - top)) < 1e-5, "the whole bar covered, " + what);
                    float end = left + (float) Math.clamp(share, 0, 1) * (right - left);
                    int fill = low ? MonitorStockLayout.FULL_LOW : MonitorStockLayout.FULL;
                    for (MonitorStockLayout.Box box : boxes) {
                        if (box.colour() == fill) {
                            check(helper, box.x0() >= left - 1e-6F && box.x1() <= end + 1e-6F, "the fill only as far as the share, " + what);
                        } else if (box.colour() == MonitorStockLayout.TRACK) {
                            check(helper, box.x0() >= end - 1e-6F, "the track only after the fill, " + what);
                        }
                    }
                    check(helper, boxes.stream().anyMatch(box -> box.colour() == MonitorStockLayout.MARK) == marked, "the mark as set, " + what);
                }
            }
        }
        // up close as before; farther off the gaps grow with the depth buffer's steps (about distance squared over 0.05 x
        // 2^24 under a shader pack), at least twice them out to the farthest a screen is drawn, never past half a block
        check(helper, MonitorRenderer.spread(0) == 1 && MonitorRenderer.spread(24) == 1, "the layers' gaps as they were up close");
        float last = 1;
        for (int distance = 8; distance <= 128; distance += 8) {
            float spread = MonitorRenderer.spread(distance);
            check(helper, spread >= last, "the gaps never narrower farther off, at " + distance);
            last = spread;
            float[] planes = MonitorRenderer.stockPlanes(spread);
            double step = (double) distance * distance / (0.05 * (1 << 24));
            for (int i = 1; i < planes.length; i++) {
                check(helper, planes[i] - planes[i - 1] >= Math.max(0.0015F, 2 * step),
                        "the stock page's plane " + i + " clear of the last at " + distance + ": " + java.util.Arrays.toString(planes));
            }
            check(helper, planes[0] >= 2 * step, "the ground clear of the panels' face at " + distance);
            check(helper, planes[planes.length - 1] <= 0.5F, "the layers within half a block of the face at " + distance);
        }
        helper.succeed();
    }

    /**
     * The Stock Sensor's icon fits its slot as the add-on's other small blocks do: every corner of its item model, as the
     * inventory shows it, at least half a pixel inside the slot's sixteen and narrower than a full block's icon (about
     * 7.07 each side of the middle at 0.625), and the whole within half a pixel of the slot's middle. Drawn half as large
     * again as a block, it was larger than a full machine and ran past the slot's edge, its plate's corner cut off.
     */
    static void sensorIcon(GameTestHelper helper) {
        com.google.gson.JsonObject gui = SteelTests.model("item/stock_sensor").getAsJsonObject("display").getAsJsonObject("gui");
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (org.joml.Vector3f corner : SteelTests.corners(SteelTests.model("block/stock_sensor_item"), gui)) {
            minX = Math.min(minX, corner.x);
            maxX = Math.max(maxX, corner.x);
            minY = Math.min(minY, corner.y);
            maxY = Math.max(maxY, corner.y);
        }
        String box = "x " + minX + ".." + maxX + ", y " + minY + ".." + maxY;
        check(helper, minY >= -7.5F && maxY <= 7.5F && minX >= -7.5F && maxX <= 7.5F, "its icon half a pixel inside the slot: " + box);
        check(helper, maxX - minX < 14.1F, "its icon narrower than a full block's: " + box);
        check(helper, Math.abs(minX + maxX) / 2 <= 0.5F && Math.abs(minY + maxY) / 2 <= 0.5F, "its icon on the slot's middle: " + box);
        helper.succeed();
    }

    private static boolean inside(net.minecraft.world.phys.shapes.VoxelShape shape, net.minecraft.world.phys.Vec3 point) {
        return shape.toAabbs().stream().anyMatch(box -> box.contains(point));
    }
}

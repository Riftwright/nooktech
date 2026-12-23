package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.jspecify.annotations.Nullable;

import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.client.EnchantmentExtractorScreen;
import dev.nooktech.client.QuarryScreen;
import dev.nooktech.client.TecHintTooltips;
import dev.nooktech.compat.jade.JadeTargets;
import dev.nooktech.compat.jade.TecJadeConfigs;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.farm.FeederBlockEntity;
import dev.nooktech.fishing.FishingMachineBlockEntity;
import dev.nooktech.hopper.HopperStatus;
import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nooktech.hopper.LongHopperOutletBlock;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.hopper.OutletStatus;
import dev.nooktech.kinetic.MotorMenu;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.power.FaceMode;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.quarry.QuarryMenu;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.DesulfurizerBlockEntity;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nooktech.zipline.ZiplineAnchorBlock;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.machine.Readout;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.menu.tab.LiquidTab;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabSlot;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The add-on's screens and Jade lines: every layout's slots where its machine has them, the client knowing each slot's
 * rule as the server does (no shift-click shown that the next sync takes back), a bottle place holding one bottle, the
 * statuses saying what is missing, Jade reading every block (a part as its whole) in the screen's words, and every text
 * they show written in every language.
 */
final class ScreenTests {
    private static final String[] LANGUAGES = {"en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br"};

    static void register() {
        test("machine_screens_lay_out_their_machines_slots", ScreenTests::layouts);
        test("machine_screens_take_on_the_client_what_their_machines_take", ScreenTests::clientSlots);
        test("machine_screens_keep_an_enchantments_level_when_its_name_is_cut", ScreenTests::extractorRows);
        test("a_bottle_place_holds_one_bottle", ScreenTests::bottles);
        test("every_machine_opens_its_screen_to_a_click_and_takes_nothing_by_it", ScreenTests::clicksTakeNothing);
        test("a_motor_opens_its_screen_after_an_items_own_use_on_it", ScreenTests::motorAfterItems);
        test("machine_statuses_say_what_is_missing", 40, ScreenTests::statuses);
        test("the_feeder_says_why_it_does_not_feed", 40, ScreenTests::feeder);
        test("jade_reads_a_machine_as_its_screen_does", 40, ScreenTests::jadeLines);
        test("jade_reads_every_block_without_a_screen", ScreenTests::readouts);
        test("jade_reads_a_part_as_its_whole", ScreenTests::wholes);
        test("every_screen_and_jade_text_is_written_in_every_language", ScreenTests::texts);
        test("machine_screens_write_a_wait_in_its_two_largest_units", ScreenTests::durations);
        test("machine_screens_say_when_a_battery_fills_or_empties", ScreenTests::chargeTimes);
        test("machine_screens_mark_where_results_leave", ScreenTests::belowMarks);
        test("machine_screens_say_where_a_furnace_is_not_built", ScreenTests::unbuilt);
        test("machine_screens_motor_redstone_button_holds_its_run", 240, ScreenTests::motorRedstone);
        test("machine_screens_show_an_inventory_only_with_slots_to_fill", ScreenTests::inventories);
        test("machine_screens_show_where_the_placer_sets_and_frame_its_next_block", ScreenTests::placerScreen);
        test("sorting_tunnel_screens_take_on_the_client_what_the_tunnel_takes", ScreenTests::tunnelSlots);
        test("sorting_tunnel_picker_registers_into_the_list_pressed", ScreenTests::tunnelPicker);
        test("sorting_tunnel_picker_takes_a_jei_drag_as_its_sample", ScreenTests::tunnelPickerGhost);
    }

    /**
     * The Sorting Tunnels' screens (dev.nooktech.conveyor.SortingTunnelMenu): the client's stand-in, made from what the
     * opening sends, has the server's slots - its lists of the tunnel's size, the picker's sample, what waits shown - and
     * judges every item as the server does in each of them (none is ever put in: they are ghosts); an item clicked into a
     * list registers the same copy on both; and the same shift-click from the inventory registers the same entries on both
     * (the right list first, nothing twice), the picker's sample instead while it is open.
     */
    static void tunnelSlots(GameTestHelper helper) {
        List<ItemStack> probes = BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(stack -> !stack.isEmpty()).toList();
        List<ItemStack> samples = List.of(new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COBBLESTONE, 64),
                new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(ModItems.GOLD_SORTER_GEAR.get()), new ItemStack(Items.OAK_PLANKS, 8));
        List<String> wrong = new ArrayList<>();
        int z = 1;
        for (Block block : List.of(TecBlocks.SORTING_TUNNEL.get(), TecBlocks.PRECISION_SORTING_TUNNEL.get())) {
            BlockPos pos = new BlockPos(2, 1, z);
            z += 2;
            helper.setBlock(pos, block.defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
            dev.nooktech.conveyor.SortingTunnelBlockEntity tunnel = helper.getBlockEntity(pos, dev.nooktech.conveyor.SortingTunnelBlockEntity.class);
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            Player other = helper.makeMockPlayer(GameType.SURVIVAL);
            dev.nooktech.conveyor.SortingTunnelMenu server = new dev.nooktech.conveyor.SortingTunnelMenu(1, player.getInventory(), tunnel);
            var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
            tunnel.writeClientSideData(server, buf);
            dev.nooktech.conveyor.SortingTunnelMenu client = dev.nooktech.conveyor.SortingTunnelMenu.client(1, other.getInventory(), buf);
            if (client.slots.size() != server.slots.size() || client.tier() != server.tier()) {
                wrong.add(name + ": " + client.slots.size() + " slots on the screen, " + server.slots.size() + " in the tunnel");
                continue;
            }
            int lists = 2 * dev.nooktech.conveyor.SortingTunnelBlockEntity.LIST;
            if (server.inventoryStart() != lists + 2 || server.slots.size() != lists + 2 + Inventory.INVENTORY_SIZE) {
                wrong.add(name + ": its lists should be " + lists + " slots, then the sample and the waiting one, then the inventory");
            }
            for (int index = 0; index < server.inventoryStart(); index++) {
                if (server.slots.get(index).isActive() != client.slots.get(index).isActive()) {
                    wrong.add(name + " slot " + index + " shown on one side only");
                }
                for (ItemStack probe : probes) {
                    if (server.slots.get(index).mayPlace(probe) || client.slots.get(index).mayPlace(probe)) {
                        wrong.add(name + " slot " + index + " takes " + probe + " in");
                        break;
                    }
                }
            }
            // an item clicked into a list: the same copy on both, the item kept in hand
            int leftFirst = lists / 2;
            for (dev.nooktech.conveyor.SortingTunnelMenu menu : List.of(server, client)) {
                menu.setCarried(new ItemStack(Items.GOLD_INGOT, 5));
                menu.clicked(leftFirst, 0, ContainerInput.PICKUP, menu == server ? player : other);
            }
            if (!ItemStack.matches(server.slots.get(leftFirst).getItem(), client.slots.get(leftFirst).getItem())
                    || server.slots.get(leftFirst).getItem().getCount() != 1 || server.getCarried().getCount() != 5) {
                wrong.add(name + ": a click into its left list registered " + server.slots.get(leftFirst).getItem() + ", shown "
                        + client.slots.get(leftFirst).getItem());
            }
            server.setCarried(ItemStack.EMPTY);
            client.setCarried(ItemStack.EMPTY);
            // shift-clicks from the inventory, each the same on both sides, nothing taken out of it
            int from = server.inventoryStart();
            for (ItemStack sample : samples) {
                player.getInventory().setItem(9, sample.copy());
                other.getInventory().setItem(9, sample.copy());
                server.quickMoveStack(player, from);
                client.quickMoveStack(other, from);
                if (player.getInventory().getItem(9).getCount() != sample.getCount()) {
                    wrong.add(name + ": a shift-click took " + sample + " out of the inventory");
                }
            }
            for (int index = 0; index < lists; index++) {
                if (!ItemStack.matches(server.slots.get(index).getItem(), client.slots.get(index).getItem())) {
                    wrong.add(name + " slot " + index + " holds " + client.slots.get(index).getItem() + " on the screen, "
                            + server.slots.get(index).getItem() + " in the tunnel");
                }
            }
            if (!tunnel.rightList().getItem(0).is(Items.IRON_INGOT) || !tunnel.rightList().getItem(1).is(Items.COBBLESTONE)
                    || !tunnel.rightList().getItem(4).is(Items.OAK_PLANKS)) {
                wrong.add(name + ": shift-clicked into its right list in turn, iron once: " + tunnel.rightList().getItem(0) + ", "
                        + tunnel.rightList().getItem(1) + ", " + tunnel.rightList().getItem(4));
            }
            // an item dragged from JEI onto an entry (TecNetwork.Ghost): set as a click would, a copy of one; nowhere else
            player.containerMenu = server;
            player.setPos(helper.absoluteVec(Vec3.atCenterOf(pos)));
            boolean ghosted = dev.nooktech.TecNetwork.ghostSet(player, new dev.nooktech.TecNetwork.Ghost(server.containerId, 2, new ItemStack(Items.DIAMOND, 5)));
            boolean elsewhere = dev.nooktech.TecNetwork.ghostSet(player, new dev.nooktech.TecNetwork.Ghost(server.containerId, server.inventoryStart(),
                    new ItemStack(Items.DIAMOND)));
            if (!ghosted || !tunnel.rightList().getItem(2).is(Items.DIAMOND) || tunnel.rightList().getItem(2).getCount() != 1 || elsewhere) {
                wrong.add(name + ": a JEI ghost should set an entry, and nothing else: " + tunnel.rightList().getItem(2) + ", " + elsewhere);
            }
            if (tunnel.tier().configurable) {
                // the picker open: a shift-click is its sample, on both, the lists hidden
                for (dev.nooktech.conveyor.SortingTunnelMenu menu : List.of(server, client)) {
                    menu.pickerButton(menu == server ? player : other, dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_PICKER_OPEN);
                }
                player.getInventory().setItem(9, new ItemStack(Items.BIRCH_PLANKS, 4));
                other.getInventory().setItem(9, new ItemStack(Items.BIRCH_PLANKS, 4));
                server.quickMoveStack(player, from);
                client.quickMoveStack(other, from);
                if (!server.sample().is(Items.BIRCH_PLANKS) || !client.sample().is(Items.BIRCH_PLANKS) || server.slots.get(0).isActive()
                        || client.slots.get(0).isActive()) {
                    wrong.add(name + ": with the picker open a shift-click is its sample, the lists hidden: " + server.sample());
                }
            }
        }
        check(helper, wrong.isEmpty(), wrong.size() + " wrong on the tunnels' screens, such as " + wrong.stream().limit(12).toList());
        helper.succeed();
    }

    /**
     * The Precision Sorting Tunnel's tag picker (Nookworks' TagPicker, its Register buttons the left list's first): what is
     * ticked goes into the list whose Register is pressed - the mod's entry, then the tags' - the same on the server and on
     * the client's copy, which applies each press as it sends it; one that list holds already is not put in twice, while
     * one held by the other list still may be (shown taken, not locked); a full list takes nothing; every Register closes
     * the picker. The plain Sorting Tunnel has none: its buttons do nothing there.
     */
    static void tunnelPicker(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int z = 1;
        for (Block block : List.of(TecBlocks.SORTING_TUNNEL.get(), TecBlocks.PRECISION_SORTING_TUNNEL.get())) {
            BlockPos pos = new BlockPos(2, 1, z);
            z += 2;
            helper.setBlock(pos, block.defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
            dev.nooktech.conveyor.SortingTunnelBlockEntity tunnel = helper.getBlockEntity(pos, dev.nooktech.conveyor.SortingTunnelBlockEntity.class);
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            Player other = helper.makeMockPlayer(GameType.SURVIVAL);
            dev.nooktech.conveyor.SortingTunnelMenu server = new dev.nooktech.conveyor.SortingTunnelMenu(1, player.getInventory(), tunnel);
            var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
            tunnel.writeClientSideData(server, buf);
            dev.nooktech.conveyor.SortingTunnelMenu client = dev.nooktech.conveyor.SortingTunnelMenu.client(1, other.getInventory(), buf);
            List<dev.nooktech.conveyor.SortingTunnelMenu> both = List.of(server, client);
            Consumer<Integer> press = id -> both.forEach(menu -> menu.clickMenuButton(menu == server ? player : other, id));
            Consumer<ItemStack> sample = stack -> {
                player.getInventory().setItem(9, stack.copy());
                other.getInventory().setItem(9, stack.copy());
                both.forEach(menu -> menu.quickMoveStack(menu == server ? player : other, menu.inventoryStart()));
            };
            if (!tunnel.tier().configurable) {
                press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_PICKER_OPEN);
                if (server.picking() || client.picking()) {
                    wrong.add(name + ": a plain tunnel has no picker, yet it opened");
                }
                continue;
            }
            // birch planks: its mod and the planks tag ticked, into the left list
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_PICKER_OPEN);
            sample.accept(new ItemStack(Items.BIRCH_PLANKS, 4));
            int planks = server.picker().choices().indexOf(net.minecraft.tags.ItemTags.PLANKS);
            if (planks < 0 || !server.picker().choices().equals(client.picker().choices())) {
                wrong.add(name + ": birch planks should offer the planks tag on both: " + server.picker().choices());
                continue;
            }
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_CHOOSE_MOD);
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_CHOOSE + planks);
            if (!server.picker().modChosen() || !client.picker().modChosen() || !server.picker().chosen(planks) || !client.picker().chosen(planks)) {
                wrong.add(name + ": the mod and the planks tag should be ticked on both");
            }
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_REGISTER_LEFT);
            for (dev.nooktech.conveyor.SortingTunnelMenu menu : both) {
                String side = menu == server ? "the tunnel" : "the screen";
                if (!"minecraft".equals(dev.nookworks.sorter.SorterTags.modOf(menu.leftList().getItem(0)))
                        || !net.minecraft.tags.ItemTags.PLANKS.equals(dev.nookworks.sorter.SorterTags.of(menu.leftList().getItem(1)))
                        || menu.free(menu.rightList()) != dev.nooktech.conveyor.SortingTunnelBlockEntity.LIST || menu.picking()) {
                    wrong.add(name + ": Register left should put the mod, then the tag, in the left list and close, in " + side + ": "
                            + menu.leftList().getItem(0) + ", " + menu.leftList().getItem(1) + ", picking " + menu.picking());
                }
            }
            // the same again into the left list: nothing twice
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_PICKER_OPEN);
            sample.accept(new ItemStack(Items.BIRCH_PLANKS));
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_CHOOSE + planks);
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_REGISTER_LEFT);
            if (server.free(tunnel.leftList()) != dev.nooktech.conveyor.SortingTunnelBlockEntity.LIST - 2 || server.picking()) {
                wrong.add(name + ": a tag the left list holds should not go in it twice: " + server.free(tunnel.leftList()) + " free");
            }
            // into the right list: taken by the left, not locked
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_PICKER_OPEN);
            sample.accept(new ItemStack(Items.BIRCH_PLANKS));
            if (!server.picker().taken(net.minecraft.tags.ItemTags.PLANKS, "minecraft") || !client.picker().taken(net.minecraft.tags.ItemTags.PLANKS, "minecraft")) {
                wrong.add(name + ": the planks tag should show taken on both");
            }
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_CHOOSE + planks);
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_REGISTER_RIGHT);
            if (!net.minecraft.tags.ItemTags.PLANKS.equals(dev.nookworks.sorter.SorterTags.of(tunnel.rightList().getItem(0)))
                    || !ItemStack.matches(tunnel.rightList().getItem(0), client.rightList().getItem(0))) {
                wrong.add(name + ": Register right should put the planks tag in the right list too: " + tunnel.rightList().getItem(0));
            }
            // a full right list takes nothing
            for (int i = 1; i < dev.nooktech.conveyor.SortingTunnelBlockEntity.LIST; i++) {
                tunnel.rightList().setItem(i, new ItemStack(Items.STONE));
                client.rightList().setItem(i, new ItemStack(Items.STONE));
            }
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_PICKER_OPEN);
            sample.accept(new ItemStack(Items.OAK_LOG));
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_CHOOSE_MOD);
            press.accept(dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_REGISTER_RIGHT);
            if (server.free(tunnel.rightList()) != 0 || !tunnel.rightList().getItem(1).is(Items.STONE) || server.picking() || client.picking()) {
                wrong.add(name + ": a full right list should take nothing, the picker closed");
            }
        }
        check(helper, wrong.isEmpty(), wrong.size() + " wrong on the tunnel's tag picker, such as " + wrong.stream().limit(12).toList());
        helper.succeed();
    }

    /**
     * An item dragged from JEI onto the Precision Sorting Tunnel's picker sample (TecNetwork.Ghost; the client's menu takes
     * it through the same setGhost as it sends it, dev.nooktech.compat.recipes.TecDrops): only while the picker is open, then
     * the sample on both sides - a copy of one, what was ticked for the sample before cleared on both, its tags offered
     * alike - as on Nookworks' Precision Sorter. The lists take no drop while the picker covers them; the picker shut, the
     * sample slot takes none; a plain tunnel's never does.
     */
    static void tunnelPickerGhost(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int z = 1;
        for (Block block : List.of(TecBlocks.SORTING_TUNNEL.get(), TecBlocks.PRECISION_SORTING_TUNNEL.get())) {
            BlockPos pos = new BlockPos(2, 1, z);
            z += 2;
            helper.setBlock(pos, block.defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
            dev.nooktech.conveyor.SortingTunnelBlockEntity tunnel = helper.getBlockEntity(pos, dev.nooktech.conveyor.SortingTunnelBlockEntity.class);
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            Player other = helper.makeMockPlayer(GameType.SURVIVAL);
            dev.nooktech.conveyor.SortingTunnelMenu server = new dev.nooktech.conveyor.SortingTunnelMenu(1, player.getInventory(), tunnel);
            var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
            tunnel.writeClientSideData(server, buf);
            dev.nooktech.conveyor.SortingTunnelMenu client = dev.nooktech.conveyor.SortingTunnelMenu.client(1, other.getInventory(), buf);
            List<dev.nooktech.conveyor.SortingTunnelMenu> both = List.of(server, client);
            player.containerMenu = server;
            player.setPos(helper.absoluteVec(Vec3.atCenterOf(pos)));
            int sampleSlot = server.sampleSlot();
            // a drop as TecDrops makes it: the client's menu first, then the server from the packet
            java.util.function.BiPredicate<Integer, ItemStack> drop = (slot, stack) -> {
                boolean shown = client.picker().takesGhost(slot) || !client.picking() && slot < 2 * dev.nooktech.conveyor.SortingTunnelBlockEntity.LIST;
                boolean onClient = shown && client.setGhost(slot, stack);
                boolean onServer = dev.nooktech.TecNetwork.ghostSet(player, new dev.nooktech.TecNetwork.Ghost(server.containerId, slot, stack.copyWithCount(1)));
                if (onClient != onServer) {
                    wrong.add(name + ": a drop onto slot " + slot + " taken on " + (onClient ? "the screen" : "the tunnel") + " only");
                }
                return onServer;
            };
            if (drop.test(sampleSlot, new ItemStack(Items.OAK_PLANKS)) || !server.sample().isEmpty() || !client.sample().isEmpty()) {
                wrong.add(name + ": the picker shut, its sample slot should take no drop: " + server.sample());
            }
            both.forEach(menu -> menu.clickMenuButton(menu == server ? player : other, dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_PICKER_OPEN));
            if (!tunnel.tier().configurable) {
                if (drop.test(sampleSlot, new ItemStack(Items.OAK_PLANKS)) || !server.sample().isEmpty()) {
                    wrong.add(name + ": a plain tunnel has no picker, yet its sample took a drop");
                }
                continue;
            }
            // birch planks shift-clicked in, its mod and the planks tag ticked; then oak planks dropped from JEI
            player.getInventory().setItem(9, new ItemStack(Items.BIRCH_PLANKS, 4));
            other.getInventory().setItem(9, new ItemStack(Items.BIRCH_PLANKS, 4));
            both.forEach(menu -> menu.quickMoveStack(menu == server ? player : other, menu.inventoryStart()));
            int planks = server.picker().choices().indexOf(net.minecraft.tags.ItemTags.PLANKS);
            if (planks < 0) {
                wrong.add(name + ": birch planks should offer the planks tag: " + server.picker().choices());
                continue;
            }
            both.forEach(menu -> menu.clickMenuButton(menu == server ? player : other, dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_CHOOSE_MOD));
            both.forEach(menu -> menu.clickMenuButton(menu == server ? player : other, dev.nooktech.conveyor.SortingTunnelMenu.BUTTON_CHOOSE + planks));
            boolean taken = drop.test(sampleSlot, new ItemStack(Items.OAK_PLANKS, 5));
            for (dev.nooktech.conveyor.SortingTunnelMenu menu : both) {
                String side = menu == server ? "the tunnel" : "the screen";
                if (!taken || !menu.sample().is(Items.OAK_PLANKS) || menu.sample().getCount() != 1 || !menu.picking()) {
                    wrong.add(name + ": a drop onto the open picker's sample should make one oak planks the sample, in " + side + ": " + menu.sample());
                }
                if (menu.picker().modChosen() || menu.picker().anyChosen()) {
                    wrong.add(name + ": a dropped sample should clear what was ticked, in " + side);
                }
            }
            if (!server.picker().choices().equals(client.picker().choices()) || !server.picker().choices().contains(net.minecraft.tags.ItemTags.PLANKS)) {
                wrong.add(name + ": the dropped sample's tags should be offered alike: " + server.picker().choices() + ", " + client.picker().choices());
            }
            // the lists, hidden under the picker, take no drop
            if (drop.test(0, new ItemStack(Items.DIAMOND)) || !tunnel.rightList().getItem(0).isEmpty() || !tunnel.leftList().getItem(0).isEmpty()) {
                wrong.add(name + ": a list under the open picker should take no drop");
            }
            for (int slot = 0; slot < server.slots.size(); slot++) {
                if (server.picker().takesGhost(slot) != (slot == sampleSlot) || client.picker().takesGhost(slot) != (slot == sampleSlot)) {
                    wrong.add(name + ": only the sample slot should take a drop with the picker open, not slot " + slot);
                    break;
                }
            }
        }
        check(helper, wrong.isEmpty(), wrong.size() + " wrong on the tunnel picker's JEI drop, such as " + wrong.stream().limit(12).toList());
        helper.succeed();
    }

    /**
     * A screen shows the player's inventory only where there are slots to move things into: a battery's and the Power
     * Meter's end under their status display, their menus holding no slot at all; every other machine's as before.
     */
    static void inventories(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<String> wrong = new ArrayList<>();
        for (TecLayout layout : TecMachineMenu.LAYOUTS) {
            TecMachineMenu menu = new TecMachineMenu(0, player.getInventory(), layout, TecMachineMenu.clientSlots(layout, helper.getLevel().recipeAccess()),
                    TecMachineMenu.clientData(), null);
            // the machine's slots, the player's inventory, and the Liquid tab's two where the machine has tanks
            int slots = layout.slotCount() + (layout.hasInventory() ? Inventory.INVENTORY_SIZE : 0) + (layout.hasLiquids() ? 2 : 0);
            if (menu.slots.size() != slots) {
                wrong.add(layout.name() + ": " + menu.slots.size() + " slots, not " + slots);
            }
            boolean bare = layout == TecLayout.BATTERY || layout == TecLayout.POWER_METER;
            if (bare == layout.hasInventory() || bare != (layout.inventoryY() < 0)
                    || layout.height() != (bare ? layout.statusY() + 19 : TecLayout.HEIGHT + layout.bayBottom() - TecLayout.BAY_BOTTOM)) {
                wrong.add(layout.name() + ": an inventory " + (layout.hasInventory() ? "shown" : "not shown") + ", " + layout.height() + " high");
            }
        }
        check(helper, wrong.isEmpty(), "screens with an inventory to no purpose, or without one they need: " + wrong);
        helper.succeed();
    }

    /**
     * The Block Placer's screen, the Block Breaker's mirror: its nine slots of blocks where inputs stand, its arrow seven
     * pixels after their frames, and seven after that, where a result would stand, its window onto the space in front of
     * it - where its blocks go. The slot it sets from next is framed (its extra figure, synced to the screen): the first
     * that holds a block, wherever that is in the grid; none while it holds none. Its energy figure is its cost a block,
     * so its power a tick (the energy hover's "Uses", its No-power line) is that over its beat - 20 FE a block, one every
     * four ticks, 5 FE/t, an odd cost rounded up - where every other machine's figure is a tick's already.
     */
    static void placerScreen(GameTestHelper helper) {
        TecLayout layout = TecLayout.BLOCK_PLACER;
        int framesEnd = layout.spots().stream().mapToInt(TecLayout.Spot::x).max().orElse(0) + 17;
        check(helper, layout.spots().stream().noneMatch(spot -> spot.output() || spot.fitting()) && layout.spots().getFirst().x() == TecLayout.INPUT_X,
                "its slots of blocks should stand where inputs do");
        check(helper, layout.gauge() == TecLayout.Gauge.ARROW && framesEnd + 7 == layout.gaugeX() && layout.viewX() - 1 == layout.gaugeX() + 24 + 7,
                "its arrow seven pixels after its slots' frames, its window's frame seven after the arrow: arrow at " + layout.gaugeX()
                        + ", window at " + layout.viewX());
        TecMachineBlockEntity placer = machine(helper, TecBlocks.BLOCK_PLACER.get(), new BlockPos(1, 1, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TecMachineMenu menu = new TecMachineMenu(0, player.getInventory(), layout, placer, TecMachineMenu.data(placer), placer);
        check(helper, menu.extra() == -1, "with no block in it, no slot should be framed: " + menu.extra());
        placer.setItem(4, new ItemStack(Items.STONE, 3));
        check(helper, menu.extra() == 4, "its one block's slot should be framed: " + menu.extra());
        placer.setItem(2, new ItemStack(Items.OAK_LOG));
        check(helper, menu.extra() == 2, "the first slot holding a block should be framed, not the one filled first: " + menu.extra());
        placer.setItem(2, ItemStack.EMPTY);
        check(helper, menu.extra() == 4, "that slot emptied, the frame should move on to the next block: " + menu.extra());
        check(helper, menu.energyRate() == BlockPlacerBlockEntity.cost(), "its screen should get its cost a block: " + menu.energyRate());
        check(helper, layout.perTick(BlockPlacerBlockEntity.FE_PER_BLOCK) == 5 && layout.perTick(30) == 8 && layout.perTick(0) == 0,
                "20 FE a block every four ticks is 5 FE/t, 30 FE nearly 8: " + layout.perTick(BlockPlacerBlockEntity.FE_PER_BLOCK));
        check(helper, TecLayout.WIRE_DRAWER.perTick(20) == 20 && TecLayout.BLOCK_BREAKER.perTick(120) == 120,
                "any other machine's figure is its power a tick already");
        helper.succeed();
    }

    /**
     * A wait as a screen writes it (TecText#duration): its two largest units, the second in two digits, the first with its
     * thousands marked, rounded up to the whole second - a wait not over never reads 0s - and in the player's own words
     * for the units: 4m 05s in English as before, 4分05秒 in Japanese, as the lang files have them.
     */
    static void durations(GameTestHelper helper) {
        long[] ticks = {0, 1, 240, 1_199, 4_900, 71_999, 159_600, 3_672_000, -20, 40_000_000_000L};
        Component[] reads = {time("s", "0"), time("s", "1"), time("s", "12"), time("ms", TecText.number(1), "00"), time("ms", TecText.number(4), "05"),
                time("hm", TecText.number(1), "00"), time("hm", TecText.number(2), "13"), time("hm", TecText.number(51), "00"), time("s", "0"),
                time("hm", TecText.number(555_555), "33")};
        for (int i = 0; i < ticks.length; i++) {
            check(helper, TecText.duration(ticks[i]).equals(reads[i]), ticks[i] + " ticks should read " + reads[i] + ": " + TecText.duration(ticks[i]));
        }
        ResourceManager packs = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                helper.getLevel().getServer().getServerResources().resourceManager().listPacks().toList());
        Map<String, List<String>> written = Map.of("en_us", List.of("12s", "4m 05s", "2h 13m"), "ja_jp", List.of("12秒", "4分05秒", "2時間13分"));
        long[] waits = {240, 4_900, 159_600};
        written.forEach((code, words) -> {
            JsonObject table = lang(packs, "nooktech", code);
            for (int i = 0; i < waits.length; i++) {
                String read = table == null ? null : written(table, TecText.duration(waits[i]));
                check(helper, words.get(i).equals(read), code + ": " + waits[i] + " ticks should read " + words.get(i) + ": " + read);
            }
        });
        helper.succeed();
    }

    /** A wait as TecText#duration writes it: its unit's time key ({@code s}, {@code ms}, {@code hm}) with its figures. */
    private static Component time(String unit, Object... figures) {
        return Component.translatable("gui.nooktech.time." + unit, figures);
    }

    /** A time key's words in a language's {@code table} with its figures in place (its words hold nothing but %s); null for none. */
    private static @Nullable String written(JsonObject table, Component text) {
        return text.getContents() instanceof TranslatableContents t && table.has(t.getKey())
                ? String.format(Locale.ROOT, table.get(t.getKey()).getAsString(),
                        java.util.Arrays.stream(t.getArgs()).map(a -> a instanceof Component c ? c.getString() : a).toArray()) : null;
    }

    /**
     * A battery's time to full or empty (TecText#chargeTime), its screen's and its Jade line's: at last tick's flow,
     * rounded up so a battery not yet full never reads "Full in 0s"; nothing while it holds steady, is full and still
     * taking in, or is empty and still giving out.
     */
    static void chargeTimes(GameTestHelper helper) {
        chargeTime(helper, TecText.chargeTime(0, 1_000, 10), "gui.nooktech.battery.full_in", time("s", "5"));
        chargeTime(helper, TecText.chargeTime(990, 1_000, 3), "gui.nooktech.battery.full_in", time("s", "1"));
        chargeTime(helper, TecText.chargeTime(6_000, 1_000_000, -50), "gui.nooktech.battery.empty_in", time("s", "6"));
        chargeTime(helper, TecText.chargeTime(1_000_000_000, 2_000_000_000, 1_000), "gui.nooktech.battery.full_in", time("hm", TecText.number(13), "53"));
        check(helper, TecText.chargeTime(1_000, 1_000, 10) == null && TecText.chargeTime(0, 1_000, -10) == null
                && TecText.chargeTime(500, 1_000, 0) == null, "no time while it holds steady, full or empty");
        helper.succeed();
    }

    private static void chargeTime(GameTestHelper helper, @Nullable Component line, String key, Component time) {
        check(helper, line != null && line.getContents() instanceof TranslatableContents t && t.getKey().equals(key) && t.getArgs().length == 1
                && time.equals(t.getArgs()[0]), "should read " + key + " " + time + ": " + line);
    }

    /**
     * Every machine that hands its results down - into the container below, or out of it with none there - has
     * Nookworks' mark for it under them, as Nookworks' machines have (it was on three of the twelve): centred under them,
     * three pixels under the lowest one's frame, in the bay. Only results that fill the bay to its foot go without one;
     * a machine that hands nothing down has none. Its words: a brick furnace's results wait for a hopper with nothing
     * below, every other machine's drop out (Nookworks' own words).
     */
    static void belowMarks(GameTestHelper helper) {
        // each machine with results it hands down (machine.OutputBuffer, flushed below), and those whose results leave no
        // room under them: a grid of nine, or the Enchantment Extractor's row along the deeper bay's foot. The
        // Desulfurizer puffs its dust out of its flue, and the battery, Feeder, Placer, Meter, Quarry and Chunk Loader
        // make nothing to hand down.
        Set<TecLayout> handsDown = Set.of(TecLayout.ELECTRIC_SIFTER, TecLayout.FISHING_MACHINE, TecLayout.AUTO_BREWER, TecLayout.ENCHANTER,
                TecLayout.ENCHANTMENT_EXTRACTOR, TecLayout.WIRE_DRAWER, TecLayout.PUMPKIN_CARVER, TecLayout.AUTO_CRAFTER, TecLayout.BLOCK_BREAKER,
                TecLayout.COKE_OVEN, TecLayout.BLAST_FURNACE, TecLayout.SINTER_MACHINE, TecLayout.LIME_KILN, TecLayout.CONVERTER, TecLayout.ARC_FURNACE, TecLayout.TAR_STILL,
                TecLayout.CENTRIFUGE, TecLayout.DYE_WORKS, TecLayout.WOODCUTTER, TecLayout.POWERED_SMITHING_TABLE, TecLayout.POWERED_LOOM);
        // the Woodcutter's result stands at the foot of its bay, under its two lists
        // (the Fishing Machine's grid of nine has its mark, in a bay five pixels deeper: the user, 2026-12-22)
        Set<TecLayout> noRoom = Set.of(TecLayout.ELECTRIC_SIFTER, TecLayout.BLOCK_BREAKER, TecLayout.ENCHANTMENT_EXTRACTOR, TecLayout.WOODCUTTER);
        List<String> wrong = new ArrayList<>();
        for (TecLayout layout : TecMachineMenu.LAYOUTS) {
            boolean marked = layout.belowX() >= 0;
            if (marked != (handsDown.contains(layout) && !noRoom.contains(layout))) {
                wrong.add(layout.name() + (marked ? ": marked, with nothing to hand down or no room" : ": hands its results down, unmarked"));
                continue;
            }
            if (!marked) {
                continue;
            }
            // its results: the result slots, or the brewer's bottle places, which it hands down finished
            List<TecLayout.Spot> results = layout.spots().stream().filter(spot -> spot.output() || spot.single()).toList();
            int lowest = results.stream().mapToInt(TecLayout.Spot::y).max().orElse(-100);
            int left = results.stream().filter(spot -> spot.y() == lowest).mapToInt(TecLayout.Spot::x).min().orElse(0);
            int right = results.stream().filter(spot -> spot.y() == lowest).mapToInt(TecLayout.Spot::x).max().orElse(0);
            // the mark is seven pixels across: its middle column within half a pixel of the bottom row's middle
            if (Math.abs(layout.belowX() + 3 - (left + right + 15) / 2.0) > 0.5) {
                wrong.add(layout.name() + ": its mark at x " + layout.belowX() + " not centred under " + left + " to " + (right + 15));
            }
            // a slot's frame ends a pixel under its sixteen, so twenty down leaves three clear
            if (layout.belowY() != lowest + 20 || layout.belowY() + 4 > layout.bayBottom() - 1) {
                wrong.add(layout.name() + ": its mark at y " + layout.belowY() + ", not three pixels under its results' frames in the bay");
            }
        }
        check(helper, wrong.isEmpty(), "the marks under the results: " + wrong);
        check(helper, TecMachineMenu.LAYOUTS.stream().filter(TecLayout::keepsResults).toList().equals(List.of(TecLayout.COKE_OVEN, TecLayout.BLAST_FURNACE)),
                "only the brick furnaces keep their results with nothing below");
        helper.succeed();
    }

    /**
     * What "Structure incomplete" says on hover where it can say where (TecStatus#unbuilt): a Coke Oven a brick short
     * names that brick and how many are laid; with something in its hollow, that place; built whole, nothing (its next
     * look forms it). A Tar Still says how many of its tower's columns stand; a machine with no structure says nothing.
     */
    static void unbuilt(GameTestHelper helper) {
        BlockPos oven = new BlockPos(3, 1, 1);
        SteelTests.build(helper, BrickStructure.COKE_OVEN, oven, TecBlocks.COKE_OVEN.get());
        BlockPos at = helper.absolutePos(oven);
        List<BlockPos> bricks = BrickStructure.COKE_OVEN.bricks(at, Direction.NORTH);
        BlockPos gap = bricks.getLast();
        helper.getLevel().setBlockAndUpdate(gap, Blocks.AIR.defaultBlockState());
        unbuiltLine(helper, TecStatus.unbuilt(helper.getLevel(), at, TecLayout.COKE_OVEN), "brick", gap.getX(), gap.getY(), gap.getZ(),
                bricks.size() - 1, bricks.size());
        helper.getLevel().setBlockAndUpdate(gap, Blocks.NETHER_BRICKS.defaultBlockState());
        BlockPos hollow = BrickStructure.COKE_OVEN.inside(at, Direction.NORTH).getFirst();
        helper.getLevel().setBlockAndUpdate(hollow, Blocks.STONE.defaultBlockState());
        unbuiltLine(helper, TecStatus.unbuilt(helper.getLevel(), at, TecLayout.COKE_OVEN), "open", hollow.getX(), hollow.getY(), hollow.getZ());
        helper.getLevel().setBlockAndUpdate(hollow, Blocks.AIR.defaultBlockState());
        check(helper, TecStatus.unbuilt(helper.getLevel(), at, TecLayout.COKE_OVEN) == null, "built whole, there is nowhere to point at");

        helper.setBlock(new BlockPos(0, 1, 5), TecBlocks.TAR_STILL.get());
        helper.setBlock(new BlockPos(0, 2, 5), ModBlocks.DISTILLATION_COLUMN.get());
        unbuiltLine(helper, TecStatus.unbuilt(helper.getLevel(), helper.absolutePos(new BlockPos(0, 1, 5)), TecLayout.TAR_STILL), "tower",
                TarStillBlockEntity.COLUMNS, 1);
        helper.setBlock(new BlockPos(6, 1, 5), TecBlocks.ELECTRIC_SIFTER.get());
        check(helper, TecStatus.unbuilt(helper.getLevel(), helper.absolutePos(new BlockPos(6, 1, 5)), TecLayout.ELECTRIC_SIFTER) == null,
                "a machine with no structure says nothing of where");
        helper.succeed();
    }

    private static void unbuiltLine(GameTestHelper helper, @Nullable Component line, String kind, Object... args) {
        String key = "gui.nooktech.status.not_formed.detail." + kind;
        check(helper, line != null && line.getContents() instanceof TranslatableContents t && t.getKey().equals(key)
                && Arrays.stream(t.getArgs()).map(String::valueOf).toList().equals(Arrays.stream(args).map(String::valueOf).toList()),
                "should read " + key + " " + Arrays.toString(args) + ": " + line);
    }

    /**
     * A Motor's corner button steps its redstone mode, as every machine screen's does (Nookworks' own setting, saved as
     * its machines save it): set to run with a signal, it holds its belt run still until one comes, turns it while the
     * signal lasts and stops it, the run with it, when it goes; its screen's figures follow - the mode, its power, whether
     * it turns.
     */
    static void motorRedstone(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            TecGameTests.place(helper, new BlockPos(x, 1, 3),
                    TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        helper.setBlock(new BlockPos(1, 1, 2), ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.SOUTH));
        MotorBlockEntity motor = helper.getBlockEntity(new BlockPos(1, 1, 2), MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MotorMenu menu = new MotorMenu(0, player.getInventory(), motor);
        for (int press = 0; press < RedstoneMode.values().length && menu.redstoneMode() != RedstoneMode.WITH_SIGNAL; press++) {
            check(helper, menu.clickMenuButton(player, MotorMenu.BUTTON_REDSTONE), "the Motor's menu takes its redstone button");
        }
        check(helper, motor.redstoneMode() == RedstoneMode.WITH_SIGNAL, "its button steps the Motor's own mode: " + motor.redstoneMode());
        check(helper, menu.energy() == motor.energyStored() && menu.energyCapacity() == motor.guiEnergyCapacity(),
                "its screen shows its power: " + menu.energy() + " of " + menu.energyCapacity());
        BlockPos last = new BlockPos(3, 1, 3);
        BlockPos signal = new BlockPos(1, 1, 1);
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> check(helper, !helper.getBlockState(last).getValue(ConveyorBeltBlock.RUNNING) && !menu.turning(),
                        "with no signal it holds its run still"))
                .thenExecute(() -> helper.setBlock(signal, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> check(helper, helper.getBlockState(last).getValue(ConveyorBeltBlock.RUNNING) && menu.turning(),
                        "a signal turns it, and its run"))
                .thenExecute(() -> helper.setBlock(signal, Blocks.AIR))
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(last).getValue(ConveyorBeltBlock.RUNNING) && !menu.turning(),
                        "the signal gone, it stops, and its run with it"))
                .thenSucceed();
    }

    /** Each layout's block, set down at the arena's floor to read its machine from. */
    private static Map<TecLayout, Block> blocks() {
        Map<TecLayout, Block> blocks = new LinkedHashMap<>();
        blocks.put(TecLayout.ELECTRIC_SIFTER, TecBlocks.ELECTRIC_SIFTER.get());
        blocks.put(TecLayout.BATTERY, TecBlocks.BATTERY.get());
        blocks.put(TecLayout.FISHING_MACHINE, TecBlocks.FISHING_MACHINE.get());
        blocks.put(TecLayout.AUTO_BREWER, TecBlocks.AUTO_BREWER.get());
        blocks.put(TecLayout.ENCHANTER, TecBlocks.ENCHANTER.get());
        blocks.put(TecLayout.FEEDER, TecBlocks.FEEDER.get());
        blocks.put(TecLayout.WIRE_DRAWER, TecBlocks.WIRE_DRAWER.get());
        blocks.put(TecLayout.PUMPKIN_CARVER, TecBlocks.PUMPKIN_CARVER.get());
        blocks.put(TecLayout.CENTRIFUGE, TecBlocks.CENTRIFUGE.get());
        blocks.put(TecLayout.AUTO_CRAFTER, TecBlocks.AUTO_CRAFTER.get());
        blocks.put(TecLayout.CHUNK_LOADER, TecBlocks.CHUNK_LOADER.get());
        blocks.put(TecLayout.QUARRY, TecBlocks.QUARRY.get());
        blocks.put(TecLayout.LARGE_QUARRY, TecBlocks.LARGE_QUARRY.get());
        blocks.put(TecLayout.ENCHANTMENT_EXTRACTOR, TecBlocks.ENCHANTMENT_EXTRACTOR.get());
        blocks.put(TecLayout.BLOCK_BREAKER, TecBlocks.BLOCK_BREAKER.get());
        blocks.put(TecLayout.BLOCK_PLACER, TecBlocks.BLOCK_PLACER.get());
        blocks.put(TecLayout.POWER_METER, TecBlocks.POWER_METER.get());
        blocks.put(TecLayout.COKE_OVEN, TecBlocks.COKE_OVEN.get());
        blocks.put(TecLayout.BLAST_FURNACE, TecBlocks.BLAST_FURNACE.get());
        blocks.put(TecLayout.SINTER_MACHINE, TecBlocks.SINTER_MACHINE.get());
        blocks.put(TecLayout.LIME_KILN, TecBlocks.LIME_KILN.get());
        blocks.put(TecLayout.CONVERTER, TecBlocks.CONVERTER.get());
        blocks.put(TecLayout.ARC_FURNACE, TecBlocks.ARC_FURNACE.get());
        blocks.put(TecLayout.DESULFURIZER, TecBlocks.DESULFURIZER.get());
        blocks.put(TecLayout.TAR_STILL, TecBlocks.TAR_STILL.get());
        blocks.put(TecLayout.ROPEWAY_STATION, TecBlocks.ROPEWAY_STATION.get());
        blocks.put(TecLayout.DYE_WORKS, TecBlocks.DYE_WORKS.get());
        blocks.put(TecLayout.WOODCUTTER, TecBlocks.WOODCUTTER.get());
        blocks.put(TecLayout.POWERED_SMITHING_TABLE, TecBlocks.POWERED_SMITHING_TABLE.get());
        blocks.put(TecLayout.POWERED_LOOM, TecBlocks.POWERED_LOOM.get());
        blocks.put(TecLayout.TAPE_DECK, TecBlocks.TAPE_DECK.get());
        // Nookworks' Baler, the add-on's machine while it is installed
        blocks.put(TecLayout.BALER, dev.nookworks.registry.ModRecycling.BALER_BLOCK.get());
        return blocks;
    }

    private static TecMachineBlockEntity machine(GameTestHelper helper, Block block, BlockPos pos) {
        helper.setBlock(pos, block instanceof TecMachineBlock machine ? block.defaultBlockState().setValue(machine.facing(), Direction.NORTH)
                : block.defaultBlockState());
        return helper.getBlockEntity(pos, TecMachineBlockEntity.class);
    }

    /**
     * Every layout's slots are its machine's, one for one, each inside the bay, clear of the others, the power gauge,
     * the work's gauge, the tanks and the mark under the result; the Auto Brewer's ingredient before its arrow and its
     * bottles after it (its ingredient was drawn in a bottle's place, and the top slot took only bottles). Every power
     * gauge is whole cells high (a deeper bay's left a hollow band over its top cell), every right-hand tank stands by
     * the bay's wall in one column, and every input at the bay's left in one column too (the Enchantment Extractor's
     * stood four pixels off it); a window onto what a machine works on stands where an input would - the Block Placer's,
     * onto where it works, where a result would - in the bay and clear of every slot; the Quarry's discard filter, map
     * and gauge end on one line two pixels over its bay's floor (the filter stood on it), and the Enchantment Extractor's
     * list keeps as clear of its tank as of its item.
     */
    static void layouts(GameTestHelper helper) {
        Map<TecLayout, Block> blocks = blocks();
        check(helper, blocks.keySet().containsAll(TecMachineMenu.LAYOUTS) && TecMachineMenu.LAYOUTS.containsAll(blocks.keySet()),
                "every layout the menu sends should be tested");
        List<String> wrong = new ArrayList<>();
        int i = 0;
        for (Map.Entry<TecLayout, Block> entry : blocks.entrySet()) {
            TecLayout layout = entry.getKey();
            TecMachineBlockEntity machine = machine(helper, entry.getValue(), new BlockPos(i % 7, 1, i / 7 * 2));
            i++;
            String name = layout.name();
            if (machine.layout() != layout) {
                wrong.add(name + ": its machine has another layout");
            }
            if (machine.getContainerSize() != layout.slotCount()) {
                wrong.add(name + ": " + layout.slotCount() + " spots for " + machine.getContainerSize() + " slots");
            }
            List<int[]> boxes = new ArrayList<>();
            // the parts fitted in the Add-on tab stand there, where the tabs place them, in the order of the layout
            Player probe = helper.makeMockPlayer(GameType.SURVIVAL);
            TecMachineMenu menu = new TecMachineMenu(0, probe.getInventory(), layout, machine, TecMachineMenu.data(machine), null);
            MenuTabs spots = new MenuTabs(TecLayout.WIDTH);
            spots.enable(MachineTab.SETTINGS);
            if (layout.hasLiquids()) {
                spots.enable(MachineTab.LIQUID);
            }
            if (menu.tabs().has(MachineTab.LIQUID) != layout.hasLiquids() || menu.tabs().has(MachineTab.ADDON) != layout.hasAddons()
                    || !menu.tabs().has(MachineTab.SETTINGS)) {
                wrong.add(name + ": its tabs " + menu.tabs().shown());
            }
            for (int s = 0; s < layout.slotCount(); s++) {
                TecLayout.Spot spot = layout.spots().get(s);
                boolean tabbed = menu.slots.get(s) instanceof TabSlot slot && slot.tab() == MachineTab.ADDON;
                if (spot.addon() != tabbed) {
                    wrong.add(name + ": slot " + s + (spot.addon() ? " not in" : " in") + " the Add-on tab");
                }
                if (spot.addon()) {
                    int[] at = spots.nextAddonSpot();
                    if (menu.slots.get(s).x != at[0] || menu.slots.get(s).y != at[1] || menu.slots.get(s).getContainerSlot() != s) {
                        wrong.add(name + ": its part " + s + " at " + menu.slots.get(s).x + ", " + menu.slots.get(s).y + ", not " + at[0] + ", " + at[1]);
                    }
                }
            }
            for (TecLayout.Spot spot : layout.spots()) {
                if (spot.addon()) {
                    continue; // in the Add-on tab, out of the bay
                }
                int[] box = {spot.x() - 1, spot.y() - 1, spot.x() + 17, spot.y() + 17};
                if (box[0] < 6 || box[2] > TecLayout.WIDTH - 6 || box[1] < TecLayout.BAY_TOP + 1 || box[3] > layout.bayBottom() - 1) {
                    wrong.add(name + ": a slot at " + spot.x() + ", " + spot.y() + " is out of the bay");
                }
                // the power gauge down the left, its icon over it, down to where its gauges end (a deeper bay's row
                // under a gauge kept short is clear)
                if (machine.guiEnergyCapacity() > 0 && layout.gauge() != TecLayout.Gauge.CHARGE
                        && overlap(box, new int[] {6, TecLayout.BAY_TOP + 3, 20, layout.gaugeBottom()})) {
                    wrong.add(name + ": a slot on the power gauge");
                }
                for (int[] other : boxes) {
                    if (overlap(box, other)) {
                        wrong.add(name + ": two slots overlap at " + spot.x() + ", " + spot.y());
                    }
                }
                if (layout.gauge() == TecLayout.Gauge.ARROW
                        && overlap(box, new int[] {layout.gaugeX(), layout.gaugeY(), layout.gaugeX() + 24, layout.gaugeY() + 16})) {
                    wrong.add(name + ": a slot on its arrow");
                }
                for (TecLayout.TankSpot tank : layout.tanks()) {
                    if (overlap(box, new int[] {tank.x(), TecLayout.BAY_TOP + 3, tank.x() + 14, layout.gaugeBottom()})) {
                        wrong.add(name + ": a slot on a tank");
                    }
                }
                if (layout.belowX() >= 0 && overlap(box, new int[] {layout.belowX(), layout.belowY(), layout.belowX() + 7, layout.belowY() + 4})) {
                    wrong.add(name + ": a slot on the mark under its result");
                }
                // a slot in the bay's left column, right of the power gauge and before where a lone input stands (48,
                // as Nookworks' Crusher has it): in the inputs' column (a fitting under the power gauge, x 7, and the
                // Auto Crafter's stock row under the bay are not in it)
                if (spot.y() < TecLayout.BAY_BOTTOM && spot.x() >= 20 && spot.x() < 48 && spot.x() != TecLayout.INPUT_X) {
                    wrong.add(name + ": a slot at " + spot.x() + ", " + spot.y() + " off the inputs' column " + TecLayout.INPUT_X);
                }
                boxes.add(box);
            }
            if (layout.hasView()) {
                // the window: a slot's frame seven pixels clear of the arrow - before it as an input's, the Block
                // Placer's after it as a result's - in the bay, on no slot or gauge
                int[] window = {layout.viewX() - 1, layout.gaugeY() - 1, layout.viewX() + 17, layout.gaugeY() + 17};
                boolean after = layout == TecLayout.BLOCK_PLACER;
                if (layout.gauge() != TecLayout.Gauge.ARROW
                        || (after ? window[0] != layout.gaugeX() + 24 + 7 : window[2] + 7 != layout.gaugeX())) {
                    wrong.add(name + ": its window not seven pixels " + (after ? "after" : "before") + " its arrow");
                }
                if (window[0] < 21 || window[2] > TecLayout.WIDTH - 6 || window[1] < TecLayout.BAY_TOP + 1 || window[3] > layout.bayBottom() - 1) {
                    wrong.add(name + ": its window out of the bay or on the power gauge");
                }
                for (int[] slot : boxes) {
                    if (overlap(window, slot)) {
                        wrong.add(name + ": its window on a slot");
                    }
                }
            }
            // Nookworks' energy gauge stacks its cells four pixels apart up from its foot: whole cells leave its top
            // one where the usual bay's is
            if ((layout.gaugeHeight() - 3) % 4 != 1 || layout.gaugeBottom() > layout.bayBottom() - 3) {
                wrong.add(name + ": its power gauge " + layout.gaugeHeight() + " high, not in whole cells over the bay's foot");
            }
            if (!layout.tanks().isEmpty() && layout.tanks().getLast().x() != TecLayout.TANK_X) {
                wrong.add(name + ": its right-hand tank at " + layout.tanks().getLast().x() + ", not by the bay's wall");
            }
        }
        // a slot's frame runs 18 pixels on from a pixel before its corner; the map's is the map and a pixel round it
        int filterFoot = QuarryMenu.DISCARD_Y + 18 + 17;
        TecLayout quarry = TecLayout.QUARRY;
        if (filterFoot != quarry.bayBottom() - 3 || filterFoot != quarry.gaugeBottom() || QuarryScreen.MAP_Y + QuarryScreen.MAP + 1 != filterFoot) {
            wrong.add("quarry: its filter ends at " + filterFoot + ", its map at " + (QuarryScreen.MAP_Y + QuarryScreen.MAP + 1) + ", its gauge at "
                    + quarry.gaugeBottom() + ", its bay at " + quarry.bayBottom());
        }
        TecLayout extractor = TecLayout.ENCHANTMENT_EXTRACTOR;
        int fromItem = EnchantmentExtractorScreen.LIST_X - 1 - (extractor.spots().get(0).x() + 17);
        int fromTank = extractor.tanks().getLast().x() - (EnchantmentExtractorScreen.LIST_X + EnchantmentExtractorScreen.LIST_W + 1);
        if (fromItem != fromTank || fromTank < 2) {
            wrong.add("enchantment_extractor: its list " + fromItem + " px from its item, " + fromTank + " from its tank");
        }
        check(helper, extractor.spots().get(0).x() == TecLayout.INPUT_X && extractor.spots().get(1).x() == TecLayout.INPUT_X,
                "the extractor's item and books in the inputs' column");
        check(helper, TecLayout.BLOCK_BREAKER.hasView() && TecLayout.DESULFURIZER.hasView() && TecLayout.BLOCK_PLACER.hasView()
                && !TecLayout.WIRE_DRAWER.hasView(),
                "the Block Breaker, the Desulfurizer and the Block Placer show what they work on through a window, a machine holding its input none");
        TecLayout brewer = TecLayout.AUTO_BREWER;
        TecLayout.Spot ingredient = brewer.spots().get(AutoBrewerBlockEntity.INGREDIENT);
        check(helper, ingredient.x() + 16 <= brewer.gaugeX() && !ingredient.single(), "the brewer's ingredient should stand before its arrow");
        for (int b = 0; b < AutoBrewerBlockEntity.BOTTLES; b++) {
            TecLayout.Spot bottle = brewer.spots().get(b);
            check(helper, bottle.x() >= brewer.gaugeX() + 24 && bottle.single(), "its bottles after the arrow, one each: " + b);
        }
        check(helper, wrong.isEmpty(), "screens laid out wrong: " + wrong);
        helper.succeed();
    }

    private static boolean overlap(int[] a, int[] b) {
        return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
    }

    /**
     * The screen's stand-in for each machine knows what its slots take as the machine does: never stricter (nothing the
     * machine would take is refused on the screen), and a shift-click lands where the server puts it - a gear in its
     * fitting, not in the input; lapis under the Enchanter's item; nether wart in the brewer's ingredient place.
     */
    static void clientSlots(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<ItemStack> samples = List.of(new ItemStack(ModItems.BRASS_MESH.get()), new ItemStack(ModItems.GOLD_SORTER_GEAR.get(), 4),
                new ItemStack(Items.FISHING_ROD), new ItemStack(Items.LAPIS_LAZULI, 8), new ItemStack(Items.BOOK, 2),
                new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.ENCHANTED_BOOK), PotionContents.createItemStack(Items.POTION, Potions.WATER),
                new ItemStack(Items.GLASS_BOTTLE, 16), new ItemStack(Items.NETHER_WART, 5), new ItemStack(Items.GRAVEL, 32),
                new ItemStack(Items.COBBLESTONE, 32), new ItemStack(Items.WHEAT, 10), new ItemStack(Items.COAL, 10),
                new ItemStack(Items.COPPER_INGOT, 16), new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.GOLD_INGOT, 3),
                // the Dye Works' gunpowder, iron (a nugget, an Iron Dust), methanol bottles and catalyst copper
                new ItemStack(Items.GUNPOWDER, 8), new ItemStack(Items.IRON_NUGGET, 9), new ItemStack(TecItems.IRON_DUST.get(), 3),
                new ItemStack(ModOil.METHANOL.get(), 4), new ItemStack(Items.COPPER_BLOCK.weathering().unaffected(), 2),
                // buckets and bottles, for the Liquid tab's two slots: empty ones, and the liquids each machine takes or not
                new ItemStack(Items.BUCKET, 3), new ItemStack(dev.nooktech.registry.TecFluids.COAL_TAR_BUCKET.get()),
                new ItemStack(dev.nooktech.registry.TecFluids.BENZENE_BOTTLE.get(), 3), new ItemStack(dev.nooktech.registry.TecFluids.CREOSOTE_OIL_BOTTLE.get(), 2),
                new ItemStack(ModItems.EXPERIENCE_BUCKET.get()), new ItemStack(ModItems.LIQUID_EXPERIENCE_BOTTLE.get(), 2), new ItemStack(Items.WATER_BUCKET),
                new ItemStack(ModOil.METHANOL_BUCKET.get()), new ItemStack(ModOil.VEGETABLE_OIL_BOTTLE.get(), 2));
        List<ItemStack> probes = BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(stack -> !stack.isEmpty()).toList();
        List<String> wrong = new ArrayList<>();
        int i = 0;
        for (Map.Entry<TecLayout, Block> entry : blocks().entrySet()) {
            TecLayout layout = entry.getKey();
            TecMachineBlockEntity machine = machine(helper, entry.getValue(), new BlockPos(i % 7, 1, i / 7 * 2));
            i++;
            Container client = TecMachineMenu.clientSlots(layout, helper.getLevel().recipeAccess());
            // every item, both ways: a screen looser than its machine shows a click or a shift-click put something in,
            // and the next sync takes it back - the flash in and out the user saw (2026-11-06)
            for (int slot = 0; slot < layout.slotCount(); slot++) {
                if (layout.spots().get(slot).output()) {
                    continue;
                }
                for (ItemStack probe : probes) {
                    boolean takes = machine.canPlaceItem(slot, probe);
                    if (takes != client.canPlaceItem(slot, probe)) {
                        wrong.add(layout.name() + " slot " + slot + " " + BuiltInRegistries.ITEM.getKey(probe.getItem())
                                + (takes ? ": refused on the screen" : ": taken on the screen only"));
                    }
                }
            }
            for (ItemStack sample : samples) {
                for (int slot = 0; slot < layout.slotCount(); slot++) {
                    if (machine.canPlaceItem(slot, sample) && !client.canPlaceItem(slot, sample)) {
                        wrong.add(layout.name() + " slot " + slot + " refuses on the screen what the machine takes: " + sample);
                    }
                }
                // the same shift-click from the player's inventory into each side's menu: the same slots filled (a
                // screen with no slots shows no inventory to shift-click from) - with every tab shut, and with each of
                // its tabs open, the tab's slots taking what they take only then
                if (!layout.hasInventory()) {
                    continue;
                }
                List<MachineTab> opens = new ArrayList<>(Arrays.asList((MachineTab) null));
                if (layout.hasLiquids()) {
                    opens.add(MachineTab.LIQUID);
                }
                if (layout.hasAddons()) {
                    opens.add(MachineTab.ADDON);
                }
                for (MachineTab open : opens) {
                    String server = shiftClick(player, layout, machine, machine, sample, open);
                    String screen = shiftClick(player, layout, client, machine, sample, open);
                    if (!server.equals(screen)) {
                        wrong.add(layout.name() + (open == null ? "" : " (" + open + " open)") + ": " + sample + " shift-clicked lands at " + screen
                                + " on the screen, " + server + " in the machine");
                    }
                    // a gear shift-clicked with every tab shut opens the Add-on tab and goes into its part's slot - only
                    // there, never into the machine's own slots (Nookworks' tabs, NEEDS section 32)
                    boolean takesGear = false;
                    for (int s = 0; s < layout.slotCount(); s++) {
                        takesGear |= layout.spots().get(s).addon() && machine.canPlaceItem(s, sample);
                    }
                    if (open == null && takesGear && sample.is(ModItems.GOLD_SORTER_GEAR.get())) {
                        boolean fitted = false;
                        boolean elsewhere = false;
                        for (String held : server.split(" ")) {
                            int at = held.indexOf('=');
                            if (at > 0 && held.substring(0, at).chars().allMatch(Character::isDigit)) {
                                int s = Integer.parseInt(held.substring(0, at));
                                if (s < layout.slotCount() && layout.spots().get(s).addon()) {
                                    fitted = true;
                                } else {
                                    elsewhere = true;
                                }
                            }
                        }
                        if (!fitted || elsewhere) {
                            wrong.add(layout.name() + ": a gear shift-clicked with its tabs shut should go into its part's slot only: " + server);
                        }
                    }
                }
            }
        }
        Container sifter = TecMachineMenu.clientSlots(TecLayout.ELECTRIC_SIFTER, helper.getLevel().recipeAccess());
        check(helper, !sifter.canPlaceItem(ElectricSifterBlockEntity.INPUT, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()))
                && !sifter.canPlaceItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.COBBLESTONE))
                && sifter.canPlaceItem(ElectricSifterBlockEntity.MESH, new ItemStack(ModItems.BRASS_MESH.get())),
                "the sifter's screen should put a gear or cobblestone nowhere near its input");
        check(helper, wrong.isEmpty(), wrong.size() + " guesses wrong on the screens, such as " + wrong.stream().limit(12).toList());
        helper.succeed();
    }

    /**
     * Shift-clicks {@code stack} from the player's inventory into a menu on {@code slots}, tab {@code open} open (null:
     * none); what each machine slot, and each of the Liquid tab's two, then holds.
     */
    private static String shiftClick(Player player, TecLayout layout, Container slots, TecMachineBlockEntity machine, ItemStack stack,
            @Nullable MachineTab open) {
        for (int s = 0; s < slots.getContainerSize(); s++) {
            slots.setItem(s, ItemStack.EMPTY);
        }
        player.getInventory().setItem(9, stack.copy());
        TecMachineMenu menu = new TecMachineMenu(0, player.getInventory(), layout, slots, TecMachineMenu.data(machine), null);
        menu.tabs().setOpen(open);
        menu.quickMoveStack(player, layout.slotCount());
        StringBuilder held = new StringBuilder();
        for (int s = 0; s < slots.getContainerSize(); s++) {
            ItemStack in = slots.getItem(s);
            if (!in.isEmpty()) {
                held.append(s).append('=').append(in.getCount()).append(' ');
            }
            slots.setItem(s, ItemStack.EMPTY);
        }
        LiquidTab liquid = menu.tabs().liquid();
        if (liquid != null) {
            for (int which : new int[] {LiquidTab.DRAW, LiquidTab.POUR}) {
                ItemStack in = liquid.slot(which).getItem();
                if (!in.isEmpty()) {
                    held.append(which == LiquidTab.DRAW ? "draw" : "pour").append('=').append(BuiltInRegistries.ITEM.getKey(in.getItem()))
                            .append('x').append(in.getCount()).append(' ');
                }
            }
        }
        player.getInventory().setItem(9, ItemStack.EMPTY);
        return held.toString().isEmpty() ? "nowhere" : held.toString().trim();
    }

    /**
     * The Enchantment Extractor's rows: a name that fits is written whole, as it was; one too long is cut short before its
     * level, which stays, so no row shows a cost without the level it is for (cut whole, Sweeping Edge III read as
     * 範囲ダメージ増… 12); a cut at a space leaves none before the ellipsis; an enchantment of one level is cut as any
     * text. Measured here as the game's font draws near enough: Unifont's CJK nine pixels, a space four, the rest six.
     */
    static void extractorRows(GameTestHelper helper) {
        java.util.function.ToIntFunction<String> width = text -> text.codePoints()
                .map(c -> c >= 0x1100 ? 9 : c == ' ' ? 4 : c == 0x2026 ? 8 : 6).sum();
        String whole = EnchantmentExtractorScreen.RowText.fit("Sharpness", " V", 80, width);
        check(helper, whole.equals("Sharpness V"), "a name that fits is written whole: " + whole);
        for (String[] row : new String[][] {{"Sweeping Edge", " III", "60"}, {"範囲ダメージ増加", " III", "74"},
                {"Projectile Protection", " IV", "74"}}) {
            int room = Integer.parseInt(row[2]);
            String cut = EnchantmentExtractorScreen.RowText.fit(row[0], row[1], room, width);
            check(helper, cut.endsWith("…" + row[1]) && width.applyAsInt(cut) <= room && cut.startsWith(row[0].substring(0, 2)),
                    "a name too long is cut before its level, which stays, within " + room + " px: " + cut);
        }
        String spaced = EnchantmentExtractorScreen.RowText.fit("Feather Falling", " IV", 72, width);
        check(helper, spaced.equals("Feather… IV"), "a cut at a space leaves no space before the ellipsis: " + spaced);
        String single = EnchantmentExtractorScreen.RowText.fit("Curse of Vanishing", "", 50, width);
        check(helper, single.endsWith("…") && width.applyAsInt(single) <= 50, "one of one level is cut as any text: " + single);
        helper.succeed();
    }

    /**
     * Clicked as a player clicks (the server's whole use of an item on a block): a Nookworks Motor opens the add-on's
     * screen to an empty hand and to a block held, but an item with its own use on a block has it first - the Oil Can
     * oils it and no screen opens (r21 review, X06-3: the screen opened ahead of it, Nookworks' own click test failing).
     */
    static void motorAfterItems(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos motor = new BlockPos(1, 2, 1);
        helper.setBlock(motor, ModOil.MOTOR.get());
        // whether the click opened a screen: the test's stand-in player cannot be sent one, which says it was opened
        java.util.function.Predicate<ItemStack> opens = stack -> {
            player.closeContainer();
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos at = helper.absolutePos(motor);
            try {
                player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(at).relative(Direction.NORTH, 0.5), Direction.NORTH, at, false));
                return player.containerMenu instanceof MotorMenu;
            } catch (RuntimeException refused) {
                return String.valueOf(refused.getMessage()).contains("open_screen");
            }
        };
        check(helper, opens.test(ItemStack.EMPTY), "an empty hand opens the screen");
        check(helper, opens.test(new ItemStack(Blocks.STONE)), "so does a block held");
        check(helper, !opens.test(new ItemStack(ModOil.OIL_CAN.get()))
                && dev.nookworks.feature.Lubrication.isLubricated(helper.getLevel(), helper.absolutePos(motor)),
                "the Oil Can oils it, no screen opened instead");
        check(helper, !opens.test(new ItemStack(TecItems.SHAFT.get())) && helper.getBlockState(motor.north()).is(TecBlocks.SHAFT.get()),
                "a Shaft is set against it, no screen opened (D11-1)");
        // what is there to be set on a Motor's shaft too: Nookworks' Drive Wheel and hand machines (the user, 2026-12-15)
        for (var item : List.of(ModOil.DRIVE_WHEEL_ITEM.get(), dev.nookworks.registry.ModCrops.RICE_POLISHER_ITEM.get(), ModOil.OIL_PRESS.get().asItem(),
                dev.nookworks.registry.ModKitchen.HAND_QUERN.get().asItem(), dev.nookworks.registry.ModKitchen.NOODLE_MAKER.get().asItem())) {
            helper.setBlock(motor.north(), Blocks.AIR);
            check(helper, !opens.test(new ItemStack(item)) && helper.getBlockState(motor.north()).getBlock().asItem() == item,
                    item + " is set against it, no screen opened: " + helper.getBlockState(motor.north()));
        }
        helper.setBlock(motor.north(), Blocks.AIR);
        check(helper, opens.test(new ItemStack(TecItems.CLUTCH.get())) && helper.getBlockState(motor.north()).isAir(),
                "a Clutch is set against it sneaking, as ever: its click opens the screen");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModOil.DRIVE_WHEEL_ITEM.get()));
        check(helper, !opens.test(ItemStack.EMPTY), "nor with a Drive Wheel in the off hand and nothing in the main one");
        helper.succeed();
    }

    /**
     * Every machine opens its screen to a click whatever is held - a coal, an iron ingot, an enchanted book, a fishing rod,
     * wheat, lapis, a speed gear, a block, an empty bucket or glass bottle - and takes nothing in by it: things go in through
     * the screen, or from a hopper, a pipe or a belt (the click rules, 2026-11-05: a click filled some, which put things in
     * by mistake); and nothing comes out into an empty bucket or bottle (2026-11-08: a liquid is drawn at a gauge or a
     * tank). Nookworks' Wrench is let by, to turn it.
     */
    static void clicksTakeNothing(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<ItemStack> held = List.of(new ItemStack(Items.COAL, 4), new ItemStack(Items.IRON_INGOT, 4), new ItemStack(Items.ENCHANTED_BOOK),
                new ItemStack(Items.FISHING_ROD), new ItemStack(Items.WHEAT, 4), new ItemStack(Items.LAPIS_LAZULI, 4),
                new ItemStack(ModItems.GOLD_SORTER_GEAR.get(), 2), new ItemStack(Items.STONE, 4), new ItemStack(Items.BUCKET),
                new ItemStack(Items.GLASS_BOTTLE, 4));
        List<String> wrong = new ArrayList<>();
        int i = 0;
        for (Map.Entry<TecLayout, Block> entry : blocks().entrySet()) {
            BlockPos pos = new BlockPos(i % 7, 1, i / 7 * 2);
            i++;
            TecMachineBlockEntity machine = machine(helper, entry.getValue(), pos);
            BlockPos at = helper.absolutePos(pos);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
            for (ItemStack stack : held) {
                ItemStack hand = stack.copy();
                InteractionResult result = helper.getBlockState(pos).useItemOn(hand, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
                if (result != InteractionResult.TRY_WITH_EMPTY_HAND || hand.getCount() != stack.getCount()) {
                    wrong.add(entry.getKey().name() + " took " + stack + ": " + result);
                }
            }
            for (int slot = 0; slot < machine.getContainerSize(); slot++) {
                if (!machine.getItem(slot).isEmpty()) {
                    wrong.add(entry.getKey().name() + " holds " + machine.getItem(slot));
                }
            }
            ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
            if (helper.getBlockState(pos).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit) != InteractionResult.PASS) {
                wrong.add(entry.getKey().name() + " keeps the Wrench's click");
            }
        }
        check(helper, wrong.isEmpty(), "a click puts nothing in: " + wrong);
        helper.succeed();
    }

    /**
     * A brewer's bottle place holds one bottle, shift-clicked in: a stack of glass bottles is not three bottles. A click on
     * the brewer with them puts none in (the click rules, 2026-11-05).
     */
    static void bottles(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        AutoBrewerBlockEntity brewer = (AutoBrewerBlockEntity) machine(helper, TecBlocks.AUTO_BREWER.get(), pos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(9, new ItemStack(Items.GLASS_BOTTLE, 64));
        TecMachineMenu menu = new TecMachineMenu(0, player.getInventory(), TecLayout.AUTO_BREWER, brewer, TecMachineMenu.data(brewer), brewer);
        // as a shift-click is made: the game calls again while the slot still holds the same, and the rest went to the hotbar (U7-2)
        menu.clicked(TecLayout.AUTO_BREWER.slotCount(), 0, ContainerInput.QUICK_MOVE, player);
        for (int b = 0; b < AutoBrewerBlockEntity.BOTTLES; b++) {
            check(helper, brewer.getItem(b).getCount() == 1, "a shift-click should put one bottle in each place: " + brewer.getItem(b));
        }
        check(helper, player.getInventory().getItem(9).getCount() == 61, "the rest stays where it was: " + player.getInventory().getItem(9));
        menu.clicked(TecLayout.AUTO_BREWER.slotCount(), 0, ContainerInput.QUICK_MOVE, player);
        check(helper, player.getInventory().getItem(9).getCount() == 61, "and again, the places full, it stays: " + player.getInventory().getItem(9));
        for (int b = 0; b < AutoBrewerBlockEntity.BOTTLES; b++) {
            brewer.setItem(b, ItemStack.EMPTY);
        }
        ItemStack held = new ItemStack(Items.GLASS_BOTTLE, 16);
        BlockPos at = helper.absolutePos(pos);
        helper.getBlockState(pos).useItemOn(held, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        check(helper, brewer.getItem(0).isEmpty() && held.getCount() == 16, "a click should put no bottle in: " + brewer.getItem(0));
        helper.succeed();
    }

    /**
     * What a stopped machine says is what it lacks, not "idle": no rod; lapis or experience short; a result blocked (a
     * full container below; with none, it is dropped out, as Nookworks' machines drop theirs); a brewer waiting for an ingredient or bottles,
     * or done with its ingredient; a battery empty; a Desulfurizer, which takes nothing in, waiting on coal smoke, and
     * scrubbing it in words of its own rather than a job's 0%.
     */
    static void statuses(GameTestHelper helper) {
        FishingMachineBlockEntity fishing = (FishingMachineBlockEntity) machine(helper, TecBlocks.FISHING_MACHINE.get(), new BlockPos(0, 1, 0));
        EnchanterBlockEntity noLapis = enchanter(helper, new BlockPos(1, 1, 0));
        noLapis.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.BOOK));
        noLapis.setItem(EnchanterBlockEntity.LAPIS, new ItemStack(Items.LAPIS_LAZULI, EnchanterBlockEntity.LAPIS_COST - 1));
        EnchanterBlockEntity noExperience = enchanter(helper, new BlockPos(2, 1, 0));
        noExperience.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.BOOK));
        noExperience.setItem(EnchanterBlockEntity.LAPIS, new ItemStack(Items.LAPIS_LAZULI, EnchanterBlockEntity.LAPIS_COST));
        EnchanterBlockEntity dropping = enchanter(helper, new BlockPos(3, 1, 0));
        dropping.setItem(EnchanterBlockEntity.RESULT, new ItemStack(Items.ENCHANTED_BOOK));
        helper.setBlock(new BlockPos(5, 1, 0), Blocks.CHEST);
        ChestBlockEntity full = helper.getBlockEntity(new BlockPos(5, 1, 0), ChestBlockEntity.class);
        for (int s = 0; s < full.getContainerSize(); s++) {
            full.setItem(s, new ItemStack(Items.DIRT, 64));
        }
        EnchanterBlockEntity blocked = enchanter(helper, new BlockPos(5, 2, 0));
        blocked.setItem(EnchanterBlockEntity.RESULT, new ItemStack(Items.ENCHANTED_BOOK));

        AutoBrewerBlockEntity empty = brewer(helper, new BlockPos(0, 1, 3));
        AutoBrewerBlockEntity bottlesOnly = brewer(helper, new BlockPos(1, 1, 3));
        bottlesOnly.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        AutoBrewerBlockEntity ingredientOnly = brewer(helper, new BlockPos(2, 1, 3));
        ingredientOnly.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        AutoBrewerBlockEntity done = brewer(helper, new BlockPos(3, 1, 3));
        done.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
        done.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        BrewerTests.closeFrom(done, 1);
        helper.setBlock(new BlockPos(5, 1, 5), TecBlocks.BATTERY.get());
        BatteryBlockEntity battery = helper.getBlockEntity(new BlockPos(5, 1, 5), BatteryBlockEntity.class);
        TecMachineBlockEntity desulfurizer = machine(helper, TecBlocks.DESULFURIZER.get(), new BlockPos(6, 1, 3));

        helper.runAfterDelay(5, () -> {
            expect(helper, fishing, TecStatus.NO_ROD, "a Fishing Machine with no rod");
            expect(helper, noLapis, TecStatus.NO_LAPIS, "an Enchanter with too little lapis");
            expect(helper, noExperience, TecStatus.NO_EXPERIENCE, "an Enchanter with no liquid experience");
            check(helper, dropping.getItem(EnchanterBlockEntity.RESULT).isEmpty()
                    && TecGameTests.lying(helper, new BlockPos(3, 1, 0), Items.ENCHANTED_BOOK, true) == 1,
                    "an Enchanter's result with nothing below is dropped out on top (stone under it)");
            expect(helper, blocked, TecStatus.OUTPUT_BLOCKED, "an Enchanter's result over a full chest");
            expect(helper, empty, TecStatus.IDLE, "an empty Auto Brewer");
            expect(helper, bottlesOnly, TecStatus.NO_INGREDIENT, "an Auto Brewer with bottles and no ingredient");
            expect(helper, ingredientOnly, TecStatus.NO_BOTTLES, "an Auto Brewer with an ingredient and no bottles");
            expect(helper, done, TecStatus.NOTHING_TO_BREW, "an Auto Brewer whose ingredient does nothing more");
            expect(helper, battery, TecStatus.EMPTY, "a battery with no charge");
            // a Desulfurizer on no Generator only scrubs nothing (idle), and its screen, seeing none under it, says the
            // Generator is missing in its place - not with one there, nor over a status of its own
            expect(helper, desulfurizer, TecStatus.IDLE, "a Desulfurizer on no Generator");
            check(helper, "gui.nooktech.desulfurizer.no_generator".equals(TecLayout.DESULFURIZER.missingLine(desulfurizer.machineStatus(), false))
                    && TecLayout.DESULFURIZER.missingLine(TecStatus.IDLE, true) == null
                    && TecLayout.DESULFURIZER.missingLine(TecStatus.RUNNING, false) == null
                    && TecLayout.BLOCK_BREAKER.missingLine(TecStatus.IDLE, false) == null,
                    "the Desulfurizer's screen should say no Generator is under it, and only then");
            // Jade says what its screen says: with no Generator under it, that one is missing, in amber
            line(helper, desulfurizer.status(), "gui.nooktech.desulfurizer.no_generator", TecText.WARN);
            // idle on a Generator, it says it waits on the coal smoke, on its screen and in Jade alike (the one line,
            // TecStatus#line), in its quiet tone - not Nookworks' "nothing to work on": it takes nothing in; every other
            // machine as before
            line(helper, TecStatus.IDLE.line(TecLayout.DESULFURIZER, 0, 0, 0).copy().withColor(TecStatus.IDLE.colour()),
                    "gui.nooktech.status.desulfurizer.idle", TecText.QUIET);
            check(helper, TecStatus.IDLE.line(TecLayout.ELECTRIC_SIFTER, 0, 0, 0).getContents() instanceof TranslatableContents t
                    && t.getKey().equals(TecStatus.IDLE.translationKey())
                    && TecMachineMenu.LAYOUTS.stream().filter(layout -> layout.idleKey() != null).toList()
                            .equals(List.of(TecLayout.DESULFURIZER, TecLayout.ROPEWAY_STATION, TecLayout.BALER, TecLayout.TAPE_DECK)),
                    "only the Desulfurizer, the Ropeway Station, the Baler and the Tape Deck have words of their own for idle");
            check(helper, TecStatus.IDLE.line(TecLayout.ROPEWAY_STATION, 0, 0, 0).getContents() instanceof TranslatableContents t
                    && t.getKey().equals("gui.nooktech.status.ropeway_station.idle"),
                    "the Ropeway Station idle says its gondola waits, not that it has nothing to work on");
            // running, its line is its own too - it has no job, so a percent would stand at 0% while it scrubs - and every
            // other machine's a job's percent
            check(helper, TecStatus.RUNNING.line(TecLayout.DESULFURIZER, 0, 0, 0).getContents() instanceof TranslatableContents r
                    && r.getKey().equals("gui.nooktech.status.desulfurizer.running")
                    && TecStatus.RUNNING.line(TecLayout.ELECTRIC_SIFTER, 5, 10, 0).getContents() instanceof TranslatableContents p
                    && p.getKey().equals("gui.nookworks.machine.running_percent")
                    && TecMachineMenu.LAYOUTS.stream().filter(layout -> layout.runningKey() != null).toList()
                            .equals(List.of(TecLayout.DESULFURIZER, TecLayout.TAPE_DECK)),
                    "only the Desulfurizer and the Tape Deck have words of their own for running");
            helper.succeed();
        });
    }

    private static EnchanterBlockEntity enchanter(GameTestHelper helper, BlockPos pos) {
        return (EnchanterBlockEntity) machine(helper, TecBlocks.ENCHANTER.get(), pos);
    }

    private static AutoBrewerBlockEntity brewer(GameTestHelper helper, BlockPos pos) {
        return (AutoBrewerBlockEntity) machine(helper, TecBlocks.AUTO_BREWER.get(), pos);
    }

    private static void expect(GameTestHelper helper, TecMachineBlockEntity machine, TecStatus status, String what) {
        check(helper, machine.machineStatus() == status, what + " should say " + status + ", not " + machine.machineStatus());
    }

    /** The Feeder says why it does not feed: no food for the animals there, then too many of them. */
    static void feeder(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        FeederBlockEntity feeder = (FeederBlockEntity) machine(helper, TecBlocks.FEEDER.get(), pos);
        helper.spawn(EntityTypes.COW, new BlockPos(1, 1, 1));
        helper.spawn(EntityTypes.COW, new BlockPos(5, 1, 5));
        feeder.setItem(0, new ItemStack(Items.CARROT, 8));
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.NO_FOOD, "carrots are no food for cows");
        feeder.setItem(1, new ItemStack(Items.WHEAT, 8));
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.RUNNING, "wheat is");
        for (int c = 0; c < FeederBlockEntity.CROWD - 2; c++) {
            helper.spawn(EntityTypes.COW, new BlockPos(1 + c % 5, 1, c / 5));
        }
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.CROWDED, "sixteen cows are as many as it feeds");
        helper.succeed();
    }

    /**
     * A machine's Jade line (Nookworks' plugin reads it through Readout) is its screen's: a job's percent while it runs,
     * in Nookworks' words and tone colour; a battery's flow without a doubled minus, its thousands marked.
     */
    static void jadeLines(GameTestHelper helper) {
        Component discharging = TecStatus.DISCHARGING.line(TecLayout.BATTERY, 0, 0, -4_000);
        check(helper, discharging.getContents() instanceof TranslatableContents t && t.getArgs().length == 1 && TecText.number(4_000).equals(t.getArgs()[0]),
                "a battery giving out 4,000 FE/t should say 4,000, unsigned (the line has its minus): " + discharging);
        ElectricSifterBlockEntity idle = (ElectricSifterBlockEntity) machine(helper, TecBlocks.ELECTRIC_SIFTER.get(), new BlockPos(1, 1, 1));
        ElectricSifterBlockEntity sifter = (ElectricSifterBlockEntity) machine(helper, TecBlocks.ELECTRIC_SIFTER.get(), new BlockPos(4, 1, 1));
        sifter.energy().set((int) sifter.energy().getCapacityAsLong());
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 16));
        helper.runAfterDelay(5, () -> {
            line(helper, idle.status(), "gui.nookworks.machine.status.idle", TecText.QUIET);
            line(helper, sifter.status(), "gui.nookworks.machine.running_percent", TecText.GOOD);
            helper.succeed();
        });
    }

    private static void line(GameTestHelper helper, Component line, String key, int colour) {
        check(helper, line.getContents() instanceof TranslatableContents t && t.getKey().equals(key), "the line should read " + key + ": " + line);
        TextColor shown = line.getStyle().getColor();
        check(helper, shown != null && shown.getValue() == colour, "and be coloured " + Integer.toHexString(colour) + ": " + shown);
    }

    /**
     * Every block of the add-on with a block entity and no screen tells Jade what it is about: an intake its line, an
     * outlet its priority and where its items go or what keeps them, a pole its wires, an anchor its cables, a belt still
     * or running.
     */
    static void readouts(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), TecBlocks.LONG_HOPPER_INTAKE.get());
        List<String> intake = keys(helper.getBlockEntity(new BlockPos(1, 1, 1), LongHopperIntakeBlockEntity.class));
        check(helper, intake.size() == 1 && intake.get(0).startsWith("gui.nooktech.long_hopper.status."), "an intake reads its line: " + intake);

        BlockState outlet = TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST);
        helper.setBlock(new BlockPos(3, 1, 3), outlet);
        List<String> alone = keys(helper.getBlockEntity(new BlockPos(3, 1, 3), LongHopperOutletBlockEntity.class));
        check(helper, alone.equals(List.of("gui.nooktech.outlet.priority_line", "gui.nooktech.outlet.status.not_joined")),
                "an outlet on its own says it is on no line: " + alone);
        TecGameTests.place(helper, new BlockPos(2, 1, 3), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.CHEST);
        List<String> joined = keys(helper.getBlockEntity(new BlockPos(3, 1, 3), LongHopperOutletBlockEntity.class));
        check(helper, joined.equals(List.of("gui.nooktech.outlet.priority_line", "gui.nooktech.outlet.status.fills")),
                "a pipe at its back and a chest before it: its priority, and that it fills the chest: " + joined);

        helper.setBlock(new BlockPos(5, 1, 1), TecBlocks.UTILITY_POLE.get());
        helper.setBlock(new BlockPos(5, 1, 5), TecBlocks.ZIPLINE_ANCHOR.get());
        helper.setBlock(new BlockPos(1, 1, 5), TecBlocks.CONVEYOR_BELT.get());
        check(helper, keys(helper.getBlockEntity(new BlockPos(5, 1, 1), UtilityPoleBlockEntity.class)).equals(List.of("gui.nooktech.utility_pole.wires")),
                "a pole reads its wires");
        check(helper, keys(helper.getBlockEntity(new BlockPos(5, 1, 5), ZiplineAnchorBlockEntity.class)).equals(List.of("gui.nooktech.zipline_anchor.cables")),
                "an anchor its cables");
        check(helper, keys(helper.getBlockEntity(new BlockPos(1, 1, 5), ConveyorBeltBlockEntity.class)).equals(List.of("gui.nooktech.conveyor_belt.still")),
                "a belt standing still says what turns it");
        helper.succeed();
    }

    private static List<String> keys(Readout readout) {
        List<String> keys = new ArrayList<>();
        Consumer<Component> each = line -> keys.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString());
        readout.jade(each);
        return keys;
    }

    /** A Large Battery's upper half reads as the battery and a Zipline Anchor's post as its foot; whole blocks as themselves. */
    static void wholes(GameTestHelper helper) {
        BlockState lower = TecBlocks.LARGE_BATTERY.get().defaultBlockState();
        helper.setBlock(new BlockPos(1, 1, 1), lower);
        helper.setBlock(new BlockPos(1, 2, 1), lower.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState anchor = TecBlocks.ZIPLINE_ANCHOR.get().defaultBlockState();
        for (int part = 0; part < ZiplineAnchorBlock.HEIGHT; part++) {
            helper.setBlock(new BlockPos(4, 1 + part, 1), anchor.setValue(ZiplineAnchorBlock.PART, part));
        }
        check(helper, helper.absolutePos(new BlockPos(1, 1, 1)).equals(body(helper, new BlockPos(1, 2, 1))), "the upper half reads as the battery");
        check(helper, body(helper, new BlockPos(1, 1, 1)) == null, "the lower half is the battery");
        check(helper, helper.absolutePos(new BlockPos(4, 1, 1)).equals(body(helper, new BlockPos(4, 3, 1))), "the anchor's top reads as its foot");
        helper.setBlock(new BlockPos(5, 1, 4), net.minecraft.world.level.block.Blocks.NETHER_BRICKS);
        check(helper, body(helper, new BlockPos(5, 1, 4)) == null, "a brick built into no furnace reads as itself");
        helper.succeed();
    }

    private static BlockPos body(GameTestHelper helper, BlockPos pos) {
        return JadeTargets.body(helper.getLevel(), helper.getBlockState(pos), helper.absolutePos(pos));
    }

    /**
     * Every text the screens and Jade lines show, in all eight languages: each status's line (Nookworks' own for the states
     * its machines share, whose keys are checked in its files) and the details, the tanks and their hints, the hint
     * tooltips, the Jade switches and lines, and the Nookworks screen words the add-on's screens use. A few say what they
     * must whatever the wording: the Motor's draw line its unit once, after both its figures.
     */
    static void texts(GameTestHelper helper) {
        List<String> keys = new ArrayList<>();
        for (TecStatus status : TecStatus.values()) {
            keys.add(status.translationKey());
        }
        for (String detail : List.of("empty", "no_water", "not_formed", "no_experience", "no_animals", "no_lapis", "nothing_to_brew", "crowded",
                "no_food", "no_enchantment", "no_pattern", "no_recipe", "wrong_stock",
                "auto_crafter.idle", "no_owner", "owner_away", "over_cap", "front_taken", "no_colour", "no_catalyst", "no_benzene",
                "no_methanol", "no_gunpowder", "no_iron", "dye_works.output_blocked")) {
            keys.add("gui.nooktech.status." + detail + ".detail");
        }
        for (TecLayout layout : TecMachineMenu.LAYOUTS) {
            if (layout.idleKey() != null) {
                keys.add(layout.idleKey());
                keys.add(layout.idleKey() + ".detail");
            }
            if (layout.runningKey() != null) {
                keys.add(layout.runningKey());
            }
        }
        for (String unbuilt : List.of("brick", "open", "tower")) {
            keys.add("gui.nooktech.status.not_formed.detail." + unbuilt);
        }
        for (TankKind kind : TankKind.values()) {
            keys.add(kind.translationKey());
        }
        // every tank's hint of where it comes from - but the experience tanks of the Enchanter and the Enchantment
        // Extractor, whose hint only said again what the gauge's own lines say (pipes, buckets and bottles: the trim of
        // 2026-11-25, 「説明のし過ぎ」)
        List<String> unhinted = List.of("enchanter.0", "enchantment_extractor.0");
        for (TecLayout layout : TecMachineMenu.LAYOUTS) {
            for (int t = 0; t < layout.tanks().size(); t++) {
                if (!unhinted.contains(layout.name() + "." + t)) {
                    keys.add("gui.nooktech.hint." + layout.name() + "." + t);
                }
            }
        }
        for (HopperStatus status : HopperStatus.values()) {
            keys.add(status.translationKey());
        }
        for (OutletStatus status : OutletStatus.values()) {
            keys.add(status.translationKey());
            if (status.detailKey() != null) {
                keys.add(status.detailKey());
            }
        }
        for (FaceMode mode : FaceMode.values()) {
            keys.add(mode.translationKey());
        }
        for (BatteryBlock.Side side : BatteryBlock.Side.values()) {
            keys.add("gui.nooktech.battery.side." + side.getSerializedName());
        }
        for (Direction direction : Direction.values()) {
            keys.add("direction.nookworks." + direction.getSerializedName()); // Nookworks' own, which a battery's face cells name
        }
        keys.addAll(TecHintTooltips.keys());
        TecJadeConfigs.ALL.forEach(id -> keys.add(TecJadeConfigs.translationKey(id)));
        keys.addAll(List.of("gui.nooktech.below", "gui.nooktech.long_hopper.status.no_outlet.detail",
                "gui.nooktech.long_hopper.status.outlet_faces_back.detail", "gui.nooktech.long_hopper.status.full.detail",
                "gui.nooktech.outlet.priority_line", "gui.nooktech.utility_pole.wires", "gui.nooktech.utility_pole.line",
                "gui.nooktech.utility_pole.taking", "gui.nooktech.utility_pole.giving", "message.nooktech.wire.already",
                "message.nooktech.wire.blocked", "message.nooktech.wire.needs", "message.nooktech.wire.start_full",
                "message.nooktech.wire.full", "message.nooktech.wire.too_far", "message.nooktech.wire.started",
                "message.nooktech.wire.dropped",
                "gui.nooktech.zipline_anchor.cables", "gui.nooktech.conveyor_belt.still", "gui.nooktech.conveyor_belt.idle",
                "gui.nooktech.conveyor_belt.blocked", "gui.nooktech.conveyor_belt.waiting",
                "message.nooktech.battery.gauge", "gui.nooktech.battery.charge", "gui.nooktech.battery.in", "gui.nooktech.battery.out",
                "gui.nooktech.battery.toward", "gui.nooktech.battery.face_hint", "gui.nooktech.power", "gui.nooktech.power.tooltip", "gui.nooktech.power.value",
                "gui.nooktech.slot.speed_gear", "gui.nooktech.slot.electrode", "gui.nooktech.jade.fitted", "gui.nooktech.jade.power",
                "gui.nooktech.enchanter.level", "gui.nooktech.enchanter.cost", "message.nooktech.enchanter.experience_only",
                "message.nooktech.enchanter.no_room", "gui.nooktech.auto_crafter.makes", "gui.nooktech.auto_crafter.makes_many",
                "gui.nooktech.auto_crafter.cell", "gui.nooktech.auto_crafter.cell.hint", "gui.nooktech.auto_crafter.unused",
                "gui.nooktech.enchantment_extractor.empty", "gui.nooktech.enchantment_extractor.takes_off",
                "gui.nooktech.enchantment_extractor.passes", "gui.nooktech.enchantment_extractor.chosen", "gui.nooktech.enchantment_extractor.cost",
                "gui.nooktech.enchantment_extractor.curse", "message.nooktech.enchantment_extractor.experience_only",
                "message.nooktech.enchantment_extractor.no_room", "gui.nooktech.block_breaker.target", "gui.nooktech.desulfurizer.generator",
                "gui.nooktech.desulfurizer.no_generator", "gui.nooktech.desulfurizer.no_generator.hint", "gui.nooktech.monitor.line",
                "gui.nooktech.monitor.line.hint", "gui.nooktech.monitor.lines", "gui.nooktech.monitor.scale",
                "gui.nooktech.battery.full_in", "gui.nooktech.battery.empty_in", "gui.nooktech.time.s", "gui.nooktech.time.ms",
                "gui.nooktech.dye_works.chosen", "gui.nooktech.dye_works.separator",
                "gui.nooktech.dye_works.reserves", "gui.nooktech.dye_works.making",
                "gui.nooktech.dye_works.locked", "gui.nooktech.dye_works.waiting", "gui.nooktech.dye_works.full",
                "gui.nooktech.dye_works.gunpowder", "gui.nooktech.dye_works.iron", "gui.nooktech.dye_works.catalyst.hint",
                "message.nooktech.dye_works.cannot", "jei.nooktech.note.dye_works", "jei.nooktech.note.dye_works_copper",
                "gui.nooktech.time.hm", "gui.nooktech.desulfurizer.chance", "gui.nooktech.fishing.open_water",
                "gui.nooktech.fishing.not_open_water", "gui.nooktech.fishing.not_open_water.jade", "gui.nooktech.motor.turn_stopped", "gui.nooktech.motor.draw", "gui.nooktech.motor.draw.tip",
                "gui.nooktech.long_hopper.gear", "gui.nooktech.long_hopper.pace",
                "gui.nooktech.block_placer.window", "gui.nooktech.block_placer.pace", "gui.nooktech.conveyor_belt.running_empty",
                "gui.nooktech.conveyor_belt.motor_stopped", "gui.nooktech.conveyor_belt.still_slope", "gui.nooktech.shaft.drives_rpm",
                "gui.nooktech.shaft.drives_still", "gui.nooktech.shaft.two_drives_stalled", "gui.nooktech.shaft.two_drives_turning", "gui.nooktech.shaft.two_drives_one_turning",
                "gui.nooktech.shaft.two_drives_still", "gui.nooktech.loading_arm.run_backward", "message.nooktech.gearbox.output",
                "message.nooktech.gearbox.input"));
        // the Storage Terminal's settings drawer: its head, its fill line and its rows, each worded to fit its room
        for (String drawer : List.of("all", "many", "together", "at", "ender", "slots", "locked", "unlocked", "insert", "extract")) {
            keys.add("gui.nooktech.storage.settings." + drawer);
        }
        List<String> empties = List.of("no_containers", "none_chosen", "no_match", "nothing").stream()
                .map(empty -> "gui.nooktech.storage.empty." + empty).toList();
        keys.addAll(empties);
        for (String chunk : List.of("kept", "of", "power", "rate", "allowance", "owner", "nobody", "power.tooltip",
                "allowance.tooltip", "chunk", "own", "cell.kept", "cell.waiting", "cell.free", "not_yours", "jade")) {
            keys.add("gui.nooktech.chunk_loader." + chunk);
        }
        for (String nookworks : List.of("running_percent", "energy", "uses", "makes", "lasts", "progress", "tank", "slot_takes",
                "status.no_power.detail", "below")) {
            keys.add("gui.nookworks.machine." + nookworks);
        }
        ResourceManager packs = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                helper.getLevel().getServer().getServerResources().resourceManager().listPacks().toList());
        // every hint written is shown by some item (the Solar Trough's was written and never shown: the 2026-12-05 self-review)
        JsonObject english = lang(packs, "nooktech", "en_us");
        List<String> unshown = english == null ? List.of("en_us not found") : english.keySet().stream()
                .filter(key -> key.startsWith("tooltip.nooktech.hint.") && !TecHintTooltips.keys().contains(key)).sorted().toList();
        check(helper, unshown.isEmpty(), "hints written that no item shows: " + unshown);
        List<String> missing = new ArrayList<>();
        for (String code : LANGUAGES) {
            Map<String, JsonObject> tables = new LinkedHashMap<>();
            for (String key : keys) {
                String namespace = key.contains(".nookworks.") ? "nookworks" : "nooktech";
                JsonObject table = tables.computeIfAbsent(namespace, ns -> lang(packs, ns, code));
                if (table == null || !table.has(key) || table.get(key).getAsString().isBlank()) {
                    missing.add(code + ": " + key);
                }
            }
            // a Monitor's empty line field: no number in it, the row's own cell shows it ("1  Line 1" read as a fault)
            JsonObject ours = tables.get("nooktech");
            if (ours != null && ours.has("gui.nooktech.monitor.line.hint") && ours.get("gui.nooktech.monitor.line.hint").getAsString().contains("%")) {
                missing.add(code + ": gui.nooktech.monitor.line.hint repeats its line's number");
            }
            // a lone container's place in the drawer: all three of its coordinates, whatever the wording
            if (ours != null && ours.has("gui.nooktech.storage.settings.at")
                    && ours.get("gui.nooktech.storage.settings.at").getAsString().split("%s", -1).length != 4) {
                missing.add(code + ": gui.nooktech.storage.settings.at does not give all three coordinates");
            }
            // a wait's units (TecText#duration): seconds with one figure, minutes and seconds or hours and minutes with two
            for (String unit : List.of("s", "ms", "hm")) {
                String time = "gui.nooktech.time." + unit;
                if (ours != null && ours.has(time) && ours.get(time).getAsString().split("%s", -1).length != unit.length() + 1) {
                    missing.add(code + ": " + time + " does not take its " + unit.length() + " figure(s)");
                }
            }
            // the Motor's draw line: its two figures, plain numbers from its screen, and the unit once at its end, after the
            // idle figure too (it followed the first only, the idle figure left a bare number)
            String draw = ours != null && ours.has("gui.nooktech.motor.draw") ? ours.get("gui.nooktech.motor.draw").getAsString() : null;
            if (draw != null && !(draw.split("%s", -1).length == 3 && draw.endsWith("%s FE/t") && draw.indexOf("FE/t") == draw.lastIndexOf("FE/t"))) {
                missing.add(code + ": gui.nooktech.motor.draw does not end on its unit, once, after both figures: " + draw);
            }
            // the Desulfurizer's idle detail writes out its chance: one coal in COAL_PER_DUST
            String chance = switch (code) {
                case "en_us" -> "1 in " + DesulfurizerBlockEntity.COAL_PER_DUST;
                case "ja_jp" -> DesulfurizerBlockEntity.COAL_PER_DUST + "分の1";
                default -> null;
            };
            String detail = "gui.nooktech.status.desulfurizer.idle.detail";
            if (chance != null && ours != null && ours.has(detail) && !ours.get(detail).getAsString().contains(chance)) {
                missing.add(code + ": " + detail + " does not say " + chance);
            }
            // an empty list's words, centred on their plate: no full stop, as the status line beside them (a trailing 。
            // inks only the left of its cell, and pushed them off the plate's middle)
            for (String empty : empties) {
                if (ours != null && ours.has(empty) && ours.get(empty).getAsString().strip().matches("(?s).*[.\u3002]$")) {
                    missing.add(code + ": " + empty + " ends in a full stop");
                }
            }
        }
        check(helper, missing.isEmpty(), "texts missing: " + missing);
        helper.succeed();
    }

    /** A language file as the client loads it (Nookworks' or ours), read from the game's packs; null if there is none. */
    static JsonObject lang(ResourceManager packs, String namespace, String code) {
        Optional<Resource> resource = packs.getResource(Identifier.fromNamespaceAndPath(namespace, "lang/" + code + ".json"));
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream in = resource.get().open()) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private ScreenTests() {}
}

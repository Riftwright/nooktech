package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;
import org.jspecify.annotations.Nullable;

import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.photo.Photo;
import dev.nookworks.photo.PhotoPrints;
import dev.nookworks.poster.Posters;
import dev.nookworks.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * A machine's screen judges a machine holding things as the machine itself does (ScreenTests' clientSlots asks only empty
 * ones). Each machine is opened as a player opens it: its menu on the server, and the client's stand-in made from what the
 * opening sends; the stand-in is given what a sync gives it - the slots' contents and the menu's figures - and every item,
 * with a few that are more than their id (enchanted books, a potion, photos), is asked of every one of the machine's
 * slots on both, as a click or a hand at the screen asks: with each slot holding one of something it takes, with each
 * holding a full stack, and in the states some machines have besides - a brewer's place closed, a crafter's pattern set,
 * an Enchanter's choice made, a Quarry's unit in place - and each shift-click again with each of the screen's tabs open
 * (Nookworks' machine tabs: the Liquid tab's two slots, the Add-on tab's parts). A screen looser than its machine shows a click putting something
 * in that the next sync takes back out - the flash the user saw (2026-11-06) - and a stricter one refuses what goes in.
 */
public final class FilledScreenTests {
    private FilledScreenTests() {
    }

    static void register() {
        test("machine_screens_judge_a_filled_machine_as_the_machine_does", 40, FilledScreenTests::filled);
        test("sorting_tunnel_screens_judge_a_filled_tunnel_as_the_tunnel_does", 40, FilledScreenTests::tunnels);
    }

    /**
     * The Sorting Tunnels' screens as a player opens them: the tunnel's menu on the server and the client's stand-in made
     * from the opening and synced, each tunnel empty, with an entry in each list, with both lists full, and the Precision's
     * with Exact on and a tag and a mod entry in it. Every item is asked of every one of the screen's own slots on both
     * (ghosts: none takes anything), the client shows the lists the server holds, and each sample shift-clicked in from
     * the inventory registers the same on both - nowhere, when the lists are full.
     */
    static void tunnels(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ItemStack> probes = new ArrayList<>(BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(stack -> !stack.isEmpty()).toList());
        probes.add(dev.nookworks.sorter.SorterTags.entry(new ItemStack(Items.OAK_PLANKS), net.minecraft.tags.ItemTags.PLANKS));
        probes.add(dev.nookworks.sorter.SorterTags.modEntry(new ItemStack(Items.DIRT)));
        List<ItemStack> samples = List.of(new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.DIAMOND_PICKAXE),
                new ItemStack(Items.OAK_PLANKS, 8), new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        List<String> wrong = new ArrayList<>();
        int[] moved = {0};
        BlockPos pos = new BlockPos(3, 1, 3);
        for (Block block : List.of(TecBlocks.SORTING_TUNNEL.get(), TecBlocks.PRECISION_SORTING_TUNNEL.get())) {
            List<Map.Entry<String, Consumer<dev.nooktech.conveyor.SortingTunnelBlockEntity>>> states = new ArrayList<>();
            states.add(Map.entry("empty", tunnel -> {
            }));
            states.add(Map.entry("an entry each side", tunnel -> {
                tunnel.rightList().setItem(0, new ItemStack(Items.IRON_INGOT));
                tunnel.leftList().setItem(2, new ItemStack(Items.GOLD_INGOT));
            }));
            states.add(Map.entry("full", tunnel -> {
                for (int i = 0; i < dev.nooktech.conveyor.SortingTunnelBlockEntity.LIST; i++) {
                    tunnel.rightList().setItem(i, probes.get(i).copyWithCount(1));
                    tunnel.leftList().setItem(i, probes.get(100 + i).copyWithCount(1));
                }
            }));
            if (block == TecBlocks.PRECISION_SORTING_TUNNEL.get()) {
                states.add(Map.entry("Exact on, a tag and a mod entry", tunnel -> {
                    tunnel.toggleExact();
                    tunnel.rightList().setItem(0, probes.get(probes.size() - 2).copy());
                    tunnel.leftList().setItem(0, probes.get(probes.size() - 1).copy());
                }));
            }
            for (Map.Entry<String, Consumer<dev.nooktech.conveyor.SortingTunnelBlockEntity>> state : states) {
                String what = BuiltInRegistries.BLOCK.getKey(block).getPath() + " (" + state.getKey() + ")";
                for (ItemStack sample : samples) {
                    helper.setBlock(pos, Blocks.AIR);
                    helper.setBlock(pos, block.defaultBlockState().setValue(dev.nooktech.conveyor.ConveyorBeltBlock.FACING, Direction.EAST));
                    dev.nooktech.conveyor.SortingTunnelBlockEntity tunnel = helper.getBlockEntity(pos, dev.nooktech.conveyor.SortingTunnelBlockEntity.class);
                    state.getValue().accept(tunnel);
                    Screens screens = openTunnel(level, tunnel);
                    if (screens == null) {
                        wrong.add(what + ": no screen opened");
                        continue;
                    }
                    AbstractContainerMenu server = screens.server();
                    AbstractContainerMenu client = screens.client();
                    int own = ((dev.nooktech.conveyor.SortingTunnelMenu) server).inventoryStart();
                    if (sample == samples.getFirst()) {
                        for (int index = 0; index < own; index++) {
                            if (!ItemStack.matches(server.slots.get(index).getItem(), client.slots.get(index).getItem())) {
                                wrong.add(what + " slot " + index + " shows " + client.slots.get(index).getItem() + ", holds " + server.slots.get(index).getItem());
                            }
                            for (ItemStack probe : probes) {
                                if (server.slots.get(index).mayPlace(probe) != client.slots.get(index).mayPlace(probe)
                                        || server.slots.get(index).mayPlace(probe)) {
                                    wrong.add(what + " slot " + index + " " + BuiltInRegistries.ITEM.getKey(probe.getItem()) + ": taken in");
                                    break;
                                }
                            }
                        }
                    }
                    screens.player().getInventory().setItem(9, sample.copy());
                    screens.other().getInventory().setItem(9, sample.copy());
                    int from = -1;
                    for (int index = 0; index < server.slots.size(); index++) {
                        Slot slot = server.slots.get(index);
                        if (slot.container == screens.player().getInventory() && slot.getContainerSlot() == 9) {
                            from = index;
                        }
                    }
                    List<ItemStack> before = new ArrayList<>();
                    for (int index = 0; index < own; index++) {
                        before.add(server.slots.get(index).getItem().copy());
                    }
                    server.quickMoveStack(screens.player(), from);
                    client.quickMoveStack(screens.other(), from);
                    for (int index = 0; index < own; index++) {
                        ItemStack there = server.slots.get(index).getItem();
                        if (!ItemStack.matches(there, before.get(index))) {
                            moved[0]++;
                        }
                        if (!ItemStack.matches(there, client.slots.get(index).getItem())) {
                            wrong.add(what + ": " + sample + " shift-clicked: slot " + index + " holds " + client.slots.get(index).getItem()
                                    + " on the screen, " + there + " in the tunnel");
                        }
                    }
                    server.removed(screens.player());
                }
            }
        }
        helper.setBlock(pos, Blocks.AIR);
        check(helper, moved[0] > 10, "the shift-clicks should register things, or they compare nothing: " + moved[0]);
        check(helper, wrong.isEmpty(), wrong.size() + " judged otherwise on a tunnel's screen than by the tunnel, such as " + wrong.stream().limit(12).toList());
        helper.succeed();
    }

    /** Opens {@code tunnel} as a player does - its menu, and the data its opening sends - and makes the client's stand-in, synced. */
    private static @Nullable Screens openTunnel(ServerLevel level, dev.nooktech.conveyor.SortingTunnelBlockEntity tunnel) {
        Opening opening = new Opening();
        Player player = opener(level, opening);
        player.openMenu(tunnel, buf -> tunnel.writeClientSideData(null, buf));
        if (opening.provider == null) {
            return null;
        }
        AbstractContainerMenu server = opening.provider.createMenu(1, player.getInventory(), player);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        if (opening.writer != null) {
            opening.writer.accept(buf);
        }
        Player other = opener(level, new Opening());
        AbstractContainerMenu client = server.getType().create(1, other.getInventory(), buf);
        Sync sync = new Sync();
        server.setSynchronizer(sync);
        client.initializeContents(0, sync.items, ItemStack.EMPTY);
        for (int i = 0; i < sync.data.length; i++) {
            client.setData(i, sync.data[i]);
        }
        return new Screens(server, player, client, other);
    }

    /** What an opening sent: its menu's maker and the writer of what the client's stand-in is made from. */
    private static final class Opening {
        @Nullable MenuProvider provider;
        @Nullable Consumer<RegistryFriendlyByteBuf> writer;
    }

    /** A player whose openings are kept, not sent: the server's menu and the client's are both made from them here. */
    private static Player opener(ServerLevel level, Opening opening) {
        return new Player(level, new GameProfile(UUID.randomUUID(), "screen-probe")) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }

            @Override
            public boolean isClientAuthoritative() {
                return false;
            }

            @Override
            public OptionalInt openMenu(@Nullable MenuProvider provider, @Nullable Consumer<RegistryFriendlyByteBuf> writer) {
                opening.provider = provider;
                opening.writer = writer;
                return OptionalInt.of(1);
            }
        };
    }

    /** A sync's first message, kept to be given to the client's menu as the game gives it. */
    private static final class Sync implements ContainerSynchronizer {
        List<ItemStack> items = List.of();
        int[] data = new int[0];

        @Override
        public void sendInitialData(AbstractContainerMenu container, List<ItemStack> slotItems, ItemStack carried, int[] dataSlots) {
            this.items = slotItems;
            this.data = dataSlots;
        }

        @Override
        public void sendSlotChange(AbstractContainerMenu container, int slotIndex, ItemStack itemStack) {
        }

        @Override
        public void sendCarriedChange(AbstractContainerMenu container, ItemStack itemStack) {
        }

        @Override
        public void sendDataChange(AbstractContainerMenu container, int id, int value) {
        }

        @Override
        public RemoteSlot createSlot() {
            return RemoteSlot.PLACEHOLDER;
        }
    }

    private static Map<String, Block> machines() {
        Map<String, Block> blocks = new LinkedHashMap<>();
        blocks.put("electric_sifter", TecBlocks.ELECTRIC_SIFTER.get());
        blocks.put("fishing_machine", TecBlocks.FISHING_MACHINE.get());
        blocks.put("auto_brewer", TecBlocks.AUTO_BREWER.get());
        blocks.put("enchanter", TecBlocks.ENCHANTER.get());
        blocks.put("feeder", TecBlocks.FEEDER.get());
        blocks.put("wire_drawer", TecBlocks.WIRE_DRAWER.get());
        blocks.put("pumpkin_carver", TecBlocks.PUMPKIN_CARVER.get());
        blocks.put("centrifuge", TecBlocks.CENTRIFUGE.get());
        blocks.put("auto_crafter", TecBlocks.AUTO_CRAFTER.get());
        blocks.put("chunk_loader", TecBlocks.CHUNK_LOADER.get());
        blocks.put("quarry", TecBlocks.QUARRY.get());
        blocks.put("enchantment_extractor", TecBlocks.ENCHANTMENT_EXTRACTOR.get());
        blocks.put("block_placer", TecBlocks.BLOCK_PLACER.get());
        blocks.put("coke_oven", TecBlocks.COKE_OVEN.get());
        blocks.put("blast_furnace", TecBlocks.BLAST_FURNACE.get());
        blocks.put("sinter_machine", TecBlocks.SINTER_MACHINE.get());
        blocks.put("converter", TecBlocks.CONVERTER.get());
        blocks.put("arc_furnace", TecBlocks.ARC_FURNACE.get());
        blocks.put("ropeway_station", TecBlocks.ROPEWAY_STATION.get());
        blocks.put("monitor", TecBlocks.MONITOR_CONTROLLER.get());
        blocks.put("dye_works", TecBlocks.DYE_WORKS.get());
        return blocks;
    }

    static void filled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ItemStack> probes = new ArrayList<>(BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(stack -> !stack.isEmpty()).toList());
        probes.add(book(level, Enchantments.SILK_TOUCH, 1));
        probes.add(book(level, Enchantments.FORTUNE, 3));
        probes.add(book(level, Enchantments.SHARPNESS, 5));
        probes.add(book(level, Enchantments.EFFICIENCY, 4));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        EnchantmentHelper.updateEnchantments(sword, e -> e.set(enchantment(level, Enchantments.SHARPNESS), 5));
        probes.add(sword);
        probes.add(PotionContents.createItemStack(Items.POTION, Potions.WATER));
        probes.add(PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
        probes.add(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SWIFTNESS));
        probes.add(MonitorControllerBlockEntity.screenCopy(1));
        probes.add(Posters.item(PhotoPrints.id(1, new Photo.Size(2, 2))));
        // what a player shift-clicks in from the inventory, each landing where the server puts it on both sides
        List<ItemStack> samples = List.of(new ItemStack(ModItems.BRASS_MESH.get()), new ItemStack(ModItems.GOLD_SORTER_GEAR.get(), 4),
                new ItemStack(Items.FISHING_ROD), new ItemStack(Items.LAPIS_LAZULI, 8), new ItemStack(Items.BOOK, 2),
                new ItemStack(Items.DIAMOND_PICKAXE), book(level, Enchantments.SILK_TOUCH, 1), book(level, Enchantments.FORTUNE, 3), sword,
                PotionContents.createItemStack(Items.POTION, Potions.WATER), PotionContents.createItemStack(Items.POTION, Potions.AWKWARD),
                new ItemStack(Items.GLASS_BOTTLE, 16), new ItemStack(Items.NETHER_WART, 5), new ItemStack(Items.REDSTONE, 5),
                new ItemStack(Items.GRAVEL, 32), new ItemStack(Items.COBBLESTONE, 32), new ItemStack(Items.WHEAT, 10),
                new ItemStack(Items.COAL, 10), new ItemStack(Items.COPPER_INGOT, 16), new ItemStack(Items.IRON_INGOT, 3),
                new ItemStack(Items.GOLD_INGOT, 3), new ItemStack(Items.OAK_PLANKS, 8), new ItemStack(Items.STICK, 8),
                new ItemStack(Items.PUMPKIN, 4), MonitorControllerBlockEntity.screenCopy(1), Posters.item(PhotoPrints.id(1, new Photo.Size(2, 2))),
                // the Dye Works' gunpowder, iron (a nugget, an Iron Dust), methanol bottles and catalyst copper
                new ItemStack(Items.GUNPOWDER, 8), new ItemStack(Items.IRON_NUGGET, 9), new ItemStack(dev.nooktech.registry.TecItems.IRON_DUST.get(), 3),
                new ItemStack(dev.nookworks.registry.ModOil.METHANOL.get(), 4), new ItemStack(Items.COPPER_BLOCK.weathering().unaffected(), 2),
                // buckets and bottles for the Liquid tab's two slots
                new ItemStack(Items.BUCKET, 2), new ItemStack(dev.nooktech.registry.TecFluids.COAL_TAR_BUCKET.get()),
                new ItemStack(dev.nooktech.registry.TecFluids.BENZENE_BOTTLE.get(), 3), new ItemStack(ModItems.EXPERIENCE_BUCKET.get()),
                new ItemStack(Items.WATER_BUCKET));
        List<String> wrong = new ArrayList<>();
        int[] moved = {0};
        BlockPos pos = new BlockPos(3, 1, 3);
        for (Map.Entry<String, Block> entry : machines().entrySet()) {
            String name = entry.getKey();
            List<Map.Entry<String, Consumer<TecMachineBlockEntity>>> states = new ArrayList<>();
            states.add(Map.entry("empty", machine -> {
            }));
            states.add(Map.entry("one of each", machine -> fill(machine, probes, false)));
            states.add(Map.entry("full", machine -> fill(machine, probes, true)));
            switch (name) {
                case "auto_brewer" -> {
                    states.add(Map.entry("a place closed", machine -> ((AutoBrewerBlockEntity) machine).toggleClosed(1)));
                    states.add(Map.entry("a place closed, the rest filled", machine -> {
                        ((AutoBrewerBlockEntity) machine).toggleClosed(2);
                        fill(machine, probes, false);
                    }));
                }
                case "auto_crafter" -> states.add(Map.entry("a pattern set", machine -> {
                    AutoCrafterBlockEntity crafter = (AutoCrafterBlockEntity) machine;
                    crafter.pattern().setItem(0, new ItemStack(Items.OAK_PLANKS));
                    crafter.pattern().setItem(3, new ItemStack(Items.OAK_PLANKS));
                    crafter.pattern().setItem(1, new ItemStack(Items.STICK));
                }));
                case "enchanter" -> states.add(Map.entry("a choice made", machine ->
                        ((EnchanterBlockEntity) machine).chooseForTest(Identifier.withDefaultNamespace("sharpness"), 3)));
                case "quarry" -> states.add(Map.entry("a Cutting Unit in", machine -> machine.setItem(0, new ItemStack(TecItems.CUTTING_UNIT.get()))));
                case "monitor" -> states.add(Map.entry("a photo in", machine -> machine.setItem(0,
                        Posters.item(PhotoPrints.id(1, new Photo.Size(2, 2))))));
                case "dye_works" -> states.add(Map.entry("colours chosen, copper in", machine -> {
                    dev.nooktech.dye.DyeWorksBlockEntity works = (dev.nooktech.dye.DyeWorksBlockEntity) machine;
                    works.setItem(dev.nooktech.dye.DyeWorksBlockEntity.CATALYST, new ItemStack(Items.COPPER_BLOCK.weathering().unaffected()));
                    works.choose(dev.nooktech.dye.Dye.RED, dev.nooktech.dye.Dye.CYAN);
                    fill(machine, probes, false);
                }));
                default -> {
                }
            }
            for (Map.Entry<String, Consumer<TecMachineBlockEntity>> state : states) {
                helper.setBlock(pos, Blocks.AIR);
                Block block = entry.getValue();
                helper.setBlock(pos, block instanceof TecMachineBlock machineBlock
                        ? block.defaultBlockState().setValue(machineBlock.facing(), Direction.NORTH) : block.defaultBlockState());
                TecMachineBlockEntity machine = helper.getBlockEntity(pos, TecMachineBlockEntity.class);
                state.getValue().accept(machine);
                compare(level, machine, name + " (" + state.getKey() + ")", probes, samples, wrong, moved);
                for (int slot = 0; slot < machine.getContainerSize(); slot++) {
                    machine.setItem(slot, ItemStack.EMPTY);
                }
            }
        }
        helper.setBlock(pos, Blocks.AIR);
        check(helper, moved[0] > 100, "the shift-clicks should put things in, or they compare nothing: " + moved[0]);
        check(helper, wrong.isEmpty(), wrong.size() + " judged otherwise on a screen than by its machine, such as " + wrong.stream().limit(12).toList());
        helper.succeed();
    }

    /** Puts in each slot, in turn, the first probe the machine then takes there: one of it, or as many as it holds. */
    private static void fill(TecMachineBlockEntity machine, List<ItemStack> probes, boolean full) {
        for (int slot = 0; slot < machine.getContainerSize(); slot++) {
            if (!machine.getItem(slot).isEmpty()) {
                continue;
            }
            for (ItemStack probe : probes) {
                if (machine.canPlaceItem(slot, probe)) {
                    ItemStack put = probe.copyWithCount(1);
                    if (full) {
                        put.setCount(Math.min(machine.getMaxStackSize(put), put.getMaxStackSize()));
                    }
                    machine.setItem(slot, put);
                    break;
                }
            }
        }
    }

    /** A machine's screen as both sides have it: the server's menu, and the client's made from the opening and synced. */
    private record Screens(AbstractContainerMenu server, Player player, AbstractContainerMenu client, Player other) {
    }

    /** Opens {@code machine} as a player does and makes the client's menu from the opening, synced; null if none opened. */
    private static @Nullable Screens open(ServerLevel level, TecMachineBlockEntity machine) {
        Opening opening = new Opening();
        Player player = opener(level, opening);
        machine.openScreen(player);
        if (opening.provider == null) {
            return null;
        }
        AbstractContainerMenu server = opening.provider.createMenu(1, player.getInventory(), player);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        if (opening.writer != null) {
            opening.writer.accept(buf);
        }
        Player other = opener(level, new Opening());
        AbstractContainerMenu client = server.getType().create(1, other.getInventory(), buf);
        Sync sync = new Sync();
        server.setSynchronizer(sync);
        client.initializeContents(0, sync.items, ItemStack.EMPTY);
        for (int i = 0; i < sync.data.length; i++) {
            client.setData(i, sync.data[i]);
        }
        return new Screens(server, player, client, other);
    }

    /**
     * Asks every probe of every one of the machine's slots on both sides; then shift-clicks each sample in from the
     * inventory on both and compares where it went, the machine put back as it was after each.
     */
    private static void compare(ServerLevel level, TecMachineBlockEntity machine, String what, List<ItemStack> probes, List<ItemStack> samples,
            List<String> wrong, int[] moved) {
        Screens screens = open(level, machine);
        if (screens == null) {
            wrong.add(what + ": no screen opened");
            return;
        }
        AbstractContainerMenu server = screens.server();
        AbstractContainerMenu client = screens.client();
        Player player = screens.player();
        Inventory inventory = player.getInventory();
        for (int index = 0; index < server.slots.size(); index++) {
            Slot onServer = server.slots.get(index);
            if (onServer.container == inventory) {
                continue;
            }
            Slot onClient = client.slots.get(index);
            for (ItemStack probe : probes) {
                boolean takes = onServer.mayPlace(probe);
                if (takes != onClient.mayPlace(probe)) {
                    wrong.add(what + " slot " + index + " " + BuiltInRegistries.ITEM.getKey(probe.getItem())
                            + (probe.getComponentsPatch().isEmpty() ? "" : "*") + (takes ? ": refused on the screen" : ": taken on the screen only"));
                }
            }
        }
        server.removed(player);
        List<ItemStack> before = new ArrayList<>();
        for (int slot = 0; slot < machine.getContainerSize(); slot++) {
            before.add(machine.getItem(slot).copy());
        }
        // each shift-click with every tab shut, then with each tab the screen has open on both sides (Nookworks' machine
        // tabs: a tab's slots take what they take only while it is open, and then before the machine's own)
        List<dev.nookworks.menu.tab.MachineTab> opens = new ArrayList<>();
        opens.add(null);
        if (server instanceof dev.nookworks.menu.tab.TabbedMenu tabbed) {
            for (dev.nookworks.menu.tab.MachineTab tab : dev.nookworks.menu.tab.MachineTab.values()) {
                if (tabbed.tabs().has(tab) && tab != dev.nookworks.menu.tab.MachineTab.SETTINGS) {
                    opens.add(tab);
                }
            }
        }
        for (ItemStack sample : samples) {
            for (dev.nookworks.menu.tab.MachineTab open : opens) {
                Screens again = open(level, machine);
                if (again.server() instanceof dev.nookworks.menu.tab.TabbedMenu onServer && again.client() instanceof dev.nookworks.menu.tab.TabbedMenu onClient) {
                    onServer.tabs().setOpen(open);
                    onClient.tabs().setOpen(open);
                }
                int from = -1;
                for (int index = 0; index < again.server().slots.size(); index++) {
                    Slot slot = again.server().slots.get(index);
                    if (slot.container == again.player().getInventory() && slot.getContainerSlot() == 9) {
                        from = index;
                    }
                }
                if (from >= 0) {
                    again.player().getInventory().setItem(9, sample.copy());
                    again.other().getInventory().setItem(9, sample.copy());
                    again.server().quickMoveStack(again.player(), from);
                    if (again.player().getInventory().getItem(9).getCount() < sample.getCount()) {
                        moved[0]++;
                    }
                    again.client().quickMoveStack(again.other(), from);
                    for (int index = 0; index < again.server().slots.size(); index++) {
                        Slot onServer = again.server().slots.get(index);
                        if (onServer.container == again.player().getInventory()) {
                            continue;
                        }
                        ItemStack there = onServer.getItem();
                        ItemStack shown = again.client().slots.get(index).getItem();
                        if (!ItemStack.matches(there, shown)) {
                            wrong.add(what + (open == null ? "" : " (" + open + " open)") + ": " + sample + " shift-clicked: slot " + index + " holds "
                                    + shown + " on the screen, " + there + " in the machine");
                        }
                    }
                }
                again.server().removed(again.player());
                for (int slot = 0; slot < machine.getContainerSize(); slot++) {
                    machine.setItem(slot, before.get(slot).copy());
                }
            }
        }
    }

    private static Holder<Enchantment> enchantment(ServerLevel level, net.minecraft.resources.ResourceKey<Enchantment> key) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static ItemStack book(ServerLevel level, net.minecraft.resources.ResourceKey<Enchantment> key, int lvl) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        stored.set(enchantment(level, key), lvl);
        book.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return book;
    }
}

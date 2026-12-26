package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;

import dev.nooktech.GhostSlots;
import dev.nooktech.cart.HandTruck;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.SortingTunnelBlockEntity;
import dev.nooktech.conveyor.SortingTunnelMenu;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.monitor.MonitorControllerBlock;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import dev.nooktech.monitor.MonitorMenu;
import dev.nooktech.packing.PackedBarrelBlockEntity;
import dev.nooktech.packing.Packing;
import dev.nooktech.quarry.LargeQuarryBlockEntity;
import dev.nooktech.quarry.LargeQuarryMenu;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.quarry.QuarryMenu;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.storage.StockSensorBlockEntity;
import dev.nooktech.storage.StockSensorMenu;
import dev.nooktech.transport.CoordinateTransporterBlockEntity;
import dev.nooktech.transport.TransporterMenu;
import dev.nooktech.transport.TransporterMode;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What Nookworks' whole review of 2026-12-24 passed on, the add-on having the same holes: the wheel over a ghost slot
 * stops at its screen, where Mouse Tweaks cleared the ghost; a spawn egg's data is an operator's to set on the add-on's
 * entities, where a Hand Truck took any block from it; and a Packed Storage Barrel opens into a Storage Barrel only.
 */
final class Review1224Tests {
    private Review1224Tests() {}

    static void register() {
        test("wheel_over_a_ghost_slot_stops_at_its_screen", Review1224Tests::wheel);
        test("spawn_eggs_data_is_an_operators_to_set_on_the_add_ons_entities", Review1224Tests::egg);
        test("packed_storage_barrel_made_up_with_another_block_opens_into_nothing", Review1224Tests::madeUpPacking);
        test("transporters_row_answers_a_plain_click_only", Review1224Tests::rowClicks);
    }

    /**
     * {@code menu}'s ghost {@code index} holding something, shown: the wheel over it stops at the screen. What a notch
     * down played where the screen let the wheel go on - Mouse Tweaks 2.31's plain left click on the slot with an empty
     * hand (read in its jar, seen in a game) - is played here after: it takes the ghost away if {@code cleared}, as it
     * did in play, and leaves one that only a right click clears.
     */
    private static void keeps(GameTestHelper helper, String what, AbstractContainerMenu menu, ServerPlayer player, int index, boolean cleared) {
        Slot slot = menu.getSlot(index);
        check(helper, slot.hasItem() && slot.isActive(), what + ": set and shown");
        check(helper, GhostSlots.keepsWheel(menu, player, s -> s.index == index), what + ": the wheel over it stops at the screen");
        menu.clicked(index, 0, ContainerInput.PICKUP, player);
        check(helper, slot.getItem().isEmpty() == cleared, what + ": the click a notch played " + (cleared ? "took it away" : "left it") + ": " + slot.getItem());
    }

    /** The slot of {@code menu} that shows {@code player}'s inventory slot {@code inventorySlot}. */
    private static int inventorySlot(AbstractContainerMenu menu, ServerPlayer player, int inventorySlot) {
        for (Slot slot : menu.slots) {
            if (slot.container == player.getInventory() && slot.getContainerSlot() == inventorySlot) {
                return slot.index;
            }
        }
        throw new IllegalStateException("no slot for the inventory's " + inventorySlot);
    }

    /**
     * Every ghost of the add-on's screens - a Sorting Tunnel's entry and its picker's sample, an Auto Crafter's pattern
     * cell, the Stock Sensor's item, a Monitor's stock line and a photo's screen copy, both Quarries' filters, a
     * Transporter's row - keeps the wheel; a stack in the player's inventory, a machine's own slot and an empty ghost do
     * not, so the wheel moves things there as it does in a chest. The rule alone: that the screens ask it is seen in
     * a game (PLAN), no screen being made on a test server.
     */
    static void wheel(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);

        // a Sorting Tunnel's entry
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, TecBlocks.SORTING_TUNNEL.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        SortingTunnelMenu tunnel = new SortingTunnelMenu(1, player.getInventory(), helper.getBlockEntity(at, SortingTunnelBlockEntity.class));
        check(helper, !GhostSlots.keepsWheel(tunnel, player, slot -> slot.index == 0), "an empty entry does not keep the wheel: nothing is clicked for it");
        tunnel.setCarried(cobble.copy());
        tunnel.clicked(0, 0, ContainerInput.PICKUP, player);
        tunnel.setCarried(ItemStack.EMPTY);
        keeps(helper, "a Sorting Tunnel's entry", tunnel, player, 0, true);
        // a stack in the inventory under the same screen: the wheel is left to whoever asks
        player.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 7));
        int inInventory = inventorySlot(tunnel, player, 9);
        check(helper, !GhostSlots.keepsWheel(tunnel, player, slot -> slot.index == inInventory), "a stack in the inventory does not keep the wheel");
        check(helper, !GhostSlots.keepsWheel(tunnel, player, slot -> false), "nor the screen with the pointer over no slot");
        player.getInventory().setItem(9, ItemStack.EMPTY);

        // the Precision Sorting Tunnel's picker: its sample
        BlockPos precise = new BlockPos(1, 1, 3);
        helper.setBlock(precise, TecBlocks.PRECISION_SORTING_TUNNEL.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        SortingTunnelMenu picking = new SortingTunnelMenu(2, player.getInventory(), helper.getBlockEntity(precise, SortingTunnelBlockEntity.class));
        picking.picker().button(player, picking.picker().openButton());
        picking.setCarried(cobble.copy());
        picking.clicked(picking.sampleSlot(), 0, ContainerInput.PICKUP, player);
        picking.setCarried(ItemStack.EMPTY);
        check(helper, picking.picking(), "the picker open");
        keeps(helper, "the picker's sample", picking, player, picking.sampleSlot(), true);

        // an Auto Crafter's pattern cell, and beside it one of its own slots
        BlockPos bench = new BlockPos(3, 1, 1);
        helper.setBlock(bench, TecBlocks.AUTO_CRAFTER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        AutoCrafterBlockEntity crafter = helper.getBlockEntity(bench, AutoCrafterBlockEntity.class);
        AutoCrafterMenu crafting = new AutoCrafterMenu(3, player.getInventory(), crafter, crafter.pattern(), crafter.made(), TecMachineMenu.data(crafter),
                crafter, crafter.getBlockPos());
        crafting.setCarried(cobble.copy());
        crafting.clicked(AutoCrafterMenu.PATTERN_SLOT, 0, ContainerInput.PICKUP, player);
        crafting.setCarried(ItemStack.EMPTY);
        crafter.setItem(0, cobble.copy());
        check(helper, crafting.getSlot(0).hasItem() && crafting.getSlot(0).isActive() && !GhostSlots.keepsWheel(crafting, player, slot -> slot.index == 0),
                "an Auto Crafter's own slot does not keep the wheel: " + crafting.getSlot(0).getItem());
        keeps(helper, "an Auto Crafter's pattern cell", crafting, player, AutoCrafterMenu.PATTERN_SLOT, true);

        // the Stock Sensor's item
        StockSensorBlockEntity sensor = StockTests.sensorAt(helper, new BlockPos(3, 1, 3), Direction.UP);
        StockSensorMenu sensing = new StockSensorMenu(4, player.getInventory(), sensor);
        sensing.setCarried(cobble.copy());
        sensing.clicked(0, 0, ContainerInput.PICKUP, player);
        sensing.setCarried(ItemStack.EMPTY);
        keeps(helper, "the Stock Sensor's item", sensing, player, 0, true);

        // a Monitor's stock line (only a right click clears it: the wheel never did), and a camera photo's copy on its screen
        BlockPos desk = new BlockPos(5, 1, 1);
        helper.setBlock(desk, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH));
        MonitorControllerBlockEntity controller = helper.getBlockEntity(desk, MonitorControllerBlockEntity.class);
        MonitorMenu monitor = MonitorMenu.server(5, player.getInventory(), controller);
        monitor.photosShown = false;
        monitor.stockShown = true;
        monitor.setCarried(cobble.copy());
        monitor.clicked(MonitorMenu.STOCK_SLOT, 0, ContainerInput.PICKUP, player);
        monitor.setCarried(ItemStack.EMPTY);
        keeps(helper, "a Monitor's stock line", monitor, player, MonitorMenu.STOCK_SLOT, false);
        monitor.photosShown = true;
        monitor.stockShown = false;
        controller.setItem(0, MonitorControllerBlockEntity.screenCopy(1));
        keeps(helper, "a photo's copy on a Monitor", monitor, player, 0, true);

        // both Quarries' filters, their owner's to set
        BlockPos pit = new BlockPos(5, 1, 3);
        helper.setBlock(pit, TecBlocks.QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        QuarryBlockEntity quarry = helper.getBlockEntity(pit, QuarryBlockEntity.class);
        quarry.setOwner(player.getUUID());
        QuarryMenu digging = QuarryMenu.server(6, player.getInventory(), quarry, "", true);
        digging.setCarried(cobble.copy());
        digging.clicked(QuarryMenu.DISCARD_SLOT, 0, ContainerInput.PICKUP, player);
        digging.setCarried(ItemStack.EMPTY);
        keeps(helper, "a Quarry's filter", digging, player, QuarryMenu.DISCARD_SLOT, true);
        helper.setBlock(pit, Blocks.AIR);
        BlockPos large = new BlockPos(5, 1, 5);
        helper.setBlock(large, TecBlocks.LARGE_QUARRY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        LargeQuarryBlockEntity largeQuarry = helper.getBlockEntity(large, LargeQuarryBlockEntity.class);
        largeQuarry.setOwner(player.getUUID());
        LargeQuarryMenu diggingLarge = LargeQuarryMenu.server(7, player.getInventory(), largeQuarry, "", true);
        diggingLarge.setCarried(cobble.copy());
        diggingLarge.clicked(LargeQuarryMenu.DISCARD_SLOT, 0, ContainerInput.PICKUP, player);
        diggingLarge.setCarried(ItemStack.EMPTY);
        keeps(helper, "a Large Quarry's filter", diggingLarge, player, LargeQuarryMenu.DISCARD_SLOT, true);
        helper.setBlock(large, Blocks.AIR);

        // a Coordinate Transporter's row
        CoordinateTransporterBlockEntity transporter = TransporterTests.transporter(helper, new BlockPos(1, 1, 5), TransporterMode.ENERGY);
        TransporterTests.add(helper, transporter, new BlockPos(3, 1, 5), Direction.DOWN);
        transporter.setOwner(player.getUUID());
        TransporterMenu sending = TransporterMenu.server(8, player.getInventory(), transporter);
        sending.setCarried(cobble.copy());
        sending.clicked(TransporterMenu.GHOST_START, 0, ContainerInput.PICKUP, player);
        sending.setCarried(ItemStack.EMPTY);
        keeps(helper, "a Transporter's row", sending, player, TransporterMenu.GHOST_START, true);
        helper.succeed();
    }

    /**
     * A Coordinate Transporter's row, set: no click but a plain one changes it - a hotbar's number key, the swap key, the
     * drop key, a shift-click, a double click, a drag, the middle button, with a hand empty or full - where each cleared
     * it or set it to what was held. A plain click still sets it to what is held and clears it with an empty hand.
     */
    static void rowClicks(GameTestHelper helper) {
        ServerPlayer player = PackingTests.player(helper, new BlockPos(2, 1, 2), Direction.NORTH, ItemStack.EMPTY);
        CoordinateTransporterBlockEntity transporter = TransporterTests.transporter(helper, new BlockPos(1, 1, 5), TransporterMode.ENERGY);
        TransporterTests.add(helper, transporter, new BlockPos(3, 1, 5), Direction.DOWN);
        transporter.setOwner(player.getUUID());
        TransporterMenu menu = TransporterMenu.server(8, player.getInventory(), transporter);
        Slot row = menu.getSlot(TransporterMenu.GHOST_START);
        menu.setCarried(new ItemStack(Items.COBBLESTONE, 16));
        menu.clicked(TransporterMenu.GHOST_START, 0, ContainerInput.PICKUP, player);
        check(helper, row.getItem().is(Items.COBBLESTONE) && menu.getCarried().getCount() == 16, "a plain click sets the row to what is held, which stays in hand: " + row.getItem());
        for (ItemStack held : List.of(ItemStack.EMPTY, new ItemStack(Items.DIAMOND))) {
            for (ContainerInput input : ContainerInput.values()) {
                if (input == ContainerInput.PICKUP) {
                    continue;
                }
                for (int button : new int[] {0, 1, 8, 40}) {
                    menu.setCarried(held.copy());
                    menu.clicked(TransporterMenu.GHOST_START, button, input, player);
                    check(helper, row.getItem().is(Items.COBBLESTONE) && row.getItem().getCount() == 1 && ItemStack.matches(held, menu.getCarried()),
                            input + " " + button + " with " + held + " in hand leaves the row and the hand: " + row.getItem() + ", " + menu.getCarried());
                }
            }
        }
        menu.setCarried(new ItemStack(Items.DIAMOND));
        menu.clicked(TransporterMenu.GHOST_START, 0, ContainerInput.PICKUP, player);
        check(helper, row.getItem().is(Items.DIAMOND), "a plain click sets it to something else: " + row.getItem());
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(TransporterMenu.GHOST_START, 0, ContainerInput.PICKUP, player);
        check(helper, row.getItem().isEmpty(), "and with an empty hand clears it: " + row.getItem());
        helper.succeed();
    }

    /** A command block set to run by itself, as a load a Hand Truck or a packing would carry: what no one may carry. */
    private static CarriedBlock commandBlock() {
        CompoundTag command = new CompoundTag();
        command.putString("Command", "say made up");
        command.putBoolean("auto", true);
        return new CarriedBlock(List.of(new CarriedBlock.Part(BlockPos.ZERO, Blocks.COMMAND_BLOCK.defaultBlockState(), command)));
    }

    /**
     * A spawn egg made up to hold a Hand Truck with a command block on it, used by a creative player who is no operator:
     * the truck stands empty - the same data read by the game itself is a load, so the egg was one a truck reads. The
     * Zipline's handle and the Gondola are built the same way.
     */
    static void egg(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CompoundTag data = new CompoundTag();
        data.store("carried", CarriedBlock.CODEC, commandBlock());
        ItemStack egg = new ItemStack(Items.PIG_SPAWN_EGG);
        egg.set(DataComponents.ENTITY_DATA, TypedEntityData.of(TecEntities.HAND_TRUCK.get(), data));
        ServerPlayer player = PackingTests.player(helper, new BlockPos(2, 1, 4), Direction.NORTH, egg);
        player.setGameMode(GameType.CREATIVE);
        check(helper, !level.getServer().getPlayerList().isOp(player.nameAndId()), "the player is no operator");
        InteractionResult used = egg.useOn(PackingTests.click(helper, player, new BlockPos(2, 0, 2), Direction.UP));
        List<HandTruck> trucks = level.getEntitiesOfClass(HandTruck.class, new AABB(helper.absolutePos(new BlockPos(2, 1, 2))).inflate(2));
        check(helper, used.consumesAction() && trucks.size() == 1, "the egg makes a Hand Truck: " + used + ", " + trucks.size());
        check(helper, trucks.get(0).carried() == null && !trucks.get(0).loaded(), "with nothing on it: " + trucks.get(0).carried());
        HandTruck read = HandTruck.standing(level, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 1, 2))), 0.0F);
        egg.get(DataComponents.ENTITY_DATA).loadInto(read);
        check(helper, read.carried() != null && read.carried().state().is(Blocks.COMMAND_BLOCK), "the egg's data is a load to a truck that reads it: " + read.carried());
        trucks.forEach(HandTruck::discard);
        check(helper, TecEntities.HAND_TRUCK.get().onlyOpCanSetNbt() && TecEntities.GONDOLA.get().onlyOpCanSetNbt()
                && TecEntities.ZIPLINE_TROLLEY.get().onlyOpCanSetNbt(), "all three of the add-on's entities keep their data to operators");
        helper.succeed();
    }

    /**
     * A Packed Storage Barrel made up to hold a command block, a barrel with a command block beside it, two barrels, or
     * one barrel two blocks off: nothing comes out of any, and the made-up item set down stands packed under an empty
     * hand, holding what it held - never taken off, so a torch on its side stays.
     */
    static void madeUpPacking(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(2, 1, 2);
        CarriedBlock madeUp = commandBlock();
        check(helper, !Packing.unpack(level, helper.absolutePos(at), Direction.NORTH, madeUp, null) && helper.getBlockState(at).isAir(),
                "a command block does not come out of a packing: " + helper.getBlockState(at));
        CarriedBlock beside = new CarriedBlock(List.of(new CarriedBlock.Part(BlockPos.ZERO, ModBlocks.IRON_STORAGE.get().defaultBlockState(), new CompoundTag()),
                new CarriedBlock.Part(BlockPos.ZERO.above(), Blocks.COMMAND_BLOCK.defaultBlockState(), new CompoundTag())));
        check(helper, !Packing.unpack(level, helper.absolutePos(at), Direction.NORTH, beside, null) && helper.getBlockState(at).isAir()
                && helper.getBlockState(at.above()).isAir(), "nor a barrel with one beside it: " + helper.getBlockState(at) + ", " + helper.getBlockState(at.above()));
        BlockState barrel = ModBlocks.IRON_STORAGE.get().defaultBlockState();
        CarriedBlock two = new CarriedBlock(List.of(new CarriedBlock.Part(BlockPos.ZERO, barrel, new CompoundTag()),
                new CarriedBlock.Part(BlockPos.ZERO.above(), barrel, new CompoundTag())));
        check(helper, !Packing.unpack(level, helper.absolutePos(at), Direction.NORTH, two, null) && helper.getBlockState(at).isAir()
                && helper.getBlockState(at.above()).isAir(), "nor two barrels: " + helper.getBlockState(at) + ", " + helper.getBlockState(at.above()));
        CarriedBlock off = new CarriedBlock(List.of(new CarriedBlock.Part(new BlockPos(0, 0, 2), barrel, new CompoundTag())));
        check(helper, !Packing.unpack(level, helper.absolutePos(at), Direction.NORTH, off, null) && helper.getBlockState(at.south(2)).isAir(),
                "nor one barrel two blocks off: " + helper.getBlockState(at.south(2)));
        CarriedBlock one = new CarriedBlock(List.of(new CarriedBlock.Part(BlockPos.ZERO, barrel, new CompoundTag())));
        check(helper, Packing.unpacks(one) && !Packing.unpacks(madeUp) && !Packing.unpacks(two) && !Packing.unpacks(off), "one barrel where it stands is what a wrap packs");
        ServerPlayer player = PackingTests.player(helper, new BlockPos(2, 1, 4), Direction.NORTH, Packing.packed(level, madeUp));
        player.setGameMode(GameType.CREATIVE);
        InteractionResult set = player.getMainHandItem().getItem().useOn(PackingTests.click(helper, player, new BlockPos(2, 0, 2), Direction.UP));
        check(helper, set.consumesAction() && helper.getBlockState(at).is(TecBlocks.PACKED_STORAGE_BARREL.get()),
                "the made-up item is set down packed: " + set + ", " + helper.getBlockState(at));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.setBlock(at.east(), Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.EAST));
        BlockState packed = helper.getBlockState(at);
        InteractionResult opened = packed.useWithoutItem(level, player,
                new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(at)), Direction.SOUTH, helper.absolutePos(at), false));
        check(helper, !opened.consumesAction() && helper.getBlockState(at).is(TecBlocks.PACKED_STORAGE_BARREL.get()),
                "an empty hand opens nothing, it stands packed: " + opened + ", " + helper.getBlockState(at));
        check(helper, madeUp.equals(helper.getBlockEntity(at, PackedBarrelBlockEntity.class).carried()), "holding what it held");
        check(helper, helper.getBlockState(at.east()).is(Blocks.WALL_TORCH), "never taken off: the torch on its side stays: " + helper.getBlockState(at.east()));
        helper.succeed();
    }
}

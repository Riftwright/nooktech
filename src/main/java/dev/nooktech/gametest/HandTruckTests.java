package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.serverPlayer;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.cart.HandTruck;
import dev.nooktech.cart.HandTrucks;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecItems;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.carry.Carrying;
import dev.nookworks.rope.ChestVehicles;
import dev.nookworks.rope.TiedLoadEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Hand Truck (dev.nooktech.cart): choosing only with a truck parked beside, a refused block saying why with no frame,
 * a full barrel loaded whole leaving air and set down whole with its facing (turned with the truck), its load through a
 * save, its load set down when it is broken or killed - never lost - and its pusher taking hold and letting go: used, by
 * sneaking, left behind, or gone. And a chest boat's or chest minecart's chest taken on and put back (Nookworks'
 * ChestVehicles), chosen by the same sneaking click on the vehicle.
 */
final class HandTruckTests {
    private HandTruckTests() {}

    static void register() {
        test("hand_truck_item_sets_one_down_and_is_kept_where_the_truck_is_kept_out", HandTruckTests::setDown);
        test("hand_truck_chooses_a_block_only_with_a_truck_beside", HandTruckTests::chooses);
        test("hand_truck_rolls_heard_by_its_pace", HandTruckTests::rollHeard);
        test("hand_truck_refuses_a_block_that_may_not_go_and_says_why", HandTruckTests::refuses);
        test("hand_truck_pushed_up_against_a_chest_takes_it", HandTruckTests::againstChest);
        test("hand_truck_a_little_too_far_from_a_chest_says_to_come_closer", HandTruckTests::comeCloser);
        test("hand_truck_loads_a_full_barrel_and_leaves_air", HandTruckTests::loads);
        test("hand_truck_sets_its_load_down_with_its_contents_and_facing", HandTruckTests::unloads);
        test("hand_truck_turns_its_load_with_it", HandTruckTests::turns);
        test("hand_truck_keeps_its_load_through_a_save", HandTruckTests::saved);
        test("hand_truck_carries_a_chest_too_big_to_be_an_item_and_sets_it_down_whole", HandTruckTests::oversize);
        test("hand_truck_broken_sets_its_load_down_and_gives_itself_back", HandTruckTests::broken);
        test("hand_truck_killed_with_nowhere_to_set_its_load_ties_it_up", HandTruckTests::nowhere);
        test("hand_truck_is_taken_hold_of_and_let_go", 100, HandTruckTests::holds);
        test("hand_truck_is_let_go_when_left_behind_or_its_pusher_goes", 100, HandTruckTests::letGo);
        test("hand_truck_climbs_a_slab_not_a_block_and_its_pusher_cannot_jump", 100, HandTruckTests::steps);
        test("hand_truck_takes_a_chest_boats_chest_and_leaves_a_plain_boat", HandTruckTests::boatOut);
        test("hand_truck_puts_its_chest_into_a_plain_boat_and_takes_it_out_again", HandTruckTests::boatIn);
        test("hand_truck_takes_a_chest_minecarts_chest_and_puts_it_back", HandTruckTests::cart);
        test("hand_truck_leaves_a_tied_chest_a_lead_and_a_boat_with_no_truck_beside_to_the_game_and_refuses_a_ridden_cart", HandTruckTests::vehicleRefused);
        test("hand_truck_picks_the_truck_with_a_chest_and_drops_a_vehicle_gone_or_drifted_off", 60, HandTruckTests::vehicleChoice);
        test("hand_truck_takes_and_sets_down_nothing_for_one_in_adventure_mode", HandTruckTests::adventure);
    }

    /** A truck standing at {@code cell}'s bottom middle, facing {@code facing}. */
    static HandTruck truck(GameTestHelper helper, BlockPos cell, Direction facing) {
        HandTruck truck = HandTruck.standing(helper.getLevel(), Vec3.atBottomCenterOf(helper.absolutePos(cell)), facing.toYRot());
        helper.getLevel().addFreshEntity(truck);
        return truck;
    }

    /** A barrel facing {@code facing} at {@code pos}, a stack of each of three things in it. */
    static BarrelBlockEntity barrel(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing));
        BarrelBlockEntity barrel = helper.getBlockEntity(pos, BarrelBlockEntity.class);
        barrel.setItem(0, new ItemStack(Items.DIAMOND, 64));
        barrel.setItem(5, new ItemStack(Items.IRON_INGOT, 32));
        barrel.setItem(26, new ItemStack(Items.OAK_LOG, 16));
        return barrel;
    }

    private static boolean full(BarrelBlockEntity barrel) {
        return countIn(barrel, Items.DIAMOND) == 64 && countIn(barrel, Items.IRON_INGOT) == 32 && countIn(barrel, Items.OAK_LOG) == 16;
    }

    private static int lyingAround(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(7, 7, 7)).size();
    }

    /**
     * The Hand Truck's item used on a block's top, in survival: a truck stands on it and one item is used up. Where the
     * truck is kept out of the level - another mod's say on what joins it - nothing is set down and the item is kept (the
     * review of 2026-12-26: it was used up all the same, and its sound played).
     */
    static void setDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos floor = new BlockPos(3, 1, 3);
        helper.setBlock(floor, Blocks.STONE);
        BlockPos on = helper.absolutePos(floor);
        ItemStack held = new ItemStack(TecItems.HAND_TRUCK.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        net.minecraft.world.item.context.UseOnContext use = new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false));
        AABB round = new AABB(on).inflate(2);
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> keptOut = event -> {
            if (event.getEntity() instanceof HandTruck && round.contains(event.getEntity().position())) {
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, keptOut);
        InteractionResult refused;
        try {
            refused = held.getItem().useOn(use);
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(keptOut);
        }
        check(helper, !refused.consumesAction() && held.getCount() == 2 && level.getEntitiesOfClass(HandTruck.class, round).isEmpty(),
                "kept out of the level, nothing is set down and the item is kept: " + refused + ", " + held.getCount());
        InteractionResult set = held.getItem().useOn(use);
        List<HandTruck> trucks = level.getEntitiesOfClass(HandTruck.class, round);
        check(helper, set.consumesAction() && held.getCount() == 1 && trucks.size() == 1,
                "let in, one stands and one item is used up: " + set + ", " + held.getCount() + ", " + trucks.size());
        trucks.forEach(Entity::discard);
        helper.succeed();
    }

    /**
     * Sneak-using a block with an empty hand picks a truck only when one is parked beside it: none there, nothing is
     * chosen (the click is the game's); with one a block off, the barrel is chosen on it, framed for its chooser alone;
     * a pushed truck is never picked.
     */
    static void chooses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        barrel(helper, at, Direction.UP);
        check(helper, HandTrucks.beside(level, helper.absolutePos(at), Direction.UP) == null, "with no truck beside, none is picked");
        HandTruck far = truck(helper, new BlockPos(6, 1, 6), Direction.NORTH);
        check(helper, HandTrucks.beside(level, helper.absolutePos(at), Direction.UP) == null, "one three blocks off is not beside");
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        check(helper, HandTrucks.beside(level, helper.absolutePos(at), Direction.UP) == truck, "the truck a block off is picked");
        check(helper, truck.choose(player, helper.absolutePos(at)), "the barrel is chosen");
        check(helper, truck.chooserId() == player.getId() && truck.frameFrom().equals(helper.absolutePos(at)) && truck.frameTo().equals(helper.absolutePos(at)),
                "framed for its chooser");
        check(helper, far.chooserId() < 0, "nothing on the other truck");
        truck.takeHold(player);
        check(helper, truck.chooserId() < 0 && truck.chosen() == null, "taken hold of, its choice is dropped");
        check(helper, HandTrucks.beside(level, helper.absolutePos(at), Direction.UP) == null, "and a pushed truck is never picked");
        helper.succeed();
    }

    /** A fence beside a truck may not go: chosen, it says why - in the truck's words - and shows no frame. */
    static void refuses(GameTestHelper helper) {
        ServerPlayer player = serverPlayer(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, Blocks.OAK_FENCE);
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        check(helper, !truck.choose(player, helper.absolutePos(at)), "a fence is not chosen");
        check(helper, truck.chooserId() < 0, "and no frame shows");
        check(helper, !truck.load(helper.getLevel(), helper.absolutePos(at), player), "nor loaded");
        check(helper, helper.getBlockState(at).is(Blocks.OAK_FENCE), "it stands where it was");
        // the block the truck stands on is not taken from under it
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.BARREL);
        HandTruck on = truck(helper, new BlockPos(1, 2, 1), Direction.SOUTH);
        check(helper, !on.choose(player, helper.absolutePos(new BlockPos(1, 1, 1))), "the barrel it stands on is not chosen");
        helper.succeed();
    }

    /**
     * Pushed up against a chest until it stops, a truck's edge is in the chest's cell - a chest's sides stand a
     * sixteenth inside it - and it stands on nothing of the chest: it takes it. One standing on a chest still may not.
     */
    static void againstChest(GameTestHelper helper) {
        ServerPlayer player = serverPlayer(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, Blocks.CHEST);
        BlockPos chest = helper.absolutePos(at);
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        // as near as the chest's side lets it come: its edge 0.06 inside the chest's cell
        Vec3 toward = Vec3.atBottomCenterOf(chest).subtract(truck.position());
        truck.setPos(truck.position().add(toward.scale(0.07)));
        check(helper, truck.getBoundingBox().intersects(new AABB(chest)), "the truck's edge is in the chest's cell");
        check(helper, truck.choose(player, chest), "pushed up against the chest, it chooses it");
        check(helper, truck.load(helper.getLevel(), chest, player), "and takes it");
        check(helper, helper.getBlockState(at).isAir(), "the chest's cell is air");
        // and puts it back where it stood, without being drawn back first: its edge is in that cell, not in the chest
        Vec3 stood = truck.position();
        truck.setPos(stood.add(toward.scale(0.1)));
        check(helper, !truck.choose(player, chest), "pushed on into where the chest stood, it does not set the chest down into itself");
        truck.setPos(stood);
        check(helper, truck.choose(player, chest) && truck.useChoice(player), "where it stopped against the chest, it sets it down again");
        check(helper, helper.getBlockState(at).is(Blocks.CHEST) && !truck.loaded(), "the chest stands in its cell again");
        check(helper, truck.choose(player, chest) && truck.load(helper.getLevel(), chest, player), "and is taken again");
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.CHEST);
        HandTruck on = truck(helper, new BlockPos(1, 2, 1), Direction.SOUTH);
        BlockPos below = helper.absolutePos(new BlockPos(1, 1, 1));
        check(helper, !on.choose(player, below), "the chest it stands on is not chosen");
        // hanging over the chest's edge, its middle a quarter of a block past the chest's cell: it stands on it still
        Vec3 side = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 1, 1))).subtract(Vec3.atBottomCenterOf(below));
        on.setPos(on.position().add(side.scale(0.75)));
        check(helper, !new AABB(below).contains(on.position().add(0.0, -0.5, 0.0)) && !on.choose(player, below),
                "nor is it when the truck hangs over its edge");
        helper.succeed();
    }

    /**
     * An empty truck parked a little too far from a chest - two and a half blocks, middle to middle - and the chest
     * sneak-used with an empty hand: the chest does not open, nothing is chosen, and its player is told to bring the truck
     * closer (the user, 2026-12-22: it opened, and nothing said why). A fence there, which no truck takes, a truck four
     * blocks off and a loaded one leave the click to the game: the chest opens as ever.
     */
    static void comeCloser(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        BlockPos at = new BlockPos(3, 1, 4);
        helper.setBlock(at, Blocks.CHEST);
        BlockPos chest = helper.absolutePos(at);
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        truck.setPos(truck.position().add(0.0, 0.0, -0.5));
        check(helper, HandTrucks.beside(level, chest, Direction.NORTH) == null && HandTrucks.justOutOfReach(level, chest),
                "two and a half blocks off it is not beside the chest, and nearly is");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, sneakUseBlock(player, level, chest, Direction.NORTH).contains("message.nooktech.hand_truck.closer"), "its player is told to bring it closer");
        check(helper, player.containerMenu == player.inventoryMenu && truck.chooserId() < 0, "the chest is not opened, and nothing is chosen");
        helper.setBlock(at.east(), Blocks.OAK_FENCE);
        check(helper, !HandTrucks.justOutOfReach(level, helper.absolutePos(at.east())), "a fence, which no truck takes, asks nothing");
        // Nookworks' Iron Pot: a truck carries it, and a sneaking empty hand takes its dish out - that click stays the pot's
        helper.setBlock(at.west(), dev.nookworks.registry.ModCooking.IRON_POT.get());
        BlockPos pot = helper.absolutePos(at.west());
        check(helper, dev.nookworks.carry.Carrying.couldCarry(level.getBlockState(pot)) && truck.nearly(pot) && !HandTrucks.justOutOfReach(level, pot),
                "an Iron Pot as far off asks nothing: its own sneaking click is left to it");
        check(helper, !sneakUseBlock(player, level, pot, Direction.NORTH).contains("message.nooktech.hand_truck.closer"), "and it is not said at it");
        truck.setPos(truck.position().add(0.0, 0.0, -1.5));
        check(helper, !HandTrucks.justOutOfReach(level, chest), "four blocks off it is not nearly beside");
        check(helper, sneakUseBlock(player, level, chest, Direction.NORTH).isEmpty() && player.containerMenu != player.inventoryMenu, "the chest opens, as ever");
        player.closeContainer();
        truck.setPos(truck.position().add(0.0, 0.0, 1.5));
        barrel(helper, new BlockPos(4, 1, 1), Direction.UP);
        check(helper, truck.choose(player, helper.absolutePos(new BlockPos(4, 1, 1))) && truck.useChoice(player) && truck.loaded(), "the truck loaded with a barrel");
        check(helper, !HandTrucks.justOutOfReach(level, chest), "a loaded truck asks nothing");
        // on the chest's far face: the spot that face looks into is out of the loaded truck's reach, so the click is the game's
        check(helper, sneakUseBlock(player, level, chest, Direction.SOUTH).isEmpty() && player.containerMenu != player.inventoryMenu, "the chest opens");
        player.closeContainer();
        helper.succeed();
    }

    /** {@code player} sneak-uses the block at {@code pos} on its {@code face} with what they hold, as the game does it: the keys of what they are told over the hotbar. */
    private static List<String> sneakUseBlock(ServerPlayer player, ServerLevel level, BlockPos pos, Direction face) {
        io.netty.channel.embedded.EmbeddedChannel channel = (io.netty.channel.embedded.EmbeddedChannel) player.connection.getConnection().channel();
        channel.runPendingTasks();
        channel.flushOutbound();
        while (channel.readOutbound() != null) {
            // what was sent before the click
        }
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), face, pos, false));
        player.setShiftKeyDown(false);
        channel.runPendingTasks();
        channel.flushOutbound();
        List<String> told = new ArrayList<>();
        for (Object out = channel.readOutbound(); out != null; out = channel.readOutbound()) {
            if (out instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat && chat.overlay()
                    && chat.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words) {
                told.add(words.getKey());
            }
        }
        return told;
    }

    /** A full barrel loaded: its cell is air, nothing spilt or dropped, the truck carries it whole and shows it. */
    static void loads(GameTestHelper helper) {
        ServerPlayer player = serverPlayer(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        barrel(helper, at, Direction.UP);
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        check(helper, truck.choose(player, helper.absolutePos(at)), "chosen");
        check(helper, truck.interact(player, InteractionHand.MAIN_HAND, truck.position()) == InteractionResult.SUCCESS, "the truck used");
        check(helper, helper.getBlockState(at).isAir(), "the barrel's cell is air");
        check(helper, lyingAround(helper) == 0, "nothing spilt or dropped");
        check(helper, truck.carried() != null && truck.carried().state().is(Blocks.BARREL) && truck.loaded(), "the truck carries the barrel");
        check(helper, !truck.held() && truck.chooserId() < 0, "loaded, not taken hold of, the choice used up");
        helper.succeed();
    }

    /**
     * Loaded, a spot beside it chosen and the truck used: the barrel stands there, full, facing as it did; the truck empty.
     * A spot with something in it is refused, the load kept.
     */
    static void unloads(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        barrel(helper, at, Direction.EAST);
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        check(helper, truck.load(level, helper.absolutePos(at), player), "loaded");
        BlockPos stone = new BlockPos(2, 1, 2);
        helper.setBlock(stone, Blocks.STONE);
        check(helper, !truck.choose(player, helper.absolutePos(stone)), "a spot with stone in it is refused");
        check(helper, HandTrucks.cellFor(truck, level, helper.absolutePos(new BlockPos(4, 0, 2)), Direction.UP).equals(helper.absolutePos(new BlockPos(4, 1, 2))),
                "loaded, a click on the ground beside picks the cell over it");
        BlockPos spot = new BlockPos(4, 1, 2);
        check(helper, truck.choose(player, helper.absolutePos(spot)), "the spot beside is chosen");
        check(helper, !TecGameTests.earned(helper, player, dev.nooktech.advancement.TecTriggers.MOVED_HOUSE), "not moved yet");
        check(helper, truck.useChoice(player), "and the load set down there");
        // a barrel with things in it set down somewhere else: Moving Day
        check(helper, TecGameTests.earned(helper, player, dev.nooktech.advancement.TecTriggers.MOVED_HOUSE), "moved house: Moving Day");
        BlockState state = helper.getBlockState(spot);
        check(helper, state.is(Blocks.BARREL) && state.getValue(BarrelBlock.FACING) == Direction.EAST, "the barrel stands there facing as it did: " + state);
        check(helper, full(helper.getBlockEntity(spot, BarrelBlockEntity.class)), "full as it was");
        check(helper, truck.carried() == null && !truck.loaded(), "the truck empty");
        check(helper, lyingAround(helper) == 0, "nothing dropped");
        helper.succeed();
    }

    /** A chest loaded on a truck facing south, set down from it turned to face west: the chest has turned a quarter with it. */
    static void turns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        helper.getBlockEntity(at, ChestBlockEntity.class).setItem(3, new ItemStack(Items.EMERALD, 7));
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        check(helper, truck.load(level, helper.absolutePos(at), null), "loaded");
        truck.setYRot(Direction.WEST.toYRot());
        check(helper, truck.unload(level, helper.absolutePos(new BlockPos(2, 1, 2)), null), "set down");
        BlockState state = helper.getBlockState(new BlockPos(2, 1, 2));
        check(helper, state.is(Blocks.CHEST) && state.getValue(ChestBlock.FACING) == Direction.EAST,
                "turned a quarter clockwise with the truck, north to east: " + state);
        check(helper, countIn(helper.getBlockEntity(new BlockPos(2, 1, 2), ChestBlockEntity.class), Items.EMERALD) == 7, "with its emeralds");
        helper.succeed();
    }

    /** A loaded truck saved and read back: its load whole, the way it faced when loaded, its own facing. */
    static void saved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 1, 3);
        barrel(helper, at, Direction.NORTH);
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.EAST);
        check(helper, truck.load(level, helper.absolutePos(at), null), "loaded");
        ProblemReporter.Collector problems = new ProblemReporter.Collector();
        TagValueOutput output = TagValueOutput.createWithContext(problems, level.registryAccess());
        check(helper, truck.save(output), "saved");
        CompoundTag tag = output.buildResult();
        HandTruck loaded = TecEntities.HAND_TRUCK.get().create(level, EntitySpawnReason.LOAD);
        check(helper, loaded != null, "a truck to read it into");
        loaded.load(TagValueInput.create(problems, level.registryAccess(), tag));
        check(helper, !problems.hasAnyProblems(), "read without problems: " + problems.getTreeReport());
        check(helper, loaded.carried() != null && loaded.carried().equals(truck.carried()), "its load whole");
        check(helper, loaded.loadedFacing() == Direction.EAST && loaded.facing() == Direction.EAST && loaded.loaded(), "its facings");
        check(helper, loaded.carried().parts().get(0).data() != null && loaded.carried().parts().get(0).data().getListOrEmpty("Items").size() == 3,
                "the barrel's three stacks in it");
        helper.succeed();
    }

    /**
     * A chest of 27 shulker boxes, each full of named stacks: its data well over the 64 KB Nookworks keeps for a carried
     * block made an item, so its sized check refuses it. The truck, which makes no item of its load, takes it all the same
     * (Nookworks' any-size pair; the user, 2026-12-19), keeps it through a save, and sets it down with every box and stack.
     */
    static void oversize(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        ChestBlockEntity chest = helper.getBlockEntity(at, ChestBlockEntity.class);
        for (int box = 0; box < 27; box++) {
            List<ItemStack> inside = new ArrayList<>();
            for (int slot = 0; slot < 27; slot++) {
                ItemStack paper = new ItemStack(Items.PAPER, 64);
                paper.set(DataComponents.CUSTOM_NAME, Component.literal("Ledger " + box + "-" + slot + " " + "x".repeat(200)));
                inside.add(paper);
            }
            ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
            shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(inside));
            chest.setItem(box, shulker);
        }
        check(helper, !Carrying.check(level, helper.absolutePos(at), null).isOk(), "too big for an item: Nookworks' sized check refuses it");
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        check(helper, truck.load(level, helper.absolutePos(at), null), "the truck loads it all the same");
        check(helper, truck.carried() != null && truck.carried().bytes() > CarriedBlock.MAX_BYTES,
                "its load over the 64 KB: " + (truck.carried() == null ? 0 : truck.carried().bytes()));
        check(helper, helper.getBlockState(at).isAir(), "the chest gone from its place");
        ProblemReporter.Collector problems = new ProblemReporter.Collector();
        TagValueOutput output = TagValueOutput.createWithContext(problems, level.registryAccess());
        check(helper, truck.save(output), "saved");
        HandTruck read = TecEntities.HAND_TRUCK.get().create(level, EntitySpawnReason.LOAD);
        check(helper, read != null, "a truck to read it into");
        read.load(TagValueInput.create(problems, level.registryAccess(), output.buildResult()));
        check(helper, !problems.hasAnyProblems() && truck.carried().equals(read.carried()), "read back whole: " + problems.getTreeReport());
        BlockPos spot = new BlockPos(2, 1, 2);
        check(helper, truck.unload(level, helper.absolutePos(spot), null), "set down");
        ChestBlockEntity down = helper.getBlockEntity(spot, ChestBlockEntity.class);
        int boxes = 0;
        for (int box = 0; box < 27; box++) {
            ItemStack shulker = down.getItem(box);
            List<ItemStack> inside = shulker.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
            if (shulker.is(Items.SHULKER_BOX) && inside.size() == 27
                    && inside.get(26).getHoverName().getString().startsWith("Ledger " + box + "-26 ")) {
                boxes++;
            }
        }
        check(helper, boxes == 27, "every box set down full, its stacks named as they were: " + boxes);
        helper.succeed();
    }

    /**
     * Its rolling loop by its pace (client.HandTruckSounds; the user took it by ear 2026-11-15, heard at these): silent
     * standing, then pitch 0.85 at half volume sneaking, 1.0 at three quarters walking, 1.2 full sprinting, rising between
     * them and never past those; the sound is registered (BlockTests' sounds test checks its entry and subtitle).
     */
    static void rollHeard(GameTestHelper helper) {
        check(helper, HandTruck.rollVolume(0.0) == 0.0F && HandTruck.rollVolume(HandTruck.ROLL_STILL / 2) == 0.0F, "standing: silent");
        check(helper, HandTruck.rollPitch(HandTruck.ROLL_SLOW) == 0.85F && HandTruck.rollVolume(HandTruck.ROLL_SLOW) == 0.5F,
                "sneaking: 0.85, half");
        check(helper, Math.abs(HandTruck.rollPitch(HandTruck.ROLL_WALK) - 1.0F) < 1.0E-5F && Math.abs(HandTruck.rollVolume(HandTruck.ROLL_WALK) - 0.75F) < 1.0E-5F,
                "walking: 1.0, three quarters");
        check(helper, Math.abs(HandTruck.rollPitch(HandTruck.ROLL_SPRINT) - 1.2F) < 1.0E-5F && Math.abs(HandTruck.rollVolume(HandTruck.ROLL_SPRINT) - 1.0F) < 1.0E-5F
                && HandTruck.rollPitch(1.0) <= 1.2F + 1.0E-5F && HandTruck.rollVolume(1.0) <= 1.0F + 1.0E-5F, "sprinting: 1.2, full, and no more beyond");
        float last = 0.0F;
        for (double speed = HandTruck.ROLL_STILL; speed < 0.4; speed += 0.01) {
            float pitch = HandTruck.rollPitch(speed);
            check(helper, pitch >= last - 1.0E-6F, "rising with its pace: " + speed + " -> " + pitch);
            last = pitch;
        }
        check(helper, dev.nooktech.registry.TecSounds.HAND_TRUCK_ROLL.get() != null, "its loop registered");
        helper.succeed();
    }

    /**
     * A loaded truck struck apart by a player: its load set down on its spot, full, heard, and its item given back. Struck once in
     * creative it comes apart too, its load set down all the same.
     */
    static void broken(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(3, 1, 3);
        barrel(helper, at, Direction.UP);
        BlockPos spot = new BlockPos(3, 1, 1);
        HandTruck truck = truck(helper, spot, Direction.SOUTH);
        check(helper, truck.load(level, helper.absolutePos(at), player), "loaded");
        var heard = TecGameTests.heard(helper);
        for (int i = 0; i < 10 && !truck.isRemoved(); i++) {
            truck.hurtServer(level, level.damageSources().playerAttack(player), 5.0F);
        }
        check(helper, truck.isRemoved(), "struck apart");
        // set down heard as by hand (the sound check of 2026-11-14: it came down silent)
        check(helper, heard.contains(dev.nookworks.block.BlockSounds.event(Blocks.BARREL.defaultBlockState().getSounds(level).placeSound())), "its barrel heard set down: " + heard);
        check(helper, helper.getBlockState(spot).is(Blocks.BARREL) && full(helper.getBlockEntity(spot, BarrelBlockEntity.class)), "its barrel set down on its spot, full");
        check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(spot)).inflate(2),
                e -> e.getItem().is(TecItems.HAND_TRUCK.get())).size() == 1, "its item given back");

        BlockPos second = new BlockPos(5, 1, 5);
        barrel(helper, new BlockPos(5, 1, 4), Direction.UP);
        HandTruck creative = truck(helper, second, Direction.NORTH);
        check(helper, creative.load(level, helper.absolutePos(new BlockPos(5, 1, 4)), player), "loaded");
        player.setGameMode(GameType.CREATIVE);
        creative.hurtServer(level, level.damageSources().playerAttack(player), 1.0F);
        check(helper, creative.isRemoved() && helper.getBlockState(second).is(Blocks.BARREL), "struck once in creative: gone, its barrel set down");
        helper.succeed();
    }

    /** Killed shut in where nothing may stand round it: its load is tied up with rope where it stood, never lost. */
    static void nowhere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 3, 3);
        barrel(helper, new BlockPos(3, 3, 2), Direction.UP);
        HandTruck truck = truck(helper, at, Direction.SOUTH);
        check(helper, truck.load(level, helper.absolutePos(new BlockPos(3, 3, 2)), null), "loaded");
        // every cell it might set its load on filled, but its own, which a block it stands in fills
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    helper.setBlock(at.offset(dx, dy, dz), Blocks.STONE);
                }
            }
        }
        truck.kill(level);
        check(helper, truck.isRemoved(), "killed");
        var loads = level.getEntitiesOfClass(TiedLoadEntity.class, new AABB(helper.absolutePos(at)).inflate(2));
        check(helper, loads.size() == 1 && loads.get(0).carried() != null && loads.get(0).carried().state().is(Blocks.BARREL),
                "its barrel tied up where it stood: " + loads.size());
        loads.forEach(load -> load.discard());
        helper.succeed();
    }

    /**
     * Used, it is taken hold of and rolls ahead of its pusher the way they face; another player's use
     * is refused; used again it is let go of, standing where it is.
     */
    static void holds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        ServerPlayer other = serverPlayer(helper);
        HandTruck truck = truck(helper, new BlockPos(3, 1, 3), Direction.SOUTH);
        player.snapTo(helper.absoluteVec(new Vec3(3.5, 1.0, 1.5)), 0.0F, 0.0F); // facing south, toward it
        check(helper, truck.interact(player, InteractionHand.MAIN_HAND, truck.position()) == InteractionResult.SUCCESS && truck.holder() == player,
                "used, it is taken hold of");
        check(helper, truck.interact(other, InteractionHand.MAIN_HAND, truck.position()) == InteractionResult.FAIL && truck.holder() == player,
                "another player's use is refused");
        helper.runAfterDelay(4, () -> {
            Vec3 wanted = truck.wanted(player);
            check(helper, Math.hypot(wanted.x - truck.getX(), wanted.z - truck.getZ()) < 0.05, "it rolled to where its pusher wants it: "
                    + truck.position() + " for " + wanted);
            check(helper, truck.facing() == Direction.SOUTH, "turned the way its pusher faces");
            check(helper, truck.interact(player, InteractionHand.MAIN_HAND, truck.position()) == InteractionResult.SUCCESS && !truck.held(),
                    "used again, it is let go of");
            Vec3 left = truck.position();
            helper.runAfterDelay(3, () -> {
                check(helper, truck.position().distanceTo(left) < 0.01, "and stands where it is");
                helper.succeed();
            });
        });
    }

    /** Its pusher sneaking lets go; so does their going too far ahead of it (stuck), and their leaving. */
    static void letGo(GameTestHelper helper) {
        ServerPlayer player = serverPlayer(helper);
        HandTruck truck = truck(helper, new BlockPos(3, 1, 3), Direction.SOUTH);
        player.snapTo(helper.absoluteVec(new Vec3(3.5, 1.0, 1.5)), 0.0F, 0.0F);
        truck.takeHold(player);
        player.setShiftKeyDown(true);
        helper.runAfterDelay(2, () -> {
            check(helper, !truck.held(), "sneaking, its pusher lets go");
            player.setShiftKeyDown(false);
            truck.takeHold(player);
            // walled in, its pusher walking on away from it
            for (int x = 0; x < 7; x++) {
                helper.setBlock(new BlockPos(x, 1, 5), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 2, 5), Blocks.STONE);
            }
            helper.runAfterDelay(4, () -> {
                player.snapTo(helper.absoluteVec(new Vec3(3.5, 1.0, 6.5)), 0.0F, 0.0F);
                helper.runAfterDelay(8, () -> {
                    check(helper, !truck.held(), "left behind more than two and a half blocks, it is let go of");
                    truck.takeHold(player);
                    check(helper, truck.held(), "taken hold of again");
                    helper.getLevel().getServer().getPlayerList().remove(player); // as when they leave
                    helper.runAfterDelay(2, () -> {
                        check(helper, !truck.held(), "its pusher gone, it is let go of");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Pushed, it goes up a slab - as high as its pusher walks up - but not up a whole block, where it stops against the
     * step (the user, 2026-11-12: a block's step, it rose into the air of a sudden). Its pusher cannot jump while pushing,
     * not even with Jump Boost on, and jumps again once they let go, or once the truck is gone.
     */
    static void steps(GameTestHelper helper) {
        ServerPlayer player = serverPlayer(helper);
        double ground = helper.absoluteVec(new Vec3(0, 1, 0)).y;
        // a run of bottom slabs before one truck, a wall of stone a block high before the other
        for (int z = 3; z <= 6; z++) {
            helper.setBlock(new BlockPos(1, 1, z), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        }
        for (int z = 4; z <= 6; z++) {
            helper.setBlock(new BlockPos(5, 1, z), Blocks.STONE);
        }
        HandTruck slab = truck(helper, new BlockPos(1, 1, 2), Direction.SOUTH);
        HandTruck block = truck(helper, new BlockPos(5, 1, 2), Direction.SOUTH);
        check(helper, player.getAttributeValue(Attributes.JUMP_STRENGTH) > 0.4, "not pushing, they jump as ever");
        player.snapTo(helper.absoluteVec(new Vec3(1.5, 1.0, 0.7)), 0.0F, 0.0F); // facing south, toward it
        slab.takeHold(player);
        check(helper, HandTruck.pushing(player) && player.getAttributeValue(Attributes.JUMP_STRENGTH) == 0, "pushing, their jump strength is nothing");
        player.setDeltaMovement(Vec3.ZERO);
        player.jumpFromGround();
        check(helper, player.getDeltaMovement().y <= 0, "pushing, they do not jump: " + player.getDeltaMovement());
        player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 200, 1));
        player.jumpFromGround();
        check(helper, player.getDeltaMovement().y <= 0, "nor with Jump Boost: " + player.getDeltaMovement());
        player.removeEffect(MobEffects.JUMP_BOOST);
        player.snapTo(helper.absoluteVec(new Vec3(1.5, 1.0, 3.0)), 0.0F, 0.0F);
        helper.runAfterDelay(15, () -> {
            check(helper, slab.held() && Math.abs(slab.getY() - (ground + 0.5)) < 0.01 && slab.getZ() > helper.absoluteVec(new Vec3(0, 0, 4.0)).z,
                    "it went up onto the slabs: " + slab.position());
            slab.letGo();
            check(helper, !HandTruck.pushing(player) && player.getAttributeValue(Attributes.JUMP_STRENGTH) > 0.4, "let go of, they jump again");
            player.snapTo(helper.absoluteVec(new Vec3(5.5, 1.0, 0.7)), 0.0F, 0.0F);
            block.takeHold(player);
            check(helper, HandTruck.pushing(player), "pushing the other");
            player.snapTo(helper.absoluteVec(new Vec3(5.5, 1.0, 3.0)), 0.0F, 0.0F);
            helper.runAfterDelay(15, () -> {
                check(helper, block.held() && Math.abs(block.getY() - ground) < 0.01 && block.getZ() < helper.absoluteVec(new Vec3(0, 0, 3.6)).z,
                        "a whole block's step, it stops against it: " + block.position());
                block.discard();
                check(helper, !HandTruck.pushing(player), "the truck gone, they jump again");
                helper.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- a vehicle's chest

    /** A chest boat named Ferry at {@code (x, 1, z)}, facing south, a stack of diamonds and some iron in its chest. */
    static ChestBoat chestBoat(GameTestHelper helper, double x, double z) {
        ChestBoat boat = helper.spawn(EntityTypes.OAK_CHEST_BOAT, new Vec3(x, 1, z));
        boat.setCustomName(Component.literal("Ferry"));
        boat.setItem(0, new ItemStack(Items.DIAMOND, 64));
        boat.setItem(26, new ItemStack(Items.IRON_INGOT, 32));
        return boat;
    }

    /** A truck facing east parked a block west and a block north of {@code vehicle}'s chest, or where its chest would ride: beside it. */
    static HandTruck truckBeside(GameTestHelper helper, Entity vehicle) {
        BlockPos chest = ChestVehicles.chestCell(vehicle);
        HandTruck truck = HandTruck.standing(helper.getLevel(), Vec3.atBottomCenterOf(chest.offset(-1, 0, -1)), Direction.EAST.toYRot());
        helper.getLevel().addFreshEntity(truck);
        return truck;
    }

    /** {@code player} sneaks and uses {@code vehicle} with an empty hand, as a click does (Nookworks' and the game's handlers after the truck's). */
    static InteractionResult sneakUse(ServerPlayer player, Entity vehicle) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        InteractionResult result = player.interactOn(vehicle, InteractionHand.MAIN_HAND, vehicle.position());
        player.setShiftKeyDown(false);
        return result;
    }

    /** The {@code type}s of entity standing in the arena. */
    static <T extends Entity> java.util.List<T> all(GameTestHelper helper, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(8, 6, 8), e -> !e.isRemoved());
    }

    /** The one {@code type} of entity in the arena, or null for none or more than one. */
    static <T extends Entity> T only(GameTestHelper helper, Class<T> type) {
        java.util.List<T> found = all(helper, type);
        return found.size() == 1 ? found.get(0) : null;
    }

    private static boolean holds(ContainerEntity box, int diamonds, int iron) {
        int d = 0;
        int i = 0;
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            ItemStack stack = box.getItem(slot);
            d += stack.is(Items.DIAMOND) ? stack.getCount() : 0;
            i += stack.is(Items.IRON_INGOT) ? stack.getCount() : 0;
        }
        return d == diamonds && i == iron;
    }

    /** A chest named Strongbox at {@code pos}, a stack of diamonds and some iron in it. */
    private static ChestBlockEntity strongbox(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
        ItemStack named = new ItemStack(Items.CHEST);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Strongbox"));
        chest.applyComponentsFromItemStack(named);
        chest.setItem(0, new ItemStack(Items.DIAMOND, 64));
        chest.setItem(26, new ItemStack(Items.IRON_INGOT, 32));
        return chest;
    }

    /**
     * One who may not build (adventure mode) takes nothing on and sets nothing down: a sneaking bare-handed click on a
     * barrel beside a truck, or on a chest boat beside one, chooses nothing for it - the click is the game's - and a
     * choice made in survival, then used in adventure mode, takes nothing (the CLI team's review of 2026-12-19, as
     * Nookworks' rope asks mayBuild).
     */
    static void adventure(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        player.setGameMode(GameType.ADVENTURE);
        BlockPos at = new BlockPos(3, 1, 3);
        barrel(helper, at, Direction.UP);
        HandTruck truck = truck(helper, new BlockPos(3, 1, 2), Direction.SOUTH);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        BlockPos clicked = helper.absolutePos(at);
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(clicked), Direction.NORTH, clicked, false));
        player.setShiftKeyDown(false);
        player.closeContainer();
        check(helper, truck.chooserId() < 0, "in adventure mode a click beside the truck chooses nothing");
        ChestBoat boat = chestBoat(helper, 4.5, 5.7);
        HandTruck other = truckBeside(helper, boat);
        sneakUse(player, boat);
        player.closeContainer();
        check(helper, other.chosenVehicleId() < 0 && truck.chosenVehicleId() < 0 && !boat.isRemoved(), "nor a click on a chest boat beside one");
        player.setGameMode(GameType.SURVIVAL);
        check(helper, truck.choose(player, clicked), "chosen in survival");
        player.setGameMode(GameType.ADVENTURE);
        check(helper, !truck.useChoice(player), "and used in adventure mode, nothing is done");
        check(helper, helper.getBlockState(at).is(Blocks.BARREL) && truck.carried() == null, "the barrel stands, the truck empty");
        helper.succeed();
    }

    /**
     * A chest boat beside an empty truck, sneak-used with an empty hand: its chest is chosen on the truck - framed round
     * the chest, not opened; the truck used: the chest on it, one plain chest with all it held, and the boat a plain oak
     * boat still named Ferry where it was. Set down, the chest stands full.
     */
    static void boatOut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        ChestBoat boat = chestBoat(helper, 4.5, 3.7);
        Vec3 where = boat.position();
        HandTruck truck = truckBeside(helper, boat);
        check(helper, HandTrucks.besideVehicle(level, boat, false) == truck, "the truck beside the boat's chest is picked");
        check(helper, sneakUse(player, boat) == InteractionResult.SUCCESS, "the click is taken");
        check(helper, player.containerMenu == player.inventoryMenu, "the boat's chest is not opened");
        check(helper, truck.chooserId() == player.getId() && truck.chosenVehicleId() == boat.getId(), "its chest chosen on the truck, framed");
        check(helper, truck.interact(player, InteractionHand.MAIN_HAND, truck.position()) == InteractionResult.SUCCESS, "the truck used");
        check(helper, truck.carried() != null && truck.carried().state().is(Blocks.CHEST)
                && truck.carried().state().getValue(ChestBlock.TYPE) == ChestType.SINGLE && truck.carried().parts().size() == 1,
                "the truck carries one plain chest");
        check(helper, boat.isRemoved() && all(helper, AbstractChestBoat.class).isEmpty(), "no chest boat is left");
        AbstractBoat plain = only(helper, AbstractBoat.class);
        check(helper, plain != null && plain.getType() == EntityTypes.OAK_BOAT, "one plain oak boat: " + all(helper, AbstractBoat.class));
        check(helper, plain.position().distanceTo(where) < 0.01 && "Ferry".equals(plain.getCustomName().getString()), "where it was, still named Ferry");
        check(helper, truck.chooserId() < 0 && truck.chosenVehicleId() < 0 && !truck.held(), "the choice used up, the truck not taken hold of");
        check(helper, lyingAround(helper) == 0, "nothing spilt or dropped");
        BlockPos spot = new BlockPos(1, 1, 1);
        check(helper, truck.unload(level, helper.absolutePos(spot), player), "set down");
        check(helper, helper.getBlockState(spot).is(Blocks.CHEST), "a chest stands there");
        ChestBlockEntity chest = helper.getBlockEntity(spot, ChestBlockEntity.class);
        check(helper, countIn(chest, Items.DIAMOND) == 64 && countIn(chest, Items.IRON_INGOT) == 32, "holding what the boat's did");
        helper.succeed();
    }

    /**
     * A loaded truck beside a plain boat, sneak-used: the boat chosen, the truck used: the boat a chest boat holding what
     * the chest held, the truck empty. Taken out again the same way and set down, the chest has its name and all it held.
     */
    static void boatIn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(1, 1, 6);
        strongbox(helper, at);
        AbstractBoat boat = helper.spawn(EntityTypes.OAK_BOAT, new Vec3(4.5, 1, 3.7));
        HandTruck truck = truckBeside(helper, boat);
        check(helper, truck.load(level, helper.absolutePos(at), player), "the chest loaded from where it stood");
        check(helper, HandTrucks.besideVehicle(level, boat, true) == truck, "the loaded truck beside the boat is picked");
        check(helper, sneakUse(player, boat) == InteractionResult.SUCCESS, "the click is taken");
        check(helper, truck.chooserId() == player.getId() && truck.chosenVehicleId() == boat.getId(), "the boat chosen on the truck");
        check(helper, truck.interact(player, InteractionHand.MAIN_HAND, truck.position()) == InteractionResult.SUCCESS, "the truck used");
        check(helper, truck.carried() == null && !truck.loaded(), "the truck empty");
        AbstractChestBoat chestBoat = only(helper, AbstractChestBoat.class);
        check(helper, boat.isRemoved() && chestBoat != null && chestBoat.getType() == EntityTypes.OAK_CHEST_BOAT
                && all(helper, AbstractBoat.class).size() == 1, "one oak chest boat now: " + all(helper, AbstractBoat.class));
        check(helper, holds(chestBoat, 64, 32), "holding what the chest held");
        check(helper, !ChestVehicles.isTied(chestBoat), "not tied");
        check(helper, lyingAround(helper) == 0, "nothing spilt or dropped");
        // and out again: the truck takes the same chest back, and set down it is the Strongbox it was
        check(helper, sneakUse(player, chestBoat) == InteractionResult.SUCCESS && truck.chosenVehicleId() == chestBoat.getId(), "chosen again");
        check(helper, truck.useChoice(player) && truck.loaded(), "taken back on");
        check(helper, all(helper, AbstractChestBoat.class).isEmpty() && all(helper, AbstractBoat.class).size() == 1, "the boat plain again");
        BlockPos spot = new BlockPos(1, 1, 1);
        check(helper, truck.unload(level, helper.absolutePos(spot), player), "set down");
        ChestBlockEntity chest = helper.getBlockEntity(spot, ChestBlockEntity.class);
        check(helper, chest.getCustomName() != null && "Strongbox".equals(chest.getCustomName().getString()), "its name came back with it: " + chest.getCustomName());
        check(helper, countIn(chest, Items.DIAMOND) == 64 && countIn(chest, Items.IRON_INGOT) == 32, "and all it held");
        helper.succeed();
    }

    /** The same with a chest minecart standing on rails: its chest on the truck, a plain minecart left; and back in. */
    static void cart(GameTestHelper helper) {
        ServerPlayer player = serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos rail = new BlockPos(4, 1, 3);
        helper.setBlock(rail, Blocks.RAIL);
        MinecartChest chestCart = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(rail));
        chestCart.setItem(0, new ItemStack(Items.DIAMOND, 64));
        chestCart.setItem(26, new ItemStack(Items.IRON_INGOT, 32));
        HandTruck truck = truckBeside(helper, chestCart);
        check(helper, sneakUse(player, chestCart) == InteractionResult.SUCCESS, "the click is taken");
        check(helper, player.containerMenu == player.inventoryMenu, "the cart's chest is not opened");
        check(helper, truck.chosenVehicleId() == chestCart.getId() && truck.useChoice(player), "chosen, and taken on");
        check(helper, truck.carried() != null && truck.carried().state().is(Blocks.CHEST), "the truck carries the chest");
        Minecart cart = only(helper, Minecart.class);
        check(helper, chestCart.isRemoved() && cart != null && all(helper, MinecartChest.class).isEmpty(), "one plain minecart left");
        check(helper, sneakUse(player, cart) == InteractionResult.SUCCESS && truck.chosenVehicleId() == cart.getId(), "the plain cart chosen");
        check(helper, truck.useChoice(player) && !truck.loaded(), "and the chest put back");
        MinecartChest again = only(helper, MinecartChest.class);
        check(helper, again != null && all(helper, Minecart.class).isEmpty() && holds(again, 64, 32), "one chest minecart again, holding it all");
        check(helper, lyingAround(helper) == 0, "nothing spilt or dropped");
        helper.succeed();
    }

    /**
     * What stays the game's, or Nookworks': a tied chest is not chosen - the sneaking click unties it (Nookworks'); with an
     * animal on a lead, the click ties it to the boat (the game's), truck or none; a loaded truck does not choose a chest
     * boat, nor does a truck too far off - the click opens the boat's chest as ever. And a cart someone rides beside a
     * loaded truck: the click is the truck's, but the cart is not chosen (Nookworks says why), the load kept.
     */
    static void vehicleRefused(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        ChestBoat tied = chestBoat(helper, 4.5, 2.7);
        ChestVehicles.tie(level, tied, player);
        HandTruck truck = truckBeside(helper, tied);
        check(helper, ChestVehicles.isTied(tied), "tied");
        sneakUse(player, tied);
        check(helper, truck.chooserId() < 0 && !truck.loaded(), "a tied chest is not chosen");
        check(helper, !ChestVehicles.isTied(tied), "the click untied it, as Nookworks has it");
        check(helper, player.containerMenu == player.inventoryMenu, "and opened nothing");
        // an animal on a lead: tied to the boat, as the game does, though an empty truck is beside
        var sheep = helper.spawn(EntityTypes.SHEEP, new Vec3(2.5, 1, 5.5));
        sheep.setLeashedTo(player, true);
        sneakUse(player, tied);
        check(helper, sheep.getLeashHolder() == tied && truck.chooserId() < 0, "the sheep's lead tied to the boat, nothing chosen: " + sheep.getLeashHolder());
        sheep.discard();
        // a boat with no truck beside it: the game's click
        ChestBoat far = chestBoat(helper, 6.5, 6.7);
        check(helper, HandTrucks.besideVehicle(level, far, false) == null, "no truck beside the far boat");
        sneakUse(player, far);
        check(helper, player.containerMenu != player.inventoryMenu && truck.chooserId() < 0, "its chest opens, as ever");
        player.closeContainer();
        // a loaded truck beside a chest boat: the game's click too
        BlockPos at = new BlockPos(1, 1, 6);
        helper.setBlock(at, Blocks.CHEST);
        check(helper, truck.load(level, helper.absolutePos(at), player), "loaded");
        sneakUse(player, tied);
        check(helper, player.containerMenu != player.inventoryMenu && truck.chooserId() < 0, "a loaded truck takes no chest: the boat's opens");
        player.closeContainer();
        // a ridden cart beside the loaded truck
        tied.discard();
        BlockPos rail = new BlockPos(4, 1, 2);
        helper.setBlock(rail, Blocks.RAIL);
        Minecart cart = helper.spawn(EntityTypes.MINECART, Vec3.atBottomCenterOf(rail));
        var pig = helper.spawn(EntityTypes.PIG, Vec3.atBottomCenterOf(rail));
        check(helper, pig.startRiding(cart, true, false) && cart.getPassengers().contains(pig), "a pig rides the cart");
        check(helper, HandTrucks.besideVehicle(level, cart, true) == truck, "the loaded truck is beside the cart");
        check(helper, sneakUse(player, cart) == InteractionResult.SUCCESS, "the click is the truck's");
        check(helper, truck.chooserId() < 0 && truck.loaded(), "the ridden cart is not chosen, the load kept");
        check(helper, !cart.isRemoved() && all(helper, MinecartChest.class).isEmpty(), "the cart as it was");
        helper.succeed();
    }

    /**
     * Two loaded trucks beside a plain boat, the nearer carrying a barrel: the one with the chest is picked. A boat chosen
     * that is then gone, or drifts off out of reach of the truck, leaves no choice and no frame on it a tick later.
     */
    static void vehicleChoice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 stand = helper.absoluteVec(new Vec3(2.5, 1, 5.5)); // within reach of every choice, as a chooser stands (8 blocks)
        player.snapTo(stand.x, stand.y, stand.z, 0.0F, 0.0F);
        AbstractBoat plain = helper.spawn(EntityTypes.OAK_BOAT, new Vec3(4.5, 1, 3.7));
        BlockPos chestCell = ChestVehicles.chestCell(plain);
        HandTruck barrelTruck = HandTruck.standing(level, Vec3.atBottomCenterOf(chestCell.west()), Direction.EAST.toYRot());
        level.addFreshEntity(barrelTruck);
        HandTruck chestTruck = HandTruck.standing(level, Vec3.atBottomCenterOf(chestCell.offset(-1, 0, -1)), Direction.EAST.toYRot());
        level.addFreshEntity(chestTruck);
        barrel(helper, new BlockPos(1, 1, 6), Direction.UP);
        helper.setBlock(new BlockPos(1, 1, 7), Blocks.CHEST);
        check(helper, barrelTruck.load(level, helper.absolutePos(new BlockPos(1, 1, 6)), player)
                && chestTruck.load(level, helper.absolutePos(new BlockPos(1, 1, 7)), player), "both loaded");
        check(helper, HandTrucks.besideVehicle(level, plain, true) == chestTruck, "the truck with the chest is picked, though the barrel's is nearer");
        check(helper, sneakUse(player, plain) == InteractionResult.SUCCESS && chestTruck.chosenVehicleId() == plain.getId()
                && barrelTruck.chooserId() < 0, "and the boat chosen on it");
        // gone: the choice drops
        plain.discard();
        ChestBoat drifting = chestBoat(helper, 6.5, 6.7);
        HandTruck empty = truckBeside(helper, drifting);
        check(helper, sneakUse(player, drifting) == InteractionResult.SUCCESS && empty.chosenVehicleId() == drifting.getId(), "a chest boat chosen");
        helper.runAfterDelay(2, () -> {
            check(helper, chestTruck.chooserId() < 0 && chestTruck.chosenVehicleId() < 0 && chestTruck.chosen() == null,
                    "the boat gone, its choice is dropped");
            check(helper, empty.chosenVehicleId() == drifting.getId(), "the other still stands");
            drifting.setPos(drifting.getX(), drifting.getY(), drifting.getZ() - 4.0); // its chest three blocks off the truck
            helper.runAfterDelay(2, () -> {
                check(helper, empty.chooserId() < 0 && empty.chosenVehicleId() < 0, "drifted off, its choice is dropped");
                check(helper, chestTruck.loaded() && barrelTruck.loaded() && holds(drifting, 64, 32), "nothing taken or lost");
                helper.succeed();
            });
        });
    }
}

package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.serverPlayer;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.cart.HandTruck;
import dev.nooktech.cart.HandTrucks;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecItems;
import dev.nookworks.rope.TiedLoadEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Hand Truck (dev.nooktech.cart): choosing only with a truck parked beside, a refused block saying why with no frame,
 * a full barrel loaded whole leaving air and set down whole with its facing (turned with the truck), its load through a
 * save, its load set down when it is broken or killed - never lost - and its pusher taking hold and letting go: used, by
 * sneaking, left behind, or gone.
 */
final class HandTruckTests {
    private HandTruckTests() {}

    static void register() {
        test("hand_truck_chooses_a_block_only_with_a_truck_beside", HandTruckTests::chooses);
        test("hand_truck_rolls_heard_by_its_pace", HandTruckTests::rollHeard);
        test("hand_truck_refuses_a_block_that_may_not_go_and_says_why", HandTruckTests::refuses);
        test("hand_truck_loads_a_full_barrel_and_leaves_air", HandTruckTests::loads);
        test("hand_truck_sets_its_load_down_with_its_contents_and_facing", HandTruckTests::unloads);
        test("hand_truck_turns_its_load_with_it", HandTruckTests::turns);
        test("hand_truck_keeps_its_load_through_a_save", HandTruckTests::saved);
        test("hand_truck_broken_sets_its_load_down_and_gives_itself_back", HandTruckTests::broken);
        test("hand_truck_killed_with_nowhere_to_set_its_load_ties_it_up", HandTruckTests::nowhere);
        test("hand_truck_is_taken_hold_of_and_let_go", 100, HandTruckTests::holds);
        test("hand_truck_is_let_go_when_left_behind_or_its_pusher_goes", 100, HandTruckTests::letGo);
        test("hand_truck_climbs_a_slab_not_a_block_and_its_pusher_cannot_jump", 100, HandTruckTests::steps);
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
}

package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.wire.WireCutting;
import dev.nooktech.zipline.ZiplineAnchorBlock;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import dev.nooktech.zipline.ZiplineCableItem;
import dev.nooktech.zipline.ZiplineEvents;
import dev.nooktech.zipline.ZiplineSpans;
import dev.nooktech.zipline.ZiplineTrolley;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.IntTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The zipline: a cable caught over the head and not off to the side, nor through a barrier or an anchor's post; a ride
 * run by the server (ZiplineTrolley) down a sloping cable to the far anchor, the rider let off standing beside it and no
 * fall counted on the way; letting go (sneaking), the cable cut, leaving the game, a block in the way of the rider or of
 * the handle over them; and the ride's pace by the slope. The Zipline Cable's rules, a started cable let go, shears
 * cutting one, one left dangling untied, each given back once; an anchor standing in water, and giving itself back only
 * to a pickaxe whichever block of it is struck.
 */
final class ZiplineTests {
    /** A sloping cable across the arena: from an anchor on a three-block pillar at one corner down to one on the floor. */
    private static final BlockPos HIGH = new BlockPos(1, 4, 1);
    private static final BlockPos LOW = new BlockPos(5, 1, 5);

    static void register() {
        test("zipline_cable_is_caught_over_the_head_only", 100, ZiplineTests::caught);
        test("zipline_catch_is_no_way_through_a_barrier", 40, ZiplineTests::barrier);
        test("zipline_catch_is_no_way_past_an_anchor_post", 40, ZiplineTests::post);
        test("zipline_rider_rides_down_and_is_let_off_by_the_far_anchor", 200, ZiplineTests::rides);
        test("zipline_handle_by_the_lower_anchor_says_it_is_the_lower_end", 40, ZiplineTests::lowerEnd);
        test("zipline_rider_lets_go_by_sneaking", 100, ZiplineTests::letsGo);
        test("zipline_rider_falls_when_the_cable_is_cut", 100, ZiplineTests::cut);
        test("zipline_rider_leaving_the_game_is_let_off_standing", 100, ZiplineTests::leaves);
        test("zipline_trolley_with_no_rider_goes", 40, ZiplineTests::empty);
        test("zipline_rider_stopped_by_a_block_is_let_off_on_the_ground_there", 120, ZiplineTests::stoppedLow);
        test("zipline_rider_stopped_by_a_block_high_up_hangs_on_until_letting_go", 120, ZiplineTests::stoppedHigh);
        test("zipline_rider_stopped_by_a_block_on_the_cable_over_their_head", 120, ZiplineTests::stoppedAtTheHandle);
        test("zipline_pace_follows_the_slope", 20, ZiplineTests::pace);
        test("zipline_cable_ties_by_its_rules", 60, ZiplineTests::tying);
        test("zipline_cable_started_is_let_go_away_from_its_anchor", 40, ZiplineTests::lapse);
        test("zipline_shears_cut_the_cable_looked_at", 60, ZiplineTests::shears);
        test("zipline_cable_struck_comes_down_with_no_shears_its_rope_back", 60, ZiplineTests::struck);
        test("zipline_cable_left_dangling_is_untied", 160, ZiplineTests::dangling);
        test("zipline_cable_is_given_back_once", 40, ZiplineTests::givenBackOnce);
        test("zipline_anchor_stands_in_water", 60, ZiplineTests::water);
        test("zipline_anchor_comes_back_only_to_a_pickaxe", 60, ZiplineTests::drops);
    }

    static void anchor(GameTestHelper helper, BlockPos foot) {
        BlockState state = TecBlocks.ZIPLINE_ANCHOR.get().defaultBlockState();
        for (int part = 0; part < ZiplineAnchorBlock.HEIGHT; part++) {
            helper.setBlock(foot.above(part), state.setValue(ZiplineAnchorBlock.PART, part));
        }
    }

    static ZiplineAnchorBlockEntity anchorAt(GameTestHelper helper, BlockPos foot) {
        return helper.getBlockEntity(foot, ZiplineAnchorBlockEntity.class);
    }

    /** Where the cable from {@code a} to {@code b} is {@code t} of the way along, in the level. */
    static Vec3 cable(GameTestHelper helper, BlockPos a, BlockPos b, double t) {
        return ZiplineAnchorBlockEntity.at(ZiplineAnchorBlockEntity.tie(helper.absolutePos(a)), ZiplineAnchorBlockEntity.tie(helper.absolutePos(b)), t);
    }

    /** A level cable caught by a player under its middle; refused to one four blocks off to its side, and at its end. */
    static void caught(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 0);
        BlockPos b = new BlockPos(1, 1, 6);
        anchor(helper, a);
        anchor(helper, b);
        ZiplineAnchorBlockEntity from = anchorAt(helper, a);
        check(helper, from.connect(anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.TIED, "two anchors in reach should take a cable");
        check(helper, from.connect(anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.ALREADY, "but not the same cable twice");
        Vec3 middle = cable(helper, a, b, 0.5);
        Vec3 floor = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        // under its middle, looking straight up at it, facing along it towards b
        Player under = helper.makeMockPlayer(GameType.SURVIVAL);
        under.snapTo(middle.x, floor.y, middle.z, helper.getTestRotation().rotate(Direction.SOUTH).toYRot(), -90);
        ZiplineSpans.Reach reach = ZiplineSpans.reach(helper.getLevel(), under, ZiplineSpans.NEAR_SERVER);
        check(helper, reach != null && reach.ride() != null, "the handle should catch the cable over the player's head: " + reach);
        check(helper, Math.abs(reach.ride().t() - 0.5) < 0.05, "right over them, the middle: " + reach.ride().t());
        check(helper, reach.ride().to().equals(helper.absolutePos(b)), "a level cable is ridden the way the rider faces");
        // four blocks off to the side, looking at it
        Player aside = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 off = helper.absoluteVec(new Vec3(5.5, 1, 3.5));
        aside.snapTo(off.x, off.y, off.z, 0, 0);
        aside.lookAt(EntityAnchorArgument.Anchor.EYES, middle);
        ZiplineSpans.Reach far = ZiplineSpans.reach(helper.getLevel(), aside, ZiplineSpans.NEAR_SERVER);
        check(helper, far != null && far.ride() == null && "under".equals(far.refusal()),
                "a cable four blocks off to the side is not caught (the player told to stand under it): " + far);
        // at the cable's far end, facing on past it
        Player end = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 last = cable(helper, a, b, 0.96);
        end.snapTo(last.x, floor.y, last.z, helper.getTestRotation().rotate(Direction.SOUTH).toYRot(), -90);
        ZiplineSpans.Reach atEnd = ZiplineSpans.reach(helper.getLevel(), end, ZiplineSpans.NEAR_SERVER);
        check(helper, atEnd != null && "at_end".equals(atEnd.refusal()), "no ride on from the end it runs to: " + atEnd);
        helper.getLevel().destroyBlock(helper.absolutePos(b.above(2)), true);
        helper.succeedWhen(() -> {
            check(helper, from.cables().isEmpty(), "the cable should come down with the far anchor");
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4),
                    e -> e.getItem().is(TecItems.ZIPLINE_CABLE.get())).size() == 1, "and drop as a Zipline Cable");
        });
    }

    /**
     * A catch is no way through a barrier: a player pressed against the outside of a wall of glass panes, of iron bars, a
     * fence, a cobblestone wall or a closed iron door is not pulled through it to a cable strung a block and a bit inside
     * (a jump and a grab would not get them there) - told there is no room - and catches the same cable from the same
     * place with the barrier gone.
     */
    static void barrier(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = new BlockPos(4, 1, 0);
        BlockPos b = new BlockPos(4, 1, 6);
        anchor(helper, a);
        anchor(helper, b);
        check(helper, anchorAt(helper, a).connect(anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors should take a cable");
        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST);
        Map<String, List<BlockState>> barriers = new LinkedHashMap<>();
        barriers.put("glass panes", List.of(Blocks.GLASS_PANE.defaultBlockState(), Blocks.GLASS_PANE.defaultBlockState()));
        barriers.put("iron bars", List.of(Blocks.IRON_BARS.defaultBlockState(), Blocks.IRON_BARS.defaultBlockState()));
        barriers.put("fence", List.of(Blocks.OAK_FENCE.defaultBlockState()));
        barriers.put("cobblestone wall", List.of(Blocks.COBBLESTONE_WALL.defaultBlockState()));
        barriers.put("iron door", List.of(door, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)));
        float south = helper.getTestRotation().rotate(Direction.SOUTH).toYRot();
        Vec3 floor = helper.absoluteVec(new Vec3(0, 1, 3.5));
        barriers.forEach((name, stack) -> {
            // a run of it beside the cable (the door one alone, its halves as they are)
            boolean door1 = name.equals("iron door");
            for (int z = door1 ? 3 : 1; z <= (door1 ? 3 : 5); z++) {
                for (int y = 0; y < stack.size(); y++) {
                    if (door1) {
                        helper.setBlock(new BlockPos(3, 1 + y, z), stack.get(y));
                    } else {
                        TecGameTests.place(helper, new BlockPos(3, 1 + y, z), stack.get(y));
                    }
                }
            }
            // pressed against its outer face
            BlockPos cell = helper.absolutePos(new BlockPos(3, 1, 3));
            double face = cell.getX() + level.getBlockState(cell).getCollisionShape(level, cell).min(Direction.Axis.X);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.snapTo(face - player.getBbWidth() / 2 - 0.001, floor.y, floor.z, south, -90);
            ZiplineSpans.Reach through = ZiplineSpans.reach(level, player, ZiplineSpans.NEAR_SERVER);
            check(helper, through != null && through.ride() == null && "no_room".equals(through.refusal()),
                    "a player outside the " + name + " should not be pulled through to the cable inside: " + through);
            for (int z = 1; z <= 5; z++) {
                for (int y = 0; y < 2; y++) {
                    helper.setBlock(new BlockPos(3, 1 + y, z), Blocks.AIR); // the door's lower half first: its upper goes with it
                }
            }
            ZiplineSpans.Reach open = ZiplineSpans.reach(level, player, ZiplineSpans.NEAR_SERVER);
            check(helper, open != null && open.ride() != null, "with the " + name + " gone, the cable is caught from there: " + open);
        });
        helper.succeed();
    }

    /**
     * Nor past an anchor's post: with one standing in a gap of a wall, its cable strung inside, a player pressed against
     * the post outside is not pulled through it (a ride starts a block along the cable, beyond the post); one standing
     * back in the gap, behind the anchor, is told they are at the cable's end - the nearest a ride starts is not over
     * their head.
     */
    static void post(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = new BlockPos(3, 1, 3);
        BlockPos b = new BlockPos(6, 1, 3);
        for (int z = 0; z <= 6; z++) {
            if (z != 3) {
                helper.setBlock(new BlockPos(3, 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(3, 2, z), Blocks.STONE);
            }
        }
        anchor(helper, a);
        anchor(helper, b);
        check(helper, anchorAt(helper, a).connect(anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors should take a cable");
        float east = helper.getTestRotation().rotate(Direction.EAST).toYRot();
        // on the anchor's foot plate, against its post
        Player behind = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(3 + 6 / 16.0 - 0.301, 1 + 2 / 16.0, 3.5));
        behind.snapTo(at.x, at.y, at.z, east, -90);
        ZiplineSpans.Reach through = ZiplineSpans.reach(level, behind, ZiplineSpans.NEAR_SERVER);
        check(helper, through != null && through.ride() == null && "no_room".equals(through.refusal()),
                "a player behind the post should not be pulled through it to the cable: " + through);
        // a step back, in the gap behind the anchor
        Player back = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 there = helper.absoluteVec(new Vec3(3 - 0.301, 1, 3.5));
        back.snapTo(there.x, there.y, there.z, east, -90);
        ZiplineSpans.Reach end = ZiplineSpans.reach(level, back, ZiplineSpans.NEAR_SERVER);
        check(helper, end != null && end.ride() == null && "at_end".equals(end.refusal()),
                "where a ride starts, a block past the anchor, is not over the head of a player behind it: " + end);
        helper.succeed();
    }

    /** The sloping cable, strung; a rider hooked on a quarter of the way down it, as the handle hooks one on. */
    static ServerPlayer hookedOn(GameTestHelper helper) {
        helper.setBlock(HIGH.below(), Blocks.STONE);
        helper.setBlock(HIGH.below(2), Blocks.STONE);
        helper.setBlock(HIGH.below(3), Blocks.STONE);
        anchor(helper, HIGH);
        anchor(helper, LOW);
        check(helper, anchorAt(helper, HIGH).connect(anchorAt(helper, LOW)) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors should take a cable");
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Vec3 point = cable(helper, HIGH, LOW, 0.3);
        // under the cable, a little lower than the handle hangs (as a jump would bring them), looking up at it
        player.snapTo(point.x, point.y - ZiplineTrolley.HANG - 0.5, point.z, 0, -90);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TecItems.ZIPLINE_HANDLE.get()));
        player.getItemInHand(InteractionHand.MAIN_HAND).use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        check(helper, player.getVehicle() instanceof ZiplineTrolley, "the handle should hook the player on, riding a trolley");
        ZiplineTrolley trolley = (ZiplineTrolley) player.getVehicle();
        check(helper, trolley.from().equals(helper.absolutePos(HIGH)) && trolley.to().equals(helper.absolutePos(LOW)), "downhill");
        check(helper, Math.abs(player.getY() - (trolley.getY() - ZiplineTrolley.HANG)) < 1.0E-6,
                "the rider hangs the handle's length under the cable: " + (trolley.getY() - player.getY()));
        check(helper, player.getMainHandItem().is(TecItems.ZIPLINE_HANDLE.get()), "the handle stays in hand");
        return player;
    }

    /**
     * By a sloping cable's lower anchor a handle hooks nobody on, and says why (the user, 2026-12-22: a catch there was a
     * ride of a moment, the rider set down again with nothing said): with a block and a quarter of the ride left it is
     * the lower end; further up, with most of it left, a ride as ever. What is left is reckoned along the rope.
     */
    static void lowerEnd(GameTestHelper helper) {
        helper.setBlock(HIGH.below(), Blocks.STONE);
        helper.setBlock(HIGH.below(2), Blocks.STONE);
        helper.setBlock(HIGH.below(3), Blocks.STONE);
        anchor(helper, HIGH);
        anchor(helper, LOW);
        check(helper, anchorAt(helper, HIGH).connect(anchorAt(helper, LOW)) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors should take a cable");
        Player low = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 point = cable(helper, HIGH, LOW, 0.6);
        low.snapTo(point.x, point.y - ZiplineTrolley.HANG - 0.5, point.z, 0, -90);
        ZiplineSpans.Reach reach = ZiplineSpans.reach(helper.getLevel(), low, ZiplineSpans.NEAR_SERVER);
        check(helper, reach != null && reach.ride() == null && "lower_end".equals(reach.refusal()), "by its lower anchor it is the lower end: " + reach);
        Player high = helper.makeMockPlayer(GameType.SURVIVAL);
        point = cable(helper, HIGH, LOW, 0.3);
        high.snapTo(point.x, point.y - ZiplineTrolley.HANG - 0.5, point.z, 0, -90);
        reach = ZiplineSpans.reach(helper.getLevel(), high, ZiplineSpans.NEAR_SERVER);
        check(helper, reach != null && reach.ride() != null && reach.ride().to().equals(helper.absolutePos(LOW)), "further up it is a ride down: " + reach);
        // what is left is reckoned along the rope (the review of 2026-12-22): here 1.80 across the ground, under half this
        // short rope's ride (1.83), and on its slope 2.04 along it, over the two blocks
        Player between = helper.makeMockPlayer(GameType.SURVIVAL);
        point = cable(helper, HIGH, LOW, 0.505);
        between.snapTo(point.x, point.y - ZiplineTrolley.HANG - 0.5, point.z, 0, -90);
        reach = ZiplineSpans.reach(helper.getLevel(), between, ZiplineSpans.NEAR_SERVER);
        check(helper, reach != null && reach.ride() != null, "with over two blocks of rope left, under two across the ground, a ride yet: " + reach);
        helper.succeed();
    }

    static void rides(GameTestHelper helper) {
        ServerPlayer player = hookedOn(helper);
        ZiplineTrolley trolley = (ZiplineTrolley) player.getVehicle();
        double[] last = {trolley.along()};
        boolean[] fell = {false};
        helper.onEachTick(() -> {
            if (player.getVehicle() == trolley) {
                check(helper, trolley.along() >= last[0], "the trolley runs one way, down: " + trolley.along() + " after " + last[0]);
                last[0] = trolley.along();
                fell[0] |= player.fallDistance > 0;
                check(helper, trolley.speed() <= ZiplineTrolley.TOP_SPEED + 1.0E-9, "never faster than its top speed");
            }
        });
        helper.succeedWhen(() -> {
            check(helper, !player.isPassenger(), "the ride should end at the far anchor");
            check(helper, trolley.isRemoved(), "and the trolley go");
            check(helper, !fell[0], "no fall counted on the way down");
            Vec3 low = Vec3.atBottomCenterOf(helper.absolutePos(LOW));
            check(helper, Math.hypot(player.getX() - low.x, player.getZ() - low.z) < 1.8,
                    "the rider let off beside the far anchor: " + player.position() + " by " + low);
            check(helper, Math.abs(player.getY() - low.y) < 0.01, "standing on the ground there: " + player.getY());
            check(helper, TecGameTests.earned(helper, player, TecTriggers.ZIPLINE_RIDDEN), "ridden to its end: Hold On Tight is earned");
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    /** Sneaking lets go where the rider is; the trolley goes with nobody on it. Nothing else is used meanwhile. */
    static void letsGo(GameTestHelper helper) {
        ServerPlayer player = hookedOn(helper);
        ZiplineTrolley trolley = (ZiplineTrolley) player.getVehicle();
        List<SoundEvent> heard = heard(helper);
        PlayerInteractEvent.RightClickItem use = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND));
        check(helper, use.isCanceled(), "a rider's hands are on the grip: nothing else is used");
        helper.runAfterDelay(3, () -> player.setShiftKeyDown(true));
        double[] hung = {Double.NaN};
        helper.onEachTick(() -> {
            if (player.isPassenger()) {
                hung[0] = player.getY();
            }
        });
        helper.succeedWhen(() -> {
            check(helper, !player.isPassenger(), "sneaking lets go");
            check(helper, Math.abs(player.getY() - hung[0]) < 0.9, "where the rider hung, to fall from there: " + player.getY() + " from " + hung[0]);
            check(helper, player.getY() > helper.absoluteVec(Vec3.ZERO).y + 1.5, "in the air, over the floor");
            check(helper, trolley.isRemoved(), "the trolley goes, nobody on it");
            check(helper, heard.contains(TecSounds.ZIPLINE_UNHOOK.get()), "its hook is heard slipping off the cable: " + heard);
            check(helper, !TecGameTests.earned(helper, player, TecTriggers.ZIPLINE_RIDDEN), "letting go on the way is no ride to the end");
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    /**
     * The sounds played round the test's arena from now until it ends, in order (another test's, further off, left out).
     */
    private static List<SoundEvent> heard(GameTestHelper helper) {
        List<SoundEvent> heard = new ArrayList<>();
        AABB around = helper.getBounds().inflate(4);
        Consumer<PlayLevelSoundEvent.AtPosition> listen = event -> {
            if (event.getLevel() == helper.getLevel() && event.getSound() != null && around.contains(event.getPosition())) {
                heard.add(event.getSound().value());
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listen);
        TecGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(listen));
        return heard;
    }

    static void cut(GameTestHelper helper) {
        ServerPlayer player = hookedOn(helper);
        ZiplineTrolley trolley = (ZiplineTrolley) player.getVehicle();
        helper.runAfterDelay(3, () -> helper.getLevel().destroyBlock(helper.absolutePos(LOW.above(2)), true));
        helper.succeedWhen(() -> {
            check(helper, !player.isPassenger() && trolley.isRemoved(), "a cut cable lets its rider fall, its trolley gone");
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    /**
     * Leaving the game mid-ride: let off before being saved, standing - here beside the far anchor, the near one standing on
     * a pillar with nothing round it - and not on a cable. With nowhere to stand, the fall is forgiven once.
     */
    static void leaves(GameTestHelper helper) {
        ServerPlayer player = hookedOn(helper);
        ZiplineTrolley trolley = (ZiplineTrolley) player.getVehicle();
        helper.getLevel().getServer().getPlayerList().remove(player);
        check(helper, !player.isPassenger(), "a rider leaving the game is let off");
        Vec3 low = Vec3.atBottomCenterOf(helper.absolutePos(LOW));
        check(helper, Math.abs(player.getY() - low.y) < 0.01 && Math.hypot(player.getX() - low.x, player.getZ() - low.z) < 1.8,
                "standing by an anchor: " + player.position());
        check(helper, !ZiplineTrolley.guarded(player), "no fall to forgive when they stand");
        // the guard, once set, takes one fall's damage away and is gone
        Player other = helper.makeMockPlayer(GameType.SURVIVAL);
        ZiplineTrolley.guard(other);
        check(helper, CommonHooks.onLivingFall(other, 20, 1.0F).getDamageMultiplier() == 0.0F, "a guarded fall does no damage");
        check(helper, !ZiplineTrolley.guarded(other) && CommonHooks.onLivingFall(other, 20, 1.0F).getDamageMultiplier() == 1.0F, "once");
        other.getPersistentData().putBoolean(ZiplineTrolley.FALL_GUARD, true);
        check(helper, ZiplineTrolley.guardLeft(other) == ZiplineTrolley.FALL_GUARD_TICKS, "a guard saved by 0.1, a flag, is a whole one");
        guardLasts(helper);
        helper.succeedWhen(() -> check(helper, trolley.isRemoved(), "its trolley gone"));
    }

    /**
     * The guard is for that one fall and does not linger to forgive a later one, ticked here as the game ticks a player:
     * while they hang where they were set down (their game still loading the world round them) its time waits; once they
     * fall it lasts its ten seconds and is gone; and a landing that did not hurt takes it at once. One saved by 0.1, a flag
     * on a player saved still on the ground they hooked on from, is not taken for a landing on their first tick back: it
     * is made a whole one, its time waiting for the fall.
     */
    private static void guardLasts(GameTestHelper helper) {
        ServerPlayer back = TecGameTests.serverPlayer(helper);
        try {
            ZiplineTrolley.guard(back);
            back.setOnGround(false);
            back.resetFallDistance();
            for (int tick = 0; tick < 2 * ZiplineTrolley.FALL_GUARD_TICKS; tick++) {
                ZiplineEvents.guardTick(back);
            }
            check(helper, ZiplineTrolley.guardLeft(back) == ZiplineTrolley.FALL_GUARD_TICKS,
                    "hanging where they were set down, its time waits: " + ZiplineTrolley.guardLeft(back));
            back.fallDistance = 3.0;
            for (int tick = 1; tick < ZiplineTrolley.FALL_GUARD_TICKS; tick++) {
                ZiplineEvents.guardTick(back);
            }
            check(helper, ZiplineTrolley.guardLeft(back) == 1, "falling, it lasts its time: " + ZiplineTrolley.guardLeft(back));
            ZiplineEvents.guardTick(back);
            check(helper, !ZiplineTrolley.guarded(back) && CommonHooks.onLivingFall(back, 20, 1.0F).getDamageMultiplier() == 1.0F,
                    "and when its time is up it is gone: a fall after that hurts");
            ZiplineTrolley.guard(back);
            back.setOnGround(true);
            ZiplineEvents.guardTick(back);
            check(helper, !ZiplineTrolley.guarded(back), "a landing that did not hurt takes it at once");
            back.getPersistentData().putBoolean(ZiplineTrolley.FALL_GUARD, true);
            back.setOnGround(true);
            ZiplineEvents.guardTick(back);
            check(helper, ZiplineTrolley.guardLeft(back) == ZiplineTrolley.FALL_GUARD_TICKS && !back.onGround()
                    && back.getPersistentData().get(ZiplineTrolley.FALL_GUARD) instanceof IntTag,
                    "a guard saved by 0.1 is made a whole one on the first tick back, not taken for a landing: " + ZiplineTrolley.guardLeft(back));
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(back);
        }
    }

    /**
     * A block in the rider's way stops the ride: on a level cable over flat ground the rider is let off standing on the
     * ground there, short of the block, and the trolley goes.
     */
    static void stoppedLow(GameTestHelper helper) {
        BlockPos a = new BlockPos(3, 1, 0);
        BlockPos b = new BlockPos(3, 1, 6);
        anchor(helper, a);
        anchor(helper, b);
        check(helper, anchorAt(helper, a).connect(anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors should take a cable");
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Vec3 point = cable(helper, a, b, 0.25);
        player.snapTo(point.x, point.y - ZiplineTrolley.HANG - 0.5, point.z, helper.getTestRotation().rotate(Direction.SOUTH).toYRot(), -90);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TecItems.ZIPLINE_HANDLE.get()));
        player.getItemInHand(InteractionHand.MAIN_HAND).use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        check(helper, player.getVehicle() instanceof ZiplineTrolley, "the handle should hook the player on the level cable");
        ZiplineTrolley trolley = (ZiplineTrolley) player.getVehicle();
        BlockPos wall = wallAt(helper, a, b, 0.65);
        double floor = helper.absoluteVec(Vec3.ZERO).y + 1;
        helper.succeedWhen(() -> {
            check(helper, !player.isPassenger() && trolley.isRemoved(), "the block should stop the ride, the rider let off");
            check(helper, player.getZ() + player.getBbWidth() / 2 <= wall.getZ() + 1.0E-6, "short of the block: " + player.getZ());
            check(helper, Math.abs(player.getY() - floor) < 0.01, "standing on the ground there: " + player.getY());
        });
    }

    /**
     * A block in the rider's way high over the ground stops the ride where it is: the rider hangs on there, held (no
     * ground under them to be let off on), until they let go by sneaking.
     */
    static void stoppedHigh(GameTestHelper helper) {
        ServerPlayer player = hookedOn(helper);
        var server = helper.getLevel().getServer();
        TecGameTests.afterTest(helper, () -> {
            if (server.getPlayerList().getPlayer(player.getUUID()) == player) {
                server.getPlayerList().remove(player);
            }
        });
        ZiplineTrolley trolley = (ZiplineTrolley) player.getVehicle();
        List<SoundEvent> heard = heard(helper);
        // its corner is met by the rider's shoulders a little over half way down, the cable some five blocks up there
        wallAt(helper, HIGH, LOW, 0.75);
        double floor = helper.absoluteVec(Vec3.ZERO).y + 1;
        double[] held = new double[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, trolley.along() > 0.4 && trolley.speed() == 0 && player.getVehicle() == trolley,
                        "the block should stop the trolley, its rider hanging on: " + trolley.along() + " at " + trolley.speed()))
                .thenExecute(() -> held[0] = trolley.along())
                .thenExecuteAfter(10, () -> {
                    check(helper, player.getVehicle() == trolley && trolley.along() == held[0], "held where it stopped: " + trolley.along());
                    check(helper, player.getY() > floor + 1.0, "high over the ground, with nowhere to be let off: " + player.getY());
                    check(helper, heard.stream().filter(sound -> sound == TecSounds.ZIPLINE_BLOCKED.get()).count() == 1,
                            "brought up short, the handle knocks once: " + heard);
                    player.setShiftKeyDown(true);
                })
                .thenWaitUntil(() -> check(helper, !player.isPassenger() && trolley.isRemoved(), "letting go, the rider drops and the trolley goes"))
                .thenSucceed();
    }

    /**
     * A block set on the cable once it is strung, the cable running into its lower half and the rider's body passing
     * clear under it, stops the ride as one at the rider's body does: the handle's pulley and strap over their head are
     * not run through it. High over the ground there, the rider hangs on.
     */
    static void stoppedAtTheHandle(GameTestHelper helper) {
        BlockPos high = new BlockPos(3, 3, 0);
        BlockPos low = new BlockPos(3, 1, 6);
        helper.setBlock(high.below(), Blocks.STONE);
        helper.setBlock(high.below(2), Blocks.STONE);
        anchor(helper, high);
        anchor(helper, low);
        check(helper, anchorAt(helper, high).connect(anchorAt(helper, low)) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors should take a cable");
        BlockPos block = new BlockPos(3, 5, 2);
        // where the cable comes into the block's cell, a block and a half along it
        double into = cable(helper, high, low, 1.5 / 6).y - helper.absolutePos(block).getY();
        check(helper, into > 0.1 && into < 0.6, "the cable runs into the block's lower half: " + into);
        helper.setBlock(block, Blocks.STONE);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Vec3 point = cable(helper, high, low, 0.2);
        player.snapTo(point.x, point.y - ZiplineTrolley.HANG - 0.5, point.z, helper.getTestRotation().rotate(Direction.SOUTH).toYRot(), -90);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TecItems.ZIPLINE_HANDLE.get()));
        player.getItemInHand(InteractionHand.MAIN_HAND).use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        check(helper, player.getVehicle() instanceof ZiplineTrolley, "the handle should hook the player on, short of the block");
        ZiplineTrolley trolley = (ZiplineTrolley) player.getVehicle();
        double start = trolley.along();
        double face = helper.absolutePos(block).getZ();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, trolley.along() > start && trolley.speed() == 0 && player.getVehicle() == trolley,
                        "the block on the cable should stop the trolley, its rider hanging on: " + trolley.along() + " at " + trolley.speed()))
                .thenExecute(() -> check(helper, trolley.getZ() < face, "the handle stopped short of the block: " + trolley.getZ() + " to " + face))
                .thenSucceed();
    }

    /** A block set across the cable from {@code a} to {@code b}, {@code t} of the way along, at a rider's chest. */
    private static BlockPos wallAt(GameTestHelper helper, BlockPos a, BlockPos b, double t) {
        Vec3 ahead = cable(helper, a, b, t);
        BlockPos wall = BlockPos.containing(ahead.x, ahead.y - ZiplineTrolley.HANG + 1.0, ahead.z);
        helper.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        return wall;
    }

    static void empty(GameTestHelper helper) {
        ZiplineTrolley trolley = new ZiplineTrolley(TecEntities.ZIPLINE_TROLLEY.get(), helper.getLevel());
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 4, 3.5));
        trolley.snapTo(at.x, at.y, at.z, 0, 0);
        check(helper, helper.getLevel().addFreshEntity(trolley), "a trolley can be put in the world");
        helper.succeedWhen(() -> check(helper, trolley.isRemoved(), "with nobody on it, it goes"));
    }

    /** Hand over hand on the level, gravity down a slope, the air holding it back, and the brake at the end. */
    static void pace(GameTestHelper helper) {
        check(helper, ZiplineTrolley.nextSpeed(0, 0) == ZiplineTrolley.HAND_OVER_HAND, "on a level cable, hand over hand");
        check(helper, ZiplineTrolley.nextSpeed(0.4, 0) < 0.4, "slowing on the level from a run down");
        check(helper, ZiplineTrolley.nextSpeed(0.4, -0.2) < ZiplineTrolley.nextSpeed(0.4, 0), "faster still slowing up a rise");
        check(helper, ZiplineTrolley.nextSpeed(0.1, 0.3) > 0.1, "gathering speed down a slope");
        check(helper, ZiplineTrolley.nextSpeed(ZiplineTrolley.TOP_SPEED, 1) == ZiplineTrolley.TOP_SPEED, "never past its top speed");
        double steep = 0;
        for (int i = 0; i < 400; i++) {
            steep = ZiplineTrolley.nextSpeed(steep, 0.1);
        }
        check(helper, steep > 0.2 && steep < 0.5, "the air holds it to a steady pace on a 1-in-10 slope: " + steep);
        check(helper, ZiplineTrolley.brakeCap(0) < 0.22 && ZiplineTrolley.brakeCap(3) >= ZiplineTrolley.TOP_SPEED - 1.0E-9,
                "braking from its top speed over the last three blocks to walking pace");
        Vec3 a = new Vec3(0, 10, 0);
        Vec3 b = new Vec3(0, 10, 32);
        check(helper, ZiplineAnchorBlockEntity.slopeAt(a, b, 0.25) > 0 && ZiplineAnchorBlockEntity.slopeAt(a, b, 0.75) < 0,
                "a level cable sags: down to its middle, up after");
        helper.succeed();
    }

    /**
     * The Zipline Cable: started at an anchor, refused through a block in its way and from an anchor already full, tied off
     * (a coil spent), refused between two anchors already joined; a start too far away, or in another dimension, read
     * without loading its chunk, and one whose anchor is gone started anew.
     */
    static void tying(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        anchor(helper, new BlockPos(0, 1, 0));
        anchor(helper, new BlockPos(6, 1, 6));
        BlockPos a = helper.absolutePos(new BlockPos(0, 1, 0));
        BlockPos b = helper.absolutePos(new BlockPos(6, 1, 6));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        ItemStack cable = new ItemStack(TecItems.ZIPLINE_CABLE.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, cable);

        check(helper, ZiplineCableItem.use(level, player, cable, a).equals("message.nooktech.zipline.started"), "started at the first anchor");
        check(helper, a.equals(pos(cable.get(TecComponents.WIRE_START.get()))), "the coil names its start");
        // the cable hangs at the anchors' eyes, a little under 4 blocks up, down to the middle
        helper.setBlock(new BlockPos(3, 3, 3), Blocks.STONE);
        check(helper, ZiplineCableItem.use(level, player, cable, b).equals("message.nooktech.zipline.blocked"), "a block in the way refuses it");
        helper.setBlock(new BlockPos(3, 3, 3), Blocks.AIR);
        ZiplineAnchorBlockEntity first = (ZiplineAnchorBlockEntity) level.getBlockEntity(a);
        for (int i = 0; i < ZiplineAnchorBlockEntity.MOST_CABLES; i++) {
            first.cables().add(a.offset(1, 0, i));
        }
        check(helper, ZiplineCableItem.use(level, player, cable, b).equals("message.nooktech.zipline.start_full"), "the anchor it started from is full");
        first.cables().clear();
        check(helper, ZiplineCableItem.use(level, player, cable, b).equals("message.nooktech.zipline.tied"), "tied off");
        check(helper, cable.getCount() == 2 && cable.get(TecComponents.WIRE_START.get()) == null, "a coil spent, the start let go");
        check(helper, first.cables().equals(List.of(b)) && ((ZiplineAnchorBlockEntity) level.getBlockEntity(b)).cables().equals(List.of(a)),
                "the cable is tied at both anchors");

        ZiplineCableItem.use(level, player, cable, a);
        check(helper, ZiplineCableItem.use(level, player, cable, b).equals("message.nooktech.zipline.already"), "two anchors already joined say so");

        BlockPos far = a.offset(2_000, 0, 0);
        cable.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), far));
        check(helper, level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "the far start's chunk is not loaded");
        check(helper, ZiplineCableItem.use(level, player, cable, b).equals("message.nooktech.zipline.too_far"), "a start far off is too far");
        check(helper, level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "and its chunk was not loaded to say so");

        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        BlockPos there = new BlockPos(48_000, 64, 48_000);
        cable.set(TecComponents.WIRE_START.get(), GlobalPos.of(Level.NETHER, there));
        check(helper, ZiplineCableItem.use(level, player, cable, b).equals("message.nooktech.zipline.started")
                && b.equals(pos(cable.get(TecComponents.WIRE_START.get()))), "a start in another dimension is none here: started anew");
        check(helper, nether == null || nether.getChunkSource().getChunkNow(there.getX() >> 4, there.getZ() >> 4) == null,
                "and the Nether was not loaded (or made) to look");
        cable.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), helper.absolutePos(new BlockPos(3, 1, 0))));
        check(helper, ZiplineCableItem.use(level, player, cable, a).equals("message.nooktech.zipline.started")
                && a.equals(pos(cable.get(TecComponents.WIRE_START.get()))), "a start whose anchor is gone: started anew here");
        check(helper, ZiplineCableItem.use(level, player, cable, a).equals("message.nooktech.zipline.dropped"), "used on its start again, let go");
        helper.succeed();
    }

    private static BlockPos pos(GlobalPos start) {
        return start == null ? null : start.pos();
    }

    /** A started cable is let go when its coil is put out of hand, or its player walks off past its reach. */
    static void lapse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        anchor(helper, new BlockPos(1, 1, 1));
        BlockPos a = helper.absolutePos(new BlockPos(1, 1, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        ItemStack cable = new ItemStack(TecItems.ZIPLINE_CABLE.get(), 2);
        cable.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), a));
        cable.inventoryTick(level, player, EquipmentSlot.MAINHAND);
        check(helper, cable.has(TecComponents.WIRE_START.get()), "held near its anchor, the cable stays started");
        cable.inventoryTick(level, player, null);
        check(helper, !cable.has(TecComponents.WIRE_START.get()), "put out of hand, it is let go");
        cable.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), a));
        player.snapTo(Vec3.atCenterOf(a).add(ZiplineAnchorBlockEntity.REACH + 10, 0, 0));
        cable.inventoryTick(level, player, EquipmentSlot.OFFHAND);
        check(helper, !cable.has(TecComponents.WIRE_START.get()), "walked off past its reach, it is let go");
        helper.succeed();
    }

    /** Shears cut the cable a player looks at: both anchors let it go, its coil is given back, the shears worn. */
    static void shears(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(5, 1, 1);
        anchor(helper, a);
        anchor(helper, b);
        check(helper, anchorAt(helper, a).connect(anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors take a cable");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack shears = new ItemStack(Items.SHEARS);
        player.setItemInHand(InteractionHand.MAIN_HAND, shears);
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        player.lookAt(EntityAnchorArgument.Anchor.EYES, cable(helper, a, b, 0.5));
        check(helper, ZiplineSpans.pickToCut(helper.getLevel(), player) != null, "the player looks at the cable");
        InteractionResult result = WireCutting.onWire(helper.getLevel(), player, shears, InteractionHand.MAIN_HAND);
        check(helper, result == InteractionResult.SUCCESS, "shears cut it: " + result);
        check(helper, anchorAt(helper, a).cables().isEmpty() && anchorAt(helper, b).cables().isEmpty(), "both anchors let it go");
        check(helper, player.getInventory().countItem(TecItems.ZIPLINE_CABLE.get()) == 1, "its coil is given back");
        check(helper, shears.getDamageValue() == 1, "the shears are worn a point");
        check(helper, helper.getBlockState(a).is(TecBlocks.ZIPLINE_ANCHOR.get()) && helper.getBlockState(b.above(2)).is(TecBlocks.ZIPLINE_ANCHOR.get()),
                "the anchors stand");
        check(helper, WireCutting.onWire(helper.getLevel(), player, shears, InteractionHand.MAIN_HAND) == null, "nothing more to cut there");
        helper.succeed();
    }

    /** A cable struck with an empty hand comes down as shears cut it: both anchors let it go, its Wire Rope back. */
    static void struck(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(5, 1, 1);
        anchor(helper, a);
        anchor(helper, b);
        check(helper, anchorAt(helper, a).connect(anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors take a cable");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        player.lookAt(EntityAnchorArgument.Anchor.EYES, cable(helper, a, b, 0.5));
        check(helper, WireCutting.striking(helper.getLevel(), player), "a strike there is the cable's");
        List<SoundEvent> heard = TecGameTests.heard(helper);
        WireCutting.strike(helper.getLevel(), player);
        check(helper, anchorAt(helper, a).cables().isEmpty() && anchorAt(helper, b).cables().isEmpty(), "both anchors let it go");
        // a steel rope untied as Nookworks' Thin Chain, not a power wire's snip (the self-review of 2026-11-15)
        check(helper, heard.contains(dev.nookworks.registry.ModSounds.THIN_CHAIN_UNTIE.get())
                && !heard.contains(dev.nooktech.registry.TecSounds.WIRE_SNIP.get()), "heard untied as a rope: " + heard);
        check(helper, player.getInventory().countItem(TecItems.ZIPLINE_CABLE.get()) == 1, "its Wire Rope is given back");
        check(helper, !WireCutting.striking(helper.getLevel(), player), "nothing more to strike there");
        helper.succeed();
    }

    /**
     * An anchor taken away by a command (no side effects, so it let go of nothing): the anchor at the cable's other end
     * unties it, giving nothing back for it.
     */
    static void dangling(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(5, 1, 5);
        anchor(helper, a);
        anchor(helper, b);
        check(helper, anchorAt(helper, a).connect(anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors take a cable");
        // its foot, which keeps its cables, taken away as /setblock does; the post above it falls with it
        helper.getLevel().setBlock(helper.absolutePos(b), Blocks.AIR.defaultBlockState(),
                Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
        helper.succeedWhen(() -> {
            check(helper, anchorAt(helper, a).cables().isEmpty(), "the cable to an anchor gone should be untied");
            check(helper, helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, a, 8).isEmpty(), "with nothing given back for it");
        });
    }

    /**
     * A Zipline Cable is given back once, however its ends come down: a half left listed at one anchor only - its other
     * end already let go and given back, this one out of the loaded world then - gives nothing when shears cut it, nor when
     * that anchor is broken; nor does a cable to a far end out of the loaded world where no anchor lists it back, read
     * there (its chunk loaded to ask) rather than paid for unseen.
     */
    static void givenBackOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(5, 1, 1);
        anchor(helper, a);
        anchor(helper, b);
        ZiplineAnchorBlockEntity first = anchorAt(helper, a);
        ZiplineAnchorBlockEntity second = anchorAt(helper, b);
        check(helper, first.connect(second) == ZiplineAnchorBlockEntity.Tie.TIED, "the anchors take a cable");
        // left only at the anchor a pick names it from (the lower of the two positions): the other end let it go
        boolean fromA = helper.absolutePos(a).asLong() < helper.absolutePos(b).asLong();
        ZiplineAnchorBlockEntity drawn = fromA ? first : second;
        (fromA ? second : first).cables().remove(drawn.getBlockPos());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack shears = new ItemStack(Items.SHEARS);
        player.setItemInHand(InteractionHand.MAIN_HAND, shears);
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        player.lookAt(EntityAnchorArgument.Anchor.EYES, cable(helper, a, b, 0.5));
        check(helper, ZiplineSpans.pickToCut(level, player) != null, "the player looks at the half left");
        InteractionResult result = WireCutting.onWire(level, player, shears, InteractionHand.MAIN_HAND);
        check(helper, result == InteractionResult.SUCCESS, "shears cut it: " + result);
        check(helper, first.cables().isEmpty() && second.cables().isEmpty(), "it comes down");
        check(helper, player.getInventory().countItem(TecItems.ZIPLINE_CABLE.get()) == 0,
                "and gives nothing back: it was given back at its other end");
        // tied again, left at one end only, and that anchor broken
        check(helper, first.connect(second) == ZiplineAnchorBlockEntity.Tie.TIED, "tied again");
        second.cables().remove(first.getBlockPos());
        level.destroyBlock(helper.absolutePos(a.above()), true);
        check(helper, cablesDropped(helper) == 0, "an anchor broken with a half left at it gives no cable back");
        // a cable to a far end within reach but out of the loaded world, where nothing lists it back
        BlockPos at = helper.absolutePos(b);
        BlockPos far = null;
        for (int dx = -60; dx <= 60 && far == null; dx += 12) {
            for (int dz = -60; dz <= 60 && far == null; dz += 12) {
                BlockPos there = at.offset(dx, 0, dz);
                if (there.closerThan(at, ZiplineAnchorBlockEntity.REACH) && level.getChunkSource().getChunkNow(there.getX() >> 4, there.getZ() >> 4) == null) {
                    far = there;
                }
            }
        }
        if (far != null) { // (with every chunk round it loaded for other tests, there is no such far end to try)
            second.cables().add(far);
            level.destroyBlock(at.above(), true);
            check(helper, cablesDropped(helper) == 0, "a cable to a far end out of the loaded world, listing nothing back, gives nothing: " + far);
        }
        helper.succeed();
    }

    private static int cablesDropped(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), item -> item.getItem().is(TecItems.ZIPLINE_CABLE.get()))
                .stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    /**
     * Set down in water, an anchor stands in it, every block of it, and broken leaves the water where it stood - broken by
     * no player, its foot giving the anchor back all the same.
     */
    static void water(GameTestHelper helper) {
        BlockPos foot = new BlockPos(3, 1, 3);
        for (int part = 0; part < ZiplineAnchorBlock.HEIGHT; part++) {
            helper.setBlock(foot.above(part), Blocks.WATER);
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack item = new ItemStack(TecItems.ZIPLINE_ANCHOR.get());
        BlockPos at = helper.absolutePos(foot);
        BlockState placed = TecBlocks.ZIPLINE_ANCHOR.get().getStateForPlacement(new BlockPlaceContext(helper.getLevel(), player,
                InteractionHand.MAIN_HAND, item, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
        check(helper, placed != null && placed.getValue(ZiplineAnchorBlock.WATERLOGGED), "set down in water, its foot is in water");
        helper.setBlock(foot, placed);
        placed.getBlock().setPlacedBy(helper.getLevel(), at, placed, player, item);
        for (int part = 0; part < ZiplineAnchorBlock.HEIGHT; part++) {
            BlockState state = helper.getBlockState(foot.above(part));
            check(helper, state.is(TecBlocks.ZIPLINE_ANCHOR.get()) && state.getValue(ZiplineAnchorBlock.PART) == part
                    && state.getValue(ZiplineAnchorBlock.WATERLOGGED), "every block of it stands in the water: " + state);
            check(helper, helper.getLevel().getFluidState(at.above(part)).is(Fluids.WATER), "the water stays round it");
        }
        helper.getLevel().destroyBlock(at.above(), false);
        // broken by no player, its foot comes down a tick later and gives the anchor back: turned straight into its water
        // it gave nothing (r21 review, T03-2)
        helper.succeedWhen(() -> {
            for (int part = 0; part < ZiplineAnchorBlock.HEIGHT; part++) {
                check(helper, helper.getBlockState(foot.above(part)).is(Blocks.WATER), "broken, it leaves the water where it stood");
            }
            check(helper, !helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(),
                    dropped -> dropped.getItem().is(TecItems.ZIPLINE_ANCHOR.get())).isEmpty(), "and its foot gives the anchor back");
        });
    }

    /**
     * Struck at its middle by a bare hand, the whole anchor comes down and gives nothing back, as struck at its foot; by a
     * pickaxe, it gives itself back once - whichever block of it is struck.
     */
    static void drops(GameTestHelper helper) {
        BlockPos bare = new BlockPos(1, 1, 1);
        BlockPos picked = new BlockPos(5, 1, 5);
        anchor(helper, bare);
        anchor(helper, picked);
        ServerPlayer hand = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        hand.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        hand.gameMode.destroyBlock(helper.absolutePos(bare.above()));
        ServerPlayer miner = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        miner.gameMode.destroyBlock(helper.absolutePos(picked.above()));
        helper.succeedWhen(() -> {
            for (BlockPos foot : List.of(bare, picked)) {
                for (int part = 0; part < ZiplineAnchorBlock.HEIGHT; part++) {
                    check(helper, helper.getBlockState(foot.above(part)).isAir(), "the whole anchor comes down: " + foot.above(part));
                }
            }
            check(helper, anchorsAround(helper, bare) == 0, "a bare hand gets no anchor back, struck at its middle as at its foot");
            check(helper, anchorsAround(helper, picked) == 1, "a pickaxe gets it back, once");
        });
    }

    private static int anchorsAround(GameTestHelper helper, BlockPos foot) {
        return helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, foot.above(), 2.5).stream()
                .filter(item -> item.getItem().is(TecItems.ZIPLINE_ANCHOR.get())).mapToInt(item -> item.getItem().getCount()).sum();
    }

    private ZiplineTests() {}
}

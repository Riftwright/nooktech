package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;

import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorTrestleBlock;
import dev.nooktech.deco.CatwalkBlock;
import dev.nooktech.deco.HBeamBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.wire.UtilityPoleBlock;
import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nooktech.wire.WireSpans;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The block fixes of the r25 check of 2026-11-28 (how the add-on's blocks sit beside vanilla's, as Nookworks' r25 review
 * asked of its own): pick-block on the cauldrons, tall partial blocks no way through for mobs, the Utility Pole burning
 * as a wooden fence, the trestle, H-beams and catwalk set in water, and the brick furnaces' note-block instrument. The
 * break particles of the Auto Brewer, Dye Works and Electric Sifter are the client's (no test here).
 */
final class BlockFixTests {
    private BlockFixTests() {}

    static void register() {
        test("blockfix_the_five_cauldrons_pick_the_cauldron", BlockFixTests::pickBlock);
        test("blockfix_belts_tunnels_beams_and_the_coke_pusher_are_no_way_through", BlockFixTests::noWayThrough);
        test("blockfix_a_mob_goes_round_a_tunnel_and_over_a_belt", 60, BlockFixTests::wayRound);
        test("blockfix_a_utility_pole_burns_as_a_wooden_fence", BlockFixTests::poleBurns);
        test("blockfix_a_pole_burnt_away_lets_its_wires_go_and_gives_nothing", 40, BlockFixTests::poleBurntAway);
        test("blockfix_trestles_beams_and_catwalks_stand_wet_in_water_and_drain", 100, BlockFixTests::wet);
        test("blockfix_the_wrench_keeps_a_wet_beam_catwalk_and_trestle_wet", BlockFixTests::wetUnderTheWrench);
        test("blockfix_a_block_set_down_in_flowing_water_stands_dry", BlockFixTests::flowingWater);
        test("blockfix_trestles_beams_and_catwalks_of_an_old_world_load_dry", BlockFixTests::oldWorldDry);
        test("blockfix_the_brick_furnaces_and_their_outlets_play_the_bass_drum", BlockFixTests::instruments);
        test("blockfix_the_wrench_s_recover_mode_takes_up_a_catwalk_and_sets_nothing", BlockFixTests::recoverCatwalk);
        test("blockfix_the_wrench_s_recover_mode_takes_up_every_block_with_an_item", BlockFixTests::recoverEverything);
        test("blockfix_the_wrench_s_recover_mode_takes_up_a_tall_thing_whole_from_any_block_of_it", BlockFixTests::recoverTall);
    }

    // ---- pick-block ----

    /** A middle-click on each of the add-on's filled cauldrons, in every state, picks the Cauldron, as on vanilla's. */
    static void pickBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        check(helper, Blocks.WATER_CAULDRON.defaultBlockState().getCloneItemStack(level, at, false).is(Items.CAULDRON),
                "vanilla's water cauldron picks the Cauldron");
        for (Block cauldron : List.of(TecBlocks.BRINE_CAULDRON.get(), TecBlocks.LIQUID_CAULDRON.get(), TecBlocks.COAL_TAR_CAULDRON.get(),
                TecBlocks.CREOSOTE_OIL_CAULDRON.get(), TecBlocks.BENZENE_CAULDRON.get())) {
            for (BlockState state : cauldron.getStateDefinition().getPossibleStates()) {
                ItemStack picked = state.getCloneItemStack(level, at, false);
                check(helper, picked.is(Items.CAULDRON) && picked.getCount() == 1, state + " should pick the Cauldron: " + picked);
            }
        }
        helper.succeed();
    }

    // ---- mobs' way through ----

    /**
     * Every state of the belts and the four tunnels (10 pixels, over a mob's step; the tunnels' roofs 22), both H-beams, the
     * Steel Brace and the Coke Pusher is no way through for a mob on land.
     */
    static void noWayThrough(GameTestHelper helper) {
        int checked = 0;
        for (Block block : List.of(TecBlocks.CONVEYOR_BELT.get(), TecBlocks.SORTING_TUNNEL.get(), TecBlocks.PRECISION_SORTING_TUNNEL.get(),
                TecBlocks.SPLITTER_TUNNEL.get(), TecBlocks.PRECISION_SPLITTER_TUNNEL.get(), TecBlocks.H_BEAM.get(), TecBlocks.PRIMED_H_BEAM.get(),
                TecBlocks.STEEL_BRACE.get(), TecBlocks.COKE_PUSHER.get())) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                check(helper, !state.isPathfindable(PathComputationType.LAND), state + " should be no way through");
                checked++;
            }
        }
        check(helper, checked > 1000, "only " + checked + " states checked");
        helper.succeed();
    }

    /** The row the tunnels, then the belts, stand in (z), from the arena's west side up to the gap at its east (x). */
    private static final int ROW = 3;
    private static final int GAP = 6;

    /**
     * A husk planning its way across a row of Sorting Tunnels plans it round them, through the gap at the row's end - not
     * through a tunnel, as it planned before (it took one for open floor, and walked into its belt); the same row of flat
     * belts it plans straight over, on their top, as over slabs.
     */
    static void wayRound(GameTestHelper helper) {
        BlockPos from = new BlockPos(1, 1, 1);
        BlockPos to = new BlockPos(1, 1, 5);
        for (int x = 0; x < GAP; x++) {
            helper.setBlock(new BlockPos(x, 1, ROW), TecBlocks.SORTING_TUNNEL.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, from);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, husk.onGround(), "the husk stands on the floor"))
                .thenExecute(() -> {
                    Path round = husk.getNavigation().createPath(helper.absolutePos(to), 0);
                    check(helper, round != null && round.canReach(), "a way past the tunnels is found: " + round);
                    for (int i = 0; i < round.getNodeCount(); i++) {
                        BlockPos node = helper.relativePos(round.getNodePos(i));
                        check(helper, !inRow(node), "the way goes round the tunnels, not through or over one: " + node);
                    }
                    for (int x = 0; x < GAP; x++) {
                        helper.setBlock(new BlockPos(x, 1, ROW), TecBlocks.CONVEYOR_BELT.get().defaultBlockState()
                                .setValue(ConveyorBeltBlock.FACING, Direction.EAST));
                    }
                    Path over = husk.getNavigation().createPath(helper.absolutePos(to), 0);
                    check(helper, over != null && over.canReach(), "a way over the belts is found: " + over);
                    boolean onTop = false;
                    for (int i = 0; i < over.getNodeCount(); i++) {
                        BlockPos node = helper.relativePos(over.getNodePos(i));
                        if (inRow(node)) {
                            check(helper, node.getY() == 2, "the way goes over a belt, on its top, not into it: " + node);
                            onTop = true;
                        }
                    }
                    check(helper, onTop, "the way goes straight over the belts, not round them");
                })
                .thenSucceed();
    }

    /** Whether {@code node} is in a block of the row's tunnels or belts, or over one. */
    private static boolean inRow(BlockPos node) {
        return node.getZ() == ROW && node.getX() >= 0 && node.getX() < GAP;
    }

    // ---- the Utility Pole in a fire ----

    /** Every block of a pole burns as an oak fence does, from every side; standing in water it does not, as no wet fence does. */
    static void poleBurns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        check(helper, fence.getIgniteOdds(level, at, Direction.UP) == 5 && fence.getBurnOdds(level, at, Direction.UP) == 20,
                "vanilla's oak fence: 5 to catch, 20 to burn");
        for (int part = 0; part < UtilityPoleBlock.HEIGHT; part++) {
            BlockState pole = TecBlocks.UTILITY_POLE.get().defaultBlockState().setValue(UtilityPoleBlock.PART, part)
                    .setValue(UtilityPoleBlock.BASE, part == 0).setValue(UtilityPoleBlock.TOP, part == UtilityPoleBlock.HEIGHT - 1);
            for (Direction face : Direction.values()) {
                int catches = pole.getIgniteOdds(level, at, face);
                int burns = pole.getBurnOdds(level, at, face);
                check(helper, catches == fence.getIgniteOdds(level, at, face) && burns == fence.getBurnOdds(level, at, face)
                        && pole.isFlammable(level, at, face), "part " + part + " burns as a fence from " + face + ": " + catches + "/" + burns);
            }
            BlockState wet = pole.setValue(UtilityPoleBlock.WATERLOGGED, true);
            check(helper, wet.getIgniteOdds(level, at, Direction.UP) == 0 && !wet.isFlammable(level, at, Direction.UP),
                    "part " + part + " in water does not burn");
        }
        check(helper, !fence.setValue(BlockStateProperties.WATERLOGGED, true).isFlammable(level, at, Direction.UP), "as a wet fence does not");
        helper.succeed();
    }

    /**
     * A pole fire takes - turned to fire as a fire spreads into it, or taken away as one burnt out (FireBlock's two ways)
     * - lets its wires go at both ends as a pole broken does, their Wire Coils falling where it stood, and gives nothing
     * of itself, as nothing a fire takes does. A pole three high burnt at its foot comes down whole, the wire at its top let
     * go with it.
     */
    static void poleBurntAway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos hub = new BlockPos(3, 2, 3);
        BlockPos caught = new BlockPos(0, 2, 0);
        BlockPos burntOut = new BlockPos(6, 2, 0);
        UtilityPoleBlockEntity middle = pole(helper, hub);
        pole(helper, caught);
        pole(helper, burntOut);
        wire(helper, caught, hub);
        wire(helper, burntOut, hub);
        check(helper, middle.wires().size() == 2, "two wires tied to the middle pole");
        level.setBlockAndUpdate(helper.absolutePos(caught), Blocks.FIRE.defaultBlockState());
        int fromCaught = coilsAround(level, helper.absolutePos(caught));
        check(helper, fromCaught == WireSpans.coilsFor(helper.absolutePos(caught), helper.absolutePos(hub)),
                "a pole caught by fire lets its wire go, its coils back: " + fromCaught);
        check(helper, middle.wires().size() == 1, "the middle pole let go of the wire to it");
        level.removeBlock(helper.absolutePos(burntOut), false);
        int fromBurntOut = coilsAround(level, helper.absolutePos(burntOut));
        check(helper, fromBurntOut == WireSpans.coilsFor(helper.absolutePos(burntOut), helper.absolutePos(hub)),
                "a pole burnt out lets its wire go, its coils back: " + fromBurntOut);
        check(helper, middle.wires().isEmpty(), "and the middle pole let go of that one too");
        // a pole three high, set down by a player, its top wired; its foot burnt out
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos ground = new BlockPos(1, 0, 5);
        ItemStack item = new ItemStack(TecItems.UTILITY_POLE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos floor = helper.absolutePos(ground);
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
        BlockPos foot = ground.above();
        BlockPos top = ground.above(UtilityPoleBlock.HEIGHT);
        check(helper, helper.getBlockState(top).getBlock() instanceof UtilityPoleBlock && helper.getBlockState(top).getValue(UtilityPoleBlock.TOP),
                "the pole stands three high");
        UtilityPoleBlockEntity far = pole(helper, new BlockPos(5, 3, 5));
        wire(helper, top, new BlockPos(5, 3, 5));
        int tall = WireSpans.coilsFor(helper.absolutePos(top), helper.absolutePos(new BlockPos(5, 3, 5)));
        level.removeBlock(helper.absolutePos(foot), false);
        for (int part = 0; part < UtilityPoleBlock.HEIGHT; part++) {
            check(helper, helper.getBlockState(foot.above(part)).isAir(), "the whole pole comes down: " + foot.above(part));
        }
        check(helper, far.wires().isEmpty(), "the far pole let go of the wire from its top");
        int fromTall = coilsAround(level, helper.absolutePos(top));
        check(helper, fromTall == tall, "its wire's coils back: " + fromTall);
        int poles = level.getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(3), e -> e.getItem().is(TecItems.UTILITY_POLE.get()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        check(helper, poles == 0, "a pole fire takes gives nothing of itself, as any block burnt: " + poles);
        helper.succeed();
    }

    private static UtilityPoleBlockEntity pole(GameTestHelper helper, BlockPos pos) {
        place(helper, pos, TecBlocks.UTILITY_POLE.get().defaultBlockState());
        return helper.getBlockEntity(pos, UtilityPoleBlockEntity.class);
    }

    private static void wire(GameTestHelper helper, BlockPos a, BlockPos b) {
        UtilityPoleBlockEntity from = helper.getBlockEntity(a, UtilityPoleBlockEntity.class);
        UtilityPoleBlockEntity to = helper.getBlockEntity(b, UtilityPoleBlockEntity.class);
        check(helper, from.connect(to) == UtilityPoleBlockEntity.Tie.TIED, "a wire should be tied from " + a + " to " + b);
    }

    /** The Wire Coils lying within two blocks of {@code at} (absolute), counted and taken away. */
    private static int coilsAround(ServerLevel level, BlockPos at) {
        int count = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2), e -> e.getItem().is(TecItems.WIRE_COIL.get()))) {
            count += item.getItem().getCount();
            item.discard();
        }
        return count;
    }

    // ---- set in water ----

    /** The four blocks that stand in water now, each with its pool, the side opened for its water, and a dry cell. */
    private static List<Block> wettable() {
        return List.of(TecBlocks.CONVEYOR_TRESTLE.get(), TecBlocks.H_BEAM.get(), TecBlocks.PRIMED_H_BEAM.get(), TecBlocks.CATWALK.get());
    }

    private static final List<BlockPos> POOLS = List.of(new BlockPos(1, 1, 2), new BlockPos(3, 1, 2), new BlockPos(5, 1, 2), new BlockPos(3, 1, 4));
    private static final List<BlockPos> OUTLETS = List.of(new BlockPos(1, 1, 1), new BlockPos(3, 1, 1), new BlockPos(5, 1, 1), new BlockPos(3, 1, 5));
    private static final List<BlockPos> DRY = List.of(new BlockPos(1, 1, 4), new BlockPos(5, 1, 4), new BlockPos(1, 1, 6), new BlockPos(5, 1, 6));

    /** A course of stone over the arena's floor, a block high: pools and cells are cut in it. */
    private static void course(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    /**
     * Set down by a player in a pool of water, a trestle, either H-beam and a catwalk each stands wet, the water a source
     * in its block, and keeps it turned and mirrored; set down in air, each is dry. A side of its pool opened, its water
     * flows out of it, as out of a wet fence (a catwalk's side opened by the Wrench, as a rail would stand there and close
     * it); a bucket takes it, and it stands dry.
     */
    static void wet(GameTestHelper helper) {
        course(helper);
        List<Block> blocks = wettable();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < blocks.size(); i++) {
            helper.setBlock(POOLS.get(i), Blocks.WATER);
            helper.setBlock(DRY.get(i), Blocks.AIR);
            setDown(helper, player, POOLS.get(i), blocks.get(i));
            setDown(helper, player, DRY.get(i), blocks.get(i));
            BlockState wet = helper.getBlockState(POOLS.get(i));
            check(helper, wet.is(blocks.get(i)) && wet.getValue(BlockStateProperties.WATERLOGGED), "set down in water it stands wet: " + wet);
            FluidState water = helper.getLevel().getFluidState(helper.absolutePos(POOLS.get(i)));
            check(helper, water.is(Fluids.WATER) && water.isSource(), "the water a source in its block: " + water);
            check(helper, wet.rotate(Rotation.CLOCKWISE_90).getValue(BlockStateProperties.WATERLOGGED)
                    && wet.mirror(Mirror.FRONT_BACK).getValue(BlockStateProperties.WATERLOGGED), "turned or mirrored, it keeps its water: " + wet);
            BlockState dry = helper.getBlockState(DRY.get(i));
            check(helper, dry.is(blocks.get(i)) && !dry.getValue(BlockStateProperties.WATERLOGGED)
                    && helper.getLevel().getFluidState(helper.absolutePos(DRY.get(i))).isEmpty(), "set down in air it is dry: " + dry);
        }
        BlockPos catwalk = POOLS.get(3);
        BlockState walk = helper.getBlockState(catwalk);
        helper.setBlock(catwalk, walk.setValue(CatwalkBlock.FORCED_SOUTH, true).setValue(CatwalkBlock.SOUTH, false));
        for (BlockPos outlet : OUTLETS) {
            helper.setBlock(outlet, Blocks.AIR);
        }
        check(helper, !helper.getBlockState(catwalk).getValue(CatwalkBlock.SOUTH)
                && helper.getBlockState(catwalk).getValue(BlockStateProperties.WATERLOGGED), "the catwalk's side kept open by hand, still wet");
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (int i = 0; i < blocks.size(); i++) {
                        check(helper, helper.getLevel().getFluidState(helper.absolutePos(OUTLETS.get(i))).getType() == Fluids.WATER,
                                blocks.get(i) + "'s water flows out into the side opened: " + helper.getBlockState(OUTLETS.get(i)));
                    }
                })
                .thenExecute(() -> {
                    for (int i = 0; i < blocks.size(); i++) {
                        BlockPos at = helper.absolutePos(POOLS.get(i));
                        BlockState state = helper.getLevel().getBlockState(at);
                        ItemStack bucket = ((SimpleWaterloggedBlock) state.getBlock()).pickupBlock(player, helper.getLevel(), at, state);
                        BlockState after = helper.getLevel().getBlockState(at);
                        check(helper, bucket.is(Items.WATER_BUCKET), "a bucket takes its water: " + bucket);
                        check(helper, after.is(blocks.get(i)) && !after.getValue(BlockStateProperties.WATERLOGGED)
                                && helper.getLevel().getFluidState(at).isEmpty(), "and it stands dry: " + after);
                    }
                })
                .thenSucceed();
    }

    /**
     * Set down in flowing water, nothing that stands wet in a pool takes the water in - a trestle, either H-beam, a catwalk,
     * either cable, a utility pole, a zipline anchor (the pole's and the anchor's upper blocks in it too) and a Steel Brace: a block that
     * stands wet is a source, so one taken in from a stream and broken left a source behind, water without end (the 26.4
     * review, 2026-12-09: 26.4's flowing water is the water fluid itself, no longer flowing_water, and each asked only
     * whether it was water). Each stands dry, as a slab does.
     */
    static void flowingWater(GameTestHelper helper) {
        List<Block> blocks = List.of(TecBlocks.CONVEYOR_TRESTLE.get(), TecBlocks.H_BEAM.get(), TecBlocks.PRIMED_H_BEAM.get(), TecBlocks.CATWALK.get(),
                TecBlocks.AUDIO_CABLE.get(), TecBlocks.STORAGE_CABLE.get(), TecBlocks.UTILITY_POLE.get(), TecBlocks.ZIPLINE_ANCHOR.get(),
                TecBlocks.STEEL_BRACE.get());
        BlockState flowing = Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        for (int i = 0; i < blocks.size(); i++) {
            BlockPos at = new BlockPos(i % 3 * 2 + 1, 1, i / 3 * 2 + 1);
            for (int up = 0; up < 3; up++) {
                helper.getLevel().setBlock(helper.absolutePos(at.above(up)), up < 2 ? flowing : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            check(helper, !helper.getLevel().getFluidState(helper.absolutePos(at)).isSource()
                    && helper.getLevel().getFluidState(helper.absolutePos(at)).is(net.minecraft.tags.FluidTags.WATER), "flowing water to set it in");
            setDown(helper, player, at, blocks.get(i));
            for (int up = 0; up < 2; up++) {
                BlockState there = helper.getBlockState(at.above(up));
                if (there.is(blocks.get(i))) {
                    check(helper, !there.getValue(BlockStateProperties.WATERLOGGED)
                            && !helper.getLevel().getFluidState(helper.absolutePos(at.above(up))).isSource(), "set down in flowing water it stands dry: " + there);
                } else {
                    check(helper, up > 0, "set down: " + blocks.get(i) + " " + there);
                }
            }
        }
        helper.succeed();
    }

    /** {@code player} sets {@code block} down at {@code at}, clicking the top of the floor under it. */
    private static void setDown(GameTestHelper helper, Player player, BlockPos at, Block block) {
        ItemStack stack = new ItemStack(block.asItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos floor = helper.absolutePos(at.below());
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
    }

    /**
     * What the Wrench sets keeps a block's water: two wet beams of each kind spliced (both halves set), a wet catwalk's
     * rail put up by hand, and a wet trestle stack turned from its lower trestle (its top one turned, the lower following).
     */
    static void wetUnderTheWrench(GameTestHelper helper) {
        course(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        for (Block beam : List.of(TecBlocks.H_BEAM.get(), TecBlocks.PRIMED_H_BEAM.get())) {
            int x = beam == TecBlocks.H_BEAM.get() ? 1 : 4;
            BlockPos lo = new BlockPos(x, 1, 1);
            BlockPos hi = lo.east();
            helper.setBlock(lo, Blocks.WATER);
            helper.setBlock(hi, Blocks.WATER);
            BlockState lying = beam.defaultBlockState().setValue(HBeamBlock.AXIS, Direction.Axis.X).setValue(HBeamBlock.WATERLOGGED, true);
            place(helper, lo, lying);
            place(helper, hi, lying);
            click(helper, player, wrench, lo, new Vec3(0.9, 1.0, 0.5), Direction.UP);
            BlockState a = helper.getBlockState(lo);
            BlockState b = helper.getBlockState(hi);
            check(helper, a.getValue(HBeamBlock.SPLICE_HI) && b.getValue(HBeamBlock.SPLICE_LO), beam + "s spliced: " + a + " | " + b);
            check(helper, a.getValue(HBeamBlock.WATERLOGGED) && b.getValue(HBeamBlock.WATERLOGGED), "both still wet");
        }
        BlockPos catwalk = new BlockPos(1, 1, 4);
        helper.setBlock(catwalk, Blocks.WATER);
        place(helper, catwalk, TecBlocks.CATWALK.get().defaultBlockState().setValue(CatwalkBlock.WATERLOGGED, true));
        click(helper, player, wrench, catwalk, new Vec3(0.5, 2 / 16.0, 0.1), Direction.UP);
        BlockState walk = helper.getBlockState(catwalk);
        check(helper, walk.getValue(CatwalkBlock.FORCED_NORTH) && walk.getValue(CatwalkBlock.NORTH) && walk.getValue(CatwalkBlock.WATERLOGGED),
                "the catwalk's north rail put up by hand, still wet: " + walk);
        BlockPos lower = new BlockPos(4, 1, 4);
        BlockPos upper = lower.above();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(upper.relative(side), Blocks.STONE);
        }
        helper.setBlock(lower, Blocks.WATER);
        helper.setBlock(upper, Blocks.WATER);
        BlockState trestle = TecBlocks.CONVEYOR_TRESTLE.get().defaultBlockState().setValue(ConveyorTrestleBlock.WATERLOGGED, true);
        place(helper, lower, trestle);
        place(helper, upper, trestle.setValue(ConveyorTrestleBlock.FOOT, false));
        Direction.Axis was = helper.getBlockState(upper).getValue(ConveyorTrestleBlock.AXIS);
        click(helper, player, wrench, lower, new Vec3(0.5, 0.5, 0.5), Direction.NORTH);
        BlockState top = helper.getBlockState(upper);
        BlockState under = helper.getBlockState(lower);
        check(helper, top.getValue(ConveyorTrestleBlock.AXIS) != was && under.getValue(ConveyorTrestleBlock.AXIS) == top.getValue(ConveyorTrestleBlock.AXIS),
                "the stack turned from below: " + under + " | " + top);
        check(helper, top.getValue(ConveyorTrestleBlock.WATERLOGGED) && under.getValue(ConveyorTrestleBlock.WATERLOGGED), "both trestles still wet");
        helper.succeed();
    }

    /**
     * Nookworks' Wrench in its Recover mode takes a Catwalk up into the inventory, as the trestles beside it (the user,
     * 2026-11-28: it set the catwalk's rail instead), and sets nothing on what it does not take up: an H-Beam clicked so
     * is left as it was.
     */
    static void recoverCatwalk(GameTestHelper helper) {
        check(helper, TecBlocks.CATWALK.get().defaultBlockState().is(dev.nookworks.feature.WrenchRecovery.PICKUP), "the Catwalk is in #nookworks:wrench_pickup");
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper); // taken out after: Nookworks' sleep test counts players
        player.setGameMode(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        dev.nookworks.item.WrenchItem.setMode(wrench, dev.nookworks.item.WrenchMode.RECOVER);
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos beam = new BlockPos(1, 1, 1);
        place(helper, beam, TecBlocks.H_BEAM.get().defaultBlockState().setValue(HBeamBlock.AXIS, Direction.Axis.X));
        BlockState before = helper.getBlockState(beam);
        click(helper, player, wrench, beam, new Vec3(0.9, 1.0, 0.5), Direction.UP);
        check(helper, helper.getBlockState(beam).equals(before), "an H-Beam clicked in Recover mode is left as it was: " + helper.getBlockState(beam));
        BlockPos catwalk = new BlockPos(3, 1, 1);
        place(helper, catwalk, TecBlocks.CATWALK.get().defaultBlockState());
        BlockState walk = helper.getBlockState(catwalk);
        click(helper, player, wrench, catwalk, new Vec3(0.5, 2 / 16.0, 0.1), Direction.UP);
        check(helper, helper.getBlockState(catwalk).equals(walk), "a Catwalk's rail is not set in Recover mode: " + helper.getBlockState(catwalk));
        BlockPos at = helper.absolutePos(catwalk);
        wrench.getItem().onItemUseFirst(wrench, new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
        check(helper, helper.getBlockState(catwalk).isAir(), "the Catwalk is taken up: " + helper.getBlockState(catwalk));
        check(helper, player.getInventory().countItem(TecBlocks.CATWALK.get().asItem()) == 1, "and is in the inventory");
        helper.succeed();
    }

    /**
     * Every block of the add-on's that has an item of its own is in #nookworks:wrench_pickup (the user, 2026-11-28:
     * 「そのための回収モードです」): what has none - the liquids, the cauldrons, a built furnace's works - is left out.
     * And a Utility Pole, an H-Beam and a Ropeway Tower taken up come into the inventory.
     */
    static void recoverEverything(GameTestHelper helper) {
        List<String> left = new java.util.ArrayList<>();
        for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
            if (id.getNamespace().equals("nooktech") && block.asItem() != net.minecraft.world.item.Items.AIR
                    && !block.defaultBlockState().is(dev.nookworks.feature.WrenchRecovery.PICKUP)) {
                left.add(id.getPath());
            }
        }
        check(helper, left.isEmpty(), "blocks with an item the Wrench cannot take up: " + left);
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper); // taken out after: Nookworks' sleep test counts players
        player.setGameMode(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        dev.nookworks.item.WrenchItem.setMode(wrench, dev.nookworks.item.WrenchMode.RECOVER);
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        int x = 1;
        for (Block block : List.of(TecBlocks.UTILITY_POLE.get(), TecBlocks.H_BEAM.get(), TecBlocks.STEEL_STAIRS.get())) {
            BlockPos pos = new BlockPos(x, 1, 3);
            x += 2;
            helper.setBlock(pos, block);
            BlockPos at = helper.absolutePos(pos);
            wrench.getItem().onItemUseFirst(wrench, new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
            check(helper, helper.getBlockState(pos).isAir(), block + " taken up: " + helper.getBlockState(pos));
            check(helper, player.getInventory().countItem(block.asItem()) == 1, block + " in the inventory");
        }
        helper.succeed();
    }

    /**
     * A Ropeway Station, a Zipline Anchor, a Utility Pole and a Large Battery, each clicked at its top with the Wrench in
     * Recover mode as a player clicks (the server's useItemOn): taken up whole from its foot, its item in the inventory with
     * the station's power kept, nothing left standing or lying about (the review of 2026-12-05: the station and the anchor
     * were let go of with nothing given back).
     */
    static void recoverTall(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper); // taken out after
        player.setGameMode(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        dev.nookworks.item.WrenchItem.setMode(wrench, dev.nookworks.item.WrenchMode.RECOVER);
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos station = new BlockPos(1, 1, 1);
        RopewayTests.station(helper, station);
        RopewayTests.stationAt(helper, station).energy().set(5_000);
        BlockPos anchor = new BlockPos(3, 1, 1);
        ZiplineTests.anchor(helper, anchor);
        BlockPos pole = new BlockPos(5, 1, 1);
        for (int part = 0; part < UtilityPoleBlock.HEIGHT; part++) {
            helper.setBlock(pole.above(part), TecBlocks.UTILITY_POLE.get().defaultBlockState().setValue(UtilityPoleBlock.PART, part));
        }
        BlockPos battery = new BlockPos(7, 1, 1);
        BlockState large = TecBlocks.LARGE_BATTERY.get().defaultBlockState();
        helper.setBlock(battery, large);
        helper.setBlock(battery.above(), large.setValue(dev.nooktech.power.LargeBatteryBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        record Tall(BlockPos foot, int height, Block block) {}
        for (Tall tall : List.of(new Tall(station, 3, TecBlocks.ROPEWAY_STATION.get()), new Tall(anchor, 3, TecBlocks.ZIPLINE_ANCHOR.get()),
                new Tall(pole, 3, TecBlocks.UTILITY_POLE.get()), new Tall(battery, 2, TecBlocks.LARGE_BATTERY.get()))) {
            BlockPos top = helper.absolutePos(tall.foot().above(tall.height() - 1));
            player.gameMode.useItemOn(player, helper.getLevel(), wrench, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(top), Direction.NORTH, top, false));
            for (int up = 0; up < tall.height(); up++) {
                check(helper, !helper.getBlockState(tall.foot().above(up)).is(tall.block()), tall.block() + " taken up whole: "
                        + helper.getBlockState(tall.foot().above(up)) + " at " + up);
            }
            check(helper, player.getInventory().countItem(tall.block().asItem()) == 1, tall.block() + " in the inventory");
        }
        ItemStack taken = ItemStack.EMPTY;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(TecItems.ROPEWAY_STATION.get())) {
                taken = player.getInventory().getItem(slot);
            }
        }
        Integer held = taken.get(dev.nookworks.registry.ModDataComponents.HELD_ENERGY.get());
        check(helper, Integer.valueOf(5_000).equals(held), "the station's power kept in its item: " + held);
        List<ItemEntity> lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12));
        check(helper, lying.isEmpty(), "nothing left lying about: " + lying.stream().map(ItemEntity::getItem).toList());
        helper.succeed();
    }

    private static void click(GameTestHelper helper, Player player, ItemStack wrench, BlockPos pos, Vec3 local, Direction face) {
        BlockPos at = helper.absolutePos(pos);
        helper.getBlockState(pos).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(at).add(local), face, at, false));
    }

    /**
     * Each of them saved before it could stand in water - its saved state naming no waterlogged - loads as it stood, and dry,
     * as a chunk's palette reads it (BlockState.CODEC).
     */
    static void oldWorldDry(GameTestHelper helper) {
        check(helper, BlockStateProperties.WATERLOGGED.getPossibleValues().size() == 2, "wet or dry");
        List<BlockState> stood = List.of(
                TecBlocks.CONVEYOR_TRESTLE.get().defaultBlockState().setValue(ConveyorTrestleBlock.AXIS, Direction.Axis.X),
                TecBlocks.H_BEAM.get().defaultBlockState().setValue(HBeamBlock.AXIS, Direction.Axis.Z),
                TecBlocks.PRIMED_H_BEAM.get().defaultBlockState().setValue(HBeamBlock.TURNED, true),
                TecBlocks.CATWALK.get().defaultBlockState().setValue(CatwalkBlock.FORCED_EAST, true));
        for (BlockState state : stood) {
            BlockState loaded = savedBefore(helper, state);
            check(helper, loaded == state, "an old " + state.getBlock() + " loads as it stood, dry: " + loaded);
            check(helper, loaded.getFluidState().isEmpty(), "with no water in it");
        }
        helper.succeed();
    }

    /** {@code state} saved as a chunk saves it, its waterlogged taken out as a save from before has none, and loaded back. */
    private static BlockState savedBefore(GameTestHelper helper, BlockState state) {
        Tag saved = BlockState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        check(helper, saved instanceof CompoundTag, "a state saves as a compound: " + saved);
        CompoundTag tag = (CompoundTag) saved;
        boolean named = false;
        for (String key : tag.keySet()) {
            if (tag.get(key) instanceof CompoundTag properties && properties.contains("waterlogged")) {
                properties.remove("waterlogged");
                named = true;
            }
        }
        check(helper, named, "its save names waterlogged now, to take out: " + tag);
        return BlockState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow(problem -> helper.assertionException(
                net.minecraft.network.chat.Component.literal(state + " did not load: " + problem)));
    }

    // ---- note blocks ----

    /**
     * The Coke Oven, the Blast Furnace, the Iron Tap and the Slag Notch, sounding as nether bricks, play the bass drum under
     * a note block as nether bricks do, in every state; a note block set on an Iron Tap takes it up.
     */
    static void instruments(GameTestHelper helper) {
        check(helper, Blocks.NETHER_BRICKS.defaultBlockState().instrument() == NoteBlockInstrument.BASEDRUM, "nether bricks play the bass drum");
        for (Block block : List.of(TecBlocks.COKE_OVEN.get(), TecBlocks.BLAST_FURNACE.get(), TecBlocks.IRON_TAP.get(), TecBlocks.SLAG_NOTCH.get())) {
            check(helper, block.defaultBlockState().getSounds().equals(java.util.Optional.of(BlockSoundSets.NETHER_BRICKS)), block + " sounds as nether bricks");
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                check(helper, state.instrument() == NoteBlockInstrument.BASEDRUM, state + " should play the bass drum: " + state.instrument());
            }
        }
        BlockPos tap = new BlockPos(2, 1, 2);
        helper.setBlock(tap, TecBlocks.IRON_TAP.get());
        place(helper, tap.above(), Blocks.NOTE_BLOCK.defaultBlockState());
        check(helper, helper.getBlockState(tap.above()).getValue(BlockStateProperties.NOTEBLOCK_INSTRUMENT) == NoteBlockInstrument.BASEDRUM,
                "a note block on an Iron Tap plays the bass drum: " + helper.getBlockState(tap.above()));
        helper.succeed();
    }
}

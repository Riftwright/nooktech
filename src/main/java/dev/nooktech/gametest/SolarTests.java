package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;
import org.joml.Vector4f;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nooktech.NookTech;
import dev.nooktech.power.CableReach;
import dev.nooktech.power.SolarTroughBlock;
import dev.nooktech.power.SolarTroughBlockEntity;
import dev.nooktech.power.SolarTroughBlockEntity.Sky;
import dev.nooktech.power.TroughSweep;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nookworks.NookworksConfig;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Solar Trough (DECISIONS, "The Solar Trough goes in", 2026-12-02): power by the sun's height, a tenth in rain, none at
 * night, in a storm, roofed, with anything in its trough's way or in a world with no sun; Nookworks' generatorOutput
 * setting followed; pushed into what it touches; its trough turned to the sun, and what is in its way found by the
 * trough's own shape; its mirror tinted with the sky; its trough solid as it stands; a row's power passed along it.
 */
final class SolarTests {
    private SolarTests() {}

    static void register() {
        test("a_solar_trough_makes_power_by_the_suns_height", SolarTests::making);
        test("a_solar_trough_turns_to_the_sun_and_back_east_by_night", SolarTests::turn);
        test("a_solar_troughs_mirror_shows_the_sky_over_it", SolarTests::mirror);
        test("a_solar_trough_has_no_sun_in_the_nether_or_the_end", SolarTests::noSun);
        TecGameTests.testAlone("a_solar_trough_makes_as_nookworks_generator_output_setting_says", 20, SolarTests::generatorOutput);
        test("a_solar_troughs_sweep_reaches_beside_and_over_it_and_no_further", SolarTests::cells);
        test("a_solar_trough_is_stopped_by_what_its_trough_would_hit_and_by_nothing_else", SolarTests::inTheWay);
        test("a_solar_trough_with_a_block_in_its_way_makes_nothing_and_says_why", 40, SolarTests::blocked);
        test("a_roofed_solar_trough_makes_nothing_and_pushes_what_it_has_into_a_machine_under_it", 80, SolarTests::roofed);
        test("a_solar_troughs_trough_is_solid_as_it_stands", 40, SolarTests::solid);
        test("a_broken_solar_trough_keeps_its_power_in_its_item", SolarTests::keeps);
        test("a_row_of_solar_troughs_gives_its_power_through_any_trough_of_it", 80, SolarTests::row);
        test("an_energy_cable_is_drawn_up_to_a_solar_troughs_pedestal", SolarTests::cableReaches);
    }

    /**
     * The gap between a Solar Trough and its cable (the user, 2026-12-12: 「発電機とケーブルの間に隙間ができるのが気になる
     * な」): a cable beside it joins it, its pedestal stands six pixels back on each of its four sides (the add-on's own
     * model, as the client reads it: client.EnergyCablePlugModel), and the cable's side is drawn just so far in. And the
     * cable drawn to each depth there is has its flange ending there, its run unbroken from its middle to the flange.
     */
    static void cableReaches(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, TecBlocks.SOLAR_TROUGH.get());
        JsonObject trough = blockModel(helper, "block/solar_trough");
        for (Direction side : Direction.Plane.HORIZONTAL) {
            // set as a player sets it down: joined to what it finds there
            BlockPos beside = at.relative(side);
            helper.setBlock(beside, Block.updateFromNeighbourShapes(ModBlocks.ENERGY_CABLE.get().defaultBlockState(), helper.getLevel(),
                    helper.absolutePos(beside)));
            check(helper, helper.getBlockState(beside).getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite())),
                    "a cable " + side + " of a Solar Trough does not join it");
            check(helper, CableReach.pixels(side, standsBack(trough, side)) == 6,
                    "a Solar Trough's pedestal stands back " + standsBack(trough, side) * 16 + " pixels on its " + side + " side, not six");
        }
        for (int pixels = 1; pixels <= CableReach.DEEPEST; pixels++) {
            JsonObject cable = blockModel(helper, CableReach.model(pixels));
            float runOn = 6, flange = 16;
            for (JsonElement element : cable.getAsJsonArray("elements")) {
                JsonObject box = element.getAsJsonObject();
                float from = box.getAsJsonArray("from").get(2).getAsFloat(), to = box.getAsJsonArray("to").get(2).getAsFloat();
                if (box.get("name").getAsString().startsWith("run")) {
                    check(helper, to == runOn, "the cable drawn " + pixels + " in has a gap in its run");
                    runOn = from;
                } else if (box.get("name").getAsString().equals("flange")) {
                    check(helper, to == runOn, "the cable drawn " + pixels + " in has its flange off its run");
                    flange = from;
                }
            }
            check(helper, flange == -pixels, "the cable drawn " + pixels + " in ends at " + flange);
        }
        // a side at the block's face is met there; a half pixel back, or a lamp's glass proud of a pixel, at the next whole one
        float[][] depths = {{0, 0}, {0.05F, 0}, {0.5F, 1}, {0.95F, 1}, {1, 1}, {5.5F, 6}, {CableReach.DEEPEST, CableReach.DEEPEST}, {CableReach.DEEPEST + 1, 0}};
        for (float[] depth : depths) {
            int met = CableReach.pixels(Direction.EAST, depth[0] / 16);
            check(helper, met == (int) depth[1], "a side " + depth[0] + " pixels back is met " + met + " in, not " + depth[1]);
        }
        // nothing is run down through what moves on a machine's top: a pixel there, no deeper
        check(helper, CableReach.pixels(Direction.UP, 1 / 16F) == 1 && CableReach.pixels(Direction.UP, 4 / 16F) == 0,
                "a cable is drawn down into a machine's works");
        helper.succeed();
    }

    /** How far, in blocks, a model's outermost box over the middle of {@code side} stands back from it. */
    private static float standsBack(JsonObject model, Direction side) {
        float nearest = Float.MAX_VALUE;
        int axis = side.getAxis().ordinal();
        for (JsonElement element : model.getAsJsonArray("elements")) {
            JsonArray from = element.getAsJsonObject().getAsJsonArray("from"), to = element.getAsJsonObject().getAsJsonArray("to");
            boolean overMiddle = true;
            for (int other = 0; other < 3; other++) {
                overMiddle &= other == axis || from.get(other).getAsFloat() <= 8 && to.get(other).getAsFloat() >= 8;
            }
            if (overMiddle) {
                nearest = Math.min(nearest, side.getAxisDirection() == Direction.AxisDirection.POSITIVE
                        ? 16 - to.get(axis).getAsFloat() : from.get(axis).getAsFloat());
            }
        }
        return nearest / 16;
    }

    /** One of the add-on's models, read from its assets. */
    private static JsonObject blockModel(GameTestHelper helper, String name) {
        try (InputStream in = SolarTests.class.getResourceAsStream("/assets/" + NookTech.MODID + "/models/" + name + ".json")) {
            check(helper, in != null, "no model " + name);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * A north-south row passes its power along (the user, 2026-12-08: 「列の中で電気を受け渡す」): four troughs end to end,
     * a machine under the northmost only, and every one of them gives into it - the southmost through the three before it.
     * A trough past a gap in the row, and one beside the row three blocks east, are not of it and keep theirs. Roofed, so
     * that none makes anything while the test looks.
     */
    static void row(GameTestHelper helper) {
        List<BlockPos> places = new ArrayList<>();
        for (int z = 1; z <= 4; z++) {
            places.add(new BlockPos(3, 2, z));
        }
        places.add(new BlockPos(3, 2, 6)); // past a gap
        places.add(new BlockPos(6, 2, 2)); // beside the row
        List<SolarTroughBlockEntity> troughs = new ArrayList<>();
        shadowed(helper, places).thenExecute(() -> {
            places.forEach(at -> troughs.add(roofedTrough(helper, at)));
            helper.setBlock(new BlockPos(3, 1, 1), TecBlocks.ELECTRIC_SIFTER.get());
        }).thenIdle(30).thenExecute(() -> {
            for (int i = 0; i < 4; i++) {
                check(helper, troughs.get(i).energy().getAmountAsLong() < 2_000,
                        "trough " + (i + 1) + " of the row gave its power: " + troughs.get(i).energy().getAmountAsLong());
            }
            ElectricSifterBlockEntity sifter = helper.getBlockEntity(new BlockPos(3, 1, 1), ElectricSifterBlockEntity.class);
            check(helper, sifter.energyStored() > 2_000, "the machine under the first took more than one trough's: " + sifter.energyStored());
            check(helper, troughs.get(4).energy().getAmountAsLong() == 2_000, "a trough past a gap is not of the row: " + troughs.get(4).energy().getAmountAsLong());
            check(helper, troughs.get(5).energy().getAmountAsLong() == 2_000, "nor one beside it: " + troughs.get(5).energy().getAmountAsLong());
        }).thenSucceed();
    }

    /**
     * A roof set three blocks over each of {@code places}, and its shadow waited for: what follows runs once none of
     * them sees the sky. A trough looks up as it is set down and then every twenty ticks, and the level works its light
     * out on another thread: one set down with its roof saw the sky now and then, and made power until it looked again
     * (2,330 in the trough past the gap, of 2,000; 2026-12-22).
     */
    private static net.minecraft.gametest.framework.GameTestSequence shadowed(GameTestHelper helper, List<BlockPos> places) {
        places.forEach(at -> helper.setBlock(at.above(3), Blocks.STONE));
        TecGameTests.lightSettles(helper, () -> places.stream().noneMatch(at -> helper.getLevel().canSeeSky(helper.absolutePos(at.above()))));
        return helper.startSequence().thenWaitUntil(() -> places.forEach(at -> check(helper,
                !helper.getLevel().canSeeSky(helper.absolutePos(at.above())), "the roof's shadow over " + at)));
    }

    /** A trough at {@code at} under a roof clear of its trough (it makes nothing), holding 2,000 FE. */
    private static SolarTroughBlockEntity roofedTrough(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, TecBlocks.SOLAR_TROUGH.get());
        helper.setBlock(at.above(3), Blocks.STONE);
        SolarTroughBlockEntity trough = helper.getBlockEntity(at, SolarTroughBlockEntity.class);
        trough.energy().set(2_000);
        return trough;
    }

    /** Broken, its store goes into its item, as a Generator's does; set down, back - no more than it holds. */
    static void keeps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, TecBlocks.SOLAR_TROUGH.get());
        SolarTroughBlockEntity trough = helper.getBlockEntity(pos, SolarTroughBlockEntity.class);
        trough.energy().set(12_345);
        net.minecraft.server.level.ServerPlayer player = (net.minecraft.server.level.ServerPlayer) helper.makeMockServerPlayer(
                net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
        player.gameMode.destroyBlock(helper.absolutePos(pos));
        net.minecraft.world.item.ItemStack dropped = helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, pos, 2.0).stream()
                .map(net.minecraft.world.entity.item.ItemEntity::getItem)
                .filter(stack -> stack.is(TecBlocks.SOLAR_TROUGH.get().asItem())).findFirst().orElse(net.minecraft.world.item.ItemStack.EMPTY);
        check(helper, !dropped.isEmpty(), "it dropped");
        Integer held = dropped.get(dev.nookworks.registry.ModDataComponents.HELD_ENERGY.get());
        check(helper, Integer.valueOf(12_345).equals(held), "its item keeps its power: " + held);
        helper.setBlock(pos, TecBlocks.SOLAR_TROUGH.get());
        SolarTroughBlockEntity again = helper.getBlockEntity(pos, SolarTroughBlockEntity.class);
        again.applyComponentsFromItemStack(dropped);
        check(helper, again.energy().getAmountAsLong() == 12_345, "set down, its power back: " + again.energy().getAmountAsLong());
        net.minecraft.world.item.ItemStack more = dropped.copy();
        more.set(dev.nookworks.registry.ModDataComponents.HELD_ENERGY.get(), Integer.MAX_VALUE);
        again.applyComponentsFromItemStack(more);
        check(helper, again.energy().getAmountAsLong() == SolarTroughBlockEntity.CAPACITY, "and never more than it holds");
        helper.succeed();
    }

    /**
     * By the sun's height: its peak at noon, half with the sun 30 degrees up, nothing at night; a tenth in rain or snow;
     * its readout full when its store is.
     */
    static void making(GameTestHelper helper) {
        int peak = SolarTroughBlockEntity.PEAK;
        Sky[] why = {null};
        check(helper, SolarTroughBlockEntity.making(peak, 0, false, false, true, false, false, why) == peak && why[0] == Sky.SUN, "noon: its peak");
        check(helper, SolarTroughBlockEntity.making(peak, 60, false, false, true, false, false, why) == peak / 2, "the sun 30 degrees up: half");
        check(helper, SolarTroughBlockEntity.making(peak, 75, false, false, true, false, false, why) == 31 && why[0] == Sky.LOW_SUN,
                "the sun 15 degrees up: a quarter, and low");
        check(helper, SolarTroughBlockEntity.making(peak, -120, false, false, true, false, false, why) == 0 && why[0] == Sky.NIGHT, "night: none");
        check(helper, SolarTroughBlockEntity.making(peak, 0, false, false, true, true, false, why) == 12 && why[0] == Sky.RAIN, "rain: a tenth");
        check(helper, SolarTroughBlockEntity.making(peak, 0, false, false, true, true, true, why) == 0 && why[0] == Sky.STORM, "a storm: none");
        // rain is rain or snow falling on it (snow passed as clear sky until the 2026-12-04 review); a desert has none
        check(helper, SolarTroughBlockEntity.falls(net.minecraft.world.level.biome.Biome.Precipitation.SNOW)
                && SolarTroughBlockEntity.falls(net.minecraft.world.level.biome.Biome.Precipitation.RAIN)
                && !SolarTroughBlockEntity.falls(net.minecraft.world.level.biome.Biome.Precipitation.NONE), "snow dims it as rain does");
        // its store full, it says it makes nothing for that, not what the sky would give (the 2026-12-04 self-review)
        check(helper, SolarTroughBlockEntity.readoutKey(true, peak, Sky.SUN).equals("gui.nooktech.solar_trough.full")
                && SolarTroughBlockEntity.readoutKey(false, peak, Sky.SUN).equals("gui.nooktech.solar_trough.sun")
                && SolarTroughBlockEntity.readoutKey(true, 0, Sky.NIGHT).equals("gui.nooktech.solar_trough.night"),
                "full, it says so; at night, full or not, night");
        check(helper, SolarTroughBlockEntity.making(peak, 0, false, false, false, false, false, why) == 0 && why[0] == Sky.ROOFED, "roofed: none");
        check(helper, SolarTroughBlockEntity.making(peak, 0, false, true, true, false, false, why) == 0 && why[0] == Sky.BLOCKED,
                "something in its way: none");
        check(helper, SolarTroughBlockEntity.making(peak, -120, false, true, false, false, false, why) == 0 && why[0] == Sky.BLOCKED,
                "at night, roofed and in the way: what is in its way told first, a player can mend it");
        check(helper, SolarTroughBlockEntity.making(peak, 0, true, false, true, false, false, why) == 0 && why[0] == Sky.NO_SUN, "no sun: none");
        check(helper, SolarTroughBlockEntity.making(240, 0, false, false, true, false, false, why) == 240, "its peak as given");
        // a whole day's worth: about a third of its peak, one Generator's (40 FE/t) - the sun's height summed over a day
        double day = 0;
        for (int tick = 0; tick < 24_000; tick++) {
            day += SolarTroughBlockEntity.making(peak, tick * 360F / 24_000 - 180, false, false, true, false, false, why);
        }
        check(helper, Math.abs(day / 24_000 - 38) < 1.5, "a day's average about 38 FE/t: " + day / 24_000);
        helper.succeed();
    }

    /** Its trough at the sun's angle by day, held to its stops; at midnight upright, on its way back east. */
    static void turn(GameTestHelper helper) {
        float reach = SolarTroughBlockEntity.REACH;
        check(helper, SolarTroughBlockEntity.turn(0) == 0 && SolarTroughBlockEntity.turn(-40) == -40, "by day, at the sun");
        check(helper, SolarTroughBlockEntity.turn(-88) == -reach && SolarTroughBlockEntity.turn(88) == reach, "held to its stops near the horizon");
        check(helper, SolarTroughBlockEntity.turn(180) == 0, "midnight: upright, halfway back east");
        check(helper, Math.abs(SolarTroughBlockEntity.turn(-91) + reach) < 1.5F && Math.abs(SolarTroughBlockEntity.turn(91) - reach) < 1.5F,
                "it meets the dawn at its east stop, the dusk at its west");
        helper.succeed();
    }

    /**
     * Its mirror's tint, from the sky's colours as the game gives them: a clear noon's pale blue (its item's), grey in rain,
     * the glow at dusk, dark glass at night (never black); with no sun, the horizon's colour whatever the sky's.
     */
    static void mirror(GameTestHelper helper) {
        Vector3f plains = ARGB.vector3fFromRGB24(0x78A7FF), horizon = ARGB.vector3fFromRGB24(0xC0D8FF);
        // no glow (JOML's new Vector4f() is (0, 0, 0, 1): a black glow at its fullest)
        Vector4f none = new Vector4f(0, 0, 0, 0);
        int noon = SolarTroughBlockEntity.mirrorTint(0, false, plains, horizon, none);
        check(helper, near(noon, SolarTroughBlockEntity.CLEAR_NOON_TINT), "a clear noon in plains: its item's tint, " + Integer.toHexString(noon));
        check(helper, ARGB.blue(noon) > ARGB.red(noon) + 40, "a clear noon: sky blue");
        // rain: the sky toward grey and the horizon darker, as the game's weather takes them
        int rain = SolarTroughBlockEntity.mirrorTint(0, false, new Vector3f(0.40F, 0.45F, 0.54F), new Vector3f(0.38F, 0.42F, 0.6F), none);
        check(helper, spread(rain) < 30 && spread(rain) < spread(noon), "rain: grey, " + Integer.toHexString(rain));
        // dusk: the sun on the horizon, the sky and horizon dimming, the glow at its fullest (the game's at tick 12841)
        int dusk = SolarTroughBlockEntity.mirrorTint(92, false, new Vector3f(plains).mul(0.4F), new Vector3f(horizon).mul(0.49F),
                ARGB.vector4fFromARGB32(0xFFD75C33));
        check(helper, ARGB.red(dusk) > ARGB.blue(dusk) + 40, "dusk: the glow, " + Integer.toHexString(dusk));
        // night: a black sky, the horizon all but black (the game's night multipliers)
        int night = SolarTroughBlockEntity.mirrorTint(180, false, new Vector3f(), new Vector3f(horizon).mul(15 / 255F, 15 / 255F, 22 / 255F), none);
        check(helper, ARGB.red(night) >= 40 && ARGB.green(night) >= 40 && ARGB.blue(night) >= 60 && ARGB.blue(night) < 80,
                "night: dark glass, not black, " + Integer.toHexString(night));
        check(helper, SolarTroughBlockEntity.mirrorTint(-170, false, new Vector3f(), new Vector3f(), none) == night, "night: as dark as it goes");
        // no sun: the horizon's colour, the sky's not looked at
        Vector3f red = ARGB.vector3fFromRGB24(0xC08060);
        int nether = SolarTroughBlockEntity.mirrorTint(0, true, plains, red, none);
        check(helper, nether == SolarTroughBlockEntity.mirrorTint(0, true, new Vector3f(1, 1, 1), red, none) && ARGB.red(nether) > ARGB.blue(nether),
                "no sun: the horizon's colour, " + Integer.toHexString(nether));
        helper.succeed();
    }

    private static boolean near(int a, int b) {
        return Math.abs(ARGB.red(a) - ARGB.red(b)) <= 1 && Math.abs(ARGB.green(a) - ARGB.green(b)) <= 1 && Math.abs(ARGB.blue(a) - ARGB.blue(b)) <= 1;
    }

    /** How far a colour is from grey: its brightest channel less its darkest. */
    private static int spread(int color) {
        int r = ARGB.red(color), g = ARGB.green(color), b = ARGB.blue(color);
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    }

    /** The Nether and the End, their time standing still, have no sun for it; the Overworld has. */
    static void noSun(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        check(helper, SolarTroughBlockEntity.noSun(server.getLevel(Level.NETHER)) && SolarTroughBlockEntity.noSun(server.getLevel(Level.END)),
                "no sun in the Nether or the End");
        check(helper, !SolarTroughBlockEntity.noSun(server.getLevel(Level.OVERWORLD)), "the Overworld's sun");
        helper.succeed();
    }

    /** Nookworks' generatorOutput at 2, a trough makes twice its peak at noon; put back however the test ends. */
    static void generatorOutput(GameTestHelper helper) {
        double was = MachineTuning.factor(NookworksConfig.GENERATOR_OUTPUT);
        check(helper, SolarTroughBlockEntity.peak() == SolarTroughBlockEntity.PEAK || was != 1.0, "at the setting's default, its peak");
        NookworksConfig.GENERATOR_OUTPUT.set(2.0);
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {}

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                NookworksConfig.GENERATOR_OUTPUT.set(was);
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                NookworksConfig.GENERATOR_OUTPUT.set(was);
            }

            @Override
            public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {}
        });
        check(helper, SolarTroughBlockEntity.peak() == 2 * SolarTroughBlockEntity.PEAK, "twice at 2: " + SolarTroughBlockEntity.peak());
        helper.succeed();
    }

    /**
     * Its trough reaches over the blocks east and west of its own and over its top, a little into the block two over it;
     * never under it, north or south of it, or two blocks east or west.
     */
    static void cells(GameTestHelper helper) {
        List<String> cells = new ArrayList<>();
        for (int[] cell : TroughSweep.cells()) {
            cells.add(cell[0] + "," + cell[1]);
        }
        check(helper, cells.containsAll(List.of("-1,0", "1,0", "-1,1", "0,1", "1,1", "0,2")), "beside it and over it: " + cells);
        check(helper, TroughSweep.cells().stream().noneMatch(c -> c[1] < 0 || Math.abs(c[0]) > 1 || c[1] > 2), "no further: " + cells);
        helper.succeed();
    }

    /**
     * A block beside it, over it, or a little higher is in its way; one higher still (a roof), one north or south, a cable
     * under it, grass beside it, or another trough three blocks off are not; another trough two blocks east or west is,
     * their troughs wider than two blocks.
     */
    static void inTheWay(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, TecBlocks.SOLAR_TROUGH.get());
        helper.setBlock(at.below(), ModBlocks.ENERGY_CABLE.get());
        check(helper, !way(helper, at), "nothing in its way, a cable under it");
        for (BlockPos stone : List.of(at.east(), at.west(), at.above(), at.above().east(), at.above().west(), at.above(2))) {
            helper.setBlock(stone, Blocks.STONE);
            check(helper, way(helper, at), "in its way: stone at " + stone.subtract(at).toShortString());
            helper.setBlock(stone, Blocks.AIR);
        }
        for (BlockPos stone : List.of(at.above(3), at.north(), at.south(), at.north().above(), at.south().east())) {
            helper.setBlock(stone, Blocks.STONE);
            check(helper, !way(helper, at), "not in its way: stone at " + stone.subtract(at).toShortString());
            helper.setBlock(stone, Blocks.AIR);
        }
        helper.setBlock(at.east().below(), Blocks.GRASS_BLOCK);
        helper.setBlock(at.east(), Blocks.SHORT_GRASS);
        check(helper, !way(helper, at), "grass beside it is not in its way");
        helper.setBlock(at.east(), Blocks.AIR);
        helper.setBlock(at.east(2), TecBlocks.SOLAR_TROUGH.get());
        check(helper, way(helper, at) && way(helper, at.east(2)), "two troughs two blocks apart are in each other's way");
        helper.setBlock(at.east(2), Blocks.AIR);
        helper.setBlock(at.east(3), TecBlocks.SOLAR_TROUGH.get());
        // (the far one stands at the arena's edge, whatever is past it in its own way: this one asked alone)
        check(helper, !way(helper, at), "three apart, they are not");
        helper.succeed();
    }

    private static boolean way(GameTestHelper helper, BlockPos at) {
        return TroughSweep.inTheWay(helper.getLevel(), helper.absolutePos(at));
    }

    /** A machine beside it: it makes nothing, says so, and is not running (its engine not heard). */
    static void blocked(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, TecBlocks.SOLAR_TROUGH.get());
        helper.setBlock(at.east(), TecBlocks.ELECTRIC_SIFTER.get());
        SolarTroughBlockEntity trough = helper.getBlockEntity(at, SolarTroughBlockEntity.class);
        helper.runAfterDelay(25, () -> {
            check(helper, trough.making() == 0 && trough.sky() == Sky.BLOCKED, "nothing, and why: " + trough.sky());
            check(helper, !helper.getBlockState(at).getValue(MachineBlockEntity.RUNNING), "not running");
            List<Component> lines = new ArrayList<>();
            trough.readout(lines::add);
            check(helper, lines.size() == 1 && lines.get(0).getContents() instanceof TranslatableContents t
                    && t.getKey().equals("gui.nooktech.solar_trough.blocked"), "its readout says what is wrong: " + lines);
            helper.succeed();
        });
    }

    /**
     * Its trough is solid as it stands (the user, 2026-12-02: players walked through it): upright, its mirror over the
     * blocks beside it is stood on and its dish open; turned to its east stop, its east edge comes down beside it. In the
     * world, the game's own collision finds it over the block beside its own; with something in its way it is solid
     * upright, and with that gone, turned to the sun.
     */
    static void solid(GameTestHelper helper) {
        VoxelShape upright = SolarTroughBlock.solid(0), east = SolarTroughBlock.solid(-SolarTroughBlockEntity.REACH);
        check(helper, hits(upright, 8, 16.5), "upright: its foot over the axle");
        check(helper, hits(upright, 20.5, 19), "upright: its mirror over the block east of it");
        check(helper, hits(upright, -4.5, 19), "upright: its mirror over the block west of it");
        check(helper, !hits(upright, 2.5, 21) && !hits(upright, 13.5, 21), "upright: its dish open");
        check(helper, !hits(upright, 20.5, 4), "upright: nothing under its edge");
        check(helper, hits(east, 21, 2) && !hits(upright, 21, 2), "at its east stop: its east edge down beside it");
        check(helper, SolarTroughBlock.solid(-200) == east && SolarTroughBlock.solid(1.4F) == upright, "held to its stops, and to the nearest step");
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at.west(), Blocks.STONE);
        helper.setBlock(at, TecBlocks.SOLAR_TROUGH.get());
        SolarTroughBlockEntity trough = helper.getBlockEntity(at, SolarTroughBlockEntity.class);
        BlockPos pos = helper.absolutePos(at);
        Level level = helper.getLevel();
        check(helper, trough.solidTurn() == 0 && collision(helper, at) == upright, "something in its way: solid upright");
        AABB overEast = new AABB(pos.getX() + 1.05, pos.getY() + 1.0, pos.getZ() + 0.3, pos.getX() + 1.35, pos.getY() + 1.4, pos.getZ() + 0.7);
        AABB inDish = new AABB(pos.getX() + 0.1, pos.getY() + 1.25, pos.getZ() + 0.3, pos.getX() + 0.2, pos.getY() + 1.4, pos.getZ() + 0.7);
        check(helper, !level.noCollision(overEast), "the game's collision finds its mirror over the block east of it");
        check(helper, level.noCollision(inDish), "and its dish open");
        helper.setBlock(at.west(), Blocks.AIR);
        helper.runAfterDelay(12, () -> {
            float sun = SolarTroughBlockEntity.turn(SolarTroughBlockEntity.sunAngle(level, pos));
            check(helper, trough.solidTurn() == sun && collision(helper, at) == SolarTroughBlock.solid(sun),
                    "its way clear: solid turned to the sun, " + trough.solidTurn() + " for " + sun);
            helper.succeed();
        });
    }

    /** Whether {@code shape} has anything at ({@code x}, {@code y}) in pixels in its block, halfway along it. */
    private static boolean hits(VoxelShape shape, double x, double y) {
        return Shapes.joinIsNotEmpty(shape, Shapes.box((x - 0.1) / 16, (y - 0.1) / 16, 0.45, (x + 0.1) / 16, (y + 0.1) / 16, 0.55), BooleanOp.AND);
    }

    private static VoxelShape collision(GameTestHelper helper, BlockPos at) {
        return helper.getBlockState(at).getCollisionShape(helper.getLevel(), helper.absolutePos(at), CollisionContext.empty());
    }

    /** Under a roof clear of its trough it makes nothing, says why, and pushes the power it has into a machine under it. */
    static void roofed(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        shadowed(helper, List.of(at)).thenExecute(() -> {
            helper.setBlock(at.below(), TecBlocks.ELECTRIC_SIFTER.get());
            helper.setBlock(at, TecBlocks.SOLAR_TROUGH.get());
            helper.getBlockEntity(at, SolarTroughBlockEntity.class).energy().set(5_000);
        }).thenIdle(25).thenExecute(() -> {
            SolarTroughBlockEntity trough = helper.getBlockEntity(at, SolarTroughBlockEntity.class);
            check(helper, trough.making() == 0 && trough.sky() == Sky.ROOFED, "roofed: nothing, and why: " + trough.sky());
            ElectricSifterBlockEntity sifter = helper.getBlockEntity(at.below(), ElectricSifterBlockEntity.class);
            check(helper, sifter.energyStored() > 0 && trough.energy().getAmountAsLong() < 5_000,
                    "its power pushed into the machine under it: " + sifter.energyStored() + ", " + trough.energy().getAmountAsLong());
        }).thenSucceed();
    }
}

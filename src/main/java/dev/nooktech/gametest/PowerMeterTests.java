package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.ImageIO;

import com.google.gson.JsonObject;

import dev.nooktech.NookTech;
import dev.nooktech.advancement.TecStats;
import dev.nooktech.power.PowerMeterBlock;
import dev.nooktech.power.PowerMeterBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Power Meter's readout as its faces draw it (PowerMeterRenderer; its power is AutomationTests'): its top and bottom
 * reading turned to read the right way up from whichever side it is looked at from, and drawn smaller where that lays it
 * along the window's short side. And what passes through it counted to its owner.
 */
final class PowerMeterTests {
    static void register() {
        test("a_power_meter_turns_its_top_reading_to_the_eye", PowerMeterTests::topTurn);
        test("a_power_meter_counts_what_passes_through_to_its_owner", 100, PowerMeterTests::counted);
        test("power_through_meters_is_counted_in_mfe_with_the_rest_kept_exact", PowerMeterTests::inMfe);
    }

    /**
     * What passes through a meter is counted to its owner (TecStats#FE_METERED), a second's worth at a time: 200 FE a tick
     * put in for forty ticks, passed on into a second meter emptied each tick (of no owner, counting to no one), and once
     * the last of it is counted the owner has all of it, no more - under a whole MFE, kept for them, the figure still nought.
     */
    static void counted(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PowerMeterBlockEntity meter = meter(helper, pos);
        PowerMeterBlockEntity next = meter(helper, pos.east());
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        meter.setOwner(owner.getUUID());
        EnergyHandler in = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), Direction.WEST);
        check(helper, in != null, "it takes power at its in side");
        int total = 40 * 200;
        int[] put = {0};
        helper.onEachTick(() -> {
            if (put[0] < total) {
                try (Transaction tx = Transaction.openRoot()) {
                    put[0] += in.insert(200, tx);
                    tx.commit();
                }
            }
            next.energy().set(0);
        });
        helper.succeedWhen(() -> {
            check(helper, put[0] == total && meter.energyStored() == 0, "all of it put in and passed on: " + put[0] + ", " + meter.energyStored() + " left");
            long kept = TecStats.meteredRest(helper.getLevel().getServer(), owner.getUUID());
            int counted = TecStats.value(owner, TecStats.FE_METERED);
            check(helper, kept == total && counted == 0, "what passed kept for its owner, under an MFE: " + kept + " of " + total + ", " + counted + " MFE");
        });
    }

    /**
     * The figure in whole MFE, so another mod's generator does not fill it (an int of FE was full at 2.1 GFE): a player's
     * figure from before, in FE, turned into MFE when they join, the rest kept exact; FE owed from while they were away
     * then added in FE; what a meter passes after, counted on from what was kept. And its figure shown in MFE, GFE, TFE, PFE.
     */
    static void inMfe(GameTestHelper helper) {
        net.minecraft.server.MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        TecStats.meteredInFeForTest(player, 2_500_000);
        TecStats.owedMeteredFeForTest(server, player.getUUID(), 1_700_000);
        TecStats.joined(player);
        check(helper, TecStats.value(player, TecStats.FE_METERED) == 4 && TecStats.meteredRest(server, player.getUUID()) == 200_000,
                "2.5 MFE and 1.7 owed: four MFE, 0.2 kept: " + TecStats.value(player, TecStats.FE_METERED) + ", "
                        + TecStats.meteredRest(server, player.getUUID()));
        TecStats.joined(player);
        check(helper, TecStats.value(player, TecStats.FE_METERED) == 4, "turned once only: " + TecStats.value(player, TecStats.FE_METERED));
        TecStats.metered(helper.getLevel(), player.getUUID(), 800_000);
        check(helper, TecStats.value(player, TecStats.FE_METERED) == 5 && TecStats.meteredRest(server, player.getUUID()) == 0,
                "0.8 MFE more makes the fifth: " + TecStats.value(player, TecStats.FE_METERED));
        TecStats.metered(helper.getLevel(), player.getUUID(), 3_000_000_000_000L);
        check(helper, TecStats.value(player, TecStats.FE_METERED) == 3_000_005, "3 TFE at once counted whole: "
                + TecStats.value(player, TecStats.FE_METERED));
        String[][] shown = {{"0", "0 MFE"}, {"999", "999 MFE"}, {"1500", "1.50 GFE"}, {"2000000", "2.00 TFE"}, {"2147483647", "2.15 PFE"}};
        for (String[] each : shown) {
            String got = TecStats.METERED_FORMAT.format(Integer.parseInt(each[0]));
            check(helper, got.equals(each[1]), each[0] + " MFE shown as " + got + ", not " + each[1]);
        }
        // its figure says its unit, so its name says none (it read "... (FE)" beside "0 MFE": the check on a dedicated
        // server, 2026-12-05)
        for (String lang : java.util.List.of("en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br")) {
            com.google.gson.JsonObject texts = DataTests.read("/assets/nooktech/lang/" + lang + ".json");
            String name = texts == null || !texts.has("stat.nooktech.fe_metered") ? "" : texts.get("stat.nooktech.fe_metered").getAsString();
            check(helper, !name.isBlank() && !name.contains("FE"), lang + " names the statistic with no unit: " + name);
        }
        helper.succeed();
    }

    /** A meter at {@code pos} passing power east, whatever redstone says. */
    private static PowerMeterBlockEntity meter(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.POWER_METER.get().defaultBlockState().setValue(PowerMeterBlock.FACING, Direction.EAST));
        PowerMeterBlockEntity meter = helper.getBlockEntity(pos, PowerMeterBlockEntity.class);
        meter.setRedstoneMode(RedstoneMode.ALWAYS);
        return meter;
    }

    /**
     * Seen from the south its top reads as it stands; from the east, the north and the west a quarter, a half and three
     * quarters turned - by the side the eye is furthest off to, so it turns only across a diagonal. The top window is
     * the readout faces' window, wider than tall and laid as on them (the model turns neither face), long across a
     * south-facing meter's axis and turned with it: so on a meter whose axis runs east-west the turned reading runs along
     * the window's long side for an eye at its ends and its short side for one at its windows, and the other way about on
     * one whose axis runs north-south.
     */
    static void topTurn(GameTestHelper helper) {
        check(helper, PowerMeterBlock.topTurn(0.2, 3) == 0, "from the south, as it stands: " + PowerMeterBlock.topTurn(0.2, 3));
        check(helper, PowerMeterBlock.topTurn(3, -0.2) == 1, "from the east, a quarter turn: " + PowerMeterBlock.topTurn(3, -0.2));
        check(helper, PowerMeterBlock.topTurn(-0.2, -3) == 2, "from the north, a half turn: " + PowerMeterBlock.topTurn(-0.2, -3));
        check(helper, PowerMeterBlock.topTurn(-3, 0.2) == 3, "from the west, three quarters: " + PowerMeterBlock.topTurn(-3, 0.2));
        check(helper, PowerMeterBlock.topTurn(1.9, 2) == 0 && PowerMeterBlock.topTurn(2, 1.9) == 1
                && PowerMeterBlock.topTurn(-1.9, -2) == 2 && PowerMeterBlock.topTurn(-2, -1.9) == 3, "by the side the eye is furthest off to");

        BufferedImage window = texture("power_meter_side");
        check(helper, window != null, "no power_meter_side texture");
        int left = 16;
        int right = -1;
        int top = 16;
        int bottom = -1;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int argb = window.getRGB(x, y);
                int r = argb >> 16 & 0xFF;
                int b = argb & 0xFF;
                if ((argb >>> 24) > 0 && r - b > 60) { // its brass frame
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        check(helper, right - left > bottom - top, "the readout window is wider than tall: " + (right - left + 1) + " by " + (bottom - top + 1));
        JsonObject model = DataTests.read("/assets/nooktech/models/block/power_meter.json");
        JsonObject body = model.getAsJsonArray("elements").get(0).getAsJsonObject();
        check(helper, body.get("name").getAsString().equals("body"), "the model's first element is its body");
        JsonObject faces = body.getAsJsonObject("faces");
        for (String face : new String[] {"up", "down"}) {
            check(helper, faces.getAsJsonObject(face).get("texture").getAsString().equals("#window") && !faces.getAsJsonObject(face).has("rotation"),
                    "its " + face + " face wears the window as the readout faces do, not turned");
        }
        JsonObject variants = DataTests.read("/assets/nooktech/blockstates/power_meter.json").getAsJsonObject("variants");
        int east = variants.getAsJsonObject("facing=east").has("y") ? variants.getAsJsonObject("facing=east").get("y").getAsInt() : 0;
        check(helper, !variants.getAsJsonObject("facing=south").has("y") && east % 180 == 90,
                "the model stands facing south and is turned a quarter for one facing east: " + east);
        for (int turn = 0; turn < 4; turn++) {
            boolean even = turn % 2 == 0;
            check(helper, PowerMeterBlock.topRunsLong(Direction.Axis.Z, turn) == even && PowerMeterBlock.topRunsLong(Direction.Axis.X, turn) == !even,
                    "turned " + turn + ", along the long side on a north-south meter " + even + " and on an east-west one " + !even);
        }
        helper.succeed();
    }

    /** One of the mod's block textures, or null. */
    private static BufferedImage texture(String name) {
        try (InputStream in = PowerMeterTests.class.getResourceAsStream("/assets/" + NookTech.MODID + "/textures/block/" + name + ".png")) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException e) {
            return null;
        }
    }

    private PowerMeterTests() {}
}

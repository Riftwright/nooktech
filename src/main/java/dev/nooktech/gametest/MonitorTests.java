package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import javax.imageio.ImageIO;

import dev.nooktech.NookTech;
import dev.nooktech.advancement.TecTriggers;

import dev.nooktech.monitor.MonitorControllerBlock;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import dev.nooktech.monitor.MonitorLayout;
import dev.nooktech.monitor.MonitorPalette;
import dev.nooktech.monitor.MonitorScreenBlock;
import dev.nooktech.monitor.MonitorSettings;
import dev.nooktech.monitor.MonitorSymbols;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.photo.Photo;
import dev.nookworks.photo.Photos;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.photo.PhotoPrints;
import dev.nookworks.poster.Posters;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Monitor: which screen a controller drives (the largest rectangle up and to the left of the panel over it, at most 16
 * by 9, short of a gap, a panel turned away or another controller's corner), panels joining their neighbours' frames,
 * the screen on only with power for its panels (and a second's worth to come on again), the slideshow moving on, its
 * settings made sound and kept through a save, its photos taking only photos and dropped when it is broken, and its fire
 * sign a flame on its bar, never the water drop. And the quest book's judges of what it shows, for those near it: its
 * text, a record's sound, a screen 4 by 3 or more (its photos' are slideshow's, its stock page's StockTests').
 */
final class MonitorTests {
    /** The arena's wall of panels: facing north, so left (for one looking at it) is east, along +x. */
    private static final Direction FACING = Direction.NORTH;
    private static final BlockPos CONTROLLER = new BlockPos(1, 1, 4);

    static void register() {
        TecGameTests.test("monitor_rectangle_is_the_largest_up_and_left_and_capped", MonitorTests::largest);
        TecGameTests.test("monitor_finds_its_screen_in_the_world", MonitorTests::finds);
        TecGameTests.test("monitor_panels_join_and_frame_only_their_open_sides", MonitorTests::joins);
        // alone: it checks a Monitor with nothing up earns its players near nothing, which one showing photos beside it would
        TecGameTests.testAlone("monitor_is_on_only_with_power_for_its_panels", 80, MonitorTests::power);
        TecGameTests.test("monitor_slideshow_moves_on", 120, MonitorTests::slideshow);
        TecGameTests.test("monitor_settings_are_made_sound_and_kept_through_a_save", MonitorTests::settings);
        TecGameTests.test("monitor_takes_only_photos_and_drops_them_when_broken", 40, MonitorTests::photos);
        TecGameTests.test("monitor_fire_sign_is_a_flame_on_its_bar", MonitorTests::fireSign);
        TecGameTests.test("monitor_takes_a_photo_from_a_camera_unprinted", 40, MonitorTests::fromCamera);
        // alone: it checks a 4 x 2 screen earns its players near nothing of a big one, which a big one beside it would
        TecGameTests.testAlone("monitor_showing_text_earns_its_judge_and_a_big_screen_its_own", 80, MonitorTests::textAndBig);
        TecGameTests.test("monitor_showing_a_records_sound_earns_its_judge", 60, MonitorTests::sound);
        TecGameTests.test("monitor_showing_a_photo_taken_in_the_if_earns_its_owner_the_slideshow", 60, MonitorTests::ifSlideshow);
    }

    /**
     * The pack's challenge of a memory of the dead world: a Monitor showing a photo taken in Nookworks' If earns its owner
     * the quest book's judge (Photos#dimensionOf) - not one taken in the Overworld, nor one of before dimensions were kept.
     */
    static void ifSlideshow(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        int home = Photos.add(server, new Photo(new byte[Photo.BYTES], "tester", owner.getUUID(), 0, false,
                java.util.Optional.of(net.minecraft.world.level.Level.OVERWORLD)));
        int old = Photos.add(server, new Photo(new byte[Photo.BYTES], "tester", owner.getUUID(), 0, false));
        int there = Photos.add(server, new Photo(new byte[Photo.BYTES], "tester", owner.getUUID(), 0, false,
                java.util.Optional.of(dev.nookworks.ifworld.IfWorld.KEY)));
        wall(helper, 2, 1);
        MonitorControllerBlockEntity controller = controller(helper, true);
        controller.setOwner(owner.getUUID());
        controller.setItem(0, photo(home));
        controller.setItem(1, photo(old));
        helper.startSequence()
                .thenExecuteAfter(45, () -> {
                    check(helper, controller.isOn(), "on");
                    check(helper, !TecGameTests.earned(helper, owner, TecTriggers.IF_SLIDESHOW), "photos of home and of before: nothing");
                    controller.setItem(2, photo(there));
                })
                .thenWaitUntil(() -> check(helper, TecGameTests.earned(helper, owner, TecTriggers.IF_SLIDESHOW), "a photo of the If, shown at home"))
                .thenSucceed();
    }

    private static ItemStack photo(int number) {
        return Posters.item(PhotoPrints.id(number, Photo.SIZES.getFirst()));
    }

    /** A wall of {@code width} x {@code height} panels whose bottom-right corner is over the controller's place. */
    private static void wall(GameTestHelper helper, int width, int height) {
        for (int across = 0; across < width; across++) {
            for (int up = 0; up < height; up++) {
                TecGameTests.place(helper, MonitorLayout.panel(CONTROLLER, FACING, across, up),
                        TecBlocks.MONITOR_SCREEN.get().defaultBlockState().setValue(MonitorScreenBlock.FACING, FACING));
            }
        }
    }

    private static MonitorControllerBlockEntity controller(GameTestHelper helper, boolean powered) {
        helper.setBlock(CONTROLLER, TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, FACING));
        MonitorControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER, MonitorControllerBlockEntity.class);
        if (powered) {
            controller.energy().set(MonitorControllerBlockEntity.CAPACITY);
        }
        controller.rescanSoon();
        return controller;
    }

    private static MonitorLayout.Rect find(GameTestHelper helper) {
        return MonitorLayout.find(helper.getLevel(), helper.absolutePos(CONTROLLER), FACING);
    }

    /** The rule itself, on grids of any size: the cap, a gap, a missing corner, ties to the wider. */
    static void largest(GameTestHelper helper) {
        check(helper, MonitorLayout.largest((left, up) -> true).equals(new MonitorLayout.Rect(16, 9)), "a wall of panels gives at most 16 x 9");
        check(helper, MonitorLayout.largest((left, up) -> left < 5 && up < 3).equals(new MonitorLayout.Rect(5, 3)), "a 5 x 3 wall is 5 x 3");
        check(helper, MonitorLayout.largest((left, up) -> left < 20 && up < 2).equals(new MonitorLayout.Rect(16, 2)), "a long wall is cut at 16");
        check(helper, MonitorLayout.largest((left, up) -> left < 1 && up < 30).equals(new MonitorLayout.Rect(1, 9)), "a tall one at 9");
        check(helper, MonitorLayout.largest((left, up) -> false).isNone(), "no corner, no screen");
        check(helper, MonitorLayout.largest((left, up) -> !(left == 0 && up == 0)).isNone(), "a missing corner panel: no screen");
        // 5 x 3 with a hole two over in the middle row: 5 x 1 (5), 2 x 2 (4), 2 x 3 (6)
        MonitorLayout.Rect holed = MonitorLayout.largest((left, up) -> left < 5 && up < 3 && !(left == 2 && up == 1));
        check(helper, holed.equals(new MonitorLayout.Rect(2, 3)), "a hole keeps it to the largest whole rectangle: " + holed);
        // 4 x 1 or 2 x 2: the same size, the wider wins
        MonitorLayout.Rect tie = MonitorLayout.largest((left, up) -> up == 0 ? left < 4 : up == 1 && left < 2);
        check(helper, tie.equals(new MonitorLayout.Rect(4, 1)), "of two the same size, the wider: " + tie);
        helper.succeed();
    }

    /** In the world: the panels facing its way over it, a gap, a panel turned away, another controller's corner. */
    static void finds(GameTestHelper helper) {
        wall(helper, 4, 3);
        controller(helper, false);
        check(helper, find(helper).equals(new MonitorLayout.Rect(4, 3)), "a 4 x 3 wall over it: " + find(helper));
        // the top row's second panel taken away: 4 x 2 (8) beats 1 x 3 (3)
        helper.setBlock(MonitorLayout.panel(CONTROLLER, FACING, 1, 2), Blocks.AIR);
        check(helper, find(helper).equals(new MonitorLayout.Rect(4, 2)), "a gap in the top row: " + find(helper));
        // a panel turned the other way is no part of it
        helper.setBlock(MonitorLayout.panel(CONTROLLER, FACING, 3, 0),
                TecBlocks.MONITOR_SCREEN.get().defaultBlockState().setValue(MonitorScreenBlock.FACING, FACING.getOpposite()));
        check(helper, find(helper).equals(new MonitorLayout.Rect(3, 2)), "a panel facing away: " + find(helper));
        // another controller under the third panel of the bottom row: this one's screen stops short of it
        helper.setBlock(CONTROLLER.relative(MonitorLayout.left(FACING), 2),
                TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, FACING));
        check(helper, find(helper).equals(new MonitorLayout.Rect(2, 2)), "another controller's corner: " + find(helper));
        // no panel over it: no screen
        helper.setBlock(MonitorLayout.panel(CONTROLLER, FACING, 0, 0), Blocks.AIR);
        check(helper, find(helper).isNone(), "no corner panel: no screen");
        helper.succeed();
    }

    /** Each panel knows which sides another panel facing its way continues; left as one looking at it sees it (east, here). */
    static void joins(GameTestHelper helper) {
        wall(helper, 2, 2);
        BlockState corner = helper.getBlockState(MonitorLayout.panel(CONTROLLER, FACING, 0, 0));
        BlockState farTop = helper.getBlockState(MonitorLayout.panel(CONTROLLER, FACING, 1, 1));
        check(helper, corner.getValue(MonitorScreenBlock.LEFT) && corner.getValue(MonitorScreenBlock.UP) && !corner.getValue(MonitorScreenBlock.RIGHT)
                && !corner.getValue(MonitorScreenBlock.DOWN), "the bottom-right panel joins left and up: " + corner);
        check(helper, !farTop.getValue(MonitorScreenBlock.LEFT) && !farTop.getValue(MonitorScreenBlock.UP) && farTop.getValue(MonitorScreenBlock.RIGHT)
                && farTop.getValue(MonitorScreenBlock.DOWN), "the top-left panel joins right and down: " + farTop);
        check(helper, MonitorLayout.left(FACING) == Direction.EAST, "facing north, its left is east");
        helper.setBlock(MonitorLayout.panel(CONTROLLER, FACING, 1, 0), Blocks.AIR);
        BlockState after = helper.getBlockState(MonitorLayout.panel(CONTROLLER, FACING, 0, 0));
        check(helper, !after.getValue(MonitorScreenBlock.LEFT), "its neighbour gone, it frames that side: " + after);
        helper.succeed();
    }

    /** On with power for its panels, a panel's FE a tick each; dark without; a second's worth to come on again; redstone. */
    static void power(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, CONTROLLER);
        wall(helper, 3, 2);
        MonitorControllerBlockEntity controller = controller(helper, false);
        int cost = MonitorControllerBlockEntity.cost(6);
        check(helper, cost >= 1 && MonitorControllerBlockEntity.cost(1) >= 1 && MonitorControllerBlockEntity.cost(0) == 0, "a panel draws power");
        helper.runAfterDelay(3, () -> {
            check(helper, controller.rect().equals(new MonitorLayout.Rect(3, 2)), "it found its 3 x 2 screen: " + controller.rect());
            check(helper, !controller.isOn() && controller.state() == MonitorControllerBlockEntity.State.NO_POWER, "no power, no picture");
            // a little short of a second's worth: still dark
            controller.energy().set(cost * MonitorControllerBlockEntity.START_TICKS - 1);
        });
        helper.runAfterDelay(6, () -> {
            check(helper, !controller.isOn(), "less than a second's worth does not bring it on");
            controller.energy().set(cost * 40);
        });
        helper.runAfterDelay(9, () -> {
            check(helper, controller.isOn() && controller.state() == MonitorControllerBlockEntity.State.ON, "on with power");
            check(helper, !TecGameTests.earned(helper, near, TecTriggers.MONITOR_PHOTO), "on with no photo, it shows nothing: Now Showing not earned");
            int before = controller.energyStored();
            helper.runAfterDelay(5, () -> {
                int used = before - controller.energyStored();
                check(helper, used > 0 && used % cost == 0, "it draws " + cost + " FE a tick for its six panels: used " + used);
                check(helper, helper.getBlockState(CONTROLLER).getValue(dev.nookworks.machine.MachineBlockEntity.RUNNING), "its lamp is lit");
                controller.setRedstoneMode(RedstoneMode.NEVER);
                helper.runAfterDelay(2, () -> {
                    check(helper, !controller.isOn() && controller.state() == MonitorControllerBlockEntity.State.REDSTONE, "redstone stops it");
                    helper.succeed();
                });
            });
        });
    }

    /** With two photos, on, its photo up moves on after the interval (its shortest, two seconds), and round again. */
    static void slideshow(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, CONTROLLER);
        wall(helper, 2, 1);
        MonitorControllerBlockEntity controller = controller(helper, true);
        controller.setItem(0, photo(3));
        controller.setItem(4, photo(7));
        controller.setSettings(MonitorSettings.DEFAULT.withInterval(0));
        check(helper, controller.currentPhoto() == 3 && controller.currentSlot() == 0, "the first photo is up first");
        check(helper, java.util.Arrays.equals(controller.photos(), new int[] {3, 7}), "its photos, empty places left out");
        helper.succeedWhen(() -> {
            check(helper, controller.isOn(), "on");
            check(helper, controller.slide() == 1 && controller.currentPhoto() == 7 && controller.currentSlot() == 4, "the second photo up");
            check(helper, TecGameTests.earned(helper, near, TecTriggers.MONITOR_PHOTO), "its photos up earn Now Showing near it");
        });
    }

    /**
     * Text on its screen earns those near it the quest book's judge of the text page; on a screen 4 by 2 that is all, and
     * its third row of panels set up - 4 by 3 - the big screen's judge too.
     */
    static void textAndBig(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, CONTROLLER.north(2)); // before the screen, clear of its third row
        wall(helper, 4, 2);
        MonitorControllerBlockEntity controller = controller(helper, true);
        controller.setSettings(MonitorSettings.DEFAULT.withMode(MonitorSettings.TEXT).withLine(0, "EXIT"));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, controller.isOn() && TecGameTests.earned(helper, near, TecTriggers.MONITOR_TEXT),
                        "its text up earns the quest book's judge near it"))
                .thenExecute(() -> {
                    check(helper, controller.rect().equals(new MonitorLayout.Rect(4, 2)), "on a 4 x 2 screen: " + controller.rect());
                    check(helper, !TecGameTests.earned(helper, near, TecTriggers.MONITOR_BIG), "4 x 2 is no big screen");
                    wall(helper, 4, 3);
                    controller.rescanSoon();
                })
                .thenWaitUntil(() -> check(helper, controller.rect().equals(new MonitorLayout.Rect(4, 3))
                        && TecGameTests.earned(helper, near, TecTriggers.MONITOR_BIG), "4 x 3 earns the big screen's judge near it: " + controller.rect()))
                .thenSucceed();
    }

    /** Its Sound page, a record playing on a jukebox against the controller: the quest book's judge of it near it. */
    static void sound(GameTestHelper helper) {
        ServerPlayer near = ProgressTests.near(helper, CONTROLLER);
        wall(helper, 2, 2);
        MonitorControllerBlockEntity controller = controller(helper, true);
        controller.setSettings(MonitorSettings.DEFAULT.withMode(MonitorSettings.VISUALIZER));
        TecGameTests.place(helper, CONTROLLER.west(), Blocks.JUKEBOX.defaultBlockState());
        helper.getBlockEntity(CONTROLLER.west(), JukeboxBlockEntity.class).setTheItem(new ItemStack(Items.MUSIC_DISC_CAT));
        helper.succeedWhen(() -> {
            check(helper, controller.isOn() && controller.song().equals("minecraft:music_disc.cat"), "its record is shown: " + controller.song());
            check(helper, TecGameTests.earned(helper, near, TecTriggers.MONITOR_SOUND), "a record's sound up earns the quest book's judge near it");
        });
    }

    /** Settings from anywhere made sound; kept through a save; and what a client is told carries them. */
    static void settings(GameTestHelper helper) {
        MonitorSettings wild = new MonitorSettings(7, List.of("§cRed?\u0007", "x".repeat(100), "出口はこちら", "", "a fifth"), 99, -4, 40, 9, 77, -1,
                true);
        MonitorSettings sound = wild.sanitized();
        check(helper, sound.mode() == MonitorSettings.PHOTOS && sound.lines().size() == MonitorSettings.LINES, "mode and lines in range: " + sound);
        check(helper, sound.lines().get(0).equals("cRed?"), "no formatting code or control character: " + sound.lines().get(0));
        check(helper, sound.lines().get(1).length() == MonitorSettings.MAX_CHARS, "a line cut to " + MonitorSettings.MAX_CHARS);
        check(helper, sound.lines().get(2).equals("出口はこちら"), "Japanese kept");
        check(helper, sound.textColour() == MonitorPalette.WHITE && sound.backColour() == MonitorPalette.WHITE && sound.size() == MonitorSettings.MAX_SIZE
                && sound.align() == MonitorSettings.RIGHT && sound.symbol() == MonitorSymbols.NONE && sound.interval() == 0, "numbers in range: " + sound);
        check(helper, MonitorSettings.DEFAULT.withLine(0, "A").withLine(2, "C").shownLines().equals(List.of("A", "", "C")),
                "the lines shown run to the last written, blanks between kept");

        wall(helper, 2, 2);
        MonitorControllerBlockEntity controller = controller(helper, true);
        MonitorSettings set = MonitorSettings.DEFAULT.withMode(MonitorSettings.TEXT).withLine(0, "非常口").withLine(1, "EXIT").withTextColour(9)
                .withBackColour(3).withSize(5).withAlign(MonitorSettings.LEFT).withSymbol(4).withInterval(6).withFill(true);
        controller.setSettings(set);
        controller.setItem(2, photo(11));
        MonitorControllerBlockEntity loaded = SaveTests.reload(helper, CONTROLLER, MonitorControllerBlockEntity.class);
        check(helper, loaded.settings().equals(set), "its settings come back as set: " + loaded.settings());
        check(helper, MonitorControllerBlockEntity.photoOf(loaded.getItem(2)) == 11, "its photo comes back in its place");
        CompoundTag update = loaded.getUpdateTag(helper.getLevel().registryAccess());
        check(helper, update.contains("monitor") && update.contains("shown_photos") && update.contains("screen_width") && update.contains("on"),
                "a client is told what it draws with: " + update);
        helper.succeed();
    }

    /** Only a printed photo goes in, one to a place; broken, it drops them (and its own item, by its loot table). */
    static void photos(GameTestHelper helper) {
        MonitorControllerBlockEntity controller = controller(helper, false);
        check(helper, controller.canPlaceItem(0, photo(5)), "a photo goes in");
        check(helper, !controller.canPlaceItem(0, new ItemStack(Items.DIRT)), "dirt does not");
        check(helper, !controller.canPlaceItem(0, Posters.item(Identifier.fromNamespaceAndPath("nookworks", "potato"))), "a poster of a design does not");
        check(helper, !controller.canPlaceItem(0, new ItemStack(ModItems.POSTER.get())), "a blank poster does not");
        check(helper, controller.getMaxStackSize() == 1, "one to a place");
        controller.setItem(0, photo(5));
        controller.setItem(1, photo(6));
        controller.setItem(8, photo(9));
        check(helper, controller.firstEmptySlot() == 2, "the first empty place");
        helper.destroyBlock(CONTROLLER);
        helper.runAfterDelay(2, () -> {
            int lying = TecGameTests.lying(helper, CONTROLLER, ModItems.POSTER.get(), true);
            check(helper, lying == 3, "its three photos lie where it stood: " + lying);
            helper.succeed();
        });
    }

    /**
     * A photo in a camera the player carries goes on the screen as it is: in the first empty place, as a screen copy,
     * marked printed (shown to all, kept when the camera lets it go); once only; not one in no camera they carry; and when
     * the controller is broken the copy goes with it, while a print in it drops.
     */
    static void fromCamera(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        var server = helper.getLevel().getServer();
        int taken = Photos.add(server, new Photo(new byte[Photo.BYTES], "tester", player.getUUID(), 0, false));
        int other = Photos.add(server, new Photo(new byte[Photo.BYTES], "tester", player.getUUID(), 0, false));
        try {
            ItemStack camera = new ItemStack(ModItems.CAMERA.get());
            camera.set(ModDataComponents.CAMERA_PHOTOS.get(), List.of(taken));
            player.getInventory().add(camera);
            check(helper, MonitorControllerBlockEntity.cameraPhotos(player).equals(List.of(taken)), "the camera's photos are listed");
            MonitorControllerBlockEntity controller = controller(helper, false);
            controller.setItem(0, photo(5));
            check(helper, controller.takeFromCamera(player, taken), "a photo in the camera goes on the screen");
            ItemStack copy = controller.getItem(1);
            check(helper, MonitorControllerBlockEntity.isScreenCopy(copy) && MonitorControllerBlockEntity.photoOf(copy) == taken,
                    "into the first empty place, a screen copy of it: " + copy);
            check(helper, Photos.get(server, taken).printed(), "marked printed: shown to whoever sees the screen");
            check(helper, !controller.takeFromCamera(player, taken), "not twice");
            check(helper, !controller.takeFromCamera(player, other), "not a photo in no camera they carry");
            check(helper, !controller.canPlaceItem(2, copy), "nor is a copy put in by hand");
            helper.destroyBlock(CONTROLLER);
            helper.runAfterDelay(2, () -> {
                int lying = TecGameTests.lying(helper, CONTROLLER, ModItems.POSTER.get(), true);
                check(helper, lying == 1, "only the print drops, the copy goes with it: " + lying);
                Photos.remove(server, taken);
                Photos.remove(server, other);
                helper.succeed();
            });
        } catch (RuntimeException e) {
            Photos.remove(server, taken);
            Photos.remove(server, other);
            throw e;
        }
    }

    /**
     * The fire sign (textures/monitor/symbols.png, tools/textures/gen_tec_monitor.py) is a flame over a bar, as ISO 7010's
     * stands: not its own mirror image, as the drop of water is (the two were one teardrop, told apart only by a hole),
     * and over a clear row a bar at least half the cell wide under it, which the drop has not.
     */
    static void fireSign(GameTestHelper helper) {
        BufferedImage sheet;
        try (InputStream in = MonitorTests.class.getResourceAsStream("/assets/" + NookTech.MODID + "/textures/monitor/symbols.png")) {
            check(helper, in != null, "the signs' sheet should be in the mod");
            sheet = ImageIO.read(in);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        boolean[][] fire = cell(sheet, MonitorSymbols.NAMES.indexOf("fire"));
        boolean[][] water = cell(sheet, MonitorSymbols.NAMES.indexOf("water"));
        check(helper, mirrored(fire) < 0.8F, "the fire sign should lean, not mirror itself: " + mirrored(fire));
        check(helper, mirrored(water) > 0.85F, "the drop of water mirrors itself: " + mirrored(water));
        check(helper, bar(fire), "the fire sign should stand on a bar");
        check(helper, !bar(water), "the drop of water has no bar");
        helper.succeed();
    }

    /** Sign {@code index}'s cell: where it is drawn (more than half opaque). */
    private static boolean[][] cell(BufferedImage sheet, int index) {
        int side = MonitorSymbols.CELL * sheet.getWidth() / MonitorSymbols.SHEET;
        int u = MonitorSymbols.u(index) * side / MonitorSymbols.CELL;
        int v = MonitorSymbols.v(index) * side / MonitorSymbols.CELL;
        boolean[][] on = new boolean[side][side];
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                on[y][x] = (sheet.getRGB(u + x, v + y) >>> 24) >= 128;
            }
        }
        return on;
    }

    /** How much of a sign its mirror image covers: what both cover over what either does. */
    private static float mirrored(boolean[][] on) {
        int both = 0;
        int either = 0;
        for (boolean[] row : on) {
            for (int x = 0; x < row.length; x++) {
                both += row[x] && row[row.length - 1 - x] ? 1 : 0;
                either += row[x] || row[row.length - 1 - x] ? 1 : 0;
            }
        }
        return either == 0 ? 1.0F : (float) both / either;
    }

    /** Whether its lowest drawn row is half the cell wide or more, with a clear row over it before the rest of it. */
    private static boolean bar(boolean[][] on) {
        int side = on.length;
        int foot = side - 1;
        while (foot > 0 && count(on[foot]) == 0) {
            foot--;
        }
        if (count(on[foot]) < side / 2) {
            return false;
        }
        int top = foot;
        while (top > 0 && count(on[top - 1]) >= side / 2) {
            top--;
        }
        if (top == 0 || count(on[top - 1]) * 4 >= count(on[top])) {
            return false;
        }
        for (int y = top - 1; y >= 0; y--) {
            if (count(on[y]) > 0) {
                return true; // the sign above it
            }
        }
        return false;
    }

    private static int count(boolean[] row) {
        int n = 0;
        for (boolean b : row) {
            n += b ? 1 : 0;
        }
        return n;
    }

    private MonitorTests() {}
}

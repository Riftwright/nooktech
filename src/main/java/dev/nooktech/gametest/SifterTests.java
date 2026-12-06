package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.NookTech;
import dev.nooktech.advancement.TecStats;
import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.sifter.ElectricSifterBlock;
import dev.nooktech.sifter.ElectricSifterBlock.Heap;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nookworks.NookworksConfig;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

/** The Electric Sifter: Nookworks' sifting on power, four times the Sifter's pace, the mesh at full pace, faster with a gear. */
final class SifterTests {
    static void register() {
        test("electric_sifter_sifts_gravel_into_the_chest_below", 400, SifterTests::sifts);
        test("a_gear_has_the_electric_sifter_sift_faster", SifterTests::faster);
        test("electric_sifter_sifts_four_times_as_fast_as_the_sifter_mesh_or_none", SifterTests::pace);
        test("a_velarium_gear_has_the_electric_sifter_sift_blocks_a_tick", 40, SifterTests::severalATick);
        test("electric_sifter_idles_without_power", SifterTests::noPower);
        test("results_top_up_their_stacks_and_wait_a_beat_for_room_below", 40, SifterTests::outputs);
        test("results_dropped_out_mark_the_machine_for_saving", SifterTests::droppedSaved);
        test("results_wait_in_a_machine_walled_in_under_and_over", 400, SifterTests::walledIn);
        test("a_chest_under_the_electric_sifter_stays_shut_as_under_any_solid_block", SifterTests::chestShut);
        test("electric_sifter_heaps_its_tray_with_what_waits_in_it", SifterTests::heaps);
        test("electric_sifter_tints_the_fines_on_its_front_as_its_heap", SifterTests::fines);
        test("electric_sifter_reads_its_mesh_and_gear_in_jade", SifterTests::jade);
        test("electric_sifter_shakes_its_tray_on_the_cabinets_springs", SifterTests::trayShakes);
    }

    /**
     * The fines on its front (an overlay in greys, tint index 0 of its model: client/SifterTint) are tinted by its HEAP
     * alone, each heap its own colour - the lit tone its tray's own texture shows - and gravel's with nothing heaped, so
     * the bay under the tray shows what the tray holds; its item shows them gravel's, gravel heaped on its tray too. The
     * overlay is one mound and the grains falling to it - each row a single unbroken run, the heap off the front's
     * middle - never specks side by side over a bar (they read as a face). They are a part of their own (its model
     * electric_sifter_fines, not the cabinet's), there whichever way it faces while its tray holds something or it runs,
     * and not on an idle, empty sifter (a grain falling onto a heap under a dark lamp and a bare mesh said it was
     * pouring); its item draws them.
     */
    static void fines(GameTestHelper helper) {
        BlockState plain = TecBlocks.ELECTRIC_SIFTER.get().defaultBlockState();
        Set<Integer> colours = new HashSet<>();
        for (Heap heap : Heap.values()) {
            int colour = ElectricSifterBlock.finesColour(plain.setValue(ElectricSifterBlock.HEAP, heap));
            check(helper, colour == heap.fines() && (colour >>> 24) == 0xFF, heap + "'s fines are its own opaque colour: "
                    + Integer.toHexString(colour));
            if (heap != Heap.NONE) {
                check(helper, colours.add(colour), heap + "'s fines are a colour of their own: " + Integer.toHexString(colour));
                String tray = "/assets/" + NookTech.MODID + "/textures/block/electric_sifter_tray_" + heap.getSerializedName() + ".png";
                check(helper, shows(tray, colour), heap + "'s fines are a colour its tray shows (" + tray + "): " + Integer.toHexString(colour));
            }
        }
        check(helper, Heap.NONE.fines() == Heap.GRAVEL.fines(), "with nothing heaped, its fines are gravel's");

        BlockPos pos = new BlockPos(3, 2, 3);
        ElectricSifterBlockEntity sifter = sifter(helper, pos, false);
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.RED_SAND, 4));
        ElectricSifterBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), sifter);
        check(helper, ElectricSifterBlock.finesColour(helper.getBlockState(pos)) == Heap.RED_SAND.fines(),
                "red sand in, its fines are red sand's");
        sifter.setItem(ElectricSifterBlockEntity.INPUT, ItemStack.EMPTY);
        ElectricSifterBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), sifter);
        check(helper, ElectricSifterBlock.finesColour(helper.getBlockState(pos)) == Heap.GRAVEL.fines(), "emptied, gravel's again");

        // their own model draws them tinted, over the front's chute (the cabinet's model draws none), and the item tints
        // them gravel's
        check(helper, !drawsFines(DataTests.read("/assets/" + NookTech.MODID + "/models/block/electric_sifter.json")),
                "the cabinet's own model draws no fines: they come and go as a part of their own");
        JsonObject finesModel = DataTests.read("/assets/" + NookTech.MODID + "/models/block/electric_sifter_fines.json");
        check(helper, finesModel != null && drawsFines(finesModel), "electric_sifter_fines draws the fines over its front tinted (tint index 0)");
        check(helper, drawsFines(DataTests.read("/assets/" + NookTech.MODID + "/models/block/electric_sifter_item.json")),
                "its item draws the fines over its front, tinted");
        // the part is there, turned with the cabinet, while the tray holds something or it runs, and only then
        JsonArray parts = DataTests.read("/assets/" + NookTech.MODID + "/blockstates/electric_sifter.json").getAsJsonArray("multipart");
        String cabinet = NookTech.MODID + ":block/electric_sifter";
        String fines = NookTech.MODID + ":block/electric_sifter_fines";
        for (BlockState state : TecBlocks.ELECTRIC_SIFTER.get().getStateDefinition().getPossibleStates()) {
            boolean expected = state.getValue(ElectricSifterBlock.HEAP) != Heap.NONE || state.getValue(MachineBlockEntity.RUNNING);
            int shown = 0;
            int turn = Integer.MIN_VALUE;
            int finesTurn = Integer.MIN_VALUE;
            for (JsonElement e : parts) {
                JsonObject part = e.getAsJsonObject();
                if (part.has("when") && !applies(part.getAsJsonObject("when"), state)) {
                    continue;
                }
                JsonObject apply = part.getAsJsonObject("apply");
                int y = apply.has("y") ? apply.get("y").getAsInt() : 0;
                String model = apply.get("model").getAsString();
                if (model.equals(cabinet)) {
                    turn = y;
                } else if (model.equals(fines)) {
                    shown++;
                    finesTurn = y;
                }
            }
            check(helper, shown == (expected ? 1 : 0), state + ": its fines " + (expected ? "shown once" : "not shown") + ", not " + shown + " times");
            check(helper, !expected || finesTurn == turn, state + ": its fines turned with the cabinet (" + finesTurn + ", not " + turn + ")");
        }
        JsonObject item = DataTests.read("/assets/" + NookTech.MODID + "/items/electric_sifter.json");
        int itemTint = item.getAsJsonObject("model").getAsJsonArray("tints").get(0).getAsJsonObject().get("value").getAsInt();
        check(helper, (itemTint & 0xFFFFFF) == (Heap.GRAVEL.fines() & 0xFFFFFF), "its item's fines are gravel's: " + Integer.toHexString(itemTint));
        JsonObject itemModel = DataTests.read("/assets/" + NookTech.MODID + "/models/block/electric_sifter_item.json");
        boolean gravelTray = false;
        boolean emptyTray = false;
        for (var texture : itemModel.getAsJsonObject("textures").entrySet()) {
            gravelTray |= texture.getValue().getAsString().equals(NookTech.MODID + ":block/electric_sifter_tray_gravel");
            emptyTray |= texture.getValue().getAsString().equals(NookTech.MODID + ":block/electric_sifter_tray");
        }
        check(helper, gravelTray && !emptyTray, "its item's tray shows gravel heaped, as its fines are gravel's (not the empty mesh)");

        BufferedImage overlay = image("/assets/" + NookTech.MODID + "/textures/block/electric_sifter_front_fines.png");
        check(helper, overlay != null, "its fines overlay is there");
        int heapRow = -1;
        int heapMiddle2 = 0;
        for (int y = 0; y < overlay.getHeight(); y++) {
            int first = -1;
            int last = -1;
            int count = 0;
            for (int x = 0; x < overlay.getWidth(); x++) {
                if ((overlay.getRGB(x, y) >>> 24) != 0) {
                    first = first < 0 ? x : first;
                    last = x;
                    count++;
                }
            }
            if (count > 0) {
                check(helper, last - first + 1 == count, "row " + y + " of its fines is one unbroken run, not specks side by side");
                heapRow = y;
                heapMiddle2 = first + last;
            }
        }
        check(helper, heapRow >= 0 && heapMiddle2 != overlay.getWidth() - 1, "its heap lies off the front's middle, a lopsided mound");
        helper.succeed();
    }

    /** Whether {@code model} has a face to the south drawing the fines overlay, tinted with tint index 0. */
    private static boolean drawsFines(JsonObject model) {
        if (model == null || !model.has("elements")) {
            return false;
        }
        for (JsonElement e : model.getAsJsonArray("elements")) {
            JsonObject south = e.getAsJsonObject().getAsJsonObject("faces").getAsJsonObject("south");
            if (south != null && south.has("tintindex") && south.get("tintindex").getAsInt() == 0) {
                JsonElement texture = model.getAsJsonObject("textures").get(south.get("texture").getAsString().substring(1));
                if (texture != null && texture.getAsString().equals(NookTech.MODID + ":block/electric_sifter_front_fines")) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Whether a multipart blockstate's {@code when} holds for {@code state}, as the game reads it: each property one of
     * its values ("a|b"), an "OR" any of its conditions, an "AND" all of them.
     */
    private static boolean applies(JsonObject when, BlockState state) {
        if (when.has("OR") || when.has("AND")) {
            boolean or = when.has("OR");
            for (JsonElement e : when.getAsJsonArray(or ? "OR" : "AND")) {
                if (applies(e.getAsJsonObject(), state) == or) {
                    return or;
                }
            }
            return !or;
        }
        for (var condition : when.entrySet()) {
            Property<?> property = state.getBlock().getStateDefinition().getProperty(condition.getKey());
            if (property == null || !Set.of(condition.getValue().getAsString().split("\\|")).contains(valueName(state, property))) {
                return false;
            }
        }
        return true;
    }

    private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    /** The texture at {@code path} in the mod's resources, or null. */
    private static BufferedImage image(String path) {
        try (InputStream in = SifterTests.class.getResourceAsStream(path)) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException e) {
            return null;
        }
    }

    /** Whether the texture at {@code path} in the mod's resources has a pixel of {@code colour} (its alpha ignored). */
    private static boolean shows(String path, int colour) {
        try (InputStream in = SifterTests.class.getResourceAsStream(path)) {
            if (in == null) {
                return false;
            }
            BufferedImage image = ImageIO.read(in);
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if ((image.getRGB(x, y) & 0xFFFFFF) == (colour & 0xFFFFFF)) {
                        return true;
                    }
                }
            }
            return false;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Its tray shows heaped what waits in its input, in that block's own colours (a model a heap: tools/gen_models.py):
     * vanilla's siftable blocks and Nookworks' own, coarse and rooted dirt as dirt, crude salt as salt; nothing in, bare.
     */
    static void heaps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ElectricSifterBlockEntity sifter = sifter(helper, pos, false);
        Object[][] cases = {{Items.GRAVEL, Heap.GRAVEL}, {Items.SAND, Heap.SAND}, {Items.RED_SAND, Heap.RED_SAND}, {Items.DIRT, Heap.DIRT},
                {Items.COARSE_DIRT, Heap.DIRT}, {Items.ROOTED_DIRT, Heap.DIRT}, {Items.MUD, Heap.MUD}, {Items.SOUL_SAND, Heap.SOUL_SAND},
                {ModItems.DEEPSLATE_GRAVEL.get(), Heap.DEEPSLATE_GRAVEL}, {ModItems.NETHER_GRIT.get(), Heap.NETHER_GRIT},
                {ModItems.END_GRAVEL.get(), Heap.END_GRAVEL}, {ModItems.CRUDE_SALT.get(), Heap.SALT}};
        for (Object[] c : cases) {
            sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack((Item) c[0], 4));
            ElectricSifterBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), sifter);
            Heap shown = helper.getBlockState(pos).getValue(ElectricSifterBlock.HEAP);
            check(helper, shown == c[1], c[0] + " in, its tray shows " + c[1] + ": " + shown);
        }
        sifter.setItem(ElectricSifterBlockEntity.INPUT, ItemStack.EMPTY);
        ElectricSifterBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), sifter);
        check(helper, helper.getBlockState(pos).getValue(ElectricSifterBlock.HEAP) == Heap.NONE, "emptied, its tray is bare");
        helper.succeed();
    }

    /**
     * A chest under it stays shut, as under any solid block (the user, 2026-10-26: its lower body looks solid, unlike
     * Nookworks' airy Sifter, under which one opens).
     */
    static void chestShut(GameTestHelper helper) {
        BlockPos chest = new BlockPos(1, 1, 1);
        sifter(helper, chest.above(), false);
        check(helper, ChestBlock.isChestBlockedAt(helper.getLevel(), helper.absolutePos(chest)), "a chest under the Electric Sifter stays shut");
        helper.succeed();
    }

    /** Jade says what is fitted in it, the mesh and then the gear, as its other geared machines say their gear; nothing fitted, nothing. */
    static void jade(GameTestHelper helper) {
        ElectricSifterBlockEntity sifter = sifter(helper, new BlockPos(2, 2, 2), false);
        check(helper, fitted(sifter).isEmpty(), "nothing fitted, nothing said: " + fitted(sifter));
        sifter.setItem(ElectricSifterBlockEntity.MESH, new ItemStack(ModItems.BRASS_MESH.get()));
        sifter.setItem(ElectricSifterBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        List<Object> said = fitted(sifter);
        check(helper, said.size() == 2 && said.get(0) instanceof Component mesh && mesh.getString().equals(new ItemStack(ModItems.BRASS_MESH.get())
                .getHoverName().getString()) && said.get(1) instanceof Component gear && gear.getString().equals(new ItemStack(
                ModItems.GOLD_SORTER_GEAR.get()).getHoverName().getString()), "its mesh, then its gear: " + said);
        helper.succeed();
    }

    /** What its Jade lines say is fitted in it, in order. */
    private static List<Object> fitted(ElectricSifterBlockEntity sifter) {
        List<Object> said = new ArrayList<>();
        sifter.readout(line -> {
            if (line.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals("gui.nooktech.jade.fitted")) {
                said.add(translatable.getArgs()[0]);
            }
        });
        return said;
    }

    private static ElectricSifterBlockEntity sifter(GameTestHelper helper, BlockPos pos, boolean powered) {
        helper.setBlock(pos, TecBlocks.ELECTRIC_SIFTER.get());
        helper.setBlock(pos.below(), Blocks.CHEST);
        ElectricSifterBlockEntity sifter = helper.getBlockEntity(pos, ElectricSifterBlockEntity.class);
        if (powered) {
            sifter.energy().set((int) sifter.energy().getCapacityAsLong());
        }
        return sifter;
    }

    static void sifts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ElectricSifterBlockEntity sifter = sifter(helper, pos, true);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        sifter.setOwner(owner.getUUID());
        // a block of gravel gives nothing about three times in ten (Nookworks' sifting table): two gave nothing about once
        // in twelve runs, and a dozen all nothing next to never
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 12));
        helper.succeedWhen(() -> {
            check(helper, sifter.getItem(ElectricSifterBlockEntity.INPUT).isEmpty(), "all the gravel should be sifted");
            check(helper, !helper.getBlockEntity(pos.below(), ChestBlockEntity.class).isEmpty() || !sifter.isEmpty(),
                    "and what they gave should be in the chest below or waiting in the sifter");
            // each block sifted counts to its owner, whatever it gave
            check(helper, TecStats.value(owner, TecStats.ITEMS_SIFTED) == 12, "twelve siftings counted: " + TecStats.value(owner, TecStats.ITEMS_SIFTED));
            // and told to Nookworks as its own Sifter's jobs are (MachineJobs#done): twelve jobs of the Electric Sifter
            int jobs = owner.getStats().getValue(dev.nookworks.registry.ModStats.MACHINE_JOBS.get(), TecBlocks.ELECTRIC_SIFTER.get());
            check(helper, jobs == 12, "twelve jobs told to Nookworks: " + jobs);
        });
    }

    static void faster(GameTestHelper helper) {
        ElectricSifterBlockEntity sifter = sifter(helper, new BlockPos(3, 2, 3), true);
        double plain = sifter.blocksPerTick();
        sifter.setItem(ElectricSifterBlockEntity.GEAR, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, Math.abs(sifter.blocksPerTick() - plain * 4) < 1e-9, "a diamond gear should sift four times as fast: "
                + sifter.blocksPerTick() + " blocks a tick, against " + plain);
        check(helper, Math.abs(sifter.energyPerTick() - 20 * 5.6) < 0.01, "at 5.6 times the power: " + sifter.energyPerTick());
        helper.succeed();
    }

    /**
     * With no gear it sifts four times as fast as Nookworks' Sifter (whose block takes the server's sifterTicks), which
     * sifts for nothing: power buys pace. The Brass Mesh does not slow it, as it slows the Sifter.
     */
    static void pace(GameTestHelper helper) {
        ElectricSifterBlockEntity sifter = sifter(helper, new BlockPos(3, 2, 3), true);
        int sifterTicks = NookworksConfig.SIFTER_TICKS.getAsInt();
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL));
        check(helper, sifter.ticksPerBlock() == Math.max(1, Math.round(sifterTicks / 4.0F)),
                "a block in a quarter of the Sifter's " + sifterTicks + " ticks: " + sifter.ticksPerBlock());
        int plain = sifter.ticksPerBlock();
        sifter.setItem(ElectricSifterBlockEntity.MESH, new ItemStack(ModItems.BRASS_MESH.get()));
        check(helper, sifter.ticksPerBlock() == plain && sifter.guiProgressMax() == ElectricSifterBlockEntity.job(),
                "through the mesh at full pace: " + sifter.ticksPerBlock());
        helper.succeed();
    }

    /** Past a block a tick, a fast gear sifts several in one, so the gears over diamond still count. */
    static void severalATick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ElectricSifterBlockEntity sifter = sifter(helper, pos, true);
        sifter.setItem(ElectricSifterBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        check(helper, sifter.blocksPerTick() > 3, "over three blocks a tick: " + sifter.blocksPerTick());
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 64));
        helper.runAfterDelay(5, () -> {
            int sifted = 64 - sifter.getItem(ElectricSifterBlockEntity.INPUT).getCount();
            check(helper, sifted >= 12, "in five ticks it should have sifted a dozen or more: " + sifted);
            helper.succeed();
        });
    }

    static void noPower(GameTestHelper helper) {
        ElectricSifterBlockEntity sifter = sifter(helper, new BlockPos(3, 2, 3), false);
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 1));
        helper.runAfterDelay(60, () -> {
            check(helper, sifter.getItem(ElectricSifterBlockEntity.INPUT).getCount() == 1, "no power, no sifting");
            helper.succeed();
        });
    }

    /**
     * A machine's results (OutputBuffer, the Electric Sifter's, Fishing Machine's and Enchanter's) top up a stack of the
     * same before taking an empty slot; with the chest below full they wait, tried again a hopper's beat later rather
     * than every tick, and go down once there is room.
     */
    static void outputs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos.below(), Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
        for (int s = 0; s < chest.getContainerSize(); s++) {
            chest.setItem(s, new ItemStack(Items.STONE, 64));
        }
        NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
        OutputBuffer output = new OutputBuffer(items, 0, 3);
        output.store(new ItemStack(Items.COBBLESTONE, 10));
        output.store(new ItemStack(Items.DIRT, 5));
        output.store(new ItemStack(Items.COBBLESTONE, 60));
        check(helper, items.get(0).getCount() == 64 && items.get(2).is(Items.COBBLESTONE) && items.get(2).getCount() == 6,
                "cobblestone should top up its own stack before taking an empty slot: " + items);
        BlockPos at = helper.absolutePos(pos);
        output.flush(helper.getLevel(), at);
        check(helper, items.get(0).getCount() == 64, "a full chest below takes nothing");
        chest.clearContent();
        output.flush(helper.getLevel(), at);
        check(helper, items.get(0).getCount() == 64, "the next try waits a beat, not the next tick");
        helper.runAfterDelay(OutputBuffer.BEAT, () -> {
            output.flush(helper.getLevel(), at);
            check(helper, items.get(0).isEmpty() && items.get(1).isEmpty() && items.get(2).isEmpty(), "a beat on, all goes down: " + items);
            check(helper, TecGameTests.countIn(chest, Items.COBBLESTONE) == 70 && TecGameTests.countIn(chest, Items.DIRT) == 5,
                    "into the chest below");
            helper.succeed();
        });
    }

    /**
     * Results dropped out of a machine (nothing below it) mark its chunk to be saved again: with nothing else marking it, a
     * save kept the slots as they were before, and a reload gave them back beside what had been dropped.
     */
    static void droppedSaved(GameTestHelper helper) {
        NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
        OutputBuffer output = new OutputBuffer(items, 0, 1);
        output.store(new ItemStack(Items.COBBLESTONE, 5));
        BlockPos at = helper.absolutePos(new BlockPos(3, 3, 3));
        var chunk = helper.getLevel().getChunkAt(at);
        chunk.tryMarkSaved();
        output.flush(helper.getLevel(), at);
        check(helper, items.get(0).isEmpty(), "dropped out: " + items);
        check(helper, chunk.isUnsaved(), "and the machine's chunk is to be saved again");
        helper.succeed();
    }

    /**
     * With no container under it and a solid block both under it and on it, what it sifts has nowhere open to drop: it
     * waits in its result slots - never set inside the block on top, to be pushed out of it wherever it could go (stone
     * on an Electric Sifter, 2026-11-01) - and once they are full the sifter waits, output blocked, nothing lying about. A
     * machine handing up (the Block Breaker pointing down) keeps its results under a block on top as well. The block on
     * top taken away, the results drop out there, as before.
     */
    static void walledIn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, TecBlocks.ELECTRIC_SIFTER.get());
        helper.setBlock(pos.above(), Blocks.STONE);
        ElectricSifterBlockEntity sifter = helper.getBlockEntity(pos, ElectricSifterBlockEntity.class);
        sifter.energy().set((int) sifter.energy().getCapacityAsLong());
        for (int i = 1; i < ElectricSifterBlockEntity.RESULTS; i++) {
            sifter.setItem(ElectricSifterBlockEntity.FIRST_RESULT + i, new ItemStack(Items.COBBLESTONE, 64));
        }
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 64));
        BlockPos at = helper.absolutePos(pos);
        AABB around = new AABB(at).inflate(3);
        helper.startSequence().thenWaitUntil(() -> check(helper, sifter.machineStatus() == TecStatus.OUTPUT_BLOCKED,
                "its result slots full, it waits: " + sifter.machineStatus())).thenExecute(() -> {
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, around).isEmpty(),
                    "nothing dropped, in the stone on top or anywhere round: nowhere was open");
            check(helper, !sifter.getItem(ElectricSifterBlockEntity.FIRST_RESULT).isEmpty()
                    && sifter.getItem(ElectricSifterBlockEntity.FIRST_RESULT + 1).getCount() == 64,
                    "what it sifted waits in its slots, and the rest as it was");
            NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
            OutputBuffer up = new OutputBuffer(items, 0, 1);
            up.store(new ItemStack(Items.FLINT, 3));
            up.flush(helper.getLevel(), at, Direction.UP);
            check(helper, items.get(0).getCount() == 3 && helper.getLevel().getEntitiesOfClass(ItemEntity.class, around).isEmpty(),
                    "handed up under the stone on top, kept: " + items);
            helper.setBlock(pos.above(), Blocks.AIR);
        }).thenWaitUntil(() -> check(helper, !helper.getLevel().getEntitiesOfClass(ItemEntity.class, around,
                e -> e.getY() >= at.getY() + 1).isEmpty(), "the top open, its results drop out there")).thenExecute(() ->
                check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getY() < at.getY() + 1).isEmpty(),
                        "and none below, into the stone under it")).thenSucceed();
    }

    /**
     * Its tray shakes on its springs while it sifts (client/ElectricSifterRenderer): the springs are the cabinet's, and
     * the tray - a model for each thing it can show heaped (Heap), and one bare - is the renderer's alone, so no part of
     * its blockstate draws a second tray standing still under the shaking one; the tray's top is drawn whole (it rides up
     * over the block's top as it shakes). Its item still shows the springs, the tray heaped with gravel and the fines.
     */
    static void trayShakes(GameTestHelper helper) {
        String models = "/assets/" + NookTech.MODID + "/models/block/";
        List<String> cabinet = elementNames(DataTests.read(models + "electric_sifter.json"));
        check(helper, cabinet.contains("springs") && !cabinet.contains("tray"), "the cabinet stands the springs on its lid, and no tray: " + cabinet);
        for (Heap heap : Heap.values()) {
            String name = "electric_sifter_tray" + (heap == Heap.NONE ? "" : "_" + heap.getSerializedName());
            JsonObject tray = DataTests.read(models + name + ".json");
            check(helper, tray != null && elementNames(tray).equals(List.of("tray")), name + " is there, the tray alone");
            JsonObject top = tray.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces").getAsJsonObject("up");
            check(helper, !top.has("cullface"), name + "'s top is drawn whole, not culled");
        }
        String blockstate = DataTests.read("/assets/" + NookTech.MODID + "/blockstates/electric_sifter.json").toString();
        check(helper, !blockstate.contains("electric_sifter_tray"), "no part of its blockstate draws a tray: its renderer does, shaking it");
        List<String> item = elementNames(DataTests.read(models + "electric_sifter_item.json"));
        check(helper, item.containsAll(List.of("springs", "tray", "fines")), "its item shows the springs, the tray and the fines: " + item);
        helper.succeed();
    }

    /** The names of a model's elements, in order. */
    private static List<String> elementNames(JsonObject model) {
        List<String> names = new ArrayList<>();
        for (JsonElement e : model.getAsJsonArray("elements")) {
            JsonObject element = e.getAsJsonObject();
            names.add(element.has("name") ? element.get("name").getAsString() : "");
        }
        return names;
    }

    private SifterTests() {}
}

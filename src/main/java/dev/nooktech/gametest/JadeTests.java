package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.compat.jade.JadeTargets;
import dev.nooktech.compat.jei.ProcessCategory;
import dev.nooktech.compat.jei.TecJeiPlugin;
import dev.nooktech.compat.jei.WireDrawingCategory;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.monitor.MonitorControllerBlock;
import dev.nooktech.monitor.MonitorScreenBlock;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.FaceMode;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;
import mezz.jei.api.constants.RecipeTypes;
import snownee.jade.impl.BlockAccessorImpl;

/**
 * The other mods' views of the add-on, which the dev runs carry. Jade: Nookworks' lines with the add-on - a geared
 * machine's job read against its geared length, as its screen reads it, and what it is fitted with under it, the server's
 * lines asked through Nookworks' own provider - and a Monitor's panels read as their controller. JEI: each machine's
 * arrow opens the recipe pages it works by.
 */
final class JadeTests {
    static void register() {
        test("jade_reads_a_geared_machines_job_against_its_geared_length", 60, JadeTests::gearedJob);
        test("jade_reads_a_monitor_panel_as_its_controller", JadeTests::monitorPanels);
        // asked in JEI's own types, so only where JEI is (a run with -Prei has REI in its place); RecipePageTests asks
        // the same of the pages either viewer opens
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) {
            test("jei_a_machines_arrow_opens_the_recipe_pages_it_works_by", JadeTests::arrows);
        }
        test("jade_reads_a_built_furnaces_brick_as_the_furnace_by_its_blocks", 100, JadeTests::furnaceBricks);
        test("jade_reads_a_large_batterys_terminal_on_the_half_looked_at", JadeTests::batteryHalves);
        test("jade_no_provider_of_ours_is_both_the_servers_and_the_clients", JadeTests::providers);
    }

    /**
     * Jade refuses, as the game starts, a provider that is both the server's data and the client's lines ("Data
     * providers cannot implement IComponentProvider"): the game would not start, and no test server loads the plugin to
     * say so (2026-12-22: the Storage Cable's, written as one, stopped the agent client at its start). None of the
     * plugin's is both.
     */
    static void providers(GameTestHelper helper) {
        List<String> both = new ArrayList<>();
        int seen = 0;
        for (Class<?> provider : dev.nooktech.compat.jade.TecJadePlugin.class.getDeclaredClasses()) {
            seen++;
            if (IServerDataProvider.class.isAssignableFrom(provider) && snownee.jade.api.IComponentProvider.class.isAssignableFrom(provider)) {
                both.add(provider.getSimpleName());
            }
        }
        check(helper, seen >= 6 && both.isEmpty(), "of " + seen + " providers, both the server's and the client's: " + both);
        helper.succeed();
    }

    /**
     * A Large Battery looked at is read as its lower half, where its store is (JadeTargets.body), but the terminal Jade
     * names is the half's looked at (JadeTargets.lookedAt): its sides are each half's own (2026-12-04) - the upper back set
     * off, the lower giving out. Its top is the upper's face, its bottom the lower's.
     */
    static void batteryHalves(GameTestHelper helper) {
        BlockPos lower = new BlockPos(2, 1, 2);
        BlockState state = TecBlocks.LARGE_BATTERY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH);
        helper.setBlock(lower, state);
        helper.setBlock(lower.above(), BatteryBlock.withMode(state.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER), Direction.SOUTH, FaceMode.OFF));
        BlockPos at = helper.absolutePos(lower);
        check(helper, at.equals(body(helper, lower.above())), "the upper half read as the lower, where the store is");
        BlockState shown = helper.getBlockState(lower);
        var level = helper.getLevel();
        BlockState back = JadeTargets.lookedAt(level, at, shown, new Vec3(at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 1.0), Direction.SOUTH);
        check(helper, back.getValue(LargeBatteryBlock.HALF) == DoubleBlockHalf.UPPER && BatteryBlock.mode(back, Direction.SOUTH) == FaceMode.OFF,
                "the upper back looked at names the upper's terminal, off");
        BlockState lowBack = JadeTargets.lookedAt(level, at, shown, new Vec3(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 1.0), Direction.SOUTH);
        check(helper, lowBack.getValue(LargeBatteryBlock.HALF) == DoubleBlockHalf.LOWER && BatteryBlock.mode(lowBack, Direction.SOUTH) == FaceMode.OUTPUT,
                "the lower back names the lower's, giving out");
        check(helper, JadeTargets.lookedAt(level, at, shown, new Vec3(at.getX() + 0.5, at.getY() + 2.0, at.getZ() + 0.5), Direction.UP)
                .getValue(LargeBatteryBlock.HALF) == DoubleBlockHalf.UPPER, "its top is the upper's");
        check(helper, JadeTargets.lookedAt(level, at, shown, new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5), Direction.DOWN)
                .getValue(LargeBatteryBlock.HALF) == DoubleBlockHalf.LOWER, "its bottom the lower's");
        // another beside it, its upper back giving out: a hit on the edge between the two still reads this one's (its upper
        // back off), not the neighbour's (the 2026-12-04 review)
        BlockPos beside = lower.east();
        helper.setBlock(beside, state);
        helper.setBlock(beside.above(), BatteryBlock.withMode(state.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER), Direction.SOUTH,
                FaceMode.OUTPUT));
        BlockState edge = JadeTargets.lookedAt(level, at, shown, new Vec3(at.getX() + 1.0, at.getY() + 1.5, at.getZ() + 1.0), Direction.SOUTH);
        check(helper, edge.getValue(LargeBatteryBlock.HALF) == DoubleBlockHalf.UPPER && BatteryBlock.mode(edge, Direction.SOUTH) == FaceMode.OFF,
                "the edge beside another battery names this one's upper back, off: " + BatteryBlock.mode(edge, Direction.SOUTH));
        helper.succeed();
    }

    /**
     * Every brick of a built Coke Oven reads as the oven, found by the blocks alone - its door's FORMED state - as a client
     * finds it, whose furnace block entity never learns it is built (the self-check of 2026-11-28: a built furnace's
     * bricks read as plain Nether Bricks in Jade). The door shown unbuilt, its bricks read as themselves at once, though
     * the server's furnace still holds itself built.
     */
    static void furnaceBricks(GameTestHelper helper) {
        SteelTests.build(helper, dev.nooktech.steel.BrickStructure.COKE_OVEN, SteelTests.FRONT, TecBlocks.COKE_OVEN.get());
        BlockPos door = helper.absolutePos(SteelTests.FRONT);
        List<BlockPos> bricks = new ArrayList<>(dev.nooktech.steel.BrickStructure.COKE_OVEN.bricks(door, Direction.NORTH));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(SteelTests.FRONT).getValue(dev.nooktech.steel.BrickFurnaceBlock.FORMED),
                        "the oven built"))
                .thenExecute(() -> {
                    for (BlockPos brick : bricks) {
                        BlockPos read = JadeTargets.body(helper.getLevel(), helper.getLevel().getBlockState(brick), brick);
                        check(helper, door.equals(read), "every brick reads as the oven: " + brick + " read as " + read);
                    }
                    BlockState shown = helper.getBlockState(SteelTests.FRONT);
                    helper.getLevel().setBlock(door, shown.setValue(dev.nooktech.steel.BrickFurnaceBlock.FORMED, false), Block.UPDATE_CLIENTS);
                    BlockPos brick = bricks.get(0);
                    check(helper, JadeTargets.body(helper.getLevel(), helper.getLevel().getBlockState(brick), brick) == null,
                            "the door shown unbuilt, a brick reads as itself: by the blocks, not the furnace's own record");
                })
                .thenSucceed();
    }

    /**
     * A Monitor's panels read as the controller driving their screen, from any of them, on a wall of panels split
     * between two controllers by where they stand (MonitorLayout): a screen three wide and two high, and beside it, its
     * own controller under its corner, one two by two. A panel in no controller's screen, or turned another way, reads as
     * itself, as does the controller.
     */
    static void monitorPanels(GameTestHelper helper) {
        // facing north the screens grow east, to the left of one looking at them
        BlockState panel = TecBlocks.MONITOR_SCREEN.get().defaultBlockState().setValue(MonitorScreenBlock.FACING, Direction.NORTH);
        BlockState controller = TecBlocks.MONITOR_CONTROLLER.get().defaultBlockState().setValue(MonitorControllerBlock.FACING, Direction.NORTH);
        for (int x = 1; x <= 5; x++) {
            for (int y = 2; y <= 3; y++) {
                helper.setBlock(new BlockPos(x, y, 2), panel);
            }
        }
        BlockPos first = new BlockPos(1, 1, 2);
        BlockPos second = new BlockPos(4, 1, 2);
        helper.setBlock(first, controller);
        helper.setBlock(second, controller);
        helper.setBlock(new BlockPos(1, 2, 5), panel);
        helper.setBlock(new BlockPos(6, 3, 2), panel.setValue(MonitorScreenBlock.FACING, Direction.SOUTH));
        check(helper, helper.absolutePos(first).equals(body(helper, new BlockPos(3, 3, 2))), "the far top corner of the first screen reads as its controller");
        check(helper, helper.absolutePos(first).equals(body(helper, new BlockPos(1, 2, 2))), "and its corner over the controller");
        check(helper, helper.absolutePos(second).equals(body(helper, new BlockPos(5, 3, 2))), "the second screen's top corner reads as the second");
        check(helper, helper.absolutePos(second).equals(body(helper, new BlockPos(4, 2, 2))), "and its corner as the second, though in the first's row");
        check(helper, body(helper, new BlockPos(1, 2, 5)) == null, "a panel standing alone reads as itself");
        check(helper, body(helper, new BlockPos(6, 3, 2)) == null, "and one turned the other way");
        check(helper, body(helper, first) == null, "a controller is a whole of its own");
        helper.succeed();
    }

    private static BlockPos body(GameTestHelper helper, BlockPos pos) {
        return JadeTargets.body(helper.getLevel(), helper.getBlockState(pos), helper.absolutePos(pos));
    }

    /**
     * Every machine screen with an arrow opens the recipe pages its machine works by from it, or is one of those with no
     * pages to open (the Block Placer's window has its arrow since its screen was redone; Nookworks' Water Pump, whose
     * screen is the add-on's, pumps by no recipe) - a machine added with an
     * arrow and left out would have a dead one; and with its part switched off (a client on a server without the
     * steelworks) the arrow opens nothing until it is on again. The pages are asked of the plugin, which JEI alone loads
     * in a game; the arrow's place is the screen's own (TecLayout#gaugeX, #gaugeY).
     */
    static void arrows(GameTestHelper helper) {
        // the Powered Loom weaves by no recipe: its banner is its design's; the Water Pump pumps by none
        List<TecLayout> none = List.of(TecLayout.FISHING_MACHINE, TecLayout.ENCHANTER, TecLayout.ENCHANTMENT_EXTRACTOR, TecLayout.BLOCK_BREAKER,
                TecLayout.BLOCK_PLACER, TecLayout.POWERED_LOOM, TecLayout.WATER_PUMP);
        List<String> wrong = new ArrayList<>();
        for (Field field : TecLayout.class.getFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != TecLayout.class) {
                continue;
            }
            TecLayout layout;
            try {
                layout = (TecLayout) field.get(null);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
            boolean opens = TecJeiPlugin.arrowPages(layout) != null;
            boolean arrow = layout.gauge() == TecLayout.Gauge.ARROW;
            if (opens != (arrow && !none.contains(layout))) {
                wrong.add(layout.name() + (opens ? " opens pages" : " opens none"));
            }
        }
        check(helper, wrong.isEmpty(), "each arrow opens its machine's pages: " + wrong);
        check(helper, TecJeiPlugin.arrowPages(TecLayout.AUTO_CRAFTER) == RecipeTypes.CRAFTING
                && TecJeiPlugin.arrowPages(TecLayout.AUTO_BREWER) == RecipeTypes.BREWING
                && TecJeiPlugin.arrowPages(TecLayout.WIRE_DRAWER) == WireDrawingCategory.TYPE
                && TecJeiPlugin.arrowPages(TecLayout.COKE_OVEN) == ProcessCategory.COKE_OVEN,
                "the Auto Crafter's opens crafting, the Auto Brewer's brewing, the Wire Drawer's its drawings, the Coke Oven's its own");
        TecStartupConfig.followServer(Map.of(TecParts.STEELWORKS, false));
        try {
            check(helper, TecJeiPlugin.arrowPages(TecLayout.COKE_OVEN) == null && TecJeiPlugin.arrowPages(TecLayout.WIRE_DRAWER) != null,
                    "on a server without the steelworks the Coke Oven's opens nothing, the Wire Drawer's still its drawings");
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, TecJeiPlugin.arrowPages(TecLayout.COKE_OVEN) == ProcessCategory.COKE_OVEN, "and back in its own world, it does again");
        helper.succeed();
    }

    /**
     * A gold-geared Crusher's job is 30 ticks, not Nookworks' 60: twenty ticks in, Jade should read well over half done
     * (it read a third, and a job finished at 48%).
     */
    static void gearedJob(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModBlocks.CRUSHER.get());
        CrusherBlockEntity crusher = helper.getBlockEntity(pos, CrusherBlockEntity.class);
        crusher.energy().set((int) crusher.energy().getCapacityAsLong());
        crusher.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        crusher.setItem(CrusherBlockEntity.INPUT, new ItemStack(Items.SULFUR, 1));
        helper.runAfterDelay(20, () -> {
            List<Component> lines = lines(helper, pos, crusher);
            int percent = -1;
            for (Component line : lines) {
                if (line.getContents() instanceof TranslatableContents t && t.getKey().equals("gui.nookworks.machine.running_percent")) {
                    percent = Integer.parseInt(String.valueOf(t.getArgs()[0]).replaceAll("[^0-9]", ""));
                }
            }
            check(helper, percent >= 55 && percent < 100, "a gold-geared crusher 20 ticks into its 30-tick job should read about 66%: " + percent);
            check(helper, lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents t
                    && t.getKey().equals("gui.nooktech.jade.fitted")), "and say under it what it is fitted with: " + lines);
            helper.succeed();
        });
    }

    /** The lines Nookworks' Jade provider sends for the crusher at {@code pos}, as its client reads them. */
    @SuppressWarnings("unchecked")
    private static List<Component> lines(GameTestHelper helper, BlockPos pos, CrusherBlockEntity crusher) {
        IServerDataProvider<BlockAccessor> provider;
        try {
            provider = (IServerDataProvider<BlockAccessor>) Class.forName("dev.nookworks.compat.jade.NookworksJadePlugin$Server").getEnumConstants()[0];
        } catch (ClassNotFoundException e) {
            throw helper.assertionException(Component.literal("no Nookworks Jade provider: " + e));
        }
        BlockPos at = helper.absolutePos(pos);
        BlockAccessor accessor = new BlockAccessorImpl.Builder().level(helper.getLevel()).player(helper.makeMockPlayer(GameType.SURVIVAL))
                .blockState(helper.getBlockState(pos)).blockEntity(() -> crusher)
                .hit(new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)).build();
        CompoundTag data = new CompoundTag();
        provider.appendServerData(data, accessor);
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        List<Component> lines = new ArrayList<>();
        for (Tag line : data.getListOrEmpty("NookworksLines")) {
            lines.add(ComponentSerialization.CODEC.parse(ops, line).getOrThrow());
        }
        return lines;
    }

    private JadeTests() {}
}

package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import dev.nooktech.carving.PumpkinCarverBlock;
import dev.nooktech.carving.PumpkinCarverBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

/**
 * The Pumpkin Carver: a pumpkin carved into a Carved Pumpkin and five seeds (shears give four), forty ticks a pumpkin
 * at 8 FE/t, faster with a gear; what it carves into the container below, or dropped out under it where that is open,
 * waiting where the container is full; only pumpkins taken in; the pumpkin shown on its table while one is in; built
 * on Nookworks' own Machine Chassis, no steel.
 */
final class PumpkinCarverTests {
    static void register() {
        test("pumpkin_carver_carves_pumpkins_into_the_chest_below", 140, PumpkinCarverTests::carves);
        test("pumpkin_carver_drops_what_it_carves_out_under_it", 80, PumpkinCarverTests::dropsBelow);
        test("pumpkin_carver_draws_little_and_a_gear_speeds_it", PumpkinCarverTests::rates);
        test("pumpkin_carver_waits_for_room_and_for_power", 60, PumpkinCarverTests::waits);
        test("pumpkin_carver_takes_only_pumpkins", PumpkinCarverTests::takes);
        test("pumpkin_carver_shows_its_pumpkin_on_the_table", 30, PumpkinCarverTests::shows);
        test("pumpkin_carver_is_built_on_the_plain_machine_chassis", PumpkinCarverTests::recipe);
        test("pumpkin_carver_is_heard_carving_twice_a_second_at_most", 40, PumpkinCarverTests::carveHeard);
        test("pumpkin_carver_has_its_knifes_cuts_heard_as_they_go_in", PumpkinCarverTests::cutsHeard);
    }

    /** A sound played round a test's arena: what, where, and on which tick of the level's clock. */
    record Heard(SoundEvent sound, Vec3 at, long tick) {}

    /**
     * The sounds played round the test's arena from now until it ends, in order (another test's, further off, left out),
     * as ZiplineTests listens for them; the Quarry's and the Fishing Machine's tests listen so too.
     */
    static List<Heard> heard(GameTestHelper helper) {
        List<Heard> heard = new ArrayList<>();
        AABB around = helper.getBounds().inflate(4);
        Consumer<PlayLevelSoundEvent.AtPosition> listen = event -> {
            if (event.getLevel() == helper.getLevel() && event.getSound() != null && around.contains(event.getPosition())) {
                heard.add(new Heard(event.getSound().value(), event.getPosition(), helper.getLevel().getGameTime()));
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listen);
        TecGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(listen));
        return heard;
    }

    /** The ticks {@code sound} was heard on, of {@code heard}, within {@code range} blocks of {@code pos} in the arena. */
    static List<Long> ticksOf(GameTestHelper helper, List<Heard> heard, SoundEvent sound, BlockPos pos, double range) {
        Vec3 at = Vec3.atCenterOf(helper.absolutePos(pos));
        return heard.stream().filter(h -> h.sound() == sound && h.at().closerThan(at, range)).map(Heard::tick).toList();
    }

    /**
     * A pumpkin carved is heard as shears carving one are, but twice a second at most: a velarium gear's carver, carving
     * near a pumpkin a tick, rattled out eight carve sounds a second, one long noise.
     */
    static void carveHeard(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PumpkinCarverBlockEntity carver = carver(helper, pos, true, true);
        carver.setItem(PumpkinCarverBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        carver.setItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN, 64));
        List<Heard> heard = heard(helper);
        helper.onEachTick(() -> carver.energy().set((int) carver.energy().getCapacityAsLong()));
        helper.runAfterDelay(25, () -> {
            int carved = 64 - carver.getItem(PumpkinCarverBlockEntity.INPUT).getCount();
            List<Long> carves = ticksOf(helper, heard, SoundEvents.PUMPKIN_CARVE, pos, 1.0);
            check(helper, carved >= 10, "a velarium gear carves many in the time: " + carved);
            check(helper, carves.size() >= 2 && carves.size() <= 3, "they are heard, but only now and then: " + carves.size() + " for " + carved);
            for (int i = 1; i < carves.size(); i++) {
                check(helper, carves.get(i) - carves.get(i - 1) >= 10, "half a second apart at least: " + carves);
            }
            helper.succeed();
        });
    }

    /**
     * On a client, a pumpkin played through on its table has its knife's three cuts heard each once, six tenths of the way
     * through each (the cuts end at CUT of its time) - forty ticks a pumpkin: on ticks 4, 10 and 16 - and none after
     * (a clock set back a tick hears none twice); a pumpkin spun through, under SHOWN ticks, has none heard so. Nor is
     * a cut heard while the carver stands - stopped (its lamp out) or its pumpkin taken out - as its renderer then draws
     * no knife going in: the cut due then is passed by, and the next heard once it carves again. Timed on the block
     * entity, its sound played from its client ticker through the level: no client class in common code.
     */
    static void cutsHeard(GameTestHelper helper) {
        PumpkinCarverBlockEntity carver = carver(helper, new BlockPos(2, 2, 2), false, false);
        BlockState carving = carver.getBlockState().setValue(MachineBlockEntity.RUNNING, true).setValue(PumpkinCarverBlock.LOADED, true);
        carver.carveBegun(1000, 40);
        List<Long> cuts = new ArrayList<>();
        for (long now = 1000; now < 1040; now++) {
            if (carver.cutHeard(now, carving)) {
                cuts.add(now - 1000);
            }
            if (now == 1010) {
                check(helper, !carver.cutHeard(now - 1, carving), "a clock set back a tick hears no cut twice");
            }
        }
        check(helper, cuts.equals(List.of(4L, 10L, 16L)), "three cuts, heard as each goes in: " + cuts);
        carver.carveBegun(2000, PumpkinCarverBlockEntity.SHOWN - 1);
        boolean any = false;
        for (long now = 2000; now < 2000 + PumpkinCarverBlockEntity.SHOWN; now++) {
            any |= carver.cutHeard(now, carving);
        }
        check(helper, !any, "one spun through has none heard one by one");
        carver.carveBegun(3000, 40);
        check(helper, !carver.cutHeard(3040, carving) && !carver.cutHeard(3041, carving) && !carver.cutHeard(3042, carving),
                "none heard once the pumpkin is done");
        // stopped from its 8th tick to its 12th (out of power, held by redstone): the cut on its 10th passed by unheard
        BlockState stopped = carving.setValue(MachineBlockEntity.RUNNING, false);
        carver.carveBegun(4000, 40);
        cuts.clear();
        for (long now = 4000; now < 4040; now++) {
            if (carver.cutHeard(now, now - 4000 >= 8 && now - 4000 < 12 ? stopped : carving)) {
                cuts.add(now - 4000);
            }
        }
        check(helper, cuts.equals(List.of(4L, 16L)), "none heard while it stands, the next once it carves again: " + cuts);
        carver.carveBegun(5000, 40);
        BlockState emptied = carving.setValue(PumpkinCarverBlock.LOADED, false);
        any = false;
        for (long now = 5000; now < 5040; now++) {
            any |= carver.cutHeard(now, emptied);
        }
        check(helper, !any, "none heard over its table with the pumpkin taken out");
        helper.succeed();
    }

    private static PumpkinCarverBlockEntity carver(GameTestHelper helper, BlockPos pos, boolean chest, boolean powered) {
        if (chest) {
            helper.setBlock(pos.below(), Blocks.CHEST);
        }
        helper.setBlock(pos, TecBlocks.PUMPKIN_CARVER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        PumpkinCarverBlockEntity carver = helper.getBlockEntity(pos, PumpkinCarverBlockEntity.class);
        if (powered) {
            carver.energy().set((int) carver.energy().getCapacityAsLong());
        }
        return carver;
    }

    /** Two pumpkins become two Carved Pumpkins and ten seeds in the chest below, nothing left in the machine. */
    static void carves(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PumpkinCarverBlockEntity carver = carver(helper, pos, true, true);
        carver.setItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN, 2));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.CARVED_PUMPKIN) == 2, "two Carved Pumpkins in the chest: " + countIn(chest, Items.CARVED_PUMPKIN));
            check(helper, countIn(chest, Items.PUMPKIN_SEEDS) == 2 * PumpkinCarverBlockEntity.SEEDS && PumpkinCarverBlockEntity.SEEDS == 5,
                    "and five seeds of each, one more than shears give: " + countIn(chest, Items.PUMPKIN_SEEDS));
            check(helper, carver.getItem(PumpkinCarverBlockEntity.INPUT).isEmpty() && carver.getItem(PumpkinCarverBlockEntity.FIRST_RESULT).isEmpty()
                    && carver.getItem(PumpkinCarverBlockEntity.FIRST_RESULT + 1).isEmpty(), "nothing left in the machine");
        });
    }

    /** Standing over open air, what it carves drops out under it, not on top. */
    static void dropsBelow(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 3, 2);
        PumpkinCarverBlockEntity carver = carver(helper, pos, false, true);
        carver.setItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN));
        helper.succeedWhen(() -> {
            check(helper, TecGameTests.lying(helper, pos, Items.CARVED_PUMPKIN, false) == 1
                    && TecGameTests.lying(helper, pos, Items.PUMPKIN_SEEDS, false) == PumpkinCarverBlockEntity.SEEDS,
                    "the Carved Pumpkin and its seeds dropped under it");
            check(helper, TecGameTests.lying(helper, pos, Items.CARVED_PUMPKIN, true) == 0, "none on top");
        });
    }

    /** 8 FE/t and forty ticks a pumpkin, bare; a diamond gear carves four times as fast at 5.6 times the power. */
    static void rates(GameTestHelper helper) {
        PumpkinCarverBlockEntity carver = carver(helper, new BlockPos(2, 2, 2), true, true);
        double plain = carver.pumpkinsPerTick();
        check(helper, Math.abs(plain - 1.0 / PumpkinCarverBlockEntity.job()) < 1e-9 && carver.guiEnergyRate() == 8
                && carver.ticksPerPumpkin() == 40, "a pumpkin in forty ticks at 8 FE/t: " + plain + ", " + carver.guiEnergyRate());
        check(helper, carver.guiEnergyRate() < dev.nooktech.drawing.WireDrawerBlockEntity.FE_PER_TICK, "less than the Wire Drawer draws");
        carver.setItem(PumpkinCarverBlockEntity.GEAR, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, Math.abs(carver.pumpkinsPerTick() - plain * 4) < 1e-9 && carver.ticksPerPumpkin() == 10,
                "a diamond gear carves four times as fast: " + carver.pumpkinsPerTick());
        check(helper, Math.abs(carver.energyPerTick() - 8 * 5.6) < 0.01, "at 5.6 times the power: " + carver.energyPerTick());
        helper.succeed();
    }

    /**
     * Over a full chest with its results full it waits, the pumpkin kept; with room for the Carved Pumpkin and for the
     * seeds each alone, but not for both (sixty seeds in their slot: the five spill into the pumpkin's), it waits too,
     * nothing carved and kept back out of sight; with no power it waits and says so.
     */
    static void waits(GameTestHelper helper) {
        BlockPos full = new BlockPos(1, 2, 1);
        PumpkinCarverBlockEntity blocked = carver(helper, full, true, true);
        ChestBlockEntity chest = helper.getBlockEntity(full.below(), ChestBlockEntity.class);
        for (int s = 0; s < chest.getContainerSize(); s++) {
            chest.setItem(s, new ItemStack(Items.DIRT, 64));
        }
        blocked.setItem(PumpkinCarverBlockEntity.FIRST_RESULT, new ItemStack(Items.CARVED_PUMPKIN, 64));
        blocked.setItem(PumpkinCarverBlockEntity.FIRST_RESULT + 1, new ItemStack(Items.PUMPKIN_SEEDS, 64));
        blocked.setItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN));
        PumpkinCarverBlockEntity dark = carver(helper, new BlockPos(4, 2, 4), true, false);
        dark.setItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN));
        BlockPos tight = new BlockPos(1, 2, 4);
        PumpkinCarverBlockEntity both = carver(helper, tight, true, true);
        ChestBlockEntity fullToo = helper.getBlockEntity(tight.below(), ChestBlockEntity.class);
        for (int s = 0; s < fullToo.getContainerSize(); s++) {
            fullToo.setItem(s, new ItemStack(Items.DIRT, 64));
        }
        both.setItem(PumpkinCarverBlockEntity.FIRST_RESULT + 1, new ItemStack(Items.PUMPKIN_SEEDS, 60));
        both.setItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN));
        helper.runAfterDelay(50, () -> {
            check(helper, blocked.machineStatus() == TecStatus.OUTPUT_BLOCKED && blocked.getItem(PumpkinCarverBlockEntity.INPUT).getCount() == 1,
                    "over a full chest it waits, its pumpkin kept: " + blocked.machineStatus());
            check(helper, both.machineStatus() == TecStatus.OUTPUT_BLOCKED && both.getItem(PumpkinCarverBlockEntity.INPUT).getCount() == 1
                    && both.getItem(PumpkinCarverBlockEntity.FIRST_RESULT).isEmpty()
                    && both.getItem(PumpkinCarverBlockEntity.FIRST_RESULT + 1).getCount() == 60,
                    "room for each alone but not both: it waits, nothing carved, nothing kept back: " + both.machineStatus());
            check(helper, dark.machineStatus() == TecStatus.NO_POWER && dark.getItem(PumpkinCarverBlockEntity.INPUT).getCount() == 1,
                    "no power, no carving: " + dark.machineStatus());
            helper.succeed();
        });
    }

    /** Its input takes a pumpkin and nothing else - not a carved one, a lantern or a melon - its fitting a speed gear. */
    static void takes(GameTestHelper helper) {
        PumpkinCarverBlockEntity carver = carver(helper, new BlockPos(2, 2, 2), false, false);
        ItemStack gear = new ItemStack(ModItems.GOLD_SORTER_GEAR.get());
        check(helper, carver.canPlaceItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN)), "a pumpkin goes in");
        for (ItemStack not : List.of(new ItemStack(Items.CARVED_PUMPKIN), new ItemStack(Items.JACK_O_LANTERN), new ItemStack(Items.MELON), gear)) {
            check(helper, !carver.canPlaceItem(PumpkinCarverBlockEntity.INPUT, not), not + " does not go in");
        }
        check(helper, carver.canPlaceItem(PumpkinCarverBlockEntity.GEAR, gear) && !carver.canPlaceItem(PumpkinCarverBlockEntity.GEAR, new ItemStack(Items.PUMPKIN)),
                "its fitting takes a speed gear");
        check(helper, !carver.canPlaceItem(PumpkinCarverBlockEntity.FIRST_RESULT, new ItemStack(Items.CARVED_PUMPKIN)), "its results take nothing");
        check(helper, carver.getSlotsForFace(Direction.DOWN).length == 2 && carver.getSlotsForFace(Direction.UP)[0] == PumpkinCarverBlockEntity.INPUT,
                "a hopper above feeds its pumpkin, one below takes its results");
        helper.succeed();
    }

    /** A pumpkin in it shows on its table; taken out, the table is bare. */
    static void shows(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PumpkinCarverBlockEntity carver = carver(helper, pos, true, false);
        carver.setItem(PumpkinCarverBlockEntity.INPUT, new ItemStack(Items.PUMPKIN, 3));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(pos).getValue(PumpkinCarverBlock.LOADED), "a pumpkin on its table"))
                .thenExecute(() -> carver.setItem(PumpkinCarverBlockEntity.INPUT, ItemStack.EMPTY))
                .thenWaitUntil(() -> check(helper, !helper.getBlockState(pos).getValue(PumpkinCarverBlock.LOADED), "the table bare again"))
                .thenSucceed();
    }

    /** Iron round shears, Nookworks' own Machine Chassis and redstone make it: no steel, no Reinforced Machine Chassis. */
    static void recipe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack i = new ItemStack(Items.IRON_INGOT);
        var grid = CraftingInput.of(3, 3, List.of(i, new ItemStack(Items.SHEARS), i, i, new ItemStack(ModItems.MACHINE_CHASSIS.get()), i, i,
                new ItemStack(Items.REDSTONE), i));
        var made = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        check(helper, made.isPresent() && made.get().value().assemble(grid).is(TecItems.PUMPKIN_CARVER.get()),
                "shears, iron, the plain Machine Chassis and redstone make a Pumpkin Carver");
        helper.succeed();
    }

    private PumpkinCarverTests() {}
}

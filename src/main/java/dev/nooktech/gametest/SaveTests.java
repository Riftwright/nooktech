package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.farm.FeederBlockEntity;
import dev.nooktech.fishing.FishingMachineBlockEntity;
import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nooktech.hopper.LongHopperOutletBlock;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.power.BatteryItem;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.MachineUpgrades;
import dev.nooktech.upgrade.Upgrades;
import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import dev.nooktech.zipline.ZiplineTrolley;
import dev.nookworks.block.PipeSides;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.ElectricFurnaceBlockEntity;
import dev.nookworks.machine.ElectrolyticCellBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.mercury.RetortBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * What the add-on keeps comes back as it was through a save, as Nookworks checks its own machines' keys: every block
 * entity of the add-on saved as its chunk saves it and loaded into a new one as the chunk loaded again makes it, its
 * hand-written keys filled first - items on their way, a priority, wires and cables, what waits for room, liquid
 * experience, two billion FE, a part of a tick's progress - and what a client is told of poles and anchors; what the
 * add-on fits into Nookworks' machines (its attachment); where a started wire or cable is kept on its item; a zipline
 * trolley in the middle of a ride; and keepers set down again by hand, holding what they kept.
 */
final class SaveTests {
    static void register() {
        test("save_every_block_entity_of_the_add_on_loads_what_it_saved", SaveTests::everyType);
        test("save_a_long_hopper_intake_keeps_its_buffer_gear_mode_owner_and_items_on_their_way", 200, SaveTests::intake);
        test("save_a_long_hopper_outlet_keeps_its_priority_mode_and_owner", SaveTests::outlet);
        test("save_an_electric_sifter_keeps_what_waits_for_room", 60, SaveTests::sifter);
        test("save_a_wire_drawer_keeps_its_progress_to_a_part_of_a_tick", 60, SaveTests::wireDrawer);
        test("save_an_auto_crafter_keeps_its_pattern_stock_gear_and_progress", 80, SaveTests::autoCrafter);
        test("save_a_fishing_machine_keeps_its_rod_progress_and_experience", 60, SaveTests::fishing);
        test("save_an_auto_brewer_keeps_its_bottles_power_setting_and_progress", 60, SaveTests::brewer);
        test("save_an_enchanter_keeps_its_experience_and_progress", 60, SaveTests::enchanter);
        test("save_a_feeder_keeps_its_food_and_owner", SaveTests::feeder);
        test("save_utility_poles_keep_their_wires_charge_and_owner_and_tell_clients_their_wires", 40, SaveTests::poles);
        test("save_zipline_anchors_keep_their_cables_and_tell_clients", SaveTests::anchors);
        test("save_batteries_keep_up_to_two_billion", SaveTests::batteries);
        test("save_nookworks_machines_keep_what_the_add_on_fitted", SaveTests::fitted);
        test("save_a_started_wire_or_cable_and_a_charge_are_kept_on_their_items", SaveTests::items);
        test("save_a_zipline_trolley_keeps_its_cable_place_and_pace", 60, SaveTests::trolley);
        test("save_keepers_set_down_again_by_hand_hold_what_they_kept", SaveTests::keepers);
    }

    // ---- the round trip ----

    /**
     * Saves the block entity at {@code pos} as its chunk saves it, and puts in its place a new one loaded from that, as the
     * chunk loaded again makes one (BlockEntity.loadStatic: made fresh of the type its saved id names, then all it saved
     * read back), the old one unloaded. Nothing saved or read may be reported a problem - a problem is logged, not thrown,
     * so a key that failed to read would otherwise be lost without a word - and the new one, saved again, writes what was
     * saved: all it keeps came back. Returns the new one, ticking in the old one's place.
     */
    static <T extends BlockEntity> T reload(GameTestHelper helper, BlockPos pos, Class<T> kind) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(pos);
        BlockEntity old = level.getBlockEntity(at);
        String name = kind.getSimpleName();
        check(helper, kind.isInstance(old), "there should be a " + name + " at " + pos + " to save: " + old);
        CompoundTag saved = saved(helper, old);
        BlockEntityType<?> type = saved.read("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.byNameCodec()).orElse(null);
        check(helper, type == old.getType(), name + " should be saved under its own id: " + saved.get("id"));
        BlockEntity loaded = type.create(at, old.getBlockState());
        check(helper, loaded != null, name + "'s type should make one for its block");
        ProblemReporter.Collector problems = new ProblemReporter.Collector();
        loaded.loadWithComponents(TagValueInput.create(problems, level.registryAccess(), saved));
        check(helper, !problems.hasAnyProblems(), name + " should load without problems: " + problems.getTreeReport());
        old.onChunkUnloaded();
        level.setBlockEntity(loaded);
        check(helper, level.getBlockEntity(at) == loaded, name + " loaded should stand in the old one's place");
        CompoundTag again = saved(helper, loaded);
        check(helper, again.equals(saved), name + " loaded should save what it was saved as; it differs at " + differences(saved, again));
        return kind.cast(loaded);
    }

    /** What {@code entity} saves as its chunk saves it, nothing in it reported a problem. */
    static CompoundTag saved(GameTestHelper helper, BlockEntity entity) {
        ProblemReporter.Collector problems = new ProblemReporter.Collector();
        TagValueOutput output = TagValueOutput.createWithContext(problems, helper.getLevel().registryAccess());
        entity.saveWithFullMetadata(output);
        check(helper, !problems.hasAnyProblems(), entity.getClass().getSimpleName() + " should save without problems: " + problems.getTreeReport());
        return output.buildResult();
    }

    /** {@code entity} as a client is told of it (its update tag), read into a new one as a client reads it. */
    private static <T extends BlockEntity> T asClientsSee(GameTestHelper helper, T entity, Class<T> kind) {
        CompoundTag update = entity.getUpdateTag(helper.getLevel().registryAccess());
        BlockEntity copy = entity.getType().create(entity.getBlockPos(), entity.getBlockState());
        ProblemReporter.Collector problems = new ProblemReporter.Collector();
        copy.handleUpdateTag(TagValueInput.create(problems, helper.getLevel().registryAccess(), update));
        check(helper, !problems.hasAnyProblems(), kind.getSimpleName() + "'s update tag should read without problems: " + problems.getTreeReport());
        return kind.cast(copy);
    }

    private static String differences(CompoundTag a, CompoundTag b) {
        Set<String> keys = new TreeSet<>(a.keySet());
        keys.addAll(b.keySet());
        List<String> differ = new ArrayList<>();
        for (String key : keys) {
            if (!Objects.equals(a.get(key), b.get(key))) {
                differ.add(key + ": " + a.get(key) + " -> " + b.get(key));
            }
        }
        return String.join("; ", differ);
    }

    private static void full(dev.nookworks.machine.MachineBlockEntity machine) {
        machine.energy().set((int) machine.energy().getCapacityAsLong());
    }

    // ---- every type ----

    /**
     * Every block of the add-on that has a block entity, set down as it comes: saved and loaded without a problem, it
     * saves the same again - and no type of the add-on's is left out (a new one is checked here from the start).
     */
    static void everyType(GameTestHelper helper) {
        Set<BlockEntityType<?>> left = new HashSet<>();
        TecBlockEntities.BLOCK_ENTITY_TYPES.getEntries().forEach(type -> left.add(type.get()));
        int spot = 0;
        for (var block : TecBlocks.BLOCKS.getEntries()) {
            BlockState state = block.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            BlockPos pos = new BlockPos(2 * (spot % 4), 1 + 4 * (spot / 16), 2 * (spot / 4 % 4));
            spot++;
            helper.setBlock(pos, state);
            if (state.getBlock() instanceof LargeBatteryBlock) {
                helper.setBlock(pos.above(), state.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER));
            }
            BlockEntity entity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
            check(helper, entity != null, block.getId() + " should have its block entity");
            left.remove(entity.getType());
            reload(helper, pos, BlockEntity.class);
            if (state.getBlock() instanceof LargeBatteryBlock) {
                // its upper half's, the empty one of upper parts (UpperPartBlockEntity), owner and all its lower half's
                BlockEntity upper = helper.getLevel().getBlockEntity(helper.absolutePos(pos.above()));
                check(helper, upper instanceof dev.nooktech.machine.UpperPartBlockEntity, "a Large Battery's upper half should have its empty block entity: " + upper);
                left.remove(upper.getType());
                reload(helper, pos.above(), BlockEntity.class);
            }
        }
        // Nookworks' Baler, whose block entity is the add-on's while it is installed (mixin.BalerBlockMixin)
        BlockPos baler = new BlockPos(2 * (spot % 4), 1 + 4 * (spot / 16), 2 * (spot / 4 % 4));
        helper.setBlock(baler, dev.nookworks.registry.ModRecycling.BALER_BLOCK.get());
        BlockEntity balerEntity = helper.getLevel().getBlockEntity(helper.absolutePos(baler));
        check(helper, balerEntity != null, "Nookworks' Baler should have the add-on's block entity");
        left.remove(balerEntity.getType());
        reload(helper, baler, BlockEntity.class);
        check(helper, left.isEmpty(), "every block entity type of the add-on should have been saved and loaded; not " + left);
        helper.succeed();
    }

    // ---- the Long Hopper ----

    /**
     * An intake with a gear, a redstone mode and an owner, items in its buffer and on their way along its line: loaded
     * anew, it has them all, and what was on its way comes through to the chest.
     */
    static void intake(GameTestHelper helper) {
        BlockPos chestPos = HopperTests.line(helper, 1, 5);
        BlockPos at = new BlockPos(1, 2, 1);
        LongHopperIntakeBlockEntity intake = helper.getBlockEntity(at, LongHopperIntakeBlockEntity.class);
        UUID owner = UUID.randomUUID();
        intake.setOwner(owner);
        intake.setRedstoneMode(RedstoneMode.ALWAYS);
        intake.gearSlot().setItem(0, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        intake.setItem(0, new ItemStack(Items.EMERALD, 4));
        // a gold gear sends one every four ticks, four ticks a pipe along three: some on their way, some still waiting
        helper.runAfterDelay(9, () -> {
            int onTheirWay = intake.inTransit();
            int waiting = countIn(intake, Items.EMERALD);
            check(helper, onTheirWay > 0 && waiting > 0, "some should be on their way and some waiting: " + onTheirWay + ", " + waiting);
            LongHopperIntakeBlockEntity loaded = reload(helper, at, LongHopperIntakeBlockEntity.class);
            check(helper, loaded.inTransit() == onTheirWay, "what was on its way is still: " + loaded.inTransit() + " of " + onTheirWay);
            check(helper, countIn(loaded, Items.EMERALD) == waiting, "what waited in the buffer still waits");
            check(helper, loaded.gearSlot().getItem(0).is(ModItems.GOLD_SORTER_GEAR.get()), "its gear is fitted");
            check(helper, loaded.redstoneMode() == RedstoneMode.ALWAYS && owner.equals(loaded.owner()), "its mode and owner kept");
        });
        helper.succeedWhen(() -> {
            LongHopperIntakeBlockEntity now = helper.getBlockEntity(at, LongHopperIntakeBlockEntity.class);
            check(helper, countIn(helper.getBlockEntity(chestPos, ChestBlockEntity.class), Items.EMERALD) == 4, "all four reach the chest");
            check(helper, now.isEmpty() && now.inTransit() == 0, "none left behind");
        });
    }

    static void outlet(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        place(helper, at, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.EAST));
        LongHopperOutletBlockEntity outlet = helper.getBlockEntity(at, LongHopperOutletBlockEntity.class);
        UUID owner = UUID.randomUUID();
        outlet.setPriority(-3);
        outlet.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        outlet.setOwner(owner);
        LongHopperOutletBlockEntity loaded = reload(helper, at, LongHopperOutletBlockEntity.class);
        check(helper, loaded.priority() == -3, "its priority kept: " + loaded.priority());
        check(helper, loaded.redstoneMode() == RedstoneMode.WITH_SIGNAL && owner.equals(loaded.owner()), "its mode and owner kept");
        helper.succeed();
    }

    // ---- the machines ----

    /**
     * An Electric Sifter whose result slots are full keeps back what it sifts (OutputBuffer's pending): saved and loaded,
     * it still waits, and comes out into the slots once they are emptied.
     */
    static void sifter(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        TecGameTests.fullChest(helper, at.below());
        helper.setBlock(at, TecBlocks.ELECTRIC_SIFTER.get());
        ElectricSifterBlockEntity sifter = helper.getBlockEntity(at, ElectricSifterBlockEntity.class);
        full(sifter);
        for (int slot = ElectricSifterBlockEntity.FIRST_RESULT; slot < ElectricSifterBlockEntity.FIRST_RESULT + ElectricSifterBlockEntity.RESULTS; slot++) {
            sifter.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        sifter.setItem(ElectricSifterBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 64));
        helper.runAfterDelay(10, () -> {
            check(helper, saved(helper, sifter).contains("pending"), "with no room, what it sifted should wait in it");
            int gravel = sifter.getItem(ElectricSifterBlockEntity.INPUT).getCount();
            ElectricSifterBlockEntity loaded = reload(helper, at, ElectricSifterBlockEntity.class);
            check(helper, loaded.getItem(ElectricSifterBlockEntity.INPUT).getCount() == gravel
                    && loaded.getItem(ElectricSifterBlockEntity.GEAR).is(ModItems.VELARIUM_SORTER_GEAR.get()), "its gravel and gear kept");
            loaded.setItem(ElectricSifterBlockEntity.INPUT, ItemStack.EMPTY);
            for (int slot = ElectricSifterBlockEntity.FIRST_RESULT; slot < ElectricSifterBlockEntity.FIRST_RESULT + ElectricSifterBlockEntity.RESULTS; slot++) {
                loaded.setItem(slot, ItemStack.EMPTY);
            }
        });
        helper.runAfterDelay(12, () -> {
            ElectricSifterBlockEntity now = helper.getBlockEntity(at, ElectricSifterBlockEntity.class);
            boolean came = false;
            for (int slot = ElectricSifterBlockEntity.FIRST_RESULT; slot < ElectricSifterBlockEntity.FIRST_RESULT + ElectricSifterBlockEntity.RESULTS; slot++) {
                came |= !now.getItem(slot).isEmpty();
            }
            check(helper, came, "what waited comes out into its emptied slots");
            check(helper, !saved(helper, now).contains("pending"), "and nothing waits any more");
            helper.succeed();
        });
    }

    /**
     * A Wire Drawer part of the way through an ingot goes on from there; a part of a tick (a datapack's gear at a speed
     * between whole ones) is kept as it is, not cut to whole ticks.
     */
    static void wireDrawer(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, TecBlocks.WIRE_DRAWER.get());
        WireDrawerBlockEntity drawer = helper.getBlockEntity(at, WireDrawerBlockEntity.class);
        full(drawer);
        drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(Items.COPPER_INGOT, 3));
        helper.runAfterDelay(10, () -> {
            int along = drawer.guiProgress();
            check(helper, along > 0 && along < WireDrawerBlockEntity.job(), "part of an ingot drawn: " + along);
            WireDrawerBlockEntity loaded = reload(helper, at, WireDrawerBlockEntity.class);
            check(helper, loaded.guiProgress() == along, "loaded, as far along: " + loaded.guiProgress() + " of " + along);
            var registries = helper.getLevel().registryAccess();
            CompoundTag tag = loaded.saveWithoutMetadata(registries);
            tag.putDouble("progress", 12.5);
            loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
            WireDrawerBlockEntity again = reload(helper, at, WireDrawerBlockEntity.class);
            double kept = saved(helper, again).getDoubleOr("progress", -1);
            check(helper, kept == 12.5, "twelve and a half ticks' work saved as that: " + kept);
            helper.succeed();
        });
    }

    /** An Auto Crafter mid-craft keeps its pattern, stock, gear and progress, works out its recipe again and crafts on. */
    static void autoCrafter(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        TecGameTests.fullChest(helper, at.below());
        helper.setBlock(at, TecBlocks.AUTO_CRAFTER.get());
        AutoCrafterBlockEntity crafter = helper.getBlockEntity(at, AutoCrafterBlockEntity.class);
        full(crafter);
        List<ItemStack> nuggets = new ArrayList<>();
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            nuggets.add(new ItemStack(Items.GOLD_NUGGET));
        }
        crafter.setPattern(nuggets);
        crafter.stockUp(new ItemStack(Items.GOLD_NUGGET, 18));
        crafter.setItem(AutoCrafterBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        helper.runAfterDelay(4, () -> {
            int along = crafter.guiProgress();
            int stock = countIn(crafter, Items.GOLD_NUGGET);
            check(helper, along > 0 && along < AutoCrafterBlockEntity.job(), "part of a craft done: " + along);
            AutoCrafterBlockEntity loaded = reload(helper, at, AutoCrafterBlockEntity.class);
            check(helper, loaded.guiProgress() == along, "loaded, as far along: " + loaded.guiProgress() + " of " + along);
            check(helper, countIn(loaded, Items.GOLD_NUGGET) == stock && loaded.pattern().getItem(4).is(Items.GOLD_NUGGET),
                    "its stock and pattern kept");
            check(helper, loaded.getItem(AutoCrafterBlockEntity.GEAR).is(ModItems.GOLD_SORTER_GEAR.get()), "and its gear");
        });
        helper.succeedWhen(() -> {
            AutoCrafterBlockEntity now = helper.getBlockEntity(at, AutoCrafterBlockEntity.class);
            check(helper, now.result().is(Items.GOLD_INGOT), "its recipe worked out again: " + now.result());
            check(helper, countIn(now, Items.GOLD_INGOT) == 2, "and both sets crafted: " + countIn(now, Items.GOLD_INGOT));
        });
    }

    static void fishing(GameTestHelper helper) {
        FishingMachineBlockEntity machine = FishingTests.machine(helper, true);
        machine.keepExperience(3.0F);
        helper.runAfterDelay(10, () -> {
            int along = machine.guiProgress();
            int experience = machine.experienceStored();
            ItemStack rod = machine.getItem(FishingMachineBlockEntity.ROD).copy();
            check(helper, along > 0 && experience > 0, "a bite waited for and a catch's experience kept: " + along + ", " + experience);
            FishingMachineBlockEntity loaded = reload(helper, FishingTests.AT, FishingMachineBlockEntity.class);
            check(helper, loaded.guiProgress() == along, "loaded, as far along: " + loaded.guiProgress() + " of " + along);
            check(helper, loaded.experienceStored() == experience, "its liquid experience kept: " + loaded.experienceStored());
            check(helper, ItemStack.matches(loaded.getItem(FishingMachineBlockEntity.ROD), rod), "and its rod, enchantments and all");
            helper.succeed();
        });
    }

    static void brewer(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, TecBlocks.AUTO_BREWER.get());
        AutoBrewerBlockEntity brewer = helper.getBlockEntity(at, AutoBrewerBlockEntity.class);
        full(brewer);
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            brewer.setItem(i, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        }
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART, 2));
        brewer.setPowerStep(1);
        helper.runAfterDelay(10, () -> {
            int along = brewer.guiProgress();
            check(helper, along > 0, "brewing begun: " + along);
            AutoBrewerBlockEntity loaded = reload(helper, at, AutoBrewerBlockEntity.class);
            check(helper, loaded.powerStep() == 1, "its power setting kept: " + loaded.powerStep());
            check(helper, loaded.guiProgress() == along, "as far along: " + loaded.guiProgress() + " of " + along);
            check(helper, ItemStack.matches(loaded.getItem(0), PotionContents.createItemStack(Items.POTION, Potions.WATER))
                    && loaded.getItem(AutoBrewerBlockEntity.INGREDIENT).getCount() == 2, "its bottles and ingredient kept");
            helper.succeed();
        });
    }

    static void enchanter(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, TecBlocks.ENCHANTER.get());
        EnchanterBlockEntity machine = helper.getBlockEntity(at, EnchanterBlockEntity.class);
        full(machine);
        Tanks.set((FluidStacksResourceHandler) machine.fluids(), ExperienceFluids.SOURCE.get(), 10_000);
        machine.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.BOOK));
        machine.setItem(EnchanterBlockEntity.LAPIS, new ItemStack(Items.LAPIS_LAZULI, 3));
        helper.runAfterDelay(10, () -> {
            int along = machine.guiProgress();
            int experience = machine.experience();
            check(helper, along > 0, "a job begun: " + along);
            EnchanterBlockEntity loaded = reload(helper, at, EnchanterBlockEntity.class);
            check(helper, loaded.experience() == experience, "its liquid experience kept: " + loaded.experience() + " of " + experience);
            check(helper, loaded.guiProgress() == along, "as far along: " + loaded.guiProgress() + " of " + along);
            check(helper, loaded.getItem(EnchanterBlockEntity.INPUT).is(Items.BOOK)
                    && loaded.getItem(EnchanterBlockEntity.LAPIS).getCount() == 3, "its book and lapis kept");
            helper.succeed();
        });
    }

    static void feeder(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, TecBlocks.FEEDER.get());
        FeederBlockEntity feeder = helper.getBlockEntity(at, FeederBlockEntity.class);
        UUID owner = UUID.randomUUID();
        feeder.setOwner(owner);
        feeder.setItem(0, new ItemStack(Items.WHEAT, 12));
        feeder.setItem(4, new ItemStack(Items.CARROT, 5));
        FeederBlockEntity loaded = reload(helper, at, FeederBlockEntity.class);
        check(helper, loaded.getItem(0).is(Items.WHEAT) && loaded.getItem(0).getCount() == 12 && loaded.getItem(4).getCount() == 5,
                "its food kept, slot by slot");
        check(helper, owner.equals(loaded.owner()), "and its owner, whose hand it feeds with");
        helper.succeed();
    }

    // ---- lines ----

    /**
     * Two poles wired, charge in one's stores, an owner: loaded anew, the wire is tied at both ends, the charge and owner
     * kept, and they are one line again. A client is told the wires (it draws them), not the owner.
     */
    static void poles(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 2, 1);
        BlockPos b = new BlockPos(5, 2, 1);
        place(helper, a, TecBlocks.UTILITY_POLE.get().defaultBlockState());
        place(helper, b, TecBlocks.UTILITY_POLE.get().defaultBlockState());
        UtilityPoleBlockEntity first = helper.getBlockEntity(a, UtilityPoleBlockEntity.class);
        check(helper, first.connect(helper.getBlockEntity(b, UtilityPoleBlockEntity.class)) == UtilityPoleBlockEntity.Tie.TIED, "the poles are wired");
        UUID owner = UUID.randomUUID();
        first.setOwner(owner);
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, first.energy(Direction.EAST).insert(1_500, transaction) == 1_500, "its sides take 1,500 FE");
            check(helper, first.energy(Direction.DOWN).insert(700, transaction) == 700, "its foot 700");
            transaction.commit();
        }
        UtilityPoleBlockEntity loaded = reload(helper, a, UtilityPoleBlockEntity.class);
        BlockPos far = helper.absolutePos(b);
        check(helper, loaded.wires().equals(List.of(far)), "its wire kept: " + loaded.wires());
        check(helper, helper.getBlockEntity(b, UtilityPoleBlockEntity.class).wires().equals(List.of(helper.absolutePos(a))), "tied at the far end");
        check(helper, loaded.energy(Direction.EAST).getAmountAsLong() == 1_500 && loaded.energy(Direction.DOWN).getAmountAsLong() == 700,
                "both stores' charge kept");
        check(helper, owner.equals(loaded.owner()), "its owner kept");
        check(helper, loaded.network(helper.getLevel()).size() == 2, "and the two are one line again");
        CompoundTag update = loaded.getUpdateTag(helper.getLevel().registryAccess());
        check(helper, update.contains("wires") && !update.contains("owner"), "a client is told its wires, not its owner: " + update.keySet());
        UtilityPoleBlockEntity seen = asClientsSee(helper, loaded, UtilityPoleBlockEntity.class);
        check(helper, seen.wires().equals(List.of(far)) && seen.owner() == null, "a client draws the wire: " + seen.wires());
        helper.succeed();
    }

    static void anchors(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(1, 1, 5);
        ZiplineTests.anchor(helper, a);
        ZiplineTests.anchor(helper, b);
        check(helper, ZiplineTests.anchorAt(helper, a).connect(ZiplineTests.anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.TIED,
                "the anchors take a cable");
        ZiplineAnchorBlockEntity loaded = reload(helper, a, ZiplineAnchorBlockEntity.class);
        BlockPos far = helper.absolutePos(b);
        check(helper, loaded.cables().equals(List.of(far)), "its cable kept: " + loaded.cables());
        check(helper, ZiplineTests.anchorAt(helper, b).cables().equals(List.of(helper.absolutePos(a))), "made fast at the far end");
        ZiplineAnchorBlockEntity seen = asClientsSee(helper, loaded, ZiplineAnchorBlockEntity.class);
        check(helper, seen.cables().equals(List.of(far)), "a client draws the cable: " + seen.cables());
        helper.succeed();
    }

    // ---- power ----

    /** A Large Battery full at two billion FE, a Battery one short of its billion, a redstone mode and an owner: all kept. */
    static void batteries(GameTestHelper helper) {
        BlockPos large = new BlockPos(1, 1, 1);
        BlockState state = TecBlocks.LARGE_BATTERY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH);
        helper.setBlock(large, state);
        helper.setBlock(large.above(), state.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER));
        BatteryBlockEntity big = helper.getBlockEntity(large, BatteryBlockEntity.class);
        big.energy().set(BatteryBlockEntity.LARGE_CAPACITY);
        UUID owner = UUID.randomUUID();
        big.setOwner(owner);
        big.setRedstoneMode(RedstoneMode.NEVER);
        BlockPos single = new BlockPos(4, 1, 1);
        helper.setBlock(single, TecBlocks.BATTERY.get());
        helper.getBlockEntity(single, BatteryBlockEntity.class).energy().set(BatteryBlockEntity.CAPACITY - 1);
        BatteryBlockEntity bigLoaded = reload(helper, large, BatteryBlockEntity.class);
        check(helper, bigLoaded.energy().getAmountAsLong() == BatteryBlockEntity.LARGE_CAPACITY
                && bigLoaded.energy().getCapacityAsLong() == BatteryBlockEntity.LARGE_CAPACITY,
                "two billion FE kept, of two billion: " + bigLoaded.energy().getAmountAsLong());
        check(helper, bigLoaded.redstoneMode() == RedstoneMode.NEVER && owner.equals(bigLoaded.owner()), "its mode and owner kept");
        BatteryBlockEntity singleLoaded = reload(helper, single, BatteryBlockEntity.class);
        check(helper, singleLoaded.energy().getAmountAsLong() == BatteryBlockEntity.CAPACITY - 1, "and to the FE: "
                + singleLoaded.energy().getAmountAsLong());
        helper.succeed();
    }

    private static void pour(GameTestHelper helper, BlockPos pos, Fluid fluid, int amount) {
        var handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), null);
        check(helper, handler != null, "it takes liquids");
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, handler.insert(FluidResource.of(fluid), amount, transaction) == amount, "it should take " + amount + " mB");
            transaction.commit();
        }
    }

    // ---- Nookworks' machines ----

    /**
     * What the add-on fits into Nookworks' machines is its attachment, saved under its own name: a Crusher's gear, an
     * Electric Furnace's and a Sealed Retort's power settings, a worn electrode in an Electrolytic Cell - each back as it
     * was, and working (the gear's pace). A machine with nothing fitted and at x1 has nothing of the add-on's saved.
     */
    static void fitted(GameTestHelper helper) {
        BlockPos crusherPos = new BlockPos(1, 2, 1);
        BlockPos furnacePos = new BlockPos(3, 2, 1);
        BlockPos cellPos = new BlockPos(5, 2, 1);
        BlockPos retortPos = new BlockPos(1, 2, 4);
        BlockPos plainPos = new BlockPos(5, 2, 4);
        helper.setBlock(crusherPos, ModBlocks.CRUSHER.get());
        helper.setBlock(furnacePos, ModBlocks.ELECTRIC_FURNACE.get());
        helper.setBlock(cellPos, ModBlocks.ELECTROLYTIC_CELL.get());
        helper.setBlock(retortPos, ModBlocks.RETORT.get());
        helper.setBlock(plainPos, ModBlocks.CRUSHER.get());
        upgrades(helper, crusherPos).setPart(new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        upgrades(helper, furnacePos).setPower(4);
        ItemStack electrode = new ItemStack(TecItems.IRON_ELECTRODE.get());
        electrode.setDamageValue(5);
        upgrades(helper, cellPos).setPart(electrode);
        upgrades(helper, retortPos).setPower(2);
        MachineUpgrades plain = upgrades(helper, plainPos);
        plain.setPart(new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        plain.setPart(ItemStack.EMPTY); // fitted, then taken out again

        CrusherBlockEntity crusher = reload(helper, crusherPos, CrusherBlockEntity.class);
        check(helper, fittedIn(crusher).part().is(ModItems.GOLD_SORTER_GEAR.get()), "the Crusher's gear kept");
        int[] time = new int[1];
        MachineContext.run(crusher, () -> time[0] = MachineTuning.time(CrusherBlockEntity.TICKS_PER_ITEM));
        check(helper, time[0] == CrusherBlockEntity.TICKS_PER_ITEM / 2, "and it works at the gear's pace: " + time[0]);
        ElectricFurnaceBlockEntity furnace = reload(helper, furnacePos, ElectricFurnaceBlockEntity.class);
        check(helper, fittedIn(furnace).power() == 4 && Upgrades.factor(furnace).speed() == 16.0, "the furnace's x16 kept");
        ElectrolyticCellBlockEntity cell = reload(helper, cellPos, ElectrolyticCellBlockEntity.class);
        ItemStack kept = fittedIn(cell).part();
        check(helper, kept.is(TecItems.IRON_ELECTRODE.get()) && kept.getDamageValue() == 5, "the electrode kept, worn as it was: " + kept);
        RetortBlockEntity retort = reload(helper, retortPos, RetortBlockEntity.class);
        check(helper, fittedIn(retort).power() == 2, "the Retort's x4 kept");
        CompoundTag plainSaved = saved(helper, helper.getBlockEntity(plainPos, CrusherBlockEntity.class));
        check(helper, !plainSaved.getCompoundOrEmpty("neoforge:attachments").contains("nooktech:machine_upgrades"),
                "a machine with nothing fitted keeps nothing of the add-on's: " + plainSaved.keySet());
        reload(helper, plainPos, CrusherBlockEntity.class);
        helper.succeed();
    }

    private static MachineUpgrades upgrades(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(pos)).getData(TecAttachments.UPGRADES.get());
    }

    private static MachineUpgrades fittedIn(BlockEntity machine) {
        MachineUpgrades fitted = machine.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        return fitted == null ? new MachineUpgrades() : fitted;
    }

    // ---- items and entities ----

    /**
     * Where a Wire Coil's wire or a Zipline Cable's cable was started (the add-on's component) is kept on the item through
     * a save and sent whole to a client, which draws the line from there; so is a Large Battery's two billion FE.
     */
    static void items(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GlobalPos start = GlobalPos.of(level.dimension(), helper.absolutePos(new BlockPos(1, 2, 1)));
        ItemStack coil = new ItemStack(TecItems.WIRE_COIL.get(), 3);
        coil.set(TecComponents.WIRE_START.get(), start);
        ItemStack cable = new ItemStack(TecItems.ZIPLINE_CABLE.get(), 2);
        cable.set(TecComponents.WIRE_START.get(), start);
        ItemStack battery = new ItemStack(TecItems.LARGE_BATTERY.get());
        battery.set(ModDataComponents.HELD_ENERGY.get(), BatteryBlockEntity.LARGE_CAPACITY);
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (ItemStack stack : List.of(coil, cable, battery)) {
            Tag tag = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
            ItemStack back = ItemStack.CODEC.parse(ops, tag).getOrThrow();
            check(helper, ItemStack.matches(stack, back), stack.getItem() + " saved and read back is the same: " + back);
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            ItemStack.STREAM_CODEC.encode(buffer, stack);
            ItemStack sent = ItemStack.STREAM_CODEC.decode(buffer);
            check(helper, ItemStack.matches(stack, sent), stack.getItem() + " sent to a client is the same: " + sent);
        }
        check(helper, start.equals(ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, coil).getOrThrow()).getOrThrow()
                .get(TecComponents.WIRE_START.get())), "the start kept, dimension and all");
        check(helper, BatteryItem.charge(ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, battery).getOrThrow()).getOrThrow())
                == BatteryBlockEntity.LARGE_CAPACITY, "two billion FE kept on the item");
        helper.succeed();
    }

    /**
     * A trolley in the middle of a ride, saved (as it is when the server stops with its rider on it, who comes back on
     * it) and read into a new one: the same cable, the same place along it, the same pace.
     */
    static void trolley(GameTestHelper helper) {
        ServerPlayer player = ZiplineTests.hookedOn(helper);
        var server = helper.getLevel().getServer();
        TecGameTests.afterTest(helper, () -> {
            if (server.getPlayerList().getPlayer(player.getUUID()) == player) {
                server.getPlayerList().remove(player);
            }
        });
        ZiplineTrolley trolley = (ZiplineTrolley) player.getVehicle();
        helper.runAfterDelay(5, () -> {
            check(helper, player.getVehicle() == trolley && trolley.speed() > 0, "the ride should be under way");
            ProblemReporter.Collector problems = new ProblemReporter.Collector();
            TagValueOutput output = TagValueOutput.createWithContext(problems, helper.getLevel().registryAccess());
            check(helper, trolley.saveAsPassenger(output), "a trolley is saved");
            CompoundTag tag = output.buildResult();
            ZiplineTrolley copy = TecEntities.ZIPLINE_TROLLEY.get().create(helper.getLevel(), EntitySpawnReason.LOAD);
            check(helper, copy != null, "a trolley can be made to load into");
            copy.load(TagValueInput.create(problems, helper.getLevel().registryAccess(), tag));
            check(helper, !problems.hasAnyProblems(), "saved and read without problems: " + problems.getTreeReport());
            check(helper, copy.from().equals(trolley.from()) && copy.to().equals(trolley.to()), "on the same cable, the same way");
            check(helper, copy.along() == trolley.along() && copy.speed() == trolley.speed(), "as far along it, as fast: "
                    + copy.along() + " / " + trolley.along() + ", " + copy.speed() + " / " + trolley.speed());
            check(helper, copy.position().distanceTo(trolley.position()) < 1.0E-6, "where it was");
            helper.succeed();
        });
    }

    // ---- keepers ----

    /**
     * Keepers broken by a bare hand and set down again by hand (the item placed, as a player places it): a Battery and a
     * Large Battery hold their charge again, a Tar Still its coal tar.
     */
    static void keepers(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        BlockPos single = new BlockPos(1, 1, 1);
        helper.setBlock(single, TecBlocks.BATTERY.get());
        helper.getBlockEntity(single, BatteryBlockEntity.class).energy().set(400_000_000);
        BlockPos large = new BlockPos(3, 1, 1);
        BlockState state = TecBlocks.LARGE_BATTERY.get().defaultBlockState();
        helper.setBlock(large, state);
        helper.setBlock(large.above(), state.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER));
        helper.getBlockEntity(large, BatteryBlockEntity.class).energy().set(1_500_000_000);
        BlockPos stillPos = new BlockPos(5, 1, 1);
        helper.setBlock(stillPos, TecBlocks.TAR_STILL.get());
        pour(helper, stillPos, dev.nooktech.registry.TecFluids.COAL_TAR.get(), 3_000);

        ItemStack battery = breakAndPickUp(helper, player, single, TecItems.BATTERY.get());
        ItemStack largeBattery = breakAndPickUp(helper, player, large, TecItems.LARGE_BATTERY.get());
        ItemStack still = breakAndPickUp(helper, player, stillPos, TecItems.TAR_STILL.get());
        check(helper, BatteryItem.charge(battery) == 400_000_000 && BatteryItem.charge(largeBattery) == 1_500_000_000,
                "the batteries' items keep their charge");

        setDown(helper, player, battery, single);
        setDown(helper, player, largeBattery, large);
        setDown(helper, player, still, stillPos);
        check(helper, helper.getBlockEntity(single, BatteryBlockEntity.class).energy().getAmountAsLong() == 400_000_000,
                "a Battery set down again holds its charge");
        check(helper, helper.getBlockState(large.above()).is(TecBlocks.LARGE_BATTERY.get())
                && helper.getBlockEntity(large, BatteryBlockEntity.class).energy().getAmountAsLong() == 1_500_000_000,
                "a Large Battery set down again stands two high and holds its charge");
        int tar = helper.getBlockEntity(stillPos, dev.nooktech.tar.TarStillBlockEntity.class).tarStored();
        check(helper, tar == 3_000, "a Tar Still set down again holds its tar: " + tar);
        helper.succeed();
    }

    /** Breaks the block at {@code pos} with a bare hand, as {@code player}, and takes up the {@code item} it drops. */
    private static ItemStack breakAndPickUp(GameTestHelper helper, ServerPlayer player, BlockPos pos, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.destroyBlock(helper.absolutePos(pos));
        List<ItemEntity> dropped = helper.getEntities(EntityTypes.ITEM, pos, 2.0).stream().filter(entity -> entity.getItem().is(item)).toList();
        check(helper, dropped.size() == 1, item + " broken by hand should drop itself once: " + dropped.size());
        ItemStack stack = dropped.get(0).getItem().copy();
        dropped.get(0).discard();
        return stack;
    }

    /** Sets {@code stack} down at {@code pos} as {@code player} does, clicking the top of the block under it. */
    private static void setDown(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos pos) {
        Item item = stack.getItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos under = helper.absolutePos(pos.below());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(under).add(0, 0.5, 0), Direction.UP, under, false);
        check(helper, stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(), item + " should be set down");
        check(helper, item instanceof BlockItem block && helper.getBlockState(pos).is(block.getBlock()), item + " should stand at " + pos);
    }

    private SaveTests() {}
}

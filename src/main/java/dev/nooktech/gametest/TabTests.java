package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.nooktech.centrifuge.CentrifugeBlockEntity;
import dev.nooktech.chunk.ChunkLoaderBlockEntity;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.dye.DyeWorksBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.kinetic.MotorMenu;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nooktech.steel.ConverterBlockEntity;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nooktech.carving.PumpkinCarverBlockEntity;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nooktech.upgrade.UpgradeSlot;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineMenu;
import dev.nookworks.menu.tab.LiquidTab;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabSlot;
import dev.nookworks.oil.OilFluids;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * The machine screens' tabs (Nookworks' Settings, Liquid and Add-on, its next version), on the add-on's own screens and
 * its parts on Nookworks': the Liquid tab filling a bucket or bottle from any tank of liquid and pouring one only into a
 * tank the machine shows flowing in, by the rule of Nookworks' own machines; what is left in it given back as the
 * screen closes; a part fitted in the Add-on tab only while the tab is open; and a machine saved before the parts moved
 * there loading with its part in place, shown in the tab.
 */
final class TabTests {
    private TabTests() {}

    static void register() {
        test("tabs_liquid_tab_pours_coal_tar_into_the_tar_still_and_fills_from_any_of_its_tanks", TabTests::tarStill);
        test("tabs_liquid_tab_opens_on_what_the_tar_still_makes_not_on_its_tar", TabTests::madeFirst);
        test("jade_names_an_empty_tank_by_the_liquid_it_takes", TabTests::jadeTanks);
        test("tabs_liquid_tab_pours_benzene_and_methanol_into_the_dye_works_and_draws_them_back", TabTests::dyeWorks);
        test("tabs_liquid_tab_pours_experience_into_the_enchanter_and_draws_it_back_and_turns_water_away", TabTests::enchanter);
        test("tabs_liquid_tab_fills_from_the_centrifuge_the_coke_oven_and_the_fishing_machine_and_pours_into_none", TabTests::drawOnly);
        test("tabs_liquid_tab_gives_back_what_is_left_as_the_screen_closes", TabTests::giveBack);
        test("tabs_addon_part_fitted_and_shift_clicked_only_while_its_tab_is_open", TabTests::parts);
        test("tabs_motor_keeps_its_redstone_in_settings_and_its_gear_in_the_addon_tab", TabTests::motor);
        test("tabs_machines_saved_before_the_tabs_keep_their_parts_shown_in_the_addon_tab", TabTests::oldSaves);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static <T extends TecMachineBlockEntity> TecMachineMenu menu(ServerPlayer player, T machine) {
        return new TecMachineMenu(1, player.getInventory(), machine.layout(), machine, TecMachineMenu.data(machine), machine);
    }

    /** The menu's slot showing slot {@code slot} of {@code player}'s inventory. */
    private static int inventorySlot(net.minecraft.world.inventory.AbstractContainerMenu menu, ServerPlayer player, int slot) {
        for (Slot shown : menu.slots) {
            if (shown.container == player.getInventory() && shown.getContainerSlot() == slot) {
                return shown.index;
            }
        }
        throw new IllegalStateException("no slot " + slot + " of the inventory");
    }

    private static LiquidTab liquid(GameTestHelper helper, TecMachineMenu menu) {
        LiquidTab liquid = menu.tabs().liquid();
        check(helper, liquid != null && menu.tabs().has(MachineTab.LIQUID), menu.layout().name() + " should have a Liquid tab");
        return liquid;
    }

    /**
     * {@code in} put in the Liquid tab's slot {@code which} and left there a transfer's length (LiquidTab.TICKS of the
     * player's ticks, which Nookworks runs for an open machine screen); what the slot then holds, taken out.
     */
    private static ItemStack work(ServerPlayer player, TecMachineMenu menu, int which, ItemStack in) {
        LiquidTab liquid = menu.tabs().liquid();
        Slot slot = liquid.slot(which);
        slot.set(in);
        for (int i = 0; i < LiquidTab.TICKS; i++) {
            menu.tabs().tick(player);
        }
        ItemStack out = slot.getItem();
        slot.set(ItemStack.EMPTY);
        return out;
    }

    /**
     * The Tar Still: a bucket or bottle of coal tar poured into its tar (the tank its screen shows flowing in), never one of
     * creosote oil or benzene; any of its three drawn into an empty bottle, as on Nookworks' machines - its tar first, the
     * first that holds some, then creosote oil and benzene chosen by the tab's buttons; a bucket left empty with under a
     * bucket's worth.
     */
    static void tarStill(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        ServerPlayer player = player(helper);
        TecMachineMenu menu = menu(player, still);
        LiquidTab liquid = liquid(helper, menu);
        Slot pour = liquid.slot(LiquidTab.POUR);
        check(helper, liquid.pours() && pour.mayPlace(new ItemStack(TecFluids.COAL_TAR_BUCKET.get()))
                && pour.mayPlace(new ItemStack(TecFluids.COAL_TAR_BOTTLE.get())), "its bottom slot takes coal tar");
        check(helper, !pour.mayPlace(new ItemStack(TecFluids.CREOSOTE_OIL_BOTTLE.get())) && !pour.mayPlace(new ItemStack(TecFluids.BENZENE_BUCKET.get()))
                && !pour.mayPlace(new ItemStack(Items.WATER_BUCKET)) && !pour.mayPlace(new ItemStack(Items.BUCKET)),
                "but not what it makes, water or an empty bucket");
        ItemStack back = work(player, menu, LiquidTab.POUR, new ItemStack(TecFluids.COAL_TAR_BUCKET.get()));
        check(helper, back.is(Items.BUCKET) && still.tarStored() == 1_000, "a bucket of tar poured in, the bucket back: " + back + ", " + still.tarStored());
        back = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.GLASS_BOTTLE));
        check(helper, back.is(TecFluids.COAL_TAR_BOTTLE.get()) && still.tarStored() == 1_000 - TecFluids.BOTTLE && liquid.drawable(0),
                "its tar drawn back into a bottle, as an input of Nookworks' machines is: " + back + ", " + still.tarStored());
        still.primeCreosote(500);
        check(helper, menu.clickMenuButton(player, MenuTabs.BUTTON_LIQUID_CHOICE + 1), "creosote oil chosen at the tab's button");
        back = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.GLASS_BOTTLE));
        check(helper, back.is(TecFluids.CREOSOTE_OIL_BOTTLE.get()) && still.creosoteStored() == 500 - TecFluids.BOTTLE,
                "an empty bottle filled with creosote oil: " + back + ", " + still.creosoteStored());
        still.primeBenzene(500);
        check(helper, menu.clickMenuButton(player, MenuTabs.BUTTON_LIQUID_CHOICE + 2), "benzene chosen at the tab's button");
        menu.tabs().tick(player);
        check(helper, liquid.chosen() == 2 && liquid.drawableCount() == 3, "with three to choose from, benzene chosen: " + liquid.chosen());
        back = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.GLASS_BOTTLE));
        check(helper, back.is(TecFluids.BENZENE_BOTTLE.get()) && still.benzeneStored() == 500 - TecFluids.BOTTLE,
                "then filled with benzene: " + back + ", " + still.benzeneStored());
        back = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.BUCKET));
        check(helper, back.is(Items.BUCKET) && still.benzeneStored() == 500 - TecFluids.BOTTLE, "a bucket waits for a bucket's worth: " + back);
        helper.succeed();
    }

    /**
     * The Tar Still's tab opened with tar and what it made in it: the top slot draws what it made (the user, 2026-12-22:
     * it stood on the coal tar, what was put in), the first of them that holds some; its tar while that is all there is;
     * and the one the player picks at a button, the tar too, from then on.
     */
    static void madeFirst(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        ServerPlayer player = player(helper);
        TecMachineMenu menu = menu(player, still);
        LiquidTab liquid = liquid(helper, menu);
        work(player, menu, LiquidTab.POUR, new ItemStack(TecFluids.COAL_TAR_BUCKET.get()));
        menu.tabs().tick(player);
        check(helper, liquid.drawableCount() == 1 && liquid.chosen() == 0, "with tar alone, its tar: " + liquid.chosen());
        still.primeBenzene(500);
        menu.tabs().tick(player);
        check(helper, liquid.drawableCount() == 2 && liquid.chosen() == 2, "benzene made: the benzene, not the tar: " + liquid.chosen());
        still.primeCreosote(500);
        menu.tabs().tick(player);
        check(helper, liquid.drawableCount() == 3 && liquid.chosen() == 1, "both made: the first of them, creosote oil: " + liquid.chosen());
        ItemStack back = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.GLASS_BOTTLE));
        check(helper, back.is(TecFluids.CREOSOTE_OIL_BOTTLE.get()) && still.tarStored() == 1_000, "a bottle put in fills with creosote oil: " + back);
        check(helper, menu.clickMenuButton(player, MenuTabs.BUTTON_LIQUID_CHOICE), "the tar picked at its button");
        menu.tabs().tick(player);
        check(helper, liquid.chosen() == 0, "then the tar, as picked: " + liquid.chosen());
        // a machine that only takes liquids in is as it was: the first that holds some
        helper.setBlock(pos.east(2), TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity works = helper.getBlockEntity(pos.east(2), DyeWorksBlockEntity.class);
        TecMachineMenu dye = menu(player, works);
        work(player, dye, LiquidTab.POUR, new ItemStack(ModOil.METHANOL_BUCKET.get()));
        dye.tabs().tick(player);
        check(helper, dye.tabs().liquid().chosen() == 1, "the Dye Works with methanol alone: its methanol: " + dye.tabs().liquid().chosen());
        helper.succeed();
    }

    /**
     * The Dye Works: a bucket of methanol and a bottle of benzene poured in, coal tar refused; both drawn back out again, a
     * bucket of the methanol chosen at the tab's button and a bottle of the benzene, as Nookworks' machines give back their
     * inputs.
     */
    static void dyeWorks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TecBlocks.DYE_WORKS.get());
        DyeWorksBlockEntity works = helper.getBlockEntity(pos, DyeWorksBlockEntity.class);
        ServerPlayer player = player(helper);
        TecMachineMenu menu = menu(player, works);
        LiquidTab liquid = liquid(helper, menu);
        ItemStack back = work(player, menu, LiquidTab.POUR, new ItemStack(ModOil.METHANOL_BUCKET.get()));
        check(helper, back.is(Items.BUCKET) && works.methanolStored() == 1_000, "a bucket of methanol poured in: " + works.methanolStored());
        back = work(player, menu, LiquidTab.POUR, new ItemStack(TecFluids.BENZENE_BOTTLE.get()));
        check(helper, back.is(Items.GLASS_BOTTLE) && works.benzeneStored() == TecFluids.BOTTLE, "a bottle of benzene poured in: " + works.benzeneStored());
        check(helper, !liquid.slot(LiquidTab.POUR).mayPlace(new ItemStack(TecFluids.COAL_TAR_BUCKET.get())), "coal tar is refused");
        menu.tabs().tick(player); // what holds something to draw is worked out at the start of a tick
        check(helper, liquid.drawableCount() == 2 && liquid.chosen() == 0, "both to draw, the benzene first: " + liquid.drawableCount());
        check(helper, menu.clickMenuButton(player, MenuTabs.BUTTON_LIQUID_CHOICE + 1), "methanol chosen at the tab's button");
        back = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.BUCKET));
        check(helper, back.is(ModOil.METHANOL_BUCKET.get()) && works.methanolStored() == 0, "a bucket of methanol drawn back: " + back);
        back = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.GLASS_BOTTLE));
        check(helper, back.is(TecFluids.BENZENE_BOTTLE.get()) && works.benzeneStored() == 0, "and the benzene, the one left: " + back);
        helper.succeed();
    }

    /** The Enchanter: a bucket of liquid experience poured in, water refused; the experience drawn back into a bucket. */
    static void enchanter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TecBlocks.ENCHANTER.get());
        EnchanterBlockEntity machine = helper.getBlockEntity(pos, EnchanterBlockEntity.class);
        ServerPlayer player = player(helper);
        TecMachineMenu menu = menu(player, machine);
        LiquidTab liquid = liquid(helper, menu);
        check(helper, !liquid.slot(LiquidTab.POUR).mayPlace(new ItemStack(Items.WATER_BUCKET)), "water is refused");
        ItemStack back = work(player, menu, LiquidTab.POUR, new ItemStack(ModItems.EXPERIENCE_BUCKET.get()));
        check(helper, back.is(Items.BUCKET) && machine.experience() == 1_000 && menu.tankAmount(0) == 1_000,
                "a bucket of liquid experience poured in: " + machine.experience());
        back = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.BUCKET));
        check(helper, back.is(ModItems.EXPERIENCE_BUCKET.get()) && machine.experience() == 0, "and drawn back: " + back);
        helper.succeed();
    }

    /**
     * The Centrifuge's vegetable oil, the Coke Oven's coal tar and the Fishing Machine's experience, which they make: drawn
     * into a bucket or bottle; nothing is poured in (no bottom slot).
     */
    static void drawOnly(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        List<String> wrong = new ArrayList<>();
        record Case(Block block, BlockPos pos, net.minecraft.world.level.material.Fluid fluid, Item bucket, Item bottle) {}
        for (Case c : List.of(new Case(TecBlocks.CENTRIFUGE.get(), new BlockPos(1, 1, 1), OilFluids.SOURCE.get(), ModOil.VEGETABLE_OIL_BUCKET.get(),
                        ModOil.VEGETABLE_OIL_BOTTLE.get()),
                new Case(TecBlocks.COKE_OVEN.get(), new BlockPos(3, 1, 1), TecFluids.COAL_TAR.get(), TecFluids.COAL_TAR_BUCKET.get(),
                        TecFluids.COAL_TAR_BOTTLE.get()),
                new Case(TecBlocks.FISHING_MACHINE.get(), new BlockPos(5, 1, 1), ExperienceFluids.SOURCE.get(), ModItems.EXPERIENCE_BUCKET.get(),
                        ModItems.LIQUID_EXPERIENCE_BOTTLE.get()))) {
            helper.setBlock(c.pos(), c.block());
            TecMachineBlockEntity machine = helper.getBlockEntity(c.pos(), TecMachineBlockEntity.class);
            String name = machine.layout().name();
            FluidStacksResourceHandler tank = (FluidStacksResourceHandler) machine.gaugeTank(0);
            Tanks.set(tank, c.fluid(), 1_000);
            TecMachineMenu menu = menu(player, machine);
            LiquidTab liquid = liquid(helper, menu);
            menu.tabs().setOpen(MachineTab.LIQUID);
            if (liquid.pours() || liquid.slot(LiquidTab.POUR).isActive()) {
                wrong.add(name + ": a bottom slot shown");
            }
            ItemStack bucket = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.BUCKET));
            int afterBucket = tank.getAmountAsInt(0);
            Tanks.set(tank, c.fluid(), 400);
            ItemStack bottle = work(player, menu, LiquidTab.DRAW, new ItemStack(Items.GLASS_BOTTLE));
            int left = tank.getAmountAsInt(0);
            if (!bucket.is(c.bucket()) || afterBucket != 0 || !bottle.is(c.bottle()) || left != 400 - TecFluids.BOTTLE) {
                wrong.add(name + ": filled " + bucket + " and " + bottle + ", " + afterBucket + " and " + left + " mB left");
            }
        }
        check(helper, wrong.isEmpty(), "drawn wrong: " + wrong);
        helper.succeed();
    }

    /** A bucket left in the Liquid tab goes back to the player as the screen closes, as a crafting grid's does. */
    static void giveBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        ServerPlayer player = player(helper);
        player.getInventory().clearContent();
        TecMachineMenu menu = menu(player, still);
        LiquidTab liquid = liquid(helper, menu);
        liquid.slot(LiquidTab.DRAW).set(new ItemStack(Items.BUCKET));
        liquid.slot(LiquidTab.POUR).set(new ItemStack(TecFluids.COAL_TAR_BOTTLE.get()));
        menu.removed(player);
        check(helper, player.getInventory().countItem(Items.BUCKET) == 1 && player.getInventory().countItem(TecFluids.COAL_TAR_BOTTLE.get()) == 1
                && liquid.slot(LiquidTab.DRAW).getItem().isEmpty() && liquid.slot(LiquidTab.POUR).getItem().isEmpty(),
                "both given back to the player");
        helper.succeed();
    }

    /**
     * A part in the Add-on tab: the Wire Drawer's gear and the Dye Works' copper shift-clicked from the inventory only
     * while the tab is open - one, the rest left - and out again to the inventory; with the tab shut a gear goes between
     * the inventory and the hotbar as anything the machine does not take. Its slot is still the machine's own.
     */
    static void parts(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        List<String> wrong = new ArrayList<>();
        record Case(Block block, BlockPos pos, int slot, ItemStack part) {}
        for (Case c : List.of(new Case(TecBlocks.WIRE_DRAWER.get(), new BlockPos(1, 1, 1), WireDrawerBlockEntity.GEAR,
                        new ItemStack(ModItems.GOLD_SORTER_GEAR.get(), 3)),
                new Case(TecBlocks.DYE_WORKS.get(), new BlockPos(3, 1, 1), DyeWorksBlockEntity.CATALYST,
                        new ItemStack(Items.COPPER_BLOCK.weathering().unaffected(), 3)))) {
            helper.setBlock(c.pos(), c.block());
            TecMachineBlockEntity machine = helper.getBlockEntity(c.pos(), TecMachineBlockEntity.class);
            String name = machine.layout().name();
            player.getInventory().clearContent();
            TecMachineMenu menu = menu(player, machine);
            Slot part = menu.slots.get(c.slot());
            if (!(part instanceof TabSlot tab) || tab.tab() != MachineTab.ADDON || part.getContainerSlot() != c.slot() || part.isActive()) {
                wrong.add(name + ": its part's slot not the machine's, in the shut Add-on tab");
            }
            player.getInventory().setItem(9, c.part().copy());
            int clicked = inventorySlot(menu, player, 9);
            // shift-clicked with its tab shut: the Add-on tab opens and one is fitted (the user, 2026-11-14: Nookworks'
            // tabs, NEEDS section 32), the rest left where it was; again, its fitting full, nothing moves
            menu.clicked(clicked, 0, ContainerInput.QUICK_MOVE, player);
            if (!menu.tabs().isOpen(MachineTab.ADDON) || machine.getItem(c.slot()).getCount() != 1
                    || player.getInventory().getItem(9).getCount() != 2 || !part.isActive()) {
                wrong.add(name + ": shift-clicked with its tab shut, " + machine.getItem(c.slot()) + " fitted, " + player.getInventory().getItem(9)
                        + " left, tab " + menu.tabs().open());
            }
            menu.clicked(clicked, 0, ContainerInput.QUICK_MOVE, player);
            if (machine.getItem(c.slot()).getCount() != 1 || player.getInventory().getItem(9).getCount() != 2) {
                wrong.add(name + ": its fitting full, " + player.getInventory().getItem(9) + " should stay where it was");
            }
            menu.clicked(c.slot(), 0, ContainerInput.QUICK_MOVE, player);
            if (!machine.getItem(c.slot()).isEmpty() || player.getInventory().countItem(c.part().getItem()) != 3) {
                wrong.add(name + ": not shift-clicked out to the inventory: " + machine.getItem(c.slot()));
            }
        }
        check(helper, wrong.isEmpty(), "parts in the Add-on tab wrong: " + wrong);
        helper.succeed();
    }

    /** The Motor's screen, the add-on's: its redstone mode in Settings, its gear's fitting the first slot, in its Add-on tab. */
    static void motor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, ModOil.MOTOR.get());
        ServerPlayer player = player(helper);
        MotorMenu menu = new MotorMenu(1, player.getInventory(), helper.getBlockEntity(pos, dev.nookworks.machine.MotorBlockEntity.class));
        check(helper, menu.tabs().has(MachineTab.SETTINGS) && menu.tabs().has(MachineTab.ADDON) && !menu.tabs().has(MachineTab.LIQUID),
                "Settings and Add-on: " + menu.tabs().shown());
        check(helper, menu.geared() && menu.slots.get(0) instanceof UpgradeSlot gear && gear.tab() == MachineTab.ADDON && !gear.isActive(),
                "its gear's fitting in the Add-on tab");
        player.getInventory().setItem(9, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get(), 2));
        menu.clicked(inventorySlot(menu, player, 9), 0, ContainerInput.QUICK_MOVE, player);
        check(helper, menu.tabs().isOpen(MachineTab.ADDON) && menu.gear().is(ModItems.DIAMOND_SORTER_GEAR.get()) && menu.gear().getCount() == 1
                && player.getInventory().getItem(9).getCount() == 1,
                "shift-clicked with the tab shut, the Add-on tab opens and one is fitted: " + menu.gear());
        helper.succeed();
    }

    /**
     * A machine saved before its part moved to the Add-on tab - its save naming the part's slot by number, as ever -
     * loads with the part in that slot, which its screen shows in the tab: every add-on machine's speed gear and the Dye
     * Works' copper; a Nookworks machine's gear, kept in the add-on's attachment, in its screen's Add-on tab.
     */
    static void oldSaves(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ServerPlayer player = player(helper);
        Map<Block, Integer> parts = new LinkedHashMap<>();
        parts.put(TecBlocks.ELECTRIC_SIFTER.get(), ElectricSifterBlockEntity.GEAR);
        parts.put(TecBlocks.WIRE_DRAWER.get(), WireDrawerBlockEntity.GEAR);
        parts.put(TecBlocks.PUMPKIN_CARVER.get(), PumpkinCarverBlockEntity.GEAR);
        parts.put(TecBlocks.CENTRIFUGE.get(), CentrifugeBlockEntity.GEAR);
        parts.put(TecBlocks.AUTO_CRAFTER.get(), AutoCrafterBlockEntity.GEAR);
        parts.put(TecBlocks.CHUNK_LOADER.get(), ChunkLoaderBlockEntity.GEAR);
        parts.put(TecBlocks.CONVERTER.get(), ConverterBlockEntity.GEAR);
        parts.put(TecBlocks.DYE_WORKS.get(), DyeWorksBlockEntity.CATALYST);
        List<String> wrong = new ArrayList<>();
        int i = 0;
        for (Map.Entry<Block, Integer> entry : parts.entrySet()) {
            BlockPos pos = new BlockPos(i % 6 + 1, 1, i / 6 * 2 + 1);
            i++;
            helper.setBlock(pos, entry.getKey());
            TecMachineBlockEntity machine = helper.getBlockEntity(pos, TecMachineBlockEntity.class);
            int slot = entry.getValue();
            Item item = entry.getKey() == TecBlocks.DYE_WORKS.get() ? Items.COPPER_BLOCK.weathering().unaffected() : ModItems.NETHERITE_SORTER_GEAR.get();
            // as an old world has it: the machine's slots by number, the part in its own
            CompoundTag saved = new CompoundTag();
            ListTag items = new ListTag();
            CompoundTag held = new CompoundTag();
            held.putByte("Slot", (byte) slot);
            held.putString("id", BuiltInRegistries.ITEM.getKey(item).toString());
            held.putInt("count", 1);
            items.add(held);
            saved.put("Items", items);
            machine.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
            String name = machine.layout().name();
            if (!machine.getItem(slot).is(item)) {
                wrong.add(name + ": its part not in slot " + slot + " but " + machine.getItem(slot));
                continue;
            }
            TecMachineMenu menu = menu(player, machine);
            Slot shown = menu.slots.get(slot);
            if (!(shown instanceof TabSlot tab) || tab.tab() != MachineTab.ADDON || !shown.getItem().is(item)) {
                wrong.add(name + ": its part not shown in the Add-on tab");
            }
        }
        BlockPos crusherAt = new BlockPos(3, 1, 5);
        helper.setBlock(crusherAt, ModBlocks.CRUSHER.get());
        CrusherBlockEntity crusher = helper.getBlockEntity(crusherAt, CrusherBlockEntity.class);
        crusher.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        CompoundTag saved = crusher.saveWithoutMetadata(registries);
        helper.setBlock(crusherAt, net.minecraft.world.level.block.Blocks.AIR);
        helper.setBlock(crusherAt, ModBlocks.CRUSHER.get());
        CrusherBlockEntity reloaded = helper.getBlockEntity(crusherAt, CrusherBlockEntity.class);
        reloaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        MachineMenu menu = new MachineMenu(1, player.getInventory(), MachineLayout.CRUSHER, reloaded, MachineMenu.data(reloaded), reloaded);
        int index = ((UpgradeMenu) menu).nooktech$upgradeSlot();
        if (index < 0 || !(menu.slots.get(index) instanceof UpgradeSlot gear) || gear.tab() != MachineTab.ADDON
                || !gear.getItem().is(ModItems.VELARIUM_SORTER_GEAR.get())) {
            wrong.add("crusher: its gear not shown in the Add-on tab");
        }
        check(helper, wrong.isEmpty(), "parts lost or misplaced: " + wrong);
        helper.succeed();
    }

    /**
     * What Jade is told of a block's tanks (machine.TankReadout; the user, 2026-12-22): a machine's by the liquid each
     * takes, with nothing in it too - a Fishing Machine that has caught nothing its liquid experience, a Stirring Tank
     * its six, the 21,000 mB that were one nameless bar; a Coordinate Transporter's, which takes any liquid, not while it
     * is empty and Jade's own way once it holds one, nor an empty Large Experience Tank's, which says so in its own line;
     * a block without tanks of ours left to Jade. Here and not with the Jade tests, which run only where Jade is loaded:
     * it asks nothing of Jade.
     */
    static void jadeTanks(GameTestHelper helper) {
        var experience = dev.nookworks.experience.ExperienceFluids.SOURCE.get();
        net.minecraft.core.BlockPos fishing = new net.minecraft.core.BlockPos(1, 1, 1);
        helper.setBlock(fishing, dev.nooktech.registry.TecBlocks.FISHING_MACHINE.get());
        var caught = dev.nooktech.machine.TankReadout.of(helper.getBlockEntity(fishing, dev.nooktech.fishing.FishingMachineBlockEntity.class));
        check(helper, caught != null && caught.size() == 1 && caught.getFirst().fluid() == experience && caught.getFirst().amount() == 0
                && caught.getFirst().capacity() > 0, "an empty Fishing Machine's tank is named liquid experience, at nothing: " + caught);

        net.minecraft.core.BlockPos stirring = new net.minecraft.core.BlockPos(3, 1, 1);
        helper.setBlock(stirring, dev.nookworks.registry.ModBlocks.STIRRING_TANK.get());
        var six = dev.nooktech.machine.TankReadout.of(helper.getBlockEntity(stirring, dev.nookworks.mercury.StirringTankBlockEntity.class));
        check(helper, six != null && six.stream().map(dev.nooktech.machine.TankReadout.Tank::fluid).toList().equals(List.of(
                net.minecraft.world.level.material.Fluids.WATER, dev.nookworks.oil.OilFluids.BIODIESEL.get(), dev.nookworks.oil.OilFluids.SOURCE.get(),
                dev.nookworks.oil.OilFluids.METHANOL.get(), dev.nooktech.registry.TecFluids.CREOSOTE_OIL.get(), experience)),
                "a Stirring Tank's six by name, Nookworks' four and the add-on's two: " + six);
        check(helper, six.stream().allMatch(tank -> tank.amount() == 0)
                && six.stream().mapToLong(dev.nooktech.machine.TankReadout.Tank::capacity).sum() == 21_000, "all empty, 21,000 mB between them");

        net.minecraft.core.BlockPos tower = new net.minecraft.core.BlockPos(5, 1, 1);
        helper.setBlock(tower, dev.nooktech.registry.TecBlocks.LARGE_EXPERIENCE_TANK.get());
        var column = dev.nooktech.machine.TankReadout.of(helper.getBlockEntity(tower, dev.nooktech.tank.LargeExperienceTankBlockEntity.class));
        check(helper, column != null && column.isEmpty(), "an empty Large Experience Tank, which says so in its own line, has no bar beside it: " + column);

        net.minecraft.core.BlockPos sender = new net.minecraft.core.BlockPos(1, 1, 3);
        helper.setBlock(sender, dev.nooktech.registry.TecBlocks.COORDINATE_TRANSPORTER.get());
        var transporter = helper.getBlockEntity(sender, dev.nooktech.transport.CoordinateTransporterBlockEntity.class);
        var none = dev.nooktech.machine.TankReadout.of(transporter);
        check(helper, none != null && none.isEmpty(), "a Coordinate Transporter's empty tank, which takes any liquid, is not told of: " + none);
        int went = dev.nookworks.experience.Move.insert(transporter.intakeTank(),
                net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER), 500);
        check(helper, went == 500 && dev.nooktech.machine.TankReadout.of(transporter) == null, "with water in it Jade reads it its own way: " + went);

        net.minecraft.core.BlockPos chest = new net.minecraft.core.BlockPos(3, 1, 3);
        helper.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST);
        check(helper, dev.nooktech.machine.TankReadout.of(helper.getLevel().getBlockEntity(helper.absolutePos(chest))) == null
                && dev.nooktech.machine.TankReadout.of(null) == null, "a block with no tank of ours is left to Jade");
        helper.succeed();
    }
}

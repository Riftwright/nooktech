package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;
import java.util.function.Consumer;

import dev.nooktech.registry.TecBlocks;
import dev.nooktech.transport.CoordinateTransporterBlockEntity;
import dev.nooktech.transport.CoordinateTransporterBlockEntity.Status;
import dev.nooktech.transport.TransporterExitBlock;
import dev.nooktech.transport.TransporterMode;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The Coordinate Transporter (a prototype, 2026-12-09): its exits, its five modes, the Warp Anchor and claims on them. */
final class TransporterTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    private TransporterTests() {}

    static void register() {
        test("a_coordinate_transporter_summons_a_wither_in_a_sealed_cage_and_kills_it", 1600, TransporterTests::witherCage);
        test("a_coordinate_transporters_exits_pass_power_into_a_cable_and_liquid_into_a_pipe", 200, TransporterTests::powerAndLiquid);
        test("a_coordinate_transporter_in_dropper_mode_passes_items_straight_through", 200, TransporterTests::dropper);
        test("a_coordinate_transporter_in_dropper_mode_keeps_its_turn_through_a_sending_only_tried", 20, TransporterTests::dropperTried);
        test("a_warp_anchor_keeps_a_coordinate_transporters_exit_shut", 120, TransporterTests::anchor);
        test("a_claim_keeps_a_coordinate_transporters_exit_shut", 60, TransporterTests::claim);
        test("a_coordinate_transporters_exit_is_walked_through_and_shrinks_away_when_deleted", 100, TransporterTests::exitItself);
        test("a_coordinate_transporters_settings_are_its_owners_alone", 20, TransporterTests::ownersAlone);
        test("a_coordinate_transporter_reaches_sixty_four_blocks_each_way", 60, TransporterTests::farReach);
        test("a_coordinate_transporters_bed_never_takes_another_exits_cell", 40, TransporterTests::bedBesideExit);
        test("a_coordinate_transporter_tells_its_coordinates_from_its_own_front", 40, TransporterTests::frame);
        test("a_coordinate_transporters_liquid_exit_drains_the_transporter_loaded_now", 20, TransporterTests::exitTankLive);
        test("a_claim_made_after_a_reload_closes_a_coordinate_transporters_open_exit", 100, TransporterTests::claimAfterReload);
        test("a_coordinate_transporter_sends_nothing_through_an_exit_gone_since_its_last_look", 60, TransporterTests::exitGone);
        test("a_coordinate_transporter_in_dropper_mode_waits_while_full_and_sends_once_there_is_room", 100, TransporterTests::dropperWaits);
        test("a_coordinate_transporters_filters_match_the_item_alone_or_exactly", 20, TransporterTests::exactFilters);
        test("a_coordinate_transporter_set_down_faces_away_with_its_first_exit_just_before_it", 60, TransporterTests::setDown);
        test("a_coordinate_transporters_coordinate_is_moved_from_its_screen", 60, TransporterTests::moved);
        test("a_coordinate_transporters_settings_tab_buttons_change_no_coordinate", 20, TransporterTests::tabButtons);
    }

    /**
     * Set down by a player, it faces the way they look, not back at them, and its first coordinate is the cell just before
     * its front, its exit facing on: open there within a look's ticks, its owner theirs (the user, 2026-12-11:
     * 「普通前側に転送したいと思うから、前向いてほしい」「置いた段階で、デフォルトで機械の直前（+1、0、0）に設定されていて」).
     */
    static void setDown(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setYRot(180.0F); // looking north
        player.setXRot(0.0F);
        BlockPos floor = new BlockPos(2, 0, 3);
        setAgainst(helper, player, floor, Direction.UP, new ItemStack(TecBlocks.COORDINATE_TRANSPORTER.get()));
        BlockPos at = floor.above();
        check(helper, dev.nooktech.machine.TecMachineBlock.front(helper.getBlockState(at)) == Direction.NORTH,
                "set down by one looking north, it faces north: " + helper.getBlockState(at));
        CoordinateTransporterBlockEntity t = helper.getBlockEntity(at, CoordinateTransporterBlockEntity.class);
        check(helper, t.targets().size() == 1 && t.targets().getFirst().offset().equals(new BlockPos(0, 0, -1))
                && t.targets().getFirst().facing() == Direction.NORTH, "its first coordinate just before its front, facing on: "
                + (t.targets().isEmpty() ? "none" : t.targets().getFirst().offset() + " " + t.targets().getFirst().facing()));
        check(helper, player.getUUID().equals(t.owner()), "its owner the one who set it down");
        BlockPos before = at.north();
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(before).is(TecBlocks.TRANSPORTER_EXIT.get()), "its exit open just before it");
            check(helper, t.targets().getFirst().status() == Status.OPEN, "and told open: " + t.targets().getFirst().status());
        });
    }

    /**
     * A coordinate is moved from the screen's button: its exit closes where it was and opens at the new place, facing the
     * new way, its filter kept; onto another coordinate's place, onto the transporter or out of reach it is refused, and a
     * move to where it is only turns its exit (the user, 2026-12-11: 「一度設定した座標の位置を変更できないのもおかしい」).
     */
    static void moved(GameTestHelper helper) {
        CoordinateTransporterBlockEntity t = transporter(helper, new BlockPos(1, 1, 1), TransporterMode.ENERGY);
        BlockPos first = new BlockPos(4, 1, 1);
        BlockPos second = new BlockPos(4, 1, 3);
        BlockPos to = new BlockPos(1, 3, 4);
        add(helper, t, first, Direction.DOWN);
        add(helper, t, second, Direction.DOWN);
        t.filters().setItem(0, new ItemStack(Items.COBBLESTONE));
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper);
        t.setOwner(player.getUUID());
        var menu = dev.nooktech.transport.TransporterMenu.server(0, player.getInventory(), t);
        BlockPos offset = helper.absolutePos(to).subtract(t.getBlockPos());
        check(helper, menu.clickMenuButton(player, dev.nooktech.transport.TransporterMenu.moveButton(0, offset, Direction.UP)), "its move button taken");
        check(helper, t.targets().size() == 2 && t.targets().get(0).offset().equals(offset) && t.targets().get(0).facing() == Direction.UP,
                "the first coordinate moved, facing up: " + t.targets().get(0).offset() + " " + t.targets().get(0).facing());
        check(helper, t.filters().getItem(0).is(Items.COBBLESTONE), "its filter kept");
        check(helper, helper.getBlockState(first).is(TecBlocks.TRANSPORTER_EXIT.get()) && helper.getBlockState(first).getValue(TransporterExitBlock.CLOSING),
                "its old exit closing: " + helper.getBlockState(first));
        check(helper, helper.getBlockState(to).is(TecBlocks.TRANSPORTER_EXIT.get()) && helper.getBlockState(to).getValue(TransporterExitBlock.FACING) == Direction.UP,
                "its exit open at the new place, facing up: " + helper.getBlockState(to));
        BlockPos secondOffset = helper.absolutePos(second).subtract(t.getBlockPos());
        check(helper, t.move(0, secondOffset, Direction.DOWN) == CoordinateTransporterBlockEntity.Refusal.TWICE, "not onto the other's place");
        check(helper, t.move(0, BlockPos.ZERO, Direction.DOWN) == CoordinateTransporterBlockEntity.Refusal.SELF, "not onto the transporter");
        check(helper, t.move(0, new BlockPos(0, 65, 0), Direction.DOWN) == CoordinateTransporterBlockEntity.Refusal.TOO_FAR, "not out of reach");
        check(helper, t.targets().get(0).offset().equals(offset), "refused, it stays: " + t.targets().get(0).offset());
        check(helper, t.move(0, offset, Direction.NORTH) == CoordinateTransporterBlockEntity.Refusal.NONE
                && helper.getBlockState(to).is(TecBlocks.TRANSPORTER_EXIT.get()) && !helper.getBlockState(to).getValue(TransporterExitBlock.CLOSING)
                && helper.getBlockState(to).getValue(TransporterExitBlock.FACING) == Direction.NORTH, "moved where it is, only turned, its exit left open");
        t.setOwner(java.util.UUID.randomUUID());
        check(helper, !menu.clickMenuButton(player, dev.nooktech.transport.TransporterMenu.moveButton(1, offset.above(), Direction.UP))
                && t.targets().get(1).offset().equals(secondOffset), "another's move button changes nothing");
        helper.succeedWhen(() -> check(helper, helper.getBlockState(first).isAir(), "the old exit gone"));
    }

    /**
     * Its screen has Nookworks' Settings tab (the user, 2026-12-11: 「他の機械と揃えて、調整タブつけて」): the tabs' buttons
     * (20 to 23, 30 on) open and shut it, for anyone, and delete or turn no coordinate; its redstone and filters' buttons are
     * its owner's still.
     */
    static void tabButtons(GameTestHelper helper) {
        CoordinateTransporterBlockEntity t = transporter(helper, new BlockPos(1, 1, 1), TransporterMode.ENERGY);
        add(helper, t, new BlockPos(4, 1, 1), Direction.DOWN);
        add(helper, t, new BlockPos(4, 1, 3), Direction.DOWN);
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper);
        var menu = dev.nooktech.transport.TransporterMenu.server(0, player.getInventory(), t);
        check(helper, menu.tabs().has(dev.nookworks.menu.tab.MachineTab.SETTINGS), "it has the Settings tab");
        int open = dev.nookworks.menu.tab.MenuTabs.button(dev.nookworks.menu.tab.MachineTab.SETTINGS);
        check(helper, menu.clickMenuButton(player, open) && menu.tabs().isOpen(dev.nookworks.menu.tab.MachineTab.SETTINGS), "its tab button opens it");
        check(helper, menu.clickMenuButton(player, dev.nookworks.menu.tab.MenuTabs.button(null)) && menu.tabs().open() == null, "and shuts it");
        for (int id = dev.nookworks.menu.tab.MenuTabs.BUTTON_TABS; id < dev.nookworks.menu.tab.MenuTabs.BUTTON_LIQUID_CHOICE + 8; id++) {
            menu.clickMenuButton(player, id);
        }
        check(helper, t.targets().size() == 2 && t.targets().get(0).facing() == Direction.DOWN && t.targets().get(1).facing() == Direction.DOWN,
                "no coordinate deleted or turned by the tabs' buttons");
        check(helper, menu.clickMenuButton(player, dev.nooktech.transport.TransporterMenu.REDSTONE) && t.redstoneMode() != dev.nookworks.machine.RedstoneMode.ALWAYS,
                "its redstone button still sets its mode: " + t.redstoneMode());
        helper.succeed();
    }

    static CoordinateTransporterBlockEntity transporter(GameTestHelper helper, BlockPos pos, TransporterMode mode) {
        helper.setBlock(pos, TecBlocks.COORDINATE_TRANSPORTER.get());
        CoordinateTransporterBlockEntity t = helper.getBlockEntity(pos, CoordinateTransporterBlockEntity.class);
        t.setMode(mode);
        t.energy().set(CoordinateTransporterBlockEntity.CAPACITY);
        return t;
    }

    /** Adds the coordinate at {@code cell} (the test's own), facing {@code facing}; fails the test if refused. */
    static void add(GameTestHelper helper, CoordinateTransporterBlockEntity t, BlockPos cell, Direction facing) {
        BlockPos offset = helper.absolutePos(cell).subtract(t.getBlockPos());
        CoordinateTransporterBlockEntity.Refusal refusal = t.add(offset, facing);
        check(helper, refusal == CoordinateTransporterBlockEntity.Refusal.NONE, "coordinate " + cell + " refused: " + refusal);
    }

    static final BlockPos CAGE_MAGNET = new BlockPos(3, 0, 3);
    static final BlockPos CAGE_BUILDER = new BlockPos(6, 4, 0);
    /** The cell over the Wither where the potions' exit opens, facing down. */
    static final BlockPos CAGE_OVER = new BlockPos(3, 6, 3);

    private static boolean insideCage(int x, int y, int z) {
        return x >= 2 && x <= 4 && y >= 2 && y <= 6 && z == 3;
    }

    /**
     * Builds the Wither cage - reinforced deepslate (standing for the planned block) sealed all round a slot three wide, five
     * high and one deep, a Nookworks Magnet Chest under its floor - and the transporter in block mode beside it, on a
     * signal's pulse, its seven coordinates the T (soul sand, then the skulls, each naming its block) and one T in its slots.
     */
    static CoordinateTransporterBlockEntity witherCageAndT(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            for (int y = 1; y <= 7; y++) {
                for (int z = 2; z <= 4; z++) {
                    helper.setBlock(new BlockPos(x, y, z), insideCage(x, y, z) ? Blocks.AIR : Blocks.REINFORCED_DEEPSLATE);
                }
            }
        }
        helper.setBlock(CAGE_MAGNET, ModBlocks.MAGNET_CHEST.get());
        CoordinateTransporterBlockEntity builder = transporter(helper, CAGE_BUILDER, TransporterMode.BLOCK);
        builder.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        List<BlockPos> sand = List.of(new BlockPos(3, 2, 3), new BlockPos(2, 3, 3), new BlockPos(3, 3, 3), new BlockPos(4, 3, 3));
        List<BlockPos> skulls = List.of(new BlockPos(2, 4, 3), new BlockPos(3, 4, 3), new BlockPos(4, 4, 3));
        for (BlockPos cell : sand) {
            add(helper, builder, cell, Direction.DOWN);
            builder.filters().setItem(builder.targets().size() - 1, new ItemStack(Items.SOUL_SAND));
        }
        for (BlockPos cell : skulls) {
            add(helper, builder, cell, Direction.DOWN);
            builder.filters().setItem(builder.targets().size() - 1, new ItemStack(Items.WITHER_SKELETON_SKULL));
        }
        // the skulls in the first slots: each coordinate's filter, not the slots' order, says which goes where
        builder.setItem(0, new ItemStack(Items.WITHER_SKELETON_SKULL, 3));
        builder.setItem(1, new ItemStack(Items.SOUL_SAND, 4));
        check(helper, builder.targets().stream().allMatch(t -> t.status() == Status.OPEN), "the T's seven exits open in the sealed cage");
        return builder;
    }

    /** The test's whole arena: where its Wither is looked for. */
    static AABB arena(GameTestHelper helper) {
        return new AABB(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)), Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(7, 10, 7))));
    }

    /** Whether the cage's Magnet Chest holds a nether star. */
    static boolean starCaught(GameTestHelper helper) {
        Container chest = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(CAGE_MAGNET));
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).is(Items.NETHER_STAR)) {
                return true;
            }
        }
        return false;
    }

    /** Fails unless every block of the cage still stands. */
    static void checkCageWhole(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            for (int y = 1; y <= 7; y++) {
                for (int z = 2; z <= 4; z++) {
                    check(helper, insideCage(x, y, z) || helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.REINFORCED_DEEPSLATE),
                            "the cage broken at " + x + "," + y + "," + z);
                }
            }
        }
    }

    /**
     * The Wither farm end to end: the cage and its T (witherCageAndT) set on one pulse; a transporter in dispenser mode lets
     * splash Potions of Healing II go at an exit over the Wither each half second once it can be hurt; the star drops into
     * the Magnet Chest under the floor. The cage, the exits and both transporters come through the summoning's blast, and the
     * T's exits open again once the summoning took the T.
     */
    static void witherCage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CoordinateTransporterBlockEntity builder = witherCageAndT(helper);
        BlockPos potionsPos = new BlockPos(0, 4, 0);
        CoordinateTransporterBlockEntity potions = transporter(helper, potionsPos, TransporterMode.DISPENSER);
        add(helper, potions, CAGE_OVER, Direction.DOWN);
        check(helper, helper.getBlockState(CAGE_OVER).is(TecBlocks.TRANSPORTER_EXIT.get()), "the potions' exit open over it");
        helper.pulseRedstone(CAGE_BUILDER.above(), 2);
        AABB cage = arena(helper);
        int[] t = {0, -1, -1, 0}; // ticks, summoned at, hurtable at, potions let go
        helper.onEachTick(() -> {
            t[0]++;
            for (int slot = 0; slot < CoordinateTransporterBlockEntity.SLOTS; slot++) {
                if (potions.getItem(slot).isEmpty()) {
                    potions.setItem(slot, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING));
                }
            }
            List<WitherBoss> withers = level.getEntitiesOfClass(WitherBoss.class, cage);
            if (t[1] < 0 && !withers.isEmpty()) {
                t[1] = t[0];
            }
            if (t[2] < 0 && !withers.isEmpty() && withers.getFirst().getInvulnerableTicks() <= 0) {
                t[2] = t[0];
            }
            if (t[2] >= 0 && (t[0] - t[2]) % 10 == 0 && !withers.isEmpty() && withers.getFirst().isAlive()) {
                helper.pulseRedstone(potionsPos.above(), 2);
                t[3]++;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, t[1] >= 0, "no Wither yet");
            check(helper, starCaught(helper), "no nether star in the Magnet Chest yet (" + t[3] + " pulses)");
            checkCageWhole(helper);
            check(helper, helper.getBlockState(CAGE_OVER).is(TecBlocks.TRANSPORTER_EXIT.get()), "the potions' exit lasted the Wither's blast and its anger");
            check(helper, helper.getBlockState(CAGE_BUILDER).is(TecBlocks.COORDINATE_TRANSPORTER.get())
                    && helper.getBlockState(potionsPos).is(TecBlocks.COORDINATE_TRANSPORTER.get()), "a transporter was broken");
            check(helper, builder.targets().stream().allMatch(target -> target.status() == Status.OPEN),
                    "the T's exits open again once the summoning took it: " + builder.targets().stream().map(CoordinateTransporterBlockEntity.Target::status).toList());
            check(helper, builder.actions() == 7 && builder.getItem(0).isEmpty() && builder.getItem(1).isEmpty(), "the T set from its slots, all seven");
            LOGGER.info("Wither cage: summoned at tick {}, hurtable at {}, the star in the chest by {}, {} potions", t[1], t[2], t[0], t[3]);
        });
    }

    /**
     * An exit in energy mode joins the Energy Cable against it (the cable's arm drawn to it) and passes the transporter's
     * power down the cable to a machine; one in liquid mode joins a Copper Pipe and pours the transporter's water down it
     * into a Copper Tank.
     */
    static void powerAndLiquid(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper);
        CoordinateTransporterBlockEntity power = transporter(helper, new BlockPos(0, 1, 0), TransporterMode.ENERGY);
        BlockPos powerExit = new BlockPos(3, 1, 0);
        add(helper, power, powerExit, Direction.EAST);
        BlockPos taker = new BlockPos(5, 1, 0);
        helper.setBlock(taker, TecBlocks.BLOCK_PLACER.get());
        var placer = helper.getBlockEntity(taker, dev.nooktech.automation.BlockPlacerBlockEntity.class);
        BlockPos cable = new BlockPos(4, 1, 0);
        setAgainst(helper, player, powerExit, Direction.EAST, new ItemStack(dev.nookworks.registry.ModItems.ENERGY_CABLE.get()));
        int powerBefore = power.energyStored();

        CoordinateTransporterBlockEntity liquid = transporter(helper, new BlockPos(0, 1, 4), TransporterMode.LIQUID);
        Tanks.set(liquid.tank(), Fluids.WATER, 4_000);
        BlockPos liquidExit = new BlockPos(3, 1, 4);
        add(helper, liquid, liquidExit, Direction.EAST);
        BlockPos tank = new BlockPos(5, 1, 4);
        helper.setBlock(tank, ModBlocks.COPPER_TANK.get());
        BlockPos pipe = new BlockPos(4, 1, 4);
        setAgainst(helper, player, liquidExit, Direction.EAST, new ItemStack(dev.nookworks.registry.ModItems.COPPER_PIPE.get()));
        helper.succeedWhen(() -> {
            BlockState cableState = helper.getBlockState(cable);
            check(helper, cableState.getValue(PipeBlock.WEST) && cableState.getValue(PipeBlock.EAST), "the cable joins the exit and the machine: " + cableState);
            check(helper, placer.energyStored() > 0, "no power reached the machine down the cable");
            check(helper, power.energyStored() < powerBefore, "the transporter's power spent");
            BlockState pipeState = helper.getBlockState(pipe);
            check(helper, pipeState.getValue(PipeBlock.WEST) && pipeState.getValue(PipeBlock.EAST), "the pipe joins the exit and the tank: " + pipeState);
            ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> held =
                    helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(tank), null);
            check(helper, held != null && held.getAmountAsInt(0) >= 1_000, "water in the tank down the pipe: " + (held == null ? -1 : held.getAmountAsInt(0)));
        });
    }

    /** {@code stack} set down from a player's hand against {@code against}'s {@code face}, as a player sets it there. */
    static void setAgainst(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player, BlockPos against, Direction face, ItemStack stack) {
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(against);
        Vec3 hit = Vec3.atCenterOf(at).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        check(helper, stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(hit, face, at, false))).consumesAction(), stack + " should be set down");
    }

    /**
     * Two exits onto two barrels, fed as a pipe that asks before it sends feeds it - an insert tried and called off, then
     * the same one for good: the exits take their turns, two items each of four. (The review of 2026-12-26: the round
     * moved on with the try as well, so every sending for good went to the second exit and the first got nothing.)
     */
    static void dropperTried(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        CoordinateTransporterBlockEntity t = transporter(helper, at, TransporterMode.DROPPER);
        BlockPos first = new BlockPos(5, 1, 5);
        BlockPos second = new BlockPos(5, 1, 2);
        helper.setBlock(first, Blocks.BARREL);
        helper.setBlock(second, Blocks.BARREL);
        add(helper, t, first.above(), Direction.DOWN);
        add(helper, t, second.above(), Direction.DOWN);
        ResourceHandler<ItemResource> intake = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(at), Direction.UP);
        ItemResource stone = ItemResource.of(Items.COBBLESTONE);
        for (int i = 0; i < 4; i++) {
            int tried;
            try (Transaction tx = Transaction.openRoot()) {
                tried = intake.insert(stone, 1, tx); // called off: closed without a commit
            }
            int sent;
            try (Transaction tx = Transaction.openRoot()) {
                sent = intake.insert(stone, 1, tx);
                tx.commit();
            }
            check(helper, tried == 1 && sent == 1, "one would go, and one goes: " + tried + ", " + sent);
        }
        int inFirst = helper.getBlockEntity(first, net.minecraft.world.level.block.entity.BarrelBlockEntity.class).countItem(Items.COBBLESTONE);
        int inSecond = helper.getBlockEntity(second, net.minecraft.world.level.block.entity.BarrelBlockEntity.class).countItem(Items.COBBLESTONE);
        check(helper, inFirst == 2 && inSecond == 2, "four sent, two out of each exit: " + inFirst + " and " + inSecond);
        check(helper, t.isEmpty(), "nothing kept in the transporter");
        helper.succeed();
    }

    /**
     * In dropper mode what a machine puts in (a stack at once, as the Large Quarry hands one on) is in the chest an exit faces
     * in the same tick, nothing kept; a hopper's items follow it there, each to the exit whose coordinate names it; and an
     * exit facing no container drops them out.
     */
    static void dropper(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        CoordinateTransporterBlockEntity t = transporter(helper, at, TransporterMode.DROPPER);
        BlockPos chest = new BlockPos(5, 1, 5);
        helper.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        add(helper, t, chest.above(), Direction.DOWN);
        ResourceHandler<ItemResource> intake = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(at), Direction.UP);
        int moved;
        try (Transaction tx = Transaction.openRoot()) {
            moved = intake.insert(0, ItemResource.of(Items.COBBLESTONE), 32, tx);
            // the index-free insert, a vanilla hopper's (VanillaInventoryCodeHooks), sends on at once too
            moved += intake.insert(ItemResource.of(Items.COBBLESTONE), 32, tx);
            tx.commit();
        }
        Container box = helper.getBlockEntity(chest, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        check(helper, moved == 64, "all 64 taken: " + moved);
        check(helper, box.countItem(Items.COBBLESTONE) == 64, "all 64 in the chest at once: " + box.countItem(Items.COBBLESTONE));
        check(helper, t.isEmpty(), "nothing kept in the transporter");
        t.filters().setItem(0, new ItemStack(Items.OAK_LOG)); // the chest's exit takes logs only from now on
        helper.setBlock(at.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        var hopper = helper.getBlockEntity(at.above(), net.minecraft.world.level.block.entity.HopperBlockEntity.class);
        hopper.setItem(0, new ItemStack(Items.OAK_LOG, 3));
        BlockPos open = new BlockPos(5, 3, 1);
        add(helper, t, open, Direction.EAST);
        t.filters().setItem(1, new ItemStack(Items.FEATHER));
        hopper.setItem(1, new ItemStack(Items.FEATHER, 2));
        helper.succeedWhen(() -> {
            check(helper, box.countItem(Items.OAK_LOG) == 3, "the hopper's logs in the chest: " + box.countItem(Items.OAK_LOG));
            List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(open)).inflate(6));
            int feathers = dropped.stream().filter(e -> e.getItem().is(Items.FEATHER)).mapToInt(e -> e.getItem().getCount()).sum();
            check(helper, feathers == 2 && box.countItem(Items.FEATHER) == 0, "the feathers, named for the second exit, dropped out of it: " + feathers);
        });
    }

    /**
     * A pipe keeps the handler an exit in liquid mode handed it: that drains the transporter as it stands now - the one
     * loaded again after its chunk unloaded - never the unloaded one, whose tank was saved full (the liquid came back with
     * it: the 1.3.0 review).
     */
    static void exitTankLive(GameTestHelper helper) {
        BlockPos at = new BlockPos(0, 1, 0);
        CoordinateTransporterBlockEntity was = transporter(helper, at, TransporterMode.LIQUID);
        Tanks.set(was.tank(), Fluids.WATER, 4_000);
        BlockPos exit = new BlockPos(3, 1, 0);
        add(helper, was, exit, Direction.EAST);
        check(helper, helper.getBlockState(exit).is(TecBlocks.TRANSPORTER_EXIT.get()), "the exit open");
        ResourceHandler<FluidResource> held = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(exit), Direction.EAST);
        check(helper, held != null, "the exit offers its liquid");
        CoordinateTransporterBlockEntity now = SaveTests.reload(helper, at, CoordinateTransporterBlockEntity.class);
        int drained;
        try (Transaction tx = Transaction.openRoot()) {
            drained = held.extract(FluidResource.of(Fluids.WATER), 1_000, tx);
            tx.commit();
        }
        check(helper, drained == 1_000, "drained through the kept handler: " + drained);
        check(helper, now.tank().getAmountAsInt(0) == 3_000, "out of the transporter loaded now: " + now.tank().getAmountAsInt(0));
        check(helper, was.tank().getAmountAsInt(0) == 4_000, "not out of the unloaded one: " + was.tank().getAmountAsInt(0));
        helper.succeed();
    }

    /**
     * Land claimed after an exit opened closes it at the next asking, for a transporter loaded from a save too (whose
     * askings had stopped: the 1.3.0 review).
     */
    static void claimAfterReload(GameTestHelper helper) {
        BlockPos at = new BlockPos(0, 1, 0);
        CoordinateTransporterBlockEntity was = transporter(helper, at, TransporterMode.ENERGY);
        BlockPos guarded = new BlockPos(3, 1, 3);
        add(helper, was, guarded, Direction.DOWN);
        check(helper, helper.getBlockState(guarded).is(TecBlocks.TRANSPORTER_EXIT.get()), "the exit open before the claim");
        CoordinateTransporterBlockEntity t = SaveTests.reload(helper, at, CoordinateTransporterBlockEntity.class);
        BlockPos guardedAt = helper.absolutePos(guarded);
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(guardedAt)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        TecGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(claim));
        helper.succeedWhen(() -> {
            check(helper, t.at(guardedAt).status() == Status.PROTECTED, "the claimed exit's coordinate protected: " + t.at(guardedAt).status());
            check(helper, helper.getBlockState(guarded).isAir(), "its exit closed and gone: " + helper.getBlockState(guarded));
        });
    }

    /**
     * An exit gone since the transporter's last look (another block set in its cell) has nothing sent through it, though its
     * coordinate reads open until the next look: a dispenser's pulse in between dispenses nothing there.
     */
    static void exitGone(GameTestHelper helper) {
        BlockPos at = new BlockPos(0, 1, 0);
        CoordinateTransporterBlockEntity t = transporter(helper, at, TransporterMode.DISPENSER);
        BlockPos exit = new BlockPos(3, 2, 3);
        add(helper, t, exit, Direction.DOWN);
        t.setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        long hash = helper.absolutePos(at).hashCode();
        long[] pulsedAt = {-1};
        helper.onEachTick(() -> {
            long time = helper.getLevel().getGameTime();
            // just after a look, the next one RECHECK ticks away: the exit taken and the pulse given well before it
            if (pulsedAt[0] < 0 && Math.floorMod(time + hash, CoordinateTransporterBlockEntity.RECHECK) == 2) {
                helper.setBlock(exit, Blocks.STONE);
                helper.setBlock(at.above(), Blocks.REDSTONE_BLOCK);
                pulsedAt[0] = time;
            }
        });
        helper.succeedWhen(() -> {
            check(helper, pulsedAt[0] >= 0 && helper.getLevel().getGameTime() >= pulsedAt[0] + 5, "waiting for the pulse");
            check(helper, t.actions() == 0 && t.getItem(0).getCount() == 4, "nothing dispensed through the gone exit: " + t.actions());
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(exit)).inflate(3)).isEmpty(),
                    "nothing thrown out there");
        });
    }

    /**
     * In dropper mode, the container its exit faces full, what it holds waits in its slots (its rounds a hopper's beat
     * apart then, not every tick) and goes in once there is room.
     */
    static void dropperWaits(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        CoordinateTransporterBlockEntity t = transporter(helper, at, TransporterMode.DROPPER);
        BlockPos chest = new BlockPos(5, 1, 5);
        helper.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        Container box = helper.getBlockEntity(chest, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        for (int i = 0; i < box.getContainerSize(); i++) {
            box.setItem(i, new ItemStack(Items.STONE, 64));
        }
        add(helper, t, chest.above(), Direction.DOWN);
        t.setItem(0, new ItemStack(Items.COBBLESTONE, 5));
        helper.runAfterDelay(20, () -> {
            check(helper, t.getItem(0).getCount() == 5, "kept while the chest is full: " + t.getItem(0));
            box.setItem(0, ItemStack.EMPTY);
        });
        helper.succeedWhen(() -> check(helper, box.countItem(Items.COBBLESTONE) == 5 && t.isEmpty(),
                "in the chest once there is room: " + box.countItem(Items.COBBLESTONE)));
    }

    /**
     * A coordinate's filter matches the item alone - a splash potion of Healing named lets a splash potion of Harming
     * through - until its owner's button switches the filters to exactly: then only Healing goes, Harming kept; and the
     * switch is saved.
     */
    static void exactFilters(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        CoordinateTransporterBlockEntity t = transporter(helper, at, TransporterMode.DROPPER);
        BlockPos chest = new BlockPos(5, 1, 5);
        helper.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        add(helper, t, chest.above(), Direction.DOWN);
        ItemStack healing = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING);
        ItemStack harming = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HARMING);
        t.filters().setItem(0, healing.copy());
        ResourceHandler<ItemResource> intake = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(at), Direction.UP);
        Container box = helper.getBlockEntity(chest, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        java.util.function.BiFunction<ItemStack, Integer, Integer> send = (stack, count) -> {
            try (Transaction tx = Transaction.openRoot()) {
                int moved = intake.insert(ItemResource.of(stack), count, tx);
                tx.commit();
                return moved;
            }
        };
        java.util.function.Function<ItemStack, Integer> inChest = kind -> {
            int n = 0;
            for (int i = 0; i < box.getContainerSize(); i++) {
                n += ItemStack.isSameItemSameComponents(box.getItem(i), kind) ? box.getItem(i).getCount() : 0;
            }
            return n;
        };
        check(helper, !t.exactFilters(), "the item alone at first");
        send.apply(harming, 1);
        check(helper, inChest.apply(harming) == 1, "the item alone: Harming goes where Healing is named");
        var player = TecGameTests.serverPlayer(helper);
        var menu = dev.nooktech.transport.TransporterMenu.server(0, player.getInventory(), t);
        check(helper, menu.clickMenuButton(player, dev.nooktech.transport.TransporterMenu.EXACT) && t.exactFilters(), "its button switches to exactly");
        send.apply(harming, 1);
        check(helper, inChest.apply(harming) == 1, "exactly: Harming does not go");
        check(helper, !t.isEmpty(), "and is kept");
        send.apply(healing, 1);
        check(helper, inChest.apply(healing) == 1, "Healing does");
        check(helper, SaveTests.reload(helper, at, CoordinateTransporterBlockEntity.class).exactFilters(), "the switch is saved");
        helper.succeed();
    }

    /**
     * A Warp Anchor that is on within reach (four across, two up and down) keeps an exit from opening, and closes one
     * already open once it comes.
     */
    static void anchor(GameTestHelper helper) {
        CoordinateTransporterBlockEntity t = transporter(helper, new BlockPos(0, 1, 0), TransporterMode.ENERGY);
        helper.setBlock(new BlockPos(5, 1, 1), ModBlocks.WARP_ANCHOR.get());
        BlockPos held = new BlockPos(4, 2, 2);
        BlockPos free = new BlockPos(0, 2, 5);
        boolean[] added = {false};
        // an anchor joins Nookworks' list when its block entity is loaded, at the start of the next tick
        helper.runAfterDelay(2, () -> {
            add(helper, t, held, Direction.DOWN);
            check(helper, t.at(helper.absolutePos(held)).status() == Status.ANCHORED, "anchored: " + t.at(helper.absolutePos(held)).status());
            check(helper, !helper.getBlockState(held).is(TecBlocks.TRANSPORTER_EXIT.get()), "no exit by the anchor");
            add(helper, t, free, Direction.DOWN);
            check(helper, helper.getBlockState(free).is(TecBlocks.TRANSPORTER_EXIT.get()), "an exit out of its reach opens");
            helper.setBlock(new BlockPos(1, 1, 6), ModBlocks.WARP_ANCHOR.get());
            added[0] = true;
        });
        helper.succeedWhen(() -> {
            check(helper, added[0], "waiting for the anchor to load");
            check(helper, helper.getBlockState(free).isAir(), "the open exit closed and gone once an anchor came: " + helper.getBlockState(free));
            check(helper, t.at(helper.absolutePos(free)).status() == Status.ANCHORED, "and anchored now");
        });
    }

    /**
     * Its mode, coordinates and filters are its owner's to set (its exits open with their rights): another player's button
     * presses and filter clicks on its screen change nothing, nor does a Wrench its owner set to it in their hand.
     */
    static void ownersAlone(GameTestHelper helper) {
        CoordinateTransporterBlockEntity t = transporter(helper, new BlockPos(1, 1, 1), TransporterMode.ENERGY);
        t.setOwner(java.util.UUID.randomUUID());
        add(helper, t, new BlockPos(4, 1, 1), Direction.DOWN);
        net.minecraft.server.level.ServerPlayer stranger = TecGameTests.serverPlayer(helper);
        check(helper, !stranger.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER),
                "the test's player is no operator");
        var menu = dev.nooktech.transport.TransporterMenu.server(0, stranger.getInventory(), t);
        check(helper, !menu.clickMenuButton(stranger, dev.nooktech.transport.TransporterMenu.MODE + TransporterMode.DISPENSER.ordinal())
                && t.mode() == TransporterMode.ENERGY, "a stranger's mode button changes nothing");
        check(helper, !menu.clickMenuButton(stranger, dev.nooktech.transport.TransporterMenu.DELETE) && t.targets().size() == 1,
                "a stranger's delete changes nothing");
        menu.setCarried(new ItemStack(Items.TNT));
        menu.clicked(dev.nooktech.transport.TransporterMenu.GHOST_START, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, stranger);
        check(helper, t.filters().getItem(0).isEmpty(), "a stranger's filter click changes nothing");
        menu.setCarried(ItemStack.EMPTY);
        t.setOwner(stranger.getUUID());
        check(helper, menu.clickMenuButton(stranger, dev.nooktech.transport.TransporterMenu.MODE + TransporterMode.DISPENSER.ordinal())
                && t.mode() == TransporterMode.DISPENSER, "its owner's does");
        helper.succeed();
    }

    /**
     * In block mode a bed set in one exit's cell has its head go where the exit faces; with another exit standing there,
     * the bed is not set - that exit is not taken - and the other is left open.
     */
    static void bedBesideExit(GameTestHelper helper) {
        net.minecraft.world.item.Item bed = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                net.minecraft.resources.Identifier.withDefaultNamespace("red_bed"));
        CoordinateTransporterBlockEntity t = transporter(helper, new BlockPos(1, 1, 1), TransporterMode.BLOCK);
        BlockPos foot = new BlockPos(4, 1, 2);
        BlockPos head = new BlockPos(4, 1, 3);
        add(helper, t, foot, Direction.SOUTH);
        add(helper, t, head, Direction.SOUTH);
        t.filters().setItem(0, new ItemStack(bed));
        t.filters().setItem(1, new ItemStack(Items.STONE));
        t.setItem(0, new ItemStack(bed));
        helper.runAfterDelay(20, () -> {
            check(helper, !helper.getBlockState(foot).is(BlockTags.BEDS), "no bed set over another exit: " + helper.getBlockState(foot));
            check(helper, helper.getBlockState(head).is(TecBlocks.TRANSPORTER_EXIT.get()), "the other exit left: " + helper.getBlockState(head));
            check(helper, t.getItem(0).is(bed), "the bed kept");
            check(helper, t.machineStatus() == dev.nooktech.machine.TecStatus.CANNOT_PLACE, "it tried, and could not: " + t.machineStatus());
            helper.succeed();
        });
    }

    /**
     * Its coordinates reach 64 blocks each way (the user, 2026-12-09: 「8ブロックって、転送機としてはゴミカス…64とかにして」), not
     * 65; its screen is told the far ones whole (each axis apart: a data slot is a short) and adds one from its buttons. Far
     * up and out of the way of the tests beside it; one in a chunk not loaded, or loaded but not worked, waits there and
     * loads nothing. Deleted, a far exit shrinks away while its chunk is worked: the tests beside this one end and let
     * their chunks go while it shrinks, and a server behind its ticks unloads none (it unloads in the time a tick has
     * left), so an exit still shrinking in a chunk no longer worked is as it should be - on a PC slowed sevenfold the
     * test failed at its time limit (2026-12-20).
     */
    static void farReach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CoordinateTransporterBlockEntity t = transporter(helper, new BlockPos(1, 1, 1), TransporterMode.ENERGY);
        check(helper, t.add(new BlockPos(65, 0, 0), Direction.DOWN) == CoordinateTransporterBlockEntity.Refusal.TOO_FAR
                && t.add(new BlockPos(0, 0, -65), Direction.DOWN) == CoordinateTransporterBlockEntity.Refusal.TOO_FAR, "65 away is too far");
        BlockPos far = new BlockPos(-64, 64, 64);
        BlockPos cell = t.getBlockPos().offset(far);
        boolean wasLoaded = level.isLoaded(cell);
        boolean worked = level.shouldTickBlocksAt(cell);
        check(helper, t.add(far, Direction.UP) == CoordinateTransporterBlockEntity.Refusal.NONE, "64 away each way is let");
        Status status = t.targets().getFirst().status();
        check(helper, worked ? status == Status.OPEN && level.getBlockState(cell).is(TecBlocks.TRANSPORTER_EXIT.get())
                : status == Status.UNLOADED && level.isLoaded(cell) == wasLoaded && !level.getBlockState(cell).is(TecBlocks.TRANSPORTER_EXIT.get()),
                "open where its chunk works, waiting where not (no chunk loaded for it): " + status + ", worked " + worked);
        var menu = dev.nooktech.transport.TransporterMenu.server(0, TecGameTests.serverPlayer(helper).getInventory(), t);
        check(helper, menu.offset(0).equals(far) && menu.facing(0) == Direction.UP, "its screen told it whole: " + menu.offset(0));
        BlockPos other = new BlockPos(64, 64, -64);
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper);
        check(helper, menu.clickMenuButton(player, dev.nooktech.transport.TransporterMenu.ADD
                + dev.nooktech.transport.TransporterMenu.pack(other) * 6 + Direction.NORTH.get3DDataValue()), "its add button taken");
        check(helper, t.targets().size() == 2 && t.targets().get(1).offset().equals(other) && t.targets().get(1).facing() == Direction.NORTH
                && menu.offset(1).equals(other), "the one added from the screen: " + t.targets().get(1).offset());
        BlockPos otherCell = t.getBlockPos().offset(other);
        t.remove(1);
        t.remove(0);
        helper.succeedWhen(() -> {
            for (BlockPos each : List.of(cell, otherCell)) {
                check(helper, !level.isLoaded(each) || !level.getBlockState(each).is(TecBlocks.TRANSPORTER_EXIT.get())
                        || !level.shouldTickBlocksAt(each) && level.getBlockState(each).getValue(dev.nooktech.transport.TransporterExitBlock.CLOSING),
                        "a far exit closed: " + each);
            }
        });
    }

    /**
     * Its coordinates are set and told from the machine (the user, 2026-12-10): front, its own right (looking out of its
     * front), up. Set facing east, "front 3, right 2, up 1" from its screen's sliders is three east, two south, one up; a
     * click turns an exit front, right, back, left, up, down; turned by a Wrench, its exits stay where they are, told
     * from its new front.
     */
    static void frame(GameTestHelper helper) {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            for (BlockPos o : List.of(new BlockPos(3, 1, -2), new BlockPos(-64, 64, 64), new BlockPos(0, -5, 7))) {
                int[] f = dev.nooktech.transport.MachineFrame.toFrame(front, o);
                check(helper, dev.nooktech.transport.MachineFrame.toWorld(front, f[0], f[1], f[2]).equals(o), "told from " + front + " and back: " + o);
            }
        }
        check(helper, dev.nooktech.transport.MachineFrame.right(Direction.NORTH) == Direction.EAST, "facing north, its right is east");
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, TecBlocks.COORDINATE_TRANSPORTER.get().defaultBlockState().setValue(dev.nooktech.machine.TecMachineBlock.FACING, Direction.EAST));
        CoordinateTransporterBlockEntity t = helper.getBlockEntity(at, CoordinateTransporterBlockEntity.class);
        t.energy().set(CoordinateTransporterBlockEntity.CAPACITY);
        net.minecraft.server.level.ServerPlayer player = TecGameTests.serverPlayer(helper);
        var menu = dev.nooktech.transport.TransporterMenu.server(0, player.getInventory(), t);
        BlockPos offset = dev.nooktech.transport.MachineFrame.toWorld(t.front(), 3, 2, 1);
        check(helper, menu.clickMenuButton(player, dev.nooktech.transport.TransporterMenu.ADD + dev.nooktech.transport.TransporterMenu.pack(offset) * 6
                + Direction.DOWN.get3DDataValue()), "its add button taken");
        BlockPos cell = helper.absolutePos(at).offset(3, 1, 2);
        check(helper, helper.getLevel().getBlockState(cell).is(TecBlocks.TRANSPORTER_EXIT.get()), "front 3, right 2, up 1 of one facing east is 3 east, 1 up, 2 south");
        List<Direction> turns = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            t.turn(0);
            turns.add(t.targets().getFirst().facing());
        }
        check(helper, turns.equals(List.of(Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.UP, Direction.DOWN)),
                "turned front, right, back, left, up, down: " + turns);
        helper.setBlock(at, helper.getBlockState(at).setValue(dev.nooktech.machine.TecMachineBlock.FACING, Direction.NORTH));
        check(helper, t.targets().getFirst().offset().equals(new BlockPos(3, 1, 2)) && helper.getLevel().getBlockState(cell).is(TecBlocks.TRANSPORTER_EXIT.get()),
                "turned to the north, its exit where it was");
        int[] told = dev.nooktech.transport.MachineFrame.toFrame(t.front(), t.targets().getFirst().offset());
        check(helper, told[0] == 2 * -1 && told[1] == 3 && told[2] == 1, "now told as back 2, right 3, up 1: " + java.util.Arrays.toString(told));
        helper.succeed();
    }

    /** A claim at a coordinate's cell (its place event refused there) keeps the exit from opening; the rest open. */
    static void claim(GameTestHelper helper) {
        CoordinateTransporterBlockEntity t = transporter(helper, new BlockPos(0, 1, 0), TransporterMode.ENERGY);
        BlockPos guarded = new BlockPos(3, 1, 3);
        BlockPos guardedAt = helper.absolutePos(guarded);
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(guardedAt)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        try {
            add(helper, t, guarded, Direction.DOWN);
            add(helper, t, new BlockPos(3, 1, 5), Direction.DOWN);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        check(helper, t.at(guardedAt).status() == Status.PROTECTED, "the claimed cell's coordinate protected: " + t.at(guardedAt).status());
        check(helper, helper.getBlockState(guarded).isAir(), "no exit in the claim");
        check(helper, helper.getBlockState(new BlockPos(3, 1, 5)).is(TecBlocks.TRANSPORTER_EXIT.get()), "the other opens");
        helper.succeed();
    }

    /**
     * An exit has no collision (a player walks through it), stands as an End portal (no Wither, dragon or blast breaks it),
     * and shrinks away when its coordinate is deleted; the transporter taken away closes the rest.
     */
    static void exitItself(GameTestHelper helper) {
        BlockPos at = new BlockPos(0, 1, 0);
        CoordinateTransporterBlockEntity t = transporter(helper, at, TransporterMode.ENERGY);
        BlockPos first = new BlockPos(3, 1, 3);
        BlockPos second = new BlockPos(4, 1, 3);
        add(helper, t, first, Direction.DOWN);
        add(helper, t, second, Direction.DOWN);
        BlockState exit = helper.getBlockState(first);
        check(helper, exit.is(BlockTags.WITHER_IMMUNE) && exit.is(BlockTags.DRAGON_IMMUNE), "no Wither and no dragon breaks one");
        check(helper, exit.getCollisionShape(helper.getLevel(), helper.absolutePos(first), CollisionContext.empty()).isEmpty(), "walked through");
        check(helper, exit.getBlock().getExplosionResistance() >= Blocks.END_PORTAL.getExplosionResistance(),
                "no blast breaks it (the Wither's own, in the cage test, leaves its exit over it)");
        t.remove(0);
        check(helper, helper.getBlockState(first).getValue(TransporterExitBlock.CLOSING), "deleted, it closes");
        int[] tick = {0};
        helper.onEachTick(() -> {
            if (++tick[0] == 30) {
                helper.setBlock(at, Blocks.AIR);
            }
        });
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(first).isAir(), "it shrank away and is gone");
            check(helper, tick[0] > 30, "waiting for the transporter to be taken away");
            check(helper, helper.getBlockState(second).isAir(), "the transporter taken away closes the rest");
        });
    }
}

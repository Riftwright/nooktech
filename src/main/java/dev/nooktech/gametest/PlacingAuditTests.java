package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;
import java.util.function.Consumer;

import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.automation.FrontMachineBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.transport.CoordinateTransporterBlockEntity;
import dev.nooktech.transport.CoordinateTransporterBlockEntity.Status;
import dev.nooktech.transport.TransporterMode;
import dev.nookworks.feature.Permission;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * The machines that set blocks down, looked over for duplication and for blocks set where they should not be (the user,
 * 2026-12-10: 「ブロック設置系の機械はバグの温床だから…アイテム増殖とか、置いてはいけないところや置けないはずのところにブロック置けちゃったり
 * とか、そういうのがないかチェックして」): the Block Placer and the Coordinate Transporter's block, dispenser and dropper modes.
 */
final class PlacingAuditTests {
    private PlacingAuditTests() {}

    static void register() {
        test("a_dropper_exit_facing_its_own_transporter_makes_no_items", 60, PlacingAuditTests::dropperLoop);
        test("a_block_placers_placing_a_claim_takes_back_drops_nothing", 80, PlacingAuditTests::placerUndone);
        test("a_coordinate_transporters_placing_a_claim_takes_back_drops_nothing", 80, PlacingAuditTests::transporterUndone);
        test("a_bed_whose_head_is_claimed_is_kept_by_the_placer_and_the_transporter", 80, PlacingAuditTests::claimedHead);
        test("a_dispenser_exit_does_nothing_into_a_claim", 60, PlacingAuditTests::dispenserIntoClaim);
    }

    private static BlockPlacerBlockEntity placer(GameTestHelper helper, BlockPos pos, Direction facing, ItemStack stack) {
        helper.setBlock(pos, TecBlocks.BLOCK_PLACER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, facing));
        BlockPlacerBlockEntity placer = helper.getBlockEntity(pos, BlockPlacerBlockEntity.class);
        placer.energy().set((int) placer.energy().getCapacityAsLong());
        placer.setRedstoneMode(RedstoneMode.ALWAYS);
        placer.setItem(0, stack);
        return placer;
    }

    /** A chest holding five diamonds in its item, as a creative player's picked chest holds what it held. */
    private static ItemStack chestOfDiamonds() {
        ItemStack chest = new ItemStack(Items.CHEST);
        chest.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 5))));
        return chest;
    }

    private static int lying(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).stream().filter(e -> e.getItem().is(item))
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static int held(net.minecraft.world.Container container, Item item) {
        int n = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).is(item)) {
                n += container.getItem(i).getCount();
            }
        }
        return n;
    }

    /**
     * In dropper mode an exit beside its transporter facing back into it hands the items into the transporter itself, and
     * two transporters whose exits face each other hand them back and forth: no item is made either way, however long.
     */
    static void dropperLoop(GameTestHelper helper) {
        CoordinateTransporterBlockEntity self = TransporterTests.transporter(helper, new BlockPos(1, 1, 1), TransporterMode.DROPPER);
        self.setItem(0, new ItemStack(Items.COBBLESTONE, 10));
        TransporterTests.add(helper, self, new BlockPos(2, 1, 1), Direction.WEST);
        CoordinateTransporterBlockEntity a = TransporterTests.transporter(helper, new BlockPos(1, 1, 5), TransporterMode.DROPPER);
        CoordinateTransporterBlockEntity b = TransporterTests.transporter(helper, new BlockPos(4, 1, 5), TransporterMode.DROPPER);
        a.setItem(0, new ItemStack(Items.FLINT, 10));
        TransporterTests.add(helper, a, new BlockPos(3, 1, 5), Direction.EAST);
        TransporterTests.add(helper, b, new BlockPos(2, 1, 5), Direction.WEST);
        check(helper, self.at(helper.absolutePos(new BlockPos(2, 1, 1))).status() == Status.OPEN
                && a.at(helper.absolutePos(new BlockPos(3, 1, 5))).status() == Status.OPEN, "the exits facing back open");
        helper.runAfterDelay(40, () -> {
            int cobble = held(self, Items.COBBLESTONE) + lying(helper, Items.COBBLESTONE);
            check(helper, cobble == 10, "ten cobblestone handed round its own exit stay ten: " + cobble);
            int flint = held(a, Items.FLINT) + held(b, Items.FLINT) + lying(helper, Items.FLINT);
            check(helper, flint == 10, "ten flint handed back and forth stay ten: " + flint);
            helper.succeed();
        });
    }

    /**
     * A Block Placer's chest that a claim mod takes back once set (the question let through, the placing not) is put back
     * as air with nothing dropped - the five diamonds it holds stay in the chest in the Placer, not on the ground as well -
     * try after try.
     */
    static void placerUndone(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        BlockPos front = at.north();
        BlockPlacerBlockEntity placer = placer(helper, at, Direction.NORTH, chestOfDiamonds());
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(helper.absolutePos(front)) && !Permission.asking()) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        helper.runAfterDelay(60, () -> {
            NeoForge.EVENT_BUS.unregister(claim);
            check(helper, placer.attempts() > 0, "the Placer tried");
            check(helper, helper.getBlockState(front).isAir(), "the chest taken back: " + helper.getBlockState(front));
            check(helper, lying(helper, Items.DIAMOND) == 0, "no diamonds dropped by the undoing: " + lying(helper, Items.DIAMOND));
            ItemContainerContents in = placer.getItem(0).get(DataComponents.CONTAINER);
            check(helper, placer.getItem(0).is(Items.CHEST) && in != null && in.nonEmptyItemCopyStream().mapToInt(ItemStack::getCount).sum() == 5,
                    "the chest kept in the Placer with its diamonds");
            helper.succeed();
        });
    }

    /** The same for a Coordinate Transporter in block mode: its exit back, the chest kept with its diamonds, none dropped. */
    static void transporterUndone(GameTestHelper helper) {
        CoordinateTransporterBlockEntity t = TransporterTests.transporter(helper, new BlockPos(1, 1, 1), TransporterMode.BLOCK);
        BlockPos cell = new BlockPos(4, 1, 3);
        TransporterTests.add(helper, t, cell, Direction.NORTH);
        t.setItem(0, chestOfDiamonds());
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(helper.absolutePos(cell)) && !Permission.asking()) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        helper.runAfterDelay(60, () -> {
            NeoForge.EVENT_BUS.unregister(claim);
            check(helper, helper.getBlockState(cell).is(TecBlocks.TRANSPORTER_EXIT.get()), "the exit back: " + helper.getBlockState(cell));
            check(helper, lying(helper, Items.DIAMOND) == 0, "no diamonds dropped by the undoing: " + lying(helper, Items.DIAMOND));
            ItemContainerContents in = t.getItem(0).get(DataComponents.CONTAINER);
            check(helper, t.getItem(0).is(Items.CHEST) && in != null && in.nonEmptyItemCopyStream().mapToInt(ItemStack::getCount).sum() == 5,
                    "the chest kept in the transporter with its diamonds");
            helper.succeed();
        });
    }

    /**
     * A bed set by a Block Placer, and by a transporter's exit, whose head would lie in a claim: not set - its foot taken
     * back too, the exit back where it stood - and the bed kept, none dropped.
     */
    static void claimedHead(GameTestHelper helper) {
        Item bed = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("red_bed"));
        BlockPos at = new BlockPos(1, 1, 3);
        BlockPos foot = at.north();
        BlockPos head = foot.north();
        BlockPlacerBlockEntity placer = placer(helper, at, Direction.NORTH, new ItemStack(bed));
        CoordinateTransporterBlockEntity t = TransporterTests.transporter(helper, new BlockPos(5, 1, 5), TransporterMode.BLOCK);
        BlockPos exitFoot = new BlockPos(5, 1, 1);
        BlockPos exitHead = exitFoot.north();
        TransporterTests.add(helper, t, exitFoot, Direction.NORTH);
        t.setItem(0, new ItemStack(bed));
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            List<BlockPos> claimed = List.of(helper.absolutePos(head), helper.absolutePos(exitHead));
            boolean hit = event instanceof BlockEvent.EntityMultiPlaceEvent several
                    ? several.getReplacedBlockSnapshots().stream().anyMatch(s -> claimed.contains(s.getPos()))
                    : claimed.contains(event.getPos());
            if (hit) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        helper.runAfterDelay(60, () -> {
            NeoForge.EVENT_BUS.unregister(claim);
            check(helper, placer.attempts() > 0, "the Placer tried");
            check(helper, helper.getBlockState(foot).isAir() && helper.getBlockState(head).isAir(),
                    "no bed by the Placer: " + helper.getBlockState(foot) + ", " + helper.getBlockState(head));
            check(helper, helper.getBlockState(exitFoot).is(TecBlocks.TRANSPORTER_EXIT.get()) && !helper.getBlockState(exitHead).is(BlockTags.BEDS),
                    "no bed by the transporter, its exit back: " + helper.getBlockState(exitFoot) + ", " + helper.getBlockState(exitHead));
            check(helper, placer.getItem(0).is(bed) && t.getItem(0).is(bed), "both kept their bed");
            check(helper, lying(helper, bed) == 0, "no bed dropped: " + lying(helper, bed));
            helper.succeed();
        });
    }

    /**
     * A transporter's dispenser exit whose front is in another's claim does nothing there - no shulker box set, no fire lit,
     * no armor stand stood up - and keeps what it would have let go; an exit facing open ground beside it still works.
     */
    static void dispenserIntoClaim(GameTestHelper helper) {
        BlockPos at = new BlockPos(0, 1, 0);
        CoordinateTransporterBlockEntity t = TransporterTests.transporter(helper, at, TransporterMode.DISPENSER);
        BlockPos shulkerExit = new BlockPos(1, 2, 2);
        BlockPos fireExit = new BlockPos(1, 2, 4);
        BlockPos standExit = new BlockPos(1, 2, 6);
        BlockPos freeExit = new BlockPos(4, 2, 2);
        for (BlockPos exit : List.of(shulkerExit, fireExit, standExit)) {
            helper.setBlock(exit.below(), Blocks.STONE);
            helper.setBlock(exit.east().below(), Blocks.STONE);
        }
        helper.setBlock(freeExit.east().below(), Blocks.STONE);
        TransporterTests.add(helper, t, shulkerExit, Direction.EAST);
        TransporterTests.add(helper, t, fireExit, Direction.EAST);
        TransporterTests.add(helper, t, standExit, Direction.EAST);
        TransporterTests.add(helper, t, freeExit, Direction.EAST);
        t.filters().setItem(0, new ItemStack(Items.SHULKER_BOX));
        t.filters().setItem(1, new ItemStack(Items.FLINT_AND_STEEL));
        t.filters().setItem(2, new ItemStack(Items.ARMOR_STAND));
        t.filters().setItem(3, new ItemStack(Items.SHULKER_BOX));
        t.setItem(0, new ItemStack(Items.SHULKER_BOX));
        t.setItem(1, new ItemStack(Items.FLINT_AND_STEEL));
        t.setItem(2, new ItemStack(Items.ARMOR_STAND));
        t.setItem(3, new ItemStack(Items.SHULKER_BOX)); // the free exit's (the claimed one tries the first)
        List<BlockPos> claim = List.of(helper.absolutePos(shulkerExit.east()), helper.absolutePos(fireExit.east()), helper.absolutePos(standExit.east()));
        Consumer<BlockEvent.EntityPlaceEvent> place = event -> {
            if (claim.contains(event.getPos())) {
                event.setCanceled(true);
            }
        };
        Consumer<BreakBlockEvent> breaking = event -> {
            if (claim.contains(event.getPos())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, place);
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, breaking);
        dev.nookworks.feature.DrawRights.forget(helper.getLevel()); // answers kept from other tests' cells
        helper.pulseRedstone(at.above(), 2);
        helper.runAfterDelay(20, () -> {
            NeoForge.EVENT_BUS.unregister(place);
            NeoForge.EVENT_BUS.unregister(breaking);
            check(helper, helper.getBlockState(freeExit.east()).is(Blocks.SHULKER_BOX), "the free exit set its shulker box: "
                    + helper.getBlockState(freeExit.east()));
            check(helper, helper.getBlockState(shulkerExit.east()).isAir(), "no shulker box in the claim: " + helper.getBlockState(shulkerExit.east()));
            check(helper, helper.getBlockState(fireExit.east()).isAir(), "no fire in the claim: " + helper.getBlockState(fireExit.east()));
            AABB stand = new AABB(helper.absolutePos(standExit.east()));
            check(helper, helper.getLevel().getEntitiesOfClass(ArmorStand.class, stand.inflate(0.5)).isEmpty(), "no armor stand in the claim");
            check(helper, held(t, Items.SHULKER_BOX) == 1 && t.getItem(1).is(Items.FLINT_AND_STEEL) && t.getItem(2).is(Items.ARMOR_STAND),
                    "what it would have let go kept: " + held(t, Items.SHULKER_BOX) + " shulker boxes");
            check(helper, t.at(helper.absolutePos(shulkerExit)).status() == Status.OPEN, "its exit still open (its own cell is its owner's)");
            helper.succeed();
        });
    }
}

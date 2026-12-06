package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.serverPlayer;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.UUID;

import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.automation.FrontMachineBlock;
import dev.nooktech.packing.BaleContents;
import dev.nooktech.packing.BalerBlockEntity;
import dev.nooktech.packing.Bales;
import dev.nooktech.packing.PackedBarrelBlock;
import dev.nooktech.packing.PackedBarrelBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.ropeway.Gondola;
import dev.nooktech.ropeway.RopewayStationBlockEntity;
import dev.nookworks.block.StorageBlock;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.storage.StorageBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Packing (dev.nooktech.packing; the user, 2026-11-10, DECISIONS "Baler packing: the spec"): a Packing Wrap packs a
 * Storage Barrel whole into one item and nothing else; the packed barrel set down by hand or by a Block Placer stands packed,
 * opened by an empty hand into the barrel with all it held, broken or blown up back into the packed item; it keeps out
 * of container items and never despawns; a
 * Ropeway Station with a powered Baler beside it bales its cargo, tied with the Baler's Iron Wire, and opens the bales it
 * receives, one without a Baler handing bales on as they are; a bale opened in hand. The Baler as a machine: BalerTests.
 */
final class PackingTests {
    private PackingTests() {}

    static void register() {
        test("packing_wrap_packs_a_storage_barrel_where_it_stands_and_nothing_else", PackingTests::packs);
        test("packing_wrap_packs_nothing_where_its_packer_may_not_place", PackingTests::packClaimed);
        test("packed_storage_barrel_set_down_stays_packed_and_opens_by_an_empty_hand", PackingTests::unpacks);
        test("packed_storage_barrel_broken_or_blown_up_is_the_packed_item_again", 20, PackingTests::broken);
        test("packed_storage_barrel_keeps_out_of_containers_and_never_despawns", PackingTests::keeps);
        test("block_placer_sets_a_packed_storage_barrel_down_packed", 60, PackingTests::placer);
        TecGameTests.testAlone("ropeway_station_with_a_baler_bales_cargo_and_opens_bales", 600, PackingTests::baling);
        TecGameTests.testAlone("ropeway_station_bales_only_with_wire_and_hands_bales_on_without_a_baler", 600, PackingTests::wireAndNoBaler);
        test("cargo_bale_opened_in_hand_fills_the_inventory_and_drops_the_rest", PackingTests::opened);
        test("packed_storage_barrel_opens_only_for_one_who_may_take_it", PackingTests::openClaimed);
        test("packing_wrap_in_a_full_creative_inventory_packs_in_place_and_hands_nothing_over", PackingTests::creativeFull);
        test("cargo_bale_opened_in_a_full_creative_inventory_keeps_what_does_not_fit", PackingTests::creativeBale);
        test("packed_storage_barrel_broken_in_creative_is_dropped_whole", 20, PackingTests::creativeBroken);
    }

    /** {@code player}'s main inventory filled with sticks but for its selected slot. */
    private static void fillBut(ServerPlayer player, int free) {
        for (int i = 0; i < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; i++) {
            if (i != player.getInventory().getSelectedSlot() && i != free) {
                player.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
            }
        }
    }

    private static int lying(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12),
                e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * A packed barrel in a claim that lets the player use it and not break it (r1 T1-CMP-003): their empty hand opens
     * nothing - it stands packed with all it holds - and once the claim lets them, it opens.
     */
    static void openClaimed(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at, Direction.NORTH);
        ServerPlayer player = player(helper, new BlockPos(2, 1, 4), Direction.NORTH, new ItemStack(TecItems.PACKING_WRAP.get()));
        ItemStack packed = packedFrom(helper, player, at);
        player.setItemInHand(InteractionHand.MAIN_HAND, packed);
        player.getMainHandItem().getItem().useOn(click(helper, player, new BlockPos(2, 0, 2), Direction.UP));
        check(helper, helper.getBlockState(at).is(TecBlocks.PACKED_STORAGE_BARREL.get()), "set down packed");
        BlockPos claimed = helper.absolutePos(at);
        java.util.function.Consumer<net.neoforged.neoforge.event.level.block.BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(claimed) && event.getPlayer() == player) {
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, claim);
        try {
            check(helper, !PackedBarrelBlock.open(helper.getLevel(), claimed, player), "in the claim it does not open");
            dev.nooktech.packing.PackedBarrelBlockEntity block = helper.getBlockEntity(at, dev.nooktech.packing.PackedBarrelBlockEntity.class);
            check(helper, helper.getBlockState(at).is(TecBlocks.PACKED_STORAGE_BARREL.get()) && block.carried() != null
                    && block.carried().state().is(ModBlocks.IRON_STORAGE.get()), "it stands packed, holding the barrel");
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(claim);
        }
        check(helper, PackedBarrelBlock.open(helper.getLevel(), claimed, player) && helper.getBlockState(at).is(ModBlocks.IRON_STORAGE.get()),
                "let, it opens");
        check(helper, countInBarrel(helper.getBlockEntity(at, StorageBlockEntity.class), Items.COBBLESTONE) == 100, "with all it held");
        helper.succeed();
    }

    /**
     * A creative player with no free slot (r1 T1-COD-004: the packed barrel, handed over then, dropped and was deleted
     * when they walked over it): packed in place, nothing is handed over or dropped - the packing stands holding the
     * barrel - and the wrap is kept, as a creative player's is.
     */
    static void creativeFull(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at, Direction.NORTH);
        ServerPlayer player = player(helper, new BlockPos(2, 1, 4), Direction.NORTH, new ItemStack(TecItems.PACKING_WRAP.get()));
        player.setGameMode(GameType.CREATIVE);
        fillBut(player, -1);
        ItemStack wrap = player.getMainHandItem();
        InteractionResult result = wrap.getItem().onItemUseFirst(wrap, click(helper, player, at, Direction.SOUTH));
        check(helper, result.consumesAction(), "packed: " + result);
        PackedBarrelBlockEntity block = helper.getBlockEntity(at, PackedBarrelBlockEntity.class);
        check(helper, helper.getBlockState(at).is(TecBlocks.PACKED_STORAGE_BARREL.get()) && block.carried() != null
                && block.carried().state().is(ModBlocks.IRON_STORAGE.get()), "the packing stands where the barrel stood, holding it");
        check(helper, packedIn(player).isEmpty() && lying(helper, TecItems.PACKED_STORAGE_BARREL.get()) == 0, "nothing handed over or dropped");
        check(helper, wrap.getCount() == 1, "the wrap kept in creative: " + wrap.getCount());
        helper.succeed();
    }

    /**
     * A barrel its packer may take but where they may not place (a claim that refuses them the place event): the wrap
     * packs nothing - the barrel stands with all it holds - and is kept.
     */
    static void packClaimed(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at, Direction.NORTH);
        ServerPlayer player = player(helper, new BlockPos(2, 1, 4), Direction.NORTH, new ItemStack(TecItems.PACKING_WRAP.get()));
        BlockPos claimed = helper.absolutePos(at);
        java.util.function.Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(claimed) && event.getEntity() == player) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        TecGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(claim));
        ItemStack wrap = player.getMainHandItem();
        InteractionResult result = wrap.getItem().onItemUseFirst(wrap, click(helper, player, at, Direction.SOUTH));
        check(helper, !result.consumesAction(), "refused: " + result);
        check(helper, helper.getBlockState(at).is(ModBlocks.IRON_STORAGE.get())
                && countInBarrel(helper.getBlockEntity(at, StorageBlockEntity.class), Items.COBBLESTONE) == 100, "the barrel stands, all in it");
        check(helper, wrap.getCount() == 1, "the wrap kept: " + wrap.getCount());
        helper.succeed();
    }

    /**
     * A creative player opening a bale of 128 diamonds (r1 T1-CMP-001: a full inventory took 64 and the other 64 were
     * gone): with no room at all, nothing opens; with room for 64 besides the bale's own slot, 64 come out and 64 stay
     * baled in hand; with room for all once the bale's slot is free, all come out and the bale is gone. Nothing dropped.
     */
    static void creativeBale(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(2, 1, 2), Direction.NORTH, Bales.bale(new ItemStack(Items.DIAMOND), 128));
        player.setGameMode(GameType.CREATIVE);
        int selected = player.getInventory().getSelectedSlot();
        int spare = selected == 0 ? 1 : 0;
        fillBut(player, -1);
        InteractionResult none = player.getMainHandItem().getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        BaleContents held = Bales.contents(player.getMainHandItem());
        check(helper, !none.consumesAction() && held != null && held.count() == 128, "no room: it stays whole in hand, " + none);
        player.getInventory().setItem(spare, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, Bales.bale(new ItemStack(Items.DIAMOND), 200));
        player.getMainHandItem().getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        held = Bales.contents(player.getMainHandItem());
        check(helper, countIn(player.getInventory(), Items.DIAMOND) == 64 && held != null && held.count() == 136,
                "room for 64: 64 out, 136 left baled in hand: " + countIn(player.getInventory(), Items.DIAMOND) + ", " + held);
        player.getInventory().setItem(spare, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, Bales.bale(new ItemStack(Items.DIAMOND), 128));
        player.getMainHandItem().getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        check(helper, countIn(player.getInventory(), Items.DIAMOND) == 128 && countIn(player.getInventory(), TecItems.BALE.get()) == 0,
                "room for all with its slot free: 128 out, the bale gone: " + countIn(player.getInventory(), Items.DIAMOND));
        check(helper, lying(helper, Items.DIAMOND) == 0, "nothing dropped");
        helper.succeed();
    }

    /**
     * A packed barrel broken by a creative player, whose breaking drops nothing by the loot table: the packed item lies
     * there all the same, holding the barrel - not lost with all in it.
     */
    static void creativeBroken(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at, Direction.NORTH);
        ServerPlayer player = player(helper, new BlockPos(2, 1, 4), Direction.NORTH, new ItemStack(TecItems.PACKING_WRAP.get()));
        ItemStack packed = packedFrom(helper, player, at);
        player.setItemInHand(InteractionHand.MAIN_HAND, packed);
        player.getMainHandItem().getItem().useOn(click(helper, player, new BlockPos(2, 0, 2), Direction.UP));
        check(helper, helper.getBlockState(at).is(TecBlocks.PACKED_STORAGE_BARREL.get()), "set down packed");
        player.setGameMode(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, player.gameMode.destroyBlock(helper.absolutePos(at)) && helper.getBlockState(at).isAir(), "broken in creative");
        helper.runAfterDelay(2, () -> {
            var lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(3),
                    e -> e.getItem().is(TecItems.PACKED_STORAGE_BARREL.get()));
            check(helper, lying.size() == 1, "the packed item lies there: " + lying.size());
            CarriedBlock carried = lying.getFirst().getItem().get(ModDataComponents.CARRIED_BLOCK.get());
            check(helper, carried != null && carried.state().is(ModBlocks.IRON_STORAGE.get()), "holding the barrel");
            helper.succeed();
        });
    }

    /** An Iron Storage Barrel at {@code pos} facing {@code facing}, 100 cobblestone and 30 diamonds in it, named "Ore". */
    static StorageBlockEntity barrel(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.IRON_STORAGE.get().defaultBlockState().setValue(StorageBlock.FACING, facing));
        StorageBlockEntity barrel = helper.getBlockEntity(pos, StorageBlockEntity.class);
        try (Transaction transaction = Transaction.openRoot()) {
            barrel.inventory().insert(ItemResource.of(Items.COBBLESTONE), 100, transaction);
            barrel.inventory().insert(ItemResource.of(Items.DIAMOND), 30, transaction);
            transaction.commit();
        }
        barrel.setCustomName(Component.literal("Ore"));
        return barrel;
    }

    static int countInBarrel(StorageBlockEntity barrel, Item item) {
        int count = 0;
        for (int i = 0; i < barrel.inventory().size(); i++) {
            if (barrel.inventory().getResource(i).is(item)) {
                count += barrel.inventory().getAmountAsInt(i);
            }
        }
        return count;
    }

    /** A survival player standing at {@code at}'s middle, facing {@code facing}, holding {@code held}. */
    static ServerPlayer player(GameTestHelper helper, BlockPos at, Direction facing, ItemStack held) {
        ServerPlayer player = serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = Vec3.atBottomCenterOf(helper.absolutePos(at));
        player.setPos(spot.x, spot.y, spot.z);
        player.setYRot(facing.toYRot());
        player.setYHeadRot(facing.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player;
    }

    static UseOnContext click(GameTestHelper helper, ServerPlayer player, BlockPos pos, Direction face) {
        BlockPos at = helper.absolutePos(pos);
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false));
    }

    /** The packed barrel in {@code player}'s inventory, or empty. */
    static ItemStack packedIn(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(TecItems.PACKED_STORAGE_BARREL.get())) {
                return player.getInventory().getItem(i);
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * A wrap used on a Storage Barrel packs it where it stands (the user, 2026-11-12): a Packed Storage Barrel block in its
     * place, facing the player who packed it, tagged as the iron barrel it holds - nothing spilled, nothing handed over,
     * one wrap used. Broken, it is one Packed Storage Barrel item, holding its contents and name, one to a slot, spared by
     * fire and the like. Used on a vanilla barrel the wrap does nothing and is kept.
     */
    static void packs(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at, Direction.NORTH);
        helper.setBlock(new BlockPos(4, 1, 2), Blocks.BARREL);
        ServerPlayer player = player(helper, new BlockPos(2, 1, 4), Direction.NORTH, new ItemStack(TecItems.PACKING_WRAP.get(), 2));
        ItemStack wrap = player.getMainHandItem();
        InteractionResult plain = wrap.getItem().onItemUseFirst(wrap, click(helper, player, new BlockPos(4, 1, 2), Direction.SOUTH));
        check(helper, plain == InteractionResult.PASS && wrap.getCount() == 2 && helper.getBlockState(new BlockPos(4, 1, 2)).is(Blocks.BARREL),
                "a vanilla barrel is not packed, the wrap kept: " + plain);
        InteractionResult result = wrap.getItem().onItemUseFirst(wrap, click(helper, player, at, Direction.SOUTH));
        check(helper, result.consumesAction(), "the Storage Barrel is packed: " + result);
        check(helper, helper.getBlockState(at).is(TecBlocks.PACKED_STORAGE_BARREL.get()), "packed where it stands: " + helper.getBlockState(at));
        check(helper, helper.getBlockState(at).getValue(PackedBarrelBlock.FACING) == Direction.SOUTH, "facing the player who packed it");
        check(helper, helper.getBlockState(at).getValue(PackedBarrelBlock.TIER) == PackedBarrelBlock.Tier.IRON, "tagged as the iron barrel it holds");
        PackedBarrelBlockEntity block = helper.getBlockEntity(at, PackedBarrelBlockEntity.class);
        check(helper, block.carried() != null && block.carried().state().is(ModBlocks.IRON_STORAGE.get()), "holding the barrel");
        check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(3)).isEmpty(),
                "nothing spilled");
        check(helper, packedIn(player).isEmpty(), "nothing handed over");
        check(helper, wrap.getCount() == 1, "one wrap used: " + wrap.getCount());
        helper.getLevel().destroyBlock(helper.absolutePos(at), true, player);
        check(helper, helper.getBlockState(at).isAir(), "broken");
        var lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(3),
                e -> e.getItem().is(TecItems.PACKED_STORAGE_BARREL.get()));
        check(helper, lying.size() == 1, "one packed item: " + lying.size());
        ItemStack packed = lying.getFirst().getItem();
        CarriedBlock carried = packed.get(ModDataComponents.CARRIED_BLOCK.get());
        check(helper, carried != null && carried.state().is(ModBlocks.IRON_STORAGE.get()), "the packed item holds the barrel: " + packed);
        check(helper, packed.getMaxStackSize() == 1, "one to a slot");
        check(helper, packed.get(DataComponents.DAMAGE_RESISTANT) != null, "spared by what spares Nookworks' whole barrel");
        check(helper, packed.getHoverName().getString().contains("Ore"), "named after the barrel: " + packed.getHoverName().getString());
        helper.succeed();
    }

    /**
     * A Storage Barrel packed by {@code player} (holding a wrap) at {@code at} and broken: the packed item it gave, picked up
     * off the ground; their hands emptied.
     */
    static ItemStack packedFrom(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        ItemStack wrap = player.getMainHandItem();
        wrap.getItem().onItemUseFirst(wrap, click(helper, player, at, Direction.SOUTH));
        helper.getLevel().destroyBlock(helper.absolutePos(at), true, player);
        ItemStack packed = ItemStack.EMPTY;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(3),
                e -> e.getItem().is(TecItems.PACKED_STORAGE_BARREL.get()))) {
            packed = entity.getItem().copy();
            entity.discard();
        }
        player.getInventory().clearContent();
        return packed;
    }

    /**
     * Packed and set down two blocks on, by a player looking east: it stands packed, facing them (west), the item used up;
     * with something in hand, using it opens nothing; with an empty hand, it opens - the barrel stands there with all it
     * held and its name, turned to the packed block's way (west), and nothing of the packing is left.
     */
    static void unpacks(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at, Direction.NORTH);
        ServerPlayer player = player(helper, new BlockPos(2, 1, 4), Direction.NORTH, new ItemStack(TecItems.PACKING_WRAP.get()));
        ItemStack packed = packedFrom(helper, player, at);
        check(helper, !packed.isEmpty(), "packed");
        player.setItemInHand(InteractionHand.MAIN_HAND, packed);
        player.setYRot(Direction.EAST.toYRot());
        player.setYHeadRot(Direction.EAST.toYRot());
        InteractionResult set = player.getMainHandItem().getItem().useOn(click(helper, player, new BlockPos(4, 0, 2), Direction.UP));
        BlockPos down = new BlockPos(4, 1, 2);
        check(helper, set.consumesAction() && helper.getBlockState(down).is(TecBlocks.PACKED_STORAGE_BARREL.get()),
                "set down, it stands packed: " + set + ", " + helper.getBlockState(down));
        check(helper, helper.getBlockState(down).getValue(PackedBarrelBlock.FACING) == Direction.WEST, "facing the player who set it down");
        check(helper, helper.getBlockState(down).getValue(PackedBarrelBlock.TIER) == PackedBarrelBlock.Tier.IRON, "tagged as the iron barrel it holds");
        check(helper, player.getMainHandItem().isEmpty(), "the packed item used");
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(down)), Direction.WEST, helper.absolutePos(down), false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        InteractionResult holding = helper.getBlockState(down).useWithoutItem(helper.getLevel(), player, hit);
        check(helper, !holding.consumesAction() && helper.getBlockState(down).is(TecBlocks.PACKED_STORAGE_BARREL.get()),
                "with a stick in hand it does not open: " + holding);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        InteractionResult opened = helper.getBlockState(down).useWithoutItem(helper.getLevel(), player, hit);
        check(helper, opened.consumesAction() && helper.getBlockState(down).is(ModBlocks.IRON_STORAGE.get()),
                "with an empty hand it opens into the barrel: " + opened + ", " + helper.getBlockState(down));
        // opened two blocks from where it was packed: one of the quest book's three barrels moved
        var moved = helper.getLevel().getServer().getAdvancements().get(dev.nooktech.NookTech.id(dev.nooktech.advancement.TecTriggers.BARRELS_MOVED));
        var progress = player.getAdvancements().getOrStartProgress(moved);
        check(helper, progress.getCriterion("1").isDone() && !progress.getCriterion("2").isDone(), "one barrel moved, of three");
        check(helper, helper.getBlockState(down).getValue(StorageBlock.FACING) == Direction.WEST,
                "turned to the packed block's way: " + helper.getBlockState(down).getValue(StorageBlock.FACING));
        StorageBlockEntity barrel = helper.getBlockEntity(down, StorageBlockEntity.class);
        check(helper, countInBarrel(barrel, Items.COBBLESTONE) == 100 && countInBarrel(barrel, Items.DIAMOND) == 30,
                "all it held: " + countInBarrel(barrel, Items.COBBLESTONE) + " cobblestone, " + countInBarrel(barrel, Items.DIAMOND) + " diamonds");
        check(helper, barrel.customName() != null && barrel.customName().getString().equals("Ore"), "and its name");
        check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(down)).inflate(3)).isEmpty(),
                "nothing of the packing left lying about");
        helper.succeed();
    }

    /**
     * A packed block left packed: broken it is the packed item again, with all it holds and spared as before; blown up the
     * same, never lost; and no piston moves it.
     */
    static void broken(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at, Direction.NORTH);
        ServerPlayer player = player(helper, new BlockPos(2, 1, 4), Direction.NORTH, new ItemStack(TecItems.PACKING_WRAP.get(), 2));
        ItemStack packed = packedFrom(helper, player, at);
        BlockPos first = new BlockPos(1, 1, 1);
        BlockPos second = new BlockPos(5, 1, 5);
        for (BlockPos pos : new BlockPos[] {first, second}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, packed.copy());
            player.getMainHandItem().getItem().useOn(click(helper, player, pos.below(), Direction.UP));
            check(helper, helper.getBlockState(pos).is(TecBlocks.PACKED_STORAGE_BARREL.get()), "set down packed at " + pos);
        }
        check(helper, helper.getBlockState(first).getPistonPushReaction() == net.minecraft.world.level.material.PushReaction.IMMOVEABLE,
                "no piston moves it");
        helper.getLevel().destroyBlock(helper.absolutePos(first), true, player);
        check(helper, helper.getBlockState(first).isAir(), "broken");
        BlockPos blown = helper.absolutePos(second);
        helper.getLevel().explode(null, blown.getX() + 0.5, blown.getY() + 0.5, blown.getZ() + 0.5, 4.0F,
                net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
        check(helper, helper.getBlockState(second).isAir(), "blown up");
        helper.runAfterDelay(2, () -> {
            var lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12),
                    e -> e.getItem().is(TecItems.PACKED_STORAGE_BARREL.get()));
            check(helper, lying.size() == 2, "a packed item for each, the broken and the blown up: " + lying.size());
            for (ItemEntity entity : lying) {
                ItemStack item = entity.getItem();
                CarriedBlock carried = item.get(ModDataComponents.CARRIED_BLOCK.get());
                check(helper, carried != null && carried.state().is(ModBlocks.IRON_STORAGE.get()) && item.get(DataComponents.DAMAGE_RESISTANT) != null,
                        "each holding the barrel, spared as before: " + item);
            }
            helper.succeed();
        });
    }

    /**
     * A packed barrel goes into no Storage Barrel, nor any container item (shulker box, bundle, crate - asked by the same
     * rule), and lies on the ground for good; a bale keeps out of container items too.
     */
    static void keeps(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at, Direction.NORTH);
        ServerPlayer player = player(helper, new BlockPos(2, 1, 4), Direction.NORTH, new ItemStack(TecItems.PACKING_WRAP.get()));
        ItemStack packed = packedFrom(helper, player, at);
        check(helper, !packed.isEmpty() && !packed.getItem().canFitInsideContainerItems(packed), "it fits in no container item");
        BlockPos other = new BlockPos(4, 1, 2);
        barrel(helper, other, Direction.UP);
        StorageBlockEntity into = helper.getBlockEntity(other, StorageBlockEntity.class);
        long put;
        try (Transaction transaction = Transaction.openRoot()) {
            put = into.inventory().insert(ItemResource.of(packed), 1, transaction);
            transaction.commit();
        }
        check(helper, put == 0, "a Storage Barrel takes none: " + put);
        ItemEntity lying = new ItemEntity(helper.getLevel(), 0, 0, 0, packed.copy());
        check(helper, lying.lifespan >= Integer.MAX_VALUE / 2, "it never despawns: " + lying.lifespan);
        ItemStack bale = Bales.bale(new ItemStack(Items.COBBLESTONE), 100);
        check(helper, !bale.getItem().canFitInsideContainerItems(bale) && !Bales.baleable(bale) && !Bales.baleable(packed),
                "a bale fits in no container item, and neither goes into a bale");
        helper.succeed();
    }

    /** A Block Placer with a packed barrel sets it down packed in front of it, facing it, and no more. */
    static void placer(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at, Direction.NORTH);
        ServerPlayer player = player(helper, new BlockPos(2, 1, 4), Direction.NORTH, new ItemStack(TecItems.PACKING_WRAP.get()));
        ItemStack packed = packedFrom(helper, player, at);
        check(helper, BlockPlacerBlockEntity.takes(packed), "its slots take a packed barrel");
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.BLOCK_PLACER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, Direction.EAST));
        BlockPlacerBlockEntity placer = helper.getBlockEntity(pos, BlockPlacerBlockEntity.class);
        placer.energy().set((int) placer.energy().getCapacityAsLong());
        placer.setRedstoneMode(RedstoneMode.ALWAYS);
        placer.setOwner(UUID.randomUUID());
        placer.setItem(0, packed);
        helper.succeedWhen(() -> {
            BlockPos front = pos.east();
            check(helper, helper.getBlockState(front).is(TecBlocks.PACKED_STORAGE_BARREL.get()), "set down packed in front: " + helper.getBlockState(front));
            check(helper, helper.getBlockState(front).getValue(PackedBarrelBlock.FACING) == Direction.WEST, "facing the placer");
            dev.nooktech.packing.PackedBarrelBlockEntity block = helper.getBlockEntity(front, dev.nooktech.packing.PackedBarrelBlockEntity.class);
            check(helper, block.carried() != null && block.carried().state().is(ModBlocks.IRON_STORAGE.get()), "holding the barrel");
            check(helper, placer.getItem(0).isEmpty(), "the packed barrel used");
        });
    }

    /** What {@code container} holds of {@code item}, loose and in bales. */
    static int baled(Container container, Item item) {
        int count = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            BaleContents held = Bales.contents(container.getItem(i));
            if (held != null && held.item().is(item)) {
                count += held.count();
            }
        }
        return count;
    }

    static int bales(Container container) {
        int count = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            count += Bales.contents(container.getItem(i)) != null ? 1 : 0;
        }
        return count;
    }

    /**
     * A powered Baler beside each station: A loads 512 cobblestone and 64 dirt as two bales, a wire each from the three in
     * its Baler, paying 100 FE a stack; B's Baler opens them into B's received slots, all nine filled, at 20 FE a stack,
     * taking no wire; nothing of the wire reaches B, and the gondola comes back empty.
     */
    static void baling(GameTestHelper helper) {
        Gondola gondola = RopewayTests.gondola(helper);
        RopewayStationBlockEntity a = RopewayTests.stationAt(helper, RopewayTests.A);
        RopewayStationBlockEntity b = RopewayTests.stationAt(helper, RopewayTests.B);
        BalerBlockEntity balerA = BalerTests.baler(helper, RopewayTests.A.south());
        BalerBlockEntity balerB = BalerTests.baler(helper, RopewayTests.B.south());
        balerA.energy().set(BalerBlockEntity.CAPACITY / 2);
        balerB.energy().set(BalerBlockEntity.CAPACITY / 2); // B's station has no power to lend it
        check(helper, a.baling() && b.baling(), "both stations bale, a Baler beside each");
        for (int slot = 0; slot < 8; slot++) {
            a.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        balerA.setItem(BalerBlockEntity.WIRE, new ItemStack(TecItems.IRON_WIRE.get(), 3));
        helper.runAfterDelay(12, () -> {
            check(helper, baled(gondola.cargo(), Items.COBBLESTONE) == 512 && bales(gondola.cargo()) == 1,
                    "the eight stacks go as one bale: " + baled(gondola.cargo(), Items.COBBLESTONE) + " in " + bales(gondola.cargo()));
            check(helper, balerA.machineStatus() == dev.nooktech.machine.TecStatus.BALING, "A's Baler baling: " + balerA.machineStatus());
            a.setItem(0, new ItemStack(Items.DIRT, 64));
        });
        helper.runAfterDelay(20, () -> {
            check(helper, baled(gondola.cargo(), Items.DIRT) == 64 && bales(gondola.cargo()) == 2, "the dirt a bale of its own");
            check(helper, balerA.wire() == 1 && a.ties() == 1, "a wire a bale from the Baler's slot: " + balerA.wire());
            RopewayTests.pulse(helper);
        });
        helper.succeedWhen(() -> {
            check(helper, countIn(b, Items.COBBLESTONE) == 512 && countIn(b, Items.DIRT) == 64, "B opens them into its received slots: "
                    + countIn(b, Items.COBBLESTONE) + ", " + countIn(b, Items.DIRT));
            check(helper, bales(b) == 0 && countIn(b, TecItems.IRON_WIRE.get()) == 0, "no bale nor wire left at B");
            check(helper, balerB.energyStored() == BalerBlockEntity.CAPACITY / 2 - 9 * BalerBlockEntity.FE_PER_STACK_OPENED,
                    "B's Baler paid for the nine stacks it opened: " + balerB.energyStored());
            check(helper, gondola.state() == Gondola.State.DOCKED && gondola.from().equals(helper.absolutePos(RopewayTests.A))
                    && gondola.cargo().isEmpty(), "the gondola back at A, empty");
            check(helper, balerA.wire() == 1, "A's last wire still in its Baler");
        });
    }

    /**
     * A powered Baler beside A, one wire in it: the cobblestone takes it, the dirt goes loose; B, with no Baler, hands the
     * bale on as it is, the dirt loose beside it.
     */
    static void wireAndNoBaler(GameTestHelper helper) {
        Gondola gondola = RopewayTests.gondola(helper);
        RopewayStationBlockEntity a = RopewayTests.stationAt(helper, RopewayTests.A);
        RopewayStationBlockEntity b = RopewayTests.stationAt(helper, RopewayTests.B);
        BalerBlockEntity baler = BalerTests.baler(helper, RopewayTests.A.south());
        baler.energy().set(BalerBlockEntity.CAPACITY / 2);
        check(helper, a.baling() && !b.baling(), "A bales, B does not");
        a.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        a.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        baler.setItem(BalerBlockEntity.WIRE, new ItemStack(TecItems.IRON_WIRE.get(), 1));
        helper.runAfterDelay(8, () -> a.setItem(2, new ItemStack(Items.DIRT, 10)));
        helper.runAfterDelay(16, () -> {
            check(helper, baled(gondola.cargo(), Items.COBBLESTONE) == 128 && bales(gondola.cargo()) == 1, "the cobblestone baled with the one wire");
            check(helper, countIn(gondola.cargo(), Items.DIRT) == 10, "the dirt, with no wire left, loose");
            RopewayTests.pulse(helper);
        });
        helper.succeedWhen(() -> {
            check(helper, bales(b) == 1 && baled(b, Items.COBBLESTONE) == 128, "B hands the bale on as it is");
            check(helper, countIn(b, Items.DIRT) == 10, "and the dirt loose");
            check(helper, gondola.state() == Gondola.State.DOCKED && gondola.cargo().isEmpty(), "the gondola back, empty");
        });
    }

    /** A bale of 600 cobblestone opened by a player with three free slots: 192 in the inventory, the rest at their feet. */
    static void opened(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(2, 1, 2), Direction.NORTH, Bales.bale(new ItemStack(Items.COBBLESTONE), 600));
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (i != player.getInventory().getSelectedSlot() && i < 36 && i >= 3) {
                player.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
            }
        }
        ItemStack bale = player.getMainHandItem();
        check(helper, bale.getHoverName().getString().contains(new ItemStack(Items.COBBLESTONE).getHoverName().getString()),
                "named after what it holds: " + bale.getHoverName().getString());
        InteractionResult result = bale.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        check(helper, result.consumesAction(), "it opens: " + result);
        int held = countIn(player.getInventory(), Items.COBBLESTONE);
        int dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(3),
                e -> e.getItem().is(Items.COBBLESTONE)).stream().mapToInt(e -> e.getItem().getCount()).sum();
        check(helper, held + dropped == 600 && dropped > 0, "all 600 out, the rest at their feet: " + held + " held, " + dropped + " dropped");
        check(helper, countIn(player.getInventory(), TecItems.BALE.get()) == 0, "the bale is gone");
        helper.succeed();
    }
}

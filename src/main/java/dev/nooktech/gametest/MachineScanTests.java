package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;

import dev.nooktech.chunk.NaturalBlocks;
import dev.nooktech.chunk.PlayerMachines;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What the chunk maps' choices by machines count (dev.nooktech.chunk; the user, 2026-11-14): a chest and a crafting table
 * are machines, a spawner is not, and an ender chest, a Packed Storage Barrel and a Mob Data Bank are (the self-review of
 * 2026-11-15 found them missed); a chunk just made, looked over the tick after, marks its own (NaturalBlocks), which
 * then count as no player's - each mark naming its block, kept through a save, and holding only while that block
 * stands there; a chest whose loot nobody has rolled is no player's, marked or not; one broken by a player, or a block
 * set down in one's place, is a player's again.
 */
final class MachineScanTests {
    private MachineScanTests() {}

    static void register() {
        // marks blocks in its arena's chunk, which other tests would read
        TecGameTests.testAlone("a_chunks_own_blocks_count_as_no_players_machines", 20, MachineScanTests::marks);
    }

    static void marks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos chest = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos table = helper.absolutePos(new BlockPos(3, 1, 1));
        BlockPos spawner = helper.absolutePos(new BlockPos(5, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.CHEST);
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.CRAFTING_TABLE);
        helper.setBlock(new BlockPos(5, 1, 1), Blocks.SPAWNER);
        check(helper, PlayerMachines.machineLike(level, chest, level.getBlockState(chest), level.getBlockEntity(chest))
                && PlayerMachines.machineLike(level, table, level.getBlockState(table), null)
                && !PlayerMachines.machineLike(level, spawner, level.getBlockState(spawner), level.getBlockEntity(spawner)),
                "a chest and a crafting table are machines, a spawner is not");
        // what nothing else tells: an ender chest and a Packed Storage Barrel by the tag, a Mob Data Bank by its owner
        BlockPos[] others = {new BlockPos(1, 1, 3), new BlockPos(3, 1, 3), new BlockPos(5, 1, 3)};
        helper.setBlock(others[0], Blocks.ENDER_CHEST);
        helper.setBlock(others[1], TecBlocks.PACKED_STORAGE_BARREL.get());
        helper.setBlock(others[2], TecBlocks.MOB_DATA_BANK.get());
        for (BlockPos other : others) {
            BlockPos at = helper.absolutePos(other);
            check(helper, PlayerMachines.machineLike(level, at, level.getBlockState(at), level.getBlockEntity(at)),
                    level.getBlockState(at).getBlock() + " is a machine");
        }
        for (BlockPos other : others) {
            helper.setBlock(other, Blocks.AIR);
        }
        // each looked at in its own chunk: where the arena stands, the three may lie in two
        Long2ObjectMap<Block> found = new Long2ObjectOpenHashMap<>();
        for (BlockPos at : new BlockPos[] {chest, table, spawner}) {
            found.putAll(NaturalBlocks.scan(level, level.getChunkAt(at)));
        }
        check(helper, found.get(chest.asLong()) == Blocks.CHEST && found.get(table.asLong()) == Blocks.CRAFTING_TABLE
                && !found.containsKey(spawner.asLong()), "a chunk just made would mark its chest and crafting table, not its spawner: " + found);
        // marked, as a chunk just made is looked over the tick after it loads
        NaturalBlocks.lookOver(level, level.getChunkAt(chest));
        NaturalBlocks.lookOver(level, level.getChunkAt(table));
        // whatever else those chunks held got marked too: all of it let go after, for the tests that stand there next
        TecGameTests.afterTest(helper, () -> {
            level.getChunkAt(chest).removeData(TecAttachments.NATURAL_BLOCKS.get());
            level.getChunkAt(table).removeData(TecAttachments.NATURAL_BLOCKS.get());
        });
        check(helper, box(level, chest) == PlayerMachines.Found.NONE && box(level, table) == PlayerMachines.Found.NONE,
                "the chunk's own chest and crafting table are no player's machines");
        // kept through a save: written and read back, each mark with its block
        NaturalBlocks.Marks marks = level.getChunkAt(chest).getData(TecAttachments.NATURAL_BLOCKS.get());
        Tag saved = NaturalBlocks.Marks.CODEC.codec().encodeStart(NbtOps.INSTANCE, marks).getOrThrow();
        NaturalBlocks.Marks read = NaturalBlocks.Marks.CODEC.codec().parse(NbtOps.INSTANCE, saved).getOrThrow();
        check(helper, read.size() == marks.size() && read.at(chest) == Blocks.CHEST, "the marks read back as written: " + saved);
        // a mark holds only while its block stands there: a barrel set in the chest's place by no player is a player's
        level.setBlock(chest, Blocks.BARREL.defaultBlockState(), 3);
        check(helper, box(level, chest) == PlayerMachines.Found.SOME, "a barrel where the marked chest stood counts");
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        // a chest whose loot nobody has rolled is no player's, marked or not
        BlockPos loot = helper.absolutePos(new BlockPos(1, 1, 5));
        helper.setBlock(new BlockPos(1, 1, 5), Blocks.CHEST);
        helper.getBlockEntity(new BlockPos(1, 1, 5), ChestBlockEntity.class).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1L);
        check(helper, box(level, loot) == PlayerMachines.Found.NONE, "a chest nobody has opened, its loot still to roll, is no player's");
        helper.setBlock(new BlockPos(1, 1, 5), Blocks.AIR);

        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        player.gameMode.destroyBlock(chest);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.CHEST);
        check(helper, !NaturalBlocks.isNatural(level.getChunkAt(chest), chest, level.getBlockState(chest), level.getBlockEntity(chest))
                && box(level, chest) == PlayerMachines.Found.SOME, "broken by a player, a chest set there after is a player's");
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
        ItemStack stack = new ItemStack(Items.CRAFTING_TABLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos below = table.below();
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(below), Direction.UP, below, false)));
        check(helper, level.getBlockState(table).is(Blocks.CRAFTING_TABLE)
                && !NaturalBlocks.isNatural(level.getChunkAt(table), table, level.getBlockState(table), null)
                && box(level, table) == PlayerMachines.Found.SOME, "a crafting table a player sets down in one's place is theirs");
        helper.succeed();
    }

    /** What a look at the one block at {@code pos} finds. */
    private static PlayerMachines.Found box(ServerLevel level, BlockPos pos) {
        return PlayerMachines.in(level, pos.getX(), pos.getZ(), pos.getX(), pos.getZ(), pos.getY(), pos.getY());
    }
}

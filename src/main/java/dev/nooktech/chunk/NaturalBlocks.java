package dev.nooktech.chunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecAttachments;
import dev.nookworks.feature.Permission;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The blocks a chunk had when it was made - a dungeon's chest, a village's furnace and workstations, a shipwreck's
 * barrel - marked so the chunk maps' choices by machines (PlayerMachines) take them for no player's (the user,
 * 2026-11-14: 「廃坑チェストなども読んでしまうと間際らしいので」, then 「すべておすすめで作っていいです」). Marked the other way
 * round from "placed by a player": what is unmarked is a player's, so every chest of a base built before this counts as
 * a player's, and a chunk made before it marks nothing (its old structures' chests count too - the safe way for the
 * Quarry, which then leaves them; a chest whose loot is still to be rolled, opened by nobody, is no player's in any
 * chunk). A mark names the block it marked and holds only while that block stands there (the self-review of
 * 2026-11-15: a mark of a place alone outlived a village chest blown up, and took whatever was set there later, by a
 * command or another mod, for no player's); a block set or broken there by anyone since lets it go. A new chunk is
 * looked over on the server's next tick, not while it loads (NeoForge asks the level not be touched then), so its
 * blocks' capabilities can be asked and the block entities still waiting in it are made. Nothing is set in the world:
 * only the chunk's own record (no world generation).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class NaturalBlocks {
    /**
     * Blocks that count as a player's machine where a player set them down though nothing else tells it - a crafting
     * table, an anvil, the workstations, an ender chest, the Packed Storage Barrel; a data pack or another mod adds its
     * own. Blocks with an inventory, a screen, an owner or a way in for items, liquids or power count without it
     * (PlayerMachines#machineLike).
     */
    public static final TagKey<Block> COUNTS_AS_MACHINE = TagKey.create(Registries.BLOCK, NookTech.id("counts_as_machine"));

    /** A chunk's marked places (TecAttachments.NATURAL_BLOCKS), each with the block that stood there. */
    public static final class Marks {
        public static final MapCodec<Marks> CODEC = Codec.unboundedMap(BuiltInRegistries.BLOCK.byNameCodec(), Codec.LONG_STREAM)
                .fieldOf("blocks").xmap(Marks::of, Marks::byBlock);
        private final Long2ObjectMap<Block> blocks;

        public Marks() {
            this(new Long2ObjectOpenHashMap<>());
        }

        Marks(Long2ObjectMap<Block> blocks) {
            this.blocks = blocks;
        }

        private static Marks of(Map<Block, java.util.stream.LongStream> saved) {
            Long2ObjectMap<Block> blocks = new Long2ObjectOpenHashMap<>();
            saved.forEach((block, positions) -> positions.forEach(pos -> blocks.put(pos, block)));
            return new Marks(blocks);
        }

        private Map<Block, java.util.stream.LongStream> byBlock() {
            Map<Block, LongSet> grouped = new HashMap<>();
            for (Long2ObjectMap.Entry<Block> entry : this.blocks.long2ObjectEntrySet()) {
                grouped.computeIfAbsent(entry.getValue(), block -> new LongOpenHashSet()).add(entry.getLongKey());
            }
            Map<Block, java.util.stream.LongStream> out = new HashMap<>();
            grouped.forEach((block, positions) -> out.put(block, java.util.Arrays.stream(positions.toLongArray())));
            return out;
        }

        public boolean isEmpty() {
            return this.blocks.isEmpty();
        }

        /** The block marked at {@code pos}, or null. */
        public @Nullable Block at(BlockPos pos) {
            return this.blocks.get(pos.asLong());
        }

        public int size() {
            return this.blocks.size();
        }
    }

    /** New chunks to look over on the server's next tick, by dimension (the server thread only). */
    private static final Map<ResourceKey<Level>, LongSet> WAITING = new HashMap<>();

    private NaturalBlocks() {}

    /** A chunk just made: looked over on the next tick (#lookOver). */
    @SubscribeEvent
    static void onLoad(ChunkEvent.Load event) {
        if (event.isNewChunk() && event.getLevel() instanceof ServerLevel level) {
            WAITING.computeIfAbsent(level.dimension(), key -> new LongOpenHashSet()).add(event.getChunk().getPos().pack());
        }
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (WAITING.isEmpty()) {
            return;
        }
        List<Map.Entry<ResourceKey<Level>, LongSet>> due = new ArrayList<>(WAITING.entrySet());
        WAITING.clear();
        for (Map.Entry<ResourceKey<Level>, LongSet> entry : due) {
            ServerLevel level = event.getServer().getLevel(entry.getKey());
            if (level == null) {
                continue;
            }
            for (long packed : entry.getValue()) {
                // gone again before its first tick: never looked over, so its blocks count as a player's (the safe way)
                LevelChunk chunk = level.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(packed),
                        net.minecraft.world.level.ChunkPos.getZ(packed));
                if (chunk != null) {
                    lookOver(level, chunk);
                }
            }
        }
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        WAITING.clear();
    }

    /** Marks what in {@code chunk} would count as a machine, as made with it. Public for tests. */
    public static void lookOver(ServerLevel level, LevelChunk chunk) {
        Long2ObjectMap<Block> found = scan(level, chunk);
        if (!found.isEmpty()) {
            Marks marks = chunk.getData(TecAttachments.NATURAL_BLOCKS.get());
            marks.blocks.putAll(found);
            chunk.markUnsaved();
        }
    }

    /**
     * The blocks in {@code chunk} that would count as a machine (PlayerMachines#machineLike), by place: its block
     * entities, those still waiting in it made now, and the tag's blocks with no block entity, looked for only in the
     * sections whose palette may hold one. Public for tests.
     */
    public static Long2ObjectMap<Block> scan(ServerLevel level, LevelChunk chunk) {
        Long2ObjectMap<Block> found = new Long2ObjectOpenHashMap<>();
        for (BlockPos pos : List.copyOf(chunk.getBlockEntitiesPos())) {
            BlockEntity entity = level.getBlockEntity(pos);
            BlockState state = chunk.getBlockState(pos);
            if (entity != null && PlayerMachines.machineLike(level, pos, state, entity)) {
                found.put(pos.asLong(), state.getBlock());
            }
        }
        LevelChunkSection[] sections = chunk.getSections();
        int baseX = chunk.getPos().x() << 4;
        int baseZ = chunk.getPos().z() << 4;
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(NaturalBlocks::taggedOnly)) {
                continue;
            }
            int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (taggedOnly(state)) {
                            found.put(BlockPos.asLong(baseX + x, baseY + y, baseZ + z), state.getBlock());
                        }
                    }
                }
            }
        }
        return found;
    }

    /** A block of the tag that has no block entity (one that has is seen among the block entities). */
    static boolean taggedOnly(BlockState state) {
        return state.is(COUNTS_AS_MACHINE) && !state.hasBlockEntity();
    }

    /**
     * Whether {@code state} at {@code pos}, in {@code chunk}, was there when the chunk was made: marked, and the block
     * marked still standing; or a container whose loot is still to be rolled (opened by nobody since it was made, in a
     * chunk made before the marks too).
     */
    public static boolean isNatural(LevelChunk chunk, BlockPos pos, BlockState state, @Nullable BlockEntity entity) {
        if (entity instanceof RandomizableContainer loot && loot.getLootTable() != null) {
            return true;
        }
        Marks marks = chunk.getExistingDataOrNull(TecAttachments.NATURAL_BLOCKS.get());
        return marks != null && marks.at(pos) == state.getBlock();
    }

    /** Marks {@code pos} in {@code chunk} as made with it, the block there now (for tests). */
    public static void mark(LevelChunk chunk, BlockPos pos) {
        chunk.getData(TecAttachments.NATURAL_BLOCKS.get()).blocks.put(pos.asLong(), chunk.getBlockState(pos).getBlock());
        chunk.markUnsaved();
    }

    /** Lets {@code pos}'s mark go: what is there now, or will be, was set there since. */
    public static void unmark(LevelAccessor level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        LevelChunk chunk = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        Marks marks = chunk == null ? null : chunk.getExistingDataOrNull(TecAttachments.NATURAL_BLOCKS.get());
        if (marks != null && marks.blocks.remove(pos.asLong()) != null) {
            chunk.markUnsaved();
        }
    }

    /**
     * A block set down where one was made with the chunk: what stands there now is the placer's. Heard last, so one a
     * claim refuses never comes here (a cancelled event is not passed on); and never for a question - Nookworks'
     * Permission posting the event only to ask whether a block may be set there, nothing set (#asking).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!Permission.asking()) {
            unmark(event.getLevel(), event.getPos());
        }
    }

    /**
     * One made with the chunk broken by a player: whatever comes there after is set there since. Heard last and never
     * for a question, as {@link #onPlace}: the Storage Terminal's and Stock Sensor's look round, the Block Breaker and
     * the Quarry ask Nookworks' Permission whether a container may be drawn from or a block broken, which posts this
     * event, and every such asking let a village or mineshaft chest's mark go, so the chunk maps took it for a player's
     * machine (the self-check of 2026-11-28; Nookworks asks every break listener of its own to check it).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (!Permission.asking()) {
            unmark(event.getLevel(), event.getPos());
        }
    }
}

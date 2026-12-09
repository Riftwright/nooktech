package dev.nooktech.quench;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecDispensing;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Salting a cauldron of water into brine by machine (the user, 2026-11-03): a hopper, the Long Hopper or another mod's
 * pipe puts Nookworks' Salt into it through an item handler on the water cauldron (vanilla's block, which has no block
 * entity: NeoForge gives it one by its block, told to pipes as it fills and empties), and a dispenser facing it puts in a
 * salt a shot - Salt only, nothing else taken. The ratio is the hand's (SteelQuenching#salt): a salt for each level of water, brine only once the water has
 * them all. A hopper gives one at a time, so what has gone in short of that is kept with the world ({@link Dissolved}),
 * for the cauldron and the level of water it went into: water taken out or put in loses it (the salt went with it, or
 * the water is thinned), and a hand that salts it then needs only what is still short. A cauldron that is no longer water
 * of that level - drained, filled, broken - lets what was kept for it go ({@link #forgetStale}), so nothing is kept for a
 * cauldron that is gone. Brine is the steelworks' (its Hardened Steel): with that part switched off, a cauldron of water
 * takes no salt by machine, and a dispenser does with Salt what it did before.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class BrineSalting {
    private BrineSalting() {}

    /** The salt already in the cauldron of water at {@code pos}, for the water in it now; 0 where none or not water. */
    public static int dissolved(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return 0;
        }
        forgetStale(server, pos);
        Dissolved.Salt salt = Dissolved.of(server).salt.get(pos.asLong());
        return salt == null ? 0 : salt.salt();
    }

    /** Whether any salt is kept for the cauldron at {@code pos} (stale or not). Public for tests. */
    public static boolean kept(ServerLevel level, BlockPos pos) {
        return Dissolved.of(level).salt.containsKey(pos.asLong());
    }

    /**
     * Lets go of the salt kept for {@code pos} once the block there is no longer a cauldron of water at the level it went
     * into: the water drained or topped up (the salt went with it, or is thinned), the cauldron broken or replaced.
     */
    static void forgetStale(ServerLevel level, BlockPos pos) {
        Dissolved saved = Dissolved.of(level);
        Dissolved.Salt salt = saved.salt.get(pos.asLong());
        if (salt == null) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.WATER_CAULDRON) || state.getValue(LayeredCauldronBlock.LEVEL) != salt.water()) {
            saved.salt.remove(pos.asLong());
            saved.setDirty();
        }
    }

    /** How much more salt the cauldron of water at {@code pos} wants to be brine: 0 where it is no cauldron of water. */
    public static int wanted(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.WATER_CAULDRON) ? Math.max(0, state.getValue(LayeredCauldronBlock.LEVEL) - dissolved(level, pos)) : 0;
    }

    /**
     * Puts {@code salt} more into the cauldron of water at {@code pos}: brine of its level once it has a salt a level, with
     * the hand's sound; short of that, kept. Server side.
     */
    static void add(ServerLevel level, BlockPos pos, int salt) {
        BlockState state = level.getBlockState(pos);
        if (salt <= 0 || !state.is(Blocks.WATER_CAULDRON)) {
            return;
        }
        int water = state.getValue(LayeredCauldronBlock.LEVEL);
        int now = dissolved(level, pos) + salt;
        Dissolved saved = Dissolved.of(level);
        if (now >= water) {
            saved.salt.remove(pos.asLong());
            brine(level, pos, water);
        } else {
            saved.salt.put(pos.asLong(), new Dissolved.Salt(now, water));
        }
        saved.setDirty();
    }

    /** The cauldron at {@code pos} turned to brine of {@code water} levels, as a hand turns it; what was kept for it let go. */
    static void brine(Level level, BlockPos pos, int water) {
        BlockState brine = TecBlocks.BRINE_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, water);
        level.setBlockAndUpdate(pos, brine);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(brine));
        level.playSound(null, pos, BlockSounds.event(SoundEvents.SAND.placeSound()), SoundSource.BLOCKS, 0.6F, 1.4F);
        if (level instanceof ServerLevel server) {
            Dissolved saved = Dissolved.of(server);
            if (saved.salt.remove(pos.asLong()) != null) {
                saved.setDirty();
            }
        }
    }

    /** A cauldron's item handler for salting: one per cauldron, so the faces of one pipe network's transaction agree. */
    public static ResourceHandler<ItemResource> handler(Level level, BlockPos pos) {
        return SALTERS.computeIfAbsent(level, l -> new HashMap<>()).computeIfAbsent(pos.immutable(), p -> new Salter(level, p));
    }

    private static final Map<Level, Map<BlockPos, Salter>> SALTERS = java.util.Collections.synchronizedMap(new WeakHashMap<>());

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        SALTERS.remove(event.getLevel());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SALTERS.clear();
    }

    /**
     * One slot, always empty, that takes Salt while the cauldron is water short of a salt a level - as many as it is short
     * - and nothing else: what goes in is worked out in the transaction and put in on commit (as the brine's bath is). Read
     * from the block each time.
     */
    private static final class Salter implements ResourceHandler<ItemResource> {
        private final Level level;
        private final BlockPos pos;
        private int pending;
        private final SnapshotJournal<Integer> journal = new SnapshotJournal<>() {
            @Override
            protected Integer createSnapshot() {
                return Salter.this.pending;
            }

            @Override
            protected void revertToSnapshot(Integer snapshot) {
                Salter.this.pending = snapshot;
            }

            @Override
            protected void onRootCommit(Integer original) {
                int salt = Salter.this.pending - original;
                Salter.this.pending = 0;
                if (Salter.this.level instanceof ServerLevel server) {
                    add(server, Salter.this.pos, salt);
                }
            }
        };

        Salter(Level level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
        }

        private int wanted() {
            return BrineSalting.wanted(this.level, this.pos) - this.pending;
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public ItemResource getResource(int index) {
            return ItemResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            return 0;
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return resource.isEmpty() || resource.is(ModItems.SALT.get()) ? Math.max(0, this.wanted()) : 0;
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return resource.is(ModItems.SALT.get()) && this.wanted() > 0;
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            int taken = this.isValid(index, resource) ? Math.min(amount, this.wanted()) : 0;
            if (taken <= 0) {
                return 0;
            }
            this.journal.updateSnapshots(transaction);
            this.pending += taken;
            return taken;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    }

    /**
     * Salt put into cauldrons of water short of brine, by position, in one level: how much, and the level of water it went
     * into. Kept with the world, a hopper's slow salting lasting a save and a quit.
     */
    static final class Dissolved extends SavedData {
        record Salt(int salt, int water) {}

        private record Entry(long pos, int salt, int water) {
            static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Codec.LONG.fieldOf("pos").forGetter(Entry::pos),
                    Codec.INT.fieldOf("salt").forGetter(Entry::salt),
                    Codec.INT.fieldOf("water").forGetter(Entry::water)).apply(i, Entry::new));
        }

        static final Codec<Dissolved> CODEC = Entry.CODEC.listOf().xmap(Dissolved::new,
                saved -> saved.salt.entrySet().stream().map(e -> new Entry(e.getKey(), e.getValue().salt(), e.getValue().water())).toList());
        static final SavedDataType<Dissolved> TYPE = new SavedDataType<>(NookTech.id("brine_salt"), Dissolved::new, CODEC);

        final Map<Long, Salt> salt = new HashMap<>();

        Dissolved() {}

        Dissolved(java.util.List<Entry> saved) {
            for (Entry entry : saved) {
                this.salt.put(entry.pos(), new Salt(entry.salt(), entry.water()));
            }
        }

        static Dissolved of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(TYPE);
        }
    }

    /**
     * A dispenser facing a cauldron of water puts a salt into it a shot while it is short of brine; facing anything else
     * (or a cauldron that wants no more), or with the steelworks switched off, it does what it did before with Salt -
     * vanilla's default, which throws it ({@code nooktech:salt_into_brine}, then vanilla's default list's own: the list
     * data/nooktech/dispense_behavior/salt.json, which Salt is given, {@link Registration#components}). A salt put in is
     * spent from the stack, with a dispenser's own click and puff.
     */
    public static final class Dispense implements DispenseBehavior {
        public static final Dispense INSTANCE = new Dispense();
        public static final MapCodec<Dispense> MAP_CODEC = MapCodec.unit(INSTANCE);

        private Dispense() {}

        @Override
        public MapCodec<Dispense> codec() {
            return MAP_CODEC;
        }

        @Override
        public DispenseResult execute(BlockSource source, ItemStack stack) {
            BlockPos front = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
            if (TecParts.enabled(TecParts.STEELWORKS) && source.level().getBlockState(front).is(Blocks.WATER_CAULDRON)) {
                try (Transaction transaction = Transaction.openRoot()) {
                    if (handler(source.level(), front).insert(ItemResource.of(stack), 1, transaction) == 1) {
                        transaction.commit();
                        stack.shrink(1);
                        return DispenseResult.success(stack);
                    }
                }
            }
            return DispenseResult.failure(); // the rest of the list: what vanilla does with any item
        }
    }

    @EventBusSubscriber(modid = NookTech.MODID)
    static final class Registration {
        @SubscribeEvent
        static void capabilities(RegisterCapabilitiesEvent event) {
            // none with the steelworks switched off: no salting by machine, and a hopper under it takes what falls in again
            event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, be, side) -> TecParts.enabled(TecParts.STEELWORKS) ? handler(level, pos) : null,
                    Blocks.WATER_CAULDRON);
        }

        /**
         * NeoForge tells a cached connection (a Long Hopper's outlet, a pipe) of a cauldron's change only when it starts or
         * stops being a cauldron at all: an empty cauldron filled with water, or a cauldron of water emptied, is told here,
         * so a connection made to the empty one finds the water's handler, and one made to the water loses it once it is
         * gone (an empty cauldron takes no items, as Nookworks' oil bath has it). And any change where salt is kept lets it
         * go unless the block is still water of that level ({@link #forgetStale}).
         */
        @SubscribeEvent
        static void changed(BlockEvent.NeighborNotifyEvent event) {
            if (!(event.getLevel() instanceof ServerLevel level)) {
                return;
            }
            BlockState state = event.getState();
            if (state.is(Blocks.WATER_CAULDRON) || state.is(Blocks.CAULDRON)) {
                level.invalidateCapabilities(event.getPos());
            }
            if (!Dissolved.of(level).salt.isEmpty()) {
                forgetStale(level, event.getPos());
            }
        }

        /**
         * Nookworks' Salt given the add-on's dispenser list ({@link Dispense}), as the game sets items' components - unless
         * it names a list other than vanilla's default by then (another mod's), which is left to it.
         */
        @SubscribeEvent
        static void components(ModifyDefaultComponentsEvent event) {
            event.modify(ModItems.SALT.get(), (components, context, item) -> {
                Holder<java.util.List<DispenseBehavior>> before = components.get(DataComponents.DISPENSE_BEHAVIOR);
                if (before == null || before.is(DispenseBehaviorIds.DEFAULT)) {
                    components.set(DataComponents.DISPENSE_BEHAVIOR, context.getOrThrow(TecDispensing.SALT));
                }
            });
        }

        private Registration() {}
    }
}

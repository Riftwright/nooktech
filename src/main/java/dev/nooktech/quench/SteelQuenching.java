package dev.nooktech.quench;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.serialization.MapCodec;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.quench.Quenching;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Quenching steel (DECISIONS, "0.3.0's content": 鋼の焼き入れ), as Nookworks quenches its Velarium in oil
 * (dev.nookworks.quench.Quenching, whose classes name its own ingot and its oil cauldron, so this mirrors them for steel and
 * brine). A Steel Ingot heated in a furnace, a blast furnace or Nookworks' Electric Furnace (Nookworks' own recipe types
 * nookworks:heating and nookworks:blast_heating, which stamp the moment it came out with Nookworks' heated_at) comes out a
 * {@link RedHotSteelItem Red-Hot Steel Ingot}, one at a time: it burns a hand that takes it and is dropped, and is not picked
 * up while it glows. Fed into a {@link BrineCauldronBlock Brine Cauldron} within {@link #HOT_TICKS} - by a hopper, a
 * dropper, a dispenser, or falling in - it is quenched into Hardened Steel, a level of the brine spent. Cooled first, it is
 * a plain Steel Ingot again: heat it again. What comes out of the brine goes into a container under the cauldron, or onto
 * its rim. Brine is a water cauldron given Nookworks' Salt, a salt for each level of water in it - by hand, or by a
 * hopper, a pipe or a dispenser ({@link BrineSalting}).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class SteelQuenching {
    /** How long a red-hot steel ingot stays hot enough to harden: Nookworks' half minute, the same line serving both. */
    public static final int HOT_TICKS = Quenching.HOT_TICKS;

    /** What a bucket, a hopper and the rest do with a cauldron of brine (registered under nooktech:brine). */
    public static final CauldronInteraction.Dispatcher BRINE = new CauldronInteraction.Dispatcher();

    /** Whether {@code stack} is a red-hot steel ingot still hot enough to harden; with no stamp (a creative copy) it is. */
    public static boolean isHot(ItemStack stack, long now) {
        if (!stack.is(TecItems.RED_HOT_STEEL_INGOT.get())) {
            return false;
        }
        Long heated = stack.get(ModDataComponents.HEATED_AT.get());
        return heated == null || now - heated < HOT_TICKS;
    }

    /** Ticks a red-hot steel ingot has left before it is too cool to harden; 0 once it is. */
    public static long heatLeft(ItemStack stack, long now) {
        Long heated = stack.get(ModDataComponents.HEATED_AT.get());
        return heated == null ? HOT_TICKS : Math.max(0, HOT_TICKS - (now - heated));
    }

    /** Stamps {@code stack} as just out of the fire, by the server's clock. */
    public static ItemStack stamp(ItemStack stack, long now) {
        stack.set(ModDataComponents.HEATED_AT.get(), now);
        return stack;
    }

    /** What a red-hot steel ingot is once it has cooled in the air. */
    public static ItemStack cooled(ItemStack stack) {
        return new ItemStack(TecItems.STEEL_INGOT.get(), stack.getCount());
    }

    /** A cauldron of brine's item handler: takes red-hot steel ingots one at a time and nothing else. */
    public static ResourceHandler<ItemResource> handler(Level level, BlockPos pos) {
        return BATHS.computeIfAbsent(level, l -> new HashMap<>()).computeIfAbsent(pos.immutable(), p -> new Bath(level, p));
    }

    /** One bath per cauldron, so two faces of a pipe network's transaction see what the other spent (as Nookworks'). */
    private static final Map<Level, Map<BlockPos, Bath>> BATHS = java.util.Collections.synchronizedMap(new WeakHashMap<>());

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        BATHS.remove(event.getLevel());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BATHS.clear();
    }

    static void forget(Level level, BlockPos pos) {
        Map<BlockPos, Bath> baths = BATHS.get(level);
        if (baths != null) {
            baths.remove(pos);
        }
    }

    /**
     * One slot, always empty, that takes a red-hot steel ingot: the brine it spends and where the hardened steel goes
     * worked out in the transaction (the container below takes it in the same one, or a full one refuses the ingot), done
     * on commit - Nookworks' oil bath's way, read from the block each time.
     */
    private static final class Bath implements ResourceHandler<ItemResource> {
        private final Level level;
        private final BlockPos pos;
        private record Pending(int brineUsed, int quenched, List<ItemStack> onRim) {}
        private Pending pending = new Pending(0, 0, List.of());
        private final SnapshotJournal<Pending> journal = new SnapshotJournal<>() {
            @Override
            protected Pending createSnapshot() {
                return Bath.this.pending;
            }

            @Override
            protected void revertToSnapshot(Pending snapshot) {
                Bath.this.pending = snapshot;
            }

            @Override
            protected void onRootCommit(Pending original) {
                Bath.this.commit(original);
            }
        };

        Bath(Level level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
        }

        /** The brine in the cauldron now, less what this transaction has spent so far. */
        private int brine() {
            BlockState state = this.level.getBlockState(this.pos);
            return (state.is(TecBlocks.BRINE_CAULDRON.get()) ? state.getValue(LayeredCauldronBlock.LEVEL) : 0) - this.pending.brineUsed();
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
            return this.brine() > 0 && (resource.isEmpty() || this.isValid(index, resource)) ? 1 : 0;
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return resource.is(TecItems.RED_HOT_STEEL_INGOT.get()) && this.brine() > 0;
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if (amount <= 0 || !this.isValid(index, resource)) {
                return 0;
            }
            ItemStack ingot = resource.toStack(1);
            boolean hot = isHot(ingot, this.level.getGameTime());
            ItemStack out = hot ? new ItemStack(TecItems.HARDENED_STEEL.get()) : cooled(ingot);
            ResourceHandler<ItemResource> below = this.level.getCapability(Capabilities.Item.BLOCK, this.pos.below(), Direction.UP);
            if (below == null && this.level instanceof ServerLevel server) {
                if (!dev.nooktech.machine.CartContainers.entitiesIn(server, this.pos.below())) {
                    // its chunk's entities not in yet: a cart under it unseen, what is set on its rim maybe lost - the
                    // ingot waits where it is (the r25 check of 2026-11-28)
                    return 0;
                }
                // a chest minecart or boat under it, as Nookworks' oil quench fills one (its r23 self-review, D5)
                below = dev.nooktech.machine.CartContainers.at(server, this.pos.below(), Direction.UP);
            }
            List<ItemStack> onRim = this.pending.onRim();
            if (below != null) {
                if (below.insert(ItemResource.of(out), 1, transaction) < 1) {
                    return 0; // the container below is full: the ingot waits where it is
                }
            } else {
                onRim = new ArrayList<>(onRim);
                onRim.add(out);
            }
            this.journal.updateSnapshots(transaction);
            this.pending = new Pending(this.pending.brineUsed() + (hot ? 1 : 0), this.pending.quenched() + (hot ? 1 : 0), onRim);
            return 1;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        private void commit(Pending before) {
            Pending now = this.pending;
            if (this.level instanceof ServerLevel server) {
                int spent = now.brineUsed() - before.brineUsed();
                BlockState current = server.getBlockState(this.pos);
                if (spent > 0 && current.is(TecBlocks.BRINE_CAULDRON.get())) {
                    int left = current.getValue(LayeredCauldronBlock.LEVEL) - spent;
                    BlockState state = left <= 0 ? Blocks.CAULDRON.defaultBlockState() : current.setValue(LayeredCauldronBlock.LEVEL, left);
                    server.setBlockAndUpdate(this.pos, state);
                    server.gameEvent(GameEvent.BLOCK_CHANGE, this.pos, GameEvent.Context.of(state));
                }
                if (now.quenched() > before.quenched()) {
                    // water flashing to steam: a sharper hiss and white steam, where Nookworks' oil smokes
                    server.playSound(null, this.pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 1.7F);
                    server.sendParticles(ParticleTypes.CLOUD, this.pos.getX() + 0.5, this.pos.getY() + 1.0, this.pos.getZ() + 0.5,
                            6, 0.2, 0.1, 0.2, 0.02);
                }
                for (ItemStack out : now.onRim()) {
                    ItemEntity entity = new ItemEntity(server, this.pos.getX() + 0.5, this.pos.getY() + 1.05, this.pos.getZ() + 0.5, out, 0, 0.15, 0);
                    entity.setDefaultPickUpDelay();
                    server.addFreshEntity(entity);
                }
            }
            this.pending = new Pending(0, 0, List.of());
        }
    }

    /** Puts one red-hot steel ingot of {@code stack} into the brine at {@code pos}; true, and the stack one smaller, if it went. */
    public static boolean dip(Level level, BlockPos pos, ItemStack stack) {
        if (!level.getBlockState(pos).is(TecBlocks.BRINE_CAULDRON.get()) || stack.isEmpty()) {
            return false;
        }
        try (Transaction transaction = Transaction.openRoot()) {
            if (handler(level, pos).insert(ItemResource.of(stack), 1, transaction) == 1) {
                transaction.commit();
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    /**
     * Salt used on a cauldron of water: a salt for each level of water in it (one for one level, three for a full one)
     * turns it into brine of the same level; short of that many, nothing. What a hopper or a dispenser put in already
     * counts ({@link BrineSalting}): the hand gives what is still short. Creative players spend none. A client cannot know
     * what a machine put in, so it agrees to any Salt and leaves the rest to the server (as CentrifugeBlock does with a
     * bucket). With the steelworks switched off, Salt does nothing to water: brine is that part's.
     */
    static InteractionResult salt(BlockState state, Level level, BlockPos pos, Player player, ItemStack held) {
        return salt(state, level, pos, player, held, level.isClientSide());
    }

    /** {@link #salt(BlockState, Level, BlockPos, Player, ItemStack)} as {@code client} side or the server's. Public for tests. */
    public static InteractionResult salt(BlockState state, Level level, BlockPos pos, Player player, ItemStack held, boolean client) {
        if (!TecParts.enabled(TecParts.STEELWORKS)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (client) {
            return InteractionResult.SUCCESS;
        }
        int levels = state.getValue(LayeredCauldronBlock.LEVEL);
        int wanted = BrineSalting.wanted(level, pos);
        if (!player.isCreative() && held.getCount() < wanted) {
            // a click that does nothing says why (r21 review, X08-6: it swung and said nothing)
            player.sendOverlayMessage(Component.translatable("message.nooktech.brine.needs_salt", wanted));
            return dev.nookworks.block.Clicks.REFUSED;
        }
        if (!player.isCreative()) {
            held.shrink(wanted);
        }
        BrineSalting.brine(level, pos, levels);
        return InteractionResult.SUCCESS;
    }

    /** Salts the water cauldron at {@code pos} as a player's hand would (for tests and the like): whether it is brine now. */
    public static boolean salt(Level level, BlockPos pos, Player player, ItemStack held) {
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.WATER_CAULDRON) && salt(state, level, pos, player, held) == InteractionResult.SUCCESS;
    }

    // ---- registration ----

    @EventBusSubscriber(modid = NookTech.MODID)
    static final class Registration {
        @SubscribeEvent
        static void dispatchers(RegisterCauldronInteractionEvent.Dispatcher event) {
            event.register(NookTech.id("brine"), BRINE);
        }

        @SubscribeEvent
        static void interactions(RegisterCauldronInteractionEvent.Interaction event) {
            event.register(Identifier.withDefaultNamespace("water"), ModItems.SALT.get(),
                    (state, level, pos, player, hand, held) -> salt(state, level, pos, player, held));
            // a water bucket fills it back to plain water, as it fills any cauldron; brine has no bucket of its own
            CauldronInteractions.addDefaultInteractions(BRINE);
            // in creative a red-hot ingot can be held: dipped by hand
            BRINE.put(TecItems.RED_HOT_STEEL_INGOT.get(), (state, level, pos, player, hand, held) ->
                    level.isClientSide() || dip(level, pos, held) ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND);
        }

        @SubscribeEvent
        static void capabilities(RegisterCapabilitiesEvent event) {
            event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, be, side) -> handler(level, pos), TecBlocks.BRINE_CAULDRON.get());
        }

        private Registration() {}
    }

    /**
     * A dispenser facing a cauldron of brine dips the ingot in, and waits while it cannot; facing anything else, throws it
     * ({@code nooktech:dip_in_brine}, then vanilla's {@code drop_item}: the list data/nooktech/dispense_behavior/
     * red_hot_steel_ingot.json, which the ingot names - TecDispensing).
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
            if (source.level().getBlockState(front).is(TecBlocks.BRINE_CAULDRON.get())) {
                dip(source.level(), front, stack);
                return DispenseResult.success(stack);
            }
            return DispenseResult.failure(); // thrown out by the next behaviour
        }
    }

    /** A red-hot steel ingot on the ground is not picked up while it glows (survival; creative players take what they like). */
    @SubscribeEvent
    static void pickup(ItemEntityPickupEvent.Pre event) {
        ItemStack stack = event.getItemEntity().getItem();
        if (isHot(stack, event.getItemEntity().level().getGameTime()) && !event.getPlayer().isCreative()) {
            event.setCanPickup(TriState.FALSE);
        }
    }

    /** The cauldron a red-hot steel ingot dropped into it falls in: quenched there as if a hopper had fed it. */
    static void fallenIn(Level level, BlockPos pos, ItemEntity entity) {
        ItemStack stack = entity.getItem();
        if (!level.isClientSide() && stack.is(TecItems.RED_HOT_STEEL_INGOT.get()) && dip(level, pos, stack) && stack.isEmpty()) {
            entity.discard();
        }
    }

    private SteelQuenching() {}
}

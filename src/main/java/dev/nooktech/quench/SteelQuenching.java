package dev.nooktech.quench;

import java.util.HashMap;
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
import dev.nookworks.rope.HeldClick;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * Quenching steel (DECISIONS, "0.3.0's content": 鋼の焼き入れ), as Nookworks quenches its Velarium in oil
 * (dev.nookworks.quench.Quenching, whose classes name its own ingot and its oil cauldron, so this mirrors them for steel and
 * brine). A Steel Ingot heated in a furnace, a blast furnace or Nookworks' Electric Furnace (Nookworks' own recipe types
 * nookworks:heating and nookworks:blast_heating, which stamp the moment it came out with Nookworks' heated_at) comes out a
 * {@link RedHotSteelItem Red-Hot Steel Ingot}, one at a time: it burns a hand that takes it and is dropped, and is not picked
 * up while it glows. Fed into a {@link BrineCauldronBlock Brine Cauldron} within {@link #HOT_TICKS} - by a hopper, a
 * dropper, a dispenser, or falling in - it is quenched into Hardened Steel, a level of the brine spent. Cooled first, it is
 * a plain Steel Ingot again: heat it again. Either way it lies in the cauldron, which takes no other, until a hopper draws
 * it out or a hand takes it (the user, 2026-12-27: 「大釜は機械じゃないじゃん。ホッパーとかロングホッパーで吸い出すカタチにするのが
 * 自然だよね？」; until then it went into a container under the cauldron, or onto its rim). Brine is a water cauldron given
 * Nookworks' Salt, a salt for each level of water in it - by hand, or by a hopper, a pipe or a dispenser
 * ({@link BrineSalting}).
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

    /** What lies in the cauldron {@code state}: empty for none, and for a block that is no cauldron of brine. */
    public static ItemStack lyingIn(BlockState state) {
        if (!state.is(TecBlocks.BRINE_CAULDRON.get())) {
            return ItemStack.EMPTY;
        }
        return switch (state.getValue(BrineCauldronBlock.INGOT)) {
            case NONE -> ItemStack.EMPTY;
            case HARDENED, HARDENED_DRY -> new ItemStack(TecItems.HARDENED_STEEL.get());
            case PLAIN, PLAIN_DRY -> new ItemStack(TecItems.STEEL_INGOT.get());
        };
    }

    /** {@code state} a level of brine lower: the last gone, a plain cauldron, or one with nothing but its ingot in it. */
    private static BlockState lowered(BlockState state) {
        int left = BrineCauldronBlock.brine(state) - 1;
        if (left > 0) {
            return state.setValue(LayeredCauldronBlock.LEVEL, left);
        }
        BrineCauldronBlock.Ingot ingot = state.getValue(BrineCauldronBlock.INGOT);
        return ingot == BrineCauldronBlock.Ingot.NONE ? Blocks.CAULDRON.defaultBlockState()
                : state.setValue(LayeredCauldronBlock.LEVEL, 1).setValue(BrineCauldronBlock.INGOT, ingot.dry());
    }

    /** Something burning put out in the brine at {@code pos}: a level of it spent, what lies in it left where it is. */
    static void spendLevel(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(TecBlocks.BRINE_CAULDRON.get()) && BrineCauldronBlock.brine(state) > 0) {
            BlockState now = lowered(state);
            level.setBlockAndUpdate(pos, now);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(now));
        }
    }

    /** A cauldron of brine's item handler: takes a red-hot steel ingot, one at a time, and gives what came of it. */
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
     * One slot: a red-hot steel ingot goes in while nothing lies there, and what came of it is drawn out, from any side.
     * Both are worked out in the transaction as the state the cauldron would be in, and done on commit - Nookworks' oil
     * bath's way, the cauldron read from the block each time. A simulated one (a pipe trying first) changes nothing.
     */
    private static final class Bath implements ResourceHandler<ItemResource> {
        private final Level level;
        private final BlockPos pos;

        /** What this transaction has made of the cauldron so far; {@code state} null while it is as it stands. */
        private record Pending(@Nullable BlockState state, boolean quenched) {
            static final Pending NOTHING = new Pending(null, false);
        }

        private Pending pending = Pending.NOTHING;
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
                Bath.this.commit();
            }
        };

        Bath(Level level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
        }

        /** The cauldron as this transaction has left it so far. */
        private BlockState state() {
            return this.pending.state() != null ? this.pending.state() : this.level.getBlockState(this.pos);
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public ItemResource getResource(int index) {
            return ItemResource.of(lyingIn(this.state()));
        }

        @Override
        public long getAmountAsLong(int index) {
            return lyingIn(this.state()).getCount();
        }

        /** Room for one, asked of nothing in particular (a hopper asks so before it tries) as of a red-hot ingot. */
        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return this.state().is(TecBlocks.BRINE_CAULDRON.get()) && (resource.isEmpty() || this.isValid(index, resource)) ? 1 : 0;
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return resource.is(TecItems.RED_HOT_STEEL_INGOT.get()) && this.state().is(TecBlocks.BRINE_CAULDRON.get());
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            BlockState state = this.state();
            if (amount <= 0 || !this.isValid(index, resource) || state.getValue(BrineCauldronBlock.INGOT) != BrineCauldronBlock.Ingot.NONE) {
                return 0;
            }
            boolean hot = isHot(resource.toStack(1), this.level.getGameTime());
            this.journal.updateSnapshots(transaction);
            this.pending = new Pending(hot ? lowered(state.setValue(BrineCauldronBlock.INGOT, BrineCauldronBlock.Ingot.HARDENED))
                    : state.setValue(BrineCauldronBlock.INGOT, BrineCauldronBlock.Ingot.PLAIN), this.pending.quenched() || hot);
            return 1;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            BlockState state = this.state();
            ItemStack lying = lyingIn(state);
            if (amount <= 0 || lying.isEmpty() || !resource.matches(lying)) {
                return 0;
            }
            this.journal.updateSnapshots(transaction);
            this.pending = new Pending(BrineCauldronBlock.brine(state) == 0 ? Blocks.CAULDRON.defaultBlockState()
                    : state.setValue(BrineCauldronBlock.INGOT, BrineCauldronBlock.Ingot.NONE), this.pending.quenched());
            return 1;
        }

        private void commit() {
            Pending now = this.pending;
            this.pending = Pending.NOTHING;
            if (now.state() == null || !(this.level instanceof ServerLevel server)) {
                return;
            }
            BlockState before = server.getBlockState(this.pos);
            if (!before.is(TecBlocks.BRINE_CAULDRON.get())) {
                // something else stands there by now: that stays, and what went in lies on it
                if (!lyingIn(now.state()).isEmpty()) {
                    putOut(server, this.pos, lyingIn(now.state()));
                }
                return;
            }
            if (!now.state().is(before.getBlock()) && !lyingIn(before).isEmpty()) {
                // drawn out with no brine left: the ingot is gone already, not left behind by the block that goes
                server.setBlock(this.pos, before.setValue(BrineCauldronBlock.INGOT, BrineCauldronBlock.Ingot.NONE), Block.UPDATE_SKIP_ON_PLACE);
            }
            server.setBlockAndUpdate(this.pos, now.state());
            server.gameEvent(GameEvent.BLOCK_CHANGE, this.pos, GameEvent.Context.of(now.state()));
            if (now.quenched()) {
                // water flashing to steam: a sharper hiss and white steam, where Nookworks' oil smokes
                server.playSound(null, this.pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 1.7F);
                server.sendParticles(ParticleTypes.CLOUD, this.pos.getX() + 0.5, this.pos.getY() + 1.0, this.pos.getZ() + 0.5,
                        6, 0.2, 0.1, 0.2, 0.02);
            }
        }
    }

    /** Sets {@code stack} on the rim of the cauldron at {@code pos}, or where it stood. */
    static void putOut(ServerLevel level, BlockPos pos, ItemStack stack) {
        ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, stack, 0, 0.15, 0);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }

    /** Takes what lies in the cauldron at {@code pos} out of it, as a hopper would; empty where nothing does. */
    public static ItemStack take(Level level, BlockPos pos) {
        ItemStack lying = lyingIn(level.getBlockState(pos));
        if (!lying.isEmpty()) {
            try (Transaction transaction = Transaction.openRoot()) {
                if (handler(level, pos).extract(0, ItemResource.of(lying), 1, transaction) == 1) {
                    transaction.commit();
                    return lying;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    /** A click on a cauldron with an ingot in it: into the player's inventory, an empty hand staying free for the next. */
    static void takeByHand(Level level, BlockPos pos, Player player) {
        ItemStack taken = take(level, pos);
        if (taken.isEmpty()) {
            return;
        }
        if (!(player instanceof FakePlayer)) { // a machine that clicks has no button to hold
            HeldClick.mark(player);
        }
        boolean empty = player.getMainHandItem().isEmpty();
        boolean room = !player.hasInfiniteMaterials() || player.getInventory().getFreeSlot() >= 0; // without any, creative has it vanish
        if (!room || !player.getInventory().add(taken)) {
            player.drop(taken, false, Prediction.PREDICTED);
        } else if (empty) {
            dev.nookworks.cooking.TrayBlock.keepHandEmpty(player.getInventory());
        }
        // the sound of a thing picked up, as when it lay on the rim
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1.4F + level.getRandom().nextFloat() * 0.8F);
    }

    /**
     * The press that took the ingot, held on: over the brine, or the bare cauldron its last level left, it does no more. A
     * water bucket in hand was poured over the brine, and a block set down against the cauldron. The bare one is asked about
     * here too: Nookworks 1.17.0 does not, and after it the answer is the same whichever of the two is asked.
     */
    @SubscribeEvent
    static void heldOn(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if ((state.is(Blocks.CAULDRON) || state.is(TecBlocks.BRINE_CAULDRON.get()) && lyingIn(state).isEmpty()) && HeldClick.repeats(player)) {
            event.setCancellationResult(dev.nookworks.block.Clicks.REFUSED);
            event.setCanceled(true);
            player.containerMenu.sendAllDataToRemote(); // the client, which cannot know, has used it up already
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

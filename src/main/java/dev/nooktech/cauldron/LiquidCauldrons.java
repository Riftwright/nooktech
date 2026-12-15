package dev.nooktech.cauldron;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.nooktech.NookTech;
import dev.nooktech.mixin.CauldronDispatcherAccess;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;
import net.neoforged.neoforge.fluids.CauldronFluidContent;

/**
 * What fills and empties a {@link LiquidCauldronBlock}, matching Nookworks' cauldrons of its own liquids (its
 * LiquidCauldrons): the liquid's bucket fills any cauldron, as a water or lava bucket does - an empty one, or one of
 * another liquid, whose contents it takes the place of; an empty bucket takes a full one back; a water, lava or powder
 * snow bucket replaces what is in it, as vanilla's do each other's. No bottles, either way. The liquid's own bucket
 * sounds, else the plain bucket's.
 * <p>
 * Which liquids: any other mod's liquid that has a bucket of its own and no cauldron of its own - one NeoForge knows of
 * (cauldron fluid content), or one a mod gave its bucket by hand on an empty, water, lava or powder snow cauldron. Never
 * vanilla's water, lava or powder snow, nor Nookworks' liquids (each of which has its cauldron: its oil's, its
 * methanol's, wood vinegar's, biodiesel's, liquid experience's, mercury's), nor the add-on's own coal tar, creosote oil
 * and benzene (each has its cauldron too since 2026-11-10, {@link TecCauldrons}: a Liquid Cauldron of one from an
 * earlier build becomes that cauldron, {@link LiquidCauldronBlockEntity#becomeOwn}), nor the add-on's brine (a cauldron
 * of water salted, no liquid of its own). Worked out once every mod has registered its cauldrons ({@link #interactions}),
 * from the items alone: no stack of one can be made then (1.0.0 made one, and stopped the game at load whenever another
 * mod had such a liquid - the drink add-on's session found it, 2026-12-08; gametest/ProbeLiquids has two for the tests).
 * <p>
 * A Dispenser holding one of those buckets and facing an empty cauldron fills it, the empty bucket kept, as Nookworks'
 * dispensers fill an empty cauldron with methanol; an empty bucket in one facing a full liquid cauldron draws it back
 * up, by Nookworks' own dispenser behaviour through the cauldron's fluid handler (LiquidCauldronBlockEntity#handler).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class LiquidCauldrons {
    public static final CauldronInteraction.Dispatcher LIQUID = new CauldronInteraction.Dispatcher();

    /** The buckets whose liquids go in one, found as the cauldrons' interactions are registered. */
    private static final Set<Item> BUCKETS = new LinkedHashSet<>();

    /** Their use on any cauldron, one object: a Dispenser asks whether it is still the one an empty cauldron answers with. */
    private static final CauldronInteraction POUR = LiquidCauldrons::pour;

    private LiquidCauldrons() {}

    /** {@code fluid}'s source: what a cauldron holds of a flowing liquid. */
    public static Fluid source(Fluid fluid) {
        return fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid;
    }

    /** Whether a liquid cauldron holds {@code fluid} (its source, by its bucket). */
    public static boolean takes(Fluid fluid) {
        Fluid source = source(fluid);
        return source != Fluids.EMPTY && BUCKETS.contains(source.getBucket());
    }

    /** The buckets that fill one: any other mod's liquid with no cauldron of its own. Public for tests. */
    public static Set<Item> buckets() {
        return Set.copyOf(BUCKETS);
    }

    @SubscribeEvent
    static void dispatchers(RegisterCauldronInteractionEvent.Dispatcher event) {
        event.register(NookTech.id("liquid"), LIQUID);
    }

    /**
     * Fired after NeoForge's cauldron fluid content is complete and every mod's dispatchers are registered: the buckets
     * that fill a liquid cauldron are worked out here, and each set to fill any cauldron (registerToAll, as Nookworks'
     * own buckets are); an empty bucket takes a full one back.
     */
    @SubscribeEvent
    static void interactions(RegisterCauldronInteractionEvent.Interaction event) {
        BUCKETS.clear();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof BucketItem bucket && !BUCKETS.contains(item) && cauldronless(bucket)) {
                BUCKETS.add(item);
            }
        }
        for (Item bucket : BUCKETS) {
            event.registerToAll(bucket, POUR);
        }
        CauldronInteractions.addDefaultInteractions(LIQUID);
        LIQUID.put(Items.BUCKET, LiquidCauldrons::takeBack);
    }

    /**
     * Whether {@code bucket} holds another mod's liquid that has no cauldron of its own: its fluid's own bucket, neither
     * vanilla's nor Nookworks', no cauldron NeoForge knows of for it, and nothing a mod set it to do on a plain cauldron -
     * by the item, as the dispatchers keep it: no stack can be made yet. A use a mod set on a tag of items is not seen
     * here (tags are not bound yet), but a cauldron asks its tags first, so that use still comes before ours; a Dispenser
     * asks too ({@link Dispense}).
     */
    static boolean cauldronless(BucketItem bucket) {
        Fluid fluid = source(bucket.content);
        if (fluid == Fluids.EMPTY || fluid.getBucket() != bucket) {
            return false;
        }
        String namespace = BuiltInRegistries.FLUID.getKey(fluid).getNamespace();
        if (namespace.equals("minecraft") || namespace.equals("nookworks") || TecCauldrons.cauldronOf(fluid) != null
                || CauldronFluidContent.getForFluid(fluid) != null) {
            return false;
        }
        for (CauldronInteraction.Dispatcher cauldron : List.of(CauldronInteractions.EMPTY, CauldronInteractions.WATER,
                CauldronInteractions.LAVA, CauldronInteractions.POWDER_SNOW)) {
            if (((CauldronDispatcherAccess) (Object) cauldron).nooktech$items().containsKey(bucket)) {
                return false;
            }
        }
        return true;
    }

    /** A bucket of a liquid it takes poured over a cauldron: a full liquid cauldron of it, the empty bucket handed back. */
    private static InteractionResult pour(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack held) {
        if (!(held.getItem() instanceof BucketItem bucket) || !takes(bucket.content)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            Fluid fluid = source(bucket.content);
            player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BUCKET)));
            player.awardStat(Stats.FILL_CAULDRON);
            player.awardStat(Stats.ITEM_USED.get(bucket)); // not the hand's: its bucket is spent by now
            fill(level, pos, fluid);
            level.playSound(null, pos, sound(fluid, true), SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(null, GameEvent.FLUID_PLACE, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** An empty bucket on a full liquid cauldron: the liquid's bucket back, the cauldron empty. Short of full, nothing. */
    private static InteractionResult takeBack(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack held) {
        if (!(level.getBlockEntity(pos) instanceof LiquidCauldronBlockEntity cauldron) || state.getValue(LayeredCauldronBlock.LEVEL) != 3
                || cauldron.fluid() == Fluids.EMPTY) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        Fluid fluid = cauldron.fluid();
        return CauldronInteractions.fillBucket(state, level, pos, player, hand, held, new ItemStack(fluid.getBucket()), s -> true,
                sound(fluid, false));
    }

    /** The cauldron at {@code pos} made a full one of {@code fluid}. Server side. */
    public static void fill(Level level, BlockPos pos, Fluid fluid) {
        level.setBlockAndUpdate(pos, TecBlocks.LIQUID_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        if (level.getBlockEntity(pos) instanceof LiquidCauldronBlockEntity cauldron) {
            cauldron.setFluid(fluid);
        }
    }

    /** The liquid's own bucket sound, pouring or filling, else the plain bucket's. */
    private static SoundEvent sound(Fluid fluid, boolean pouring) {
        SoundEvent own = fluid.getFluidType().getSound(pouring ? SoundActions.BUCKET_EMPTY : SoundActions.BUCKET_FILL);
        return own != null ? own : pouring ? SoundEvents.BUCKET_EMPTY : SoundEvents.BUCKET_FILL;
    }

    /**
     * Once every mod has set its dispensers' behaviours (Nookworks' for the add-on's buckets among them,
     * TecFluids.Setup): each bucket that fills a liquid cauldron is given the filling of an empty one, before whatever it
     * did.
     */
    @SubscribeEvent
    static void loaded(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> {
            for (Item bucket : BUCKETS) {
                DispenseItemBehavior before = DispenserBlock.DISPENSER_REGISTRY.get(bucket);
                if (!(before instanceof Dispense)) {
                    DispenserBlock.registerBehavior(bucket, new Dispense(before != null ? before : new DefaultDispenseItemBehavior()));
                }
            }
        });
    }

    /**
     * A Dispenser with a bucket of a liquid a liquid cauldron takes, facing an empty cauldron: fills it, the empty bucket
     * kept, with the dispenser's click and puff - unless a claim's edge lies between (Nookworks' DrawRights, as its own
     * dispensers ask), or an empty cauldron answers the bucket with another mod's use (one set on a tag). Facing anything
     * else, what the bucket did before.
     */
    static final class Dispense implements DispenseItemBehavior {
        private final DispenseItemBehavior before;
        private final DefaultDispenseItemBehavior poured = new DefaultDispenseItemBehavior() {
            @Override
            protected ItemStack execute(BlockSource source, ItemStack stack) {
                BlockPos front = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
                Fluid fluid = source(((BucketItem) stack.getItem()).content);
                fill(source.level(), front, fluid);
                source.level().playSound(null, front, sound(fluid, true), SoundSource.BLOCKS, 1.0F, 1.0F);
                source.level().gameEvent(null, GameEvent.FLUID_PLACE, front);
                return this.consumeWithRemainder(source, stack, new ItemStack(Items.BUCKET));
            }
        };

        Dispense(DispenseItemBehavior before) {
            this.before = before;
        }

        @Override
        public ItemStack dispense(BlockSource source, ItemStack stack) {
            ServerLevel level = source.level();
            BlockPos front = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
            if (stack.getItem() instanceof BucketItem bucket && takes(bucket.content) && level.isLoaded(front)
                    && level.getBlockState(front).is(Blocks.CAULDRON) && CauldronInteractions.EMPTY.get(stack) == POUR
                    && DrawRights.mayMove(level, source.pos(), source.blockEntity(), front, null)) {
                return this.poured.dispense(source, stack);
            }
            return this.before.dispense(source, stack);
        }
    }
}

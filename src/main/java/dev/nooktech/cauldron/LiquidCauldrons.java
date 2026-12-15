package dev.nooktech.cauldron;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import dev.nooktech.NookTech;
import dev.nooktech.mixin.CauldronDispatcherAccess;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecDispensing;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.fluid.LiquidDispensing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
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
 * dispensers fill an empty cauldron with methanol ({@link Dispense}, in the bucket's list, {@link #components}); an empty
 * bucket in one facing a full liquid cauldron draws it back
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

    /**
     * {@code fluid}'s source: what a cauldron holds of a flowing liquid. Since 26.4 a liquid is one fluid, its flowing
     * states its own, so this is the fluid itself; kept for what names a fluid by a bucket or a state.
     */
    public static Fluid source(Fluid fluid) {
        return fluid;
    }

    /** Whether a liquid cauldron holds {@code fluid} (its source, by its bucket). */
    public static boolean takes(Fluid fluid) {
        Fluid source = source(fluid);
        return source != Fluids.EMPTY && BUCKETS.contains(BuiltInRegistries.ITEM.getValue(source.getBucket()));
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
        Fluid fluid = source(bucket.getContent());
        if (fluid == Fluids.EMPTY || BuiltInRegistries.ITEM.getValue(fluid.getBucket()) != bucket) {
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
        if (!(held.getItem() instanceof BucketItem bucket) || !takes(bucket.getContent())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            Fluid fluid = source(bucket.getContent());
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
        return CauldronInteractions.fillBucket(state, level, pos, player, hand, held, new ItemStack(BuiltInRegistries.ITEM.getValue(fluid.getBucket())), s -> true,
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
        SoundEvent own = pouring ? fluid.getSound(SoundActions.BUCKET_EMPTY) : fluid.getPickupSound().orElse(null);
        return own != null ? own : pouring ? SoundEvents.BUCKET_EMPTY : SoundEvents.BUCKET_FILL;
    }

    /**
     * Each bucket that fills a liquid cauldron given the filling of an empty one before whatever it did, as the game sets
     * items' components (after the cauldrons' interactions, so {@link #BUCKETS} is known; Nookworks' buckets' list set
     * first, TecFluids.Setup): its list one of the add-on's that fills the cauldron and then goes on as the list it had -
     * vanilla's default ({@link TecDispensing#LIQUID_CAULDRON_BUCKET}), vanilla's filled bucket's
     * ({@link TecDispensing#LIQUID_CAULDRON_FILLED_BUCKET}) or Nookworks' liquid bucket's
     * ({@link TecDispensing#LIQUID_CAULDRON_LIQUID_BUCKET}). Since 26.4 a dispenser's behaviour is a list of data: a
     * bucket whose mod gave it a list of its own is left to that list.
     */
    @SubscribeEvent
    static void components(ModifyDefaultComponentsEvent event) {
        event.modifyMatching((item, components) -> BUCKETS.contains(item) && ours(components.get(DataComponents.DISPENSE_BEHAVIOR)) != null,
                (components, context, item) -> components.set(DataComponents.DISPENSE_BEHAVIOR,
                        context.getOrThrow(ours(components.get(DataComponents.DISPENSE_BEHAVIOR)))));
    }

    /** The add-on's list for a bucket with {@code before} (filling an empty cauldron, then {@code before}'s own), or null. */
    private static @Nullable ResourceKey<List<DispenseBehavior>> ours(@Nullable Holder<List<DispenseBehavior>> before) {
        if (before == null || before.is(DispenseBehaviorIds.DEFAULT)) {
            return TecDispensing.LIQUID_CAULDRON_BUCKET;
        }
        if (before.is(DispenseBehaviorIds.FILLED_BUCKET)) {
            return TecDispensing.LIQUID_CAULDRON_FILLED_BUCKET;
        }
        return before.is(LiquidDispensing.LIQUID_BUCKET) ? TecDispensing.LIQUID_CAULDRON_LIQUID_BUCKET : null;
    }

    /**
     * A Dispenser with a bucket of a liquid a liquid cauldron takes, facing an empty cauldron: fills it, the empty bucket
     * kept, with the dispenser's click and puff - unless a claim's edge lies between (Nookworks' DrawRights, as its own
     * dispensers ask), or an empty cauldron answers the bucket with another mod's use (one set on a tag). Facing anything
     * else, the rest of its list: what the bucket did before ({@code nooktech:fill_liquid_cauldron}).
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
            ServerLevel level = source.level();
            BlockPos front = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
            if (stack.getItem() instanceof BucketItem bucket && takes(bucket.getContent()) && level.isLoaded(front)
                    && level.getBlockState(front).is(Blocks.CAULDRON) && CauldronInteractions.EMPTY.get(stack) == POUR
                    && DrawRights.mayMove(level, source.pos(), source.blockEntity(), front, null)) {
                Fluid fluid = source(bucket.getContent());
                fill(level, front, fluid);
                level.playSound(null, front, sound(fluid, true), SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(null, GameEvent.FLUID_PLACE, front);
                return DispenseBehavior.consumeWithRemainder(source, stack, new ItemStack(Items.BUCKET));
            }
            return DispenseResult.failure();
        }
    }
}

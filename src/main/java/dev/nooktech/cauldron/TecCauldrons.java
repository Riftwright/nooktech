package dev.nooktech.cauldron;

import java.util.List;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;
import net.neoforged.neoforge.fluids.RegisterCauldronFluidContentEvent;

/**
 * The cauldrons of the add-on's own liquids (the user, 2026-11-10: 「大釜はAで作っていいよ」): coal tar, creosote oil and
 * benzene, each a cauldron of its own ({@link TecCauldronBlock}), as Nookworks has one for each of its liquids (its
 * fluid.LiquidCauldrons) and filled and emptied as those are: the liquid's bucket fills any cauldron, as a water or lava
 * bucket does - an empty one, or one of another liquid, whose contents it takes the place of; an empty bucket takes a
 * full one back; a water, lava or powder snow bucket replaces what is in it, as vanilla's do each other's. No bottles,
 * either way: a level is a third of a bucket and a bottle a quarter. The liquid's own bucket sounds.
 * <p>
 * Each is registered with NeoForge as a cauldron of its liquid ({@link #fluid}: a bucket's worth in three levels), so
 * a pipe, a tank and a Dispenser's bucket (Nookworks' LiquidDispensing) fill an empty cauldron with it and draw it back
 * out a bucket at a time, as they do a cauldron of water. The Liquid Cauldron ({@link LiquidCauldronBlock}) is left for
 * other mods' liquids with no cauldron of their own; one of the add-on's three that an earlier build put in one becomes
 * its own cauldron ({@link LiquidCauldronBlockEntity#becomeOwn}).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class TecCauldrons {
    public static final CauldronInteraction.Dispatcher COAL_TAR = new CauldronInteraction.Dispatcher();
    public static final CauldronInteraction.Dispatcher CREOSOTE_OIL = new CauldronInteraction.Dispatcher();
    public static final CauldronInteraction.Dispatcher BENZENE = new CauldronInteraction.Dispatcher();

    /** A bucket's worth: what a full one holds, in mB. */
    public static final int BUCKET = 1_000;

    /** One of the add-on's cauldrons: its name, its interactions, its block, its bucket and its liquid. */
    public record Kind(String name, CauldronInteraction.Dispatcher interactions, Supplier<? extends Block> block, Supplier<? extends Item> bucket,
            Supplier<? extends Fluid> fluid) {}

    private TecCauldrons() {}

    /** The three, in the order the add-on lists its liquids. Read only once registration is done. */
    public static List<Kind> kinds() {
        return List.of(new Kind("coal_tar", COAL_TAR, TecBlocks.COAL_TAR_CAULDRON, TecFluids.COAL_TAR_BUCKET, TecFluids.COAL_TAR),
                new Kind("creosote_oil", CREOSOTE_OIL, TecBlocks.CREOSOTE_OIL_CAULDRON, TecFluids.CREOSOTE_OIL_BUCKET, TecFluids.CREOSOTE_OIL),
                new Kind("benzene", BENZENE, TecBlocks.BENZENE_CAULDRON, TecFluids.BENZENE_BUCKET, TecFluids.BENZENE));
    }

    /** The add-on's own cauldron of {@code fluid} (still or flowing), or null for a liquid that is none of its three. */
    public static @Nullable Block cauldronOf(Fluid fluid) {
        Fluid source = LiquidCauldrons.source(fluid);
        for (Kind kind : kinds()) {
            if (kind.fluid().get() == source) {
                return kind.block().get();
            }
        }
        return null;
    }

    /** A cauldron of {@code block} at {@code level} (1 to 3). */
    public static BlockState at(Block block, int level) {
        return block.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, Math.clamp(level, 1, LayeredCauldronBlock.MAX_FILL_LEVEL));
    }

    @SubscribeEvent
    static void dispatchers(RegisterCauldronInteractionEvent.Dispatcher event) {
        for (Kind kind : kinds()) {
            event.register(NookTech.id(kind.name()), kind.interactions());
        }
    }

    /** Each liquid's bucket fills any cauldron; an empty bucket takes a full one back; the rest as any cauldron. */
    @SubscribeEvent
    static void interactions(RegisterCauldronInteractionEvent.Interaction event) {
        for (Kind kind : kinds()) {
            event.registerToAll(kind.bucket().get(), (state, level, pos, player, hand, held) -> CauldronInteractions.emptyBucket(level, pos, player,
                    hand, held, at(kind.block().get(), LayeredCauldronBlock.MAX_FILL_LEVEL), sound(kind.fluid().get(), true)));
            CauldronInteractions.addDefaultInteractions(kind.interactions());
            kind.interactions().put(Items.BUCKET, (state, level, pos, player, hand, held) -> CauldronInteractions.fillBucket(state, level, pos,
                    player, hand, held, new ItemStack(kind.bucket().get()), s -> s.getValue(LayeredCauldronBlock.LEVEL) == LayeredCauldronBlock.MAX_FILL_LEVEL,
                    sound(kind.fluid().get(), false)));
        }
    }

    /** Pipes, tanks and dispensers fill and drain them as a cauldron of water: a bucket's worth, three levels. */
    @SubscribeEvent
    static void fluid(RegisterCauldronFluidContentEvent event) {
        for (Kind kind : kinds()) {
            event.register(kind.block().get(), kind.fluid().get(), BUCKET, LayeredCauldronBlock.LEVEL);
        }
    }

    /** The liquid's own bucket sound, pouring or filling, else the plain bucket's. */
    static SoundEvent sound(Fluid fluid, boolean pouring) {
        SoundEvent own = fluid.getFluidType().getSound(pouring ? SoundActions.BUCKET_EMPTY : SoundActions.BUCKET_FILL);
        return own != null ? own : pouring ? SoundEvents.BUCKET_EMPTY : SoundEvents.BUCKET_FILL;
    }
}

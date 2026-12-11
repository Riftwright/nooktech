package dev.nooktech.registry;

import java.util.List;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import dev.nooktech.NookTech;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TecComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, NookTech.MODID);

    /**
     * The pole a Wire Coil's wire was started at, or the anchor (its foot) a Zipline Cable's cable was - where, and in
     * which dimension (a start of the Overworld is no start in the Nether) - until it is tied off at another or let go
     * (WireCoilItem, ZiplineCableItem). Seen by every client, which draws the line from there to the hand holding it.
     */
    public static final Supplier<DataComponentType<GlobalPos>> WIRE_START = COMPONENTS.registerComponentType("wire_start",
            b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    /**
     * The Coordinate Transporter a Wrench is setting coordinates for (TransporterLinking): where, and in which dimension,
     * until that transporter is sneak-clicked again. Seen by the client, so its click on a block face is not taken for a turn.
     */
    public static final Supplier<DataComponentType<GlobalPos>> TRANSPORTER_LINK = COMPONENTS.registerComponentType("transporter_link",
            b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    /**
     * Where a packed Storage Barrel was packed (and in which dimension), kept in its item and its block until it is opened:
     * opened somewhere else, it was moved - the quest book's "moving the storehouse" (Packing).
     */
    public static final Supplier<DataComponentType<GlobalPos>> PACKED_AT = COMPONENTS.registerComponentType("packed_at",
            b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    /**
     * An Enchanter's enchanting seed, kept in its item when it is broken and its own again when it is set down (its loot
     * table copies it): drawn anew at every placing, the level its screen shows was drawn again for nothing by breaking
     * it and setting it down, where the table it is built from draws a player's anew only after they enchant.
     */
    /**
     * What a Cargo Bale holds: one kind of item and how many of it, up to eight stacks (dev.nooktech.packing.Bales). Seen by
     * every client, which names the bale after it.
     */
    public static final Supplier<DataComponentType<dev.nooktech.packing.BaleContents>> BALE = COMPONENTS.registerComponentType("bale",
            b -> b.persistent(dev.nooktech.packing.BaleContents.CODEC).networkSynchronized(dev.nooktech.packing.BaleContents.STREAM_CODEC));

    /**
     * A Powered Loom's whole design (dev.nooktech.loom.BannerDesign), hidden layers and all, on the banner its screen is
     * sent as the design (PoweredLoomMenu#design): the banner alone shows only the layers woven.
     */
    public static final Supplier<DataComponentType<dev.nooktech.loom.BannerDesign>> LOOM_DESIGN = COMPONENTS.registerComponentType("loom_design",
            b -> b.persistent(dev.nooktech.loom.BannerDesign.CODEC).networkSynchronized(dev.nooktech.loom.BannerDesign.STREAM_CODEC));

    public static final Supplier<DataComponentType<Integer>> ENCHANTMENT_SEED = COMPONENTS.registerComponentType("enchantment_seed",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));

    /**
     * The charges a lump of limestone already taken into a Blast Furnace still serves (of eight), kept in its item when it
     * is broken: lost, up to seven-eighths of a lump went with every move (the 2026-10-29 review).
     */
    public static final Supplier<DataComponentType<Integer>> FLUX_LEFT = COMPONENTS.registerComponentType("flux_left",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));

    /**
     * The batches the magma cream and the sulfur dust a Nookworks Stirring Tank already took still serve
     * (TecAttachments.MAGMA_LEFT, SULFUR_LEFT), kept in its item when it is broken, as Nookworks keeps its caustic soda's.
     */
    public static final Supplier<DataComponentType<Integer>> MAGMA_LEFT = COMPONENTS.registerComponentType("magma_left",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));
    public static final Supplier<DataComponentType<Integer>> SULFUR_LEFT = COMPONENTS.registerComponentType("sulfur_left",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));

    /**
     * The Velarium Dust (in sixths) and the Limestone Powder (in quarters) a Centrifuge has built up toward its next whole
     * one, kept in its item when it is broken and its own again when it is set down, as its power and its oil are: a move
     * lost up to five sixths of a dust (the 0.3.0 review).
     */
    public static final Supplier<DataComponentType<Integer>> VELARIUM_DUST_SIXTHS = COMPONENTS.registerComponentType("velarium_dust_sixths",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));
    public static final Supplier<DataComponentType<Integer>> LIMESTONE_PROGRESS = COMPONENTS.registerComponentType("limestone_progress",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));

    /**
     * The dyes a Dye Works' gunpowder and its iron already taken still serve, kept in its item when it is broken and its
     * own again when it is set down, as the Stirring Tank's catalysts are (MAGMA_LEFT); its benzene and methanol go with
     * its held liquids. METHANOL_HELD (in mB) is no longer written: it was its methanol while that was a count, before
     * Nookworks had the liquid, and is kept registered so an item broken then loads, and sets down with that methanol.
     */
    public static final Supplier<DataComponentType<Integer>> METHANOL_HELD = COMPONENTS.registerComponentType("methanol_held",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));
    public static final Supplier<DataComponentType<Integer>> GUNPOWDER_LEFT = COMPONENTS.registerComponentType("gunpowder_left",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));
    public static final Supplier<DataComponentType<Integer>> IRON_LEFT = COMPONENTS.registerComponentType("iron_left",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));

    /**
     * A Mob Data Bank's book, redstone map and the game time it last had power, kept in its item when it is broken and its
     * own again when it is set down (dev.nooktech.databank.MobDataBankBlockEntity): its eggs are not lost to a move, and
     * the hours it lies unpowered count against its data as they would standing.
     */
    public static final Supplier<DataComponentType<dev.nooktech.databank.MobData>> MOB_DATA = COMPONENTS.registerComponentType("mob_data",
            b -> b.persistent(dev.nooktech.databank.MobData.CODEC).networkSynchronized(dev.nooktech.databank.MobData.STREAM_CODEC));

    /**
     * Marks a photo print as a Monitor Controller's copy of a photo in a player's camera, taken onto its screen without
     * printing (MonitorControllerBlockEntity#takeFromCamera): it stays in the photo place it was put in - clicked, it is
     * taken off the screen, not into a hand - and is never dropped, so no print is had for nothing.
     */
    /** A Nookworks Mob Bottle reinforced with Fine Glass: it takes a mob at any health (dev.nooktech.glass.ReinforcedMobBottle). */
    public static final Supplier<DataComponentType<Unit>> REINFORCED = COMPONENTS.registerComponentType("reinforced",
            b -> b.persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC));
    public static final Supplier<DataComponentType<Unit>> SCREEN_COPY = COMPONENTS.registerComponentType("screen_copy",
            b -> b.persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC));

    /**
     * What a Large Quarry had dug and held for want of room, by kind, kept in its item when it is broken and its own again
     * when it is set down, as its power is (dev.nooktech.quarry.LargeQuarryBlockEntity): dropped, a full store came to some
     * two thousand stacks on the ground at once, and the server stood still half a minute (the 2026-12-04 self-review).
     */
    public static final Supplier<DataComponentType<List<dev.nooktech.quarry.HeldKind>>> LARGE_QUARRY_HELD = COMPONENTS.registerComponentType(
            "large_quarry_held", b -> b.persistent(dev.nooktech.quarry.HeldKind.CODEC.listOf())
                    .networkSynchronized(dev.nooktech.quarry.HeldKind.STREAM_CODEC.apply(ByteBufCodecs.list())));

    private TecComponents() {}
}

package dev.nooktech.machine;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecParts;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.upgrade.MachineUpgrades;
import dev.nooktech.registry.TecItems;
import dev.nookworks.feature.Features;
import dev.nookworks.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The stone of the other dimensions' depths made in play, since nothing is ever generated (the user, 2026-10-28), and the
 * sulfur that takes:
 * <ul>
 * <li>Nookworks' Compressor (mixin.CompressingMixin) presses nine cobblestone into five cobbled deepslate, nine Nether
 * Grit into nine netherrack, nine End Gravel into nine end stone - one for one, as its Crusher grinds one rock into one
 * grit - and nine limestone powder into a Limestone Lump for the Blast Furnace; with the steelworks (DECISIONS, "0.3.0's
 * content") nine Iron Dust into nine Iron Pellets and nine Coal Dust into nine Briquettes - one for one, pressed together,
 * nothing lost or gained - and, only under a velarium speed gear, {@link #GRAPHITE_PER_DIAMOND} Graphite into a Diamond;
 * only under a netherite or velarium one, nine Hardened Steel into a Forged Rotor (DECISIONS, "End-game parts, 0.3.0")
 * (mixin.CompressorMixin counts and gates those; the Compressor itself presses only nines).</li>
 * <li>Its Stirring Tank (mixin.StirringTankMixin) stirs gravel with magma cream into Nether Grit, Nether Grit with sulfur
 * dust and water into End Gravel, and washes gunpowder with water down to its sulfur.</li>
 * </ul>
 */
public final class Renewables {
    /** Gravel stirred into Nether Grit, one for one, a magma cream serving this many. */
    public static final int GRIT_PER_CREAM = 8;
    /** Nether Grit stirred into End Gravel, one for one, a sulfur dust serving this many. */
    public static final int GRAVEL_PER_SULFUR = 8;
    /** The water an End Gravel is stirred with (mB). */
    public static final int WATER_PER_END_GRAVEL = 125;
    /**
     * Gunpowder washed for one sulfur dust: the saltpetre dissolves away, the charcoal and sulfur settle. Nookworks makes
     * three gunpowder of one dust, so the round trip loses a quarter.
     */
    public static final int GUNPOWDER_PER_SULFUR = 4;
    /** The water a sulfur dust is washed out with (mB). */
    public static final int WATER_PER_SULFUR = 250;
    /** The water a quicklime is slaked in for its calcite (mB): the milk of lime the gas is blown through. */
    public static final int WATER_PER_CALCITE = 250;

    /** What Nookworks' Compressor takes at a time, its own {@code Compressing.TAKES}: a pressing of nine. */
    public static final int NINE = 9;
    /**
     * Graphite pressed into a Diamond: sixteen, under a velarium gear alone (the user, 2026-11-03). Graphite is carbon as a
     * diamond is; the pressure that turns one into the other is the far end of what the Compressor can be made to do.
     */
    public static final int GRAPHITE_PER_DIAMOND = 16;

    /**
     * Nine Hardened Steel pressed into a Forged Rotor, under a netherite or velarium gear alone: the force that forges a
     * rotor out of quenched steel is past what an ungeared press, or a gold or diamond gear, gives it.
     */
    public static final int HARDENED_STEEL_PER_ROTOR = NINE;

    /** The speed gear a pressing asks for in the Compressor: none, a netherite one or better, or a velarium one. */
    public enum Gate {
        NONE, NETHERITE, VELARIUM;

        /** Whether {@code part}, the upgrade fitted (empty for none), lets this pressing through. */
        public boolean admits(ItemStack part) {
            return switch (this) {
                case NONE -> true;
                case NETHERITE -> part.is(ModItems.NETHERITE_SORTER_GEAR.get()) || part.is(ModItems.VELARIUM_SORTER_GEAR.get());
                case VELARIUM -> part.is(ModItems.VELARIUM_SORTER_GEAR.get());
            };
        }

        /**
         * Whether a gear that lets this pressing through can be had: Nookworks' speed gears are of its sorting part (its
         * redstone under them, a velarium one of its velarium too), and a pack or a world may leave those out. The
         * Compressor presses as before for whoever holds such a gear from before; what is shown of its work (JEI, REI)
         * leaves out a pressing that asks for a gear none can make.
         */
        public boolean had() {
            return switch (this) {
                case NONE -> true;
                case NETHERITE -> Features.enabled(ModItems.NETHERITE_SORTER_GEAR.get()) || Features.enabled(ModItems.VELARIUM_SORTER_GEAR.get());
                case VELARIUM -> Features.enabled(ModItems.VELARIUM_SORTER_GEAR.get());
            };
        }

        /** Its JEI note's key under jei.nooktech.note (empty for none). */
        public String note() {
            return switch (this) {
                case NONE -> "";
                case NETHERITE -> "netherite_gear";
                case VELARIUM -> "velarium_gear";
            };
        }
    }

    /** One of the add-on's pressings: what it makes, how many it takes, and the speed gear it asks for. */
    public record Pressing(ItemStack result, int takes, Gate gate) {}

    /** The pressings that are always had, and the same with the steelworks' own; made once the items are there. */
    private static Map<Item, Pressing> base;
    private static Map<Item, Pressing> withSteelworks;
    /** The steelworks' without those that ask for a gear: with machine upgrades off the Compressor takes none. */
    private static Map<Item, Pressing> withSteelworksUngeared;

    /**
     * The add-on's pressings in the Compressor, beside the crafting table's nine-into-one: the steelworks' while that part
     * is on, as it is now - asked each time, as a client on a server goes by the server's parts (kept from the first call,
     * a client that joined a server with the steelworks off kept it so in the next world, and the other way round). With
     * machine upgrades off the Compressor has no gear slot, so a pressing that asks for a gear is none: JEI showed sixteen
     * Graphite pressed into a Diamond under a velarium gear, the press took the Graphite and its screen asked for a gear
     * it had nowhere to put (the self-check of 2026-11-28).
     */
    public static synchronized Map<Item, Pressing> pressings() {
        if (base == null) {
            Map<Item, Pressing> map = new LinkedHashMap<>();
            map.put(Items.COBBLESTONE, nine(new ItemStack(Items.COBBLED_DEEPSLATE, 5)));
            map.put(ModItems.NETHER_GRIT.get(), nine(new ItemStack(Items.NETHERRACK, 9)));
            map.put(ModItems.END_GRAVEL.get(), nine(new ItemStack(Items.END_STONE, 9)));
            base = Collections.unmodifiableMap(new LinkedHashMap<>(map));
            map.put(TecItems.LIMESTONE_POWDER.get(), nine(new ItemStack(TecItems.LIMESTONE_LUMP.get())));
            map.put(TecItems.IRON_DUST.get(), nine(new ItemStack(TecItems.IRON_PELLETS.get(), NINE)));
            map.put(TecItems.COAL_DUST.get(), nine(new ItemStack(TecItems.BRIQUETTE.get(), NINE)));
            map.put(TecItems.GRAPHITE.get(), new Pressing(new ItemStack(Items.DIAMOND), GRAPHITE_PER_DIAMOND, Gate.VELARIUM));
            map.put(TecItems.HARDENED_STEEL.get(), new Pressing(new ItemStack(TecItems.FORGED_ROTOR.get()), HARDENED_STEEL_PER_ROTOR, Gate.NETHERITE));
            withSteelworks = Collections.unmodifiableMap(map);
            Map<Item, Pressing> ungeared = new LinkedHashMap<>(map);
            ungeared.values().removeIf(pressing -> pressing.gate() != Gate.NONE);
            withSteelworksUngeared = Collections.unmodifiableMap(ungeared);
        }
        if (!TecParts.enabled(TecParts.STEELWORKS)) {
            return base;
        }
        return dev.nooktech.TecStartupConfig.machineUpgrades() ? withSteelworks : withSteelworksUngeared;
    }

    private static Pressing nine(ItemStack result) {
        return new Pressing(result, NINE, Gate.NONE);
    }

    /** What each of the add-on's pressings makes, by what it takes (JEI, the Compressor's list of what it takes). */
    public static Map<Item, ItemStack> pressed() {
        Map<Item, ItemStack> results = new LinkedHashMap<>();
        pressings().forEach((item, pressing) -> results.put(item, pressing.result()));
        return results;
    }

    private static @Nullable Pressing pressing(ItemStack one) {
        return one.isEmpty() || !one.getComponentsPatch().isEmpty() ? null : pressings().get(one.getItem());
    }

    /** What {@code one} presses into here (its pressing's count of it at a time), or empty. */
    public static ItemStack pressed(ItemStack one) {
        Pressing pressing = pressing(one);
        return pressing == null ? ItemStack.EMPTY : pressing.result().copy();
    }

    /** How many of {@code stack} a press takes: its pressing's count, or the Compressor's nine. */
    public static int takes(ItemStack stack) {
        Pressing pressing = pressing(stack);
        return pressing == null ? NINE : pressing.takes();
    }

    /** Whether {@code stack} presses only under a speed gear (a velarium one, or a netherite one or better). */
    public static boolean gated(ItemStack stack) {
        Pressing pressing = pressing(stack);
        return pressing != null && pressing.gate() != Gate.NONE;
    }

    /** The speed gear {@code stack}'s pressing asks for: {@link Gate#NONE} for none, or no pressing of ours. */
    public static Gate gate(ItemStack stack) {
        Pressing pressing = pressing(stack);
        return pressing == null ? Gate.NONE : pressing.gate();
    }

    /** Whether {@code compressor} presses {@code stack} as it is fitted: anything but a gated pressing, that with its gear. */
    public static boolean pressesIn(BlockEntity compressor, ItemStack stack) {
        Pressing pressing = pressing(stack);
        if (pressing == null || pressing.gate() == Gate.NONE) {
            return true;
        }
        MachineUpgrades fitted = compressor.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        return fitted != null && pressing.gate().admits(fitted.part());
    }

    /** What the Stirring Tank makes of {@code stack} beyond Nookworks' own work, and with what. */
    public enum Stir {
        NETHER_GRIT, END_GRAVEL, SULFUR,
        /** Sand and dirt with creosote oil and liquid experience from the tank's two tanks of ours ({@link SoulStirring}). */
        SOUL_SAND, SOUL_SOIL,
        /**
         * Quicklime slaked in water and carbonated by a Lime Kiln's carbon dioxide, come along Nookworks' Ducts
         * ({@link dev.nooktech.steel.KilnGas}): calcite, as a precipitated-calcium-carbonate works makes it - only while
         * the gas comes (the user, 2026-12-05: two machines working at once).
         */
        CALCITE;

        /**
         * What it stirs {@code stack} into, or null for nothing of ours. Dirt is Nookworks' mud too: which of the two a
         * tank makes of it is its own to say, by what it holds (mixin.StirringTankMixin).
         */
        public static Stir of(ItemStack stack) {
            if (stack.is(Items.GRAVEL)) {
                return NETHER_GRIT;
            }
            if (stack.is(ModItems.NETHER_GRIT.get())) {
                return END_GRAVEL;
            }
            if (stack.is(Items.SAND)) {
                return SOUL_SAND;
            }
            if (stack.is(Items.DIRT)) {
                return SOUL_SOIL;
            }
            if (stack.is(dev.nooktech.registry.TecItems.QUICKLIME.get())) {
                return CALCITE;
            }
            return stack.is(Items.GUNPOWDER) ? SULFUR : null;
        }

        /** What a job takes: one kind of thing. */
        public Item input() {
            return switch (this) {
                case NETHER_GRIT -> Items.GRAVEL;
                case END_GRAVEL -> ModItems.NETHER_GRIT.get();
                case SULFUR -> Items.GUNPOWDER;
                case SOUL_SAND -> Items.SAND;
                case SOUL_SOIL -> Items.DIRT;
                case CALCITE -> dev.nooktech.registry.TecItems.QUICKLIME.get();
            };
        }

        /** Whether it is stirred with the two liquids of the tank's own tanks of ours. */
        public boolean soul() {
            return this == SOUL_SAND || this == SOUL_SOIL;
        }

        /** The creosote oil one job takes (mB). */
        public int creosote() {
            return this.soul() ? SoulStirring.CREOSOTE_PER_BLOCK : 0;
        }

        /** The liquid experience one job takes (mB). */
        public int experience() {
            return this.soul() ? SoulStirring.EXPERIENCE_PER_BLOCK : 0;
        }

        /** What one job makes. */
        public ItemStack result() {
            return switch (this) {
                case NETHER_GRIT -> new ItemStack(ModItems.NETHER_GRIT.get());
                case END_GRAVEL -> new ItemStack(ModItems.END_GRAVEL.get());
                case SULFUR -> new ItemStack(ModItems.SULFUR_DUST.get());
                case SOUL_SAND -> new ItemStack(Items.SOUL_SAND);
                case SOUL_SOIL -> new ItemStack(Items.SOUL_SOIL);
                case CALCITE -> new ItemStack(Items.CALCITE);
            };
        }

        /** How many of its input one job takes. */
        public int takes() {
            return this == SULFUR ? GUNPOWDER_PER_SULFUR : 1;
        }

        /** The water one job takes (mB). */
        public int water() {
            return switch (this) {
                case NETHER_GRIT, SOUL_SAND, SOUL_SOIL -> 0;
                case END_GRAVEL -> WATER_PER_END_GRAVEL;
                case SULFUR -> WATER_PER_SULFUR;
                case CALCITE -> WATER_PER_CALCITE;
            };
        }

        /** Its catalyst, served from the tank's catalyst slot, or null for none. */
        public Item catalyst() {
            return switch (this) {
                case NETHER_GRIT -> Items.MAGMA_CREAM;
                case END_GRAVEL -> ModItems.SULFUR_DUST.get();
                case SULFUR, SOUL_SAND, SOUL_SOIL, CALCITE -> null;
            };
        }

        /** Whether it is carbonated by a Lime Kiln's gas, come by duct: it works only while the gas comes. */
        public boolean gassed() {
            return this == CALCITE;
        }

        /** How many jobs one catalyst serves. */
        public int perCatalyst() {
            return this == NETHER_GRIT ? GRIT_PER_CREAM : GRAVEL_PER_SULFUR;
        }
    }

    private Renewables() {}
}

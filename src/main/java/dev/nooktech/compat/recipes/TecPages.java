package dev.nooktech.compat.recipes;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import dev.nooktech.TecParts;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nookworks.feature.Features;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import org.jspecify.annotations.Nullable;

/**
 * What the add-on tells a recipe viewer beside its pages' contents, said once for JEI ({@code compat.jei}) and REI
 * ({@code compat.rei}), and knowing neither: the pages a machine's arrow opens, the machines that are stations of a
 * page, and the things hidden while their part is switched off.
 */
public final class TecPages {
    /** A page a machine works by: one of ours ({@link ProcessPages.Page}, {@link Own}), or another's ({@link Other}). */
    public sealed interface Opens permits ProcessPages.Page, Own, Other {}

    /** The add-on's pages that are not a process page (WirePages, UpgradePages). */
    public enum Own implements Opens {
        WIRE_DRAWING, UPGRADES
    }

    /** Nookworks' sifting pages and the game's own, which a machine of ours works by. */
    public enum Other implements Opens {
        SIFTING, CRAFTING, SMITHING, BREWING
    }

    /**
     * A machine's arrow: the recipe pages a click on it opens, and the part (TecParts) the machine belongs to - or, with
     * {@code machine}, the machine itself, asked whether it can be had: its part, the parts under it and what of
     * Nookworks' it is made of (the Machine Chassis), which the part's name alone does not say (r2, Gemini I-08).
     */
    private record Arrow(Opens pages, String part, @Nullable Supplier<? extends ItemLike> machine) {
        Arrow(Opens pages, String part) {
            this(pages, part, null);
        }

        boolean on() {
            return this.machine != null ? TecParts.enabled(this.machine.get()) : TecParts.enabled(this.part);
        }
    }

    /**
     * The machines whose arrow opens recipe pages, by their screen's layout: the pages each is the station of
     * ({@link #stations}). The Fishing Machine, the Enchanter, the Enchantment Extractor, the Block Breaker and the
     * Block Placer have an arrow but no pages to open, so they are not here.
     */
    private static final Map<TecLayout, Arrow> ARROWS = Map.ofEntries(
            Map.entry(TecLayout.ELECTRIC_SIFTER, new Arrow(Other.SIFTING, TecParts.ELECTRIC_SIFTER)),
            Map.entry(TecLayout.WIRE_DRAWER, new Arrow(Own.WIRE_DRAWING, TecParts.WIRE_DRAWER)),
            Map.entry(TecLayout.PUMPKIN_CARVER, new Arrow(ProcessPages.PUMPKIN_CARVING, TecParts.PUMPKIN_CARVER)),
            Map.entry(TecLayout.WOODCUTTER, new Arrow(ProcessPages.WOODCUTTING, TecParts.WOODCUTTER, TecItems.WOODCUTTER)),
            Map.entry(TecLayout.POWERED_SMITHING_TABLE, new Arrow(Other.SMITHING, TecParts.WORKSTATIONS, TecItems.POWERED_SMITHING_TABLE)),
            Map.entry(TecLayout.CENTRIFUGE, new Arrow(ProcessPages.CENTRIFUGE, TecParts.CENTRIFUGE)),
            Map.entry(TecLayout.AUTO_BREWER, new Arrow(Other.BREWING, TecParts.AUTO_BREWER)),
            Map.entry(TecLayout.AUTO_CRAFTER, new Arrow(Other.CRAFTING, TecParts.AUTO_CRAFTER)),
            Map.entry(TecLayout.COKE_OVEN, new Arrow(ProcessPages.COKE_OVEN, TecParts.STEELWORKS)),
            Map.entry(TecLayout.BLAST_FURNACE, new Arrow(ProcessPages.BLAST_FURNACE, TecParts.STEELWORKS)),
            Map.entry(TecLayout.SINTER_MACHINE, new Arrow(ProcessPages.SINTER_MACHINE, TecParts.STEELWORKS)),
            Map.entry(TecLayout.LIME_KILN, new Arrow(ProcessPages.LIME_KILN, TecParts.STEELWORKS)),
            Map.entry(TecLayout.CONVERTER, new Arrow(ProcessPages.CONVERTER, TecParts.STEELWORKS)),
            Map.entry(TecLayout.ARC_FURNACE, new Arrow(ProcessPages.ARC_FURNACE, TecParts.STEELWORKS)),
            Map.entry(TecLayout.DESULFURIZER, new Arrow(ProcessPages.DESULFURIZER, TecParts.STEELWORKS)),
            Map.entry(TecLayout.TAR_STILL, new Arrow(ProcessPages.TAR_STILL, TecParts.COAL_TAR)));

    /**
     * The recipe pages a click on the arrow of a machine with {@code layout} opens; null where its screen has no arrow,
     * the machine has no pages, or its part is switched off - asked at each look, so a client on a server follows the
     * server's parts.
     */
    public static @Nullable Opens arrowPages(TecLayout layout) {
        Arrow arrow = ARROWS.get(layout);
        return arrow == null || layout.gauge() != TecLayout.Gauge.ARROW || !arrow.on() ? null : arrow.pages();
    }

    /**
     * Every machine that is a station of a page, each while its part is on: the add-on's on its own pages, on Nookworks'
     * sifting pages and on the game's own, and Nookworks' on the add-on's (its Generator, Stirring Tank and Compressor).
     * The Storage Terminal's is the storage part's own ({@link #storageStations}).
     */
    public static void stations(BiConsumer<Opens, ItemLike> station) {
        if (TecParts.enabled(TecParts.ELECTRIC_SIFTER)) {
            station.accept(Other.SIFTING, TecItems.ELECTRIC_SIFTER.get());
        }
        if (TecParts.enabled(TecParts.WIRE_DRAWER)) {
            station.accept(Own.WIRE_DRAWING, TecItems.WIRE_DRAWER.get());
        }
        if (TecParts.enabled(TecParts.PUMPKIN_CARVER)) {
            station.accept(ProcessPages.PUMPKIN_CARVING, TecItems.PUMPKIN_CARVER.get());
        }
        if (TecParts.enabled(TecItems.WOODCUTTER.get())) {
            station.accept(ProcessPages.WOODCUTTING, TecItems.WOODCUTTER.get());
        }
        if (TecParts.enabled(TecItems.POWERED_SMITHING_TABLE.get())) {
            station.accept(Other.SMITHING, TecItems.POWERED_SMITHING_TABLE.get()); // it works the table's own recipes
        }
        if (TecParts.enabled(TecItems.CENTRIFUGE.get())) {
            station.accept(ProcessPages.CENTRIFUGE, TecItems.CENTRIFUGE.get());
        }
        if (TecParts.enabled(TecParts.AUTO_CRAFTER)) {
            station.accept(Other.CRAFTING, TecItems.AUTO_CRAFTER.get()); // it crafts by the table's own recipes
        }
        if (TecParts.enabled(TecParts.AUTO_BREWER)) {
            station.accept(Other.BREWING, TecItems.AUTO_BREWER.get()); // it brews by the stand's own recipes
        }
        if (TecParts.enabled(TecParts.STEELWORKS)) {
            station.accept(ProcessPages.COKE_OVEN, TecItems.COKE_OVEN.get());
            station.accept(ProcessPages.BLAST_FURNACE, TecItems.BLAST_FURNACE.get());
            station.accept(ProcessPages.SINTER_MACHINE, TecItems.SINTER_MACHINE.get());
            if (TecParts.enabled(TecItems.LIME_KILN.get())) {
                station.accept(ProcessPages.LIME_KILN, TecItems.LIME_KILN.get());
            }
            station.accept(ProcessPages.CONVERTER, TecItems.CONVERTER.get());
            station.accept(ProcessPages.ARC_FURNACE, TecItems.ARC_FURNACE.get());
            station.accept(ProcessPages.DESULFURIZER, TecItems.DESULFURIZER.get());
            station.accept(ProcessPages.DESULFURIZER, ModItems.GENERATOR.get());
        }
        if (TecParts.enabled(TecParts.COAL_TAR)) {
            station.accept(ProcessPages.TAR_STILL, TecItems.TAR_STILL.get());
        }
        if (TecParts.enabled(TecItems.DYE_WORKS.get())) {
            station.accept(ProcessPages.DYE_WORKS, TecItems.DYE_WORKS.get());
        }
        if (Features.enabled(TecParts.NOOKWORKS_STIRRING_TANK)) {
            station.accept(ProcessPages.STIRRING, ModItems.STIRRING_TANK.get());
        }
        if (Features.enabled(TecParts.NOOKWORKS_RECYCLING)) {
            station.accept(ProcessPages.PRESSING, ModRecycling.COMPRESSOR_ITEM.get());
        }
    }

    /** The Storage Terminal, a crafting station: its crafting tab crafts by the table's own recipes. */
    public static void storageStations(BiConsumer<Opens, ItemLike> station) {
        if (TecParts.enabled(TecParts.STORAGE)) {
            station.accept(Other.CRAFTING, TecItems.STORAGE_TERMINAL.get());
        }
    }

    /** A switched-off part's items, hidden from a viewer's list. */
    public static List<ItemStack> hidden() {
        return TecItems.ITEMS.getEntries().stream().map(entry -> new ItemStack(entry.get())).filter(stack -> !TecParts.enabled(stack.getItem()))
                .toList();
    }

    /**
     * The add-on's liquids whose part is off (by their bucket's part), a bucket of each as a viewer lists them: the
     * steelworks off, Coal Tar, Creosote Oil and Benzene stayed in the list and its search (the self-check of 2026-11-28).
     */
    public static List<FluidStack> hiddenLiquids() {
        return TecFluids.FLUIDS.getEntries().stream().map(entry -> (Fluid) entry.get())
                .filter(fluid -> fluid.isSource(fluid.defaultFluidState()) && !TecParts.enabled(fluid.getBucket()))
                .map(fluid -> new FluidStack(fluid, FluidType.BUCKET_VOLUME)).toList();
    }

    /**
     * Things listed beside the items' own entries: the Reinforced Mob Bottle - Nookworks' bottle, marked, told apart by
     * its look; before, only the plain bottle was listed and a search for it found nothing (r21 review, D14-1).
     */
    public static List<ItemStack> extraEntries() {
        return TecParts.enabled(TecItems.FINE_GLASS.get()) ? List.of(dev.nooktech.glass.ReinforcedMobBottle.make()) : List.of();
    }

    private TecPages() {}
}

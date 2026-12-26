package dev.nooktech.compat.recipes;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.machine.Renewables;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.ArcFurnaceBlockEntity;
import dev.nooktech.steel.BlastFurnaceBlockEntity;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nooktech.steel.ConverterBlockEntity;
import dev.nooktech.steel.DesulfurizerBlockEntity;
import dev.nooktech.steel.SinterMachineBlockEntity;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nookworks.feature.Features;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;

/**
 * The steelworks', the tar's and the add-on's own work in Nookworks' Stirring Tank and Compressor, a page each, as every
 * recipe viewer shows them (JEI's ProcessCategory, REI's ReiProcess; no viewer's classes here): what goes in at the left,
 * the arrow at the machine's pace (standing still for work that keeps no pace of its own: the Desulfurizer scrubs a coal
 * as its Generator lights it), what comes out at the right; a liquid in its own slot, drawn full with how much under it; a
 * part that only serves several jobs (a lump of flux, a cream, an electrode) or a result that comes now and then said
 * under that.
 */
public final class ProcessPages {
    /**
     * One way through a machine: its inputs (each slot's choices), liquids in and out, results, its time ({@link #UNTIMED}
     * for none, 0 for its page's) and a line under it.
     */
    public record Recipe(List<List<ItemStack>> inputs, List<Liquid> liquidsIn, List<ItemStack> outputs, List<Liquid> liquidsOut, int ticks,
            Component note) {}

    public record Liquid(Fluid fluid, int amount) {}

    /** The time of work that keeps no pace of its own: its arrow stands still. */
    public static final int UNTIMED = -1;

    /** Every page's width; one whose work takes or gives a liquid is a line taller, for the amounts under its slots. */
    public static final int WIDTH = 150;

    /** One page: its name, its machine's name and item, its pace, whether it shows liquids, and its recipes as they stand now. */
    public record Page(Identifier id, Component title, Supplier<? extends ItemLike> icon, int ticks, boolean liquids,
            Supplier<List<Recipe>> recipes) implements TecPages.Opens {
        public int height() {
            return this.liquids ? 58 : 46;
        }
    }

    private static Page page(String name, String title, Supplier<? extends ItemLike> icon, int ticks, boolean liquids,
            Supplier<List<Recipe>> recipes) {
        return new Page(NookTech.id(name), Component.translatable(title), icon, ticks, liquids, recipes);
    }

    public static final Page COKE_OVEN = page("coke_oven", "block.nooktech.coke_oven", TecItems.COKE_OVEN, CokeOvenBlockEntity.TICKS, true,
            ProcessPages::cokeOven);
    public static final Page BLAST_FURNACE = page("blast_furnace", "block.nooktech.blast_furnace", TecItems.BLAST_FURNACE,
            BlastFurnaceBlockEntity.TICKS_RAW, false, ProcessPages::blastFurnace);
    public static final Page SINTER_MACHINE = page("sinter_machine", "block.nooktech.sinter_machine", TecItems.SINTER_MACHINE,
            SinterMachineBlockEntity.TICKS, false, ProcessPages::sinter);
    public static final Page LIME_KILN = page("lime_kiln", "block.nooktech.lime_kiln", TecItems.LIME_KILN,
            dev.nooktech.steel.LimeKilnBlockEntity.TICKS, false, ProcessPages::limeKiln);
    public static final Page CONVERTER = page("converter", "block.nooktech.converter", TecItems.CONVERTER, ConverterBlockEntity.TICKS, false,
            ProcessPages::converter);
    public static final Page ARC_FURNACE = page("arc_furnace", "block.nooktech.arc_furnace", TecItems.ARC_FURNACE, ArcFurnaceBlockEntity.TICKS,
            true, ProcessPages::arcFurnace);
    public static final Page DESULFURIZER = page("desulfurizer", "block.nooktech.desulfurizer", TecItems.DESULFURIZER, UNTIMED, false,
            ProcessPages::desulfurizer);
    public static final Page TAR_STILL = page("tar_still", "block.nooktech.tar_still", TecItems.TAR_STILL, TarStillBlockEntity.TICKS, true,
            ProcessPages::tarStill);
    public static final Page STIRRING = page("stirring", "block.nookworks.stirring_tank", ModItems.STIRRING_TANK, 80, true, ProcessPages::stirring);
    public static final Page PRESSING = page("pressing", "block.nookworks.compressor", ModRecycling.COMPRESSOR_ITEM, 40, false,
            ProcessPages::pressing);
    public static final Page PUMPKIN_CARVING = page("pumpkin_carving", "block.nooktech.pumpkin_carver", TecItems.PUMPKIN_CARVER,
            dev.nooktech.carving.PumpkinCarverBlockEntity.TICKS_PER_PUMPKIN, false, ProcessPages::pumpkinCarving);
    public static final Page WOODCUTTING = page("woodcutting", "block.nooktech.woodcutter", TecItems.WOODCUTTER,
            dev.nooktech.woodcutting.WoodcutterBlockEntity.TICKS_PER_PIECE, false, ProcessPages::woodcutting);
    public static final Page CENTRIFUGE = page("centrifuge", "block.nooktech.centrifuge", TecItems.CENTRIFUGE, dev.nooktech.centrifuge.Spin.TICKS,
            true, ProcessPages::centrifuge);
    public static final Page DYE_WORKS = page("dye_works", "block.nooktech.dye_works", TecItems.DYE_WORKS, dev.nooktech.dye.DyeWorksBlockEntity.TICKS,
            true, ProcessPages::dyeWorks);

    /** The pages, in the order a viewer lists them. */
    public static final List<Page> ALL = List.of(COKE_OVEN, BLAST_FURNACE, SINTER_MACHINE, LIME_KILN, CONVERTER, ARC_FURNACE, DESULFURIZER,
            TAR_STILL, STIRRING, PRESSING, PUMPKIN_CARVING, WOODCUTTING, CENTRIFUGE, DYE_WORKS);

    private static List<ItemStack> one(ItemLike item, int count) {
        return List.of(new ItemStack(item, count));
    }

    /** Every item of {@code tag}, {@code count} of each: a slot that takes any mod's. */
    private static List<ItemStack> tagged(net.minecraft.tags.TagKey<Item> tag, int count) {
        List<ItemStack> stacks = new ArrayList<>();
        net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(holder -> stacks.add(new ItemStack(holder.value(), count)));
        return stacks;
    }

    private static Component chance(String key, Object... args) {
        return Component.translatable("jei.nooktech.note." + key, args);
    }

    /**
     * The Coke Oven's pages: a coal, a block of coal. Its coal tar only where it keeps it (CokeOvenBlockEntity#keepsTar):
     * with its gas flared, the page promised tar it never made (the self-check of 2026-11-28). Public for tests.
     */
    public static List<Recipe> cokeOven() {
        if (!TecParts.enabled(TecParts.STEELWORKS)) {
            return List.of();
        }
        boolean tar = CokeOvenBlockEntity.keepsTar();
        List<Recipe> recipes = new ArrayList<>();
        for (ItemLike coal : List.<ItemLike>of(Items.COAL, Items.COAL_BLOCK)) { // a block bakes as the nine coal it is
            int count = CokeOvenBlockEntity.coalIn(new ItemStack(coal));
            recipes.add(new Recipe(List.of(one(coal, 1)), List.of(),
                    List.of(new ItemStack(TecItems.COKE.get(), count), new ItemStack(ModItems.SULFUR_DUST.get())),
                    tar ? List.of(new Liquid(TecFluids.COAL_TAR.get(), CokeOvenBlockEntity.TAR_PER_COAL * count)) : List.of(),
                    CokeOvenBlockEntity.TICKS * count, chance("sulfur_every", CokeOvenBlockEntity.COAL_PER_SULFUR)));
        }
        return recipes;
    }

    /**
     * Ore, a block of raw iron - the nine raw iron it is, in one go: nine charges' time, nine Coke, the lumps a fresh
     * furnace takes to flux nine, nine Pig Iron and the slag of nine - sinter, and iron pellets (sinter's pace, ore's flux).
     * Public for tests.
     */
    public static List<Recipe> blastFurnace() {
        if (!TecParts.enabled(TecParts.STEELWORKS)) {
            return List.of();
        }
        List<ItemStack> ore = new ArrayList<>(tagged(net.neoforged.neoforge.common.Tags.Items.RAW_MATERIALS_IRON, 1));
        ore.addAll(tagged(net.neoforged.neoforge.common.Tags.BlockItems.ORES_IRON.item(), 1));
        List<ItemStack> coke = tagged(BlastFurnaceBlockEntity.COKES, 1);
        List<ItemStack> out = List.of(new ItemStack(TecItems.PIG_IRON.get()), new ItemStack(TecItems.SLAG.get()));
        int nine = BlastFurnaceBlockEntity.chargesIn(new ItemStack(Items.RAW_IRON_BLOCK));
        int lumps = (nine + BlastFurnaceBlockEntity.CHARGES_PER_LUMP - 1) / BlastFurnaceBlockEntity.CHARGES_PER_LUMP;
        Component flux = chance("flux", BlastFurnaceBlockEntity.CHARGES_PER_LUMP, BlastFurnaceBlockEntity.PIG_PER_SLAG);
        return List.of(
                new Recipe(List.of(ore, coke, one(TecItems.LIMESTONE_LUMP.get(), 1)), List.of(), out, List.of(), BlastFurnaceBlockEntity.TICKS_RAW, flux),
                new Recipe(List.of(tagged(net.neoforged.neoforge.common.Tags.BlockItems.STORAGE_BLOCKS_RAW_IRON.item(), 1), tagged(BlastFurnaceBlockEntity.COKES, nine),
                        one(TecItems.LIMESTONE_LUMP.get(), lumps)), List.of(),
                        List.of(new ItemStack(TecItems.PIG_IRON.get(), nine), new ItemStack(TecItems.SLAG.get(), nine / BlastFurnaceBlockEntity.PIG_PER_SLAG)),
                        List.of(), BlastFurnaceBlockEntity.TICKS_RAW * nine, flux),
                new Recipe(List.of(one(TecItems.SINTER.get(), 1), coke), List.of(), out, List.of(),
                        BlastFurnaceBlockEntity.TICKS_SINTER, chance("slag_every", BlastFurnaceBlockEntity.PIG_PER_SLAG)),
                // pellets smelt as fast as sinter, but take their flux as ore does
                new Recipe(List.of(one(TecItems.IRON_PELLETS.get(), 1), coke, one(TecItems.LIMESTONE_LUMP.get(), 1)), List.of(), out, List.of(),
                        BlastFurnaceBlockEntity.TICKS_SINTER, flux));
    }

    /** A Limestone Lump burnt into quicklime, its gas given off to the Stirring Tanks on the kiln's ducts. Public for tests. */
    public static List<Recipe> limeKiln() {
        if (!TecParts.enabled(TecItems.LIME_KILN.get())) {
            return List.of();
        }
        return List.of(new Recipe(List.of(one(TecItems.LIMESTONE_LUMP.get(), 1)), List.of(),
                List.of(new ItemStack(TecItems.QUICKLIME.get(), dev.nooktech.steel.LimeKilnBlockEntity.QUICKLIME)), List.of(),
                dev.nooktech.steel.LimeKilnBlockEntity.TICKS, chance("kiln_gives_gas", dev.nooktech.steel.LimeKilnBlockEntity.FE_PER_TICK)));
    }

    /** A batch as it is, and one fired with a Coke Breeze for a third Sinter. Public for tests. */
    public static List<Recipe> sinter() {
        if (!TecParts.enabled(TecParts.STEELWORKS)) {
            return List.of();
        }
        List<ItemStack> dust = tagged(SinterMachineBlockEntity.IRON_DUSTS, SinterMachineBlockEntity.DUST);
        List<ItemStack> powder = one(TecItems.LIMESTONE_POWDER.get(), 1);
        return List.of(
                new Recipe(List.of(dust, powder), List.of(), List.of(new ItemStack(TecItems.SINTER.get(), SinterMachineBlockEntity.DUST)), List.of(),
                        SinterMachineBlockEntity.TICKS, chance("power", SinterMachineBlockEntity.FE_PER_TICK)),
                new Recipe(List.of(dust, powder, one(TecItems.COKE_BREEZE.get(), 1)), List.of(),
                        List.of(new ItemStack(TecItems.SINTER.get(), SinterMachineBlockEntity.WITH_BREEZE)), List.of(), SinterMachineBlockEntity.TICKS,
                        chance("breeze", SinterMachineBlockEntity.FE_PER_TICK)));
    }

    public static List<Recipe> converter() {
        return !TecParts.enabled(TecParts.STEELWORKS) ? List.of() : List.of(new Recipe(List.of(tagged(ConverterBlockEntity.PIG_IRONS, 1)), List.of(),
                List.of(new ItemStack(TecItems.STEEL_INGOT.get()), new ItemStack(TecItems.SLAG.get())), List.of(), ConverterBlockEntity.TICKS,
                chance("power_slag", ConverterBlockEntity.FE_PER_TICK, ConverterBlockEntity.STEEL_PER_SLAG)));
    }

    /**
     * Scrap melted two to a steel, the electrode worn a point a steel; then what its table melts into lava
     * (dev.nooktech.steel.ArcMelting, a pack's entries too), an entry a recipe - its stones turning in one slot, the
     * electrode beside them, which the stone does not wear. Public for tests.
     */
    public static List<Recipe> arcFurnace() {
        if (!TecParts.enabled(TecParts.STEELWORKS)) {
            return List.of();
        }
        List<Recipe> recipes = new ArrayList<>();
        recipes.add(new Recipe(
                List.of(one(ModRecycling.SCRAP.get(), ArcFurnaceBlockEntity.SCRAP_PER_STEEL), one(TecItems.GRAPHITE_ELECTRODE.get(), 1)), List.of(),
                List.of(new ItemStack(TecItems.STEEL_INGOT.get()), new ItemStack(TecItems.SLAG.get())), List.of(), ArcFurnaceBlockEntity.TICKS,
                chance("electrode", ArcFurnaceBlockEntity.FE_PER_TICK, ArcFurnaceBlockEntity.STEEL_PER_SLAG)));
        dev.nooktech.steel.ArcMelting.recipes().forEach((melting, stones) -> recipes.add(new Recipe(
                List.of(List.copyOf(stones), one(TecItems.GRAPHITE_ELECTRODE.get(), 1)), List.of(), List.of(),
                List.of(new Liquid(Fluids.LAVA, melting.lava())), melting.ticks(), chance("melting", ArcFurnaceBlockEntity.FE_PER_TICK))));
        return recipes;
    }

    public static List<Recipe> desulfurizer() {
        return !TecParts.enabled(TecParts.STEELWORKS) ? List.of() : List.of(new Recipe(List.of(List.of(new ItemStack(Items.COAL),
                new ItemStack(Items.COAL_BLOCK))), List.of(), List.of(new ItemStack(ModItems.SULFUR_DUST.get())), List.of(), UNTIMED,
                chance("scrubbed", DesulfurizerBlockEntity.COAL_PER_DUST)));
    }

    /**
     * The Woodcutter's: a page a thing it makes, every wood that thing is cut from in its one slot - as the server last
     * told this client (Woodcutting#told): the cuts are read off the server's crafting recipes, which a client has not.
     */
    public static List<Recipe> woodcutting() {
        if (!TecParts.enabled(TecItems.WOODCUTTER.get())) {
            return List.of();
        }
        List<Recipe> recipes = new ArrayList<>();
        for (dev.nooktech.woodcutting.Woodcutting.Made made : dev.nooktech.woodcutting.Woodcutting.told()) {
            recipes.add(new Recipe(List.of(made.inputs().stream().map(item -> new ItemStack(item, made.takes())).toList()), List.of(),
                    List.of(new ItemStack(made.result(), made.count())), List.of(), dev.nooktech.woodcutting.WoodcutterBlockEntity.TICKS_PER_PIECE,
                    chance("power", dev.nooktech.woodcutting.WoodcutterBlockEntity.FE_PER_TICK)));
        }
        return recipes;
    }

    public static List<Recipe> pumpkinCarving() {
        return !TecParts.enabled(TecParts.PUMPKIN_CARVER) ? List.of() : List.of(new Recipe(List.of(one(Items.PUMPKIN, 1)), List.of(),
                List.of(dev.nooktech.carving.PumpkinCarverBlockEntity.carved(), dev.nooktech.carving.PumpkinCarverBlockEntity.seeds()), List.of(),
                dev.nooktech.carving.PumpkinCarverBlockEntity.TICKS_PER_PUMPKIN, chance("power", dev.nooktech.carving.PumpkinCarverBlockEntity.FE_PER_TICK)));
    }

    /**
     * What the Centrifuge spins, a page each, at its own time (a velarium run ten seconds): its products, the Velarium
     * Dust or the Limestone Powder a run builds up shown as one with how many runs it takes said under it, the vegetable
     * oil as a liquid. Public for tests.
     */
    public static List<Recipe> centrifuge() {
        // with its part, and while it can be built (the steelworks' Hardened Steel, the machine upgrades' rotor: TecParts)
        if (!TecParts.enabled(TecItems.CENTRIFUGE.get())) {
            return List.of();
        }
        List<Recipe> recipes = new ArrayList<>();
        for (dev.nooktech.centrifuge.Spin spin : dev.nooktech.centrifuge.Spin.shown()) {
            List<ItemStack> out = new ArrayList<>(spin.products());
            Component note = chance("power", dev.nooktech.centrifuge.CentrifugeBlockEntity.FE_PER_TICK);
            if (spin.velarium() > 0) {
                out.add(new ItemStack(TecItems.VELARIUM_DUST.get()));
                note = chance("built_up", dev.nooktech.centrifuge.Spin.VELARIUM_WHOLE / spin.velarium());
            } else if (spin.limestone() > 0) {
                out.add(new ItemStack(TecItems.LIMESTONE_POWDER.get()));
                note = chance("built_up", dev.nooktech.centrifuge.Spin.LIMESTONE_WHOLE / spin.limestone());
            }
            List<Liquid> oil = spin.oil() > 0 ? List.of(new Liquid(dev.nookworks.oil.OilFluids.SOURCE.get(), spin.oil())) : List.of();
            int ticks = spin.velariumRun() ? dev.nooktech.centrifuge.Spin.VELARIUM_TICKS : dev.nooktech.centrifuge.Spin.TICKS;
            recipes.add(new Recipe(List.of(one(spin.input(), spin.takes())), List.of(), out, oil, ticks, note));
        }
        return recipes;
    }

    public static List<Recipe> tarStill() {
        return !TecParts.enabled(TecParts.COAL_TAR) ? List.of() : List.of(new Recipe(List.of(),
                List.of(new Liquid(TecFluids.COAL_TAR.get(), TarStillBlockEntity.TAR_PER_BATCH)), List.of(new ItemStack(TecItems.PITCH.get())),
                List.of(new Liquid(TecFluids.CREOSOTE_OIL.get(), TarStillBlockEntity.CREOSOTE_PER_BATCH),
                        new Liquid(TecFluids.BENZENE.get(), TarStillBlockEntity.BENZENE_PER_BATCH)), TarStillBlockEntity.TICKS,
                chance("tower")));
    }

    /**
     * The Dye Works' twelve colours, a page each: the gunpowder and the iron (an Iron Dust or a nugget) whose share a dye
     * takes, the benzene and Nookworks' methanol, 25 mB of each (a Bottle of Methanol in its bottle slot is a quarter
     * bucket of the same liquid, its info page says); cyan and light blue with the Block of Copper beside them, never
     * used up, said under them. Public for tests.
     */
    public static List<Recipe> dyeWorks() {
        if (!TecParts.enabled(TecItems.DYE_WORKS.get())) {
            return List.of();
        }
        List<ItemStack> gunpowder = tagged(net.neoforged.neoforge.common.Tags.Items.GUNPOWDERS, 1);
        List<ItemStack> iron = new ArrayList<>(tagged(SinterMachineBlockEntity.IRON_DUSTS, 1));
        iron.addAll(tagged(net.neoforged.neoforge.common.Tags.Items.NUGGETS_IRON, 1));
        List<Recipe> recipes = new ArrayList<>();
        for (dev.nooktech.dye.Dye dye : dev.nooktech.dye.Dye.ALL) {
            List<List<ItemStack>> in = new ArrayList<>(List.of(gunpowder, iron));
            if (dye.needsCopper) {
                in.add(tagged(net.neoforged.neoforge.common.Tags.BlockItems.STORAGE_BLOCKS_COPPER.item(), 1));
            }
            List<Liquid> liquids = List.of(new Liquid(TecFluids.BENZENE.get(), dev.nooktech.dye.DyeWorksBlockEntity.BENZENE_PER_DYE),
                    new Liquid(dev.nooktech.dye.MethanolStore.bottled(), dev.nooktech.dye.DyeWorksBlockEntity.METHANOL_PER_DYE));
            recipes.add(new Recipe(in, liquids, List.of(dye.stack()), List.of(), dev.nooktech.dye.DyeWorksBlockEntity.TICKS,
                    dye.needsCopper ? chance("dye_works_copper") : chance("dye_works", dev.nooktech.dye.DyeWorksBlockEntity.DYES_PER_GUNPOWDER,
                            dev.nooktech.dye.DyeWorksBlockEntity.DYES_PER_IRON_DUST)));
        }
        return recipes;
    }

    /** Nookworks' Stirring Tank's stirrings of ours, while Nookworks has it on (as {@link #pressing} of its Compressor). Public for tests. */
    public static List<Recipe> stirring() {
        if (!Features.enabled(TecParts.NOOKWORKS_STIRRING_TANK)) {
            return List.of();
        }
        List<Recipe> recipes = new ArrayList<>();
        for (Renewables.Stir stir : Renewables.Stir.values()) {
            List<List<ItemStack>> in = new ArrayList<>();
            if (stir.soul() && !dev.nooktech.machine.SoulStirring.offered()) {
                continue; // no creosote oil or no liquid experience to be had: the tank has no tanks for them
            }
            if (stir.gassed() && !TecParts.enabled(TecItems.QUICKLIME.get())) {
                continue; // no quicklime to be had (the steelworks, or the lump's Compressor, off)
            }
            in.add(one(stir.input(), stir.takes()));
            Item catalyst = stir.catalyst();
            if (catalyst != null) {
                in.add(one(catalyst, 1));
            }
            List<Liquid> water = new ArrayList<>();
            if (stir.water() > 0) {
                water.add(new Liquid(Fluids.WATER, stir.water()));
            }
            if (stir.soul()) {
                water.add(new Liquid(TecFluids.CREOSOTE_OIL.get(), stir.creosote()));
                water.add(new Liquid(dev.nookworks.experience.ExperienceFluids.SOURCE.get(), stir.experience()));
            }
            recipes.add(new Recipe(in, water, List.of(stir.result()), List.of(), 80,
                    catalyst != null ? chance("serves", stir.perCatalyst()) : stir.gassed() ? chance("kiln_gas") : Component.empty()));
        }
        return recipes;
    }

    /**
     * Nookworks' Compressor's pressings of ours, while Nookworks has its recycling (the Compressor with it) on. One that
     * asks for a speed gear is shown while such a gear can be had: with Nookworks' sorting, its redstone or its velarium
     * left out, sixteen Graphite stood pressed into a Diamond under a Velarium Speed Gear none could make.
     */
    public static List<Recipe> pressing() {
        if (!Features.enabled(TecParts.NOOKWORKS_RECYCLING)) {
            return List.of();
        }
        List<Recipe> recipes = new ArrayList<>();
        // a gated pressing says under it which gear it wants in the Compressor: the graphite's diamond a velarium one, the
        // Hardened Steel's Forged Rotor a netherite one or better
        Renewables.pressings().forEach((item, pressing) -> {
            if (pressing.gate().had()) {
                recipes.add(new Recipe(List.of(one(item, pressing.takes())), List.of(), List.of(pressing.result().copy()), List.of(), 40,
                        pressing.gate() == Renewables.Gate.NONE ? Component.empty() : chance(pressing.gate().note())));
            }
        });
        return recipes;
    }

    /** The bucket and the bottle of each of {@code liquids}, those it has. */
    public static List<ItemStack> heldBy(List<Liquid> liquids) {
        List<ItemStack> held = new ArrayList<>();
        for (Liquid liquid : liquids) {
            Item bucket = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(liquid.fluid().getBucket());
            if (bucket != Items.AIR) {
                held.add(new ItemStack(bucket));
            }
            ItemStack bottle = dev.nookworks.fluid.Bottles.filled(liquid.fluid());
            if (!bottle.isEmpty()) {
                held.add(bottle);
            }
        }
        return held;
    }

    // ---- a recipe laid out on its page: the places are the page's own, each viewer draws its own frames at them

    /** Where the slots and the arrow stand, and where the amounts of a page's liquids and its note are written under them. */
    private static final int SLOT_Y = 5;
    public static final int AMOUNT_Y = 28;
    private static final int NOTE_Y = 26;
    private static final int NOTE_Y_UNDER_AMOUNTS = 38;
    /** The room a note has: the page's width less a pixel each side, two lines. */
    public static final int NOTE_WIDTH = WIDTH - 2;

    public enum Role {
        INPUT, OUTPUT
    }

    /**
     * A slot of a recipe laid out: the items it takes any of, or its liquid; {@code large} the frame of a result that stands
     * alone. A viewer's frame for a result is 26 pixels wide: two side by side, 18 apart, stood on each other and the left
     * one's count could not be read (the Blast Furnace's Pig Iron behind its Slag's frame; the play-through of 2026-12-14).
     * Results in a row have the plain frame the inputs have, one alone the large one - as Nookworks' pages.
     */
    public record Slot(Role role, int x, int y, List<ItemStack> items, @Nullable Liquid liquid, boolean large) {}

    /** The amounts of the liquids in a run of slots, written under them in their order ("50 / 100 mB"), centred on {@code centre}. */
    public record Amounts(Component text, int centre) {
        /** Where it starts when it is {@code width} wide: centred under its slots, kept on the page. */
        public int x(int width) {
            return Math.max(0, Math.min(WIDTH - width, this.centre - width / 2));
        }
    }

    /**
     * A recipe on its page: its slots, where its arrow stands and how long it takes to fill ({@link #UNTIMED}: it stands
     * still), the amounts under its liquids, its note (null for none) and how far down it is written, and the buckets and
     * bottles of its liquids, which a viewer is given unseen ({@link #heldBy}).
     */
    public record Layout(List<Slot> slots, int arrowX, int arrowY, int ticks, List<Amounts> amounts, @Nullable Component note, int noteY,
            List<ItemStack> heldIn, List<ItemStack> heldOut) {}

    public static Layout lay(Page page, Recipe recipe) {
        List<Slot> slots = new ArrayList<>();
        int x = 1;
        for (List<ItemStack> choices : recipe.inputs()) {
            slots.add(new Slot(Role.INPUT, x, SLOT_Y, choices, null, false));
            x += 18;
        }
        for (Liquid liquid : recipe.liquidsIn()) {
            slots.add(new Slot(Role.INPUT, x, SLOT_Y, List.of(), liquid, false));
            x += 18;
        }
        int left = x;
        int results = recipe.outputs().size() + recipe.liquidsOut().size();
        int right = WIDTH - 18 * results;
        int out = right;
        for (ItemStack stack : recipe.outputs()) {
            slots.add(new Slot(Role.OUTPUT, out, SLOT_Y, List.of(stack), null, results == 1));
            out += 18;
        }
        for (Liquid liquid : recipe.liquidsOut()) {
            slots.add(new Slot(Role.OUTPUT, out, SLOT_Y, List.of(), liquid, results == 1));
            out += 18;
        }
        List<Amounts> amounts = new ArrayList<>();
        amounts(amounts, recipe.liquidsIn(), 1 + 18 * recipe.inputs().size());
        amounts(amounts, recipe.liquidsOut(), right + 18 * recipe.outputs().size());
        boolean liquids = !recipe.liquidsIn().isEmpty() || !recipe.liquidsOut().isEmpty();
        return new Layout(List.copyOf(slots), left + (right - left - 24) / 2, SLOT_Y, recipe.ticks() != 0 ? recipe.ticks() : page.ticks(),
                List.copyOf(amounts), recipe.note().getString().isEmpty() ? null : recipe.note(), liquids ? NOTE_Y_UNDER_AMOUNTS : NOTE_Y,
                heldBy(recipe.liquidsIn()), heldBy(recipe.liquidsOut()));
    }

    /** The amounts of the liquids in the slots from {@code left} on; each one's thousands marked as the reader's language marks them. */
    private static void amounts(List<Amounts> to, List<Liquid> liquids, int left) {
        if (liquids.isEmpty()) {
            return;
        }
        net.minecraft.network.chat.MutableComponent numbers = Component.empty();
        for (Liquid liquid : liquids) {
            if (!numbers.getSiblings().isEmpty()) {
                numbers.append(" / ");
            }
            numbers.append(dev.nooktech.machine.TecText.number(liquid.amount()));
        }
        to.add(new Amounts(Component.translatable("jei.nookworks.millibuckets", numbers), left + 18 * liquids.size() / 2));
    }

    private ProcessPages() {}
}

package dev.nooktech.compat.jei;

import java.util.ArrayList;
import java.util.List;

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
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The steelworks', the tar's and the add-on's own work in Nookworks' Stirring Tank and Compressor, a page each, laid out
 * as the add-on's other pages: what goes in at the left, the arrow at the machine's pace (standing still for work that
 * keeps no pace of its own: the Desulfurizer scrubs a coal as its Generator lights it), what comes out at the right; a
 * liquid in its own slot, drawn full with how much under it; a part that only serves several jobs (a lump of flux, a
 * cream, an electrode) or a result that comes now and then said under that.
 */
public class ProcessCategory extends AbstractRecipeCategory<ProcessCategory.Recipe> {
    /**
     * One way through a machine: its inputs (each slot's choices), liquids in and out, results, its time ({@link #UNTIMED}
     * for none, 0 for its category's) and a line under it.
     */
    public record Recipe(List<List<ItemStack>> inputs, List<Liquid> liquidsIn, List<ItemStack> outputs, List<Liquid> liquidsOut, int ticks,
            Component note) {}

    public record Liquid(Fluid fluid, int amount) {}

    /** The time of work that keeps no pace of its own: its arrow stands still. */
    static final int UNTIMED = -1;

    private final int ticks;

    public ProcessCategory(IRecipeType<Recipe> type, Component title, ItemLike icon, int ticks, IGuiHelper gui) {
        this(type, title, icon, ticks, false, gui);
    }

    /** A category whose work takes or gives a liquid: a line taller, for the amounts under its slots. */
    public ProcessCategory(IRecipeType<Recipe> type, Component title, ItemLike icon, int ticks, boolean liquids, IGuiHelper gui) {
        super(type, title, gui.createDrawableItemLike(icon), 150, liquids ? 58 : 46);
        this.ticks = ticks;
    }

    /**
     * Where the amounts of a page's liquids are written: under their slots, clear of a result's larger frame (to 26).
     * A note goes below them.
     */
    private static final int AMOUNT_Y = 28;
    private static final int NOTE_Y = 26;
    private static final int NOTE_Y_UNDER_AMOUNTS = 38;

    public static final IRecipeType<Recipe> COKE_OVEN = type("coke_oven");
    public static final IRecipeType<Recipe> BLAST_FURNACE = type("blast_furnace");
    public static final IRecipeType<Recipe> SINTER_MACHINE = type("sinter_machine");
    public static final IRecipeType<Recipe> LIME_KILN = type("lime_kiln");
    public static final IRecipeType<Recipe> CONVERTER = type("converter");
    public static final IRecipeType<Recipe> ARC_FURNACE = type("arc_furnace");
    public static final IRecipeType<Recipe> DESULFURIZER = type("desulfurizer");
    public static final IRecipeType<Recipe> TAR_STILL = type("tar_still");
    public static final IRecipeType<Recipe> STIRRING = type("stirring");
    public static final IRecipeType<Recipe> PRESSING = type("pressing");
    public static final IRecipeType<Recipe> PUMPKIN_CARVING = type("pumpkin_carving");
    public static final IRecipeType<Recipe> WOODCUTTING = type("woodcutting");
    public static final IRecipeType<Recipe> CENTRIFUGE = type("centrifuge");
    public static final IRecipeType<Recipe> DYE_WORKS = type("dye_works");

    private static IRecipeType<Recipe> type(String name) {
        return IRecipeType.create(NookTech.id(name), Recipe.class);
    }

    /** The categories, with their machines' names and paces. */
    static List<ProcessCategory> categories(IGuiHelper gui) {
        return List.of(
                new ProcessCategory(COKE_OVEN, Component.translatable("block.nooktech.coke_oven"), TecItems.COKE_OVEN.get(), CokeOvenBlockEntity.TICKS, true, gui),
                new ProcessCategory(BLAST_FURNACE, Component.translatable("block.nooktech.blast_furnace"), TecItems.BLAST_FURNACE.get(),
                        BlastFurnaceBlockEntity.TICKS_RAW, gui),
                new ProcessCategory(SINTER_MACHINE, Component.translatable("block.nooktech.sinter_machine"), TecItems.SINTER_MACHINE.get(),
                        SinterMachineBlockEntity.TICKS, gui),
                new ProcessCategory(LIME_KILN, Component.translatable("block.nooktech.lime_kiln"), TecItems.LIME_KILN.get(),
                        dev.nooktech.steel.LimeKilnBlockEntity.TICKS, gui),
                new ProcessCategory(CONVERTER, Component.translatable("block.nooktech.converter"), TecItems.CONVERTER.get(), ConverterBlockEntity.TICKS, gui),
                new ProcessCategory(ARC_FURNACE, Component.translatable("block.nooktech.arc_furnace"), TecItems.ARC_FURNACE.get(),
                        ArcFurnaceBlockEntity.TICKS, gui),
                new ProcessCategory(DESULFURIZER, Component.translatable("block.nooktech.desulfurizer"), TecItems.DESULFURIZER.get(), UNTIMED, gui),
                new ProcessCategory(TAR_STILL, Component.translatable("block.nooktech.tar_still"), TecItems.TAR_STILL.get(), TarStillBlockEntity.TICKS, true, gui),
                new ProcessCategory(STIRRING, Component.translatable("block.nookworks.stirring_tank"), ModItems.STIRRING_TANK.get(), 80, true, gui),
                new ProcessCategory(PRESSING, Component.translatable("block.nookworks.compressor"), ModRecycling.COMPRESSOR_ITEM.get(), 40, gui),
                new ProcessCategory(PUMPKIN_CARVING, Component.translatable("block.nooktech.pumpkin_carver"), TecItems.PUMPKIN_CARVER.get(),
                        dev.nooktech.carving.PumpkinCarverBlockEntity.TICKS_PER_PUMPKIN, gui),
                new ProcessCategory(WOODCUTTING, Component.translatable("block.nooktech.woodcutter"), TecItems.WOODCUTTER.get(),
                        dev.nooktech.woodcutting.WoodcutterBlockEntity.TICKS_PER_PIECE, gui),
                new ProcessCategory(CENTRIFUGE, Component.translatable("block.nooktech.centrifuge"), TecItems.CENTRIFUGE.get(),
                        dev.nooktech.centrifuge.Spin.TICKS, true, gui),
                new ProcessCategory(DYE_WORKS, Component.translatable("block.nooktech.dye_works"), TecItems.DYE_WORKS.get(),
                        dev.nooktech.dye.DyeWorksBlockEntity.TICKS, true, gui));
    }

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

    static List<Recipe> converter() {
        return !TecParts.enabled(TecParts.STEELWORKS) ? List.of() : List.of(new Recipe(List.of(tagged(ConverterBlockEntity.PIG_IRONS, 1)), List.of(),
                List.of(new ItemStack(TecItems.STEEL_INGOT.get()), new ItemStack(TecItems.SLAG.get())), List.of(), ConverterBlockEntity.TICKS,
                chance("power_slag", ConverterBlockEntity.FE_PER_TICK, ConverterBlockEntity.STEEL_PER_SLAG)));
    }

    /** Scrap melted two to a steel, the electrode worn a point a steel. Public for tests. */
    public static List<Recipe> arcFurnace() {
        return !TecParts.enabled(TecParts.STEELWORKS) ? List.of() : List.of(new Recipe(
                List.of(one(ModRecycling.SCRAP.get(), ArcFurnaceBlockEntity.SCRAP_PER_STEEL), one(TecItems.GRAPHITE_ELECTRODE.get(), 1)), List.of(),
                List.of(new ItemStack(TecItems.STEEL_INGOT.get()), new ItemStack(TecItems.SLAG.get())), List.of(), ArcFurnaceBlockEntity.TICKS,
                chance("electrode", ArcFurnaceBlockEntity.FE_PER_TICK, ArcFurnaceBlockEntity.STEEL_PER_SLAG)));
    }

    static List<Recipe> desulfurizer() {
        return !TecParts.enabled(TecParts.STEELWORKS) ? List.of() : List.of(new Recipe(List.of(List.of(new ItemStack(Items.COAL),
                new ItemStack(Items.COAL_BLOCK))), List.of(), List.of(new ItemStack(ModItems.SULFUR_DUST.get())), List.of(), UNTIMED,
                chance("scrubbed", DesulfurizerBlockEntity.COAL_PER_DUST)));
    }

    /**
     * The Woodcutter's: a page a thing it makes, every wood that thing is cut from in its one slot - as the server last
     * told this client (Woodcutting#told): the cuts are read off the server's crafting recipes, which a client has not.
     */
    static List<Recipe> woodcutting() {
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

    static List<Recipe> pumpkinCarving() {
        return !TecParts.enabled(TecParts.PUMPKIN_CARVER) ? List.of() : List.of(new Recipe(List.of(one(Items.PUMPKIN, 1)), List.of(),
                List.of(dev.nooktech.carving.PumpkinCarverBlockEntity.carved(), dev.nooktech.carving.PumpkinCarverBlockEntity.seeds()), List.of(),
                dev.nooktech.carving.PumpkinCarverBlockEntity.TICKS_PER_PUMPKIN, chance("power", dev.nooktech.carving.PumpkinCarverBlockEntity.FE_PER_TICK)));
    }

    /**
     * What the Centrifuge spins, a page each, at its own time (a velarium run thirty seconds): its products, the Velarium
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

    static List<Recipe> tarStill() {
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

    /** Nookworks' Compressor's pressings of ours, while Nookworks has its recycling (the Compressor with it) on. */
    public static List<Recipe> pressing() {
        if (!Features.enabled(TecParts.NOOKWORKS_RECYCLING)) {
            return List.of();
        }
        List<Recipe> recipes = new ArrayList<>();
        // a gated pressing says under it which gear it wants in the Compressor: the graphite's diamond a velarium one, the
        // Hardened Steel's Forged Rotor a netherite one or better
        Renewables.pressings().forEach((item, pressing) -> recipes.add(new Recipe(List.of(one(item, pressing.takes())), List.of(),
                List.of(pressing.result().copy()), List.of(), 40,
                pressing.gate() == Renewables.Gate.NONE ? Component.empty() : chance(pressing.gate().note()))));
        return recipes;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        int x = 1;
        for (List<ItemStack> choices : recipe.inputs()) {
            builder.addInputSlot(x, 5).setStandardSlotBackground().addItemStacks(choices);
            x += 18;
        }
        for (Liquid liquid : recipe.liquidsIn()) {
            liquid(builder.addSlot(RecipeIngredientRole.INPUT, x, 5).setStandardSlotBackground(), liquid);
            x += 18;
        }
        int out = 150 - 18 * (recipe.outputs().size() + recipe.liquidsOut().size());
        for (ItemStack stack : recipe.outputs()) {
            builder.addOutputSlot(out, 5).setOutputSlotBackground().add(stack);
            out += 18;
        }
        for (Liquid liquid : recipe.liquidsOut()) {
            liquid(builder.addSlot(RecipeIngredientRole.OUTPUT, out, 5).setOutputSlotBackground(), liquid);
            out += 18;
        }
    }

    /**
     * A liquid's slot drawn full, as Nookworks' own pages draw theirs: drawn against a bucket, the 50 mB of creosote oil
     * and 100 mB of liquid experience a Stirring Tank's soul soil takes filled a pixel or two of their slots and could not
     * be seen (the user, 2026-11-26: 「クレオソートと液体経験値が全然見えないんだけど」). How much is written under it.
     */
    private static void liquid(IRecipeSlotBuilder slot, Liquid liquid) {
        slot.add(NeoForgeTypes.FLUID_STACK, new FluidStack(liquid.fluid(), liquid.amount())).setFluidRenderer(Math.max(1, liquid.amount()),
                false, 16, 16);
    }

    /**
     * The amounts of the liquids in the slots from {@code left} on, written under them in their order ("50 / 100 mB"),
     * centred under the slots and kept on the page.
     */
    private static void amounts(IRecipeExtrasBuilder builder, List<Liquid> liquids, int left) {
        if (liquids.isEmpty()) {
            return;
        }
        // each amount's thousands marked as the reader's language marks them (TecText#number)
        net.minecraft.network.chat.MutableComponent numbers = Component.empty();
        for (Liquid liquid : liquids) {
            if (!numbers.getSiblings().isEmpty()) {
                numbers.append(" / ");
            }
            numbers.append(dev.nooktech.machine.TecText.number(liquid.amount()));
        }
        Component text = Component.translatable("jei.nookworks.millibuckets", numbers);
        int width = net.minecraft.client.Minecraft.getInstance().font.width(text);
        int centre = left + 18 * liquids.size() / 2;
        int x = Math.max(0, Math.min(150 - width, centre - width / 2));
        builder.addText(List.of(text), width + 1, 10).setPosition(x, AMOUNT_Y).setColor(0xFF505050);
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Recipe recipe, IFocusGroup focuses) {
        int inputs = recipe.inputs().size() + recipe.liquidsIn().size();
        int outputs = recipe.outputs().size() + recipe.liquidsOut().size();
        int left = 1 + 18 * inputs;
        int right = 150 - 18 * outputs;
        int ticks = recipe.ticks() != 0 ? recipe.ticks() : this.ticks;
        (ticks > 0 ? builder.addAnimatedRecipeArrowWidget(ticks) : builder.addRecipeArrowWidget()).setPosition(left + (right - left - 24) / 2, 5);
        amounts(builder, recipe.liquidsIn(), 1 + 18 * recipe.inputs().size());
        amounts(builder, recipe.liquidsOut(), right + 18 * recipe.outputs().size());
        boolean liquids = !recipe.liquidsIn().isEmpty() || !recipe.liquidsOut().isEmpty();
        if (!recipe.note().getString().isEmpty()) {
            // through JeiText, as every page's text is: JEI breaks only at spaces, and a Japanese or Chinese note (a gear's,
            // a chance's) was cut mid-word with a hyphen (0.3.0's check)
            builder.addText(JeiText.lines(List.of(recipe.note()), 148), 148, 20).setPosition(1, liquids ? NOTE_Y_UNDER_AMOUNTS : NOTE_Y)
                    .setColor(0xFF505050);
        }
    }
}

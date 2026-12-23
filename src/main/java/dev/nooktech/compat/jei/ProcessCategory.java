package dev.nooktech.compat.jei;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.nooktech.compat.recipes.ProcessPages;
import dev.nooktech.compat.recipes.ProcessPages.Liquid;
import dev.nooktech.compat.recipes.ProcessPages.Recipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The steelworks', the tar's and the add-on's own work in Nookworks' Stirring Tank and Compressor as JEI shows them: a
 * page each, what it shows and where said in {@link ProcessPages}, which REI draws from too.
 */
public class ProcessCategory extends AbstractRecipeCategory<Recipe> {
    private static final Map<Identifier, IRecipeType<Recipe>> TYPES = new HashMap<>();

    public static final IRecipeType<Recipe> COKE_OVEN = type(ProcessPages.COKE_OVEN);
    public static final IRecipeType<Recipe> BLAST_FURNACE = type(ProcessPages.BLAST_FURNACE);
    public static final IRecipeType<Recipe> SINTER_MACHINE = type(ProcessPages.SINTER_MACHINE);
    public static final IRecipeType<Recipe> LIME_KILN = type(ProcessPages.LIME_KILN);
    public static final IRecipeType<Recipe> CONVERTER = type(ProcessPages.CONVERTER);
    public static final IRecipeType<Recipe> ARC_FURNACE = type(ProcessPages.ARC_FURNACE);
    public static final IRecipeType<Recipe> DESULFURIZER = type(ProcessPages.DESULFURIZER);
    public static final IRecipeType<Recipe> TAR_STILL = type(ProcessPages.TAR_STILL);
    public static final IRecipeType<Recipe> STIRRING = type(ProcessPages.STIRRING);
    public static final IRecipeType<Recipe> PRESSING = type(ProcessPages.PRESSING);
    public static final IRecipeType<Recipe> PUMPKIN_CARVING = type(ProcessPages.PUMPKIN_CARVING);
    public static final IRecipeType<Recipe> WOODCUTTING = type(ProcessPages.WOODCUTTING);
    public static final IRecipeType<Recipe> CENTRIFUGE = type(ProcessPages.CENTRIFUGE);
    public static final IRecipeType<Recipe> DYE_WORKS = type(ProcessPages.DYE_WORKS);

    /** JEI's name for {@code page}: one for each, made once. */
    public static IRecipeType<Recipe> type(ProcessPages.Page page) {
        return TYPES.computeIfAbsent(page.id(), id -> IRecipeType.create(id, Recipe.class));
    }

    private final ProcessPages.Page page;

    public ProcessCategory(ProcessPages.Page page, IGuiHelper gui) {
        super(type(page), page.title(), gui.createDrawableItemLike(page.icon().get()), ProcessPages.WIDTH, page.height());
        this.page = page;
    }

    /** The categories, with their machines' names and paces. */
    static List<ProcessCategory> categories(IGuiHelper gui) {
        return ProcessPages.ALL.stream().map(page -> new ProcessCategory(page, gui)).toList();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        ProcessPages.Layout layout = ProcessPages.lay(this.page, recipe);
        for (ProcessPages.Slot slot : layout.slots()) {
            IRecipeSlotBuilder at = builder.addSlot(slot.role() == ProcessPages.Role.INPUT ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT,
                    slot.x(), slot.y());
            if (slot.large()) {
                at.setOutputSlotBackground();
            } else {
                at.setStandardSlotBackground();
            }
            if (slot.liquid() != null) {
                liquid(at, slot.liquid());
            } else {
                at.addItemStacks(slot.items());
            }
        }
        held(builder, RecipeIngredientRole.INPUT, layout.heldIn());
        held(builder, RecipeIngredientRole.OUTPUT, layout.heldOut());
    }

    /**
     * The buckets and bottles of a page's liquids given to it unseen, as Nookworks' pages give theirs (its
     * MercuryCategories#held): a page shows the liquid, and a player has its bucket or bottle in hand - looked up from
     * a bucket of creosote oil, benzene or coal tar, no page that uses it was found (the user, 2026-12-22).
     */
    private static void held(IRecipeLayoutBuilder builder, RecipeIngredientRole role, List<ItemStack> held) {
        if (!held.isEmpty()) {
            builder.addInvisibleIngredients(role).addItemStacks(held);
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

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Recipe recipe, IFocusGroup focuses) {
        ProcessPages.Layout layout = ProcessPages.lay(this.page, recipe);
        (layout.ticks() > 0 ? builder.addAnimatedRecipeArrowWidget(layout.ticks()) : builder.addRecipeArrowWidget())
                .setPosition(layout.arrowX(), layout.arrowY());
        for (ProcessPages.Amounts amounts : layout.amounts()) {
            int width = net.minecraft.client.Minecraft.getInstance().font.width(amounts.text());
            builder.addText(List.of(amounts.text()), width + 1, 10).setPosition(amounts.x(width), ProcessPages.AMOUNT_Y).setColor(0xFF505050);
        }
        if (layout.note() != null) {
            // through JeiText, as every page's text is: JEI breaks only at spaces, and a Japanese or Chinese note (a gear's,
            // a chance's) was cut mid-word with a hyphen (0.3.0's check)
            builder.addText(JeiText.lines(List.of(layout.note()), ProcessPages.NOTE_WIDTH), ProcessPages.NOTE_WIDTH, 20)
                    .setPosition(1, layout.noteY()).setColor(0xFF505050);
        }
    }
}

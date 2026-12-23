package dev.nooktech.compat.jei;

import dev.nooktech.compat.recipes.WirePages;
import dev.nooktech.compat.recipes.WirePages.Recipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;

/** The Wire Drawer's page as JEI shows it: the page is {@link WirePages}'. */
public class WireDrawingCategory extends AbstractRecipeCategory<Recipe> {
    public static final IRecipeType<Recipe> TYPE = IRecipeType.create(WirePages.ID, Recipe.class);

    public WireDrawingCategory(IGuiHelper gui) {
        super(TYPE, WirePages.title(), gui.createDrawableItemLike(WirePages.icon()), WirePages.WIDTH, WirePages.HEIGHT);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(WirePages.INPUT_X, WirePages.Y).setStandardSlotBackground().add(recipe.input());
        builder.addOutputSlot(WirePages.OUTPUT_X, WirePages.Y).setOutputSlotBackground().add(recipe.output());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addAnimatedRecipeArrowWidget(WirePages.TICKS).setPosition(WirePages.ARROW_X, WirePages.Y);
    }
}

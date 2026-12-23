package dev.nooktech.compat.jei;

import dev.nooktech.compat.recipes.UpgradePages;
import dev.nooktech.compat.recipes.UpgradePages.Recipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;

/** What makes machines work faster, as JEI shows it: the pages are {@link UpgradePages}'. */
public class UpgradeCategory extends AbstractRecipeCategory<Recipe> {
    public static final IRecipeType<Recipe> TYPE = IRecipeType.create(UpgradePages.ID, Recipe.class);

    public UpgradeCategory(IGuiHelper gui) {
        super(TYPE, UpgradePages.title(), gui.createDrawableItemLike(UpgradePages.icon()), UpgradePages.WIDTH, UpgradePages.HEIGHT);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        if (!recipe.part().isEmpty()) {
            builder.addInputSlot(1, 1).setStandardSlotBackground().add(recipe.part());
        }
        for (int i = 0; i < recipe.machines().size(); i++) {
            builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, recipe.machineX(i), recipe.machineY(i)).setStandardSlotBackground()
                    .add(recipe.machines().get(i));
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Recipe recipe, IFocusGroup focuses) {
        int top = recipe.textY();
        builder.addText(JeiText.lines(recipe.lines(), UpgradePages.WIDTH - 2), UpgradePages.WIDTH - 2, UpgradePages.HEIGHT - top).setPosition(1, top)
                .setColor(JeiText.TEXT);
    }
}

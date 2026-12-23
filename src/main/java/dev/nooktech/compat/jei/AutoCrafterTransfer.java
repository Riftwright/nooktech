package dev.nooktech.compat.jei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nooktech.compat.recipes.CraftingFills;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.registry.TecMenus;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.RecipeTransferResult;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * JEI's + on a crafting recipe, over the Auto Crafter's screen: the recipe set as its pattern, cell for cell as JEI lays
 * it out (CraftingFills#pattern, which REI's + reads too).
 */
final class AutoCrafterTransfer implements IRecipeTransferHandler<AutoCrafterMenu, RecipeHolder<CraftingRecipe>> {
    @Override
    public Class<? extends AutoCrafterMenu> getContainerClass() {
        return AutoCrafterMenu.class;
    }

    @Override
    public Optional<MenuType<AutoCrafterMenu>> getMenuType() {
        return Optional.of(TecMenus.AUTO_CRAFTER.get());
    }

    @Override
    public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(IRecipeTransferContext<RecipeHolder<CraftingRecipe>, AutoCrafterMenu> context,
            boolean doTransfer) {
        if (doTransfer) {
            send(context.getContainer(), context.getRecipeSlots(), context.getPlayer());
            context.completeRecipeTransfer(RecipeTransferResult.SUCCESS);
        }
        return null;
    }

    /** JEI's older way in, which it no longer calls: the same. */
    @Override
    @SuppressWarnings("removal")
    public @Nullable IRecipeTransferError transferRecipe(AutoCrafterMenu menu, RecipeHolder<CraftingRecipe> recipe, IRecipeSlotsView slots,
            Player player, boolean maxTransfer, boolean doTransfer) {
        if (doTransfer) {
            send(menu, slots, player);
        }
        return null;
    }

    private static void send(AutoCrafterMenu menu, IRecipeSlotsView slots, Player player) {
        CraftingFills.setPattern(menu, CraftingFills.pattern(menu, cells(slots.getSlotViews(RecipeIngredientRole.INPUT)), player));
    }

    /**
     * JEI's input slots as a crafting page's cells: its crafting page lays out nine, 3x3, read left to right, top to
     * bottom, as the pattern's cells and a terminal's grid are; each with the item JEI shows in it now.
     */
    static List<CraftingFills.Cell> cells(List<IRecipeSlotView> inputs) {
        List<CraftingFills.Cell> cells = new ArrayList<>();
        for (IRecipeSlotView view : inputs) {
            cells.add(new CraftingFills.Cell(view.getItemStacks().toList(), view.getDisplayedItemStack().orElse(null)));
        }
        return cells;
    }
}

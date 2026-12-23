package dev.nooktech.compat.jei;

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nooktech.client.storage.StorageScreen;
import dev.nooktech.compat.recipes.CraftingFills;
import dev.nooktech.registry.TecMenus;
import dev.nooktech.storage.StorageMenu;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.RecipeTransferResult;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * JEI's + on a crafting recipe, over a Storage Terminal's screen (CraftingFills#storage, which REI's + reads too): the crafting tab opened and its grid filled - with
 * Shift, as many sets as fit - only from what the item list shows and may take now (the chosen containers, the locked
 * left out) and what is in the grid already; never the player's inventory (the user, 2026-10-28). A recipe short of something is refused, its missing slots marked red, as JEI marks
 * them over a crafting table, and told so when all it lacks is there but only in locked containers; where a slot takes
 * any of several items, one of those there is chosen for it as the server will choose (GridFill: the most sets, the
 * list's earlier where as many).
 */
final class StorageTransfer implements IRecipeTransferHandler<StorageMenu, RecipeHolder<CraftingRecipe>> {
    private final IRecipeTransferHandlerHelper helper;

    StorageTransfer(IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    @Override
    public Class<? extends StorageMenu> getContainerClass() {
        return StorageMenu.class;
    }

    @Override
    public Optional<MenuType<StorageMenu>> getMenuType() {
        return Optional.of(TecMenus.STORAGE.get());
    }

    @Override
    public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(IRecipeTransferContext<RecipeHolder<CraftingRecipe>, StorageMenu> context,
            boolean doTransfer) {
        IRecipeTransferError error = this.transfer(context.getContainer(), context.getRecipeSlots(), context.isMaxTransfer(), doTransfer,
                context.getScreen());
        if (doTransfer && error == null) {
            context.completeRecipeTransfer(RecipeTransferResult.SUCCESS);
        }
        return error;
    }

    /** JEI's older way in, which it no longer calls: the same. */
    @Override
    @SuppressWarnings("removal")
    public @Nullable IRecipeTransferError transferRecipe(StorageMenu menu, RecipeHolder<CraftingRecipe> recipe, IRecipeSlotsView slots, Player player,
            boolean maxTransfer, boolean doTransfer) {
        return this.transfer(menu, slots, maxTransfer, doTransfer, null);
    }

    private @Nullable IRecipeTransferError transfer(StorageMenu menu, IRecipeSlotsView slots, boolean max, boolean doTransfer, @Nullable Screen screen) {
        List<IRecipeSlotView> inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
        CraftingFills.Fill fill = CraftingFills.storage(menu, AutoCrafterTransfer.cells(inputs), max);
        if (fill.refusal() != null) {
            return fill.missing().isEmpty() ? this.helper.createUserErrorWithTooltip(fill.refusal())
                    : this.helper.createUserErrorForMissingSlots(fill.refusal(),
                            fill.missing().stream().filter(cell -> cell < inputs.size()).map(inputs::get).toList());
        }
        if (doTransfer) {
            if (screen instanceof StorageScreen storage) {
                storage.showCraftingTab();
            }
            CraftingFills.fill(menu, fill, max);
        }
        return null;
    }
}

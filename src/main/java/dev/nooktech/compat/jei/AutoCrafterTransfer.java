package dev.nooktech.compat.jei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecNetwork;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * JEI's + on a crafting recipe, over the Auto Crafter's screen: the recipe set as its pattern, cell for cell as JEI lays
 * it out. Nothing is moved - a pattern is ghosts - so it is never refused for want of the items. Where a cell takes any
 * of several items (any planks), the one the player has is set, else one its stock holds, else the one JEI shows.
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
        List<ItemStack> cells = pattern(menu, slots.getSlotViews(RecipeIngredientRole.INPUT), player);
        menu.setPattern(cells); // shown at once; the server's word follows
        ClientPacketDistributor.sendToServer(new TecNetwork.Pattern(menu.containerId, cells));
    }

    /**
     * The nine cells from JEI's input slots: its crafting page lays out nine, 3x3, read left to right, top to bottom, as
     * the pattern's cells are; another mod's page with fewer is set from the first cell on.
     */
    static List<ItemStack> pattern(AutoCrafterMenu menu, List<IRecipeSlotView> inputs, Player player) {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            cells.add(i < inputs.size() ? choose(menu, inputs.get(i), player) : ItemStack.EMPTY);
        }
        return cells;
    }

    private static ItemStack choose(AutoCrafterMenu menu, IRecipeSlotView view, Player player) {
        List<ItemStack> options = view.getItemStacks().toList();
        if (options.isEmpty()) {
            return ItemStack.EMPTY;
        }
        for (ItemStack option : options) {
            if (player.getInventory().hasAnyMatching(held -> ItemStack.isSameItemSameComponents(held, option))) {
                return option.copyWithCount(1);
            }
        }
        for (ItemStack option : options) {
            for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
                if (ItemStack.isSameItemSameComponents(menu.slots.get(i).getItem(), option)) {
                    return option.copyWithCount(1);
                }
            }
        }
        return view.getDisplayedItemStack().orElse(options.get(0)).copyWithCount(1);
    }
}

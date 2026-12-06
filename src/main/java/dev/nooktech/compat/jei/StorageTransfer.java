package dev.nooktech.compat.jei;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nooktech.client.storage.StorageScreen;
import dev.nooktech.registry.TecMenus;
import dev.nooktech.storage.GridFill;
import dev.nooktech.storage.StorageMenu;
import dev.nooktech.storage.StoragePayloads;
import dev.nooktech.storage.StorageView;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * JEI's + on a crafting recipe, over a Storage Terminal's screen: the crafting tab opened and its grid filled - with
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
        IRecipeTransferError error = this.transfer(context.getContainer(), context.getRecipeSlots(), context.getPlayer(), context.isMaxTransfer(),
                doTransfer, context.getScreen());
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
        return this.transfer(menu, slots, player, maxTransfer, doTransfer, null);
    }

    private @Nullable IRecipeTransferError transfer(StorageMenu menu, IRecipeSlotsView slots, Player player, boolean max, boolean doTransfer,
            @Nullable Screen screen) {
        StorageView view = menu.view();
        if (view.state() != StoragePayloads.WORKING) {
            return this.helper.createUserErrorWithTooltip(Component.translatable("gui.nooktech.storage.jei.no_power"));
        }
        // what there is to take: the list's takeable, then the inventory's; and what is there only locked away
        Map<ItemResource, Long> pool = new HashMap<>();
        Set<ItemResource> lockedOnly = new HashSet<>();
        for (StorageView.Entry entry : view.entries()) {
            if (entry.takeable() > 0) {
                pool.merge(entry.resource(), entry.takeable(), Long::sum);
            } else if (entry.count() > 0) {
                lockedOnly.add(entry.resource());
            }
        }
        // what is in the grid now goes back into the containers before it is filled, so it counts as there
        for (int i = 0; i < StorageMenu.GRID; i++) {
            ItemStack stack = menu.slots.get(StorageMenu.GRID_START + i).getItem();
            if (!stack.isEmpty()) {
                pool.merge(ItemResource.of(stack), (long) stack.getCount(), Long::sum);
            }
        }
        List<IRecipeSlotView> inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
        List<List<ItemResource>> cells = new ArrayList<>();
        List<Set<ItemResource>> asked = new ArrayList<>();
        boolean[] lacking = new boolean[StorageMenu.GRID];
        for (int i = 0; i < StorageMenu.GRID; i++) {
            IRecipeSlotView input = i < inputs.size() ? inputs.get(i) : null;
            LinkedHashSet<ItemResource> options = new LinkedHashSet<>();
            if (input != null && !input.isEmpty()) {
                input.getItemStacks().forEach(stack -> options.add(ItemResource.of(stack)));
            }
            List<ItemResource> there = GridFill.offered(options, option -> pool.getOrDefault(option, 0L));
            lacking[i] = !options.isEmpty() && there.isEmpty();
            cells.add(there);
            asked.add(options);
        }
        // one choice for all the cells together, as the server will make it (GridFill): a slot whose items the others
        // must have is missing too, and one the first-fit pick would have left short is not (the r25 check of 2026-11-28)
        GridFill.Plan plan = GridFill.plan(cells, option -> pool.getOrDefault(option, 0L), max);
        if (plan.sets() == 0) {
            plan.missing().forEach(cell -> lacking[cell] = true);
        }
        List<IRecipeSlotView> missing = new ArrayList<>();
        boolean allLocked = true; // every missing ingredient is there, only in locked containers
        for (int i = 0; i < StorageMenu.GRID; i++) {
            if (lacking[i]) {
                missing.add(inputs.get(i));
                allLocked &= asked.get(i).stream().anyMatch(lockedOnly::contains);
            }
        }
        if (!missing.isEmpty()) {
            return this.helper.createUserErrorForMissingSlots(
                    Component.translatable(allLocked ? "gui.nooktech.storage.jei.locked" : "gui.nooktech.storage.jei.missing"), missing);
        }
        if (doTransfer) {
            if (screen instanceof StorageScreen storage) {
                storage.showCraftingTab();
            }
            ClientPacketDistributor.sendToServer(new StoragePayloads.Fill(menu.containerId, cells, max));
        }
        return null;
    }
}

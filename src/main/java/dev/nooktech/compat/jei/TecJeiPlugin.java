package dev.nooktech.compat.jei;

import java.util.Collection;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.client.AutoCrafterScreen;
import dev.nooktech.client.TecMachineScreen;
import dev.nooktech.compat.recipes.ProcessPages;
import dev.nooktech.compat.recipes.TecInfoPages;
import dev.nooktech.compat.recipes.TecPages;
import dev.nooktech.compat.recipes.UpgradePages;
import dev.nooktech.compat.recipes.WirePages;
import dev.nooktech.machine.TecLayout;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.compat.jei.CjkLines;
import dev.nookworks.compat.jei.SiftingCategory;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * JEI, when it is installed: the add-on's own pages (how each structure is built, the machine upgrades, the Wire Drawer's
 * drawings), the Electric Sifter on Nookworks' sifting pages, the Auto Brewer on the brewing pages, the Auto Crafter on the
 * crafting pages (its + sets its pattern), the steelworks and the still on pages of their own, each machine's arrow opening
 * its pages, an information page on each of the add-on's things, and a switched-off part's things hidden. JEI is
 * optional, compiled against and loaded only by JEI itself.
 */
@JeiPlugin
public class TecJeiPlugin implements IModPlugin {
    /** The width of an information page's text: JEI's page, less its scroll bar (as Nookworks' plugin has it). */
    private static final int INFO_WIDTH = 170 - 16 - 2;

    @Override
    public Identifier getPluginUid() {
        return NookTech.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new UpgradeCategory(gui), new WireDrawingCategory(gui));
        ProcessCategory.categories(gui).forEach(registration::addRecipeCategories);
    }

    /** The Reinforced Mob Bottle in JEI's list (TecPages#extraEntries). */
    @Override
    public void registerExtraIngredients(IExtraIngredientRegistration registration) {
        List<ItemStack> extra = TecPages.extraEntries();
        if (!extra.isEmpty()) {
            registration.addExtraItemStacks(extra);
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(UpgradeCategory.TYPE, UpgradePages.recipes());
        registration.addRecipes(WireDrawingCategory.TYPE, WirePages.recipes());
        ProcessPages.ALL.forEach(page -> registration.addRecipes(ProcessCategory.type(page), page.recipes().get()));
        TecInfoPages.each((item, key) -> registration.addIngredientInfo(item, fitted(TecInfoPages.text(key))));
        TecInfoPages.extra((stack, text) -> registration.addItemStackInfo(stack, fitted(text)));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        TecPages.stations((page, station) -> registration.addCraftingStation(type(page), station));
    }

    /** JEI's name for a page of ours, of Nookworks' or of the game's. */
    static IRecipeType<?> type(TecPages.Opens page) {
        return switch (page) {
            case ProcessPages.Page ours -> ProcessCategory.type(ours);
            case TecPages.Own.WIRE_DRAWING -> WireDrawingCategory.TYPE;
            case TecPages.Own.UPGRADES -> UpgradeCategory.TYPE;
            case TecPages.Other.SIFTING -> SiftingCategory.TYPE;
            case TecPages.Other.CRAFTING -> RecipeTypes.CRAFTING;
            case TecPages.Other.SMITHING -> RecipeTypes.SMITHING;
            case TecPages.Other.BREWING -> RecipeTypes.BREWING;
        };
    }

    /** JEI's + on a crafting recipe sets the Auto Crafter's pattern (AutoCrafterTransfer). */
    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new AutoCrafterTransfer(), RecipeTypes.CRAFTING);
    }

    /**
     * A machine's arrow opens the recipe pages it works by, as a furnace's arrow opens smelting (arrowPages): the click
     * area is the arrow where its screen draws it, from the same layout. Over the Auto Crafter's screen an item dragged
     * from JEI's list onto a cell of its pattern also sets it. JEI asks every screen that is a TecMachineScreen, the
     * Auto Crafter's and the Auto Brewer's among them, so one handler serves them all.
     */
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(AutoCrafterScreen.class, new TecGhosts<>());
        registration.addGuiContainerHandler((Class<TecMachineScreen<?>>) (Class) TecMachineScreen.class, new ArrowArea());
    }

    /** Where a click opens a machine's recipe pages: its arrow, while it has pages to open. */
    private static final class ArrowArea implements IGuiContainerHandler<TecMachineScreen<?>> {
        @Override
        public Collection<IGuiClickableArea> getGuiClickableAreas(TecMachineScreen<?> screen, double mouseX, double mouseY) {
            TecLayout layout = screen.getMenu().layout();
            IRecipeType<?> pages = arrowPages(layout);
            // not on a page of the screen's own: the arrow's place lay over the Powered Smithing Table's templates on its
            // Data Bank page, and a click there opened JEI in place of choosing one (r2, Gemini I-02)
            return pages == null || !screen.arrowShown() ? List.of()
                    : List.of(IGuiClickableArea.createBasic(layout.gaugeX(), layout.gaugeY(), MachineStyle.ARROW_W, MachineStyle.ARROW_H, pages));
        }
    }

    /** The recipe pages a click on the arrow of a machine with {@code layout} opens (TecPages#arrowPages), as JEI names them. */
    public static @Nullable IRecipeType<?> arrowPages(TecLayout layout) {
        TecPages.Opens pages = TecPages.arrowPages(layout);
        return pages == null ? null : type(pages);
    }

    /** A switched-off part's things, hidden from the list: its items, and its liquids (TecPages#hidden, #hiddenLiquids). */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        List<ItemStack> off = TecPages.hidden();
        if (!off.isEmpty()) {
            runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, off);
        }
        List<net.neoforged.neoforge.fluids.FluidStack> offLiquids = TecPages.hiddenLiquids();
        if (!offLiquids.isEmpty()) {
            runtime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK, offLiquids);
        }
    }

    /** {@code page} as JEI can show it: Japanese and Chinese broken into lines (Nookworks' CjkLines), anything else as it is. */
    private static Component fitted(Component page) {
        String text = page.getString();
        if (!CjkLines.needed(text)) {
            return page;
        }
        return Component.literal(CjkLines.wrap(text, INFO_WIDTH, Minecraft.getInstance().font::width));
    }
}

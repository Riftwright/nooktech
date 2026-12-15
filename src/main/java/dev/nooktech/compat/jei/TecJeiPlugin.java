package dev.nooktech.compat.jei;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.client.AutoCrafterScreen;
import dev.nooktech.client.TecMachineScreen;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.registry.TecItems;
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

    /**
     * A machine's arrow: the recipe pages a click on it opens, and the part (TecParts) the machine belongs to - or, with
     * {@code machine}, the machine itself, asked whether it can be had: its part, the parts under it and what of
     * Nookworks' it is made of (the Machine Chassis), which the part's name alone does not say (r2, Gemini I-08).
     */
    private record Arrow(IRecipeType<?> pages, String part, java.util.function.Supplier<? extends net.minecraft.world.level.ItemLike> machine) {
        Arrow(IRecipeType<?> pages, String part) {
            this(pages, part, null);
        }

        boolean on() {
            return this.machine != null ? TecParts.enabled(this.machine.get()) : TecParts.enabled(this.part);
        }
    }

    /**
     * The machines whose arrow opens recipe pages, by their screen's layout: the pages each is the station of
     * (registerRecipeCatalysts). The Fishing Machine, the Enchanter, the Enchantment Extractor, the Block Breaker and
     * the Block Placer have an arrow but no pages to open, so they are not here.
     */
    private static final Map<TecLayout, Arrow> ARROWS = Map.ofEntries(
            Map.entry(TecLayout.ELECTRIC_SIFTER, new Arrow(SiftingCategory.TYPE, TecParts.ELECTRIC_SIFTER)),
            Map.entry(TecLayout.WIRE_DRAWER, new Arrow(WireDrawingCategory.TYPE, TecParts.WIRE_DRAWER)),
            Map.entry(TecLayout.PUMPKIN_CARVER, new Arrow(ProcessCategory.PUMPKIN_CARVING, TecParts.PUMPKIN_CARVER)),
            Map.entry(TecLayout.WOODCUTTER, new Arrow(ProcessCategory.WOODCUTTING, TecParts.WOODCUTTER, TecItems.WOODCUTTER)),
            Map.entry(TecLayout.POWERED_SMITHING_TABLE, new Arrow(RecipeTypes.SMITHING, TecParts.WORKSTATIONS, TecItems.POWERED_SMITHING_TABLE)),
            Map.entry(TecLayout.CENTRIFUGE, new Arrow(ProcessCategory.CENTRIFUGE, TecParts.CENTRIFUGE)),
            Map.entry(TecLayout.AUTO_BREWER, new Arrow(RecipeTypes.BREWING, TecParts.AUTO_BREWER)),
            Map.entry(TecLayout.AUTO_CRAFTER, new Arrow(RecipeTypes.CRAFTING, TecParts.AUTO_CRAFTER)),
            Map.entry(TecLayout.COKE_OVEN, new Arrow(ProcessCategory.COKE_OVEN, TecParts.STEELWORKS)),
            Map.entry(TecLayout.BLAST_FURNACE, new Arrow(ProcessCategory.BLAST_FURNACE, TecParts.STEELWORKS)),
            Map.entry(TecLayout.SINTER_MACHINE, new Arrow(ProcessCategory.SINTER_MACHINE, TecParts.STEELWORKS)),
            Map.entry(TecLayout.LIME_KILN, new Arrow(ProcessCategory.LIME_KILN, TecParts.STEELWORKS)),
            Map.entry(TecLayout.CONVERTER, new Arrow(ProcessCategory.CONVERTER, TecParts.STEELWORKS)),
            Map.entry(TecLayout.ARC_FURNACE, new Arrow(ProcessCategory.ARC_FURNACE, TecParts.STEELWORKS)),
            Map.entry(TecLayout.DESULFURIZER, new Arrow(ProcessCategory.DESULFURIZER, TecParts.STEELWORKS)),
            Map.entry(TecLayout.TAR_STILL, new Arrow(ProcessCategory.TAR_STILL, TecParts.COAL_TAR)));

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

    /**
     * The Reinforced Mob Bottle in JEI's list: Nookworks' bottle, marked, which its subtype now tells apart by its look
     * (Nookworks 1.4's mob bottle interpreter keys on item_model too); before, only the plain bottle was listed and a
     * search for it found nothing (r21 review, D14-1).
     */
    @Override
    public void registerExtraIngredients(IExtraIngredientRegistration registration) {
        if (TecParts.enabled(TecItems.FINE_GLASS.get())) {
            registration.addExtraItemStacks(List.of(dev.nooktech.glass.ReinforcedMobBottle.make()));
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(UpgradeCategory.TYPE, UpgradeCategory.recipes());
        registration.addRecipes(WireDrawingCategory.TYPE, WireDrawingCategory.recipes());
        registration.addRecipes(ProcessCategory.COKE_OVEN, ProcessCategory.cokeOven());
        registration.addRecipes(ProcessCategory.BLAST_FURNACE, ProcessCategory.blastFurnace());
        registration.addRecipes(ProcessCategory.SINTER_MACHINE, ProcessCategory.sinter());
        registration.addRecipes(ProcessCategory.LIME_KILN, ProcessCategory.limeKiln());
        registration.addRecipes(ProcessCategory.CONVERTER, ProcessCategory.converter());
        registration.addRecipes(ProcessCategory.ARC_FURNACE, ProcessCategory.arcFurnace());
        registration.addRecipes(ProcessCategory.DESULFURIZER, ProcessCategory.desulfurizer());
        registration.addRecipes(ProcessCategory.TAR_STILL, ProcessCategory.tarStill());
        registration.addRecipes(ProcessCategory.STIRRING, ProcessCategory.stirring());
        registration.addRecipes(ProcessCategory.PRESSING, ProcessCategory.pressing());
        registration.addRecipes(ProcessCategory.PUMPKIN_CARVING, ProcessCategory.pumpkinCarving());
        registration.addRecipes(ProcessCategory.WOODCUTTING, ProcessCategory.woodcutting());
        registration.addRecipes(ProcessCategory.CENTRIFUGE, ProcessCategory.centrifuge());
        registration.addRecipes(ProcessCategory.DYE_WORKS, ProcessCategory.dyeWorks());
        TecInfoPages.each((item, key) -> registration.addIngredientInfo(item, fitted(TecInfoPages.text(key))));
        if (TecParts.enabled(TecItems.FINE_GLASS.get())) {
            // its own page, on its own entry (registerExtraIngredients): the plain bottle's page said "half health or less"
            registration.addItemStackInfo(dev.nooktech.glass.ReinforcedMobBottle.make(),
                    fitted(Component.translatable("jei.nooktech.info.reinforced_mob_bottle")));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (TecParts.enabled(TecParts.ELECTRIC_SIFTER)) {
            registration.addCraftingStation(SiftingCategory.TYPE, TecItems.ELECTRIC_SIFTER.get());
        }
        if (TecParts.enabled(TecParts.WIRE_DRAWER)) {
            registration.addCraftingStation(WireDrawingCategory.TYPE, TecItems.WIRE_DRAWER.get());
        }
        if (TecParts.enabled(TecParts.PUMPKIN_CARVER)) {
            registration.addCraftingStation(ProcessCategory.PUMPKIN_CARVING, TecItems.PUMPKIN_CARVER.get());
        }
        if (TecParts.enabled(TecItems.WOODCUTTER.get())) {
            registration.addCraftingStation(ProcessCategory.WOODCUTTING, TecItems.WOODCUTTER.get());
        }
        if (TecParts.enabled(TecItems.POWERED_SMITHING_TABLE.get())) {
            registration.addCraftingStation(RecipeTypes.SMITHING, TecItems.POWERED_SMITHING_TABLE.get()); // it works the table's own recipes
        }
        if (TecParts.enabled(TecItems.CENTRIFUGE.get())) {
            registration.addCraftingStation(ProcessCategory.CENTRIFUGE, TecItems.CENTRIFUGE.get());
        }
        if (TecParts.enabled(TecParts.AUTO_CRAFTER)) {
            registration.addCraftingStation(RecipeTypes.CRAFTING, TecItems.AUTO_CRAFTER.get()); // it crafts by the table's own recipes
        }
        if (TecParts.enabled(TecParts.AUTO_BREWER)) {
            registration.addCraftingStation(RecipeTypes.BREWING, TecItems.AUTO_BREWER.get()); // it brews by the stand's own recipes
        }
        if (TecParts.enabled(TecParts.STEELWORKS)) {
            registration.addCraftingStation(ProcessCategory.COKE_OVEN, TecItems.COKE_OVEN.get());
            registration.addCraftingStation(ProcessCategory.BLAST_FURNACE, TecItems.BLAST_FURNACE.get());
            registration.addCraftingStation(ProcessCategory.SINTER_MACHINE, TecItems.SINTER_MACHINE.get());
            if (TecParts.enabled(TecItems.LIME_KILN.get())) {
                registration.addCraftingStation(ProcessCategory.LIME_KILN, TecItems.LIME_KILN.get());
            }
            registration.addCraftingStation(ProcessCategory.CONVERTER, TecItems.CONVERTER.get());
            registration.addCraftingStation(ProcessCategory.ARC_FURNACE, TecItems.ARC_FURNACE.get());
            registration.addCraftingStation(ProcessCategory.DESULFURIZER, TecItems.DESULFURIZER.get(),
                    dev.nookworks.registry.ModItems.GENERATOR.get());
        }
        if (TecParts.enabled(TecParts.COAL_TAR)) {
            registration.addCraftingStation(ProcessCategory.TAR_STILL, TecItems.TAR_STILL.get());
        }
        if (TecParts.enabled(TecItems.DYE_WORKS.get())) {
            registration.addCraftingStation(ProcessCategory.DYE_WORKS, TecItems.DYE_WORKS.get());
        }
        if (dev.nookworks.feature.Features.enabled(TecParts.NOOKWORKS_STIRRING_TANK)) {
            registration.addCraftingStation(ProcessCategory.STIRRING, dev.nookworks.registry.ModItems.STIRRING_TANK.get());
        }
        if (dev.nookworks.feature.Features.enabled(TecParts.NOOKWORKS_RECYCLING)) {
            registration.addCraftingStation(ProcessCategory.PRESSING, dev.nookworks.registry.ModRecycling.COMPRESSOR_ITEM.get());
        }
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
        registration.addGhostIngredientHandler(AutoCrafterScreen.class, new AutoCrafterGhosts());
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

    /**
     * The recipe pages a click on the arrow of a machine with {@code layout} opens; null where its screen has no arrow,
     * the machine has no pages, or its part is switched off - asked at each look, so a client on a server follows the
     * server's parts.
     */
    public static @Nullable IRecipeType<?> arrowPages(TecLayout layout) {
        Arrow arrow = ARROWS.get(layout);
        return arrow == null || layout.gauge() != TecLayout.Gauge.ARROW || !arrow.on() ? null : arrow.pages();
    }

    /**
     * A switched-off part's things, hidden from the list: its items, and its liquids - each one's part its bucket's (the
     * steelworks off, Coal Tar, Creosote Oil and Benzene stayed in the list and its search: the self-check of 2026-11-28).
     */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        List<ItemStack> off = TecItems.ITEMS.getEntries().stream().map(entry -> new ItemStack(entry.get()))
                .filter(stack -> !TecParts.enabled(stack.getItem())).toList();
        if (!off.isEmpty()) {
            runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, off);
        }
        List<net.neoforged.neoforge.fluids.FluidStack> offLiquids = offLiquids();
        if (!offLiquids.isEmpty()) {
            runtime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK, offLiquids);
        }
    }

    /** The add-on's liquids whose part is off (by their bucket's part), a bucket of each as JEI lists them. */
    public static List<net.neoforged.neoforge.fluids.FluidStack> offLiquids() {
        return dev.nooktech.registry.TecFluids.FLUIDS.getEntries().stream().map(entry -> (net.minecraft.world.level.material.Fluid) entry.get())
                .filter(fluid -> !TecParts.enabled(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(fluid.getBucket())))
                .map(fluid -> new net.neoforged.neoforge.fluids.FluidStack(fluid, net.neoforged.neoforge.fluids.FluidStack.BUCKET_VOLUME))
                .toList();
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

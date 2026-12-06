package dev.nooktech.compat.jei;

import java.util.List;
import java.util.Optional;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.client.monitor.MonitorScreen;
import dev.nooktech.client.storage.StockSensorScreen;
import dev.nooktech.client.storage.StorageList;
import dev.nooktech.client.storage.StorageScreen;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecItems;
import dev.nooktech.storage.StorageTerminalBlockEntity;
import dev.nookworks.compat.jei.CjkLines;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * JEI with the Storage Terminal (the storage part's own plugin, beside the add-on's): its + fills the terminal's crafting
 * grid from the network (StorageTransfer); the items in its list answer JEI's keys - R for recipes, U for uses - as any
 * slot's do; JEI keeps clear of its side panel and tabs; its search box and JEI's say the same; it is a crafting station;
 * its things have their information pages; and an item dragged from JEI sets the Stock Sensor's item or a Monitor's
 * stock line (StockGhosts).
 */
@JeiPlugin
public class StorageJeiPlugin implements IModPlugin {
    private static final int INFO_WIDTH = 170 - 16 - 2;

    @Override
    public Identifier getPluginUid() {
        return NookTech.id("jei_storage");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (!TecParts.enabled(TecParts.STORAGE)) {
            return;
        }
        registration.addIngredientInfo(TecItems.STORAGE_TERMINAL.get(), fitted(Component.translatable("jei.nooktech.info.storage_terminal",
                TecText.number(StorageTerminalBlockEntity.cost()))));
        registration.addIngredientInfo(TecItems.STORAGE_CABLE.get(), fitted(Component.translatable("jei.nooktech.info.storage_cable")));
        registration.addIngredientInfo(TecItems.STOCK_SENSOR.get(), fitted(Component.translatable("jei.nooktech.info.stock_sensor")));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (TecParts.enabled(TecParts.STORAGE)) {
            registration.addCraftingStation(RecipeTypes.CRAFTING, TecItems.STORAGE_TERMINAL.get());
        }
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new StorageTransfer(registration.getTransferHelper()), RecipeTypes.CRAFTING);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(StockSensorScreen.class, StockGhosts.sensor());
        registration.addGhostIngredientHandler(MonitorScreen.class, StockGhosts.monitor());
        registration.addGhostIngredientHandler(dev.nooktech.client.SortingTunnelScreen.class, StockGhosts.tunnel());
        registration.addGuiContainerHandler(StorageScreen.class, new IGuiContainerHandler<StorageScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(StorageScreen screen) {
                return screen.extraAreas();
            }

            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(IClickableIngredientFactory factory, StorageScreen screen,
                    double mouseX, double mouseY) {
                ItemStack stack = screen.stackAt(mouseX, mouseY);
                if (stack == null) {
                    return Optional.empty();
                }
                return factory.createBuilder(stack).buildWithArea(screen.cellAt(mouseX, mouseY));
            }
        });
    }

    /** JEI's search box, for the terminal's to follow and lead. */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        StorageList.jeiText = () -> runtime.getIngredientFilter().getFilterText();
        StorageList.jeiSetText = text -> runtime.getIngredientFilter().setFilterText(text);
    }

    @Override
    public void onRuntimeUnavailable() {
        StorageList.jeiText = null;
        StorageList.jeiSetText = null;
    }

    /** {@code page} as JEI can show it: Japanese and Chinese broken into lines (Nookworks' CjkLines). */
    private static Component fitted(Component page) {
        String text = page.getString();
        if (!CjkLines.needed(text)) {
            return page;
        }
        return Component.literal(CjkLines.wrap(text, INFO_WIDTH, Minecraft.getInstance().font::width));
    }
}

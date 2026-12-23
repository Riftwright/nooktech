package dev.nooktech.compat.rei;

import java.util.stream.Stream;

import dev.architectury.event.CompoundEventResult;
import dev.nooktech.client.TecMachineScreen;
import dev.nooktech.client.storage.StorageList;
import dev.nooktech.client.storage.StorageScreen;
import dev.nooktech.compat.recipes.ProcessPages;
import dev.nooktech.compat.recipes.TecDrops;
import dev.nooktech.compat.recipes.TecInfoPages;
import dev.nooktech.compat.recipes.TecPages;
import dev.nooktech.compat.recipes.UpgradePages;
import dev.nooktech.compat.recipes.WirePages;
import dev.nooktech.machine.TecLayout;
import dev.nookworks.client.gui.MachineStyle;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.gui.drag.DraggableStack;
import me.shedaniel.rei.api.client.gui.drag.DraggableStackVisitor;
import me.shedaniel.rei.api.client.gui.drag.DraggedAcceptorResult;
import me.shedaniel.rei.api.client.gui.drag.DraggingContext;
import me.shedaniel.rei.api.client.gui.widgets.TextField;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.client.registry.screen.ClickArea;
import me.shedaniel.rei.api.client.registry.screen.ExclusionZones;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginClient;
import me.shedaniel.rei.plugin.client.BuiltinClientPlugin;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * REI, when it is installed in JEI's place (optional: compiled against, and this class loaded only by REI itself). A
 * player with REI has what one with JEI has (TecJeiPlugin, StorageJeiPlugin): the add-on's own pages (the machine
 * upgrades, the Wire Drawer's drawings, the steelworks and the rest of {@link ProcessPages}), its machines on Nookworks'
 * sifting pages and on the game's crafting, smithing and brewing pages, each machine's arrow opening its pages, an
 * information page on each of the add-on's things, a switched-off part's things hidden, an item dragged from the list
 * onto the Auto Crafter's pattern or a stock ghost slot, the + setting the Auto Crafter's pattern and filling a Storage
 * Terminal's crafting grid, and the terminal's own: REI keeps clear of its side panel and tabs, the items in its list
 * answer REI's keys, and its search box and REI's say the same. What is shown is said once, in
 * {@code dev.nooktech.compat.recipes}, which knows neither viewer.
 */
@REIPluginClient
public class TecReiPlugin implements REIClientPlugin {
    /** Nookworks' sifting pages (its MachinePages.SIFTING), by their name: its own plugin registers them. */
    private static final CategoryIdentifier<?> SIFTING = CategoryIdentifier.of("nookworks", "sifting");

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(new ReiUpgrade());
        registry.add(new ReiWire());
        ProcessPages.ALL.forEach(page -> registry.add(new ReiProcess(page)));
        // a station of a page not registered yet (Nookworks', by its own plugin) is held by REI until it is
        TecPages.stations((page, station) -> registry.addWorkstations(id(page), EntryStacks.of(station)));
        TecPages.storageStations((page, station) -> registry.addWorkstations(id(page), EntryStacks.of(station)));
    }

    /** REI's name for a page of ours, of Nookworks' or of the game's. */
    static CategoryIdentifier<?> id(TecPages.Opens page) {
        return switch (page) {
            case ProcessPages.Page ours -> ReiProcess.id(ours);
            case TecPages.Own.WIRE_DRAWING -> ReiWire.ID;
            case TecPages.Own.UPGRADES -> ReiUpgrade.ID;
            case TecPages.Other.SIFTING -> SIFTING;
            case TecPages.Other.CRAFTING -> BuiltinPlugin.CRAFTING;
            case TecPages.Other.SMITHING -> BuiltinPlugin.SMITHING;
            case TecPages.Other.BREWING -> BuiltinPlugin.BREWING;
        };
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        UpgradePages.recipes().forEach(recipe -> registry.add(new ReiUpgrade.Shown(recipe)));
        WirePages.recipes().forEach(recipe -> registry.add(new ReiWire.Shown(recipe)));
        ProcessPages.ALL.forEach(page -> page.recipes().get().forEach(recipe -> registry.add(ReiProcess.Shown.of(page, recipe))));
        TecInfoPages.each((item, key) -> info(new ItemStack(item), TecInfoPages.text(key)));
        TecInfoPages.extra(TecReiPlugin::info);
        TecInfoPages.storage((item, text) -> info(new ItemStack(item), text));
    }

    /** An information page on {@code stack}; its words fitted to REI's page when first drawn (ReiText). */
    private static void info(ItemStack stack, Component text) {
        BuiltinClientPlugin.getInstance().registerInformation(EntryStacks.of(stack), stack.getHoverName(), lines -> {
            lines.add(new ReiText(text));
            return lines;
        });
    }

    /** A switched-off part's things, hidden from the list: its items, and its liquids; and the Reinforced Mob Bottle listed. */
    @Override
    public void registerEntries(EntryRegistry registry) {
        TecPages.hidden().forEach(stack -> registry.removeEntry(EntryStacks.of(stack)));
        TecPages.hiddenLiquids().forEach(liquid -> registry.removeEntry(EntryStacks.of(liquid.getFluid())));
        for (ItemStack stack : TecPages.extraEntries()) {
            EntryStack<ItemStack> entry = EntryStacks.of(stack);
            if (!registry.alreadyContain(entry)) {
                registry.addEntry(entry);
            }
        }
    }

    /**
     * What a Storage Terminal's screen draws beyond its main panel - the side panel and the tabs: REI's item list keeps
     * off them. (The tabs on a machine's right edge are Nookworks' TabbedScreen, which its own plugin tells REI of.)
     */
    @Override
    public void registerExclusionZones(ExclusionZones zones) {
        zones.register(StorageScreen.class, screen -> screen.extraAreas().stream()
                .map(area -> new Rectangle(area.getX(), area.getY(), area.getWidth(), area.getHeight())).toList());
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerScreens(ScreenRegistry registry) {
        // a machine's arrow opens the recipe pages it works by, as a furnace's arrow opens smelting: where its screen
        // draws it, from the same layout, and not on a page of the screen's own (TecPages#arrowPages, arrowShown)
        registry.registerClickArea((Class<TecMachineScreen<?>>) (Class) TecMachineScreen.class, context -> {
            TecMachineScreen<?> screen = context.getScreen();
            TecLayout layout = screen.getMenu().layout();
            TecPages.Opens pages = TecPages.arrowPages(layout);
            Point mouse = context.getMousePosition();
            boolean on = pages != null && screen.arrowShown() && new Rectangle(screen.left() + layout.gaugeX(),
                    screen.top() + layout.gaugeY(), MachineStyle.ARROW_W, MachineStyle.ARROW_H).contains(mouse);
            return on ? ClickArea.Result.success().category(id(pages)) : ClickArea.Result.fail();
        });
        registry.registerDraggableStackVisitor(new Drops());
        // the items in a Storage Terminal's list answer REI's keys - R for recipes, U for uses - as any slot's do
        registry.registerFocusedStack((screen, mouse) -> {
            if (screen instanceof StorageScreen storage) {
                ItemStack stack = storage.stackAt(mouse.x, mouse.y);
                if (stack != null && !stack.isEmpty()) {
                    return CompoundEventResult.interruptTrue(EntryStacks.of(stack));
                }
            }
            return CompoundEventResult.pass();
        });
        // the terminal's search box and REI's say the same (StorageList.JeiLink); with JEI there too, it follows JEI's
        if (!ModList.get().isLoaded("jei")) {
            StorageList.jeiText = () -> {
                TextField search = REIRuntime.getInstance().getSearchTextField();
                return search == null ? null : search.getText();
            };
            StorageList.jeiSetText = text -> {
                TextField search = REIRuntime.getInstance().getSearchTextField();
                if (search != null) {
                    search.setText(text);
                }
            };
        }
    }

    /** REI's + on a crafting recipe sets the Auto Crafter's pattern and fills a Storage Terminal's grid (ReiFills). */
    @Override
    public void registerTransferHandlers(TransferHandlerRegistry registry) {
        registry.register(new ReiFills.Pattern());
        registry.register(new ReiFills.Storage());
    }

    /** An item dragged from REI's list onto a screen of the add-on's ({@link TecDrops}). */
    private static final class Drops implements DraggableStackVisitor<Screen> {
        @Override
        public <R extends Screen> boolean isHandingScreen(R screen) {
            return TecDrops.takes(screen);
        }

        @Override
        public Stream<BoundsProvider> getDraggableAcceptingBounds(DraggingContext<Screen> context, DraggableStack stack) {
            if (!(stack.getStack().getValue() instanceof ItemStack)) {
                return Stream.empty();
            }
            return TecDrops.targets(context.getScreen()).stream().map(target -> BoundsProvider.ofRectangle(new Rectangle(target.x(), target.y(), 16, 16)));
        }

        @Override
        public DraggedAcceptorResult acceptDraggedStack(DraggingContext<Screen> context, DraggableStack stack) {
            Point at = context.getCurrentPosition();
            if (at != null && stack.getStack().getValue() instanceof ItemStack item) {
                for (TecDrops.Target target : TecDrops.targets(context.getScreen())) {
                    if (target.holds(at.x, at.y)) {
                        target.drop().accept(item);
                        return DraggedAcceptorResult.CONSUMED;
                    }
                }
            }
            return DraggedAcceptorResult.PASS;
        }
    }
}

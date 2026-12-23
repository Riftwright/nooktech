package dev.nooktech.compat.rei;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import dev.nooktech.client.storage.StorageScreen;
import dev.nooktech.compat.recipes.CraftingFills;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.storage.StorageMenu;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.compat.GuiGraphics;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandler;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRenderer;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.InputIngredient;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import me.shedaniel.rei.plugin.common.displays.crafting.CraftingDisplay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * REI's + on a crafting recipe, over a screen of the add-on's: what it sets or fills is {@link CraftingFills}', which
 * JEI's + reads too. Over the Auto Crafter the recipe is set as its pattern; over a Storage Terminal its crafting tab is
 * opened and its grid filled from the network - with Shift, as many sets as fit - or refused, the cells that lack
 * theirs marked red.
 */
final class ReiFills {
    /**
     * A crafting display's nine cells, three by three, read left to right, top to bottom, as the pattern's cells and a
     * terminal's grid are: REI's own crafting displays say where each ingredient lies; another mod's is read from its
     * first on. REI does not say which of a cell's items it shows now.
     */
    static List<CraftingFills.Cell> cells(Display display) {
        List<List<ItemStack>> options = new ArrayList<>();
        for (int i = 0; i < CraftingFills.CELLS; i++) {
            options.add(new ArrayList<>());
        }
        if (display instanceof CraftingDisplay crafting) {
            for (InputIngredient<EntryStack<?>> input : crafting.getInputIngredients(3, 3)) {
                if (input.getIndex() >= 0 && input.getIndex() < CraftingFills.CELLS) {
                    items(options.get(input.getIndex()), input.get());
                }
            }
        } else {
            List<EntryIngredient> inputs = display.getInputEntries();
            for (int i = 0; i < inputs.size() && i < CraftingFills.CELLS; i++) {
                items(options.get(i), inputs.get(i));
            }
        }
        return options.stream().map(cell -> new CraftingFills.Cell(List.copyOf(cell), null)).toList();
    }

    private static void items(List<ItemStack> to, Collection<? extends EntryStack<?>> entries) {
        for (EntryStack<?> entry : entries) {
            if (entry.getValue() instanceof ItemStack stack && !stack.isEmpty()) {
                to.add(stack);
            }
        }
    }

    private static boolean crafting(TransferHandler.Context context) {
        return context.getContainerScreen() != null && BuiltinPlugin.CRAFTING.equals(context.getDisplay().getCategoryIdentifier());
    }

    /** Over the Auto Crafter: nothing is moved - a pattern is ghosts - so it is never refused. */
    static final class Pattern implements TransferHandler {
        @Override
        public Result handle(Context context) {
            if (!crafting(context) || !(context.getMenu() instanceof AutoCrafterMenu menu)) {
                return Result.createNotApplicable();
            }
            Player player = context.getMinecraft().player;
            if (context.isActuallyCrafting() && player != null) {
                CraftingFills.setPattern(menu, CraftingFills.pattern(menu, cells(context.getDisplay()), player));
            }
            return Result.createSuccessful().blocksFurtherHandling();
        }
    }

    /** Over a Storage Terminal. */
    static final class Storage implements TransferHandler {
        @Override
        public Result handle(Context context) {
            if (!crafting(context) || !(context.getMenu() instanceof StorageMenu menu)) {
                return Result.createNotApplicable();
            }
            boolean max = context.isStackedCrafting();
            CraftingFills.Fill fill = CraftingFills.storage(menu, cells(context.getDisplay()), max);
            if (fill.refusal() != null) {
                // the last word, as JEI's error is: no handler after this one fills a terminal's grid some other way
                Result refused = Result.createFailed(fill.refusal()).blocksFurtherHandling();
                return fill.missing().isEmpty() ? refused : refused.renderer(new Missing(fill.missing()));
            }
            if (context.isActuallyCrafting()) {
                if (context.getContainerScreen() instanceof StorageScreen storage) {
                    storage.showCraftingTab();
                }
                CraftingFills.fill(menu, fill, max);
            }
            return Result.createSuccessful().blocksFurtherHandling();
        }
    }

    /** The cells that lack theirs, marked red on the recipe as REI marks them over a crafting table: its input slots, in their order. */
    private record Missing(List<Integer> cells) implements TransferHandlerRenderer {
        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta, List<Widget> widgets, Rectangle bounds, Display display) {
            int cell = 0;
            for (Widget widget : widgets) {
                if (widget instanceof Slot slot && slot.getNoticeMark() == Slot.INPUT) {
                    if (this.cells.contains(cell)) {
                        Rectangle inner = slot.getInnerBounds();
                        graphics.fill(inner.x, inner.y, inner.getMaxX(), inner.getMaxY(), 0x40FF0000);
                    }
                    cell++;
                }
            }
        }
    }

    private ReiFills() {}
}

package dev.nooktech.compat.rei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nooktech.compat.recipes.WirePages;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The Wire Drawer's page ({@link WirePages}) as REI shows it. */
final class ReiWire implements DisplayCategory<ReiWire.Shown> {
    static final CategoryIdentifier<Shown> ID = CategoryIdentifier.of(WirePages.ID);

    record Shown(WirePages.Recipe recipe) implements Display {
        @Override
        public List<EntryIngredient> getInputEntries() {
            return List.of(EntryIngredient.of(EntryStacks.of(this.recipe.input())));
        }

        @Override
        public List<EntryIngredient> getOutputEntries() {
            return List.of(EntryIngredient.of(EntryStacks.of(this.recipe.output())));
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return ID;
        }

        @Override
        public Optional<Identifier> getDisplayLocation() {
            return Optional.empty();
        }

        @Override
        public @Nullable DisplaySerializer<? extends Display> getSerializer() {
            return null;
        }
    }

    @Override
    public CategoryIdentifier<? extends Shown> getCategoryIdentifier() {
        return ID;
    }

    @Override
    public Component getTitle() {
        return WirePages.title();
    }

    @Override
    public Renderer getIcon() {
        return EntryStacks.of(WirePages.icon());
    }

    @Override
    public int getDisplayHeight() {
        return WirePages.HEIGHT + 2 * ReiProcess.EDGE;
    }

    @Override
    public int getDisplayWidth(Shown display) {
        return WirePages.WIDTH + 2 * ReiProcess.EDGE;
    }

    @Override
    public List<Widget> setupDisplay(Shown display, Rectangle bounds) {
        int left = bounds.getCenterX() - WirePages.WIDTH / 2;
        int top = bounds.y + ReiProcess.EDGE;
        List<Widget> widgets = new ArrayList<>();
        widgets.add(Widgets.createRecipeBase(bounds));
        widgets.add(Widgets.createArrow(new Point(left + WirePages.ARROW_X, top + WirePages.Y)).animationDurationTicks(WirePages.TICKS));
        widgets.add(Widgets.createSlot(new Point(left + WirePages.INPUT_X, top + WirePages.Y)).entries(display.getInputEntries().getFirst())
                .markInput());
        Point out = new Point(left + WirePages.OUTPUT_X, top + WirePages.Y);
        widgets.add(Widgets.createResultSlotBackground(out));
        widgets.add(Widgets.createSlot(out).entries(display.getOutputEntries().getFirst()).disableBackground().markOutput());
        return widgets;
    }
}

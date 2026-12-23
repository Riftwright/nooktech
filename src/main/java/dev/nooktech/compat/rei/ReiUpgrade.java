package dev.nooktech.compat.rei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nooktech.compat.recipes.UpgradePages;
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

/** What makes machines work faster ({@link UpgradePages}) as REI shows it: the part, the machines it goes into, what it does there. */
final class ReiUpgrade implements DisplayCategory<ReiUpgrade.Shown> {
    static final CategoryIdentifier<Shown> ID = CategoryIdentifier.of(UpgradePages.ID);

    /** A page is found by its part and by each of its machines; it makes nothing. */
    record Shown(UpgradePages.Recipe recipe) implements Display {
        @Override
        public List<EntryIngredient> getInputEntries() {
            List<EntryIngredient> entries = new ArrayList<>();
            if (!this.recipe.part().isEmpty()) {
                entries.add(EntryIngredient.of(EntryStacks.of(this.recipe.part())));
            }
            this.recipe.machines().forEach(machine -> entries.add(EntryIngredient.of(EntryStacks.of(machine))));
            return entries;
        }

        @Override
        public List<EntryIngredient> getOutputEntries() {
            return List.of();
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
        return UpgradePages.title();
    }

    @Override
    public Renderer getIcon() {
        return EntryStacks.of(UpgradePages.icon());
    }

    @Override
    public int getDisplayHeight() {
        return UpgradePages.TALL + 2 * ReiProcess.EDGE;
    }

    @Override
    public int getDisplayWidth(Shown display) {
        return UpgradePages.WIDTH + 2 * ReiProcess.EDGE;
    }

    @Override
    public List<Widget> setupDisplay(Shown display, Rectangle bounds) {
        UpgradePages.Recipe recipe = display.recipe();
        int left = bounds.getCenterX() - UpgradePages.WIDTH / 2;
        int top = bounds.y + ReiProcess.EDGE;
        List<Widget> widgets = new ArrayList<>();
        widgets.add(Widgets.createRecipeBase(bounds));
        if (!recipe.part().isEmpty()) {
            widgets.add(Widgets.createSlot(new Point(left + 1, top + 1)).entries(EntryIngredient.of(EntryStacks.of(recipe.part()))).markInput());
        }
        for (int i = 0; i < recipe.machines().size(); i++) {
            widgets.add(Widgets.createSlot(new Point(left + recipe.machineX(i), top + recipe.machineY(i)))
                    .entries(EntryIngredient.of(EntryStacks.of(recipe.machines().get(i)))));
        }
        ReiText.labels(widgets, recipe.lines(), left + 1, top + recipe.textY(), UpgradePages.WIDTH - 2, ReiText.TEXT);
        return widgets;
    }
}

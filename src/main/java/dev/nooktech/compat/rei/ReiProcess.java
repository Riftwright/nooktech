package dev.nooktech.compat.rei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nooktech.compat.recipes.ProcessPages;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Arrow;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.util.ClientEntryStacks;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * One of the add-on's process pages ({@link ProcessPages}) as REI shows it: REI's own panel, slots, arrow and labels at
 * the page's places, which JEI's ProcessCategory draws at too.
 */
final class ReiProcess implements DisplayCategory<ReiProcess.Shown> {
    /** The panel's edge round a page (as Nookworks' pages have it in REI). */
    static final int EDGE = 5;

    /** One recipe of a page, laid out once: what it is found by, and what its page draws. */
    record Shown(ProcessPages.Page page, ProcessPages.Layout layout, List<EntryIngredient> inputs, List<EntryIngredient> outputs)
            implements Display {
        static Shown of(ProcessPages.Page page, ProcessPages.Recipe recipe) {
            ProcessPages.Layout layout = ProcessPages.lay(page, recipe);
            return new Shown(page, layout, entries(layout, ProcessPages.Role.INPUT, layout.heldIn()),
                    entries(layout, ProcessPages.Role.OUTPUT, layout.heldOut()));
        }

        /** What the slots of {@code role} show; and, found by though not shown, the buckets and bottles of its liquids. */
        private static List<EntryIngredient> entries(ProcessPages.Layout layout, ProcessPages.Role role, List<ItemStack> held) {
            List<EntryIngredient> entries = new ArrayList<>();
            layout.slots().stream().filter(slot -> slot.role() == role).forEach(slot -> entries.add(shown(slot)));
            if (!held.isEmpty()) {
                entries.add(items(held));
            }
            return List.copyOf(entries);
        }

        @Override
        public List<EntryIngredient> getInputEntries() {
            return this.inputs;
        }

        @Override
        public List<EntryIngredient> getOutputEntries() {
            return this.outputs;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return id(this.page);
        }

        @Override
        public Optional<Identifier> getDisplayLocation() {
            return Optional.empty();
        }

        /** None: each player's game makes these itself. */
        @Override
        public @Nullable DisplaySerializer<? extends Display> getSerializer() {
            return null;
        }
    }

    /** What a slot shows: its items, or its liquid drawn full (how much is written under it, as on JEI's page). */
    static EntryIngredient shown(ProcessPages.Slot slot) {
        if (slot.liquid() != null) {
            EntryStack<?> liquid = EntryStacks.of(slot.liquid().fluid(), slot.liquid().amount());
            ClientEntryStacks.setFluidRenderRatio(liquid.cast(), 1F);
            return EntryIngredient.of(liquid);
        }
        return items(slot.items());
    }

    static EntryIngredient items(List<ItemStack> stacks) {
        return EntryIngredient.of(stacks.stream().map(EntryStacks::of).toList());
    }

    /** REI's name for a page. */
    static CategoryIdentifier<Shown> id(ProcessPages.Page page) {
        return CategoryIdentifier.of(page.id());
    }

    private final ProcessPages.Page page;

    ReiProcess(ProcessPages.Page page) {
        this.page = page;
    }

    @Override
    public CategoryIdentifier<? extends Shown> getCategoryIdentifier() {
        return id(this.page);
    }

    @Override
    public Component getTitle() {
        return this.page.title();
    }

    @Override
    public Renderer getIcon() {
        return EntryStacks.of(this.page.icon().get());
    }

    @Override
    public int getDisplayHeight() {
        return this.page.height() + 2 * EDGE;
    }

    @Override
    public int getDisplayWidth(Shown display) {
        return ProcessPages.WIDTH + 2 * EDGE;
    }

    @Override
    public List<Widget> setupDisplay(Shown display, Rectangle bounds) {
        ProcessPages.Layout layout = display.layout();
        int left = bounds.getCenterX() - ProcessPages.WIDTH / 2;
        int top = bounds.y + EDGE;
        List<Widget> widgets = new ArrayList<>();
        widgets.add(Widgets.createRecipeBase(bounds));
        Arrow arrow = Widgets.createArrow(new Point(left + layout.arrowX(), top + layout.arrowY()));
        widgets.add(layout.ticks() > 0 ? arrow.animationDurationTicks(layout.ticks()) : arrow.disableAnimation());
        for (ProcessPages.Slot slot : layout.slots()) {
            Point at = new Point(left + slot.x(), top + slot.y());
            Slot drawn = Widgets.createSlot(at).entries(shown(slot));
            if (slot.large()) {
                widgets.add(Widgets.createResultSlotBackground(at));
                drawn.disableBackground();
            }
            widgets.add(slot.role() == ProcessPages.Role.INPUT ? drawn.markInput() : drawn.markOutput());
        }
        for (ProcessPages.Amounts amounts : layout.amounts()) {
            int width = Minecraft.getInstance().font.width(amounts.text());
            widgets.add(Widgets.createLabel(new Point(left + amounts.x(width), top + ProcessPages.AMOUNT_Y), amounts.text()).leftAligned().noShadow()
                    .color(ReiText.SOFT, ReiText.ON_DARK));
        }
        if (layout.note() != null) {
            ReiText.labels(widgets, List.of(layout.note()), left + 1, top + layout.noteY(), ProcessPages.NOTE_WIDTH, ReiText.SOFT);
        }
        return widgets;
    }
}

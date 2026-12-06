package dev.nooktech.storage;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * What a stock reader counts as its item (the user, 2026-11-03: chosen per line on the Monitor Controller's stock page, and
 * on the Stock Sensor): the same item with the same components, wear aside ({@link #WEAR_IGNORED}, the default - a worn
 * pickaxe counts as a new one, an enchanted book of Mending not as one of Unbreaking); the very same item, wear too
 * ({@link #EXACT}); or the item alone, whatever its components ({@link #ITEM_ONLY} - every enchanted book, every potion).
 * Saved and sent by its id, its place here.
 */
public enum StockMatch {
    WEAR_IGNORED("wear_ignored"),
    EXACT("exact"),
    ITEM_ONLY("item_only");

    private final String key;

    StockMatch(String key) {
        this.key = key;
    }

    public int id() {
        return this.ordinal();
    }

    /** The mode of id {@code id}; anything else (an old save's nothing) wear ignored. */
    public static StockMatch byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : WEAR_IGNORED;
    }

    /** The mode a click on its button turns to: wear ignored, exact, item only, and round again. */
    public StockMatch next() {
        return values()[(this.ordinal() + 1) % values().length];
    }

    /** Its short name, on its button. */
    public Component label() {
        return Component.translatable("gui.nooktech.stock.match." + this.key);
    }

    /** What it counts, said in full, for its button's tooltip. */
    public Component description() {
        return Component.translatable("gui.nooktech.stock.match." + this.key + ".tooltip");
    }

    /** What {@code filter} counts under this mode: its item and components, its wear left out unless exact; empty for none. */
    public ItemResource key(ItemStack filter) {
        if (filter.isEmpty()) {
            return ItemResource.EMPTY;
        }
        return switch (this) {
            case WEAR_IGNORED -> ItemResource.of(filter).without(DataComponents.DAMAGE);
            case EXACT -> ItemResource.of(filter);
            case ITEM_ONLY -> ItemResource.of(filter.getItem());
        };
    }

    /** Whether {@code held} is counted under the filter {@code key} ({@link #key}) in this mode. */
    public boolean matches(ItemResource key, ItemResource held) {
        if (key.isEmpty() || held.isEmpty() || held.getItem() != key.getItem()) {
            return false;
        }
        return switch (this) {
            case WEAR_IGNORED -> held.equals(key) || held.without(DataComponents.DAMAGE).equals(key);
            case EXACT -> held.equals(key);
            case ITEM_ONLY -> true;
        };
    }
}

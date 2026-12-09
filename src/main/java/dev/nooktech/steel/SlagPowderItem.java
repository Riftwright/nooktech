package dev.nooktech.steel;

import net.minecraft.world.item.BoneMealItem;

/**
 * Slag Powder (スラグ粉): Slag ground in Nookworks' Crusher - the lime and silica in it are what slag fertilizer (Thomas
 * meal) is sold for - used on a crop, a sapling or grass exactly as bone meal is, by hand or from a dispenser (the user,
 * 2026-11-03: 骨粉として使える肥料). Bone meal's own item, so whatever grows by bone meal grows by it, NeoForge's event
 * with it. From a dispenser it is vanilla's bone meal's too (its list minecraft:bone_meal, which the item names -
 * TecItems): grows what is before it, or fails (its click) with nothing to grow.
 */
public class SlagPowderItem extends BoneMealItem {
    public SlagPowderItem(Properties properties) {
        super(properties);
    }
}

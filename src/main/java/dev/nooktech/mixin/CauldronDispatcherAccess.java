package dev.nooktech.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.item.Item;

/**
 * What a cauldron's dispatcher does with each item set on it by hand, read without a stack of the item: the Liquid
 * Cauldron asks, as the cauldrons' interactions are registered, whether a mod gave its bucket a use on a plain cauldron
 * (cauldron.LiquidCauldrons#cauldronless) - and then no item has its components yet, so no stack of one can be made
 * (1.0.0 stopped at load there with a mod of a bucketed liquid with no cauldron; the drink add-on's session, 2026-12-08).
 */
@Mixin(CauldronInteraction.Dispatcher.class)
public interface CauldronDispatcherAccess {
    @Accessor("items")
    Map<Item, CauldronInteraction> nooktech$items();
}

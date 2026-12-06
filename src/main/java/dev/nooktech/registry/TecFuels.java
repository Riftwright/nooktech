package dev.nooktech.registry;

import dev.nooktech.NookTech;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProviders;
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

/**
 * Which of the add-on's items burn in a furnace: in 26.3 a component an item carries (minecraft:cooking_fuel) against
 * vanilla's named burn times, as Nookworks gives its own (its FuelAndCompost) - NeoForge's furnace_fuels data map, which
 * the add-on wrote for coke, is read by nothing since 26.3. Halved in a blast furnace or smoker as vanilla's fuels are.
 * <ul>
 * <li>Coke: three quarters of the coal it was made of, 1,200 ticks (vanilla's boat time): coking drove off its gas and
 * tar, a good part of its heat, so it gains nothing by being made.</li>
 * <li>A Briquette: a fifth longer than coal, {@link #BRIQUETTE_TICKS} ticks - coal dust pressed dense burns slow and
 * even, what the Compressor's work buys (DECISIONS, "0.3.0's content": a fuel lasting longer than coal). Half as long
 * again, a blaze rod's, made every generator's coal worth the Crusher and the Compressor first (the user, 2026-11-06).</li>
 * </ul>
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class TecFuels {
    /** A Briquette's burn: coal's 1,600 and a fifth. */
    public static final int BRIQUETTE_TICKS = 1920;

    @SubscribeEvent
    static void defaults(ModifyDefaultComponentsEvent event) {
        CookingFuel coke = new CookingFuel(ContextIntProviders.COOKING_TIME_BOATS, ContextFloatProviders.COOKING_DEFAULT_SPEED_MULTIPLIER);
        CookingFuel briquette = new CookingFuel(new ResolvableInt.Constant(BRIQUETTE_TICKS),
                ResolvableFloat.fromKey(ContextFloatProviders.COOKING_DEFAULT_SPEED_MULTIPLIER));
        event.modify(TecItems.COKE.get(), (components, registries, item) -> components.set(DataComponents.COOKING_FUEL, coke));
        event.modify(TecItems.BRIQUETTE.get(), (components, registries, item) -> components.set(DataComponents.COOKING_FUEL, briquette));
    }

    private TecFuels() {}
}

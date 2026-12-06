package dev.nooktech.upgrade;

import java.util.Map;

import dev.nooktech.NookTech;
import dev.nooktech.TecStartupConfig;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * The upgrades' data maps, the Sorter Gears' names while the add-on is installed, and electrodes kept from being mended.
 * A machine's fitted part comes out as the machine goes (mixin.BlockEntityMixin).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class UpgradeEvents {
    /**
     * The resource pack built into the add-on (resources/resourcepacks/speed_gear_names, from tools/gen_lang.py) that
     * overrides each of Nookworks' texts naming its Sorter Gears, in every language, with the add-on's speed gear names -
     * as {@link #gearNames} names the items - while machine upgrades are on (client/TecClient adds it). Nookworks' own
     * files stay as they are.
     */
    public static final Identifier SPEED_GEAR_NAMES = NookTech.id("resourcepacks/speed_gear_names");

    @SubscribeEvent
    static void dataMaps(RegisterDataMapTypesEvent event) {
        event.register(SpeedGear.MAP);
        event.register(Electrode.MAP);
    }

    /**
     * Nookworks' Sorter Gears are the speed gears (加速ギア) while the add-on is installed: named so through their default
     * item name, which nothing saves, so they are Sorter Gears again without it. Nookworks' own names and lang stay.
     */
    @SubscribeEvent
    static void gearNames(ModifyDefaultComponentsEvent event) {
        if (!TecStartupConfig.machineUpgrades()) {
            return;
        }
        Map<Item, String> names = Map.of(ModItems.GOLD_SORTER_GEAR.get(), "gold_speed_gear",
                ModItems.DIAMOND_SORTER_GEAR.get(), "diamond_speed_gear",
                ModItems.NETHERITE_SORTER_GEAR.get(), "netherite_speed_gear",
                ModItems.VELARIUM_SORTER_GEAR.get(), "velarium_speed_gear");
        names.forEach((item, name) -> event.modify(item, (builder, context, it) ->
                builder.set(DataComponents.ITEM_NAME, Component.translatable("item." + NookTech.MODID + "." + name))));
    }

    /**
     * Two worn electrodes are not welded into one at an anvil: an electrode's durability counts the electrolyses it has
     * left, and wears out by design (DECISIONS). Nookworks' Repair Box skips them by #nookworks:not_repairable, the
     * crafting grid and the grindstone by their properties (TecItems); the anvil asks no one, so it is told here.
     */
    @SubscribeEvent
    static void noWeldedElectrodes(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        if (Electrode.of(left) != null && left.isDamageableItem() && event.getRight().is(left.getItem())) {
            event.setCanceled(true);
        }
    }

    private UpgradeEvents() {}
}

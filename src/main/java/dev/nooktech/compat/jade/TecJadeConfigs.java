package dev.nooktech.compat.jade;

import java.util.List;

import dev.nooktech.NookTech;
import net.minecraft.resources.Identifier;

/**
 * The switches the add-on's Jade plugin adds to Jade's settings. Jade wants a name for each, under
 * {@code config.jade.plugin_<namespace>.<path>}, and in a development game refuses to finish loading resources without
 * one; kept apart from the plugin, which loads only with Jade, so a test can check every one is named (as Nookworks'
 * JadeConfigs).
 */
public final class TecJadeConfigs {
    /** A battery's face under the crosshair: what it does. */
    public static final Identifier BATTERY_FACE = NookTech.id("battery_face");
    /** A gondola looked at: how to ride it, open its cargo and take it down (the click rules, 2026-11-05). */
    public static final Identifier GONDOLA = NookTech.id("gondola");
    /** A Hand Truck looked at: what it carries, how full, and how it is used. */
    public static final Identifier HAND_TRUCK = NookTech.id("hand_truck");
    /** A Storage Cable looked at: whether its network reaches a Storage Terminal, and how many containers it joins. */
    public static final Identifier STORAGE_CABLE = NookTech.id("storage_cable");
    /** The tanks of the add-on's machines, told to Jade by name (machine.TankReadout): no switch of its own, Jade's liquids' one. */
    public static final Identifier TANKS = NookTech.id("tanks");
    public static final List<Identifier> ALL = List.of(BATTERY_FACE, GONDOLA, HAND_TRUCK, STORAGE_CABLE);

    public static String translationKey(Identifier id) {
        return "config.jade.plugin_" + id.getNamespace() + "." + id.getPath();
    }

    private TecJadeConfigs() {}
}

package dev.nooktech;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.nooktech.client.settings.SettingsModel.Entry;
import dev.nooktech.client.settings.SettingsModel.Group;
import dev.nooktech.client.settings.SettingsModel.Header;
import dev.nooktech.client.settings.SettingsModel.Opt;
import dev.nooktech.client.settings.SettingsModel.Scope;
import dev.nooktech.client.settings.SettingsModel.Unit;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Every setting of the add-on's three files in the groups its settings screen shows them in (client/settings): by what
 * they are about, not by the file they are kept in, as Nookworks' does - a switch first, what else that thing has to set
 * right under it. A GameTest keeps it whole: a new part's switch forgotten here fails it.
 */
public final class TecSettings {
    private static final String KEY = "nooktech.configuration.";

    /**
     * The groups, in the order shown: a part's switch two abreast with its thing's picture, and under a heading what else
     * there is to set about one of them.
     */
    public static List<Group> groups() {
        return List.of(
                group("steel", TecParts.STEELWORKS, parts(TecParts.STEELWORKS, TecParts.COAL_TAR, TecParts.CENTRIFUGE, TecParts.FINE_GLASS,
                        TecParts.HEAVY_HAMMER)),
                group("power", TecParts.BATTERIES, parts(TecParts.WIRING, TecParts.BATTERIES, TecParts.SOLAR_TROUGH, TecParts.POWER_METER)),
                group("carrying", TecParts.CONVEYOR, parts(TecParts.CONVEYOR, TecParts.SHAFTS, TecParts.LONG_HOPPER, TecParts.ROPEWAY, TecParts.ZIPLINE,
                        TecParts.COORDINATE_TRANSPORTER, TecParts.PACKING),
                        head(TecParts.CONVEYOR), world(TecServerConfig.LONGEST_RUN, Unit.BLOCKS)),
                group("storage", TecParts.STORAGE, parts(TecParts.STORAGE, TecParts.MOB_DATA_BANK, TecParts.MONITOR, TecParts.SHORT_RANGE_MAGNET_CHEST),
                        head(TecParts.STORAGE), new Opt(TecClientConfig.STORAGE_HINTS, TecClientConfig.SPEC, Scope.CLIENT, null, Unit.PLAIN)),
                group("machines", TecParts.ELECTRIC_SIFTER, parts(TecParts.MACHINE_UPGRADES, TecParts.ELECTRIC_SIFTER, TecParts.WIRE_DRAWER,
                        TecParts.AUTO_CRAFTER, TecParts.AUTO_BREWER, TecParts.ENCHANTER, TecParts.ENCHANTMENT_EXTRACTOR, TecParts.WORKSTATIONS,
                        TecParts.WOODCUTTER, TecParts.PUMPKIN_CARVER, TecParts.FISHING_MACHINE, TecParts.FEEDER)),
                group("land", TecParts.QUARRY, parts(TecParts.QUARRY, TecParts.LARGE_QUARRY, TecParts.BLOCK_BREAKER, TecParts.BLOCK_PLACER,
                        TecParts.BULKHEAD, TecParts.CHUNK_LOADER),
                        head(TecParts.CHUNK_LOADER), world(TecServerConfig.CHUNKS_PER_PLAYER, Unit.PLAIN), world(TecServerConfig.OWNER_ONLINE, Unit.PLAIN),
                        world(TecServerConfig.ENERGY_PER_CHUNK, Unit.PLAIN)));
    }

    private static Group group(String id, String part, List<Entry> parts, Entry... more) {
        parts.addAll(List.of(more));
        return new Group(id, picture(part), parts, true);
    }

    private static List<Entry> parts(String... names) {
        List<Entry> opts = new ArrayList<>();
        for (String part : names) {
            opts.add(new Opt(TecStartupConfig.setting(part), TecStartupConfig.SPEC, Scope.STARTUP, picture(part), Unit.PLAIN));
        }
        return opts;
    }

    private static Entry head(String part) {
        return new Header(KEY + TecStartupConfig.settingKeys().get(part), picture(part));
    }

    private static Entry world(ModConfigSpec.ConfigValue<?> value, Unit unit) {
        return new Opt(value, TecServerConfig.SPEC, Scope.WORLD, null, unit);
    }

    /** The id of a part's first thing. */
    private static String picture(String part) {
        return BuiltInRegistries.ITEM.getKey(TecParts.items(part).getFirst()).toString();
    }

    /** The part {@code opt} is the start-up switch of, or null. */
    public static @Nullable String partOf(Opt opt) {
        for (String part : TecParts.names()) {
            if (TecStartupConfig.setting(part) == opt.value()) {
                return part;
            }
        }
        return null;
    }

    /**
     * What else goes with {@code part} switched off: the things of the other parts that can be had with the switches as
     * {@code on} has them and not without it, being made of its things ({@link TecParts#partsUnder}).
     */
    public static List<Item> goesWith(String part, Predicate<String> on) {
        List<Item> lost = new ArrayList<>();
        for (String other : TecParts.names()) {
            if (other.equals(part) || !on.test(other)) {
                continue;
            }
            for (Item item : TecParts.items(other)) {
                if (!lost.contains(item) && !TecParts.partsOf(item).contains(part) && had(item, on) && !had(item, p -> !p.equals(part) && on.test(p))) {
                    lost.add(item);
                }
            }
        }
        return lost;
    }

    private static boolean had(Item item, Predicate<String> on) {
        return TecParts.partsUnder(item).stream().allMatch(clause -> clause.stream().anyMatch(on));
    }

    private TecSettings() {}
}

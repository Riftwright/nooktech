package dev.nooktech.compat.recipes;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.client.UpgradeScreenParts;
import dev.nooktech.client.UpgradeTooltips;
import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.Electrode;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.feature.Features;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * What makes Nookworks' machines (and the add-on's) work faster: each speed gear and what it fits, each electrode in the
 * Electrolytic Cell, the heat machines' power setting - with what each does to pace and power, and to what a job costs,
 * from the data maps the server plays with. A gear has a page for each kind of thing it does - the machines it paces,
 * the generators it makes more of, the Motor it turns faster, the Long Hopper intake, the Chunk Loader - so each page's
 * words are its machines' own, and a machine looked up shows what each gear does in it. The machines stand eight to a
 * row, on two rows when there are more; the words under them. Nookworks' things are listed with upgrades on and while
 * Nookworks has them; the add-on's own each while its part is on, whatever that switch says.
 * What the page shows is said here, for every recipe viewer (JEI's UpgradeCategory, REI's ReiUpgrade).
 */
public final class UpgradePages {
    public static final Identifier ID = NookTech.id("upgrades");
    public static final int WIDTH = 172;
    public static final int HEIGHT = 72;
    /**
     * The page's height where a viewer draws its words whole and has no way to fold them (REI): three rows of machines -
     * the gears' are seventeen - and three lines under them. JEI's page, {@link #HEIGHT}, cuts what does not fit and shows
     * it whole on hover.
     */
    public static final int TALL = 90;
    /** Where the machines start, after the part's slot, and how many stand in a row. */
    public static final int MACHINES_X = 24;
    public static final int PER_ROW = 8;

    /** {@code part} (a gear or an electrode; empty for the power setting) fitted to any of {@code machines}. */
    public record Recipe(ItemStack part, List<ItemStack> machines, List<Component> lines) {
        /** The rows its machines take. */
        public int rows() {
            return Math.max(1, (this.machines.size() + PER_ROW - 1) / PER_ROW);
        }

        /** Where its {@code i}-th machine stands. */
        public int machineX(int i) {
            return (this.part.isEmpty() ? 1 : MACHINES_X) + i % PER_ROW * 18;
        }

        public int machineY(int i) {
            return 1 + i / PER_ROW * 18;
        }

        /** How far down its words begin, under its machines. */
        public int textY() {
            return 4 + this.rows() * 18;
        }
    }

    public static Component title() {
        return Component.translatable("jei.nooktech.upgrades");
    }

    public static ItemLike icon() {
        return ModItems.GOLD_SORTER_GEAR.get();
    }

    public static List<Recipe> recipes() {
        List<Recipe> recipes = new ArrayList<>();
        boolean nookworks = TecStartupConfig.machineUpgrades();
        List<ItemStack> paced = nookworks ? stacks(ModItems.CRUSHER, ModRecycling.COMPRESSOR_ITEM, ModRecycling.RECYCLER_ITEM,
                ModItems.STIRRING_TANK, ModItems.STONE_MAKER, ModItems.PRINTING_PRESS, ModItems.PLANTER, ModItems.WATER_PUMP) : new ArrayList<>();
        Upgrades.addOnGearMachines().forEach(machine -> paced.add(new ItemStack(machine)));
        List<ItemStack> generators = nookworks ? stacks(ModItems.GENERATOR, ModItems.DIESEL_GENERATOR) : List.of();
        List<ItemStack> motor = nookworks ? stacks(ModOil.MOTOR_ITEM) : List.of();
        List<ItemStack> hopper = TecParts.enabled(TecParts.LONG_HOPPER) ? List.of(new ItemStack(TecItems.LONG_HOPPER.get())) : List.of();
        List<ItemStack> loader = TecParts.enabled(TecParts.CHUNK_LOADER) ? List.of(new ItemStack(TecItems.CHUNK_LOADER.get())) : List.of();
        for (Supplier<? extends ItemLike> item : List.of(ModItems.GOLD_SORTER_GEAR, ModItems.DIAMOND_SORTER_GEAR, ModItems.NETHERITE_SORTER_GEAR,
                ModItems.VELARIUM_SORTER_GEAR)) {
            ItemStack stack = new ItemStack(item.get());
            SpeedGear gear = SpeedGear.of(stack);
            if (gear == null) {
                continue;
            }
            Component speed = UpgradeScreenParts.times(gear.speed());
            Component energy = UpgradeScreenParts.times(gear.energy());
            add(recipes, stack, paced, Component.translatable("tooltip.nooktech.speed_gear.machine", speed, energy)
                    .append(UpgradeTooltips.perJob(gear.speed(), gear.energy())));
            add(recipes, stack, generators, Component.translatable("tooltip.nooktech.speed_gear.generator", speed,
                    UpgradeScreenParts.times(Upgrades.generatorFuel(gear.speed()))));
            add(recipes, stack, motor, UpgradeTooltips.motorLine(gear));
            add(recipes, stack, hopper, Component.translatable("tooltip.nooktech.speed_gear.hopper", UpgradeTooltips.hopperPace(gear)));
            add(recipes, stack, loader, Component.translatable("tooltip.nooktech.speed_gear.chunk_loader",
                    dev.nooktech.chunk.ChunkLoaderBlockEntity.reachOf(gear) * 2 + 1));
        }
        List<ItemStack> heated = nookworks ? stacks(ModItems.ELECTRIC_FURNACE, ModItems.RETORT, ModItems.DISTILLER) : new ArrayList<>();
        Upgrades.addOnPowerMachines().forEach(machine -> heated.add(new ItemStack(machine)));
        if (!heated.isEmpty()) {
            int top = Upgrades.POWER_SPEED.length - 1;
            recipes.add(new Recipe(ItemStack.EMPTY, heated, List.of(
                    Component.translatable("jei.nooktech.upgrade.power", Upgrades.POWER_SPEED.length),
                    Component.translatable("jei.nooktech.upgrade.power.range", UpgradeScreenParts.times(Upgrades.POWER_SPEED[top]),
                            UpgradeScreenParts.times(Upgrades.POWER_ENERGY[top])).append(UpgradeTooltips.perJob(Upgrades.POWER_SPEED[top],
                            Upgrades.POWER_ENERGY[top])).withStyle(ChatFormatting.DARK_GRAY))));
        }
        if (!nookworks) {
            return recipes;
        }
        List<ItemStack> cell = stacks(ModItems.ELECTROLYTIC_CELL);
        if (cell.isEmpty()) {
            return recipes;
        }
        for (Supplier<? extends ItemLike> item : List.of(TecItems.IRON_ELECTRODE, TecItems.GRAPHITE_ELECTRODE, TecItems.DIAMOND_ELECTRODE,
                TecItems.VELARIUM_ELECTRODE)) {
            ItemStack stack = new ItemStack(item.get());
            Electrode electrode = Electrode.of(stack);
            if (electrode != null) {
                recipes.add(new Recipe(stack, cell, List.of(
                        Component.translatable("gui.nooktech.power.tooltip", UpgradeScreenParts.times(electrode.speed()),
                                UpgradeScreenParts.times(electrode.energy())).append(UpgradeTooltips.perJob(electrode.speed(), electrode.energy())),
                        (stack.isDamageableItem() ? Component.translatable("jei.nooktech.upgrade.life", stack.getMaxDamage())
                                : Component.translatable("tooltip.nooktech.electrode.lasting")).withStyle(ChatFormatting.DARK_GRAY))));
            }
        }
        return recipes;
    }

    /** A page of {@code part} in {@code machines}, saying {@code lines}; none when nothing of that kind is to be had. */
    private static void add(List<Recipe> recipes, ItemStack part, List<ItemStack> machines, Component... lines) {
        if (!machines.isEmpty()) {
            recipes.add(new Recipe(part, machines, List.of(lines)));
        }
    }

    /** Nookworks' {@code items}, each while Nookworks has its part on (a pack may switch its recycling or generators off). */
    @SafeVarargs
    private static List<ItemStack> stacks(Supplier<? extends ItemLike>... items) {
        List<ItemStack> list = new ArrayList<>();
        for (Supplier<? extends ItemLike> item : items) {
            ItemStack stack = new ItemStack(item.get());
            if (Features.enabled(stack)) {
                list.add(stack);
            }
        }
        return list;
    }

    private UpgradePages() {}
}

package dev.nooktech.client;

import java.util.List;

import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.farm.FeederBlockEntity;
import dev.nooktech.fishing.FishingMachineBlockEntity;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nookworks.block.entity.SifterBlockEntity;
import dev.nookworks.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.RecipePropertySet;

/**
 * What an empty slot of one of the add-on's machines shows, faded, to say what goes in it - as Nookworks' MachineHints
 * does on its own screens: the one thing a slot takes (the mesh, the rod, lapis, a water bottle, a speed gear), or for a
 * slot many things fit, each of them in turn, a second apiece. Hovered, the screen says it in words too.
 */
final class TecHints {
    /** Things the Enchanter enchants: a book, a tool, armour. */
    private static final List<Item> ENCHANTABLE = List.of(Items.BOOK, Items.DIAMOND_PICKAXE, Items.IRON_CHESTPLATE);
    /**
     * Brewing's usual ingredients by the place they are put in, from the bottom up as the brewer uses them (those the
     * client's synced brewing recipes take shown): the wart that makes an awkward potion; what gives it its effect; what
     * makes it last, stronger or turns it; what makes it a splash or a lingering one. Each place shows its own in turn, so
     * the column teaches the order rather than four of the same.
     */
    private static final List<List<Item>> INGREDIENTS = List.of(
            List.of(Items.NETHER_WART),
            List.of(Items.SUGAR, Items.BLAZE_POWDER, Items.GLISTERING_MELON_SLICE, Items.MAGMA_CREAM, Items.GOLDEN_CARROT, Items.GHAST_TEAR,
                    Items.RABBIT_FOOT, Items.SPIDER_EYE, Items.PHANTOM_MEMBRANE, Items.PUFFERFISH),
            List.of(Items.REDSTONE, Items.GLOWSTONE_DUST, Items.FERMENTED_SPIDER_EYE),
            List.of(Items.GUNPOWDER, Items.DRAGON_BREATH));
    /** What the farm animals eat most. */
    private static final List<Item> FEED = List.of(Items.WHEAT, Items.CARROT, Items.WHEAT_SEEDS);
    /** What the Electric Sifter sifts most: the common blocks of Nookworks' sifting tables. */
    private static final List<Item> SIFTED = List.of(Items.GRAVEL, Items.SAND, Items.DIRT, Items.SOUL_SAND);
    /** What the Coke Oven bakes: coal, or a block of it as nine. */
    private static final List<Item> COAL = List.of(Items.COAL, Items.COAL_BLOCK);
    /** What the Wire Drawer draws: the add-on's own drawings. */
    private static final List<Item> INGOTS = List.of(Items.COPPER_INGOT, Items.IRON_INGOT);
    /** What the Block Placer sets down: blocks, and a sapling. */
    private static final List<Item> BLOCKS = List.of(Items.COBBLESTONE, Items.OAK_LOG, Items.OAK_SAPLING);

    static ItemStack hint(TecLayout layout, int slot, TecMachineMenu menu) {
        if (layout == TecLayout.ELECTRIC_SIFTER) {
            return switch (slot) {
                case ElectricSifterBlockEntity.INPUT -> sifted();
                case ElectricSifterBlockEntity.MESH -> new ItemStack(ModItems.BRASS_MESH.get());
                case ElectricSifterBlockEntity.GEAR -> gear();
                default -> ItemStack.EMPTY;
            };
        }
        if (layout == TecLayout.FISHING_MACHINE) {
            return slot == FishingMachineBlockEntity.ROD ? new ItemStack(Items.FISHING_ROD) : ItemStack.EMPTY;
        }
        if (layout == TecLayout.AUTO_BREWER) {
            return slot < AutoBrewerBlockEntity.BOTTLES ? PotionContents.createItemStack(Items.POTION, Potions.WATER)
                    : slot < AutoBrewerBlockEntity.SLOTS ? ingredient(slot - AutoBrewerBlockEntity.INGREDIENT) : ItemStack.EMPTY;
        }
        if (layout == TecLayout.ENCHANTER) {
            return slot == EnchanterBlockEntity.INPUT ? turn(ENCHANTABLE)
                    : slot == EnchanterBlockEntity.LAPIS ? new ItemStack(Items.LAPIS_LAZULI) : ItemStack.EMPTY;
        }
        if (layout == TecLayout.ENCHANTMENT_EXTRACTOR) {
            return slot == EnchantmentExtractorBlockEntity.INPUT ? new ItemStack(Items.ENCHANTED_BOOK)
                    : slot == EnchantmentExtractorBlockEntity.BOOKS ? new ItemStack(Items.BOOK) : ItemStack.EMPTY;
        }
        if (layout == TecLayout.FEEDER) {
            // one faded feed in the first slot while the trough is empty, not the same one in all nine
            for (int i = 0; i < FeederBlockEntity.SLOTS; i++) {
                if (menu.slots.get(i).hasItem()) {
                    return ItemStack.EMPTY;
                }
            }
            return slot == 0 ? turn(FEED) : ItemStack.EMPTY;
        }
        if (layout == TecLayout.BLOCK_PLACER) {
            // one faded block in the first slot while it is empty, as the Feeder's
            for (int i = 0; i < menu.layout().slotCount(); i++) {
                if (menu.slots.get(i).hasItem()) {
                    return ItemStack.EMPTY;
                }
            }
            return slot == 0 ? turn(BLOCKS) : ItemStack.EMPTY;
        }
        if (layout == TecLayout.WIRE_DRAWER) {
            return slot == WireDrawerBlockEntity.INPUT ? turn(INGOTS) : slot == WireDrawerBlockEntity.GEAR ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.BALER) {
            // the Iron Wire that ties its bales
            return slot == dev.nooktech.packing.BalerBlockEntity.WIRE ? new ItemStack(dev.nooktech.registry.TecItems.IRON_WIRE.get()) : ItemStack.EMPTY;
        }
        if (layout == TecLayout.CENTRIFUGE) {
            // what it spins, each in turn: the steelworks' slag, Nookworks' crushed gravels, scrap, crude salt and oil cake -
            // those it takes now (Spin#shown, as JEI shows them): one whose part is off was shown faded, and refused (the
            // self-check of 2026-11-28)
            return slot == dev.nooktech.centrifuge.CentrifugeBlockEntity.INPUT
                    ? turn(dev.nooktech.centrifuge.Spin.shown().stream().map(dev.nooktech.centrifuge.Spin::input).toList())
                    : slot == dev.nooktech.centrifuge.CentrifugeBlockEntity.GEAR ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.PUMPKIN_CARVER) {
            return slot == dev.nooktech.carving.PumpkinCarverBlockEntity.INPUT ? new ItemStack(Items.PUMPKIN)
                    : slot == dev.nooktech.carving.PumpkinCarverBlockEntity.GEAR ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.QUARRY) {
            // its two units in turn, those to be had: with the steelworks off there are none
            List<Item> units = java.util.stream.Stream.<Item>of(dev.nooktech.registry.TecItems.CUTTING_UNIT.get(),
                    dev.nooktech.registry.TecItems.ORE_DRESSING_UNIT.get()).filter(dev.nooktech.TecParts::enabled).toList();
            return slot == dev.nooktech.quarry.QuarryBlockEntity.UNIT ? turn(units)
                    : slot == dev.nooktech.quarry.QuarryBlockEntity.GEAR ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.CHUNK_LOADER) {
            return slot == dev.nooktech.chunk.ChunkLoaderBlockEntity.GEAR ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.POWERED_SMITHING_TABLE) {
            // its template, piece and material are shown by its own screen (PoweredSmithingScreen#hint)
            return slot == dev.nooktech.smithing.PoweredSmithingTableBlockEntity.GEAR ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.POWERED_LOOM) {
            // its banner, dyes and pattern item are shown by its own screen (PoweredLoomScreen#hint)
            return slot == dev.nooktech.loom.PoweredLoomBlockEntity.GEAR ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.WOODCUTTER) {
            // its wood and what it makes are shown by its own screen, by what it is set to (WoodcutterScreen#hint)
            return slot == dev.nooktech.woodcutting.WoodcutterBlockEntity.GEAR ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.COKE_OVEN) {
            return slot == dev.nooktech.steel.CokeOvenBlockEntity.INPUT ? turn(COAL) : ItemStack.EMPTY;
        }
        if (layout == TecLayout.BLAST_FURNACE) {
            return switch (slot) {
                // raw iron, a block of it as nine, sinter or iron pellets
                case dev.nooktech.steel.BlastFurnaceBlockEntity.ORE -> turn(java.util.List.of(Items.RAW_IRON, Items.RAW_IRON_BLOCK,
                        dev.nooktech.registry.TecItems.SINTER.get(), dev.nooktech.registry.TecItems.IRON_PELLETS.get()));
                case dev.nooktech.steel.BlastFurnaceBlockEntity.COKE -> new ItemStack(dev.nooktech.registry.TecItems.COKE.get());
                case dev.nooktech.steel.BlastFurnaceBlockEntity.FLUX -> new ItemStack(dev.nooktech.registry.TecItems.LIMESTONE_LUMP.get());
                default -> ItemStack.EMPTY;
            };
        }
        if (layout == TecLayout.SINTER_MACHINE) {
            return slot == 0 ? new ItemStack(dev.nooktech.registry.TecItems.IRON_DUST.get())
                    : slot == 1 ? new ItemStack(dev.nooktech.registry.TecItems.LIMESTONE_POWDER.get())
                    : slot == dev.nooktech.steel.SinterMachineBlockEntity.BREEZE ? new ItemStack(dev.nooktech.registry.TecItems.COKE_BREEZE.get())
                    : ItemStack.EMPTY;
        }
        if (layout == TecLayout.LIME_KILN) {
            return slot == dev.nooktech.steel.LimeKilnBlockEntity.LIMESTONE ? new ItemStack(dev.nooktech.registry.TecItems.LIMESTONE_LUMP.get())
                    : ItemStack.EMPTY;
        }
        if (layout == TecLayout.CONVERTER) {
            return slot == 0 ? new ItemStack(dev.nooktech.registry.TecItems.PIG_IRON.get()) : slot == 3 ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.WATER_PUMP) {
            return slot == 0 ? gear() : ItemStack.EMPTY;
        }
        if (layout == TecLayout.ARC_FURNACE) {
            return slot == 0 ? new ItemStack(dev.nookworks.registry.ModRecycling.SCRAP.get())
                    : slot == 1 ? new ItemStack(dev.nooktech.registry.TecItems.GRAPHITE_ELECTRODE.get()) : ItemStack.EMPTY;
        }
        if (layout == TecLayout.AUTO_CRAFTER && menu instanceof AutoCrafterMenu crafter) {
            // each cell's stock shows the cell's item; its output what the pattern makes
            return slot < AutoCrafterBlockEntity.STOCK ? crafter.cell(slot).copyWithCount(1)
                    : slot == AutoCrafterBlockEntity.OUTPUT ? crafter.made().copy() : slot == AutoCrafterBlockEntity.GEAR ? gear() : ItemStack.EMPTY;
        }
        return ItemStack.EMPTY;
    }

    /** The sifter's usual blocks Nookworks still sifts (a datapack may take one off its list), in turn. */
    private static ItemStack sifted() {
        List<Item> taken = SIFTED.stream().filter(item -> new ItemStack(item).is(SifterBlockEntity.SIFTABLE)).toList();
        return turn(taken.isEmpty() ? SIFTED.subList(0, 1) : taken);
    }

    /** The speed gear's fitting: the first of them. */
    private static ItemStack gear() {
        return new ItemStack(ModItems.GOLD_SORTER_GEAR.get());
    }

    /**
     * The usual ingredients of brewer place {@code place} (0 the bottom) the client's recipes take, in turn (a datapack
     * that drops one, drops it here; one that drops them all leaves the place's first).
     */
    private static ItemStack ingredient(int place) {
        List<Item> usual = INGREDIENTS.get(Math.clamp(place, 0, INGREDIENTS.size() - 1));
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return new ItemStack(usual.getFirst());
        }
        RecipePropertySet reagents = level.recipeAccess().propertySet(RecipePropertySet.BREWING_REAGENTS);
        List<Item> taken = usual.stream().filter(item -> reagents.test(new ItemStack(item))).toList();
        return taken.isEmpty() ? new ItemStack(usual.getFirst()) : turn(taken);
    }

    private static ItemStack turn(List<Item> items) {
        return items.isEmpty() ? ItemStack.EMPTY : new ItemStack(items.get((int) (System.currentTimeMillis() / 1_000 % items.size())));
    }

    private TecHints() {}
}

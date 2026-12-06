package dev.nooktech.machine;

import org.jspecify.annotations.Nullable;

import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.farm.FeederBlockEntity;
import dev.nooktech.fishing.FishingMachineBlockEntity;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeAccess;

/**
 * What each slot of the add-on's machines takes, as far as both sides can know it. Each machine's canPlaceItem asks its
 * own rule here (the server adds what only it knows: the sifting tables), and the screen's stand-in for the machine on
 * the client asks the same, so a shift-click, a click or a drag lands where the server will put it - not somewhere the
 * next sync takes it back from, the item jumping (Nookworks' MachineMenu.clientSlots, for the same reason). The client's
 * rule is never stricter than the server's.
 */
public final class SlotRules {
    /**
     * Whether slot {@code slot} of a machine laid out as {@code layout} takes {@code stack}, {@code held} being in it
     * now; {@code recipes} the side's own (the client's are synced), or null where there are none to ask.
     */
    public static boolean takes(TecLayout layout, int slot, ItemStack stack, ItemStack held, @Nullable RecipeAccess recipes) {
        if (layout == TecLayout.ELECTRIC_SIFTER) {
            return ElectricSifterBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.FISHING_MACHINE) {
            return FishingMachineBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.AUTO_BREWER) {
            return AutoBrewerBlockEntity.takes(slot, stack, held, recipes, 0);
        }
        if (layout == TecLayout.ENCHANTER) {
            return EnchanterBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.ENCHANTMENT_EXTRACTOR) {
            return EnchantmentExtractorBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.FEEDER) {
            return FeederBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.WIRE_DRAWER) {
            return WireDrawerBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.PUMPKIN_CARVER) {
            return dev.nooktech.carving.PumpkinCarverBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.CENTRIFUGE) {
            return dev.nooktech.centrifuge.CentrifugeBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.POWERED_SMITHING_TABLE) {
            return dev.nooktech.smithing.PoweredSmithingTableBlockEntity.takes(slot, stack, recipes);
        }
        if (layout == TecLayout.POWERED_LOOM) {
            // with no design known, a plain white banner, a pattern item and its gear: its own screen's stand-in knows the
            // design (PoweredLoomMenu#client)
            return dev.nooktech.loom.PoweredLoomBlockEntity.takes(slot, stack, dev.nooktech.loom.BannerDesign.EMPTY);
        }
        if (layout == TecLayout.TAPE_DECK) {
            return slot == dev.nooktech.deck.TapeDeckBlockEntity.DISC && stack.has(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE);
        }
        if (layout == TecLayout.WOODCUTTER) {
            // as it comes - logs stripped, planks into slabs: any log or planks - and its gear; its own screen's stand-in
            // knows what it is set to (WoodcutterMenu#client)
            return slot == dev.nooktech.woodcutting.WoodcutterBlockEntity.GEAR ? dev.nooktech.upgrade.SpeedGear.of(stack) != null
                    : slot == dev.nooktech.woodcutting.WoodcutterBlockEntity.INPUT && dev.nooktech.woodcutting.Woodcutting.Side.of(stack.getItem()) != null;
        }
        if (layout == TecLayout.AUTO_CRAFTER) {
            // with no pattern known, only its gear: its own screen's stand-in knows the pattern (AutoCrafterMenu#client)
            return AutoCrafterBlockEntity.takes(slot, stack, NO_PATTERN);
        }
        if (layout == TecLayout.CHUNK_LOADER) {
            return dev.nooktech.chunk.ChunkLoaderBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.QUARRY) {
            // its books' clashes are the machine's to say (its own screen's stand-in knows them: QuarryMenu#client)
            return slot < QuarryBlockEntity.BOOKS && QuarryBlockEntity.takes(stack);
        }
        if (layout == TecLayout.BLOCK_PLACER) {
            return BlockPlacerBlockEntity.takes(stack);
        }
        if (layout == TecLayout.COKE_OVEN) {
            return dev.nooktech.steel.CokeOvenBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.BLAST_FURNACE) {
            return dev.nooktech.steel.BlastFurnaceBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.SINTER_MACHINE) {
            return dev.nooktech.steel.SinterMachineBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.LIME_KILN) {
            return dev.nooktech.steel.LimeKilnBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.CONVERTER) {
            return dev.nooktech.steel.ConverterBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.ARC_FURNACE) {
            return dev.nooktech.steel.ArcFurnaceBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.DYE_WORKS) {
            return dev.nooktech.dye.DyeWorksBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.ROPEWAY_STATION) {
            // anything goes as cargo; what it received only comes out
            return slot < dev.nooktech.ropeway.RopewayStationBlockEntity.SEND;
        }
        if (layout == TecLayout.BALER) {
            return dev.nooktech.packing.BalerBlockEntity.takes(slot, stack);
        }
        if (layout == TecLayout.WATER_PUMP) {
            // its one slot the gear's fitting (upgrade.UpgradeContainer, on Nookworks' pump)
            return slot == 0 && dev.nooktech.upgrade.Upgrades.fits(dev.nooktech.upgrade.Upgrades.Kind.GEAR, stack);
        }
        return false;
    }

    private static final Container NO_PATTERN = new SimpleContainer(AutoCrafterBlockEntity.STOCK);

    private SlotRules() {}
}

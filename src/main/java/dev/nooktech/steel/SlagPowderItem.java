package dev.nooktech.steel;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.OptionalDispenseItemBehavior;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Slag Powder (スラグ粉): Slag ground in Nookworks' Crusher - the lime and silica in it are what slag fertilizer (Thomas
 * meal) is sold for - used on a crop, a sapling or grass exactly as bone meal is, by hand or from a dispenser (the user,
 * 2026-11-03: 骨粉として使える肥料). Bone meal's own item, so whatever grows by bone meal grows by it, NeoForge's event
 * with it.
 */
public class SlagPowderItem extends BoneMealItem {
    public SlagPowderItem(Properties properties) {
        super(properties);
    }

    /** A dispenser's, as vanilla's bone meal's: grows what is before it, or fails (its click) with nothing to grow. */
    @EventBusSubscriber(modid = NookTech.MODID)
    static final class Dispensing {
        @SubscribeEvent
        static void setup(FMLCommonSetupEvent event) {
            event.enqueueWork(() -> DispenserBlock.registerBehavior(TecItems.SLAG_POWDER.get(), new OptionalDispenseItemBehavior() {
                @Override
                protected ItemStack execute(BlockSource source, ItemStack dispensed) {
                    this.setSuccess(true);
                    Level level = source.level();
                    BlockPos target = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
                    if (!BoneMealItem.growCrop(dispensed, level, target) && !BoneMealItem.growWaterPlant(dispensed, level, target, null)) {
                        this.setSuccess(false);
                    } else if (!level.isClientSide()) {
                        level.levelEvent(1505, target, 15);
                    }
                    return dispensed;
                }
            }));
        }

        private Dispensing() {}
    }
}

package dev.nooktech.client;

import java.util.List;
import java.util.Set;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.sifter.ElectricSifterBlock;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * The fines falling down the Electric Sifter's front and heaped in the pan at its foot (tint index 0: tools/gen_models.py's
 * electric_sifter_fines, a part there while the tray holds something or it runs), in the colour of what is heaped on its
 * tray ({@link ElectricSifterBlock#finesColour}, from its HEAP alone, as vanilla tints redstone wire by its power; a
 * sifter running its last block, its tray already bare, keeps gravel's). Drawn in gravel's greys, the chute showed
 * gravel under red sand.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class SifterTint {
    @SubscribeEvent
    static void blocks(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return ElectricSifterBlock.finesColour(state);
            }

            @Override
            public Set<Property<?>> relevantProperties() {
                return Set.of(ElectricSifterBlock.HEAP);
            }

            // The bits a broken or walked-on one throws are its casing's and take no tint (the r25 check of
            // 2026-11-28: they came out in the fines' colour).
            @Override
            public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return -1;
            }
        }), TecBlocks.ELECTRIC_SIFTER.get());
    }

    private SifterTint() {}
}

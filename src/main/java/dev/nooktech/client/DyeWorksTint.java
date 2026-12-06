package dev.nooktech.client;

import java.util.List;
import java.util.Set;

import dev.nooktech.NookTech;
import dev.nooktech.dye.Dye;
import dev.nooktech.dye.DyeWorksBlock;
import dev.nooktech.registry.TecBlocks;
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
 * The liquor in the Dye Works' sight glass (tint index 0: tools/gen_models_dye.py's dye_works_liquor, a part there while
 * it makes a dye), in the colour of the dye in work ({@link DyeWorksBlock#LIQUOR}), as vanilla tints a cauldron's water
 * by its biome: the liquor drawn once in greys, the colour the dye's own.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class DyeWorksTint {
    @SubscribeEvent
    static void blocks(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                Dye dye = state.getValue(DyeWorksBlock.LIQUOR).dye();
                return dye == null ? 0xFFFFFFFF : dye.rgb();
            }

            @Override
            public Set<Property<?>> relevantProperties() {
                return Set.of(DyeWorksBlock.LIQUOR);
            }

            // The bits a broken or walked-on one throws are its casing's and take no tint (the r25 check of
            // 2026-11-28: they came out in the dye's colour).
            @Override
            public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return -1;
            }
        }), TecBlocks.DYE_WORKS.get());
    }

    private DyeWorksTint() {}
}

package dev.nooktech.client;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.registry.TecBlocks;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * The brew in each bottle on the Auto Brewer's lid, in the colour of what is in that place (tint index i is bottle place
 * i: tools/gen_models.py's auto_brewer), as its block entity tells the client ({@link AutoBrewerBlockEntity#bottleColour});
 * water's blue where nothing is known yet. The sight tube on its sides shows place 0's brew the same way, while a bottle
 * stands there, and each bottle behind its front's glass its own place's (the overlays come with that place's bottle).
 * Drawn rose, blue and green whatever was in them, water bottles and a batch of Night Vision showed three brews.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class AutoBrewerTint {
    @SubscribeEvent
    static void blocks(RegisterColorHandlersEvent.BlockTintSources event) {
        List<BlockTintSource> places = new ArrayList<>();
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            int place = i;
            places.add(new BlockTintSource() {
                @Override
                public int color(BlockState state) {
                    return AutoBrewerBlockEntity.WATER_COLOUR;
                }

                @Override
                public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                    return level.getBlockEntity(pos) instanceof AutoBrewerBlockEntity brewer
                            ? brewer.bottleColour(place) : AutoBrewerBlockEntity.WATER_COLOUR;
                }

                // The bits a broken or walked-on one throws are its casing's and take no tint (the r25 check of
                // 2026-11-28: they came out in the first bottle's brew, as Nookworks' Sight Glass's took its water's).
                @Override
                public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                    return -1;
                }
            });
        }
        event.register(places, TecBlocks.AUTO_BREWER.get());
    }

    private AutoBrewerTint() {}
}

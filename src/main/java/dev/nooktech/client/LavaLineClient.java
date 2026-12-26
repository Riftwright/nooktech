package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.lava.LavaPipeBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.client.render.PipePullRenderer;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The Lava Pipe's arm set to pull, drawn as Nookworks draws its own pipes' (its PipePullRenderer, handed the Lava Pipe's
 * flange): a steel flange against the block it draws from.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class LavaLineClient {
    static final StandaloneModelKey<BlockStateModelPart> PULL_FLANGE = new StandaloneModelKey<>(LavaPipeBlock.PULL_FLANGE::toString);

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(PULL_FLANGE, SimpleUnbakedStandaloneModel.simpleModelWrapper(LavaPipeBlock.PULL_FLANGE));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, renderers -> TecRenderers.blockEntity(renderers,
                TecBlockEntities.LAVA_PIPE.get(), context -> new PipePullRenderer<>(context, PULL_FLANGE)));
    }

    private LavaLineClient() {}
}

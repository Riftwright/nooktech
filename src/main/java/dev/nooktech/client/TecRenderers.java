package dev.nooktech.client;

import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Putting a renderer of the add-on's in vanilla's client registries of them, where 26.4 keeps every entity and block
 * entity renderer (ClientRegistries.ENTITY_RENDERER, BLOCK_ENTITY_RENDERER, filled through a RegisterEvent): keyed by
 * its entity or block entity type's own id, as vanilla's {@code EntityRenderers.bootstrap} keys its, and as Nookworks
 * registers its own (its ClientRenderers). The types are registered before any client registry.
 */
public final class TecRenderers {
    private TecRenderers() {}

    public static <T extends Entity> void entity(RegisterEvent.RegisterHelper<EntityRendererProvider<?>> entities,
            EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
        entities.register(BuiltInRegistries.ENTITY_TYPE.getKey(type), renderer);
    }

    public static <T extends BlockEntity, S extends BlockEntityRenderState> void blockEntity(
            RegisterEvent.RegisterHelper<BlockEntityRendererProvider<?, ?>> blockEntities, BlockEntityType<? extends T> type,
            BlockEntityRendererProvider<T, S> renderer) {
        blockEntities.register(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), renderer);
    }
}

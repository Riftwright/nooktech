package dev.nooktech.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.Facing;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The item in the Enchantment Extractor's clamp, lying flat on its dark steel bed between the clamp's jaws, as a
 * campfire lays its food (the client is told the item: EnchantmentExtractorBlockEntity#getUpdateTag). Its model is drawn
 * facing south and turned with the machine, as the rest of it is.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class EnchantmentExtractorRenderer implements BlockEntityRenderer<EnchantmentExtractorBlockEntity, EnchantmentExtractorRenderer.State> {
    /** Where the item lies, in pixels of the model facing south: the middle of the bed, just over its face. */
    private static final float X = 5.5F;
    private static final float Y = 13.1F;
    private static final float Z = 8.0F;
    /** Its size: six pixels across, between the jaws. */
    private static final float SIZE = 0.375F;

    private final ItemModelResolver items;

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.ENCHANTMENT_EXTRACTOR.get(), EnchantmentExtractorRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.SOUTH;
        final ItemStackRenderState item = new ItemStackRenderState();
    }

    EnchantmentExtractorRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(EnchantmentExtractorBlockEntity extractor, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(extractor, state, partialTicks, camera, breakProgress);
        state.facing = extractor.getBlockState().getOptionalValue(TecMachineBlock.FACING).orElse(Direction.SOUTH);
        this.items.updateForTopItem(state.item, extractor.shownItem(), ItemDisplayContext.FIXED, extractor.getLevel(), null,
                (int) extractor.getBlockPos().asLong());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-Facing.yaw(state.facing)));
        pose.translate(X / 16.0F - 0.5F, Y / 16.0F - 0.5F, Z / 16.0F - 0.5F);
        // laid on its back, its top towards the back of the machine, read from the front
        pose.rotate(Axis.XP.rotationDegrees(-90.0F));
        pose.scale(SIZE, SIZE, SIZE);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

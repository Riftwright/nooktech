package dev.nooktech.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.nooktech.NookTech;
import dev.nooktech.cauldron.LiquidCauldronBlockEntity;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * A liquid cauldron's surface (dev.nooktech.cauldron.LiquidCauldronBlock): the liquid in it drawn as vanilla draws a
 * cauldron's water - a sheet of its still texture across the bowl, two pixels in from each wall, at its level's height
 * (9, 12 or 15 pixels up, as LayeredCauldronBlock reckons it) - through the liquid's own tint as the game draws the liquid
 * where it stands (water would take its biome's), lit as the cauldron is. The texture and tint are the liquid's fluid
 * model's, so another mod's liquid shows as its own; one with no model to read is not drawn. The block's own model is
 * vanilla's empty cauldron.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class LiquidCauldronRenderer implements BlockEntityRenderer<LiquidCauldronBlockEntity, LiquidCauldronRenderer.State> {
    /** The bowl's inside, in pixels: vanilla's cauldron content runs 2 to 14 across. */
    private static final float IN = 2.0F;
    private static final float OUT = 14.0F;

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.LIQUID_CAULDRON.get(), LiquidCauldronRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        @Nullable TextureAtlasSprite sprite;
        int colour = -1;
        /** The surface's height, in blocks. */
        float height;
    }

    LiquidCauldronRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LiquidCauldronBlockEntity cauldron, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(cauldron, state, partialTicks, camera, breakProgress);
        state.sprite = null;
        Fluid fluid = cauldron.fluid();
        var blockState = cauldron.getBlockState();
        if (fluid == Fluids.EMPTY || !blockState.hasProperty(LayeredCauldronBlock.LEVEL)) {
            return;
        }
        state.height = (6.0F + 3.0F * blockState.getValue(LayeredCauldronBlock.LEVEL)) / 16.0F;
        try {
            FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
            state.sprite = model.stillMaterial().sprite();
            state.colour = model.fluidTintSource() == null ? -1 : cauldron.getLevel() instanceof BlockAndTintGetter world
                    ? 0xFF000000 | model.fluidTintSource().colorInWorld(fluid.defaultFluidState(), blockState, world, cauldron.getBlockPos())
                    : 0xFF000000 | model.fluidTintSource().color(fluid.defaultFluidState());
        } catch (RuntimeException unreadable) {
            state.sprite = null; // another mod's model in a shape not looked for: no surface, rather than a crash
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        TextureAtlasSprite sprite = state.sprite;
        if (sprite == null) {
            return;
        }
        float y = state.height;
        int light = state.lightCoords;
        int colour = state.colour;
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(sprite.atlasLocation()), (p, buffer) -> {
            vertex(p, buffer, sprite, IN, y, OUT, colour, light);
            vertex(p, buffer, sprite, OUT, y, OUT, colour, light);
            vertex(p, buffer, sprite, OUT, y, IN, colour, light);
            vertex(p, buffer, sprite, IN, y, IN, colour, light);
        });
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x, float y, float z, int colour,
            int light) {
        buffer.addVertex(pose, x / 16, y, z / 16).setColor(colour).setUv(sprite.getU(x / 16), sprite.getV(z / 16))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    /** The liquid is drawn here alone: from as far as a block is seen, as the other machines' parts (at the default 64 it went out; the review of 2026-12-14). */
    @Override
    public int getViewDistance() {
        return 128;
    }
}

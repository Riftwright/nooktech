package dev.nooktech.client;

import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecFluids;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSource;

/**
 * The add-on's liquids on the client, as Nookworks draws its own: each with its own still and flowing textures, untinted
 * (tools/textures/gen_tec.py), and what the camera sees inside one - coal tar black and close as mercury, creosote oil a
 * dark amber murk, benzene a clear pale straw seen far through - with water's faint wobble on the screen.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class TecLiquids {
    private static final Identifier WOBBLE = Identifier.withDefaultNamespace("textures/misc/underwater.png");

    @SubscribeEvent
    static void models(RegisterFluidModelsEvent event) {
        event.register(new FluidModel.Unbaked(new Material(NookTech.id("block/coal_tar_still")), new Material(NookTech.id("block/coal_tar_flow")),
                null, (FluidTintSource) null), TecFluids.COAL_TAR.get(), TecFluids.FLOWING_COAL_TAR.get());
        event.register(new FluidModel.Unbaked(new Material(NookTech.id("block/creosote_oil_still")),
                new Material(NookTech.id("block/creosote_oil_flow")), null, (FluidTintSource) null),
                TecFluids.CREOSOTE_OIL.get(), TecFluids.FLOWING_CREOSOTE_OIL.get());
        event.register(new FluidModel.Unbaked(new Material(NookTech.id("block/benzene_still")), new Material(NookTech.id("block/benzene_flow")),
                null, (FluidTintSource) null), TecFluids.BENZENE.get(), TecFluids.FLOWING_BENZENE.get());
    }

    @SubscribeEvent
    static void looks(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new Look(0x1C1814, 0.25F, 1.5F), TecFluids.COAL_TAR_TYPE.get());
        event.registerFluidType(new Look(0x3A3414, -0.5F, 4.0F), TecFluids.CREOSOTE_OIL_TYPE.get());
        event.registerFluidType(new Look(0xB4AF8C, -2.0F, 16.0F), TecFluids.BENZENE_TYPE.get());
    }

    /** One liquid's look from inside: its fog colour, lit as the spot the camera is in, and where the fog starts and closes. */
    private record Look(int colour, float start, float end) implements IClientFluidTypeExtensions {
        @Override
        public Identifier getRenderOverlayTexture(Minecraft mc) {
            return WOBBLE;
        }

        @Override
        public void modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance, float darkenWorldAmount,
                Vector4f fluidFogColor) {
            BlockPos pos = camera.blockPosition();
            float light = Lightmap.getBrightness(level.dimensionType(), level.getMaxLocalRawBrightness(pos));
            float lit = 0.2F + 0.8F * light;
            fluidFogColor.set((this.colour >> 16 & 0xFF) / 255.0F * lit, (this.colour >> 8 & 0xFF) / 255.0F * lit,
                    (this.colour & 0xFF) / 255.0F * lit, 1.0F);
        }

        @Override
        public void modifyFogRender(Camera camera, @Nullable FogEnvironment environment, float renderDistance, float partialTick,
                FogData fogData) {
            float end = camera.entity().isSpectator() ? Math.max(this.end, renderDistance * 0.5F) : this.end;
            fogData.environmentalStart = this.start;
            fogData.environmentalEnd = end;
            fogData.skyEnd = end;
            fogData.cloudEnd = end;
        }
    }

    private TecLiquids() {}
}
